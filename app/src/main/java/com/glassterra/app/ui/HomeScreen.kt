package com.glassterra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 홈 하단 탭: 퍼즐 · 온실(햇살·가을·달빛·겨울) · 도감. */
enum class HomeTab(val label: String) {
    PUZZLE("퍼즐"),
    GREENHOUSE("온실"),
    CODEX("도감"),
}

/** 홈 화면 껍데기: 탭 내용 + 하단 유리 내비게이션 바. */
@Composable
fun HomeScreen(
    tab: HomeTab,
    onTabChange: (HomeTab) -> Unit,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            content()
        }
        HomeNavBar(tab = tab, onTabChange = onTabChange)
    }
}

@Composable
private fun HomeNavBar(tab: HomeTab, onTabChange: (HomeTab) -> Unit) {
    val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    // v12 v2.10 햇살 온실: 반투명 크림 유리 바 + 황동(금빛) 상단 레일
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFBFFFDF6),
                        Color(0xF7F3FAF0),
                        Color(0xF3E2F0E7),
                    ),
                ),
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Sunlit.BrassHi, Sunlit.Brass, Sunlit.BrassDeep),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.75f)),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (t in HomeTab.entries) {
                val selected = t == tab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (selected) {
                                Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xFFFFFCF0), Color(0xFFE4F4E8)),
                                        ),
                                    )
                                    .border(1.2.dp, Sunlit.Brass.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                            } else Modifier.clip(RoundedCornerShape(16.dp))
                        )
                        .clickable { if (!selected) onTabChange(t) }
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Canvas(Modifier.size(24.dp)) {
                        val w = size.width
                        val h = size.height
                        val tint = if (selected) Sunlit.Emerald else Sunlit.InkSoft.copy(alpha = 0.80f)
                        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        when (t) {
                            HomeTab.PUZZLE -> {
                                // 육각 퍼즐 조각
                                val pts = Array(6) { k ->
                                    val ang = Math.toRadians(60.0 * k - 90.0)
                                    Offset(w * 0.5f + (Math.cos(ang) * w * 0.36f).toFloat(), h * 0.5f + (Math.sin(ang) * h * 0.36f).toFloat())
                                }
                                val p = Path().apply {
                                    moveTo(pts[0].x, pts[0].y)
                                    for (k in 1 until 6) lineTo(pts[k].x, pts[k].y)
                                    close()
                                }
                                drawPath(p, tint.copy(alpha = 0.20f))
                                drawPath(p, tint, style = stroke)
                                drawCircle(tint, radius = w * 0.09f, center = Offset(w * 0.5f, h * 0.5f))
                            }

                            HomeTab.GREENHOUSE -> {
                                // 잎사귀 + 새싹
                                val leaf = Path().apply {
                                    moveTo(w * 0.20f, h * 0.78f)
                                    cubicTo(w * 0.18f, h * 0.30f, w * 0.55f, h * 0.14f, w * 0.84f, h * 0.16f)
                                    cubicTo(w * 0.82f, h * 0.52f, w * 0.66f, h * 0.82f, w * 0.20f, h * 0.78f)
                                    close()
                                }
                                drawPath(leaf, tint.copy(alpha = 0.18f))
                                drawPath(leaf, tint, style = stroke)
                                drawLine(tint, Offset(w * 0.26f, h * 0.74f), Offset(w * 0.64f, h * 0.38f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                            }

                            HomeTab.CODEX -> {
                                // 펼친 책
                                drawRoundRect(
                                    color = tint,
                                    topLeft = Offset(w * 0.14f, h * 0.20f),
                                    size = Size(w * 0.72f, h * 0.62f),
                                    cornerRadius = CornerRadius(w * 0.08f),
                                    style = stroke,
                                )
                                drawLine(tint, Offset(w * 0.5f, h * 0.20f), Offset(w * 0.5f, h * 0.82f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                                drawLine(tint.copy(alpha = 0.75f), Offset(w * 0.24f, h * 0.38f), Offset(w * 0.40f, h * 0.38f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                                drawLine(tint.copy(alpha = 0.75f), Offset(w * 0.60f, h * 0.38f), Offset(w * 0.76f, h * 0.38f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = t.label,
                        color = if (selected) Sunlit.Ink else Sunlit.InkSoft,
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
