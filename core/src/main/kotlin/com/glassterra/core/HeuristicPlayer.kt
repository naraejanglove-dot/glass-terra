package com.glassterra.core

/**
 * 시뮬레이터용 합리적 휴리스틱 플레이어.
 *
 * 사람이 하는 식의 판단을 흉내 낸다:
 * - 같은 색 스택에 합치기(빈 칸을 아껴 공간을 관리)
 * - 10이 되는 폭발을 우선하고, 9 스택·연쇄 파문을 노린다
 * - 스테이지 목표(총 폭발·색 폭발·연쇄·봉인 해제)에 직접 기여하는 수를 크게 평가한다
 * - 프리즘 타일은 빈 칸에서 4색을 모두, 기존 스택에서는 그 색을 시험해 가장 좋은 색을 고른다
 * - 태양꽃 타일은 봉인되지 않은 스택을 즉시 터뜨렸을 때의 결과를 같은 기준으로 평가한다
 * - 한 수를 두기 전에 실제 폭발·파문 결과를 끝까지 시뮬레이션해 비교한다 (1수 탐색)
 * - 부스터(Phase 3): 가위는 보드가 꽉 찼을 때 빈 칸 확보 가치를 따져 쓰고, 새로고침은 마음에 드는 수가 없을 때 쓴다
 *
 * 점수 계산은 결정적이며, 모든 합법 수 중 평가값이 가장 높은 수를 고른다(동점이면 먼저 발견한 수).
 */
class HeuristicPlayer(
    private val weights: Weights = Weights(),
) : MovePlayer {
    /** 휴리스틱 가중치. 기본값은 docs/glass-terra-rules-v1.md 15장의 시뮬레이션 설정과 같다. */
    data class Weights(
        val goalWeightTotal: Double = 900.0,
        val goalWeightColor: Double = 1400.0,
        val goalWeightChain: Double = 1600.0,
        val goalWeightScore: Double = 0.05,
        val goalWeightSeal: Double = 1600.0,
        val sealDamageBonus: Double = 140.0,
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
        /** 태양꽃 타일 사용에 붙는 아껴 쓰기 비용. */
        val sunflowerUsePenalty: Double = 60.0,
        /** 가위 사용에 붙는 아껴 쓰기 비용. */
        val scissorsUsePenalty: Double = 180.0,
        /** 가위로 빈 칸을 확보했을 때의 공간 가치: 빈 칸이 [0]=없음 … 이하일 때의 가산점. */
        val scissorsRelief: (Int) -> Double = { emptyBefore ->
            when {
                emptyBefore <= 4 -> 1600.0
                emptyBefore <= 8 -> 1200.0
                emptyBefore <= 12 -> 800.0
                emptyBefore <= 16 -> 400.0
                else -> 0.0
            }
        },
        /** 새로고침 사용에 붙는 아껴 쓰기 비용. */
        val refreshUsePenalty: Double = 140.0,
        /** 가장 좋은 일반 수의 평가값이 이보다 낮을 때만 새로고침을 고려한다. */
        val refreshWeakMoveThreshold: Double = 170.0,
        /** 새로고침 후 새 타일에 거는 기대 가산점. */
        val refreshTriggerBonus: Double = 260.0,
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

    /**
     * 고른 행동.
     * @param slot 트레이 슬롯(태양꽃·가위·새로고침이면 -1)
     * @param color 실제로 놓일 색(태양꽃이면 터뜨릴 스택 색, 새로고침이면 자리표시 값)
     * @param chosenColor 프리즘 타일을 빈 칸에 놓을 때 고른 색 (기본 타일이면 null)
     * @param useSunflower 태양꽃 타일 사용
     * @param useScissors 가위 사용([coord] 스택 제거)
     * @param useRefresh 트레이 새로고침 사용
     */
    data class Choice(
        val slot: Int,
        val coord: HexCoord,
        val value: Double,
        val color: TileColor,
        val chosenColor: TileColor? = null,
        val useSunflower: Boolean = false,
        val isPrism: Boolean = false,
        val useScissors: Boolean = false,
        val useRefresh: Boolean = false,
    )

    /** 지금 둘 수 있는 수 중 가장 좋은 하나. 둘 수 있는 수가 없으면 null. */
    override fun chooseMove(engine: GameEngine): Choice? = bestOf(evaluateChoices(engine))

    /** 평가값이 가장 높은 수(동점이면 먼저 발견한 수). 후보가 없으면 null. */
    private fun bestOf(choices: List<Choice>): Choice? {
        var best: Choice? = null
        for (c in choices) {
            if (best == null || c.value > best.value) best = c
        }
        return best
    }

    /**
     * 지금 둘 수 있는 **모든** 수와 그 평가값(1수 탐색 기준).
     * [chooseMove] 와 같은 후보·같은 평가값을 쓰며, R1 시뮬레이터가 "평균 유효 선택지 수" 같은
     * 전략성 지표를 잴 때 이 목록을 읽는다.
     */
    fun evaluateChoices(engine: GameEngine): List<Choice> {
        val scratch = engine.board.copy()
        val choices = ArrayList<Choice>(48)
        fun consider(c: Choice) {
            choices += c
        }

        for (slot in 0 until Rules.TRAY_SIZE) {
            val tile = engine.tray.tile(slot) ?: continue
            if (tile.isPrism) {
                for (coord in Board.COORDS) {
                    val existing = engine.board.colorAt(coord)
                    if (existing != null) {
                        val value = evaluatePlacement(engine, scratch, existing, coord)
                        consider(Choice(slot, coord, value, existing, chosenColor = existing, isPrism = true))
                    } else {
                        for (c in TileColor.entries) {
                            val value = evaluatePlacement(engine, scratch, c, coord)
                            consider(Choice(slot, coord, value, c, chosenColor = c, isPrism = true))
                        }
                    }
                }
            } else {
                val color = tile.color!!
                for (coord in engine.board.placeableCells(color)) {
                    val value = evaluatePlacement(engine, scratch, color, coord)
                    consider(Choice(slot, coord, value, color))
                }
            }
        }

        if (engine.canUseSunflower()) {
            for (coord in Board.COORDS) {
                val stack = engine.board[coord] ?: continue
                if (engine.board.isSealed(coord)) continue // 봉인된 유리 칸은 태양꽃 타깃이 아니다.
                val value = evaluateSunflower(engine, scratch, coord)
                consider(
                    Choice(
                        slot = -1,
                        coord = coord,
                        value = value,
                        color = stack.color,
                        useSunflower = true,
                    ),
                )
            }
        }

        // Phase 3 — 가지치기 가위: 봉인되지 않은 스택을 통째로 비운다.
        if (engine.canUseScissors()) {
            for (coord in Board.COORDS) {
                val stack = engine.board[coord] ?: continue
                if (engine.board.isSealed(coord)) continue
                val value = evaluateScissors(engine, scratch, coord)
                consider(
                    Choice(
                        slot = -1,
                        coord = coord,
                        value = value,
                        color = stack.color,
                        useScissors = true,
                    ),
                )
            }
        }

        // Phase 3 — 트레이 새로고침: 마음에 드는 수가 없을 때만 고려한다(교체 결과는 무작위라 기대값으로 평가).
        if (engine.canUseRefresh()) {
            val bestValue = bestOf(choices)?.value
            if (bestValue == null || bestValue < weights.refreshWeakMoveThreshold) {
                val value = (bestValue ?: 0.0) + weights.refreshTriggerBonus - weights.refreshUsePenalty
                consider(
                    Choice(
                        slot = -1,
                        coord = Board.COORDS[0],
                        value = value,
                        color = TileColor.CORAL,
                        useRefresh = true,
                    ),
                )
            }
        }
        return choices
    }

    private fun evaluatePlacement(
        engine: GameEngine,
        scratch: Board,
        color: TileColor,
        coord: HexCoord,
    ): Double {
        scratch.copyFrom(engine.board)
        val idx = Board.INDEX.getValue(coord)
        val placedOnEmpty = scratch.isEmpty(coord)
        val beforeCount = if (placedOnEmpty) 0 else scratch.countAt(coord)
        scratch.setCell(idx, color, beforeCount + 1)
        val burst = BurstResolver.resolve(scratch, idx)
        return scoreOutcome(
            engine = engine,
            scratch = scratch,
            burst = burst,
            placedOnEmpty = placedOnEmpty,
            beforeCount = beforeCount,
            isPlacement = true,
        )
    }

    private fun evaluateSunflower(engine: GameEngine, scratch: Board, coord: HexCoord): Double {
        scratch.copyFrom(engine.board)
        val idx = Board.INDEX.getValue(coord)
        val burst = BurstResolver.resolveForced(scratch, idx, Rules.SUNFLOWER_REMOVE)
        return scoreOutcome(
            engine = engine,
            scratch = scratch,
            burst = burst,
            placedOnEmpty = false,
            beforeCount = 0,
            isPlacement = false,
        ) - weights.sunflowerUsePenalty
    }

    /**
     * 가위 평가: 스택을 통째로 비웠을 때의 보드 잠재 가치 변화 + 빈 칸 확보의 가치 - 아껴 쓰기 비용.
     * 목표(폭발·연쇄·봉인) 진행은 없으므로, 빈 칸이 줄어드는 상황에서만 이득이 되도록 설계한다.
     */
    private fun evaluateScissors(engine: GameEngine, scratch: Board, coord: HexCoord): Double {
        val emptyBefore = engine.board.emptyCount()
        scratch.copyFrom(engine.board)
        val idx = Board.INDEX.getValue(coord)
        scratch.setCell(idx, null, 0)
        // 일반 배치 평가와 같은 기준(보드 잠재 가치 전체 + 공간 가치 - 비용)으로 비교한다.
        val afterPotential = boardPotential(scratch, engine.config)
        return afterPotential + weights.scissorsRelief(emptyBefore) - weights.scissorsUsePenalty
    }

    private fun scoreOutcome(
        engine: GameEngine,
        scratch: Board,
        burst: BurstResolver.Burst,
        placedOnEmpty: Boolean,
        beforeCount: Int,
        isPlacement: Boolean,
    ): Double {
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
                GoalType.SEAL_BREAKS -> engine.sealsBroken + burst.sealsBroken
            }
            if (next < goal.target) allSatisfied = false
            val delta = (minOf(next, goal.target) - minOf(cur, goal.target)).toDouble()
            val w = when (goal.type) {
                GoalType.TOTAL_EXPLOSIONS -> weights.goalWeightTotal
                GoalType.COLOR_EXPLOSIONS -> weights.goalWeightColor
                GoalType.CHAIN_BURSTS, GoalType.MAX_CHAIN -> weights.goalWeightChain
                GoalType.SCORE -> weights.goalWeightScore
                GoalType.SEAL_BREAKS -> weights.goalWeightSeal
            }
            value += delta * w
        }
        if (allSatisfied) value += 1_000_000.0

        // 봉인 해제 목표가 있으면 봉인을 때리는 것(해제 전 내구도 감소)에도 가산점.
        if (engine.config.goals.any { it.type == GoalType.SEAL_BREAKS && engine.currentValue(it) < it.target }) {
            value += burst.sealDamageCount * weights.sealDamageBonus
        }

        val e = burst.explosionCount
        if (e > 0) {
            value += weights.explosionBase * e + weights.chainExtra * (e - 1)
        }

        // 공간 관리: 빈 칸에 새 스택을 만드는 것보다 기존 스택에 합치는 쪽을 선호.
        val emptyAfter = scratch.emptyCount()
        if (isPlacement) {
            if (placedOnEmpty) {
                value -= weights.emptyPlacePenalty(emptyAfter)
            } else {
                value += weights.existingStackBonus + weights.existingStackCountFactor * beforeCount
            }
        }

        // 미래 잠재력: 스택 누적도 + 인접 같은 색 쌍(파문 연쇄 준비).
        value += boardPotential(scratch, engine.config)

        // 연쇄 목표: 같은 색 연결 덩어리가 모두 9(또는 모두 8 이상)면 다음 폭발이 연쇄가 된다.
        value += chainComponentBonus(scratch, engine, weights)
        return value
    }

    /** 보드의 스택 잠재 가치(수량별 잠재 가치 + 인접 같은 색 쌍 보너스) 합계. */
    private fun boardPotential(board: Board, config: StageConfig): Double {
        var stackPotential = 0.0
        var pairPotential = 0.0
        for (i in 0 until Board.SIZE) {
            val ord = board.colorOrdinalAt(i)
            if (ord < 0) continue
            val c = board.countAt(i)
            val cellColor = TileColor.entries[ord]
            val boost = if (goalNeedsColor(config, cellColor)) weights.colorGoalStackBoost else 1.0
            stackPotential += weights.stackPotential[c] * boost
            for (j in Board.NEIGHBOR_INDICES[i]) {
                if (j <= i) continue
                if (board.colorOrdinalAt(j) != ord) continue
                pairPotential += weights.pairBonus(c, board.countAt(j))
            }
        }
        return stackPotential * weights.stackPotentialWeight + pairPotential * weights.pairPotentialWeight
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
