package com.glassterra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 별 3개(채움 = 획득)를 그리는 작은 캔버스 — v12 크림 카드 위에서 빛나는 금빛 별. */
@Composable
fun StarRating(stars: Int, starSize: Dp, modifier: Modifier = Modifier, spacing: Dp = 2.dp) {
    Canvas(modifier.size(width = starSize * 3 + spacing * 2, height = starSize)) {
        val r = size.height / 2f
        val step = r * 2f + spacing.toPx()
        for (i in 0 until 3) {
            val c = Offset(r + i * step, r)
            val path = starPath(c, r * 0.95f, r * 0.42f)
            if (i < stars) {
                drawPath(path, Color(0xFFE9B23C))
                drawPath(path, Color(0xFFF9D97E).copy(alpha = 0.95f), style = Stroke(width = r * 0.10f))
            } else {
                drawPath(path, Color(0xFFDCE7DF))
                drawPath(path, Sunlit.Brass.copy(alpha = 0.55f), style = Stroke(width = r * 0.10f))
            }
        }
    }
}
