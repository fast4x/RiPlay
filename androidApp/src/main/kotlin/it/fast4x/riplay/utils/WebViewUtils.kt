package it.fast4x.riplay.utils

import android.app.Application
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber
import java.lang.ref.WeakReference
import java.net.Proxy
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

fun clearWebViewData(){
    Timber.e("OnlinePlayerCore: clearWebkitData called")
    // Try delete all data cache and cookies
    CoroutineScope(Dispatchers.IO).launch {
        runCatching {
            WebStorage.getInstance().deleteAllData()
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }.onFailure {
            Timber.e("OnlinePlayerCore: onError clearWebkitData failed: ${it.message}")
        }
    }

}

data class WebViewInfo(
    val provider: String? = null,
    val version: String? = null,
    val code: Long? = null,
    val isWebViewAvailable: Boolean = false,
    val error: String? = null
)

fun getWebViewInfo(context: android.content.Context): WebViewInfo {
    return try {
        if (isAtLeastAndroid8 ) {
            val packageInfo = WebViewCompat.getCurrentWebViewPackage(context)

            if (packageInfo != null) {
                return WebViewInfo(
                    provider = packageInfo.packageName,
                    version = packageInfo.versionName,
                    code = if(isAtLeastAndroid9) packageInfo.longVersionCode else packageInfo.versionCode.toLong(),
                    isWebViewAvailable = true
                )
            } else {
                return WebViewInfo(isWebViewAvailable = false)
            }
        } else {
            return WebViewInfo(isWebViewAvailable = false)
        }
    } catch (e: Exception) {
        WebViewInfo(isWebViewAvailable = false, error = e.message)
    }
}

/**
 * Executor dedicato alle callback di [ProxyController]. La configurazione dell'override è
 * process-wide (una sola volta per processo), quindi un singolo thread è sufficiente.
 */
private val webViewProxyExecutor: ExecutorService by lazy { Executors.newSingleThreadExecutor() }

/**
 * True se il codice gira nel processo principale dell'app. Le WebView (e il loro data
 * directory) possono essere usate da un solo processo alla volta: inizializzarle in un
 * processo secondario (es. ":crash_reporter") fa fallire il processo principale con
 * "Using WebView from more than one process at once with the same data directory".
 */
private fun isMainProcess(): Boolean = runCatching {
    val current = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        Application.getProcessName()
    } else {
        java.io.File("/proc/self/cmdline").readText().trim('\u0000', ' ', '\n')
    }
    current == appContext().packageName
}.getOrDefault(true)

/**
 * Applica (o rimuove) il proxy per TUTTE le WebView del processo tramite
 * [ProxyController] di androidx.webkit.
 *
 * NB: a differenza di OkHttp non esiste un proxy per singola istanza di WebView né un hook
 * per il DNS/DoH: questo override è globale per il processo e copre solo HTTP/HTTPS/SOCKS.
 * La risoluzione DNS resta quella del resolver di sistema/Chromium.
 *
 * Richiede [WebViewFeature.PROXY_OVERRIDE]; se non supportata la chiamata è un no-op loggato.
 *
 * @param proxyEnabled abilita il proxy; se false l'override viene rimosso (traffico diretto).
 * @param host hostname o IP del proxy.
 * @param port porta del proxy.
 * @param mode tipo di proxy ([Proxy.Type.DIRECT] = nessun proxy).
 */
fun applyWebViewProxy(
    proxyEnabled: Boolean,
    host: String,
    port: Int,
    mode: Proxy.Type
) {
    // I processi secondari (es. CrashReporterActivity su ":crash_reporter")
    // eseguono MainApplication.onCreate: non devono toccare WebView/ProxyController,
    // altrimenti acquisiscono il lock sul data directory della WebView e fanno
    // crashare il processo principale all'avvio.
    if (!isMainProcess()) {
        Timber.d("applyWebViewProxy: processo secondario, configurazione ignorata")
        return
    }

    if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
        Timber.w("applyWebViewProxy: WebView proxy override non supportato da questo provider")
        return
    }

    val controller = ProxyController.getInstance()

    // Nessun proxy: rimuove l'eventuale override (traffico diretto).
    if (!proxyEnabled || mode == Proxy.Type.DIRECT || host.isBlank() || port == 0) {
        controller.clearProxyOverride(webViewProxyExecutor) {
            Timber.d("applyWebViewProxy: override rimosso (nessun proxy)")
        }
        return
    }

    // ProxyConfig vuole la URL del proxy con schema http:// o socks://.
    val scheme = if (mode == Proxy.Type.SOCKS) "socks" else "http"
    val config = buildWebViewProxyConfig(scheme, host, port)

    controller.setProxyOverride(config, webViewProxyExecutor) {
        Timber.d("applyWebViewProxy: override impostato su $scheme://$host:$port")
    }
}

/**
 * Regole di bypass: indirizzi locali/privati e loopback non devono passare dal proxy.
 * Formato regole di bypass Chromium (hostname, wildcard e CIDR). Ogni regola è aggiunta in
 * modo tollerante: se un provider rifiuta una regola (es. CIDR su WebView molto vecchie),
 * viene semplicemente ignorata senza invalidare l'intera configurazione.
 */
private val WEBVIEW_PROXY_BYPASS_RULES = listOf(
    "localhost",
    "127.0.0.1",
    "::1",
    "*.local",
    "127.0.0.0/8",
    "10.0.0.0/8",
    "172.16.0.0/12",
    "192.168.0.0/16",
    "::1/128"
)

/**
 * Costruisce la [ProxyConfig] con la regola del proxy e i bypass per gli indirizzi locali.
 * Se il provider non accetta l'insieme completo (bypass/CIDR), ripiega su una configurazione
 * minimale (solo proxy + fallback diretto) per non lasciare l'app senza proxy.
 */
private fun buildWebViewProxyConfig(scheme: String, host: String, port: Int): ProxyConfig {
    fun base(): ProxyConfig.Builder = ProxyConfig.Builder().addProxyRule("$scheme://$host:$port")
    return runCatching {
        val builder = base()
        WEBVIEW_PROXY_BYPASS_RULES.forEach { rule ->
            runCatching { builder.addBypassRule(rule) }
        }
        // Se il proxy non risponde si tenta comunque la connessione diretta.
        builder.addDirect().build()
    }.getOrElse {
        Timber.w(it, "applyWebViewProxy: bypass non accettati dal provider, uso config minimale")
        base().addDirect().build()
    }
}

/**
 * Registro delle WebView "ausiliarie" (login YouTube, Discord, LastFM) che possono essere
 * ricaricate in sicurezza al cambio proxy.
 *
 * La WebView del player NON va registrata: un suo reload interromperebbe la riproduzione, quindi
 * ne resta esclusa per design. I riferimenti sono deboli e il reload avviene solo su viste
 * ancora agganciate alla finestra, così una vista già smontata non viene toccata.
 */
object AuxiliaryWebViewRegistry {

    private val refs = mutableSetOf<WeakReference<WebView>>()

    @Synchronized
    fun register(webView: WebView) {
        cleanup()
        refs.add(WeakReference(webView))
    }

    @Synchronized
    fun unregister(webView: WebView) {
        refs.removeAll { it.get() == null || it.get() === webView }
    }

    /** Ricarica le WebView ausiliarie ancora attive. Va chiamata sul thread principale. */
    fun reloadAll() {
        val target: List<WebView>
        synchronized(this) {
            cleanup()
            target = refs.mapNotNull { it.get() }
        }
        target.forEach { wv ->
            if (wv.isAttachedToWindow) {
                runCatching { wv.reload() }
                    .onFailure { Timber.w(it, "AuxiliaryWebViewRegistry: reload fallito") }
            }
        }
    }

    private fun cleanup() {
        refs.removeAll { it.get() == null }
    }
}