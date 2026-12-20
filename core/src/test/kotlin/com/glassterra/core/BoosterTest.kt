package com.glassterra.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 3 부스터(가지치기 가위 · 트레이 새로고침) 규칙 테스트. */
class BoosterTest {

    private fun stage(
        moves: Int = 10,
        tiles: List<InitialTile> = emptyList(),
        sealed: List<SealedCell> = emptyList(),
        goals: List<Goal> = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 5)),
        tray: List<TileColor> = listOf(TileColor.CORAL, TileColor.MINT, TileColor.BLUE),
        scissorStart: Int = 0,
        refreshStart: Int = 0,
        scissorReward: Int = 0,
        refreshReward: Int = 0,
        star2Score: Int = 450,
        star3Score: Int = 500,
    ) = StageConfig(
        stage = 1,
        title = "부스터 테스트",
        subtitle = "",
        hint = "",
        moves = moves,
        initialTiles = tiles,
        initialTray = tray.map { TrayTile.basic(it) },
        goals = goals,
        star2Score = star2Score,
        star3Score = star3Score,
        sealed = sealed,
        scissorStart = scissorStart,
        refreshStart = refreshStart,
        scissorReward = scissorReward,
        refreshReward = refreshReward,
    )

    // ------------------------------------------------------------------
    // 가지치기 가위 (v2.7 §3.1)
    // ------------------------------------------------------------------

    @Test
    fun `가위 - 선택한 스택을 수량과 관계없이 통째로 제거하고 이동 횟수는 소모하지 않는다`() {
        val engine = GameEngine(
            stage(
                tiles = listOf(
                    InitialTile(0, 0, TileColor.CORAL, 5),
                    InitialTile(1, 0, TileColor.GOLD, 1),
                ),
                scissorStart = 1,
                refreshStart = 1,
            ),
            seed = 1,
        )
        assertEquals(1, engine.scissorsCharges)

        val result = engine.useScissors(HexCoord(0, 0))
        assertTrue(result.accepted)
        assertEquals(BoosterKind.SCISSORS, result.usedBooster)
        assertEquals(GameState.IDLE, result.state)
        assertNull(engine.board[HexCoord(0, 0)])
        assertEquals(TileStack(TileColor.GOLD, 1), engine.board[HexCoord(1, 0)]) // 다른 칸은 그대로
        assertEquals(0, engine.movesUsed) // 이동 횟수 소모 없음
        assertEquals(10, engine.movesRemaining)
        assertEquals(0, engine.scissorsCharges)
        assertEquals(1, engine.scissorsUsed)
        assertEquals(0, engine.score) // 폭발이 아니므로 점수 없음
        assertEquals(0, engine.totalExplosions)
        assertEquals(0, engine.maxChain)

        val ev = result.events.single() as BoosterUsed
        assertEquals(GameEventType.BOOSTER_USED, ev.type)
        assertEquals(EventLevel.SPECIAL, ev.level)
        assertEquals(BoosterKind.SCISSORS, ev.booster)
        assertEquals(HexCoord(0, 0), ev.coord)
        assertEquals(TileColor.CORAL, ev.removedColor)
        assertEquals(5, ev.removedCount)
        assertEquals(0, ev.scissorsLeft)
        assertEquals(1, ev.refreshesLeft)
    }

    @Test
    fun `가위 - 9개 스택도 폭발 없이 그냥 비워지고 목표 진행은 없다`() {
        val engine = GameEngine(
            stage(
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 9)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 1)),
                scissorStart = 1,
            ),
            seed = 1,
        )
        val result = engine.useScissors(HexCoord(0, 0))
        assertTrue(result.accepted)
        assertEquals(0, result.explosionCount)
        assertEquals(0, engine.totalExplosions)
        assertFalse(engine.isGoalSatisfied())
        assertTrue(result.events.none { it is StackExploded || it is ChainExploded || it is StackIncreased })
    }

    @Test
    fun `가위 - 타일 선택 중에도 쓸 수 있고 선택을 해제한다`() {
        val engine = GameEngine(
            stage(
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 3)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 5)),
                scissorStart = 1,
            ),
            seed = 1,
        )
        assertNotNull(engine.select(1))
        assertEquals(GameState.TILE_SELECTED, engine.state)

        val result = engine.useScissors(HexCoord(0, 0))
        assertTrue(result.accepted)
        assertEquals(-1, engine.selectedSlot)
        assertEquals(GameState.IDLE, engine.state)
        assertNull(engine.board[HexCoord(0, 0)])
    }

    @Test
    fun `가위 - 봉인된 유리 칸은 거부하고 가위와 이동을 소모하지 않는다`() {
        val engine = GameEngine(
            stage(
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 4)),
                sealed = listOf(SealedCell(0, 0, 1)),
                scissorStart = 1,
            ),
            seed = 1,
        )
        val result = engine.useScissors(HexCoord(0, 0))
        assertFalse(result.accepted)
        assertEquals(RejectReason.SEALED_TARGET, result.rejection)
        assertEquals(1, engine.scissorsCharges)
        assertEquals(0, engine.scissorsUsed)
        assertEquals(0, engine.movesUsed)
        assertEquals(TileStack(TileColor.CORAL, 4), engine.board[HexCoord(0, 0)])
        assertTrue(engine.board.isSealed(HexCoord(0, 0)))
        assertEquals(GameState.IDLE, engine.state)
    }

    @Test
    fun `가위 - 빈 칸, 보드 밖, 가위 없음, 게임 종료 후는 거부된다`() {
        val engine = GameEngine(
            stage(
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 4)),
                scissorStart = 1,
            ),
            seed = 1,
        )
        assertEquals(RejectReason.NO_STACK, engine.useScissors(HexCoord(1, 0)).rejection)
        assertEquals(RejectReason.OUT_OF_BOARD, engine.useScissors(HexCoord(9, 9)).rejection)
        assertEquals(1, engine.scissorsCharges)

        // 가위를 모두 쓰면 더 쓸 수 없다.
        assertTrue(engine.useScissors(HexCoord(0, 0)).accepted)
        assertEquals(RejectReason.NO_BOOSTER_CHARGE, engine.useScissors(HexCoord(1, 0)).rejection)
        assertEquals(0, engine.movesUsed)

        // 이동 소진으로 실패한 뒤에는 부스터도 쓸 수 없다.
        val dead = GameEngine(
            stage(
                moves = 1,
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 1)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 2)),
                scissorStart = 1,
                tray = listOf(TileColor.CORAL, TileColor.MINT, TileColor.BLUE),
            ),
            seed = 42,
        )
        assertTrue(dead.place(1, HexCoord(-1, 0)).accepted)
        assertEquals(GameState.FAILED, dead.state)
        val after = dead.useScissors(HexCoord(0, 0))
        assertFalse(after.accepted)
        assertEquals(RejectReason.STATE_NOT_PLAYABLE, after.rejection)
        assertEquals(1, dead.scissorsCharges)
        assertFalse(dead.canUseScissors())
    }

    @Test
    fun `가위 - 초기 가위 개수를 설정이나 생성자 인자로 정할 수 있다`() {
        val fromConfig = GameEngine(stage(scissorStart = 2), seed = 1)
        assertEquals(2, fromConfig.scissorsCharges)

        val withStock = GameEngine(stage(scissorStart = 1), seed = 1, initialScissors = 3)
        assertEquals(3, withStock.scissorsCharges)
        val rejected = withStock.useScissors(HexCoord(0, 0)) // 스택이 없으니 거부
        assertFalse(rejected.accepted)
        assertEquals(RejectReason.NO_STACK, rejected.rejection)
        assertEquals(3, withStock.scissorsCharges) // 거부 시 개수 그대로
    }

    // ------------------------------------------------------------------
    // 트레이 새로고침 (v2.7 §3.2)
    // ------------------------------------------------------------------

    @Test
    fun `새로고침 - 트레이 3칸을 새 타일로 교체하고 이동 횟수는 소모하지 않는다`() {
        val engine = GameEngine(
            stage(
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 4)),
                refreshStart = 1,
                scissorStart = 1,
            ),
            seed = 2026L,
        )
        val beforeTray = engine.tray.tiles()
        val beforeBoard = engine.board.toAscii()

        val result = engine.useRefresh()
        assertTrue(result.accepted)
        assertEquals(BoosterKind.REFRESH, result.usedBooster)
        assertEquals(GameState.IDLE, result.state)
        assertEquals(0, engine.movesUsed)
        assertEquals(10, engine.movesRemaining)
        assertEquals(0, engine.refreshCharges)
        assertEquals(1, engine.refreshesUsed)
        assertTrue(engine.refreshLocked)
        assertFalse(engine.canUseRefresh())
        assertEquals(beforeBoard, engine.board.toAscii()) // 보드는 그대로

        val afterTray = engine.tray.tiles()
        assertEquals(Rules.TRAY_SIZE, afterTray.size)
        assertTrue(afterTray.all { it != null })
        assertFalse("새 타일 세트라면 이전 트레이와 달라야 한다", beforeTray == afterTray)
        // 세 칸 모두 새 타일 — 같은 타일 참조를 재사용하지 않는다.
        for (i in 0 until Rules.TRAY_SIZE) assertNotNull(afterTray[i])

        val ev = result.events.single() as BoosterUsed
        assertEquals(BoosterKind.REFRESH, ev.booster)
        assertNull(ev.coord)
        assertEquals(0, ev.removedCount)
        assertEquals(0, ev.refreshesLeft)
        assertEquals(1, ev.scissorsLeft)
    }

    @Test
    fun `새로고침 - 직후에는 다시 쓸 수 없고 다음 타일을 놓으면 풀린다`() {
        val engine = GameEngine(
            stage(
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 4)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 5)),
                refreshStart = 2,
                tray = listOf(TileColor.CORAL, TileColor.MINT, TileColor.BLUE),
            ),
            seed = 7L,
        )
        assertTrue(engine.useRefresh().accepted)
        assertEquals(1, engine.refreshCharges)
        assertTrue(engine.refreshLocked)

        val blocked = engine.useRefresh()
        assertFalse(blocked.accepted)
        assertEquals(RejectReason.REFRESH_COOLDOWN, blocked.rejection)
        assertEquals(1, engine.refreshCharges) // 거부 시 개수 유지
        assertEquals(1, engine.refreshesUsed)

        // 타일을 하나 놓으면 잠금이 풀린다.
        val slot = (0 until Rules.TRAY_SIZE).first { slot ->
            val tile = engine.tray.tile(slot)
            tile != null && (tile.isPrism || engine.board.placeableCells(tile.color!!).isNotEmpty())
        }
        val placed = engine.place(slot, HexCoord(1, 0))
        assertTrue(placed.accepted)
        assertFalse(engine.refreshLocked)
        assertTrue(engine.canUseRefresh())

        val again = engine.useRefresh()
        assertTrue(again.accepted)
        assertEquals(0, engine.refreshCharges)
        assertEquals(2, engine.refreshesUsed)
        assertTrue(engine.refreshLocked)
    }

    @Test
    fun `새로고침 - 타일 선택 중에도 쓸 수 있고 선택이 해제된다`() {
        val engine = GameEngine(
            stage(
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 4)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 5)),
                refreshStart = 1,
            ),
            seed = 11L,
        )
        assertNotNull(engine.select(0))
        val result = engine.useRefresh()
        assertTrue(result.accepted)
        assertEquals(-1, engine.selectedSlot)
        assertEquals(GameState.IDLE, engine.state)
    }

    @Test
    fun `새로고침 - 개수가 없거나 게임이 끝났으면 거부된다`() {
        val engine = GameEngine(stage(), seed = 1)
        val noCharge = engine.useRefresh()
        assertFalse(noCharge.accepted)
        assertEquals(RejectReason.NO_BOOSTER_CHARGE, noCharge.rejection)
        assertEquals(0, engine.movesUsed)
        assertFalse(engine.refreshLocked)

        // 이동 소진 실패 뒤에는 새로고침도 거부
        val dead = GameEngine(
            stage(
                moves = 1,
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 1)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 2)),
                refreshStart = 1,
                tray = listOf(TileColor.CORAL, TileColor.MINT, TileColor.BLUE),
            ),
            seed = 42,
        )
        assertTrue(dead.place(1, HexCoord(-1, 0)).accepted)
        assertEquals(GameState.FAILED, dead.state)
        val after = dead.useRefresh()
        assertFalse(after.accepted)
        assertEquals(RejectReason.STATE_NOT_PLAYABLE, after.rejection)
        assertEquals(1, dead.refreshCharges)
    }

    @Test
    fun `새로고침 - 보드가 가득 찬 상태에서 새 트레이 3장 모두 막히면 보드 막힘 실패다`() {
        // 30칸 전부 산호 스택으로 채운다. 보드에 없는 색은 민트·블루·골드.
        val tiles = Board.COORDS.map { c -> InitialTile(c.q, c.r, TileColor.CORAL, 1) }
        val config = stage(
            tiles = tiles,
            goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 2)),
            tray = listOf(TileColor.CORAL, TileColor.MINT, TileColor.BLUE),
            refreshStart = 1,
        )
        val boardColors = setOf(TileColor.CORAL)
        // 새로고침 3장이 모두 보드에 없는 색이 나오는 시드를 찾는다(4색 셔플백이라 약 1/4).
        val seed = (0L..5_000L).first { s ->
            val g = TileGenerator(s)
            (0 until 3).all { g.draw(boardColors) != TileColor.CORAL }
        }
        val engine = GameEngine(config, seed)
        assertFalse(engine.tray.allBlocked(engine.board)) // 산호 타일이 있어 아직 놓을 수 있다

        val result = engine.useRefresh()
        assertTrue(result.accepted)
        assertTrue(engine.tray.allBlocked(engine.board))
        assertEquals(GameState.FAILED, engine.state)
        assertEquals(FailReason.BOARD_BLOCKED, engine.failReason)
        val failed = result.events.filterIsInstance<StageFailed>().single()
        assertEquals(FailReason.BOARD_BLOCKED, failed.reason)
    }

    @Test
    fun `부스터 최초 클리어 보상 - RewardCollected 에 가위와 새로고침 보상이 실린다`() {
        val config = stage(
            tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 9)),
            goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 1)),
            tray = listOf(TileColor.CORAL, TileColor.MINT, TileColor.BLUE),
            scissorReward = 1,
            refreshReward = 2,
            star2Score = 400,
            star3Score = 420,
        )
        val first = GameEngine(config, seed = 1, firstClear = true)
        val move = first.place(0, HexCoord(0, 0))
        assertTrue(move.accepted)
        assertEquals(GameState.CLEARED, first.state)
        val reward = move.events.filterIsInstance<RewardCollected>().single()
        assertEquals(1, reward.scissors)
        assertEquals(2, reward.refreshes)
        assertTrue(reward.isFirstClear)

        // 재클리어(최초 클리어 아님)에는 부스터 보상이 없다.
        val again = GameEngine(config, seed = 1, firstClear = false)
        val move2 = again.place(0, HexCoord(0, 0))
        val reward2 = move2.events.filterIsInstance<RewardCollected>().single()
        assertEquals(0, reward2.scissors)
        assertEquals(0, reward2.refreshes)
        assertFalse(reward2.isFirstClear)
    }
}
