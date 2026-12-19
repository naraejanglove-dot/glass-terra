package com.glassterra.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.glassterra.app.R

/** v2.9 합성 사운드 목록. 파일은 `tools/generate_sfx.py` 가 만든 `res/raw` 의 ogg 들이다. */
enum class Sfx(val resId: Int) {
    SELECT(R.raw.sfx_select),
    PLACE(R.raw.sfx_place),
    RIPPLE(R.raw.sfx_ripple),
    EXPLODE(R.raw.sfx_explode),
    CHAIN1(R.raw.sfx_chain1),
    CHAIN2(R.raw.sfx_chain2),
    CHAIN3(R.raw.sfx_chain3),
    CHAIN4(R.raw.sfx_chain4),
    CLEAR(R.raw.sfx_clear),
    FAIL(R.raw.sfx_fail),
    ERROR(R.raw.sfx_error),
    STAR(R.raw.sfx_star),
}

/**
 * SoundPool 기반 지연 없는 SFX 재생기.
 *
 * - 앱 시작 시 모든 사운드를 미리 디코드해 두고, 재생은 `play()` 한 번으로 즉시 나간다.
 * - [enabled] 가 false 면 아무것도 재생하지 않는다(상단 SFX 토글).
 */
class SfxPlayer(context: Context) {

    private val pool: SoundPool
    private val loaded = HashMap<Sfx, Int>()
    private val pending = HashMap<Int, Sfx>()

    @Volatile
    var enabled: Boolean = true

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        pool = SoundPool.Builder()
            .setMaxStreams(12)
            .setAudioAttributes(attrs)
            .build()
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                synchronized(loaded) {
                    pending.remove(sampleId)?.let { sfx -> loaded[sfx] = sampleId }
                }
            }
        }
        val appContext = context.applicationContext
        for (sfx in Sfx.entries) {
            val id = pool.load(appContext, sfx.resId, 1)
            if (id != 0) pending[id] = sfx
        }
    }

    fun play(sfx: Sfx, volume: Float = 1f, rate: Float = 1f) {
        if (!enabled) return
        val id = synchronized(loaded) { loaded[sfx] } ?: return
        pool.play(id, volume.coerceIn(0f, 1f), volume.coerceIn(0f, 1f), 1, 0, rate.coerceIn(0.5f, 2f))
    }

    fun release() {
        pool.release()
    }
}
