package com.glassterra.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R1 퍼즐 재설계 검증 (2026-12-21).
 *
 * 감사 보고서 PZ-01~PZ-04 의 처방이 실제로 수치로 확인되는지 자동 테스트로 고정한다.
 * - PZ-01(공간 압박 없음): 평균 보드 점유율이 예전(11.7~18.4%)에서 2.5~3.5배로 올라갔는가
 * - PZ-02(셔플백 운): 개장 부분 가방의 기준 색 운 좋음/나쁨 클리어율 차이가 ±8%p 안인가
 * - PZ-03/PZ-04(패턴 반복·선택 없음): 10개 스테이지의 목표·기믹 조합이 모두 다르고, 유효 선택지가 2개 이상인 결정이 충분한가
 * - 선택의 중요성: 같은 시드에서 휴리스틱(계획 플레이)이 랜덤·단순 탐욕 플레이를 크게 이기는가
 *
 * 300판 기준(기본 시드 2026). 1,000판 전체 수치는 docs/glass-terra-r1-design.md 참고.
 */
class R1DesignTest {

    companion object {
        const val GAMES = 300
        const val BASE_SEED = 2026L
    }

    private val stages by lazy { StageCatalog.loadDefault().filter { it.stage in 1..10 } }
    private val rows by lazy { R1Analysis.analyzeAll(stages, games = GAMES, baseSeed = BASE_SEED) }

    @Test
    fun `계획대로 두면 열 스테이지 모두 안정적으로 클리어한다`() {
        for (r in rows) {
            assertTrue("스테이지 ${r.stage}: 휴리스틱 클리어율 ${r.heuristicClearRate}", r.heuristicClearRate >= 0.93)
        }
    }

    @Test
    fun `선택의 중요성 - 계획 플레이가 랜덤과 단순 탐욕을 크게 이긴다`() {
        for (r in rows) {
            assertTrue(
                "스테이지 ${r.stage}: 휴리스틱 ${r.heuristicClearRate} vs 랜덤 ${r.randomClearRate}",
                r.heuristicVsRandomClearGap >= 0.80,
            )
            assertTrue("스테이지 ${r.stage}: 랜덤 클리어율 ${r.randomClearRate}", r.randomClearRate <= 0.05)
        }
        // 1~2(기본 배치 학습)는 "가장 많이 쌓인 같은 색 스택"이라는 단순 규칙과 같아도 된다.
        for (r in rows.filter { it.stage <= 2 }) {
            assertTrue("스테이지 ${r.stage}: 기본 학습 스테이지", r.simpleClearRate >= 0.90)
        }
        // 3~10 은 구조를 읽고 순서를 골라야만 한다: 단순 탐욕은 사실상 전멸, 격차 80%p 이상.
        for (r in rows.filter { it.stage >= 3 }) {
            assertTrue("스테이지 ${r.stage}: 단순 클리어율 ${r.simpleClearRate}", r.simpleClearRate <= 0.05)
            assertTrue(
                "스테이지 ${r.stage}: 휴리스틱 ${r.heuristicClearRate} vs 단순 ${r.simpleClearRate}",
                r.heuristicVsSimpleClearGap >= 0.80,
            )
            assertTrue("스테이지 ${r.stage}: 점수 격차 ${r.heuristicVsSimpleScoreGap}", r.heuristicVsSimpleScoreGap >= 500)
        }
    }

    @Test
    fun `유효 선택지 - 고를 거리가 있는 결정이 충분하다`() {
        for (r in rows) {
            assertTrue("스테이지 ${r.stage}: 평균 유효 선택지 ${r.avgEffectiveChoices}", r.avgEffectiveChoices >= 1.70)
        }
        val meanChoices = rows.map { it.avgEffectiveChoices }.average()
        assertTrue("10스테이지 평균 유효 선택지 $meanChoices", meanChoices >= 2.2)
        for (r in rows.filter { it.stage >= 3 }) {
            assertTrue("스테이지 ${r.stage}: 유효 선택지 2개 이상 비율 ${r.effectiveChoiceTwoPlusRate}", r.effectiveChoiceTwoPlusRate >= 0.40)
        }
        val meanTwoPlus = rows.map { it.effectiveChoiceTwoPlusRate }.average()
        assertTrue("10스테이지 평균 2개+ 비율 $meanTwoPlus", meanTwoPlus >= 0.55)
    }

    @Test
    fun `공간 긴장감 - 평균 보드 점유율이 예전의 두 배를 넘는다`() {
        // 재설계 전(2026-12-21 v16 시뮬레이션): 스테이지 1~10 평균 점유율 11.7~18.4%.
        for (r in rows) {
            val floor = if (r.stage <= 2) 0.35 else 0.43
            assertTrue("스테이지 ${r.stage}: 평균 점유율 ${r.avgOccupancy}", r.avgOccupancy >= floor)
        }
        val meanOccupancy = rows.map { it.avgOccupancy }.average()
        assertTrue("10스테이지 평균 점유율 $meanOccupancy", meanOccupancy >= 0.47)
        // 9~10 번은 초기 20~22칸으로 빈 칸 10개 이하인 순간이 실제로 있다.
        assertTrue("스테이지 9: 빈 칸 10개 이하 비율", rows.first { it.stage == 9 }.tightTurnRate >= 0.08)
        assertTrue("스테이지 10: 빈 칸 10개 이하 비율", rows.first { it.stage == 10 }.tightTurnRate >= 0.04)
        assertTrue("스테이지 4: 빈 칸 10개 이하 비율", rows.first { it.stage == 4 }.tightTurnRate >= 0.50)
    }

    @Test
    fun `셔플백 운 민감도 - 개장 부분 가방의 운 좋음과 나쁨 차이가 작다`() {
        // 재설계 전: 스테이지 5~8 에서 -26.5 ~ -35.9%p 차이로 클리어율이 가방 순서에 좌우됐다.
        for (r in rows) {
            val spread = r.luckSpread
            if (spread != null) {
                assertTrue("스테이지 ${r.stage}: 운 좋음/나쁨 차이 ${"%.1f".format(spread * 100)}%p", kotlin.math.abs(spread) <= 0.08)
            }
            // 시드 묶음별 편차도 표본 오차(300판·20묶음 → 이론 표준편차 ≤ 7%p) 안에서 작다.
            assertTrue("스테이지 ${r.stage}: 시드 블록 편차 ${"%.1f".format(r.seedBlockStd * 100)}%p", r.seedBlockStd <= 0.12)
        }
        // 기준 색이 뽑히는지가 결과를 가르지 않는다: 운 좋음/나쁨 클리어율 모두 93% 이상.
        for (r in rows) {
            r.luckyClearRate?.let { assertTrue("스테이지 ${r.stage}: 운 좋음 클리어율 $it", it >= 0.93) }
            r.unluckyClearRate?.let { assertTrue("스테이지 ${r.stage}: 운 나쁨 클리어율 $it", it >= 0.93) }
        }
    }

    @Test
    fun `열 스테이지는 목표와 기믹 조합이 모두 다르다`() {
        val signatures = stages.map { s ->
            val gimmicks = buildList {
                if (s.hasPrism) add("prism")
                if (s.sunflowerEnabled) add("sunflower")
                if (s.sealed.isNotEmpty()) add("seal${s.sealed.size}")
            }.joinToString("+")
            s.goals.joinToString("+") { g -> "${g.type}:${g.target}${g.color?.let { ":$it" } ?: ""}" } + "|" + gimmicks
        }
        assertEquals("열 스테이지의 목표·기믹 조합은 서로 달라야 한다", 10, signatures.toSet().size)
        assertEquals("열 스테이지의 제목은 서로 달라야 한다", 10, stages.map { it.title }.toSet().size)
    }
}
