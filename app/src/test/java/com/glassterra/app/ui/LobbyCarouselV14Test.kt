package com.glassterra.app.ui

import com.glassterra.core.StageCatalog
import com.glassterra.core.StageConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * GLASS TERRA v14 — 로비 v2.2 3단 유리 돔 캐러셀 모델 검증.
 *
 * - 첫 진입 챕터(`hubChapterForStage`)가 퍼즐 배경 챕터(`puzzleChapterForStage`)와 항상 일치
 * - 캐러셀 세 자리(LEFT · CENTER · RIGHT)가 4챕터를 순환
 * - 옆 돔 축소 배율·불투명도·가로 오프셋 같은 v2.2 싱크 상수
 * - 돔 받침대 앞 리본 이름표·진행 배지 문구
 */
class LobbyCarouselV14Test {

    private val stages: List<StageConfig> = StageCatalog.loadDefault()

    @Test
    fun `첫 진입 챕터는 퍼즐 배경 챕터와 스테이지 1~30 모두에서 일치한다`() {
        for (stage in 1..30) {
            val puzzle = puzzleChapterForStage(stage)
            val hub = hubChapterForStage(stage)
            assertEquals("stage=$stage", puzzle.greenhouseId, hub.greenhouseId)
            assertEquals(hub, hubChapterOfPuzzle(puzzle))
            assertEquals(hub, hubChapterOfStage(stage))
        }
        assertEquals(30, stages.size)
    }

    @Test
    fun `스테이지 1의 기본 챕터는 햇살 온실이고 11·16·21에서 챕터가 바뀐다`() {
        assertEquals(HubChapter.SUNLIT, hubChapterForStage(1))
        assertEquals(HubChapter.SUNLIT, hubChapterForStage(10))
        assertEquals(HubChapter.AUTUMN, hubChapterForStage(11))
        assertEquals(HubChapter.MOONLIT, hubChapterForStage(16))
        assertEquals(HubChapter.WINTER, hubChapterForStage(21))
        // 퍼즐 배경과도 같은 온실
        assertEquals("sunlit", puzzleChapterForStage(1).greenhouseId)
        assertEquals(hubChapterForStage(1).greenhouseId, puzzleChapterForStage(1).greenhouseId)
    }

    @Test
    fun `캐러셀 세 자리는 왼쪽 이전·가운데 선택·오른쪽 다음으로 4챕터를 순환한다`() {
        assertEquals(3, HubSlot.entries.size)
        for (center in HubChapter.entries) {
            assertEquals(center, hubCarouselChapter(center, HubSlot.CENTER))
            assertEquals(hubChapterStep(center, -1), hubCarouselChapter(center, HubSlot.LEFT))
            assertEquals(hubChapterStep(center, +1), hubCarouselChapter(center, HubSlot.RIGHT))
        }
        // 햇살의 양옆은 겨울(이전)과 가을(다음)
        assertEquals(HubChapter.WINTER, hubCarouselChapter(HubChapter.SUNLIT, HubSlot.LEFT))
        assertEquals(HubChapter.AUTUMN, hubCarouselChapter(HubChapter.SUNLIT, HubSlot.RIGHT))
        // 세 자리가 서로 다른 챕터
        for (center in HubChapter.entries) {
            val three = HubSlot.entries.map { hubCarouselChapter(center, it) }
            assertEquals(3, three.toSet().size)
        }
    }

    @Test
    fun `v2_2 싱크 상수 — 옆 돔은 62퍼센트 크기 78퍼센트 불투명으로 좌우에 놓인다`() {
        assertEquals(0.62f, HUB_SIDE_SCALE, 0.001f)
        assertEquals(0.78f, HUB_SIDE_ALPHA, 0.001f)
        assertTrue(HUB_SIDE_SCALE in 0.55f..0.70f)
        assertTrue(HUB_SIDE_ALPHA in 0.70f..0.85f)
        assertTrue(HUB_SIDE_OFFSET_FRACTION in 0.70f..0.95f)
        assertTrue(HUB_CAROUSEL_MS in 150..400)
    }

    @Test
    fun `돔 이름표는 영문 세리프 이름이고 배지는 열림별 수 잠금 문구다`() {
        assertEquals("Sunny Greenhouse", hubRibbonName(HubChapter.SUNLIT))
        assertEquals("Autumn Garden", hubRibbonName(HubChapter.AUTUMN))
        assertEquals("Moonlit Garden", hubRibbonName(HubChapter.MOONLIT))
        assertEquals("Winter Garden", hubRibbonName(HubChapter.WINTER))

        val stars = { s: Int -> if (s in 1..4) 3 else 0 }
        assertEquals("⭐ 12/30", hubRibbonBadgeText(HubChapter.SUNLIT, stars, unlocked = true))
        assertEquals("🔒 잠김", hubRibbonBadgeText(HubChapter.SUNLIT, stars, unlocked = false))
        assertEquals("🔒 잠김", hubRibbonBadgeText(HubChapter.AUTUMN, stars, unlocked = false))
    }
}
