package com.glassterra.app.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import com.glassterra.app.meta.AchievementDef
import com.glassterra.app.meta.DailyClearOutcome
import com.glassterra.core.HexCoord
import com.glassterra.core.StageCleared
import com.glassterra.core.StageConfig
import com.glassterra.core.StageFailed
import com.glassterra.core.TileColor

/** 프레임마다 갱신되는 단조 시계(ms). 앰비언트 연출·흔들림·팝업 등장에 쓴다. */
class FrameClock {
    var nowMs by mutableLongStateOf(0L)
}

/** 보드 한 칸의 화면용 상태. */
data class CellView(val color: TileColor, val count: Int)

/** 거부(불가 칸 터치) 흔들림 피드백. 타임라인이 아니라 벽시계(clock.nowMs) 기준. */
data class ShakeFx(val kind: ShakeKind, val index: Int, val startMs: Long)

enum class ShakeKind { CELL, TRAY }

/** 폭발 파문(+1)이 from 칸에서 to 칸으로 날아가는 연출. 시간은 타임라인(tickMs) 기준. */
data class RippleFx(
    val fromIndex: Int,
    val toIndex: Int,
    val color: TileColor,
    val startMs: Long,
    val durationMs: Long,
)

/**
 * 폭발 파편/빛 입자. 좌표는 보드 단위 공간(칸 중심 거리 1 = 이웃 간 거리)이고
 * 속도는 단위/초, 중력은 그리기에서 더한다.
 */
data class ParticleFx(
    val x0: Float,
    val y0: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val rot: Float,
    val vr: Float,
    val color: TileColor,
    /** 0 = 유리 파편, 1 = 빛 입자, 2 = 꽃잎, 3 = 프리즘 별, 4 = 황금 스파크, 5 = 무지개 스파크, 6 = v16 별빛, 7 = v16 유리 슬리버 */
    val kind: Int,
    val bornMs: Long,
    val lifeMs: Long,
    /** v16: 공기 저항(1/초). 0 이면 등속, 클수록 빠르게 감속하며 흩어진다. */
    val drag: Float = 0f,
)

/** 플로팅 숫자 종류 — 점수(+100) 또는 폭발 파문 +1. */
const val FLOATER_KIND_SCORE = 0
const val FLOATER_KIND_PLUS_ONE = 1

/** 폭발 칸 위로 떠오르는 점수 숫자(+100, "+1" 등). */
data class FloaterFx(
    val text: String,
    val sub: String?,
    val cellIndex: Int,
    val color: TileColor,
    val startMs: Long,
    val kind: Int = FLOATER_KIND_SCORE,
)

/** 폭발 충격파 링: 폭발한 칸에서 바깥으로 퍼지는 빛의 고리 (v2.2 반투명 유리 굴절광). */
data class RingFx(
    val cellIndex: Int,
    val color: TileColor?,
    val startMs: Long,
    val durationMs: Long,
    /** 1 = 일반 폭발, 2 이상 = 연쇄 강조 */
    val strength: Int = 1,
)

/** 봉인된 유리 연출: 첫 폭발은 금이 가고([broken] = false), 두 번째에 빛으로 흩어지며 해제된다. */
data class SealFx(
    val cellIndex: Int,
    val startMs: Long,
    val broken: Boolean,
    val hpAfter: Int,
)

/** 태양꽃 발동 꽃잎·빛 기둥 연출. */
data class SunflowerFx(
    val cellIndex: Int,
    val startMs: Long,
    val durationMs: Long = 520L,
)

/** 프리즘 타일이 색으로 물드는 무지갯빛 연출. */
data class PrismFx(
    val cellIndex: Int,
    val color: TileColor,
    val startMs: Long,
    val durationMs: Long = 460L,
)

/** 가지치기 가위 연출: 은빛 가위질 두 번과 스택이 사라지는 잔상(Phase 3). */
data class ScissorsFx(
    val cellIndex: Int,
    val color: TileColor,
    val count: Int,
    val startMs: Long,
    val durationMs: Long = 420L,
)

/** 트레이 새로고침 연출: 트레이 패널 위로 스쳐 가는 은빛 쓸기 빛(Phase 3). */
data class RefreshFlashFx(
    val startMs: Long,
    val durationMs: Long = 460L,
)

/** 연쇄 시 화면 전체가 짧게 번쩍이는 빛. [order] 는 연쇄 순서(2 = 금빛/민트, 3 이상 = 무지개 프리즘). */
data class FlashFx(val startMs: Long, val durationMs: Long = 260L, val order: Int = 2)

/**
 * GLASS TERRA R2 — 폭발·연쇄 뒤 여운(afterglow) 타이밍.
 *
 * v16 은 시계 버그는 고쳤지만 타임라인이 끝나는 순간 `clearFx()` 가 파편·반짝임·콤보 말풍선을
 * 한꺼번에 지워, 연쇄가 ~0.2초 만에 사라지는 것처럼 보였다. R2 는 타임라인 종료 시 살아 있는
 * 연출만 스냅샷으로 넘겨 **입력을 막지 않은 채** 0.45~0.7초 동안 자연스럽게 잦아들게 한다.
 */
object AfterglowTiming {
    /** 타임라인이 끝난 뒤 남는 반짝임·파편·콤보 말풍선 여운(ms). */
    const val AFTERGLOW_MS = 640L
    /** 여운이 시작되는 순간 말풍선이 이미 보이는 진행도(0..1). */
    const val BUBBLE_START_IN = 0.5f
    /** 여운 동안 콤보 말풍선이 적어도 이만큼은 머문다(ms). */
    const val BUBBLE_MIN_LINGER_MS = 560L
}

/**
 * 타임라인 종료 순간의 연출 스냅샷 — [endTick] 에서 이어서 [startWallMs] 기준 벽시계로 그린다.
 * `busy` 는 이미 false 라 플레이어 입력을 막지 않는다.
 */
data class AfterglowFx(
    val id: Long,
    val endTick: Long,
    val startWallMs: Long,
    val particles: List<ParticleFx>,
    val floaters: List<FloaterFx>,
    val rings: List<RingFx>,
    val landingRings: List<LandingRingFx>,
    val comboBubble: ComboBubbleFx?,
    val flash: FlashFx?,
    val impactFlash: ImpactFlashFx? = null,
    val durationMs: Long = AfterglowTiming.AFTERGLOW_MS,
) {
    fun tickAt(nowWallMs: Long): Long = endTick + (nowWallMs - startWallMs).coerceAtLeast(0L)

    fun activeAt(nowWallMs: Long): Boolean {
        val el = nowWallMs - startWallMs
        return el in 0 until durationMs
    }

    /** 0..1 여운 진행도(질문 밖 → 0, 끝 → 1). */
    fun progressAt(nowWallMs: Long): Float =
        ((nowWallMs - startWallMs).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}

/** 타임라인 종료 시점에 아직 살아 있는 파편·반짝임·말풍선만 골라 여운 스냅샷을 만든다. */
fun buildAfterglow(
    id: Long,
    endTick: Long,
    startWallMs: Long,
    particles: List<ParticleFx>,
    floaters: List<FloaterFx>,
    rings: List<RingFx>,
    landingRings: List<LandingRingFx>,
    comboBubble: ComboBubbleFx?,
    flash: FlashFx?,
    impactFlash: ImpactFlashFx? = null,
    durationMs: Long = AfterglowTiming.AFTERGLOW_MS,
): AfterglowFx? {
    val liveParticles = particles.filter { endTick < it.bornMs + it.lifeMs }
    val liveFloaters = floaters.filter { f ->
        val life = if (f.kind == FLOATER_KIND_PLUS_ONE) 580L else 620L
        endTick < f.startMs + life
    }
    val liveRings = rings.filter { endTick < it.startMs + it.durationMs }
    val liveLandings = landingRings.filter { endTick < it.startMs + it.durationMs }
    // 콤보 말풍선: 이미 끝났으면 넘기지 않고, 살아 있으면 여운 시작 시점(50%)부터 다시 이어 서서히 사라진다.
    val bubble = comboBubble?.let { b ->
        if (endTick > b.startMs + b.durationMs) null
        else {
            val inDur = (b.durationMs * AfterglowTiming.BUBBLE_START_IN).toLong()
            b.copy(
                startMs = (endTick - inDur).coerceAtLeast(b.startMs),
                durationMs = maxOf(b.durationMs, inDur + maxOf(durationMs, AfterglowTiming.BUBBLE_MIN_LINGER_MS)),
            )
        }
    }
    val liveFlash = flash?.let { f ->
        if (endTick > f.startMs + f.durationMs) null
        else f.copy(durationMs = maxOf(f.durationMs, (endTick - f.startMs) + 300L))
    }
    val liveImpact = impactFlash?.takeIf { endTick < it.startMs + it.durationMs }
    if (liveParticles.isEmpty() && liveFloaters.isEmpty() && liveRings.isEmpty() && liveLandings.isEmpty() && bubble == null && liveFlash == null && liveImpact == null) return null
    return AfterglowFx(
        id = id,
        endTick = endTick,
        startWallMs = startWallMs,
        particles = liveParticles,
        floaters = liveFloaters,
        rings = liveRings,
        landingRings = liveLandings,
        comboBubble = bubble,
        flash = liveFlash,
        impactFlash = liveImpact,
        durationMs = durationMs,
    )
}

/** 스테이지 결과(클리어/실패) 팝업 데이터. */
sealed interface StageResult {
    val config: StageConfig

    data class Cleared(
        val data: StageCleared,
        override val config: StageConfig,
        val previousBest: Int,
        val newBest: Boolean,
        val firstClear: Boolean,
        /** 이 클리어로 온실 복원 단계가 올라갔으면 새 단계, 아니면 -1. */
        val restoredStep: Int = -1,
        /** 일일 도전 클리어 결과(일반 스테이지면 null). */
        val daily: DailyClearOutcome? = null,
        /** 일일 도전에서 오늘 이미 보상을 받았는지(재도전). */
        val dailyAlreadyCleared: Boolean = false,
        /** 이번 클리어로 새로 달성한 업적(Phase 4). */
        val newAchievements: List<AchievementDef> = emptyList(),
        /** 이 판에서 이어하기를 쓴 횟수(Phase 4). */
        val revivesUsed: Int = 0,
    ) : StageResult

    data class Failed(
        val data: StageFailed,
        override val config: StageConfig,
        /** 이번 실패로 새로 달성한 업적(Phase 4). */
        val newAchievements: List<AchievementDef> = emptyList(),
    ) : StageResult
}

/** 폭발 파편을 만들 때 쓰는 결정적 난수(재현 가능한 손맛). */
fun spawnExplosionParticles(
    out: MutableList<ParticleFx>,
    coord: HexCoord,
    color: TileColor,
    bornMs: Long,
    rnd: java.util.Random,
    order: Int = 1,
) {
    val (ux0, uy0) = coord.toPixel()
    val ux = ux0.toFloat()
    val uy = uy0.toFloat()
    val twoPi = (Math.PI * 2.0).toFloat()
    val boost = when {
        order >= 4 -> 1.35f
        order == 3 -> 1.22f
        order == 2 -> 1.12f
        else -> 1f
    }
    // 유리 파편: 사방으로 튀어 오르며 회전한다. 연쇄가 오를수록 속도·크기가 커진다 (v10: 개수·크기 강화).
    val shardCount = if (order >= 2) 18 else 14
    for (i in 0 until shardCount) {
        val ang = (i / shardCount.toFloat()) * twoPi + (rnd.nextFloat() - 0.5f) * 0.55f
        val speed = (1.55f + rnd.nextFloat() * 1.65f) * boost
        out += ParticleFx(
            x0 = ux,
            y0 = uy,
            vx = kotlin.math.cos(ang) * speed * 0.82f,
            vy = kotlin.math.sin(ang) * speed * 0.82f - 0.85f * boost,
            size = (0.062f + rnd.nextFloat() * 0.060f) * boost,
            rot = rnd.nextFloat() * 360f,
            vr = (rnd.nextFloat() - 0.5f) * 820f,
            color = color,
            kind = 0,
            bornMs = bornMs,
            lifeMs = (440L + rnd.nextInt(120)) + (order - 1).coerceAtMost(3) * 30L,
            drag = 1.85f,
        )
    }
    // 빛 입자: 더 가볍고 오래 반짝인다.
    val sparkCount = if (order >= 2) 16 else 12
    for (i in 0 until sparkCount) {
        val ang = rnd.nextFloat() * twoPi
        val speed = (0.35f + rnd.nextFloat() * 1.25f) * boost
        out += ParticleFx(
            x0 = ux + (rnd.nextFloat() - 0.5f) * 0.30f,
            y0 = uy + (rnd.nextFloat() - 0.5f) * 0.30f,
            vx = kotlin.math.cos(ang) * speed,
            vy = kotlin.math.sin(ang) * speed - 0.55f * boost,
            size = 0.026f + rnd.nextFloat() * 0.034f,
            rot = 0f,
            vr = 0f,
            color = color,
            kind = 1,
            bornMs = bornMs,
            lifeMs = 410L + rnd.nextInt(160),
            drag = 0.7f,
        )
    }
    // 연쇄 3 이상: 무지갯빛 프리즘 별가루(4각 별)가 한층 더 영롱하게 흩어진다.
    if (order >= 3) {
        val prismColors = TileColor.values()
        for (i in 0 until 8) {
            val ang = rnd.nextFloat() * twoPi
            val speed = 0.55f + rnd.nextFloat() * 0.90f
            out += ParticleFx(
                x0 = ux + (rnd.nextFloat() - 0.5f) * 0.25f,
                y0 = uy + (rnd.nextFloat() - 0.5f) * 0.25f,
                vx = kotlin.math.cos(ang) * speed,
                vy = kotlin.math.sin(ang) * speed - 0.45f,
                size = 0.026f + rnd.nextFloat() * 0.024f,
                rot = rnd.nextFloat() * 360f,
                vr = (rnd.nextFloat() - 0.5f) * 260f,
                color = prismColors[i % prismColors.size],
                kind = 3,
                bornMs = bornMs + 30 + rnd.nextInt(90).toLong(),
                lifeMs = 420L + rnd.nextInt(140),
                drag = 0.85f,
            )
        }
    }
}

/** 태양꽃 발동 꽃잎 파티클(따뜻한 금빛 꽃잎과 빛가루, v2.9 §5.2). */
fun spawnSunflowerPetals(
    out: MutableList<ParticleFx>,
    coord: HexCoord,
    bornMs: Long,
    rnd: java.util.Random,
) {
    val (ux0, uy0) = coord.toPixel()
    val ux = ux0.toFloat()
    val uy = uy0.toFloat()
    val twoPi = (Math.PI * 2.0).toFloat()
    for (i in 0 until 14) {
        val ang = (i / 14f) * twoPi + (rnd.nextFloat() - 0.5f) * 0.3f
        val speed = 0.75f + rnd.nextFloat() * 0.95f
        out += ParticleFx(
            x0 = ux,
            y0 = uy,
            vx = kotlin.math.cos(ang) * speed,
            vy = kotlin.math.sin(ang) * speed * 0.8f - 0.35f,
            size = 0.085f + rnd.nextFloat() * 0.05f,
            rot = rnd.nextFloat() * 360f,
            vr = (rnd.nextFloat() - 0.5f) * 420f,
            color = TileColor.GOLD,
            kind = 2, // 꽃잎
            bornMs = bornMs,
            lifeMs = 520L + rnd.nextInt(160),
        )
    }
    for (i in 0 until 8) {
        val ang = rnd.nextFloat() * twoPi
        val speed = 0.3f + rnd.nextFloat() * 0.7f
        out += ParticleFx(
            x0 = ux + (rnd.nextFloat() - 0.5f) * 0.35f,
            y0 = uy + (rnd.nextFloat() - 0.5f) * 0.35f,
            vx = kotlin.math.cos(ang) * speed,
            vy = kotlin.math.sin(ang) * speed - 0.8f,
            size = 0.03f + rnd.nextFloat() * 0.03f,
            rot = 0f,
            vr = 0f,
            color = TileColor.GOLD,
            kind = 1,
            bornMs = bornMs + 40,
            lifeMs = 420L + rnd.nextInt(160),
        )
    }
}

/** 프리즘 타일이 색으로 물들 때 퍼지는 무지갯빛 반짝임(v2.9 §5.1). */
fun spawnPrismSparkles(
    out: MutableList<ParticleFx>,
    coord: HexCoord,
    color: TileColor,
    bornMs: Long,
    rnd: java.util.Random,
) {
    val (ux0, uy0) = coord.toPixel()
    val ux = ux0.toFloat()
    val uy = uy0.toFloat()
    val twoPi = (Math.PI * 2.0).toFloat()
    for (i in 0 until 12) {
        val ang = (i / 12f) * twoPi + (rnd.nextFloat() - 0.5f) * 0.4f
        val speed = 0.45f + rnd.nextFloat() * 0.75f
        out += ParticleFx(
            x0 = ux,
            y0 = uy,
            vx = kotlin.math.cos(ang) * speed,
            vy = kotlin.math.sin(ang) * speed - 0.35f,
            size = 0.028f + rnd.nextFloat() * 0.03f,
            rot = rnd.nextFloat() * 360f,
            vr = (rnd.nextFloat() - 0.5f) * 300f,
            color = if (i % 3 == 0) TileColor.GOLD else color,
            kind = 3, // 프리즘 반짝임
            bornMs = bornMs + (rnd.nextInt(70)).toLong(),
            lifeMs = 420L + rnd.nextInt(180),
        )
    }
}
