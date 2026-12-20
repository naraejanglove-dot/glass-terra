package com.glassterra.core

/**
 * 부스터 종류 (Phase 3, v2.7 §3).
 *
 * - [SCISSORS] 가지치기 가위: 선택한 일반 스택 하나를 수량·색상과 관계없이 통째로 제거한다.
 *   봉인된 유리(장애물) 칸에는 사용할 수 없다. 이동 횟수를 소모하지 않는다.
 * - [REFRESH] 트레이 새로고침: 하단 3슬롯 트레이를 새 타일 3장으로 즉시 교체한다.
 *   교체 전 타일은 반환되지 않으며, 새로고침 직후에는 다시 사용할 수 없다(다음 타일을 놓으면 풀린다).
 *   이동 횟수를 소모하지 않는다.
 */
enum class BoosterKind(val code: String, val labelKo: String) {
    SCISSORS("scissors", "가위"),
    REFRESH("refresh", "트레이 새로고침"),
}
