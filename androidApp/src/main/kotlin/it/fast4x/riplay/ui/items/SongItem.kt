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
import it.fast4x.riplay.enums.PopupType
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
import it.fast4x.riplay.ui.components.themed.SongMatchingDialog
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import timber.log.Timber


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

    // Brano in formato Song: usato per il badge di provenienza e per il match manuale
    val song = remember(mediaItem) { mediaItem.asSong }
    var showMatchingDialog by remember(mediaItem.mediaId) { mutableStateOf(false) }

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

    // Conversione automatica di una traccia esterna (Spotify/Deezer) in video YouTube:
    // il tap mostra subito un feedback, il long press apre la scelta manuale del match.
    val onMatchClick: () -> Unit = remember(mediaItem, context) {
        {
            SmartMessage(
                context.resources.getString(R.string.song_match_started),
                context = context
            )
            Dependencies.application.appScopeIO.launch {
                val matched = try {
                    matchSong(song = mediaItem.asSong)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "SongItem: matchSong failed for ${mediaItem.mediaId}")
                    false
                }
                withContext(Dispatchers.Main) {
                    SmartMessage(
                        context.resources.getString(
                            if (matched) R.string.song_match_completed else R.string.song_match_failed
                        ),
                        type = if (matched) PopupType.Success else PopupType.Warning,
                        context = context
                    )
                }
            }
        }
    }

    val onMatchLongClick = remember {
        { showMatchingDialog = true }
    }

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

            // Badge di provenienza: il brano arriva da una playlist Spotify/Deezer ed e'
            // ancora un segnaposto da convertire (nessun allarme: e' uno stato "in attesa")
            if (song.isSpotifyTrack || song.isDeezerTrack)
                IconButton(
                    icon = if (song.isSpotifyTrack) R.drawable.logo_spotify else R.drawable.logo_deezer,
                    color = colorPalette.text,
                    enabled = true,
                    onClick = noOp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(14.dp)
                        .background(colorPalette.background1.copy(alpha = 0.75f), CircleShape)
                        .padding(all = 2.dp)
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
                    when {
                        // I segnaposto Spotify/Deezer hanno il convert PRIMA del branch
                        // "unplayable": non possono suonare per natura (id non YouTube),
                        // quindi il tap di conversione deve restare raggiungibile anche
                        // dopo che un tentativo di riproduzione li ha marcati unplayable.
                        song.isSpotifyTrack || song.isDeezerTrack -> IconButton(
                            // Azione (non stato): converte il segnaposto in una traccia YouTube.
                            // Tap = ricerca automatica, long press = scelta manuale del match.
                            icon = R.drawable.sync,
                            color = colorPalette.accent,
                            enabled = true,
                            onClick = onMatchClick,
                            onLongClick = onMatchLongClick,
                        )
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

    // Scelta manuale del brano YouTube da associare al segnaposto Spotify/Deezer.
    // Viene aperto dal long press sull'icona di conversione.
    if (showMatchingDialog) {
        SongMatchingDialog(
            songToRematch = song,
            playlistId = -1L,
            position = -1,
            playlist = null,
            onDismiss = { showMatchingDialog = false }
        )
    }
}
