package com.glassterra.app.meta

import com.glassterra.core.Rules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 일일 도전 기록·연속 클리어·보상 규칙 테스트 (Phase 3). */
class DailyProgressTest {

    @Test
    fun `하루 첫 클리어 - 기본 물방울 20, 별 3개면 +5, 연속 1일째는 씨앗 없음`() {
        val state = DailyProgress.state(null, 0, 0)
        assertFalse(DailyProgress.isClearedOn(state, "2026-12-20"))

        val one = DailyProgress.applyClear(state, "2026-12-20", stars = 1)
        assertTrue(one.firstToday)
        assertEquals(1, one.streak)
        assertEquals(1, one.bestStreak)
        assertTrue(one.newBestStreak)
        assertEquals(Rules.DAILY_DROPLETS_CLEAR, one.droplets)
        assertEquals(20, one.droplets)
        assertEquals(0, one.seeds)

        val threeStar = DailyProgress.applyClear(state, "2026-12-20", stars = 3)
        assertEquals(25, threeStar.droplets)
    }

    @Test
    fun `연속 클리어 보너스 - 2일째 +5, 3일째 +10과 씨앗 1개, 4일째부터 +15 상한`() {
        val s0 = DailyProgress.state("2026-12-19", 1, 1)
        val day2 = DailyProgress.applyClear(s0, "2026-12-20", stars = 2)
        assertTrue(day2.firstToday)
        assertEquals(2, day2.streak)
        assertEquals(20 + 5, day2.droplets)
        assertEquals(0, day2.seeds)
        assertTrue(day2.newBestStreak)

        val s2 = DailyProgress.state("2026-12-20", 2, 2)
        val day3 = DailyProgress.applyClear(s2, "2026-12-21", stars = 2)
        assertEquals(3, day3.streak)
        assertEquals(20 + 10, day3.droplets)
        assertEquals(1, day3.seeds) // 3일 연속 씨앗 보너스
        assertEquals(3, day3.bestStreak)

        val s3 = DailyProgress.state("2026-12-21", 3, 3)
        val day4 = DailyProgress.applyClear(s3, "2026-12-22", stars = 1)
        assertEquals(4, day4.streak)
        assertEquals(20 + 15, day4.droplets) // 4일째부터 상한 15
        assertEquals(0, day4.seeds)

        // 5일째 + 3★: 20 + 5 + 15
        val s4 = DailyProgress.state("2026-12-22", 4, 4)
        val day5 = DailyProgress.applyClear(s4, "2026-12-23", stars = 3)
        assertEquals(5, day5.streak)
        assertEquals(40, day5.droplets)
        assertEquals(0, day5.seeds)

        // 6일째: 3일마다 씨앗 → 씨앗 1개
        val s5 = DailyProgress.state("2026-12-23", 5, 5)
        val day6 = DailyProgress.applyClear(s5, "2026-12-24", stars = 2)
        assertEquals(6, day6.streak)
        assertEquals(1, day6.seeds)
        assertEquals(20 + 15, day6.droplets)
    }

    @Test
    fun `하루를 건너뛰면 연속이 1일부터 다시 시작한다 (최고 기록은 유지)`() {
        val s = DailyProgress.state("2026-12-20", 4, 4)
        val after = DailyProgress.applyClear(s, "2026-12-22", stars = 2)
        assertTrue(after.firstToday)
        assertEquals(1, after.streak)
        assertEquals(4, after.bestStreak)
        assertFalse(after.newBestStreak)
        assertEquals(20, after.droplets)
        assertEquals(0, after.seeds)
    }

    @Test
    fun `같은 날 다시 클리어하면 보상은 없고 연속 일수도 그대로다`() {
        val s = DailyProgress.state("2026-12-20", 2, 2)
        assertTrue(DailyProgress.isClearedOn(s, "2026-12-20"))
        val again = DailyProgress.applyClear(s, "2026-12-20", stars = 3)
        assertFalse(again.firstToday)
        assertTrue(again.alreadyClearedToday)
        assertEquals(2, again.streak)
        assertEquals(2, again.bestStreak)
        assertEquals(0, again.droplets)
        assertEquals(0, again.seeds)
        assertEquals(0, DailyProgress.rewardSeeds(0))
        assertEquals(0, DailyProgress.rewardSeeds(1))
        assertEquals(1, DailyProgress.rewardSeeds(3))
        assertEquals(0, DailyProgress.rewardSeeds(4))
        assertEquals(1, DailyProgress.rewardSeeds(9))
    }

    @Test
    fun `날짜 계산 - 이전 날·다음 날, 월·연도 경계를 넘는다`() {
        assertEquals("2026-11-30", DailyProgress.previousDate("2026-12-01"))
        assertEquals("2027-01-01", DailyProgress.nextDate("2026-12-31"))
        assertEquals("2026-12-19", DailyProgress.previousDate("2026-12-20"))
    }

    @Test
    fun `부스터 - 물방울 10개로 충전, 재고는 9개까지`() {
        assertEquals(10, Boosters.DROPLET_COST)
        assertEquals(2, Boosters.ALL.size)
        assertTrue(Boosters.canRecharge(0))
        assertTrue(Boosters.canRecharge(Boosters.MAX_STOCK - 1))
        assertFalse(Boosters.canRecharge(Boosters.MAX_STOCK))
        assertFalse(Boosters.canRecharge(-1))
        assertEquals("가위", Boosters.info(com.glassterra.core.BoosterKind.SCISSORS).shortName)
        assertEquals("새로고침", Boosters.info(com.glassterra.core.BoosterKind.REFRESH).shortName)
    }
}
