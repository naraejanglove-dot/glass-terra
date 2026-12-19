package com.glassterra.core

/** 한 칸의 타일 스택: 색과 누적 수량. */
data class TileStack(val color: TileColor, val count: Int)

/** 보드 칸 하나를 직렬화·표시용으로 읽을 때 쓰는 값. */
data class BoardCell(val coord: HexCoord, val stack: TileStack?)

/**
 * 30칸 육각 보드 (규칙 v1).
 *
 * 각 칸은 독립된 타일 스택이며 한 칸에는 한 색만 존재한다(v2.6 §2, §9).
 * 빈 칸에는 어떤 색이든 놓을 수 있고, 이미 타일이 있는 칸에는 같은 색만 놓을 수 있다.
 *
 * 인스턴스는 엔진이 소유하며, 바깥에는 읽기 API만 공개한다.
 * 복사본이 필요하면 [copy] 를 쓴다.
 */
class Board private constructor(
    private val colors: ByteArray, // -1 = 빈 칸, 그 외 = TileColor.ordinal
    private val counts: IntArray,
    private val sealHp: IntArray, // 0 = 봉인 없음, 1 이상 = 봉인된 유리 내구도
) {

    /** 보드 안의 칸인가. */
    fun contains(coord: HexCoord): Boolean = coord in INDEX

    /** 칸의 스택. 빈 칸이면 null. */
    operator fun get(coord: HexCoord): TileStack? {
        val idx = indexOf(coord)
        val c = colors[idx].toInt()
        return if (c < 0) null else TileStack(TileColor.entries[c], counts[idx])
    }

    /** 칸의 수량(빈 칸이면 0). */
    fun countAt(coord: HexCoord): Int {
        val idx = indexOf(coord)
        return if (colors[idx].toInt() < 0) 0 else counts[idx]
    }

    /** 칸의 색(빈 칸이면 null). */
    fun colorAt(coord: HexCoord): TileColor? {
        val c = colors[indexOf(coord)].toInt()
        return if (c < 0) null else TileColor.entries[c]
    }

    fun isEmpty(coord: HexCoord): Boolean = colors[indexOf(coord)].toInt() < 0

    /** 빈 칸 수. */
    fun emptyCount(): Int {
        var n = 0
        for (i in 0 until SIZE) if (colors[i].toInt() < 0) n++
        return n
    }

    /** 보드가 가득 찼는가 (빈 칸 없음). */
    fun isFull(): Boolean = emptyCount() == 0

    /** 보드에 지금 나타나 있는 색들. */
    fun presentColors(): Set<TileColor> {
        val set = LinkedHashSet<TileColor>()
        for (i in 0 until SIZE) {
            val c = colors[i].toInt()
            if (c >= 0) set += TileColor.entries[c]
        }
        return set
    }

    /** 색별 보드 위 타일 총수량 (목표·시뮬레이션 평가용). */
    fun totalCountByColor(): Map<TileColor, Int> {
        val map = LinkedHashMap<TileColor, Int>()
        for (i in 0 until SIZE) {
            val c = colors[i].toInt()
            if (c >= 0) {
                val color = TileColor.entries[c]
                map[color] = (map[color] ?: 0) + counts[i]
            }
        }
        return map
    }

    /** [color] 타일을 놓을 수 있는 칸: 빈 칸 전부 + 같은 색 스택 칸. 행 우선 순서. */
    fun placeableCells(color: TileColor): List<HexCoord> {
        val out = ArrayList<HexCoord>()
        val ord = color.ordinal
        for (i in 0 until SIZE) {
            val c = colors[i].toInt()
            if (c < 0 || c == ord) out += COORDS[i]
        }
        return out
    }

    /** [color] 타일을 놓을 칸이 하나라도 있는가. */
    fun canPlace(color: TileColor): Boolean {
        val ord = color.ordinal
        for (i in 0 until SIZE) {
            val c = colors[i].toInt()
            if (c < 0 || c == ord) return true
        }
        return false
    }

    /** 모든 칸을 행 우선 순서로 읽는다. */
    fun cells(): List<BoardCell> = COORDS.mapIndexed { i, coord ->
        val c = colors[i].toInt()
        BoardCell(coord, if (c < 0) null else TileStack(TileColor.entries[c], counts[i]))
    }

    /** 지금 보드의 깊은 복사본. */
    fun copy(): Board = Board(colors.copyOf(), counts.copyOf(), sealHp.copyOf())

    /** [other] 의 내용을 이 보드로 복사한다(시뮬레이터 평가용 임시 보드 재사용). */
    internal fun copyFrom(other: Board) {
        System.arraycopy(other.colors, 0, colors, 0, SIZE)
        System.arraycopy(other.counts, 0, counts, 0, SIZE)
        System.arraycopy(other.sealHp, 0, sealHp, 0, SIZE)
    }

    // ---- 봉인된 유리(장애물, v2.7 §4.1) ----

    /** [coord] 칸의 봉인 내구도(봉인 없음 = 0). */
    fun sealHpAt(coord: HexCoord): Int = sealAt(indexOf(coord))

    /** 인덱스 [idx] 칸의 봉인 내구도(봉인 없음 = 0). */
    fun sealAt(idx: Int): Int = sealHp[idx]

    /** [coord] 칸이 아직 봉인되어 있는가. */
    fun isSealed(coord: HexCoord): Boolean = sealHpAt(coord) > 0

    /** 지금 보드에 남은 봉인 칸 목록(행 우선 순서, (좌표, 내구도)). */
    fun sealedCells(): List<Pair<HexCoord, Int>> =
        COORDS.indices.filter { sealHp[it] > 0 }.map { COORDS[it] to sealHp[it] }

    /** 아직 깨지지 않은 봉인 칸 수. */
    fun sealedCount(): Int = sealHp.count { it > 0 }

    /**
     * 폭발로 봉인 내구도를 1 줄인다. 봉인이 없으면 0, 줄인 뒤 내구도를 돌려준다(0이면 해제).
     * 내부 전용 — [BurstResolver] 만 호출한다.
     */
    internal fun damageSeal(idx: Int, amount: Int = Rules.SEAL_DAMAGE_PER_EXPLOSION): Int {
        val hp = sealHp[idx]
        if (hp <= 0) return 0
        val next = (hp - amount).coerceAtLeast(0)
        sealHp[idx] = next
        return next
    }

    /**
     * [coord] 에 [color] 타일을 [amount]개 더한 새 보드.
     * 배치할 수 없는 칸(다른 색 스택)이거나 보드 밖 좌표면 null.
     * 폭발 처리는 하지 않는다 — 폭발은 [BurstResolver] 가 맡는다.
     */
    fun withTile(coord: HexCoord, color: TileColor, amount: Int = 1): Board? {
        if (amount <= 0 || coord !in INDEX) return null
        val idx = INDEX.getValue(coord)
        val c = colors[idx].toInt()
        if (c >= 0 && c != color.ordinal) return null
        val next = copy()
        next.colors[idx] = color.ordinal.toByte()
        next.counts[idx] += amount
        return next
    }

    // ---- 내부 변이 (엔진·파문 처리 전용) ----
    internal fun indexOf(coord: HexCoord): Int =
        INDEX[coord] ?: throw IllegalArgumentException("보드 밖 좌표입니다: $coord")

    internal fun colorOrdinalAt(idx: Int): Int = colors[idx].toInt()

    internal fun countAt(idx: Int): Int = counts[idx]

    internal fun addCount(idx: Int, amount: Int) {
        counts[idx] += amount
    }

    internal fun setCell(idx: Int, color: TileColor?, count: Int) {
        if (color == null || count <= 0) {
            colors[idx] = -1
            counts[idx] = 0
        } else {
            colors[idx] = color.ordinal.toByte()
            counts[idx] = count
        }
    }

    /** 사람이 읽는 ASCII 배치(테스트·디버그용). 빈 칸은 `.`, 스택은 색 머리글자+수량. */
    fun toAscii(): String {
        val sb = StringBuilder()
        for (r in -3..3) {
            val coords = COORDS.filter { it.r == r }
            sb.append(" ".repeat((r + 3) * 2 + 1))
            sb.append(coords.joinToString(" ") { c ->
                val s = this[c]
                if (s == null) ".." else "${s.color.name.first()}${s.count.toString().padStart(2)}"
            })
            sb.append('\n')
        }
        return sb.toString().trimEnd('\n')
    }

    companion object {
        /** 30칸 전체 좌표(행 우선: r 오름차순, q 오름차순). */
        val COORDS: List<HexCoord> = buildList {
            for (r in -3..3) {
                val qMin = maxOf(-3, -3 - r)
                val qMax = 2 - maxOf(0, r)
                for (q in qMin..qMax) add(HexCoord(q, r))
            }
        }

        const val SIZE = 30

        /** 좌표 → 인덱스. */
        val INDEX: Map<HexCoord, Int> = COORDS.withIndex().associate { (i, c) -> c to i }

        /** 인덱스별 육각 인접 6방향 칸 인덱스(행 우선 오름차순). */
        internal val NEIGHBOR_INDICES: Array<IntArray> = Array(SIZE) { i ->
            val c = COORDS[i]
            HEX_DIRECTIONS.mapNotNull { (dq, dr) -> INDEX[HexCoord(c.q + dq, c.r + dr)] }
                .sorted()
                .toIntArray()
        }

        private val ROW_MAJOR: Comparator<HexCoord> = HexCoord.ROW_MAJOR_ORDER

        /** 빈 보드. */
        fun empty(): Board = Board(ByteArray(SIZE) { -1 }, IntArray(SIZE), IntArray(SIZE))

        /**
         * 초기 타일 프리필로 보드를 만든다. 좌표 중복·보드 밖·수량 10 이상은 거부한다.
         * [sealed] 는 봉인된 유리(장애물) 칸과 내구도다. 봉인 칸에도 초기 타일을 놓을 수 있다.
         */
        fun of(
            tiles: List<InitialTile>,
            sealed: List<Pair<HexCoord, Int>> = emptyList(),
        ): Board {
            val board = empty()
            for (t in tiles) {
                require(t.coord in INDEX) { "initialTiles 좌표가 보드 밖입니다: ${t.coord}" }
                require(t.count in 1 until Rules.EXPLOSION_THRESHOLD) {
                    "초기 타일 수량은 1~9여야 합니다: ${t.coord} ${t.color} x${t.count}"
                }
                val idx = INDEX.getValue(t.coord)
                require(board.colors[idx].toInt() < 0) { "initialTiles 좌표가 중복입니다: ${t.coord}" }
                board.setCell(idx, t.color, t.count)
            }
            for ((coord, hp) in sealed) {
                require(coord in INDEX) { "sealed 좌표가 보드 밖입니다: $coord" }
                require(hp in 1..9) { "sealed 내구도는 1~9여야 합니다: $coord hp=$hp" }
                val idx = INDEX.getValue(coord)
                require(board.sealHp[idx] == 0) { "sealed 좌표가 중복입니다: $coord" }
                board.sealHp[idx] = hp
            }
            return board
        }

        /** [coord] 의 육각 인접(보드 안) 칸들. */
        fun neighbors(coord: HexCoord): List<HexCoord> {
            val idx = INDEX[coord] ?: return emptyList()
            return NEIGHBOR_INDICES[idx].map { COORDS[it] }
        }
    }
}
