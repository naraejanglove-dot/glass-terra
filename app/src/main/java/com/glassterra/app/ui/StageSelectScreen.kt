package com.glassterra.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glassterra.app.ProgressStore
import com.glassterra.app.audio.Sfx
import com.glassterra.app.audio.SfxPlayer
import com.glassterra.app.meta.Boosters
import com.glassterra.app.meta.Garden
import com.glassterra.app.meta.VerticalSlice
import com.glassterra.core.BoosterKind
import com.glassterra.core.DailyChallenge
import com.glassterra.core.StageCatalog
import com.glassterra.core.StageConfig
import java.time.LocalDate

/**
 * v14 첫 화면 — v2.2 「메인 온실 허브」 싱크 업 + 60fps 최적화.
 *
 * - 첫 진입 챕터는 `puzzleChapterForStage(store.nextStageToPlay())` 와 같은 함수에서 뽑는다.
 * - 로고 바로 아래 흰 알약(챕터명)을 걷어 내고 `GLASS TERRA` 로고를 더 크고 입체적으로.
 * - 가운데 큰 유리 돔 + 양옆에 이전/다음 돔(scale 0.62 · alpha 0.78)을 나란히 둔 3단 캐러셀.
 *   양옆 돔이나 `<` `>` 버튼을 탭하면 그 챕터로 전환된다.
 * - 이름표·별/잠금 배지는 돔 바로 아래 받침대 앞 콤팩트 딥그린·금빛 리본으로 정리.
 * - 상단 아이콘·좌우 화살표·보조 원형 버튼은 반투명 딥그린 유리 + 금빛 테두리 톤.
 * - `PLAY · STAGE N` 버튼 양끝에 작은 꽃·잎사귀 장식을 더했다.
 *
 * 성능: 프레임마다 바뀌는 값(돔 둥둥 부유·전환 진행도)은 graphicsLayer/Canvas 람다 안에서만 읽어
 * 재구성을 만들지 않고, 그라디언트·아우라는 remember / drawWithCache 로 한 번만 만든다.
 */
@Composable
fun StageSelectScreen(
    store: ProgressStore,
    sfx: SfxPlayer,
    sfxOn: Boolean,
    onToggleSfx: () -> Unit,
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
    val unlockedStages = remember(version) { (1..count).map { store.isStageUnlocked(it) } }
    val next = remember(version) { store.nextStageToPlay().coerceIn(1, VerticalSlice.VISIBLE_STAGE_COUNT) }
    val totalStars = stars.sum()
    val maxStars = store.maxTotalStars()
    val droplets = remember(version) { store.droplets() }
    val seeds = remember(version) { store.seeds() }
    val unlockAll = remember(version) { store.unlockAll }
    val ghUnlocked = remember(version) { Garden.GREENHOUSES.associate { it.id to store.isGreenhouseUnlocked(it.id) } }
    val scissors = remember(version) { store.scissors() }
    val refreshes = remember(version) { store.refreshes() }

    val today = remember { LocalDate.now().toString() }
    val dailyCleared = remember(version, today) { store.isDailyCleared(today) }
    val dailyStreak = remember(version) { store.dailyStreak() }

    // v14: 허브 중앙 챕터 — 퍼즐 배경 챕터(puzzleChapterForStage)와 같은 함수에서 뽑아 항상 일치한다.
    var chapter by remember { mutableStateOf(hubChapterForStage(next)) }
    var showStages by remember { mutableStateOf(false) }

    BackHandler(enabled = showStages) { showStages = false }

    val starOf: (Int) -> Int = { stage -> stars.getOrElse(stage - 1) { 0 } }
    val lockedOf: (HubChapter) -> Boolean = { c -> ghUnlocked[c.greenhouseId] != true }

    // 배경 위·아래 그늘 그라디언트는 한 번만 만든다(재구성마다 새 Brush 를 만들지 않는다).
    val lobbyShade = remember {
        Brush.verticalGradient(
            0f to Color(0x40FFF9E4),
            0.22f to Color.Transparent,
            0.62f to Color.Transparent,
            1f to Color(0x73123024),
        )
    }

    Box(Modifier.fillMaxSize()) {
        // ---- 풀 블리드 햇살 유리 온실 로비 일러스트 (painterResource 는 리소스별로 캐시된다) ----
        Image(
            painter = painterResource(lobbyBackgroundRes()),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // 위(로고·HUD)와 아래(PLAY·보조 버튼)에만 아주 옅은 그늘을 깔아 글자 가독성을 돕는다.
        Box(Modifier.fillMaxSize().background(lobbyShade))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
        ) {
            Spacer(Modifier.height(6.dp))
            HubTopHud(
                droplets = droplets,
                starText = hubStarText(totalStars, maxStars),
                sfxOn = sfxOn,
                onOpenHelp = {
                    sfx.play(Sfx.SELECT, volume = 0.7f)
                    onOpenHelp()
                },
                onToggleSfx = {
                    sfx.play(Sfx.SELECT, volume = 0.7f)
                    onToggleSfx()
                },
                onOpenSettings = onOpenSettings?.let {
                    {
                        sfx.play(Sfx.SELECT, volume = 0.7f)
                        it()
                    }
                },
                onOpenAchievements = {
                    sfx.play(Sfx.SELECT, volume = 0.7f)
                    onOpenAchievements()
                },
            )
            Spacer(Modifier.height(2.dp))
            HubLogo()

            // ---- 중앙: 3단 유리 돔 캐러셀 (가운데 + 양옆 이전/다음) ----
            HubDomeCarousel(
                chapter = chapter,
                onSelect = { picked ->
                    if (picked != chapter) {
                        sfx.play(Sfx.SELECT, volume = 0.7f)
                        chapter = picked
                    }
                },
                lockedOf = lockedOf,
                starsOf = starOf,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )

            // ---- 하단 주인공: 큰 에메랄드·금빛 PLAY 버튼 ----
            HubPlayButton(
                nextStage = next,
                onClick = {
                    sfx.play(Sfx.SELECT)
                    onStartStage(next - 1)
                },
            )
            Spacer(Modifier.height(8.dp))

            // ---- 보조 원형 아이콘 버튼: 📅 일일 도전 · 🗺 스테이지 ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 30.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HubRoundButton(
                    icon = IconKind.CALENDAR,
                    label = "일일 도전",
                    badge = if (dailyStreak > 0) "🔥$dailyStreak" else null,
                    showDot = !dailyCleared,
                    contentDescription = if (dailyCleared) "일일 도전 · 오늘 클리어" else "일일 도전",
                    onClick = {
                        sfx.play(Sfx.SELECT)
                        onStartDaily(today)
                    },
                )
                HubRoundButton(
                    icon = IconKind.GRID,
                    label = "스테이지",
                    contentDescription = "스테이지 1~${VerticalSlice.VISIBLE_STAGE_COUNT} 목록",
                    onClick = {
                        sfx.play(Sfx.SELECT, volume = 0.75f)
                        showStages = true
                    },
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        // ---- 스테이지 1~30 그리드 시트 ----
        if (showStages) {
            StageListSheet(
                stages = stages,
                stars = stars,
                best = best,
                unlocked = unlockedStages,
                droplets = droplets,
                seeds = seeds,
                scissors = scissors,
                refreshes = refreshes,
                unlockAll = unlockAll,
                versionName = VERSION_NAME,
                onBuyScissors = {
                    if (store.buyBooster(BoosterKind.SCISSORS)) {
                        sfx.play(Sfx.DROPLET, volume = 0.85f)
                    } else {
                        sfx.play(Sfx.ERROR)
                    }
                },
                onBuyRefresh = {
                    if (store.buyBooster(BoosterKind.REFRESH)) {
                        sfx.play(Sfx.DROPLET, volume = 0.85f)
                    } else {
                        sfx.play(Sfx.ERROR)
                    }
                },
                onToggleUnlockAll = {
                    sfx.play(Sfx.SELECT)
                    store.unlockAll = !store.unlockAll
                },
                onPick = { idx ->
                    sfx.play(Sfx.SELECT)
                    showStages = false
                    onStartStage(idx)
                },
                onClose = { showStages = false },
            )
        }
    }
}

/** v15 표시용 버전 문구(시트 하단). */
private const val VERSION_NAME = "v1.0.0-rc7"

/** 상단 미니멀 HUD: `💧 25` · `⭐ 12/90` + 딥그린 유리 아이콘 버튼 `?` `🔊` `⚙` `🏆`. */
@Composable
private fun HubTopHud(
    droplets: Int,
    starText: String,
    sfxOn: Boolean,
    onOpenHelp: () -> Unit,
    onToggleSfx: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    onOpenAchievements: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        IconBadge(
            glyph = "💧",
            text = "$droplets",
            accent = LobbyGold,
            light = false,
            contentDescription = "물방울 $droplets",
        )
        IconBadge(
            glyph = "⭐",
            text = starText,
            accent = LobbyGold,
            light = false,
            contentDescription = "별 $starText",
        )
        Spacer(Modifier.weight(1f))
        GlassIconButton(
            icon = IconKind.HELP,
            size = 32.dp,
            circle = true,
            deepGlass = true,
            contentDescription = "게임 설명",
            onClick = onOpenHelp,
        )
        GlassIconButton(
            icon = if (sfxOn) IconKind.SOUND_ON else IconKind.SOUND_OFF,
            size = 32.dp,
            circle = true,
            deepGlass = true,
            highlighted = sfxOn,
            contentDescription = if (sfxOn) "효과음 끄기" else "효과음 켜기",
            onClick = onToggleSfx,
        )
        if (onOpenSettings != null) {
            GlassIconButton(
                icon = IconKind.SETTINGS,
                size = 32.dp,
                circle = true,
                deepGlass = true,
                contentDescription = "설정",
                onClick = onOpenSettings,
            )
        }
        GlassIconButton(
            icon = IconKind.TROPHY,
            size = 32.dp,
            circle = true,
            deepGlass = true,
            contentDescription = "업적",
            onClick = onOpenAchievements,
        )
    }
}

/**
 * `GLASS TERRA` 세리프 이탤릭 로고 — v14: 더 큼직하고 입체적으로.
 * 아래 어두운 숲녹색 층 + 밝은 유리 그라디언트 앞면 + 금빛 장식선·별, 뒤에 은은한 타원 링.
 */
@Composable
private fun HubLogo() {
    val frontBrush = remember {
        Brush.verticalGradient(listOf(Color(0xFFFFFEF4), Color(0xFFE9F6DC), Color(0xFFB4DAB9)))
    }
    val ringBrush = remember {
        Brush.horizontalGradient(
            listOf(Color.Transparent, Color(0xCCFFF6D6), Sunlit.BrassHi, Color(0xCCFFF6D6), Color.Transparent),
        )
    }
    val lineBrush = remember {
        Brush.horizontalGradient(
            listOf(Color.Transparent, Sunlit.Brass, Color(0xFFF3DC94), Sunlit.Brass, Color.Transparent),
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        // 로고 뒤 은은한 크림빛 아우라 + 금빛 타원 링 (사이즈가 바뀔 때만 그라디언트를 만든다)
        Spacer(
            Modifier
                .matchParentSize()
                .drawWithCache {
                    val aura = Brush.radialGradient(
                        colors = listOf(Color(0xE6FFFDF2), Color(0x80FFFDF2), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.52f),
                        radius = size.width * 0.46f,
                    )
                    onDrawBehind {
                        drawOval(
                            brush = aura,
                            topLeft = Offset(size.width * 0.06f, -size.height * 0.55f),
                            size = Size(size.width * 0.88f, size.height * 2.1f),
                        )
                        // p3 로고처럼 타원형 유리 링을 은은하게 둘러 준다
                        drawOval(
                            brush = ringBrush,
                            topLeft = Offset(size.width * 0.20f, size.height * 0.02f),
                            size = Size(size.width * 0.60f, size.height * 0.98f),
                            style = Stroke(width = 1.4.dp.toPx()),
                        )
                    }
                },
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LogoLeaf(Modifier.size(26.dp))
                Spacer(Modifier.width(6.dp))
                Box(contentAlignment = Alignment.Center) {
                    // 입체감: 아래로 살짝 내려앉은 어두운 숲녹색 층
                    Text(
                        text = "GLASS TERRA",
                        color = Color(0xFF0C3529),
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Black,
                        fontSize = 34.sp,
                        letterSpacing = 0.5.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.graphicsLayer {
                            translationY = 2.6.dp.toPx()
                            alpha = 0.72f
                        },
                    )
                    // 앞면: 밝은 크림→연녹빛 유리 그라디언트 + 부드러운 그림자
                    Text(
                        text = "GLASS TERRA",
                        color = Color.Unspecified,
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Black,
                        fontSize = 34.sp,
                        letterSpacing = 0.5.sp,
                        maxLines = 1,
                        softWrap = false,
                        style = TextStyle(
                            brush = frontBrush,
                            shadow = Shadow(
                                color = Color(0xAA0A2E22),
                                offset = Offset(0.6f, 2.2f),
                                blurRadius = 4f,
                            ),
                        ),
                    )
                }
                Spacer(Modifier.width(6.dp))
                LogoLeaf(Modifier.size(26.dp).graphicsLayer { scaleX = -1f })
            }
            Canvas(Modifier.width(236.dp).height(12.dp)) {
                val w = size.width
                val y = size.height * 0.5f
                drawLine(
                    brush = lineBrush,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawPath(
                    starPath(Offset(w * 0.5f, y), 5.2.dp.toPx(), 2.0.dp.toPx(), points = 4, rotationDeg = 0f),
                    Color(0xFFD9B25C),
                )
                drawPath(
                    starPath(Offset(w * 0.36f, y), 2.8.dp.toPx(), 1.1.dp.toPx(), points = 4, rotationDeg = 0f),
                    Color(0xCCFFF3C8),
                )
                drawPath(
                    starPath(Offset(w * 0.64f, y), 2.8.dp.toPx(), 1.1.dp.toPx(), points = 4, rotationDeg = 0f),
                    Color(0xCCFFF3C8),
                )
            }
        }
    }
}

/** 로고 옆 작은 금빛 잎사귀. */
@Composable
private fun LogoLeaf(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val leaf = Path().apply {
            moveTo(0.14f * w, 0.84f * h)
            cubicTo(0.10f * w, 0.36f * h, 0.46f * w, 0.12f * h, 0.88f * w, 0.14f * h)
            cubicTo(0.86f * w, 0.56f * h, 0.66f * w, 0.86f * h, 0.14f * w, 0.84f * h)
            close()
        }
        drawPath(
            leaf,
            Brush.linearGradient(
                listOf(Color(0xFFF3DC94), Sunlit.Brass, Color(0xFF8DA85C)),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
        )
        drawLine(Color(0xFF6E5A22).copy(alpha = 0.65f), Offset(0.22f * w, 0.78f * h), Offset(0.66f * w, 0.36f * h), strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
    }
}

/**
 * v14 3단 유리 돔 캐러셀 — 가운데 큰 돔 + 양옆 이전/다음 돔(scale 0.62 · alpha 0.78).
 * 양옆 돔이나 `<` `>` 버튼을 탭하면 그 챕터로 전환된다.
 */
@Composable
private fun HubDomeCarousel(
    chapter: HubChapter,
    onSelect: (HubChapter) -> Unit,
    lockedOf: (HubChapter) -> Boolean,
    starsOf: (Int) -> Int,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        // R2: 1차 버티컬 슬라이스 — 햇살 온실만 열려 있고, 가을·달빛·겨울은 COMING SOON 으로 조용히 뒤에 둔다.
        val center = HubChapter.SUNLIT
        val domeH = minOf(maxHeight * 0.64f, maxWidth * 0.58f).coerceIn(120.dp, 300.dp)
        val domeW = domeH * 0.75f

        // 가운데 돔 둥둥 부유 — State 값은 graphicsLayer 람다 안에서만 읽는다(매 프레임 재구성 없음).
        val bob = rememberInfiniteTransition(label = "dome-bob").animateFloat(
            initialValue = -4f,
            targetValue = 4f,
            animationSpec = infiniteRepeatable(tween(2600), RepeatMode.Reverse),
            label = "dome-bob-f",
        )
        // 처음 열 때 햇살 돔이 톡 튀어오르듯 등장
        val enter = remember { Animatable(1f) }
        LaunchedEffect(center) {
            enter.snapTo(0f)
            enter.animateTo(1f, tween(HUB_CAROUSEL_MS, easing = FastOutSlowInEasing))
        }

        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            // ---- 양옆 COMING SOON 돔 (가을 · 겨울) — 잠금 배지만, 탭 불가 ----
            for (slot in HubSlot.entries) {
                if (slot == HubSlot.CENTER) continue
                val sideChapter = if (slot == HubSlot.LEFT) HubChapter.AUTUMN else HubChapter.MOONLIT
                val dir = if (slot == HubSlot.LEFT) -1f else 1f
                HubDomeSlot(
                    chapter = sideChapter,
                    locked = true,
                    comingSoon = true,
                    starsOf = starsOf,
                    domeW = domeW,
                    domeH = domeH,
                    compact = true,
                    bob = null,
                    modifier = Modifier.graphicsLayer {
                        scaleX = HUB_SIDE_SCALE
                        scaleY = HUB_SIDE_SCALE
                        alpha = 0.42f
                        translationX = dir * domeW.toPx() * HUB_SIDE_OFFSET_FRACTION
                        translationY = (domeH + 52.dp).toPx() * (1f - HUB_SIDE_SCALE) * 0.5f
                    },
                )
            }

            // ---- 가운데 큰 햇살 돔 ----
            HubDomeSlot(
                chapter = center,
                locked = lockedOf(center),
                starsOf = starsOf,
                domeW = domeW,
                domeH = domeH,
                compact = false,
                bob = bob,
                modifier = Modifier.graphicsLayer {
                    val p = enter.value
                    val s = 0.86f + 0.14f * easeOutBack(p)
                    scaleX = s
                    scaleY = s
                },
            )
        }
    }
}

/**
 * 캐러셀 한 칸: 유리 돔 + 받침대 앞 딥그린·금빛 리본 이름표 + 별/잠금 배지.
 * [compact] 는 양옆 돔용으로, graphicsLayer 로 0.62 배 축소되는 것을 감안해 글자를 조금 크게 잡는다.
 */
@Composable
private fun HubDomeSlot(
    chapter: HubChapter,
    locked: Boolean,
    starsOf: (Int) -> Int,
    domeW: androidx.compose.ui.unit.Dp,
    domeH: androidx.compose.ui.unit.Dp,
    compact: Boolean,
    bob: State<Float>?,
    modifier: Modifier = Modifier,
    comingSoon: Boolean = false,
) {
    val auraColors = remember { listOf(Color(0xCCFFF8DC), Color(0x66FFF2C4), Color.Transparent) }
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            // 돔 뒤 따뜻한 크림빛 아우라 — drawWithCache 로 사이즈가 바뀔 때만 그라디언트를 만든다
            Spacer(
                Modifier
                    .size(domeW * 1.24f, domeH * 1.04f)
                    .drawWithCache {
                        val aura = Brush.radialGradient(
                            colors = auraColors,
                            center = Offset(size.width * 0.5f, size.height * 0.52f),
                            radius = size.width * 0.52f,
                        )
                        onDrawBehind {
                            drawOval(brush = aura, topLeft = Offset.Zero, size = size)
                        }
                    },
            )
            Image(
                painter = painterResource(hubDomeRes(chapter)),
                contentDescription = "${chapter.labelKo} 온실 유리 돔",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(domeW, domeH)
                    .graphicsLayer {
                        alpha = if (locked) 0.60f else 1f
                        // 부유 값은 여기(그리기 단계)에서만 읽는다
                        translationY = (bob?.value ?: 0f) * density
                    },
            )
            if (locked) {
                // 잠긴 돔은 중앙 자물쇠 배지로 잠금을 한눈에 보여 준다(양옆은 축소 비율에 맞게 작게).
                val emojiSize = if (compact) 30.sp else 24.sp
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Color(0xD9193C34))
                        .border(2.dp, LobbyGold, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("🔒", fontSize = emojiSize)
                }
            }
        }

        // ---- 유리 돔 바로 아래(받침대 앞) 콤팩트 딥그린·금빛 리본 이름표 ----
        // v15: 양옆 미니 돔은 이름표 글자를 지우고 잠금/상태 배지만 남긴다(가운데 돔 이름과 겹침 제거).
        if (hubShowsNameRibbon(compact)) {
            HubNameRibbon(label = hubRibbonName(chapter), compact = false)
        } else {
            // 이름표가 있던 자리만큼 빈 여백을 두어 양옆 돔 받침대 높이를 가운데와 맞춘다.
            Spacer(Modifier.height(28.dp))
        }
        Spacer(Modifier.height(3.dp))
        if (comingSoon) {
            HubStarBadge(text = VerticalSlice.COMING_SOON_LABEL, locked = true, compact = true, comingSoon = true)
        } else {
            HubStarBadge(
                text = hubDomeBadgeText(chapter, starsOf, unlocked = !locked, compact = compact),
                locked = locked,
                compact = compact,
            )
        }
    }
}

/** 돔 받침대 앞 딥그린·금빛 리본 이름표 (`Sunny Greenhouse`). */
@Composable
private fun HubNameRibbon(label: String, compact: Boolean) {
    val fill = remember { Brush.horizontalGradient(listOf(Color(0xF0346B4E), Color(0xF0164735), Color(0xF03C7853))) }
    val rim = remember { Brush.verticalGradient(listOf(Color(0xFFFFF0BC), Sunlit.Brass, Color(0xFF9E6E24))) }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(fill)
            .border(1.3.dp, rim, RoundedCornerShape(50))
            .padding(horizontal = if (compact) 16.dp else 11.dp, vertical = if (compact) 4.dp else 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Canvas(Modifier.size(if (compact) 15.dp else 10.dp)) {
            val w = size.width
            val h = size.height
            val leaf = Path().apply {
                moveTo(0.14f * w, 0.84f * h)
                cubicTo(0.10f * w, 0.36f * h, 0.46f * w, 0.12f * h, 0.88f * w, 0.14f * h)
                cubicTo(0.86f * w, 0.56f * h, 0.66f * w, 0.86f * h, 0.14f * w, 0.84f * h)
                close()
            }
            drawPath(leaf, Color(0xFFE9D58A))
        }
        Text(
            text = label,
            color = LobbyCreamText,
            fontFamily = FontFamily.Serif,
            fontStyle = FontStyle.Italic,
            fontWeight = FontWeight.Black,
            fontSize = if (compact) 17.sp else 12.5.sp,
            letterSpacing = 0.2.sp,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(
                shadow = Shadow(color = Color(0x99061F17), offset = Offset(0f, 1.2f), blurRadius = 3f),
            ),
        )
    }
}

/** 돔 이름표 아래 배지 — 열림 `⭐ 12/30`, 잠김 `🔒 잠김`. */
@Composable
private fun HubStarBadge(text: String, locked: Boolean, compact: Boolean, comingSoon: Boolean = false) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xE6102F29))
            .border(1.dp, LobbyGold.copy(alpha = 0.78f), RoundedCornerShape(50))
            .padding(horizontal = if (compact) 13.dp else 9.dp, vertical = if (compact) 3.dp else 2.dp),
    ) {
        Text(
            text = text,
            color = if (locked) Color(0xFFE9DDB8) else Color(0xFFFFE9A8),
            fontSize = if (comingSoon) 13.sp else if (compact) 18.sp else 10.5.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            softWrap = false,
            letterSpacing = if (comingSoon) 0.8.sp else 0.sp,
        )
    }
}

/** v14 주인공 버튼: 쫀득한 3D 에메랄드 유리 + 금빛 테두리 `PLAY · STAGE N` + 양끝 꽃·잎사귀 장식. */
@Composable
private fun HubPlayButton(nextStage: Int, onClick: () -> Unit) {
    val goldRim = remember { Brush.verticalGradient(listOf(Color(0xFFFFF3C2), Color(0xFFE7BC62), Color(0xFF9E6E24))) }
    val emeraldBody = remember { Brush.verticalGradient(listOf(Color(0xFF9BEFB9), Color(0xFF49BC91), Color(0xFF1E8A6E), Color(0xFF0F5E4E))) }
    val leafBrush = remember { Brush.linearGradient(listOf(Color(0xFFD9F5B8), Color(0xFF6FBF7A))) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .height(78.dp)
            .semantics { contentDescription = "플레이 · 스테이지 $nextStage" }
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val r = h / 2f
            // 아래 드롭 섀도
            drawRoundRect(
                color = Color(0x66081F17),
                topLeft = Offset(0f, 5.dp.toPx()),
                size = Size(w, h),
                cornerRadius = CornerRadius(r),
            )
            // 금빛 테두리
            drawRoundRect(
                brush = goldRim,
                topLeft = Offset.Zero,
                size = Size(w, h),
                cornerRadius = CornerRadius(r),
            )
            // 에메랄드 유리 몸통
            val inset = 5.dp.toPx()
            val bodyTop = inset
            val bodyH = h - inset * 2f
            drawRoundRect(
                brush = emeraldBody,
                topLeft = Offset(inset, bodyTop),
                size = Size(w - inset * 2f, bodyH),
                cornerRadius = CornerRadius(bodyH / 2f),
            )
            // 위쪽 유리 광택
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.04f)),
                    startY = bodyTop + 3.dp.toPx(),
                    endY = bodyTop + bodyH * 0.48f,
                ),
                topLeft = Offset(inset * 2.2f, bodyTop + 3.dp.toPx()),
                size = Size(w - inset * 4.4f, bodyH * 0.42f),
                cornerRadius = CornerRadius(bodyH * 0.21f),
            )
            // 아래쪽 은은한 반사 빛
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color.Transparent, Color(0xFF8FF3C8).copy(alpha = 0.28f)),
                    startY = bodyTop + bodyH * 0.62f,
                    endY = bodyTop + bodyH,
                ),
                topLeft = Offset(inset * 2.2f, bodyTop + 1.dp.toPx()),
                size = Size(w - inset * 4.4f, bodyH - 2.dp.toPx()),
                cornerRadius = CornerRadius(bodyH * 0.48f),
            )

            // ---- 양끝 꽃·잎사귀 장식 포인트 (v2.2_p3 감성) ----
            for (side in intArrayOf(0, 1)) {
                val dir = if (side == 0) 1f else -1f
                val baseX = if (side == 0) inset + h * 0.52f else w - inset - h * 0.52f
                val cy = h * 0.5f
                // 잎 두 장 (위·아래로 벌어지게)
                for (k in 0..1) {
                    val lx = baseX + dir * (2.dp.toPx() + k * 7.dp.toPx())
                    val ly = cy + (if (k == 0) 9.dp.toPx() else -9.dp.toPx())
                    rotate(degrees = if (side == 0) (-22f + k * 44f) else (202f - k * 44f), pivot = Offset(lx, ly)) {
                        drawOval(
                            brush = leafBrush,
                            topLeft = Offset(lx - 15.dp.toPx(), ly - 6.5.dp.toPx()),
                            size = Size(30.dp.toPx(), 13.dp.toPx()),
                        )
                        drawLine(
                            color = Color(0xFF2F7A4E).copy(alpha = 0.50f),
                            start = Offset(lx - 11.dp.toPx(), ly),
                            end = Offset(lx + 11.dp.toPx(), ly),
                            strokeWidth = 1.1.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }
                // 분홍 꽃 한 송이 + 연크림 꽃 한 송이
                val flowerY = cy + if (side == 0) -17.dp.toPx() else 17.dp.toPx()
                drawLobbyFlower(Offset(baseX - dir * 3.dp.toPx(), flowerY), 7.5.dp.toPx(), Color(0xFFFFD3DF), Color(0xFFFFE08A))
                val miniY = cy + if (side == 0) 15.dp.toPx() else -15.dp.toPx()
                drawLobbyFlower(Offset(baseX + dir * 22.dp.toPx(), miniY), 5.dp.toPx(), Color(0xFFFFF1C8), Color(0xFFFFD772))
            }
            // 윗가운데 작은 잎 싹 (p3 의 PLAY 위 잎 포인트)
            for (k in -1..1 step 2) {
                val lx = w * 0.5f + k * 5.5.dp.toPx()
                val ly = 7.dp.toPx()
                rotate(degrees = k * 38f, pivot = Offset(lx, ly)) {
                    drawOval(
                        brush = leafBrush,
                        topLeft = Offset(lx - 10.dp.toPx(), ly - 4.5.dp.toPx()),
                        size = Size(20.dp.toPx(), 9.dp.toPx()),
                    )
                }
            }
            // 작은 반짝임 두 점
            drawPath(starPath(Offset(w * 0.20f, h * 0.30f), 3.4.dp.toPx(), 1.3.dp.toPx(), points = 4, rotationDeg = 0f), Color.White.copy(alpha = 0.85f))
            drawPath(starPath(Offset(w * 0.80f, h * 0.72f), 2.8.dp.toPx(), 1.1.dp.toPx(), points = 4, rotationDeg = 0f), Color(0xFFFFF3C2).copy(alpha = 0.85f))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "PLAY",
                color = Color(0xFFFFFDF2),
                fontSize = 29.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 4.sp,
                maxLines = 1,
                style = TextStyle(
                    shadow = Shadow(color = Color(0x80043A2A), offset = Offset(0f, 2.5f), blurRadius = 5f),
                ),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.width(24.dp).height(2.dp)) {
                    drawLine(Color(0xCCFFF0B8), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
                }
                Text(
                    text = " ${hubPlayStageText(nextStage)} ",
                    color = Color(0xFFFFF3C4),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                    maxLines = 1,
                    style = TextStyle(
                        shadow = Shadow(color = Color(0x80043A2A), offset = Offset(0f, 1.5f), blurRadius = 3f),
                    ),
                )
                Canvas(Modifier.width(24.dp).height(2.dp)) {
                    drawLine(Color(0xCCFFF0B8), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
                }
            }
        }
    }
}

/** PLAY 버튼·장식에 쓰는 작은 5장 꽃잎 꽃 한 송이. */
private fun DrawScope.drawLobbyFlower(center: Offset, radius: Float, petal: Color, core: Color) {
    for (k in 0 until 5) {
        val deg = k * 72f - 90f
        rotate(degrees = deg, pivot = center) {
            drawOval(
                color = petal,
                topLeft = Offset(center.x - radius * 0.42f, center.y - radius * 1.55f),
                size = Size(radius * 0.84f, radius * 1.15f),
            )
        }
    }
    drawCircle(color = core, radius = radius * 0.42f, center = center)
}

/** 보조 원형 아이콘 버튼 — 딥그린 유리 원형 + 금빛 테두리 + 짧은 딥그린 이름표. */
@Composable
private fun HubRoundButton(
    icon: IconKind,
    label: String,
    onClick: () -> Unit,
    badge: String? = null,
    showDot: Boolean = false,
    contentDescription: String = label,
) {
    val labelFill = remember { Brush.horizontalGradient(listOf(LobbyDeepGreenTop, LobbyDeepGreenBottom)) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            GlassIconButton(
                icon = icon,
                size = 58.dp,
                circle = true,
                deepGlass = true,
                highlighted = true,
                contentDescription = contentDescription,
                onClick = onClick,
            )
            if (showDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 3.dp, end = 3.dp)
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE8504A))
                        .border(1.5.dp, Color.White, CircleShape),
                )
            }
            if (badge != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF2B4E36))
                        .border(1.dp, Sunlit.BrassHi, RoundedCornerShape(50))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(badge, color = Color(0xFFFFF3C4), fontSize = 9.sp, fontWeight = FontWeight.Black, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(labelFill)
                .border(1.dp, LobbyGold.copy(alpha = 0.80f), RoundedCornerShape(50))
                .padding(horizontal = 11.dp, vertical = 3.dp),
        ) {
            Text(label, color = LobbyCreamText, fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
        }
    }
}

/**
 * 스테이지 1~30 목록 시트 — 허브의 `🗺 스테이지` 버튼으로 열린다.
 * 기존 2열 스테이지 그리드를 그대로 쓰되, 카드 문구는 아이콘·숫자 배지로 줄였다.
 */
@Composable
private fun StageListSheet(
    stages: List<StageConfig>,
    stars: List<Int>,
    best: List<Int>,
    unlocked: List<Boolean>,
    droplets: Int,
    seeds: Int,
    scissors: Int,
    refreshes: Int,
    unlockAll: Boolean,
    versionName: String,
    onBuyScissors: () -> Unit,
    onBuyRefresh: () -> Unit,
    onToggleUnlockAll: () -> Unit,
    onPick: (Int) -> Unit,
    onClose: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        // 바깥 터치로 닫기
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Sunlit.Scrim.copy(alpha = 0.58f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onClose() },
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .background(
                    Brush.verticalGradient(listOf(Color(0xFCFFFCF2), Color(0xFFEAF4EC))),
                )
                .border(
                    width = 2.dp,
                    brush = Brush.verticalGradient(listOf(Sunlit.BrassHi, Sunlit.Brass, Sunlit.BrassDeep)),
                    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
                )
                .padding(horizontal = 12.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(44.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Sunlit.Brass.copy(alpha = 0.55f)),
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text("🗺", fontSize = 18.sp)
                Text("스테이지", color = Sunlit.Ink, fontSize = 19.sp, fontWeight = FontWeight.Black, maxLines = 1)
                Spacer(Modifier.weight(1f))
                SheetBoosterChip(
                    glyph = "✂️",
                    count = scissors,
                    accent = Color(0xFF1D6E92),
                    canBuy = Boosters.canRecharge(scissors) && droplets >= Boosters.DROPLET_COST,
                    onBuy = onBuyScissors,
                )
                SheetBoosterChip(
                    glyph = "🔄",
                    count = refreshes,
                    accent = Sunlit.Emerald,
                    canBuy = Boosters.canRecharge(refreshes) && droplets >= Boosters.DROPLET_COST,
                    onBuy = onBuyRefresh,
                )
                GlassIconButton(
                    icon = IconKind.CLOSE,
                    size = 32.dp,
                    contentDescription = "닫기",
                    onClick = onClose,
                )
            }
            Spacer(Modifier.height(8.dp))

            val exposedStages = remember(stages) { stages.filter { VerticalSlice.isStageExposed(it.stage) } }
            val comingSoonCount = remember(stages) { VerticalSlice.comingSoonStageCount(stages) }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 6.dp),
            ) {
                itemsIndexed(exposedStages) { _, cfg ->
                    val idx = stages.indexOfFirst { it.stage == cfg.stage }
                    StageCard(
                        cfg = cfg,
                        stars = stars.getOrElse(idx) { 0 },
                        best = best.getOrElse(idx) { 0 },
                        unlocked = unlocked.getOrElse(idx) { false },
                        onClick = { onPick(idx) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    // R2: 1차 범위 밖(스테이지 11~30 · 가을·달빛·겨울 온실)은 데이터 보존 + COMING SOON 배너
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .creamPanel(
                                corner = 16.dp,
                                accent = Sunlit.Brass,
                                accentAlpha = 0.55f,
                                elevation = 2.dp,
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = VerticalSlice.COMING_SOON_LABEL,
                            color = Sunlit.Ink,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.0.sp,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF2B4E36))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                        Text(
                            text = "가을·달빛·겨울 온실 · 스테이지 11~${stages.size} ($comingSoonCount)",
                            color = Sunlit.InkSoft,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text("🔒", fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconBadge(glyph = "💧", text = "$droplets", accent = Sunlit.DropletDeep)
                Spacer(Modifier.width(5.dp))
                IconBadge(glyph = "🌱", text = "$seeds", accent = Sunlit.EmeraldBright)
                Spacer(Modifier.weight(1f))
                GlassTextButton(
                    text = if (unlockAll) "전체 열기 끄기" else "모두 열기",
                    color = if (unlockAll) Sunlit.Warning else Sunlit.Emerald,
                    onClick = onToggleUnlockAll,
                )
            }
            Text(
                text = "$versionName 빌드 · 기록은 이 기기에 저장",
                color = Sunlit.InkSoft.copy(alpha = 0.82f),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 2.dp),
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

/** 시트 헤더의 부스터 칩 — `✂️ 1` + 물방울 충전(`💧10`). 보유 0/가득이면 흐리게. */
@Composable
private fun SheetBoosterChip(
    glyph: String,
    count: Int,
    accent: Color,
    canBuy: Boolean,
    onBuy: () -> Unit,
) {
    val full = count >= Boosters.MAX_STOCK
    Row(
        modifier = Modifier
            .creamChip(
                corner = 50.dp,
                accent = accent,
                top = Sunlit.CardTop,
                bottom = Sunlit.CardPale,
                accentAlpha = if (count > 0) 0.80f else 0.40f,
            )
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(glyph, fontSize = 12.sp, maxLines = 1)
        Text(
            text = boosterBadgeText(count),
            color = if (count > 0) accent else Sunlit.InkSoft.copy(alpha = 0.70f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (canBuy) Sunlit.EmeraldPale else Color(0xFFE6EEE8))
                .border(1.dp, accent.copy(alpha = if (canBuy) 0.70f else 0.25f), RoundedCornerShape(50))
                .semantics {
                    contentDescription = if (full) "부스터 가득" else "물방울 ${Boosters.DROPLET_COST}개로 충전"
                }
                .clickable(enabled = canBuy) { onBuy() }
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(
                text = if (full) "MAX" else "💧${Boosters.DROPLET_COST}",
                color = if (canBuy) accent else accent.copy(alpha = 0.55f),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
        }
    }
}

/** 시트 안 스테이지 카드 — 번호·이름·별 + 아이콘 목표 배지 한 줄(문구 최소화). */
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
            .height(78.dp)
            .creamPanel(
                corner = 15.dp,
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
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(25.dp)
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
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = cfg.title,
                    color = if (unlocked) Sunlit.Ink else Sunlit.InkSoft.copy(alpha = 0.60f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (unlocked) {
                    StarRating(stars = stars, starSize = 9.dp, spacing = 1.5.dp)
                } else {
                    Text("🔒", fontSize = 11.sp)
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (!unlocked) {
                    Text("🔒", fontSize = 11.sp)
                    Text("이전 스테이지 클리어 후", color = Sunlit.InkSoft.copy(alpha = 0.70f), fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else {
                    for (g in stageGoalBadges(cfg)) {
                        Text(g, color = Sunlit.InkSoft, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    for (e in stageGimmickEmojis(cfg)) {
                        Text(e, fontSize = 10.5.sp, maxLines = 1)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (best > 0) {
                    Text(
                        text = "💎 ${formatScore(best)}",
                        color = Sunlit.InkSoft.copy(alpha = 0.90f),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
