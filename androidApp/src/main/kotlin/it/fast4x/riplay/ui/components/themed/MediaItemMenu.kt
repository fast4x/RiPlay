package it.fast4x.riplay.ui.components.themed


import it.fast4x.riplay.data.update
import it.fast4x.riplay.data.insert
import android.annotation.SuppressLint
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import it.fast4x.riplay.extensions.persist.persistList
import it.fast4x.environment.models.NavigationEndpoint
import it.fast4x.environment.Environment
import it.fast4x.environment.requests.song
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.LocalSelectedQueue
import it.fast4x.riplay.commonutils.MODIFIED_PREFIX
import it.fast4x.riplay.commonutils.MONTHLY_PREFIX
import it.fast4x.riplay.commonutils.PINNED_PREFIX
import it.fast4x.riplay.commonutils.PIPED_PREFIX
import it.fast4x.riplay.R
import it.fast4x.riplay.utils.appContext
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.enums.MenuStyle
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.data.models.Artist
import it.fast4x.riplay.extensions.ondevice.Folder
import it.fast4x.riplay.data.models.Info
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.data.models.PlaylistPreview
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.SongPlaylistMap
import it.fast4x.riplay.utils.isLocal
import it.fast4x.riplay.ui.items.FolderItem
import it.fast4x.riplay.ui.items.SongItem
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.favoritesIcon
import it.fast4x.riplay.ui.styling.px
import it.fast4x.riplay.utils.addNext
import it.fast4x.riplay.utils.asMediaItem
import it.fast4x.riplay.utils.enqueue
import it.fast4x.riplay.utils.formatAsDuration
import it.fast4x.riplay.utils.getLikeState
import it.fast4x.riplay.ui.styling.medium
import it.fast4x.riplay.ui.styling.semiBold
import it.fast4x.riplay.commonutils.toThumbnail
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.globalContext
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.extensions.fastshare.FastShare
import it.fast4x.riplay.data.models.Queues
import it.fast4x.riplay.data.models.defaultQueue
import it.fast4x.riplay.utils.typography
import it.fast4x.riplay.ui.screens.settings.isYtSyncEnabled
import it.fast4x.riplay.utils.addSongToYtPlaylist
import it.fast4x.riplay.utils.addToOnlineLikedSong
import it.fast4x.riplay.utils.asSong
import it.fast4x.riplay.utils.forcePlay
import it.fast4x.riplay.utils.removeYTSongFromPlaylist
import it.fast4x.riplay.utils.mediaItemToggleLike
import it.fast4x.riplay.commonutils.setDisLikeState
import it.fast4x.riplay.extensions.appviewmodel.rememberIsNetworkConnected
import it.fast4x.riplay.ui.styling.secondary
import it.fast4x.riplay.utils.SetupWriteSettingsPermission
import it.fast4x.riplay.utils.getLocalFileUri
import it.fast4x.riplay.utils.getRoundnessShape
import it.fast4x.riplay.utils.rememberPlayerPositionAndDurationState
import it.fast4x.riplay.utils.removeFromOnlineLikedSong
import it.fast4x.riplay.utils.setRingtoneSmart
import kotlinx.serialization.ExperimentalSerializationApi
import timber.log.Timber

@ExperimentalSerializationApi
@ExperimentalTextApi
@ExperimentalAnimationApi
@androidx.media3.common.util.UnstableApi
@Composable
fun InHistoryMediaItemMenu(
    navController: NavController,
    onDismiss: () -> Unit,
    song: Song,
    onHideFromDatabase: (() -> Unit)? = {},
    onDeleteFromDatabase: (() -> Unit)? = {},
    onInfo: (() -> Unit)? = {},
    onSelectUnselect: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    disableScrollingText: Boolean,
    onBlacklist: () -> Unit,
) {
    val isNetworkConnected = rememberIsNetworkConnected()

    NonQueuedMediaItemMenu(
        navController = navController,
        mediaItem = song.asMediaItem,
        onDismiss = onDismiss,
        onHideFromDatabase = onHideFromDatabase,
        onDeleteFromDatabase = onDeleteFromDatabase,
        onAddToPreferites = {
            if (!isNetworkConnected && isYtSyncEnabled()){
                SmartMessage(globalContext().resources.getString(R.string.no_connection), context = globalContext(), type = PopupType.Error)
            } else if (!isYtSyncEnabled()){
                Database.asyncTransaction {
                    like(
                        song.asMediaItem.mediaId,
                        System.currentTimeMillis()
                    )

                }
            }
            else {
                CoroutineScope(Dispatchers.IO).launch {
                    addToOnlineLikedSong(song.asMediaItem)
                }
            }
        },
        onInfo = onInfo,
        onSelectUnselect = onSelectUnselect,
        modifier = modifier,
        disableScrollingText = disableScrollingText,
        onBlacklist = onBlacklist,
    )
}

@ExperimentalSerializationApi
@ExperimentalTextApi
@UnstableApi
@ExperimentalAnimationApi
@Composable
fun InPlaylistMediaItemMenu(
    navController: NavController,
    onDismiss: () -> Unit,
    playlist: PlaylistPreview? = null,
    playlistId: Long,
    positionInPlaylist: Int,
    song: Song,
    onMatchingSong: (() -> Unit)? = null,
    onInfo: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    disableScrollingText: Boolean,
    onBlacklist: (() -> Unit)? = null,
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val isNetworkConnected = rememberIsNetworkConnected()

    NonQueuedMediaItemMenu(
        navController = navController,
        onDismiss = onDismiss,
        mediaItem = song.asMediaItem,
        modifier = modifier,
        onRemoveFromPlaylist = {
            if (!isNetworkConnected && playlist?.playlist?.isYoutubePlaylist == true && playlist.playlist.isEditable && isYtSyncEnabled()){
                SmartMessage(context.resources.getString(R.string.no_connection), context = context, type = PopupType.Error)
            } else if (playlist?.playlist?.isEditable == true) {

                Database.asyncTransaction {
                    CoroutineScope(Dispatchers.IO).launch {
                        playlist.playlist.browseId.let {
                            println("InPlaylistMediaItemMenu isYoutubePlaylist ${playlist.playlist.isYoutubePlaylist} isEditable ${playlist.playlist.isEditable} songId ${song.id} browseId ${playlist.playlist.browseId} playlistId $playlistId")
                            if (isYtSyncEnabled() && playlist.playlist.isYoutubePlaylist && playlist.playlist.isEditable) {
                                CoroutineScope(Dispatchers.IO).launch {
                                    if (removeYTSongFromPlaylist(song.id,playlist.playlist.browseId ?: "",playlistId))
                                        deleteSongFromPlaylist(song.id, playlistId)
                                }
                            } else {
                                deleteSongFromPlaylist(song.id, playlistId)
                            }
                        }
                    }
                }

            } else {
                SmartMessage(
                    context.resources.getString(R.string.cannot_delete_from_online_playlists),
                    type = PopupType.Warning,
                    context = context
                )
            }
        },
        onAddToPreferites = {
            if (!isNetworkConnected && isYtSyncEnabled()){
                SmartMessage(context.resources.getString(R.string.no_connection), context = context, type = PopupType.Error)
            } else if (!isYtSyncEnabled()){
                Database.asyncTransaction {
                    like(
                        song.asMediaItem.mediaId,
                        System.currentTimeMillis()
                    )
                }
            }
            else {
                CoroutineScope(Dispatchers.IO).launch {
                    addToOnlineLikedSong(song.asMediaItem)
                }
            }
        },
        onMatchingSong = { if (onMatchingSong != null) {onMatchingSong()}
            onDismiss() },
        onInfo = onInfo,
        disableScrollingText = disableScrollingText,
        onBlacklist = onBlacklist,
    )
}

@ExperimentalSerializationApi
@ExperimentalTextApi
@UnstableApi
@ExperimentalAnimationApi
@Composable
fun NonQueuedMediaItemMenuLibrary(
    navController: NavController,
    onDismiss: () -> Unit,
    mediaItem: MediaItem,
    modifier: Modifier = Modifier,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onRemoveFromQuickPicks: (() -> Unit)? = null,
    onMatchingSong: (() -> Unit)? = null,
    onInfo: (() -> Unit)? = null,
    onSelectUnselect: (() -> Unit)? = null,
    disableScrollingText: Boolean,
    onBlacklist: (() -> Unit)? = null,
) {
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val binder = LocalPlayerServiceBinder.current
    val context = LocalContext.current
    val selectedQueue = LocalSelectedQueue.current
    val isNetworkConnected = rememberIsNetworkConnected()
    var isHiding by remember {
        mutableStateOf(false)
    }

    var deleteAlsoPlayTimes by remember {
        mutableStateOf(false)
    }

    if (isHiding) {
        ConfirmationDialog(
            text = stringResource(R.string.update_song),
            onDismiss = { isHiding = false },
            checkBoxText = stringResource(R.string.also_delete_playback_data),
            onCheckBox = {
                deleteAlsoPlayTimes = it
            },
            onConfirm = {
                onDismiss()
                mediaItem.mediaId.let {
                    try {
                        binder?.cache?.removeResource(it) //try to remove from cache if exists
                    } catch (e: Exception) {
                        Timber.e("MediaItemMenu cache resource removeResource ${e.stackTraceToString()}")
                    }

                }

                if (deleteAlsoPlayTimes)
                    Database.asyncTransaction {
                        println("MediaItemMenu deleteAlsoPlayTimes")
                        resetTotalPlayTimeMs(mediaItem.mediaId)
                    }

            }
        )
    }

    val menuStyle = appSettings.menuStyle

    if (menuStyle == MenuStyle.Grid) {

        BaseMediaItemGridMenu(
            navController = navController,
            onDismiss = onDismiss,
            mediaItem = mediaItem,
            modifier = modifier,
            onStartRadio = {
                binder?.stopRadio()
                binder?.hybridPlayer?.forcePlay(mediaItem)
                binder?.setupRadio(
                    NavigationEndpoint.Endpoint.Watch(
                        videoId = mediaItem.mediaId,
                        playlistId = mediaItem.mediaMetadata.extras?.getString("playlistId")
                    )
                )
            },
            onPlayNext = { binder?.hybridPlayer?.addNext(mediaItem, context, selectedQueue ?: defaultQueue()) },
            onEnqueue = { binder?.hybridPlayer?.enqueue(mediaItem, context, it) },
            onRemoveFromPlaylist = onRemoveFromPlaylist,
            onHideFromDatabase = { isHiding = true },
            onRemoveFromQuickPicks = onRemoveFromQuickPicks,
            onAddToPreferites = {
                if (!isNetworkConnected && isYtSyncEnabled()){
                    SmartMessage(globalContext().resources.getString(R.string.no_connection), context = globalContext(), type = PopupType.Error)
                } else if (!isYtSyncEnabled()){
                    Database.asyncTransaction {
                        like(
                            mediaItem.mediaId,
                            System.currentTimeMillis()
                        )
                    }
                }
                else {
                    CoroutineScope(Dispatchers.IO).launch {
                        addToOnlineLikedSong(mediaItem)
                    }
                }
            },
            disableScrollingText = disableScrollingText,
        )
    } else {

        BaseMediaItemMenu(
            navController = navController,
            onDismiss = onDismiss,
            mediaItem = mediaItem,
            modifier = modifier,
            onStartRadio = {
                binder?.stopRadio()
                binder?.hybridPlayer?.forcePlay(mediaItem)
                binder?.setupRadio(
                    NavigationEndpoint.Endpoint.Watch(
                        videoId = mediaItem.mediaId,
                        playlistId = mediaItem.mediaMetadata.extras?.getString("playlistId")
                    )
                )
            },
            onPlayNext = { binder?.hybridPlayer?.addNext(mediaItem, context, selectedQueue ?: defaultQueue()) },
            onEnqueue = { binder?.hybridPlayer?.enqueue(mediaItem, context, it)},
            onRemoveFromPlaylist = onRemoveFromPlaylist,
            onHideFromDatabase = { isHiding = true },
            onRemoveFromQuickPicks = onRemoveFromQuickPicks,
            onAddToPreferites = {
                if (!isNetworkConnected && isYtSyncEnabled()){
                    SmartMessage(globalContext().resources.getString(R.string.no_connection), context = globalContext(), type = PopupType.Error)
                } else if (!isYtSyncEnabled()){
                    Database.asyncTransaction {
                        like(
                            mediaItem.mediaId,
                            System.currentTimeMillis()
                        )
                    }
                }
                else {
                    CoroutineScope(Dispatchers.IO).launch {
                        addToOnlineLikedSong(mediaItem)
                    }
                }
            },
            onMatchingSong = onMatchingSong,
            onInfo = onInfo,
            onSelectUnselect = onSelectUnselect,
            disableScrollingText = disableScrollingText,
            onBlacklist = onBlacklist,
        )
    }
}

@ExperimentalTextApi
@UnstableApi
@ExperimentalAnimationApi
@ExperimentalSerializationApi
@Composable
fun NonQueuedMediaItemMenu(
    navController: NavController,
    onDismiss: () -> Unit,
    mediaItem: MediaItem,
    modifier: Modifier = Modifier,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onHideFromDatabase: (() -> Unit)? = null,
    onDeleteFromDatabase: (() -> Unit)? = null,
    onRemoveFromQuickPicks: (() -> Unit)? = null,
    onAddToPreferites: (() -> Unit)? = null,
    onMatchingSong: (() -> Unit)? = null,
    onInfo: (() -> Unit)? = null,
    onSelectUnselect: (() -> Unit)? = null,
    disableScrollingText: Boolean,
    onBlacklist: (() -> Unit)? = null,
) {
    val binder = LocalPlayerServiceBinder.current
    val context = LocalContext.current
    val selectedQueue = LocalSelectedQueue.current

    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val menuStyle = appSettings.menuStyle

    //println("mediaItem in NonQueuedMediaItemMenu albumId ${mediaItem.mediaMetadata.extras?.getString("albumId")}")

    if (menuStyle == MenuStyle.Grid) {
        BaseMediaItemGridMenu(
            navController = navController,
            mediaItem = mediaItem,
            onDismiss = onDismiss,
            onStartRadio = {
                binder?.stopRadio()
                binder?.hybridPlayer?.forcePlay(mediaItem)
                binder?.setupRadio(
                    NavigationEndpoint.Endpoint.Watch(
                        videoId = mediaItem.mediaId,
                        playlistId = mediaItem.mediaMetadata.extras?.getString("playlistId")
                    )
                )
            },
            onPlayNext = { binder?.hybridPlayer?.addNext(mediaItem, context, selectedQueue ?: defaultQueue()) },
            onEnqueue = { binder?.hybridPlayer?.enqueue(mediaItem, context, it) },
            onRemoveFromPlaylist = onRemoveFromPlaylist,
            onHideFromDatabase = onHideFromDatabase,
            onDeleteFromDatabase = onDeleteFromDatabase,
            onRemoveFromQuickPicks = onRemoveFromQuickPicks,
            onAddToPreferites = onAddToPreferites,
            onMatchingSong =  onMatchingSong,
            onInfo = onInfo,
            onSelectUnselect = onSelectUnselect,
            modifier = modifier,
            disableScrollingText = disableScrollingText,
            onBlacklist = onBlacklist,
        )
    } else {

        BaseMediaItemMenu(
            navController = navController,
            mediaItem = mediaItem,
            onDismiss = onDismiss,
            onStartRadio = {
                binder?.stopRadio()
                binder?.hybridPlayer?.forcePlay(mediaItem)
                binder?.setupRadio(
                    NavigationEndpoint.Endpoint.Watch(
                        videoId = mediaItem.mediaId,
                        playlistId = mediaItem.mediaMetadata.extras?.getString("playlistId")
                    )
                )
            },
            onPlayNext = { binder?.hybridPlayer?.addNext(mediaItem, context, selectedQueue ?: defaultQueue()) },
            onEnqueue = { binder?.hybridPlayer?.enqueue(mediaItem, context, it) },
            onRemoveFromPlaylist = onRemoveFromPlaylist,
            onHideFromDatabase = onHideFromDatabase,
            onDeleteFromDatabase = onDeleteFromDatabase,
            onRemoveFromQuickPicks = onRemoveFromQuickPicks,
            onAddToPreferites = onAddToPreferites,
            onMatchingSong =  onMatchingSong,
            onInfo = onInfo,
            onSelectUnselect = onSelectUnselect,
            modifier = modifier,
            disableScrollingText = disableScrollingText,
            onBlacklist = onBlacklist,
        )
    }
}

@ExperimentalSerializationApi
@ExperimentalTextApi
@UnstableApi
@ExperimentalAnimationApi
@Composable
fun QueuedMediaItemMenu(
    navController: NavController,
    onDismiss: () -> Unit,
    onMatchingSong: (() -> Unit)? = null,
    onInfo: (() -> Unit)? = null,
    onSelectUnselect: (() -> Unit)? = null,
    mediaItem: MediaItem,
    indexInQueue: Int?,
    modifier: Modifier = Modifier,
    disableScrollingText: Boolean,
    onBlacklist: (() -> Unit)? = null,
) {
    val binder = LocalPlayerServiceBinder.current
    val context = LocalContext.current
    val selectedQueue = LocalSelectedQueue.current
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val menuStyle = appSettings.menuStyle
    val isNetworkConnected = rememberIsNetworkConnected()

    if (menuStyle == MenuStyle.Grid) {
        BaseMediaItemGridMenu(
            navController = navController,
            onDismiss = onDismiss,
            mediaItem = mediaItem,
            modifier = modifier,
            onStartRadio = {
                binder?.stopRadio()
                binder?.hybridPlayer?.forcePlay(mediaItem)
                //fastPlay(mediaItem, binder)
                binder?.setupRadio(
                    NavigationEndpoint.Endpoint.Watch(
                        videoId = mediaItem.mediaId,
                        playlistId = mediaItem.mediaMetadata.extras?.getString("playlistId")
                    )
                )
            },
            onPlayNext = { binder?.hybridPlayer?.addNext(mediaItem, context, selectedQueue ?: defaultQueue()) },
            onEnqueue = { binder?.hybridPlayer?.enqueue(mediaItem, queue = it) },
            onRemoveFromQueue = if (indexInQueue != null) ({
                binder?.hybridPlayer?.removeMediaItem(indexInQueue)
            }) else null,
            onGoToPlaylist = {
                navController.navigate(route = "${NavRoutes.localPlaylist.name}/$it")
            },
            onAddToPreferites = {
                if (!isNetworkConnected && isYtSyncEnabled()){
                    SmartMessage(context.resources.getString(R.string.no_connection), context = context, type = PopupType.Error)
                } else if (!isYtSyncEnabled()){
                    Database.asyncTransaction {
                        like(
                            mediaItem.mediaId,
                            System.currentTimeMillis()
                        )
                    }
                }
                else {
                    CoroutineScope(Dispatchers.IO).launch {
                        addToOnlineLikedSong(mediaItem)
                    }
                }
            },
            disableScrollingText = disableScrollingText,
        )
    } else {
        BaseMediaItemMenu(
            navController = navController,
            onDismiss = onDismiss,
            mediaItem = mediaItem,
            modifier = modifier,
            onStartRadio = {
                binder?.stopRadio()
                binder?.hybridPlayer?.forcePlay(mediaItem)
                binder?.setupRadio(
                    NavigationEndpoint.Endpoint.Watch(
                        videoId = mediaItem.mediaId,
                        playlistId = mediaItem.mediaMetadata.extras?.getString("playlistId")
                    )
                )
            },
            onPlayNext = { binder?.hybridPlayer?.addNext(mediaItem, context, selectedQueue ?: defaultQueue()) },
            onEnqueue = { binder?.hybridPlayer?.enqueue(mediaItem, queue = it) },
            onRemoveFromQueue = if (indexInQueue != null) ({
                binder?.hybridPlayer?.removeMediaItem(indexInQueue)
            }) else null,
            onGoToPlaylist = {
                navController.navigate(route = "${NavRoutes.playlist.name}/$it")
            },
            onAddToPreferites = {
                if (!isNetworkConnected && isYtSyncEnabled()){
                    SmartMessage(context.resources.getString(R.string.no_connection), context = context, type = PopupType.Error)
                } else if (!isYtSyncEnabled()){
                    Database.asyncTransaction {
                        like(
                            mediaItem.mediaId,
                            System.currentTimeMillis()
                        )
                    }
                }
                else {
                    CoroutineScope(Dispatchers.IO).launch {
                        addToOnlineLikedSong(mediaItem)
                    }
                }
            },
            onMatchingSong = onMatchingSong,
            onInfo = onInfo,
            onSelectUnselect = onSelectUnselect,
            disableScrollingText = disableScrollingText,
            onBlacklist = onBlacklist,
        )
    }
}

@ExperimentalSerializationApi
@ExperimentalTextApi
@UnstableApi
@ExperimentalAnimationApi
@Composable
fun BaseMediaItemMenu(
    navController: NavController,
    onDismiss: () -> Unit,
    mediaItem: MediaItem,
    modifier: Modifier = Modifier,
    onGoToEqualizer: (() -> Unit)? = null,
    onShowSleepTimer: (() -> Unit)? = null,
    onStartRadio: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onEnqueue: ((Queues) -> Unit)? = null,
    onRemoveFromQueue: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onHideFromDatabase: (() -> Unit)? = null,
    onDeleteFromDatabase: (() -> Unit)? = null,
    onRemoveFromQuickPicks: (() -> Unit)? = null,
    onClosePlayer: (() -> Unit)? = null,
    onGoToPlaylist: ((Long) -> Unit)? = null,
    onAddToPreferites: (() -> Unit)?,
    onMatchingSong: (() -> Unit)?,
    onInfo: (() -> Unit)?,
    onSelectUnselect: (() -> Unit)?,
    disableScrollingText: Boolean,
    onBlacklist: (() -> Unit)? = null,
) {
    val context = LocalContext.current

    //println("mediaItem in BaseMediaItemMenu albumId ${mediaItem.mediaMetadata.extras?.getString("albumId")}")

    var showFastShare by remember { mutableStateOf(false) }

    MediaItemMenu(
        navController = navController,
        mediaItem = mediaItem,
        onDismiss = onDismiss,
        onGoToEqualizer = onGoToEqualizer,
        onShowSleepTimer = onShowSleepTimer,
        onStartRadio = onStartRadio,
        onPlayNext = onPlayNext,
        onEnqueue = onEnqueue,
        onAddToPreferites = onAddToPreferites,
        onMatchingSong =  onMatchingSong,
        onAddToPlaylist = { playlist, position ->
            if (!isYtSyncEnabled() || !playlist.isYoutubePlaylist){
                Database.asyncTransaction {
                    Database.insert(mediaItem)
                    insert(
                        SongPlaylistMap(
                            songId = mediaItem.mediaId,
                            playlistId = insert(playlist).takeIf { it != -1L } ?: playlist.id,
                            position = position
                        ).default()
                    )
                }
            } else {
                CoroutineScope(Dispatchers.IO).launch {
                    addSongToYtPlaylist(playlist.id, position, playlist.browseId ?: "", mediaItem)
                }
            }

        },
        onHideFromDatabase = onHideFromDatabase,
        onDeleteFromDatabase = onDeleteFromDatabase,
        onRemoveFromPlaylist = onRemoveFromPlaylist,
        onRemoveFromQueue = onRemoveFromQueue,
        onGoToAlbum = {
            navController.navigate(route = "${NavRoutes.album.name}/${it}")
            if (onClosePlayer != null) {
                onClosePlayer()
            }
        },
        onGoToArtist = {
            navController.navigate(route = "${NavRoutes.artist.name}/${it}")
            if (onClosePlayer != null) {
                onClosePlayer()
            }
        },
        onShare = {


//            directShare(
//                content = mediaItem.asSong.shareYTUrl.toString(),
//                componentName = ComponentName(
//                "com.junkfood.seal",
//                "com.junkfood.seal.MainActivity"
//                ),
//                context = context
//            )
//            classicShare(
//                mediaItem.asSong.shareYTUrl.toString(),
//                context = context
//            )
            showFastShare = true

        },
        onRemoveFromQuickPicks = onRemoveFromQuickPicks,
        onGoToPlaylist = {
            navController.navigate(route = "${NavRoutes.localPlaylist.name}/$it")
        },
        onInfo = onInfo,
        onSelectUnselect = onSelectUnselect,
        modifier = modifier,
        disableScrollingText = disableScrollingText,
        onBlacklist = onBlacklist,
    )

    FastShare(
        showFastShare,
        onDismissRequest = { showFastShare = false },
        content = mediaItem
    )

}

@ExperimentalSerializationApi
@ExperimentalTextApi
@UnstableApi
@ExperimentalAnimationApi
@Composable
fun MiniMediaItemMenu(
    navController: NavController,
    onDismiss: () -> Unit,
    mediaItem: MediaItem,
    onGoToPlaylist: ((Long) -> Unit)? = null,
    onAddToPreferites: (() -> Unit)?,
    onInfo: (() -> Unit)?,
    modifier: Modifier = Modifier,
    disableScrollingText: Boolean,
) {
    val context = LocalContext.current

    MediaItemMenu(
        navController = navController,
        onDismiss = onDismiss,
        mediaItem = mediaItem,
        modifier = modifier,
        onAddToPreferites = onAddToPreferites,
        onAddToPlaylist = { playlist, position ->
            if (!isYtSyncEnabled() || !playlist.isYoutubePlaylist){
                Database.asyncTransaction {
                    Database.insert(mediaItem)
                    insert(
                        SongPlaylistMap(
                            songId = mediaItem.mediaId,
                            playlistId = insert(playlist).takeIf { it != -1L } ?: playlist.id,
                            position = position
                        ).default()
                    )
                }
            } else {
                CoroutineScope(Dispatchers.IO).launch {
                    addSongToYtPlaylist(playlist.id, position, playlist.browseId ?: "", mediaItem)
                }
            }
            onDismiss()
        },
        onShare = {
            val sendIntent = Intent().apply {
                action = Intent.ACTION_SEND
                type = "text/plain"
                putExtra(
                    Intent.EXTRA_TEXT,
                    //"https://music.youtube.com/watch?v=${mediaItem.mediaId}"
                    mediaItem.asSong.shareYTUrl
                )
            }

            context.startActivity(Intent.createChooser(sendIntent, null))
        },
        onGoToPlaylist = {
            navController.navigate(route = "${NavRoutes.localPlaylist.name}/$it")
            if (onGoToPlaylist != null) {
                onGoToPlaylist(it)
            }
        },
        onInfo = onInfo,
        disableScrollingText = disableScrollingText,
    )
}


@UnstableApi
@Composable
fun FolderItemMenu(
    folder: Folder,
    thumbnailSizeDp: Dp,
    onDismiss: () -> Unit,
    onEnqueue: () -> Unit,
    onBlacklist: () -> Unit,
    disableScrollingText: Boolean
) {
    val density = LocalDensity.current

    Menu(
        modifier = Modifier
            .onPlaced { with(density) { it.size.height.toDp() } }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()

        ) {
            Image(
                painter = painterResource(R.drawable.chevron_down),
                contentDescription = null,
                colorFilter = ColorFilter.tint(colorPalette().text),
                modifier = Modifier
                    .absoluteOffset(0.dp, -10.dp)
                    .align(Alignment.TopCenter)
                    .size(30.dp)
                    .clickable { onDismiss() }
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(end = 12.dp)
        ) {
            FolderItem(folder, thumbnailSizeDp, disableScrollingText = disableScrollingText)

        }

        Spacer(
            modifier = Modifier
                .height(8.dp)
        )

        MenuEntry(
            icon = R.drawable.enqueue,
            text = stringResource(R.string.enqueue),
            onClick = {
                onDismiss()
                onEnqueue()
            }
        )
        MenuEntry(
            icon = R.drawable.alert_circle,
            text = stringResource(R.string.add_to_blacklist),
            onClick = {
                onDismiss()
                onBlacklist()
            }
        )
    }
}

@ExperimentalSerializationApi
@ExperimentalTextApi
@SuppressLint("SuspiciousIndentation")
@UnstableApi
@ExperimentalAnimationApi
@Composable
fun MediaItemMenu(
    navController: NavController,
    onDismiss: () -> Unit,
    mediaItem: MediaItem,
    modifier: Modifier = Modifier,
    onGoToEqualizer: (() -> Unit)? = null,
    onShowSleepTimer: (() -> Unit)? = null,
    onStartRadio: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onEnqueue: ((Queues) -> Unit)? = null,
    onHideFromDatabase: (() -> Unit)? = null,
    onDeleteFromDatabase: (() -> Unit)? = null,
    onRemoveFromQueue: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onAddToPreferites: (() -> Unit)?,
    onAddToPlaylist: ((Playlist, Int) -> Unit)? = null,
    onGoToAlbum: ((String) -> Unit)? = null,
    onGoToArtist: ((String) -> Unit)? = null,
    onRemoveFromQuickPicks: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onGoToPlaylist: ((Long) -> Unit)? = null,
    onMatchingSong: (() -> Unit)? = null,
    onInfo: (() -> Unit)? = null,
    onSelectUnselect: (() -> Unit)? = null,
    disableScrollingText: Boolean,
    onBlacklist: (() -> Unit)? = null,
) {
    val density = LocalDensity.current

    val binder = LocalPlayerServiceBinder.current
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current

    val isLocal by remember { derivedStateOf { mediaItem.isLocal } }

    var isViewingPlaylists by remember {
        mutableStateOf(false)
    }

    var showSelectDialogListenOn by remember {
        mutableStateOf(false)
    }

    var height by remember {
        mutableStateOf(0.dp)
    }

    var albumInfo by remember(mediaItem.mediaId) {
        mutableStateOf(mediaItem.mediaMetadata.extras?.getString("albumId")?.let { albumId ->
            Info(albumId, null)
        })
    }

    var artistsInfo by remember(mediaItem.mediaId) {
        mutableStateOf(
            mediaItem.mediaMetadata.extras?.getStringArrayList("artistNames")?.let { artistNames ->
                mediaItem.mediaMetadata.extras?.getStringArrayList("artistIds")?.let { artistIds ->
                    artistNames.zip(artistIds).map { (authorName, authorId) ->
                        Info(authorId, authorName)
                    }
                }
            }
        )
    }

    var artistLookupRequested by remember(mediaItem.mediaId) { mutableStateOf(false) }
    var artistChoices by remember(mediaItem.mediaId) { mutableStateOf<List<Info>>(emptyList()) }

    LaunchedEffect(mediaItem.mediaId, artistLookupRequested) {
        if (!artistLookupRequested || isLocal || onGoToArtist == null) return@LaunchedEffect
        val artists = try {
            withContext(Dispatchers.IO) {
                val extras = mediaItem.mediaMetadata.extras
                val ids = extras?.getStringArrayList("artistIds").orEmpty()
                val names = extras?.getStringArrayList("artistNames").orEmpty()
                val fromMetadata = ids.mapIndexedNotNull { index, id ->
                    id.takeIf { it.isNotBlank() }?.let {
                        Info(it, if (ids.size == names.size) names[index] else null)
                    }
                }.distinctBy { it.id }
                if (fromMetadata.size == 1 ||
                    (fromMetadata.isNotEmpty() && fromMetadata.all { !it.name.isNullOrBlank() })) {
                    fromMetadata
                } else {
                    val fromDatabase = Database.songArtistInfo(mediaItem.mediaId).orEmpty()
                        .filter { it.id.isNotBlank() }.distinctBy { it.id }
                    if (fromDatabase.size == 1 ||
                        (fromDatabase.isNotEmpty() && fromDatabase.all { !it.name.isNullOrBlank() })) {
                        fromDatabase
                    } else {
                        // Some songs only have the artist display name locally.
                        // Resolve the original song ID using RiPlay's existing YouTube Music API.
                        kotlinx.coroutines.withTimeoutOrNull(8000L) {
                            Environment.song(mediaItem.mediaId)?.getOrNull()?.authors
                                ?.mapNotNull { author ->
                                    author.endpoint?.browseId?.takeIf { it.isNotBlank() }?.let {
                                        Info(it, author.name)
                                    }
                                }?.distinctBy { it.id }.orEmpty()
                        }.orEmpty()
                    }
                }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Timber.w(error, "Artist lookup failed")
            emptyList()
        }
        artistLookupRequested = false
        when (artists.size) {
            0 -> SmartMessage(
                context.resources.getString(R.string.song_menu_artist_unavailable),
                context = context,
                type = PopupType.Error
            )
            1 -> {
                onDismiss()
                onGoToArtist(artists.first().id)
            }
            else -> artistChoices = artists.map { info ->
                if (info.name.isNullOrBlank()) info.copy(name = info.id) else info
            }
        }
    }

    var likedAt by remember {
        mutableStateOf<Long?>(null)
    }


    var artistsList by persistList<Artist?>("home/artists")
    var artistIds = remember(mediaItem.mediaId) { mutableListOf("") }

    LaunchedEffect(Unit, mediaItem.mediaId) {
        withContext(Dispatchers.IO) {
            if (albumInfo?.id.isNullOrEmpty())
                albumInfo = Database.songAlbumInfo(mediaItem.mediaId)
            if (artistsInfo.isNullOrEmpty())
                artistsInfo = Database.songArtistInfo(mediaItem.mediaId)

            artistsInfo?.forEach { info ->
                if (info.id.isNotEmpty()) artistIds.add(info.id)
            }
            Database.getArtistsList(artistIds).collect { artistsList = it }
        }
    }

    LaunchedEffect(Unit, mediaItem.mediaId) {
        Database.likedAt(mediaItem.mediaId).collect { likedAt = it }
    }

    var showCircularSlider by remember {
        mutableStateOf(false)
    }

    var showDialogChangeSongTitle by remember {
        mutableStateOf(false)
    }

    var showDialogChangeSongArtist by remember {
        mutableStateOf(false)
    }

    var songSaved by remember {
        mutableStateOf(0)
    }
    LaunchedEffect(Unit, mediaItem.mediaId) {
        withContext(Dispatchers.IO) {
            songSaved = Database.songExist(mediaItem.mediaId)
        }
    }

    if (showDialogChangeSongTitle)
        InputTextDialog(
            onDismiss = { showDialogChangeSongTitle = false },
            title = stringResource(R.string.update_title),
            value = mediaItem.mediaMetadata.title.toString(),
            placeholder = stringResource(R.string.title),
            setValue = {
                if (it.isNotEmpty()) {
                    Database.asyncTransaction {
                        updateSongTitle(mediaItem.mediaId, it)
                    }
                }
            },
            prefix = MODIFIED_PREFIX
        )

    if (showDialogChangeSongArtist)
        InputTextDialog(
            onDismiss = { showDialogChangeSongArtist = false },
            title = stringResource(R.string.update_authors),
            value = mediaItem.mediaMetadata.artist.toString(),
            placeholder = stringResource(R.string.authors),
            setValue = {
                if (it.isNotEmpty()) {
                    Database.asyncTransaction {
                        updateSongArtist(mediaItem.mediaId, it)
                    }
                }
            }
        )

    AnimatedContent(
        targetState = isViewingPlaylists,
        transitionSpec = {
            val animationSpec = tween<IntOffset>(400)
            val slideDirection = if (targetState) AnimatedContentTransitionScope.SlideDirection.Left
            else AnimatedContentTransitionScope.SlideDirection.Right

            slideIntoContainer(slideDirection, animationSpec) togetherWith
                    slideOutOfContainer(slideDirection, animationSpec)
        }, label = ""
    ) { currentIsViewingPlaylists ->
        val appearanceSettingsManager = LocalAppearanceSettingsManager.current
        val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value

        val appSettingsManager = LocalAppSettingsManager.current
        val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value

        val isNetworkConnected = rememberIsNetworkConnected()
        if (currentIsViewingPlaylists) {
            val sortBy = appSettings.playlistSortBy
            val sortOrder = appSettings.playlistSortOrder
            var filter: String? by rememberSaveable { mutableStateOf(null) }

            val playlistPreviews by remember {
                Database.playlistPreviews(sortBy, sortOrder)
            }.collectAsState(initial = emptyList(), context = Dispatchers.IO)

            var playlistPreviewsFiltered by remember { mutableStateOf(playlistPreviews)}

            LaunchedEffect(Unit, filter, playlistPreviews) {
                Timber.d("MediaItemMenu filter $filter")
                playlistPreviewsFiltered = if (filter != null)
                playlistPreviews.filter { it.playlist.name.contains(filter.toString(), true) }
                else playlistPreviews
            }

            val playlistIds by remember {
                Database.getPlaylistsWithSong(mediaItem.mediaId)
            }.collectAsState(initial = emptyList(), context = Dispatchers.IO)

            val pinnedPlaylists = playlistPreviewsFiltered.filter {
                it.playlist.name.startsWith(PINNED_PREFIX, 0, true)
                        && if (rememberIsNetworkConnected()) !(it.playlist.isYoutubePlaylist && !it.playlist.isEditable) else !it.playlist.isYoutubePlaylist
            }
            val youtubePlaylists = playlistPreviewsFiltered.filter { it.playlist.isEditable && it.playlist.isYoutubePlaylist && !it.playlist.name.startsWith(PINNED_PREFIX) }

            val unpinnedPlaylists = playlistPreviewsFiltered.filter {
                !it.playlist.name.startsWith(PINNED_PREFIX, 0, true) &&
                !it.playlist.name.startsWith(MONTHLY_PREFIX, 0, true) &&
                        !it.playlist.isYoutubePlaylist
            }

            var isCreatingNewPlaylist by rememberSaveable {
                mutableStateOf(false)
            }

            if (isCreatingNewPlaylist && onAddToPlaylist != null) {
                InputTextDialog(
                    onDismiss = { isCreatingNewPlaylist = false },
                    title = stringResource(R.string.enter_the_playlist_name),
                    value = "",
                    placeholder = stringResource(R.string.enter_the_playlist_name),
                    setValue = { text ->
                        onDismiss()
                        onAddToPlaylist(Playlist(name = text), 0)
                    }
                )

            }

            BackHandler(enabled = isViewingPlaylists) {
                isViewingPlaylists = false
            }

            var searching by rememberSaveable { mutableStateOf(false) }

//            var thumbnailRoundness by rememberPreference(
//                THUMBNAIL_ROUNDNESS.key,
//                ThumbnailRoundness.Light
//            )
            val thumbnailRoundness = appearanceSettings.thumbnailRoundness

            Menu(
                modifier = modifier
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .fillMaxWidth()
                ) {
                    IconButton(
                        onClick = { isViewingPlaylists = false },
                        icon = R.drawable.chevron_back,
                        color = colorPalette().textSecondary,
                        modifier = Modifier
                            .padding(all = 4.dp)
                            .size(20.dp)
                    )

                    IconButton(
                        onClick = { searching = !searching },
                        icon = R.drawable.search_circle,
                        color = colorPalette().textSecondary,
                        modifier = Modifier
                            .padding(all = 4.dp)
                            .size(20.dp)
                    )

                    if (onAddToPlaylist != null) {
                        SecondaryTextButton(
                            text = stringResource(R.string.new_playlist),
                            onClick = { isCreatingNewPlaylist = true },
                            alternative = true
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .fillMaxWidth()
                ) {
                    AnimatedVisibility(visible = searching) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier
                                //.requiredHeight(30.dp)
                                .padding(all = 10.dp)
                                .fillMaxWidth()
                        ) {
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
                                                style = typography().xs.semiBold.secondary.copy(color = colorPalette().textDisabled)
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

                if (pinnedPlaylists.isNotEmpty()) {
                    BasicText(
                        text = stringResource(R.string.pinned_playlists),
                        style = typography().m.semiBold,
                        modifier = modifier.padding(start = 20.dp, top = 5.dp)
                    )

                    onAddToPlaylist?.let { onAddToPlaylist ->
                        pinnedPlaylists.forEach { playlistPreview ->
                            MenuEntry(
                                icon = if (playlistIds.contains(playlistPreview.playlist.id)) R.drawable.checkmark else R.drawable.add_in_playlist,
                                text = cleanPrefix(playlistPreview.playlist.name),
                                secondaryText = "${playlistPreview.songCount} " + stringResource(R.string.songs),
                                onClick = {
                                    onDismiss()
                                    onAddToPlaylist(playlistPreview.playlist, playlistPreview.songCount)
                                },
                                trailingContent = {
                                    if (playlistPreview.playlist.name.startsWith(PIPED_PREFIX, 0, true))
                                        Image(
                                            painter = painterResource(R.drawable.piped_logo),
                                            contentDescription = null,
                                            colorFilter = ColorFilter.tint(colorPalette().red),
                                            modifier = Modifier
                                                .size(18.dp)
                                        )
                                    if (playlistPreview.playlist.isYoutubePlaylist) {
                                        Image(
                                            painter = painterResource(R.drawable.internet),
                                            contentDescription = null,
                                            colorFilter = ColorFilter.tint(
                                                Color.Red.copy(0.75f).compositeOver(Color.White)
                                            ),
                                            modifier = Modifier
                                                .size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        icon = R.drawable.open,
                                        color = colorPalette().text,
                                        onClick = {
                                            if (onGoToPlaylist != null) {
                                                onGoToPlaylist(playlistPreview.playlist.id)
                                                onDismiss()
                                            }
                                            navController.navigate(route = "${NavRoutes.localPlaylist.name}/${playlistPreview.playlist.id}")
                                        },
                                        modifier = Modifier
                                            .size(24.dp)
                                    )
                                }
                            )
                        }
                    }
                }

                if (youtubePlaylists.isNotEmpty() && rememberIsNetworkConnected()) {
                    BasicText(
                        text = stringResource(R.string.ytm_playlists),
                        style = typography().m.semiBold,
                        modifier = Modifier.padding(start = 20.dp, top = 5.dp)
                    )

                    onAddToPlaylist?.let { onAddToPlaylist ->
                        youtubePlaylists.forEach { playlistPreview ->
                            MenuEntry(
                                icon = if (playlistIds.contains(playlistPreview.playlist.id)) R.drawable.checkmark else R.drawable.add_in_playlist,
                                text = cleanPrefix(playlistPreview.playlist.name),
                                secondaryText = "${playlistPreview.songCount} " + stringResource(R.string.songs),
                                onClick = {
                                    onDismiss()
                                    onAddToPlaylist(playlistPreview.playlist, playlistPreview.songCount)
                                },
                                trailingContent = {
                                    IconButton(
                                        icon = R.drawable.open,
                                        color = colorPalette().text,
                                        onClick = {
                                            if (onGoToPlaylist != null) {
                                                onGoToPlaylist(playlistPreview.playlist.id)
                                                onDismiss()
                                            }
                                            navController.navigate(route = "${NavRoutes.localPlaylist.name}/${playlistPreview.playlist.id}")
                                        },
                                        modifier = Modifier
                                            .size(24.dp)
                                    )
                                }
                            )
                        }
                    }
                }

                if (unpinnedPlaylists.isNotEmpty()) {
                    BasicText(
                        text = stringResource(R.string.playlists),
                        style = typography().m.semiBold,
                        modifier = modifier.padding(start = 20.dp, top = 5.dp)
                    )

                    onAddToPlaylist?.let { onAddToPlaylist ->
                        unpinnedPlaylists.forEach { playlistPreview ->
                            MenuEntry(
                                icon = if (playlistIds.contains(playlistPreview.playlist.id)) R.drawable.checkmark else R.drawable.add_in_playlist,
                                text = cleanPrefix(playlistPreview.playlist.name),
                                secondaryText = "${playlistPreview.songCount} " + stringResource(R.string.songs),
                                onClick = {
                                    onDismiss()
                                    onAddToPlaylist(playlistPreview.playlist, playlistPreview.songCount)
                                },
                                trailingContent = {
                                    if (playlistPreview.playlist.name.startsWith(PIPED_PREFIX, 0, true))
                                        Image(
                                            painter = painterResource(R.drawable.piped_logo),
                                            contentDescription = null,
                                            colorFilter = ColorFilter.tint(colorPalette().red),
                                            modifier = Modifier
                                                .size(18.dp)
                                        )

                                    IconButton(
                                        icon = R.drawable.open,
                                        color = colorPalette().text,
                                        onClick = {
                                            if (onGoToPlaylist != null) {
                                                onGoToPlaylist(playlistPreview.playlist.id)
                                                onDismiss()
                                            }
                                            navController.navigate(route = "${NavRoutes.localPlaylist.name}/${playlistPreview.playlist.id}")
                                        },
                                        modifier = Modifier
                                            .size(24.dp)
                                    )

                                }
                            )
                        }
                    }
                }
            }
        } else {
            Menu(
                modifier = modifier
                    .onPlaced { height = with(density) { it.size.height.toDp() } }
            ) {
                val thumbnailSizeDp = Dimensions.thumbnails.song + 20.dp
                val thumbnailSizePx = thumbnailSizeDp.px
                val thumbnailArtistSizeDp = Dimensions.thumbnails.song + 10.dp
                val thumbnailArtistSizePx = thumbnailArtistSizeDp.px

                var showFastShare by remember { mutableStateOf(false) }
                FastShare(
                    showFastShare,
                    showLinks = false,
                    showShareWith = false,
                    onDismissRequest = { showFastShare = false },
                    content = mediaItem
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()

                ) {
                    Image(
                        painter = painterResource(R.drawable.chevron_down),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(colorPalette().text),
                        modifier = Modifier
                            .absoluteOffset(0.dp, -10.dp)
                            .align(Alignment.TopCenter)
                            .size(30.dp)
                            .clickable { onDismiss() }
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(end = 12.dp)
                ) {
                    SongItem(
                        mediaItem = mediaItem,
                        thumbnailUrl = mediaItem.mediaMetadata.artworkUri.toString().toThumbnail(thumbnailSizePx)
                            ?.toString(),
                        thumbnailSizeDp = thumbnailSizeDp,
                        modifier = Modifier
                            .weight(1f),
                        //disableScrollingText = disableScrollingText
                    )


                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            icon = getLikeState(mediaItem.mediaId),
                            color = colorPalette().favoritesIcon,
                            onClick = {
                                if (!isNetworkConnected && isYtSyncEnabled()) {
                                    SmartMessage(appContext().resources.getString(R.string.no_connection), context = appContext(), type = PopupType.Error)
                                } else if (!isYtSyncEnabled()){
                                    Database.asyncTransaction {
                                        mediaItemToggleLike(mediaItem)
                                    }
                                } else {
                                    CoroutineScope(Dispatchers.IO).launch {
                                        addToOnlineLikedSong(mediaItem)
                                    }
                                }
                            },
                            onLongClick = {
                                if (!isNetworkConnected && isYtSyncEnabled()) {
                                    SmartMessage(appContext().resources.getString(R.string.no_connection), context = appContext(), type = PopupType.Error)
                                } else if (!isYtSyncEnabled()){
                                    Database.asyncTransaction {
                                        if (like(mediaItem.mediaId, setDisLikeState(likedAt)) == 0) {
                                            Database.insert(mediaItem, Song::toggleDislike)
                                        }
                                    }
                                } else {
                                    CoroutineScope(Dispatchers.IO).launch {
                                        // currently disliking can not be implemented for syncing so just unliking songs
                                        removeFromOnlineLikedSong(mediaItem)
                                    }
                                }
                            },
                            modifier = Modifier
                                .padding(all = 4.dp)
                                .size(24.dp)
                        )

                        if (!isLocal) IconButton(
                            icon = R.drawable.share_social,
                            color = colorPalette().text,
                            onClick = { onShare?.invoke() },
                            modifier = Modifier
                                .padding(all = 4.dp)
                                .size(24.dp)
                        )

                    }

                }
/*
                if (artistsList.isNotEmpty())
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(start = 12.dp, end = 12.dp)
                            .fillMaxWidth()
                            //.border(BorderStroke(1.dp, Color.Red))
                            .background(colorPalette().background1)
                    ) {
                        artistsList.forEach { artist ->
                            if (artist != null) {
                                ArtistItem(
                                    artist = artist,
                                    showName = false,
                                    thumbnailSizePx = thumbnailArtistSizePx,
                                    thumbnailSizeDp = thumbnailArtistSizeDp,
                                    alternative = true,
                                    modifier = Modifier
                                        .clickable(onClick = {
                                            if (onGoToArtist != null) {
                                                onDismiss()
                                                onGoToArtist(artist.id)
                                            }
                                        })
                                )
                            }
                        }
                    }



                Spacer(
                    modifier = Modifier
                        .height(8.dp)
                )

                Spacer(
                    modifier = Modifier
                        .alpha(0.5f)
                        .align(Alignment.CenterHorizontally)
                        .background(colorPalette().textDisabled)
                        .height(1.dp)
                        .fillMaxWidth(1f)
                )
*/
                Spacer(
                    modifier = Modifier
                        .height(8.dp)
                )

                onSelectUnselect?.let { onSelectUnselect ->
                    MenuEntry(
                        icon = R.drawable.checked,
                        text = "${stringResource(R.string.item_select)}/${stringResource(R.string.item_deselect)}",
                        onClick = {
                            onDismiss()
                            onSelectUnselect()
                        }
                    )
                }

                if (!isLocal) onInfo?.let { onInfo ->
                    MenuEntry(
                        icon = R.drawable.information,
                        text = stringResource(R.string.information),
                        onClick = {
                            onDismiss()
                            onInfo()
                        }
                    )
                }

                // Resolve the artist only when requested.
                if (!isLocal && onGoToArtist != null) {
                    MenuEntry(
                        icon = R.drawable.music_artist,
                        text = stringResource(
                            if (artistLookupRequested) R.string.song_menu_artist_loading
                            else R.string.song_menu_view_artist
                        ),
                        onClick = { artistLookupRequested = true }
                    )
                    if (artistChoices.isNotEmpty()) {
                        SelectorDialog(
                            title = stringResource(R.string.song_menu_choose_artist),
                            onDismiss = { artistChoices = emptyList() },
                            values = artistChoices,
                            onValueSelected = { artistId ->
                                artistChoices = emptyList()
                                onDismiss()
                                onGoToArtist(artistId)
                            }
                        )
                    }
                }

                if (!isLocal) onGoToAlbum?.let { onGoToAlbum ->
                    albumInfo?.let { (albumId) ->
                        MenuEntry(
                            icon = R.drawable.music_album,
                            text = stringResource(R.string.go_to_album),
                            onClick = {
                                onDismiss()
                                onGoToAlbum(albumId)
                            }
                        )
                    }
                }

                if (!isLocal) {
                    MenuEntry(
                        icon = R.drawable.get_app,
                        text = stringResource(R.string.share_with_external_app),
                        onClick = {
                            showFastShare = true
                        }
                    )
                }

                if (!isLocal && songSaved > 0) {
                    MenuEntry(
                        icon = R.drawable.title_edit,
                        text = stringResource(R.string.update_title),
                        onClick = {
                            showDialogChangeSongTitle = true
                        }
                    )
                    MenuEntry(
                        icon = R.drawable.title_edit,
                        text = stringResource(R.string.update_authors),
                        onClick = {
                            showDialogChangeSongArtist = true
                        }
                    )
                }

                if (!isLocal) onStartRadio?.let { onStartRadio ->
                    MenuEntry(
                        icon = R.drawable.radio,
                        text = stringResource(R.string.start_radio),
                        onClick = {
                            onDismiss()
                            onStartRadio()
                        }
                    )
                }

                onPlayNext?.let { onPlayNext ->
                    MenuEntry(
                        icon = R.drawable.play_skip_forward,
                        text = stringResource(R.string.play_next),
                        onClick = {
                            onDismiss()
                            onPlayNext()
                        }
                    )
                }

                onEnqueue?.let { onEnqueue ->
                    var isViewingQueues by remember { mutableStateOf(false) }
                    AnimatedContent(
                        targetState = isViewingQueues,
                        transitionSpec = {
                            val animationSpec = tween<IntOffset>(400)
                            val slideDirection = if (targetState) AnimatedContentTransitionScope.SlideDirection.Left
                            else AnimatedContentTransitionScope.SlideDirection.Right

                            slideIntoContainer(slideDirection, animationSpec) togetherWith
                                    slideOutOfContainer(slideDirection, animationSpec)
                        }, label = ""
                    ) { currentIsViewingQueues ->
                        BackHandler(
                            enabled = isViewingQueues
                        ) { isViewingQueues = false }
                        if (currentIsViewingQueues) {
                            val queueslist by Database.queues().collectAsState( emptyList())
                            Menu(
                                modifier = modifier
                                    .requiredHeight(height)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                        .fillMaxWidth()
                                ) {
                                    IconButton(
                                        onClick = { isViewingQueues = false },
                                        icon = R.drawable.chevron_back,
                                        color = colorPalette().textSecondary,
                                        modifier = Modifier
                                            .padding(all = 4.dp)
                                            .size(20.dp)
                                    )

                                    Text(
                                        stringResource(R.string.enqueue),
                                        color = colorPalette().textSecondary
                                    )

                                    SecondaryTextButton(
                                        text = "New queue",//stringResource(R.string.new_playlist),
                                        onClick = {
                                            //isCreatingNewPlaylist = true
                                        },
                                        alternative = true
                                    )

                                }


                                MenuEntry(
                                    icon = R.drawable.enqueue,
                                    text = defaultQueue().title.toString(),
                                    secondaryText = "1 " + stringResource(R.string.songs),
                                    onClick = {
                                        onDismiss()
                                        onEnqueue(defaultQueue())
                                    }
                                )

                                queueslist.forEach { queue ->
                                    MenuEntry(
                                        icon = R.drawable.enqueue,
                                        text = queue.title.toString(),
                                        secondaryText = "1 " + stringResource(R.string.songs),
                                        onClick = {
                                            onDismiss()
                                            onEnqueue(queue)
                                        }
                                    )
                                }
                            }
                        } else {
                            SubMenuEntry(
                                icon = R.drawable.enqueue,
                                text = stringResource(R.string.enqueue),
                                onClick = {
//                            onDismiss()
//                            onEnqueue()
                                    isViewingQueues = true
                                }
                            )
                        }
                    }
                }

                onGoToEqualizer?.let { onGoToEqualizer ->
                    MenuEntry(
                        icon = R.drawable.equalizer,
                        text = stringResource(R.string.equalizer),
                        onClick = {
                            onDismiss()
                            onGoToEqualizer()
                        }
                    )
                }


                onShowSleepTimer?.let {
                    val binder = LocalPlayerServiceBinder.current
                    var isShowingSleepTimerDialog by remember {
                        mutableStateOf(false)
                    }

                    val sleepTimerMillisLeft by (binder?.sleepTimerMillisLeft
                        ?: flowOf(null))
                        .collectAsState(initial = null)

                    val positionAndDurationState = rememberPlayerPositionAndDurationState(binder)
                    val timeRemaining by remember {
                        derivedStateOf {
                            positionAndDurationState.value.second.toInt() - positionAndDurationState.value.first.toInt()
                        }
                    }

                    Timber.d("SleepTimer sleepTimerMillisLeft $sleepTimerMillisLeft timeRemaining $timeRemaining")

                    if (isShowingSleepTimerDialog) {
                        if (sleepTimerMillisLeft != null) {
                            ConfirmationDialog(
                                text = stringResource(R.string.stop_sleep_timer),
                                cancelText = stringResource(R.string.no),
                                confirmText = stringResource(R.string.stop),
                                onDismiss = { isShowingSleepTimerDialog = false },
                                onConfirm = {
                                    binder?.cancelAutoCloseTimer()
                                    onDismiss()
                                }
                            )
                        } else {
                            DefaultDialog(
                                onDismiss = { isShowingSleepTimerDialog = false }
                            ) {
                                var amount by remember {
                                    mutableIntStateOf(1)
                                }

                                BasicText(
                                    text = stringResource(R.string.set_sleep_timer),
                                    style = typography().s.semiBold,
                                    modifier = Modifier
                                        .padding(vertical = 8.dp, horizontal = 24.dp)
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(
                                        space = 16.dp,
                                        alignment = Alignment.CenterHorizontally
                                    ),
                                    modifier = Modifier
                                        .padding(vertical = 10.dp)
                                ) {
                                    if (!showCircularSlider) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .alpha(if (amount <= 1) 0.5f else 1f)
                                                .clip(CircleShape)
                                                .clickable(enabled = amount > 1) { amount-- }
                                                .size(48.dp)
                                                .background(colorPalette().background0)
                                        ) {
                                            BasicText(
                                                text = "-",
                                                style = typography().xs.semiBold
                                            )
                                        }

                                        Box(contentAlignment = Alignment.Center) {
                                            BasicText(
                                                text = stringResource(
                                                    R.string.left,
                                                    formatAsDuration(amount * 5 * 60 * 1000L)
                                                ),
                                                style = typography().s.semiBold,
                                                modifier = Modifier
                                                    .clickable {
                                                        showCircularSlider = !showCircularSlider
                                                    }
                                            )
                                        }

                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .alpha(if (amount >= 60) 0.5f else 1f)
                                                .clip(CircleShape)
                                                .clickable(enabled = amount < 60) { amount++ }
                                                .size(48.dp)
                                                .background(colorPalette().background0)
                                        ) {
                                            BasicText(
                                                text = "+",
                                                style = typography().xs.semiBold
                                            )
                                        }

                                    } else {
                                        CircularSlider(
                                            stroke = 40f,
                                            thumbColor = colorPalette().accent,
                                            text = formatAsDuration(amount * 5 * 60 * 1000L),
                                            modifier = Modifier
                                                .size(300.dp),
                                            onChange = {
                                                amount = (it * 120).toInt()
                                            }
                                        )
                                    }
                                }

                                if (timeRemaining > 0)
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        modifier = Modifier
                                            .padding(bottom = 20.dp)
                                            .fillMaxWidth()
                                    ) {
                                        SecondaryTextButton(
                                            text = stringResource(R.string.set_to) + " "
                                                    + formatAsDuration(timeRemaining.toLong() )
                                                    + " " + stringResource(R.string.end_of_song),
                                            onClick = {
                                                binder?.startAutoCloseTimer(timeRemaining.toLong() )
                                                isShowingSleepTimerDialog = false
                                            }
                                        )
                                    }

                                Row(
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                ) {

                                    IconButton(
                                        onClick = { showCircularSlider = !showCircularSlider },
                                        icon = R.drawable.time,
                                        color = colorPalette().text
                                    )
                                    IconButton(
                                        onClick = { isShowingSleepTimerDialog = false },
                                        icon = R.drawable.close,
                                        color = colorPalette().text
                                    )
                                    IconButton(
                                        enabled = amount > 0,
                                        onClick = {
                                            binder?.startAutoCloseTimer(amount * 5 * 60 * 1000L)
                                            isShowingSleepTimerDialog = false
                                        },
                                        icon = R.drawable.checkmark,
                                        color = colorPalette().accent
                                    )
                                }
                            }
                        }
                    }

                    MenuEntry(
                        icon = R.drawable.sleep,
                        text = stringResource(R.string.sleep_timer),
                        onClick = { isShowingSleepTimerDialog = true },
                        secondaryText = sleepTimerMillisLeft?.let {
                            stringResource(
                                R.string.left,
                                formatAsDuration(it)
                            )
                        },
                        trailingContent = sleepTimerMillisLeft?.let {
                            {
                                BasicText(
                                    text = stringResource(R.string.sleeptimer_stop),
//                                    text = stringResource(
//                                        R.string.left,
//                                        formatAsDuration(it)
//                                    ) + " / " +
//                                            now()
//                                                .plusSeconds(it / 1000)
//                                                .format(DateTimeFormatter.ofPattern("HH:mm:ss")) + " " +
//                                            stringResource(R.string.sleeptimer_stop),
                                    style = typography().xxs.medium,
                                    modifier = modifier
                                        .background(
                                            color = colorPalette().background0,
                                            shape = getRoundnessShape()
                                        )
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                        .animateContentSize()
                                )
                            }
                        }
                    )
                }

                if (onAddToPreferites != null)
                    MenuEntry(
                        icon = R.drawable.heart,
                        text = stringResource(R.string.add_to_favorites),
                        onClick = onAddToPreferites
                    )

                if (onMatchingSong != null)
                    MenuEntry(
                        icon = R.drawable.random,
                        text = stringResource(R.string.match_song),
                        onClick = { onMatchingSong() }
                    )

                if (onAddToPlaylist != null) {
                    MenuEntry(
                        icon = R.drawable.add_in_playlist,
                        text = stringResource(R.string.add_to_playlist),
                        onClick = { isViewingPlaylists = true },
                        trailingContent = {
                            Image(
                                painter = painterResource(R.drawable.chevron_forward),
                                contentDescription = null,
                                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                                    colorPalette().textSecondary
                                ),
                                modifier = Modifier
                                    .size(16.dp)
                            )
                        }
                    )
                }
                /*
                onGoToAlbum?.let { onGoToAlbum ->
                    albumInfo?.let { (albumId) ->
                        MenuEntry(
                            icon = R.drawable.disc,
                            text = stringResource(R.string.go_to_album),
                            onClick = {
                                onDismiss()
                                onGoToAlbum(albumId)
                            }
                        )
                    }
                }
                 */

                //println("mediaItem in MediaItemMenu onGoToAlbum  ALBUMiD ${mediaItem.mediaMetadata.extras?.getString("albumId")}")
                //println("mediaItem in MediaItemMenu onGoToAlbum  albumInfo ${albumInfo?.id}")



                if (!isLocal) MenuEntry(
                    icon = R.drawable.play,
                    text = stringResource(R.string.listen_on),
                    onClick = { showSelectDialogListenOn = true }
                )

                if (showSelectDialogListenOn)
                    SelectorDialog(
                        title = stringResource(R.string.listen_on),
                        onDismiss = { showSelectDialogListenOn = false },
                        values = listOf(
                            Info(
                                "https://youtube.com/watch?v=${mediaItem.mediaId}",
                                stringResource(R.string.listen_on_youtube)
                            ),
                            Info(
                                "https://music.youtube.com/watch?v=${mediaItem.mediaId}",
                                stringResource(R.string.listen_on_youtube_music)
                            ),
                            Info(
                                "https://piped.kavin.rocks/watch?v=${mediaItem.mediaId}&playerAutoPlay=true",
                                stringResource(R.string.listen_on_piped)
                            ),
                            Info(
                                "https://yewtu.be/watch?v=${mediaItem.mediaId}&autoplay=1",
                                stringResource(R.string.listen_on_invidious)
                            )
                        ),
                        onValueSelected = {
                            binder?.hybridPlayer?.pause()
                            showSelectDialogListenOn = false
                            uriHandler.openUri(it)
                        }
                    )
                /*
                                if (!isLocal) MenuEntry(
                                    icon = R.drawable.play,
                                    text = stringResource(R.string.listen_on_youtube),
                                    onClick = {
                                        onDismiss()
                                        binder?.player?.pause()
                                        uriHandler.openUri("https://youtube.com/watch?v=${mediaItem.mediaId}")
                                    }
                                )

                                val ytNonInstalled = stringResource(R.string.it_seems_that_youtube_music_is_not_installed)
                                if (!isLocal) MenuEntry(
                                    icon = R.drawable.musical_notes,
                                    text = stringResource(R.string.listen_on_youtube_music),
                                    onClick = {
                                        onDismiss()
                                        binder?.player?.pause()
                                        if (!launchYouTubeMusic(context, "watch?v=${mediaItem.mediaId}"))
                                            context.toast(ytNonInstalled)
                                    }
                                )


                                if (!isLocal) MenuEntry(
                                    icon = R.drawable.play,
                                    text = stringResource(R.string.listen_on_piped),
                                    onClick = {
                                        onDismiss()
                                        binder?.player?.pause()
                                        uriHandler.openUri("https://piped.kavin.rocks/watch?v=${mediaItem.mediaId}&playerAutoPlay=true&minimizeDescription=true")
                                    }
                                )
                                if (!isLocal) MenuEntry(
                                    icon = R.drawable.play,
                                    text = stringResource(R.string.listen_on_invidious),
                                    onClick = {
                                        onDismiss()
                                        binder?.player?.pause()
                                        uriHandler.openUri("https://yewtu.be/watch?v=${mediaItem.mediaId}&autoplay=1")
                                    }
                                )

                */

                onRemoveFromQueue?.let { onRemoveFromQueue ->
                    MenuEntry(
                        icon = R.drawable.trash,
                        text = stringResource(R.string.remove_from_queue),
                        onClick = {
                            onDismiss()
                            onRemoveFromQueue()
                        }
                    )
                }

                onRemoveFromPlaylist?.let { onRemoveFromPlaylist ->
                    MenuEntry(
                        icon = R.drawable.trash,
                        text = stringResource(R.string.remove_from_playlist),
                        onClick = {
                            onDismiss()
                            onRemoveFromPlaylist()
                        }
                    )
                }

                if (!isLocal) onHideFromDatabase?.let { onHideFromDatabase ->
                    MenuEntry(
                        icon = R.drawable.update,
                        text = stringResource(R.string.update),
                        onClick = onHideFromDatabase
                    )
                }

                onDeleteFromDatabase?.let { onDeleteFromDatabase ->
                    MenuEntry(
                        icon = R.drawable.trash,
                        text = stringResource(R.string.delete),
                        onClick = onDeleteFromDatabase
                    )
                }

                if (!isLocal) onRemoveFromQuickPicks?.let {
                    MenuEntry(
                        icon = R.drawable.trash,
                        text = stringResource(R.string.hide_from_quick_picks),
                        onClick = {
                            onDismiss()
                            onRemoveFromQuickPicks()
                        }
                    )
                }

                onBlacklist?.let {
                    MenuEntry(
                        icon = R.drawable.alert_circle,
                        text = stringResource(R.string.add_to_blacklist),
                        onClick = {
                            onDismiss()
                            onBlacklist()
                        }
                    )
                }

                if (isLocal) {

                    MenuEntry(
                        icon = R.drawable.ringtone,
                        text = stringResource(R.string.set_as_ringtone),
                        trailingContent = {
                            SetupWriteSettingsPermission(
                                onPermissionGranted = {}
                            )
                        },
                        onClick = {
                            CoroutineScope(Dispatchers.IO).launch {
                                val fileUri =
                                    getLocalFileUri(mediaItem.mediaId) ?: return@launch

                                val success = setRingtoneSmart(
                                    context = context,
                                    sourceFileUri = fileUri
                                )

                                if (success)
                                    SmartMessage(
                                        context.resources.getString(R.string.ringtone_successfully_set),
                                        context = context
                                    )
                                else
                                    SmartMessage(
                                        context.resources.getString(R.string.failed_to_set_ringtone),
                                        type = PopupType.Warning,
                                        context = context
                                    )

                            }
                            onDismiss()
                        }
                    )

                }

            }
        }
    }
}

@ExperimentalTextApi
@SuppressLint("SuspiciousIndentation")
@UnstableApi
@ExperimentalAnimationApi
@Composable
fun AddToPlaylistItemMenu(
    navController: NavController,
    onDismiss: () -> Unit,
    onAddToPlaylist: ((Playlist, Int) -> Unit),
    onRemoveFromPlaylist: ((Playlist) -> Unit),
    mediaItem: MediaItem,
    onGoToPlaylist: ((Long) -> Unit)? = null,
) {
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    var isCreatingNewPlaylist by rememberSaveable {
        mutableStateOf(false)
    }
    val context = LocalContext.current
    val configuration = LocalConfiguration.current

    val screenHeight = configuration.screenHeightDp.dp

    if (isCreatingNewPlaylist) {
        InputTextDialog(
            onDismiss = { isCreatingNewPlaylist = false },
            title = stringResource(R.string.enter_the_playlist_name),
            value = "",
            placeholder = stringResource(R.string.enter_the_playlist_name),
            setValue = { text ->
                onDismiss()
                onAddToPlaylist(Playlist(name = text), 0)
            }
        )
    }
    val sortBy = remember { appSettings.playlistSortBy }
    val sortOrder = remember { appSettings.playlistSortOrder }
    val playlistPreviews by remember {
        Database.playlistPreviews(sortBy, sortOrder)
    }.collectAsStateWithLifecycle(initialValue = emptyList(), context = Dispatchers.IO)

    val playlistIds by remember {
        Database.getPlaylistsWithSong(mediaItem.mediaId)
    }.collectAsStateWithLifecycle(initialValue = emptyList(), context = Dispatchers.IO)

    val pinnedPlaylists = playlistPreviews.filter {
        it.playlist.name.startsWith(PINNED_PREFIX, 0, true)
                && if (rememberIsNetworkConnected()) !(it.playlist.isYoutubePlaylist && !it.playlist.isEditable) else !it.playlist.isYoutubePlaylist
    }

    val youtubePlaylists = playlistPreviews.filter { it.playlist.isEditable && it.playlist.isYoutubePlaylist && !it.playlist.name.startsWith(PINNED_PREFIX) }

    val unpinnedPlaylists = playlistPreviews.filter {
        !it.playlist.name.startsWith(PINNED_PREFIX, 0, true) &&
                !it.playlist.name.startsWith(MONTHLY_PREFIX, 0, true) &&
                !it.playlist.isYoutubePlaylist
    }

    Menu(
        modifier = Modifier
            .requiredHeight(0.75*screenHeight)
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth()
        ) {
            IconButton(
                onClick = onDismiss,
                icon = R.drawable.chevron_back,
                color = colorPalette().textSecondary,
                modifier = Modifier
                    .padding(all = 4.dp)
                    .size(20.dp)
            )

            SecondaryTextButton(
                text = stringResource(R.string.new_playlist),
                onClick = { isCreatingNewPlaylist = true },
                alternative = true
            )
        }

        if (pinnedPlaylists.isNotEmpty()) {
            BasicText(
                text = stringResource(R.string.pinned_playlists),
                style = typography().m.semiBold,
                modifier = Modifier.padding(start = 20.dp, top = 5.dp)
            )

            onAddToPlaylist.let { onAddToPlaylist ->
                pinnedPlaylists.forEach { playlistPreview ->
                    MenuEntry(
                        icon = if (playlistIds.contains(playlistPreview.playlist.id)) R.drawable.checkmark else R.drawable.add_in_playlist,
                        text = cleanPrefix(playlistPreview.playlist.name),
                        secondaryText = "${playlistPreview.songCount} " + stringResource(R.string.songs),
                        onClick = {
                            if (playlistIds.contains(playlistPreview.playlist.id)){
                                onRemoveFromPlaylist(playlistPreview.playlist)
                            } else onAddToPlaylist(playlistPreview.playlist, playlistPreview.songCount)
                        },
                        trailingContent = {
                            if (playlistPreview.playlist.name.startsWith(PIPED_PREFIX, 0, true))
                                Image(
                                    painter = painterResource(R.drawable.piped_logo),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(colorPalette().red),
                                    modifier = Modifier
                                        .size(18.dp)
                                )
                            if (playlistPreview.playlist.isYoutubePlaylist) {
                                Image(
                                    painter = painterResource(R.drawable.internet),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(
                                        Color.Red.copy(0.75f).compositeOver(Color.White)
                                    ),
                                    modifier = Modifier
                                        .size(18.dp)
                                )
                            }
                            IconButton(
                                icon = R.drawable.open,
                                color = colorPalette().text,
                                onClick = {
                                    if (onGoToPlaylist != null) {
                                        onGoToPlaylist(playlistPreview.playlist.id)
                                        onDismiss()
                                    }
                                    navController.navigate(route = "${NavRoutes.localPlaylist.name}/${playlistPreview.playlist.id}")
                                },
                                modifier = Modifier
                                    .size(24.dp)
                            )
                        }
                    )
                }
            }
        }

        if (youtubePlaylists.isNotEmpty() && rememberIsNetworkConnected()) {
            BasicText(
                text = stringResource(R.string.ytm_playlists),
                style = typography().m.semiBold,
                modifier = Modifier.padding(start = 20.dp, top = 5.dp)
            )

            onAddToPlaylist.let { onAddToPlaylist ->
                youtubePlaylists.forEach { playlistPreview ->
                    MenuEntry(
                        icon = if (playlistIds.contains(playlistPreview.playlist.id)) R.drawable.checkmark else R.drawable.add_in_playlist,
                        text = cleanPrefix(playlistPreview.playlist.name),
                        secondaryText = "${playlistPreview.songCount} " + stringResource(R.string.songs),
                        onClick = {
                            if (playlistIds.contains(playlistPreview.playlist.id)){
                                onRemoveFromPlaylist(playlistPreview.playlist)
                            } else onAddToPlaylist(playlistPreview.playlist, playlistPreview.songCount)
                        },
                        trailingContent = {
                            IconButton(
                                icon = R.drawable.open,
                                color = colorPalette().text,
                                onClick = {
                                    if (onGoToPlaylist != null) {
                                        onGoToPlaylist(playlistPreview.playlist.id)
                                        onDismiss()
                                    }
                                    navController.navigate(route = "${NavRoutes.localPlaylist.name}/${playlistPreview.playlist.id}")
                                },
                                modifier = Modifier
                                    .size(24.dp)
                            )
                        }
                    )
                }
            }
        }

        if (unpinnedPlaylists.isNotEmpty()) {
            BasicText(
                text = stringResource(R.string.playlists),
                style = typography().m.semiBold,
                modifier = Modifier.padding(start = 20.dp, top = 5.dp)
            )

            onAddToPlaylist.let { onAddToPlaylist ->
                unpinnedPlaylists.forEach { playlistPreview ->
                    MenuEntry(
                        icon = if (playlistIds.contains(playlistPreview.playlist.id)) R.drawable.checkmark else R.drawable.add_in_playlist,
                        text = cleanPrefix(playlistPreview.playlist.name),
                        secondaryText = "${playlistPreview.songCount} " + stringResource(R.string.songs),
                        onClick = {
                            if (playlistIds.contains(playlistPreview.playlist.id)){
                                onRemoveFromPlaylist(playlistPreview.playlist)
                            } else onAddToPlaylist(playlistPreview.playlist, playlistPreview.songCount)
                        },
                        trailingContent = {
                            if (playlistPreview.playlist.name.startsWith(PIPED_PREFIX, 0, true))
                                Image(
                                    painter = painterResource(R.drawable.piped_logo),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(colorPalette().red),
                                    modifier = Modifier
                                        .size(18.dp)
                                )

                            IconButton(
                                icon = R.drawable.open,
                                color = colorPalette().text,
                                onClick = {
                                    if (onGoToPlaylist != null) {
                                        onGoToPlaylist(playlistPreview.playlist.id)
                                        onDismiss()
                                    }
                                    navController.navigate(route = "${NavRoutes.localPlaylist.name}/${playlistPreview.playlist.id}")
                                },
                                modifier = Modifier
                                    .size(24.dp)
                            )

                        }
                    )
                }
            }
        }
    }
}

@ExperimentalTextApi
@SuppressLint("SuspiciousIndentation")
@UnstableApi
@ExperimentalAnimationApi
@Composable
fun AddToPlaylistArtistSongsMenu(
    navController: NavController,
    onDismiss: () -> Unit,
    onAddToPlaylist: ((PlaylistPreview) -> Unit),
    onGoToPlaylist: ((Long) -> Unit)? = null,
) {
    var isCreatingNewPlaylist by rememberSaveable {
        mutableStateOf(false)
    }
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val configuration = LocalConfiguration.current

    val screenHeight = configuration.screenHeightDp.dp

    if (isCreatingNewPlaylist) {
        InputTextDialog(
            onDismiss = { isCreatingNewPlaylist = false },
            title = stringResource(R.string.enter_the_playlist_name),
            value = "",
            placeholder = stringResource(R.string.enter_the_playlist_name),
            setValue = { text ->
                onDismiss()
                Database.asyncTransaction {
                    val playlistId = insert(Playlist(name = text))
                    onAddToPlaylist(
                        PlaylistPreview(
                            Playlist(
                                id = playlistId,
                                name = text
                            ), 0
                        )
                    )
                }
            }
        )
    }
    val sortBy = appSettings.playlistSortBy
    val sortOrder = appSettings.playlistSortOrder

    val playlistPreviews by remember {
        Database.playlistPreviews(sortBy, sortOrder)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val pinnedPlaylists = playlistPreviews.filter {
        it.playlist.name.startsWith(PINNED_PREFIX, 0, true)
                && if (rememberIsNetworkConnected()) !(it.playlist.isYoutubePlaylist && !it.playlist.isEditable) else !it.playlist.isYoutubePlaylist
    }

    val youtubePlaylists = playlistPreviews.filter { it.playlist.isEditable && it.playlist.isYoutubePlaylist && !it.playlist.name.startsWith(PINNED_PREFIX) }

    val unpinnedPlaylists = playlistPreviews.filter {
        !it.playlist.name.startsWith(PINNED_PREFIX, 0, true) &&
                !it.playlist.name.startsWith(MONTHLY_PREFIX, 0, true) &&
                !it.playlist.isYoutubePlaylist
    }

    Menu(
        modifier = Modifier
            .requiredHeight(0.75*screenHeight)
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth()
        ) {
            IconButton(
                onClick = onDismiss,
                icon = R.drawable.chevron_back,
                color = colorPalette().textSecondary,
                modifier = Modifier
                    .padding(all = 4.dp)
                    .size(20.dp)
            )

            SecondaryTextButton(
                text = stringResource(R.string.new_playlist),
                onClick = { isCreatingNewPlaylist = true },
                alternative = true
            )
        }

        if (pinnedPlaylists.isNotEmpty()) {
            BasicText(
                text = stringResource(R.string.pinned_playlists),
                style = typography().m.semiBold,
                modifier = Modifier.padding(start = 20.dp, top = 5.dp)
            )

            onAddToPlaylist.let { onAddToPlaylist ->
                pinnedPlaylists.forEach { playlistPreview ->
                    MenuEntry(
                        icon = R.drawable.add_in_playlist,
                        text = cleanPrefix(playlistPreview.playlist.name),
                        secondaryText = "${playlistPreview.songCount} " + stringResource(R.string.songs),
                        onClick = {
                            onDismiss()
                            onAddToPlaylist(
                                PlaylistPreview(
                                    playlistPreview.playlist,
                                    playlistPreview.songCount
                                )
                            )
                        },
                        trailingContent = {
                            if (playlistPreview.playlist.name.startsWith(PIPED_PREFIX, 0, true))
                                Image(
                                    painter = painterResource(R.drawable.piped_logo),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(colorPalette().red),
                                    modifier = Modifier
                                        .size(18.dp)
                                )
                            if (playlistPreview.playlist.isYoutubePlaylist) {
                                Image(
                                    painter = painterResource(R.drawable.internet),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(
                                        Color.Red.copy(0.75f).compositeOver(Color.White)
                                    ),
                                    modifier = Modifier
                                        .size(18.dp)
                                )
                            }
                            IconButton(
                                icon = R.drawable.open,
                                color = colorPalette().text,
                                onClick = {
                                    if (onGoToPlaylist != null) {
                                        onGoToPlaylist(playlistPreview.playlist.id)
                                        onDismiss()
                                    }
                                    navController.navigate(route = "${NavRoutes.localPlaylist.name}/${playlistPreview.playlist.id}")
                                },
                                modifier = Modifier
                                    .size(24.dp)
                            )
                        }
                    )
                }
            }
        }

        if (youtubePlaylists.isNotEmpty() && rememberIsNetworkConnected()) {
            BasicText(
                text = stringResource(R.string.ytm_playlists),
                style = typography().m.semiBold,
                modifier = Modifier.padding(start = 20.dp, top = 5.dp)
            )

            onAddToPlaylist.let { onAddToPlaylist ->
                youtubePlaylists.forEach { playlistPreview ->
                    MenuEntry(
                        icon = R.drawable.add_in_playlist,
                        text = cleanPrefix(playlistPreview.playlist.name),
                        secondaryText = "${playlistPreview.songCount} " + stringResource(R.string.songs),
                        onClick = {
                            onDismiss()
                            onAddToPlaylist(
                                PlaylistPreview(
                                    playlistPreview.playlist,
                                    playlistPreview.songCount
                                )
                            )
                        },
                        trailingContent = {
                            IconButton(
                                icon = R.drawable.open,
                                color = colorPalette().text,
                                onClick = {
                                    if (onGoToPlaylist != null) {
                                        onGoToPlaylist(playlistPreview.playlist.id)
                                        onDismiss()
                                    }
                                    navController.navigate(route = "${NavRoutes.localPlaylist.name}/${playlistPreview.playlist.id}")
                                },
                                modifier = Modifier
                                    .size(24.dp)
                            )
                        }
                    )
                }
            }
        }

        if (unpinnedPlaylists.isNotEmpty()) {
            BasicText(
                text = stringResource(R.string.playlists),
                style = typography().m.semiBold,
                modifier = Modifier.padding(start = 20.dp, top = 5.dp)
            )

            onAddToPlaylist.let { onAddToPlaylist ->
                unpinnedPlaylists.forEach { playlistPreview ->
                    MenuEntry(
                        icon = R.drawable.add_in_playlist,
                        text = cleanPrefix(playlistPreview.playlist.name),
                        secondaryText = "${playlistPreview.songCount} " + stringResource(R.string.songs),
                        onClick = {
                            onDismiss()
                            onAddToPlaylist(
                                PlaylistPreview(
                                    playlistPreview.playlist,
                                    playlistPreview.songCount
                                )
                            )
                        },
                        trailingContent = {
                            if (playlistPreview.playlist.name.startsWith(PIPED_PREFIX, 0, true))
                                Image(
                                    painter = painterResource(R.drawable.piped_logo),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(colorPalette().red),
                                    modifier = Modifier
                                        .size(18.dp)
                                )

                            IconButton(
                                icon = R.drawable.open,
                                color = colorPalette().text,
                                onClick = {
                                    if (onGoToPlaylist != null) {
                                        onGoToPlaylist(playlistPreview.playlist.id)
                                        onDismiss()
                                    }
                                    navController.navigate(route = "${NavRoutes.localPlaylist.name}/${playlistPreview.playlist.id}")
                                },
                                modifier = Modifier
                                    .size(24.dp)
                            )

                        }
                    )
                }
            }
        }
    }
}
