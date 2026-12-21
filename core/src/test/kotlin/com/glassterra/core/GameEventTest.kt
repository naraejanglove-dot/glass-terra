package com.glassterra.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEventTest {

    @Test
    fun `v2_9 이벤트 14종 + Phase 3 부스터 이벤트가 모두 모델에 있다`() {
        val names = GameEventType.entries.map { it.name }
        assertEquals(
            listOf(
                "TILE_SELECTED", "TILE_PLACED", "STACK_INCREASED", "STACK_EXPLODED", "CHAIN_EXPLODED",
                "SPECIAL_TILE_ACTIVATED", "OBSTACLE_DAMAGED", "OBSTACLE_REMOVED", "REWARD_COLLECTED",
                "PLANT_GROWN", "PLANT_BLOOMED", "GREENHOUSE_RESTORED", "STAGE_CLEARED", "STAGE_FAILED",
                "BOOSTER_USED",
            ),
            names,
        )
        assertEquals(15, names.size)
    }

    @Test
    fun `모든 이벤트 구현이 자신의 type 과 연출 강도를 갖는다`() {
        val events: List<GameEvent> = listOf(
            TileSelected(0, TileColor.CORAL, 30),
            TilePlaced(0, TileColor.CORAL, HexCoord(0, 0)),
            StackIncreased(HexCoord(0, 0), TileColor.CORAL, 5, 1, IncreaseSource.PLACEMENT),
            StackExploded(HexCoord(0, 0), TileColor.CORAL, 10, 0, 1, 1),
            StackExploded(HexCoord(1, 0), TileColor.CORAL, 10, 0, 2, 2),
            ChainExploded(2, listOf(HexCoord(0, 0), HexCoord(1, 0)), 300, 1),
            SpecialTileActivated(HexCoord(0, 0), "PRISM"),
            ObstacleDamaged(HexCoord(0, 0), 1),
            ObstacleRemoved(HexCoord(0, 0)),
            RewardCollected(10, 0, true),
            PlantGrown("sprout", 2),
            PlantBloomed("sprout"),
            GreenhouseRestored(1, 8),
            StageCleared(1, 500, 300, 3, 5, 2, 1, 1, 0, 25, 0),
            StageFailed(1, FailReason.MOVES_EXHAUSTED, 10, emptyList()),
            BoosterUsed(BoosterKind.SCISSORS, HexCoord(0, 0), TileColor.CORAL, 4),
        )
        val types = events.map { it.type }.toSet()
        assertEquals(GameEventType.entries.toSet(), types)

        // v2.9 §2 강도 체계
        assertEquals(EventLevel.BASIC, TileSelected(0, TileColor.CORAL, 30).level)
        assertEquals(EventLevel.BASIC, TilePlaced(0, TileColor.CORAL, HexCoord(0, 0)).level)
        assertEquals(EventLevel.SUCCESS, StackIncreased(HexCoord(0, 0), TileColor.CORAL, 5, 1, IncreaseSource.PLACEMENT).level)
        assertEquals(EventLevel.SUCCESS, StackExploded(HexCoord(0, 0), TileColor.CORAL, 10, 0, 1, 1).level)
        assertEquals(EventLevel.SPECIAL, StackExploded(HexCoord(0, 0), TileColor.CORAL, 10, 0, 2, 2).level)
        assertEquals(EventLevel.SPECIAL, ChainExploded(2, emptyList(), 300, 1).level)
        assertEquals(EventLevel.SUCCESS, RewardCollected(10, 0, true).level)
        assertEquals(EventLevel.SPECIAL, BoosterUsed(BoosterKind.REFRESH).level)
        assertEquals(EventLevel.MAJOR, StageCleared(1, 500, 300, 3, 5, 2, 1, 1, 0, 25, 0).level)
        assertEquals(EventLevel.MAJOR, StageFailed(1, FailReason.MOVES_EXHAUSTED, 10, emptyList()).level)
    }

    @Test
    fun `규칙 v1 게임에서 발생하는 이벤트는 P0 이벤트 8종 안에 있다`() {
        // R1 재설계 후 5·6번은 봉인 이벤트가 나므로, 기본 규칙만 쓰는 3번(연쇄 입문)으로 검증한다.
        val engine = GameEngine(
            StageCatalog.loadDefault().first { it.stage == 3 },
            seed = 2026L,
        )
        val seen = LinkedHashSet<GameEventType>()
        var guard = 0
        while (engine.state != GameState.CLEARED && engine.state != GameState.FAILED && guard++ < 30) {
            val choice = HeuristicPlayer().chooseMove(engine) ?: break
            engine.select(choice.slot)?.let { seen += it.type }
            val result = engine.place(choice.coord)
            seen += result.events.map { it.type }
        }
        assertEquals(GameState.CLEARED, engine.state)
        val p0 = setOf(
            GameEventType.TILE_SELECTED, GameEventType.TILE_PLACED, GameEventType.STACK_INCREASED,
            GameEventType.STACK_EXPLODED, GameEventType.CHAIN_EXPLODED, GameEventType.REWARD_COLLECTED,
            GameEventType.STAGE_CLEARED, GameEventType.STAGE_FAILED,
        )
        assertTrue("발생 이벤트가 모두 P0 범위 안이어야 한다: $seen", p0.containsAll(seen))
        assertTrue(seen.containsAll(setOf(
            GameEventType.TILE_SELECTED, GameEventType.TILE_PLACED, GameEventType.STACK_INCREASED,
            GameEventType.STACK_EXPLODED, GameEventType.CHAIN_EXPLODED, GameEventType.REWARD_COLLECTED,
            GameEventType.STAGE_CLEARED,
        )))
    }

    @Test
    fun `목표 진행 표시 형식`() {
        val goal = Goal(GoalType.TOTAL_EXPLOSIONS, 7)
        assertEquals("3/7", GoalProgress(goal, 3).display)
        assertTrue(GoalProgress(goal, 7).achieved)
    }
}
