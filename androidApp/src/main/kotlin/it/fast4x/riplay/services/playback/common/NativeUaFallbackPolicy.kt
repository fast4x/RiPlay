package it.fast4x.riplay.services.playback.common

/**
 * Per-video fallback from the native WebView UA to the legacy forced desktop UA.
 *
 * The native UA is the default (it avoids the YouTube stream-protection gate, see notes/fix-plan.md Phase 1), but
 * the forced Windows UA may have been added to cure embed errors (101/150/153). If a video fails with one of those
 * while the native UA is active, retry it ONCE with the desktop UA; if that also fails, the normal
 * unplayable-track handling applies. The fallback is per video: it is cleared as soon as another video is played.
 *
 * Pure logic, no Android dependency.
 */
data class NativeUaFallbackState(
    /** Video currently being played with the desktop UA because the native UA hit an embed error, or null. */
    val fallbackVideoId: String? = null,
    /** Videos already retried (so a second embed error with the desktop UA falls through to the legacy path). */
    val retriedVideoIds: Set<String> = emptySet(),
)

data class NativeUaFallbackDecision(
    val switchToDesktop: Boolean,
    val nextState: NativeUaFallbackState,
    val reason: String,
)

fun decideNativeUaFallback(
    state: NativeUaFallbackState,
    nativeUaActive: Boolean,
    isEmbedError: Boolean,
    mediaId: String?,
    isOnlineYoutubeTrack: Boolean,
): NativeUaFallbackDecision {
    if (!isEmbedError || mediaId == null || !isOnlineYoutubeTrack)
        return NativeUaFallbackDecision(false, state, "not-applicable")
    if (!nativeUaActive)
        return NativeUaFallbackDecision(false, state, "desktop-ua-already-active")
    if (mediaId in state.retriedVideoIds)
        return NativeUaFallbackDecision(false, state, "already-retried")
    return NativeUaFallbackDecision(
        true,
        state.copy(
            fallbackVideoId = mediaId,
            retriedVideoIds = (state.retriedVideoIds + mediaId).toList().takeLast(MAX_REMEMBERED).toSet(),
        ),
        "embed-error-native-ua",
    )
}

private const val MAX_REMEMBERED = 50
