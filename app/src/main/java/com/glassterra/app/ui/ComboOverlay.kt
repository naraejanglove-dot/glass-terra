package com.glassterra.app.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.glassterra.app.game.ComboStyle
import com.glassterra.app.game.ComboTiming
import com.glassterra.app.game.FloatingComboFx
import com.glassterra.app.game.FlashFx
import com.glassterra.app.game.FrameClock
import com.glassterra.app.game.floatingComboVisual
import kotlin.math.sin

/** v12 프리즘 무지개 색 6종 (3연쇄 이상 텍스트·프레임 섬광). */
internal val ComboRainbow = listOf(
    Color(0xFFFF8FB8),
    Color(0xFFFFB45C),
    Color(0xFFFFE36A),
    Color(0xFF7FE6A8),
    Color(0xFF6FD0FF),
    Color(0xFFB79CFF),
)

/**
 * v12 연쇄 화면 가장자리 햇살/프리즘 글로우 플래시.
 *
 * 2연쇄 이상에서 `FlashFx` 가 떠 있는 동안 화면 전체 가장자리에 가산광(`BlendMode.Plus`) 빛이 번진다.
 * - 2연쇄: 위·아래 금빛 + 양옆 민트빛 가장자리 햇살
 * - 3연쇄 이상: 무지개 프리즘 테두리 + 네 모서리 스펙트럼 광채
 * - 4연쇄 이상: 모서리에 흰 별 섬광까지
 * 과하지 않게 가장자리 알파는 최대 0.25 안팎으로 둔다.
 */
@Composable
fun ComboEdgeFlash(
    flash: FlashFx?,
    clock: FrameClock,
    modifier: Modifier = Modifier,
) {
    if (flash == null) return
    Canvas(modifier) {
        drawComboEdgeFlash(flash, clock.nowMs)
    }
}

private fun DrawScope.drawComboEdgeFlash(flash: FlashFx, nowMs: Long) {
    val p = (nowMs - flash.startMs) / flash.durationMs.toFloat()
    if (p < 0f || p > 1f) return
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    // 빠르게 켜지고(16%) 천천히 잦아든다.
    val env = if (p < 0.16f) p / 0.16f else (1f - (p - 0.16f) / 0.84f).coerceIn(0f, 1f)
    val a = env.coerceIn(0f, 1f)
    if (a <= 0.01f) return
    val order = flash.order
    val center = Offset(w * 0.5f, h * 0.40f)

    // 1) 화면 가장자리 햇살 아우라 — 가운데는 투명하고 가장자리로 갈수록 밝아진다.
    val goldA = (if (order >= 3) 0.19f else 0.24f) * a
    val maxR = maxOf(w, h) * 0.76f
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.Transparent,
                Color.Transparent,
                Color(0xFFFFE9A8).copy(alpha = goldA * 0.50f),
                Color(0xFFFFF0B8).copy(alpha = goldA),
            ),
            center = center,
            radius = maxR,
        ),
        blendMode = BlendMode.Plus,
    )

    if (order <= 2) {
        // 2연쇄: 금빛 위·아래 + 민트빛 양옆 가장자리 띠
        val gold = Color(0xFFFFE9A8)
        val mint = Color(0xFF9BF5DC)
        val band = h * 0.20f
        drawRect(
            brush = Brush.verticalGradient(listOf(gold.copy(alpha = 0.20f * a), Color.Transparent), startY = 0f, endY = band),
            topLeft = Offset.Zero,
            size = Size(w, band),
            blendMode = BlendMode.Plus,
        )
        drawRect(
            brush = Brush.verticalGradient(listOf(Color.Transparent, gold.copy(alpha = 0.16f * a)), startY = h - band, endY = h),
            topLeft = Offset(0f, h - band),
            size = Size(w, band),
            blendMode = BlendMode.Plus,
        )
        val side = w * 0.16f
        drawRect(
            brush = Brush.horizontalGradient(listOf(mint.copy(alpha = 0.16f * a), Color.Transparent), startX = 0f, endX = side),
            topLeft = Offset.Zero,
            size = Size(side, h),
            blendMode = BlendMode.Plus,
        )
        drawRect(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, mint.copy(alpha = 0.16f * a)), startX = w - side, endX = w),
            topLeft = Offset(w - side, 0f),
            size = Size(side, h),
            blendMode = BlendMode.Plus,
        )
    } else {
        // 3연쇄 이상: 무지개 프리즘 테두리(스윕 그라디언트 스트로크) + 모서리 스펙트럼 광채
        val strokeW = 20.dp.toPx()
        drawRect(
            brush = Brush.sweepGradient(
                colors = ComboRainbow.map { it.copy(alpha = 0.38f * a) } + ComboRainbow.first().copy(alpha = 0.38f * a),
                center = Offset(w * 0.5f, h * 0.5f),
            ),
            topLeft = Offset(strokeW * 0.5f, strokeW * 0.5f),
            size = Size(w - strokeW, h - strokeW),
            style = Stroke(width = strokeW),
            blendMode = BlendMode.Plus,
        )
        // 네 모서리에서 스펙트럼 빛이 비스듬히 번진다
        val cornerCols = listOf(ComboRainbow[0], ComboRainbow[2], ComboRainbow[4], ComboRainbow[3])
        val corners = listOf(Offset(0f, 0f), Offset(w, 0f), Offset(w, h), Offset(0f, h))
        val cornerR = minOf(w, h) * 0.46f
        for (i in corners.indices) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(cornerCols[i].copy(alpha = 0.22f * a), Color.Transparent),
                    center = corners[i],
                    radius = cornerR,
                ),
                radius = cornerR,
                center = corners[i],
                blendMode = BlendMode.Plus,
            )
        }
        if (order >= 4) {
            // 대폭발: 모서리 흰 별 섬광
            val starR = 26.dp.toPx() * (0.7f + 0.5f * (1f - p))
            val inset = 18.dp.toPx()
            val spots = listOf(
                Offset(inset, inset),
                Offset(w - inset, inset),
                Offset(w - inset, h - inset),
                Offset(inset, h - inset),
            )
            for (sp in spots) {
                drawPath(starPath(sp, starR, starR * 0.22f, points = 4, rotationDeg = 0f), Color.White.copy(alpha = 0.55f * a), blendMode = BlendMode.Plus)
                drawPath(starPath(sp, starR * 0.62f, starR * 0.18f, points = 4, rotationDeg = 45f), ComboRainbow[1].copy(alpha = 0.55f * a), blendMode = BlendMode.Plus)
            }
        }
    }
}

/**
 * v12 플로팅 콤보 텍스트 오버레이 — `2연쇄! ✨` · `3연쇄! 🌈` · `대폭발! xN 💎`.
 *
 * [boardGeom]·[boardOrigin] 으로 터진 칸의 화면 좌표를 찾아, 그 칸 위에서 위로 떠오르며
 * 스케일 팝업 → 페이드 아웃(약 850ms)한다. 보드 Canvas 바깥(화면 루트)에서 그리므로
 * 맨 위 행에서 터져도 잘리지 않는다.
 */
@Composable
fun FloatingComboOverlay(
    list: List<FloatingComboFx>,
    boardGeom: BoardGeom,
    boardOrigin: Offset,
    clock: FrameClock,
    modifier: Modifier = Modifier,
) {
    if (list.isEmpty()) return
    Canvas(modifier) {
        val now = clock.nowMs
        for (fx in list) {
            drawFloatingCombo(fx, now, boardGeom, boardOrigin)
        }
    }
}

private fun DrawScope.drawFloatingCombo(
    fx: FloatingComboFx,
    nowMs: Long,
    geom: BoardGeom,
    origin: Offset,
) {
    val v = floatingComboVisual(fx, nowMs)
    if (!v.active) return
    val a = v.alpha
    if (a <= 0.01f) return
    val cell = geom.center(fx.cellIndex)
    val cx = origin.x + cell.x
    val cy = origin.y + cell.y - geom.r * (0.35f + ComboTiming.FLOATING_COMBO_RISE_R * v.riseFraction)
    val orderBoost = 1f + 0.10f * (fx.order - 2).coerceIn(0, 2)
    val sizePx = geom.r * 0.82f * orderBoost * v.scale
    val glowR = maxOf(sizePx * 2.6f, fx.text.length * sizePx * 0.46f)
    val c = Offset(cx, cy)

    when (fx.style) {
        ComboStyle.GOLD_MINT -> {
            // 금빛/민트 글로우
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFE08A).copy(alpha = 0.44f * a),
                        Color(0xFF8DF2D6).copy(alpha = 0.22f * a),
                        Color.Transparent,
                    ),
                    center = c,
                    radius = glowR,
                ),
                radius = glowR,
                center = c,
                blendMode = BlendMode.Plus,
            )
            // 바깥 금빛 번짐 테두리 → 안쪽 짙은 민트 테두리 → 금빛 글자
            drawOutlinedText(
                text = fx.text,
                cx = cx,
                cy = cy,
                sizePx = sizePx,
                fill = Color(0xFFFFF3B8).copy(alpha = a),
                stroke = Color(0xFFFFD772).copy(alpha = 0.55f * a),
                strokeWidthPx = sizePx * 0.36f,
            )
            drawOutlinedText(
                text = fx.text,
                cx = cx,
                cy = cy,
                sizePx = sizePx,
                fill = Color(0xFFFFF6C8).copy(alpha = a),
                stroke = Color(0xFF145E4C).copy(alpha = a),
                strokeWidthPx = sizePx * 0.16f,
            )
            // 작은 금빛 별 반짝임
            val tw = 0.6f + 0.4f * sin(nowMs / 70f + fx.cellIndex)
            for (k in 0 until 4) {
                val ang = k * 1.57f + 0.5f + fx.cellIndex
                val rr = sizePx * (1.9f + 0.5f * (k % 2))
                val sp = Offset(cx + kotlin.math.cos(ang) * rr * 1.5f, cy + kotlin.math.sin(ang) * rr * 0.7f)
                drawPath(starPath(sp, sizePx * 0.34f * (0.7f + 0.5f * tw), sizePx * 0.08f, points = 4), Color(0xFFFFF3C0).copy(alpha = 0.85f * a), blendMode = BlendMode.Plus)
            }
        }

        ComboStyle.RAINBOW -> {
            // 무지개 스펙트럼 글로우 + 회전하는 프리즘 고리
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFF0C0).copy(alpha = 0.42f * a),
                        Color(0xFF9BE8FF).copy(alpha = 0.22f * a),
                        Color.Transparent,
                    ),
                    center = c,
                    radius = glowR * 1.08f,
                ),
                radius = glowR * 1.08f,
                center = c,
                blendMode = BlendMode.Plus,
            )
            rotate(degrees = (nowMs - fx.startMs) * 0.09f, pivot = c) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = ComboRainbow.map { it.copy(alpha = 0.62f * a) } + ComboRainbow.first().copy(alpha = 0.62f * a),
                        center = c,
                    ),
                    radius = glowR * 0.86f,
                    center = c,
                    style = Stroke(width = sizePx * 0.20f),
                    blendMode = BlendMode.Plus,
                )
            }
            // 글자 하나하나가 무지개빛으로 빛난다
            drawRainbowOutlinedText(
                text = fx.text,
                cx = cx,
                cy = cy,
                sizePx = sizePx,
                colors = ComboRainbow,
                alpha = a,
                strokeColor = Color(0xFF062E33),
                strokeWidthPx = sizePx * 0.20f,
            )
        }

        ComboStyle.DIAMOND -> {
            // 대폭발: 다이아몬드 프리즘 글로우(하늘빛 + 금빛 고리)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFE8FBFF).copy(alpha = 0.48f * a),
                        Color(0xFFFFE08A).copy(alpha = 0.24f * a),
                        Color.Transparent,
                    ),
                    center = c,
                    radius = glowR * 1.12f,
                ),
                radius = glowR * 1.12f,
                center = c,
                blendMode = BlendMode.Plus,
            )
            rotate(degrees = -(nowMs - fx.startMs) * 0.07f, pivot = c) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color(0xFFFFE08A), Color(0xFF9BE8FF), Color(0xFFFFFFFF), Color(0xFFB79CFF),
                        ).map { it.copy(alpha = 0.56f * a) } + Color(0xFFFFE08A).copy(alpha = 0.56f * a),
                        center = c,
                    ),
                    radius = glowR * 0.90f,
                    center = c,
                    style = Stroke(width = sizePx * 0.16f),
                    blendMode = BlendMode.Plus,
                )
            }
            // 금빛 번짐 테두리 → 다이아몬드 흰빛 글자
            drawOutlinedText(
                text = fx.text,
                cx = cx,
                cy = cy,
                sizePx = sizePx,
                fill = Color(0xFFFFFBE6).copy(alpha = a),
                stroke = Color(0xFFFFD772).copy(alpha = 0.62f * a),
                strokeWidthPx = sizePx * 0.34f,
            )
            drawOutlinedText(
                text = fx.text,
                cx = cx,
                cy = cy,
                sizePx = sizePx,
                fill = Color(0xFFF6FDFF).copy(alpha = a),
                stroke = Color(0xFF0E4F66).copy(alpha = a),
                strokeWidthPx = sizePx * 0.17f,
            )
            // 위아래로 다이아몬드 별 섬광
            val tw = 0.6f + 0.4f * sin(nowMs / 60f)
            val top = Offset(cx, cy - sizePx * 0.95f)
            drawPath(starPath(top, sizePx * 0.46f * (0.7f + 0.5f * tw), sizePx * 0.12f, points = 4), Color.White.copy(alpha = 0.9f * a), blendMode = BlendMode.Plus)
            drawPath(starPath(Offset(cx - glowR * 0.78f, cy), sizePx * 0.30f, sizePx * 0.08f, points = 4), ComboRainbow[4].copy(alpha = 0.85f * a), blendMode = BlendMode.Plus)
            drawPath(starPath(Offset(cx + glowR * 0.78f, cy), sizePx * 0.30f, sizePx * 0.08f, points = 4), ComboRainbow[2].copy(alpha = 0.85f * a), blendMode = BlendMode.Plus)
        }

        ComboStyle.NONE -> Unit
    }
}

private val comboFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.LEFT
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    isSubpixelText = true
}

private val comboStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.LEFT
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    isSubpixelText = true
    style = Paint.Style.STROKE
    strokeJoin = Paint.Join.ROUND
    strokeCap = Paint.Cap.ROUND
}

/** 글자마다 [colors] 를 돌려 칠하는 무지개 외곽선 글자(3연쇄 `3연쇄! 🌈`). */
private fun DrawScope.drawRainbowOutlinedText(
    text: String,
    cx: Float,
    cy: Float,
    sizePx: Float,
    colors: List<Color>,
    alpha: Float,
    strokeColor: Color,
    strokeWidthPx: Float,
) {
    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        comboFillPaint.textSize = sizePx
        comboStrokePaint.textSize = sizePx
        comboStrokePaint.strokeWidth = strokeWidthPx
        val total = comboFillPaint.measureText(text)
        val baseline = cy - (comboFillPaint.ascent() + comboFillPaint.descent()) / 2f
        val startX = cx - total / 2f
        comboFillPaint.color = strokeColor.copy(alpha = alpha).toArgb()
        comboStrokePaint.color = strokeColor.copy(alpha = alpha).toArgb()
        native.drawText(text, startX, baseline, comboStrokePaint)
        // 이모지(서로게이트 쌍)를 깨지 않게 코드포인트 단위로 나눠 칠한다.
        var x = startX
        var idx = 0
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val s = String(Character.toChars(cp))
            i += Character.charCount(cp)
            comboFillPaint.color = colors[idx % colors.size].copy(alpha = alpha).toArgb()
            native.drawText(s, x, baseline, comboFillPaint)
            x += comboFillPaint.measureText(s)
            idx++
        }
    }
}
