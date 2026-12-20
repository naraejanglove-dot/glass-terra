package com.glassterra.core.sim

import com.glassterra.core.Simulator
import com.glassterra.core.StageCatalog

/**
 * CLI 시뮬레이터: 스테이지 1~10 각 N판(기본 1,000판)을 자동 플레이하고 결과 표를 출력한다.
 *
 * 사용: ./gradlew :core:simulate            (기본 1,000판)
 *       ./gradlew :core:simulate -Pgames=2000
 * 또는 직접 실행: java -cp ... com.glassterra.core.sim.SimulatorMainKt [판수] [기본시드] [스테이지번호]
 *   스테이지 번호를 주면 그 스테이지만 돌린다(밸런스 조정용).
 */
fun main(args: Array<String>) {
    val games = args.getOrNull(0)?.toIntOrNull() ?: Simulator.DEFAULT_GAMES_PER_STAGE
    val baseSeed = args.getOrNull(1)?.toLongOrNull() ?: 2026L
    val onlyStage = args.getOrNull(2)?.toIntOrNull()
    val allStages = StageCatalog.loadDefault()
    val stages = if (onlyStage != null) allStages.filter { it.stage == onlyStage } else allStages
    val started = System.currentTimeMillis()
    val stats = Simulator.runAll(stages, games = games, baseSeed = baseSeed)
    val elapsed = (System.currentTimeMillis() - started) / 1000.0

    println("GLASS TERRA 규칙 v1 시뮬레이션 — 스테이지 ${stages.first().stage}~${stages.last().stage}, 스테이지당 ${games}판, 기본 시드 ${baseSeed}")
    println("총 ${stages.size * games}판, ${"%.1f".format(elapsed)}초")
    println()
    println("## 클리어율·이동·막힘·연쇄")
    println()
    println(Simulator.markdownTable(stats))
    println("## 클리어 최종 점수 분포 (별 기준점 조정용)")
    println()
    println(Simulator.scoreDistributionReport(stats))
    println("## Phase 2 기믹 지표 (스테이지 11~15)")
    println()
    println(Simulator.phase2Table(stats))
    println("## Phase 3 기믹 지표 (스테이지 16~20)")
    println()
    println(Simulator.phase3Table(stats))
    println("## Phase 4 기믹 지표 (스테이지 21~30)")
    println()
    println(Simulator.phase4Table(stats))
    println("## 목표 커브 대비")
    println()
    for (s in stats) {
        val band = Simulator.targetBand(s.stage)
        val ok = Simulator.isInTargetBand(s.stage, s.clearRate)
        println("- 스테이지 ${s.stage}: ${"%.1f%%".format(s.clearRate * 100)} (목표 ${"%.0f%%".format(band.start * 100)}~${"%.0f%%".format(band.endInclusive * 100)}) → ${if (ok) "OK" else "조정 필요"}")
    }
}
