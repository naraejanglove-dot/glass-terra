package com.glassterra.core

/**
 * GLASS TERRA 육각 보드의 axial 좌표계(q, r).
 *
 * - q: 같은 행 안에서 오른쪽으로 +1 (열 방향)
 * - r: 행 번호, 위(-3)에서 아래(+3)로 +1
 * - 화면 픽셀 환산은 [toPixel] 참고: x = q + r/2, y = r * √3/2 (칸 한 변이 1일 때).
 *
 * 보드는 30칸이며 행별 칸 수는 3 / 4 / 5 / 6 / 5 / 4 / 3 이다([Board.COORDS]).
 */
data class HexCoord(val q: Int, val r: Int) {

    /** 이웃 방향 6가지 (axial). */
    fun neighborCoords(): List<HexCoord> = listOf(
        HexCoord(q + 1, r),         // 동
        HexCoord(q + 1, r - 1),     // 북동
        HexCoord(q, r - 1),         // 북서
        HexCoord(q - 1, r),         // 서
        HexCoord(q - 1, r + 1),     // 남서
        HexCoord(q, r + 1),         // 남동
    )

    /** 보드 안에 있는 육각 인접 6방향 칸만 행 우선 순서로 돌려준다. */
    fun neighbors(): List<HexCoord> =
        neighborCoords().filter { it in Board.INDEX }.sortedWith(ROW_MAJOR_ORDER)

    /** axial → 픽셀(칸 반지름 = 1 기준) 변환. */
    fun toPixel(): Pair<Double, Double> = Pair(q + r / 2.0, r * 0.8660254037844386)

    override fun toString(): String = "($q,$r)"

    companion object {
        val ROW_MAJOR_ORDER: Comparator<HexCoord> = compareBy<HexCoord>({ it.r }, { it.q })
    }
}

/** 보드 안의 육각 인접 6방향(오프셋). Board.neighbors 계산에 쓴다. */
internal val HEX_DIRECTIONS: List<Pair<Int, Int>> = listOf(
    1 to 0,
    1 to -1,
    0 to -1,
    -1 to 0,
    -1 to 1,
    0 to 1,
)
