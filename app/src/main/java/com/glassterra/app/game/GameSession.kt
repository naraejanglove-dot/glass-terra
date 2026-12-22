package com.glassterra.app.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.glassterra.app.ProgressStore
import com.glassterra.app.audio.BgmPlayer
import com.glassterra.app.audio.Haptics
import com.glassterra.app.audio.Sfx
import com.glassterra.app.audio.SfxPlayer
import com.glassterra.app.meta.GuideProgress
import com.glassterra.app.meta.VerticalSlice
import com.glassterra.core.Board
import com.glassterra.core.BoosterKind
import com.glassterra.core.DailyChallenge
import com.glassterra.core.FailReason
import com.glassterra.core.GameEngine
import com.glassterra.core.GameState
import com.glassterra.core.Goal
import com.glassterra.core.GoalType
import com.glassterra.core.HexCoord
import com.glassterra.core.RejectReason
import com.glassterra.core.Rules
import com.glassterra.core.StageCatalog
import com.glassterra.core.StageConfig
import com.glassterra.core.TileColor
import com.glassterra.core.TrayTile
import java.util.Random

/** 프리즘 타일을 빈 칸에 놓을 때 색을 고르는 팝업 상태. */
data class PrismPick(val slot: Int, val coord: HexCoord)

/**
 * 한 판(스테이지 플레이)의 모든 상태를 들고 있는 컨트롤러.
 *
 * - 규칙은 `core` 의 [GameEngine] 이 단독으로 판정한다(배치 성공/거부, 폭발, 클리어·실패).
 * - 화면([cells], [seals], [tray], [score], 목표 진행도 …)은 엔진 결과를 [MoveTimelineBuilder] 가 푼
 *   연출 큐([Cue])를 따라 [runTimeline] 프레임 루프가 하나씩 반영한다.
 *   즉, 엔진은 이미 최종 상태지만 화면은 v2.9 타이밍(배치→폭발→파문→연쇄)대로 재생된다.
 *
 * Phase 2: 프리즘(색 선택 팝업), 태양꽃 모드(트레이 옆 버튼 → 대상 스택 탭), 봉인된 유리(칸별 내구도),
 * 드래그 앤 드롭 배치([onDragPlace])를 지원한다. 탭 선택 배치도 그대로 동작한다.
 */
class GameSession(
    val store: ProgressStore,
    val sfx: SfxPlayer,
    val haptics: Haptics,
    val bgm: BgmPlayer? = null,
) {
    lateinit var clock: FrameClock

    val stages: List<StageConfig> = StageCatalog.loadDefault()

    var config by mutableStateOf<StageConfig?>(null)
        private set
    var stageIndex by mutableIntStateOf(-1)
        private set

    /** 일일 도전을 플레이 중이면 그 날짜(YYYY-MM-DD), 아니면 null. */
    var dailyDate by mutableStateOf<String?>(null)
        private set

    val isDaily: Boolean get() = dailyDate != null

    private var engine: GameEngine? = null

    /** 스테이지 시작 때 무료로 주어진 부스터 개수(이 횟수를 넘게 쓰면 저장된 재고에서 차감한다). */
    private var freeScissors = 0
    private var freeRefreshes = 0

    /** 이 판에서 이미 업적 통계에 반영한 폭발 수(이어하기 후 중복 누적 방지, Phase 4). */
    private var statsRecordedExplosions = 0

    // ---- 화면에 보이는 상태 ----
    val cells = mutableStateListOf<CellView?>()

    /** 칸별 봉인된 유리 내구도(0 = 봉인 없음). */
    val seals = mutableStateListOf<Int>()
    val tray = mutableStateListOf<TrayTile?>()

    var selectedSlot by mutableIntStateOf(-1)
        private set

    /** 태양꽃 타일 사용 모드(대상 스택을 기다리는 중). */
    var selectingSunflower by mutableStateOf(false)
        private set

    /** 가지치기 가위 대상 선택 모드(스택을 고르는 중). */
    var selectingScissors by mutableStateOf(false)
        private set

    /** 가위 사용 전 확인 중인 보드 칸 인덱스(null 이 아니면 확인 바가 뜬다). */
    var scissorTarget by mutableStateOf<Int?>(null)
        private set

    /** 들고 있는 가위 개수(스테이지 무료분 + 저장된 재고). */
    var scissorsCharges by mutableIntStateOf(0)
        private set

    /** 들고 있는 트레이 새로고침 개수. */
    var refreshCharges by mutableIntStateOf(0)
        private set

    /** 트레이 새로고침 직후 잠금(다음 타일을 놓으면 풀린다). */
    var refreshLocked by mutableStateOf(false)
        private set

    /** 프리즘 타일 색 선택 팝업. null 이 아니면 팝업이 열려 있다. */
    var prismPick by mutableStateOf<PrismPick?>(null)
        private set

    var busy by mutableStateOf(false)
        private set

    /** 타임라인 재생을 시작할 때마다 증가. GameScreen 의 LaunchedEffect 키. */
    var playToken by mutableIntStateOf(0)
        private set

    /** R2: 이번 판에서 보드에 놓은 이동 수(스포트라이트 가이드 진행 판정용). */
    var movesPlayed by mutableIntStateOf(0)
        private set

    /** R2: 타임라인이 끝난 뒤 남는 반짝임·파편·콤보 말풍선 여운(입력을 막지 않는다). */
    var afterglow by mutableStateOf<AfterglowFx?>(null)
        private set

    private var afterglowSeq = 0L

    /** 재생 중인 타임라인의 경과(ms). 연출 그리기가 이 값을 읽는다. */
    var tickMs by mutableLongStateOf(0L)
        private set

    var movesRemaining by mutableIntStateOf(0)
        private set
    var score by mutableIntStateOf(0)
        private set
    var totalExplosions by mutableIntStateOf(0)
        private set
    var chainBursts by mutableIntStateOf(0)
        private set
    var maxChain by mutableIntStateOf(0)
        private set
    var sealsBroken by mutableIntStateOf(0)
        private set
    val colorExplosions = mutableStateMapOf<TileColor, Int>()

    /** 모인 태양꽃 에너지 (0 .. [Rules.SUNFLOWER_CHARGE_COST]-1). */
    var sunflowerEnergy by mutableIntStateOf(0)
        private set

    /** 들고 있는 태양꽃 타일 개수. */
    var sunflowerCharges by mutableIntStateOf(0)
        private set

    var result by mutableStateOf<StageResult?>(null)
        private set

    // ---- 연출 효과 ----
    val pops = mutableStateMapOf<Int, TileSpringFx>() // 보드 칸 index → v16 스프링(착지·합체·+1 도착)
    val trayPops = mutableStateMapOf<Int, Long>()  // 트레이 slot → 시작 tickMs
    val ripples = mutableStateListOf<RippleFx>()
    val particles = mutableStateListOf<ParticleFx>()
    val floaters = mutableStateListOf<FloaterFx>()
    val rings = mutableStateListOf<RingFx>()
    val sealFx = mutableStateListOf<SealFx>()
    val sunflowerFx = mutableStateListOf<SunflowerFx>()
    val prismFx = mutableStateListOf<PrismFx>()
    val scissorsFx = mutableStateListOf<ScissorsFx>()
    // v16: 착지·합체·+1 물결 링 · 임팩트 플래시 · 카메라 펀치 · 게임풍 콤보 말풍선
    val landingRings = mutableStateListOf<LandingRingFx>()
    var impactFlash by mutableStateOf<ImpactFlashFx?>(null)
        private set
    var cameraPunch by mutableStateOf<CameraPunchFx?>(null)
        private set
    var comboBubble by mutableStateOf<ComboBubbleFx?>(null)
        private set
    // v12: 화면 미세 흔들림 (v16 연쇄 콤보는 ComboBubbleFx 말풍선이 맡는다)
    var screenShake by mutableStateOf<ScreenShakeFx?>(null)
        private set
    var refreshFlash by mutableStateOf<RefreshFlashFx?>(null)
        private set
    var flash by mutableStateOf<FlashFx?>(null)
        private set
    var cellShake by mutableStateOf<ShakeFx?>(null)
        private set
    var trayShake by mutableStateOf<ShakeFx?>(null)
        private set

    private var cues: List<Cue> = emptyList()
    private var nextCue = 0
    private var timelineTotal = 0L
    private val rng = Random(20261219L)

    val sunflowerEnabled: Boolean get() = config?.sunflowerEnabled == true

    // ------------------------------------------------------------------
    // 스테이지 시작 / 재시작
    // ------------------------------------------------------------------

    fun startStage(index: Int) {
        val cfg = stages.getOrNull(index) ?: return
        begin(cfg, index, newSeed(), daily = null)
    }

    /** 오늘의 일일 도전을 시작한다. 시드는 날짜에서 고정되므로 다시 해도 같은 판이다. */
    fun startDaily(date: String) {
        val normalized = DailyChallenge.normalizeDate(date)
        val cfg = DailyChallenge.forDate(normalized)
        begin(cfg, -1, DailyChallenge.seedFor(normalized), daily = normalized)
    }

    fun restart() {
        val cfg = config ?: return
        sfx.play(Sfx.SELECT, volume = 0.7f)
        val day = dailyDate
        if (day != null) {
            begin(cfg, -1, DailyChallenge.seedFor(day), daily = day)
        } else {
            begin(cfg, stageIndex, newSeed(), daily = null)
        }
    }

    private fun newSeed(): Long = System.nanoTime() * 0x9E3779B9L + rng.nextLong()

    private fun begin(cfg: StageConfig, index: Int, seed: Long, daily: String?) {
        freeScissors = cfg.scissorStart
        freeRefreshes = cfg.refreshStart
        statsRecordedExplosions = 0
        val first = if (cfg.isDaily) !store.isDailyCleared(daily!!) else !store.isCleared(cfg.stage)
        val e = GameEngine(
            config = cfg,
            seed = seed,
            firstClear = first,
            initialScissors = cfg.scissorStart + store.scissors(),
            initialRefreshes = cfg.refreshStart + store.refreshes(),
        )
        engine = e
        config = cfg
        stageIndex = index
        dailyDate = daily
        cues = emptyList()
        nextCue = 0
        timelineTotal = 0L
        tickMs = 0L
        movesPlayed = 0
        busy = false
        selectedSlot = -1
        selectingSunflower = false
        selectingScissors = false
        scissorTarget = null
        prismPick = null
        result = null
        clearFx()
        syncAllFromEngine(e)
        // 재생 중이던 프레임 루프가 있었다면 취소되도록 토큰을 바꾼다.
        playToken++
    }

    private fun syncAllFromEngine(e: GameEngine) {
        syncBoardFromEngine(e)
    }

    private fun syncBoardFromEngine(e: GameEngine) {
        cells.clear()
        seals.clear()
        val cellsView = e.board.cells()
        for ((i, c) in cellsView.withIndex()) {
            val s = c.stack
            cells += if (s == null) null else CellView(s.color, s.count)
            seals += e.board.sealAt(i)
        }
        tray.clear()
        for (i in 0 until Rules.TRAY_SIZE) tray += e.tray.tile(i)
        movesRemaining = e.movesRemaining
        score = e.finalScore ?: e.score
        totalExplosions = e.totalExplosions
        chainBursts = e.chainBursts
        maxChain = e.maxChain
        sealsBroken = e.sealsBroken
        sunflowerEnergy = e.sunflowerEnergy
        sunflowerCharges = e.sunflowerCharges
        scissorsCharges = e.scissorsCharges
        refreshCharges = e.refreshCharges
        refreshLocked = e.refreshLocked
        colorExplosions.clear()
        for ((color, n) in e.colorExplosions()) if (n > 0) colorExplosions[color] = n
        selectedSlot = e.selectedSlot
    }

    private fun clearFx() {
        pops.clear()
        trayPops.clear()
        ripples.clear()
        particles.clear()
        floaters.clear()
        rings.clear()
        sealFx.clear()
        sunflowerFx.clear()
        prismFx.clear()
        scissorsFx.clear()
        landingRings.clear()
        impactFlash = null
        cameraPunch = null
        comboBubble = null
        screenShake = null
        refreshFlash = null
        flash = null
        cellShake = null
        trayShake = null
        afterglow = null
    }

    /** 여운이 끝난 뒤 호출 — 그 사이 새 타임라인이 시작돼 다른 여운으로 바뀌었으면 건드리지 않는다. */
    fun clearAfterglow(id: Long) {
        if (afterglow?.id == id) afterglow = null
    }

    // ------------------------------------------------------------------
    // 입력 (트레이·보드 터치, 태양꽃, 프리즘 색 선택)
    // ------------------------------------------------------------------

    /** 트레이 슬롯 선택/해제. 놓을 칸이 없는 타일이면 흔들림 피드백(선택 불가). */
    fun onTrayTap(slot: Int) {
        val e = engine ?: return
        if (busy || result != null || prismPick != null) return
        if (slot !in 0 until Rules.TRAY_SIZE) return
        val tile = tray.getOrNull(slot) ?: return
        if (selectingSunflower) selectingSunflower = false
        if (selectingScissors || scissorTarget != null) {
            selectingScissors = false
            scissorTarget = null
        }

        if (e.selectedSlot == slot) {
            e.clearSelection()
            selectedSlot = -1
            sfx.play(Sfx.SELECT, volume = 0.55f, rate = 0.86f)
            return
        }

        // 다른 타일로 갈아타기 (선택 중에서도 가능)
        if (e.state == GameState.TILE_SELECTED) e.clearSelection()
        val selected = e.select(slot) ?: return
        if (selected.placeableCellCount == 0) {
            // 놓을 수 있는 칸이 하나도 없는 타일: 타일을 소모하지 않고 흔들림만 보여 준다.
            e.clearSelection()
            selectedSlot = -1
            trayShake = ShakeFx(ShakeKind.TRAY, slot, clock.nowMs)
            sfx.play(Sfx.ERROR)
            haptics.error()
            return
        }
        selectedSlot = e.selectedSlot
        sfx.play(Sfx.SELECT, volume = 0.85f)
    }

    /** 보드의 [index] 칸 터치. 불가 칸이면 흔들림(타일 미소모·선택 유지). */
    fun onCellTap(index: Int) {
        val e = engine ?: return
        if (busy || result != null || prismPick != null) return
        if (index !in Board.COORDS.indices) return
        val coord = Board.COORDS[index]

        if (selectingScissors) {
            if (!isScissorsTarget(index)) {
                cellShake = ShakeFx(ShakeKind.CELL, index, clock.nowMs)
                sfx.play(Sfx.ERROR)
                haptics.error()
                return
            }
            // 사용 전 확인 단계: 한 번 더 누르면 화면 아래 확인 바에서 정리 여부를 고른다.
            scissorTarget = index
            sfx.play(Sfx.SELECT, volume = 0.8f, rate = 0.82f)
            haptics.place()
            return
        }

        if (selectingSunflower) {
            val move = e.useSunflower(coord)
            if (!move.accepted) {
                when (move.rejection) {
                    RejectReason.SEALED_TARGET, RejectReason.NO_STACK -> {
                        cellShake = ShakeFx(ShakeKind.CELL, index, clock.nowMs)
                        sfx.play(Sfx.ERROR)
                        haptics.error()
                    }
                    RejectReason.NO_SUNFLOWER_CHARGE -> selectingSunflower = false
                    else -> Unit
                }
                return
            }
            selectingSunflower = false
            startPlayback(e, move)
            return
        }

        if (e.selectedSlot < 0) return
        val tile = e.tray.tile(e.selectedSlot) ?: return

        // 프리즘을 빈 칸에 놓으면 색 선택 팝업을 연다.
        if (tile.isPrism && e.board.isEmpty(coord)) {
            prismPick = PrismPick(e.selectedSlot, coord)
            sfx.play(Sfx.SELECT, volume = 0.75f, rate = 1.12f)
            return
        }

        val move = e.place(coord)
        if (!move.accepted) {
            when (move.rejection) {
                RejectReason.COLOR_MISMATCH -> {
                    cellShake = ShakeFx(ShakeKind.CELL, index, clock.nowMs)
                    sfx.play(Sfx.ERROR)
                    haptics.error()
                }
                else -> Unit
            }
            return
        }
        startPlayback(e, move)
    }

    /** 프리즘 색 선택 팝업에서 색을 골랐을 때. */
    fun onPrismColorChosen(color: TileColor) {
        val e = engine ?: return
        val pick = prismPick ?: return
        if (busy || result != null) return
        prismPick = null
        val move = e.place(pick.coord, color)
        if (!move.accepted) {
            val idx = Board.INDEX[pick.coord] ?: -1
            if (idx >= 0 && move.rejection == RejectReason.COLOR_MISMATCH) {
                cellShake = ShakeFx(ShakeKind.CELL, idx, clock.nowMs)
                sfx.play(Sfx.ERROR)
                haptics.error()
            }
            return
        }
        startPlayback(e, move)
    }

    /** 프리즘 색 선택 취소(타일을 소모하지 않고 선택 유지). */
    fun cancelPrismPick() {
        if (prismPick != null) {
            prismPick = null
            sfx.play(Sfx.SELECT, volume = 0.55f, rate = 0.86f)
        }
    }

    /** 태양꽃 버튼 토글: 대상 스택을 고르는 모드로 들어가거나 나온다. */
    fun onSunflowerTap() {
        val e = engine ?: return
        if (busy || result != null || prismPick != null) return
        if (selectingSunflower) {
            selectingSunflower = false
            sfx.play(Sfx.SELECT, volume = 0.55f, rate = 0.86f)
            return
        }
        if (!e.canUseSunflower()) {
            sfx.play(Sfx.ERROR)
            haptics.error()
            return
        }
        if (selectingScissors || scissorTarget != null) {
            selectingScissors = false
            scissorTarget = null
        }
        if (e.state == GameState.TILE_SELECTED) e.clearSelection()
        selectedSlot = -1
        selectingSunflower = true
        sfx.play(Sfx.SUNFLOWER, volume = 0.62f, rate = 1.15f)
        haptics.place()
    }

    /** 보드 밖 빈 곳 터치: 선택 해제. */
    fun onBackgroundTap() {
        val e = engine ?: return
        if (busy || result != null || prismPick != null) return
        if (selectingSunflower) selectingSunflower = false
        if (selectingScissors || scissorTarget != null) {
            selectingScissors = false
            scissorTarget = null
        }
        if (e.selectedSlot >= 0) {
            e.clearSelection()
            selectedSlot = -1
        }
    }

    // ------------------------------------------------------------------
    // 부스터 (Phase 3 — 가지치기 가위 · 트레이 새로고침)
    // ------------------------------------------------------------------

    /** 가위 대상으로 고를 수 있는 칸인가(스택이 있고 봉인되지 않은 칸). */
    fun isScissorsTarget(index: Int): Boolean {
        if (cells.getOrNull(index) == null) return false
        return (seals.getOrNull(index) ?: 0) == 0
    }

    /** 가위 버튼: 대상 선택 모드 토글. */
    fun onScissorsTap() {
        val e = engine ?: return
        if (busy || result != null || prismPick != null) return
        if (selectingScissors || scissorTarget != null) {
            cancelScissors()
            return
        }
        if (e.scissorsCharges <= 0) {
            sfx.play(Sfx.ERROR)
            haptics.error()
            return
        }
        if (e.state == GameState.TILE_SELECTED) e.clearSelection()
        selectedSlot = -1
        selectingSunflower = false
        selectingScissors = true
        scissorTarget = null
        sfx.play(Sfx.SELECT, volume = 0.78f, rate = 0.8f)
        haptics.place()
    }

    /** 가위 사용 확인.
     *  스택을 통째로 비운다(이동 소모 없음). 무료 지급분을 넘으면 저장된 재고에서 1개 차감한다. */
    fun confirmScissors() {
        val e = engine ?: return
        val targetIndex = scissorTarget ?: return
        if (busy || result != null || prismPick != null) return
        val coord = Board.COORDS.getOrNull(targetIndex) ?: return
        val move = e.useScissors(coord)
        if (!move.accepted) {
            when (move.rejection) {
                RejectReason.SEALED_TARGET, RejectReason.NO_STACK -> {
                    cellShake = ShakeFx(ShakeKind.CELL, targetIndex, clock.nowMs)
                    sfx.play(Sfx.ERROR)
                    haptics.error()
                }
                RejectReason.NO_BOOSTER_CHARGE -> {
                    selectingScissors = false
                    scissorTarget = null
                    sfx.play(Sfx.ERROR)
                    haptics.error()
                }
                else -> Unit
            }
            return
        }
        if (e.scissorsUsed > freeScissors) store.spendScissor()
        selectingScissors = false
        scissorTarget = null
        startPlayback(e, move)
    }

    /** 가위 대상 선택·확인 취소(가위·이동 소모 없음). */
    fun cancelScissors() {
        if (!selectingScissors && scissorTarget == null) return
        selectingScissors = false
        scissorTarget = null
        sfx.play(Sfx.SELECT, volume = 0.55f, rate = 0.86f)
    }

    /** 트레이 새로고침 버튼: 트레이 3장을 새 타일로 즉시 교체한다(이동 소모 없음, 연달아 사용 불가). */
    fun onRefreshTap() {
        val e = engine ?: return
        if (busy || result != null || prismPick != null) return
        val move = e.useRefresh()
        if (!move.accepted) {
            // 개수 부족·직후 재사용 금지·상태 불가는 모두 가볍게 거부 피드백만 준다(자원 소모 없음).
            sfx.play(Sfx.ERROR)
            haptics.error()
            return
        }
        if (e.refreshesUsed > freeRefreshes) store.spendRefresh()
        selectingSunflower = false
        selectingScissors = false
        scissorTarget = null
        startPlayback(e, move)
    }

    // ------------------------------------------------------------------
    // 드래그 앤 드롭 (트레이 → 보드)
    // ------------------------------------------------------------------

    /** 이 슬롯의 타일을 지금 집어 들 수 있는가. */
    fun canDragTile(slot: Int): Boolean {
        val e = engine ?: return false
        if (busy || result != null || prismPick != null) return false
        if (selectingScissors || scissorTarget != null) return false
        if (slot !in 0 until Rules.TRAY_SIZE) return false
        val tile = tray.getOrNull(slot) ?: return false
        return if (tile.isPrism) Board.SIZE > 0 else e.tray.isPlayable(e.board, slot)
    }

    /** 드래그 중인 타일이 [index] 칸에 놓아질 수 있는가(호버 판정). */
    fun canDropAt(index: Int, tile: TrayTile?): Boolean {
        val e = engine ?: return false
        if (busy || result != null) return false
        if (selectingScissors || scissorTarget != null) return false
        if (tile == null) return false
        if (index !in Board.COORDS.indices) return false
        if (tile.isPrism) return true // 빈 칸은 색 선택 팝업, 기존 스택은 자동 맞춤
        val coord = Board.COORDS[index]
        val existing = e.board.colorAt(coord)
        return existing == null || existing == tile.color
    }

    /**
     * 드래그로 [slot] 타일을 [index] 칸에 놓았을 때(손을 뗐을 때 호버 칸이 유효할 때만 호출된다).
     * 성공하면 즉시 연출을 시작하고 true. 프리즘을 빈 칸에 놓으면 색 선택 팝업을 연다.
     */
    fun onDragPlace(slot: Int, index: Int): Boolean {
        val e = engine ?: return false
        if (busy || result != null || prismPick != null) return false
        if (slot !in 0 until Rules.TRAY_SIZE) return false
        val coord = Board.COORDS.getOrNull(index) ?: return false
        val tile = tray.getOrNull(slot) ?: return false
        selectingSunflower = false
        selectingScissors = false
        scissorTarget = null
        if (e.state == GameState.TILE_SELECTED) e.clearSelection()

        if (tile.isPrism && e.board.isEmpty(coord)) {
            val selected = e.select(slot) ?: return false
            selectedSlot = e.selectedSlot
            prismPick = PrismPick(slot, coord)
            sfx.play(Sfx.SELECT, volume = 0.75f, rate = 1.12f)
            return true
        }

        val move = e.place(slot, coord)
        if (!move.accepted) {
            if (move.rejection == RejectReason.COLOR_MISMATCH) {
                cellShake = ShakeFx(ShakeKind.CELL, index, clock.nowMs)
                sfx.play(Sfx.ERROR)
                haptics.error()
            }
            return false
        }
        startPlayback(e, move)
        return true
    }

    /** 드래그를 보드 밖에서 놓아 취소했을 때의 조용한 피드백. */
    fun onDragCancelled() {
        if (busy || result != null) return
        sfx.play(Sfx.SELECT, volume = 0.4f, rate = 0.8f)
    }

    private fun startPlayback(e: GameEngine, move: com.glassterra.core.MoveResult) {
        val tl = MoveTimelineBuilder.build(move.events, e.tray.tiles())
        cues = tl.cues
        nextCue = 0
        timelineTotal = tl.totalMs
        tickMs = 0L
        clearFx()
        selectedSlot = -1
        selectingSunflower = false
        selectingScissors = false
        scissorTarget = null
        prismPick = null
        busy = true
        playToken++
    }

    // ------------------------------------------------------------------
    // 타임라인 재생 (프레임 루프)
    // ------------------------------------------------------------------

    /**
     * [token] 이 최신 재생 토큰일 때만 돈다. 매 프레임 `withFrameNanos` 로 경과를 재고,
     * 그 시간을 지난 [Cue] 들을 순서대로 [applyCue] 로 반영한 뒤 [finishTimeline] 으로 끝낸다.
     */
    suspend fun runTimeline(token: Int) {
        if (!busy || token == 0 || token != playToken) return
        val startNanos = withFrameNanos { it }
        tickMs = 0L
        while (nextCue < cues.size && cues[nextCue].timeMs <= 0L) {
            applyCue(cues[nextCue])
            nextCue++
        }
        while (true) {
            val frame = withFrameNanos { it }
            if (token != playToken) return
            val elapsed = ((frame - startNanos) / 1_000_000L).coerceAtLeast(0L)
            tickMs = elapsed
            while (nextCue < cues.size && cues[nextCue].timeMs <= elapsed) {
                applyCue(cues[nextCue])
                nextCue++
            }
            if (elapsed >= timelineTotal) break
        }
        if (token != playToken) return
        // 혹시 남은 큐가 있으면 모두 반영(타임라인 길이와 마지막 큐가 어긋나도 결과를 놓치지 않는다).
        while (nextCue < cues.size) {
            applyCue(cues[nextCue])
            nextCue++
        }
        finishTimeline()
    }

    private fun applyCue(cue: Cue) {
        when (cue) {
            is Cue.PlaceStart -> {
                val idx = Board.INDEX[cue.coord] ?: return
                cells[idx] = CellView(cue.color, cue.newCount)
                // v16: 빈 칸 착지(1개) 또는 기존 스택 합체(2개 이상) — 스프링 팝 + 착지 물결 링
                val springKind = if (cue.newCount > 1) SpringKind.MERGE else SpringKind.PLACE
                pops[idx] = TileSpringFx(cue.timeMs, springKind)
                landingRings += LandingRingFx(idx, cue.color, cue.timeMs, strong = cue.newCount > 1)
                if (cue.slot in 0 until Rules.TRAY_SIZE) tray[cue.slot] = null
                movesRemaining = (movesRemaining - 1).coerceAtLeast(0)
                movesPlayed += 1
                if (cue.isPrism) {
                    // 프리즘: 무지갯빛이 선택한 색으로 물든다(v2.9 §5.1).
                    sfx.play(Sfx.PRISM, volume = 0.90f)
                    prismFx += PrismFx(idx, cue.color, cue.timeMs)
                    spawnPrismSparkles(particles, cue.coord, cue.color, cue.timeMs, rng)
                } else {
                    sfx.play(Sfx.PLACE, volume = 0.95f)
                }
                haptics.place()
            }

            is Cue.Refill -> {
                if (cue.slot in 0 until Rules.TRAY_SIZE) {
                    tray[cue.slot] = cue.tile
                    trayPops[cue.slot] = cue.timeMs
                }
            }

            is Cue.SpecialActivated -> {
                val idx = Board.INDEX[cue.coord] ?: return
                if (cue.kind == "SUNFLOWER") {
                    sunflowerFx += SunflowerFx(idx, cue.timeMs)
                    spawnSunflowerPetals(particles, cue.coord, cue.timeMs, rng)
                    sfx.play(Sfx.SUNFLOWER, volume = 0.95f)
                    haptics.explode(1)
                }
            }

            is Cue.ScissorsRemove -> {
                val idx = Board.INDEX[cue.coord] ?: return
                cells[idx] = null
                scissorsFx += ScissorsFx(idx, cue.color, cue.count, cue.timeMs)
                spawnExplosionParticles(particles, cue.coord, cue.color, cue.timeMs, rng, 1)
                floaters += FloaterFx(
                    text = "정리!",
                    sub = null,
                    cellIndex = idx,
                    color = cue.color,
                    startMs = cue.timeMs,
                )
                sfx.play(Sfx.SCISSORS, volume = 0.95f)
                haptics.place()
            }

            is Cue.RefreshTray -> {
                for (slot in 0 until Rules.TRAY_SIZE) {
                    tray[slot] = cue.tiles.getOrNull(slot)
                    trayPops[slot] = cue.timeMs + slot * 30L
                }
                refreshFlash = RefreshFlashFx(cue.timeMs)
                sfx.play(Sfx.REFRESH, volume = 0.92f)
                haptics.place()
            }

            is Cue.ExplodeStart -> {
                val idx = Board.INDEX[cue.coord] ?: return
                cells[idx] = if (cue.remaining > 0) CellView(cue.color, cue.remaining) else null
                val gained = cue.order * Rules.BASE_EXPLOSION_SCORE
                score += gained
                totalExplosions += 1
                colorExplosions[cue.color] = (colorExplosions[cue.color] ?: 0) + 1
                if (cue.order > maxChain) maxChain = cue.order

                spawnExplosionParticles(particles, cue.coord, cue.color, cue.timeMs, rng, cue.order)
                // v12: 연쇄일수록 황금/무지개 스파크를 더 선명하게 추가한다.
                spawnChainSunSparks(particles, cue.coord, cue.timeMs, rng, cue.order)
                // v16: 각진 유리 슬리버(kind 7) + 반짝이는 4각 별빛 스파클(kind 6) 폭죽
                spawnV16Sparkles(particles, cue.coord, cue.color, cue.timeMs, rng, cue.order)
                rings += RingFx(idx, cue.color, cue.timeMs, 420L + 55L * cue.order.coerceAtMost(4), cue.order)
                floaters += FloaterFx(
                    text = "+$gained",
                    sub = null,
                    cellIndex = idx,
                    color = cue.color,
                    startMs = cue.timeMs,
                    kind = FLOATER_KIND_SCORE,
                )
                // v16: 10개 폭발 순간 짧은 임팩트 플래시 + 카메라 펀치(연쇄가 오를수록 강해진다)
                impactFlash = impactFlashFor(cue.order, idx, cue.color, cue.timeMs)
                cameraPunch = cameraPunchFor(cue.order, cue.timeMs)
                // v16: 게임풍 콤보 말풍선 — 1연쇄 BLAST! · 2연쇄 2 COMBO! ✨ · 3연쇄 3 COMBO! 🌈 · 4연쇄 이상 MEGA CHAIN xN! 💎
                comboBubble = comboBubbleFor(cue.order, cue.timeMs)
                // v12: 일반 폭발은 1~2dp 쫀득한 흔들림, 2연쇄 이상은 3~5dp 탄성 흔들림 + 화면 가장자리 프리즘 플래시.
                screenShake = screenShakeFor(cue.order, cue.timeMs)
                if (cue.order >= 2) {
                    flash = FlashFx(cue.timeMs, order = cue.order)
                }

                // 연쇄 상승 차임: 연쇄 묶음에서는 폭발 순서대로 1~4단계 펜타토닉 차임이 올라간다.
                if (cue.burstSize >= 2) {
                    val chime = when (cue.order.coerceIn(1, 4)) {
                        1 -> Sfx.CHAIN1
                        2 -> Sfx.CHAIN2
                        3 -> Sfx.CHAIN3
                        else -> Sfx.CHAIN4
                    }
                    sfx.play(chime, volume = 0.80f)
                    sfx.play(Sfx.EXPLODE, volume = 0.70f, rate = 1.0f + 0.05f * (cue.order - 1).coerceAtMost(4))
                } else {
                    sfx.play(Sfx.EXPLODE, volume = 0.95f)
                }
                haptics.explode(cue.order)
            }

            is Cue.SealCrack -> {
                val idx = Board.INDEX[cue.coord] ?: return
                seals[idx] = cue.remainingHp
                sealFx += SealFx(idx, cue.timeMs, broken = false, hpAfter = cue.remainingHp)
                sfx.play(Sfx.SEAL_CRACK, volume = 0.88f)
            }

            is Cue.SealBreak -> {
                val idx = Board.INDEX[cue.coord] ?: return
                seals[idx] = 0
                sealFx += SealFx(idx, cue.timeMs, broken = true, hpAfter = 0)
                sealsBroken += 1
                sfx.play(Sfx.SEAL_BREAK, volume = 0.95f)
                spawnPrismSparkles(particles, cue.coord, TileColor.BLUE, cue.timeMs, rng)
                floaters += FloaterFx(
                    text = "봉인 해제!",
                    sub = null,
                    cellIndex = idx,
                    color = TileColor.BLUE,
                    startMs = cue.timeMs,
                )
            }

            is Cue.RippleStart -> {
                val from = Board.INDEX[cue.from] ?: return
                val to = Board.INDEX[cue.to] ?: return
                ripples += RippleFx(from, to, cue.color, cue.timeMs, Timing.RIPPLE_MS)
            }

            is Cue.RippleArrive -> {
                val idx = Board.INDEX[cue.to] ?: return
                cells[idx] = CellView(cue.color, cue.newCount)
                // v16: +1 을 받는 타일이 함께 톡 튀고(스프링) 물결 링 + 선명한 `+1` 플로팅 숫자가 뜬다.
                pops[idx] = TileSpringFx(cue.timeMs, SpringKind.RIPPLE)
                landingRings += LandingRingFx(idx, cue.color, cue.timeMs, strong = true)
                floaters += FloaterFx(
                    text = "+1",
                    sub = null,
                    cellIndex = idx,
                    color = cue.color,
                    startMs = cue.timeMs,
                    kind = FLOATER_KIND_PLUS_ONE,
                )
                sfx.play(Sfx.RIPPLE, volume = 0.6f, rate = 1.0f + 0.04f * (cue.newCount - 9).coerceAtMost(3))
            }

            is Cue.ChainStart -> {
                // v16: 연쇄 요약 배너 대신 콤보 말풍선에 점수(+600)를 채워 넣는다.
                val prev = comboBubble
                comboBubble = if (prev != null && cue.timeMs >= prev.startMs && cue.timeMs - prev.startMs <= prev.durationMs) {
                    prev.copy(scoreGained = cue.scoreGained)
                } else {
                    comboBubbleFor(cue.burstSize, cue.timeMs, scoreGained = cue.scoreGained)
                }
                chainBursts += 1
                haptics.chain(cue.burstSize)
                bgm?.duck()
                if (sunflowerEnabled) {
                    // 엔진과 같은 규칙으로 HUD 에너지·태양꽃 타일을 미리 반영한다(끝나면 엔진 값으로 동기화).
                    sunflowerEnergy += Rules.SUNFLOWER_ENERGY_PER_CHAIN
                    while (sunflowerEnergy >= Rules.SUNFLOWER_CHARGE_COST &&
                        sunflowerCharges < Rules.SUNFLOWER_MAX_CHARGES
                    ) {
                        sunflowerEnergy -= Rules.SUNFLOWER_CHARGE_COST
                        sunflowerCharges += 1
                        sfx.play(Sfx.STAR, volume = 0.7f, rate = 1.08f)
                    }
                }
            }

            is Cue.Clear -> {
                val cfg = config ?: return
                recordRunStats()
                val data = cue.result
                score = data.finalScore
                movesRemaining = data.movesRemaining
                if (cfg.isDaily) {
                    val date = cfg.dailyDate ?: return
                    val before = store.dailyBestScore(date)
                    val outcome = store.recordDailyClear(date, data.stars, data.finalScore)
                    val unlockedNow = store.drainPendingAchievements()
                    result = StageResult.Cleared(
                        data = data,
                        config = cfg,
                        previousBest = before,
                        newBest = data.finalScore > before,
                        firstClear = outcome.firstToday,
                        restoredStep = -1,
                        daily = outcome,
                        dailyAlreadyCleared = !outcome.firstToday,
                        newAchievements = unlockedNow,
                        revivesUsed = engine?.revivesUsed ?: 0,
                    )
                } else {
                    val before = store.bestScore(data.stage)
                    val firstClear = engine?.firstClear ?: false
                    val restoredStep = store.recordClear(
                        stage = data.stage,
                        stars = data.stars,
                        finalScore = data.finalScore,
                        droplets = data.droplets,
                        seeds = data.seeds,
                        bonusScissors = if (firstClear) cfg.scissorReward else 0,
                        bonusRefreshes = if (firstClear) cfg.refreshReward else 0,
                    )
                    val unlockedNow = store.drainPendingAchievements()
                    result = StageResult.Cleared(
                        data = data,
                        config = cfg,
                        previousBest = before,
                        newBest = data.finalScore > before,
                        firstClear = firstClear,
                        restoredStep = restoredStep,
                        newAchievements = unlockedNow,
                        revivesUsed = engine?.revivesUsed ?: 0,
                    )
                }
                sfx.play(Sfx.CLEAR, volume = 0.95f)
                haptics.clear()
                bgm?.unduck()
            }

            is Cue.Fail -> {
                val cfg = config ?: return
                recordRunStats()
                result = StageResult.Failed(
                    data = cue.result,
                    config = cfg,
                    newAchievements = store.drainPendingAchievements(),
                )
                sfx.play(Sfx.FAIL, volume = 0.9f)
                haptics.fail()
                bgm?.unduck()
            }
        }
    }

    private fun finishTimeline() {
        busy = false
        selectedSlot = -1
        selectingSunflower = false
        // R2: 화면에 남아 있는 파편·반짝임·콤보 말풍선을 여운 스냅샷으로 넘겨 0.45~0.7초 자연스럽게 잦아들게 한다.
        val ag = buildAfterglow(
            id = ++afterglowSeq,
            endTick = tickMs,
            startWallMs = clock.nowMs,
            particles = particles.toList(),
            floaters = floaters.toList(),
            rings = rings.toList(),
            landingRings = landingRings.toList(),
            comboBubble = comboBubble,
            flash = flash,
            impactFlash = impactFlash,
        )
        clearFx()
        afterglow = ag
        tickMs = 0L
        engine?.let { e ->
            // 마지막 화면을 엔진의 최종 상태와 정확히 맞춘다(안전망).
            syncBoardFromEngine(e)
            selectedSlot = -1
        }
        bgm?.unduck()
    }

    // ------------------------------------------------------------------
    // 판 기록·업적·이어하기 (Phase 4)
    // ------------------------------------------------------------------

    /** 이번 판에서 아직 반영하지 않은 폭발 횟수·최고 연쇄를 저장소에 누적한다(업적 판정용). */
    private fun recordRunStats() {
        val e = engine ?: return
        val delta = (e.totalExplosions - statsRecordedExplosions).coerceAtLeast(0)
        if (delta > 0 || e.maxChain > 0) {
            statsRecordedExplosions = e.totalExplosions
            store.recordRunStats(delta, e.maxChain)
        }
    }

    /** 지금 실패 팝업에서 이어하기(물방울 [Rules.REVIVE_DROPLETS]개 → 이동 +3, 판당 1회)를 쓸 수 있는가. */
    fun canRevive(): Boolean {
        val e = engine ?: return false
        val failed = result as? StageResult.Failed ?: return false
        return failed.data.reason == FailReason.MOVES_EXHAUSTED &&
            e.canRevive() &&
            store.droplets() >= Rules.REVIVE_DROPLETS
    }

    /** 이어하기가 이미 이번 판에서 쓰였는가. */
    fun reviveAlreadyUsed(): Boolean = (engine?.revivesUsed ?: 0) >= Rules.REVIVE_MAX_PER_GAME

    /**
     * 실패 이어하기(Phase 4): 물방울 [Rules.REVIVE_DROPLETS]개를 내고 이동 [Rules.REVIVE_MOVES]회를 더 받아
     * 같은 판을 계속한다(판당 1회). 보드 막힘 실패는 이어할 수 없다.
     */
    fun reviveWithDroplets(): Boolean {
        val e = engine ?: return false
        if (busy || prismPick != null) return false
        if (!canRevive()) return false
        if (!store.spendDroplets(Rules.REVIVE_DROPLETS)) return false
        if (!e.revive()) return false
        result = null
        selectedSlot = -1
        selectingSunflower = false
        selectingScissors = false
        scissorTarget = null
        clearFx()
        tickMs = 0L
        busy = false
        syncBoardFromEngine(e)
        selectedSlot = -1
        playToken++
        sfx.play(Sfx.REVIVE, volume = 0.95f)
        haptics.clear()
        bgm?.unduck()
        return true
    }

    // ------------------------------------------------------------------
    // HUD 도우미
    // ------------------------------------------------------------------

    /** 목표 하나의 현재 진행 값(화면에 보이는 수치 기준). */
    fun goalCurrent(goal: Goal): Int = when (goal.type) {
        GoalType.TOTAL_EXPLOSIONS -> totalExplosions
        GoalType.COLOR_EXPLOSIONS -> colorExplosions[goal.color] ?: 0
        GoalType.CHAIN_BURSTS -> chainBursts
        GoalType.MAX_CHAIN -> maxChain
        GoalType.SCORE -> score
        GoalType.SEAL_BREAKS -> sealsBroken
    }

    fun isPlaceable(index: Int, color: TileColor): Boolean {
        val c = cells.getOrNull(index) ?: return true
        return c.color == color
    }

    /** 지금 선택된 타일이 [index] 칸에 놓아질 수 있는가(프리즘은 모든 칸). */
    fun isPlaceableForSelected(index: Int): Boolean {
        val tile = selectedTile() ?: return false
        if (tile.isPrism) return true
        return isPlaceable(index, tile.color!!)
    }

    /** 태양꽃 타깃으로 고를 수 있는 칸인가(스택이 있고 봉인되지 않은 칸). */
    fun isSunflowerTarget(index: Int): Boolean {
        if (cells.getOrNull(index) == null) return false
        return (seals.getOrNull(index) ?: 0) == 0
    }

    fun placeableCount(color: TileColor): Int {
        var n = 0
        for (i in cells.indices) if (isPlaceable(i, color)) n++
        return n
    }

    fun selectedTile(): TrayTile? {
        val slot = selectedSlot
        if (slot !in 0 until Rules.TRAY_SIZE) return null
        return tray.getOrNull(slot)
    }

    fun selectedColor(): TileColor? = selectedTile()?.color

    /** 재시작 버튼·뒤로가기 등 UI 동작 소리. */
    fun clickSound() = sfx.play(Sfx.SELECT, volume = 0.7f)

    /** 지금 보드에서 가장 큰 스택 수량(스포트라이트 완료 판정용). */
    fun maxCellCount(): Int = cells.maxOfOrNull { it?.count ?: 0 } ?: 0

    /** R2: 스테이지 1~3 스포트라이트 가이드 진행 스냅샷. */
    fun guideProgress(): GuideProgress = GuideProgress(
        movesPlayed = movesPlayed,
        explosions = totalExplosions,
        chainBursts = chainBursts,
        maxCount = maxCellCount(),
    )

    /** 다음 스테이지로(마지막이거나 일일 도전이면 null). R2 1차 슬라이스에서는 스테이지 1~10 밖으로 넘어가지 않는다. */
    fun nextStageOrNull(): Int? {
        if (isDaily) return null
        val next = stageIndex + 1
        if (next !in stages.indices) return null
        return if (stages[next].stage <= VerticalSlice.VISIBLE_STAGE_COUNT) next else null
    }

    fun cellCoordForShake(index: Int): HexCoord? = Board.COORDS.getOrNull(index)
}
