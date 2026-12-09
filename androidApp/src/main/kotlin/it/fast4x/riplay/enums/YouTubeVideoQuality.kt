package it.fast4x.riplay.enums

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import it.fast4x.androidyoutubeplayer.core.player.YouTubePlayerVideoQuality
import it.fast4x.riplay.R

/**
 * Preferred quality of the YouTube IFrame player (online engine).
 *
 * The official API can no longer force the quality, so this value is written into YouTube's own quality
 * memory (`yt-player-quality`) before the embed loads (see AYP `YouTubePlayerVideoQuality`). YouTube treats
 * it as a *preference*: it can still pick a different quality depending on player size, network and
 * experiments. [Auto] removes the memory and leaves the choice to YouTube.
 */
enum class YouTubeVideoQuality {
    Auto,
    P144,
    P240,
    P360,
    P480,
    P720,
    P1080,
    P1440,
    P2160;

    val height: Int?
        get() = when (this) {
            Auto -> null
            P144 -> 144
            P240 -> 240
            P360 -> 360
            P480 -> 480
            P720 -> 720
            P1080 -> 1080
            P1440 -> 1440
            P2160 -> 2160
        }

    val displayName: String
        @Composable
        get() = when (this) {
            Auto -> stringResource(R.string.youtube_video_quality_auto)
            else -> "${height}p"
        }

    /** Maps the app setting to the AYP player mode (which carries the exact YouTube quality height). */
    fun toPlayerMode(): YouTubePlayerVideoQuality.Mode = when (this) {
        Auto -> YouTubePlayerVideoQuality.Mode.AUTO
        P144 -> YouTubePlayerVideoQuality.Mode.P144
        P240 -> YouTubePlayerVideoQuality.Mode.P240
        P360 -> YouTubePlayerVideoQuality.Mode.P360
        P480 -> YouTubePlayerVideoQuality.Mode.P480
        P720 -> YouTubePlayerVideoQuality.Mode.P720
        P1080 -> YouTubePlayerVideoQuality.Mode.P1080
        P1440 -> YouTubePlayerVideoQuality.Mode.P1440
        P2160 -> YouTubePlayerVideoQuality.Mode.P2160
    }
}
