package it.fast4x.simpmusiclyrics

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.BrowserUserAgent
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import it.fast4x.simpmusiclyrics.utils.ProxyPreferences
import it.fast4x.simpmusiclyrics.utils.getProxy
import it.fast4x.simpmusiclyrics.utils.runCatchingCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

object SimpMusicClient {

    /**
     * Un risultato positivo viene riusato per [RESULT_TTL_MS]: la stessa canzone
     * viene chiesta da piu' superfici (player, PiP, overlay lyrics, pannello
     * desktop) e senza cache ognuna farebbe una richiesta HTTP.
     */
    private const val RESULT_TTL_MS = 10 * 60_000L

    /** un brano senza rich sync non e' un errore: non va richiesto a raffica */
    private const val EMPTY_RESULT_TTL_MS = 10 * 60_000L

    /** 429 senza header `Retry-After`: il limite dell'API e' per IP, vale per tutti */
    private const val DEFAULT_RATE_LIMIT_MS = 5 * 60_000L

    /** errore di rete/timeout su un brano: cooldown breve solo per quel brano */
    private const val ERROR_COOLDOWN_MS = 60_000L

    private const val MAX_CACHE_ENTRIES = 64
    private const val MAX_SONG_LOCKS = 64

    /** istante (ms) fino al quale l'API va considerata in rate limit (429) */
    @Volatile
    private var blockedUntilMs: Long = 0L

    /** cache dei risultati (anche negativi) per non ripetere la stessa richiesta */
    private val cache = ConcurrentHashMap<String, CachedResult>()

    /** un lock per brano: richieste concorrenti sulla stessa canzone si accodano */
    private val songLocks = ConcurrentHashMap<String, Mutex>()

    private data class CachedResult(
        val response: LyricsResponse?,
        val expiresAtMs: Long
    )

    /** true se l'API ha risposto 429 di recente: inutile riprovare */
    val isRateLimited: Boolean get() = System.currentTimeMillis() < blockedUntilMs

    /** millisecondi mancanti alla fine del blocco 429 (0 se non bloccato) */
    val rateLimitRemainingMs: Long
        get() = (blockedUntilMs - System.currentTimeMillis()).coerceAtLeast(0L)

    /** Azzera blocchi e cache (cambio di proxy, debug, retry manuale). */
    fun resetThrottling() {
        blockedUntilMs = 0L
        cache.clear()
    }

    @OptIn(ExperimentalSerializationApi::class)
    private val client by lazy {
        HttpClient(OkHttp) {
            BrowserUserAgent()

            expectSuccess = true

            install(ContentNegotiation) {
                val feature = Json {
                    ignoreUnknownKeys = true
                    explicitNulls = false
                    encodeDefaults = true
                }

                json(feature)
                //json(feature, ContentType.Text.Html)
                //json(feature, ContentType.Text.Plain)
            }

            install(ContentEncoding) {
                gzip()
                deflate()
            }

            ProxyPreferences.preference?.let {
                engine {
                    proxy = getProxy(it)
                }
            }

            defaultRequest {
                url("https://api-lyrics.simpmusic.org/v1/")
            }
        }
    }

    private fun HttpRequestBuilder.buildDefaultHeaders(
        timestamp: String? = null,
        hmac: String? = null,
    ) {
        headers {
            header(HttpHeaders.Accept, "application/json")
            header(HttpHeaders.UserAgent, "SimpMusicLyrics/1.0")
            header(HttpHeaders.ContentType, "application/json")
            timestamp?.let {
                header("X-Timestamp", it)
            }
            hmac?.let {
                header("X-HMAC", it)
            }
        }
    }

    private suspend fun queryLyrics(mediaId: String): LyricsResponse =
        client.get(mediaId) {
            buildDefaultHeaders()
        }.body<LyricsResponse>()

    /**
     * Rich sync di un brano.
     *
     * Le superfici che mostrano i testi sono piu' d'una (player, PiP, overlay
     * lyrics, pannello desktop) e chiedono lo stesso videoId quasi nello stesso
     * istante: qui le richieste concorrenti sullo stesso brano vengono
     * SERIALIZZATE e il risultato resta in cache, quindi parte UNA sola
     * richiesta HTTP (prima ognuna faceva la propria e l'API rispondeva 429).
     *
     * Su 429 l'API va in rate limit per IP: si salva l'istante di sblocco
     * (rispettando `Retry-After`) e le chiamate successive falliscono subito
     * senza toccare la rete.
     *
     * Ritorna `Result<LyricsResponse>?`: null SOLO se la coroutine viene
     * cancellata (in quel caso non si scrive nulla in cache).
     */
    suspend fun lyrics(mediaId: String): Result<LyricsResponse>? {
        if (mediaId.isBlank()) return Result.failure(IllegalArgumentException("mediaId vuoto"))

        // 1) risultato gia' noto (anche negativo), 2) blocco globale per rate limit
        cached(mediaId)?.let { return it }
        throttled()?.let { return it }

        // 3) una richiesta alla volta per brano: chi arriva dopo legge la cache
        val lock = songLocks.getOrPut(mediaId) { Mutex() }
        val result = lock.withLock {
            cached(mediaId)?.let { return@withLock it }
            throttled()?.let { return@withLock it }
            fetchAndStore(mediaId)
        }
        prune()
        return result
    }

    private suspend fun fetchAndStore(mediaId: String): Result<LyricsResponse>? =
        runCatchingCancellable {
            queryLyrics(mediaId)
        }?.onSuccess { response ->
            val ttl = if (response.success) RESULT_TTL_MS else EMPTY_RESULT_TTL_MS
            cache[mediaId] = CachedResult(response, System.currentTimeMillis() + ttl)
        }?.onFailure { error ->
            val waitMs = rateLimitFrom(error)
            if (waitMs != null) {
                blockedUntilMs = System.currentTimeMillis() + waitMs
                println("[SimpMusic] rate limit: richieste sospese per ${waitMs / 1000}s")
            } else {
                // errore generico: non insistere subito sullo stesso brano
                cache[mediaId] = CachedResult(null, System.currentTimeMillis() + ERROR_COOLDOWN_MS)
                println("[SimpMusic] errore su '$mediaId': ${error.javaClass.simpleName} ${error.message}")
            }
        }

    /** Errore "senza rete" se l'API e' in rate limit: nessuna chiamata effettuata. */
    private fun throttled(): Result<LyricsResponse>? {
        val remaining = rateLimitRemainingMs
        if (remaining <= 0L) return null
        return Result.failure(SimpMusicThrottledException(remaining))
    }

    private fun cached(mediaId: String): Result<LyricsResponse>? {
        val now = System.currentTimeMillis()
        val entry = cache[mediaId] ?: return null
        if (entry.expiresAtMs <= now) {
            cache.remove(mediaId, entry)
            return null
        }
        val response = entry.response
            ?: return Result.failure(SimpMusicThrottledException(entry.expiresAtMs - now))
        return Result.success(response)
    }

    /** Millisecondi di blocco se l'errore e' un 429 (`Retry-After` incluso). */
    private fun rateLimitFrom(error: Throwable): Long? {
        val exception = error as? ClientRequestException ?: return null
        val status = exception.response.status
        if (status != HttpStatusCode.TooManyRequests && status.value != 429) return null
        val retryAfterMs = exception.response.headers[HttpHeaders.RetryAfter]
            ?.trim()
            ?.toLongOrNull()
            ?.times(1_000L)
            ?.takeIf { it > 0L }
            ?.coerceAtMost(30 * 60_000L)
        return retryAfterMs ?: DEFAULT_RATE_LIMIT_MS
    }

    /** Manutenzione opportunistica delle mappe (nessun timer in background). */
    private fun prune() {
        val now = System.currentTimeMillis()
        if (cache.size > MAX_CACHE_ENTRIES) {
            cache.entries.removeAll { it.value.expiresAtMs <= now }
            if (cache.size > MAX_CACHE_ENTRIES) {
                cache.entries
                    .sortedBy { it.value.expiresAtMs }
                    .take(cache.size - MAX_CACHE_ENTRIES)
                    .forEach { cache.remove(it.key) }
            }
        }
        if (songLocks.size > MAX_SONG_LOCKS) {
            songLocks.entries.removeAll { !it.value.isLocked }
        }
    }

    @JvmInline
    value class Lyrics(val text: String) {

        val sentences: List<Pair<Long, String>>
            get() = mutableListOf(0L to "").apply {
                for (line in text.trim().lines()) {
                    try {
                        val position = line.take(10).run {
                            get(8).digitToInt() * 10L +
                                    get(7).digitToInt() * 100 +
                                    get(5).digitToInt() * 1000 +
                                    get(4).digitToInt() * 10000 +
                                    get(2).digitToInt() * 60 * 1000 +
                                    get(1).digitToInt() * 600 * 1000
                        }

                        add(position to line.substring(10))
                    } catch (_: Throwable) {
                    }
                }
            }

    }

}
