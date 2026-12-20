package com.glassterra.core

import java.time.LocalDate

/**
 * 일일 도전 (Phase 3) — 날짜(`YYYY-MM-DD`)로 고정되는 하루 1판 퍼즐.
 *
 * - 날짜 문자열에서 **고정 시드**(FNV-1a 64비트 해시)를 만든다. 같은 날짜 → 항상 같은 스테이지·같은 타일 순서.
 * - 고정 템플릿 4종을 날짜(epochDay)에 따라 돌아가며 쓰고, 보드 대칭(좌우·180° 회전)과 색 순환(또는 목표 색 선택)으로
 *   날마다 판이 조금씩 달라지게 한다(v2.2 §7 "고정 템플릿 + 날짜 시드", v2.4 §8 일일 퍼즐 도전).
 * - 보상(물방울·연속 클리어 씨앗)은 앱(`DailyProgress`·`ProgressStore`)이 날짜별 첫 클리어에만 지급한다.
 *   이 스테이지 설정 자체는 `dropletsClear = 0`, `seedFirstClear = 0` 이다(엔진 보상 0, 일일 보상은 앱이 계산).
 * - 모든 템플릿은 부스터 없이도 클리어할 수 있게 설계하고, 1,000판 시뮬레이션으로 밸런스를 검증한다.
 */
object DailyChallenge {

    /** 일일 도전 설정의 스테이지 번호(카탈로그 1~20 밖의 값). */
    const val STAGE_NUMBER = 0

    /** 일일 도전 스테이지 이름. */
    const val TITLE = "일일 도전"

    private val DATE_REGEX = Regex("\\d{4}-\\d{2}-\\d{2}")

    /** 날짜 문자열을 검증하고 `YYYY-MM-DD` 로 정규화한다. */
    fun normalizeDate(date: String): String {
        require(DATE_REGEX.matches(date)) { "날짜 형식은 YYYY-MM-DD 입니다: $date" }
        return try {
            LocalDate.parse(date).toString()
        } catch (e: Exception) {
            throw IllegalArgumentException("달력에 없는 날짜입니다: $date", e)
        }
    }

    /** 날짜(YYYY-MM-DD)의 epoch day. 템플릿·변형 선택에 쓴다. */
    fun epochDay(date: String): Long = LocalDate.parse(normalizeDate(date)).toEpochDay()

    /**
     * 날짜 기반 고정 시드. FNV-1a 64비트 해시라 문자열만 같으면 플랫폼과 무관하게 같은 값이 나온다.
     */
    fun seedFor(date: String): Long {
        val key = "glass-terra-daily:" + normalizeDate(date)
        var hash = -0x340d631b7bdddcdbL // FNV-1a offset basis (0xcbf29ce484222325)
        for (ch in key.toByteArray(Charsets.UTF_8)) {
            hash = hash xor (ch.toLong() and 0xffL)
            hash *= 0x100000001b3L // FNV prime
        }
        return hash
    }

    /** 날짜에 해당하는 일일 도전 스테이지 설정. */
    fun forDate(date: String): StageConfig {
        val normalized = normalizeDate(date)
        val epochDay = LocalDate.parse(normalized).toEpochDay()
        val templateIndex = Math.floorMod(epochDay, TEMPLATES.size.toLong()).toInt()
        val variant = Math.floorMod(epochDay / TEMPLATES.size, 4L).toInt()
        val colorShift = Math.floorMod(epochDay / (TEMPLATES.size * 4L), 4L).toInt()
        val colorPick = Math.floorMod(epochDay / (TEMPLATES.size * 4L), 2L).toInt()
        return TEMPLATES[templateIndex].build(normalized, variant, colorShift, colorPick)
    }

    /** 템플릿 하나. */
    interface Template {
        val title: String
        val subtitle: String
        fun build(date: String, variant: Int, colorShift: Int, colorPick: Int): StageConfig
    }

    /** 좌표 대칭 변형 4종: 원본 · 180° 회전 · 좌우 반사 · 180° 회전+좌우 반사. */
    internal fun transformCoord(coord: HexCoord, variant: Int): HexCoord = when (variant and 3) {
        0 -> coord
        1 -> HexCoord(-1 - coord.q, -coord.r)
        2 -> HexCoord(-1 - coord.q - coord.r, coord.r)
        else -> HexCoord(coord.q + coord.r, -coord.r)
    }

    /** 색 순환(0~3). */
    internal fun shiftColor(color: TileColor, shift: Int): TileColor =
        TileColor.entries[Math.floorMod(color.ordinal + shift, TileColor.entries.size)]

    private fun coord(c: HexCoord, variant: Int): HexCoord = transformCoord(c, variant)

    private class TemplateSpec(
        override val title: String,
        override val subtitle: String,
        private val hint: String,
        private val moves: Int,
        private val goals: (shift: Int, pick: Int) -> List<Goal>,
        private val tileDefs: List<Triple<HexCoord, TileColor, Int>>,
        private val sealedDefs: List<Triple<HexCoord, TileColor, Int>> = emptyList(),
        private val trayColors: List<TileColor?>? = null,
        private val prismRate: Double = 0.0,
        private val sunflowerEnabled: Boolean = false,
        private val sunflowerStart: Int = 0,
        private val scissorStart: Int = 0,
        private val refreshStart: Int = 0,
        private val star2Score: Int,
        private val star3Score: Int,
    ) : Template {
        override fun build(date: String, variant: Int, colorShift: Int, colorPick: Int): StageConfig {
            val ts = tileDefs.map { (c0, color, count) ->
                val c = coord(c0, variant)
                InitialTile(c.q, c.r, shiftColor(color, colorShift), count)
            }
            val sealed = sealedDefs.map { (c0, _, hp) ->
                val c = coord(c0, variant)
                SealedCell(c.q, c.r, hp)
            }
            return StageConfig(
                stage = STAGE_NUMBER,
                title = TITLE,
                subtitle = subtitle,
                hint = hint,
                moves = moves,
                initialTiles = ts,
                initialTray = trayColors?.let { list ->
                    list.map { color -> if (color == null) TrayTile.prism() else TrayTile.basic(shiftColor(color, colorShift)) }
                },
                goals = goals(colorShift, colorPick),
                star2Score = star2Score,
                star3Score = star3Score,
                dropletsClear = 0,
                seedFirstClear = 0,
                prismRate = prismRate,
                sunflowerEnabled = sunflowerEnabled,
                sunflowerStart = sunflowerStart,
                sealed = sealed,
                scissorStart = scissorStart,
                refreshStart = refreshStart,
                dailyDate = date,
            )
        }
    }

    /**
     * 고정 템플릿 4종.
     *
     * 0. 연쇄의 노래 — 9-8-9 두 줄을 채워 3연쇄를 노리는 판 (최대 연쇄 3 + 총 폭발 7)
     * 1. 봉인의 아침 — 봉인된 유리 2칸을 태양꽃·연쇄로 깨는 판 (총 폭발 6 + 봉인 해제 2)
     * 2. 프리즘 정원 — 프리즘 타일로 목표 색 두 번 폭발 (목표 색 폭발 2 + 총 폭발 5)
     * 3. 온실지기의 도구 — 가위·새로고침·태양꽃을 함께 쓰는 종합 판 (총 폭발 8 + 연쇄 2)
     */
    private val TEMPLATES: List<Template> = listOf(
        TemplateSpec(
            title = "연쇄의 노래",
            subtitle = "9-8-9 두 줄을 이어 3연쇄 폭발",
            hint = "가운데 8 두 칸을 채우면 3연쇄가 준비돼요. 태양꽃으로 시작해도 좋아요!",
            moves = 8,
            goals = { _, _ ->
                listOf(Goal(GoalType.MAX_CHAIN, 3), Goal(GoalType.TOTAL_EXPLOSIONS, 7))
            },
            tileDefs = listOf(
                Triple(HexCoord(-1, 0), TileColor.CORAL, 9),
                Triple(HexCoord(0, 0), TileColor.CORAL, 8),
                Triple(HexCoord(1, 0), TileColor.CORAL, 9),
                Triple(HexCoord(-1, 1), TileColor.MINT, 9),
                Triple(HexCoord(0, 1), TileColor.MINT, 8),
                Triple(HexCoord(1, 1), TileColor.MINT, 9),
                Triple(HexCoord(0, -1), TileColor.BLUE, 7),
                Triple(HexCoord(1, -1), TileColor.GOLD, 6),
            ),
            trayColors = listOf(TileColor.CORAL, TileColor.MINT, TileColor.BLUE),
            sunflowerEnabled = true,
            sunflowerStart = 1,
            star2Score = 1420,
            star3Score = 1440,
        ),
        TemplateSpec(
            title = "봉인의 아침",
            subtitle = "봉인된 유리 2칸을 연쇄로 깨우기",
            hint = "봉인된 산호 스택 옆의 9 한 칸을 이용하면 연쇄로 봉인을 깰 수 있어요.",
            moves = 8,
            goals = { _, _ ->
                listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 6), Goal(GoalType.SEAL_BREAKS, 2))
            },
            tileDefs = listOf(
                Triple(HexCoord(0, 0), TileColor.CORAL, 8),
                Triple(HexCoord(-1, 0), TileColor.CORAL, 9),
                Triple(HexCoord(0, 1), TileColor.MINT, 8),
                Triple(HexCoord(1, 0), TileColor.BLUE, 8),
                Triple(HexCoord(0, -1), TileColor.GOLD, 8),
                Triple(HexCoord(1, 1), TileColor.MINT, 8),
            ),
            sealedDefs = listOf(
                Triple(HexCoord(0, 0), TileColor.CORAL, 1),
                Triple(HexCoord(0, 1), TileColor.MINT, 1),
            ),
            trayColors = listOf(TileColor.CORAL, TileColor.MINT, TileColor.BLUE),
            sunflowerEnabled = true,
            sunflowerStart = 1,
            refreshStart = 1,
            star2Score = 900,
            star3Score = 920,
        ),
        TemplateSpec(
            title = "프리즘 정원",
            subtitle = "프리즘 타일로 오늘의 목표 색을 폭발",
            hint = "프리즘 타일은 빈 칸에 놓을 때 원하는 색을 고를 수 있어요.",
            moves = 15,
            goals = { shift, pick ->
                val base = if (pick == 0) TileColor.CORAL else TileColor.MINT
                listOf(
                    Goal(GoalType.COLOR_EXPLOSIONS, 2, shiftColor(base, shift)),
                    Goal(GoalType.TOTAL_EXPLOSIONS, 5),
                )
            },
            tileDefs = listOf(
                Triple(HexCoord(-1, 0), TileColor.CORAL, 8),
                Triple(HexCoord(0, -1), TileColor.CORAL, 8),
                Triple(HexCoord(0, 0), TileColor.MINT, 8),
                Triple(HexCoord(1, 0), TileColor.MINT, 8),
                Triple(HexCoord(0, 1), TileColor.BLUE, 5),
                Triple(HexCoord(1, -1), TileColor.GOLD, 6),
            ),
            // 초기 트레이 [목표 색, 다른 색, 프리즘] — 템플릿이 목표 색에 따라 바뀐다.
            trayColors = null,
            prismRate = 0.10,
            refreshStart = 1,
            star2Score = 820,
            star3Score = 860,
        ).let { spec ->
            // 목표 색에 맞춰 초기 트레이를 고르도록 build 를 감싼다.
            object : Template {
                override val title = spec.title
                override val subtitle = spec.subtitle
                override fun build(date: String, variant: Int, colorShift: Int, colorPick: Int): StageConfig {
                    val base = spec.build(date, variant, colorShift, colorPick)
                    val pickColor = shiftColor(if (colorPick == 0) TileColor.CORAL else TileColor.MINT, colorShift)
                    val otherColor = shiftColor(if (colorPick == 0) TileColor.MINT else TileColor.CORAL, colorShift)
                    return base.copy(
                        initialTray = listOf(
                            TrayTile.basic(pickColor),
                            TrayTile.basic(otherColor),
                            TrayTile.prism(),
                        ),
                    )
                }
            }
        },
        TemplateSpec(
            title = "온실지기의 도구",
            subtitle = "가위·새로고침·태양꽃을 모두 활용",
            hint = "가위로 막힌 스택을 정리하고, 새로고침으로 새 타일을 불러와 2연쇄를 노려요!",
            moves = 8,
            goals = { _, _ ->
                listOf(Goal(GoalType.TOTAL_EXPLOSIONS, 7), Goal(GoalType.CHAIN_BURSTS, 2))
            },
            tileDefs = listOf(
                Triple(HexCoord(-1, 0), TileColor.CORAL, 9),
                Triple(HexCoord(0, 0), TileColor.CORAL, 9),
                Triple(HexCoord(1, 0), TileColor.CORAL, 9),
                Triple(HexCoord(-1, 1), TileColor.MINT, 9),
                Triple(HexCoord(0, 1), TileColor.MINT, 8),
                Triple(HexCoord(1, 1), TileColor.MINT, 9),
                Triple(HexCoord(0, -1), TileColor.BLUE, 7),
                Triple(HexCoord(1, -1), TileColor.GOLD, 6),
                Triple(HexCoord(2, -1), TileColor.GOLD, 1),
            ),
            trayColors = listOf(TileColor.CORAL, TileColor.MINT, TileColor.BLUE),
            prismRate = 0.06,
            sunflowerEnabled = true,
            sunflowerStart = 1,
            scissorStart = 1,
            refreshStart = 1,
            star2Score = 1620,
            star3Score = 1660,
        ),
    )

    /** 템플릿 수(문서·테스트용). */
    val templateCount: Int get() = TEMPLATES.size
}
