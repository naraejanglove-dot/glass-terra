package com.glassterra.app.meta

import com.glassterra.core.Board
import com.glassterra.core.HexCoord
import com.glassterra.core.TileColor
import com.glassterra.core.TrayTile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** R2 스테이지 1~3 인게임 손가락 스포트라이트 가이드 모델 테스트. */
class SpotlightGuideTest {

    private fun emptyCells(): MutableList<GuideCell?> = MutableList(Board.SIZE) { null }
    private fun idx(coord: HexCoord): Int = Board.INDEX.getValue(coord)

    @Test
    fun `가이드는 스테이지 1~3 에만 적용되고 일일 도전과 전체 건너뛰기에는 뜨지 않는다`() {
        assertTrue(SpotlightGuide.appliesTo(1, daily = false, skipped = false))
        assertTrue(SpotlightGuide.appliesTo(2, daily = false, skipped = false))
        assertTrue(SpotlightGuide.appliesTo(3, daily = false, skipped = false))
        assertFalse(SpotlightGuide.appliesTo(4, daily = false, skipped = false))
        assertFalse(SpotlightGuide.appliesTo(10, daily = false, skipped = false))
        assertFalse(SpotlightGuide.appliesTo(1, daily = true, skipped = false))
        assertFalse(SpotlightGuide.appliesTo(1, daily = false, skipped = true))
        assertEquals(3, SpotlightGuide.GUIDE_MAX_STAGE)
    }

    @Test
    fun `스테이지별 단계 — 1번은 놓기와 폭발, 2번은 순서, 3번은 8 채우기와 연쇄`() {
        assertEquals(listOf(SpotlightStep.STAGE1_PLACE, SpotlightStep.STAGE1_EXPLODE), SpotlightStep.forStage(1))
        assertEquals(listOf(SpotlightStep.STAGE2_ORDER), SpotlightStep.forStage(2))
        assertEquals(listOf(SpotlightStep.STAGE3_FILL, SpotlightStep.STAGE3_CHAIN), SpotlightStep.forStage(3))
        assertTrue(SpotlightStep.entries.all { it.key.startsWith("spot_") })
        assertEquals(SpotlightStep.entries.size, SpotlightStep.entries.map { it.key }.toSet().size)
        assertTrue(SpotlightStep.entries.all { it.text.isNotBlank() && !it.text.contains("\n") })
        // 한 줄 문구는 짧게 유지한다
        assertTrue(SpotlightStep.entries.all { it.text.length <= 30 })
    }

    @Test
    fun `완료된 단계는 건너뛰고 아직 안 한 다음 단계만 보여 준다`() {
        val fresh = GuideProgress()
        assertEquals(SpotlightStep.STAGE1_PLACE, SpotlightGuide.nextPending(1, { false }, fresh))
        assertEquals(
            SpotlightStep.STAGE1_EXPLODE,
            SpotlightGuide.nextPending(1, { it == SpotlightStep.STAGE1_PLACE.key }, fresh),
        )
        // 첫 타일을 놓으면 STAGE1_PLACE 는 저장돼 있지 않아도 이미 만족
        val placed = GuideProgress(movesPlayed = 1)
        assertTrue(SpotlightGuide.isStepSatisfied(SpotlightStep.STAGE1_PLACE, placed))
        assertEquals(SpotlightStep.STAGE1_EXPLODE, SpotlightGuide.nextPending(1, { false }, placed))
        // 첫 폭발을 하면 1번의 가이드는 모두 끝난다
        val exploded = GuideProgress(movesPlayed = 2, explosions = 1)
        assertTrue(SpotlightGuide.isStepSatisfied(SpotlightStep.STAGE1_EXPLODE, exploded))
        assertNull(SpotlightGuide.nextPending(1, { false }, exploded))
        // 2번은 폭발 1회로 완료
        assertNull(SpotlightGuide.nextPending(2, { false }, exploded))
        // 저장된 완료 키도 존중한다
        assertNull(SpotlightGuide.nextPending(1, { true }, fresh))
        assertEquals(SpotlightStep.STAGE1_PLACE, SpotlightGuide.nextPending(1, { it == SpotlightStep.STAGE1_EXPLODE.key }, fresh))
    }

    @Test
    fun `스테이지 3 — 8을 9로 채우기 전에는 CHAIN 단계가 기다리고, 연쇄가 터지면 모두 끝난다`() {
        // 처음에는 8을 9로 채우는 단계가 먼저 뜬다(보드에 원래 9가 있어도 maxCount 로 건너뛰지 않는다)
        assertEquals(SpotlightStep.STAGE3_FILL, SpotlightGuide.nextPending(3, { false }, GuideProgress(maxCount = 9)))
        val fillOnly = GuideProgress(movesPlayed = 1, explosions = 0, chainBursts = 0, maxCount = 9)
        assertEquals(SpotlightStep.STAGE3_CHAIN, SpotlightGuide.nextPending(3, { false }, fillOnly))
        val chained = GuideProgress(movesPlayed = 2, explosions = 3, chainBursts = 1, maxCount = 10)
        assertNull(SpotlightGuide.nextPending(3, { false }, chained))
    }

    @Test
    fun `스테이지 1 놓기 가이드는 트레이에서 가장 큰 같은 색 스택과 그 색 타일을 가리킨다`() {
        val cells = emptyCells()
        cells[idx(HexCoord(0, 0))] = GuideCell(TileColor.CORAL, 8)
        cells[idx(HexCoord(1, 0))] = GuideCell(TileColor.MINT, 3)
        val tray = listOf(TrayTile.basic(TileColor.MINT), TrayTile.basic(TileColor.CORAL), TrayTile.basic(TileColor.GOLD))
        val hint = SpotlightGuide.hintFor(SpotlightStep.STAGE1_PLACE, tray, cells)
        assertEquals(1, hint.traySlot)
        assertEquals(HexCoord(0, 0), Board.COORDS[hint.cellIndex!!])
        assertEquals(TileColor.CORAL, hint.color)
        assertEquals(SpotlightStep.STAGE1_PLACE.text, hint.text)
    }

    @Test
    fun `같은 색 스택이 없으면 첫 빈 칸을 가리킨다`() {
        val cells = emptyCells()
        cells[idx(HexCoord(0, 0))] = GuideCell(TileColor.CORAL, 2)
        val tray = listOf(TrayTile.basic(TileColor.MINT), null, null)
        val hint = SpotlightGuide.hintFor(SpotlightStep.STAGE1_PLACE, tray, cells)
        assertEquals(0, hint.traySlot)
        assertEquals(TileColor.MINT, hint.color)
        assertEquals(0, hint.cellIndex) // 첫 번째 빈 칸(보드 인덱스 0)
    }

    @Test
    fun `스테이지 3 채우기 가이드는 옆에 9가 있는 8칸을 먼저 가리킨다`() {
        val nineCoord = HexCoord(0, 0)
        val eightCoord = HexCoord(1, 0)
        assertTrue(eightCoord in nineCoord.neighbors())
        val cells = emptyCells()
        cells[idx(nineCoord)] = GuideCell(TileColor.CORAL, 9)
        cells[idx(eightCoord)] = GuideCell(TileColor.CORAL, 8)
        val tray = listOf(TrayTile.basic(TileColor.MINT), TrayTile.basic(TileColor.CORAL), TrayTile.basic(TileColor.GOLD))
        val fill = SpotlightGuide.hintFor(SpotlightStep.STAGE3_FILL, tray, cells)
        assertEquals(1, fill.traySlot)
        assertEquals(eightCoord, Board.COORDS[fill.cellIndex!!])
        assertEquals(TileColor.CORAL, fill.color)

        // 8이 9로 채워지면 연쇄 단계는 9-9 쌍에서 터뜨릴 9를 가리킨다
        cells[idx(eightCoord)] = GuideCell(TileColor.CORAL, 9)
        val chain = SpotlightGuide.hintFor(SpotlightStep.STAGE3_CHAIN, tray, cells)
        assertNotNull(chain.traySlot)
        assertNotNull(chain.cellIndex)
        val picked = Board.COORDS[chain.cellIndex!!]
        assertTrue(picked == nineCoord || picked == eightCoord)
        assertEquals(TileColor.CORAL, chain.color)
        assertEquals(SpotlightStep.STAGE3_CHAIN.text, chain.text)
    }
}
