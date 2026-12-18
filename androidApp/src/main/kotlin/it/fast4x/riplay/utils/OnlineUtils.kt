package it.fast4x.riplay.utils

import it.fast4x.riplay.data.update
import it.fast4x.riplay.data.insert
import android.content.Context
import androidx.annotation.OptIn
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.navigation.compose.rememberNavController
import it.fast4x.environment.EnvironmentExt
import it.fast4x.environment.models.VideoInfo
import it.fast4x.environment.models.bodies.BrowseBody
import it.fast4x.environment.models.bodies.ContinuationBody
import it.fast4x.environment.models.bodies.NextBody
import it.fast4x.environment.models.bodies.SearchBody
import it.fast4x.environment.requests.artistPage
import it.fast4x.environment.requests.nextPage
import it.fast4x.environment.requests.searchPage
import it.fast4x.environment.utils.fromMusicShelfRenderer
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.LocalSelectedQueue
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.MODIFIED_PREFIX
import it.fast4x.riplay.enums.ContentType
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.data.models.Album
import it.fast4x.riplay.data.models.Artist
import it.fast4x.riplay.data.models.SongAlbumMap
import it.fast4x.riplay.data.models.defaultQueue
import it.fast4x.riplay.services.playback.PlayerService
import it.fast4x.riplay.ui.components.LocalGlobalSheetState
import it.fast4x.riplay.ui.components.SwipeablePlaylistItem
import it.fast4x.riplay.extensions.smoothloader.Loader
import it.fast4x.riplay.ui.components.themed.Menu
import it.fast4x.riplay.ui.components.themed.MenuEntry
import it.fast4x.riplay.ui.components.themed.NonQueuedMediaItemMenu
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.components.themed.Title
import it.fast4x.riplay.ui.components.themed.Title2Actions
import it.fast4x.riplay.ui.items.SongItem
import it.fast4x.riplay.ui.items.VideoItem
import it.fast4x.riplay.ui.items.VideoItemPlaceholder
import it.fast4x.riplay.ui.screens.search.common.ItemsPage
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.px
import it.fast4x.riplay.ui.styling.secondary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import timber.log.Timber
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import it.fast4x.environment.Environment
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.enums.PlayerType
import it.fast4x.riplay.extensions.musicbrainz.repository.ArtistRepository
import it.fast4x.riplay.ui.components.CustomModalBottomSheet
import it.fast4x.riplay.ui.items.AlbumItem
import it.fast4x.riplay.ui.items.ArtistItem
import kotlinx.serialization.ExperimentalSerializationApi

@UnstableApi
data class OnlineRadio (
    private val videoId: String? = null,
    private var playlistId: String? = null,
    private var playlistSetVideoId: String? = null,
    private var parameters: String? = null,
    private val isDiscoverEnabled: Boolean = false,
    private val context: Context,
    private val binder: PlayerService.Binder? = null,
    private val coroutineScope: CoroutineScope
) {
    private var nextContinuation: String? = null

    suspend fun process(): List<MediaItem> {
        var mediaItems: List<MediaItem>? = null

        nextContinuation = withContext(Dispatchers.IO) {
            val continuation = nextContinuation

            if (continuation == null) {
                Environment.nextPage(
                    NextBody(
                        videoId = videoId,
                        playlistId = playlistId,
                        params = parameters,
                        playlistSetVideoId = playlistSetVideoId
                    )
                )?.map { nextResult ->
                    playlistId = nextResult.playlistId
                    parameters = nextResult.params
                    playlistSetVideoId = nextResult.playlistSetVideoId

                    nextResult.itemsPage
                }
            } else {
                Environment.nextPage(ContinuationBody(continuation = continuation))
            }?.getOrNull()?.let { songsPage ->
                mediaItems = songsPage.items?.map(Environment.SongItem::asMediaItem)
                    ?.map { it.asRelated }
                songsPage.continuation?.takeUnless { nextContinuation == it }
            }

        }
            //coroutineScope.launch(Dispatchers.Main) {

        fun songsInQueue(mediaId: String): String? {
            var mediaIdFound = false
            runBlocking {
                withContext(Dispatchers.Main) {
                    for (i in 0 until (binder?.hybridPlayer?.mediaItemCount ?: 0) - 1) {
                        if (mediaId == binder?.hybridPlayer?.getMediaItemAt(i)?.mediaId) {
                            mediaIdFound = true
                            return@withContext
                        }
                    }
                }
            }
            if(mediaIdFound){
                return mediaId
            }
            return null
        }


            if (isDiscoverEnabled) {
                var listMediaItems = mutableListOf<MediaItem>()
                withContext(Dispatchers.IO) {
                    mediaItems?.forEach {
                        val songInPlaylist = Database.songUsedInPlaylists(it.mediaId)
                        val sIQ = songsInQueue(it.mediaId)
                        if (songInPlaylist == 0 && (it.mediaId != sIQ)) {
                            listMediaItems.add(it)
                        }
                    }
                }

                SmartMessage(
                    context.resources.getString(R.string.discover_has_been_applied_to_radio).format(
                        mediaItems?.size?.minus(listMediaItems.size) ?: 0
                    ), PopupType.Success, context = context
                )

                mediaItems = listMediaItems
            }

        withContext(Dispatchers.IO) {
            mediaItems = mediaItems?.distinct()
        }

        return mediaItems ?: emptyList()
    }
}

@ExperimentalAnimationApi
@ExperimentalTextApi
@ExperimentalFoundationApi
@ExperimentalSerializationApi
@UnstableApi
@Composable
fun SearchOnlineEntity (
    navController: NavController,
    showSheet: Boolean,
    onDismiss: (Boolean) -> Unit,
    query: String,
    filter: Environment.SearchFilter = Environment.SearchFilter.Video,
    disableScrollingText: Boolean
) {
    val binder = LocalPlayerServiceBinder.current
    val menuState = LocalGlobalSheetState.current
    val hapticFeedback = LocalHapticFeedback.current
    val selectedQueue = LocalSelectedQueue.current
    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val thumbnailHeightDp = 72.dp
    val thumbnailWidthDp = 128.dp
    val songThumbnailSizeDp = Dimensions.thumbnails.song
    val songThumbnailSizePx = songThumbnailSizeDp.px
    val emptyItemsText = stringResource(R.string.no_results_found)
    val headerContent: @Composable (textButton: (@Composable () -> Unit)?) -> Unit = {}
    val playerType = appearanceSettings.playerType
    val thumbnailRoundness = appearanceSettings.thumbnailRoundness

    var filterContentType by remember { mutableStateOf(it.fast4x.riplay.enums.ContentType.Official) }

    CustomModalBottomSheet(
        showSheet = showSheet,
        onDismissRequest = { onDismiss(false) },
        containerColor = if (playerType == PlayerType.Modern) Color.Transparent else colorPalette().background2,
        contentColor = if (playerType == PlayerType.Modern) Color.Transparent else colorPalette().background2,
        modifier = Modifier
            .fillMaxWidth(),
        dragHandle = {
            Surface(
                modifier = Modifier.padding(vertical = 0.dp),
                color = colorPalette().background0,
                shape = thumbnailShape()
            ) {}
        },
        shape = thumbnailRoundness.shape()
    ) {

        Box(
            modifier = Modifier
                .background(colorPalette().background0)
                .fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .systemBarsPadding(),

                ) {
                Title(
                    title = stringResource(
                        id = when (filter) {
                            Environment.SearchFilter.Video -> R.string.videos
                            Environment.SearchFilter.Song -> R.string.songs
                            Environment.SearchFilter.Artist -> R.string.artists
                            Environment.SearchFilter.Album -> R.string.albums
                            Environment.SearchFilter.Podcast -> R.string.podcasts
                            else -> R.string.videos
                        }
                    ),
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                Column(
                    modifier = Modifier.background(colorPalette().accent.copy(alpha = 0.15f))
                ) {
                    Title2Actions(
                        title = "Filter content type",
                        onClick1 = {
                            menuState.display {
                                Menu {
                                    ContentType.entries.forEach {
                                        MenuEntry(
                                            icon = it.icon,
                                            text = it.textName,
                                            onClick = {
                                                filterContentType = it
                                                menuState.hide()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    )
                    BasicText(
                        text = when (filterContentType) {
                            ContentType.All -> ContentType.All.textName
                            ContentType.Official -> ContentType.Official.textName
                            ContentType.UserGenerated -> ContentType.UserGenerated.textName

                        },
                        style = typography().xxs.secondary,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 8.dp)
                    )
                }

                ItemsPage(
                    tag = "searchYTEntity/$query/entities",
                    itemsPageProvider = { continuation ->
                        if (continuation == null) {
                            Environment.searchPage(
                                body = SearchBody(
                                    query = query,
                                    params = filter.value
                                ),
                                fromMusicShelfRendererContent = when (filter) {
                                    Environment.SearchFilter.Video -> Environment.VideoItem::fromMusicShelfRenderer
                                    Environment.SearchFilter.Song -> Environment.SongItem::fromMusicShelfRenderer
                                    Environment.SearchFilter.Artist -> Environment.ArtistItem::fromMusicShelfRenderer
                                    Environment.SearchFilter.Album -> Environment.AlbumItem::fromMusicShelfRenderer
                                    else -> Environment.SongItem::fromMusicShelfRenderer
                                }
//                                fromMusicShelfRendererContent = if (filter == Environment.SearchFilter.Video) Environment.VideoItem::fromMusicShelfRenderer
//                                else Environment.SongItem::fromMusicShelfRenderer
                            )
                        } else {
                            Environment.searchPage(
                                body = ContinuationBody(continuation = continuation),
                                fromMusicShelfRendererContent = when (filter) {
                                    Environment.SearchFilter.Video -> Environment.VideoItem::fromMusicShelfRenderer
                                    Environment.SearchFilter.Song -> Environment.SongItem::fromMusicShelfRenderer
                                    Environment.SearchFilter.Artist -> Environment.ArtistItem::fromMusicShelfRenderer
                                    Environment.SearchFilter.Album -> Environment.AlbumItem::fromMusicShelfRenderer
                                    else -> Environment.SongItem::fromMusicShelfRenderer
                                }
                            )
                        }
                    },
                    emptyItemsText = emptyItemsText,
                    headerContent = headerContent,
                    itemContent = { media ->
                        if (media is Environment.VideoItem || media is Environment.SongItem) {
                            SwipeablePlaylistItem(
                                mediaItem = when (media) {
                                    is Environment.VideoItem -> media.asMediaItem
                                    is Environment.SongItem -> media.asMediaItem
                                },
                                onPlayNext = {
                                    binder?.hybridPlayer?.addNext(
                                        when (media) {
                                            is Environment.VideoItem -> media.asMediaItem
                                            is Environment.SongItem -> media.asMediaItem
                                        },
                                        queue = selectedQueue ?: defaultQueue()
                                    )
                                },
                                onEnqueue = {
                                    binder?.hybridPlayer?.enqueue(
                                        when (media) {
                                            is Environment.VideoItem -> media.asMediaItem
                                            is Environment.SongItem -> media.asMediaItem
                                        }, queue = it
                                    )
                                }
                            ) {
                                if (media is Environment.VideoItem) {
                                    VideoItem(
                                        video = media,
                                        thumbnailWidthDp = thumbnailWidthDp,
                                        thumbnailHeightDp = thumbnailHeightDp,
                                        modifier = Modifier
                                            .combinedClickable(
                                                onLongClick = {
                                                    menuState.display {
                                                        NonQueuedMediaItemMenu(
                                                            navController = rememberNavController(),
                                                            onDismiss = menuState::hide,
                                                            mediaItem = media.asMediaItem,
                                                            disableScrollingText = disableScrollingText,
                                                        )
                                                    };
                                                    hapticFeedback.performHapticFeedback(
                                                        HapticFeedbackType.LongPress
                                                    )
                                                },
                                                onClick = {
                                                    binder?.hybridPlayer?.forcePlay(
                                                        media.asMediaItem,
                                                        true
                                                    )
                                                    onDismiss(true)
                                                }
                                            ),
                                        disableScrollingText = disableScrollingText
                                    )
                                }
                                if (media is Environment.SongItem) {
                                    SongItem(
                                        song = media,
                                        thumbnailSizePx = songThumbnailSizePx,
                                        thumbnailSizeDp = songThumbnailSizeDp,
                                        //disableScrollingText = disableScrollingText,
                                        //isNowPlaying = false,
                                        modifier = Modifier
                                            .combinedClickable(
                                                onLongClick = {
                                                    menuState.display {
                                                        NonQueuedMediaItemMenu(
                                                            navController = rememberNavController(),
                                                            onDismiss = menuState::hide,
                                                            mediaItem = media.asMediaItem,
                                                            disableScrollingText = disableScrollingText,
                                                        )
                                                    };
                                                    hapticFeedback.performHapticFeedback(
                                                        HapticFeedbackType.LongPress
                                                    )
                                                },
                                                onClick = {
                                                    //binder?.stopRadio()
                                                    binder?.hybridPlayer?.forcePlay(
                                                        media.asMediaItem,
                                                        true
                                                    )
                                                    //binder?.setupRadio(media.info?.endpoint)
                                                    onDismiss(false)
                                                }
                                            )
                                    )
                                }
                            }
                        }
                        if (media is Environment.ArtistItem) {
                            ArtistItem(
                                artist = media,
                                thumbnailSizePx = songThumbnailSizePx,
                                thumbnailSizeDp = songThumbnailSizeDp,
                                disableScrollingText = disableScrollingText,
                                isYoutubeArtist = true,
                                modifier = Modifier.clickable(onClick = {
                                    navController.navigate("${NavRoutes.artist.name}/${media.key}")
                                })
                            )
                        }
                        if (media is Environment.AlbumItem) {
                            AlbumItem(
                                album = media,
                                thumbnailSizePx = songThumbnailSizePx,
                                thumbnailSizeDp = songThumbnailSizeDp,
                                disableScrollingText = disableScrollingText,
                                isYoutubeAlbum = true,
                                modifier = Modifier.clickable(onClick = {
                                    navController.navigate("${NavRoutes.album.name}/${media.key}")
                                })
                            )
                        }

                    },
                    itemPlaceholderContent = {
                        VideoItemPlaceholder(
                            thumbnailHeightDp = thumbnailHeightDp,
                            thumbnailWidthDp = thumbnailWidthDp
                        )
                    },
                    filterContentType = filterContentType
                )
            }
        }
    }
}



@ExperimentalSerializationApi
suspend fun updateOnlineArtist(browseId: String) {

    val currentArtist = Database.artist(browseId).first()

    val needsUpdate = currentArtist?.thumbnailUrl == null || currentArtist.thumbnailUrl == "null"

    if (needsUpdate) {
        withContext(Dispatchers.IO) {

            Environment.artistPage(BrowseBody(browseId = browseId))
                ?.onSuccess { page ->
                    val artist = Artist(
                        id = browseId,
                        youtubeChannelId = browseId,
                        name = page.name,
                        thumbnailUrl = page.thumbnail?.url,
                        timestamp = System.currentTimeMillis(),
                        bookmarkedAt = currentArtist?.bookmarkedAt
                    )
                    ArtistRepository().upsertSmart(artist)
                    /*
                    Database.upsert(
                        Artist(
                            id = browseId,
                            name = page.name,
                            thumbnailUrl = page.thumbnail?.url,
                            timestamp = System.currentTimeMillis(),
                            bookmarkedAt = currentArtist?.bookmarkedAt
                        )
                    )

                     */
                }
        }
    }
}

@ExperimentalSerializationApi
@OptIn(UnstableApi::class)
suspend fun updateOnlineAlbum(albumId: String) {
    val currentAlbum = Database.album(albumId).first()
    val needsUpdate = currentAlbum?.thumbnailUrl == null || currentAlbum.thumbnailUrl == "null"

    if (needsUpdate) {
        withContext(Dispatchers.IO) {
            EnvironmentExt.getAlbum(albumId)
                .onSuccess { currentAlbumPage ->
                    Database.upsert(
                            Album(
                                id = albumId,
                                title = currentAlbum?.title ?: currentAlbumPage.album.title,
                                thumbnailUrl = if (currentAlbum?.thumbnailUrl?.startsWith(
                                        MODIFIED_PREFIX
                                    ) == true
                                ) currentAlbum.thumbnailUrl else currentAlbumPage.album.thumbnail?.url,
                                year = currentAlbumPage.album.year,
                                authorsText = if (currentAlbum?.authorsText?.startsWith(
                                        MODIFIED_PREFIX
                                    ) == true
                                ) currentAlbum.authorsText else currentAlbumPage.album.authors
                                    ?.joinToString(", ") { it.name ?: "" },
                                shareUrl = currentAlbumPage.url,
                                timestamp = System.currentTimeMillis(),
                                bookmarkedAt = currentAlbum?.bookmarkedAt,
                                isYoutubeAlbum = currentAlbum?.isYoutubeAlbum == true
                            ),
                            currentAlbumPage
                                .songs.distinct()
                                .map(Environment.SongItem::asMediaItem)
                                .onEach(Database::insert)
                                .mapIndexed { position, mediaItem ->
                                    SongAlbumMap(
                                        songId = mediaItem.mediaId,
                                        albumId = albumId,
                                        position = position
                                    )
                                }

                    )
                }
        }
    }
}


@ExperimentalSerializationApi
@UnstableApi
@Composable
fun ShowVideoOrSongInfo(
    videoId: String,
) {
    if (videoId.isBlank()) return

    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    // Stato per gestire caricamento e dati
    var info by remember { mutableStateOf<VideoInfo?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(videoId) {
        isLoading = true
        info = EnvironmentExt.getVideOrSongInfo(videoId).getOrNull()
        isLoading = false
        Timber.d("ShowVideoOrSongInfo: ${info?.authorThumbnail}")
    }

    val subscribers = info?.subscribers ?: "-"
    val views = info?.viewCount?.toInt()?.let { numberFormatter(it) } ?: "-"
    val likes = info?.like?.toInt()?.let { numberFormatter(it) } ?: "-"
    val dislikes = info?.dislike?.toInt()?.let { numberFormatter(it) } ?: "-"
    val statsText = listOf(
        "${stringResource(R.string.subscribers)}: $subscribers",
        "${stringResource(R.string.views)}: $views",
        "${stringResource(R.string.likes)}: $likes",
        "${stringResource(R.string.dislikes)}: $dislikes"
    ).joinToString("\n")
    val allInfoText = listOf(
        "${stringResource(R.string.title)}: ${info?.title ?: ""}",
        "${stringResource(R.string.artists)}: ${info?.author ?: ""}",
        statsText,
        "${stringResource(R.string.description)}:\n${info?.description ?: ""}"
    ).joinToString("\n")

    LazyColumn(
        state = rememberLazyListState(),
        modifier = Modifier
            .background(colorPalette().background0)
            .fillMaxSize(),
        contentPadding = PaddingValues(
            top = 16.dp,
            start = 16.dp,
            end = 16.dp,
            bottom = 16.dp
        )
    ) {
        // Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 24.dp)
            ) {
                Text(
                    text = stringResource(R.string.information),
                    style = typography().l,
                    color = colorPalette().text,
                    modifier = Modifier.weight(1f)
                )

                if (!isLoading && info != null) {
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(allInfoText))
                            SmartMessage(
                                message = context.getString(R.string.value_copied),
                                context = context
                            )
                        }
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.copy),
                            contentDescription = stringResource(R.string.copy_all),
                            tint = colorPalette().text
                        )
                    }
                }

                IconButton(onClick = {}) {
                    Icon(
                        painter = painterResource(R.drawable.chevron_down),
                        contentDescription = null,
                        tint = colorPalette().text
                    )
                }
            }
        }

        if (isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(64.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Loader()
                }
            }
        } else if (info != null) {

            item {
                InfoSection(
                    title = stringResource(R.string.title),
                    copyText = info?.title
                ) {
                    Text(
                        text = info?.title ?: "",
                        style = typography().xs,
                        color = colorPalette().text
                    )
                }
            }


            item {
                InfoSection(
                    title = stringResource(R.string.artists),
                    copyText = info?.author
                ) {
                    Text(
                        text = info?.author ?: "",
                        style = typography().xs,
                        color = colorPalette().text
                    )
                }
            }


            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    shape = getRoundnessShape(),
                    colors = CardDefaults.cardColors(
                        containerColor = colorPalette().accent.copy(alpha = 0.2f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(statsText))
                                    SmartMessage(
                                        message = context.getString(R.string.value_copied),
                                        context = context
                                    )
                                }
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.copy),
                                    contentDescription = stringResource(R.string.copy),
                                    tint = colorPalette().accent
                                )
                            }
                        }
                        SelectionContainer {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                StatItem(
                                    label = stringResource(R.string.subscribers),
                                    value = subscribers
                                )
                                StatItem(
                                    label = stringResource(R.string.views),
                                    value = views
                                )
                                StatItem(
                                    label = stringResource(R.string.likes),
                                    value = likes
                                )
                                StatItem(
                                    label = stringResource(R.string.dislikes),
                                    value = dislikes
                                )
                            }
                        }
                    }
                }
            }


            item {
                InfoSection(
                    title = stringResource(R.string.description),
                    copyText = info?.description
                ) {
                    Text(
                        text = info?.description ?: "",
                        style = typography().xs,
                        color = colorPalette().text
                    )
                }
            }
        } else {

            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.no_results_found),
                        style = typography().m,
                        color = colorPalette().red
                    )
                }
            }
        }
    }
}


@Composable
private fun InfoSection(
    title: String,
    modifier: Modifier = Modifier,
    copyText: String? = null,
    content: @Composable () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    Column(
        modifier = modifier.padding(vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
        ) {
            Text(
                text = title,
                style = typography().m,
                color = colorPalette().accent,
                modifier = Modifier.weight(1f)
            )
            if (!copyText.isNullOrBlank()) {
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(copyText))
                        SmartMessage(
                            message = context.getString(R.string.value_copied),
                            context = context
                        )
                    }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.copy),
                        contentDescription = stringResource(R.string.copy),
                        tint = colorPalette().accent
                    )
                }
            }
        }
        SelectionContainer {
            content()
        }
        HorizontalDivider(
            modifier = Modifier.padding(top = 12.dp),
            color = colorPalette().accent.copy(alpha = 0.2f)
        )
    }
}

@Composable
private fun StatItem(
    label: String,
    value: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 4.dp)
    ) {
        Text(
            text = value,
            style = typography().xxs,
            color = colorPalette().text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = typography().xxs,
            color = colorPalette().text,
        )
    }
}
