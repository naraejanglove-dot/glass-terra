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
 * GLASS TERRA v16 손맛(Juice) 단위 테스트.
 *
 * - 착지·합체·+1 스프링: 1.0 → 1.18(오버슈트) → 0.94(언더슈트) → 1.0
 * - 착지 물결 링: 퍼지며 잦아든다(합체·+1 은 더 크고 밝다)
 * - 임팩트 플래시: 10개 폭발 순간 번쩍, 연쇄가 오를수록 강하고 길다
 * - 카메라 펀치: 연쇄가 오를수록 크게 한 번 튀었다 되돌아온다
 * - v16 스파클(kind 6)·유리 슬리버(kind 7): 결정적 난수, 공기 저항으로 감속
 */
class V16JuiceTest {

    private val origin = HexCoord(0, 0)

    // ---- 착지·합체·+1 스프링 ----

    @Test
    fun `스프링 스케일은 0에서 1이고 20퍼센트에서 1_18 오버슈트한다`() {
        for (kind in SpringKind.entries) {
            val dur = springDurationFor(kind)
            assertEquals(1f, springScale(0L, kind), 0.0001f)
            assertEquals(1f, springScale(-10L, kind), 0.0001f)
            val peak = springScale((dur * 0.20f).toLong(), kind)
            assertEquals("$kind peak=$peak", JuiceTiming.SPRING_OVERSHOOT, peak, 0.01f)
        }
        assertEquals(1.18f, JuiceTiming.SPRING_OVERSHOOT, 0.0001f)
    }

    @Test
    fun `스프링 스케일은 52퍼센트에서 0_94 언더슈트 후 1로 자리 잡는다`() {
        for (kind in SpringKind.entries) {
            val dur = springDurationFor(kind)
            val dip = springScale((dur * 0.52f).toLong() - 1L, kind)
            assertEquals("$kind dip=$dip", JuiceTiming.SPRING_UNDERSHOOT, dip, 0.01f)
            assertEquals(1f, springScale((dur * 0.90f).toLong(), kind), 0.01f)
            assertEquals(1f, springScale(dur, kind), 0.0001f)
            assertEquals(1f, springScale(dur + 50L, kind), 0.0001f)
        }
        assertEquals(0.94f, JuiceTiming.SPRING_UNDERSHOOT, 0.0001f)
    }

    @Test
    fun `스프링 스케일은 범위를 벗어나지 않고 오버슈트와 언더슈트를 모두 지난다`() {
        for (kind in SpringKind.entries) {
            val dur = springDurationFor(kind)
            var maxV = 0f
            var minV = 9f
            for (t in 0..dur) {
                val v = springScale(t, kind)
                assertTrue("$kind t=$t v=$v", v in 0.93f..1.185f)
                maxV = maxOf(maxV, v)
                minV = minOf(minV, v)
            }
            assertTrue("$kind max=$maxV", maxV >= 1.17f)
            assertTrue("$kind min=$minV", minV <= 0.95f)
        }
    }

    @Test
    fun `스프링 종류별 길이는 280~320ms 이다`() {
        assertTrue(springDurationFor(SpringKind.PLACE) in 250L..320L)
        assertTrue(springDurationFor(SpringKind.MERGE) in 280L..340L)
        assertTrue(springDurationFor(SpringKind.RIPPLE) in 280L..340L)
    }

    @Test
    fun `스프링 글로우는 시작 때 밝고 잦아들며 끝나면 0이다`() {
        val dur = springDurationFor(SpringKind.MERGE)
        assertTrue(springGlow(10L, SpringKind.MERGE) > 0.6f)
        assertTrue(springGlow(dur / 2, SpringKind.MERGE) < springGlow(10L, SpringKind.MERGE))
        assertEquals(0f, springGlow(dur, SpringKind.MERGE), 0.0001f)
        assertEquals(0f, springGlow(-5L, SpringKind.MERGE), 0.0001f)
    }

    // ---- 착지 물결 링 ----

    @Test
    fun `착지 물결 링은 범위 밖에서 비활성이고 시간이 지날수록 바깥으로 퍼지며 잦아든다`() {
        val fx = LandingRingFx(cellIndex = 3, color = TileColor.CORAL, startMs = 500L)
        assertFalse(landingRingVisual(fx, 499L).active)
        assertFalse(landingRingVisual(fx, 500L + fx.durationMs + 1L).active)
        val v0 = landingRingVisual(fx, 500L)
        val v1 = landingRingVisual(fx, 500L + fx.durationMs / 2)
        val v2 = landingRingVisual(fx, 500L + fx.durationMs - 1L)
        assertTrue(v0.active && v1.active && v2.active)
        assertTrue(v0.radiusFraction < v1.radiusFraction)
        assertTrue(v1.radiusFraction < v2.radiusFraction)
        assertTrue(v0.alpha > v1.alpha)
        assertTrue(v1.alpha > v2.alpha)
        assertTrue(v0.alpha in 0f..1f)
        assertTrue(v0.thickness <= 1f && v0.thickness >= v2.thickness)
    }

    @Test
    fun `합체와 +1 도착의 강한 링은 일반 착지 링보다 크고 밝다`() {
        val weak = LandingRingFx(1, TileColor.MINT, startMs = 0L, strong = false)
        val strong = LandingRingFx(1, TileColor.MINT, startMs = 0L, strong = true)
        val w = landingRingVisual(weak, 120L)
        val s = landingRingVisual(strong, 120L)
        assertTrue(s.radiusFraction > w.radiusFraction)
        assertTrue(s.alpha > w.alpha)
    }

    // ---- 임팩트 플래시 ----

    @Test
    fun `임팩트 플래시는 order 1 이상에서만 생기고 연쇄가 오를수록 길고 강하다`() {
        assertNull(impactFlashFor(0, 0, TileColor.CORAL, 0L))
        assertNull(impactFlashFor(1, -1, TileColor.CORAL, 0L))
        val f1 = impactFlashFor(1, 2, TileColor.CORAL, 100L)!!
        val f2 = impactFlashFor(2, 2, TileColor.CORAL, 100L)!!
        val f4 = impactFlashFor(4, 2, TileColor.CORAL, 100L)!!
        val f9 = impactFlashFor(9, 2, TileColor.CORAL, 100L)!!
        assertTrue(f2.durationMs > f1.durationMs)
        assertTrue(f4.durationMs > f2.durationMs)
        assertTrue(f9.durationMs <= JuiceTiming.IMPACT_FLASH_MAX_MS)
        assertEquals(JuiceTiming.IMPACT_FLASH_MAX_MS, f9.durationMs)
        assertTrue(f2.durationMs in 100L..220L)

        val v1 = impactFlashVisual(f1, 100L)
        val v4 = impactFlashVisual(f4, 100L)
        assertTrue(v1.active && v4.active)
        assertTrue(v4.intensity > v1.intensity)
        assertTrue(v4.radiusScale > v1.radiusScale)
        // 시작 전·종료 후 비활성
        assertFalse(impactFlashVisual(f1, 99L).active)
        assertFalse(impactFlashVisual(f1, 100L + f1.durationMs + 1L).active)
    }

    @Test
    fun `임팩트 플래시는 시간이 지나며 잦아든다`() {
        val f = impactFlashFor(3, 0, TileColor.BLUE, 1000L)!!
        val a = impactFlashVisual(f, 1000L).intensity
        val b = impactFlashVisual(f, 1000L + f.durationMs / 2).intensity
        val c = impactFlashVisual(f, 1000L + f.durationMs - 1L).intensity
        assertTrue(a > b)
        assertTrue(b > c)
        assertTrue(c >= 0f)
    }

    // ---- 카메라 펀치 ----

    @Test
    fun `카메라 펀치는 order 1 이상에서 생기고 범위 밖에서는 1배다`() {
        assertNull(cameraPunchFor(0, 0L))
        assertNull(cameraPunchFor(-1, 0L))
        val fx = cameraPunchFor(1, 500L)!!
        assertEquals(1f, cameraPunchScale(null, 500L), 0.0001f)
        assertEquals(1f, cameraPunchScale(fx, 499L), 0.0001f)
        assertEquals(1f, cameraPunchScale(fx, 500L + fx.durationMs + 1L), 0.0001f)
    }

    @Test
    fun `카메라 펀치는 연쇄가 오를수록 크게 부풀고 진폭 안에서 되돌아온다`() {
        var prevPeak = 0f
        for (order in 1..5) {
            val fx = cameraPunchFor(order, 0L)!!
            var peak = 1f
            var minV = 1f
            for (t in 0..fx.durationMs) {
                val sc = cameraPunchScale(fx, t)
                assertTrue("order=$order t=$t sc=$sc", sc in (1f - fx.strength)..(1f + fx.strength + 0.0001f))
                peak = maxOf(peak, sc)
                minV = minOf(minV, sc)
            }
            assertTrue("order=$order peak=$peak", peak > 1f + fx.strength * 0.4f)
            assertTrue("order=$order peak=$peak prev=$prevPeak", peak > prevPeak)
            prevPeak = peak
            // 반동으로 한 번은 살짝 오므라든다(1배 아래)
            assertTrue("order=$order min=$minV", minV < 1f)
            // 종료 시 제자리
            assertEquals(1f, cameraPunchScale(fx, fx.durationMs), 0.0001f)
        }
    }

    // ---- v16 스파클(4각 별빛) · 유리 슬리버 ----

    @Test
    fun `v16 폭죽은 4각 별빛 kind 6 과 각진 유리 슬리버 kind 7 을 만들어 낸다`() {
        val o1 = mutableListOf<ParticleFx>().also { spawnV16Sparkles(it, origin, TileColor.CORAL, 1000L, Random(3), 1) }
        assertEquals(6, o1.count { it.kind == 6 })
        assertEquals(4, o1.count { it.kind == 7 })
        assertEquals(10, o1.size)
        assertTrue(o1.all { it.kind == 6 || it.kind == 7 })
        assertTrue(o1.all { it.drag > 0f })
        assertTrue(o1.all { it.lifeMs in 300L..800L })
        assertTrue(o1.all { it.size > 0f })
        assertTrue(o1.all { abs(it.x0) < 1f && abs(it.y0) < 1f })
        assertTrue(o1.filter { it.kind == 6 }.all { it.color == TileColor.CORAL })

        val o2 = mutableListOf<ParticleFx>().also { spawnV16Sparkles(it, origin, TileColor.MINT, 1000L, Random(5), 2) }
        assertTrue(o2.size > o1.size)
        val o3 = mutableListOf<ParticleFx>().also { spawnV16Sparkles(it, origin, TileColor.BLUE, 1000L, Random(7), 3) }
        assertTrue(o3.count { it.kind == 6 } > o2.count { it.kind == 6 })
        assertTrue(o3.count { it.kind == 7 } > o2.count { it.kind == 7 })
        // 3연쇄 이상은 일부 스파클이 무지갯빛
        assertTrue(o3.filter { it.kind == 6 }.map { it.color }.toSet().size >= 2)
    }

    @Test
    fun `v16 폭죽은 연쇄 상한에서도 개수가 묶여 있고 같은 시드면 같은 결과다`() {
        val a = mutableListOf<ParticleFx>().also { spawnV16Sparkles(it, origin, TileColor.GOLD, 2000L, Random(21), 4) }
        val b = mutableListOf<ParticleFx>().also { spawnV16Sparkles(it, origin, TileColor.GOLD, 2000L, Random(21), 9) }
        val c = mutableListOf<ParticleFx>().also { spawnV16Sparkles(it, origin, TileColor.GOLD, 2000L, Random(21), 9) }
        val five = mutableListOf<ParticleFx>().also { spawnV16Sparkles(it, origin, TileColor.GOLD, 2000L, Random(21), 5) }
        assertEquals(22, a.size)
        assertEquals(26, b.size)
        assertEquals(five.size, b.size) // 연쇄 상한(5)으로 묶여 5연쇄와 9연쇄가 같은 양
        assertTrue(a.size <= 30)
        assertEquals(b.map { it.kind }, c.map { it.kind })
        assertEquals(b.map { it.lifeMs }, c.map { it.lifeMs })
        assertEquals(b.map { it.color }, c.map { it.color })
        assertEquals(b.map { it.drag }, c.map { it.drag })
        // 모든 스파클·슬리버는 사방으로 고루 흩어진다(반대 방향 성분 존재)
        assertTrue(b.any { it.vx > 0f } && b.any { it.vx < 0f })
        assertTrue(b.any { it.vy > 0f } && b.any { it.vy < 0f })
        assertTrue(b.any { it.vr != 0f })
    }

    @Test
    fun `기존 폭발 파편도 v16에서 공기 저항을 받아 감속한다`() {
        val out = mutableListOf<ParticleFx>()
        spawnExplosionParticles(out, origin, TileColor.CORAL, 1000L, Random(7), 1)
        assertTrue(out.filter { it.kind == 0 }.all { it.drag > 0f })
        // 기존 개수 계약 유지(v10)
        assertEquals(26, out.size)
        assertEquals(14, out.count { it.kind == 0 })
        assertEquals(12, out.count { it.kind == 1 })
    }
}
