package com.glassterra.app.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.glassterra.core.Board
import com.glassterra.core.TileColor
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** 4색 유리·보석 팔레트. 색맹 보조를 위해 색마다 문양(원·마름모·물결·별)도 함께 그린다. */
data class GemPalette(
    val light: Color,
    val main: Color,
    val dark: Color,
    val glow: Color,
)

fun TileColor.palette(): GemPalette = when (this) {
    TileColor.CORAL -> GemPalette(
        light = Color(0xFFFFC9BC),
        main = Color(0xFFFF6F6A),
        dark = Color(0xFFA62B47),
        glow = Color(0xFFFF9A88),
    )
    TileColor.MINT -> GemPalette(
        light = Color(0xFFC8FFEA),
        main = Color(0xFF4FE0B0),
        dark = Color(0xFF127866),
        glow = Color(0xFF78F7CC),
    )
    TileColor.BLUE -> GemPalette(
        light = Color(0xFFC4E8FF),
        main = Color(0xFF4FB2FF),
        dark = Color(0xFF1F46B5),
        glow = Color(0xFF86D2FF),
    )
    TileColor.GOLD -> GemPalette(
        light = Color(0xFFFFF4C4),
        main = Color(0xFFFFCB4D),
        dark = Color(0xFFAB6C0D),
        glow = Color(0xFFFFE08A),
    )
}

private fun shade(c: Color, f: Float): Color = lerp(c, Color(0xFF041014), f.coerceIn(0f, 1f))

private fun lighten(c: Color, f: Float): Color = lerp(c, Color.White, f.coerceIn(0f, 1f))

// ---------------------------------------------------------------------------
// 기하
// ---------------------------------------------------------------------------

/** pointy-top 육각형 꼭짓점 6개(위 꼭짓점부터 시계 방향). */
fun hexVertices(center: Offset, radius: Float): Array<Offset> =
    Array(6) { k ->
        val ang = Math.toRadians(60.0 * k - 90.0)
        Offset(
            center.x + (cos(ang) * radius).toFloat(),
            center.y + (sin(ang) * radius).toFloat(),
        )
    }

fun hexPath(center: Offset, radius: Float): Path {
    val v = hexVertices(center, radius)
    return Path().apply {
        moveTo(v[0].x, v[0].y)
        for (k in 1 until 6) lineTo(v[k].x, v[k].y)
        close()
    }
}

fun starPath(center: Offset, outer: Float, inner: Float, points: Int = 5, rotationDeg: Float = -90f): Path {
    val p = Path()
    val n = points * 2
    for (i in 0 until n) {
        val r = if (i % 2 == 0) outer else inner
        val ang = Math.toRadians(rotationDeg + i * 180.0 / points)
        val x = center.x + (cos(ang) * r).toFloat()
        val y = center.y + (sin(ang) * r).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    return p
}

/**
 * 보드(30칸 육각형)를 Canvas 안에 맞추는 좌표 변환.
 *
 * core 의 [com.glassterra.core.HexCoord.toPixel] 단위(칸 중심 간 거리 1)를 그대로 쓰고
 * 가로는 +0.5 단위만큼 밀어 화면 가운데에 맞춘다.
 */
data class BoardGeom(
    val width: Float,
    val height: Float,
    /** 1 단위 = 픽셀. */
    val s: Float,
    val cx: Float,
    val cy: Float,
    /** 육각형 외접원 반지름(픽셀) = s / √3. */
    val r: Float,
) {
    fun center(index: Int): Offset {
        val c = Board.COORDS[index]
        return Offset(
            cx + (c.q + c.r / 2f + 0.5f) * s,
            cy + c.r * 0.8660254f * s,
        )
    }

    fun toPx(ux: Float, uy: Float): Offset = Offset(cx + (ux + 0.5f) * s, cy + uy * s)

    fun hit(off: Offset): Int {
        var best = -1
        var bestD = Float.MAX_VALUE
        for (i in Board.COORDS.indices) {
            val c = center(i)
            val dx = c.x - off.x
            val dy = c.y - off.y
            val d = dx * dx + dy * dy
            if (d < bestD) {
                bestD = d
                best = i
            }
        }
        val lim = r * 1.03f
        return if (best >= 0 && bestD <= lim * lim) best else -1
    }

    companion object {
        fun of(w: Float, h: Float): BoardGeom {
            val padX = w * 0.025f + 4f
            val padY = h * 0.02f + 4f
            val aw = (w - padX * 2f).coerceAtLeast(1f)
            val ah = (h - padY * 2f).coerceAtLeast(1f)
            // 보드 외곽: 가로 6.0 단위, 세로 약 6.35 단위 (+ 타일 두께·글로우 여유)
            val s = min(aw / 6.10f, ah / 6.52f)
            return BoardGeom(w, h, s, w / 2f, h / 2f, s / 1.7320508f)
        }
    }
}

// ---------------------------------------------------------------------------
// 이징
// ---------------------------------------------------------------------------
fun easeOutCubic(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    val inv = 1f - x
    return 1f - inv * inv * inv
}

fun easeOutBack(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val inv = x - 1f
    return 1f + c3 * inv * inv * inv + c1 * inv * inv
}

fun easeInOutQuad(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return if (x < 0.5f) {
        2f * x * x
    } else {
        val v = -2f * x + 2f
        1f - (v * v) / 2f
    }
}

// ---------------------------------------------------------------------------
// 글자 (네이티브 캔버스 — 외곽선 + 굵은 숫자)
// ---------------------------------------------------------------------------
private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    isSubpixelText = true
}

private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    isSubpixelText = true
    style = Paint.Style.STROKE
    strokeJoin = Paint.Join.ROUND
}

/** 가운데 정렬 + 어두운 외곽선이 있는 글자. 숫자 가독성을 최우선으로 한다. */
fun DrawScope.drawOutlinedText(
    text: String,
    cx: Float,
    cy: Float,
    sizePx: Float,
    fill: Color,
    stroke: Color = Color(0xF004151A),
    strokeWidthPx: Float = sizePx * 0.18f,
    bold: Boolean = true,
) {
    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        fillPaint.textSize = sizePx
        fillPaint.color = fill.toArgb()
        fillPaint.typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        strokePaint.textSize = sizePx
        strokePaint.strokeWidth = strokeWidthPx
        strokePaint.color = stroke.toArgb()
        strokePaint.typeface = fillPaint.typeface
        val baseline = cy - (fillPaint.ascent() + fillPaint.descent()) / 2f
        if (strokeWidthPx > 0f && stroke.alpha > 0.01f) native.drawText(text, cx, baseline, strokePaint)
        native.drawText(text, cx, baseline, fillPaint)
    }
}

// ---------------------------------------------------------------------------
// 색맹 보조 문양 (산호=원 · 민트=마름모 · 블루=물결 · 골드=별)
// ---------------------------------------------------------------------------
fun DrawScope.drawPatternGlyph(
    color: TileColor,
    center: Offset,
    size: Float,
    tint: Color,
    stroke: Float = size * 0.16f,
) {
    when (color) {
        TileColor.CORAL -> {
            drawCircle(tint, radius = size * 0.58f, center = center, style = Stroke(width = stroke))
            drawCircle(tint, radius = size * 0.16f, center = center)
        }
        TileColor.MINT -> {
            val p = Path().apply {
                moveTo(center.x, center.y - size * 0.74f)
                lineTo(center.x + size * 0.62f, center.y)
                lineTo(center.x, center.y + size * 0.74f)
                lineTo(center.x - size * 0.62f, center.y)
                close()
            }
            drawPath(p, tint, style = Stroke(width = stroke, join = StrokeJoin.Round, cap = StrokeCap.Round))
        }
        TileColor.BLUE -> {
            val w = size * 0.88f
            val h = size * 0.60f
            val p = Path().apply {
                moveTo(center.x - w, center.y)
                cubicTo(center.x - w * 0.66f, center.y - h, center.x - w * 0.33f, center.y - h, center.x, center.y)
                cubicTo(center.x + w * 0.33f, center.y + h, center.x + w * 0.66f, center.y + h, center.x + w, center.y)
            }
            drawPath(p, tint, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        TileColor.GOLD -> {
            drawPath(starPath(center, size * 0.86f, size * 0.38f), tint)
        }
    }
}

// ---------------------------------------------------------------------------
// 유리 타일 그리기
// ---------------------------------------------------------------------------

/** 빈 칸의 유리 패드. */
fun DrawScope.drawCellBase(center: Offset, r: Float, emphasized: Boolean = false) {
    val rad = r * 0.93f
    val pad = hexPath(center, rad)
    drawPath(
        path = pad,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF123841), Color(0xFF0A232A), Color(0xFF05171D)),
            startY = center.y - rad,
            endY = center.y + rad,
        ),
    )
    drawPath(
        path = hexPath(center, rad * 0.94f),
        color = Color(0xFF9BF4EA),
        alpha = if (emphasized) 0.14f else 0.07f,
        style = Stroke(width = 1.dp.toPx()),
    )
    drawPath(
        path = pad,
        color = Color(0xFF46D9CE),
        alpha = if (emphasized) 0.42f else 0.20f,
        style = Stroke(width = 1.2.dp.toPx()),
    )
}

/**
 * 반투명 유리·보석 타일 하나.
 *
 * - 수량이 클수록 옆면(두께)이 두꺼워져 "스택 높이"가 보인다.
 * - 위면은 밝은 유리 그라디언트 + 테두리 광택 하이라이트 + 반사 점.
 * - 숫자(수량)는 어두운 원판 위 흰색 굵은 글자 + 외곽선으로 가독성을 최우선.
 * - 색맹 보조: 가운데 옅은 문양 + 모서리 배지 아이콘.
 *
 * @param r 칸 외접원 반지름(픽셀)
 * @param showCount false 면 트레이 타일처럼 숫자 없이 문양만 크게 그린다.
 */
fun DrawScope.drawGem(
    center: Offset,
    r: Float,
    color: TileColor,
    count: Int,
    scale: Float = 1f,
    alpha: Float = 1f,
    showCount: Boolean = true,
    glow: Float = 0f,
    glowColor: Color = color.palette().glow,
) {
    if (alpha <= 0.01f) return
    val pal = color.palette()
    val R = r * 0.90f * scale
    val level = ((count - 1).coerceIn(0, 8)) / 8f
    val thick = R * (0.09f + 0.21f * level)
    val top = Offset(center.x, center.y - thick * 0.45f)

    // 부드러운 그림자
    drawPath(
        path = hexPath(Offset(center.x, center.y + thick * 0.5f + R * 0.12f), R * 0.98f),
        color = Color.Black.copy(alpha = 0.34f * alpha),
    )

    // 옆면(두께) — 아래쪽 두 변을 밀어낸 벽
    val v = hexVertices(top, R)
    val shift = thick
    val side = Path().apply {
        moveTo(v[2].x, v[2].y)
        lineTo(v[2].x, v[2].y + shift)
        lineTo(v[3].x, v[3].y + shift)
        lineTo(v[4].x, v[4].y + shift)
        lineTo(v[4].x, v[4].y)
        lineTo(v[3].x, v[3].y)
        close()
    }
    drawPath(
        path = side,
        brush = Brush.verticalGradient(
            colors = listOf(
                shade(pal.main, 0.42f).copy(alpha = 0.92f * alpha),
                shade(pal.dark, 0.40f).copy(alpha = 0.96f * alpha),
            ),
            startY = top.y + R * 0.4f,
            endY = top.y + shift + R,
        ),
    )

    // 위면 — 반투명 유리 그라디언트
    val topPath = hexPath(top, R)
    drawPath(
        path = topPath,
        brush = Brush.linearGradient(
            colors = listOf(
                pal.light.copy(alpha = 0.96f * alpha),
                pal.main.copy(alpha = 0.94f * alpha),
                pal.dark.copy(alpha = 0.96f * alpha),
            ),
            start = Offset(top.x - R * 0.75f, top.y - R * 0.95f),
            end = Offset(top.x + R * 0.85f, top.y + R * 0.95f),
        ),
    )

    // 테두리 광택: 안쪽 유리 면을 따라 왼쪽 위 → 오른쪽 아래로 흐르는 하이라이트
    drawPath(
        path = hexPath(top, R * 0.80f),
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.72f * alpha),
                Color.White.copy(alpha = 0.16f * alpha),
                Color.Transparent,
            ),
            start = Offset(top.x - R * 0.55f, top.y - R * 0.80f),
            end = Offset(top.x + R * 0.55f, top.y + R * 0.60f),
        ),
        style = Stroke(width = R * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // 반사 점 (왼쪽 위 유리 광택)
    rotate(degrees = -24f, pivot = Offset(top.x - R * 0.34f, top.y - R * 0.42f)) {
        drawOval(
            color = Color.White.copy(alpha = 0.46f * alpha),
            topLeft = Offset(top.x - R * 0.56f, top.y - R * 0.54f),
            size = Size(R * 0.44f, R * 0.20f),
        )
    }

    // 바깥 테두리: 어두운 선 위에 밝은 유리 림을 얹어 또렷하게
    drawPath(
        path = topPath,
        color = Color(0xFF031216).copy(alpha = 0.55f * alpha),
        style = Stroke(width = 2.4.dp.toPx()),
    )
    drawPath(
        path = topPath,
        color = lighten(pal.light, 0.25f).copy(alpha = 0.62f * alpha),
        style = Stroke(width = 1.1.dp.toPx()),
    )

    if (showCount) {
        // 색맹 보조 워터마크 문양 (숫자 뒤)
        drawPatternGlyph(
            color = color,
            center = Offset(top.x, top.y),
            size = R * 0.74f,
            tint = Color.White.copy(alpha = 0.20f * alpha),
        )
        // 숫자 원판 (가독성 최우선)
        drawCircle(
            color = Color(0xFF03141A).copy(alpha = 0.34f * alpha),
            radius = R * 0.47f,
            center = top,
        )
        // 수량 숫자
        drawOutlinedText(
            text = count.toString(),
            cx = top.x,
            cy = top.y,
            sizePx = R * 0.94f,
            fill = Color.White.copy(alpha = alpha),
            stroke = Color(0xF0031218).copy(alpha = 0.92f * alpha),
            strokeWidthPx = R * 0.17f,
        )
        // 모서리 배지 (색맹 보조 아이콘)
        val badge = Offset(top.x + R * 0.50f, top.y - R * 0.47f)
        drawCircle(color = Color(0xFF03141A).copy(alpha = 0.66f * alpha), radius = R * 0.25f, center = badge)
        drawCircle(
            color = pal.light.copy(alpha = 0.85f * alpha),
            radius = R * 0.25f,
            center = badge,
            style = Stroke(width = R * 0.05f),
        )
        drawPatternGlyph(
            color = color,
            center = badge,
            size = R * 0.235f,
            tint = Color.White.copy(alpha = 0.95f * alpha),
            stroke = R * 0.06f,
        )
    } else {
        // 트레이 타일: 문양을 크게 그려 색 구분을 돕는다.
        drawPatternGlyph(
            color = color,
            center = top,
            size = R * 0.62f,
            tint = Color.White.copy(alpha = 0.90f * alpha),
            stroke = R * 0.14f,
        )
    }

    if (glow > 0f) {
        drawPath(
            path = hexPath(top, R * 1.04f),
            color = glowColor.copy(alpha = 0.75f * glow.coerceIn(0f, 1f)),
            style = Stroke(width = 3.dp.toPx()),
        )
    }
}
