package it.fast4x.riplay.services.playback.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnlineStreamRecoveryPolicyTest {

    private fun decide(
        state: StreamRecoveryState = StreamRecoveryState(),
        mediaId: String? = "vid1",
        isStreamError: Boolean = true,
        online: Boolean = true,
        cast: Boolean = false,
        networkDown: Boolean = false,
        played: Float = 43f,
        duration: Float = 250f,
        stall: Boolean = false,
        crossfade: Boolean = false,
        now: Long = 1_000_000L,
    ) = decideStreamRecovery(
        state, mediaId, isStreamError, online, cast, networkDown, played, duration,
        stallSuspected = stall, crossfadeActive = crossfade, nowMs = now,
    )

    @Test
    fun firstStreamErrorAfterPlaybackRecoversNearThePlayedPosition() {
        val d = decide(played = 43f)
        assertTrue(d.recover)
        assertEquals(42f, d.resumeSecond)
        assertEquals(1, d.nextState.attempts)
        assertEquals("vid1", d.nextState.mediaId)
    }

    @Test
    fun resumePositionNeverGoesBelowZero() {
        assertEquals(0f, decide(played = 0.5f).resumeSecond)
    }

    @Test
    fun otherErrorsOfflineLocalCastAndNetworkKeepTheLegacyPath() {
        assertFalse(decide(isStreamError = false).recover)
        assertFalse(decide(online = false).recover)
        assertFalse(decide(cast = true).recover)
        assertFalse(decide(networkDown = true).recover)
        assertFalse(decide(mediaId = null).recover)
        assertFalse(decide(mediaId = "").recover)
    }

    @Test
    fun errorBeforeAnyPlaybackIsNotRecoveredHere() {
        assertFalse(decide(played = 0f).recover)
    }

    @Test
    fun errorInTheLastSecondsIsLeftToTheEndOfSongLogic() {
        assertFalse(decide(played = 247f, duration = 250f).recover)
        assertTrue(decide(played = 240f, duration = 250f).recover)
        // unknown duration does not block
        assertTrue(decide(played = 240f, duration = 0f).recover)
    }

    @Test
    fun onlyOneServiceAttemptPerTrackAndAFailedOneTripsTheSessionBreaker() {
        val first = decide(played = 43f, now = 1_000L)
        assertTrue(first.recover)
        // resumed at 42, the error is back without progress: no second attempt, breaker armed
        val second = decide(state = first.nextState, played = 43f, now = 2_000L)
        assertFalse(second.recover)
        assertTrue(second.reason.startsWith("budget-exhausted"))
        assertEquals(2_000L + STREAM_RECOVERY_BREAKER_MS, second.nextState.breakerUntilMs)
        // even with some progress (10 s) there is no second attempt on this track
        assertFalse(decide(state = first.nextState, played = 52f).recover)
    }

    @Test
    fun stallSuspectedFallsThroughImmediatelyAndArmsTheBreaker() {
        val d = decide(played = 60f, stall = true, now = 5_000L)
        assertFalse(d.recover)
        assertEquals("stall-suspected", d.reason)
        assertEquals(5_000L + STREAM_RECOVERY_BREAKER_MS, d.nextState.breakerUntilMs)
        assertEquals(0, d.nextState.attempts)
    }

    @Test
    fun breakerBlocksOtherTracksUntilItExpires() {
        val tripped = decide(played = 60f, stall = true, now = 5_000L).nextState
        // another track, 1 minute later: still blocked
        val blocked = decide(state = tripped, mediaId = "vid2", played = 20f, now = 65_000L)
        assertFalse(blocked.recover)
        assertEquals("session-breaker", blocked.reason)
        // the breaker survives the track change
        assertEquals(tripped.breakerUntilMs, blocked.nextState.breakerUntilMs)
        // after expiry a track gets a fresh budget again
        val later = decide(state = blocked.nextState, mediaId = "vid2", played = 20f,
            now = 5_000L + STREAM_RECOVERY_BREAKER_MS + 1)
        assertTrue(later.recover)
    }

    @Test
    fun crossfadeInFlightKeepsTheLegacyPath() {
        val d = decide(played = 200f, crossfade = true)
        assertFalse(d.recover)
        assertEquals("crossfade-active", d.reason)
        // it does not trip the breaker: nothing is wrong with the session
        assertEquals(0L, d.nextState.breakerUntilMs)
    }

    @Test
    fun longProgressAfterARecoveryResetsTheBudget() {
        val state = decide(played = 60f).nextState            // attempt 1, resume 59
        assertEquals(1, state.attempts)
        // 40 s later a new, unrelated glitch: recovery worked in between -> fresh budget
        val later = decide(state = state, played = 100f)
        assertTrue(later.recover)
        assertEquals(1, later.nextState.attempts)
    }

    @Test
    fun anotherTrackStartsWithAFreshBudget() {
        val exhausted = StreamRecoveryState(mediaId = "vid1", attempts = 1, lastResumeSecond = 50f)
        assertFalse(decide(state = exhausted, played = 52f).recover)
        val other = decide(state = exhausted, mediaId = "vid2", played = 10f)
        assertTrue(other.recover)
        assertEquals("vid2", other.nextState.mediaId)
        assertEquals(1, other.nextState.attempts)
    }

    @Test
    fun legacyPathDecisionsDoNotBurnTheBudget() {
        val s = StreamRecoveryState(mediaId = "vid1", attempts = 1, lastResumeSecond = 20f)
        val d = decide(state = s, networkDown = true, played = 22f)
        assertFalse(d.recover)
        assertEquals(1, d.nextState.attempts)
        assertEquals(0L, d.nextState.breakerUntilMs)
    }

    @Test
    fun forNewTrackKeepsOnlyTheBreaker() {
        val s = StreamRecoveryState("a", 1, 10f, 99L).forNewTrack()
        assertEquals(StreamRecoveryState(null, 0, 0f, 99L), s)
    }
}
