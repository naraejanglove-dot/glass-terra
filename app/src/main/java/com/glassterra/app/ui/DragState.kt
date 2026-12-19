package com.glassterra.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.glassterra.core.TrayTile

/**
 * 트레이 → 보드 드래그 앤 드롭 상태.
 *
 * 좌표는 모두 GameScreen 루트 Box 기준 픽셀이다. [ghostX]/[ghostY] 는 손가락에서 위로 살짝 띄운
 * 타일 미리보기 위치(손가락에 가려지지 않게), [hoverIndex] 는 그 미리보기가 가리키는 보드 칸이다.
 */
class DragState {
    var slot by mutableIntStateOf(-1)
        private set
    var tile by mutableStateOf<TrayTile?>(null)
        private set
    var fingerX by mutableFloatStateOf(0f)
        private set
    var fingerY by mutableFloatStateOf(0f)
        private set
    var ghostX by mutableFloatStateOf(0f)
        private set
    var ghostY by mutableFloatStateOf(0f)
        private set

    /** 미리보기가 가리키는 칸 index. 보드 밖이면 -1. */
    var hoverIndex by mutableIntStateOf(-1)
        private set
    var hoverValid by mutableStateOf(false)
        private set

    val active: Boolean get() = slot >= 0

    fun begin(slot: Int, tile: TrayTile, fingerX: Float, fingerY: Float, ghostX: Float, ghostY: Float) {
        this.slot = slot
        this.tile = tile
        this.fingerX = fingerX
        this.fingerY = fingerY
        this.ghostX = ghostX
        this.ghostY = ghostY
        this.hoverIndex = -1
        this.hoverValid = false
    }

    fun move(fingerX: Float, fingerY: Float, ghostX: Float, ghostY: Float) {
        this.fingerX = fingerX
        this.fingerY = fingerY
        this.ghostX = ghostX
        this.ghostY = ghostY
    }

    fun setHover(index: Int, valid: Boolean) {
        hoverIndex = index
        hoverValid = valid
    }

    fun end() {
        slot = -1
        tile = null
        hoverIndex = -1
        hoverValid = false
    }
}
