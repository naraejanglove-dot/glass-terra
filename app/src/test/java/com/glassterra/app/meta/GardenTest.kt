package com.glassterra.app.meta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 햇살 온실 메타 콘텐츠(식물 3종·성장 비용·복원 단계) 순수 로직 테스트. */
class GardenTest {

    @Test
    fun `식물은 3종이고 모두 씨앗에서 개화까지 4단계를 가진다`() {
        assertEquals(3, Garden.PLANTS.size)
        assertEquals(3, Garden.PLANTS.map { it.id }.toSet().size)
        assertEquals(listOf("sunfern", "dewbell", "glasslily"), Garden.PLANTS.map { it.id })
        for (p in Garden.PLANTS) {
            assertEquals("${p.id}: 3단계 성장 비용", 3, p.growthCosts.size)
            assertEquals(Garden.GROWTH_COSTS, p.growthCosts)
            assertEquals(listOf(10, 20, 30), p.growthCosts)
            assertEquals(4, Garden.STAGE_COUNT)
            assertTrue(p.name.isNotBlank())
            assertTrue(p.description.isNotBlank())
            assertTrue(p.source.isNotBlank())
            assertEquals(4, Garden.totalStagesOf(p))
        }
        // 처음부터 깨어 있는 식물은 햇살 고사리 1종, 나머지 2종은 씨앗으로 깨운다.
        assertEquals(listOf("sunfern"), Garden.PLANTS.filter { it.startsUnlocked }.map { it.id })
        assertEquals(PlantRarity.RARE, Garden.plant("glasslily").rarity)
        assertEquals(PlantRarity.COMMON, Garden.plant("sunfern").rarity)
    }

    @Test
    fun `성장 비용과 가능 여부 - 씨앗 10, 새싹 20, 봉오리 30 물방울, 개화 뒤에는 null`() {
        val p = Garden.plant("sunfern")
        assertEquals(10, Garden.nextCost(p, Garden.STAGE_SEED))
        assertEquals(20, Garden.nextCost(p, Garden.STAGE_SPROUT))
        assertEquals(30, Garden.nextCost(p, Garden.STAGE_BUD))
        assertNull(Garden.nextCost(p, Garden.STAGE_BLOOM))

        assertFalse(Garden.canGrow(p, Garden.STAGE_SEED, 9))
        assertTrue(Garden.canGrow(p, Garden.STAGE_SEED, 10))
        assertFalse(Garden.canGrow(p, Garden.STAGE_BUD, 29))
        assertTrue(Garden.canGrow(p, Garden.STAGE_BUD, 30))
        assertFalse(Garden.canGrow(p, Garden.STAGE_BLOOM, 999))

        assertEquals("씨앗", Garden.stageName(0))
        assertEquals("새싹", Garden.stageName(1))
        assertEquals("봉오리", Garden.stageName(2))
        assertEquals("개화", Garden.stageName(3))
        // 범위를 벗어난 단계는 가장 가까운 단계로 잘린다.
        assertEquals("씨앗", Garden.stageName(-2))
        assertEquals("개화", Garden.stageName(9))
    }

    @Test
    fun `1스테이지 클리어 보상 20 물방울이면 첫 성장이 바로 가능하다`() {
        // 규칙 v1 11.3: 클리어 10 + 최초 10 = 20 → 첫 씨앗→새싹(10) 성장 경험(v2.4 §5)
        val firstStageReward = 10 + 10
        val p = Garden.plant("sunfern")
        assertTrue(Garden.canGrow(p, Garden.STAGE_SEED, firstStageReward))
        assertEquals(10, firstStageReward - Garden.nextCost(p, Garden.STAGE_SEED)!!)
    }

    @Test
    fun `온실 복원 - 첫 클리어 2점, 재클리어 1점, 8점마다 1단계 최대 4단계`() {
        assertEquals(2, Garden.restorePointsForClear(true))
        assertEquals(1, Garden.restorePointsForClear(false))
        assertEquals(0, Garden.restoreStep(0))
        assertEquals(0, Garden.restoreStep(7))
        assertEquals(1, Garden.restoreStep(8))
        assertEquals(2, Garden.restoreStep(16))
        assertEquals(3, Garden.restoreStep(24))
        assertEquals(4, Garden.restoreStep(32))
        assertEquals(4, Garden.restoreStep(999))
        assertEquals(8, Garden.pointsToNextRestore(0))
        assertEquals(1, Garden.pointsToNextRestore(7))
        assertEquals(0, Garden.pointsToNextRestore(32))
        assertEquals(Garden.RESTORE_MAX_STEPS + 1, Garden.RESTORE_STEP_NAMES.size)
        assertNotNull(Garden.restoreStepName(2))
        // 첫 클리어(2점) 넷 = 8점 → 1단계: 마일스톤 1~4를 깨면 온실이 한 단계 복원된다.
        assertEquals(1, Garden.restoreStep(4 * Garden.restorePointsForClear(true)))
    }

    @Test
    fun `도감 현황 - 발견 수와 개화 수를 센다`() {
        val stages = mapOf("sunfern" to 1, "dewbell" to 3, "glasslily" to 3)
        assertEquals(2, Garden.foundCount { it != "glasslily" })
        assertEquals(3, Garden.foundCount { true })
        assertEquals(0, Garden.foundCount { false })
        assertEquals(2, Garden.bloomedCount { stages[it] ?: 0 })
        assertEquals(0, Garden.bloomedCount { 0 })
    }
}
