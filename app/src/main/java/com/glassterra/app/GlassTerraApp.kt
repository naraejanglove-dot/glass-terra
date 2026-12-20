package com.glassterra.app

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.glassterra.app.audio.BgmPlayer
import com.glassterra.app.audio.BgmTrack
import com.glassterra.app.audio.Haptics
import com.glassterra.app.audio.Sfx
import com.glassterra.app.audio.SfxPlayer
import com.glassterra.app.game.FrameClock
import com.glassterra.app.game.GameSession
import com.glassterra.app.meta.AchievementDef
import com.glassterra.app.meta.Garden
import com.glassterra.app.meta.TutorialGuide
import com.glassterra.app.ui.AchievementToast
import com.glassterra.app.ui.AchievementsSheet
import com.glassterra.app.ui.CodexScreen
import com.glassterra.app.ui.GT
import com.glassterra.app.ui.GameScreen
import com.glassterra.app.ui.GreenhouseBackground
import com.glassterra.app.ui.GreenhouseDecoSheet
import com.glassterra.app.ui.GreenhouseScreen
import com.glassterra.app.ui.HomeScreen
import com.glassterra.app.ui.HomeTab
import com.glassterra.app.ui.HowToPlaySheet
import com.glassterra.app.ui.PuzzleBackdrop
import com.glassterra.app.ui.puzzleChapterOf
import com.glassterra.app.ui.SettingsSheet
import com.glassterra.app.ui.StageSelectScreen

/**
 * 앱 루트: [퍼즐 / 온실 / 도감] 탭 + 플레이 화면 전환, 프레임 시계, 사운드·햅틱 토글,
 * 화면에 맞는 앰비언트 BGM 전환.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlassTerraApp() {
    val context = LocalContext.current
    val store = remember { ProgressStore(context) }
    val sfx = remember { SfxPlayer(context) }
    val haptics = remember { Haptics(context) }
    val bgm = remember { BgmPlayer(context).also { BgmPlayer.instance = it } }
    val clock = remember { FrameClock() }
    val session = remember { GameSession(store, sfx, haptics, bgm).also { it.clock = clock } }

    DisposableEffect(Unit) {
        onDispose {
            sfx.release()
            bgm.release()
            if (BgmPlayer.instance === bgm) BgmPlayer.instance = null
        }
    }

    // 앰비언트·팝업·흔들림용 단조 시계 (매 프레임 갱신)
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { clock.nowMs = it / 1_000_000L }
        }
    }

    var sfxOn by remember { mutableStateOf(store.sfxEnabled) }
    var bgmOn by remember { mutableStateOf(store.bgmEnabled) }
    var hapticsOn by remember { mutableStateOf(store.hapticsEnabled) }
    var bgmVolume by remember { mutableStateOf(store.bgmVolume) }
    var sfxVolume by remember { mutableStateOf(store.sfxVolume) }
    SideEffect {
        sfx.enabled = sfxOn
        sfx.volumeScale = sfxVolume
        haptics.enabled = hapticsOn
        bgm.enabled = bgmOn
        bgm.volumeScale = bgmVolume
    }

    val storeVersion = store.version
    var tab by remember { mutableStateOf(HomeTab.PUZZLE) }
    var playing by remember { mutableStateOf(false) }
    // v12: 홈 화면(스테이지 선택·온실·도감)은 밝은 햇살 온실 배경이라 상태줄·내비바 아이콘을 어둡게,
    // 퍼즐 플레이 화면은 어두운 온실 배경이라 밝게 전환한다.
    val view = LocalView.current
    val window = (view.context as? Activity)?.window
    SideEffect {
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !playing
            controller.isAppearanceLightNavigationBars = !playing
        }
    }
    var showSettings by remember { mutableStateOf(false) }
    var showAchievements by remember { mutableStateOf(false) }
    // v0.8.0-guide: 게임 설명 시트 (상단 `?` 버튼 · 첫 실행 스테이지 1 진입 시 1회 자동)
    var showHowTo by remember { mutableStateOf(false) }
    // Phase 7(v2.10): 선택한 온실(온실별 BGM 전환) · 온실 꾸미기 시트 · 장식 반짝임
    var greenhouseId by remember { mutableStateOf(Garden.GREENHOUSE_SUNLIT) }
    var showDeco by remember { mutableStateOf(false) }
    var decoFlashSlot by remember { mutableStateOf<String?>(null) }
    var decoFlashAt by remember { mutableLongStateOf(0L) }
    var achievementToast by remember { mutableStateOf<List<AchievementDef>>(emptyList()) }
    var achievementToastUntil by remember { mutableLongStateOf(0L) }

    // 게임 밖(온실·도감)에서 달성한 업적을 작은 토스트로 알려 준다.
    // (게임 결과에서 달성한 업적은 GameSession 이 먼저 꺼내 결과 팝업에 보여 준다.)
    LaunchedEffect(store.version) {
        val newly = store.drainPendingAchievements()
        if (newly.isNotEmpty()) {
            achievementToast = newly
            achievementToastUntil = clock.nowMs + 2800L
        }
    }

    // v2.10 §7 화면에 맞는 BGM 4곡 (Phase 7):
    //  - 퍼즐 플레이(스테이지·일일 도전): PUZZLE
    //  - 가을 온실: AUTUMN · 달빛/겨울 온실: MOONLIT
    //  - 메뉴·스테이지 선택·햇살 온실·도감: GREENHOUSE (맑은 유리 정원 앰비언트)
    val bgmTrack: BgmTrack = when {
        playing -> BgmTrack.PUZZLE
        tab == HomeTab.GREENHOUSE && greenhouseId == Garden.GREENHOUSE_AUTUMN -> BgmTrack.AUTUMN
        tab == HomeTab.GREENHOUSE && (greenhouseId == Garden.GREENHOUSE_MOONLIT || greenhouseId == Garden.GREENHOUSE_WINTER) -> BgmTrack.MOONLIT
        else -> BgmTrack.GREENHOUSE
    }
    LaunchedEffect(bgmTrack, bgmOn) {
        bgm.enabled = bgmOn
        bgm.volumeScale = bgmVolume
        if (bgmOn) bgm.play(bgmTrack)
    }

    BackHandler(enabled = showHowTo) { showHowTo = false }
    BackHandler(enabled = !showHowTo && showDeco) { showDeco = false }
    BackHandler(enabled = !showHowTo && !showDeco && showSettings) { showSettings = false }
    BackHandler(enabled = !showHowTo && !showDeco && !showSettings && showAchievements) { showAchievements = false }
    BackHandler(enabled = !showHowTo && !showDeco && !showSettings && !showAchievements && playing) { playing = false }
    BackHandler(enabled = !showHowTo && !showDeco && !playing && !showSettings && !showAchievements && tab != HomeTab.PUZZLE) { tab = HomeTab.PUZZLE }

    val openHowTo = { showHowTo = true }

    val toggleSfx = {
        val next = !sfxOn
        sfxOn = next
        store.sfxEnabled = next
    }
    val toggleBgm = {
        val next = !bgmOn
        bgmOn = next
        store.bgmEnabled = next
    }
    val toggleHaptics = {
        val next = !hapticsOn
        hapticsOn = next
        store.hapticsEnabled = next
    }
    val openSettings = {
        showAchievements = false
        showSettings = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GT.BgBottom),
    ) {
        GreenhouseBackground(clock = clock, modifier = Modifier.fillMaxSize())
        // v11: 퍼즐 화면에서는 스테이지 챕터(햇살·가을·달빛·겨울, 일일 도전은 날짜 테마)의 온실 배경을
        // 딥 틴트·빛줄기·부유 빛가루와 함께 깔아 준다(상태 표시줄까지 덮도록 루트에서 전체 화면으로).
        if (playing) {
            val cfg = session.config
            if (cfg != null) {
                PuzzleBackdrop(
                    chapter = puzzleChapterOf(cfg),
                    clock = clock,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            if (playing) {
                GameScreen(
                    session = session,
                    clock = clock,
                    sfxOn = sfxOn,
                    bgmOn = bgmOn,
                    hapticsOn = hapticsOn,
                    onToggleSfx = toggleSfx,
                    onToggleBgm = toggleBgm,
                    onToggleHaptics = toggleHaptics,
                    onExit = { playing = false },
                    onOpenHelp = openHowTo,
                    // v11: 클리어 팝업의 "온실 가기" — 그 스테이지 챕터의 온실 탭으로 자연스럽게 이어진다.
                    onOpenGreenhouse = {
                        val cfg = session.config
                        if (cfg != null) greenhouseId = puzzleChapterOf(cfg).greenhouseId
                        playing = false
                        tab = HomeTab.GREENHOUSE
                    },
                )
            } else {
                HomeScreen(tab = tab, onTabChange = { tab = it }) {
                    when (tab) {
                        HomeTab.PUZZLE -> StageSelectScreen(
                            store = store,
                            sfx = sfx,
                            bgmOn = bgmOn,
                            sfxOn = sfxOn,
                            hapticsOn = hapticsOn,
                            onToggleBgm = toggleBgm,
                            onToggleSfx = toggleSfx,
                            onToggleHaptics = toggleHaptics,
                            onOpenSettings = openSettings,
                            onOpenAchievements = {
                                showSettings = false
                                showAchievements = true
                            },
                            onOpenHelp = openHowTo,
                            onStartStage = { index ->
                                session.startStage(index)
                                playing = true
                                // 첫 실행에서 스테이지 1에 처음 들어갈 때만 게임 설명을 자동으로 한 번 띄운다.
                                if (TutorialGuide.shouldAutoShow(stageIndex = index, daily = false, tutorialSeen = store.tutorialSeen)) {
                                    store.tutorialSeen = true
                                    showHowTo = true
                                }
                            },
                            onStartDaily = { date ->
                                session.startDaily(date)
                                playing = true
                            },
                        )

                        HomeTab.GREENHOUSE -> GreenhouseScreen(
                            store = store,
                            sfx = sfx,
                            haptics = haptics,
                            clock = clock,
                            bgmOn = bgmOn,
                            sfxOn = sfxOn,
                            hapticsOn = hapticsOn,
                            onToggleBgm = toggleBgm,
                            onToggleSfx = toggleSfx,
                            onToggleHaptics = toggleHaptics,
                            onOpenSettings = openSettings,
                            onOpenHelp = openHowTo,
                            selectedGhId = greenhouseId,
                            onSelectGreenhouse = { greenhouseId = it },
                            decoSheetOpen = showDeco,
                            decoFlashSlot = decoFlashSlot,
                            decoFlashAt = decoFlashAt,
                            onOpenDeco = { showDeco = true },
                        )

                        HomeTab.CODEX -> CodexScreen(
                            store = store,
                            sfx = sfx,
                            clock = clock,
                            bgmOn = bgmOn,
                            sfxOn = sfxOn,
                            hapticsOn = hapticsOn,
                            onToggleBgm = toggleBgm,
                            onToggleSfx = toggleSfx,
                            onToggleHaptics = toggleHaptics,
                            onOpenSettings = openSettings,
                            onOpenHelp = openHowTo,
                        )
                    }
                }
            }
        }

        // ---- Phase 7 오버레이: 온실 꾸미기 시트 (밝은 유리·정원 감성) ----
        if (showDeco && !playing && tab == HomeTab.GREENHOUSE) {
            val gh = Garden.greenhouse(greenhouseId)
            val step = store.restoreStepOf(greenhouseId)
            // storeVersion 을 읽어 꾸미기 값이 바뀔 때마다 시트가 즉시 다시 그려지게 한다.
            @Suppress("UNUSED_VARIABLE") val v = storeVersion
            val enabledMap = Garden.DECO_SLOTS.associate { it.id to store.decoEnabled(greenhouseId, it.id) }
            val styleMap = Garden.DECO_SLOTS.associate { it.id to store.decoStyleId(greenhouseId, it.id) }
            GreenhouseDecoSheet(
                gh = gh,
                restoreStep = step,
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                enabled = enabledMap,
                styles = styleMap,
                onToggle = { slotId, on ->
                    if (store.setDecoEnabled(greenhouseId, slotId, on)) {
                        decoFlashSlot = slotId
                        decoFlashAt = clock.nowMs
                        if (on) {
                            sfx.play(Sfx.CHIME, volume = 0.82f, rate = 1.06f)
                            haptics.place()
                        } else {
                            sfx.play(Sfx.SELECT, volume = 0.7f)
                        }
                    } else {
                        sfx.play(Sfx.ERROR)
                        haptics.error()
                    }
                },
                onStyle = { slotId, styleId ->
                    store.setDecoStyle(greenhouseId, slotId, styleId)
                    decoFlashSlot = slotId
                    decoFlashAt = clock.nowMs
                    sfx.play(Sfx.CHIME, volume = 0.86f, rate = 1.0f + 0.04f * (Garden.decoSlot(slotId).styles.indexOfFirst { it.id == styleId }.coerceAtLeast(0)))
                    haptics.place()
                },
                onClose = { showDeco = false },
            )
        }

        // ---- Phase 4 오버레이: 설정 시트·업적 시트·업적 토스트 ----
        if (showSettings) {
            SettingsSheet(
                bgmOn = bgmOn,
                sfxOn = sfxOn,
                hapticsOn = hapticsOn,
                bgmVolume = bgmVolume,
                sfxVolume = sfxVolume,
                onToggleBgm = toggleBgm,
                onToggleSfx = toggleSfx,
                onToggleHaptics = toggleHaptics,
                onBgmVolume = { v -> bgmVolume = v; store.bgmVolume = v },
                onSfxVolume = { v -> sfxVolume = v; store.sfxVolume = v },
                onPreviewSfx = { sfx.play(Sfx.CHIME, volume = 0.9f); sfx.play(Sfx.ACHIEVE, volume = 0.55f) },
                onClose = { showSettings = false },
            )
        }
        if (showAchievements) {
            AchievementsSheet(store = store, onClose = { showAchievements = false })
        }
        // ---- v0.8.0-guide 오버레이: 게임 설명 시트 (밝은 유리 카드) ----
        if (showHowTo) {
            HowToPlaySheet(onClose = { showHowTo = false })
        }
        if (achievementToast.isNotEmpty()) {
            AchievementToast(
                list = achievementToast,
                untilMs = achievementToastUntil,
                clock = clock,
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .then(Modifier),
            )
        }
    }
}
