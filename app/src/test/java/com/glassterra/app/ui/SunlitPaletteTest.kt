package com.glassterra.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * v12 v2.10 「햇살 온실」 팔레트 검증.
 *
 * - 비퍼즐 카드는 밝은 크림/라이트 프로스트 유리 계열(높은 명도)
 * - 배경은 따뜻한 에메랄드/세이지 그라디언트(위는 밝고 아래로 갈수록 짙다)
 * - 글자는 짙은 숲녹색(#143B35)·브론즈로 WCAG 대비를 지킨다
 * - 퍼즐 화면용 기존 다크 팔레트(GT)는 그대로 유지한다
 */
class SunlitPaletteTest {

    private fun channel(c: Float): Float = if (c <= 0.03928f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)

    private fun luminance(color: Color): Float =
        0.2126f * channel(color.red) + 0.7152f * channel(color.green) + 0.0722f * channel(color.blue)

    private fun contrast(a: Color, b: Color): Float {
        val la = luminance(a)
        val lb = luminance(b)
        val hi = maxOf(la, lb)
        val lo = minOf(la, lb)
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @Test
    fun `카드는 밝은 크림·라이트 프로스트 유리 계열이다`() {
        for (c in listOf(Sunlit.CardTop, Sunlit.CardMid, Sunlit.CardBottom)) {
            assertTrue("card luminance=${luminance(c)}", luminance(c) >= 0.75f)
        }
        assertEquals(0xFFF6F3E8.toInt(), Sunlit.CardMid.toArgb())
        assertEquals(0xFFFFFCF2.toInt(), Sunlit.CardTop.toArgb())
        assertEquals(0xFFEBF4EE.toInt(), Sunlit.CardBottom.toArgb())
        // 카드가 배경보다 밝아 배경 위에서 또렷하게 떠오른다
        assertTrue(luminance(Sunlit.CardMid) > luminance(Sunlit.BgMid))
    }

    @Test
    fun `배경은 아래로 갈수록 짙어지는 에메랄드·세이지 그라디언트다`() {
        val l = listOf(Sunlit.BgTop, Sunlit.BgMid, Sunlit.BgLow, Sunlit.BgBottom).map { luminance(it) }
        assertTrue("$l", l[0] > l[1] && l[1] > l[2] && l[2] > l[3])
        // 에메랄드/세이지: 초록 채널이 가장 크다
        for (c in listOf(Sunlit.BgTop, Sunlit.BgMid, Sunlit.BgLow, Sunlit.BgBottom)) {
            assertTrue("g=${c.green} r=${c.red} b=${c.blue}", c.green >= c.red && c.green >= c.blue)
        }
    }

    @Test
    fun `짙은 숲녹색 잉크는 카드와 배경 위에서 충분히 읽힌다`() {
        assertTrue("ink/card ${contrast(Sunlit.Ink, Sunlit.CardMid)}", contrast(Sunlit.Ink, Sunlit.CardMid) >= 7f)
        assertTrue("ink/cardBottom ${contrast(Sunlit.Ink, Sunlit.CardBottom)}", contrast(Sunlit.Ink, Sunlit.CardBottom) >= 7f)
        assertTrue("ink/bgMid ${contrast(Sunlit.Ink, Sunlit.BgMid)}", contrast(Sunlit.Ink, Sunlit.BgMid) >= 4.5f)
        assertTrue("ink/bgTop ${contrast(Sunlit.Ink, Sunlit.BgTop)}", contrast(Sunlit.Ink, Sunlit.BgTop) >= 4.5f)
    }

    @Test
    fun `보조 글자와 포인트 색은 카드 위에서 4점5대1 이상이다`() {
        val accents = listOf(
            "InkSoft" to Sunlit.InkSoft,
            "Bronze" to Sunlit.Bronze,
            "GoldText" to Sunlit.GoldText,
            "Emerald" to Sunlit.Emerald,
            "Meadow" to Sunlit.Meadow,
            "DropletDeep" to Sunlit.DropletDeep,
            "Warning" to Sunlit.Warning,
        )
        for ((name, c) in accents) {
            val ratio = contrast(c, Sunlit.CardMid)
            assertTrue("$name contrast=$ratio", ratio >= 4.5f)
        }
    }

    @Test
    fun `금빛 황동 테두리는 크림 카드와 구분된다`() {
        assertTrue(contrast(Sunlit.Brass, Sunlit.CardMid) >= 1.6f)
        assertTrue(luminance(Sunlit.Brass) < luminance(Sunlit.BrassHi))
        assertTrue(luminance(Sunlit.Brass) > luminance(Sunlit.BrassDeep))
        // 금빛 계열(빨강>파랑)로 따뜻하다
        assertTrue(Sunlit.Brass.red > Sunlit.Brass.blue)
    }

    @Test
    fun `퍼즐 화면용 기존 다크 팔레트는 그대로 유지된다`() {
        assertEquals(0xFF062229.toInt(), GT.BgTop.toArgb())
        assertEquals(0xFFEAFBF7.toInt(), GT.Text.toArgb())
        assertEquals(0xFF143B35.toInt(), Sunlit.Ink.toArgb())
        // 다크 배경과 밝은 크림 카드는 명도가 확실히 다르다
        assertTrue(luminance(Sunlit.CardMid) - luminance(GT.BgTop) > 0.5f)
    }
}
