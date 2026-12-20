package com.glassterra.app.ui

import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassterra.app.R
import com.glassterra.app.meta.DecoSlotDef
import com.glassterra.app.meta.Garden
import com.glassterra.app.meta.GreenhouseDef
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * GLASS TERRA v2.10 5장 온실 복원·꾸미기(장식 스냅 슬롯) — Phase 7 · v10 일러스트 에셋화.
 *
 * v2.10 1쪽 비주얼 콘셉트 보드의 **화사하고 맑은 보태니컬 유리 온실** 감성에 맞춰
 * 장식 4종(벤치·분수·랜턴·아치)을 `images` 로 그린 고퀄리티 보태니컬 일러스트
 * (`res/drawable-nodpi/deco_{slot}.webp`, 흰 배경 제거·투명 알파 컷아웃, `tools/deco_cutout.py`)로
 * 교체해 온실 배경 위에 그린다. 기본/유리/오크 스타일은 색조·광택 틴트와 빛무리로 차별화한다.
 * 인물·미소녀 없음. 장식은 순수 시각 요소이며 퍼즐 점수·밸런스에 영향을 주지 않는다.
 */

// ---------------------------------------------------------------------------
// 밝고 화사한 장식 팔레트 (v2.10 콘셉트 보드)
// ---------------------------------------------------------------------------
private object Deco {
    val Ink = Color(0xFF174D46)
    val InkSoft = Color(0xFF56847A)
    val White = Color(0xFFFFFDF6)
    val Ivory = Color(0xFFFFF6E2)
    val Cream = Color(0xFFFFEBC8)
    val MintPale = Color(0xFFE4F7EE)
    val Mint = Color(0xFFA6E0C8)
    val MintDeep = Color(0xFF67BC9F)
    val AquaPale = Color(0xFFE0F7FF)
    val Aqua = Color(0xFFA9E4F7)
    val AquaDeep = Color(0xFF62C0DD)
    val Gold = Color(0xFFF2C66D)
    val GoldDeep = Color(0xFFC9963C)
    val Blossom = Color(0xFFFFE2EB)
    val BlossomDeep = Color(0xFFFF9FBB)
    val Leaf = Color(0xFF86CCA0)
    val LeafDeep = Color(0xFF4F9E76)
    val OakHi = Color(0xFFE6B987)
    val Oak = Color(0xFFBC8452)
    val OakDeep = Color(0xFF7E502E)
    val Shadow = Color(0x300B2B2B)
}

/** 장식 스냅 슬롯의 장면 안 기준 위치(0~1, 장식 중심). */
fun decoSlotAnchor(slotId: String): Offset = when (slotId) {
    Garden.DECO_BENCH -> Offset(0.17f, 0.565f)
    Garden.DECO_FOUNTAIN -> Offset(0.80f, 0.545f)
    Garden.DECO_LANTERN -> Offset(0.86f, 0.27f)
    else -> Offset(0.50f, 0.33f)
}

/** 슬롯별 짧은 이름(장면 위 스냅 표시용). */
private fun decoShortName(slotId: String): String = when (slotId) {
    Garden.DECO_BENCH -> "벤치 자리"
    Garden.DECO_FOUNTAIN -> "분수 자리"
    Garden.DECO_LANTERN -> "랜턴 자리"
    else -> "아치 자리"
}

/** 슬롯별 장면 마커 사각형(중심 기준 반폭·반높이, 단위 s). */
private fun decoMarkerHalf(slotId: String): Pair<Float, Float> = when (slotId) {
    Garden.DECO_BENCH -> 2.05f to 1.35f
    Garden.DECO_FOUNTAIN -> 1.65f to 1.45f
    Garden.DECO_LANTERN -> 0.95f to 1.75f
    else -> 2.95f to 2.72f
}

/** 슬롯별 장면 라벨 위치(중심 기준 오프셋, 단위 s). */
private fun decoLabelOffset(slotId: String): Offset = when (slotId) {
    Garden.DECO_BENCH -> Offset(0f, -1.62f)
    Garden.DECO_FOUNTAIN -> Offset(0f, 1.72f)
    Garden.DECO_LANTERN -> Offset(0f, -1.98f)
    else -> Offset(0f, 2.98f)
}

/**
 * 온실 장면 Canvas 위에 장식 스냅 슬롯 4곳의 장식을 그린다.
 *
 * @param restoreStep 이 온실의 복원 단계(0~4). 슬롯은 unlockStep 1~4에 하나씩 해금된다.
 * @param enabled 슬롯 id → 배치 여부
 * @param styles 슬롯 id → 스타일 id(기본/유리/오크)
 * @param showSlots 꾸미기 시트가 열려 있을 때 슬롯 테두리·이름표를 표시한다.
 * @param flashSlot 방금 바꾼 슬롯(반짝임 연출), 없으면 null.
 * @param flashProgress 반짝임 진행 0~1.
 * @param images 슬롯 id → 장식 일러스트 비트맵([rememberDecoBitmaps]).
 */
fun DrawScope.drawGreenhouseDecor(
    restoreStep: Int,
    enabled: Map<String, Boolean>,
    styles: Map<String, String>,
    showSlots: Boolean,
    flashSlot: String?,
    flashProgress: Float,
    t: Float,
    themeTint: Color,
    images: Map<String, ImageBitmap> = emptyMap(),
) {
    val s = min(size.width * 0.098f, size.height * 0.088f)
    if (s <= 0f) return
    for (slot in Garden.DECO_SLOTS) {
        val unlocked = Garden.isDecoSlotUnlocked(slot, restoreStep)
        val on = unlocked && (enabled[slot.id] ?: unlocked)
        val anchor01 = decoSlotAnchor(slot.id)
        val center = Offset(size.width * anchor01.x, size.height * anchor01.y)
        if (on) {
            val styleId = Garden.decoStyle(slot, styles[slot.id]).id
            drawDecoSingle(slot.id, center, s, styleId, t, themeTint, images[slot.id])
        }
    }
    if (showSlots) {
        for (slot in Garden.DECO_SLOTS) {
            val unlocked = Garden.isDecoSlotUnlocked(slot, restoreStep)
            val anchor01 = decoSlotAnchor(slot.id)
            val center = Offset(size.width * anchor01.x, size.height * anchor01.y)
            val (hx, hy) = decoMarkerHalf(slot.id)
            val rectTopLeft = Offset(center.x - hx * s, center.y - hy * s)
            val rectSize = Size(hx * 2f * s, hy * 2f * s)
            val corner = CornerRadius(s * 0.42f)
            val dash = PathEffect.dashPathEffect(floatArrayOf(9f * density, 7f * density), phase = (t * 14f) % 32f)
            val ringColor = when {
                !unlocked -> Color.White.copy(alpha = 0.55f)
                enabled[slot.id] == true -> Deco.Gold.copy(alpha = 0.95f)
                else -> Color.White.copy(alpha = 0.9f)
            }
            drawRoundRect(
                color = Color.White.copy(alpha = 0.10f),
                topLeft = rectTopLeft,
                size = rectSize,
                cornerRadius = corner,
            )
            drawRoundRect(
                color = ringColor,
                topLeft = rectTopLeft,
                size = rectSize,
                cornerRadius = corner,
                style = Stroke(width = 2.2f * density, pathEffect = dash),
            )
            // 이름표 알약
            val labelPos = Offset(center.x + decoLabelOffset(slot.id).x * s, center.y + decoLabelOffset(slot.id).y * s)
            val label = when {
                !unlocked -> "${decoShortName(slot.id)} · 복원 ${slot.unlockStep}단계"
                enabled[slot.id] == true -> decoShortName(slot.id)
                else -> "${decoShortName(slot.id)} · 숨김"
            }
            val textSizePx = 10.5f * density
            val padX = 8f * density
            val pillW = label.length * textSizePx * 0.92f + padX * 2f
            val pillH = 20f * density
            drawRoundRect(
                color = Color(0xF7FFFDF6).copy(alpha = if (unlocked) 0.95f else 0.78f),
                topLeft = Offset(labelPos.x - pillW / 2f, labelPos.y - pillH / 2f),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillH / 2f),
            )
            drawRoundRect(
                color = (if (unlocked) Deco.MintDeep else Color(0xFF9FAEA9)).copy(alpha = 0.9f),
                topLeft = Offset(labelPos.x - pillW / 2f, labelPos.y - pillH / 2f),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillH / 2f),
                style = Stroke(width = 1.1f * density),
            )
            val paint = Paint().apply {
                color = android.graphics.Color.argb(255, 23, 77, 70)
                textSize = textSizePx
                isAntiAlias = true
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            drawContext.canvas.nativeCanvas.drawText(
                label,
                labelPos.x,
                labelPos.y + textSizePx * 0.36f,
                paint,
            )
        }
    }
    // 방금 바꾼 장식 반짝임(4각 별가루가 퍼진다)
    if (flashSlot != null && flashProgress in 0f..1f) {
        val anchor01 = decoSlotAnchor(flashSlot)
        val c = Offset(size.width * anchor01.x, size.height * anchor01.y)
        val p = flashProgress
        val fade = (1f - p).coerceIn(0f, 1f)
        for (i in 0 until 14) {
            val ang = i * 0.4488f * 7f + 0.3f
            val dist = s * (0.35f + 2.1f * p) * (0.65f + 0.35f * ((i % 4) / 3f))
            val px = c.x + cos(ang) * dist
            val py = c.y + sin(ang) * dist * 0.85f - s * 0.35f * p
            val tw = 0.6f + 0.4f * sin(t * 8f + i * 1.4f)
            drawPath(
                starPath(Offset(px, py), (6.5f + (i % 3) * 2.5f) * density * (0.6f + 0.6f * tw), 2.0f * density, points = 4, rotationDeg = t * 40f + i * 15f),
                Color.White.copy(alpha = fade * 0.95f),
            )
            drawCircle(
                color = Deco.Gold.copy(alpha = fade * 0.55f),
                radius = 3.2f * density * (0.5f + tw),
                center = Offset(px, py),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 장식 일러스트 에셋 (res/drawable-nodpi/deco_{slot}.webp · 투명 알파 컷아웃)
// ---------------------------------------------------------------------------

/** 슬롯 id → 보태니컬 장식 일러스트 리소스(`res/drawable-nodpi/deco_{slot}.webp`). */
fun decoIllustrationRes(slotId: String): Int = when (slotId) {
    Garden.DECO_BENCH -> R.drawable.deco_bench
    Garden.DECO_FOUNTAIN -> R.drawable.deco_fountain
    Garden.DECO_LANTERN -> R.drawable.deco_lantern
    else -> R.drawable.deco_arch
}

/**
 * 장식 4종 일러스트 비트맵을 리소스에서 한 번만 디코딩해 둔다(Canvas DrawScope 용).
 * `tools/deco_cutout.py` 로 흰 배경을 지운 RGBA WebP 라 Canvas 위에 투명하게 얹힌다.
 */
@Composable
fun rememberDecoBitmaps(): Map<String, ImageBitmap> {
    val context = LocalContext.current
    return remember {
        buildMap {
            for (slot in Garden.DECO_SLOTS) {
                BitmapFactory.decodeResource(context.resources, decoIllustrationRes(slot.id))
                    ?.asImageBitmap()
                    ?.let { put(slot.id, it) }
            }
        }
    }
}

/** 슬롯별 장면 안 그리기 상자(중심 기준 반폭·반높이, 단위 s)와 중심 오프셋(아래 +, 위 -). */
private data class DecoBox(val halfW: Float, val halfH: Float, val dx: Float, val dy: Float)

private fun decoDrawBox(slotId: String): DecoBox = when (slotId) {
    Garden.DECO_BENCH -> DecoBox(1.72f, 1.08f, 0f, -0.04f)
    Garden.DECO_FOUNTAIN -> DecoBox(1.34f, 0.98f, 0f, 0.02f)
    Garden.DECO_LANTERN -> DecoBox(0.68f, 1.38f, 0.09f, -0.02f)
    else -> DecoBox(2.80f, 2.50f, 0f, -0.50f)
}

// 스타일별 색조·광택 틴트(프레임마다 새로 만들지 않도록 lazy 로 한 번만 계산)
private val decoFilterDefault: ColorFilter by lazy {
    ColorFilter.colorMatrix(
        ColorMatrix().apply {
            setToSaturation(1.02f)
            for (c in 0..2) {
                set(0, c, get(0, c) * 1.02f)
                set(2, c, get(2, c) * 0.97f)
            }
        },
    )
}

private val decoFilterGlass: ColorFilter by lazy {
    ColorFilter.colorMatrix(
        ColorMatrix().apply {
            // 맑고 시원한 유리·수정 톤: 약간 낮춘 채도 + 청록빛을 올리고 붉은 기를 낮춘다
            setToSaturation(0.92f)
            for (c in 0..2) {
                set(0, c, get(0, c) * 0.86f)
                set(1, c, get(1, c) * 0.98f)
                set(2, c, get(2, c) * 1.08f)
            }
        },
    )
}

private val decoFilterOak: ColorFilter by lazy {
    ColorFilter.colorMatrix(
        ColorMatrix().apply {
            // 따뜻한 오크·황금빛 틴트: 채도를 살짝 올리고 푸른 기를 낮춘다
            setToSaturation(1.08f)
            for (c in 0..2) {
                set(0, c, get(0, c) * 1.09f)
                set(1, c, get(1, c) * 0.96f)
                set(2, c, get(2, c) * 0.80f)
            }
        },
    )
}

private fun decoStyleFilter(styleId: String): ColorFilter = when (styleId) {
    Garden.DECO_STYLE_GLASS -> decoFilterGlass
    Garden.DECO_STYLE_OAK -> decoFilterOak
    else -> decoFilterDefault
}

/** 장식 일러스트를 [box] 안에 비율을 유지하며 그린다(스타일 틴트 적용). */
private fun DrawScope.drawDecoImage(
    image: ImageBitmap,
    center: Offset,
    box: DecoBox,
    s: Float,
    styleId: String,
    alpha: Float = 1f,
) {
    val boxW = box.halfW * 2f * s
    val boxH = box.halfH * 2f * s
    val scale = min(boxW / image.width, boxH / image.height)
    val dw = (image.width * scale).toInt().coerceAtLeast(1)
    val dh = (image.height * scale).toInt().coerceAtLeast(1)
    val left = center.x + box.dx * s - dw / 2f
    val top = center.y + box.dy * s - dh / 2f
    drawImage(
        image = image,
        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
        dstSize = IntSize(dw, dh),
        alpha = alpha,
        colorFilter = decoStyleFilter(styleId),
        filterQuality = FilterQuality.High,
    )
}

/** 장식 하나를 [center] 중심·[s] 단위 크기로 그린다(장면·미리보기 공용). */
fun DrawScope.drawDecoSingle(
    slotId: String,
    center: Offset,
    s: Float,
    styleId: String,
    t: Float,
    themeTint: Color,
    image: ImageBitmap? = null,
) {
    val box = decoDrawBox(slotId)
    val boxCenter = Offset(center.x + box.dx * s, center.y + box.dy * s)
    val auraCol = when (styleId) {
        Garden.DECO_STYLE_GLASS -> Color(0xFFB8ECFF)
        Garden.DECO_STYLE_OAK -> Color(0xFFFFD48A)
        else -> themeTint
    }
    val pulse = 0.86f + 0.14f * sin(t * 1.5f + slotId.length * 0.7f)
    val auraR = maxOf(box.halfW, box.halfH) * s * 1.5f
    // 뒤편 빛무리 — 스타일 색조로 온실 배경과 자연스럽게 어우러지게 한다
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(auraCol.copy(alpha = 0.26f * pulse), auraCol.copy(alpha = 0.08f), Color.Transparent),
            center = boxCenter,
            radius = auraR,
        ),
        radius = auraR,
        center = boxCenter,
    )
    // 바닥 그림자 — 장식이 온실 바닥에 자연스럽게 놓인 느낌
    val footY = center.y + (box.dy + box.halfH * 0.80f) * s
    drawOval(
        color = Deco.Shadow.copy(alpha = 0.22f),
        topLeft = Offset(boxCenter.x - box.halfW * s * 0.70f, footY - box.halfH * s * 0.11f),
        size = Size(box.halfW * s * 1.40f, box.halfH * s * 0.22f),
    )
    if (image != null) {
        drawDecoImage(image, center, box, s, styleId)
        drawDecoStyleFx(boxCenter, box, s, styleId, t, pulse, auraR)
    } else {
        // 에셋을 못 읽은 경우 아주 옅은 유리 표식으로 대체
        drawPath(hexPath(boxCenter, s * 0.62f), color = Color.White.copy(alpha = 0.22f), style = Stroke(width = 2f * density))
    }
    // 슬롯별 작은 살아 있는 연출 (물보라·등불 빛·꽃잎·반짝임)
    when (slotId) {
        Garden.DECO_FOUNTAIN -> drawFountainSpray(boxCenter, s, styleId, t)
        Garden.DECO_LANTERN -> drawLanternGlow(boxCenter, s, styleId, t)
        Garden.DECO_ARCH -> drawArchPetals(boxCenter, s, styleId, t)
        else -> drawBenchTwinkles(boxCenter, s, styleId, t)
    }
}

/** 스타일 차별화 연출 — 유리=사선 유리 광택, 오크=따뜻한 황금 림. */
private fun DrawScope.drawDecoStyleFx(
    boxCenter: Offset,
    box: DecoBox,
    s: Float,
    styleId: String,
    t: Float,
    pulse: Float,
    auraR: Float,
) {
    when (styleId) {
        Garden.DECO_STYLE_GLASS -> {
            // 사선 유리 광택 스트리크가 천천히 흐른다
            val sheenA = 0.16f + 0.08f * sin(t * 1.2f + 0.8f)
            rotate(degrees = -24f, pivot = boxCenter) {
                drawOval(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = sheenA),
                            Color(0xFFDFF8FF).copy(alpha = sheenA * 0.85f),
                            Color.Transparent,
                        ),
                    ),
                    topLeft = Offset(boxCenter.x - box.halfW * s * 0.92f, boxCenter.y - box.halfH * s * 0.84f),
                    size = Size(box.halfW * s * 1.84f, box.halfH * s * 0.42f),
                )
            }
            // 맑은 유리 테두리 반짝임
            val tw = 0.5f + 0.5f * sin(t * 2.0f + 1.1f)
            drawPath(
                starPath(Offset(boxCenter.x + box.halfW * s * 0.62f, boxCenter.y - box.halfH * s * 0.56f), (0.14f + 0.08f * tw) * s, 0.045f * s, points = 4),
                Color(0xFFE8FBFF).copy(alpha = 0.55f + 0.4f * tw),
            )
        }
        Garden.DECO_STYLE_OAK -> {
            // 따뜻한 황금빛 림 글로우
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFD98A).copy(alpha = 0.15f * pulse), Color.Transparent),
                    center = boxCenter,
                    radius = auraR * 0.84f,
                ),
                radius = auraR * 0.84f,
                center = boxCenter,
            )
            val tw = 0.5f + 0.5f * sin(t * 1.8f + 0.6f)
            drawPath(
                starPath(Offset(boxCenter.x - box.halfW * s * 0.58f, boxCenter.y - box.halfH * s * 0.50f), (0.12f + 0.07f * tw) * s, 0.04f * s, points = 4),
                Color(0xFFFFEFC4).copy(alpha = 0.5f + 0.4f * tw),
            )
        }
        else -> Unit
    }
}

/** 분수: 솟구쳤다 떨어지는 물방울 + 반짝임. */
private fun DrawScope.drawFountainSpray(c: Offset, s: Float, styleId: String, t: Float) {
    val col = when (styleId) {
        Garden.DECO_STYLE_GLASS -> Color(0xFFD8F4FF)
        Garden.DECO_STYLE_OAK -> Color(0xFFFFEAC0)
        else -> Color(0xFFE6F8FF)
    }
    for (k in 0 until 6) {
        val ph = ((t * 0.55f + k * 0.17f) % 1f)
        val dir = if (k % 2 == 0) 1f else -1f
        val px = c.x + sin(k * 1.7f) * 0.52f * s + dir * (0.10f + 0.44f * ph) * s
        val py = c.y - 0.34f * s - (0.36f * ph - 0.72f * ph * ph) * s
        val a = sin(ph * Math.PI.toFloat()).coerceIn(0f, 1f)
        drawCircle(col.copy(alpha = 0.78f * a), radius = (0.035f + 0.018f * (k % 3)) * s * (0.7f + 0.4f * a), center = Offset(px, py))
        drawCircle(Color.White.copy(alpha = 0.85f * a), radius = (0.015f + 0.007f * (k % 2)) * s, center = Offset(px - 0.008f * s, py - 0.01f * s))
    }
    val tw = 0.5f + 0.5f * sin(t * 1.9f + 0.4f)
    drawPath(starPath(Offset(c.x + 0.88f * s, c.y - 0.62f * s), (0.13f + 0.08f * tw) * s, 0.045f * s, points = 4), Color.White.copy(alpha = 0.55f + 0.4f * tw))
    drawPath(starPath(Offset(c.x - 0.94f * s, c.y + 0.26f * s), (0.10f + 0.06f * (1f - tw)) * s, 0.035f * s, points = 4), Color.White.copy(alpha = 0.4f + 0.4f * (1f - tw)))
}

/** 랜턴: 등불 자리에 깜빡이는 빛무리(Plus 가산광) + 별가루. */
private fun DrawScope.drawLanternGlow(c: Offset, s: Float, styleId: String, t: Float) {
    val glow = when (styleId) {
        Garden.DECO_STYLE_GLASS -> Color(0xFFBFEFFF)
        Garden.DECO_STYLE_OAK -> Color(0xFFFFCB7A)
        else -> Color(0xFFFFE7A6)
    }
    // 박스 좌표계에서 등불 중심(랜턴 일러스트의 등불 위치)
    val lamp = Offset(c.x + 0.21f * s, c.y - 0.84f * s)
    val blink = 0.84f + 0.16f * sin(t * 1.9f + 0.3f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glow.copy(alpha = 0.42f * blink), glow.copy(alpha = 0.14f * blink), Color.Transparent),
            center = lamp,
            radius = 0.70f * s,
        ),
        radius = 0.70f * s,
        center = lamp,
        blendMode = BlendMode.Plus,
    )
    val tw1 = 0.5f + 0.5f * sin(t * 2.1f)
    val tw2 = 0.5f + 0.5f * sin(t * 1.7f + 1.8f)
    drawPath(starPath(Offset(lamp.x + 0.50f * s, lamp.y - 0.30f * s), (0.12f + 0.08f * tw1) * s, 0.038f * s, points = 4), Color.White.copy(alpha = 0.5f + 0.45f * tw1))
    drawPath(starPath(Offset(c.x - 0.22f * s, c.y + 0.52f * s), (0.09f + 0.06f * tw2) * s, 0.03f * s, points = 4), Color.White.copy(alpha = 0.4f + 0.45f * tw2))
    drawCircle(glow.copy(alpha = 0.55f * tw1), radius = 0.04f * s, center = Offset(lamp.x - 0.36f * s, lamp.y + 0.42f * s))
}

/** 아치: 아치 문 안으로 흩날리는 꽃잎 + 반짝임. */
private fun DrawScope.drawArchPetals(c: Offset, s: Float, styleId: String, t: Float) {
    val petalCol = when (styleId) {
        Garden.DECO_STYLE_GLASS -> Color(0xFFDFF6FF)
        Garden.DECO_STYLE_OAK -> Color(0xFFFFC49A)
        else -> Color(0xFFFFC8D8)
    }
    for (i in 0 until 7) {
        val ph = ((t * (0.06f + 0.014f * (i % 3)) + i * 0.23f) % 1f)
        val px = c.x + sin(i * 2.1f + t * 0.45f) * (0.35f + 1.15f * ((i * 3) % 4) / 4f) * s
        val py = c.y - 0.55f * s + ph * 1.9f * s
        val a = sin(ph * Math.PI.toFloat()).coerceIn(0f, 1f) * 0.78f
        rotate(degrees = t * 28f * (if (i % 2 == 0) 1f else -1f) + i * 40f, pivot = Offset(px, py)) {
            drawOval(petalCol.copy(alpha = a), topLeft = Offset(px - 0.085f * s, py - 0.035f * s), size = Size(0.17f * s, 0.07f * s))
            drawOval(Color.White.copy(alpha = a * 0.8f), topLeft = Offset(px - 0.045f * s, py - 0.016f * s), size = Size(0.09f * s, 0.032f * s))
        }
    }
    val tw = 0.5f + 0.5f * sin(t * 1.8f + 0.6f)
    drawPath(starPath(Offset(c.x - 1.35f * s, c.y - 1.10f * s), (0.14f + 0.08f * tw) * s, 0.045f * s, points = 4), Color.White.copy(alpha = 0.45f + 0.45f * tw))
    drawPath(starPath(Offset(c.x + 1.46f * s, c.y - 0.62f * s), (0.11f + 0.06f * (1f - tw)) * s, 0.035f * s, points = 4), Color.White.copy(alpha = 0.4f + 0.4f * (1f - tw)))
}

/** 벤치: 등받이·쿠션 가장자리에 작은 반짝임. */
private fun DrawScope.drawBenchTwinkles(c: Offset, s: Float, styleId: String, t: Float) {
    val col = when (styleId) {
        Garden.DECO_STYLE_GLASS -> Color(0xFFE4F8FF)
        Garden.DECO_STYLE_OAK -> Color(0xFFFFE3B0)
        else -> Color.White
    }
    val tw = 0.5f + 0.5f * sin(t * 1.7f)
    drawPath(starPath(Offset(c.x + 1.42f * s, c.y - 0.86f * s), (0.16f + 0.09f * tw) * s, 0.05f * s, points = 4), col.copy(alpha = 0.5f + 0.45f * tw))
    drawPath(starPath(Offset(c.x - 1.36f * s, c.y - 0.44f * s), (0.11f + 0.06f * (1f - tw)) * s, 0.035f * s, points = 4), col.copy(alpha = 0.4f + 0.4f * (1f - tw)))
    drawCircle(col.copy(alpha = 0.55f * (1f - tw)), radius = 0.045f * s, center = Offset(c.x + 0.30f * s, c.y - 0.60f * s))
}

// ---------------------------------------------------------------------------
// 공용 꽃·잎 도우미
// ---------------------------------------------------------------------------
/** 꽃 한 송이: 꽃잎 5장 + 금빛 꽃술. */
private fun DrawScope.drawBlossom(center: Offset, radius: Float, petal: Color, core: Color, t: Float) {
    if (radius <= 0.1f) return
    val sway = sin(t * 1.3f) * 4f
    rotate(degrees = sway, pivot = center) {
        for (k in 0 until 5) {
            val a = k * (2.0 * Math.PI / 5.0) - Math.PI / 2.0
            val p = Offset(center.x + (cos(a) * radius * 0.62).toFloat(), center.y + (sin(a) * radius * 0.62).toFloat())
            drawCircle(petal.copy(alpha = 0.95f), radius = radius * 0.56f, center = p)
            drawCircle(Color.White.copy(alpha = 0.55f), radius = radius * 0.26f, center = Offset(p.x - radius * 0.12f, p.y - radius * 0.12f))
        }
        drawCircle(core, radius = radius * 0.36f, center = center)
        drawCircle(Color.White.copy(alpha = 0.75f), radius = radius * 0.14f, center = Offset(center.x - radius * 0.1f, center.y - radius * 0.1f))
    }
}

/** 잎 한 장: [offset] 중심, 가로 [halfW]·세로 [halfH] 타원을 [angleDeg] 만큼 기울여 그린다. */
private fun DrawScope.drawLeaf(offset: Offset, halfW: Float, halfH: Float, angleDeg: Float, color: Color) {
    rotate(degrees = angleDeg, pivot = offset) {
        drawOval(color.copy(alpha = 0.92f), topLeft = Offset(offset.x - halfW, offset.y - halfH), size = Size(halfW * 2f, halfH * 2f))
        drawLine(
            color = Color.White.copy(alpha = 0.45f),
            start = Offset(offset.x, offset.y - halfH * 0.72f),
            end = Offset(offset.x, offset.y + halfH * 0.68f),
            strokeWidth = halfW * 0.22f,
            cap = StrokeCap.Round,
        )
    }
}

// ---------------------------------------------------------------------------
// 꾸미기 시트 미리보기 (밝은 유리 돔 카드 위 작은 장식)
// ---------------------------------------------------------------------------
@Composable
fun DecoPreview(
    slotId: String,
    styleId: String,
    modifier: Modifier = Modifier,
    images: Map<String, ImageBitmap> = emptyMap(),
) {
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val s = when (slotId) {
            Garden.DECO_BENCH -> min(size.width / 3.9f, size.height / 2.5f)
            Garden.DECO_FOUNTAIN -> min(size.width / 3.2f, size.height / 2.35f)
            Garden.DECO_LANTERN -> min(size.width / 1.75f, size.height / 3.15f)
            else -> min(size.width / 5.7f, size.height / 5.4f)
        }
        drawDecoSingle(slotId, c, s, styleId, t = 0f, themeTint = Deco.Mint, image = images[slotId])
    }
}

// ---------------------------------------------------------------------------
// 꾸미기 시트 (v2.10 콘셉트: 맑고 화사한 유리·정원 감성)
// ---------------------------------------------------------------------------
private object Bright {
    val Ink = Color(0xFF174D46)
    val InkSoft = Color(0xFF55837A)
    val Mint = Color(0xFF7FCDB2)
    val MintDeep = Color(0xFF3E9C82)
    val MintPale = Color(0xFFE8F7F0)
    val AquaPale = Color(0xFFEAF8FF)
    val Gold = Color(0xFFD9A84E)
    val GoldPale = Color(0xFFFAF1DC)
    val Card = Color(0xFFFFFEFA)
    val Lock = Color(0xFF8A9B96)
}

/**
 * 온실 꾸미기 시트 — 복원 1~4단계에 해금되는 장식 스냅 슬롯 4곳을 켜고 끄거나
 * 기본/유리/오크 스타일로 골라 배치한다. 변경은 즉시 저장되어 장면에 반영된다.
 */
@Composable
fun GreenhouseDecoSheet(
    gh: GreenhouseDef,
    restoreStep: Int,
    enabled: Map<String, Boolean>,
    styles: Map<String, String>,
    onToggle: (String, Boolean) -> Unit,
    onStyle: (String, String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unlockedCount = Garden.unlockedDecoSlots(restoreStep).size
    // 장식 4종 일러스트 비트맵(시트 한 번만 디코딩)
    val decoImages = rememberDecoBitmaps()
    // 화면 아래쪽 시트(화면 높이의 58%) — 위쪽의 온실 장면(스냅 슬롯·장식)이 그대로 보이도록 한다.
    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(onClick = onClose),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // 시트 뒤 아래쪽에만 은은한 그늘을 깔아 장면과 시트를 구분한다
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.64f)
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x66061E1E)))),
        )
        Column(
            modifier = Modifier
                .padding(horizontal = 10.dp)
                .padding(bottom = 8.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.58f)
                .glassPanel(
                    corner = 24.dp,
                    top = Color(0xFAFFFFFF),
                    mid = Color(0xF6F2FBF4),
                    bottom = Color(0xF3E9F6EE),
                    accent = Color(0xFFEFCE8A),
                    accentAlpha = 0.90f,
                    oakRim = false,
                    elevation = 18.dp,
                    sheen = 0.65f,
                )
                .pointerInput(Unit) { detectTapGestures { } },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // ---- 헤더 ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 10.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Canvas(Modifier.size(30.dp)) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    drawBlossom(c, size.minDimension * 0.30f, Deco.Blossom, Deco.Gold, 0f)
                    drawLeaf(Offset(c.x - size.width * 0.34f, c.y + size.height * 0.28f), size.width * 0.10f, size.height * 0.22f, -48f, Deco.Leaf)
                    drawLeaf(Offset(c.x + size.width * 0.34f, c.y + size.height * 0.28f), size.width * 0.10f, size.height * 0.22f, 48f, Deco.Leaf)
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("온실 꾸미기", color = Bright.Ink, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
                    Text(
                        "${gh.name} · 해금한 장식 $unlockedCount/${Garden.DECO_SLOTS.size}곳",
                        color = Bright.InkSoft,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF2FAF5))
                        .border(1.dp, Bright.Mint.copy(alpha = 0.7f), CircleShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✕", color = Bright.Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(
                text = "복원 단계로 해금한 장식을 스냅 슬롯에 놓아 보세요. 장식은 퍼즐 점수에 영향을 주지 않아요.",
                color = Bright.InkSoft,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
            )
            Spacer(Modifier.height(4.dp))

            // ---- 슬롯 4곳 ----
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (slot in Garden.DECO_SLOTS) {
                    val unlocked = Garden.isDecoSlotUnlocked(slot, restoreStep)
                    val on = unlocked && (enabled[slot.id] ?: true)
                    val styleId = Garden.decoStyle(slot, styles[slot.id]).id
                    DecoSlotCard(
                        slot = slot,
                        unlocked = unlocked,
                        enabled = on,
                        styleId = styleId,
                        restoreStep = restoreStep,
                        decoImages = decoImages,
                        onToggle = { onToggle(slot.id, it) },
                        onStyle = { onStyle(slot.id, it) },
                    )
                }
                Spacer(Modifier.height(2.dp))
            }

            // ---- 푸터 ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "복원을 올리면 새 장식 자리가 열려요",
                    color = Bright.InkSoft,
                    fontSize = 9.5.sp,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF8FD8BE), Color(0xFF6CC2A6))))
                        .border(1.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(50))
                        .clickable(onClick = onClose)
                        .padding(horizontal = 22.dp, vertical = 9.dp),
                ) {
                    Text("완료", color = Color(0xFF0E3C34), fontSize = 12.5.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun DecoSlotCard(
    slot: DecoSlotDef,
    unlocked: Boolean,
    enabled: Boolean,
    styleId: String,
    restoreStep: Int,
    decoImages: Map<String, ImageBitmap>,
    onToggle: (Boolean) -> Unit,
    onStyle: (String) -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val borderCol = if (unlocked) Bright.Mint.copy(alpha = 0.72f) else Bright.Lock.copy(alpha = 0.35f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (unlocked) listOf(Color(0xFDFFFFFF), Bright.MintPale.copy(alpha = 0.90f))
                    else listOf(Color(0xF5F8FAF9), Color(0xEEEDF2F0)),
                ),
            )
            .border(1.2.dp, borderCol, shape)
            .padding(horizontal = 10.dp, vertical = 9.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 미리보기 (밝은 유리 돔)
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFF3FCFF), Color(0xFFE5F6EE)),
                        ),
                    )
                    .border(1.dp, Bright.Mint.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (unlocked) {
                    DecoPreview(
                        slotId = slot.id,
                        styleId = styleId,
                        images = decoImages,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(3.dp),
                    )
                } else {
                    Text("🔒", color = Bright.Lock, fontSize = 18.sp)
                }
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = slot.name,
                        color = if (unlocked) Bright.Ink else Bright.Lock,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Spacer(Modifier.width(6.dp))
                    val badgeText = when {
                        !unlocked -> "잠김"
                        enabled -> "배치 중"
                        else -> "숨김"
                    }
                    val badgeCol = when {
                        !unlocked -> Bright.Lock
                        enabled -> Bright.MintDeep
                        else -> Bright.InkSoft
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(badgeCol.copy(alpha = 0.14f))
                            .border(1.dp, badgeCol.copy(alpha = 0.55f), RoundedCornerShape(50))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(badgeText, color = badgeCol, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    text = slot.caption,
                    color = Bright.InkSoft,
                    fontSize = 9.5.sp,
                    lineHeight = 12.5.sp,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                if (unlocked) {
                    Text(
                        text = Garden.decoStyle(slot, styleId).caption,
                        color = Bright.Gold,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                } else {
                    val remain = Garden.restoreStepsUntilDecoUnlock(slot, restoreStep)
                    Text(
                        text = "복원 ${slot.unlockStep}단계에 해금 · ${remain}단계 남음",
                        color = Bright.Gold,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }
            if (unlocked) {
                // 켜기/끄기 스위치
                val trackCol = if (enabled) Bright.MintDeep else Color(0xFFCBD8D3)
                Box(
                    modifier = Modifier
                        .width(46.dp)
                        .height(26.dp)
                        .clip(RoundedCornerShape(50))
                        .background(trackCol)
                        .border(1.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(50))
                        .clickable { onToggle(!enabled) }
                        .padding(2.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .align(if (enabled) Alignment.CenterEnd else Alignment.CenterStart)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(1.dp, Color(0xFFDDEBE5), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (enabled) Text("✓", color = Bright.MintDeep, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
        if (unlocked) {
            Spacer(Modifier.height(7.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                for (style in slot.styles) {
                    val sel = style.id == styleId
                    val chipShape = RoundedCornerShape(50)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(chipShape)
                            .background(
                                if (sel) Brush.horizontalGradient(listOf(Color(0xFF8FD8BE), Color(0xFF6CC2A6)))
                                else Brush.horizontalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF1FAF6))),
                            )
                            .border(
                                width = if (sel) 1.2.dp else 1.dp,
                                color = if (sel) Color(0xFF4AA98D) else Bright.Mint.copy(alpha = 0.55f),
                                shape = chipShape,
                            )
                            .clickable(enabled = !sel) { onStyle(style.id) }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = style.name,
                            color = if (sel) Color(0xFF0E3C34) else Bright.InkSoft,
                            fontSize = 10.5.sp,
                            fontWeight = if (sel) FontWeight.Black else FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
