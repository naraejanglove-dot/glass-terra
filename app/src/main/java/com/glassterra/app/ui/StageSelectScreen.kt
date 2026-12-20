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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import kotlin.math.cos
import kotlin.math.sin

/**
 * 스테이지 선택 / 이어하기 화면 (스테이지 1~30 + 오늘의 일일 도전 + 부스터 충전).
 *
 * v12: v2.10 「햇살 온실」 톤 — 화사한 에메랄드/세이지 배경 위에 반투명 크림 유리 카드와
 * 금빛/황동 테두리, 짙은 숲녹색·브론즈 글자로 전면 리뉴얼. 상단에 `GLASS TERRA` 보태니컬
 * 엠블럼 배너를 두어 첫 화면 인상을 끌어올렸다.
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
        // ---- v12: GLASS TERRA 보태니컬 엠블럼 타이틀 배너 ----
        GlassTerraBanner(
            onOpenAchievements = {
                sfx.play(Sfx.SELECT, volume = 0.7f)
                onOpenAchievements()
            },
            onOpenHelp = {
                sfx.play(Sfx.SELECT, volume = 0.7f)
                onOpenHelp()
            },
        )
        Spacer(Modifier.height(6.dp))

        // ---- 능력치 알약 (물방울·씨앗·별) ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatPill("물방울 $droplets", Sunlit.DropletDeep)
            StatPill("씨앗 $seeds", Sunlit.EmeraldBright)
            StatPill("별 $totalStars / ${store.maxTotalStars()}", Sunlit.Brass)
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))

        // ---- 부스터 재고 · 물방울 충전 (Phase 3) ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BoosterStockChip(
                label = "가위",
                count = scissors,
                accent = Color(0xFF1D6E92),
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
                accent = Sunlit.Emerald,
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

        // ---- 스테이지 1~30 카드 (2열 스크롤 그리드) ----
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

        // ---- 바닥: 설정 · 사운드 토글 · 전체 열기 · 버전 문구 ----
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
                    Spacer(Modifier.width(4.dp))
                }
                SoundToggles(
                    bgmOn = bgmOn, sfxOn = sfxOn, hapticsOn = hapticsOn,
                    onToggleBgm = onToggleBgm, onToggleSfx = onToggleSfx, onToggleHaptics = onToggleHaptics,
                    onClickSound = { sfx.play(Sfx.SELECT, volume = 0.7f) },
                    onOpenSettings = null,
                )
                Spacer(Modifier.weight(1f))
                GlassTextButton(
                    text = if (unlockAll) "전체 열기 끄기" else "모든 스테이지·온실 열기",
                    color = if (unlockAll) Sunlit.Warning else Sunlit.Emerald,
                    onClick = {
                        sfx.play(Sfx.SELECT)
                        store.unlockAll = !unlockAll
                    },
                )
            }
            Text(
                text = "v1.0.0-rc1 빌드 · 기록은 이 기기에 저장",
                color = Sunlit.InkSoft.copy(alpha = 0.82f),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 2.dp),
            )
            Spacer(Modifier.height(2.dp))
        }
    }
}

/**
 * v12 스테이지 선택 상단 — `GLASS TERRA` 보태니컬 엠블럼 타이틀 배너.
 * 반투명 크림 유리 위에 유리 돔·햇살·잎사귀 엠블럼과 금빛 장식 잎을 얹었다.
 */
@Composable
private fun GlassTerraBanner(
    onOpenAchievements: () -> Unit,
    onOpenHelp: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .creamPanel(
                corner = 22.dp,
                top = Color(0xFFFFFDF4),
                mid = Color(0xFFF8F5E6),
                bottom = Color(0xFFE9F4EA),
                accent = Sunlit.Brass,
                accentAlpha = 0.90f,
                oakRim = false,
                elevation = 8.dp,
                sheen = 1f,
            ),
    ) {
        // 배너 모서리의 은은한 금빛 잎·덩굴 장식
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            // 오른쪽 위 금빛 덩굴
            drawArc(
                color = Sunlit.Brass.copy(alpha = 0.34f),
                startAngle = 150f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(w * 0.66f, -h * 0.55f),
                size = androidx.compose.ui.geometry.Size(w * 0.52f, h * 1.5f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
            )
            // 왼쪽 아래 잎사귀 두 장
            for (k in 0..1) {
                val cx = w * (0.05f + 0.045f * k)
                val cy = h * (0.82f - 0.22f * k)
                drawOval(
                    color = Sunlit.Leaf.copy(alpha = 0.26f),
                    topLeft = Offset(cx - 12.dp.toPx(), cy - 4.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(24.dp.toPx(), 8.dp.toPx()),
                )
            }
            // 반짝이는 빛가루
            for (i in 0 until 5) {
                val px = w * (0.58f + 0.07f * i)
                val py = h * (0.30f + 0.10f * ((i * 3) % 4) - 0.04f * i)
                drawPath(
                    starPath(Offset(px, py), (3.0f + (i % 2)) * density, 0.9f * density, points = 4, rotationDeg = 0f),
                    Sunlit.Brass.copy(alpha = 0.30f + 0.08f * (i % 3)),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BotanicalEmblem(Modifier.size(48.dp))
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "GLASS TERRA",
                    color = Sunlit.Ink,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.4.sp,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = "빛과 생명을 모으는 온실 퍼즐",
                    color = Sunlit.Bronze,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(4.dp))
            GlassIconButton(
                icon = IconKind.TROPHY,
                size = 32.dp,
                highlighted = true,
                onClick = onOpenAchievements,
            )
            Spacer(Modifier.width(4.dp))
            GlassIconButton(
                icon = IconKind.HELP,
                size = 30.dp,
                highlighted = true,
                contentDescription = "게임 설명",
                onClick = onOpenHelp,
            )
        }
    }
}

/** GLASS TERRA 보태니컬 엠블럼 — 금빛 고리 안의 유리 돔 온실·햇살·잎사귀. */
@Composable
private fun BotanicalEmblem(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val c = Offset(w * 0.5f, h * 0.5f)
        val r = minOf(w, h) * 0.5f

        // 메달리아 바탕: 크림 → 민트 유리 + 황동 고리
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, Color(0xFFF1FAF0), Color(0xFFDDF1E4)),
                center = Offset(c.x - r * 0.25f, c.y - r * 0.30f),
                radius = r * 1.5f,
            ),
            radius = r * 0.96f,
            center = c,
        )
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(Sunlit.BrassHi, Sunlit.Brass, Sunlit.BrassDeep),
                start = Offset(c.x - r, c.y - r),
                end = Offset(c.x + r, c.y + r),
            ),
            radius = r * 0.96f,
            center = c,
            style = Stroke(width = r * 0.11f),
        )
        drawCircle(Color.White.copy(alpha = 0.75f), radius = r * 0.82f, center = c, style = Stroke(width = r * 0.035f))

        // 유리 돔 아치 (반원 + 세로 살대 + 바닥선)
        val domeTop = c.y - r * 0.06f
        val domeR = r * 0.56f
        val domeStroke = r * 0.085f
        drawArc(
            color = Sunlit.Emerald,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(c.x - domeR, domeTop - domeR),
            size = androidx.compose.ui.geometry.Size(domeR * 2f, domeR * 2f),
            style = Stroke(width = domeStroke, cap = StrokeCap.Round),
        )
        // 유리 돔 안쪽 은은한 하늘빛
        drawArc(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFBFEFE0).copy(alpha = 0.85f), Color(0xFFE7F8EE).copy(alpha = 0.25f)),
                startY = domeTop - domeR,
                endY = domeTop,
            ),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(c.x - domeR, domeTop - domeR),
            size = androidx.compose.ui.geometry.Size(domeR * 2f, domeR * 2f),
        )
        // 세로 살대 2개 + 가운데 살대
        for (k in listOf(-0.52f, 0.52f)) {
            val x0 = c.x + domeR * k
            val yTop = domeTop - domeR * kotlin.math.sqrt((1f - k * k).coerceAtLeast(0f))
            drawLine(Sunlit.Emerald.copy(alpha = 0.75f), Offset(x0, yTop), Offset(x0, domeTop), strokeWidth = r * 0.05f, cap = StrokeCap.Round)
        }
        drawLine(Sunlit.Emerald.copy(alpha = 0.75f), Offset(c.x, domeTop - domeR), Offset(c.x, domeTop), strokeWidth = r * 0.05f, cap = StrokeCap.Round)
        // 돔 바닥선
        drawLine(Sunlit.Emerald, Offset(c.x - domeR * 1.06f, domeTop), Offset(c.x + domeR * 1.06f, domeTop), strokeWidth = domeStroke, cap = StrokeCap.Round)

        // 작은 햇살 (금빛 해 + 광선)
        val sun = Offset(c.x, c.y + r * 0.10f)
        drawCircle(Sunlit.BrassHi, radius = r * 0.125f, center = sun)
        drawCircle(Sunlit.Brass, radius = r * 0.125f, center = sun, style = Stroke(width = r * 0.035f))
        for (k in 0 until 6) {
            val a = Math.toRadians(k * 60.0)
            val dx = cos(a).toFloat()
            val dy = sin(a).toFloat()
            drawLine(
                color = Sunlit.BrassDeep.copy(alpha = 0.9f),
                start = Offset(sun.x + dx * r * 0.19f, sun.y + dy * r * 0.19f),
                end = Offset(sun.x + dx * r * 0.29f, sun.y + dy * r * 0.29f),
                strokeWidth = r * 0.05f,
                cap = StrokeCap.Round,
            )
        }

        // 아래쪽 잎사귀 두 장 + 금빛 잎맥
        for (side in intArrayOf(-1, 1)) {
            val base = Offset(c.x + side * r * 0.18f, domeTop + r * 0.20f)
            val tip = Offset(c.x + side * r * 0.72f, domeTop + r * 0.02f)
            val mid = Offset((base.x + tip.x) / 2f, (base.y + tip.y) / 2f - r * 0.13f)
            val leaf = Path().apply {
                moveTo(base.x, base.y)
                quadraticBezierTo(mid.x, mid.y - r * 0.10f, tip.x, tip.y)
                quadraticBezierTo(mid.x, mid.y + r * 0.14f, base.x, base.y)
                close()
            }
            drawPath(
                path = leaf,
                brush = Brush.linearGradient(
                    colors = listOf(Sunlit.Leaf, Sunlit.LeafDeep),
                    start = base,
                    end = tip,
                ),
            )
            drawLine(Sunlit.BrassHi.copy(alpha = 0.9f), base, tip, strokeWidth = r * 0.04f, cap = StrokeCap.Round)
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
        !unlocked -> Sunlit.Brass.copy(alpha = 0.38f)
        cleared -> Sunlit.Brass
        else -> Sunlit.EmeraldBright
    }
    val topCol = when {
        !unlocked -> Color(0xFFF1F4EF)
        cleared -> Color(0xFFFFFDF4)
        else -> Color(0xFFFCFEF7)
    }
    val midCol = when {
        !unlocked -> Color(0xFFE9EFEA)
        cleared -> Color(0xFFF8F2E2)
        else -> Sunlit.CardMid
    }
    val botCol = if (!unlocked) Color(0xFFE0E8E2) else Sunlit.CardBottom
    Box(
        modifier = modifier
            .height(92.dp)
            .creamPanel(
                corner = 16.dp,
                top = topCol,
                mid = midCol,
                bottom = botCol,
                accent = accent,
                accentAlpha = when {
                    !unlocked -> 0.30f
                    cleared -> 0.85f
                    else -> 0.60f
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
                        .background(
                            when {
                                cleared -> Brush.verticalGradient(listOf(Sunlit.BrassHi, Sunlit.Brass))
                                unlocked -> Brush.verticalGradient(listOf(Color(0xFFE7F6EC), Color(0xFFD2EDDF)))
                                else -> Brush.verticalGradient(listOf(Color(0xFFE7ECE8), Color(0xFFDAE2DC)))
                            },
                        )
                        .border(
                            1.dp,
                            when {
                                cleared -> Sunlit.BrassDeep.copy(alpha = 0.85f)
                                unlocked -> Sunlit.EmeraldBright.copy(alpha = 0.75f)
                                else -> Color(0xFFBFCBC3)
                            },
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${cfg.stage}",
                        color = when {
                            cleared -> Sunlit.Ink
                            unlocked -> Sunlit.Emerald
                            else -> Sunlit.InkSoft.copy(alpha = 0.55f)
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = cfg.title,
                    color = if (unlocked) Sunlit.Ink else Sunlit.InkSoft.copy(alpha = 0.60f),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!unlocked) {
                Text(
                    text = "잠김 · 이전 스테이지를 클리어하면 열려요",
                    color = Sunlit.InkSoft.copy(alpha = 0.62f),
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    text = cfg.goals.joinToString(" + ") { goalSummary(it) },
                    color = Sunlit.InkSoft,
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
                        color = Sunlit.Emerald,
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
                        color = Sunlit.InkSoft.copy(alpha = 0.90f),
                        fontSize = 8.5.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** 부스터 재고 표시 + 물방울로 1개 충전하는 작은 크림 칩 (Phase 3). */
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
    val pillTint = if (canBuy) accent else Sunlit.InkSoft.copy(alpha = 0.72f)
    Row(
        modifier = modifier
            .creamChip(
                corner = 12.dp,
                accent = accent,
                top = Sunlit.CardTop,
                bottom = Sunlit.CardPale,
                accentAlpha = 0.62f,
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Sunlit.Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.width(4.dp))
        Text("x$count", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 1)
        Spacer(Modifier.weight(1f))
        // v0.8.1-ui: "물방울 +10" 전체 문구가 칩 폭에 밀려 잘리던 문제를 고쳐
        // 물방울 아이콘 + "+10" 짧은 표기로 바꿨다(칩 안에 여유 폭 확보).
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (canBuy) Sunlit.EmeraldPale else Color(0xFFE6EEE8))
                .border(1.dp, accent.copy(alpha = if (canBuy) 0.70f else 0.28f), RoundedCornerShape(50))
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
            .creamPanel(
                corner = 16.dp,
                top = Color(0xFFFFFDF5),
                mid = Color(0xFFF4F6EC),
                bottom = Color(0xFFE3F1EF),
                accent = if (cleared) Sunlit.Brass else Sunlit.EmeraldBright,
                accentAlpha = if (cleared) 0.90f else 0.65f,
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
                Text("일일 도전", color = Sunlit.Emerald, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.0.sp)
                Spacer(Modifier.width(6.dp))
                Text(date, color = Sunlit.InkSoft, fontSize = 10.sp)
                if (streak > 0) {
                    Spacer(Modifier.width(6.dp))
                    Text("연속 ${streak}일", color = Sunlit.GoldText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(
                text = templateName,
                color = Sunlit.Ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (cleared) "오늘 클리어! 다시 도전하거나 내일 또 만나요" else hint,
                color = if (cleared) Sunlit.GoldText else Sunlit.InkSoft,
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
                    Text("최고 ${formatScore(bestScore)}", color = Sunlit.InkSoft, fontSize = 8.5.sp, maxLines = 1)
                }
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Brush.verticalGradient(listOf(Color(0xFF9CE9C8), Color(0xFF42B491))))
                        .border(1.dp, Sunlit.Brass.copy(alpha = 0.80f), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text("도전", color = Color(0xFF08332A), fontSize = 11.sp, fontWeight = FontWeight.Black)
                }
            }
            if (bestStreak > 0) {
                Text("최고 연속 ${bestStreak}일", color = Sunlit.InkSoft.copy(alpha = 0.85f), fontSize = 8.sp, maxLines = 1)
            }
        }
    }
}
