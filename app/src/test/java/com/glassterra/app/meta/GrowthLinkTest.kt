package com.glassterra.app.meta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** R2 — 퍼즐 클리어 보상 → 화분 성장 → 온실 변화 연결 모델 테스트. */
class GrowthLinkTest {

    private val plants = VerticalSlice.exposedPlants() // 햇살 고사리 · 이슬방울 종 · 유리 백합
    private val allUnlocked: (String) -> Boolean = { true }
    private val noUnlocked: (String) -> Boolean = { false }

    @Test
    fun `물방울이 충분하면 지금 키울 수 있는 식물과 다음 단계·비용을 찾는다`() {
        val stageOf: (String) -> Int = { 0 }
        val none = GrowthLink.opportunities(plants, allUnlocked, stageOf, droplets = 9)
        assertTrue(none.isEmpty())
        val one = GrowthLink.opportunities(plants, allUnlocked, stageOf, droplets = 10)
        assertEquals(3, one.size)
        assertTrue(one.all { it.currentStage == 0 && it.nextStage == 1 && it.cost == 10 })
        assertEquals("햇살 고사리 → 새싹 (💧10)", one.first().shortText)
    }

    @Test
    fun `잠긴 식물과 개화한 식물은 성장 후보에서 빠진다`() {
        val stageOf: (String) -> Int = { if (it == "sunfern") Garden.MAX_STAGE else 1 }
        val lockedSome: (String) -> Boolean = { it == "dewbell" }
        val ops = GrowthLink.opportunities(plants, lockedSome, stageOf, droplets = 100)
        // dewbell 만 후보(새싹 → 봉오리 비용 20), sunfern 은 개화, glasslily 는 잠김
        assertEquals(listOf("dewbell"), ops.map { it.plantId })
        assertEquals(20, ops.first().cost)
        assertEquals(2, ops.first().nextStage)
        assertTrue(GrowthLink.opportunities(plants, noUnlocked, { 0 }, 100).isEmpty())
    }

    @Test
    fun `가장 싼 다음 성장과 짧은 안내 문구를 돌려준다`() {
        val stageOf: (String) -> Int = { 0 }
        val next = GrowthLink.cheapestNext(plants, allUnlocked, stageOf, droplets = 0)
        assertEquals("sunfern", next?.plantId)
        assertEquals(10, next?.cost)
        assertEquals("다음 성장까지 💧10", GrowthLink.growthHintText(emptyList(), next, 0))
        assertEquals("다음 성장까지 💧4", GrowthLink.growthHintText(emptyList(), next, 6))

        val ops = GrowthLink.opportunities(plants, allUnlocked, stageOf, droplets = 25)
        assertEquals("물 줄 수 있어요 · 햇살 고사리", GrowthLink.growthHintText(ops, next, 25))

        // 모두 개화하면 안내는 완료 문구
        val allBloomed: (String) -> Int = { Garden.MAX_STAGE }
        assertNull(GrowthLink.cheapestNext(plants, allUnlocked, allBloomed, 999))
        assertEquals("모두 개화했어요", GrowthLink.growthHintText(emptyList(), null, 999))
    }
}
