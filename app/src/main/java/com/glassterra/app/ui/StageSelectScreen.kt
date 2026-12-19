package com.glassterra.app.ui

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassterra.app.ProgressStore
import com.glassterra.app.audio.Sfx
import com.glassterra.app.audio.SfxPlayer
import com.glassterra.core.StageCatalog
import com.glassterra.core.StageConfig

/**
 * 스테이지 선택 / 이어하기 화면 (스테이지 1~15).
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
    onStartStage: (Int) -> Unit,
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
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 3.sp,
                )
                Text(
                    text = "빛과 생명을 모으는 유리 온실 퍼즐",
                    color = GT.TextDim,
                    fontSize = 11.sp,
                )
            }
            SoundToggles(
                bgmOn = bgmOn, sfxOn = sfxOn, hapticsOn = hapticsOn,
                onToggleBgm = onToggleBgm, onToggleSfx = onToggleSfx, onToggleHaptics = onToggleHaptics,
                onClickSound = { sfx.play(Sfx.SELECT, volume = 0.7f) },
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            StatPill("물방울 $droplets", GT.Droplet)
            StatPill("씨앗 $seeds", GT.Seed)
            StatPill("별 $totalStars / ${store.maxTotalStars()}", GT.Gold)
        }
        Spacer(Modifier.height(10.dp))

        // ---- 이어하기 ----
        val nextCfg = stages[next - 1]
        GlassButton(
            text = if (maxCleared == 0) "시작하기" else "이어하기",
            sub = "스테이지 $next · ${nextCfg.title} — ${nextCfg.goals.joinToString(" + ") { goalSummary(it) }}",
            height = 60.dp,
            onClick = {
                sfx.play(Sfx.SELECT)
                onStartStage(next - 1)
            },
        )

        Spacer(Modifier.height(10.dp))

        // ---- 스테이지 1~15 카드 (2열 스크롤 그리드) ----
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

        // ---- 바닥: 테스트용 전체 열기 ----
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Phase 2 빌드 · 별과 기록은 이 기기에 저장",
                color = GT.TextDim.copy(alpha = 0.65f),
                fontSize = 10.sp,
                modifier = Modifier.weight(1f),
            )
            GlassTextButton(
                text = if (unlockAll) "전체 열기 끄기" else "모든 스테이지 열기",
                color = GT.Accent,
                onClick = {
                    sfx.play(Sfx.SELECT)
                    store.unlockAll = !unlockAll
                },
            )
        }
        Spacer(Modifier.height(2.dp))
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
    val shape = RoundedCornerShape(16.dp)
    val cleared = stars > 0
    val borderColor = when {
        !unlocked -> GT.Line.copy(alpha = 0.14f)
        cleared -> GT.Gold.copy(alpha = 0.55f)
        else -> GT.Line.copy(alpha = 0.45f)
    }
    val bg = if (cleared) {
        Brush.linearGradient(listOf(Color(0xFF13424A), Color(0xFF0A2830)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF0E323A), Color(0xFF082129)))
    }
    Box(
        modifier = modifier
            .height(92.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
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
                // Phase 2 기믹 표시
                val gimmicks = buildList {
                    if (cfg.hasPrism) add("프리즘")
                    if (cfg.sunflowerEnabled) add("태양꽃")
                    if (cfg.sealed.isNotEmpty()) add("봉인 유리")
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
