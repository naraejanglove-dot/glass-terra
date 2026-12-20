package com.glassterra.app.meta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 온실 3곳(햇살·달빛·겨울)·식물 9종·성장 비용·복원 단계·탭 코멘트 순수 로직 테스트. */
class GardenTest {

    @Test
    fun `식물은 9종이고 온실마다 3종, 모두 씨앗에서 개화까지 4단계를 가진다`() {
        assertEquals(9, Garden.PLANTS.size)
        assertEquals(9, Garden.PLANTS.map { it.id }.toSet().size)
        assertEquals(
            listOf(
                "sunfern", "dewbell", "glasslily",
                "moonmoss", "starorchid", "crystalfern",
                "frostpine", "iciclebell", "icelily",
            ),
            Garden.PLANTS.map { it.id },
        )
        for (p in Garden.PLANTS) {
            assertEquals("${p.id}: 3단계 성장 비용", 3, p.growthCosts.size)
            assertEquals(Garden.GROWTH_COSTS, p.growthCosts)
            assertEquals(listOf(10, 20, 30), p.growthCosts)
            assertEquals(4, Garden.STAGE_COUNT)
            assertTrue(p.name.isNotBlank())
            assertTrue(p.description.isNotBlank())
            assertTrue(p.source.isNotBlank())
            assertEquals(4, Garden.totalStagesOf(p))
            // 모든 식물은 탭 한줄 코멘트를 2개 이상 갖는다(Phase 4 인터랙션).
            assertTrue("${p.id}: 탭 코멘트", p.tapComments.size >= 2)
            assertTrue(p.tapComments.all { it.isNotBlank() })
        }
        // 온실마다 3종씩
        assertEquals(listOf("sunfern", "dewbell", "glasslily"), Garden.plantsFor(Garden.GREENHOUSE_SUNLIT).map { it.id })
        assertEquals(listOf("moonmoss", "starorchid", "crystalfern"), Garden.plantsFor(Garden.GREENHOUSE_MOONLIT).map { it.id })
        assertEquals(listOf("frostpine", "iciclebell", "icelily"), Garden.plantsFor(Garden.GREENHOUSE_WINTER).map { it.id })
        assertEquals(3, Garden.plantsFor(Garden.GREENHOUSE_SUNLIT).size)
        assertEquals(3, Garden.plantsFor(Garden.GREENHOUSE_MOONLIT).size)
        assertEquals(3, Garden.plantsFor(Garden.GREENHOUSE_WINTER).size)
        // 온실마다 처음부터 깨어 있는 식물 1종, 나머지 2종은 씨앗으로 깨운다.
        assertEquals(listOf("sunfern"), Garden.plantsFor(Garden.GREENHOUSE_SUNLIT).filter { it.startsUnlocked }.map { it.id })
        assertEquals(listOf("moonmoss"), Garden.plantsFor(Garden.GREENHOUSE_MOONLIT).filter { it.startsUnlocked }.map { it.id })
        assertEquals(listOf("frostpine"), Garden.plantsFor(Garden.GREENHOUSE_WINTER).filter { it.startsUnlocked }.map { it.id })
        assertEquals(PlantRarity.RARE, Garden.plant("glasslily").rarity)
        assertEquals(PlantRarity.RARE, Garden.plant("starorchid").rarity)
        assertEquals(PlantRarity.EPIC, Garden.plant("crystalfern").rarity)
        assertEquals(PlantRarity.COMMON, Garden.plant("sunfern").rarity)
        assertEquals(PlantRarity.COMMON, Garden.plant("moonmoss").rarity)
        assertEquals(PlantRarity.COMMON, Garden.plant("frostpine").rarity)
        assertEquals(PlantRarity.RARE, Garden.plant("iciclebell").rarity)
        assertEquals(PlantRarity.EPIC, Garden.plant("icelily").rarity)
        assertEquals(Garden.GREENHOUSE_MOONLIT, Garden.plant("moonmoss").greenhouseId)
        assertEquals(Garden.GREENHOUSE_WINTER, Garden.plant("frostpine").greenhouseId)
        assertEquals(Garden.GREENHOUSE_SUNLIT, Garden.plant("dewbell").greenhouseId)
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

        // 달빛·겨울 온실 식물도 같은 비용 커브를 쓴다.
        for (id in listOf("crystalfern", "frostpine", "iciclebell", "icelily")) {
            val moon = Garden.plant(id)
            assertEquals(10, Garden.nextCost(moon, Garden.STAGE_SEED))
            assertEquals(20, Garden.nextCost(moon, Garden.STAGE_SPROUT))
            assertEquals(30, Garden.nextCost(moon, Garden.STAGE_BUD))
            assertNull(Garden.nextCost(moon, Garden.STAGE_BLOOM))
        }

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
        // 세 온실 모두 5개(0~4단계) 단계 이름을 갖는다.
        assertEquals(3, Garden.GREENHOUSES.size)
        for (gh in Garden.GREENHOUSES) {
            assertEquals(Garden.RESTORE_MAX_STEPS + 1, gh.restoreStepNames.size)
            assertEquals(3, gh.plantIds.size)
        }
        assertEquals("잠든 온실", Garden.restoreStepName(0))
        assertEquals("잠든 달빛 온실", Garden.restoreStepName(Garden.GREENHOUSE_MOONLIT, 0))
        assertEquals("달빛 아래 피어난 온실", Garden.restoreStepName(Garden.GREENHOUSE_MOONLIT, 4))
        assertEquals("잠든 겨울 온실", Garden.restoreStepName(Garden.GREENHOUSE_WINTER, 0))
        assertEquals("눈꽃 아래 빛나는 겨울 온실", Garden.restoreStepName(Garden.GREENHOUSE_WINTER, 4))
        assertEquals("햇살 온실", Garden.greenhouse(Garden.GREENHOUSE_SUNLIT).name)
        assertEquals("달빛 온실", Garden.greenhouse(Garden.GREENHOUSE_MOONLIT).name)
        assertEquals("겨울 온실", Garden.greenhouse(Garden.GREENHOUSE_WINTER).name)
    }

    @Test
    fun `온실 해금 체인 - 달빛은 햇살 복원 4단계, 겨울은 달빛 복원 4단계면 열린다`() {
        val stepsOf = { map: Map<String, Int> -> { id: String -> map[id] ?: 0 } }
        assertTrue(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_SUNLIT, stepsOf(emptyMap()), false))
        assertFalse(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_MOONLIT, stepsOf(emptyMap()), false))
        assertFalse(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_MOONLIT, stepsOf(mapOf(Garden.GREENHOUSE_SUNLIT to 3)), false))
        assertTrue(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_MOONLIT, stepsOf(mapOf(Garden.GREENHOUSE_SUNLIT to 4)), false))
        assertTrue(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_MOONLIT, stepsOf(emptyMap()), true))

        // 겨울 온실은 달빛 온실 복원 4단계가 있어야 열린다(햇살만으로는 안 열린다).
        assertFalse(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_WINTER, stepsOf(mapOf(Garden.GREENHOUSE_SUNLIT to 4)), false))
        assertFalse(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_WINTER, stepsOf(mapOf(Garden.GREENHOUSE_MOONLIT to 3)), false))
        assertTrue(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_WINTER, stepsOf(mapOf(Garden.GREENHOUSE_MOONLIT to 4)), false))
        assertTrue(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_WINTER, stepsOf(emptyMap()), true))

        assertFalse(Garden.greenhouse(Garden.GREENHOUSE_SUNLIT).unlockedByDefault.not())
        assertFalse(Garden.greenhouse(Garden.GREENHOUSE_MOONLIT).unlockedByDefault)
        assertFalse(Garden.greenhouse(Garden.GREENHOUSE_WINTER).unlockedByDefault)
        assertEquals(Garden.GREENHOUSE_SUNLIT, Garden.prerequisiteOf(Garden.GREENHOUSE_MOONLIT)?.id)
        assertEquals(Garden.GREENHOUSE_MOONLIT, Garden.prerequisiteOf(Garden.GREENHOUSE_WINTER)?.id)
        assertNull(Garden.prerequisiteOf(Garden.GREENHOUSE_SUNLIT))
    }

    @Test
    fun `스테이지별 복원 포인트 온실 - 1~15 햇살, 16~20 달빛, 21~30 겨울`() {
        assertEquals(Garden.GREENHOUSE_SUNLIT, Garden.greenhouseForStage(1))
        assertEquals(Garden.GREENHOUSE_SUNLIT, Garden.greenhouseForStage(15))
        assertEquals(Garden.GREENHOUSE_MOONLIT, Garden.greenhouseForStage(16))
        assertEquals(Garden.GREENHOUSE_MOONLIT, Garden.greenhouseForStage(20))
        assertEquals(Garden.GREENHOUSE_WINTER, Garden.greenhouseForStage(21))
        assertEquals(Garden.GREENHOUSE_WINTER, Garden.greenhouseForStage(30))
    }

    @Test
    fun `도감 현황 - 발견 수와 개화 수를 센다 (전체 9종 · 온실별 3종)`() {
        val stages = mapOf(
            "sunfern" to 1, "dewbell" to 3, "glasslily" to 3,
            "moonmoss" to 3, "starorchid" to 0, "crystalfern" to 2,
            "frostpine" to 3, "iciclebell" to 1, "icelily" to 0,
        )
        assertEquals(7, Garden.foundCount { it != "starorchid" && it != "icelily" })
        assertEquals(9, Garden.foundCount { true })
        assertEquals(0, Garden.foundCount { false })
        assertEquals(4, Garden.bloomedCount { stages[it] ?: 0 })
        assertEquals(0, Garden.bloomedCount { 0 })
        // 온실별 집계
        assertEquals(3, Garden.foundCountIn(Garden.GREENHOUSE_SUNLIT) { true })
        assertEquals(2, Garden.foundCountIn(Garden.GREENHOUSE_MOONLIT) { it != "starorchid" })
        assertEquals(2, Garden.foundCountIn(Garden.GREENHOUSE_WINTER) { it != "icelily" })
        assertEquals(2, Garden.bloomedCountIn(Garden.GREENHOUSE_SUNLIT) { stages[it] ?: 0 })
        assertEquals(1, Garden.bloomedCountIn(Garden.GREENHOUSE_MOONLIT) { stages[it] ?: 0 })
        assertEquals(1, Garden.bloomedCountIn(Garden.GREENHOUSE_WINTER) { stages[it] ?: 0 })
    }

    @Test
    fun `탭 코멘트는 돌아가며 나오고 범위를 벗어나도 안전하다`() {
        val p = Garden.plant("frostpine")
        assertEquals(p.tapComments[0], Garden.tapComment(p, 0))
        assertEquals(p.tapComments[1], Garden.tapComment(p, 1))
        assertEquals(p.tapComments[0], Garden.tapComment(p, p.tapComments.size))
        assertEquals(Garden.tapComment(p, 0), Garden.tapComment(p, -p.tapComments.size))
    }
}
