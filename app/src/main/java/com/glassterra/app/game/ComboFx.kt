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
 * - **플로팅 콤보 텍스트**([FloatingComboFx]): 2연쇄 `2연쇄! ✨` · 3연쇄 `3연쇄! 🌈` ·
 *   4연쇄 이상 `대폭발! xN 💎`. 터진 칸 위에서 떠오르며 스케일 팝업 → 페이드 아웃(약 850ms).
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
    /** 플로팅 콤보 텍스트가 떠오르며 사라지기까지의 시간(ms). */
    const val FLOATING_COMBO_MS = 850L
    /** 플로팅 콤보 텍스트가 칸 위에서 떠오르는 최대 거리(보드 칸 반지름 r 배수). */
    const val FLOATING_COMBO_RISE_R = 2.5f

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

/** 플로팅 콤보 텍스트의 색·스타일. */
enum class ComboStyle {
    NONE,

    /** 2연쇄 — 금빛/민트 글로우. */
    GOLD_MINT,

    /** 3연쇄 — 무지개 스펙트럼. */
    RAINBOW,

    /** 4연쇄 이상 — 대폭발, 다이아몬드 프리즘. */
    DIAMOND,
}

/** 터진 칸 위에서 떠오르는 콤보 텍스트 한 줄. */
data class FloatingComboFx(
    val text: String,
    val order: Int,
    val style: ComboStyle,
    val cellIndex: Int,
    val startMs: Long,
    val durationMs: Long = ComboTiming.FLOATING_COMBO_MS,
)

/** 연쇄 순서별 플로팅 콤보 문구. 1연쇄(일반 폭발)는 없음. */
fun comboTextFor(order: Int): String? = when {
    order <= 1 -> null
    order == 2 -> "2연쇄! ✨"
    order == 3 -> "3연쇄! 🌈"
    else -> "대폭발! x$order 💎"
}

/** 연쇄 순서별 플로팅 콤보 스타일. */
fun comboStyleFor(order: Int): ComboStyle = when {
    order <= 1 -> ComboStyle.NONE
    order == 2 -> ComboStyle.GOLD_MINT
    order == 3 -> ComboStyle.RAINBOW
    else -> ComboStyle.DIAMOND
}

/** [order] 연쇄가 [cellIndex] 칸에서 터졌을 때 만들 플로팅 콤보(2연쇄 미만이면 null). */
fun floatingComboFor(order: Int, cellIndex: Int, startMs: Long): FloatingComboFx? {
    val text = comboTextFor(order) ?: return null
    return FloatingComboFx(
        text = text,
        order = order,
        style = comboStyleFor(order),
        cellIndex = cellIndex,
        startMs = startMs,
    )
}

/** [nowMs] 시점의 플로팅 콤보 텍스트 상태(보간값). */
data class ComboTextVisual(
    val active: Boolean,
    /** 0..1 전체 진행도. */
    val progress: Float,
    /** 0..1 위로 떠오른 정도. */
    val riseFraction: Float,
    /** 스케일(0.55배에서 톡 튀어 1.2배 안팎을 찍고 1배로 자리 잡는다). */
    val scale: Float,
    /** 투명도 0..1. */
    val alpha: Float,
)

/**
 * 플로팅 콤보 텍스트의 진행 상태.
 * - 0~18%: 0.55배 → 1.24배(+연쇄 보너스)로 톡 튀어 오른 뒤 1.0배로 자리 잡는다.
 * - 3연쇄부터는 스케일 바운스가 더 크다.
 * - 떠오름은 easeOutCubic, 투명도는 앞 10%에 켜지고 뒤 30%에서 사라진다.
 */
fun floatingComboVisual(fx: FloatingComboFx, nowMs: Long): ComboTextVisual {
    val age = nowMs - fx.startMs
    if (age < 0L || age > fx.durationMs) {
        return ComboTextVisual(active = false, progress = 0f, riseFraction = 0f, scale = 1f, alpha = 0f)
    }
    val p = (age / fx.durationMs.toFloat()).coerceIn(0f, 1f)
    val pop = (p / 0.18f).coerceIn(0f, 1f)
    val peakScale = 1.24f + 0.10f * (fx.order - 2).coerceIn(0, 2)
    val baseScale = if (pop < 0.55f) {
        val q = pop / 0.55f
        0.55f + (peakScale - 0.55f) * easeOutCubicLocal(q)
    } else {
        val q = (pop - 0.55f) / 0.45f
        peakScale + (1f - peakScale) * easeOutCubicLocal(q)
    }
    val scale = when {
        p < 0.18f -> baseScale
        else -> 1f
    }
    val fadeIn = (p / 0.10f).coerceIn(0f, 1f)
    val fadeOut = ((1f - p) / 0.30f).coerceIn(0f, 1f)
    val alpha = (fadeIn * fadeOut).coerceIn(0f, 1f)
    val rise = easeOutCubicLocal(p)
    return ComboTextVisual(
        active = true,
        progress = p,
        riseFraction = rise,
        scale = scale,
        alpha = alpha,
    )
}

private fun easeOutCubicLocal(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    val inv = 1f - x
    return 1f - inv * inv * inv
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
