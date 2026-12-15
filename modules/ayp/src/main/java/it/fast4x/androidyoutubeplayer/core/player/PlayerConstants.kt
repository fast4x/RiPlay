package it.fast4x.androidyoutubeplayer.core.player

class PlayerConstants {

  enum class PlayerState {
    UNKNOWN, UNSTARTED, ENDED, PLAYING, PAUSED, BUFFERING, VIDEO_CUED
  }

  enum class PlaybackQuality {
    UNKNOWN, TINY, SMALL, MEDIUM, LARGE, HD720, HD1080, HD1440, HD2160, HD2880, HD4320, HIGH_RES, DEFAULT
  }

  enum class PlayerError {
    UNKNOWN,
    INVALID_PARAMETER_IN_REQUEST,
    HTML_5_PLAYER,
    VIDEO_NOT_FOUND,
    VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER,
    REQUEST_MISSING_HTTP_REFERER;

    val code: Int
      get() = when (this) {
        UNKNOWN -> 0
        INVALID_PARAMETER_IN_REQUEST -> 2
        HTML_5_PLAYER -> 5
        VIDEO_NOT_FOUND -> 100
        VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER -> 101
        REQUEST_MISSING_HTTP_REFERER -> 153
      }

  }



  enum class PlaybackRate {
    UNKNOWN, RATE_0_25, RATE_0_5, RATE_0_75, RATE_1, RATE_1_25, RATE_1_5, RATE_1_75, RATE_2
  }
}

fun PlayerConstants.PlaybackRate.toFloat(): Float {
  return when (this) {
    PlayerConstants.PlaybackRate.UNKNOWN -> 1f
    PlayerConstants.PlaybackRate.RATE_0_25 -> 0.25f
    PlayerConstants.PlaybackRate.RATE_0_5 -> 0.5f
    PlayerConstants.PlaybackRate.RATE_0_75 -> 0.75f
    PlayerConstants.PlaybackRate.RATE_1 -> 1f
    PlayerConstants.PlaybackRate.RATE_1_25 -> 1.25f
    PlayerConstants.PlaybackRate.RATE_1_5 -> 1.5f
    PlayerConstants.PlaybackRate.RATE_1_75 -> 1.75f
    PlayerConstants.PlaybackRate.RATE_2 -> 2f
  }
}