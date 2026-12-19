package com.glassterra.core

/** 스테이지 초기 보드 프리필 타일 하나. */
data class InitialTile(val q: Int, val r: Int, val color: TileColor, val count: Int) {
    val coord: HexCoord get() = HexCoord(q, r)
}

/** 목표 유형 (규칙 v1). 점수 목표는 구조만 열어 두고 2차에서 사용한다. */
enum class GoalType {
    /** 전체 폭발 횟수. */
    TOTAL_EXPLOSIONS,

    /** 특정 색 폭발 횟수. */
    COLOR_EXPLOSIONS,

    /** 연쇄 폭발(한 배치에서 2회 이상 폭발) 횟수. */
    CHAIN_BURSTS,

    /** 한 배치에서 최대로 이어지는 폭발 수(연쇄 길이). */
    MAX_CHAIN,

    /** 누적 점수(2차 예정). */
    SCORE,
}

/** 스테이지 목표 한 줄. */
data class Goal(val type: GoalType, val target: Int, val color: TileColor? = null) {
    init {
        require(target > 0) { "목표 수치는 1 이상이어야 합니다: $type $target" }
        if (type == GoalType.COLOR_EXPLOSIONS) {
            requireNotNull(color) { "COLOR_EXPLOSIONS 목표에는 color 가 필요합니다." }
        }
    }

    fun toJson(): String = buildString {
        append("{\"type\":\"").append(type.name).append("\",\"target\":").append(target)
        if (color != null) append(",\"color\":\"").append(color.code).append("\"")
        append("}")
    }
}

/**
 * 스테이지 한 개의 정의. `core/src/main/resources/stages.json` 에서 읽는다.
 *
 * @param stage 1~10
 * @param title 스테이지 이름 (v2.5)
 * @param subtitle 한 줄 설명
 * @param hint 플레이 화면의 한 줄 힌트 (v2.8: 긴 튜토리얼 대신 한 줄 안내)
 * @param moves 최대 배치 수(이동 수). 0이 되고 목표 미달이면 실패.
 * @param initialTiles 초기 보드 프리필
 * @param initialTray 선택. 초기 트레이 3칸을 고정할 때 쓴다(없으면 생성기가 뽑는다).
 * @param goals 목표 목록 (모두 만족하면 클리어)
 * @param star2Score 별 2개 기준 최종 점수
 * @param star3Score 별 3개 기준 최종 점수
 * @param dropletsClear 클리어 시 기본 물방울
 * @param seedFirstClear 최초 클리어 씨앗 (5·10 마일스톤 = 1)
 */
data class StageConfig(
    val stage: Int,
    val title: String,
    val subtitle: String,
    val hint: String,
    val moves: Int,
    val initialTiles: List<InitialTile>,
    val initialTray: List<TileColor>?,
    val goals: List<Goal>,
    val star2Score: Int,
    val star3Score: Int,
    val dropletsClear: Int = Rules.DROPLETS_ON_CLEAR,
    val seedFirstClear: Int = 0,
) {
    init {
        require(moves > 0) { "moves 는 1 이상이어야 합니다." }
        require(goals.isNotEmpty()) { "목표가 비어 있습니다." }
        require(star3Score >= star2Score) { "star3Score 는 star2Score 이상이어야 합니다." }
        initialTray?.let { require(it.size == Rules.TRAY_SIZE) { "initialTray 는 3칸이어야 합니다." } }
    }

    /** 이 스테이지의 초기 보드. */
    fun createBoard(): Board = Board.of(initialTiles)
}
