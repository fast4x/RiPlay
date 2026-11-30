package it.fast4x.riplay.ui.items

import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import it.fast4x.environment.Environment
import it.fast4x.riplay.Dependencies
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.LocalUnplayableTracks
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.enums.ColorPaletteName
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.utils.thumbnailShape
import it.fast4x.riplay.utils.typography
import it.fast4x.riplay.ui.components.LocalGlobalSheetState
import it.fast4x.riplay.ui.components.themed.AddToPlaylistPlayerMenu
import it.fast4x.riplay.ui.components.themed.AiArtistBadge
import it.fast4x.riplay.ui.components.themed.HeaderIconButton
import it.fast4x.riplay.ui.components.themed.IconButton
import it.fast4x.riplay.ui.components.themed.NowPlayingSongIndicator
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.components.themed.TextPlaceholder
import it.fast4x.riplay.ui.styling.LocalAppearance
import it.fast4x.riplay.ui.styling.favoritesIcon
import it.fast4x.riplay.ui.styling.favoritesOverlay
import it.fast4x.riplay.ui.styling.shimmer
import it.fast4x.riplay.utils.asMediaItem
import it.fast4x.riplay.utils.applyIf
import it.fast4x.riplay.utils.getLikeState
import it.fast4x.riplay.utils.isExplicit
import it.fast4x.riplay.utils.isVideo
import it.fast4x.riplay.ui.styling.medium
import it.fast4x.riplay.ui.styling.secondary
import it.fast4x.riplay.ui.styling.semiBold
import it.fast4x.riplay.utils.shimmerEffect
import it.fast4x.riplay.commonutils.toThumbnail
import it.fast4x.riplay.musicvault.MusicVaultButton
import it.fast4x.riplay.utils.asSong
import it.fast4x.riplay.utils.getRoundnessShape
import it.fast4x.riplay.utils.isDeezerTrack
import it.fast4x.riplay.utils.isExclusivelyLocal
import it.fast4x.riplay.utils.isLocal
import it.fast4x.riplay.utils.isRelated
import it.fast4x.riplay.utils.isSpotifyTrack
import it.fast4x.riplay.utils.isWebDav
import it.fast4x.riplay.utils.matchSong
import kotlinx.coroutines.launch
import kotlinx.serialization.ExperimentalSerializationApi


@UnstableApi
@Composable
fun SongItem(
    song: Environment.SongItem,
    thumbnailSizePx: Int,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    thumbnailContent: (@Composable BoxScope.() -> Unit)? = null,
) {
    val mediaItem = song.asMediaItem
    //Timber.d("SongItem: ${mediaItem.asSong}")
    SongItem(
        thumbnailUrl = song.thumbnail?.size(thumbnailSizePx),
        thumbnailSizeDp = thumbnailSizeDp,
        modifier = modifier,
        mediaItem = mediaItem,
        onThumbnailContent = thumbnailContent,
    )
}

@UnstableApi
@Composable
fun SongItem(
    song: MediaItem,
    thumbnailSizeDp: Dp,
    thumbnailSizePx: Int,
    modifier: Modifier = Modifier,
    onThumbnailContent: (@Composable BoxScope.() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    isRecommended: Boolean = false,
) {
    SongItem(
        thumbnailUrl = song.mediaMetadata.artworkUri.toString().toThumbnail(thumbnailSizePx)?.toString(),
        thumbnailSizeDp = thumbnailSizeDp,
        onThumbnailContent = onThumbnailContent,
        trailingContent = trailingContent,
        modifier = modifier,
        isRecommended = isRecommended,
        mediaItem = song,
    )
}

@UnstableApi
@Composable
fun SongItem(
    song: Song,
    thumbnailSizePx: Int,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    onThumbnailContent: (@Composable BoxScope.() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    SongItem(
        thumbnailUrl = song.thumbnailUrl?.toThumbnail(thumbnailSizePx),
        thumbnailSizeDp = thumbnailSizeDp,
        onThumbnailContent = onThumbnailContent,
        trailingContent = trailingContent,
        modifier = modifier,
        mediaItem = song.asMediaItem,
    )
}

@OptIn(ExperimentalSerializationApi::class)
@UnstableApi
@Composable
fun SongItem(
    thumbnailUrl: String?,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    onThumbnailContent: (@Composable BoxScope.() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    isRecommended: Boolean = false,
    mediaItem: MediaItem,
) {
    val binder = LocalPlayerServiceBinder.current
    val player = remember(binder) { binder?.hybridPlayer }
    val context = LocalContext.current

    val shape = thumbnailShape()

    val imageRequest = remember(thumbnailUrl) {
        ImageRequest.Builder(context)
            .data(thumbnailUrl)
            .crossfade(true)
            .build()
    }

    val thumbnailContent: @Composable BoxScope.() -> Unit = remember(
        imageRequest, shape, onThumbnailContent, player, mediaItem.mediaId
    ) {
        {
            AsyncImage(
                model = imageRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .clip(shape)
                    .fillMaxSize()
            )
            onThumbnailContent?.invoke(this)
            NowPlayingSongIndicator(
                mediaId = mediaItem.mediaId,
                player = player
            )
        }
    }

    SongItem(
        thumbnailSizeDp = thumbnailSizeDp,
        thumbnailContent = thumbnailContent,
        modifier = modifier,
        trailingContent = trailingContent,
        isRecommended = isRecommended,
        mediaItem = mediaItem,
    )
}

/*
@OptIn(ExperimentalSerializationApi::class)
@UnstableApi
@Composable
fun SongItem(
    thumbnailUrl: String?,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    onThumbnailContent: (@Composable BoxScope.() -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    isRecommended: Boolean = false,
    mediaItem: MediaItem,
) {
    val binder = LocalPlayerServiceBinder.current

    SongItem(
        thumbnailSizeDp = thumbnailSizeDp,
        thumbnailContent = {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .clip(thumbnailShape())
                    .fillMaxSize()
            )

            onThumbnailContent?.invoke(this)

            NowPlayingSongIndicator(
                mediaId = mediaItem.mediaId,
                player = binder?.player
            )
        },
        modifier = modifier,
        trailingContent = trailingContent,
        isRecommended = isRecommended,
        mediaItem = mediaItem,

    )
}

 */

private val noOp: () -> Unit = {}

@OptIn(ExperimentalFoundationApi::class, ExperimentalTextApi::class, ExperimentalAnimationApi::class)
@UnstableApi
@ExperimentalSerializationApi
@Composable
fun SongItem(
    thumbnailContent: @Composable BoxScope.() -> Unit,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    trailingContent: @Composable (() -> Unit)? = null,
    isRecommended: Boolean = false,
    mediaItem: MediaItem,
) {
    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val title = remember(mediaItem) { cleanPrefix(mediaItem.mediaMetadata.title.toString()) }
    val authors = remember(mediaItem) { mediaItem.mediaMetadata.artist.toString() }
    val duration = remember(mediaItem) { mediaItem.mediaMetadata.extras?.getString("durationText") }

    val playlistindicator = appearanceSettings.playlistIndicator
    val colorPaletteName = appearanceSettings.colorPaletteName
    val songPlaylist by if (playlistindicator)
        Database.songUsedInPlaylistsAsFlow(mediaItem.mediaId).collectAsState(initial = 0)
    else
        remember { mutableIntStateOf(0) }

    val binder = LocalPlayerServiceBinder.current
    val isNowPlaying = mediaItem.mediaId == binder?.hybridPlayer?.currentMediaItem?.mediaId
    val disableScrollingText = appearanceSettings.disableScrollingText

    val unplayableTracks = LocalUnplayableTracks.current
    val isUnplayableTrack = remember(mediaItem.mediaId, unplayableTracks) {
        mediaItem.mediaId in unplayableTracks && !mediaItem.isLocal
    }

    val context = LocalContext.current
    val colorPalette = LocalAppearance.current.colorPalette

    // Stato "liked" con chiave stabile
    var likedAt by remember(mediaItem.mediaId) { mutableStateOf<Long?>(null) }
    LaunchedEffect(mediaItem.mediaId) {
        Database.likedAt(mediaItem.mediaId).collect { likedAt = it }
    }

    // Stato e navigazione condivisi (non duplicati nei branch)
    val menuState = LocalGlobalSheetState.current


    // Callback per aprire il menu playlist, stabile tramite remember
    val onPlaylistIconClick = remember(mediaItem, binder, menuState) {
        {
            menuState.display {
                if (binder != null) {
                    val navController = rememberNavController()
                    AddToPlaylistPlayerMenu(
                        navController = navController,
                        onDismiss = { menuState.hide() },
                        mediaItem = mediaItem,
                        binder = binder,
                        onClosePlayer = noOp,
                    )
                }
            }
        }
    }

    val onPlaylistIconLongClick = remember(context) {
        {
            SmartMessage(
                context.resources.getString(R.string.playlistindicatorinfo2),
                context = context
            )
        }
    }

    val shape = getRoundnessShape()

    ItemContainer(
        alternative = false,
        thumbnailSizeDp = thumbnailSizeDp,
        modifier = modifier
            .padding(end = 8.dp)
            .applyIf(isUnplayableTrack) {
                background(colorPalette.background2, shape)
            }
            .applyIf(isNowPlaying) {
                background(colorPalette.favoritesOverlay, shape)
            }
            .clip(shape)
    ) {
        Box(modifier = Modifier.size(thumbnailSizeDp)) {
            thumbnailContent()

            if (likedAt != null)
                HeaderIconButton(
                    onClick = noOp,
                    icon = getLikeState(mediaItem.mediaId),
                    color = colorPalette().favoritesIcon,
                    iconSize = 12.dp,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .absoluteOffset(-8.dp, 0.dp)
                )

            if (mediaItem.isVideo)
                HeaderIconButton(
                    onClick = noOp,
                    icon = R.drawable.video,
                    color = colorPalette().favoritesIcon,
                    iconSize = 12.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .absoluteOffset(8.dp, 0.dp)
                )
        }

        ItemInfoContainer {
            // Riga titolo
            Row(verticalAlignment = Alignment.CenterVertically) {

                if (isRecommended)
                    IconButton(
                        icon = R.drawable.smart_shuffle,
                        color = colorPalette.accent,
                        enabled = true,
                        onClick = noOp,
                        modifier = Modifier.size(18.dp)
                    )

                if (mediaItem.isRelated)
                    IconButton(
                        icon = R.drawable.circle_arrow,
                        color = colorPalette.accent,
                        enabled = true,
                        onClick = noOp,
                        modifier = Modifier.size(14.dp)
                    )

                if (playlistindicator && songPlaylist > 0) {
                    val playlistIconColor = remember(colorPaletteName) {
                        if (colorPaletteName == ColorPaletteName.PureBlack) Color.Black
                        else colorPalette.text
                    }
                    IconButton(
                        icon = R.drawable.add_in_playlist,
                        color = playlistIconColor,
                        enabled = true,
                        onClick = noOp,
                        modifier = Modifier
                            .size(14.dp)
                            .background(colorPalette().accent, CircleShape)
                            .padding(all = 3.dp)
                            .combinedClickable(
                                onClick = onPlaylistIconClick,
                                onLongClick = onPlaylistIconLongClick
                            )
                    )
                    Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                }

                if (mediaItem.isExplicit)
                    IconButton(
                        icon = R.drawable.explicit,
                        color = colorPalette.text,
                        enabled = true,
                        onClick = noOp,
                        modifier = Modifier.size(18.dp)
                    )

                BasicText(
                    text = title,
                    style = typography().xs.semiBold
                        .copy(color = colorPalette.text.copy(alpha = if (isUnplayableTrack) 0.55f else 1f)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .applyIf(!disableScrollingText) { basicMarquee(iterations = Int.MAX_VALUE) }
                )

                trailingContent?.invoke()
            }

            // Riga autore + durata + MusicVaultButton
            // ZoundHub: badge AI propagato dall'artista del brano (click = dettagli)
            Row(verticalAlignment = Alignment.CenterVertically) {
                AiArtistBadge(artistText = authors.takeIf { it.isNotBlank() })

                BasicText(
                    text = authors,
                    style = typography().xs.semiBold.secondary
                        .copy(color = colorPalette.textSecondary.copy(alpha = if (isUnplayableTrack) 0.40f else 1f)),
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .weight(1f)
                        .applyIf(!disableScrollingText) { basicMarquee(iterations = Int.MAX_VALUE) }
                )

                duration?.let {
                    BasicText(
                        text = it,
                        style = typography().xxs.secondary.medium
                            .copy(color = colorPalette.textSecondary.copy(alpha = if (isUnplayableTrack) 0.40f else 1f)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.padding(horizontal = 4.dp))

                // Icona isolata: non partecipa al layout della Row
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clipToBounds()
                ) {
                    val song = mediaItem.asSong
                    when {
                        isUnplayableTrack -> IconButton(
                            icon = R.drawable.music_off,
                            color = colorPalette.textDisabled,
                            enabled = true,
                            onClick = noOp,
                        )
                        song.isExclusivelyLocal && !song.isSpotifyTrack && !song.isDeezerTrack -> IconButton(
                            icon = R.drawable.folder,
                            color = colorPalette.accent,
                            enabled = true,
                            onClick = noOp,
                        )
                        song.isSpotifyTrack || song.isDeezerTrack -> IconButton(
                            icon = R.drawable.alert,
                            color = colorPalette.accent,
                            enabled = true,
                            onClick = {
                                Dependencies.application.appScopeIO.launch {
                                    matchSong(
                                        song = mediaItem.asSong
                                    )
                                }
                            },
                        )
                        song.isWebDav -> IconButton(
                            icon = R.drawable.cloud,
                            color = colorPalette.accent,
                            enabled = true,
                            onClick = noOp,
                        )
                        else -> MusicVaultButton(song)
                    }

                }
            }
        }
    }
}

/*
@OptIn(ExperimentalFoundationApi::class, ExperimentalTextApi::class,
    ExperimentalAnimationApi::class
)
@UnstableApi
@ExperimentalSerializationApi
@Composable
fun SongItem(
    thumbnailContent: @Composable BoxScope.() -> Unit,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    trailingContent: @Composable (() -> Unit)? = null,
    isRecommended: Boolean = false,
    mediaItem: MediaItem,
) {

    val title = mediaItem.mediaMetadata.title.toString()
    val authors = mediaItem.mediaMetadata.artist.toString()
    val duration = mediaItem.mediaMetadata.extras?.getString("durationText")

    val playlistindicator by rememberPreference(playlistindicatorKey.key,false)
    var songPlaylist: State<Int> = remember {
        mutableIntStateOf(0)
    }
    val colorPaletteName by rememberPreference(colorPaletteNameKey.key, ColorPaletteName.Dynamic)

    if (playlistindicator)
        songPlaylist = Database.songUsedInPlaylistsAsFlow(mediaItem.mediaId).collectAsState(initial = 0)

    val binder = LocalPlayerServiceBinder.current
    val isNowPlaying = binder?.player?.isNowPlaying(mediaItem.mediaId)

    val disableScrollingText by rememberPreference(disableScrollingTextKey.key, false)

    val context = LocalContext.current
    val colorPalette = LocalAppearance.current.colorPalette

    ItemContainer(
        alternative = false,
        thumbnailSizeDp = thumbnailSizeDp,
        modifier = modifier
            .padding(end = 8.dp)
            .clip(getRoundnessShape())
            .applyIf(isNowPlaying == true) {
                background(colorPalette.favoritesOverlay)
            }
    ) {
        Box(
            modifier = Modifier
                .size(thumbnailSizeDp)
        ) {
            thumbnailContent()


            var likedAt by remember {
                mutableStateOf<Long?>(null)
            }
            LaunchedEffect(Unit, mediaItem.mediaId) {
                Database.likedAt(mediaItem.mediaId).collect { likedAt = it }
            }
            if (likedAt != null)
                HeaderIconButton(
                    onClick = {},
                    icon = getLikeState(mediaItem.mediaId),
                    color = colorPalette().favoritesIcon,
                    iconSize = 12.dp,
                    modifier = Modifier
                        //.padding(start = 4.dp)
                        .align(Alignment.BottomStart)
                        .absoluteOffset(-8.dp, 0.dp)

                )
            if (mediaItem.isVideo)
                HeaderIconButton(
                    onClick = {},
                    icon = R.drawable.video,
                    color = colorPalette().favoritesIcon,
                    iconSize = 12.dp,
                    modifier = Modifier
                        //.padding(start = 4.dp)
                        .align(Alignment.BottomEnd)
                        .absoluteOffset(8.dp, 0.dp)

                )
            /*
            if (totalPlayTimeMs != null) {
                if (totalPlayTimeMs <= 0 ) {
                    HeaderIconButton(
                        onClick = {},
                        icon = R.drawable.noteslashed,
                        color = colorPalette().favoritesIcon,
                        iconSize = 12.dp,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .align(Alignment.BottomStart)
                    )
                }
            }
             */

            /*
            BasicText(
                text = totalPlayTimeMs.toString() ?: "",
                style = typography().xs.semiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(all = 16.dp)
            )
             */
        }

        ItemInfoContainer {
            trailingContent?.let {
                val menuState = LocalGlobalSheetState.current
                val navController = rememberNavController()
                val binder = LocalPlayerServiceBinder.current
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isRecommended)
                        IconButton(
                            icon = R.drawable.smart_shuffle,
                            color = colorPalette().accent,
                            enabled = true,
                            onClick = {},
                            modifier = Modifier
                                .size(18.dp)
                        )

                    if (mediaItem.isRelated)
                        IconButton(
                            icon = R.drawable.circle_arrow,
                            color = colorPalette().accent,
                            enabled = true,
                            onClick = {},
                            modifier = Modifier
                                .size(14.dp)
                        )


                    if (playlistindicator && (songPlaylist.value > 0)) {
                        IconButton(
                            icon = R.drawable.add_in_playlist,
                            color = if (colorPaletteName == ColorPaletteName.PureBlack) Color.Black else colorPalette().text,
                            enabled = true,
                            onClick = {},
                            modifier = Modifier
                                .size(14.dp)
                                .background(colorPalette().accent, CircleShape)
                                .padding(all = 3.dp)
                                .combinedClickable(onClick = {
                                    menuState.display {
                                        if (binder != null) {
                                            AddToPlaylistPlayerMenu(
                                                navController = navController,
                                                onDismiss = {
                                                    menuState.hide()
//                                                    Database.asyncTransaction {
//                                                        songPlaylist = songUsedInPlaylists(mediaItem.mediaId)
//                                                    }
                                                },
                                                mediaItem = mediaItem,
                                                binder = binder,
                                                onClosePlayer = {},
                                            )
                                        }
                                    }
                                }, onLongClick = {
                                    SmartMessage(
                                        context.resources.getString(R.string.playlistindicatorinfo2),
                                        context = context
                                    )
                                })
                        )
                        Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                    }

                    if ( mediaItem.isExplicit )
                        IconButton(
                            icon = R.drawable.explicit,
                            color = colorPalette().text,
                            enabled = true,
                            onClick = {},
                            modifier = Modifier
                                .size(18.dp)
                        )

                    BasicText(
                        text = cleanPrefix(title),
                        style = typography().xs.semiBold,
                        /*
                        style = TextStyle(
                            color = if (isRecommended) colorPalette().accent else colorPalette().text,
                            fontStyle = typography().xs.semiBold.fontStyle,
                            fontSize = typography().xs.semiBold.fontSize
                        ),
                         */
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .applyIf(!disableScrollingText) { basicMarquee(iterations = Int.MAX_VALUE) }
                    )

                    /*
                    if (playlistindicator && (songPlaylist > 0)) {
                        IconButton(
                            icon = R.drawable.add_in_playlist,
                            color = colorPalette().text,
                            enabled = true,
                            onClick = {},
                            modifier = Modifier
                                .size(18.dp)
                                .background(colorPalette().accent, CircleShape)
                                .padding(all = 3.dp)
                                .combinedClickable(onClick = {}, onLongClick = {
                                    SmartMessage(context.resources.getString(R.string.playlistindicatorinfo2), context = context)
                                })
                        )
                    }
                     */

                    it()
                }
            } ?: Row(verticalAlignment = Alignment.CenterVertically) {
                val menuState = LocalGlobalSheetState.current
                val navController = rememberNavController()
                val binder = LocalPlayerServiceBinder.current

                if (isRecommended)
                    IconButton(
                        icon = R.drawable.smart_shuffle,
                        color = colorPalette().accent,
                        enabled = true,
                        onClick = {},
                        modifier = Modifier
                            .size(18.dp)
                    )

                if (mediaItem.isRelated)
                    IconButton(
                        icon = R.drawable.circle_arrow,
                        color = colorPalette().accent,
                        enabled = true,
                        onClick = {},
                        modifier = Modifier
                            .size(14.dp)
                    )

                if ( mediaItem.isExplicit )
                    IconButton(
                        icon = R.drawable.explicit,
                        color = colorPalette().text,
                        enabled = true,
                        onClick = {},
                        modifier = Modifier
                            .size(18.dp)
                    )
                BasicText(
                    text = cleanPrefix(title),
                    style = typography().xs.semiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .applyIf(!disableScrollingText) { basicMarquee(iterations = Int.MAX_VALUE) }
                        .weight(1f)
                )
                if (playlistindicator && (songPlaylist.value > 0)) {
                    IconButton(
                        icon = R.drawable.add_in_playlist,
                        color = if (colorPaletteName == ColorPaletteName.PureBlack) Color.Black else colorPalette().text,
                        enabled = true,
                        onClick = {},
                        modifier = Modifier
                            .size(18.dp)
                            .background(colorPalette().accent, CircleShape)
                            .padding(all = 3.dp)
                            .combinedClickable(onClick = {
                                menuState.display {
                                    if (binder != null) {
                                        AddToPlaylistPlayerMenu(
                                            navController = navController,
                                            onDismiss = {
                                                menuState.hide()
//                                                Database.asyncTransaction {
//                                                    songPlaylist = songUsedInPlaylists(mediaItem.mediaId)
//                                                }
                                            },
                                            mediaItem = mediaItem,
                                            binder = binder,
                                            onClosePlayer = {},
                                        )
                                    }
                                }
                            }, onLongClick = {
                                SmartMessage(
                                    context.resources.getString(R.string.playlistindicatorinfo2),
                                    context = context
                                )
                            })
                    )
                }
            }


            Row(verticalAlignment = Alignment.CenterVertically) {

                BasicText(
                    text = authors,
                    style = typography().xs.semiBold.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        //.weight(1f)
                        .fillMaxWidth(.6f)
                        .weight(1f)
                        .applyIf(!disableScrollingText) { basicMarquee(iterations = Int.MAX_VALUE) }
                )

                duration?.let {
                    BasicText(
                        text = duration,
                        style = typography().xxs.secondary.medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(top = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.padding(horizontal = 4.dp))

                /*
                var localSong by remember {
                    mutableStateOf<Song?>(null)
                }
                LaunchedEffect(mediaItem.mediaId) {
                    if (!mediaItem.isLocal)
                        Database.songOnDevice(mediaItem.mediaId).collect { localSong = it }
                }

                //Timber.d("localMediaId: ${localSong?.mediaId}")

                if (mediaItem.isLocal || localSong?.mediaId != null)
                    IconButton(
                        onClick = {
                            localSong?.let { binder?.player?.forcePlay(it.asMediaItem, true) }
                        },
                        icon = R.drawable.folder,
                        color = if(mediaItem.isLocal) colorPalette().text else colorPalette().accent,
                        modifier = Modifier
                            .size(20.dp)
                    )
                 */

                MusicVaultButton(mediaItem.asSong)

            }
        }
    }
}

 */


@Composable
fun SongItemPlaceholder(
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier
) {
    ItemContainer(
        alternative = false,
        thumbnailSizeDp =thumbnailSizeDp,
        modifier = modifier
    ) {
        Spacer(
            modifier = Modifier
                .background(color = colorPalette().shimmer, shape = thumbnailShape())
                .size(thumbnailSizeDp)
        )

        ItemInfoContainer {
            TextPlaceholder()
            TextPlaceholder()
        }
    }
}

/**
 * New component is more resemble to the final
 * SongItem that's currently being used.
 */
@Composable
fun SongItemPlaceholder( thumbnailSizeDp: Dp ) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy( 12.dp ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                vertical = 8.dp,
                horizontal = 16.dp
            )
    ) {
        Box(
            Modifier
                .size(thumbnailSizeDp)
                .clip(getRoundnessShape())
                .shimmerEffect()
        )

        Column(
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth( .7f )
            ) {
                BasicText(
                    text = "",
                    style = typography().xs.semiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .shimmerEffect()
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box( Modifier
                    .weight(1f)
                    .fillMaxWidth() ) {
                    BasicText(
                        text = "",
                        style = typography().xs.semiBold.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier
                            .fillMaxWidth(.3f)
                            .shimmerEffect()
                    )
                }

                BasicText(
                    text = "0:00",
                    style = typography().xxs.secondary.medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding( top = 4.dp )
                )

                Spacer(modifier = Modifier.padding( horizontal = 4.dp ))

                IconButton(
                    onClick = {},
                    icon = R.drawable.download,
                    color = colorPalette().textDisabled,
                    modifier = Modifier.size( 20.dp ),
                    enabled = false
                )
            }
        }
    }
}