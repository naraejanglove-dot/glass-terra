package com.glassterra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassterra.app.ProgressStore
import com.glassterra.app.R
import com.glassterra.app.audio.Haptics
import com.glassterra.app.audio.Sfx
import com.glassterra.app.audio.SfxPlayer
import com.glassterra.app.game.FrameClock
import com.glassterra.app.meta.Garden
import com.glassterra.app.meta.PlantDef
import com.glassterra.app.meta.PlantRarity
import kotlin.math.sin

/**
 * 햇살 온실(Sunlit Conservatory) 화면 — v2.3 식물 수집·성장·온실 복원.
 *
 * - AI 로 그린 따뜻한 유리 온실 배경(`greenhouse_bg.webp`) 위에 식물 3종을 Canvas 로 그린다.
 * - 물방울로 식물에 물을 주면 씨앗→새싹→봉오리→개화 4단계로 자란다(즉시 성장, 대기 없음).
 * - 잠긴 식물은 스테이지 첫 클리어로 얻는 씨앗으로 깨운다.
 * - 스테이지 클리어로 쌓은 복원 포인트(8점마다 1단계)로 온실이 4단계까지 복원된다.
 */
@Composable
fun GreenhouseScreen(
    store: ProgressStore,
    sfx: SfxPlayer,
    haptics: Haptics,
    clock: FrameClock,
    bgmOn: Boolean,
    sfxOn: Boolean,
    hapticsOn: Boolean,
    onToggleBgm: () -> Unit,
    onToggleSfx: () -> Unit,
    onToggleHaptics: () -> Unit,
) {
    val version = store.version
    val droplets = remember(version) { store.droplets() }
    val seeds = remember(version) { store.seeds() }
    val restorePoints = remember(version) { store.restorePoints() }
    val restoreStep = remember(version) { store.restoreStep() }
    val unlocked = remember(version) { Garden.PLANTS.associate { it.id to store.isPlantUnlocked(it.id) } }
    val stages = remember(version) { store.plantStages() }

    var selectedId by remember { mutableStateOf(Garden.PLANTS.first().id) }
    var animPlant by remember { mutableStateOf<String?>(null) }
    var animStart by remember { mutableLongStateOf(0L) }
    var bloomPlant by remember { mutableStateOf<String?>(null) }
    var bloomStart by remember { mutableLongStateOf(0L) }
    var restoreFlash by remember { mutableIntStateOf(0) }

    val selected = Garden.plant(selectedId)
    val selectedStage = stages[selectedId] ?: 0
    val selectedUnlocked = unlocked[selectedId] == true

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
    ) {
        Spacer(Modifier.height(6.dp))
        // ---- 헤더 ----
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("햇살 온실", color = GT.Text, fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                Text("Sunlit Conservatory · 물방울로 식물을 키워 보세요", color = GT.TextDim, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            StatPill("온실 복원 $restoreStep/${Garden.RESTORE_MAX_STEPS}", GT.Gold)
            Spacer(Modifier.weight(1f))
            Text(
                text = Garden.restoreStepName(restoreStep),
                color = GT.Accent,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(8.dp))

        // ---- 온실 장면: 배경 이미지 + 식물 3그루 + 복원 진행 바 ----
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
                .border(1.5.dp, GT.Accent.copy(alpha = 0.35f), RoundedCornerShape(22.dp)),
        ) {
            Image(
                painter = painterResource(R.drawable.greenhouse_bg),
                contentDescription = "햇살 온실",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            // 위쪽 은은한 패널(복원 진행도)과 아래쪽 식물 무대 그늘
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color(0x66041418),
                            0.28f to Color.Transparent,
                            0.62f to Color.Transparent,
                            1f to Color(0xAA06181D),
                        ),
                    ),
            )
            // 반딧불·햇살 입자 (복원 단계가 오를수록 많아진다)
            Canvas(Modifier.fillMaxSize()) {
                val t = clock.nowMs / 1000f
                val count = 10 + restoreStep * 7
                for (i in 0 until count) {
                    val a = i * 2.399963f
                    val bx = (sin(a * 3.1f + i * 0.7f) * 0.5f + 0.5f) * size.width
                    val by = (sin(a * 2.3f + i * 1.3f) * 0.5f + 0.5f) * size.height * 0.82f
                    val drift = sin(t * 0.5f + i) * 14f
                    val tw = 0.5f + 0.5f * sin(t * (0.9f + (i % 5) * 0.2f) + i * 1.7f)
                    val px = (bx + drift + size.width) % size.width
                    val py = (by + sin(t * 0.35f + i * 0.8f) * 10f).coerceIn(0f, size.height)
                    val warm = i % 3 == 0
                    drawCircle(
                        color = (if (warm) Color(0xFFFFF0B8) else Color(0xFFC9FFF6)).copy(alpha = 0.12f + 0.34f * tw),
                        radius = (1.6f + (i % 4) * 0.8f) * density * (0.6f + 0.5f * tw),
                        center = Offset(px, py),
                    )
                }
                // 복원 단계가 오르면 따뜻한 빛무리가 조금씩 강해진다
                val glow = 0.10f + 0.06f * restoreStep
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFE9A8).copy(alpha = glow), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.28f),
                        radius = size.width * 0.75f,
                    ),
                )
                // 분수 물줄기 (복원 3단계 이상에서 보이는 작은 빛 분수)
                if (restoreStep >= 3) {
                    val fx = size.width * 0.82f
                    val fy = size.height * 0.78f
                    for (k in 0 until 7) {
                        val ph = ((t * 0.9f + k * 0.13f) % 1f)
                        val px = fx + sin(k * 1.1f) * 20f * ph * density
                        val py = fy - (34f * ph - 26f * ph * ph) * density
                        drawCircle(Color(0xFFBFEFFF).copy(alpha = 0.65f * (1f - ph)), radius = 2.2f * density, center = Offset(px, py))
                    }
                }
            }
            // 복원 진행도 패널
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xB3061F25))
                    .border(1.dp, GT.Line.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Text("햇살 온실 복원 $restoreStep / ${Garden.RESTORE_MAX_STEPS}", color = GT.GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (k in 0 until Garden.RESTORE_MAX_STEPS) {
                        Box(
                            Modifier
                                .width(30.dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (k < restoreStep) GT.Gold else Color(0xFF123A44))
                                .border(1.dp, GT.Gold.copy(alpha = if (k < restoreStep) 0.8f else 0.25f), RoundedCornerShape(50)),
                        )
                    }
                }
                if (restoreFlash > 0) {
                    Spacer(Modifier.height(3.dp))
                    Text("온실이 ${Garden.restoreStepName(restoreFlash)} 단계로 복원됐어요!", color = GT.Accent, fontSize = 9.5.sp)
                }
            }

            // 식물 3그루 (장면 아래쪽 화분 무대)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (def in Garden.PLANTS) {
                    val isSel = def.id == selectedId
                    val unlockedPlant = unlocked[def.id] == true
                    val st = stages[def.id] ?: 0
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isSel) Color(0x33FFE08A) else Color.Transparent)
                            .border(
                                if (isSel) 1.5.dp else 0.dp,
                                if (isSel) GT.GoldLight.copy(alpha = 0.85f) else Color.Transparent,
                                RoundedCornerShape(16.dp),
                            )
                            .clickable {
                                selectedId = def.id
                                sfx.play(Sfx.SELECT, volume = 0.65f)
                            }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PlantCanvas(
                            plantId = def.id,
                            stage = st,
                            clock = clock,
                            popStartMs = if (animPlant == def.id) animStart else 0L,
                            bloomStartMs = if (bloomPlant == def.id) bloomStart else 0L,
                            dim = !unlockedPlant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (isSel) 148.dp else 128.dp),
                        )
                        Text(
                            text = if (unlockedPlant) Garden.stageName(st) else "잠김",
                            color = if (isSel) GT.GoldLight else GT.TextDim,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // ---- 식물 3종 선택 카드 ----
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (def in Garden.PLANTS) {
                val isSel = def.id == selectedId
                val unlockedPlant = unlocked[def.id] == true
                val st = stages[def.id] ?: 0
                val shape = RoundedCornerShape(14.dp)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(if (isSel) Color(0xFF16434E) else Color(0xFF0B2A31))
                        .border(1.dp, if (isSel) GT.Gold.copy(alpha = 0.8f) else GT.Line.copy(alpha = 0.25f), shape)
                        .clickable {
                            selectedId = def.id
                            sfx.play(Sfx.SELECT, volume = 0.65f)
                        }
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = def.name,
                            color = if (unlockedPlant) GT.Text else GT.TextDim.copy(alpha = 0.75f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (unlockedPlant) Garden.stageName(st) else "씨앗으로 깨우기",
                            color = if (unlockedPlant) GT.Accent else GT.TextDim.copy(alpha = 0.7f),
                            fontSize = 9.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // ---- 선택한 식물 상세 패널 ----
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.9f)
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.verticalGradient(listOf(Color(0xF2123E47), Color(0xF2082229))))
                .border(1.dp, GT.Line.copy(alpha = 0.30f), RoundedCornerShape(20.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0A2A32)),
                    contentAlignment = Alignment.Center,
                ) {
                    PlantCanvas(
                        plantId = selected.id,
                        stage = selectedStage,
                        clock = clock,
                        popStartMs = if (animPlant == selected.id) animStart else 0L,
                        bloomStartMs = if (bloomPlant == selected.id) bloomStart else 0L,
                        dim = !selectedUnlocked,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(selected.name, color = GT.Text, fontSize = 17.sp, fontWeight = FontWeight.Black)
                        Spacer(Modifier.width(6.dp))
                        RarityBadge(selected.rarity)
                    }
                    Text(selected.tagline, color = GT.Accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    // 4단계 진행 점
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        for (k in 0..Garden.MAX_STAGE) {
                            val reached = selectedUnlocked && k <= selectedStage
                            Box(
                                Modifier
                                    .size(if (k == selectedStage && selectedUnlocked) 11.dp else 8.dp)
                                    .clip(CircleShape)
                                    .background(if (reached) (if (k == Garden.MAX_STAGE) GT.Gold else GT.Accent) else Color(0xFF0B2B33))
                                    .border(1.dp, if (reached) GT.Accent.copy(alpha = 0.8f) else GT.Line.copy(alpha = 0.3f), CircleShape),
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = Garden.STAGE_NAMES.joinToString(" → "),
                            color = GT.TextDim,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(selected.description, color = GT.Text.copy(alpha = 0.92f), fontSize = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(6.dp))
            Text("획득 경로 · ${selected.source}", color = GT.TextDim, fontSize = 10.5.sp)
            Spacer(Modifier.height(10.dp))

            when {
                !selectedUnlocked -> {
                    val canUnlock = seeds >= Garden.UNLOCK_SEED_COST
                    GlassButton(
                        text = "씨앗 ${Garden.UNLOCK_SEED_COST}개로 깨우기",
                        sub = if (canUnlock) "마일스톤 스테이지(5·10·15) 첫 클리어로 씨앗을 얻어요"
                        else "씨앗이 부족해요 · 현재 씨앗 ${seeds}개",
                        height = 56.dp,
                        onClick = {
                            if (store.unlockPlant(selected.id)) {
                                sfx.play(Sfx.GROW, volume = 0.9f)
                                haptics.place()
                                animPlant = selected.id
                                animStart = clock.nowMs
                            } else {
                                sfx.play(Sfx.ERROR)
                                haptics.error()
                            }
                        },
                    )
                }
                selectedStage >= Garden.MAX_STAGE -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(GT.Gold.copy(alpha = 0.14f))
                            .border(1.dp, GT.Gold.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "개화 완성! 도감에 기록되었어요.",
                            color = GT.GoldLight,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                else -> {
                    val cost = Garden.nextCost(selected, selectedStage) ?: 0
                    val nextName = Garden.stageName(selectedStage + 1)
                    val canGrow = droplets >= cost
                    GlassButton(
                        text = "물 주기 · 물방울 -$cost",
                        sub = if (canGrow) "${Garden.stageName(selectedStage)} → $nextName 로 자라요"
                        else "물방울이 부족해요 (${droplets} / ${cost}) · 퍼즐을 풀어 모아 보세요",
                        height = 56.dp,
                        onClick = {
                            val next = store.growPlant(selected.id)
                            if (next >= 0) {
                                animPlant = selected.id
                                animStart = clock.nowMs
                                haptics.place()
                                sfx.play(Sfx.DROPLET, volume = 0.9f)
                                if (next >= Garden.MAX_STAGE) {
                                    bloomPlant = selected.id
                                    bloomStart = clock.nowMs + 120L
                                    sfx.play(Sfx.BLOOM, volume = 0.95f)
                                    haptics.clear()
                                } else {
                                    sfx.play(Sfx.GROW, volume = 0.9f)
                                }
                            } else {
                                sfx.play(Sfx.ERROR)
                                haptics.error()
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun RarityBadge(rarity: PlantRarity) {
    val col = if (rarity == PlantRarity.RARE) Color(0xFFB8B3FF) else GT.Accent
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
