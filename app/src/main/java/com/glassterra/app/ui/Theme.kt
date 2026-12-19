package com.glassterra.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** GLASS TERRA — 깊은 청록 유리 온실 팔레트. */
object GT {
    val BgTop = Color(0xFF062229)
    val BgMid = Color(0xFF062B31)
    val BgLow = Color(0xFF042028)
    val BgBottom = Color(0xFF021015)

    val Glass = Color(0xFF0C2E35)
    val GlassHi = Color(0xFF16464F)
    val GlassDeep = Color(0xFF082329)
    val Line = Color(0xFF3FD6CB)

    val Text = Color(0xFFEAFBF7)
    val TextDim = Color(0xFF9AC9C4)
    val Accent = Color(0xFF6FF5E0)
    val AccentDeep = Color(0xFF1E7F92)
    val Gold = Color(0xFFFFD772)
    val GoldLight = Color(0xFFFFF0B8)
    val Warning = Color(0xFFFF9A8A)
    val Droplet = Color(0xFF7CD8FF)
    val Seed = Color(0xFF9BF29B)
    val Panel = Color(0xF2082127)
    val Scrim = Color(0xFF020D11)
}

@Composable
fun GlassTerraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = GT.Accent,
            onPrimary = Color(0xFF003733),
            secondary = GT.Gold,
            onSecondary = Color(0xFF2A1D00),
            background = GT.BgTop,
            onBackground = GT.Text,
            surface = GT.Glass,
            onSurface = GT.Text,
            surfaceVariant = GT.GlassHi,
            onSurfaceVariant = GT.TextDim,
        ),
        content = content,
    )
}
