package com.glassterra.app.audio

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.glassterra.app.R

/**
 * v2.10 §7 배경음악 네 곡 (Phase 7). `tools/generate_bgm.py` 가 원본 4곡을 54초~3분 무한 반복 ogg 로 만든다.
 * 모두 RMS -21 dBFS 기준으로 정규화되어 있어 곡을 바꿔도 음량 차이가 작다.
 */
enum class BgmTrack(val resId: Int, val volume: Float) {
    /** 메뉴·스테이지 선택·햇살 온실·도감: 맑고 화사한 유리 정원 앰비언트 (petals_under_glass). */
    GREENHOUSE(R.raw.bgm_greenhouse, 0.62f),

    /** 가을 온실: 단풍과 호박빛이 머무는 따뜻한 오후 (terracotta_afternoon). */
    AUTUMN(R.raw.bgm_autumn, 0.62f),

    /** 달빛·겨울 온실: 은빛 밤 정원 (glasshouse_moon). */
    MOONLIT(R.raw.bgm_moon, 0.58f),

    /** 퍼즐 플레이(스테이지·일일 도전): 반복에 질리지 않는 퍼즐 전용 트랙 (Glass_Terra_Puzzle_BGM_01). */
    PUZZLE(R.raw.bgm_puzzle, 0.52f),
}

/**
 * MediaPlayer 기반 앰비언트 BGM 재생기 (v2.9 §10, §9.3).
 *
 * - 트랙을 바꾸면 이전 곡을 부드럽게 줄이고 새 곡을 처음부터 반복 재생한다.
 *   (v0.8.0-guide: [BgmTrackState] 가 "요청된 곡"과 "실제로 올라간 곡"을 분리해 추적한다.
 *    예전에는 play() 가 current 를 먼저 바꿔 버려 첫 곡 뒤엔 다른 곡으로 바뀌지 않았다.)
 * - [enabled] 가 false 면 멈춘다(상단 BGM 토글).
 * - [duck]/[unduck]: 연쇄·클리어 같은 주요 순간에 음악을 잠시 낮춘다.
 * - [pauseForBackground]/[resumeFromBackground]: 앱이 백그라운드로 가면 멈춘다.
 */
class BgmPlayer(context: Context) {

    private val appContext = context.applicationContext

    /** 트랙 전환 판정(순수 Kotlin, BgmPlayerTest 로 검증). */
    private val tracks = BgmTrackState()

    private var player: MediaPlayer? = null
    private var baseVolume = 0.55f
    private var ducked = false
    private var pausedByLifecycle = false

    /** 지금 재생(또는 준비) 중인 트랙. 테스트·디버그 확인용. */
    internal val playingTrack: BgmTrack?
        get() = tracks.loaded

    /** 사용자 배경음악 볼륨 배율(0f~1f, 설정 시트, Phase 4). 트랙 기본 음량에 곱해진다. */
    var volumeScale: Float = 1f
        set(value) {
            val v = value.coerceIn(0f, 1f)
            if (field == v) return
            field = v
            val p = player ?: return
            try {
                if (p.isPlaying) {
                    val vol = volumeFor(tracks.requested)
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
                if (!pausedByLifecycle) tracks.requested?.let { startTrack(it) }
            } else {
                releasePlayer()
            }
        }

    /**
     * 지금 트랙을 재생한다. 같은 트랙이 이미 재생 중이면 유지하고,
     * 다른 트랙이면 기존 플레이어를 내리고 새 곡으로 교체한다.
     */
    fun play(track: BgmTrack) {
        val shouldStart = tracks.onPlayRequested(track, isPlaying = isPlayerPlaying())
        if (!enabled || pausedByLifecycle || !shouldStart) return
        startTrack(track)
    }

    private fun isPlayerPlaying(): Boolean = try {
        player?.isPlaying == true
    } catch (_: Exception) {
        false
    }

    private fun startTrack(track: BgmTrack) {
        val p = player
        if (tracks.loaded == track && p != null && (isPlayerPlaying() || tracks.preparing == track)) return
        releasePlayer()
        tracks.onStart(track)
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
                    tracks.onPrepared(track)
                    prepared.start()
                    fadeTo(volumeFor(track))
                }
            }
            player = mp
            mp.prepareAsync()
        } catch (_: Exception) {
            // BGM 을 못 틀어도 게임은 정상 진행한다.
            player = null
            tracks.onReleased()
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
                val v = volumeFor(tracks.requested) * 0.35f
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
                val v = volumeFor(tracks.requested)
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
        val wanted = tracks.trackToRestore(playerAlive = player != null)
        if (wanted == null) {
            // 같은 곡의 플레이어가 살아 있으면 그대로 재개한다.
            val p = player ?: return
            try {
                if (!p.isPlaying) p.start()
            } catch (_: Exception) {
                tracks.requested?.let { startTrack(it) }
            }
            return
        }
        // 백그라운드에 있는 동안 곡이 바뀌었거나 플레이어가 없다 → 새 곡(또는 같은 곡)을 시작한다.
        startTrack(wanted)
    }

    private fun releasePlayer() {
        tracks.onReleased()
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
        tracks.clear()
    }

    companion object {
        /** MainActivity 의 onStop/onStart 에서 호출하기 위한 현재 재생기 참조. */
        @Volatile
        var instance: BgmPlayer? = null
    }
}
