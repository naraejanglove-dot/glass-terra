package com.glassterra.app.ui

import com.glassterra.app.meta.SpotlightStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R2.1 P1 — 스포트라이트 안내 문구 가독성(최대 2줄 확장) 단위 검증.
 *
 * - 360dp 화면에서 `건너뛰기` 칩 몫을 빼고도 안내 문구가 2줄 안에 들어간다(글꼴 배율 1.0 · 1.4 · 1.5배).
 * - 문구 최대 폭의 기본 상한은 230dp 이고, 큰 글꼴 배율에서는 `건너뛰기` 칩이 밀리지 않도록 가용 폭이 줄어든다.
 * - `SpotlightGuide.kt` 의 5개 문구는 바뀌지 않았다(문구·로직 변경 금지).
 */
class SpotlightTextFitTest {

    private val steps = SpotlightStep.entries
    private val sampleWidths = intArrayOf(320, 360)

    @Test
    fun `안내 문구 상수는 2줄 확장 설정과 맞는다`() {
        assertEquals(230f, SPOTLIGHT_TEXT_MAX_WIDTH_DP, 0.001f)
        assertEquals(2, SPOTLIGHT_TEXT_MAX_LINES)
        assertEquals(11.5f, SPOTLIGHT_TEXT_FONT_SP, 0.001f)
        // 줄 높이는 글자 크기보다 작지 않아야 2줄이 세로로 잘리지 않는다
        assertTrue(SPOTLIGHT_TEXT_LINE_HEIGHT_SP >= SPOTLIGHT_TEXT_FONT_SP)
    }

    @Test
    fun `360dp 화면 보통 글꼴에서 문구 최대 폭은 기존 230dp 상한을 유지한다`() {
        assertEquals(230f, spotlightTextMaxWidthDp(360, 1.0f), 0.001f)
        // 글꼴이 커지면 건너뛰기 칩 몫을 남기기 위해 230dp 보다 줄어든다
        assertTrue(spotlightTextMaxWidthDp(360, 1.2f) in 220f..229.9f)
        assertEquals(230f, spotlightTextMaxWidthDp(400, 1.0f), 0.001f)
    }

    @Test
    fun `문구 최대 폭은 큰 화면에서도 230dp 상한을 넘지 않는다`() {
        assertEquals(230f, spotlightTextMaxWidthDp(400, 1.0f), 0.001f)
        assertEquals(230f, spotlightTextMaxWidthDp(600, 1.5f), 0.001f)
    }

    @Test
    fun `큰 글꼴 배율에서도 건너뛰기 칩 몫이 남아 문구 폭이 줄어든다`() {
        for (scale in floatArrayOf(1.4f, 1.5f)) {
            val maxW = spotlightTextMaxWidthDp(360, scale)
            assertTrue("scale=$scale maxW=$maxW", maxW in 120f..229.9f)
            // 건너뛰기 글자 폭(10sp × 배율) + 나머지 고정 몫(87dp)이 360dp 안에 들어간다
            val skipW = estimatedTextWidthDp("건너뛰기", SPOTLIGHT_SKIP_FONT_SP * scale)
            assertTrue("scale=$scale", maxW + skipW + 87f <= 360f + 0.01f)
        }
    }

    @Test
    fun `5개 문구 모두 글꼴 배율 1_0에서 1_5배까지 360dp 화면 2줄 안에 들어간다`() {
        assertEquals(5, steps.size)
        for (scale in floatArrayOf(1.0f, 1.4f, 1.5f)) {
            val maxW = spotlightTextMaxWidthDp(360, scale)
            val capacity = maxW * SPOTLIGHT_TEXT_MAX_LINES
            for (step in steps) {
                val est = estimatedTextWidthDp(step.text, SPOTLIGHT_TEXT_FONT_SP * scale)
                assertTrue(
                    "scale=$scale step=${step.name} est=$est maxW=$maxW",
                    est * 1.15f <= capacity,
                )
            }
        }
    }

    @Test
    fun `작은 320dp 화면에서도 보통 글꼴 문구는 2줄 안에 들어간다`() {
        for (screenW in sampleWidths) {
            val maxW = spotlightTextMaxWidthDp(screenW, 1.0f)
            assertTrue("screen=$screenW maxW=$maxW", maxW >= 120f)
            for (step in steps) {
                val est = estimatedTextWidthDp(step.text, SPOTLIGHT_TEXT_FONT_SP)
                assertTrue(
                    "screen=$screenW step=${step.name} est=$est maxW=$maxW",
                    est * 1.15f <= maxW * SPOTLIGHT_TEXT_MAX_LINES,
                )
            }
        }
    }

    @Test
    fun `스포트라이트 문구는 한 줄 제한 길이 안의 짧은 안내문이다`() {
        assertTrue(steps.all { it.text.length <= 30 && !it.text.contains("\n") })
    }
}
