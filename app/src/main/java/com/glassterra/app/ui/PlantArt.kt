package com.glassterra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.glassterra.app.R
import com.glassterra.app.game.FrameClock
import com.glassterra.app.meta.Garden
import kotlin.math.cos
import kotlin.math.sin

/**
 * 햇살·가을·달빛·겨울 온실 식물 12종 × 4단계(씨앗→새싹→봉오리→개화).
 *
 * - 0~1단계(씨앗·새싹): Canvas 벡터 드로잉 — 화분 흙에서 막 틔운 아기자기한 씨앗·새싹.
 * - 2~3단계(봉오리·개화): `images` 로 그린 보태니컬 화분 일러스트
 *   (`res/drawable-nodpi/plant_{id}.webp`, 흰 배경 제거·알파 투명화, tools/plant_cutout.py)가 피어난다.
 *   봉오리는 살짝 작고 채도/밝기를 낮춘 모습, 개화는 꽃 에셋 + 부드러운 오라·반짝임·꽃가루로 완성된다.
 * - 미소녀 캐릭터·인물은 전혀 그리지 않는다(v2.2 아트 디렉션: 식물·유리·자연광).
 */

/** 식물 id → 보태니컬 일러스트 리소스(`res/drawable-nodpi/plant_{id}.webp`). */
private fun plantIllustrationRes(plantId: String): Int? = when (plantId) {
    "sunfern" -> R.drawable.plant_sunfern
    "dewbell" -> R.drawable.plant_dewbell
    "glasslily" -> R.drawable.plant_glasslily
    "maplebonsai" -> R.drawable.plant_maplebonsai
    "pumpkinlantern" -> R.drawable.plant_pumpkinlantern
    "goldchrys" -> R.drawable.plant_goldchrys
    "moonmoss" -> R.drawable.plant_moonmoss
    "starorchid" -> R.drawable.plant_starorchid
    "crystalfern" -> R.drawable.plant_crystalfern
    "frostpine" -> R.drawable.plant_frostpine
    "iciclebell" -> R.drawable.plant_iciclebell
    "icelily" -> R.drawable.plant_icelily
    else -> null
}

/** 식물별 오라 색 쌍(안쪽 밝은 빛, 바깥 은은한 빛). */
private fun plantAuraColors(plantId: String): Pair<Color, Color> = when (plantId) {
    "sunfern" -> Color(0xFFFFE08A) to Color(0xFF7FE0A0)
    "dewbell" -> Color(0xFFBFE6FF) to Color(0xFF7FA8FF)
    "glasslily" -> Color(0xFFFFF2D8) to Color(0xFFC8B8FF)
    "maplebonsai" -> Color(0xFFFFC86A) to Color(0xFFE86A2B)
    "pumpkinlantern" -> Color(0xFFFFC26A) to Color(0xFFFF7A2B)
    "goldchrys" -> Color(0xFFFFE08A) to Color(0xFFFFB03A)
    "moonmoss" -> Color(0xFFD8F0FF) to Color(0xFF7FA8FF)
    "starorchid" -> Color(0xFFE0D8FF) to Color(0xFF8A6AFF)
    "crystalfern" -> Color(0xFFE6F4FF) to Color(0xFF8AB8FF)
    "frostpine" -> Color(0xFFEFFAFF) to Color(0xFF9AD0FF)
    "iciclebell" -> Color(0xFFD8F6FF) to Color(0xFF7FC8FF)
    "icelily" -> Color(0xFFE6FAFF) to Color(0xFF8AD8FF)
    else -> Color(0xFFFFE9A8) to Color(0xFF9BF4EA)
}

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
    val res = remember(plantId) { plantIllustrationRes(plantId) }
    if (stage >= 2 && res != null) {
        val planted = stage >= Garden.MAX_STAGE
        val aura = remember(plantId) { plantAuraColors(plantId) }
        val budFilter = remember {
            ColorFilter.colorMatrix(
                ColorMatrix().apply {
                    // R2.1 P3: 봉오리(미개화)와 활짝 핀 개화의 구분이 더 잘 느껴지도록 채도·밝기를 한 단계 더 낮췄다.
                    setToSaturation(0.62f)
                    for (r in 0..2) for (c in 0..2) set(r, c, get(r, c) * 0.80f)
                },
            )
        }
        val dimFilter = remember {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.10f) })
        }
        Box(modifier, contentAlignment = Alignment.Center) {
            // ---- 오라 · 개화 반짝임 · 빛가루 ----
            Canvas(Modifier.fillMaxSize()) {
                if (dim) return@Canvas
                val now = clock.nowMs
                val ambient = now / 1000f
                val w = size.width
                val h = size.height
                val cx = w / 2f
                val cy = h * 0.47f
                val open = if (planted) {
                    if (bloomStartMs > 0) easeOutCubic(((now - bloomStartMs) / 900f).coerceIn(0f, 1f)) else 1f
                } else 1f
                if (planted) {
                    val auraR = minOf(w, h) * 0.62f
                    val tw = 0.5f + 0.5f * sin(ambient * 1.7f + plantId.length * 0.7f)
                    val a = (0.30f + 0.08f * tw) * open
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(aura.first.copy(alpha = a), aura.second.copy(alpha = a * 0.34f), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = auraR,
                        ),
                        radius = auraR,
                        center = Offset(cx, cy),
                    )
                    // 개화 순간 퍼지는 빛 고리 (R2.1 P3: 식물을 가리지 않도록 알파 완화)
                    if (bloomStartMs > 0) {
                        val bp = ((now - bloomStartMs) / 950f).coerceIn(0f, 1f)
                        if (bp < 1f) {
                            val ringR = minOf(w, h) * (0.18f + 0.52f * easeOutCubic(bp))
                            val ra = (1f - bp) * 0.50f
                            drawCircle(aura.first.copy(alpha = ra), radius = ringR, center = Offset(cx, cy), style = Stroke(width = 3.dp.toPx() * (1f - bp) + 1f))
                            drawCircle(Color.White.copy(alpha = ra * 0.40f), radius = ringR * 0.72f, center = Offset(cx, cy), style = Stroke(width = 2.dp.toPx() * (1f - bp) + 1f))
                        }
                    }
                    // 반짝이는 별가루(식물 주위를 천천히 맴돈다)
                    for (i in 0 until 10) {
                        val ang = i * 0.79f + ambient * (0.12f + 0.03f * (i % 3)) + i * 1.7f
                        val rr = minOf(w, h) * (0.30f + 0.10f * ((i * 5) % 4))
                        val px = cx + cos(ang) * rr * 0.92f
                        val py = cy + sin(ang * 1.32f) * rr * 0.72f - minOf(w, h) * 0.05f
                        val twi = 0.5f + 0.5f * sin(ambient * (1.6f + (i % 4) * 0.4f) + i * 1.9f)
                        val size = minOf(w, h) * (0.012f + 0.007f * (i % 3)) * (0.7f + 0.6f * twi) * open
                        drawPath(
                            path = starPath(Offset(px, py), size * 2.4f, size * 0.55f, points = 4, rotationDeg = ambient * 16f * (if (i % 2 == 0) 1f else -1f)),
                            color = Color.White.copy(alpha = (0.35f + 0.55f * twi) * open),
                        )
                    }
                    // 위로 떠오르는 빛가루
                    for (i in 0 until 7) {
                        val ph = (ambient * (0.16f + 0.03f * (i % 3)) + i * 0.37f) % 1f
                        val px = cx + sin(i * 2.4f + ambient * 0.4f) * w * 0.26f
                        val py = h * 0.78f - ph * h * 0.62f
                        val a2 = (sin(ph * Math.PI.toFloat()).coerceIn(0f, 1f)) * 0.75f * open
                        drawCircle(aura.first.copy(alpha = a2 * 0.55f), radius = 2.6.dp.toPx(), center = Offset(px, py))
                        drawCircle(Color.White.copy(alpha = a2 * 0.7f), radius = 1.2.dp.toPx(), center = Offset(px, py))
                    }
                } else {
                    // 봉오리: 잎 뒤로 아주 은은한 기대감 빛
                    val auraR = minOf(w, h) * 0.46f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(aura.first.copy(alpha = 0.14f), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = auraR,
                        ),
                        radius = auraR,
                        center = Offset(cx, cy),
                    )
                }
            }
            // ---- 보태니컬 일러스트 에셋 ----
            Image(
                painter = painterResource(res),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val now = clock.nowMs
                        val ambient = now / 1000f
                        val pop = if (popStartMs > 0) {
                            val p = ((now - popStartMs) / 520f).coerceIn(0f, 1f)
                            1f + 0.22f * sin(p * Math.PI.toFloat()) * (1f - p * 0.35f)
                        } else 1f
                        val open = if (planted) {
                            if (bloomStartMs > 0) easeOutCubic(((now - bloomStartMs) / 900f).coerceIn(0f, 1f)) else 1f
                        } else 1f
                        val base = if (planted) 0.86f + 0.14f * open else 0.80f
                        val sway = if (dim) 0f else sin(ambient * (if (planted) 1.15f else 0.85f) + plantId.length * 0.9f) * 0.011f
                        scaleX = base * pop
                        scaleY = base * pop
                        rotationZ = sway * 57.2958f
                        translationY = if (dim) 0f else sin(ambient * 1.2f + 0.6f) * size.height * 0.006f
                        alpha = if (dim) 0.42f else 1f
                    },
                colorFilter = when {
                    dim -> dimFilter
                    !planted -> budFilter
                    else -> null
                },
            )
        }
        return
    }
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
            "moonmoss" -> drawMoonMoss(cx, soilY, size, stage, ambient, bloom, dim)
            "starorchid" -> drawStarOrchid(cx, soilY, size, stage, ambient, bloom, dim)
            "crystalfern" -> drawCrystalFern(cx, soilY, size, stage, ambient, bloom, dim)
            "frostpine" -> drawFrostPine(cx, soilY, size, stage, ambient, bloom, dim)
            "iciclebell" -> drawIcicleBell(cx, soilY, size, stage, ambient, bloom, dim)
            "icelily" -> drawIceLily(cx, soilY, size, stage, ambient, bloom, dim)
            "maplebonsai" -> drawMapleBonsai(cx, soilY, size, stage, ambient, bloom, dim)
            "pumpkinlantern" -> drawPumpkinLantern(cx, soilY, size, stage, ambient, bloom, dim)
            "goldchrys" -> drawGoldChrysanthemum(cx, soilY, size, stage, ambient, bloom, dim)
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
// 식물 4 — 달빛 이끼 (moonmoss, 일반) — 달빛 온실
// ---------------------------------------------------------------------------
private fun DrawScope.drawMoonMoss(cx: Float, soilY: Float, size: Float, stage: Int, ambient: Float, bloom: Float, dim: Boolean) {
    val s = size
    when (stage) {
        0 -> {
            drawGlow(Offset(cx, soilY - s * 0.03f), s * 0.12f, Color(0xFFB8D8FF), 0.34f + 0.15f * sin(ambient * 2.3f), dim)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFF0F8FF), Color(0xFF9FD0FF), Color(0xFF3A5EC4)),
                    center = Offset(cx - s * 0.014f, soilY - s * 0.045f),
                    radius = s * 0.06f,
                ),
                topLeft = Offset(cx - s * 0.048f, soilY - s * 0.085f),
                size = Size(s * 0.096f, s * 0.078f),
            )
            drawCircle(Color.White.copy(alpha = 0.65f), radius = s * 0.011f, center = Offset(cx - s * 0.02f, soilY - s * 0.06f))
        }
        1 -> {
            // 작은 이끼 융단 몇 송이 + 달빛 이슬
            val cols = listOf(Color(0xFF7FBFE8), Color(0xFFA6D8FF), Color(0xFF5E9FD0), Color(0xFF8CCBEF))
            for (i in 0 until 5) {
                val ox = (i - 2) * s * 0.062f
                val h = s * (0.062f + 0.016f * (i % 2))
                drawOval(
                    brush = Brush.verticalGradient(listOf(Color(0xFFE0F4FF).copy(alpha = 0.95f), cols[i % cols.size].copy(alpha = 0.95f))),
                    topLeft = Offset(cx + ox - s * 0.06f, soilY - h - s * 0.012f),
                    size = Size(s * 0.12f, h),
                )
            }
            drawCircle(Color.White.copy(alpha = 0.8f), radius = s * 0.012f, center = Offset(cx + s * 0.03f, soilY - s * 0.085f))
        }
        else -> {
            val full = stage >= Garden.MAX_STAGE
            val width = s * (if (full) 0.40f else 0.32f)
            val height = s * (if (full) 0.20f else 0.15f)
            if (full) drawGlow(Offset(cx, soilY - s * 0.14f), s * 0.46f, Color(0xFF9BC8FF), 0.34f + 0.14f * sin(ambient * 1.7f), dim)
            // 둥근 이끼 쿠션 (여러 겹의 타원)
            drawOval(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFD6EEFF).copy(alpha = 0.95f), Color(0xFF86C4F0).copy(alpha = 0.95f), Color(0xFF3F74C8).copy(alpha = 0.95f)),
                    startY = soilY - height * 1.6f,
                    endY = soilY,
                ),
                topLeft = Offset(cx - width, soilY - height * 1.55f),
                size = Size(width * 2f, height * 1.6f),
            )
            drawOval(
                brush = Brush.verticalGradient(listOf(Color(0xFFEFF9FF).copy(alpha = 0.9f), Color(0xFFA6D8FF).copy(alpha = 0.9f))),
                topLeft = Offset(cx - width * 0.72f, soilY - height * 1.7f),
                size = Size(width * 1.2f, height * 1.1f),
            )
            drawOval(
                color = Color(0xFF2C5AA8).copy(alpha = 0.35f),
                topLeft = Offset(cx + width * 0.10f, soilY - height * 1.35f),
                size = Size(width * 0.85f, height * 1.05f),
            )
            if (full) {
                // 달빛 꽃 5송이 + 반짝임
                val blooms = listOf(-0.62f to 1.10f, -0.28f to 1.38f, 0.05f to 1.46f, 0.40f to 1.28f, 0.70f to 1.02f)
                for ((i, p) in blooms.withIndex()) {
                    val bx = cx + p.first * width * 0.82f
                    val by = soilY - height * p.second
                    val r = s * (0.060f - 0.004f * (i % 2))
                    drawMoonFlower(Offset(bx, by), r, ambient + i * 0.9f, bloom, dim)
                }
                for (i in 0 until 7) {
                    val a = i * 1.7f + ambient * 0.3f
                    val px = cx + cos(a) * width * (0.75f + 0.18f * (i % 3))
                    val py = soilY - height * 1.6f + sin(a * 1.3f) * height * 0.8f
                    val tw = 0.5f + 0.5f * sin(ambient * 2.8f + i * 1.3f)
                    drawPath(starPath(Offset(px, py), s * 0.020f * (0.7f + 0.5f * tw), s * 0.006f, points = 4, rotationDeg = 0f), Color(0xFFEAF6FF).copy(alpha = 0.75f * tw))
                }
                for (i in 0 until 6) {
                    val a = i * 1.1f + ambient * 0.25f
                    val px = cx + cos(a) * width * 0.9f
                    val py = soilY - height * 1.9f + sin(a * 1.4f) * height * 0.35f
                    val tw = 0.5f + 0.5f * sin(ambient * 2.2f + i)
                    drawCircle(Color(0xFFD8F0FF).copy(alpha = 0.5f * tw), radius = s * 0.012f, center = Offset(px, py))
                }
            } else {
                // 맺히기 직전의 은빛 꽃봉오리 3개
                for (i in listOf(-0.42f, 0.0f, 0.44f)) {
                    val bx = cx + i * width
                    val by = soilY - height * (1.62f + 0.08f * (if (i == 0f) 1f else 0f))
                    drawOval(
                        brush = Brush.verticalGradient(listOf(Color(0xFFF0F8FF), Color(0xFFA6D8FF), Color(0xFF5A8AE0))),
                        topLeft = Offset(bx - s * 0.032f, by - s * 0.055f),
                        size = Size(s * 0.064f, s * 0.085f),
                    )
                    drawCircle(Color.White.copy(alpha = 0.75f), radius = s * 0.010f, center = Offset(bx - s * 0.012f, by - s * 0.022f))
                }
                drawCircle(Color(0xFFD8F0FF).copy(alpha = 0.75f), radius = s * 0.016f, center = Offset(cx - width * 0.5f, soilY - height * 1.1f))
            }
        }
    }
}

/** 달빛 이끼 위에 피는 작은 오각 꽃. */
private fun DrawScope.drawMoonFlower(center: Offset, radius: Float, ambient: Float, bloom: Float, dim: Boolean) {
    val a = if (dim) 0.72f else 1f
    val open = 0.55f + 0.45f * bloom
    val pulse = 0.5f + 0.5f * sin(ambient * 1.8f)
    drawGlow(center, radius * 2.6f, Color(0xFFB8D8FF), 0.35f + 0.2f * pulse, dim)
    for (i in 0 until 5) {
        val ang = i * 72f + sin(ambient * 0.8f + i) * 4f
        rotate(degrees = ang, pivot = center) {
            val len = radius * (0.72f + 0.28f * open)
            val w = radius * 0.46f
            val petal = Path().apply {
                moveTo(center.x, center.y - radius * 0.12f)
                cubicTo(center.x + w, center.y - len * 0.42f, center.x + w * 0.72f, center.y - len * 0.92f, center.x, center.y - len)
                cubicTo(center.x - w * 0.72f, center.y - len * 0.92f, center.x - w, center.y - len * 0.42f, center.x, center.y - radius * 0.12f)
                close()
            }
            drawPath(
                petal,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFF4FAFF).copy(alpha = 0.96f * a), Color(0xFFB8DCFF).copy(alpha = 0.94f * a), Color(0xFF7FA8F0).copy(alpha = 0.9f * a)),
                    start = center,
                    end = Offset(center.x, center.y - len),
                ),
            )
            drawPath(petal, color = Color.White.copy(alpha = 0.75f * a), style = Stroke(width = radius * 0.10f, join = StrokeJoin.Round))
        }
    }
    drawCircle(brush = Brush.radialGradient(listOf(Color(0xFFFFF8D8), Color(0xFFFFD772)), center = center, radius = radius * 0.45f), radius = radius * 0.26f, center = center)
    drawCircle(Color.White.copy(alpha = 0.85f * a), radius = radius * 0.09f, center = Offset(center.x - radius * 0.08f, center.y - radius * 0.08f))
}

// ---------------------------------------------------------------------------
// 식물 5 — 별빛 난초 (starorchid, 희귀) — 달빛 온실
// ---------------------------------------------------------------------------
private fun DrawScope.drawStarOrchid(cx: Float, soilY: Float, size: Float, stage: Int, ambient: Float, bloom: Float, dim: Boolean) {
    val s = size
    when (stage) {
        0 -> {
            drawGlow(Offset(cx, soilY - s * 0.035f), s * 0.12f, Color(0xFFC8B8FF), 0.34f + 0.16f * sin(ambient * 2.4f), dim)
            // 별 모양 씨앗
            drawPath(
                starPath(Offset(cx, soilY - s * 0.05f), s * 0.062f, s * 0.026f, points = 5),
                brush = Brush.linearGradient(
                    listOf(Color(0xFFF6F0FF), Color(0xFFB8B3FF), Color(0xFF6B5BD0)),
                    start = Offset(cx - s * 0.06f, soilY - s * 0.11f),
                    end = Offset(cx + s * 0.06f, soilY),
                ),
            )
            drawCircle(Color.White.copy(alpha = 0.8f), radius = s * 0.010f, center = Offset(cx - s * 0.012f, soilY - s * 0.064f))
        }
        1 -> {
            // 가느다란 밤빛 잎 두 장과 은빛 싹
            drawLeaf(Offset(cx, soilY), Offset(cx - s * 0.13f, soilY - s * 0.21f), s * 0.042f, Color(0xFF3A538C), Color(0xFF8FA8E8), dim = dim)
            drawLeaf(Offset(cx, soilY), Offset(cx + s * 0.12f, soilY - s * 0.17f), s * 0.040f, Color(0xFF3A538C), Color(0xFF8FA8E8), dim = dim)
            drawLine(Color(0xFF6B7FC8), Offset(cx, soilY), Offset(cx, soilY - s * 0.10f), strokeWidth = s * 0.014f, cap = StrokeCap.Round)
            drawCircle(Color(0xFFE6E0FF).copy(alpha = 0.9f), radius = s * 0.016f, center = Offset(cx, soilY - s * 0.11f))
        }
        else -> {
            val full = stage >= Garden.MAX_STAGE
            val stemH = s * (if (full) 0.44f else 0.34f)
            val sway = sin(ambient * 1.0f) * s * 0.012f
            val top = Offset(cx + sway, soilY - stemH)
            if (full) drawGlow(Offset(cx, soilY - s * 0.30f), s * 0.52f, Color(0xFFB8A8FF), 0.34f + 0.14f * sin(ambient * 1.8f), dim)
            // 밤빛 잎 두 장
            drawLeaf(Offset(cx, soilY), Offset(cx - s * 0.16f, soilY - s * 0.17f), s * 0.055f, Color(0xFF33477E), Color(0xFF7F96DC), dim = dim)
            drawLeaf(Offset(cx, soilY), Offset(cx + s * 0.16f, soilY - s * 0.14f), s * 0.052f, Color(0xFF33477E), Color(0xFF7F96DC), dim = dim)
            // 줄기
            val stem = Path().apply {
                moveTo(cx, soilY)
                quadraticBezierTo(cx - s * 0.02f, soilY - stemH * 0.55f, top.x, top.y)
            }
            drawPath(stem, Color(0xFF4C5FA6), style = Stroke(width = s * 0.022f, cap = StrokeCap.Round))
            if (full) {
                // 주 아치에서 옆으로 뻗어 핀 별빛 난초 3~4송이
                val blossoms = listOf(Triple(-1, 0.10f, -0.20f), Triple(1, 0.12f, -0.06f), Triple(-1, 0.05f, -0.34f), Triple(1, 0.02f, -0.30f))
                for ((i, b) in blossoms.withIndex()) {
                    val side = b.first
                    val bx = top.x + side * s * b.second
                    val by = top.y + s * b.third
                    val stalk = Path().apply {
                        moveTo(top.x, top.y)
                        quadraticBezierTo((top.x + bx) * 0.5f, top.y - s * 0.05f, bx, by)
                    }
                    drawPath(stalk, Color(0xFF4C5FA6), style = Stroke(width = s * 0.012f, cap = StrokeCap.Round))
                    val r = s * (0.105f - 0.008f * i)
                    drawStarBlossom(Offset(bx, by), r, ambient + i * 1.4f, bloom, dim)
                }
                // 별가루
                for (i in 0 until 8) {
                    val a = i * 0.95f + ambient * 0.35f
                    val rad = s * (0.20f + 0.06f * (i % 3))
                    val px = cx + cos(a) * rad
                    val py = soilY - s * 0.34f + sin(a * 1.3f) * rad * 0.7f
                    val tw = 0.5f + 0.5f * sin(ambient * 3.0f + i * 1.7f)
                    drawPath(starPath(Offset(px, py), s * 0.022f * (0.7f + 0.5f * tw), s * 0.006f, points = 4, rotationDeg = 0f), Color(0xFFF2ECFF).copy(alpha = 0.8f * tw))
                }
            } else {
                // 닫힌 난초 봉오리 (보랏빛 타원 + 별 무늬)
                val budC = Offset(top.x, top.y - s * 0.09f)
                val bud = Path().apply {
                    moveTo(budC.x, budC.y - s * 0.115f)
                    cubicTo(budC.x + s * 0.080f, budC.y - s * 0.030f, budC.x + s * 0.062f, budC.y + s * 0.085f, budC.x, budC.y + s * 0.095f)
                    cubicTo(budC.x - s * 0.062f, budC.y + s * 0.085f, budC.x - s * 0.080f, budC.y - s * 0.030f, budC.x, budC.y - s * 0.115f)
                    close()
                }
                drawPath(
                    bud,
                    brush = Brush.linearGradient(
                        listOf(Color(0xFFF4F0FF), Color(0xFFC0B8FF), Color(0xFF7A6AD8)),
                        start = Offset(budC.x - s * 0.06f, budC.y - s * 0.11f),
                        end = Offset(budC.x + s * 0.06f, budC.y + s * 0.10f),
                    ),
                )
                drawPath(bud, color = Color.White.copy(alpha = 0.75f), style = Stroke(width = s * 0.010f))
                drawPath(starPath(Offset(budC.x, budC.y + s * 0.01f), s * 0.032f, s * 0.013f, points = 5), Color(0xFFFFF3C8).copy(alpha = 0.9f))
                drawCircle(Color.White.copy(alpha = 0.85f), radius = s * 0.012f, center = Offset(budC.x - s * 0.024f, budC.y - s * 0.04f))
            }
        }
    }
}

/** 별빛 난초 꽃 한 송이: 가느다란 꽃잎 5장 + 별 모양 꽃술. */
private fun DrawScope.drawStarBlossom(center: Offset, radius: Float, ambient: Float, bloom: Float, dim: Boolean) {
    val a = if (dim) 0.72f else 1f
    val open = 0.55f + 0.45f * bloom
    val pulse = 0.5f + 0.5f * sin(ambient * 1.7f)
    drawGlow(center, radius * 2.4f, Color(0xFFB8A8FF), 0.32f + 0.18f * pulse, dim)
    for (i in 0 until 5) {
        val ang = i * 72f + sin(ambient * 0.9f + i) * 3.5f
        rotate(degrees = ang, pivot = center) {
            val len = radius * (0.80f + 0.20f * open)
            val w = radius * 0.30f
            val petal = Path().apply {
                moveTo(center.x, center.y - radius * 0.10f)
                cubicTo(center.x + w, center.y - len * 0.42f, center.x + w * 0.78f, center.y - len * 0.86f, center.x, center.y - len)
                cubicTo(center.x - w * 0.78f, center.y - len * 0.86f, center.x - w, center.y - len * 0.42f, center.x, center.y - radius * 0.10f)
                close()
            }
            drawPath(
                petal,
                brush = Brush.linearGradient(
                    listOf(Color(0xFFFFFFF4).copy(alpha = 0.96f * a), Color(0xFFD6CCFF).copy(alpha = 0.94f * a), Color(0xFF9A8AE8).copy(alpha = 0.9f * a)),
                    start = center,
                    end = Offset(center.x, center.y - len),
                ),
            )
            drawPath(petal, color = Color.White.copy(alpha = 0.7f * a), style = Stroke(width = radius * 0.08f, join = StrokeJoin.Round))
        }
    }
    drawPath(starPath(center, radius * 0.34f, radius * 0.14f, points = 5), Color(0xFFFFF6C8).copy(alpha = 0.95f * a))
    drawCircle(Color(0xFFFFD772), radius = radius * 0.10f, center = center)
}

// ---------------------------------------------------------------------------
// 식물 6 — 수정 양치 (crystalfern, 에픽) — 달빛 온실
// ---------------------------------------------------------------------------
private fun DrawScope.drawCrystalFern(cx: Float, soilY: Float, size: Float, stage: Int, ambient: Float, bloom: Float, dim: Boolean) {
    val s = size
    when (stage) {
        0 -> {
            drawGlow(Offset(cx, soilY - s * 0.035f), s * 0.13f, Color(0xFF9BD8FF), 0.36f + 0.16f * sin(ambient * 2.5f), dim)
            // 다면체 수정 씨앗
            val c = Offset(cx, soilY - s * 0.05f)
            val p = Path().apply {
                moveTo(c.x, c.y - s * 0.072f)
                lineTo(c.x + s * 0.050f, c.y - s * 0.016f)
                lineTo(c.x + s * 0.030f, c.y + s * 0.052f)
                lineTo(c.x - s * 0.030f, c.y + s * 0.052f)
                lineTo(c.x - s * 0.050f, c.y - s * 0.016f)
                close()
            }
            drawPath(p, brush = Brush.linearGradient(listOf(Color(0xFFF2FCFF), Color(0xFF9BD8FF), Color(0xFF6B7FF2)), start = Offset(c.x - s * 0.05f, c.y - s * 0.07f), end = Offset(c.x + s * 0.05f, c.y + s * 0.05f)))
            drawPath(p, color = Color.White.copy(alpha = 0.75f), style = Stroke(width = s * 0.009f))
            drawLine(Color.White.copy(alpha = 0.55f), Offset(c.x, c.y - s * 0.07f), Offset(c.x, c.y + s * 0.05f), strokeWidth = s * 0.008f)
        }
        1 -> {
            // 작은 수정 잎 두 장
            drawCrystalBlade(Offset(cx, soilY), Offset(cx - s * 0.12f, soilY - s * 0.20f), s * 0.048f, dim)
            drawCrystalBlade(Offset(cx, soilY), Offset(cx + s * 0.12f, soilY - s * 0.16f), s * 0.044f, dim)
            drawCircle(Color.White.copy(alpha = 0.8f), radius = s * 0.013f, center = Offset(cx + s * 0.02f, soilY - s * 0.14f))
        }
        else -> {
            val full = stage >= Garden.MAX_STAGE
            val fronds = if (full) 7 else 4
            val len = s * (if (full) 0.44f else 0.32f)
            if (full) drawGlow(Offset(cx, soilY - s * 0.22f), s * 0.50f, Color(0xFF9BD8FF), 0.36f + 0.14f * sin(ambient * 1.9f), dim)
            // 부채꼴로 뻗은 수정 잎
            for (i in 0 until fronds) {
                val t = if (fronds == 1) 0.5f else i / (fronds - 1f)
                val ang = -Math.PI.toFloat() * (0.16f + 0.68f * t)
                val sway = sin(ambient * 1.2f + i * 0.7f) * 0.035f
                val a2 = ang + sway
                val base = Offset(cx, soilY - s * 0.02f)
                val tip = Offset(base.x + cos(a2) * len, base.y - sin(a2) * len * 0.94f)
                drawCrystalBlade(base, tip, s * (if (full) 0.060f else 0.052f), dim)
            }
            if (full) {
                // 가운데 수정 꽃: 다면체 보석 + 별빛
                val core = Offset(cx, soilY - s * 0.24f)
                val r = s * 0.085f
                val gem = Path().apply {
                    moveTo(core.x, core.y - r * 1.25f)
                    lineTo(core.x + r * 0.85f, core.y - r * 0.15f)
                    lineTo(core.x + r * 0.55f, core.y + r * 1.05f)
                    lineTo(core.x, core.y + r * 1.4f)
                    lineTo(core.x - r * 0.55f, core.y + r * 1.05f)
                    lineTo(core.x - r * 0.85f, core.y - r * 0.15f)
                    close()
                }
                val pulse = 0.5f + 0.5f * sin(ambient * 1.6f)
                drawGlow(core, r * 2.6f, Color(0xFFB8E8FF), 0.4f + 0.2f * pulse, dim)
                drawPath(gem, brush = Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFB8ECFF), Color(0xFF8F9BFF), Color(0xFF6B5BD0)), start = Offset(core.x - r, core.y - r), end = Offset(core.x + r, core.y + r)))
                drawPath(gem, color = Color.White.copy(alpha = 0.8f), style = Stroke(width = s * 0.010f))
                drawLine(Color.White.copy(alpha = 0.6f), Offset(core.x, core.y - r * 1.15f), Offset(core.x, core.y + r * 1.3f), strokeWidth = s * 0.008f)
                drawLine(Color.White.copy(alpha = 0.45f), Offset(core.x - r * 0.75f, core.y - r * 0.15f), Offset(core.x + r * 0.75f, core.y - r * 0.15f), strokeWidth = s * 0.007f)
                drawCircle(Color.White.copy(alpha = 0.7f * pulse), radius = r * 0.35f, center = Offset(core.x - r * 0.22f, core.y - r * 0.35f))
                // 잎 끝의 작은 수정 반짝임
                for (i in 0 until fronds) {
                    val t = i / (fronds - 1f)
                    val ang = -Math.PI.toFloat() * (0.16f + 0.68f * t)
                    val fx = cx + cos(ang) * len * 0.94f
                    val fy = soilY - s * 0.02f - sin(ang) * len * 0.90f
                    val tw = 0.5f + 0.5f * sin(ambient * 2.8f + i * 1.2f)
                    drawPath(starPath(Offset(fx, fy), s * 0.026f * (0.75f + 0.5f * tw), s * 0.008f, points = 4, rotationDeg = 0f), Color(0xFFEAF8FF).copy(alpha = 0.8f * tw))
                }
                for (i in 0 until 6) {
                    val a = i * 1.15f + ambient * 0.3f
                    val px = cx + cos(a) * s * (0.24f + 0.05f * (i % 3))
                    val py = soilY - s * 0.26f + sin(a * 1.4f) * s * 0.16f
                    val tw = 0.5f + 0.5f * sin(ambient * 3.0f + i * 1.5f)
                    drawCircle(Color(0xFFD8F4FF).copy(alpha = 0.55f * tw), radius = s * 0.012f, center = Offset(px, py))
                }
            } else {
                // 봉오리: 잎 사이에 빛나는 수정 결정
                val core = Offset(cx, soilY - s * 0.21f)
                val r = s * 0.052f
                val gem = Path().apply {
                    moveTo(core.x, core.y - r * 1.3f)
                    lineTo(core.x + r * 0.8f, core.y)
                    lineTo(core.x, core.y + r * 1.25f)
                    lineTo(core.x - r * 0.8f, core.y)
                    close()
                }
                drawGlow(core, r * 2.6f, Color(0xFFB8E8FF), 0.35f + 0.15f * sin(ambient * 2.0f), dim)
                drawPath(gem, brush = Brush.linearGradient(listOf(Color(0xFFF6FDFF), Color(0xFFB8ECFF), Color(0xFF7F8FF0)), start = Offset(core.x - r, core.y - r), end = Offset(core.x + r, core.y + r)))
                drawPath(gem, color = Color.White.copy(alpha = 0.78f), style = Stroke(width = s * 0.009f))
                drawLine(Color.White.copy(alpha = 0.55f), Offset(core.x, core.y - r * 1.2f), Offset(core.x, core.y + r * 1.15f), strokeWidth = s * 0.007f)
            }
        }
    }
}

/** 달빛 수정 잎 한 장: 반투명한 청보라 유리 결정. */
private fun DrawScope.drawCrystalBlade(base: Offset, tip: Offset, width: Float, dim: Boolean) {
    val dx = tip.x - base.x
    val dy = tip.y - base.y
    val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
    val ux = dx / len
    val uy = dy / len
    val nx = -uy
    val ny = ux
    val mid = Offset(base.x + dx * 0.46f, base.y + dy * 0.46f)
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
            colors = listOf(Color(0xFFF2FCFF).copy(alpha = 0.94f * a), Color(0xFF9BD8FF).copy(alpha = 0.88f * a), Color(0xFF7F82E8).copy(alpha = 0.90f * a)),
            start = base,
            end = tip,
        ),
    )
    drawPath(p, color = Color.White.copy(alpha = 0.78f * a), style = Stroke(width = width * 0.16f, join = StrokeJoin.Round))
    drawLine(Color.White.copy(alpha = 0.55f * a), base, tip, strokeWidth = width * 0.12f, cap = StrokeCap.Round)
    // 결정 면 반짝임
    drawLine(Color(0xFFB8ECFF).copy(alpha = 0.45f * a), Offset(base.x + dx * 0.35f + nx * width * 0.45f, base.y + dy * 0.35f + ny * width * 0.45f), Offset(base.x + dx * 0.62f + nx * width * 0.35f, base.y + dy * 0.62f + ny * width * 0.35f), strokeWidth = width * 0.09f, cap = StrokeCap.Round)
}

// ---------------------------------------------------------------------------
// 식물 7 — 서리 소나무 (frostpine, 일반) — 겨울 온실 (Phase 4)
// ---------------------------------------------------------------------------
private fun DrawScope.drawFrostPine(cx: Float, soilY: Float, size: Float, stage: Int, ambient: Float, bloom: Float, dim: Boolean) {
    val s = size
    when (stage) {
        0 -> {
            drawGlow(Offset(cx, soilY - s * 0.03f), s * 0.12f, Color(0xFFBFEAFF), 0.34f + 0.15f * sin(ambient * 2.3f), dim)
            // 흰빛 서리 씨앗(타원 + 찬 빛)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFF6FDFF), Color(0xFFA9DEF2), Color(0xFF3F6FA8)),
                    center = Offset(cx - s * 0.014f, soilY - s * 0.045f),
                    radius = s * 0.06f,
                ),
                topLeft = Offset(cx - s * 0.048f, soilY - s * 0.085f),
                size = Size(s * 0.096f, s * 0.08f),
            )
            drawCircle(Color.White.copy(alpha = 0.7f), radius = s * 0.011f, center = Offset(cx - s * 0.02f, soilY - s * 0.06f))
        }
        1 -> {
            // 어린 소나무 싹: 짧은 줄기 + 서리 내린 바늘 두 짝
            drawLine(Color(0xFF3F7A76), Offset(cx, soilY), Offset(cx, soilY - s * 0.13f), strokeWidth = s * 0.020f, cap = StrokeCap.Round)
            for (side in intArrayOf(-1, 1)) {
                for (k in 0 until 3) {
                    val ang = (if (side < 0) -1f else 1f) * (0.55f + 0.22f * k)
                    val len = s * (0.15f - 0.02f * k)
                    val base = Offset(cx, soilY - s * (0.035f + 0.03f * k))
                    val tip = Offset(base.x + sin(ang) * len, base.y - cos(ang) * len * 0.55f)
                    drawLine(Color(0xFF4E9C8E), base, tip, strokeWidth = s * 0.014f, cap = StrokeCap.Round)
                    drawLine(Color(0xFFE6FBFF).copy(alpha = 0.85f), base, tip, strokeWidth = s * 0.006f, cap = StrokeCap.Round)
                }
            }
            drawCircle(Color.White.copy(alpha = 0.85f), radius = s * 0.012f, center = Offset(cx, soilY - s * 0.14f))
        }
        else -> {
            val full = stage >= Garden.MAX_STAGE
            val tiers = if (full) 3 else 2
            if (full) drawGlow(Offset(cx, soilY - s * 0.26f), s * 0.50f, Color(0xFFBFEAFF), 0.34f + 0.14f * sin(ambient * 1.8f), dim)
            // 줄기
            drawLine(Color(0xFF4A5A62), Offset(cx, soilY), Offset(cx, soilY - s * 0.34f), strokeWidth = s * 0.028f, cap = StrokeCap.Round)
            // 아래에서 위로 3단 잎층 (삼각형)
            for (tier in 0 until tiers) {
                val t = tier / (tiers - 1f).coerceAtLeast(1f)
                val baseY = soilY - s * (0.03f + 0.105f * tier)
                val half = s * (0.30f - 0.065f * tier)
                val topY = baseY - s * 0.20f
                val needle = Path().apply {
                    moveTo(cx, topY)
                    lineTo(cx + half, baseY)
                    quadraticBezierTo(cx, baseY - s * 0.035f, cx - half, baseY)
                    close()
                }
                val a = if (dim) 0.7f else 1f
                drawPath(
                    needle,
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFD8F2F4).copy(alpha = 0.95f * a), Color(0xFF4E9C96).copy(alpha = 0.95f * a), Color(0xFF2A6274).copy(alpha = 0.95f * a)),
                        startY = topY,
                        endY = baseY,
                    ),
                )
                drawPath(needle, color = Color(0xFF1E424E).copy(alpha = 0.5f * a), style = Stroke(width = s * 0.010f, join = StrokeJoin.Round))
                // 가지에 쌓인 서리(흰색 눈결)
                val snowCap = Path().apply {
                    moveTo(cx, topY)
                    lineTo(cx + half * 0.72f, baseY - s * 0.045f)
                    quadraticBezierTo(cx, baseY - s * 0.085f, cx - half * 0.72f, baseY - s * 0.045f)
                    close()
                }
                drawPath(snowCap, brush = Brush.verticalGradient(listOf(Color(0xFFFFFFFF).copy(alpha = 0.92f * a), Color(0xFFD6F2FF).copy(alpha = 0.65f * a)), startY = topY, endY = baseY * 0.8f))
            }
            // 가지 중간에 빛나는 서리빛 점
            for (i in 0 until 5) {
                val a = i * 1.3f + ambient * 0.25f
                val px = cx + cos(a) * s * (0.14f + 0.05f * (i % 2))
                val py = soilY - s * (0.10f + 0.07f * (i % 3)) + sin(a * 1.5f) * s * 0.03f
                val tw = 0.5f + 0.5f * sin(ambient * 2.5f + i * 1.2f)
                drawCircle(Color(0xFFEAF9FF).copy(alpha = 0.65f * tw), radius = s * 0.010f, center = Offset(px, py))
            }
            if (full) {
                // 꼭대기 눈결 별 + 반짝임
                drawPath(starPath(Offset(cx, soilY - s * 0.40f), s * 0.050f, s * 0.018f, points = 6, rotationDeg = ambient * 20f), Color(0xFFF4FDFF).copy(alpha = 0.95f))
                for (i in 0 until 6) {
                    val a = i * 1.05f + ambient * 0.4f
                    val px = cx + cos(a) * s * 0.24f
                    val py = soilY - s * 0.30f + sin(a * 1.3f) * s * 0.12f
                    val tw = 0.5f + 0.5f * sin(ambient * 2.8f + i * 1.6f)
                    drawPath(starPath(Offset(px, py), s * 0.020f * (0.7f + 0.5f * tw), s * 0.006f, points = 4, rotationDeg = 0f), Color(0xFFEAF9FF).copy(alpha = 0.8f * tw))
                }
            } else {
                // 부풀어 오르는 서리 꽃봉오리
                val budC = Offset(cx, soilY - s * 0.33f)
                val bud = Path().apply {
                    moveTo(budC.x, budC.y - s * 0.10f)
                    cubicTo(budC.x + s * 0.070f, budC.y - s * 0.02f, budC.x + s * 0.050f, budC.y + s * 0.07f, budC.x, budC.y + s * 0.075f)
                    cubicTo(budC.x - s * 0.050f, budC.y + s * 0.07f, budC.x - s * 0.070f, budC.y - s * 0.02f, budC.x, budC.y - s * 0.10f)
                    close()
                }
                drawPath(bud, brush = Brush.linearGradient(listOf(Color(0xFFF6FDFF), Color(0xFFB8E6F8), Color(0xFF5C8EC8)), start = Offset(budC.x - s * 0.05f, budC.y - s * 0.1f), end = Offset(budC.x + s * 0.05f, budC.y + s * 0.08f)))
                drawPath(bud, color = Color.White.copy(alpha = 0.75f), style = Stroke(width = s * 0.009f))
                drawCircle(Color.White.copy(alpha = 0.8f), radius = s * 0.012f, center = Offset(budC.x - s * 0.02f, budC.y - s * 0.02f))
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 식물 8 — 고드름 초롱 (iciclebell, 희귀) — 겨울 온실 (Phase 4)
// ---------------------------------------------------------------------------
private fun DrawScope.drawIcicleBell(cx: Float, soilY: Float, size: Float, stage: Int, ambient: Float, bloom: Float, dim: Boolean) {
    val s = size
    when (stage) {
        0 -> {
            drawGlow(Offset(cx, soilY - s * 0.035f), s * 0.12f, Color(0xFF9BE8FF), 0.34f + 0.15f * sin(ambient * 2.4f), dim)
            // 다면체 얼음 씨앗
            val p = Path().apply {
                moveTo(cx, soilY - s * 0.095f)
                lineTo(cx + s * 0.040f, soilY - s * 0.045f)
                lineTo(cx + s * 0.026f, soilY + s * 0.010f)
                lineTo(cx - s * 0.026f, soilY + s * 0.010f)
                lineTo(cx - s * 0.040f, soilY - s * 0.045f)
                close()
            }
            drawPath(p, brush = Brush.linearGradient(listOf(Color(0xFFF6FDFF), Color(0xFFA6E4FF), Color(0xFF4C8AD8)), start = Offset(cx - s * 0.04f, soilY - s * 0.09f), end = Offset(cx + s * 0.04f, soilY + s * 0.01f)))
            drawPath(p, color = Color.White.copy(alpha = 0.75f), style = Stroke(width = s * 0.008f))
        }
        1 -> {
            // 가느다란 얼음 줄기와 축 처진 고드름 잎 두 장
            drawLine(Color(0xFF5A97B6), Offset(cx, soilY), Offset(cx, soilY - s * 0.15f), strokeWidth = s * 0.018f, cap = StrokeCap.Round)
            drawCrystalBlade(Offset(cx, soilY - s * 0.08f), Offset(cx - s * 0.12f, soilY - s * 0.12f), s * 0.036f, dim)
            drawCrystalBlade(Offset(cx, soilY - s * 0.08f), Offset(cx + s * 0.12f, soilY - s * 0.12f), s * 0.036f, dim)
            drawCircle(Color.White.copy(alpha = 0.85f), radius = s * 0.013f, center = Offset(cx, soilY - s * 0.16f))
        }
        else -> {
            val full = stage >= Garden.MAX_STAGE
            val stemH = s * (if (full) 0.44f else 0.34f)
            val top = Offset(cx + sin(ambient * 1.0f) * s * 0.010f, soilY - stemH)
            if (full) drawGlow(Offset(cx, soilY - s * 0.32f), s * 0.50f, Color(0xFF9BE8FF), 0.36f + 0.14f * sin(ambient * 1.8f), dim)
            // 아치형 얼음 줄기
            val stem = Path().apply {
                moveTo(cx, soilY)
                cubicTo(cx - s * 0.04f, soilY - stemH * 0.45f, cx - s * 0.05f, soilY - stemH * 0.80f, top.x, top.y)
            }
            drawPath(stem, Color(0xFF5A97B6), style = Stroke(width = s * 0.022f, cap = StrokeCap.Round))
            drawPath(stem, Color(0xFFD6F6FF).copy(alpha = 0.55f), style = Stroke(width = s * 0.008f, cap = StrokeCap.Round))
            // 줄기 위 작은 얼음 잎
            drawCrystalBlade(Offset(cx, soilY - stemH * 0.35f), Offset(cx - s * 0.13f, soilY - stemH * 0.52f), s * 0.034f, dim)
            drawCrystalBlade(Offset(cx, soilY - stemH * 0.55f), Offset(cx + s * 0.12f, soilY - stemH * 0.68f), s * 0.032f, dim)

            val bells = if (full) 4 else 3
            val spread = s * (if (full) 0.25f else 0.18f)
            for (i in 0 until bells) {
                val t = if (bells == 1) 0.5f else i / (bells - 1f)
                val bx = top.x + (t - 0.5f) * 2f * spread
                val hang = s * (0.06f + 0.05f * kotlin.math.abs(t - 0.5f) * 2f) + sin(ambient * 1.4f + i) * s * 0.008f
                val bellTop = Offset(bx, top.y + hang)
                val stalk = Path().apply {
                    moveTo(top.x, top.y)
                    quadraticBezierTo((top.x + bx) * 0.5f, top.y - s * 0.02f, bellTop.x, bellTop.y)
                }
                drawPath(stalk, Color(0xFF5A97B6), style = Stroke(width = s * 0.012f, cap = StrokeCap.Round))
                if (full) drawIcicleLantern(bellTop, s * 0.105f, ambient + i * 0.9f, bloom, dim)
                else drawIcicleBud(bellTop, s * 0.070f, dim)
            }
            if (full) {
                for (i in 0 until 8) {
                    val a = i * 0.95f + ambient * 0.35f
                    val px = cx + cos(a) * s * (0.20f + 0.05f * (i % 3))
                    val py = soilY - s * 0.30f + sin(a * 1.35f) * s * 0.15f
                    val tw = 0.5f + 0.5f * sin(ambient * 3.0f + i * 1.5f)
                    drawPath(starPath(Offset(px, py), s * 0.020f * (0.7f + 0.5f * tw), s * 0.006f, points = 4, rotationDeg = 0f), Color(0xFFF0FBFF).copy(alpha = 0.8f * tw))
                }
            }
        }
    }
}

/** 닫힌 고드름 꽃봉오리: 아래로 길게 뻗은 반투명 얼음 방울. */
private fun DrawScope.drawIcicleBud(top: Offset, len: Float, dim: Boolean) {
    val a = if (dim) 0.7f else 1f
    val p = Path().apply {
        moveTo(top.x, top.y - len * 0.10f)
        cubicTo(top.x + len * 0.50f, top.y + len * 0.10f, top.x + len * 0.34f, top.y + len * 0.80f, top.x, top.y + len * 1.15f)
        cubicTo(top.x - len * 0.34f, top.y + len * 0.80f, top.x - len * 0.50f, top.y + len * 0.10f, top.x, top.y - len * 0.10f)
        close()
    }
    drawPath(p, brush = Brush.verticalGradient(listOf(Color(0xFFF4FDFF).copy(alpha = 0.95f * a), Color(0xFFA6E4FF).copy(alpha = 0.9f * a), Color(0xFF5C8AD8).copy(alpha = 0.9f * a)), startY = top.y - len * 0.1f, endY = top.y + len * 1.15f))
    drawPath(p, color = Color.White.copy(alpha = 0.7f * a), style = Stroke(width = len * 0.08f))
    drawCircle(Color.White.copy(alpha = 0.8f * a), radius = len * 0.10f, center = Offset(top.x - len * 0.16f, top.y + len * 0.22f))
}

/** 고드름 초롱꽃: 아래로 매달린 유리 종 + 안쪽에서 새어 나오는 푸른 빛. */
private fun DrawScope.drawIcicleLantern(top: Offset, len: Float, ambient: Float, bloom: Float, dim: Boolean) {
    val a = if (dim) 0.72f else 1f
    val open = 0.6f + 0.4f * bloom
    val pulse = 0.5f + 0.5f * sin(ambient * 1.6f)
    val w = len * 0.56f * open
    val depth = len * (0.95f + 0.35f * bloom)
    drawGlow(Offset(top.x, top.y + depth * 0.55f), len * 2.2f, Color(0xFF9BE8FF), 0.36f + 0.18f * pulse, dim)
    // 초롱 몸통 (아래로 뾰족한 고드름)
    val bell = Path().apply {
        moveTo(top.x, top.y - len * 0.10f)
        cubicTo(top.x + w * 0.95f, top.y + len * 0.10f, top.x + w * 0.80f, top.y + depth * 0.75f, top.x, top.y + depth)
        cubicTo(top.x - w * 0.80f, top.y + depth * 0.75f, top.x - w * 0.95f, top.y + len * 0.10f, top.x, top.y - len * 0.10f)
        close()
    }
    drawPath(bell, brush = Brush.verticalGradient(listOf(Color(0xFFF4FDFF).copy(alpha = 0.96f * a), Color(0xFFB4EAFF).copy(alpha = 0.92f * a), Color(0xFF6CC4F2).copy(alpha = 0.9f * a), Color(0xFF8E9CFF).copy(alpha = 0.9f * a)), startY = top.y - len * 0.1f, endY = top.y + depth))
    drawPath(bell, color = Color.White.copy(alpha = 0.75f * a), style = Stroke(width = len * 0.07f, join = StrokeJoin.Round))
    // 초롱 안의 불빛
    drawCircle(brush = Brush.radialGradient(listOf(Color(0xFFFFFFE0).copy(alpha = 0.95f * a), Color(0xFF9BE8FF).copy(alpha = 0.75f * a), Color.Transparent), center = Offset(top.x, top.y + depth * 0.45f), radius = w * 0.9f), radius = w * 0.85f, center = Offset(top.x, top.y + depth * 0.45f))
    drawCircle(Color(0xFFFFF8D6).copy(alpha = 0.95f * a), radius = len * 0.11f, center = Offset(top.x, top.y + depth * 0.45f))
    // 세로 결정면
    drawLine(Color.White.copy(alpha = 0.55f * a), Offset(top.x, top.y), Offset(top.x, top.y + depth * 0.88f), strokeWidth = len * 0.045f, cap = StrokeCap.Round)
    drawLine(Color.White.copy(alpha = 0.4f * a), Offset(top.x - w * 0.40f, top.y + len * 0.20f), Offset(top.x - w * 0.22f, top.y + depth * 0.66f), strokeWidth = len * 0.035f, cap = StrokeCap.Round)
    drawLine(Color.White.copy(alpha = 0.4f * a), Offset(top.x + w * 0.40f, top.y + len * 0.20f), Offset(top.x + w * 0.22f, top.y + depth * 0.66f), strokeWidth = len * 0.035f, cap = StrokeCap.Round)
    // 끝에 매달린 물방울
    drawDroplet(Offset(top.x, top.y + depth + len * 0.12f), len * 0.16f, Color(0xFFC8F0FF), dim)
}

// ---------------------------------------------------------------------------
// 식물 9 — 얼음 수련 (icelily, 에픽) — 겨울 온실 (Phase 4)
// ---------------------------------------------------------------------------
private fun DrawScope.drawIceLily(cx: Float, soilY: Float, size: Float, stage: Int, ambient: Float, bloom: Float, dim: Boolean) {
    val s = size
    when (stage) {
        0 -> {
            drawGlow(Offset(cx, soilY - s * 0.035f), s * 0.13f, Color(0xFFCFE8FF), 0.36f + 0.16f * sin(ambient * 2.5f), dim)
            // 육각 얼음 결정 씨앗
            val c = Offset(cx, soilY - s * 0.05f)
            val p = Path().apply {
                for (k in 0 until 6) {
                    val ang = Math.toRadians(k * 60.0 - 90.0)
                    val x = c.x + (cos(ang.toFloat()) * s * 0.066f)
                    val y = c.y + (sin(ang.toFloat()) * s * 0.066f)
                    if (k == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
            drawPath(p, brush = Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFC8E8FF), Color(0xFF8A8CF2)), start = Offset(c.x - s * 0.06f, c.y - s * 0.06f), end = Offset(c.x + s * 0.06f, c.y + s * 0.06f)))
            drawPath(p, color = Color.White.copy(alpha = 0.8f), style = Stroke(width = s * 0.008f))
            drawCircle(Color.White.copy(alpha = 0.8f), radius = s * 0.012f, center = Offset(c.x - s * 0.016f, c.y - s * 0.018f))
        }
        1 -> {
            // 작은 얼음 수련 잎 한 장 + 물 위 싹
            drawOval(color = Color(0xFF9BD8F2).copy(alpha = 0.85f), topLeft = Offset(cx - s * 0.15f, soilY - s * 0.055f), size = Size(s * 0.30f, s * 0.085f))
            drawOval(color = Color(0xFFE6FBFF).copy(alpha = 0.7f), topLeft = Offset(cx - s * 0.11f, soilY - s * 0.065f), size = Size(s * 0.16f, s * 0.045f))
            drawCrystalBlade(Offset(cx, soilY - s * 0.04f), Offset(cx - s * 0.02f, soilY - s * 0.17f), s * 0.030f, dim)
            drawCircle(Color.White.copy(alpha = 0.8f), radius = s * 0.012f, center = Offset(cx, soilY - s * 0.18f))
        }
        else -> {
            val full = stage >= Garden.MAX_STAGE
            // 얼음 연못: 둥근 물그림자 + 눈 테두리
            drawOval(color = Color(0xFF0A2B44).copy(alpha = 0.45f), topLeft = Offset(cx - s * 0.34f, soilY - s * 0.11f), size = Size(s * 0.68f, s * 0.22f))
            drawOval(brush = Brush.radialGradient(listOf(Color(0xFFB8E8FF).copy(alpha = 0.75f), Color(0xFF4C90D8).copy(alpha = 0.55f), Color(0xFF1A4A7C).copy(alpha = 0.5f)), center = Offset(cx, soilY - s * 0.02f), radius = s * 0.33f), topLeft = Offset(cx - s * 0.32f, soilY - s * 0.095f), size = Size(s * 0.64f, s * 0.19f))
            drawOval(color = Color(0xFFEAF8FF).copy(alpha = 0.85f), topLeft = Offset(cx - s * 0.34f, soilY - s * 0.105f), size = Size(s * 0.30f, s * 0.05f))
            drawOval(color = Color(0xFFEAF8FF).copy(alpha = 0.75f), topLeft = Offset(cx + s * 0.05f, soilY + s * 0.015f), size = Size(s * 0.28f, s * 0.045f))
            // 수련 잎 두 장
            drawOval(color = Color(0xFF5FB8D8).copy(alpha = 0.9f), topLeft = Offset(cx - s * 0.30f, soilY - s * 0.035f), size = Size(s * 0.26f, s * 0.085f))
            drawOval(color = Color(0xFF7FD0E8).copy(alpha = 0.9f), topLeft = Offset(cx + s * 0.04f, soilY - s * 0.025f), size = Size(s * 0.28f, s * 0.09f))
            if (full) {
                val center = Offset(cx, soilY - s * 0.20f)
                drawGlow(center, s * 0.48f, Color(0xFFBFD8FF), 0.38f + 0.16f * sin(ambient * 1.7f), dim)
                drawIceLilyBloom(center, s * 0.20f, ambient, bloom, dim)
                // 눈가루·반짝임
                for (i in 0 until 9) {
                    val a = i * 0.7f + ambient * 0.3f
                    val px = cx + cos(a) * s * (0.22f + 0.05f * (i % 3))
                    val py = soilY - s * 0.24f + sin(a * 1.4f) * s * 0.14f
                    val tw = 0.5f + 0.5f * sin(ambient * 3.0f + i * 1.4f)
                    drawPath(starPath(Offset(px, py), s * 0.022f * (0.7f + 0.5f * tw), s * 0.006f, points = 4, rotationDeg = 0f), Color(0xFFF2FAFF).copy(alpha = 0.85f * tw))
                }
            } else {
                // 얼음 봉오리: 뾰족한 수정 결정 + 아래 꽃받침
                val c = Offset(cx, soilY - s * 0.20f)
                drawGlow(c, s * 0.34f, Color(0xFFBFD8FF), 0.34f + 0.14f * sin(ambient * 2.0f), dim)
                val bud = Path().apply {
                    moveTo(c.x, c.y - s * 0.15f)
                    cubicTo(c.x + s * 0.085f, c.y - s * 0.04f, c.x + s * 0.060f, c.y + s * 0.075f, c.x, c.y + s * 0.085f)
                    cubicTo(c.x - s * 0.060f, c.y + s * 0.075f, c.x - s * 0.085f, c.y - s * 0.04f, c.x, c.y - s * 0.15f)
                    close()
                }
                drawPath(bud, brush = Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFC8E8FF), Color(0xFF9A9CF4)), start = Offset(c.x - s * 0.06f, c.y - s * 0.14f), end = Offset(c.x + s * 0.06f, c.y + s * 0.09f)))
                drawPath(bud, color = Color.White.copy(alpha = 0.8f), style = Stroke(width = s * 0.009f))
                drawLine(Color.White.copy(alpha = 0.55f), Offset(c.x, c.y - s * 0.12f), Offset(c.x, c.y + s * 0.07f), strokeWidth = s * 0.008f, cap = StrokeCap.Round)
                drawCircle(Color.White.copy(alpha = 0.85f), radius = s * 0.013f, center = Offset(c.x - s * 0.02f, c.y - s * 0.04f))
            }
        }
    }
}

/** 얼음 수련 개화: 여섯 겹의 투명한 꽃잎 + 두 겹의 안쪽 꽃잎 + 얼음빛 꽃술. */
private fun DrawScope.drawIceLilyBloom(center: Offset, radius: Float, ambient: Float, bloom: Float, dim: Boolean) {
    val a = if (dim) 0.72f else 1f
    val open = 0.5f + 0.5f * bloom
    val pulse = 0.5f + 0.5f * sin(ambient * 1.8f)
    drawGlow(center, radius * 1.8f, Color(0xFFCFE8FF), 0.34f + 0.18f * pulse, dim)
    // 바깥 꽃잎 6장
    for (i in 0 until 6) {
        val ang = i * (360f / 6f) + sin(ambient * 0.8f + i) * 2.5f
        rotate(degrees = ang, pivot = center) {
            val len = radius * (0.78f + 0.22f * open)
            val w = radius * 0.36f * (0.7f + 0.3f * open)
            val petal = Path().apply {
                moveTo(center.x, center.y - radius * 0.05f)
                cubicTo(center.x + w, center.y - len * 0.35f, center.x + w * 0.82f, center.y - len * 0.86f, center.x, center.y - len)
                cubicTo(center.x - w * 0.82f, center.y - len * 0.86f, center.x - w, center.y - len * 0.35f, center.x, center.y - radius * 0.05f)
                close()
            }
            drawPath(petal, brush = Brush.linearGradient(listOf(Color(0xFFFFFFFF).copy(alpha = 0.96f * a), Color(0xFFC8ECFF).copy(alpha = 0.92f * a), Color(0xFF9EC4FF).copy(alpha = 0.88f * a), Color(0xFFB8A8FF).copy(alpha = 0.86f * a)), start = center, end = Offset(center.x, center.y - len)))
            drawPath(petal, color = Color.White.copy(alpha = 0.85f * a), style = Stroke(width = radius * 0.035f, join = StrokeJoin.Round))
            drawLine(Color.White.copy(alpha = 0.55f * a), Offset(center.x, center.y - radius * 0.12f), Offset(center.x, center.y - len * 0.84f), strokeWidth = radius * 0.028f, cap = StrokeCap.Round)
        }
    }
    // 안쪽 꽃잎 6장 (반 회전, 더 작게)
    for (i in 0 until 6) {
        val ang = i * 60f + 30f + sin(ambient * 0.9f + i * 1.3f) * 2f
        rotate(degrees = ang, pivot = center) {
            val len = radius * 0.52f * open
            val w = radius * 0.20f
            val petal = Path().apply {
                moveTo(center.x, center.y - radius * 0.04f)
                cubicTo(center.x + w, center.y - len * 0.4f, center.x + w * 0.75f, center.y - len * 0.88f, center.x, center.y - len)
                cubicTo(center.x - w * 0.75f, center.y - len * 0.88f, center.x - w, center.y - len * 0.4f, center.x, center.y - radius * 0.04f)
                close()
            }
            drawPath(petal, brush = Brush.linearGradient(listOf(Color(0xFFF8FDFF).copy(alpha = 0.95f * a), Color(0xFFD6F0FF).copy(alpha = 0.9f * a), Color(0xFFB8CCFF).copy(alpha = 0.85f * a)), start = center, end = Offset(center.x, center.y - len)))
            drawPath(petal, color = Color.White.copy(alpha = 0.75f * a), style = Stroke(width = radius * 0.024f, join = StrokeJoin.Round))
        }
    }
    // 꽃 중심: 빛나는 얼음 알갱이 + 별빛 수술
    drawCircle(brush = Brush.radialGradient(listOf(Color(0xFFFFFFFF), Color(0xFFCFE8FF), Color(0xFF8A9CF2)), center = center, radius = radius * 0.30f), radius = radius * 0.18f, center = center)
    for (i in 0 until 6) {
        val ang = i * 1.05f + 0.3f
        val tx = center.x + cos(ang) * radius * 0.30f
        val ty = center.y + sin(ang) * radius * 0.30f
        drawLine(Color(0xFFF0F8FF).copy(alpha = 0.9f * a), center, Offset(tx, ty), strokeWidth = radius * 0.022f, cap = StrokeCap.Round)
        drawCircle(Color(0xFFFFFFFF), radius = radius * 0.042f, center = Offset(tx, ty))
    }
}

// ---------------------------------------------------------------------------
// 식물 10 — 단풍 분재 (maplebonsai, 일반) — 가을 온실 (Phase 5)
// ---------------------------------------------------------------------------
private fun DrawScope.drawMapleBonsai(cx: Float, soilY: Float, size: Float, stage: Int, ambient: Float, bloom: Float, dim: Boolean) {
    val s = size
    when (stage) {
        0 -> {
            drawGlow(Offset(cx, soilY - s * 0.03f), s * 0.12f, Color(0xFFFFB65C), 0.34f + 0.15f * sin(ambient * 2.2f), dim)
            // 단풍 시과(날개 달린 씨앗): 둥근 씨앗 + 날개 한 쌍
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFD9A0), Color(0xFFE0762B), Color(0xFF8A3A12)),
                    center = Offset(cx - s * 0.015f, soilY - s * 0.05f),
                    radius = s * 0.06f,
                ),
                topLeft = Offset(cx - s * 0.048f, soilY - s * 0.082f),
                size = Size(s * 0.096f, s * 0.074f),
            )
            drawLeaf(Offset(cx + s * 0.012f, soilY - s * 0.052f), Offset(cx + s * 0.095f, soilY - s * 0.098f), s * 0.022f, Color(0xFFF2A24A), Color(0xFFFFD9A0), dim)
            drawLeaf(Offset(cx - s * 0.012f, soilY - s * 0.052f), Offset(cx - s * 0.088f, soilY - s * 0.10f), s * 0.022f, Color(0xFFE0762B), Color(0xFFF2A24A), dim)
            drawCircle(Color.White.copy(alpha = 0.55f), radius = s * 0.011f, center = Offset(cx - s * 0.02f, soilY - s * 0.06f))
        }
        1 -> {
            // 어린 단풍 싹: 짧은 갈색 줄기 + 붉은 단풍잎 두 장
            drawLine(Color(0xFF7A4A2A), Offset(cx, soilY), Offset(cx, soilY - s * 0.13f), strokeWidth = s * 0.022f, cap = StrokeCap.Round)
            drawMapleLeaf(Offset(cx - s * 0.10f, soilY - s * 0.185f), s * 0.085f, -24f + sin(ambient * 1.2f) * 4f, Color(0xFFE8602B), Color(0xFFFFB65C), dim)
            drawMapleLeaf(Offset(cx + s * 0.10f, soilY - s * 0.205f), s * 0.090f, 22f + sin(ambient * 1.2f + 1f) * 4f, Color(0xFFE8602B), Color(0xFFF7A03E), dim)
            drawCircle(Color(0xFFFFE08A).copy(alpha = 0.8f), radius = s * 0.016f, center = Offset(cx, soilY - s * 0.145f))
        }
        else -> {
            val full = stage >= Garden.MAX_STAGE
            val trunkTop = soilY - s * (if (full) 0.34f else 0.27f)
            if (full) drawGlow(Offset(cx, soilY - s * 0.34f), s * 0.48f, Color(0xFFFFB65C), 0.32f + 0.13f * sin(ambient * 1.8f), dim)
            // 굽은 분재 줄기 (밑동이 굵고 위로 갈수록 가늘게)
            val trunk = Path().apply {
                moveTo(cx - s * 0.045f, soilY)
                cubicTo(cx - s * 0.020f, soilY - s * 0.10f, cx - s * 0.075f, soilY - s * 0.19f, cx - s * 0.020f, trunkTop)
                lineTo(cx + s * 0.030f, trunkTop)
                cubicTo(cx - s * 0.020f, soilY - s * 0.18f, cx + s * 0.060f, soilY - s * 0.10f, cx + s * 0.050f, soilY)
                close()
            }
            drawPath(trunk, brush = Brush.horizontalGradient(listOf(Color(0xFF4E2A16), Color(0xFF8A5230), Color(0xFF5E321A)), startX = cx - s * 0.06f, endX = cx + s * 0.06f))
            drawPath(trunk, color = Color(0xFF2E160A).copy(alpha = 0.55f), style = Stroke(width = s * 0.008f, join = StrokeJoin.Round))
            // 가지 뻗기 (왼쪽·오른쪽·위)
            val branches = if (full) 4 else 3
            val spread = s * (if (full) 0.24f else 0.17f)
            val clusterY = trunkTop - s * 0.02f
            for (i in 0 until branches) {
                val t = if (branches == 1) 0.5f else i / (branches - 1f)
                val bx = cx + (t - 0.5f) * 2f * spread + sin(ambient * 1.1f + i * 0.9f) * s * 0.008f
                val by = clusterY - s * (0.10f + 0.05f * (1f - kotlin.math.abs(t - 0.5f) * 2f))
                val branch = Path().apply {
                    moveTo(cx, trunkTop + s * 0.04f)
                    quadraticBezierTo((cx + bx) * 0.5f, trunkTop - s * 0.06f, bx, by)
                }
                drawPath(branch, Color(0xFF6A3A1E), style = Stroke(width = s * 0.016f, cap = StrokeCap.Round))
                if (full) {
                    drawMapleLeaf(Offset(bx, by - s * 0.02f), s * 0.105f, (t - 0.5f) * 60f + sin(ambient * 1.3f + i) * 5f, Color(0xFFD9482A), Color(0xFFFFC55A), dim)
                    drawMapleLeaf(Offset(bx - s * 0.035f, by + s * 0.03f), s * 0.082f, (t - 0.5f) * 60f - 28f, Color(0xFFE86A2B), Color(0xFFFFD27A), dim)
                    drawMapleLeaf(Offset(bx + s * 0.040f, by + s * 0.02f), s * 0.078f, (t - 0.5f) * 60f + 30f, Color(0xFFC73A22), Color(0xFFF2913A), dim)
                } else {
                    // 봉오리 단계: 작은 붉은 잎 몇 장 + 맺히기 시작한 호박빛 봉오리
                    drawMapleLeaf(Offset(bx, by), s * 0.070f, (t - 0.5f) * 55f, Color(0xFFD9482A), Color(0xFFFFB65C), dim)
                    drawCircle(Color(0xFFFFE08A).copy(alpha = 0.9f), radius = s * 0.026f, center = Offset(bx + s * 0.01f, by - s * 0.035f))
                    drawCircle(Color(0xFFFFF3C4).copy(alpha = 0.8f), radius = s * 0.012f, center = Offset(bx + s * 0.004f, by - s * 0.042f))
                }
            }
            if (full) {
                // 꼭대기 단풍잎 관 + 호박빛 꽃가루
                drawMapleLeaf(Offset(cx, clusterY - s * 0.155f), s * 0.115f, sin(ambient * 0.9f) * 6f, Color(0xFFD9482A), Color(0xFFFFD27A), dim)
                for (i in 0 until 7) {
                    val a = i * 0.95f + ambient * 0.35f
                    val px = cx + cos(a) * s * (0.20f + 0.04f * (i % 3))
                    val py = soilY - s * 0.34f + sin(a * 1.35f) * s * 0.14f
                    val tw = 0.5f + 0.5f * sin(ambient * 2.8f + i * 1.5f)
                    drawPath(starPath(Offset(px, py), s * 0.020f * (0.7f + 0.5f * tw), s * 0.006f, points = 4, rotationDeg = 0f), Color(0xFFFFE7B0).copy(alpha = 0.85f * tw))
                }
                // 천천히 흩날리는 작은 단풍잎 두 장
                for (k in 0 until 2) {
                    val falling = ((ambient * 0.16f + k * 0.5f) % 1f)
                    val fx = cx + (if (k == 0) -1f else 1f) * s * (0.16f + 0.08f * falling)
                    val fy = soilY - s * (0.30f - 0.26f * falling)
                    drawMapleLeaf(Offset(fx, fy), s * 0.042f, ambient * 40f * (if (k == 0) 1f else -1f), Color(0xFFE8602B), Color(0xFFFFC55A), dim, alphaMul = (1f - falling).coerceIn(0.2f, 1f))
                }
            }
        }
    }
}

/** 단풍잎 한 장: 다섯 갈래 잎과 잎자루. */
private fun DrawScope.drawMapleLeaf(center: Offset, r: Float, rotDeg: Float, colA: Color, colB: Color, dim: Boolean, alphaMul: Float = 1f) {
    val a = (if (dim) 0.72f else 1f) * alphaMul
    // 잎자루
    val stemAng = Math.toRadians((90f + rotDeg).toDouble()).toFloat()
    drawLine(Color(0xFF7A3A1C).copy(alpha = a), center, Offset(center.x + cos(stemAng) * r * 0.62f, center.y + sin(stemAng) * r * 0.62f), strokeWidth = r * 0.085f, cap = StrokeCap.Round)
    // 5갈래 잎: 바깥 갈래 끝(±72°)과 사이 홈(안쪽 44%)을 번갈아 연결
    val p = Path()
    for (i in 0..4) {
        val lobe = -90f + i * 72f + rotDeg
        val notchA1 = Math.toRadians((lobe - 36f).toDouble()).toFloat()
        val tipA = Math.toRadians(lobe.toDouble()).toFloat()
        val notchA2 = Math.toRadians((lobe + 36f).toDouble()).toFloat()
        val n1 = Offset(center.x + cos(notchA1) * r * 0.44f, center.y + sin(notchA1) * r * 0.44f)
        val tip = Offset(center.x + cos(tipA) * r, center.y + sin(tipA) * r)
        val n2 = Offset(center.x + cos(notchA2) * r * 0.44f, center.y + sin(notchA2) * r * 0.44f)
        if (i == 0) p.moveTo(n1.x, n1.y) else p.lineTo(n1.x, n1.y)
        p.lineTo(tip.x, tip.y)
        p.lineTo(n2.x, n2.y)
    }
    p.close()
    drawPath(p, brush = Brush.linearGradient(listOf(colB.copy(alpha = 0.96f * a), colA.copy(alpha = 0.94f * a)), start = Offset(center.x - r * 0.3f, center.y - r), end = Offset(center.x + r * 0.3f, center.y + r * 0.6f)))
    drawPath(p, color = Color(0xFF7A2410).copy(alpha = 0.5f * a), style = Stroke(width = r * 0.045f, join = StrokeJoin.Round))
    // 가운데 잎맥
    val tipA = Math.toRadians((-90f + rotDeg).toDouble()).toFloat()
    drawLine(Color(0xFFFFE0A0).copy(alpha = 0.5f * a), center, Offset(center.x + cos(tipA) * r * 0.8f, center.y + sin(tipA) * r * 0.8f), strokeWidth = r * 0.055f, cap = StrokeCap.Round)
}

// ---------------------------------------------------------------------------
// 식물 11 — 호박등 꽃 (pumpkinlantern, 희귀) — 가을 온실 (Phase 5)
// ---------------------------------------------------------------------------
private fun DrawScope.drawPumpkinLantern(cx: Float, soilY: Float, size: Float, stage: Int, ambient: Float, bloom: Float, dim: Boolean) {
    val s = size
    when (stage) {
        0 -> {
            drawGlow(Offset(cx, soilY - s * 0.03f), s * 0.13f, Color(0xFFFFA94D), 0.36f + 0.16f * sin(ambient * 2.4f), dim)
            // 납작한 호박 씨앗
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFF3DA), Color(0xFFF2A24A), Color(0xFF8A5016)),
                    center = Offset(cx - s * 0.012f, soilY - s * 0.048f),
                    radius = s * 0.07f,
                ),
                topLeft = Offset(cx - s * 0.055f, soilY - s * 0.080f),
                size = Size(s * 0.110f, s * 0.068f),
            )
            drawOval(color = Color.White.copy(alpha = 0.45f), topLeft = Offset(cx - s * 0.030f, soilY - s * 0.070f), size = Size(s * 0.036f, s * 0.018f))
        }
        1 -> {
            // 휘어 오르는 덩굴 줄기 + 둥근 호박잎 두 장
            val stem = Path().apply {
                moveTo(cx, soilY)
                cubicTo(cx - s * 0.035f, soilY - s * 0.07f, cx + s * 0.045f, soilY - s * 0.10f, cx, soilY - s * 0.15f)
            }
            drawPath(stem, Color(0xFF4E8C3A), style = Stroke(width = s * 0.020f, cap = StrokeCap.Round))
            drawLeaf(Offset(cx, soilY - s * 0.075f), Offset(cx - s * 0.16f, soilY - s * 0.135f), s * 0.095f, Color(0xFF6FB24A), Color(0xFFC9E88A), dim)
            drawLeaf(Offset(cx, soilY - s * 0.105f), Offset(cx + s * 0.16f, soilY - s * 0.165f), s * 0.095f, Color(0xFF6FB24A), Color(0xFFD9F09A), dim)
            drawCircle(Color(0xFFFFD27A).copy(alpha = 0.85f), radius = s * 0.016f, center = Offset(cx, soilY - s * 0.16f))
        }
        else -> {
            val full = stage >= Garden.MAX_STAGE
            val stemH = s * (if (full) 0.30f else 0.25f)
            val top = Offset(cx + sin(ambient * 1.0f) * s * 0.010f, soilY - stemH)
            if (full) drawGlow(Offset(cx, soilY - s * 0.34f), s * 0.52f, Color(0xFFFFA94D), 0.38f + 0.15f * sin(ambient * 1.9f), dim)
            // 아치형 덩굴 줄기
            val stem = Path().apply {
                moveTo(cx, soilY)
                cubicTo(cx - s * 0.05f, soilY - stemH * 0.45f, cx + s * 0.04f, soilY - stemH * 0.75f, top.x, top.y)
            }
            drawPath(stem, Color(0xFF4E8C3A), style = Stroke(width = s * 0.022f, cap = StrokeCap.Round))
            drawPath(stem, Color(0xFFB9E07A).copy(alpha = 0.45f), style = Stroke(width = s * 0.007f, cap = StrokeCap.Round))
            // 덩굴 잎 두 장 + 나선 덩굴손
            drawLeaf(Offset(cx, soilY - stemH * 0.34f), Offset(cx - s * 0.17f, soilY - stemH * 0.50f), s * 0.090f, Color(0xFF5FA844), Color(0xFFC9E88A), dim)
            drawLeaf(Offset(cx, soilY - stemH * 0.55f), Offset(cx + s * 0.16f, soilY - stemH * 0.68f), s * 0.085f, Color(0xFF5FA844), Color(0xFFD9F09A), dim)
            drawCircle(Color(0xFF6FB24A), radius = s * 0.014f, center = Offset(cx + s * 0.20f, soilY - stemH * 0.74f))
            drawCircle(Color(0xFF8CCB5A), radius = s * 0.010f, center = Offset(cx + s * 0.225f, soilY - stemH * 0.70f))
            if (full) {
                // 메인 호박등 꽃
                val lanternC = Offset(top.x, top.y - s * 0.08f)
                // 꼭지(초록 꽃받침 별 + 짧은 덩굴 꼭지)
                drawPath(starPath(Offset(lanternC.x, lanternC.y - s * 0.045f), s * 0.085f, s * 0.032f, points = 5, rotationDeg = 18f), Color(0xFF4E8C3A))
                drawLine(Color(0xFF3E7330), Offset(lanternC.x, lanternC.y - s * 0.05f), Offset(lanternC.x + s * 0.012f, lanternC.y - s * 0.11f), strokeWidth = s * 0.024f, cap = StrokeCap.Round)
                drawPumpkinLanternBloom(lanternC, s * 0.185f, ambient, bloom, dim)
                // 곁 호박등 봉오리 두 개
                for (k in 0 until 2) {
                    val side = if (k == 0) -1f else 1f
                    val bx = top.x + side * s * 0.20f + sin(ambient * 1.3f + k) * s * 0.010f
                    val by = top.y + s * 0.09f
                    val sideStem = Path().apply {
                        moveTo(top.x, top.y + s * 0.02f)
                        quadraticBezierTo(top.x + side * s * 0.10f, top.y + s * 0.01f, bx, by)
                    }
                    drawPath(sideStem, Color(0xFF4E8C3A), style = Stroke(width = s * 0.012f, cap = StrokeCap.Round))
                    drawPumpkinBud(Offset(bx, by), s * 0.070f, ambient + k * 1.1f, dim)
                }
                // 떠오르는 호박빛 불티
                for (i in 0 until 8) {
                    val a = i * 0.85f + ambient * 0.4f
                    val px = cx + cos(a) * s * (0.22f + 0.06f * (i % 3))
                    val py = soilY - s * 0.34f + sin(a * 1.3f) * s * 0.16f
                    val tw = 0.5f + 0.5f * sin(ambient * 3.0f + i * 1.4f)
                    drawCircle(Color(0xFFFFD27A).copy(alpha = 0.75f * tw), radius = s * 0.014f * (0.7f + 0.6f * tw), center = Offset(px, py))
                }
            } else {
                // 봉오리 단계: 작은 주황 호박 봉오리 + 초록 꽃받침
                drawPumpkinBud(Offset(top.x, top.y - s * 0.03f), s * 0.135f, ambient, dim)
            }
        }
    }
}

/** 닫힌 호박등 꽃봉오리: 골이 진 둥근 주황 봉오리 + 초록 꽃받침. */
private fun DrawScope.drawPumpkinBud(center: Offset, r: Float, ambient: Float, dim: Boolean) {
    val a = if (dim) 0.72f else 1f
    val pulse = 0.5f + 0.5f * sin(ambient * 1.8f)
    drawGlow(center, r * 1.7f, Color(0xFFFFA94D), 0.28f + 0.12f * pulse, dim)
    drawOval(
        brush = Brush.radialGradient(listOf(Color(0xFFFFC46B).copy(alpha = 0.96f * a), Color(0xFFF28A2E).copy(alpha = 0.94f * a), Color(0xFFC4521A).copy(alpha = 0.94f * a)), center = Offset(center.x - r * 0.25f, center.y - r * 0.30f), radius = r * 1.5f),
        topLeft = Offset(center.x - r * 0.95f, center.y - r * 0.78f),
        size = Size(r * 1.90f, r * 1.62f),
    )
    // 호박 골 3줄
    for (k in -1..1) {
        val rib = Path().apply {
            moveTo(center.x + k * r * 0.42f, center.y - r * 0.72f)
            quadraticBezierTo(center.x + k * r * 0.62f, center.y, center.x + k * r * 0.36f, center.y + r * 0.76f)
        }
        drawPath(rib, Color(0xFFB54410).copy(alpha = 0.40f * a), style = Stroke(width = r * 0.09f, cap = StrokeCap.Round))
    }
    drawOval(color = Color(0xFFFFE0A0).copy(alpha = 0.65f * a), topLeft = Offset(center.x - r * 0.95f, center.y - r * 0.78f), size = Size(r * 1.90f, r * 1.62f), style = Stroke(width = r * 0.08f))
    // 빛이 스며 나오는 결 (+ 모양 홈)
    drawCircle(Color(0xFFFFF3C4).copy(alpha = 0.75f * a), radius = r * 0.13f, center = Offset(center.x, center.y + r * 0.02f))
    // 초록 꽃받침 별
    drawPath(starPath(Offset(center.x, center.y - r * 0.72f), r * 0.52f, r * 0.20f, points = 5, rotationDeg = 18f), Color(0xFF4E8C3A).copy(alpha = a))
    drawCircle(Color(0xFFFFE7B0).copy(alpha = 0.8f * a), radius = r * 0.08f, center = Offset(center.x - r * 0.28f, center.y - r * 0.30f))
}

/** 개화한 호박등 꽃: 등불처럼 벌어진 주황 꽃잎 8장 + 안쪽에서 새어 나오는 황금빛. */
private fun DrawScope.drawPumpkinLanternBloom(center: Offset, radius: Float, ambient: Float, bloom: Float, dim: Boolean) {
    val a = if (dim) 0.72f else 1f
    val open = 0.6f + 0.4f * bloom
    val pulse = 0.5f + 0.5f * sin(ambient * 1.9f)
    drawGlow(center, radius * 2.0f, Color(0xFFFFA94D), 0.40f + 0.18f * pulse, dim)
    val petals = 8
    for (i in 0 until petals) {
        val ang = i * (360f / petals) + sin(ambient * 0.7f + i) * 2.5f
        rotate(degrees = ang, pivot = center) {
            val len = radius * (0.86f + 0.14f * open)
            val w = radius * 0.40f * (0.75f + 0.25f * open)
            val petal = Path().apply {
                moveTo(center.x, center.y - radius * 0.10f)
                cubicTo(center.x + w, center.y - len * 0.32f, center.x + w * 0.92f, center.y - len * 0.86f, center.x, center.y - len)
                cubicTo(center.x - w * 0.92f, center.y - len * 0.86f, center.x - w, center.y - len * 0.32f, center.x, center.y - radius * 0.10f)
                close()
            }
            drawPath(petal, brush = Brush.linearGradient(listOf(Color(0xFFFFC46B).copy(alpha = 0.97f * a), Color(0xFFFF922E).copy(alpha = 0.95f * a), Color(0xFFD85A16).copy(alpha = 0.92f * a)), start = center, end = Offset(center.x, center.y - len)))
            drawPath(petal, color = Color(0xFFFFE0A0).copy(alpha = 0.7f * a), style = Stroke(width = radius * 0.030f, join = StrokeJoin.Round))
            drawLine(Color(0xFFB54410).copy(alpha = 0.45f * a), Offset(center.x, center.y - radius * 0.16f), Offset(center.x, center.y - len * 0.84f), strokeWidth = radius * 0.028f, cap = StrokeCap.Round)
        }
    }
    // 가운데 호박등 불빛 (황금 심지 + 별 모양 빛구멍)
    drawCircle(brush = Brush.radialGradient(listOf(Color(0xFFFFFBE0).copy(alpha = 0.98f * a), Color(0xFFFFD24A).copy(alpha = 0.92f * a), Color(0xFFFF8A1E).copy(alpha = 0.85f * a)), center = center, radius = radius * 0.44f), radius = radius * 0.36f, center = center)
    drawPath(starPath(center, radius * 0.30f * open, radius * 0.14f, points = 6, rotationDeg = ambient * 10f + 15f), Color(0xFFFFF6D0).copy(alpha = 0.9f * a))
    drawCircle(Color(0xFFFFB347).copy(alpha = 0.95f * a), radius = radius * 0.08f, center = center)
}

// ---------------------------------------------------------------------------
// 식물 12 — 황금 국화 (goldchrys, 에픽) — 가을 온실 (Phase 5)
// ---------------------------------------------------------------------------
private fun DrawScope.drawGoldChrysanthemum(cx: Float, soilY: Float, size: Float, stage: Int, ambient: Float, bloom: Float, dim: Boolean) {
    val s = size
    when (stage) {
        0 -> {
            drawGlow(Offset(cx, soilY - s * 0.03f), s * 0.14f, Color(0xFFFFD24A), 0.38f + 0.16f * sin(ambient * 2.6f), dim)
            // 황금빛 물방울 씨앗
            val p = Path().apply {
                moveTo(cx, soilY - s * 0.095f)
                cubicTo(cx + s * 0.040f, soilY - s * 0.055f, cx + s * 0.034f, soilY - s * 0.012f, cx, soilY - s * 0.008f)
                cubicTo(cx - s * 0.034f, soilY - s * 0.012f, cx - s * 0.040f, soilY - s * 0.055f, cx, soilY - s * 0.095f)
                close()
            }
            drawPath(p, brush = Brush.linearGradient(listOf(Color(0xFFFFF6CC), Color(0xFFFFD24A), Color(0xFFD98A16)), start = Offset(cx - s * 0.04f, soilY - s * 0.09f), end = Offset(cx + s * 0.04f, soilY - s * 0.01f)))
            drawPath(p, color = Color(0xFFFFF3B0).copy(alpha = 0.75f), style = Stroke(width = s * 0.008f))
            drawCircle(Color.White.copy(alpha = 0.75f), radius = s * 0.011f, center = Offset(cx - s * 0.014f, soilY - s * 0.06f))
        }
        1 -> {
            // 어린 국화 싹: 줄기 + 깊게 갈라진 잎 두 장
            drawLine(Color(0xFF4E8C3A), Offset(cx, soilY), Offset(cx, soilY - s * 0.13f), strokeWidth = s * 0.022f, cap = StrokeCap.Round)
            drawChrysLeaf(Offset(cx, soilY - s * 0.06f), Offset(cx - s * 0.15f, soilY - s * 0.15f), s * 0.070f, dim)
            drawChrysLeaf(Offset(cx, soilY - s * 0.095f), Offset(cx + s * 0.15f, soilY - s * 0.19f), s * 0.070f, dim)
            drawCircle(Color(0xFFFFE08A).copy(alpha = 0.85f), radius = s * 0.017f, center = Offset(cx, soilY - s * 0.145f))
        }
        else -> {
            val full = stage >= Garden.MAX_STAGE
            val stemH = s * (if (full) 0.36f else 0.28f)
            val top = Offset(cx + sin(ambient * 1.0f) * s * 0.010f, soilY - stemH)
            if (full) drawGlow(Offset(cx, soilY - s * 0.34f), s * 0.56f, Color(0xFFFFD24A), 0.40f + 0.16f * sin(ambient * 1.8f), dim)
            // 곧게 뻗은 줄기
            val stem = Path().apply {
                moveTo(cx, soilY)
                cubicTo(cx - s * 0.020f, soilY - stemH * 0.45f, cx - s * 0.015f, soilY - stemH * 0.75f, top.x, top.y)
            }
            drawPath(stem, Color(0xFF4E8C3A), style = Stroke(width = s * 0.024f, cap = StrokeCap.Round))
            drawPath(stem, Color(0xFFB9E07A).copy(alpha = 0.45f), style = Stroke(width = s * 0.007f, cap = StrokeCap.Round))
            // 줄기를 따라 달린 국화 잎 4장
            drawChrysLeaf(Offset(cx - s * 0.01f, soilY - stemH * 0.26f), Offset(cx - s * 0.20f, soilY - stemH * 0.40f), s * 0.085f, dim)
            drawChrysLeaf(Offset(cx + s * 0.01f, soilY - stemH * 0.40f), Offset(cx + s * 0.19f, soilY - stemH * 0.53f), s * 0.082f, dim)
            drawChrysLeaf(Offset(cx - s * 0.01f, soilY - stemH * 0.56f), Offset(cx - s * 0.16f, soilY - stemH * 0.68f), s * 0.072f, dim)
            drawChrysLeaf(Offset(cx + s * 0.01f, soilY - stemH * 0.70f), Offset(cx + s * 0.14f, soilY - stemH * 0.80f), s * 0.064f, dim)
            if (full) {
                val flowerC = Offset(top.x, top.y - s * 0.075f)
                // 곁 황금 봉오리 두 개
                for (k in 0 until 2) {
                    val side = if (k == 0) -1f else 1f
                    val bx = top.x + side * s * 0.19f + sin(ambient * 1.3f + k) * s * 0.010f
                    val by = top.y + s * 0.045f
                    val sideStem = Path().apply {
                        moveTo(top.x, top.y + s * 0.02f)
                        quadraticBezierTo(top.x + side * s * 0.11f, top.y - s * 0.01f, bx, by)
                    }
                    drawPath(sideStem, Color(0xFF4E8C3A), style = Stroke(width = s * 0.012f, cap = StrokeCap.Round))
                    drawChrysBud(Offset(bx, by), s * 0.060f, ambient + k, dim)
                }
                drawChrysBloom(flowerC, s * 0.215f, ambient, bloom, dim)
                // 황금 꽃가루·반짝임
                for (i in 0 until 10) {
                    val a = i * 0.70f + ambient * 0.35f
                    val px = cx + cos(a) * s * (0.22f + 0.06f * (i % 3))
                    val py = soilY - s * 0.36f + sin(a * 1.3f) * s * 0.17f
                    val tw = 0.5f + 0.5f * sin(ambient * 3.1f + i * 1.4f)
                    drawPath(starPath(Offset(px, py), s * 0.022f * (0.7f + 0.5f * tw), s * 0.006f, points = 4, rotationDeg = 0f), Color(0xFFFFF3B0).copy(alpha = 0.9f * tw))
                }
            } else {
                // 봉오리 단계: 초록 꽃받침에 싸인 황금빛 둥근 봉오리
                drawChrysBud(Offset(top.x, top.y - s * 0.03f), s * 0.115f, ambient, dim)
            }
        }
    }
}

/** 국화의 깊게 갈라진 잎 한 장(두 갈래 잎으로 표현). */
private fun DrawScope.drawChrysLeaf(base: Offset, tip: Offset, width: Float, dim: Boolean) {
    drawLeaf(base, tip, width, Color(0xFF4E8C3A), Color(0xFF9FD45A), dim)
    val dx = tip.x - base.x
    val dy = tip.y - base.y
    val mid = Offset(base.x + dx * 0.58f, base.y + dy * 0.58f)
    drawLeaf(mid, Offset(mid.x + dx * 0.42f, mid.y + dy * 0.42f + width * 0.9f), width * 0.55f, Color(0xFF4E8C3A), Color(0xFFC9E88A), dim)
    drawLeaf(mid, Offset(mid.x + dx * 0.34f, mid.y + dy * 0.34f - width * 0.9f), width * 0.50f, Color(0xFF4E8C3A), Color(0xFFD9F09A), dim)
}

/** 닫힌 황금 국화 봉오리: 둥근 황금빛 봉오리 + 초록 꽃받침. */
private fun DrawScope.drawChrysBud(center: Offset, r: Float, ambient: Float, dim: Boolean) {
    val a = if (dim) 0.72f else 1f
    val pulse = 0.5f + 0.5f * sin(ambient * 1.8f)
    drawGlow(center, r * 1.7f, Color(0xFFFFD24A), 0.28f + 0.12f * pulse, dim)
    drawCircle(brush = Brush.radialGradient(listOf(Color(0xFFFFF6CC).copy(alpha = 0.96f * a), Color(0xFFFFD24A).copy(alpha = 0.94f * a), Color(0xFFD18A1A).copy(alpha = 0.94f * a)), center = Offset(center.x - r * 0.25f, center.y - r * 0.30f), radius = r * 1.5f), radius = r * 0.85f, center = center)
    // 겹겹이 감긴 꽃잎 결
    for (k in 0 until 3) {
        val rr = r * (0.78f - 0.18f * k)
        drawArc(color = Color(0xFFC47A12).copy(alpha = 0.45f * a), startAngle = 200f + k * 40f, sweepAngle = 220f, useCenter = false, topLeft = Offset(center.x - rr, center.y - rr), size = Size(rr * 2f, rr * 2f), style = Stroke(width = r * 0.09f, cap = StrokeCap.Round))
    }
    // 초록 꽃받침
    for (i in 0 until 5) {
        val ang = -90f + (i - 2) * 44f
        val rad = Math.toRadians(ang.toDouble()).toFloat()
        val tip = Offset(center.x + cos(rad) * r * 1.25f, center.y + sin(rad) * r * 1.25f + r * 0.25f)
        drawLeaf(Offset(center.x, center.y + r * 0.55f), tip, r * 0.24f, Color(0xFF4E8C3A), Color(0xFF9FD45A), dim)
    }
    drawCircle(Color(0xFFFFF3C4).copy(alpha = 0.8f * a), radius = r * 0.09f, center = Offset(center.x - r * 0.26f, center.y - r * 0.26f))
}

/** 개화한 황금 국화: 세 겹으로 겹겹이 터진 황금 꽃잎 + 불꽃 같은 꽃술. */
private fun DrawScope.drawChrysBloom(center: Offset, radius: Float, ambient: Float, bloom: Float, dim: Boolean) {
    val a = if (dim) 0.72f else 1f
    val open = 0.55f + 0.45f * bloom
    val pulse = 0.5f + 0.5f * sin(ambient * 1.8f)
    drawGlow(center, radius * 1.9f, Color(0xFFFFD24A), 0.40f + 0.18f * pulse, dim)
    drawChrysPetalRing(center, radius, 18, 1.00f * open, 0.115f, Color(0xFFFFE27A), Color(0xFFE89A1E), ambient, a, 0)
    drawChrysPetalRing(center, radius * 0.78f, 14, 0.86f * open, 0.115f, Color(0xFFFFF0A0), Color(0xFFF2AE2E), ambient, a, 1)
    drawChrysPetalRing(center, radius * 0.56f, 10, 0.70f * open, 0.110f, Color(0xFFFFFAD0), Color(0xFFF7C24A), ambient, a, 2)
    // 꽃 중심: 빛나는 황금 심지 + 불꽃 수술
    drawCircle(brush = Brush.radialGradient(listOf(Color(0xFFFFFBEA).copy(alpha = 0.98f * a), Color(0xFFFFD24A).copy(alpha = 0.95f * a), Color(0xFFE08A16).copy(alpha = 0.9f * a)), center = center, radius = radius * 0.30f), radius = radius * 0.24f, center = center)
    for (i in 0 until 8) {
        val ang = i * 0.785f + ambient * 0.15f
        val tx = center.x + cos(ang) * radius * 0.34f
        val ty = center.y + sin(ang) * radius * 0.34f
        drawLine(Color(0xFFFFF6CC).copy(alpha = 0.9f * a), center, Offset(tx, ty), strokeWidth = radius * 0.024f, cap = StrokeCap.Round)
        drawCircle(Color(0xFFFFFBE0).copy(alpha = 0.95f * a), radius = radius * 0.040f, center = Offset(tx, ty))
    }
    // 꽃잎 사이로 퍼지는 황금빛 광선
    for (i in 0 until 6) {
        val ang = i * 1.047f + ambient * 0.3f
        val r0 = radius * 1.05f
        val r1 = radius * (1.30f + 0.10f * pulse)
        drawLine(Color(0xFFFFE98A).copy(alpha = 0.35f * a), Offset(center.x + cos(ang) * r0, center.y + sin(ang) * r0), Offset(center.x + cos(ang) * r1, center.y + sin(ang) * r1), strokeWidth = radius * 0.035f, cap = StrokeCap.Round)
    }
}

/** 국화 꽃잎 한 겹: 얇고 긴 꽃잎 [count]장을 원형으로 배치. */
private fun DrawScope.drawChrysPetalRing(center: Offset, radius: Float, count: Int, len: Float, widthFrac: Float, colA: Color, colB: Color, ambient: Float, a: Float, ringIndex: Int) {
    for (i in 0 until count) {
        val ang = i * (360f / count) + ringIndex * (180f / count) + sin(ambient * 0.8f + i + ringIndex) * 2.2f
        rotate(degrees = ang, pivot = center) {
            val w = radius * widthFrac
            val petal = Path().apply {
                moveTo(center.x, center.y - radius * 0.10f)
                cubicTo(center.x + w, center.y - len * 0.36f, center.x + w * 0.70f, center.y - len * 0.88f, center.x, center.y - len)
                cubicTo(center.x - w * 0.70f, center.y - len * 0.88f, center.x - w, center.y - len * 0.36f, center.x, center.y - radius * 0.10f)
                close()
            }
            drawPath(petal, brush = Brush.linearGradient(listOf(colA.copy(alpha = 0.97f * a), colB.copy(alpha = 0.94f * a)), start = center, end = Offset(center.x, center.y - len)))
            drawPath(petal, color = Color(0xFFC47A12).copy(alpha = 0.55f * a), style = Stroke(width = radius * 0.018f, join = StrokeJoin.Round))
            drawLine(Color(0xFFFFFBE0).copy(alpha = 0.55f * a), Offset(center.x, center.y - radius * 0.20f), Offset(center.x, center.y - len * 0.82f), strokeWidth = radius * 0.020f, cap = StrokeCap.Round)
        }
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
