package it.fast4x.riplay.ui.screens.home

import androidx.compose.ui.text.style.TextAlign

import it.fast4x.riplay.ui.components.atelier.AtelierType


import it.fast4x.riplay.ui.components.tv.tvFocusRing
import it.fast4x.riplay.data.menuItem
import it.fast4x.riplay.data.textId
import it.fast4x.riplay.data.insertMediaItem
import it.fast4x.riplay.extensions.appsettings.models.isPluginEnabled
import it.fast4x.riplay.plugins.PluginProtocol
import it.fast4x.riplay.plugins.isMusicVaultFeatureAvailable
import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import it.fast4x.riplay.enums.NavigationBarPosition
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
import it.fast4x.riplay.utils.OnDeviceOrganize
import it.fast4x.riplay.utils.SongOrigin
import it.fast4x.riplay.utils.origin
import it.fast4x.riplay.utils.thumbnailShape
import it.fast4x.riplay.ui.components.LocalGlobalSheetState
import it.fast4x.riplay.ui.components.SwipeablePlaylistItem
import it.fast4x.riplay.ui.components.themed.ConfirmationDialog
import it.fast4x.riplay.ui.components.themed.FloatingActionsContainerWithScrollToTop
import it.fast4x.riplay.ui.components.themed.FolderItemMenu
import it.fast4x.riplay.ui.components.themed.HeaderAction
import it.fast4x.riplay.ui.components.themed.HeaderActionsBar
import it.fast4x.riplay.ui.components.themed.HeaderIconButton
import it.fast4x.riplay.ui.components.themed.HeaderInfo
import it.fast4x.riplay.ui.components.themed.IconButton
import it.fast4x.riplay.ui.components.themed.InHistoryMediaItemMenu
import it.fast4x.riplay.ui.components.themed.InputTextDialog
import it.fast4x.riplay.ui.components.themed.MultiFloatingActionsContainer
import it.fast4x.riplay.ui.components.themed.NowPlayingSongIndicator
import it.fast4x.riplay.ui.components.themed.PlaylistsItemMenu
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.items.FolderItem
import it.fast4x.riplay.ui.items.SongItem
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.favoritesIcon
import it.fast4x.riplay.ui.styling.onOverlay
import it.fast4x.riplay.ui.styling.overlay
import it.fast4x.riplay.ui.styling.px
import it.fast4x.riplay.utils.addNext
import it.fast4x.riplay.utils.asMediaItem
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.max
import kotlin.math.min
import it.fast4x.riplay.ui.screens.settings.isYtSyncEnabled
import it.fast4x.riplay.utils.addToYtLikedSongs
import it.fast4x.riplay.utils.addToYtPlaylist
import it.fast4x.riplay.utils.asSong
import it.fast4x.riplay.utils.formatAsDuration
import it.fast4x.riplay.ui.components.tab.TabHeader
import it.fast4x.riplay.ui.components.themed.EnumsMenu
import it.fast4x.riplay.ui.components.themed.ChoiceMenu
import it.fast4x.riplay.ui.components.themed.ChoiceOption
import it.fast4x.riplay.ui.components.themed.ControlBar
import it.fast4x.riplay.ui.components.themed.ControlChip
import it.fast4x.riplay.ui.components.themed.rememberZoundHubAiHiddenPredicate
import it.fast4x.riplay.ui.components.themed.zoundHubArtistNames
import it.fast4x.riplay.utils.insertOrUpdateBlacklist
import it.fast4x.riplay.utils.isBlacklistedSong
import kotlinx.serialization.ExperimentalSerializationApi

/**
 * Ordinamento UNIFICATO dei brani della lista "Songs" di HomeSongs.
 *
 * Le sorgenti (online, MusicVault, on-device, WebDav) hanno nature diverse:
 *  - Title/Artist/Album/Duration/PlayTime/DateLiked sono campi uniformi su [Song];
 *  - DateAdded/DatePlayed non hanno un campo comune: usiamo [rowIdRank]
 *    (id -> posizione di inserimento nel DB) come chiave uniforme, valida per
 *    tutte le sorgenti perché anche i brani on-device sono righe di `Song`.
 *
 * La lista combinata viene riordinata in memoria; la funzione è pensata per
 * essere eseguita su Dispatchers.Default (mai sul main thread).
 */
private fun unifiedSortSongs(
    dbSongs: List<SongEntity>,
    onDeviceSongs: List<SongEntity>,
    sortBy: SongSortBy,
    sortOrder: SortOrder,
    rowIdRank: Map<String, Int>
): List<SongEntity> {
    if (onDeviceSongs.isEmpty() && dbSongs.isEmpty()) return emptyList()
    val all = if (onDeviceSongs.isEmpty()) dbSongs else dbSongs + onDeviceSongs

    val comparator: Comparator<SongEntity> = when (sortBy) {
        SongSortBy.Title -> compareBy { it.song.title.lowercase() }
        SongSortBy.Artist -> compareBy { (it.song.artistsText ?: "").lowercase() }
        SongSortBy.AlbumName -> compareBy { (it.albumTitle ?: "").lowercase() }
        SongSortBy.Duration -> compareBy { durationTextToMillis(it.song.durationText ?: "") }
        SongSortBy.PlayTime -> compareBy { it.song.totalPlayTimeMs }
        SongSortBy.RelativePlayTime -> compareBy { it.song.relativePlayTime() }
        SongSortBy.DateLiked -> compareBy { it.song.likedAt ?: 0L }
        // DatePlayed/DateAdded: rank per ROWID (sorgenti eterogenee non hanno un
        // timestamp comune; l'ordine di inserimento nel DB è il proxy più stabile).
        SongSortBy.DatePlayed, SongSortBy.DateAdded ->
            compareBy { rowIdRank[it.song.id] ?: Int.MAX_VALUE }
    }

    return if (sortOrder == SortOrder.Ascending) all.sortedWith(comparator)
    else all.sortedWith(comparator.reversed())
}

/**
 * Opzioni del filtro "per origine" mostrate accanto all'ordinamento in HomeSongs.
 * [All] = nessun filtro (default); le altre corrispondono a [SongOrigin].
 */
private enum class SongsOriginFilter(val titleRes: Int, val iconRes: Int) {
    All(R.string.all, R.drawable.musical_notes),
    Online(R.string.online, R.drawable.internet),
    MusicVault(R.string.settings_music_vault_title, R.drawable.ic_musicvault_completed),
    OnDevice(R.string.on_device, R.drawable.devices),
    WebDav(R.string.webdav, R.drawable.cloud),
    // Filtri "curati" (come le vecchie tab): vanno in coda per non cambiare gli ordinali persistiti.
    Favorites(R.string.favorites, R.drawable.heart),
    Disliked(R.string.disliked, R.drawable.alert),
    Top(R.string.playlist_top, R.drawable.trophy)
}

/** `true` se un brano con questa origine supera il filtro [filter]. */
private fun SongOrigin.allows(filter: SongsOriginFilter): Boolean = when (filter) {
    SongsOriginFilter.All -> true
    SongsOriginFilter.Online -> this == SongOrigin.Online
    SongsOriginFilter.MusicVault -> this == SongOrigin.MusicVault
    SongsOriginFilter.OnDevice -> this == SongOrigin.OnDevice
    SongsOriginFilter.WebDav -> this == SongOrigin.WebDav
    // Filtri curati: non basati sull'origine (gestiti separatamente sul SongEntity).
    SongsOriginFilter.Favorites, SongsOriginFilter.Disliked, SongsOriginFilter.Top -> true
}

/** `true` se il brano corrisponde alla ricerca testuale [q] (titolo/artisti/album). */
private fun SongEntity.matchesSearchQuery(q: String): Boolean =
    song.title.contains(q, true) ||
            song.artistsText?.contains(q, true) == true ||
            albumTitle?.contains(q, true) == true

/** `true` se la cartella (o una sua sottocartella) contiene un brano che matcha [q]. */
private fun Folder.containsMatchingSong(q: String, songsById: Map<String, SongEntity>): Boolean =
    songs.any { songsById[it.id]?.matchesSearchQuery(q) == true } ||
            subFolders.any { it.containsMatchingSong(q, songsById) }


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

    val onDeviceViewModel: OnDeviceViewModel = viewModel()

    // Ricarica la libreria on-device quando cambia la cartella configurata o quando
    // la lista unificata include i brani locali (on-device abilitato):
    // così il filtro per cartella di OnDeviceViewModel si applica subito su Home.
    val onDeviceFolderPath = appSettings.folderPath
    LaunchedEffect(onDeviceFolderPath, appSettings.showOnDevicePlaylist, hasPermission) {
        if (appSettings.showOnDevicePlaylist && hasPermission) {
            onDeviceViewModel.loadAudioFiles()
        }
    }

    // Richiede il permesso di lettura audio quando i brani on-device sono abilitati.
    LaunchedEffect(appSettings.showOnDevicePlaylist, hasPermission) {
        if (appSettings.showOnDevicePlaylist && !hasPermission) {
            launcher.launch(permission)
        }
    }

    // Filtro "nascondi contenuti AI" (ZoundHub): attivo solo con catalogo pronto.
    val zoundHubAiHidden = rememberZoundHubAiHiddenPredicate()

    // Chiave di ricerca normalizzata: String? -> String ("" se null)
    val q = filter.orEmpty()

    // visibleItems gestisce solo la ricerca testuale: il filtro AI/blacklist è già
    // stato applicato a monte sul dato caricato; parental control è applicato al render.
    val visibleItems = remember(items, q) {
        if (q.isBlank()) items
        else items.filter { it.matchesSearchQuery(q) }
    }

    // Filtro per origine applicato sopra la ricerca: "Tutto" non filtra nulla.
    // Scelta persistita in AppSettings (come il tipo delle altre schermate).
    val originFilter = SongsOriginFilter.entries.getOrElse(appSettings.songsOriginFilter) { SongsOriginFilter.All }
    val originFilteredItems = remember(visibleItems, originFilter, maxTopPlaylistItems) {
        when (originFilter) {
            SongsOriginFilter.All -> visibleItems
            SongsOriginFilter.Online, SongsOriginFilter.MusicVault,
            SongsOriginFilter.OnDevice, SongsOriginFilter.WebDav ->
                visibleItems.filter { it.origin.allows(originFilter) }
            SongsOriginFilter.Favorites -> visibleItems.filter { it.song.isLiked }
            SongsOriginFilter.Disliked -> visibleItems.filter { it.song.isDisliked }
            SongsOriginFilter.Top -> visibleItems
                .sortedByDescending { it.song.totalPlayTimeMs }
                .take(maxTopPlaylistItems.number.toInt())
        }
    }

    // Visualizzazione per cartella dei brani on-device: resta attiva solo quando
    // il filtro unico per tipo/origine seleziona "On device" ed è abilitata
    // l'opzione "Mostra cartelle" (toggle nella barra azioni).
    val showFoldersOnDevice = appSettings.showFoldersOnDevice
    val defaultFolder = appSettings.defaultFolder
    var currentFolderPath by rememberSaveable { mutableStateOf(defaultFolder) }
    val showOnDeviceFolders =
        originFilter == SongsOriginFilter.OnDevice && showFoldersOnDevice

    val onDeviceItems = remember(items) { items.filter { it.origin == SongOrigin.OnDevice } }
    val onDeviceItemsById = remember(onDeviceItems) { onDeviceItems.associateBy { it.song.id } }
    val onDeviceRootFolder by produceState(
        initialValue = Folder("/", fullPath = "/"),
        onDeviceItems, showOnDeviceFolders
    ) {
        value = withContext(Dispatchers.Default) {
            if (showOnDeviceFolders) {
                OnDeviceOrganize.organizeSongsIntoFolders(onDeviceItems.map { it.song })
            } else Folder("/", fullPath = "/")
        }
    }
    val resolvedFolderPath = remember(onDeviceRootFolder, currentFolderPath) {
        if (OnDeviceOrganize.getFolderByPath(onDeviceRootFolder, currentFolderPath) != null) currentFolderPath
        else "/"
    }
    val currentFolder = remember(onDeviceRootFolder, resolvedFolderPath) {
        OnDeviceOrganize.getFolderByPath(onDeviceRootFolder, resolvedFolderPath)
    }
    val currentFolderSongs = remember(currentFolder, onDeviceItemsById, q) {
        currentFolder?.songs
            ?.mapNotNull { onDeviceItemsById[it.id] }
            ?.let { songs -> if (q.isBlank()) songs else songs.filter { it.matchesSearchQuery(q) } }
            .orEmpty()
    }
    val currentSubFolders = remember(currentFolder, q, onDeviceItemsById) {
        val subFolders = currentFolder?.subFolders.orEmpty()
        val filtered = if (q.isBlank()) subFolders
        else subFolders.filter { it.name.contains(q, true) || it.containsMatchingSong(q, onDeviceItemsById) }
        filtered.sortedBy { it.name.lowercase() }
    }
    val headerCount = if (showOnDeviceFolders) currentFolderSongs.size else originFilteredItems.size
    val playableItems = if (showOnDeviceFolders) currentFolderSongs else visibleItems
    val activeItems = if (showOnDeviceFolders) currentFolderSongs else items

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
    // Flag abilitazione sorgente on-device (i brani locali entrano nella lista unificata).
    val showOnDevicePlaylist = appSettings.showOnDevicePlaylist
    val isNetworkConnected = rememberIsNetworkConnected()

    val hapticFeedback = LocalHapticFeedback.current
    val disableScrollingText = appearanceSettings.disableScrollingText

    val blacklisted = remember {
        Database.blacklisted(listOf(BlacklistType.Song.name, BlacklistType.Video.name, BlacklistType.Folder.name))
    }.collectAsState(initial = null, context = Dispatchers.IO)

    // === Caricamento lista UNIFICATA: online + MusicVault + OnDevice + WebDav ===
    // Un unico flusso combina i brani del DB (online/MusicVault/WebDav) con quelli
    // on-device, applica i filtri trasversali (blacklist + ZoundHub AI) e ordina
    // l'intera lista con un comparator unico su Dispatchers.Default (mai bloccante).
    LaunchedEffect(
        isNetworkConnected,
        sortBy,
        sortOrder,
        showHiddenSongs,
        showOnDevicePlaylist,
        onDeviceFolderPath,
        zoundHubAiHidden,
        blacklisted.value
    ) {
        val blacklistEntries = blacklisted.value.orEmpty()
        val relativeOnDeviceFolder =
            OnDeviceOrganize.relativeFolderFromConfiguredPath(onDeviceFolderPath)

        combine(
            Database.songs(sortBy, sortOrder, showHiddenSongs),
            Database.songsEntityOnDevice()
        ) { db, onDevice -> db to onDevice }
            .map { (db, onDevice) ->
                // Song/Video: match esatto sull'id; Folder: match sulla cartella
                // del brano (in precedenza le entry Folder venivano confrontate
                // per uguaglianza con l'id e non nascondevano mai nulla).
                fun isVisible(e: SongEntity): Boolean =
                    !blacklistEntries.isBlacklistedSong(e.song.id, e.song.folder) &&
                            !zoundHubAiHidden(e.song.zoundHubArtistNames())

                val dbFiltered = db.filter(::isVisible)
                val onDeviceInConfiguredFolder =
                    if (relativeOnDeviceFolder.isEmpty()) onDevice
                    else onDevice.filter {
                        OnDeviceOrganize.matchesRelativeFolder(it.song.folder, relativeOnDeviceFolder)
                    }
                val onDeviceFiltered =
                    if (showOnDevicePlaylist) onDeviceInConfiguredFolder.filter(::isVisible) else emptyList()

                // Date added/played: rank uniforme per ROWID (ordine di inserimento DB),
                // valido per online, MusicVault, WebDav e on-device (tutti in Song).
                val rowIdRank: Map<String, Int> =
                    if (sortBy == SongSortBy.DateAdded || sortBy == SongSortBy.DatePlayed)
                        Database.allSongIdsByRowId().withIndex().associate { (i, id) -> id to i }
                    else emptyMap()

                unifiedSortSongs(dbFiltered, onDeviceFiltered, sortBy, sortOrder, rowIdRank)
            }
            .flowOn(Dispatchers.Default)
            .collect { items = it }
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
                if(listMediaItems.isEmpty()) activeItems.map { it.song } else listMediaItems.map { it.asSong },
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

    // Sort Menu Definition (unico per la lista unificata)
    val sortMenu: @Composable () -> Unit = {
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

    // Filter Menu Definition (filtro per origine: Tutto = default)
    val originFilterEnums: List<SongsOriginFilter> = buildList {
        add(SongsOriginFilter.All)
        // Filtri curati (come prima): Preferiti / Non mi piace / I miei Top
        add(SongsOriginFilter.Favorites)
        add(SongsOriginFilter.Disliked)
        add(SongsOriginFilter.Top)
        // Filtri per origine
        add(SongsOriginFilter.Online)
        // Il plugin serve per scaricare nuovi brani; quelli già completati restano
        // locali e devono essere filtrabili anche quando il plugin è disattivato.
        val hasMusicVaultDownloads = items.any { it.origin == SongOrigin.MusicVault }
        if (isMusicVaultFeatureAvailable() &&
            (appSettings.isPluginEnabled(PluginProtocol.MUSIC_VAULT.id) || hasMusicVaultDownloads)
        ) add(SongsOriginFilter.MusicVault)
        if (showOnDevicePlaylist) add(SongsOriginFilter.OnDevice)
        if (appSettings.isWebDavEnabled) add(SongsOriginFilter.WebDav)
    }
    val originFilterOptions: List<ChoiceOption<SongsOriginFilter>> =
        originFilterEnums.map { filter ->
            val label = when (filter) {
                SongsOriginFilter.Top -> stringResource(R.string.my_playlist_top, maxTopPlaylistItems.number)
                else -> stringResource(filter.titleRes)
            }
            ChoiceOption(filter, label, filter.iconRes)
        }
    val originMenu: @Composable () -> Unit = {
        ChoiceMenu(
            title = stringResource(R.string.filter_by),
            selected = originFilter,
            options = originFilterOptions,
            onDismiss = menuState::hide,
            onSelect = {
                coroutineScope.launch {
                    appSettingsManager.updateSettings(
                        appSettingsManager.activeSettings.value.copy(songsOriginFilter = it.ordinal)
                    )
                }
            }
        )
    }

    val searchLabel = stringResource(R.string.search)
    val viewTypeLabel = stringResource(R.string.viewType)
    val backButtonFolder = Folder(name = "..", note = stringResource(R.string.back))
    val shuffleLabel = stringResource(R.string.shuffle_play)
    val headerSecondaryActions = listOfNotNull(
        HeaderAction(
            icon = R.drawable.search_circle,
            label = searchLabel,
            active = searching,
            onClick = { searching = !searching }
        ),
        HeaderAction(
            icon = R.drawable.play_shuffle,
            label = shuffleLabel,
            active = playableItems.isNotEmpty(),
            onClick = {
                val itemsLimited = if (playableItems.size > maxSongsInQueue.number) playableItems.shuffled().take(maxSongsInQueue.number.toInt()) else playableItems
                binder?.stopRadio()
                binder?.hybridPlayer?.forcePlayFromBeginning(itemsLimited.shuffled().map(SongEntity::asMediaItem))
            }
        ),
        if (originFilter == SongsOriginFilter.OnDevice && showOnDevicePlaylist) {
            HeaderAction(
                icon = if (showFoldersOnDevice) R.drawable.list_view else R.drawable.grid_view,
                label = viewTypeLabel,
                active = showFoldersOnDevice,
                hint = viewTypeLabel,
                onClick = {
                    coroutineScope.launch {
                        appSettingsManager.updateSettings(
                            appSettingsManager.activeSettings.value.copy(
                                showFoldersOnDevice = !showFoldersOnDevice
                            )
                        )
                    }
                }
            )
        } else null
    )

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
                            title = "$headerCount",
                            iconId = R.drawable.musical_notes
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    // 2. Control Bar (Sort)
                    ControlBar(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        // Filtra (origine + Preferiti/Non mi piace/Top)
                        ControlChip(
                            iconId = originFilter.iconRes,
                            label = when (originFilter) {
                                SongsOriginFilter.Top -> stringResource(R.string.my_playlist_top, maxTopPlaylistItems.number)
                                else -> stringResource(originFilter.titleRes)
                            },
                            onClick = { menuState.display { originMenu() } }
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
                                                appSettingsManager.activeSettings.value.copy(songSortOrder = !sortOrder)
                                            )
                                        }
                                    },
                                    onLongClick = { menuState.display { sortMenu() } },
                                    modifier = Modifier.graphicsLayer { rotationZ = sortOrderIconRotation }
                                )
                            }
                        )
                    }

    // Menu di overflow della Action Toolbar (ex pulsante "⋯"):
    // riusa PlaylistsItemMenu per selezione, coda, preferiti, playlist, export.
    val songsOverflowMenu: @Composable () -> Unit = {
        PlaylistsItemMenu(
            navController = navController, modifier = Modifier.fillMaxHeight(0.4f),
            onDismiss = menuState::hide,
            onSelectUnselect = {
                selectItems = !selectItems; if (!selectItems) listMediaItems.clear()
            },
            onPlayNext = {
                if (listMediaItems.isEmpty()) {
                    binder?.hybridPlayer?.addNext(activeItems.map(SongEntity::asMediaItem), context, selectedQueue ?: defaultQueue())
                } else {
                    binder?.hybridPlayer?.addNext(listMediaItems, context, selectedQueue ?: defaultQueue())
                    listMediaItems.clear(); selectItems = false
                }
            },
            onEnqueue = {
                if (listMediaItems.isEmpty()) {
                    binder?.hybridPlayer?.enqueue(activeItems.map(SongEntity::asMediaItem), context)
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
                            activeItems.filter { getLikedAt(it.asMediaItem.mediaId) in listOf(-1L, null) }.map { Database.like(it.asMediaItem.mediaId, System.currentTimeMillis()) }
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
                position = playlistPreview.songCount.minus(1) ?: 0
                if (position > 0) position++ else position = 0
                val filteredItems = activeItems.filterNot { it.asMediaItem.mediaId.startsWith(LOCAL_KEY_PREFIX) || it.song.thumbnailUrl == "" }
                if ((filteredItems.size + playlistPreview.songCount) > 5000 && playlistPreview.playlist.isYoutubePlaylist && isYtSyncEnabled()) {
                    SmartMessage(context.resources.getString(R.string.yt_playlist_limited), context = context, type = PopupType.Error)
                } else if (!isYtSyncEnabled() || !playlistPreview.playlist.isYoutubePlaylist) {
                    activeItems.forEachIndexed { index, song ->
                        runCatching {
                            CoroutineScope(Dispatchers.IO).launch {
                                Database.insertMediaItem(song.song.asMediaItem)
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
            onShufflePlay = {
                val itemsLimited = if (playableItems.size > maxSongsInQueue.number) playableItems.shuffled().take(maxSongsInQueue.number.toInt()) else playableItems
                binder?.stopRadio()
                binder?.hybridPlayer?.forcePlayFromBeginning(itemsLimited.shuffled().map(SongEntity::asMediaItem))
            },
            onLocate = {
                nowPlayingItem = -1; scrollToNowPlaying = false
                activeItems.forEachIndexed { index, song ->
                    if (song.song.asMediaItem.mediaId == binder?.hybridPlayer?.currentMediaItem?.mediaId) nowPlayingItem = index
                }
                if (nowPlayingItem > -1) scrollToNowPlaying = true
            },
            onExport = { isExporting = true },
            onImportFavorites = {
                try { importLauncher.launch(arrayOf("text/*")) }
                catch (e: ActivityNotFoundException) { SmartMessage(context.resources.getString(R.string.info_not_find_app_open_doc), type = PopupType.Warning, context = context) }
            },
            onToggleHiddenSongs = {
                showHiddenSongs = if (showHiddenSongs == 0) -1 else 0
            },
            hiddenSongsVisible = showHiddenSongs != 0,
            disableScrollingText = disableScrollingText,
        )
    }

                    // 3. Action Toolbar
                    HeaderActionsBar(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        primary = HeaderAction(
                            icon = R.drawable.play_now,
                            label = stringResource(R.string.play_now),
                            enabled = playableItems.isNotEmpty(),
                            onClick = {
                                val itemsLimited =
                                    if (playableItems.size > maxSongsInQueue.number)
                                        playableItems.take(maxSongsInQueue.number.toInt())
                                    else playableItems
                                binder?.stopRadio()
                                binder?.hybridPlayer?.forcePlayFromBeginning(
                                    itemsLimited.map(SongEntity::asMediaItem)
                                )
                            }
                        ),
                        secondary = headerSecondaryActions,
                        overflowContent = songsOverflowMenu
                    )

                    LaunchedEffect(scrollToNowPlaying) { if (scrollToNowPlaying) lazyListState.scrollToItem(nowPlayingItem, 1); scrollToNowPlaying = false }

                        // Confirmations for Likes
                        if (showRiPlayLikeYoutubeLikeConfirmDialog) {
                            Database.asyncTransaction { totalMinutesToLike = formatAsDuration((if (listMediaItems.isNotEmpty()) listMediaItems.size else activeItems.size) * 1000.toLong()) }
                            ConfirmationDialog(
                                text = "$totalMinutesToLike " + stringResource(R.string.do_you_really_want_to_like_all),
                                onDismiss = { showRiPlayLikeYoutubeLikeConfirmDialog = false },
                                onConfirm = {
                                    showRiPlayLikeYoutubeLikeConfirmDialog = false
                                    if (listMediaItems.isNotEmpty()) {
                                        CoroutineScope(Dispatchers.IO).launch { addToYtLikedSongs(listMediaItems.map { it }) }
                                    } else {
                                        CoroutineScope(Dispatchers.IO).launch { addToYtLikedSongs(activeItems.map { it.asMediaItem }) }
                                    }
                                }
                            )
                        }
                        if (showYoutubeLikeConfirmDialog) {
                            songItemsToLike.clear()
                            if (listMediaItems.isEmpty()) {
                                activeItems.forEachIndexed { _, song ->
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
                                textStyle = AtelierType.cardTitle.copy(color = colorPalette().text), singleLine = true, maxLines = 1,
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
                                            BasicText(text = stringResource(R.string.search), maxLines = 1, overflow = TextOverflow.Ellipsis, style = AtelierType.label.copy(color = colorPalette().textDisabled))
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

            // === Lista UNIFICATA: online + MusicVault + OnDevice + WebDav ===
            // Le sorgenti online/WebDav restano visibili ma disattivate (alpha ridotta,
            // click bloccato) quando manca la rete o è attiva la modalità offline.
            val baseDisplayedItems = if (showOnDeviceFolders) currentFolderSongs else originFilteredItems
            val displayedItems =
                (if (parentalControlEnabled) baseDisplayedItems.filter { !it.song.title.startsWith(EXPLICIT_PREFIX) } else baseDisplayedItems)
                    .distinctBy { it.song.id }

            if (showOnDeviceFolders) {
                if (currentFolder != null) {
                    stickyHeader {
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 24.dp)
                                .background(colorPalette().background0)
                        ) {
                            Box(
                                modifier = Modifier.border(
                                    BorderStroke(1.dp, colorPalette().textSecondary),
                                    thumbnailShape()
                                )
                            ) {
                                FolderItem(
                                    folder = currentFolder,
                                    thumbnailSizeDp = thumbnailSizeDp,
                                    modifier = Modifier,
                                    disableScrollingText = disableScrollingText
                                )
                            }
                        }
                    }
                }
                if (resolvedFolderPath != "/") {
                    item(key = "OnDeviceFolderBack") {
                        FolderItem(
                            folder = backButtonFolder,
                            thumbnailSizeDp = thumbnailSizeDp,
                            modifier = Modifier
                                .tvFocusRing(focusedScale = 1f)
                                .combinedClickable(onClick = {
                                    currentFolderPath =
                                        resolvedFolderPath.removeSuffix("/")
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
                itemsIndexed(
                    items = currentSubFolders,
                    key = { _, folder -> "folder:${folder.fullPath}" },
                    contentType = { _, _ -> "folder" }
                ) { _, folder ->
                    FolderItem(
                        folder = folder,
                        thumbnailSizeDp = thumbnailSizeDp,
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
                                                    folder.getAllSongs().map { it.asMediaItem },
                                                    context
                                                )
                                            },
                                            onBlacklist = { insertOrUpdateBlacklist(folder) },
                                            thumbnailSizeDp = thumbnailSizeDp,
                                            disableScrollingText = disableScrollingText
                                        )
                                    }
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onClick = { currentFolderPath = resolvedFolderPath + folder.name + "/" }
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
            }

            val isEmptySongList = if (showOnDeviceFolders) {
                currentSubFolders.isEmpty() && displayedItems.isEmpty()
            } else {
                originFilteredItems.isEmpty()
            }
            if (isEmptySongList) {
                item(key = "EmptySongs") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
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
                                text = stringResource(R.string.no_songs),
                                style = AtelierType.section.copy(color = colorPalette().textSecondary),
                                color = colorPalette().textSecondary
                            )
                        }
                    }
                }
            }

            itemsIndexed(items = displayedItems, key = { _, song -> song.song.id }) { index, song ->
                var isHiding by remember { mutableStateOf(false) }
                var isDeleting by remember { mutableStateOf(false) }
                var deleteAlsoPlayTimes by remember { mutableStateOf(false) }

                // Riproducibilità: online/WebDav richiedono rete; local/vault sempre.
                val isPlayable = !song.origin.requiresNetwork || isNetworkConnected

                if (isHiding) {
                    ConfirmationDialog(
                        text = stringResource(R.string.update_song), onDismiss = { isHiding = false },
                        checkBoxText = stringResource(R.string.also_delete_playback_data), onCheckBox = { deleteAlsoPlayTimes = it },
                        onConfirm = {
                            song.song.id.let { try { binder?.cache?.removeResource(it) } catch (e: Exception) { Timber.e("HomeSongs cache resource removeResource ${e.stackTraceToString()}") } }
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
                SwipeablePlaylistItem(
                    mediaItem = song.song.asMediaItem,
                    onPlayNext = { if (isPlayable) binder?.hybridPlayer?.addNext(song.song.asMediaItem, queue = selectedQueue ?: defaultQueue()) }
                ) {
                    val checkedState = rememberSaveable { mutableStateOf(false) }
                    SongItem(
                        song = song.song, thumbnailSizePx = thumbnailSizePx, thumbnailSizeDp = thumbnailSizeDp,
                        onThumbnailContent = {
                            if (sortBy == SongSortBy.PlayTime) {
                                BasicText(text = song.song.formattedTotalPlayTime, style = AtelierType.caption.copy(textAlign = TextAlign.Center, color = colorPalette().onOverlay), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier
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
                                BasicText(text = "${song.relativePlayTime().toLong()}", style = AtelierType.caption.copy(textAlign = TextAlign.Center, color = colorPalette().onOverlay), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier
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
                            NowPlayingSongIndicator(song.song.asMediaItem.mediaId, binder?.hybridPlayer)
                        },
                        trailingContent = {
                            if (selectItems)
                                Checkbox(checked = checkedState.value, onCheckedChange = { checkedState.value = it; if (it) listMediaItems.add(song.song.asMediaItem) else listMediaItems.remove(song.song.asMediaItem) }, colors = CheckboxDefaults.colors(checkedColor = colorPalette().accent, uncheckedColor = colorPalette().text), modifier = Modifier.scale(0.7f))
                            else checkedState.value = false
                        },
                        modifier = Modifier
                            .tvFocusRing(focusedScale = 1f)
                            .alpha(if (isPlayable) 1f else 0.45f)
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
                                    if (!isPlayable) {
                                        SmartMessage(context.resources.getString(R.string.no_connection), context = context, type = PopupType.Error)
                                    } else if (!selectItems) {
                                        searching = false; filter = null
                                        binder?.stopRadio()
                                        val maxSongs = maxSongsInQueue.number.toInt()
                                        val itemsRange: IntRange
                                        val playIndex: Int
                                        if (displayedItems.size < maxSongsInQueue.number) {
                                            itemsRange = displayedItems.indices; playIndex = index
                                        } else {
                                            when (queueLimit) {
                                                QueueSelection.START_OF_QUEUE -> {
                                                    itemsRange = index..<min(index + maxSongs, displayedItems.size); playIndex = 0
                                                }
                                                QueueSelection.CENTERED -> {
                                                    val minIndex = max(0, index - maxSongs / 2)
                                                    val maxIndex = min(index + maxSongs / 2, displayedItems.size)
                                                    itemsRange = minIndex..<maxIndex; playIndex = index - minIndex
                                                }
                                                QueueSelection.END_OF_QUEUE -> {
                                                    val minIndex = max(0, index - maxSongs + 1)
                                                    val maxIndex = min(index, displayedItems.size)
                                                    itemsRange = minIndex..maxIndex; playIndex = index - minIndex
                                                }
                                                QueueSelection.END_OF_QUEUE_WINDOWED -> {
                                                    val minIndex = max(0, index - maxSongs + 1)
                                                    val maxIndex = min(minIndex + maxSongs, displayedItems.size)
                                                    itemsRange = minIndex..<maxIndex; playIndex = index - minIndex
                                                }
                                            }
                                        }
                                        val itemsLimited = displayedItems.slice(itemsRange).map(SongEntity::asMediaItem)
                                        val resolvedIndex = itemsLimited.indexOf(song.asMediaItem).let { if (it >= 0) it else playIndex }
                                        binder?.hybridPlayer?.forcePlayAtIndex(itemsLimited, resolvedIndex)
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
                            )
                    )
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
