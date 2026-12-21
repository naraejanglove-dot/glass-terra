package com.glassterra.app.game

import com.glassterra.core.Board
import com.glassterra.core.FailReason
import com.glassterra.core.GameEngine
import com.glassterra.core.GameState
import com.glassterra.core.HexCoord
import com.glassterra.core.MoveResult
import com.glassterra.core.StageCatalog
import com.glassterra.core.TileColor
import com.glassterra.core.TrayTile
import com.glassterra.core.TileKind
import com.glassterra.core.SpecialTileActivated
import com.glassterra.core.StackExploded
import com.glassterra.core.StageCleared
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 연출 타임라인(v2.9 타이밍 밴드) 단위 테스트.
 *
 * - 배치 100~180ms · 폭발 250~400ms · 연쇄 간 100~180ms · 2연쇄 이상 강조 정지 50~80ms
 * - 실제 GameEngine(규칙 v1) 이벤트로 타임라인을 만들어 검증한다.
 */
class MoveTimelineTest {

    private val stages = StageCatalog.loadDefault()

    private fun build(engine: GameEngine, move: MoveResult): MoveTimeline =
        MoveTimelineBuilder.build(move.events, engine.tray.tiles())

    @Test
    fun `배치만 있는 이동 - 배치는 100~180ms, 트레이 보충은 배치 직후`() {
        val engine = GameEngine(stages[0], seed = 2026L) // 스테이지 1: (0,0) 산호 8
        val move = engine.place(0, HexCoord(0, 0))        // 산호 8 → 9 (폭발 없음)
        assertTrue(move.accepted)
        assertEquals(0, move.explosionCount)

        val tl = build(engine, move)
        assertFalse(tl.hasResult)
        assertEquals(2, tl.cues.size)

        val place = tl.cues[0] as Cue.PlaceStart
        val refill = tl.cues[1] as Cue.Refill
        assertEquals(0L, place.timeMs)
        assertEquals(HexCoord(0, 0), place.coord)
        assertEquals(9, place.newCount)
        assertEquals(Timing.PLACE_MS, refill.timeMs)
        assertEquals(0, refill.slot)
        assertNotNull(refill.color)
        assertTrue("배치 연출은 100~180ms", Timing.PLACE_MS in 100L..180L)
        assertTrue("배치 연출", refill.timeMs - place.timeMs in 100L..180L)
        assertTrue("타임라인은 마지막 큐 뒤에 꼬리가 있다", tl.totalMs > refill.timeMs)
    }

    @Test
    fun `3연쇄 - 폭발 250~400ms, 파문 100~180ms, 2연쇄 강조 정지 50~80ms`() {
        // R1 스테이지 4: (-1,0)·(0,0)·(1,0) 산호 9-8-9 일직선, 초기 트레이 [산호, 민트, 골드].
        // 1수: 가운데 8을 9로 채운다(폭발 없음). 2수: (-1,0) 9를 터뜨리면 파문이 가운데→(1,0)으로 이어져 3연쇄.
        val stage4 = stages[3]
        val seed = (0L..200L).first { s ->
            val probe = GameEngine(stage4, s)
            probe.place(0, HexCoord(0, 0))
            probe.tray.colors().contains(TileColor.CORAL)
        }
        val engine = GameEngine(stage4, seed = seed)
        val fill = engine.place(0, HexCoord(0, 0)) // 산호 8 → 9 (폭발 없음)
        assertTrue(fill.accepted)
        assertEquals(0, fill.explosionCount)
        val coralSlot = engine.tray.colors().indexOf(TileColor.CORAL)
        val move = engine.place(coralSlot, HexCoord(-1, 0))
        assertTrue(move.accepted)
        assertEquals(3, move.explosionCount)

        val tl = build(engine, move)
        assertTrue(tl.cues.zipWithNext().all { (a, b) -> a.timeMs <= b.timeMs })

        val explodes = tl.cues.filterIsInstance<Cue.ExplodeStart>()
        assertEquals(3, explodes.size)
        assertEquals(listOf(1, 2, 3), explodes.map { it.order })
        assertTrue(explodes.all { it.burstSize == 3 })

        val ripples = tl.cues.filterIsInstance<Cue.RippleStart>()
        val arrives = tl.cues.filterIsInstance<Cue.RippleArrive>()
        assertEquals(2, ripples.size)
        assertEquals(2, arrives.size)

        // 배치 → 첫 폭발
        val place = tl.cues.first() as Cue.PlaceStart
        assertEquals(0L, place.timeMs)
        assertTrue(explodes[0].timeMs - place.timeMs in 100L..180L)

        // 폭발 1회 연출 250~400ms, 파문 이동 100~180ms, 그 뒤 50~80ms 강조 정지
        for (k in 0..1) {
            val explode = explodes[k]
            val arrive = arrives[k]
            val nextExplode = explodes[k + 1]
            assertTrue("파문은 폭발 직후 출발", ripples[k].timeMs - explode.timeMs in 250L..400L)
            assertTrue("파문 이동은 100~180ms", arrive.timeMs - ripples[k].timeMs in 100L..180L)
            assertTrue("2연쇄 이상 강조 정지는 50~80ms", nextExplode.timeMs - arrive.timeMs in 50L..80L)
        }

        // 마지막 폭발 뒤 연쇄 요약 배너가 한 번
        val chain = tl.cues.filterIsInstance<Cue.ChainStart>()
        assertEquals(1, chain.size)
        assertEquals(3, chain[0].burstSize)
        assertEquals(100 + 200 + 300, chain[0].scoreGained)
        assertTrue(chain[0].timeMs - explodes[2].timeMs in 250L..400L)

        // 파문 도착 좌표 순서: (-1,0) 폭발 → (0,0), (0,0) 폭발 → (1,0)
        assertEquals(HexCoord(0, 0), arrives[0].to)
        assertEquals(10, arrives[0].newCount)
        assertEquals(HexCoord(1, 0), arrives[1].to)
        assertEquals(10, arrives[1].newCount)

        // 스테이지 4 목표(3연쇄 + 총 5회)는 아직 미달(폭발 3회) → 결과 큐 없음
        assertFalse(tl.hasResult)
    }

    @Test
    fun `같은 폭발에서 나온 여러 파문은 동시에 출발한다`() {
        // 스테이지 6: (0,0)·(1,0) 블루 8. (0,0)에 블루를 두 번 넣으면 10 폭발 → (1,0) 8+1=9 (파문 1개)
        // 스테이지 7: (-1,0) 산호 8, (0,-1) 산호 8 — 둘 다 (0,0)=민트 이웃이 아니다.
        // 스테이지 5: (-1,0)·(0,0)·(1,0) 산호 9 → 폭발 1회차 때 이웃 중 같은 색은 (0,0) 하나뿐.
        // 여러 파문이 동시에 나가는 배치를 직접 만들기 위해 스테이지 10의 초기 보드를 쓴다:
        // (-1,1) 산호 9 · (0,1) 산호 8 · (1,1) 산호 9, (0,0) 블루 8 · (1,0) 민트 8 …
        // 여기서는 엔진 이벤트 순서(같은 fromExplosion 연속 파문)를 합성 이벤트로 검증한다.
        val from = HexCoord(-1, 1)
        val burst = listOf(
            com.glassterra.core.StackIncreased(HexCoord(0, 1), TileColor.CORAL, 9, 1, com.glassterra.core.IncreaseSource.RIPPLE, from),
            com.glassterra.core.StackIncreased(HexCoord(1, 1), TileColor.CORAL, 10, 1, com.glassterra.core.IncreaseSource.RIPPLE, from),
        )
        val tl = MoveTimelineBuilder.build(
            events = listOf(com.glassterra.core.TilePlaced(0, TileColor.CORAL, from)) +
                com.glassterra.core.StackIncreased(from, TileColor.CORAL, 10, 1, com.glassterra.core.IncreaseSource.PLACEMENT) +
                com.glassterra.core.StackExploded(from, TileColor.CORAL, 10, 0, 1, 1) + burst,
            refillTiles = listOf(TrayTile.basic(TileColor.MINT), null, null),
        )
        val starts = tl.cues.filterIsInstance<Cue.RippleStart>()
        assertEquals(2, starts.size)
        assertEquals("여러 파문은 같은 시각에 출발", starts[0].timeMs, starts[1].timeMs)
        val arriveTimes = tl.cues.filterIsInstance<Cue.RippleArrive>().map { it.timeMs }
        assertEquals(1, arriveTimes.distinct().size)
    }

    @Test
    fun `클리어 - 마지막 큐는 Clear이고 결과 플래그가 선다`() {
        // 스테이지 1을 클리어할 수 있는 시드를 찾아 그 마지막 수의 타임라인을 검사한다.
        var found: MoveTimeline? = null
        var lastMove: MoveResult? = null
        for (seed in 0L until 400L) {
            val engine = GameEngine(stages[0], seed)
            var m: MoveResult? = null
            var guard = 0
            while (engine.state != GameState.CLEARED && engine.state != GameState.FAILED && guard++ < 20) {
                val tray = engine.tray.colors()
                val coralSlot = tray.indexOf(TileColor.CORAL)
                val slot = if (coralSlot >= 0) coralSlot else 0
                val color = engine.tray[slot] ?: break
                val cells = engine.board.placeableCells(color)
                if (cells.isEmpty()) break
                val target = if (color == TileColor.CORAL && cells.contains(HexCoord(0, 0))) HexCoord(0, 0) else cells.first()
                m = engine.place(slot, target)
            }
            if (engine.state == GameState.CLEARED && m != null) {
                found = build(engine, m)
                lastMove = m
                break
            }
        }
        assertNotNull("스테이지 1을 클리어하는 시드를 찾지 못했다", found)
        val tl = found!!
        val last = tl.cues.last()
        assertTrue("마지막 큐는 Clear", last is Cue.Clear)
        assertTrue(tl.hasResult)
        assertTrue(tl.totalMs > last.timeMs)
        val cleared = last as Cue.Clear
        assertTrue(cleared.result.stars in 1..3)
        assertNotNull(lastMove)
    }

    @Test
    fun `실패(이동 소진) - 마지막 큐는 Fail이고 사유가 MOVES_EXHAUSTED`() {
        val engine = GameEngine(stages[0], seed = 11L)
        var m: MoveResult? = null
        var used = 0
        while (engine.state != GameState.CLEARED && engine.state != GameState.FAILED) {
            val slot = 0
            val color = engine.tray[slot] ?: break
            // 빈 칸마다 타일 하나씩만 놓아 폭발이 나지 않게 한다.
            val empty = engine.board.placeableCells(color).firstOrNull { engine.board.isEmpty(it) } ?: break
            m = engine.place(slot, empty)
            used++
            if (used > 30) break
        }
        assertEquals(GameState.FAILED, engine.state)
        val tl = build(engine, m!!)
        val fail = tl.cues.last() as Cue.Fail
        assertEquals(FailReason.MOVES_EXHAUSTED, fail.result.reason)
        assertTrue(tl.hasResult)
    }

    @Test
    fun `프리즘 타일 배치 - 배치 큐에 프리즘 표시가 실리고 보충도 프리즘을 알려 준다`() {
        val coord = HexCoord(0, 0)
        val events = listOf(
            com.glassterra.core.TilePlaced(0, TileColor.GOLD, coord, TileKind.PRISM),
            com.glassterra.core.StackIncreased(coord, TileColor.GOLD, 1, 1, com.glassterra.core.IncreaseSource.PLACEMENT),
            SpecialTileActivated(coord, "PRISM"),
        )
        val tl = MoveTimelineBuilder.build(events, listOf(TrayTile.prism(), TrayTile.basic(TileColor.MINT), null))
        val place = tl.cues.filterIsInstance<Cue.PlaceStart>().single()
        assertTrue("프리즘 배치 표시", place.isPrism)
        assertEquals(TileColor.GOLD, place.color)
        val refill = tl.cues.filterIsInstance<Cue.Refill>().single()
        assertTrue("보충된 타일도 프리즘", refill.isPrism)
        // 프리즘 발동은 PlaceStart.isPrism 으로 접히므로 별도 SpecialActivated 큐가 생기지 않는다.
        assertTrue(tl.cues.none { it is Cue.SpecialActivated })
        assertEquals(2, tl.cues.size)
    }

    @Test
    fun `태양꽃 발동 - 배치 없이 SpecialActivated 뒤 폭발이 이어진다`() {
        val coord = HexCoord(0, 0)
        val events = listOf(
            SpecialTileActivated(coord, "SUNFLOWER"),
            StackExploded(coord, TileColor.CORAL, 5, 0, 1, 1),
        )
        val tl = MoveTimelineBuilder.build(events, listOf(null, null, null))
        assertTrue(tl.cues.none { it is Cue.PlaceStart })
        val special = tl.cues.filterIsInstance<Cue.SpecialActivated>().single()
        assertEquals(coord, special.coord)
        assertEquals("SUNFLOWER", special.kind)
        assertEquals(0L, special.timeMs)
        val explode = tl.cues.filterIsInstance<Cue.ExplodeStart>().single()
        assertEquals(special.timeMs + Timing.SPECIAL_ACTIVATE_MS, explode.timeMs)
        assertEquals(1, explode.order)
    }

    @Test
    fun `봉인된 유리 - 폭발과 같은 시각에 균열·해제 큐가 생기고 다음 연쇄보다 먼저다`() {
        val c0 = HexCoord(0, 0)
        val c1 = HexCoord(1, 0)
        val events = listOf(
            SpecialTileActivated(c0, "SUNFLOWER"),
            StackExploded(c0, TileColor.CORAL, 10, 0, 1, 2),
            com.glassterra.core.ObstacleDamaged(c0, 1),
            StackExploded(c1, TileColor.CORAL, 10, 0, 2, 2),
            com.glassterra.core.ObstacleDamaged(c1, 0),
            com.glassterra.core.ObstacleRemoved(c1),
        )
        val tl = MoveTimelineBuilder.build(events, listOf(null, null, null))
        val cracks = tl.cues.filterIsInstance<Cue.SealCrack>()
        assertEquals(2, cracks.size)
        assertEquals(1, cracks[0].remainingHp)
        assertEquals(0, cracks[1].remainingHp)
        val broke = tl.cues.filterIsInstance<Cue.SealBreak>().single()
        assertEquals(c1, broke.coord)
        val explodes = tl.cues.filterIsInstance<Cue.ExplodeStart>()
        assertEquals(2, explodes.size)
        // 첫 폭발(0,0) 때의 균열은 첫 폭발 시각, 두 번째 폭발(1,0)의 해제는 두 번째 폭발 시각과 같다.
        assertEquals(explodes[0].timeMs, cracks[0].timeMs)
        assertEquals(explodes[1].timeMs, cracks[1].timeMs)
        assertEquals(explodes[1].timeMs, broke.timeMs)
        // 큐 정렬(시간 비내림차순) 유지
        assertTrue(tl.cues.zipWithNext().all { (a, b) -> a.timeMs <= b.timeMs })
    }

    @Test
    fun `가위 사용 - ScissorsRemove 큐 하나가 스택 제거를 재생한다 (Phase 3)`() {
        // 스테이지 16: 가위 1개를 들고 시작한다(초기 보드에 스택이 많다)
        val stage16 = stages.first { it.stage == 16 }
        val engine = GameEngine(stage16, seed = 2026L)
        val target = Board.COORDS.first { c -> engine.board[c] != null && !engine.board.isSealed(c) }
        val stack = engine.board[target]!!
        val move = engine.useScissors(target)
        assertTrue(move.accepted)
        val tl = MoveTimelineBuilder.build(move.events, engine.tray.tiles())
        val cue = tl.cues.single() as Cue.ScissorsRemove
        assertEquals(target, cue.coord)
        assertEquals(stack.color, cue.color)
        assertEquals(stack.count, cue.count)
        assertEquals(0L, cue.timeMs)
        assertEquals(Timing.SCISSORS_MS + Timing.TAIL_MS, tl.totalMs)
        assertFalse(tl.hasResult)
    }

    @Test
    fun `새로고침 사용 - RefreshTray 큐가 새 트레이 3장을 담는다 (Phase 3)`() {
        val stage17 = stages.first { it.stage == 17 }
        val engine = GameEngine(stage17, seed = 2026L)
        val before = engine.tray.tiles()
        val move = engine.useRefresh()
        assertTrue(move.accepted)
        val after = engine.tray.tiles()
        assertNotEquals(before, after)
        val tl = MoveTimelineBuilder.build(move.events, after)
        val cue = tl.cues.single() as Cue.RefreshTray
        assertEquals(after, cue.tiles)
        assertEquals(0L, cue.timeMs)
        assertEquals(Timing.REFRESH_MS + Timing.TAIL_MS, tl.totalMs)
        assertFalse(tl.hasResult)
    }

    @Test
    fun `부스터를 섞어 둔 판도 큐 재생 결과가 엔진 상태와 일치한다 (Phase 3)`() {
        val stage16 = stages.first { it.stage == 16 }
        val engine = GameEngine(stage16, seed = 4242L)
        val replay = CueReplay(engine, stage16.moves)

        // 1) 가위: 봉인되지 않은 스택 하나를 정리
        val target = Board.COORDS.first { c -> engine.board[c] != null && !engine.board.isSealed(c) }
        var move = engine.useScissors(target)
        assertTrue(move.accepted)
        for (cue in MoveTimelineBuilder.build(move.events, engine.tray.tiles()).cues) replay.apply(cue)
        assertCellMatches(engine, replay)

        // 2) 타일 한 장 배치
        val slot = (0..2).first { s -> engine.tray.tile(s)?.let { t -> t.isPrism || engine.board.placeableCells(t.color!!).isNotEmpty() } == true }
        val tile = engine.tray.tile(slot)!!
        val coord = if (tile.isPrism) Board.COORDS.first { engine.board.isEmpty(it) } else engine.board.placeableCells(tile.color!!).first()
        move = engine.place(slot, coord, tile.color)
        assertTrue(move.accepted)
        for (cue in MoveTimelineBuilder.build(move.events, engine.tray.tiles()).cues) replay.apply(cue)
        assertCellMatches(engine, replay)

        // 3) 새로고침: 트레이 3장이 새 타일로 바뀐다
        val cfg2 = stage16.copy() // 같은 설정에서 새 엔진에 새로고침 1개를 더해 확인
        val engine2 = GameEngine(cfg2, seed = 99L, initialRefreshes = 1)
        val replay2 = CueReplay(engine2, cfg2.moves)
        move = engine2.useRefresh()
        assertTrue(move.accepted)
        for (cue in MoveTimelineBuilder.build(move.events, engine2.tray.tiles()).cues) replay2.apply(cue)
        assertCellMatches(engine2, replay2)
        assertEquals(engine2.tray.colors(), replay2.tray)
        assertEquals(0, engine2.movesUsed)
    }

    private fun assertCellMatches(engine: GameEngine, replay: CueReplay) {
        for (i in Board.COORDS.indices) {
            val want = engine.board[Board.COORDS[i]]
            val got = replay.cells[i]
            if (want == null) assertEquals("cell $i", null, got)
            else {
                assertEquals("cell $i color", want.color, got?.color)
                assertEquals("cell $i count", want.count, got?.count)
            }
        }
        assertEquals("moves", engine.movesRemaining, replay.movesRemaining)
    }

    /**
     * GameSession.applyCue 와 같은 규칙으로 큐를 화면 상태에 적용하는 테스트용 재생기.
     * 큐 스트림만으로 엔진의 최종 보드·트레이·점수·목표 진행도를 정확히 재구성할 수 있는지 검증한다.
     */
    private class CueReplay(engine: GameEngine, cfgMoves: Int) {
        val cells: MutableList<CellView?> = engine.board.cells().map {
            it.stack?.let { s -> CellView(s.color, s.count) }
        }.toMutableList()
        val tray: MutableList<TileColor?> = engine.tray.colors().toMutableList()
        val seals: MutableList<Int> = (0 until Board.SIZE).map { engine.board.sealAt(it) }.toMutableList()
        var sealsBroken = 0
        var specialActivations = 0
        val colorExplosions = HashMap<TileColor, Int>()
        val pops = HashSet<Int>()
        var movesRemaining = cfgMoves
        var score = 0
        var totalExplosions = 0
        var chainBursts = 0
        var maxChain = 0
        var cleared: com.glassterra.core.StageCleared? = null
        var failed: com.glassterra.core.StageFailed? = null

        fun apply(cue: Cue) {
            when (cue) {
                is Cue.PlaceStart -> {
                    val idx = Board.INDEX[cue.coord] ?: return
                    cells[idx] = CellView(cue.color, cue.newCount)
                    pops += idx
                    if (cue.slot in 0..2) tray[cue.slot] = null
                    movesRemaining--
                }

                is Cue.Refill -> {
                    if (cue.slot in 0..2) tray[cue.slot] = cue.color
                }

                is Cue.ExplodeStart -> {
                    val idx = Board.INDEX[cue.coord] ?: return
                    cells[idx] = if (cue.remaining > 0) CellView(cue.color, cue.remaining) else null
                    score += cue.order * 100
                    totalExplosions++
                    colorExplosions[cue.color] = (colorExplosions[cue.color] ?: 0) + 1
                    if (cue.order > maxChain) maxChain = cue.order
                }

                is Cue.RippleStart -> Unit

                is Cue.RippleArrive -> {
                    val idx = Board.INDEX[cue.to] ?: return
                    cells[idx] = CellView(cue.color, cue.newCount)
                    pops += idx
                }

                is Cue.SpecialActivated -> specialActivations++

                is Cue.SealCrack -> {
                    val idx = Board.INDEX[cue.coord] ?: return
                    seals[idx] = cue.remainingHp
                }

                is Cue.SealBreak -> {
                    val idx = Board.INDEX[cue.coord] ?: return
                    sealsBroken++
                    seals[idx] = 0
                }

                is Cue.ScissorsRemove -> {
                    val idx = Board.INDEX[cue.coord] ?: return
                    cells[idx] = null
                }

                is Cue.RefreshTray -> {
                    for (s in 0..2) tray[s] = cue.tiles.getOrNull(s)?.color
                }

                is Cue.ChainStart -> chainBursts++

                is Cue.Clear -> {
                    cleared = cue.result
                    score = cue.result.finalScore
                    movesRemaining = cue.result.movesRemaining
                }

                is Cue.Fail -> failed = cue.result
            }
        }
    }

    @Test
    fun `큐를 재생하면 엔진의 최종 보드·트레이·점수·목표 진행도와 항상 일치한다`() {
        // 스테이지 1~10 × 여러 시드: 간단한 휴리스틱으로 끝까지 친 뒤, 매 수마다 타임라인을 재생해 대조한다.
        for (stageIdx in stages.indices) {
            val cfg = stages[stageIdx]
            for (seed in 1L..4L) {
                val engine = GameEngine(cfg, seed * 7919L + stageIdx)
                val replay = CueReplay(engine, cfg.moves)
                var lastMove: MoveResult? = null
                var guard = 0
                while (engine.state != GameState.CLEARED && engine.state != GameState.FAILED && guard++ < cfg.moves + 2) {
                    // 여러 후보를 훑어 "같은 색 스택에 합치기 · 9에 놓기"를 우선하는 간단한 휴리스틱
                    var bestSlot = -1
                    var bestCoord: HexCoord? = null
                    var bestEst = Int.MIN_VALUE
                    for (slot in 0..2) {
                        val c = engine.tray[slot] ?: continue
                        for (coord in engine.board.placeableCells(c)) {
                            val st = engine.board[coord]
                            var est = 0
                            if (st != null && st.color == c) {
                                est = 10 + st.count
                                if (st.count == 9) est += 100
                            }
                            if (est > bestEst) {
                                bestEst = est
                                bestSlot = slot
                                bestCoord = coord
                            }
                        }
                    }
                    val target = bestCoord ?: break
                    lastMove = engine.place(bestSlot, target)
                    val tl = MoveTimelineBuilder.build(lastMove.events, engine.tray.tiles())
                    for (cue in tl.cues) replay.apply(cue)

                    // ---- 매 수마다 화면 상태 == 엔진 상태 ----
                    for (i in Board.COORDS.indices) {
                        val want = engine.board[Board.COORDS[i]]
                        val got = replay.cells[i]
                        if (want == null) {
                            assertEquals("stage ${cfg.stage} seed $seed cell $i", null, got)
                        } else {
                            assertEquals("stage ${cfg.stage} seed $seed cell $i color", want.color, got?.color)
                            assertEquals("stage ${cfg.stage} seed $seed cell $i count", want.count, got?.count)
                        }
                    }
                    assertEquals("tray", engine.tray.colors(), replay.tray)
                    for (i in Board.COORDS.indices) {
                        assertEquals("stage ${cfg.stage} seed $seed seal $i", engine.board.sealAt(i), replay.seals[i])
                    }
                    assertEquals("sealsBroken", engine.sealsBroken, replay.sealsBroken)
                    assertEquals("moves", engine.movesRemaining, replay.movesRemaining)
                    assertEquals("score", engine.finalScore ?: engine.score, replay.score)
                    assertEquals("totalExplosions", engine.totalExplosions, replay.totalExplosions)
                    assertEquals("maxChain", engine.maxChain, replay.maxChain)
                    assertEquals("chainBursts", engine.chainBursts, replay.chainBursts)
                    assertEquals(
                        "colorExplosions",
                        engine.colorExplosions(),
                        TileColor.entries.associateWith { replay.colorExplosions[it] ?: 0 },
                    )
                }
                if (engine.state == GameState.CLEARED) {
                    assertNotNull("clear cue", replay.cleared)
                    assertEquals(engine.finalScore, replay.cleared?.finalScore)
                    assertEquals(engine.stars, replay.cleared?.stars)
                    assertEquals(engine.dropletsAwarded, replay.cleared?.droplets)
                    assertEquals(engine.seedsAwarded, replay.cleared?.seeds)
                } else if (engine.state == GameState.FAILED) {
                    assertNotNull("fail cue", replay.failed)
                    assertEquals(engine.failReason, replay.failed?.reason)
                }
                assertNotNull(lastMove)
            }
        }
    }
}
