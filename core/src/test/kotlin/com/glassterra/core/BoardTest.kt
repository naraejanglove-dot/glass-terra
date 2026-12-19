package com.glassterra.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardTest {

    @Test
    fun `보드는 30칸이며 행별 칸 수는 3 4 5 6 5 4 3 이다`() {
        assertEquals(30, Board.SIZE)
        assertEquals(30, Board.COORDS.size)
        assertEquals(30, Board.COORDS.toSet().size)
        val rowSizes = (-3..3).map { r -> Board.COORDS.count { it.r == r } }
        assertEquals(listOf(3, 4, 5, 6, 5, 4, 3), rowSizes)
        assertEquals(Rules.ROW_SIZES, rowSizes)
    }

    @Test
    fun `행별 axial q 범위가 규칙 공식과 같다`() {
        for (r in -3..3) {
            val qs = Board.COORDS.filter { it.r == r }.map { it.q }
            assertEquals((qs.first()..qs.last()).toList(), qs)
            assertEquals(maxOf(-3, -3 - r), qs.first())
            assertEquals(2 - maxOf(0, r), qs.last())
        }
    }

    @Test
    fun `보드는 픽셀 기준 좌우 대칭과 180도 회전 대칭이다`() {
        for (c in Board.COORDS) {
            // 좌우 거울: x = q + r/2 → x' = -1 - x  ⇒  q' = -1 - q - r
            val mirror = HexCoord(-1 - c.q - c.r, c.r)
            assertTrue("거울 좌표 $mirror 가 보드에 있어야 한다", mirror in Board.INDEX)
            // 180도 회전: 중심 (-0.5, 0) 기준  (q, r) → (-1 - q, -r)
            val rotated = HexCoord(-1 - c.q, -c.r)
            assertTrue("회전 좌표 $rotated 가 보드에 있어야 한다", rotated in Board.INDEX)
        }
    }

    @Test
    fun `육각 인접 6방향은 서로 대칭이고 보드 안으로 제한된다`() {
        for (c in Board.COORDS) {
            val n = Board.neighbors(c)
            assertTrue("이웃은 최대 6개", n.size in 1..6)
            assertFalse("자기 자신은 이웃이 아니다", c in n)
            for (x in n) {
                assertTrue("이웃은 보드 안", x in Board.INDEX)
                assertTrue("인접 관계는 대칭", c in Board.neighbors(x))
            }
        }
        // 가운데 칸 (0,0) 은 6방향 모두 이웃이다.
        assertEquals(
            listOf(
                HexCoord(1, -1), HexCoord(0, -1), HexCoord(-1, 0),
                HexCoord(-1, 1), HexCoord(0, 1), HexCoord(1, 0),
            ).sortedWith(HexCoord.ROW_MAJOR_ORDER),
            Board.neighbors(HexCoord(0, 0)),
        )
    }

    @Test
    fun `보드 생성 - 초기 타일 프리필과 빈 보드`() {
        val empty = Board.empty()
        assertEquals(30, empty.emptyCount())
        assertNull(empty[HexCoord(0, 0)])
        assertFalse(empty.isFull())

        val board = Board.of(
            listOf(
                InitialTile(0, 0, TileColor.CORAL, 7),
                InitialTile(1, 0, TileColor.MINT, 3),
            ),
        )
        assertEquals(28, board.emptyCount())
        assertEquals(TileStack(TileColor.CORAL, 7), board[HexCoord(0, 0)])
        assertEquals(TileStack(TileColor.MINT, 3), board[HexCoord(1, 0)])
        assertEquals(setOf(TileColor.CORAL, TileColor.MINT), board.presentColors())
        assertEquals(7, board.countAt(HexCoord(0, 0)))
        assertEquals(0, board.countAt(HexCoord(1, 1)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `초기 타일 좌표가 보드 밖이면 거부한다`() {
        Board.of(listOf(InitialTile(10, 10, TileColor.CORAL, 1)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `초기 타일 수량이 10 이상이면 거부한다`() {
        Board.of(listOf(InitialTile(0, 0, TileColor.CORAL, 10)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `초기 타일 좌표가 중복이면 거부한다`() {
        Board.of(
            listOf(
                InitialTile(0, 0, TileColor.CORAL, 1),
                InitialTile(0, 0, TileColor.MINT, 2),
            ),
        )
    }

    @Test
    fun `배치 가능 칸 - 빈 칸은 아무 색이나, 같은 색 칸은 그 색만`() {
        val board = Board.of(listOf(InitialTile(0, 0, TileColor.CORAL, 4)))
        // 어떤 색이든 빈 칸 29개 + 같은 색 칸에는 놓을 수 있다.
        assertEquals(30, board.placeableCells(TileColor.CORAL).size)
        assertEquals(29, board.placeableCells(TileColor.MINT).size)
        assertTrue(board.canPlace(TileColor.MINT))
        assertTrue(HexCoord(0, 0) in board.placeableCells(TileColor.CORAL))
        assertFalse(HexCoord(0, 0) in board.placeableCells(TileColor.MINT))

        // 보드가 가득 차면 보드에 있는 색만 놓을 수 있다.
        val full = Board.of(
            Board.COORDS.map { c ->
                InitialTile(c.q, c.r, if (c.r <= 0) TileColor.CORAL else TileColor.MINT, 1)
            },
        )
        assertTrue(full.isFull())
        assertTrue(full.canPlace(TileColor.CORAL))
        assertTrue(full.canPlace(TileColor.MINT))
        assertFalse(full.canPlace(TileColor.BLUE))
        assertFalse(full.canPlace(TileColor.GOLD))
        assertEquals(0, full.placeableCells(TileColor.BLUE).size)
    }

    @Test
    fun `withTile 은 합법 배치만 새 보드로 돌려주고 원본은 바꾸지 않는다`() {
        val board = Board.of(listOf(InitialTile(0, 0, TileColor.CORAL, 4)))
        val placedSame = board.withTile(HexCoord(0, 0), TileColor.CORAL)
        assertNotNull(placedSame)
        assertEquals(5, placedSame!!.countAt(HexCoord(0, 0)))
        assertEquals(4, board.countAt(HexCoord(0, 0))) // 원본 불변

        val placedEmpty = board.withTile(HexCoord(1, 0), TileColor.GOLD)
        assertEquals(TileStack(TileColor.GOLD, 1), placedEmpty!![HexCoord(1, 0)])

        assertNull(board.withTile(HexCoord(0, 0), TileColor.MINT)) // 다른 색
        assertNull(board.withTile(HexCoord(9, 9), TileColor.MINT)) // 보드 밖
    }

    @Test
    fun `보드 밖 좌표는 contains 로 걸러진다`() {
        assertFalse(Board.empty().contains(HexCoord(3, 0)))   // r=0 의 오른쪽 끝은 q=2
        assertFalse(Board.empty().contains(HexCoord(-4, 0)))  // r=0 의 왼쪽 끝은 q=-3
        assertFalse(Board.empty().contains(HexCoord(0, 3)))   // r=3 의 오른쪽 끝은 q=-1
        assertFalse(Board.empty().contains(HexCoord(2, 1)))   // r=1 의 오른쪽 끝은 q=1
        assertFalse(Board.empty().contains(HexCoord(-1, -3))) // r=-3 의 왼쪽 끝은 q=0
        assertTrue(Board.empty().contains(HexCoord(-3, 0)))
        assertTrue(Board.empty().contains(HexCoord(2, 0)))
        assertTrue(Board.empty().contains(HexCoord(0, -3)))
        assertTrue(Board.empty().contains(HexCoord(-1, 3)))
    }
}
