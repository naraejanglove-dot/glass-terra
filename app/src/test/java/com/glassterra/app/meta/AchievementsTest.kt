package com.glassterra.app.meta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 4 업적(도전과제) 정의·판정·보상 순수 로직 테스트. */
class AchievementsTest {

    @Test
    fun `업적은 12개이고 id 가 겹치지 않으며 모두 보상을 가진다`() {
        assertEquals(12, Achievements.count())
        assertEquals(12, Achievements.LIST.map { it.id }.toSet().size)
        for (a in Achievements.LIST) {
            assertTrue(a.title.isNotBlank())
            assertTrue(a.description.isNotBlank())
            assertTrue(a.target > 0)
            assertTrue("${a.id}: 보상", a.rewardDroplets > 0 || a.rewardSeeds > 0)
            assertTrue(a.rewardText().isNotBlank())
            assertTrue(a.category in AchievementCategory.entries)
        }
        assertTrue(AchievementCategory.entries.map { it.labelKo }.containsAll(listOf("퍼즐", "온실", "일일")))
    }

    @Test
    fun `처음 상태에서는 달성한 업적이 없고 진행도가 0이다`() {
        val s = AchievementState()
        assertTrue(Achievements.newlyMet(s, emptySet()).isEmpty())
        for (a in Achievements.LIST) {
            assertFalse(a.isMet(s))
            assertEquals("0/${a.target}", a.progressText(s))
        }
    }

    @Test
    fun `업적 판정 - 첫 연쇄, 3연쇄, 개화, 일일 3연속, 스테이지 20·30`() {
        val s = AchievementState(
            totalExplosionsEver = 3,
            bestChain = 3,
            maxClearedStage = 20,
            totalStars = 30,
            foundPlants = 6,
            bloomedPlants = 1,
            sunlitStep = 1,
            dailyBestStreak = 3,
        )
        val met = Achievements.newlyMet(s, emptySet()).map { it.id }.toSet()
        assertTrue(met.containsAll(listOf(
            "first_explosion", "first_chain", "triple_chain", "first_bloom", "codex_half",
            "first_restore", "daily_streak_3", "stage_20", "star_collector",
        )))
        assertFalse("stage_30" in met)
        assertFalse("codex_complete" in met)
        assertFalse("restore_one" in met)

        // 이미 가진 업적은 다시 계산하지 않는다(보상 중복 방지).
        val afterFirst = Achievements.newlyMet(s, setOf("first_explosion"))
        assertFalse(afterFirst.any { it.id == "first_explosion" })

        // 스테이지 30 클리어·12종 개화·온실 네 곳 완전 복원
        val late = AchievementState(
            totalExplosionsEver = 50,
            bestChain = 3,
            maxClearedStage = 30,
            totalStars = 75,
            foundPlants = 12,
            bloomedPlants = 12,
            sunlitStep = 4,
            autumnStep = 4,
            moonlitStep = 4,
            winterStep = 4,
            dailyBestStreak = 4,
        )
        val all = Achievements.newlyMet(late, emptySet()).map { it.id }.toSet()
        assertEquals(Achievements.LIST.map { it.id }.toSet(), all)
        assertEquals(4, late.fullyRestoredGreenhouses)
        assertEquals(4, late.bestRestoreStep)
    }

    @Test
    fun `보상 합계 - 새로 달성한 업적의 물방울·씨앗을 합산한다`() {
        val s = AchievementState(bestChain = 3, bloomedPlants = 1)
        val newly = Achievements.newlyMet(s, emptySet())
        val (drops, seeds) = Achievements.totalReward(newly)
        assertEquals(
            newly.sumOf { it.rewardDroplets },
            drops,
        )
        assertEquals(newly.sumOf { it.rewardSeeds }, seeds)
        // 첫 연쇄(15) + 3연쇄(20) + 첫 개화(15) = 50 물방울
        assertEquals(50, drops)
        assertEquals(0, seeds)
        assertEquals(0, Achievements.totalReward(emptyList()).first)
    }

    @Test
    fun `도감의 절반은 6종 발견, 도감 완성은 12종 개화 - 겨울 온실 업적 보상은 씨앗 1개 포함`() {
        val half = Achievements.byId("codex_half")
        assertEquals(6, half.target)
        assertTrue(half.isMet(AchievementState(foundPlants = 6)))
        assertFalse(half.isMet(AchievementState(foundPlants = 5)))
        val codex = Achievements.byId("codex_complete")
        assertEquals(12, codex.target)
        assertEquals(1, codex.rewardSeeds)
        val s = AchievementState(bloomedPlants = 12)
        assertTrue(codex.isMet(s))
        assertEquals("12/12", codex.progressText(s))
        assertFalse(codex.isMet(AchievementState(bloomedPlants = 11)))
        // 가을 온실 복원도 업적(첫 복원·한 곳 완전 복원)에 포함된다.
        assertEquals(1, AchievementState(autumnStep = 1).bestRestoreStep)
        assertEquals(1, AchievementState(autumnStep = 4).fullyRestoredGreenhouses)
        val winter = Achievements.byId("stage_30")
        assertTrue(winter.isMet(AchievementState(maxClearedStage = 30)))
        assertTrue(winter.rewardText().contains("씨앗 +1"))
    }
}
