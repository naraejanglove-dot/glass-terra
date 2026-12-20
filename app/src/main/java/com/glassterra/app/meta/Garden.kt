package com.glassterra.app.meta

/**
 * 온실 메타 콘텐츠 데이터 — 온실 2곳(햇살 온실 · 달빛 온실)과 식물 6종, 온실 복원(v2.3 + Phase 3).
 *
 * Android 의존이 없는 순수 Kotlin 이라 단위 테스트(`GardenTest`)로 성장 비용·복원 단계·해금 조건을 검증한다.
 * 식물 이미지는 `ui/PlantArt.kt` 가 단계별로 코드 드로잉한다(미소녀 캐릭터 없음, 식물·화분만).
 */
enum class PlantRarity(val labelKo: String) {
    COMMON("일반"),
    RARE("희귀"),
    EPIC("에픽"),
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
    /** 자라나는 온실 id ([Garden.GREENHOUSE_SUNLIT] · [Garden.GREENHOUSE_MOONLIT]). */
    val greenhouseId: String = Garden.GREENHOUSE_SUNLIT,
)

/**
 * 온실 한 곳의 정의.
 *
 * @param id 내부 id (`sunlit` · `moonlit`)
 * @param name 화면 제목
 * @param englishSubtitle 헤더 보조 문구
 * @param tagline 한 줄 소개
 * @param unlockHint 잠겨 있을 때의 해금 조건 안내
 * @param plantIds 이 온실에서 자라는 식물 id 목록(3종)
 * @param restoreStepNames 복원 단계 이름(0~4, 5개)
 * @param unlockedByDefault 처음부터 열려 있는가
 */
data class GreenhouseDef(
    val id: String,
    val name: String,
    val englishSubtitle: String,
    val tagline: String,
    val unlockHint: String,
    val plantIds: List<String>,
    val restoreStepNames: List<String>,
    val unlockedByDefault: Boolean,
)

object Garden {

    // ---- 온실 id ----
    const val GREENHOUSE_SUNLIT = "sunlit"
    const val GREENHOUSE_MOONLIT = "moonlit"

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

    // ---- 온실 2곳 ----
    val SUNLIT_RESTORE_STEP_NAMES: List<String> = listOf(
        "잠든 온실",
        "바닥과 통로 정리",
        "유리창에 스민 빛",
        "분수와 등불",
        "완전히 깨어난 햇살 온실",
    )

    val MOONLIT_RESTORE_STEP_NAMES: List<String> = listOf(
        "잠든 달빛 온실",
        "은빛 통로 정리",
        "달빛이 스민 유리창",
        "별빛 분수와 등불",
        "달빛 아래 피어난 온실",
    )

    val GREENHOUSES: List<GreenhouseDef> = listOf(
        GreenhouseDef(
            id = GREENHOUSE_SUNLIT,
            name = "햇살 온실",
            englishSubtitle = "Sunlit Conservatory · 물방울로 식물을 키워 보세요",
            tagline = "밝고 따뜻한 유리 정원",
            unlockHint = "처음부터 열려 있어요",
            plantIds = listOf("sunfern", "dewbell", "glasslily"),
            restoreStepNames = SUNLIT_RESTORE_STEP_NAMES,
            unlockedByDefault = true,
        ),
        GreenhouseDef(
            id = GREENHOUSE_MOONLIT,
            name = "달빛 온실",
            englishSubtitle = "Moonlit Conservatory · 은빛 달빛 아래 피어나는 식물",
            tagline = "남색과 은빛, 신비로운 밤의 정원",
            unlockHint = "햇살 온실을 모두 복원하면 열려요",
            plantIds = listOf("moonmoss", "starorchid", "crystalfern"),
            restoreStepNames = MOONLIT_RESTORE_STEP_NAMES,
            unlockedByDefault = false,
        ),
    )

    fun greenhouse(id: String): GreenhouseDef = GREENHOUSES.firstOrNull { it.id == id }
        ?: error("알 수 없는 온실: $id")

    /** 달빛 온실 해금 조건: 햇살 온실 복원을 끝까지 마치면(step 4) 열린다. 테스트용 전체 열기로도 열린다. */
    fun isGreenhouseUnlocked(id: String, sunlitRestoreStep: Int, unlockAll: Boolean): Boolean {
        val def = greenhouse(id)
        if (def.unlockedByDefault) return true
        return unlockAll || sunlitRestoreStep >= RESTORE_MAX_STEPS
    }

    // ---- 식물 6종 (햇살 온실 3종 + 달빛 온실 3종) ----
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
            greenhouseId = GREENHOUSE_SUNLIT,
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
            greenhouseId = GREENHOUSE_SUNLIT,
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
            greenhouseId = GREENHOUSE_SUNLIT,
        ),
        PlantDef(
            id = "moonmoss",
            name = "달빛 이끼",
            rarity = PlantRarity.COMMON,
            tagline = "은빛 이슬을 머금은 융단 이끼",
            description = "달빛이 스며든 돌틈에서 자라는 푸른빛 이끼예요. 밤이 깊어지면 잔잔한 은빛으로 반짝이며 온실의 공기를 촉촉하게 지켜 줍니다.",
            source = "달빛 온실이 열리면 처음부터 자리 잡은 씨앗",
            growthCosts = GROWTH_COSTS,
            startsUnlocked = true,
            greenhouseId = GREENHOUSE_MOONLIT,
        ),
        PlantDef(
            id = "starorchid",
            name = "별빛 난초",
            rarity = PlantRarity.RARE,
            tagline = "별가루를 품은 밤의 난초",
            description = "한밤중에만 꽃잎을 여는 신비로운 난초예요. 꽃잎마다 작은 별빛이 맺혀 어두운 온실을 은은하게 비춰 줍니다.",
            source = "씨앗 1개로 깨우기 (달빛 온실을 연 뒤)",
            growthCosts = GROWTH_COSTS,
            startsUnlocked = false,
            greenhouseId = GREENHOUSE_MOONLIT,
        ),
        PlantDef(
            id = "crystalfern",
            name = "수정 양치",
            rarity = PlantRarity.EPIC,
            tagline = "달빛을 굳혀 피어난 수정 고사리",
            description = "달빛을 오래 머금은 잎이 투명한 수정처럼 굳어 버린 희귀 식물이에요. 잎맥을 따라 흐르는 은빛이 온실의 밤을 잔잔히 밝혀 줍니다.",
            source = "씨앗 1개로 깨우기 (달빛 온실 복원 보상)",
            growthCosts = GROWTH_COSTS,
            startsUnlocked = false,
            greenhouseId = GREENHOUSE_MOONLIT,
        ),
    )

    fun plant(id: String): PlantDef = PLANTS.firstOrNull { it.id == id }
        ?: error("알 수 없는 식물: $id")

    /** [greenhouseId] 온실에서 자라는 식물 목록. */
    fun plantsFor(greenhouseId: String): List<PlantDef> = PLANTS.filter { it.greenhouseId == greenhouseId }

    fun totalStagesOf(plant: PlantDef): Int = plant.growthCosts.size + 1

    // ---- 온실 복원 (별도 화폐 없이 스테이지 클리어로 진행도 누적, v2.3 §8-2 / v2.4 §2.3) ----
    const val RESTORE_POINTS_PER_STEP = 8
    const val RESTORE_MAX_STEPS = 4
    const val RESTORE_REWARD_DROPLETS = 10

    /** 햇살 온실 복원 단계 이름(기존 API 유지). */
    val RESTORE_STEP_NAMES: List<String> = SUNLIT_RESTORE_STEP_NAMES

    /** 클리어 1회로 쌓이는 온실 복원 포인트: 첫 클리어 2점, 재클리어 1점. */
    fun restorePointsForClear(firstClear: Boolean): Int = if (firstClear) 2 else 1

    /** 점수 → 온실 복원 단계(0~4). */
    fun restoreStep(points: Int): Int =
        (points / RESTORE_POINTS_PER_STEP).coerceIn(0, RESTORE_MAX_STEPS)

    /** 햇살 온실 복원 단계 이름(기존 API 유지). */
    fun restoreStepName(step: Int): String = restoreStepName(GREENHOUSE_SUNLIT, step)

    /** [greenhouseId] 온실의 복원 단계 이름. */
    fun restoreStepName(greenhouseId: String, step: Int): String {
        val names = greenhouse(greenhouseId).restoreStepNames
        return names[step.coerceIn(0, names.lastIndex)]
    }

    /** 다음 복원 단계까지 남은 포인트(이미 최대면 0). */
    fun pointsToNextRestore(points: Int): Int {
        val step = restoreStep(points)
        if (step >= RESTORE_MAX_STEPS) return 0
        return (step + 1) * RESTORE_POINTS_PER_STEP - points
    }

    /** 도감 수집 현황(발견 수, 개화 수) — 전체 6종 기준. */
    fun foundCount(unlocked: (String) -> Boolean): Int = PLANTS.count { unlocked(it.id) }

    fun bloomedCount(stageOf: (String) -> Int): Int = PLANTS.count { stageOf(it.id) >= MAX_STAGE }

    /** 특정 온실의 발견 수. */
    fun foundCountIn(greenhouseId: String, unlocked: (String) -> Boolean): Int =
        plantsFor(greenhouseId).count { unlocked(it.id) }

    /** 특정 온실의 개화 수. */
    fun bloomedCountIn(greenhouseId: String, stageOf: (String) -> Int): Int =
        plantsFor(greenhouseId).count { stageOf(it.id) >= MAX_STAGE }
}
