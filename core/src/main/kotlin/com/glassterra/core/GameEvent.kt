package com.glassterra.core

/**
 * v2.9 §14 "주요 이벤트" 14종. 엔진(규칙)과 연출 레이어를 분리하기 위한 공통 이벤트 모델이다.
 *
 * P0(규칙 v1)에서 실제로 발생하는 이벤트: TILE_SELECTED, TILE_PLACED, STACK_INCREASED,
 * STACK_EXPLODED, CHAIN_EXPLODED, REWARD_COLLECTED, STAGE_CLEARED, STAGE_FAILED.
 * 나머지 6종(특수 타일·장애물·식물·온실)은 v2.7~v2.9 확장을 위해 모델만 열어 둔다.
 */
enum class GameEventType {
    TILE_SELECTED,
    TILE_PLACED,
    STACK_INCREASED,
    STACK_EXPLODED,
    CHAIN_EXPLODED,
    SPECIAL_TILE_ACTIVATED,
    OBSTACLE_DAMAGED,
    OBSTACLE_REMOVED,
    REWARD_COLLECTED,
    PLANT_GROWN,
    PLANT_BLOOMED,
    GREENHOUSE_RESTORED,
    STAGE_CLEARED,
    STAGE_FAILED,

    /** Phase 3 확장: 부스터(가위·트레이 새로고침) 사용. */
    BOOSTER_USED,
}

/** v2.9 §2 연출 강도 체계 (Level 1~4). */
enum class EventLevel { BASIC, SUCCESS, SPECIAL, MAJOR }

/** 스택 수량 증가의 원인. */
enum class IncreaseSource { PLACEMENT, RIPPLE }

/** 실패 사유 (규칙 v1 8장). */
enum class FailReason {
    /** 남은 이동 횟수가 0인데 목표 미달. */
    MOVES_EXHAUSTED,

    /** 보드에 빈 칸이 없고 트레이 3개 모두 배치 불가. */
    BOARD_BLOCKED,
}

/** 목표 하나의 진행 상황. */
data class GoalProgress(val goal: Goal, val current: Int) {
    val achieved: Boolean get() = current >= goal.target
    val display: String get() = "$current/${goal.target}"
}

sealed interface GameEvent {
    val type: GameEventType

    /** v2.9 §2 연출 강도. */
    val level: EventLevel
}

/** 타일을 골랐을 때(트레이 슬롯 선택). 프리즘 타일이면 [color] 가 null 이고 [kind] 가 [TileKind.PRISM] 이다. */
data class TileSelected(
    val slot: Int,
    val color: TileColor?,
    /** 지금 이 타일을 놓을 수 있는 칸 수. 0이면 이 타일은 막혀 있다. */
    val placeableCellCount: Int,
    val kind: TileKind = TileKind.BASIC,
) : GameEvent {
    override val type: GameEventType get() = GameEventType.TILE_SELECTED
    override val level: EventLevel get() = EventLevel.BASIC
}

/** 타일을 보드 칸에 배치했을 때. [color] 는 실제로 놓인 색(프리즘의 경우 선택•자동 결정된 색)이다. */
data class TilePlaced(
    val slot: Int,
    val color: TileColor,
    val coord: HexCoord,
    val kind: TileKind = TileKind.BASIC,
) : GameEvent {
    override val type: GameEventType get() = GameEventType.TILE_PLACED
    override val level: EventLevel get() = EventLevel.BASIC
}

/** 스택 수량이 늘었을 때(배치 또는 폭발 파문). */
data class StackIncreased(
    val coord: HexCoord,
    val color: TileColor,
    /** 증가 후 수량. */
    val count: Int,
    val amount: Int,
    val source: IncreaseSource,
    /** 파문이면 근원 폭발 칸, 배치면 null. */
    val fromExplosion: HexCoord? = null,
) : GameEvent {
    override val type: GameEventType get() = GameEventType.STACK_INCREASED
    override val level: EventLevel get() = EventLevel.SUCCESS
}

/** 한 칸이 폭발했을 때. 한 배치에 여러 번 발생할 수 있다. */
data class StackExploded(
    val coord: HexCoord,
    val color: TileColor,
    val removed: Int,
    /** 초과분 보존 후 남은 수량(0이면 빈 칸). */
    val remaining: Int,
    /** 이번 배치의 폭발 묶음 안에서 몇 번째 폭발인지(1부터). */
    val orderInBurst: Int,
    /** 이번 배치의 폭발 묶음 총 폭발 수. */
    val burstSize: Int,
) : GameEvent {
    override val type: GameEventType get() = GameEventType.STACK_EXPLODED
    override val level: EventLevel get() = if (orderInBurst == 1) EventLevel.SUCCESS else EventLevel.SPECIAL
}

/** 한 배치에서 2회 이상 폭발한 연쇄 폭발 묶음의 요약. 묶음이 끝날 때 한 번 발생한다. */
data class ChainExploded(
    val burstSize: Int,
    val coords: List<HexCoord>,
    val scoreGained: Int,
    /** 이번 배치까지 누적된 연쇄 폭발 묶음 수. */
    val chainBurstsSoFar: Int,
) : GameEvent {
    override val type: GameEventType get() = GameEventType.CHAIN_EXPLODED
    override val level: EventLevel get() = EventLevel.SPECIAL
}

/** 특수 타일 발동 (v2.7: 프리즘 = "PRISM", 태양꽃 = "SUNFLOWER"). */
data class SpecialTileActivated(
    val coord: HexCoord,
    val kind: String,
) : GameEvent {
    override val type: GameEventType get() = GameEventType.SPECIAL_TILE_ACTIVATED
    override val level: EventLevel get() = EventLevel.SPECIAL
}

/** 봉인된 유리 등 장애물이 폭발로 손상됐을 때(v2.7). */
data class ObstacleDamaged(
    val coord: HexCoord,
    val remainingHp: Int,
) : GameEvent {
    override val type: GameEventType get() = GameEventType.OBSTACLE_DAMAGED
    override val level: EventLevel get() = EventLevel.SUCCESS
}

/** 장애물 제거 — 봉인 해제(v2.7). */
data class ObstacleRemoved(
    val coord: HexCoord,
) : GameEvent {
    override val type: GameEventType get() = GameEventType.OBSTACLE_REMOVED
    override val level: EventLevel get() = EventLevel.SPECIAL
}

/** 스테이지 클리어 보상 획득. */
data class RewardCollected(
    val droplets: Int,
    val seeds: Int,
    val isFirstClear: Boolean,
    /** 최초 클리어 보상 가위(Phase 3). */
    val scissors: Int = 0,
    /** 최초 클리어 보상 트레이 새로고침(Phase 3). */
    val refreshes: Int = 0,
) : GameEvent {
    override val type: GameEventType get() = GameEventType.REWARD_COLLECTED
    override val level: EventLevel get() = EventLevel.SUCCESS
}

/**
 * 부스터 사용 (Phase 3, v2.7 §3).
 *
 * - 가위: [booster] = "SCISSORS", [coord] 칸의 스택([removedColor] × [removedCount])을 통째로 제거했다.
 * - 트레이 새로고침: [booster] = "REFRESH", 트레이 3칸이 새 타일로 교체됐다.
 */
data class BoosterUsed(
    val booster: BoosterKind,
    val coord: HexCoord? = null,
    val removedColor: TileColor? = null,
    val removedCount: Int = 0,
    val scissorsLeft: Int = 0,
    val refreshesLeft: Int = 0,
) : GameEvent {
    override val type: GameEventType get() = GameEventType.BOOSTER_USED
    override val level: EventLevel get() = EventLevel.SPECIAL
}

/** 식물 성장 (v2.3 확장 — P0 미사용). */
data class PlantGrown(
    val plantId: String,
    val stage: Int,
) : GameEvent {
    override val type: GameEventType get() = GameEventType.PLANT_GROWN
    override val level: EventLevel get() = EventLevel.SPECIAL
}

/** 식물 개화 (v2.3 확장 — P0 미사용). */
data class PlantBloomed(
    val plantId: String,
) : GameEvent {
    override val type: GameEventType get() = GameEventType.PLANT_BLOOMED
    override val level: EventLevel get() = EventLevel.MAJOR
}

/** 온실 복원 단계 달성 (v2.3 확장 — P0 미사용). */
data class GreenhouseRestored(
    val step: Int,
    val progressPoints: Int,
) : GameEvent {
    override val type: GameEventType get() = GameEventType.GREENHOUSE_RESTORED
    override val level: EventLevel get() = EventLevel.MAJOR
}

/** 스테이지 클리어. */
data class StageCleared(
    val stage: Int,
    /** 최종 점수 = 누적 폭발 점수 + 남은 이동 보너스 + 클리어 보너스. */
    val finalScore: Int,
    val explosionScore: Int,
    val stars: Int,
    val movesUsed: Int,
    val movesRemaining: Int,
    val totalExplosions: Int,
    val chainBursts: Int,
    val maxChain: Int,
    val droplets: Int,
    val seeds: Int,
) : GameEvent {
    override val type: GameEventType get() = GameEventType.STAGE_CLEARED
    override val level: EventLevel get() = EventLevel.MAJOR
}

/** 스테이지 실패. */
data class StageFailed(
    val stage: Int,
    val reason: FailReason,
    val movesUsed: Int,
    val goalProgress: List<GoalProgress>,
) : GameEvent {
    override val type: GameEventType get() = GameEventType.STAGE_FAILED
    override val level: EventLevel get() = EventLevel.MAJOR
}
