package com.glassterra.app.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * 설정 시트 (Phase 4, v2.9 §12 · v2.2 §17):
 * 배경음악 켜기/끄기 + 볼륨, 효과음 켜기/끄기 + 볼륨, 햅틱 켜기/끄기.
 * 볼륨은 기기 볼륨과 별개인 앱 내 배율(0~100%)이며 이 기기에 저장된다.
 *
 * v12: v2.10 「햇살 온실」 톤 — 크림 유리 + 금빛 테두리 + 짙은 숲녹색 글자.
 */
@Composable
fun SettingsSheet(
    bgmOn: Boolean,
    sfxOn: Boolean,
    hapticsOn: Boolean,
    bgmVolume: Float,
    sfxVolume: Float,
    onToggleBgm: () -> Unit,
    onToggleSfx: () -> Unit,
    onToggleHaptics: () -> Unit,
    onBgmVolume: (Float) -> Unit,
    onSfxVolume: (Float) -> Unit,
    onPreviewSfx: () -> Unit,
    onClose: () -> Unit,
    /** R2: 스테이지 1~3 스포트라이트 가이드를 다시 보고 싶을 때 완료 기록을 지운다. */
    onResetGuides: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Sunlit.Scrim.copy(alpha = 0.72f))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .creamPanel(
                    corner = 24.dp,
                    accent = Sunlit.Brass,
                    accentAlpha = 0.90f,
                    oakRim = true,
                    oakWidth = 6.dp,
                    elevation = 18.dp,
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("설정", color = Sunlit.Ink, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            Text("사운드와 진동을 각각 조절할 수 있어요", color = Sunlit.InkSoft, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))

            SettingToggleRow(
                title = "배경음악",
                subtitle = "온실·퍼즐 앰비언트 음악",
                on = bgmOn,
                accent = Sunlit.Emerald,
                onToggle = onToggleBgm,
            )
            VolumeRow(
                label = "배경음악 볼륨",
                value = bgmVolume,
                enabled = bgmOn,
                accent = Sunlit.Emerald,
                onValue = onBgmVolume,
            )
            Spacer(Modifier.height(8.dp))

            SettingToggleRow(
                title = "효과음",
                subtitle = "배치·폭발·연쇄·식물 소리",
                on = sfxOn,
                accent = Sunlit.GoldText,
                onToggle = onToggleSfx,
            )
            VolumeRow(
                label = "효과음 볼륨",
                value = sfxVolume,
                enabled = sfxOn,
                accent = Sunlit.GoldText,
                onValue = onSfxVolume,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                GlassTextButton(
                    text = "효과음 들어보기",
                    color = if (sfxOn) Sunlit.GoldText else Sunlit.InkSoft.copy(alpha = 0.55f),
                    onClick = { if (sfxOn) onPreviewSfx() },
                )
            }
            Spacer(Modifier.height(8.dp))

            SettingToggleRow(
                title = "햅틱(진동)",
                subtitle = "배치·폭발·연쇄 진동 피드백",
                on = hapticsOn,
                accent = Color(0xFF5B52B8),
                onToggle = onToggleHaptics,
            )

            if (onResetGuides != null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    GlassTextButton(
                        text = "퍼즐 가이드 다시 보기",
                        color = Sunlit.Emerald,
                        onClick = onResetGuides,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "볼륨은 기기 볼륨과 별개로 적용되고 이 기기에 저장돼요.",
                color = Sunlit.InkSoft.copy(alpha = 0.90f),
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            GlassButton(text = "닫기", onClick = onClose)
            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    on: Boolean,
    accent: Color,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .creamChip(
                corner = 14.dp,
                accent = if (on) accent.copy(alpha = 0.85f) else Sunlit.Brass.copy(alpha = 0.55f),
                top = if (on) Color(0xFFFFFAE8) else Sunlit.CardTop,
                bottom = if (on) Color(0xFFE7F4EA) else Sunlit.CardPale,
                accentAlpha = if (on) 0.85f else 0.55f,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Sunlit.Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Sunlit.InkSoft, fontSize = 9.5.sp)
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (on) accent.copy(alpha = 0.14f) else Color(0xFFE3EBE5))
                .border(1.dp, accent.copy(alpha = if (on) 0.80f else 0.35f), RoundedCornerShape(50))
                .clickable { onToggle() }
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Text(
                text = if (on) "켜짐" else "꺼짐",
                color = if (on) accent else Sunlit.InkSoft,
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
            )
        }
    }
}

@Composable
private fun VolumeRow(
    label: String,
    value: Float,
    enabled: Boolean,
    accent: Color,
    onValue: (Float) -> Unit,
) {
    val shownPct = (value.coerceIn(0f, 1f) * 100f).roundToInt()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                color = if (enabled) Sunlit.InkSoft else Sunlit.InkSoft.copy(alpha = 0.50f),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "$shownPct%",
                color = if (enabled) accent else Sunlit.InkSoft.copy(alpha = 0.50f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
            )
        }
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = { v -> onValue((v * 20f).roundToInt() / 20f) },
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent.copy(alpha = if (enabled) 0.85f else 0.35f),
                inactiveTrackColor = Color(0xFFD8E5DD),
                disabledThumbColor = accent.copy(alpha = 0.35f),
                disabledActiveTrackColor = accent.copy(alpha = 0.25f),
                disabledInactiveTrackColor = Color(0xFFE3EBE5),
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
