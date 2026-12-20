package com.glassterra.app.ui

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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassterra.core.TileColor
import kotlin.math.cos
import kotlin.math.sin

/**
 * 게임 설명 시트 (v0.8.0-guide).
 *
 * 밝고 화사한 유리 + 민트·골드 감성의 카드형 안내.
 * 상단 헤더의 `?` 버튼으로 언제든 열 수 있고, 첫 실행에서 스테이지 1에 처음 들어갈 때
 * 한 번 자동으로 뜬다(`tutorial_seen` 기록, [com.glassterra.app.meta.TutorialGuide]).
 *
 * 1. 기본 배치 & 10개 폭발   2. 도미노 연쇄 폭발 팁   3. 특수 타일 & 부스터
 */
@Composable
fun HowToPlaySheet(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GT.Scrim.copy(alpha = 0.80f))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .fillMaxWidth()
                .glassPanel(
                    corner = 24.dp,
                    top = Color(0xFBFFFFFF),
                    mid = Color(0xF7F1FBF6),
                    bottom = Color(0xF4E3F4EC),
                    accent = Color(0xFFEFCE8A),
                    accentAlpha = 0.90f,
                    oakRim = false,
                    elevation = 20.dp,
                    sheen = 0.65f,
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // ---- 헤더: ? 배지 + 제목 + 닫기 ----
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF9BE3CC), Color(0xFF5FBF9F))))
                        .border(1.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("?", color = Color(0xFF0E3C34), fontSize = 22.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "게임 방법",
                        color = LightGlass.Ink,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp,
                    )
                    Text(
                        text = "유리 타일 퍼즐, 이 세 가지만 알면 돼요",
                        color = LightGlass.InkSoft,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF2FAF5))
                        .border(1.dp, LightGlass.Mint.copy(alpha = 0.7f), CircleShape)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✕", color = LightGlass.Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(10.dp))

            // ---- 1. 기본 배치 & 10개 폭발 ----
            GuideCard(
                number = 1,
                title = "기본 배치 & 10개 폭발",
                accent = LightGlass.MintDeep,
                art = { GuideBurstArt() },
            ) {
                GuideText {
                    append("아래 3칸 트레이의 타일을 ")
                    bold("같은 색 칸")
                    append("(또는 빈 칸)에 놓아요.\n한 칸이 ")
                    bold("10개 이상")
                    append("이 되면 유리 타일이 시원하게 폭발!")
                }
            }
            Spacer(Modifier.height(8.dp))

            // ---- 2. 도미노 연쇄 폭발 팁 ----
            GuideCard(
                number = 2,
                title = "도미노 연쇄 폭발 팁",
                accent = LightGlass.Aqua,
                art = { GuideChainArt() },
            ) {
                GuideText {
                    append("칸이 터지면 주변 6칸이 ")
                    bold("+1")
                    append("씩 올라가요!\n")
                    bold("9개짜리 칸")
                    append(" 옆에서 터뜨리면 연달아 쾅!\n고득점과 별 3개의 핵심!")
                }
            }
            Spacer(Modifier.height(8.dp))

            // ---- 3. 특수 타일 & 부스터 ----
            GuideCard(
                number = 3,
                title = "특수 타일 & 부스터",
                accent = LightGlass.Gold,
                art = null,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        SpecialChip(
                            name = "프리즘",
                            desc = "원하는 색으로 변신",
                            accent = Color(0xFFA07BE0),
                            modifier = Modifier.weight(1f),
                        )
                        SpecialChip(
                            name = "태양꽃",
                            desc = "주변 파문 +1",
                            accent = Color(0xFFE0A234),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        SpecialChip(
                            name = "봉인 유리",
                            desc = "옆 폭발로 깨짐",
                            accent = Color(0xFF3E9CC4),
                            modifier = Modifier.weight(1f),
                        )
                        SpecialChip(
                            name = "가지치기 가위",
                            desc = "스택 하나 정리",
                            accent = Color(0xFF6C8794),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        SpecialChip(
                            name = "트레이 새로고침",
                            desc = "트레이 3칸 새로 뽑기",
                            accent = LightGlass.MintDeep,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            // ---- 닫기: 알겠어요! ----
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF8FD8BE), Color(0xFF5FBF9F))))
                    .border(1.2.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(50))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Text("알겠어요!", color = Color(0xFF0E3C34), fontSize = 15.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "언제든 상단 ? 버튼으로 다시 볼 수 있어요.",
                color = LightGlass.InkSoft.copy(alpha = 0.85f),
                fontSize = 9.5.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** 밝은 유리 시트 전용 팔레트 (꾸미기 시트와 같은 맑은 유리·정원 감성). */
private object LightGlass {
    val Ink = Color(0xFF134B45)
    val InkSoft = Color(0xFF4E7F77)
    val Mint = Color(0xFF7FCDB2)
    val MintDeep = Color(0xFF2F8E76)
    val MintPale = Color(0xFFE8F7F0)
    val Gold = Color(0xFFC9932F)
    val Aqua = Color(0xFF2F8FA6)
}

@Composable
private fun GuideCard(
    number: Int,
    title: String,
    accent: Color,
    art: (@Composable () -> Unit)?,
    body: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFFFFFFFF), LightGlass.MintPale.copy(alpha = 0.92f))))
            .border(1.2.dp, accent.copy(alpha = 0.45f), shape)
            .padding(horizontal = 11.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.82f))))
                    .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("$number", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.width(7.dp))
            Text(title, color = LightGlass.Ink, fontSize = 14.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.height(7.dp))
        if (art != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(78.dp, 62.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFF4FCFF), Color(0xFFE4F6EE))))
                        .border(1.dp, LightGlass.Mint.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    art()
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) { body() }
            }
        } else {
            body()
        }
    }
}

@Composable
private fun GuideText(build: AnnotatedString.Builder.() -> Unit) {
    Text(
        text = buildAnnotatedString(build),
        color = LightGlass.InkSoft,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    )
}

/** 본문 강조(굵고 짙은 잉크색). */
private fun AnnotatedString.Builder.bold(text: String) {
    withStyle(SpanStyle(color = LightGlass.Ink, fontWeight = FontWeight.Black)) { append(text) }
}

/** 특수 타일·부스터 소개 칩 (색 점 + 이름 + 한 줄 설명). */
@Composable
private fun SpecialChip(
    name: String,
    desc: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.80f))
            .border(1.dp, accent.copy(alpha = 0.50f), shape)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(accent),
        )
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                color = LightGlass.Ink,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = desc,
                color = LightGlass.InkSoft,
                fontSize = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 카드 1 그림: 트레이 타일 3개(산호·민트·블루) → 10개가 되어 폭발하는 골드 타일.
 */
@Composable
private fun GuideBurstArt() {
    Canvas(
        Modifier
            .fillMaxSize()
            .padding(4.dp),
    ) {
        val w = size.width
        val h = size.height
        val unit = minOf(w, h)

        // 왼쪽: 아래 3칸 트레이를 닮은 타일 3개
        val small = unit * 0.135f
        drawGem(Offset(w * 0.13f, h * 0.24f), small, TileColor.CORAL, count = 1, showCount = false)
        drawGem(Offset(w * 0.13f, h * 0.52f), small, TileColor.MINT, count = 1, showCount = false)
        drawGem(Offset(w * 0.13f, h * 0.80f), small, TileColor.BLUE, count = 1, showCount = false)

        // 가운데: 놓는 방향 화살표
        drawLine(
            color = LightGlass.MintDeep.copy(alpha = 0.75f),
            start = Offset(w * 0.24f, h * 0.52f),
            end = Offset(w * 0.37f, h * 0.52f),
            strokeWidth = w * 0.030f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = LightGlass.MintDeep.copy(alpha = 0.75f),
            start = Offset(w * 0.37f, h * 0.52f),
            end = Offset(w * 0.32f, h * 0.43f),
            strokeWidth = w * 0.030f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = LightGlass.MintDeep.copy(alpha = 0.75f),
            start = Offset(w * 0.37f, h * 0.52f),
            end = Offset(w * 0.32f, h * 0.61f),
            strokeWidth = w * 0.030f,
            cap = StrokeCap.Round,
        )

        // 오른쪽: 10개가 된 골드 타일 + 폭발 빛살 + 반짝임
        val c = Offset(w * 0.64f, h * 0.54f)
        val r = unit * 0.30f
        for (k in 0 until 8) {
            val a = Math.toRadians(k * 45.0 - 90.0)
            val inner = r * 1.22f
            val outer = r * (if (k % 2 == 0) 1.78f else 1.52f)
            drawLine(
                color = Color(0xFFFFC94D).copy(alpha = 0.90f),
                start = Offset(c.x + (cos(a) * inner).toFloat(), c.y + (sin(a) * inner).toFloat()),
                end = Offset(c.x + (cos(a) * outer).toFloat(), c.y + (sin(a) * outer).toFloat()),
                strokeWidth = w * 0.035f,
                cap = StrokeCap.Round,
            )
        }
        drawGem(center = c, r = r, color = TileColor.GOLD, count = 10, showCount = true, glow = 0.55f)
        drawPath(
            starPath(Offset(w * 0.90f, h * 0.20f), r * 0.42f, r * 0.14f, points = 4, rotationDeg = 0f),
            Color(0xFFFFE08A),
        )
    }
}

/**
 * 카드 2 그림: 9개 타일 옆에서 폭발 → 파문 +1 → 10개가 되어 연달아 폭발.
 */
@Composable
private fun GuideChainArt() {
    Canvas(
        Modifier
            .fillMaxSize()
            .padding(4.dp),
    ) {
        val w = size.width
        val h = size.height
        val unit = minOf(w, h)
        val r = unit * 0.235f
        val left = Offset(w * 0.23f, h * 0.60f)
        val right = Offset(w * 0.72f, h * 0.60f)

        // 왼쪽: 9개 타일
        drawGem(center = left, r = r, color = TileColor.MINT, count = 9)

        // 가운데: +1 파문 화살표
        drawLine(
            color = LightGlass.Aqua,
            start = Offset(w * 0.39f, h * 0.60f),
            end = Offset(w * 0.57f, h * 0.60f),
            strokeWidth = w * 0.035f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = LightGlass.Aqua,
            start = Offset(w * 0.57f, h * 0.60f),
            end = Offset(w * 0.51f, h * 0.52f),
            strokeWidth = w * 0.035f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = LightGlass.Aqua,
            start = Offset(w * 0.57f, h * 0.60f),
            end = Offset(w * 0.51f, h * 0.68f),
            strokeWidth = w * 0.035f,
            cap = StrokeCap.Round,
        )
        drawOutlinedText(
            text = "+1",
            cx = w * 0.47f,
            cy = h * 0.26f,
            sizePx = unit * 0.130f,
            fill = Color(0xFF1F7F92),
            stroke = Color.White,
            strokeWidthPx = unit * 0.040f,
        )

        // 오른쪽: 10개가 되어 터지는 타일 + 폭발 별
        drawPath(
            starPath(right, r * 1.62f, r * 0.60f, points = 8, rotationDeg = 0f),
            Color(0xFFFFD772).copy(alpha = 0.60f),
        )
        drawGem(center = right, r = r, color = TileColor.MINT, count = 10, glow = 0.50f)
    }
}
