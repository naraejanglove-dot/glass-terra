package com.glassterra.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {

    private fun stage(
        moves: Int = 10,
        tiles: List<InitialTile> = emptyList(),
        goals: List<Goal> = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 1)),
        tray: List<TileColor>? = listOf(TileColor.CORAL, TileColor.MINT, TileColor.BLUE),
        star2: Int = 450,
        star3: Int = 500,
        seedFirstClear: Int = 0,
    ) = StageConfig(
        stage = 1,
        title = "테스트",
        subtitle = "",
        hint = "",
        moves = moves,
        initialTiles = tiles,
        initialTray = tray?.map { TrayTile.basic(it) },
        goals = goals,
        star2Score = star2,
        star3Score = star3,
        seedFirstClear = seedFirstClear,
    )

    private fun game(engine: GameEngine, slot: Int, coord: HexCoord): MoveResult = engine.place(slot, coord)

    @Test
    fun `초기 상태 - 보드 프리필, 트레이, 남은 이동 수`() {
        val engine = GameEngine(
            stage(tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 4))),
            seed = 1,
        )
        assertEquals(TileStack(TileColor.CORAL, 4), engine.board[HexCoord(0, 0)])
        assertEquals(listOf(TileColor.CORAL, TileColor.MINT, TileColor.BLUE), engine.tray.colors())
        assertEquals(GameState.IDLE, engine.state)
        assertEquals(0, engine.movesUsed)
        assertEquals(10, engine.movesRemaining)
        assertEquals(0, engine.score)
        assertEquals(-1, engine.selectedSlot)
        assertFalse(engine.isGoalSatisfied())
    }

    @Test
    fun `빈 칸에는 아무 색이나 놓을 수 있고 수량 1이 된다`() {
        val engine = GameEngine(stage(goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 5))), seed = 1)
        val result = game(engine, 1, HexCoord(0, 0))

        assertTrue(result.accepted)
        assertEquals(TileColor.MINT, engine.board[HexCoord(0, 0)]?.color)
        assertEquals(1, engine.board.countAt(HexCoord(0, 0)))
        assertEquals(1, engine.movesUsed)
        assertEquals(9, engine.movesRemaining)
        assertEquals(GameState.IDLE, engine.state)

        // 이벤트 순서: TILE_PLACED → STACK_INCREASED(배치)
        assertEquals(GameEventType.TILE_PLACED, result.events[0].type)
        assertEquals(GameEventType.STACK_INCREASED, result.events[1].type)
        val placed = result.events[0] as TilePlaced
        assertEquals(TileColor.MINT, placed.color)
        assertEquals(HexCoord(0, 0), placed.coord)
        val increased = result.events[1] as StackIncreased
        assertEquals(IncreaseSource.PLACEMENT, increased.source)
        assertEquals(1, increased.count)

        // 사용한 슬롯은 즉시 새 타일로 채워진다.
        assertNotNull(engine.tray[1])
    }

    @Test
    fun `같은 색 스택에는 같은 색만 놓여 수량이 1 늘어난다`() {
        val engine = GameEngine(
            stage(
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 4)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 5)),
            ),
            seed = 1,
        )
        val result = game(engine, 0, HexCoord(0, 0))
        assertTrue(result.accepted)
        assertEquals(TileStack(TileColor.CORAL, 5), engine.board[HexCoord(0, 0)])
    }

    @Test
    fun `다른 색 스택 칸에 놓으려 하면 거부되고 타일을 소모하지 않는다`() {
        val engine = GameEngine(
            stage(
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 4)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 5)),
            ),
            seed = 1,
        )
        assertNotNull(engine.select(1)) // 민트 선택
        val before = engine.tray.colors()

        val result = engine.place(HexCoord(0, 0)) // 산호 칸에는 민트를 놓을 수 없다
        assertFalse(result.accepted)
        assertEquals(RejectReason.COLOR_MISMATCH, result.rejection)
        assertEquals(before, engine.tray.colors())
        assertEquals(0, engine.movesUsed)
        assertEquals(GameState.TILE_SELECTED, engine.state)
        assertEquals(1, engine.selectedSlot)
        assertEquals(TileStack(TileColor.CORAL, 4), engine.board[HexCoord(0, 0)])

        // 선택은 유지되므로 올바른 칸에는 바로 놓을 수 있다.
        val ok = engine.place(HexCoord(1, 0))
        assertTrue(ok.accepted)
        assertEquals(TileColor.MINT, engine.board[HexCoord(1, 0)]?.color)
    }

    @Test
    fun `선택하지 않고 놓거나 보드 밖에 놓으면 거부된다`() {
        val engine = GameEngine(stage(), seed = 1)
        val noSelection = engine.place(HexCoord(0, 0))
        assertFalse(noSelection.accepted)
        assertEquals(RejectReason.NO_TILE_SELECTED, noSelection.rejection)

        assertNotNull(engine.select(0))
        val out = engine.place(HexCoord(9, 9))
        assertFalse(out.accepted)
        assertEquals(RejectReason.OUT_OF_BOARD, out.rejection)
        assertEquals(0, engine.movesUsed)
        assertEquals(30, engine.board.emptyCount()) // 아무것도 놓이지 않았다
    }

    @Test
    fun `타일 선택 - 배치 가능 칸 수를 알려 주고 같은 슬롯을 다시 고르면 취소된다`() {
        val engine = GameEngine(stage(tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 3))), seed = 1)
        val selected = engine.select(1)!!
        assertEquals(GameEventType.TILE_SELECTED, selected.type)
        assertEquals(1, selected.slot)
        assertEquals(TileColor.MINT, selected.color)
        assertEquals(29, selected.placeableCellCount) // 빈 칸 29개

        val coral = engine.select(0)
        assertNotNull(coral)
        // 산호는 빈 칸 29 + 자기 스택 1 = 30칸 모두에 놓을 수 있다.
        assertEquals(30, coral!!.placeableCellCount)

        assertNull(engine.select(0)) // 같은 슬롯 다시 선택 → 취소
        assertEquals(-1, engine.selectedSlot)
        assertEquals(GameState.IDLE, engine.state)
    }

    @Test
    fun `10개 폭발 - 폭발 이벤트와 점수, 초과분 보존`() {
        val engine = GameEngine(
            stage(
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 9)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 5)),
            ),
            seed = 1,
        )
        val result = game(engine, 0, HexCoord(0, 0))

        assertTrue(result.accepted)
        assertEquals(1, result.explosionCount)
        assertFalse(result.isChain)
        assertEquals(100, result.scoreGained)
        assertEquals(100, engine.score)
        assertEquals(1, engine.totalExplosions)
        assertEquals(1, engine.colorExplosions(TileColor.CORAL))
        assertEquals(0, engine.chainBursts)
        assertEquals(1, engine.maxChain)
        assertNull(engine.board[HexCoord(0, 0)]) // 9+1 → 10 제거 → 빈 칸

        val exploded = result.events.filterIsInstance<StackExploded>().single()
        assertEquals(10, exploded.removed)
        assertEquals(0, exploded.remaining)
        assertEquals(1, exploded.orderInBurst)
        assertEquals(1, exploded.burstSize)
        assertTrue(result.events.none { it is ChainExploded })
        assertTrue(result.events.filterIsInstance<StackExploded>().single().level == EventLevel.SUCCESS)
    }

    @Test
    fun `연쇄 폭발 - 3연쇄 이벤트와 연쇄 점수 배율`() {
        val engine = GameEngine(
            stage(
                tiles = listOf(
                    InitialTile(-1, 0, TileColor.CORAL, 9),
                    InitialTile(0, 0, TileColor.CORAL, 9),
                    InitialTile(1, 0, TileColor.CORAL, 9),
                ),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 3), Goal(GoalType.CHAIN_BURSTS, 1)),
                moves = 10,
            ),
            seed = 1,
        )
        val result = game(engine, 0, HexCoord(-1, 0))

        assertTrue(result.accepted)
        assertEquals(3, result.explosionCount)
        assertTrue(result.isChain)
        // n번째 폭발은 n × 100점: 100 + 200 + 300 = 600
        assertEquals(600, result.scoreGained)
        assertEquals(600, engine.score)
        assertEquals(3, engine.totalExplosions)
        assertEquals(1, engine.chainBursts)
        assertEquals(3, engine.maxChain)

        val kinds = result.events.map { it.type }
        val chainedIdx = kinds.indexOf(GameEventType.CHAIN_EXPLODED)
        assertTrue(chainedIdx > 0)
        val chain = result.events[chainedIdx] as ChainExploded
        assertEquals(3, chain.burstSize)
        assertEquals(600, chain.scoreGained)
        assertEquals(1, chain.chainBurstsSoFar)
        assertEquals(listOf(HexCoord(-1, 0), HexCoord(0, 0), HexCoord(1, 0)), chain.coords)
        assertEquals(EventLevel.SPECIAL, chain.level)

        // 폭발 3회의 orderInBurst 와 burstSize
        val explodes = result.events.filterIsInstance<StackExploded>()
        assertEquals(listOf(1, 2, 3), explodes.map { it.orderInBurst })
        assertEquals(listOf(3, 3, 3), explodes.map { it.burstSize })
        // 파문 2회가 폭발 사이에 들어간다.
        assertEquals(2, result.events.count { it is StackIncreased && it.source == IncreaseSource.RIPPLE })

        // 목표(총 3 폭발 + 연쇄 1회) 달성 → 클리어
        assertEquals(GameState.CLEARED, engine.state)
        assertEquals(GameState.CLEARED, result.state)
    }

    @Test
    fun `이동 소진 실패 - 남은 이동이 0인데 목표 미달이면 실패한다`() {
        val engine = GameEngine(
            stage(
                moves = 2,
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 1)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 2)),
            ),
            seed = 42,
        )
        // 폭발이 나지 않게 아무 빈 칸에나 2번 놓는다.
        val first = game(engine, 1, HexCoord(-1, 0))
        assertTrue(first.accepted)
        assertEquals(GameState.IDLE, engine.state)
        assertEquals(1, engine.movesRemaining)

        val second = game(engine, 2, HexCoord(1, 0))
        assertTrue(second.accepted)
        assertEquals(0, engine.movesRemaining)
        assertEquals(2, engine.movesUsed)
        assertEquals(GameState.FAILED, engine.state)
        assertEquals(FailReason.MOVES_EXHAUSTED, engine.failReason)

        val failed = second.events.filterIsInstance<StageFailed>().single()
        assertEquals(FailReason.MOVES_EXHAUSTED, failed.reason)
        assertEquals(2, failed.movesUsed)
        assertEquals(GoalProgress(Goal(GoalType.TOTAL_EXPLOSIONS, 2), 0), failed.goalProgress.single())
        assertEquals(EventLevel.MAJOR, failed.level)

        // 실패 후에는 입력이 막힌다.
        assertNull(engine.select(0))
        assertEquals(RejectReason.STATE_NOT_PLAYABLE, engine.place(0, HexCoord(2, 0)).rejection)
        assertEquals(2, engine.movesUsed)
    }

    @Test
    fun `보드 막힘 실패 - 보드가 가득 차고 트레이 3개 모두 배치 불가면 실패한다`() {
        // 29칸을 산호·민트·블루로 채우고 빈 칸 하나(E)만 남긴다. 트레이에는 산호와 골드 두 개.
        val emptyCell = HexCoord(0, 0)
        val tiles = Board.COORDS.filter { it != emptyCell }.mapIndexed { i, c ->
            InitialTile(c.q, c.r, listOf(TileColor.CORAL, TileColor.MINT, TileColor.BLUE)[i % 3], 1)
        }
        val config = stage(
            moves = 10,
            tiles = tiles,
            goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 2)),
            tray = listOf(TileColor.CORAL, TileColor.GOLD, TileColor.GOLD),
        )
        // 리필로 골드가 뽑히는 시드를 찾는다(보드에 골드가 없으므로 3연속 배제는 관여하지 않는다).
        val boardColors = setOf(TileColor.CORAL, TileColor.MINT, TileColor.BLUE)
        val seed = (0L..500L).first { TileGenerator(it).draw(boardColors) == TileColor.GOLD }

        val engine = GameEngine(config, seed)
        assertTrue(engine.board.emptyCount() == 1)
        assertEquals(GameState.IDLE, engine.state) // 빈 칸이 있으니 아직 막힌 것이 아니다.

        val result = game(engine, 0, emptyCell) // 마지막 빈 칸을 산호로 채운다 → 보드 가득 참
        assertTrue(result.accepted)
        assertTrue(engine.board.isFull())
        assertEquals(listOf(TileColor.GOLD, TileColor.GOLD, TileColor.GOLD), engine.tray.colors())
        assertTrue(engine.tray.allBlocked(engine.board))
        assertEquals(GameState.FAILED, engine.state)
        assertEquals(FailReason.BOARD_BLOCKED, engine.failReason)
        val failed = result.events.filterIsInstance<StageFailed>().single()
        assertEquals(FailReason.BOARD_BLOCKED, failed.reason)

        // 같은 수라도 리필로 보드에 있는 색이 나오면 막히지 않는다.
        val seedWithPlayable = (0L..500L).first { TileGenerator(it).draw(boardColors) != TileColor.GOLD }
        val engine2 = GameEngine(config, seedWithPlayable)
        val result2 = game(engine2, 0, emptyCell)
        assertTrue(result2.accepted)
        assertTrue(engine2.board.isFull())
        assertFalse(engine2.tray.allBlocked(engine2.board))
        assertEquals(GameState.IDLE, engine2.state)
        assertNull(engine2.failReason)
    }

    @Test
    fun `클리어 우선순위 - 이동을 다 써서 0이 되어도 목표를 달성하면 클리어가 먼저다`() {
        val engine = GameEngine(
            stage(
                moves = 1,
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 9)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 1)),
                star2 = 350,
                star3 = 400,
                seedFirstClear = 0,
            ),
            seed = 1,
            firstClear = true,
        )
        val result = game(engine, 0, HexCoord(0, 0))

        assertTrue(result.accepted)
        assertEquals(GameState.CLEARED, engine.state)
        assertEquals(0, engine.movesRemaining)
        assertNull(engine.failReason)
        // 최종 점수 = 폭발 100 + 남은 이동 0 × 20 + 클리어 보너스 300
        assertEquals(400, engine.finalScore)
        assertEquals(3, engine.stars)
        // 물방울 = 기본 10 + 최초 클리어 10 + 별 3개 5
        assertEquals(25, engine.dropletsAwarded)
        assertEquals(0, engine.seedsAwarded)

        val cleared = result.events.filterIsInstance<StageCleared>().single()
        assertEquals(400, cleared.finalScore)
        assertEquals(100, cleared.explosionScore)
        assertEquals(3, cleared.stars)
        assertEquals(1, cleared.movesUsed)
        assertEquals(0, cleared.movesRemaining)
        assertTrue(result.events.none { it is StageFailed })
        // 순서: ... → RewardCollected → StageCleared
        val tail = result.events.takeLast(2).map { it.type }
        assertEquals(listOf(GameEventType.REWARD_COLLECTED, GameEventType.STAGE_CLEARED), tail)
        val reward = result.events.filterIsInstance<RewardCollected>().single()
        assertEquals(25, reward.droplets)
        assertTrue(reward.isFirstClear)

        // 클리어 이후 추가 입력 차단
        assertNull(engine.select(1))
        assertEquals(RejectReason.STATE_NOT_PLAYABLE, engine.place(1, HexCoord(-1, 0)).rejection)
    }

    @Test
    fun `최초 클리어가 아니면 최초 보너스 물방울과 씨앗이 빠진다`() {
        val config = stage(
            moves = 5,
            tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 9)),
            goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 1)),
            star2 = 2000,
            star3 = 3000,
            seedFirstClear = 1,
        )
        val engine = GameEngine(config, seed = 1, firstClear = false)
        val result = game(engine, 0, HexCoord(0, 0))

        assertEquals(GameState.CLEARED, engine.state)
        assertEquals(1, engine.stars)
        // 기본 10 + 별3 보너스 없음 + 최초 클리어 아님
        assertEquals(10, engine.dropletsAwarded)
        assertEquals(0, engine.seedsAwarded)
        // 최종 점수 = 100 + 남은 이동 4 × 20 + 300 = 480
        assertEquals(480, engine.finalScore)
        assertFalse(result.events.filterIsInstance<RewardCollected>().single().isFirstClear)

        // 최초 클리어이고 별 3개면 씨앗도 받는다.
        val first = GameEngine(config.copy(star2Score = 100, star3Score = 100), seed = 1, firstClear = true)
        game(first, 0, HexCoord(0, 0))
        assertEquals(10 + 10 + 5, first.dropletsAwarded)
        assertEquals(1, first.seedsAwarded)
    }

    @Test
    fun `목표 진행도 - 색 폭발·연쇄·최대 연쇄 목표를 센다`() {
        val engine = GameEngine(
            stage(
                tiles = listOf(
                    InitialTile(-1, 0, TileColor.CORAL, 9),
                    InitialTile(0, 0, TileColor.CORAL, 9),
                    InitialTile(1, 0, TileColor.CORAL, 8),
                    InitialTile(-1, 1, TileColor.MINT, 9),
                ),
                goals = listOf(
                    Goal(GoalType.COLOR_EXPLOSIONS, 2, TileColor.CORAL),
                    Goal(GoalType.CHAIN_BURSTS, 1),
                    Goal(GoalType.MAX_CHAIN, 3),
                    Goal(GoalType.TOTAL_EXPLOSIONS, 4),
                ),
                moves = 10,
            ),
            seed = 1,
        )
        // 첫 배치: (-1,0) 산호 → 2연쇄(0,0 까지) → 아직 3연쇄 아님.
        val first = game(engine, 0, HexCoord(-1, 0))
        assertTrue(first.accepted)
        assertEquals(2, first.explosionCount)
        assertEquals(1, engine.chainBursts)
        assertEquals(2, engine.maxChain)
        assertEquals(2, engine.colorExplosions(TileColor.CORAL))

        val progress = engine.goalProgress()
        assertEquals(2, progress[0].current) // 산호 폭발 2/2
        assertTrue(progress[0].achieved)
        assertEquals(1, progress[1].current) // 연쇄 1/1
        assertTrue(progress[1].achieved)
        assertEquals(2, progress[2].current) // 최대 연쇄 2/3
        assertFalse(progress[2].achieved)
        assertEquals(2, progress[3].current) // 총 폭발 2/4
        assertFalse(engine.isGoalSatisfied())
        assertEquals(GameState.IDLE, engine.state)
    }

    @Test
    fun `place(slot, coord) 는 자동으로 타일을 고르고 바로 놓는다`() {
        val engine = GameEngine(stage(goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 5))), seed = 1)
        val result = engine.place(2, HexCoord(0, 0))
        assertTrue(result.accepted)
        assertEquals(TileColor.BLUE, engine.board[HexCoord(0, 0)]?.color)
        assertEquals(GameState.IDLE, engine.state)
        assertEquals(-1, engine.selectedSlot)
    }

    @Test
    fun `트레이 보조 - 막힌 슬롯과 전부 막힘 판정`() {
        val board = Board.of(
            Board.COORDS.map { c -> InitialTile(c.q, c.r, TileColor.CORAL, 1) },
        )
        val tray = Tray(listOf(TileColor.CORAL, TileColor.MINT, TileColor.GOLD).map { TrayTile.basic(it) })
        assertFalse(tray.isPlayable(board, 1))
        assertFalse(tray.isPlayable(board, 2))
        assertTrue(tray.isPlayable(board, 0))
        assertFalse(tray.allBlocked(board))
        assertEquals(listOf(1, 2), tray.blockedSlots(board))

        val blockedTray = Tray(listOf(TileColor.MINT, TileColor.BLUE, TileColor.GOLD).map { TrayTile.basic(it) })
        assertTrue(blockedTray.allBlocked(board))
    }
}
