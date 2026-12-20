package com.glassterra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.glassterra.app.game.FrameClock
import kotlin.math.sin

/**
 * GLASS TERRA v2.10 「햇살 온실」 배경 (v12).
 *
 * 비퍼즐 화면(스테이지 선택 · 온실 · 도감) 뒤에 깔리는 화사하고 몽환적인 유리 온실 배경.
 * 따뜻한 에메랄드/세이지 그라디언트 위에 부드러운 햇살 아우라 · 유리 돔 아치 · 빛줄기 ·
 * 떠다니는 빛가루와 꽃잎이 천천히 흔들린다.
 * (퍼즐 화면은 `PuzzleBackdrop` 이 어두운 배경으로 덮으므로 타일 가독성은 그대로다.)
 */
@Composable
fun GreenhouseBackground(clock: FrameClock, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val t = clock.nowMs / 1000f

        // 1) 따뜻한 에메랄드/세이지 온실 그라디언트
        drawRect(
            brush = Brush.verticalGradient(
                0f to Sunlit.BgTop,
                0.38f to Sunlit.BgMid,
                0.74f to Sunlit.BgLow,
                1f to Sunlit.BgBottom,
            ),
        )

        // 2) 위쪽 천창에서 내려앉는 부드러운 햇살 아우라 (크림빛)
        val sunCenter = Offset(w * 0.5f, -h * 0.04f)
        val sunR = w * 1.05f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Sunlit.Sunshine.copy(alpha = 0.92f),
                    Sunlit.Sunshine.copy(alpha = 0.48f),
                    Sunlit.Sunshine.copy(alpha = 0.14f),
                    Color.Transparent,
                ),
                center = sunCenter,
                radius = sunR,
            ),
            radius = sunR,
            center = sunCenter,
            blendMode = BlendMode.Screen,
        )

        // 3) 아래쪽 깊은 잎그늘 (화면 아래로 갈수록 숲속 느낌)
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                0.62f to Color.Transparent,
                1f to Color(0xFF3E8A66).copy(alpha = 0.30f),
            ),
        )
        val shade = Offset(w * 0.5f, h * 1.06f)
        val shadeR = w * 0.90f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Sunlit.LeafDeep.copy(alpha = 0.26f), Color.Transparent),
                center = shade,
                radius = shadeR,
            ),
            radius = shadeR,
            center = shade,
        )

        // 4) 유리 돔으로 쏟아지는 은은한 빛줄기 (v2.2 God rays — 따뜻한 금빛)
        drawGodRays(w, h, t, Sunlit.RayTint, alpha = 0.62f, rays = 5, lean = 0.28f)

        // 5) 유리 돔 골조 아치 (흰빛 유리 프레임 — 아주 옅게)
        val archCenter = Offset(w * 0.5f, h * 1.02f)
        for (i in 1..5) {
            drawCircle(
                color = Sunlit.GlassLine.copy(alpha = 0.20f),
                radius = w * (0.34f + i * 0.16f),
                center = archCenter,
                style = Stroke(width = 1.3.dp.toPx()),
            )
        }
        // 돔에서 내려오는 세로 기둥 프레임 밝은 빛
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                startY = 0f,
                endY = h * 0.60f,
            ),
            topLeft = Offset(w * 0.15f, 0f),
            size = Size(w * 0.075f, h * 0.60f),
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
                startY = 0f,
                endY = h * 0.50f,
            ),
            topLeft = Offset(w * 0.76f, 0f),
            size = Size(w * 0.065f, h * 0.50f),
        )

        // 6) 천천히 흩날리는 꽃잎 (연분홍·크림빛)
        for (i in 0 until 9) {
            val speed = 0.022f + 0.010f * (i % 4)
            val ph = ((t * speed + i * 0.171f) % 1f)
            val sway = sin(t * 0.7f + i * 1.7f)
            val px = (((i * 0.137f + 0.06f) * w + sway * w * 0.07f + ph * w * 0.08f) % w + w) % w
            val py = -h * 0.05f + ph * h * 1.1f
            val fade = sin(ph * Math.PI.toFloat()).coerceIn(0f, 1f)
            val a = fade * 0.42f
            val sz = (3.4f + 2.2f * ((i * 3) % 4) / 3f) * density
            rotate(degrees = t * (22f + (i % 3) * 10f) * (if (i % 2 == 0) 1f else -1f) + i * 47f, pivot = Offset(px, py)) {
                drawOval(
                    color = (if (i % 2 == 0) Sunlit.PetalPink else Sunlit.PetalCream).copy(alpha = a),
                    topLeft = Offset(px - sz, py - sz * 0.46f),
                    size = Size(sz * 2f, sz * 0.92f),
                )
                drawOval(
                    color = Color.White.copy(alpha = a * 0.6f),
                    topLeft = Offset(px - sz * 0.55f, py - sz * 0.20f),
                    size = Size(sz * 1.1f, sz * 0.34f),
                )
            }
        }

        // 7) 떠다니는 빛가루(햇살 먼지·반딧불)
        for (i in 0 until 24) {
            val a = i * 2.399963f
            val bx = (sin(a * 3.7f + i * 0.9f) * 0.5f + 0.5f)
            val by = (sin(a * 2.3f + i * 1.37f) * 0.5f + 0.5f)
            val drift = 0.012f + 0.010f * (i % 5)
            val yy = ((by - t * drift + 1f).mod(1f)) * h
            val xx = bx * w + sin(t * 0.45f + i * 1.3f) * w * 0.025f
            val tw = 0.5f + 0.5f * sin(t * (0.6f + 0.13f * (i % 6)) + i * 1.9f)
            val radius = (1.5f + (i % 4) * 0.8f) * density * (0.6f + 0.6f * tw)
            val col = if (i % 3 == 0) Sunlit.Sunshine else Color.White
            drawCircle(
                color = col.copy(alpha = 0.20f + 0.42f * tw),
                radius = radius * 2.4f,
                center = Offset(xx, yy),
                blendMode = BlendMode.Screen,
            )
            drawCircle(
                color = col.copy(alpha = 0.42f + 0.44f * tw),
                radius = radius,
                center = Offset(xx, yy),
            )
        }
    }
}
