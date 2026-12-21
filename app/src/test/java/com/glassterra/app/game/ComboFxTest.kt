package com.glassterra.app.game

import com.glassterra.core.HexCoord
import com.glassterra.core.TileColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.abs

/**
 * v12 연쇄 콤보 풀 이펙트 단위 테스트.
 *
 * - 화면 미세 흔들림: 일반 폭발 1~2dp·120ms · 2연쇄 이상 3~5dp·220ms 탄성
 * - v16 콤보 말풍선: `BLAST!` · `2 COMBO! ✨` · `3 COMBO! 🌈` · `MEGA CHAIN xN! 💎`, 스프링 0.42 → 1.18 → 0.94 → 1.0
 * - 연쇄 스파크: 연쇄가 오를수록 황금(kind 4)·무지개(kind 5) 스파크가 더해진다
 */
class ComboFxTest {

    private val origin = HexCoord(0, 0)

    // ---- 화면 미세 흔들림 ----

    @Test
    fun `일반 폭발 흔들림은 1~2dp 범위와 약 120ms 이다`() {
        val fx = screenShakeFor(order = 1, startMs = 500L)
        assertNotNull(fx)
        fx!!
        assertTrue("amp=${fx.amplitudeDp}", fx.amplitudeDp in 1.0f..2.0f)
        assertTrue("dur=${fx.durationMs}", fx.durationMs in 100L..140L)
        assertFalse(fx.elastic)
        assertEquals(1, fx.order)
    }

    @Test
    fun `2연쇄 이상 흔들림은 3~5dp 범위와 약 220ms 탄성 흔들림이다`() {
        for (order in 2..6) {
            val fx = screenShakeFor(order = order, startMs = 1000L)!!
            assertTrue("order=$order amp=${fx.amplitudeDp}", fx.amplitudeDp in 3.0f..5.0f)
            assertTrue("order=$order dur=${fx.durationMs}", fx.durationMs in 200L..240L)
            assertTrue(fx.elastic)
            assertEquals(order, fx.order)
        }
    }

    @Test
    fun `order 0 이하는 흔들림이 없다`() {
        assertNull(screenShakeFor(order = 0, startMs = 0L))
        assertNull(screenShakeFor(order = -2, startMs = 0L))
    }

    @Test
    fun `흔들림 변위는 시작 전과 종료 후에 0이다`() {
        val fx = screenShakeFor(order = 2, startMs = 1000L)!!
        val before = screenShakeOffset(fx, 999L)
        assertEquals(0f, before.dxDp, 0f)
        assertEquals(0f, before.dyDp, 0f)
        val after = screenShakeOffset(fx, 1000L + fx.durationMs + 1L)
        assertEquals(0f, after.dxDp, 0f)
        assertEquals(0f, after.dyDp, 0f)
        assertEquals(0f, screenShakeOffset(null, 1000L).magnitudeDp, 0f)
    }

    @Test
    fun `흔들림 변위 크기는 진폭을 넘지 않고 한 번은 진폭의 대부분에 닿는다`() {
        for (order in 1..5) {
            val fx = screenShakeFor(order = order, startMs = 0L)!!
            var peak = 0f
            var maxAbsX = 0f
            var maxAbsY = 0f
            for (t in 0..fx.durationMs) {
                val off = screenShakeOffset(fx, t)
                maxAbsX = maxOf(maxAbsX, abs(off.dxDp))
                maxAbsY = maxOf(maxAbsY, abs(off.dyDp))
                assertTrue("order=$order t=$t |dx|=${off.dxDp} > amp=${fx.amplitudeDp}", abs(off.dxDp) <= fx.amplitudeDp + 0.001f)
                assertTrue("order=$order t=$t |dy|=${off.dyDp}", abs(off.dyDp) <= fx.amplitudeDp + 0.001f)
                peak = maxOf(peak, abs(off.dxDp))
            }
            assertTrue("order=$order peak=$peak amp=${fx.amplitudeDp}", peak >= fx.amplitudeDp * 0.85f)
            assertTrue(maxAbsY > 0f)
        }
    }

    @Test
    fun `흔들림은 시간이 지나며 잦아든다`() {
        for (order in intArrayOf(1, 2, 4)) {
            val fx = screenShakeFor(order = order, startMs = 0L)!!
            var firstHalf = 0f
            var secondHalf = 0f
            for (t in 0..fx.durationMs / 2) firstHalf = maxOf(firstHalf, abs(screenShakeOffset(fx, t).dxDp))
            for (t in fx.durationMs / 2 + 1..fx.durationMs) secondHalf = maxOf(secondHalf, abs(screenShakeOffset(fx, t).dxDp))
            assertTrue("order=$order first=$firstHalf second=$secondHalf", secondHalf < firstHalf)
        }
    }

    @Test
    fun `연쇄 흔들림은 일반 흔들림보다 더 크고 길다`() {
        val normal = screenShakeFor(1, 0L)!!
        val chain = screenShakeFor(2, 0L)!!
        assertTrue(chain.amplitudeDp > normal.amplitudeDp)
        assertTrue(chain.durationMs > normal.durationMs)
    }

    // ---- v16 게임풍 입체 콤보 말풍선 ----

    @Test
    fun `콤보 말풍선 문구는 BLAST · 2 COMBO · 3 COMBO · MEGA CHAIN 으로 나뉜다`() {
        assertEquals("BLAST!", comboBubbleText(0))
        assertEquals("BLAST!", comboBubbleText(1))
        assertEquals("2 COMBO! ✨", comboBubbleText(2))
        assertEquals("3 COMBO! 🌈", comboBubbleText(3))
        assertEquals("MEGA CHAIN x4! 💎", comboBubbleText(4))
        assertEquals("MEGA CHAIN x9! 💎", comboBubbleText(9))
    }

    @Test
    fun `콤보 말풍선 등급은 순서대로 BLAST · COMBO2 · COMBO3 · MEGA 이다`() {
        assertEquals(ComboBubbleTier.BLAST, comboBubbleTier(0))
        assertEquals(ComboBubbleTier.BLAST, comboBubbleTier(1))
        assertEquals(ComboBubbleTier.COMBO2, comboBubbleTier(2))
        assertEquals(ComboBubbleTier.COMBO3, comboBubbleTier(3))
        assertEquals(ComboBubbleTier.MEGA, comboBubbleTier(4))
        assertEquals(ComboBubbleTier.MEGA, comboBubbleTier(9))
    }

    @Test
    fun `콤보 말풍선 지속 시간은 연쇄가 오를수록 길다`() {
        assertEquals(640L, comboBubbleDurationFor(1))
        assertEquals(920L, comboBubbleDurationFor(2))
        assertEquals(1040L, comboBubbleDurationFor(3))
        assertEquals(1240L, comboBubbleDurationFor(4))
        assertEquals(1240L, comboBubbleDurationFor(12))
        assertTrue(comboBubbleDurationFor(2) > comboBubbleDurationFor(1))
        assertTrue(comboBubbleDurationFor(3) > comboBubbleDurationFor(2))
        assertTrue(comboBubbleDurationFor(4) > comboBubbleDurationFor(3))
    }

    @Test
    fun `1연쇄 이상이면 콤보 말풍선이 만들어지고 0 이하는 만들지 않는다`() {
        assertNull(comboBubbleFor(0, startMs = 100L))
        assertNull(comboBubbleFor(-3, startMs = 100L))
        val blast = comboBubbleFor(1, startMs = 100L)!!
        assertEquals("BLAST!", blast.text)
        assertEquals(1, blast.order)
        assertEquals(ComboBubbleTier.BLAST, blast.tier)
        assertEquals(100L, blast.startMs)
        assertEquals(640L, blast.durationMs)
        assertNull(blast.scoreGained)
        val two = comboBubbleFor(2, startMs = 500L, scoreGained = 600)!!
        assertEquals("2 COMBO! ✨", two.text)
        assertEquals(ComboBubbleTier.COMBO2, two.tier)
        assertEquals(600, two.scoreGained)
        val four = comboBubbleFor(4, startMs = 700L)!!
        assertEquals("MEGA CHAIN x4! 💎", four.text)
        assertEquals(ComboBubbleTier.MEGA, four.tier)
        assertEquals(1240L, four.durationMs)
    }

    @Test
    fun `콤보 말풍선 보간은 시작 전과 종료 후 비활성이다`() {
        val fx = comboBubbleFor(2, startMs = 1000L)!!
        assertFalse(comboBubbleVisual(fx, 999L).active)
        assertFalse(comboBubbleVisual(fx, 1000L + fx.durationMs + 1L).active)
        assertTrue(comboBubbleVisual(fx, 1000L).active)
        assertTrue(comboBubbleVisual(fx, 1000L + fx.durationMs).active)
    }

    @Test
    fun `콤보 말풍선은 스프링으로 1_18까지 팡 튀었다가 0_94 반동 후 1배로 자리 잡는다`() {
        val fx = comboBubbleFor(2, startMs = 0L)!!
        val atStart = comboBubbleVisual(fx, 0L)
        assertEquals(0.42f, atStart.scale, 0.01f)
        var peak = 0f
        var peakAt = 0L
        for (t in 0..fx.durationMs) {
            val sc = comboBubbleVisual(fx, t).scale
            if (sc > peak) {
                peak = sc
                peakAt = t
            }
        }
        assertTrue("peak=$peak", peak in 1.16f..1.19f)
        // 등장 32% 구간의 첫 오버슈트(0.34 * 32% ≈ 10.9% 지점)에서 1.18
        assertTrue("peakAt=$peakAt", peakAt in (fx.durationMs * 0.07).toLong()..(fx.durationMs * 0.16).toLong())
        // 오버슈트 뒤 언더슈트(0.94)가 온다
        val dip = comboBubbleVisual(fx, (fx.durationMs * 0.2176f).toLong())
        assertEquals(0.94f, dip.scale, 0.02f)
        // 등장이 끝나면(50%) 1배로 자리 잡는다
        val settled = comboBubbleVisual(fx, (fx.durationMs * 0.50f).toLong())
        assertEquals(1f, settled.scale, 0.02f)
    }

    @Test
    fun `콤보 말풍선은 통통 튀는 기울기를 갖고 앞 45 퍼센트가 지나면 0이 된다`() {
        val fx = comboBubbleFor(3, startMs = 0L)!!
        var maxAbs = 0f
        var sawNonZero = false
        for (t in 0..fx.durationMs) {
            val w = comboBubbleVisual(fx, t).wobbleDeg
            assertTrue("wobble=$w", abs(w) <= ComboTiming.BUBBLE_WOBBLE_DEG + 0.001f)
            if (abs(w) > 0.5f) sawNonZero = true
            maxAbs = maxOf(maxAbs, abs(w))
            if (t > (fx.durationMs * 0.45f).toLong()) assertEquals("t=$t", 0f, w, 0.0001f)
        }
        assertTrue(sawNonZero)
        assertTrue(maxAbs > 3f)
    }

    @Test
    fun `콤보 말풍선 투명도는 페이드 인 후 유지되고 끝에서 페이드 아웃된다`() {
        val fx = comboBubbleFor(2, startMs = 0L)!!
        assertEquals(0f, comboBubbleVisual(fx, 0L).alpha, 0.001f)
        val mid = comboBubbleVisual(fx, (fx.durationMs * 0.45f).toLong())
        assertEquals(1f, mid.alpha, 0.001f)
        val nearEnd = comboBubbleVisual(fx, fx.durationMs - 20L)
        assertTrue("nearEnd alpha=${nearEnd.alpha}", nearEnd.alpha < 0.2f)
        var prev = -1f
        var roseOnce = false
        var fellAfterPeak = false
        for (t in 0..fx.durationMs step 10) {
            val a = comboBubbleVisual(fx, t).alpha
            assertTrue("alpha=$a", a in 0f..1f)
            if (prev >= 0f && a > prev + 0.01f) roseOnce = true
            if (prev >= 0f && a < prev - 0.01f && roseOnce) fellAfterPeak = true
            prev = a
        }
        assertTrue(roseOnce)
        assertTrue(fellAfterPeak)
    }

    @Test
    fun `콤보 말풍선은 점수 복사에도 등급과 문구를 유지한다`() {
        val fx = comboBubbleFor(3, startMs = 400L)!!
        val withScore = fx.copy(scoreGained = 600)
        assertEquals(fx.text, withScore.text)
        assertEquals(fx.tier, withScore.tier)
        assertEquals(fx.durationMs, withScore.durationMs)
        assertEquals(600, withScore.scoreGained)
        assertNull(fx.scoreGained)
    }

    // ---- 연쇄 황금·무지개 스파크 ----

    @Test
    fun `연쇄 스파크는 1연쇄에는 추가되지 않는다`() {
        val out = mutableListOf<ParticleFx>()
        spawnChainSunSparks(out, origin, bornMs = 1000L, rnd = Random(3), order = 1)
        assertTrue(out.isEmpty())
    }

    @Test
    fun `2연쇄는 황금 햇살 스파크만 추가된다`() {
        val out = mutableListOf<ParticleFx>()
        spawnChainSunSparks(out, origin, bornMs = 1000L, rnd = Random(5), order = 2)
        assertEquals(9, out.size)
        assertTrue(out.all { it.kind == 4 })
        assertTrue(out.all { it.color == TileColor.GOLD })
    }

    @Test
    fun `3연쇄 이상은 무지개 스파크도 더해지고 연쇄가 오를수록 많아진다`() {
        val o3 = mutableListOf<ParticleFx>().also { spawnChainSunSparks(it, origin, 2000L, Random(7), 3) }
        val o4 = mutableListOf<ParticleFx>().also { spawnChainSunSparks(it, origin, 3000L, Random(9), 4) }
        val o7 = mutableListOf<ParticleFx>().also { spawnChainSunSparks(it, origin, 4000L, Random(11), 7) }
        val o9 = mutableListOf<ParticleFx>().also { spawnChainSunSparks(it, origin, 5000L, Random(13), 9) }
        val o12 = mutableListOf<ParticleFx>().also { spawnChainSunSparks(it, origin, 6000L, Random(15), 12) }

        assertEquals(11, o3.count { it.kind == 4 })
        assertEquals(4, o3.count { it.kind == 5 })
        assertEquals(15, o3.size)

        assertTrue(o4.count { it.kind == 4 } > o3.count { it.kind == 4 })
        assertTrue(o4.count { it.kind == 5 } > o3.count { it.kind == 5 })
        assertTrue(o7.count { it.kind == 4 } <= 13) // 상한
        assertEquals(o9.count { it.kind == 5 }, o12.count { it.kind == 5 }) // 무지개 상한 10
        assertTrue(o7.count { it.kind == 5 } <= 10)
    }

    @Test
    fun `연쇄 스파크는 무지개 색을 고루 쓰고 수명·범위가 유효하다`() {
        val out = mutableListOf<ParticleFx>()
        spawnChainSunSparks(out, origin, bornMs = 1000L, rnd = Random(21), order = 5)
        val rainbow = out.filter { it.kind == 5 }
        assertTrue(rainbow.map { it.color }.toSet().size >= 3)
        assertTrue(out.all { it.lifeMs in 350L..650L })
        assertTrue(out.all { it.bornMs in 1000L..1200L })
        assertTrue(out.all { abs(it.x0) < 1f && abs(it.y0) < 1f })
        // 같은 시드면 같은 결과(재현 가능한 손맛)
        val again = mutableListOf<ParticleFx>().also { spawnChainSunSparks(it, origin, 1000L, Random(21), 5) }
        assertEquals(out.size, again.size)
        assertEquals(out.map { it.kind }, again.map { it.kind })
        assertEquals(out.map { it.color }, again.map { it.color })
    }

    @Test
    fun `FlashFx 는 연쇄 순서를 담고 기본값은 2연쇄다`() {
        assertEquals(2, FlashFx(startMs = 0L).order)
        assertEquals(4, FlashFx(startMs = 0L, order = 4).order)
    }
}
