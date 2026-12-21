package com.glassterra.core

/**
 * `stages.json` 을 읽어 스테이지 1~30 설정을 검증·제공한다.
 *
 * 1~10 은 규칙 v1(기본 규칙만), 11~15 는 Phase 2(v2.7 프리즘·태양꽃·봉인된 유리),
 * 16~20 은 Phase 3(부스터 가위·새로고침 + 특수 타일 종합), 21~30 은 Phase 4(겨울 온실·종합) 스테이지다.
 */
object StageCatalog {

    const val RESOURCE_PATH = "/stages.json"

    /** 이 빌드의 스테이지 수 (1~30). */
    const val STAGE_COUNT = 30

    /** 클래스패스의 stages.json 을 읽는다. */
    fun loadDefault(): List<StageConfig> {
        val stream = StageCatalog::class.java.getResourceAsStream(RESOURCE_PATH)
            ?: error("리소스 $RESOURCE_PATH 를 찾지 못했습니다.")
        val text = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        return parse(text)
    }

    /** stages.json 텍스트를 파싱하고 규칙 v1 + Phase 2 제약을 검증한다. */
    fun parse(jsonText: String): List<StageConfig> {
        val root = MiniJson.parse(jsonText).asJsonObject()
        val stages = root["stages"].asJsonArray().map { parseStage(it.asJsonObject()) }
        validate(stages)
        return stages
    }

    private fun parseStage(obj: Map<String, Any?>): StageConfig {
        val stage = obj["stage"].asJsonInt()
        val tiles = (obj["initialTiles"] ?: emptyList<Any?>()).asJsonArray().map { t ->
            val o = t.asJsonObject()
            InitialTile(
                q = o["q"].asJsonInt(),
                r = o["r"].asJsonInt(),
                color = TileColor.fromCode(o["color"].asJsonString()),
                count = o["count"].asJsonInt(),
            )
        }
        val tray = obj["initialTray"]?.let { arr ->
            arr.asJsonArray().map { TrayTile.fromCode(it.asJsonString()) }
        }
        val goals = obj["goals"].asJsonArray().map { g ->
            val o = g.asJsonObject()
            val type = GoalType.valueOf(o["type"].asJsonString())
            val color = o["color"]?.let { TileColor.fromCode(it.asJsonString()) }
            Goal(type = type, target = o["target"].asJsonInt(), color = color)
        }
        val sealed = (obj["sealed"] ?: emptyList<Any?>()).asJsonArray().map { s ->
            val o = s.asJsonObject()
            SealedCell(
                q = o["q"].asJsonInt(),
                r = o["r"].asJsonInt(),
                hp = o["hp"]?.asJsonInt() ?: Rules.SEAL_HP,
            )
        }
        return StageConfig(
            stage = stage,
            title = obj["title"].asJsonString(),
            subtitle = obj["subtitle"]?.asJsonString() ?: "",
            hint = obj["hint"]?.asJsonString() ?: "",
            moves = obj["moves"].asJsonInt(),
            initialTiles = tiles,
            initialTray = tray,
            goals = goals,
            star2Score = obj["star2Score"].asJsonInt(),
            star3Score = obj["star3Score"].asJsonInt(),
            dropletsClear = obj["dropletsClear"]?.asJsonInt() ?: Rules.DROPLETS_ON_CLEAR,
            seedFirstClear = obj["seedFirstClear"]?.asJsonInt() ?: 0,
            prismRate = obj["prismRate"]?.asJsonDouble() ?: 0.0,
            sunflowerEnabled = obj["sunflowerEnabled"]?.asJsonBoolean() ?: false,
            sunflowerStart = obj["sunflowerStart"]?.asJsonInt() ?: 0,
            sealed = sealed,
            scissorStart = obj["scissorStart"]?.asJsonInt() ?: 0,
            refreshStart = obj["refreshStart"]?.asJsonInt() ?: 0,
            scissorReward = obj["scissorReward"]?.asJsonInt() ?: 0,
            refreshReward = obj["refreshReward"]?.asJsonInt() ?: 0,
            droughtGuardColors = (obj["droughtGuardColors"] ?: emptyList<Any?>()).asJsonArray().map { c ->
                TileColor.fromCode(c.asJsonString())
            },
            droughtGuardMaxGap = obj["droughtGuardMaxGap"]?.asJsonInt() ?: 0,
        )
    }

    /** 스테이지 1~30 연속, 보드 크기·프리필 유효성, 목표 유효성, Phase 2·3·4 기믹 유효성. */
    fun validate(stages: List<StageConfig>) {
        require(stages.size == STAGE_COUNT) { "스테이지는 정확히 ${STAGE_COUNT}개여야 합니다 (현재 ${stages.size}개)." }
        require(stages.map { it.stage } == (1..STAGE_COUNT).toList()) {
            "스테이지 번호는 1~${STAGE_COUNT} 연속이어야 합니다."
        }
        for (s in stages) {
            require(s.initialTiles.size <= Rules.BOARD_SIZE) { "스테이지 ${s.stage}: initialTiles 가 보드보다 많습니다." }
            // Board.of 가 좌표·수량·봉인 칸을 검증한다.
            s.createBoard()
            require(s.sunflowerStart == 0 || s.sunflowerEnabled) {
                "스테이지 ${s.stage}: sunflowerStart 가 있는데 sunflowerEnabled 가 꺼져 있습니다."
            }
            require(s.sealed.isEmpty() || s.sealed.size <= Rules.BOARD_SIZE) {
                "스테이지 ${s.stage}: sealed 칸이 너무 많습니다."
            }
            for (g in s.goals) {
                if (g.type == GoalType.COLOR_EXPLOSIONS) {
                    requireNotNull(g.color) { "스테이지 ${s.stage}: 색 목표에 color 가 없습니다." }
                }
                if (g.type == GoalType.TOTAL_EXPLOSIONS && g.target > s.moves) {
                    require(false) { "스테이지 ${s.stage}: 총 폭발 목표(${g.target})가 이동 수(${s.moves})보다 큽니다." }
                }
                if (g.type == GoalType.COLOR_EXPLOSIONS) {
                    require(g.target <= s.moves) { "스테이지 ${s.stage}: 색 폭발 목표가 이동 수보다 큽니다." }
                }
                if (g.type == GoalType.CHAIN_BURSTS) {
                    require(g.target <= s.moves) { "스테이지 ${s.stage}: 연쇄 목표가 이동 수보다 큽니다." }
                }
                if (g.type == GoalType.MAX_CHAIN) {
                    require(g.target in 2..s.moves) { "스테이지 ${s.stage}: 최대 연쇄 목표는 2 이상이어야 합니다." }
                }
                if (g.type == GoalType.SEAL_BREAKS) {
                    require(s.sealed.isNotEmpty()) { "스테이지 ${s.stage}: 봉인 해제 목표가 있는데 봉인 칸이 없습니다." }
                    require(g.target <= s.sealed.size) {
                        "스테이지 ${s.stage}: 봉인 해제 목표(${g.target})가 봉인 칸 수(${s.sealed.size})보다 큽니다."
                    }
                }
            }
        }
    }

    /** 스테이지 설정을 다시 stages.json 형식의 문자열로 쓴다(시뮬레이터·문서용). */
    fun toJson(stages: List<StageConfig>, version: String = "2.0"): String = buildString {
        append("{\n  \"version\": \"").append(version).append("\",\n  \"stages\": [\n")
        stages.forEachIndexed { i, s ->
            append("    {\n")
            append("      \"stage\": ").append(s.stage).append(",\n")
            append("      \"title\": \"").append(s.title).append("\",\n")
            append("      \"subtitle\": \"").append(s.subtitle).append("\",\n")
            append("      \"hint\": \"").append(s.hint).append("\",\n")
            append("      \"moves\": ").append(s.moves).append(",\n")
            if (s.initialTray != null) {
                append("      \"initialTray\": [").append(s.initialTray.joinToString(", ") { "\"${it.code}\"" }).append("],\n")
            }
            append("      \"initialTiles\": [")
            if (s.initialTiles.isNotEmpty()) {
                append("\n")
                s.initialTiles.forEachIndexed { j, t ->
                    append("        {\"q\": ").append(t.q).append(", \"r\": ").append(t.r)
                        .append(", \"color\": \"").append(t.color.code).append("\", \"count\": ").append(t.count).append("}")
                    if (j < s.initialTiles.lastIndex) append(",")
                    append("\n")
                }
                append("      ")
            }
            append("],\n")
            if (s.goals.isNotEmpty()) {
                append("      \"goals\": [").append(s.goals.joinToString(", ") { it.toJson() }).append("],\n")
            }
            append("      \"star2Score\": ").append(s.star2Score).append(",\n")
            append("      \"star3Score\": ").append(s.star3Score).append(",\n")
            if (s.prismRate > 0.0) append("      \"prismRate\": ").append(s.prismRate).append(",\n")
            if (s.sunflowerEnabled) append("      \"sunflowerEnabled\": true,\n")
            if (s.sunflowerStart > 0) append("      \"sunflowerStart\": ").append(s.sunflowerStart).append(",\n")
            if (s.sealed.isNotEmpty()) {
                append("      \"sealed\": [")
                append(s.sealed.joinToString(", ") { "{\"q\": ${it.q}, \"r\": ${it.r}, \"hp\": ${it.hp}}" })
                append("],\n")
            }
            if (s.scissorStart > 0) append("      \"scissorStart\": ").append(s.scissorStart).append(",\n")
            if (s.refreshStart > 0) append("      \"refreshStart\": ").append(s.refreshStart).append(",\n")
            if (s.scissorReward > 0) append("      \"scissorReward\": ").append(s.scissorReward).append(",\n")
            if (s.refreshReward > 0) append("      \"refreshReward\": ").append(s.refreshReward).append(",\n")
            if (s.droughtGuardMaxGap > 0) {
                append("      \"droughtGuardColors\": [")
                append(s.droughtGuardColors.joinToString(", ") { "\"${it.code}\"" })
                append("],\n")
                append("      \"droughtGuardMaxGap\": ").append(s.droughtGuardMaxGap).append(",\n")
            }
            append("      \"dropletsClear\": ").append(s.dropletsClear).append(",\n")
            append("      \"seedFirstClear\": ").append(s.seedFirstClear).append("\n")
            append("    }")
            if (i < stages.lastIndex) append(",")
            append("\n")
        }
        append("  ]\n}\n")
    }
}
