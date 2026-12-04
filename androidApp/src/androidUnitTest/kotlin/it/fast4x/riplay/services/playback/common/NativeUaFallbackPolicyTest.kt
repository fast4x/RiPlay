package it.fast4x.riplay.services.playback.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NativeUaFallbackPolicyTest {
    private fun decide(
        s: NativeUaFallbackState = NativeUaFallbackState(),
        native: Boolean = true, embed: Boolean = true, id: String? = "v1", online: Boolean = true,
    ) = decideNativeUaFallback(s, native, embed, id, online)

    @Test fun embedErrorOnNativeUaSwitchesToDesktopOnce() {
        val d = decide()
        assertTrue(d.switchToDesktop)
        assertEquals("v1", d.nextState.fallbackVideoId)
        assertTrue("v1" in d.nextState.retriedVideoIds)
    }

    @Test fun secondEmbedErrorFallsThrough() {
        val first = decide()
        assertFalse(decide(first.nextState, native = false).switchToDesktop)
        assertFalse(decide(first.nextState).switchToDesktop)
    }

    @Test fun otherErrorsLocalTracksAndDesktopUaAreIgnored() {
        assertFalse(decide(embed = false).switchToDesktop)
        assertFalse(decide(online = false).switchToDesktop)
        assertFalse(decide(id = null).switchToDesktop)
        assertFalse(decide(native = false).switchToDesktop)
    }

    @Test fun differentVideoGetsItsOwnRetry() {
        val first = decide()
        assertTrue(decide(first.nextState, id = "v2").switchToDesktop)
    }
}
