package com.glassterra.app.game

import com.glassterra.core.HexCoord
import com.glassterra.core.TileColor
import java.util.Random
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * GLASS TERRA v16 — 퍼즐 손맛(Spring Juice) 순수 Kotlin 모델.
 *
 * - **착지·합체·+1 스프링**([springScale]): 보드에 타일을 놓거나 기존 스택에 합칠 때, 그리고 폭발 파문
 *   `+1` 이 도착할 때 타일이 1.0 → **1.18(오버슈트)** → **0.94(언더슈트)** → 1.0 으로 탄성 있게 튀어 오른다.
 * - **착지 물결 링**([LandingRingFx]): 착지 지점에서 은은한 빛의 물결 링이 퍼지며 사라진다.
 * - **임팩트 플래시**([ImpactFlashFx]): 10개 폭발 순간 폭발 칸이 아주 잠깐 번쩍인다(연쇄가 오를수록 강하고 길다).
 * - **카메라 펀치**([CameraPunchFx]): 폭발 순간 보드 전체가 살짝 부풀었다가 스프링처럼 되돌아온다(연쇄가 오를수록 큼).
 * - **v16 스파클·유리 슬리버**(`spawnV16Sparkles`): 4각 별빛(스파클, kind 6)과 각진 유리 슬리버(kind 7)가
 *   속도가 감속하며 사방으로 흩어진다.
 *
 * 그리기는 UI가 맡고, 타이밍·범위는 JUnit(`V16JuiceTest`)으로 검증한다. Android·Compose 의존 없음.
 */
object JuiceTiming {
    /** 착지(빈 칸에 새 타일) 스프링 길이(ms). */
    const val SPRING_PLACE_MS = 280L
    /** 합체(기존 스택 위에 겹침) 스프링 길이(ms). */
    const val SPRING_MERGE_MS = 320L
    /** 폭발 파문 +1 도착 팝 길이(ms). */
    const val SPRING_RIPPLE_MS = 320L

    /** 오버슈트 최대 배율(예: 1.18). */
    const val SPRING_OVERSHOOT = 1.18f
    /** 오버슈트 뒤 반동 언더슈트 배율(예: 0.94). */
    const val SPRING_UNDERSHOOT = 0.94f
    /** 두 번째 작은 반동 배율. */
    const val SPRING_REBOUND = 1.02f

    /** 착지 물결 링 지속(ms). */
    const val LANDING_RING_MS = 380L

    /** 임팩트 플래시 기본 지속(ms)과 연쇄마다 늘어나는 양·상한. */
    const val IMPACT_FLASH_BASE_MS = 120L
    const val IMPACT_FLASH_PER_ORDER_MS = 14L
    const val IMPACT_FLASH_MAX_MS = 190L

    /** 카메라 펀치 지속(ms), 기본 세기, 연쇄마다 늘어나는 세기, 상한. */
    const val CAMERA_PUNCH_MS = 190L
    const val CAMERA_PUNCH_PER_ORDER_MS = 16L
    const val CAMERA_PUNCH_BASE = 0.010f
    const val CAMERA_PUNCH_PER_ORDER = 0.006f
    const val CAMERA_PUNCH_MAX = 0.032f
}

/** 스프링 팝의 종류 — 빈 칸 착지 · 스택 합체 · 폭발 파문 +1 도착. */
enum class SpringKind { PLACE, MERGE, RIPPLE }

/** 칸 index → 시작 tickMs 와 스프링 종류. */
data class TileSpringFx(val startMs: Long, val kind: SpringKind)

fun springDurationFor(kind: SpringKind): Long = when (kind) {
    SpringKind.PLACE -> JuiceTiming.SPRING_PLACE_MS
    SpringKind.MERGE -> JuiceTiming.SPRING_MERGE_MS
    SpringKind.RIPPLE -> JuiceTiming.SPRING_RIPPLE_MS
}

/**
 * 착지·합체·+1 스프링 스케일.
 *
 * 0ms `1.0` → 20% `1.18`(팡 오버슈트) → 52% `0.94`(반동) → 74% `1.02` → 100% `1.0`(자리 잡음).
 * 범위 전·후에는 1.0 이다.
 */
fun springScale(elapsedMs: Long, kind: SpringKind): Float {
    if (elapsedMs <= 0L) return 1f
    val dur = springDurationFor(kind)
    if (elapsedMs >= dur) return 1f
    val p = elapsedMs / dur.toFloat()
    return when {
        p < 0.20f -> {
            val q = p / 0.20f
            1f + (JuiceTiming.SPRING_OVERSHOOT - 1f) * easeOutCubicJuice(q)
        }
        p < 0.52f -> {
            val q = (p - 0.20f) / 0.32f
            JuiceTiming.SPRING_OVERSHOOT +
                (JuiceTiming.SPRING_UNDERSHOOT - JuiceTiming.SPRING_OVERSHOOT) * easeInOutQuadJuice(q)
        }
        p < 0.74f -> {
            val q = (p - 0.52f) / 0.22f
            JuiceTiming.SPRING_UNDERSHOOT +
                (JuiceTiming.SPRING_REBOUND - JuiceTiming.SPRING_UNDERSHOOT) * easeInOutQuadJuice(q)
        }
        else -> {
            val q = (p - 0.74f) / 0.26f
            JuiceTiming.SPRING_REBOUND + (1f - JuiceTiming.SPRING_REBOUND) * easeOutCubicJuice(q)
        }
    }
}

/** 스프링이 튀는 동안 타일에 얹는 은은한 빛무리 세기(0..1). */
fun springGlow(elapsedMs: Long, kind: SpringKind): Float {
    if (elapsedMs <= 0L) return 0f
    val dur = springDurationFor(kind)
    if (elapsedMs >= dur) return 0f
    val p = elapsedMs / dur.toFloat()
    val inv = 1f - p
    return (inv * inv * 0.85f).coerceIn(0f, 1f)
}

/** 착지·합체·+1 도착 지점에서 퍼지는 은은한 물결 링. */
data class LandingRingFx(
    val cellIndex: Int,
    val color: TileColor,
    val startMs: Long,
    /** 합체·파문 +1 처럼 더 묵직한 도착이면 링이 조금 더 크고 밝다. */
    val strong: Boolean = false,
    val durationMs: Long = JuiceTiming.LANDING_RING_MS,
)

data class LandingRingVisual(
    val active: Boolean,
    val progress: Float,
    /** 칸 반지름(g.r) 대비 링 반지름 배수. */
    val radiusFraction: Float,
    val alpha: Float,
    /** 링 두께·밝기 배율(1 → 0). */
    val thickness: Float,
)

fun landingRingVisual(fx: LandingRingFx, nowMs: Long): LandingRingVisual {
    val age = nowMs - fx.startMs
    if (age < 0L || age > fx.durationMs) {
        return LandingRingVisual(active = false, progress = 0f, radiusFraction = 0.8f, alpha = 0f, thickness = 0f)
    }
    val p = (age / fx.durationMs.toFloat()).coerceIn(0f, 1f)
    val spread = easeOutCubicJuice(p)
    val base = if (fx.strong) 0.86f else 0.78f
    val grow = if (fx.strong) 0.74f else 0.60f
    val inv = 1f - p
    val alpha = (inv * inv * (if (fx.strong) 1f else 0.82f)).coerceIn(0f, 1f)
    return LandingRingVisual(
        active = true,
        progress = p,
        radiusFraction = base + grow * spread,
        alpha = alpha,
        thickness = inv.coerceIn(0f, 1f),
    )
}

/** 10개 폭발 순간 폭발 칸에서 터지는 짧은 임팩트 플래시. */
data class ImpactFlashFx(
    val cellIndex: Int,
    val color: TileColor,
    val order: Int,
    val startMs: Long,
    val durationMs: Long,
)

fun impactFlashFor(order: Int, cellIndex: Int, color: TileColor, startMs: Long): ImpactFlashFx? {
    if (order < 1 || cellIndex < 0) return null
    val dur = (JuiceTiming.IMPACT_FLASH_BASE_MS +
        (order - 1).toLong() * JuiceTiming.IMPACT_FLASH_PER_ORDER_MS).coerceAtMost(JuiceTiming.IMPACT_FLASH_MAX_MS)
    return ImpactFlashFx(cellIndex, color, order, startMs, dur)
}

data class ImpactFlashVisual(
    val active: Boolean,
    val progress: Float,
    /** 0..1 가산광 세기. */
    val intensity: Float,
    /** 기본 반지름(g.r 의 1.55배)에 곱하는 팽창 배율. */
    val radiusScale: Float,
)

fun impactFlashVisual(fx: ImpactFlashFx, nowMs: Long): ImpactFlashVisual {
    val age = nowMs - fx.startMs
    if (age < 0L || age > fx.durationMs) {
        return ImpactFlashVisual(active = false, progress = 0f, intensity = 0f, radiusScale = 1f)
    }
    val p = (age / fx.durationMs.toFloat()).coerceIn(0f, 1f)
    val chainBoost = (fx.order - 1).coerceAtMost(4)
    val intensity = ((0.62f + 0.13f * chainBoost) * (1f - p).pow(1.5f)).coerceIn(0f, 1f)
    val radiusScale = 0.85f + 0.65f * easeOutCubicJuice(p) + 0.08f * chainBoost
    return ImpactFlashVisual(active = true, progress = p, intensity = intensity, radiusScale = radiusScale)
}

/** 폭발 순간 보드 전체가 살짝 튀는 카메라 펀치(스케일). */
data class CameraPunchFx(
    val startMs: Long,
    val order: Int,
    val strength: Float,
    val durationMs: Long = JuiceTiming.CAMERA_PUNCH_MS,
)

fun cameraPunchFor(order: Int, startMs: Long): CameraPunchFx? {
    if (order < 1) return null
    val strength = (JuiceTiming.CAMERA_PUNCH_BASE +
        (order - 1) * JuiceTiming.CAMERA_PUNCH_PER_ORDER).coerceAtMost(JuiceTiming.CAMERA_PUNCH_MAX)
    val dur = JuiceTiming.CAMERA_PUNCH_MS + (order - 1).toLong().coerceAtMost(3) * JuiceTiming.CAMERA_PUNCH_PER_ORDER_MS
    return CameraPunchFx(startMs, order, strength, dur)
}

/**
 * 카메라 펀치 스케일(1.0 = 원래 크기). 빠르게 부풀었다가 한 번 살짝 오므라들며 스프링처럼 제자리로 돌아온다.
 * 시작 전·종료 후·null 이면 1.0.
 */
fun cameraPunchScale(fx: CameraPunchFx?, nowMs: Long): Float {
    if (fx == null) return 1f
    val age = nowMs - fx.startMs
    if (age < 0L || age > fx.durationMs) return 1f
    val p = (age / fx.durationMs.toFloat()).coerceIn(0f, 1f)
    val wave = sin(p * Math.PI.toFloat() * 2.4f)
    val env = (1f - p) * (1f - p)
    return 1f + fx.strength * wave * env
}

/**
 * v16 폭발 폭죽: 4각 별빛 스파클(kind 6) + 각진 유리 슬리버(kind 7).
 *
 * - 4각 별빛은 반짝이며 사방으로 흩어지고 drag 로 속도가 감속한다. 3연쇄 이상은 일부가 무지갯빛이다.
 * - 유리 슬리버는 길쭉한 각진 결정 파편으로 빠르게 튀어 회전하며 drag 로 감속한다.
 * - 연쇄가 오를수록 개수·속도·크기가 커진다(결정적 난수 — 같은 시드면 같은 결과).
 */
fun spawnV16Sparkles(
    out: MutableList<ParticleFx>,
    coord: HexCoord,
    color: TileColor,
    bornMs: Long,
    rnd: Random,
    order: Int,
) {
    val (ux0, uy0) = coord.toPixel()
    val ux = ux0.toFloat()
    val uy = uy0.toFloat()
    val twoPi = (Math.PI * 2.0).toFloat()
    val tier = order.coerceIn(1, 5)
    val boost = 1f + 0.08f * (tier - 1)
    val palette = TileColor.entries

    // 1) 4각 별빛 스파클 (kind 6)
    val sparkCount = 6 + 2 * (tier - 1)
    for (i in 0 until sparkCount) {
        val ang = (i / sparkCount.toFloat()) * twoPi + (rnd.nextFloat() - 0.5f) * 0.5f
        val speed = (0.85f + rnd.nextFloat() * 1.45f) * boost
        out += ParticleFx(
            x0 = ux + (rnd.nextFloat() - 0.5f) * 0.16f,
            y0 = uy + (rnd.nextFloat() - 0.5f) * 0.16f,
            vx = cos(ang) * speed,
            vy = sin(ang) * speed - 0.45f * boost,
            size = 0.040f + rnd.nextFloat() * 0.036f,
            rot = rnd.nextFloat() * 360f,
            vr = (rnd.nextFloat() - 0.5f) * 200f,
            color = if (order >= 3 && i % 3 == 0) palette[(i + order) % palette.size] else color,
            kind = 6,
            bornMs = bornMs + rnd.nextInt(45).toLong(),
            lifeMs = 470L + rnd.nextInt(170),
            drag = 1.35f,
        )
    }

    // 2) 각진 유리 슬리버 (kind 7)
    val sliverCount = 4 + 2 * (tier - 1)
    for (i in 0 until sliverCount) {
        val ang = (i / sliverCount.toFloat()) * twoPi + (rnd.nextFloat() - 0.5f) * 0.7f
        val speed = (1.75f + rnd.nextFloat() * 1.55f) * boost
        out += ParticleFx(
            x0 = ux,
            y0 = uy,
            vx = cos(ang) * speed * 0.80f,
            vy = sin(ang) * speed * 0.80f - 0.95f * boost,
            size = (0.052f + rnd.nextFloat() * 0.052f) * boost,
            rot = rnd.nextFloat() * 360f,
            vr = (rnd.nextFloat() - 0.5f) * 900f,
            color = color,
            kind = 7,
            bornMs = bornMs,
            lifeMs = 450L + rnd.nextInt(110) + (order - 1).coerceAtMost(3) * 22L,
            drag = 2.1f,
        )
    }
}

internal fun easeOutCubicJuice(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    val inv = 1f - x
    return 1f - inv * inv * inv
}

internal fun easeInOutQuadJuice(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return if (x < 0.5f) {
        2f * x * x
    } else {
        val v = -2f * x + 2f
        1f - (v * v) / 2f
    }
}
