package com.glassterra.app.meta

import com.glassterra.core.Board
import com.glassterra.core.HexCoord
import com.glassterra.core.TileColor
import com.glassterra.core.TrayTile

/**
 * GLASS TERRA R2 — 스테이지 1~3 인게임 손가락 스포트라이트 가이드 모델(순수 Kotlin).
 *
 * 긴 설명서 팝업 대신 스테이지 1~3에서 **반투명 스포트라이트 + 움직이는 손가락 + 한 줄 문구**로
 * 핵심 액션(드래그해 놓기 → 10개 스택 폭발 → 연쇄 파문 +1)을 한 번에 하나씩 가르친다.
 *
 * - 단계별 완료 여부는 SharedPreferences 키(`spot_*`)로 저장해, 이미 행동을 마쳤거나 건너뛰었거나
 *   다음 스테이지로 가면 다시 뜨지 않는다.
 * - 앱 데이터를 지우면(SharedPreferences 초기화) 키가 모두 사라져 다시 뜬다.
 */
data class GuideCell(val color: TileColor?, val count: Int)

enum class SpotlightStep(
    val key: String,
    val stageNumber: Int,
    /** 한 줄 안내 문구(스포트라이트 아래 알약에 표시). */
    val text: String,
) {
    STAGE1_PLACE(
        key = "spot_s1_place",
        stageNumber = 1,
        text = "트레이 타일을 같은 색 칸으로 끌어다 놓아요",
    ),
    STAGE1_EXPLODE(
        key = "spot_s1_explode",
        stageNumber = 1,
        text = "같은 색 10개를 채우면 팡! 터져요",
    ),
    STAGE2_ORDER(
        key = "spot_s2_order",
        stageNumber = 2,
        text = "트레이 3장은 원하는 순서로 놓아요",
    ),
    STAGE3_FILL(
        key = "spot_s3_fill",
        stageNumber = 3,
        text = "8을 먼저 9로 채운 뒤 옆 9를 터뜨려요",
    ),
    STAGE3_CHAIN(
        key = "spot_s3_chain",
        stageNumber = 3,
        text = "터뜨리면 파문이 번져 연쇄! (+1)",
    ),
    ;

    companion object {
        fun forStage(stageNumber: Int): List<SpotlightStep> = entries.filter { it.stageNumber == stageNumber }
    }
}

/** 스포트라이트가 가리킬 위치 — 트레이 슬롯 1곳과 보드 칸 1곳(있으면). */
data class GuideHint(
    val step: SpotlightStep,
    val traySlot: Int?,
    val cellIndex: Int?,
    val color: TileColor?,
    val text: String,
)

object SpotlightGuide {

    /** 전체 가이드를 건너뛰었을 때 저장되는 키. */
    const val KEY_SKIPPED = "spot_skipped"

    /** 가이드가 적용되는 마지막 스테이지(1~3). */
    const val GUIDE_MAX_STAGE = 3

    /** [stageNumber] 스테이지에서 가이드를 띄울지(1~3, 일일 도전 제외, 전체 건너뛰기 아님). */
    fun appliesTo(stageNumber: Int, daily: Boolean, skipped: Boolean): Boolean =
        !daily && !skipped && stageNumber in 1..GUIDE_MAX_STAGE

    /**
     * 지금 보여 줄 다음 미완료 단계. 없으면 null.
     *
     * @param completed `done(key)` — 그 단계를 이미 완료·건너뛰기 했는지
     * @param state 지금 판의 진행 상태(폭발 수·연쇄 수·놓은 이동 수)
     */
    fun nextPending(stageNumber: Int, completed: (String) -> Boolean, state: GuideProgress): SpotlightStep? {
        val steps = SpotlightStep.forStage(stageNumber)
        for (step in steps) {
            if (isStepSatisfied(step, state)) continue
            if (!completed(step.key)) return step
        }
        return null
    }

    /** 판의 진행만으로 이미 완료된 단계인가(행동을 마치면 저장돼 있지 않아도 다시 띄우지 않는다). */
    fun isStepSatisfied(step: SpotlightStep, state: GuideProgress): Boolean = when (step) {
        SpotlightStep.STAGE1_PLACE -> state.movesPlayed >= 1
        SpotlightStep.STAGE1_EXPLODE -> state.explosions >= 1
        SpotlightStep.STAGE2_ORDER -> state.explosions >= 1
        SpotlightStep.STAGE3_FILL -> state.chainBursts >= 1 || state.movesPlayed >= 1
        SpotlightStep.STAGE3_CHAIN -> state.chainBursts >= 1
    }

    /**
     * 단계에 맞는 손가락 목표(트레이 슬롯·보드 칸)를 고른다.
     * 결정적 규칙(같은 보드·트레이면 항상 같은 칸)이라 테스트로 고정할 수 있다.
     */
    fun hintFor(step: SpotlightStep, tray: List<TrayTile?>, cells: List<GuideCell?>): GuideHint {
        val info = when (step) {
            SpotlightStep.STAGE1_PLACE -> pickGrowTile(tray, cells)
            SpotlightStep.STAGE1_EXPLODE -> pickGrowTile(tray, cells)
            SpotlightStep.STAGE2_ORDER -> pickGrowTile(tray, cells)
            SpotlightStep.STAGE3_FILL -> pickChainFill(tray, cells)
            SpotlightStep.STAGE3_CHAIN -> pickChainPop(tray, cells)
        }
        return GuideHint(
            step = step,
            traySlot = info.first,
            cellIndex = info.second,
            color = info.third,
            text = step.text,
        )
    }

    /** 트레이에서 보드의 가장 큰 같은 색 스택(없으면 빈 칸)을 골라 주는 타일·칸·색. */
    private fun pickGrowTile(tray: List<TrayTile?>, cells: List<GuideCell?>): Triple<Int?, Int?, TileColor?> {
        var bestSlot = -1
        var bestCell = -1
        var bestColor: TileColor? = null
        var bestScore = -1
        for (slot in tray.indices) {
            val tile = tray[slot] ?: continue
            val color = tile.color
            if (tile.isPrism || color == null) {
                // 프리즘은 색이 없으니 일단 후보로만(다른 기본 타일이 없을 때)
                if (bestSlot < 0) {
                    bestSlot = slot
                    bestCell = cells.indexOfFirst { it != null }
                    bestColor = null
                    bestScore = 0
                }
                continue
            }
            var cellIdx = -1
            var score = -1
            for (i in cells.indices) {
                val c = cells[i] ?: continue
                if (c.color == color && c.count > score) {
                    score = c.count
                    cellIdx = i
                }
            }
            if (cellIdx < 0) {
                // 같은 색 스택이 없으면 첫 빈 칸
                cellIdx = cells.indexOfFirst { it == null }
                score = if (cellIdx >= 0) 0 else -1
            }
            if (score > bestScore) {
                bestScore = score
                bestSlot = slot
                bestCell = cellIdx
                bestColor = color
            }
        }
        return Triple(bestSlot.takeIf { it >= 0 }, bestCell.takeIf { it >= 0 }, bestColor)
    }

    /** 스테이지 3: 옆에 9가 있는 8칸(9-8 쌍의 8)을 먼저 9로 채우게 가리킨다. */
    private fun pickChainFill(tray: List<TrayTile?>, cells: List<GuideCell?>): Triple<Int?, Int?, TileColor?> {
        var targetCell = -1
        var targetColor: TileColor? = null
        for (i in cells.indices) {
            val c = cells[i] ?: continue
            if (c.count !in 8..8) continue
            val nearNine = Board.COORDS[i].neighbors().any { n ->
                val j = Board.INDEX[n] ?: return@any false
                val nc = cells.getOrNull(j) ?: return@any false
                nc.color == c.color && nc.count >= 9
            }
            if (nearNine) {
                targetCell = i
                targetColor = c.color
                break
            }
        }
        if (targetCell < 0) return pickGrowTile(tray, cells)
        val slot = tray.indexOfFirst { it != null && !it.isPrism && it.color == targetColor }
        return Triple(slot.takeIf { it >= 0 }, targetCell, targetColor)
    }

    /** 스테이지 3 연쇄: 이제 9가 된 칸 옆에서 터뜨릴 9칸(또는 9가 된 칸)과 그 색 타일을 가리킨다. */
    private fun pickChainPop(tray: List<TrayTile?>, cells: List<GuideCell?>): Triple<Int?, Int?, TileColor?> {
        // 같은 색 9가 나란히 붙어 있는 칸을 먼저 찾는다(그중 두 번째 9 또는 9가 된 8).
        for (i in cells.indices) {
            val c = cells[i] ?: continue
            if (c.count < 9) continue
            val neighborNine = Board.COORDS[i].neighbors().any { n ->
                val j = Board.INDEX[n] ?: return@any false
                val nc = cells.getOrNull(j) ?: return@any false
                nc.color == c.color && nc.count >= 9
            }
            if (neighborNine) {
                val slot = tray.indexOfFirst { it != null && !it.isPrism && it.color == c.color }
                if (slot >= 0) return Triple(slot, i, c.color)
            }
        }
        // 9가 아직 없으면 가장 큰 스택을 가리킨다.
        return pickGrowTile(tray, cells)
    }
}

/** 지금 판의 진행 상태(스포트라이트 완료 판정용). */
data class GuideProgress(
    val movesPlayed: Int = 0,
    val explosions: Int = 0,
    val chainBursts: Int = 0,
    val maxCount: Int = 0,
)
