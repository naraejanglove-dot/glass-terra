package com.glassterra.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v12 온실 무대 확장·물 주기 이펙트 단위 테스트.
 *
 * - 온실 무대 높이: 화면 높이의 55% 이상, 최소 380dp
 * - 물 주기 토스트 문구(`새싹으로 자랐어요! 🌱`) · 컴팩트 1줄 부제(`물방울 부족 25/30 · 퍼즐에서 모으기`)
 * - 물 주기 이펙트 진행도·물방울 배치·토스트 알파
 */
class GreenhouseFxTest {

    // ---- 온실 메인 무대 높이 ----

    @Test
    fun `온실 무대 높이는 화면 높이의 55% 이상이다`() {
        for (screenH in intArrayOf(600, 640, 700, 800, 850, 900, 1000)) {
            val h = greenhouseStageHeightDp(screenH)
            val frac = h.toFloat() / screenH
            assertTrue("screen=$screenH stage=$h frac=$frac", frac >= 0.55f)
        }
    }

    @Test
    fun `온실 무대 높이는 최소 380dp 를 보장한다`() {
        assertTrue(greenhouseStageHeightDp(480) >= 380)
        assertTrue(greenhouseStageHeightDp(600) >= 380)
        assertEquals(380, greenhouseStageHeightDp(600)) // 600×0.56=336 → 최소 380
    }

    @Test
    fun `일반 폰 800dp 화면에서 무대는 화면의 약 56% 이다`() {
        val h = greenhouseStageHeightDp(800)
        assertEquals(448, h)
        assertTrue(h in 380..640)
        // v11 의 300dp 박스보다 확실히 크다
        assertTrue(h >= 380)
    }

    @Test
    fun `화분 높이는 무대가 커지면 커지고 선택된 화분이 더 크다`() {
        val small = greenhousePlantHeightDp(380, selected = false)
        val big = greenhousePlantHeightDp(448, selected = false)
        assertTrue(big > small)
        val sel = greenhousePlantHeightDp(448, selected = true)
        assertTrue(sel > big)
        assertTrue(small >= 136)
        assertTrue(sel <= 224)
    }

    // ---- 물 주기 토스트 · 부제 ----

    @Test
    fun `물 주기 성장 토스트 문구가 단계별로 정해져 있다`() {
        assertEquals("새싹으로 자랐어요! 🌱", growToastText(1))
        assertEquals("봉오리로 자랐어요! 🌿", growToastText(2))
        assertEquals("활짝 피었어요! 🌺", growToastText(3))
        assertEquals("씨앗이 깨어났어요! 🌱", growToastText(0))
    }

    @Test
    fun `물방울 부족 부제는 컴팩트한 1줄 문구다`() {
        val text = wateringSubText(canGrow = false, droplets = 25, cost = 30, currentStage = 1, nextStage = 2)
        assertEquals("물방울 부족 25/30 · 퍼즐에서 모으기", text)
        assertTrue(!text.contains("\n"))
        // 360dp 화면 카드 안쪽(약 272dp)에서 10sp 한 줄로 들어간다
        assertTrue(estimatedTextWidthDp(text, 10f) * 1.15f <= 272f)
    }

    @Test
    fun `성장 가능 부제는 현재 단계와 다음 단계를 보여 준다`() {
        val text = wateringSubText(canGrow = true, droplets = 40, cost = 30, currentStage = 0, nextStage = 1)
        assertEquals("씨앗 → 새싹 로 자라요", text)
    }

    // ---- 물 주기 이펙트 ----

    @Test
    fun `물 주기 이펙트 진행도는 시작 전과 종료 후 -1 이다`() {
        assertEquals(-1f, wateringFxProgress(startMs = 0L, nowMs = 500L), 0f)
        assertEquals(-1f, wateringFxProgress(startMs = 1000L, nowMs = 999L), 0f)
        assertEquals(-1f, wateringFxProgress(startMs = 1000L, nowMs = 1000L + WateringFxTiming.DURATION_MS + 1L), 0f)
        assertEquals(0f, wateringFxProgress(startMs = 1000L, nowMs = 1000L), 0f)
        assertEquals(1f, wateringFxProgress(startMs = 1000L, nowMs = 1000L + WateringFxTiming.DURATION_MS), 0f)
        val mid = wateringFxProgress(startMs = 1000L, nowMs = 1000L + WateringFxTiming.DURATION_MS / 2)
        assertEquals(0.5f, mid, 0.01f)
    }

    @Test
    fun `물방울 배치는 결정적이고 범위 안에 있다`() {
        val specs = (0 until WateringFxTiming.DROPLET_COUNT).map { waterDropletSpec(it) }
        for (s in specs) {
            assertTrue("delay=${s.delayFraction}", s.delayFraction in 0f..0.40f)
            assertTrue("x=${s.xFraction}", s.xFraction in -0.5f..0.5f)
            assertTrue("size=${s.size}", s.size in 0.75f..1.25f)
        }
        // 같은 인덱스 = 항상 같은 배치
        assertEquals(specs[3], waterDropletSpec(3))
        // 이웃한 물방울이 모두 같은 위치는 아니다
        assertNotEquals(specs[0].xFraction, specs[1].xFraction)
        assertTrue(specs.map { it.xFraction }.toSet().size >= 10)
    }

    @Test
    fun `성장 토스트 알파는 앞에서 켜지고 끝에서 사라진다`() {
        assertEquals(0f, growToastAlpha(-1L), 0f)
        assertEquals(0f, growToastAlpha(0L), 0f)
        val mid = growToastAlpha(WateringFxTiming.TOAST_MS / 2)
        assertEquals(1f, mid, 0.001f)
        val end = growToastAlpha(WateringFxTiming.TOAST_MS)
        assertEquals(0f, end, 0.001f)
        assertTrue(growToastAlpha(WateringFxTiming.TOAST_MS + 1L) == 0f)
        var prev = -1f
        var fell = false
        for (t in 0..WateringFxTiming.TOAST_MS step 20) {
            val a = growToastAlpha(t)
            assertTrue(a in 0f..1f)
            if (prev >= 0f && a < prev) fell = true
            prev = a
        }
        assertTrue(fell)
    }
}
