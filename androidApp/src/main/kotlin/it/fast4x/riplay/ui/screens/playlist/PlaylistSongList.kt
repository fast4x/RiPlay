package it.fast4x.riplay.ui.screens.playlist

import it.fast4x.riplay.ui.components.tv.tvFocusRing
import it.fast4x.riplay.data.update
import it.fast4x.riplay.data.insert
import it.fast4x.riplay.data.insertMediaItem
import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import coil.compose.AsyncImage
import dev.rebelonion.translator.Language
import dev.rebelonion.translator.Translator
import it.fast4x.environment.Environment
import it.fast4x.environment.EnvironmentExt
import it.fast4x.environment.models.NavigationEndpoint
import it.fast4x.environment.requests.PlaylistPage
import it.fast4x.environment.utils.completed
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.LocalSelectedQueue
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.commonutils.durationTextToMillis
import it.fast4x.riplay.commonutils.toThumbnail
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.data.models.SongPlaylistMap
import it.fast4x.riplay.data.models.defaultQueue
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.enums.QrType
import it.fast4x.riplay.enums.UiType
import it.fast4x.riplay.extensions.appviewmodel.rememberIsNetworkConnected
import it.fast4x.riplay.extensions.qrcodeanalyzer.GenerateQrButton
import it.fast4x.riplay.extensions.fastshare.FastShare
import it.fast4x.riplay.extensions.persist.persist
import it.fast4x.riplay.extensions.persist.persistList
import it.fast4x.riplay.services.playback.MediaLibraryServiceCallback
import it.fast4x.riplay.ui.components.LocalGlobalSheetState
import it.fast4x.riplay.ui.components.ShimmerHost
import it.fast4x.riplay.ui.components.SwipeablePlaylistItem
import it.fast4x.riplay.ui.components.themed.AutoResizeText
import it.fast4x.riplay.ui.components.themed.ConfirmationDialog
import it.fast4x.riplay.ui.components.themed.FastPlayActionsBar
import it.fast4x.riplay.ui.components.themed.FloatingActionsContainerWithScrollToTop
import it.fast4x.riplay.ui.components.themed.FontSizeRange
import it.fast4x.riplay.ui.components.themed.HeaderIconButton
import it.fast4x.riplay.ui.components.themed.IconButton
import it.fast4x.riplay.ui.components.themed.InputTextDialog
import it.fast4x.riplay.ui.components.themed.LayoutWithAdaptiveThumbnail
import it.fast4x.riplay.ui.components.themed.Menu
import it.fast4x.riplay.ui.components.themed.MenuEntry
import it.fast4x.riplay.extensions.smoothloader.Loader
import it.fast4x.riplay.extensions.smoothloader.LoaderScreen
import it.fast4x.riplay.ui.components.themed.NonQueuedMediaItemMenu
import it.fast4x.riplay.ui.components.themed.PlaylistsItemMenu
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.components.themed.adaptiveThumbnailContent
import it.fast4x.riplay.ui.items.AlbumItemPlaceholder
import it.fast4x.riplay.ui.items.SongItem
import it.fast4x.riplay.ui.screens.settings.isYtSyncEnabled
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.align
import it.fast4x.riplay.ui.styling.color
import it.fast4x.riplay.ui.styling.favoritesIcon
import it.fast4x.riplay.ui.styling.medium
import it.fast4x.riplay.ui.styling.px
import it.fast4x.riplay.ui.styling.secondary
import it.fast4x.riplay.ui.styling.semiBold
import it.fast4x.riplay.utils.CustomHttpClient
import it.fast4x.riplay.utils.LazyListContainer
import it.fast4x.riplay.utils.addNext
import it.fast4x.riplay.utils.addToYtLikedSongs
import it.fast4x.riplay.utils.appContext
import it.fast4x.riplay.utils.asMediaItem
import it.fast4x.riplay.utils.asPlaylist
import it.fast4x.riplay.utils.asSong
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.enqueue
import it.fast4x.riplay.utils.fadingEdge
import it.fast4x.riplay.utils.forcePlayAtIndex
import it.fast4x.riplay.utils.forcePlayFromBeginning
import it.fast4x.riplay.utils.formatAsDuration
import it.fast4x.riplay.utils.formatAsTime
import it.fast4x.riplay.utils.isLandscape
import it.fast4x.riplay.utils.isLocal
import it.fast4x.riplay.utils.languageDestination
import it.fast4x.riplay.utils.mediaItemSetLiked
import it.fast4x.riplay.utils.YouTubeSyncQueue
import it.fast4x.riplay.utils.insertOrUpdateBlacklist
import it.fast4x.riplay.utils.typography
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import timber.log.Timber
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import it.fast4x.riplay.enums.ExportType
import it.fast4x.riplay.extensions.exporter.Exporter
import java.text.SimpleDateFormat
import java.util.Date

@ExperimentalSerializationApi
@ExperimentalTextApi
@SuppressLint("SuspiciousIndentation")
@ExperimentalFoundationApi
@ExperimentalAnimationApi
@ExperimentalComposeUiApi
@UnstableApi
@Composable
fun PlaylistSongList(
    navController: NavController,
    browseId: String,
) {
    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val binder = LocalPlayerServiceBinder.current
    val context = LocalContext.current
    val menuState = LocalGlobalSheetState.current
    val selectedQueue = LocalSelectedQueue.current

    var playlistPage by persist<PlaylistPage?>("playlist/$browseId/playlistPage")
    var playlistSongs by persistList<Environment.SongItem>("playlist/$browseId/songs")

    var filter: String? by rememberSaveable { mutableStateOf(null) }
    val hapticFeedback = LocalHapticFeedback.current
    val parentalControlEnabled = appSettings.parentalControlEnabled
    val disableScrollingText = appearanceSettings.disableScrollingText
    var isLiked by remember {
        mutableStateOf(0)
    }

    var saveCheck by remember { mutableStateOf(false) }

    val sectionTextModifier = Modifier
        .padding(horizontal = 16.dp)
        .padding(top = 24.dp, bottom = 8.dp)

    var translateEnabled by remember {
        mutableStateOf(false)
    }

    val translator =  Translator(CustomHttpClient.okHttpClient)
    val languageDestination = languageDestination()

    var localPlaylist by remember { mutableStateOf<Playlist?>(null) }

    LaunchedEffect(saveCheck) {
        Database.asyncTransaction {
            localPlaylist = Database.playlistWithBrowseId(browseId.substringAfter("VL"))
        }
    }



    LoaderScreen(show = playlistPage == null)

    LaunchedEffect(Unit, browseId) {
        EnvironmentExt.getPlaylist(browseId).completed()
            .onSuccess {
                playlistPage = it
                playlistSongs = it.songs
                playlistSongs = if (parentalControlEnabled) it.songs.filter { !it.explicit } else
                    playlistPage?.songs ?: emptyList()
            }.onFailure {
                println("PlaylistSongList error: ${it.stackTraceToString()}")
            }

    }

    var filterCharSequence: CharSequence
    filterCharSequence = filter.toString()
    //Log.d("mediaItemFilter", "<${filter}>  <${filterCharSequence}>")
    if (!filter.isNullOrBlank()) {
        playlistPage?.songs =
            playlistPage?.songs?.filter { songItem ->
                songItem.asMediaItem.mediaMetadata.title?.contains(
                    filterCharSequence,
                    true
                ) ?: false
                        || songItem.asMediaItem.mediaMetadata.artist?.contains(
                    filterCharSequence,
                    true
                ) ?: false
                        || songItem.asMediaItem.mediaMetadata.albumTitle?.contains(
                    filterCharSequence,
                    true
                ) ?: false
            } ?: emptyList()
    } else playlistPage?.songs = playlistSongs

    var playlistNotLikedSongs by persistList<Environment.SongItem>("")

    var searching by rememberSaveable { mutableStateOf(false) }

    val songThumbnailSizeDp = Dimensions.thumbnails.song
    val songThumbnailSizePx = songThumbnailSizeDp.px

    var isImportingPlaylist by rememberSaveable {
        mutableStateOf(false)
    }

//    var thumbnailRoundness by rememberPreference(
//        THUMBNAIL_ROUNDNESS.key,
//        ThumbnailRoundness.Light
//    )
    val thumbnailRoundness = appearanceSettings.thumbnailRoundness

    var showYoutubeLikeConfirmDialog by remember {
        mutableStateOf(false)
    }
    var totalMinutesToLike by remember { mutableStateOf("") }

    if (showYoutubeLikeConfirmDialog) {
        Database.asyncTransaction {
            playlistNotLikedSongs = playlistSongs.filter { getLikedAt(it.asMediaItem.mediaId) in listOf(-1L,null)}
        }
        totalMinutesToLike = formatAsDuration(playlistNotLikedSongs.size.toLong()*1000)
        ConfirmationDialog(
            text = "$totalMinutesToLike "+stringResource(R.string.do_you_really_want_to_like_all),
            onDismiss = { showYoutubeLikeConfirmDialog = false },
            onConfirm = {
                showYoutubeLikeConfirmDialog = false
                CoroutineScope(Dispatchers.IO).launch {
                    addToYtLikedSongs(playlistNotLikedSongs.map {it.asMediaItem})
                }
            }
        )
    }

    var totalPlayTimes = 0L
    playlistPage?.songs?.forEach {
        totalPlayTimes += it.durationText?.let { it1 ->
            durationTextToMillis(it1) }?.toLong() ?: 0
    }

    val coroutineScope = rememberCoroutineScope()

    // Export CSV della playlist (stesso flusso usato dalle playlist locali)
    var isExporting by rememberSaveable { mutableStateOf(false) }
    var plistName by remember { mutableStateOf(playlistPage?.playlist?.title ?: "") }

    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportType.CSV.mimeExport)) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult

            coroutineScope.launch(Dispatchers.IO) {
                Exporter.exportTo(
                    ExportType.CSV,
                    context,
                    uri,
                    playlistSongs.map { it.asSong },
                    browseId,
                    plistName
                )
            }
        }

    if (isExporting) {
        InputTextDialog(
            onDismiss = { isExporting = false },
            title = stringResource(R.string.enter_the_playlist_name),
            value = playlistPage?.playlist?.title ?: "",
            placeholder = stringResource(R.string.enter_the_playlist_name),
            setValue = { text ->
                plistName = text
                try {
                    @SuppressLint("SimpleDateFormat")
                    val dateFormat = SimpleDateFormat("yyyyMMddHHmmss")
                    exportLauncher.launch("RMPlaylist_${text.take(20)}_${dateFormat.format(Date())}")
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


    if (isImportingPlaylist) {
        InputTextDialog(
            onDismiss = { isImportingPlaylist = false },
            title = stringResource(R.string.enter_the_playlist_name),
            value = playlistPage?.playlist?.title ?: "",
            placeholder = "https://........",
            setValue = { text ->
                coroutineScope.launch(Dispatchers.Main) {
                    withContext(Dispatchers.IO) {
                        Database.asyncTransaction {
                            val existing = playlistWithBrowseId(browseId.removePrefix("VL"))
                            val playlistId = existing?.id ?: insert(Playlist(name = text, browseId = browseId))

                            playlistPage?.songs
                                ?.map(Environment.SongItem::asMediaItem)
                                ?.onEach { Database.insertMediaItem(it) }
                                ?.mapIndexed { index, mediaItem ->
                                    SongPlaylistMap(
                                        songId = mediaItem.mediaId,
                                        playlistId = playlistId,
                                        position = index
                                    ).default()
                                }
                                ?.onEach { Database.insert(it) }
                        }
                    }

                    binder?.notifyAndroidAutoChildrenChanged(
                        MediaLibraryServiceCallback.MediaId.PLAYLISTS
                    )
                    binder?.notifyAndroidAutoChildrenChanged(
                        MediaLibraryServiceCallback.MediaId.PLAYLISTS_IN_LIBRARY
                    )
                    binder?.notifyAndroidAutoChildrenChanged(
                        MediaLibraryServiceCallback.MediaId.PLAYLISTS_PINNED
                    )
                    binder?.notifyAndroidAutoChildrenChanged(
                        MediaLibraryServiceCallback.MediaId.PLAYLISTS_MONTHLY
                    )
                    binder?.notifyAndroidAutoChildrenChanged(
                        MediaLibraryServiceCallback.MediaId.PLAYLISTS_PODCAST
                    )
                    binder?.notifyAndroidAutoChildrenChanged(
                        MediaLibraryServiceCallback.MediaId.PLAYLISTS_ONDEVICE
                    )

                    SmartMessage(
                        context.resources.getString(R.string.done),
                        PopupType.Success,
                        context = context
                    )
                }
            }
        )
    }

    var position by remember {
        mutableIntStateOf(0)
    }

    val thumbnailContent = adaptiveThumbnailContent(playlistPage == null, playlistPage?.playlist?.thumbnail?.url)

    val lazyListState = rememberLazyListState()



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
        content = playlistPage?.playlist?.asPlaylist ?: return
    )

    val isNetworkConnected = rememberIsNetworkConnected()

    LayoutWithAdaptiveThumbnail(
        thumbnailLandscapeContent = {
            Box(
                modifier = Modifier
                    .fillMaxWidth(.4f)
                    .aspectRatio(1f)
            ) {
                AsyncImage(
                    model = playlistPage?.playlist?.thumbnail?.url?.toThumbnail(1200),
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
                if (localPlaylist?.isYoutubePlaylist == true) {
                    Image(
                        painter = painterResource(R.drawable.internet),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(
                            Color.Red.copy(0.75f).compositeOver(Color.White)
                        ),
                        modifier = Modifier
                            .size(40.dp)
                            .offset(5.dp, 5.dp)
                    )
                }
            }
        }
    ) {
        Box(
            modifier = Modifier
                .background(colorPalette().background0)
                //.fillMaxSize()
                .fillMaxHeight()
                .fillMaxWidth(
                    if (NavigationBarPosition.Right.isCurrent())
                        Dimensions.contentWidthRightBar
                    else
                        1f
                )
        ) {
            LazyListContainer(
                state = lazyListState,
            ) {
                LazyColumn(
                    state = lazyListState,
                    //contentPadding = LocalPlayerAwareWindowInsets.current
                    //.only(WindowInsetsSides.Vertical + WindowInsetsSides.End).asPaddingValues(),
                    modifier = Modifier
                        .background(colorPalette().background0)
                        .fillMaxSize()
                ) {

                    item(
                        key = "header"
                    ) {

                        val modifierArt = Modifier.fillMaxWidth()

                        Box(
                            modifier = modifierArt
                        ) {
                            if (playlistPage != null) {
                                if (!isLandscape)
                                    Box {
                                        AsyncImage(
                                            model = playlistPage?.playlist?.thumbnail?.url?.toThumbnail(1200),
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
                                        if (localPlaylist?.isYoutubePlaylist == true) {
                                            Image(
                                                painter = painterResource(R.drawable.internet),
                                                contentDescription = null,
                                                colorFilter = ColorFilter.tint(
                                                    Color.Red.copy(0.75f).compositeOver(Color.White)
                                                ),
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .offset(5.dp, 5.dp)
                                            )
                                        }
                                    }

                                AutoResizeText(
                                    text = playlistPage?.playlist?.title ?: "",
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
                                        .padding(bottom = 20.dp)
                                )

                                BasicText(
                                    text = playlistPage?.songs?.size.toString() + " "
                                            + stringResource(R.string.songs)
                                            + " - " + formatAsTime(totalPlayTimes),
                                    style = typography().xs.medium,
                                    maxLines = 1,
                                    modifier = Modifier
                                        //.padding(top = 10.dp)
                                        .align(Alignment.BottomCenter)
                                )

                                GenerateQrButton(
                                    Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 5.dp),
                                    QrType.playlist, browseId
                                )

                                HeaderIconButton(
                                    icon = R.drawable.share_social,
                                    color = colorPalette().text,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 5.dp, end = 5.dp),
                                    onClick = {
                                        showFastShare = true
                                        //(playlistPage?.playlist?.thumbnail?.url ?: "https://music.youtube.com/playlist?list=${browseId.removePrefix("VL")}")
//                                    "$YT_PLAYLIST_SHARE_BASEURL${browseId.removePrefix("VL")}"
//                                        .let { url ->
//                                        val sendIntent = Intent().apply {
//                                            action = Intent.ACTION_SEND
//                                            type = "text/plain"
//                                            putExtra(Intent.EXTRA_TEXT, url)
//                                        }
//
//                                        context.startActivity(Intent.createChooser(sendIntent, null))
//                                    }
                                    }
                                )

                                FastPlayActionsBar(
                                    modifier = Modifier
                                        .fillMaxWidth(.5f)
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 70.dp),
                                    onPlayNowClick = {
                                        binder?.stopRadio()
                                        binder?.hybridPlayer?.forcePlayFromBeginning(
                                            playlistSongs
                                                .map{ it.asMediaItem }
                                        )
                                    },
                                    onShufflePlayClick = {
                                        binder?.stopRadio()
                                        binder?.hybridPlayer?.forcePlayFromBeginning(
                                            playlistSongs
                                                .shuffled()
                                                .map{ it.asMediaItem }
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
                                    ShimmerHost {
                                        AlbumItemPlaceholder(
                                            thumbnailSizeDp = 200.dp,
                                            alternative = true
                                        )
                                    }
                                }
                            }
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

                            //if (!isLandscape) thumbnailContent()

                            if (playlistPage != null) {

                                //actionsContent()

                                HeaderIconButton(
                                    onClick = { searching = !searching },
                                    icon = R.drawable.search_circle,
                                    color = colorPalette().text,
                                )



                                HeaderIconButton(
                                    icon = R.drawable.enqueue,
                                    enabled = playlistPage?.songs?.isNotEmpty() == true,
                                    color =colorPalette().text,
                                    onClick = {
                                        playlistPage?.songs
                                            ?.map(Environment.SongItem::asMediaItem)
                                            ?.let { mediaItems ->
                                                binder?.hybridPlayer?.enqueue(
                                                    mediaItems,
                                                    context
                                                )
                                            }

                                    },
                                    onLongClick = {
                                        SmartMessage(
                                            context.resources.getString(R.string.info_enqueue_songs),
                                            context = context
                                        )
                                    }
                                )

                                HeaderIconButton(
                                    icon = R.drawable.shuffle,
                                    enabled = playlistPage?.songs?.isNotEmpty() == true,
                                    color = colorPalette().text,
                                    onClick = {
                                        binder?.stopRadio()
                                        playlistPage?.songs
                                            ?.shuffled()
                                            ?.map(Environment.SongItem::asMediaItem)
                                            ?.let {
                                                binder?.hybridPlayer?.forcePlayFromBeginning(
                                                    it
                                                )
                                            }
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
                                    enabled = playlistPage?.songs?.isNotEmpty() == true,
                                    color = colorPalette().text,
                                    onClick = {
                                        if (binder != null) {
                                                binder.stopRadio()
                                                binder.playRadio(
                                                    NavigationEndpoint.Endpoint.Watch(
                                                        videoId =
                                                            binder.hybridPlayer.currentMediaItem?.mediaId
                                                                ?: return@HeaderIconButton
                                                    )
                                                )

                                        }
                                    },
                                    onLongClick = {
                                        SmartMessage(
                                            context.resources.getString(R.string.info_start_radio),
                                            context = context
                                        )
                                    }
                                )


                                HeaderIconButton(
                                    icon = R.drawable.add_in_playlist,
                                    color = colorPalette().text,
                                    onClick = {
                                        menuState.display {
                                            PlaylistsItemMenu(
                                                navController = navController,
                                                modifier = Modifier.fillMaxHeight(0.4f),
                                                onDismiss = menuState::hide,
                                                onImportOnlinePlaylist = {
                                                    isImportingPlaylist = true
                                                },

                                                onAddToPlaylist = { playlistPreview ->
                                                    position =
                                                        playlistPreview.songCount.minus(1)
                                                            ?: 0
                                                    if (position > 0) position++ else position =
                                                        0

                                                    val playlistSize =
                                                        playlistPage?.songs?.size ?: 0

                                                    if ((playlistSize + playlistPreview.songCount) > 5000 && playlistPreview.playlist.isYoutubePlaylist && isYtSyncEnabled()) {
                                                        SmartMessage(
                                                            context.resources.getString(
                                                                R.string.yt_playlist_limited
                                                            ),
                                                            context = context,
                                                            type = PopupType.Error
                                                        )
                                                    } else if (!isYtSyncEnabled() || !playlistPreview.playlist.isYoutubePlaylist) {
                                                        playlistPage?.songs?.forEachIndexed { index, song ->
                                                            runCatching {
                                                                coroutineScope.launch(
                                                                    Dispatchers.IO
                                                                ) {
                                                                    Database.insert(song.asSong)
                                                                    Database.insert(
                                                                        SongPlaylistMap(
                                                                            songId = song.asMediaItem.mediaId,
                                                                            playlistId = playlistPreview.playlist.id,
                                                                            position = position + index
                                                                        ).default()
                                                                    )
                                                                }
                                                            }.onFailure {
                                                                Timber.e("Failed onAddToPlaylist in PlaylistSongListModern  ${it.stackTraceToString()}")
                                                            }
                                                        }
                                                    } else {
                                                        CoroutineScope(Dispatchers.IO).launch {
                                                            EnvironmentExt.addPlaylistToPlaylist(
                                                                cleanPrefix(
                                                                    playlistPreview.playlist.browseId
                                                                        ?: ""
                                                                ),
                                                                browseId.substringAfter("VL")

                                                            )
                                                        }
                                                    }
                                                    CoroutineScope(Dispatchers.Main).launch {
                                                        SmartMessage(
                                                            context.resources.getString(
                                                                R.string.done
                                                            ),
                                                            type = PopupType.Success,
                                                            context = context
                                                        )
                                                    }
                                                },
                                                onGoToPlaylist = {
                                                    navController.navigate("${NavRoutes.localPlaylist.name}/$it")
                                                },
                                                disableScrollingText = disableScrollingText
                                            )
                                        }
                                    },
                                    onLongClick = {
                                        SmartMessage(
                                            context.resources.getString(R.string.info_add_in_playlist),
                                            context = context
                                        )
                                    }
                                )
                                HeaderIconButton(
                                    icon = R.drawable.heart,
                                    enabled = playlistPage?.songs?.isNotEmpty() == true,
                                    color = colorPalette().text,
                                    onClick = {
                                        if (!isYtSyncEnabled()) {
                                            Database.asyncTransaction {
                                                playlistPage?.songs?.filter {
                                                    getLikedAt(it.asMediaItem.mediaId) in listOf(
                                                        -1L,
                                                        null
                                                    )
                                                }?.forEachIndexed { _, song ->
                                                    mediaItemSetLiked(song.asMediaItem)
                                                }
                                                SmartMessage(
                                                    context.resources.getString(R.string.done),
                                                    context = context
                                                )
                                            }
                                        } else {
                                            showYoutubeLikeConfirmDialog = true
                                        }
                                    },
                                    onLongClick = {
                                        SmartMessage(
                                            context.resources.getString(R.string.add_to_favorites),
                                            context = context
                                        )
                                    }
                                )

                                HeaderIconButton(
                                    icon = R.drawable.get_app,
                                    enabled = playlistPage?.songs?.isNotEmpty() == true,
                                    color = colorPalette().text,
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
                                    icon = R.drawable.export,
                                    enabled = playlistPage?.songs?.isNotEmpty() == true,
                                    color = colorPalette().text,
                                    onClick = {
                                        isExporting = true
                                    },
                                    onLongClick = {
                                        SmartMessage(
                                            context.resources.getString(R.string.export_playlist),
                                            context = context
                                        )
                                    }
                                )

                                // Aggiunge alla blacklist la playlist online corrente.
                                // Il browseId normalizzato è lo stesso identificatore
                                // usato dai filtri di Home e sezioni online.
                                HeaderIconButton(
                                    icon = R.drawable.ellipsis_horizontal,
                                    color = colorPalette().text,
                                    onClick = {
                                        menuState.display {
                                            Menu {
                                                MenuEntry(
                                                    icon = R.drawable.alert_circle,
                                                    text = stringResource(R.string.add_to_blacklist),
                                                    onClick = {
                                                        menuState.hide()
                                                        val onlinePlaylist = playlistPage?.playlist
                                                        if (onlinePlaylist != null)
                                                            insertOrUpdateBlacklist(onlinePlaylist)
                                                        else
                                                            localPlaylist?.let {
                                                                insertOrUpdateBlacklist(it)
                                                            }
                                                    }
                                                )
                                            }
                                        }
                                    },
                                    onLongClick = {
                                        SmartMessage(
                                            context.resources.getString(R.string.add_to_blacklist),
                                            context = context
                                        )
                                    }
                                )

                                if (isYtSyncEnabled()) {
                                    HeaderIconButton(
                                        icon = if (localPlaylist?.isYoutubePlaylist == true) R.drawable.bookmark else R.drawable.bookmark_outline,
                                        color = colorPalette().text,
                                        onClick = {
                                            val remoteId = browseId.substringAfter("VL")
                                            val wasLiked = localPlaylist?.isYoutubePlaylist == true

                                            if (wasLiked) {
                                                // Rimozione dalla libreria YT.
                                                if (isNetworkConnected) {
                                                    CoroutineScope(Dispatchers.IO).launch {
                                                        EnvironmentExt.removelikePlaylistOrAlbum(remoteId)
                                                            .onSuccess { YouTubeSyncQueue.clearPendingAlbum(remoteId) }
                                                            .onFailure { YouTubeSyncQueue.enqueueLikeAlbum(remoteId, false) }
                                                    }
                                                } else {
                                                    CoroutineScope(Dispatchers.IO).launch {
                                                        YouTubeSyncQueue.enqueueLikeAlbum(remoteId, false)
                                                    }
                                                }
                                                Database.asyncTransaction {
                                                    Database.playlistWithBrowseId(remoteId)
                                                        ?.let { delete(it) }
                                                }
                                            } else {
                                                // Salvataggio nella libreria YT.
                                                if (isNetworkConnected) {
                                                    CoroutineScope(Dispatchers.IO).launch {
                                                        EnvironmentExt.likePlaylistOrAlbum(remoteId)
                                                            .onSuccess { YouTubeSyncQueue.clearPendingAlbum(remoteId) }
                                                            .onFailure { YouTubeSyncQueue.enqueueLikeAlbum(remoteId, true) }
                                                    }
                                                } else {
                                                    CoroutineScope(Dispatchers.IO).launch {
                                                        YouTubeSyncQueue.enqueueLikeAlbum(remoteId, true)
                                                    }
                                                }
                                                Database.asyncTransaction {
                                                    val existing = playlistWithBrowseId(remoteId)
                                                    if (existing != null) {
                                                        // Playlist già presente in locale (ad es.
                                                        // convertita in locale con "Unlink"): la
                                                        // ricolleghiamo invece di duplicarla.
                                                        update(existing.copy(isYoutubePlaylist = true))
                                                    } else {
                                                        val playlistId = insert(
                                                            Playlist(
                                                                name = (playlistPage?.playlist?.title
                                                                    ?: ""),
                                                                browseId = remoteId,
                                                                isYoutubePlaylist = true,
                                                                isEditable = false
                                                            )
                                                        )

                                                        playlistPage?.songs
                                                            ?.map(Environment.SongItem::asMediaItem)
                                                            ?.onEach { Database.insertMediaItem(it) }
                                                            ?.mapIndexed { index, mediaItem ->
                                                                SongPlaylistMap(
                                                                    songId = mediaItem.mediaId,
                                                                    playlistId = playlistId,
                                                                    position = index
                                                                ).default()
                                                            }
                                                            ?.onEach { Database.insert(it) }
                                                    }
                                                }
                                            }

                                            SmartMessage(
                                                context.resources.getString(
                                                    if (isNetworkConnected) R.string.done
                                                    else R.string.sync_queued_offline
                                                ),
                                                context = context
                                            )
                                            saveCheck = !saveCheck
                                        },
                                        onLongClick = {
                                            SmartMessage(
                                                context.resources.getString(R.string.save_youtube_library),
                                                context = context
                                            )
                                        }
                                    )
                                }


                                /*
                            HeaderIconButton(
                                icon = R.drawable.share_social,
                                color = colorPalette().text,
                                onClick = {
                                    (playlistPage?.url ?: "https://music.youtube.com/playlist?list=${browseId.removePrefix("VL")}").let { url ->
                                        val sendIntent = Intent().apply {
                                            action = Intent.ACTION_SEND
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, url)
                                        }

                                        context.startActivity(Intent.createChooser(sendIntent, null))
                                    }
                                }
                            )
                             */

                            } else {
                                BasicText(
                                    text = stringResource(R.string.info_wait_it_may_take_a_few_minutes),
                                    style = typography().xxs.medium,
                                    maxLines = 1
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier
                                .padding(all = 10.dp)
                                .fillMaxWidth()
                        ) {
                            AnimatedVisibility(visible = searching) {
                                val focusRequester = remember { FocusRequester() }
                                val focusManager = LocalFocusManager.current
                                val keyboardController = LocalSoftwareKeyboardController.current

                                LaunchedEffect(searching) {
                                    focusRequester.requestFocus()
                                }

                                BasicTextField(
                                    value = filter ?: "",
                                    onValueChange = { filter = it },
                                    textStyle = typography().xs.semiBold,
                                    singleLine = true,
                                    maxLines = 1,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = {
                                        if (filter.isNullOrBlank()) filter = ""
                                        focusManager.clearFocus()
                                    }),
                                    cursorBrush = SolidColor(colorPalette().text),
                                    decorationBox = { innerTextField ->
                                        Box(
                                            contentAlignment = Alignment.CenterStart,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(horizontal = 10.dp)
                                        ) {
                                            IconButton(
                                                onClick = {},
                                                icon = R.drawable.search,
                                                color = colorPalette().favoritesIcon,
                                                modifier = Modifier
                                                    .align(Alignment.CenterStart)
                                                    .size(16.dp)
                                            )
                                        }
                                        Box(
                                            contentAlignment = Alignment.CenterStart,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(horizontal = 30.dp)
                                        ) {
                                            androidx.compose.animation.AnimatedVisibility(
                                                visible = filter?.isEmpty() ?: true,
                                                enter = fadeIn(tween(100)),
                                                exit = fadeOut(tween(100)),
                                            ) {
                                                BasicText(
                                                    text = stringResource(R.string.search),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    style = typography().xs.semiBold.secondary.copy(
                                                        color = colorPalette().textDisabled
                                                    )
                                                )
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
                                                    filter = null
                                                    searching = false
                                                }
                                            }
                                        }
                                )
                            }
                        }
                    }

                    playlistPage?.description?.let { description ->
                        item(
                            key = "playlistInfo"
                        ) {

                            val attributionsIndex = description.lastIndexOf("\n\nFrom Wikipedia")

                            BasicText(
                                text = stringResource(R.string.information),
                                style = typography().m.semiBold.align(TextAlign.Start),
                                modifier = sectionTextModifier
                                    .fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier
                                    //.padding(top = 16.dp)
                                    .padding(vertical = 16.dp, horizontal = 8.dp)
                                //.padding(endPaddingValues)
                                //.padding(end = Dimensions.bottomSpacer)
                            ) {
                                IconButton(
                                    icon = R.drawable.translate,
                                    color = if (translateEnabled == true) colorPalette()
                                        .text else colorPalette()
                                        .textDisabled,
                                    enabled = true,
                                    onClick = {},
                                    modifier = Modifier
                                        .padding(all = 8.dp)
                                        .size(18.dp)
                                        .tvFocusRing(focusedScale = 1f)
                                        .combinedClickable(
                                            onClick = {
                                                translateEnabled = !translateEnabled
                                            },
                                            onLongClick = {
                                                SmartMessage(
                                                    context.resources.getString(R.string.info_translation),
                                                    context = context
                                                )
                                            }
                                        )
                                )
                                BasicText(
                                    text = "“",
                                    style = typography().xxl.semiBold,
                                    modifier = Modifier
                                        .offset(y = (-8).dp)
                                        .align(Alignment.Top)
                                )

                                var translatedText by remember { mutableStateOf("") }
                                val nonTranslatedText by remember {
                                    mutableStateOf(
                                        if (attributionsIndex == -1) {
                                            description
                                        } else {
                                            description.substring(0, attributionsIndex)
                                        }
                                    )
                                }


                                if (translateEnabled == true) {
                                    LaunchedEffect(Unit) {
                                        val result = withContext(Dispatchers.IO) {
                                            try {
                                                translator.translate(
                                                    nonTranslatedText,
                                                    languageDestination,
                                                    Language.AUTO
                                                ).translatedText
                                            } catch (e: Exception) {
                                                e.printStackTrace()
                                            }
                                        }
                                        translatedText =
                                            if (result.toString() == "kotlin.Unit") "" else result.toString()
                                    }
                                } else translatedText = nonTranslatedText

                                BasicText(
                                    text = translatedText,
                                    style = typography().xxs.secondary.align(TextAlign.Justify),
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp)
                                        .weight(1f)
                                )

                                BasicText(
                                    text = "„",
                                    style = typography().xxl.semiBold,
                                    modifier = Modifier
                                        .offset(y = 4.dp)
                                        .align(Alignment.Bottom)
                                )
                            }

                            if (attributionsIndex != -1) {
                                BasicText(
                                    text = stringResource(R.string.from_wikipedia_cca),
                                    style = typography().xxs.color(
                                        colorPalette()
                                            .textDisabled
                                    ).align(
                                        TextAlign.Start
                                    ),
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp)
                                        .padding(bottom = 16.dp)
                                    //.padding(endPaddingValues)
                                )
                            }

                        }
                    }

                    itemsIndexed(items = playlistPage?.songs ?: emptyList()) { index, song ->

                        val isLocal by remember { derivedStateOf { song.asMediaItem.isLocal } }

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
                            //var forceRecompose by remember { mutableStateOf(false) }
                            SongItem(
                                song = song,
                                thumbnailSizePx = songThumbnailSizePx,
                                thumbnailSizeDp = songThumbnailSizeDp,
                                modifier = Modifier
                                    .tvFocusRing(focusedScale = 1f)
                                    .combinedClickable(
                                        onLongClick = {
                                            menuState.display {
                                                NonQueuedMediaItemMenu(
                                                    navController = navController,
                                                    onDismiss = {
                                                        menuState.hide()
                                                        //forceRecompose = true
                                                    },
                                                    mediaItem = song.asMediaItem,
                                                    onInfo = {
                                                        navController.navigate("${NavRoutes.videoOrSongInfo.name}/${song.key}")
                                                    },
                                                    disableScrollingText = disableScrollingText,
                                                )
                                            };
                                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onClick = {
                                            searching = false
                                            filter = null
                                            playlistPage?.songs
                                                ?.map(Environment.SongItem::asMediaItem)
                                                ?.let { mediaItems ->
                                                    binder?.stopRadio()
                                                    binder?.hybridPlayer?.forcePlayAtIndex(
                                                        mediaItems,
                                                        mediaItems.indexOf(song.asMediaItem)
                                                    )
                                                }

                                        }
                                    ),
                            )
                        }
                    }

                    item(
                        key = "footer",
                        contentType = 0,
                    ) {
                        Spacer(modifier = Modifier.height(Dimensions.bottomSpacer))
                    }

                    if (playlistPage == null) {
                        item(key = "loading") {
                            Loader()
//                            ShimmerHost(
//                                modifier = Modifier
//                                    .fillParentMaxSize()
//                            ) {
//                                repeat(4) {
//                                    SongItemPlaceholder(thumbnailSizeDp = songThumbnailSizeDp)
//                                }
//                            }
                        }
                    }
                }
            }

            val showFloatingIcon = appSettings.showFloatingIcon
            if( UiType.ViMusic.isCurrent() && showFloatingIcon )
            FloatingActionsContainerWithScrollToTop(
                lazyListState = lazyListState,
                iconId = R.drawable.shuffle,
                onClick = {
                        binder?.stopRadio()
                        playlistPage?.songs?.shuffled()
                            ?.map(Environment.SongItem::asMediaItem)
                            ?.let {
                                binder?.hybridPlayer?.forcePlayFromBeginning(
                                    it
                                )
                            }

                }
            )


        }
    }
}
