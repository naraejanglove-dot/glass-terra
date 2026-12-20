package com.glassterra.app.meta

/**
 * 게임 설명(HowToPlaySheet) 자동 노출 규칙 (순수 Kotlin, TutorialGuideTest).
 *
 * 첫 실행에서 **스테이지 1**에 처음 들어갈 때 한 번만 자동으로 띄운다.
 * 한 번 띄운 뒤에는 SharedPreferences `tutorial_seen` 을 기록해 다시 자동으로 뜨지 않는다
 * (언제든 상단 `?` 버튼으로 다시 열어볼 수 있다).
 */
object TutorialGuide {

    /** SharedPreferences 키. ProgressStore.tutorialSeen 이 이 키를 읽고 쓴다. */
    const val PREFS_KEY = "tutorial_seen"

    /**
     * [stageIndex] 스테이지를 시작할 때 게임 설명을 자동으로 띄울지.
     *
     * @param stageIndex 0-기반 스테이지 인덱스(스테이지 1 = 0)
     * @param daily 일일 도전이면 true (자동으로 띄우지 않는다)
     * @param tutorialSeen `tutorial_seen` 이 이미 기록되어 있는지
     */
    fun shouldAutoShow(stageIndex: Int, daily: Boolean, tutorialSeen: Boolean): Boolean =
        !daily && stageIndex == 0 && !tutorialSeen
}
