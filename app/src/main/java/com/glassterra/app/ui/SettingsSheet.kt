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
import androidx.compose.ui.graphics.Brush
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
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GT.Scrim.copy(alpha = 0.82f))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .glassPanel(
                    corner = 24.dp,
                    top = Color(0xFF235E6A),
                    mid = Color(0xFF113B47),
                    bottom = Color(0xFF07232A),
                    accent = GT.Accent,
                    accentAlpha = 0.60f,
                    oakRim = true,
                    oakWidth = 6.dp,
                    elevation = 18.dp,
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("설정", color = GT.Text, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            Text("사운드와 진동을 각각 조절할 수 있어요", color = GT.TextDim, fontSize = 10.5.sp)
            Spacer(Modifier.height(10.dp))

            SettingToggleRow(
                title = "배경음악",
                subtitle = "온실·퍼즐 앰비언트 음악",
                on = bgmOn,
                accent = GT.Accent,
                onToggle = onToggleBgm,
            )
            VolumeRow(
                label = "배경음악 볼륨",
                value = bgmVolume,
                enabled = bgmOn,
                accent = GT.Accent,
                onValue = onBgmVolume,
            )
            Spacer(Modifier.height(8.dp))

            SettingToggleRow(
                title = "효과음",
                subtitle = "배치·폭발·연쇄·식물 소리",
                on = sfxOn,
                accent = GT.GoldLight,
                onToggle = onToggleSfx,
            )
            VolumeRow(
                label = "효과음 볼륨",
                value = sfxVolume,
                enabled = sfxOn,
                accent = GT.GoldLight,
                onValue = onSfxVolume,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                GlassTextButton(
                    text = "효과음 들어보기",
                    color = if (sfxOn) GT.GoldLight else GT.TextDim.copy(alpha = 0.5f),
                    onClick = { if (sfxOn) onPreviewSfx() },
                )
            }
            Spacer(Modifier.height(8.dp))

            SettingToggleRow(
                title = "햅틱(진동)",
                subtitle = "배치·폭발·연쇄 진동 피드백",
                on = hapticsOn,
                accent = Color(0xFFB8B3FF),
                onToggle = onToggleHaptics,
            )

            Spacer(Modifier.height(12.dp))
            Text(
                text = "볼륨은 기기 볼륨과 별개로 적용되고 이 기기에 저장돼요.",
                color = GT.TextDim.copy(alpha = 0.8f),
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
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassChip(
                corner = 14.dp,
                accent = accent,
                top = if (on) Color(0xFF1D515C) else Color(0xFF143D48),
                bottom = Color(0xFF0A2A32),
                accentAlpha = if (on) 0.70f else 0.24f,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = GT.Text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = GT.TextDim, fontSize = 9.5.sp)
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (on) accent.copy(alpha = 0.22f) else Color(0xFF0A242A))
                .border(1.dp, accent.copy(alpha = if (on) 0.8f else 0.3f), RoundedCornerShape(50))
                .clickable { onToggle() }
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Text(
                text = if (on) "켜짐" else "꺼짐",
                color = if (on) accent else GT.TextDim.copy(alpha = 0.75f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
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
                color = if (enabled) GT.TextDim else GT.TextDim.copy(alpha = 0.45f),
                fontSize = 10.5.sp,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "$shownPct%",
                color = if (enabled) accent else GT.TextDim.copy(alpha = 0.45f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = { v -> onValue((v * 20f).roundToInt() / 20f) },
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent.copy(alpha = if (enabled) 0.85f else 0.35f),
                inactiveTrackColor = Color(0xFF123A44),
                disabledThumbColor = accent.copy(alpha = 0.35f),
                disabledActiveTrackColor = accent.copy(alpha = 0.25f),
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
