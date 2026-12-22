package com.glassterra.app.ui

import com.glassterra.app.meta.Garden
import com.glassterra.core.DailyChallenge
import com.glassterra.core.StageCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v11 퍼즐 배경 챕터(온실 배경·딥 틴트) 매핑 테스트. */
class PuzzleChapterTest {

    @Test
    fun `스테이지 번호로 챕터를 고른다 — 1~10 햇살 11~15 가을 16~20 달빛 21~30 겨울`() {
        assertEquals(PuzzleChapter.SUNLIT, puzzleChapterForStage(1))
        assertEquals(PuzzleChapter.SUNLIT, puzzleChapterForStage(10))
        assertEquals(PuzzleChapter.AUTUMN, puzzleChapterForStage(11))
        assertEquals(PuzzleChapter.AUTUMN, puzzleChapterForStage(15))
        assertEquals(PuzzleChapter.MOONLIT, puzzleChapterForStage(16))
        assertEquals(PuzzleChapter.MOONLIT, puzzleChapterForStage(20))
        assertEquals(PuzzleChapter.WINTER, puzzleChapterForStage(21))
        assertEquals(PuzzleChapter.WINTER, puzzleChapterForStage(30))
    }

    @Test
    fun `스테이지 카탈로그 30개가 온실 챕터 경계와 맞는다`() {
        val stages = StageCatalog.loadDefault()
        val byChapter = stages.groupBy { puzzleChapterOf(it) }
        assertEquals(10, byChapter[PuzzleChapter.SUNLIT]?.size)
        assertEquals(5, byChapter[PuzzleChapter.AUTUMN]?.size)
        assertEquals(5, byChapter[PuzzleChapter.MOONLIT]?.size)
        assertEquals(10, byChapter[PuzzleChapter.WINTER]?.size)
        // 배경·온실 id 도 챕터마다 하나씩 연결된다.
        assertEquals(Garden.GREENHOUSE_SUNLIT, PuzzleChapter.SUNLIT.greenhouseId)
        assertEquals(Garden.GREENHOUSE_AUTUMN, PuzzleChapter.AUTUMN.greenhouseId)
        assertEquals(Garden.GREENHOUSE_MOONLIT, PuzzleChapter.MOONLIT.greenhouseId)
        assertEquals(Garden.GREENHOUSE_WINTER, PuzzleChapter.WINTER.greenhouseId)
    }

    @Test
    fun `온실 배경 이미지 리소스 4종은 챕터마다 서로 다르다`() {
        val res = PuzzleChapter.entries.map { puzzleChapterBgRes(it) }
        assertEquals(4, res.toSet().size)
    }

    @Test
    fun `일일 도전은 날짜에 따라 4온실 분위기를 순환한다`() {
        assertEquals(PuzzleChapter.entries[Math.floorMod(DailyChallenge.epochDay("2026-12-20"), 4)], puzzleChapterForDailyDate("2026-12-20"))
        assertEquals(PuzzleChapter.SUNLIT, puzzleChapterForDailyDate("2026-12-21"))
        assertEquals(PuzzleChapter.AUTUMN, puzzleChapterForDailyDate("2026-12-22"))
        assertEquals(PuzzleChapter.MOONLIT, puzzleChapterForDailyDate("2026-12-23"))
        // 같은 날짜는 항상 같은 챕터
        assertEquals(puzzleChapterForDailyDate("2026-12-22"), puzzleChapterForDailyDate("2026-12-22"))
        // 일일 도전 StageConfig 도 날짜 테마를 그대로 따른다.
        val daily = DailyChallenge.forDate("2026-12-22")
        assertEquals(PuzzleChapter.AUTUMN, puzzleChapterOf(daily))
    }

    @Test
    fun `R2 밝은 워시 오버레이 알파는 0점22~0점36 범위 안이다`() {
        // R0 결정 4: 어두운 딥 틴트(0.62~0.72)를 걷어 내고 밝은 크림·민트 워시로 바꿨다.
        for (ch in PuzzleChapter.entries) {
            assertTrue("${ch.name} tintAlpha=${ch.tintAlpha}", ch.tintAlpha in 0.22f..0.36f)
            // 워시 색은 밝은 색이어야 한다(명도 0.65 이상)
            val lum = 0.2126f * ch.tintColor.red + 0.7152f * ch.tintColor.green + 0.0722f * ch.tintColor.blue
            assertTrue("${ch.name} lum=$lum", lum >= 0.65f)
        }
    }
}
