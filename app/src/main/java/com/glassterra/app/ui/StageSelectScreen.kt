package com.glassterra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassterra.app.ProgressStore
import com.glassterra.app.audio.Sfx
import com.glassterra.app.audio.SfxPlayer
import com.glassterra.app.meta.Boosters
import com.glassterra.core.BoosterKind
import com.glassterra.core.DailyChallenge
import com.glassterra.core.StageCatalog
import com.glassterra.core.StageConfig
import java.time.LocalDate

/**
 * 스테이지 선택 / 이어하기 화면 (스테이지 1~20 + 오늘의 일일 도전 + 부스터 충전).
 * 클리어한 스테이지는 별·최고 점수를 보여 주고, 다음 스테이지까지 열려 있다.
 * 상단에 배경음악·효과음·햅틱 토글을 둔다.
 */
@Composable
fun StageSelectScreen(
    store: ProgressStore,
    sfx: SfxPlayer,
    bgmOn: Boolean,
    sfxOn: Boolean,
    hapticsOn: Boolean,
    onToggleBgm: () -> Unit,
    onToggleSfx: () -> Unit,
    onToggleHaptics: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    onOpenAchievements: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onStartStage: (Int) -> Unit,
    onStartDaily: (String) -> Unit = {},
) {
    val version = store.version
    val stages = remember { StageCatalog.loadDefault() }
    val count = stages.size

    val stars = remember(version) { (1..count).map { store.stars(it) } }
    val best = remember(version) { (1..count).map { store.bestScore(it) } }
    val maxCleared = remember(version) { store.maxClearedStage() }
    val next = remember(version) { store.nextStageToPlay() }
    val unlockAll = remember(version) { store.unlockAll }
    val droplets = remember(version) { store.droplets() }
    val seeds = remember(version) { store.seeds() }
    val totalStars = stars.sum()

    // ---- 오늘의 일일 도전 (기기 날짜 기준 YYYY-MM-DD) ----
    val today = remember { LocalDate.now().toString() }
    val todayDaily = remember(today) { DailyChallenge.forDate(today) }
    val dailyCleared = remember(version, today) { store.isDailyCleared(today) }
    val dailyStreak = remember(version) { store.dailyStreak() }
    val dailyBestStreak = remember(version) { store.dailyBestStreak() }
    val dailyBest = remember(version, today) { store.dailyBestScore(today) }
    val dailyBestStars = remember(version, today) { store.dailyBestStars(today) }
    val scissors = remember(version) { store.scissors() }
    val refreshes = remember(version) { store.refreshes() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
    ) {
        Spacer(Modifier.height(6.dp))
        // ---- 헤더 ----
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "GLASS TERRA",
                    color = GT.Text,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp,
                )
                Text(
                    text = "빛과 생명을 모으는 온실 퍼즐",
                    color = GT.TextDim,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            GlassIconButton(
                icon = IconKind.TROPHY,
                size = 32.dp,
                highlighted = true,
                onClick = {
                    sfx.play(Sfx.SELECT, volume = 0.7f)
                    onOpenAchievements()
                },
            )
            Spacer(Modifier.width(5.dp))
            SoundToggles(
                bgmOn = bgmOn, sfxOn = sfxOn, hapticsOn = hapticsOn,
                onToggleBgm = onToggleBgm, onToggleSfx = onToggleSfx, onToggleHaptics = onToggleHaptics,
                onClickSound = { sfx.play(Sfx.SELECT, volume = 0.7f) },
                onOpenSettings = null,
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            StatPill("물방울 $droplets", GT.Droplet)
            StatPill("씨앗 $seeds", GT.Seed)
            StatPill("별 $totalStars / ${store.maxTotalStars()}", GT.Gold)
            Spacer(Modifier.weight(1f))
            GlassIconButton(
                icon = IconKind.HELP,
                size = 28.dp,
                highlighted = true,
                contentDescription = "게임 설명",
                onClick = {
                    sfx.play(Sfx.SELECT, volume = 0.7f)
                    onOpenHelp()
                },
            )
        }
        Spacer(Modifier.height(8.dp))

        // ---- 부스터 재고 · 물방울 충전 (Phase 3) ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BoosterStockChip(
                label = "가위",
                count = scissors,
                accent = Color(0xFFC6EEFF),
                canBuy = Boosters.canRecharge(scissors) && droplets >= Boosters.DROPLET_COST,
                modifier = Modifier.weight(1f),
                onBuy = {
                    if (store.buyBooster(BoosterKind.SCISSORS)) {
                        sfx.play(Sfx.DROPLET, volume = 0.85f)
                    } else {
                        sfx.play(Sfx.ERROR)
                    }
                },
            )
            BoosterStockChip(
                label = "새로고침",
                count = refreshes,
                accent = GT.Accent,
                canBuy = Boosters.canRecharge(refreshes) && droplets >= Boosters.DROPLET_COST,
                modifier = Modifier.weight(1f),
                onBuy = {
                    if (store.buyBooster(BoosterKind.REFRESH)) {
                        sfx.play(Sfx.DROPLET, volume = 0.85f)
                    } else {
                        sfx.play(Sfx.ERROR)
                    }
                },
            )
        }
        Spacer(Modifier.height(8.dp))

        // ---- 오늘의 일일 도전 카드 ----
        DailyChallengeCard(
            date = today,
            templateName = todayDaily.subtitle,
            hint = todayDaily.hint,
            cleared = dailyCleared,
            streak = dailyStreak,
            bestStreak = dailyBestStreak,
            bestScore = dailyBest,
            bestStars = dailyBestStars,
            onClick = {
                sfx.play(Sfx.SELECT)
                onStartDaily(today)
            },
        )

        Spacer(Modifier.height(8.dp))

        // ---- 이어하기 ----
        val nextCfg = stages[next - 1]
        GlassButton(
            text = if (maxCleared == 0) "시작하기" else "이어하기",
            sub = "스테이지 $next · ${nextCfg.title} · ${nextCfg.goals.joinToString(" + ") { goalSummary(it) }}",
            height = 56.dp,
            subMaxLines = 1,
            onClick = {
                sfx.play(Sfx.SELECT)
                onStartStage(next - 1)
            },
        )

        Spacer(Modifier.height(8.dp))

        // ---- 스테이지 1~20 카드 (2열 스크롤 그리드) ----
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(stages) { idx, cfg ->
                StageCard(
                    cfg = cfg,
                    stars = stars[idx],
                    best = best[idx],
                    unlocked = store.isStageUnlocked(cfg.stage),
                    onClick = {
                        sfx.play(Sfx.SELECT)
                        onStartStage(idx)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        // ---- 바닥: 설정 · 테스트용 전체 열기 · 버전 문구 ----
        // 좁은 화면·큰 글씨에서도 겹치지 않게 설정과 전체 열기 버튼을 한 줄에 두고,
        // 버전 문구는 그 아래 자기 줄에 한 줄(넘치면 말줄임표)로 둔다.
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                if (onOpenSettings != null) {
                    GlassIconButton(
                        icon = IconKind.SETTINGS,
                        size = 30.dp,
                        highlighted = true,
                        onClick = {
                            sfx.play(Sfx.SELECT, volume = 0.7f)
                            onOpenSettings()
                        },
                    )
                }
                Spacer(Modifier.weight(1f))
                GlassTextButton(
                    text = if (unlockAll) "전체 열기 끄기" else "모든 스테이지·온실 열기",
                    color = GT.Accent,
                    onClick = {
                        sfx.play(Sfx.SELECT)
                        store.unlockAll = !unlockAll
                    },
                )
            }
            Text(
                text = "v0.9.0-visual 빌드 · 기록은 이 기기에 저장",
                color = GT.TextDim.copy(alpha = 0.65f),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun StageCard(
    cfg: StageConfig,
    stars: Int,
    best: Int,
    unlocked: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val cleared = stars > 0
    val accent = when {
        !unlocked -> GT.Line.copy(alpha = 0.45f)
        cleared -> GT.Gold
        else -> GT.Line
    }
    Box(
        modifier = modifier
            .height(92.dp)
            .glassPanel(
                corner = 16.dp,
                top = if (cleared) Color(0xFF205964) else Color(0xFF1A4A55),
                mid = if (cleared) Color(0xFF113C47) else Color(0xFF0E3540),
                bottom = Color(0xFF08242C),
                accent = accent,
                accentAlpha = when {
                    !unlocked -> 0.30f
                    cleared -> 0.72f
                    else -> 0.50f
                },
                oakRim = cleared,
                oakWidth = 2.dp,
                elevation = if (unlocked) 4.dp else 1.dp,
                sheen = if (unlocked) 0.9f else 0.4f,
            )
            .clickable(enabled = unlocked) { onClick() }
            .padding(horizontal = 9.dp, vertical = 6.dp),
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (cleared) GT.Gold.copy(alpha = 0.22f) else Color(0xFF0A2A32))
                        .border(
                            1.dp,
                            if (cleared) GT.Gold.copy(alpha = 0.65f) else GT.Line.copy(alpha = 0.35f),
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${cfg.stage}",
                        color = if (cleared) GT.Gold else if (unlocked) GT.Text else GT.TextDim.copy(alpha = 0.5f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = cfg.title,
                    color = if (unlocked) GT.Text else GT.TextDim.copy(alpha = 0.45f),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!unlocked) {
                Text(
                    text = "잠김 · 이전 스테이지를 클리어하면 열려요",
                    color = GT.TextDim.copy(alpha = 0.5f),
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    text = cfg.goals.joinToString(" + ") { goalSummary(it) },
                    color = GT.TextDim,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // Phase 2·3 기믹 표시
                val gimmicks = buildList {
                    if (cfg.hasPrism) add("프리즘")
                    if (cfg.sunflowerEnabled) add("태양꽃")
                    if (cfg.sealed.isNotEmpty()) add("봉인 유리")
                    if (cfg.scissorStart > 0) add("가위")
                    if (cfg.refreshStart > 0) add("새로고침")
                }
                if (gimmicks.isNotEmpty()) {
                    Text(
                        text = gimmicks.joinToString(" · "),
                        color = GT.Accent.copy(alpha = 0.9f),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                StarRating(stars = stars, starSize = 10.dp, spacing = 2.dp)
                if (best > 0) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "최고 ${formatScore(best)}",
                        color = GT.TextDim.copy(alpha = 0.8f),
                        fontSize = 8.5.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** 부스터 재고 표시 + 물방울로 1개 충전하는 작은 칩 (Phase 3). */
@Composable
private fun BoosterStockChip(
    label: String,
    count: Int,
    accent: Color,
    canBuy: Boolean,
    modifier: Modifier = Modifier,
    onBuy: () -> Unit,
) {
    val full = count >= Boosters.MAX_STOCK
    val pillTint = if (canBuy) accent else GT.TextDim.copy(alpha = 0.6f)
    Row(
        modifier = modifier
            .glassChip(
                corner = 12.dp,
                accent = accent,
                top = Color(0xFF1A4A55),
                bottom = Color(0xFF0A2A32),
                accentAlpha = 0.45f,
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = GT.Text, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.width(4.dp))
        Text("x$count", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 1)
        Spacer(Modifier.weight(1f))
        // v0.8.1-ui: "+10 물방울" 전체 문구가 칩 폭에 밀려 잘리던 문제를 고쳐
        // 물방울 아이콘 + "+10" 짧은 표기로 바꿨다(칩 안에 여유 폭 확보).
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (canBuy) accent.copy(alpha = 0.18f) else Color(0xFF0A242A))
                .border(1.dp, accent.copy(alpha = if (canBuy) 0.55f else 0.20f), RoundedCornerShape(50))
                .semantics { contentDescription = if (full) "$label 가득" else "물방울 ${Boosters.DROPLET_COST}개로 $label 충전" }
                .clickable(enabled = canBuy) { onBuy() }
                .padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (full) {
                Text("가득", color = pillTint, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            } else {
                DropletGlyph(color = pillTint, modifier = Modifier.size(9.dp))
                Text(
                    text = "+${Boosters.DROPLET_COST}",
                    color = pillTint,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 물방울 아이콘 — 충전 칩에 쓰는 작은 물방울 글리프. */
@Composable
private fun DropletGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.02f)
            cubicTo(w * 0.86f, h * 0.40f, w * 0.95f, h * 0.62f, w * 0.95f, h * 0.70f)
            cubicTo(w * 0.95f, h * 0.88f, w * 0.75f, h * 0.99f, w * 0.50f, h * 0.99f)
            cubicTo(w * 0.25f, h * 0.99f, w * 0.05f, h * 0.88f, w * 0.05f, h * 0.70f)
            cubicTo(w * 0.05f, h * 0.62f, w * 0.14f, h * 0.40f, w * 0.50f, h * 0.02f)
            close()
        }
        drawPath(path, color)
    }
}

/** 오늘의 일일 도전 카드: 날짜 기반 고정 판 · 연속 클리어 일수 · 오늘 클리어 여부. */
@Composable
private fun DailyChallengeCard(
    date: String,
    templateName: String,
    hint: String,
    cleared: Boolean,
    streak: Int,
    bestStreak: Int,
    bestScore: Int,
    bestStars: Int,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassPanel(
                corner = 16.dp,
                top = Color(0xFF25476A),
                mid = Color(0xFF163150),
                bottom = Color(0xFF0C1E34),
                accent = if (cleared) GT.Gold else Color(0xFF8FD0FF),
                accentAlpha = if (cleared) 0.75f else 0.55f,
                oakRim = cleared,
                oakWidth = 2.5.dp,
                elevation = 5.dp,
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("일일 도전", color = Color(0xFFBEE3FF), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Spacer(Modifier.width(6.dp))
                Text(date, color = GT.TextDim, fontSize = 10.sp)
                if (streak > 0) {
                    Spacer(Modifier.width(6.dp))
                    Text("연속 ${streak}일", color = GT.GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(
                text = templateName,
                color = GT.Text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (cleared) "오늘 클리어! 다시 도전하거나 내일 또 만나요" else hint,
                color = if (cleared) GT.GoldLight else GT.TextDim,
                fontSize = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            if (cleared) {
                StarRating(stars = bestStars, starSize = 10.dp, spacing = 2.dp)
                if (bestScore > 0) {
                    Text("최고 ${formatScore(bestScore)}", color = GT.TextDim, fontSize = 8.5.sp, maxLines = 1)
                }
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF8FD0FF).copy(alpha = 0.2f))
                        .border(1.dp, Color(0xFF8FD0FF).copy(alpha = 0.7f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text("도전", color = Color(0xFFD6F0FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (bestStreak > 0) {
                Text("최고 연속 ${bestStreak}일", color = GT.TextDim.copy(alpha = 0.75f), fontSize = 8.sp, maxLines = 1)
            }
        }
    }
}
