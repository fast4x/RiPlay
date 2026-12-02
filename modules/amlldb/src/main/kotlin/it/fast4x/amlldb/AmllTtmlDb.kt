package it.fast4x.amlldb

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.BrowserUserAgent
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.http.isSuccess
import it.fast4x.amlldb.utils.runCatchingCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.net.Proxy
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Client della **AMLL TTML DB** (https://github.com/amll-dev/amll-ttml-db), il
 * database comunitario di lyrics TTML con i tempi REALI di ogni parola.
 *
 * ## Come si usa
 *
 * Il database organizza i file per **piattaforma musicale di provenienza**, non
 * per video YouTube:
 *
 * ```
 * {ncm-lyrics|qq-lyrics|am-lyrics|spotify-lyrics}/{ID_PIATTAFORMA}.ttml
 * ```
 *
 * RiPlay pero' suona brani YouTube: non esiste un ID comune, quindi la ricerca
 * avviene per **titolo + artista** sull'indice di piattaforma
 * (`{piattaforma}/index.jsonl`), che il modulo scarica una volta e mette in
 * cache su disco (TTL 7 giorni). Dall'indice si ricava l'ID e quindi il file TTML.
 *
 * ```kotlin
 * AmllTtmlDb.cacheDir = File(dir, "amlldb")     // una volta, all'avvio
 * val result = AmllTtmlDb.lyrics(title = "Idol", artist = "YOASOBI")
 * result?.enhancedLrc   // [00:12.34]<00:12.34>parola<00:12.90>parola ...
 * result?.lrc          // [00:12.34]riga
 * result?.plain        // testo semplice
 * ```
 *
 * ## Cache
 *
 * - `{cacheDir}/{piattaforma}/index.jsonl.gz` -> indice (7 giorni)
 * - `{cacheDir}/ttml/{piattaforma}-{id}.ttml.gz` -> singolo file TTML (30 giorni)
 *
 * Le risposte vengono riconosciute automaticamente se arrivano gzip (mirror) e
 * il file scaricato e' sempre salvato compresso.
 *
 * ## Licenza
 *
 * I dati sono distribuiti con licenza CC0 1.0 (parte originale dei
 * contributori); il progetto chiede di citare il database e l'autore delle
 * lyrics, disponibile in [AmllLyrics.author].
 */
object AmllTtmlDb {

    const val PLATFORM_NCM = "ncm-lyrics"
    const val PLATFORM_QQ = "qq-lyrics"
    const val PLATFORM_AM = "am-lyrics"
    const val PLATFORM_SPOTIFY = "spotify-lyrics"

    /**
     * Ordine di ricerca di default: prima Netease (copertura e qualita'
     * garantite dal progetto), poi gli altri store.
     */
    val DEFAULT_PLATFORMS = listOf(PLATFORM_NCM, PLATFORM_QQ, PLATFORM_AM, PLATFORM_SPOTIFY)

    /** cartella di cache su disco; null = solo cache in memoria */
    @Volatile
    var cacheDir: File? = null

    /** proxy HTTP (va impostato PRIMA del primo utilizzo: il client e' lazy) */
    @Volatile
    var proxy: Proxy? = null

    /** interruttore globale: false disattiva qualunque accesso di rete */
    @Volatile
    var enabled: Boolean = true

    /** sink di log (l'app lo collega a Timber / println) */
    @Volatile
    var logger: ((String) -> Unit)? = null

    private const val INDEX_TTL_MS = 7L * 24 * 60 * 60 * 1000
    private const val TTML_TTL_MS = 30L * 24 * 60 * 60 * 1000
    private const val INDEX_TIMEOUT_MS = 20_000L
    private const val TTML_TIMEOUT_MS = 15_000L

    /**
     * Un "non c'e' nel database" viene ricordato per 10 minuti: senza questo,
     * ogni riapertura di player/PiP/overlay ripeterebbe la ricerca su tutte le
     * piattaforme (e il relativo lavoro sull'indice).
     */
    private const val MISS_TTL_MS = 10L * 60 * 1000

    private const val RAW_BASE = "https://raw.githubusercontent.com/amll-dev/amll-ttml-db/refs/heads/main"

    private data class Source(
        val name: String,
        val template: String,
        val platforms: Set<String>
    )

    /**
     * Sorgenti del file TTML, in ordine di preferenza.
     *
     * GitHub e' la sorgente primaria (path documentato dal progetto); i mirror
     * sono citati nel README ufficiale del database e coprono solo Netease.
     */
    private val sources = listOf(
        Source(
            "github",
            "$RAW_BASE/{platform}/{id}.ttml",
            DEFAULT_PLATFORMS.toSet()
        ),
        Source("stevexmh", "https://amll-ttml-db.stevexmh.net/ncm/{id}", setOf(PLATFORM_NCM)),
        Source("bikonoo", "https://amlldb.bikonoo.com/ncm-lyrics/{id}.ttml", setOf(PLATFORM_NCM)),
        Source("dimeta", "https://amll.mirror.dimeta.top/api/db/ncm-lyrics/{id}.ttml", setOf(PLATFORM_NCM)),
        Source("gbclstudio", "https://amll-ttml-db.gbclstudio.cn/ncm-lyrics/{id}.ttml", setOf(PLATFORM_NCM))
    )

    private val indexMemory = ConcurrentHashMap<String, List<AmllIndexEntry>>()
    private val indexLock = Mutex()

    /** titolo|artista gia' cercati senza esito -> istante di scadenza (ms) */
    private val misses = ConcurrentHashMap<String, Long>()

    private val client by lazy {
        HttpClient(OkHttp) {
            BrowserUserAgent()
            // 404 dei brani non presenti nel db e' un esito normale, non un errore
            expectSuccess = false

            install(ContentEncoding) {
                gzip()
                deflate()
            }

            proxy?.let { configured ->
                engine { proxy = configured }
            }
        }
    }

    private fun log(message: String) {
        logger?.invoke(message)
    }

    /**
     * Cerca il file TTML migliore per titolo/artista e lo converte in LRC.
     * Restituisce null se il database non ha nulla di abbastanza simile o se la
     * rete non e' disponibile.
     */
    suspend fun lyrics(
        title: String,
        artist: String,
        album: String? = null,
        platforms: List<String> = DEFAULT_PLATFORMS
    ): AmllResult? {
        if (!enabled) {
            log("[AMLL-DB] modulo disattivato (AmllTtmlDb.enabled = false)")
            return null
        }
        val missKey = AmllMatcher.normalize(title) + "|" + AmllMatcher.normalize(artist)
        val now = System.currentTimeMillis()
        misses[missKey]?.let { expiresAt ->
            if (expiresAt > now) {
                log("[AMLL-DB] gia' cercato senza esito: '$title' - '$artist' (riprovo tra ${(expiresAt - now) / 1000}s)")
                return null
            }
            misses.remove(missKey)
        }

        val match = search(title = title, artist = artist, album = album, platforms = platforms)
        if (match == null) {
            misses[missKey] = now + MISS_TTL_MS
            return null
        }
        return lyricsById(match.entry.platform, match.entry.id)
    }

    /** Cerca (senza scaricare il TTML) la voce di indice migliore. */
    suspend fun search(
        title: String,
        artist: String,
        album: String? = null,
        platforms: List<String> = DEFAULT_PLATFORMS
    ): AmllMatcher.Match? {
        if (!enabled) return null
        if (title.isBlank()) {
            log("[AMLL-DB] ricerca saltata: titolo vuoto")
            return null
        }
        log(
            "[AMLL-DB] ricerca titolo='$title' artista='$artist' album='${album.orEmpty()}' " +
                    "piattaforme=${platforms.joinToString(",")}"
        )

        var best: AmllMatcher.Match? = null
        platforms.forEach { platform ->
            val entries = index(platform)
            if (entries.isEmpty()) {
                log("[AMLL-DB] $platform: indice non disponibile, piattaforma saltata")
                return@forEach
            }
            val candidate = AmllMatcher.best(
                title = title,
                artist = artist,
                album = album,
                entries = entries
            )
            if (candidate == null) {
                // diagnostica: mostra i candidati piu' vicini anche se sotto soglia
                val near = AmllMatcher.rank(
                    title = title,
                    artist = artist,
                    album = album,
                    entries = entries,
                    limit = 3,
                    minTitleScore = 0.35,
                    minScore = 0.35
                ).joinToString(" | ") { match ->
                    "'${match.entry.title}' - ${match.entry.displayArtists} " +
                            "(titolo=${formatScore(match.titleScore)} artista=${formatScore(match.artistScore)} tot=${formatScore(match.score)})"
                }
                log(
                    "[AMLL-DB] $platform: nessun match su ${entries.size} voci" +
                            if (near.isEmpty()) "" else "; piu' vicini: $near"
                )
                return@forEach
            }
            log(
                "[AMLL-DB] $platform: match '${candidate.entry.title}' - ${candidate.entry.displayArtists} " +
                        "id=${candidate.entry.id} score=${formatScore(candidate.score)}"
            )
            val current = best
            if (current == null || candidate.score > current.score + 1e-9) best = candidate
        }
        if (best == null) log("[AMLL-DB] nessun risultato per '$title' - '$artist'")
        return best
    }

    private fun formatScore(value: Double): String =
        String.format(java.util.Locale.US, "%.2f", value)

    /**
     * Scarica (o legge dalla cache) il file TTML di una specifica piattaforma/ID
     * e lo converte nei formati usati da RiPlay.
     */
    suspend fun lyricsById(
        platform: String,
        id: String
    ): AmllResult? {
        if (!enabled) return null
        val xml = ttml(platform, id) ?: return null
        val parsed = AmllTtmlParser.parse(xml)
        if (parsed.lines.isEmpty()) {
            log("[AMLL-DB] file $platform/$id senza righe valide")
            return null
        }
        log(
            "[AMLL-DB] $platform/$id '${parsed.musicName}' " +
                    "righe=${parsed.lines.size} parole=${parsed.hasWordTimings}"
        )
        return AmllResult(
            platform = platform,
            id = id,
            lyrics = parsed,
            lrc = parsed.toLrc(),
            enhancedLrc = parsed.toEnhancedLrc(),
            plain = parsed.toPlainLyrics()
        )
    }

    /** Indice della piattaforma: memoria -> disco (se fresco) -> rete. */
    suspend fun index(platform: String): List<AmllIndexEntry> {
        indexMemory[platform]?.let { return it }
        if (!enabled) return emptyList()
        return indexLock.withLock {
            indexMemory[platform]?.let { return@withLock it }
            withContext(Dispatchers.IO) {
                val cachedFile = indexFile(platform)
                val cached = cachedFile?.let { file -> readDatabaseFile(file, INDEX_TTL_MS) }
                if (cached != null) {
                    val entries = withContext(Dispatchers.Default) {
                        AmllIndexParser.parse(platform, cached)
                    }
                    if (entries.isNotEmpty()) {
                        indexMemory[platform] = entries
                        return@withContext entries
                    }
                }

                val downloaded = downloadIndex(platform)
                if (downloaded != null) {
                    val entries = withContext(Dispatchers.Default) {
                        AmllIndexParser.parse(platform, downloaded)
                    }
                    if (entries.isNotEmpty()) {
                        cachedFile?.let { file -> writeCompressed(file, downloaded) }
                        indexMemory[platform] = entries
                        return@withContext entries
                    }
                }

                // rete assente ma indice vecchio sul disco: meglio di niente
                val stale = cachedFile?.let { file -> readDatabaseFile(file, 0L) }
                if (stale != null) {
                    val entries = withContext(Dispatchers.Default) {
                        AmllIndexParser.parse(platform, stale)
                    }
                    if (entries.isNotEmpty()) {
                        indexMemory[platform] = entries
                        return@withContext entries
                    }
                }

                log("[AMLL-DB] indice '$platform' non disponibile")
                emptyList()
            }
        }
    }

    /** Sorgente TTML di una piattaforma/ID: cache su disco -> GitHub -> mirror. */
    private suspend fun ttml(platform: String, id: String): String? {
        val cachedFile = ttmlFile(platform, id)
        cachedFile?.let { file ->
            readDatabaseFile(file, TTML_TTL_MS)?.let { xml ->
                if (xml.contains("<tt")) {
                    log("[AMLL-DB] TTML da cache: $platform/$id")
                    return xml
                }
            }
        }

        val candidates = sources.filter { platform in it.platforms }
        for (source in candidates) {
            val url = source.template
                .replace("{platform}", platform)
                .replace("{id}", id)
            val text = fetchText(url, TTML_TIMEOUT_MS) ?: continue
            if (!text.contains("<tt")) {
                log("[AMLL-DB] risposta non TTML da ${source.name} per $platform/$id")
                continue
            }
            cachedFile?.let { file -> writeCompressed(file, text) }
            log("[AMLL-DB] TTML da ${source.name}: $platform/$id")
            return text
        }

        // file presente ma scaduto: usiamolo comunque invece di perdere il testo
        cachedFile?.let { file ->
            readDatabaseFile(file, 0L)?.let { xml ->
                if (xml.contains("<tt")) return xml
            }
        }
        return null
    }

    /** Indice di piattaforma da GitHub (e' l'unica sorgente che li pubblica). */
    private suspend fun downloadIndex(platform: String): String? {
        val url = "$RAW_BASE/$platform/index.jsonl"
        val text = fetchText(url, INDEX_TIMEOUT_MS) ?: return null
        // controllo di sanita': un indice e' JSONL con "musicName"
        if (!text.contains("musicName")) {
            log("[AMLL-DB] indice '$platform' ricevuto in formato inatteso")
            return null
        }
        return text
    }

    private fun indexFile(platform: String): File? =
        cacheDir?.resolve(platform)?.resolve("index.jsonl.gz")

    private fun ttmlFile(platform: String, id: String): File? =
        cacheDir?.resolve("ttml")?.resolve("$platform-$id.ttml.gz")

    /**
     * Legge un file di cache riconoscendo trasparentemente il gzip.
     * [ttlMs] = 0 significa "accetta anche se scaduto".
     */
    private fun readDatabaseFile(file: File, ttlMs: Long): String? {
        if (!file.isFile) return null
        if (ttlMs > 0 && System.currentTimeMillis() - file.lastModified() > ttlMs) return null
        return runCatchingCancellable {
            decodeMaybeGzip(file.readBytes())
        }?.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun writeCompressed(file: File, text: String) {
        runCatching {
            file.parentFile?.mkdirs()
            GZIPOutputStream(file.outputStream()).use { stream ->
                stream.write(text.toByteArray(Charsets.UTF_8))
            }
        }.onFailure { log("[AMLL-DB] cache non scritta (${file.name}): ${it.message}") }
    }

    /** Le risposte dei mirror possono arrivare gia' compresse a livello di file. */
    private fun decodeMaybeGzip(bytes: ByteArray): String =
        if (bytes.size > 2 && bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte()) {
            GZIPInputStream(bytes.inputStream()).use { it.readBytes().toString(Charsets.UTF_8) }
        } else {
            String(bytes, Charsets.UTF_8)
        }

    private suspend fun fetchText(url: String, timeoutMs: Long): String? =
        runCatchingCancellable {
            withTimeout(timeoutMs) {
                val response: HttpResponse = client.get(url)
                if (!response.status.isSuccess()) {
                    log("[AMLL-DB] HTTP ${response.status.value} per $url")
                    null
                } else {
                    decodeMaybeGzip(response.body<ByteArray>())
                }
            }
        }?.getOrNull()

    /** Svuota la cache (memoria + file) di tutte le piattaforme. */
    fun clearCache() {
        indexMemory.clear()
        misses.clear()
        val dir = cacheDir ?: return
        runCatching { dir.deleteRecursively() }
            .onFailure { log("[AMLL-DB] cache non cancellata: ${it.message}") }
    }
}
