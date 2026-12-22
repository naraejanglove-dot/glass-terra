package com.glassterra.app.ui

import com.glassterra.app.meta.Garden
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R2.1 P2 — 온실 상단 한 줄 바(복원 진행 띠 + 꾸미기 버튼) 겹침 방지 단위 검증.
 *
 * - 복원 띠는 weight(1f), 꾸미기 버튼은 고정 폭이라 겹치지 않고, 남은 폭이 띠의 글자 영역이 된다.
 * - 그 글자 영역 안에서 복원 단계 이름과 `다음: …` 미리보기가 360dp 화면·글꼴 1.4~1.5배에서 2줄 안에 들어간다.
 * - `Garden.restoreStepName` 데이터는 그대로다.
 */
class GreenhouseTopBarTest {

    private val greenhouses = Garden.GREENHOUSES

    private fun stepNameLine(ghId: String, step: Int): String =
        if (step >= Garden.RESTORE_MAX_STEPS) "복원 완료"
        else "복원 $step/${Garden.RESTORE_MAX_STEPS} · ${Garden.restoreStepName(ghId, step)}"

    @Test
    fun `온실 상단 바 폭 상수 합이 실제 레이아웃과 맞는다`() {
        // 바깥 padding 20 + 간격 6 + 띠 padding 19 + 막대 61 + 띠 안 간격 6 = 112dp
        val fixed = GreenhouseTopBarLayout.ROW_PADDING_H_DP + GreenhouseTopBarLayout.ROW_GAP_DP +
            GreenhouseTopBarLayout.STRIP_PADDING_H_DP + GreenhouseTopBarLayout.STRIP_BARS_DP +
            GreenhouseTopBarLayout.STRIP_INNER_GAP_DP
        assertTrue("fixed=$fixed", fixed in 100f..120f)
        // 꾸미기 버튼은 화면 폭과 무관한 고정 폭(아이콘·간격·패딩 + 글자 두 개)
        val deco = GreenhouseTopBarLayout.DECO_FIXED_DP +
            estimatedTextWidthDp("꾸미기", GreenhouseTopBarLayout.DECO_FONT_SP) +
            estimatedTextWidthDp("0/4", GreenhouseTopBarLayout.DECO_BADGE_FONT_SP) +
            GreenhouseTopBarLayout.DECO_BADGE_PADDING_H_DP
        assertTrue("deco=$deco", deco in 90f..115f)
        // 가용 폭 = 화면 폭 - 꾸미기 폭 - 고정 몫
        val avail = greenhouseRestoreTextAvailDp(360, 1.0f)
        assertTrue("avail=$avail", avail > 130f && avail < 170f)
    }

    @Test
    fun `360dp 화면 보통 글꼴에서 햇살 온실 복원 띠 문구는 한 줄에 들어간다`() {
        val avail = greenhouseRestoreTextAvailDp(360, 1.0f)
        for (gh in greenhouses) {
            for (step in 0 until Garden.RESTORE_MAX_STEPS) {
                val name = stepNameLine(gh.id, step)
                val nameW = estimatedTextWidthDp(name, GreenhouseTopBarLayout.STRIP_NAME_FONT_SP)
                val next = "다음: ${Garden.restoreStepName(gh.id, step + 1)}"
                val nextW = estimatedTextWidthDp(next, GreenhouseTopBarLayout.STRIP_NEXT_FONT_SP)
                // 어느 온실이든 2줄(maxLines=2) 안에는 반드시 들어간다
                assertTrue("${gh.id} step=$step name=$name w=$nameW avail=$avail", nameW * 1.15f <= avail * 2f)
                assertTrue("${gh.id} step=$step next=$next w=$nextW avail=$avail", nextW * 1.15f <= avail * 2f)
                // 현재 노출 중인 햇살 온실은 보통 글꼴에서 한 줄에 들어간다
                if (gh.id == Garden.GREENHOUSE_SUNLIT) {
                    assertTrue("${gh.id} step=$step name=$name w=$nameW avail=$avail", nameW * 1.15f <= avail)
                    assertTrue("${gh.id} step=$step next=$next w=$nextW avail=$avail", nextW * 1.15f <= avail)
                }
            }
        }
    }

    @Test
    fun `글꼴 배율 1_4와 1_5배에서도 360dp 화면 복원 띠 글자가 2줄 안에 들어간다`() {
        for (scale in floatArrayOf(1.4f, 1.5f)) {
            val avail = greenhouseRestoreTextAvailDp(360, scale)
            assertTrue("scale=$scale avail=$avail", avail >= 110f)
            val capacity = avail * 2f
            for (gh in greenhouses) {
                for (step in 0 until Garden.RESTORE_MAX_STEPS) {
                    val name = stepNameLine(gh.id, step)
                    val nameW = estimatedTextWidthDp(name, GreenhouseTopBarLayout.STRIP_NAME_FONT_SP * scale)
                    assertTrue(
                        "scale=$scale ${gh.id} step=$step name=$name w=$nameW cap=$capacity",
                        nameW * 1.15f <= capacity,
                    )
                    val next = "다음: ${Garden.restoreStepName(gh.id, step + 1)}"
                    val nextW = estimatedTextWidthDp(next, GreenhouseTopBarLayout.STRIP_NEXT_FONT_SP * scale)
                    assertTrue(
                        "scale=$scale ${gh.id} step=$step next=$next w=$nextW cap=$capacity",
                        nextW * 1.15f <= capacity,
                    )
                }
            }
        }
    }

    @Test
    fun `작은 320dp 화면 보통 글꼴에서도 복원 띠 글자가 2줄 안에 들어간다`() {
        val avail = greenhouseRestoreTextAvailDp(320, 1.0f)
        assertTrue("avail=$avail", avail >= 100f)
        for (gh in greenhouses) {
            for (step in 0 until Garden.RESTORE_MAX_STEPS) {
                val nameW = estimatedTextWidthDp(stepNameLine(gh.id, step), GreenhouseTopBarLayout.STRIP_NAME_FONT_SP)
                assertTrue("${gh.id} step=$step w=$nameW avail=$avail", nameW * 1.15f <= avail * 2f)
                val nextW = estimatedTextWidthDp("다음: ${Garden.restoreStepName(gh.id, step + 1)}", GreenhouseTopBarLayout.STRIP_NEXT_FONT_SP)
                assertTrue("${gh.id} step=$step nextW=$nextW avail=$avail", nextW * 1.15f <= avail * 2f)
            }
        }
    }

    @Test
    fun `햇살 온실 복원 단계 이름 데이터는 그대로다`() {
        assertTrue(Garden.restoreStepName(Garden.GREENHOUSE_SUNLIT, 0) == "잠든 온실")
        assertTrue(Garden.restoreStepName(Garden.GREENHOUSE_SUNLIT, 1) == "바닥과 통로 정리")
        assertTrue(Garden.restoreStepName(Garden.GREENHOUSE_SUNLIT, 4) == "완전히 깨어난 햇살 온실")
    }
}
