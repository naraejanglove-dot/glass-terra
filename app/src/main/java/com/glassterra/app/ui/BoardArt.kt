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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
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
            // 보드 외곽(오크 테두리+유리 림+그림자 여유): 가로 6.62, 세로 6.80 단위
            val s = min(aw / 6.62f, ah / 6.80f)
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

/**
 * 빈 칸의 유리 패드 — 안으로 꺼진(recessed) 반투명 유리 오목면.
 * 위쪽은 어둡게 들어가고 아래쪽 가장자리에서 빛이 반사되며, 안쪽에 옅은 유리 그림자가 진다.
 */
fun DrawScope.drawCellBase(center: Offset, r: Float, emphasized: Boolean = false, ambient: Float = 0f) {
    val rad = r * 0.93f
    val pad = hexPath(center, rad)
    // 꺼진 칸 바닥: 위가 어둡고 아래가 살짝 밝은 유리 그라데이션
    drawPath(
        path = pad,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF072027), Color(0xFF0B2A32), Color(0xFF0F3740), Color(0xFF0A262D)),
            startY = center.y - rad,
            endY = center.y + rad,
        ),
    )
    // 안쪽 그림자 (위·왼쪽에서 드리워진 오목한 그늘)
    drawPath(
        path = pad,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF010B0E).copy(alpha = 0.50f), Color(0xFF010B0E).copy(alpha = 0.10f), Color.Transparent),
            start = Offset(center.x - rad * 0.6f, center.y - rad),
            end = Offset(center.x + rad * 0.5f, center.y + rad * 0.4f),
        ),
    )
    // 아래쪽 유리 가장자리 반사
    drawLine(
        color = Color(0xFF9BF4EA).copy(alpha = if (emphasized) 0.30f else 0.16f),
        start = Offset(center.x - rad * 0.42f, center.y + rad * 0.80f),
        end = Offset(center.x + rad * 0.42f, center.y + rad * 0.80f),
        strokeWidth = 1.4.dp.toPx(),
        cap = StrokeCap.Round,
    )
    // 안쪽 얇은 베벨
    drawPath(
        path = hexPath(center, rad * 0.92f),
        color = Color(0xFF9BF4EA).copy(alpha = if (emphasized) 0.16f else 0.075f),
        style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round),
    )
    // 바깥 테두리: 어두운 홈 + 청록 유리 림 (강조 시 맥동하는 빛)
    drawPath(
        path = hexPath(center, rad * 1.0f),
        color = Color(0xFF021014).copy(alpha = 0.75f),
        style = Stroke(width = 2.0.dp.toPx(), join = StrokeJoin.Round),
    )
    val pulse = if (emphasized) 0.34f + 0.12f * sin(ambient * 4.0f) else 0.22f
    drawPath(
        path = hexPath(center, rad * 0.985f),
        color = Color(0xFF46D9CE).copy(alpha = pulse),
        style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round),
    )
}

/**
 * 반투명 유리·보석 타일 하나 (v2.2 아트 디렉션: 내부 그라데이션·베벨·스페큘러 하이라이트·스택 층수별 입체감).
 *
 * - 수량이 클수록 옆면(두께)이 두꺼워지고 층 흔적이 생겨 "스택 높이"가 보인다.
 * - 위면은 밝은 유리 그라데이션 + 안쪽 라디얼 음영 + 베벨(facet) + 반사 점·별 반짝임.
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
    ambient: Float = 0f,
) {
    if (alpha <= 0.01f) return
    val pal = color.palette()
    val R = r * 0.90f * scale
    val level = ((count - 1).coerceIn(0, 8)) / 8f
    val thick = R * (0.09f + 0.27f * level)
    val top = Offset(center.x, center.y - thick * 0.45f)

    // 부드러운 그림자
    drawPath(
        path = hexPath(Offset(center.x, center.y + thick * 0.5f + R * 0.13f), R * 1.0f),
        color = Color.Black.copy(alpha = 0.38f * alpha),
    )

    // 옆면(두께) — 아래쪽 두 변을 밀어낸 벽. 스택이 높을수록 두껍고 층이 보인다.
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
                shade(pal.main, 0.30f).copy(alpha = 0.94f * alpha),
                shade(pal.dark, 0.46f).copy(alpha = 0.97f * alpha),
            ),
            startY = top.y + R * 0.4f,
            endY = top.y + shift + R,
        ),
    )
    // 스택 층 흔적: 수량이 3 이상이면 옆면에 유리 판이 겹겹이 쌓인 선이 보인다.
    val layers = ((count - 1).coerceIn(0, 8)) / 2
    if (layers >= 1) {
        val minX = v[2].x
        val maxX = v[4].x
        for (k in 1..layers) {
            val f = k / (layers + 1f)
            val y = top.y + R * 0.62f + shift * f
            val half = (maxX - minX) * (0.82f - 0.30f * f)
            drawLine(
                color = lighten(pal.light, 0.2f).copy(alpha = 0.30f * alpha),
                start = Offset(top.x - half, y),
                end = Offset(top.x + half, y),
                strokeWidth = (R * 0.035f).coerceAtLeast(1.1f),
                cap = StrokeCap.Round,
            )
        }
    }
    // 옆면 왼쪽·오른쪽 모서리 하이라이트
    drawLine(
        color = pal.light.copy(alpha = 0.42f * alpha),
        start = Offset(v[2].x, v[2].y + R * 0.04f),
        end = Offset(v[2].x, v[2].y + shift),
        strokeWidth = R * 0.055f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = pal.light.copy(alpha = 0.26f * alpha),
        start = Offset(v[4].x, v[4].y + R * 0.04f),
        end = Offset(v[4].x, v[4].y + shift),
        strokeWidth = R * 0.045f,
        cap = StrokeCap.Round,
    )
    // 옆면 아래 유리 굴절 반사: 두께 바닥면을 따라 밝은 가는 선 (스택이 높을수록 또렷)
    drawLine(
        color = lighten(pal.light, 0.35f).copy(alpha = (0.30f + 0.25f * level) * alpha),
        start = Offset(v[4].x + R * 0.05f, v[4].y + shift - R * 0.03f),
        end = Offset(v[3].x, v[3].y + shift - R * 0.03f),
        strokeWidth = (R * 0.05f).coerceAtLeast(1.2f),
        cap = StrokeCap.Round,
    )
    drawLine(
        color = lighten(pal.main, 0.30f).copy(alpha = (0.22f + 0.20f * level) * alpha),
        start = Offset(v[3].x, v[3].y + shift - R * 0.03f),
        end = Offset(v[2].x - R * 0.05f, v[2].y + shift - R * 0.03f),
        strokeWidth = (R * 0.045f).coerceAtLeast(1.1f),
        cap = StrokeCap.Round,
    )

    // 위면 — 반투명 유리 그라데이션 (대각선)
    val topPath = hexPath(top, R)
    drawPath(
        path = topPath,
        brush = Brush.linearGradient(
            colors = listOf(
                lighten(pal.light, 0.12f).copy(alpha = 0.97f * alpha),
                pal.main.copy(alpha = 0.95f * alpha),
                pal.dark.copy(alpha = 0.97f * alpha),
            ),
            start = Offset(top.x - R * 0.80f, top.y - R * 1.0f),
            end = Offset(top.x + R * 0.90f, top.y + R * 1.0f),
        ),
    )
    // 안쪽 빛굴절: 왼쪽 위에서 번지는 밝은 무리
    drawPath(
        path = topPath,
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.52f * alpha),
                pal.light.copy(alpha = 0.18f * alpha),
                Color.Transparent,
            ),
            center = Offset(top.x - R * 0.28f, top.y - R * 0.34f),
            radius = R * 1.05f,
        ),
    )
    // 아래쪽 유리 굴절 그늘 (보석이 볼록해 보이게 하는 안쪽 음영)
    drawPath(
        path = topPath,
        brush = Brush.linearGradient(
            colors = listOf(Color.Transparent, Color.Transparent, pal.dark.copy(alpha = 0.34f * alpha)),
            start = Offset(top.x - R * 0.2f, top.y - R * 0.5f),
            end = Offset(top.x + R * 0.75f, top.y + R * 0.95f),
        ),
    )
    // 보석 베벨(면): 안쪽 육각(0.70R)마다 꼭짓점에서 이어지는 가는 면 경계선
    val inner = hexVertices(top, R * 0.70f)
    val innerPath = Path().apply {
        moveTo(inner[0].x, inner[0].y)
        for (k in 1 until 6) lineTo(inner[k].x, inner[k].y)
        close()
    }
    for (k in 0 until 6) {
        drawLine(
            color = Color.White.copy(alpha = (if (k == 0 || k == 5) 0.30f else 0.16f) * alpha),
            start = v[k],
            end = inner[k],
            strokeWidth = R * 0.028f,
        )
    }
    drawPath(
        path = innerPath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.42f * alpha),
                Color.White.copy(alpha = 0.06f * alpha),
                Color.Transparent,
            ),
            start = Offset(top.x - R * 0.6f, top.y - R * 0.7f),
            end = Offset(top.x + R * 0.6f, top.y + R * 0.6f),
        ),
        style = Stroke(width = R * 0.05f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
        path = hexPath(top, R * 0.82f),
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.78f * alpha),
                Color.White.copy(alpha = 0.14f * alpha),
                Color.Transparent,
            ),
            start = Offset(top.x - R * 0.55f, top.y - R * 0.82f),
            end = Offset(top.x + R * 0.50f, top.y + R * 0.55f),
        ),
        style = Stroke(width = R * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // 스페큘러 반사: 왼쪽 위 유리 광택 타원 + 오른쪽 위 작은 별 반짝임
    rotate(degrees = -24f, pivot = Offset(top.x - R * 0.34f, top.y - R * 0.42f)) {
        drawOval(
            color = Color.White.copy(alpha = 0.62f * alpha),
            topLeft = Offset(top.x - R * 0.58f, top.y - R * 0.56f),
            size = Size(R * 0.46f, R * 0.19f),
        )
        drawOval(
            color = Color.White.copy(alpha = 0.30f * alpha),
            topLeft = Offset(top.x - R * 0.44f, top.y - R * 0.36f),
            size = Size(R * 0.20f, R * 0.075f),
        )
    }
    drawCircle(
        color = Color.White.copy(alpha = 0.42f * alpha),
        radius = R * 0.075f,
        center = Offset(top.x - R * 0.20f, top.y - R * 0.58f),
    )
    // 오른쪽 아래 작은 굴절 반사 (반대쪽 빛 맺힘)
    rotate(degrees = 30f, pivot = Offset(top.x + R * 0.40f, top.y + R * 0.42f)) {
        drawOval(
            color = pal.light.copy(alpha = 0.28f * alpha),
            topLeft = Offset(top.x + R * 0.16f, top.y + R * 0.46f),
            size = Size(R * 0.34f, R * 0.10f),
        )
    }
    // 위쪽 두 모서리 크리스프 스페큘러 하이라이트
    drawLine(
        color = Color.White.copy(alpha = 0.80f * alpha),
        start = Offset(v[5].x, v[5].y),
        end = Offset(v[0].x, v[0].y),
        strokeWidth = R * 0.055f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = Color.White.copy(alpha = 0.46f * alpha),
        start = Offset(v[0].x, v[0].y),
        end = Offset(v[1].x, v[1].y),
        strokeWidth = R * 0.045f,
        cap = StrokeCap.Round,
    )
    // 은은한 반짝임 (가만히 있어도 아주 천천히 반짝인다)
    val twinkle = 0.55f + 0.45f * sin(ambient * 1.7f + count * 0.7f + color.ordinal * 1.3f)
    drawPath(
        path = starPath(Offset(top.x + R * 0.36f, top.y + R * 0.20f), R * 0.17f * (0.8f + 0.35f * twinkle), R * 0.045f, points = 4, rotationDeg = 0f),
        color = Color.White.copy(alpha = 0.60f * alpha * twinkle),
    )
    // 수량이 많을수록(6개 이상) 보석 림에 프리즘 빛이 한 겹 돈다
    if (count >= 6) {
        val lvl = ((count - 6) / 3f).coerceIn(0f, 1f)
        drawPath(
            path = hexPath(top, R * 1.035f),
            brush = Brush.sweepGradient(
                colors = listOf(
                    pal.light.copy(alpha = 0.55f * alpha * lvl), Color.White.copy(alpha = 0.20f * alpha * lvl),
                    pal.light.copy(alpha = 0.55f * alpha * lvl), Color.White.copy(alpha = 0.20f * alpha * lvl),
                    pal.light.copy(alpha = 0.55f * alpha * lvl),
                ),
                center = top,
            ),
            style = Stroke(width = R * 0.05f),
        )
    }

    // 바깥 테두리: 어두운 선 위에 밝은 유리 림을 얹어 또렷하게
    drawPath(
        path = topPath,
        color = Color(0xFF031216).copy(alpha = 0.60f * alpha),
        style = Stroke(width = 2.5.dp.toPx()),
    )
    drawPath(
        path = topPath,
        color = lighten(pal.light, 0.28f).copy(alpha = 0.66f * alpha),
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
        // 숫자 원판 (가독성 최우선): 이중 원판 + 얇은 림
        drawCircle(
            color = Color(0xFF03141A).copy(alpha = 0.30f * alpha),
            radius = R * 0.52f,
            center = top,
        )
        drawCircle(
            color = Color(0xFF03141A).copy(alpha = 0.36f * alpha),
            radius = R * 0.455f,
            center = top,
        )
        drawCircle(
            color = pal.light.copy(alpha = 0.28f * alpha),
            radius = R * 0.455f,
            center = top,
            style = Stroke(width = R * 0.035f),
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
        drawCircle(color = Color(0xFF03141A).copy(alpha = 0.70f * alpha), radius = R * 0.255f, center = badge)
        drawCircle(
            color = pal.light.copy(alpha = 0.88f * alpha),
            radius = R * 0.255f,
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
            color = glowColor.copy(alpha = 0.78f * glow.coerceIn(0f, 1f)),
            style = Stroke(width = 3.2.dp.toPx()),
        )
        drawPath(
            path = hexPath(top, R * 1.12f),
            color = glowColor.copy(alpha = 0.28f * glow.coerceIn(0f, 1f)),
            style = Stroke(width = 2.0.dp.toPx()),
        )
    }
}

// ---------------------------------------------------------------------------
// Phase 2 특수 그래픽: 프리즘 타일 · 태양꽃 · 봉인된 유리 · 유리 보드 프레임
// ---------------------------------------------------------------------------

/** 무지갯빛 프리즘 타일 (v2.7 §2.1, v2.9 §5.1). 회전하는 스펙트럼 그라데이션 + 삼각기둥 아이콘. */
fun DrawScope.drawPrismGem(
    center: Offset,
    r: Float,
    scale: Float = 1f,
    alpha: Float = 1f,
    glow: Float = 0f,
    ambient: Float = 0f,
) {
    if (alpha <= 0.01f) return
    val R = r * 0.90f * scale
    val thick = R * 0.14f
    val top = Offset(center.x, center.y - thick * 0.45f)

    drawPath(
        path = hexPath(Offset(center.x, center.y + thick * 0.5f + R * 0.13f), R * 1.0f),
        color = Color.Black.copy(alpha = 0.36f * alpha),
    )
    val v = hexVertices(top, R)
    val side = Path().apply {
        moveTo(v[2].x, v[2].y)
        lineTo(v[2].x, v[2].y + thick)
        lineTo(v[4].x, v[4].y + thick)
        lineTo(v[4].x, v[4].y)
        lineTo(v[3].x, v[3].y)
        close()
    }
    drawPath(side, brush = Brush.verticalGradient(listOf(Color(0xFF6F7FB8).copy(alpha = 0.9f * alpha), Color(0xFF2B3468).copy(alpha = 0.95f * alpha))))

    val topPath = hexPath(top, R)
    // 시간에 따라 무지갯빛 무늬가 천천히 흐른다(색 목록을 한 칸씩 돌린다).
    val rainbowBase = listOf(
        Color(0xFFFFA8C8), Color(0xFFFFD98A), Color(0xFFB8FFD8),
        Color(0xFF9BE8FF), Color(0xFFB8B3FF), Color(0xFFF2A8FF),
    )
    val shift = ((ambient * 0.9f).toInt() % rainbowBase.size + rainbowBase.size) % rainbowBase.size
    val rainbow = List(rainbowBase.size) { rainbowBase[(it + shift) % rainbowBase.size] } + rainbowBase[shift]
    drawPath(topPath, brush = Brush.sweepGradient(rainbow, center = top))
    // 유리처럼 밝게 비치는 흰 그라데이션
    drawPath(
        path = topPath,
        brush = Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.62f * alpha), Color.White.copy(alpha = 0.06f * alpha), Color.Transparent),
            start = Offset(top.x - R * 0.8f, top.y - R * 0.95f),
            end = Offset(top.x + R * 0.7f, top.y + R * 0.8f),
        ),
    )
    // 베벨 + 반사
    drawPath(
        path = hexPath(top, R * 0.80f),
        color = Color.White.copy(alpha = 0.55f * alpha),
        style = Stroke(width = R * 0.065f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    rotate(degrees = -24f, pivot = Offset(top.x - R * 0.36f, top.y - R * 0.44f)) {
        drawOval(
            color = Color.White.copy(alpha = 0.72f * alpha),
            topLeft = Offset(top.x - R * 0.60f, top.y - R * 0.58f),
            size = Size(R * 0.46f, R * 0.19f),
        )
    }
    // 삼각 프리즘 아이콘(가운데)과 빛줄기
    val tri = Path().apply {
        moveTo(top.x, top.y - R * 0.40f)
        lineTo(top.x + R * 0.40f, top.y + R * 0.30f)
        lineTo(top.x - R * 0.40f, top.y + R * 0.30f)
        close()
    }
    drawPath(tri, color = Color(0xCCFFFFFF).copy(alpha = 0.86f * alpha))
    drawPath(tri, color = Color(0xFF3A3F78).copy(alpha = 0.65f * alpha), style = Stroke(width = R * 0.065f, join = StrokeJoin.Round))
    drawLine(
        color = Color.White.copy(alpha = 0.85f * alpha),
        start = Offset(top.x - R * 0.62f, top.y + R * 0.02f),
        end = Offset(top.x - R * 0.24f, top.y + R * 0.02f),
        strokeWidth = R * 0.06f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = Color(0xFFFFF3B0).copy(alpha = 0.9f * alpha),
        start = Offset(top.x + R * 0.18f, top.y + R * 0.10f),
        end = Offset(top.x + R * 0.62f, top.y + R * 0.22f),
        strokeWidth = R * 0.06f,
        cap = StrokeCap.Round,
    )

    drawPath(topPath, color = Color(0xFF1B1E44).copy(alpha = 0.55f * alpha), style = Stroke(width = 2.4.dp.toPx()))
    drawPath(topPath, color = Color.White.copy(alpha = 0.80f * alpha), style = Stroke(width = 1.1.dp.toPx()))
    if (glow > 0f) {
        drawPath(
            path = hexPath(top, R * 1.06f),
            color = Color(0xFFFFF3C8).copy(alpha = 0.80f * glow.coerceIn(0f, 1f)),
            style = Stroke(width = 3.2.dp.toPx()),
        )
    }
}

/** 봉인된 유리(장애물)의 결정 테두리와 내구도 표시 (v2.7 §4.1, v2.9 §6). */
fun DrawScope.drawSealFrame(center: Offset, r: Float, hp: Int, ambient: Float = 0f) {
    if (hp <= 0) return
    val R = r * 0.955f
    val pulse = 0.5f + 0.5f * sin(ambient * 2.4f + center.x * 0.01f)
    // 냉빛 결정 띠
    val band = hexPath(center, R)
    drawPath(
        path = band,
        color = Color(0xFFAEEBFF).copy(alpha = 0.16f + 0.07f * pulse),
        style = Stroke(width = r * 0.15f, join = StrokeJoin.Round),
    )
    drawPath(
        path = hexPath(center, R),
        color = Color(0xFFD8F8FF).copy(alpha = 0.72f + 0.18f * pulse),
        style = Stroke(width = r * 0.055f, join = StrokeJoin.Round),
    )
    drawPath(
        path = hexPath(center, R * 0.90f),
        color = Color(0xFF7FD8F2).copy(alpha = 0.45f),
        style = Stroke(width = r * 0.03f, join = StrokeJoin.Round),
    )
    // 결정 꼭짓점 반짝임 (위 꼭짓점 + 양옆)
    val v = hexVertices(center, R)
    for (k in intArrayOf(0, 1, 5)) {
        drawCircle(Color.White.copy(alpha = 0.55f + 0.3f * pulse), radius = r * 0.055f, center = v[k])
    }
    // 내구도 다이아몬드 핍 (아래쪽)
    val pipCy = center.y + r * 0.62f
    for (k in 0 until 2) {
        val cx = center.x + (k - 0.5f) * r * 0.26f
        val filled = k < hp
        val p = Path().apply {
            moveTo(cx, pipCy - r * 0.085f)
            lineTo(cx + r * 0.075f, pipCy)
            lineTo(cx, pipCy + r * 0.085f)
            lineTo(cx - r * 0.075f, pipCy)
            close()
        }
        drawPath(p, color = if (filled) Color(0xFFD8F8FF).copy(alpha = 0.95f) else Color(0xFF0A2A33).copy(alpha = 0.7f))
        drawPath(p, color = Color(0xFF2D6A7C).copy(alpha = 0.8f), style = Stroke(width = r * 0.022f))
    }
}

/** 균열 이펙트: 봉인 유리에 금이 번지는 선. [progress] 0..1 */
fun DrawScope.drawSealCrackFx(center: Offset, r: Float, progress: Float, broken: Boolean) {
    val a = if (broken) (1f - progress).coerceIn(0f, 1f) else (1f - progress * 0.55f).coerceIn(0f, 1f)
    if (a <= 0.02f) return
    val grow = if (broken) 1f else easeOutCubic((progress / 0.35f).coerceAtMost(1f))
    val col = Color(0xFFE6FBFF).copy(alpha = 0.92f * a)
    val edge = Color(0xFF6CC5DE).copy(alpha = 0.75f * a)
    val cracks = if (broken) 6 else 3
    for (i in 0 until cracks) {
        val ang = Math.toRadians((60.0 * i - 90.0 + 30.0) * 1.0)
        val dx = cos(ang).toFloat()
        val dy = sin(ang).toFloat()
        val len = r * (if (broken) 1.10f else 0.95f) * grow
        val p = Path().apply {
            moveTo(center.x + dx * len, center.y + dy * len)
            lineTo(center.x + dx * len * 0.66f - dy * r * 0.10f, center.y + dy * len * 0.66f + dx * r * 0.10f)
            lineTo(center.x + dx * len * 0.36f + dy * r * 0.07f, center.y + dy * len * 0.36f - dx * r * 0.07f)
            lineTo(center.x + dx * r * 0.08f, center.y + dy * r * 0.08f)
        }
        drawPath(p, col, style = Stroke(width = r * 0.05f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(p, Color(0xFF6CC5DE).copy(alpha = 0.35f * a), style = Stroke(width = r * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    if (broken) {
        drawCircle(Color(0xFFD8F8FF).copy(alpha = 0.55f * a), radius = r * 1.1f * progress, center = center)
    }
}

/**
 * 보드 전체를 감싸는 「오크 나무 테두리 + 반투명 유리 판」 프레임 (v2.2).
 * - 바깥: 따뜻한 오크 나무 림(나뭇결·베벨 하이라이트) + 모서리 황동 리벳
 * - 안쪽: 짙은 청록 반투명 유리 판(위→아래 그라디언트, 은은한 중앙 빛, 사선 굴절 광택)
 * - 얇은 흰색 하이라이트 테두리 + 이중 헤어라인 + 부드러운 깊이 그림자
 */
fun DrawScope.drawBoardFrame(g: BoardGeom) {
    val pad = g.r * 0.24f
    val pts = ArrayList<Offset>(Board.SIZE * 6)
    for (i in Board.COORDS.indices) {
        val c = g.center(i)
        for (v in hexVertices(c, g.r * 1.02f + pad * 0.16f)) pts += v
    }
    val hull = convexHull(pts)
    if (hull.size < 3) return
    var mcx = 0f
    var mcy = 0f
    for (h in hull) {
        mcx += h.x
        mcy += h.y
    }
    mcx /= hull.size
    mcy /= hull.size

    // 0) 부드러운 깊이 그림자 (아래로 살짝)
    val shadowPath = scaledHullPath(hull, mcx, mcy, 1.065f)
    translate(top = 4.dp.toPx()) {
        drawPath(shadowPath, Color(0xFF010A0D).copy(alpha = 0.42f))
        drawPath(shadowPath, Color(0xFF010A0D).copy(alpha = 0.26f), style = Stroke(width = 12.dp.toPx(), join = StrokeJoin.Round))
    }

    // 1) 오크 나무 테두리
    val outer = scaledHullPath(hull, mcx, mcy, 1.072f)
    drawPath(
        path = outer,
        brush = Brush.verticalGradient(
            colors = listOf(GT.OakHi, GT.OakLight, GT.Oak, GT.OakDark, GT.OakDeep),
            startY = mcy - g.s * 3.35f,
            endY = mcy + g.s * 3.35f,
        ),
    )
    // 나뭇결 결무늬(테두리를 따라 도는 두 줄)
    drawPath(scaledHullPath(hull, mcx, mcy, 1.050f), color = GT.OakDeep.copy(alpha = 0.30f), style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round))
    drawPath(scaledHullPath(hull, mcx, mcy, 1.030f), color = GT.OakHi.copy(alpha = 0.24f), style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round))
    // 위쪽 오크 띠의 가로 나뭇결
    val topY = hull.minOf { it.y }
    for (k in 0 until 3) {
        val yy = topY - g.r * 0.035f - k * 1.9.dp.toPx()
        drawLine(
            color = GT.OakDeep.copy(alpha = 0.18f),
            start = Offset(mcx - g.s * 2.1f + k * g.s * 0.16f, yy),
            end = Offset(mcx + g.s * 2.1f - k * g.s * 0.12f, yy + sin(k * 1.7f) * 1.2.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
    // 오크 테두리 바깥 하이라이트 + 어두운 외곽선
    drawPath(outer, color = GT.OakHi.copy(alpha = 0.62f), style = Stroke(width = 1.5.dp.toPx(), join = StrokeJoin.Round))
    drawPath(outer, color = Color(0xAA1A0E06), style = Stroke(width = 1.1.dp.toPx(), join = StrokeJoin.Round))

    // 2) 반투명 유리 판
    val glass = scaledHullPath(hull, mcx, mcy, 1.022f)
    drawPath(
        path = glass,
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF215E69).copy(alpha = 0.96f),
                Color(0xFF0E3640).copy(alpha = 0.96f),
                Color(0xFF061C22).copy(alpha = 0.97f),
            ),
            startY = mcy - g.s * 3.3f,
            endY = mcy + g.s * 3.3f,
        ),
    )
    // 가운데 은은한 청록 빛 번짐 + 아래쪽 그늘
    drawPath(
        path = glass,
        brush = Brush.radialGradient(
            colors = listOf(Color(0x4438D8C8), Color(0x1438D8C8), Color.Transparent),
            center = Offset(mcx, mcy - g.s * 0.5f),
            radius = g.s * 4.0f,
        ),
    )
    drawPath(
        path = glass,
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color(0xFF010C10).copy(alpha = 0.38f)),
            startY = mcy,
            endY = mcy + g.s * 3.3f,
        ),
    )
    // 유리 판 안쪽 사선 굴절 광택(왼쪽 위 대각선 띠 두 줄) + 옅은 프리즘 반사
    clipPath(glass) {
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.05f), Color.Transparent),
                start = Offset(mcx - g.s * 3.2f, mcy - g.s * 3.0f),
                end = Offset(mcx - g.s * 1.6f, mcy + g.s * 2.6f),
            ),
            start = Offset(mcx - g.s * 2.55f, mcy - g.s * 3.4f),
            end = Offset(mcx - g.s * 1.35f, mcy + g.s * 3.2f),
            strokeWidth = g.s * 0.52f,
            cap = StrokeCap.Round,
        )
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.10f), Color.Transparent),
                start = Offset(mcx - g.s * 3.2f, mcy - g.s * 3.0f),
                end = Offset(mcx - g.s * 1.6f, mcy + g.s * 2.6f),
            ),
            start = Offset(mcx - g.s * 1.75f, mcy - g.s * 3.4f),
            end = Offset(mcx - g.s * 0.55f, mcy + g.s * 3.2f),
            strokeWidth = g.s * 0.17f,
            cap = StrokeCap.Round,
        )
        // 오른쪽 아래 은은한 무지갯빛 반사 띠
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, Color(0xFFFFD0E0).copy(alpha = 0.08f), Color(0xFFB8FFE8).copy(alpha = 0.08f), Color(0xFFB8D8FF).copy(alpha = 0.07f), Color.Transparent),
                start = Offset(mcx + g.s * 1.0f, mcy + g.s * 1.2f),
                end = Offset(mcx + g.s * 3.2f, mcy - g.s * 0.4f),
            ),
            start = Offset(mcx + g.s * 2.05f, mcy + g.s * 3.3f),
            end = Offset(mcx + g.s * 1.55f, mcy - g.s * 3.3f),
            strokeWidth = g.s * 0.32f,
            cap = StrokeCap.Round,
        )
    }
    // 유리 판 테두리: 어두운 홈 + 밝은 유리 림 + 흰색 하이라이트
    drawPath(glass, color = Color(0xFF02141A).copy(alpha = 0.90f), style = Stroke(width = 3.4.dp.toPx(), join = StrokeJoin.Round))
    drawPath(
        path = glass,
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.86f), Color(0xFF9BF4EA).copy(alpha = 0.38f), Color.White.copy(alpha = 0.46f)),
            startY = mcy - g.s * 3.2f,
            endY = mcy + g.s * 3.2f,
        ),
        style = Stroke(width = 1.7.dp.toPx(), join = StrokeJoin.Round),
    )
    drawPath(scaledHullPath(hull, mcx, mcy, 1.014f), color = Color.White.copy(alpha = 0.30f), style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round))
    drawPath(scaledHullPath(hull, mcx, mcy, 0.998f), color = GT.Accent.copy(alpha = 0.14f), style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round))
    drawPath(scaledHullPath(hull, mcx, mcy, 0.958f), color = Color(0xFFBFFAF4).copy(alpha = 0.10f), style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round))

    // 3) 모서리 황동 리벳 (오크 테두리 위)
    for (h in hull) {
        val vx = mcx + (h.x - mcx) * 1.045f
        val vy = mcy + (h.y - mcy) * 1.045f
        drawCircle(GT.OakDeep.copy(alpha = 0.55f), radius = 3.9.dp.toPx(), center = Offset(vx, vy + 1.dp.toPx()))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(GT.GoldLight, GT.Gold, Color(0xFF8A5A16)),
                center = Offset(vx - 1.dp.toPx(), vy - 1.dp.toPx()),
                radius = 3.6.dp.toPx(),
            ),
            radius = 3.0.dp.toPx(),
            center = Offset(vx, vy),
        )
        drawCircle(Color(0xFF3A2408).copy(alpha = 0.55f), radius = 3.0.dp.toPx(), center = Offset(vx, vy), style = Stroke(width = 0.8.dp.toPx()))
        drawCircle(Color.White.copy(alpha = 0.85f), radius = 1.05.dp.toPx(), center = Offset(vx - 1.dp.toPx(), vy - 1.dp.toPx()))
    }
}

/** 볼록 껍질을 중심에서 [f] 배로 키운(또는 줄인) 둥근 경로. */
private fun scaledHullPath(hull: List<Offset>, cx: Float, cy: Float, f: Float): Path {
    val p = Path()
    for (i in hull.indices) {
        val x = cx + (hull[i].x - cx) * f
        val y = cy + (hull[i].y - cy) * f
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    return p
}

/** 볼록 껍질(monotonic chain) — 보드 프레임 외곽선 계산용. */
fun convexHull(points: List<Offset>): List<Offset> {
    if (points.size <= 3) return points
    val sorted = points.sortedWith(compareBy<Offset>({ it.x }, { it.y }))
    fun cross(o: Offset, a: Offset, b: Offset): Float =
        (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)
    val lower = ArrayList<Offset>()
    for (p in sorted) {
        while (lower.size >= 2 && cross(lower[lower.size - 2], lower[lower.size - 1], p) <= 0f) lower.removeAt(lower.size - 1)
        lower += p
    }
    val upper = ArrayList<Offset>()
    for (p in sorted.asReversed()) {
        while (upper.size >= 2 && cross(upper[upper.size - 2], upper[upper.size - 1], p) <= 0f) upper.removeAt(upper.size - 1)
        upper += p
    }
    lower.removeAt(lower.size - 1)
    upper.removeAt(upper.size - 1)
    return lower + upper
}

/** 태양꽃 아이콘(꽃잎 방사형 + 따뜻한 중심). 트레이 옆 버튼·에너지 미터에 쓴다. */
fun DrawScope.drawSunflowerGlyph(
    center: Offset,
    size: Float,
    ambient: Float = 0f,
    glow: Float = 0f,
    alpha: Float = 1f,
    dim: Boolean = false,
) {
    if (alpha <= 0.01f) return
    val petals = 12
    val spin = ambient * 12f
    for (i in 0 until petals) {
        val angDeg = spin + i * (360f / petals)
        val rad = Math.toRadians(angDeg.toDouble())
        val px = center.x + (cos(rad) * size * 0.56f).toFloat()
        val py = center.y + (sin(rad) * size * 0.56f).toFloat()
        val petalCol = if (dim) Color(0xFF54646A).copy(alpha = 0.65f * alpha) else Color(0xFFFFC94D).copy(alpha = 0.92f * alpha)
        rotate(degrees = angDeg, pivot = Offset(px, py)) {
            drawOval(
                color = petalCol,
                topLeft = Offset(px - size * 0.30f, py - size * 0.135f),
                size = Size(size * 0.60f, size * 0.27f),
            )
            drawOval(
                color = Color(0xFFFFF0B8).copy(alpha = 0.45f * alpha),
                topLeft = Offset(px - size * 0.20f, py - size * 0.10f),
                size = Size(size * 0.40f, size * 0.10f),
            )
        }
    }
    if (glow > 0f) {
        drawCircle(Color(0xFFFFE08A).copy(alpha = 0.30f * glow * alpha), radius = size * 0.85f, center = center)
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF6C8), Color(0xFFFFC94D), Color(0xFFB9731A)),
            center = Offset(center.x - size * 0.06f, center.y - size * 0.06f),
            radius = size * 0.42f,
        ),
        radius = size * 0.30f,
        center = center,
    )
    drawCircle(Color(0xFF8A5510).copy(alpha = 0.75f * alpha), radius = size * 0.30f, center = center, style = Stroke(width = size * 0.045f))
    drawCircle(Color.White.copy(alpha = 0.55f * alpha), radius = size * 0.07f, center = Offset(center.x - size * 0.10f, center.y - size * 0.10f))
}
