package com.glassterra.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Phase 3 일일 도전 — 날짜 기반 고정 시드 생성과 밸런스 테스트. */
class DailyChallengeTest {

    @Test
    fun `날짜 형식을 검증하고 같은 날짜는 항상 같은 시드와 설정을 만든다`() {
        val date = "2026-12-20"
        assertEquals(date, DailyChallenge.normalizeDate(date))
        assertEquals(DailyChallenge.seedFor(date), DailyChallenge.seedFor(date))
        assertNotEquals(DailyChallenge.seedFor(date), DailyChallenge.seedFor("2026-12-21"))
        // FNV-1a 64비트 해시라 같은 문자열이면 플랫폼과 무관하게 같은 값이 나온다.
        assertEquals(DailyChallenge.seedFor("2026-12-20"), DailyChallenge.seedFor("2026-12-20"))

        val a = DailyChallenge.forDate(date)
        val b = DailyChallenge.forDate(date)
        assertEquals(a, b)
        assertEquals(a.initialTiles, b.initialTiles)
        assertEquals(a.goals, b.goals)
        assertEquals(a.dailyDate, date)
        assertTrue(a.isDaily)
        assertEquals(DailyChallenge.STAGE_NUMBER, a.stage)
        assertEquals(DailyChallenge.TITLE, a.title)
        // 일일 보상은 앱(DailyProgress)이 계산하므로 엔진 지급은 0이다.
        assertEquals(0, a.dropletsClear)
        assertEquals(0, a.seedFirstClear)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `날짜 형식이 틀리면 거부한다`() {
        DailyChallenge.forDate("2026-12-20' OR 1=1")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `달력에 없는 날짜는 거부한다`() {
        DailyChallenge.forDate("2026-02-30")
    }

    @Test
    fun `날짜마다 네 가지 템플릿과 대칭·색 변형이 돌아가며 달라진다`() {
        val start = LocalDate.parse("2026-12-20")
        val titles = LinkedHashSet<String>()
        val seeds = HashSet<Long>()
        val boards = HashSet<String>()
        for (d in 0 until 16) {
            val date = start.plusDays(d.toLong()).toString()
            val cfg = DailyChallenge.forDate(date)
            titles += cfg.subtitle
            seeds += DailyChallenge.seedFor(date)
            boards += cfg.createBoard().toAscii()
        }
        assertEquals(4, titles.size) // 4개 템플릿이 모두 등장
        assertEquals(16, seeds.size)
        assertTrue("날짜마다 판이 달라야 한다", boards.size >= 8)
        assertEquals(4, DailyChallenge.templateCount)
    }

    @Test
    fun `모든 날짜의 일일 도전 설정은 규칙과 보드 제약을 만족한다`() {
        val start = LocalDate.parse("2026-01-01")
        for (d in 0 until 400) {
            val date = start.plusDays(d.toLong()).toString()
            val cfg = DailyChallenge.forDate(date)
            assertTrue("$date: 목표 존재", cfg.goals.isNotEmpty())
            assertTrue("$date: 이동 수", cfg.moves > 0)
            assertEquals("$date: 트레이 3칸", Rules.TRAY_SIZE, cfg.initialTray?.size)
            assertTrue("$date: 초기 타일 수량 1~9", cfg.initialTiles.all { it.count in 1..9 })
            assertEquals("$date: 좌표 중복 없음", cfg.initialTiles.size, cfg.initialTiles.map { it.coord }.toSet().size)
            val board = cfg.createBoard()
            assertEquals("$date: 보드 30칸", Rules.BOARD_SIZE, board.emptyCount() + cfg.initialTiles.size)
            for (g in cfg.goals) {
                if (g.type == GoalType.MAX_CHAIN) {
                    assertTrue("$date: 최대 연쇄 목표", g.target in 2..cfg.moves)
                } else {
                    assertTrue("$date: 목표 ${g.type} ${g.target} <= 이동 ${cfg.moves}", g.target <= cfg.moves)
                }
                if (g.type == GoalType.COLOR_EXPLOSIONS) {
                    assertTrue("$date: 색 목표는 보드에 있는 색", board.presentColors().contains(g.color))
                }
                if (g.type == GoalType.SEAL_BREAKS) assertTrue(g.target <= cfg.sealed.size)
            }
            assertTrue("$date: sunflowerStart 유효", cfg.sunflowerStart == 0 || cfg.sunflowerEnabled)
            assertTrue("$date: 별 기준", cfg.star2Score <= cfg.star3Score)
            assertTrue("$date: 힌트", cfg.hint.isNotBlank())
        }
    }

    @Test
    fun `대칭 변형 4종은 보드 좌표를 보드 안으로 옮기고 인접을 보존한다`() {
        for (v in 0..3) {
            val mapped = Board.COORDS.map { DailyChallenge.transformCoord(it, v) }
            assertEquals(Board.SIZE, mapped.toSet().size)
            assertTrue(mapped.all { it in Board.INDEX })
            for (c in Board.COORDS) {
                val mc = DailyChallenge.transformCoord(c, v)
                val neighbors = Board.neighbors(c).map { DailyChallenge.transformCoord(it, v) }.toSet()
                assertEquals(Board.neighbors(mc).toSet(), neighbors)
            }
        }
    }

    @Test
    fun `일일 도전 28일 시뮬레이션 - 보드 막힘 0%, 평균 클리어율 65% 이상`() {
        val start = LocalDate.parse("2026-12-20")
        val gamesPerDate = 100
        var totalClears = 0
        var totalGames = 0
        var blocked = 0
        var stuck = 0
        var minRate = 1.0
        var maxRate = 0.0
        var twoStarSum = 0.0
        var threeStarSum = 0.0
        for (d in 0 until 28) {
            val date = start.plusDays(d.toLong()).toString()
            val cfg = DailyChallenge.forDate(date)
            val stats = Simulator.runStage(cfg, games = gamesPerDate, baseSeed = 4242L)
            totalClears += stats.clears
            totalGames += gamesPerDate
            blocked += stats.blockedFails
            stuck += stats.stuck
            minRate = minOf(minRate, stats.clearRate)
            maxRate = maxOf(maxRate, stats.clearRate)
            twoStarSum += stats.twoStarRateAmongClears
            threeStarSum += stats.threeStarRateAmongClears
            assertTrue("$date: 보드 막힘 0", stats.blockedFails == 0)
            assertTrue("$date: 멈춘 판 0", stats.stuck == 0)
            assertTrue("$date: 클리어율 ${stats.clearRate}", stats.clearRate >= 0.5)
            assertTrue("$date: 평균 이동이 예산 안", stats.avgMovesAll <= cfg.moves)
            // Phase 7(v2.10) 별 기준 현실화: 날짜별로도 2★ 이상 60% 이상, 3★ 20% 이상(0% 없음).
            assertTrue("$date: 2★ 이상 ${stats.twoStarRateAmongClears}", stats.twoStarRateAmongClears >= 0.60)
            assertTrue("$date: 3★ ${stats.threeStarRateAmongClears}", stats.threeStarRateAmongClears >= 0.20)
        }
        assertEquals(0, blocked)
        assertEquals(0, stuck)
        val avg = totalClears.toDouble() / totalGames
        println("=== 일일 도전 28일 시뮬레이션: ${totalGames}판, 평균 클리어율 ${"%.1f".format(avg * 100)}%, 날짜별 ${"%.1f".format(minRate * 100)}~${"%.1f".format(maxRate * 100)}%, 보드 막힘 0% ===")
        assertTrue("일일 도전 평균 클리어율 ${"%.1f".format(avg * 100)}%", avg >= 0.65)
        assertTrue("일일 도전 평균 클리어율이 너무 높지 않다", avg <= 0.95)
        println("=== 일일 도전 별 분포: 2★ 이상 평균 ${"%.1f".format(twoStarSum / 28 * 100)}%, 3★ 평균 ${"%.1f".format(threeStarSum / 28 * 100)}% ===")
        assertTrue("일일 도전 2★ 이상 평균", twoStarSum / 28 >= 0.65)
        assertTrue("일일 도전 3★ 평균", threeStarSum / 28 in 0.20..0.90)
    }

    @Test
    fun `템플릿마다 별 기준점이 현실화되어 있다`() {
        // 2026-12-20 부터 날짜 순서대로 템플릿 4종이 돌아간다: 온실지기의 도구 → 연쇄의 노래 → 봉인의 아침 → 프리즘 정원.
        val expected = mapOf(
            "가위·새로고침·태양꽃을 모두 활용" to (1620 to 1660),
            "9-8-9 두 줄을 이어 3연쇄 폭발" to (1420 to 1440),
            "봉인된 유리 2칸을 연쇄로 깨우기" to (900 to 920),
            "프리즘 타일로 오늘의 목표 색을 폭발" to (820 to 860),
        )
        val start = LocalDate.parse("2026-12-20")
        for (d in 0 until 4) {
            val cfg = DailyChallenge.forDate(start.plusDays(d.toLong()).toString())
            val pair = expected.getValue(cfg.subtitle)
            assertEquals("${cfg.subtitle}: star2", pair.first, cfg.star2Score)
            assertEquals("${cfg.subtitle}: star3", pair.second, cfg.star3Score)
        }
    }

    @Test
    fun `일일 도전 시뮬레이션은 결정적이다`() {
        val cfg = DailyChallenge.forDate("2026-12-20")
        val a = Simulator.runStage(cfg, games = 50, baseSeed = 77L)
        val b = Simulator.runStage(cfg, games = 50, baseSeed = 77L)
        assertEquals(a, b)
    }

    @Test
    fun `날짜가 바뀌면 초기 트레이와 목표 색이 달라질 수 있다`() {
        val a = DailyChallenge.forDate("2026-12-20")
        val b = DailyChallenge.forDate("2026-12-21")
        assertNotEquals(a.subtitle, b.subtitle)
        assertFalse(a.dailyDate == b.dailyDate)
    }
}
