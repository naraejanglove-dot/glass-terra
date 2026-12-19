package com.glassterra.core

/**
 * 시뮬레이터용 합리적 휴리스틱 플레이어.
 *
 * 사람이 하는 식의 판단을 흉내 낸다:
 * - 같은 색 스택에 합치기(빈 칸을 아껴 공간을 관리)
 * - 10이 되는 폭발을 우선하고, 9 스택·연쇄 파문을 노린다
 * - 스테이지 목표(총 폭발·색 폭발·연쇄)에 직접 기여하는 수를 크게 평가한다
 * - 한 수를 두기 전에 실제 폭발·파문 결과를 끝까지 시뮬레이션해 비교한다 (1수 탐색)
 *
 * 점수 계산은 결정적이며, 모든 합법 수 중 평가값이 가장 높은 수를 고른다(동점이면 먼저 발견한 수).
 */
class HeuristicPlayer(
    private val weights: Weights = Weights(),
) {
    /** 휴리스틱 가중치. 기본값은 docs/glass-terra-rules-v1.md 14장의 시뮬레이션 설정과 같다. */
    data class Weights(
        val goalWeightTotal: Double = 900.0,
        val goalWeightColor: Double = 1400.0,
        val goalWeightChain: Double = 1600.0,
        val goalWeightScore: Double = 0.05,
        val explosionBase: Double = 250.0,
        val chainExtra: Double = 250.0,
        val existingStackBonus: Double = 60.0,
        val existingStackCountFactor: Double = 8.0,
        val stackPotentialWeight: Double = 1.0,
        val pairPotentialWeight: Double = 1.0,
        val colorGoalStackBoost: Double = 1.5,
        /** MAX_CHAIN 목표를 채울 수 있는 '모두 9인 같은 색 연결 덩어리'에 주는 가산점. */
        val readyChainBonus: Double = 5000.0,
        /** 덩어리가 아직 목표 연쇄 길이보다 짧을 때(곧 완성됨)의 가산점. */
        val readyChainPartialBonus: Double = 400.0,
        /** '한 수 닿으면 9 덩어리'(모두 8 이상)에 주는 가산점. */
        val nearReadyChainBonus: Double = 1200.0,
        val nearReadyChainPartialBonus: Double = 100.0,
        /** CHAIN_BURSTS 목표용 '2연쇄 이상 준비된 덩어리' 가산점. */
        val readyChainBurstBonus: Double = 400.0,
        /** 이 값 이하로 빈 칸이 줄어드는 '빈 칸에 놓기'에 대한 벌점. */
        val emptyPlacePenalty: (Int) -> Double = { emptyAfter ->
            when {
                emptyAfter <= 4 -> 900.0
                emptyAfter <= 8 -> 250.0
                emptyAfter <= 12 -> 80.0
                else -> 20.0
            }
        },
        /** 스택 수량(1~9)별 '폭발까지 남은 거리' 잠재 가치. */
        val stackPotential: DoubleArray = doubleArrayOf(0.0, 2.0, 5.0, 10.0, 18.0, 30.0, 46.0, 70.0, 105.0, 170.0),
    ) {
        /** 인접한 같은 색 스택 쌍 (a, b) 의 파문 연쇄 잠재 가치. */
        fun pairBonus(a: Int, b: Int): Double = when {
            a >= 9 && b >= 9 -> 500.0
            (a >= 9 && b >= 8) || (b >= 9 && a >= 8) -> 180.0
            a >= 8 && b >= 8 -> 70.0
            a >= 9 || b >= 9 -> 45.0
            else -> (a + b) * 1.5
        }
    }

    /** 고른 수. */
    data class Choice(val slot: Int, val coord: HexCoord, val value: Double, val color: TileColor)

    /** 지금 둘 수 있는 수 중 가장 좋은 하나. 둘 수 있는 수가 없으면 null. */
    fun chooseMove(engine: GameEngine): Choice? {
        val scratch = engine.board.copy()
        var best: Choice? = null
        for (slot in 0 until Rules.TRAY_SIZE) {
            val color = engine.tray[slot] ?: continue
            for (coord in engine.board.placeableCells(color)) {
                val value = evaluate(engine, scratch, color, coord)
                if (best == null || value > best.value) {
                    best = Choice(slot, coord, value, color)
                }
            }
        }
        return best
    }

    private fun evaluate(engine: GameEngine, scratch: Board, color: TileColor, coord: HexCoord): Double {
        scratch.copyFrom(engine.board)
        val idx = Board.INDEX.getValue(coord)
        val placedOnEmpty = scratch.isEmpty(coord)
        val beforeCount = if (placedOnEmpty) 0 else scratch.countAt(coord)
        scratch.setCell(idx, color, beforeCount + 1)
        val burst = BurstResolver.resolve(scratch, idx)

        var value = 0.0
        var allSatisfied = true
        for (goal in engine.config.goals) {
            val cur = engine.currentValue(goal)
            val next = when (goal.type) {
                GoalType.TOTAL_EXPLOSIONS -> engine.totalExplosions + burst.explosionCount
                GoalType.COLOR_EXPLOSIONS ->
                    engine.colorExplosions(goal.color!!) + (burst.colorExplosionCounts[goal.color] ?: 0)
                GoalType.CHAIN_BURSTS -> engine.chainBursts + (if (burst.isChain) 1 else 0)
                GoalType.MAX_CHAIN -> maxOf(engine.maxChain, burst.explosionCount)
                GoalType.SCORE -> engine.score + burstScore(burst)
            }
            if (next < goal.target) allSatisfied = false
            val delta = (minOf(next, goal.target) - minOf(cur, goal.target)).toDouble()
            val w = when (goal.type) {
                GoalType.TOTAL_EXPLOSIONS -> weights.goalWeightTotal
                GoalType.COLOR_EXPLOSIONS -> weights.goalWeightColor
                GoalType.CHAIN_BURSTS, GoalType.MAX_CHAIN -> weights.goalWeightChain
                GoalType.SCORE -> weights.goalWeightScore
            }
            value += delta * w
        }
        if (allSatisfied) value += 1_000_000.0

        val e = burst.explosionCount
        if (e > 0) {
            value += weights.explosionBase * e + weights.chainExtra * (e - 1)
        }

        // 공간 관리: 빈 칸에 새 스택을 만드는 것보다 기존 스택에 합치는 쪽을 선호.
        val emptyAfter = scratch.emptyCount()
        if (placedOnEmpty) {
            value -= weights.emptyPlacePenalty(emptyAfter)
        } else {
            value += weights.existingStackBonus + weights.existingStackCountFactor * beforeCount
        }

        // 미래 잠재력: 스택 누적도 + 인접 같은 색 쌍(파문 연쇄 준비).
        var stackPotential = 0.0
        var pairPotential = 0.0
        for (i in 0 until Board.SIZE) {
            val ord = scratch.colorOrdinalAt(i)
            if (ord < 0) continue
            val c = scratch.countAt(i)
            val cellColor = TileColor.entries[ord]
            val boost = if (goalNeedsColor(engine.config, cellColor)) weights.colorGoalStackBoost else 1.0
            stackPotential += weights.stackPotential[c] * boost
            for (j in Board.NEIGHBOR_INDICES[i]) {
                if (j <= i) continue
                if (scratch.colorOrdinalAt(j) != ord) continue
                pairPotential += weights.pairBonus(c, scratch.countAt(j))
            }
        }
        value += stackPotential * weights.stackPotentialWeight + pairPotential * weights.pairPotentialWeight

        // 연쇄 목표: 같은 색 연결 덩어리가 모두 9(또는 모두 8 이상)면 다음 폭발이 연쇄가 된다.
        value += chainComponentBonus(scratch, engine, weights)
        return value
    }

    /**
     * 보드의 같은 색 연결 덩어리를 보고 연쇄 목표에 얼마나 가까운지 가산점을 매긴다.
     * - 모두 9인 덩어리 크기 k: 한 번의 폭발로 k연쇄.
     * - 모두 8 이상인 덩어리 크기 k: 하나~둘만 더 채우면 k연쇄.
     */
    private fun chainComponentBonus(board: Board, engine: GameEngine, w: Weights): Double {
        var maxChainTarget = 0
        var needsChainBursts = false
        for (goal in engine.config.goals) {
            when (goal.type) {
                GoalType.MAX_CHAIN -> if (engine.currentValue(goal) < goal.target) {
                    maxChainTarget = maxOf(maxChainTarget, goal.target)
                }
                GoalType.CHAIN_BURSTS -> if (engine.currentValue(goal) < goal.target) needsChainBursts = true
                else -> Unit
            }
        }
        if (maxChainTarget == 0 && !needsChainBursts) return 0.0
        val target = maxOf(maxChainTarget, if (needsChainBursts) 2 else 0)

        val visited = BooleanArray(Board.SIZE)
        val queue = IntArray(Board.SIZE)
        var bonus = 0.0
        for (start in 0 until Board.SIZE) {
            if (visited[start]) continue
            val ord = board.colorOrdinalAt(start)
            if (ord < 0) {
                visited[start] = true
                continue
            }
            var head = 0
            var tail = 0
            queue[tail++] = start
            visited[start] = true
            var size = 0
            var minCount = Int.MAX_VALUE
            while (head < tail) {
                val i = queue[head++]
                size++
                val c = board.countAt(i)
                if (c < minCount) minCount = c
                for (j in Board.NEIGHBOR_INDICES[i]) {
                    if (!visited[j] && board.colorOrdinalAt(j) == ord) {
                        visited[j] = true
                        queue[tail++] = j
                    }
                }
            }
            if (size < 2) continue
            if (minCount >= Rules.EXPLOSION_THRESHOLD - 1) {
                // 모두 9 이상: 지금 한 번 터뜨리면 size 연쇄.
                if (maxChainTarget > 0) {
                    bonus += if (size >= maxChainTarget) w.readyChainBonus else w.readyChainPartialBonus * size
                } else if (needsChainBursts) {
                    bonus += w.readyChainBurstBonus * size
                }
            } else if (minCount == 8 && target > 0) {
                // 모두 8 이상: 8인 칸만 9로 채우면 size 연쇄 준비 완료.
                if (maxChainTarget > 0) {
                    bonus += if (size >= maxChainTarget) w.nearReadyChainBonus else w.nearReadyChainPartialBonus * size
                } else if (needsChainBursts) {
                    bonus += w.nearReadyChainPartialBonus * size
                }
            }
        }
        return bonus
    }

    private fun goalNeedsColor(config: StageConfig, color: TileColor): Boolean =
        config.goals.any { it.type == GoalType.COLOR_EXPLOSIONS && it.color == color }

    private fun burstScore(burst: BurstResolver.Burst): Int {
        var s = 0
        for (k in 1..burst.explosionCount) s += Rules.BASE_EXPLOSION_SCORE * k
        return s
    }
}
