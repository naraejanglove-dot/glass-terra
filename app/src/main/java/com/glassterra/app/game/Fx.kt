package com.glassterra.app.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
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
    /** 0 = 유리 파편, 1 = 빛 입자 */
    val kind: Int,
    val bornMs: Long,
    val lifeMs: Long,
)

/** 폭발 칸 위로 떠오르는 점수 숫자(+100, "2연쇄!" 등). */
data class FloaterFx(
    val text: String,
    val sub: String?,
    val cellIndex: Int,
    val color: TileColor,
    val startMs: Long,
)

/** 연쇄 묶음 강조 배너("3연쇄! +600"). */
data class ChainBannerFx(
    val burstSize: Int,
    val scoreGained: Int,
    val startMs: Long,
    val durationMs: Long,
)

/** 연쇄 시 화면 전체가 짧게 번쩍이는 빛. */
data class FlashFx(val startMs: Long, val durationMs: Long = 260L)

/** 스테이지 결과(클리어/실패) 팝업 데이터. */
sealed interface StageResult {
    val config: StageConfig

    data class Cleared(
        val data: StageCleared,
        override val config: StageConfig,
        val previousBest: Int,
        val newBest: Boolean,
        val firstClear: Boolean,
    ) : StageResult

    data class Failed(
        val data: StageFailed,
        override val config: StageConfig,
    ) : StageResult
}

/** 폭발 파편을 만들 때 쓰는 결정적 난수(재현 가능한 손맛). */
fun spawnExplosionParticles(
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
    // 유리 파편 10개: 사방으로 튀어 오르며 회전한다.
    for (i in 0 until 10) {
        val ang = (i / 10f) * twoPi + (rnd.nextFloat() - 0.5f) * 0.55f
        val speed = 1.55f + rnd.nextFloat() * 1.55f
        out += ParticleFx(
            x0 = ux,
            y0 = uy,
            vx = kotlin.math.cos(ang) * speed * 0.82f,
            vy = kotlin.math.sin(ang) * speed * 0.82f - 0.85f,
            size = 0.062f + rnd.nextFloat() * 0.055f,
            rot = rnd.nextFloat() * 360f,
            vr = (rnd.nextFloat() - 0.5f) * 760f,
            color = color,
            kind = 0,
            bornMs = bornMs,
            lifeMs = 290L + rnd.nextInt(70),
        )
    }
    // 빛 입자 8개: 더 가볍고 오래 반짝인다.
    for (i in 0 until 8) {
        val ang = rnd.nextFloat() * twoPi
        val speed = 0.35f + rnd.nextFloat() * 1.15f
        out += ParticleFx(
            x0 = ux + (rnd.nextFloat() - 0.5f) * 0.30f,
            y0 = uy + (rnd.nextFloat() - 0.5f) * 0.30f,
            vx = kotlin.math.cos(ang) * speed,
            vy = kotlin.math.sin(ang) * speed - 0.55f,
            size = 0.024f + rnd.nextFloat() * 0.032f,
            rot = 0f,
            vr = 0f,
            color = color,
            kind = 1,
            bornMs = bornMs,
            lifeMs = 250L + rnd.nextInt(130),
        )
    }
}
