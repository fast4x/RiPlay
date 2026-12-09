package it.fast4x.riplay.services.playback.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MedleyPolicyTest {

    private val retryMs = 3_000L

    private fun evaluate(
        isPlaying: Boolean = true,
        mediaId: String? = "track-1",
        positionMs: Long = 31_000L,
        limitSeconds: Int = 30,
        lastSkippedMediaId: String? = null,
        lastSkipAtMs: Long = 0L,
        nowMs: Long = 100_000L,
    ) = evaluateMedleyTick(
        isPlaying = isPlaying,
        mediaId = mediaId,
        positionMs = positionMs,
        limitSeconds = limitSeconds,
        lastSkippedMediaId = lastSkippedMediaId,
        lastSkipAtMs = lastSkipAtMs,
        nowMs = nowMs,
        skipRetryMs = retryMs,
    )

    @Test
    fun disabledModeNeverSkips() {
        val decision = evaluate(limitSeconds = 0, positionMs = 600_000L)

        assertFalse(decision.shouldSkip, "Con medley disattivata non deve mai esserci un salto")
    }

    @Test
    fun noSkipWhilePaused() {
        val decision = evaluate(isPlaying = false, positionMs = 60_000L)

        assertFalse(decision.shouldSkip, "In pausa il brano non deve cambiare")
    }

    @Test
    fun noSkipWithoutMediaId() {
        val decision = evaluate(mediaId = null, positionMs = 60_000L)

        assertFalse(decision.shouldSkip, "Senza media item corrente non c'è nulla da saltare")
    }

    @Test
    fun noSkipBeforeTheLimit() {
        val decision = evaluate(positionMs = 29_999L)

        assertFalse(decision.shouldSkip, "Sotto il limite il brano deve continuare")
    }

    @Test
    fun skipsWhenTheLimitIsReached() {
        val decision = evaluate(positionMs = 30_000L)

        assertTrue(decision.shouldSkip, "Al raggiungimento del limite si passa al brano successivo")
        assertEquals("track-1", decision.mediaId)
    }

    @Test
    fun doesNotRepeatTheSkipOnTheSameTrackWithinTheCooldown() {
        val decision = evaluate(
            positionMs = 32_000L,
            lastSkippedMediaId = "track-1",
            lastSkipAtMs = 99_000L,
            nowMs = 100_000L,
        )

        assertFalse(
            decision.shouldSkip,
            "Un solo salto per brano: evita la raffica di handlePlayNext con posizione non ancora riallineata",
        )
    }

    @Test
    fun retriesTheSkipAfterTheCooldownIfTheTrackIsStillThere() {
        val decision = evaluate(
            positionMs = 45_000L,
            lastSkippedMediaId = "track-1",
            lastSkipAtMs = 90_000L,
            nowMs = 100_000L,
        )

        assertTrue(
            decision.shouldSkip,
            "Se il salto precedente è stato ignorato (debounce) il tick successivo deve ritentare",
        )
    }

    @Test
    fun evaluatesTheNewTrackIndependently() {
        val decision = evaluate(
            mediaId = "track-2",
            positionMs = 30_500L,
            lastSkippedMediaId = "track-1",
            lastSkipAtMs = 100_000L,
            nowMs = 100_100L,
        )

        assertTrue(decision.shouldSkip, "Il guard vale solo per il brano già saltato")
        assertEquals("track-2", decision.mediaId)
    }
}
