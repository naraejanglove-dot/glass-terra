package com.glassterra.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.glassterra.app.meta.Garden
import com.glassterra.core.StageCatalog

/**
 * 스테이지 1~15 진행 상황(별·최고 점수·누적 물방울/씨앗), 햇살 온실(식물 성장·복원 진행도),
 * 설정(효과음·배경음악·진동 토글)을 SharedPreferences 에 저장한다.
 *
 * 기존 Phase 1 저장 키(`glass_terra_p1` 저장소의 `stars_*`, `best_*`, `droplets`, `seeds`,
 * `sfx_enabled`, `haptics_enabled`, `unlock_all`)를 그대로 이어 쓰므로 Phase 1 기록이 유지된다.
 *
 * [version] 은 Compose 상태로, 값을 바꿀 때마다 올라 화면이 즉시 새 값을 읽게 한다.
 */
class ProgressStore(context: Context) {

    companion object {
        const val STAGE_COUNT = StageCatalog.STAGE_COUNT
        private const val MAX_STARS_TOTAL = STAGE_COUNT * 3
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

    /** 이어하기가 가리킬 스테이지(1~15). 모두 클리어했으면 마지막 스테이지. */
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

    /**
     * 클리어 기록: 별은 최고값, 점수는 최고 기록, 물방울·씨앗은 누적한다.
     * 온실 복원 포인트도 함께 쌓고(첫 클리어 2점·재클리어 1점), 새 복원 단계에 도달하면
     * 보너스 물방울([Garden.RESTORE_REWARD_DROPLETS])을 준다.
     *
     * @return 이 클리어로 온실 복원 단계가 올라갔으면 새 단계, 아니면 -1
     */
    fun recordClear(stage: Int, stars: Int, finalScore: Int, droplets: Int, seeds: Int): Int {
        val oldStars = stars(stage)
        val oldBest = bestScore(stage)
        val firstClear = oldStars <= 0
        val oldPoints = restorePoints()
        val oldStep = Garden.restoreStep(oldPoints)
        val newPoints = oldPoints + Garden.restorePointsForClear(firstClear)
        val newStep = Garden.restoreStep(newPoints)
        val bonus = if (newStep > oldStep) (newStep - oldStep) * Garden.RESTORE_REWARD_DROPLETS else 0
        prefs.edit()
            .putInt("stars_$stage", maxOf(oldStars, stars))
            .putInt("best_$stage", maxOf(oldBest, finalScore))
            .putInt("droplets", droplets() + droplets + bonus)
            .putInt("seeds", seeds() + seeds)
            .putInt("restore_points", newPoints)
            .apply()
        bump()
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
    // 햇살 온실 — 식물 성장·도감
    // ------------------------------------------------------------------

    fun isPlantUnlocked(id: String): Boolean {
        val def = Garden.plant(id)
        return prefs.getBoolean("plant_unlocked_$id", def.startsUnlocked)
    }

    /** 식물의 현재 성장 단계(0 씨앗 ~ 3 개화). 잠겨 있으면 0. */
    fun plantStage(id: String): Int = prefs.getInt("plant_stage_$id", Garden.STAGE_SEED)

    fun plantStages(): Map<String, Int> = Garden.PLANTS.associate { it.id to plantStage(it.id) }

    /** 씨앗을 써서 잠긴 식물을 깨운다. */
    fun unlockPlant(id: String): Boolean {
        if (isPlantUnlocked(id)) return true
        if (!spendSeeds(Garden.UNLOCK_SEED_COST)) return false
        prefs.edit().putBoolean("plant_unlocked_$id", true).apply()
        bump()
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
        return next
    }

    // ------------------------------------------------------------------
    // 햇살 온실 복원 진행도
    // ------------------------------------------------------------------

    fun restorePoints(): Int = prefs.getInt("restore_points", 0)

    fun restoreStep(): Int = Garden.restoreStep(restorePoints())

    fun clearProgressForTests() {
        prefs.edit().clear().apply()
        bump()
    }
}
