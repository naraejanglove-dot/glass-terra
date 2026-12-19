package com.glassterra.core

/**
 * 화면 하단의 3칸 타일 트레이 (v2.6 §4).
 *
 * 플레이어는 세 칸 중 아무 순서로나 골라 쓸 수 있고, 한 칸을 쓰면 그 칸이 즉시 새 타일로
 * 채워진다. 바깥에는 읽기 API만 공개하고 채우기는 엔진만 할 수 있다.
 */
class Tray(initial: List<TileColor?>) {
    private val slots: Array<TileColor?> = Array(Rules.TRAY_SIZE) { i -> initial.getOrNull(i) }

    init {
        require(initial.size == Rules.TRAY_SIZE) { "트레이는 3칸이어야 합니다." }
    }

    operator fun get(slot: Int): TileColor? = slots[slot]

    val size: Int get() = Rules.TRAY_SIZE

    /** 세 칸의 현재 색 (빈 슬롯이면 null). */
    fun colors(): List<TileColor?> = slots.toList()

    /** 이 타일을 지금 놓을 칸이 하나라도 있는가. */
    fun isPlayable(board: Board, slot: Int): Boolean = slots[slot]?.let { board.canPlace(it) } ?: false

    /** 지금 보드에서 하나도 놓을 수 없는 타일 칸 번호들. */
    fun blockedSlots(board: Board): List<Int> =
        (0 until Rules.TRAY_SIZE).filter { slot -> slots[slot] != null && !board.canPlace(slots[slot]!!) }

    /** 세 타일 모두 놓을 수 없는가. */
    fun allBlocked(board: Board): Boolean =
        (0 until Rules.TRAY_SIZE).all { slot -> slots[slot] == null || !board.canPlace(slots[slot]!!) }

    internal fun consume(slot: Int): TileColor {
        val tile = slots[slot] ?: error("빈 트레이 슬롯입니다: $slot")
        slots[slot] = null
        return tile
    }

    internal fun refill(slot: Int, color: TileColor) {
        require(slots[slot] == null) { "사용한 슬롯만 보충할 수 있습니다: $slot" }
        slots[slot] = color
    }
}
