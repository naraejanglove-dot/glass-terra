package com.glassterra.core

/** 스테이지 초기 보드 프리필 타일 하나. */
data class InitialTile(val q: Int, val r: Int, val color: TileColor, val count: Int) {
    val coord: HexCoord get() = HexCoord(q, r)
}

/** 봉인된 유리(장애물, v2.7 §4.1) 칸 하나. [hp] 는 폭발이 일어날 때마다 1씩 줄어 0이 되면 해제된다. */
data class SealedCell(val q: Int, val r: Int, val hp: Int = Rules.SEAL_HP) {
    val coord: HexCoord get() = HexCoord(q, r)
}

/** 목표 유형 (규칙 v1 + Phase 2 봉인 해제). 점수 목표는 구조만 열어 두고 아직 쓰지 않는다. */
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

    /** 봉인된 유리 해제 횟수 (Phase 2, v2.7 §4.1). */
    SEAL_BREAKS,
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
 * @param stage 1~15 (1~10 규칙 v1, 11~15 Phase 2)
 * @param title 스테이지 이름 (v2.5)
 * @param subtitle 한 줄 설명
 * @param hint 플레이 화면의 한 줄 힌트 (v2.8: 긴 튜토리얼 대신 한 줄 안내)
 * @param moves 최대 배치 수(이동 수). 0이 되고 목표 미달이면 실패.
 * @param initialTiles 초기 보드 프리필
 * @param initialTray 선택. 초기 트레이 3칸을 고정할 때 쓴다(없으면 생성기가 뽑는다). "prism" 가능.
 * @param goals 목표 목록 (모두 만족하면 클리어)
 * @param star2Score 별 2개 기준 최종 점수
 * @param star3Score 별 3개 기준 최종 점수
 * @param dropletsClear 클리어 시 기본 물방울
 * @param seedFirstClear 최초 클리어 씨앗 (마일스톤 = 1)
 * @param prismRate 트레이 보충 시 프리즘 타일이 나올 확률(0 이면 프리즘 비활성, v2.7 §2.1)
 * @param sunflowerEnabled 태양꽃 에너지·타일 사용 가능 여부(v2.7 §2.2)
 * @param sunflowerStart 스테이지 시작 시 들고 시작하는 태양꽃 타일 개수(튜토리얼용)
 * @param sealed 봉인된 유리 칸 목록(v2.7 §4.1)
 * @param scissorStart 스테이지 시작 시 무료로 들고 시작하는 가위 개수(Phase 3, v2.7 §3.1)
 * @param refreshStart 스테이지 시작 시 무료로 들고 시작하는 트레이 새로고침 개수(Phase 3, v2.7 §3.2)
 * @param scissorReward 최초 클리어 보상 가위 개수
 * @param refreshReward 최초 클리어 보상 트레이 새로고침 개수
 * @param dailyDate 일일 도전이면 그 날짜(YYYY-MM-DD), 일반 스테이지면 null(Phase 3)
 * @param droughtGuardColors 목표 색 가뭄 완화 대상 색(R1 옵션, 기본 꺼짐)
 * @param droughtGuardMaxGap 대상 색이 나오지 않아도 되는 최대 연속 횟수(0 = 꺼짐, R1 옵션)
 */
data class StageConfig(
    val stage: Int,
    val title: String,
    val subtitle: String,
    val hint: String,
    val moves: Int,
    val initialTiles: List<InitialTile>,
    val initialTray: List<TrayTile>?,
    val goals: List<Goal>,
    val star2Score: Int,
    val star3Score: Int,
    val dropletsClear: Int = Rules.DROPLETS_ON_CLEAR,
    val seedFirstClear: Int = 0,
    val prismRate: Double = 0.0,
    val sunflowerEnabled: Boolean = false,
    val sunflowerStart: Int = 0,
    val sealed: List<SealedCell> = emptyList(),
    val scissorStart: Int = 0,
    val refreshStart: Int = 0,
    val scissorReward: Int = 0,
    val refreshReward: Int = 0,
    val dailyDate: String? = null,
    val droughtGuardColors: List<TileColor> = emptyList(),
    val droughtGuardMaxGap: Int = 0,
) {
    init {
        require(moves > 0) { "moves 는 1 이상이어야 합니다." }
        require(goals.isNotEmpty()) { "목표가 비어 있습니다." }
        require(star3Score >= star2Score) { "star3Score 는 star2Score 이상이어야 합니다." }
        initialTray?.let { require(it.size == Rules.TRAY_SIZE) { "initialTray 는 3칸이어야 합니다." } }
        require(prismRate in 0.0..1.0) { "prismRate 는 0~1 이어야 합니다: $prismRate" }
        require(sunflowerStart in 0..Rules.SUNFLOWER_MAX_CHARGES) {
            "sunflowerStart 는 0~${Rules.SUNFLOWER_MAX_CHARGES} 이어야 합니다: $sunflowerStart"
        }
        require(scissorStart >= 0) { "scissorStart 는 0 이상이어야 합니다: $scissorStart" }
        require(refreshStart >= 0) { "refreshStart 는 0 이상이어야 합니다: $refreshStart" }
        require(scissorReward >= 0) { "scissorReward 는 0 이상이어야 합니다: $scissorReward" }
        require(refreshReward >= 0) { "refreshReward 는 0 이상이어야 합니다: $refreshReward" }
        if (dailyDate != null) {
            require(Regex("\\d{4}-\\d{2}-\\d{2}").matches(dailyDate)) { "dailyDate 형식은 YYYY-MM-DD 입니다: $dailyDate" }
        }
        require(droughtGuardMaxGap in 0..7) { "droughtGuardMaxGap 은 0~7 이어야 합니다: $droughtGuardMaxGap" }
        require(droughtGuardMaxGap == 0 || droughtGuardColors.isNotEmpty()) {
            "droughtGuardMaxGap 을 켜려면 droughtGuardColors 가 필요합니다."
        }
    }

    /** 프리즘 타일이 등장하는 스테이지인가. */
    val hasPrism: Boolean get() = prismRate > 0.0

    /** 일일 도전 설정인가. */
    val isDaily: Boolean get() = dailyDate != null

    /** 이 스테이지의 초기 보드(초기 타일 + 봉인된 유리). */
    fun createBoard(): Board = Board.of(initialTiles, sealed.map { it.coord to it.hp })
}
