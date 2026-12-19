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
import com.glassterra.app.audio.Haptics
import com.glassterra.app.audio.Sfx
import com.glassterra.app.audio.SfxPlayer
import com.glassterra.core.Board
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
import kotlin.math.cos
import kotlin.math.sin
import java.util.Random

/**
 * 한 판(스테이지 플레이)의 모든 상태를 들고 있는 컨트롤러.
 *
 * - 규칙은 `core` 의 [GameEngine] 이 단독으로 판정한다(배치 성공/거부, 폭발, 클리어·실패).
 * - 화면([cells], [tray], [score], 목표 진행도 …)은 엔진 결과를 [MoveTimelineBuilder] 가 푼
 *   연출 큐([Cue])를 따라 [runTimeline] 프레임 루프가 하나씩 반영한다.
 *   즉, 엔진은 이미 최종 상태지만 화면은 v2.9 타이밍(배치→폭발→파문→연쇄)대로 재생된다.
 */
class GameSession(
    val store: ProgressStore,
    val sfx: SfxPlayer,
    val haptics: Haptics,
) {
    lateinit var clock: FrameClock

    val stages: List<StageConfig> = StageCatalog.loadDefault()

    var config by mutableStateOf<StageConfig?>(null)
        private set
    var stageIndex by mutableIntStateOf(-1)
        private set

    private var engine: GameEngine? = null

    // ---- 화면에 보이는 상태 ----
    val cells = mutableStateListOf<CellView?>()
    val tray = mutableStateListOf<TileColor?>()

    var selectedSlot by mutableIntStateOf(-1)
        private set
    var busy by mutableStateOf(false)
        private set

    /** 타임라인 재생을 시작할 때마다 증가. GameScreen 의 LaunchedEffect 키. */
    var playToken by mutableIntStateOf(0)
        private set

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
    val colorExplosions = mutableStateMapOf<TileColor, Int>()

    var result by mutableStateOf<StageResult?>(null)
        private set

    // ---- 연출 효과 ----
    val pops = mutableStateMapOf<Int, Long>()      // 보드 칸 index → 시작 tickMs
    val trayPops = mutableStateMapOf<Int, Long>()  // 트레이 slot → 시작 tickMs
    val ripples = mutableStateListOf<RippleFx>()
    val particles = mutableStateListOf<ParticleFx>()
    val floaters = mutableStateListOf<FloaterFx>()
    var banner by mutableStateOf<ChainBannerFx?>(null)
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

    // ------------------------------------------------------------------
    // 스테이지 시작 / 재시작
    // ------------------------------------------------------------------

    fun startStage(index: Int) {
        val cfg = stages.getOrNull(index) ?: return
        begin(cfg, index, newSeed())
    }

    fun restart() {
        val cfg = config ?: return
        sfx.play(Sfx.SELECT, volume = 0.7f)
        begin(cfg, stageIndex, newSeed())
    }

    private fun newSeed(): Long = System.nanoTime() * 0x9E3779B9L + rng.nextLong()

    private fun begin(cfg: StageConfig, index: Int, seed: Long) {
        val e = GameEngine(cfg, seed, firstClear = !store.isCleared(cfg.stage))
        engine = e
        config = cfg
        stageIndex = index
        cues = emptyList()
        nextCue = 0
        timelineTotal = 0L
        tickMs = 0L
        busy = false
        selectedSlot = -1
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
        for (c in e.board.cells()) {
            val s = c.stack
            cells += if (s == null) null else CellView(s.color, s.count)
        }
        tray.clear()
        for (i in 0 until Rules.TRAY_SIZE) tray += e.tray[i]
        movesRemaining = e.movesRemaining
        score = e.finalScore ?: e.score
        totalExplosions = e.totalExplosions
        chainBursts = e.chainBursts
        maxChain = e.maxChain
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
        banner = null
        flash = null
        cellShake = null
        trayShake = null
    }

    // ------------------------------------------------------------------
    // 입력 (트레이·보드 터치)
    // ------------------------------------------------------------------

    /** 트레이 슬롯 선택/해제. 놓을 칸이 없는 타일이면 흔들림 피드백(선택 불가). */
    fun onTrayTap(slot: Int) {
        val e = engine ?: return
        if (busy || result != null) return
        if (slot !in 0 until Rules.TRAY_SIZE) return
        if (tray.getOrNull(slot) == null) return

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
        if (busy || result != null) return
        if (index !in Board.COORDS.indices) return
        if (e.selectedSlot < 0) return

        val coord = Board.COORDS[index]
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

    /** 보드 밖 빈 곳 터치: 선택 해제. */
    fun onBackgroundTap() {
        val e = engine ?: return
        if (busy || result != null) return
        if (e.selectedSlot >= 0) {
            e.clearSelection()
            selectedSlot = -1
        }
    }

    private fun startPlayback(e: GameEngine, move: com.glassterra.core.MoveResult) {
        val tl = MoveTimelineBuilder.build(move.events, e.tray.colors())
        cues = tl.cues
        nextCue = 0
        timelineTotal = tl.totalMs
        tickMs = 0L
        clearFx()
        selectedSlot = -1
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
                pops[idx] = cue.timeMs
                if (cue.slot in 0 until Rules.TRAY_SIZE) tray[cue.slot] = null
                movesRemaining = (movesRemaining - 1).coerceAtLeast(0)
                sfx.play(Sfx.PLACE, volume = 0.95f)
                haptics.place()
            }

            is Cue.Refill -> {
                if (cue.slot in 0 until Rules.TRAY_SIZE) {
                    tray[cue.slot] = cue.color
                    trayPops[cue.slot] = cue.timeMs
                }
            }

            is Cue.ExplodeStart -> {
                val idx = Board.INDEX[cue.coord] ?: return
                cells[idx] = if (cue.remaining > 0) CellView(cue.color, cue.remaining) else null
                val gained = cue.order * Rules.BASE_EXPLOSION_SCORE
                score += gained
                totalExplosions += 1
                colorExplosions[cue.color] = (colorExplosions[cue.color] ?: 0) + 1
                if (cue.order > maxChain) maxChain = cue.order

                spawnExplosionParticles(particles, cue.coord, cue.color, cue.timeMs, rng)
                floaters += FloaterFx(
                    text = "+$gained",
                    sub = if (cue.order >= 2) "${cue.order}연쇄!" else null,
                    cellIndex = idx,
                    color = cue.color,
                    startMs = cue.timeMs,
                )
                if (cue.order >= 2) flash = FlashFx(cue.timeMs)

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

            is Cue.RippleStart -> {
                val from = Board.INDEX[cue.from] ?: return
                val to = Board.INDEX[cue.to] ?: return
                ripples += RippleFx(from, to, cue.color, cue.timeMs, Timing.RIPPLE_MS)
            }

            is Cue.RippleArrive -> {
                val idx = Board.INDEX[cue.to] ?: return
                cells[idx] = CellView(cue.color, cue.newCount)
                pops[idx] = cue.timeMs
                sfx.play(Sfx.RIPPLE, volume = 0.6f, rate = 1.0f + 0.04f * (cue.newCount - 9).coerceAtMost(3))
            }

            is Cue.ChainStart -> {
                banner = ChainBannerFx(cue.burstSize, cue.scoreGained, cue.timeMs, Timing.CHAIN_BANNER_MS + 140L)
                chainBursts += 1
                haptics.chain(cue.burstSize)
            }

            is Cue.Clear -> {
                val cfg = config ?: return
                val data = cue.result
                val before = store.bestScore(data.stage)
                store.recordClear(data.stage, data.stars, data.finalScore, data.droplets, data.seeds)
                score = data.finalScore
                movesRemaining = data.movesRemaining
                result = StageResult.Cleared(
                    data = data,
                    config = cfg,
                    previousBest = before,
                    newBest = data.finalScore > before,
                    firstClear = engine?.firstClear ?: false,
                )
                sfx.play(Sfx.CLEAR, volume = 0.95f)
                haptics.clear()
            }

            is Cue.Fail -> {
                val cfg = config ?: return
                result = StageResult.Failed(data = cue.result, config = cfg)
                sfx.play(Sfx.FAIL, volume = 0.9f)
                haptics.fail()
            }
        }
    }

    private fun finishTimeline() {
        busy = false
        selectedSlot = -1
        clearFx()
        tickMs = 0L
        engine?.let { e ->
            // 마지막 화면을 엔진의 최종 상태와 정확히 맞춘다(안전망).
            syncBoardFromEngine(e)
        }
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
    }

    fun isPlaceable(index: Int, color: TileColor): Boolean {
        val c = cells.getOrNull(index) ?: return true
        return c.color == color
    }

    fun placeableCount(color: TileColor): Int {
        var n = 0
        for (i in cells.indices) if (isPlaceable(i, color)) n++
        return n
    }

    fun selectedColor(): TileColor? {
        val slot = selectedSlot
        if (slot !in 0 until Rules.TRAY_SIZE) return null
        return tray.getOrNull(slot)
    }

    /** 재시작 버튼·뒤로가기 등 UI 동작 소리. */
    fun clickSound() = sfx.play(Sfx.SELECT, volume = 0.7f)

    /** 다음 스테이지로(마지막이면 목록으로). GameScreen 팝업 버튼에서 호출. */
    fun nextStageOrNull(): Int? {
        val next = stageIndex + 1
        return if (next in stages.indices) next else null
    }

    fun cellCoordForShake(index: Int): HexCoord? = Board.COORDS.getOrNull(index)
}
