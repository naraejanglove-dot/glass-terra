package com.glassterra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassterra.app.audio.Sfx
import com.glassterra.app.game.FrameClock
import com.glassterra.app.game.GameSession
import com.glassterra.app.game.cameraPunchScale
import com.glassterra.app.game.screenShakeOffset
import com.glassterra.app.meta.GuideCell
import com.glassterra.app.meta.GuideHint
import com.glassterra.app.meta.SpotlightGuide
import com.glassterra.app.meta.SpotlightStep
import com.glassterra.core.Board
import com.glassterra.core.Rules
import com.glassterra.core.TileColor
import com.glassterra.core.TrayTile
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 플레이 화면: 상단(스테이지·목표·이동·점수·사운드 토글) → 힌트 → 보드 Canvas → 트레이(+태양꽃 버튼) → 결과 팝업.
 *
 * 드래그 앤 드롭: 트레이에서 타일을 끌면 손가락 위로 살짝 띄운 고스트 타일이 따라오고(손가락에 가리지 않게),
 * 보드의 유효한 칸이 하이라이트+미리보기로 빛난다. 보드 밖에서 놓으면 조용히 취소된다.
 * 탭-선택 후 칸 탭 배치도 그대로 동작한다.
 */
@Composable
fun GameScreen(
    session: GameSession,
    clock: FrameClock,
    onExit: () -> Unit,
    onOpenHelp: () -> Unit = {},
    onOpenGreenhouse: () -> Unit = {},
) {
    val config = session.config ?: return

    // 배치 결과(연출 큐)를 프레임 루프로 재생한다. 새 배치/재시작마다 토큰이 바뀐다.
    LaunchedEffect(session.playToken) {
        session.runTimeline(session.playToken)
    }

    // ---- 드래그 앤 드롭 좌표 (모두 이 화면 루트 Box 기준 픽셀) ----
    val density = LocalDensity.current
    val drag = remember { DragState() }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var boardOrigin by remember { mutableStateOf(Offset.Zero) }
    var boardSize by remember { mutableStateOf(IntSize.Zero) }
    var trayOrigin by remember { mutableStateOf(Offset.Zero) }
    var traySize by remember { mutableStateOf(IntSize.Zero) }
    var comboBandCenter by remember { mutableStateOf(Offset.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }

    fun geom(): BoardGeom = BoardGeom.of(boardSize.width.toFloat().coerceAtLeast(1f), boardSize.height.toFloat().coerceAtLeast(1f))

    fun liftPx(): Float {
        val g = geom()
        // 손가락에 가리지 않도록 보드 칸 반지름의 약 2배 + 여유를 위로 띄운다.
        return g.r * 2.05f + with(density) { 24.dp.toPx() }
    }

    fun updateHover() {
        if (!drag.active) return
        val g = geom()
        val local = Offset(drag.ghostX - boardOrigin.x, drag.ghostY - boardOrigin.y)
        val idx = if (boardSize.width > 0 && local.x in 0f..boardSize.width.toFloat() && local.y in 0f..boardSize.height.toFloat()) g.hit(local) else -1
        val valid = idx >= 0 && session.canDropAt(idx, drag.tile)
        drag.setHover(idx, valid)
    }

    fun startDrag(slot: Int, localX: Float, localY: Float) {
        val tile = session.tray.getOrNull(slot) ?: return
        val fx = trayOrigin.x + localX
        val fy = trayOrigin.y + localY
        val lift = liftPx()
        drag.begin(slot, tile, fx, fy, fx, fy - lift)
        updateHover()
        session.sfx.play(Sfx.SELECT, volume = 0.75f, rate = 1.12f)
        session.haptics.place()
    }

    fun moveDrag(localX: Float, localY: Float) {
        if (!drag.active) return
        val fx = trayOrigin.x + localX
        val fy = trayOrigin.y + localY
        val lift = liftPx()
        drag.move(fx, fy, fx, fy - lift)
        updateHover()
    }

    fun endDrag() {
        if (!drag.active) return
        val slot = drag.slot
        val idx = drag.hoverIndex
        val ok = drag.hoverValid && idx >= 0
        drag.end()
        if (ok) {
            session.onDragPlace(slot, idx)
        } else {
            session.onDragCancelled()
        }
    }

    val shakePx: (Float) -> Float = { dp -> with(density) { dp.dp.toPx() } }

    // ---- R2: 스테이지 1~3 인게임 손가락 스포트라이트 가이드 ----
    val store = session.store
    val storeVersion = store.version
    val guideStage = if (session.isDaily) -1 else config.stage
    val guideProgress = session.guideProgress()
    LaunchedEffect(guideStage, guideProgress, storeVersion) {
        if (guideStage in 1..SpotlightGuide.GUIDE_MAX_STAGE && !session.isDaily) {
            for (step in SpotlightStep.forStage(guideStage)) {
                if (SpotlightGuide.isStepSatisfied(step, guideProgress) && !store.isSpotlightDone(step.key)) {
                    store.markSpotlightDone(step.key)
                }
            }
        }
    }
    val guideStep: SpotlightStep? = if (
        SpotlightGuide.appliesTo(guideStage, session.isDaily, store.spotlightSkipped)
    ) {
        SpotlightGuide.nextPending(guideStage, { store.isSpotlightDone(it) }, guideProgress)
    } else null
    val guideHint = if (guideStep != null) {
        SpotlightGuide.hintFor(
            guideStep,
            session.tray.toList(),
            session.cells.map { c -> c?.let { GuideCell(it.color, it.count) } },
        )
    } else null
    fun finishGuideOnLeave() {
        if (guideStage in 1..SpotlightGuide.GUIDE_MAX_STAGE && !session.isDaily) {
            store.markSpotlightStageDone(guideStage)
        }
    }

    // R2: 여운(afterglow)이 끝나면 상태를 비운다 — 그리기만 하고 입력은 막지 않는다.
    val afterglowNow = session.afterglow
    LaunchedEffect(afterglowNow?.id) {
        val ag = afterglowNow ?: return@LaunchedEffect
        val remain = (ag.startWallMs + ag.durationMs) - clock.nowMs
        if (remain > 0) delay(remain + 16L)
        session.clearAfterglow(ag.id)
    }

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                rootOrigin = it.positionInRoot()
                rootSize = it.size
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // v12: 화면 미세 흔들림 — 일반 폭발 1~2dp(120ms), 2연쇄 이상 3~5dp 탄성 흔들림(220ms)
                // v16: 흔들림·카메라 펀치를 벽시계가 아니라 타임라인 tick(session.tickMs)과 비교해 실제로 움직이게 수정.
                .graphicsLayer {
                    val off = screenShakeOffset(session.screenShake, session.tickMs)
                    val punch = cameraPunchScale(session.cameraPunch, session.tickMs)
                    translationX = shakePx(off.dxDp)
                    translationY = shakePx(off.dyDp)
                    scaleX = punch
                    scaleY = punch
                }
                .padding(horizontal = 12.dp),
        ) {
            Spacer(Modifier.height(6.dp))

            // ---- 상단 바 (v2.2 유리 + 오크 헤더) ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .creamPanel(
                        corner = 18.dp,
                        accent = R2.Gold,
                        accentAlpha = 0.88f,
                        oakRim = true,
                        oakWidth = 3.dp,
                        elevation = 6.dp,
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassIconButton(
                    icon = IconKind.BACK,
                    size = 36.dp,
                    light = true,
                    onClick = {
                        session.clickSound()
                        finishGuideOnLeave()
                        onExit()
                    },
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (session.isDaily) "DAILY · ${config.dailyDate}" else "STAGE ${config.stage}",
                        color = R2.Emerald,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = if (session.isDaily) 0.8.sp else 1.6.sp,
                        maxLines = 1,
                    )
                    // v12: 실기기에서 `일일 도전 · 가...` 로 잘리던 헤더 제목 수정 —
                    // 제목은 짧은 `일일 도전` 한 줄(절대 `...` 없음)로 두고, 긴 템플릿 부제는 아래 보조 줄(최대 2줄)로 내렸다.
                    Text(
                        text = if (session.isDaily) dailyHeaderTitle() else config.title,
                        color = R2.Ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                    )
                    if (session.isDaily) {
                        Text(
                            text = config.subtitle,
                            color = R2.InkSoft,
                            fontSize = DAILY_HEADER_SUBTITLE_FONT_SP.sp,
                            lineHeight = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = DAILY_HEADER_SUBTITLE_MAX_LINES,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                GlassIconButton(
                    icon = IconKind.HELP,
                    size = 34.dp,
                    highlighted = true,
                    light = true,
                    contentDescription = "게임 설명",
                    onClick = {
                        session.clickSound()
                        onOpenHelp()
                    },
                )
                Spacer(Modifier.width(4.dp))
                GlassIconButton(
                    icon = IconKind.RESTART,
                    size = 34.dp,
                    light = true,
                    contentDescription = "다시 시작",
                    onClick = { session.restart() },
                )
            }

            Spacer(Modifier.height(6.dp))

            // ---- v13 미니멀 HUD: 아이콘 목표 배지(💥 0/2 · 🌈 0/2) + 남은 이동 + 점수 ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                GoalBadges(session = session, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(6.dp))
                Row(
                    modifier = Modifier
                        .creamChip(
                            corner = 50.dp,
                            accent = R2.Gold,
                            top = R2.CreamHi,
                            bottom = R2.CreamLow,
                            accentAlpha = 0.86f,
                        )
                        .semantics { contentDescription = "남은 이동 ${session.movesRemaining}" }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${session.movesRemaining}",
                        color = if (session.movesRemaining <= 3) Color(0xFFB03A2C) else R2.Ink,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "이동",
                        color = R2.InkSoft,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
                Row(
                    modifier = Modifier
                        .creamChip(
                            corner = 50.dp,
                            accent = R2.Gold,
                            top = R2.CreamHi,
                            bottom = R2.CreamLow,
                            accentAlpha = 0.86f,
                        )
                        .semantics { contentDescription = "점수 ${session.score}" }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("💎", fontSize = 12.sp, maxLines = 1)
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = formatScore(session.score),
                        color = Sunlit.GoldText,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                    )
                }
            }

            // ---- R2: 콤보 전용 띠 (보드 밖 — 타일을 가리지 않는다) ----
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .onGloballyPositioned { coords ->
                        comboBandCenter = coords.positionInRoot() - rootOrigin + Offset(coords.size.width / 2f, coords.size.height / 2f)
                    },
                contentAlignment = Alignment.Center,
            ) {}

            // ---- 보드 ----
            BoardCanvas(
                session = session,
                clock = clock,
                drag = drag,
                onLocated = { coords ->
                    boardOrigin = coords.positionInRoot() - rootOrigin
                    boardSize = coords.size
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 2.dp),
            )

            // ---- 부스터 바 / 가위 사용 확인 바 (Phase 3) ----
            if (session.scissorTarget != null) {
                ScissorConfirmBar(
                    session = session,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                )
            } else {
                BoosterBar(
                    session = session,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                )
            }
            Spacer(Modifier.height(6.dp))

            // ---- 하단: (태양꽃 버튼) + 트레이 3칸 ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(98.dp)
                    .padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (session.sunflowerEnabled) {
                    SunflowerButton(
                        session = session,
                        clock = clock,
                        modifier = Modifier
                            .width(76.dp)
                            .height(90.dp),
                        onClick = { session.onSunflowerTap() },
                    )
                    Spacer(Modifier.width(6.dp))
                }
                TrayCanvas(
                    session = session,
                    clock = clock,
                    drag = drag,
                    onDragStart = { slot, x, y -> startDrag(slot, x, y) },
                    onDragMove = { x, y -> moveDrag(x, y) },
                    onDragEnd = { endDrag() },
                    onDragCancel = { drag.end() },
                    onLocated = { coords ->
                        trayOrigin = coords.positionInRoot() - rootOrigin
                        traySize = coords.size
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(94.dp),
                )
            }
            Spacer(Modifier.height(2.dp))
        }

        // ---- v12: 연쇄 화면 가장자리 햇살/프리즘 글로우 플래시 (2연쇄 이상, R2: 여운까지 이어서) ----
        val liveFlash = session.flash
        val agState = session.afterglow
        ComboEdgeFlash(
            flash = liveFlash ?: agState?.flash,
            tickMs = {
                val a = session.afterglow
                if (session.flash == null && a != null) a.tickAt(clock.nowMs) else session.tickMs
            },
            modifier = Modifier.fillMaxSize(),
        )

        // ---- v16 게임풍 콤보 말풍선 — R2: 보드 위 전용 띠에 띄우고, 타임라인 뒤에는 여운으로 이어서 사라진다 ----
        val liveBubble = session.comboBubble
        ComboBubbleOverlay(
            bubble = liveBubble ?: agState?.comboBubble,
            boardGeom = geom(),
            boardOrigin = boardOrigin,
            tickMs = {
                val a = session.afterglow
                if (session.comboBubble == null && a != null) a.tickAt(clock.nowMs) else session.tickMs
            },
            anchorCenter = if (comboBandCenter != Offset.Zero) comboBandCenter else null,
            compact = true,
            modifier = Modifier.fillMaxSize(),
        )

        // ---- 드래그 고스트 타일 (손가락 위로 띄워서 보여 준다) ----
        if (drag.active) {
            val g = geom()
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                val tile = drag.tile ?: return@Canvas
                val tileColor: TileColor? = tile.color
                val now = clock.nowMs
                val ambient = now / 1000f
                val cx = drag.ghostX
                val cy = drag.ghostY + sin(ambient * 6f) * 2.dp.toPx()
                val r = g.r * 1.16f
                val overBoard = drag.hoverIndex >= 0
                val glow = if (overBoard && drag.hoverValid) 0.55f + 0.25f * sin(ambient * 8f) else 0.25f
                // 떠 있는 느낌의 부드러운 그림자와 빛무리
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent),
                        center = Offset(cx, cy + r * 1.15f),
                        radius = r * 1.2f,
                    ),
                    radius = r * 1.2f,
                    center = Offset(cx, cy + r * 1.15f),
                )
                val halo = if (tile.isPrism) Color(0xFFFFF3C8) else (tile.color?.palette()?.glow ?: Color.White)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(halo.copy(alpha = 0.34f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = r * 1.55f,
                    ),
                    radius = r * 1.55f,
                    center = Offset(cx, cy),
                )
                if (tile.isPrism || tileColor == null) {
                    drawPrismGem(Offset(cx, cy), r, scale = 1.05f, alpha = 0.98f, glow = glow, ambient = ambient)
                } else {
                    drawGem(
                        center = Offset(cx, cy),
                        r = r,
                        color = tileColor,
                        count = 1,
                        scale = 1.05f,
                        alpha = 0.98f,
                        showCount = false,
                        glow = glow,
                        glowColor = if (drag.hoverIndex >= 0 && !drag.hoverValid) GT.Warning else tileColor.palette().glow,
                        ambient = ambient,
                    )
                    // 끌고 있는 타일에도 작은 '+' 표시
                    drawOutlinedText(
                        text = "+1",
                        cx = cx + r * 0.62f,
                        cy = cy - r * 0.62f,
                        sizePx = r * 0.42f,
                        fill = Color.White.copy(alpha = 0.95f),
                        strokeWidthPx = r * 0.11f,
                    )
                }
                // 손가락 위치에서 타일로 이어지는 은은한 빛줄기
                if (drag.fingerY - drag.ghostY > 4f) {
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(halo.copy(alpha = 0.05f), halo.copy(alpha = 0.28f)),
                            start = Offset(drag.fingerX, drag.fingerY),
                            end = Offset(cx, cy),
                        ),
                        start = Offset(drag.fingerX, drag.fingerY),
                        end = Offset(cx, cy),
                        strokeWidth = 3.dp.toPx(),
                    )
                }
            }
        }

        // ---- R2: 스테이지 1~3 손가락 스포트라이트 가이드 (입력을 막지 않는 반투명 오버레이) ----
        if (guideHint != null && !session.busy && session.result == null && comboBandCenter != Offset.Zero) {
            SpotlightGuideOverlay(
                hint = guideHint,
                boardOrigin = boardOrigin,
                boardSize = boardSize,
                trayOrigin = trayOrigin,
                traySize = traySize,
                rootSize = rootSize,
                clock = clock,
                onSkip = {
                    session.clickSound()
                    finishGuideOnLeave()
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // ---- 프리즘 색 선택 팝업 ----
        session.prismPick?.let { pick ->
            PrismColorPicker(
                onPick = { color -> session.onPrismColorChosen(color) },
                onCancel = { session.cancelPrismPick() },
            )
        }

        // ---- 클리어 / 실패 팝업 ----
        session.result?.let { res ->
            ResultOverlay(
                result = res,
                session = session,
                clock = clock,
                onNext = {
                    val next = session.nextStageOrNull()
                    session.clickSound()
                    finishGuideOnLeave()
                    if (next != null) session.startStage(next) else onExit()
                },
                onRetry = { session.restart() },
                onExit = {
                    session.clickSound()
                    finishGuideOnLeave()
                    onExit()
                },
                onOpenGreenhouse = {
                    session.clickSound()
                    finishGuideOnLeave()
                    onOpenGreenhouse()
                },
            )
        }
    }
}

/** 트레이 옆 태양꽃 버튼: 꽃 아이콘 + 에너지 3칸 게이지 + 보유 태양꽃 개수. */
@Composable
private fun SunflowerButton(
    session: GameSession,
    clock: FrameClock,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val energy = session.sunflowerEnergy
    val charges = session.sunflowerCharges
    val active = session.selectingSunflower
    val usable = charges > 0 && !session.busy && session.result == null
    val shape = RoundedCornerShape(18.dp)
    // v14: clock.nowMs 를 재구성 단계에서 읽지 않는다 — 맥박(pulse)은 꽃 아이콘 Canvas 그리기 안에서만 읽는다.
    Column(
        modifier = modifier
            .creamPanel(
                corner = 18.dp,
                top = if (active) Color(0xFFFFF4CC) else R2.CreamHi,
                mid = if (active) Color(0xFFFBEFC4) else R2.CreamLow,
                bottom = if (active) Color(0xFFF0E0A8) else Color(0xFFE4F0E8),
                accent = when {
                    active -> R2.GoldDeep
                    usable -> R2.Gold
                    else -> R2.FrostEdge.copy(alpha = 0.60f)
                },
                accentAlpha = 0.85f,
                oakRim = active,
                oakWidth = 2.dp,
                elevation = if (usable || active) 4.dp else 1.dp,
            )
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(Modifier.size(46.dp)) {
            val ambient = clock.nowMs / 1000f
            val pulse = 0.5f + 0.5f * sin(ambient * 3.4f)
            val c = Offset(size.width / 2f, size.height / 2f)
            val sz = size.minDimension * 0.42f
            drawSunflowerGlyph(
                center = c,
                size = sz,
                ambient = ambient,
                glow = if (usable) 0.45f + 0.35f * pulse else 0.15f,
                dim = charges <= 0 && energy == 0,
            )
            // 보유 태양꽃 개수 배지
            if (charges > 0) {
                val bx = size.width * 0.80f
                val by = size.height * 0.20f
                drawCircle(Color(0xFFFFF6D6), radius = size.width * 0.17f, center = Offset(bx, by))
                drawCircle(R2.GoldDeep, radius = size.width * 0.17f, center = Offset(bx, by), style = Stroke(width = 2.dp.toPx()))
                drawOutlinedText(
                    text = "x$charges",
                    cx = bx,
                    cy = by,
                    sizePx = size.width * 0.19f,
                    fill = R2.GoldDeep,
                    strokeWidthPx = 0f,
                )
            }
        }
        // 에너지 게이지 3칸
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (k in 0 until Rules.SUNFLOWER_CHARGE_COST) {
                val filled = k < energy
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (filled) R2.Gold else Color(0xFFDCEBE3))
                        .border(1.dp, R2.GoldDeep.copy(alpha = if (filled) 0.85f else 0.30f), RoundedCornerShape(50)),
                )
            }
        }
        // v13: 글자 대신 아이콘·점·배지로만 (선택 중일 때만 작은 `선택` 표시)
        if (active) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = "선택",
                color = R2.GoldDeep,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

/** 프리즘 타일을 빈 칸에 놓을 때 4색 중 하나를 고르는 팝업. */
@Composable
private fun PrismColorPicker(
    onPick: (TileColor) -> Unit,
    onCancel: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Sunlit.Scrim.copy(alpha = 0.62f))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 30.dp)
                .fillMaxWidth()
                .creamPanel(
                    corner = 22.dp,
                    accent = Sunlit.Brass,
                    accentAlpha = 0.90f,
                    oakRim = true,
                    oakWidth = 6.dp,
                    elevation = 18.dp,
                )
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("💠 프리즘", color = Sunlit.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(2.dp))
            Text("어떤 색으로 피어날까요?", color = Sunlit.Ink, fontSize = 18.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (c in listOf(TileColor.CORAL, TileColor.MINT)) ColorChoiceTile(c, Modifier.weight(1f)) { onPick(c) }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (c in listOf(TileColor.BLUE, TileColor.GOLD)) ColorChoiceTile(c, Modifier.weight(1f)) { onPick(c) }
            }
            Spacer(Modifier.height(12.dp))
            GlassButton(text = "취소", primary = false, height = 42.dp, onClick = onCancel)
        }
    }
}

@Composable
private fun ColorChoiceTile(color: TileColor, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val pal = color.palette()
    Column(
        modifier = modifier
            .creamChip(
                corner = 16.dp,
                accent = pal.main,
                top = Sunlit.CardTop,
                bottom = Sunlit.CardPale,
                accentAlpha = 0.85f,
            )
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(48.dp)) {
            drawGem(
                center = Offset(size.width / 2f, size.height / 2f),
                r = size.minDimension * 0.46f,
                color = color,
                count = 1,
                showCount = false,
                glow = 0.25f,
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(color.labelKo, color = Sunlit.Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

/** v13: 퍼즐 HUD 미니멀 목표 배지 — `💥 0/2` · `🌈 0/2`. 색 폭발 목표는 그 색 보석 점으로 그린다. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalBadges(session: GameSession, modifier: Modifier = Modifier) {
    val config = session.config ?: return
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (goal in config.goals) {
            val cur = session.goalCurrent(goal)
            val done = cur >= goal.target
            val emoji = goalBadgeEmoji(goal)
            if (emoji != null) {
                IconBadge(
                    glyph = emoji,
                    text = goalBadgeText(goal, cur),
                    light = true,
                    done = done,
                    accent = R2.Gold,
                    contentDescription = goalBadgeDescription(goal, cur),
                )
            } else {
                val pal = (goal.color ?: TileColor.CORAL).palette()
                Row(
                    modifier = Modifier
                        .creamChip(
                            corner = 50.dp,
                            accent = if (done) R2.Gold else pal.main,
                            top = if (done) Color(0xFFFFFAE4) else R2.CreamHi,
                            bottom = if (done) Color(0xFFF3EACF) else R2.CreamLow,
                            accentAlpha = if (done) 0.90f else 0.70f,
                        )
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                        .semantics { contentDescription = goalBadgeDescription(goal, cur) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        Modifier
                            .size(11.dp)
                            .clip(RoundedCornerShape(50))
                            .background(pal.main)
                            .border(1.dp, Color.White.copy(alpha = 0.70f), RoundedCornerShape(50)),
                    )
                    Text(
                        text = goalBadgeText(goal, cur),
                        color = if (done) Sunlit.GoldText else R2.Ink,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * v13 미니멀 부스터 바: 글자 없이 아이콘 + 보유 수만(`✂️ 0` · `🔄 0`).
 * 보유 0이면 반투명, 1 이상이면 선명한 배지. 가위 선택 중에는 작은 `선택` 표시.
 */
@Composable
private fun BoosterBar(session: GameSession, modifier: Modifier = Modifier) {
    val idle = !session.busy && session.result == null && session.prismPick == null
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BoosterCountButton(
            count = session.scissorsCharges,
            active = session.selectingScissors,
            usable = session.scissorsCharges > 0 && idle,
            accent = Color(0xFFC6EEFF),
            contentDescription = if (session.selectingScissors) "가위 선택 중" else "가위 ${session.scissorsCharges}개",
            glyph = { c, s, glow, dim -> drawScissorsGlyph(c, s, glow, dim) },
            onClick = { session.onScissorsTap() },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        BoosterCountButton(
            count = session.refreshCharges,
            active = false,
            usable = session.refreshCharges > 0 && !session.refreshLocked && idle,
            accent = GT.Accent,
            contentDescription = when {
                session.refreshLocked -> "새로고침 타일 배치 후 사용 가능"
                else -> "새로고침 ${session.refreshCharges}개"
            },
            glyph = { c, s, glow, dim -> drawRefreshGlyph(c, s, glow, dim) },
            onClick = { session.onRefreshTap() },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun BoosterCountButton(
    count: Int,
    active: Boolean,
    usable: Boolean,
    accent: Color,
    contentDescription: String,
    glyph: DrawScope.(center: Offset, size: Float, glow: Float, dim: Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dim = boosterIsDim(count, active) || !usable
    // R2.1 P4: 비활성(dim)은 더 가라앉히고, 쓸 수 있는(usable) 부스터는 살짝 떠 보이게 1dp 만 올리고 빛을 준다.
    val liftPx = with(LocalDensity.current) { if (usable && !active) 1.dp.toPx() else 0f }
    Box(
        modifier = modifier
            .graphicsLayer { translationY = -liftPx }
            .creamChip(
                corner = 50.dp,
                accent = accent,
                top = if (active) Color(0xFFFFF6D6) else if (usable) Color(0xFFFFFEF6) else R2.CreamHi,
                bottom = if (active) Color(0xFFF3E6BC) else if (usable) Color(0xFFF7F2DE) else R2.CreamLow,
                accentAlpha = if (active) 1f else if (usable) 0.98f else 0.16f,
            )
            .semantics { this.contentDescription = contentDescription }
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer { alpha = if (dim) 0.40f else 1f },
        ) {
            Canvas(Modifier.size(24.dp)) {
                glyph(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.42f, if (usable) 0.78f else 0.1f, dim)
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text = boosterBadgeText(count),
                color = if (active) R2.Ink else if (usable) R2.Ink else R2.InkSoft,
                fontSize = 19.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
            if (active) {
                Spacer(Modifier.width(6.dp))
                Text("선택", color = R2.Emerald, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

/** 가위 사용 전 확인 바 (v2.7 §3.1 "사용 전 확인 연출"). */
@Composable
private fun ScissorConfirmBar(session: GameSession, modifier: Modifier = Modifier) {
    val idx = session.scissorTarget ?: return
    val cell = session.cells.getOrNull(idx)
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .creamChip(
                corner = 50.dp,
                accent = Color(0xFF176A8E),
                top = R2.CreamHi,
                bottom = R2.CreamLow,
                accentAlpha = 0.85f,
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(22.dp)) {
            drawScissorsGlyph(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.42f, 0.6f, false)
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "가위로 정리할까요?",
                color = R2.Ink,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                text = if (cell != null) "${cell.color.labelKo} 스택 x${cell.count} 제거 · 이동 소모 없음" else "스택 제거",
                color = Color(0xFF176A8E),
                fontSize = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ConfirmPill("취소", accent = R2.InkSoft, filled = false) { session.cancelScissors() }
        Spacer(Modifier.width(6.dp))
        ConfirmPill("정리", accent = Color(0xFF176A8E), filled = true) { session.confirmScissors() }
    }
}

@Composable
private fun ConfirmPill(text: String, accent: Color, filled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .creamChip(
                corner = 50.dp,
                accent = accent,
                top = if (filled) Color(0xFFD6F1FB) else R2.CreamHi,
                bottom = if (filled) Color(0xFF9AD6EC) else R2.CreamLow,
                accentAlpha = 0.85f,
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (filled) Color(0xFF0A3448) else R2.Ink,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** 가위 아이콘: X자로 교차한 두 날 + 손잡이 고리 + 가운데 나사. */
private fun DrawScope.drawScissorsGlyph(center: Offset, size: Float, glow: Float, dim: Boolean) {
    val col = if (dim) Color(0xFF7C9A94).copy(alpha = 0.62f) else Color(0xFF176A8E)
    if (glow > 0f) {
        drawCircle(Color(0xFF176A8E).copy(alpha = 0.16f * glow), radius = size * 1.45f, center = center)
    }
    // 두 날
    drawLine(col, Offset(center.x - size * 0.70f, center.y - size * 0.98f), Offset(center.x + size * 0.52f, center.y + size * 0.58f), strokeWidth = size * 0.26f, cap = StrokeCap.Round)
    drawLine(col, Offset(center.x + size * 0.70f, center.y - size * 0.98f), Offset(center.x - size * 0.52f, center.y + size * 0.58f), strokeWidth = size * 0.26f, cap = StrokeCap.Round)
    // 손잡이 고리 두 개
    drawCircle(col.copy(alpha = 0.88f), radius = size * 0.42f, center = Offset(center.x - size * 0.58f, center.y + size * 0.95f), style = Stroke(width = size * 0.24f))
    drawCircle(col.copy(alpha = 0.88f), radius = size * 0.42f, center = Offset(center.x + size * 0.58f, center.y + size * 0.95f), style = Stroke(width = size * 0.24f))
    // 가운데 나사
    drawCircle(Color(0xFFFFE08A).copy(alpha = if (dim) 0.4f else 1f), radius = size * 0.17f, center = Offset(center.x, center.y))
}

/** 새로고침 아이콘: 시계 방향 화살표 두 개가 도는 순환 모양. */
private fun DrawScope.drawRefreshGlyph(center: Offset, size: Float, glow: Float, dim: Boolean) {
    val col = if (dim) Color(0xFF7C9A94).copy(alpha = 0.62f) else R2.Emerald
    val r = size * 1.05f
    val w = size * 0.26f
    if (glow > 0f) {
        drawCircle(R2.Emerald.copy(alpha = 0.16f * glow), radius = size * 1.5f, center = center)
    }
    drawArcArrow(center, r, 200f, 135f, col, w, size)
    drawArcArrow(center, r, 20f, 135f, col, w, size)
    drawCircle(col.copy(alpha = 0.9f), radius = size * 0.16f, center = center)
}

private fun DrawScope.drawArcArrow(center: Offset, radius: Float, startDeg: Float, sweepDeg: Float, color: Color, strokeW: Float, arrowSize: Float) {
    drawArc(
        color = color,
        startAngle = startDeg,
        sweepAngle = sweepDeg,
        useCenter = false,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = Size(radius * 2f, radius * 2f),
        style = Stroke(width = strokeW, cap = StrokeCap.Round),
    )
    val endDeg = startDeg + sweepDeg
    val rad = Math.toRadians(endDeg.toDouble())
    val tip = Offset(center.x + (kotlin.math.cos(rad) * radius).toFloat(), center.y + (kotlin.math.sin(rad) * radius).toFloat())
    val tang = Math.toRadians(endDeg + 90.0)
    val tx = kotlin.math.cos(tang).toFloat()
    val ty = kotlin.math.sin(tang).toFloat()
    val nx = kotlin.math.cos(rad).toFloat()
    val ny = kotlin.math.sin(rad).toFloat()
    val back = arrowSize * 0.58f
    drawLine(color, tip, Offset(tip.x - tx * back + nx * back * 0.55f, tip.y - ty * back + ny * back * 0.55f), strokeWidth = strokeW, cap = StrokeCap.Round)
    drawLine(color, tip, Offset(tip.x - tx * back - nx * back * 0.55f, tip.y - ty * back - ny * back * 0.55f), strokeWidth = strokeW, cap = StrokeCap.Round)
}

/**
 * R2 스포트라이트 가이드 오버레이 — 반투명 스크림에 트레이 슬롯·보드 칸을 뚫어 밝히고,
 * 움직이는 손가락과 한 줄 안내 + `건너뛰기`를 띄운다. 터치를 가로채지 않아 바로 플레이할 수 있다.
 */
@Composable
private fun SpotlightGuideOverlay(
    hint: GuideHint,
    boardOrigin: Offset,
    boardSize: IntSize,
    trayOrigin: Offset,
    traySize: IntSize,
    rootSize: IntSize,
    clock: FrameClock,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (rootSize.width <= 0 || rootSize.height <= 0) return
    val geom = remember(boardSize) {
        BoardGeom.of(boardSize.width.toFloat().coerceAtLeast(1f), boardSize.height.toFloat().coerceAtLeast(1f))
    }
    // 강조 사각형 두 곳(트레이 슬롯 · 보드 칸)을 루트 좌표로 계산한다.
    val trayRect: Rect? = hint.traySlot?.let { slot ->
        if (traySize.width <= 0 || traySize.height <= 0) return@let null
        val slotW = traySize.width / 3f
        val cx = trayOrigin.x + slotW * (slot + 0.5f)
        val cy = trayOrigin.y + traySize.height * 0.54f
        val half = traySize.height * 0.42f
        Rect(cx - half, cy - half, cx + half, cy + half)
    }
    val cellCenter: Offset? = hint.cellIndex?.let { idx ->
        if (idx in Board.COORDS.indices && boardSize.width > 0) {
            val c = geom.center(idx)
            Offset(boardOrigin.x + c.x, boardOrigin.y + c.y)
        } else null
    }
    val cellRect: Rect? = cellCenter?.let { c ->
        val half = geom.r * 1.02f
        Rect(c.x - half, c.y - half, c.x + half, c.y + half)
    }
    val rects = listOfNotNull(trayRect, cellRect)

    val density = LocalDensity.current
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val corner = CornerRadius(20.dp.toPx())
            // 1) 스크림(강조 영역은 도려내 밝게 유지)
            var cut = Path().apply { addRect(Rect(0f, 0f, w, h)) }
            for (r in rects) {
                val hole = Path().apply { addRoundRect(RoundRect(r.inflate(4.dp.toPx()), corner)) }
                cut = Path().apply { op(cut, hole, PathOperation.Difference) }
            }
            drawPath(cut, Color(0x6B0E2A24))

            // 2) 강조 링(금빛·에메랄드 맥동) + 부드러운 후광
            val t = clock.nowMs / 1000f
            val pulse = 0.5f + 0.5f * sin(t * 4.2f)
            for (r in rects) {
                val rr = RoundRect(r.inflate(4.dp.toPx()), corner)
                val path = Path().apply { addRoundRect(rr) }
                drawPath(path, Color.White.copy(alpha = 0.22f + 0.12f * pulse))
                drawPath(path, Color.White.copy(alpha = 0.95f), style = Stroke(width = 2.4.dp.toPx()))
                drawPath(path, R2.Gold.copy(alpha = 0.70f + 0.30f * pulse), style = Stroke(width = 3.8.dp.toPx()))
            }

            // 3) 움직이는 손가락 — 트레이 슬롯에서 보드 칸으로 끌어다 놓는 시늉을 반복한다.
            val from = trayRect?.center ?: cellRect?.center ?: Offset(w * 0.5f, h * 0.8f)
            val to = cellRect?.center ?: from
            val cycle = ((clock.nowMs % 2100L) / 2100f).coerceIn(0f, 1f)
            val moveP = if (from != to) {
                val x = ((cycle - 0.12f) / 0.48f).coerceIn(0f, 1f)
                x * x * (3f - 2f * x)
            } else 0f
            val liftP = if (from != to) sin(moveP * Math.PI.toFloat()) * -geom.r * 0.9f else 0f
            val tip = Offset(
                from.x + (to.x - from.x) * moveP,
                from.y + (to.y - from.y) * moveP + liftP - geom.r * 0.10f,
            )
            val tapP = ((cycle - 0.60f) / 0.30f).coerceIn(0f, 1f)
            val press = if (tapP in 0f..1f) sin(tapP * Math.PI.toFloat()) else 0f
            // 탭 파문
            if (press > 0.01f) {
                drawCircle(
                    color = R2.Gold.copy(alpha = 0.55f * (1f - press)),
                    radius = geom.r * (0.40f + 0.90f * press),
                    center = Offset(to.x, to.y + geom.r * 0.15f),
                    style = Stroke(width = 3.dp.toPx()),
                )
            }
            val tipRadius = 15.dp.toPx()
            // 손가락이 비치는 은은한 빛무리
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFF3C8).copy(alpha = 0.55f), Color.Transparent),
                    center = tip,
                    radius = geom.r * 0.95f,
                ),
                radius = geom.r * 0.95f,
                center = tip,
            )
            // 그림자
            drawCircle(
                color = Color(0x33142E28),
                radius = tipRadius * 1.15f,
                center = Offset(tip.x + 3.dp.toPx(), tip.y + 7.dp.toPx()),
            )
            // 손가락 몸통(둥근 캡슐) + 끝(손끝)
            val angle = -24f
            rotate(degrees = angle, pivot = tip) {
                val bodyW = tipRadius * 1.45f
                val bodyH = tipRadius * 4.4f
                drawRoundRect(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFFFFF6E6), Color(0xFFFFE0BE), Color(0xFFF3C79A)),
                        start = Offset(tip.x, tip.y),
                        end = Offset(tip.x + bodyW, tip.y + bodyH),
                    ),
                    topLeft = Offset(tip.x - bodyW * 0.5f, tip.y - tipRadius * 0.15f),
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(bodyW * 0.5f),
                )
                drawRoundRect(
                    color = Color(0xFFB5713F).copy(alpha = 0.55f),
                    topLeft = Offset(tip.x - bodyW * 0.5f, tip.y - tipRadius * 0.15f),
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(bodyW * 0.5f),
                    style = Stroke(width = 2.dp.toPx()),
                )
                // 손톱
                drawRoundRect(
                    color = Color(0xFFFFF8F0),
                    topLeft = Offset(tip.x - bodyW * 0.28f, tip.y + tipRadius * 0.10f),
                    size = Size(bodyW * 0.56f, tipRadius * 0.90f),
                    cornerRadius = CornerRadius(bodyW * 0.28f),
                )
            }
            drawCircle(
                color = Color(0xFFFFF6E6),
                radius = tipRadius * (1f - 0.12f * press),
                center = tip,
            )
            drawCircle(
                color = Color(0xFFB5713F).copy(alpha = 0.60f),
                radius = tipRadius * (1f - 0.12f * press),
                center = tip,
                style = Stroke(width = 2.dp.toPx()),
            )
        }

        // ---- 한 줄 안내 알약 + 건너뛰기 (터치 가능) ----
        val anchorY = (cellRect?.center?.y ?: trayRect?.center?.y ?: rootSize.height * 0.6f)
        val pillOnTop = anchorY > rootSize.height * 0.52f
        // R2.1 P1: 문구가 최대 2줄로 늘어난 만큼 위쪽 배치 오프셋을 86dp → 104dp 로 넓혀 강조 칸과 간격을 유지한다.
        val topPx = with(density) {
            if (pillOnTop) (anchorY - geom.r - 104.dp.toPx()).coerceAtLeast(64.dp.toPx())
            else (anchorY + geom.r + 34.dp.toPx())
        }
        // 큰 글꼴 배율에서도 `건너뛰기` 칩이 밀리지 않는 선에서 문구 최대 폭을 잡는다(기본 상한 230dp).
        val textMaxWidthDp = spotlightTextMaxWidthDp(
            screenWidthDp = LocalConfiguration.current.screenWidthDp,
            fontScale = density.fontScale,
        )
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset { IntOffset(0, topPx.roundToInt()) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 14.dp)
                    .creamPanel(
                        corner = 50.dp,
                        accent = R2.Gold,
                        accentAlpha = 0.92f,
                        elevation = 8.dp,
                        solid = true,
                    )
                    .padding(start = 14.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(R2.EmeraldBright),
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = hint.text,
                    color = R2.Ink,
                    fontSize = SPOTLIGHT_TEXT_FONT_SP.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = SPOTLIGHT_TEXT_LINE_HEIGHT_SP.sp,
                    maxLines = SPOTLIGHT_TEXT_MAX_LINES,
                    softWrap = true,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = textMaxWidthDp.dp),
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFFEAF4EC))
                        .clickable { onSkip() }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                ) {
                    Text("건너뛰기", color = R2.InkSoft, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}
