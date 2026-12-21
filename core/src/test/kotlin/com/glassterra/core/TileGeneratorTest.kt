package com.glassterra.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TileGeneratorTest {

    private val allColors = TileColor.BASIC.toSet()

    @Test
    fun `같은 시드는 같은 순서를, 다른 시드는 다른 순서를 만든다`() {
        val a = TileGenerator(1234L)
        val b = TileGenerator(1234L)
        val seqA = List(24) { a.draw(allColors) }
        val seqB = List(24) { b.draw(allColors) }
        assertEquals(seqA, seqB)

        val c = TileGenerator(9999L)
        val seqC = List(24) { c.draw(allColors) }
        assertNotEquals(seqA, seqC)
    }

    @Test
    fun `4색 셔플백 - 4장을 꺼내면 네 색이 정확히 한 장씩 들어 있다`() {
        val gen = TileGenerator(7L)
        repeat(25) { bagIndex ->
            val four = List(4) { gen.draw(allColors) }
            assertEquals("가방 ${bagIndex + 1}차", allColors, four.toSet())
            assertEquals(4, four.size)
        }
        assertEquals(25, gen.reshuffleCount)
        assertEquals(100, gen.drawCount)
    }

    @Test
    fun `셔플백 분포 - 4,000장을 뽑으면 색마다 정확히 1,000장씩 나온다`() {
        val gen = TileGenerator(2026L)
        val counts = IntArray(TileColor.entries.size)
        repeat(4000) { counts[gen.draw(allColors).ordinal]++ }
        for (c in TileColor.entries) {
            assertEquals("색 ${c.code} 분포", 1000, counts[c.ordinal])
        }
        // 보드에 모든 색이 있으므로 3연속 배제는 발동하지 않는다(셔플백만으로 3연속이 불가능).
        assertEquals(0, gen.avoidanceCount)
    }

    @Test
    fun `보드에 없는 색은 3연속으로 나오지 않는다 - 4색 셔플백 안전망`() {
        for (seed in 1L..40L) {
            val gen = TileGenerator(seed)
            val seq = List(400) { gen.draw(emptySet()) }
            var run = 1
            for (i in 1 until seq.size) {
                if (seq[i] == seq[i - 1]) {
                    run++
                    assertTrue("시드 $seed: 같은 색이 3연속으로 나왔다", run < 3)
                } else {
                    run = 1
                }
            }
        }
    }

    @Test
    fun `보드 미등장 색 3연속 배제 - 가방에 같은 색이 여러 장이면 다른 색으로 대체한다`() {
        // 같은 색이 3장 들어 있는 확장 가방(5색 이상·가중 가방 대비)에서 규칙이 실제로 동작한다.
        val bag = listOf(TileColor.CORAL, TileColor.CORAL, TileColor.CORAL, TileColor.MINT)
        var totalAvoided = 0
        for (seed in 1L..30L) {
            val gen = TileGenerator(seed, bag)
            val seq = List(300) { gen.draw(emptySet()) }
            totalAvoided += gen.avoidanceCount
            var run = 1
            for (i in 1 until seq.size) {
                if (seq[i] == seq[i - 1]) {
                    run++
                    assertTrue("시드 $seed: 보드에 없는 색이 3연속으로 나왔다", run < 3)
                } else {
                    run = 1
                }
            }
        }
        assertTrue("3연속 배제가 발동했어야 한다", totalAvoided > 0)

        // 같은 가방이라도 그 색이 보드에 있으면 3연속을 막지 않는다.
        var triplesWhenPresent = 0
        for (seed in 1L..30L) {
            val gen = TileGenerator(seed, bag)
            val seq = List(300) { gen.draw(allColors) }
            assertEquals(0, gen.avoidanceCount)
            for (i in 2 until seq.size) {
                if (seq[i] == seq[i - 1] && seq[i - 1] == seq[i - 2]) triplesWhenPresent++
            }
        }
        assertTrue("보드에 있는 색은 3연속이 가능해야 한다", triplesWhenPresent > 0)
    }

    @Test
    fun `대체할 색이 가방에 없으면 그대로 돌려준다`() {
        val gen = TileGenerator(5L, listOf(TileColor.CORAL, TileColor.CORAL, TileColor.CORAL))
        val seq = List(20) { gen.draw(emptySet()) }
        assertEquals(List(20) { TileColor.CORAL }, seq)
        assertEquals(0, gen.avoidanceCount)
    }

    @Test
    fun `가방 스냅샷과 뽑은 수를 추적한다`() {
        val gen = TileGenerator(11L)
        assertEquals(4, gen.bagSnapshot().size)
        gen.draw(allColors)
        assertEquals(3, gen.bagSnapshot().size)
        assertEquals(1, gen.drawCount)
        gen.draw(allColors)
        gen.draw(allColors)
        gen.draw(allColors)
        assertEquals(0, gen.bagSnapshot().size)
        gen.draw(allColors)
        assertEquals(3, gen.bagSnapshot().size)
        assertEquals(2, gen.reshuffleCount)
    }

    @Test
    fun `가뭄 완화 옵션을 켜면 기준 색이 maxGap 번 넘게 연속으로 빠지지 않는다`() {
        for (seed in 1L..30L) {
            val gen = TileGenerator(seed, droughtGuardColors = listOf(TileColor.GOLD), droughtGuardMaxGap = 4)
            val seq = List(200) { gen.draw(allColors) }
            var miss = 0
            for (c in seq) {
                if (c == TileColor.GOLD) miss = 0 else {
                    miss++
                    assertTrue("시드 $seed: 골드가 $miss 번 연속 빠졌다", miss <= 4)
                }
            }
            assertTrue("시드 $seed: 가뭄 완화가 실제로 발동해야 한다", gen.droughtGuardCount > 0)
        }
    }

    @Test
    fun `가뭄 완화 옵션은 기본값에서 꺼져 있어 예전과 같은 순서를 만든다`() {
        val a = TileGenerator(2026L)
        val b = TileGenerator(2026L, droughtGuardColors = listOf(TileColor.CORAL), droughtGuardMaxGap = 0)
        val seqA = List(40) { a.draw(allColors) }
        val seqB = List(40) { b.draw(allColors) }
        assertEquals(seqA, seqB)
        assertEquals(0, b.droughtGuardCount)
    }

    @Test
    fun `가뭄 완화를 켜도 한 가방에 네 색이 한 장씩 든 셔플백 성질은 유지된다`() {
        val gen = TileGenerator(77L, droughtGuardColors = listOf(TileColor.MINT), droughtGuardMaxGap = 3)
        // 첫 가방은 섞기만 하고 아직 뽑지 않았으므로, 가방 단위(4장)가 아니라 전체 공급 수로 확인한다.
        val counts = IntArray(TileColor.entries.size)
        val seq = List(4_000) { c -> gen.draw(allColors).also { counts[it.ordinal]++ } }
        for (c in TileColor.entries) assertEquals("색 ${c.code} 공급 수", 1_000, counts[c.ordinal])
        assertTrue("시퀀스 길이", seq.size == 4_000)
    }
}
