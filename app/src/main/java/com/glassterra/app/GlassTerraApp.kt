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
import com.glassterra.app.audio.Haptics
import com.glassterra.app.audio.SfxPlayer
import com.glassterra.app.game.FrameClock
import com.glassterra.app.game.GameSession
import com.glassterra.app.ui.GT
import com.glassterra.app.ui.GameScreen
import com.glassterra.app.ui.GreenhouseBackground
import com.glassterra.app.ui.StageSelectScreen

/**
 * 앱 루트: 스테이지 선택 ↔ 플레이 화면 전환, 프레임 시계, 사운드·햅틱 토글.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlassTerraApp() {
    val context = LocalContext.current
    val store = remember { ProgressStore(context) }
    val sfx = remember { SfxPlayer(context) }
    val haptics = remember { Haptics(context) }
    val clock = remember { FrameClock() }
    val session = remember { GameSession(store, sfx, haptics).also { it.clock = clock } }

    DisposableEffect(Unit) {
        onDispose { sfx.release() }
    }

    // 앰비언트·팝업·흔들림용 단조 시계 (매 프레임 갱신)
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { clock.nowMs = it / 1_000_000L }
        }
    }

    var sfxOn by remember { mutableStateOf(store.sfxEnabled) }
    var hapticsOn by remember { mutableStateOf(store.hapticsEnabled) }
    SideEffect {
        sfx.enabled = sfxOn
        haptics.enabled = hapticsOn
    }

    var playing by remember { mutableStateOf(false) }
    BackHandler(enabled = playing) { playing = false }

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
                    hapticsOn = hapticsOn,
                    onToggleSfx = {
                        val next = !sfxOn
                        sfxOn = next
                        store.sfxEnabled = next
                    },
                    onToggleHaptics = {
                        val next = !hapticsOn
                        hapticsOn = next
                        store.hapticsEnabled = next
                    },
                    onExit = { playing = false },
                )
            } else {
                StageSelectScreen(
                    store = store,
                    sfx = sfx,
                    onStartStage = { index ->
                        session.startStage(index)
                        playing = true
                    },
                )
            }
        }
    }
}
