package com.glassterra.app.meta

import com.glassterra.core.StageCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * GLASS TERRA R2 — 1차 버티컬 슬라이스 노출 범위(R0 결정 3)와 데이터 보존 검증.
 *
 * - UI 노출: 햇살 온실 1곳 · 식물 3종 · 스테이지 1~10
 * - 보존: 스테이지 11~30, 가을·달빛·겨울 온실, 나머지 식물 9종 (삭제 없음)
 */
class VerticalSliceTest {

    private val stages = StageCatalog.loadDefault()

    @Test
    fun `1차 노출 스테이지는 1~10 뿐이고 11~30 은 COMING SOON 잠금이다`() {
        assertEquals(10, VerticalSlice.VISIBLE_STAGE_COUNT)
        for (s in 1..10) {
            assertTrue("stage=$s", VerticalSlice.isStageExposed(s))
            assertFalse("stage=$s", VerticalSlice.isStageComingSoon(s))
        }
        for (s in 11..30) {
            assertFalse("stage=$s", VerticalSlice.isStageExposed(s))
            assertTrue("stage=$s", VerticalSlice.isStageComingSoon(s))
        }
        assertFalse(VerticalSlice.isStageExposed(0))
        val exposed = VerticalSlice.exposedStages(stages)
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10), exposed.map { it.stage })
        assertEquals(20, VerticalSlice.comingSoonStageCount(stages))
        assertEquals("COMING SOON", VerticalSlice.COMING_SOON_LABEL)
    }

    @Test
    fun `1차 노출 온실은 햇살 온실 1곳이고 나머지 3온실은 데이터로 보존된다`() {
        assertEquals(listOf(Garden.GREENHOUSE_SUNLIT), VerticalSlice.visibleGreenhouseIds)
        assertEquals(listOf("sunlit"), VerticalSlice.exposedGreenhouses().map { it.id })
        assertEquals(listOf("autumn", "moonlit", "winter"), VerticalSlice.comingSoonGreenhouses().map { it.id })
        // 원본 온실 데이터 4곳은 그대로 남아 있다
        assertEquals(4, Garden.GREENHOUSES.size)
        for (gh in Garden.GREENHOUSES) {
            assertTrue("gh=${gh.id}", gh.plantIds.size == 3)
            assertEquals(5, gh.restoreStepNames.size)
        }
        // 가을·달빛·겨울 온실의 스테이지 11~30 복원 포인트 매핑도 그대로 살아 있다
        assertEquals(Garden.GREENHOUSE_AUTUMN, Garden.greenhouseForStage(11))
        assertEquals(Garden.GREENHOUSE_AUTUMN, Garden.greenhouseForStage(15))
        assertEquals(Garden.GREENHOUSE_MOONLIT, Garden.greenhouseForStage(16))
        assertEquals(Garden.GREENHOUSE_MOONLIT, Garden.greenhouseForStage(20))
        assertEquals(Garden.GREENHOUSE_WINTER, Garden.greenhouseForStage(21))
        assertEquals(Garden.GREENHOUSE_WINTER, Garden.greenhouseForStage(30))
    }

    @Test
    fun `1차 노출 식물은 햇살 온실 3종이고 나머지 9종은 보존된다`() {
        val exposed = VerticalSlice.exposedPlants()
        assertEquals(listOf("sunfern", "dewbell", "glasslily"), exposed.map { it.id })
        assertTrue(exposed.all { it.greenhouseId == Garden.GREENHOUSE_SUNLIT })
        assertEquals(3, exposed.size)
        assertEquals(12, Garden.PLANTS.size)
        assertEquals(9, VerticalSlice.comingSoonPlantCount())
        // 나머지 온실 식물 정의도 그대로 남아 있다
        assertEquals(3, Garden.plantsFor(Garden.GREENHOUSE_AUTUMN).size)
        assertEquals(3, Garden.plantsFor(Garden.GREENHOUSE_MOONLIT).size)
        assertEquals(3, Garden.plantsFor(Garden.GREENHOUSE_WINTER).size)
        for (p in Garden.PLANTS) {
            assertEquals("plant=${p.id}", 3, p.growthCosts.size)
        }
    }

    @Test
    fun `스테이지 11~30 데이터는 재설계 이후에도 그대로 보존되어 있다`() {
        // 30개 전체가 카탈로그에 있고, 11~30 은 제목·목표·이동 수가 비어 있지 않다
        assertEquals(30, stages.size)
        for (cfg in stages.filter { it.stage >= 11 }) {
            assertTrue("stage=${cfg.stage}", cfg.title.isNotBlank())
            assertTrue("stage=${cfg.stage}", cfg.goals.isNotEmpty())
            assertTrue("stage=${cfg.stage}", cfg.moves > 0)
        }
        // 11~15 가을 · 16~20 달빛 · 21~30 겨울 챕터가 모두 남아 있다
        val byChapter = stages.groupBy { Garden.greenhouseForStage(it.stage) }
        assertEquals(10, byChapter[Garden.GREENHOUSE_SUNLIT]?.size)
        assertEquals(5, byChapter[Garden.GREENHOUSE_AUTUMN]?.size)
        assertEquals(5, byChapter[Garden.GREENHOUSE_MOONLIT]?.size)
        assertEquals(10, byChapter[Garden.GREENHOUSE_WINTER]?.size)
        // R1 에서 재설계한 1~10 도 그대로다
        assertEquals("첫 번째 정원", stages[0].title)
        assertEquals("파문의 길", stages[2].title)
        assertEquals("햇살 온실의 문", stages[9].title)
    }
}
