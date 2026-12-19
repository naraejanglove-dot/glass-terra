package com.glassterra.core

/**
 * 트레이 한 칸에 들어 있는 타일의 종류 (Phase 2: v2.7 특수 타일).
 *
 * - [BASIC] 기본 4색 타일. [TrayTile.color] 가 있다.
 * - [PRISM] 프리즘 타일(v2.7 §2.1). 색이 없고, 놓는 순간 원하는 색(빈 칸) 또는 스택의 색(기존 스택)으로
 *   정해져 일반 타일과 똑같이 수량 +1 로 취급된다. 프리즘 자체의 폭발·추가 피해는 없다.
 *
 * 태양꽃은 트레이 타일이 아니라 연쇄 에너지로 얻는 능력([GameEngine.useSunflower])이고,
 * 봉인된 유리는 칸 속성([Board.sealHpAt])이다.
 */
enum class TileKind(val code: String, val labelKo: String) {
    BASIC("basic", "기본"),
    PRISM("prism", "프리즘"),
}

/** 트레이 타일 한 개: 종류 + (기본 타일이면) 색. */
data class TrayTile(val kind: TileKind, val color: TileColor?) {
    init {
        if (kind == TileKind.BASIC) {
            requireNotNull(color) { "기본 타일에는 색이 있어야 합니다." }
        } else {
            require(color == null) { "특수 타일에는 색이 없어야 합니다: $kind" }
        }
    }

    val isPrism: Boolean get() = kind == TileKind.PRISM

    /** stages.json 표기: 색 코드(기본) 또는 "prism". */
    val code: String get() = color?.code ?: kind.code

    companion object {
        fun basic(color: TileColor): TrayTile = TrayTile(TileKind.BASIC, color)

        fun prism(): TrayTile = TrayTile(TileKind.PRISM, null)

        fun fromCode(code: String): TrayTile = when (code.lowercase()) {
            TileKind.PRISM.code -> prism()
            else -> basic(TileColor.fromCode(code))
        }
    }
}
