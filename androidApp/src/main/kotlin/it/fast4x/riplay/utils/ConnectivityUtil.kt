package it.fast4x.riplay.utils

import it.fast4x.environment.Environment
import it.fast4x.environment.utils.ProxyPreferences
import it.fast4x.environment.utils.getProxy
import it.fast4x.riplay.BuildConfig
import okhttp3.Cache
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import timber.log.Timber
import java.io.File
import java.util.concurrent.TimeUnit


object CustomHttpClient {
    private val _proxy = ProxyPreferences.preference?.let { getProxy(it) }

    val clientCache: Cache = Cache(
        directory = File(appContext().cacheDir, "http_cache"),
        maxSize = 50L * 1024L * 1024L // 50 MB
    )

    /**
     * DNS dinamico condiviso con il modulo `environment`.
     *
     * - Se l'utente ha attivato il DNS over HTTPS, delega a [Environment.currentDns]:
     *   DoH + [it.fast4x.environment.utils.FallbackDns] verso il resolver di sistema
     *   (con fallback automatico e reset dell'impostazione in caso di DoH non
     *   raggiungibile).
     * - Altrimenti (default, `DnsOverHttpsType.None`) usa [Dns.SYSTEM], esattamente
     *   come prima.
     *
     * Il lookup viene risolto a ogni chiamata, cosi' un cambio di impostazione ha
     * effetto immediato senza dover ricreare questo client (che e' un singleton lazy).
     *
     * Prima questo client non configurava alcun DNS: Coil (tutte le immagini),
     * WebDAV, plugin, update check e l'OkHttpDataSource di ExoPlayer usavano sempre
     * e solo il resolver di sistema, anche con il DoH attivo.
     */
    private val appDns = Dns { hostname ->
        val dns = runCatching { Environment.currentDns() }
            .onFailure { Timber.w(it, "CustomHttpClient: risoluzione del DNS configurato fallita") }
            .getOrNull()
            ?: Dns.SYSTEM
        dns.lookup(hostname)
    }

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cache(clientCache)
            .dns(appDns)
            .connectTimeout(15, TimeUnit.SECONDS) // 15 secondi per stabilire la connessione iniziale
            .readTimeout(120, TimeUnit.SECONDS)   // 2 minuti per attendere la risposta del server (es. dopo un upload lento o un MOVE complesso)
            .writeTimeout(120, TimeUnit.SECONDS)   // 2 minuti per inviare i byte del file del database al server
            .pingInterval(30, TimeUnit.SECONDS)  // Evita connessioni zombie dopo un certo tempo di inattività
            .addInterceptor(HttpLoggingInterceptor().apply {
                level = if (BuildConfig.DEBUG)
                    HttpLoggingInterceptor.Level.BASIC  // mai BODY in produzione
                else
                    HttpLoggingInterceptor.Level.NONE
            })
            .proxy(_proxy)
            .build()
    }

    /**
     * Variante senza HTTP cache, pensata per Coil.
     *
     * Coil ha gia' una propria DiskCache dedicata alle immagini: usare anche la
     * cache HTTP di okHttpClient significherebbe cachare due volte gli stessi byte
     * e rischiare che le immagini evincano le risposte di API/WebDAV.
     *
     * Condivide con [okHttpClient] dispatcher, connection pool, timeout, DNS
     * ([appDns]), proxy e interceptor: non vengono creati thread o connessioni
     * aggiuntive.
     */
    val okHttpClientWithoutCache: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .cache(null)
            .build()
    }

}
