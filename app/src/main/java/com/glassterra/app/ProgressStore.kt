package com.glassterra.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * 스테이지 1~10 진행 상황(별·최고 점수·누적 물방울/씨앗)과 설정(소리·진동 토글)을
 * SharedPreferences 에 저장한다.
 *
 * [version] 은 Compose 상태로, 값을 바꿀 때마다 올라가 화면이 즉시 새 값을 읽게 한다.
 */
class ProgressStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("glass_terra_p1", Context.MODE_PRIVATE)

    var version by mutableIntStateOf(0)
        private set

    fun stars(stage: Int): Int = prefs.getInt("stars_$stage", 0)

    fun bestScore(stage: Int): Int = prefs.getInt("best_$stage", 0)

    fun isCleared(stage: Int): Boolean = stars(stage) > 0

    fun droplets(): Int = prefs.getInt("droplets", 0)

    fun seeds(): Int = prefs.getInt("seeds", 0)

    fun totalStars(): Int = (1..10).sumOf { stars(it) }

    /** 클리어한 가장 높은 스테이지(없으면 0). */
    fun maxClearedStage(): Int = (1..10).lastOrNull { isCleared(it) } ?: 0

    /** 이어하기가 가리킬 스테이지(1~10). 모두 클리어했으면 마지막 스테이지. */
    fun nextStageToPlay(): Int = (maxClearedStage() + 1).coerceIn(1, 10)

    var unlockAll: Boolean
        get() = prefs.getBoolean("unlock_all", false)
        set(value) {
            prefs.edit().putBoolean("unlock_all", value).apply()
            version++
        }

    /** 스테이지가 열려 있는가: 클리어한 다음 스테이지까지(또는 전체 열기). */
    fun isStageUnlocked(stage: Int): Boolean =
        unlockAll || stage <= (maxClearedStage() + 1).coerceAtMost(10)

    var sfxEnabled: Boolean
        get() = prefs.getBoolean("sfx_enabled", true)
        set(value) {
            prefs.edit().putBoolean("sfx_enabled", value).apply()
            version++
        }

    var hapticsEnabled: Boolean
        get() = prefs.getBoolean("haptics_enabled", true)
        set(value) {
            prefs.edit().putBoolean("haptics_enabled", value).apply()
            version++
        }

    /** 클리어 기록: 별은 최고값, 점수는 최고 기록, 물방울·씨앗은 누적한다. */
    fun recordClear(stage: Int, stars: Int, finalScore: Int, droplets: Int, seeds: Int) {
        val oldStars = stars(stage)
        val oldBest = bestScore(stage)
        prefs.edit()
            .putInt("stars_$stage", maxOf(oldStars, stars))
            .putInt("best_$stage", maxOf(oldBest, finalScore))
            .putInt("droplets", droplets() + droplets)
            .putInt("seeds", seeds() + seeds)
            .apply()
        version++
    }
}
