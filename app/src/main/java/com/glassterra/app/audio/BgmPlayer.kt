package com.glassterra.app.audio

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.glassterra.app.R

/** v2.9 §10 배경음악 두 곡. `tools/generate_bgm.py` 가 만든 54초 무한 반복 ogg 다. */
enum class BgmTrack(val resId: Int, val volume: Float) {
    /** 메인(햇살 온실·도감·스테이지 선택): 따뜻하고 편안한 피아노·현악·유리 차임. */
    GREENHOUSE(R.raw.bgm_greenhouse, 0.62f),

    /** 퍼즐 플레이: 조금 더 리듬감 있는 마림바·하프 플럭. */
    PUZZLE(R.raw.bgm_puzzle, 0.52f),
}

/**
 * MediaPlayer 기반 앰비언트 BGM 재생기 (v2.9 §10, §9.3).
 *
 * - 트랙을 바꾸면 이전 곡을 부드럽게 줄이고 새 곡을 처음부터 반복 재생한다.
 * - [enabled] 가 false 면 멈춘다(상단 BGM 토글).
 * - [duck]/[unduck]: 연쇄·클리어 같은 주요 순간에 음악을 잠시 낮춘다.
 * - [pauseForBackground]/[resumeFromBackground]: 앱이 백그라운드로 가면 멈춘다.
 */
class BgmPlayer(context: Context) {

    private val appContext = context.applicationContext
    private var player: MediaPlayer? = null
    private var current: BgmTrack? = null
    private var preparingTrack: BgmTrack? = null
    private var baseVolume = 0.55f
    private var ducked = false
    private var pausedByLifecycle = false

    /** 사용자 배경음악 볼륨 배율(0f~1f, 설정 시트, Phase 4). 트랙 기본 음량에 곱해진다. */
    var volumeScale: Float = 1f
        set(value) {
            val v = value.coerceIn(0f, 1f)
            if (field == v) return
            field = v
            val p = player ?: return
            try {
                if (p.isPlaying) {
                    val vol = volumeFor(current)
                    p.setVolume(vol, vol)
                    baseVolume = vol
                }
            } catch (_: Exception) {
            }
        }

    @Volatile
    var enabled: Boolean = true
        set(value) {
            val changed = field != value
            field = value
            if (!changed) return
            if (value) {
                if (!pausedByLifecycle) current?.let { startTrack(it) }
            } else {
                releasePlayer()
                preparingTrack = null
            }
        }

    /** 지금 트랙을 재생한다. 같은 트랙이면 유지. */
    fun play(track: BgmTrack) {
        current = track
        if (!enabled || pausedByLifecycle) return
        startTrack(track)
    }

    private fun startTrack(track: BgmTrack) {
        val p = player
        if (p != null && current == track && (p.isPlaying || preparingTrack == track)) return
        releasePlayer()
        preparingTrack = track
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        try {
            val afd: AssetFileDescriptor = appContext.resources.openRawResourceFd(track.resId)
            val mp = MediaPlayer()
            afd.use {
                mp.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            mp.setAudioAttributes(attrs)
            mp.isLooping = true
            mp.setVolume(0f, 0f)
            mp.setOnPreparedListener { prepared ->
                if (prepared === player) {
                    if (preparingTrack == track) preparingTrack = null
                    prepared.start()
                    fadeTo(volumeFor(track))
                }
            }
            player = mp
            mp.prepareAsync()
        } catch (_: Exception) {
            // BGM 을 못 틀어도 게임은 정상 진행한다.
            player = null
        }
    }

    private fun volumeFor(track: BgmTrack?): Float =
        (track?.volume ?: 0.5f) * volumeScale.coerceIn(0f, 1f) * (if (ducked) 0.35f else 1f)

    private fun fadeTo(target: Float) {
        val p = player ?: return
        try {
            if (p.isPlaying) {
                p.setVolume(target, target)
                baseVolume = target
            }
        } catch (_: Exception) {
        }
    }

    /** 연쇄·개화 같은 주요 순간에 음악을 살짝 낮춘다. */
    fun duck() {
        if (ducked) return
        ducked = true
        val p = player ?: return
        try {
            if (p.isPlaying) {
                val v = volumeFor(current) * 0.35f
                p.setVolume(v, v)
            }
        } catch (_: Exception) {
        }
    }

    /** 낮췄던 음량을 되돌린다. */
    fun unduck() {
        if (!ducked) return
        ducked = false
        val p = player ?: return
        try {
            if (p.isPlaying) {
                val v = volumeFor(current)
                p.setVolume(v, v)
                baseVolume = v
            }
        } catch (_: Exception) {
        }
    }

    fun pauseForBackground() {
        pausedByLifecycle = true
        try {
            player?.takeIf { it.isPlaying }?.pause()
        } catch (_: Exception) {
        }
    }

    fun resumeFromBackground() {
        pausedByLifecycle = false
        if (!enabled) return
        val p = player
        if (p != null) {
            try {
                if (!p.isPlaying) p.start()
            } catch (_: Exception) {
                current?.let { startTrack(it) }
            }
        } else {
            current?.let { startTrack(it) }
        }
    }

    private fun releasePlayer() {
        preparingTrack = null
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
    }

    fun release() {
        releasePlayer()
        current = null
    }

    companion object {
        /** MainActivity 의 onStop/onStart 에서 호출하기 위한 현재 재생기 참조. */
        @Volatile
        var instance: BgmPlayer? = null
    }
}
