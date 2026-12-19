package com.glassterra.core

/**
 * 한 번의 배치 뒤에 일어나는 폭발·파문 연쇄를 처리한다 (규칙 v1 6~7장).
 *
 * 처리 순서(결정적):
 * 1. 배치한 칸의 수량이 10 이상이면 폭발 대기열에 넣는다.
 * 2. 대기열에서 하나씩 꺼내 폭발시킨다: 수량에서 10을 빼고, 남으면 보존(0이면 빈 칸).
 *    남은 수량이 다시 10 이상이면 같은 칸을 한 번 더 폭발 대기열에 넣는다(20 → 두 차례).
 * 3. 폭발한 칸과 육각 인접한 같은 색 스택에 수량 +1 파문. 그 결과 10 이상이 된 스택은
 *    폭발 대기열에 넣는다(연쇄 폭발).
 * 4. 폭발한 칸은 비므로 같은 색 파문이 자기 자신에게 되돌아오지 않아 무한 루프가 없다.
 *
 * 이웃 순서는 보드 좌표의 행 우선 순서(인덱스 오름차순)로 고정해 결과가 항상 같다.
 */
object BurstResolver {

    /** 폭발 묶음 안에서 일어난 한 단계. 연출 레이어가 순서대로 재생한다. */
    sealed interface Step {
        data class Increase(
            val coord: HexCoord,
            val color: TileColor,
            val newCount: Int,
            val amount: Int,
            /** 파문의 근원이 된 폭발 칸. 배치로 인한 증가면 null. */
            val fromExplosion: HexCoord?,
        ) : Step

        data class Explode(
            val coord: HexCoord,
            val color: TileColor,
            val removed: Int,
            val remaining: Int,
            /** 이 폭발 묶음 안에서 몇 번째 폭발인지 (1부터). */
            val orderInBurst: Int,
        ) : Step
    }

    /** 한 번의 배치로 일어난 폭발 묶음 전체의 결과. */
    data class Burst(
        val steps: List<Step>,
        val explosionCount: Int,
        val colorExplosionCounts: Map<TileColor, Int>,
    ) {
        /** 이 배치가 연쇄 폭발(2회 이상)인가. */
        val isChain: Boolean get() = explosionCount >= 2

        companion object {
            val NONE = Burst(emptyList(), 0, emptyMap())
        }
    }

    /**
     * [startIndex] 칸에서 시작하는 폭발·파문을 [board] 에 직접 적용하고 단계 목록을 돌려준다.
     * 시작 칸이 10 미만이면 아무 일도 하지 않는다.
     */
    fun resolve(board: Board, startIndex: Int): Burst {
        if (board.colorOrdinalAt(startIndex) < 0 || board.countAt(startIndex) < Rules.EXPLOSION_THRESHOLD) {
            return Burst.NONE
        }
        val queue = ArrayDeque<Int>()
        queue.addLast(startIndex)

        val steps = ArrayList<Step>()
        val colorCounts = LinkedHashMap<TileColor, Int>()
        var explosions = 0

        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            val ord = board.colorOrdinalAt(idx)
            if (ord < 0) continue
            val count = board.countAt(idx)
            if (count < Rules.EXPLOSION_THRESHOLD) continue

            val color = TileColor.entries[ord]
            val remaining = count - Rules.EXPLOSION_REMOVE
            board.setCell(idx, if (remaining > 0) color else null, remaining)
            explosions++
            colorCounts[color] = (colorCounts[color] ?: 0) + 1
            steps += Step.Explode(
                coord = Board.COORDS[idx],
                color = color,
                removed = Rules.EXPLOSION_REMOVE,
                remaining = remaining,
                orderInBurst = explosions,
            )

            // 초과 수량이 남아 다시 10 이상이면 같은 칸을 한 번 더 폭발시킨다.
            if (remaining >= Rules.EXPLOSION_THRESHOLD) queue.addLast(idx)

            // 파문: 육각 인접 6방향의 같은 색 스택에 +1.
            for (nIdx in Board.NEIGHBOR_INDICES[idx]) {
                if (board.colorOrdinalAt(nIdx) != ord) continue
                board.addCount(nIdx, Rules.RIPPLE_AMOUNT)
                val newCount = board.countAt(nIdx)
                steps += Step.Increase(
                    coord = Board.COORDS[nIdx],
                    color = color,
                    newCount = newCount,
                    amount = Rules.RIPPLE_AMOUNT,
                    fromExplosion = Board.COORDS[idx],
                )
                if (newCount >= Rules.EXPLOSION_THRESHOLD) queue.addLast(nIdx)
            }
        }

        return Burst(steps = steps, explosionCount = explosions, colorExplosionCounts = colorCounts)
    }
}
