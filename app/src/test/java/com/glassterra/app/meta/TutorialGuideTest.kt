package com.glassterra.app.meta

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 게임 설명 자동 노출 규칙 테스트 (v0.8.0-guide). */
class TutorialGuideTest {

    @Test
    fun `스테이지 1 첫 진입이고 tutorial_seen 이 없으면 자동으로 띄운다`() {
        assertTrue(TutorialGuide.shouldAutoShow(stageIndex = 0, daily = false, tutorialSeen = false))
    }

    @Test
    fun `한 번 본 뒤에는 tutorial_seen 이 기록되어 다시 띄우지 않는다`() {
        assertFalse(TutorialGuide.shouldAutoShow(stageIndex = 0, daily = false, tutorialSeen = true))
    }

    @Test
    fun `스테이지 1이 아닌 다른 스테이지에서는 자동으로 띄우지 않는다`() {
        assertFalse(TutorialGuide.shouldAutoShow(stageIndex = 1, daily = false, tutorialSeen = false))
        assertFalse(TutorialGuide.shouldAutoShow(stageIndex = 11, daily = false, tutorialSeen = false))
    }

    @Test
    fun `일일 도전에서는 자동으로 띄우지 않는다`() {
        assertFalse(TutorialGuide.shouldAutoShow(stageIndex = 0, daily = true, tutorialSeen = false))
    }

    @Test
    fun `저장 키는 tutorial_seen 이다`() {
        assertTrue(TutorialGuide.PREFS_KEY == "tutorial_seen")
    }
}
