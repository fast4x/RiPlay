package it.fast4x.riplay.ui.screens.home

import it.fast4x.riplay.data.icon
import it.fast4x.riplay.data.menuItem
import it.fast4x.riplay.data.titleId
import it.fast4x.riplay.data.textId
import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import coil.compose.AsyncImage
import it.fast4x.riplay.extensions.persist.persistList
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
import it.fast4x.riplay.commonutils.YTP_PREFIX
import it.fast4x.riplay.commonutils.toThumbnail
import it.fast4x.riplay.utils.appContext
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.enums.PlaylistSortBy
import it.fast4x.riplay.enums.PlaylistType
import it.fast4x.riplay.enums.UiType
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.data.models.PlaylistPreview
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.SongPlaylistMap
import it.fast4x.riplay.ui.components.ButtonsRow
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
import it.fast4x.riplay.data.models.SongEntity
import it.fast4x.riplay.ui.components.PullToRefreshBox
import it.fast4x.riplay.ui.components.themed.IDialog
import it.fast4x.riplay.ui.components.themed.Search
import it.fast4x.riplay.ui.components.navigation.header.TabToolBar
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
import it.fast4x.riplay.ui.components.themed.PlaylistsItemMenu
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.styling.px
import it.fast4x.riplay.utils.CheckAndCreateMonthlyPlaylist
import it.fast4x.riplay.utils.LazyListContainer
import it.fast4x.riplay.utils.addNext
import it.fast4x.riplay.utils.cleanOnDeviceName
import it.fast4x.riplay.utils.forcePlayFromBeginning
import it.fast4x.riplay.utils.getRoundnessShape
import it.fast4x.riplay.utils.insertOrUpdateBlacklist
import it.fast4x.riplay.utils.typography
import it.fast4x.riplay.utils.viewTypeToolbutton
import it.fast4x.riplay.utils.YouTubeSyncQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.collections.map
import kotlinx.coroutines.runBlocking
import timber.log.Timber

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

    val blacklistIds by remember {
        Database.blacklisted(listOf(BlacklistType.Playlist.name))
            .map { list -> list.mapTo(hashSetOf()) { it.path } }
    }.collectAsStateWithLifecycle(initialValue = emptySet())

    fun PlaylistPreview.matchesType(type: PlaylistType): Boolean  {
        val listPrefix = when (playlistType) {
            PlaylistType.Playlist, PlaylistType.OnDevicePlaylist -> ""
            PlaylistType.PinnedPlaylist -> PINNED_PREFIX
            PlaylistType.MonthlyPlaylist -> MONTHLY_PREFIX
            PlaylistType.PodcastPlaylist -> ""
            PlaylistType.YTPlaylist -> YTP_PREFIX
        }
        return when (type) {
            PlaylistType.YTPlaylist -> playlist.isYoutubePlaylist
            PlaylistType.PodcastPlaylist -> playlist.isPodcast
            PlaylistType.OnDevicePlaylist -> isOnDevice
            else -> playlist.name.startsWith(listPrefix, true)
        }
    }

    val itemsOnDisplay = remember(items, search.input, blacklistIds, playlistType) {
        val q = search.input
        items.asSequence()
            .filter { q.isBlank() || it.playlist.name.contains(q, true) }
            .filter { it.playlist.id.toString() !in blacklistIds }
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

        override fun onSet(newValue: String) {
            CoroutineScope(Dispatchers.IO).launch {
                if (!isYtSyncEnabled()) {
                    // Sincronizzazione disattivata / non loggato: playlist locale.
                    Database.asyncTransaction {
                        insert(Playlist(name = newValue))
                    }
                    return@launch
                }

                // Con sync attivo provo la creazione remota solo se c'è rete.
                val remoteId = if (isNetworkConnected()) {
                    EnvironmentExt.createPlaylist(newValue).getOrNull()
                        ?.removePrefix("VL")
                        ?.takeIf { it.isNotBlank() }
                } else null

                if (remoteId != null) {
                    Database.asyncTransaction {
                        insert(
                            Playlist(
                                name = newValue,
                                browseId = remoteId,
                                isYoutubePlaylist = true,
                                isEditable = true
                            )
                        )
                    }
                } else {
                    // Creo subito la playlist locale e metto in coda la
                    // creazione remota: i brani aggiunti nel frattempo verranno
                    // riportati online appena la playlist esiste su YouTube.
                    val localPlaylistId = Database.insert(Playlist(name = newValue))
                    if (localPlaylistId != -1L) {
                        YouTubeSyncQueue.enqueueCreatePlaylist(localPlaylistId, newValue)
                    }
                }
            }
            onDismiss()
        }
    }

    val currentDateTime = LocalDateTime.now()
    val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH:mm:ss")
    var time by remember { mutableStateOf("") }
    val formattedDate = currentDateTime.format(formatter)


    val importPlaylistSpotifyDialog = ImportSongsFromSpotifyCSV.init(
        beforeTransaction = { _, row, pname ->
            time = formattedDate
            val playlistName = row["PlaylistName"] ?: "${pname?.substringBeforeLast('.')} $time"
            plistId = playlistName.let {
                runBlocking { Database.playlistExistByName(it) }
            }

            SmartMessage( context.resources.getString(R.string.info_import_importing, playlistName), context = context)

            if (plistId == 0L)
                plistId = playlistName.let {
                    runBlocking { Database.insert(Playlist(plistId, it, row["PlaylistBrowseId"])) }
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
            if (artists.isNotEmpty()) {
                runBlocking {
                    Database.insert(
                        artists,
                        artists.map { artist ->
                            SongArtistMap(
                                songId = song.id,
                                artistId = artist.id
                            )
                        }
                    )
                }
            }
        }
    )


    val importPlaylistDeezerDialog = ImportSongsFromDeezerCSV.init(
        beforeTransaction = { _, row, pname ->
            time = formattedDate
            val playlistName = row["Playlist name"] ?: "${pname?.substringBeforeLast('.')} $time"
            plistId = playlistName.let {
                runBlocking { Database.playlistExistByName(it) }
            }

            SmartMessage( context.resources.getString(R.string.info_import_importing, playlistName), context = context)

            if (plistId == 0L)
                plistId = playlistName.let {
                    runBlocking { Database.insert(Playlist(plistId, it)) }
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
                runBlocking { Database.insert(
                    artists,
                    artists.map { artist ->
                        SongArtistMap(
                            songId = song.id,
                            artistId = artist.id
                        )
                    }
                ) }
            }
        }
    )

    val importPlaylistDialog = ImportSongsFromCSV.init(
        beforeTransaction = { _, row ->
            time = formattedDate
            val playlistName = row["PlaylistName"] ?: "New Playlist $time"
            plistId = playlistName.let {
                runBlocking { Database.playlistExistByName(it) }
            }

            SmartMessage( context.resources.getString(R.string.info_import_importing, playlistName), context = context)

            if (plistId == 0L)
                plistId = playlistName.let {
                    runBlocking { Database.insert(Playlist(plistId, it, row["PlaylistBrowseId"])) }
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
                runBlocking { Database.insert(
                    artists,
                    artists.map { artist ->
                        SongArtistMap(
                            songId = song.id,
                            artistId = artist.id
                        )
                    }
                ) }
            }
        }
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
        refreshScope.launch(Dispatchers.IO) {
            refreshing = true
            justSynced = false
            delay(500)
            refreshing = false
        }
    }

    LaunchedEffect(Unit,justSynced) {
        if ((!justSynced) && importYTMPrivatePlaylists())
            justSynced = true
    }

    val onDeviceViewModel = LocalOnDeviceViewModel.current

    val sortBy = appSettings.playlistSortBy
    val sortOrder = appSettings.playlistSortOrder
    val sortOrderIconRotation by animateFloatAsState(
        targetValue = if (sortOrder == SortOrder.Ascending) 0f else 180f,
        animationSpec = tween(durationMillis = 400, easing = LinearEasing), label = ""
    )

    val isNetworkConnected = rememberIsNetworkConnected()

    LaunchedEffect(isNetworkConnected) {
        if (!isNetworkConnected && playlistType !in listOf(PlaylistType.OnDevicePlaylist))
            appSettingsManager.updateSettings(
                appSettingsManager.activeSettings.value.copy(playlistType = PlaylistType.OnDevicePlaylist)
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

    val blacklisted = remember {
        Database.blacklisted(listOf(BlacklistType.Playlist.name))
    }.collectAsState(initial = null, context = Dispatchers.IO)

    val showPinnedPlaylists = appSettings.showPinnedPlaylists
    val showMonthlyPlaylists = appSettings.showMonthlyPlaylists
    val showPipedPlaylists = appSettings.showPipedPlaylists

    val buttonsList = (if (isNetworkConnected) mutableListOf(PlaylistType.Playlist to stringResource(R.string.playlists)) else emptyList()).toMutableList()
    if (isNetworkConnected) {
        buttonsList += PlaylistType.YTPlaylist to stringResource(R.string.library)
        buttonsList += PlaylistType.PodcastPlaylist to stringResource(R.string.podcasts)
        if (showPinnedPlaylists) buttonsList += PlaylistType.PinnedPlaylist to stringResource(R.string.pinned_playlists)
        if (showMonthlyPlaylists) buttonsList += PlaylistType.MonthlyPlaylist to stringResource(R.string.monthly_playlists)
    }

    buttonsList += PlaylistType.OnDevicePlaylist to stringResource(R.string.on_device)

    newPlaylistDialog.Render()

    if (showSpotifyUrlImport) {
        ImportPlaylistFromSpotifyUrlDialog(
            onDismiss = { showSpotifyUrlImport = false }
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        ButtonsRow(
                            buttons = buttonsList,
                            currentValue = playlistType,
                            onValueUpdate = {
                                coroutineScope.launch {
                                    appSettingsManager.updateSettings(
                                        appSettingsManager.activeSettings.value.copy(playlistType = it)
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // SORT CONTROLS
                    var isSortExpanded by remember { mutableStateOf(false) }

                    // Timer per auto-chiusura dopo 3 secondi di inattività
                    LaunchedEffect(isSortExpanded) {
                        if (isSortExpanded) {
                            delay(3000)
                            isSortExpanded = false
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            // Animazione della larghezza quando si espande/contrae
                            .animateContentSize(animationSpec = tween(durationMillis = 300))
                            .clip(getRoundnessShape())
                            .background(colorPalette().background1.copy(alpha = 0.5f))
                            .clickable {
                                // Se è espanso -> Apre il menu ordinamento
                                // Se è chiuso -> Espande il chip
                                if (isSortExpanded) {
                                    menuState.display { sortMenu() }
                                } else {
                                    isSortExpanded = true
                                }
                            }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        // TESTO dell'ordinamento (Animato)
                        AnimatedVisibility(
                            visible = isSortExpanded,
                            enter = fadeIn(tween(200)) + expandHorizontally(expandFrom = Alignment.Start),
                            exit = fadeOut(tween(200)) + shrinkHorizontally(shrinkTowards = Alignment.Start)
                        ) {
                            Text(
                                text = stringResource(sortBy.textId),
                                style = typography().xs,
                                color = colorPalette().textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(end = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(2.dp))

                        HeaderIconButton(
                            icon = R.drawable.arrow_up,
                            color = colorPalette().text,
                            onClick = {
                                // Cliccando la freccia:
                                // Se espanso -> Inverte ordine (e resetta timer)
                                // Se chiuso -> Espande il chip
                                if (isSortExpanded) {
                                    coroutineScope.launch {
                                        appSettingsManager.updateSettings(
                                            appSettingsManager.activeSettings.value.copy(playlistSortOrder = !sortOrder)
                                        )
                                    }
                                } else {
                                    isSortExpanded = true
                                }
                            },
                            onLongClick = { menuState.display { sortMenu() } },
                            modifier = Modifier
                                .graphicsLayer { rotationZ = sortOrderIconRotation }

                        )
                    }

                }

                // 3. Toolbar
                val buttons = mutableListOf(
                    search, shuffle, newPlaylistDialog, importButton, itemSize, viewType
                ).apply {
                    if (playlistType == PlaylistType.OnDevicePlaylist)
                        add(toggleOndeviceFolderName)
                }
                TabToolBar.Buttons(buttons)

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
                                    PlaylistType.YTPlaylist -> YTP_PREFIX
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
                                                        search.onItemSelected()
                                                        onPlaylistClick(preview)
                                                    },
                                                    onLongClick = {
                                                        menuState.display {
                                                            PlaylistsItemMenu(
                                                                navController = navController,
                                                                onDismiss = menuState::hide,
                                                                playlist = preview,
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
                                                        search.onItemSelected()
                                                        onPlaylistClick(preview)
                                                    },
                                                    onLongClick = {
                                                        menuState.display {
                                                            PlaylistsItemMenu(
                                                                navController = navController,
                                                                onDismiss = menuState::hide,
                                                                playlist = preview,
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
                                    PlaylistType.YTPlaylist -> YTP_PREFIX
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
                                                        search.onItemSelected()
                                                        onPlaylistClick(preview)
                                                    },
                                                    onLongClick = {
                                                        menuState.display {
                                                            PlaylistsItemMenu(
                                                                navController = navController,
                                                                onDismiss = menuState::hide,
                                                                playlist = preview,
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
                                                        search.onItemSelected()
                                                        onPlaylistClick(preview)
                                                    },
                                                    onLongClick = {
                                                        menuState.display {
                                                            PlaylistsItemMenu(
                                                                navController = navController,
                                                                onDismiss = menuState::hide,
                                                                playlist = preview,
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
