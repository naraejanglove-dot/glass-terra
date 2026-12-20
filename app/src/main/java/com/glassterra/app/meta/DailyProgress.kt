package com.glassterra.app.meta

import com.glassterra.core.Rules
import java.time.LocalDate

/** 저장된 일일 도전 기록. */
data class DailyState(
    /** 마지막으로 일일 도전을 클리어한 날짜(YYYY-MM-DD). 없으면 null. */
    val lastClearedDate: String?,
    /** 그 날짜까지 이어진 연속 클리어 일수. */
    val streak: Int,
    /** 지금까지 최고 연속 클리어 일수. */
    val bestStreak: Int,
)

/**
 * 일일 도전 클리어 결과(보상 계산 포함).
 *
 * - [firstToday] 가 false 이면 오늘은 이미 클리어한 뒤의 재도전이라 보상은 0이다(기록만 갱신).
 * - [droplets] 는 물방울, [seeds] 는 씨앗 보상이다.
 */
data class DailyClearOutcome(
    val date: String,
    val firstToday: Boolean,
    val streak: Int,
    val bestStreak: Int,
    val newBestStreak: Boolean,
    val droplets: Int,
    val seeds: Int,
) {
    val alreadyClearedToday: Boolean get() = !firstToday
}

/**
 * 일일 도전 기록·보상 규칙 (Phase 3, Android 의존 없는 순수 Kotlin — `DailyProgressTest` 로 검증).
 *
 * 규칙 (docs/glass-terra-rules-v1.md 25장):
 * - 하루 첫 클리어에만 보상을 준다. 같은 날 재도전은 최고 점수·별만 갱신한다.
 * - 기본 물방울 20 + 별 3개면 +5.
 * - 연속 클리어 보너스: 2일째 +5, 3일째 +10, 4일째부터 +15(상한).
 * - 연속 클리어 3일마다 씨앗 1개.
 * - 하루라도 건너뛰면 연속은 1일부터 다시 시작한다. 빠진 날의 기존 성장·보상은 잃지 않는다(v2.4 §8).
 */
object DailyProgress {

    /** 연속 클리어 며칠마다 씨앗 1개를 주는지. */
    const val SEED_STREAK_STEP = Rules.DAILY_SEED_STREAK_STEP

    /** 연속 클리어 보너스가 오르는 최대 일수(그 이후로는 같은 보너스). */
    const val STREAK_BONUS_MAX_DAYS = Rules.DAILY_STREAK_BONUS_MAX_DAYS

    fun state(lastClearedDate: String?, streak: Int, bestStreak: Int): DailyState =
        DailyState(lastClearedDate, streak.coerceAtLeast(0), bestStreak.coerceAtLeast(0))

    /** [date] 에 이미 클리어했는가(오늘의 첫 클리어 여부). */
    fun isClearedOn(state: DailyState, date: String): Boolean = state.lastClearedDate == date

    /** [date] 의 전날 날짜 문자열. */
    fun previousDate(date: String): String = LocalDate.parse(date).minusDays(1).toString()

    /** [date] 의 다음 날짜 문자열. */
    fun nextDate(date: String): String = LocalDate.parse(date).plusDays(1).toString()

    /** 하루 첫 클리어 물방울 보상. */
    fun rewardDroplets(stars: Int, streak: Int): Int {
        val base = Rules.DAILY_DROPLETS_CLEAR
        val threeStar = if (stars >= Rules.MAX_STARS) Rules.DAILY_DROPLETS_THREE_STAR else 0
        val streakDays = (streak - 1).coerceIn(0, STREAK_BONUS_MAX_DAYS)
        return base + threeStar + streakDays * Rules.DAILY_STREAK_BONUS_DROPLETS
    }

    /** 연속 클리어 [streak] 일째의 씨앗 보상(3일마다 1개). */
    fun rewardSeeds(streak: Int): Int =
        if (streak > 0 && streak % SEED_STREAK_STEP == 0) 1 else 0

    /** [date] 에 일일 도전을 클리어했을 때의 기록 갱신과 보상. */
    fun applyClear(state: DailyState, date: String, stars: Int): DailyClearOutcome {
        val normalized = LocalDate.parse(date).toString()
        if (state.lastClearedDate == normalized) {
            return DailyClearOutcome(
                date = normalized,
                firstToday = false,
                streak = state.streak,
                bestStreak = state.bestStreak,
                newBestStreak = false,
                droplets = 0,
                seeds = 0,
            )
        }
        val continues = state.lastClearedDate != null &&
            state.lastClearedDate == previousDate(normalized)
        val newStreak = if (continues) state.streak + 1 else 1
        val newBest = newStreak > state.bestStreak
        val best = maxOf(state.bestStreak, newStreak)
        return DailyClearOutcome(
            date = normalized,
            firstToday = true,
            streak = newStreak,
            bestStreak = best,
            newBestStreak = newBest,
            droplets = rewardDroplets(stars, newStreak),
            seeds = rewardSeeds(newStreak),
        )
    }
}
