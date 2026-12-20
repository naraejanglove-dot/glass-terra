package com.glassterra.app.meta

/**
 * 온실 메타 콘텐츠 데이터 — 온실 4곳(햇살 온실 · 가을 온실 · 달빛 온실 · 겨울 온실)과 식물 12종, 온실 복원(v2.3 + Phase 3·4·5).
 *
 * Android 의존이 없는 순수 Kotlin 이라 단위 테스트(`GardenTest`)로 성장 비용·복원 단계·해금 조건을 검증한다.
 * 식물 이미지는 `ui/PlantArt.kt` 가 단계별로 코드 드로잉한다(미소녀 캐릭터 없음, 식물·화분만).
 * v2.0·v2.3 테마 순서(4온실): 햇살 → 가을(단풍·호박빛) → 달빛 → 겨울(눈과 얼음, 크리스털 장식).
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
    /** 자라나는 온실 id ([Garden.GREENHOUSE_SUNLIT] · [Garden.GREENHOUSE_AUTUMN] · [Garden.GREENHOUSE_MOONLIT] · [Garden.GREENHOUSE_WINTER]). */
    val greenhouseId: String = Garden.GREENHOUSE_SUNLIT,
    /** 온실에서 식물을 탭했을 때 보여 주는 도감 한 줄 코멘트(Phase 4, 여러 개를 돌아가며 보여 준다). */
    val tapComments: List<String> = emptyList(),
)

/**
 * 온실 한 곳의 정의.
 *
 * @param id 내부 id (`sunlit` · `autumn` · `moonlit` · `winter`)
 * @param name 화면 제목
 * @param englishSubtitle 헤더 보조 문구
 * @param tagline 한 줄 소개
 * @param unlockHint 잠겨 있을 때의 해금 조건 안내
 * @param plantIds 이 온실에서 자라는 식물 id 목록(3종)
 * @param restoreStepNames 복원 단계 이름(0~4, 5개)
 * @param unlockedByDefault 처음부터 열려 있는가
 * @param prereqId 이 온실을 열려면 복원을 끝내야 하는 앞 온실 id (처음부터 열려 있으면 null)
 * @param restorePointsPerStep 복원 1단계에 필요한 포인트(Phase 5: 챕터 스테이지 수에 맞춰 10스테이지 챕터 8점 · 5스테이지 챕터 4점)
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
    val prereqId: String? = null,
    val restorePointsPerStep: Int = 8,
)

/** 장식 스타일 하나(기본·유리·오크). */
data class DecoStyle(val id: String, val name: String, val caption: String)

/**
 * 온실 꾸미기(v2.10 5장) 장식 스냅 슬롯 하나.
 *
 * 온실 장면에 미리 정해 둔 고정 위치(스냅 슬롯)에 놓이는 장식으로, 복원 [unlockStep] 단계(1~4)에 해금된다.
 * 장식은 시각 요소만 바꾸며 퍼즐 밸런스·점수에는 영향을 주지 않는다(인물·미소녀 없음).
 */
data class DecoSlotDef(
    val id: String,
    val name: String,
    val unlockStep: Int,
    val caption: String,
    val styles: List<DecoStyle>,
)

object Garden {

    // ---- 온실 id ----
    const val GREENHOUSE_SUNLIT = "sunlit"
    const val GREENHOUSE_AUTUMN = "autumn"
    const val GREENHOUSE_MOONLIT = "moonlit"
    const val GREENHOUSE_WINTER = "winter"

    // ---- 온실 복원 상수 (GREENHOUSES 초기화에서 쓰므로 앞에 둔다) ----
    const val RESTORE_POINTS_PER_STEP = 8
    const val RESTORE_MAX_STEPS = 4
    const val RESTORE_REWARD_DROPLETS = 10

    /** 5스테이지짜리 짧은 챕터(11~15 가을 온실 · 16~20 달빛 온실)의 복원 1단계 포인트(Phase 5). */
    const val RESTORE_POINTS_PER_STEP_SHORT = 4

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

    // ---- 온실 4곳 (햇살 → 가을 → 달빛 → 겨울) ----
    val SUNLIT_RESTORE_STEP_NAMES: List<String> = listOf(
        "잠든 온실",
        "바닥과 통로 정리",
        "유리창에 스민 빛",
        "분수와 등불",
        "완전히 깨어난 햇살 온실",
    )

    val AUTUMN_RESTORE_STEP_NAMES: List<String> = listOf(
        "잠든 가을 온실",
        "낙엽 쓸어낸 돌바닥",
        "단풍빛 스민 유리창",
        "호박등과 등불",
        "단풍 아래 피어난 가을 온실",
    )

    val MOONLIT_RESTORE_STEP_NAMES: List<String> = listOf(
        "잠든 달빛 온실",
        "은빛 통로 정리",
        "달빛이 스민 유리창",
        "별빛 분수와 등불",
        "달빛 아래 피어난 온실",
    )

    val WINTER_RESTORE_STEP_NAMES: List<String> = listOf(
        "잠든 겨울 온실",
        "눈 치운 돌바닥",
        "서리 녹은 유리창",
        "얼음 분수와 등불",
        "눈꽃 아래 빛나는 겨울 온실",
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
            restorePointsPerStep = RESTORE_POINTS_PER_STEP,
        ),
        GreenhouseDef(
            id = GREENHOUSE_AUTUMN,
            name = "가을 온실",
            englishSubtitle = "Autumn Conservatory · 단풍과 호박빛이 머무는 가을 정원",
            tagline = "단풍과 호박빛, 따뜻한 햇살의 정원",
            unlockHint = "햇살 온실을 모두 복원하면 열려요",
            plantIds = listOf("maplebonsai", "pumpkinlantern", "goldchrys"),
            restoreStepNames = AUTUMN_RESTORE_STEP_NAMES,
            unlockedByDefault = false,
            prereqId = GREENHOUSE_SUNLIT,
            restorePointsPerStep = RESTORE_POINTS_PER_STEP_SHORT,
        ),
        GreenhouseDef(
            id = GREENHOUSE_MOONLIT,
            name = "달빛 온실",
            englishSubtitle = "Moonlit Conservatory · 은빛 달빛 아래 피어나는 식물",
            tagline = "남색과 은빛, 신비로운 밤의 정원",
            unlockHint = "가을 온실을 모두 복원하면 열려요",
            plantIds = listOf("moonmoss", "starorchid", "crystalfern"),
            restoreStepNames = MOONLIT_RESTORE_STEP_NAMES,
            unlockedByDefault = false,
            prereqId = GREENHOUSE_AUTUMN,
            restorePointsPerStep = RESTORE_POINTS_PER_STEP_SHORT,
        ),
        GreenhouseDef(
            id = GREENHOUSE_WINTER,
            name = "겨울 온실",
            englishSubtitle = "Winter Conservatory · 눈과 얼음, 크리스털이 반짝이는 식물",
            tagline = "눈과 얼음, 크리스털 장식",
            unlockHint = "달빛 온실을 모두 복원하면 열려요",
            plantIds = listOf("frostpine", "iciclebell", "icelily"),
            restoreStepNames = WINTER_RESTORE_STEP_NAMES,
            unlockedByDefault = false,
            prereqId = GREENHOUSE_MOONLIT,
            restorePointsPerStep = RESTORE_POINTS_PER_STEP,
        ),
    )

    fun greenhouse(id: String): GreenhouseDef = GREENHOUSES.firstOrNull { it.id == id }
        ?: error("알 수 없는 온실: $id")

    /** [id] 온실을 열려면 복원을 끝내야 하는 앞 온실(없으면 null). */
    fun prerequisiteOf(id: String): GreenhouseDef? = greenhouse(id).prereqId?.let { greenhouse(it) }

    /**
     * 온실 [id] 가 열려 있는가(Phase 5: 온실 4곳 체인 — 햇살 → 가을 → 달빛 → 겨울).
     * - 햇살 온실: 처음부터 열림
     * - 가을 온실: 햇살 온실 복원 4단계(완전 복원)
     * - 달빛 온실: 가을 온실 복원 4단계(완전 복원)
     * - 겨울 온실: 달빛 온실 복원 4단계(완전 복원)
     * 테스트용 전체 열기([unlockAll])로도 4개 모두 열린다.
     */
    fun isGreenhouseUnlocked(id: String, restoreStepOf: (String) -> Int, unlockAll: Boolean): Boolean {
        val def = greenhouse(id)
        if (def.unlockedByDefault) return true
        if (unlockAll) return true
        val pre = def.prereqId ?: return true
        return restoreStepOf(pre) >= RESTORE_MAX_STEPS
    }

    // ---- 식물 12종 (햇살 3종 + 가을 3종 + 달빛 3종 + 겨울 3종) ----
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
            tapComments = listOf(
                "잎 끝에 모인 햇살이 간질간질해요.",
                "오늘도 햇살을 한 입 머금었어요.",
                "고사리 잎이 부채처럼 펼쳐졌어요.",
            ),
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
            tapComments = listOf(
                "종꽃 안에 이슬이 반짝여요.",
                "톡 건드리면 맑은 소리가 날 것 같아요.",
                "오늘의 이슬은 유난히 맑아요.",
            ),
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
            tapComments = listOf(
                "꽃잎마다 무지갯빛이 흘러요.",
                "유리처럼 맑은 향기가 느껴져요.",
                "햇살이 꽃잎을 통과해 반짝여요.",
            ),
        ),
        PlantDef(
            id = "maplebonsai",
            name = "단풍 분재",
            rarity = PlantRarity.COMMON,
            tagline = "단풍빛을 머금은 작은 분재",
            description = "가을 온실의 따뜻한 햇살을 머금고 붉게 물든 작은 단풍 분재예요. 가지마다 봉오리가 맺히면 잎 사이로 호박빛 꽃송이가 피어나 가을 공기를 한층 더 따스하게 채워 줍니다.",
            source = "가을 온실이 열리면 처음부터 자리 잡은 씨앗",
            growthCosts = GROWTH_COSTS,
            startsUnlocked = true,
            greenhouseId = GREENHOUSE_AUTUMN,
            tapComments = listOf(
                "단풍잎이 햇살에 반짝 붉어요.",
                "잎 하나가 살랑하고 내려앉았어요.",
                "호박빛 향기가 은은하게 풍겨요.",
            ),
        ),
        PlantDef(
            id = "pumpkinlantern",
            name = "호박등 꽃",
            rarity = PlantRarity.RARE,
            tagline = "호박등처럼 반짝이는 주황 꽃",
            description = "둥근 주황 꽃잎이 작은 호박 등불처럼 벌어지는 희귀 식물이에요. 꽃 한가운데의 황금빛이 어스름한 가을 저녁 온실을 포근하게 밝혀 줍니다.",
            source = "씨앗 1개로 깨우기 (가을 온실을 연 뒤)",
            growthCosts = GROWTH_COSTS,
            startsUnlocked = false,
            greenhouseId = GREENHOUSE_AUTUMN,
            tapComments = listOf(
                "호박등 안쪽에서 주황빛이 새어 나와요.",
                "둥근 꽃잎이 등불처럼 반짝여요.",
                "가을 저녁이 떠오르는 따뜻한 빛이에요.",
            ),
        ),
        PlantDef(
            id = "goldchrys",
            name = "황금 국화",
            rarity = PlantRarity.EPIC,
            tagline = "가을의 마지막 햇살을 모은 국화",
            description = "가을 햇살을 한 겹 한 겹 모아 피어난 전설 같은 국화예요. 겹겹이 터지는 황금 꽃잎에서 쏟아지는 빛가루가 가을 온실을 가장 화사하게 물들입니다.",
            source = "씨앗 1개로 깨우기 (가을 온실 복원 보상)",
            growthCosts = GROWTH_COSTS,
            startsUnlocked = false,
            greenhouseId = GREENHOUSE_AUTUMN,
            tapComments = listOf(
                "겹겹이 핀 꽃잎마다 황금빛이 흘러요.",
                "국화 향이 가을 햇살처럼 따뜻해요.",
                "꽃가루가 금빛으로 반짝 흩날려요.",
            ),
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
            tapComments = listOf(
                "보송보송한 이끼가 달빛을 머금었어요.",
                "밤이 깊어질수록 더 은빛으로 빛나요.",
                "발끝이 살짝 젖을 것 같은 촉촉함이에요.",
            ),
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
            tapComments = listOf(
                "꽃잎에 맺힌 별가루가 반짝여요.",
                "한밤중에만 피는 신비한 난초예요.",
                "별빛이 꽃술에서 조용히 흔들려요.",
            ),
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
            tapComments = listOf(
                "잎맥을 따라 은빛이 흐르고 있어요.",
                "수정처럼 맑은 소리가 들리는 것 같아요.",
                "달빛을 오래 머금은 잎이 반짝여요.",
            ),
        ),
        PlantDef(
            id = "frostpine",
            name = "서리 소나무",
            rarity = PlantRarity.COMMON,
            tagline = "서리꽃을 두른 작은 소나무",
            description = "겨울 온실의 차가운 공기를 버텨 낸 작은 소나무예요. 바늘잎 끝마다 서리가 꽃처럼 맺혀 햇살이 들면 눈부시게 반짝입니다.",
            source = "겨울 온실이 열리면 처음부터 자리 잡은 씨앗",
            growthCosts = GROWTH_COSTS,
            startsUnlocked = true,
            greenhouseId = GREENHOUSE_WINTER,
            tapComments = listOf(
                "바늘잎 끝의 서리가 사각사각 빛나요.",
                "소나무 향에 겨울 공기가 섞여 있어요.",
                "서리꽃이 잠깐 눈처럼 흩날려요.",
            ),
        ),
        PlantDef(
            id = "iciclebell",
            name = "고드름 초롱",
            rarity = PlantRarity.RARE,
            tagline = "고드름처럼 매달린 얼음 초롱꽃",
            description = "얼음처럼 투명한 꽃잎이 고드름처럼 아래로 매달린 신비로운 식물이에요. 초롱 안쪽에서 새어 나오는 푸른빛이 눈 내린 밤을 밝혀 줍니다.",
            source = "씨앗 1개로 깨우기 (겨울 온실을 연 뒤)",
            growthCosts = GROWTH_COSTS,
            startsUnlocked = false,
            greenhouseId = GREENHOUSE_WINTER,
            tapComments = listOf(
                "고드름 초롱 안에 푸른빛이 차 있어요.",
                "톡 만지면 얼음 종소리가 날 것 같아요.",
                "매달린 꽃잎이 바람에 조용히 흔들려요.",
            ),
        ),
        PlantDef(
            id = "icelily",
            name = "얼음 수련",
            rarity = PlantRarity.EPIC,
            tagline = "얼어붙은 연못 위에 핀 투명한 수련",
            description = "얼음 아래에서 빛을 모아 피어난 전설 같은 수련이에요. 여섯 겹의 투명한 꽃잎이 눈결정처럼 번쩍이며 겨울 온실을 가장 밝게 비춰 줍니다.",
            source = "씨앗 1개로 깨우기 (겨울 온실 복원 보상)",
            growthCosts = GROWTH_COSTS,
            startsUnlocked = false,
            greenhouseId = GREENHOUSE_WINTER,
            tapComments = listOf(
                "여섯 겹 꽃잎이 눈결정처럼 반짝여요.",
                "얼음 아래에서 빛을 모아 피었어요.",
                "수련 위로 고운 서리 가루가 내려앉아요.",
            ),
        ),
    )

    fun plant(id: String): PlantDef = PLANTS.firstOrNull { it.id == id }
        ?: error("알 수 없는 식물: $id")

    /** [greenhouseId] 온실에서 자라는 식물 목록. */
    fun plantsFor(greenhouseId: String): List<PlantDef> = PLANTS.filter { it.greenhouseId == greenhouseId }

    fun totalStagesOf(plant: PlantDef): Int = plant.growthCosts.size + 1

    /** 식물 [plant] 의 [tapIndex] 번째 탭 한 줄 코멘트(없으면 기본 문구). */
    fun tapComment(plant: PlantDef, tapIndex: Int): String {
        if (plant.tapComments.isEmpty()) return "${plant.name}이 반짝 반짝 빛나요."
        val i = ((tapIndex % plant.tapComments.size) + plant.tapComments.size) % plant.tapComments.size
        return plant.tapComments[i]
    }

    // ---- 온실 복원 (별도 화폐 없이 스테이지 클리어로 진행도 누적, v2.3 §8-2 / v2.4 §2.3) ----
    /** 햇살 온실 복원 단계 이름(기존 API 유지). */
    val RESTORE_STEP_NAMES: List<String> = SUNLIT_RESTORE_STEP_NAMES

    /** 클리어 1회로 쌓이는 온실 복원 포인트: 첫 클리어 2점, 재클리어 1점. */
    fun restorePointsForClear(firstClear: Boolean): Int = if (firstClear) 2 else 1

    /** [greenhouseId] 온실의 점수 → 복원 단계(0~4). 온실마다 1단계 포인트가 다르다(10스테이지 챕터 8점 · 5스테이지 챕터 4점). */
    fun restoreStep(greenhouseId: String, points: Int): Int =
        (points / greenhouse(greenhouseId).restorePointsPerStep).coerceIn(0, RESTORE_MAX_STEPS)

    /** 햇살 온실 기준 점수 → 복원 단계(0~4). 기존 API 유지. */
    fun restoreStep(points: Int): Int = restoreStep(GREENHOUSE_SUNLIT, points)

    /** 햇살 온실 복원 단계 이름(기존 API 유지). */
    fun restoreStepName(step: Int): String = restoreStepName(GREENHOUSE_SUNLIT, step)

    /** [greenhouseId] 온실의 복원 단계 이름. */
    fun restoreStepName(greenhouseId: String, step: Int): String {
        val names = greenhouse(greenhouseId).restoreStepNames
        return names[step.coerceIn(0, names.lastIndex)]
    }

    /** 다음 복원 단계까지 남은 포인트(이미 최대면 0) — 햇살 온실 기준(기존 API 유지). */
    fun pointsToNextRestore(points: Int): Int = pointsToNextRestore(GREENHOUSE_SUNLIT, points)

    /** [greenhouseId] 온실의 다음 복원 단계까지 남은 포인트(이미 최대면 0). */
    fun pointsToNextRestore(greenhouseId: String, points: Int): Int {
        val step = restoreStep(greenhouseId, points)
        if (step >= RESTORE_MAX_STEPS) return 0
        return (step + 1) * greenhouse(greenhouseId).restorePointsPerStep - points
    }

    /** 어느 스테이지 클리어가 어느 온실의 복원 포인트가 되는지 (1~10 햇살 · 11~15 가을 · 16~20 달빛 · 21~30 겨울). */
    fun greenhouseForStage(stage: Int): String = when {
        stage >= 21 -> GREENHOUSE_WINTER
        stage >= 16 -> GREENHOUSE_MOONLIT
        stage >= 11 -> GREENHOUSE_AUTUMN
        else -> GREENHOUSE_SUNLIT
    }

    /** 도감 수집 현황(발견 수, 개화 수) — 전체 12종 기준. */
    fun foundCount(unlocked: (String) -> Boolean): Int = PLANTS.count { unlocked(it.id) }

    fun bloomedCount(stageOf: (String) -> Int): Int = PLANTS.count { stageOf(it.id) >= MAX_STAGE }

    /** 특정 온실의 발견 수. */
    fun foundCountIn(greenhouseId: String, unlocked: (String) -> Boolean): Int =
        plantsFor(greenhouseId).count { unlocked(it.id) }

    /** 특정 온실의 개화 수. */
    fun bloomedCountIn(greenhouseId: String, stageOf: (String) -> Int): Int =
        plantsFor(greenhouseId).count { stageOf(it.id) >= MAX_STAGE }

    // ------------------------------------------------------------------
    // 온실 꾸미기 — 장식 스냅 슬롯 4곳 (v2.10 5장 · Phase 7)
    // ------------------------------------------------------------------

    /** 장식 스냅 슬롯 id (v2.10 5장 예시: 벤치·분수·조명·아치/정원 장식). */
    const val DECO_BENCH = "bench"
    const val DECO_FOUNTAIN = "fountain"
    const val DECO_LANTERN = "lantern"
    const val DECO_ARCH = "arch"

    /** 장식 스타일 id (기본·유리·오크 3종). */
    const val DECO_STYLE_DEFAULT = "default"
    const val DECO_STYLE_GLASS = "glass"
    const val DECO_STYLE_OAK = "oak"

    /** 장식 스냅 슬롯 4곳 — 복원 1~4단계에 하나씩 해금된다. */
    val DECO_SLOTS: List<DecoSlotDef> = listOf(
        DecoSlotDef(
            id = DECO_BENCH,
            name = "벤치 · 쉼터",
            unlockStep = 1,
            caption = "지친 발을 쉬게 하는 작은 정원 벤치",
            styles = listOf(
                DecoStyle(DECO_STYLE_DEFAULT, "기본", "아이보리 프레임과 세이지 쿠션"),
                DecoStyle(DECO_STYLE_GLASS, "유리", "맑은 유리 등받이와 크리스털 다리"),
                DecoStyle(DECO_STYLE_OAK, "오크", "따뜻한 오크 나무와 단풍 쿠션"),
            ),
        ),
        DecoSlotDef(
            id = DECO_FOUNTAIN,
            name = "분수 · 수조",
            unlockStep = 2,
            caption = "잔잔한 물소리가 울리는 두 단 분수",
            styles = listOf(
                DecoStyle(DECO_STYLE_DEFAULT, "기본", "크림빛 돌 분수와 맑은 물줄기"),
                DecoStyle(DECO_STYLE_GLASS, "유리", "유리 대야와 무지갯빛 물방울"),
                DecoStyle(DECO_STYLE_OAK, "오크", "오크 나무 대야와 황동 물길"),
            ),
        ),
        DecoSlotDef(
            id = DECO_LANTERN,
            name = "랜턴 · 조명",
            unlockStep = 3,
            caption = "온실에 포근한 빛을 더하는 등불",
            styles = listOf(
                DecoStyle(DECO_STYLE_DEFAULT, "기본", "아이보리 기둥과 따뜻한 노란 불빛"),
                DecoStyle(DECO_STYLE_GLASS, "유리", "수정 유리 등불과 푸른빛"),
                DecoStyle(DECO_STYLE_OAK, "오크", "오크 기둥과 황동 캡 등불"),
            ),
        ),
        DecoSlotDef(
            id = DECO_ARCH,
            name = "아치 · 정원 장식",
            unlockStep = 4,
            caption = "온실 가운데를 감싸는 꽃 덩굴 아치",
            styles = listOf(
                DecoStyle(DECO_STYLE_DEFAULT, "기본", "아이보리 아치와 흰 꽃 덩굴"),
                DecoStyle(DECO_STYLE_GLASS, "유리", "유리 아치와 금빛 테두리"),
                DecoStyle(DECO_STYLE_OAK, "오크", "오크 아치와 단풍 덩굴"),
            ),
        ),
    )

    fun decoSlot(id: String): DecoSlotDef = DECO_SLOTS.firstOrNull { it.id == id }
        ?: error("알 수 없는 장식 슬롯: $id")

    /** [restoreStep] 복원 단계에서 [slot] 장식이 해금되는가. */
    fun isDecoSlotUnlocked(slot: DecoSlotDef, restoreStep: Int): Boolean = restoreStep >= slot.unlockStep

    /** [restoreStep] 에서 해금된 장식 슬롯 목록. */
    fun unlockedDecoSlots(restoreStep: Int): List<DecoSlotDef> =
        DECO_SLOTS.filter { isDecoSlotUnlocked(it, restoreStep) }

    /** [restoreStep] 에서 [slot] 이 해금되기까지 남은 복원 단계(이미 해금이면 0). */
    fun restoreStepsUntilDecoUnlock(slot: DecoSlotDef, restoreStep: Int): Int =
        (slot.unlockStep - restoreStep).coerceAtLeast(0)

    /** [slot] 에서 [styleId] 스타일을 찾는다. 모르는 id 면 첫 번째(기본) 스타일. */
    fun decoStyle(slot: DecoSlotDef, styleId: String?): DecoStyle =
        slot.styles.firstOrNull { it.id == styleId } ?: slot.styles.first()
}
