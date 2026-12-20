package com.glassterra.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.glassterra.app.R

/** 사운드 목록(+ Phase 2 특수 타일·온실 소리, Phase 3 부스터 소리, Phase 4 탭 차임·업적·이어하기). 파일은 `tools/render_kit_sfx.py` 가 유리 ASMR 효과음 키트 HTML 의 Web Audio 합성 엔진으로 렌더링한 `res/raw` 의 스테레오 ogg 들이다. */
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
    PRISM(R.raw.sfx_prism),
    SUNFLOWER(R.raw.sfx_sunflower),
    SEAL_CRACK(R.raw.sfx_seal_crack),
    SEAL_BREAK(R.raw.sfx_seal_break),
    DROPLET(R.raw.sfx_droplet),
    GROW(R.raw.sfx_grow),
    BLOOM(R.raw.sfx_bloom),
    SCISSORS(R.raw.sfx_scissors),
    REFRESH(R.raw.sfx_refresh),
    CHIME(R.raw.sfx_chime),
    ACHIEVE(R.raw.sfx_achieve),
    REVIVE(R.raw.sfx_revive),
}

/**
 * SoundPool 기반 지연 없는 SFX 재생기.
 *
 * - 앱 시작 시 모든 사운드를 미리 디코드해 두고, 재생은 `play()` 한 번으로 즉시 나간다.
 * - [enabled] 가 false 면 아무것도 재생하지 않는다(상단 SFX 토글).
 * - 같은 효과음이 연달아 겹쳐도 지나치게 크지 않도록 최대 동시 재생 수를 제한한다(v2.9 §9.3).
 */
class SfxPlayer(context: Context) {

    private val pool: SoundPool
    private val loaded = HashMap<Sfx, Int>()
    private val pending = HashMap<Int, Sfx>()
    private val lastPlayed = HashMap<Sfx, Long>()

    @Volatile
    var enabled: Boolean = true

    /** 사용자 효과음 볼륨 배율(0f~1f, 설정 시트, Phase 4). 모든 재생 음량에 곱해진다. */
    @Volatile
    var volumeScale: Float = 1f

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        pool = SoundPool.Builder()
            .setMaxStreams(16)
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
        val now = System.currentTimeMillis()
        // 같은 소리가 12ms 안에 겹쳐 재생되면 흐릿해지므로 한 번만 낸다.
        synchronized(lastPlayed) {
            val prev = lastPlayed[sfx]
            if (prev != null && now - prev < 12L) return
            lastPlayed[sfx] = now
        }
        val id = synchronized(loaded) { loaded[sfx] } ?: return
        val v = (volume * volumeScale).coerceIn(0f, 1f)
        if (v <= 0.001f) return
        pool.play(id, v, v, 1, 0, rate.coerceIn(0.5f, 2f))
    }

    fun release() {
        pool.release()
    }
}
