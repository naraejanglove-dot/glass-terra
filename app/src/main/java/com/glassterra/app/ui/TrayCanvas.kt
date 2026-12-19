package com.glassterra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.glassterra.app.game.FrameClock
import com.glassterra.app.game.GameSession
import com.glassterra.app.game.ShakeKind
import kotlin.math.min
import kotlin.math.sin

/**
 * 하단 3슬롯 트레이 Canvas.
 * 선택한 슬롯은 위로 떠오르며 글로우 링이 생기고, 놓을 칸이 없는 타일을 누르면 흔들린다.
 */
@Composable
fun TrayCanvas(
    session: GameSession,
    clock: FrameClock,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .clipToBounds()
            .pointerInput(session) {
                detectTapGestures { off ->
                    val slot = (off.x / (size.width / 3f)).toInt().coerceIn(0, 2)
                    session.onTrayTap(slot)
                }
            },
    ) {
        val w = size.width
        val h = size.height
        val now = clock.nowMs
        val tick = session.tickMs
        val ambient = now / 1000f
        val twoPi = (Math.PI * 2.0).toFloat()

        // ---- 유리 독(패널) ----
        val pad = 3.dp.toPx()
        val corner = CornerRadius(h * 0.24f)
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF113943), Color(0xFF071C22))),
            topLeft = Offset(pad, pad),
            size = Size(w - pad * 2, h - pad * 2),
            cornerRadius = corner,
        )
        drawRoundRect(
            color = Color(0xFF52E0D4).copy(alpha = 0.30f),
            topLeft = Offset(pad, pad),
            size = Size(w - pad * 2, h - pad * 2),
            cornerRadius = corner,
            style = Stroke(width = 1.2.dp.toPx()),
        )
        // 상단 유리 하이라이트
        drawLine(
            color = Color.White.copy(alpha = 0.08f),
            start = Offset(pad + corner.x, pad + 2.dp.toPx()),
            end = Offset(w - pad - corner.x, pad + 2.dp.toPx()),
            strokeWidth = 1.5.dp.toPx(),
        )

        val slotW = w / 3f
        val r = min(slotW * 0.275f, h * 0.33f)
        val selected = session.selectedSlot
        val shake = session.trayShake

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
            val color = session.tray.getOrNull(slot)

            translate(left = dx, top = 0f) {
                // 빈 슬롯 패드
                val padCenter = Offset(cx, cy)
                drawPath(hexPath(padCenter, r * 0.95f), color = Color(0xFF03141A).copy(alpha = 0.80f))
                drawPath(
                    path = hexPath(padCenter, r * 0.95f),
                    color = if (isSel) GT.Accent.copy(alpha = 0.75f) else Color(0xFF4ADBD0).copy(alpha = 0.24f),
                    style = Stroke(width = (if (isSel) 2.2.dp else 1.2.dp).toPx()),
                )

                if (color != null) {
                    // 보충 직후 살짝 튀어나오는 팝
                    var scale = 1f
                    val popStart = session.trayPops[slot]
                    if (popStart != null) {
                        val p = ((tick - popStart) / 320f).coerceIn(0f, 1f)
                        scale = 0.45f + 0.55f * easeOutBack(p)
                    }
                    val lift = if (isSel) h * 0.085f + sin(ambient * 6f) * h * 0.012f else 0f
                    val pulse = 0.5f + 0.5f * sin(ambient * 5f)

                    if (isSel) {
                        val pal = color.palette()
                        drawPath(
                            path = hexPath(Offset(cx, cy - lift), r * 1.06f),
                            color = pal.glow.copy(alpha = 0.22f + 0.18f * pulse),
                            style = Stroke(width = 4.5.dp.toPx()),
                        )
                    }
                    drawGem(
                        center = Offset(cx, cy - lift),
                        r = r * (if (isSel) 1.04f else 0.96f),
                        color = color,
                        count = 1,
                        scale = scale,
                        alpha = if (isSel) 1f else 0.94f,
                        showCount = false,
                        glow = if (isSel) 0.45f + 0.45f * pulse else 0f,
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
