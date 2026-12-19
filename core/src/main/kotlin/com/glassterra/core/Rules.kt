package com.glassterra.core

/**
 * 규칙 v1의 고정 수치. `docs/glass-terra-rules-v1.md` 12장(점수·별·물방울)과 같은 값이어야 한다.
 */
object Rules {
    /** 보드 칸 수 (3/4/5/6/5/4/3). */
    const val BOARD_SIZE = 30

    /** 행별 칸 수 (위 → 아래). */
    val ROW_SIZES: List<Int> = listOf(3, 4, 5, 6, 5, 4, 3)

    /** 트레이 칸 수. */
    const val TRAY_SIZE = 3

    /** 폭발 임계치: 같은 색 타일이 이 수량 이상이 되면 자동 폭발한다. */
    const val EXPLOSION_THRESHOLD = 10

    /** 폭발 1회에 제거되는 수량. */
    const val EXPLOSION_REMOVE = 10

    /** 파문 규칙 v1: 폭발한 칸과 육각 인접한 같은 색 스택에 더해지는 수량. */
    const val RIPPLE_AMOUNT = 1

    /** 기본 폭발 점수. 한 번의 폭발 묶음에서 n번째 폭발은 n × 이 값. */
    const val BASE_EXPLOSION_SCORE = 100

    /** 클리어 시 남은 이동 1회당 보너스 점수. */
    const val REMAINING_MOVE_SCORE = 20

    /** 스테이지 클리어 보너스 점수. */
    const val CLEAR_BONUS_SCORE = 300

    /** 클리어 시 기본 물방울. */
    const val DROPLETS_ON_CLEAR = 10

    /** 최초 클리어 추가 물방울. */
    const val DROPLETS_FIRST_CLEAR = 10

    /** 별 3개 달성 추가 물방울. */
    const val DROPLETS_THREE_STAR = 5

    /** 스테이지 5·10(마일스톤) 최초 클리어 씨앗 수. */
    const val SEEDS_MILESTONE_FIRST_CLEAR = 1

    /** 별 등급 수. 1★ = 클리어, 2★·3★ = 스테이지별 점수 기준. */
    const val MAX_STARS = 3
}
