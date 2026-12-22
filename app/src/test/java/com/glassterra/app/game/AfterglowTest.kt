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

/**
 * GLASS TERRA R2 — 폭발·연쇄 여운(afterglow)과 파티클 수명 보강 테스트.
 *
 * - 여운 길이는 0.45~0.7초 범위
 * - 타임라인 종료 순간 살아 있는 파편·반짝임·콤보 말풍선만 스냅샷으로 남긴다
 * - 파편·반짝임·연쇄 스파크 수명이 0.45~0.7초 수준으로 길어졌다(기존 계약 범위 유지)
 */
class AfterglowTest {

    private val origin = HexCoord(0, 0)

    @Test
    fun `여운 길이는 0점45~0점7초 범위다`() {
        assertTrue(AfterglowTiming.AFTERGLOW_MS in 450L..700L)
        assertTrue(AfterglowTiming.BUBBLE_START_IN in 0.3f..0.7f)
        assertTrue(AfterglowTiming.BUBBLE_MIN_LINGER_MS in 450L..700L)
    }

    @Test
    fun `타임라인 종료 시 살아 있는 파편과 말풍선만 여운 스냅샷으로 남는다`() {
        val particles = mutableListOf<ParticleFx>()
        spawnV16Sparkles(particles, origin, TileColor.CORAL, bornMs = 100L, rnd = Random(3), order = 1)
        // 수명이 이미 끝난 유령 파편 하나 추가
        particles += ParticleFx(0f, 0f, 0f, 0f, 0.04f, 0f, 0f, TileColor.MINT, 1, bornMs = 0L, lifeMs = 200L)
        val bubble = comboBubbleFor(2, startMs = 100L)!!
        val flash = FlashFx(startMs = 200L, order = 2)
        val endTick = 400L
        val ag = buildAfterglow(
            id = 7L,
            endTick = endTick,
            startWallMs = 5_000L,
            particles = particles,
            floaters = emptyList(),
            rings = emptyList(),
            landingRings = emptyList(),
            comboBubble = bubble,
            flash = flash,
        )
        assertNotNull(ag)
        ag!!
        assertEquals(7L, ag.id)
        assertEquals(endTick, ag.endTick)
        assertEquals(5_000L, ag.startWallMs)
        // 수명이 끝난 파편은 제외된다
        assertTrue(ag.particles.isNotEmpty())
        assertTrue(ag.particles.none { it.lifeMs == 200L })
        // 말풍선은 여운 시작 시점에 이미 절반쯤 보이고, 여운 내내 머문다
        assertNotNull(ag.comboBubble)
        val b = ag.comboBubble!!
        val p = comboBubbleVisual(b, endTick).progress
        assertTrue("progress=$p", p in 0.15f..0.60f)
        assertTrue(comboBubbleVisual(b, endTick).alpha > 0.9f)
        assertTrue(comboBubbleVisual(b, endTick + 500L).active)
        assertTrue(b.durationMs >= AfterglowTiming.BUBBLE_MIN_LINGER_MS)
        // 연쇄 플래시도 여운으로 이어진다
        assertNotNull(ag.flash)
    }

    @Test
    fun `여운은 시작 전과 종료 후 비활성이고 tick 이 자연스럽게 이어진다`() {
        val particles = mutableListOf<ParticleFx>()
        spawnExplosionParticles(particles, origin, TileColor.GOLD, bornMs = 100L, rnd = Random(9), order = 2)
        val ag = buildAfterglow(
            id = 1L,
            endTick = 300L,
            startWallMs = 1_000L,
            particles = particles,
            floaters = listOf(FloaterFx("+100", null, 0, TileColor.GOLD, startMs = 250L)),
            rings = listOf(RingFx(0, TileColor.GOLD, startMs = 250L, durationMs = 500L)),
            landingRings = emptyList(),
            comboBubble = null,
            flash = null,
        )!!
        assertEquals(300L, ag.tickAt(1_000L))
        assertEquals(600L, ag.tickAt(1_300L))
        assertEquals(0f, ag.progressAt(900L), 0.001f)
        assertEquals(0.5f, ag.progressAt(1_000L + AfterglowTiming.AFTERGLOW_MS / 2), 0.02f)
        assertEquals(1f, ag.progressAt(1_000L + AfterglowTiming.AFTERGLOW_MS + 50L), 0.001f)
        assertTrue(ag.activeAt(1_000L))
        assertFalse(ag.activeAt(1_000L - 1L))
        assertFalse(ag.activeAt(1_000L + AfterglowTiming.AFTERGLOW_MS))
    }

    @Test
    fun `살아 있는 연출이 없으면 여운 스냅샷을 만들지 않는다`() {
        val ag = buildAfterglow(
            id = 2L,
            endTick = 2_000L,
            startWallMs = 0L,
            particles = listOf(ParticleFx(0f, 0f, 0f, 0f, 0.04f, 0f, 0f, TileColor.CORAL, 1, bornMs = 0L, lifeMs = 300L)),
            floaters = emptyList(),
            rings = emptyList(),
            landingRings = emptyList(),
            comboBubble = comboBubbleFor(1, startMs = 0L), // 640ms → 2000ms 에는 이미 끝남
            flash = null,
        )
        assertNull(ag)
    }

    @Test
    fun `파편·별빛·연쇄 스파크 수명이 0점45~0점7초 수준으로 길어졌다`() {
        val shard = mutableListOf<ParticleFx>().also { spawnExplosionParticles(it, origin, TileColor.CORAL, 0L, Random(1), 3) }
        assertEquals(42, shard.size)
        assertTrue(shard.all { it.lifeMs in 400L..700L })
        assertTrue(shard.filter { it.kind == 0 }.any { it.lifeMs >= 450L })

        val sparkles = mutableListOf<ParticleFx>().also { spawnV16Sparkles(it, origin, TileColor.MINT, 0L, Random(2), 2) }
        assertTrue(sparkles.all { it.lifeMs in 450L..700L })

        val chained = mutableListOf<ParticleFx>().also { spawnChainSunSparks(it, origin, 0L, Random(3), 3) }
        assertTrue(chained.all { it.lifeMs in 450L..700L })
    }
}
