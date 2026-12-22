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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassterra.app.ProgressStore
import com.glassterra.app.audio.Sfx
import com.glassterra.app.audio.SfxPlayer
import com.glassterra.app.game.FrameClock
import com.glassterra.app.meta.Garden
import com.glassterra.app.meta.PlantDef
import com.glassterra.app.meta.PlantRarity
import com.glassterra.app.meta.VerticalSlice

/** 온실별 도감 묶음 제목 색 — v2.10 밝은 크림 배경에서 읽히는 짙은 색. */
private fun codexGroupColor(greenhouseId: String): Color = when (greenhouseId) {
    Garden.GREENHOUSE_AUTUMN -> Color(0xFF9A5510)
    Garden.GREENHOUSE_MOONLIT -> Color(0xFF2C5BA6)
    Garden.GREENHOUSE_WINTER -> Color(0xFF236A86)
    else -> Sunlit.GoldText
}

/**
 * 식물 도감 — 발견한 식물과 미발견 식물, 현재 성장 단계·개화 여부·설명·획득 경로를 보여 준다(v2.3 §7).
 * 미발견 식물은 흐릿한 실루엣으로 보여 주되 획득 경로는 숨기지 않는다.
 *
 * v12: v2.10 「햇살 온실」 톤 — 크림 유리 카드 + 금빛 테두리 + 짙은 숲녹색·브론즈 글자.
 */
@Composable
fun CodexScreen(
    store: ProgressStore,
    sfx: SfxPlayer,
    clock: FrameClock,
    onOpenSettings: (() -> Unit)? = null,
    onOpenHelp: () -> Unit = {},
) {
    val version = store.version
    val unlocked = remember(version) { Garden.PLANTS.associate { it.id to store.isPlantUnlocked(it.id) } }
    val stages = remember(version) { store.plantStages() }
    val greenhouseUnlocked = remember(version) {
        Garden.GREENHOUSES.associate { it.id to store.isGreenhouseUnlocked(it.id) }
    }
    // R2 1차 슬라이스: 햇살 온실 식물 3종만 노출(나머지 9종 데이터·일러스트는 보존).
    val exposedPlants = remember { VerticalSlice.exposedPlants() }
    val found = exposedPlants.count { unlocked[it.id] == true }
    val bloomed = exposedPlants.count { (stages[it.id] ?: 0) >= Garden.MAX_STAGE }
    val total = exposedPlants.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
    ) {
        Spacer(Modifier.height(4.dp))
        // v13: 제목 + 아이콘 버튼(? ⚙)만
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("식물 도감", color = Sunlit.Ink, fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            GlassIconButton(
                icon = IconKind.HELP,
                size = 32.dp,
                contentDescription = "게임 설명",
                onClick = {
                    sfx.play(Sfx.SELECT, volume = 0.7f)
                    onOpenHelp()
                },
            )
            if (onOpenSettings != null) {
                Spacer(Modifier.width(5.dp))
                GlassIconButton(
                    icon = IconKind.SETTINGS,
                    size = 32.dp,
                    contentDescription = "설정",
                    onClick = {
                        sfx.play(Sfx.SELECT, volume = 0.7f)
                        onOpenSettings()
                    },
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        // ---- 수집 현황 (v13: 아이콘 배지 🔍 발견 · 🌺 개화 + 진행 바) ----
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .creamPanel(
                    corner = 16.dp,
                    accent = Sunlit.Brass,
                    accentAlpha = 0.85f,
                    oakRim = true,
                    oakWidth = 3.dp,
                    elevation = 6.dp,
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconBadge(glyph = "🔍", text = "$found/$total", accent = Sunlit.Emerald, contentDescription = "발견 $found/$total")
                IconBadge(glyph = "🌺", text = "$bloomed/$total", accent = Sunlit.Brass, done = bloomed > 0, contentDescription = "개화 $bloomed/$total")
                Spacer(Modifier.weight(1f))
                if (bloomed == total) {
                    Text("🏆", fontSize = 18.sp)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (k in 0 until total) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (k < found) (if (k < bloomed) Sunlit.Brass else Sunlit.EmeraldBright) else Color(0xFFD8E5DD))
                            .border(1.dp, Sunlit.Brass.copy(alpha = 0.35f), RoundedCornerShape(50)),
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
            for (gh in VerticalSlice.exposedGreenhouses()) {
                val ghOpen = greenhouseUnlocked[gh.id] == true
                val ghPlants = Garden.plantsFor(gh.id)
                val ghFound = Garden.foundCountIn(gh.id) { unlocked[it] == true }
                val ghBloomed = Garden.bloomedCountIn(gh.id) { stages[it] ?: 0 }
                val ghColor = codexGroupColor(gh.id)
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
                    if (ghOpen) {
                        Text("🔍 $ghFound/${ghPlants.size}", color = Sunlit.InkSoft, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(6.dp))
                        Text("🌺 $ghBloomed/${ghPlants.size}", color = Sunlit.InkSoft, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Text("🔒", fontSize = 12.sp)
                    }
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
            // R2: 1차 범위 밖 식물(9종)은 데이터 보존 + COMING SOON 안내
            val soonCount = VerticalSlice.comingSoonPlantCount()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .creamPanel(corner = 16.dp, accent = Sunlit.Brass, accentAlpha = 0.55f, elevation = 2.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = VerticalSlice.COMING_SOON_LABEL,
                    color = Sunlit.Ink,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF2B4E36))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
                Text(
                    text = "가을·달빛·겨울 온실 식물 ${soonCount}종",
                    color = Sunlit.InkSoft,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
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
            .creamPanel(
                corner = 18.dp,
                top = if (found) Sunlit.CardTop else Color(0xFFF3F6F1),
                mid = if (found) Sunlit.CardMid else Color(0xFFEDF2EC),
                bottom = if (found) Sunlit.CardBottom else Color(0xFFE5ECE7),
                accent = if (bloomed) Sunlit.Brass else Sunlit.Brass.copy(alpha = 0.55f),
                accentAlpha = if (bloomed) 0.90f else 0.55f,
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
                            if (found) listOf(Color(0xFFF0FAF1), Color(0xFFE1F2E8)) else listOf(Color(0xFFECEFEC), Color(0xFFE0E6E2)),
                        ),
                    )
                    .border(1.dp, Sunlit.Brass.copy(alpha = if (found) 0.55f else 0.30f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                PlantCanvas(
                    plantId = def.id,
                    stage = if (found) stage else Garden.STAGE_SEED,
                    clock = clock,
                    dim = !found,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (!found) Modifier.background(Color(0x55FFFDF4)) else Modifier),
                )
                if (!found) {
                    Text("?", color = Sunlit.InkSoft.copy(alpha = 0.80f), fontSize = 30.sp, fontWeight = FontWeight.Black)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (found) def.name else "???",
                        color = if (found) Sunlit.Ink else Sunlit.InkSoft,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Spacer(Modifier.width(6.dp))
                    RarityPill(def.rarity)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (found) def.tagline else "아직 발견하지 못한 식물",
                    color = if (found) Sunlit.Emerald else Sunlit.InkSoft.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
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
                                    .background(if (reached) (if (k == Garden.MAX_STAGE) Sunlit.Brass else Sunlit.EmeraldBright) else Color(0xFFD7E3DB))
                                    .border(
                                        1.dp,
                                        if (reached) Sunlit.BrassDeep.copy(alpha = 0.75f) else Sunlit.Brass.copy(alpha = 0.40f),
                                        CircleShape,
                                    ),
                            )
                        }
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (bloomed) "개화 완료" else "현재 ${Garden.stageName(stage)}",
                            color = if (bloomed) Sunlit.GoldText else Sunlit.Ink,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    val cost = Garden.nextCost(def, stage)
                    Text(
                        text = if (cost == null) "성장 완료 · 완성된 모습을 도감에 기록했어요."
                        else "다음 단계 ${Garden.stageName(stage + 1)} · 물방울 ${cost}개",
                        color = Sunlit.InkSoft,
                        fontSize = 10.sp,
                    )
                } else {
                    Text(
                        text = if (greenhouseLocked) "미발견 · ${Garden.greenhouse(def.greenhouseId).name}을 먼저 열어 주세요"
                        else "미발견 · 씨앗 1개로 깨우면 기록돼요",
                        color = Sunlit.InkSoft,
                        fontSize = 10.sp,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = when {
                !found -> if (greenhouseLocked) "🔒" else "발견 경로 · ${def.source}"
                bloomed -> def.description
                else -> def.description
            },
            color = if (found) Sunlit.Ink.copy(alpha = 0.92f) else Sunlit.InkSoft,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            maxLines = 3,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RarityPill(rarity: PlantRarity) {
    val col = when (rarity) {
        PlantRarity.RARE -> Color(0xFF5B52B8)
        PlantRarity.EPIC -> Color(0xFFB05E12)
        PlantRarity.COMMON -> Sunlit.Emerald
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(col.copy(alpha = 0.12f))
            .border(1.dp, col.copy(alpha = 0.60f), RoundedCornerShape(50))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(rarity.labelKo, color = col, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
    }
}
