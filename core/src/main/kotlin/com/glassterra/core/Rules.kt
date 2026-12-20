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

    /** 봉인된 유리: 폭발 1회당 감소하는 내구도. */
    const val SEAL_DAMAGE_PER_EXPLOSION = 1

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

    // ------------------------------------------------------------------
    // Phase 2 — v2.7 특수 타일·장애물 수치 (docs/glass-terra-rules-v1.md 18장)
    // ------------------------------------------------------------------

    /** 봉인된 유리(장애물) 기본 내구도. 폭발이 일어날 때마다 1씩 줄고 0이면 해제된다. */
    const val SEAL_HP = 2

    /** 연쇄 폭발(2회 이상 폭발한 배치) 1회로 얻는 태양꽃 에너지. */
    const val SUNFLOWER_ENERGY_PER_CHAIN = 1

    /** 태양꽃 타일 1개를 만드는 데 필요한 에너지. */
    const val SUNFLOWER_CHARGE_COST = 3

    /** 한 스테이지에서 들고 있을 수 있는 태양꽃 타일 최대 개수. */
    const val SUNFLOWER_MAX_CHARGES = 2

    /** 태양꽃 타일이 즉시 폭발시킬 때 제거하는 최대 수량(일반 폭발과 같은 10개). */
    const val SUNFLOWER_REMOVE = 10

    /** 기본 프리즘 출현율(스테이지가 프리즘을 켰을 때의 기본값). */
    const val DEFAULT_PRISM_RATE = 0.08

    // ------------------------------------------------------------------
    // Phase 3 — v2.7 부스터·일일 도전 수치 (docs/glass-terra-rules-v1.md 23~25장)
    // ------------------------------------------------------------------

    /** 가지치기 가위: 선택한 일반 스택 하나를 수량과 관계없이 통째로 제거한다. 이동 횟수는 소모하지 않는다. */
    const val SCISSORS_REMOVE_ALL = -1

    /** 트레이 새로고침: 트레이 3칸을 모두 새 타일로 교체한다. 이동 횟수는 소모하지 않는다. */
    const val REFRESH_REPLACE_SLOTS = TRAY_SIZE

    /** 일일 도전: 클리어 기본 물방울. */
    const val DAILY_DROPLETS_CLEAR = 20

    /** 일일 도전: 별 3개 추가 물방울. */
    const val DAILY_DROPLETS_THREE_STAR = 5

    /** 일일 도전: 연속 클리어 1일 추가당 보너스 물방울(최대 3일분). */
    const val DAILY_STREAK_BONUS_DROPLETS = 5

    /** 일일 도전: 연속 클리어 보너스 물방울 상한 일수. */
    const val DAILY_STREAK_BONUS_MAX_DAYS = 3

    /** 일일 도전: 연속 클리어 며칠마다 씨앗 1개를 주는지. */
    const val DAILY_SEED_STREAK_STEP = 3

    /** 부스터 물방울 충전 비용(앱 상점). */
    const val BOOSTER_RECHARGE_DROPLETS = 10

    // ------------------------------------------------------------------
    // Phase 4 — 실패 이어하기(revive)·스테이지 30 수치 (docs/glass-terra-rules-v1.md 28장)
    // ------------------------------------------------------------------

    /** 이동 소진으로 실패했을 때 이어하기로 추가되는 이동 횟수(+3). */
    const val REVIVE_MOVES = 3

    /** 이어하기 1회에 드는 물방울 비용(앱에서 차감, 판당 1회). */
    const val REVIVE_DROPLETS = 15

    /** 이어하기 가능 횟수 (스테이지·판당 1회). */
    const val REVIVE_MAX_PER_GAME = 1
}
