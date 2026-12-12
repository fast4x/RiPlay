package it.fast4x.riplay.utils

import it.fast4x.environment.utils.ProxyPreferences
import it.fast4x.environment.utils.getProxy
import it.fast4x.riplay.BuildConfig
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.io.File
import java.util.concurrent.TimeUnit


object CustomHttpClient {
    private val _proxy = ProxyPreferences.preference?.let { getProxy(it) }

    val clientCache: Cache = Cache(
        directory = File(appContext().cacheDir, "http_cache"),
        maxSize = 50L * 1024L * 1024L // 50 MB
    )

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cache(clientCache)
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
     * Condivide con [okHttpClient] dispatcher, connection pool, timeout, DNS,
     * proxy e interceptor: non vengono creati thread o connessioni aggiuntive.
     */
    val okHttpClientWithoutCache: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .cache(null)
            .build()
    }

}
