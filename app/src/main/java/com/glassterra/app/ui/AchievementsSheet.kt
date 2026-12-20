package com.glassterra.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassterra.app.ProgressStore
import com.glassterra.app.game.FrameClock
import com.glassterra.app.meta.AchievementCategory
import com.glassterra.app.meta.AchievementDef
import com.glassterra.app.meta.Achievements

/**
 * 업적(도전과제) 시트 (Phase 4).
 * 12개 업적의 달성 여부·진행도·보상을 보여 준다. 달성한 업적은 보상을 한 번만 지급받는다.
 *
 * v12: v2.10 「햇살 온실」 톤 — 크림 유리 + 금빛 테두리 + 짙은 숲녹색 글자.
 */
@Composable
fun AchievementsSheet(
    store: ProgressStore,
    onClose: () -> Unit,
) {
    val version = store.version
    val state = remember(version) { store.achievementState() }
    val unlocked = remember(version) { store.unlockedAchievementIds() }
    val done = unlocked.size
    val total = Achievements.count()
    val droplets = remember(version) { store.droplets() }
    val seeds = remember(version) { store.seeds() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Sunlit.Scrim.copy(alpha = 0.74f))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 22.dp)
                .fillMaxWidth()
                .creamPanel(
                    corner = 24.dp,
                    accent = Sunlit.Brass,
                    accentAlpha = 0.90f,
                    oakRim = true,
                    oakWidth = 6.dp,
                    elevation = 18.dp,
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("업적", color = Sunlit.Ink, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Text(
                        text = "달성 $done / $total · 업적을 달성하면 물방울·씨앗을 받아요",
                        color = Sunlit.InkSoft,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                StatPill("물방울 $droplets", Sunlit.DropletDeep)
                Spacer(Modifier.width(4.dp))
                StatPill("씨앗 $seeds", Sunlit.EmeraldBright)
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (k in 0 until total) {
                    val on = Achievements.LIST[k].id in unlocked
                    Box(
                        Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (on) Sunlit.Brass else Color(0xFFD8E5DD))
                            .border(1.dp, Sunlit.Brass.copy(alpha = if (on) 0.85f else 0.30f), RoundedCornerShape(50)),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                for (a in Achievements.LIST) {
                    AchievementRow(def = a, unlocked = a.id in unlocked, state = state)
                }
            }
            Spacer(Modifier.height(10.dp))
            GlassButton(text = "닫기", onClick = onClose)
        }
    }
}

/**
 * 게임 밖(온실·도감)에서 업적을 달성했을 때 화면 위쪽에 잠깐 보여 주는 토스트(Phase 4).
 * [untilMs] 가 지나면 자동으로 그려지지 않는다.
 */
@Composable
fun AchievementToast(
    list: List<AchievementDef>,
    untilMs: Long,
    clock: FrameClock,
    modifier: Modifier = Modifier,
) {
    if (list.isEmpty()) return
    // v14: 프레임 시계는 graphicsLayer 람다 안에서만 읽는다 — 토스트가 떠 있는 동안 재구성이 없다.
    Column(
        modifier = modifier
            .padding(top = 10.dp, start = 18.dp, end = 18.dp)
            .graphicsLayer {
                val now = clock.nowMs
                val total = (untilMs - now).coerceAtLeast(1L)
                val elapsed = 2800L - total
                val alphaIn = (elapsed / 200f).coerceIn(0f, 1f)
                val fadeOut = (total / 450f).coerceIn(0f, 1f)
                alpha = minOf(alphaIn, fadeOut)
                translationY = (1f - alphaIn) * -24f
            }
            .fillMaxWidth()
            .creamPanel(
                corner = 16.dp,
                top = Color(0xFFFFFAE6),
                mid = Color(0xFFFDF3D2),
                bottom = Color(0xFFF8ECC4),
                accent = Sunlit.Brass,
                accentAlpha = 0.95f,
                oakRim = true,
                oakWidth = 3.dp,
                elevation = 10.dp,
            )
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("★ 업적 달성!", color = Sunlit.GoldText, fontSize = 12.sp, fontWeight = FontWeight.Black)
        for (a in list) {
            Text(
                text = "${a.title} · ${a.rewardText()}",
                color = Sunlit.Ink,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun AchievementRow(
    def: AchievementDef,
    unlocked: Boolean,
    state: com.glassterra.app.meta.AchievementState,
) {
    val accent = when (def.category) {
        AchievementCategory.PUZZLE -> Sunlit.Emerald
        AchievementCategory.GARDEN -> Sunlit.Meadow
        AchievementCategory.DAILY -> Sunlit.DropletDeep
    }
    val cur = def.current(state)
    val frac = if (def.target <= 0) 0f else cur.toFloat() / def.target
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .creamChip(
                corner = 16.dp,
                accent = if (unlocked) Sunlit.Brass else accent.copy(alpha = 0.70f),
                top = if (unlocked) Color(0xFFFFFAE6) else Sunlit.CardTop,
                bottom = if (unlocked) Color(0xFFEAF5EB) else Sunlit.CardPale,
                accentAlpha = if (unlocked) 0.90f else 0.55f,
            )
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 왼쪽 배지: 달성 = 금빛 별, 미달성 = 범주 색 원
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    if (unlocked) {
                        Brush.verticalGradient(listOf(Sunlit.BrassHi, Sunlit.Brass))
                    } else {
                        Brush.verticalGradient(listOf(accent.copy(alpha = 0.14f), accent.copy(alpha = 0.08f)))
                    },
                )
                .border(
                    1.dp,
                    if (unlocked) Sunlit.BrassDeep.copy(alpha = 0.85f) else accent.copy(alpha = 0.45f),
                    RoundedCornerShape(50),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (unlocked) "★" else def.category.labelKo.take(1),
                color = if (unlocked) Sunlit.Ink else accent,
                fontSize = if (unlocked) 16.sp else 12.sp,
                fontWeight = FontWeight.Black,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = def.title,
                    color = Sunlit.Ink,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = def.category.labelKo,
                    color = accent,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (unlocked) "달성" else def.progressText(state),
                    color = if (unlocked) Sunlit.GoldText else Sunlit.InkSoft,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(def.description, color = Sunlit.InkSoft, fontSize = 10.sp, lineHeight = 13.sp)
            Spacer(Modifier.height(4.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFFD8E5DD)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(if (unlocked) 1f else frac.coerceIn(0f, 1f))
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (unlocked) Sunlit.Brass else accent.copy(alpha = 0.85f)),
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = "보상 · ${def.rewardText()}",
                color = if (unlocked) Sunlit.GoldText else Sunlit.InkSoft.copy(alpha = 0.85f),
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
