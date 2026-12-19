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
 * @param seed 생성 시드
 * @param colors 셔플백에 넣을 색 (기본: 4색 전부)
 * @param prismRate 보충 한 장이 프리즘 타일로 바뀔 확률 (0.0 ~ 1.0)
 */
class TileGenerator(
    val seed: Long,
    private val colors: List<TileColor> = TileColor.BASIC,
    val prismRate: Double = 0.0,
) {
    private val rng = Random(seed)
    /** 프리즘 판정 전용 난수. prismRate = 0 이면 만들지 않아 기존 난수 흐름을 건드리지 않는다. */
    private val specialRng: Random? = if (prismRate > 0.0) Random(seed xor 0x5DEECE66DL) else null
    private val bag = ArrayDeque<TileColor>()
    private val recent = ArrayDeque<TileColor>()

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
