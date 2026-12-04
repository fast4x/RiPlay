package it.fast4x.riplay.services.playback.common

/**
 * "Stream blocked" error state: YouTube stopped serving media for this session and in-page + service recovery are
 * exhausted. The service publishes ERROR + a user-visible [PlayerState.errorMessage] (with a Retry action in the UI).
 *
 * The IFrame keeps emitting BUFFERING/PAUSED/UNSTARTED after we pause it (empty buffer at the ~60 s cap); those
 * must not overwrite the error (they re-showed a permanent spinner). Only PLAYING (real progress) or a track change
 * clears it.
 *
 * Pure logic, no Android dependency.
 */
fun keepStreamBlockedError(current: PlayerState, incoming: PlaybackState): Boolean =
    current.playbackState == PlaybackState.ERROR &&
        current.errorMessage != null &&
        incoming != PlaybackState.PLAYING &&
        incoming != PlaybackState.ENDED
