package com.glassterra.app.ui

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * GLASS TERRA v16 — STAGE CLEAR 팝업 비침 수정 튜닝 검증.
 *
 * v15 실기기 영상에서 팝업 카드 뒤 퍼즐 보드·숫자가 반투명 카드 너머로 비쳐 어지럽게 겹쳐 보였다.
 * - 스크림은 충분히 어둡게(알파 0.65 내외) 깔린다.
 * - 스크림 색은 완전 불투명한 짙은 숲그늘이다.
 * - 팝업 카드 바탕은 완전 불투명(solid)으로 그린다.
 */
class V16PolishTest {

    @Test
    fun `결과 팝업 스크림은 충분히 어둡다`() {
        val a = ResultOverlayTuning.SCRIM_ALPHA
        assertTrue("scrim alpha=$a", a in 0.60f..0.75f)
        assertTrue("scrim alpha=$a", a >= 0.65f)
    }

    @Test
    fun `결과 팝업 스크림 색은 완전 불투명한 짙은 색이다`() {
        val c = ResultOverlayTuning.SCRIM_COLOR
        assertEquals(1f, c.alpha, 0.0001f)
        val rgb = c.toArgb() and 0x00FFFFFF
        val r = (rgb shr 16) and 0xFF
        val g = (rgb shr 8) and 0xFF
        val b = rgb and 0xFF
        // 어두운 숲그늘: 세 채널 모두 낮고 밝기가 0.15 미만
        val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
        assertTrue("luma=$luma r=$r g=$g b=$b", luma < 0.15f)
        assertTrue(g >= r && g >= b) // 초록 기운의 숲그늘
    }

    @Test
    fun `결과 팝업 카드 바탕은 완전 불투명이다`() {
        assertTrue(ResultOverlayTuning.CARD_SOLID)
        // 크림 카드 팔레트 자체도 완전 불투명 색이어야 solid 일 때 뒤가 비치지 않는다.
        assertEquals(1f, Sunlit.CardTop.alpha, 0.0001f)
        assertEquals(1f, Sunlit.CardMid.alpha, 0.0001f)
        assertEquals(1f, Sunlit.CardBottom.alpha, 0.0001f)
    }
}
