package it.fast4x.riplay.ui.screens.home

import it.fast4x.riplay.data.icon
import it.fast4x.riplay.data.menuItem
import it.fast4x.riplay.data.titleId
import it.fast4x.riplay.data.textId
import android.annotation.SuppressLint
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import coil.compose.AsyncImage
import it.fast4x.environment.EnvironmentExt
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.LocalOnDeviceViewModel
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.LocalSelectedQueue
import it.fast4x.riplay.commonutils.MONTHLY_PREFIX
import it.fast4x.riplay.commonutils.PINNED_PREFIX
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.toThumbnail
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.enums.PlaylistSortBy
import it.fast4x.riplay.enums.PlaylistType
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.enums.UiType
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.data.models.PlaylistPreview
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.SongPlaylistMap
import it.fast4x.riplay.ui.components.themed.FloatingActionsContainerWithScrollToTop
import it.fast4x.riplay.ui.components.themed.HeaderInfo
import it.fast4x.riplay.ui.components.themed.MultiFloatingActionsContainer
import it.fast4x.riplay.ui.items.PlaylistItem
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.utils.asMediaItem
import kotlinx.coroutines.flow.map
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.enums.ViewType
import it.fast4x.riplay.data.models.SongAlbumMap
import it.fast4x.riplay.data.models.SongArtistMap
import it.fast4x.riplay.ui.components.PullToRefreshBox
import it.fast4x.riplay.ui.components.themed.IDialog
import it.fast4x.riplay.ui.components.themed.Search
import it.fast4x.riplay.ui.components.tab.ImportSongsFromSpotifyCSV
import it.fast4x.riplay.ui.components.tab.ImportPlaylistFromSpotifyUrlDialog
import it.fast4x.riplay.ui.components.tab.ItemSize
import it.fast4x.riplay.ui.components.tab.TabHeader
import it.fast4x.riplay.ui.components.tab.toolbar.Descriptive
import it.fast4x.riplay.ui.components.tab.toolbar.MenuIcon
import it.fast4x.riplay.ui.components.tab.toolbar.SongsShuffle
import it.fast4x.riplay.ui.screens.settings.isYtSyncEnabled
import it.fast4x.riplay.utils.importYTMPrivatePlaylists
import it.fast4x.riplay.extensions.preferences.Preference.HOME_LIBRARY_ITEM_SIZE
import it.fast4x.riplay.data.models.defaultQueue
import it.fast4x.riplay.enums.BlacklistType
import it.fast4x.riplay.enums.ImportPlaylistType
import it.fast4x.riplay.enums.SortOrder
import it.fast4x.riplay.extensions.appviewmodel.rememberIsNetworkConnected
import it.fast4x.riplay.extensions.appviewmodel.isNetworkConnected
import it.fast4x.riplay.ui.components.LocalGlobalSheetState
import it.fast4x.riplay.ui.components.tab.ImportSongsFromCSV
import it.fast4x.riplay.ui.components.tab.ImportSongsFromDeezerCSV
import it.fast4x.riplay.ui.components.tab.ToolbarMenuButton
import it.fast4x.riplay.ui.components.themed.EnumsMenu
import it.fast4x.riplay.ui.components.themed.HeaderIconButton
import it.fast4x.riplay.ui.components.themed.ChoiceMenu
import it.fast4x.riplay.ui.components.themed.ChoiceOption
import it.fast4x.riplay.ui.components.themed.ControlBar
import it.fast4x.riplay.ui.components.themed.ControlChip
import it.fast4x.riplay.ui.components.themed.HeaderActionsBar
import it.fast4x.riplay.ui.components.tab.toolbar.asHeaderAction
import it.fast4x.riplay.ui.components.themed.NewPlaylistDialog
import it.fast4x.riplay.ui.components.themed.PlaylistsItemMenu
import it.fast4x.riplay.ui.components.themed.ExternalImportResultDialog
import it.fast4x.riplay.ui.components.themed.ExistingPlaylistDialog
import it.fast4x.riplay.ui.components.themed.ImportProgressDialog
import it.fast4x.riplay.ui.components.themed.SmartMessage
import androidx.compose.ui.draw.alpha
import it.fast4x.riplay.utils.appContext
import it.fast4x.riplay.ui.styling.px
import it.fast4x.riplay.utils.CheckAndCreateMonthlyPlaylist
import it.fast4x.riplay.utils.LazyListContainer
import it.fast4x.riplay.utils.ExternalImportProgress
import it.fast4x.riplay.utils.ExternalImportResult
import it.fast4x.riplay.utils.ExistingPlaylistAction
import it.fast4x.riplay.utils.addNext
import it.fast4x.riplay.utils.cleanOnDeviceName
import it.fast4x.riplay.utils.forcePlayFromBeginning
import it.fast4x.riplay.utils.insertOrUpdateBlacklist
import it.fast4x.riplay.utils.isBlacklisted
import it.fast4x.riplay.utils.typography
import it.fast4x.riplay.utils.viewTypeToolbutton
import it.fast4x.riplay.utils.YouTubeSyncQueue
import it.fast4x.riplay.utils.convertPlaylistToLocal
import it.fast4x.riplay.utils.relinkPlaylistToYouTube
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.ExperimentalSerializationApi
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.collections.map
import kotlinx.coroutines.runBlocking

@ExperimentalSerializationApi
@OptIn(ExperimentalTextApi::class)
@ExperimentalMaterial3Api
@UnstableApi
@ExperimentalMaterialApi
@SuppressLint("SuspiciousIndentation")
@ExperimentalAnimationApi
@ExperimentalFoundationApi
@Composable
fun HomePlaylists(
    onPlaylistClick: (PlaylistPreview) -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    navController: NavController
) {
    // Essentials
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val lazyGridState = rememberLazyGridState()
    val lazyListState = rememberLazyListState() // Aggiunto per gestione scroll lista
    val menuState = LocalGlobalSheetState.current
    val binder = LocalPlayerServiceBinder.current
    val selectedQueue = LocalSelectedQueue.current
    // Stato di rete: usato anche per decidere se convertire automaticamente i brani
    // importati da Spotify/Deezer (il match richiede una ricerca su YouTube Music)
    val isNetworkConnected = rememberIsNetworkConnected()

    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    // Non-vital
    var plistId by remember { mutableLongStateOf(0L) }
    val playlistType = appSettings.playlistType
    val disableScrollingText = appearanceSettings.disableScrollingText

    var items by remember { mutableStateOf(emptyList<PlaylistPreview>()) }
    val search = Search.init()
    var showSpotifyUrlImport by remember { mutableStateOf(false) }

    // Avanzamento ed esito delle importazioni da file Spotify/Deezer.
    // Mostrati con gli stessi dialog dell'import da url, cosi' i due flussi sono coerenti.
    var importProgress by remember { mutableStateOf<ExternalImportProgress?>(null) }
    var importResult by remember { mutableStateOf<ExternalImportResult?>(null) }

    // Conferma quando la playlist da importare esiste gia' (null = nessuna richiesta)
    var existingPlaylistName by remember { mutableStateOf<String?>(null) }
    var existingPlaylistDecision by remember {
        mutableStateOf<CompletableDeferred<ExistingPlaylistAction>?>(null)
    }

    /**
     * Chiede all'utente cosa fare quando esiste gia' una playlist con lo stesso nome.
     *
     * L'importazione resta sospesa (senza bloccare alcun thread) finche' l'utente non
     * risponde. Se la schermata viene abbandonata il dialog non puo' piu' comparire:
     * dopo un timeout di sicurezza si prosegue con il comportamento storico
     * (aggiunta alla playlist esistente) invece di lasciare l'import sospeso.
     */
    suspend fun askExistingPlaylistAction(playlistName: String): ExistingPlaylistAction {
        val pending = CompletableDeferred<ExistingPlaylistAction>()

        withContext(Dispatchers.Main) {
            existingPlaylistName = playlistName
            existingPlaylistDecision = pending
        }

        // Timeout di sicurezza: se la schermata viene abbandonata mentre il dialog e'
        // aperto, l'import prosegue con il comportamento storico invece di restare
        // sospeso per sempre.
        val action = withTimeoutOrNull(90 * 1000L) { pending.await() }
            ?: ExistingPlaylistAction.AddToExisting

        withContext(Dispatchers.Main) {
            existingPlaylistName = null
            existingPlaylistDecision = null
        }

        return action
    }

    /** Nome libero per una nuova playlist, es. "Nome (2)". */
    suspend fun uniquePlaylistName(baseName: String): String {
        var copyIndex = 2
        while (copyIndex <= 99) {
            val candidate = "$baseName ($copyIndex)"
            if (Database.playlistExistByName(candidate) == 0L) return candidate
            copyIndex++
        }
        return "$baseName ${System.currentTimeMillis()}"
    }

    /**
     * Nome definitivo della playlist da importare: se il nome e' gia' in uso l'utente
     * sceglie se accodare i brani, creare una nuova playlist o annullare l'importazione.
     *
     * @throws CancellationException se l'utente annulla: l'importazione viene interrotta
     *         e i dialog di avanzamento/esito vengono chiusi.
     */
    suspend fun resolveImportPlaylistName(baseName: String): String {
        if (Database.playlistExistByName(baseName) == 0L) return baseName

        return when (askExistingPlaylistAction(baseName)) {
            ExistingPlaylistAction.AddToExisting -> baseName
            ExistingPlaylistAction.CreateNew -> uniquePlaylistName(baseName)
            ExistingPlaylistAction.Cancel -> {
                withContext(Dispatchers.Main) {
                    importProgress = null
                    importResult = null
                }
                throw CancellationException("Importazione annullata: la playlist esiste gia'")
            }
        }
    }

    // La blacklist delle playlist locali usa il tipo Playlist; le "playlist"
    // on-device sono cartelle e vengono salvate con tipo Folder.
    val blacklistEntries by remember {
        Database.blacklisted(listOf(BlacklistType.Playlist.name, BlacklistType.Folder.name))
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    fun PlaylistPreview.matchesType(type: PlaylistType): Boolean  {
        val listPrefix = when (playlistType) {
            PlaylistType.Playlist, PlaylistType.OnDevicePlaylist -> ""
            PlaylistType.PinnedPlaylist -> PINNED_PREFIX
            PlaylistType.MonthlyPlaylist -> MONTHLY_PREFIX
            PlaylistType.PodcastPlaylist -> ""
            PlaylistType.YTPlaylist -> ""
        }
        return when (type) {
            PlaylistType.YTPlaylist -> playlist.isYoutubePlaylist
            PlaylistType.PodcastPlaylist -> playlist.isPodcast
            PlaylistType.OnDevicePlaylist -> isOnDevice
            else -> playlist.name.startsWith(listPrefix, true)
        }
    }

    val itemsOnDisplay = remember(items, search.input, blacklistEntries, playlistType) {
        val q = search.input
        items.asSequence()
            .filter { q.isBlank() || it.playlist.name.contains(q, true) }
            .filter { preview ->
                when {
                    // Playlist on-device: la blacklist salva il path della cartella
                    // (type Folder), non l'id (indice instabile) della playlist.
                    preview.isOnDevice || preview.folder != null ->
                        !blacklistEntries.isBlacklisted(BlacklistType.Folder, preview.folder)
                    else ->
                        !blacklistEntries.isBlacklisted(BlacklistType.Playlist, preview.playlist.id.toString()) &&
                                !blacklistEntries.isBlacklisted(BlacklistType.Playlist, preview.playlist.browseId)
                }
            }
            .filter { it.matchesType(playlistType) }
            .toList()
    }

    val playlistThumbnailSizeDp = Dimensions.thumbnails.playlist
    val playlistThumbnailSizePx = playlistThumbnailSizeDp.px

    // Dialog states
    val newPlaylistToggleState = remember { mutableStateOf(false) }

    val itemSize = ItemSize.init(HOME_LIBRARY_ITEM_SIZE)

    val shuffle = SongsShuffle.init {
        when (playlistType) {
            PlaylistType.Playlist -> Database.songsInAllPlaylists()
            PlaylistType.PinnedPlaylist -> Database.songsInAllPinnedPlaylists()
            PlaylistType.MonthlyPlaylist -> Database.songsInAllMonthlyPlaylists()
            PlaylistType.PodcastPlaylist -> Database.songsInAllPodcastPlaylists()
            PlaylistType.YTPlaylist -> Database.songsInAllYTPrivatePlaylists()
            PlaylistType.OnDevicePlaylist -> Database.songsOnDevice()
        }.map { it.map(Song::asMediaItem) }
    }

    val newPlaylistDialog = object : IDialog, Descriptive, MenuIcon {
        override val messageId: Int = R.string.create_new_playlist
        override val iconId: Int = R.drawable.add_in_playlist
        override val dialogTitle: String
            @Composable get() = stringResource(R.string.enter_the_playlist_name)
        override val menuIconTitle: String
            @Composable get() = stringResource(messageId)

        override var isActive: Boolean = newPlaylistToggleState.value
            set(value) {
                newPlaylistToggleState.value = value
                field = value
            }

        override var value: String = ""
        override fun onShortClick() = super.onShortClick()

        // La creazione è gestita da NewPlaylistDialog, che con la
        // sincronizzazione attiva chiede se la playlist deve essere locale
        // (solo dispositivo) o sincronizzata con YouTube Music.
        override fun onSet(newValue: String) = Unit

        @Composable
        override fun Render() {
            if (!isActive) return
            NewPlaylistDialog(
                onDismiss = ::onDismiss,
                onCreate = { }
            )
        }
    }

    val currentDateTime = LocalDateTime.now()
    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH:mm:ss")
    var time by remember { mutableStateOf("") }
    val formattedDate = currentDateTime.format(formatter)


    val importPlaylistSpotifyDialog = ImportSongsFromSpotifyCSV.init(
        beforeTransaction = { index, row, pname ->
            // Nome e playlist vengono risolti una sola volta (prima riga): se esiste
            // gia' una playlist con lo stesso nome l'utente decide cosa fare.
            if (index == 0) {
                time = formattedDate
                plistId = 0L
                val baseName = row["PlaylistName"] ?: "${pname?.substringBeforeLast('.')} $time"
                val playlistName = resolveImportPlaylistName(baseName)

                plistId = Database.playlistExistByName(playlistName)
                if (plistId == 0L)
                    plistId = Database.insert(
                        Playlist(name = playlistName, browseId = row["PlaylistBrowseId"])
                    )
                // Rete di sicurezza: senza un id valido le SongPlaylistMap violerebbero
                // la foreign key, quindi si rilegge la playlist appena creata.
                if (plistId <= 0L)
                    plistId = Database.playlistExistByName(playlistName)

                SmartMessage(
                    context.resources.getString(R.string.info_import_importing, playlistName),
                    context = context
                )
            }
        },
        afterTransaction = { index, song, album, artists ->
            if (song.id.isBlank()) return@init

            runBlocking { Database.insert(song) }
            runBlocking {
                Database.insert(
                    SongPlaylistMap(
                        songId = song.id,
                        playlistId = plistId,
                        position = index
                    ).default()
                )
            }

            if (album.id != "") {
                runBlocking {
                    Database.insert(
                        album,
                        SongAlbumMap(
                            songId = song.id,
                            albumId = album.id,
                            position = null
                        )
                    )
                }
            }
            // Solo artisti con un id reale: i segnaposto Spotify hanno id vuoto e non
            // devono creare un artista "fantasma" (il brano puo' essere gia' la
            // traccia YouTube convertita automaticamente).
            val realArtists = artists.filter { it.id.isNotBlank() }
            if (realArtists.isNotEmpty()) {
                runBlocking {
                    Database.insert(
                        realArtists,
                        realArtists.map { artist ->
                            SongArtistMap(
                                songId = song.id,
                                artistId = artist.id
                            )
                        }
                    )
                }
            }
        },
        // Match automatico al momento dell'importazione: come per l'import da url,
        // ogni traccia Spotify viene cercata su YouTube Music. Senza rete il brano
        // resta come segnaposto, convertibile a mano dall'icona in SongItem.
        autoMatch = isNetworkConnected,
        onProgress = { progress -> importProgress = progress },
        onFinished = { result ->
            importProgress = null
            importResult = result
        }
    )


    val importPlaylistDeezerDialog = ImportSongsFromDeezerCSV.init(
        beforeTransaction = { index, row, pname ->
            // Nome e playlist vengono risolti una sola volta (prima riga): se esiste
            // gia' una playlist con lo stesso nome l'utente decide cosa fare.
            if (index == 0) {
                time = formattedDate
                plistId = 0L
                val baseName = row["Playlist name"] ?: "${pname?.substringBeforeLast('.')} $time"
                val playlistName = resolveImportPlaylistName(baseName)

                plistId = Database.playlistExistByName(playlistName)
                if (plistId == 0L)
                    plistId = Database.insert(Playlist(name = playlistName))
                // Rete di sicurezza: senza un id valido le SongPlaylistMap violerebbero
                // la foreign key, quindi si rilegge la playlist appena creata.
                if (plistId <= 0L)
                    plistId = Database.playlistExistByName(playlistName)

                SmartMessage(
                    context.resources.getString(R.string.info_import_importing, playlistName),
                    context = context
                )
            }
        },
        afterTransaction = { index, song, album, artists ->
            if (song.id.isBlank()) return@init

            runBlocking { Database.insert(song) }
            runBlocking { Database.insert(
                SongPlaylistMap(
                    songId = song.id,
                    playlistId = plistId,
                    position = index
                ).default()
            ) }

            if (album.id != "") {
                runBlocking { Database.insert(
                    album,
                    SongAlbumMap(
                        songId = song.id,
                        albumId = album.id,
                        position = null
                    )
                ) }
            }
            // Solo artisti con un id reale (vedi import Spotify sopra)
            val realArtists = artists.filter { it.id.isNotBlank() }
            if (realArtists.isNotEmpty()) {
                runBlocking { Database.insert(
                    realArtists,
                    realArtists.map { artist ->
                        SongArtistMap(
                            songId = song.id,
                            artistId = artist.id
                        )
                    }
                ) }
            }
        },
        // Match automatico al momento dell'importazione (vedi import Spotify sopra)
        autoMatch = isNetworkConnected,
        onProgress = { progress -> importProgress = progress },
        onFinished = { result ->
            importProgress = null
            importResult = result
        }
    )

    val importPlaylistDialog = ImportSongsFromCSV.init(
        beforeTransaction = { index, row ->
            // Nome e playlist vengono risolti una sola volta (prima riga): se esiste
            // gia' una playlist con lo stesso nome l'utente decide cosa fare.
            if (index == 0) {
                time = formattedDate
                plistId = 0L
                val baseName = row["PlaylistName"] ?: "New Playlist $time"
                val playlistName = resolveImportPlaylistName(baseName)

                plistId = Database.playlistExistByName(playlistName)
                if (plistId == 0L)
                    plistId = Database.insert(
                        Playlist(name = playlistName, browseId = row["PlaylistBrowseId"])
                    )
                // Rete di sicurezza: senza un id valido le SongPlaylistMap violerebbero
                // la foreign key, quindi si rilegge la playlist appena creata.
                if (plistId <= 0L)
                    plistId = Database.playlistExistByName(playlistName)

                SmartMessage(
                    context.resources.getString(R.string.info_import_importing, playlistName),
                    context = context
                )
            }
        },
        afterTransaction = { index, song, album, artists ->
            if (song.id.isBlank()) return@init

            runBlocking { Database.insert(song) }
            runBlocking { Database.insert(
                SongPlaylistMap(
                    songId = song.id,
                    playlistId = plistId,
                    position = index
                ).default()
            ) }

            if (album.id != "") {
                runBlocking { Database.insert(
                    album,
                    SongAlbumMap(
                        songId = song.id,
                        albumId = album.id,
                        position = null
                    )
                ) }
            }
            if (artists.isNotEmpty()) {
                // Solo artisti con un id reale (stessa regola degli altri import)
                val realArtists = artists.filter { it.id.isNotBlank() }
                if (realArtists.isNotEmpty())
                    runBlocking { Database.insert(
                        realArtists,
                        realArtists.map { artist ->
                            SongArtistMap(
                                songId = song.id,
                                artistId = artist.id
                            )
                        }
                    ) }
            }
        },
        // Avanzamento e fine importazione: il progresso usa lo stesso dialog degli
        // altri import, il riepilogo finale resta il messaggio testuale dell'importer.
        onProgress = { progress -> importProgress = progress },
        onFinished = { _ -> importProgress = null }
    )

    val importType = appSettings.importPlaylistType
    val importMenu: @Composable () -> Unit = {
        EnumsMenu(
            title = stringResource(R.string.import_playlist),
            onDismiss = menuState::hide,
            selectedValue = importType.menuItem,
            onValueSelected = { index ->
                val selected = ImportPlaylistType.entries[index.ordinal]
                coroutineScope.launch {
                    appSettingsManager.updateSettings(
                        appSettingsManager
                            .activeSettings.value.copy(importPlaylistType = selected)
                    )
                }
                when(selected) {
                    ImportPlaylistType.Riplay -> importPlaylistDialog.onShortClick()
                    ImportPlaylistType.ExportifyNet -> importPlaylistSpotifyDialog.onShortClick()
                    ImportPlaylistType.TuneMyMusicDeezer -> importPlaylistDeezerDialog.onShortClick()
                    ImportPlaylistType.SpotifyUrl -> showSpotifyUrlImport = true
                }
            },
            values = ImportPlaylistType.entries.map { it.menuItem },
            valueText = { stringResource(it.titleId) },
            hideSelectedIndicator = true
        )
    }

    val importButton = ToolbarMenuButton.build(
        R.drawable.resource_import,
        R.string.import_playlist,
        onClick = { menuState.display { importMenu() } }
    )

    //val sync = autoSyncToolbutton(R.string.autosync)
    var justSynced by rememberSaveable { mutableStateOf(false) }

    val viewType = viewTypeToolbutton(R.string.viewType)

    val shortOnDeviceFolderName = appSettings.shortOnDeviceFolderName

    val toggleOndeviceFolderName = ToolbarMenuButton.build(
        R.drawable.flip,
        R.string.toggle_ondevice_folder_name_instead_full_path,
        onClick = {
            coroutineScope.launch {
                appSettingsManager.updateSettings(
                    appSettingsManager.activeSettings.value.copy(shortOnDeviceFolderName = !shortOnDeviceFolderName)
                )
            }
        }
    )

    var refreshing by remember { mutableStateOf(false) }
    val refreshScope = rememberCoroutineScope()

    fun refresh() {
        if (refreshing) return
        refreshScope.launch {
            refreshing = true
            withContext(Dispatchers.IO) { importYTMPrivatePlaylists() }
            justSynced = true
            refreshing = false
        }
    }

    LaunchedEffect(Unit, justSynced) {
        if (!justSynced) {
            withContext(Dispatchers.IO) { importYTMPrivatePlaylists() }
            justSynced = true
        }
    }

    val onDeviceViewModel = LocalOnDeviceViewModel.current

    val sortBy = appSettings.playlistSortBy
    val sortOrder = appSettings.playlistSortOrder
    val sortOrderIconRotation by animateFloatAsState(
        targetValue = if (sortOrder == SortOrder.Ascending) 0f else 180f,
        animationSpec = tween(durationMillis = 400, easing = LinearEasing), label = ""
    )

    // Ricollega una playlist locale a YouTube Music allineando i brani.
    fun relinkPlaylist(playlist: Playlist) {
        if (!isNetworkConnected) {
            SmartMessage(
                context.resources.getString(R.string.no_connection),
                type = PopupType.Error,
                context = context
            )
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            val result = relinkPlaylistToYouTube(playlist)
            SmartMessage(
                context.resources.getString(
                    if (result.isSuccess) R.string.relink_to_yt_success else R.string.relink_to_yt_failed
                ),
                type = if (result.isSuccess) PopupType.Success else PopupType.Error,
                context = context
            )
        }
    }

    LaunchedEffect(isNetworkConnected) {
        // Le playlist locali (non sincronizzate) devono restare accessibili
        // anche offline: si torna alla vista Playlists solo se era selezionata
        // la libreria YouTube Music, che richiede la rete.
        if (!isNetworkConnected && playlistType == PlaylistType.YTPlaylist)
            appSettingsManager.updateSettings(
                appSettingsManager.activeSettings.value.copy(playlistType = PlaylistType.Playlist)
            )
    }

    LaunchedEffect(sortBy, sortOrder, playlistType) {
        if (playlistType == PlaylistType.OnDevicePlaylist) {
            onDeviceViewModel.audioFoldersAsPlaylists().collect { folders ->
                items = when (sortBy) {
                    PlaylistSortBy.Name -> when (sortOrder) {
                        SortOrder.Ascending -> folders.sortedBy { it.playlist.name }
                        SortOrder.Descending -> folders.sortedByDescending { it.playlist.name }
                    }
                    PlaylistSortBy.DateAdded -> when (sortOrder) {
                        SortOrder.Ascending -> folders.sortedBy { it.totalPlayTimeMs }
                        SortOrder.Descending -> folders.sortedByDescending { it.totalPlayTimeMs }
                    }
                    PlaylistSortBy.SongCount -> when (sortOrder) {
                        SortOrder.Ascending -> folders.sortedBy { it.songCount }
                        SortOrder.Descending -> folders.sortedByDescending { it.songCount }
                    }
                    PlaylistSortBy.MostPlayed -> when (sortOrder) {
                        SortOrder.Ascending -> folders.sortedBy { it.totalPlayTimeMs }
                        SortOrder.Descending -> folders.sortedByDescending { it.totalPlayTimeMs }
                    }
                }
            }
        } else
            Database.playlistPreviews(sortBy, sortOrder).collect { items = it }
    }

    val showPinnedPlaylists = appSettings.showPinnedPlaylists
    val showMonthlyPlaylists = appSettings.showMonthlyPlaylists
    val showPipedPlaylists = appSettings.showPipedPlaylists

    // Le playlist locali sono sempre disponibili, anche senza connessione.
    // Etichetta "All" per coerenza con HomeAlbums/HomeArtists (la voce mostra
    // tutte le playlist).
    val buttonsList = mutableListOf(PlaylistType.Playlist to stringResource(R.string.all))
    // Library e Podcast restano sempre presenti nel filtro (come in precedenza),
    // anche offline/offline-mode: la lista risulterà vuota finché non torna la connessione.
    buttonsList += PlaylistType.YTPlaylist to stringResource(R.string.library)
    buttonsList += PlaylistType.PodcastPlaylist to stringResource(R.string.podcasts)
    if (showPinnedPlaylists) buttonsList += PlaylistType.PinnedPlaylist to stringResource(R.string.pinned_playlists)
    if (showMonthlyPlaylists) buttonsList += PlaylistType.MonthlyPlaylist to stringResource(R.string.monthly_playlists)

    buttonsList += PlaylistType.OnDevicePlaylist to stringResource(R.string.on_device)

    newPlaylistDialog.Render()

    if (showSpotifyUrlImport) {
        ImportPlaylistFromSpotifyUrlDialog(
            onDismiss = { showSpotifyUrlImport = false }
        )
    }

    // Avanzamento dell'importazione da file (Spotify/Deezer): stesso dialog
    // dell'import da url, cosi' l'utente vede sempre lo stesso tipo di feedback.
    // Viene nascosto mentre e' aperta la conferma sulla playlist gia' esistente.
    importProgress?.let { progress ->
        if (existingPlaylistName == null) {
            ImportProgressDialog(
                title = stringResource(R.string.import_playlist),
                current = progress.current,
                total = progress.total,
                trackName = progress.trackName
            )
        }
    }

    // La playlist esiste gia': accodare i brani, creare una nuova playlist o annullare
    existingPlaylistName?.let { name ->
        ExistingPlaylistDialog(
            playlistName = name,
            onAddToExisting = {
                existingPlaylistDecision?.complete(ExistingPlaylistAction.AddToExisting)
            },
            onCreateNew = {
                existingPlaylistDecision?.complete(ExistingPlaylistAction.CreateNew)
            },
            onCancel = {
                existingPlaylistDecision?.complete(ExistingPlaylistAction.Cancel)
            }
        )
    }

    // Esito dell'importazione da file: brani importati, convertiti e da convertire.
    importResult?.let { result ->
        ExternalImportResultDialog(
            title = stringResource(
                if (result.error == null) R.string.importing_spotify_playlist_done
                else R.string.importing_spotify_playlist_failed
            ),
            imported = result.imported,
            converted = result.converted,
            toConvert = result.toConvert,
            total = result.total,
            error = result.error,
            onDismiss = { importResult = null }
        )
    }

    val enableCreateMonthlyPlaylists = appSettings.enableCreateMonthlyPlaylists
    if (enableCreateMonthlyPlaylists)
        CheckAndCreateMonthlyPlaylist()

    val sortMenu: @Composable () -> Unit = {
        EnumsMenu(
            title = stringResource(R.string.sorting_order),
            onDismiss = menuState::hide,
            selectedValue = sortBy.menuItem,
            onValueSelected = {
                coroutineScope.launch {
                    appSettingsManager.updateSettings(
                        appSettingsManager.activeSettings.value.copy(playlistSortBy = PlaylistSortBy.entries[it.ordinal])
                    )
                }
            },
            values = PlaylistSortBy.entries.map { it.menuItem },
            valueText = { stringResource(it.titleId) }
        )
    }

    PullToRefreshBox(
        refreshing = refreshing,
        onRefresh = { refresh() }
    ) {
        Box(
            modifier = Modifier
                .background(colorPalette().background0)
                .fillMaxHeight()
                .fillMaxWidth(
                    if (NavigationBarPosition.Right.isCurrent()) Dimensions.contentWidthRightBar else 1f
                )
        ) {
            Column(Modifier.fillMaxSize()) {
                // 1. Header Pulito
                TabHeader(R.string.playlists) {
                    HeaderInfo(itemsOnDisplay.size.toString(), R.drawable.playlist)
                    Spacer(modifier = Modifier.weight(1f))
                }

                // 2. Control Bar Unificata
                ControlBar(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    // Filtra per (tipo)
                    ControlChip(
                        iconId = R.drawable.playlist,
                        label = buttonsList.firstOrNull { it.first == playlistType }?.second ?: "",
                        onClick = {
                            menuState.display {
                                ChoiceMenu(
                                    title = stringResource(R.string.filter_by),
                                    selected = playlistType,
                                    options = buttonsList.map { (type, label) -> ChoiceOption(type, label, type.iconRes) },
                                    onDismiss = menuState::hide,
                                    onSelect = {
                                        coroutineScope.launch {
                                            appSettingsManager.updateSettings(
                                                appSettingsManager.activeSettings.value.copy(playlistType = it)
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    )

                    // Ordinamento
                    ControlChip(
                        iconId = R.drawable.sort,
                        label = stringResource(sortBy.textId),
                        onClick = { menuState.display { sortMenu() } },
                        trailing = {
                            HeaderIconButton(
                                icon = R.drawable.arrow_up,
                                color = colorPalette().text,
                                onClick = {
                                    coroutineScope.launch {
                                        appSettingsManager.updateSettings(
                                            appSettingsManager.activeSettings.value.copy(playlistSortOrder = !sortOrder)
                                        )
                                    }
                                },
                                onLongClick = { menuState.display { sortMenu() } },
                                modifier = Modifier.graphicsLayer { rotationZ = sortOrderIconRotation }
                            )
                        }
                    )

                }

                // 3. Action Toolbar
                HeaderActionsBar(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    primary = shuffle.asHeaderAction(),
                    secondary = listOf(search.asHeaderAction()),
                    overflow = listOfNotNull(
                        newPlaylistDialog.asHeaderAction(),
                        importButton.asHeaderAction(),
                        itemSize.asHeaderAction(),
                        viewType.asHeaderAction(),
                        if (playlistType == PlaylistType.OnDevicePlaylist)
                            toggleOndeviceFolderName.asHeaderAction() else null
                    )
                )

                // 4. Search Bar
                search.SearchBar(this)

                // 5. Contenuto (Lista o Griglia)
                if (itemsOnDisplay.isEmpty()) {
                    // Empty State
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                painter = painterResource(R.drawable.music_album),
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = colorPalette().textDisabled
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = stringResource(R.string.no_playlists), // Assicurati di avere questa stringa o usa un placeholder
                                style = typography().m,
                                color = colorPalette().textSecondary
                            )
                        }
                    }
                } else {
                    if (appSettings.viewType == ViewType.List) {
                        LazyListContainer(state = lazyListState) {
                            LazyColumn(
                                state = lazyListState,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                val listPrefix = when (playlistType) {
                                    PlaylistType.Playlist, PlaylistType.OnDevicePlaylist -> ""
                                    PlaylistType.PinnedPlaylist -> PINNED_PREFIX
                                    PlaylistType.MonthlyPlaylist -> MONTHLY_PREFIX
                                    PlaylistType.PodcastPlaylist -> ""
                                    PlaylistType.YTPlaylist -> ""
                                }
                                val condition: (PlaylistPreview) -> Boolean = {
                                    when (playlistType) {
                                        PlaylistType.YTPlaylist -> it.playlist.isYoutubePlaylist
                                        PlaylistType.PodcastPlaylist -> it.playlist.isPodcast
                                        PlaylistType.OnDevicePlaylist -> it.isOnDevice
                                        else -> it.playlist.name.startsWith(listPrefix, true)
                                    }
                                }

                                val filteredItems = itemsOnDisplay.filter(condition)

                                items(
                                    items = filteredItems,
                                    key = { it.playlist.id }
                                ) { preview ->
                                    if (!preview.isOnDevice)
                                        PlaylistItem(
                                            playlist = preview,
                                            thumbnailSizeDp = itemSize.size.dp,
                                            thumbnailSizePx = itemSize.size.px,
                                            homepage = true,
                                            iconSize = itemSize.size.dp,
                                            alternative = false,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .alpha(if (isNetworkConnected || preview.isOnDevice || (!preview.playlist.isYoutubePlaylist && !preview.playlist.isPodcast)) 1f else 0.45f)
                                                .animateItem( // Animazione
                                                    fadeInSpec = tween(durationMillis = 200),
                                                    fadeOutSpec = tween(durationMillis = 200),
                                                    placementSpec = spring(
                                                        stiffness = Spring.StiffnessMediumLow,
                                                        dampingRatio = Spring.DampingRatioMediumBouncy
                                                    )
                                                )
                                                .combinedClickable(
                                                    onClick = {
                                                        if (isNetworkConnected || preview.isOnDevice || (!preview.playlist.isYoutubePlaylist && !preview.playlist.isPodcast)) {
                                                            search.onItemSelected()
                                                            onPlaylistClick(preview)
                                                        } else {
                                                            SmartMessage(appContext().resources.getString(R.string.no_connection), context = appContext(), type = PopupType.Error)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        menuState.display {
                                                            PlaylistsItemMenu(
                                                                navController = navController,
                                                                onDismiss = menuState::hide,
                                                                playlist = preview,
                                                                showUnlink = preview.playlist.isYoutubePlaylist && !preview.playlist.browseId.isNullOrBlank(),
                                                                showRelink = isYtSyncEnabled() && !preview.isOnDevice && !preview.playlist.isYoutubePlaylist && !preview.playlist.isPodcast,
                                                                onRelink = { relinkPlaylist(preview.playlist) },
                                                                onUnlink = {
                                                                    CoroutineScope(Dispatchers.IO).launch {
                                                                        // Converte la playlist sincronizzata in una playlist locale.
                                                                        convertPlaylistToLocal(preview.playlist)
                                                                    }
                                                                },
                                                                disableScrollingText = disableScrollingText,
                                                                onPlayNext = {
                                                                    coroutineScope.launch(
                                                                        Dispatchers.IO
                                                                    ) {
                                                                        val mediaItems =
                                                                            Database.playlistSongs(
                                                                                preview.playlist.id
                                                                            )
                                                                                .first().orEmpty()
                                                                                .map(Song::asMediaItem)
                                                                        withContext(Dispatchers.Main) {
                                                                            binder?.hybridPlayer?.addNext(
                                                                                mediaItems,
                                                                                context,
                                                                                selectedQueue
                                                                                    ?: defaultQueue()
                                                                            )
                                                                        }
                                                                    }
                                                                },
                                                                onBlacklist = {
                                                                    insertOrUpdateBlacklist(
                                                                        PlaylistType.Playlist,
                                                                        preview
                                                                    )
                                                                },
                                                            )
                                                        }
                                                    }
                                                ),
                                            disableScrollingText = disableScrollingText,
                                            isYoutubePlaylist = preview.playlist.isYoutubePlaylist,
                                            isEditable = preview.playlist.isEditable
                                        )
                                    else {
                                        // Logica OnDevice Playlist (List View)
                                        val thumbnails by produceState(emptyList<String>(), preview.folder) {
                                            onDeviceViewModel.audioFilesFromFolder(preview.folder ?: "")
                                                .map { files ->
                                                    files.asSequence()
                                                        .map { it.song }
                                                        .mapNotNull { it.thumbnailUrl?.takeIf { url -> url.isNotEmpty() } }
                                                        .take(4)
                                                        .mapNotNull { it.toThumbnail(playlistThumbnailSizePx / 2) }
                                                        .toList()
                                                }
                                                .collect { value = it }
                                        }

                                        PlaylistItem(
                                            thumbnailContent = {
                                                if (thumbnails.toSet().size == 1) {
                                                    AsyncImage(
                                                        model = thumbnails.first()
                                                            .toThumbnail(playlistThumbnailSizePx),
                                                        contentDescription = null,
                                                        contentScale = ContentScale.Crop,
                                                    )
                                                } else {
                                                    Box(modifier = Modifier.fillMaxSize()) {
                                                        listOf(
                                                            Alignment.TopStart,
                                                            Alignment.TopEnd,
                                                            Alignment.BottomStart,
                                                            Alignment.BottomEnd
                                                        ).forEachIndexed { index, alignment ->
                                                            AsyncImage(
                                                                model = thumbnails.getOrNull(index),
                                                                contentDescription = null,
                                                                contentScale = ContentScale.Crop,
                                                                modifier = Modifier
                                                                    .align(alignment)
                                                                    .size(playlistThumbnailSizeDp / 2)
                                                            )
                                                        }
                                                    }
                                                }
                                            },
                                            songCount = preview.songCount,
                                            thumbnailSizeDp = playlistThumbnailSizeDp,
                                            name = preview.playlist.name.cleanOnDeviceName(),
                                            channelName = null,
                                            alternative = false,
                                            showName = true,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .alpha(if (isNetworkConnected || preview.isOnDevice || (!preview.playlist.isYoutubePlaylist && !preview.playlist.isPodcast)) 1f else 0.45f)
                                                .animateItem( // Animazione
                                                    fadeInSpec = tween(durationMillis = 200),
                                                    fadeOutSpec = tween(durationMillis = 200),
                                                    placementSpec = spring(
                                                        stiffness = Spring.StiffnessMediumLow,
                                                        dampingRatio = Spring.DampingRatioMediumBouncy
                                                    )
                                                )
                                                .combinedClickable(
                                                    onClick = {
                                                        if (isNetworkConnected || preview.isOnDevice || (!preview.playlist.isYoutubePlaylist && !preview.playlist.isPodcast)) {
                                                            search.onItemSelected()
                                                            onPlaylistClick(preview)
                                                        } else {
                                                            SmartMessage(appContext().resources.getString(R.string.no_connection), context = appContext(), type = PopupType.Error)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        menuState.display {
                                                            PlaylistsItemMenu(
                                                                navController = navController,
                                                                onDismiss = menuState::hide,
                                                                playlist = preview,
                                                                showUnlink = preview.playlist.isYoutubePlaylist && !preview.playlist.browseId.isNullOrBlank(),
                                                                showRelink = isYtSyncEnabled() && !preview.isOnDevice && !preview.playlist.isYoutubePlaylist && !preview.playlist.isPodcast,
                                                                onRelink = { relinkPlaylist(preview.playlist) },
                                                                onUnlink = {
                                                                    CoroutineScope(Dispatchers.IO).launch {
                                                                        // Converte la playlist sincronizzata in una playlist locale.
                                                                        convertPlaylistToLocal(preview.playlist)
                                                                    }
                                                                },
                                                                disableScrollingText = disableScrollingText,
                                                                onPlayNext = {
                                                                    coroutineScope.launch(
                                                                        Dispatchers.IO
                                                                    ) {
                                                                        val mediaItems =
                                                                            Database.playlistSongs(
                                                                                preview.playlist.id
                                                                            )
                                                                                .first().orEmpty()
                                                                                .map(Song::asMediaItem)
                                                                        withContext(Dispatchers.Main) {
                                                                            binder?.hybridPlayer?.addNext(
                                                                                mediaItems,
                                                                                context,
                                                                                selectedQueue
                                                                                    ?: defaultQueue()
                                                                            )
                                                                        }
                                                                    }
                                                                },
                                                                onPlayNow = {
                                                                    coroutineScope.launch {
                                                                        val mediaItems =
                                                                            Database.playlistSongs(
                                                                                preview.playlist.id
                                                                            ).first()
                                                                                .map { it.asMediaItem }

                                                                        withContext(Dispatchers.Main) {
                                                                            binder?.hybridPlayer?.forcePlayFromBeginning(
                                                                                mediaItems
                                                                            )
                                                                        }

                                                                    }
                                                                },
                                                                onShufflePlay = {
                                                                    coroutineScope.launch(
                                                                        Dispatchers.IO
                                                                    ) {
                                                                        val mediaItems =
                                                                            Database.playlistSongs(
                                                                                preview.playlist.id
                                                                            ).first()
                                                                                .map { it.asMediaItem }
                                                                                .shuffled()

                                                                        withContext(Dispatchers.Main) {
                                                                            binder?.hybridPlayer?.forcePlayFromBeginning(
                                                                                mediaItems
                                                                            )
                                                                        }

                                                                    }
                                                                },
                                                                onBlacklist = {
                                                                    if (preview.folder == null) return@PlaylistsItemMenu
                                                                    insertOrUpdateBlacklist(
                                                                        PlaylistType.OnDevicePlaylist,
                                                                        preview
                                                                    )
                                                                },
                                                            )
                                                        }
                                                    }
                                                ),
                                            disableScrollingText = disableScrollingText,
                                        )
                                    }
                                }
                                item(key = "footer") { Spacer(modifier = Modifier.height(Dimensions.bottomSpacer)) }
                            }
                        }
                    } else {
                        LazyListContainer(state = lazyGridState) {
                            LazyVerticalGrid(
                                state = lazyGridState,
                                columns = GridCells.Adaptive(itemSize.size.dp),
                                modifier = Modifier
                                    .background(colorPalette().background0)
                                    .fillMaxSize()
                            ) {
                                val listPrefix = when (playlistType) {
                                    PlaylistType.Playlist, PlaylistType.OnDevicePlaylist -> ""
                                    PlaylistType.PinnedPlaylist -> PINNED_PREFIX
                                    PlaylistType.MonthlyPlaylist -> MONTHLY_PREFIX
                                    PlaylistType.PodcastPlaylist -> ""
                                    PlaylistType.YTPlaylist -> ""
                                }
                                val condition: (PlaylistPreview) -> Boolean = {
                                    when (playlistType) {
                                        PlaylistType.YTPlaylist -> it.playlist.isYoutubePlaylist
                                        PlaylistType.PodcastPlaylist -> it.playlist.isPodcast
                                        PlaylistType.OnDevicePlaylist -> it.isOnDevice
                                        PlaylistType.Playlist -> {
                                            when {
                                                !showPinnedPlaylists -> !it.playlist.isPinned
                                                !showMonthlyPlaylists -> !it.playlist.isMonthly
                                                else -> true
                                            }
                                        }

                                        else -> it.playlist.name.startsWith(listPrefix, true)
                                    }
                                }
                                val filteredItems = itemsOnDisplay.filter(condition)

                                items(
                                    items = filteredItems,
                                    key = { it.playlist.id }
                                ) { preview ->
                                    if (!preview.isOnDevice)
                                        PlaylistItem(
                                            playlist = preview,
                                            thumbnailSizeDp = itemSize.size.dp,
                                            thumbnailSizePx = itemSize.size.px,
                                            alternative = true,
                                            homepage = true,
                                            iconSize = itemSize.size.dp,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .alpha(if (isNetworkConnected || preview.isOnDevice || (!preview.playlist.isYoutubePlaylist && !preview.playlist.isPodcast)) 1f else 0.45f)
                                                .animateItem( // Animazione
                                                    fadeInSpec = tween(durationMillis = 200),
                                                    fadeOutSpec = tween(durationMillis = 200),
                                                    placementSpec = spring(
                                                        stiffness = Spring.StiffnessMediumLow,
                                                        dampingRatio = Spring.DampingRatioMediumBouncy
                                                    )
                                                )
                                                .combinedClickable(
                                                    onClick = {
                                                        if (isNetworkConnected || preview.isOnDevice || (!preview.playlist.isYoutubePlaylist && !preview.playlist.isPodcast)) {
                                                            search.onItemSelected()
                                                            onPlaylistClick(preview)
                                                        } else {
                                                            SmartMessage(appContext().resources.getString(R.string.no_connection), context = appContext(), type = PopupType.Error)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        menuState.display {
                                                            PlaylistsItemMenu(
                                                                navController = navController,
                                                                onDismiss = menuState::hide,
                                                                playlist = preview,
                                                                showUnlink = preview.playlist.isYoutubePlaylist && !preview.playlist.browseId.isNullOrBlank(),
                                                                showRelink = isYtSyncEnabled() && !preview.isOnDevice && !preview.playlist.isYoutubePlaylist && !preview.playlist.isPodcast,
                                                                onRelink = { relinkPlaylist(preview.playlist) },
                                                                onUnlink = {
                                                                    CoroutineScope(Dispatchers.IO).launch {
                                                                        // Converte la playlist sincronizzata in una playlist locale.
                                                                        convertPlaylistToLocal(preview.playlist)
                                                                    }
                                                                },
                                                                disableScrollingText = disableScrollingText,
                                                                onPlayNext = {
                                                                    coroutineScope.launch(
                                                                        Dispatchers.IO
                                                                    ) {
                                                                        val mediaItems =
                                                                            Database.playlistSongs(
                                                                                preview.playlist.id
                                                                            )
                                                                                .first().orEmpty()
                                                                                .map(Song::asMediaItem)
                                                                        withContext(Dispatchers.Main) {
                                                                            binder?.hybridPlayer?.addNext(
                                                                                mediaItems,
                                                                                context,
                                                                                selectedQueue
                                                                                    ?: defaultQueue()
                                                                            )
                                                                        }
                                                                    }
                                                                },
                                                                onPlayNow = {
                                                                    coroutineScope.launch(
                                                                        Dispatchers.IO
                                                                    ) {
                                                                        Database.playlistSongs(
                                                                            preview.playlist.id
                                                                        )
                                                                            .distinctUntilChanged()
                                                                            .map { it?.map(Song::asMediaItem) }
                                                                            .onEach {
                                                                                if (it != null)
                                                                                    binder?.hybridPlayer?.forcePlayFromBeginning(
                                                                                        it
                                                                                    )
                                                                            }
                                                                            .collect()
                                                                    }
                                                                },
                                                                onShufflePlay = {
                                                                    coroutineScope.launch(
                                                                        Dispatchers.IO
                                                                    ) {
                                                                        Database.playlistSongs(
                                                                            preview.playlist.id
                                                                        )
                                                                            .distinctUntilChanged()
                                                                            .map { it?.map(Song::asMediaItem) }
                                                                            .onEach {
                                                                                withContext(
                                                                                    Dispatchers.Main
                                                                                ) {
                                                                                    if (it != null)
                                                                                        binder?.hybridPlayer?.forcePlayFromBeginning(
                                                                                            it.shuffled()
                                                                                        )
                                                                                }
                                                                            }
                                                                            .collect()
                                                                    }
                                                                },
                                                                onBlacklist = {
                                                                    insertOrUpdateBlacklist(
                                                                        PlaylistType.Playlist,
                                                                        preview
                                                                    )
                                                                },
                                                            )
                                                        }
                                                    }
                                                ),
                                            disableScrollingText = disableScrollingText,
                                            isYoutubePlaylist = preview.playlist.isYoutubePlaylist,
                                            isEditable = preview.playlist.isEditable,
                                        )
                                    else {
                                        // Logica OnDevice Playlist (Grid View)
                                        val thumbnails by produceState(emptyList<String>(), preview.folder) {
                                            onDeviceViewModel.audioFilesFromFolder(preview.folder ?: "")
                                                .map { files ->
                                                    files.asSequence()
                                                        .map { it.song }
                                                        .mapNotNull { it.thumbnailUrl?.takeIf { url -> url.isNotEmpty() } }
                                                        .take(4)
                                                        .mapNotNull { it.toThumbnail(playlistThumbnailSizePx / 2) }
                                                        .toList()
                                                }
                                                .collect { value = it }
                                        }

                                        PlaylistItem(
                                            thumbnailContent = {
                                                if (thumbnails.toSet().size == 1) {
                                                    AsyncImage(
                                                        model = thumbnails.first()
                                                            .toThumbnail(playlistThumbnailSizePx),
                                                        contentDescription = null,
                                                        contentScale = ContentScale.Crop,
                                                    )
                                                } else {
                                                    Box(modifier = Modifier.fillMaxSize()) {
                                                        listOf(
                                                            Alignment.TopStart,
                                                            Alignment.TopEnd,
                                                            Alignment.BottomStart,
                                                            Alignment.BottomEnd
                                                        ).forEachIndexed { index, alignment ->
                                                            AsyncImage(
                                                                model = thumbnails.getOrNull(index),
                                                                contentDescription = null,
                                                                contentScale = ContentScale.Crop,
                                                                modifier = Modifier
                                                                    .align(alignment)
                                                                    .size(playlistThumbnailSizeDp / 2)
                                                            )
                                                        }
                                                    }
                                                }
                                            },
                                            songCount = preview.songCount,
                                            thumbnailSizeDp = playlistThumbnailSizeDp,
                                            name = preview.playlist.name.cleanOnDeviceName(),
                                            channelName = null,
                                            alternative = true,
                                            showName = true,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .alpha(if (isNetworkConnected || preview.isOnDevice || (!preview.playlist.isYoutubePlaylist && !preview.playlist.isPodcast)) 1f else 0.45f)
                                                .animateItem( // Animazione
                                                    fadeInSpec = tween(durationMillis = 200),
                                                    fadeOutSpec = tween(durationMillis = 200),
                                                    placementSpec = spring(
                                                        stiffness = Spring.StiffnessMediumLow,
                                                        dampingRatio = Spring.DampingRatioMediumBouncy
                                                    )
                                                )
                                                .combinedClickable(
                                                    onClick = {
                                                        if (isNetworkConnected || preview.isOnDevice || (!preview.playlist.isYoutubePlaylist && !preview.playlist.isPodcast)) {
                                                            search.onItemSelected()
                                                            onPlaylistClick(preview)
                                                        } else {
                                                            SmartMessage(appContext().resources.getString(R.string.no_connection), context = appContext(), type = PopupType.Error)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        menuState.display {
                                                            PlaylistsItemMenu(
                                                                navController = navController,
                                                                onDismiss = menuState::hide,
                                                                playlist = preview,
                                                                showUnlink = preview.playlist.isYoutubePlaylist && !preview.playlist.browseId.isNullOrBlank(),
                                                                showRelink = isYtSyncEnabled() && !preview.isOnDevice && !preview.playlist.isYoutubePlaylist && !preview.playlist.isPodcast,
                                                                onRelink = { relinkPlaylist(preview.playlist) },
                                                                onUnlink = {
                                                                    CoroutineScope(Dispatchers.IO).launch {
                                                                        // Converte la playlist sincronizzata in una playlist locale.
                                                                        convertPlaylistToLocal(preview.playlist)
                                                                    }
                                                                },
                                                                disableScrollingText = disableScrollingText,
                                                                onPlayNext = {
                                                                    coroutineScope.launch(
                                                                        Dispatchers.IO
                                                                    ) {
                                                                        val mediaItems =
                                                                            Database.playlistSongs(
                                                                                preview.playlist.id
                                                                            )
                                                                                .first().orEmpty()
                                                                                .map(Song::asMediaItem)
                                                                        withContext(Dispatchers.Main) {
                                                                            binder?.hybridPlayer?.addNext(
                                                                                mediaItems,
                                                                                context,
                                                                                selectedQueue
                                                                                    ?: defaultQueue()
                                                                            )
                                                                        }
                                                                    }
                                                                },
                                                                onPlayNow = {
                                                                    coroutineScope.launch(
                                                                        Dispatchers.IO
                                                                    ) {
                                                                        Database.playlistSongs(
                                                                            preview.playlist.id
                                                                        )
                                                                            .distinctUntilChanged()
                                                                            .map { it?.map(Song::asMediaItem) }
                                                                            .onEach {
                                                                                if (it != null)
                                                                                    binder?.hybridPlayer?.forcePlayFromBeginning(
                                                                                        it
                                                                                    )
                                                                            }
                                                                            .collect()
                                                                    }
                                                                },
                                                                onShufflePlay = {
                                                                    coroutineScope.launch(
                                                                        Dispatchers.IO
                                                                    ) {
                                                                        Database.playlistSongs(
                                                                            preview.playlist.id
                                                                        )
                                                                            .distinctUntilChanged()
                                                                            .map { it?.map(Song::asMediaItem) }
                                                                            .onEach {
                                                                                withContext(
                                                                                    Dispatchers.Main
                                                                                ) {
                                                                                    if (it != null)
                                                                                        binder?.hybridPlayer?.forcePlayFromBeginning(
                                                                                            it.shuffled()
                                                                                        )
                                                                                }
                                                                            }
                                                                            .collect()
                                                                    }
                                                                },
                                                                onBlacklist = {
                                                                    if (preview.folder == null) return@PlaylistsItemMenu
                                                                    insertOrUpdateBlacklist(
                                                                        PlaylistType.OnDevicePlaylist,
                                                                        preview
                                                                    )
                                                                },
                                                            )
                                                        }
                                                    }
                                                ),
                                            disableScrollingText = disableScrollingText,
                                        )
                                    }
                                }
                                item(key = "footer", span = { GridItemSpan(maxLineSpan) }) {
                                    Spacer(modifier = Modifier.height(Dimensions.bottomSpacer))
                                }
                            }
                        }
                    }
                }
            }

            FloatingActionsContainerWithScrollToTop(lazyGridState = lazyGridState)

            val showFloatingIcon = appSettings.showFloatingIcon
            if (UiType.ViMusic.isCurrent() && showFloatingIcon)
                MultiFloatingActionsContainer(
                    iconId = R.drawable.search,
                    onClick = onSearchClick,
                    onClickSettings = onSettingsClick,
                    onClickSearch = onSearchClick
                )
        }
    }
}
