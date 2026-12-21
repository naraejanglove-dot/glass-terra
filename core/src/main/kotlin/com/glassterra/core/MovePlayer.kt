package com.glassterra.core

/**
 * 시뮬레이터·R1 검증에서 쓰는 플레이어 정책.
 *
 * [HeuristicPlayer] 가 "잘 생각하는 기본 플레이", [RandomPlayer]·[SimplePlayer] 가 "아무렇게나·단순하게 두는 플레이"다.
 * 같은 엔진·같은 시드에서 정책만 바꿔 클리어율·점수를 비교하면 "선택의 중요성"을 측정할 수 있다.
 */
fun interface MovePlayer {
    /** 지금 둘 수 있는 수 중 하나. 둘 수 있는 수가 없으면 null. */
    fun chooseMove(engine: GameEngine): HeuristicPlayer.Choice?
}
