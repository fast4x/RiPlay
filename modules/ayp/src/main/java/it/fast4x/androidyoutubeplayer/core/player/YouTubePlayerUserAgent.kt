package it.fast4x.androidyoutubeplayer.core.player

/**
 * User-Agent policy of the IFrame WebView.
 *
 * The app default is now [Mode.NATIVE] (the genuine Android WebView UA); [Mode.FORCED_DESKTOP] is the "Windows NT
 * 10.0 / Chrome 134" UA the module forced since v0.7.91, kept as setting-level rollback and as per-video fallback on
 * embed errors. Android A/B (2026-12-03, WebView 124, N=10/arm): forced UA 4/10 gated, native 0/10 (notes/fix-plan.md).
 *
 * Original reasons for caution (history; the Android A/B above is what justified flipping the default):
 *  - Lab evidence (desktop Chrome 158, anonymous sessions, 2026-12-03): sessions claiming an Android UA were never
 *    flagged by YouTube's server-side stream protection in the first seconds (0/60), sessions claiming Windows or
 *    Linux desktop were flagged about half of the time (then media stops at ~60 s -> IFrame error 5).
 *  - But that was desktop Chrome pretending to be Android, not a real WebView (different TLS/JS fingerprint, no
 *    x-requested-with, client hints emptied rather than absent); another harness saw no UA effect (2/6 vs 3/6);
 *    an Android log from Nov 3 with the forced UA played full songs, so the UA is at most a trigger.
 *  - The forced UA was introduced by commit 71b655aa6 without a stated rationale; notes/music-player-40s-
 *    playback-stall.md warns that it may have been added to cure embed error 150, so removing it may re-break
 *    embeds. Not tested: embed-restricted / age-gated videos (errors 101/150/152/153), video content mode.
 *
 * Read when a [it.fast4x.androidyoutubeplayer.core.player.views.WebViewYouTubePlayer] is created, so changing
 * it requires re-creating the WebView (the app restarts the PlayerService after changing the setting).
 */
object YouTubePlayerUserAgent {

  enum class Mode {
    /** Historical behaviour (rollback/fallback): forced desktop Windows / Chrome 134 UA. */
    FORCED_DESKTOP,

    /** Default: do not override, the WebView sends the genuine Android UA of the installed WebView. */
    NATIVE,
  }

  const val FORCED_DESKTOP_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

  @Volatile
  var mode: Mode = Mode.NATIVE

  /** The UA to force on the WebView for [mode], or null when the native UA must be left untouched. */
  fun overrideFor(mode: Mode): String? = when (mode) {
    Mode.FORCED_DESKTOP -> FORCED_DESKTOP_UA
    Mode.NATIVE -> null
  }
}
