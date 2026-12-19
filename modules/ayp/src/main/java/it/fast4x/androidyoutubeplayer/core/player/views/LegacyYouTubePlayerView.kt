package it.fast4x.androidyoutubeplayer.core.player.views

import android.content.Context
import android.graphics.Bitmap
import android.util.AttributeSet
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.annotation.LayoutRes
import it.fast4x.androidyoutubeplayer.core.player.PlayerConstants
import it.fast4x.androidyoutubeplayer.core.player.YouTubePlayer
import it.fast4x.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import it.fast4x.androidyoutubeplayer.core.player.listeners.FullscreenListener
import it.fast4x.androidyoutubeplayer.core.player.listeners.YouTubePlayerCallback
import it.fast4x.androidyoutubeplayer.core.player.listeners.YouTubePlayerListener
import it.fast4x.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import it.fast4x.androidyoutubeplayer.core.player.utils.NetworkObserver
import it.fast4x.androidyoutubeplayer.core.player.utils.PlaybackResumer

/**
 * Legacy internal implementation of YouTubePlayerView. The user facing YouTubePlayerView delegates
 * most of its actions to this one.
 */
internal class LegacyYouTubePlayerView(
  context: Context,
  //listener: FullscreenListener,
  attrs: AttributeSet? = null,
  defStyleAttr: Int = 0
) : SixteenByNineFrameLayout(context, attrs, defStyleAttr) {

  //constructor(context: Context) : this(context, FakeWebViewYouTubeListener, null, 0)
  constructor(context: Context) : this(context, null, 0)

  //internal val webViewYouTubePlayer = WebViewYouTubePlayer(context, listener)
  internal val webViewYouTubePlayer = WebViewYouTubePlayer(context)

  private val networkObserver = NetworkObserver(context.applicationContext)
  private val playbackResumer = PlaybackResumer()

  /**
   * Se true (default per retrocompatibilita') il PlaybackResumer interno reagisce
   * al ritorno della rete richiamando il video con loadOrCueVideo.
   * L'host (es. PlayerService) puo' disattivarlo quando gestisce la propria
   * policy di connettivita': il resumer interno parte con canLoad=false e,
   * senza lifecycle agganciato alla view, non puo' mai chiamare loadVideo,
   * quindi la ripresa dopo un'interruzione non avverrebbe mai.
   */
  internal var enableInternalPlaybackResume = true

  internal var isYouTubePlayerReady = false
  private var initialize = { }
  private val youTubePlayerCallbacks = mutableSetOf<YouTubePlayerCallback>()

  internal var canPlay = true
    private set

  /** True while a gesture that started on the iframe settings controls is being forwarded. */
  private var forwardingSettingsGesture = false

  /**
   * When a custom UI is layered above the WebView it normally consumes every touch. The only
   * exception is the settings gear / open settings menu rendered inside the YouTube iframe: a
   * gesture starting inside one of those rects is routed straight to the WebView, while every other
   * iframe control stays blocked behind the custom UI.
   */
  override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
    if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
      val insideSettings = childCount > 1 && isInsideSettingsHitRect(ev.x, ev.y)
      forwardingSettingsGesture = insideSettings
      if (!insideSettings) {
        webViewYouTubePlayer.revealSettingsGear()
      }
    }
    if (childCount > 1 && forwardingSettingsGesture) {
      dispatchToWebView(ev)
      if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
        forwardingSettingsGesture = false
      }
      return true
    }
    return super.dispatchTouchEvent(ev)
  }

  private fun isInsideSettingsHitRect(x: Float, y: Float): Boolean {
    val viewWidth = width.toFloat()
    val viewHeight = height.toFloat()
    if (viewWidth <= 0f || viewHeight <= 0f) return false
    val rects = webViewYouTubePlayer.settingsHitRects()
    for (rect in rects) {
      if (x >= rect.left * viewWidth && x <= rect.right * viewWidth &&
        y >= rect.top * viewHeight && y <= rect.bottom * viewHeight
      ) {
        return true
      }
    }
    return false
  }

  private fun dispatchToWebView(ev: MotionEvent): Boolean {
    val copy = MotionEvent.obtain(ev)
    try {
      copy.offsetLocation(
        -webViewYouTubePlayer.left.toFloat(),
        -webViewYouTubePlayer.top.toFloat()
      )
      return webViewYouTubePlayer.dispatchTouchEvent(copy)
    } finally {
      copy.recycle()
    }
  }

  init {
    addView(
      webViewYouTubePlayer,
      LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    )
    webViewYouTubePlayer.addListener(playbackResumer)

    // stop playing if the user loads a video but then leaves the app before the video starts playing.
    webViewYouTubePlayer.addListener(object : AbstractYouTubePlayerListener() {
      override fun onStateChange(youTubePlayer: YouTubePlayer, state: PlayerConstants.PlayerState) {
        if (state == PlayerConstants.PlayerState.PLAYING && !isEligibleForPlayback()) {
          youTubePlayer.pause()
        }
      }
    })

    webViewYouTubePlayer.addListener(object : AbstractYouTubePlayerListener() {
      override fun onReady(youTubePlayer: YouTubePlayer) {
        isYouTubePlayerReady = true

        youTubePlayerCallbacks.forEach { it.onYouTubePlayer(youTubePlayer) }
        youTubePlayerCallbacks.clear()

        youTubePlayer.removeListener(this)
      }
    })

    networkObserver.listeners.add(object : NetworkObserver.Listener {
      override fun onNetworkAvailable() {
        if (!isYouTubePlayerReady) {
          initialize()
        }
        else if (enableInternalPlaybackResume) {
          playbackResumer.resume(webViewYouTubePlayer.youtubePlayer)
        }
      }

      override fun onNetworkUnavailable() { }
    })
  }

  /**
   * Initialize the player. You must call this method before using the player.
   * @param youTubePlayerListener listener for player events
   * @param handleNetworkEvents if set to true a broadcast receiver will be registered and network events will be handled automatically.
   * If set to false, you should handle network events with your own broadcast receiver.
   * @param playerOptions customizable options for the embedded video player, can be null.
   * @param videoId optional, used to load a video right after initialization.
   */
  fun initialize(
    youTubePlayerListener: YouTubePlayerListener,
    handleNetworkEvents: Boolean,
    playerOptions: IFramePlayerOptions,
    videoId: String?
  ) {
    if (isYouTubePlayerReady) {
      throw IllegalStateException("This YouTubePlayerView has already been initialized.")
    }

    if (handleNetworkEvents) {
      networkObserver.observeNetwork()
    }

    initialize = {
      webViewYouTubePlayer.initialize({ it.addListener(youTubePlayerListener) }, playerOptions, videoId)
    }

    if (!handleNetworkEvents) {
      initialize()
    }
  }

  /**
   * Initialize the player.
   * @param playerOptions customizable options for the embedded video player.
   *
   * @see LegacyYouTubePlayerView.initialize
   */
  fun initialize(youTubePlayerListener: YouTubePlayerListener, handleNetworkEvents: Boolean, playerOptions: IFramePlayerOptions) =
    initialize(youTubePlayerListener, handleNetworkEvents, playerOptions, null)

  /**
   * Initialize the player.
   * @param handleNetworkEvents if set to true a broadcast receiver will be registered and network events will be handled automatically.
   * If set to false, you should handle network events with your own broadcast receiver.
   *
   * @see LegacyYouTubePlayerView.initialize
   */
  fun initialize(youTubePlayerListener: YouTubePlayerListener, handleNetworkEvents: Boolean) =
    initialize(youTubePlayerListener, handleNetworkEvents, IFramePlayerOptions.getDefault(context))

  /**
   * Initialize the player. Network events are automatically handled by the player.
   * @param youTubePlayerListener listener for player events
   *
   * @see LegacyYouTubePlayerView.initialize
   */
  fun initialize(youTubePlayerListener: YouTubePlayerListener) = initialize(youTubePlayerListener, true)

  /**
   * @param youTubePlayerCallback A callback that will be called when the YouTubePlayer is ready.
   * If the player is ready when the function is called, the callback is called immediately.
   * This function is called only once.
   */
  fun getYouTubePlayerWhenReady(youTubePlayerCallback: YouTubePlayerCallback) {
    if (isYouTubePlayerReady) {
      youTubePlayerCallback.onYouTubePlayer(webViewYouTubePlayer.youtubePlayer)
    }
    else {
      youTubePlayerCallbacks.add(youTubePlayerCallback)
    }
  }

  /**
   * Use this method to replace the default Ui of the player with a custom Ui.
   *
   * You will be responsible to manage the custom Ui from your application,
   * the default controller obtained through [LegacyYouTubePlayerView.getPlayerUiController] won't be available anymore.
   * @param layoutId the ID of the layout defining the custom Ui.
   * @return The inflated View
   */
  fun inflateCustomPlayerUi(@LayoutRes layoutId: Int): View {
    removeViews(1, childCount - 1)
    return View.inflate(context, layoutId, this)
  }

  fun setCustomPlayerUi(view: View) {
    removeViews(1, childCount - 1)
    addView(view)
  }

  /**
   * Call this method before destroying the host Fragment/Activity, or register this View as an observer of its host lifecycle
   */
  fun release() {
    networkObserver.destroy()
    removeView(webViewYouTubePlayer)
    webViewYouTubePlayer.removeAllViews()
    webViewYouTubePlayer.destroy()
  }

  internal fun onResume() {
    playbackResumer.onLifecycleResume()
    canPlay = true
  }

  internal fun onStop() {
    webViewYouTubePlayer.resumeTimers()
    webViewYouTubePlayer.youtubePlayer.pause()
    playbackResumer.onLifecycleStop()
    canPlay = false
  }

  /**
   * Checks whether the player is in an eligible state for playback in
   * respect of the {@link WebViewYouTubePlayer#isBackgroundPlaybackEnabled}
   * property.
   */
  internal fun isEligibleForPlayback(): Boolean {
    return canPlay || webViewYouTubePlayer.isBackgroundPlaybackEnabled
  }

  /**
   * Don't use this method if you want to publish your app on the PlayStore. Background playback is against YouTube terms of service.
   */
  fun enableBackgroundPlayback(enable: Boolean) {
    webViewYouTubePlayer.isBackgroundPlaybackEnabled = enable
  }

  /**
   * Imposta un'immagine di anteprima pre-elaborata (Bitmap) per la WebView.
   * Il caricamento e la decodifica dell'immagine sono delegati all'applicazione.
   */
  fun setCustomVideoPoster(bitmap: Bitmap?) {
    Log.d("LegacyYouTubePlayerView", "setCustomVideoPoster called with bitmap: $bitmap")
    webViewYouTubePlayer.setCustomVideoPoster(bitmap)
  }

}
