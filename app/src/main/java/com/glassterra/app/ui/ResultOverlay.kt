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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassterra.app.audio.Sfx
import com.glassterra.app.game.FrameClock
import com.glassterra.app.game.GameSession
import com.glassterra.app.game.StageResult
import kotlinx.coroutines.delay
import kotlin.math.sin

/**
 * 클리어 / 실패 팝업 오버레이.
 * 별 1~3개(클리어), 최종 점수·보상(물방울·씨앗), 실패 사유와 목표 진행도를 보여 준다.
 *
 * v12: v2.10 「햇살 온실」 톤 — 어두운 퍼즐 화면 위에 뜨는 밝은 크림 유리 + 황동 테두리 팝업.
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
    val shownAt = remember(result) { clock.nowMs }
    val now = clock.nowMs
    val el = ((now - shownAt) / 1000f).coerceAtLeast(0f)
    val appear = easeOutCubic(el / 0.22f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Sunlit.Scrim.copy(alpha = 0.72f * appear))
            // 팝업 바깥 터치가 보드·트레이로 내려가지 않게 막는다
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        val cardScale = 0.86f + 0.14f * easeOutBack(appear)
        val cleared = result is StageResult.Cleared
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = cardScale
                    scaleY = cardScale
                    alpha = appear
                }
                .creamPanel(
                    corner = 24.dp,
                    accent = if (cleared) Sunlit.Brass else Sunlit.Brass.copy(alpha = 0.75f),
                    accentAlpha = 0.92f,
                    oakRim = true,
                    oakWidth = 7.dp,
                    elevation = 20.dp,
                )
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (result) {
                is StageResult.Cleared -> ClearContent(result, el, shownAt, session, onNext, onRetry, onExit, onOpenGreenhouse)
                is StageResult.Failed -> FailContent(result, session, onRetry, onExit)
            }
        }
    }
}

@Composable
private fun ClearContent(
    r: StageResult.Cleared,
    el: Float,
    shownAt: Long,
    session: GameSession,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    onExit: () -> Unit,
    onOpenGreenhouse: (() -> Unit)?,
) {
    val data = r.data
    val stageTotal = session.stages.size
    val isDaily = r.config.isDaily
    val hasNext = !isDaily && data.stage < stageTotal
    val daily = r.daily

    // 별이 하나씩 터질 때 반짝임 소리
    LaunchedEffect(shownAt) {
        for (i in 0 until data.stars) {
            delay(if (i == 0) 260L else 150L)
            session.sfx.play(Sfx.STAR, volume = 0.75f, rate = 1f + 0.06f * i)
        }
    }

    Text(
        text = if (isDaily) "DAILY · ${r.config.dailyDate} · ${r.config.subtitle}" else "STAGE ${data.stage} · ${r.config.title}",
        color = Sunlit.Emerald,
        fontSize = 11.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 1.2.sp,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(2.dp))
    Text(
        text = if (isDaily) "일일 도전 클리어!" else when (data.stage) {
            10 -> "첫 번째 챕터 완료!"
            15 -> "두 번째 챕터 완료!"
            stageTotal -> "모든 여정 완주!"
            else -> "클리어!"
        },
        color = Sunlit.Ink,
        fontSize = 25.sp,
        fontWeight = FontWeight.Black,
    )

    Spacer(Modifier.height(6.dp))
    StarsDisplay(stars = data.stars, el = el)
    Spacer(Modifier.height(6.dp))

    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = "최종 점수 ",
            color = Sunlit.InkSoft,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 5.dp),
        )
        Text(
            text = formatScore(data.finalScore),
            color = Sunlit.GoldText,
            fontSize = 34.sp,
            fontWeight = FontWeight.Black,
        )
    }
    if (r.newBest && r.previousBest > 0) {
        Text("최고 기록 갱신! (이전 ${formatScore(r.previousBest)})", color = Sunlit.GoldText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    } else if (r.previousBest > 0) {
        Text("최고 기록 ${formatScore(maxOf(r.previousBest, data.finalScore))}", color = Sunlit.InkSoft, fontSize = 10.5.sp)
    }

    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Breakdown("폭발 점수", formatScore(data.explosionScore), Modifier.weight(1f))
        Breakdown("남은 이동 보너스", "${data.movesRemaining}×20\n= ${data.movesRemaining * 20}", Modifier.weight(1f))
        Breakdown("클리어 보너스", "300", Modifier.weight(1f))
    }

    Spacer(Modifier.height(10.dp))
    val rewardDroplets = if (daily != null) daily.droplets else data.droplets
    val rewardSeeds = if (daily != null) daily.seeds else data.seeds
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatPill("물방울 +$rewardDroplets", Sunlit.DropletDeep)
        if (rewardSeeds > 0) StatPill("씨앗 +$rewardSeeds", Sunlit.EmeraldBright)
        if (isDaily && daily != null) StatPill("연속 ${daily.streak}일", Sunlit.Brass)
    }
    // v11: 물방울을 얻은 클리어라면 온실로 자연스럽게 이어지는 작은 안내 칩을 보여 준다.
    if (rewardDroplets > 0) {
        Spacer(Modifier.height(6.dp))
        GreenhouseGuideChip(onOpenGreenhouse)
    }
    if (isDaily && daily != null) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (daily.firstToday) {
                "연속 클리어 ${daily.streak}일" + (if (daily.newBestStreak) " · 최고 기록!" else " · 최고 ${daily.bestStreak}일") +
                    " (기본 ${com.glassterra.core.Rules.DAILY_DROPLETS_CLEAR} + 연속 보너스)"
            } else {
                "오늘의 보상은 이미 받았어요 · 최고 기록만 갱신돼요"
            },
            color = if (daily.firstToday) Sunlit.GoldText else Sunlit.InkSoft,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        if (daily.firstToday && daily.seeds > 0) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${com.glassterra.app.meta.DailyProgress.SEED_STREAK_STEP}일 연속 보너스로 씨앗 +${daily.seeds}",
                color = Sunlit.Emerald,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }
    }
    if (!isDaily && r.firstClear) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = "최초 클리어 보너스 +10 물방울 포함",
            color = Sunlit.InkSoft,
            fontSize = 10.sp,
        )
    }
    if (!isDaily) {
        val boosterRewards = buildList {
            if (r.firstClear && r.config.scissorReward > 0) add("가위 +${r.config.scissorReward}")
            if (r.firstClear && r.config.refreshReward > 0) add("새로고침 +${r.config.refreshReward}")
        }
        if (boosterRewards.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "최초 클리어 부스터 보상 · ${boosterRewards.joinToString(" · ")}",
                color = Sunlit.Emerald,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
    }
    if (r.restoredStep >= 1) {
        val ghName = when {
            data.stage >= 21 -> "겨울 온실"
            data.stage >= 16 -> "달빛 온실"
            data.stage >= 11 -> "가을 온실"
            else -> "햇살 온실"
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "$ghName 복원 ${r.restoredStep}단계 달성! 보너스 물방울 +${com.glassterra.app.meta.Garden.RESTORE_REWARD_DROPLETS}",
            color = Sunlit.GoldText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
    if (r.newAchievements.isNotEmpty()) {
        Spacer(Modifier.height(6.dp))
        AchievementUnlockCard(r.newAchievements)
    }
    if (!isDaily && data.stage == 10) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = "챕터 1을 완주했어요. 이제 프리즘·태양꽃·봉인된 유리의 챕터 2가 열립니다. 햇살 온실 복원을 마치면 가을 온실로 이어져요.",
            color = Sunlit.Emerald,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
    if (!isDaily && data.stage == 15) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = "챕터 2를 완주했어요. 가을 온실 복원을 모두 마치면 달빛 온실과 새 식물이 열립니다.",
            color = Sunlit.Emerald,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
    if (!isDaily && data.stage == 20) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = "챕터 3을 완주했어요. 달빛 온실 복원을 모두 마치면 겨울 온실과 새 식물이 열립니다.",
            color = Sunlit.Emerald,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
    if (!isDaily && data.stage == stageTotal) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = "모든 스테이지를 완주했어요! 겨울 온실에서 새로운 식물을 키워 도감을 완성해 보세요.",
            color = Sunlit.Emerald,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }

    Spacer(Modifier.height(12.dp))
    if (hasNext) {
        val nextCfg = session.stages.getOrNull(data.stage)
        GlassButton(
            text = "다음 스테이지",
            sub = if (nextCfg != null) "스테이지 ${nextCfg.stage} · ${nextCfg.title}" else null,
            onClick = onNext,
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // v11: 실기기에서 '스테이지 ...'로 잘리던 하단 버튼 줄 — 긴 라벨에 폭을 더 주고,
            // 14sp·좌우 여백 10dp·softWrap=false 한 줄로 한국어 기본 글씨에서도 말줄임이 생기지 않게 했다.
            GlassButton(
                text = "다시 하기",
                primary = false,
                height = 44.dp,
                fontSize = 14.sp,
                horizontalPadding = 10.dp,
                modifier = Modifier.weight(0.82f),
                onClick = onRetry,
            )
            GlassButton(
                text = "스테이지 목록",
                primary = false,
                height = 44.dp,
                fontSize = 14.sp,
                horizontalPadding = 10.dp,
                modifier = Modifier.weight(1.18f),
                onClick = onExit,
            )
        }
    } else {
        GlassButton(text = "스테이지 목록으로", onClick = onExit)
        Spacer(Modifier.height(8.dp))
        GlassButton(text = "다시 하기", primary = false, height = 44.dp, onClick = onRetry)
    }
}

@Composable
private fun FailContent(
    r: StageResult.Failed,
    session: GameSession,
    onRetry: () -> Unit,
    onExit: () -> Unit,
) {
    val data = r.data
    Text(
        text = if (r.config.isDaily) "DAILY · ${r.config.dailyDate} · ${r.config.subtitle}" else "STAGE ${data.stage} · ${r.config.title}",
        color = Sunlit.Emerald,
        fontSize = 11.sp,
        fontWeight = FontWeight.Black,
        letterSpacing = 1.2.sp,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(2.dp))
    Text("아쉬워요!", color = Sunlit.Ink, fontSize = 25.sp, fontWeight = FontWeight.Black)
    Spacer(Modifier.height(6.dp))
    Text(
        text = failReasonText(data.reason),
        color = Sunlit.Warning,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(4.dp))
    Text(
        text = "사용한 이동 ${data.movesUsed}회 · 재화 차감 없이 바로 다시 도전할 수 있어요.",
        color = Sunlit.InkSoft,
        fontSize = 10.5.sp,
        textAlign = TextAlign.Center,
    )

    Spacer(Modifier.height(10.dp))
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (gp in data.goalProgress) {
            val done = gp.achieved
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .creamChip(
                        corner = 12.dp,
                        accent = if (done) Sunlit.Brass else Sunlit.Brass.copy(alpha = 0.45f),
                        top = if (done) Color(0xFFFFFAE8) else Sunlit.CardTop,
                        bottom = if (done) Color(0xFFF5EED8) else Sunlit.CardPale,
                        accentAlpha = if (done) 0.85f else 0.40f,
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = goalShortName(gp.goal),
                    color = Sunlit.InkSoft,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = gp.display,
                    color = if (done) Sunlit.GoldText else Sunlit.Ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (done) "달성" else "미달",
                    color = if (done) Sunlit.GoldText else Sunlit.Warning,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    Spacer(Modifier.height(14.dp))
    GlassButton(text = "즉시 재도전", onClick = onRetry)
    Spacer(Modifier.height(8.dp))
    // Phase 4: 실패 이어하기 — 물방울을 내고 이동 +3회(판당 1회, 이동 소진 실패에서만)
    if (r.newAchievements.isNotEmpty()) {
        AchievementUnlockCard(r.newAchievements)
        Spacer(Modifier.height(8.dp))
    }
    val canRevive = session.canRevive()
    val alreadyRevived = session.reviveAlreadyUsed()
    if (canRevive) {
        GlassButton(
            text = "물방울 ${com.glassterra.core.Rules.REVIVE_DROPLETS}개로 이어하기",
            sub = "이동 +${com.glassterra.core.Rules.REVIVE_MOVES}회 · 판당 1회 · 남은 물방울 ${session.store.droplets()}개",
            primary = false,
            onClick = { session.reviveWithDroplets() },
        )
        Spacer(Modifier.height(8.dp))
    } else if (data.reason == com.glassterra.core.FailReason.MOVES_EXHAUSTED && !alreadyRevived) {
        Text(
            text = "이어하기에는 물방울 ${com.glassterra.core.Rules.REVIVE_DROPLETS}개가 필요해요 · 현재 ${session.store.droplets()}개",
            color = Sunlit.InkSoft,
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
    } else if (alreadyRevived) {
        Text(
            text = "이어하기는 판당 1회만 쓸 수 있어요",
            color = Sunlit.InkSoft,
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
    }
    GlassButton(text = "스테이지 목록", primary = false, height = 44.dp, onClick = onExit)
}

/**
 * v11: 클리어 팝업 안 작은 온실 안내 칩 — 획득한 물방울로 온실에서 식물을 키우고 꾸미도록 이끈다.
 * [onOpenGreenhouse] 가 있으면 오른쪽에 작은 "온실 가기" 버튼을 붙인다(기존 3버튼 레이아웃은 그대로).
 */
@Composable
private fun GreenhouseGuideChip(onOpenGreenhouse: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .creamChip(
                corner = 14.dp,
                accent = Sunlit.DropletDeep,
                top = Color(0xFFF2FAFD),
                bottom = Sunlit.CardPale,
                accentAlpha = 0.70f,
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "💧 얻은 물방울로 '온실' 탭에서 식물을 키우고 꾸며 보세요",
            color = Sunlit.Ink,
            fontSize = 10.sp,
            lineHeight = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        if (onOpenGreenhouse != null) {
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Brush.verticalGradient(listOf(Color(0xFF9CE9C8), Color(0xFF42B491))))
                    .border(1.dp, Sunlit.Brass.copy(alpha = 0.75f), RoundedCornerShape(50))
                    .clickable { onOpenGreenhouse() }
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "온실 가기",
                    color = Color(0xFF08332A),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** 결과 팝업에 보여 주는 "새로 달성한 업적" 카드(Phase 4). */
@Composable
private fun AchievementUnlockCard(list: List<com.glassterra.app.meta.AchievementDef>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFFFF8DC), Color(0xFFFBEFC8))))
            .border(1.dp, Sunlit.Brass.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("★ 업적 달성!", color = Sunlit.GoldText, fontSize = 11.sp, fontWeight = FontWeight.Black)
        for (a in list) {
            Text(
                text = "${a.title} · ${a.rewardText()}",
                color = Sunlit.Ink,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun Breakdown(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .creamChip(
                corner = 12.dp,
                accent = Sunlit.Brass,
                top = Sunlit.CardTop,
                bottom = Sunlit.CardPale,
                accentAlpha = 0.55f,
            )
            .padding(horizontal = 6.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, color = Sunlit.InkSoft, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(value, color = Sunlit.Ink, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 13.sp)
    }
}

/** 별 3개가 획득 수만큼 순서대로 톡 튀어나오는 표시. */
@Composable
private fun StarsDisplay(stars: Int, el: Float) {
    Canvas(modifier = Modifier.width(216.dp).height(72.dp)) {
        val cy = size.height * 0.54f
        val gap = size.width / 3f
        for (i in 0 until 3) {
            val cx = gap * (i + 0.5f)
            val appearAt = 0.22f + 0.15f * i
            val earned = i < stars
            val center = Offset(cx, cy)
            val glowCenter = Offset(cx, cy)
            if (!earned) {
                // 빈 별 (획득하지 못한 별) — 크림 카드 위 옅은 금빛 테두리
                val path = starPath(center, 24.dp.toPx(), 10.5.dp.toPx())
                drawPath(path, Color(0xFFE3ECE4))
                drawPath(path, Sunlit.Brass.copy(alpha = 0.55f), style = Stroke(width = 1.6.dp.toPx()))
                continue
            }
            val p = ((el - appearAt) / 0.30f).coerceIn(0f, 1f)
            if (p <= 0f) {
                val path = starPath(center, 22.dp.toPx(), 9.5.dp.toPx())
                drawPath(path, Color(0xFFE3ECE4))
                continue
            }
            val scale = easeOutBack(p)
            val radius = 27.dp.toPx() * (0.6f + 0.4f * scale)
            val pulse = 0.6f + 0.4f * sin(el * 4f + i)
            drawCircle(Color(0xFFFFD772).copy(alpha = 0.22f * (1f - p) + 0.14f * pulse), radius = radius * 1.35f, center = glowCenter)
            val path = starPath(center, radius, radius * 0.44f)
            drawPath(path, Color(0xFFE9B23C))
            // 위쪽 광택
            drawPath(path, Color(0xFFF9D97E), style = Stroke(width = radius * 0.10f))
            drawCircle(Color.White.copy(alpha = 0.85f * p), radius = radius * 0.13f, center = Offset(cx - radius * 0.22f, cy - radius * 0.28f))
        }
    }
}
