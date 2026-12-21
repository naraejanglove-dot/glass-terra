package com.glassterra.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.glassterra.core.TileColor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * GLASS TERRA v15 — AI 3D 보석 타일 렌더러.
 *
 * - 앞면: `images` 로 만든 육각 보석 에셋(`gem_{coral,mint,blue,gold,prism}.webp`)을 육각 클립 안에
 *   그대로 얹고, 유리 하이라이트 오버레이·테두리 림만 Canvas 로 살짝 덧칠한다.
 * - 옆면(스택 두께): 수량 1~9 에 따라 두꺼워지는 유리 벽과 층 흔적은 기존 Canvas 벡터를 유지한다.
 * - 수량 배지: 어두운 원판 + 흰 숫자 + 모서리 문양 배지를 보석 위에 선명하게 얹는다.
 * - 폭발 임박(8~9개): 배지 림을 따뜻한 금빛으로 바꾸고 [drawGemUrgentPulse] 가 외곽 링·배지 테두리를
 *   맥동시킨다(스프라이트에는 굽지 않고 프레임마다 동적으로 얹어 60fps 부담을 낮춘다).
 * - 에셋이 아직 없으면 기존 Canvas 벡터 보석([drawGemVector])으로 자동 폴백한다.
 */

/** 에셋 캔버스(512x512) 안에서 보석이 차지하는 세로 비율 — `tools/gem_cutout.py` 의 PAD 0.012 와 짝. */
private const val GEM_ASSET_CONTENT = 1f - 2f * 0.012f

/** 폭발까지 한 칸 남았는지(8~9개) — 배지 림 강조·맥동 표시 대상. */
fun gemIsExplosionImminent(count: Int): Boolean = count >= 8

/** 폭발 임박 맥동 세기 0..1 (8개 0.55, 9개 1.0) — 9개에 가까울수록 더 빠르고 밝게 맥동한다. */
fun gemUrgentIntensity(count: Int): Float = when {
    count < 8 -> 0f
    count == 8 -> 0.55f
    else -> 1f
}

private fun shadeGem(c: Color, f: Float): Color = lerp(c, Color(0xFF041014), f.coerceIn(0f, 1f))

private fun lightenGem(c: Color, f: Float): Color = lerp(c, Color.White, f.coerceIn(0f, 1f))

/** 밝은 색 위에서도 보이도록 어두운 외곽선을 먼저 깐 색맹 보조 문양. */
private fun DrawScope.drawPatternGlyphOutlined(
    color: TileColor,
    center: Offset,
    size: Float,
    tint: Color,
    outline: Color,
    stroke: Float,
    outlineStroke: Float,
) {
    if (color == TileColor.GOLD) {
        val o = 1.20f
        drawPath(starPath(center, size * 0.86f * o, size * 0.38f * o), outline)
        drawPath(starPath(center, size * 0.86f, size * 0.38f), tint)
    } else {
        drawPatternGlyph(color, center, size, outline, stroke = outlineStroke)
        drawPatternGlyph(color, center, size, tint, stroke = stroke)
    }
}

/**
 * 보석 앞면 + 스택 옆면 + 수량 배지(정적 부분). [BoardSpriteCache] 가 스프라이트로 굽는 단위이자
 * 캐시 없이 바로 부를 때([drawGem]) 쓰는 몸통. 동적 광채(선택 글로우·8~9 맥동)는 넣지 않는다.
 */
fun DrawScope.drawGemFace(
    center: Offset,
    r: Float,
    color: TileColor,
    count: Int,
    asset: ImageBitmap,
    scale: Float = 1f,
    alpha: Float = 1f,
    showCount: Boolean = true,
) {
    if (alpha <= 0.01f) return
    val pal = color.palette()
    val R = r * 0.90f * scale
    val level = ((count - 1).coerceIn(0, 8)) / 8f
    val thick = R * (0.09f + 0.27f * level)
    val top = Offset(center.x, center.y - thick * 0.45f)

    // 부드러운 바닥 그림자
    drawPath(
        path = hexPath(Offset(center.x, center.y + thick * 0.5f + R * 0.13f), R * 1.0f),
        color = Color.Black.copy(alpha = 0.38f * alpha),
    )

    // ---- 옆면(유리 두께): 스택이 높을수록 두껍고 층 흔적이 보인다 ----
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
                shadeGem(pal.main, 0.30f).copy(alpha = 0.94f * alpha),
                shadeGem(pal.dark, 0.46f).copy(alpha = 0.97f * alpha),
            ),
            startY = top.y + R * 0.4f,
            endY = top.y + shift + R,
        ),
    )
    val layers = ((count - 1).coerceIn(0, 8)) / 2
    if (layers >= 1) {
        val minX = v[2].x
        val maxX = v[4].x
        for (k in 1..layers) {
            val f = k / (layers + 1f)
            val y = top.y + R * 0.62f + shift * f
            val half = (maxX - minX) * (0.82f - 0.30f * f)
            drawLine(
                color = lightenGem(pal.light, 0.2f).copy(alpha = 0.30f * alpha),
                start = Offset(top.x - half, y),
                end = Offset(top.x + half, y),
                strokeWidth = (R * 0.035f).coerceAtLeast(1.1f),
                cap = StrokeCap.Round,
            )
        }
    }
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
    drawLine(
        color = lightenGem(pal.light, 0.35f).copy(alpha = (0.30f + 0.25f * level) * alpha),
        start = Offset(v[4].x + R * 0.05f, v[4].y + shift - R * 0.03f),
        end = Offset(v[3].x, v[3].y + shift - R * 0.03f),
        strokeWidth = (R * 0.05f).coerceAtLeast(1.2f),
        cap = StrokeCap.Round,
    )
    drawLine(
        color = lightenGem(pal.main, 0.30f).copy(alpha = (0.22f + 0.20f * level) * alpha),
        start = Offset(v[3].x, v[3].y + shift - R * 0.03f),
        end = Offset(v[2].x - R * 0.05f, v[2].y + shift - R * 0.03f),
        strokeWidth = (R * 0.045f).coerceAtLeast(1.1f),
        cap = StrokeCap.Round,
    )

    // ---- 앞면: AI 3D 보석 에셋 (육각 클립 안에 꽉 차게) ----
    val clipHex = hexPath(top, R * 1.02f)
    val topPath = hexPath(top, R)
    val sidePx = 2f * R / GEM_ASSET_CONTENT
    val dstPx = sidePx.roundToInt().coerceAtLeast(4)
    val dstX = (top.x - sidePx * 0.5f).roundToInt()
    val dstY = (top.y - sidePx * 0.5f).roundToInt()
    clipPath(clipHex) {
        drawImage(
            image = asset,
            dstOffset = IntOffset(dstX, dstY),
            dstSize = IntSize(dstPx, dstPx),
            alpha = alpha.coerceIn(0f, 1f),
            filterQuality = FilterQuality.High,
        )
        // 유리 하이라이트 오버레이 ① 왼쪽 위 사선 광택
        drawPath(
            path = topPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.22f * alpha),
                    Color.White.copy(alpha = 0.05f * alpha),
                    Color.Transparent,
                ),
                start = Offset(top.x - R * 0.9f, top.y - R),
                end = Offset(top.x + R * 0.25f, top.y + R * 0.35f),
            ),
        )
        // 유리 하이라이트 오버레이 ② 아래쪽 깊은 그늘(보석이 볼록해 보이게)
        drawPath(
            path = topPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color.Transparent, pal.dark.copy(alpha = 0.20f * alpha)),
                startY = top.y - R * 0.2f,
                endY = top.y + R,
            ),
        )
        // ③ 왼쪽 위 작은 스페큘러 반짝임
        drawCircle(
            color = Color.White.copy(alpha = 0.55f * alpha),
            radius = R * 0.055f,
            center = Offset(top.x - R * 0.36f, top.y - R * 0.46f),
        )
    }
    // 바깥 테두리: 어두운 외곽선 + 밝은 유리 림
    drawPath(
        path = topPath,
        color = Color(0xFF031216).copy(alpha = 0.55f * alpha),
        style = Stroke(width = 2.0.dp.toPx(), join = StrokeJoin.Round),
    )
    drawPath(
        path = topPath,
        color = lightenGem(pal.light, 0.36f).copy(alpha = 0.60f * alpha),
        style = Stroke(width = 1.0.dp.toPx(), join = StrokeJoin.Round),
    )

    // ---- 수량 배지 / 트레이 문양 ----
    if (showCount) {
        val urgent = gemIsExplosionImminent(count)
        val rimCol = if (urgent) Color(0xFFFFE08A) else pal.light
        val discR = R * (if (urgent) 0.50f else 0.455f)
        // 숫자 뒤 옅은 색맹 보조 문양
        drawPatternGlyph(
            color = color,
            center = Offset(top.x, top.y),
            size = R * 0.74f,
            tint = Color.White.copy(alpha = 0.18f * alpha),
        )
        // 어두운 원판 (보석 면 위에서도 숫자 가독성 최우선)
        drawCircle(
            color = Color(0xFF03141A).copy(alpha = 0.34f * alpha),
            radius = discR * 1.14f,
            center = top,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF10343C).copy(alpha = 0.86f * alpha),
                    Color(0xFF03141A).copy(alpha = 0.80f * alpha),
                ),
                center = Offset(top.x, top.y - discR * 0.20f),
                radius = discR * 1.30f,
            ),
            radius = discR,
            center = top,
        )
        // 배지 림: 8~9개는 더 두껍고 따뜻한 금빛으로 폭발 임박을 알린다
        drawCircle(
            color = rimCol.copy(alpha = (if (urgent) 0.95f else 0.72f) * alpha),
            radius = discR,
            center = top,
            style = Stroke(width = R * (if (urgent) 0.085f else 0.055f)),
        )
        // 수량 숫자
        drawOutlinedText(
            text = count.toString(),
            cx = top.x,
            cy = top.y,
            sizePx = R * (if (urgent) 1.02f else 0.94f),
            fill = Color.White.copy(alpha = alpha),
            stroke = Color(0xF0031218).copy(alpha = 0.94f * alpha),
            strokeWidthPx = R * 0.18f,
        )
        // 모서리 배지 (색맹 보조 아이콘)
        val badge = Offset(top.x + R * 0.51f, top.y - R * 0.48f)
        drawCircle(color = Color(0xFF03141A).copy(alpha = 0.74f * alpha), radius = R * 0.265f, center = badge)
        drawCircle(
            color = rimCol.copy(alpha = 0.90f * alpha),
            radius = R * 0.265f,
            center = badge,
            style = Stroke(width = R * 0.055f),
        )
        drawPatternGlyph(
            color = color,
            center = badge,
            size = R * 0.24f,
            tint = Color.White.copy(alpha = 0.96f * alpha),
            stroke = R * 0.062f,
        )
    } else {
        // 트레이 타일: 보석 면 위에서도 읽히도록 어두운 외곽선을 깐 큰 문양
        val glyphCenter = Offset(top.x, top.y)
        drawPatternGlyphOutlined(
            color = color,
            center = glyphCenter,
            size = R * 0.56f,
            tint = Color.White.copy(alpha = 0.92f * alpha),
            outline = Color(0xFF03141A).copy(alpha = 0.46f * alpha),
            stroke = R * 0.13f,
            outlineStroke = R * 0.21f,
        )
    }
}

/**
 * 폭발 임박(8~9개) 맥동 — 스프라이트 위에 프레임마다 얹는 동적 링·배지 테두리 광채.
 * 가산광(Plus)이라 어두운 보드에서도 반짝인다.
 */
fun DrawScope.drawGemUrgentPulse(
    center: Offset,
    r: Float,
    color: TileColor,
    count: Int,
    scale: Float = 1f,
    alpha: Float = 1f,
    ambient: Float = 0f,
) {
    val intensity = gemUrgentIntensity(count)
    if (intensity <= 0f || alpha <= 0.01f) return
    val pal = color.palette()
    val R = r * 0.90f * scale
    val level = ((count - 1).coerceIn(0, 8)) / 8f
    val thick = R * (0.09f + 0.27f * level)
    val top = Offset(center.x, center.y - thick * 0.45f)
    val speed = 7.0f + 4.0f * intensity
    val pulse = 0.5f + 0.5f * sin(ambient * speed + center.x * 0.021f + center.y * 0.013f)
    val heat = if (count >= 9) Color(0xFFFFF1B8) else lightenGem(pal.light, 0.25f)
    val a = alpha.coerceIn(0f, 1f)

    // 1) 외곽 육각 링이 호흡하듯 번쩍인다
    drawPath(
        path = hexPath(top, R * (1.05f + 0.02f * pulse)),
        color = heat.copy(alpha = (0.30f + 0.55f * intensity * pulse) * a),
        style = Stroke(width = 2.6.dp.toPx(), join = StrokeJoin.Round),
        blendMode = BlendMode.Plus,
    )
    drawPath(
        path = hexPath(top, R * (1.13f + 0.03f * pulse)),
        color = heat.copy(alpha = (0.10f + 0.30f * intensity * pulse) * a),
        style = Stroke(width = 2.2.dp.toPx(), join = StrokeJoin.Round),
        blendMode = BlendMode.Plus,
    )
    // 2) 숫자 배지 테두리 광채
    drawCircle(
        color = heat.copy(alpha = (0.20f + 0.55f * intensity * pulse) * a),
        radius = R * (0.60f + 0.05f * pulse),
        center = top,
        style = Stroke(width = R * 0.075f),
        blendMode = BlendMode.Plus,
    )
    // 3) 9개는 보석 전체가 은은하게 달아오른다
    if (count >= 9) {
        drawCircle(
            color = heat.copy(alpha = (0.06f + 0.16f * pulse) * a),
            radius = R * 0.94f,
            center = top,
            blendMode = BlendMode.Plus,
        )
    }
}

/** 선택 글로우 링(기존 규약) — 스프라이트 위에 동적으로 얹는다. */
private fun DrawScope.drawGemGlowRing(
    center: Offset,
    r: Float,
    color: TileColor,
    count: Int,
    scale: Float,
    glow: Float,
    glowColor: Color,
) {
    if (glow <= 0f) return
    val R = r * 0.90f * scale
    val level = ((count - 1).coerceIn(0, 8)) / 8f
    val thick = R * (0.09f + 0.27f * level)
    val top = Offset(center.x, center.y - thick * 0.45f)
    val g = glow.coerceIn(0f, 1f)
    drawPath(
        path = hexPath(top, R * 1.04f),
        color = glowColor.copy(alpha = 0.78f * g),
        style = Stroke(width = 3.2.dp.toPx()),
    )
    drawPath(
        path = hexPath(top, R * 1.12f),
        color = glowColor.copy(alpha = 0.28f * g),
        style = Stroke(width = 2.0.dp.toPx()),
    )
}

/**
 * 3D 보석 타일 하나를 바로 그린다(캐시 없이: 드래그 고스트·도감/설명 시트·색 선택 팝업 등).
 * 보드·트레이는 [BoardSpriteCache] 를 거쳐 구워 둔 스프라이트로 그린다.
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
    val asset = GemAssets.bitmap(color)
    if (asset == null) {
        drawGemVector(center, r, color, count, scale, alpha, showCount, glow, glowColor, ambient)
        return
    }
    drawGemFace(center, r, color, count, asset, scale, alpha, showCount)
    drawGemGlowRing(center, r, color, count, scale, glow, glowColor)
    drawGemUrgentPulse(center, r, color, count, scale, alpha, ambient)
}

// ---------------------------------------------------------------------------
// 프리즘(특수 유리) 보석 — AI 프리즘 에셋 + 동적 무지갯빛 링
// ---------------------------------------------------------------------------

/** 프리즘 보석 정적 부분(에셋 + 스택 옆면 + 글리터 별). 스프라이트 굽기용. */
fun DrawScope.drawPrismFace(
    center: Offset,
    r: Float,
    asset: ImageBitmap,
    scale: Float = 1f,
    alpha: Float = 1f,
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
    drawPath(
        path = side,
        brush = Brush.verticalGradient(
            listOf(Color(0xFF6F7FB8).copy(alpha = 0.9f * alpha), Color(0xFF2B3468).copy(alpha = 0.95f * alpha)),
        ),
    )

    val clipHex = hexPath(top, R * 1.02f)
    val topPath = hexPath(top, R)
    val sidePx = 2f * R / GEM_ASSET_CONTENT
    val dstPx = sidePx.roundToInt().coerceAtLeast(4)
    val dstX = (top.x - sidePx * 0.5f).roundToInt()
    val dstY = (top.y - sidePx * 0.5f).roundToInt()
    clipPath(clipHex) {
        drawImage(
            image = asset,
            dstOffset = IntOffset(dstX, dstY),
            dstSize = IntSize(dstPx, dstPx),
            alpha = alpha.coerceIn(0f, 1f),
            filterQuality = FilterQuality.High,
        )
        // 유리 광택 사선
        drawPath(
            path = topPath,
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.24f * alpha), Color.Transparent),
                start = Offset(top.x - R * 0.9f, top.y - R),
                end = Offset(top.x + R * 0.2f, top.y + R * 0.3f),
            ),
        )
    }
    // 글리터 별 반짝임 두 개(정적으로 구워 캐시)
    drawPath(
        path = starPath(Offset(top.x + R * 0.34f, top.y - R * 0.40f), R * 0.20f, R * 0.05f, points = 4, rotationDeg = 0f),
        color = Color.White.copy(alpha = 0.85f * alpha),
    )
    drawPath(
        path = starPath(Offset(top.x - R * 0.40f, top.y + R * 0.14f), R * 0.13f, R * 0.035f, points = 4, rotationDeg = 0f),
        color = Color(0xFFFFF3C8).copy(alpha = 0.80f * alpha),
    )
    drawPath(topPath, color = Color(0xFF1B1E44).copy(alpha = 0.55f * alpha), style = Stroke(width = 2.2.dp.toPx()))
    drawPath(topPath, color = Color.White.copy(alpha = 0.80f * alpha), style = Stroke(width = 1.1.dp.toPx()))
}

/** 프리즘 전용 동적 빛 — 은은한 무지갯빛 링이 색을 바꿔 가며 돈다(가산광). */
fun DrawScope.drawPrismShimmer(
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
    val a = alpha.coerceIn(0f, 1f)
    val phase = ((ambient * 1.4f).toInt() % 3 + 3) % 3
    val rainbow = when (phase) {
        0 -> Color(0xFFFFB3D1)
        1 -> Color(0xFFB8F2FF)
        else -> Color(0xFFFFF0A8)
    }
    val pulse = 0.5f + 0.5f * sin(ambient * 4.2f)
    drawPath(
        path = hexPath(top, R * 1.06f),
        color = rainbow.copy(alpha = (0.30f + 0.30f * pulse) * a),
        style = Stroke(width = 2.2.dp.toPx(), join = StrokeJoin.Round),
        blendMode = BlendMode.Plus,
    )
    if (glow > 0f) {
        val g = glow.coerceIn(0f, 1f)
        drawPath(
            path = hexPath(top, R * 1.04f),
            color = Color(0xFFFFF3C8).copy(alpha = 0.80f * g),
            style = Stroke(width = 3.2.dp.toPx()),
        )
        drawPath(
            path = hexPath(top, R * 1.12f),
            color = Color(0xFFFFF3C8).copy(alpha = 0.28f * g),
            style = Stroke(width = 2.0.dp.toPx()),
        )
    }
}

/** 프리즘 보석을 바로 그린다(캐시 없이: 드래그 고스트 등). */
fun DrawScope.drawPrismGem(
    center: Offset,
    r: Float,
    scale: Float = 1f,
    alpha: Float = 1f,
    glow: Float = 0f,
    ambient: Float = 0f,
) {
    if (alpha <= 0.01f) return
    val asset = GemAssets.prism()
    if (asset == null) {
        drawPrismGemVector(center, r, scale, alpha, glow, ambient)
        return
    }
    drawPrismFace(center, r, asset, scale, alpha)
    drawPrismShimmer(center, r, scale, alpha, glow, ambient)
}

