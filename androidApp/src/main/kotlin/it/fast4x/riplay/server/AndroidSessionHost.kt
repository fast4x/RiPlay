package it.fast4x.riplay.server

import android.os.Looper
import androidx.core.net.toUri
import androidx.core.os.bundleOf
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import it.fast4x.environment.Environment
import it.fast4x.environment.models.bodies.SearchBody
import it.fast4x.environment.requests.searchPage
import it.fast4x.environment.utils.fromMusicShelfRenderer
import it.fast4x.riplay.commonutils.LOCAL_KEY_PREFIX
import it.fast4x.riplay.commonutils.durationTextToMillis
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.defaultQueue
import it.fast4x.riplay.services.playback.PlayerService
import it.fast4x.riplay.session.SessionHostBridge
import it.fast4x.riplay.session.SessionManager
import it.fast4x.riplay.session.SessionPlayback
import it.fast4x.riplay.session.SessionTrack
import it.fast4x.riplay.utils.addNext
import it.fast4x.riplay.utils.asMediaItem
import it.fast4x.riplay.utils.enqueue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.io.File

/**
 * Ponte Android tra la Sessione di gruppo (modulo riplay-session) e il player
 * reale dell'host: PlayerService / HybridPlayer (timeline ExoPlayer).
 *
 * - [attach] (PlayerService.onCreate): Player.Listener + ticker da 1 s che
 *   aggiornano una fotografia thread-safe di now playing e coda ("prossimi
 *   brani") e notificano SessionManager (snapshot + push SSE agli ospiti).
 * - Le route Ktor chiamano playback()/queue() leggendo solo la fotografia
 *   (nessun accesso al player da thread IO).
 * - enqueue()/skip() girano sul Main thread (ExoPlayer non e' thread-safe):
 *   enqueue usa le extension PlayerUtils (`Player.enqueue`/`addNext`) con la
 *   coda di default; skip passa da `handlePlayNextRequestedByUser` per
 *   rispettare radio/blacklist/parental control come i tasti skip dell'app.
 * - search() esegue sul thread Ktor: libreria locale (Room `Database.search`)
 *   + ricerca online (`Environment.searchPage`), con timeout e fallback.
 */

private const val TAG = "SessionHost"
private const val SOURCE_LOCAL = "local"
private const val SOURCE_ONLINE = "online"
private const val ENQUEUE_TIMEOUT_MS = 3_000L
private const val SKIP_TIMEOUT_MS = 2_500L
private const val MAX_COVER_BYTES = 3 * 1024 * 1024

@UnstableApi
object AndroidSessionHost : SessionHostBridge {

    @Volatile
    private var service: PlayerService? = null

    @Volatile
    private var cachedPlayback: SessionPlayback = SessionPlayback()

    @Volatile
    private var cachedQueue: List<SessionTrack> = emptyList()

    private var listener: Player.Listener? = null
    private var tickerJob: Job? = null

    /** Registra il servizio e gli osservatori del player (Main thread). */
    fun attach(service: PlayerService) {
        if (this.service === service && listener != null) {
            refresh(service)
            return
        }
        detachInternal(stopSession = false)
        this.service = service

        val newListener = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = refreshAndNotify(service)
            override fun onIsPlayingChanged(isPlaying: Boolean) = refreshAndNotify(service)
            override fun onPlaybackStateChanged(playbackState: Int) = refreshAndNotify(service)
            override fun onTimelineChanged(timeline: Timeline, reason: Int) = refreshAndNotify(service)
            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) = refreshAndNotify(service)
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = refreshAndNotify(service)
        }
        runCatching { service.hybridPlayer.addListener(newListener) }
            .onFailure { Timber.tag(TAG).w(it, "addListener fallito") }
        listener = newListener

        refreshAndNotify(service)

        tickerJob?.cancel()
        tickerJob = service.serviceScope.launch(Dispatchers.Main) {
            while (isActive) {
                if (SessionManager.isActive) refreshAndNotify(service)
                delay(1_000L)
            }
        }
        Timber.tag(TAG).i("AndroidSessionHost collegato a PlayerService")
    }

    /** Sgancia il servizio (PlayerService.onDestroy): la sessione termina. */
    fun detach(service: PlayerService) {
        if (this.service !== service) return
        detachInternal(stopSession = true)
        Timber.tag(TAG).i("AndroidSessionHost scollegato da PlayerService")
    }

    private fun detachInternal(stopSession: Boolean) {
        listener?.let { l ->
            runCatching { service?.hybridPlayer?.removeListener(l) }
        }
        listener = null
        tickerJob?.cancel()
        tickerJob = null
        service = null
        cachedPlayback = SessionPlayback()
        cachedQueue = emptyList()
        if (stopSession && SessionManager.isActive) {
            runCatching { SessionManager.stop() }
        }
    }

    override fun playback(): SessionPlayback = cachedPlayback

    override fun queue(): List<SessionTrack> = cachedQueue

    override fun search(query: String, limit: Int): List<SessionTrack> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val max = limit.coerceIn(1, 30)

        // Libreria locale dell'host (Room, veloce)
        val local = runCatching {
            runBlocking {
                withTimeoutOrNull(1_500L) {
                    Database.search("%$q%").first()
                        .take(max)
                        .mapNotNull { it.toSessionTrackLocal() }
                }
            }
        }.getOrNull().orEmpty()

        // Ricerca online già usata dalla schermata Cerca (stessa pipeline)
        val online = runCatching {
            runBlocking {
                withTimeoutOrNull(5_000L) {
                    Environment.searchPage(
                        body = SearchBody(
                            query = q,
                            params = Environment.SearchFilter.Song.value,
                        ),
                        fromMusicShelfRendererContent = Environment.SongItem.Companion::fromMusicShelfRenderer,
                    )?.getOrNull()?.items?.mapNotNull { it.toSessionTrackOnline() }
                }
            }
        }.getOrNull().orEmpty()

        return (local + online)
            .filter { it.id.isNotBlank() && it.title.isNotBlank() }
            .distinctBy { it.id }
            .take(max)
    }

    /**
     * Esegue [block] sul Main thread senza mai bloccare il chiamante quando
     * questo È già il Main (es. tap su "Approva" nel pannello host):
     * `runBlocking { withContext(Dispatchers.Main) }` sul Main thread si
     * aspetta da solo -> ANR. Da thread non-Main (route Ktor) fa l'hop sul
     * Main con timeout.
     */
    private inline fun <T> runOnMainBlocking(timeoutMs: Long, fallback: T, crossinline block: () -> T): T {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return try {
                block()
            } catch (t: Throwable) {
                Timber.tag(TAG).w(t, "azione host sul Main fallita")
                fallback
            }
        }
        return runBlocking {
            withTimeoutOrNull(timeoutMs) {
                withContext(Dispatchers.Main) {
                    try {
                        block()
                    } catch (t: Throwable) {
                        Timber.tag(TAG).w(t, "azione host fallita")
                        fallback
                    }
                }
            } ?: fallback
        }
    }

    override fun enqueue(track: SessionTrack, playNext: Boolean): Boolean {
        val svc = service ?: return false
        val item = resolveMediaItem(track) ?: return false
        return runOnMainBlocking(ENQUEUE_TIMEOUT_MS, false) {
            val queue = defaultQueue()
            val player = svc.hybridPlayer
            if (playNext) player.addNext(item, queue = queue)
            else player.enqueue(item, queue = queue)
            true
        }
    }

    override fun skip(): Boolean {
        val svc = service ?: return false
        return runOnMainBlocking(SKIP_TIMEOUT_MS, false) {
            svc.handlePlayNextRequestedByUser("SessionHost.skip")
            true
        }
    }

    /**
     * Cover locali dell'host (file / content:// della MediaStore o del vault):
     * gli URL http(s) si lasciano scaricare al server (SessionCovers), cosi'
     * gli ospiti senza Internet ricevono comunque la cover tramite l'host.
     * Chiamato da thread IO.
     */
    override fun cover(track: SessionTrack): ByteArray? {
        val url = track.coverUrl?.trim().orEmpty()
        if (url.isBlank()) return null
        if (url.startsWith("http://", ignoreCase = true) ||
            url.startsWith("https://", ignoreCase = true)
        ) return null
        val ctx = service?.applicationContext ?: return null
        return runCatching {
            val bytes = when {
                // content://, file://, android.resource:// ...: qualunque URI
                // leggibile dal ContentResolver dell'host.
                url.contains("://") ->
                    ctx.contentResolver.openInputStream(url.toUri())?.use { it.readBytes() }
                else -> File(url).takeIf { it.isFile }?.readBytes()
            }
            bytes?.takeIf { it.isNotEmpty() && it.size <= MAX_COVER_BYTES }
        }.getOrNull()
    }

    // ─────────────────── interna ───────────────────

    private fun refreshAndNotify(service: PlayerService) {
        refresh(service)
        runCatching { SessionManager.notifyHostChanged() }
    }

    /** Legge now playing + prossimi brani dal player (deve girare sul Main). */
    private fun refresh(service: PlayerService) {
        val player = runCatching { service.hybridPlayer }.getOrNull() ?: return
        val playback = runCatching {
            val item = player.currentMediaItem
            val track = item?.toSessionTrack()
            val duration = player.duration.takeIf { it > 0L && it != C.TIME_UNSET }
            SessionPlayback(
                track = track,
                isPlaying = player.isPlaying,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = duration ?: track?.durationMs,
            )
        }.getOrElse { SessionPlayback() }

        val upcoming = runCatching {
            val count = player.mediaItemCount
            val current = player.currentMediaItemIndex
            val out = ArrayList<SessionTrack>()
            if (count > 0 && current in 0 until count) {
                for (i in (current + 1) until count) {
                    player.getMediaItemAt(i).toSessionTrack()?.let { out.add(it) }
                }
            }
            out.toList()
        }.getOrElse { emptyList() }

        cachedPlayback = playback
        cachedQueue = upcoming
    }

    private fun MediaItem.toSessionTrack(): SessionTrack? {
        val id = mediaId?.takeIf { it.isNotBlank() } ?: return null
        val md = mediaMetadata
        val title = md.title?.toString()?.takeIf { it.isNotBlank() } ?: id
        val artist = md.artist?.toString()?.takeIf { it.isNotBlank() }
        val album = md.albumTitle?.toString()?.takeIf { it.isNotBlank() }
        val cover = md.artworkUri?.toString()
        val durationMs = md.extras?.getString("durationText")
            ?.let { runCatching { durationTextToMillis(it) }.getOrNull() }
            ?.takeIf { it > 0L }
        // Solo informativo (i brani della coda host non vengono ri-accodati)
        val source = if (id.startsWith(LOCAL_KEY_PREFIX)) SOURCE_LOCAL else SOURCE_ONLINE
        return SessionTrack(
            id = id,
            title = title,
            artist = artist,
            album = album,
            coverUrl = cover,
            durationMs = durationMs,
            mediaId = id,
            source = source,
        )
    }

    private fun Song.toSessionTrackLocal(): SessionTrack? {
        if (id.isBlank() || title.isBlank()) return null
        val durationMs = durationText?.let { runCatching { durationTextToMillis(it) }.getOrNull() }
            ?.takeIf { it > 0L }
        return SessionTrack(
            id = id,
            title = title,
            artist = artistsText?.takeIf { it.isNotBlank() },
            coverUrl = thumbnailUrl?.takeIf { it.isNotBlank() },
            durationMs = durationMs,
            mediaId = id,
            source = SOURCE_LOCAL,
        )
    }

    private fun Environment.SongItem.toSessionTrackOnline(): SessionTrack? {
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

    /**
     * Risolve il MediaItem da accodare. La query Room (solo per i brani
     * locali) gira su Dispatchers.IO dentro il contesto del chiamante: non
     * richiede mai il Main thread, quindi e' sicura anche se invocata da Main.
     */
    private fun resolveMediaItem(track: SessionTrack): MediaItem? {
        val mediaId = (track.mediaId ?: track.id).trim()
        if (mediaId.isBlank()) return null
        return when (track.source) {
            SOURCE_LOCAL -> runBlocking {
                withContext(Dispatchers.IO) {
                    runCatching { Database.getSong(mediaId) }.getOrNull()
                }
            }?.asMediaItem
            else -> runCatching { track.toOnlineMediaItem() }.getOrNull()
        }
    }

    /**
     * MediaItem per un risultato online (stessa forma di
     * Environment.SongItem.asMediaItem: mediaId/uri/cacheKey = videoId).
     */
    private fun SessionTrack.toOnlineMediaItem(): MediaItem {
        val vid = (mediaId ?: id).trim()
        val durText = durationMs?.takeIf { it > 0L }?.let { ms ->
            val totalSec = (ms / 1000).toInt()
            "%d:%02d".format(totalSec / 60, totalSec % 60)
        }
        return MediaItem.Builder()
            .setMediaId(vid)
            .setUri(vid)
            .setCustomCacheKey(vid)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setArtworkUri(coverUrl?.toUri())
                    .setExtras(
                        bundleOf(
                            "durationText" to durText,
                            "isVideo" to false,
                        )
                    )
                    .build()
            )
            .build()
    }
}
