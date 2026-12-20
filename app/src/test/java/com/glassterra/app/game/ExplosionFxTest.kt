package com.glassterra.app.game

import com.glassterra.core.HexCoord
import com.glassterra.core.TileColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/**
 * v10 크리스탈 폭발 이펙트 파티클 강화 단위 테스트.
 *
 * - 일반 폭발: 유리 파편 14 + 빛 입자 12 = 26개
 * - 연쇄 2 이상: 파편 18 + 빛 입자 16 = 34개
 * - 연쇄 3 이상: 무지갯빛 프리즘 별가루(kind 3) 8개가 무지개색으로 추가
 * - 파편은 회전(vr)·중력·수명 정보를 갖고, 모두 폭발 칸 주변에서 시작한다
 */
class ExplosionFxTest {

    private val origin = HexCoord(0, 0)

    @Test
    fun `일반 폭발 - 유리 파편 14개와 빛 입자 12개`() {
        val out = mutableListOf<ParticleFx>()
        spawnExplosionParticles(out, origin, TileColor.CORAL, bornMs = 1000L, rnd = Random(7), order = 1)
        assertEquals(26, out.size)
        assertEquals(14, out.count { it.kind == 0 })
        assertEquals(12, out.count { it.kind == 1 })
        assertEquals(0, out.count { it.kind == 3 })
        assertTrue(out.filter { it.kind == 0 }.all { it.vr != 0f })
        assertTrue(out.all { it.lifeMs in 250L..800L })
        assertTrue(out.all { it.color == TileColor.CORAL })
    }

    @Test
    fun `연쇄 2 - 파편과 빛 입자가 늘어난다`() {
        val out = mutableListOf<ParticleFx>()
        spawnExplosionParticles(out, origin, TileColor.MINT, bornMs = 2000L, rnd = Random(11), order = 2)
        assertEquals(34, out.size)
        assertEquals(18, out.count { it.kind == 0 })
        assertEquals(16, out.count { it.kind == 1 })
        assertEquals(0, out.count { it.kind == 3 })
    }

    @Test
    fun `연쇄 3 이상 - 무지갯빛 프리즘 별가루 8개가 더해진다`() {
        val out = mutableListOf<ParticleFx>()
        spawnExplosionParticles(out, origin, TileColor.BLUE, bornMs = 3000L, rnd = Random(23), order = 3)
        assertEquals(42, out.size)
        val prism = out.filter { it.kind == 3 }
        assertEquals(8, prism.size)
        // 4색 팔레트를 고루 섞어 무지갯빛으로 반짝인다
        assertTrue(prism.map { it.color }.toSet().size >= 3)
        assertTrue(prism.all { it.lifeMs in 300L..600L })
    }
}
