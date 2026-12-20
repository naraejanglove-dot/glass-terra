package com.glassterra.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 1,000판 시뮬레이션 (규칙 v1 14장).
 *
 * 스테이지 1~10 각 1,000판(총 10,000판)을 합리적 휴리스틱으로 자동 플레이하고
 * 클리어율·평균 이동 수·막힘률·연쇄 발생률을 측정한다.
 * 목표 커브: 스테이지 1~4 ≥95%, 5~8 80~90%, 9~10 65~80%.
 */
class SimulatorTest {

    companion object {
        const val GAMES_PER_STAGE = 1_000
        const val BASE_SEED = 2026L
    }

    @Test
    fun `1000판 시뮬레이션 - 모든 스테이지가 목표 커브 안에 들어온다`() {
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

        // 연쇄를 가르치는 스테이지(5·8·9·10)는 사실상 모든 판에서 연쇄 폭발이 일어난다.
        for (stage in listOf(5, 8, 9, 10)) {
            val s = stats.first { it.stage == stage }
            assertTrue("스테이지 $stage 연쇄 발생률 ${s.chainRate}", s.chainRate >= 0.95)
            assertTrue("스테이지 $stage 판당 연쇄 폭발 ${s.avgChainBursts}", s.avgChainBursts >= 0.9)
        }
        // 8·10 은 3연쇄 목표 → 최대 연쇄 3 관측
        assertEquals(3, stats.first { it.stage == 8 }.maxChainObserved)
        assertEquals(3, stats.first { it.stage == 10 }.maxChainObserved)
        // 연쇄를 가르치지 않는 1~4·6·7 은 연쇄 없음(기본 규칙만 사용)
        for (stage in listOf(1, 2, 3, 4, 6, 7)) {
            assertEquals("스테이지 $stage", 0.0, stats.first { it.stage == stage }.chainRate, 0.0)
        }
        // 실패는 주로 이동 소진이며, 합리적 플레이에서 보드 막힘은 일어나지 않는다(규칙 테스트는 GameEngineTest).
        for (s in stats.drop(4)) assertTrue("스테이지 ${s.stage}: 이동 소진 실패가 있어야 한다", s.movesFails > 0)
        assertEquals(0, stats.sumOf { it.blockedFails })

        // Phase 2 기믹 지표: 11 은 프리즘을 실제로 쓰고, 12·14·15 는 태양꽃을 쓰며, 13~15 는 봉인을 깬다.
        val byStage = stats.associateBy { it.stage }
        assertTrue("스테이지 11: 프리즘 배치", byStage.getValue(11).avgPrismPlaced > 0.5)
        for (stage in listOf(12, 14, 15)) {
            assertTrue("스테이지 $stage: 태양꽃 사용", byStage.getValue(stage).avgSunflowersUsed > 0.1)
        }
        for (stage in listOf(13, 14, 15)) {
            assertTrue("스테이지 $stage: 봉인 해제", byStage.getValue(stage).avgSealsBroken >= 0.9)
        }

        // Phase 3 기믹 지표: 16 은 가위, 17·19·20 은 새로고침을 실제로 쓰고, 18~20 은 봉인·특수 타일을 함께 쓴다.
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

        // Phase 4 기믹 지표: 21~30 은 스테이지별로 프리즘·태양꽃·봉인·가위·새로고침을 실제로 쓴다.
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

        // Phase 7(v2.10) 별 기준 현실화: 클리어 판 점수 분포(P25~P35 / P65~P75) 기준.
        // 모든 스테이지에서 3★ 비율 20% 이상(0% 스테이지 없음), 2★ 이상 65% 이상을 지킨다.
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
        // 점수 종류가 여러 개라 20~45% / 65~85% 구간에 정확히 넣을 수 있는 중간 분포 스테이지들.
        for (stage in listOf(1, 3, 4, 9, 10, 12, 14, 15, 17, 19, 20, 22, 24, 25, 27, 28, 30)) {
            val three = byStage.getValue(stage).threeStarRateAmongClears
            assertTrue("스테이지 $stage: 3★ ${pct(three)} 가 20~45% 구간", three in 0.20..0.45)
        }
        for (stage in listOf(1, 9, 10, 11, 12, 15, 17, 19, 22, 24, 25, 27, 28)) {
            val two = byStage.getValue(stage).twoStarRateAmongClears
            assertTrue("스테이지 $stage: 2★ 이상 ${pct(two)} 가 65~85% 구간", two in 0.65..0.85)
        }
        // 이전에 3★ 0%였던 13·16·18·21·23·26번은 단일/희박 점수 분포라 클리어 = 3★ 로 현실화했다.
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
        if (a.outcome == GameRecord.Outcome.CLEARED) assertTrue(a.chainBursts >= 1 && a.maxChain >= 2)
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
            val result = engine.place(choice!!.slot, choice.coord)
            assertTrue("합법 수여야 한다: ${result.rejection}", result.accepted)
        }
        assertEquals(GameState.CLEARED, engine.state)
        assertEquals(3, engine.maxChain)
        assertTrue(engine.totalExplosions >= 7)
        assertTrue(engine.movesUsed <= stage.moves)
    }
}
