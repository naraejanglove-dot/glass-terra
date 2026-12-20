package com.glassterra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.glassterra.app.game.FrameClock
import com.glassterra.app.game.GameSession
import com.glassterra.app.game.ShakeKind
import kotlin.math.min
import kotlin.math.sin

/**
 * 하단 3슬롯 트레이 Canvas.
 *
 * - 탭: 슬롯 선택(기존 방식). 놓을 칸이 없는 타일을 누르면 흔들린다.
 * - 드래그: 타일을 손가락으로 집어 보드 위로 끌어다 놓는다(드래그 상태·좌표 변환은 GameScreen 담당).
 * - 프리즘 타일은 무지갯빛 프리즘 보석으로, 기본 타일은 색 유리 보석으로 그린다.
 */
@Composable
fun TrayCanvas(
    session: GameSession,
    clock: FrameClock,
    modifier: Modifier = Modifier,
    drag: DragState? = null,
    onDragStart: (slot: Int, localX: Float, localY: Float) -> Unit = { _, _, _ -> },
    onDragMove: (localX: Float, localY: Float) -> Unit = { _, _ -> },
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    onLocated: (LayoutCoordinates) -> Unit = {},
) {
    Canvas(
        modifier = modifier
            .onGloballyPositioned { onLocated(it) }
            .clipToBounds()
            .pointerInput(session, drag) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val width = size.width.toFloat()
                    val slot = (down.position.x / (width / 3f)).toInt().coerceIn(0, 2)
                    val tile = session.tray.getOrNull(slot)
                    val canDrag = drag != null && tile != null && session.canDragTile(slot)
                    val slop = viewConfiguration.touchSlop
                    var started = false
                    var blockedDrag = false
                    var finished = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            finished = true
                            if (started) onDragEnd() else session.onTrayTap(slot) // 탭 또는 끌 수 없는 타일을 끌다 놓음
                            change.consume()
                            break
                        }
                        val d = change.position - down.position
                        if (!started && d.getDistance() > slop) {
                            if (canDrag) {
                                started = true
                                onDragStart(slot, change.position.x, change.position.y)
                            } else {
                                blockedDrag = true
                            }
                        }
                        if (started) {
                            onDragMove(change.position.x, change.position.y)
                            change.consume()
                        } else if (blockedDrag) {
                            change.consume()
                        }
                    }
                    // 포인터 취소 등으로 이벤트가 끊겼으면 드래그 상태를 정리한다.
                    if (started && !finished) onDragCancel()
                }
            },
    ) {
        val w = size.width
        val h = size.height
        val now = clock.nowMs
        val tick = session.tickMs
        val ambient = now / 1000f
        val twoPi = (Math.PI * 2.0).toFloat()

        // ---- v2.2 유리 + 오크 트레이: 따뜻한 오크 받침 위에 반투명 유리 독 ----
        val pad = 2.dp.toPx()
        val corner = CornerRadius(h * 0.24f)
        val oakW = 5.dp.toPx()
        // 깊이 그림자
        drawRoundRect(
            color = Color(0xFF010A0D).copy(alpha = 0.42f),
            topLeft = Offset(pad, pad + 4.dp.toPx()),
            size = Size(w - pad * 2, h - pad * 2),
            cornerRadius = CornerRadius(h * 0.27f),
        )
        // 오크 나무 받침(전체 프레임)
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(GT.OakHi, GT.OakLight, GT.Oak, GT.OakDark, GT.OakDeep),
                startY = pad,
                endY = h - pad,
            ),
            topLeft = Offset(pad, pad),
            size = Size(w - pad * 2, h - pad * 2),
            cornerRadius = corner,
        )
        // 나뭇결 (아래쪽 오크 띠를 따라 흐르는 가는 결)
        for (k in 0 until 2) {
            val gy = h - pad - oakW * (0.35f + 0.32f * k)
            drawLine(
                color = GT.OakDeep.copy(alpha = 0.26f),
                start = Offset(pad + corner.x, gy),
                end = Offset(w - pad - corner.x, gy + sin(k * 2.1f) * 1.2.dp.toPx()),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        // 오크 테두리 하이라이트 + 어두운 외곽선
        drawRoundRect(
            color = GT.OakHi.copy(alpha = 0.68f),
            topLeft = Offset(pad + 0.8.dp.toPx(), pad + 0.8.dp.toPx()),
            size = Size(w - pad * 2 - 1.6.dp.toPx(), h - pad * 2 - 1.6.dp.toPx()),
            cornerRadius = corner,
            style = Stroke(1.4.dp.toPx()),
        )
        drawRoundRect(
            color = Color(0xAA1A0E06),
            topLeft = Offset(pad, pad),
            size = Size(w - pad * 2, h - pad * 2),
            cornerRadius = corner,
            style = Stroke(1.1.dp.toPx()),
        )
        // 모서리 황동 나사 4개
        for (sx in floatArrayOf(pad + oakW * 1.35f, w - pad - oakW * 1.35f)) {
            for (sy in floatArrayOf(pad + oakW * 1.15f, h - pad - oakW * 1.15f)) {
                drawCircle(GT.OakDeep.copy(alpha = 0.5f), radius = 3.0.dp.toPx(), center = Offset(sx, sy + 0.7.dp.toPx()))
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(GT.GoldLight, GT.Gold, Color(0xFF8A5A16)),
                        center = Offset(sx - 0.8.dp.toPx(), sy - 0.8.dp.toPx()),
                        radius = 2.8.dp.toPx(),
                    ),
                    radius = 2.3.dp.toPx(),
                    center = Offset(sx, sy),
                )
            }
        }
        // 안쪽 반투명 유리 독
        val gx = pad + oakW
        val gy = pad + oakW
        val gw = w - gx * 2
        val gh = h - gy * 2
        val gCorner = CornerRadius((corner.x - oakW * 0.8f).coerceAtLeast(5.dp.toPx()))
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xEA1F5863), Color(0xEA103844), Color(0xEA072128)), startY = gy, endY = gy + gh),
            topLeft = Offset(gx, gy),
            size = Size(gw, gh),
            cornerRadius = gCorner,
        )
        // 안쪽 은은한 빛무리 + 왼쪽 위 사선 광택
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x2A34D8C8), Color.Transparent),
                center = Offset(w * 0.5f, gy),
                radius = gw * 0.6f,
            ),
            topLeft = Offset(gx, gy),
            size = Size(gw, gh),
            cornerRadius = gCorner,
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.03f), Color.Transparent),
                start = Offset(gx, gy),
                end = Offset(gx + gw * 0.6f, gy + gh * 0.8f),
            ),
            topLeft = Offset(gx, gy),
            size = Size(gw, gh),
            cornerRadius = gCorner,
        )
        drawRoundRect(
            color = Color(0xFF021014).copy(alpha = 0.85f),
            topLeft = Offset(gx, gy),
            size = Size(gw, gh),
            cornerRadius = gCorner,
            style = Stroke(width = 2.0.dp.toPx()),
        )
        // 얇은 흰색 하이라이트 테두리
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.80f), Color.White.copy(alpha = 0.16f), GT.Line.copy(alpha = 0.45f), Color.White.copy(alpha = 0.22f)),
                startY = gy,
                endY = gy + gh,
            ),
            topLeft = Offset(gx, gy),
            size = Size(gw, gh),
            cornerRadius = gCorner,
            style = Stroke(width = 1.3.dp.toPx()),
        )
        // 상단 유리 하이라이트 실선
        drawLine(
            color = Color.White.copy(alpha = 0.30f),
            start = Offset(gx + gCorner.x, gy + 1.6.dp.toPx()),
            end = Offset(gx + gw - gCorner.x, gy + 1.6.dp.toPx()),
            strokeWidth = 1.4.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // ---- 트레이 새로고침 연출: 패널 위로 스쳐 가는 은빛 쓸기 빛 (Phase 3) ----
        session.refreshFlash?.let { rf ->
            val p = ((tick - rf.startMs) / rf.durationMs.toFloat()).coerceIn(0f, 1f)
            if (p in 0f..1f) {
                val bandX = -w * 0.35f + (w * 1.45f) * easeOutCubic(p)
                val a = (1f - p).coerceIn(0f, 1f)
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color(0xFFD8F4FF).copy(alpha = 0.42f * a), Color(0xFFFFF3C8).copy(alpha = 0.20f * a), Color.Transparent),
                        start = Offset(bandX, 0f),
                        end = Offset(bandX + w * 0.28f, h),
                    ),
                    topLeft = Offset(gx, gy),
                    size = Size(gw, gh),
                    cornerRadius = gCorner,
                )
            }
        }

        val slotW = w / 3f
        val r = min(slotW * 0.275f, h * 0.33f)
        val selected = session.selectedSlot
        val shake = session.trayShake
        val draggingSlot = drag?.takeIf { it.active }?.slot ?: -1

        for (slot in 0 until 3) {
            val cx = slotW * (slot + 0.5f)
            val cy = h * 0.54f

            var dx = 0f
            if (shake != null && shake.kind == ShakeKind.TRAY && shake.index == slot) {
                val el = (now - shake.startMs) / 1000f
                if (el in 0f..0.42f) {
                    dx = sin(el * twoPi * 14f) * r * 0.22f * (1f - el / 0.42f)
                }
            }

            val isSel = selected == slot
            val tile = session.tray.getOrNull(slot)
            val isDragged = draggingSlot == slot

            translate(left = dx, top = 0f) {
                // 빈 슬롯 패드 (오목한 유리 홈)
                val padCenter = Offset(cx, cy)
                drawPath(padCenter.let { hexPath(it, r * 0.95f) }, color = Color(0xFF03141A).copy(alpha = 0.85f))
                drawPath(
                    path = hexPath(padCenter, r * 0.95f),
                    color = Color(0xFF9BF4EA).copy(alpha = 0.10f),
                    style = Stroke(width = 1.dp.toPx()),
                )
                drawPath(
                    path = hexPath(padCenter, r * 0.95f),
                    color = if (isSel) GT.Accent.copy(alpha = 0.75f) else Color(0xFF4ADBD0).copy(alpha = 0.26f),
                    style = Stroke(width = (if (isSel) 2.2.dp else 1.2.dp).toPx()),
                )

                if (tile != null && !isDragged) {
                    // 보충 직후 살짝 튀어나오는 팝
                    var scale = 1f
                    val popStart = session.trayPops[slot]
                    if (popStart != null) {
                        val p = ((tick - popStart) / 320f).coerceIn(0f, 1f)
                        scale = 0.45f + 0.55f * easeOutBack(p)
                    }
                    val lift = if (isSel) h * 0.085f + sin(ambient * 6f) * h * 0.012f else 0f
                    val pulse = 0.5f + 0.5f * sin(ambient * 5f)
                    val center = Offset(cx, cy - lift)
                    val glow = if (isSel) 0.45f + 0.45f * pulse else 0.12f

                    if (isSel) {
                        val pal = tile.color?.palette()
                        val ringCol = pal?.glow ?: Color(0xFFFFF3C8)
                        drawPath(
                            path = hexPath(center, r * 1.06f),
                            color = ringCol.copy(alpha = 0.22f + 0.18f * pulse),
                            style = Stroke(width = 4.5.dp.toPx()),
                        )
                    }
                    if (tile.isPrism) {
                        drawPrismGem(
                            center = center,
                            r = r * (if (isSel) 1.04f else 0.96f),
                            scale = scale,
                            alpha = if (isSel) 1f else 0.96f,
                            glow = glow,
                            ambient = ambient,
                        )
                    } else {
                        drawGem(
                            center = center,
                            r = r * (if (isSel) 1.04f else 0.96f),
                            color = tile.color!!,
                            count = 1,
                            scale = scale,
                            alpha = if (isSel) 1f else 0.94f,
                            showCount = false,
                            glow = glow,
                            ambient = ambient,
                        )
                    }
                } else if (isDragged) {
                    // 집어 올린 슬롯은 비어 보이고 점선 같은 빛 테두리만 남는다
                    val pulse = 0.5f + 0.5f * sin(ambient * 7f)
                    drawPath(
                        path = hexPath(padCenter, r * 0.95f),
                        color = GT.Accent.copy(alpha = 0.28f + 0.20f * pulse),
                        style = Stroke(width = 1.8.dp.toPx()),
                    )
                }

                // 거부된 슬롯 붉은 테두리
                if (shake != null && shake.kind == ShakeKind.TRAY && shake.index == slot) {
                    val el = (now - shake.startMs) / 1000f
                    if (el in 0f..0.42f) {
                        val a = ((1f - el / 0.42f) * 0.85f).coerceIn(0f, 1f)
                        drawPath(
                            path = hexPath(padCenter, r * 0.99f),
                            color = GT.Warning.copy(alpha = a),
                            style = Stroke(width = 2.4.dp.toPx()),
                        )
                    }
                }
            }
        }

        // 슬롯 구분선 (아주 옅게)
        for (s in 1..2) {
            val x = slotW * s
            drawLine(
                color = Color(0xFF63E6DA).copy(alpha = 0.10f),
                start = Offset(x, h * 0.22f),
                end = Offset(x, h * 0.80f),
                strokeWidth = 1.dp.toPx(),
            )
        }
    }
}
