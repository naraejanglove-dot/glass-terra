package com.glassterra.core

/**
 * GLASS TERRA 기본 타일 4색 (v2.6 §3).
 *
 * 색만으로 구분하지 않도록 보조 시각 정보(모양·패턴)를 함께 쓰도록 권장한다(v2.6 §3, v2.8 §5.3).
 * [code] 는 stages.json 의 색 표기, [labelKo] 는 UI 표기용이다.
 */
enum class TileColor(val code: String, val labelKo: String, val patternHint: String) {
    CORAL("coral", "산호", "원"),
    MINT("mint", "민트", "마름모"),
    BLUE("blue", "블루", "물결"),
    GOLD("gold", "골드", "별"),
    ;

    companion object {
        fun fromCode(code: String): TileColor =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
                ?: throw IllegalArgumentException("알 수 없는 타일 색: $code")

        /** v2.6 §3 의 기본 4색 순서. */
        val BASIC: List<TileColor> = entries.toList()
    }
}
