package com.glassterra.app.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import com.glassterra.app.game.ComboBubbleFx
import com.glassterra.app.game.ComboBubbleTier
import com.glassterra.app.game.FlashFx
import com.glassterra.app.game.comboBubbleVisual
import kotlin.math.cos
import kotlin.math.sin

/** v12/v16 프리즘 무지개 색 6종 (3연쇄 이상 말풍선 테두리·별가루·프레임 섬광). */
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
 *
 * v16: 시간 기준을 벽시계(`FrameClock.nowMs`)가 아니라 타임라인 tick(`tickMs`)으로 받는다.
 * `FlashFx.startMs` 는 큐 시각(tickMs)이라 벽시계와 비교하면 플래시가 한 번도 보이지 않는다.
 */
@Composable
fun ComboEdgeFlash(
    flash: FlashFx?,
    tickMs: () -> Long,
    modifier: Modifier = Modifier,
) {
    if (flash == null) return
    Canvas(modifier) {
        drawComboEdgeFlash(flash, tickMs())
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
                drawBubbleStar(sp, starR, Color.White.copy(alpha = 0.55f * a), BlendMode.Plus)
                drawBubbleStar(sp, starR * 0.62f, ComboRainbow[1].copy(alpha = 0.55f * a), BlendMode.Plus, rotDeg = -45f)
            }
        }
    }
}

/**
 * v16 게임풍 콤보 말풍선 오버레이 — 1연쇄 `BLAST!` · 2연쇄 `2 COMBO! ✨` · 3연쇄 `3 COMBO! 🌈` ·
 * 4연쇄 이상 `MEGA CHAIN xN! 💎`.
 *
 * 보드 위쪽 가운데에 두꺼운 외곽선·금빛/무지개 테두리·윗면 유리 광택이 있는 캡슐 말풍선이
 * 스프링(0.42 → 1.18 → 0.94 → 1.0)으로 팡 튀어 오르며 좌우로 통통 흔들린다.
 * 보드 Canvas 바깥(화면 루트)에서 그리므로 보드 위 어디에 떠도 잘리지 않는다.
 * 시간은 타임라인 tick([tickMs]) 기준 — 큐 시각(`ComboBubbleFx.startMs`)과 같은 시계를 쓴다.
 */
@Composable
fun ComboBubbleOverlay(
    bubble: ComboBubbleFx?,
    boardGeom: BoardGeom,
    boardOrigin: Offset,
    tickMs: () -> Long,
    modifier: Modifier = Modifier,
    /** R2: 보드 밖 콤보 전용 띠의 중심(루트 좌표) — null 이면 기존 보드 위 위치. */
    anchorCenter: Offset? = null,
    /** R2: 전용 띠에 들어가는 작은 말풍선 모드. */
    compact: Boolean = false,
) {
    if (bubble == null) return
    Canvas(modifier) {
        drawComboBubble(bubble, tickMs(), boardGeom, boardOrigin, anchorCenter, compact)
    }
}

private val bubbleMeasurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.LEFT
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    isSubpixelText = true
}

private val bubbleStarBuf = Path()
private val bubbleTailBuf = Path()

/** v16: Path 할당 없이 4각 별을 그리는 말풍선 전용 도우미. */
private fun DrawScope.drawBubbleStar(
    center: Offset,
    outer: Float,
    color: Color,
    blend: BlendMode = BlendMode.SrcOver,
    rotDeg: Float = -90f,
) {
    if (outer <= 0.3f) return
    buildStarInto(bubbleStarBuf, center, outer, outer * 0.30f, points = 4, rotationDeg = rotDeg)
    drawPath(bubbleStarBuf, color, blendMode = blend)
    if (blend == BlendMode.Plus) {
        drawCircle(Color.White.copy(alpha = color.alpha * 0.85f), radius = outer * 0.16f, center = center, blendMode = BlendMode.Plus)
    }
}

private fun DrawScope.drawComboBubble(
    fx: ComboBubbleFx,
    nowMs: Long,
    geom: BoardGeom,
    origin: Offset,
    anchorCenter: Offset? = null,
    compact: Boolean = false,
) {
    val v = comboBubbleVisual(fx, nowMs)
    if (!v.active) return
    val a = v.alpha
    if (a <= 0.01f) return

    val tier = fx.tier
    val centre = anchorCenter ?: Offset(
        origin.x + geom.cx,
        // 4연쇄 이상 MEGA 배너는 보드 가운데에 더 가깝게, 나머지는 보드 위쪽에 띄운다.
        origin.y + geom.cy - geom.s * (if (tier == ComboBubbleTier.MEGA) 1.28f else 1.74f),
    )
    val baseSize = geom.r * if (compact) {
        when (tier) {
            ComboBubbleTier.BLAST -> 0.42f
            ComboBubbleTier.COMBO2 -> 0.46f
            ComboBubbleTier.COMBO3 -> 0.46f
            ComboBubbleTier.MEGA -> 0.44f
        }
    } else {
        when (tier) {
            ComboBubbleTier.BLAST -> 0.66f
            ComboBubbleTier.COMBO2 -> 0.78f
            ComboBubbleTier.COMBO3 -> 0.80f
            ComboBubbleTier.MEGA -> 0.78f
        }
    }
    // 보드 가로 폭을 넘지 않도록 글자 크기를 자동으로 줄인다(작은 화면에서도 말줄임 없음).
    val padFactor = 0.92f
    val maxBubbleW = geom.s * 6.0f
    bubbleMeasurePaint.textSize = baseSize
    val rawTextW = bubbleMeasurePaint.measureText(fx.text).coerceAtLeast(1f)
    val rawPad = baseSize * padFactor
    val sizePx = if (rawTextW + rawPad * 2f > maxBubbleW) {
        baseSize * ((maxBubbleW - rawPad * 2f).coerceAtLeast(1f) / rawTextW)
    } else baseSize
    bubbleMeasurePaint.textSize = sizePx
    val textW = bubbleMeasurePaint.measureText(fx.text)
    val pad = sizePx * 0.84f
    val bw = (textW + pad * 2f).coerceAtLeast(sizePx * 2.5f)
    val bh = sizePx * 1.86f
    val tailH = sizePx * 0.42f
    val c = centre

    val glowCol = when (tier) {
        ComboBubbleTier.BLAST -> Color(0xFFD6FFF4)
        ComboBubbleTier.COMBO2 -> Color(0xFFFFD772)
        ComboBubbleTier.COMBO3 -> Color(0xFF7DF0C8)
        ComboBubbleTier.MEGA -> Color(0xFFFFE08A)
    }
    val bottomFill = when (tier) {
        ComboBubbleTier.BLAST -> Color(0xFFA8F0E2)
        ComboBubbleTier.COMBO2 -> Color(0xFFF3A93B)
        ComboBubbleTier.COMBO3 -> Color(0xFF23B896)
        ComboBubbleTier.MEGA -> Color(0xFFE89410)
    }

    scale(v.scale, pivot = c) {
        rotate(degrees = v.wobbleDeg, pivot = c) {
            // ---- 뒤쪽 가산광 아우라 ----
            val glowR = bw * 0.60f + bh * 0.95f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowCol.copy(alpha = 0.50f * a), glowCol.copy(alpha = 0.18f * a), Color.Transparent),
                    center = c,
                    radius = glowR,
                ),
                radius = glowR,
                center = c,
                blendMode = BlendMode.Plus,
            )
            if (tier == ComboBubbleTier.MEGA) {
                // 대형 황금 배너: 뒤에서 천천히 도는 빛살
                val rayN = 12
                val rayLen = glowR * 0.98f
                val spin = (nowMs - fx.startMs) * 0.04f
                for (k in 0 until rayN) {
                    val ang = Math.toRadians(k * 360.0 / rayN + spin)
                    val dx = cos(ang).toFloat()
                    val dy = sin(ang).toFloat()
                    drawLine(
                        color = Color(0xFFFFE9A0).copy(alpha = 0.30f * a),
                        start = Offset(c.x + dx * (bw * 0.42f), c.y + dy * (bh * 0.8f)),
                        end = Offset(c.x + dx * rayLen, c.y + dy * (rayLen * 0.86f)),
                        strokeWidth = sizePx * 0.16f,
                        cap = StrokeCap.Round,
                        blendMode = BlendMode.Plus,
                    )
                }
            }

            val outlineW = sizePx * 0.30f
            val o = outlineW * 0.5f
            val bodyLeft = c.x - bw * 0.5f
            val bodyTop = c.y - bh * 0.5f
            val corner = CornerRadius(bh * 0.5f)

            // ---- 꼬리 외곽선 (본체 아래 가운데, 본체 뒤에 그려 이어지게) ----
            val tailTop = c.y + bh * 0.5f - sizePx * 0.12f
            val tailTip = Offset(c.x + sizePx * 0.10f, tailTop + tailH + sizePx * 0.12f)
            drawPath(
                path = bubbleTailBuf.apply {
                    rewind()
                    moveTo(c.x - bh * 0.26f - o * 0.6f, tailTop)
                    lineTo(tailTip.x, tailTip.y + o * 0.9f)
                    lineTo(c.x + bh * 0.24f + o * 0.6f, tailTop)
                    close()
                },
                color = Color(0xFF21140A).copy(alpha = a),
            )

            // ---- 본체 그림자 ----
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.36f * a),
                topLeft = Offset(bodyLeft, bodyTop + sizePx * 0.16f),
                size = Size(bw, bh),
                cornerRadius = corner,
            )

            // ---- 두꺼운 어두운 외곽선 캡슐 ----
            drawRoundRect(
                color = Color(0xFF21140A).copy(alpha = a),
                topLeft = Offset(bodyLeft - o, bodyTop - o),
                size = Size(bw + o * 2f, bh + o * 2f),
                cornerRadius = CornerRadius(bh * 0.5f + o),
            )

            // ---- 등급별 몸통 채움 + 테두리 ----
            when (tier) {
                ComboBubbleTier.BLAST -> {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFFFFFEF4), Color(0xFFE4FFF7), Color(0xFFA8F0E2)),
                            startY = bodyTop,
                            endY = bodyTop + bh,
                        ),
                        topLeft = Offset(bodyLeft, bodyTop),
                        size = Size(bw, bh),
                        cornerRadius = corner,
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.92f * a),
                        topLeft = Offset(bodyLeft + sizePx * 0.09f, bodyTop + sizePx * 0.07f),
                        size = Size(bw - sizePx * 0.18f, bh - sizePx * 0.14f),
                        cornerRadius = corner,
                        style = Stroke(width = sizePx * 0.055f),
                    )
                }
                ComboBubbleTier.COMBO2 -> {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFFFFFAD0), Color(0xFFFFDE7A), Color(0xFFF3A93B)),
                            startY = bodyTop,
                            endY = bodyTop + bh,
                        ),
                        topLeft = Offset(bodyLeft, bodyTop),
                        size = Size(bw, bh),
                        cornerRadius = corner,
                    )
                    // 금빛 테두리 링
                    drawRoundRect(
                        color = Color(0xFFFFF3B0).copy(alpha = 0.95f * a),
                        topLeft = Offset(bodyLeft + sizePx * 0.09f, bodyTop + sizePx * 0.07f),
                        size = Size(bw - sizePx * 0.18f, bh - sizePx * 0.14f),
                        cornerRadius = corner,
                        style = Stroke(width = sizePx * 0.075f),
                    )
                }
                ComboBubbleTier.COMBO3 -> {
                    // 화려한 에메랄드 몸통 + 회전하는 무지개 테두리
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFFE9FFF6), Color(0xFF7FF0CC), Color(0xFF23B896)),
                            startY = bodyTop,
                            endY = bodyTop + bh,
                        ),
                        topLeft = Offset(bodyLeft, bodyTop),
                        size = Size(bw, bh),
                        cornerRadius = corner,
                    )
                    rotate(degrees = (nowMs - fx.startMs) * 0.08f, pivot = c) {
                        drawRoundRect(
                            brush = Brush.sweepGradient(
                                colors = ComboRainbow.map { it.copy(alpha = 0.95f * a) } +
                                    ComboRainbow.first().copy(alpha = 0.95f * a),
                                center = c,
                            ),
                            topLeft = Offset(bodyLeft + sizePx * 0.10f, bodyTop + sizePx * 0.08f),
                            size = Size(bw - sizePx * 0.20f, bh - sizePx * 0.16f),
                            cornerRadius = corner,
                            style = Stroke(width = sizePx * 0.11f),
                            blendMode = BlendMode.Plus,
                        )
                    }
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.55f * a),
                        topLeft = Offset(bodyLeft + sizePx * 0.20f, bodyTop + sizePx * 0.16f),
                        size = Size(bw - sizePx * 0.40f, bh - sizePx * 0.32f),
                        cornerRadius = corner,
                        style = Stroke(width = sizePx * 0.04f),
                    )
                }
                ComboBubbleTier.MEGA -> {
                    // 대형 황금 배너: 진한 금빛 그라디언트 + 이중 금테
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFFFFFBD0), Color(0xFFFFD84E), Color(0xFFE89410), Color(0xFFC77A08)),
                            startY = bodyTop,
                            endY = bodyTop + bh,
                        ),
                        topLeft = Offset(bodyLeft, bodyTop),
                        size = Size(bw, bh),
                        cornerRadius = corner,
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFFFFF8C8), Color(0xFFFFE680)),
                            startY = bodyTop,
                            endY = bodyTop + bh,
                        ),
                        topLeft = Offset(bodyLeft + sizePx * 0.08f, bodyTop + sizePx * 0.06f),
                        size = Size(bw - sizePx * 0.16f, bh - sizePx * 0.12f),
                        cornerRadius = corner,
                        style = Stroke(width = sizePx * 0.085f),
                    )
                    drawRoundRect(
                        color = Color(0xFF8A4E04).copy(alpha = 0.55f * a),
                        topLeft = Offset(bodyLeft + sizePx * 0.21f, bodyTop + sizePx * 0.18f),
                        size = Size(bw - sizePx * 0.42f, bh - sizePx * 0.36f),
                        cornerRadius = corner,
                        style = Stroke(width = sizePx * 0.035f),
                    )
                }
            }

            // ---- 꼬리 안쪽 채움 (본체 아래에 자연스럽게 이어지게) ----
            val tailFillTop = c.y + bh * 0.5f - sizePx * 0.08f
            drawPath(
                path = bubbleTailBuf.apply {
                    rewind()
                    moveTo(c.x - bh * 0.20f, tailFillTop - sizePx * 0.16f)
                    lineTo(c.x - bh * 0.17f, tailFillTop)
                    lineTo(c.x + sizePx * 0.08f, tailFillTop + tailH * 0.72f)
                    lineTo(c.x + bh * 0.14f, tailFillTop)
                    close()
                },
                color = bottomFill.copy(alpha = a),
            )

            // ---- 윗면 유리 광택 (하이라이트) ----
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.55f * a), Color.White.copy(alpha = 0.04f * a)),
                    startY = bodyTop + sizePx * 0.10f,
                    endY = bodyTop + bh * 0.56f,
                ),
                topLeft = Offset(bodyLeft + bh * 0.16f, bodyTop + sizePx * 0.11f),
                size = Size(bw - bh * 0.32f, bh * 0.44f),
                cornerRadius = CornerRadius(bh * 0.30f),
            )
            // 좌상단 동그란 반짝 하이라이트
            drawCircle(
                color = Color.White.copy(alpha = 0.78f * a),
                radius = sizePx * 0.16f,
                center = Offset(bodyLeft + bh * 0.40f, bodyTop + sizePx * 0.36f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.55f * a),
                radius = sizePx * 0.07f,
                center = Offset(bodyLeft + bh * 0.62f, bodyTop + sizePx * 0.50f),
            )

            // ---- 글자 (외곽선 2겹 + 채움) ----
            val textFill: Color
            val textStroke: Color
            when (tier) {
                ComboBubbleTier.BLAST -> {
                    textFill = Color(0xFF0E4C4A)
                    textStroke = Color.White
                }
                ComboBubbleTier.COMBO2 -> {
                    textFill = Color(0xFFFFFDF0)
                    textStroke = Color(0xFF6B3C05)
                }
                ComboBubbleTier.COMBO3 -> {
                    textFill = Color.White
                    textStroke = Color(0xFF0B5544)
                }
                ComboBubbleTier.MEGA -> {
                    textFill = Color(0xFFFFFEF0)
                    textStroke = Color(0xFF5A2E02)
                }
            }
            val tx = c.x
            val ty = c.y - sizePx * 0.02f
            drawOutlinedText(
                text = fx.text,
                cx = tx,
                cy = ty,
                sizePx = sizePx,
                fill = textStroke.copy(alpha = a),
                stroke = textStroke.copy(alpha = a),
                strokeWidthPx = sizePx * 0.30f,
            )
            drawOutlinedText(
                text = fx.text,
                cx = tx,
                cy = ty,
                sizePx = sizePx,
                fill = textFill.copy(alpha = a),
                stroke = textStroke.copy(alpha = a),
                strokeWidthPx = sizePx * 0.16f,
            )

            // ---- 등급별 반짝 별가루 ----
            val tw = 0.55f + 0.45f * sin(nowMs / 65f + fx.order)
            when (tier) {
                ComboBubbleTier.BLAST -> {
                    drawBubbleStar(
                        Offset(c.x - bw * 0.54f, c.y - bh * 0.42f),
                        sizePx * 0.34f * (0.70f + 0.40f * tw),
                        Color.White.copy(alpha = 0.85f * a),
                    )
                    drawBubbleStar(
                        Offset(c.x + bw * 0.52f, c.y + bh * 0.30f),
                        sizePx * 0.26f * (0.70f + 0.40f * (1f - tw)),
                        Color(0xFFFFF3C0).copy(alpha = 0.80f * a),
                    )
                }
                ComboBubbleTier.COMBO2, ComboBubbleTier.COMBO3, ComboBubbleTier.MEGA -> {
                    val n = if (tier == ComboBubbleTier.MEGA) 6 else 4
                    for (k in 0 until n) {
                        val ang = k * 1.2566f + 0.4f + fx.order * 0.3f
                        val rx = bw * (0.56f + 0.08f * (k % 2))
                        val ry = bh * (0.72f + 0.10f * (k % 3))
                        val sp = Offset(c.x + cos(ang) * rx * 1.12f, c.y + sin(ang) * ry * 0.92f)
                        val starR = sizePx * (if (tier == ComboBubbleTier.MEGA) 0.42f else 0.30f) *
                            (0.65f + 0.50f * (0.5f + 0.5f * sin(nowMs / 55f + k * 1.7f)))
                        val col = if (tier == ComboBubbleTier.COMBO3) {
                            ComboRainbow[(k + fx.order) % ComboRainbow.size].copy(alpha = 0.90f * a)
                        } else {
                            Color(0xFFFFF6C8).copy(alpha = 0.90f * a)
                        }
                        drawBubbleStar(sp, starR, col, BlendMode.Plus)
                    }
                    if (tier == ComboBubbleTier.MEGA) {
                        val big = sizePx * 0.58f * (0.75f + 0.35f * tw)
                        drawBubbleStar(Offset(c.x, c.y - bh * 0.88f), big, Color.White.copy(alpha = 0.92f * a), BlendMode.Plus)
                        drawBubbleStar(Offset(c.x - bw * 0.60f, c.y - bh * 0.06f), big * 0.62f, Color(0xFFFFF3A8).copy(alpha = 0.90f * a), BlendMode.Plus)
                        drawBubbleStar(Offset(c.x + bw * 0.60f, c.y + bh * 0.12f), big * 0.55f, Color(0xFFFFF3A8).copy(alpha = 0.90f * a), BlendMode.Plus)
                    }
                }
            }

            // ---- 연쇄 묶음 점수(+600): 말풍선 아래 작은 금빛 숫자 ----
            val score = fx.scoreGained
            if (score != null && tier != ComboBubbleTier.BLAST) {
                val subSize = sizePx * 0.62f
                drawOutlinedText(
                    text = "+$score",
                    cx = c.x,
                    cy = c.y + bh * 0.5f + tailH * 0.85f + subSize * 0.55f,
                    sizePx = subSize,
                    fill = Color(0xFFFFF3B8).copy(alpha = a),
                    stroke = Color(0xFF2A1606).copy(alpha = a),
                    strokeWidthPx = subSize * 0.26f,
                )
            }
        }
    }
}
