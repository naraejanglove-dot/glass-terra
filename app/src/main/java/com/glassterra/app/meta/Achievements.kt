package com.glassterra.app.meta

/** 업적 판정에 쓰는 진행 스냅샷(모두 ProgressStore 에 저장된 누적 기록). */
data class AchievementState(
    /** 지금까지 쓴 전체 폭발 횟수 누적. */
    val totalExplosionsEver: Int = 0,
    /** 한 배치에서 가장 길게 이어진 연쇄 폭발 수(최고 기록). */
    val bestChain: Int = 0,
    /** 클리어한 가장 높은 스테이지(0~30). */
    val maxClearedStage: Int = 0,
    /** 모은 별 개수 합계(최대 90). */
    val totalStars: Int = 0,
    /** 발견한 식물 수(0~12). */
    val foundPlants: Int = 0,
    /** 개화까지 키운 식물 수(0~12). */
    val bloomedPlants: Int = 0,
    val sunlitStep: Int = 0,
    val autumnStep: Int = 0,
    val moonlitStep: Int = 0,
    val winterStep: Int = 0,
    /** 일일 도전 최고 연속 클리어 일수. */
    val dailyBestStreak: Int = 0,
) {
    /** 가장 높이 복원한 온실 단계(0~4). */
    val bestRestoreStep: Int get() = maxOf(sunlitStep, autumnStep, moonlitStep, winterStep)

    /** 완전히 복원한 온실 수(4곳 중). */
    val fullyRestoredGreenhouses: Int
        get() = listOf(sunlitStep, autumnStep, moonlitStep, winterStep).count { it >= Garden.RESTORE_MAX_STEPS }
}

enum class AchievementCategory(val labelKo: String) {
    PUZZLE("퍼즐"),
    GARDEN("온실"),
    DAILY("일일"),
}

/**
 * 업적(도전과제) 정의 (Phase 4).
 *
 * 달성하면 물방울·씨앗 보상을 한 번만 준다. 판정은 [ProgressStore.syncAchievements] 가
 * [AchievementState] 와 [target] 을 비교해 처리한다.
 */
data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val category: AchievementCategory,
    val target: Int,
    val progress: (AchievementState) -> Int,
    val rewardDroplets: Int = 0,
    val rewardSeeds: Int = 0,
) {
    fun current(state: AchievementState): Int = progress(state).coerceIn(0, target)

    fun isMet(state: AchievementState): Boolean = progress(state) >= target

    /** "3/10" 같은 진행도 문구. */
    fun progressText(state: AchievementState): String = "${current(state)}/$target"

    /** 보상 한 줄(예: "물방울 +15 · 씨앗 +1"). */
    fun rewardText(): String = buildList {
        if (rewardDroplets > 0) add("물방울 +$rewardDroplets")
        if (rewardSeeds > 0) add("씨앗 +$rewardSeeds")
    }.joinToString(" · ").ifEmpty { "보상 없음" }
}

object Achievements {

    val LIST: List<AchievementDef> = listOf(
        AchievementDef(
            id = "first_explosion",
            title = "첫 번째 폭발",
            description = "타일을 10개 모아 처음으로 폭발시키기",
            category = AchievementCategory.PUZZLE,
            target = 1,
            progress = { it.totalExplosionsEver },
            rewardDroplets = 10,
        ),
        AchievementDef(
            id = "first_chain",
            title = "첫 연쇄 폭발",
            description = "폭발의 파문으로 2연쇄 이상 폭발시키기",
            category = AchievementCategory.PUZZLE,
            target = 2,
            progress = { it.bestChain },
            rewardDroplets = 15,
        ),
        AchievementDef(
            id = "triple_chain",
            title = "3연쇄 폭발",
            description = "한 번의 배치로 3연쇄 폭발 달성하기",
            category = AchievementCategory.PUZZLE,
            target = 3,
            progress = { it.bestChain },
            rewardDroplets = 20,
        ),
        AchievementDef(
            id = "first_bloom",
            title = "첫 개화",
            description = "식물 1종을 개화까지 키우기",
            category = AchievementCategory.GARDEN,
            target = 1,
            progress = { it.bloomedPlants },
            rewardDroplets = 15,
        ),
        AchievementDef(
            id = "codex_half",
            title = "도감의 절반",
            description = "식물 6종을 발견해 도감에 기록하기",
            category = AchievementCategory.GARDEN,
            target = 6,
            progress = { it.foundPlants },
            rewardDroplets = 20,
        ),
        AchievementDef(
            id = "codex_complete",
            title = "식물 도감 완성",
            description = "식물 12종을 모두 개화시키기",
            category = AchievementCategory.GARDEN,
            target = 12,
            progress = { it.bloomedPlants },
            rewardDroplets = 30,
            rewardSeeds = 1,
        ),
        AchievementDef(
            id = "first_restore",
            title = "온실 첫 복원",
            description = "어느 온실이든 복원 1단계 달성하기",
            category = AchievementCategory.GARDEN,
            target = 1,
            progress = { it.bestRestoreStep },
            rewardDroplets = 10,
        ),
        AchievementDef(
            id = "restore_one",
            title = "온실 한 곳 완전 복원",
            description = "온실 1곳을 복원 4단계까지 마치기",
            category = AchievementCategory.GARDEN,
            target = Garden.RESTORE_MAX_STEPS,
            progress = { it.bestRestoreStep },
            rewardDroplets = 30,
        ),
        AchievementDef(
            id = "daily_streak_3",
            title = "일일 도전 3일 연속",
            description = "일일 도전을 3일 연속으로 클리어하기",
            category = AchievementCategory.DAILY,
            target = 3,
            progress = { it.dailyBestStreak },
            rewardDroplets = 20,
            rewardSeeds = 1,
        ),
        AchievementDef(
            id = "stage_20",
            title = "달빛의 문을 열다",
            description = "스테이지 20 클리어하기",
            category = AchievementCategory.PUZZLE,
            target = 20,
            progress = { it.maxClearedStage },
            rewardDroplets = 25,
        ),
        AchievementDef(
            id = "stage_30",
            title = "겨울 온실의 주인",
            description = "스테이지 30 클리어하기",
            category = AchievementCategory.PUZZLE,
            target = 30,
            progress = { it.maxClearedStage },
            rewardDroplets = 30,
            rewardSeeds = 1,
        ),
        AchievementDef(
            id = "star_collector",
            title = "별 수집가",
            description = "스테이지에서 별을 모두 합쳐 30개 모으기",
            category = AchievementCategory.PUZZLE,
            target = 30,
            progress = { it.totalStars },
            rewardDroplets = 20,
        ),
    )

    fun byId(id: String): AchievementDef = LIST.firstOrNull { it.id == id } ?: error("알 수 없는 업적: $id")

    fun count(): Int = LIST.size

    /** 아직 잠긴 업적 중 목표를 채운 것들. 이미 가진 [unlocked] 에 들어 있는 것은 제외한다. */
    fun newlyMet(state: AchievementState, unlocked: Set<String>): List<AchievementDef> =
        LIST.filter { it.id !in unlocked && it.isMet(state) }

    /** 보상 합계. */
    fun totalReward(defs: List<AchievementDef>): Pair<Int, Int> =
        defs.sumOf { it.rewardDroplets } to defs.sumOf { it.rewardSeeds }
}
