package com.glassterra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.glassterra.app.game.FrameClock
import kotlin.math.sin

/**
 * 깊은 청록 유리 온실 분위기의 전체 배경.
 * 세로 그라디언트 + 가운데 은은한 청록 빛무리 + 돔 아치 골조 + 떠다니는 빛 입자.
 */
@Composable
fun GreenhouseBackground(clock: FrameClock, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val t = clock.nowMs / 1000f

        drawRect(
            brush = Brush.verticalGradient(
                0f to GT.BgTop,
                0.45f to GT.BgMid,
                0.8f to GT.BgLow,
                1f to GT.BgBottom,
            ),
        )

        // 가운데(온실 돔 안)에서 새어 나오는 빛
        val glowCenter = Offset(w * 0.5f, h * 0.40f)
        val glowR = w * 0.95f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x4430CDBF), Color(0x1F30CDBF), Color.Transparent),
                center = glowCenter,
                radius = glowR,
            ),
            radius = glowR,
            center = glowCenter,
        )

        // 유리 돔으로 쏟아지는 은은한 빛줄기 (v2.2 God rays)
        drawGodRays(w, h, t, Color(0xFFFFE9B0), alpha = 0.55f, rays = 4, lean = 0.27f)

        // 유리 돔 골조 아치 (아주 옅게)
        val archCenter = Offset(w * 0.5f, h * 1.02f)
        for (i in 1..5) {
            drawCircle(
                color = Color(0x1195F4EA),
                radius = w * (0.34f + i * 0.16f),
                center = archCenter,
                style = Stroke(width = 1.2.dp.toPx()),
            )
        }
        // 세로로 길게 뻗은 온실 기둥 느낌의 옅은 빛줄기
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0x14B6FFF4), Color.Transparent),
                startY = 0f,
                endY = h * 0.62f,
            ),
            topLeft = Offset(w * 0.16f, 0f),
            size = androidx.compose.ui.geometry.Size(w * 0.10f, h * 0.62f),
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0x10B6FFF4), Color.Transparent),
                startY = 0f,
                endY = h * 0.52f,
            ),
            topLeft = Offset(w * 0.74f, 0f),
            size = androidx.compose.ui.geometry.Size(w * 0.08f, h * 0.52f),
        )

        // 떠다니는 빛 입자(먼지·반딧불)
        for (i in 0 until 22) {
            val a = i * 2.399963f
            val bx = (sin(a * 3.7f + i * 0.9f) * 0.5f + 0.5f)
            val by = (sin(a * 2.3f + i * 1.37f) * 0.5f + 0.5f)
            val drift = (0.012f + 0.010f * (i % 5))
            val yy = ((by - t * drift + 1f).mod(1f)) * h
            val xx = bx * w + sin(t * 0.45f + i * 1.3f) * w * 0.025f
            val tw = 0.5f + 0.5f * sin(t * (0.6f + 0.13f * (i % 6)) + i * 1.9f)
            val radius = (1.6f + (i % 4) * 0.9f) * density * (0.6f + 0.6f * tw)
            drawCircle(
                color = Color(0xFFC6FFF5).copy(alpha = 0.04f + 0.14f * tw),
                radius = radius,
                center = Offset(xx, yy),
            )
        }
    }
}
