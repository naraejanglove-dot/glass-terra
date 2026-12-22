package com.glassterra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.glassterra.app.R
import com.glassterra.app.game.FrameClock
import com.glassterra.app.meta.Garden
import com.glassterra.core.DailyChallenge
import com.glassterra.core.StageConfig
import kotlin.math.sin

/**
 * 퍼즐 화면 배경의 온실 챕터(v11).
 *
 * 스테이지 번호(1~10 햇살 · 11~15 가을 · 16~20 달빛 · 21~30 겨울)와
 * 일일 도전 날짜(4온실 분위기 순환)에 따라 퍼즐 화면 뒤에 깔리는 온실 배경과 딥 틴트를 고른다.
 * 기존 온실 배경 에셋 4종(res/drawable-nodpi 의 *_greenhouse_bg.webp)을 그대로 재사용해 APK 용량은 늘지 않는다.
 */
enum class PuzzleChapter(
    val labelKo: String,
    /** 이 챕터에 대응하는 온실 id([Garden] 상수). 결과 팝업의 "온실 가기" 동선에서 쓴다. */
    val greenhouseId: String,
    /** 배경 위에 덮는 밝은 워시 색(R2: 어두운 딥 틴트 → 밝은 크림·민트 워시). */
    val tintColor: Color,
    /** 밝은 워시 오버레이 불투명도(0.22~0.36 — 배경의 빛·깊이를 살리고 밝은 유리 보드를 돋보이게). */
    val tintAlpha: Float,
    /** 배경 위로 쏟아지는 부드러운 빛줄기 색. */
    val rayTint: Color,
    /** 떠다니는 빛가루 두 가지 색(따뜻한 빛 · 서늘한 빛). */
    val dustWarm: Color,
    val dustCool: Color,
) {
    SUNLIT(
        labelKo = "햇살 온실",
        greenhouseId = Garden.GREENHOUSE_SUNLIT,
        tintColor = Color(0xFFFFF6DC),
        tintAlpha = 0.26f,
        rayTint = Color(0xFFFFE9B0),
        dustWarm = Color(0xFFFFF0B8),
        dustCool = Color(0xFFC9FFF6),
    ),
    AUTUMN(
        labelKo = "가을 온실",
        greenhouseId = Garden.GREENHOUSE_AUTUMN,
        tintColor = Color(0xFFFFEBD0),
        tintAlpha = 0.28f,
        rayTint = Color(0xFFFFD9A0),
        dustWarm = Color(0xFFFFE2A8),
        dustCool = Color(0xFFE8F6C8),
    ),
    MOONLIT(
        labelKo = "달빛 온실",
        greenhouseId = Garden.GREENHOUSE_MOONLIT,
        tintColor = Color(0xFFE2ECFA),
        tintAlpha = 0.30f,
        rayTint = Color(0xFFC8DCFF),
        dustWarm = Color(0xFFD8E8FF),
        dustCool = Color(0xFFB8FFF0),
    ),
    WINTER(
        labelKo = "겨울 온실",
        greenhouseId = Garden.GREENHOUSE_WINTER,
        tintColor = Color(0xFFE8F5FB),
        tintAlpha = 0.28f,
        rayTint = Color(0xFFDFF6FF),
        dustWarm = Color(0xFFEAF8FF),
        dustCool = Color(0xFFC4FFF4),
    ),
}

/** 스테이지 번호 → 온실 챕터(1~10 햇살 · 11~15 가을 · 16~20 달빛 · 21~30 겨울). */
fun puzzleChapterForStage(stage: Int): PuzzleChapter = when {
    stage >= 21 -> PuzzleChapter.WINTER
    stage >= 16 -> PuzzleChapter.MOONLIT
    stage >= 11 -> PuzzleChapter.AUTUMN
    else -> PuzzleChapter.SUNLIT
}

/**
 * 일일 도전 날짜(YYYY-MM-DD) → 그날의 온실 분위기.
 * 날짜의 epoch day 를 4로 나눈 나머지로 4온실을 하루씩 순환한다(같은 날짜는 항상 같은 배경).
 */
fun puzzleChapterForDailyDate(date: String): PuzzleChapter {
    val day = Math.floorMod(DailyChallenge.epochDay(date), PuzzleChapter.entries.size.toLong()).toInt()
    return PuzzleChapter.entries[day]
}

/** 스테이지·일일 도전 설정 → 퍼즐 배경 챕터. 일일 도전은 날짜별 테마(실패 시 햇살). */
fun puzzleChapterOf(config: StageConfig): PuzzleChapter {
    if (config.isDaily) {
        val date = config.dailyDate ?: return PuzzleChapter.SUNLIT
        return runCatching { puzzleChapterForDailyDate(date) }.getOrDefault(PuzzleChapter.SUNLIT)
    }
    return puzzleChapterForStage(config.stage)
}

/**
 * R2 1차 버티컬 슬라이스용 퍼즐 배경 챕터 — 햇살 온실 하나만 노출한다.
 * 일일 도전도 1차에서는 햇살 온실 분위기로 재생한다(일일 데이터·4온실 매핑 함수는 그대로 보존).
 */
fun r2PuzzleChapterOf(config: StageConfig): PuzzleChapter =
    if (config.isDaily) PuzzleChapter.SUNLIT else puzzleChapterOf(config)

/** 챕터 → 온실 배경 이미지 리소스(기존 온실 배경 4종 재사용). */
fun puzzleChapterBgRes(chapter: PuzzleChapter): Int = when (chapter) {
    PuzzleChapter.SUNLIT -> R.drawable.greenhouse_bg
    PuzzleChapter.AUTUMN -> R.drawable.autumn_greenhouse_bg
    PuzzleChapter.MOONLIT -> R.drawable.moon_greenhouse_bg
    PuzzleChapter.WINTER -> R.drawable.winter_greenhouse_bg
}

/**
 * 퍼즐 화면 전체 배경(v11): 챕터별 온실 배경 이미지 + 어두운 에메랄드/딥 틴트 오버레이(alpha 0.62~0.72)
 * + 부드러운 빛줄기(God rays) + 은은하게 떠다니는 빛가루 + 가장자리 비네트.
 *
 * 배경 이미지는 온실 화면과 같은 방식(ContentScale.Crop · 위쪽 42% 기준)으로 잘라 채우고,
 * 타일·보드가 한눈에 들어오도록 딥 틴트로 한 겹 눌러 준다.
 */
@Composable
fun PuzzleBackdrop(
    chapter: PuzzleChapter,
    clock: FrameClock,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        Image(
            painter = painterResource(puzzleChapterBgRes(chapter)),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = BiasAlignment(horizontalBias = 0.5f, verticalBias = 0.42f),
            modifier = Modifier.fillMaxSize(),
        )
        // R2: 어두운 딥 틴트를 걷어 내고 밝은 크림·민트 워시로 온실의 빛과 깊이를 살린다.
        val tintBrush = remember(chapter) {
            val tintTop = chapter.tintColor.copy(alpha = (chapter.tintAlpha + 0.06f).coerceAtMost(0.40f))
            val tintMid = chapter.tintColor.copy(alpha = chapter.tintAlpha)
            val tintBottom = R2.WashBottom.copy(alpha = (chapter.tintAlpha + 0.12f).coerceAtMost(0.42f))
            Brush.verticalGradient(
                0f to tintTop,
                0.42f to tintMid,
                1f to tintBottom,
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(tintBrush),
        )
        // v14: 빛무리·비네트 그라디언트는 화면 크기·챕터가 바뀔 때만 만들고(drawWithCache),
        // 프레임 값(clock.nowMs)은 onDrawBehind 안에서만 읽는다.
        Spacer(
            Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    // 가운데 위쪽(유리 돔 천창)에서 내려앉는 은은한 빛무리
                    val topGlow = Brush.radialGradient(
                        colors = listOf(
                            chapter.rayTint.copy(alpha = 0.30f),
                            chapter.rayTint.copy(alpha = 0.10f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.5f, h * 0.16f),
                        radius = w * 0.85f,
                    )
                    // 가장자리 비네트 — 아주 옅은 초록 그늘로 보드에 시선을 모은다
                    val vignette = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Transparent, R2.Vignette.copy(alpha = 0.14f)),
                        center = Offset(w * 0.5f, h * 0.46f),
                        radius = maxOf(w, h) * 0.72f,
                    )
                    onDrawBehind {
                        val t = clock.nowMs / 1000f

                        drawCircle(
                            brush = topGlow,
                            radius = w * 0.85f,
                            center = Offset(w * 0.5f, h * 0.16f),
                            blendMode = BlendMode.Plus,
                        )

                        // 부드러운 햇살·달빛 줄기 (v2.2 God rays) — 3줄기
                        drawGodRays(
                            w = w,
                            h = h,
                            t = t,
                            tint = chapter.rayTint,
                            alpha = 0.80f,
                            rays = 3,
                            lean = 0.26f,
                        )

                        drawRect(brush = vignette)

                        // 은은한 부유 빛가루(반딧불) — 14개
                        val warm = chapter.dustWarm
                        val cool = chapter.dustCool
                        for (i in 0 until 14) {
                            val a = i * 2.399963f
                            val bx = (sin(a * 3.7f + i * 0.9f) * 0.5f + 0.5f)
                            val by = (sin(a * 2.3f + i * 1.37f) * 0.5f + 0.5f)
                            val drift = 0.010f + 0.008f * (i % 5)
                            val yy = ((by - t * drift + 1f).mod(1f)) * h
                            val xx = bx * w + sin(t * 0.42f + i * 1.3f) * w * 0.028f
                            val tw = 0.5f + 0.5f * sin(t * (0.6f + 0.13f * (i % 6)) + i * 1.9f)
                            val radius = (1.5f + (i % 4) * 0.8f) * density * (0.6f + 0.6f * tw)
                            val col = if (i % 3 == 0) warm else cool
                            val c = Offset(xx, yy)
                            drawCircle(
                                color = col.copy(alpha = 0.16f + 0.36f * tw),
                                radius = radius * 2.1f,
                                center = c,
                            )
                            drawCircle(
                                color = col.copy(alpha = 0.26f + 0.50f * tw),
                                radius = radius,
                                center = c,
                            )
                            // 가끔 작은 십자 반짝임
                            if (i % 7 == 0 && tw > 0.72f) {
                                val gl = radius * 4.2f
                                val spark = Color.White.copy(alpha = 0.48f * tw)
                                drawLine(spark, Offset(xx - gl, yy), Offset(xx + gl, yy), strokeWidth = radius * 0.42f)
                                drawLine(spark, Offset(xx, yy - gl), Offset(xx, yy + gl), strokeWidth = radius * 0.42f)
                            }
                        }
                    }
                },
        )
    }
}
