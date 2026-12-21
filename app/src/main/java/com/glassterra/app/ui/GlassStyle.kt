package com.glassterra.app.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.sin

/**
 * GLASS TERRA v2.2 「유리 + 오크」 공통 스타일.
 *
 * - [glassPanel]: 반투명 유리(Glassmorphism) — 위에서 아래로 짙어지는 유리 그라디언트 +
 *   왼쪽 위 사선 광택 + 얇은 흰색 하이라이트 테두리 + 안쪽 헤어라인 + 부드러운 깊이 그림자.
 *   [oakRim] 을 켜면 바깥에 따뜻한 오크 나무 테두리(나뭇결·하이라이트 포함)가 둘러진다.
 * - [drawGodRays]: 유리 돔으로 쏟아지는 은은한 빛줄기(God rays).
 * - [drawOakShelf]: 온실 화분을 받치는 오크 나무 선반.
 */

fun Modifier.glassPanel(
    corner: Dp = 22.dp,
    top: Color = Color(0xFF1D5460),
    mid: Color = Color(0xFF103844),
    bottom: Color = Color(0xFF08242C),
    accent: Color = GT.Accent,
    accentAlpha: Float = 0.55f,
    oakRim: Boolean = false,
    oakWidth: Dp = 5.dp,
    elevation: Dp = 10.dp,
    sheen: Float = 1f,
    shadowColor: Color = Color(0xD0010A0D),
    hairline: Color = Color.White.copy(alpha = 0.08f),
    /** v16: true 면 몸통 그라디언트를 완전 불투명(alpha 1)으로 채운다(결과 팝업 카드 뒤 보드 비침 방지). */
    solidBody: Boolean = false,
): Modifier {
    val outerCorner = if (oakRim) corner + oakWidth else corner
    val outerShape = androidx.compose.foundation.shape.RoundedCornerShape(outerCorner)
    return this
        .then(
            if (elevation > 0.dp) {
                Modifier.shadow(
                    elevation = elevation,
                    shape = outerShape,
                    clip = false,
                    ambientColor = shadowColor,
                    spotColor = shadowColor,
                )
            } else Modifier,
        )
        .then(
            Modifier.drawBehind {
                val oak = if (oakRim) oakWidth.toPx() else 0f
                val rOut = outerCorner.toPx()
                if (oak > 0f) {
                    // ---- 오크 나무 테두리 ----
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                GT.OakHi.copy(alpha = 0.95f),
                                GT.OakLight,
                                GT.Oak,
                                GT.OakDark,
                                GT.OakDeep,
                            ),
                            startY = 0f,
                            endY = size.height,
                        ),
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = CornerRadius(rOut),
                    )
                    // 나뭇결
                    for (i in 0 until 4) {
                        val y = size.height * (0.14f + 0.22f * i)
                        drawLine(
                            color = GT.OakDeep.copy(alpha = 0.26f),
                            start = Offset(rOut * 0.8f, y),
                            end = Offset(size.width - rOut * 0.8f, y + sin(i * 1.9f + size.width * 0.01f) * 1.6.dp.toPx()),
                            strokeWidth = 1.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                    // 바깥 하이라이트 + 안쪽 그늘
                    drawRoundRect(
                        color = GT.OakHi.copy(alpha = 0.60f),
                        topLeft = Offset(0.7.dp.toPx(), 0.7.dp.toPx()),
                        size = Size(size.width - 1.4.dp.toPx(), size.height - 1.4.dp.toPx()),
                        cornerRadius = CornerRadius(rOut),
                        style = Stroke(1.1.dp.toPx()),
                    )
                    drawRoundRect(
                        color = Color(0xAA120A04),
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = CornerRadius(rOut),
                        style = Stroke(1.0.dp.toPx()),
                    )
                }
                val tl = Offset(oak, oak)
                val w = size.width - oak * 2f
                val h = size.height - oak * 2f
                if (w <= 0f || h <= 0f) return@drawBehind
                val rIn = corner.toPx()
                // ---- 유리 본체 (호출부가 넘긴 알파를 살려 반투명도를 조절한다) ----
                // v16: solidBody = true 면 바탕을 완전 불투명하게 채운다.
                val topA = if (solidBody) 1f else 0.95f
                val midA = if (solidBody) 1f else 0.95f
                val botA = if (solidBody) 1f else 0.97f
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            top.copy(alpha = (top.alpha * topA).coerceAtMost(1f)),
                            mid.copy(alpha = (mid.alpha * midA).coerceAtMost(1f)),
                            bottom.copy(alpha = (bottom.alpha * botA).coerceAtMost(1f)),
                        ),
                        startY = tl.y,
                        endY = tl.y + h,
                    ),
                    topLeft = tl,
                    size = Size(w, h),
                    cornerRadius = CornerRadius(rIn),
                )
                if (sheen > 0f) {
                    // 왼쪽 위 사선 유리 광택
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.20f * sheen),
                                Color.White.copy(alpha = 0.04f * sheen),
                                Color.Transparent,
                                Color.Transparent,
                            ),
                            start = Offset(tl.x, tl.y),
                            end = Offset(tl.x + w * 0.78f, tl.y + h * 0.55f),
                        ),
                        topLeft = tl,
                        size = Size(w, h),
                        cornerRadius = CornerRadius(rIn),
                    )
                    // 위쪽 가장자리 하이라이트 띠
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.30f * sheen), Color.Transparent),
                            startY = tl.y,
                            endY = tl.y + 14.dp.toPx(),
                        ),
                        topLeft = tl,
                        size = Size(w, h),
                        cornerRadius = CornerRadius(rIn),
                    )
                }
                // ---- 얇은 흰색 하이라이트 테두리 ----
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.82f),
                            Color.White.copy(alpha = 0.18f),
                            accent.copy(alpha = accentAlpha),
                            Color.White.copy(alpha = 0.24f),
                        ),
                        startY = tl.y,
                        endY = tl.y + h,
                    ),
                    topLeft = tl,
                    size = Size(w, h),
                    cornerRadius = CornerRadius(rIn),
                    style = Stroke(1.3.dp.toPx()),
                )
                // 안쪽 이중 헤어라인
                val in2 = 3.dp.toPx()
                val iw = (w - in2 * 2).coerceAtLeast(0f)
                val ih = (h - in2 * 2).coerceAtLeast(0f)
                if (iw > 0f && ih > 0f) {
                    drawRoundRect(
                        color = hairline,
                        topLeft = Offset(tl.x + in2, tl.y + in2),
                        size = Size(iw, ih),
                        cornerRadius = CornerRadius((rIn - in2).coerceAtLeast(0f)),
                        style = Stroke(1.dp.toPx()),
                    )
                }
            },
        )
}

/** 작은 유리 알약/칩용 — 그림자 없는 가벼운 [glassPanel]. */
fun Modifier.glassChip(
    corner: Dp = 50.dp,
    accent: Color = GT.Accent,
    top: Color = Color(0xFF1B4C57),
    bottom: Color = Color(0xFF0A2A32),
    accentAlpha: Float = 0.55f,
): Modifier = glassPanel(
    corner = corner,
    top = top,
    mid = top,
    bottom = bottom,
    accent = accent,
    accentAlpha = accentAlpha,
    elevation = 0.dp,
    sheen = 0.55f,
)

/**
 * v12 「v2.10 햇살 온실」 반투명 크림 아이보리 / 라이트 프로스트 유리 카드.
 *
 * 기존 어두운 유리 [glassPanel] 위에 크림색(#F6F3E8~#EBF4EE) 유리와 얇은 금빛/황동 하이라이트 테두리,
 * 부드러운 숲그늘 그림자를 입힌다. 글자는 [Sunlit.Ink] / [Sunlit.InkSoft] 로 쓴다.
 */
fun Modifier.creamPanel(
    corner: Dp = 22.dp,
    top: Color = Sunlit.CardTop,
    mid: Color = Sunlit.CardMid,
    bottom: Color = Sunlit.CardBottom,
    accent: Color = Sunlit.Brass,
    accentAlpha: Float = 0.85f,
    oakRim: Boolean = false,
    oakWidth: Dp = 4.dp,
    elevation: Dp = 8.dp,
    sheen: Float = 0.9f,
    /** v16: true 면 카드 바탕을 완전 불투명 크림 유리로 채운다(뒤 퍼즐 보드 비침 방지). */
    solid: Boolean = false,
): Modifier = glassPanel(
    corner = corner,
    top = if (solid) top.copy(alpha = 1f) else top.copy(alpha = 0.94f),
    mid = if (solid) mid.copy(alpha = 1f) else mid.copy(alpha = 0.90f),
    bottom = if (solid) bottom.copy(alpha = 1f) else bottom.copy(alpha = 0.88f),
    accent = accent,
    accentAlpha = accentAlpha,
    oakRim = oakRim,
    oakWidth = oakWidth,
    elevation = elevation,
    sheen = sheen,
    shadowColor = Sunlit.Shadow,
    hairline = Sunlit.Brass.copy(alpha = 0.26f),
    solidBody = solid,
)

/** 작은 크림 유리 알약/칩 — 그림자 없는 가벼운 [creamPanel]. */
fun Modifier.creamChip(
    corner: Dp = 50.dp,
    accent: Color = Sunlit.Brass,
    top: Color = Sunlit.CardTop,
    bottom: Color = Sunlit.CardBottom,
    accentAlpha: Float = 0.70f,
): Modifier = creamPanel(
    corner = corner,
    top = top,
    mid = top,
    bottom = bottom,
    accent = accent,
    accentAlpha = accentAlpha,
    elevation = 0.dp,
    sheen = 0.55f,
)

/**
 * 유리 돔으로 쏟아지는 은은한 빛줄기(God rays).
 * [tint] 색의 사선 빛기둥 여러 개를 아주 옅게 겹쳐 그리고 아주 천천히 흔들린다.
 */
fun DrawScope.drawGodRays(
    w: Float,
    h: Float,
    t: Float,
    tint: Color,
    alpha: Float = 1f,
    rays: Int = 5,
    lean: Float = 0.34f,
) {
    if (alpha <= 0.01f) return
    // v14: 빛줄기마다 Path 두 개를 새로 만들지 않고 한 쌍을 rewind 해 재사용한다(그리기 스레드 전용).
    val p = godRayPathA
    val p2 = godRayPathB
    for (k in 0 until rays) {
        val seed = k * 1.73f
        val x0 = w * (0.06f + 0.19f * k) + sin(t * 0.22f + seed) * w * 0.012f
        val topW = w * (0.055f + 0.022f * ((k * 3) % 3))
        val spread = 1.0f + 0.34f * k * 0.12f
        val x1 = x0 + h * lean * spread
        val shimmer = 0.72f + 0.28f * sin(t * 0.5f + k * 1.4f)
        val a = alpha * shimmer * (if (k % 2 == 0) 0.17f else 0.12f)
        p.rewind()
        p.moveTo(x0, 0f)
        p.lineTo(x0 + topW, 0f)
        p.lineTo(x1 + topW * 1.9f, h)
        p.lineTo(x1, h)
        p.close()
        drawPath(
            path = p,
            brush = Brush.verticalGradient(
                colors = listOf(tint.copy(alpha = a), tint.copy(alpha = a * 0.42f), Color.Transparent),
                startY = 0f,
                endY = h,
            ),
        )
        // 빛줄기 가운데의 더 밝은 심지
        p2.rewind()
        p2.moveTo(x0 + topW * 0.32f, 0f)
        p2.lineTo(x0 + topW * 0.68f, 0f)
        p2.lineTo(x1 + topW * 1.30f, h)
        p2.lineTo(x1 + topW * 0.95f, h)
        p2.close()
        drawPath(
            path = p2,
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = a * 0.42f), Color.Transparent),
                startY = 0f,
                endY = h * 0.85f,
            ),
        )
    }
}

/** 빛줄기 그리기용 재사용 Path — 모든 그리기는 메인 스레드에서 순서대로 일어난다. */
private val godRayPathA = Path()
private val godRayPathB = Path()

/**
 * 온실 화분을 받치는 오크 나무 선반.
 * [topY] 가 선반 위 표면의 높이, [width] 는 선반 가로 길이(가운데 정렬은 호출부에서 [left] 로 지정).
 */
fun DrawScope.drawOakShelf(
    left: Float,
    topY: Float,
    width: Float,
    thickness: Float,
    ambient: Float = 0f,
) {
    val shelfH = thickness * 0.34f
    val frontH = thickness * 0.66f
    val r = CornerRadius(shelfH * 0.5f)
    // 선반 아래 드리우는 그림자
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xCC010A0D), Color.Transparent),
            startY = topY + shelfH * 0.4f,
            endY = topY + thickness + thickness * 0.7f,
        ),
        topLeft = Offset(left + width * 0.02f, topY + shelfH * 0.4f),
        size = Size(width * 0.96f, thickness + thickness * 0.6f),
        cornerRadius = CornerRadius(thickness * 0.4f),
    )
    // 앞면(어두운 오크)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(GT.Oak, GT.OakDark, GT.OakDeep),
            startY = topY + shelfH * 0.5f,
            endY = topY + shelfH + frontH,
        ),
        topLeft = Offset(left, topY + shelfH * 0.35f),
        size = Size(width, shelfH * 0.65f + frontH),
        cornerRadius = CornerRadius(thickness * 0.30f),
    )
    // 윗면(밝은 오크) — 살짝 위에서 본 두께감
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(GT.OakHi.copy(alpha = 0.98f), GT.OakLight, GT.Oak),
            startY = topY,
            endY = topY + shelfH,
        ),
        topLeft = Offset(left, topY),
        size = Size(width, shelfH),
        cornerRadius = r,
    )
    // 나뭇결
    for (i in 0 until 3) {
        val gy = topY + shelfH * (0.30f + 0.22f * i)
        drawLine(
            color = GT.OakDeep.copy(alpha = 0.22f),
            start = Offset(left + width * 0.04f, gy),
            end = Offset(left + width * 0.96f, gy + sin(i * 2.1f + ambient * 0.2f) * shelfH * 0.08f),
            strokeWidth = 1.1.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
    // 앞면 하이라이트와 그늘
    drawRoundRect(
        color = GT.OakHi.copy(alpha = 0.55f),
        topLeft = Offset(left + 1.dp.toPx(), topY + 1.dp.toPx()),
        size = Size(width - 2.dp.toPx(), shelfH - 2.dp.toPx()),
        cornerRadius = r,
        style = Stroke(1.1.dp.toPx()),
    )
    drawRoundRect(
        color = Color(0xAA1A0E06),
        topLeft = Offset(left, topY + shelfH * 0.35f),
        size = Size(width, shelfH * 0.65f + frontH),
        cornerRadius = CornerRadius(thickness * 0.30f),
        style = Stroke(1.dp.toPx()),
    )
    // 앞면 가운데 은은한 빛 반사
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
            startY = topY + shelfH * 0.55f,
            endY = topY + shelfH + frontH,
        ),
        topLeft = Offset(left + width * 0.06f, topY + shelfH * 0.55f),
        size = Size(width * 0.88f, frontH * 0.75f),
    )
    // 양쪽 황동 브래킷(받침)
    for (side in intArrayOf(0, 1)) {
        val bx = if (side == 0) left + width * 0.05f else left + width * 0.95f
        val by = topY + shelfH + frontH * 0.86f
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(GT.GoldLight, GT.Gold, Color(0xFF8A5A16))),
            topLeft = Offset(bx - 7.dp.toPx(), by - 3.dp.toPx()),
            size = Size(14.dp.toPx(), 7.dp.toPx()),
            cornerRadius = CornerRadius(7.dp.toPx()),
        )
        drawCircle(Color(0xFFFFF3C4).copy(alpha = 0.85f), radius = 1.6.dp.toPx(), center = Offset(bx - 2.dp.toPx(), by + 0.4.dp.toPx()))
    }
    // 위쪽 유리 돔에서 내려앉는 빛이 선반 윗면에 맺히는 반짝임
    val tw = 0.5f + 0.5f * sin(ambient * 1.6f)
    rotate(degrees = -18f, pivot = Offset(left + width * 0.30f, topY + shelfH * 0.5f)) {
        drawOval(
            color = Color.White.copy(alpha = 0.22f + 0.10f * tw),
            topLeft = Offset(left + width * 0.16f, topY + shelfH * 0.18f),
            size = Size(width * 0.30f, shelfH * 0.36f),
        )
    }
    // 선반 윗면의 작은 보석 반짝임 두 개
    for (k in 0 until 2) {
        val sx = left + width * (if (k == 0) 0.80f else 0.22f)
        val sy = topY + shelfH * 0.42f
        val s = (2.2f + 1.2f * ((tw + k * 0.5f) % 1f)) * density
        drawPath(starPath(Offset(sx, sy), s * 1.9f, s * 0.45f, points = 4, rotationDeg = 0f), Color.White.copy(alpha = 0.55f * (0.5f + 0.5f * tw)))
    }
}
