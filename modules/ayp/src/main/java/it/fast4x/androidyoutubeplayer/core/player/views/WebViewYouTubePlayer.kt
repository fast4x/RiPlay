package it.fast4x.androidyoutubeplayer.core.player.views

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.util.Log
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.GuardedBy
import androidx.annotation.VisibleForTesting
import androidx.core.graphics.createBitmap
import it.fast4x.androidyoutubeplayer.R
import it.fast4x.androidyoutubeplayer.core.player.BooleanProvider
import it.fast4x.androidyoutubeplayer.core.player.PlayerConstants
import it.fast4x.androidyoutubeplayer.core.player.YouTubePlayer
import it.fast4x.androidyoutubeplayer.core.player.YouTubePlayerBridge
import it.fast4x.androidyoutubeplayer.core.player.YouTubePlayerCallbacks
import it.fast4x.androidyoutubeplayer.core.player.YouTubePlayerUserAgent
import it.fast4x.androidyoutubeplayer.core.player.YouTubePlayerVideoQuality
import it.fast4x.androidyoutubeplayer.core.player.listeners.YouTubePlayerListener
import it.fast4x.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import it.fast4x.androidyoutubeplayer.core.player.toFloat
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader


private class YouTubePlayerImpl(
  private val webView: WebView,
  private val callbacks: YouTubePlayerCallbacks
) : YouTubePlayer {
  private val mainThread: Handler = Handler(Looper.getMainLooper())

  private val lock = Any()
  @GuardedBy("lock")
  private val listeners = mutableSetOf<YouTubePlayerListener>()

  override fun loadVideo(videoId: String, startSeconds: Float) {
    //println("YT-BRIDGE loadVideo id=$videoId start=$startSeconds")
    webView.invoke("loadVideo", videoId, startSeconds)
  }
  override fun cueVideo(videoId: String, startSeconds: Float) = webView.invoke("cueVideo", videoId, startSeconds)
  override fun preloadVideo(videoId: String, startSeconds: Float) = webView.invoke("preloadVideo", videoId, startSeconds)
  override fun startCrossfade(nextVideoId: String, durationMs: Int) = webView.invoke("startCrossfade", nextVideoId, durationMs)
  override fun suspendStreamRecoveryFor(videoId: String) = webView.invoke("suspendStreamRecoveryFor", videoId)
  override fun play() = webView.invoke("playVideo")
  override fun pause() {
//    val caller = Exception().stackTraceToString()
//      .lineSequence()
//      .filter { "it.fast4x" in it }      // solo i frame dell'app: i framework spariscono
//      .take(5)
//      .joinToString(" | ")
//    println("YT-BRIDGE pauseVideo by: $caller")
    webView.invoke("pauseVideo")
  }
  override fun nextVideo() = webView.invoke("nextVideo")
  override fun previousVideo() = webView.invoke("previousVideo")
  override fun playVideoAt(index: Int) = webView.invoke("playVideoAt", index)
  override fun setLoop(loop: Boolean) = webView.invoke("setLoop", loop)
  override fun setShuffle(shuffle: Boolean) = webView.invoke("setShuffle", shuffle)
  override fun mute() = webView.invoke("mute")
  override fun unMute() = webView.invoke("unMute")
  override fun isMutedAsync(callback: BooleanProvider) {
    val requestId = callbacks.registerBooleanCallback(callback)
    webView.invoke("getMuteValue", requestId)
  }

  override fun getVolume() {
    webView.invoke("sendCurrentVolume")
  }
  override fun setVolume(volumePercent: Int) {
    require(volumePercent in 0..100) { "Volume must be between 0 and 100" }
    webView.invoke("setVolume", volumePercent)
  }
  override fun seekTo(time: Float) {
    //println("YT-BRIDGE seekTo($time) — stack:  ${Exception()}")
    webView.invoke("seekTo", time)
  }
  override fun setPlaybackRate(playbackRate: PlayerConstants.PlaybackRate) = webView.invoke("setPlaybackRate", playbackRate.toFloat())
  override fun addListener(listener: YouTubePlayerListener) = synchronized(lock) { listeners.add(listener) }
  override fun removeListener(listener: YouTubePlayerListener) = synchronized(lock) { listeners.remove(listener) }

  fun getListeners(): Collection<YouTubePlayerListener> = synchronized(lock) { listeners.toList() }

  fun release() {
    synchronized(lock) { listeners.clear() }
    mainThread.removeCallbacksAndMessages(null)
  }

  private fun WebView.invoke(function: String, vararg args: Any) {
    val stringArgs = args.map {
      if (it is String) {
        "'$it'"
      }
      else {
        it.toString()
      }
    }
    mainThread.post { evaluateJavascript("$function(${stringArgs.joinToString(",")})", null) }
  }
}


/**
 * WebView implementation of [YouTubePlayer]. The player runs inside the WebView, using the IFrame Player API.
 */
internal class WebViewYouTubePlayer (
  context: Context,
  attrs: AttributeSet? = null,
  defStyleAttr: Int = 0
) : WebView(context, attrs, defStyleAttr), YouTubePlayerBridge.YouTubePlayerBridgeCallbacks {

  private companion object {
    /** Origine dell'iframe creato dal widget: l'unica dove vive `yt-player-quality`. */
    const val SEED_ORIGIN = "https://www.youtube.com"
    const val SEED_HTML = "<!doctype html><html><body></body></html>"
    const val SEED_TIMEOUT_MS = 1500L
  }

  private val youTubePlayerCallbacks = YouTubePlayerCallbacks()
  private val _youTubePlayer = YouTubePlayerImpl(this, youTubePlayerCallbacks)
  internal val youtubePlayer: YouTubePlayer get() = _youTubePlayer

  private lateinit var youTubePlayerInitListener: (YouTubePlayer) -> Unit

  internal var isBackgroundPlaybackEnabled = false

  private val youTubePlayerBridge = YouTubePlayerBridge(this)

  private var base64Logo: String? = null

  internal fun initialize(initListener: (YouTubePlayer) -> Unit, playerOptions: IFramePlayerOptions?, videoId: String?) {
    youTubePlayerInitListener = initListener
    initWebView(playerOptions ?: IFramePlayerOptions.getDefault(context), videoId)
  }

  override val listeners: Collection<YouTubePlayerListener> get() = _youTubePlayer.getListeners()
  override fun getInstance(): YouTubePlayer = _youTubePlayer
  override fun onYouTubeIFrameAPIReady() {
    // Dice alla webview di iniettare la stringa Base64 del logo nel div CSS
    injectLogoIntoWebDOM()

    youTubePlayerInitListener(_youTubePlayer)
  }
  fun addListener(listener: YouTubePlayerListener) = _youTubePlayer.addListener(listener)
  fun removeListener(listener: YouTubePlayerListener) = _youTubePlayer.removeListener(listener)

  override fun destroy() {
    _youTubePlayer.release()
    super.destroy()
  }

  @SuppressLint("SetJavaScriptEnabled")
  private fun initWebView(playerOptions: IFramePlayerOptions, videoId: String?) {

    // Configurazione hardware e reattività della View Android
    setLayerType(LAYER_TYPE_HARDWARE, null)
    isSoundEffectsEnabled = false
    isHapticFeedbackEnabled = false

    // Configurazione del motore Chromium (WebSettings)
    settings.apply {
      javaScriptEnabled = true
      domStorageEnabled = true
      mediaPlaybackRequiresUserGesture = false
      cacheMode = WebSettings.LOAD_DEFAULT // Ottimizzazione aggressiva della cache

      // UA: di default invariato (desktop Windows/Chrome 134 forzato); quello nativo Android e' un'opzione
      // sperimentale. Vedi YouTubePlayerUserAgent per le evidenze di laboratorio e i loro limiti.
      val uaMode = YouTubePlayerUserAgent.mode
      YouTubePlayerUserAgent.overrideFor(uaMode)?.let { userAgentString = it }
      // Diagnostica: modalita' e UA effettivo (nessun dato personale, nessun cookie/token)
      Log.i("AYP-UA", "WebView user agent mode=$uaMode ua=${userAgentString}")

    }

    // Registrazione dei Bridge (Prima del caricamento della pagina!)
    addJavascriptInterface(youTubePlayerBridge, "YouTubePlayerBridge")
    addJavascriptInterface(youTubePlayerCallbacks, "YouTubePlayerCallbacks")

    // Configurazione snella del client grafico
    webChromeClient = object : WebChromeClient() {
      override fun getDefaultVideoPoster(): Bitmap? {
        // Restituisce SEMPRE un pixel trasparente. La cover vera la gestisce il DOM HTML
        return try {
            createBitmap(1, 1).apply {
            eraseColor(android.graphics.Color.TRANSPARENT)
          }
        } catch (e: Exception) { super.getDefaultVideoPoster() }
      }

      // Diagnostica qualita' (sperimentale): solo le righe marcate, per non inondare logcat con
      // i molti console.log gia' presenti nella pagina.
      override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
        val message = consoleMessage.message()
        if (message.contains("[AYP-QUALITY]")) {
          Log.i("AYP-QUALITY", "js: $message")
          return true
        }
        return super.onConsoleMessage(consoleMessage)
      }
    }

    // videoId: quando c'è, va QUOTATO come stringa JS; quando manca, è undefined JS vero
    val injectedVideoId = if (videoId != null) { "'$videoId'" } else { "undefined" } //videoId?.takeIf { it.isNotBlank() }?.let { "'$it'" } ?: "undefined"
    val injectedPlayerVars = playerOptions.toString()

    //println("AYPFORK-initWebView videoId originale=$videoId videoId=$injectedVideoId playerVars=$injectedPlayerVars")

    // Generazione e Iniezione dell'HTML
    val htmlPage = readHTMLFromUTF8File(resources.openRawResource(R.raw.ayp_youtube_player))
      .replace("<<injectedVideoId>>", injectedVideoId)
      .replace("<<injectedPlayerVars>>", injectedPlayerVars)

    // Caricamento definitivo impostando l'Origin corretto per bypassare le restrizioni CORS sui codec audio.
    // Deve restare youtube.com: con la pagina wrapper su www.youtube.com (origine dell'iframe) YouTube non
    // inizializza più il player embed (test device 2026-12-09).
    val baseUrl = playerOptions.getOrigin()
    Log.i(
      "AYP-QUALITY",
      "initWebView baseUrl=$baseUrl origin=${playerOptions.getOrigin()} " +
        "uaMode=${YouTubePlayerUserAgent.mode} qualityMode=${YouTubePlayerVideoQuality.preferred} " +
        "presetHeight=${YouTubePlayerVideoQuality.presetHeight()} videoId=$videoId"
    )
    // La memoria qualità dell'embed vive nell'origine www.youtube.com: la si semina in un documento
    // temporaneo con quel base URL (stessa WebView, stesso profilo) e SOLO DOPO si carica la pagina
    // del player sull'origine storica youtube.com.
    seedEmbedQualityMemory(baseUrl, htmlPage)
  }

  /**
   * Scrive (o rimuove) `localStorage["yt-player-quality"]` per l'origine `www.youtube.com`, cioè quella
   * dell'iframe embed, prima di caricare la pagina del player.
   *
   * localStorage è per-origine e persistente nel profilo della WebView: il documento temporaneo caricato
   * con base URL `https://www.youtube.com` scrive esattamente il bucket che l'iframe leggerà alla scelta
   * del primo stream. Se la semina non riesce (timeout) la pagina del player viene caricata comunque.
   */
  private fun seedEmbedQualityMemory(baseUrl: String, htmlPage: String) {
    val height = YouTubePlayerVideoQuality.presetHeight()
    val preset = YouTubePlayerVideoQuality.localStoragePresetJs(height)
    val js = if (height == null) {
      "localStorage.removeItem('yt-player-quality'); localStorage.getItem('yt-player-quality');"
    } else {
      "localStorage.setItem('yt-player-quality', JSON.stringify($preset)); localStorage.getItem('yt-player-quality');"
    }

    val mainHandler = Handler(Looper.getMainLooper())
    var done = false

    fun openPlayer() {
      if (done) return
      done = true
      mainHandler.removeCallbacksAndMessages(null)
      loadDataWithBaseURL(baseUrl, htmlPage, "text/html", "utf-8", null)
    }

    webViewClient = object : WebViewClient() {
      override fun onPageFinished(view: WebView, url: String) {
        if (done) return
        evaluateJavascript(js) { result ->
          Log.i("AYP-QUALITY", "seed origin=$url preset=$preset stored=$result")
          openPlayer()
        }
      }
    }
    loadDataWithBaseURL(SEED_ORIGIN, SEED_HTML, "text/html", "utf-8", null)
    mainHandler.postDelayed({
      if (!done) {
        Log.w("AYP-QUALITY", "seed timeout: player page loads without seeding")
        openPlayer()
      }
    }, SEED_TIMEOUT_MS)
  }

  override fun onWindowVisibilityChanged(visibility: Int) {
    //println("AYPFORK-onWindowVisibilityChanged visibility=$visibility")   // 0=GONE 4=INVISIBLE 0? 8=VISIBLE... usa i valori grezzi
    if (visibility == View.INVISIBLE || visibility == View.GONE) {
      super.onWindowVisibilityChanged(View.VISIBLE)
    } else {
      super.onWindowVisibilityChanged(visibility)
    }
  }

  override fun onVisibilityChanged(changedView: View, visibility: Int) {
    //println("AYPFORK-onVisibilityChanged changedView=${changedView::class.simpleName} vis=$visibility")
    if (visibility == View.INVISIBLE || visibility == View.GONE) {
      super.onVisibilityChanged(changedView, View.VISIBLE)
    } else {
      super.onVisibilityChanged(changedView, visibility)
    }
  }

  override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
    //println("AYPFORK-onWindowFocusChanged hasWindowFocus=${hasWindowFocus::class.simpleName} vis=$visibility")
    // Impedisce a Chromium di marcare la pagina come "hidden" (Page Visibility API)
    // quando la finestra perde il focus (schermo spento, tendina notifiche, app in
    // background). Altrimenti lo script IFrame di YouTube reagisce all'evento
    // "visibilitychange" e mette in pausa il video di sua iniziativa, lato JS.
    super.onWindowFocusChanged(true)
  }

  override fun onVisibilityAggregated(isVisible: Boolean) {
    //println("AYPFORK-onVisibilityAggregated isVisible=${isVisible::class.simpleName} vis=$visibility")
    // Segnale "definitivo" (API 24+) che Chromium usa per decidere se
    // sospendere rendering/JS timers, indipendentemente da window focus
    // e dai singoli visibility change già gestiti sopra. Forziamo sempre
    // "visibile" per evitare che la pagina IFrame riceva un evento
    // visibilitychange e metta in pausa il video da sola.
    super.onVisibilityAggregated(true)
  }

  override fun onDetachedFromWindow() {
    super.onDetachedFromWindow()
    //println("AYPFORK-onDetachedFromWindow DETACHED ")
  }

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    //println("AYPFORK-onAttachedToWindow ATTACHED")
  }

  /**
   * Riceve una Bitmap pre-renderizzata dall'applicazione e la imposta
   * come poster grafico durante il caricamento iniziale della WebView.
   */
  fun setCustomVideoPoster(bitmap: Bitmap?) {
    //Log.d("WebViewYouTubePlayer", "setCustomVideoPoster called with bitmap: $bitmap")
    //this.customVideoPoster = bitmap
    setRawLogoBitmap(bitmap)
  }

  /**
   * Riceve il logo originale grezzo dall'app, lo converte in stringa Base64
   * e lo inietta nell'HTML. Non serve ricalcolarlo alla rotazione!
   */
  fun setRawLogoBitmap(bitmap: Bitmap?) {
    if (bitmap == null) return
    try {
      val outputStream = java.io.ByteArrayOutputStream()
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
      val byteArray = outputStream.toByteArray()
      base64Logo = android.util.Base64.encodeToString(byteArray, android.util.Base64.NO_WRAP)
    } catch (e: Exception) {
      Log.e("WebViewYouTubePlayer", "Errore conversione Base64", e)
    }
  }

  // Invocato quando l'HTML notifica che le API sono pronte (sendYouTubeIFrameAPIReady o sendReady)
  fun injectLogoIntoWebDOM() {
    base64Logo?.let { base64 ->
      val jsCommand = "document.getElementById('customPoster').style.backgroundImage = 'url(data:image/png;base64,$base64)';"
      this.post {
        this.evaluateJavascript(jsCommand, null)
      }
    }
  }

}


@VisibleForTesting
internal fun readHTMLFromUTF8File(inputStream: InputStream): String {
  inputStream.use { stream ->
    BufferedReader(InputStreamReader(stream, "utf-8")).use { bufferedReader ->
      try {
        return bufferedReader.readLines().joinToString("\n")
      } catch (_: Exception) {
        throw RuntimeException("Can't parse HTML file.")
      }
    }
  }
}
