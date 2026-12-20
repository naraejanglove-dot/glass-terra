package com.glassterra.app.ui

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassterra.app.meta.DecoSlotDef
import com.glassterra.app.meta.Garden
import com.glassterra.app.meta.GreenhouseDef
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * GLASS TERRA v2.10 5장 온실 복원·꾸미기(장식 스냅 슬롯) — Phase 7.
 *
 * v2.10 1쪽 비주얼 콘셉트 보드의 **화사하고 맑은 보태니컬 유리 온실** 감성에 맞춰
 * 아이보리·민트·연아쿠아·연금빛 팔레트로 장식 4종(벤치·분수·랜턴·아치)을 Canvas 로 그린다.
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

private data class DecoLook(
    val frame: Color,
    val frameHi: Color,
    val frameDeep: Color,
    val accent: Color,
    val accentDeep: Color,
    val seat: Color,
    val seatDeep: Color,
    val glassy: Boolean,
)

private fun decoLook(styleId: String): DecoLook = when (styleId) {
    Garden.DECO_STYLE_GLASS -> DecoLook(
        frame = Deco.AquaPale, frameHi = Color.White, frameDeep = Deco.AquaDeep,
        accent = Deco.Gold, accentDeep = Deco.GoldDeep,
        seat = Deco.Aqua, seatDeep = Deco.AquaDeep, glassy = true,
    )
    Garden.DECO_STYLE_OAK -> DecoLook(
        frame = Deco.Oak, frameHi = Deco.OakHi, frameDeep = Deco.OakDeep,
        accent = Deco.GoldDeep, accentDeep = Deco.OakDeep,
        seat = Deco.Cream, seatDeep = Deco.Gold, glassy = false,
    )
    else -> DecoLook(
        frame = Deco.White, frameHi = Color.White, frameDeep = Deco.MintPale,
        accent = Deco.Gold, accentDeep = Deco.GoldDeep,
        seat = Deco.Mint, seatDeep = Deco.MintDeep, glassy = false,
    )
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
            // 부드러운 뒤편 빛무리로 장식이 온실 배경과 자연스럽게 어우러지게 한다
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(themeTint.copy(alpha = 0.20f), Color.Transparent),
                    center = center,
                    radius = s * 2.6f,
                ),
                radius = s * 2.6f,
                center = center,
            )
            drawDecoSingle(slot.id, center, s, styleId, t, themeTint)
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

/** 장식 하나를 [center] 중심·[s] 단위 크기로 그린다(장면·미리보기 공용). */
fun DrawScope.drawDecoSingle(
    slotId: String,
    center: Offset,
    s: Float,
    styleId: String,
    t: Float,
    themeTint: Color,
) {
    when (slotId) {
        Garden.DECO_BENCH -> drawDecoBench(center, s, styleId, t)
        Garden.DECO_FOUNTAIN -> drawDecoFountain(center, s, styleId, t)
        Garden.DECO_LANTERN -> drawDecoLantern(center, s, styleId, t)
        else -> drawDecoArch(center, s, styleId, t, themeTint)
    }
}

// ---------------------------------------------------------------------------
// 1) 벤치 · 쉼터
// ---------------------------------------------------------------------------
private fun DrawScope.drawDecoBench(c: Offset, s: Float, styleId: String, t: Float) {
    val look = decoLook(styleId)
    val cx = c.x
    // 바닥 그림자
    drawOval(Deco.Shadow, topLeft = Offset(cx - 1.65f * s, c.y + 0.82f * s), size = Size(3.3f * s, 0.46f * s))
    // 등받이
    val backTop = c.y - 0.86f * s
    val backLeft = cx - 1.45f * s
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(look.frameHi, look.frame, look.frameDeep), startY = backTop, endY = backTop + 0.86f * s),
        topLeft = Offset(backLeft, backTop),
        size = Size(2.9f * s, 0.86f * s),
        cornerRadius = CornerRadius(0.18f * s),
    )
    when (styleId) {
        Garden.DECO_STYLE_GLASS -> {
            // 크리스털 세로 기둥 5개
            for (i in 0 until 5) {
                val bx = backLeft + (0.22f + i * 0.615f) * s
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.62f),
                    topLeft = Offset(bx, backTop + 0.12f * s),
                    size = Size(0.12f * s, 0.62f * s),
                    cornerRadius = CornerRadius(0.06f * s),
                )
            }
            // 사선 유리 광택
            rotate(degrees = -20f, pivot = Offset(cx, backTop + 0.43f * s)) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.30f),
                    topLeft = Offset(cx - 1.05f * s, backTop + 0.22f * s),
                    size = Size(0.42f * s, 0.46f * s),
                    cornerRadius = CornerRadius(0.12f * s),
                )
            }
        }
        Garden.DECO_STYLE_OAK -> {
            // 오크 나무 가로 널 3장
            for (i in 0 until 3) {
                val by = backTop + (0.13f + i * 0.22f) * s
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(look.frameHi, look.frame), startY = by, endY = by + 0.12f * s),
                    topLeft = Offset(backLeft + 0.16f * s, by),
                    size = Size(2.58f * s, 0.12f * s),
                    cornerRadius = CornerRadius(0.06f * s),
                )
            }
        }
        else -> {
            // 기본: 은은한 가로 홈 3줄 + 잎 장식
            for (i in 0 until 3) {
                val gy = backTop + (0.24f + i * 0.20f) * s
                drawLine(
                    color = look.frameDeep,
                    start = Offset(backLeft + 0.24f * s, gy),
                    end = Offset(backLeft + 2.66f * s, gy),
                    strokeWidth = 0.055f * s,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
    // 등받이 테두리
    drawRoundRect(
        color = look.accent.copy(alpha = 0.72f),
        topLeft = Offset(backLeft, backTop),
        size = Size(2.9f * s, 0.86f * s),
        cornerRadius = CornerRadius(0.18f * s),
        style = Stroke(width = 0.06f * s),
    )
    // 상단 레일
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(look.frameHi, look.frame, look.frameDeep), startY = c.y - 1.02f * s, endY = c.y - 0.80f * s),
        topLeft = Offset(cx - 1.62f * s, c.y - 1.02f * s),
        size = Size(3.24f * s, 0.22f * s),
        cornerRadius = CornerRadius(0.11f * s),
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.55f),
        topLeft = Offset(cx - 1.54f * s, c.y - 0.97f * s),
        size = Size(3.08f * s, 0.055f * s),
        cornerRadius = CornerRadius(0.03f * s),
    )
    // 팔걸이 기둥
    for (side in intArrayOf(-1, 1)) {
        val px = cx + side * 1.5f * s - 0.08f * s
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(look.frameHi, look.frame, look.frameDeep), startY = c.y - 0.52f * s, endY = c.y + 0.34f * s),
            topLeft = Offset(px, c.y - 0.52f * s),
            size = Size(0.16f * s, 0.86f * s),
            cornerRadius = CornerRadius(0.08f * s),
        )
        drawCircle(look.accent, radius = 0.085f * s, center = Offset(px + 0.08f * s, c.y - 0.52f * s))
    }
    // 좌석
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(look.frameHi, look.frame, look.frameDeep), startY = c.y + 0.10f * s, endY = c.y + 0.48f * s),
        topLeft = Offset(cx - 1.68f * s, c.y + 0.10f * s),
        size = Size(3.36f * s, 0.36f * s),
        cornerRadius = CornerRadius(0.12f * s),
    )
    // 쿠션
    val cushTop = c.y - 0.02f * s
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(look.seat, look.seatDeep), startY = cushTop, endY = cushTop + 0.30f * s),
        topLeft = Offset(cx - 1.42f * s, cushTop),
        size = Size(2.84f * s, 0.30f * s),
        cornerRadius = CornerRadius(0.15f * s),
    )
    drawLine(
        color = Color.White.copy(alpha = 0.55f),
        start = Offset(cx - 1.22f * s, cushTop + 0.07f * s),
        end = Offset(cx + 1.22f * s, cushTop + 0.07f * s),
        strokeWidth = 0.045f * s,
        cap = StrokeCap.Round,
    )
    for (side in intArrayOf(-1, 1)) {
        drawCircle(look.seatDeep.copy(alpha = 0.85f), radius = 0.045f * s, center = Offset(cx + side * 0.74f * s, cushTop + 0.17f * s))
    }
    // 작은 꽃 쿠션
    val pillowCol = when (styleId) {
        Garden.DECO_STYLE_GLASS -> Deco.AquaPale
        Garden.DECO_STYLE_OAK -> Deco.Cream
        else -> Deco.Blossom
    }
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color.White, pillowCol), startY = c.y - 0.18f * s, endY = c.y + 0.12f * s),
        topLeft = Offset(cx + 0.86f * s, c.y - 0.18f * s),
        size = Size(0.52f * s, 0.30f * s),
        cornerRadius = CornerRadius(0.12f * s),
    )
    drawCircle(Deco.Gold, radius = 0.05f * s, center = Offset(cx + 1.12f * s, c.y - 0.03f * s))
    // 다리 2개 + 가로 지지대
    for (side in intArrayOf(-1, 1)) {
        val lx = cx + side * 1.32f * s - 0.09f * s
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(look.frame, look.frameDeep), startY = c.y + 0.40f * s, endY = c.y + 0.90f * s),
            topLeft = Offset(lx, c.y + 0.40f * s),
            size = Size(0.18f * s, 0.50f * s),
            cornerRadius = CornerRadius(0.07f * s),
        )
    }
    drawLine(
        color = look.frameDeep,
        start = Offset(cx - 1.24f * s, c.y + 0.70f * s),
        end = Offset(cx + 1.24f * s, c.y + 0.70f * s),
        strokeWidth = 0.07f * s,
        cap = StrokeCap.Round,
    )
    // 왼쪽 다리 옆 작은 꽃·잎
    drawBlossom(Offset(cx - 1.42f * s, c.y + 0.86f * s), 0.10f * s, blossomPetal(styleId), look.accent, t)
    drawLeaf(Offset(cx - 1.24f * s, c.y + 0.90f * s), 0.09f * s, 0.22f * s, -28f, if (styleId == Garden.DECO_STYLE_OAK) Deco.LeafDeep else Deco.Leaf)
    // 반짝임
    val tw = 0.5f + 0.5f * sin(t * 1.7f)
    drawPath(
        starPath(Offset(cx + 1.58f * s, c.y - 0.92f * s), (0.20f + 0.10f * tw) * s, 0.06f * s, points = 4, rotationDeg = 0f),
        Color.White.copy(alpha = 0.55f + 0.40f * tw),
    )
}

// ---------------------------------------------------------------------------
// 2) 분수 · 수조
// ---------------------------------------------------------------------------
private fun DrawScope.drawDecoFountain(c: Offset, s: Float, styleId: String, t: Float) {
    val look = decoLook(styleId)
    val cx = c.x
    // 물보라 뒤 빛무리
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Deco.AquaPale.copy(alpha = 0.55f), Color.Transparent),
            center = Offset(cx, c.y - 0.28f * s),
            radius = 1.75f * s,
        ),
        radius = 1.75f * s,
        center = Offset(cx, c.y - 0.28f * s),
    )
    drawOval(Deco.Shadow, topLeft = Offset(cx - 1.28f * s, c.y + 0.80f * s), size = Size(2.56f * s, 0.40f * s))
    // 받침 기둥
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(look.frameHi, look.frame, look.frameDeep), startY = c.y + 0.48f * s, endY = c.y + 0.86f * s),
        topLeft = Offset(cx - 0.46f * s, c.y + 0.48f * s),
        size = Size(0.92f * s, 0.38f * s),
        cornerRadius = CornerRadius(0.10f * s),
    )
    // 아래 대야
    drawOval(
        brush = Brush.verticalGradient(listOf(look.frameDeep, look.frame), startY = c.y + 0.34f * s, endY = c.y + 0.82f * s),
        topLeft = Offset(cx - 1.24f * s, c.y + 0.34f * s),
        size = Size(2.48f * s, 0.62f * s),
    )
    drawOval(
        brush = Brush.verticalGradient(listOf(look.frameHi, look.frame), startY = c.y + 0.26f * s, endY = c.y + 0.56f * s),
        topLeft = Offset(cx - 1.24f * s, c.y + 0.26f * s),
        size = Size(2.48f * s, 0.50f * s),
    )
    // 아래 대야 물
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.85f), Deco.Aqua, Deco.AquaDeep),
            center = Offset(cx - 0.28f * s, c.y + 0.44f * s),
            radius = 1.0f * s,
        ),
        topLeft = Offset(cx - 1.04f * s, c.y + 0.34f * s),
        size = Size(2.08f * s, 0.36f * s),
    )
    // 물결 링
    drawOval(
        color = Color.White.copy(alpha = 0.55f),
        topLeft = Offset(cx - 0.62f * s, c.y + 0.46f * s),
        size = Size(1.24f * s, 0.14f * s),
        style = Stroke(width = 0.035f * s),
    )
    drawOval(
        color = look.accent.copy(alpha = 0.85f),
        topLeft = Offset(cx - 1.24f * s, c.y + 0.26f * s),
        size = Size(2.48f * s, 0.50f * s),
        style = Stroke(width = 0.055f * s),
    )
    // 가운데 기둥
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(look.frameHi, look.frameDeep), startY = c.y - 0.24f * s, endY = c.y + 0.40f * s),
        topLeft = Offset(cx - 0.16f * s, c.y - 0.24f * s),
        size = Size(0.32f * s, 0.64f * s),
        cornerRadius = CornerRadius(0.08f * s),
    )
    // 위 대야
    drawOval(
        brush = Brush.verticalGradient(listOf(look.frameDeep, look.frame), startY = c.y - 0.10f * s, endY = c.y + 0.26f * s),
        topLeft = Offset(cx - 0.72f * s, c.y - 0.10f * s),
        size = Size(1.44f * s, 0.38f * s),
    )
    drawOval(
        brush = Brush.verticalGradient(listOf(look.frameHi, look.frame), startY = c.y - 0.18f * s, endY = c.y + 0.08f * s),
        topLeft = Offset(cx - 0.72f * s, c.y - 0.18f * s),
        size = Size(1.44f * s, 0.30f * s),
    )
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.9f), Deco.Aqua),
            center = Offset(cx - 0.12f * s, c.y - 0.06f * s),
            radius = 0.6f * s,
        ),
        topLeft = Offset(cx - 0.58f * s, c.y - 0.12f * s),
        size = Size(1.16f * s, 0.20f * s),
    )
    drawOval(
        color = look.accent.copy(alpha = 0.85f),
        topLeft = Offset(cx - 0.72f * s, c.y - 0.18f * s),
        size = Size(1.44f * s, 0.30f * s),
        style = Stroke(width = 0.045f * s),
    )
    // 꼭대기 유리 구슬
    drawCircle(look.frameHi, radius = 0.13f * s, center = Offset(cx, c.y - 0.44f * s))
    drawCircle(Color.White.copy(alpha = 0.9f), radius = 0.05f * s, center = Offset(cx - 0.04f * s, c.y - 0.48f * s))
    drawCircle(look.accent, radius = 0.13f * s, center = Offset(cx, c.y - 0.44f * s), style = Stroke(width = 0.04f * s))
    // 물줄기: 꼭대기 → 위 대야 → 아래 대야 (4개의 포물선)
    val water = Color.White.copy(alpha = 0.9f)
    val arcs = listOf(
        Triple(Offset(cx, c.y - 0.54f * s), Offset(cx - 0.34f * s, c.y - 0.78f * s), Offset(cx - 0.64f * s, c.y - 0.10f * s)),
        Triple(Offset(cx, c.y - 0.54f * s), Offset(cx + 0.34f * s, c.y - 0.78f * s), Offset(cx + 0.64f * s, c.y - 0.10f * s)),
        Triple(Offset(cx - 0.66f * s, c.y - 0.08f * s), Offset(cx - 0.98f * s, c.y + 0.18f * s), Offset(cx - 0.92f * s, c.y + 0.48f * s)),
        Triple(Offset(cx + 0.66f * s, c.y - 0.08f * s), Offset(cx + 0.98f * s, c.y + 0.18f * s), Offset(cx + 0.92f * s, c.y + 0.48f * s)),
    )
    for ((p0, ctrl, p1) in arcs) {
        val path = Path().apply {
            moveTo(p0.x, p0.y)
            quadraticBezierTo(ctrl.x, ctrl.y, p1.x, p1.y)
        }
        drawPath(path, Deco.Aqua.copy(alpha = 0.75f), style = Stroke(width = 0.075f * s, cap = StrokeCap.Round))
        drawPath(path, water, style = Stroke(width = 0.032f * s, cap = StrokeCap.Round))
    }
    // 흐르는 물방울
    for ((idx, arc) in arcs.withIndex()) {
        val (p0, ctrl, p1) = arc
        val ph = ((t * 0.85f + idx * 0.27f) % 1f)
        val u = 1f - ph
        val x = u * u * p0.x + 2f * u * ph * ctrl.x + ph * ph * p1.x
        val y = u * u * p0.y + 2f * u * ph * ctrl.y + ph * ph * p1.y
        drawCircle(Color.White.copy(alpha = 0.95f), radius = 0.070f * s * (1f - 0.35f * ph), center = Offset(x, y - 0.04f * s))
        drawCircle(Deco.AquaDeep.copy(alpha = 0.55f), radius = 0.045f * s, center = Offset(x + 0.045f * s, y + 0.02f * s))
    }
    // 반짝임 별가루
    val tw = 0.5f + 0.5f * sin(t * 1.9f)
    drawPath(starPath(Offset(cx + 1.08f * s, c.y - 0.24f * s), (0.16f + 0.08f * tw) * s, 0.05f * s, points = 4, rotationDeg = 0f), Color.White.copy(alpha = 0.55f + 0.4f * tw))
    drawPath(starPath(Offset(cx - 1.12f * s, c.y + 0.18f * s), (0.12f + 0.06f * (1f - tw)) * s, 0.04f * s, points = 4, rotationDeg = 0f), Color.White.copy(alpha = 0.4f + 0.4f * (1f - tw)))
}

// ---------------------------------------------------------------------------
// 3) 랜턴 · 조명
// ---------------------------------------------------------------------------
private fun DrawScope.drawDecoLantern(c: Offset, s: Float, styleId: String, t: Float) {
    val look = decoLook(styleId)
    val lx = c.x - 0.12f * s
    val bodyCy = c.y + 0.04f * s
    val postX = c.x + 0.44f * s
    val (glow, core, body) = when (styleId) {
        Garden.DECO_STYLE_GLASS -> Triple(Color(0xFFBFEFFF), Color(0xFFF0FCFF), Color(0xFFCCF2FF))
        Garden.DECO_STYLE_OAK -> Triple(Color(0xFFFFCB7A), Color(0xFFFFE9BE), Color(0xFFFFD08A))
        else -> Triple(Color(0xFFFFE7A6), Color(0xFFFFF8DE), Color(0xFFFFEDBE))
    }
    val blink = 0.86f + 0.14f * sin(t * 1.9f + 0.3f)
    // 빛무리
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glow.copy(alpha = 0.46f * blink), glow.copy(alpha = 0.15f), Color.Transparent),
            center = Offset(lx, bodyCy),
            radius = 1.55f * s,
        ),
        radius = 1.55f * s,
        center = Offset(lx, bodyCy),
    )
    // 기둥 받침
    drawOval(Deco.Shadow, topLeft = Offset(postX - 0.30f * s, c.y + 1.18f * s), size = Size(0.60f * s, 0.20f * s))
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(look.frameHi, look.frameDeep), startY = c.y + 1.08f * s, endY = c.y + 1.26f * s),
        topLeft = Offset(postX - 0.24f * s, c.y + 1.08f * s),
        size = Size(0.48f * s, 0.18f * s),
        cornerRadius = CornerRadius(0.08f * s),
    )
    // 기둥
    drawRoundRect(
        brush = Brush.horizontalGradient(listOf(look.frameHi, look.frame, look.frameDeep), startX = postX - 0.075f * s, endX = postX + 0.075f * s),
        topLeft = Offset(postX - 0.075f * s, c.y - 0.96f * s),
        size = Size(0.15f * s, 2.10f * s),
        cornerRadius = CornerRadius(0.06f * s),
    )
    // 기둥 장식 링
    for (ry in listOf(-0.30f, 0.42f)) {
        drawRoundRect(
            color = look.accent,
            topLeft = Offset(postX - 0.11f * s, c.y + ry * s),
            size = Size(0.22f * s, 0.085f * s),
            cornerRadius = CornerRadius(0.04f * s),
        )
    }
    // 꼭지 손잡이
    drawCircle(look.accent, radius = 0.10f * s, center = Offset(postX, c.y - 0.98f * s))
    // 갈고리
    val hook = Path().apply {
        moveTo(postX, c.y - 0.92f * s)
        quadraticBezierTo(postX - 0.08f * s, c.y - 1.34f * s, lx, c.y - 1.00f * s)
    }
    drawPath(hook, look.frameDeep, style = Stroke(width = 0.10f * s, cap = StrokeCap.Round))
    drawPath(hook, look.frame, style = Stroke(width = 0.055f * s, cap = StrokeCap.Round))
    // 사슬
    drawLine(look.accentDeep, start = Offset(lx, c.y - 1.00f * s), end = Offset(lx, c.y - 0.60f * s), strokeWidth = 0.045f * s, cap = StrokeCap.Round)
    // 지붕 캡
    val roof = Path().apply {
        moveTo(lx - 0.42f * s, c.y - 0.28f * s)
        lineTo(lx - 0.18f * s, c.y - 0.58f * s)
        lineTo(lx + 0.18f * s, c.y - 0.58f * s)
        lineTo(lx + 0.42f * s, c.y - 0.28f * s)
        close()
    }
    drawPath(roof, Brush.verticalGradient(listOf(look.frameHi, look.frame, look.frameDeep), startY = c.y - 0.58f * s, endY = c.y - 0.28f * s))
    drawPath(roof, look.accent.copy(alpha = 0.8f), style = Stroke(width = 0.045f * s))
    drawCircle(look.accent, radius = 0.075f * s, center = Offset(lx, c.y - 0.62f * s))
    // 등불 몸체
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(core, body), startY = c.y - 0.28f * s, endY = c.y + 0.50f * s),
        topLeft = Offset(lx - 0.27f * s, c.y - 0.28f * s),
        size = Size(0.54f * s, 0.78f * s),
        cornerRadius = CornerRadius(0.10f * s),
    )
    // 유리 광택
    drawRoundRect(
        color = Color.White.copy(alpha = 0.55f),
        topLeft = Offset(lx - 0.20f * s, c.y - 0.21f * s),
        size = Size(0.09f * s, 0.46f * s),
        cornerRadius = CornerRadius(0.05f * s),
    )
    // 불꽃 심지
    val flameH = (0.17f + 0.02f * blink) * s
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, glow.copy(alpha = 0.85f), Color.Transparent),
            center = Offset(lx, c.y + 0.14f * s),
            radius = 0.22f * s,
        ),
        topLeft = Offset(lx - 0.10f * s, c.y + 0.14f * s - flameH),
        size = Size(0.20f * s, flameH * 2f),
    )
    // 틀 격자
    drawLine(look.accentDeep.copy(alpha = 0.55f), start = Offset(lx, c.y - 0.28f * s), end = Offset(lx, c.y + 0.50f * s), strokeWidth = 0.035f * s)
    drawLine(look.accentDeep.copy(alpha = 0.45f), start = Offset(lx - 0.27f * s, c.y + 0.12f * s), end = Offset(lx + 0.27f * s, c.y + 0.12f * s), strokeWidth = 0.03f * s)
    drawRoundRect(
        color = look.accentDeep.copy(alpha = 0.75f),
        topLeft = Offset(lx - 0.27f * s, c.y - 0.28f * s),
        size = Size(0.54f * s, 0.78f * s),
        cornerRadius = CornerRadius(0.10f * s),
        style = Stroke(width = 0.05f * s),
    )
    // 아래 받침 판
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(look.frameHi, look.frame, look.frameDeep), startY = c.y + 0.46f * s, endY = c.y + 0.62f * s),
        topLeft = Offset(lx - 0.34f * s, c.y + 0.46f * s),
        size = Size(0.68f * s, 0.15f * s),
        cornerRadius = CornerRadius(0.07f * s),
    )
    // 주변 별가루 (반짝임)
    val tw1 = 0.5f + 0.5f * sin(t * 2.1f)
    val tw2 = 0.5f + 0.5f * sin(t * 1.7f + 1.8f)
    drawPath(starPath(Offset(lx + 0.46f * s, bodyCy - 0.40f * s), (0.13f + 0.08f * tw1) * s, 0.04f * s, points = 4, rotationDeg = 0f), Color.White.copy(alpha = 0.5f + 0.45f * tw1))
    drawPath(starPath(Offset(lx - 0.44f * s, bodyCy + 0.32f * s), (0.10f + 0.06f * tw2) * s, 0.035f * s, points = 4, rotationDeg = 0f), Color.White.copy(alpha = 0.4f + 0.45f * tw2))
    drawCircle(glow.copy(alpha = 0.6f * tw1), radius = 0.04f * s, center = Offset(lx + 0.36f * s, bodyCy + 0.44f * s))
}

// ---------------------------------------------------------------------------
// 4) 아치 · 정원 장식 (꽃 덩굴 아치)
// ---------------------------------------------------------------------------
private fun DrawScope.drawDecoArch(c: Offset, s: Float, styleId: String, t: Float, themeTint: Color) {
    val look = decoLook(styleId)
    val cx = c.x
    val springY = c.y - 0.55f * s
    val baseY = c.y + 1.95f * s
    val R = 2.45f * s
    val pillarW = 0.30f * s
    val archW = 0.30f * s
    // 아치 안쪽 화사한 빛
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.24f), themeTint.copy(alpha = 0.10f), Color.Transparent),
            center = Offset(cx, c.y - 0.5f * s),
            radius = 2.9f * s,
        ),
        radius = 2.9f * s,
        center = Offset(cx, c.y - 0.5f * s),
    )
    // 바닥 그림자
    drawOval(Deco.Shadow, topLeft = Offset(cx - 2.75f * s, baseY - 0.16f * s), size = Size(5.5f * s, 0.44f * s))
    // 기둥 2개 + 주춧돌
    for (side in intArrayOf(-1, 1)) {
        val pillarCx = cx + side * R
        drawRoundRect(
            brush = Brush.horizontalGradient(
                listOf(look.frameHi, look.frame, look.frameDeep, look.frame),
                startX = pillarCx - pillarW / 2f,
                endX = pillarCx + pillarW / 2f,
            ),
            topLeft = Offset(pillarCx - pillarW / 2f, springY),
            size = Size(pillarW, baseY - springY - 0.12f * s),
            cornerRadius = CornerRadius(0.10f * s),
        )
        // 기둥 세로 하이라이트
        drawLine(
            color = Color.White.copy(alpha = 0.5f),
            start = Offset(pillarCx - pillarW * 0.22f, springY + 0.20f * s),
            end = Offset(pillarCx - pillarW * 0.22f, baseY - 0.30f * s),
            strokeWidth = 0.055f * s,
            cap = StrokeCap.Round,
        )
        // 주춧돌
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(look.frameHi, look.frame, look.frameDeep), startY = baseY - 0.28f * s, endY = baseY),
            topLeft = Offset(pillarCx - pillarW * 0.90f, baseY - 0.28f * s),
            size = Size(pillarW * 1.80f, 0.28f * s),
            cornerRadius = CornerRadius(0.09f * s),
        )
        // 기둥 머리 장식
        drawRoundRect(
            color = look.accent,
            topLeft = Offset(pillarCx - pillarW * 0.72f, springY - 0.02f * s),
            size = Size(pillarW * 1.44f, 0.11f * s),
            cornerRadius = CornerRadius(0.05f * s),
        )
    }
    // 아치 곡선 (반원)
    val arcTopLeft = Offset(cx - R, springY - R)
    val arcSize = Size(R * 2f, R * 2f)
    // 바깥 테두리(그늘)
    drawArc(
        color = look.frameDeep.copy(alpha = 0.65f),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = archW + 0.09f * s, cap = StrokeCap.Round),
    )
    drawArc(
        brush = Brush.sweepGradient(listOf(look.frame, look.frameHi, look.frame, look.frameDeep, look.frame), center = Offset(cx, springY)),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = archW, cap = StrokeCap.Round),
    )
    // 안쪽 하이라이트
    drawArc(
        color = Color.White.copy(alpha = 0.55f),
        startAngle = 195f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(cx - R + archW * 0.26f, springY - R + archW * 0.26f),
        size = Size((R - archW * 0.26f) * 2f, (R - archW * 0.26f) * 2f),
        style = Stroke(width = 0.055f * s, cap = StrokeCap.Round),
    )
    // 금빛 안쪽 테두리
    drawArc(
        color = look.accent.copy(alpha = 0.9f),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - R + archW * 0.52f, springY - R + archW * 0.52f),
        size = Size((R - archW * 0.52f) * 2f, (R - archW * 0.52f) * 2f),
        style = Stroke(width = 0.045f * s, cap = StrokeCap.Round),
    )
    // 유리 스타일: 반투명 유리 아치 안쪽 광택
    if (look.glassy) {
        drawArc(
            color = Color.White.copy(alpha = 0.26f),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = archW * 0.42f, cap = StrokeCap.Round),
        )
    }
    // 꽃 덩굴: 아치 곡선을 따라 잎·꽃
    val petalCol = when (styleId) {
        Garden.DECO_STYLE_GLASS -> Color.White
        Garden.DECO_STYLE_OAK -> Deco.BlossomDeep
        else -> Deco.Blossom
    }
    val leafCol = if (styleId == Garden.DECO_STYLE_OAK) Deco.LeafDeep else Deco.Leaf
    for (i in 0..8) {
        val deg = 196f + i * 18.5f
        val rad = Math.toRadians(deg.toDouble())
        val px = cx + (cos(rad) * R).toFloat()
        val py = springY + (sin(rad) * R).toFloat()
        // 잎 (접선 방향으로 살짝 기울임)
        val leafShift = if (i % 2 == 0) 0.16f else -0.16f
        drawLeaf(
            offset = Offset(px + cos(rad + 1.57).toFloat() * leafShift * s, py + sin(rad + 1.57).toFloat() * leafShift * s),
            halfW = 0.085f * s,
            halfH = 0.20f * s,
            angleDeg = deg + 90f,
            color = leafCol,
        )
        // 꽃 (짝수 자리에 조금 크게)
        val blossomR = (if (i % 2 == 0) 0.115f else 0.085f) * s
        val tw = 0.85f + 0.15f * sin(t * 1.6f + i)
        drawBlossom(Offset(px, py), blossomR * tw, petalCol, look.accent, t + i)
    }
    // 기둥 위 꽃·잎 장식
    for (side in intArrayOf(-1, 1)) {
        val pillarCx = cx + side * R
        val ys = listOf(0.28f, 0.62f)
        for ((idx, f) in ys.withIndex()) {
            val py = springY + (baseY - springY - 0.12f * s) * f
            drawLeaf(Offset(pillarCx + side * 0.16f * s, py - 0.10f * s), 0.075f * s, 0.17f * s, if (side > 0) 32f else -32f, leafCol)
            drawLeaf(Offset(pillarCx + side * 0.16f * s, py + 0.10f * s), 0.070f * s, 0.15f * s, if (side > 0) -24f else 24f, leafCol)
            if (idx == 0) drawBlossom(Offset(pillarCx, py), 0.085f * s, petalCol, look.accent, t + side)
        }
        // 주춧돌 옆 작은 꽃 군
        drawBlossom(Offset(pillarCx + side * 0.34f * s, baseY + 0.02f * s), 0.095f * s, petalCol, look.accent, t + 2f * side)
        drawBlossom(Offset(pillarCx + side * 0.50f * s, baseY - 0.08f * s), 0.070f * s, petalCol, look.accent, t + 3f * side)
    }
    // 꼭대기 꽃다발
    drawBlossom(Offset(cx, springY - R - 0.12f * s), 0.15f * s, petalCol, look.accent, t)
    drawLeaf(Offset(cx - 0.22f * s, springY - R - 0.02f * s), 0.09f * s, 0.22f * s, -56f, leafCol)
    drawLeaf(Offset(cx + 0.22f * s, springY - R - 0.02f * s), 0.09f * s, 0.22f * s, 56f, leafCol)
    // 반짝임 별가루
    val tw1 = 0.5f + 0.5f * sin(t * 1.8f + 0.6f)
    val tw2 = 0.5f + 0.5f * sin(t * 2.2f + 2.4f)
    drawPath(starPath(Offset(cx - 1.30f * s, springY - 1.72f * s), (0.16f + 0.09f * tw1) * s, 0.05f * s, points = 4, rotationDeg = 0f), Color.White.copy(alpha = 0.45f + 0.45f * tw1))
    drawPath(starPath(Offset(cx + 1.42f * s, springY - 1.38f * s), (0.13f + 0.07f * tw2) * s, 0.04f * s, points = 4, rotationDeg = 0f), Color.White.copy(alpha = 0.4f + 0.45f * tw2))
    drawPath(starPath(Offset(cx + 0.20f * s, springY - 2.05f * s), (0.11f + 0.06f * tw1) * s, 0.035f * s, points = 4, rotationDeg = 0f), Color.White.copy(alpha = 0.35f + 0.4f * tw1))
}

// ---------------------------------------------------------------------------
// 공용 꽃·잎 도우미
// ---------------------------------------------------------------------------
private fun blossomPetal(styleId: String): Color = when (styleId) {
    Garden.DECO_STYLE_GLASS -> Color.White
    Garden.DECO_STYLE_OAK -> Deco.BlossomDeep
    else -> Deco.Blossom
}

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
) {
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val s = when (slotId) {
            Garden.DECO_BENCH -> min(size.width / 3.9f, size.height / 2.5f)
            Garden.DECO_FOUNTAIN -> min(size.width / 3.2f, size.height / 2.35f)
            Garden.DECO_LANTERN -> min(size.width / 1.75f, size.height / 2.9f)
            else -> min(size.width / 5.7f, size.height / 5.4f)
        }
        drawDecoSingle(slotId, c, s, styleId, t = 0f, themeTint = Deco.Mint)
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
