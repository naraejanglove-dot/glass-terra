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

/** 배치·태양꽃 사용이 거부된 이유. 거부된 행동은 타일·이동·태양꽃을 소모하지 않는다. */
enum class RejectReason {
    /** 이미 클리어·실패했거나 처리 중. */
    STATE_NOT_PLAYABLE,

    /** 고른 타일이 없다. */
    NO_TILE_SELECTED,

    /** 보드 밖 좌표. */
    OUT_OF_BOARD,

    /** 그 칸에는 다른 색 스택이 있다. */
    COLOR_MISMATCH,

    /** 프리즘 타일을 빈 칸에 놓았는데 색을 고르지 않았다(v2.7 §2.1). */
    NEED_COLOR_CHOICE,

    /** 이 스테이지는 태양꽃을 쓸 수 없거나 들고 있는 태양꽃 타일이 없다. */
    NO_SUNFLOWER_CHARGE,

    /** 그 칸에 탈 수 있는 일반 스택이 없다(태양꽃 타깃). */
    NO_STACK,

    /** 봉인된 유리 칸은 태양꽃·가위의 직접 타깃이 될 수 없다(v2.7 §2.2, §3.1: 장애물에는 기본적으로 효과가 없다). */
    SEALED_TARGET,

    /** 이 스테이지에서 쓸 수 있는 부스터가 남아 있지 않다. */
    NO_BOOSTER_CHARGE,

    /** 트레이 새로고침 직후에는 다시 사용할 수 없다(v2.7 §3.2). 다음 타일을 놓으면 풀린다. */
    REFRESH_COOLDOWN,
}

/** 한 번의 `select`/`place`/`useSunflower` 호출 결과. */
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
    /** 이번 행동으로 봉인이 해제된 개수. */
    val sealsBroken: Int = 0,
    /** 이번 행동으로 얻은 태양꽃 에너지. */
    val sunflowerEnergyGained: Int = 0,
    /** 이번 행동으로 새로 얻은 태양꽃 타일 개수. */
    val sunflowersGained: Int = 0,
    /** 태양꽃 타일로 실행한 행동인가. */
    val usedSunflower: Boolean = false,
    /** 부스터(가위·새로고침)로 실행한 행동인가. */
    val usedBooster: BoosterKind? = null,
) {
    val isChain: Boolean get() = explosionCount >= 2
}

/**
 * GLASS TERRA 규칙 v1 + Phase 2(v2.7 특수 타일 3종) 순수 Kotlin 게임 엔진 (Android 의존 0).
 *
 * 한 번의 배치 처리 순서(v2.6 §5·§11, 규칙 v1 9장):
 * 1. 선택한 타일 확인 → 칸이 합법인지 확인(불가하면 타일 미소모). 프리즘은 빈 칸이면 색 선택 필요.
 * 2. 칸에 수량 +1 (빈 칸이면 타일 색으로 새 스택, 프리즘은 고른 색)
 * 3. 폭발·파문 연쇄 처리(10 이상이면 자동 폭발, 10 제거·초과분 보존, 파문 +1, 폭발한 칸의 봉인 피해)
 * 4. 사용한 트레이 슬롯 즉시 보충
 * 5. 클리어 확인 → 미달이면 실패 확인(이동 소진 → 보드 막힘) → 아니면 다음 입력 대기
 *
 * Phase 2 추가:
 * - **프리즘**(v2.7 §2.1): 트레이에 드물게 등장하는 색 없는 타일. 빈 칸에서는 원하는 색을 골라 놓고,
 *   기존 스택 위에서는 그 스택 색으로 자동으로 맞춰진다. 놓인 뒤에는 일반 타일과 똑같이 +1 이다.
 * - **태양꽃**(v2.7 §2.2): 한 배치로 2회 이상 연속 폭발하면 에너지 +1, 3개가 모이면 태양꽃 타일 1개 획득.
 *   [useSunflower] 로 봉인되지 않은 일반 스택 한 칸을 즉시 폭발시킨다(이동 수 소모 없음, 장애물 직접 타격 불가).
 * - **봉인된 유리**(v2.7 §4.1): 보드 칸에 내구도 2로 놓인 장애물. 그 칸에서 폭발이 일어날 때마다 내구도 -1,
 *   0이 되면 해제되어 일반 칸이 된다. 봉인 칸에도 일반 타일을 놓을 수 있다.
 *
 * @param config 스테이지 설정
 * @param seed 타일 생성 시드 (같은 시드 → 같은 타일 순서)
 * @param firstClear 이 스테이지의 최초 클리어인가 (물방울·씨앗 보상에 반영)
 * @param initialScissors 스테이지 시작 시 들고 시작하는 가위 개수(기본: [StageConfig.scissorStart])
 * @param initialRefreshes 스테이지 시작 시 들고 시작하는 새로고침 개수(기본: [StageConfig.refreshStart])
 */
class GameEngine(
    val config: StageConfig,
    val seed: Long,
    val firstClear: Boolean = true,
    initialScissors: Int = config.scissorStart,
    initialRefreshes: Int = config.refreshStart,
) {
    private val generator = TileGenerator(
        seed = seed,
        prismRate = config.prismRate,
        droughtGuardColors = config.droughtGuardColors,
        droughtGuardMaxGap = config.droughtGuardMaxGap,
    )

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

    /** 이어하기로 추가된 이동 횟수(Phase 4). */
    var bonusMoves: Int = 0
        private set

    /** 이 판에서 이어하기를 사용한 횟수 (판당 최대 [Rules.REVIVE_MAX_PER_GAME]). */
    var revivesUsed: Int = 0
        private set

    val movesRemaining: Int get() = (config.moves + bonusMoves - movesUsed).coerceAtLeast(0)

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

    /** 해제한 봉인된 유리 개수(Phase 2 목표 SEAL_BREAKS). */
    var sealsBroken: Int = 0
        private set

    /** 모인 태양꽃 에너지 (0 .. [Rules.SUNFLOWER_CHARGE_COST]-1). */
    var sunflowerEnergy: Int = 0
        private set

    /** 들고 있는 태양꽃 타일 개수 (0 .. [Rules.SUNFLOWER_MAX_CHARGES]). */
    var sunflowerCharges: Int = config.sunflowerStart
        private set

    /** 이번 판에서 태양꽃 타일을 사용한 횟수. */
    var sunflowersUsed: Int = 0
        private set

    /** 이번 판에서 프리즘 타일을 놓은 횟수. */
    var prismTilesPlaced: Int = 0
        private set

    /** 들고 있는 가위(부스터) 개수 (Phase 3). */
    var scissorsCharges: Int = initialScissors
        private set

    /** 들고 있는 트레이 새로고침(부스터) 개수 (Phase 3). */
    var refreshCharges: Int = initialRefreshes
        private set

    /** 이번 판에서 가위를 사용한 횟수. */
    var scissorsUsed: Int = 0
        private set

    /** 이번 판에서 트레이 새로고침을 사용한 횟수. */
    var refreshesUsed: Int = 0
        private set

    /** 트레이 새로고침 직후 잠금 상태(다음 타일을 놓으면 풀린다, v2.7 §3.2). */
    var refreshLocked: Boolean = false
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
        require(initialScissors >= 0) { "가위 개수는 0 이상이어야 합니다: $initialScissors" }
        require(initialRefreshes >= 0) { "새로고침 개수는 0 이상이어야 합니다: $initialRefreshes" }
        require(config.initialTray?.size.let { it == null || it == Rules.TRAY_SIZE }) {
            "initialTray 는 3칸이어야 합니다."
        }
        val initial: List<TrayTile?> = config.initialTray?.toList()
            ?: List(Rules.TRAY_SIZE) { generator.drawTile(board.presentColors()) }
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
        GoalType.SEAL_BREAKS -> sealsBroken
    }

    fun goalProgress(): List<GoalProgress> = config.goals.map { GoalProgress(it, currentValue(it)) }

    fun isGoalSatisfied(): Boolean = config.goals.all { currentValue(it) >= it.target }

    /** 태양꽃 타일을 지금 쓸 수 있는가(스테이지 허용 + 들고 있는 타일 + 입력 가능 상태). */
    fun canUseSunflower(): Boolean =
        config.sunflowerEnabled && sunflowerCharges > 0 &&
            (state == GameState.IDLE || state == GameState.TILE_SELECTED)

    /** 가위를 지금 쓸 수 있는가(들고 있는 가위 + 입력 가능 상태). */
    fun canUseScissors(): Boolean =
        scissorsCharges > 0 && (state == GameState.IDLE || state == GameState.TILE_SELECTED)

    /** 트레이 새로고침을 지금 쓸 수 있는가(개수 + 잠금 해제 + 입력 가능 상태). */
    fun canUseRefresh(): Boolean =
        refreshCharges > 0 && !refreshLocked && (state == GameState.IDLE || state == GameState.TILE_SELECTED)

    /**
     * 지금 이어하기(Phase 4)를 쓸 수 있는가.
     * 이동 소진으로 실패했고, 판당 이어하기 횟수가 남아 있으며, 보드가 막혀 있지 않을 때만 가능하다.
     * 보드 막힘 실패는 이동을 더 줘도 둘 곳이 없으므로 이어할 수 없다.
     */
    fun canRevive(): Boolean =
        state == GameState.FAILED &&
            failReason == FailReason.MOVES_EXHAUSTED &&
            revivesUsed < Rules.REVIVE_MAX_PER_GAME &&
            !(board.isFull() && tray.allBlocked(board))

    /**
     * 실패 이어하기(Phase 4): 이동 횟수 [extraMoves]회([Rules.REVIVE_MOVES] = +3)를 더해 판을 다시 이어 간다.
     * 판당 [Rules.REVIVE_MAX_PER_GAME] = 1회. 물방울 비용 차감은 앱(`GameSession`)이 담당한다.
     *
     * @return 이어하기가 적용됐으면 true
     */
    fun revive(extraMoves: Int = Rules.REVIVE_MOVES): Boolean {
        if (!canRevive() || extraMoves <= 0) return false
        revivesUsed++
        bonusMoves += extraMoves
        failReason = null
        selectedSlot = -1
        state = GameState.IDLE
        return true
    }

    /** 트레이 [slot] 타일을 고른다. 게임이 끝났으면 null. 같은 슬롯을 다시 고르면 선택 해제. */
    fun select(slot: Int): TileSelected? {
        require(slot in 0 until Rules.TRAY_SIZE) { "트레이 슬롯은 0..2 입니다: $slot" }
        if (state != GameState.IDLE && state != GameState.TILE_SELECTED) return null
        val tile = tray.tile(slot) ?: error("빈 트레이 슬롯입니다: $slot")
        if (selectedSlot == slot) {
            selectedSlot = -1
            state = GameState.IDLE
            return null
        }
        selectedSlot = slot
        state = GameState.TILE_SELECTED
        val placeableCount = if (tile.isPrism) Board.SIZE else board.placeableCells(tile.color!!).size
        return TileSelected(slot, tile.color, placeableCount, tile.kind)
    }

    /** 선택을 취소한다. */
    fun clearSelection() {
        if (state == GameState.TILE_SELECTED) {
            selectedSlot = -1
            state = GameState.IDLE
        }
    }

    /**
     * 트레이 [slot] 을 고르고 바로 [coord] 에 놓는다.
     * 프리즘을 빈 칸에 놓을 때는 [chosenColor] 로 색을 정한다(없으면 [RejectReason.NEED_COLOR_CHOICE]).
     */
    fun place(slot: Int, coord: HexCoord, chosenColor: TileColor? = null): MoveResult {
        require(slot in 0 until Rules.TRAY_SIZE) { "트레이 슬롯은 0..2 입니다: $slot" }
        if (state != GameState.IDLE && state != GameState.TILE_SELECTED) {
            return MoveResult(false, RejectReason.STATE_NOT_PLAYABLE, state = state)
        }
        if (selectedSlot != slot) {
            if (tray.tile(slot) == null) return MoveResult(false, RejectReason.NO_TILE_SELECTED, state = state)
            selectedSlot = slot
            state = GameState.TILE_SELECTED
        }
        return placeInternal(coord, chosenColor)
    }

    /** 선택한 타일을 [coord] 에 놓는다. */
    fun place(coord: HexCoord, chosenColor: TileColor? = null): MoveResult {
        if (state != GameState.IDLE && state != GameState.TILE_SELECTED) {
            return MoveResult(false, RejectReason.STATE_NOT_PLAYABLE, state = state)
        }
        if (selectedSlot < 0) return MoveResult(false, RejectReason.NO_TILE_SELECTED, state = state)
        return placeInternal(coord, chosenColor)
    }

    private fun placeInternal(coord: HexCoord, chosenColor: TileColor?): MoveResult {
        val slot = selectedSlot
        val tile = tray.tile(slot) ?: return MoveResult(false, RejectReason.NO_TILE_SELECTED, state = state)
        if (!board.contains(coord)) return MoveResult(false, RejectReason.OUT_OF_BOARD, state = state)

        // 프리즘: 기존 스택 위에서는 그 색으로 자동, 빈 칸에서는 고른 색. 기본 타일: 자기 색 고정.
        val existing = board.colorAt(coord)
        val color: TileColor = when {
            tile.isPrism -> existing ?: chosenColor ?: return MoveResult(
                false, RejectReason.NEED_COLOR_CHOICE, state = state,
            )
            existing != null && existing != tile.color -> {
                // 잘못된 칸: 타일 소모 없음, 선택 유지(v2.6 §5).
                return MoveResult(false, RejectReason.COLOR_MISMATCH, state = state)
            }
            else -> tile.color!!
        }

        // ---- 여기부터 실제 처리 ----
        state = GameState.RESOLVING
        selectedSlot = -1
        tray.consume(slot)
        movesUsed++
        // 한 수를 두면 트레이 새로고침 잠금이 풀린다(v2.7 §3.2).
        refreshLocked = false
        if (tile.isPrism) prismTilesPlaced++

        val events = ArrayList<GameEvent>()
        events += TilePlaced(slot, color, coord, tile.kind)

        val idx = board.indexOf(coord)
        board.setCell(idx, color, board.countAt(idx) + 1)
        events += StackIncreased(coord, color, board.countAt(idx), 1, IncreaseSource.PLACEMENT)
        if (tile.isPrism) events += SpecialTileActivated(coord, TileKind.PRISM.code.uppercase())

        val burst = BurstResolver.resolve(board, idx)
        val outcome = applyBurst(burst, events)

        // 사용한 슬롯 즉시 보충 (v2.6 §5 7단계)
        tray.refill(slot, generator.drawTile(board.presentColors()))

        // ② 클리어 확인 → ③ 실패 확인 → ④ 다음 행동
        finishOrContinue(events, outcome, checkMoves = true)

        return MoveResult(
            accepted = true,
            events = events,
            explosionCount = burst.explosionCount,
            colorExplosionCounts = burst.colorExplosionCounts,
            scoreGained = outcome.burstScore,
            state = state,
            sealsBroken = burst.sealsBroken,
            sunflowerEnergyGained = outcome.sunflowerEnergyGained,
            sunflowersGained = outcome.sunflowersGained,
        )
    }

    /**
     * 태양꽃 타일 사용(v2.7 §2.2): [coord] 의 일반 스택을 즉시 폭발시킨다.
     *
     * - 들고 있는 태양꽃 타일 1개를 소모한다. 이동 횟수는 소모하지 않는다(무료 행동).
     * - 봉인된 유리 칸은 직접 타깃이 될 수 없다(장애물에는 기본적으로 효과가 없다).
     *   폭발 파문으로 다른 칸이 연쇄 폭발할 때 그 칸에 봉인이 있으면 일반 폭발과 같이 내구도가 줄어든다.
     * - 터뜨린 결과가 2연쇄 이상이면 그 자체로 연쇄 폭발(목표·점수·태양꽃 에너지)로 인정된다.
     */
    fun useSunflower(coord: HexCoord): MoveResult {
        if (state != GameState.IDLE && state != GameState.TILE_SELECTED) {
            return MoveResult(false, RejectReason.STATE_NOT_PLAYABLE, state = state)
        }
        if (!config.sunflowerEnabled || sunflowerCharges <= 0) {
            return MoveResult(false, RejectReason.NO_SUNFLOWER_CHARGE, state = state)
        }
        if (!board.contains(coord)) return MoveResult(false, RejectReason.OUT_OF_BOARD, state = state)
        if (board.isEmpty(coord)) return MoveResult(false, RejectReason.NO_STACK, state = state)
        if (board.isSealed(coord)) return MoveResult(false, RejectReason.SEALED_TARGET, state = state)

        // ---- 여기부터 실제 처리 ----
        state = GameState.RESOLVING
        selectedSlot = -1
        sunflowerCharges--
        sunflowersUsed++

        val events = ArrayList<GameEvent>()
        events += SpecialTileActivated(coord, "SUNFLOWER")

        val idx = board.indexOf(coord)
        val burst = BurstResolver.resolveForced(board, idx, Rules.SUNFLOWER_REMOVE)
        val outcome = applyBurst(burst, events)

        finishOrContinue(events, outcome, checkMoves = false)

        return MoveResult(
            accepted = true,
            events = events,
            explosionCount = burst.explosionCount,
            colorExplosionCounts = burst.colorExplosionCounts,
            scoreGained = outcome.burstScore,
            state = state,
            sealsBroken = burst.sealsBroken,
            sunflowerEnergyGained = outcome.sunflowerEnergyGained,
            sunflowersGained = outcome.sunflowersGained,
            usedSunflower = true,
        )
    }

    private class BurstOutcome(
        val burstScore: Int,
        val sunflowerEnergyGained: Int,
        val sunflowersGained: Int,
    )

    /**
     * 가지치기 가위(부스터, v2.7 §3.1): [coord] 칸의 일반 스택 한 개를 통째로 제거한다.
     *
     * - 수량·색상과 관계없이 스택 전체를 제거하고 빈 칸으로 만든다. 폭발이 아니므로 점수·목표(폭발·연쇄·봉인) 진행은 없다.
     * - 봉인된 유리 칸·빈 칸·보드 밖은 거부한다(장애물에는 사용할 수 없다). 거부 시 가위·이동을 소모하지 않는다.
     * - 이동 횟수를 소모하지 않는다(무료 행동).
     */
    fun useScissors(coord: HexCoord): MoveResult {
        if (state != GameState.IDLE && state != GameState.TILE_SELECTED) {
            return MoveResult(false, RejectReason.STATE_NOT_PLAYABLE, state = state)
        }
        if (scissorsCharges <= 0) return MoveResult(false, RejectReason.NO_BOOSTER_CHARGE, state = state)
        if (!board.contains(coord)) return MoveResult(false, RejectReason.OUT_OF_BOARD, state = state)
        if (board.isEmpty(coord)) return MoveResult(false, RejectReason.NO_STACK, state = state)
        if (board.isSealed(coord)) return MoveResult(false, RejectReason.SEALED_TARGET, state = state)

        // ---- 여기부터 실제 처리 ----
        state = GameState.RESOLVING
        selectedSlot = -1
        scissorsCharges--
        scissorsUsed++

        val idx = board.indexOf(coord)
        val stack = board[coord]!!
        board.setCell(idx, null, 0)

        val events = ArrayList<GameEvent>()
        events += BoosterUsed(
            booster = BoosterKind.SCISSORS,
            coord = coord,
            removedColor = stack.color,
            removedCount = stack.count,
            scissorsLeft = scissorsCharges,
            refreshesLeft = refreshCharges,
        )

        finishOrContinue(events, BurstOutcome(0, 0, 0), checkMoves = false)

        return MoveResult(
            accepted = true,
            events = events,
            state = state,
            usedBooster = BoosterKind.SCISSORS,
        )
    }

    /**
     * 트레이 새로고침(부스터, v2.7 §3.2): 하단 3슬롯을 새 타일 3장으로 즉시 교체한다.
     *
     * - 교체 전 타일은 반환되지 않는다. 이동 횟수를 소모하지 않는다(무료 행동).
     * - 새로고침 직후에는 잠겨 다시 사용할 수 없고, 다음 타일을 하나 놓으면 풀린다.
     * - 교체 후 보드가 가득 차고 새 트레이 3장 모두 놓을 수 없으면 보드 막힘으로 실패한다(규칙 v1 8장).
     */
    fun useRefresh(): MoveResult {
        if (state != GameState.IDLE && state != GameState.TILE_SELECTED) {
            return MoveResult(false, RejectReason.STATE_NOT_PLAYABLE, state = state)
        }
        if (refreshCharges <= 0) return MoveResult(false, RejectReason.NO_BOOSTER_CHARGE, state = state)
        if (refreshLocked) return MoveResult(false, RejectReason.REFRESH_COOLDOWN, state = state)

        // ---- 여기부터 실제 처리 ----
        state = GameState.RESOLVING
        selectedSlot = -1
        refreshCharges--
        refreshesUsed++
        refreshLocked = true

        val present = board.presentColors()
        val fresh = List(Rules.REFRESH_REPLACE_SLOTS) { generator.drawTile(present) }
        tray.replaceAll(fresh)

        val events = ArrayList<GameEvent>()
        events += BoosterUsed(
            booster = BoosterKind.REFRESH,
            scissorsLeft = scissorsCharges,
            refreshesLeft = refreshCharges,
        )

        finishOrContinue(events, BurstOutcome(0, 0, 0), checkMoves = false)

        return MoveResult(
            accepted = true,
            events = events,
            state = state,
            usedBooster = BoosterKind.REFRESH,
        )
    }

    /** 폭발 묶음의 단계를 이벤트로 바꾸고 점수·목표·태양꽃 에너지·연쇄 집계를 갱신한다. */
    private fun applyBurst(burst: BurstResolver.Burst, events: MutableList<GameEvent>): BurstOutcome {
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

                is BurstResolver.Step.SealDamaged -> events += ObstacleDamaged(step.coord, step.remainingHp)

                is BurstResolver.Step.SealRemoved -> events += ObstacleRemoved(step.coord)
            }
        }

        var energyGained = 0
        var sunflowersGained = 0

        if (burst.explosionCount > 0) {
            score += burstScore
            totalExplosions += burst.explosionCount
            for ((c, n) in burst.colorExplosionCounts) colorExplosionMap[c.ordinal] += n
            if (burst.explosionCount > maxChain) maxChain = burst.explosionCount
            sealsBroken += burst.sealsBroken
            if (burst.isChain) {
                chainBursts++
                events += ChainExploded(
                    burstSize = burst.explosionCount,
                    coords = explodedCoords,
                    scoreGained = burstScore,
                    chainBurstsSoFar = chainBursts,
                )
                // 태양꽃 에너지: 2연쇄 이상 폭발 1회로 +1, 3개가 모이면 태양꽃 타일 1개(v2.7 §2.2).
                if (config.sunflowerEnabled) {
                    energyGained = Rules.SUNFLOWER_ENERGY_PER_CHAIN
                    sunflowerEnergy += energyGained
                    while (sunflowerEnergy >= Rules.SUNFLOWER_CHARGE_COST &&
                        sunflowerCharges < Rules.SUNFLOWER_MAX_CHARGES
                    ) {
                        sunflowerEnergy -= Rules.SUNFLOWER_CHARGE_COST
                        sunflowerCharges++
                        sunflowersGained++
                    }
                }
            }
        }
        return BurstOutcome(burstScore, energyGained, sunflowersGained)
    }

    private fun finishOrContinue(events: MutableList<GameEvent>, outcome: BurstOutcome, checkMoves: Boolean) {
        if (isGoalSatisfied()) {
            finishCleared(events)
        } else if (checkMoves && movesRemaining == 0) {
            finishFailed(FailReason.MOVES_EXHAUSTED, events)
        } else if (board.isFull() && tray.allBlocked(board)) {
            finishFailed(FailReason.BOARD_BLOCKED, events)
        } else {
            state = GameState.IDLE
        }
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
        val scissorsReward = if (firstClear) config.scissorReward else 0
        val refreshReward = if (firstClear) config.refreshReward else 0
        events += RewardCollected(
            dropletsAwarded,
            seedsAwarded,
            firstClear,
            scissors = scissorsReward,
            refreshes = refreshReward,
        )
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
