package com.glassterra.app.ui

import com.glassterra.app.R
import com.glassterra.core.Goal
import com.glassterra.core.GoalType
import com.glassterra.core.StageConfig

/**
 * GLASS TERRA v13 — 「글자 70% 덜어낸 스토어 게임 UI」 순수 모델·문구 도우미.
 *
 * - [HubChapter]: v2.2 메인 온실 로비 허브의 유리 돔 4종(햇살·가을·달빛·겨울)과
 *   스테이지 구간·돔 이미지 리소스.
 * - 퍼즐 HUD 목표 배지(아이콘+숫자), 부스터 배지, 클리어 보상 배지처럼
 *   화면에서 쓰는 짧은 문구 규칙을 Compose 없이 검증할 수 있게 모아 둔다.
 */

/** 로비 허브 중앙 유리 돔 챕터 — 순서: 햇살 → 가을 → 달빛 → 겨울. */
enum class HubChapter(
    val labelKo: String,
    val labelEn: String,
    val greenhouseId: String,
    val stageFrom: Int,
    val stageTo: Int,
) {
    SUNLIT("햇살", "Sunny Greenhouse", "sunlit", 1, 10),
    AUTUMN("가을", "Autumn Garden", "autumn", 11, 15),
    MOONLIT("달빛", "Moonlit Garden", "moonlit", 16, 20),
    WINTER("겨울", "Winter Garden", "winter", 21, 30),
}

/** 허브 돔 일러스트 리소스(투명 배경 컷아웃 WebP). */
fun hubDomeRes(chapter: HubChapter): Int = when (chapter) {
    HubChapter.SUNLIT -> R.drawable.dome_sunlit
    HubChapter.AUTUMN -> R.drawable.dome_autumn
    HubChapter.MOONLIT -> R.drawable.dome_moonlit
    HubChapter.WINTER -> R.drawable.dome_winter
}

/** 클리어 팝업의 빛나는 유리 돔 꽃 일러스트 리소스. */
fun clearDomeRes(): Int = R.drawable.clear_dome

/** 로비 풀 블리드 배경 리소스. */
fun lobbyBackgroundRes(): Int = R.drawable.lobby_conservatory_bg

/** 허브 화살표 이동 — 4챕터를 순환한다. */
fun hubChapterStep(from: HubChapter, delta: Int): HubChapter {
    val all = HubChapter.entries
    val idx = all.indexOf(from)
    return all[Math.floorMod(idx + delta, all.size)]
}

// ---- v14: 3단 유리 돔 캐러셀 ----

/** 캐러셀 세 자리 — 왼쪽(이전) · 가운데(선택) · 오른쪽(다음). */
enum class HubSlot { LEFT, CENTER, RIGHT }

/** 캐러셀 옆 돔의 축소 배율(v2.2_p3 처럼 가운데 돔의 약 62% 크기). */
const val HUB_SIDE_SCALE = 0.62f

/** 캐러셀 옆 돔의 불투명도(살짝 흐리게 뒤로 물러나 보인다). */
const val HUB_SIDE_ALPHA = 0.78f

/** 옆 돔 중심을 가운데 돔 중심에서 좌우로 얼마나(가운데 돔 폭 대비) 띄울지. */
const val HUB_SIDE_OFFSET_FRACTION = 0.81f

/** 챕터가 바뀔 때 새 가운데 돔이 살짝 튀어오르는 전환 시간(ms). */
const val HUB_CAROUSEL_MS = 260

/** 캐러셀 각 자리에 놓이는 챕터 — 왼쪽은 이전, 오른쪽은 다음(4챕터 순환). */
fun hubCarouselChapter(center: HubChapter, slot: HubSlot): HubChapter = when (slot) {
    HubSlot.LEFT -> hubChapterStep(center, -1)
    HubSlot.CENTER -> center
    HubSlot.RIGHT -> hubChapterStep(center, +1)
}

/** 퍼즐 배경 챕터 → 허브 챕터. 같은 온실이면 같은 챕터다. */
fun hubChapterOfPuzzle(chapter: PuzzleChapter): HubChapter =
    HubChapter.entries.first { it.greenhouseId == chapter.greenhouseId }

/**
 * 스테이지 번호 → 허브 챕터. v14 부터는 퍼즐 배경을 고르는 [puzzleChapterForStage] 와
 * 같은 함수에서 뽑아 첫 진입 화면의 선택 챕터가 항상 퍼즐 챕터와 일치한다.
 */
fun hubChapterForStage(stage: Int): HubChapter = hubChapterOfPuzzle(puzzleChapterForStage(stage))

/** 돔 받침대 앞 리본 이름표 문구(영문 세리프). */
fun hubRibbonName(chapter: HubChapter): String = chapter.labelEn

/** 돔 이름표 아래 진행 배지 문구 — 열림 `⭐ 12/30`, 잠김 `🔒 잠김`. */
fun hubRibbonBadgeText(chapter: HubChapter, starsOf: (Int) -> Int, unlocked: Boolean): String =
    if (unlocked) "⭐ ${hubChapterStars(chapter, starsOf)}/${hubChapterMaxStars(chapter)}" else "🔒 잠김"

/**
 * v15: 이름표 리본을 보여 줄 자리인지 — 가운데 선택된 돔만 이름을 보여 주고,
 * 양옆 미니 돔(compact)은 가운데 이름표와 글자가 겹치지 않도록 이름표를 숨긴다.
 */
fun hubShowsNameRibbon(compact: Boolean): Boolean = !compact

/**
 * v15: 돔 아래 상태 배지 문구. 가운데 돔은 `⭐ 12/30` / `🔒 잠김`, 양옆 미니 돔은
 * 이름표가 없으므로 더 짧게 `⭐ 12/30` / `🔒` 만 남긴다.
 */
fun hubDomeBadgeText(chapter: HubChapter, starsOf: (Int) -> Int, unlocked: Boolean, compact: Boolean): String =
    if (compact) hubChapterBadgeText(chapter, starsOf, unlocked) else hubRibbonBadgeText(chapter, starsOf, unlocked)

/** 챕터에 속한 스테이지 번호 범위(양끝 포함). */
fun hubChapterStages(chapter: HubChapter): IntRange = chapter.stageFrom..chapter.stageTo

/** 챕터 별 진행도 — 이 챕터 스테이지에서 얻은 별 합계. */
fun hubChapterStars(chapter: HubChapter, starsOf: (Int) -> Int): Int =
    hubChapterStages(chapter).sumOf { starsOf(it) }

/** 챕터 최대 별 수(스테이지 수 × 3). */
fun hubChapterMaxStars(chapter: HubChapter): Int =
    (chapter.stageTo - chapter.stageFrom + 1) * 3

/** 허브 상단 별 배지 문구: `12/90`. */
fun hubStarText(totalStars: Int, maxStars: Int): String = "$totalStars/$maxStars"

/** 챕터 돔 아래 진행 배지 문구: 열려 있으면 `⭐ 12/30`, 잠겼으면 자물쇠만. */
fun hubChapterBadgeText(chapter: HubChapter, starsOf: (Int) -> Int, unlocked: Boolean): String =
    if (unlocked) "⭐ ${hubChapterStars(chapter, starsOf)}/${hubChapterMaxStars(chapter)}" else "🔒"

/** 큰 초록 PLAY 버튼의 부제: `STAGE 12`. */
fun hubPlayStageText(nextStage: Int): String = "STAGE $nextStage"

/** 스테이지 번호가 어느 허브 챕터인지. */
fun hubChapterOfStage(stage: Int): HubChapter = hubChapterForStage(stage)

// ---- 퍼즐 HUD · 결과 팝업 미니멀 배지 ----

/**
 * 목표 배지 아이콘(이모지). `COLOR_EXPLOSIONS` 는 색 보석을 직접 그리므로 null.
 */
fun goalBadgeEmoji(goal: Goal): String? = when (goal.type) {
    GoalType.TOTAL_EXPLOSIONS -> "💥"
    GoalType.COLOR_EXPLOSIONS -> null
    GoalType.CHAIN_BURSTS -> "🌈"
    GoalType.MAX_CHAIN -> "🔥"
    GoalType.SCORE -> "💎"
    GoalType.SEAL_BREAKS -> "🔓"
}

/** 목표 배지 숫자: `0/2`. */
fun goalBadgeText(goal: Goal, current: Int): String = "$current/${goal.target}"

/** 접근성 설명(화면 낭독용): `총 폭발 0/2`. */
fun goalBadgeDescription(goal: Goal, current: Int): String = "${goalShortName(goal)} $current/${goal.target}"

/** 목표 배지 한 조각(이모지 + 숫자) — 스테이지 카드·실패 팝업의 짧은 목표 표시. */
fun goalBadgeShort(goal: Goal): String = "${goalBadgeEmoji(goal) ?: "💠"} ${goal.target}"

/** 부스터 보유 수 배지: `0`, `1` … (보유 0은 흐리게, 1 이상은 선명한 배지). */
fun boosterBadgeText(count: Int): String = "$count"

/** 부스터가 비어 보여야 하는지(0개이고 선택 중도 아님). */
fun boosterIsDim(count: Int, active: Boolean): Boolean = count <= 0 && !active

/** 스테이지 카드 한 줄 목표 배지들: `["💥 2", "🌈 1"]`. */
fun stageGoalBadges(cfg: StageConfig): List<String> = cfg.goals.map { goalBadgeShort(it) }

/** 스테이지 카드 기믹 이모지들: 💎 프리즘 · 🌻 태양꽃 · 🔒 봉인 유리 · ✂️ 가위 · 🔄 새로고침. */
fun stageGimmickEmojis(cfg: StageConfig): List<String> = buildList {
    if (cfg.hasPrism) add("💎")
    if (cfg.sunflowerEnabled) add("🌻")
    if (cfg.sealed.isNotEmpty()) add("🔒")
    if (cfg.scissorStart > 0) add("✂️")
    if (cfg.refreshStart > 0) add("🔄")
}

/** 클리어 팝업 보상 배지 한 개(이모지 + 값). */
data class RewardBadge(val emoji: String, val text: String)

/** 클리어 팝업 보상 배지 2~3개 — `⭐ 640`, `💧 +20`, (씨앗이 있으면) `🌱 +1`. */
fun clearRewardBadges(score: Int, droplets: Int, seeds: Int): List<RewardBadge> = buildList {
    add(RewardBadge("⭐", formatScore(score)))
    add(RewardBadge("💧", "+$droplets"))
    if (seeds > 0) add(RewardBadge("🌱", "+$seeds"))
}

/** 클리어 팝업에서 길게 쓰던 챕터 완주 안내를 배지 한 줄로 줄인 문구(해당 없으면 null). */
fun chapterClearBadge(stage: Int, stageTotal: Int): String? = when (stage) {
    10 -> "🏆 챕터 1 완료"
    15 -> "🏆 챕터 2 완료"
    20 -> "🏆 챕터 3 완료"
    stageTotal -> "🏆 전 스테이지 완료"
    else -> null
}
