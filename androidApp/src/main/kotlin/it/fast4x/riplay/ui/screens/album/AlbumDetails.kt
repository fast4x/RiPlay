package it.fast4x.riplay.ui.screens.album

import it.fast4x.riplay.ui.components.tv.tvFocusRing
import it.fast4x.riplay.ui.components.tv.LocalIsTv
import androidx.compose.ui.focus.FocusRequester
import it.fast4x.riplay.data.insert
import it.fast4x.riplay.data.insertMediaItem
import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.Checkbox
import androidx.compose.material.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import coil.compose.AsyncImage
import it.fast4x.riplay.extensions.persist.persistList
import it.fast4x.environment.Environment
import it.fast4x.environment.EnvironmentExt
import it.fast4x.environment.models.NavigationEndpoint
import it.fast4x.environment.requests.AlbumPage
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.commonutils.EXPLICIT_PREFIX
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.LocalSelectedQueue
import it.fast4x.riplay.commonutils.MODIFIED_PREFIX
import it.fast4x.riplay.R
import it.fast4x.riplay.utils.appContext
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.enums.UiType
import it.fast4x.riplay.data.models.Album
import it.fast4x.riplay.data.models.Info
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.SongPlaylistMap
import it.fast4x.riplay.ui.components.LocalGlobalSheetState
import it.fast4x.riplay.ui.components.SwipeablePlaylistItem
import it.fast4x.riplay.ui.components.themed.AlbumsItemMenu
import it.fast4x.riplay.ui.components.themed.AutoResizeText
import it.fast4x.riplay.ui.components.themed.FontSizeRange
import it.fast4x.riplay.ui.components.themed.HeaderIconButton
import it.fast4x.riplay.ui.components.themed.InputTextDialog
import it.fast4x.riplay.ui.components.themed.NewPlaylistDialog
import it.fast4x.riplay.ui.components.themed.ItemsList
import it.fast4x.riplay.ui.components.themed.LayoutWithAdaptiveThumbnail
import it.fast4x.riplay.ui.components.themed.MultiFloatingActionsContainer
import it.fast4x.riplay.ui.components.themed.NonQueuedMediaItemMenu
import it.fast4x.riplay.ui.components.themed.NowPlayingSongIndicator
import it.fast4x.riplay.ui.components.themed.SelectorDialog
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.items.AlbumItem
import it.fast4x.riplay.ui.items.AlbumItemPlaceholder
import it.fast4x.riplay.ui.items.SongItem
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.px
import it.fast4x.riplay.utils.addNext
import it.fast4x.riplay.ui.styling.align
import it.fast4x.riplay.utils.asMediaItem
import it.fast4x.riplay.utils.asSong
import it.fast4x.riplay.ui.styling.center
import it.fast4x.riplay.ui.styling.color
import it.fast4x.riplay.utils.applyIf
import it.fast4x.riplay.commonutils.durationTextToMillis
import it.fast4x.riplay.commonutils.toThumbnail
import it.fast4x.riplay.utils.enqueue
import it.fast4x.riplay.utils.fadingEdge
import it.fast4x.riplay.utils.forcePlayAtIndex
import it.fast4x.riplay.utils.forcePlayFromBeginning
import it.fast4x.riplay.utils.formatAsTime
import it.fast4x.riplay.utils.isLandscape
import it.fast4x.riplay.ui.styling.medium
import it.fast4x.riplay.ui.styling.secondary
import it.fast4x.riplay.ui.styling.semiBold
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.extensions.fastshare.FastShare
import it.fast4x.riplay.data.models.SongAlbumMap
import it.fast4x.riplay.data.models.defaultQueue
import it.fast4x.riplay.enums.QrType
import it.fast4x.riplay.extensions.appviewmodel.rememberIsNetworkConnected
import it.fast4x.riplay.extensions.qrcodeanalyzer.GenerateQrButton
import it.fast4x.riplay.extensions.musicbrainz.MBMetadataHelper
import it.fast4x.riplay.extensions.musicbrainz.MusicBrainz
import it.fast4x.riplay.extensions.musicbrainz.repository.AlbumRepository
import it.fast4x.riplay.services.playback.MediaLibraryServiceCallback
import it.fast4x.riplay.utils.typography
import it.fast4x.riplay.ui.components.PullToRefreshBox
import it.fast4x.riplay.ui.components.themed.ExternalLinksSection
import it.fast4x.riplay.ui.components.themed.FastPlayActionsBar
import it.fast4x.riplay.ui.components.themed.InfoBar
import it.fast4x.riplay.ui.components.themed.KeywordChips
import it.fast4x.riplay.extensions.smoothloader.Loader
import it.fast4x.riplay.extensions.smoothloader.LoaderScreen
import it.fast4x.riplay.ui.components.themed.QueuesDialog
import it.fast4x.riplay.ui.components.themed.RatingBar
import it.fast4x.riplay.ui.components.themed.Title
import it.fast4x.riplay.ui.screens.settings.isYtSyncEnabled
import it.fast4x.riplay.utils.LazyListContainer
import it.fast4x.riplay.utils.addToYtLikedSongs
import it.fast4x.riplay.utils.addToYtPlaylist
import it.fast4x.riplay.utils.cleanWikipediaText
import it.fast4x.riplay.utils.globalContext
import it.fast4x.riplay.utils.mediaItemSetLiked
import it.fast4x.riplay.utils.isPrimaryAction
import it.fast4x.riplay.utils.YouTubeSyncQueue
import it.fast4x.riplay.utils.insertOrUpdateBlacklist
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import it.fast4x.riplay.enums.ExportType
import it.fast4x.riplay.extensions.exporter.Exporter
import java.text.SimpleDateFormat
import java.util.Date

@ExperimentalSerializationApi
@OptIn(ExperimentalMaterial3Api::class)
@ExperimentalTextApi
@SuppressLint("SuspiciousIndentation")
@ExperimentalAnimationApi
@ExperimentalFoundationApi
@UnstableApi
@Composable
fun AlbumDetails(
    navController: NavController,
    browseId: String,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onNavigateTo: () -> Unit
) {
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value


    val binder = LocalPlayerServiceBinder.current
    val menuState = LocalGlobalSheetState.current
    val context = LocalContext.current
    val selectedQueue = LocalSelectedQueue.current
    var songs by persistList<Song>("album/$browseId/songs")
    val album by Database.album(browseId)
        .collectAsState(initial = null)
    var albumPage by remember { mutableStateOf<AlbumPage?>(null) }

    val parentalControlEnabled = appSettings.parentalControlEnabled
    val disableScrollingText = appearanceSettings.disableScrollingText
    val isNetworkConnected = rememberIsNetworkConnected()
    val coroutineScope = rememberCoroutineScope()
    LoaderScreen(show = songs.isEmpty())

    LaunchedEffect(browseId) {
        if (albumPage == null) {
            launch(Dispatchers.IO) {
                EnvironmentExt.getAlbum(browseId)
                    .onSuccess { currentAlbumPage ->
                        albumPage = currentAlbumPage

                        try {
                            val mediaItems = currentAlbumPage.songs
                                .distinct()
                                .map { it.asMediaItem }

                            Timber.d("AlbumDetails mediaItems ${mediaItems.map { it.mediaMetadata.title }}")

                            mediaItems.forEach {
                                try {
                                    Database.insert(it)
                                } catch (e: Exception) {
                                    Timber.e("AlbumDetails insert song error ${e.message}")
                                }
                            }

                            val albumToSave = Album(
                                id = browseId,
                                youtubeAlbumId = browseId,
                                title = album?.title ?: currentAlbumPage.album.title,
                                thumbnailUrl = if (album?.thumbnailUrl?.startsWith(MODIFIED_PREFIX) == true)
                                    album?.thumbnailUrl else currentAlbumPage.album.thumbnail?.url,
                                year = currentAlbumPage.album.year,
                                authorsText = if (album?.authorsText?.startsWith(MODIFIED_PREFIX) == true)
                                    album?.authorsText else currentAlbumPage.album.authors?.joinToString(", ") { it.name ?: "" },
                                shareUrl = currentAlbumPage.url,
                                timestamp = System.currentTimeMillis(),
                                bookmarkedAt = album?.bookmarkedAt,
                                isYoutubeAlbum = album?.isYoutubeAlbum == true,
                                genres = album?.genres,
                                originalYear = album?.originalYear,
                                albumType = album?.albumType,
                                tags = album?.tags,
                                rating = album?.rating,
                                ratingVotes = album?.ratingVotes,
                                wikipediaUrl = album?.wikipediaUrl,
                                wikipediaInfo = album?.wikipediaInfo,
                                links = album?.links
                            )

                            val songAlbumMaps = mediaItems.mapIndexed { position, mediaItem ->
                                SongAlbumMap(
                                    songId = mediaItem.mediaId,
                                    albumId = browseId,
                                    position = position
                                )
                            }

                            val savedId = AlbumRepository().upsertSmart(albumToSave)
                            if (savedId != browseId) {
                                // Il merge "smart" (per mbId/titolo+artista) può
                                // salvare l'album su un id diverso. La pagina è
                                // indicizzata per browseId: garantiamo anche questa
                                // riga (ereditando lo stato locale) così i preferiti
                                // funzionano.
                                val merged = Database.albumDao().getById(savedId)
                                Database.albumDao().upsert(
                                    albumToSave.copy(
                                        bookmarkedAt = merged?.bookmarkedAt,
                                        isYoutubeAlbum = merged?.isYoutubeAlbum == true
                                    )
                                )
                            }
                            Database.upsertSongsAlbumMaps(songAlbumMaps)

                            //Database.upsert(albumToSave, songAlbumMaps)

                        } catch (e: Exception) {
                            Timber.e("AlbumDetails Errore salvataggio DB Album/Songs: ${e.stackTraceToString()}")
                        }
                    }
                    .onFailure {
                        Timber.e("AlbumDetails network error ${it.stackTraceToString()}")
                    }
            }.invokeOnCompletion {
                launch(Dispatchers.IO) {
                    val mbclient = MusicBrainz()
                    val mdHelper = MBMetadataHelper(mbclient)
                    mdHelper.onAlbumViewed(browseId)
                }
            }
        }

    }

    fun update() {
        if(!isNetworkConnected) {
            return
        }
        val currentPage = albumPage ?: return

        Database.asyncTransaction {

            val mediaItems = currentPage.songs
                .distinct()
                .map(Environment.SongItem::asMediaItem)

            val songAlbumMaps = mediaItems.mapIndexed { position, mediaItem ->
                SongAlbumMap(
                    songId = mediaItem.mediaId,
                    albumId = browseId,
                    position = position
                )
            }

            val albumToSave = Album(
                id = browseId,
                youtubeAlbumId = browseId,
                title = if (album?.title?.startsWith(MODIFIED_PREFIX) == true) album?.title else currentPage.album?.title,
                thumbnailUrl = if (album?.thumbnailUrl?.startsWith(MODIFIED_PREFIX) == true) album?.thumbnailUrl else currentPage.album?.thumbnail?.url,
                year = currentPage.album.year,
                authorsText = if (album?.authorsText?.startsWith(MODIFIED_PREFIX) == true) album?.authorsText else currentPage.album?.authors
                    ?.joinToString(", ") { it.name ?: "" }, // Aggiunto separatore virgola
                shareUrl = currentPage.url,
                timestamp = System.currentTimeMillis(),
                bookmarkedAt = album?.bookmarkedAt,
                isYoutubeAlbum = album?.isYoutubeAlbum == true,
                genres = album?.genres,
                originalYear = album?.originalYear,
                albumType = album?.albumType,
                tags = album?.tags,
                rating = album?.rating,
                ratingVotes = album?.ratingVotes,
                wikipediaUrl = album?.wikipediaUrl,
                wikipediaInfo = album?.wikipediaInfo,
                links = album?.links
            )

            mediaItems.forEach { mediaItem ->
                Database.insertMediaItem(mediaItem)
            }
            CoroutineScope(Dispatchers.IO).launch {
                AlbumRepository().upsertSmart(albumToSave)
            }
            Database.upsertSongsAlbumMaps(songAlbumMaps)

            //Database.upsert(albumToSave, songAlbumMaps)
        }
    }


    var refreshing by remember { mutableStateOf(false) }
    val refreshScope = rememberCoroutineScope()

    fun refresh() {
        if (refreshing) return
        refreshScope.launch(Dispatchers.IO) {
            refreshing = true
            update()
            delay(500)
            refreshing = false
        }
    }


    LaunchedEffect(Unit) {
        Database.albumSongs(browseId).collect {
            songs = if (parentalControlEnabled)
                it.filter { s -> !s.title.startsWith(EXPLICIT_PREFIX) || s.mediaId?.isNotEmpty() == true } else it
        }
    }

    val thumbnailSizeDp = Dimensions.thumbnails.song
    val thumbnailAlbumSizeDp = Dimensions.thumbnails.album

    val thumbnailAlbumSizePx = thumbnailAlbumSizeDp.px

    val lazyListState = rememberLazyListState()

    // ── TV: focus iniziale sull'azione principale (Play) ─────────
    // Entrando nella pagina dell'album il D-pad deve partire subito dai
    // controlli "Play adesso / Riproduzione casuale" nell'header, senza
    // andare alla cieca tra QR, share e toolbar.
    val isTv = LocalIsTv.current
    val playActionsFocusRequester = remember { FocusRequester() }
    LaunchedEffect(isTv, album != null, songs.isNotEmpty()) {
        if (!isTv || album == null || songs.isEmpty()) return@LaunchedEffect
        awaitFrame()
        repeat(10) {
            // requestFocus fallisce (IllegalStateException) finché il
            // FocusRequester non e' agganciato: si ripete finche' non attacca.
            if (runCatching { playActionsFocusRequester.requestFocus() }.isSuccess)
                return@LaunchedEffect
            delay(100.milliseconds)
        }
    }

    var listMediaItems = remember {
        mutableListOf<MediaItem>()
    }

    var selectItems by remember {
        mutableStateOf(false)
    }

    // Export CSV dell'album (stesso flusso usato dalle playlist locali)
    var isExporting by rememberSaveable { mutableStateOf(false) }
    var plistName by remember { mutableStateOf(album?.title ?: "") }

    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportType.CSV.mimeExport)) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult

            coroutineScope.launch(Dispatchers.IO) {
                Exporter.exportTo(
                    ExportType.CSV,
                    context,
                    uri,
                    if (listMediaItems.isEmpty()) songs else listMediaItems.map { it.asSong },
                    browseId,
                    plistName
                )
            }
        }

    if (isExporting) {
        InputTextDialog(
            onDismiss = { isExporting = false },
            title = stringResource(R.string.enter_the_playlist_name),
            value = album?.title ?: albumPage?.album?.title ?: "",
            placeholder = stringResource(R.string.enter_the_playlist_name),
            setValue = { text ->
                plistName = text
                try {
                    @SuppressLint("SimpleDateFormat")
                    val dateFormat = SimpleDateFormat("yyyyMMddHHmmss")
                    exportLauncher.launch("RMAlbum_${text.take(20)}_${dateFormat.format(Date())}")
                } catch (e: ActivityNotFoundException) {
                    SmartMessage(
                        context.resources.getString(R.string.info_not_find_app_create_doc),
                        type = PopupType.Warning,
                        context = context
                    )
                }
            }
        )
    }

    var showSelectDialog by remember {
        mutableStateOf(false)
    }

    var showDialogChangeAlbumTitle by remember {
        mutableStateOf(false)
    }
    var showDialogChangeAlbumAuthors by remember {
        mutableStateOf(false)
    }
    var showDialogChangeAlbumCover by remember {
        mutableStateOf(false)
    }
    var isCreatingNewPlaylist by rememberSaveable {
        mutableStateOf(false)
    }
    var totalPlayTimes = 0L
    songs.forEach {
        totalPlayTimes += it.durationText?.let { it1 ->
            durationTextToMillis(it1)
        }?.toLong() ?: 0
    }
    var position by remember {
        mutableIntStateOf(0)
    }

    var scrollToNowPlaying by remember {
        mutableStateOf(false)
    }

    var nowPlayingItem by remember {
        mutableStateOf(-1)
    }
    val hapticFeedback = LocalHapticFeedback.current

    if (showDialogChangeAlbumTitle)
        InputTextDialog(
            onDismiss = { showDialogChangeAlbumTitle = false },
            title = stringResource(R.string.update_title),
            value = album?.title.toString(),
            placeholder = stringResource(R.string.title),
            setValue = {
                if (it.isNotEmpty()) {
                    Database.asyncTransaction {
                        updateAlbumTitle(browseId, it)
                    }
                }
            },
            prefix = MODIFIED_PREFIX
        )
    if (showDialogChangeAlbumAuthors)
        InputTextDialog(
            onDismiss = { showDialogChangeAlbumAuthors = false },
            title = stringResource(R.string.update_authors),
            value = album?.authorsText.toString(),
            placeholder = stringResource(R.string.authors),
            setValue = {
                if (it.isNotEmpty()) {
                    Database.asyncTransaction {
                        updateAlbumAuthors(browseId, it)
                    }
                    //context.toast("Album Saved $it")
                }
            },
            prefix = MODIFIED_PREFIX
        )

    if (showDialogChangeAlbumCover)
        InputTextDialog(
            onDismiss = { showDialogChangeAlbumCover = false },
            title = stringResource(R.string.update_cover),
            value = album?.thumbnailUrl.toString(),
            placeholder = stringResource(R.string.cover),
            setValue = {
                if (it.isNotEmpty()) {
                    Database.asyncTransaction {
                        updateAlbumCover(browseId, it)
                    }
                    //context.toast("Album Saved $it")
                }
            },
            prefix = MODIFIED_PREFIX
        )

    if (isCreatingNewPlaylist)
        NewPlaylistDialog(
            onDismiss = { isCreatingNewPlaylist = false },
            onCreate = { }
        )

    var isViewingQueues by remember { mutableStateOf(false) }
    if (isViewingQueues) {
        QueuesDialog(
            onSelect = {
                binder?.hybridPlayer?.enqueue(songs.map(Song::asMediaItem))
            },
            onDismiss = { isViewingQueues = false }
        )
    }

    if (showSelectDialog)
        SelectorDialog(
            title = stringResource(R.string.enqueue),
            onDismiss = { showSelectDialog = false },
            values = listOf(
                Info("a", stringResource(R.string.enqueue_all)),
                Info("s", stringResource(R.string.enqueue_selected))
            ),
            onValueSelected = {
                if (it == "a") {
                    isViewingQueues = true
                } else selectItems = true

                showSelectDialog = false
            }
        )

    LaunchedEffect(scrollToNowPlaying) {
        if (scrollToNowPlaying)
            lazyListState.scrollToItem(nowPlayingItem, 1)
        scrollToNowPlaying = false
    }

    var readMore by remember { mutableStateOf(false) }

    var showFastShare by remember { mutableStateOf(false) }
    var showDirectFastShare by remember { mutableStateOf(false) }
    FastShare(
        showFastShare,
        showLinks = !showDirectFastShare,
        showShareWith = !showDirectFastShare,
        onDismissRequest = {
            showFastShare = false
            showDirectFastShare = false
        },
        content = album ?: return
    )


    LayoutWithAdaptiveThumbnail(
        thumbnailLandscapeContent = {
            Box(
                modifier = Modifier
                    .fillMaxWidth(.4f)
                    .aspectRatio(1f)
            ) {
                AsyncImage(
                    model = album?.thumbnailUrl?.toThumbnail( 1200),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .fadingEdge(
                            top = WindowInsets.systemBars
                                .asPaddingValues()
                                .calculateTopPadding() + Dimensions.fadeSpacingTop,
                            bottom = Dimensions.fadeSpacingBottom
                        )
                )
                if (album?.isYoutubeAlbum == true) {
                    Image(
                        painter = painterResource(R.drawable.internet),
                        colorFilter = ColorFilter.tint(
                            Color.Red.copy(0.75f).compositeOver(Color.White)
                        ),
                        modifier = Modifier
                            .size(40.dp)
                            .padding(all = 5.dp)
                            .offset(10.dp, 10.dp),
                        contentDescription = null,
                        contentScale = ContentScale.Fit
                    )
                }
            }

        }
    ) {
        PullToRefreshBox(
            refreshing = refreshing,
            onRefresh = { refresh() }
        ) {
            Box(
                modifier = Modifier
                    .background(
                        colorPalette().background0
                    )
                    .fillMaxHeight()
                    .fillMaxWidth()
            ) {

                LazyListContainer(
                    state = lazyListState,
                ) {
                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier
                            .background(
                                colorPalette().background0
                            )
                            .fillMaxSize()
                    ) {
                        item(
                            key = "header"
                        ) {

                            val modifierArt = Modifier.fillMaxWidth()

                            Box(
                                modifier = modifierArt
                            ) {
                                if (album != null) {
                                    if (!isLandscape)
                                        Box {
                                            AsyncImage(
                                                model = album?.thumbnailUrl?.toThumbnail( 1200),
                                                contentDescription = "loading...",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .align(Alignment.Center)
                                                    .fadingEdge(
                                                        top = WindowInsets.systemBars
                                                            .asPaddingValues()
                                                            .calculateTopPadding() + Dimensions.fadeSpacingTop,
                                                        bottom = Dimensions.fadeSpacingBottom
                                                    )
                                            )
                                            if (album?.isYoutubeAlbum == true) {
                                                Image(
                                                    painter = painterResource(R.drawable.internet),
                                                    colorFilter = ColorFilter.tint(
                                                        Color.Red.copy(0.75f)
                                                            .compositeOver(Color.White)
                                                    ),
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .padding(all = 5.dp)
                                                        .offset(10.dp, 10.dp),
                                                    contentDescription = "Background Image",
                                                    contentScale = ContentScale.Fit
                                                )
                                            }
                                        }

                                    AutoResizeText(
                                        text = cleanPrefix(album?.title ?: ""),
                                        style = typography().l.semiBold,
                                        fontSizeRange = FontSizeRange(32.sp, 38.sp),
                                        fontWeight = typography().l.semiBold.fontWeight,
                                        fontFamily = typography().l.semiBold.fontFamily,
                                        color = typography().l.semiBold.color,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(horizontal = 30.dp)
                                            .applyIf(!disableScrollingText) {
                                                basicMarquee(
                                                    iterations = Int.MAX_VALUE
                                                )
                                            }
                                        //.padding(bottom = 20.dp)
                                    )

                                    GenerateQrButton(
                                        Modifier
                                            .align(Alignment.TopCenter)
                                            .padding(top = 5.dp),
                                        QrType.album, browseId
                                    )

                                    HeaderIconButton(
                                        modifier = Modifier.align(Alignment.TopEnd),
                                        icon = R.drawable.share_social,
                                        color = colorPalette().text,
                                        iconSize = 24.dp,
                                        onClick = {
                                            showFastShare = true
                                        }
                                    )

                                    FastPlayActionsBar(
                                        playButtonFocusRequester = playActionsFocusRequester,
                                        modifier = Modifier
                                            .fillMaxWidth(.5f)
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 50.dp),
                                        onPlayNowClick = {
                                            binder?.stopRadio()
                                            binder?.hybridPlayer?.forcePlayFromBeginning(
                                                songs
                                                    .map(Song::asMediaItem)
                                            )
                                        },
                                        onShufflePlayClick = {
                                            binder?.stopRadio()
                                            binder?.hybridPlayer?.forcePlayFromBeginning(
                                                songs
                                                    .shuffled()
                                                    .map(Song::asMediaItem)
                                            )
                                        }
                                    )

                                } else {
                                    Column(
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(4f / 3)
                                    ) {
                                        Loader()
                                        BasicText(
                                            text = stringResource(R.string.info_wait_it_may_take_a_few_minutes),
                                            style = typography().xs.medium,
                                            maxLines = 1,
                                            modifier = Modifier

                                        )
//                                        ShimmerHost {
//                                            AlbumItemPlaceholder(
//                                                thumbnailSizeDp = 200.dp,
//                                                alternative = true
//                                            )
//                                            BasicText(
//                                                text = stringResource(R.string.info_wait_it_may_take_a_few_minutes),
//                                                style = typography().xs.medium,
//                                                maxLines = 1,
//                                                modifier = Modifier
//
//                                            )
//                                        }
                                    }
                                }
                            }

                        }

                        if (album?.year != null && songs.isNotEmpty())
                            item(
                                key = "infoAlbum"
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                ) {
                                    BasicText(
                                        text = "${album?.year} - " + songs.size.toString() + " "
                                                + stringResource(R.string.songs)
                                                + " - " + formatAsTime(totalPlayTimes),
                                        style = typography().xs.medium,
                                        maxLines = 1
                                    )
                                }
                            }

                        item(
                            key = "actions",
                            contentType = 0
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceAround,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .padding(top = 10.dp)
                                    .fillMaxWidth()
                            ) {
                                HeaderIconButton(
                                    modifier = Modifier.isPrimaryAction(),
                                    icon = if (album?.bookmarkedAt == null) {
                                        R.drawable.bookmark_outline
                                    } else {
                                        R.drawable.bookmark
                                    },
                                    color = colorPalette().accent,
                                    onClick = {
                                        // Se la riga locale non esiste (album non ancora
                                        // in DB o salvato dal merge su un id diverso),
                                        // la creiamo dai dati della pagina: il bookmark
                                        // non deve essere un no-op.
                                        val localAlbum = album ?: Album(
                                            id = browseId,
                                            youtubeAlbumId = browseId,
                                            title = albumPage?.album?.title,
                                            thumbnailUrl = albumPage?.album?.thumbnail?.url,
                                            year = albumPage?.album?.year,
                                            authorsText = albumPage?.album?.authors
                                                ?.joinToString(", ") { it.name ?: "" },
                                            shareUrl = albumPage?.url,
                                            timestamp = System.currentTimeMillis()
                                        )

                                        val like = localAlbum.bookmarkedAt == null
                                        val bookmarkedAt =
                                            if (like) System.currentTimeMillis() else null

                                        // Aggiornamento locale immediato.
                                        coroutineScope.launch(Dispatchers.Main) {
                                            withContext(Dispatchers.IO) {
                                                Database.albumDao().upsert(
                                                    localAlbum.copy(
                                                        bookmarkedAt = bookmarkedAt,
                                                        isYoutubeAlbum =
                                                            if (isYtSyncEnabled()) like
                                                            else localAlbum.isYoutubeAlbum
                                                    )
                                                )
                                            }


                                            binder?.notifyAndroidAutoChildrenChanged(
                                                MediaLibraryServiceCallback.MediaId.ALBUMS_FAVORITES
                                            )
                                            binder?.notifyAndroidAutoChildrenChanged(
                                                MediaLibraryServiceCallback.MediaId.ALBUMS_IN_LIBRARY
                                            )
                                            binder?.notifyAndroidAutoChildrenChanged(
                                                MediaLibraryServiceCallback.MediaId.ALBUMS_ON_DEVICE
                                            )

                                        }

                                        if (isYtSyncEnabled()) {
                                            albumPage?.album?.playlistId.let { playlistId ->
                                                if (playlistId != null) {
                                                    CoroutineScope(Dispatchers.IO).launch {
                                                        val queued = if (!isNetworkConnected) {
                                                            YouTubeSyncQueue.enqueueLikeAlbum(playlistId, like)
                                                            true
                                                        } else {
                                                            val result = if (like)
                                                                EnvironmentExt.likePlaylistOrAlbum(playlistId)
                                                            else
                                                                EnvironmentExt.removelikePlaylistOrAlbum(playlistId)

                                                            if (result.isFailure) {
                                                                YouTubeSyncQueue.enqueueLikeAlbum(playlistId, like)
                                                                true
                                                            } else {
                                                                YouTubeSyncQueue.clearPendingAlbum(playlistId)
                                                                false
                                                            }
                                                        }

                                                        if (queued) SmartMessage(
                                                            context.resources.getString(R.string.sync_queued_offline),
                                                            context = context
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    onLongClick = {
                                        SmartMessage(
                                            context.resources.getString(R.string.info_bookmark_album),
                                            context = context
                                        )
                                    }

                                )


                                HeaderIconButton(
                                    icon = R.drawable.shuffle,
                                    enabled = songs.isNotEmpty(),
                                    color = colorPalette().text,
                                    onClick = {
                                        binder?.stopRadio()
                                        binder?.hybridPlayer?.forcePlayFromBeginning(
                                            songs
                                                .shuffled()
                                                .map(Song::asMediaItem)
                                        )
                                    },
                                    onLongClick = {
                                        SmartMessage(
                                            context.resources.getString(R.string.info_shuffle),
                                            context = context
                                        )
                                    }

                                )

                                HeaderIconButton(
                                    icon = R.drawable.radio,
                                    enabled = true,
                                    color = colorPalette().text,
                                    onClick = {
                                        binder?.stopRadio()
                                        binder?.hybridPlayer?.forcePlayFromBeginning(songs
                                            .map(Song::asMediaItem))
                                        binder?.setupRadio(
                                            NavigationEndpoint.Endpoint.Watch(
                                                videoId = songs.firstOrNull()?.id
                                            )
                                        )
                                    },
                                    onLongClick = {
                                        SmartMessage(
                                            context.resources.getString(R.string.info_start_radio),
                                            context = context
                                        )
                                    }
                                )

                                HeaderIconButton(
                                    icon = R.drawable.locate,
                                    enabled = songs.isNotEmpty(),
                                    color = if (songs.isNotEmpty()) colorPalette().text else colorPalette().textDisabled,
                                    onClick = {
                                        nowPlayingItem = -1
                                        scrollToNowPlaying = false
                                        songs
                                            .forEachIndexed { index, song ->
                                                if (song.asMediaItem.mediaId == binder?.hybridPlayer?.currentMediaItem?.mediaId)
                                                    nowPlayingItem = index
                                            }

                                        if (nowPlayingItem > -1)
                                            scrollToNowPlaying = true
                                    },
                                    onLongClick = {
                                        SmartMessage(
                                            context.resources.getString(R.string.info_find_the_song_that_is_playing),
                                            context = context
                                        )
                                    }
                                )

                                HeaderIconButton(
                                    icon = R.drawable.get_app,
                                    enabled = songs.isNotEmpty(),
                                    color = if (songs.isNotEmpty()) colorPalette().text else colorPalette().textDisabled,
                                    onClick = {
                                        showFastShare = true
                                        showDirectFastShare = true
                                    },
                                    onLongClick = {
                                        SmartMessage(
                                            context.resources.getString(R.string.share_with_external_app),
                                            context = context
                                        )
                                    }
                                )

                                HeaderIconButton(
                                    icon = R.drawable.ellipsis_horizontal,
                                    enabled = songs.isNotEmpty(),
                                    color = if (songs.isNotEmpty()) colorPalette().text else colorPalette().textDisabled,
                                    onClick = {
                                        menuState.display {
                                            album?.let { it ->
                                                AlbumsItemMenu(
                                                    navController = navController,
                                                    onDismiss = menuState::hide,
                                                    onSelectUnselect = {
                                                        selectItems = !selectItems
                                                        if (!selectItems) {
                                                            listMediaItems.clear()
                                                        }
                                                    },
                                                    /*
                                        onSelect = { selectItems = true },
                                        onUncheck = {
                                            selectItems = false
                                            listMediaItems.clear()
                                        },
                                         */
                                                    onChangeAlbumTitle = {
                                                        if (album?.isYoutubeAlbum == true) {
                                                            SmartMessage(
                                                                context.resources.getString(R.string.cant_rename_Saved_albums),
                                                                type = PopupType.Error,
                                                                context = context
                                                            )
                                                        } else
                                                            showDialogChangeAlbumTitle = true
                                                    },
                                                    onChangeAlbumAuthors = {
                                                        showDialogChangeAlbumAuthors = true
                                                    },
                                                    onChangeAlbumCover = {
                                                        showDialogChangeAlbumCover = true
                                                    },
                                                    album = it,
                                                    onBlacklist = {
                                                        insertOrUpdateBlacklist(it)
                                                    },
                                                    onPlayNext = {
                                                        if (listMediaItems.isEmpty()) {
                                                            binder?.hybridPlayer?.addNext(
                                                                songs
                                                                    .map(Song::asMediaItem),
                                                                context,
                                                                selectedQueue ?: defaultQueue()
                                                            )

                                                        } else {
                                                            binder?.hybridPlayer?.addNext(
                                                                listMediaItems,
                                                                context,
                                                                selectedQueue ?: defaultQueue()
                                                            )
                                                            listMediaItems.clear()
                                                            selectItems = false
                                                        }
                                                    },
                                                    onEnqueue = {
                                                        if (listMediaItems.isEmpty()) {
                                                            binder?.hybridPlayer?.enqueue(
                                                                songs
                                                                    .map(Song::asMediaItem),
                                                                context
                                                            )
                                                        } else {
                                                            binder?.hybridPlayer?.enqueue(
                                                                listMediaItems,
                                                                context
                                                            )
                                                            listMediaItems.clear()
                                                            selectItems = false
                                                        }
                                                    },
                                                    onAddToPlaylist = { playlistPreview ->
                                                        position =
                                                            playlistPreview.songCount.minus(1) ?: 0
                                                        //Log.d("mediaItem", " maxPos in Playlist $it ${position}")
                                                        if (position > 0) position++ else position =
                                                            0
                                                        //Log.d("mediaItem", "next initial pos ${position}")
                                                        if (listMediaItems.isEmpty()) {
                                                            if (!isYtSyncEnabled() || !playlistPreview.playlist.isYoutubePlaylist) {
                                                                songs.forEachIndexed { index, song ->
                                                                    Database.asyncTransaction {
                                                                        Database.insertMediaItem(song.asMediaItem)
                                                                        insert(
                                                                            SongPlaylistMap(
                                                                                songId = song.asMediaItem.mediaId,
                                                                                playlistId = playlistPreview.playlist.id,
                                                                                position = position + index
                                                                            ).default()
                                                                        )
                                                                    }
                                                                }
                                                            } else {
                                                                CoroutineScope(Dispatchers.IO).launch {
                                                                    EnvironmentExt.addPlaylistToPlaylist(
                                                                        cleanPrefix(
                                                                            playlistPreview.playlist.browseId
                                                                                ?: ""
                                                                        ),
                                                                        cleanPrefix(
                                                                            albumPage?.album?.playlistId
                                                                                ?: ""
                                                                        )
                                                                    ).onSuccess {
                                                                        songs.forEachIndexed { index, song ->
                                                                            Database.asyncTransaction {
                                                                                Database.insertMediaItem(song.asMediaItem)
                                                                                insert(
                                                                                    SongPlaylistMap(
                                                                                        songId = song.asMediaItem.mediaId,
                                                                                        playlistId = playlistPreview.playlist.id,
                                                                                        position = position + index
                                                                                    ).default()
                                                                                )
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        } else {
                                                            if (!isYtSyncEnabled() || !playlistPreview.playlist.isYoutubePlaylist) {
                                                                listMediaItems.forEachIndexed { index, song ->
                                                                    //Log.d("mediaItemMaxPos", position.toString())
                                                                    Database.asyncTransaction {
                                                                        Database.insert(song)
                                                                        insert(
                                                                            SongPlaylistMap(
                                                                                songId = song.mediaId,
                                                                                playlistId = playlistPreview.playlist.id,
                                                                                position = position + index
                                                                            ).default()
                                                                        )
                                                                    }
                                                                }
                                                            } else {
                                                                CoroutineScope(Dispatchers.IO).launch {
                                                                    addToYtPlaylist(
                                                                        playlistPreview.playlist.id,
                                                                        position,
                                                                        cleanPrefix(
                                                                            playlistPreview.playlist.browseId
                                                                                ?: ""
                                                                        ),
                                                                        listMediaItems
                                                                    )
                                                                }
                                                            }
                                                            listMediaItems.clear()
                                                            selectItems = false
                                                        }
                                                    },
                                                    onGoToPlaylist = {
                                                        onNavigateTo()
                                                        navController.navigate("${NavRoutes.localPlaylist.name}/$it")
                                                    },
                                                    onAddToFavourites = {
                                                        if (!isYtSyncEnabled()) {
                                                            songs.forEach { song ->
                                                                mediaItemSetLiked(song.asMediaItem)
                                                            }
                                                        } else {
                                                            CoroutineScope(Dispatchers.IO).launch {
                                                                addToYtLikedSongs(songs.map { it.asMediaItem })
                                                            }
                                                        }
                                                    },
                                                    disableScrollingText = disableScrollingText,
                                                    onExport = {
                                                        isExporting = true
                                                    },
                                                )
                                            }
                                        }

                                    }
                                )

                            }
                        }

                        item {
                            Column(
                                modifier = Modifier
                                    .background(colorPalette().background1.copy(alpha = 0.7f))
                            ) {
                                Title(
                                    title = stringResource(R.string.title_info_and_community),
                                    icon = if (readMore) R.drawable.chevron_up else R.drawable.chevron_down,
                                    onClick = {
                                        readMore = !readMore
                                    },
                                )
                                Column(
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .padding(bottom = 8.dp)
                                            .fillMaxWidth()
                                            .tvFocusRing(focusedScale = 1f)
                                            .clickable {
                                                readMore = !readMore
                                            }
                                    ) {
                                        RatingBar(album?.rating, 0)
                                        if (album?.rating != null)
                                            Spacer(modifier = Modifier.padding(horizontal = 20.dp))

                                        InfoBar(album?.year, null)
                                    }

                                    AnimatedVisibility(readMore && album?.keywords?.isNotEmpty() == true) {
                                        album?.keywords?.let { keywords ->
                                            Column(
                                                modifier = Modifier
                                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.title_keywords),
                                                    color = colorPalette().text,
                                                    style =  typography().xs.semiBold,
                                                )

                                                KeywordChips(keywords)
                                            }
                                        }
                                    }

                                    AnimatedVisibility(readMore && album?.links?.isNotEmpty() == true) {
                                        Column(
                                            modifier = Modifier
                                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.title_external_links),
                                                color = colorPalette().text,
                                                style = typography().xs.semiBold,
                                            )
                                            ExternalLinksSection(album?.links)
                                        }
                                    }

                                    val albumInfo = (album?.wikipediaInfo ?: albumPage?.description)?.cleanWikipediaText()
                                    AnimatedVisibility(readMore && albumInfo?.isNotEmpty() == true) {
                                        Column(
                                            modifier = Modifier
                                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.information),
                                                color = colorPalette().text,
                                                style = typography().xs.semiBold,
                                            )
                                            albumInfo?.let { description ->
                                                Row(
                                                    modifier = Modifier
                                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                                ) {

                                                    BasicText(
                                                        text = "“",
                                                        style = typography().xxs.semiBold,
                                                        modifier = Modifier
                                                            .offset(y = (-8).dp)
                                                            .align(Alignment.Top)
                                                    )

                                                    BasicText(
                                                        text = description,
                                                        style = typography().xxs.secondary.align(TextAlign.Justify),
                                                        modifier = Modifier
                                                            .padding(horizontal = 8.dp)
                                                            .weight(1f)
                                                    )
                                                    BasicText(
                                                        text = "„",
                                                        style = typography().xxs.semiBold,
                                                        modifier = Modifier
                                                            .offset(y = 4.dp)
                                                            .align(Alignment.Bottom)
                                                    )

                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        /* todo implement music graph
                        item {
                            Title(
                                title = "MusicBrainz Insights",
                                onClick = {
                                    navController.navigate(route = "${NavRoutes.albumInsights.name}/$browseId")
                                },
                            )
                        }
                         */

                        item(
                            key = "songsTitle"
                        ) {
                            Title(title = stringResource(R.string.songs),)
                        }
                        itemsIndexed(
                            items = songs,
                            key = { _, song -> song.id }
                        ) { index, song ->

                            SwipeablePlaylistItem(
                                mediaItem = song.asMediaItem,
                                onPlayNext = {
                                    binder?.hybridPlayer?.addNext(
                                        song.asMediaItem,
                                        queue = selectedQueue ?: defaultQueue()
                                    )
                                },
                                onEnqueue = {
                                    binder?.hybridPlayer?.enqueue(song.asMediaItem, queue = it)
                                }
                            ) {
                                val checkedState = rememberSaveable { mutableStateOf(false) }
                                SongItem(
                                    mediaItem = song.asMediaItem,
                                    thumbnailSizeDp = thumbnailSizeDp,
                                    thumbnailContent = {
                                        BasicText(
                                            text = "${index + 1}",
                                            style = typography().s.semiBold.center.color(
                                                colorPalette().textDisabled
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .width(thumbnailSizeDp)
                                                .align(Alignment.Center)
                                        )


                                        NowPlayingSongIndicator(
                                            song.asMediaItem.mediaId,
                                            binder?.hybridPlayer
                                        )
                                    },
                                    modifier = Modifier
                                        .tvFocusRing(focusedScale = 1f)
                                        .combinedClickable(
                                            onLongClick = {
                                                menuState.display {
                                                    NonQueuedMediaItemMenu(
                                                        navController = navController,
                                                        onDismiss = {
                                                            menuState.hide()
                                                        },
                                                        mediaItem = song.asMediaItem,
                                                        onInfo = {
                                                            onNavigateTo()
                                                            navController.navigate("${NavRoutes.videoOrSongInfo.name}/${song.id}")
                                                        },
                                                        disableScrollingText = disableScrollingText,
                                                    )
                                                }
                                                hapticFeedback.performHapticFeedback(
                                                    HapticFeedbackType.LongPress
                                                )
                                            },
                                            onClick = {
                                                if (!selectItems) {

                                                        val mediaItems = songs
                                                            .map(Song::asMediaItem)
                                                        val mediaItemIndex = mediaItems.indexOfFirst {
                                                            it.mediaId == song.id
                                                        }
                                                        binder?.stopRadio()
                                                        binder?.hybridPlayer?.forcePlayAtIndex(
                                                            mediaItems,
                                                            mediaItemIndex
                                                        )

                                                } else checkedState.value = !checkedState.value
                                            }
                                        ),
                                    trailingContent = {
                                        if (selectItems)
                                            Checkbox(
                                                checked = checkedState.value,
                                                onCheckedChange = {
                                                    checkedState.value = it
                                                    if (it) listMediaItems.add(song.asMediaItem) else
                                                        listMediaItems.remove(song.asMediaItem)
                                                },
                                                colors = CheckboxDefaults.colors(
                                                    checkedColor = colorPalette().accent,
                                                    uncheckedColor = colorPalette().text
                                                ),
                                                modifier = Modifier
                                                    .scale(0.7f)
                                            )
                                        else checkedState.value = false
                                    },
                                )
                            }
                        }

                        item(key = "alternateVersionsTitle") {
                            Title(title = stringResource(R.string.album_alternative_versions),)
//                            BasicText(
//                                text = stringResource(R.string.album_alternative_versions),
//                                style = typography().m.semiBold,
//                                maxLines = 1,
//                                modifier = Modifier
//                                    .padding(all = 16.dp)
//
//                            )

                        }

                        item(key = "alternateVersions") {
                            ItemsList(
                                tag = "album/$browseId/alternatives",
                                headerContent = {},
                                initialPlaceholderCount = 1,
                                continuationPlaceholderCount = 1,
                                emptyItemsText = stringResource(R.string.album_no_alternative_version),
                                itemsPageProvider = albumPage?.let {
                                    ({
                                        Result.success(
                                            Environment.ItemsPage(
                                                items = albumPage?.otherVersions,
                                                continuation = null
                                            )
                                        )
                                    })
                                } ?: {
                                    Result.success(
                                        Environment.ItemsPage(
                                            items = emptyList(),
                                            continuation = null
                                        )
                                    )
                                },
                                itemContent = { album ->
                                    AlbumItem(
                                        alternative = true,
                                        album = album,
                                        thumbnailSizePx = thumbnailAlbumSizePx,
                                        thumbnailSizeDp = thumbnailAlbumSizeDp,
                                        modifier = Modifier
                                            .tvFocusRing(focusedScale = 1f)
                                            .clickable {
                                                onNavigateTo()
                                                navController.navigate(route = "${NavRoutes.album.name}/${album.key}")
                                            },
                                        disableScrollingText = disableScrollingText
                                    )
                                },
                                itemPlaceholderContent = {
                                    AlbumItemPlaceholder(thumbnailSizeDp = thumbnailSizeDp)
                                }
                            )

                        }

                        item(key = "bottom") {
                            Spacer(modifier = Modifier.height(Dimensions.bottomSpacer))
                        }

                        if (songs.isEmpty()) {
                            item {
                                Loader()
                            }
//                            item(key = "loading") {
//                                ShimmerHost(
//                                    modifier = Modifier
//                                        .fillParentMaxSize()
//                                ) {
//                                    repeat(1) {
//                                        AlbumItemPlaceholder(thumbnailSizeDp = Dimensions.thumbnails.album)
//                                    }
//                                    repeat(4) {
//                                        SongItemPlaceholder(thumbnailSizeDp = Dimensions.thumbnails.song)
//                                    }
//                                }
//                            }
                        }

                    }
                }


                val showFloatingIcon = appSettings.showFloatingIcon
                if (UiType.ViMusic.isCurrent() && showFloatingIcon)
                    MultiFloatingActionsContainer(
                        iconId = R.drawable.shuffle,
                        onClick = {
                            binder?.stopRadio()
                            binder?.hybridPlayer?.forcePlayFromBeginning(
                                songs
                                    .shuffled()
                                    .map(Song::asMediaItem)
                            )
                        },
                        onClickSettings = onSettingsClick,
                        onClickSearch = onSearchClick
                    )

            }
        }


    }


}
