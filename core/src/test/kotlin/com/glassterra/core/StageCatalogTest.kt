package com.glassterra.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StageCatalogTest {

    @Test
    fun `stages json 은 스테이지 1~30 을 순서대로 담는다`() {
        val stages = StageCatalog.loadDefault()
        assertEquals(StageCatalog.STAGE_COUNT, stages.size)
        assertEquals(30, stages.size)
        assertEquals((1..30).toList(), stages.map { it.stage })
        assertEquals(
            listOf(
                "첫 번째 정원", "같은 색의 힘", "세 가지 선택", "공간을 생각하자", "첫 번째 연쇄",
                "새로운 목표", "선택과 판단", "연쇄를 노려라", "정원의 시험", "첫 번째 온실의 시작",
                "첫 단풍과 프리즘", "호박빛 태양꽃", "단풍 숲의 봉인 유리", "수확의 시험", "가을 온실 완성",
                "가위의 등장", "새로고침의 바람", "봉인의 정원", "수정의 연쇄", "달빛 온실의 문",
                "서리의 첫걸음", "고드름 꽃", "눈보라의 가위", "얼음 정원의 바람", "서리꽃의 시험",
                "설원의 가지치기", "눈결정 프리즘", "겨울 정원의 연쇄", "얼어붙은 미로", "겨울 온실 완성",
            ),
            stages.map { it.title },
        )
        // 1~10 규칙 v1 스테이지는 Phase 2·3 기믹이 꺼져 있다.
        for (s in stages.take(10)) {
            assertEquals("스테이지 ${s.stage}: 프리즘", 0.0, s.prismRate, 0.0)
            assertFalse("스테이지 ${s.stage}: 태양꽃", s.sunflowerEnabled)
            assertTrue("스테이지 ${s.stage}: 봉인", s.sealed.isEmpty())
            assertEquals("스테이지 ${s.stage}: 가위", 0, s.scissorStart)
            assertEquals("스테이지 ${s.stage}: 새로고침", 0, s.refreshStart)
        }
        // 11~15 Phase 2 스테이지: 프리즘·태양꽃·봉인이 자연스럽게 등장한다.
        val byStage = stages.associateBy { it.stage }
        val s11 = byStage.getValue(11)
        assertTrue(s11.hasPrism)
        assertTrue(s11.initialTray!!.any { it.isPrism })
        val s12 = byStage.getValue(12)
        assertTrue(s12.sunflowerEnabled)
        assertTrue(s12.sunflowerStart in 1..Rules.SUNFLOWER_MAX_CHARGES)
        val s13 = byStage.getValue(13)
        assertEquals(2, s13.sealed.size)
        assertEquals(listOf(GoalType.TOTAL_EXPLOSIONS, GoalType.SEAL_BREAKS), s13.goals.map { it.type })
        val s14 = byStage.getValue(14)
        assertTrue(s14.hasPrism && s14.sunflowerEnabled && s14.sealed.isNotEmpty())
        val s15 = byStage.getValue(15)
        assertTrue(s15.hasPrism && s15.sunflowerEnabled && s15.sealed.isNotEmpty())
        assertEquals(1, s15.seedFirstClear)
        assertTrue(s15.goals.any { it.type == GoalType.SEAL_BREAKS })
        assertTrue(s15.goals.any { it.type == GoalType.MAX_CHAIN && it.target == 3 })
        // 16~20 Phase 3 스테이지: 부스터와 특수 타일이 어우러진다.
        val s16 = byStage.getValue(16)
        assertEquals(1, s16.scissorStart)
        assertEquals(1, s16.scissorReward)
        assertFalse(s16.isDaily)
        val s17 = byStage.getValue(17)
        assertEquals(1, s17.refreshStart)
        assertEquals(1, s17.refreshReward)
        val s18 = byStage.getValue(18)
        assertEquals(1, s18.scissorStart)
        assertEquals(1, s18.refreshStart)
        assertEquals(2, s18.sealed.size)
        val s19 = byStage.getValue(19)
        assertTrue(s19.sunflowerEnabled && s19.hasPrism && s19.sealed.isNotEmpty())
        assertTrue(s19.scissorStart >= 1 && s19.refreshStart >= 1)
        val s20 = byStage.getValue(20)
        assertTrue(s20.sunflowerEnabled && s20.hasPrism && s20.sealed.isNotEmpty())
        assertTrue(s20.scissorStart >= 1 && s20.refreshStart >= 1)
        assertEquals(1, s20.seedFirstClear)
        assertTrue(s20.goals.any { it.type == GoalType.SEAL_BREAKS })
        assertTrue(s20.goals.any { it.type == GoalType.MAX_CHAIN && it.target == 3 })
        assertTrue(s20.goals.any { it.type == GoalType.CHAIN_BURSTS })

        // 21~30 Phase 4(겨울 온실) 스테이지: 프리즘·태양꽃·봉인·가위·새로고침이 단계적으로 조합된다.
        val s21 = byStage.getValue(21)
        assertTrue(s21.hasPrism && s21.sealed.size == 2)
        assertTrue(s21.initialTray!!.any { it.isPrism })
        assertTrue(s21.goals.any { it.type == GoalType.SEAL_BREAKS })
        val s22 = byStage.getValue(22)
        assertTrue(s22.sunflowerEnabled && s22.sunflowerStart == 1)
        assertTrue(s22.goals.any { it.type == GoalType.CHAIN_BURSTS })
        val s23 = byStage.getValue(23)
        assertEquals(1, s23.scissorStart)
        assertEquals(1, s23.scissorReward)
        assertTrue(s23.initialTiles.size >= 20) // 빽빽한 보드
        val s24 = byStage.getValue(24)
        assertEquals(1, s24.refreshStart)
        assertEquals(1, s24.refreshReward)
        assertTrue(s24.hasPrism && s24.sunflowerEnabled)
        val s25 = byStage.getValue(25)
        assertTrue(s25.hasPrism && s25.sunflowerEnabled && s25.sealed.size == 2)
        assertTrue(s25.scissorStart >= 1 && s25.refreshStart >= 1)
        assertTrue(s25.goals.any { it.type == GoalType.MAX_CHAIN && it.target == 3 })
        val s26 = byStage.getValue(26)
        assertTrue(s26.hasPrism && s26.sealed.size == 2)
        assertEquals(1, s26.scissorStart)
        assertEquals(1, s26.refreshStart)
        val s27 = byStage.getValue(27)
        assertTrue(s27.hasPrism && s27.sunflowerEnabled)
        val colorGoal27 = s27.goals.first { it.type == GoalType.COLOR_EXPLOSIONS }
        assertEquals(TileColor.GOLD, colorGoal27.color)
        val s28 = byStage.getValue(28)
        assertTrue(s28.sealed.size == 2 && s28.sunflowerEnabled && s28.hasPrism)
        assertTrue(s28.goals.any { it.type == GoalType.MAX_CHAIN && it.target == 3 })
        assertTrue(s28.goals.any { it.type == GoalType.SEAL_BREAKS })
        val s29 = byStage.getValue(29)
        assertEquals(1, s29.scissorStart)
        assertEquals(1, s29.refreshStart)
        assertTrue(s29.sealed.size == 2 && s29.hasPrism)
        assertTrue(s29.initialTiles.size >= 20)
        val s30 = byStage.getValue(30)
        assertTrue(s30.hasPrism && s30.sunflowerEnabled && s30.sealed.size == 2)
        assertEquals(1, s30.scissorStart)
        assertEquals(1, s30.refreshStart)
        assertEquals(1, s30.scissorReward)
        assertEquals(1, s30.refreshReward)
        assertEquals(1, s30.seedFirstClear)
        assertEquals(
            setOf(GoalType.TOTAL_EXPLOSIONS, GoalType.MAX_CHAIN, GoalType.CHAIN_BURSTS, GoalType.SEAL_BREAKS),
            s30.goals.map { it.type }.toSet(),
        )
    }

    @Test
    fun `모든 스테이지는 이동 수, 초기 타일, 트레이, 목표, 별 기준이 유효하다`() {
        for (s in StageCatalog.loadDefault()) {
            assertTrue("스테이지 ${s.stage}: moves", s.moves > 0)
            assertTrue("스테이지 ${s.stage}: 트레이 3칸", s.initialTray?.size == Rules.TRAY_SIZE)
            assertTrue("스테이지 ${s.stage}: 초기 타일 1개 이상", s.initialTiles.isNotEmpty())
            assertTrue("스테이지 ${s.stage}: 초기 타일 수량 1~9", s.initialTiles.all { it.count in 1..9 })
            val board = s.createBoard()
            assertEquals(30, board.emptyCount() + s.initialTiles.size)
            assertTrue("스테이지 ${s.stage}: 목표 존재", s.goals.isNotEmpty())
            assertTrue("스테이지 ${s.stage}: star2 <= star3", s.star2Score <= s.star3Score)
            assertTrue("스테이지 ${s.stage}: 기본 물방울", s.dropletsClear > 0)
            assertTrue("스테이지 ${s.stage}: 한 줄 힌트", s.hint.isNotBlank())
            // 목표 수치는 이동 수 안에서 달성 가능한 범위여야 한다.
            for (g in s.goals) {
                if (g.type != GoalType.MAX_CHAIN) assertTrue(g.target <= s.moves)
            }
        }
    }

    @Test
    fun `스테이지별 목표 유형과 마일스톤 보상이 설계와 같다`() {
        val stages = StageCatalog.loadDefault().associateBy { it.stage }
        assertEquals(listOf(GoalType.TOTAL_EXPLOSIONS), stages.getValue(1).goals.map { it.type })
        assertEquals(listOf(GoalType.TOTAL_EXPLOSIONS), stages.getValue(2).goals.map { it.type })
        assertEquals(listOf(GoalType.TOTAL_EXPLOSIONS), stages.getValue(3).goals.map { it.type })
        assertEquals(listOf(GoalType.TOTAL_EXPLOSIONS), stages.getValue(4).goals.map { it.type })
        assertEquals(setOf(GoalType.TOTAL_EXPLOSIONS, GoalType.CHAIN_BURSTS), stages.getValue(5).goals.map { it.type }.toSet())
        assertEquals(setOf(GoalType.COLOR_EXPLOSIONS, GoalType.TOTAL_EXPLOSIONS), stages.getValue(6).goals.map { it.type }.toSet())
        assertEquals(TileColor.BLUE, stages.getValue(6).goals.first { it.type == GoalType.COLOR_EXPLOSIONS }.color)
        assertEquals(
            setOf(TileColor.CORAL, TileColor.MINT),
            stages.getValue(7).goals.filter { it.type == GoalType.COLOR_EXPLOSIONS }.map { it.color }.toSet(),
        )
        assertEquals(setOf(GoalType.MAX_CHAIN, GoalType.TOTAL_EXPLOSIONS), stages.getValue(8).goals.map { it.type }.toSet())
        assertEquals(3, stages.getValue(8).goals.first { it.type == GoalType.MAX_CHAIN }.target)
        assertEquals(
            setOf(GoalType.COLOR_EXPLOSIONS, GoalType.CHAIN_BURSTS, GoalType.TOTAL_EXPLOSIONS),
            stages.getValue(9).goals.map { it.type }.toSet(),
        )
        assertEquals(
            setOf(GoalType.COLOR_EXPLOSIONS, GoalType.MAX_CHAIN, GoalType.TOTAL_EXPLOSIONS),
            stages.getValue(10).goals.map { it.type }.toSet(),
        )
        // 마일스톤(5·10·15·20·30)만 최초 클리어 씨앗 1개
        assertEquals(1, stages.getValue(5).seedFirstClear)
        assertEquals(1, stages.getValue(10).seedFirstClear)
        assertEquals(1, stages.getValue(15).seedFirstClear)
        assertEquals(1, stages.getValue(20).seedFirstClear)
        assertEquals(1, stages.getValue(30).seedFirstClear)
        for (i in 1..30) if (i != 5 && i != 10 && i != 15 && i != 20 && i != 30) assertEquals(0, stages.getValue(i).seedFirstClear)
    }

    @Test
    fun `연쇄를 배우는 스테이지는 연쇄 준비 배치를 초기 보드에 갖고 있다`() {
        val stages = StageCatalog.loadDefault().associateBy { it.stage }
        // 스테이지 5: 폭발하면 바로 파문이 이어지는 같은 색 9 세 칸
        val s5 = stages.getValue(5).createBoard()
        assertEquals(TileColor.CORAL, s5[HexCoord(-1, 0)]?.color)
        assertEquals(9, s5.countAt(HexCoord(-1, 0)))
        assertEquals(TileColor.CORAL, s5[HexCoord(0, 0)]?.color)
        assertEquals(9, s5.countAt(HexCoord(0, 0)))
        assertEquals(TileColor.CORAL, s5[HexCoord(1, 0)]?.color)
        assertEquals(9, s5.countAt(HexCoord(1, 0)))

        // 스테이지 8: 9-8-9 배치(가운데를 채우면 3연쇄)
        val s8 = stages.getValue(8).createBoard()
        assertEquals(9, s8.countAt(HexCoord(-1, 0)))
        assertEquals(8, s8.countAt(HexCoord(0, 0)))
        assertEquals(9, s8.countAt(HexCoord(1, 0)))
        assertEquals(9, s8.countAt(HexCoord(-1, 1)))
        assertEquals(8, s8.countAt(HexCoord(0, 1)))
        assertEquals(9, s8.countAt(HexCoord(1, 1)))
    }

    @Test
    fun `직렬화 후 다시 읽어도 같은 설정이다`() {
        val stages = StageCatalog.loadDefault()
        val json = StageCatalog.toJson(stages)
        val parsed = StageCatalog.parse(json)
        assertEquals(stages, parsed)
        assertNotNull(StageCatalog.parse(json))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `유효하지 않은 스테이지 구성은 거부한다 - 스테이지 번호 중복`() {
        val stages = StageCatalog.loadDefault()
        StageCatalog.validate(stages.dropLast(1) + stages.last().copy(stage = 9))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `유효하지 않은 스테이지 구성은 거부한다 - 목표가 이동 수보다 큼`() {
        val stages = StageCatalog.loadDefault()
        val broken = stages.mapIndexed { i, s ->
            if (i == 0) s.copy(goals = listOf(Goal(GoalType.TOTAL_EXPLOSIONS, s.moves + 1))) else s
        }
        StageCatalog.validate(broken)
    }
}
