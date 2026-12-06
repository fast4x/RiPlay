package it.fast4x.androidyoutubeplayer.core.player.listeners

import it.fast4x.androidyoutubeplayer.core.player.PlayerConstants
import it.fast4x.androidyoutubeplayer.core.player.YouTubePlayer

interface YouTubePlayerListener {
  /**
   * Called when the player is ready to play videos. You should start using with the player only after this method is called.
   * @param youTubePlayer The [YouTubePlayer] object.
   */
  fun onReady(youTubePlayer: YouTubePlayer)

  /**
   * Called every time the state of the player changes. Check [PlayerConstants.PlayerState] to see all the possible states.
   * @param state a state from [PlayerConstants.PlayerState]
   */
  fun onStateChange(youTubePlayer: YouTubePlayer, state: PlayerConstants.PlayerState)

  /**
   * Called every time the quality of the playback changes. Check [PlayerConstants.PlaybackQuality] to see all the possible values.
   * @param playbackQuality a state from [PlayerConstants.PlaybackQuality]
   */
  fun onPlaybackQualityChange(
    youTubePlayer: YouTubePlayer,
    playbackQuality: PlayerConstants.PlaybackQuality
  )

  /**
   * Called every time the speed of the playback changes. Check [PlayerConstants.PlaybackRate] to see all the possible values.
   * @param playbackRate a state from [PlayerConstants.PlaybackRate]
   */
  fun onPlaybackRateChange(youTubePlayer: YouTubePlayer, playbackRate: PlayerConstants.PlaybackRate)

  /**
   * Called when an error occurs in the player. Check [PlayerConstants.PlayerError] to see all the possible values.
   * @param error a state from [PlayerConstants.PlayerError]
   */
  fun onError(youTubePlayer: YouTubePlayer, error: PlayerConstants.PlayerError)

  /**
   * Called periodically by the player, the argument is the number of seconds that have been played.
   * @param second current second of the playback
   */
  fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float)

  /** A clock sample paired with the ID read from the same active iframe. */
  fun onTaggedCurrentSecond(youTubePlayer: YouTubePlayer, videoId: String, second: Float) {
    onCurrentSecond(youTubePlayer, second)
  }

  /** Keep existing listeners source-compatible; identity-aware listeners may reject stale data. */
  fun onTaggedVideoDuration(youTubePlayer: YouTubePlayer, videoId: String, duration: Float) {
    onVideoDuration(youTubePlayer, duration)
  }

  /**
   * Called when the total duration of the video is loaded. <br></br><br></br>
   * Note that getDuration() will return 0 until the video's metadata is loaded, which normally happens just after the video starts playing.
   * @param duration total duration of the video
   */
  fun onVideoDuration(youTubePlayer: YouTubePlayer, duration: Float)

  /**
   * Called periodically by the player, the argument is the percentage of the video that has been buffered.
   * @param loadedFraction a number between 0 and 1 that represents the percentage of the video that has been buffered.
   */
  fun onVideoLoadedFraction(youTubePlayer: YouTubePlayer, loadedFraction: Float)

  /**
   * Called when the id of the current video is loaded
   * @param videoId the id of the video being played
   */
  fun onVideoId(youTubePlayer: YouTubePlayer, videoId: String)

  fun onApiChange(youTubePlayer: YouTubePlayer)

  fun onVolumeChange(youTubePlayer: YouTubePlayer, volume: Int)

  /**
   * Called (at most once per load) when the page detects that the media buffer stopped growing at the ~60 s
   * horizon while playback keeps advancing: the signature of a YouTube "stream protection" session that will end
   * with IFrame error 5 shortly after. Diagnostic only; has a default empty body so existing listeners compile.
   * @param videoId id of the video being played
   * @param currentSecond playback position when detected
   * @param bufferedEndSecond end of the buffered range (loadedFraction * duration)
   */
  fun onStreamStall(youTubePlayer: YouTubePlayer, videoId: String, currentSecond: Float, bufferedEndSecond: Float) {}

}
