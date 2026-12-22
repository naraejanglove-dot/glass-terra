package com.glassterra.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.glassterra.app.meta.AchievementDef
import com.glassterra.app.meta.AchievementState
import com.glassterra.app.meta.Achievements
import com.glassterra.app.meta.Boosters
import com.glassterra.app.meta.DailyClearOutcome
import com.glassterra.app.meta.DailyProgress
import com.glassterra.app.meta.DailyState
import com.glassterra.app.meta.Garden
import com.glassterra.app.meta.SpotlightGuide
import com.glassterra.app.meta.SpotlightStep
import com.glassterra.app.meta.TutorialGuide
import com.glassterra.core.BoosterKind
import com.glassterra.core.StageCatalog

/**
 * 스테이지 1~30 진행 상황(별·최고 점수·누적 물방울/씨앗), 온실 4곳(햇살·가을·달빛·겨울) 복원 진행도,
 * 식물 12종 성장, 부스터 재고, 일일 도전 기록(연속 클리어), 업적(Phase 4), 사운드 설정(켜기·끄기·볼륨)을
 * SharedPreferences 에 저장한다.
 *
 * 기존 Phase 1·2·3 저장 키(`glass_terra_p1` 저장소의 `stars_*`, `best_*`, `droplets`, `seeds`,
 * `restore_points`, `moon_restore_points`, `plant_*`, `sfx_enabled`, `haptics_enabled`, `unlock_all` 등)를 그대로 이어 쓴다.
 * Phase 5에서 가을 온실 복원 포인트 키 `autumn_restore_points` 를 추가했다. 달빛 온실 키는
 * 기존에 저장된 진행도를 잃지 않도록 `moon_restore_points` 를 그대로 쓴다.
 *
 * [version] 은 Compose 상태로, 값을 바꿀 때마다 올라 화면이 즉시 새 값을 읽게 한다.
 */
class ProgressStore(context: Context) {

    companion object {
        const val STAGE_COUNT = StageCatalog.STAGE_COUNT
        private const val MAX_STARS_TOTAL = STAGE_COUNT * 3

        /** 가을 온실 복원 포인트가 쌓이는 스테이지 번호 범위(11~15). */
        const val AUTUMN_STAGE_FROM = 11

        /** 달빛 온실 복원 포인트가 쌓이는 스테이지 번호 범위(16~20). */
        const val MOONLIT_STAGE_FROM = 16

        /** 겨울 온실 복원 포인트가 쌓이는 스테이지 번호 범위(21~30). */
        const val WINTER_STAGE_FROM = 21
    }

    private val prefs = context.applicationContext
        .getSharedPreferences("glass_terra_p1", Context.MODE_PRIVATE)

    var version by mutableIntStateOf(0)
        private set

    private fun bump() {
        version++
    }

    // ------------------------------------------------------------------
    // 퍼즐 진행
    // ------------------------------------------------------------------

    fun stars(stage: Int): Int = prefs.getInt("stars_$stage", 0)

    fun bestScore(stage: Int): Int = prefs.getInt("best_$stage", 0)

    fun isCleared(stage: Int): Boolean = stars(stage) > 0

    fun droplets(): Int = prefs.getInt("droplets", 0)

    fun seeds(): Int = prefs.getInt("seeds", 0)

    fun totalStars(): Int = (1..STAGE_COUNT).sumOf { stars(it) }

    fun maxTotalStars(): Int = MAX_STARS_TOTAL

    /** 클리어한 가장 높은 스테이지(없으면 0). */
    fun maxClearedStage(): Int = (1..STAGE_COUNT).lastOrNull { isCleared(it) } ?: 0

    /** 이어하기가 가리킬 스테이지(1~20). 모두 클리어했으면 마지막 스테이지. */
    fun nextStageToPlay(): Int = (maxClearedStage() + 1).coerceIn(1, STAGE_COUNT)

    var unlockAll: Boolean
        get() = prefs.getBoolean("unlock_all", false)
        set(value) {
            prefs.edit().putBoolean("unlock_all", value).apply()
            bump()
        }

    /** 스테이지가 열려 있는가: 클리어한 다음 스테이지까지(또는 전체 열기). */
    fun isStageUnlocked(stage: Int): Boolean =
        unlockAll || stage <= (maxClearedStage() + 1).coerceAtMost(STAGE_COUNT)

    var sfxEnabled: Boolean
        get() = prefs.getBoolean("sfx_enabled", true)
        set(value) {
            prefs.edit().putBoolean("sfx_enabled", value).apply()
            bump()
        }

    var bgmEnabled: Boolean
        get() = prefs.getBoolean("bgm_enabled", true)
        set(value) {
            prefs.edit().putBoolean("bgm_enabled", value).apply()
            bump()
        }

    var hapticsEnabled: Boolean
        get() = prefs.getBoolean("haptics_enabled", true)
        set(value) {
            prefs.edit().putBoolean("haptics_enabled", value).apply()
            bump()
        }

    // ---- 게임 설명(튜토리얼) 자동 노출 (v0.8.0-guide) ----

    /**
     * 첫 실행 스테이지 1 진입에서 게임 설명 시트를 한 번 자동으로 띄웠는가.
     * SharedPreferences 키는 `tutorial_seen`([TutorialGuide.PREFS_KEY]).
     */
    var tutorialSeen: Boolean
        get() = prefs.getBoolean(TutorialGuide.PREFS_KEY, false)
        set(value) {
            prefs.edit().putBoolean(TutorialGuide.PREFS_KEY, value).apply()
            bump()
        }

    // ---- R2: 스테이지 1~3 인게임 손가락 스포트라이트 가이드 ----

    /** [key] 스포트라이트 단계를 이미 완료·건너뛰기 했는가. */
    fun isSpotlightDone(key: String): Boolean = prefs.getBoolean(key, false)

    /** 스포트라이트 단계 하나를 완료로 기록한다(이미 완료면 아무 일도 없다). */
    fun markSpotlightDone(key: String) {
        if (prefs.getBoolean(key, false)) return
        prefs.edit().putBoolean(key, true).apply()
        bump()
    }

    /** [stageNumber] 스테이지의 스포트라이트 단계를 모두 완료로 기록한다(건너뛰기·스테이지 이탈). */
    fun markSpotlightStageDone(stageNumber: Int) {
        val edit = prefs.edit()
        var changed = false
        for (step in SpotlightStep.forStage(stageNumber)) {
            if (!prefs.getBoolean(step.key, false)) {
                edit.putBoolean(step.key, true)
                changed = true
            }
        }
        if (changed) {
            edit.apply()
            bump()
        }
    }

    /** 스포트라이트 가이드 전체 건너뛰기 — 켜면 1~3 스테이지에서 다시 뜨지 않는다. */
    var spotlightSkipped: Boolean
        get() = prefs.getBoolean(SpotlightGuide.KEY_SKIPPED, false)
        set(value) {
            prefs.edit().putBoolean(SpotlightGuide.KEY_SKIPPED, value).apply()
            bump()
        }

    /** 스포트라이트 완료 기록을 모두 지운다(가이드를 다시 보고 싶을 때). */
    fun resetSpotlight() {
        val edit = prefs.edit()
        for (step in SpotlightStep.entries) edit.remove(step.key)
        edit.remove(SpotlightGuide.KEY_SKIPPED)
        edit.apply()
        bump()
    }

    // ---- 사운드 볼륨 (Phase 4 설정: 0f~1f, 0.05 단위) ----

    /** 배경음악 볼륨 배율(0f~1f, 기본 1f). */
    var bgmVolume: Float
        get() = prefs.getFloat("bgm_volume", 1f).coerceIn(0f, 1f)
        set(value) {
            prefs.edit().putFloat("bgm_volume", value.coerceIn(0f, 1f)).apply()
            bump()
        }

    /** 효과음 볼륨 배율(0f~1f, 기본 1f). */
    var sfxVolume: Float
        get() = prefs.getFloat("sfx_volume", 1f).coerceIn(0f, 1f)
        set(value) {
            prefs.edit().putFloat("sfx_volume", value.coerceIn(0f, 1f)).apply()
            bump()
        }

    /**
     * 클리어 기록: 별은 최고값, 점수는 최고 기록, 물방울·씨앗·부스터 보상은 누적한다.
     *
     * - 스테이지 1~10 클리어는 햇살 온실, 11~15는 가을 온실, 16~20은 달빛 온실, 21~30은 겨울 온실 복원 포인트가 쌓인다
     *   (첫 클리어 2점·재클리어 1점, 단계별 포인트는 온실마다 다르다 — 10스테이지 챕터 8점 · 5스테이지 챕터 4점).
     *   새 복원 단계에 도달하면 보너스 물방울([Garden.RESTORE_REWARD_DROPLETS]).
     * - [bonusScissors]·[bonusRefreshes] 는 스테이지 최초 클리어 부스터 보상이다.
     *
     * @return 이 클리어로 해당 온실의 복원 단계가 올라갔으면 새 단계, 아니면 -1
     */
    fun recordClear(
        stage: Int,
        stars: Int,
        finalScore: Int,
        droplets: Int,
        seeds: Int,
        bonusScissors: Int = 0,
        bonusRefreshes: Int = 0,
    ): Int {
        val oldStars = stars(stage)
        val oldBest = bestScore(stage)
        val firstClear = oldStars <= 0
        val greenhouseId = Garden.greenhouseForStage(stage)
        val gain = Garden.restorePointsForClear(firstClear)
        val oldPoints = restorePointsOf(greenhouseId)
        val oldStep = Garden.restoreStep(greenhouseId, oldPoints)
        val newPoints = oldPoints + gain
        val newStep = Garden.restoreStep(greenhouseId, newPoints)
        val bonus = if (newStep > oldStep) (newStep - oldStep) * Garden.RESTORE_REWARD_DROPLETS else 0
        val edit = prefs.edit()
            .putInt("stars_$stage", maxOf(oldStars, stars))
            .putInt("best_$stage", maxOf(oldBest, finalScore))
            .putInt("droplets", droplets() + droplets + bonus)
            .putInt("seeds", seeds() + seeds)
        edit.putInt(restorePointsKey(greenhouseId), newPoints)
        if (bonusScissors > 0) edit.putInt("boosters_scissors", scissors() + bonusScissors)
        if (bonusRefreshes > 0) edit.putInt("boosters_refreshes", refreshes() + bonusRefreshes)
        edit.apply()
        bump()
        syncAchievements()
        return if (newStep > oldStep) newStep else -1
    }

    // ------------------------------------------------------------------
    // 재화 소비
    // ------------------------------------------------------------------

    /** 물방울을 쓴다. 부족하면 false. */
    fun spendDroplets(amount: Int): Boolean {
        if (amount <= 0) return true
        val have = droplets()
        if (have < amount) return false
        prefs.edit().putInt("droplets", have - amount).apply()
        bump()
        return true
    }

    /** 씨앗을 쓴다. 부족하면 false. */
    fun spendSeeds(amount: Int): Boolean {
        if (amount <= 0) return true
        val have = seeds()
        if (have < amount) return false
        prefs.edit().putInt("seeds", have - amount).apply()
        bump()
        return true
    }

    // ------------------------------------------------------------------
    // 부스터 재고 (Phase 3)
    // ------------------------------------------------------------------

    /** 들고 있는 가위 개수. */
    fun scissors(): Int = prefs.getInt("boosters_scissors", 0)

    /** 들고 있는 트레이 새로고침 개수. */
    fun refreshes(): Int = prefs.getInt("boosters_refreshes", 0)

    fun boosterStock(kind: BoosterKind): Int = when (kind) {
        BoosterKind.SCISSORS -> scissors()
        BoosterKind.REFRESH -> refreshes()
    }

    /** 가위를 [n]개 더한다(최초 클리어 보상 등). */
    fun addScissors(n: Int) {
        if (n <= 0) return
        prefs.edit().putInt("boosters_scissors", scissors() + n).apply()
        bump()
    }

    /** 트레이 새로고침을 [n]개 더한다. */
    fun addRefreshes(n: Int) {
        if (n <= 0) return
        prefs.edit().putInt("boosters_refreshes", refreshes() + n).apply()
        bump()
    }

    /** 가위 1개를 소모한다. 없으면 false. */
    fun spendScissor(): Boolean {
        val have = scissors()
        if (have <= 0) return false
        prefs.edit().putInt("boosters_scissors", have - 1).apply()
        bump()
        return true
    }

    /** 트레이 새로고침 1개를 소모한다. 없으면 false. */
    fun spendRefresh(): Boolean {
        val have = refreshes()
        if (have <= 0) return false
        prefs.edit().putInt("boosters_refreshes", have - 1).apply()
        bump()
        return true
    }

    /** 물방울 [Boosters.DROPLET_COST] 개로 부스터 1개를 충전한다. 재고 상한·물방울 부족이면 false. */
    fun buyBooster(kind: BoosterKind): Boolean {
        if (!Boosters.canRecharge(boosterStock(kind))) return false
        if (!spendDroplets(Boosters.DROPLET_COST)) return false
        when (kind) {
            BoosterKind.SCISSORS -> addScissors(1)
            BoosterKind.REFRESH -> addRefreshes(1)
        }
        return true
    }

    // ------------------------------------------------------------------
    // 온실 4곳 — 복원 진행도·해금 (Phase 3: 달빛 · Phase 4: 겨울 · Phase 5: 가을)
    // ------------------------------------------------------------------

    private fun restorePointsKey(greenhouseId: String): String = when (greenhouseId) {
        Garden.GREENHOUSE_AUTUMN -> "autumn_restore_points"
        Garden.GREENHOUSE_MOONLIT -> "moon_restore_points"
        Garden.GREENHOUSE_WINTER -> "winter_restore_points"
        else -> "restore_points"
    }

    /** 햇살 온실 복원 포인트. */
    fun restorePoints(): Int = prefs.getInt("restore_points", 0)

    /** 햇살 온실 복원 단계(0~4). */
    fun restoreStep(): Int = Garden.restoreStep(Garden.GREENHOUSE_SUNLIT, restorePoints())

    /** 가을 온실 복원 포인트(Phase 5). */
    fun autumnRestorePoints(): Int = prefs.getInt("autumn_restore_points", 0)

    /** 가을 온실 복원 단계(0~4). */
    fun autumnRestoreStep(): Int = Garden.restoreStep(Garden.GREENHOUSE_AUTUMN, autumnRestorePoints())

    /** 달빛 온실 복원 포인트. */
    fun moonRestorePoints(): Int = prefs.getInt("moon_restore_points", 0)

    /** 달빛 온실 복원 단계(0~4). */
    fun moonRestoreStep(): Int = Garden.restoreStep(Garden.GREENHOUSE_MOONLIT, moonRestorePoints())

    /** 겨울 온실 복원 포인트(Phase 4). */
    fun winterRestorePoints(): Int = prefs.getInt("winter_restore_points", 0)

    /** 겨울 온실 복원 단계(0~4). */
    fun winterRestoreStep(): Int = Garden.restoreStep(Garden.GREENHOUSE_WINTER, winterRestorePoints())

    fun restorePointsOf(greenhouseId: String): Int =
        prefs.getInt(restorePointsKey(greenhouseId), 0)

    fun restoreStepOf(greenhouseId: String): Int = Garden.restoreStep(greenhouseId, restorePointsOf(greenhouseId))

    /**
     * 온실이 열려 있는가 (Phase 5 체인): 햇살은 처음부터, 가을은 햇살 복원 4단계,
     * 달빛은 가을 복원 4단계, 겨울은 달빛 복원 4단계(또는 테스트용 전체 열기).
     */
    fun isGreenhouseUnlocked(greenhouseId: String): Boolean =
        Garden.isGreenhouseUnlocked(greenhouseId, { restoreStepOf(it) }, unlockAll)

    // ------------------------------------------------------------------
    // 온실 꾸미기 — 장식 스냅 슬롯 (Phase 7 · v2.10 5장)
    // ------------------------------------------------------------------

    private fun decoKey(greenhouseId: String, slotId: String, field: String): String =
        "deco_${greenhouseId}_${slotId}_$field"

    /**
     * [greenhouseId] 온실의 [slotId] 장식이 배치되어 있는가.
     * 저장된 값이 없으면 해금된 슬롯은 기본으로 켜져 있고(복원이 눈에 보이도록), 잠긴 슬롯은 꺼져 있다.
     */
    fun decoEnabled(greenhouseId: String, slotId: String): Boolean {
        val key = decoKey(greenhouseId, slotId, "on")
        if (prefs.contains(key)) return prefs.getBoolean(key, true)
        val slot = Garden.decoSlot(slotId)
        return Garden.isDecoSlotUnlocked(slot, restoreStepOf(greenhouseId))
    }

    /** [slotId] 장식을 켜거나 끈다(로컬 저장). 해금되지 않은 슬롯은 켤 수 없다. */
    fun setDecoEnabled(greenhouseId: String, slotId: String, enabled: Boolean): Boolean {
        val slot = Garden.decoSlot(slotId)
        if (enabled && !Garden.isDecoSlotUnlocked(slot, restoreStepOf(greenhouseId))) return false
        prefs.edit().putBoolean(decoKey(greenhouseId, slotId, "on"), enabled).apply()
        bump()
        return true
    }

    /** [slotId] 장식의 스타일 id(기본/유리/오크). 저장된 값이 없거나 모르는 id 면 기본 스타일. */
    fun decoStyleId(greenhouseId: String, slotId: String): String {
        val slot = Garden.decoSlot(slotId)
        val raw = prefs.getString(decoKey(greenhouseId, slotId, "style"), Garden.DECO_STYLE_DEFAULT)
        return Garden.decoStyle(slot, raw).id
    }

    /** [slotId] 장식의 스타일을 바꾼다(로컬 저장). 모르는 스타일 id 는 기본 스타일로 저장된다. */
    fun setDecoStyle(greenhouseId: String, slotId: String, styleId: String) {
        val slot = Garden.decoSlot(slotId)
        val safe = Garden.decoStyle(slot, styleId).id
        prefs.edit().putString(decoKey(greenhouseId, slotId, "style"), safe).apply()
        bump()
    }

    /** [greenhouseId] 온실의 꾸미기 설정을 처음 상태(해금된 슬롯은 기본 스타일로 켜짐)로 되돌린다. */
    fun resetDeco(greenhouseId: String) {
        val edit = prefs.edit()
        for (slot in Garden.DECO_SLOTS) {
            edit.remove(decoKey(greenhouseId, slot.id, "on"))
            edit.remove(decoKey(greenhouseId, slot.id, "style"))
        }
        edit.apply()
        bump()
    }

    // ------------------------------------------------------------------
    // 식물 성장·도감 (온실 4곳 · 식물 12종)
    // ------------------------------------------------------------------

    fun isPlantUnlocked(id: String): Boolean {
        val def = Garden.plant(id)
        if (!isGreenhouseUnlocked(def.greenhouseId)) return false
        return prefs.getBoolean("plant_unlocked_$id", def.startsUnlocked)
    }

    /** 식물의 현재 성장 단계(0 씨앗 ~ 3 개화). 잠겨 있으면 0. */
    fun plantStage(id: String): Int = prefs.getInt("plant_stage_$id", Garden.STAGE_SEED)

    fun plantStages(): Map<String, Int> = Garden.PLANTS.associate { it.id to plantStage(it.id) }

    /** 씨앗을 써서 잠긴 식물을 깨운다. 그 식물의 온실이 잠겨 있으면 깨울 수 없다. */
    fun unlockPlant(id: String): Boolean {
        val def = Garden.plant(id)
        if (!isGreenhouseUnlocked(def.greenhouseId)) return false
        if (isPlantUnlocked(id)) return true
        if (!spendSeeds(Garden.UNLOCK_SEED_COST)) return false
        prefs.edit().putBoolean("plant_unlocked_$id", true).apply()
        bump()
        syncAchievements()
        return true
    }

    /**
     * 물방울을 내고 [id] 식물을 다음 단계로 성장시킨다.
     * @return 성장 후 단계, 불가하면 -1
     */
    fun growPlant(id: String): Int {
        if (!isPlantUnlocked(id)) return -1
        val def = Garden.plant(id)
        val stage = plantStage(id)
        val cost = Garden.nextCost(def, stage) ?: return -1
        if (!spendDroplets(cost)) return -1
        val next = (stage + 1).coerceAtMost(Garden.MAX_STAGE)
        prefs.edit().putInt("plant_stage_$id", next).apply()
        bump()
        syncAchievements()
        return next
    }

    // ------------------------------------------------------------------
    // 일일 도전 (Phase 3)
    // ------------------------------------------------------------------

    fun dailyState(): DailyState = DailyProgress.state(
        lastClearedDate = prefs.getString("daily_last_date", null),
        streak = prefs.getInt("daily_streak", 0),
        bestStreak = prefs.getInt("daily_best_streak", 0),
    )

    /** [date] 의 일일 도전을 이미 클리어했는가. */
    fun isDailyCleared(date: String): Boolean = dailyState().lastClearedDate == date

    fun dailyStreak(): Int = dailyState().streak

    fun dailyBestStreak(): Int = dailyState().bestStreak

    fun dailyBestScore(date: String): Int = prefs.getInt("daily_best_score_$date", 0)

    fun dailyBestStars(date: String): Int = prefs.getInt("daily_best_stars_$date", 0)

    /**
     * 일일 도전 클리어 기록. 하루 첫 클리어에만 물방울·씨앗(연속 보너스 포함)을 지급한다.
     * 같은 날 재도전은 최고 점수·별만 갱신한다.
     */
    fun recordDailyClear(date: String, stars: Int, finalScore: Int): DailyClearOutcome {
        val state = dailyState()
        val outcome = DailyProgress.applyClear(state, date, stars)
        val edit = prefs.edit()
            .putInt("daily_best_score_$date", maxOf(dailyBestScore(date), finalScore))
            .putInt("daily_best_stars_$date", maxOf(dailyBestStars(date), stars))
        if (outcome.firstToday) {
            edit.putString("daily_last_date", outcome.date)
            edit.putInt("daily_streak", outcome.streak)
            edit.putInt("daily_best_streak", outcome.bestStreak)
            edit.putInt("droplets", droplets() + outcome.droplets)
            edit.putInt("seeds", seeds() + outcome.seeds)
        }
        edit.apply()
        bump()
        syncAchievements()
        return outcome
    }

    // ------------------------------------------------------------------
    // 판 기록·업적 (Phase 4)
    // ------------------------------------------------------------------

    /** 지금까지 누적된 전체 폭발 횟수. */
    fun totalExplosionsEver(): Int = prefs.getInt("total_explosions_ever", 0)

    /** 한 배치에서 가장 길게 이어진 연쇄 폭발 수(최고 기록). */
    fun bestChain(): Int = prefs.getInt("best_chain", 0)

    /**
     * 한 판(클리어 또는 실패)에서 얻은 폭발 통계를 누적한다. 업적 판정에 쓰인다.
     * 같은 판에서 여러 번 부르면 중복 누적되므로 GameSession 이 판이 끝날 때 한 번만 부른다.
     */
    fun recordRunStats(totalExplosions: Int, maxChain: Int) {
        val newTotal = totalExplosionsEver() + totalExplosions.coerceAtLeast(0)
        val newBestChain = maxOf(bestChain(), maxChain.coerceAtLeast(0))
        prefs.edit()
            .putInt("total_explosions_ever", newTotal)
            .putInt("best_chain", newBestChain)
            .apply()
        bump()
        syncAchievements()
    }

    /** 현재 진행 상태로 본 업적 스냅샷. */
    fun achievementState(): AchievementState = AchievementState(
        totalExplosionsEver = totalExplosionsEver(),
        bestChain = bestChain(),
        maxClearedStage = maxClearedStage(),
        totalStars = totalStars(),
        foundPlants = Garden.foundCount { isPlantUnlocked(it) },
        bloomedPlants = Garden.bloomedCount { plantStage(it) },
        sunlitStep = restoreStepOf(Garden.GREENHOUSE_SUNLIT),
        autumnStep = restoreStepOf(Garden.GREENHOUSE_AUTUMN),
        moonlitStep = restoreStepOf(Garden.GREENHOUSE_MOONLIT),
        winterStep = restoreStepOf(Garden.GREENHOUSE_WINTER),
        dailyBestStreak = dailyBestStreak(),
    )

    fun isAchievementUnlocked(id: String): Boolean = prefs.getBoolean("ach_$id", false)

    fun unlockedAchievementIds(): Set<String> =
        Achievements.LIST.map { it.id }.filter { isAchievementUnlocked(it) }.toSet()

    /** 아직 확인하지 않은 새 업적 알림 큐(화면에서 꺼내 보여 준다). */
    private val pendingAchievements = ArrayDeque<AchievementDef>()

    /**
     * 지금까지의 진행도로 업적을 판정한다. 새로 달성한 업적이 있으면 잠금 해제로 기록하고
     * 보상(물방울·씨앗)을 지급한 뒤 목록을 돌려준다(달성당 1회만 보상).
     */
    fun syncAchievements(): List<AchievementDef> {
        val state = achievementState()
        val already = unlockedAchievementIds()
        val newly = Achievements.newlyMet(state, already)
        if (newly.isEmpty()) return emptyList()
        val (dropletsReward, seedsReward) = Achievements.totalReward(newly)
        val edit = prefs.edit()
        for (a in newly) edit.putBoolean("ach_${a.id}", true)
        if (dropletsReward > 0) edit.putInt("droplets", droplets() + dropletsReward)
        if (seedsReward > 0) edit.putInt("seeds", seeds() + seedsReward)
        edit.apply()
        pendingAchievements.addAll(newly)
        bump()
        return newly
    }

    /** 새로 달성해서 아직 화면에 알리지 않은 업적을 꺼내 간다. */
    fun drainPendingAchievements(): List<AchievementDef> {
        if (pendingAchievements.isEmpty()) return emptyList()
        val out = pendingAchievements.toList()
        pendingAchievements.clear()
        return out
    }

    fun clearProgressForTests() {
        prefs.edit().clear().apply()
        pendingAchievements.clear()
        bump()
    }
}
