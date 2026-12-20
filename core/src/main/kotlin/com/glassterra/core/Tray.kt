package com.glassterra.core

/**
 * 화면 하단의 3칸 타일 트레이 (v2.6 §4).
 *
 * 플레이어는 세 칸 중 아무 순서로나 골라 쓸 수 있고, 한 칸을 쓰면 그 칸이 즉시 새 타일로
 * 채워진다. 바깥에는 읽기 API만 공개하고 채우기는 엔진만 할 수 있다.
 *
 * Phase 2부터 슬롯에는 기본 타일([TrayTile.kind] = BASIC) 또는 프리즘 타일(PRISM)이 들어간다.
 * [get]/[colors] 는 예전처럼 기본 타일의 색만 돌려주고(프리즘·빈 칸은 null), 타일 전체는 [tile]/[tiles] 로 읽는다.
 */
class Tray(initial: List<TrayTile?>) {
    private val slots: Array<TrayTile?> = Array(Rules.TRAY_SIZE) { i -> initial.getOrNull(i) }

    init {
        require(initial.size == Rules.TRAY_SIZE) { "트레이는 3칸이어야 합니다." }
    }

    /** 슬롯의 기본 타일 색. 프리즘·빈 슬롯이면 null. */
    operator fun get(slot: Int): TileColor? = slots[slot]?.color

    /** 슬롯의 타일 전체(프리즘 포함). 빈 슬롯이면 null. */
    fun tile(slot: Int): TrayTile? = slots[slot]

    /** 세 슬롯의 타일 전체(빈 슬롯은 null). */
    fun tiles(): List<TrayTile?> = slots.toList()

    val size: Int get() = Rules.TRAY_SIZE

    /** 세 칸의 현재 색 (프리즘·빈 슬롯이면 null). */
    fun colors(): List<TileColor?> = slots.map { it?.color }

    /** 이 타일을 지금 놓을 칸이 하나라도 있는가. 프리즘은 보드의 아무 칸(빈 칸 포함)에나 놓을 수 있다. */
    fun isPlayable(board: Board, slot: Int): Boolean {
        val t = slots[slot] ?: return false
        return if (t.isPrism) board.contains(Board.COORDS[0]) else board.canPlace(t.color!!)
    }

    /** 지금 보드에서 하나도 놓을 수 없는 타일 칸 번호들. */
    fun blockedSlots(board: Board): List<Int> =
        (0 until Rules.TRAY_SIZE).filter { slot -> slots[slot] != null && !isPlayable(board, slot) }

    /** 세 타일 모두 놓을 수 없는가. */
    fun allBlocked(board: Board): Boolean =
        (0 until Rules.TRAY_SIZE).all { slot -> slots[slot] == null || !isPlayable(board, slot) }

    internal fun consume(slot: Int): TrayTile {
        val tile = slots[slot] ?: error("빈 트레이 슬롯입니다: $slot")
        slots[slot] = null
        return tile
    }

    internal fun refill(slot: Int, tile: TrayTile) {
        require(slots[slot] == null) { "사용한 슬롯만 보충할 수 있습니다: $slot" }
        slots[slot] = tile
    }

    internal fun refill(slot: Int, color: TileColor) = refill(slot, TrayTile.basic(color))

    /**
     * 트레이 새로고침(부스터, v2.7 §3.2): 3칸을 모두 [tiles] 로 교체한다.
     * 교체 전 타일은 반환되지 않는다.
     */
    internal fun replaceAll(tiles: List<TrayTile>) {
        require(tiles.size == Rules.TRAY_SIZE) { "트레이는 3칸이어야 합니다." }
        for (i in 0 until Rules.TRAY_SIZE) slots[i] = tiles[i]
    }
}
