package com.glassterra.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BurstResolverTest {

    private fun boardWith(vararg tiles: InitialTile): Board = Board.of(tiles.toList())

    @Test
    fun `9개에 1개를 더하면 10개가 되어 폭발하고 칸이 비며 초과분이 없다`() {
        val board = boardWith(InitialTile(0, 0, TileColor.CORAL, 9)).withTile(HexCoord(0, 0), TileColor.CORAL)!!
        assertEquals(10, board.countAt(HexCoord(0, 0)))

        val burst = BurstResolver.resolve(board, Board.INDEX.getValue(HexCoord(0, 0)))

        assertEquals(1, burst.explosionCount)
        assertFalse(burst.isChain)
        val explode = burst.steps.filterIsInstance<BurstResolver.Step.Explode>().single()
        assertEquals(HexCoord(0, 0), explode.coord)
        assertEquals(TileColor.CORAL, explode.color)
        assertEquals(10, explode.removed)
        assertEquals(0, explode.remaining)
        assertEquals(1, explode.orderInBurst)
        assertNull(board[HexCoord(0, 0)])
        assertTrue(board.isEmpty(HexCoord(0, 0)))
    }

    @Test
    fun `초과분 보존 - 9개 더하기 3개는 10개를 없애고 2개가 남는다`() {
        // 9개 스택에 3개를 한 번에 더한 상태(다중 수량 타일·특수 효과 대비 예외 규칙, v2.6 §6)
        val board = boardWith(InitialTile(0, 0, TileColor.CORAL, 9)).withTile(HexCoord(0, 0), TileColor.CORAL, 3)!!
        assertEquals(12, board.countAt(HexCoord(0, 0)))

        val burst = BurstResolver.resolve(board, Board.INDEX.getValue(HexCoord(0, 0)))

        assertEquals(1, burst.explosionCount)
        val explode = burst.steps.filterIsInstance<BurstResolver.Step.Explode>().single()
        assertEquals(10, explode.removed)
        assertEquals(2, explode.remaining)
        assertEquals(TileStack(TileColor.CORAL, 2), board[HexCoord(0, 0)])
    }

    @Test
    fun `20개는 10개씩 두 차례 폭발한다`() {
        val board = boardWith(InitialTile(0, 0, TileColor.GOLD, 9)).withTile(HexCoord(0, 0), TileColor.GOLD, 11)!!
        assertEquals(20, board.countAt(HexCoord(0, 0)))

        val burst = BurstResolver.resolve(board, Board.INDEX.getValue(HexCoord(0, 0)))

        assertEquals(2, burst.explosionCount)
        assertTrue(burst.isChain)
        val explodes = burst.steps.filterIsInstance<BurstResolver.Step.Explode>()
        assertEquals(listOf(1, 2), explodes.map { it.orderInBurst })
        assertEquals(listOf(10, 0), explodes.map { it.remaining })
        assertNull(board[HexCoord(0, 0)])
    }

    @Test
    fun `21개는 두 차례 폭발하고 1개가 남는다`() {
        val board = boardWith(InitialTile(0, 0, TileColor.GOLD, 9)).withTile(HexCoord(0, 0), TileColor.GOLD, 12)!!
        assertEquals(21, board.countAt(HexCoord(0, 0)))

        val burst = BurstResolver.resolve(board, Board.INDEX.getValue(HexCoord(0, 0)))

        assertEquals(2, burst.explosionCount)
        assertEquals(TileStack(TileColor.GOLD, 1), board[HexCoord(0, 0)])
    }

    @Test
    fun `10개 미만이면 아무 일도 일어나지 않는다`() {
        val board = boardWith(InitialTile(0, 0, TileColor.CORAL, 9))
        val burst = BurstResolver.resolve(board, Board.INDEX.getValue(HexCoord(0, 0)))
        assertEquals(0, burst.explosionCount)
        assertTrue(burst.steps.isEmpty())
        assertEquals(9, board.countAt(HexCoord(0, 0)))
    }

    @Test
    fun `파문 - 폭발한 칸과 육각 인접한 같은 색 스택에만 1개가 더해진다`() {
        // (0,0) 산호 10, 인접 (-1,0) 산호 3, 인접 (1,0) 민트 9, 멀리 (-3,0) 산호 3
        val board = boardWith(
            InitialTile(0, 0, TileColor.CORAL, 9),
            InitialTile(-1, 0, TileColor.CORAL, 3),
            InitialTile(1, 0, TileColor.MINT, 9),
            InitialTile(-3, 0, TileColor.CORAL, 3),
        ).withTile(HexCoord(0, 0), TileColor.CORAL)!!

        val burst = BurstResolver.resolve(board, Board.INDEX.getValue(HexCoord(0, 0)))

        assertEquals(1, burst.explosionCount)
        // 인접 같은 색 산호만 +1 (3 → 4). 민트는 같은 수량 9여도 색이 달라 그대로. 먼 산호도 그대로.
        assertEquals(TileStack(TileColor.CORAL, 4), board[HexCoord(-1, 0)])
        assertEquals(TileStack(TileColor.MINT, 9), board[HexCoord(1, 0)])
        assertEquals(TileStack(TileColor.CORAL, 3), board[HexCoord(-3, 0)])
        val ripple = burst.steps.filterIsInstance<BurstResolver.Step.Increase>().single()
        assertEquals(HexCoord(-1, 0), ripple.coord)
        assertEquals(4, ripple.newCount)
        assertEquals(1, ripple.amount)
        assertEquals(HexCoord(0, 0), ripple.fromExplosion)
        assertEquals(HexCoord(0, 0), burst.steps.filterIsInstance<BurstResolver.Step.Explode>().single().coord)
    }

    @Test
    fun `2연쇄 - 9개 이웃이 파문으로 10개가 되어 이어서 폭발한다`() {
        // (0,0) 산호 9 → +1 폭발, 이웃 (1,0) 산호 9 → 파문 +1 = 10 → 연쇄 폭발
        val board = boardWith(
            InitialTile(0, 0, TileColor.CORAL, 9),
            InitialTile(1, 0, TileColor.CORAL, 9),
        ).withTile(HexCoord(0, 0), TileColor.CORAL)!!

        val burst = BurstResolver.resolve(board, Board.INDEX.getValue(HexCoord(0, 0)))

        assertEquals(2, burst.explosionCount)
        assertTrue(burst.isChain)
        val explodes = burst.steps.filterIsInstance<BurstResolver.Step.Explode>()
        assertEquals(listOf(HexCoord(0, 0), HexCoord(1, 0)), explodes.map { it.coord })
        assertEquals(listOf(1, 2), explodes.map { it.orderInBurst })
        assertNull(board[HexCoord(0, 0)])
        assertNull(board[HexCoord(1, 0)])
        // 단계 순서: 첫 폭발 → 파문(+1, 10개) → 두 번째 폭발
        val kinds = burst.steps.map { it::class.simpleName }
        assertEquals(listOf("Explode", "Increase", "Explode"), kinds)
        val increase = burst.steps.filterIsInstance<BurstResolver.Step.Increase>().single()
        assertEquals(10, increase.newCount)
    }

    @Test
    fun `3연쇄 - 9개 세 칸이 일직선이면 한 번의 배치로 3연쇄 폭발한다`() {
        // (-1,0) — (0,0) — (1,0) 세 칸이 모두 산호 9
        val board = boardWith(
            InitialTile(-1, 0, TileColor.CORAL, 9),
            InitialTile(0, 0, TileColor.CORAL, 9),
            InitialTile(1, 0, TileColor.CORAL, 9),
        ).withTile(HexCoord(-1, 0), TileColor.CORAL)!!

        val burst = BurstResolver.resolve(board, Board.INDEX.getValue(HexCoord(-1, 0)))

        assertEquals(3, burst.explosionCount)
        val explodes = burst.steps.filterIsInstance<BurstResolver.Step.Explode>()
        assertEquals(listOf(HexCoord(-1, 0), HexCoord(0, 0), HexCoord(1, 0)), explodes.map { it.coord })
        assertEquals(listOf(1, 2, 3), explodes.map { it.orderInBurst })
        assertNull(board[HexCoord(-1, 0)])
        assertNull(board[HexCoord(0, 0)])
        assertNull(board[HexCoord(1, 0)])
        // 폭발할 때마다 같은 색 인접 칸에 파문이 남는다(연쇄를 이어 준 파문 2회 + 폭발 직후 빈 칸으로 향하는 파문은 없음)
        assertEquals(2, burst.steps.filterIsInstance<BurstResolver.Step.Increase>().size)
    }

    @Test
    fun `3연쇄 - 9개 사이의 8개를 채우면(중앙 8→9 후 폭발) 3연쇄가 된다`() {
        // (-1,0)=9, (0,0)=8, (1,0)=9 에서 중앙을 9로 올린 뒤, 왼쪽을 폭발시킨다.
        val board0 = boardWith(
            InitialTile(-1, 0, TileColor.CORAL, 9),
            InitialTile(0, 0, TileColor.CORAL, 8),
            InitialTile(1, 0, TileColor.CORAL, 9),
        )
        val prepared = board0.withTile(HexCoord(0, 0), TileColor.CORAL)!!
        assertEquals(9, prepared.countAt(HexCoord(0, 0)))
        // 준비 단계에서는 폭발이 없다
        assertEquals(0, BurstResolver.resolve(prepared.copy(), Board.INDEX.getValue(HexCoord(0, 0))).explosionCount)

        val board = prepared.withTile(HexCoord(-1, 0), TileColor.CORAL)!!
        val burst = BurstResolver.resolve(board, Board.INDEX.getValue(HexCoord(-1, 0)))

        assertEquals(3, burst.explosionCount)
        assertEquals(listOf(HexCoord(-1, 0), HexCoord(0, 0), HexCoord(1, 0)),
            burst.steps.filterIsInstance<BurstResolver.Step.Explode>().map { it.coord })
        assertTrue(board.emptyCount() == 30)
    }

    @Test
    fun `연쇄는 폭발한 칸이 비므로 제자리로 되돌아와도 끝나고, 두 갈래 파문이 겹치면 초과분이 남는다`() {
        // 삼각형 (0,0), (1,0), (0,1) 이 모두 산호 9.
        // (0,0) 폭발 → (1,0)·(0,1) 모두 10 대기 → (1,0) 폭발 → (0,1)은 11(파문) → 폭발 후 1개 잔류.
        val board = boardWith(
            InitialTile(0, 0, TileColor.CORAL, 9),
            InitialTile(1, 0, TileColor.CORAL, 9),
            InitialTile(0, 1, TileColor.CORAL, 9),
        ).withTile(HexCoord(0, 0), TileColor.CORAL)!!

        val burst = BurstResolver.resolve(board, Board.INDEX.getValue(HexCoord(0, 0)))

        assertEquals(3, burst.explosionCount)
        assertNull(board[HexCoord(0, 0)])
        assertNull(board[HexCoord(1, 0)])
        assertEquals(TileStack(TileColor.CORAL, 1), board[HexCoord(0, 1)])
        assertEquals(2, burst.steps.filterIsInstance<BurstResolver.Step.Increase>().count { it.coord == HexCoord(0, 1) })
        val last = burst.steps.filterIsInstance<BurstResolver.Step.Explode>().last()
        assertEquals(1, last.remaining)
    }

    @Test
    fun `폭발이 연쇄로 다른 색 스택을 건드리지 않는다`() {
        val board = boardWith(
            InitialTile(0, 0, TileColor.CORAL, 9),
            InitialTile(1, 0, TileColor.MINT, 9),
        ).withTile(HexCoord(0, 0), TileColor.CORAL)!!
        val burst = BurstResolver.resolve(board, Board.INDEX.getValue(HexCoord(0, 0)))
        assertEquals(1, burst.explosionCount)
        assertEquals(TileStack(TileColor.MINT, 9), board[HexCoord(1, 0)])
        assertTrue(burst.colorExplosionCounts.keys == setOf(TileColor.CORAL))
    }
}
