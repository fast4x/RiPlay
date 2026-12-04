package it.fast4x.riplay.services.playback.common

/**
 * Bounded retry policy for the YouTube IFrame "stream" error (HTML_5_PLAYER, code 5) that arrives AFTER a track
 * already played for a while (YouTube stream-protection session that stops serving media, see
 * notes/music-player-40s-playback-stall.md).
 *
 * Pure logic, no Android dependency. The service owns the [StreamRecoveryState] and applies the decision:
 *  - recover = true  -> re-create the WebView and resume at [StreamRecoveryDecision.resumeSecond]; the error is
 *                       swallowed (no pause, no skip, never marked unplayable);
 *  - recover = false -> fall through to the legacy path (pause, transient-network handling, skipMediaOnError).
 *
 * Why so conservative: the page (ayp_youtube_player.html) forwards error 5 to the service only after its own
 * in-page recovery is spent, or because it detected the "buffer frozen at ~60 s" signature. In a flagged session
 * a new WebView in the same cookie jar is flagged again (lab: iframe/same-profile resets 24/24 bad), so retrying
 * there only adds dead air before the skip/stop. Therefore:
 *  - at most [STREAM_RECOVERY_MAX_ATTEMPTS] service attempt per track (the page has already spent its own);
 *  - never when the page reported the ~60 s cap (stallSuspected): fall through at once;
 *  - never while a crossfade is running (the outgoing deck would be resurrected over the incoming one);
 *  - session breaker: after a recovery that did not hold (cap suspected, or the budget was needed again) no
 *    service recovery is attempted for [STREAM_RECOVERY_BREAKER_MS], whatever the track, so a flagged session
 *    does not pay the recovery cost on every track;
 *  - if playback progressed at least [STREAM_RECOVERY_RECOVERED_AFTER_SECONDS] after the attempt, it worked and
 *    the per-track budget is reset (an unrelated glitch later in a long track is a new incident).
 */
const val STREAM_RECOVERY_MAX_ATTEMPTS = 1
const val STREAM_RECOVERY_RECOVERED_AFTER_SECONDS = 30f
const val STREAM_RECOVERY_REWIND_SECONDS = 1f
/** Within this many seconds of the end the natural ENDED/next-track logic wins over a reload. */
const val STREAM_RECOVERY_NEAR_END_SECONDS = 4f
/** After a recovery that did not hold, the service stops trying for this long (all tracks). */
const val STREAM_RECOVERY_BREAKER_MS = 10 * 60 * 1000L
/** The recreated WebView must report ready within this time, otherwise the legacy path takes over. */
const val STREAM_RECOVERY_READY_TIMEOUT_MS = 12_000L

data class StreamRecoveryState(
    val mediaId: String? = null,
    val attempts: Int = 0,
    val lastResumeSecond: Float = 0f,
    /** Session-wide: no recovery before this wall-clock time (ms). Survives track changes. */
    val breakerUntilMs: Long = 0L,
) {
    /** Fresh per-track budget; the session breaker is kept. */
    fun forNewTrack() = StreamRecoveryState(breakerUntilMs = breakerUntilMs)
}

data class StreamRecoveryDecision(
    val recover: Boolean,
    val resumeSecond: Float,
    val reason: String,
    val nextState: StreamRecoveryState,
)

/**
 * @param isStreamError the error is HTML_5_PLAYER (code 5); every other code keeps its legacy handling
 * @param isOnlineYoutubeTrack the current item is an online (IFrame) track and the YouTube engine is active
 * @param castDriving a cast target (not this WebView) is driving playback
 * @param networkDownRecently network down or just back: the legacy transient-network path handles it
 * @param playedSeconds furthest second the WebView actually reported for this track (maxObserved/current)
 * @param durationSeconds track duration, 0 if unknown
 * @param stallSuspected the page reported the "buffer frozen at ~60 s" cap for this track: a reset cannot help
 * @param crossfadeActive an overlap crossfade / fade is in flight: recreating the WebView would corrupt it
 * @param nowMs wall clock, for the session breaker
 */
fun decideStreamRecovery(
    state: StreamRecoveryState,
    mediaId: String?,
    isStreamError: Boolean,
    isOnlineYoutubeTrack: Boolean,
    castDriving: Boolean,
    networkDownRecently: Boolean,
    playedSeconds: Float,
    durationSeconds: Float,
    stallSuspected: Boolean = false,
    crossfadeActive: Boolean = false,
    nowMs: Long = 0L,
): StreamRecoveryDecision {
    val base = if (state.mediaId == mediaId) state else state.forNewTrack().copy(mediaId = mediaId)
    val tripped = base.copy(breakerUntilMs = nowMs + STREAM_RECOVERY_BREAKER_MS)

    fun fallThrough(reason: String, next: StreamRecoveryState = base) =
        StreamRecoveryDecision(false, 0f, reason, next)

    if (mediaId.isNullOrEmpty()) return fallThrough("no-media")
    if (!isStreamError) return fallThrough("not-stream-error")
    if (!isOnlineYoutubeTrack) return fallThrough("not-online-youtube")
    if (castDriving) return fallThrough("cast-driving")
    if (networkDownRecently) return fallThrough("network-transient")
    // Error before the first frame: nothing to resume, the page's own cold-start rescue owns that case.
    if (playedSeconds <= 0f) return fallThrough("never-played")
    if (durationSeconds > 0f && playedSeconds >= durationSeconds - STREAM_RECOVERY_NEAR_END_SECONDS) {
        return fallThrough("near-end")
    }
    if (crossfadeActive) return fallThrough("crossfade-active")
    if (nowMs < base.breakerUntilMs) return fallThrough("session-breaker")
    // The page saw the cap: media stops at an absolute ~60 s for this session, a new WebView is flagged again.
    if (stallSuspected) return fallThrough("stall-suspected", tripped)

    var attempts = base.attempts
    if (attempts > 0 && playedSeconds - base.lastResumeSecond >= STREAM_RECOVERY_RECOVERED_AFTER_SECONDS) {
        attempts = 0 // the previous recovery worked: new incident, fresh budget
    }
    if (attempts >= STREAM_RECOVERY_MAX_ATTEMPTS) {
        // The recovery needed here did not hold: treat the session as blocked.
        return fallThrough(
            "budget-exhausted attempts=$attempts progress=${playedSeconds - base.lastResumeSecond}",
            tripped.copy(attempts = attempts),
        )
    }

    val resume = (playedSeconds - STREAM_RECOVERY_REWIND_SECONDS).coerceAtLeast(0f)
    return StreamRecoveryDecision(
        recover = true,
        resumeSecond = resume,
        reason = "recover attempt=${attempts + 1}/$STREAM_RECOVERY_MAX_ATTEMPTS",
        nextState = base.copy(attempts = attempts + 1, lastResumeSecond = resume),
    )
}
