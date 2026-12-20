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
