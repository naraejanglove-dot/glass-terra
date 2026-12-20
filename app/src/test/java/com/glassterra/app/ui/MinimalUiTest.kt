package com.glassterra.app.ui

import com.glassterra.app.meta.Garden
import com.glassterra.core.Goal
import com.glassterra.core.GoalType
import com.glassterra.core.StageCatalog
import com.glassterra.core.StageConfig
import com.glassterra.core.TileColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v13 「글자 70% 덜어낸 스토어 게임 UI」 모델 검증.
 *
 * - 로비 허브 챕터 4종(햇살·가을·달빛·겨울)의 온실 id·스테이지 구간·유리 돔 이미지
 * - 목표 아이콘 배지(💥 0/2 · 🌈 0/2), 부스터 배지(✂️ 0), 클리어 보상 배지(⭐ 640 · 💧 +20)
 */
class MinimalUiTest {

    private val stages: List<StageConfig> = StageCatalog.loadDefault()

    // ---- 로비 허브 챕터 ----

    @Test
    fun `허브 챕터 4종은 온실 4곳과 1대1로 맞는다`() {
        assertEquals(4, HubChapter.entries.size)
        assertEquals(Garden.GREENHOUSE_SUNLIT, HubChapter.SUNLIT.greenhouseId)
        assertEquals(Garden.GREENHOUSE_AUTUMN, HubChapter.AUTUMN.greenhouseId)
        assertEquals(Garden.GREENHOUSE_MOONLIT, HubChapter.MOONLIT.greenhouseId)
        assertEquals(Garden.GREENHOUSE_WINTER, HubChapter.WINTER.greenhouseId)
        assertEquals(listOf("햇살", "가을", "달빛", "겨울"), HubChapter.entries.map { it.labelKo })
    }

    @Test
    fun `허브 챕터 구간은 스테이지 1~30을 빈틈없이 덮고 퍼즐 배경 챕터와 같다`() {
        val covered = HubChapter.entries.flatMap { hubChapterStages(it).toList() }
        assertEquals((1..30).toList(), covered)
        for (ch in HubChapter.entries) {
            for (stage in hubChapterStages(ch)) {
                assertEquals("stage=$stage", puzzleChapterForStage(stage).greenhouseId, ch.greenhouseId)
                assertEquals(ch, hubChapterOfStage(stage))
            }
        }
        // 스테이지 카탈로그의 스테이지 수도 30개다
        assertEquals(30, stages.size)
    }

    @Test
    fun `챕터 화살표는 4챕터를 양방향으로 순환한다`() {
        assertEquals(HubChapter.AUTUMN, hubChapterStep(HubChapter.SUNLIT, +1))
        assertEquals(HubChapter.WINTER, hubChapterStep(HubChapter.SUNLIT, -1))
        assertEquals(HubChapter.WINTER, hubChapterStep(HubChapter.AUTUMN, -2))
        assertEquals(HubChapter.SUNLIT, hubChapterStep(HubChapter.WINTER, +1))
        for (ch in HubChapter.entries) {
            assertEquals(ch, hubChapterStep(hubChapterStep(ch, +1), -1))
        }
    }

    @Test
    fun `챕터 별 진행도는 그 챕터 스테이지 별 합계이고 최대 별은 스테이지 수 곱하기 3이다`() {
        assertEquals(30, hubChapterMaxStars(HubChapter.SUNLIT)) // 10판 × 3
        assertEquals(15, hubChapterMaxStars(HubChapter.AUTUMN)) // 5판 × 3
        assertEquals(15, hubChapterMaxStars(HubChapter.MOONLIT))
        assertEquals(30, hubChapterMaxStars(HubChapter.WINTER))
        assertEquals(90, HubChapter.entries.sumOf { hubChapterMaxStars(it) })

        val stars = (1..30).associateWith { s -> if (s <= 12) 3 else if (s == 13) 1 else 0 }
        assertEquals(30, hubChapterStars(HubChapter.SUNLIT) { stars.getValue(it) })
        assertEquals(7, hubChapterStars(HubChapter.AUTUMN) { stars.getValue(it) }) // 11·12 각 3 + 13 하나 1
        assertEquals(0, hubChapterStars(HubChapter.MOONLIT) { stars.getValue(it) })
        assertEquals("37/90", hubStarText(stars.values.sum(), 90))
    }

    @Test
    fun `챕터 배지 문구는 열림이면 별 진행도이고 잠김이면 자물쇠만이다`() {
        val stars = { _: Int -> 2 }
        assertEquals("⭐ 20/30", hubChapterBadgeText(HubChapter.SUNLIT, stars, unlocked = true))
        assertEquals("⭐ 10/15", hubChapterBadgeText(HubChapter.AUTUMN, stars, unlocked = true))
        assertEquals("🔒", hubChapterBadgeText(HubChapter.MOONLIT, stars, unlocked = false))
        assertEquals("STAGE 12", hubPlayStageText(12))
    }

    @Test
    fun `허브 유리 돔 4종과 클리어 돔·로비 배경 리소스는 서로 다르다`() {
        val domes = HubChapter.entries.map { hubDomeRes(it) }
        assertEquals(4, domes.toSet().size)
        assertTrue(domes.all { it != 0 })
        val extras = setOf(lobbyBackgroundRes(), clearDomeRes())
        assertTrue(extras.all { it != 0 })
        assertTrue(extras.intersect(domes.toSet()).isEmpty())
        assertNotEquals(lobbyBackgroundRes(), clearDomeRes())
    }

    // ---- 퍼즐 HUD 목표 아이콘 배지 ----

    @Test
    fun `목표 배지는 아이콘과 숫자만 쓴다 — 총 폭발은 💥, 연쇄는 🌈`() {
        val total = Goal(GoalType.TOTAL_EXPLOSIONS, 2)
        val chain = Goal(GoalType.CHAIN_BURSTS, 2)
        assertEquals("💥", goalBadgeEmoji(total))
        assertEquals("🌈", goalBadgeEmoji(chain))
        assertEquals("0/2", goalBadgeText(total, 0))
        assertEquals("1/2", goalBadgeText(chain, 1))
        assertEquals("총 폭발 0/2", goalBadgeDescription(total, 0))
        assertEquals("💥 2", goalBadgeShort(total))
        assertEquals("🌈 2", goalBadgeShort(chain))
    }

    @Test
    fun `색 폭발 목표는 색 보석 점으로 그리고 나머지 목표 유형도 모두 아이콘이 있다`() {
        val color = Goal(GoalType.COLOR_EXPLOSIONS, 3, TileColor.CORAL)
        assertNull(goalBadgeEmoji(color))
        assertEquals("💠 3", goalBadgeShort(color))
        for (t in GoalType.entries) {
            if (t == GoalType.COLOR_EXPLOSIONS) continue
            val g = Goal(t, 1)
            assertNotNull("type=$t", goalBadgeEmoji(g))
            assertFalse(goalBadgeText(g, 0).isBlank())
        }
        assertEquals("💎", goalBadgeEmoji(Goal(GoalType.SCORE, 100)))
        assertEquals("🔓", goalBadgeEmoji(Goal(GoalType.SEAL_BREAKS, 2)))
        assertEquals("🔥", goalBadgeEmoji(Goal(GoalType.MAX_CHAIN, 3)))
    }

    @Test
    fun `스테이지 카드 목표 배지와 기믹 이모지는 실제 스테이지에서도 비어 있지 않다`() {
        val first = stages.first()
        val badges = stageGoalBadges(first)
        assertEquals(first.goals.size, badges.size)
        assertTrue(badges.all { it.contains(' ') && it.any { ch -> ch.isDigit() } })

        // 기믹(프리즘·태양꽃·봉인·가위·새로고침)이 하나라도 있는 스테이지가 있다
        val withGimmick = stages.firstOrNull { stageGimmickEmojis(it).isNotEmpty() }
        assertNotNull(withGimmick)
        val emojis = stageGimmickEmojis(withGimmick!!)
        assertTrue(emojis.isNotEmpty())
        assertTrue(emojis.all { it.isNotBlank() })
        for (e in emojis) assertTrue(e in setOf("💎", "🌻", "🔒", "✂️", "🔄"))
    }

    // ---- 부스터 · 보상 배지 ----

    @Test
    fun `부스터 배지는 숫자만 쓰고 0개이면 흐리게 보인다`() {
        assertEquals("0", boosterBadgeText(0))
        assertEquals("3", boosterBadgeText(3))
        assertTrue(boosterIsDim(0, active = false))
        assertFalse(boosterIsDim(1, active = false))
        assertFalse(boosterIsDim(0, active = true)) // 선택 중에는 0이어도 강조
    }

    @Test
    fun `클리어 보상 배지는 별 점수·물방울·씨앗 2~3개만 보여 준다`() {
        assertEquals(
            listOf(RewardBadge("⭐", "640"), RewardBadge("💧", "+20")),
            clearRewardBadges(score = 640, droplets = 20, seeds = 0),
        )
        assertEquals(
            listOf(RewardBadge("⭐", "1,240"), RewardBadge("💧", "+25"), RewardBadge("🌱", "+1")),
            clearRewardBadges(score = 1240, droplets = 25, seeds = 1),
        )
    }

    @Test
    fun `챕터 완주 배지는 10·15·20·30 스테이지에서만 나온다`() {
        assertEquals("🏆 챕터 1 완료", chapterClearBadge(10, 30))
        assertEquals("🏆 챕터 2 완료", chapterClearBadge(15, 30))
        assertEquals("🏆 챕터 3 완료", chapterClearBadge(20, 30))
        assertEquals("🏆 전 스테이지 완료", chapterClearBadge(30, 30))
        for (s in listOf(1, 5, 9, 11, 16, 21, 29)) {
            assertNull("stage=$s", chapterClearBadge(s, 30))
        }
    }
}
