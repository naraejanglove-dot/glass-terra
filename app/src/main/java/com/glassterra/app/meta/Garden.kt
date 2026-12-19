package com.glassterra.app.meta

/**
 * 햇살 온실(Sunlit Conservatory) 메타 콘텐츠 데이터 — 식물 3종과 온실 복원(v2.3).
 *
 * Android 의존이 없는 순수 Kotlin 이라 단위 테스트(`GardenTest`)로 성장 비용·복원 단계를 검증한다.
 * 식물 이미지는 `ui/PlantArt.kt` 가 단계별로 코드 드로잉한다(미소녀 캐릭터 없음, 식물·화분만).
 */
enum class PlantRarity(val labelKo: String) {
    COMMON("일반"),
    RARE("희귀"),
}

data class PlantDef(
    val id: String,
    val name: String,
    val rarity: PlantRarity,
    val tagline: String,
    val description: String,
    val source: String,
    /** 씨앗→새싹(0), 새싹→봉오리(1), 봉오리→개화(2) 에 드는 물방울. */
    val growthCosts: List<Int>,
    /** 온실에 처음부터 자리 잡고 있는 식물인가(나머지는 씨앗으로 깨운다). */
    val startsUnlocked: Boolean,
)

object Garden {

    // ---- 성장 단계 ----
    const val STAGE_SEED = 0
    const val STAGE_SPROUT = 1
    const val STAGE_BUD = 2
    const val STAGE_BLOOM = 3
    const val MAX_STAGE = STAGE_BLOOM
    const val STAGE_COUNT = 4

    /** 성장에 쓰는 물방울 비용(규칙 v1 11.3 / v2.4 초안: 10 / 20 / 30). */
    val GROWTH_COSTS: List<Int> = listOf(10, 20, 30)

    /** 씨앗 1개로 잠긴 식물을 깨우는 비용. */
    const val UNLOCK_SEED_COST = 1

    val STAGE_NAMES: List<String> = listOf("씨앗", "새싹", "봉오리", "개화")

    fun stageName(stage: Int): String = STAGE_NAMES[stage.coerceIn(0, MAX_STAGE)]

    /** 이 식물이 다음 단계로 자라는 데 필요한 물방울. 다 피었으면 null. */
    fun nextCost(plant: PlantDef, stage: Int): Int? =
        if (stage >= MAX_STAGE) null else plant.growthCosts.getOrElse(stage) { GROWTH_COSTS.last() }

    /** 물방울이 충분한가. */
    fun canGrow(plant: PlantDef, stage: Int, droplets: Int): Boolean {
        val cost = nextCost(plant, stage) ?: return false
        return droplets >= cost
    }

    // ---- 식물 3종 ----
    val PLANTS: List<PlantDef> = listOf(
        PlantDef(
            id = "sunfern",
            name = "햇살 고사리",
            rarity = PlantRarity.COMMON,
            tagline = "햇살을 닮은 잎사귀",
            description = "잠든 온실에 처음 돌아온 작은 빛을 따라 싹을 틔운 고사리예요. 잎 끝마다 모인 햇살이 개화하면 작은 황금 꽃망울로 반짝입니다.",
            source = "햇살 온실에 처음부터 자리 잡은 씨앗",
            growthCosts = GROWTH_COSTS,
            startsUnlocked = true,
        ),
        PlantDef(
            id = "dewbell",
            name = "이슬방울 종",
            rarity = PlantRarity.COMMON,
            tagline = "아침 이슬을 머금은 종꽃",
            description = "퍼즐을 풀어 모은 물방울을 닮은 푸른 종꽃이에요. 꽃잎 안에 맺힌 이슬이 온실의 공기를 맑게 가라앉혀 줍니다.",
            source = "스테이지 5·10·15 첫 클리어 보상 씨앗 1개로 깨우기",
            growthCosts = GROWTH_COSTS,
            startsUnlocked = false,
        ),
        PlantDef(
            id = "glasslily",
            name = "유리 백합",
            rarity = PlantRarity.RARE,
            tagline = "빛을 통해 깨어나는 유리 꽃",
            description = "유리 온실의 빛을 고스란히 품은 희귀 식물이에요. 봉오리가 열리는 순간 꽃잎마다 무지갯빛이 흐르며 온실 전체를 밝혀 줍니다.",
            source = "씨앗 1개로 깨우기 (마일스톤 스테이지 첫 클리어 보상)",
            growthCosts = GROWTH_COSTS,
            startsUnlocked = false,
        ),
    )

    fun plant(id: String): PlantDef = PLANTS.firstOrNull { it.id == id }
        ?: error("알 수 없는 식물: $id")

    fun totalStagesOf(plant: PlantDef): Int = plant.growthCosts.size + 1

    // ---- 햇살 온실 복원 (별도 화폐 없이 스테이지 클리어로 진행도 누적, v2.3 §8-2 / v2.4 §2.3) ----
    const val RESTORE_POINTS_PER_STEP = 8
    const val RESTORE_MAX_STEPS = 4
    const val RESTORE_REWARD_DROPLETS = 10

    val RESTORE_STEP_NAMES: List<String> = listOf(
        "잠든 온실",
        "바닥과 통로 정리",
        "유리창에 스민 빛",
        "분수와 등불",
        "완전히 깨어난 햇살 온실",
    )

    /** 클리어 1회로 쌓이는 온실 복원 포인트: 첫 클리어 2점, 재클리어 1점. */
    fun restorePointsForClear(firstClear: Boolean): Int = if (firstClear) 2 else 1

    /** 점수 → 온실 복원 단계(0~4). */
    fun restoreStep(points: Int): Int =
        (points / RESTORE_POINTS_PER_STEP).coerceIn(0, RESTORE_MAX_STEPS)

    fun restoreStepName(step: Int): String = RESTORE_STEP_NAMES[step.coerceIn(0, RESTORE_MAX_STEPS)]

    /** 다음 복원 단계까지 남은 포인트(이미 최대면 0). */
    fun pointsToNextRestore(points: Int): Int {
        val step = restoreStep(points)
        if (step >= RESTORE_MAX_STEPS) return 0
        return (step + 1) * RESTORE_POINTS_PER_STEP - points
    }

    /** 도감 수집 현황(발견 수, 개화 수). */
    fun foundCount(unlocked: (String) -> Boolean): Int = PLANTS.count { unlocked(it.id) }

    fun bloomedCount(stageOf: (String) -> Int): Int = PLANTS.count { stageOf(it.id) >= MAX_STAGE }
}
