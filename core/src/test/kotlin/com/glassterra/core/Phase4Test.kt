package com.glassterra.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 4 — 실패 이어하기(revive: +3 이동, 판당 1회) 규칙 테스트. */
class Phase4Test {

    private fun stage(moves: Int, goalExplosions: Int = 2) = StageConfig(
        stage = 1,
        title = "테스트",
        subtitle = "",
        hint = "",
        moves = moves,
        initialTiles = listOf(InitialTile(0, 0, TileColor.CORAL, 1)),
        initialTray = listOf(TileColor.CORAL, TileColor.MINT, TileColor.BLUE).map { TrayTile.basic(it) },
        goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, goalExplosions)),
        star2Score = 400,
        star3Score = 500,
    )

    @Test
    fun `이동 소진으로 실패하면 이어하기로 3이동을 받아 계속할 수 있다`() {
        val engine = GameEngine(stage(moves = 1), seed = 1)
        val first = engine.place(0, HexCoord(0, 0))
        assertTrue(first.accepted)
        assertEquals(GameState.FAILED, engine.state)
        assertEquals(FailReason.MOVES_EXHAUSTED, engine.failReason)
        assertEquals(0, engine.movesRemaining)
        assertTrue(engine.canRevive())

        assertTrue(engine.revive())
        assertEquals(GameState.IDLE, engine.state)
        assertNull(engine.failReason)
        assertEquals(Rules.REVIVE_MOVES, engine.movesRemaining)
        assertEquals(3, engine.bonusMoves)
        assertEquals(1, engine.revivesUsed)
        // 판당 1회뿐이라 다시 실패하면 더 이상 이어할 수 없다.
        assertFalse(engine.canRevive())
        assertFalse(engine.revive())
    }

    @Test
    fun `이어하기 뒤 3이동을 모두 쓰고 목표 미달이면 다시 실패하고 추가 이어하기는 없다`() {
        val engine = GameEngine(stage(moves = 1, goalExplosions = 5), seed = 7)
        assertTrue(engine.place(0, HexCoord(0, 0)).accepted)
        assertEquals(GameState.FAILED, engine.state)
        assertTrue(engine.revive())
        assertEquals(3, engine.movesRemaining)

        // 빈 칸에 아무 타일이나 3번 놓아 이동을 모두 소모한다.
        var guard = 0
        while (engine.state == GameState.IDLE && guard++ < 10) {
            val slot = (0 until Rules.TRAY_SIZE).first { engine.tray.tile(it) != null }
            val tile = engine.tray.tile(slot)!!
            val coord = Board.COORDS.first { c -> engine.board.isEmpty(c) || engine.board.colorAt(c) == tile.color }
            val result = if (tile.isPrism) engine.place(slot, coord, TileColor.CORAL) else engine.place(slot, coord)
            if (!result.accepted) break
        }
        assertEquals(GameState.FAILED, engine.state)
        assertEquals(FailReason.MOVES_EXHAUSTED, engine.failReason)
        assertFalse(engine.canRevive())
        assertFalse(engine.revive())
    }

    @Test
    fun `진행 중이거나 클리어한 판에서는 이어하기를 쓸 수 없다`() {
        val engine = GameEngine(stage(moves = 10, goalExplosions = 1), seed = 1)
        assertEquals(GameState.IDLE, engine.state)
        assertFalse(engine.canRevive())
        assertFalse(engine.revive())

        val result = engine.place(0, HexCoord(0, 0))
        assertTrue(result.accepted)
        assertEquals(GameState.IDLE, engine.state)
        assertFalse(engine.canRevive())
        // 0 이하의 추가 이동은 거부한다.
        assertFalse(engine.revive(0))
    }

    @Test
    fun `이어하기 후 다음 배치가 정상 처리되고 점수와 진행도가 이어진다`() {
        val engine = GameEngine(stage(moves = 2, goalExplosions = 2), seed = 3)
        // (0,0) 산호 1 + 산호 1 = 2 (아직 폭발 아님)
        assertTrue(engine.place(0, HexCoord(0, 0)).accepted)
        // 두 번째 이동: 빈 칸에 놓아 이동 소진 → 목표 미달 실패
        val slot = (0 until Rules.TRAY_SIZE).first { s -> engine.tray.tile(s)?.isPrism == false }
        val empty = Board.COORDS.first { engine.board.isEmpty(it) }
        assertTrue(engine.place(slot, empty).accepted)
        assertEquals(GameState.FAILED, engine.state)
        assertTrue(engine.revive())
        assertEquals(GameState.IDLE, engine.state)
        assertEquals(3, engine.movesRemaining)
        // 남은 이동이 3이므로 계속 둘 수 있다.
        val slot2 = (0 until Rules.TRAY_SIZE).first { s -> engine.tray.tile(s)?.isPrism == false }
        val empty2 = Board.COORDS.first { engine.board.isEmpty(it) }
        val next = engine.place(slot2, empty2)
        assertTrue(next.accepted)
        assertEquals(2, engine.movesRemaining)
        assertTrue(engine.revivesUsed == 1)
    }

    @Test
    fun `규칙 상수 - 이어하기는 +3 이동, 물방울 15개, 판당 1회`() {
        assertEquals(3, Rules.REVIVE_MOVES)
        assertEquals(15, Rules.REVIVE_DROPLETS)
        assertEquals(1, Rules.REVIVE_MAX_PER_GAME)
    }
}
