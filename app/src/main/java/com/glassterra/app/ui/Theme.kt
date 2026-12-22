package com.glassterra.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** GLASS TERRA — 퍼즐 화면용 깊은 청록 유리 온실 팔레트(타일 가독성 유지). */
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

/**
 * GLASS TERRA v2.10 「햇살 온실」 팔레트 (v12).
 *
 * 비퍼즐 화면(스테이지 선택 · 온실 · 도감 · 업적 · 설정)과 카드·팝업을
 * 화사하고 몽환적인 유리 온실 감성으로 끌어올린다.
 *
 * - 배경: 따뜻한 에메랄드/세이지 온실 그라디언트 + 부드러운 햇살 아우라
 * - 카드: 반투명 크림 아이보리/라이트 프로스트 유리(#F6F3E8~#EBF4EE 계열) + 얇은 금빛/황동 하이라이트 테두리
 * - 글자: 짙은 숲녹색(#143B35) / 브론즈 · 대비(WCAG)는 `SunlitPaletteTest` 로 검증한다.
 */
object Sunlit {
    // ---- 배경: 따뜻한 에메랄드/세이지 온실 그라디언트 ----
    val BgTop = Color(0xFFEAF6E6)
    val BgMid = Color(0xFFD5EDD9)
    val BgLow = Color(0xFFB4DEC6)
    val BgBottom = Color(0xFF8EC7AE)

    // ---- 반투명 크림 아이보리 / 라이트 프로스트 유리 카드 ----
    val CardTop = Color(0xFFFFFCF2)
    val CardMid = Color(0xFFF6F3E8)
    val CardBottom = Color(0xFFEBF4EE)
    val CardDeep = Color(0xFFDDEDE2)
    val CardStroke = Color(0xFFFFFFFF)
    val CardPale = Color(0xFFEFF7EE)

    // ---- 금빛/황동 테두리·포인트 ----
    val BrassHi = Color(0xFFF7E4AC)
    val Brass = Color(0xFFD9B25C)
    val BrassDeep = Color(0xFFA87A2C)

    // ---- 짙은 숲녹색 / 브론즈 텍스트 (밝은 카드 위에서 읽히는 대비) ----
    val Ink = Color(0xFF143B35)
    val InkSoft = Color(0xFF46665B)
    val Bronze = Color(0xFF7E5A20)
    val GoldText = Color(0xFF8A6112)
    val Emerald = Color(0xFF17705A)
    val EmeraldBright = Color(0xFF43B894)
    val EmeraldPale = Color(0xFFE1F4EA)
    val Meadow = Color(0xFF227343)
    val DropletDeep = Color(0xFF146A9E)
    val Warning = Color(0xFFB03A2C)
    val Shadow = Color(0x40204635)

    // ---- 팝업 뒤 어두운 초록 스크림 ----
    val Scrim = Color(0xFF0B2622)

    // ---- 배경 장식(햇살·빛줄기·꽃잎·잎사귀) ----
    val Sunshine = Color(0xFFFFF6D8)
    val RayTint = Color(0xFFFFE9A8)
    val PetalPink = Color(0xFFFFD3DF)
    val PetalCream = Color(0xFFFFF1C8)
    val Leaf = Color(0xFF6FB58D)
    val LeafDeep = Color(0xFF3E8A66)
    val GlassLine = Color(0xFFFFFFFF)
}

/**
 * GLASS TERRA R2 「밝은 반투명 유리 + 크림·에메랄드·금빛」 공통 토큰.
 *
 * R0 결정 4의 단일 아트 방향 — 로비·퍼즐·온실 세 화면이 같은 재질 언어를 쓴다.
 * - 놀이터(보드·트레이): 밝은 프로스트 유리(흰 민트빛) 표면 + 흰/연민트 2중 테두리
 * - 정보 패널(상단 HUD·타일 위 텍스트): 짙은 에메랄드 유리 + 금빛 테두리
 * - 카드·버튼·강조: 크림·에메랄드·금빛 1종(타일 4색은 화면이 바뀌어도 고정)
 *
 * 기존 다크 팔레트(GT)는 호환·테스트 유지를 위해 값은 그대로 둔다.
 */
object R2 {
    // ---- 배경: 밝은 온실 워시 ----
    val WashTop = Color(0xFFFFF9E8)
    val WashMid = Color(0xFFECF8EF)
    val WashBottom = Color(0xFFD6EFE4)
    val Vignette = Color(0x332A5A4E)

    // ---- 밝은 프로스트 유리 판 · 빈 칸 ----
    val FrostHi = Color(0xFFFDFFFE)
    val FrostTop = Color(0xFFF4FCF8)
    val FrostMid = Color(0xFFE4F5EE)
    val FrostLow = Color(0xFFD2ECE1)
    val FrostRim = Color(0xFFFFFFFF)
    val FrostEdge = Color(0xFF9AD6C5)
    val FrostLine = Color(0xFF6FBFA9)
    val FrostShadow = Color(0x3D1D4A40)
    val FrostShade = Color(0x1A2E6B5C)

    // ---- 정보 패널: 짙은 에메랄드 유리 + 금빛 ----
    val PanelTop = Color(0xF03D806A)
    val PanelMid = Color(0xF0185A4A)
    val PanelBottom = Color(0xF00D4036)
    val PanelLine = Color(0xFFFFE9A8)

    // ---- 크림 · 에메랄드 · 금빛 ----
    val CreamHi = Color(0xFFFFFCF2)
    val CreamLow = Color(0xFFEFF6EC)
    val Emerald = Color(0xFF1E8A6E)
    val EmeraldBright = Color(0xFF49BC91)
    val EmeraldDeep = Color(0xFF0F5E4E)
    val Gold = Color(0xFFD9B25C)
    val GoldHi = Color(0xFFFFF0B8)
    val GoldDeep = Color(0xFF9E6E24)
    val Ink = Color(0xFF123A32)
    val InkSoft = Color(0xFF46665B)
    val Scrim = Color(0xFF0B2622)
}

@Composable
fun GlassTerraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Sunlit.Emerald,
            onPrimary = Color(0xFFFFFDF4),
            secondary = Sunlit.BrassDeep,
            onSecondary = Color(0xFFFFFDF4),
            background = Sunlit.BgMid,
            onBackground = Sunlit.Ink,
            surface = Sunlit.CardMid,
            onSurface = Sunlit.Ink,
            surfaceVariant = Sunlit.CardBottom,
            onSurfaceVariant = Sunlit.InkSoft,
        ),
        content = content,
    )
}
