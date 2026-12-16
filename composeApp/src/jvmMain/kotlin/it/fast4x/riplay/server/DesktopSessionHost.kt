package it.fast4x.riplay.server

import it.fast4x.environment.Environment
import it.fast4x.environment.models.bodies.SearchBody
import it.fast4x.environment.requests.searchPage
import it.fast4x.environment.utils.fromMusicShelfRenderer
import it.fast4x.riplay.commonutils.LOCAL_KEY_PREFIX
import it.fast4x.riplay.commonutils.durationTextToMillis
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.session.SessionHostBridge
import it.fast4x.riplay.session.SessionManager
import it.fast4x.riplay.session.SessionPlayback
import it.fast4x.riplay.session.SessionTrack
import it.fast4x.riplay.utils.DesktopPlaybackHub
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.awt.EventQueue
import java.io.File
import java.net.URI
import java.util.concurrent.atomic.AtomicReference

/**
 * Ponte DESKTOP tra la Sessione di gruppo (modulo riplay-session) e il player
 * reale dell'app desktop (ThreeColumnsApp + DesktopPlayerManager KCEF/VLCJ).
 *
 * La coda desktop (`playQueue`) e lo stato di riproduzione vivono dentro la
 * composizione di ThreeColumnsApp: qui NON li duplichiamo, ma registriamo dei
 * provider (come fa DesktopPlaybackHub per tray/timer) tramite [register].
 *
 * Threading:
 * - La UI Compose desktop gira sull'EDT (AWT): i provider di stato e le
 *   mutazioni della coda vengono sempre eseguiti sull'EDT (direttamente se il
 *   chiamante e' gia' l'EDT, altrimenti con EventQueue.invokeAndWait).
 * - playback()/queue() restituiscono una fotografia cached aggiornata da un
 *   ticker da 1 s (solo con sessione attiva) e dopo ogni comando: cosi' le
 *   route Ktor non toccano mai lo stato Compose da thread arbitrari.
 * - search(): libreria locale (Room) + ricerca online (Environment.searchPage,
 *   la stessa pipeline della pagina Cerca desktop).
 */

private const val TAG = "DesktopSessionHost"
private const val SOURCE_LOCAL = "local"
private const val SOURCE_ONLINE = "online"
private const val MAX_COVER_BYTES = 3L * 1024 * 1024

object DesktopSessionHost : SessionHostBridge {

    data class Entry(val song: Song, val uid: Long)

    data class State(
        val nowPlaying: Song?,
        val queue: List<Entry>,
        val playingUid: Long?,
    )

    @Volatile
    private var stateProvider: (() -> State)? = null

    @Volatile
    private var addToQueue: ((Song) -> Unit)? = null

    @Volatile
    private var cachedPlayback: SessionPlayback = SessionPlayback()

    @Volatile
    private var cachedQueue: List<SessionTrack> = emptyList()

    private val ticker = AtomicReference<Thread?>(null)

    /**
     * Registra i provider dalla composizione desktop (ThreeColumnsApp):
     * [stateProvider] legge now playing + coda + uid in riproduzione;
     * [addToQueue] inserisce una Song nella coda reale (stessa logica di
     * "Aggiungi alla coda": playQueue + registerRepeat + upsert db).
     */
    fun register(
        stateProvider: () -> State,
        addToQueue: (Song) -> Unit,
    ) {
        this.stateProvider = stateProvider
        this.addToQueue = addToQueue
        refreshCacheAndNotify()
        ensureTicker()
    }

    @Synchronized
    private fun ensureTicker() {
        if (ticker.get()?.isAlive == true) return
        val thread = Thread({
            while (!Thread.currentThread().isInterrupted) {
                try {
                    Thread.sleep(1_000L)
                } catch (_: InterruptedException) {
                    break
                }
                if (SessionManager.isActive) refreshCacheAndNotify()
            }
        }, "RiPlay-DesktopSessionHost").apply {
            isDaemon = true
            start()
        }
        ticker.set(thread)
    }

    private fun <T> onEdt(block: () -> T): T? {
        if (EventQueue.isDispatchThread()) return runCatching(block).getOrNull()
        var result: T? = null
        try {
            EventQueue.invokeAndWait { result = runCatching(block).getOrNull() }
        } catch (_: Throwable) {
            return null
        }
        return result
    }

    private fun refreshCacheAndNotify() {
        val provider = stateProvider ?: return
        val state = onEdt { provider() } ?: return
        val controllerState = DesktopPlaybackHub.activeController?.state?.value
        val current = state.nowPlaying
        val playback = SessionPlayback(
            track = current?.toSessionTrack(),
            isPlaying = controllerState?.isPlaying == true,
            positionMs = (controllerState?.timestamp ?: 0L).coerceAtLeast(0L),
            durationMs = controllerState?.duration?.takeIf { it > 0L } ?: current?.durationMillis(),
        )
        val upcoming = state.queue
            .filter { entry -> entry.uid != state.playingUid && entry.song.id != current?.id }
            .mapNotNull { it.song.toSessionTrack() }
        cachedPlayback = playback
        cachedQueue = upcoming
        runCatching { SessionManager.notifyHostChanged() }
    }

    override fun playback(): SessionPlayback = cachedPlayback

    override fun queue(): List<SessionTrack> = cachedQueue
    override fun search(query: String, limit: Int): List<SessionTrack> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val max = limit.coerceIn(1, 30)

        val local = runCatching {
            runBlocking {
                withTimeoutOrNull(1_500L) {
                    Database.search("%$q%").first()
                        .take(max)
                        .mapNotNull { it.toSessionTrack() }
                }
            }
        }.getOrNull().orEmpty()

        val online = runCatching {
            runBlocking {
                withTimeoutOrNull(5_000L) {
                    Environment.searchPage(
                        body = SearchBody(
                            query = q,
                            params = Environment.SearchFilter.Song.value,
                        ),
                        fromMusicShelfRendererContent = Environment.SongItem.Companion::fromMusicShelfRenderer,
                    )?.getOrNull()?.items?.mapNotNull { it.toSessionTrack() }
                }
            }
        }.getOrNull().orEmpty()

        return (local + online)
            .filter { it.id.isNotBlank() && it.title.isNotBlank() }
            .distinctBy { it.id }
            .take(max)
    }

    override fun enqueue(track: SessionTrack, playNext: Boolean): Boolean {
        val adder = addToQueue ?: return false
        val song = resolveSong(track) ?: return false
        // La coda desktop e' uno stato Compose: la modifica va fatta sull'EDT.
        val ok = onEdt {
            adder(song)
            true
        } ?: false
        if (ok) refreshCacheAndNotify()
        return ok
    }

    override fun skip(): Boolean {
        // Stesso comando del tasto AVANTI / scorciatoia globale: salta la
        // cronologia se presente, altrimenti avanza la coda (rispettando
        // repeat/shuffle come la UI desktop).
        val ok = onEdt {
            DesktopPlaybackHub.onNext?.invoke()
            true
        } ?: false
        if (ok) refreshCacheAndNotify()
        return ok
    }

    /**
     * Cover locali dell'host (file su disco): gli URL http(s) si lasciano
     * scaricare al server (SessionCovers) con cache, cosi' gli ospiti in LAN
     * senza Internet ricevono comunque la cover tramite l'host.
     * Chiamato da thread IO.
     */
    override fun cover(track: SessionTrack): ByteArray? {
        val url = track.coverUrl?.trim().orEmpty()
        if (url.isBlank()) return null
        if (url.startsWith("http://", ignoreCase = true) ||
            url.startsWith("https://", ignoreCase = true)
        ) return null
        return runCatching {
            val file = if (url.startsWith("file:", ignoreCase = true)) File(URI(url)) else File(url)
            if (file.isFile && file.length() in 1..MAX_COVER_BYTES) file.readBytes() else null
        }.getOrNull()
    }

    // ─────────────────── interna ───────────────────

    private fun resolveSong(track: SessionTrack): Song? {
        val mediaId = (track.mediaId ?: track.id).trim()
        if (mediaId.isBlank()) return null
        return if (track.source == SOURCE_LOCAL) {
            runBlocking {
                withContext(Dispatchers.IO) {
                    runCatching { Database.getSong(mediaId) }.getOrNull()
                }
            }
        } else {
            val durationText = track.durationMs?.takeIf { it > 0L }?.let { ms ->
                val totalSec = (ms / 1000).toInt()
                "%d:%02d".format(totalSec / 60, totalSec % 60)
            }
            Song(
                id = mediaId,
                title = track.title,
                artistsText = track.artist,
                durationText = durationText,
                thumbnailUrl = track.coverUrl,
            )
        }
    }

    private fun Song.toSessionTrack(): SessionTrack? {
        if (id.isBlank() || title.isBlank()) return null
        val source = if (id.startsWith(LOCAL_KEY_PREFIX)) SOURCE_LOCAL else SOURCE_ONLINE
        return SessionTrack(
            id = id,
            title = title,
            artist = artistsText?.takeIf { it.isNotBlank() },
            coverUrl = thumbnailUrl?.takeIf { it.isNotBlank() },
            durationMs = durationMillis(),
            mediaId = id,
            source = source,
        )
    }

    private fun Song.durationMillis(): Long? =
        durationText?.let { runCatching { durationTextToMillis(it) }.getOrNull() }
            ?.takeIf { it > 0L }

    private fun Environment.SongItem.toSessionTrack(): SessionTrack? {
        val id = runCatching { key }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null
        val title = runCatching { title }.getOrNull()?.takeIf { it.isNotBlank() } ?: id
        val artist = authors
            ?.mapNotNull { it.name?.takeIf { n -> n.isNotBlank() } }
            ?.joinToString(", ")
            ?.takeIf { it.isNotBlank() }
        val durationMs = durationText
            ?.let { runCatching { durationTextToMillis(it) }.getOrNull() }
            ?.takeIf { it > 0L }
        return SessionTrack(
            id = id,
            title = title,
            artist = artist,
            album = album?.name?.takeIf { it.isNotBlank() },
            coverUrl = thumbnail?.url,
            durationMs = durationMs,
            mediaId = id,
            source = SOURCE_ONLINE,
        )
    }
}
