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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassterra.app.audio.Sfx
import com.glassterra.app.game.FrameClock
import com.glassterra.app.game.GameSession
import com.glassterra.app.game.screenShakeOffset
import com.glassterra.core.Rules
import com.glassterra.core.TileColor
import com.glassterra.core.TrayTile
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
    sfxOn: Boolean,
    bgmOn: Boolean,
    hapticsOn: Boolean,
    onToggleSfx: () -> Unit,
    onToggleBgm: () -> Unit,
    onToggleHaptics: () -> Unit,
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

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootOrigin = it.positionInRoot() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // v12: 화면 미세 흔들림 — 일반 폭발 1~2dp(120ms), 2연쇄 이상 3~5dp 탄성 흔들림(220ms)
                .graphicsLayer {
                    val off = screenShakeOffset(session.screenShake, clock.nowMs)
                    translationX = shakePx(off.dxDp)
                    translationY = shakePx(off.dyDp)
                }
                .padding(horizontal = 12.dp),
        ) {
            Spacer(Modifier.height(6.dp))

            // ---- 상단 바 (v2.2 유리 + 오크 헤더) ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassPanel(
                        corner = 18.dp,
                        top = Color(0xFF1F5460),
                        mid = Color(0xFF103743),
                        bottom = Color(0xFF08232B),
                        accent = GT.Sage,
                        accentAlpha = 0.40f,
                        oakRim = true,
                        oakWidth = 3.dp,
                        elevation = 8.dp,
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassIconButton(
                    icon = IconKind.BACK,
                    size = 36.dp,
                    light = false,
                    onClick = {
                        session.clickSound()
                        onExit()
                    },
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (session.isDaily) "DAILY · ${config.dailyDate}" else "STAGE ${config.stage}",
                        color = GT.Accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = if (session.isDaily) 0.8.sp else 1.6.sp,
                        maxLines = 1,
                    )
                    // v12: 실기기에서 `일일 도전 · 가...` 로 잘리던 헤더 제목 수정 —
                    // 제목은 짧은 `일일 도전` 한 줄(절대 `...` 없음)로 두고, 긴 템플릿 부제는 아래 보조 줄(최대 2줄)로 내렸다.
                    Text(
                        text = if (session.isDaily) dailyHeaderTitle() else config.title,
                        color = GT.Text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                    )
                    if (session.isDaily) {
                        Text(
                            text = config.subtitle,
                            color = GT.Text.copy(alpha = 0.82f),
                            fontSize = DAILY_HEADER_SUBTITLE_FONT_SP.sp,
                            lineHeight = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = DAILY_HEADER_SUBTITLE_MAX_LINES,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                GlassIconButton(
                    icon = if (bgmOn) IconKind.MUSIC_ON else IconKind.MUSIC_OFF,
                    size = 34.dp,
                    highlighted = bgmOn,
                    light = false,
                    onClick = {
                        session.clickSound()
                        onToggleBgm()
                    },
                )
                Spacer(Modifier.width(4.dp))
                GlassIconButton(
                    icon = if (sfxOn) IconKind.SOUND_ON else IconKind.SOUND_OFF,
                    size = 34.dp,
                    highlighted = sfxOn,
                    light = false,
                    onClick = {
                        session.clickSound()
                        onToggleSfx()
                    },
                )
                Spacer(Modifier.width(4.dp))
                GlassIconButton(
                    icon = if (hapticsOn) IconKind.VIBE_ON else IconKind.VIBE_OFF,
                    size = 34.dp,
                    highlighted = hapticsOn,
                    light = false,
                    onClick = {
                        session.clickSound()
                        onToggleHaptics()
                    },
                )
                Spacer(Modifier.width(4.dp))
                GlassIconButton(
                    icon = IconKind.RESTART,
                    size = 34.dp,
                    light = false,
                    onClick = { session.restart() },
                )
            }

            Spacer(Modifier.height(6.dp))

            // ---- HUD: 목표 진행도 + 게임 설명(?) + 남은 이동 + 점수 (유리 HUD 카드) ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                GoalChips(session = session, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(6.dp))
                GlassIconButton(
                    icon = IconKind.HELP,
                    size = 30.dp,
                    highlighted = true,
                    light = false,
                    contentDescription = "게임 설명",
                    onClick = {
                        session.clickSound()
                        onOpenHelp()
                    },
                )
                Spacer(Modifier.width(6.dp))
                Column(
                    modifier = Modifier
                        .glassPanel(
                            corner = 14.dp,
                            top = Color(0xFF1B4E59),
                            mid = Color(0xFF0E3541),
                            bottom = Color(0xFF08242C),
                            accent = GT.Gold,
                            accentAlpha = 0.40f,
                            elevation = 4.dp,
                            sheen = 0.7f,
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "이동",
                            color = GT.TextDim,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${session.movesRemaining}",
                            color = if (session.movesRemaining <= 3) GT.Warning else GT.Text,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    Text(
                        text = "점수 ${formatScore(session.score)}",
                        color = GT.Gold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            // ---- 한 줄 힌트 (상태에 따라 바뀐다) ----
            val selTile = session.selectedTile()
            val selColorLocal: TileColor? = selTile?.color
            val hintText = when {
                session.prismPick != null -> "빈 칸에 놓을 색을 골라 주세요."
                session.scissorTarget != null -> "이 스택을 가위로 정리할까요? 아래 확인 바에서 선택해 주세요."
                session.selectingScissors -> "가위 사용 중 · 정리할 스택을 고르세요 (봉인 칸 제외)"
                session.selectingSunflower -> "태양꽃 사용 중 · 터뜨릴 스택을 고르세요 (봉인 칸 제외)"
                selTile?.isPrism == true -> "‘프리즘’ 타일 선택됨 · 모든 칸에 놓을 수 있어요 (빈 칸은 색 선택)"
                selColorLocal != null -> {
                    // v10: 빈 칸은 빛나지 않으므로 같은 색 칸만 테두리로 안내하고, 빈 칸은 끌어다 놓으라고 알려 준다.
                    val sameColor = session.cells.count { it != null && it.color == selColorLocal }
                    if (sameColor > 0) {
                        "‘${selColorLocal.labelKo}’ 타일 선택됨 · 같은 색 칸 ${sameColor}곳에 놓기 (빈 칸은 끌어다 놓기)"
                    } else {
                        "‘${selColorLocal.labelKo}’ 타일 선택됨 · 놓을 수 있는 빈 칸 ${session.placeableCount(selColorLocal)}곳에 끌어다 놓기"
                    }
                }
                drag.active -> "손을 떼면 타일이 놓여요 · 보드 밖에서 놓으면 취소돼요"
                else -> config.hint
            }
            val hintAccent = session.prismPick != null || session.selectingSunflower || session.selectingScissors ||
                session.scissorTarget != null || selTile != null || drag.active
            // v0.8.1-ui: 한 줄에서 끝이 잘리던 힌트를 2줄까지 읽히게 하고,
            // 힌트 길이가 바뀔 때 보드가 위아래로 출렁이지 않게 항상 2줄 높이를 잡아 둔다.
            Text(
                text = hintText,
                color = if (hintAccent) GT.Accent else GT.TextDim,
                fontSize = 10.5.sp,
                lineHeight = 13.5.sp,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 30.dp),
            )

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
                    onLocated = { coords -> trayOrigin = coords.positionInRoot() - rootOrigin },
                    modifier = Modifier
                        .weight(1f)
                        .height(94.dp),
                )
            }
            Spacer(Modifier.height(2.dp))
        }

        // ---- v12: 연쇄 화면 가장자리 햇살/프리즘 글로우 플래시 (2연쇄 이상) ----
        ComboEdgeFlash(
            flash = session.flash,
            clock = clock,
            modifier = Modifier.fillMaxSize(),
        )

        // ---- v12: 플로팅 콤보 텍스트 — `2연쇄! ✨` · `3연쇄! 🌈` · `대폭발! xN 💎` ----
        FloatingComboOverlay(
            list = session.comboFx,
            boardGeom = geom(),
            boardOrigin = boardOrigin,
            clock = clock,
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
                    if (next != null) session.startStage(next) else onExit()
                },
                onRetry = { session.restart() },
                onExit = {
                    session.clickSound()
                    onExit()
                },
                onOpenGreenhouse = {
                    session.clickSound()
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
    val ambient = clock.nowMs / 1000f
    val pulse = 0.5f + 0.5f * sin(ambient * 3.4f)
    Column(
        modifier = modifier
            .glassPanel(
                corner = 18.dp,
                top = if (active) Color(0xFF5A4A1C) else Color(0xFF1F5560),
                mid = if (active) Color(0xFF3A2F10) else Color(0xFF103844),
                bottom = if (active) Color(0xFF211A06) else Color(0xFF08242C),
                accent = when {
                    active -> GT.GoldLight
                    usable -> GT.Gold.copy(alpha = 0.65f + 0.25f * pulse)
                    else -> GT.Line.copy(alpha = 0.30f)
                },
                accentAlpha = 0.85f,
                oakRim = active,
                oakWidth = 2.dp,
                elevation = if (usable || active) 5.dp else 2.dp,
            )
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(Modifier.size(46.dp)) {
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
                drawCircle(Color(0xFF2A1C02), radius = size.width * 0.17f, center = Offset(bx, by))
                drawCircle(GT.GoldLight, radius = size.width * 0.17f, center = Offset(bx, by), style = Stroke(width = 2.dp.toPx()))
                drawOutlinedText(
                    text = "x$charges",
                    cx = bx,
                    cy = by,
                    sizePx = size.width * 0.19f,
                    fill = GT.GoldLight,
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
                        .background(if (filled) GT.Gold else Color(0xFF0B2B33))
                        .border(1.dp, GT.Gold.copy(alpha = if (filled) 0.85f else 0.30f), RoundedCornerShape(50)),
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = if (active) "대상 선택" else "태양꽃",
            color = if (active || usable) GT.GoldLight else GT.TextDim.copy(alpha = 0.7f),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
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
            Text("프리즘 타일", color = Sunlit.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
            Spacer(Modifier.height(2.dp))
            Text("어떤 색으로 피어날까요?", color = Sunlit.Ink, fontSize = 18.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(4.dp))
            Text("빈 칸에 놓을 색을 골라 주세요.", color = Sunlit.InkSoft, fontSize = 11.sp, textAlign = TextAlign.Center)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalChips(session: GameSession, modifier: Modifier = Modifier) {
    val config = session.config ?: return
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (goal in config.goals) {
            val cur = session.goalCurrent(goal)
            GoalChip(text = goalChipText(goal, cur), done = cur >= goal.target)
        }
    }
}

@Composable
private fun GoalChip(text: String, done: Boolean) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .glassChip(
                corner = 50.dp,
                accent = if (done) GT.Gold else GT.Line,
                top = if (done) Color(0xFF4B3D17) else Color(0xFF1A4A55),
                bottom = if (done) Color(0xFF2B230C) else Color(0xFF0A2A32),
                accentAlpha = if (done) 0.85f else 0.35f,
            )
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(RoundedCornerShape(50))
                .background(if (done) GT.Gold else GT.Accent.copy(alpha = 0.55f)),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = text,
            color = if (done) GT.GoldLight else GT.Text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** 하단 부스터 바: 가지치기 가위 · 트레이 새로고침 버튼(사용 횟수 배지 포함, Phase 3). */
@Composable
private fun BoosterBar(session: GameSession, modifier: Modifier = Modifier) {
    val idle = !session.busy && session.result == null && session.prismPick == null
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BoosterButton(
            label = "가위",
            status = when {
                session.selectingScissors -> "대상 선택"
                session.scissorsCharges > 0 -> "x${session.scissorsCharges}"
                else -> "없음"
            },
            active = session.selectingScissors,
            usable = session.scissorsCharges > 0 && idle,
            accent = Color(0xFFC6EEFF),
            icon = { c, s, glow, dim -> drawScissorsGlyph(c, s, glow, dim) },
            onClick = { session.onScissorsTap() },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        BoosterButton(
            label = "새로고침",
            status = when {
                session.refreshLocked -> "타일 배치 후"
                session.refreshCharges > 0 -> "x${session.refreshCharges}"
                else -> "없음"
            },
            active = false,
            usable = session.refreshCharges > 0 && !session.refreshLocked && idle,
            accent = GT.Accent,
            icon = { c, s, glow, dim -> drawRefreshGlyph(c, s, glow, dim) },
            onClick = { session.onRefreshTap() },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun BoosterButton(
    label: String,
    status: String,
    active: Boolean,
    usable: Boolean,
    accent: Color,
    icon: DrawScope.(center: Offset, size: Float, glow: Float, dim: Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .glassPanel(
                corner = 14.dp,
                top = if (active) Color(0xFF2C5A66) else Color(0xFF1D525E),
                mid = if (active) Color(0xFF1A414D) else Color(0xFF103743),
                bottom = if (active) Color(0xFF0F2A34) else Color(0xFF08232B),
                accent = accent,
                accentAlpha = if (usable || active) 0.80f else 0.24f,
                elevation = if (usable || active) 4.dp else 0.dp,
                sheen = 0.8f,
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(24.dp)) {
            icon(Offset(size.width / 2f, size.height / 2f), size.minDimension * 0.42f, if (usable) 0.55f else 0.1f, !usable && !active)
        }
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            color = if (usable || active) GT.Text else GT.TextDim.copy(alpha = 0.7f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (active) accent.copy(alpha = 0.24f) else Color(0xFF0B2B33))
                .border(1.dp, accent.copy(alpha = if (usable || active) 0.6f else 0.22f), RoundedCornerShape(50))
                .padding(horizontal = 7.dp, vertical = 3.dp),
        ) {
            Text(
                text = status,
                color = if (active) Color.White else if (usable) accent else GT.TextDim.copy(alpha = 0.75f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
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
            .glassPanel(
                corner = 14.dp,
                top = Color(0xFF245A66),
                mid = Color(0xFF123B47),
                bottom = Color(0xFF08242C),
                accent = Color(0xFFC6EEFF),
                accentAlpha = 0.85f,
                elevation = 5.dp,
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
                color = GT.Text,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                text = if (cell != null) "${cell.color.labelKo} 스택 x${cell.count} 제거 · 이동 소모 없음" else "스택 제거",
                color = Color(0xFFC6EEFF),
                fontSize = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        ConfirmPill("취소", accent = GT.TextDim, filled = false) { session.cancelScissors() }
        Spacer(Modifier.width(6.dp))
        ConfirmPill("정리", accent = Color(0xFFC6EEFF), filled = true) { session.confirmScissors() }
    }
}

@Composable
private fun ConfirmPill(text: String, accent: Color, filled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .glassChip(
                corner = 50.dp,
                accent = accent,
                top = if (filled) Color(0xFFDCF6FF) else Color(0xFF1A4A55),
                bottom = if (filled) Color(0xFF9FDCEC) else Color(0xFF0A2A32),
                accentAlpha = 0.85f,
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (filled) Color(0xFF0A2A32) else GT.Text,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** 가위 아이콘: X자로 교차한 두 날 + 손잡이 고리 + 가운데 나사. */
private fun DrawScope.drawScissorsGlyph(center: Offset, size: Float, glow: Float, dim: Boolean) {
    val col = if (dim) Color(0xFF6A8892).copy(alpha = 0.62f) else Color(0xFFD8F4FF)
    if (glow > 0f) {
        drawCircle(Color(0xFFD8F4FF).copy(alpha = 0.18f * glow), radius = size * 1.45f, center = center)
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
    val col = if (dim) Color(0xFF6A8892).copy(alpha = 0.62f) else GT.Accent
    val r = size * 1.05f
    val w = size * 0.26f
    if (glow > 0f) {
        drawCircle(GT.Accent.copy(alpha = 0.16f * glow), radius = size * 1.5f, center = center)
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
