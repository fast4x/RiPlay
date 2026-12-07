package it.fast4x.riplay.ui.screens.home


import it.fast4x.riplay.ui.components.tv.LocalIsTv
import it.fast4x.riplay.ui.components.tv.tvFocusRing
import it.fast4x.riplay.data.icon
import it.fast4x.riplay.data.menuItem
import it.fast4x.riplay.data.titleId
import it.fast4x.riplay.data.textId
import it.fast4x.riplay.data.update
import it.fast4x.riplay.data.insert
import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.Checkbox
import androidx.compose.material.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import com.github.doyaaaaaken.kotlincsv.dsl.csvReader
import io.github.oikvpqya.compose.fastscroller.VerticalScrollbar
import io.github.oikvpqya.compose.fastscroller.rememberScrollbarAdapter
import it.fast4x.riplay.BuildConfig
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.extensions.persist.persistList
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.commonutils.EXPLICIT_PREFIX
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.LocalSelectedQueue
import it.fast4x.riplay.R
import it.fast4x.riplay.utils.appContext
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.enums.BuiltInPlaylist
import it.fast4x.riplay.enums.DurationInMinutes
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.enums.OnDeviceFolderSortBy
import it.fast4x.riplay.enums.OnDeviceSongSortBy
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.enums.QueueSelection
import it.fast4x.riplay.enums.SongSortBy
import it.fast4x.riplay.enums.SortOrder
import it.fast4x.riplay.enums.UiType
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.extensions.ondevice.Folder
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.SongEntity
import it.fast4x.riplay.data.models.SongPlaylistMap
import it.fast4x.riplay.data.models.defaultQueue
import it.fast4x.riplay.extensions.ondevice.OnDeviceViewModel
import it.fast4x.riplay.utils.LOCAL_KEY_PREFIX
import it.fast4x.riplay.utils.thumbnailShape
import it.fast4x.riplay.utils.typography
import it.fast4x.riplay.ui.components.ButtonsRow
import it.fast4x.riplay.ui.components.LocalGlobalSheetState
import it.fast4x.riplay.ui.components.SwipeablePlaylistItem
import it.fast4x.riplay.ui.components.themed.ConfirmationDialog
import it.fast4x.riplay.ui.components.themed.FloatingActionsContainerWithScrollToTop
import it.fast4x.riplay.ui.components.themed.FolderItemMenu
import it.fast4x.riplay.ui.components.themed.HeaderIconButton
import it.fast4x.riplay.ui.components.themed.HeaderInfo
import it.fast4x.riplay.ui.components.themed.IconButton
import it.fast4x.riplay.ui.components.themed.InHistoryMediaItemMenu
import it.fast4x.riplay.ui.components.themed.InputTextDialog
import it.fast4x.riplay.ui.components.themed.MultiFloatingActionsContainer
import it.fast4x.riplay.ui.components.themed.NowPlayingSongIndicator
import it.fast4x.riplay.ui.components.themed.PeriodMenu
import it.fast4x.riplay.ui.components.themed.PlaylistsItemMenu
import it.fast4x.riplay.ui.components.themed.SecondaryTextButton
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.items.FolderItem
import it.fast4x.riplay.ui.items.SongItem
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.favoritesIcon
import it.fast4x.riplay.ui.styling.onOverlay
import it.fast4x.riplay.ui.styling.overlay
import it.fast4x.riplay.ui.styling.px
import it.fast4x.riplay.utils.OnDeviceOrganize
import it.fast4x.riplay.utils.addNext
import it.fast4x.riplay.utils.asMediaItem
import it.fast4x.riplay.ui.styling.center
import it.fast4x.riplay.ui.styling.color
import it.fast4x.riplay.commonutils.durationTextToMillis
import it.fast4x.riplay.enums.BlacklistType
import it.fast4x.riplay.enums.ExportType
import it.fast4x.riplay.extensions.appviewmodel.rememberIsNetworkConnected
import it.fast4x.riplay.extensions.exporter.Exporter
import it.fast4x.riplay.utils.enqueue
import it.fast4x.riplay.utils.forcePlayAtIndex
import it.fast4x.riplay.utils.forcePlayFromBeginning
import it.fast4x.riplay.utils.hasPermission
import it.fast4x.riplay.utils.isCompositionLaunched
import it.fast4x.riplay.ui.styling.secondary
import it.fast4x.riplay.ui.styling.semiBold
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import androidx.compose.runtime.produceState
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.max
import kotlin.math.min
import kotlin.time.Duration
import it.fast4x.riplay.ui.screens.settings.isYtSyncEnabled
import it.fast4x.riplay.utils.addToYtLikedSongs
import it.fast4x.riplay.utils.addToYtPlaylist
import it.fast4x.riplay.utils.asSong
import it.fast4x.riplay.utils.formatAsDuration
import it.fast4x.riplay.ui.components.tab.TabHeader
import it.fast4x.riplay.ui.components.themed.EnumsMenu
import it.fast4x.riplay.ui.components.themed.rememberZoundHubAiHiddenPredicate
import it.fast4x.riplay.ui.components.themed.zoundHubArtistNames
import it.fast4x.riplay.utils.getRoundnessShape
import it.fast4x.riplay.utils.insertOrUpdateBlacklist
import it.fast4x.riplay.utils.isMusicVault
import it.fast4x.riplay.utils.isWebDav
import it.fast4x.zoundhub.ZoundHubService
import kotlinx.coroutines.delay
import kotlinx.serialization.ExperimentalSerializationApi
import kotlin.sequences.filter

/**
 * Risultato della preparazione della lista brani SUL DISPOSITIVO per
 * HomeSongs (FIX FREEZE v1.3): organizzazione cartelle, sort, blacklist e
 * filtro AI vengono calcolati su Dispatchers.Default via produceState; la
 * composizione legge solo questo stato prodotto (mai bloccante).
 */
private data class OnDevicePrepared(
    val songs: List<SongEntity>,
    val folders: List<Folder>,
    val currentFolder: Folder?,
)


@ExperimentalSerializationApi
@OptIn(ExperimentalMaterial3Api::class)
@ExperimentalTextApi
@SuppressLint("SuspiciousIndentation")
@ExperimentalFoundationApi
@ExperimentalAnimationApi
@ExperimentalComposeUiApi
@UnstableApi
@Composable
fun HomeSongs(
    navController: NavController,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val binder = LocalPlayerServiceBinder.current
    val menuState = LocalGlobalSheetState.current
    val selectedQueue = LocalSelectedQueue.current
    val thumbnailSizeDp = Dimensions.thumbnails.song
    val thumbnailSizePx = thumbnailSizeDp.px

    val sortBy = appSettings.songSortBy
    val sortOrder = appSettings.songSortOrder
    val parentalControlEnabled = appSettings.parentalControlEnabled

    var items by persistList<SongEntity>("home/songs")

    var filter: String? by rememberSaveable { mutableStateOf(null) }
    val builtInPlaylist = appSettings.builtInPlaylist

    val context = LocalContext.current

    val thumbnailRoundness = appearanceSettings.thumbnailRoundness

    var showHiddenSongs by remember { mutableStateOf(0) }
    val includeLocalSongs = appSettings.includeLocalSongs
    val autoShuffle = appSettings.autoShuffle

    val maxTopPlaylistItems = appSettings.maxTopPlaylistItems
    val topPlaylistPeriod = appSettings.topPlaylistPeriod

    var scrollToNowPlaying by remember { mutableStateOf(false) }
    var nowPlayingItem by remember { mutableIntStateOf(-1) }

    /************ OnDevice Permissions */
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE

    var relaunchPermission by remember { mutableStateOf(false) }

    var hasPermission by remember(isCompositionLaunched()) {
        mutableStateOf(context.applicationContext.hasPermission(permission))
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { hasPermission = it }
    )

    val backButtonFolder = Folder(name = "..", note = "Previous")
    val showFolders = appSettings.showFoldersOnDevice

    val sortByOnDevice = appSettings.onDeviceSongSortBy
    val sortByFolderOnDevice = appSettings.onDeviceFolderSortBy
    val sortOrderOnDevice = appSettings.songSortOrder

    val defaultFolder = appSettings.defaultFolder
    val onDeviceViewModel: OnDeviceViewModel = viewModel()
    val songsDevice by onDeviceViewModel.audioFiles.collectAsState()

    // Ricarica la libreria on-device quando cambia la cartella configurata in
    // impostazioni ("On device music folder" -> appSettings.folderPath): così il
    // filtro per cartella di OnDeviceViewModel si applica subito anche restando su Home.
    val onDeviceFolderPath = appSettings.folderPath
    LaunchedEffect(onDeviceFolderPath, builtInPlaylist) {
        if (builtInPlaylist == BuiltInPlaylist.OnDevice) {
            onDeviceViewModel.loadAudioFiles()
        }
    }

    var songs: List<SongEntity> = emptyList()
    var folders: List<Folder> = emptyList()

    // Filtro "nascondi contenuti AI" (ZoundHub): attivo solo con catalogo pronto.
    val zoundHubAiHidden = rememberZoundHubAiHiddenPredicate()

    // Chiave di ricerca normalizzata: String? -> String ("" se null)
    val q = filter.orEmpty()

    // visibleItems/filteredSongs gestiscono solo la ricerca testuale:
    // il filtro AI e' gia' stato applicato a monte, sul dato caricato.
    val visibleItems = remember(items, q) {
        if (q.isBlank()) items
        else items.filter {
            it.song.title.contains(q, true) ||
                    it.song.artistsText?.contains(q, true) == true ||
                    it.albumTitle?.contains(q, true) == true
        }
    }

    var filteredSongs = remember(songs, q) {
        if (q.isBlank()) songs
        else songs.filter {
            it.song.title.contains(q, true) ||
                    it.song.artistsText?.contains(q, true) == true ||
                    it.albumTitle?.contains(q, true) == true
        }
    }

    var filteredFolders = remember(folders, q) {
        if (q.isBlank()) folders
        else folders.filter { it.name.contains(q, true) }
    }

    var currentFolder: Folder? = null
    var currentFolderPath by remember { mutableStateOf(defaultFolder) }

    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            context.applicationContext.contentResolver.openInputStream(uri)?.use { inputStream ->
                csvReader().open(inputStream) {
                    readAllWithHeaderAsSequence().forEachIndexed { index, row: Map<String, String> ->
                        Database.asyncTransaction {
                            if (row["MediaId"] != null && row["Title"] != null) {
                                val song = row["MediaId"]?.let {
                                    row["Title"]?.let { it1 ->
                                        Song(
                                            id = it,
                                            title = it1,
                                            artistsText = row["Artists"],
                                            durationText = row["Duration"],
                                            thumbnailUrl = row["ThumbnailUrl"],
                                            totalPlayTimeMs = 1L
                                        )
                                    }
                                }
                                if (song != null) {
                                    Database.upsert(song)
                                    Database.like(song.id, System.currentTimeMillis())
                                }
                            }
                        }
                    }
                }
            }
        }

    /************ Playlist Buttons Config */
    val showFavoritesPlaylist = appSettings.showFavoritesPlaylist
    val showDislikedPlaylist = appSettings.showDislikedPlaylist
    val showMyTopPlaylist = appSettings.showMyTopPlaylist
    val showOnDevicePlaylist = appSettings.showOnDevicePlaylist
    val isNetworkConnected = rememberIsNetworkConnected()

    val buttonsList = (if (isNetworkConnected) listOf(BuiltInPlaylist.All to stringResource(R.string.all)) else emptyList()).toMutableList()

    if (showFavoritesPlaylist && isNetworkConnected) buttonsList += BuiltInPlaylist.Favorites to stringResource(R.string.favorites)
    if (showDislikedPlaylist && isNetworkConnected) buttonsList += BuiltInPlaylist.Disliked to stringResource(R.string.disliked)

    if (showMyTopPlaylist && isNetworkConnected) buttonsList += BuiltInPlaylist.Top to String.format(stringResource(R.string.my_playlist_top), maxTopPlaylistItems.number)

    if (BuildConfig.FLAVOR == "full" && appSettings.musicVaultEnabled)
        buttonsList += BuiltInPlaylist.MusicVault to stringResource(R.string.settings_music_vault_title)

    if (showOnDevicePlaylist) buttonsList += BuiltInPlaylist.OnDevice to stringResource(R.string.on_device)
    if (appSettings.isWebDavEnabled) buttonsList += BuiltInPlaylist.WebDav to stringResource(R.string.webdav)

    val excludeSongWithDurationLimit = appSettings.excludeSongWithDurationLimit
    val hapticFeedback = LocalHapticFeedback.current
    val disableScrollingText = appearanceSettings.disableScrollingText

    val blacklisted = remember {
        Database.blacklisted(listOf(BlacklistType.Song.name, BlacklistType.Video.name, BlacklistType.Folder.name))
    }.collectAsState(initial = null, context = Dispatchers.IO)

    LaunchedEffect(Unit, isNetworkConnected, sortByOnDevice, sortOrderOnDevice,
        sortBy,
        builtInPlaylist,
        sortOrder,
        filter,
        showHiddenSongs,
        includeLocalSongs,
        Unit,
        topPlaylistPeriod,
        // ZoundHub: al cambio di impostazione/catalogo il predicato cambia
        // istanza e il caricamento dati si rilancia col filtro aggiornato
        zoundHubAiHidden) {

        val targetBuiltInPlaylist = if (!isNetworkConnected && builtInPlaylist !in listOf(
                BuiltInPlaylist.OnDevice,
                BuiltInPlaylist.MusicVault
            )) {
            BuiltInPlaylist.MusicVault
        } else {
            builtInPlaylist
        }



        // Database Loading Logic
        when (targetBuiltInPlaylist) {
            BuiltInPlaylist.All, BuiltInPlaylist.MusicVault -> {
                Database.songs(sortBy, sortOrder, showHiddenSongs)
                    // FIX FREEZE v1.3: blacklist + filtro AI su Dispatchers.Default;
                    // il collect sul main si limita ad assegnare il risultato.
                    .map { list ->
                        list.filter { item ->
                            blacklisted.value?.map { it.path }?.contains(item.song.id) == false
                        }
                            .filter {
                                if (builtInPlaylist == BuiltInPlaylist.All) true else it.song.isMusicVault
                            }
                            // ZoundHub: nasconde i brani AI a livello dati
                            // (cache processuale thread-safe, vedi AiBadge.kt)
                            .filter { !zoundHubAiHidden(it.song.zoundHubArtistNames()) }
                    }
                    .flowOn(Dispatchers.Default)
                    .collect { items = it }

            }

            BuiltInPlaylist.Favorites, BuiltInPlaylist.Top, BuiltInPlaylist.Disliked -> {
                    if (builtInPlaylist == BuiltInPlaylist.Favorites) {
                        Database.songsFavorites(sortBy, sortOrder)
                            .map { list ->
                                (if (autoShuffle) list.shuffled() else list).filter { item ->
                                    blacklisted.value?.map { it.path }
                                        ?.contains(item.song.id) == false
                                }
                                    // ZoundHub: nasconde i brani AI a livello dati
                                    .filter { !zoundHubAiHidden(it.song.zoundHubArtistNames()) }
                            }
                            .flowOn(Dispatchers.Default)
                            .collect { items = it }
                    }
                    if (builtInPlaylist == BuiltInPlaylist.Disliked) {
                        Database.songsDisliked(sortBy, sortOrder)
                            .map { list ->
                                (if (autoShuffle) list.shuffled() else list).filter { item ->
                                    blacklisted.value?.map { it.path }
                                        ?.contains(item.song.id) == false
                                }
                                    // ZoundHub: nasconde i brani AI a livello dati
                                    .filter { !zoundHubAiHidden(it.song.zoundHubArtistNames()) }
                            }
                            .flowOn(Dispatchers.Default)
                            .collect { items = it }
                    }
                    if (builtInPlaylist == BuiltInPlaylist.Top) {
                        if (topPlaylistPeriod.duration == Duration.INFINITE) {
                            Database.songsEntityByPlayTimeWithLimitDesc(limit = maxTopPlaylistItems.number.toInt())
                                .map { list ->
                                    list.filter { item ->
                                        if (excludeSongWithDurationLimit == DurationInMinutes.Disabled) true
                                        else (item.song.durationText?.let { durationTextToMillis(it) }
                                            ?: 0L) < excludeSongWithDurationLimit.milliSeconds
                                    }.filter { item ->
                                        blacklisted.value?.map { it.path }
                                            ?.contains(item.song.id) == false
                                    }
                                        // ZoundHub: nasconde i brani AI a livello dati
                                        .filter { !zoundHubAiHidden(it.song.zoundHubArtistNames()) }
                                }
                                .flowOn(Dispatchers.Default)
                                .collect { items = it }
                        } else {
                            Database.trendingSongEntity(
                                limit = maxTopPlaylistItems.number.toInt(),
                                period = topPlaylistPeriod.duration.inWholeMilliseconds
                            ).map { list ->
                                list.filter { item ->
                                    if (excludeSongWithDurationLimit == DurationInMinutes.Disabled) true
                                    else (item.song.durationText?.let { durationTextToMillis(it) }
                                        ?: 0L) < excludeSongWithDurationLimit.milliSeconds
                                }.filter { item ->
                                    blacklisted.value?.map { it.path }
                                        ?.contains(item.song.id) == false
                                }
                                    // ZoundHub: nasconde i brani AI a livello dati
                                    .filter { !zoundHubAiHidden(it.song.zoundHubArtistNames()) }
                            }
                            .flowOn(Dispatchers.Default)
                            .collect { items = it }
                        }
                    }

            }

            BuiltInPlaylist.OnDevice -> {
                items = emptyList()
                    if (hasPermission) {
                        onDeviceViewModel.sortBy = sortByOnDevice
                        onDeviceViewModel.sortOrder = sortOrderOnDevice
                    }

            }

            BuiltInPlaylist.WebDav -> {
                Database.songDao().getWebDavSongsAsFlow()
                    .map { list ->
                        list.filter { item ->
                            blacklisted.value?.map { it.path }?.contains(item.song.id) == false
                                    && item.song.isWebDav
                        }
                            // ZoundHub: nasconde i brani AI a livello dati
                            .filter { !zoundHubAiHidden(it.song.zoundHubArtistNames()) }
                    }
                    .flowOn(Dispatchers.Default)
                    .collect { items = it }
                //Timber.d("HomeSongs: WebDav collect songs = ${items.size}")
            }
        }
    }

    /********** OnDevice Logic */
    if (builtInPlaylist == BuiltInPlaylist.OnDevice) {
        // FIX FREEZE v1.3: organizzazione cartelle, sort, blacklist e filtro AI
        // girano su Dispatchers.Default via produceState: la composizione si
        // limita a leggere lo stato prodotto (primo frame lista vuota, poi
        // arriva la lista pronta — reattivo, mai bloccante).
        val devicePrepared by produceState(
            initialValue = OnDevicePrepared(emptyList(), emptyList(), null),
            songsDevice, currentFolderPath, showFolders,
            sortByFolderOnDevice to sortOrderOnDevice, // coppia chiavi sort (max 5 chiavi produceState)
            zoundHubAiHidden
        ) {
            value = withContext(Dispatchers.Default) {
                if (showFolders) {
                    val organized = OnDeviceOrganize.organizeSongsIntoFolders(songsDevice)
                    val folder = OnDeviceOrganize.getFolderByPath(organized, currentFolderPath)
                    val sorted = OnDeviceOrganize.sortSongs(
                        sortOrder,
                        sortByFolderOnDevice,
                        folder?.songs?.map { it.toSongEntity() } ?: emptyList()
                    ).filter { item -> blacklisted.value?.map { it.path }?.contains(item.song.id) == false }
                        // ZoundHub: nasconde i brani AI a livello dati
                        .filter { !zoundHubAiHidden(it.song.zoundHubArtistNames()) }
                    OnDevicePrepared(sorted, folder?.subFolders?.toList() ?: emptyList(), folder)
                } else {
                    val prepared = songsDevice.map { it.toSongEntity() }
                        .filter { item -> blacklisted.value?.map { it.path }?.contains(item.song.id) == false }
                        // ZoundHub: nasconde i brani AI a livello dati
                        .filter { !zoundHubAiHidden(it.song.zoundHubArtistNames()) }
                    OnDevicePrepared(prepared, emptyList(), null)
                }
            }
        }

        if (showFolders) {
            currentFolder = devicePrepared.currentFolder
            songs = devicePrepared.songs
            filteredSongs = songs
            folders = devicePrepared.folders
            filteredFolders = folders
        } else {
            songs = devicePrepared.songs
            filteredSongs = songs
        }
    }

    // Filtering Logic
    var filterCharSequence = filter.toString()
    if (builtInPlaylist == BuiltInPlaylist.OnDevice) {
        if (!filter.isNullOrBlank())
            filteredSongs = songs.filter {
                it.song.title.contains(filterCharSequence, true) ?: false
                        || it.song.artistsText?.contains(filterCharSequence, true) ?: false
                        || it.albumTitle?.contains(filterCharSequence, true) ?: false
            }
        if (!filter.isNullOrBlank())
            filteredFolders = folders.filter { it.name.contains(filterCharSequence, true) }
    } else {
        if (!filter.isNullOrBlank())
            items = items.filter {
                it.song.title.contains(filterCharSequence, true) ?: false
                        || it.song.artistsText?.contains(filterCharSequence, true) ?: false
                        || it.albumTitle?.contains(filterCharSequence, true) ?: false
            }
    }

    var searching by rememberSaveable { mutableStateOf(false) }

    val sortOrderIconRotation by animateFloatAsState(
        targetValue = if (sortOrder == SortOrder.Ascending) 0f else 180f,
        animationSpec = tween(durationMillis = 400, easing = LinearEasing), label = ""
    )

    val lazyListState = rememberLazyListState()
    val showSearchTab = appSettings.showSearchTab
    val maxSongsInQueue = appSettings.maxSongsInQueue

    var listMediaItems = remember { mutableListOf<MediaItem>() }
    var selectItems by remember { mutableStateOf(false) }
    var position by remember { mutableIntStateOf(0) }
    var plistName by remember { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()

    // Export Logic
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportType.CSV.mimeExport)) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult

        coroutineScope.launch (Dispatchers.IO){
            Exporter.exportTo(
                ExportType.CSV,
                context,
                uri,
                if(listMediaItems.isEmpty()) items.map { it.song } else listMediaItems.map { it.asSong },
                "",
                plistName
            )
        }
        /*
        coroutineScope.launch(Dispatchers.IO) {
            context.applicationContext.contentResolver.openOutputStream(uri)?.use { outputStream ->
                csvWriter().open(outputStream) {
                    writeRow("PlaylistBrowseId", "PlaylistName", "MediaId", "Title", "Artists", "Duration", "ThumbnailUrl", "AlbumId", "AlbumTitle", "ArtistIds")
                    if (listMediaItems.isEmpty()) {
                        items.forEach {
                            val artistInfos = Database.songArtistInfo(it.asMediaItem.mediaId)
                            val albumInfo = Database.songAlbumInfo(it.asMediaItem.mediaId)
                            writeRow("", plistName, it.song.id, it.song.title, artistInfos.joinToString(",") { it.name ?: "" }, it.song.durationText, it.song.thumbnailUrl, albumInfo?.id, albumInfo?.name, artistInfos.joinToString(",") { it.id })
                        }
                    } else {
                        listMediaItems.forEach {
                            val artistInfos = Database.songArtistInfo(it.mediaId)
                            val albumInfo = Database.songAlbumInfo(it.mediaId)
                            writeRow("", plistName, it.mediaId, it.mediaMetadata.title, artistInfos.joinToString(",") { it.name ?: "" }, it.asSong.durationText, it.mediaMetadata.artworkUri, albumInfo?.id, albumInfo?.name, artistInfos.joinToString(",") { it.id })
                        }
                    }
                }
            }
        }

         */
    }

    var isExporting by rememberSaveable { mutableStateOf(false) }

    if (isExporting) {
        InputTextDialog(
            onDismiss = { isExporting = false },
            title = stringResource(R.string.enter_the_playlist_name),
            value = when (builtInPlaylist) {
                BuiltInPlaylist.All -> stringResource(R.string.songs)
                BuiltInPlaylist.OnDevice, BuiltInPlaylist.MusicVault -> stringResource(R.string.on_device)
                BuiltInPlaylist.Favorites -> stringResource(R.string.favorites)
                BuiltInPlaylist.Top -> stringResource(R.string.playlist_top)
                BuiltInPlaylist.Disliked -> stringResource(R.string.disliked)
                BuiltInPlaylist.WebDav -> stringResource(R.string.webdav)
            },
            placeholder = stringResource(R.string.enter_the_playlist_name),
            setValue = { text ->
                plistName = text
                try {
                    @SuppressLint("SimpleDateFormat")
                    val dateFormat = SimpleDateFormat("yyyyMMddHHmmss")
                    exportLauncher.launch("RMPlaylist_${text.take(20)}_${dateFormat.format(Date())}")
                } catch (e: ActivityNotFoundException) {
                    SmartMessage("Couldn't find an application to create documents", type = PopupType.Warning, context = context)
                }
            }
        )
    }

    // Dialogs for Like confirmation
    var showRiPlayLikeYoutubeLikeConfirmDialog by remember { mutableStateOf(false) }
    var showYoutubeLikeConfirmDialog by remember { mutableStateOf(false) }
    var totalMinutesToLike by remember { mutableStateOf("") }
    val queueLimit by remember { mutableStateOf(QueueSelection.END_OF_QUEUE_WINDOWED) }
    var songItemsToLike = remember { mutableStateListOf<MediaItem>() }

    // Sort Menu Definition
    val sortMenu: @Composable () -> Unit = {
        when (builtInPlaylist) {
            BuiltInPlaylist.OnDevice -> {
                if (!showFolders)
                    EnumsMenu(
                        title = stringResource(R.string.sorting_order),
                        onDismiss = menuState::hide,
                        selectedValue = sortByOnDevice.menuItem,
                        onValueSelected = {
                            coroutineScope.launch {
                                appSettingsManager.updateSettings(
                                    appSettingsManager.activeSettings.value.copy(
                                        onDeviceSongSortBy = OnDeviceSongSortBy.entries[it.ordinal]
                                    )
                                )
                            }
                        },
                        values = OnDeviceSongSortBy.entries.map { it.menuItem },
                        valueText = { stringResource(it.titleId) }
                    )
                else
                    EnumsMenu(
                        title = stringResource(R.string.sorting_order),
                        onDismiss = menuState::hide,
                        selectedValue = sortByFolderOnDevice.menuItem,
                        onValueSelected = {
                            coroutineScope.launch {
                                appSettingsManager.updateSettings(
                                    appSettingsManager.activeSettings.value.copy(
                                        onDeviceFolderSortBy = OnDeviceFolderSortBy.entries[it.ordinal]
                                    )
                                )
                            }
                        },
                        values = OnDeviceFolderSortBy.entries.map { it.menuItem },
                        valueText = { stringResource(it.titleId) }
                    )
            }
            else -> {
                EnumsMenu(
                    title = stringResource(R.string.sorting_order),
                    onDismiss = menuState::hide,
                    selectedValue = sortBy.menuItem,
                    onValueSelected = {
                        coroutineScope.launch {
                            appSettingsManager.updateSettings(
                                appSettingsManager.activeSettings.value.copy(
                                    songSortBy = SongSortBy.entries[it.ordinal]
                                )
                            )
                        }

                    },
                    values = SongSortBy.entries.map { it.menuItem },
                    valueText = { stringResource(it.titleId) }
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .background(colorPalette().background0)
            .fillMaxHeight()
            .fillMaxWidth(if (NavigationBarPosition.Right.isCurrent()) Dimensions.contentWidthRightBar else 1f)
    ) {
        LazyColumn(state = lazyListState, modifier = Modifier) {

            stickyHeader {
                Column(modifier = Modifier
                    .fillMaxWidth()
                    .background(colorPalette().background0)) {

                    // 1. Modern Header (Clean)
                    TabHeader(R.string.songs) {
                        HeaderInfo(
                            title = if (builtInPlaylist == BuiltInPlaylist.OnDevice) "${filteredSongs.size}" else "${items.size}",
                            iconId = R.drawable.musical_notes
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    // 2. Control Bar (Tabs + Sort)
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
                                currentValue = builtInPlaylist,
                                onValueUpdate = {
                                    coroutineScope.launch {
                                        appSettingsManager.updateSettings(
                                            appSettingsManager.activeSettings.value.copy(
                                                builtInPlaylist = it
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        // Sort Controls (Hidden for Top playlist)
                        if (builtInPlaylist != BuiltInPlaylist.Top) {

                            // Stato per gestire l'espansione del chip
                            var isSortExpanded by remember { mutableStateOf(false) }

                            // Timer automatico per la chiusura
                            val isTvForSort = LocalIsTv.current
                            LaunchedEffect(isSortExpanded) {
                                if (isSortExpanded) {
                                    // Su TV il chip resta aperto più a lungo: col telecomando
                                    // 3 secondi non bastano per raggiungere e premere la voce.
                                    delay(if (isTvForSort) 10000L else 3000L)
                                    isSortExpanded = false // Chiudi il chip
                                }
                            }

                            val activeSortTextId = if (builtInPlaylist == BuiltInPlaylist.OnDevice) {
                                if (showFolders) sortByFolderOnDevice.textId else sortByOnDevice.textId
                            } else sortBy.textId

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .animateContentSize(animationSpec = tween(durationMillis = 300))
                                    .clip(getRoundnessShape())
                                    .background(colorPalette().background1.copy(alpha = 0.8f))
                                    .clickable {
                                        // Ogni click (sia per aprire che per interagire) resetta il timer
                                        if (isSortExpanded) {
                                            menuState.display { sortMenu() }
                                        } else {
                                            isSortExpanded = true
                                        }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                            ) {
                                AnimatedVisibility(
                                    visible = isSortExpanded,
                                    enter = fadeIn(tween(200)) + expandHorizontally(expandFrom = Alignment.Start),
                                    exit = fadeOut(tween(200)) + shrinkHorizontally(shrinkTowards = Alignment.Start)
                                ) {
                                    Text(
                                        text = stringResource(activeSortTextId),
                                        style = typography().xs,
                                        color = colorPalette().textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(end = 4.dp)
                                    )
                                }

                                HeaderIconButton(
                                    icon = R.drawable.arrow_up,
                                    color = colorPalette().text,
                                    onClick = {

                                        // Cliccando la freccia (anche qui) il timer si resetta perché lo stato rimane true
                                        if (isSortExpanded) {
                                            coroutineScope.launch {
                                                appSettingsManager.updateSettings(
                                                    if (builtInPlaylist != BuiltInPlaylist.OnDevice)
                                                        appSettingsManager.activeSettings.value.copy(songSortOrder = !sortOrder)
                                                else
                                                        appSettingsManager.activeSettings.value.copy(songSortOrder = !sortOrderOnDevice)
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
                    }

                    // 3. Action Toolbar
                    Row(
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(vertical = 4.dp)
                            .fillMaxWidth()
                    ) {
                        if (builtInPlaylist == BuiltInPlaylist.Top) {
                            HeaderIconButton(
                                icon = R.drawable.stat, color = colorPalette().text,
                                onClick = {
                                    menuState.display {
                                        PeriodMenu(onDismiss = {
                                            coroutineScope.launch {
                                                appSettingsManager.updateSettings(
                                                    appSettingsManager.activeSettings.value.copy(
                                                        topPlaylistPeriod = it
                                                    )
                                                )
                                            }
                                            menuState.hide()
                                        })
                                    }
                                },
                            )
                        }

                        HeaderIconButton(
                            onClick = { searching = !searching },
                            icon = R.drawable.search_circle,
                            color = colorPalette().text,
                        )

                        HeaderIconButton(
                            onClick = {
                                nowPlayingItem = -1; scrollToNowPlaying = false
                                items.forEachIndexed { index, song ->
                                    if (song.song.asMediaItem.mediaId == binder?.hybridPlayer?.currentMediaItem?.mediaId) nowPlayingItem = index
                                }
                                if (nowPlayingItem > -1) scrollToNowPlaying = true
                            },
                            onLongClick = { SmartMessage(context.resources.getString(R.string.info_find_the_song_that_is_playing), context = context) },
                            icon = R.drawable.locate,
                            //enabled = items.isNotEmpty(),
                            color = colorPalette().text
                        )
                        LaunchedEffect(scrollToNowPlaying) { if (scrollToNowPlaying) lazyListState.scrollToItem(nowPlayingItem, 1); scrollToNowPlaying = false }

                        // Confirmations for Likes
                        if (showRiPlayLikeYoutubeLikeConfirmDialog) {
                            Database.asyncTransaction { totalMinutesToLike = formatAsDuration((if (listMediaItems.isNotEmpty()) listMediaItems.size else items.size) * 1000.toLong()) }
                            ConfirmationDialog(
                                text = "$totalMinutesToLike " + stringResource(R.string.do_you_really_want_to_like_all),
                                onDismiss = { showRiPlayLikeYoutubeLikeConfirmDialog = false },
                                onConfirm = {
                                    showRiPlayLikeYoutubeLikeConfirmDialog = false
                                    if (listMediaItems.isNotEmpty()) {
                                        CoroutineScope(Dispatchers.IO).launch { addToYtLikedSongs(listMediaItems.map { it }) }
                                    } else {
                                        CoroutineScope(Dispatchers.IO).launch { addToYtLikedSongs(items.map { it.asMediaItem }) }
                                    }
                                }
                            )
                        }
                        if (showYoutubeLikeConfirmDialog) {
                            songItemsToLike.clear()
                            if (listMediaItems.isEmpty()) {
                                items.forEachIndexed { _, song ->
                                   songItemsToLike.add(song.asMediaItem)
                                }
                            } else {
                                Database.asyncTransaction {
                                    listMediaItems.forEachIndexed { _, song ->
                                        songItemsToLike.add(song)
                                    }
                                }
                            }
                            totalMinutesToLike = formatAsDuration(((songItemsToLike).size * 1000).toLong())
                            ConfirmationDialog(
                                text = "$totalMinutesToLike " + stringResource(R.string.do_you_really_want_to_like_all),
                                onDismiss = { showYoutubeLikeConfirmDialog = false },
                                onConfirm = {
                                    showYoutubeLikeConfirmDialog = false
                                    CoroutineScope(Dispatchers.IO).launch { addToYtLikedSongs(songItemsToLike) }
                                }
                            )
                        }

                        if (builtInPlaylist == BuiltInPlaylist.All)
                            HeaderIconButton(
                                onClick = { showHiddenSongs = if (showHiddenSongs == 0) -1 else 0 },
                                onLongClick = { SmartMessage(context.resources.getString(R.string.info_show_hide_hidden_songs), context = context) },
                                icon = if (showHiddenSongs == 0) R.drawable.eye_off else R.drawable.eye,
                                color = colorPalette().text
                            )

                        HeaderIconButton(
                            icon = R.drawable.shuffle,
                            enabled = items.isNotEmpty() || songs.isNotEmpty(),
                            color = if (items.isNotEmpty() || songs.isNotEmpty()) colorPalette().text else colorPalette().textDisabled,
                            onClick = {
                                if (builtInPlaylist == BuiltInPlaylist.OnDevice) items = songs

                                val itemsLimited = if (items.size > maxSongsInQueue.number) items.shuffled().take(maxSongsInQueue.number.toInt()) else items
                                binder?.stopRadio()
                                binder?.hybridPlayer?.forcePlayFromBeginning(itemsLimited.shuffled().map(SongEntity::asMediaItem))

                            },
                            onLongClick = { SmartMessage(context.resources.getString(R.string.info_shuffle), context = context) },
                        )

                        if (builtInPlaylist == BuiltInPlaylist.Favorites)
                            HeaderIconButton(
                                icon = R.drawable.random, enabled = true,
                                color = if (autoShuffle) colorPalette().text else colorPalette().textDisabled,
                                onClick = {
                                    coroutineScope.launch {
                                        appSettingsManager.updateSettings(
                                            appSettingsManager.activeSettings.value.copy(
                                                autoShuffle = !autoShuffle
                                            )
                                        )
                                    }
                                },
                                onLongClick = { SmartMessage("Random sorting", context = context) },
                            )

                        if (builtInPlaylist != BuiltInPlaylist.Favorites)
                            HeaderIconButton(
                                icon = R.drawable.resource_import, color = colorPalette().text,
                                onClick = {
                                    try { importLauncher.launch(arrayOf("text/*")) }
                                    catch (e: ActivityNotFoundException) { SmartMessage(context.resources.getString(R.string.info_not_find_app_open_doc), type = PopupType.Warning, context = context) }
                                },
                                onLongClick = { SmartMessage(context.resources.getString(R.string.import_favorites), context = context) },
                            )

                        if (BuiltInPlaylist.OnDevice == builtInPlaylist) {
                            HeaderIconButton(
                                icon = if (showFolders) R.drawable.list_view else R.drawable.grid_view,
                                color = colorPalette().text,
                                onClick = {
                                    coroutineScope.launch {
                                        appSettingsManager.updateSettings(
                                            appSettingsManager.activeSettings.value.copy(
                                                showFoldersOnDevice = !showFolders
                                            )
                                        )
                                    }
                                },
                                onLongClick = { SmartMessage(context.resources.getString(R.string.viewType), context = context) },
                            )
                        }

                        HeaderIconButton(
                            icon = R.drawable.ellipsis_horizontal, color = colorPalette().text,
                            onClick = {
                                menuState.display {
                                    PlaylistsItemMenu(
                                        navController = navController, modifier = Modifier.fillMaxHeight(0.4f),
                                        onDismiss = menuState::hide,
                                        onSelectUnselect = {
                                            selectItems = !selectItems; if (!selectItems) listMediaItems.clear()
                                        },
                                        onPlayNext = {
                                            if (builtInPlaylist == BuiltInPlaylist.OnDevice) items = visibleItems
                                            if (listMediaItems.isEmpty()) {
                                                    binder?.hybridPlayer?.addNext(items.map(SongEntity::asMediaItem), context, selectedQueue ?: defaultQueue())

                                            } else {
                                                binder?.hybridPlayer?.addNext(listMediaItems, context, selectedQueue ?: defaultQueue())
                                                listMediaItems.clear(); selectItems = false
                                            }
                                        },
                                        onEnqueue = {
                                            if (builtInPlaylist == BuiltInPlaylist.OnDevice) items = visibleItems
                                            if (listMediaItems.isEmpty()) {
                                                    binder?.hybridPlayer?.enqueue(items.map(SongEntity::asMediaItem), context)
                                            } else {
                                                binder?.hybridPlayer?.enqueue(listMediaItems, context)
                                                listMediaItems.clear(); selectItems = false
                                            }
                                        },
                                        onAddToPreferites = {
                                            if (!isYtSyncEnabled()) {
                                                if (listMediaItems.isNotEmpty()) {
                                                    Database.asyncTransaction {
                                                        listMediaItems.filter { getLikedAt(it.mediaId) in listOf(-1L, null) }.map { Database.like(it.mediaId, System.currentTimeMillis()) }
                                                    }
                                                } else {
                                                    Database.asyncTransaction {
                                                        items.filter { getLikedAt(it.asMediaItem.mediaId) in listOf(-1L, null) }.map { Database.like(it.asMediaItem.mediaId, System.currentTimeMillis()) }
                                                    }
                                                }
                                            } else {
                                                showYoutubeLikeConfirmDialog = true
                                            }
                                        },
                                        showonAddToPreferitesYoutube = isYtSyncEnabled(),
                                        onAddToPreferitesYoutube = {
                                            if (!isNetworkConnected) { SmartMessage(appContext().resources.getString(R.string.no_connection), context = appContext(), type = PopupType.Error) }
                                            else { showRiPlayLikeYoutubeLikeConfirmDialog = true }
                                        },
                                        onAddToPlaylist = { playlistPreview ->
                                            if (builtInPlaylist == BuiltInPlaylist.OnDevice) items = visibleItems
                                            position = playlistPreview.songCount.minus(1) ?: 0
                                            if (position > 0) position++ else position = 0
                                            val filteredItems = items.filterNot { it.asMediaItem.mediaId.startsWith(LOCAL_KEY_PREFIX) || it.song.thumbnailUrl == "" }
                                            if ((filteredItems.size + playlistPreview.songCount) > 5000 && playlistPreview.playlist.isYoutubePlaylist && isYtSyncEnabled()) {
                                                SmartMessage(context.resources.getString(R.string.yt_playlist_limited), context = context, type = PopupType.Error)
                                            } else if (!isYtSyncEnabled() || !playlistPreview.playlist.isYoutubePlaylist) {
                                                items.forEachIndexed { index, song ->
                                                    runCatching {
                                                        CoroutineScope(Dispatchers.IO).launch {
                                                            Database.insert(song.song.asMediaItem)
                                                            Database.insert(SongPlaylistMap(songId = song.song.asMediaItem.mediaId, playlistId = playlistPreview.playlist.id, position = position + index).default())
                                                        }
                                                    }.onFailure { Timber.e("Failed addToPlaylist in HomeSongsModern ${it.stackTraceToString()}") }
                                                }
                                                CoroutineScope(Dispatchers.Main).launch { SmartMessage(context.resources.getString(R.string.done), type = PopupType.Success, context = context) }
                                            } else {
                                                CoroutineScope(Dispatchers.IO).launch {
                                                    addToYtPlaylist(playlistPreview.playlist.id, position, playlistPreview.playlist.browseId ?: "", filteredItems.map { it.asMediaItem })
                                                }
                                            }
                                        },
                                        onExport = { isExporting = true },
                                        disableScrollingText = disableScrollingText,
                                    )
                                }
                            },
                        )
                    }

                    // 4. Search Bar
                    AnimatedVisibility(visible = searching) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom,
                            modifier = Modifier
                                .padding(all = 10.dp)
                                .fillMaxWidth()
                        ) {
                            val focusRequester = remember { FocusRequester() }
                            val focusManager = LocalFocusManager.current
                            val keyboardController = LocalSoftwareKeyboardController.current

                            LaunchedEffect(searching) { focusRequester.requestFocus() }

                            BasicTextField(
                                value = filter ?: "", onValueChange = { filter = it },
                                textStyle = typography().xs.semiBold, singleLine = true, maxLines = 1,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = {
                                    if (filter.isNullOrBlank()) filter = ""; focusManager.clearFocus()
                                }),
                                cursorBrush = SolidColor(colorPalette().text),
                                decorationBox = { innerTextField ->
                                    Box(contentAlignment = Alignment.CenterStart, modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 10.dp)) {
                                        IconButton(onClick = {}, icon = R.drawable.search, color = colorPalette().favoritesIcon, modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .size(16.dp))
                                    }
                                    Box(contentAlignment = Alignment.CenterStart, modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 30.dp)) {
                                        androidx.compose.animation.AnimatedVisibility(visible = filter?.isEmpty() ?: true, enter = fadeIn(tween(100)), exit = fadeOut(tween(100))) {
                                            BasicText(text = stringResource(R.string.search), maxLines = 1, overflow = TextOverflow.Ellipsis, style = typography().xs.semiBold.secondary.copy(color = colorPalette().textDisabled))
                                        }
                                        innerTextField()
                                    }
                                },
                                modifier = Modifier
                                    .height(30.dp)
                                    .fillMaxWidth()
                                    .background(
                                        colorPalette().background4,
                                        shape = thumbnailRoundness.shape()
                                    )
                                    .focusRequester(focusRequester)
                                    .onFocusChanged {
                                        if (!it.hasFocus) {
                                            keyboardController?.hide()
                                            if (filter?.isBlank() == true) {
                                                filter = null; searching = false
                                            }
                                        }
                                    }
                            )
                        }
                    }
                }
            }

            // Ondevice Content Logic
            if (builtInPlaylist == BuiltInPlaylist.OnDevice) {
                if (!hasPermission) {
                    item(key = "OnDeviceSongsPermission") {
                        LaunchedEffect(Unit, relaunchPermission) {
                            if (showOnDevicePlaylist) {
                                launcher.launch(permission)
                            }
                        }
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                            BasicText(text = stringResource(R.string.media_permission_required_please_grant), modifier = Modifier.fillMaxWidth(0.75f), style = typography().xs.semiBold)
                            Spacer(modifier = Modifier.height(20.dp))
                            SecondaryTextButton(text = stringResource(R.string.open_permission_settings), onClick = {
                                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply { setData(Uri.fromParts("package", context.packageName, null)) })
                            })
                        }
                    }
                } else {
                    if (showFolders && currentFolder != null) {
                        stickyHeader {
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(modifier = Modifier
                                .padding(horizontal = 24.dp)
                                .background(colorPalette().background0)) {
                                Box(modifier = Modifier.border(BorderStroke(1.dp, colorPalette().textSecondary), thumbnailShape())) {
                                    FolderItem(folder = currentFolder, thumbnailSizeDp = thumbnailSizeDp, modifier = Modifier, disableScrollingText = disableScrollingText)
                                }
                            }
                        }
                        if (currentFolderPath != "/") {
                            // TODO REMOVE IN THE FUTURE OR REPLACE WITH PREDICTIVE
                            /*
                            item {
                                BackHandler(
                                    onBack = { currentFolderPath = currentFolderPath.removeSuffix("/").substringBeforeLast("/") + "/" })
                            }
                             */
                            itemsIndexed(items = listOf(backButtonFolder)) { _, folderItem ->
                                FolderItem(
                                    folder = folderItem, thumbnailSizeDp = thumbnailSizeDp,
                                    modifier = Modifier
                                        .tvFocusRing(focusedScale = 1f)
                                        .combinedClickable(onClick = {
                                            currentFolderPath =
                                                currentFolderPath.removeSuffix("/")
                                                    .substringBeforeLast("/") + "/"
                                        })
                                        .animateItem(
                                            fadeInSpec = tween(200),
                                            fadeOutSpec = tween(200),
                                            placementSpec = spring(
                                                stiffness = Spring.StiffnessMediumLow,
                                                dampingRatio = Spring.DampingRatioMediumBouncy
                                            )
                                        ),
                                    disableScrollingText = disableScrollingText
                                )
                            }
                        }
                        itemsIndexed(items = filteredFolders.distinctBy { it.fullPath }, key = { _, folder -> folder.fullPath }, contentType = { _, folder -> folder }) { _, folder ->
                            FolderItem(
                                folder = folder, thumbnailSizeDp = thumbnailSizeDp,
                                modifier = Modifier
                                    .tvFocusRing(focusedScale = 1f)
                                    .combinedClickable(
                                        onLongClick = {
                                            menuState.display {
                                                FolderItemMenu(
                                                    folder = folder,
                                                    onDismiss = menuState::hide,
                                                    onEnqueue = {
                                                        binder?.hybridPlayer?.enqueue(
                                                            folder.getAllSongs()
                                                                .map { it.asMediaItem }, context
                                                        )
                                                    },
                                                    onBlacklist = { insertOrUpdateBlacklist(folder) },
                                                    thumbnailSizeDp = thumbnailSizeDp,
                                                    disableScrollingText = disableScrollingText
                                                )
                                            }
                                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onClick = { currentFolderPath += folder.name + "/" }
                                    )
                                    .animateItem(
                                        fadeInSpec = tween(200),
                                        fadeOutSpec = tween(200),
                                        placementSpec = spring(
                                            stiffness = Spring.StiffnessMediumLow,
                                            dampingRatio = Spring.DampingRatioMediumBouncy
                                        )
                                    ),
                                disableScrollingText = disableScrollingText
                            )
                        }
                    } else if (!showFolders && filteredSongs.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        painter = painterResource(R.drawable.musical_notes),
                                        contentDescription = null,
                                        modifier = Modifier.size(64.dp),
                                        tint = colorPalette().textDisabled
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = stringResource(R.string.no_songs), // Assicurati di avere questa stringa o usa un placeholder
                                        style = typography().m,
                                        color = colorPalette().textSecondary
                                    )
                                }
                            }
                        }
                    }

                    itemsIndexed(items = filteredSongs.distinctBy { it.song.id }, key = { _, song -> song.song.id }) { index, song ->
                        SwipeablePlaylistItem(mediaItem = song.asMediaItem, onPlayNext = { binder?.hybridPlayer?.addNext(song.asMediaItem, queue = selectedQueue ?: defaultQueue()) }) {
                            SongItem(
                                song = song.song, thumbnailSizeDp = thumbnailSizeDp, thumbnailSizePx = thumbnailSizePx,
                                onThumbnailContent = {
                                    if (sortBy == SongSortBy.PlayTime || builtInPlaylist == BuiltInPlaylist.Top) {
                                        var text = song.song.formattedTotalPlayTime
                                        var typography = typography().xxs
                                        var alignment = Alignment.BottomCenter
                                        if (builtInPlaylist == BuiltInPlaylist.Top) { text = (index + 1).toString(); typography = typography().m; alignment = Alignment.Center }
                                        BasicText(text = text, style = typography.semiBold.center.color(colorPalette().onOverlay), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                            .align(alignment)
                                            .background(
                                                brush = Brush.verticalGradient(
                                                    colors = listOf(
                                                        Color.Transparent,
                                                        colorPalette().overlay
                                                    )
                                                ), shape = thumbnailShape()
                                            ))
                                    }
                                    NowPlayingSongIndicator(song.asMediaItem.mediaId, binder?.hybridPlayer)
                                },
                                trailingContent = {
                                    val checkedState = rememberSaveable { mutableStateOf(false) }
                                    if (selectItems)
                                        Checkbox(checked = checkedState.value, onCheckedChange = { checkedState.value = it; if (it) listMediaItems.add(song.asMediaItem) else listMediaItems.remove(song.asMediaItem) }, colors = CheckboxDefaults.colors(checkedColor = colorPalette().accent, uncheckedColor = colorPalette().text), modifier = Modifier.scale(0.7f))
                                    else checkedState.value = false
                                },
                                modifier = Modifier
                                    .tvFocusRing(focusedScale = 1f)
                                    .combinedClickable(
                                        onLongClick = {
                                            menuState.display {
                                                InHistoryMediaItemMenu(
                                                    navController = navController,
                                                    onDismiss = { menuState.hide() },
                                                    song = song.song,
                                                    onInfo = { navController.navigate("${NavRoutes.videoOrSongInfo.name}/${song.song.id}") },
                                                    onSelectUnselect = {
                                                        selectItems =
                                                            !selectItems; if (!selectItems) listMediaItems.clear()
                                                    },
                                                    disableScrollingText = disableScrollingText,
                                                    onBlacklist = { insertOrUpdateBlacklist(song.song) })
                                            }
                                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onClick = {
                                            if (!selectItems) {
                                                searching = false; filter =
                                                    null; binder?.stopRadio()
                                                binder?.hybridPlayer?.forcePlayAtIndex(
                                                    filteredSongs.map(
                                                        SongEntity::asMediaItem
                                                    ), index
                                                )
                                            }
                                        }
                                    )
                                    .animateItem(
                                        fadeInSpec = tween(200),
                                        fadeOutSpec = tween(200),
                                        placementSpec = spring(
                                            stiffness = Spring.StiffnessMediumLow,
                                            dampingRatio = Spring.DampingRatioMediumBouncy
                                        )
                                    ),
                            )
                        }
                    }
                }
            } else {
                if (items.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    painter = painterResource(R.drawable.musical_notes),
                                    contentDescription = null,
                                    modifier = Modifier.size(64.dp),
                                    tint = colorPalette().textDisabled
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = stringResource(R.string.no_songs), // Assicurati di avere questa stringa o usa un placeholder
                                    style = typography().m,
                                    color = colorPalette().textSecondary
                                )
                            }
                        }
                    }
                }
                itemsIndexed(items = if (parentalControlEnabled) items.filter { !it.song.title.startsWith(EXPLICIT_PREFIX) }.distinctBy { it.song.id } else items.distinctBy { it.song.id }, key = { _, song -> song.song.id }) { index, song ->
                    var isHiding by remember { mutableStateOf(false) }
                    var isDeleting by remember { mutableStateOf(false) }
                    var deleteAlsoPlayTimes by remember { mutableStateOf(false) }

                    if (isHiding) {
                        ConfirmationDialog(
                            text = stringResource(R.string.update_song), onDismiss = { isHiding = false },
                            checkBoxText = stringResource(R.string.also_delete_playback_data), onCheckBox = { deleteAlsoPlayTimes = it },
                            onConfirm = {
                                song.song.id.let { try { binder?.cache?.removeResource(it) } catch (e: Exception) { Timber.e("HomeSongsModern cache resource removeResource ${e.stackTraceToString()}") } }
                                if (deleteAlsoPlayTimes) Database.asyncTransaction { resetTotalPlayTimeMs(song.song.id) }
                                menuState.hide()
                            }
                        )
                    }
                    if (isDeleting) {
                        ConfirmationDialog(text = stringResource(R.string.delete_song), onDismiss = { isDeleting = false }, onConfirm = {
                            Database.asyncTransaction { binder?.cache?.removeResource(song.song.id); Database.delete(song.song); Database.deleteSongFromPlaylists(song.song.id) }
                            menuState.hide(); SmartMessage(context.resources.getString(R.string.deleted), context = context)
                        })
                    }

                    SwipeablePlaylistItem(mediaItem = song.song.asMediaItem, onPlayNext = { binder?.hybridPlayer?.addNext(song.song.asMediaItem, queue = selectedQueue ?: defaultQueue()) }) {
                        val checkedState = rememberSaveable { mutableStateOf(false) }
                        SongItem(
                            song = song.song, thumbnailSizePx = thumbnailSizePx, thumbnailSizeDp = thumbnailSizeDp,
                            onThumbnailContent = {
                                if (sortBy == SongSortBy.PlayTime) {
                                    BasicText(text = song.song.formattedTotalPlayTime, style = typography().xxs.semiBold.center.color(colorPalette().onOverlay), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    colorPalette().overlay
                                                )
                                            ), shape = thumbnailShape()
                                        )
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .align(Alignment.BottomCenter))
                                }
                                if (sortBy == SongSortBy.RelativePlayTime) {
                                    BasicText(text = "${song.relativePlayTime().toLong()}", style = typography().xxs.semiBold.center.color(colorPalette().onOverlay), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    colorPalette().overlay
                                                )
                                            ), shape = thumbnailShape()
                                        )
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .align(Alignment.BottomCenter))
                                }
                                if (nowPlayingItem > -1) NowPlayingSongIndicator(song.song.asMediaItem.mediaId, binder?.hybridPlayer)
                                if (builtInPlaylist == BuiltInPlaylist.Top) BasicText(text = (index + 1).toString(), style = typography().m.semiBold.center.color(colorPalette().onOverlay), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                colorPalette().overlay
                                            )
                                        ), shape = thumbnailShape()
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .align(Alignment.Center))
                            },
                            trailingContent = {
                                if (selectItems)
                                    Checkbox(checked = checkedState.value, onCheckedChange = { checkedState.value = it; if (it) listMediaItems.add(song.song.asMediaItem) else listMediaItems.remove(song.song.asMediaItem) }, colors = CheckboxDefaults.colors(checkedColor = colorPalette().accent, uncheckedColor = colorPalette().text), modifier = Modifier.scale(0.7f))
                                else checkedState.value = false
                            },
                            modifier = Modifier
                                .tvFocusRing(focusedScale = 1f)
                                .combinedClickable(
                                    onLongClick = {
                                        menuState.display {
                                            InHistoryMediaItemMenu(
                                                navController = navController,
                                                song = song.song,
                                                onDismiss = { menuState.hide() },
                                                onInfo = { navController.navigate("${NavRoutes.videoOrSongInfo.name}/${song.song.id}") },
                                                onHideFromDatabase = { isHiding = true },
                                                onDeleteFromDatabase = { isDeleting = true },
                                                disableScrollingText = disableScrollingText,
                                                onBlacklist = { insertOrUpdateBlacklist(song.song) })
                                        }
                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onClick = {
                                            searching = false; filter = null
                                            val maxSongs = maxSongsInQueue.number.toInt()
                                            val itemsRange: IntRange
                                            val playIndex: Int
                                            if (items.size < maxSongsInQueue.number) {
                                                itemsRange = items.indices; playIndex = index
                                            } else {
                                                when (queueLimit) {
                                                    QueueSelection.START_OF_QUEUE -> {
                                                        itemsRange = index..<min(
                                                            index + maxSongs,
                                                            items.size
                                                        ); playIndex = 0
                                                    }

                                                        QueueSelection.CENTERED -> {
                                                            val minIndex =
                                                                max(0, index - maxSongs / 2);
                                                            val maxIndex = min(
                                                                index + maxSongs / 2,
                                                                items.size
                                                            ); itemsRange =
                                                                minIndex..<maxIndex; playIndex =
                                                                index - minIndex
                                                        }

                                                        QueueSelection.END_OF_QUEUE -> {
                                                            val minIndex =
                                                                max(0, index - maxSongs + 1);
                                                            val maxIndex =
                                                                min(index, items.size); itemsRange =
                                                                minIndex..maxIndex; playIndex =
                                                                index - minIndex
                                                        }

                                                        QueueSelection.END_OF_QUEUE_WINDOWED -> {
                                                            val minIndex =
                                                                max(0, index - maxSongs + 1);
                                                            val maxIndex = min(
                                                                minIndex + maxSongs,
                                                                items.size
                                                            ); itemsRange =
                                                                minIndex..<maxIndex; playIndex =
                                                                index - minIndex
                                                        }
                                                    }
                                                }
                                                val itemsLimited = items.slice(itemsRange)
                                                    .map(SongEntity::asMediaItem)
                                                val index = itemsLimited.indexOf(song.asMediaItem)
                                                binder?.stopRadio()
                                                binder?.hybridPlayer?.forcePlayAtIndex(
                                                    itemsLimited,
                                                    index
                                                )

                                            }
                                        )
                                        .animateItem(
                                            fadeInSpec = tween(200),
                                            fadeOutSpec = tween(200),
                                            placementSpec = spring(
                                                stiffness = Spring.StiffnessMediumLow,
                                                dampingRatio = Spring.DampingRatioMediumBouncy
                                            )
                                        ),
                                )
                            }

                }
            }

            item(key = "bottom") { Spacer(modifier = Modifier.height(Dimensions.bottomSpacer)) }
        }

        VerticalScrollbar(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .fillMaxHeight(),
            adapter = rememberScrollbarAdapter(scrollState = lazyListState),
            style = it.fast4x.riplay.utils.defaultScrollbarStyle(), enablePressToScroll = true
        )

        FloatingActionsContainerWithScrollToTop(lazyListState = lazyListState)

        val showFloatingIcon = appSettings.showFloatingIcon
        if (UiType.ViMusic.isCurrent() && showFloatingIcon)
            MultiFloatingActionsContainer(iconId = R.drawable.search, onClick = onSearchClick, onClickSettings = onSettingsClick, onClickSearch = onSearchClick)
    }
}
