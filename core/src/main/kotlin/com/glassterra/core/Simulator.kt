package com.glassterra.core

/** 한 판의 결과. */
data class GameRecord(
    val stage: Int,
    val seed: Long,
    val outcome: Outcome,
    val movesUsed: Int,
    val finalScore: Int?,
    val stars: Int,
    val totalExplosions: Int,
    val chainBursts: Int,
    val maxChain: Int,
    /** 봉인된 유리 해제 수 (Phase 2). */
    val sealsBroken: Int = 0,
    /** 태양꽃 타일 사용 횟수 (Phase 2). */
    val sunflowersUsed: Int = 0,
    /** 프리즘 타일 배치 횟수 (Phase 2). */
    val prismPlaced: Int = 0,
    /** 가위 사용 횟수 (Phase 3). */
    val scissorsUsed: Int = 0,
    /** 트레이 새로고침 사용 횟수 (Phase 3). */
    val refreshesUsed: Int = 0,
    /** 판 종료 시점의 누적 폭발 점수(클리어 보너스 전, R1 점수 비교용). */
    val endScore: Int = 0,
) {
    enum class Outcome { CLEARED, FAILED_MOVES, FAILED_BLOCKED, STUCK }
}

/** 스테이지 한 개를 N판 돌린 집계. */
data class StageStats(
    val stage: Int,
    val title: String,
    val games: Int,
    val clears: Int,
    val movesFails: Int,
    val blockedFails: Int,
    val stuck: Int,
    val totalMovesUsed: Long,
    val clearedMovesUsed: Long,
    val gamesWithChain: Int,
    val chainBurstsTotal: Long,
    val maxChainObserved: Int,
    val clearedFinalScores: List<Int>,
    val star2Score: Int,
    val star3Score: Int,
    /** 판당 봉인 해제 수 (전체 판 기준). */
    val sealsBrokenTotal: Long = 0,
    /** 판당 태양꽃 사용 수 (전체 판 기준). */
    val sunflowersUsedTotal: Long = 0,
    /** 판당 프리즘 배치 수 (전체 판 기준). */
    val prismPlacedTotal: Long = 0,
    /** 판당 가위 사용 수 (전체 판 기준). */
    val scissorsUsedTotal: Long = 0,
    /** 판당 새로고침 사용 수 (전체 판 기준). */
    val refreshesUsedTotal: Long = 0,
) {
    val clearRate: Double get() = clears.toDouble() / games
    val blockRate: Double get() = blockedFails.toDouble() / games
    val movesFailRate: Double get() = movesFails.toDouble() / games
    val chainRate: Double get() = gamesWithChain.toDouble() / games
    val avgMovesCleared: Double get() = if (clears == 0) 0.0 else clearedMovesUsed.toDouble() / clears
    val avgMovesAll: Double get() = totalMovesUsed.toDouble() / games
    val avgChainBursts: Double get() = chainBurstsTotal.toDouble() / games
    val avgSealsBroken: Double get() = sealsBrokenTotal.toDouble() / games
    val avgSunflowersUsed: Double get() = sunflowersUsedTotal.toDouble() / games
    val avgPrismPlaced: Double get() = prismPlacedTotal.toDouble() / games
    val avgScissorsUsed: Double get() = scissorsUsedTotal.toDouble() / games
    val avgRefreshesUsed: Double get() = refreshesUsedTotal.toDouble() / games

    /** 클리어한 판 중 별 2개 이상을 받은 비율. */
    val twoStarRateAmongClears: Double
        get() = if (clears == 0) 0.0 else clearedFinalScores.count { it >= star2Score }.toDouble() / clears

    /** 클리어한 판 중 별 3개를 받은 비율. */
    val threeStarRateAmongClears: Double
        get() = if (clears == 0) 0.0 else clearedFinalScores.count { it >= star3Score }.toDouble() / clears

    fun percentile(p: Double): Int {
        if (clearedFinalScores.isEmpty()) return 0
        val sorted = clearedFinalScores.sorted()
        val idx = ((sorted.size - 1) * p).toInt().coerceIn(0, sorted.size - 1)
        return sorted[idx]
    }
}

/**
 * 스테이지 1~15 자동 플레이 시뮬레이터 (규칙 v1 15장 + Phase 2).
 *
 * 각 판은 시드가 고정된 새 [GameEngine] 에서 [HeuristicPlayer] 가 합법 수를 골라 끝까지 둔다.
 */
object Simulator {

    const val DEFAULT_GAMES_PER_STAGE = 1_000

    /** 스테이지 분리용 시드 계수(서로 겹치지 않게). */
    private const val STAGE_SEED_STRIDE = 1_000_003L

    fun seedFor(baseSeed: Long, stage: Int, gameIndex: Int): Long =
        baseSeed + stage * STAGE_SEED_STRIDE + gameIndex

    fun playOne(
        config: StageConfig,
        seed: Long,
        player: MovePlayer = HeuristicPlayer(),
    ): GameRecord {
        val engine = GameEngine(config, seed, firstClear = false)
        var guard = 0
        val maxSteps = config.moves * 2 + config.scissorStart + config.refreshStart + 40
        while (engine.state != GameState.CLEARED && engine.state != GameState.FAILED && guard++ <= maxSteps) {
            val choice = player.chooseMove(engine) ?: break
            val result = when {
                choice.useSunflower -> engine.useSunflower(choice.coord)
                choice.useScissors -> engine.useScissors(choice.coord)
                choice.useRefresh -> engine.useRefresh()
                else -> engine.place(choice.slot, choice.coord, choice.chosenColor)
            }
            check(result.accepted) { "휴리스틱이 고른 수가 거부되었습니다: ${result.rejection}" }
        }
        val outcome = when {
            engine.state == GameState.CLEARED -> GameRecord.Outcome.CLEARED
            engine.state == GameState.FAILED && engine.failReason == FailReason.BOARD_BLOCKED ->
                GameRecord.Outcome.FAILED_BLOCKED
            engine.state == GameState.FAILED -> GameRecord.Outcome.FAILED_MOVES
            else -> GameRecord.Outcome.STUCK
        }
        return GameRecord(
            stage = config.stage,
            seed = seed,
            outcome = outcome,
            movesUsed = engine.movesUsed,
            finalScore = engine.finalScore,
            stars = engine.stars,
            totalExplosions = engine.totalExplosions,
            chainBursts = engine.chainBursts,
            maxChain = engine.maxChain,
            sealsBroken = engine.sealsBroken,
            sunflowersUsed = engine.sunflowersUsed,
            prismPlaced = engine.prismTilesPlaced,
            scissorsUsed = engine.scissorsUsed,
            refreshesUsed = engine.refreshesUsed,
            endScore = engine.score,
        )
    }

    fun runStage(
        config: StageConfig,
        games: Int = DEFAULT_GAMES_PER_STAGE,
        baseSeed: Long = 2026L,
        player: MovePlayer = HeuristicPlayer(),
    ): StageStats {
        var clears = 0
        var movesFails = 0
        var blockedFails = 0
        var stuck = 0
        var totalMoves = 0L
        var clearedMoves = 0L
        var withChain = 0
        var chainBursts = 0L
        var maxChain = 0
        var sealsBroken = 0L
        var sunflowersUsed = 0L
        var prismPlaced = 0L
        var scissorsUsed = 0L
        var refreshesUsed = 0L
        val scores = ArrayList<Int>()
        for (i in 0 until games) {
            val rec = playOne(config, seedFor(baseSeed, config.stage, i), player)
            totalMoves += rec.movesUsed
            if (rec.chainBursts > 0) withChain++
            chainBursts += rec.chainBursts
            if (rec.maxChain > maxChain) maxChain = rec.maxChain
            sealsBroken += rec.sealsBroken
            sunflowersUsed += rec.sunflowersUsed
            prismPlaced += rec.prismPlaced
            scissorsUsed += rec.scissorsUsed
            refreshesUsed += rec.refreshesUsed
            when (rec.outcome) {
                GameRecord.Outcome.CLEARED -> {
                    clears++
                    clearedMoves += rec.movesUsed
                    scores += rec.finalScore ?: 0
                }
                GameRecord.Outcome.FAILED_MOVES -> movesFails++
                GameRecord.Outcome.FAILED_BLOCKED -> blockedFails++
                GameRecord.Outcome.STUCK -> stuck++
            }
        }
        return StageStats(
            stage = config.stage,
            title = config.title,
            games = games,
            clears = clears,
            movesFails = movesFails,
            blockedFails = blockedFails,
            stuck = stuck,
            totalMovesUsed = totalMoves,
            clearedMovesUsed = clearedMoves,
            gamesWithChain = withChain,
            chainBurstsTotal = chainBursts,
            maxChainObserved = maxChain,
            clearedFinalScores = scores,
            star2Score = config.star2Score,
            star3Score = config.star3Score,
            sealsBrokenTotal = sealsBroken,
            sunflowersUsedTotal = sunflowersUsed,
            prismPlacedTotal = prismPlaced,
            scissorsUsedTotal = scissorsUsed,
            refreshesUsedTotal = refreshesUsed,
        )
    }

    fun runAll(
        stages: List<StageConfig>,
        games: Int = DEFAULT_GAMES_PER_STAGE,
        baseSeed: Long = 2026L,
        player: MovePlayer = HeuristicPlayer(),
    ): List<StageStats> = stages.map { runStage(it, games, baseSeed, player) }

    /**
     * 목표 커브(클리어율) 구간.
     *
     * R1(2026-12-21)에서 스테이지 1~10을 "계획대로 두면 운과 무관하게 클리어되는 퍼즐"로 재설계했다.
     * 예전처럼 셔플백 부분 가방에 목표 색이 끼는지(보장 수량+1)로 65~90%를 맞추지 않고,
     * 휴리스틱(계획대로 두는 플레이)은 85% 이상 안정적으로 클리어하고 그보다 단순·랜덤 플레이는 크게 떨어지는지를 본다.
     * - 1~2(기본 배치·폭발): 95~100% · 3~6(연쇄·봉인·공간): 90~100% · 7~10(프리즘·태양꽃·복합): 85~100%
     * - 11~30 은 기존 목표 커브 유지:
     *   11(프리즘 입문): 80~92% · 12(태양꽃 입문): 70~92% · 13~15(봉인·종합): 65~85%
     *   16~20(부스터·종합): 70~88% · 21~30(Phase 4 겨울 온실·종합): 65~88%.
     */
    fun targetBand(stage: Int): ClosedFloatingPointRange<Double> = when (stage) {
        in 1..2 -> 0.95..1.0
        in 3..6 -> 0.90..1.0
        in 7..10 -> 0.85..1.0
        11 -> 0.80..0.92
        12 -> 0.70..0.92
        in 13..15 -> 0.65..0.85
        in 16..20 -> 0.70..0.88
        in 21..30 -> 0.65..0.88
        else -> 0.65..0.88
    }

    /** 클리어율이 목표 구간 안인가. */
    fun isInTargetBand(stage: Int, clearRate: Double): Boolean {
        val band = targetBand(stage)
        return clearRate >= band.start && clearRate <= band.endInclusive + 1e-9
    }

    private fun pct(v: Double): String = "%.1f%%".format(v * 100)

    /** 최종 보고·문서에 그대로 붙일 마크다운 표. */
    fun markdownTable(stats: List<StageStats>): String = buildString {
        appendLine("| 스테이지 | 이름 | 클리어율 | 평균 이동(클리어) | 이동 소진 실패 | 보드 막힘률 | 연쇄 발생률 | 판당 연쇄 폭발 | 최대 연쇄 | 2★ 이상/3★(클리어 중) |")
        appendLine("|---|---|---:|---:|---:|---:|---:|---:|---:|---:|")
        for (s in stats) {
            append("| ${s.stage} | ${s.title} | ${pct(s.clearRate)} | ")
            append("%.1f | ".format(s.avgMovesCleared))
            append("${pct(s.movesFailRate)} | ")
            append("${pct(s.blockRate)} | ")
            append("${pct(s.chainRate)} | ")
            append("%.2f | ".format(s.avgChainBursts))
            append("${s.maxChainObserved} | ")
            append("${pct(s.twoStarRateAmongClears)} / ${pct(s.threeStarRateAmongClears)} |")
            appendLine()
        }
    }

    /** Phase 2 기믹(프리즘·태양꽃·봉인) 사용 지표 표. */
    fun phase2Table(stats: List<StageStats>): String = buildString {
        appendLine("| 스테이지 | 프리즘 배치(판당) | 태양꽃 사용(판당) | 봉인 해제(판당) |")
        appendLine("|---|---:|---:|---:|")
        for (s in stats) {
            if (s.stage < 11 || s.stage > 15) continue
            append("| ${s.stage} | ${"%.2f".format(s.avgPrismPlaced)} | ${"%.2f".format(s.avgSunflowersUsed)} | ${"%.2f".format(s.avgSealsBroken)} |")
            appendLine()
        }
    }

    /** Phase 3 기믹(가위·새로고침·태양꽃·프리즘·봉인) 지표 표 — 16~20 스테이지. */
    fun phase3Table(stats: List<StageStats>): String = buildString {
        appendLine("| 스테이지 | 가위 사용(판당) | 새로고침 사용(판당) | 태양꽃 사용(판당) | 봉인 해제(판당) | 프리즘 배치(판당) |")
        appendLine("|---|---:|---:|---:|---:|---:|")
        for (s in stats) {
            if (s.stage < 16 || s.stage > 20) continue
            append("| ${s.stage} | ${"%.2f".format(s.avgScissorsUsed)} | ${"%.2f".format(s.avgRefreshesUsed)} | ")
            append("${"%.2f".format(s.avgSunflowersUsed)} | ${"%.2f".format(s.avgSealsBroken)} | ${"%.2f".format(s.avgPrismPlaced)} |")
            appendLine()
        }
    }

    /** Phase 4 기믹 지표 표 — 21~30 스테이지(겨울 온실). */
    fun phase4Table(stats: List<StageStats>): String = buildString {
        appendLine("| 스테이지 | 가위 사용(판당) | 새로고침 사용(판당) | 태양꽃 사용(판당) | 봉인 해제(판당) | 프리즘 배치(판당) |")
        appendLine("|---|---:|---:|---:|---:|---:|")
        for (s in stats) {
            if (s.stage < 21) continue
            append("| ${s.stage} | ${"%.2f".format(s.avgScissorsUsed)} | ${"%.2f".format(s.avgRefreshesUsed)} | ")
            append("${"%.2f".format(s.avgSunflowersUsed)} | ${"%.2f".format(s.avgSealsBroken)} | ${"%.2f".format(s.avgPrismPlaced)} |")
            appendLine()
        }
    }

    /** 별 기준점 조정용 점수 분포(클리어한 판의 최종 점수). */
    fun scoreDistributionReport(stats: List<StageStats>): String = buildString {
        appendLine("| 스테이지 | 최소 | P25 | P50 | P75 | P90 | 최대 | 점수 분포(점수×판수) | star2 | star3 |")
        appendLine("|---|---:|---:|---:|---:|---:|---:|---|---:|---:|")
        for (s in stats) {
            val sorted = s.clearedFinalScores.sorted()
            val hist = sorted.groupingBy { it }.eachCount().toSortedMap()
                .entries.joinToString(", ") { "${it.key}×${it.value}" }
            append("| ${s.stage} | ${sorted.firstOrNull() ?: 0} | ${s.percentile(0.25)} | ${s.percentile(0.5)} | ")
            append("${s.percentile(0.75)} | ${s.percentile(0.9)} | ${sorted.lastOrNull() ?: 0} | ")
            append("$hist | ${s.star2Score} | ${s.star3Score} |")
            appendLine()
        }
    }
}
