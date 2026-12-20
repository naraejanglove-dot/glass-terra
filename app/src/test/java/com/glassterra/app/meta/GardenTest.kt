package com.glassterra.app.meta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 온실 4곳(햇살·가을·달빛·겨울)·식물 12종·성장 비용·복원 단계·탭 코멘트 순수 로직 테스트. */
class GardenTest {

    @Test
    fun `식물은 12종이고 온실마다 3종, 모두 씨앗에서 개화까지 4단계를 가진다`() {
        assertEquals(12, Garden.PLANTS.size)
        assertEquals(12, Garden.PLANTS.map { it.id }.toSet().size)
        assertEquals(
            listOf(
                "sunfern", "dewbell", "glasslily",
                "maplebonsai", "pumpkinlantern", "goldchrys",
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
        assertEquals(listOf("maplebonsai", "pumpkinlantern", "goldchrys"), Garden.plantsFor(Garden.GREENHOUSE_AUTUMN).map { it.id })
        assertEquals(listOf("moonmoss", "starorchid", "crystalfern"), Garden.plantsFor(Garden.GREENHOUSE_MOONLIT).map { it.id })
        assertEquals(listOf("frostpine", "iciclebell", "icelily"), Garden.plantsFor(Garden.GREENHOUSE_WINTER).map { it.id })
        assertEquals(3, Garden.plantsFor(Garden.GREENHOUSE_SUNLIT).size)
        assertEquals(3, Garden.plantsFor(Garden.GREENHOUSE_AUTUMN).size)
        assertEquals(3, Garden.plantsFor(Garden.GREENHOUSE_MOONLIT).size)
        assertEquals(3, Garden.plantsFor(Garden.GREENHOUSE_WINTER).size)
        // 온실마다 처음부터 깨어 있는 식물 1종, 나머지 2종은 씨앗으로 깨운다.
        assertEquals(listOf("sunfern"), Garden.plantsFor(Garden.GREENHOUSE_SUNLIT).filter { it.startsUnlocked }.map { it.id })
        assertEquals(listOf("maplebonsai"), Garden.plantsFor(Garden.GREENHOUSE_AUTUMN).filter { it.startsUnlocked }.map { it.id })
        assertEquals(listOf("moonmoss"), Garden.plantsFor(Garden.GREENHOUSE_MOONLIT).filter { it.startsUnlocked }.map { it.id })
        assertEquals(listOf("frostpine"), Garden.plantsFor(Garden.GREENHOUSE_WINTER).filter { it.startsUnlocked }.map { it.id })
        assertEquals(PlantRarity.RARE, Garden.plant("glasslily").rarity)
        assertEquals(PlantRarity.COMMON, Garden.plant("maplebonsai").rarity)
        assertEquals(PlantRarity.RARE, Garden.plant("pumpkinlantern").rarity)
        assertEquals(PlantRarity.EPIC, Garden.plant("goldchrys").rarity)
        assertEquals(PlantRarity.RARE, Garden.plant("starorchid").rarity)
        assertEquals(PlantRarity.EPIC, Garden.plant("crystalfern").rarity)
        assertEquals(PlantRarity.COMMON, Garden.plant("sunfern").rarity)
        assertEquals(PlantRarity.COMMON, Garden.plant("moonmoss").rarity)
        assertEquals(PlantRarity.COMMON, Garden.plant("frostpine").rarity)
        assertEquals(PlantRarity.RARE, Garden.plant("iciclebell").rarity)
        assertEquals(PlantRarity.EPIC, Garden.plant("icelily").rarity)
        assertEquals(Garden.GREENHOUSE_AUTUMN, Garden.plant("maplebonsai").greenhouseId)
        assertEquals(Garden.GREENHOUSE_AUTUMN, Garden.plant("pumpkinlantern").greenhouseId)
        assertEquals(Garden.GREENHOUSE_AUTUMN, Garden.plant("goldchrys").greenhouseId)
        assertEquals(Garden.GREENHOUSE_MOONLIT, Garden.plant("moonmoss").greenhouseId)
        assertEquals(Garden.GREENHOUSE_WINTER, Garden.plant("frostpine").greenhouseId)
        assertEquals(Garden.GREENHOUSE_SUNLIT, Garden.plant("dewbell").greenhouseId)
        // 가을 식물 이름은 기획된 이름 그대로다.
        assertEquals("단풍 분재", Garden.plant("maplebonsai").name)
        assertEquals("호박등 꽃", Garden.plant("pumpkinlantern").name)
        assertEquals("황금 국화", Garden.plant("goldchrys").name)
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

        // 가을·달빛·겨울 온실 식물도 같은 비용 커브를 쓴다.
        for (id in listOf("maplebonsai", "pumpkinlantern", "goldchrys", "crystalfern", "frostpine", "iciclebell", "icelily")) {
            val other = Garden.plant(id)
            assertEquals(10, Garden.nextCost(other, Garden.STAGE_SEED))
            assertEquals(20, Garden.nextCost(other, Garden.STAGE_SPROUT))
            assertEquals(30, Garden.nextCost(other, Garden.STAGE_BUD))
            assertNull(Garden.nextCost(other, Garden.STAGE_BLOOM))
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
        // 가을 온실 첫 식물도 같다.
        assertTrue(Garden.canGrow(Garden.plant("maplebonsai"), Garden.STAGE_SEED, firstStageReward))
    }

    @Test
    fun `온실 복원 - 첫 클리어 2점, 재클리어 1점, 10스테이지 챕터는 8점마다 5스테이지 챕터는 4점마다 1단계 최대 4단계`() {
        assertEquals(2, Garden.restorePointsForClear(true))
        assertEquals(1, Garden.restorePointsForClear(false))
        // 햇살·겨울(10스테이지 챕터)은 8점/단계
        assertEquals(8, Garden.greenhouse(Garden.GREENHOUSE_SUNLIT).restorePointsPerStep)
        assertEquals(8, Garden.greenhouse(Garden.GREENHOUSE_WINTER).restorePointsPerStep)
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
        assertEquals(3, Garden.restoreStep(Garden.GREENHOUSE_WINTER, 31))
        assertEquals(4, Garden.restoreStep(Garden.GREENHOUSE_WINTER, 32))
        // 가을·달빛(5스테이지 챕터)은 4점/단계 — 11~15 첫 클리어(10점)+재클리어 6점 = 16점으로 4단계에 닿는다.
        assertEquals(4, Garden.greenhouse(Garden.GREENHOUSE_AUTUMN).restorePointsPerStep)
        assertEquals(4, Garden.greenhouse(Garden.GREENHOUSE_MOONLIT).restorePointsPerStep)
        assertEquals(0, Garden.restoreStep(Garden.GREENHOUSE_AUTUMN, 0))
        assertEquals(0, Garden.restoreStep(Garden.GREENHOUSE_AUTUMN, 3))
        assertEquals(1, Garden.restoreStep(Garden.GREENHOUSE_AUTUMN, 4))
        assertEquals(2, Garden.restoreStep(Garden.GREENHOUSE_AUTUMN, 8))
        assertEquals(3, Garden.restoreStep(Garden.GREENHOUSE_AUTUMN, 12))
        assertEquals(4, Garden.restoreStep(Garden.GREENHOUSE_AUTUMN, 16))
        assertEquals(4, Garden.restoreStep(Garden.GREENHOUSE_AUTUMN, 999))
        assertEquals(4, Garden.restoreStep(Garden.GREENHOUSE_MOONLIT, 16))
        assertEquals(4, Garden.pointsToNextRestore(Garden.GREENHOUSE_AUTUMN, 0))
        assertEquals(1, Garden.pointsToNextRestore(Garden.GREENHOUSE_AUTUMN, 3))
        assertEquals(0, Garden.pointsToNextRestore(Garden.GREENHOUSE_AUTUMN, 16))
        assertEquals(Garden.RESTORE_MAX_STEPS + 1, Garden.RESTORE_STEP_NAMES.size)
        assertNotNull(Garden.restoreStepName(2))
        // 첫 클리어(2점) 넷 = 8점 → 1단계: 마일스톤 1~4를 깨면 온실이 한 단계 복원된다.
        assertEquals(1, Garden.restoreStep(4 * Garden.restorePointsForClear(true)))
        // 네 온실 모두 5개(0~4단계) 단계 이름을 갖는다.
        assertEquals(4, Garden.GREENHOUSES.size)
        for (gh in Garden.GREENHOUSES) {
            assertEquals(Garden.RESTORE_MAX_STEPS + 1, gh.restoreStepNames.size)
            assertEquals(3, gh.plantIds.size)
        }
        assertEquals("잠든 온실", Garden.restoreStepName(0))
        assertEquals("잠든 가을 온실", Garden.restoreStepName(Garden.GREENHOUSE_AUTUMN, 0))
        assertEquals("단풍 아래 피어난 가을 온실", Garden.restoreStepName(Garden.GREENHOUSE_AUTUMN, 4))
        assertEquals("잠든 달빛 온실", Garden.restoreStepName(Garden.GREENHOUSE_MOONLIT, 0))
        assertEquals("달빛 아래 피어난 온실", Garden.restoreStepName(Garden.GREENHOUSE_MOONLIT, 4))
        assertEquals("잠든 겨울 온실", Garden.restoreStepName(Garden.GREENHOUSE_WINTER, 0))
        assertEquals("눈꽃 아래 빛나는 겨울 온실", Garden.restoreStepName(Garden.GREENHOUSE_WINTER, 4))
        assertEquals("햇살 온실", Garden.greenhouse(Garden.GREENHOUSE_SUNLIT).name)
        assertEquals("가을 온실", Garden.greenhouse(Garden.GREENHOUSE_AUTUMN).name)
        assertEquals("달빛 온실", Garden.greenhouse(Garden.GREENHOUSE_MOONLIT).name)
        assertEquals("겨울 온실", Garden.greenhouse(Garden.GREENHOUSE_WINTER).name)
    }

    @Test
    fun `온실 순서는 햇살·가을·달빛·겨울이고 해금 체인은 가을은 햇살, 달빛은 가을, 겨울은 달빛 복원 4단계다`() {
        assertEquals(
            listOf(
                Garden.GREENHOUSE_SUNLIT,
                Garden.GREENHOUSE_AUTUMN,
                Garden.GREENHOUSE_MOONLIT,
                Garden.GREENHOUSE_WINTER,
            ),
            Garden.GREENHOUSES.map { it.id },
        )
        val stepsOf = { map: Map<String, Int> -> { id: String -> map[id] ?: 0 } }
        assertTrue(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_SUNLIT, stepsOf(emptyMap()), false))
        // 가을 온실: 햇살 온실 완전 복원
        assertFalse(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_AUTUMN, stepsOf(emptyMap()), false))
        assertFalse(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_AUTUMN, stepsOf(mapOf(Garden.GREENHOUSE_SUNLIT to 3)), false))
        assertTrue(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_AUTUMN, stepsOf(mapOf(Garden.GREENHOUSE_SUNLIT to 4)), false))
        assertTrue(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_AUTUMN, stepsOf(emptyMap()), true))

        // 달빛 온실: 가을 온실 완전 복원(햇살만으로는 안 열린다).
        assertFalse(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_MOONLIT, stepsOf(mapOf(Garden.GREENHOUSE_SUNLIT to 4)), false))
        assertFalse(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_MOONLIT, stepsOf(mapOf(Garden.GREENHOUSE_AUTUMN to 3)), false))
        assertTrue(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_MOONLIT, stepsOf(mapOf(Garden.GREENHOUSE_AUTUMN to 4)), false))
        assertTrue(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_MOONLIT, stepsOf(mapOf(Garden.GREENHOUSE_SUNLIT to 4, Garden.GREENHOUSE_AUTUMN to 4)), false))
        assertTrue(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_MOONLIT, stepsOf(emptyMap()), true))

        // 겨울 온실은 달빛 온실 복원 4단계가 있어야 열린다.
        assertFalse(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_WINTER, stepsOf(mapOf(Garden.GREENHOUSE_SUNLIT to 4, Garden.GREENHOUSE_AUTUMN to 4)), false))
        assertFalse(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_WINTER, stepsOf(mapOf(Garden.GREENHOUSE_MOONLIT to 3)), false))
        assertTrue(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_WINTER, stepsOf(mapOf(Garden.GREENHOUSE_MOONLIT to 4)), false))
        assertTrue(Garden.isGreenhouseUnlocked(Garden.GREENHOUSE_WINTER, stepsOf(emptyMap()), true))
        // 테스트용 전체 열기는 4개 온실을 모두 연다.
        for (id in Garden.GREENHOUSES.map { it.id }) {
            assertTrue(Garden.isGreenhouseUnlocked(id, stepsOf(emptyMap()), true))
        }

        assertTrue(Garden.greenhouse(Garden.GREENHOUSE_SUNLIT).unlockedByDefault)
        assertFalse(Garden.greenhouse(Garden.GREENHOUSE_AUTUMN).unlockedByDefault)
        assertFalse(Garden.greenhouse(Garden.GREENHOUSE_MOONLIT).unlockedByDefault)
        assertFalse(Garden.greenhouse(Garden.GREENHOUSE_WINTER).unlockedByDefault)
        assertNull(Garden.prerequisiteOf(Garden.GREENHOUSE_SUNLIT))
        assertEquals(Garden.GREENHOUSE_SUNLIT, Garden.prerequisiteOf(Garden.GREENHOUSE_AUTUMN)?.id)
        assertEquals(Garden.GREENHOUSE_AUTUMN, Garden.prerequisiteOf(Garden.GREENHOUSE_MOONLIT)?.id)
        assertEquals(Garden.GREENHOUSE_MOONLIT, Garden.prerequisiteOf(Garden.GREENHOUSE_WINTER)?.id)
    }

    @Test
    fun `스테이지별 복원 포인트 온실 - 1~10 햇살, 11~15 가을, 16~20 달빛, 21~30 겨울`() {
        assertEquals(Garden.GREENHOUSE_SUNLIT, Garden.greenhouseForStage(1))
        assertEquals(Garden.GREENHOUSE_SUNLIT, Garden.greenhouseForStage(10))
        assertEquals(Garden.GREENHOUSE_AUTUMN, Garden.greenhouseForStage(11))
        assertEquals(Garden.GREENHOUSE_AUTUMN, Garden.greenhouseForStage(15))
        assertEquals(Garden.GREENHOUSE_MOONLIT, Garden.greenhouseForStage(16))
        assertEquals(Garden.GREENHOUSE_MOONLIT, Garden.greenhouseForStage(20))
        assertEquals(Garden.GREENHOUSE_WINTER, Garden.greenhouseForStage(21))
        assertEquals(Garden.GREENHOUSE_WINTER, Garden.greenhouseForStage(30))
    }

    @Test
    fun `각 온실은 스테이지 첫 클리어와 재클리어만으로 4단계까지 충분히 복원할 수 있다`() {
        // 햇살(1~10)·겨울(21~30): 10스테이지 첫 클리어 20점 → 2단계, 재클리어 12점 추가면 32점 = 4단계.
        val tenStageFirst = 10 * Garden.restorePointsForClear(true)
        assertEquals(20, tenStageFirst)
        assertEquals(2, Garden.restoreStep(Garden.GREENHOUSE_SUNLIT, tenStageFirst))
        assertEquals(4, Garden.restoreStep(Garden.GREENHOUSE_SUNLIT, tenStageFirst + 12 * Garden.restorePointsForClear(false)))
        assertEquals(4, Garden.restoreStep(Garden.GREENHOUSE_WINTER, tenStageFirst + 12 * Garden.restorePointsForClear(false)))
        // 가을(11~15)·달빛(16~20): 5스테이지 첫 클리어 10점 → 2단계, 재클리어 6점 추가면 16점 = 4단계.
        val fiveStageFirst = 5 * Garden.restorePointsForClear(true)
        assertEquals(10, fiveStageFirst)
        assertEquals(2, Garden.restoreStep(Garden.GREENHOUSE_AUTUMN, fiveStageFirst))
        assertEquals(3, Garden.restoreStep(Garden.GREENHOUSE_AUTUMN, fiveStageFirst + 2 * Garden.restorePointsForClear(false)))
        assertEquals(4, Garden.restoreStep(Garden.GREENHOUSE_AUTUMN, fiveStageFirst + 6 * Garden.restorePointsForClear(false)))
        assertEquals(4, Garden.restoreStep(Garden.GREENHOUSE_MOONLIT, fiveStageFirst + 6 * Garden.restorePointsForClear(false)))
    }

    @Test
    fun `도감 현황 - 발견 수와 개화 수를 센다 (전체 12종 · 온실별 3종)`() {
        val stages = mapOf(
            "sunfern" to 1, "dewbell" to 3, "glasslily" to 3,
            "maplebonsai" to 3, "pumpkinlantern" to 1, "goldchrys" to 0,
            "moonmoss" to 3, "starorchid" to 0, "crystalfern" to 2,
            "frostpine" to 3, "iciclebell" to 1, "icelily" to 0,
        )
        assertEquals(9, Garden.foundCount { it != "starorchid" && it != "goldchrys" && it != "icelily" })
        assertEquals(12, Garden.foundCount { true })
        assertEquals(0, Garden.foundCount { false })
        assertEquals(5, Garden.bloomedCount { stages[it] ?: 0 })
        assertEquals(0, Garden.bloomedCount { 0 })
        // 온실별 집계
        assertEquals(3, Garden.foundCountIn(Garden.GREENHOUSE_SUNLIT) { true })
        assertEquals(2, Garden.foundCountIn(Garden.GREENHOUSE_AUTUMN) { it != "goldchrys" })
        assertEquals(2, Garden.foundCountIn(Garden.GREENHOUSE_MOONLIT) { it != "starorchid" })
        assertEquals(2, Garden.foundCountIn(Garden.GREENHOUSE_WINTER) { it != "icelily" })
        assertEquals(2, Garden.bloomedCountIn(Garden.GREENHOUSE_SUNLIT) { stages[it] ?: 0 })
        assertEquals(1, Garden.bloomedCountIn(Garden.GREENHOUSE_AUTUMN) { stages[it] ?: 0 })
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
        // 가을 식물도 탭 코멘트가 3개씩 돌아간다.
        for (id in listOf("maplebonsai", "pumpkinlantern", "goldchrys")) {
            val plant = Garden.plant(id)
            assertEquals(3, plant.tapComments.size)
            assertEquals(plant.tapComments[0], Garden.tapComment(plant, plant.tapComments.size))
        }
    }
    @Test
    fun `온실 꾸미기 장식 스냅 슬롯은 4곳이고 복원 1~4단계에 하나씩 해금된다`() {
        assertEquals(4, Garden.DECO_SLOTS.size)
        assertEquals(
            listOf(Garden.DECO_BENCH, Garden.DECO_FOUNTAIN, Garden.DECO_LANTERN, Garden.DECO_ARCH),
            Garden.DECO_SLOTS.map { it.id },
        )
        assertEquals(4, Garden.DECO_SLOTS.map { it.id }.toSet().size)
        // 복원 단계 1~4에 하나씩 해금된다.
        assertEquals(listOf(1, 2, 3, 4), Garden.DECO_SLOTS.map { it.unlockStep })
        for (slot in Garden.DECO_SLOTS) {
            assertEquals(slot, Garden.decoSlot(slot.id))
            assertTrue("${slot.id}: 이름", slot.name.isNotBlank())
            assertTrue("${slot.id}: 설명", slot.caption.isNotBlank())
            // 테마별 스타일 3종(기본·유리·오크)
            assertEquals(3, slot.styles.size)
            assertEquals(
                listOf(Garden.DECO_STYLE_DEFAULT, Garden.DECO_STYLE_GLASS, Garden.DECO_STYLE_OAK),
                slot.styles.map { it.id },
            )
            assertEquals(3, slot.styles.map { it.name }.toSet().size)
            assertTrue(slot.styles.all { it.name.isNotBlank() && it.caption.isNotBlank() })
        }
        // 해금 목록
        assertTrue(Garden.unlockedDecoSlots(0).isEmpty())
        assertEquals(listOf(Garden.DECO_BENCH), Garden.unlockedDecoSlots(1).map { it.id })
        assertEquals(listOf(Garden.DECO_BENCH, Garden.DECO_FOUNTAIN), Garden.unlockedDecoSlots(2).map { it.id })
        assertEquals(
            listOf(Garden.DECO_BENCH, Garden.DECO_FOUNTAIN, Garden.DECO_LANTERN),
            Garden.unlockedDecoSlots(3).map { it.id },
        )
        assertEquals(4, Garden.unlockedDecoSlots(4).size)
        assertEquals(4, Garden.unlockedDecoSlots(99).size)
        for (slot in Garden.DECO_SLOTS) {
            assertFalse(Garden.isDecoSlotUnlocked(slot, slot.unlockStep - 1))
            assertTrue(Garden.isDecoSlotUnlocked(slot, slot.unlockStep))
            assertEquals(slot.unlockStep, Garden.restoreStepsUntilDecoUnlock(slot, 0))
            assertEquals(1, Garden.restoreStepsUntilDecoUnlock(slot, slot.unlockStep - 1))
            assertEquals(0, Garden.restoreStepsUntilDecoUnlock(slot, slot.unlockStep))
            assertEquals(0, Garden.restoreStepsUntilDecoUnlock(slot, 4))
        }
        // 스타일 조회: 모르는 id·null 이면 기본 스타일
        val bench = Garden.decoSlot(Garden.DECO_BENCH)
        assertEquals(Garden.DECO_STYLE_GLASS, Garden.decoStyle(bench, Garden.DECO_STYLE_GLASS).id)
        assertEquals(Garden.DECO_STYLE_OAK, Garden.decoStyle(bench, Garden.DECO_STYLE_OAK).id)
        assertEquals(Garden.DECO_STYLE_DEFAULT, Garden.decoStyle(bench, "unknown").id)
        assertEquals(Garden.DECO_STYLE_DEFAULT, Garden.decoStyle(bench, null).id)
    }

    @Test(expected = IllegalStateException::class)
    fun `알 수 없는 장식 슬롯 id 는 거부한다`() {
        Garden.decoSlot("statue")
    }

}
