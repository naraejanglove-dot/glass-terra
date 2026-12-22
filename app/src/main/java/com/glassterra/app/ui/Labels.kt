package com.glassterra.app.ui

import com.glassterra.core.FailReason
import com.glassterra.core.Goal
import com.glassterra.core.GoalType

/** 목표 한 줄의 짧은 이름(칩 앞부분). */
fun goalShortName(goal: Goal): String = when (goal.type) {
    GoalType.TOTAL_EXPLOSIONS -> "총 폭발"
    GoalType.COLOR_EXPLOSIONS -> "${goal.color?.labelKo ?: ""} 폭발"
    GoalType.CHAIN_BURSTS -> "연쇄 폭발"
    GoalType.MAX_CHAIN -> "최대 연쇄"
    GoalType.SCORE -> "점수"
    GoalType.SEAL_BREAKS -> "봉인 해제"
}

/** 스테이지 카드에 쓰는 한 줄 요약. */
fun goalSummary(goal: Goal): String = when (goal.type) {
    GoalType.TOTAL_EXPLOSIONS -> "총 폭발 ${goal.target}회"
    GoalType.COLOR_EXPLOSIONS -> "${goal.color?.labelKo ?: ""} 폭발 ${goal.target}회"
    GoalType.CHAIN_BURSTS -> "연쇄 폭발 ${goal.target}회"
    GoalType.MAX_CHAIN -> "최대 연쇄 ${goal.target}"
    GoalType.SCORE -> "점수 ${goal.target}"
    GoalType.SEAL_BREAKS -> "봉인 해제 ${goal.target}개"
}

/** 목표 칩 전체 문구: "총 폭발 2/3". */
fun goalChipText(goal: Goal, current: Int): String = "${goalShortName(goal)} $current/${goal.target}"

fun failReasonText(reason: FailReason): String = when (reason) {
    FailReason.MOVES_EXHAUSTED -> "이동 횟수를 모두 사용했어요."
    FailReason.BOARD_BLOCKED -> "보드가 가득 차서 더 놓을 곳이 없어요."
}

/**
 * v12: 일일 도전 헤더 제목 잘림(`일일 도전 · 가...`) 수정용 상수·문구.
 *
 * 제목은 짧은 `일일 도전` 한 줄로 두어 절대 `...` 로 잘리지 않게 하고,
 * 긴 템플릿 부제(`9-8-9 두 줄을 이어 3연쇄 폭발` 등)는 아래 보조 줄(최대 2줄 · 9.5sp)로 내린다.
 * 360dp 화면 기준 제목 영역 가용 폭 = 360 - 좌우패딩 24 - 패널패딩 16 - 뒤로 36 - 간격 8 - 토글 4×(34+4) = 124dp.
 */
const val DAILY_HEADER_TITLE = "일일 도전"
const val DAILY_HEADER_SUBTITLE_MAX_LINES = 2
const val DAILY_HEADER_SUBTITLE_FONT_SP = 9.5f
const val DAILY_HEADER_USABLE_WIDTH_DP = 124f

fun dailyHeaderTitle(): String = DAILY_HEADER_TITLE

/**
 * R2.1 P1: 스포트라이트 안내 알약(SpotlightGuideOverlay) 레이아웃 상수.
 *
 * 문구는 최대 2줄까지 줄바꿈해서 온전히 보여 주고, 최대 폭의 기본 상한은 230dp다.
 * 360dp 화면에서 `건너뛰기` 칩이 밀리지 않도록 글꼴 배율만큼 가용 폭을 추가로 줄인다.
 */
const val SPOTLIGHT_TEXT_MAX_WIDTH_DP = 230f
const val SPOTLIGHT_TEXT_MAX_LINES = 2
const val SPOTLIGHT_TEXT_FONT_SP = 11.5f
const val SPOTLIGHT_TEXT_LINE_HEIGHT_SP = 15f
const val SPOTLIGHT_SKIP_FONT_SP = 10f

/** 알약 한 줄에서 글자 몫을 뺀 고정 폭(dp): 바깥 padding 28 + 패널 padding 20 + 점 8 + 간격 7·8 + 건너뛰기 좌우 padding 16. */
private const val SPOTLIGHT_PILL_FIXED_DP = 87f

/** 스포트라이트 안내 문구의 최대 폭(dp) — 상한 230dp, 큰 글꼴 배율에서도 `건너뛰기` 칩이 온전히 남는 만큼만. */
fun spotlightTextMaxWidthDp(screenWidthDp: Int, fontScale: Float): Float {
    val skipWidth = estimatedTextWidthDp("건너뛰기", SPOTLIGHT_SKIP_FONT_SP * fontScale)
    val available = screenWidthDp - SPOTLIGHT_PILL_FIXED_DP - skipWidth
    return minOf(SPOTLIGHT_TEXT_MAX_WIDTH_DP, available.coerceAtLeast(120f))
}

/** 보수적인 글자 폭 추정(한글·이모지 = 1.0em, ASCII = 0.60em, 공백 = 0.32em) — 줄 수 검증 테스트용. */
fun estimatedTextWidthDp(text: String, fontSp: Float): Float {
    var em = 0f
    for (ch in text) {
        em += when {
            ch == ' ' -> 0.32f
            ch.code < 128 -> 0.60f
            else -> 1.0f
        }
    }
    return em * fontSp
}

/** 1,240 처럼 세 자리 콤마. (자바 NumberFormat 대신 단순 구현) */
fun formatScore(v: Int): String {
    val s = v.toString()
    if (s.length <= 3) return s
    val sb = StringBuilder()
    val first = s.length % 3
    if (first > 0) sb.append(s, 0, first)
    var i = first
    while (i < s.length) {
        if (sb.isNotEmpty()) sb.append(',')
        sb.append(s, i, i + 3)
        i += 3
    }
    return sb.toString()
}
