package com.glassterra.app.audio

/**
 * [BgmPlayer] 의 트랙 전환 상태 기계 (순수 Kotlin — Android 없이 단위 테스트한다).
 *
 * v0.8.0-guide 버그 수정: 예전 [BgmPlayer.play] 은 `current = track` 을 먼저 넣고
 * `startTrack()` 안에서 `current == track` 으로 비교해서, 첫 곡이 재생 중이면
 * 다른 곡을 요청해도 "이미 같은 곡"으로 오인해 절대 바뀌지 않았다.
 *
 * 그래서 **요청된 곡([requested])** 과 **플레이어에 실제로 올라간 곡([loaded])** 을 분리한다.
 * [onPlayRequested] 는 직전에 요청된 곡과 비교해 "유지"인지 "새로 시작(교체)"인지 판단한다.
 */
internal class BgmTrackState {

    /** 마지막으로 `play(track)` 요청이 들어온 트랙(일시정지·BGM 끄기 뒤 복귀할 곡). */
    var requested: BgmTrack? = null
        private set

    /** 지금 MediaPlayer 에 올라가 있는 트랙(준비 중 포함). */
    var loaded: BgmTrack? = null
        private set

    /** prepareAsync() 가 끝나기를 기다리는 트랙. */
    var preparing: BgmTrack? = null
        private set

    /**
     * `play(track)` 요청을 기록하고, 새 플레이어를 시작해야 하는지 돌려준다.
     *
     * - 같은 곡이 이미 재생 중([isPlaying])이거나 준비 중이면 false → 그대로 유지.
     * - 다른 곡이면 true → 호출부는 기존 플레이어를 내리고 새 곡을 시작한다.
     * - 같은 곡이라도 플레이어가 해제돼 있으면(loaded 가 비어 있으면) true → 다시 시작.
     */
    fun onPlayRequested(track: BgmTrack, isPlaying: Boolean): Boolean {
        val previous = requested
        requested = track
        if (previous == track && loaded == track && (isPlaying || preparing == track)) return false
        return true
    }

    /** 새 플레이어를 만들기 시작했다. */
    fun onStart(track: BgmTrack) {
        loaded = track
        preparing = track
    }

    /** 플레이어 준비가 끝났다(MediaPlayer onPrepared). 지금 올라가 있는 곡일 때만 준비 상태를 비운다. */
    fun onPrepared(track: BgmTrack) {
        if (loaded == track && preparing == track) preparing = null
    }

    /** 플레이어를 해제했다. */
    fun onReleased() {
        loaded = null
        preparing = null
    }

    /** release() 로 재생기를 통째로 비웠다. */
    fun clear() {
        requested = null
        loaded = null
        preparing = null
    }

    /**
     * 백그라운드 정지 뒤 돌아올 때: 요청된 곡이 플레이어에 살아 있으면 null(그 플레이어를 그대로 재개),
     * 없거나 다른 곡이면 새로 시작해야 할 트랙을 돌려준다.
     */
    fun trackToRestore(playerAlive: Boolean): BgmTrack? {
        val want = requested ?: return null
        if (playerAlive && loaded == want) return null
        return want
    }
}
