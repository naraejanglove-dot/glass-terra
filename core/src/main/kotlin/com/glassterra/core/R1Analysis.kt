package com.glassterra.core

/** R1 검증 지표 한 스테이지 묶음. 클리어율은 0~1. */
data class R1StageMetrics(
    val stage: Int,
    val title: String,
    val games: Int,
    // --- 정책 비교: 잘 생각하는 플레이(휴리스틱) vs 랜덤 vs 단순 탐욕 ---
    val heuristicClearRate: Double,
    val randomClearRate: Double,
    val simpleClearRate: Double,
    /** 클리어 판은 최종 점수(finalScore), 실패 판은 0으로 한 판당 평균 점수. */
    val heuristicAvgScore: Double,
    val randomAvgScore: Double,
    val simpleAvgScore: Double,
    /** 실패 판도 포함한 누적 폭발 점수(endScore) 평균. */
    val heuristicAvgEndScore: Double,
    // --- 선택의 폭 ---
    /** 한 수를 두기 전에 최선 수와 평가값 차이가 [R1Analysis.EFFECTIVE_MARGIN] 이내인 서로 다른 수의 평균 개수. */
    val avgEffectiveChoices: Double,
    /** 유효 선택지가 2개 이상인 결정의 비율. */
    val effectiveChoiceTwoPlusRate: Double,
    /** 최선 수와 차선 수의 평가값 차이 평균. */
    val avgBestSecondGap: Double,
    /** 평가된 서로 다른 합법 수(자리·색 기준 중복 제거)의 평균 개수. */
    val avgLegalChoices: Double,
    // --- 공간 긴장감 ---
    /** 판이 진행되는 동안의 평균 보드 점유율(채워진 칸 / 30칸). */
    val avgOccupancy: Double,
    /** 관측된 최고 점유율. */
    val peakOccupancy: Double,
    /** 한 수 두기 전에 빈 칸이 [R1Analysis.TIGHT_EMPTY_CELLS]개 이하인 결정의 비율. */
    val tightTurnRate: Double,
    /** 판이 끝날 때 평균 점유율. */
    val avgEndOccupancy: Double,
    // --- 운(셔플백) 민감도 ---
    /** 시드를 [R1Analysis.SEED_BLOCK_COUNT] 묶음으로 나눈 묶음별 클리어율의 표본 표준편차. */
    val seedBlockStd: Double,
    /** 가뭄 완화·목표색 중점 색(운 측정 기준). */
    val focusColors: List<TileColor>,
    /** 개장 부분 가방에서 기준 색이 가장 많이 낀(운 좋은) 판의 클리어율. 변별력이 없으면 null. */
    val luckyClearRate: Double?,
    /** 기준 색이 부분 가방에서 가장 빠진(운 나쁜) 판의 클리어율. */
    val unluckyClearRate: Double?,
    /** lucky − unlucky (%p 아님, 0~1 차이). 변별력이 없으면 null. */
    val luckSpread: Double?,
) {
    val heuristicVsRandomClearGap: Double get() = heuristicClearRate - randomClearRate
    val heuristicVsSimpleClearGap: Double get() = heuristicClearRate - simpleClearRate
    val heuristicVsRandomScoreGap: Double get() = heuristicAvgScore - randomAvgScore
    val heuristicVsSimpleScoreGap: Double get() = heuristicAvgScore - simpleAvgScore
}

/**
 * R1 퍼즐 재설계 검증 — "클리어율" 하나로는 재미·전략성을 알 수 없으므로 다음을 추가로 잰다.
 *
 * 1. **유효 선택지 수**: 결정 시점마다 [HeuristicPlayer.evaluateChoices] 로 모든 합법 수를 매기고,
 *    최선 수와의 평가값 차이가 [EFFECTIVE_MARGIN] 이내인 서로 다른 수의 개수를 센다.
 *    "어디에 놓을지" 고를 거리가 실제로 있는가.
 * 2. **선택의 중요성**: 같은 시드에서 [HeuristicPlayer] · [RandomPlayer] · [SimplePlayer] 를 돌려
 *    클리어율과 평균 점수를 비교한다.
 * 3. **공간 긴장감**: 수를 두기 전 보드 점유율(채워진 칸/30)과 빈 칸이 [TIGHT_EMPTY_CELLS]개 이하인 순간의 비율.
 * 4. **셔플백 운 민감도**: 시드 묶음별 클리어율 표준편차와, 개장 부분 가방에서 기준 색이 가장 많이 낀 판(운 좋음)과
 *    가장 빠진 판(운 나쁨)의 클리어율 차이.
 */
object R1Analysis {

    /** 최선 수와의 평가값 차이가 이 이내면 "그럴듯한 대안"으로 센다. 기본 폭발 점수 가치(250)의 약 40%. */
    const val EFFECTIVE_MARGIN = 100.0

    /** 빈 칸이 이 개수 이하면 "공간이 빡빡한 순간"으로 센다. (초기 18~22칸 = 빈 칸 8~12개) */
    const val TIGHT_EMPTY_CELLS = 10

    /** 시드 묶음 수. */
    const val SEED_BLOCK_COUNT = 20

    private const val RANDOM_MIX = -0x61c8864680b583ebL // 0x9E3779B97F4A7C15

    fun applyChoice(engine: GameEngine, choice: HeuristicPlayer.Choice): MoveResult = when {
        choice.useSunflower -> engine.useSunflower(choice.coord)
        choice.useScissors -> engine.useScissors(choice.coord)
        choice.useRefresh -> engine.useRefresh()
        else -> engine.place(choice.slot, choice.coord, choice.chosenColor)
    }

    /**
     * 같은 결과가 되는 수를 한 개로 접는다.
     * - 같은 색 타일이 다른 슬롯에 있어도 결과 보드는 같다 → (칸, 색) 기준으로 접는다.
     * - **빈 칸에 새 스택을 만드는 수**는 그 색 이웃 스택 구성(수량 목록)이 같으면 전략적으로 같은 선택으로 본다.
     *   (예: 고립된 빈 칸 20곳은 "새 스택 만들기" 1가지 선택지로 센다. 예전처럼 빈 칸이 많아
     *   똑같이 손해인 자리가 20개 넘게 "대안"으로 부풀려지는 것을 막는다.)
     */
    private fun dedupe(choices: List<HeuristicPlayer.Choice>, board: Board): List<HeuristicPlayer.Choice> {
        val seen = HashSet<String>()
        val out = ArrayList<HeuristicPlayer.Choice>(choices.size)
        for (c in choices) {
            val key = when {
                c.useSunflower -> "S${c.coord}"
                c.useScissors -> "X${c.coord}"
                c.useRefresh -> "R"
                else -> {
                    val color = c.chosenColor ?: c.color
                    if (board.isEmpty(c.coord)) {
                        val sig = Board.neighbors(c.coord)
                            .filter { board.colorAt(it) == color }
                            .map { board.countAt(it) }
                            .sorted()
                            .joinToString(",")
                        "E${color.ordinal}:$sig"
                    } else {
                        "P${c.coord}:${color.ordinal}"
                    }
                }
            }
            if (seen.add(key)) out += c
        }
        return out
    }

    private fun isPlayable(engine: GameEngine): Boolean =
        engine.state == GameState.IDLE || engine.state == GameState.TILE_SELECTED

    /** 운영체제·시드와 무관하게 결정적인 랜덤 플레이어 시드. */
    fun randomSeedFor(seed: Long): Long = seed * 6364136223846793005L + RANDOM_MIX

    /**
     * 운 측정 기준 색: 색 목표가 있으면 그 색, 없으면 **개장 트레이에 없어서 가방에서 뽑아 와야 하는
     * 임박한(8개 이상) 스택의 색**. 그런 색이 없으면 8개 이상 스택의 색, 그것도 없으면 가장 많이 쌓인 스택의 색.
     */
    fun focusColors(config: StageConfig): List<TileColor> {
        val goalColors = config.goals
            .filter { it.type == GoalType.COLOR_EXPLOSIONS }
            .mapNotNull { it.color }
            .distinct()
        if (goalColors.isNotEmpty()) return goalColors
        val trayColors = config.initialTray?.mapNotNull { it.color }?.toSet() ?: emptySet()
        val nearNotInTray = config.initialTiles
            .filter { it.count >= 8 && it.color !in trayColors }
            .map { it.color }.distinct()
        if (nearNotInTray.isNotEmpty()) return nearNotInTray
        val near = config.initialTiles.filter { it.count >= 8 }.map { it.color }.distinct()
        if (near.isNotEmpty()) return near
        val top = config.initialTiles.maxOfOrNull { it.count } ?: 0
        return config.initialTiles.filter { it.count == top }.map { it.color }.distinct()
    }

    /**
     * 개장 가방 운 지수: 한 판에서 플레이어가 받는 타일 수만큼 셔플백을 뽑았을 때,
     * 기준 색들이 "부분 가방(4색 한 바퀴를 채 못 채운 나머지)"에 몇 번 끼었는지.
     * 0에 가까울수록 기준 색 공급이 최소(운 나쁨), 클수록 최대(운 좋음).
     */
    fun openingLuck(config: StageConfig, seed: Long, focus: List<TileColor>): Int {
        val draws = config.moves + if (config.initialTray == null) 3 else 0
        val gen = TileGenerator(
            seed = seed,
            prismRate = 0.0,
            droughtGuardColors = config.droughtGuardColors,
            droughtGuardMaxGap = config.droughtGuardMaxGap,
        )
        val boardColors = config.createBoard().presentColors()
        val counts = IntArray(TileColor.entries.size)
        repeat(draws) { counts[gen.draw(boardColors).ordinal]++ }
        val full = draws / 4
        return focus.sumOf { counts[it.ordinal] - full }
    }

    private class HeurTally {
        var decisions = 0L
        var legalSum = 0L
        var effectiveSum = 0L
        var effectiveTwoPlus = 0L
        var gapSum = 0.0
        var gapCount = 0L
        var occupancySum = 0L
        var peakOccupancy = 0
        var tightTurns = 0L
        var endOccupancySum = 0L
        var clears = 0
        var scoreSum = 0.0
        var endScoreSum = 0.0
        var luckyGames = 0
        var luckyClears = 0
        var unluckyGames = 0
        var unluckyClears = 0
        val blockClears = IntArray(SEED_BLOCK_COUNT)
        val blockGames = IntArray(SEED_BLOCK_COUNT)
    }

    fun analyzeStage(
        config: StageConfig,
        games: Int = Simulator.DEFAULT_GAMES_PER_STAGE,
        baseSeed: Long = 2026L,
    ): R1StageMetrics {
        val heuristic = HeuristicPlayer()
        val random = RandomPlayer(0L)
        val simple = SimplePlayer()
        val focus = focusColors(config)
        val t = HeurTally()

        // 기준 색 운 좋음/나쁨의 경계를 먼저 구한다(시드만으로 결정되는 값).
        val lucks = IntArray(games) { i ->
            openingLuck(config, Simulator.seedFor(baseSeed, config.stage, i), focus)
        }
        val minLuck = lucks.minOrNull() ?: 0
        val maxLuck = lucks.maxOrNull() ?: 0

        var randomClears = 0
        var randomScore = 0.0
        var simpleClears = 0
        var simpleScore = 0.0

        for (i in 0 until games) {
            val seed = Simulator.seedFor(baseSeed, config.stage, i)
            val luck = lucks[i]
            val luckLucky = maxLuck > minLuck && luck == maxLuck
            val luckUnlucky = maxLuck > minLuck && luck == minLuck

            // ---- 휴리스틱 판 (지표 계측) ----
            val engine = GameEngine(config, seed, firstClear = false)
            var guard = 0
            val maxSteps = config.moves * 2 + config.scissorStart + config.refreshStart + 40
            while (engine.state != GameState.CLEARED && engine.state != GameState.FAILED && guard++ <= maxSteps) {
                val occupied = Rules.BOARD_SIZE - engine.board.emptyCount()
                t.occupancySum += occupied
                if (occupied > t.peakOccupancy) t.peakOccupancy = occupied
                if (Rules.BOARD_SIZE - occupied <= TIGHT_EMPTY_CELLS) t.tightTurns++

                val all = dedupe(heuristic.evaluateChoices(engine), engine.board)
                if (all.isEmpty()) break
                t.decisions++
                t.legalSum += all.size
                var bestValue = Double.NEGATIVE_INFINITY
                var secondValue = Double.NEGATIVE_INFINITY
                var bestChoice: HeuristicPlayer.Choice? = null
                for (c in all) {
                    if (c.value > bestValue) {
                        secondValue = bestValue
                        bestValue = c.value
                        bestChoice = c
                    } else if (c.value > secondValue) {
                        secondValue = c.value
                    }
                }
                val effective = all.count { it.value >= bestValue - EFFECTIVE_MARGIN }
                t.effectiveSum += effective
                if (effective >= 2) t.effectiveTwoPlus++
                // 목표를 한 번에 다 채우는(=1e6 보너스) 결정은 차이가 압도적이라 평균에서 뺀다.
                if (secondValue > Double.NEGATIVE_INFINITY && bestValue < 500_000.0) {
                    t.gapSum += (bestValue - secondValue)
                    t.gapCount++
                }

                val result = applyChoice(engine, bestChoice!!)
                check(result.accepted) { "휴리스틱이 고른 수가 거부되었습니다: ${result.rejection}" }
            }
            t.endOccupancySum += Rules.BOARD_SIZE - engine.board.emptyCount()
            val cleared = engine.state == GameState.CLEARED
            if (cleared) {
                t.clears++
                t.scoreSum += engine.finalScore ?: 0
            }
            t.endScoreSum += engine.score
            val block = (i.toLong() * SEED_BLOCK_COUNT / games).toInt().coerceIn(0, SEED_BLOCK_COUNT - 1)
            t.blockGames[block]++
            if (cleared) t.blockClears[block]++
            if (luckLucky) {
                t.luckyGames++
                if (cleared) t.luckyClears++
            } else if (luckUnlucky) {
                t.unluckyGames++
                if (cleared) t.unluckyClears++
            }

            // ---- 비교군: 랜덤·단순 탐욕 ----
            val r = Simulator.playOne(config, seed, RandomPlayer(randomSeedFor(seed)))
            if (r.outcome == GameRecord.Outcome.CLEARED) {
                randomClears++
                randomScore += r.finalScore ?: 0
            }
            val s = Simulator.playOne(config, seed, simple)
            if (s.outcome == GameRecord.Outcome.CLEARED) {
                simpleClears++
                simpleScore += s.finalScore ?: 0
            }
        }

        // 시드 묶음별 클리어율 표본 표준편차
        val rates = (0 until SEED_BLOCK_COUNT).filter { t.blockGames[it] > 0 }
            .map { t.blockClears[it].toDouble() / t.blockGames[it] }
        val meanRate = rates.average()
        val blockStd = if (rates.size < 2) 0.0 else
            kotlin.math.sqrt(rates.sumOf { (it - meanRate) * (it - meanRate) } / (rates.size - 1))

        val luckyRate = if (t.luckyGames > 0) t.luckyClears.toDouble() / t.luckyGames else null
        val unluckyRate = if (t.unluckyGames > 0) t.unluckyClears.toDouble() / t.unluckyGames else null
        val spread = if (luckyRate != null && unluckyRate != null) luckyRate - unluckyRate else null

        val d = t.decisions.coerceAtLeast(1)
        return R1StageMetrics(
            stage = config.stage,
            title = config.title,
            games = games,
            heuristicClearRate = t.clears.toDouble() / games,
            randomClearRate = randomClears.toDouble() / games,
            simpleClearRate = simpleClears.toDouble() / games,
            heuristicAvgScore = t.scoreSum / games,
            randomAvgScore = randomScore / games,
            simpleAvgScore = simpleScore / games,
            heuristicAvgEndScore = t.endScoreSum / games,
            avgEffectiveChoices = t.effectiveSum.toDouble() / d,
            effectiveChoiceTwoPlusRate = t.effectiveTwoPlus.toDouble() / d,
            avgBestSecondGap = if (t.gapCount == 0L) 0.0 else t.gapSum / t.gapCount,
            avgLegalChoices = t.legalSum.toDouble() / d,
            avgOccupancy = t.occupancySum.toDouble() / d / Rules.BOARD_SIZE,
            peakOccupancy = t.peakOccupancy.toDouble() / Rules.BOARD_SIZE,
            tightTurnRate = t.tightTurns.toDouble() / d,
            avgEndOccupancy = t.endOccupancySum.toDouble() / games / Rules.BOARD_SIZE,
            seedBlockStd = blockStd,
            focusColors = focus,
            luckyClearRate = luckyRate,
            unluckyClearRate = unluckyRate,
            luckSpread = spread,
        )
    }

    fun analyzeAll(
        stages: List<StageConfig>,
        games: Int = Simulator.DEFAULT_GAMES_PER_STAGE,
        baseSeed: Long = 2026L,
    ): List<R1StageMetrics> = stages.map { analyzeStage(it, games, baseSeed) }

    private fun pct(v: Double): String = "%.1f%%".format(v * 100)

    /** R1 전략성 지표 표. */
    fun markdownTable(rows: List<R1StageMetrics>): String = buildString {
        appendLine("| 스테이지 | 이름 | 휴리스틱 클리어 | 랜덤 클리어 | 단순 클리어 | 휴리스틱 점수 | 랜덤 점수 | 단순 점수 | 유효 선택지 | 2개+ 비율 | 최선−차선 | 평균 점유율 | 최고 점유율 | 빈칸≤${TIGHT_EMPTY_CELLS} 비율 | 시드 블록 편차 | 운 좋음/나쁨 (차이) |")
        appendLine("|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|")
        for (r in rows) {
            append("| ${r.stage} | ${r.title} | ${pct(r.heuristicClearRate)} | ${pct(r.randomClearRate)} | ${pct(r.simpleClearRate)} | ")
            append("${"%.0f".format(r.heuristicAvgScore)} | ${"%.0f".format(r.randomAvgScore)} | ${"%.0f".format(r.simpleAvgScore)} | ")
            append("${"%.2f".format(r.avgEffectiveChoices)} | ${pct(r.effectiveChoiceTwoPlusRate)} | ${"%.0f".format(r.avgBestSecondGap)} | ")
            append("${pct(r.avgOccupancy)} | ${pct(r.peakOccupancy)} | ${pct(r.tightTurnRate)} | ")
            append("${"%.1f".format(r.seedBlockStd * 100)}%p | ")
            val lr = r.luckyClearRate
            val ur = r.unluckyClearRate
            if (lr == null || ur == null) append("—") else append("${pct(lr)} / ${pct(ur)} (${"%+.1f".format(r.luckSpread!! * 100)}%p)")
            appendLine(" |")
        }
    }

    /** 정책 격차 요약 표. */
    fun gapTable(rows: List<R1StageMetrics>): String = buildString {
        appendLine("| 스테이지 | 이름 | 휴리스틱−랜덤 클리어 | 휴리스틱−단순 클리어 | 휴리스틱−랜덤 점수 | 휴리스틱−단순 점수 | 기준 색(운) |")
        appendLine("|---|---|---:|---:|---:|---:|---|")
        for (r in rows) {
            append("| ${r.stage} | ${r.title} | ")
            append("${"%+.1f".format(r.heuristicVsRandomClearGap * 100)}%p | ${"%+.1f".format(r.heuristicVsSimpleClearGap * 100)}%p | ")
            append("${"%+.0f".format(r.heuristicVsRandomScoreGap)} | ${"%+.0f".format(r.heuristicVsSimpleScoreGap)} | ")
            append(r.focusColors.joinToString("·") { it.labelKo })
            appendLine(" |")
        }
    }
}
