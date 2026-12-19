package com.glassterra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import com.glassterra.app.game.FrameClock
import com.glassterra.app.meta.Garden
import kotlin.math.cos
import kotlin.math.sin

/**
 * 햇살 온실 식물 3종 × 4단계(씨앗→새싹→봉오리→개화) 벡터 드로잉.
 *
 * 화분(테라코타) 위에 식물을 단계별로 그리고, 개화 단계에는 빛무리·꽃가루를 띄운다.
 * 미소녀 캐릭터·인물은 전혀 그리지 않는다(v2.2 아트 디렉션: 식물·유리·자연광).
 */
@Composable
fun PlantCanvas(
    plantId: String,
    stage: Int,
    clock: FrameClock,
    modifier: Modifier = Modifier,
    /** 성장 직후 톡 튀는 연출 시작 시각(0 이하면 없음). */
    popStartMs: Long = 0L,
    /** 개화 직후 꽃잎이 퍼지는 연출 시작 시각(0 이하면 없음). */
    bloomStartMs: Long = 0L,
    dim: Boolean = false,
) {
    Canvas(modifier) {
        val now = clock.nowMs
        val ambient = now / 1000f
        val pop = if (popStartMs > 0) {
            val p = ((now - popStartMs) / 520f).coerceIn(0f, 1f)
            1f + 0.22f * sin(p * Math.PI.toFloat()) * (1f - p * 0.35f)
        } else 1f
        val bloom = if (bloomStartMs > 0) ((now - bloomStartMs) / 900f).coerceIn(0f, 1f) else 1f
        drawPlantPot(
            plantId = plantId,
            stage = stage,
            center = Offset(size.width / 2f, size.height / 2f),
            size = size.minDimension,
            ambient = ambient,
            pop = pop,
            bloom = bloom,
            dim = dim,
        )
    }
}

/** 화분 + 식물 한 그루. [center] 는 화분과 식물 전체의 중심, [size] 는 대략적인 전체 크기. */
fun DrawScope.drawPlantPot(
    plantId: String,
    stage: Int,
    center: Offset,
    size: Float,
    ambient: Float,
    pop: Float = 1f,
    bloom: Float = 1f,
    dim: Boolean = false,
) {
    val cx = center.x
    val potW = size * 0.60f
    val potH = size * 0.30f
    val potTopY = center.y + size * 0.20f
    val soilY = potTopY
    val groundY = potTopY + potH * 0.92f

    // ---- 화분 그림자 ----
    drawOval(
        color = Color(0xFF01100F).copy(alpha = 0.42f),
        topLeft = Offset(cx - potW * 0.56f, groundY - potH * 0.14f),
        size = Size(potW * 1.12f, potH * 0.34f),
    )

    // ---- 식물 (화분 흙 위에서 자란다) ----
    scale(scaleX = pop, scaleY = pop, pivot = Offset(cx, soilY)) {
        when (plantId) {
            "sunfern" -> drawSunfern(cx, soilY, size, stage, ambient, bloom, dim)
            "dewbell" -> drawDewbell(cx, soilY, size, stage, ambient, bloom, dim)
            "glasslily" -> drawGlassLily(cx, soilY, size, stage, ambient, bloom, dim)
            else -> drawSunfern(cx, soilY, size, stage, ambient, bloom, dim)
        }
    }

    // ---- 화분 몸통 (테라코타) ----
    val topHalf = potW * 0.48f
    val botHalf = potW * 0.33f
    val body = Path().apply {
        moveTo(cx - topHalf, potTopY)
        lineTo(cx + topHalf, potTopY)
        lineTo(cx + botHalf, potTopY + potH)
        lineTo(cx - botHalf, potTopY + potH)
        close()
    }
    drawPath(
        path = body,
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFF8E4C2C), Color(0xFFCE8352), Color(0xFFE7A16E), Color(0xFFB96C3F), Color(0xFF7E4024)),
            startX = cx - topHalf,
            endX = cx + topHalf,
        ),
    )
    // 화분 아래쪽 그늘
    drawPath(
        path = body,
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color(0xFF3A1A0C).copy(alpha = 0.45f)),
            startY = potTopY + potH * 0.45f,
            endY = potTopY + potH,
        ),
    )
    // 장식 띠
    val bandY = potTopY + potH * 0.48f
    drawLine(
        color = Color(0xFFFFE2B8).copy(alpha = 0.35f),
        start = Offset(cx - topHalf * 0.86f, bandY),
        end = Offset(cx + topHalf * 0.86f, bandY),
        strokeWidth = size * 0.016f,
        cap = StrokeCap.Round,
    )
    // 화분 테두리 림
    val rimH = potH * 0.20f
    drawRoundRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFF9B562F), Color(0xFFE7A16E), Color(0xFFF3BE92), Color(0xFFC17445)),
            startX = cx - topHalf * 1.12f,
            endX = cx + topHalf * 1.12f,
        ),
        topLeft = Offset(cx - topHalf * 1.10f, potTopY - rimH * 0.55f),
        size = Size(topHalf * 2.20f, rimH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(rimH * 0.45f),
    )
    drawRoundRect(
        color = Color(0xFF4A2210).copy(alpha = 0.55f),
        topLeft = Offset(cx - topHalf * 1.10f, potTopY - rimH * 0.55f),
        size = Size(topHalf * 2.20f, rimH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(rimH * 0.45f),
        style = Stroke(width = size * 0.010f),
    )
    // 흙
    drawOval(
        color = Color(0xFF3B2416),
        topLeft = Offset(cx - topHalf * 0.94f, potTopY - rimH * 0.30f),
        size = Size(topHalf * 1.88f, rimH * 0.95f),
    )
    drawOval(
        color = Color(0xFF5B3A24),
        topLeft = Offset(cx - topHalf * 0.78f, potTopY - rimH * 0.22f),
        size = Size(topHalf * 1.56f, rimH * 0.62f),
    )
    // 흙 알갱이
    for (i in 0 until 5) {
        val a = i * 1.7f + 0.4f
        val px = cx + cos(a) * topHalf * 0.52f
        val py = soilY + sin(a) * rimH * 0.14f - rimH * 0.05f
        drawCircle(Color(0xFF8A6244).copy(alpha = 0.75f), radius = size * 0.008f, center = Offset(px, py))
    }
}

// ---------------------------------------------------------------------------
// 식물 1 — 햇살 고사리 (sunfern, 일반)
// ---------------------------------------------------------------------------
private fun DrawScope.drawSunfern(cx: Float, soilY: Float, size: Float, stage: Int, ambient: Float, bloom: Float, dim: Boolean) {
    val s = size
    when (stage) {
        0 -> {
            drawGlow(Offset(cx, soilY - s * 0.03f), s * 0.12f, Color(0xFFFFE08A), 0.35f + 0.15f * sin(ambient * 2.2f), dim)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFF0B8), Color(0xFFD9A441), Color(0xFF8A5A16)),
                    center = Offset(cx - s * 0.015f, soilY - s * 0.045f),
                    radius = s * 0.06f,
                ),
                topLeft = Offset(cx - s * 0.05f, soilY - s * 0.085f),
                size = Size(s * 0.10f, s * 0.075f),
            )
            drawCircle(Color.White.copy(alpha = 0.55f), radius = s * 0.010f, center = Offset(cx - s * 0.02f, soilY - s * 0.062f))
        }
        1 -> {
            // 어린 새싹: 짧은 줄기 + 두 잎
            val green = Color(0xFF8FE26B)
            val stemTop = Offset(cx, soilY - s * 0.14f)
            drawLine(Color(0xFF4E9C42), Offset(cx, soilY), stemTop, strokeWidth = s * 0.022f, cap = StrokeCap.Round)
            drawLeaf(Offset(cx, soilY - s * 0.07f), Offset(cx - s * 0.15f, soilY - s * 0.16f), s * 0.075f, Color(0xFF6FD05A), Color(0xFFC8F7A2))
            drawLeaf(Offset(cx, soilY - s * 0.10f), Offset(cx + s * 0.15f, soilY - s * 0.19f), s * 0.075f, Color(0xFF7FD964), Color(0xFFD6FBB4))
            drawCircle(Color(0xFFBFEFFF).copy(alpha = 0.75f), radius = s * 0.018f, center = Offset(cx - s * 0.05f, soilY - s * 0.155f))
        }
        else -> {
            val full = stage >= Garden.MAX_STAGE
            val fronds = if (full) 9 else 6
            val len = s * (if (full) 0.46f else 0.36f)
            // 뒤쪽 은은한 빛무리
            if (full) drawGlow(Offset(cx, soilY - s * 0.22f), s * 0.46f, Color(0xFFFFE08A), 0.30f + 0.12f * sin(ambient * 1.8f), dim)
            for (i in 0 until fronds) {
                val t = if (fronds == 1) 0.5f else i / (fronds - 1f)
                val ang = -Math.PI.toFloat() * (0.18f + 0.64f * t) // 왼쪽에서 오른쪽으로 부채꼴
                val sway = sin(ambient * 1.3f + i * 0.8f) * 0.04f
                val a2 = ang + sway
                val base = Offset(cx, soilY - s * 0.02f)
                val tip = Offset(base.x + cos(a2) * len, base.y - sin(a2) * len * 0.92f)
                drawFrond(base, tip, s, i, full, dim)
            }
            // 가운데 어린 잎(피들헤드)
            drawLeaf(Offset(cx, soilY - s * 0.04f), Offset(cx - s * 0.03f, soilY - s * (if (full) 0.23f else 0.17f)), s * 0.05f, Color(0xFF7ED962), Color(0xFFD6FBB4), dim = dim)
            if (full) {
                // 잎 끝 황금 꽃망울과 꽃가루
                for (i in 0 until 5) {
                    val t = i / 4f
                    val ang = -Math.PI.toFloat() * (0.20f + 0.60f * t)
                    val fx = cx + cos(ang) * len * 0.88f
                    val fy = soilY - s * 0.02f - sin(ang) * len * 0.84f
                    val tw = 0.6f + 0.4f * sin(ambient * 2.6f + i * 1.4f)
                    drawCircle(Color(0xFFFFE08A).copy(alpha = 0.45f * tw), radius = s * 0.045f, center = Offset(fx, fy))
                    drawCircle(Color(0xFFFFE9A8).copy(alpha = 0.95f), radius = s * 0.022f, center = Offset(fx, fy))
                    drawCircle(Color(0xFFFFC94D).copy(alpha = 0.9f), radius = s * 0.011f, center = Offset(fx, fy + s * 0.006f))
                }
            }
        }
    }
}

/** 고사리 잎 한 줄기: 곡선 줄기 + 양쪽 작은 잎사귀. */
private fun DrawScope.drawFrond(base: Offset, tip: Offset, s: Float, index: Int, full: Boolean, dim: Boolean) {
    val mid = Offset((base.x + tip.x) * 0.5f, (base.y + tip.y) * 0.5f - s * 0.035f)
    val stem = Path().apply {
        moveTo(base.x, base.y)
        quadraticBezierTo(mid.x, mid.y, tip.x, tip.y)
    }
    val baseCol = if (dim) Color(0xFF3E6A52) else Color(0xFF3E9B4F)
    val tipCol = if (dim) Color(0xFF5E8A6A) else Color(0xFF8FE26B)
    drawPath(stem, baseCol, style = Stroke(width = s * 0.018f, cap = StrokeCap.Round))
    val leaflets = if (full) 4 else 3
    for (k in 1..leaflets) {
        val t = k / (leaflets + 0.6f)
        val px = base.x + (mid.x - base.x) * 2f * t * (1f - t) + (tip.x - base.x) * t * t
        val py = base.y + (mid.y - base.y) * 2f * t * (1f - t) + (tip.y - base.y) * t * t
        val dx = tip.x - base.x
        val dy = tip.y - base.y
        val perp = Offset(-dy, dx)
        val plen = kotlin.math.sqrt(perp.x * perp.x + perp.y * perp.y).coerceAtLeast(0.001f)
        val ux = perp.x / plen
        val uy = perp.y / plen
        val leafLen = s * (0.105f - 0.012f * k)
        for (side in intArrayOf(-1, 1)) {
            val lt = Offset(px + ux * side * leafLen + (dx / plen) * leafLen * 0.35f, py + uy * side * leafLen + (dy / plen) * leafLen * 0.35f)
            drawLeaf(Offset(px, py), lt, leafLen * 0.42f, if (k % 2 == 0) baseCol else tipCol, Color(0xFFD6FBB4), dim = dim)
        }
    }
}

// ---------------------------------------------------------------------------
// 식물 2 — 이슬방울 종 (dewbell, 일반)
// ---------------------------------------------------------------------------
private fun DrawScope.drawDewbell(cx: Float, soilY: Float, size: Float, stage: Int, ambient: Float, bloom: Float, dim: Boolean) {
    val s = size
    when (stage) {
        0 -> {
            drawGlow(Offset(cx, soilY - s * 0.03f), s * 0.11f, Color(0xFF9BE8FF), 0.30f + 0.15f * sin(ambient * 2.4f), dim)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFE6FBFF), Color(0xFF7CD8FF), Color(0xFF2B6E9C)),
                    center = Offset(cx - s * 0.012f, soilY - s * 0.04f),
                    radius = s * 0.055f,
                ),
                topLeft = Offset(cx - s * 0.045f, soilY - s * 0.085f),
                size = Size(s * 0.09f, s * 0.075f),
            )
            drawCircle(Color.White.copy(alpha = 0.6f), radius = s * 0.010f, center = Offset(cx - s * 0.018f, soilY - s * 0.058f))
        }
        1 -> {
            val stemTop = Offset(cx, soilY - s * 0.15f)
            drawLine(Color(0xFF4C9E78), Offset(cx, soilY), stemTop, strokeWidth = s * 0.020f, cap = StrokeCap.Round)
            drawLeaf(Offset(cx, soilY - s * 0.06f), Offset(cx - s * 0.14f, soilY - s * 0.12f), s * 0.07f, Color(0xFF57C79A), Color(0xFFC8FFE6))
            drawLeaf(Offset(cx, soilY - s * 0.08f), Offset(cx + s * 0.14f, soilY - s * 0.14f), s * 0.07f, Color(0xFF6AD6AA), Color(0xFFD4FFEF))
            // 작은 물방울
            drawDroplet(Offset(cx, stemTop.y - s * 0.01f), s * 0.035f, Color(0xFF8FE0FF), dim)
        }
        else -> {
            val full = stage >= Garden.MAX_STAGE
            val stemH = s * (if (full) 0.42f else 0.34f)
            val top = Offset(cx + sin(ambient * 1.1f) * s * 0.012f, soilY - stemH)
            if (full) drawGlow(Offset(cx, soilY - s * 0.26f), s * 0.46f, Color(0xFF9BD8FF), 0.32f + 0.12f * sin(ambient * 1.7f), dim)
            // 줄기
            val stem = Path().apply {
                moveTo(cx, soilY)
                quadraticBezierTo(cx - s * 0.03f, soilY - stemH * 0.5f, top.x, top.y)
            }
            drawPath(stem, Color(0xFF3F9C7C), style = Stroke(width = s * 0.024f, cap = StrokeCap.Round))
            // 아래쪽 잎 2장
            drawLeaf(Offset(cx, soilY - stemH * 0.24f), Offset(cx - s * 0.17f, soilY - stemH * 0.36f), s * 0.08f, Color(0xFF4FBE92), Color(0xFFC8FFE6), dim = dim)
            drawLeaf(Offset(cx, soilY - stemH * 0.42f), Offset(cx + s * 0.15f, soilY - stemH * 0.54f), s * 0.075f, Color(0xFF5FCBA0), Color(0xFFD4FFEF), dim = dim)

            // 꼭대기에서 옆으로 뻗은 꽃자루와 종꽃 3~5개
            val bells = if (full) 5 else 3
            val spread = s * (if (full) 0.26f else 0.20f)
            for (i in 0 until bells) {
                val t = if (bells == 1) 0.5f else i / (bells - 1f)
                val bx = top.x + (t - 0.5f) * 2f * spread
                val drop = s * (0.05f + 0.035f * absf(t - 0.5f) * 2f) + sin(ambient * 1.5f + i) * s * 0.008f
                val bellTop = Offset(bx, top.y + drop)
                // 꽃자루
                val stalk = Path().apply {
                    moveTo(top.x, top.y)
                    quadraticBezierTo((top.x + bx) * 0.5f, top.y - s * 0.02f, bellTop.x, bellTop.y)
                }
                drawPath(stalk, Color(0xFF3F9C7C), style = Stroke(width = s * 0.014f, cap = StrokeCap.Round))
                if (full) {
                    drawBellFlower(bellTop, s * 0.105f, Color(0xFF6FB6FF), Color(0xFFB79BFF), bloom, dim)
                } else {
                    drawBellBud(bellTop, s * 0.075f, Color(0xFF7FB8F2), Color(0xFFB9D6FF), dim)
                }
            }
            if (full) {
                // 꽃가루·이슬 반짝임
                for (i in 0 until 6) {
                    val a = i * 1.3f + ambient * 0.3f
                    val px = cx + cos(a) * s * (0.20f + 0.05f * (i % 3))
                    val py = soilY - s * 0.30f + sin(a * 1.4f) * s * 0.16f
                    val tw = 0.5f + 0.5f * sin(ambient * 2.8f + i * 1.1f)
                    drawCircle(Color(0xFFD8F8FF).copy(alpha = 0.55f * tw), radius = s * 0.013f, center = Offset(px, py))
                }
            }
        }
    }
}

private fun DrawScope.drawBellBud(top: Offset, len: Float, c0: Color, c1: Color, dim: Boolean) {
    val w = len * 0.52f
    val p = Path().apply {
        moveTo(top.x, top.y - len * 0.15f)
        cubicTo(top.x + w, top.y - len * 0.10f, top.x + w * 0.95f, top.y + len * 0.55f, top.x, top.y + len * 0.95f)
        cubicTo(top.x - w * 0.95f, top.y + len * 0.55f, top.x - w, top.y - len * 0.10f, top.x, top.y - len * 0.15f)
        close()
    }
    drawPath(p, brush = Brush.verticalGradient(listOf(c1.copy(alpha = 0.95f), c0.copy(alpha = 0.95f)), startY = top.y - len * 0.15f, endY = top.y + len))
    drawPath(p, color = Color(0xFF2A4A7C).copy(alpha = 0.45f), style = Stroke(width = len * 0.08f))
    drawCircle(Color.White.copy(alpha = 0.65f), radius = len * 0.10f, center = Offset(top.x - w * 0.30f, top.y + len * 0.18f))
}

private fun DrawScope.drawBellFlower(top: Offset, len: Float, c0: Color, c1: Color, bloom: Float, dim: Boolean) {
    val open = 0.55f + 0.45f * bloom
    val w = len * 0.62f * open
    val depth = len * (0.62f + 0.38f * bloom)
    // 종 모양 꽃잎 (아래로 벌어진 종)
    val bell = Path().apply {
        moveTo(top.x, top.y - len * 0.10f)
        cubicTo(top.x + w, top.y - len * 0.16f, top.x + w * 1.18f, top.y + depth * 0.55f, top.x + w * 0.92f, top.y + depth)
        quadraticBezierTo(top.x + w * 0.45f, top.y + depth * 0.82f, top.x, top.y + depth * 0.98f)
        quadraticBezierTo(top.x - w * 0.45f, top.y + depth * 0.82f, top.x - w * 0.92f, top.y + depth)
        cubicTo(top.x - w * 1.18f, top.y + depth * 0.55f, top.x - w, top.y - len * 0.16f, top.x, top.y - len * 0.10f)
        close()
    }
    val a = if (dim) 0.65f else 1f
    drawPath(
        bell,
        brush = Brush.verticalGradient(
            colors = listOf(c1.copy(alpha = 0.98f * a), c0.copy(alpha = 0.96f * a), Color(0xFF3A5CC4).copy(alpha = 0.95f * a)),
            startY = top.y - len * 0.1f,
            endY = top.y + depth,
        ),
    )
    // 세로 꽃잎 결
    for (k in intArrayOf(-1, 0, 1)) {
        drawLine(
            color = Color.White.copy(alpha = 0.30f * a),
            start = Offset(top.x + k * w * 0.34f, top.y + len * 0.06f),
            end = Offset(top.x + k * w * 0.70f, top.y + depth * 0.88f),
            strokeWidth = len * 0.045f,
            cap = StrokeCap.Round,
        )
    }
    drawPath(bell, color = Color(0xFF2B3F94).copy(alpha = 0.55f * a), style = Stroke(width = len * 0.07f, join = StrokeJoin.Round))
    drawCircle(Color.White.copy(alpha = 0.72f * a), radius = len * 0.095f, center = Offset(top.x - w * 0.36f, top.y + len * 0.16f))
    // 꽃잎 끝에 매달린 이슬방울
    drawDroplet(Offset(top.x, top.y + depth + len * 0.16f), len * 0.22f, Color(0xFFBFF0FF), dim)
}

private fun DrawScope.drawDroplet(center: Offset, r: Float, col: Color, dim: Boolean) {
    val a = if (dim) 0.65f else 1f
    val p = Path().apply {
        moveTo(center.x, center.y - r * 1.35f)
        cubicTo(center.x + r * 0.95f, center.y - r * 0.25f, center.x + r * 0.95f, center.y + r * 0.85f, center.x, center.y + r * 0.95f)
        cubicTo(center.x - r * 0.95f, center.y + r * 0.85f, center.x - r * 0.95f, center.y - r * 0.25f, center.x, center.y - r * 1.35f)
        close()
    }
    drawPath(p, brush = Brush.verticalGradient(listOf(Color(0xFFF2FCFF).copy(alpha = 0.95f * a), col.copy(alpha = 0.95f * a)), startY = center.y - r, endY = center.y + r))
    drawCircle(Color.White.copy(alpha = 0.85f * a), radius = r * 0.28f, center = Offset(center.x - r * 0.28f, center.y - r * 0.05f))
}

// ---------------------------------------------------------------------------
// 식물 3 — 유리 백합 (glasslily, 희귀)
// ---------------------------------------------------------------------------
private fun DrawScope.drawGlassLily(cx: Float, soilY: Float, size: Float, stage: Int, ambient: Float, bloom: Float, dim: Boolean) {
    val s = size
    when (stage) {
        0 -> {
            drawGlow(Offset(cx, soilY - s * 0.03f), s * 0.12f, Color(0xFF9BF4EA), 0.34f + 0.16f * sin(ambient * 2.5f), dim)
            val p = Path().apply {
                moveTo(cx, soilY - s * 0.105f)
                lineTo(cx + s * 0.048f, soilY - s * 0.040f)
                lineTo(cx, soilY + s * 0.005f)
                lineTo(cx - s * 0.048f, soilY - s * 0.040f)
                close()
            }
            drawPath(p, brush = Brush.linearGradient(listOf(Color(0xFFE6FFFB), Color(0xFF7FE8DC), Color(0xFF2B9AA8)), start = Offset(cx - s * 0.05f, soilY - s * 0.10f), end = Offset(cx + s * 0.05f, soilY)))
            drawPath(p, color = Color.White.copy(alpha = 0.7f), style = Stroke(width = s * 0.008f))
        }
        1 -> {
            // 유리 같은 잎 두 장
            drawGlassBlade(Offset(cx, soilY), Offset(cx - s * 0.10f, soilY - s * 0.20f), s * 0.045f, dim)
            drawGlassBlade(Offset(cx, soilY), Offset(cx + s * 0.10f, soilY - s * 0.17f), s * 0.042f, dim)
            drawGlassBlade(Offset(cx, soilY), Offset(cx - s * 0.01f, soilY - s * 0.12f), s * 0.030f, dim)
            drawCircle(Color.White.copy(alpha = 0.75f), radius = s * 0.012f, center = Offset(cx + s * 0.02f, soilY - s * 0.15f))
        }
        else -> {
            val full = stage >= Garden.MAX_STAGE
            // 백합 줄기
            val stemTop = Offset(cx + sin(ambient * 1.0f) * s * 0.012f, soilY - s * (if (full) 0.34f else 0.28f))
            if (full) drawGlow(Offset(cx, soilY - s * 0.28f), s * 0.50f, Color(0xFF9BE8FF), 0.34f + 0.14f * sin(ambient * 1.9f), dim)
            drawLine(Color(0xFF3E9C9E), Offset(cx, soilY), stemTop, strokeWidth = s * 0.024f, cap = StrokeCap.Round)
            drawLine(Color(0xFFBFFAF4).copy(alpha = 0.55f), Offset(cx - s * 0.005f, soilY), Offset(stemTop.x - s * 0.005f, stemTop.y), strokeWidth = s * 0.007f, cap = StrokeCap.Round)
            // 유리 잎 3장
            drawGlassBlade(Offset(cx, soilY - s * 0.05f), Offset(cx - s * 0.17f, soilY - s * 0.19f), s * 0.052f, dim)
            drawGlassBlade(Offset(cx, soilY - s * 0.10f), Offset(cx + s * 0.16f, soilY - s * 0.24f), s * 0.050f, dim)
            drawGlassBlade(Offset(cx, soilY - s * 0.16f), Offset(cx + s * 0.10f, soilY - s * 0.32f), s * 0.040f, dim)

            if (full) {
                drawLilyBloom(stemTop, s * 0.30f, ambient, bloom, dim)
                // 무지갯빛 반짝임 입자
                for (i in 0 until 8) {
                    val a = i * 0.9f + ambient * 0.35f
                    val rad = s * (0.20f + 0.06f * (i % 3))
                    val px = cx + cos(a) * rad
                    val py = stemTop.y - s * 0.04f + sin(a * 1.3f) * rad * 0.6f
                    val tw = 0.5f + 0.5f * sin(ambient * 3.0f + i * 1.7f)
                    drawPath(starPath(Offset(px, py), s * 0.022f * (0.7f + 0.5f * tw), s * 0.006f, points = 4, rotationDeg = 0f), Color(0xFFFFF6C8).copy(alpha = 0.75f * tw))
                }
            } else {
                // 닫힌 유리 결정 봉오리
                val budC = Offset(stemTop.x, stemTop.y - s * 0.085f)
                val bud = Path().apply {
                    moveTo(budC.x, budC.y - s * 0.115f)
                    cubicTo(budC.x + s * 0.085f, budC.y - s * 0.035f, budC.x + s * 0.070f, budC.y + s * 0.075f, budC.x, budC.y + s * 0.085f)
                    cubicTo(budC.x - s * 0.070f, budC.y + s * 0.075f, budC.x - s * 0.085f, budC.y - s * 0.035f, budC.x, budC.y - s * 0.115f)
                    close()
                }
                drawPath(
                    bud,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFF2FDFF), Color(0xFFB8ECFF), Color(0xFF9BB8FF), Color(0xFF6FA8E8)),
                        start = Offset(budC.x - s * 0.07f, budC.y - s * 0.11f),
                        end = Offset(budC.x + s * 0.07f, budC.y + s * 0.09f),
                    ),
                )
                drawPath(bud, color = Color.White.copy(alpha = 0.75f), style = Stroke(width = s * 0.010f))
                drawLine(Color.White.copy(alpha = 0.55f), Offset(budC.x, budC.y - s * 0.09f), Offset(budC.x, budC.y + s * 0.06f), strokeWidth = s * 0.008f, cap = StrokeCap.Round)
                drawCircle(Color.White.copy(alpha = 0.85f), radius = s * 0.015f, center = Offset(budC.x - s * 0.025f, budC.y - s * 0.035f))
            }
        }
    }
}

private fun DrawScope.drawGlassBlade(base: Offset, tip: Offset, width: Float, dim: Boolean) {
    val dx = tip.x - base.x
    val dy = tip.y - base.y
    val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
    val ux = dx / len
    val uy = dy / len
    val nx = -uy
    val ny = ux
    val mid = Offset(base.x + dx * 0.45f, base.y + dy * 0.45f)
    val a = if (dim) 0.7f else 1f
    val p = Path().apply {
        moveTo(base.x, base.y)
        quadraticBezierTo(mid.x + nx * width, mid.y + ny * width, tip.x, tip.y)
        quadraticBezierTo(mid.x - nx * width, mid.y - ny * width, base.x, base.y)
        close()
    }
    drawPath(
        p,
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFE9FFFC).copy(alpha = 0.92f * a), Color(0xFF8FE8E0).copy(alpha = 0.86f * a), Color(0xFF4BB6C2).copy(alpha = 0.88f * a)),
            start = base,
            end = tip,
        ),
    )
    drawPath(p, color = Color.White.copy(alpha = 0.72f * a), style = Stroke(width = width * 0.16f, join = StrokeJoin.Round))
    // 가운데 잎맥
    drawLine(Color.White.copy(alpha = 0.5f * a), base, tip, strokeWidth = width * 0.12f, cap = StrokeCap.Round)
}

private fun DrawScope.drawLilyBloom(center: Offset, radius: Float, ambient: Float, bloom: Float, dim: Boolean) {
    val a = if (dim) 0.72f else 1f
    val petals = 6
    val open = 0.25f + 0.75f * bloom
    val pulse = 0.5f + 0.5f * sin(ambient * 1.8f)
    drawGlow(center, radius * 1.45f, Color(0xFF9BE8FF), 0.35f + 0.2f * pulse, dim)
    for (i in 0 until petals) {
        val ang = i * (360f / petals) + sin(ambient * 0.9f + i) * 2.5f
        rotate(degrees = ang, pivot = center) {
            val len = radius * (0.55f + 0.45f * open)
            val w = radius * 0.30f * (0.6f + 0.4f * open)
            val petal = Path().apply {
                moveTo(center.x, center.y - radius * 0.05f)
                cubicTo(center.x + w, center.y - len * 0.35f, center.x + w * 0.85f, center.y - len * 0.88f, center.x, center.y - len)
                cubicTo(center.x - w * 0.85f, center.y - len * 0.88f, center.x - w, center.y - len * 0.35f, center.x, center.y - radius * 0.05f)
                close()
            }
            drawPath(
                petal,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFFF6FF).copy(alpha = 0.95f * a),
                        Color(0xFFC8F4FF).copy(alpha = 0.92f * a),
                        Color(0xFF9EC8FF).copy(alpha = 0.90f * a),
                        Color(0xFFD9B8FF).copy(alpha = 0.88f * a),
                    ),
                    start = center,
                    end = Offset(center.x, center.y - len),
                ),
            )
            drawPath(petal, color = Color.White.copy(alpha = 0.82f * a), style = Stroke(width = radius * 0.035f, join = StrokeJoin.Round))
            drawLine(
                color = Color.White.copy(alpha = 0.55f * a),
                start = Offset(center.x, center.y - radius * 0.12f),
                end = Offset(center.x, center.y - len * 0.82f),
                strokeWidth = radius * 0.028f,
                cap = StrokeCap.Round,
            )
        }
    }
    // 꽃 중심과 수술
    drawCircle(
        brush = Brush.radialGradient(listOf(Color(0xFFFFF6C8), Color(0xFFFFD872), Color(0xFFC98A1A)), center = center, radius = radius * 0.28f),
        radius = radius * 0.18f,
        center = center,
    )
    for (i in 0 until 6) {
        val ang = i * 1.05f + 0.3f
        val tx = center.x + cos(ang) * radius * 0.30f
        val ty = center.y + sin(ang) * radius * 0.30f
        drawLine(Color(0xFFFFE9A8).copy(alpha = 0.9f * a), center, Offset(tx, ty), strokeWidth = radius * 0.022f, cap = StrokeCap.Round)
        drawCircle(Color(0xFFFFF3C8), radius = radius * 0.045f, center = Offset(tx, ty))
    }
}

// ---------------------------------------------------------------------------
// 공용 도우미
// ---------------------------------------------------------------------------
private fun DrawScope.drawLeaf(base: Offset, tip: Offset, width: Float, colA: Color, colB: Color, dim: Boolean = false) {
    val dx = tip.x - base.x
    val dy = tip.y - base.y
    val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
    val nx = -dy / len
    val ny = dx / len
    val mid = Offset(base.x + dx * 0.5f, base.y + dy * 0.5f)
    val a = if (dim) 0.72f else 1f
    val p = Path().apply {
        moveTo(base.x, base.y)
        quadraticBezierTo(mid.x + nx * width, mid.y + ny * width, tip.x, tip.y)
        quadraticBezierTo(mid.x - nx * width, mid.y - ny * width, base.x, base.y)
        close()
    }
    drawPath(p, brush = Brush.linearGradient(listOf(colA.copy(alpha = 0.95f * a), colB.copy(alpha = 0.9f * a)), start = base, end = tip))
    drawLine(Color(0xFF1F5A36).copy(alpha = 0.35f * a), base, tip, strokeWidth = width * 0.10f, cap = StrokeCap.Round)
}

private fun DrawScope.drawGlow(center: Offset, radius: Float, color: Color, alpha: Float, dim: Boolean) {
    if (alpha <= 0.01f) return
    val a = if (dim) alpha * 0.6f else alpha
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(color.copy(alpha = a * 0.55f), color.copy(alpha = a * 0.18f), Color.Transparent),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}

private fun absf(v: Float): Float = if (v < 0f) -v else v
