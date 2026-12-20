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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class IconKind {
    BACK, SOUND_ON, SOUND_OFF, MUSIC_ON, MUSIC_OFF, VIBE_ON, VIBE_OFF, RESTART, SETTINGS, TROPHY, HELP,
    // v13: 미니멀 허브·결과 팝업용 아이콘
    ARROW_RIGHT, CLOSE, CALENDAR, GRID, LEAF,
}

/** v14 로비 v2.2 딥그린 유리 + 금빛 테두리 톤의 금색. */
val LobbyGold = Color(0xFFFFD98A)

/** v14 로비 리본·배지의 딥그린 바탕색(반투명). */
val LobbyDeepGreenTop = Color(0xF0245944)
val LobbyDeepGreenBottom = Color(0xF00E3129)
val LobbyCreamText = Color(0xFFFFF6DC)

/** 상단 바·팝업에 쓰는 작은 유리 버튼(아이콘은 직접 그린다). [light] = v2.10 밝은 크림 유리 톤. */
@Composable
fun GlassIconButton(
    icon: IconKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    highlighted: Boolean = true,
    contentDescription: String? = null,
    light: Boolean = true,
    // v13: 허브 보조 버튼처럼 둥근 원형 버튼이 필요할 때
    circle: Boolean = false,
    // v14: 로비 v2.2 톤 — 밝은 흰 카드 대신 반투명 딥그린 유리 + 금빛 테두리
    deepGlass: Boolean = false,
) {
    Box(
        modifier = modifier
            .size(size)
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else Modifier,
            )
            .glassChip(
                corner = if (circle) 50.dp else 12.dp,
                accent = if (deepGlass) {
                    if (highlighted) LobbyGold else Sunlit.Brass.copy(alpha = 0.60f)
                } else if (light) {
                    if (highlighted) Sunlit.Brass else Sunlit.Brass.copy(alpha = 0.55f)
                } else {
                    if (highlighted) GT.Accent else GT.Line
                },
                top = if (deepGlass) {
                    if (highlighted) Color(0xE0205449) else Color(0xD918463E)
                } else if (light) {
                    if (highlighted) Color(0xFFFFFCF2) else Color(0xFFE9F2EA)
                } else {
                    if (highlighted) Color(0xFF1D505C) else Color(0xFF0C2C34)
                },
                bottom = if (deepGlass) {
                    if (highlighted) Color(0xE00C2C25) else Color(0xD9082420)
                } else if (light) {
                    if (highlighted) Color(0xFFE7F3EB) else Color(0xFFD8E8DD)
                } else {
                    if (highlighted) Color(0xFF0B2C35) else Color(0xFF061D23)
                },
                accentAlpha = if (deepGlass) {
                    if (highlighted) 0.95f else 0.55f
                } else {
                    if (highlighted) 0.80f else 0.30f
                },
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .padding(size * if (circle) 0.23f else 0.20f),
        ) {
            val w = this.size.width
            val h = this.size.height
            val stroke = Stroke(width = w * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val tint = if (deepGlass) {
                if (highlighted) Color(0xFFFFF6DC) else Color(0xCCE9F3E4)
            } else if (light) {
                if (highlighted) Sunlit.Ink else Sunlit.InkSoft.copy(alpha = 0.60f)
            } else {
                if (highlighted) GT.Text else GT.TextDim.copy(alpha = 0.6f)
            }
            val offColor = if (deepGlass) Color(0xFFFFB0A0) else if (light) Sunlit.Warning else GT.Warning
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
                            color = offColor,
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
                            color = offColor,
                            start = p(0.16f, 0.18f),
                            end = p(0.84f, 0.84f),
                            strokeWidth = w * 0.13f,
                            cap = StrokeCap.Round,
                        )
                    }
                }

                IconKind.MUSIC_ON, IconKind.MUSIC_OFF -> {
                    val on = icon == IconKind.MUSIC_ON
                    val a = if (on) 1f else 0.5f
                    // 여덟 번째 음표: 기둥 두 개 + 깃발 + 음표 머리 두 개
                    drawLine(tint.copy(alpha = a), p(0.38f, 0.22f), p(0.38f, 0.70f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
                    drawLine(tint.copy(alpha = a), p(0.78f, 0.14f), p(0.78f, 0.62f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
                    drawLine(tint.copy(alpha = a), p(0.38f, 0.22f), p(0.78f, 0.14f), strokeWidth = w * 0.11f, cap = StrokeCap.Round)
                    drawLine(tint.copy(alpha = a), p(0.38f, 0.34f), p(0.78f, 0.26f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                    drawOval(tint.copy(alpha = a), topLeft = p(0.14f, 0.60f), size = Size(0.32f * w, 0.24f * h))
                    drawOval(tint.copy(alpha = a), topLeft = p(0.54f, 0.52f), size = Size(0.32f * w, 0.24f * h))
                    if (!on) {
                        drawLine(
                            color = offColor,
                            start = p(0.16f, 0.18f),
                            end = p(0.86f, 0.84f),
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

                IconKind.SETTINGS -> {
                    // 톱니바퀴: 바깥 링 + 8개 이 + 가운데 구멍
                    val c = Offset(w * 0.5f, h * 0.5f)
                    val ring = w * 0.25f
                    for (k in 0 until 8) {
                        val a = Math.toRadians(k * 45.0)
                        val dx = Math.cos(a).toFloat()
                        val dy = Math.sin(a).toFloat()
                        drawLine(
                            color = tint,
                            start = Offset(c.x + dx * ring, c.y + dy * ring),
                            end = Offset(c.x + dx * (ring + w * 0.13f), c.y + dy * (ring + h * 0.13f)),
                            strokeWidth = w * 0.13f,
                            cap = StrokeCap.Round,
                        )
                    }
                    drawCircle(tint, radius = ring, center = c, style = Stroke(width = w * 0.12f))
                    drawCircle(tint.copy(alpha = 0.55f), radius = w * 0.08f, center = c)
                }

                IconKind.TROPHY -> {
                    // 트로피 컵: 잔 + 양손잡이 + 줄기 + 받침
                    val cup = Path().apply {
                        moveTo(0.26f * w, 0.16f * h)
                        lineTo(0.74f * w, 0.16f * h)
                        cubicTo(0.72f * w, 0.42f * h, 0.62f * w, 0.54f * h, 0.50f * w, 0.55f * h)
                        cubicTo(0.38f * w, 0.54f * h, 0.28f * w, 0.42f * h, 0.26f * w, 0.16f * h)
                        close()
                    }
                    drawPath(cup, tint.copy(alpha = 0.30f))
                    drawPath(cup, tint, style = stroke)
                    drawArc(tint, 80f, 200f, false, topLeft = p(0.08f, 0.18f), size = Size(0.22f * w, 0.24f * h), style = Stroke(width = w * 0.10f, cap = StrokeCap.Round))
                    drawArc(tint, -100f, 200f, false, topLeft = p(0.70f, 0.18f), size = Size(0.22f * w, 0.24f * h), style = Stroke(width = w * 0.10f, cap = StrokeCap.Round))
                    drawLine(tint, p(0.50f, 0.55f), p(0.50f, 0.74f), strokeWidth = w * 0.12f, cap = StrokeCap.Round)
                    drawLine(tint, p(0.30f, 0.84f), p(0.70f, 0.84f), strokeWidth = w * 0.12f, cap = StrokeCap.Round)
                    drawLine(tint, p(0.38f, 0.74f), p(0.62f, 0.74f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
                }

                IconKind.HELP -> {
                    // 물음표: 위쪽 갈고리 호 + 짧은 줄기 + 아래 점
                    val sw = w * 0.13f
                    drawArc(
                        color = tint,
                        startAngle = 190f,
                        sweepAngle = 250f,
                        useCenter = false,
                        topLeft = p(0.26f, 0.08f),
                        size = Size(0.48f * w, 0.48f * h),
                        style = Stroke(width = sw, cap = StrokeCap.Round),
                    )
                    drawLine(tint, p(0.50f, 0.56f), p(0.50f, 0.67f), strokeWidth = sw, cap = StrokeCap.Round)
                    drawCircle(tint, radius = w * 0.075f, center = p(0.50f, 0.85f))
                }

                IconKind.ARROW_RIGHT -> {
                    val path = Path().apply {
                        moveTo(0.36f * w, 0.20f * h)
                        lineTo(0.66f * w, 0.50f * h)
                        lineTo(0.36f * w, 0.80f * h)
                    }
                    drawPath(path, tint, style = stroke)
                }

                IconKind.CLOSE -> {
                    drawLine(tint, p(0.26f, 0.26f), p(0.74f, 0.74f), strokeWidth = w * 0.13f, cap = StrokeCap.Round)
                    drawLine(tint, p(0.74f, 0.26f), p(0.26f, 0.74f), strokeWidth = w * 0.13f, cap = StrokeCap.Round)
                }

                IconKind.CALENDAR -> {
                    // 달력: 둥근 사각 틀 + 위 고리 2개 + 머리 줄 + 가운데 체크
                    drawRoundRect(
                        color = tint,
                        topLeft = p(0.14f, 0.24f),
                        size = Size(0.72f * w, 0.62f * h),
                        cornerRadius = CornerRadius(w * 0.12f),
                        style = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    drawLine(tint, p(0.34f, 0.12f), p(0.34f, 0.30f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
                    drawLine(tint, p(0.66f, 0.12f), p(0.66f, 0.30f), strokeWidth = w * 0.10f, cap = StrokeCap.Round)
                    drawLine(tint.copy(alpha = 0.65f), p(0.18f, 0.44f), p(0.82f, 0.44f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                    val check = Path().apply {
                        moveTo(0.35f * w, 0.62f * h)
                        lineTo(0.46f * w, 0.73f * h)
                        lineTo(0.67f * w, 0.52f * h)
                    }
                    drawPath(check, tint, style = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }

                IconKind.GRID -> {
                    // 2×2 격자: 스테이지 1~30 목록
                    val cells = listOf(0.14f to 0.14f, 0.54f to 0.14f, 0.14f to 0.54f, 0.54f to 0.54f)
                    for ((cx, cy) in cells) {
                        drawRoundRect(
                            color = tint.copy(alpha = if (cx < 0.5f && cy < 0.5f) 1f else 0.78f),
                            topLeft = p(cx, cy),
                            size = Size(0.32f * w, 0.32f * h),
                            cornerRadius = CornerRadius(w * 0.08f),
                            style = Stroke(width = w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }
                }

                IconKind.LEAF -> {
                    // 온실 잎사귀: 잎 몸통 + 잎맥
                    val leaf = Path().apply {
                        moveTo(0.18f * w, 0.80f * h)
                        cubicTo(0.16f * w, 0.32f * h, 0.52f * w, 0.14f * h, 0.84f * w, 0.16f * h)
                        cubicTo(0.82f * w, 0.52f * h, 0.66f * w, 0.82f * h, 0.18f * w, 0.80f * h)
                        close()
                    }
                    drawPath(leaf, tint.copy(alpha = 0.22f))
                    drawPath(leaf, tint, style = stroke)
                    drawLine(tint, p(0.24f, 0.76f), p(0.63f, 0.37f), strokeWidth = w * 0.085f, cap = StrokeCap.Round)
                }
            }
        }
    }
}

/**
 * v13: 글자 대신 아이콘(이모지)·숫자만 담는 미니멀 배지 — 상단 HUD `💧 25` · `⭐ 12/90`,
 * 퍼즐 목표 `💥 0/2`, 온실 `✨ 0/4` 등에 쓴다. [light] = 크림 유리 톤, false = 다크 유리 톤.
 */
@Composable
fun IconBadge(
    glyph: String,
    text: String,
    modifier: Modifier = Modifier,
    accent: Color = Sunlit.Brass,
    light: Boolean = true,
    done: Boolean = false,
    contentDescription: String? = null,
) {
    Row(
        modifier = modifier
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else Modifier,
            )
            .then(
                if (light) {
                    Modifier.creamChip(
                        corner = 50.dp,
                        accent = accent,
                        top = if (done) Color(0xFFFFFAE4) else Sunlit.CardTop,
                        bottom = if (done) Color(0xFFF3EACF) else Sunlit.CardPale,
                        accentAlpha = if (done) 0.90f else 0.62f,
                    )
                } else {
                    Modifier.glassChip(
                        corner = 50.dp,
                        accent = accent,
                        top = if (done) Color(0xFF4B3D17) else Color(0xFF1A4A55),
                        bottom = if (done) Color(0xFF2B230C) else Color(0xFF0A2A32),
                        accentAlpha = if (done) 0.85f else 0.40f,
                    )
                },
            )
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
    ) {
        Text(glyph, fontSize = 12.sp, maxLines = 1)
        Text(
            text = text,
            color = when {
                light && done -> Sunlit.GoldText
                light -> Sunlit.Ink
                done -> GT.GoldLight
                else -> GT.Text
            },
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * 유리 테마 기본 버튼 (v12 v2.10 햇살 온실 톤).
 *
 * - primary: 화사한 에메랄드 그라디언트 + 황동(oak) 테두리 + 짙은 숲녹색 글자
 * - 보조(primary=false): 반투명 크림 유리 + 금빛 테두리 + 짙은 숲녹색 글자
 *
 * v0.8.1-ui: 높이를 고정(`height`)하지 않고 최소 높이(`heightIn(min = height)`)로 두어
 * 큰 글씨 설정에서도 제목 + 부제 2줄이 버튼 테두리 밖으로 넘치지 않게 했다.
 * 부제는 [subMaxLines] 줄까지만 보여 주고 넘치면 말줄임표로 자른다.
 */
@Composable
fun GlassButton(
    text: String,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    sub: String? = null,
    height: Dp = if (sub != null) 58.dp else 48.dp,
    subMaxLines: Int = 1,
    // v11: 반쪽 폭 2버튼 행처럼 좁게 쓰는 자리를 위해 글자 크기·좌우 여백을 조절하고,
    // 본문은 softWrap=false 한 줄로 두어 큰 글씨 설정에서도 줄바꿈·말줄임이 생기지 않게 한다.
    fontSize: TextUnit = 16.sp,
    horizontalPadding: Dp = 16.dp,
    subFontSize: TextUnit = 10.5.sp,
    onClick: () -> Unit,
) {
    val fg = if (primary) Color(0xFFFFFDF4) else Sunlit.Ink
    val glassMod = if (primary) {
        // v12: 화사한 에메랄드 그라디언트 + 황동(oak) 테두리 + 크림빛 흰 글자(대비 확보)
        Modifier.glassPanel(
            corner = 14.dp,
            top = Color(0xFF3BAE8A),
            mid = Color(0xFF1F8269),
            bottom = Color(0xFF125848),
            accent = Color(0xFFFFF3C4),
            accentAlpha = 0.78f,
            oakRim = true,
            oakWidth = 2.5.dp,
            elevation = 6.dp,
            shadowColor = Sunlit.Shadow,
            hairline = Color.White.copy(alpha = 0.28f),
        )
    } else {
        Modifier.creamPanel(
            corner = 16.dp,
            top = Color(0xFFFFFFFF),
            mid = Color(0xFFF5F9F2),
            bottom = Color(0xFFE2EFE6),
            accent = Sunlit.Brass,
            accentAlpha = 0.80f,
            elevation = 4.dp,
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .then(glassMod)
            .clickable { onClick() }
            .padding(horizontal = horizontalPadding, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (sub == null) {
            Text(
                text = text,
                color = fg,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = text,
                    color = fg,
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = sub,
                    color = fg.copy(alpha = if (primary) 0.92f else 0.76f),
                    fontSize = subFontSize,
                    textAlign = TextAlign.Center,
                    maxLines = subMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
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

/** 값 표시용 작은 크림 유리 알약(물방울·씨앗 등). 색 점 + 짙은 숲녹색 글자. */
@Composable
fun StatPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .creamChip(
                corner = 50.dp,
                accent = color,
                top = Sunlit.CardTop,
                bottom = Sunlit.CardPale,
                accentAlpha = 0.70f,
            )
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(RoundedCornerShape(50))
                .background(color),
        )
        Text(text, color = Sunlit.Ink, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** 홈 화면용 사운드 토글 3종(배경음악·효과음·햅틱) + 설정 버튼(Phase 4). 게임 화면 상단 바와 같은 아이콘을 쓴다. */
@Composable
fun SoundToggles(
    bgmOn: Boolean,
    sfxOn: Boolean,
    hapticsOn: Boolean,
    onToggleBgm: () -> Unit,
    onToggleSfx: () -> Unit,
    onToggleHaptics: () -> Unit,
    onClickSound: () -> Unit = {},
    onOpenSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    androidx.compose.foundation.layout.Row(
        modifier = modifier,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(5.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        GlassIconButton(
            icon = if (bgmOn) IconKind.MUSIC_ON else IconKind.MUSIC_OFF,
            size = 32.dp,
            highlighted = bgmOn,
            onClick = {
                onClickSound()
                onToggleBgm()
            },
        )
        GlassIconButton(
            icon = if (sfxOn) IconKind.SOUND_ON else IconKind.SOUND_OFF,
            size = 32.dp,
            highlighted = sfxOn,
            onClick = {
                onClickSound()
                onToggleSfx()
            },
        )
        GlassIconButton(
            icon = if (hapticsOn) IconKind.VIBE_ON else IconKind.VIBE_OFF,
            size = 32.dp,
            highlighted = hapticsOn,
            onClick = {
                onClickSound()
                onToggleHaptics()
            },
        )
        if (onOpenSettings != null) {
            GlassIconButton(
                icon = IconKind.SETTINGS,
                size = 32.dp,
                highlighted = true,
                onClick = {
                    onClickSound()
                    onOpenSettings()
                },
            )
        }
    }
}
