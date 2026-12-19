package com.glassterra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.glassterra.app.game.FrameClock
import com.glassterra.app.game.GameSession
import com.glassterra.app.game.ShakeKind
import com.glassterra.core.Board
import kotlin.math.cos
import kotlin.math.sin

/**
 * 30칸 육각 보드 단일 Canvas.
 *
 * 그리는 순서: 앰비언트 빛 → 칸 바닥 → 유리 타일(스택) → 배치 가능 하이라이트 →
 * 폭발 플래시 → 파문 → 파편·빛 입자 → 떠오르는 점수 → 연쇄 배너 → 거부 흔들림.
 */
@Composable
fun BoardCanvas(
    session: GameSession,
    clock: FrameClock,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .clipToBounds()
            .pointerInput(session) {
                detectTapGestures { off ->
                    val g = BoardGeom.of(size.width.toFloat(), size.height.toFloat())
                    val idx = g.hit(off)
                    if (idx >= 0) session.onCellTap(idx) else session.onBackgroundTap()
                }
            },
    ) {
        val g = BoardGeom.of(size.width, size.height)
        val now = clock.nowMs
        val tick = session.tickMs
        val ambient = now / 1000f
        val twoPi = (Math.PI * 2.0).toFloat()

        drawBoardAmbient(g, ambient)

        val selColor = session.selectedColor()
        val shake = session.cellShake

        // ---- 칸 바닥 + 유리 타일 ----
        for (i in Board.COORDS.indices) {
            val center = g.center(i)
            var sx = 0f
            if (shake != null && shake.kind == ShakeKind.CELL && shake.index == i) {
                val el = (now - shake.startMs) / 1000f
                if (el in 0f..0.36f) {
                    sx = sin(el * twoPi * 14f) * g.r * 0.17f * (1f - el / 0.36f)
                }
            }
            translate(left = sx, top = 0f) {
                val placeable = selColor != null && session.isPlaceable(i, selColor)
                drawCellBase(center, g.r, emphasized = placeable)

                val cell = session.cells.getOrNull(i)
                if (cell != null) {
                    var scale = 1f
                    var glow = 0f
                    val popStart = session.pops[i]
                    if (popStart != null) {
                        val p = (tick - popStart) / 300f
                        if (p in 0f..1f) {
                            // 톡 튀었다가 살짝 오므라드는 젤리 바운스
                            scale = 1f + 0.26f * (1f - p) * (1f - p) * cos(p * 9f)
                            glow = (1f - p) * 0.75f
                        }
                    }
                    if (selColor != null && cell.color == selColor) {
                        glow = maxOf(glow, 0.42f + 0.32f * sin(ambient * 6f + i * 0.5f))
                    }
                    drawGem(
                        center = center,
                        r = g.r,
                        color = cell.color,
                        count = cell.count,
                        scale = scale,
                        glow = glow,
                    )
                }
            }
        }

        // ---- 배치 가능 칸 하이라이트 (선택한 타일 색) ----
        if (selColor != null) {
            val pal = selColor.palette()
            val pulse = 0.5f + 0.5f * sin(ambient * 5.2f)
            val ringW = 2.2.dp.toPx()
            for (i in Board.COORDS.indices) {
                val center = g.center(i)
                val cell = session.cells.getOrNull(i)
                if (cell == null || cell.color == selColor) {
                    if (cell == null) {
                        drawPath(
                            path = hexPath(center, g.r * 0.90f),
                            color = pal.main.copy(alpha = 0.10f + 0.08f * pulse),
                        )
                    }
                    drawPath(
                        path = hexPath(center, g.r * 0.945f),
                        color = pal.light.copy(alpha = 0.40f + 0.50f * pulse),
                        style = Stroke(width = ringW),
                    )
                    if (cell != null) {
                        // 같은 색 스택: 다음 수량(+1) 미리보기
                        drawOutlinedText(
                            text = "+1",
                            cx = center.x - g.r * 0.34f,
                            cy = center.y - g.r * 0.46f,
                            sizePx = g.r * 0.30f,
                            fill = Color.White.copy(alpha = 0.92f),
                            strokeWidthPx = g.r * 0.08f,
                        )
                    }
                } else {
                    // 다른 색 스택: 놓을 수 없으므로 어둡게 가린다
                    drawPath(
                        path = hexPath(center, g.r * 0.95f),
                        color = Color(0xFF010C10).copy(alpha = 0.44f),
                    )
                }
            }
        }

        // ---- 연쇄 순간 화면 번쩍임 ----
        session.flash?.let { fl ->
            val p = (tick - fl.startMs) / fl.durationMs.toFloat()
            if (p in 0f..1f) {
                val a = (1f - p) * (1f - p) * 0.40f
                val c = Offset(g.cx, g.cy)
                val rad = g.s * 4.2f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFF3D0).copy(alpha = a),
                            Color(0xFFFFE08A).copy(alpha = a * 0.35f),
                            Color.Transparent,
                        ),
                        center = c,
                        radius = rad,
                    ),
                    radius = rad,
                    center = c,
                )
            }
        }

        // ---- 연쇄 파문 (+1 이동 연출) ----
        for (rp in session.ripples) {
            val p = ((tick - rp.startMs) / rp.durationMs.toFloat()).coerceIn(0f, 1f)
            val from = g.center(rp.fromIndex)
            val to = g.center(rp.toIndex)
            val pal = rp.color.palette()
            val headT = easeInOutQuad(p)
            val tailT = easeInOutQuad((p - 0.38f).coerceAtLeast(0f))
            val p0 = Offset(from.x + (to.x - from.x) * tailT, from.y + (to.y - from.y) * tailT)
            val p1 = Offset(from.x + (to.x - from.x) * headT, from.y + (to.y - from.y) * headT)
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(pal.glow.copy(alpha = 0f), pal.light.copy(alpha = 0.80f)),
                    start = p0,
                    end = p1,
                ),
                start = p0,
                end = p1,
                strokeWidth = g.r * 0.30f,
                cap = StrokeCap.Round,
            )
            drawCircle(pal.glow.copy(alpha = 0.38f), radius = g.r * 0.48f, center = p1)
            drawCircle(pal.light.copy(alpha = 0.95f), radius = g.r * 0.24f, center = p1)
            drawCircle(Color.White.copy(alpha = 0.95f), radius = g.r * 0.12f, center = p1)
        }

        // ---- 폭발 파편 10개 + 빛 입자 ----
        for (pt in session.particles) {
            val ageMs = tick - pt.bornMs
            if (ageMs < 0 || ageMs > pt.lifeMs) continue
            val age = ageMs / 1000f
            val q = ageMs / pt.lifeMs.toFloat()
            val ux = pt.x0 + pt.vx * age
            val uy = pt.y0 + pt.vy * age + 0.5f * 6.2f * age * age
            val pos = g.toPx(ux, uy)
            val pal = pt.color.palette()
            val a = (1f - q * q).coerceIn(0f, 1f)
            if (pt.kind == 0) {
                val sz = pt.size * g.s * (0.45f + 0.55f * (1f - q))
                rotate(degrees = pt.rot + pt.vr * age, pivot = pos) {
                    val shard = Path().apply {
                        moveTo(pos.x, pos.y - sz)
                        lineTo(pos.x + sz * 0.72f, pos.y + sz * 0.58f)
                        lineTo(pos.x - sz * 0.62f, pos.y + sz * 0.42f)
                        close()
                    }
                    drawPath(shard, pal.light.copy(alpha = a))
                    drawPath(shard, pal.main.copy(alpha = a * 0.85f), style = Stroke(width = sz * 0.20f))
                    drawCircle(
                        color = Color.White.copy(alpha = a * 0.85f),
                        radius = sz * 0.16f,
                        center = Offset(pos.x - sz * 0.12f, pos.y - sz * 0.22f),
                    )
                }
            } else {
                val rad = pt.size * g.s * (0.55f + 0.6f * (1f - q))
                drawCircle(pal.glow.copy(alpha = a * 0.32f), radius = rad * 2.4f, center = pos)
                drawCircle(pal.light.copy(alpha = a), radius = rad, center = pos)
                drawCircle(Color.White.copy(alpha = a * 0.95f), radius = rad * 0.48f, center = pos)
            }
        }

        // ---- 떠오르는 점수 숫자 ----
        for (f in session.floaters) {
            val p = ((tick - f.startMs) / 620f).coerceIn(0f, 1f)
            val c0 = g.center(f.cellIndex)
            val rise = g.r * (0.35f + 1.55f * easeOutCubic(p))
            val a = (1f - p * p * p).coerceIn(0f, 1f)
            val scale = 0.75f + 0.35f * easeOutBack((p / 0.22f).coerceAtMost(1f))
            val isChain = f.sub != null
            val col = if (isChain) GT.GoldLight else Color.White
            val sizePx = g.r * (if (isChain) 0.80f else 0.70f) * scale
            drawOutlinedText(
                text = f.text,
                cx = c0.x,
                cy = c0.y - rise,
                sizePx = sizePx,
                fill = col.copy(alpha = a),
                stroke = Color(0xE6031218).copy(alpha = a),
                strokeWidthPx = sizePx * 0.18f,
            )
            if (f.sub != null) {
                val subSize = g.r * 0.54f * scale
                drawOutlinedText(
                    text = f.sub,
                    cx = c0.x,
                    cy = c0.y - rise - g.r * 0.66f,
                    sizePx = subSize,
                    fill = GT.Gold.copy(alpha = a),
                    stroke = Color(0xE6031218).copy(alpha = a),
                    strokeWidthPx = subSize * 0.20f,
                )
            }
        }

        // ---- 연쇄 묶음 배너 ----
        session.banner?.let { b ->
            val p = ((tick - b.startMs) / b.durationMs.toFloat()).coerceIn(0f, 1f)
            val appear = easeOutBack((p / 0.22f).coerceAtMost(1f))
            val fade = if (p > 0.72f) 1f - (p - 0.72f) / 0.28f else 1f
            val a = fade.coerceIn(0f, 1f)
            val cy = g.cy - g.s * 0.5f
            val size = g.r * (1.0f + 0.75f * appear)
            drawOutlinedText(
                text = "${b.burstSize}연쇄!",
                cx = g.cx,
                cy = cy,
                sizePx = size,
                fill = GT.GoldLight.copy(alpha = a),
                stroke = Color(0xF0031116).copy(alpha = a),
                strokeWidthPx = size * 0.18f,
            )
            val subSize = g.r * 0.64f
            drawOutlinedText(
                text = "+${b.scoreGained}",
                cx = g.cx,
                cy = cy + g.r * 0.92f,
                sizePx = subSize,
                fill = GT.Gold.copy(alpha = a),
                stroke = Color(0xF0031116).copy(alpha = a),
                strokeWidthPx = subSize * 0.18f,
            )
        }

        // ---- 거부된 칸 붉은 테두리 ----
        if (shake != null && shake.kind == ShakeKind.CELL) {
            val el = (now - shake.startMs) / 1000f
            if (el in 0f..0.40f) {
                val a = ((1f - el / 0.40f) * 0.85f).coerceIn(0f, 1f)
                drawPath(
                    path = hexPath(g.center(shake.index), g.r * 0.95f),
                    color = GT.Warning.copy(alpha = a),
                    style = Stroke(width = 2.6.dp.toPx()),
                )
            }
        }
    }
}

/** 보드 뒤의 온실 빛무리 + 돔 아치 + 떠다니는 빛 입자. */
private fun DrawScope.drawBoardAmbient(g: BoardGeom, ambient: Float) {
    val center = Offset(g.cx, g.cy)
    val rad = g.s * 4.7f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x4D2BC8BC), Color(0x1F2BC8BC), Color.Transparent),
            center = center,
            radius = rad,
        ),
        radius = rad,
        center = center,
    )
    // 온실 돔 골조 (아주 옅은 유리 아치)
    for (i in 1..3) {
        drawCircle(
            color = Color(0x1089F5EA),
            radius = g.s * (2.9f + i * 1.05f),
            center = Offset(g.cx, g.cy + g.s * 3.8f),
            style = Stroke(width = 1.2.dp.toPx()),
        )
    }
    // 떠다니는 빛 입자
    for (i in 0 until 16) {
        val a = i * 2.399963f
        val bx = sin(a * 3.7f + i) * 0.5f + 0.5f
        val by = cos(a * 2.3f + i * 1.3f) * 0.5f + 0.5f
        val speed = 0.02f + 0.006f * (i % 4)
        val px = g.cx + (bx - 0.5f) * g.s * 6.4f + sin(ambient * 0.5f + i) * g.s * 0.12f
        val py = g.cy + ((by - ambient * speed + 1f).mod(1f) - 0.5f) * g.s * 6.4f
        val tw = 0.5f + 0.5f * sin(ambient * (0.8f + (i % 5) * 0.17f) + i * 1.9f)
        val radius = g.s * (0.025f + 0.03f * ((i * 7) % 5) / 5f) * (0.7f + 0.5f * tw)
        drawCircle(
            color = Color(0xFFC9FFF6).copy(alpha = 0.05f + 0.16f * tw),
            radius = radius,
            center = Offset(px, py),
        )
    }
}
