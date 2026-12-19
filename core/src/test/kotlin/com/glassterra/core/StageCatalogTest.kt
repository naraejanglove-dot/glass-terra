package com.glassterra.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StageCatalogTest {

    @Test
    fun `stages json 은 스테이지 1~10 을 순서대로 담는다`() {
        val stages = StageCatalog.loadDefault()
        assertEquals(10, stages.size)
        assertEquals((1..10).toList(), stages.map { it.stage })
        assertEquals(
            listOf(
                "첫 번째 정원", "같은 색의 힘", "세 가지 선택", "공간을 생각하자", "첫 번째 연쇄",
                "새로운 목표", "선택과 판단", "연쇄를 노려라", "정원의 시험", "첫 번째 온실의 시작",
            ),
            stages.map { it.title },
        )
    }

    @Test
    fun `모든 스테이지는 이동 수, 초기 타일, 트레이, 목표, 별 기준이 유효하다`() {
        for (s in StageCatalog.loadDefault()) {
            assertTrue("스테이지 ${s.stage}: moves", s.moves > 0)
            assertTrue("스테이지 ${s.stage}: 트레이 3칸", s.initialTray?.size == Rules.TRAY_SIZE)
            assertTrue("스테이지 ${s.stage}: 초기 타일 1개 이상", s.initialTiles.isNotEmpty())
            assertTrue("스테이지 ${s.stage}: 초기 타일 수량 1~9", s.initialTiles.all { it.count in 1..9 })
            val board = s.createBoard()
            assertEquals(30, board.emptyCount() + s.initialTiles.size)
            assertTrue("스테이지 ${s.stage}: 목표 존재", s.goals.isNotEmpty())
            assertTrue("스테이지 ${s.stage}: star2 <= star3", s.star2Score <= s.star3Score)
            assertTrue("스테이지 ${s.stage}: 기본 물방울", s.dropletsClear > 0)
            assertTrue("스테이지 ${s.stage}: 한 줄 힌트", s.hint.isNotBlank())
            // 목표 수치는 이동 수 안에서 달성 가능한 범위여야 한다.
            for (g in s.goals) {
                if (g.type != GoalType.MAX_CHAIN) assertTrue(g.target <= s.moves)
            }
        }
    }

    @Test
    fun `스테이지별 목표 유형과 마일스톤 보상이 설계와 같다`() {
        val stages = StageCatalog.loadDefault().associateBy { it.stage }
        assertEquals(listOf(GoalType.TOTAL_EXPLOSIONS), stages.getValue(1).goals.map { it.type })
        assertEquals(listOf(GoalType.TOTAL_EXPLOSIONS), stages.getValue(2).goals.map { it.type })
        assertEquals(listOf(GoalType.TOTAL_EXPLOSIONS), stages.getValue(3).goals.map { it.type })
        assertEquals(listOf(GoalType.TOTAL_EXPLOSIONS), stages.getValue(4).goals.map { it.type })
        assertEquals(setOf(GoalType.TOTAL_EXPLOSIONS, GoalType.CHAIN_BURSTS), stages.getValue(5).goals.map { it.type }.toSet())
        assertEquals(setOf(GoalType.COLOR_EXPLOSIONS, GoalType.TOTAL_EXPLOSIONS), stages.getValue(6).goals.map { it.type }.toSet())
        assertEquals(TileColor.BLUE, stages.getValue(6).goals.first { it.type == GoalType.COLOR_EXPLOSIONS }.color)
        assertEquals(
            setOf(TileColor.CORAL, TileColor.MINT),
            stages.getValue(7).goals.filter { it.type == GoalType.COLOR_EXPLOSIONS }.map { it.color }.toSet(),
        )
        assertEquals(setOf(GoalType.MAX_CHAIN, GoalType.TOTAL_EXPLOSIONS), stages.getValue(8).goals.map { it.type }.toSet())
        assertEquals(3, stages.getValue(8).goals.first { it.type == GoalType.MAX_CHAIN }.target)
        assertEquals(
            setOf(GoalType.COLOR_EXPLOSIONS, GoalType.CHAIN_BURSTS, GoalType.TOTAL_EXPLOSIONS),
            stages.getValue(9).goals.map { it.type }.toSet(),
        )
        assertEquals(
            setOf(GoalType.COLOR_EXPLOSIONS, GoalType.MAX_CHAIN, GoalType.TOTAL_EXPLOSIONS),
            stages.getValue(10).goals.map { it.type }.toSet(),
        )
        // 마일스톤(5·10)만 최초 클리어 씨앗 1개
        assertEquals(1, stages.getValue(5).seedFirstClear)
        assertEquals(1, stages.getValue(10).seedFirstClear)
        for (i in 1..10) if (i != 5 && i != 10) assertEquals(0, stages.getValue(i).seedFirstClear)
    }

    @Test
    fun `연쇄를 배우는 스테이지는 연쇄 준비 배치를 초기 보드에 갖고 있다`() {
        val stages = StageCatalog.loadDefault().associateBy { it.stage }
        // 스테이지 5: 폭발하면 바로 파문이 이어지는 같은 색 9 세 칸
        val s5 = stages.getValue(5).createBoard()
        assertEquals(TileColor.CORAL, s5[HexCoord(-1, 0)]?.color)
        assertEquals(9, s5.countAt(HexCoord(-1, 0)))
        assertEquals(TileColor.CORAL, s5[HexCoord(0, 0)]?.color)
        assertEquals(9, s5.countAt(HexCoord(0, 0)))
        assertEquals(TileColor.CORAL, s5[HexCoord(1, 0)]?.color)
        assertEquals(9, s5.countAt(HexCoord(1, 0)))

        // 스테이지 8: 9-8-9 배치(가운데를 채우면 3연쇄)
        val s8 = stages.getValue(8).createBoard()
        assertEquals(9, s8.countAt(HexCoord(-1, 0)))
        assertEquals(8, s8.countAt(HexCoord(0, 0)))
        assertEquals(9, s8.countAt(HexCoord(1, 0)))
        assertEquals(9, s8.countAt(HexCoord(-1, 1)))
        assertEquals(8, s8.countAt(HexCoord(0, 1)))
        assertEquals(9, s8.countAt(HexCoord(1, 1)))
    }

    @Test
    fun `직렬화 후 다시 읽어도 같은 설정이다`() {
        val stages = StageCatalog.loadDefault()
        val json = StageCatalog.toJson(stages)
        val parsed = StageCatalog.parse(json)
        assertEquals(stages, parsed)
        assertNotNull(StageCatalog.parse(json))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `유효하지 않은 스테이지 구성은 거부한다 - 스테이지 번호 중복`() {
        val stages = StageCatalog.loadDefault()
        StageCatalog.validate(stages.dropLast(1) + stages.last().copy(stage = 9))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `유효하지 않은 스테이지 구성은 거부한다 - 목표가 이동 수보다 큼`() {
        val stages = StageCatalog.loadDefault()
        val broken = stages.mapIndexed { i, s ->
            if (i == 0) s.copy(goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, s.moves + 1))) else s
        }
        StageCatalog.validate(broken)
    }
}
