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
 * - 플로팅 콤보 문구: `2연쇄! ✨` · `3연쇄! 🌈` · `대폭발! xN 💎`, 약 850ms 팝업 → 페이드 아웃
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

    // ---- 플로팅 콤보 텍스트 ----

    @Test
    fun `연쇄 콤보 문구는 2연쇄·3연쇄·4연쇄 이상으로 나뉜다`() {
        assertNull(comboTextFor(0))
        assertNull(comboTextFor(1))
        assertEquals("2연쇄! ✨", comboTextFor(2))
        assertEquals("3연쇄! 🌈", comboTextFor(3))
        assertEquals("대폭발! x4 💎", comboTextFor(4))
        assertEquals("대폭발! x7 💎", comboTextFor(7))
    }

    @Test
    fun `콤보 스타일은 순서대로 금민트·무지개·다이아몬드다`() {
        assertEquals(ComboStyle.NONE, comboStyleFor(1))
        assertEquals(ComboStyle.GOLD_MINT, comboStyleFor(2))
        assertEquals(ComboStyle.RAINBOW, comboStyleFor(3))
        assertEquals(ComboStyle.DIAMOND, comboStyleFor(4))
        assertEquals(ComboStyle.DIAMOND, comboStyleFor(9))
    }

    @Test
    fun `1연쇄 이하는 플로팅 콤보가 만들어지지 않는다`() {
        assertNull(floatingComboFor(1, cellIndex = 4, startMs = 100L))
        val fx = floatingComboFor(2, cellIndex = 4, startMs = 100L)
        assertNotNull(fx)
        fx!!
        assertEquals("2연쇄! ✨", fx.text)
        assertEquals(2, fx.order)
        assertEquals(ComboStyle.GOLD_MINT, fx.style)
        assertEquals(4, fx.cellIndex)
        assertEquals(850L, fx.durationMs)
    }

    @Test
    fun `플로팅 콤보 보간은 시작 전과 종료 후 비활성이다`() {
        val fx = floatingComboFor(2, 0, startMs = 1000L)!!
        assertFalse(floatingComboVisual(fx, 999L).active)
        assertFalse(floatingComboVisual(fx, 1000L + fx.durationMs + 1L).active)
        assertTrue(floatingComboVisual(fx, 1000L).active)
        assertTrue(floatingComboVisual(fx, 1000L + fx.durationMs).active)
    }

    @Test
    fun `플로팅 콤보는 스케일이 톡 튀었다가 1배로 자리 잡는다`() {
        val fx = floatingComboFor(2, 0, startMs = 0L)!!
        val atStart = floatingComboVisual(fx, 0L)
        assertTrue("start scale=${atStart.scale}", atStart.scale in 0.5f..0.6f)
        var peak = 0f
        for (t in 0..fx.durationMs) {
            val v = floatingComboVisual(fx, t)
            peak = maxOf(peak, v.scale)
        }
        assertTrue("peak=$peak", peak >= 1.2f)
        val settled = floatingComboVisual(fx, (fx.durationMs * 0.30f).toLong())
        assertEquals(1f, settled.scale, 0.02f)
    }

    @Test
    fun `3연쇄부터는 스케일 바운스가 더 크다`() {
        val two = floatingComboFor(2, 0, 0L)!!
        val three = floatingComboFor(3, 0, 0L)!!
        val four = floatingComboFor(4, 0, 0L)!!
        fun peakOf(fx: FloatingComboFx) = (0..fx.durationMs).maxOf { floatingComboVisual(fx, it).scale }
        assertTrue(peakOf(three) > peakOf(two))
        assertTrue(peakOf(four) >= peakOf(three))
    }

    @Test
    fun `플로팅 콤보 투명도는 페이드 인 후 유지되고 끝에서 페이드 아웃된다`() {
        val fx = floatingComboFor(2, 0, startMs = 0L)!!
        assertEquals(0f, floatingComboVisual(fx, 0L).alpha, 0.001f)
        val mid = floatingComboVisual(fx, (fx.durationMs * 0.45f).toLong())
        assertEquals(1f, mid.alpha, 0.001f)
        val nearEnd = floatingComboVisual(fx, fx.durationMs - 20L)
        assertTrue("nearEnd alpha=${nearEnd.alpha}", nearEnd.alpha < 0.2f)
        // 알파는 0..1 범위, 앞에서 켜지고 뒤에서 꺼진다
        var prev = -1f
        var roseOnce = false
        var fellAfterPeak = false
        for (t in 0..fx.durationMs step 10) {
            val a = floatingComboVisual(fx, t).alpha
            assertTrue("alpha=$a", a in 0f..1f)
            if (prev >= 0f && a > prev + 0.01f) roseOnce = true
            if (prev >= 0f && a < prev - 0.01f && roseOnce) fellAfterPeak = true
            prev = a
        }
        assertTrue(roseOnce)
        assertTrue(fellAfterPeak)
    }

    @Test
    fun `플로팅 콤보는 위로 부드럽게 떠오른다`() {
        val fx = floatingComboFor(3, 0, startMs = 0L)!!
        val start = floatingComboVisual(fx, 0L)
        val mid = floatingComboVisual(fx, (fx.durationMs * 0.5f).toLong())
        val end = floatingComboVisual(fx, fx.durationMs)
        assertEquals(0f, start.riseFraction, 0.001f)
        assertTrue(mid.riseFraction > 0.5f)
        assertEquals(1f, end.riseFraction, 0.001f)
        // 단조 증가
        var prev = -1f
        for (t in 0..fx.durationMs step 25) {
            val r = floatingComboVisual(fx, t).riseFraction
            assertTrue("t=$t rise=$r prev=$prev", r >= prev - 0.0001f)
            prev = r
        }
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
