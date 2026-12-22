package com.glassterra.app.meta

/**
 * GLASS TERRA R2 — 1차 버티컬 슬라이스 노출 범위 (R0 결정 3).
 *
 * 출시 1차에서는 **햇살 온실 1곳 · 식물 3~5종 · 스테이지 1~10**만 UI에 노출한다.
 * 스테이지 11~30 과 가을·달빛·겨울 온실, 나머지 식물 데이터·에셋은 **삭제하지 않고 그대로 보존**한 채
 * UI 진입만 숨기거나 `COMING SOON` 잠금 배지로 처리한다.
 *
 * Android 의존이 없는 순수 Kotlin 이라 단위 테스트(`VerticalSliceTest`)로 검증한다.
 */
object VerticalSlice {

    /** 1차 노출 마지막 스테이지 번호(포함). 스테이지 1~10 만 노출한다. */
    const val VISIBLE_STAGE_COUNT = 10

    /** 잠금 배지 문구(영문 짧은 라벨 — 텍스트 최소화). */
    const val COMING_SOON_LABEL = "COMING SOON"

    /** 1차 노출 온실 id 목록 — 햇살 온실 1곳. */
    val visibleGreenhouseIds: List<String> = listOf(Garden.GREENHOUSE_SUNLIT)

    /** 스테이지 번호가 1차 노출 범위인가. */
    fun isStageExposed(stage: Int): Boolean = stage in 1..VISIBLE_STAGE_COUNT

    /** 스테이지 번호가 1차 범위 밖의 `COMING SOON` 잠금 대상인가. */
    fun isStageComingSoon(stage: Int): Boolean = stage > VISIBLE_STAGE_COUNT

    /** 1차 노출 온실(햇살 온실)인가. */
    fun isGreenhouseExposed(greenhouseId: String): Boolean = greenhouseId in visibleGreenhouseIds

    /** 1차 노출 온실 정의 목록(햇살 온실 1곳). */
    fun exposedGreenhouses(): List<GreenhouseDef> =
        Garden.GREENHOUSES.filter { isGreenhouseExposed(it.id) }

    /** 1차 노출 범위 밖의 온실 목록(가을·달빛·겨울) — 데이터는 보존, UI 에서는 잠금 배지만. */
    fun comingSoonGreenhouses(): List<GreenhouseDef> =
        Garden.GREENHOUSES.filter { !isGreenhouseExposed(it.id) }

    /** 1차 노출 식물 목록 — 햇살 온실 3종(햇살 고사리·이슬방울 종·유리 백합). */
    fun exposedPlants(): List<PlantDef> =
        Garden.PLANTS.filter { isGreenhouseExposed(it.greenhouseId) }

    /** 1차 노출 범위 밖의 식물 수(도감에서 `COMING SOON` 으로 안내). */
    fun comingSoonPlantCount(): Int = Garden.PLANTS.size - exposedPlants().size

    /** 1차 노출 스테이지 설정 목록(스테이지 1~10). */
    fun exposedStages(all: List<com.glassterra.core.StageConfig>): List<com.glassterra.core.StageConfig> =
        all.filter { isStageExposed(it.stage) }

    /** 1차 노출 범위 밖 스테이지 수(11~30 → 20개). */
    fun comingSoonStageCount(all: List<com.glassterra.core.StageConfig>): Int =
        all.count { isStageComingSoon(it.stage) }
}
