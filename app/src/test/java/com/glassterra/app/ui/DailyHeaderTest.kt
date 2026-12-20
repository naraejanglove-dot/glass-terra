package com.glassterra.app.ui

import com.glassterra.core.DailyChallenge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v12 일일 도전 헤더 제목 잘림(`일일 도전 · 가...`) 수정 검증.
 *
 * 제목은 짧은 `일일 도전` 한 줄(가용 폭 안에 여유 있게 들어감), 긴 템플릿 부제는
 * 아래 보조 줄(9.5sp · 최대 2줄)로 내려 네 템플릿 모두 기본 글씨에서 잘리지 않는다.
 */
class DailyHeaderTest {

    /** 2026-12-20 ~ 23 은 일일 도전 템플릿 4종을 하루씩 모두 덮는다. */
    private val dates = listOf("2026-12-20", "2026-12-21", "2026-12-22", "2026-12-23")

    @Test
    fun `일일 도전 제목은 짧은 한 줄이다`() {
        assertEquals("일일 도전", DAILY_HEADER_TITLE)
        assertEquals("일일 도전", dailyHeaderTitle())
        assertFalse(dailyHeaderTitle().contains("..."))
        // 15sp 굵은 글씨로도 가용 폭(124dp) 안에 들어가고, 큰 글씨(1.5×)에서도 여유가 있다
        val w = estimatedTextWidthDp(dailyHeaderTitle(), 15f)
        assertTrue("w=$w", w <= DAILY_HEADER_USABLE_WIDTH_DP)
        assertTrue("w1.5=${w * 1.5f * 1.15f}", w * 1.5f * 1.15f <= DAILY_HEADER_USABLE_WIDTH_DP)
        // 예전처럼 긴 제목(`일일 도전 · <부제>`)을 한 줄에 욱여넣지 않는다
        for (date in dates) {
            val longTitle = "일일 도전 · ${DailyChallenge.forDate(date).subtitle}"
            assertTrue(
                "$longTitle 는 한 줄에 안 들어간다(예전 잘림 재현)",
                estimatedTextWidthDp(longTitle, 15f) * 1.15f > DAILY_HEADER_USABLE_WIDTH_DP,
            )
        }
    }

    @Test
    fun `네 가지 일일 템플릿 부제가 보조 줄 2줄 안에 모두 들어간다`() {
        val subtitles = dates.map { DailyChallenge.forDate(it).subtitle }
        assertEquals(4, subtitles.toSet().size)
        val capacity = DAILY_HEADER_USABLE_WIDTH_DP * DAILY_HEADER_SUBTITLE_MAX_LINES
        for (sub in subtitles) {
            val w = estimatedTextWidthDp(sub, DAILY_HEADER_SUBTITLE_FONT_SP)
            assertTrue("'$sub' w=$w capacity=$capacity", w * 1.15f <= capacity)
            // 기본 글씨와 큰 글씨(1.3×)에서도 2줄 안에 들어간다
            assertTrue("'$sub' 1.3x", w * 1.15f * 1.3f <= capacity)
        }
    }

    @Test
    fun `부제 줄 설정은 10sp 최대 2줄이다`() {
        assertEquals(2, DAILY_HEADER_SUBTITLE_MAX_LINES)
        assertEquals(9.5f, DAILY_HEADER_SUBTITLE_FONT_SP, 0f)
        assertTrue(DAILY_HEADER_USABLE_WIDTH_DP >= 120f)
    }
}
