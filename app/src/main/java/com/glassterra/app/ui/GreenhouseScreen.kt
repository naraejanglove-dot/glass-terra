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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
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
import com.glassterra.app.meta.GreenhouseDef
import com.glassterra.app.meta.PlantDef
import com.glassterra.app.meta.PlantRarity
import kotlin.math.sin

/** 온실 id → 배경 이미지 리소스(햇살 · 가을 · 달빛 · 겨울 온실). */
private fun greenhouseBgRes(id: String): Int = when (id) {
    Garden.GREENHOUSE_AUTUMN -> R.drawable.autumn_greenhouse_bg
    Garden.GREENHOUSE_MOONLIT -> R.drawable.moon_greenhouse_bg
    Garden.GREENHOUSE_WINTER -> R.drawable.winter_greenhouse_bg
    else -> R.drawable.greenhouse_bg
}

/** 온실별 포인트 색(테두리·강조 — 장면 위 어두운 그라디언트용). */
private fun greenhouseAccent(id: String): Color = when (id) {
    Garden.GREENHOUSE_AUTUMN -> Color(0xFFFFB65C)
    Garden.GREENHOUSE_MOONLIT -> Color(0xFF9BC8FF)
    Garden.GREENHOUSE_WINTER -> Color(0xFFBFEAFF)
    else -> GT.Gold
}

/** 온실별 밝은 포인트 색(장면 위 강조 글자). */
private fun greenhouseSoft(id: String): Color = when (id) {
    Garden.GREENHOUSE_AUTUMN -> Color(0xFFFFD9A0)
    Garden.GREENHOUSE_MOONLIT -> Color(0xFFBEE3FF)
    Garden.GREENHOUSE_WINTER -> Color(0xFFE2F6FF)
    else -> GT.GoldLight
}

/** v12: v2.10 밝은 크림 카드 위에서 읽히는 온실별 짙은 포인트 색. */
private fun greenhouseInkAccent(id: String): Color = when (id) {
    Garden.GREENHOUSE_AUTUMN -> Color(0xFF9A5510)
    Garden.GREENHOUSE_MOONLIT -> Color(0xFF2C5BA6)
    Garden.GREENHOUSE_WINTER -> Color(0xFF236A86)
    else -> Sunlit.GoldText
}

/** 식물 미리보기 상자의 밝은 그라디언트(온실별). */
private fun greenhousePreviewTop(id: String): Color = when (id) {
    Garden.GREENHOUSE_AUTUMN -> Color(0xFFFBF0DC)
    Garden.GREENHOUSE_MOONLIT -> Color(0xFFE6EEFA)
    Garden.GREENHOUSE_WINTER -> Color(0xFFE6F3F9)
    else -> Color(0xFFEDF7EC)
}

/**
 * 온실 화면 — v2.3 식물 수집·성장·온실 복원 + Phase 3 달빛 온실 + Phase 4 겨울 온실·탭 인터랙션 + Phase 5 가을 온실.
 *
 * v12:
 * - v2.10 「햇살 온실」 톤 — 크림 유리 카드·금빛 테두리·짙은 숲녹색 글자로 리뉴얼.
 * - 메인 무대를 화면 높이의 56%(최소 380dp) 로 대폭 확장 — 유리돔·장식 4종·화분 3종이 하나의 큰 온실 정원으로 보인다.
 * - 물 주기 인터랙션: 물방울 낙하 파티클 + 화분 주변 금빛 성장 반짝임 + `새싹으로 자랐어요! 🌱` 토스트.
 * - 물방울 부족 부제는 컴팩트한 1줄(`물방울 부족 25/30 · 퍼즐에서 모으기`).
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
    onOpenSettings: (() -> Unit)? = null,
    onOpenHelp: () -> Unit = {},
    selectedGhId: String = Garden.GREENHOUSE_SUNLIT,
    onSelectGreenhouse: (String) -> Unit = {},
    decoSheetOpen: Boolean = false,
    decoFlashSlot: String? = null,
    decoFlashAt: Long = 0L,
    onOpenDeco: (() -> Unit)? = null,
) {
    val version = store.version
    val droplets = remember(version) { store.droplets() }
    val seeds = remember(version) { store.seeds() }
    val ghSteps = remember(version) {
        Garden.GREENHOUSES.associate { it.id to store.restoreStepOf(it.id) }
    }
    val greenhouseUnlocked = remember(version) {
        Garden.GREENHOUSES.associate { it.id to store.isGreenhouseUnlocked(it.id) }
    }
    val unlocked = remember(version) { Garden.PLANTS.associate { it.id to store.isPlantUnlocked(it.id) } }
    val stages = remember(version) { store.plantStages() }
    val gh: GreenhouseDef = Garden.greenhouse(selectedGhId)
    // Phase 7(v2.10): 온실 꾸미기 — 장식 스냅 슬롯 4곳의 배치 여부·스타일
    val decoEnabledMap = remember(version, gh.id) {
        Garden.DECO_SLOTS.associate { it.id to store.decoEnabled(gh.id, it.id) }
    }
    val decoStyleMap = remember(version, gh.id) {
        Garden.DECO_SLOTS.associate { it.id to store.decoStyleId(gh.id, it.id) }
    }
    val ghUnlocked = greenhouseUnlocked[gh.id] == true
    val ghPlants = remember(gh.id) { Garden.plantsFor(gh.id) }
    val restoreStep = ghSteps[gh.id] ?: 0
    // v10: 복원 단계별 전/후 시각 변화 — 0·1단계는 차분하고 안개 낀 초기 유리 온실, 2·3·4단계로 오를수록
    // 따뜻한 햇살·빛줄기·생기 있는 채도·떠다니는 꽃잎/빛가루가 단계별로 살아난다.
    val bloom = if (ghUnlocked) ((restoreStep - 1).coerceIn(0, 3)) / 3f else 0f
    val bgSaturation = if (ghUnlocked) 0.50f + 0.60f * bloom else 0.22f
    val bgBrightness = if (ghUnlocked) 0.84f + 0.18f * bloom else 0.68f
    val bgFilter = remember(gh.id, ghUnlocked, bgSaturation, bgBrightness) {
        ColorFilter.colorMatrix(
            ColorMatrix().apply {
                setToSaturation(bgSaturation)
                for (r in 0..2) for (c in 0..2) set(r, c, get(r, c) * bgBrightness)
            },
        )
    }
    // v10: 장식 4종 일러스트 비트맵(장면 Canvas 용 · 화면당 한 번만 디코딩)
    val decoImages = rememberDecoBitmaps()
    val isAutumn = gh.id == Garden.GREENHOUSE_AUTUMN
    val isMoonlit = gh.id == Garden.GREENHOUSE_MOONLIT
    val isWinter = gh.id == Garden.GREENHOUSE_WINTER
    val ghAccent = greenhouseAccent(gh.id)
    val ghSoft = greenhouseSoft(gh.id)
    val ghInk = greenhouseInkAccent(gh.id)
    val prereq = remember(gh.id) { Garden.prerequisiteOf(gh.id) }
    val prereqStep = prereq?.let { ghSteps[it.id] } ?: 0

    // v12: 온실 메인 무대 높이 — 화면 높이의 56%, 최소 380dp (최대 640dp)
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val stageHeightDp = remember(screenHeightDp) { greenhouseStageHeightDp(screenHeightDp) }
    val selectedPlantHeight = remember(stageHeightDp) { greenhousePlantHeightDp(stageHeightDp, selected = true) }
    val normalPlantHeight = remember(stageHeightDp) { greenhousePlantHeightDp(stageHeightDp, selected = false) }

    var selectedPlantId by remember(gh.id) { mutableStateOf(ghPlants.first().id) }
    // 온실을 바꾸면 그 온실의 첫 식물을 선택한다.
    val validSelection = ghPlants.any { it.id == selectedPlantId }
    val selectedId = if (validSelection) selectedPlantId else ghPlants.first().id

    var animPlant by remember { mutableStateOf<String?>(null) }
    var animStart by remember { mutableLongStateOf(0L) }
    var bloomPlant by remember { mutableStateOf<String?>(null) }
    var bloomStart by remember { mutableLongStateOf(0L) }
    var restoreFlash by remember { mutableIntStateOf(0) }

    // Phase 4: 식물 탭 인터랙션 — 반짝임 입자 + 유리 차임 + 도감 한줄 코멘트
    var tapPlantId by remember { mutableStateOf<String?>(null) }
    var tapStartMs by remember { mutableLongStateOf(0L) }
    var tapCount by remember { mutableIntStateOf(0) }
    var tapText by remember { mutableStateOf("") }

    // v12: 물 주기 인터랙션 — 물방울 낙하 + 금빛 성장 반짝임 + 성장 토스트
    var growFxPlant by remember { mutableStateOf<String?>(null) }
    var growFxStart by remember { mutableLongStateOf(0L) }
    var growToast by remember { mutableStateOf<String?>(null) }
    var growToastStart by remember { mutableLongStateOf(0L) }

    fun tapPlant(def: PlantDef) {
        selectedPlantId = def.id
        tapPlantId = def.id
        tapStartMs = clock.nowMs
        tapCount += 1
        tapText = Garden.tapComment(def, tapCount - 1)
        sfx.play(Sfx.CHIME, volume = 0.82f, rate = 1.0f + 0.035f * (tapCount % 4))
        haptics.place()
    }

    val selected = Garden.plant(selectedId)
    val selectedStage = stages[selectedId] ?: 0
    val selectedUnlocked = unlocked[selectedId] == true

    // 온실 화면 전체를 세로 스크롤로 둔다(확장된 장면 아래의 식물 상세·물 주기 버튼까지 스크롤로 이어진다).
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp),
    ) {
        Spacer(Modifier.height(6.dp))
        // ---- 헤더 (v2.10: 짙은 숲녹색 제목 + 브론즈 부제) ----
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(gh.name, color = Sunlit.Ink, fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                Text(gh.englishSubtitle, color = Sunlit.Bronze, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            StatPill("물방울 $droplets", Sunlit.DropletDeep)
            StatPill("씨앗 $seeds", Sunlit.EmeraldBright)
            StatPill("복원 $restoreStep/${Garden.RESTORE_MAX_STEPS}", Sunlit.Brass)
            Spacer(Modifier.weight(1f))
            if (!ghUnlocked) {
                Text(
                    text = "잠긴 온실",
                    color = ghInk,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(6.dp))

        // ---- 온실 선택 (햇살 · 가을 · 달빛 · 겨울 온실 — 4개 크림 칩) ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            for (def in Garden.GREENHOUSES) {
                val sel = def.id == selectedGhId
                val open = greenhouseUnlocked[def.id] == true
                val shape = RoundedCornerShape(12.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(shape)
                        .background(
                            if (sel) {
                                Brush.horizontalGradient(listOf(Color(0xFFFFF9E4), Color(0xFFE2F3E8)))
                            } else {
                                Brush.horizontalGradient(listOf(Color(0xFFF8FBF3), Color(0xFFEAF2EB)))
                            },
                        )
                        .border(
                            width = if (sel) 1.6.dp else 1.dp,
                            color = when {
                                sel -> Sunlit.Brass
                                open -> Sunlit.Brass.copy(alpha = 0.50f)
                                else -> Color(0xFFC3D3C9)
                            },
                            shape = shape,
                        )
                        .clickable {
                            if (selectedGhId != def.id) {
                                onSelectGreenhouse(def.id)
                                restoreFlash = 0
                                sfx.play(Sfx.SELECT, volume = 0.65f)
                            }
                        }
                        .padding(horizontal = 3.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = def.name,
                        color = if (open) (if (sel) Sunlit.Ink else Sunlit.InkSoft) else Sunlit.InkSoft.copy(alpha = 0.65f),
                        fontSize = 10.5.sp,
                        fontWeight = if (sel) FontWeight.Black else FontWeight.Bold,
                        maxLines = 1,
                    )
                    Text(
                        text = if (open) "열림" else "잠김",
                        color = if (open) greenhouseInkAccent(def.id) else Sunlit.Warning.copy(alpha = 0.85f),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        // ---- 온실 메인 무대 (v12: 화면 높이의 56%, 최소 380dp) ----
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(stageHeightDp.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF0A2620))
                .border(
                    width = 4.dp,
                    brush = Brush.verticalGradient(listOf(Sunlit.BrassHi, Sunlit.Brass, Sunlit.BrassDeep)),
                    shape = RoundedCornerShape(22.dp),
                )
                .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(22.dp)),
        ) {
            Image(
                painter = painterResource(greenhouseBgRes(gh.id)),
                contentDescription = gh.name,
                contentScale = ContentScale.Crop,
                alignment = BiasAlignment(horizontalBias = 0.5f, verticalBias = 0.42f),
                modifier = Modifier.fillMaxSize(),
                alpha = if (ghUnlocked) 1f else 0.42f,
                colorFilter = bgFilter,
            )
            // 위쪽 은은한 패널(복원 진행도)과 아래쪽 식물 무대 그늘
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        when {
                            isWinter -> Brush.verticalGradient(
                                0f to Color(0xAA0E2438),
                                0.28f to Color.Transparent,
                                0.62f to Color.Transparent,
                                1f to Color(0xCC0A1C2E),
                            )
                            isMoonlit -> Brush.verticalGradient(
                                0f to Color(0xAA0A1530),
                                0.28f to Color.Transparent,
                                0.62f to Color.Transparent,
                                1f to Color(0xCC071226),
                            )
                            isAutumn -> Brush.verticalGradient(
                                0f to Color(0xAA2B1406),
                                0.28f to Color.Transparent,
                                0.62f to Color.Transparent,
                                1f to Color(0xCC2A1408),
                            )
                            else -> Brush.verticalGradient(
                                0f to Color(0x66041418),
                                0.28f to Color.Transparent,
                                0.62f to Color.Transparent,
                                1f to Color(0xAA06181D),
                            )
                        },
                    ),
            )
            // v10: 초기 유리 온실의 차분하고 안개 낀 공기 — 복원이 오를수록 옅어지며 맑아진다
            if (ghUnlocked) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color(0xFFD9ECEF).copy(alpha = 0.06f + 0.34f * (1f - bloom)),
                                0.45f to Color(0xFFE6F3F1).copy(alpha = 0.03f + 0.25f * (1f - bloom)),
                                1f to Color(0xFFB7D6DA).copy(alpha = 0.02f + 0.15f * (1f - bloom)),
                            ),
                        ),
                )
            }
            // 유리 돔 빛줄기(God rays) + 따뜻한 햇살 + 돔 상단 유리 림 하이라이트 (v2.2 · v10 단계별 강화)
            Canvas(Modifier.fillMaxSize()) {
                val t = clock.nowMs / 1000f
                val tint = when {
                    isWinter -> Color(0xFFDFF6FF)
                    isMoonlit -> Color(0xFFC8DCFF)
                    isAutumn -> Color(0xFFFFE2A8)
                    else -> Color(0xFFFFF0C0)
                }
                // 복원 1단계는 은은하게(0.40) → 2·3·4단계로 오를수록 빛줄기가 굵고 환해진다(최대 1.20)
                val rayAlpha = if (ghUnlocked) 0.40f + 0.80f * bloom else 0.28f
                drawGodRays(
                    w = size.width,
                    h = size.height,
                    t = t,
                    tint = tint,
                    alpha = rayAlpha,
                    rays = 5,
                    lean = 0.30f,
                )
                if (ghUnlocked && bloom > 0.2f) {
                    // 복원이 오르면 사선 빛줄기를 한 겹 더 쏟아 뜨거운 햇살 느낌을 더한다
                    drawGodRays(
                        w = size.width,
                        h = size.height,
                        t = t * 1.35f + 3.1f,
                        tint = Color(0xFFFFE08A),
                        alpha = rayAlpha * 0.55f * bloom,
                        rays = 4,
                        lean = 0.40f,
                    )
                }
                if (ghUnlocked) {
                    // 유리돔 위에서 쏟아지는 따뜻한 햇살 무리 (Screen 가산광 · 1단계 아주 옅음 → 4단계 환함)
                    val sunCenter = Offset(size.width * 0.5f, -size.height * 0.06f)
                    val sunR = size.width * (0.55f + 0.28f * bloom)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFFE9A8).copy(alpha = 0.05f + 0.26f * bloom),
                                Color(0xFFFFD27A).copy(alpha = 0.03f + 0.10f * bloom),
                                Color.Transparent,
                            ),
                            center = sunCenter,
                            radius = sunR,
                        ),
                        radius = sunR,
                        center = sunCenter,
                        blendMode = BlendMode.Screen,
                    )
                    // 4단계 완전 복원: 유리 돔에 무지갯빛 굴절 아크가 맺힌다
                    if (restoreStep >= 4) {
                        drawArc(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xFFFFC8D8).copy(alpha = 0.18f),
                                    Color(0xFFFFF0B8).copy(alpha = 0.26f),
                                    Color(0xFFB8F4FF).copy(alpha = 0.20f),
                                    Color.Transparent,
                                ),
                            ),
                            startAngle = 200f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset(size.width * 0.04f, -size.height * 0.22f),
                            size = Size(size.width * 0.92f, size.height * 0.54f),
                            style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
                            blendMode = BlendMode.Plus,
                        )
                    }
                }
                // 유리 돔 상단을 가로지르는 흰 림빛 (복원이 오를수록 선명해진다)
                drawArc(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.10f + 0.20f * bloom),
                            Color.White.copy(alpha = 0.07f),
                            Color.White.copy(alpha = 0.08f + 0.16f * bloom),
                            Color.Transparent,
                        ),
                    ),
                    startAngle = 196f,
                    sweepAngle = 148f,
                    useCenter = false,
                    topLeft = Offset(-size.width * 0.08f, -size.height * 0.30f),
                    size = Size(size.width * 1.16f, size.height * 0.62f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            // Phase 7(v2.10): 장식 스냅 슬롯 4곳 — 복원 1~4단계에 하나씩 해금, 꾸미기 시트로 배치·스타일 선택
            if (ghUnlocked) {
                Canvas(Modifier.fillMaxSize()) {
                    val t = clock.nowMs / 1000f
                    val flash = if (decoFlashSlot != null && decoFlashAt > 0L) {
                        val p = ((clock.nowMs - decoFlashAt) / 900f).coerceIn(0f, 1f)
                        if (p < 1f) decoFlashSlot to p else null
                    } else null
                    drawGreenhouseDecor(
                        restoreStep = restoreStep,
                        enabled = decoEnabledMap,
                        styles = decoStyleMap,
                        showSlots = decoSheetOpen,
                        flashSlot = flash?.first,
                        flashProgress = flash?.second ?: 1f,
                        t = t,
                        themeTint = when {
                            isWinter -> Color(0xFFDFF6FF)
                            isMoonlit -> Color(0xFFC8DCFF)
                            isAutumn -> Color(0xFFFFE2A8)
                            else -> Color(0xFFFFF0C0)
                        },
                        images = decoImages,
                    )
                }
            }
            // 반딧불·꽃잎·빛가루 (복원 단계가 오를수록 많아지고 선명해진다)
            if (ghUnlocked) {
                Canvas(Modifier.fillMaxSize()) {
                    val t = clock.nowMs / 1000f
                    val count = 8 + restoreStep * 8
                    val dustAlpha = 0.30f + 0.70f * bloom
                    val petalCol = when {
                        isWinter -> Color(0xFFF2FBFF)
                        isMoonlit -> Color(0xFFC8D8FF)
                        isAutumn -> Color(0xFFFFB45C)
                        else -> Color(0xFFFFC2D4)
                    }
                    val petalCol2 = when {
                        isWinter -> Color(0xFFC8E8FF)
                        isMoonlit -> Color(0xFFE6D8FF)
                        isAutumn -> Color(0xFFFFD98A)
                        else -> Color(0xFFFFE6A8)
                    }
                    // 떠다니는 꽃잎 — 복원이 오를수록 많아진다 (1단계 7장 → 4단계 22장)
                    val petals = 2 + restoreStep * 5
                    for (i in 0 until petals) {
                        val speed = 0.030f + 0.012f * (i % 4)
                        val ph = ((t * speed + i * 0.173f) % 1f)
                        val sway = sin(t * 0.8f + i * 1.7f)
                        val px = (((i * 0.137f + 0.06f) * size.width + sway * size.width * 0.08f + ph * size.width * 0.10f) % size.width + size.width) % size.width
                        val py = -size.height * 0.06f + ph * size.height * 1.04f
                        val fadeInOut = sin(ph * Math.PI.toFloat()).coerceIn(0f, 1f)
                        val a = (if (fadeInOut < 0.06f) 0f else fadeInOut) * (0.22f + 0.55f * bloom)
                        val sz = (3.2f + 2.4f * ((i * 3) % 4) / 3f) * density
                        rotate(degrees = t * (26f + (i % 3) * 12f) * (if (i % 2 == 0) 1f else -1f) + i * 47f, pivot = Offset(px, py)) {
                            drawOval(
                                color = (if (i % 3 == 0) petalCol2 else petalCol).copy(alpha = a),
                                topLeft = Offset(px - sz, py - sz * 0.46f),
                                size = Size(sz * 2f, sz * 0.92f),
                            )
                            drawOval(
                                color = Color.White.copy(alpha = a * 0.55f),
                                topLeft = Offset(px - sz * 0.55f, py - sz * 0.20f),
                                size = Size(sz * 1.1f, sz * 0.34f),
                            )
                        }
                    }
                    // 반딧불·빛가루
                    for (i in 0 until count) {
                        val a = i * 2.399963f
                        val bx = (sin(a * 3.1f + i * 0.7f) * 0.5f + 0.5f) * size.width
                        val by = (sin(a * 2.3f + i * 1.3f) * 0.5f + 0.5f) * size.height * 0.82f
                        val drift = sin(t * 0.5f + i) * 14f
                        val tw = 0.5f + 0.5f * sin(t * (0.9f + (i % 5) * 0.2f) + i * 1.7f)
                        val px = (bx + drift + size.width) % size.width
                        val py = (by + sin(t * 0.35f + i * 0.8f) * 10f).coerceIn(0f, size.height)
                        val warm = i % 3 == 0
                        val col = when {
                            isWinter -> if (warm) Color(0xFFF2FBFF) else Color(0xFFA6DCFF)
                            isMoonlit -> if (warm) Color(0xFFE6F0FF) else Color(0xFF9BD8FF)
                            isAutumn -> if (warm) Color(0xFFFFE7B8) else Color(0xFFFFB45C)
                            else -> if (warm) Color(0xFFFFF0B8) else Color(0xFFC9FFF6)
                        }
                        val rad = (1.6f + (i % 4) * 0.8f) * density * (0.6f + 0.5f * tw) * (0.8f + 0.4f * bloom)
                        drawCircle(
                            color = col.copy(alpha = (0.08f + 0.36f * tw) * dustAlpha),
                            radius = rad,
                            center = Offset(px, py),
                        )
                        // 복원 3단계 이상: 빛가루 가운데 작은 흰 심지가 반짝인다
                        if (restoreStep >= 3) {
                            drawCircle(Color.White.copy(alpha = 0.38f * tw * bloom), radius = rad * 0.42f, center = Offset(px, py))
                        }
                    }
                    // 복원 단계가 오를수록 온실 가운데 빛무리가 환해진다
                    val glow = 0.03f + 0.17f * bloom
                    val glowCol = when {
                        isWinter -> Color(0xFFD6F2FF)
                        isMoonlit -> Color(0xFFB8D8FF)
                        isAutumn -> Color(0xFFFFD48A)
                        else -> Color(0xFFFFE9A8)
                    }
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(glowCol.copy(alpha = glow), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.28f),
                            radius = size.width * (0.62f + 0.20f * bloom),
                        ),
                        blendMode = BlendMode.Screen,
                    )
                    // 분수 물줄기 (복원 3단계 이상에서 보이는 작은 빛 분수)
                    if (restoreStep >= 3) {
                        val fx = size.width * 0.82f
                        val fy = size.height * 0.78f
                        val dropCol = when {
                            isWinter -> Color(0xFFE6FAFF)
                            isMoonlit -> Color(0xFFD8E6FF)
                            isAutumn -> Color(0xFFFFE2B0)
                            else -> Color(0xFFBFEFFF)
                        }
                        for (k in 0 until 7) {
                            val ph = ((t * 0.9f + k * 0.13f) % 1f)
                            val px = fx + sin(k * 1.1f) * 20f * ph * density
                            val py = fy - (34f * ph - 26f * ph * ph) * density
                            drawCircle(dropCol.copy(alpha = 0.65f * (1f - ph)), radius = 2.2f * density, center = Offset(px, py))
                        }
                    }
                }
            }
            // 화분을 받치는 오크 나무 선반 (v2.2 미니어처 온실 디테일)
            if (ghUnlocked) {
                Canvas(Modifier.fillMaxSize()) {
                    val t = clock.nowMs / 1000f
                    val shelfW = size.width * 0.94f
                    val left = (size.width - shelfW) / 2f
                    val topY = size.height - 43.dp.toPx()
                    drawOakShelf(left = left, topY = topY, width = shelfW, thickness = 30.dp.toPx(), ambient = t)
                }
            }

            // 복원 진행도 패널 (v12: 밝은 크림 유리 패널) — 장면 위모서리에 작게 둔다.
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .widthIn(max = 196.dp)
                    .creamPanel(
                        corner = 14.dp,
                        top = Color(0xF7FFFDF4),
                        mid = Color(0xF2F7F4E8),
                        bottom = Color(0xEEEAF4EC),
                        accent = ghInk,
                        accentAlpha = 0.85f,
                        elevation = 4.dp,
                        sheen = 0.8f,
                    )
                    .padding(horizontal = 9.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "${gh.name} 복원 $restoreStep / ${Garden.RESTORE_MAX_STEPS}",
                    color = ghInk,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (ghUnlocked) {
                    Text(
                        text = Garden.restoreStepName(gh.id, restoreStep),
                        color = Sunlit.Ink.copy(alpha = 0.88f),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (k in 0 until Garden.RESTORE_MAX_STEPS) {
                        Box(
                            Modifier
                                .width(24.dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (k < restoreStep) ghInk else Color(0xFFD8E5DD),
                                )
                                .border(
                                    1.dp,
                                    ghInk.copy(alpha = if (k < restoreStep) 0.85f else 0.25f),
                                    RoundedCornerShape(50),
                                ),
                        )
                    }
                }
                if (restoreFlash > 0 && ghUnlocked) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "온실이 ${Garden.restoreStepName(gh.id, restoreFlash)} 단계로 복원됐어요!",
                        color = Sunlit.Emerald,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!ghUnlocked) {
                // ---- 잠긴 온실 안내 (밝은 크림 카드) ----
                val preGh = prereq
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 22.dp)
                        .creamPanel(
                            corner = 18.dp,
                            accent = Sunlit.Brass,
                            accentAlpha = 0.85f,
                            oakRim = true,
                            oakWidth = 4.dp,
                            elevation = 12.dp,
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("${gh.name}은 아직 잠겨 있어요", color = ghInk, fontSize = 16.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(4.dp))
                    Text(gh.unlockHint, color = Sunlit.InkSoft, fontSize = 11.sp, textAlign = TextAlign.Center)
                    if (preGh != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${preGh.name} 복원 $prereqStep / ${Garden.RESTORE_MAX_STEPS}",
                            color = greenhouseInkAccent(preGh.id),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (k in 0 until Garden.RESTORE_MAX_STEPS) {
                                Box(
                                    Modifier
                                        .width(34.dp)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(if (k < prereqStep) greenhouseInkAccent(preGh.id) else Color(0xFFD8E5DD))
                                        .border(1.dp, greenhouseInkAccent(preGh.id).copy(alpha = if (k < prereqStep) 0.85f else 0.25f), RoundedCornerShape(50)),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "${gh.name}에는 " + ghPlants.joinToString(" · ") { it.name } + "이(가) 기다리고 있어요.",
                        color = Sunlit.InkSoft,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                // 식물 3그루 (장면 아래쪽 화분 무대 — 확장된 무대에 맞춰 화분도 커진다)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (def in ghPlants) {
                        val isSel = def.id == selectedId
                        val unlockedPlant = unlocked[def.id] == true
                        val st = stages[def.id] ?: 0
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .then(
                                    if (isSel) {
                                        Modifier.glassPanel(
                                            corner = 16.dp,
                                            top = Color(0x59FFE9A8),
                                            mid = Color(0x2EFFD98A),
                                            bottom = Color(0x1CFFC86A),
                                            accent = GT.GoldLight,
                                            accentAlpha = 0.85f,
                                            elevation = 0.dp,
                                            sheen = 0.7f,
                                        )
                                    } else Modifier.clip(RoundedCornerShape(16.dp))
                                )
                                .clickable { tapPlant(def) }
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
                                    .height((if (isSel) selectedPlantHeight else normalPlantHeight).dp),
                            )
                            Text(
                                text = if (unlockedPlant) Garden.stageName(st) else "잠김",
                                color = if (isSel) GT.GoldLight else Color(0xFFDCEFE4),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Phase 7(v2.10): 꾸미기 버튼 — 밝은 유리 알약 (v2.10 콘셉트의 맑고 화사한 톤)
            if (ghUnlocked && onOpenDeco != null && !decoSheetOpen) {
                val decoUnlocked = remember(restoreStep) { Garden.unlockedDecoSlots(restoreStep).size }
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xF7FFFFFF), Color(0xF2E7F7EF)),
                            ),
                        )
                        .border(1.4.dp, Color.White.copy(alpha = 0.95f), RoundedCornerShape(50))
                        .clickable {
                            sfx.play(Sfx.SELECT, volume = 0.72f)
                            haptics.place()
                            onOpenDeco()
                        }
                        .padding(start = 10.dp, end = 7.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Canvas(Modifier.size(15.dp)) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        for (k in 0 until 5) {
                            val a = k * (2.0 * Math.PI / 5.0) - Math.PI / 2.0
                            drawCircle(
                                color = Color(0xFFFF9FBB),
                                radius = size.minDimension * 0.19f,
                                center = Offset(c.x + (kotlin.math.cos(a) * size.width * 0.22f).toFloat(), c.y + (sin(a) * size.height * 0.22f).toFloat()),
                            )
                        }
                        drawCircle(Color(0xFFF2C66D), radius = size.minDimension * 0.14f, center = c)
                    }
                    Spacer(Modifier.width(5.dp))
                    Text("꾸미기", color = Sunlit.Ink, fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF6CC2A6))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    ) {
                        Text("$decoUnlocked/${Garden.DECO_SLOTS.size}", color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Phase 4: 식물 탭 반짝임 입자 + 도감 한줄 코멘트
            val tappedId = tapPlantId
            if (tappedId != null && ghUnlocked) {
                val elapsed = clock.nowMs - tapStartMs
                if (elapsed in 0L..2600L) {
                    val tappedIndex = ghPlants.indexOfFirst { it.id == tappedId }.coerceAtLeast(0)
                    val tappedPlant = Garden.plant(tappedId)
                    if (elapsed < 1500L) {
                        Canvas(Modifier.fillMaxSize()) {
                            val p = (elapsed / 1500f).coerceIn(0f, 1f)
                            val cx0 = size.width * (tappedIndex + 0.5f) / ghPlants.size
                            val cy0 = size.height * 0.62f
                            for (i in 0 until 16) {
                                val ang = i * 2.399963f + 0.4f
                                val dist = size.width * (0.06f + 0.34f * p) * (0.6f + 0.4f * ((i % 5) / 4f))
                                val px = cx0 + kotlin.math.cos(ang) * dist
                                val py = cy0 + kotlin.math.sin(ang) * dist * 0.9f - 46f * p * density
                                val fade = (1f - p).coerceIn(0f, 1f)
                                val tw = 0.6f + 0.4f * sin(elapsed / 90f + i * 1.3f)
                                val col = if (isWinter) Color(0xFFEAF9FF) else ghSoft
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(col.copy(alpha = 0.55f * fade * tw), Color.Transparent),
                                        center = Offset(px, py),
                                        radius = 16f * density,
                                    ),
                                    radius = 16f * density,
                                    center = Offset(px, py),
                                )
                                drawPath(
                                    starPath(
                                        Offset(px, py),
                                        (8f + 4f * (i % 3)) * density * (0.7f + 0.5f * tw),
                                        2.4f * density,
                                        points = 4,
                                        rotationDeg = elapsed * 0.08f * (if (i % 2 == 0) 1f else -1f),
                                    ),
                                    Color.White.copy(alpha = fade * 0.95f),
                                )
                            }
                        }
                    }
                    val fadeOut = if (elapsed > 2100L) ((2600L - elapsed) / 500f).coerceIn(0f, 1f) else 1f
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 82.dp, start = 12.dp, end = 12.dp)
                            .graphicsLayer { alpha = fadeOut }
                            .creamPanel(
                                corner = 14.dp,
                                accent = ghInk,
                                accentAlpha = 0.80f,
                                elevation = 6.dp,
                            )
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("\u2728 ${tappedPlant.name}", color = ghInk, fontSize = 11.sp, fontWeight = FontWeight.Black)
                        Text(tapText, color = Sunlit.Ink, fontSize = 11.sp, textAlign = TextAlign.Center)
                    }
                }
            }

            // v12: 물 주기 인터랙션 이펙트 — 물방울 낙하 + 화분 주변 금빛 성장 반짝임
            val fxPlantId = growFxPlant
            if (fxPlantId != null && ghUnlocked) {
                val fxProgress = wateringFxProgress(growFxStart, clock.nowMs)
                if (fxProgress >= 0f) {
                    val fxIndex = ghPlants.indexOfFirst { it.id == fxPlantId }.coerceAtLeast(0)
                    Canvas(Modifier.fillMaxSize()) {
                        val cx = size.width * (fxIndex + 0.5f) / ghPlants.size
                        drawWateringFx(
                            progress = fxProgress,
                            centerX = cx,
                            topY = size.height * 0.16f,
                            potY = size.height * 0.80f,
                            plantHalfW = size.width / ghPlants.size * 0.42f,
                            accent = ghAccent,
                            ambient = clock.nowMs / 1000f,
                        )
                    }
                }
            }

            // v12: 성장 토스트 배너 — `새싹으로 자랐어요! 🌱` (약 2초, 크림·금빛 알약)
            val toastText = growToast
            if (toastText != null) {
                val el = clock.nowMs - growToastStart
                if (el in 0L..WateringFxTiming.TOAST_MS) {
                    val a = growToastAlpha(el)
                    val slideIn = (el / 180f).coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 84.dp, start = 10.dp, end = 10.dp)
                            .graphicsLayer {
                                alpha = a
                                translationY = (1f - slideIn) * -12f
                            }
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(listOf(Color(0xFFFFFCE8), Color(0xFFE4F5E9))))
                            .border(1.5.dp, Sunlit.Brass, RoundedCornerShape(50))
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = toastText,
                            color = Sunlit.Ink,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        if (!ghUnlocked) {
            // 잠긴 온실: 식물 카드 대신 해금 안내 (밝은 크림 카드)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .creamPanel(
                        corner = 18.dp,
                        accent = Sunlit.Brass,
                        accentAlpha = 0.85f,
                        oakRim = true,
                        oakWidth = 3.dp,
                        elevation = 8.dp,
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Text(
                    text = "${gh.name} 열기",
                    color = ghInk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when (gh.id) {
                        Garden.GREENHOUSE_WINTER ->
                            "달빛 온실 복원을 4단계까지 마치면 겨울 온실이 열리고, 그 안에서 새로운 식물 3종을 키울 수 있어요. 스테이지 21~30 클리어로 겨울 온실을 복원하세요."
                        Garden.GREENHOUSE_MOONLIT ->
                            "가을 온실 복원을 4단계까지 마치면 달빛 온실이 열리고, 그 안에서 새로운 식물 3종을 키울 수 있어요. 스테이지 16~20 클리어로 달빛 온실을 복원하세요."
                        else ->
                            "햇살 온실 복원을 4단계까지 마치면 가을 온실이 열리고, 그 안에서 새로운 식물 3종을 키울 수 있어요. 스테이지 11~15 클리어로 가을 온실을 복원하세요."
                    },
                    color = Sunlit.Ink.copy(alpha = 0.92f),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                )
                Spacer(Modifier.height(8.dp))
                for (def in ghPlants) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(ghAccent),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(def.name, color = Sunlit.Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(6.dp))
                        Text(def.tagline, color = Sunlit.InkSoft, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        } else {
            // ---- 식물 3종 선택 카드 (밝은 크림 칩) ----
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (def in ghPlants) {
                    val isSel = def.id == selectedId
                    val unlockedPlant = unlocked[def.id] == true
                    val st = stages[def.id] ?: 0
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .creamChip(
                                corner = 14.dp,
                                accent = if (isSel) Sunlit.Brass else Sunlit.Brass.copy(alpha = 0.50f),
                                top = if (isSel) Color(0xFFFFFAE8) else Sunlit.CardTop,
                                bottom = if (isSel) Color(0xFFE4F4E9) else Sunlit.CardPale,
                                accentAlpha = if (isSel) 0.90f else 0.45f,
                            )
                            .clickable { tapPlant(def) }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = def.name,
                                color = if (unlockedPlant) Sunlit.Ink else Sunlit.InkSoft.copy(alpha = 0.72f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (unlockedPlant) Garden.stageName(st) else "씨앗으로 깨우기",
                                color = if (unlockedPlant) Sunlit.Emerald else Sunlit.InkSoft.copy(alpha = 0.75f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // ---- 선택한 식물 상세 패널 (v2.10 크림 유리 + 황동 테두리) ----
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .creamPanel(
                        corner = 18.dp,
                        accent = ghInk,
                        accentAlpha = 0.80f,
                        oakRim = true,
                        oakWidth = 3.dp,
                        elevation = 8.dp,
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(86.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(greenhousePreviewTop(gh.id), Sunlit.CardBottom),
                                ),
                            )
                            .border(1.dp, Sunlit.Brass.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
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
                            Text(selected.name, color = Sunlit.Ink, fontSize = 17.sp, fontWeight = FontWeight.Black)
                            Spacer(Modifier.width(6.dp))
                            RarityBadge(selected.rarity)
                        }
                        Text(selected.tagline, color = Sunlit.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        // 4단계 진행 점
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            for (k in 0..Garden.MAX_STAGE) {
                                val reached = selectedUnlocked && k <= selectedStage
                                Box(
                                    Modifier
                                        .size(if (k == selectedStage && selectedUnlocked) 11.dp else 8.dp)
                                        .clip(CircleShape)
                                        .background(if (reached) (if (k == Garden.MAX_STAGE) Sunlit.Brass else Sunlit.EmeraldBright) else Color(0xFFD7E3DB))
                                        .border(
                                            1.dp,
                                            if (reached) Sunlit.BrassDeep.copy(alpha = 0.75f) else Sunlit.Brass.copy(alpha = 0.40f),
                                            CircleShape,
                                        ),
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = Garden.STAGE_NAMES.joinToString(" → "),
                                color = Sunlit.InkSoft,
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(selected.description, color = Sunlit.Ink.copy(alpha = 0.92f), fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(6.dp))
                Text("획득 경로 · ${selected.source}", color = Sunlit.Bronze, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))

                when {
                    !selectedUnlocked -> {
                        val canUnlock = seeds >= Garden.UNLOCK_SEED_COST
                        GlassButton(
                            text = "씨앗 ${Garden.UNLOCK_SEED_COST}개로 깨우기",
                            sub = if (canUnlock) "마일스톤 스테이지(5·10·15·20·30)와 일일 도전 연속 보상으로 씨앗을 얻어요"
                            else "씨앗이 부족해요 · 현재 씨앗 ${seeds}개",
                            height = 56.dp,
                            subMaxLines = 2,
                            onClick = {
                                if (store.unlockPlant(selected.id)) {
                                    sfx.play(Sfx.GROW, volume = 0.9f)
                                    haptics.place()
                                    animPlant = selected.id
                                    animStart = clock.nowMs
                                    growToast = growToastText(0)
                                    growToastStart = clock.nowMs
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
                                .background(Color(0xFFFFF6D6))
                                .border(1.dp, Sunlit.Brass.copy(alpha = 0.70f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "개화 완성! 도감에 기록되었어요.",
                                color = Sunlit.GoldText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    else -> {
                        val cost = Garden.nextCost(selected, selectedStage) ?: 0
                        val nextStage = selectedStage + 1
                        val canGrow = droplets >= cost
                        GlassButton(
                            text = "물 주기 · 물방울 -$cost",
                            // v12: 부족할 때도 2줄로 넘치지 않게 컴팩트한 1줄 문구
                            sub = wateringSubText(canGrow, droplets, cost, selectedStage, nextStage),
                            height = 56.dp,
                            subMaxLines = 1,
                            subFontSize = 10.sp,
                            onClick = {
                                val next = store.growPlant(selected.id)
                                if (next >= 0) {
                                    animPlant = selected.id
                                    animStart = clock.nowMs
                                    // v12: 물 주기 인터랙션 — 물방울 낙하 · 금빛 성장 반짝임 · 성장 토스트
                                    growFxPlant = selected.id
                                    growFxStart = clock.nowMs
                                    growToast = growToastText(next)
                                    growToastStart = clock.nowMs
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
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun RarityBadge(rarity: PlantRarity) {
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
