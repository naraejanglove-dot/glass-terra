package com.glassterra.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
 * 스테이지 선택 / 이어하기 화면.
 * 클리어한 스테이지는 별·최고 점수를 보여 주고, 다음 스테이지까지 열려 있다.
 */
@Composable
fun StageSelectScreen(
    store: ProgressStore,
    sfx: SfxPlayer,
    onStartStage: (Int) -> Unit,
) {
    val version = store.version
    val stages = remember { StageCatalog.loadDefault() }

    val stars = remember(version) { (1..10).map { store.stars(it) } }
    val best = remember(version) { (1..10).map { store.bestScore(it) } }
    val maxCleared = remember(version) { store.maxClearedStage() }
    val next = remember(version) { store.nextStageToPlay() }
    val unlockAll = remember(version) { store.unlockAll }
    val droplets = remember(version) { store.droplets() }
    val seeds = remember(version) { store.seeds() }
    val totalStars = stars.sum()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        // ---- 헤더 ----
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "GLASS TERRA",
                    color = GT.Text,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 3.5.sp,
                )
                Text(
                    text = "빛과 생명을 모으는 유리 온실 퍼즐",
                    color = GT.TextDim,
                    fontSize = 11.5.sp,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatPill("물방울 $droplets", GT.Droplet)
                    StatPill("씨앗 $seeds", GT.Seed)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "별 $totalStars / 30",
                    color = GT.Gold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- 이어하기 ----
        val nextCfg = stages[next - 1]
        GlassButton(
            text = if (maxCleared == 0) "시작하기" else "이어하기",
            sub = "스테이지 $next · ${nextCfg.title} — ${nextCfg.goals.joinToString(" + ") { goalSummary(it) }}",
            height = 62.dp,
            onClick = {
                sfx.play(Sfx.SELECT)
                onStartStage(next - 1)
            },
        )

        Spacer(Modifier.height(12.dp))

        // ---- 스테이지 1~10 카드 (2열 × 5행) ----
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (row in 0 until 5) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (col in 0 until 2) {
                        val idx = row * 2 + col
                        val cfg = stages[idx]
                        StageCard(
                            cfg = cfg,
                            stars = stars[idx],
                            best = best[idx],
                            unlocked = store.isStageUnlocked(cfg.stage),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onClick = {
                                sfx.play(Sfx.SELECT)
                                onStartStage(idx)
                            },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // ---- 바닥: 테스트용 전체 열기 ----
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Phase 1 손맛 테스트 빌드 · 별과 기록은 이 기기에 저장",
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
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
            .clickable(enabled = unlocked) { onClick() }
            .padding(horizontal = 9.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(30.dp)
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
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = cfg.title,
                    color = if (unlocked) GT.Text else GT.TextDim.copy(alpha = 0.45f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                if (!unlocked) {
                    Text(
                        text = "잠김 · 이전 스테이지를 클리어하면 열려요",
                        color = GT.TextDim.copy(alpha = 0.5f),
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = cfg.goals.joinToString(" + ") { goalSummary(it) },
                        color = GT.TextDim,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StarRating(stars = stars, starSize = 11.dp, spacing = 2.dp)
                    if (best > 0) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "최고 ${formatScore(best)}",
                            color = GT.TextDim.copy(alpha = 0.8f),
                            fontSize = 9.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
