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
) {
    val clearRate: Double get() = clears.toDouble() / games
    val blockRate: Double get() = blockedFails.toDouble() / games
    val movesFailRate: Double get() = movesFails.toDouble() / games
    val chainRate: Double get() = gamesWithChain.toDouble() / games
    val avgMovesCleared: Double get() = if (clears == 0) 0.0 else clearedMovesUsed.toDouble() / clears
    val avgMovesAll: Double get() = totalMovesUsed.toDouble() / games
    val avgChainBursts: Double get() = chainBurstsTotal.toDouble() / games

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
 * 스테이지 1~10 자동 플레이 시뮬레이터 (규칙 v1 14장).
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
        player: HeuristicPlayer = HeuristicPlayer(),
    ): GameRecord {
        val engine = GameEngine(config, seed, firstClear = false)
        var guard = 0
        while (engine.state != GameState.CLEARED && engine.state != GameState.FAILED && guard++ <= config.moves + 2) {
            val choice = player.chooseMove(engine) ?: break
            val result = engine.place(choice.slot, choice.coord)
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
        )
    }

    fun runStage(
        config: StageConfig,
        games: Int = DEFAULT_GAMES_PER_STAGE,
        baseSeed: Long = 2026L,
        player: HeuristicPlayer = HeuristicPlayer(),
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
        val scores = ArrayList<Int>()
        for (i in 0 until games) {
            val rec = playOne(config, seedFor(baseSeed, config.stage, i), player)
            totalMoves += rec.movesUsed
            if (rec.chainBursts > 0) withChain++
            chainBursts += rec.chainBursts
            if (rec.maxChain > maxChain) maxChain = rec.maxChain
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
        )
    }

    fun runAll(
        stages: List<StageConfig>,
        games: Int = DEFAULT_GAMES_PER_STAGE,
        baseSeed: Long = 2026L,
        player: HeuristicPlayer = HeuristicPlayer(),
    ): List<StageStats> = stages.map { runStage(it, games, baseSeed, player) }

    /** 목표 커브(클리어율) 구간. */
    fun targetBand(stage: Int): ClosedFloatingPointRange<Double> = when (stage) {
        in 1..4 -> 0.95..1.0
        in 5..8 -> 0.80..0.90
        else -> 0.65..0.80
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
