package it.fast4x.riplay.services.playback.common

import androidx.media3.common.MediaItem
import it.fast4x.riplay.enums.LoadPhase
import it.fast4x.riplay.enums.QueueLoopType

data class PlayerState(
    val playbackState: PlaybackState = PlaybackState.PAUSED,
    val mediaInfo: MediaInfo? = null,
    val settings: PlayerSettings = PlayerSettings(),
    val errorMessage: String? = null,
    val loadPending: LoadPhase = LoadPhase.NONE,
    val loadPendingSince: Long = 0L,
    val loadPendingLastActivity: Long = 0L,
) {
    val isPlaying: Boolean
        get() = playbackState == PlaybackState.PLAYING

    fun withMediaTransition(
        mediaItem: MediaItem,
        queueIndex: Int,
        queueSize: Int,
    ): PlayerState = copy(
        mediaInfo = MediaInfo(
            mediaItem = mediaItem,
            queueIndex = queueIndex,
            queueSize = queueSize,
        ),
        errorMessage = null,
    )

    fun withDatabaseMediaItemIfCurrent(
        currentMediaId: String?,
        databaseMediaItem: MediaItem,
        queueIndex: Int,
        queueSize: Int,
    ): PlayerState = if (currentMediaId == databaseMediaItem.mediaId) {
        withMediaTransition(
            mediaItem = databaseMediaItem,
            queueIndex = queueIndex,
            queueSize = queueSize,
        )
    } else {
        this
    }
}

data class PlayerSettings(
    val shuffleModeEnabled: Boolean = false,
    val repeatMode: QueueLoopType = QueueLoopType.Default,
    val playbackSpeed: Float = 1.0f
)

data class MediaInfo(
    val mediaItem: MediaItem,
    val queueIndex: Int = 0,
    val queueSize: Int = 0,
)

/**
 * Formato audio effettivo consegnato dal renderer di ExoPlayer per la sorgente
 * in riproduzione (file locale o URL diretto). Usato da Stats for nerds.
 */
data class SourceAudioFormatInfo(
    val mimeType: String? = null,
    val bitrate: Int? = null,
    val sampleRate: Int? = null,
    val channelCount: Int? = null,
    val isHiRes: Boolean = false,
)

enum class PlaybackState {
    IDLE,
    UNSTARTED,
    BUFFERING,
    PLAYING,
    PAUSED,
    ENDED,
    ERROR
}