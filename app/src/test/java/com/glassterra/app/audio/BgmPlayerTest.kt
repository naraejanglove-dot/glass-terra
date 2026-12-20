package com.glassterra.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BGM 트랙 전환 로직 단위 테스트 (v0.8.0-guide).
 *
 * 실제 [BgmPlayer] 는 Android MediaPlayer 를 쓰므로 JVM 단위 테스트에서는
 * [BgmPlayer] 가 그대로 쓰는 트랙 전환 상태 기계([BgmTrackState])를 가짜 플레이어로 구동해 검증한다.
 * 가짜 플레이어는 [BgmPlayer] 의 `play` · `startTrack` · `releasePlayer` · `enabled` ·
 * `pauseForBackground` · `resumeFromBackground` 순서를 그대로 옮긴 것이다.
 *
 * 회귀 대상: 예전 `play()` 는 `current = track` 을 먼저 대입한 뒤 `startTrack()` 에서
 * `current == track` 으로 비교해서, GREENHOUSE 가 재생 중이면 PUZZLE 로 **절대 전환되지 않았다**.
 */
class BgmPlayerTest {

    /** MediaPlayer 조작을 흉내 낸 가짜 재생기. */
    private class FakeBgmPlayer {
        val state = BgmTrackState()
        var enabled = true
        var pausedByLifecycle = false
        var playerExists = false
        var isPlaying = false
        var playingTrack: BgmTrack? = null

        /** 실제로 새로 시작한(교체 포함) 트랙 순서. */
        val started = mutableListOf<BgmTrack>()

        /** 교체로 내려간 트랙 순서. */
        val released = mutableListOf<BgmTrack>()

        fun play(track: BgmTrack) {
            val shouldStart = state.onPlayRequested(track, isPlaying = playerExists && isPlaying)
            if (!enabled || pausedByLifecycle || !shouldStart) return
            startTrack(track)
        }

        private fun startTrack(track: BgmTrack) {
            if (state.loaded == track && playerExists && (isPlaying || state.preparing == track)) return
            releasePlayer()
            state.onStart(track)
            playerExists = true
            isPlaying = false
            playingTrack = track
            started += track
        }

        private fun releasePlayer() {
            if (playerExists) playingTrack?.let { released += it }
            state.onReleased()
            playerExists = false
            isPlaying = false
            playingTrack = null
        }

        /** prepareAsync() 완료(onPreparedListener) — 이제 실제로 소리가 난다. */
        fun finishPreparing() {
            val t = playingTrack ?: return
            if (state.preparing != t) return
            state.onPrepared(t)
            isPlaying = true
        }

        fun updateEnabled(value: Boolean) {
            if (enabled == value) return
            enabled = value
            if (value) {
                if (!pausedByLifecycle) state.requested?.let { startTrack(it) }
            } else {
                releasePlayer()
            }
        }

        fun pauseForBackground() {
            pausedByLifecycle = true
            if (isPlaying) isPlaying = false
        }

        fun resumeFromBackground() {
            pausedByLifecycle = false
            if (!enabled) return
            val wanted = state.trackToRestore(playerAlive = playerExists)
            if (wanted == null) {
                // 같은 곡의 플레이어가 살아 있으면 그대로 재개한다.
                if (playerExists) isPlaying = true
                return
            }
            startTrack(wanted)
        }

        fun release() {
            releasePlayer()
            state.clear()
        }
    }

    @Test
    fun `첫 곡 GREENHOUSE 재생 중 PUZZLE 을 요청하면 새 플레이어로 교체된다 (회귀)`() {
        val bgm = FakeBgmPlayer()
        bgm.play(BgmTrack.GREENHOUSE)
        bgm.finishPreparing()
        assertTrue(bgm.isPlaying)
        assertEquals(BgmTrack.GREENHOUSE, bgm.playingTrack)

        // 예전 버그: current 를 먼저 바꿔 버려 여기서 그대로 return → GREENHOUSE 가 계속 재생됐다.
        bgm.play(BgmTrack.PUZZLE)
        bgm.finishPreparing()

        assertEquals(listOf(BgmTrack.GREENHOUSE, BgmTrack.PUZZLE), bgm.started)
        assertEquals(listOf(BgmTrack.GREENHOUSE), bgm.released)
        assertEquals(BgmTrack.PUZZLE, bgm.playingTrack)
        assertEquals(BgmTrack.PUZZLE, bgm.state.loaded)
        assertEquals(BgmTrack.PUZZLE, bgm.state.requested)
        assertTrue(bgm.isPlaying)
    }

    @Test
    fun `GREENHOUSE → PUZZLE → AUTUMN → MOONLIT 전환마다 실제로 교체된다`() {
        val bgm = FakeBgmPlayer()
        val sequence = listOf(BgmTrack.GREENHOUSE, BgmTrack.PUZZLE, BgmTrack.AUTUMN, BgmTrack.MOONLIT)

        for (track in sequence) {
            bgm.play(track)
            bgm.finishPreparing()
            assertEquals("요청한 곡이 재생 중이어야 한다", track, bgm.playingTrack)
            assertEquals(track, bgm.state.loaded)
            assertEquals(track, bgm.state.requested)
            assertNull("준비가 끝나면 preparing 은 비워진다", bgm.state.preparing)
            assertTrue(bgm.isPlaying)
        }

        assertEquals(sequence, bgm.started)
        assertEquals(listOf(BgmTrack.GREENHOUSE, BgmTrack.PUZZLE, BgmTrack.AUTUMN), bgm.released)
        // 전환할 때마다 새 플레이어가 시작됐다(교체 횟수 = 곡 수).
        assertEquals(4, bgm.started.size)
        assertEquals(3, bgm.released.size)
    }

    @Test
    fun `같은 트랙을 다시 요청하면 재생을 유지하고 재시작하지 않는다`() {
        val bgm = FakeBgmPlayer()
        bgm.play(BgmTrack.AUTUMN)
        bgm.finishPreparing()

        bgm.play(BgmTrack.AUTUMN)
        bgm.play(BgmTrack.AUTUMN)

        assertEquals(listOf(BgmTrack.AUTUMN), bgm.started)
        assertTrue(bgm.released.isEmpty())
        assertEquals(BgmTrack.AUTUMN, bgm.playingTrack)
        assertTrue(bgm.isPlaying)
    }

    @Test
    fun `prepareAsync 가 끝나기 전에 다른 곡을 요청해도 새 곡으로 교체된다`() {
        val bgm = FakeBgmPlayer()
        bgm.play(BgmTrack.GREENHOUSE) // 아직 준비 중(isPlaying = false, preparing = GREENHOUSE)
        assertFalse(bgm.isPlaying)
        assertEquals(BgmTrack.GREENHOUSE, bgm.state.preparing)

        bgm.play(BgmTrack.MOONLIT)
        assertEquals(listOf(BgmTrack.GREENHOUSE, BgmTrack.MOONLIT), bgm.started)
        assertEquals(listOf(BgmTrack.GREENHOUSE), bgm.released)

        // 늦게 도착한 이전 곡의 onPrepared 콜백은 무시된다(지금 올라간 곡이 아님).
        bgm.state.onPrepared(BgmTrack.GREENHOUSE)
        assertEquals("새 곡의 준비 상태는 유지된다", BgmTrack.MOONLIT, bgm.state.preparing)

        bgm.finishPreparing()
        assertEquals(BgmTrack.MOONLIT, bgm.playingTrack)
        assertTrue(bgm.isPlaying)
        assertNull(bgm.state.preparing)
    }

    @Test
    fun `BGM 을 끄면 플레이어를 내리고 다시 켜면 마지막으로 요청한 곡을 시작한다`() {
        val bgm = FakeBgmPlayer()
        bgm.play(BgmTrack.GREENHOUSE)
        bgm.finishPreparing()

        bgm.updateEnabled(false)
        assertFalse(bgm.playerExists)
        assertNull(bgm.playingTrack)
        assertFalse(bgm.isPlaying)

        // 꺼져 있는 동안 들어온 곡 요청은 기록만 해 둔다.
        bgm.play(BgmTrack.PUZZLE)
        assertEquals(BgmTrack.PUZZLE, bgm.state.requested)
        assertEquals(listOf(BgmTrack.GREENHOUSE), bgm.started)

        bgm.updateEnabled(true)
        bgm.finishPreparing()
        assertEquals(listOf(BgmTrack.GREENHOUSE, BgmTrack.PUZZLE), bgm.started)
        assertEquals(BgmTrack.PUZZLE, bgm.playingTrack)
        assertTrue(bgm.isPlaying)
    }

    @Test
    fun `백그라운드 정지 뒤 같은 곡이면 기존 플레이어를 그대로 재개한다`() {
        val bgm = FakeBgmPlayer()
        bgm.play(BgmTrack.PUZZLE)
        bgm.finishPreparing()

        bgm.pauseForBackground()
        assertFalse(bgm.isPlaying)
        assertTrue(bgm.playerExists)

        bgm.resumeFromBackground()
        assertTrue(bgm.isPlaying)
        assertEquals(listOf(BgmTrack.PUZZLE), bgm.started)
        assertTrue("같은 곡은 다시 만들지 않는다", bgm.released.isEmpty())
    }

    @Test
    fun `백그라운드에 있는 동안 곡이 바뀌면 돌아올 때 새 곡으로 교체한다`() {
        val bgm = FakeBgmPlayer()
        bgm.play(BgmTrack.GREENHOUSE)
        bgm.finishPreparing()

        bgm.pauseForBackground()
        bgm.play(BgmTrack.AUTUMN) // 일시정지 중이라 시작하지 않고 요청만 기록
        assertEquals(listOf(BgmTrack.GREENHOUSE), bgm.started)
        assertEquals(BgmTrack.AUTUMN, bgm.state.requested)

        bgm.resumeFromBackground()
        bgm.finishPreparing()
        assertEquals(listOf(BgmTrack.GREENHOUSE, BgmTrack.AUTUMN), bgm.started)
        assertEquals(listOf(BgmTrack.GREENHOUSE), bgm.released)
        assertEquals(BgmTrack.AUTUMN, bgm.playingTrack)
        assertTrue(bgm.isPlaying)
    }

    @Test
    fun `release 후 다시 play 하면 같은 곡이라도 새로 시작한다`() {
        val bgm = FakeBgmPlayer()
        bgm.play(BgmTrack.GREENHOUSE)
        bgm.finishPreparing()
        bgm.release()
        assertNull(bgm.state.requested)
        assertNull(bgm.state.loaded)

        bgm.play(BgmTrack.GREENHOUSE)
        bgm.finishPreparing()
        assertEquals(listOf(BgmTrack.GREENHOUSE, BgmTrack.GREENHOUSE), bgm.started)
        assertEquals(BgmTrack.GREENHOUSE, bgm.playingTrack)
        assertTrue(bgm.isPlaying)
    }
}
