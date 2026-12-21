package com.glassterra.core

import kotlin.random.Random

/**
 * R1 비교군 — **랜덤 플레이**: 지금 합법인 배치(슬롯 × 칸, 프리즘은 빈 칸에서 색까지) 중 하나를 균등 확률로 고른다.
 * 목표·연쇄·공간을 보지 않고 태양꽃·가위·새로고침도 쓰지 않는다. 시드가 같으면 순서가 같다.
 */
class RandomPlayer(seed: Long) : MovePlayer {
    private val rng = Random(seed)

    override fun chooseMove(engine: GameEngine): HeuristicPlayer.Choice? {
        val options = ArrayList<HeuristicPlayer.Choice>(64)
        for (slot in 0 until Rules.TRAY_SIZE) {
            val tile = engine.tray.tile(slot) ?: continue
            if (tile.isPrism) {
                for (coord in Board.COORDS) {
                    val existing = engine.board.colorAt(coord)
                    if (existing != null) {
                        options += HeuristicPlayer.Choice(slot, coord, 0.0, existing, chosenColor = existing, isPrism = true)
                    } else {
                        for (c in TileColor.entries) {
                            options += HeuristicPlayer.Choice(slot, coord, 0.0, c, chosenColor = c, isPrism = true)
                        }
                    }
                }
            } else {
                val color = tile.color!!
                for (coord in engine.board.placeableCells(color)) {
                    options += HeuristicPlayer.Choice(slot, coord, 0.0, color)
                }
            }
        }
        if (options.isEmpty()) return null
        return options[rng.nextInt(options.size)]
    }
}

/**
 * R1 비교군 — **단순 탐욕 플레이**: 한 수 앞도 보지 않고 눈에 보이는 대로만 둔다.
 *
 * - 트레이 3칸을 차례로 보고, 같은 색 스택 중 **가장 많이 쌓인 칸**(동률이면 행 우선 첫 칸)에 놓는다.
 * - 같은 색 스택이 없으면 **첫 빈 칸**에 새 스택을 만든다.
 * - 프리즘은 가장 많이 쌓인 스택 위에만 놓고, 스택이 하나도 없을 때만 첫 빈 칸에 산호로 놓는다.
 * - 태양꽃·가위·새로고침은 쓰지 않는다.
 *
 * 같은 색 스택이 2개 이상일 때 "더 큰 쪽"에만 몰아 넣으므로, 연쇄·봉인·공간 같은
 * 구조적 판단은 전혀 하지 못한다. "생각 없이 둔 플레이"의 기준선이다.
 */
class SimplePlayer : MovePlayer {
    override fun chooseMove(engine: GameEngine): HeuristicPlayer.Choice? {
        var best: HeuristicPlayer.Choice? = null
        var bestRank = -1
        var bestCount = -1
        for (slot in 0 until Rules.TRAY_SIZE) {
            val tile = engine.tray.tile(slot) ?: continue
            if (tile.isPrism) {
                var stackCoord: HexCoord? = null
                var stackColor: TileColor? = null
                var stackCount = -1
                for (coord in Board.COORDS) {
                    val st = engine.board[coord] ?: continue
                    if (st.count > stackCount) {
                        stackCount = st.count
                        stackCoord = coord
                        stackColor = st.color
                    }
                }
                if (stackCoord != null && stackColor != null) {
                    val rank = 2
                    if (rank > bestRank || (rank == bestRank && stackCount > bestCount)) {
                        bestRank = rank
                        bestCount = stackCount
                        best = HeuristicPlayer.Choice(slot, stackCoord, 0.0, stackColor, chosenColor = stackColor, isPrism = true)
                    }
                } else {
                    val empty = Board.COORDS.firstOrNull { engine.board.isEmpty(it) } ?: continue
                    if (bestRank < 1) {
                        bestRank = 1
                        bestCount = 0
                        best = HeuristicPlayer.Choice(slot, empty, 0.0, TileColor.CORAL, chosenColor = TileColor.CORAL, isPrism = true)
                    }
                }
                continue
            }
            val color = tile.color!!
            var stackCoord: HexCoord? = null
            var stackCount = -1
            for (coord in Board.COORDS) {
                if (engine.board.colorAt(coord) != color) continue
                val c = engine.board.countAt(coord)
                if (c > stackCount) {
                    stackCount = c
                    stackCoord = coord
                }
            }
            if (stackCoord != null) {
                val rank = 2
                if (rank > bestRank || (rank == bestRank && stackCount > bestCount)) {
                    bestRank = rank
                    bestCount = stackCount
                    best = HeuristicPlayer.Choice(slot, stackCoord, 0.0, color)
                }
            } else {
                val empty = Board.COORDS.firstOrNull { engine.board.isEmpty(it) } ?: continue
                if (bestRank < 1) {
                    bestRank = 1
                    bestCount = 0
                    best = HeuristicPlayer.Choice(slot, empty, 0.0, color)
                }
            }
        }
        return best
    }
}
