package it.fast4x.androidyoutubeplayer.core.player

/**
 * Preferred playback quality of the IFrame player (experimental, unofficial).
 *
 * The official IFrame API no longer lets the host choose the quality (`setPlaybackQuality` is deprecated and
 * `vq` has no effect). What still works is YouTube's own quality memory: the embed player reads the
 * `yt-player-quality` key from the localStorage of its own origin (`www.youtube.com`) when it picks the first
 * stream and uses it as the preferred quality (it is a *preference*: YouTube can still cap it by player size,
 * network and experiments).
 *
 * Verified on the live embed player (player_embed_es6_tcl, 2026-12): the player writes
 * `g.rd("yt-player-quality", {quality: <height>, previousQuality: ...}, 31104E3)` and reads it through `Jd()`,
 * which maps quality names to pixel heights (tiny 144 ... highres 4320) and discards entries whose `creation`
 * is older than 30 days. The storage helper wraps the value as `{data, expiration, creation}` (see
 * [localStoragePresetJson]).
 *
 * The key lives in the `www.youtube.com` origin (the iframe origin). The wrapper page cannot write it directly:
 * making the wrapper itself `www.youtube.com` (same origin) made YouTube stop initializing the embed player
 * (device test 2026-12-09), so the wrapper stays on `youtube.com` and the key is seeded by a temporary
 * document loaded with base URL `https://www.youtube.com` in the same WebView before the player page.
 * localStorage is per-origin and persistent in the WebView profile, so the iframe reads the seeded value.
 *
 * Read when a [it.fast4x.androidyoutubeplayer.core.player.views.WebViewYouTubePlayer] is created, so changing
 * it requires re-creating the WebView (the app restarts the PlayerService after changing the setting).
 */
object YouTubePlayerVideoQuality {

  /** Quality levels of the IFrame player, with the pixel height used by YouTube's quality memory. */
  enum class Mode(val height: Int?, val youtubeName: String?) {
    /** Do not preset anything: YouTube's automatic selection (the key is removed). */
    AUTO(null, null),
    P144(144, "tiny"),
    P240(240, "small"),
    P360(360, "medium"),
    P480(480, "large"),
    P720(720, "hd720"),
    P1080(1080, "hd1080"),
    P1440(1440, "hd1440"),
    P2160(2160, "hd2160"),
  }

  /**
   * Preferred quality written into YouTube's quality memory before the embed loads. Set from the app
   * settings (`AppSettings.youtubeVideoQuality`) right before the WebView is created; [Mode.AUTO] leaves
   * the choice to YouTube.
   */
  @Volatile
  var preferred: Mode = Mode.AUTO

  /** Validity used by YouTube's own writes (`g.rd(..., 31104E3)`): 360 days. */
  const val PRESET_TTL_MILLIS: Long = 31_104_000_000L

  /** Height in pixels to preset in the page localStorage, or null when the quality must stay automatic. */
  fun presetHeight(): Int? = preferred.height

  /**
   * The JavaScript object literal that the page must `JSON.stringify` into `localStorage["yt-player-quality"]`.
   *
   * YouTube's storage helper stores `{data, expiration, creation}`, where `data` is the stringified
   * `{quality, previousQuality}` object; `Jd()` reads `data.quality` (pixel height) and ignores entries whose
   * `creation` is older than 30 days. As in YouTube's own writes, `expiration` is an absolute epoch in ms.
   * Returns the JS literal `null` for [Mode.AUTO].
   */
  fun localStoragePresetJs(height: Int?, nowMillis: Long = System.currentTimeMillis()): String {
    if (height == null) return "null"
    val data = "{\"quality\":$height,\"previousQuality\":$height}"
    return "{\"data\":${jsString(data)},\"expiration\":${nowMillis + PRESET_TTL_MILLIS},\"creation\":$nowMillis}"
  }

  private fun jsString(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}
