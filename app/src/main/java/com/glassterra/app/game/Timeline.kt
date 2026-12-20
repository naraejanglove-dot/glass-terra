package com.glassterra.app.game

import com.glassterra.core.BoosterKind
import com.glassterra.core.BoosterUsed
import com.glassterra.core.ChainExploded
import com.glassterra.core.GameEvent
import com.glassterra.core.HexCoord
import com.glassterra.core.IncreaseSource
import com.glassterra.core.ObstacleDamaged
import com.glassterra.core.ObstacleRemoved
import com.glassterra.core.SpecialTileActivated
import com.glassterra.core.StageCleared
import com.glassterra.core.StageFailed
import com.glassterra.core.StackExploded
import com.glassterra.core.StackIncreased
import com.glassterra.core.TileColor
import com.glassterra.core.TileKind
import com.glassterra.core.TilePlaced
import com.glassterra.core.TrayTile

/**
 * v2.9 연출 타이밍(ms). 규칙 문서 14장의 참고값 밴드를 그대로 따른다.
 *
 * - 배치 100~180ms · 일반 폭발 250~400ms · 연쇄 간 100~180ms · 2연쇄 이상 강조 정지 50~80ms
 */
object Timing {
    /** 배치(+1) 연출: 타일이 칸에 내려앉는 시간. (밴드 100~180) */
    const val PLACE_MS = 150L

    /** 폭발 1회 연출: 파편 10개 + 빛 입자가 흩어지는 시간. (밴드 250~400) */
    const val EXPLODE_MS = 320L

    /** 파문(+1)이 이웃 칸으로 날아가는 시간 = 연쇄 간 간격. (밴드 100~180) */
    const val RIPPLE_MS = 130L

    /** 2연쇄 이상: 다음 폭발 전 강조 정지. (밴드 50~80) */
    const val CHAIN_HOLD_MS = 65L

    /** 연쇄 묶음 배너("3연쇄!")가 머무는 시간. */
    const val CHAIN_BANNER_MS = 280L

    /** 태양꽃 타일이 꽃잎을 펼쳐 대상을 감싸는 준비 시간(v2.9 §5.2). */
    const val SPECIAL_ACTIVATE_MS = 180L

    /** 가지치기 가위 연출: 스택이 싹둑 정리되는 시간(Phase 3). */
    const val SCISSORS_MS = 240L

    /** 트레이 새로고침 연출: 세 장이 새 타일로 교체되는 시간(Phase 3). */
    const val REFRESH_MS = 300L

    /** 마지막 폭발 뒤 결과 팝업이 뜨기까지의 여운. */
    const val RESULT_DELAY_MS = 240L

    /** 결과 팝업이 뜬 뒤 타임라인을 정리하기까지의 꼬리(마지막 효과가 끝날 때까지). */
    const val TAIL_MS = 340L
}

/**
 * 한 번의 배치([com.glassterra.core.MoveResult.events])를 연출 큐 목록으로 풀어 놓은 것.
 * 큐는 시간 순서대로 정렬되어 있고, UI 프레임 루프가 [Cue.timeMs]를 지날 때마다 하나씩 적용한다.
 */
sealed interface Cue {
    val timeMs: Long

    /** 배치: 트레이 슬롯의 타일이 [coord] 칸에 +1 된다. [isPrism] 이면 프리즘 타일 발동 연출. */
    data class PlaceStart(
        val slot: Int,
        val coord: HexCoord,
        val color: TileColor,
        val newCount: Int,
        override val timeMs: Long,
        val isPrism: Boolean = false,
    ) : Cue

    /** 사용한 트레이 슬롯이 새 타일로 즉시 보충된다. */
    data class Refill(
        val slot: Int,
        val tile: TrayTile?,
        override val timeMs: Long,
    ) : Cue {
        val color: TileColor? get() = tile?.color
        val isPrism: Boolean get() = tile?.isPrism == true
    }

    /** 한 칸 폭발 시작: 10개 제거, [remaining] 초과분 보존. */
    data class ExplodeStart(
        val coord: HexCoord,
        val color: TileColor,
        /** 이번 폭발 묶음에서 몇 번째(1부터). */
        val order: Int,
        /** 이번 폭발 묶음 전체 폭발 수. */
        val burstSize: Int,
        val remaining: Int,
        override val timeMs: Long,
    ) : Cue

    /** 폭발 파문(+1)이 [from] → [to] 로 날아가기 시작한다. */
    data class RippleStart(
        val from: HexCoord,
        val to: HexCoord,
        val color: TileColor,
        val newCount: Int,
        override val timeMs: Long,
    ) : Cue

    /** 파문이 [to] 칸에 도착해 수량이 [newCount] 가 된다. */
    data class RippleArrive(
        val to: HexCoord,
        val color: TileColor,
        val newCount: Int,
        override val timeMs: Long,
    ) : Cue

    /** 태양꽃 타일 발동(꽃잎이 펼쳐지고 대상 스택을 빛으로 감싼 뒤 폭발). */
    data class SpecialActivated(
        val coord: HexCoord,
        val kind: String,
        override val timeMs: Long,
    ) : Cue

    /** 봉인된 유리가 폭발로 금이 갔다(내구도 [remainingHp]). */
    data class SealCrack(
        val coord: HexCoord,
        val remainingHp: Int,
        override val timeMs: Long,
    ) : Cue

    /** 봉인된 유리가 완전히 해제되어 일반 칸이 됐다. */
    data class SealBreak(
        val coord: HexCoord,
        override val timeMs: Long,
    ) : Cue

    /** 가지치기 가위 발동: [coord] 스택([color] × [count])이 통째로 비워진다(Phase 3). */
    data class ScissorsRemove(
        val coord: HexCoord,
        val color: TileColor,
        val count: Int,
        override val timeMs: Long,
    ) : Cue

    /** 트레이 새로고침: 3칸이 [tiles] 로 교체된다(Phase 3). */
    data class RefreshTray(
        val tiles: List<TrayTile?>,
        override val timeMs: Long,
    ) : Cue

    /** 2회 이상 폭발한 연쇄 묶음의 요약 배너. */
    data class ChainStart(
        val burstSize: Int,
        val coords: List<HexCoord>,
        val scoreGained: Int,
        override val timeMs: Long,
    ) : Cue

    /** 스테이지 클리어 팝업. */
    data class Clear(
        val result: StageCleared,
        override val timeMs: Long,
    ) : Cue

    /** 스테이지 실패 팝업. */
    data class Fail(
        val result: StageFailed,
        override val timeMs: Long,
    ) : Cue
}

/** 한 배치의 연출 큐와 전체 길이. */
data class MoveTimeline(
    val cues: List<Cue>,
    val totalMs: Long,
    val hasResult: Boolean,
)

/**
 * `GameEvent` 목록(엔진이 돌려준 순서 그대로)을 [MoveTimeline] 으로 바꾼다.
 *
 * 순서 예(3연쇄):
 * PlaceStart(0) → Refill(150) → ExplodeStart#1(150) → RippleStart/Arrive(470) → 정지 65 →
 * ExplodeStart#2(665) → RippleStart/Arrive(985) → 정지 65 → ExplodeStart#3(1180) → ChainStart(1500) …
 *
 * 같은 폭발에서 나온 연속 파문(이웃 여러 칸)은 동시에 출발시켜 한 번의 이동 시간만 쓴다.
 * 태양꽃 사용(SpecialTileActivated "SUNFLOWER")은 배치 없이 SpecialActivated 로 시작한다.
 */
object MoveTimelineBuilder {

    fun build(events: List<GameEvent>, refillTiles: List<TrayTile?>): MoveTimeline {
        val cues = ArrayList<Cue>()
        var t = 0L
        var placedSlot = -1
        var placedPrism = false
        var lastExplodeTime = 0L
        var hasResult = false
        var i = 0

        while (i < events.size) {
            val ev = events[i]
            when (ev) {
                is TilePlaced -> {
                    placedSlot = ev.slot
                    placedPrism = ev.kind == TileKind.PRISM
                }

                is StackIncreased -> when (ev.source) {
                    IncreaseSource.PLACEMENT -> {
                        if (placedSlot >= 0) {
                            cues += Cue.PlaceStart(placedSlot, ev.coord, ev.color, ev.count, t, isPrism = placedPrism)
                            t += Timing.PLACE_MS
                            cues += Cue.Refill(placedSlot, refillTiles.getOrNull(placedSlot), t)
                        }
                    }

                    IncreaseSource.RIPPLE -> {
                        // 같은 폭발(fromExplosion)에서 나온 연속 파문은 한꺼번에 출발한다.
                        val from = ev.fromExplosion ?: ev.coord
                        val batch = ArrayList<StackIncreased>()
                        var j = i
                        while (j < events.size) {
                            val e2 = events[j]
                            val sameRipple = e2 is StackIncreased &&
                                e2.source == IncreaseSource.RIPPLE &&
                                e2.fromExplosion == ev.fromExplosion
                            if (!sameRipple) break
                            batch += e2 as StackIncreased
                            j++
                        }
                        for (b in batch) {
                            cues += Cue.RippleStart(from, b.coord, b.color, b.count, t)
                            cues += Cue.RippleArrive(b.coord, b.color, b.count, t + Timing.RIPPLE_MS)
                        }
                        t += Timing.RIPPLE_MS
                        i = j
                        continue
                    }
                }

                is StackExploded -> {
                    if (ev.orderInBurst >= 2) {
                        // 2연쇄 이상: 다음 폭발 전에 짧게 멈춰 강조한다.
                        t += Timing.CHAIN_HOLD_MS
                    }
                    lastExplodeTime = t
                    cues += Cue.ExplodeStart(
                        coord = ev.coord,
                        color = ev.color,
                        order = ev.orderInBurst,
                        burstSize = ev.burstSize,
                        remaining = ev.remaining,
                        timeMs = t,
                    )
                    t += Timing.EXPLODE_MS
                }

                is ObstacleDamaged -> {
                    cues += Cue.SealCrack(ev.coord, ev.remainingHp, lastExplodeTime)
                }

                is ObstacleRemoved -> {
                    cues += Cue.SealBreak(ev.coord, lastExplodeTime)
                }

                is SpecialTileActivated -> {
                    // 프리즘은 TilePlaced.kind 로 이미 PlaceStart 에 반영된다. 태양꽃만 별도 큐.
                    if (ev.kind != "PRISM") {
                        cues += Cue.SpecialActivated(ev.coord, ev.kind, t)
                        t += Timing.SPECIAL_ACTIVATE_MS
                    }
                }

                is BoosterUsed -> {
                    when (ev.booster) {
                        BoosterKind.SCISSORS -> {
                            val c = ev.coord
                            val color = ev.removedColor
                            if (c != null && color != null) {
                                cues += Cue.ScissorsRemove(c, color, ev.removedCount, t)
                                t += Timing.SCISSORS_MS
                            }
                        }
                        BoosterKind.REFRESH -> {
                            cues += Cue.RefreshTray(refillTiles, t)
                            t += Timing.REFRESH_MS
                        }
                    }
                }

                is ChainExploded -> {
                    cues += Cue.ChainStart(ev.burstSize, ev.coords, ev.scoreGained, t)
                    t += Timing.CHAIN_BANNER_MS
                }

                is StageCleared -> {
                    hasResult = true
                    t += Timing.RESULT_DELAY_MS
                    cues += Cue.Clear(ev, t)
                }

                is StageFailed -> {
                    hasResult = true
                    t += Timing.RESULT_DELAY_MS
                    cues += Cue.Fail(ev, t)
                }

                else -> {
                    // 식물·온실 이벤트(PlantGrown 등)는 퍼즐 타임라인에서 다루지 않는다.
                }
            }
            i++
        }

        val total = t + Timing.TAIL_MS
        return MoveTimeline(cues.sortedBy { it.timeMs }, total, hasResult)
    }
}
