package com.glassterra.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.glassterra.app.game.FLOATER_KIND_PLUS_ONE
import com.glassterra.app.game.FrameClock
import com.glassterra.app.game.ParticleFx
import com.glassterra.app.game.GameSession
import com.glassterra.app.game.ImpactFlashFx
import com.glassterra.app.game.LandingRingFx
import com.glassterra.app.game.RingFx
import com.glassterra.app.game.ShakeKind
import com.glassterra.app.game.impactFlashVisual
import com.glassterra.app.game.landingRingVisual
import com.glassterra.app.game.springGlow
import com.glassterra.app.game.springScale
import com.glassterra.core.Board
import com.glassterra.core.TileColor
import com.glassterra.core.TrayTile
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * 30칸 육각 보드 단일 Canvas.
 *
 * 그리는 순서: 앰비언트 빛 → 유리 보드 프레임 → 칸 바닥 → 유리 타일(스택) → 봉인된 유리 테두리 →
 * 선택/태양꽃/드래그 호버 하이라이트와 미리보기 → 폭발 충격파 링 → 연쇄 번쩍임 → 파문 →
 * 태양꽃·프리즘 발동 → 파편·빛 입자 → 균열 → 떠오르는 점수 → 연쇄 배너 → 거부 흔들림.
 */
@Composable
fun BoardCanvas(
    session: GameSession,
    clock: FrameClock,
    modifier: Modifier = Modifier,
    drag: DragState? = null,
    onLocated: (LayoutCoordinates) -> Unit = {},
) {
    // v14: 타일·빈 칸 스프라이트 캐시 — 프레임 루프에서 Path·Gradient·클립을 걷어 낸다.
    val spriteCache = remember { BoardSpriteCache() }
    Spacer(
        modifier = modifier
            .onGloballyPositioned { onLocated(it) }
            .clipToBounds()
            .pointerInput(session) {
                detectTapGestures { off ->
                    val g = BoardGeom.of(size.width.toFloat(), size.height.toFloat())
                    val idx = g.hit(off)
                    if (idx >= 0) session.onCellTap(idx) else session.onBackgroundTap()
                }
            }
            // v14: 치수·보드 기하(중심점·육각 Path·라디얼 브러시)는 사이즈가 바뀔 때만 한 번 만들고
            // 프레임 루프(onDrawBehind)에서는 캐시만 읽는다.
            .drawWithCache {
                val g = BoardGeom.of(size.width, size.height)
                val n = Board.COORDS.size
                val centers = Array(n) { g.center(it) }
                val hex0945 = Array(n) { hexPath(centers[it], g.r * 0.945f) }
                val hex095 = Array(n) { hexPath(centers[it], g.r * 0.95f) }
                val hex0955 = Array(n) { hexPath(centers[it], g.r * 0.955f) }
                val hex0960 = Array(n) { hexPath(centers[it], g.r * 0.960f) }
                val hex090 = Array(n) { hexPath(centers[it], g.r * 0.90f) }
                val hex088 = Array(n) { hexPath(centers[it], g.r * 0.88f) }
                val ambientBrush = Brush.radialGradient(
                    colors = listOf(Color(0x66FFFFFF), Color(0x2E9BE8D2), Color.Transparent),
                    center = Offset(g.cx, g.cy),
                    radius = g.s * 4.9f,
                )
                val glintBrush = Brush.linearGradient(
                    colors = listOf(Color(0x40FFF3C8), Color(0x1AFFF3C8), Color.Transparent),
                    start = Offset(0f, g.cy - g.s * 3.4f),
                    end = Offset(g.s * 1.0f, g.cy - g.s * 0.2f),
                )
                val rainbow = listOf(
                    Color(0xFFFFA8C8), Color(0xFFFFD98A), Color(0xFFB8FFD8),
                    Color(0xFF9BE8FF), Color(0xFFB8B3FF), Color(0xFFF2A8FF),
                )
                // 파편·부챗살 Path 재사용 버퍼
                val shardPath = Path()
                val facetPath = Path()
                val beamPath = Path()
                onDrawBehind {
                    val now = clock.nowMs
                    val tick = session.tickMs
                    val ambient = now / 1000f
                    val twoPi = (Math.PI * 2.0).toFloat()

                    drawBoardAmbient(g, ambient, ambientBrush, glintBrush)
                    drawBoardFrame(g)

        val selTile = if (session.selectingSunflower || session.selectingScissors) null else session.selectedTile()
        val selColor = selTile?.color
        val selPrism = selTile?.isPrism == true
        val sunflowerMode = session.selectingSunflower
        val scissorsMode = session.selectingScissors
        val scissorTargetIndex = session.scissorTarget ?: -1
        val shake = session.cellShake
        val dragInner = drag?.takeIf { it.active }

            // ---- 칸 바닥 + 유리 타일 + 봉인 프레임 ----
            for (i in Board.COORDS.indices) {
                val center = centers[i]
                var sx = 0f
                if (shake != null && shake.kind == ShakeKind.CELL && shake.index == i) {
                    val el = (now - shake.startMs) / 1000f
                    if (el in 0f..0.36f) {
                        sx = sin(el * twoPi * 14f) * g.r * 0.17f * (1f - el / 0.36f)
                    }
                }
                translate(left = sx, top = 0f) {
                    val cell = session.cells.getOrNull(i)
                    // v10: 빈 칸은 기본 보드 상태를 유지한다 — 같은 색 타일이 놓인 유효 칸만 은은하게 강조
                    // (빈 칸은 드래그 중 손가락이 올라간 호버 칸만 밝게 빛난다)
                    val emphasized = (selColor != null && cell != null && cell.color == selColor) ||
                        (selPrism && !session.busy && cell != null) || (sunflowerMode && session.isSunflowerTarget(i)) ||
                        (scissorsMode && session.isScissorsTarget(i))
                    drawCachedCellBase(spriteCache, center, g.r, emphasized = emphasized, ambient = ambient + i * 0.31f)

                    if (cell != null) {
                        var scale = 1f
                        var glow = 0f
                        // v16 착지·합체·폭발 파문 +1 스프링: 1.0 → 1.18 → 0.94 → 1.0 으로 톡 튀며 자리 잡는다.
                        val pop = session.pops[i]
                        if (pop != null) {
                            val el = tick - pop.startMs
                            scale = springScale(el, pop.kind)
                            glow = maxOf(glow, springGlow(el, pop.kind))
                        }
                        if (selColor != null && cell.color == selColor) {
                            glow = maxOf(glow, 0.42f + 0.32f * sin(ambient * 6f + i * 0.5f))
                        }
                        drawCachedGem(
                            cache = spriteCache,
                            center = center,
                            r = g.r,
                            color = cell.color,
                            count = cell.count,
                            scale = scale,
                            glow = glow,
                            ambient = ambient,
                        )
                    }
                    // 봉인된 유리: 아직 깨지지 않은 칸 테두리와 내구도
                    val hp = session.seals.getOrNull(i) ?: 0
                    if (hp > 0) drawSealFrame(center, g.r, hp, ambient)
                }
            }

            // ---- 선택한 타일 / 태양꽃 모드 / 드래그 호버 하이라이트 ----
            val pulse = 0.5f + 0.5f * sin(ambient * 5.2f)
            val ringW = 2.2.dp.toPx()
            if (selTile != null) {
                if (selPrism) {
                    // 프리즘 선택: 타일이 놓인 칸에 무지갯빛 스펙트럼 링 (v2.9 §5.1) — 빈 칸은 기본 상태 유지
                    for (i in Board.COORDS.indices) {
                        session.cells.getOrNull(i) ?: continue
                        val center = centers[i]
                        drawPath(
                            path = hex0945[i],
                            brush = Brush.linearGradient(
                                colors = rainbow,
                                start = Offset(center.x - g.r, center.y - g.r),
                                end = Offset(center.x + g.r, center.y + g.r),
                            ),
                            alpha = 0.45f + 0.45f * pulse,
                            style = Stroke(width = ringW),
                        )
                    }
                } else if (selColor != null) {
                    val pal = selColor.palette()
                    for (i in Board.COORDS.indices) {
                        // v10: 빈 칸 25곳의 빛나는 테두리를 없앴다 — 빈 칸은 기본 보드 상태를 유지하고,
                        // 드래그 중 손가락이 올라간 호버 칸만 아래에서 밝게 빛난다(탭 플레이도 빈 칸은 과하게 빛나지 않음).
                        val cell = session.cells.getOrNull(i) ?: continue
                        val center = centers[i]
                        if (cell.color == selColor) {
                            // 같은 색 타일이 놓인 유효 칸: 기존처럼 깔끔한 링 + "+1" 안내
                            drawPath(
                                path = hex0945[i],
                                color = Color.White.copy(alpha = 0.70f + 0.25f * pulse),
                                style = Stroke(width = ringW * 2.0f),
                            )
                            drawPath(
                                path = hex0945[i],
                                color = pal.main.copy(alpha = 0.62f + 0.30f * pulse),
                                style = Stroke(width = ringW * 1.15f),
                            )
                            drawOutlinedText(
                                text = "+1",
                                cx = center.x - g.r * 0.34f,
                                cy = center.y - g.r * 0.46f,
                                sizePx = g.r * 0.30f,
                                fill = Color.White.copy(alpha = 0.92f),
                                strokeWidthPx = g.r * 0.08f,
                            )
                        } else {
                            drawPath(
                                path = hex095[i],
                                color = R2.FrostShade.copy(alpha = 0.34f),
                            )
                        }
                    }
                }
            }
            if (sunflowerMode) {
                // 태양꽃 대상 선택 모드: 봉인되지 않은 스택 칸만 따뜻한 금빛 링으로, 나머지는 어둡게
                for (i in Board.COORDS.indices) {
                    if (session.isSunflowerTarget(i)) {
                        drawPath(hex088[i], color = GT.Gold.copy(alpha = 0.10f + 0.08f * pulse))
                        drawPath(
                            path = hex0955[i],
                            color = GT.GoldLight.copy(alpha = 0.55f + 0.40f * pulse),
                            style = Stroke(width = ringW * 1.15f),
                        )
                    } else {
                        drawPath(hex095[i], color = R2.FrostShade.copy(alpha = 0.40f))
                    }
                }
            }
            if (scissorsMode) {
                // 가위 대상 선택 모드: 봉인되지 않은 스택 칸만 은빛 링으로, 나머지는 어둡게(Phase 3)
                for (i in Board.COORDS.indices) {
                    val center = centers[i]
                    if (session.isScissorsTarget(i)) {
                        val targeted = i == scissorTargetIndex
                        drawPath(
                            hex088[i],
                            color = Color(0xFFD8F4FF).copy(alpha = if (targeted) 0.20f else 0.08f + 0.06f * pulse),
                        )
                        drawPath(
                            path = hex0955[i],
                            color = if (targeted) Color.White.copy(alpha = 0.85f + 0.15f * pulse)
                            else Color(0xFFC6EEFF).copy(alpha = 0.55f + 0.40f * pulse),
                            style = Stroke(width = ringW * (if (targeted) 1.6f else 1.15f)),
                        )
                        if (targeted) {
                            // 가위질 X자 미리보기 + "정리" 표시
                            val d = g.r * 0.42f
                            drawLine(
                                color = Color(0xFFFFFFFFFF).copy(alpha = 0.85f),
                                start = Offset(center.x - d, center.y - d),
                                end = Offset(center.x + d, center.y + d),
                                strokeWidth = g.r * 0.10f,
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                color = Color(0xFFC6EEFF).copy(alpha = 0.85f),
                                start = Offset(center.x + d, center.y - d),
                                end = Offset(center.x - d, center.y + d),
                                strokeWidth = g.r * 0.10f,
                                cap = StrokeCap.Round,
                            )
                        }
                    } else {
                        drawPath(hex095[i], color = R2.FrostShade.copy(alpha = 0.40f))
                    }
                }
            }
            if (dragInner != null) {
                val hi = dragInner.hoverIndex
                if (hi in Board.COORDS.indices) {
                    val center = centers[hi]
                    val tile = dragInner.tile
                    val cell = session.cells.getOrNull(hi)
                    if (dragInner.hoverValid && tile != null) {
                        // 유효한 호버: 밝은 링 + 칸 안 미리보기(고스트 타일이 칸에 앉을 모습)
                        // v10: 드래그 중 손가락이 올라간 칸만 가산광(Plus) 빛무리로 환하게 빛난다
                        val col = if (tile.isPrism) Color(0xFFFFF3C8) else cell?.color?.palette()?.light ?: tile.color!!.palette().light
                        val hoverCol = if (tile.isPrism) Color(0xFFFFF3C8) else cell?.color?.palette()?.glow ?: tile.color!!.palette().glow
                        val hoverPulse = 0.5f + 0.5f * sin(ambient * 6.5f)
                        val haloR = g.r * 1.40f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    hoverCol.copy(alpha = 0.44f + 0.16f * hoverPulse),
                                    hoverCol.copy(alpha = 0.16f),
                                    Color.Transparent,
                                ),
                                center = center,
                                radius = haloR,
                            ),
                            radius = haloR,
                            center = center,
                            blendMode = BlendMode.Plus,
                        )
                        drawPath(hex090[hi], color = col.copy(alpha = 0.22f + 0.12f * hoverPulse))
                        drawPath(
                            path = hex0960[hi],
                            color = col.copy(alpha = 0.40f + 0.28f * hoverPulse),
                            style = Stroke(width = ringW * 2.4f),
                            blendMode = BlendMode.Plus,
                        )
                        drawPath(
                            path = hex0945[hi],
                            color = Color.White.copy(alpha = 0.72f + 0.28f * hoverPulse),
                            style = Stroke(width = ringW * 1.35f),
                        )
                        if (tile.isPrism) {
                            drawCachedPrism(
                                cache = spriteCache,
                                center = center,
                                r = g.r,
                                scale = 0.92f,
                                alpha = 0.62f,
                                glow = 0.35f,
                                ambient = ambient,
                            )
                        } else {
                            val previewColor = cell?.color ?: tile.color!!
                            drawCachedGem(
                                cache = spriteCache,
                                center = center,
                                r = g.r,
                                color = previewColor,
                                count = (cell?.count ?: 0) + 1,
                                scale = 0.92f,
                                alpha = 0.62f,
                                glow = 0.35f,
                                ambient = ambient,
                            )
                        }
                    } else {
                        // 놓을 수 없는 칸: 붉은 경고 링
                        drawPath(
                            path = hex0945[hi],
                            color = GT.Warning.copy(alpha = 0.60f + 0.30f * pulse),
                            style = Stroke(width = ringW * 1.2f),
                        )
                    }
                }
            }

        // ---- v16 착지·합체·+1 물결 링 (타일 위에 은은하게 퍼진다) ----
        for (lr in session.landingRings) {
            drawLandingRingFx(g, lr, tick)
        }

        // ---- v16 10개 폭발 순간 임팩트 플래시 (연쇄가 오를수록 더 강하게 번쩍) ----
        session.impactFlash?.let { fl ->
            drawImpactFlashFx(g, fl, tick)
        }

        // ---- 연쇄 순간 화면 번짐 + 유리 프리즘 빛 번짐 ----
        session.flash?.let { fl ->
            val p = (tick - fl.startMs) / fl.durationMs.toFloat()
            if (p in 0f..1f) {
                // v12: 연쇄가 길수록 보드 가운데 프리즘 빛 번짐이 조금 더 강해진다.
                // R2.1 P4: 화면 전체 번짐은 타일 숫자를 덮지 않도록 알파·두께를 25~30% 완화한다.
                val chainBoost = 1f + 0.12f * (fl.order - 2).coerceIn(0, 3)
                val a = (1f - p) * (1f - p) * 0.28f * chainBoost
                val c = Offset(g.cx, g.cy)
                val rad = g.s * 4.2f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFF3D0).copy(alpha = a),
                            Color(0xFFFFE08A).copy(alpha = a * 0.26f),
                            Color.Transparent,
                        ),
                        center = c,
                        radius = rad,
                    ),
                    radius = rad,
                    center = c,
                    blendMode = BlendMode.Plus,
                )
                // 프리즘 무지갯빛 고리 — 연쇄 순간 유리 굴절광이 사방으로 번진다
                val ringR = rad * (0.35f + 0.45f * easeOutCubic(p))
                val flashSpin = (tick - fl.startMs) * 0.12f
                rotate(degrees = flashSpin, pivot = c) {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = rainbow.map { it.copy(alpha = 0.48f * (1f - p)) } + rainbow.first().copy(alpha = 0.48f * (1f - p)),
                            center = c,
                        ),
                        radius = ringR,
                        center = c,
                        style = Stroke(width = g.r * 0.17f * (1f - p) + 1f),
                        blendMode = BlendMode.Plus,
                    )
                }
                drawCircle(
                    color = Color.White.copy(alpha = 0.32f * (1f - p)),
                    radius = ringR * 0.86f,
                    center = c,
                    style = Stroke(width = g.r * 0.055f * (1f - p) + 1f),
                    blendMode = BlendMode.Plus,
                )
                // 꼭대기 4각 별 섬광
                val flashStar = g.r * 0.78f * (0.6f + 0.6f * (1f - p))
                drawStarFx(c, flashStar, flashStar * 0.12f, Color.White.copy(alpha = 0.38f * (1f - p)), BlendMode.Plus)
            }
        }

        // ---- 폭발 충격파 링 (v16 이중 충격파: 보석 빛 링 + 외곽 유리 광채 링) ----
        for (rg in session.rings) {
            drawRingFx(g, rg, tick, beamPath)
        }

        // ---- 인접 6칸 빛줄기·파문 궤적 (+1 전파가 눈에 보이게, v16 Plus 빔 강화) ----
        for (rp in session.ripples) {
            val p = ((tick - rp.startMs) / rp.durationMs.toFloat()).coerceIn(0f, 1f)
            val from = g.center(rp.fromIndex)
            val to = g.center(rp.toIndex)
            val pal = rp.color.palette()
            val headT = easeInOutQuad(p)
            val tailT = easeInOutQuad((p - 0.40f).coerceAtLeast(0f))
            val p0 = Offset(from.x + (to.x - from.x) * tailT, from.y + (to.y - from.y) * tailT)
            val p1 = Offset(from.x + (to.x - from.x) * headT, from.y + (to.y - from.y) * headT)
            val dirX = to.x - from.x
            val dirY = to.y - from.y
            val dirLen = kotlin.math.hypot(dirX, dirY).coerceAtLeast(0.001f)
            val nx = -dirY / dirLen
            val ny = dirX / dirLen
            val aHead = (0.35f + 0.65f * sin(p * Math.PI.toFloat())).coerceIn(0f, 1f)
            // 1) 바깥 가산광 빔 글로 (넓고 부드럽게)
            drawLine(
                color = pal.glow.copy(alpha = 0.34f * aHead),
                start = p0,
                end = p1,
                strokeWidth = g.r * 0.52f,
                cap = StrokeCap.Round,
                blendMode = BlendMode.Plus,
            )
            // 2) 궤적 본체: 꼬리는 투명하게 잦아드는 빛줄기
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(pal.glow.copy(alpha = 0f), pal.main.copy(alpha = 0.85f * aHead), pal.light.copy(alpha = 0.95f)),
                    start = p0,
                    end = p1,
                ),
                start = p0,
                end = p1,
                strokeWidth = g.r * 0.24f,
                cap = StrokeCap.Round,
                blendMode = BlendMode.Plus,
            )
            drawLine(
                color = Color.White.copy(alpha = 0.85f * aHead),
                start = p0,
                end = p1,
                strokeWidth = g.r * 0.075f,
                cap = StrokeCap.Round,
                blendMode = BlendMode.Plus,
            )
            // 3) 화살촉처럼 꽂히는 머리: 밝은 코어 + 가산광 후광 + 4각 별
            drawCircle(pal.glow.copy(alpha = 0.55f * aHead), radius = g.r * 0.56f, center = p1, blendMode = BlendMode.Plus)
            drawCircle(pal.light.copy(alpha = 0.95f), radius = g.r * 0.25f, center = p1, blendMode = BlendMode.Plus)
            drawCircle(Color.White.copy(alpha = 0.98f), radius = g.r * 0.13f, center = p1)
            // 진행 방향으로 뻗는 짧은 빛 쐐기 두 줄
            val wedgeLen = g.r * 0.42f
            drawLine(pal.light.copy(alpha = 0.65f * aHead), p1, Offset(p1.x - dirX / dirLen * wedgeLen + nx * g.r * 0.20f, p1.y - dirY / dirLen * wedgeLen + ny * g.r * 0.20f), strokeWidth = g.r * 0.07f, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
            drawLine(pal.light.copy(alpha = 0.65f * aHead), p1, Offset(p1.x - dirX / dirLen * wedgeLen - nx * g.r * 0.20f, p1.y - dirY / dirLen * wedgeLen - ny * g.r * 0.20f), strokeWidth = g.r * 0.07f, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
            drawStarFx(p1, g.r * 0.42f * (0.6f + 0.4f * aHead), g.r * 0.08f, Color.White.copy(alpha = 0.80f * aHead), BlendMode.Plus)
            // 4) 꼬리를 따라 작은 빛 입자
            for (k in 1..3) {
                val tt = (headT - 0.11f * k).coerceAtLeast(tailT)
                val pk = Offset(from.x + (to.x - from.x) * tt, from.y + (to.y - from.y) * tt)
                drawCircle(pal.light.copy(alpha = 0.55f - 0.13f * k), radius = g.r * (0.10f - 0.02f * k), center = pk, blendMode = BlendMode.Plus)
            }
        }

        // ---- 태양꽃 발동: 빛기둥 + 꽃잎 고리 ----
        for (sf in session.sunflowerFx) {
            val p = ((tick - sf.startMs) / sf.durationMs.toFloat()).coerceIn(0f, 1f)
            if (p in 0f..1f) {
                val c = g.center(sf.cellIndex)
                val a = 1f - p
                val beamW = g.r * (2.6f * (1f - p * 0.5f))
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xFFFFE08A).copy(alpha = 0.42f * a), Color(0xFFFFF3C8).copy(alpha = 0.30f * a), Color.Transparent),
                        startY = c.y - g.s * 3.2f,
                        endY = c.y + g.r,
                    ),
                    topLeft = Offset(c.x - beamW / 2f, c.y - g.s * 3.2f),
                    size = androidx.compose.ui.geometry.Size(beamW, g.s * 3.2f + g.r),
                )
                val ringR = g.r * (0.4f + 1.5f * easeOutCubic(p))
                drawCircle(
                    color = Color(0xFFFFE08A).copy(alpha = 0.75f * a),
                    radius = ringR,
                    center = c,
                    style = Stroke(width = g.r * 0.16f * a + 1f),
                )
                drawCircle(
                    color = Color(0xFFFFF6C8).copy(alpha = 0.30f * a),
                    radius = ringR * 0.72f,
                    center = c,
                    style = Stroke(width = g.r * 0.07f * a + 1f),
                )
            }
        }

        // ---- 프리즘 발동: 무지갯빛 고리 ----
        for (pf in session.prismFx) {
            val p = ((tick - pf.startMs) / pf.durationMs.toFloat()).coerceIn(0f, 1f)
            if (p in 0f..1f) {
                val c = g.center(pf.cellIndex)
                val a = 1f - p
                drawPath(
                    path = hexPath(c, g.r * (0.95f + 0.55f * easeOutCubic(p))),
                    brush = Brush.linearGradient(rainbow, start = Offset(c.x - g.r, c.y - g.r), end = Offset(c.x + g.r, c.y + g.r)),
                    alpha = 0.85f * a,
                    style = Stroke(width = g.r * 0.14f * a + 1f),
                )
            }
        }

        // ---- 폭발 파편·꽃잎·빛 입자 ----
        drawParticleFxList(session.particles, tick, g, shardPath, facetPath)

        // ---- 봉인된 유리 균열·해제 연출 ----
        for (sf in session.sealFx) {
            val p = ((tick - sf.startMs) / (if (sf.broken) 560f else 460f)).coerceIn(0f, 1f)
            if (p <= 1f) {
                drawSealCrackFx(g.center(sf.cellIndex), g.r, p, sf.broken)
            }
        }

        // ---- 가지치기 가위 연출: 은빛 가위질 + 사라지는 스택 잔상 (Phase 3) ----
        for (sf in session.scissorsFx) {
            val p = ((tick - sf.startMs) / sf.durationMs.toFloat()).coerceIn(0f, 1f)
            if (p in 0f..1f) {
                val c = g.center(sf.cellIndex)
                val a = (1f - p).coerceIn(0f, 1f)
                val e = easeOutCubic(p)
                drawCachedGem(
                    cache = spriteCache,
                    center = c,
                    r = g.r * (1f - 0.18f * e),
                    color = sf.color,
                    count = sf.count,
                    scale = 1f - 0.30f * e,
                    alpha = 0.34f * a,
                    showCount = false,
                    glow = 0.25f * a,
                    ambient = ambient,
                )
                val off = g.r * (0.20f + 0.62f * e)
                val slashW = g.r * (0.14f * a + 0.02f)
                drawLine(Color(0xFFE8FBFF).copy(alpha = 0.92f * a), Offset(c.x - off, c.y - off * 0.82f), Offset(c.x + off, c.y + off * 0.82f), strokeWidth = slashW, cap = StrokeCap.Round)
                drawLine(Color(0xFFBEEBFF).copy(alpha = 0.82f * a), Offset(c.x + off, c.y - off * 0.82f), Offset(c.x - off, c.y + off * 0.82f), strokeWidth = slashW, cap = StrokeCap.Round)
                drawCircle(Color(0xFFD8F4FF).copy(alpha = 0.32f * a), radius = g.r * (0.65f + 0.75f * e), center = c, style = Stroke(width = g.r * 0.055f * a + 1f))
            }
        }

        // ---- 떠오르는 점수 숫자 · v16 폭발 파문 +1 ----
        // R2.1 P4: 플로터는 타일 중심을 가리지 않도록 타일 상단 밖에서 시작하고 크기를 소폭 줄인다.
        for (f in session.floaters) {
            val c0 = g.center(f.cellIndex)
            if (f.kind == FLOATER_KIND_PLUS_ONE) {
                // v16: +1 을 받은 타일 위에 선명하게 톡 튀어 오르는 `+1`
                val p = ((tick - f.startMs) / 580f).coerceIn(0f, 1f)
                val rise = g.r * (1.08f + 0.90f * easeOutCubic(p))
                val a = (1f - p * p * p).coerceIn(0f, 1f)
                val sc = 0.72f + 0.44f * easeOutBack((p / 0.22f).coerceAtMost(1f))
                val pal = f.color.palette()
                val sizePx = g.r * 0.62f * sc
                val fx = c0.x
                val fy = c0.y - rise
                drawCircle(pal.glow.copy(alpha = 0.34f * a), radius = sizePx * 0.85f, center = Offset(fx, fy), blendMode = BlendMode.Plus)
                drawOutlinedText(
                    text = f.text,
                    cx = fx,
                    cy = fy,
                    sizePx = sizePx,
                    fill = Color.White.copy(alpha = a),
                    stroke = pal.dark.copy(alpha = a),
                    strokeWidthPx = sizePx * 0.26f,
                )
                continue
            }
            val p = ((tick - f.startMs) / 620f).coerceIn(0f, 1f)
            val rise = g.r * (1.10f + 1.25f * easeOutCubic(p))
            val a = (1f - p * p * p).coerceIn(0f, 1f)
            val scale = 0.75f + 0.35f * easeOutBack((p / 0.22f).coerceAtMost(1f))
            val isChain = f.sub != null
            val isSeal = f.text.startsWith("봉인")
            val col = when {
                isChain || isSeal -> GT.GoldLight
                else -> Color.White
            }
            val sizePx = g.r * (if (isChain || isSeal) 0.68f else 0.58f) * scale
            drawOutlinedText(
                text = f.text,
                cx = c0.x,
                cy = c0.y - rise,
                sizePx = sizePx,
                fill = col.copy(alpha = a),
                stroke = Color(0xE6031218).copy(alpha = a),
                strokeWidthPx = sizePx * 0.18f,
            )
            if (f.sub != null) {
                val subSize = g.r * 0.46f * scale
                drawOutlinedText(
                    text = f.sub,
                    cx = c0.x,
                    cy = c0.y - rise - g.r * 0.58f,
                    sizePx = subSize,
                    fill = GT.Gold.copy(alpha = a),
                    stroke = Color(0xE6031218).copy(alpha = a),
                    strokeWidthPx = subSize * 0.20f,
                )
            }
        }

        // ---- R2: 타임라인 종료 뒤 남는 여운(파편·반짝임·충격파 링·임팩트 플래시) ----
        val ag = session.afterglow
        if (ag != null && ag.activeAt(now)) {
            val agTick = ag.tickAt(now)
            val fade = (1f - ag.progressAt(now) * 0.45f).coerceIn(0f, 1f)
            drawParticleFxList(ag.particles, agTick, g, shardPath, facetPath)
            for (lr in ag.landingRings) drawLandingRingFx(g, lr, agTick)
            for (rg in ag.rings) drawRingFx(g, rg, agTick, beamPath)
            ag.impactFlash?.let { drawImpactFlashFx(g, it, agTick) }
            // 여운이 끝나 갈수록 아주 옅게 덮어 자연스럽게 사라지게 한다
            if (fade < 1f) {
                drawRect(color = R2.FrostTop.copy(alpha = (1f - fade) * 0.05f))
            }
        }

        // (v16: 연쇄 묶음 배너는 GameScreen 루트의 게임풍 콤보 말풍선 ComboBubbleOverlay 가 그린다.)

        // ---- 거부된 칸 붉은 테두리 ----
        if (shake != null && shake.kind == ShakeKind.CELL) {
            val el = (now - shake.startMs) / 1000f
            if (el in 0f..0.40f) {
                val a = ((1f - el / 0.40f) * 0.85f).coerceIn(0f, 1f)
                drawPath(
                    path = hexPath(g.center(shake.index), g.r * 0.95f),
                    color = GT.Warning.copy(alpha = a),
                    style = Stroke(width = 2.6.dp.toPx()),
                )
            }
        }
                }
            }
        )
}

/**
 * 폭발 충격파 링 (v16 이중 충격파): `BlendMode.Plus` 가산광 빛 플레어 + 십자 렌즈 섬광 +
 * ① 폭발 중심에서 빠르게 팽창하는 **보석 색상의 밝은 빛 링** ② 살짝 늦게 따라 퍼지는 **외곽 유리 광채 링**.
 * 연쇄(strength ≥ 2)면 두 겹의 회전하는 무지갯빛 프리즘 스펙트럼 링과 부챗살 광선이 영롱하게 번진다.
 * 별 Path 는 재사용 버퍼(`drawStarFx`)로 그려 프레임당 할당을 줄인다.
 */
private fun DrawScope.drawRingFx(g: BoardGeom, rg: RingFx, tick: Long, beamScratch: Path = Path()) {
    val p = ((tick - rg.startMs) / rg.durationMs.toFloat())
    if (p < 0f || p > 1f) return
    val c = g.center(rg.cellIndex)
    val pal = rg.color?.palette()
    val strength = rg.strength.coerceAtMost(4)
    val ease = easeOutCubic(p)
    val a = (1f - p) * (1f - p)
    val aSoft = 1f - p
    val glowCol = if (strength >= 2) Color(0xFFFFE08A) else pal?.light ?: Color.White
    val coreCol = if (strength >= 2) Color(0xFFFFF3C8) else pal?.glow ?: Color.White

    // ---- 가운데 빛 플레어 (BlendMode.Plus 가산광) — R2.1 P4: 타일 숫자를 가리지 않도록 알파·반경 완화 ----
    val coreR = g.r * (1.24f + 0.25f * strength) * (0.75f + 0.25f * aSoft)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.50f * a),
                coreCol.copy(alpha = 0.35f * a),
                glowCol.copy(alpha = 0.15f * a),
                Color.Transparent,
            ),
            center = c,
            radius = coreR,
        ),
        radius = coreR,
        center = c,
        blendMode = BlendMode.Plus,
    )
    // 십자 렌즈 플레어 (가로·세로 빛줄기)
    val flareLen = g.r * (1.15f + 0.34f * strength) * (0.45f + 0.75f * ease)
    val flareW = g.r * (0.085f + 0.020f * strength) * aSoft + 1f
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                glowCol.copy(alpha = 0.50f * a),
                Color.White.copy(alpha = 0.65f * a),
                glowCol.copy(alpha = 0.50f * a),
                Color.Transparent,
            ),
            startX = c.x - flareLen,
            endX = c.x + flareLen,
        ),
        start = Offset(c.x - flareLen, c.y),
        end = Offset(c.x + flareLen, c.y),
        strokeWidth = flareW,
        cap = StrokeCap.Round,
        blendMode = BlendMode.Plus,
    )
    drawLine(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                glowCol.copy(alpha = 0.40f * a),
                Color.White.copy(alpha = 0.58f * a),
                glowCol.copy(alpha = 0.40f * a),
                Color.Transparent,
            ),
            startY = c.y - flareLen * 0.82f,
            endY = c.y + flareLen * 0.82f,
        ),
        start = Offset(c.x, c.y - flareLen * 0.82f),
        end = Offset(c.x, c.y + flareLen * 0.82f),
        strokeWidth = flareW * 0.8f,
        cap = StrokeCap.Round,
        blendMode = BlendMode.Plus,
    )
    // 가운데 4각 별 섬광
    val starR = g.r * (0.54f + 0.14f * strength) * (0.55f + 0.55f * (1f - p))
    drawStarFx(c, starR * 1.55f, starR * 0.10f, Color.White.copy(alpha = 0.52f * a), BlendMode.Plus, rotDeg = -90f)
    drawStarFx(c, starR * 0.95f, starR * 0.12f, glowCol.copy(alpha = 0.38f * a), BlendMode.Plus, rotDeg = -45f)

    // ---- v16 이중 충격파 링 (R2.1 P4: 링 알파·두께 완화 — 타일 숫자가 비쳐 보이게) ----
    // ① 폭발 중심에서 빠르게 팽창하는 보석 색상의 밝은 빛 링
    val innerP = p
    val innerEase = easeOutCubic(innerP)
    val innerR = g.r * (0.46f + (1.38f + 0.30f * strength) * innerEase)
    val innerA = (1f - innerP) * (1f - innerP)
    val innerCol = pal?.light ?: Color.White
    drawCircle(
        color = innerCol.copy(alpha = 0.66f * innerA),
        radius = innerR,
        center = c,
        style = Stroke(width = (g.r * 0.115f * innerA + 1.5f) * (0.85f + 0.10f * strength)),
        blendMode = BlendMode.Plus,
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.60f * innerA),
        radius = innerR * 0.965f,
        center = c,
        style = Stroke(width = g.r * 0.045f * innerA + 1f),
        blendMode = BlendMode.Plus,
    )
    drawCircle(
        color = (pal?.main ?: glowCol).copy(alpha = 0.32f * innerA),
        radius = innerR * 0.90f,
        center = c,
        style = Stroke(width = g.r * 0.048f * innerA + 1f),
        blendMode = BlendMode.Plus,
    )

    // ② 살짝 늦게 따라 퍼지는 외곽 유리 광채 링 (흰빛 유리 굴절 + 보석 빛 후광)
    val outerDelay = 0.12f
    if (p > outerDelay) {
        val outerP = ((p - outerDelay) / (1f - outerDelay)).coerceIn(0f, 1f)
        val outerEase = easeOutCubic(outerP)
        val outerR = g.r * (0.50f + (1.78f + 0.34f * strength) * outerEase)
        val outerA = (1f - outerP) * (1f - outerP)
        drawCircle(
            color = Color(0xFFF2FFFC).copy(alpha = 0.52f * outerA),
            radius = outerR,
            center = c,
            style = Stroke(width = g.r * 0.065f * outerA + 1f),
            blendMode = BlendMode.Plus,
        )
        drawCircle(
            color = (pal?.glow ?: glowCol).copy(alpha = 0.28f * outerA),
            radius = outerR * 1.07f,
            center = c,
            style = Stroke(width = g.r * 0.09f * outerA + 1f),
            blendMode = BlendMode.Plus,
        )
    }

    // 유리 굴절 반짝이: 안쪽 빛 링 둘레를 따라 작은 빛 알갱이가 튄다
    if (pal != null) {
        val glintCount = 8 + 2 * strength
        for (k in 0 until glintCount) {
            val ang = Math.toRadians((k * 360.0 / glintCount + (rg.startMs % 360)).toDouble()).toFloat()
            val gx = c.x + cos(ang) * innerR
            val gy = c.y + sin(ang) * innerR
            drawCircle(
                color = (if (k % 2 == 0) Color.White else pal.light).copy(alpha = 0.46f * innerA),
                radius = g.r * (0.045f + 0.018f * (k % 3)) * aSoft + 0.5f,
                center = Offset(gx, gy),
                blendMode = BlendMode.Plus,
            )
        }
    }
    if (strength >= 2) {
        // 연쇄 강조: 육각 파문 테두리
        drawPath(
            path = hexPath(c, innerR * 0.95f),
            color = glowCol.copy(alpha = 0.30f * a),
            style = Stroke(width = g.r * 0.055f * a + 1f, join = StrokeJoin.Round),
            blendMode = BlendMode.Plus,
        )
        // ---- 프리즘 스펙트럼 링 (연쇄가 길수록 화려하게 · Plus 가산광으로 영롱하게) ----
        val rainbow = listOf(
            Color(0xFFFFA8C8), Color(0xFFFFD98A), Color(0xFFB8FFD8),
            Color(0xFF9BE8FF), Color(0xFFB8B3FF), Color(0xFFF2A8FF),
        )
        val spin = (tick - rg.startMs) * 0.09f + strength * 23f
        // 바깥으로 퍼지는 무지갯빛 스펙트럼 고리 두 겹(서로 반대로 회전)
        rotate(degrees = spin, pivot = c) {
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = rainbow.map { it.copy(alpha = 0.60f * a) } + rainbow.first().copy(alpha = 0.60f * a),
                    center = c,
                ),
                radius = innerR * 1.12f,
                center = c,
                style = Stroke(width = g.r * 0.068f * a + 1f),
                blendMode = BlendMode.Plus,
            )
        }
        rotate(degrees = -spin * 0.7f, pivot = c) {
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = rainbow.map { it.copy(alpha = 0.40f * a) } + rainbow.first().copy(alpha = 0.40f * a),
                    center = c,
                ),
                radius = innerR * 1.32f,
                center = c,
                style = Stroke(width = g.r * 0.036f * a + 1f),
                blendMode = BlendMode.Plus,
            )
        }
        drawCircle(
            color = Color.White.copy(alpha = 0.40f * a),
            radius = innerR * 1.12f,
            center = c,
            style = Stroke(width = g.r * 0.018f * a + 0.5f),
            blendMode = BlendMode.Plus,
        )
        // 무지갯빛 광선 부챗살
        val rayCount = 8 + 2 * (strength - 2).coerceAtMost(3)
        val beamLen = innerR * (1.30f + 0.15f * (strength - 2))
        for (k in 0 until rayCount) {
            val angCenter = Math.toRadians((k * 360.0 / rayCount + (tick - rg.startMs) * 0.03 + 180.0 / rayCount).toDouble()).toFloat()
            val half = 0.075f + 0.014f * strength
            val rc = rainbow[k % rainbow.size]
            val beam = beamScratch.apply {
                rewind()
                moveTo(c.x + cos(angCenter) * innerR * 0.42f, c.y + sin(angCenter) * innerR * 0.42f)
                lineTo(c.x + cos(angCenter - half) * beamLen, c.y + sin(angCenter - half) * beamLen)
                lineTo(c.x + cos(angCenter + half) * beamLen, c.y + sin(angCenter + half) * beamLen)
                close()
            }
            drawPath(
                path = beam,
                brush = Brush.radialGradient(
                    colors = listOf(rc.copy(alpha = 0.52f * a), rc.copy(alpha = 0.20f * a), Color.Transparent),
                    center = c,
                    radius = beamLen,
                ),
                blendMode = BlendMode.Plus,
            )
        }
        // 꼭대기 프리즘 섬광
        drawStarFx(c, starR * 1.25f, starR * 0.14f, rainbow[strength % rainbow.size].copy(alpha = 0.46f * a), BlendMode.Plus, rotDeg = -70f)
    }
}

/** v16: Path 할당 없이 4각 별을 그리는 재사용 버퍼. 모든 그리기는 메인 스레드에서 순서대로 일어난다. */
private val fxStarPathBuf = Path()

private fun DrawScope.drawStarFx(
    center: Offset,
    outer: Float,
    inner: Float,
    color: Color,
    blend: BlendMode = BlendMode.SrcOver,
    rotDeg: Float = -90f,
) {
    if (outer <= 0.2f || color.alpha <= 0.004f) return
    buildStarInto(fxStarPathBuf, center, outer, inner, points = 4, rotationDeg = rotDeg)
    drawPath(fxStarPathBuf, color, blendMode = blend)
}

/**
 * v16 착지·합체·+1 물결 링: 타일 중심에서 보석 빛의 둥근 물결이 퍼지며 잦아든다.
 * 꼭섯짝 방향에 작은 빛 티끌이 함께 튄다(BlendMode.Plus).
 */
private fun DrawScope.drawLandingRingFx(g: BoardGeom, lr: LandingRingFx, tick: Long) {
    val v = landingRingVisual(lr, tick)
    if (!v.active || v.alpha <= 0.005f) return
    val c = g.center(lr.cellIndex)
    val pal = lr.color.palette()
    val rad = g.r * v.radiusFraction
    drawCircle(pal.glow.copy(alpha = 0.16f * v.alpha), radius = rad * 0.92f, center = c, blendMode = BlendMode.Plus)
    drawCircle(
        color = pal.light.copy(alpha = 0.88f * v.alpha),
        radius = rad,
        center = c,
        style = Stroke(width = g.r * 0.10f * v.thickness + 1f),
        blendMode = BlendMode.Plus,
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.68f * v.alpha),
        radius = rad * 0.93f,
        center = c,
        style = Stroke(width = g.r * 0.035f * v.thickness + 0.6f),
        blendMode = BlendMode.Plus,
    )
    if (v.progress < 0.6f) {
        val a = (1f - v.progress / 0.6f) * v.alpha
        for (k in 0 until 6) {
            val ang = Math.toRadians(k * 60.0 - 90.0).toFloat()
            val rr = rad * 0.97f
            drawCircle(
                color = pal.glow.copy(alpha = 0.60f * a),
                radius = g.r * 0.045f * (1f - v.progress) + 0.5f,
                center = Offset(c.x + cos(ang) * rr, c.y + sin(ang) * rr),
                blendMode = BlendMode.Plus,
            )
        }
    }
}

/**
 * v16 임팩트 플래시: 10개 폭발 순간 폭발 칸에서 하얀 코어 → 보석 빛 방사광 + 십자 섬광 + 4각 별.
 * 연쇄가 오를수록 밝고 넓으며 오래 번쩍인다(BlendMode.Plus).
 */
private fun DrawScope.drawImpactFlashFx(g: BoardGeom, fl: ImpactFlashFx, tick: Long) {
    val v = impactFlashVisual(fl, tick)
    if (!v.active || v.intensity <= 0.005f) return
    val c = g.center(fl.cellIndex)
    val pal = fl.color.palette()
    // R2.1 P4: 흰 코어·방사광 알파와 길이 계수만 25~30% 완화해 타일 숫자가 가려지지 않게 한다.
    val rad = g.r * 1.35f * v.radiusScale
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.66f * v.intensity),
                pal.light.copy(alpha = 0.54f * v.intensity),
                pal.glow.copy(alpha = 0.24f * v.intensity),
                Color.Transparent,
            ),
            center = c,
            radius = rad,
        ),
        radius = rad,
        center = c,
        blendMode = BlendMode.Plus,
    )
    val len = g.r * (1.42f + 0.28f * fl.order) * (0.75f + 0.35f * v.progress)
    val w = g.r * 0.125f * v.intensity + 1f
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color.Transparent,
                pal.light.copy(alpha = 0.60f * v.intensity),
                Color.White.copy(alpha = 0.68f * v.intensity),
                pal.light.copy(alpha = 0.60f * v.intensity),
                Color.Transparent,
            ),
            startX = c.x - len,
            endX = c.x + len,
        ),
        start = Offset(c.x - len, c.y),
        end = Offset(c.x + len, c.y),
        strokeWidth = w,
        cap = StrokeCap.Round,
        blendMode = BlendMode.Plus,
    )
    drawLine(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                pal.light.copy(alpha = 0.50f * v.intensity),
                Color.White.copy(alpha = 0.62f * v.intensity),
                pal.light.copy(alpha = 0.50f * v.intensity),
                Color.Transparent,
            ),
            startY = c.y - len * 0.72f,
            endY = c.y + len * 0.72f,
        ),
        start = Offset(c.x, c.y - len * 0.72f),
        end = Offset(c.x, c.y + len * 0.72f),
        strokeWidth = w * 0.8f,
        cap = StrokeCap.Round,
        blendMode = BlendMode.Plus,
    )
    val starR = g.r * (0.64f + 0.10f * fl.order) * (0.55f + 0.55f * (1f - v.progress))
    drawStarFx(c, starR * 1.60f, starR * 0.12f, Color.White.copy(alpha = 0.60f * v.intensity), BlendMode.Plus, rotDeg = -90f)
    drawStarFx(c, starR * 0.95f, starR * 0.14f, pal.light.copy(alpha = 0.46f * v.intensity), BlendMode.Plus, rotDeg = -45f)
}

/** 보드 뒤의 온실 빛무리 + 돔 아치 + 떠다니는 빛 입자 + 따스한 햇살 줄기. */
private fun DrawScope.drawBoardAmbient(
    g: BoardGeom,
    ambient: Float,
    ambientBrush: Brush,
    glintBrush: Brush,
) {
    val center = Offset(g.cx, g.cy)
    val rad = g.s * 4.9f
    drawCircle(
        brush = ambientBrush,
        radius = rad,
        center = center,
    )
    // 온실 돔 골조 (아주 옅은 유리 아치)
    for (i in 1..3) {
        drawCircle(
            color = Color(0x337FD4C4),
            radius = g.s * (2.9f + i * 1.05f),
            center = Offset(g.cx, g.cy + g.s * 3.8f),
            style = Stroke(width = 1.2.dp.toPx()),
        )
    }
    // 따스한 햇살 줄기 + 유리 돔 빛줄기(God rays)
    drawGodRays(g.width, g.height, ambient, Color(0xFFFFE6A0), alpha = 0.60f, rays = 3, lean = 0.24f)
    for (k in 0..2) {
        val x0 = g.cx - g.s * 3.3f + k * g.s * 1.9f + sin(ambient * 0.25f + k) * g.s * 0.12f
        translate(left = x0 - 0f, top = 0f) {
            drawLine(
                brush = glintBrush,
                start = Offset(0f, g.cy - g.s * 3.4f),
                end = Offset(g.s * 1.0f, g.cy - g.s * 0.2f),
                strokeWidth = g.s * 0.42f,
                cap = StrokeCap.Round,
            )
        }
    }
    // 떠다니는 빛 입자 (12개)
    for (i in 0 until 12) {
        val a = i * 2.399963f
        val bx = sin(a * 3.7f + i) * 0.5f + 0.5f
        val by = cos(a * 2.3f + i * 1.3f) * 0.5f + 0.5f
        val speed = 0.02f + 0.006f * (i % 4)
        val px = g.cx + (bx - 0.5f) * g.s * 6.6f + sin(ambient * 0.5f + i) * g.s * 0.12f
        val py = g.cy + ((by - ambient * speed + 1f).mod(1f) - 0.5f) * g.s * 6.6f
        val tw = 0.5f + 0.5f * sin(ambient * (0.8f + (i % 5) * 0.17f) + i * 1.9f)
        val radius = g.s * (0.025f + 0.03f * ((i * 7) % 5) / 5f) * (0.7f + 0.5f * tw)
        val warm = i % 3 == 0
        drawCircle(
            color = (if (warm) Color(0xFFFFF0B8) else Color(0xFFFFFFFF)).copy(alpha = 0.25f + 0.45f * tw),
            radius = radius,
            center = Offset(px, py),
        )
    }
}
/** R2: 폭발 파편·꽃잎·빛 입자 목록을 한 번에 그린다(라이브 타임라인 tick · 여운 afterglow tick 공용). */
private fun DrawScope.drawParticleFxList(
    pts: List<ParticleFx>,
    tick: Long,
    g: BoardGeom,
    shardPath: Path,
    facetPath: Path,
) {
    for (pt in pts) {

            val ageMs = tick - pt.bornMs
            if (ageMs < 0 || ageMs > pt.lifeMs) continue
            val age = ageMs / 1000f
            val q = ageMs / pt.lifeMs.toFloat()
            val hasGravity = pt.kind != 2 // 꽃잎은 천천히 떠내려간다
            // v16: 공기 저항(drag)이 있으면 속도가 지수적으로 줄며 퍼진다(유리 파편·별가루가 탁 꽂히는 손맛).
            val travel = if (pt.drag > 0.001f) (1f - exp(-pt.drag * age)) / pt.drag else age
            val ux = pt.x0 + pt.vx * travel
            val uy = pt.y0 + pt.vy * travel + (if (hasGravity) 0.5f * 6.2f * age * age else 0.5f * 1.6f * age * age)
            val pos = g.toPx(ux, uy)
            val pal = pt.color.palette()
            val a = (1f - q * q).coerceIn(0f, 1f)
            when (pt.kind) {
                0 -> {
                    val sz = pt.size * g.s * (0.45f + 0.55f * (1f - q))
                    val glint = 0.55f + 0.45f * sin(age * 26f + pt.rot * 0.05f)
                    // 유리 파편 반짝임 잔광 (Plus 가산광) — R2.1 P4: 파티클의 흰 코어·가산광 알파를 25~30% 완화
                    drawCircle(pal.glow.copy(alpha = a * 0.15f), radius = sz * 1.8f, center = pos, blendMode = BlendMode.Plus)
                    rotate(degrees = pt.rot + pt.vr * age, pivot = pos) {
                        // v10: 길쭉한 다면 유리 결정 파편 — 밝은 면 + 어두운 굴절면 + 반짝이는 모서리
                        // v14: 파편마다 Path 두 개를 새로 만들지 않고 재사용 버퍼를 rewind 해 쓴다
                        val shard = shardPath.apply {
                            rewind()
                            moveTo(pos.x, pos.y - sz * 1.05f)
                            lineTo(pos.x + sz * 0.70f, pos.y - sz * 0.08f)
                            lineTo(pos.x + sz * 0.30f, pos.y + sz * 0.92f)
                            lineTo(pos.x - sz * 0.58f, pos.y + sz * 0.46f)
                            lineTo(pos.x - sz * 0.46f, pos.y - sz * 0.40f)
                            close()
                        }
                        drawPath(
                            path = shard,
                            brush = Brush.linearGradient(
                                colors = listOf(Color.White.copy(alpha = a * 0.72f), pal.light.copy(alpha = a * 0.78f), pal.main.copy(alpha = a * 0.72f)),
                                start = Offset(pos.x - sz, pos.y - sz),
                                end = Offset(pos.x + sz, pos.y + sz),
                            ),
                        )
                        // 굴절된 어두운 면
                        val facet = facetPath.apply {
                            rewind()
                            moveTo(pos.x - sz * 0.46f, pos.y - sz * 0.40f)
                            lineTo(pos.x, pos.y - sz * 1.05f)
                            lineTo(pos.x + sz * 0.30f, pos.y + sz * 0.92f)
                            close()
                        }
                        drawPath(facet, pal.dark.copy(alpha = a * 0.46f))
                        drawPath(shard, Color.White.copy(alpha = a * 0.42f), style = Stroke(width = sz * 0.12f), blendMode = BlendMode.Plus)
                        drawCircle(
                            color = Color.White.copy(alpha = a * glint * 0.72f),
                            radius = sz * 0.20f,
                            center = Offset(pos.x - sz * 0.12f, pos.y - sz * 0.18f),
                            blendMode = BlendMode.Plus,
                        )
                    }
                }
                1 -> {
                    val rad = pt.size * g.s * (0.55f + 0.6f * (1f - q))
                    // v10: 빛 입자 가산광 글로 + 십자·대각 반짝임
                    drawCircle(pal.glow.copy(alpha = a * 0.29f), radius = rad * 2.8f, center = pos, blendMode = BlendMode.Plus)
                    drawCircle(pal.light.copy(alpha = a * 0.74f), radius = rad, center = pos, blendMode = BlendMode.Plus)
                    drawCircle(Color.White.copy(alpha = a * 0.70f), radius = rad * 0.48f, center = pos)
                    if (rad > 2.4f) {
                        drawLine(Color.White.copy(alpha = a * 0.50f), Offset(pos.x - rad * 2.5f, pos.y), Offset(pos.x + rad * 2.5f, pos.y), strokeWidth = rad * 0.20f, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
                        drawLine(Color.White.copy(alpha = a * 0.50f), Offset(pos.x, pos.y - rad * 2.5f), Offset(pos.x, pos.y + rad * 2.5f), strokeWidth = rad * 0.20f, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
                        drawLine(pal.light.copy(alpha = a * 0.34f), Offset(pos.x - rad * 1.25f, pos.y - rad * 1.25f), Offset(pos.x + rad * 1.25f, pos.y + rad * 1.25f), strokeWidth = rad * 0.12f, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
                        drawLine(pal.light.copy(alpha = a * 0.34f), Offset(pos.x + rad * 1.25f, pos.y - rad * 1.25f), Offset(pos.x - rad * 1.25f, pos.y + rad * 1.25f), strokeWidth = rad * 0.12f, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
                    }
                }
                2 -> {
                    // 태양꽃 꽃잎
                    val sz = pt.size * g.s * (0.7f + 0.5f * (1f - q))
                    rotate(degrees = pt.rot + pt.vr * age, pivot = pos) {
                        drawOval(
                            color = Color(0xFFFFD872).copy(alpha = a),
                            topLeft = Offset(pos.x - sz, pos.y - sz * 0.42f),
                            size = androidx.compose.ui.geometry.Size(sz * 2f, sz * 0.84f),
                        )
                        drawOval(
                            color = Color(0xFFFFF3C8).copy(alpha = a * 0.7f),
                            topLeft = Offset(pos.x - sz * 0.6f, pos.y - sz * 0.20f),
                            size = androidx.compose.ui.geometry.Size(sz * 1.2f, sz * 0.34f),
                        )
                    }
                }
                3 -> {
                    // 프리즘 반짝임 (4각 별 · Plus 가산광)
                    val sz = pt.size * g.s * (0.8f + 0.8f * (1f - q))
                    drawCircle(pal.glow.copy(alpha = a * 0.24f), radius = sz * 2.6f, center = pos, blendMode = BlendMode.Plus)
                    rotate(degrees = pt.rot + pt.vr * age, pivot = pos) {
                        drawStarFx(pos, sz * 2.3f, sz * 0.52f, pal.light.copy(alpha = a * 0.72f), BlendMode.Plus)
                        drawCircle(Color.White.copy(alpha = a * 0.70f), radius = sz * 0.55f, center = pos)
                    }
                }
                4 -> {
                    // v12 황금 햇살 스파크: 따뜻한 가산광 글로 + 두 겹의 4각 별 + 십자 광선
                    val sz = pt.size * g.s * (0.85f + 0.75f * (1f - q))
                    drawCircle(Color(0xFFFFE08A).copy(alpha = a * 0.36f), radius = sz * 3.0f, center = pos, blendMode = BlendMode.Plus)
                    rotate(degrees = pt.rot + pt.vr * age, pivot = pos) {
                        drawStarFx(pos, sz * 3.1f, sz * 0.16f, Color(0xFFFFD772).copy(alpha = a * 0.62f), BlendMode.Plus, rotDeg = -45f)
                        drawStarFx(pos, sz * 2.5f, sz * 0.44f, Color(0xFFFFF3C0).copy(alpha = a * 0.72f), BlendMode.Plus)
                    }
                    drawCircle(Color.White.copy(alpha = a * 0.70f), radius = sz * 0.52f, center = pos)
                }
                5 -> {
                    // v12 무지개 프리즘 스파크: 색마다 다른 4각 별가루 (Plus 가산광)
                    val sz = pt.size * g.s * (0.95f + 0.90f * (1f - q))
                    drawCircle(pal.glow.copy(alpha = a * 0.35f), radius = sz * 3.2f, center = pos, blendMode = BlendMode.Plus)
                    rotate(degrees = pt.rot + pt.vr * age, pivot = pos) {
                        drawStarFx(pos, sz * 2.7f, sz * 0.46f, pal.light.copy(alpha = a * 0.72f), BlendMode.Plus)
                        drawStarFx(pos, sz * 2.0f, sz * 0.30f, pal.main.copy(alpha = a * 0.64f), BlendMode.Plus, rotDeg = -45f)
                    }
                    drawCircle(Color.White.copy(alpha = a * 0.70f), radius = sz * 0.50f, center = pos)
                }
                6 -> {
                    // v16 4각 별빛 스파클: 반짝이는 별 + 가산광 글로, 천천히 감속하며 흩어진다
                    val sz = pt.size * g.s * (0.80f + 0.85f * (1f - q))
                    val twinkle = 0.62f + 0.38f * sin(age * 22f + pt.rot * 0.11f)
                    drawCircle(pal.glow.copy(alpha = a * 0.29f * twinkle), radius = sz * 3.4f, center = pos, blendMode = BlendMode.Plus)
                    rotate(degrees = pt.rot + pt.vr * age, pivot = pos) {
                        drawStarFx(pos, sz * 3.1f, sz * 0.42f * (0.75f + 0.35f * twinkle), pal.light.copy(alpha = a * twinkle * 0.72f), BlendMode.Plus)
                        drawStarFx(pos, sz * 2.0f, sz * 0.30f, Color.White.copy(alpha = a * 0.70f), BlendMode.Plus, rotDeg = -45f)
                    }
                    drawCircle(Color.White.copy(alpha = a * 0.72f), radius = sz * 0.42f, center = pos, blendMode = BlendMode.Plus)
                }
                7 -> {
                    // v16 각진 유리 슬리버: 길쭉한 삼각 결정 파편이 회전하며 반사광을 번뜩인다
                    val sz = pt.size * g.s * (0.55f + 0.55f * (1f - q))
                    val glint = 0.5f + 0.5f * sin(age * 30f + pt.rot * 0.07f)
                    drawCircle(pal.glow.copy(alpha = a * 0.18f), radius = sz * 2.0f, center = pos, blendMode = BlendMode.Plus)
                    rotate(degrees = pt.rot + pt.vr * age, pivot = pos) {
                        val sliver = shardPath.apply {
                            rewind()
                            moveTo(pos.x, pos.y - sz * 1.55f)
                            lineTo(pos.x + sz * 0.48f, pos.y + sz * 0.15f)
                            lineTo(pos.x - sz * 0.10f, pos.y + sz * 1.45f)
                            lineTo(pos.x - sz * 0.44f, pos.y - sz * 0.15f)
                            close()
                        }
                        drawPath(sliver, pal.light.copy(alpha = a * 0.76f))
                        val facet = facetPath.apply {
                            rewind()
                            moveTo(pos.x, pos.y - sz * 1.55f)
                            lineTo(pos.x + sz * 0.48f, pos.y + sz * 0.15f)
                            lineTo(pos.x - sz * 0.10f, pos.y + sz * 1.45f)
                            close()
                        }
                        drawPath(facet, pal.dark.copy(alpha = a * 0.34f))
                        drawPath(sliver, Color.White.copy(alpha = a * 0.50f), style = Stroke(width = sz * 0.10f), blendMode = BlendMode.Plus)
                        drawCircle(
                            color = Color.White.copy(alpha = a * (0.32f + 0.38f * glint)),
                            radius = sz * 0.28f,
                            center = Offset(pos.x - sz * 0.08f, pos.y - sz * 0.55f),
                            blendMode = BlendMode.Plus,
                        )
                    }
                }
                else -> Unit
            }
}
}
