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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.glassterra.app.audio.BgmPlayer
import com.glassterra.app.audio.BgmTrack
import com.glassterra.app.audio.Haptics
import com.glassterra.app.audio.SfxPlayer
import com.glassterra.app.game.FrameClock
import com.glassterra.app.game.GameSession
import com.glassterra.app.ui.CodexScreen
import com.glassterra.app.ui.GT
import com.glassterra.app.ui.GameScreen
import com.glassterra.app.ui.GreenhouseBackground
import com.glassterra.app.ui.GreenhouseScreen
import com.glassterra.app.ui.HomeScreen
import com.glassterra.app.ui.HomeTab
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
    SideEffect {
        sfx.enabled = sfxOn
        haptics.enabled = hapticsOn
        bgm.enabled = bgmOn
    }

    var tab by remember { mutableStateOf(HomeTab.PUZZLE) }
    var playing by remember { mutableStateOf(false) }

    // 화면에 맞는 BGM: 퍼즐 중에는 퍼즐 음악, 홈(온실·도감·스테이지 선택)에는 온실 음악.
    LaunchedEffect(playing, bgmOn) {
        bgm.enabled = bgmOn
        if (bgmOn) bgm.play(if (playing) BgmTrack.PUZZLE else BgmTrack.GREENHOUSE)
    }

    BackHandler(enabled = playing) { playing = false }
    BackHandler(enabled = !playing && tab != HomeTab.PUZZLE) { tab = HomeTab.PUZZLE }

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
                        )
                    }
                }
            }
        }
    }
}
