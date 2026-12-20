package com.glassterra.app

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
import com.glassterra.app.audio.BgmPlayer
import com.glassterra.app.audio.BgmTrack
import com.glassterra.app.audio.Haptics
import com.glassterra.app.audio.Sfx
import com.glassterra.app.audio.SfxPlayer
import com.glassterra.app.game.FrameClock
import com.glassterra.app.game.GameSession
import com.glassterra.app.meta.AchievementDef
import com.glassterra.app.ui.AchievementToast
import com.glassterra.app.ui.AchievementsSheet
import com.glassterra.app.ui.CodexScreen
import com.glassterra.app.ui.GT
import com.glassterra.app.ui.GameScreen
import com.glassterra.app.ui.GreenhouseBackground
import com.glassterra.app.ui.GreenhouseScreen
import com.glassterra.app.ui.HomeScreen
import com.glassterra.app.ui.HomeTab
import com.glassterra.app.ui.SettingsSheet
import com.glassterra.app.ui.StageSelectScreen

/**
 * 앱 루트: [퍼즐 / 햇살 온실 / 도감] 탭 + 플레이 화면 전환, 프레임 시계, 사운드·햅틱 토글,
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

    var tab by remember { mutableStateOf(HomeTab.PUZZLE) }
    var playing by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showAchievements by remember { mutableStateOf(false) }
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

    // 화면에 맞는 BGM: 퍼즐 중에는 퍼즐 음악, 홈(온실·도감·스테이지 선택)에는 온실 음악.
    LaunchedEffect(playing, bgmOn) {
        bgm.enabled = bgmOn
        bgm.volumeScale = bgmVolume
        if (bgmOn) bgm.play(if (playing) BgmTrack.PUZZLE else BgmTrack.GREENHOUSE)
    }

    BackHandler(enabled = showSettings) { showSettings = false }
    BackHandler(enabled = !showSettings && showAchievements) { showAchievements = false }
    BackHandler(enabled = playing && !showSettings && !showAchievements) { playing = false }
    BackHandler(enabled = !playing && !showSettings && !showAchievements && tab != HomeTab.PUZZLE) { tab = HomeTab.PUZZLE }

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
                            onStartStage = { index ->
                                session.startStage(index)
                                playing = true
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
                        )
                    }
                }
            }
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
