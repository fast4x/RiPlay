package it.fast4x.riplay.ui
import it.fast4x.riplay.ui.theme.RiPlayText

import it.fast4x.riplay.i18n.ds

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import it.fast4x.riplay.styling.DesktopAccent
import it.fast4x.riplay.styling.DesktopAppearance
import it.fast4x.riplay.styling.DesktopMotion
import it.fast4x.riplay.styling.DesktopThemeMode
import it.fast4x.riplay.utils.DesktopEqualizer
import it.fast4x.riplay.utils.DesktopOnboarding
import it.fast4x.riplay.utils.DesktopPlayerSettings
import it.fast4x.riplay.utils.DesktopRepeatMode
import it.fast4x.riplay.utils.DesktopShortcuts
import it.fast4x.riplay.ui.components.AddToPlaylistDialog
import it.fast4x.riplay.ui.components.CommandPaletteOverlay
import it.fast4x.riplay.ui.components.DesktopOnboardingOverlay
import it.fast4x.riplay.ui.components.PaletteCommand
import it.fast4x.riplay.ui.components.ShortcutsCheatSheetOverlay
import it.fast4x.riplay.ui.pages.HistoryPage
import it.fast4x.riplay.ui.pages.NewReleasesPage
import it.fast4x.riplay.ui.pages.SettingsTab
import it.fast4x.riplay.ui.pages.StatisticsPage
import androidx.compose.foundation.focusable
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Tune
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import it.fast4x.riplay.ui.theme.RiPlayBackground
import it.fast4x.riplay.ui.theme.RiPlayDivider
import it.fast4x.riplay.ui.theme.RiPlayPanel
import it.fast4x.riplay.ui.theme.RiPlaySurface
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Event
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.data.models.Song
import it.fast4x.environment.Environment
import it.fast4x.riplay.utils.asSong
import it.fast4x.riplay.commonutils.LOCAL_KEY_PREFIX
import it.fast4x.riplay.styling.Dimensions.layoutColumnBottomPadding
import it.fast4x.riplay.styling.Dimensions.layoutColumnTopPadding
import it.fast4x.riplay.styling.Dimensions.layoutColumnsHorizontalPadding
import it.fast4x.riplay.ui.bars.DesktopSection
import it.fast4x.riplay.ui.bars.DesktopNavigationBar
import it.fast4x.riplay.ui.components.PlayQueuePanel
import it.fast4x.riplay.items.LocalQueuedSongIds
import it.fast4x.riplay.ui.components.RiPlayAccent
import it.fast4x.riplay.ui.components.desktopScale
import it.fast4x.riplay.ui.components.rememberDesktopPressScale
import it.fast4x.riplay.ui.pages.AlbumsPage
import it.fast4x.riplay.ui.pages.ArtistsPage
import it.fast4x.riplay.ui.pages.HomePageOnline
import it.fast4x.riplay.ui.pages.LocalSongsPage
import it.fast4x.riplay.ui.pages.PlaylistsPage
import it.fast4x.riplay.ui.pages.PlaylistSongsPage
import it.fast4x.riplay.ui.pages.SettingsPage
import it.fast4x.riplay.ui.pages.SongsPage
import it.fast4x.riplay.ui.screens.AlbumScreen
import it.fast4x.riplay.ui.screens.ArtistScreen
import it.fast4x.riplay.ui.screens.ArtistItemsScreen
import it.fast4x.riplay.ui.screens.ArtistSectionRequest
import it.fast4x.riplay.ui.screens.DesktopPlayerOverlay
import it.fast4x.riplay.ui.screens.MoodScreen
import it.fast4x.riplay.ui.screens.PlaylistScreen
import it.fast4x.riplay.ui.screens.PodcastScreen
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.interaction.MutableInteractionSource
import it.fast4x.riplay.enums.ThumbnailRoundness
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowScope
import androidx.compose.ui.window.WindowState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import it.fast4x.riplay.server.DesktopSessionHost
import it.fast4x.riplay.server.syncDesktopRelayQueue
import it.fast4x.riplay.utils.DesktopUpdateChecker
import it.fast4x.riplay.utils.DesktopPlaybackHub
import it.fast4x.riplay.utils.DesktopMediaIntegrations
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import it.fast4x.environment.models.bodies.NextBody
import it.fast4x.environment.requests.nextPage
import it.fast4x.riplay.player.player.DesktopPlayerEngine
import it.fast4x.riplay.ui.pages.SearchPage
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import it.fast4x.riplay.player.player.DesktopVideoSource
import player.PlayerInputDialog
import it.fast4x.riplay.player.player.DesktopPlayerManager
import riplay.composeapp.generated.resources.Res
import riplay.composeapp.generated.resources.arrow_left
import riplay.composeapp.generated.resources.back

const val QUEUE_MAX_ITEMS = 50

const val AUTO_RADIO_THRESHOLD = 3

const val AUTO_RADIO_COOLDOWN_MS = 30_000L

data class QueuedSong(
    val uid: Long,
    val song: Song
)

/**
 * Navigazione desktop in stile ANDROID.
 */
@Composable
fun ThreeColumnsApp(
    windowScope: WindowScope? = null,
    windowState: WindowState? = null,
    onMinimize: () -> Unit = {},
    onToggleMaximize: () -> Unit = {},
    onClose: () -> Unit = {}
) {

    val db = remember { Database }

    val coroutineScope by remember { mutableStateOf(CoroutineScope(Dispatchers.IO)) }

    var videoId by remember { mutableStateOf("") }
    var nowPlayingSong by remember { mutableStateOf<Song?>(null) }

    val playQueue = remember { mutableStateListOf<QueuedSong>() }
    val queueUidCounter = remember { AtomicLong(0) }
    fun makeQueued(song: Song) = QueuedSong(queueUidCounter.incrementAndGet(), song)

    var playingUid by remember { mutableStateOf<Long?>(null) }

    val autoAdvanceRef = remember { mutableStateOf<(() -> Unit)?>(null) }

    val playerManager = remember { DesktopPlayerManager() }

    remember(playerManager) {
        playerManager.kcef.onEnded = { autoAdvanceRef.value?.invoke() }
        playerManager.vlcj.onEnded = { autoAdvanceRef.value?.invoke() }
        true
    }

    // Equalizer: applicato al controller VLCJ (motore locale) a ogni cambio
    LaunchedEffect(DesktopEqualizer.enabled, DesktopEqualizer.preset) {
        DesktopEqualizer.applyTo(playerManager.vlcj)
    }

    var updateAvailable by remember { mutableStateOf<DesktopUpdateChecker.UpdateCheckResult.Available?>(null) }
    var updateBannerClosed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(6_000L)
        runCatching { DesktopUpdateChecker.check() }
            .getOrNull()
            ?.let { if (it is DesktopUpdateChecker.UpdateCheckResult.Available) updateAvailable = it }
    }

    var currentSection by remember { mutableStateOf(DesktopSection.HOME) }
    var detailPage by remember { mutableStateOf<DesktopDetail?>(null) }
    // Tab iniziale delle Impostazioni (usata dall'onboarding: Account/Aspetto)
    var settingsInitialTab by remember { mutableStateOf(SettingsTab.GENERAL) }
    // Query di ricerca in arrivo dalla Command Palette (Ctrl+K)
    var pendingSearchQuery by remember { mutableStateOf<String?>(null) }
    // Input manuale del player (dialog "Apri media": URL/ID YouTube, file, stream)
    val manualInput = remember { mutableStateOf("") }
    // Focus del contenuto radice: riceve le scorciatoie non consumate dai campi di testo
    val rootFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(350)
        runCatching { rootFocusRequester.requestFocus() }
    }
    // Pool del ciclo di riproduzione per repeat ALL (brani passati per la coda)
    val repeatPool = remember { mutableStateListOf<Song>() }
    fun registerRepeat(song: Song) {
        if (repeatPool.none { it.id == song.id }) {
            repeatPool.add(song)
            if (repeatPool.size > 200) repeatPool.removeAt(0)
        }
    }

    // Tema "Sistema": ricontrolla periodicamente il tema del sistema operativo
    // (Windows: registro, macOS: defaults, Linux: gsettings) e aggiorna la UI.
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(5_000L)
            if (DesktopAppearance.mode == DesktopThemeMode.System) {
                DesktopAppearance.refreshSystemTheme()
            }
        }
    }

    // Accent dinamico dalla copertina (opzione in Aspetto): a ogni cambio brano
    // estrae il colore dominante dell'artwork e lo applica a tutta la UI.
    LaunchedEffect(nowPlayingSong?.thumbnailUrl, DesktopAppearance.dynamicCoverAccent) {
        if (!DesktopAppearance.dynamicCoverAccent) return@LaunchedEffect
        val url = nowPlayingSong?.thumbnailUrl
        if (url.isNullOrBlank()) return@LaunchedEffect
        val extracted = DesktopAppearance.extractCoverAccent(url)
        if (extracted != null) {
            DesktopAppearance.coverAccentState.value = extracted
            println("[RiPlay-Appearance] accent dalla copertina: ${DesktopAccent.toHex(extracted)}")
        }
    }

    var playerExpanded by remember { mutableStateOf(false) }

    var videoWidened by remember { mutableStateOf(false) }

    var queuePanelOpen by remember { mutableStateOf(false) }

    val songHistory = remember { mutableStateListOf<String>() }
    var historyIndex by remember { mutableStateOf(-1) }
    fun pushHistory(id: String) {
        val current = songHistory.getOrNull(historyIndex)
        if (current == id) return
        while (songHistory.size > historyIndex + 1) {
            songHistory.removeAt(songHistory.lastIndex)
        }
        songHistory.add(id)
        historyIndex = songHistory.lastIndex
    }
    val onHistoryPrevious: () -> Unit = {
        if (historyIndex > 0) {
            historyIndex--
            videoId = songHistory[historyIndex]
        }
    }

    fun playFromQueue(song: Song) {
        val idx = playQueue.indexOfFirst { it.song.id == song.id }
        if (idx >= 0) playingUid = playQueue[idx].uid
        registerRepeat(song)
        pushHistory(song.id)
        videoId = song.id
        coroutineScope.launch {
            db.upsert(song)
        }
        println("ThreeColumnsApp playFromQueue videoId $videoId (coda: ${playQueue.size}, marcato: $playingUid)")
    }

    val advanceQueue: () -> Unit = {
        val endedId = videoId
        // Repeat ONE: riavvia il brano corrente da capo senza consumare la coda
        val handledRepeatOne = if (
            DesktopPlayerSettings.repeatMode == DesktopRepeatMode.One && endedId.isNotBlank()
        ) {
            val restarted = runCatching {
                playerManager.active.seekTo(0L)
                playerManager.active.play()
                true
            }.getOrDefault(false)
            if (restarted) println("[RiPlay-Queue] repeat ONE: riavvio '$endedId'")
            restarted
        } else false

        if (!handledRepeatOne) {
            val markedIdx = playingUid
                ?.let { uid -> playQueue.indexOfFirst { it.uid == uid } } ?: -1
            if (markedIdx >= 0 && playQueue[markedIdx].song.id == endedId) {
                playQueue.removeAt(markedIdx)
                playingUid = null
            }
            // Repeat ALL: a coda esaurita si ricomincia dal pool di sessione
            if (playQueue.isEmpty() &&
                DesktopPlayerSettings.repeatMode == DesktopRepeatMode.All &&
                repeatPool.isNotEmpty()
            ) {
                val refill = if (DesktopPlayerSettings.shuffleEnabled) repeatPool.shuffled() else repeatPool.toList()
                refill.forEach { s -> playQueue.add(makeQueued(s)) }
                println("[RiPlay-Queue] repeat ALL: ricarico ${playQueue.size} brani del ciclo")
            }
            // Shuffle: il prossimo brano viene scelto a caso tra quelli in coda
            val next = if (DesktopPlayerSettings.shuffleEnabled) playQueue.randomOrNull() else playQueue.firstOrNull()
            next?.let { playFromQueue(it.song) }
        }
    }
    autoAdvanceRef.value = advanceQueue

    // Il routing verso il motore non deve dipendere dalla composizione:
    // con la finestra nascosta nel tray la ricomposizione si congela e il
    // brano successivo non verrebbe mai inviato a KCEF/VLCJ. Questo watcher
    // osserva gli stessi input fuori dalla composizione e chiama il medesimo
    // route() idempotente: a finestra visibile si deduplica con l'effetto di
    // DesktopVideoSource, a finestra nascosta invia lui il brano successivo.
    val watcherLastVideoId = remember { AtomicReference<String?>(null) }
    // STEP 3ao: ultimo brano scrobbellato in questa sessione (nessuna doppia
    // scrobbellatura su re-route dello stesso videoId)
    val lastScrobbledVideoId = remember { AtomicReference<String?>(null) }
    remember(playerManager) {
        coroutineScope.launch {
            snapshotFlow { videoId to nowPlayingSong }
                .collect { (vid, song) ->
                    val prev = watcherLastVideoId.getAndSet(vid)
                    if (vid.isNotBlank() && vid != prev) {
                        println(
                            "[RiPlay-Queue] invio al motore indipendente dalla finestra: " +
                                    "'${prev ?: ""}' -> '$vid'"
                        )
                    }
                    // primo route: immediato (la Song serve solo ai brani locali)
                    playerManager.route(song, vid, "")
                    // STEP 3ao: brano da consegnare alle integrazioni (scrobble
                    // e presence): al primo giro e' la song in memoria, appena
                    // dopo e' quella risolta dal db (titoli/artisti veri)
                    var integrationSong = song
                    if (vid.isNotBlank()) {
                        // secondo route: con la Song letta dal db (percorsi e UI)
                        var resolved = song
                        var tries = 0
                        while ((resolved == null || resolved.id != vid) && tries < 4) {
                            delay(300)
                            resolved = db.getSong(vid)
                            tries++
                        }
                        if (resolved != null && resolved.id == vid) {
                            if (nowPlayingSong?.id != vid) nowPlayingSong = resolved
                            playerManager.route(resolved, vid, "")
                            integrationSong = resolved
                        }
                    }
                    // STEP 3ao: SCROBBLE + DISCORD PRESENCE sul brano che INIZIA
                    // (solo su cambio brano EFFETTIVO: i re-route dello stesso vid
                    // non devono scrobbellare due volte). Replica PlayerService
                    // Android onMediaItemTransition -> sendScrobble/sendNowPlaying
                    // + updateDiscordPresence. Vedi DesktopMediaIntegrations.
                    if (vid.isNotBlank() && lastScrobbledVideoId.getAndSet(vid) != vid) {
                        runCatching {
                            DesktopMediaIntegrations.onTrackChanged(integrationSong)
                        }.onFailure { println("[RiPlay-MediaIntegrations] errore: ${it.message}") }
                    }
                }
        }
        true
    }

    val onHistoryNext: () -> Unit = {
        if (historyIndex < songHistory.lastIndex) {
            historyIndex++
            videoId = songHistory[historyIndex]
        } else {
            advanceQueue()
        }
    }

    remember(playerManager) {
        DesktopPlaybackHub.manager = playerManager
        DesktopPlaybackHub.onNext = onHistoryNext
        DesktopPlaybackHub.onPrevious = onHistoryPrevious
        DesktopPlaybackHub.currentSongTitle = { nowPlayingSong?.title }
        DesktopPlaybackHub.currentSongThumbnail = { nowPlayingSong?.thumbnailUrl }
        DesktopPlaybackHub.currentSong = { nowPlayingSong }
        // STEP 3ao: avvia il poller play/pausa per la presence Discord
        DesktopMediaIntegrations.start()
        true
    }


    val onToggleVideoMode: (Boolean) -> Unit = { show ->
        playerManager.videoVisible = show
        val current = nowPlayingSong
        if (current != null && current.isVideo != show) {
            coroutineScope.launch {
                db.upsert(current.copy(isAudioOnly = if (show) 0 else 1))
            }
        }
    }

    // Brano scelto da una schermata ONLINE (QuickPics/Album/Artista/
    // Playlist YouTube): va inserito nel db e poi riprodotto
    val onSongClickOnline: (Song) -> Unit = { song ->
        pushHistory(song.id)
        videoId = song.id
        coroutineScope.launch {
            db.upsert(song)
        }
        println("ThreeColumnsApp onSongClick videoId $videoId")
    }

    // Brano gia' presente nel db (SongsPage / playlist locale): solo play
    val onSongClickFromDb: (Song) -> Unit = { song ->
        pushHistory(song.id)
        videoId = song.id
        println("ThreeColumnsApp onSongClick videoId $videoId")
    }

    val onAddToQueue: (Song) -> Unit = { song ->
        playQueue.add(makeQueued(song))
        registerRepeat(song)
        coroutineScope.launch { db.upsert(song) }
        println("ThreeColumnsApp addToQueue '${song.title}' (coda: ${playQueue.size})")
    }

    // Sessione di gruppo (PR 4): il ponte desktop legge da qui la fotografia di
    // now playing + coda (i provider girano sull'EDT, vedi DesktopSessionHost) e
    // delega qui l'inserimento in coda dei brani approvati dagli ospiti.
    remember(playerManager) {
        DesktopSessionHost.register(
            stateProvider = {
                DesktopSessionHost.State(
                    nowPlaying = nowPlayingSong,
                    queue = playQueue.map { DesktopSessionHost.Entry(it.song, it.uid) },
                    playingUid = playingUid,
                )
            },
            addToQueue = { song -> onAddToQueue(song) },
        )
        true
    }

    val onEnqueueAll: (List<Song>) -> Unit = { songs ->
        val toAdd = songs
            .distinctBy { it.id }
            .filter { s -> playQueue.none { it.song.id == s.id } }
            .take(DesktopPlayerSettings.maxQueueItems)
        toAdd.forEach { s ->
            playQueue.add(makeQueued(s))
            registerRepeat(s)
            coroutineScope.launch { db.upsert(s) }
        }
        println("ThreeColumnsApp enqueueAll +${toAdd.size} brani (coda: ${playQueue.size})")
    }

    val onQueueMove: (Long, Long) -> Unit = { fromUid, toUid ->
        val from = playQueue.indexOfFirst { it.uid == fromUid }
        val to = playQueue.indexOfFirst { it.uid == toUid }
        if (from >= 0 && to >= 0 && from != to) {
            playQueue.add(to, playQueue.removeAt(from))
        }
    }


    val onPlayCollection: (List<Song>, Song) -> Unit = { songs, start ->
        playQueue.clear()
        playingUid = null

        val startItem = makeQueued(start)
        playQueue.add(startItem)
        playingUid = startItem.uid
        registerRepeat(start)
        songs
            .filter { it.id != start.id }
            .distinctBy { it.id }
            .take(DesktopPlayerSettings.maxQueueItems)
            .forEach { s ->
                playQueue.add(makeQueued(s))
                registerRepeat(s)
                coroutineScope.launch { db.upsert(s) }
            }
        onSongClickOnline(start)
        println("ThreeColumnsApp playCollection '${start.title}' + ${playQueue.size} brani in coda")
    }


    var radioLoading by remember { mutableStateOf(false) }
    var radioFeedback by remember { mutableStateOf<String?>(null) }

    // Interruttore auto-radio (persistito in DesktopPlayerSettings, tab Player)
    val autoRadioEnabled = DesktopPlayerSettings.autoRadioEnabled
    val onToggleAutoRadio: () -> Unit = {
        DesktopPlayerSettings.setAutoRadio(!DesktopPlayerSettings.autoRadioEnabled)
        println("[RiPlay-AutoRadio] interruttore: ${DesktopPlayerSettings.autoRadioEnabled}")
    }

    fun requestRadioSongs(auto: Boolean) {
        val current = nowPlayingSong ?: return
        if (radioLoading) return
        // la radio esiste solo per i brani ONLINE: i file locali (prefisso
        // "local:") non hanno brani simili
        if (current.id.startsWith(LOCAL_KEY_PREFIX)) {
            if (!auto) {
                radioFeedback = ds("radio.unavailable")
                coroutineScope.launch {
                    delay(3000)
                    radioFeedback = null
                }
            }
            return
        }
        coroutineScope.launch {
            radioLoading = true
            try {
                val page = Environment.nextPage(NextBody(videoId = current.id))?.getOrNull()
                val similar = page?.itemsPage?.items
                    .orEmpty()
                    .map { it.asSong }
                    .filter { it.id.isNotBlank() && it.id != current.id }
                    .distinctBy { it.id }
                    .filter { s -> playQueue.none { it.song.id == s.id } && s.id != current.id }
                similar.forEach { s ->
                    playQueue.add(makeQueued(s))
                    db.upsert(s)
                }
                radioFeedback =
                    if (similar.isEmpty()) ds("radio.none_found")
                    else if (auto) ds("radio.auto_added", "n" to similar.size)
                    else ds("radio.added", "n" to similar.size)
                println(
                    "[RiPlay-Radio]" + (if (auto) " [AUTO]" else "") +
                            " +${similar.size} brani simili in coda (coda: ${playQueue.size})"
                )

                val enginePlaying = playerManager.active.state.value.isPlaying
                if (auto && similar.isNotEmpty() && !enginePlaying) {
                    println("[RiPlay-Radio] [AUTO] player fermo: riparte la riproduzione")
                    advanceQueue()
                }
                delay(3000)
                radioFeedback = null
            } catch (e: Exception) {
                println("[RiPlay-Radio] errore: $e")
                if (!auto) {
                    radioFeedback = ds("radio.unavailable")
                    delay(3000)
                    radioFeedback = null
                }
            } finally {
                radioLoading = false
            }
        }
    }

    val onAddRadio: () -> Unit = { requestRadioSongs(auto = false) }


    val lastAutoRadioAtMs = remember { mutableStateOf(0L) }
    LaunchedEffect(playQueue.size, videoId, autoRadioEnabled) {
        if (!autoRadioEnabled) return@LaunchedEffect
        // niente riproduzione attiva (avvio, brano in cue mai partito):
        // l'auto-radio parte solo con la musica davvero in corso
        if (videoId.isEmpty()) return@LaunchedEffect
        val current = nowPlayingSong ?: return@LaunchedEffect
        if (current.id.startsWith(LOCAL_KEY_PREFIX)) return@LaunchedEffect
        if (playQueue.size > AUTO_RADIO_THRESHOLD) return@LaunchedEffect
        if (radioLoading) return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (now - lastAutoRadioAtMs.value < AUTO_RADIO_COOLDOWN_MS) return@LaunchedEffect
        lastAutoRadioAtMs.value = now
        println(
            "[RiPlay-AutoRadio] coda=${playQueue.size} <= $AUTO_RADIO_THRESHOLD: " +
                    "richiedo brani simili a '${current.title}'"
        )
        requestRadioSongs(auto = true)
    }

    fun openDetail(detail: DesktopDetail) {
        detailPage = detail
    }


    LaunchedEffect(videoId) {
        if (videoId.isEmpty()) return@LaunchedEffect
        // il brano ONLINE arriva al db con un piccolo ritardo (upsert
        // asincrono al click): brevi ritenti prima di arrendersi
        var song = db.getSong(videoId)
        var tries = 0
        while (song == null && tries < 4) {
            delay(300)
            song = db.getSong(videoId)
            tries++
        }
        nowPlayingSong = song
        println("nowPlayingSong $nowPlayingSong")
        if (song == null) return@LaunchedEffect

        // (a) evento di ascolto (storico/ordinamento DatePlayed)
        db.insert(
            Event(
                songId = song.id,
                timestamp = System.currentTimeMillis(),
                playTime = song.totalPlayTimeMs
            )
        )
        // +1 ms: il brano passa il filtro totalPlayTimeMs > 0 della pagina Songs
        db.incrementTotalPlayTimeMs(song.id, 1)
        println("[RiPlay-Storico] registrato ascolto '${song.title}' (Event + totalPlayTimeMs)")

        // (b) accumulo del tempo di ascolto mentre il brano suona davvero
        while (isActive) {
            delay(5_000L)
            if (playerManager.active.state.value.isPlaying && videoId == song.id) {
                db.incrementTotalPlayTimeMs(song.id, 5_000L)
            }
        }
    }


    LaunchedEffect(Unit) {
        val saved = loadSavedQueueIds()
        if (saved.isNotEmpty()) {
            val restored = saved.mapNotNull { db.getSong(it) }
            restored.forEach { playQueue.add(makeQueued(it)) }
            println("ThreeColumnsApp coda ripristinata: ${restored.size} brani")
            restored.firstOrNull()?.let { primo ->
                if (playerManager.cueForStartup(primo)) {
                    nowPlayingSong = primo
                    println(
                        "ThreeColumnsApp primo brano della coda caricato nel player SENZA avviarlo: " +
                                "'${primo.title}' (partira' col play)"
                    )
                }
            }
        }
    }

    LaunchedEffect(playQueue.toList()) {
        kotlinx.coroutines.withContext(Dispatchers.IO) {
            delay(300)
            saveQueueIds(playQueue.map { it.song.id })
        }
    }

    // Server di streaming locale (Relay, modulo condiviso relayserver): ogni
    // mutazione della coda (o cambio brano) aggiorna la whitelist e l'ordine
    // della playlist M3U servita agli player esterni (VLC, browser, altri
    // RiPlay). Stesso ruolo di PlayerService.syncQueueToRelay su Android;
    // registro aggiornato anche con il server spento, cosi' attivando il
    // setting la playlist e' subito corretta (nessun costo: struttura in memoria).
    LaunchedEffect(Unit) {
        snapshotFlow { playQueue.toList() to nowPlayingSong }
            .collect { (queue, playing) ->
                syncDesktopRelayQueue(playing, queue.map { it.song })
            }
    }


    val activeEngineState by playerManager.active.state.collectAsState()
    LaunchedEffect(activeEngineState.isPlaying) {
        if (!activeEngineState.isPlaying) return@LaunchedEffect
        val cued = playerManager.cuedVideoId ?: return@LaunchedEffect
        if (videoId.isNotEmpty()) return@LaunchedEffect
        val song = nowPlayingSong
        if (song == null || song.id != cued) return@LaunchedEffect
        playerManager.confirmCuedPlayback()

        val idx = playQueue.indexOfFirst { it.song.id == cued }
        if (idx >= 0) playingUid = playQueue[idx].uid
        pushHistory(cued)
        videoId = cued
        println(
            "ThreeColumnsApp brano in cue AVVIATO col play dell'utente: '$cued' " +
                    "(coda: ${playQueue.size})"
        )
    }

    // Navigazione centralizzata (usata da rail, palette e scorciatoie)
    val navigateTo: (DesktopSection, SettingsTab?) -> Unit = { section, tab ->
        currentSection = section
        detailPage = null
        if (tab != null) settingsInitialTab = tab
        else if (section == DesktopSection.SETTINGS) settingsInitialTab = SettingsTab.GENERAL
    }

    // Scorciatoie a livello Compose (bubble phase: i campi di testo le
    // consumano per prime, quindi Spazio/lettere non disturbano la digitazione)
    val handleRootKey: (KeyEvent) -> Boolean = { event ->
        if (event.type != KeyEventType.KeyDown) {
            false
        } else if (DesktopShortcuts.paletteVisibleState.value ||
            DesktopShortcuts.cheatSheetVisibleState.value ||
            DesktopShortcuts.openMediaDialogVisibleState.value ||
            DesktopOnboarding.visibleState.value
        ) {
            if (event.key == Key.Escape) {
                DesktopShortcuts.hideOverlays()
                true
            } else false
        } else {
            val ctrl = event.isCtrlPressed
            val shift = event.isShiftPressed
            when {
                ctrl && event.key == Key.K -> {
                    DesktopShortcuts.togglePalette(); true
                }
                ctrl && event.key == Key.O -> {
                    DesktopShortcuts.toggleOpenMediaDialog(); true
                }
                event.key == Key.F1 -> {
                    DesktopShortcuts.toggleCheatSheet(); true
                }
                event.key == Key.Spacebar -> DesktopPlaybackHub.togglePlayPause()
                ctrl && event.key == Key.DirectionRight -> {
                    onHistoryNext(); true
                }
                ctrl && event.key == Key.DirectionLeft -> {
                    onHistoryPrevious(); true
                }
                shift && event.key == Key.DirectionRight -> DesktopPlaybackHub.seekBy(5_000L)
                shift && event.key == Key.DirectionLeft -> DesktopPlaybackHub.seekBy(-5_000L)
                ctrl && event.key == Key.DirectionUp -> DesktopPlaybackHub.adjustVolume(0.05f)
                ctrl && event.key == Key.DirectionDown -> DesktopPlaybackHub.adjustVolume(-0.05f)
                ctrl && event.key == Key.F -> {
                    navigateTo(DesktopSection.SEARCH, null); true
                }
                !ctrl && !shift && event.key == Key.S -> {
                    DesktopPlayerSettings.setShuffleEnabled(!DesktopPlayerSettings.shuffleEnabled); true
                }
                !ctrl && !shift && event.key == Key.R -> {
                    DesktopPlayerSettings.cycleRepeatMode(); true
                }
                !ctrl && !shift && event.key == Key.Q -> {
                    queuePanelOpen = !queuePanelOpen; true
                }
                else -> false
            }
        }
    }

    // Comandi della Command Palette (Ctrl+K): navigazione, impostazioni,
    // riproduzione, aspetto e guida scorciatoie.
    val paletteCommands: List<PaletteCommand> = buildList {
        val navSub = ds("palette.group.navigation")
        add(PaletteCommand("nav_home", ds("nav.home"), navSub, icon = Icons.Filled.Home, keywords = "home avvio inizio", run = { navigateTo(DesktopSection.HOME, null) }))
        add(PaletteCommand("nav_new", ds("nav.new_releases"), navSub, icon = Icons.Filled.NewReleases, keywords = "nuove uscite novita album", run = { navigateTo(DesktopSection.NEW_RELEASES, null) }))
        add(PaletteCommand("nav_search", ds("nav.search"), navSub, icon = Icons.Filled.Search, keywords = "cerca ricerca", run = { navigateTo(DesktopSection.SEARCH, null) }))
        add(PaletteCommand("nav_songs", ds("nav.songs"), navSub, icon = Icons.Filled.QueueMusic, keywords = "brani canzoni", run = { navigateTo(DesktopSection.SONGS, null) }))
        add(PaletteCommand("nav_artists", ds("nav.artists"), navSub, icon = Icons.Filled.AccountCircle, keywords = "artisti", run = { navigateTo(DesktopSection.ARTISTS, null) }))
        add(PaletteCommand("nav_albums", ds("nav.albums"), navSub, icon = Icons.Filled.LibraryMusic, keywords = "album", run = { navigateTo(DesktopSection.ALBUMS, null) }))
        add(PaletteCommand("nav_playlists", ds("nav.playlists"), navSub, icon = Icons.Filled.LibraryMusic, keywords = "playlist", run = { navigateTo(DesktopSection.PLAYLISTS, null) }))
        add(PaletteCommand("nav_local", ds("nav.local"), navSub, icon = Icons.Filled.Folder, keywords = "locali file cartelle", run = { navigateTo(DesktopSection.LOCAL, null) }))
        add(PaletteCommand("nav_stats", ds("nav.statistics"), navSub, icon = Icons.Filled.GraphicEq, keywords = "statistiche ascolti", run = { navigateTo(DesktopSection.STATISTICS, null) }))
        add(PaletteCommand("nav_history", ds("nav.history"), navSub, icon = Icons.Filled.History, keywords = "cronologia storico", run = { navigateTo(DesktopSection.HISTORY, null) }))
        add(PaletteCommand("nav_settings", ds("nav.settings"), navSub, icon = Icons.Filled.Settings, keywords = "impostazioni preferenze", run = { navigateTo(DesktopSection.SETTINGS, null) }))

        val settingsSub = ds("nav.settings")
        add(PaletteCommand("tab_general", ds("settings.tab.general"), settingsSub, icon = Icons.Filled.Tune, keywords = "generale", run = { navigateTo(DesktopSection.SETTINGS, SettingsTab.GENERAL) }))
        add(PaletteCommand("tab_player", ds("settings.tab.player"), settingsSub, icon = Icons.Filled.PlayArrow, keywords = "player equalizer shuffle", run = { navigateTo(DesktopSection.SETTINGS, SettingsTab.PLAYER) }))
        add(PaletteCommand("tab_appearance", ds("settings.tab.appearance"), settingsSub, icon = Icons.Filled.Palette, keywords = "aspetto tema colori", run = { navigateTo(DesktopSection.SETTINGS, SettingsTab.ASPETTO) }))
        add(PaletteCommand("tab_data", ds("settings.tab.data"), settingsSub, icon = Icons.Filled.Folder, keywords = "dati backup", run = { navigateTo(DesktopSection.SETTINGS, SettingsTab.DATA) }))
        add(PaletteCommand("tab_network", ds("settings.tab.network"), settingsSub, icon = Icons.Filled.Share, keywords = "rete locale lan wifi relay server streaming music assistant sessione gruppo", run = { navigateTo(DesktopSection.SETTINGS, SettingsTab.NETWORK) }))
        add(PaletteCommand("tab_accounts", ds("settings.tab.accounts"), settingsSub, icon = Icons.Filled.AccountCircle, keywords = "account login webdav lastfm", run = { navigateTo(DesktopSection.SETTINGS, SettingsTab.ACCOUNTS) }))
        add(PaletteCommand("tab_about", ds("settings.tab.about"), settingsSub, icon = Icons.Filled.Info, keywords = "info aggiornamenti about", run = { navigateTo(DesktopSection.SETTINGS, SettingsTab.ABOUT) }))

        val playSub = ds("palette.group.playback")
        add(PaletteCommand("playpause", ds("palette.action.playpause"), playSub, hint = "Space", icon = Icons.Filled.PlayArrow, keywords = "play pausa riproduci", run = { DesktopPlaybackHub.togglePlayPause() }))
        add(PaletteCommand("next", ds("player.next"), playSub, hint = "Ctrl+→", icon = Icons.Filled.QueueMusic, keywords = "successivo avanti next", run = { onHistoryNext() }))
        add(PaletteCommand("prev", ds("player.previous"), playSub, hint = "Ctrl+←", icon = Icons.Filled.QueueMusic, keywords = "precedente indietro previous", run = { onHistoryPrevious() }))
        add(
            PaletteCommand(
                "shuffle",
                if (DesktopPlayerSettings.shuffleEnabled) ds("palette.action.shuffle_off")
                else ds("palette.action.shuffle_on"),
                playSub, hint = "S", icon = Icons.Filled.Shuffle, keywords = "shuffle casuale random",
                run = { DesktopPlayerSettings.setShuffleEnabled(!DesktopPlayerSettings.shuffleEnabled) }
            )
        )
        add(
            PaletteCommand(
                "repeat",
                ds("palette.action.repeat", "mode" to ds("settings.player.repeat.${DesktopPlayerSettings.repeatMode.key}")),
                playSub, hint = "R", icon = Icons.Filled.Repeat, keywords = "repeat ripeti loop ciclo",
                run = { DesktopPlayerSettings.cycleRepeatMode() }
            )
        )
        add(PaletteCommand("queue", ds("palette.action.queue"), playSub, hint = "Q", icon = Icons.Filled.QueueMusic, keywords = "coda queue accoda", run = { queuePanelOpen = !queuePanelOpen }))
        add(PaletteCommand("open_media", ds("palette.action.open_media"), playSub, hint = "Ctrl+O", icon = Icons.Filled.Link, keywords = "apri media url file link cartella stream video youtube", run = { DesktopShortcuts.toggleOpenMediaDialog() }))
        if (nowPlayingSong != null) {
            add(PaletteCommand("player_full", ds("palette.action.player_full"), playSub, icon = Icons.Filled.PlayArrow, keywords = "player full schermo intero espandi", run = { playerExpanded = true }))
        }

        val lookSub = ds("palette.group.appearance")
        DesktopThemeMode.entries.forEach { mode ->
            add(
                PaletteCommand(
                    "theme_${mode.key}",
                    ds("palette.action.theme", "name" to ds("settings.appearance.theme.${mode.key}")),
                    lookSub, icon = Icons.Filled.Palette, keywords = "tema aspetto scuro chiaro system ${mode.key}",
                    run = { DesktopAppearance.setMode(mode) }
                )
            )
        }

        val helpSub = ds("palette.group.help")
        add(PaletteCommand("shortcuts", ds("shortcuts.title"), helpSub, hint = "F1", icon = Icons.Filled.Info, keywords = "scorciatoie tasti guida help tastiera", run = { DesktopShortcuts.toggleCheatSheet() }))
    }

    Box(
        Modifier
            .fillMaxSize()
            .focusRequester(rootFocusRequester)
            .focusable()
            .onKeyEvent { event -> handleRootKey(event) }
    ) {

        val queuedSongIds = playQueue.map { it.song.id }.toSet()
        CompositionLocalProvider(LocalQueuedSongIds provides queuedSongIds) {

        Column(Modifier.fillMaxSize()) {
            RiPlayWindowTitleBar(
                windowScope = windowScope,
                maximized = windowState?.placement == WindowPlacement.Maximized,
                onMinimize = onMinimize,
                onToggleMaximize = onToggleMaximize,
                onClose = onClose
            )
            Scaffold(
            containerColor = RiPlayBackground,
            contentColor = RiPlayText.copy(alpha = 0.85f)
        ) { innerPadding ->

            Box(
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
            Row(Modifier.fillMaxSize()) {

                PlayerPanel(widened = videoWidened) {
                    DesktopVideoSource(
                        modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                        videoId = videoId,
                        song = nowPlayingSong,
                        manager = playerManager,
                        browserHiddenByOverlay = playerExpanded,
                        onCoverClick = {
                            if (nowPlayingSong != null) playerExpanded = true
                        },
                        onToggleVideo = onToggleVideoMode,
                        onAddRadio = onAddRadio,
                        radioLoading = radioLoading,
                        radioFeedback = radioFeedback,
                        onPrevious = onHistoryPrevious,
                        onNext = onHistoryNext,
                        canGoPrevious = historyIndex > 0,
                        canGoNext = historyIndex < songHistory.lastIndex || playQueue.isNotEmpty(),
                        onExpand = {
                            if (nowPlayingSong != null) playerExpanded = true
                        },
                        widened = videoWidened,
                        onToggleWiden = { videoWidened = !videoWidened },
                        onOpenMedia = { DesktopShortcuts.toggleOpenMediaDialog() },
                        manualInputState = manualInput
                    )
                }


                if (!videoWidened) {
                    VerticalDivider(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp),
                        color = RiPlayDivider.copy(alpha = 0.6f)
                    )
                }

                // Rail di navigazione laterale (sostituisce la barra in basso):
                // resta visibile anche con la coda aperta, tra player e contenuto.
                DesktopNavigationBar(
                    currentSection = currentSection,
                    onSectionSelected = { section ->
                        currentSection = section
                        detailPage = null
                        if (section == DesktopSection.SETTINGS) {
                            settingsInitialTab = SettingsTab.GENERAL
                        }
                    }
                )

                VerticalDivider(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp),
                    color = RiPlayDivider.copy(alpha = 0.45f)
                )

                DestinationPanel(
                    modifier = Modifier.weight(1f),
                    currentSection = currentSection,
                    detailPage = detailPage,
                    settingsInitialTab = settingsInitialTab,
                    pendingSearchQuery = pendingSearchQuery,
                    onSearchQueryConsumed = { pendingSearchQuery = null },
                    onBackToSection = { detailPage = null },
                    onSongClickOnline = onSongClickOnline,
                    onSongClickFromDb = onSongClickFromDb,
                    onAddToQueue = onAddToQueue,
                    onPlayCollection = onPlayCollection,
                    onEnqueueAll = onEnqueueAll,
                    onOpenDetail = { openDetail(it) }
                )


                if (!videoWidened) {
                    AnimatedVisibility(
                        visible = queuePanelOpen,
                        enter = slideInHorizontally(DesktopMotion.enterTween()) { it } +
                                fadeIn(DesktopMotion.enterTween()),
                        exit = slideOutHorizontally(DesktopMotion.exitTween()) { it } +
                                fadeOut(DesktopMotion.exitTween())
                    ) {
                        Row {
                            VerticalDivider(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(1.dp),
                                color = RiPlayDivider.copy(alpha = 0.6f)
                            )
                            PlayQueuePanel(
                                queue = playQueue.toList(),
                                onPlay = { song -> playFromQueue(song) },
                                onRemove = { song ->
                                    val idx = playQueue.indexOfFirst { it.song.id == song.id }
                                    if (idx >= 0) {
                                        if (playQueue[idx].uid == playingUid) playingUid = null
                                        playQueue.removeAt(idx)
                                    }
                                },
                                onClear = {
                                    playingUid = null
                                    playQueue.clear()
                                },
                                onMove = onQueueMove,
                                playingUid = playingUid,
                                autoRadioEnabled = autoRadioEnabled,
                                onToggleAutoRadio = onToggleAutoRadio,
                                onClose = { queuePanelOpen = false },
                                topPadding = 0.dp
                            )
                        }
                    }
                }
            }

                if (!videoWidened && !queuePanelOpen) {
                    QueueButton(
                        count = playQueue.size,
                        onClick = { queuePanelOpen = true },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 16.dp)
                    )
                }
            }
        }
        }


        if (nowPlayingSong != null) {
            DesktopPlayerOverlay(
                visible = playerExpanded,
                song = nowPlayingSong,
                controller = playerManager.active,
                videoVisible = playerManager.videoVisible,
                engineLabel = when (playerManager.engine) {
                    DesktopPlayerEngine.YOUTUBE -> ds("player.online")
                    DesktopPlayerEngine.LOCAL -> ds("player.local")
                },
                onCollapse = { playerExpanded = false },
                canGoPrevious = historyIndex > 0,
                canGoNext = historyIndex < songHistory.lastIndex || playQueue.isNotEmpty(),
                onPrevious = onHistoryPrevious,
                onNext = onHistoryNext,
                queue = playQueue.toList(),
                onQueuePlay = { song -> playFromQueue(song) },
                onQueueRemove = { song ->
                    val idx = playQueue.indexOfFirst { it.song.id == song.id }
                    if (idx >= 0) {
                        if (playQueue[idx].uid == playingUid) playingUid = null
                        playQueue.removeAt(idx)
                    }
                },
                onQueueClear = {
                    playingUid = null
                    playQueue.clear()
                },
                onQueueMove = onQueueMove,
                playingUid = playingUid,
                autoRadioEnabled = autoRadioEnabled,
                onToggleAutoRadio = onToggleAutoRadio,
                onAddRadio = onAddRadio,
                radioLoading = radioLoading,
                radioFeedback = radioFeedback,
                shuffleEnabled = DesktopPlayerSettings.shuffleEnabled,
                onToggleShuffle = {
                    DesktopPlayerSettings.setShuffleEnabled(!DesktopPlayerSettings.shuffleEnabled)
                },
                repeatMode = DesktopPlayerSettings.repeatMode,
                onCycleRepeat = { DesktopPlayerSettings.cycleRepeatMode() }
            )
        }
        }

        AnimatedVisibility(
            visible = updateAvailable != null && !updateBannerClosed,
            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(260)) +
                    androidx.compose.animation.slideInVertically(
                        initialOffsetY = { -it },
                        animationSpec = androidx.compose.animation.core.tween(260)
                    ),
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180)),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            val upd = updateAvailable
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(top = 46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(RiPlaySurface.copy(alpha = 0.96f))
                    .border(
                        1.dp,
                        RiPlayAccent.copy(alpha = 0.45f),
                        RoundedCornerShape(14.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Icon(
                    Icons.Filled.NewReleases,
                    contentDescription = null,
                    tint = RiPlayAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    ds("update.banner_available", "version" to (upd?.versionName ?: "")),
                    color = RiPlayText,
                    fontSize = 13.sp
                )
                Spacer(Modifier.width(12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(RiPlayAccent)
                        .clickable {
                            updateBannerClosed = true
                            DesktopUpdateChecker.openInstallerDownload(upd?.versionName ?: "")
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Icon(
                        Icons.Filled.Download,
                        contentDescription = null,
                        tint = RiPlayText,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        ds("update.banner_download"),
                        color = RiPlayText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.width(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(RiPlayAccent.copy(alpha = 0.16f))
                        .clickable {
                            updateBannerClosed = true
                            DesktopUpdateChecker.openReleasesPage()
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        ds("update.banner_open_releases"),
                        color = RiPlayAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.width(8.dp))
                Icon(
                    Icons.Filled.Close,
                    contentDescription = ds("update.banner_close"),
                    tint = RiPlayText.copy(alpha = 0.55f),
                    modifier = Modifier
                        .size(16.dp)
                        .clickable { updateBannerClosed = true }
                )
            }
        }

        // Dialog "Aggiungi a playlist" aperto dai menu contestuali dei brani
        AddToPlaylistDialog()

        // Dialog "Apri media" (URL/ID YouTube, file locale o stream):
        // sostituisce la barra di input che stava nella colonna del player.
        if (DesktopShortcuts.openMediaDialogVisibleState.value) {
            PlayerInputDialog(
                initialUrl = manualInput.value,
                hasActiveManualInput = manualInput.value.isNotBlank(),
                onDismiss = { DesktopShortcuts.hideOverlays() },
                onPlay = { url ->
                    manualInput.value = url
                    DesktopShortcuts.hideOverlays()
                },
                onClearManual = {
                    manualInput.value = ""
                    DesktopShortcuts.hideOverlays()
                }
            )
        }

        // Onboarding del primo avvio (o riaperto da Impostazioni -> Info)
        if (DesktopOnboarding.visibleState.value) {
            DesktopOnboardingOverlay(
                onGoToAccounts = {
                    currentSection = DesktopSection.SETTINGS
                    settingsInitialTab = SettingsTab.ACCOUNTS
                    detailPage = null
                },
                onGoToLocal = {
                    currentSection = DesktopSection.LOCAL
                    detailPage = null
                },
                onGoToAppearance = {
                    currentSection = DesktopSection.SETTINGS
                    settingsInitialTab = SettingsTab.ASPETTO
                    detailPage = null
                }
            )
        }

        // Command Palette (Ctrl+K)
        if (DesktopShortcuts.paletteVisibleState.value) {
            CommandPaletteOverlay(
                commands = paletteCommands,
                onSearch = { query ->
                    pendingSearchQuery = query
                    navigateTo(DesktopSection.SEARCH, null)
                    DesktopShortcuts.hideOverlays()
                },
                onDismiss = { DesktopShortcuts.hideOverlays() }
            )
        }

        // Cheat-sheet scorciatoie (F1)
        if (DesktopShortcuts.cheatSheetVisibleState.value) {
            ShortcutsCheatSheetOverlay(onDismiss = { DesktopShortcuts.hideOverlays() })
        }
    }
}


@Composable
fun PlayerPanel(
    widened: Boolean = false,
    content: @Composable () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.Start,
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth(if (widened) 1f else 0.23f)
            .padding(horizontal = if (widened) 0.dp else layoutColumnsHorizontalPadding)
            .padding(top = if (widened) 0.dp else layoutColumnTopPadding)
    ) {
        if (!widened) Spacer(Modifier.size(layoutColumnTopPadding))
        Row {
            content()
        }
    }
}


@Composable
private fun QueueButton(
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val scale = rememberDesktopPressScale(
        interactionSource = interactionSource,
        hoverScale = 1.05f,
        pressedScale = 0.94f
    )
    val hasItems = count > 0
    val accent = if (hasItems) RiPlayAccent else RiPlayText.copy(alpha = if (hovered) 0.85f else 0.6f)
    val queueBg by androidx.compose.animation.animateColorAsState(
        targetValue = if (hovered) RiPlayPanel else RiPlaySurface,
        animationSpec = DesktopMotion.enterTween<Color>(durationMillis = DesktopMotion.quick),
        label = "queueButtonBg"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .desktopScale(scale)
            .shadow(10.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(queueBg)
            .border(
                1.dp,
                if (hasItems) RiPlayAccent.copy(alpha = 0.35f) else RiPlayDivider.copy(alpha = 0.6f),
                RoundedCornerShape(22.dp)
            )
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
    ) {
        Icon(
            Icons.Filled.QueueMusic,
            contentDescription = ds("queue.open"),
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            ds("queue.badge"),
            color = RiPlayText.copy(alpha = 0.9f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.width(8.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (hasItems) RiPlayAccent.copy(alpha = 0.18f)
                    else RiPlayText.copy(alpha = 0.08f)
                )
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(
                "$count",
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}


@Composable
fun DestinationPanel(
    modifier: Modifier = Modifier,
    currentSection: DesktopSection,
    detailPage: DesktopDetail?,
    settingsInitialTab: SettingsTab = SettingsTab.GENERAL,
    pendingSearchQuery: String? = null,
    onSearchQueryConsumed: () -> Unit = {},
    onBackToSection: () -> Unit,
    onSongClickOnline: (Song) -> Unit,
    onSongClickFromDb: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlayCollection: (List<Song>, Song) -> Unit,
    onEnqueueAll: (List<Song>) -> Unit,
    onOpenDetail: (DesktopDetail) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.Start,
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = layoutColumnsHorizontalPadding)
            .padding(top = layoutColumnTopPadding)
            .padding(bottom = layoutColumnBottomPadding)
    ) {

        val detail = detailPage
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (detail != null) {
                Image(
                    painter = painterResource(Res.drawable.arrow_left),
                    colorFilter = ColorFilter.tint(RiPlayText.copy(alpha = 0.7f)),
                    contentDescription = ds("common.back"),
                    modifier = Modifier
                        .size(22.dp)
                        .clickable { onBackToSection() }
                )
                Text(
                    text = stringResource(Res.string.back),
                    color = RiPlayText.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    modifier = Modifier.clickable { onBackToSection() }
                )
            }
        }


        Box(
            Modifier
                .weight(1f)
                .padding(top = 8.dp)
        ) {
            // Transizione morbida tra sezioni e pagine di dettaglio
            // (fade + slide orizzontale breve, stile navigazione desktop).
            AnimatedContent(
                targetState = detail to currentSection,
                transitionSpec = {
                    (fadeIn(DesktopMotion.enterTween()) +
                            slideInHorizontally(DesktopMotion.enterTween()) { it / 24 }) togetherWith
                            (fadeOut(DesktopMotion.exitTween()) +
                                    slideOutHorizontally(DesktopMotion.exitTween()) { -it / 40 })
                },
                label = "destination-content"
            ) { (detail, section) ->
            if (detail != null) {
                DetailContent(
                    detail = detail,
                    onBackToSection = onBackToSection,
                    onSongClickOnline = onSongClickOnline,
                    onSongClickFromDb = onSongClickFromDb,
                    onAddToQueue = onAddToQueue,
                    onPlayCollection = onPlayCollection,
                    onEnqueueAll = onEnqueueAll,
                    onOpenDetail = onOpenDetail
                )
            } else {
                when (section) {

                    DesktopSection.HOME ->
                        ScrollColumn {
                            HomePageOnline(
                                onSongClick = onSongClickOnline,
                                onAddToQueue = onAddToQueue,
                                onAlbumClick = {
                                    onOpenDetail(DesktopDetail.Album(it))
                                },
                                onArtistClick = {
                                    onOpenDetail(DesktopDetail.Artist(it))
                                },
                                onPlaylistClick = {
                                    onOpenDetail(
                                        if (!it.startsWith("MPSP"))
                                            DesktopDetail.YtPlaylist(it)
                                        else
                                            DesktopDetail.Podcast(it)
                                    )
                                },
                                onMoodClick = {
                                    onOpenDetail(DesktopDetail.Mood(it))
                                }
                            )
                        }


                    DesktopSection.NEW_RELEASES ->
                        NewReleasesPage(
                            onAlbumClick = { onOpenDetail(DesktopDetail.Album(it)) }
                        )

                    DesktopSection.SEARCH ->
                        SearchPage(
                            onSongClick = onSongClickOnline,
                            onAddToQueue = onAddToQueue,
                            onPlayCollection = onPlayCollection,
                            onAlbumClick = {
                                onOpenDetail(DesktopDetail.Album(it))
                            },
                            onArtistClick = {
                                onOpenDetail(DesktopDetail.Artist(it))
                            },
                            onPlaylistClick = {
                                onOpenDetail(DesktopDetail.YtPlaylist(it))
                            },
                            onPodcastClick = { browseId, title ->
                                onOpenDetail(DesktopDetail.Podcast(browseId, title))
                            },
                            initialQuery = pendingSearchQuery,
                            onInitialQueryConsumed = onSearchQueryConsumed
                        )
                    DesktopSection.SONGS ->
                        SongsPage(
                            onSongClick = onSongClickFromDb,
                            onAddToQueue = onAddToQueue
                        )

                    DesktopSection.ARTISTS ->
                        ArtistsPage(
                            onArtistClick = {
                                onOpenDetail(DesktopDetail.Artist(it.id))
                            }
                        )

                    DesktopSection.ALBUMS ->
                        AlbumsPage(
                            onAlbumClick = {
                                onOpenDetail(DesktopDetail.Album(it.id))
                            }
                        )

                    DesktopSection.PLAYLISTS ->
                        PlaylistsPage(
                            onPlaylistClick = { preview ->
                                val browseId = preview.playlist.browseId
                                if (preview.playlist.isPodcast && !browseId.isNullOrBlank())
                                    onOpenDetail(DesktopDetail.Podcast(browseId, preview.playlist.name))
                                else if (!browseId.isNullOrBlank())
                                    onOpenDetail(DesktopDetail.YtPlaylist(browseId))
                                else
                                    onOpenDetail(DesktopDetail.LocalPlaylist(preview.playlist))
                            }
                        )


                    DesktopSection.LOCAL ->
                        LocalSongsPage(
                            onPlayCollection = onPlayCollection,
                            onAddToQueue = onAddToQueue
                        )

                    DesktopSection.STATISTICS ->
                        StatisticsPage(
                            onSongClick = onSongClickFromDb,
                            onAddToQueue = onAddToQueue,
                            onOpenArtist = { onOpenDetail(DesktopDetail.Artist(it)) },
                            onOpenAlbum = { onOpenDetail(DesktopDetail.Album(it)) },
                            onOpenPlaylist = { playlist ->
                                val browseId = playlist.browseId
                                if (!browseId.isNullOrBlank() && playlist.isYoutubePlaylist)
                                    onOpenDetail(DesktopDetail.YtPlaylist(browseId))
                                else
                                    onOpenDetail(DesktopDetail.LocalPlaylist(playlist))
                            }
                        )

                    DesktopSection.HISTORY ->
                        HistoryPage(
                            onSongClick = onSongClickFromDb,
                            onAddToQueue = onAddToQueue
                        )


                    DesktopSection.SETTINGS ->
                        SettingsPage(initialTab = settingsInitialTab)
                }
            }
            }
        }
    }
}


@Composable
fun DetailContent(
    detail: DesktopDetail,
    onBackToSection: () -> Unit,
    onSongClickOnline: (Song) -> Unit,
    onSongClickFromDb: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlayCollection: (List<Song>, Song) -> Unit,
    onEnqueueAll: (List<Song>) -> Unit,
    onOpenDetail: (DesktopDetail) -> Unit
) {
    when (detail) {
        is DesktopDetail.Artist -> {
            var viewAllRequest by remember(detail.browseId) {
                mutableStateOf<ArtistSectionRequest?>(null)
            }
            Box(modifier = Modifier.fillMaxSize()) {
                ScrollColumn {
                    ArtistScreen(
                        browseId = detail.browseId,
                        onSongClick = onSongClickOnline,
                        onAddToQueue = onAddToQueue,
                        onPlayCollection = onPlayCollection,
                        onEnqueueAll = onEnqueueAll,
                        onPlaylistClick = {
                            onOpenDetail(DesktopDetail.YtPlaylist(it))
                        },
                        onViewAllSection = { viewAllRequest = it },
                        onAlbumClick = {
                            onOpenDetail(DesktopDetail.Album(it))
                        },
                        onClosePage = onBackToSection
                    )
                }

                viewAllRequest?.let { request ->
                    // sfondo oscurato: click = chiudi (l'equivalente del
                    // dismiss del bottom sheet di Android)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { viewAllRequest = null }
                    )
                    // pannello lista completa: stesso colore del pannello
                    // coda (0xF2101110), angoli arrotondati Heavy
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp, vertical = 20.dp)
                            .clip(ThumbnailRoundness.Heavy.shape())
                            .background(RiPlayPanel)
                    ) {
                        ArtistItemsScreen(
                            request = request,
                            onSongClick = onSongClickOnline,
                            // click su un brano = riparte da li' con la
                            // lista COMPLETA in coda (forcePlayAtIndex)
                            onPlayCollection = onPlayCollection,
                            onAddToQueue = onAddToQueue,
                            onEnqueueAll = onEnqueueAll,
                            // apertura dettaglio = chiude l'overlay e
                            // naviga (come Android che chiude il sheet)
                            onAlbumClick = {
                                viewAllRequest = null
                                onOpenDetail(DesktopDetail.Album(it))
                            },
                            onArtistClick = {
                                viewAllRequest = null
                                onOpenDetail(DesktopDetail.Artist(it))
                            },
                            onPlaylistClick = {
                                viewAllRequest = null
                                onOpenDetail(DesktopDetail.YtPlaylist(it))
                            },
                            onDismiss = { viewAllRequest = null }
                        )
                    }
                }
            }
        }

        is DesktopDetail.Album ->
            ScrollColumn {
                AlbumScreen(
                    browseId = detail.browseId,
                    onSongClick = onSongClickOnline,
                    onAddToQueue = onAddToQueue,
                    onPlayCollection = onPlayCollection,
                    onEnqueueAll = onEnqueueAll,
                    onAlbumClick = {
                        onOpenDetail(DesktopDetail.Album(it))
                    }
                )
            }

        is DesktopDetail.YtPlaylist ->
            ScrollColumn {
                PlaylistScreen(
                    browseId = detail.browseId,
                    onSongClick = onSongClickOnline,
                    onAddToQueue = onAddToQueue,
                    onPlayCollection = onPlayCollection,
                    onEnqueueAll = onEnqueueAll,
                    onAlbumClick = {
                        onOpenDetail(DesktopDetail.Album(it))
                    },
                    onClosePage = onBackToSection
                )
            }

        is DesktopDetail.LocalPlaylist ->
            PlaylistSongsPage(
                playlist = detail.playlist,
                // i brani di una playlist locale sono gia' nel db
                onSongClick = onSongClickFromDb,
                onAddToQueue = onAddToQueue,
                onPlayCollection = onPlayCollection,
                onDeleted = onBackToSection
            )

        is DesktopDetail.Mood ->
            MoodScreen(
                mood = detail.mood,
                onAlbumClick = {
                    onOpenDetail(DesktopDetail.Album(it))
                },
                onArtistClick = {
                    onOpenDetail(DesktopDetail.Artist(it))
                },
                onPlaylistClick = {
                    onOpenDetail(DesktopDetail.YtPlaylist(it))
                }
            )

        // Dettaglio PODCAST (episodi live via podcastPage)
        is DesktopDetail.Podcast ->
            ScrollColumn {
                PodcastScreen(
                    browseId = detail.browseId,
                    fallbackTitle = detail.title,
                    onSongClick = onSongClickOnline,
                    onAddToQueue = onAddToQueue,
                    onPlayCollection = onPlayCollection,
                    onEnqueueAll = onEnqueueAll,
                    onClosePage = onBackToSection
                )
            }
    }
}

/**
 * Colonna con scroll verticale per le schermate che non lo gestiscono
 * da sole (QuickPics, Album, Artista, Playlist YouTube).
 */
@Composable
private fun ScrollColumn(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        content()
    }
}

/**
 * Dettaglio aperto sopra la sezione corrente. Ogni voce e' una
 * destinazione della navigazione (equivalente desktop delle rotte
 * NavRoutes.artist/album/playlist/mood di Android).
 */
sealed interface DesktopDetail {
    data class Artist(val browseId: String) : DesktopDetail
    data class Album(val browseId: String) : DesktopDetail
    data class YtPlaylist(val browseId: String) : DesktopDetail
    data class LocalPlaylist(val playlist: Playlist) : DesktopDetail
    data class Mood(val mood: Environment.Mood.Item) : DesktopDetail
    data class Podcast(
        val browseId: String,
        val title: String? = null
    ) : DesktopDetail
}
