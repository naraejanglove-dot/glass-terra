package com.glassterra.app.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.glassterra.core.BoosterKind
import com.glassterra.core.DailyChallenge
import com.glassterra.core.StageCatalog
import com.glassterra.core.StageConfig
import java.time.LocalDate

/**
 * v13 첫 화면 — v2.2 「메인 온실 허브」.
 *
 * 글자 위주의 스테이지 리스트를 걷어내고, 햇살 유리 온실 풀 일러스트 배경 위에
 *   - 상단 미니멀 HUD (`💧 25` · `⭐ 12/90` + 아이콘 버튼 `?` `🔊` `⚙` `🏆`)
 *   - `GLASS TERRA` 로고 + 중앙 유리 돔 테라리움(좌우 화살표로 햇살·가을·달빛·겨울 챕터 전환)
 *   - 하단 큰 에메랄드·금빛 `PLAY · STAGE N` 버튼
 *   - 보조 원형 버튼 `📅 일일 도전` · `🗺 스테이지`(1~30 목록 시트)
 * 만 남긴 스토어 게임 로비다.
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
    val next = remember(version) { store.nextStageToPlay() }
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

    // 허브 중앙 챕터 — 시작할 때는 이어서 플레이할 스테이지의 챕터를 보여 준다.
    var chapter by remember { mutableStateOf(hubChapterOfStage(next)) }
    var showStages by remember { mutableStateOf(false) }

    BackHandler(enabled = showStages) { showStages = false }

    val starOf: (Int) -> Int = { stage -> stars.getOrElse(stage - 1) { 0 } }
    val chapterUnlocked = ghUnlocked[chapter.greenhouseId] == true

    Box(Modifier.fillMaxSize()) {
        // ---- 풀 블리드 햇살 유리 온실 로비 일러스트 ----
        Image(
            painter = painterResource(lobbyBackgroundRes()),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        // 위(로고·HUD)와 아래(PLAY·보조 버튼)에만 아주 옅은 그늘을 깔아 글자 가독성을 돕는다.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x40FFF9E4),
                        0.22f to Color.Transparent,
                        0.62f to Color.Transparent,
                        1f to Color(0x66123024),
                    ),
                ),
        )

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
            HubLogo()

            // ---- 중앙: 챕터 유리 돔 테라리움 (좌우 화살표로 전환) ----
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val domeH = (maxHeight * 0.66f).coerceIn(150.dp, 320.dp)
                val domeW = domeH * 0.75f
                val bob by rememberInfiniteTransition(label = "dome-bob").animateFloat(
                    initialValue = -4f,
                    targetValue = 4f,
                    animationSpec = infiniteRepeatable(tween(2600), RepeatMode.Reverse),
                    label = "dome-bob-f",
                )
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    // 챕터 이름 리본
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(listOf(Color(0xE6FFFDF4), Color(0xE6E8F5E9))))
                            .border(1.dp, Sunlit.Brass.copy(alpha = 0.80f), RoundedCornerShape(50))
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = chapter.labelEn,
                            color = Sunlit.Ink,
                            fontFamily = FontFamily.Serif,
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.height(4.dp))

                    Box(contentAlignment = Alignment.Center) {
                        // 돔 뒤 따뜻한 크림빛 아우라
                        Canvas(Modifier.size(domeW * 1.24f, domeH * 1.04f)) {
                            drawOval(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xCCFFF8DC), Color(0x66FFF2C4), Color.Transparent),
                                    center = Offset(size.width * 0.5f, size.height * 0.52f),
                                    radius = size.width * 0.52f,
                                ),
                                topLeft = Offset.Zero,
                                size = size,
                            )
                        }
                        Image(
                            painter = painterResource(hubDomeRes(chapter)),
                            contentDescription = "${chapter.labelKo} 온실 유리 돔",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(domeW, domeH)
                                .graphicsLayer {
                                    alpha = if (chapterUnlocked) 1f else 0.58f
                                    translationY = bob * density
                                },
                        )
                        if (!chapterUnlocked) {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xD9193C34))
                                    .border(2.dp, Sunlit.Brass, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("🔒", fontSize = 28.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))

                    // 진행 배지: ⭐ 12/30 또는 🔒
                    val badgeText = hubChapterBadgeText(chapter, starOf, chapterUnlocked)
                    if (chapterUnlocked) {
                        IconBadge(
                            glyph = "⭐",
                            text = badgeText.removePrefix("⭐ "),
                            accent = Sunlit.Brass,
                            done = hubChapterStars(chapter, starOf) > 0,
                            contentDescription = "${chapter.labelKo} 온실 별 ${hubChapterStars(chapter, starOf)}/${hubChapterMaxStars(chapter)}",
                        )
                    } else {
                        IconBadge(
                            glyph = "🔒",
                            text = "잠김",
                            accent = Sunlit.BrassDeep,
                            contentDescription = "${chapter.labelKo} 온실 잠김",
                        )
                    }
                    Spacer(Modifier.height(5.dp))

                    // 챕터 점 4개
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        for (c in HubChapter.entries) {
                            val sel = c == chapter
                            Box(
                                Modifier
                                    .size(if (sel) 9.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (sel) Sunlit.Brass else Color(0xCCFFFFFF))
                                    .border(1.dp, Sunlit.Brass.copy(alpha = 0.7f), CircleShape),
                            )
                        }
                    }
                }

                // 좌우 챕터 전환 화살표
                Box(Modifier.align(Alignment.CenterStart)) {
                    GlassIconButton(
                        icon = IconKind.BACK,
                        size = 42.dp,
                        contentDescription = "이전 온실 챕터",
                        onClick = {
                            sfx.play(Sfx.SELECT, volume = 0.7f)
                            chapter = hubChapterStep(chapter, -1)
                        },
                    )
                }
                Box(Modifier.align(Alignment.CenterEnd)) {
                    GlassIconButton(
                        icon = IconKind.ARROW_RIGHT,
                        size = 42.dp,
                        contentDescription = "다음 온실 챕터",
                        onClick = {
                            sfx.play(Sfx.SELECT, volume = 0.7f)
                            chapter = hubChapterStep(chapter, +1)
                        },
                    )
                }
            }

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
                    contentDescription = "스테이지 1~$count 목록",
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

/** v13 표시용 버전 문구(시트 하단). */
private const val VERSION_NAME = "v1.0.0-rc2"

/** 상단 미니멀 HUD: `💧 25` · `⭐ 12/90` + 아이콘 버튼 `?` `🔊` `⚙` `🏆` (글자 없음). */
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
            accent = Sunlit.DropletDeep,
            contentDescription = "물방울 $droplets",
        )
        IconBadge(
            glyph = "⭐",
            text = starText,
            accent = Sunlit.Brass,
            contentDescription = "별 $starText",
        )
        Spacer(Modifier.weight(1f))
        GlassIconButton(
            icon = IconKind.HELP,
            size = 32.dp,
            contentDescription = "게임 설명",
            onClick = onOpenHelp,
        )
        GlassIconButton(
            icon = if (sfxOn) IconKind.SOUND_ON else IconKind.SOUND_OFF,
            size = 32.dp,
            highlighted = sfxOn,
            contentDescription = if (sfxOn) "효과음 끄기" else "효과음 켜기",
            onClick = onToggleSfx,
        )
        if (onOpenSettings != null) {
            GlassIconButton(
                icon = IconKind.SETTINGS,
                size = 32.dp,
                contentDescription = "설정",
                onClick = onOpenSettings,
            )
        }
        GlassIconButton(
            icon = IconKind.TROPHY,
            size = 32.dp,
            contentDescription = "업적",
            onClick = onOpenAchievements,
        )
    }
}

/** `GLASS TERRA` 세리프 이탤릭 로고 — 크림빛 아우라 + 금빛 잎 장식. */
@Composable
private fun HubLogo() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 0.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            // 로고 뒤 은은한 크림빛 아우라 (밝은 천창 위에서도 로고가 또렷하게)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xE6FFFDF2), Color(0x80FFFDF2), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.52f),
                    radius = size.width * 0.46f,
                ),
                topLeft = Offset(size.width * 0.06f, -size.height * 0.55f),
                size = Size(size.width * 0.88f, size.height * 2.1f),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LogoLeaf(Modifier.size(22.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "GLASS TERRA",
                    color = Color(0xFF1B5A45),
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.Black,
                    fontSize = 29.sp,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                    softWrap = false,
                    style = TextStyle(
                        shadow = Shadow(color = Color(0x99FFFDF0), offset = Offset(0f, 1.5f), blurRadius = 6f),
                    ),
                )
                Spacer(Modifier.width(5.dp))
                LogoLeaf(Modifier.size(22.dp).graphicsLayer { scaleX = -1f })
            }
            Canvas(Modifier.width(200.dp).height(10.dp)) {
                val w = size.width
                val y = size.height * 0.5f
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, Sunlit.Brass, Color(0xFFF3DC94), Sunlit.Brass, Color.Transparent),
                    ),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawPath(
                    starPath(Offset(w * 0.5f, y), 4.5.dp.toPx(), 1.8.dp.toPx(), points = 4, rotationDeg = 0f),
                    Color(0xFFD9B25C),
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

/** v13 주인공 버튼: 쫀득한 3D 에메랄드 유리 + 금빛 테두리 `PLAY · STAGE N`. */
@Composable
private fun HubPlayButton(nextStage: Int, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .height(84.dp)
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
                brush = Brush.verticalGradient(
                    listOf(Color(0xFFFFF3C2), Color(0xFFE7BC62), Color(0xFF9E6E24)),
                    startY = 0f,
                    endY = h,
                ),
                topLeft = Offset.Zero,
                size = Size(w, h),
                cornerRadius = CornerRadius(r),
            )
            // 에메랄드 유리 몸통
            val inset = 5.dp.toPx()
            val bodyTop = inset
            val bodyH = h - inset * 2f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF9BEFB9), Color(0xFF49BC91), Color(0xFF1E8A6E), Color(0xFF0F5E4E)),
                    startY = bodyTop,
                    endY = bodyTop + bodyH,
                ),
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
            // 양끝 작은 잎 장식
            for (side in intArrayOf(0, 1)) {
                val cx = if (side == 0) inset + h * 0.52f else w - inset - h * 0.52f
                val cy = h * 0.5f
                val dir = if (side == 0) 1f else -1f
                drawOval(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFFD9F5B8), Color(0xFF6FBF7A)),
                        start = Offset(cx - 14f * dir, cy),
                        end = Offset(cx + 14f * dir, cy),
                    ),
                    topLeft = Offset(cx - 15.dp.toPx(), cy - 7.dp.toPx()),
                    size = Size(30.dp.toPx(), 14.dp.toPx()),
                )
                drawLine(
                    color = Color(0xFF2F7A4E).copy(alpha = 0.55f),
                    start = Offset(cx - 11.dp.toPx() * dir, cy),
                    end = Offset(cx + 11.dp.toPx() * dir, cy),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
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

/** 보조 원형 아이콘 버튼 — 원형 크림 유리 + 금빛 테두리 + 짧은 이름표. */
@Composable
private fun HubRoundButton(
    icon: IconKind,
    label: String,
    onClick: () -> Unit,
    badge: String? = null,
    showDot: Boolean = false,
    contentDescription: String = label,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            GlassIconButton(
                icon = icon,
                size = 58.dp,
                circle = true,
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
                .background(Color(0xE6FFFDF4))
                .border(1.dp, Sunlit.Brass.copy(alpha = 0.65f), RoundedCornerShape(50))
                .padding(horizontal = 11.dp, vertical = 3.dp),
        ) {
            Text(label, color = Sunlit.Ink, fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false)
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

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 6.dp),
            ) {
                itemsIndexed(stages) { idx, cfg ->
                    StageCard(
                        cfg = cfg,
                        stars = stars.getOrElse(idx) { 0 },
                        best = best.getOrElse(idx) { 0 },
                        unlocked = unlocked.getOrElse(idx) { false },
                        onClick = { onPick(idx) },
                        modifier = Modifier.fillMaxWidth(),
                    )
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
