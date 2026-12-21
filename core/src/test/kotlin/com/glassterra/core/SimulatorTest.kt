package com.glassterra.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 1,000판 시뮬레이션 (규칙 v1 14장 + R1 재설계 2026-12-21).
 *
 * 스테이지 1~30 각 1,000판을 합리적 휴리스틱으로 자동 플레이하고 클리어율·평균 이동 수·막힘률·연쇄 발생률을 측정한다.
 * R1 에서 스테이지 1~10 은 "계획대로 두면 운과 무관하게 풀리는 퍼즐"로 다시 설계했다:
 * - 1~4: 기본 배치·10폭발·9-8 쌍/9-8-9 연쇄 입문 (기믹 없음)
 * - 5~6: 봉인 유리 해금 동선 + 공간 압박
 * - 7~8: 프리즘·태양꽃 활용
 * - 9~10: 봉인·프리즘·태양꽃 복합 공간 압박 + 다단 연쇄 보스
 * 11~30 은 기존 목표 커브를 그대로 유지한다.
 */
class SimulatorTest {

    companion object {
        const val GAMES_PER_STAGE = 1_000
        const val BASE_SEED = 2026L
    }

    @Test
    fun `1000판 시뮬레이션 - 모든 스테이지가 목표 구간 안에 들어온다`() {
        val stages = StageCatalog.loadDefault()
        val stats = Simulator.runAll(stages, games = GAMES_PER_STAGE, baseSeed = BASE_SEED)

        println("=== GLASS TERRA 시뮬레이션 (스테이지당 ${GAMES_PER_STAGE}판, 기본 시드 $BASE_SEED) ===")
        println(Simulator.markdownTable(stats))
        println(Simulator.scoreDistributionReport(stats))
        println(Simulator.phase2Table(stats))
        println(Simulator.phase3Table(stats))
        println(Simulator.phase4Table(stats))

        assertEquals(StageCatalog.STAGE_COUNT, stats.size)
        assertEquals(StageCatalog.STAGE_COUNT * GAMES_PER_STAGE, stats.sumOf { it.games })

        for (s in stats) {
            val config = stages.first { it.stage == s.stage }
            val band = Simulator.targetBand(s.stage)
            assertTrue(
                "스테이지 ${s.stage} 클리어율 ${s.clearRate} 가 목표 구간 ${band.start}..${band.endInclusive} 안이어야 한다",
                Simulator.isInTargetBand(s.stage, s.clearRate),
            )
            assertEquals("스테이지 ${s.stage}: 멈춘 판 없음", 0, s.stuck)
            assertEquals(s.games, s.clears + s.movesFails + s.blockedFails + s.stuck)
            assertTrue("스테이지 ${s.stage}: 평균 이동이 예산 안", s.avgMovesAll <= config.moves)
            assertTrue("스테이지 ${s.stage}: 클리어 판 평균 이동이 예산 안", s.avgMovesCleared <= config.moves)
        }
        assertEquals(0, stats.sumOf { it.blockedFails })

        val byStage = stats.associateBy { it.stage }

        // ---- R1 스테이지 1~10: 계획대로 두면 안정적으로 클리어, 연쇄·기믹을 설계 의도대로 쓴다 ----
        // 1~2: 기본 규칙만 — 연쇄 없음
        for (stage in listOf(1, 2)) {
            assertEquals("스테이지 $stage: 연쇄 없음", 0.0, byStage.getValue(stage).chainRate, 0.0)
        }
        // 3~7: 모두 연쇄가 일어나며 최대 연쇄는 3번 2연쇄, 4번 3연쇄
        for (stage in 3..7) assertTrue("스테이지 $stage 연쇄 발생률", byStage.getValue(stage).chainRate >= 0.95)
        assertEquals(2, byStage.getValue(3).maxChainObserved)
        assertEquals(3, byStage.getValue(4).maxChainObserved)
        assertEquals(2, byStage.getValue(5).maxChainObserved)
        assertEquals(2, byStage.getValue(6).maxChainObserved)
        assertEquals(2, byStage.getValue(7).maxChainObserved)
        // 5~6: 봉인 유리를 파문 연쇄로 깬다
        assertTrue("스테이지 5: 봉인 해제", byStage.getValue(5).avgSealsBroken >= 0.9)
        assertTrue("스테이지 6: 봉인 해제", byStage.getValue(6).avgSealsBroken >= 0.9)
        // 7: 프리즘을 실제로 배치한다
        assertTrue("스테이지 7: 프리즘 배치", byStage.getValue(7).avgPrismPlaced >= 0.5)
        // 8: 태양꽃 1개로 9-8-9 가운데를 터뜨려 3연쇄
        assertTrue("스테이지 8: 태양꽃 사용", byStage.getValue(8).avgSunflowersUsed >= 0.9)
        assertEquals(3, byStage.getValue(8).maxChainObserved)
        assertEquals(0.0, byStage.getValue(8).avgPrismPlaced, 0.0)
        assertEquals(0.0, byStage.getValue(8).avgSealsBroken, 0.0)
        // 9: 봉인 1 + 태양꽃 + 프리즘 + 3연쇄
        assertTrue("스테이지 9: 봉인 해제", byStage.getValue(9).avgSealsBroken >= 0.9)
        assertTrue("스테이지 9: 태양꽃 사용", byStage.getValue(9).avgSunflowersUsed >= 0.9)
        assertTrue("스테이지 9: 프리즘 배치", byStage.getValue(9).avgPrismPlaced >= 0.5)
        assertEquals(3, byStage.getValue(9).maxChainObserved)
        // 10: 봉인 2 + 태양꽃(연쇄로 충전돼 두 번) + 프리즘 + 3연쇄 + 판당 연쇄 4회
        assertTrue("스테이지 10: 봉인 해제", byStage.getValue(10).avgSealsBroken >= 1.9)
        assertTrue("스테이지 10: 태양꽃 사용", byStage.getValue(10).avgSunflowersUsed >= 1.5)
        assertTrue("스테이지 10: 프리즘 배치", byStage.getValue(10).avgPrismPlaced >= 0.5)
        assertEquals(3, byStage.getValue(10).maxChainObserved)
        assertTrue("스테이지 10: 판당 연쇄 폭발", byStage.getValue(10).avgChainBursts >= 3.5)
        assertTrue("스테이지 10: 보스다운 이동 수", byStage.getValue(10).avgMovesCleared >= 8.0)

        // ---- 11~15 Phase 2 기믹 지표: 11 은 프리즘을 실제로 쓰고, 12·14·15 는 태양꽃을 쓰며, 13~15 는 봉인을 깬다 ----
        assertTrue("스테이지 11: 프리즘 배치", byStage.getValue(11).avgPrismPlaced > 0.5)
        for (stage in listOf(12, 14, 15)) {
            assertTrue("스테이지 $stage: 태양꽃 사용", byStage.getValue(stage).avgSunflowersUsed > 0.1)
        }
        for (stage in listOf(13, 14, 15)) {
            assertTrue("스테이지 $stage: 봉인 해제", byStage.getValue(stage).avgSealsBroken >= 0.9)
        }

        // ---- 16~20 Phase 3 기믹 지표 ----
        assertTrue("스테이지 16: 가위 사용", byStage.getValue(16).avgScissorsUsed > 0.5)
        assertTrue("스테이지 17: 새로고침 사용", byStage.getValue(17).avgRefreshesUsed > 0.1)
        for (stage in listOf(18, 19, 20)) {
            assertTrue("스테이지 $stage: 봉인 해제", byStage.getValue(stage).avgSealsBroken >= 0.9)
            assertTrue("스테이지 $stage: 프리즘 배치", byStage.getValue(stage).avgPrismPlaced > 0.1)
        }
        for (stage in listOf(19, 20)) {
            assertTrue("스테이지 $stage: 새로고침 사용", byStage.getValue(stage).avgRefreshesUsed > 0.1)
            assertTrue("스테이지 $stage: 태양꽃 사용", byStage.getValue(stage).avgSunflowersUsed > 0.5)
        }

        // ---- 21~30 Phase 4 기믹 지표 ----
        assertTrue("스테이지 21: 프리즘 사용", byStage.getValue(21).avgPrismPlaced > 0.5)
        assertTrue("스테이지 21: 봉인 해제", byStage.getValue(21).avgSealsBroken >= 0.9)
        assertTrue("스테이지 22: 태양꽃 사용", byStage.getValue(22).avgSunflowersUsed > 0.5)
        assertTrue("스테이지 23: 가위 사용", byStage.getValue(23).avgScissorsUsed > 0.5)
        assertTrue("스테이지 24: 새로고침 사용", byStage.getValue(24).avgRefreshesUsed > 0.1)
        for (stage in listOf(25, 30)) {
            assertTrue("스테이지 $stage: 태양꽃 사용", byStage.getValue(stage).avgSunflowersUsed > 0.5)
            assertTrue("스테이지 $stage: 봉인 해제", byStage.getValue(stage).avgSealsBroken >= 0.9)
            assertTrue("스테이지 $stage: 프리즘 배치", byStage.getValue(stage).avgPrismPlaced > 0.1)
        }
        assertTrue("스테이지 26: 봉인 해제", byStage.getValue(26).avgSealsBroken >= 0.9)
        assertTrue("스테이지 27: 프리즘 사용", byStage.getValue(27).avgPrismPlaced > 0.5)
        assertTrue("스테이지 27: 태양꽃 사용", byStage.getValue(27).avgSunflowersUsed > 0.5)
        assertTrue("스테이지 28: 봉인 해제", byStage.getValue(28).avgSealsBroken >= 0.9)
        assertTrue("스테이지 28: 연쇄 발생", byStage.getValue(28).chainRate >= 0.95)
        assertTrue("스테이지 29: 가위 사용", byStage.getValue(29).avgScissorsUsed > 0.5)
        assertTrue("스테이지 29: 봉인 해제", byStage.getValue(29).avgSealsBroken >= 0.9)
        assertTrue("스테이지 30: 새로고침 사용", byStage.getValue(30).avgRefreshesUsed > 0.1)

        // ---- 별 기준: 모든 스테이지에서 2★ 65% 이상, 3★ 20% 이상, 3★ 기준은 실제 최고 점수 이하 ----
        for (s in stats) {
            val two = s.twoStarRateAmongClears
            val three = s.threeStarRateAmongClears
            assertTrue("스테이지 ${s.stage}: 2★ 이상 ${pct(two)} (65% 이상)", two >= 0.65 - 1e-9)
            assertTrue("스테이지 ${s.stage}: 3★ ${pct(three)} (20% 이상)", three >= 0.20 - 1e-9)
            assertTrue("스테이지 ${s.stage}: star2 ${s.star2Score} <= star3 ${s.star3Score}", s.star2Score <= s.star3Score)
            assertTrue(
                "스테이지 ${s.stage}: 3★ 기준 ${s.star3Score} 이 최고 점수 ${s.clearedFinalScores.maxOrNull() ?: 0} 이하",
                s.star3Score <= (s.clearedFinalScores.maxOrNull() ?: 0),
            )
        }
        // 점수 분포가 여러 단계로 나뉘는 스테이지: 3★ 20~45% 구간, 2★ 65~85% 구간
        for (stage in listOf(1, 3, 6, 9, 12, 14, 15, 17, 19, 20, 22, 24, 25, 27, 28, 30)) {
            val three = byStage.getValue(stage).threeStarRateAmongClears
            assertTrue("스테이지 $stage: 3★ ${pct(three)} 가 20~45% 구간", three in 0.20..0.45)
        }
        for (stage in listOf(1, 3, 6, 9, 11, 12, 15, 17, 19, 22, 24, 25, 27, 28)) {
            val two = byStage.getValue(stage).twoStarRateAmongClears
            assertTrue("스테이지 $stage: 2★ 이상 ${pct(two)} 가 65~85% 구간", two in 0.65..0.85)
        }
        // 클리어 점수 분포가 한 가지뿐이라 클리어 = 3★ 로 현실화한 스테이지(2단 점수 스테이지는 2★·3★ 두 값)
        for (stage in listOf(13, 16, 18, 21, 23, 26)) {
            assertEquals("스테이지 $stage: 3★ 100%", 1.0, byStage.getValue(stage).threeStarRateAmongClears, 1e-9)
        }
    }

    private fun pct(v: Double): String = "%.1f%%".format(v * 100)

    @Test
    fun `시뮬레이션은 결정적이다 - 같은 조건이면 같은 집계가 나온다`() {
        val stage = StageCatalog.loadDefault().first { it.stage == 8 }
        val a = Simulator.runStage(stage, games = 100, baseSeed = 99L)
        val b = Simulator.runStage(stage, games = 100, baseSeed = 99L)
        assertEquals(a, b)

        val c = Simulator.runStage(stage, games = 100, baseSeed = 12345L)
        assertNotEquals(a.clearedFinalScores, c.clearedFinalScores)
    }

    @Test
    fun `한 판 재현성 - 같은 시드 같은 판`() {
        val stage = StageCatalog.loadDefault().first { it.stage == 5 }
        val a = Simulator.playOne(stage, seed = 777L)
        val b = Simulator.playOne(stage, seed = 777L)
        assertEquals(a, b)
        assertNotEquals(GameRecord.Outcome.STUCK, a.outcome)
        // 스테이지 5 는 연쇄 목표: 클리어한 판은 연쇄 폭발이 최소 1회 있었다.
        if (a.outcome == GameRecord.Outcome.CLEARED) {
            assertTrue(a.chainBursts >= 1 && a.maxChain >= 2)
            assertTrue(a.sealsBroken >= 1)
        }
    }

    @Test
    fun `휴리스틱 플레이어는 합법 수만 고르고 목표에 접근한다`() {
        val stage = StageCatalog.loadDefault().first { it.stage == 8 }
        val player = HeuristicPlayer()
        val engine = GameEngine(stage, seed = 2026L, firstClear = false)
        var guard = 0
        while (engine.state != GameState.CLEARED && engine.state != GameState.FAILED && guard++ < 40) {
            val choice = player.chooseMove(engine)
            assertTrue(choice != null)
            val result = R1Analysis.applyChoice(engine, choice!!)
            assertTrue("합법 수여야 한다: ${result.rejection}", result.accepted)
        }
        assertEquals(GameState.CLEARED, engine.state)
        assertEquals(3, engine.maxChain)
        assertTrue(engine.totalExplosions >= 5)
        assertTrue(engine.movesUsed <= stage.moves)
        assertTrue("태양꽃을 썼다", engine.sunflowersUsed >= 1)
    }
}
