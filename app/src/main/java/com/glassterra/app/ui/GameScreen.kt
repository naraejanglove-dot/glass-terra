package com.glassterra.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassterra.app.game.FrameClock
import com.glassterra.app.game.GameSession

/**
 * 플레이 화면: 상단(스테이지·목표·이동·점수·토글) → 힌트 → 보드 Canvas → 트레이 Canvas → 결과 팝업.
 */
@Composable
fun GameScreen(
    session: GameSession,
    clock: FrameClock,
    sfxOn: Boolean,
    hapticsOn: Boolean,
    onToggleSfx: () -> Unit,
    onToggleHaptics: () -> Unit,
    onExit: () -> Unit,
) {
    val config = session.config ?: return

    // 배치 결과(연출 큐)를 프레임 루프로 재생한다. 새 배치/재시작마다 토큰이 바뀐다.
    LaunchedEffect(session.playToken) {
        session.runTimeline(session.playToken)
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
        ) {
            Spacer(Modifier.height(6.dp))

            // ---- 상단 바 ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassIconButton(
                    icon = IconKind.BACK,
                    size = 38.dp,
                    onClick = {
                        session.clickSound()
                        onExit()
                    },
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "STAGE ${config.stage}",
                        color = GT.Accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                    )
                    Text(
                        text = config.title,
                        color = GT.Text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                GlassIconButton(
                    icon = if (sfxOn) IconKind.SOUND_ON else IconKind.SOUND_OFF,
                    size = 38.dp,
                    highlighted = sfxOn,
                    onClick = {
                        session.clickSound()
                        onToggleSfx()
                    },
                )
                Spacer(Modifier.width(6.dp))
                GlassIconButton(
                    icon = if (hapticsOn) IconKind.VIBE_ON else IconKind.VIBE_OFF,
                    size = 38.dp,
                    highlighted = hapticsOn,
                    onClick = {
                        session.clickSound()
                        onToggleHaptics()
                    },
                )
                Spacer(Modifier.width(6.dp))
                GlassIconButton(
                    icon = IconKind.RESTART,
                    size = 38.dp,
                    onClick = { session.restart() },
                )
            }

            Spacer(Modifier.height(8.dp))

            // ---- HUD: 목표 진행도 + 남은 이동 + 점수 ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                GoalChips(session = session, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "이동",
                            color = GT.TextDim,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "${session.movesRemaining}",
                            color = if (session.movesRemaining <= 3) GT.Warning else GT.Text,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    Text(
                        text = "점수 ${formatScore(session.score)}",
                        color = GT.Gold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            // ---- 한 줄 힌트 (타일 선택 중에는 선택 안내로 바뀐다) ----
            val selColor = session.selectedColor()
            Text(
                text = if (selColor != null) {
                    "‘${selColor.labelKo}’ 타일 선택됨 · 놓을 수 있는 칸 ${session.placeableCount(selColor)}곳 (빈 칸 또는 같은 색)"
                } else {
                    config.hint
                },
                color = if (selColor != null) GT.Accent else GT.TextDim,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            // ---- 보드 ----
            BoardCanvas(
                session = session,
                clock = clock,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 2.dp),
            )

            // ---- 트레이 (3칸) ----
            TrayCanvas(
                session = session,
                clock = clock,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .padding(bottom = 4.dp),
            )
            Spacer(Modifier.height(2.dp))
        }

        // ---- 클리어 / 실패 팝업 ----
        session.result?.let { res ->
            ResultOverlay(
                result = res,
                session = session,
                clock = clock,
                onNext = {
                    val next = session.nextStageOrNull()
                    session.clickSound()
                    if (next != null) session.startStage(next) else onExit()
                },
                onRetry = { session.restart() },
                onExit = {
                    session.clickSound()
                    onExit()
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalChips(session: GameSession, modifier: Modifier = Modifier) {
    val config = session.config ?: return
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (goal in config.goals) {
            val cur = session.goalCurrent(goal)
            GoalChip(text = goalChipText(goal, cur), done = cur >= goal.target)
        }
    }
}

@Composable
private fun GoalChip(text: String, done: Boolean) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (done) GT.Gold.copy(alpha = 0.20f) else Color(0xFF0C2E36))
            .border(1.dp, if (done) GT.Gold.copy(alpha = 0.75f) else GT.Line.copy(alpha = 0.30f), shape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(6.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(if (done) GT.Gold else GT.Accent.copy(alpha = 0.55f)),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = text,
            color = if (done) GT.GoldLight else GT.Text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
