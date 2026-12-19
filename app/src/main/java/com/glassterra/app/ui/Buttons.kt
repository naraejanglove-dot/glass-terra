package com.glassterra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class IconKind { BACK, SOUND_ON, SOUND_OFF, VIBE_ON, VIBE_OFF, RESTART }

/** 상단 바·팝업에 쓰는 작은 유리 버튼(아이콘은 직접 그린다). */
@Composable
fun GlassIconButton(
    icon: IconKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    highlighted: Boolean = true,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(if (highlighted) Color(0xFF113841) else Color(0xFF0A242A))
            .border(1.dp, GT.Line.copy(alpha = if (highlighted) 0.50f else 0.22f), shape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .padding(size * 0.20f),
        ) {
            val w = this.size.width
            val h = this.size.height
            val stroke = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val tint = if (highlighted) GT.Text else GT.TextDim.copy(alpha = 0.6f)
            fun p(x: Float, y: Float) = Offset(x * w, y * h)
            when (icon) {
                IconKind.BACK -> {
                    val path = Path().apply {
                        moveTo(0.64f * w, 0.20f * h)
                        lineTo(0.34f * w, 0.50f * h)
                        lineTo(0.64f * w, 0.80f * h)
                    }
                    drawPath(path, tint, style = stroke)
                }

                IconKind.SOUND_ON, IconKind.SOUND_OFF -> {
                    val on = icon == IconKind.SOUND_ON
                    val body = Path().apply {
                        moveTo(0.12f * w, 0.39f * h)
                        lineTo(0.30f * w, 0.39f * h)
                        lineTo(0.50f * w, 0.20f * h)
                        lineTo(0.50f * w, 0.80f * h)
                        lineTo(0.30f * w, 0.61f * h)
                        lineTo(0.12f * w, 0.61f * h)
                        close()
                    }
                    drawPath(body, tint.copy(alpha = if (on) 1f else 0.55f))
                    if (on) {
                        drawArc(
                            color = tint,
                            startAngle = -52f,
                            sweepAngle = 104f,
                            useCenter = false,
                            topLeft = p(0.36f, 0.30f),
                            size = Size(0.34f * w, 0.40f * h),
                            style = Stroke(width = w * 0.10f, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = tint,
                            startAngle = -52f,
                            sweepAngle = 104f,
                            useCenter = false,
                            topLeft = p(0.36f, 0.14f),
                            size = Size(0.56f * w, 0.72f * h),
                            style = Stroke(width = w * 0.10f, cap = StrokeCap.Round),
                        )
                    } else {
                        drawLine(
                            color = GT.Warning,
                            start = p(0.20f, 0.20f),
                            end = p(0.84f, 0.84f),
                            strokeWidth = w * 0.13f,
                            cap = StrokeCap.Round,
                        )
                    }
                }

                IconKind.VIBE_ON, IconKind.VIBE_OFF -> {
                    val on = icon == IconKind.VIBE_ON
                    val alpha = if (on) 1f else 0.55f
                    drawRoundRect(
                        color = tint.copy(alpha = alpha),
                        topLeft = p(0.36f, 0.14f),
                        size = Size(0.28f * w, 0.72f * h),
                        cornerRadius = CornerRadius(w * 0.07f),
                        style = Stroke(width = w * 0.09f),
                    )
                    if (on) {
                        drawArc(
                            color = tint,
                            startAngle = 120f,
                            sweepAngle = 120f,
                            useCenter = false,
                            topLeft = p(0.02f, 0.30f),
                            size = Size(0.36f * w, 0.40f * h),
                            style = Stroke(width = w * 0.09f, cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = tint,
                            startAngle = -60f,
                            sweepAngle = 120f,
                            useCenter = false,
                            topLeft = p(0.62f, 0.30f),
                            size = Size(0.36f * w, 0.40f * h),
                            style = Stroke(width = w * 0.09f, cap = StrokeCap.Round),
                        )
                    } else {
                        drawLine(
                            color = GT.Warning,
                            start = p(0.16f, 0.18f),
                            end = p(0.84f, 0.84f),
                            strokeWidth = w * 0.13f,
                            cap = StrokeCap.Round,
                        )
                    }
                }

                IconKind.RESTART -> {
                    drawArc(
                        color = tint,
                        startAngle = -62f,
                        sweepAngle = 296f,
                        useCenter = false,
                        topLeft = p(0.20f, 0.20f),
                        size = Size(0.60f * w, 0.60f * h),
                        style = Stroke(width = w * 0.12f, cap = StrokeCap.Round),
                    )
                    val head = Path().apply {
                        moveTo(0.56f * w, 0.08f * h)
                        lineTo(0.84f * w, 0.24f * h)
                        lineTo(0.56f * w, 0.40f * h)
                        close()
                    }
                    drawPath(head, tint)
                }
            }
        }
    }
}

/** 유리 테마 기본 버튼. primary 는 청록 그라디언트, 아니면 어두운 유리. */
@Composable
fun GlassButton(
    text: String,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    sub: String? = null,
    height: Dp = if (sub != null) 58.dp else 48.dp,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val bg = if (primary) {
        Brush.horizontalGradient(listOf(Color(0xFF39C7BA), Color(0xFF1E8296)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF123C45), Color(0xFF0B2830)))
    }
    val fg = if (primary) Color(0xFF032125) else GT.Text
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(bg)
            .border(
                1.dp,
                if (primary) Color(0xFFA8FAF0).copy(alpha = 0.55f) else GT.Line.copy(alpha = 0.35f),
                shape,
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        if (sub == null) {
            Text(
                text = text,
                color = fg,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text, color = fg, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(sub, color = fg.copy(alpha = 0.78f), fontSize = 11.sp)
            }
        }
    }
}

/** 글자만 있는 작은 보조 버튼(목록으로 등). */
@Composable
fun GlassTextButton(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = GT.TextDim,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** 값 표시용 작은 유리 알약(물방울·씨앗 등). */
@Composable
fun StatPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF0B2B33))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}
