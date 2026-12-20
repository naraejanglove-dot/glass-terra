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

    // ---- v2.2 유리 + 오크(따뜻한 나무·세이지 포인트) 팔레트 ----
    val OakDeep = Color(0xFF3B2414)
    val OakDark = Color(0xFF5C3821)
    val Oak = Color(0xFF8C5B35)
    val OakLight = Color(0xFFC28B56)
    val OakHi = Color(0xFFEDC48F)
    val Sage = Color(0xFFA8CDAE)
    val SageDeep = Color(0xFF3F6D58)
    val GlassWhite = Color(0xFFF4FFFC)
    val GlassStroke = Color(0xFFE8FFF9)
    val GlassTint = Color(0xFF1B4F59)
    val Shadow = Color(0xFF010B0E)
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
