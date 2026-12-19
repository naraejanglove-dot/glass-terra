package com.glassterra.app.audio

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * 짧고 정확한 햅틱 3종(v2.9): 배치(톡) · 폭발(둥) · 연쇄(점점 세지는 파형).
 * 진폭 제어가 없는 기기에서는 기본 진동으로 대체한다.
 */
class Haptics(context: Context) {

    private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        vm.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    private val hasAmplitude: Boolean = runCatching { vibrator.hasAmplitudeControl() }.getOrDefault(false)

    @Volatile
    var enabled: Boolean = true

    private fun amplitude(value: Int): Int =
        if (hasAmplitude) value.coerceIn(1, 255) else VibrationEffect.DEFAULT_AMPLITUDE

    private fun amplitudes(values: IntArray): IntArray =
        if (hasAmplitude) values.map { if (it <= 0) 0 else it.coerceIn(1, 255) }.toIntArray()
        else values.map { if (it <= 0) 0 else VibrationEffect.DEFAULT_AMPLITUDE }.toIntArray()

    /** 배치: 아주 짧은 '톡'. */
    fun place() = oneShot(14L, 110)

    /** 폭발: 묵직한 한 번. 연쇄 2번째부터는 조금 더 강하고 길다. */
    fun explode(order: Int) {
        if (order >= 2) oneShot(30L, 205) else oneShot(22L, 165)
    }

    /** 연쇄: 두세 박자로 점점 세지는 파형(2연쇄=2단, 3연쇄=3단 …). */
    fun chain(stage: Int) {
        val peak = when (stage.coerceIn(1, 4)) {
            1 -> 140
            2 -> 175
            3 -> 205
            else -> 240
        }
        val timings = longArrayOf(0L, 14L, 26L, 14L, 26L, 20L, 26L, 24L)
        val amps = intArrayOf(0, peak * 2 / 3, 0, peak * 4 / 5, 0, peak, 0, peak)
        vibrate(VibrationEffect.createWaveform(timings, amplitudes(amps), -1))
    }

    /** 불가 칸 터치: 아주 약한 '툭'. */
    fun error() = oneShot(10L, 60)

    /** 클리어: 두 번의 가벼운 상승 박자. */
    fun clear() {
        val timings = longArrayOf(0L, 18L, 44L, 22L, 46L, 40L)
        val amps = intArrayOf(0, 140, 0, 170, 0, 220)
        vibrate(VibrationEffect.createWaveform(timings, amplitudes(amps), -1))
    }

    /** 실패: 낮게 한 번 길게. */
    fun fail() = oneShot(70L, 110)

    private fun oneShot(ms: Long, amp: Int) {
        if (!enabled) return
        vibrate(VibrationEffect.createOneShot(ms, amplitude(amp)))
    }

    private fun vibrate(effect: VibrationEffect) {
        if (!enabled) return
        runCatching { vibrator.vibrate(effect) }
    }
}
