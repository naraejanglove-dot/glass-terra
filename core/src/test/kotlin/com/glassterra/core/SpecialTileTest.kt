package com.glassterra.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 2(v2.7) 특수 타일 3종 — 프리즘 · 태양꽃 · 봉인된 유리 — 규칙 테스트.
 */
class SpecialTileTest {

    private fun stage(
        moves: Int = 12,
        tiles: List<InitialTile> = emptyList(),
        goals: List<Goal> = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 1)),
        tray: List<TrayTile>? = listOf(TileColor.CORAL, TileColor.MINT, TileColor.BLUE).map { TrayTile.basic(it) },
        prismRate: Double = 0.0,
        sunflowerEnabled: Boolean = false,
        sunflowerStart: Int = 0,
        sealed: List<SealedCell> = emptyList(),
        star2: Int = 450,
        star3: Int = 500,
    ) = StageConfig(
        stage = 11,
        title = "테스트",
        subtitle = "",
        hint = "",
        moves = moves,
        initialTiles = tiles,
        initialTray = tray,
        goals = goals,
        star2Score = star2,
        star3Score = star3,
        prismRate = prismRate,
        sunflowerEnabled = sunflowerEnabled,
        sunflowerStart = sunflowerStart,
        sealed = sealed,
    )

    private fun idx(q: Int, r: Int): Int = Board.INDEX.getValue(HexCoord(q, r))

    // ------------------------------------------------------------------
    // 프리즘 타일 (v2.7 §2.1)
    // ------------------------------------------------------------------

    @Test
    fun `프리즘 타일은 색이 없고 보드의 모든 칸에 놓을 수 있다`() {
        val engine = GameEngine(
            stage(
                tray = listOf(TrayTile.prism(), TrayTile.basic(TileColor.CORAL), TrayTile.basic(TileColor.MINT)),
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 5)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 5)),
            ),
            seed = 1,
        )
        val selected = engine.select(0)!!
        assertEquals(TileKind.PRISM, selected.kind)
        assertNull(selected.color)
        assertEquals(30, selected.placeableCellCount)
        assertTrue(engine.tray.isPlayable(engine.board, 0))
        // 프리즘은 기존 스택 위(다른 색 포함)에도 놓을 수 있다 → 누를 수 있는 모든 칸이 대상.
        assertEquals(30, engine.board.placeableCells(TileColor.CORAL).size)
        assertTrue(engine.board.canPlace(TileColor.GOLD))
    }

    @Test
    fun `프리즘을 빈 칸에 놓을 때 색을 고르지 않으면 거부되고 타일을 소모하지 않는다`() {
        val engine = GameEngine(
            stage(
                tray = listOf(TrayTile.prism(), TrayTile.basic(TileColor.CORAL), TrayTile.basic(TileColor.MINT)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 5)),
            ),
            seed = 1,
        )
        val rejected = engine.place(0, HexCoord(0, 0))
        assertFalse(rejected.accepted)
        assertEquals(RejectReason.NEED_COLOR_CHOICE, rejected.rejection)
        assertEquals(0, engine.movesUsed)
        assertTrue(engine.board.isEmpty(HexCoord(0, 0)))
        assertTrue(engine.tray.tile(0)!!.isPrism)
        assertEquals(GameState.TILE_SELECTED, engine.state)

        // 색을 고르면 그 색으로 +1 (색 없는 빈 칸에 새 스택)
        val ok = engine.place(HexCoord(0, 0), TileColor.GOLD)
        assertTrue(ok.accepted)
        assertEquals(TileStack(TileColor.GOLD, 1), engine.board[HexCoord(0, 0)])
        assertEquals(1, engine.movesUsed)
        assertEquals(1, engine.prismTilesPlaced)
        // TILE_PLACED 는 프리즘 종류와 실제 놓인 색을 함께 알려 주고, SPECIAL_TILE_ACTIVATED("PRISM") 가 따라온다.
        val placed = ok.events.filterIsInstance<TilePlaced>().single()
        assertEquals(TileKind.PRISM, placed.kind)
        assertEquals(TileColor.GOLD, placed.color)
        val special = ok.events.filterIsInstance<SpecialTileActivated>().single()
        assertEquals("PRISM", special.kind)
        assertEquals(HexCoord(0, 0), special.coord)
    }

    @Test
    fun `프리즘을 기존 스택 위에 놓으면 그 스택 색으로 자동으로 맞춰진다`() {
        val engine = GameEngine(
            stage(
                tray = listOf(TrayTile.prism(), TrayTile.basic(TileColor.CORAL), TrayTile.basic(TileColor.MINT)),
                tiles = listOf(InitialTile(0, 0, TileColor.BLUE, 4)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 5)),
            ),
            seed = 1,
        )
        // 다른 색을 지정해도 기존 스택 색(BLUE)으로 덮어쓴다.
        val ok = engine.place(0, HexCoord(0, 0), TileColor.GOLD)
        assertTrue(ok.accepted)
        assertEquals(TileStack(TileColor.BLUE, 5), engine.board[HexCoord(0, 0)])
        assertEquals(TileColor.BLUE, (ok.events.first() as TilePlaced).color)
    }

    @Test
    fun `프리즘으로 만든 10개 스택도 일반 폭발 규칙 그대로 터진다`() {
        val engine = GameEngine(
            stage(
                tray = listOf(TrayTile.prism(), TrayTile.basic(TileColor.CORAL), TrayTile.basic(TileColor.MINT)),
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 9)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 5)),
            ),
            seed = 1,
        )
        val ok = engine.place(0, HexCoord(0, 0))
        assertTrue(ok.accepted)
        assertEquals(1, ok.explosionCount)
        assertEquals(100, ok.scoreGained)
        assertTrue(engine.board.isEmpty(HexCoord(0, 0)))
    }

    @Test
    fun `프리즘 생성기 - 0이면 예전과 완전히 같고 1이면 전부 프리즘, 10퍼센트면 그 근처`() {
        val a = TileGenerator(2026L)
        val b = TileGenerator(2026L, prismRate = 0.0)
        val boardColors = TileColor.BASIC.toSet()
        val seqA = List(200) { a.drawTile(boardColors) }
        val seqB = List(200) { b.drawTile(boardColors) }
        assertEquals(seqA, seqB)
        assertTrue(seqA.none { it.isPrism })

        val all = TileGenerator(7L, prismRate = 1.0)
        val seqAll = List(40) { all.drawTile(boardColors) }
        assertTrue(seqAll.all { it.isPrism })
        assertEquals(40, all.prismCount)

        val tenth = TileGenerator(99L, prismRate = 0.1)
        val seq10 = List(4000) { tenth.drawTile(boardColors) }
        val primes = seq10.count { it.isPrism }
        assertTrue("프리즘 수 $primes 가 10% 근처여야 한다", primes in 300..500)
        assertEquals(primes, tenth.prismCount)
        // 기본 타일의 색 분포는 여전히 4색 균등(프리즘을 뺀 나머지)
        val basicCounts = seq10.filter { !it.isPrism }.groupingBy { it.color!! }.eachCount()
        assertEquals(4, basicCounts.size)
        // 같은 시드 → 같은 순서
        val again = TileGenerator(99L, prismRate = 0.1)
        assertEquals(seq10, List(4000) { again.drawTile(boardColors) })
    }

    // ------------------------------------------------------------------
    // 태양꽃 타일 (v2.7 §2.2)
    // ------------------------------------------------------------------

    @Test
    fun `태양꽃 에너지 - 연쇄 폭발 1회에 1칸, 3칸이 차면 태양꽃 타일 1개를 얻는다`() {
        val engine = GameEngine(
            stage(
                moves = 12,
                tiles = listOf(
                    InitialTile(-1, 0, TileColor.CORAL, 9),
                    InitialTile(0, 0, TileColor.CORAL, 9),
                    InitialTile(1, 0, TileColor.CORAL, 9),
                ),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 10)),
                tray = listOf(TrayTile.basic(TileColor.CORAL), TrayTile.basic(TileColor.MINT), TrayTile.basic(TileColor.BLUE)),
                sunflowerEnabled = true,
            ),
            seed = 1,
        )
        val first = engine.place(0, HexCoord(-1, 0))
        assertTrue(first.accepted)
        assertEquals(3, first.explosionCount) // 3연쇄 → 에너지 +1
        assertEquals(1, first.sunflowerEnergyGained)
        assertEquals(1, engine.sunflowerEnergy)
        assertEquals(0, engine.sunflowerCharges)
        assertEquals(0, first.sunflowersGained)
        assertFalse(engine.canUseSunflower())

        // 에너지를 3까지 채우면 태양꽃 1개. 상태를 직접 만들 수 없으므로 3연쇄를 세 번 일으킨다.
        val manual = GameEngine(
            stage(
                moves = 30,
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 30)),
                tray = listOf(TrayTile.basic(TileColor.CORAL), TrayTile.basic(TileColor.MINT), TrayTile.basic(TileColor.GOLD)),
                sunflowerEnabled = true,
                tiles = listOf(
                    InitialTile(-1, 0, TileColor.CORAL, 9),
                    InitialTile(0, 0, TileColor.CORAL, 9),
                    InitialTile(1, 0, TileColor.CORAL, 9),
                    InitialTile(-1, 1, TileColor.MINT, 9),
                    InitialTile(0, 1, TileColor.MINT, 9),
                    InitialTile(1, 1, TileColor.MINT, 9),
                    InitialTile(-1, 2, TileColor.GOLD, 9),
                    InitialTile(0, 2, TileColor.GOLD, 9),
                    InitialTile(-1, 3, TileColor.GOLD, 9),
                ),
            ),
            seed = 2,
        )
        // 초기 트레이 슬롯 0·1·2 = 산호·민트·골드. 세 번 모두 초기 타일을 그대로 써서 리필과 무관하게 결정적이다.
        assertTrue(manual.place(0, HexCoord(-1, 0)).accepted) // 산호 3연쇄 → 에너지 1
        assertEquals(1, manual.sunflowerEnergy)
        // 민트 3연쇄 (슬롯 1 은 아직 초기 민트)
        assertTrue(manual.place(1, HexCoord(-1, 1)).accepted)
        assertEquals(2, manual.sunflowerEnergy)
        assertEquals(0, manual.sunflowerCharges)
        // 골드 3연쇄 (슬롯 2 는 아직 초기 골드) → 에너지 3 → 태양꽃 1개
        val third = manual.place(2, HexCoord(-1, 2))
        assertTrue(third.accepted)
        assertEquals(1, third.sunflowerEnergyGained)
        assertEquals(1, third.sunflowersGained)
        assertEquals(0, manual.sunflowerEnergy)
        assertEquals(1, manual.sunflowerCharges)
        assertTrue(manual.canUseSunflower())
    }

    @Test
    fun `태양꽃은 꺼진 스테이지나 타일이 없으면 거부된다`() {
        val disabled = GameEngine(
            stage(
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 3)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 5)),
                sunflowerEnabled = false,
            ),
            seed = 1,
        )
        assertEquals(RejectReason.NO_SUNFLOWER_CHARGE, disabled.useSunflower(HexCoord(0, 0)).rejection)

        val noCharge = GameEngine(
            stage(
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 3)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 5)),
                sunflowerEnabled = true,
            ),
            seed = 1,
        )
        assertEquals(RejectReason.NO_SUNFLOWER_CHARGE, noCharge.useSunflower(HexCoord(0, 0)).rejection)
    }

    @Test
    fun `태양꽃 타일은 10개 미만 스택도 즉시 폭발시키고 이동 횟수를 쓰지 않는다`() {
        val engine = GameEngine(
            stage(
                moves = 5,
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 5)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 5)),
                sunflowerEnabled = true,
                sunflowerStart = 1,
            ),
            seed = 1,
        )
        val result = engine.useSunflower(HexCoord(0, 0))
        assertTrue(result.accepted)
        assertTrue(result.usedSunflower)
        assertEquals(1, result.explosionCount)
        assertEquals(0, engine.movesUsed) // 이동 횟수 소모 없음
        assertEquals(5, engine.movesRemaining)
        assertEquals(0, engine.sunflowerCharges)
        assertEquals(1, engine.sunflowersUsed)
        assertTrue(engine.board.isEmpty(HexCoord(0, 0)))
        val explode = result.events.filterIsInstance<StackExploded>().single()
        assertEquals(5, explode.removed)
        assertEquals(0, explode.remaining)
        assertEquals("SUNFLOWER", result.events.filterIsInstance<SpecialTileActivated>().single().kind)
        assertEquals(GameState.IDLE, engine.state)
    }

    @Test
    fun `태양꽃 폭발의 파문은 이웃 9개를 연쇄 폭발시키고 초과분은 남긴다`() {
        val engine = GameEngine(
            stage(
                moves = 10,
                tiles = listOf(
                    InitialTile(0, 0, TileColor.CORAL, 9),
                    InitialTile(1, 0, TileColor.CORAL, 9),
                    InitialTile(2, 0, TileColor.CORAL, 9),
                ),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 10)),
                sunflowerEnabled = true,
                sunflowerStart = 1,
            ),
            seed = 1,
        )
        val result = engine.useSunflower(HexCoord(0, 0))
        assertTrue(result.accepted)
        // (0,0) 9 즉시 폭발 → (1,0) 9+1=10 폭발 → (2,0) 9+1=10 폭발 = 3연쇄
        assertEquals(3, result.explosionCount)
        assertTrue(result.isChain)
        assertEquals(1, engine.chainBursts)
        assertEquals(3, engine.maxChain)
        assertEquals(600, result.scoreGained)
        assertEquals(1, result.sunflowerEnergyGained) // 연쇄라서 태양꽃 에너지도 1칸
        assertEquals(1, engine.sunflowerEnergy)
        assertEquals(3, engine.totalExplosions)
    }

    @Test
    fun `태양꽃은 봉인된 유리 칸과 빈 칸을 직접 타깃으로 삼지 못한다`() {
        val engine = GameEngine(
            stage(
                tiles = listOf(
                    InitialTile(0, 0, TileColor.CORAL, 5),
                    InitialTile(1, 0, TileColor.MINT, 5),
                ),
                sealed = listOf(SealedCell(0, 0, hp = 2)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 5)),
                sunflowerEnabled = true,
                sunflowerStart = 1,
            ),
            seed = 1,
        )
        assertEquals(RejectReason.SEALED_TARGET, engine.useSunflower(HexCoord(0, 0)).rejection)
        assertEquals(RejectReason.NO_STACK, engine.useSunflower(HexCoord(-1, 0)).rejection)
        assertEquals(RejectReason.OUT_OF_BOARD, engine.useSunflower(HexCoord(9, 9)).rejection)
        assertEquals(1, engine.sunflowerCharges) // 거부된 사용은 타일을 소모하지 않는다
        assertEquals(0, engine.movesUsed)
    }

    @Test
    fun `태양꽃 사용으로 목표를 달성하면 이동을 쓰지 않고도 클리어한다`() {
        val engine = GameEngine(
            stage(
                moves = 5,
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 4)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 1)),
                sunflowerEnabled = true,
                sunflowerStart = 1,
                star2 = 400,
                star3 = 420,
            ),
            seed = 1,
        )
        val result = engine.useSunflower(HexCoord(0, 0))
        assertTrue(result.accepted)
        assertEquals(GameState.CLEARED, engine.state)
        // 점수 = 폭발 100 + 남은 이동 5×20 + 클리어 300 = 500
        assertEquals(500, engine.finalScore)
        assertEquals(3, engine.stars)
    }

    // ------------------------------------------------------------------
    // 봉인된 유리 (v2.7 §4.1)
    // ------------------------------------------------------------------

    @Test
    fun `봉인된 유리 - 폭발할 때마다 내구도가 1씩 줄고 두 번이면 해제된다`() {
        val coord = HexCoord(0, 0)
        val board = Board.of(listOf(InitialTile(0, 0, TileColor.CORAL, 9)), listOf(coord to 2))
        assertEquals(2, board.sealHpAt(coord))
        assertTrue(board.isSealed(coord))
        assertEquals(1, board.sealedCount())
        // 봉인 칸에도 같은 색 스택으로 쌓을 수 있고, 빈 봉인 칸에는 아무 색이나 놓을 수 있다.
        assertTrue(board.placeableCells(TileColor.CORAL).contains(coord))
        val emptySealed = Board.of(emptyList(), listOf(coord to 2))
        assertTrue(emptySealed.placeableCells(TileColor.MINT).contains(coord))
        assertTrue(emptySealed.isSealed(coord))

        val first = board.withTile(coord, TileColor.CORAL, 1)!! // 10
        assertTrue(first.isSealed(coord)) // 복사본에도 봉인이 유지된다
        val burst1 = BurstResolver.resolve(first, idx(0, 0))
        assertEquals(1, burst1.explosionCount)
        assertEquals(1, first.sealHpAt(coord))
        assertEquals(0, burst1.sealsBroken)
        assertEquals(1, burst1.sealDamageCount)
        val damaged = burst1.steps.filterIsInstance<BurstResolver.Step.SealDamaged>().single()
        assertEquals(coord, damaged.coord)
        assertEquals(1, damaged.remainingHp)
        assertTrue(burst1.steps.none { it is BurstResolver.Step.SealRemoved })

        // 두 번째 폭발 → 봉인 해제
        val second = first.withTile(coord, TileColor.CORAL, 10)!!
        val burst2 = BurstResolver.resolve(second, idx(0, 0))
        assertEquals(1, burst2.explosionCount)
        assertEquals(0, second.sealHpAt(coord))
        assertFalse(second.isSealed(coord))
        assertEquals(1, burst2.sealsBroken)
        assertEquals(listOf(coord), burst2.sealsBrokenCoords)
        val removed = burst2.steps.filterIsInstance<BurstResolver.Step.SealRemoved>().single()
        assertEquals(coord, removed.coord)
    }

    @Test
    fun `봉인된 유리 해제는 엔진 이벤트·목표 진행으로 기록된다`() {
        val engine = GameEngine(
            stage(
                moves = 6,
                tiles = listOf(InitialTile(0, 0, TileColor.CORAL, 9)),
                sealed = listOf(SealedCell(0, 0, hp = 1)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 1), Goal(GoalType.SEAL_BREAKS, 1)),
                tray = listOf(TrayTile.basic(TileColor.CORAL), TrayTile.basic(TileColor.MINT), TrayTile.basic(TileColor.BLUE)),
            ),
            seed = 1,
        )
        val result = engine.place(0, HexCoord(0, 0))
        assertTrue(result.accepted)
        assertEquals(1, result.sealsBroken)
        assertEquals(1, engine.sealsBroken)
        assertTrue(engine.isGoalSatisfied())
        assertEquals(GameState.CLEARED, engine.state)

        val types = result.events.map { it.type }
        val dmg = types.indexOf(GameEventType.OBSTACLE_DAMAGED)
        val rem = types.indexOf(GameEventType.OBSTACLE_REMOVED)
        assertTrue(dmg >= 0 && rem > dmg)
        assertEquals(0, (result.events[dmg] as ObstacleDamaged).remainingHp)
        assertEquals(HexCoord(0, 0), (result.events[rem] as ObstacleRemoved).coord)
        // 봉인 해제 이벤트는 폭발 연출 바로 뒤에 온다.
        assertEquals(GameEventType.STACK_EXPLODED, result.events[dmg - 1].type)
    }

    @Test
    fun `연쇄 파문으로 봉인 칸이 폭발해도 봉인이 풀린다`() {
        // (0,0) 민트 9(봉인 없음) → 폭발 → (1,0) 민트 9(봉인 hp 1) 파문 10 → 연쇄 폭발하며 봉인 해제
        val engine = GameEngine(
            stage(
                tiles = listOf(
                    InitialTile(0, 0, TileColor.MINT, 9),
                    InitialTile(1, 0, TileColor.MINT, 9),
                ),
                sealed = listOf(SealedCell(1, 0, hp = 2)),
                goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 5)),
                tray = listOf(TrayTile.basic(TileColor.MINT), TrayTile.basic(TileColor.CORAL), TrayTile.basic(TileColor.BLUE)),
            ),
            seed = 1,
        )
        val result = engine.place(0, HexCoord(0, 0))
        assertTrue(result.accepted)
        assertEquals(2, result.explosionCount)
        assertEquals(0, result.sealsBroken) // hp 2 → 1 : 아직 해제 아님
        assertEquals(1, engine.board.sealHpAt(HexCoord(1, 0)))
        assertEquals(1, result.events.count { it is ObstacleDamaged })
    }

    @Test
    fun `봉인된 유리 목표가 봉인 칸보다 크면 스테이지 검증에서 거부된다`() {
        val stages = StageCatalog.loadDefault()
        val broken = stages.map { s ->
            if (s.stage == 13) s.copy(goals = listOf(Goal(GoalType.SEAL_BREAKS, s.sealed.size + 1))) else s
        }
        var threw = false
        try {
            StageCatalog.validate(broken)
        } catch (e: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)

        val noSeal = stages.map { s ->
            if (s.stage == 13) s.copy(sealed = emptyList()) else s
        }
        threw = false
        try {
            StageCatalog.validate(noSeal)
        } catch (e: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun `Board 복사본은 봉인 상태를 그대로 가진다`() {
        val board = Board.of(
            listOf(InitialTile(0, 0, TileColor.CORAL, 3)),
            listOf(HexCoord(0, 0) to 2, HexCoord(-1, 0) to 1),
        )
        val copy = board.copy()
        assertEquals(2, copy.sealedCount())
        assertEquals(2, copy.sealHpAt(HexCoord(0, 0)))
        assertEquals(1, copy.sealHpAt(HexCoord(-1, 0)))
        assertEquals(0, copy.sealHpAt(HexCoord(1, 0)))
        // 원본은 독립적이다
        val damaged = BurstResolver.resolve(board, idx(0, 0))
        assertEquals(0, damaged.explosionCount)
        assertTrue(board.isSealed(HexCoord(0, 0)))
        assertNotNull(board.sealedCells().firstOrNull { it.first == HexCoord(-1, 0) })
    }
}
