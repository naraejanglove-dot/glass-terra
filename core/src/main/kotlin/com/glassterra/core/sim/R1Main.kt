package com.glassterra.core.sim

import com.glassterra.core.GoalType
import com.glassterra.core.R1Analysis
import com.glassterra.core.SimplePlayer
import com.glassterra.core.Simulator
import com.glassterra.core.StageCatalog

/**
 * R1 퍼즐 재설계 검증 CLI: 스테이지 1~10의 전략성 지표(유효 선택지·정책 격차·점유율·가뭄 운 민감도)를 출력한다.
 *
 * 사용: ./gradlew :core:r1                 (기본 스테이지당 1,000판)
 *       ./gradlew :core:r1 -Pgames=2000
 */
fun main(args: Array<String>) {
    val games = args.getOrNull(0)?.toIntOrNull() ?: Simulator.DEFAULT_GAMES_PER_STAGE
    val baseSeed = args.getOrNull(1)?.toLongOrNull() ?: 2026L
    val all = StageCatalog.loadDefault().filter { it.stage in 1..10 }
    if (args.getOrNull(2) == "sweep") {
        // 이동 수 민감도: 스테이지별로 moves 를 바꿔 가며 휴리스틱/단순 클리어율을 본다(밸런스 조정용).
        for (cfg in all) {
            val minMoves = cfg.goals.filter { it.type != GoalType.MAX_CHAIN }.maxOfOrNull { it.target } ?: 1
            val line = StringBuilder("stage ${cfg.stage}:")
            for (m in maxOf(minMoves, 3)..12) {
                val c = cfg.copy(moves = m)
                val h = Simulator.runStage(c, games = 300, baseSeed = baseSeed)
                val sp = Simulator.runStage(c, games = 300, baseSeed = baseSeed, player = SimplePlayer())
                line.append(" m$m=${"%.0f".format(h.clearRate * 100)}/${"%.0f".format(sp.clearRate * 100)}")
            }
            println(line)
        }
        return
    }
    if (args.getOrNull(2) == "guard") {
        // 목표 색 가뭄 완화 옵션 A/B: 기준 색에 maxGap 4·5 를 걸었을 때와 안 걸었을 때.
        println("## 가뭄 완화 옵션 A/B (스테이지 1~10: 기준 색, 스테이지 27: 골드)")
        println("| 스테이지 | 기준 색 | 끔 클리어 | gap4 클리어 | gap5 클리어 | 끔 | 운 좋음/나쁨 | gap4 | 운 좋음/나쁨 |")
        println("|---|---|---:|---:|---:|---:|---|---:|---|")
        for (cfg in all) {
            val focus = R1Analysis.focusColors(cfg)
            val base = R1Analysis.analyzeStage(cfg, games = games, baseSeed = baseSeed)
            val g4 = R1Analysis.analyzeStage(cfg.copy(droughtGuardColors = focus, droughtGuardMaxGap = 4), games = games, baseSeed = baseSeed)
            val g5 = R1Analysis.analyzeStage(cfg.copy(droughtGuardColors = focus, droughtGuardMaxGap = 5), games = games, baseSeed = baseSeed)
            fun luck(r: com.glassterra.core.R1StageMetrics) = if (r.luckSpread == null) "—" else "${"%.1f".format(r.luckSpread * 100)}%p"
            println("| ${cfg.stage} | ${focus.joinToString("·") { it.labelKo }} | ${"%.1f".format(base.heuristicClearRate * 100)}% | ${"%.1f".format(g4.heuristicClearRate * 100)}% | ${"%.1f".format(g5.heuristicClearRate * 100)}% | ${luck(base)} | ${luck(g4)} |")
        }
        val s27 = StageCatalog.loadDefault().first { it.stage == 27 }
        for (gap in listOf(0, 3, 4, 5, 6)) {
            val c = if (gap == 0) s27 else s27.copy(droughtGuardColors = listOf(com.glassterra.core.TileColor.GOLD), droughtGuardMaxGap = gap)
            val r = R1Analysis.analyzeStage(c, games = games, baseSeed = baseSeed)
            val luckText = if (r.luckSpread == null) "—" else "${"%.1f".format(r.luckSpread * 100)}%p"
            println("stage27 gap=$gap clear=${"%.1f".format(r.heuristicClearRate * 100)}% luck=$luckText blockStd=${"%.1f".format(r.seedBlockStd * 100)}%p")
        }
        return
    }
    val started = System.currentTimeMillis()
    val rows = R1Analysis.analyzeAll(all, games = games, baseSeed = baseSeed)
    val elapsed = (System.currentTimeMillis() - started) / 1000.0
    println("GLASS TERRA R1 검증 — 스테이지 1~10 × ${games}판, 기본 시드 $baseSeed, ${"%.1f".format(elapsed)}초")
    println()
    println("## 전략성 지표")
    println()
    println(R1Analysis.markdownTable(rows))
    println("## 선택의 중요성 (휴리스틱 vs 랜덤/단순)")
    println()
    println(R1Analysis.gapTable(rows))
    val stats = Simulator.runAll(all, games = games, baseSeed = baseSeed)
    println()
    println("## 기믹 사용·연쇄·별 (휴리스틱)")
    println()
    println("| 스테이지 | 평균 이동(클리어) | 연쇄 발생률 | 최대 연쇄 | 판당 연쇄 폭발 | 봉인 해제 | 태양꽃 사용 | 프리즘 배치 | 2★ 이상 / 3★ |")
    println("|---|---:|---:|---:|---:|---:|---:|---:|---:|")
    for (s in stats) {
        println("| ${s.stage} | ${"%.1f".format(s.avgMovesCleared)} | ${"%.1f".format(s.chainRate * 100)}% | ${s.maxChainObserved} | " +
            "${"%.2f".format(s.avgChainBursts)} | ${"%.2f".format(s.avgSealsBroken)} | ${"%.2f".format(s.avgSunflowersUsed)} | " +
            "${"%.2f".format(s.avgPrismPlaced)} | ${"%.1f".format(s.twoStarRateAmongClears * 100)}% / ${"%.1f".format(s.threeStarRateAmongClears * 100)}% |")
    }
}
