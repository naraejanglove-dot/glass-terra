package com.glassterra.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassterra.app.audio.Sfx
import com.glassterra.app.game.FrameClock
import com.glassterra.app.game.GameSession
import com.glassterra.app.game.StageResult
import com.glassterra.app.meta.GrowthLink
import com.glassterra.app.meta.VerticalSlice
import com.glassterra.core.Rules
import kotlinx.coroutines.delay
import kotlin.math.sin

/**
 * v16 결과 팝업 시각 튜닝.
 *
 * v15 실기기 영상에서 `STAGE CLEAR!` 팝업 카드 뒤의 퍼즐 보드·숫자가 반투명 카드 너머로
 * 비쳐 어지럽게 겹쳐 보였다. 배경 스크림을 충분히 어둡게 누르고(0.68), 카드 바탕은
 * 완전 불투명 크림 유리로 그려 팝업 내용만 깔끔하게 돋보이게 한다.
 */
internal object ResultOverlayTuning {
    /** 팝업 뒤 보드를 누르는 어두운 스크림 최종 알파. */
    const val SCRIM_ALPHA = 0.68f
    /** 카드 바탕 완전 불투명 여부. */
    const val CARD_SOLID = true
    /** 스크림 색(짙은 숲그늘 — Sunlit.Scrim 보다 한 단계 더 어둡다). */
    val SCRIM_COLOR = Color(0xFF071411)
}

/**
 * 클리어 / 실패 팝업 오버레이.
 *
 * v13: v2.2 `STAGE CLEAR!` 무드보드처럼 글자를 70% 덜어냈다.
 *  - 클리어: 금빛 **`STAGE CLEAR!`** + 큼직한 별 3개 + `clear_dome.webp` 빛나는 유리 돔 꽃 일러스트 +
 *    보상 아이콘 배지 2~3개(`⭐ 640`, `💧 +20`)만. 영수증식 점수 내역·긴 안내 문장은 모두 걷어냈다.
 *  - 버튼: 큰 메인 `다음 스테이지` + 짧은 보조 버튼 `다시` · `목록` · `온실`.
 *  - 실패: `아쉬워요!` + 실패 사유 한 줄 + 목표 아이콘 배지 + `다시 도전` / `💧 이어하기`.
 * v16: 스크림을 따로 어둡게 깔고 카드는 불투명 크림 유리로 그려 뒤 보드가 비치지 않는다.
 */
@Composable
fun ResultOverlay(
    result: StageResult,
    session: GameSession,
    clock: FrameClock,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    onExit: () -> Unit,
    onOpenGreenhouse: (() -> Unit)? = null,
) {
    // v14: 프레임 시계를 재구성 단계에서 읽지 않는다.
    // 등장 진행도(0→1초)는 Animatable 로 한 번만 돌리고, 값은 graphicsLayer/Canvas 람다 안에서만 읽는다.
    val enter = remember(result) { Animatable(0f) }
    LaunchedEffect(result) {
        enter.snapTo(0f)
        enter.animateTo(1f, tween(1000, easing = LinearEasing))
    }
    val el: () -> Float = remember(enter) { { enter.value } }
    fun appearOf(e: Float): Float = easeOutCubic((e / 0.22f).coerceIn(0f, 1f))

    Box(
        // v16: 팝업 바깥 터치가 보드·트레이로 내려가지 않게 막는 투명 터치 레이어.
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        // v16: 어두운 스크림 — 등장 진행도에 맞춰 0 → 0.68 로 짙어져 뒤 보드·숫자를 확실하게 누른다.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = ResultOverlayTuning.SCRIM_ALPHA * appearOf(el()) }
                .background(ResultOverlayTuning.SCRIM_COLOR),
        )
        val cleared = result is StageResult.Cleared
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                // v16: 카드 레이어는 스크림 알파와 분리해 완전 선명하게 등장한다.
                .graphicsLayer {
                    val a = appearOf(el())
                    val s = 0.86f + 0.14f * easeOutBack(a)
                    scaleX = s
                    scaleY = s
                    alpha = a
                }
                .creamPanel(
                    corner = 26.dp,
                    accent = if (cleared) Sunlit.Brass else Sunlit.Brass.copy(alpha = 0.75f),
                    accentAlpha = 0.92f,
                    oakRim = true,
                    oakWidth = 7.dp,
                    elevation = 20.dp,
                    solid = ResultOverlayTuning.CARD_SOLID,
                )
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (result) {
                is StageResult.Cleared -> ClearContent(result, el, session, onNext, onRetry, onExit, onOpenGreenhouse)
                is StageResult.Failed -> FailContent(result, session, onRetry, onExit, onOpenGreenhouse)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClearContent(
    r: StageResult.Cleared,
    el: () -> Float,
    session: GameSession,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    onExit: () -> Unit,
    onOpenGreenhouse: (() -> Unit)?,
) {
    val data = r.data
    val stageTotal = session.stages.size
    val isDaily = r.config.isDaily
    val nextStageIdx = session.nextStageOrNull()
    val hasNext = !isDaily && nextStageIdx != null
    val daily = r.daily

    // 별이 하나씩 터질 때 반짝임 소리
    LaunchedEffect(r) {
        for (i in 0 until data.stars) {
            delay(if (i == 0) 260L else 150L)
            session.sfx.play(Sfx.STAR, volume = 0.75f, rate = 1f + 0.06f * i)
        }
    }

    // ---- 금빛 STAGE CLEAR! 타이틀 ----
    Text(
        text = if (isDaily) "DAILY CLEAR!" else "STAGE CLEAR!",
        style = TextStyle(
            brush = Brush.verticalGradient(
                listOf(Color(0xFFF7DA80), Color(0xFFC9922A), Color(0xFF8E6014)),
            ),
            fontSize = 31.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.6.sp,
            shadow = Shadow(color = Color(0x55FFF3C4), offset = Offset(0f, 2f), blurRadius = 8f),
        ),
        maxLines = 1,
        softWrap = false,
    )
    Text(
        text = if (isDaily) "DAILY · ${r.config.dailyDate}" else "STAGE ${data.stage}",
        color = Sunlit.Emerald,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 1.6.sp,
    )

    Spacer(Modifier.height(2.dp))
    // ---- 큼직한 별 3개 ----
    StarsDisplay(stars = data.stars, el = el)

    // ---- 빛나는 유리 돔 꽃 일러스트 ----
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(152.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            // v14: 등장 진행도는 그리기 람다 안에서만 읽는다(매 프레임 재구성 없음)
            val e = el()
            val domeP = easeOutCubic(((e - 0.12f) / 0.40f).coerceIn(0f, 1f))
            // 따뜻한 금빛 아우라 + 아주 천천히 도는 빛살
            val c = Offset(size.width * 0.5f, size.height * 0.52f)
            val breathe = 0.875f + 0.125f * sin(e * 2.4f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFFE9A8).copy(alpha = 0.72f * domeP), Color(0xFFFFD98A).copy(alpha = 0.28f * domeP), Color.Transparent),
                    center = c,
                    radius = size.height * 0.62f * breathe,
                ),
                radius = size.height * 0.62f * breathe,
                center = c,
            )
            for (k in 0 until 8) {
                val a = Math.toRadians(k * 45.0 + e * 18.0)
                val dx = kotlin.math.cos(a).toFloat()
                val dy = kotlin.math.sin(a).toFloat()
                drawLine(
                    color = Color(0xFFFFF0B8).copy(alpha = 0.55f * domeP),
                    start = Offset(c.x + dx * size.height * 0.26f, c.y + dy * size.height * 0.26f),
                    end = Offset(c.x + dx * size.height * (0.42f + 0.05f * sin(e * 3f + k)), c.y + dy * size.height * (0.42f + 0.05f * sin(e * 3f + k))),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            // 반짝임 별가루
            val tw = 0.5f + 0.5f * sin(e * 5f)
            for (i in 0 until 7) {
                val ang = i * 2.399963f + 0.4f
                val dist = size.height * (0.28f + 0.16f * ((i % 3) / 2f))
                val px = c.x + kotlin.math.cos(ang) * dist * 1.25f
                val py = c.y + kotlin.math.sin(ang) * dist * 0.86f
                val s = (3.0f + 1.6f * ((i + 1) % 3) + 1.6f * tw) * density
                drawPath(starPath(Offset(px, py), s, s * 0.36f, points = 4, rotationDeg = e * 20f * (if (i % 2 == 0) 1f else -1f)), Color(0xFFFFF6D0).copy(alpha = domeP * (0.55f + 0.35f * tw)))
            }
        }
        Image(
            painter = painterResource(clearDomeRes()),
            contentDescription = "빛나는 유리 돔 꽃",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .height(146.dp)
                .graphicsLayer {
                    val domeP = easeOutCubic(((el() - 0.12f) / 0.40f).coerceIn(0f, 1f))
                    alpha = domeP
                    scaleX = 0.78f + 0.22f * easeOutBack(domeP)
                    scaleY = 0.78f + 0.22f * easeOutBack(domeP)
                    translationY = (1f - domeP) * 10f
                },
        )
    }

    // ---- 보상 아이콘 배지 2~3개 (⭐ 640 · 💧 +20 · 🌱 +1) ----
    val rewardDroplets = if (daily != null) daily.droplets else data.droplets
    val rewardSeeds = if (daily != null) daily.seeds else data.seeds
    val rewards = clearRewardBadges(data.finalScore, rewardDroplets, rewardSeeds)
    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        for ((idx, badge) in rewards.withIndex()) {
            RewardBadgeView(
                badge = badge,
                modifier = Modifier.graphicsLayer {
                    // 진행도는 그리기 단계에서만 읽는다
                    val p = ((el() - 0.34f - 0.09f * idx) / 0.26f).coerceIn(0f, 1f)
                    val s = if (p <= 0f) 0.6f else 0.6f + 0.4f * easeOutBack(p)
                    alpha = p
                    scaleX = s
                    scaleY = s
                },
            )
        }
    }

    // ---- 짧은 배지 한 줄: 챕터 완주 · 복원 · 연속 · 새 업적 (있을 때만) ----
    val extras = buildList {
        if (!isDaily) chapterClearBadge(data.stage, stageTotal)?.let { add(it) }
        if (r.restoredStep >= 1) add("🌿 복원 ${r.restoredStep}단계")
        if (isDaily && daily != null && daily.streak > 0) add("🔥 ${daily.streak}일 연속")
        for (a in r.newAchievements) add("🏆 ${a.title}")
    }
    if (extras.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (t in extras) {
                Box(
                    modifier = Modifier
                        .creamChip(
                            corner = 50.dp,
                            accent = Sunlit.Brass,
                            top = Color(0xFFFFFAE8),
                            bottom = Color(0xFFF6EFD8),
                            accentAlpha = 0.80f,
                        )
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Text(t, color = Sunlit.GoldText, fontSize = 10.5.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
                }
            }
        }
    }

    // ---- R2: 클리어 보상(물방울) → 화분 성장 → 온실 변화 연결 한 줄 ----
    run {
        val store = session.store
        val exposed = remember { VerticalSlice.exposedPlants() }
        val ops = GrowthLink.opportunities(
            exposed,
            unlocked = { store.isPlantUnlocked(it) },
            stageOf = { store.plantStage(it) },
            droplets = store.droplets(),
        )
        val nextOpp = GrowthLink.cheapestNext(
            exposed,
            unlocked = { store.isPlantUnlocked(it) },
            stageOf = { store.plantStage(it) },
            droplets = store.droplets(),
        )
        val hint = GrowthLink.growthHintText(ops, nextOpp, store.droplets())
        val canGrowNow = ops.isNotEmpty() && onOpenGreenhouse != null
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .creamChip(
                    corner = 50.dp,
                    accent = if (canGrowNow) Sunlit.Brass else Sunlit.Brass.copy(alpha = 0.55f),
                    top = if (canGrowNow) Color(0xFFFFFAE4) else R2.CreamHi,
                    bottom = if (canGrowNow) Color(0xFFF3EACF) else R2.CreamLow,
                    accentAlpha = if (canGrowNow) 0.90f else 0.60f,
                )
                .clickable(enabled = canGrowNow) { onOpenGreenhouse?.invoke() }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = hint,
                color = if (canGrowNow) Sunlit.GoldText else Sunlit.InkSoft,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                softWrap = false,
            )
            if (canGrowNow) {
                Spacer(Modifier.width(5.dp))
                Text("온실 가기 ›", color = Sunlit.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 1)
            }
        }
    }

    Spacer(Modifier.height(12.dp))
    if (hasNext) {
        GlassButton(
            text = "다음 스테이지",
            height = 58.dp,
            fontSize = 18.sp,
            onClick = onNext,
        )
        Spacer(Modifier.height(9.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Top,
        ) {
            ResultMiniButton(IconKind.RESTART, "다시", onRetry)
            ResultMiniButton(IconKind.GRID, "목록", onExit)
            if (onOpenGreenhouse != null) ResultMiniButton(IconKind.LEAF, "온실", onOpenGreenhouse)
        }
    } else {
        GlassButton(
            text = if (isDaily) "목록" else "스테이지 목록",
            height = 58.dp,
            fontSize = 18.sp,
            onClick = onExit,
        )
        Spacer(Modifier.height(9.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Top,
        ) {
            ResultMiniButton(IconKind.RESTART, "다시", onRetry)
            if (onOpenGreenhouse != null) ResultMiniButton(IconKind.LEAF, "온실", onOpenGreenhouse)
        }
    }
    Spacer(Modifier.height(2.dp))
}

/** 보상 배지 하나 — 금빛 원 안 아이콘 + 값 (`⭐ 640`). */
@Composable
private fun RewardBadgeView(badge: RewardBadge, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFFFFF8DC), Color(0xFFF3DFA0))))
                .border(2.dp, Brush.verticalGradient(listOf(Sunlit.BrassHi, Sunlit.Brass, Sunlit.BrassDeep)), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(badge.emoji, fontSize = 21.sp, maxLines = 1)
        }
        Spacer(Modifier.height(2.dp))
        Text(badge.text, color = Sunlit.Ink, fontSize = 15.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
    }
}

/** 결과 팝업의 짧은 보조 버튼 — 원형 아이콘 + 한 단어 라벨(`다시` · `목록` · `온실`). */
@Composable
private fun ResultMiniButton(icon: IconKind, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        GlassIconButton(
            icon = icon,
            size = 40.dp,
            circle = true,
            contentDescription = label,
            onClick = onClick,
        )
        Spacer(Modifier.height(2.dp))
        Text(label, color = Sunlit.InkSoft, fontSize = 10.5.sp, fontWeight = FontWeight.Black, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FailContent(
    r: StageResult.Failed,
    session: GameSession,
    onRetry: () -> Unit,
    onExit: () -> Unit,
    onOpenGreenhouse: (() -> Unit)?,
) {
    val data = r.data
    Text(
        text = if (r.config.isDaily) "DAILY · ${r.config.dailyDate}" else "STAGE ${data.stage}",
        color = Sunlit.Emerald,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 1.6.sp,
    )
    Text("아쉬워요!", color = Sunlit.Ink, fontSize = 27.sp, fontWeight = FontWeight.Black)
    Spacer(Modifier.height(2.dp))
    Text(
        text = failReasonText(data.reason),
        color = Sunlit.Warning,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )

    Spacer(Modifier.height(10.dp))
    // ---- 목표 진행 아이콘 배지 (💥 1/2 같은 숫자만) ----
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        for (gp in data.goalProgress) {
            val done = gp.achieved
            val emoji = goalBadgeEmoji(gp.goal)
            if (emoji != null) {
                IconBadge(
                    glyph = emoji,
                    text = "${gp.current}/${gp.goal.target}",
                    accent = Sunlit.Brass,
                    done = done,
                    contentDescription = goalBadgeDescription(gp.goal, gp.current),
                )
            } else {
                Column(
                    modifier = Modifier
                        .creamChip(
                            corner = 14.dp,
                            accent = Sunlit.Brass,
                            top = if (done) Color(0xFFFFFAE8) else Sunlit.CardTop,
                            bottom = if (done) Color(0xFFF5EED8) else Sunlit.CardPale,
                            accentAlpha = if (done) 0.85f else 0.40f,
                        )
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Box(
                            Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background((gp.goal.color ?: com.glassterra.core.TileColor.CORAL).palette().main),
                        )
                        Text(
                            text = goalBadgeText(gp.goal, gp.current),
                            color = if (done) Sunlit.GoldText else Sunlit.Ink,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }

    if (r.newAchievements.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            for (a in r.newAchievements) {
                Box(
                    modifier = Modifier
                        .creamChip(corner = 50.dp, accent = Sunlit.Brass, accentAlpha = 0.80f)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Text("🏆 ${a.title}", color = Sunlit.GoldText, fontSize = 10.5.sp, fontWeight = FontWeight.Black, maxLines = 1)
                }
            }
        }
    }

    Spacer(Modifier.height(12.dp))
    // ---- 이어하기 (물방울로 이동 +3회, 판당 1회) ----
    val canRevive = session.canRevive()
    val alreadyRevived = session.reviveAlreadyUsed()
    if (canRevive) {
        GlassButton(
            text = "💧 ${Rules.REVIVE_DROPLETS} 이어하기",
            sub = "이동 +${Rules.REVIVE_MOVES}회 · 💧 ${session.store.droplets()}",
            height = 56.dp,
            onClick = { session.reviveWithDroplets() },
        )
        Spacer(Modifier.height(8.dp))
    } else if (data.reason == com.glassterra.core.FailReason.MOVES_EXHAUSTED && !alreadyRevived) {
        Text(
            text = "💧 ${Rules.REVIVE_DROPLETS} 필요 · 보유 ${session.store.droplets()}",
            color = Sunlit.InkSoft,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
    }
    GlassButton(
        text = "다시 도전",
        primary = canRevive,
        height = 56.dp,
        fontSize = 18.sp,
        onClick = onRetry,
    )
    Spacer(Modifier.height(9.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Top,
    ) {
        ResultMiniButton(IconKind.GRID, "목록", onExit)
        if (onOpenGreenhouse != null) ResultMiniButton(IconKind.LEAF, "온실", onOpenGreenhouse)
    }
    Spacer(Modifier.height(2.dp))
}

/** 별 3개가 획득 수만큼 순서대로 톡 튀어나오는 표시 (큼직한 금빛 별). */
@Composable
private fun StarsDisplay(stars: Int, el: () -> Float) {
    Canvas(modifier = Modifier.width(240.dp).height(76.dp)) {
        val e = el()
        val cy = size.height * 0.50f
        val gap = size.width / 3f
        for (i in 0 until 3) {
            val cx = gap * (i + 0.5f)
            val appearAt = 0.18f + 0.15f * i
            val earned = i < stars
            val center = Offset(cx, cy)
            if (!earned) {
                val path = starPath(center, 25.dp.toPx(), 11.dp.toPx())
                drawPath(path, Color(0xFFE3ECE4))
                drawPath(path, Sunlit.Brass.copy(alpha = 0.55f), style = Stroke(width = 1.8.dp.toPx()))
                continue
            }
            val p = ((e - appearAt) / 0.30f).coerceIn(0f, 1f)
            if (p <= 0f) {
                val path = starPath(center, 23.dp.toPx(), 10.dp.toPx())
                drawPath(path, Color(0xFFE3ECE4))
                continue
            }
            val scale = easeOutBack(p)
            val radius = 28.dp.toPx() * (0.6f + 0.4f * scale)
            val pulse = 0.6f + 0.4f * sin(e * 4f + i)
            drawCircle(Color(0xFFFFD772).copy(alpha = 0.24f * (1f - p) + 0.16f * pulse), radius = radius * 1.42f, center = center)
            val path = starPath(center, radius, radius * 0.44f)
            drawPath(path, Color(0xFFE9B23C))
            drawPath(path, Color(0xFFF9D97E), style = Stroke(width = radius * 0.10f))
            drawCircle(Color.White.copy(alpha = 0.85f * p), radius = radius * 0.14f, center = Offset(cx - radius * 0.22f, cy - radius * 0.28f))
        }
    }
}
