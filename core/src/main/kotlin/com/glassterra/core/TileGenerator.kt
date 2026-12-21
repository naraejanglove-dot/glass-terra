package com.glassterra.core

import kotlin.random.Random

/**
 * 타일 생성기 (규칙 v1 12장, v2.6 §4·§12, Phase 2 프리즘 §2.1).
 *
 * 1. **4색 셔플백**: 색마다 정확히 하나씩 든 가방을 무작위 순서로 섞어 하나씩 꺼낸다.
 *    네 장을 꺼내면 다시 섞는다. 같은 색이 지나치게 몰리거나 나오지 않는 일을 줄인다.
 * 2. **보드 미등장 색 3연속 배제**: 뽑으려는 색이 바로 앞 두 장과 같은 색이고 그 색이
 *    지금 보드에 하나도 없다면, 가방에서 다른 색을 하나 꺼내 대신 돌려준다.
 *    (가방에 대체 색이 없으면 그대로 돌려준다.)
 * 3. **시드 고정**: 같은 시드 → 같은 순서. 시드를 저장하면 판을 그대로 재현한다.
 * 4. **프리즘 타일(Phase 2)**: [prismRate] 가 0보다 크면 보충 한 장마다 별도 난수로 확률 판정해
 *    기본 색 대신 프리즘 타일을 준다(기본값 0 = 비활성 → 예전과 완전히 같은 순서).
 *
 * 5. **목표 색 가뭄 완화(R1, 기본 꺼짐)**: `droughtGuardMaxGap` 이 1 이상이고 [droughtGuardColors] 가 비어 있지 않으면,
 *    지정한 색이 `droughtGuardMaxGap` 번 연속 나오지 않은 다음 차례에 그 색을 가방에서 당겨온다(가방 순서만 바꾸므로
 *    한 가방에 색이 한 장씩 든 셔플백 성질은 유지된다). 기본값(0)이면 난수 흐름이 예전과 완전히 같다.
 *
 * @param seed 생성 시드
 * @param colors 셔플백에 넣을 색 (기본: 4색 전부)
 * @param prismRate 보충 한 장이 프리즘 타일로 바뀔 확률 (0.0 ~ 1.0)
 * @param droughtGuardColors 가뭄 완화 대상 색(보통 스테이지의 목표 색). 기본 비어 있음 = 꺼짐
 * @param droughtGuardMaxGap 대상 색이 나오지 않아도 되는 최대 연속 횟수(0 = 꺼짐)
 */
class TileGenerator(
    val seed: Long,
    private val colors: List<TileColor> = TileColor.BASIC,
    val prismRate: Double = 0.0,
    droughtGuardColors: List<TileColor> = emptyList(),
    val droughtGuardMaxGap: Int = 0,
) {
    private val rng = Random(seed)
    /** 프리즘 판정 전용 난수. prismRate = 0 이면 만들지 않아 기존 난수 흐름을 건드리지 않는다. */
    private val specialRng: Random? = if (prismRate > 0.0) Random(seed xor 0x5DEECE66DL) else null
    private val bag = ArrayDeque<TileColor>()
    private val recent = ArrayDeque<TileColor>()
    private val droughtFocus: List<TileColor> =
        if (droughtGuardMaxGap > 0) droughtGuardColors.distinct() else emptyList()
    /** 색별로 연속으로 나오지 않은 횟수(가뭄 완화 판단용). */
    private val missStreak = IntArray(TileColor.entries.size)

    init {
        refillBag()
    }

    /** 지금까지 섞은 횟수(가방 채우기). */
    var reshuffleCount: Int = 0
        private set

    /** 3연속 배제 규칙이 발동한 횟수. */
    var avoidanceCount: Int = 0
        private set

    /** 지금까지 뽑은 타일 수. */
    var drawCount: Int = 0
        private set

    /** 프리즘 타일을 뽑은 횟수. */
    var prismCount: Int = 0
        private set

    /** 가뭄 완화 규칙이 가방 순서를 바꾼 횟수. */
    var droughtGuardCount: Int = 0
        private set

    /** 가방에 남은 타일(읽기 전용 스냅샷). */
    fun bagSnapshot(): List<TileColor> = bag.toList()

    private fun refillBag() {
        val arr = colors.toMutableList()
        for (i in arr.lastIndex downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = arr[i]
            arr[i] = arr[j]
            arr[j] = tmp
        }
        bag.addAll(arr)
        reshuffleCount++
    }

    /**
     * 타일 한 장을 뽑는다.
     * @param boardColors 지금 보드에 나타나 있는 색 (3연속 배제 판단에 쓴다)
     */
    fun draw(boardColors: Set<TileColor>): TileColor {
        if (bag.isEmpty()) refillBag()
        var candidate = bag.removeFirst()

        val twoInARow = recent.size == 2 && recent[0] == candidate && recent[1] == candidate
        if (twoInARow && candidate !in boardColors) {
            if (bag.isEmpty()) refillBag()
            var altIndex = bag.indexOfFirst { it != candidate }
            if (altIndex < 0) {
                // 남은 가방이 모두 후보 색과 같다면 새 가방을 섞어 대체 색을 찾는다.
                refillBag()
                altIndex = bag.indexOfFirst { it != candidate }
            }
            if (altIndex >= 0) {
                val alternative = bag.removeAt(altIndex)
                bag.addLast(candidate) // 후보는 가방 뒤로 보내 이번 가방 순환에서 다시 만난다.
                candidate = alternative
                avoidanceCount++
            }
        }

        // 목표 색 가뭄 완화(R1 옵션): 대상 색이 maxGap 번 연속 빠졌으면 가방에서 그 색을 앞당겨 뽑는다.
        if (droughtGuardMaxGap > 0 && droughtFocus.isNotEmpty() && candidate !in droughtFocus) {
            var forced: TileColor? = null
            var worstStreak = -1
            for (c in droughtFocus) {
                val streak = missStreak[c.ordinal]
                if (streak >= droughtGuardMaxGap && streak > worstStreak && bag.contains(c)) {
                    forced = c
                    worstStreak = streak
                }
            }
            if (forced != null) {
                val altIndex = bag.indexOfFirst { it == forced }
                bag.removeAt(altIndex)
                bag.addLast(candidate) // 밀린 타일은 이번 가방 뒤로 보내 순환에서 빠지지 않게 한다.
                candidate = forced
                droughtGuardCount++
            }
        }

        for (c in TileColor.entries) {
            if (c == candidate) missStreak[c.ordinal] = 0 else missStreak[c.ordinal]++
        }
        recent.addLast(candidate)
        if (recent.size > 2) recent.removeFirst()
        drawCount++
        return candidate
    }

    /**
     * 보충용 타일 한 장(기본 타일 또는 프리즘). 프리즘으로 대체되면 가방에서 뽑은 색은 쓰이지 않는다.
     * @param boardColors 지금 보드에 나타나 있는 색
     */
    fun drawTile(boardColors: Set<TileColor>): TrayTile {
        val color = draw(boardColors)
        val sr = specialRng
        if (sr != null && sr.nextDouble() < prismRate) {
            prismCount++
            return TrayTile.prism()
        }
        return TrayTile.basic(color)
    }
}
