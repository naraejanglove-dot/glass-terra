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
