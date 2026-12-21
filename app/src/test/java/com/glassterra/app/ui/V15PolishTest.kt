package com.glassterra.app.ui

import com.glassterra.core.TileColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * GLASS TERRA v15 — 로비 이름표 겹침 정리 · AI 보석 타일 에셋 모델 검증.
 *
 * - 양옆 미니 돔은 이름표 리본을 숨기고 상태 배지(⭐ 수/최대 · 🔒)만 남긴다.
 * - 가운데 돔만 영문 이름표(`Sunny Greenhouse` 등)와 `🔒 잠김` 배지를 보여 준다.
 * - 4색 + 프리즘 보석 에셋 리소스가 서로 다른 drawable 로 연결돼 있다.
 * - 폭발 임박(8~9개) 판정과 맥동 세기.
 */
class V15PolishTest {

    @Test
    fun `양옆 미니 돔은 이름표를 숨기고 가운데 돔만 이름표를 보여 준다`() {
        assertTrue(hubShowsNameRibbon(compact = false))
        assertFalse(hubShowsNameRibbon(compact = true))
    }

    @Test
    fun `돔 아래 배지 — 가운데는 잠김 문구까지 양옆은 짧게 별 수와 자물쇠만`() {
        val stars = { s: Int -> if (s in 1..4) 3 else 0 }
        // 가운데 돔(기존 문구 유지)
        assertEquals("⭐ 12/30", hubDomeBadgeText(HubChapter.SUNLIT, stars, unlocked = true, compact = false))
        assertEquals("🔒 잠김", hubDomeBadgeText(HubChapter.SUNLIT, stars, unlocked = false, compact = false))
        // 양옆 미니 돔(이름표 없이 상태 배지만)
        assertEquals("⭐ 12/30", hubDomeBadgeText(HubChapter.SUNLIT, stars, unlocked = true, compact = true))
        assertEquals("🔒", hubDomeBadgeText(HubChapter.AUTUMN, stars, unlocked = false, compact = true))
        assertEquals("🔒", hubDomeBadgeText(HubChapter.WINTER, stars, unlocked = false, compact = true))
    }

    @Test
    fun `보석 에셋 4색과 프리즘은 서로 다른 drawable 리소스로 연결된다`() {
        val ids = TileColor.entries.map { gemRes(it) } + prismGemRes()
        assertEquals(5, ids.size)
        assertEquals(5, ids.toSet().size)
        assertEquals(gemRes(TileColor.CORAL), gemRes(TileColor.CORAL))
        assertNotEquals(gemRes(TileColor.CORAL), prismGemRes())
    }

    @Test
    fun `폭발 임박은 8~9개이고 9개가 8개보다 더 강하게 맥동한다`() {
        for (c in 1..7) {
            assertFalse("count=$c", gemIsExplosionImminent(c))
            assertEquals(0f, gemUrgentIntensity(c), 0.0001f)
        }
        assertTrue(gemIsExplosionImminent(8))
        assertTrue(gemIsExplosionImminent(9))
        assertTrue(gemUrgentIntensity(8) > 0f)
        assertTrue(gemUrgentIntensity(9) > gemUrgentIntensity(8))
        assertEquals(1f, gemUrgentIntensity(9), 0.0001f)
    }
}
