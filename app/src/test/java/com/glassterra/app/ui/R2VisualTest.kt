package com.glassterra.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.glassterra.core.DailyChallenge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R2 「밝은 반투명 유리 + 크림·에메랄드·금빛」 단일 아트 방향 토큰 검증.
 *
 * - 프로스트 유리 칸은 밝고(명도 0.75 이상), 흰 림·연민트 테두리·금빛 강조를 쓴다
 * - 정보 패널은 짙은 에메랄드 유리 + 금빛, 배경 워시는 밝은 크림·민트
 * - 일일 도전도 1차 슬라이스에서는 햇살 온실 배경 한 곳만 노출한다
 */
class R2VisualTest {

    private fun luminance(c: Color): Float = 0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue

    @Test
    fun `프로스트 유리 판과 빈 칸은 밝은 민트-화이트다`() {
        for (c in listOf(R2.FrostHi, R2.FrostTop, R2.FrostMid, R2.FrostLow)) {
            assertTrue("lum=${luminance(c)}", luminance(c) >= 0.78f)
            assertTrue("g>=r g>=b", c.green >= c.red && c.green >= c.blue)
        }
        // 흰 림과 연민트 테두리
        assertEquals(1f, R2.FrostRim.alpha, 0.0001f)
        assertTrue(luminance(R2.FrostEdge) > luminance(R2.FrostLine))
        assertEquals(0xFFF4FCF8.toInt(), R2.FrostTop.toArgb())
    }

    @Test
    fun `정보 패널은 짙은 에메랄드 유리, 강조는 금빛 한 종이다`() {
        assertTrue(luminance(R2.PanelMid) < 0.35f)
        assertTrue(R2.PanelTop.green > R2.PanelTop.red && R2.PanelTop.green > R2.PanelTop.blue)
        assertTrue(R2.Gold.red > R2.Gold.blue)
        assertTrue(luminance(R2.GoldHi) > luminance(R2.Gold))
        assertTrue(luminance(R2.Gold) > luminance(R2.GoldDeep))
        // 크림 카드와 배경 워시
        assertTrue(luminance(R2.CreamHi) >= 0.93f)
        assertTrue(luminance(R2.WashTop) > luminance(R2.WashMid))
        assertTrue(luminance(R2.WashMid) > luminance(R2.WashBottom))
    }

    @Test
    fun `R2 퍼즐 배경은 챕터별로 밝은 워시를 쓰고 일일 도전은 햇살 온실 한 곳만 노출한다`() {
        for (ch in PuzzleChapter.entries) {
            assertTrue("${ch.name} alpha=${ch.tintAlpha}", ch.tintAlpha in 0.22f..0.36f)
        }
        assertEquals(PuzzleChapter.SUNLIT, r2PuzzleChapterOf(DailyChallenge.forDate("2026-12-22")))
        assertEquals(PuzzleChapter.SUNLIT, r2PuzzleChapterOf(DailyChallenge.forDate("2026-12-23")))
        // 기존 4온실 날짜 순환 함수는 데이터로 보존된다
        assertEquals(PuzzleChapter.AUTUMN, puzzleChapterForDailyDate("2026-12-22"))
        // 스테이지 1~10 은 모두 햇살 온실 챕터다
        for (s in 1..10) assertEquals(PuzzleChapter.SUNLIT, puzzleChapterForStage(s))
    }
}
