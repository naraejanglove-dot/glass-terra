package com.glassterra.app.game

import com.glassterra.core.HexCoord
import com.glassterra.core.TileColor
import java.util.Random
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * GLASS TERRA v12 — 연쇄 콤보 풀 이펙트(순수 Kotlin 모델).
 *
 * - **화면 미세 흔들림**([ScreenShakeFx]): 일반 폭발은 아주 가볍고 쫀득한 1~2dp·약 120ms,
 *   2연쇄 이상은 3~5dp·약 220ms 의 탄성(스프링) 흔들림.
 * - **콤보 말풍선**([ComboBubbleFx]): 1연쇄 단발 폭발은 가벼운 `BLAST!`, 2연쇄는 금빛 `2 COMBO! ✨`,
 *   3연쇄는 에메랄드·무지개 `3 COMBO! 🌈`, 4연쇄 이상은 대형 황금 배너 `MEGA CHAIN xN! 💎`.
 *   두꺼운 외곽선·금빛 테두리·광택이 있는 캐주얼 스토어 게임풍 말풍선이 스프링(1.18 → 0.94 → 1.0)으로 팡 튀어 오른다.
 * - **연쇄 스파크**(`spawnChainSunSparks`): 연쇄가 오를수록 황금 햇살 스파크(kind 4)와
 *   무지개 프리즘 스파크(kind 5)를 더 선명하게 추가한다.
 *
 * 그리기는 UI(`ComboOverlay.kt` · `BoardCanvas.kt`)가 맡고, 이 파일은 Android·Compose 의존 없이
 * JUnit(`ComboFxTest`)으로 타이밍·범위를 검증할 수 있게 순수 계산만 둔다.
 */
object ComboTiming {
    /** 일반 폭발의 화면 흔들림 지속(ms). */
    const val NORMAL_SHAKE_MS = 120L
    /** 2연쇄 이상 탄성 흔들림 지속(ms). */
    const val CHAIN_SHAKE_MS = 220L
    /** 일반 폭발의 최대 흔들림(칸, dp) — 1~2dp 범위. */
    const val NORMAL_SHAKE_DP = 1.6f
    /** 2연쇄 이상 흔들림 최소 진폭(dp). */
    const val CHAIN_SHAKE_MIN_DP = 3.0f
    /** 2연쇄 이상 흔들림 최대 진폭(dp). */
    const val CHAIN_SHAKE_MAX_DP = 5.0f
    /** 콤보 말풍선 지속(ms) — 단발 BLAST! → 2연쇄 → 3연쇄 → 4연쇄 이상 MEGA 배너. */
    const val BUBBLE_BLAST_MS = 640L
    const val BUBBLE_COMBO2_MS = 920L
    const val BUBBLE_COMBO3_MS = 1040L
    const val BUBBLE_MEGA_MS = 1240L
    /** 콤보 말풍선 스프링 오버슈트·언더슈트 배율. */
    const val BUBBLE_PEAK_SCALE = 1.18f
    const val BUBBLE_DIP_SCALE = 0.94f
    /** 콤보 말풍선이 등장하며 기울며 흔들리는 최대 각도(도). */
    const val BUBBLE_WOBBLE_DEG = 7f

    internal const val NORMAL_NORM = 1.3121f
    internal const val ELASTIC_NORM = 1.3448f
}

/**
 * 화면 미세 흔들림 한 번의 사양.
 * [amplitudeDp] 는 최대 변위(진폭, dp), [elastic] 이 true 면 2연쇄 이상의 탄성 흔들림.
 */
data class ScreenShakeFx(
    val startMs: Long,
    val amplitudeDp: Float,
    val durationMs: Long,
    val order: Int,
    val elastic: Boolean,
)

/** 화면 흔들림 변위(dp). UI 가 [androidx.compose.ui.graphics.graphicsLayer] 로 px 변환해 적용한다. */
data class ShakeOffset(val dxDp: Float, val dyDp: Float) {
    val magnitudeDp: Float get() = kotlin.math.sqrt(dxDp * dxDp + dyDp * dyDp)
}

/**
 * 폭발 순서([order], 1 = 일반 폭발 · 2 이상 = 연쇄)에 맞는 흔들림을 만든다.
 * - order 1: 1.6dp · 120ms · 비탄성(쫀득한 한 번 울림)
 * - order 2: 3.4dp · 220ms · 탄성
 * - order 3: 4.2dp · 220ms · 탄성
 * - order 4 이상: 5.0dp(상한) · 220ms · 탄성
 */
fun screenShakeFor(order: Int, startMs: Long): ScreenShakeFx? {
    if (order < 1) return null
    return when {
        order == 1 -> ScreenShakeFx(
            startMs = startMs,
            amplitudeDp = ComboTiming.NORMAL_SHAKE_DP,
            durationMs = ComboTiming.NORMAL_SHAKE_MS,
            order = 1,
            elastic = false,
        )

        order == 2 -> ScreenShakeFx(
            startMs = startMs,
            amplitudeDp = 3.4f,
            durationMs = ComboTiming.CHAIN_SHAKE_MS,
            order = 2,
            elastic = true,
        )

        order == 3 -> ScreenShakeFx(
            startMs = startMs,
            amplitudeDp = 4.2f,
            durationMs = ComboTiming.CHAIN_SHAKE_MS,
            order = 3,
            elastic = true,
        )

        else -> ScreenShakeFx(
            startMs = startMs,
            amplitudeDp = ComboTiming.CHAIN_SHAKE_MAX_DP,
            durationMs = ComboTiming.CHAIN_SHAKE_MS,
            order = order,
            elastic = true,
        )
    }
}

/**
 * [nowMs] 시점의 흔들림 변위(dp). 시작 전·종료 후에는 (0, 0).
 * 감쇠 곡선을 정규화해 최대 크기가 [ScreenShakeFx.amplitudeDp] 에 닿는다.
 */
fun screenShakeOffset(fx: ScreenShakeFx?, nowMs: Long): ShakeOffset {
    if (fx == null) return ShakeOffset(0f, 0f)
    val age = nowMs - fx.startMs
    if (age < 0L || age > fx.durationMs) return ShakeOffset(0f, 0f)
    val p = age / fx.durationMs.toFloat()
    val pi = Math.PI.toFloat()
    return if (!fx.elastic) {
        // 일반 폭발: 한 번 크게 울리고 빠르게 잦아드는 쫀득한 진동
        val env = Math.pow((1f - p).toDouble(), 1.6).toFloat()
        val w = p * pi * 3f
        ShakeOffset(
            dxDp = fx.amplitudeDp * ComboTiming.NORMAL_NORM * env * sin(w),
            dyDp = fx.amplitudeDp * ComboTiming.NORMAL_NORM * 0.55f * env * sin(w * 1.36f),
        )
    } else {
        // 2연쇄 이상: 스프링처럼 여러 번 탄성 있게 흔들리며 감쇠한다
        val env = exp(-2.6f * p) * (1f - p * 0.55f)
        val w = p * pi * 5f
        ShakeOffset(
            dxDp = fx.amplitudeDp * ComboTiming.ELASTIC_NORM * env * sin(w),
            dyDp = fx.amplitudeDp * ComboTiming.ELASTIC_NORM * 0.74f * env * sin(w * 1.21f),
        )
    }
}

/** 콤보 말풍선 등급 — 가벼운 BLAST! · 금빛 2 COMBO · 에메랄드/무지개 3 COMBO · 대형 황금 MEGA CHAIN 배너. */
enum class ComboBubbleTier { BLAST, COMBO2, COMBO3, MEGA }

/** 연쇄 순간 보드 위쪽에 통통 튀어 오르는 게임풍 콤보 말풍선 한 개. */
data class ComboBubbleFx(
    val text: String,
    val order: Int,
    val tier: ComboBubbleTier,
    val startMs: Long,
    val durationMs: Long = comboBubbleDurationFor(order),
    /** 연쇄 묶음 요약 점수(`+600`). ChainStart 가 도착하면 채워진다. */
    val scoreGained: Int? = null,
)

/** 연쇄 순서별 콤보 말풍선 문구. */
fun comboBubbleText(order: Int): String = when {
    order <= 1 -> "BLAST!"
    order == 2 -> "2 COMBO! ✨"
    order == 3 -> "3 COMBO! 🌈"
    else -> "MEGA CHAIN x$order! 💎"
}

/** 연쇄 순서별 콤보 말풍선 등급. */
fun comboBubbleTier(order: Int): ComboBubbleTier = when {
    order <= 1 -> ComboBubbleTier.BLAST
    order == 2 -> ComboBubbleTier.COMBO2
    order == 3 -> ComboBubbleTier.COMBO3
    else -> ComboBubbleTier.MEGA
}

/** 연쇄 순서별 말풍선이 머무는 시간(ms). */
fun comboBubbleDurationFor(order: Int): Long = when {
    order <= 1 -> ComboTiming.BUBBLE_BLAST_MS
    order == 2 -> ComboTiming.BUBBLE_COMBO2_MS
    order == 3 -> ComboTiming.BUBBLE_COMBO3_MS
    else -> ComboTiming.BUBBLE_MEGA_MS
}

/** [order] 연쇄가 터졌을 때 띄울 콤보 말풍선(1 미만이면 null). */
fun comboBubbleFor(order: Int, startMs: Long, scoreGained: Int? = null): ComboBubbleFx? {
    if (order < 1) return null
    return ComboBubbleFx(
        text = comboBubbleText(order),
        order = order,
        tier = comboBubbleTier(order),
        startMs = startMs,
        durationMs = comboBubbleDurationFor(order),
        scoreGained = scoreGained,
    )
}

/** [nowMs] 시점의 콤보 말풍선 보간값. */
data class ComboBubbleVisual(
    val active: Boolean,
    /** 0..1 전체 진행도. */
    val progress: Float,
    /** 스프링 스케일 — 0.42 → 1.18(팡) → 0.94 → 1.0 → 퇴장 시 살짝 오므라든다. */
    val scale: Float,
    /** 투명도 0..1. */
    val alpha: Float,
    /** 통통 튀는 좌우 기울기(도). */
    val wobbleDeg: Float,
    /** 스치는 광택 진행도 0..1. */
    val shine: Float,
)

/**
 * 콤보 말풍선의 스프링 팝·기울기·페이드 상태.
 * - 등장(0~32%): 0.42 → 1.18(오버슈트) → 0.94(언더슈트) → 1.0 자리 잡음.
 * - 통통 튀는 기울기: 앞 45% 동안 좌우로 흔들리며 0 으로 잦아든다(최대 7도).
 * - 퇴장(마지막 18%): 살짝 오므라들며 사라진다.
 */
fun comboBubbleVisual(fx: ComboBubbleFx, nowMs: Long): ComboBubbleVisual {
    val age = nowMs - fx.startMs
    if (age < 0L || age > fx.durationMs) {
        return ComboBubbleVisual(active = false, progress = 0f, scale = 1f, alpha = 0f, wobbleDeg = 0f, shine = 0f)
    }
    val p = (age / fx.durationMs.toFloat()).coerceIn(0f, 1f)
    val popP = (p / 0.32f).coerceIn(0f, 1f)
    val springScale = when {
        popP < 0.34f -> {
            val q = popP / 0.34f
            0.42f + (ComboTiming.BUBBLE_PEAK_SCALE - 0.42f) * easeOutCubicJuice(q)
        }
        popP < 0.68f -> {
            val q = (popP - 0.34f) / 0.34f
            ComboTiming.BUBBLE_PEAK_SCALE +
                (ComboTiming.BUBBLE_DIP_SCALE - ComboTiming.BUBBLE_PEAK_SCALE) * easeInOutQuadJuice(q)
        }
        else -> {
            val q = (popP - 0.68f) / 0.32f
            ComboTiming.BUBBLE_DIP_SCALE + (1f - ComboTiming.BUBBLE_DIP_SCALE) * easeOutCubicJuice(q)
        }
    }
    val outP = ((p - 0.82f) / 0.18f).coerceIn(0f, 1f)
    val finalScale = if (p > 0.82f) springScale * (1f - 0.08f * easeInOutQuadJuice(outP)) else springScale
    val fadeIn = (p / 0.07f).coerceIn(0f, 1f)
    val fadeOut = 1f - outP
    val alpha = (fadeIn * fadeOut).coerceIn(0f, 1f)
    val wobP = (p / 0.45f).coerceIn(0f, 1f)
    val wobble = if (wobP < 1f) {
        ComboTiming.BUBBLE_WOBBLE_DEG * (1f - wobP) * sin(wobP * Math.PI.toFloat() * 3f)
    } else 0f
    val shine = ((p - 0.10f) / 0.30f).coerceIn(0f, 1f)
    return ComboBubbleVisual(
        active = true,
        progress = p,
        scale = finalScale,
        alpha = alpha,
        wobbleDeg = wobble,
        shine = shine,
    )
}

/**
 * v12 연쇄 스파크: 연쇄가 오를수록 황금 햇살 스파크(kind 4)와 무지개 프리즘 스파크(kind 5)를
 * 더 선명하게 추가한다. 기존 v10 파티클(`spawnExplosionParticles`)은 그대로 두고 추가분만 만든다.
 *
 * - 1연쇄(일반 폭발): 추가 없음
 * - 2연쇄: 황금 스파크 9개
 * - 3연쇄: 황금 11개 + 무지개 4개
 * - 4연쇄 이상: 황금 13개(상한) + 무지개 최대 10개
 */
fun spawnChainSunSparks(
    out: MutableList<ParticleFx>,
    coord: HexCoord,
    bornMs: Long,
    rnd: Random,
    order: Int,
) {
    if (order < 2) return
    val (ux0, uy0) = coord.toPixel()
    val ux = ux0.toFloat()
    val uy = uy0.toFloat()
    val twoPi = (Math.PI * 2.0).toFloat()
    val boost = 1f + 0.08f * (order - 2).coerceAtMost(3)

    // 황금 햇살 스파크 — 사방으로 더 곧고 밝게 튀어 오른다.
    val goldCount = (5 + 2 * order).coerceAtMost(13)
    for (i in 0 until goldCount) {
        val ang = (i / goldCount.toFloat()) * twoPi + (rnd.nextFloat() - 0.5f) * 0.5f
        val speed = (0.58f + rnd.nextFloat() * 1.08f) * boost
        out += ParticleFx(
            x0 = ux + (rnd.nextFloat() - 0.5f) * 0.22f,
            y0 = uy + (rnd.nextFloat() - 0.5f) * 0.22f,
            vx = cos(ang) * speed,
            vy = sin(ang) * speed - 0.55f * boost,
            size = 0.030f + rnd.nextFloat() * 0.028f,
            rot = rnd.nextFloat() * 360f,
            vr = (rnd.nextFloat() - 0.5f) * 320f,
            color = TileColor.GOLD,
            kind = 4,
            bornMs = bornMs + rnd.nextInt(60).toLong(),
            lifeMs = 400L + rnd.nextInt(180),
        )
    }
    // 3연쇄 이상 — 무지개 프리즘 스파크가 색마다 다른 별가루로 흩어진다.
    if (order >= 3) {
        val rainbowCount = (4 + 2 * (order - 3)).coerceAtMost(10)
        val palette = TileColor.entries
        for (i in 0 until rainbowCount) {
            val ang = rnd.nextFloat() * twoPi
            val speed = (0.46f + rnd.nextFloat() * 0.95f) * boost
            out += ParticleFx(
                x0 = ux + (rnd.nextFloat() - 0.5f) * 0.20f,
                y0 = uy + (rnd.nextFloat() - 0.5f) * 0.20f,
                vx = cos(ang) * speed,
                vy = sin(ang) * speed - 0.50f * boost,
                size = 0.032f + rnd.nextFloat() * 0.026f,
                rot = rnd.nextFloat() * 360f,
                vr = (rnd.nextFloat() - 0.5f) * 260f,
                color = palette[(i + order) % palette.size],
                kind = 5,
                bornMs = bornMs + 20 + rnd.nextInt(80).toLong(),
                lifeMs = 420L + rnd.nextInt(180),
            )
        }
    }
}
