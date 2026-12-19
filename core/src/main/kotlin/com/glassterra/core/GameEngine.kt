package com.glassterra.core

/** 엔진 상태 (v2.6 §15). */
enum class GameState {
    /** 다음 입력 대기. */
    IDLE,

    /** 트레이에서 타일을 고른 상태(놓을 칸 선택 대기). */
    TILE_SELECTED,

    /** 배치·폭발 처리 중(한 배치가 끝나기 전 새 입력 차단). */
    RESOLVING,

    /** 목표 달성 — 추가 입력 차단. */
    CLEARED,

    /** 실패(이동 소진 또는 보드 막힘) — 추가 입력 차단. */
    FAILED,
}

/** 배치가 거부된 이유. 거부된 배치는 타일을 소모하지 않는다. */
enum class RejectReason {
    /** 이미 클리어·실패했거나 처리 중. */
    STATE_NOT_PLAYABLE,

    /** 고른 타일이 없다. */
    NO_TILE_SELECTED,

    /** 보드 밖 좌표. */
    OUT_OF_BOARD,

    /** 그 칸에는 다른 색 스택이 있다. */
    COLOR_MISMATCH,
}

/** 한 번의 `select`/`place` 호출 결과. */
data class MoveResult(
    val accepted: Boolean,
    val rejection: RejectReason? = null,
    /** 이번 호출로 발생한 이벤트(연출 레이어에 순서대로 전달). */
    val events: List<GameEvent> = emptyList(),
    /** 이번 배치의 폭발 수 (0이면 폭발 없음). */
    val explosionCount: Int = 0,
    val colorExplosionCounts: Map<TileColor, Int> = emptyMap(),
    /** 이번 배치의 폭발 묶음에서 얻은 점수. */
    val scoreGained: Int = 0,
    /** 호출 직후 엔진 상태. */
    val state: GameState,
) {
    val isChain: Boolean get() = explosionCount >= 2
}

/**
 * GLASS TERRA 규칙 v1 순수 Kotlin 게임 엔진 (Android 의존 0).
 *
 * 한 번의 배치 처리 순서(v2.6 §5·§11, 규칙 v1 9장):
 * 1. 선택한 타일 확인 → 칸이 합법인지 확인(불가하면 타일 미소모)
 * 2. 칸에 수량 +1 (빈 칸이면 타일 색으로 새 스택)
 * 3. 폭발·파문 연쇄 처리(10 이상이면 자동 폭발, 10 제거·초과분 보존, 파문 +1)
 * 4. 사용한 트레이 슬롯 즉시 보충
 * 5. 클리어 확인 → 미달이면 실패 확인(이동 소진 → 보드 막힘) → 아니면 다음 입력 대기
 *
 * @param config 스테이지 설정
 * @param seed 타일 생성 시드 (같은 시드 → 같은 타일 순서)
 * @param firstClear 이 스테이지의 최초 클리어인가 (물방울·씨앗 보상에 반영)
 */
class GameEngine(
    val config: StageConfig,
    val seed: Long,
    val firstClear: Boolean = true,
) {
    private val generator = TileGenerator(seed)

    var board: Board = config.createBoard()
        private set

    val tray: Tray

    var state: GameState = GameState.IDLE
        private set

    /** 현재 선택된 트레이 슬롯. 없으면 -1. */
    var selectedSlot: Int = -1
        private set

    var movesUsed: Int = 0
        private set

    val movesRemaining: Int get() = (config.moves - movesUsed).coerceAtLeast(0)

    /** 진행 중 누적된 폭발 점수(클리어 보너스 제외). */
    var score: Int = 0
        private set

    var totalExplosions: Int = 0
        private set

    var chainBursts: Int = 0
        private set

    /** 한 배치에서 가장 길게 이어진 폭발 수. */
    var maxChain: Int = 0
        private set

    private val colorExplosionMap = IntArray(TileColor.entries.size)

    /** 최종 점수(클리어 전에는 null). */
    var finalScore: Int? = null
        private set

    /** 별 등급 0~3 (클리어 전에는 0). */
    var stars: Int = 0
        private set

    var dropletsAwarded: Int = 0
        private set

    var seedsAwarded: Int = 0
        private set

    var failReason: FailReason? = null
        private set

    init {
        require(config.initialTray?.size.let { it == null || it == Rules.TRAY_SIZE }) {
            "initialTray 는 3칸이어야 합니다."
        }
        val initial: List<TileColor?> = config.initialTray?.toList()
            ?: List(Rules.TRAY_SIZE) { generator.draw(board.presentColors()) }
        tray = Tray(initial)
    }

    /** 색별 폭발 횟수. */
    fun colorExplosions(color: TileColor): Int = colorExplosionMap[color.ordinal]

    fun colorExplosions(): Map<TileColor, Int> =
        TileColor.entries.associateWith { colorExplosionMap[it.ordinal] }

    /** 목표별 현재 진행 값. */
    fun currentValue(goal: Goal): Int = when (goal.type) {
        GoalType.TOTAL_EXPLOSIONS -> totalExplosions
        GoalType.COLOR_EXPLOSIONS -> colorExplosionMap[goal.color!!.ordinal]
        GoalType.CHAIN_BURSTS -> chainBursts
        GoalType.MAX_CHAIN -> maxChain
        GoalType.SCORE -> score
    }

    fun goalProgress(): List<GoalProgress> = config.goals.map { GoalProgress(it, currentValue(it)) }

    fun isGoalSatisfied(): Boolean = config.goals.all { currentValue(it) >= it.target }

    /** 트레이 [slot] 타일을 고른다. 게임이 끝났으면 null. 같은 슬롯을 다시 고르면 선택 해제. */
    fun select(slot: Int): TileSelected? {
        require(slot in 0 until Rules.TRAY_SIZE) { "트레이 슬롯은 0..2 입니다: $slot" }
        if (state != GameState.IDLE && state != GameState.TILE_SELECTED) return null
        val color = tray[slot] ?: error("빈 트레이 슬롯입니다: $slot")
        if (selectedSlot == slot) {
            selectedSlot = -1
            state = GameState.IDLE
            return null
        }
        selectedSlot = slot
        state = GameState.TILE_SELECTED
        return TileSelected(slot, color, board.placeableCells(color).size)
    }

    /** 선택을 취소한다. */
    fun clearSelection() {
        if (state == GameState.TILE_SELECTED) {
            selectedSlot = -1
            state = GameState.IDLE
        }
    }

    /** 트레이 [slot] 을 고르고 바로 [coord] 에 놓는다. */
    fun place(slot: Int, coord: HexCoord): MoveResult {
        require(slot in 0 until Rules.TRAY_SIZE) { "트레이 슬롯은 0..2 입니다: $slot" }
        if (state != GameState.IDLE && state != GameState.TILE_SELECTED) {
            return MoveResult(false, RejectReason.STATE_NOT_PLAYABLE, state = state)
        }
        if (selectedSlot != slot) {
            if (tray[slot] == null) return MoveResult(false, RejectReason.NO_TILE_SELECTED, state = state)
            selectedSlot = slot
            state = GameState.TILE_SELECTED
        }
        return place(coord)
    }

    /** 선택한 타일을 [coord] 에 놓는다. */
    fun place(coord: HexCoord): MoveResult {
        if (state != GameState.IDLE && state != GameState.TILE_SELECTED) {
            return MoveResult(false, RejectReason.STATE_NOT_PLAYABLE, state = state)
        }
        if (selectedSlot < 0) return MoveResult(false, RejectReason.NO_TILE_SELECTED, state = state)
        val slot = selectedSlot
        val color = tray[slot] ?: return MoveResult(false, RejectReason.NO_TILE_SELECTED, state = state)
        if (!board.contains(coord)) return MoveResult(false, RejectReason.OUT_OF_BOARD, state = state)
        val existing = board.colorAt(coord)
        if (existing != null && existing != color) {
            // 잘못된 칸: 타일 소모 없음, 선택 유지(v2.6 §5).
            return MoveResult(false, RejectReason.COLOR_MISMATCH, state = state)
        }

        // ---- 여기부터 실제 처리 ----
        state = GameState.RESOLVING
        selectedSlot = -1
        tray.consume(slot)
        movesUsed++

        val events = ArrayList<GameEvent>()
        events += TilePlaced(slot, color, coord)

        val idx = board.indexOf(coord)
        board.setCell(idx, color, board.countAt(idx) + 1)
        events += StackIncreased(coord, color, board.countAt(idx), 1, IncreaseSource.PLACEMENT)

        // 폭발·파문 연쇄
        val burst = BurstResolver.resolve(board, idx)
        var burstScore = 0
        val explodedCoords = ArrayList<HexCoord>()
        for (step in burst.steps) {
            when (step) {
                is BurstResolver.Step.Increase -> events += StackIncreased(
                    coord = step.coord,
                    color = step.color,
                    count = step.newCount,
                    amount = step.amount,
                    source = IncreaseSource.RIPPLE,
                    fromExplosion = step.fromExplosion,
                )

                is BurstResolver.Step.Explode -> {
                    burstScore += Rules.BASE_EXPLOSION_SCORE * step.orderInBurst
                    explodedCoords += step.coord
                    events += StackExploded(
                        coord = step.coord,
                        color = step.color,
                        removed = step.removed,
                        remaining = step.remaining,
                        orderInBurst = step.orderInBurst,
                        burstSize = burst.explosionCount,
                    )
                }
            }
        }

        if (burst.explosionCount > 0) {
            score += burstScore
            totalExplosions += burst.explosionCount
            for ((c, n) in burst.colorExplosionCounts) colorExplosionMap[c.ordinal] += n
            if (burst.explosionCount > maxChain) maxChain = burst.explosionCount
            if (burst.isChain) {
                chainBursts++
                events += ChainExploded(
                    burstSize = burst.explosionCount,
                    coords = explodedCoords,
                    scoreGained = burstScore,
                    chainBurstsSoFar = chainBursts,
                )
            }
        }

        // 사용한 슬롯 즉시 보충 (v2.6 §5 7단계)
        tray.refill(slot, generator.draw(board.presentColors()))

        // ② 클리어 확인 → ③ 실패 확인 → ④ 다음 행동
        if (isGoalSatisfied()) {
            finishCleared(events)
        } else if (movesRemaining == 0) {
            finishFailed(FailReason.MOVES_EXHAUSTED, events)
        } else if (board.isFull() && tray.allBlocked(board)) {
            finishFailed(FailReason.BOARD_BLOCKED, events)
        } else {
            state = GameState.IDLE
        }

        return MoveResult(
            accepted = true,
            events = events,
            explosionCount = burst.explosionCount,
            colorExplosionCounts = burst.colorExplosionCounts,
            scoreGained = burstScore,
            state = state,
        )
    }

    private fun finishCleared(events: MutableList<GameEvent>) {
        state = GameState.CLEARED
        val fs = score + movesRemaining * Rules.REMAINING_MOVE_SCORE + Rules.CLEAR_BONUS_SCORE
        finalScore = fs
        stars = when {
            fs >= config.star3Score -> 3
            fs >= config.star2Score -> 2
            else -> 1
        }
        dropletsAwarded = config.dropletsClear +
            (if (firstClear) Rules.DROPLETS_FIRST_CLEAR else 0) +
            (if (stars == Rules.MAX_STARS) Rules.DROPLETS_THREE_STAR else 0)
        seedsAwarded = if (firstClear) config.seedFirstClear else 0
        events += RewardCollected(dropletsAwarded, seedsAwarded, firstClear)
        events += StageCleared(
            stage = config.stage,
            finalScore = fs,
            explosionScore = score,
            stars = stars,
            movesUsed = movesUsed,
            movesRemaining = movesRemaining,
            totalExplosions = totalExplosions,
            chainBursts = chainBursts,
            maxChain = maxChain,
            droplets = dropletsAwarded,
            seeds = seedsAwarded,
        )
    }

    private fun finishFailed(reason: FailReason, events: MutableList<GameEvent>) {
        state = GameState.FAILED
        failReason = reason
        events += StageFailed(
            stage = config.stage,
            reason = reason,
            movesUsed = movesUsed,
            goalProgress = goalProgress(),
        )
    }
}
