package com.glassterra.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.glassterra.app.meta.Garden
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * GLASS TERRA v12 온실 화면 계산·연출 도우미.
 *
 * - [greenhouseStageHeightDp]: 온실 메인 무대를 화면 상당 비율(≥55%, 최소 380dp)로 키운다.
 * - [growToastText] · [wateringSubText]: 물 주기 토스트와 컴팩트한 1줄 부제 문구.
 * - [drawWateringFx]: 물 주기 인터랙션 — 물방울 낙하 + 화분 주변 금빛 성장 반짝임.
 *
 * 순수 계산은 JUnit(`GreenhouseFxTest`)으로 검증한다.
 */
object GreenhouseLayout {
    /** 온실 무대 최소 높이(dp). */
    const val STAGE_MIN_DP = 380
    /** 온실 무대 최대 높이(dp) — 아주 큰 태블릿에서도 지나치게 커지지 않게. */
    const val STAGE_MAX_DP = 640
    /** 화면 높이 대비 온실 무대 비율. */
    const val STAGE_SCREEN_FRACTION = 0.56f
    /** 요구 사양: 온실 무대는 화면 높이의 55% 이상. */
    const val STAGE_MIN_SCREEN_FRACTION = 0.55f
}

/** 화면 높이(dp)에 맞춘 온실 메인 무대 높이(dp) — 화면의 56%, 최소 380dp. */
fun greenhouseStageHeightDp(screenHeightDp: Int): Int {
    val scaled = (screenHeightDp * GreenhouseLayout.STAGE_SCREEN_FRACTION).roundToInt()
    return scaled.coerceIn(GreenhouseLayout.STAGE_MIN_DP, GreenhouseLayout.STAGE_MAX_DP)
}

/** 확장된 온실 무대 안 화분 하나의 높이(dp). 선택된 화분은 살짝 더 크게. */
fun greenhousePlantHeightDp(stageHeightDp: Int, selected: Boolean): Int {
    val base = (stageHeightDp * 0.42f).roundToInt()
    return if (selected) (base + 20).coerceIn(156, 224) else base.coerceIn(136, 205)
}

/** 물 주기로 [reachedStage] 단계가 됐을 때 보여 주는 토스트 문구. */
fun growToastText(reachedStage: Int): String = when (reachedStage) {
    1 -> "새싹으로 자랐어요! 🌱"
    2 -> "봉오리로 자랐어요! 🌿"
    3 -> "활짝 피었어요! 🌺"
    else -> "씨앗이 깨어났어요! 🌱"
}

/**
 * 물 주기 버튼 부제 — 부족할 때도 2줄로 넘치지 않게 컴팩트한 1줄 문구로 정리한다.
 * 예: `물방울 부족 25/30 · 퍼즐에서 모으기`
 */
fun wateringSubText(canGrow: Boolean, droplets: Int, cost: Int, currentStage: Int, nextStage: Int): String =
    if (canGrow) {
        "${Garden.stageName(currentStage)} → ${Garden.stageName(nextStage)} 로 자라요"
    } else {
        "물방울 부족 $droplets/$cost · 퍼즐에서 모으기"
    }

/** R2.1 P2: 온실 상단 한 줄 바(복원 진행 띠 + 꾸미기 버튼) 폭 계산용 상수. */
object GreenhouseTopBarLayout {
    /** 바깥 한 줄 Row 좌우 padding(10dp × 2). */
    const val ROW_PADDING_H_DP = 20f
    /** 복원 띠 ↔ 꾸미기 버튼 간격. */
    const val ROW_GAP_DP = 6f
    /** 복원 띠 안쪽 좌우 padding(9 + 10). */
    const val STRIP_PADDING_H_DP = 19f
    /** 진행 막대 4칸 묶음 폭(13dp × 4 + 3dp × 3). */
    const val STRIP_BARS_DP = 61f
    /** 복원 띠 안 막대 ↔ 글자 간격. */
    const val STRIP_INNER_GAP_DP = 6f
    /** 꾸미기 버튼: 아이콘 15 + 간격 5 + 간격 4 + 좌우 padding 17. */
    const val DECO_FIXED_DP = 41f
    /** 꾸미기 버튼 `n/4` 배지 좌우 padding(5dp × 2). */
    const val DECO_BADGE_PADDING_H_DP = 10f
    const val DECO_LABEL = "꾸미기"
    const val DECO_FONT_SP = 11.5f
    const val DECO_BADGE_FONT_SP = 8.5f
    const val STRIP_NAME_FONT_SP = 9.5f
    const val STRIP_NEXT_FONT_SP = 9f
}

/**
 * R2.1 P2: 화면 폭·글꼴 배율에서 복원 진행 띠의 글자 영역이 쓸 수 있는 가로 폭(dp).
 * 꾸미기 버튼은 고정 폭(글자 배율만큼만 커짐)으로 먼저 가져가고, 나머지를 복원 띠가 weight(1f)로 갖는다.
 */
fun greenhouseRestoreTextAvailDp(screenWidthDp: Int, fontScale: Float, decoBadge: String = "0/4"): Float {
    val decoWidth = with(GreenhouseTopBarLayout) {
        DECO_FIXED_DP +
            estimatedTextWidthDp(DECO_LABEL, DECO_FONT_SP * fontScale) +
            estimatedTextWidthDp(decoBadge, DECO_BADGE_FONT_SP * fontScale) + DECO_BADGE_PADDING_H_DP
    }
    return screenWidthDp - GreenhouseTopBarLayout.ROW_PADDING_H_DP - GreenhouseTopBarLayout.ROW_GAP_DP -
        decoWidth - GreenhouseTopBarLayout.STRIP_PADDING_H_DP - GreenhouseTopBarLayout.STRIP_BARS_DP -
        GreenhouseTopBarLayout.STRIP_INNER_GAP_DP
}

/** 물 주기 이펙트 타이밍(ms)과 개수. */
object WateringFxTiming {
    /** 물방울 낙하 + 금빛 성장 반짝임 지속(ms). */
    const val DURATION_MS = 1500L
    /** 토스트/배너가 머무는 시간(ms). */
    const val TOAST_MS = 2000L
    const val DROPLET_COUNT = 14
    const val SPARK_COUNT = 18
}

/** 물방울 하나의 결정적 배치(테스트 가능한 순수 값). */
data class WaterDropletSpec(
    /** 전체 이펙트 중 낙하 시작 시점(0..0.40). */
    val delayFraction: Float,
    /** 화분 중심 기준 좌우 위치(-0.5..0.5). */
    val xFraction: Float,
    /** 크기 배율(0.75..1.25). */
    val size: Float,
)

/** i번째 물방울의 결정적 배치 — 난수 없이 늘 같은 모양으로 떨어진다. */
fun waterDropletSpec(i: Int, count: Int = WateringFxTiming.DROPLET_COUNT): WaterDropletSpec {
    val n = count.coerceAtLeast(1)
    val k = i.coerceAtLeast(0)
    // 황금각으로 고르게 흩어지되 x 는 -0.5..0.5 로 정규화
    val frac = ((k * 0.618033f) % 1f)
    val x = (frac - 0.5f).coerceIn(-0.5f, 0.5f)
    val delay = (k % 7) / 7f * 0.34f + (k / n) * 0.06f
    val size = 0.78f + 0.44f * ((k * 5) % 4) / 3f
    return WaterDropletSpec(delayFraction = delay.coerceIn(0f, 0.40f), xFraction = x, size = size)
}

/**
 * [nowMs] 시점의 물 주기 이펙트 진행도(0..1). 시작 전·종료 후에는 -1.
 */
fun wateringFxProgress(startMs: Long, nowMs: Long, durationMs: Long = WateringFxTiming.DURATION_MS): Float {
    val age = nowMs - startMs
    if (startMs <= 0L || age < 0L || age > durationMs) return -1f
    return (age / durationMs.toFloat()).coerceIn(0f, 1f)
}

/** 토스트 페이드 알파: 앞 12% 켜지고 마지막 20% 사라진다. */
fun growToastAlpha(elapsedMs: Long, totalMs: Long = WateringFxTiming.TOAST_MS): Float {
    if (elapsedMs < 0L || elapsedMs > totalMs) return 0f
    val p = elapsedMs / totalMs.toFloat()
    val fadeIn = (p / 0.12f).coerceIn(0f, 1f)
    val fadeOut = ((1f - p) / 0.20f).coerceIn(0f, 1f)
    return (fadeIn * fadeOut).coerceIn(0f, 1f)
}

/**
 * 물 주기 인터랙션 이펙트를 그린다 — 온실 장면 Canvas 위에서 호출.
 *
 * 1) 물방울이 위에서 화분 주변으로 또각또각 떨어진다(꼬리가 달린 물방울 + 착지 물튀김 타원).
 * 2) 화분 주변에서 금빛 성장 반짝임(4각 별 + Plus 가산광 글로)이 퍼져 오르고 금빛 고리가 번진다.
 *
 * @param progress [wateringFxProgress] 값(0..1)
 * @param centerX 화분 중심 x(px)
 * @param topY 물방울이 떨어지기 시작하는 높이(px)
 * @param potY 화분 흙 표면 높이(px)
 * @param plantHalfW 화분 주변 반짝임 반경 기준(px)
 * @param accent 온실 포인트 색(금빛과 섞어 쓴다)
 * @param ambient 초 단위 시간(반짝임 위상)
 */
fun DrawScope.drawWateringFx(
    progress: Float,
    centerX: Float,
    topY: Float,
    potY: Float,
    plantHalfW: Float,
    accent: Color = Sunlit.Brass,
    ambient: Float = 0f,
) {
    if (progress < 0f || progress > 1f) return
    val p = progress
    val dropColor = Color(0xFF7CD8FF)
    val dropLight = Color(0xFFE4F8FF)
    val gold = Color(0xFFFFD772)
    val goldLight = Color(0xFFFFF3C0)

    // ---- 1) 물방울 낙하 + 착지 물튀김 ----
    val fallFrac = 0.26f
    val splashFrac = 0.12f
    for (i in 0 until WateringFxTiming.DROPLET_COUNT) {
        val spec = waterDropletSpec(i)
        val start = spec.delayFraction * 0.55f
        val local = (p - start) / fallFrac
        val potX = centerX + spec.xFraction * plantHalfW * 1.5f
        val surfaceY = potY + (spec.xFraction * 0.20f + 0.5f) * plantHalfW * 0.10f
        if (local in 0f..1f) {
            // 중력 가속하며 떨어지는 꼬리 달린 물방울
            val e = local * local
            val x = potX + sin(local * 5.2f + i * 1.7f) * 2.2.dp.toPx()
            val y = topY + (surfaceY - topY) * e
            val s = 3.6.dp.toPx() * spec.size
            val a = (1f - local * local * local).coerceIn(0f, 1f)
            // 꼬리
            val tail = Path().apply {
                moveTo(x, y - s * 2.4f)
                quadraticBezierTo(x + s * 0.62f, y - s * 0.7f, x + s * 0.52f, y)
                lineTo(x - s * 0.52f, y)
                quadraticBezierTo(x - s * 0.62f, y - s * 0.7f, x, y - s * 2.4f)
                close()
            }
            drawPath(
                path = tail,
                brush = Brush.verticalGradient(
                    colors = listOf(dropLight.copy(alpha = 0.70f * a), dropColor.copy(alpha = 0.95f * a)),
                    startY = y - s * 2.4f,
                    endY = y + s * 0.4f,
                ),
            )
            drawCircle(dropLight.copy(alpha = 0.5f * a), radius = s * 0.9f, center = Offset(x, y - s * 0.4f), blendMode = BlendMode.Plus)
            drawCircle(Color.White.copy(alpha = 0.90f * a), radius = s * 0.22f, center = Offset(x - s * 0.20f, y - s * 0.55f))
        } else {
            // 착지: 퍼지는 물튀김 타원 + 작은 방울 두 알
            val q = ((p - start - fallFrac) / splashFrac)
            if (q in 0f..1f) {
                val r = 4.dp.toPx() + 10.dp.toPx() * q
                val sa = (1f - q).coerceIn(0f, 1f)
                drawOval(
                    color = dropColor.copy(alpha = 0.80f * sa),
                    topLeft = Offset(potX - r, surfaceY - r * 0.34f),
                    size = Size(r * 2f, r * 0.68f),
                    style = Stroke(width = 1.6.dp.toPx() * sa + 0.6f),
                )
                for (k in -1..1 step 2) {
                    val sx = potX + k * r * 0.9f
                    val sy = surfaceY - (6.dp.toPx() * q + (if (k > 0) 0f else 2.dp.toPx()))
                    drawCircle(dropLight.copy(alpha = 0.85f * sa), radius = 1.5.dp.toPx() * sa, center = Offset(sx, sy))
                }
            }
        }
    }

    // ---- 2) 화분 주변 금빛 성장 반짝임 ----
    val growStart = 0.10f
    if (p > growStart) {
        val gp = ((p - growStart) / (1f - growStart)).coerceIn(0f, 1f)
        val fade = (1f - gp).coerceIn(0f, 1f)
        val growCenter = Offset(centerX, potY - plantHalfW * 0.55f)
        val ease = 1f - (1f - gp) * (1f - gp) * (1f - gp)

        // 화분을 감싸며 퍼지는 금빛 고리 (Plus 가산광) — R2.1 P3: 식물 형태를 가리지 않도록 알파·두께 완화
        val ringR = plantHalfW * (0.45f + 1.15f * ease)
        drawCircle(
            color = gold.copy(alpha = 0.35f * fade),
            radius = ringR,
            center = growCenter,
            style = Stroke(width = 1.9.dp.toPx() * fade + 0.8f),
            blendMode = BlendMode.Plus,
        )
        drawCircle(
            color = accent.copy(alpha = 0.25f * fade),
            radius = ringR * 0.72f,
            center = growCenter,
            style = Stroke(width = 1.3.dp.toPx() * fade + 0.6f),
            blendMode = BlendMode.Plus,
        )

        // 금빛 4각 별 반짝임이 식물 바깥 고리에서 위로 떠오른다 (R2.1 P3: 시작 반경 하한 상향 · 크기/알파 축소)
        for (i in 0 until WateringFxTiming.SPARK_COUNT) {
            val ang = i * 2.399963f + 0.4f
            val spreadR = plantHalfW * (1.00f + 0.70f * ease) * (0.80f + 0.30f * ((i % 5) / 4f))
            val px = growCenter.x + cos(ang) * spreadR
            val py = growCenter.y + sin(ang) * spreadR * 0.78f - plantHalfW * 0.55f * ease
            val tw = 0.6f + 0.4f * sin(ambient * 8f + i * 1.3f)
            val baseR = (3.6f + 2.4f * ((i % 4) / 3f)) * density * (0.65f + 0.55f * tw)
            val a = fade * (0.65f + 0.35f * tw)
            // 가산광 글로
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(gold.copy(alpha = 0.28f * a), Color.Transparent),
                    center = Offset(px, py),
                    radius = baseR * 2.8f,
                ),
                radius = baseR * 2.8f,
                center = Offset(px, py),
                blendMode = BlendMode.Plus,
            )
            // 4각 별 + 작은 대각 별
            rotate(degrees = ambient * 40f * (if (i % 2 == 0) 1f else -1f) + i * 37f, pivot = Offset(px, py)) {
                drawPath(
                    path = starPath(Offset(px, py), baseR * 1.9f, baseR * 0.42f, points = 4, rotationDeg = 0f),
                    color = goldLight.copy(alpha = a * 0.82f),
                    blendMode = BlendMode.Plus,
                )
                drawPath(
                    path = starPath(Offset(px, py), baseR * 1.25f, baseR * 0.24f, points = 4, rotationDeg = 45f),
                    color = gold.copy(alpha = a * 0.72f),
                    blendMode = BlendMode.Plus,
                )
            }
            drawCircle(Color.White.copy(alpha = a * 0.60f), radius = baseR * 0.36f, center = Offset(px, py))
        }

        // 위로 천천히 떠오르는 금빛 가루 (R2.1 P3: 알파 축소)
        for (i in 0 until 10) {
            val ph = ((gp * (0.9f + 0.15f * (i % 3)) + i * 0.137f) % 1f)
            val px = centerX + sin(i * 2.1f + ambient * 0.8f) * plantHalfW * 0.85f
            val py = potY - plantHalfW * (0.20f + 1.15f * ph)
            val sa = sin(ph * Math.PI.toFloat()).coerceIn(0f, 1f) * (0.85f - 0.35f * gp)
            drawCircle(goldLight.copy(alpha = 0.42f * sa), radius = 2.2.dp.toPx() * (0.7f + 0.4f * (i % 3)), center = Offset(px, py), blendMode = BlendMode.Plus)
            drawCircle(Color.White.copy(alpha = 0.50f * sa), radius = 1.1.dp.toPx(), center = Offset(px, py))
        }
    }
}
