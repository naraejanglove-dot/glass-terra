package com.glassterra.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassterra.app.ProgressStore
import com.glassterra.app.audio.Sfx
import com.glassterra.app.audio.SfxPlayer
import com.glassterra.app.game.FrameClock
import com.glassterra.app.meta.Garden
import com.glassterra.app.meta.PlantDef
import com.glassterra.app.meta.PlantRarity

/**
 * 식물 도감 — 발견한 식물과 미발견 식물, 현재 성장 단계·개화 여부·설명·획득 경로를 보여 준다(v2.3 §7).
 * 미발견 식물은 흐릿한 실루엣으로 보여 주되 획득 경로는 숨기지 않는다.
 */
@Composable
fun CodexScreen(
    store: ProgressStore,
    sfx: SfxPlayer,
    clock: FrameClock,
    bgmOn: Boolean,
    sfxOn: Boolean,
    hapticsOn: Boolean,
    onToggleBgm: () -> Unit,
    onToggleSfx: () -> Unit,
    onToggleHaptics: () -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    onOpenHelp: () -> Unit = {},
) {
    val version = store.version
    val unlocked = remember(version) { Garden.PLANTS.associate { it.id to store.isPlantUnlocked(it.id) } }
    val stages = remember(version) { store.plantStages() }
    val greenhouseUnlocked = remember(version) {
        Garden.GREENHOUSES.associate { it.id to store.isGreenhouseUnlocked(it.id) }
    }
    val found = Garden.foundCount { unlocked[it] == true }
    val bloomed = Garden.bloomedCount { stages[it] ?: 0 }
    val total = Garden.PLANTS.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
    ) {
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("식물 도감", color = GT.Text, fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                Text("햇살·가을·달빛·겨울 온실에서 만나는 식물 기록", color = GT.TextDim, fontSize = 10.5.sp)
            }
            GlassIconButton(
                icon = IconKind.HELP,
                size = 32.dp,
                contentDescription = "게임 설명",
                onClick = {
                    sfx.play(Sfx.SELECT, volume = 0.7f)
                    onOpenHelp()
                },
            )
            Spacer(Modifier.width(5.dp))
            SoundToggles(
                bgmOn = bgmOn, sfxOn = sfxOn, hapticsOn = hapticsOn,
                onToggleBgm = onToggleBgm, onToggleSfx = onToggleSfx, onToggleHaptics = onToggleHaptics,
                onClickSound = { sfx.play(Sfx.SELECT, volume = 0.7f) },
                onOpenSettings = onOpenSettings,
            )
        }
        Spacer(Modifier.height(6.dp))

        // ---- 수집 현황 ----
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassPanel(
                    corner = 16.dp,
                    top = Color(0xFF215A66),
                    mid = Color(0xFF123B47),
                    bottom = Color(0xFF0A2830),
                    accent = GT.Sage,
                    accentAlpha = 0.50f,
                    oakRim = true,
                    oakWidth = 3.dp,
                    elevation = 6.dp,
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("발견 $found / $total", color = GT.Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(12.dp))
                Text("개화 $bloomed / $total", color = GT.GoldLight, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (bloomed == total) "도감 완성!" else "모두 개화시키면 도감 완성",
                    color = if (bloomed == total) GT.Gold else GT.TextDim,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (k in 0 until total) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (k < found) (if (k < bloomed) GT.Gold else GT.Accent) else Color(0xFF0B2B33))
                            .border(1.dp, GT.Line.copy(alpha = 0.25f), RoundedCornerShape(50)),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        // ---- 식물 카드 목록 (온실별 묶음: 햇살 3종 · 가을 3종 · 달빛 3종 · 겨울 3종 = 12종) ----
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for (gh in Garden.GREENHOUSES) {
                val ghOpen = greenhouseUnlocked[gh.id] == true
                val ghPlants = Garden.plantsFor(gh.id)
                val ghFound = Garden.foundCountIn(gh.id) { unlocked[it] == true }
                val ghBloomed = Garden.bloomedCountIn(gh.id) { stages[it] ?: 0 }
                val ghColor = when (gh.id) {
                    Garden.GREENHOUSE_AUTUMN -> Color(0xFFFFD0A0)
                    Garden.GREENHOUSE_MOONLIT -> Color(0xFFBEE3FF)
                    Garden.GREENHOUSE_WINTER -> Color(0xFFE2F6FF)
                    else -> GT.GoldLight
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = gh.name,
                        color = ghColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (ghOpen) "발견 $ghFound/${ghPlants.size} · 개화 $ghBloomed/${ghPlants.size}" else "잠김 · ${gh.unlockHint}",
                        color = GT.TextDim,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                    )
                }
                for (def in ghPlants) {
                    val isFound = unlocked[def.id] == true
                    val stage = stages[def.id] ?: 0
                    PlantCodexCard(
                        def = def,
                        found = isFound,
                        stage = stage,
                        clock = clock,
                        greenhouseLocked = !ghOpen,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun PlantCodexCard(
    def: PlantDef,
    found: Boolean,
    stage: Int,
    clock: FrameClock,
    greenhouseLocked: Boolean = false,
) {
    val bloomed = found && stage >= Garden.MAX_STAGE
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassPanel(
                corner = 18.dp,
                top = if (found) Color(0xFF215A66) else Color(0xFF163D47),
                mid = if (found) Color(0xFF123B47) else Color(0xFF0D2F38),
                bottom = Color(0xFF08242C),
                accent = if (bloomed) GT.Gold else GT.Line,
                accentAlpha = if (bloomed) 0.72f else 0.34f,
                oakRim = bloomed,
                oakWidth = 4.dp,
                elevation = if (found) 6.dp else 2.dp,
                sheen = if (found) 1f else 0.5f,
            )
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            if (found) listOf(Color(0xFF14454F), Color(0xFF092830)) else listOf(Color(0xFF0B252B), Color(0xFF061A1F)),
                        ),
                    )
                    .border(1.dp, GT.Line.copy(alpha = 0.22f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                PlantCanvas(
                    plantId = def.id,
                    stage = if (found) stage else Garden.STAGE_SEED,
                    clock = clock,
                    dim = !found,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (!found) Modifier.background(Color(0x66000A0D)) else Modifier),
                )
                if (!found) {
                    Text("?", color = GT.TextDim.copy(alpha = 0.8f), fontSize = 30.sp, fontWeight = FontWeight.Black)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (found) def.name else "???",
                        color = if (found) GT.Text else GT.TextDim,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Spacer(Modifier.width(6.dp))
                    RarityPill(def.rarity)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (found) def.tagline else "아직 발견하지 못한 식물",
                    color = if (found) GT.Accent else GT.TextDim.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                if (found) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        for (k in 0..Garden.MAX_STAGE) {
                            val reached = k <= stage
                            Box(
                                Modifier
                                    .size(if (k == stage) 10.dp else 7.dp)
                                    .clip(CircleShape)
                                    .background(if (reached) (if (k == Garden.MAX_STAGE) GT.Gold else GT.Accent) else Color(0xFF0B2B33))
                                    .border(1.dp, if (reached) GT.Accent.copy(alpha = 0.8f) else GT.Line.copy(alpha = 0.3f), CircleShape),
                            )
                        }
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (bloomed) "개화 완료" else "현재 ${Garden.stageName(stage)}",
                            color = if (bloomed) GT.GoldLight else GT.Text,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    val cost = Garden.nextCost(def, stage)
                    Text(
                        text = if (cost == null) "성장 완료 · 완성된 모습을 도감에 기록했어요."
                        else "다음 단계 ${Garden.stageName(stage + 1)} · 물방울 ${cost}개",
                        color = GT.TextDim,
                        fontSize = 10.sp,
                    )
                } else {
                    Text(
                        text = if (greenhouseLocked) "미발견 · ${Garden.greenhouse(def.greenhouseId).name}을 먼저 열어 주세요"
                        else "미발견 · 씨앗 1개로 깨우면 기록돼요",
                        color = GT.TextDim,
                        fontSize = 10.sp,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = when {
                !found -> (if (greenhouseLocked) "잠긴 온실 · ${def.source}" else "발견 경로 · ${def.source}")
                bloomed -> def.description
                else -> def.description + "\n\n개화하면 완성된 모습과 함께 이 도감이 반짝입니다."
            },
            color = GT.Text.copy(alpha = if (found) 0.92f else 0.72f),
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
        )
        if (found) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "발견 기록 · ${if (bloomed) "${Garden.greenhouse(def.greenhouseId).name}에서 활짝 개화" else "${Garden.stageName(stage)} 단계까지 자람"}",
                color = GT.GoldLight.copy(alpha = 0.85f),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun RarityPill(rarity: PlantRarity) {
    val col = when (rarity) {
        PlantRarity.RARE -> Color(0xFFB8B3FF)
        PlantRarity.EPIC -> Color(0xFFFFC27A)
        PlantRarity.COMMON -> GT.Accent
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(col.copy(alpha = 0.16f))
            .border(1.dp, col.copy(alpha = 0.6f), RoundedCornerShape(50))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(rarity.labelKo, color = col, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
    }
}
