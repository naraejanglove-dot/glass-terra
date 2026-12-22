package com.glassterra.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.glassterra.core.TileColor
import kotlin.math.ceil
import kotlin.math.sin

/**
 * GLASS TERRA v14 — 60fps 최적화용 스프라이트 캐시. (v15: AI 3D 보석 에셋 앞면을 구워 캐시)
 *
 * [drawGemFace]·[drawCellBase] 는 한 번 그릴 때마다 육각 Path 여러 개와 그라디언트·클립·텍스트를
 * 새로 만든다. 보드 30칸이면 프레임당 수백 개의 할당이 생겨 저·중사양 폰에서 GC·드로우 끊김이 난다.
 *
 * 여기서는 칸 반지름 [r]·색·스택 수 조합마다 타일을 작은 [ImageBitmap] 에 **한 번만** 구워 두고,
 * 프레임 루프에서는 `drawImage` 한 번으로 찍는다. (팝 애니메이션의 scale·alpha, 선택 글로우 링과
 * 8~9개 폭발 임박 맥동은 그대로 동적으로 얹는다.)
 *
 * v15 부터 앞면은 `images` 로 만든 AI 보석 에셋([GemAssets])을 육각 클립 안에 구워 넣고,
 * 프리즘 타일도 AI 프리즘 에셋을 [prism] 으로 따로 캐시한다.
 */
class BoardSpriteCache {

    /**
     * 구워 둔 스프라이트. [anchorX]·[anchorY] 는 원래 그리기 중심(center)이 비트맵 안 어디에 있는지다.
     * [rev] 는 스프라이트 세대 번호 — 타일 크기(r)가 바뀌면 이전 세대 캐시를 통째로 비운다.
     */
    class Sprite(val bitmap: ImageBitmap, val anchorX: Float, val anchorY: Float, val rev: Int)

    private val gemSprites = HashMap<Long, Sprite>()
    private val prismSprites = HashMap<Long, Sprite>()
    private val baseSprites = HashMap<Long, Sprite>()
    private val scope = CanvasDrawScope()

    private var rev = 0
    private var bucketR = -1f

    /** 타일 반지름이 눈에 띄게 바뀌면(화면 회전·리사이즈) 이전에 구운 스프라이트를 버린다. */
    private fun ensureBucket(r: Float) {
        if (bucketR <= 0f) {
            bucketR = r
            return
        }
        if (kotlin.math.abs(r - bucketR) > 2f) {
            bucketR = r
            rev++
            gemSprites.clear()
            prismSprites.clear()
            baseSprites.clear()
        }
    }

    private fun gemKey(r: Float, color: TileColor, count: Int, showCount: Boolean): Long {
        val rq = (Math.round(r * 2f).toLong()) and 0xFFFFFFL
        return (rq shl 24) or ((color.ordinal.toLong() and 0xFFL) shl 16) or
            ((count.coerceIn(0, 63).toLong() and 0x3FL) shl 4) or (if (showCount) 1L else 0L)
    }

    private fun baseKey(r: Float): Long = Math.round(r * 2f).toLong()

    /** 유리 타일 스프라이트를 가져오거나 없으면 비트맵에 구워 캐시한다. */
    fun gem(r: Float, color: TileColor, count: Int, showCount: Boolean, density: Density): Sprite {
        ensureBucket(r)
        val key = gemKey(r, color, count, showCount)
        gemSprites[key]?.let { if (it.rev == rev) return it }
        // 색·수량 조합이 많지 않지만 혹시 모를 누적을 막는다.
        if (gemSprites.size > 160) gemSprites.clear()
        val R = r * 0.90f
        val thick = R * (0.09f + 0.27f * (((count - 1).coerceIn(0, 8)) / 8f))
        val left = -(R * 1.14f + 3f)
        val topExt = -(thick * 0.45f + R * 1.04f + 3f)
        val right = R * 1.14f + 3f
        val bottomExt = maxOf(thick * 0.5f + R * 0.13f + R, R + thick * 0.55f) + 3f
        val w = ceil(right - left).toInt().coerceAtLeast(8)
        val h = ceil(bottomExt - topExt).toInt().coerceAtLeast(8)
        val bitmap = ImageBitmap(w, h)
        val anchorX = -left
        val anchorY = -topExt
        val asset = GemAssets.bitmap(color)
        scope.draw(density, LayoutDirection.Ltr, Canvas(bitmap), Size(w.toFloat(), h.toFloat())) {
            translate(left = anchorX, top = anchorY) {
                if (asset != null) {
                    // v15: AI 3D 보석 에셋 앞면 + 스택 옆면 + 수량 배지(정적)를 한 장에 굽는다.
                    drawGemFace(
                        center = Offset.Zero,
                        r = r,
                        color = color,
                        count = count,
                        asset = asset,
                        scale = 1f,
                        alpha = 1f,
                        showCount = showCount,
                    )
                } else {
                    // 에셋을 못 읽은 경우에만 기존 Canvas 벡터 보석으로 폴백
                    drawGemVector(
                        center = Offset.Zero,
                        r = r,
                        color = color,
                        count = count,
                        scale = 1f,
                        alpha = 1f,
                        showCount = showCount,
                        glow = 0f,
                        ambient = 0f,
                    )
                }
            }
        }
        val sprite = Sprite(bitmap, anchorX, anchorY, rev)
        gemSprites[key] = sprite
        return sprite
    }

    private fun prismKey(r: Float): Long = Math.round(r * 2f).toLong()

    /** v15: AI 프리즘 보석 에셋 스프라이트(반지름 r 당 하나). */
    fun prism(r: Float, density: Density): Sprite {
        ensureBucket(r)
        val key = prismKey(r)
        prismSprites[key]?.let { if (it.rev == rev) return it }
        if (prismSprites.size > 32) prismSprites.clear()
        val R = r * 0.90f
        val thick = R * 0.14f
        val left = -(R * 1.14f + 3f)
        val topExt = -(thick * 0.45f + R * 1.04f + 3f)
        val right = R * 1.14f + 3f
        val bottomExt = maxOf(thick * 0.5f + R * 0.13f + R, R + thick * 0.55f) + 3f
        val w = ceil(right - left).toInt().coerceAtLeast(8)
        val h = ceil(bottomExt - topExt).toInt().coerceAtLeast(8)
        val bitmap = ImageBitmap(w, h)
        val anchorX = -left
        val anchorY = -topExt
        val asset = GemAssets.prism()
        scope.draw(density, LayoutDirection.Ltr, Canvas(bitmap), Size(w.toFloat(), h.toFloat())) {
            translate(left = anchorX, top = anchorY) {
                if (asset != null) {
                    drawPrismFace(center = Offset.Zero, r = r, asset = asset, scale = 1f, alpha = 1f)
                } else {
                    drawPrismGemVector(center = Offset.Zero, r = r, scale = 1f, alpha = 1f, glow = 0f, ambient = 0f)
                }
            }
        }
        val sprite = Sprite(bitmap, anchorX, anchorY, rev)
        prismSprites[key] = sprite
        return sprite
    }

    /** 빈 칸 유리 패드 스프라이트(반지름 r 당 하나). */
    fun cellBase(r: Float, density: Density): Sprite {
        ensureBucket(r)
        val key = baseKey(r)
        baseSprites[key]?.let { if (it.rev == rev) return it }
        val rad = r * 0.93f
        val pad = rad + 3f * density.density
        val sizePx = ceil(pad * 2f).toInt().coerceAtLeast(8)
        val bitmap = ImageBitmap(sizePx, sizePx)
        val anchor = sizePx / 2f
        scope.draw(density, LayoutDirection.Ltr, Canvas(bitmap), Size(sizePx.toFloat(), sizePx.toFloat())) {
            translate(left = anchor, top = anchor) {
                drawCellBase(center = Offset.Zero, r = r, emphasized = false, ambient = 0f)
            }
        }
        val sprite = Sprite(bitmap, anchor, anchor, rev)
        baseSprites[key] = sprite
        return sprite
    }
}

/**
 * 캐시된 스프라이트로 유리 타일을 그린다. [drawGem] 과 같은 파라미터를 받되
 * scale·alpha 는 `drawImage` 변환으로, glow 링은 동적으로 얹는다.
 */
fun DrawScope.drawCachedGem(
    cache: BoardSpriteCache,
    center: Offset,
    r: Float,
    color: TileColor,
    count: Int,
    scale: Float = 1f,
    alpha: Float = 1f,
    showCount: Boolean = true,
    glow: Float = 0f,
    glowColor: Color = color.palette().glow,
    @Suppress("UNUSED_PARAMETER") ambient: Float = 0f,
) {
    if (alpha <= 0.01f) return
    val sp = cache.gem(r, color, count, showCount, this)
    val topLeft = Offset(center.x - sp.anchorX, center.y - sp.anchorY)
    if (scale != 1f) {
        scale(scale, pivot = center) {
            drawImage(sp.bitmap, topLeft = topLeft, alpha = alpha.coerceIn(0f, 1f))
        }
    } else {
        drawImage(sp.bitmap, topLeft = topLeft, alpha = alpha.coerceIn(0f, 1f))
    }
    if (glow > 0f) {
        val R = r * 0.90f * scale
        val thick = R * (0.09f + 0.27f * (((count - 1).coerceIn(0, 8)) / 8f))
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
    // v15: 8~9개 폭발 임박 맥동(외곽 링·숫자 배지 테두리 광채)을 스프라이트 위에 동적으로 얹는다.
    drawGemUrgentPulse(center, r, color, count, scale, alpha, ambient)
}

/** v15: 캐시된 프리즘 스프라이트 + 무지갯빛 동적 링. */
fun DrawScope.drawCachedPrism(
    cache: BoardSpriteCache,
    center: Offset,
    r: Float,
    scale: Float = 1f,
    alpha: Float = 1f,
    glow: Float = 0f,
    ambient: Float = 0f,
) {
    if (alpha <= 0.01f) return
    val sp = cache.prism(r, this)
    val topLeft = Offset(center.x - sp.anchorX, center.y - sp.anchorY)
    if (scale != 1f) {
        scale(scale, pivot = center) {
            drawImage(sp.bitmap, topLeft = topLeft, alpha = alpha.coerceIn(0f, 1f))
        }
    } else {
        drawImage(sp.bitmap, topLeft = topLeft, alpha = alpha.coerceIn(0f, 1f))
    }
    drawPrismShimmer(center, r, scale, alpha, glow, ambient)
}

/** 캐시된 스프라이트로 빈 칸 유리 패드를 그리고, 강조 칸이면 맥동하는 청록 림을 얹는다. */
fun DrawScope.drawCachedCellBase(
    cache: BoardSpriteCache,
    center: Offset,
    r: Float,
    emphasized: Boolean = false,
    ambient: Float = 0f,
) {
    val sp = cache.cellBase(r, this)
    drawImage(sp.bitmap, topLeft = Offset(center.x - sp.anchorX, center.y - sp.anchorY))
    if (emphasized) {
        val rad = r * 0.93f
        val pulse = 0.58f + 0.22f * sin(ambient * 4.0f)
        drawPath(
            path = hexPath(center, rad * 0.975f),
            color = Color.White.copy(alpha = 0.90f),
            style = Stroke(width = 2.6.dp.toPx(), join = StrokeJoin.Round),
        )
        drawPath(
            path = hexPath(center, rad * 0.975f),
            color = R2.EmeraldBright.copy(alpha = pulse),
            style = Stroke(width = 2.2.dp.toPx(), join = StrokeJoin.Round),
        )
    }
}
