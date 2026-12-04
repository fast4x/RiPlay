package it.fast4x.riplay.services.playback.common

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StreamBlockedPolicyTest {
    private val blocked = PlayerState(playbackState = PlaybackState.ERROR, errorMessage = "blocked")

    @Test fun bufferingPausedUnstartedDoNotOverwriteTheError() {
        for (s in listOf(PlaybackState.BUFFERING, PlaybackState.PAUSED, PlaybackState.UNSTARTED, PlaybackState.IDLE))
            assertTrue(keepStreamBlockedError(blocked, s), "$s")
    }

    @Test fun playingOrEndedClearTheError() {
        assertFalse(keepStreamBlockedError(blocked, PlaybackState.PLAYING))
        assertFalse(keepStreamBlockedError(blocked, PlaybackState.ENDED))
    }

    @Test fun plainErrorWithoutMessageOrOtherStatesAreUnaffected() {
        assertFalse(keepStreamBlockedError(PlayerState(playbackState = PlaybackState.ERROR), PlaybackState.BUFFERING))
        assertFalse(keepStreamBlockedError(PlayerState(playbackState = PlaybackState.PAUSED, errorMessage = "x"), PlaybackState.BUFFERING))
    }
}
