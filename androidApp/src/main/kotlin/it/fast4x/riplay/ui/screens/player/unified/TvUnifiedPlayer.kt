package it.fast4x.riplay.ui.screens.player.unified

import it.fast4x.riplay.data.insert
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SnapshotMutationPolicy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.LocalPlayerServiceState
import it.fast4x.riplay.LocalPlayerSheetState
import it.fast4x.riplay.R
import it.fast4x.riplay.cast.ritune.models.RiTuneRemoteCommand
import it.fast4x.riplay.cast.upnp.models.UpnpConnectionStatus
import it.fast4x.riplay.cast.upnp.models.UpnpRemoteCommand
import it.fast4x.riplay.commonutils.toThumbnail
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Info
import it.fast4x.riplay.enums.AudioVisualizerStyle
import it.fast4x.riplay.enums.ColorPaletteMode
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.enums.PlayerBackgroundColors
import it.fast4x.riplay.enums.QueueLoopType
import it.fast4x.riplay.enums.ThumbnailCoverType
import it.fast4x.riplay.enums.ThumbnailRoundness
import it.fast4x.riplay.services.playback.PlayerService
import it.fast4x.riplay.services.playback.common.PlayerState
import it.fast4x.riplay.ui.components.LocalGlobalSheetState
import it.fast4x.riplay.ui.components.tv.tvFocusRing
import it.fast4x.riplay.ui.components.themed.PlayerMenu
import it.fast4x.riplay.ui.components.themed.Turntable
import it.fast4x.riplay.ui.screens.player.common.Lyrics
import it.fast4x.riplay.ui.screens.player.common.NextVisualizer
import it.fast4x.riplay.ui.screens.player.common.Queue
import it.fast4x.riplay.ui.styling.ColorPalette
import it.fast4x.riplay.ui.styling.dynamicColorPaletteOf
import it.fast4x.riplay.ui.styling.semiBold
import it.fast4x.riplay.utils.BlurTransformation
import it.fast4x.riplay.utils.DisposableListener
import it.fast4x.riplay.utils.GlobalSharedData
import it.fast4x.riplay.utils.LandscapeToSquareTransformation
import it.fast4x.riplay.utils.asSong
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.applyIfWhenComposable
import it.fast4x.riplay.utils.formatAsDuration
import it.fast4x.riplay.utils.getBitmapFromUrl
import it.fast4x.riplay.utils.getIconQueueLoopState
import it.fast4x.riplay.utils.isLocal
import it.fast4x.riplay.utils.isVideo
import it.fast4x.riplay.utils.mediaItems
import it.fast4x.riplay.utils.playNext
import it.fast4x.riplay.utils.playPrevious
import it.fast4x.riplay.utils.rememberPlayerPositionAndDurationState
import it.fast4x.riplay.utils.setQueueLoopState
import it.fast4x.riplay.utils.shuffleQueue
import it.fast4x.riplay.utils.typography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlin.time.Duration.Companion.milliseconds

@ExperimentalSerializationApi
@ExperimentalPermissionsApi
@ExperimentalMaterial3Api
@ExperimentalComposeUiApi
@ExperimentalTextApi
@ExperimentalFoundationApi
@ExperimentalAnimationApi
@UnstableApi
@Composable
fun TvUnifiedPlayer(
    navController: NavController,
    videoPlayerView: @Composable () -> Unit,
    onDismiss: () -> Unit,
) {
    val binder = LocalPlayerServiceBinder.current
    binder?.hybridPlayer ?: return
    if (binder.hybridPlayer.currentTimeline.windowCount == 0) return

    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val playerState = LocalPlayerServiceState.current
    val context = LocalContext.current
    val menuState = LocalGlobalSheetState.current
    val color = colorPalette()

    // ── Track state ──────────────────────────────────────────────
    val mediaItemPolicy = object : SnapshotMutationPolicy<MediaItem?> {
        override fun equivalent(a: MediaItem?, b: MediaItem?): Boolean =
            a?.mediaId == b?.mediaId
    }

    var nullableMediaItem by remember {
        mutableStateOf(binder.hybridPlayer.currentMediaItem, mediaItemPolicy)
    }
    var mediaItems by remember {
        mutableStateOf(binder.hybridPlayer.currentTimeline.mediaItems)
    }
    val queueLoopType = appSettings.queueLoopType
    var isShowingLyrics by rememberSaveable { mutableStateOf(false) }
    var isShowingVisualizer by rememberSaveable { mutableStateOf(false) }
    var showQueue by rememberSaveable { mutableStateOf(false) }
    val disableScrollingText = appearanceSettings.disableScrollingText
    val colorPaletteMode = appearanceSettings.colorPaletteMode
    val textoutline = appearanceSettings.textoutline

    val visualizerEnabled = appearanceSettings.audioVisualizerStyleInPlayer != AudioVisualizerStyle.NONE
    val showthumbnail = appearanceSettings.showThumbnail

    val thumbnailRoundness = appearanceSettings.thumbnailRoundness

    val showCoverThumbnailAnimation = appearanceSettings.showCoverThumbnailAnimation

    val coverThumbnailAnimation = appearanceSettings.coverThumbnailAnimation

    val imageCoverSize = appearanceSettings.imageCoverSize

    val coroutineScope = rememberCoroutineScope ()

    binder.hybridPlayer.DisposableListener {
        object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                nullableMediaItem = mediaItem
            }
            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                mediaItems = timeline.mediaItems
            }
            override fun onRepeatModeChanged(repeatMode: Int) {
                coroutineScope.launch {
                    val new = appSettingsManager.activeSettings.value.copy(
                        queueLoopType = when (repeatMode) {
                            Player.REPEAT_MODE_ONE -> QueueLoopType.RepeatOne
                            Player.REPEAT_MODE_ALL -> QueueLoopType.RepeatAll
                            else -> QueueLoopType.Default
                        }
                    )
                    appSettingsManager.updateSettings(new)
                }
            }
        }
    }

    val mediaItem = nullableMediaItem ?: return

    val positionAndDurationState = rememberPlayerPositionAndDurationState(binder)

    // ── DB info ──────────────────────────────────────────────────
    var albumInfo by remember {
        mutableStateOf(
            mediaItem.mediaMetadata.extras?.getString("albumId")?.let { Info(it, null) }
        )
    }
    var artistsInfo by remember {
        mutableStateOf(
            mediaItem.mediaMetadata.extras?.getStringArrayList("artistNames")?.let { names ->
                mediaItem.mediaMetadata.extras?.getStringArrayList("artistIds")?.let { ids ->
                    names.zip(ids).map { Info(it.second, it.first) }
                }
            }
        )
    }
    var likedAt by rememberSaveable { mutableStateOf<Long?>(null) }

    LaunchedEffect(mediaItem.mediaId) {
        withContext(Dispatchers.IO) {
            Database.asyncTransaction { insert(mediaItem.asSong) }
            Database.likedAt(mediaItem.mediaId).distinctUntilChanged().collect { likedAt = it }
            albumInfo = Database.songAlbumInfo(mediaItem.mediaId)
            artistsInfo = Database.songArtistInfo(mediaItem.mediaId)
        }
    }

    var albumId = albumInfo?.id
        ?: mediaItem.mediaMetadata.extras?.getString("albumId")

    // ── Dynamic color ────────────────────────────────────────────
    var dynamicColorPalette by remember { mutableStateOf(color) }

    val playerBackgroundColors = appearanceSettings.playerBackgroundColors

    LaunchedEffect(mediaItem.mediaId) {
        if (playerBackgroundColors == PlayerBackgroundColors.CoverColorGradient ||
            playerBackgroundColors == PlayerBackgroundColors.CoverColor ||
            playerBackgroundColors == PlayerBackgroundColors.BlurredCoverColor
        ) {
            try {
                val bitmap = getBitmapFromUrl(
                    context,
                    mediaItem.mediaMetadata.artworkUri.toString().toThumbnail(1200).toString()
                )
                dynamicColorPalette = bitmap?.let { dynamicColorPaletteOf(it, true) } ?: color
            } catch (_: Exception) {
                dynamicColorPalette = color
            }
        }
    }

    // ── Focus management ─────────────────────────────────────────
    val playPauseFocusRequester = remember { FocusRequester() }
    val seekBarFocusRequester = remember { FocusRequester() }

    // Stato "il play/pause ha il focus": usato per fermare il retry
    // del focus iniziale appena il focus è effettivamente atterrato.
    var playPauseFocused by remember { mutableStateOf(false) }

    // Il player TV vive dentro una BottomSheet che resta composta SEMPRE
    // (anche da chiusa, tradotta fuori dallo schermo). Senza questa soglia
    // i suoi bottoni restavano focusabili anche da nascosti: il D-pad ci
    // finiva dentro "alla cieca" e il focus iniziale veniva rubato alla
    // Home. Il player diventa "attivo" a metà della sua apertura.
    val playerSheetState = LocalPlayerSheetState.current
    val playerVisible by remember { derivedStateOf { playerSheetState.progress > 0.5f } }

    /**
     * Focus iniziale robusto (SOLO a player aperto):
     *  - attende un frame di composizione prima del primo tentativo;
     *  - ripete il requestFocus finché il focus NON è realmente atterrato
     *    sul bottone play/pause (max ~1.2s), gestendo il caso in cui il
     *    FocusRequester non sia ancora attaccato (IllegalStateException);
     *  - si ferma appena l'utente inizia a navigare col D-pad;
     *  - scatta a OGNI riapertura della sheet: il focus è quindi sempre
     *    visibile appena il player appare (niente più click alla cieca).
     */
    LaunchedEffect(playerVisible) {
        if (!playerVisible) return@LaunchedEffect
        awaitFrame()
        repeat(12) {
            if (playPauseFocused) return@LaunchedEffect
            runCatching { playPauseFocusRequester.requestFocus() }
            delay(100.milliseconds)
        }
    }

    /**
     * Ripristino del focus quando si chiudono overlay/sheet (queue, menu
     * globale, testi, visualizer): senza questo il focus resta "orfano"
     * e il D-pad sembra morto finché non si naviga alla cieca.
     * Attivo solo a player visibile.
     */
    LaunchedEffect(
        playerVisible,
        showQueue,
        isShowingLyrics,
        isShowingVisualizer,
        menuState.isDisplayed
    ) {
        if (playerVisible &&
            !showQueue && !isShowingLyrics && !isShowingVisualizer && !menuState.isDisplayed
        ) {
            // attende la chiusura animata della sheet prima di riprendere il focus
            delay(250.milliseconds)
            runCatching { playPauseFocusRequester.requestFocus() }
        }
    }

    // ── Back "a strati": overlay → coda → player ─────────────────
    // NB: l'ordine di registrazione conta: l'ULTIMO BackHandler abilitato
    // ha la precedenza. Registriamo prima quello base (player) e poi quelli
    // degli overlay, così Back chiude prima lyrics/visualizer, poi la coda,
    // e solo per ultimo il player.
    BackHandler(onBack = onDismiss)
    BackHandler(enabled = showQueue) {
        showQueue = false
    }
    BackHandler(enabled = isShowingLyrics || isShowingVisualizer) {
        isShowingLyrics = false
        isShowingVisualizer = false
    }

    // ── Background ───────────────────────────────────────────────
    val blurStrength = appearanceSettings.blurStrength
    val backgroundRequest = remember(mediaItem.mediaId) {
        ImageRequest.Builder(context)
            .data(mediaItem.mediaMetadata.artworkUri.toString().toThumbnail(1200))
            .size(1200, 1200)
            .transformations(
                listOf(
                    LandscapeToSquareTransformation(1200),
                    BlurTransformation(scale = 0.5f, radius = blurStrength.toInt())
                )
            )
            .build()
    }
    val backgroundPainter = rememberAsyncImagePainter(model = backgroundRequest)

    Box(
        modifier = Modifier
            .fillMaxSize()
            // Da player chiuso l'intero sottoalbero NON è più focusabile:
            // il D-pad non può più "sparire" dentro i controlli nascosti
            // (la sheet resta composta anche da collassata).
            .then(
                if (playerVisible) Modifier
                else Modifier.focusProperties { canFocus = false }
            )
            .background(color.background1)
            .onPreviewKeyEvent { keyEvent ->
                // Usiamo onPreviewKeyEvent per intercettare i tasti hard-coded del telecomando
                // PRIMA che tocchino i componenti figli, ma solo per i tasti multimediali dedicati!
                if (keyEvent.type == KeyEventType.KeyDown) {
                    when (keyEvent.key) {
                        // Guardia anti-repeat: tenendo premuto il tasto l'azione non si ripete
                        Key.MediaPlay, Key.MediaPause, Key.MediaPlayPause -> {
                            if (keyEvent.nativeKeyEvent.repeatCount == 0) {
                                if (playerState.isPlaying) binder.hybridPlayer?.pause() else binder.hybridPlayer?.play()
                            }
                            true // Consumato, non passa ai figli
                        }

                        // Traccia successiva/precedente direttamente dal telecomando:
                        // molti remote TV dedicano i tasti «skip» ai canali CH+/CH-
                        Key.MediaNext -> {
                            if (keyEvent.nativeKeyEvent.repeatCount == 0) {
                                binder.hybridPlayer.playNext()
                            }
                            true
                        }

                        Key.MediaPrevious -> {
                            if (keyEvent.nativeKeyEvent.repeatCount == 0) {
                                binder.hybridPlayer.playPrevious()
                            }
                            true
                        }

                        Key.MediaFastForward -> {
                            binder.hybridPlayer?.seekTo(
                                (binder.hybridPlayer?.currentPosition ?: 0) + 10000
                            )
                            true
                        }

                        Key.MediaRewind -> {
                            binder.hybridPlayer?.seekTo(
                                ((binder.hybridPlayer?.currentPosition ?: 0) - 10000).coerceAtLeast(0)
                            )
                            true
                        }
                        // IMPORTANTE: Non intercettare Key.DirectionCenter (il tasto OK) o le frecce direzionali qui!
                        // Altrimenti i bottoni sotto non riceveranno mai il click del telecomando.
                        else -> false
                    }
                } else false
            }
    ) {
        // Blurred background image
        AsyncImage(
            model = backgroundRequest,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.35f)
        )

        // Dark overlay for readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.5f to Color.Black.copy(0.3f),
                        1.0f to Color.Black.copy(0.7f)
                    )
                )
        )

        // ── Main content ─────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 64.dp, vertical = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // ── LEFT: Album Art ──────────────────────────────────
            AlbumArtSection(
                mediaItem = mediaItem,
                isPlaying = playerState.isPlaying,
                showthumbnail = showthumbnail,
                showCoverThumbnailAnimation = showCoverThumbnailAnimation,
                coverThumbnailAnimation = coverThumbnailAnimation,
                thumbnailRoundness = thumbnailRoundness,
                imageCoverSize = imageCoverSize,
                isShowingLyrics = isShowingLyrics,
                isShowingVisualizer = isShowingVisualizer,
                onToggleLyrics = {
                    if (isShowingVisualizer) isShowingVisualizer = false
                    isShowingLyrics = !isShowingLyrics
                },
                onToggleVisualizer = {
                    if (isShowingLyrics) isShowingLyrics = false
                    isShowingVisualizer = !isShowingVisualizer
                },
                modifier = Modifier.weight(0.45f)
            )

            // ── RIGHT: Info + Controls ───────────────────────────
            Column(
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight()
                    .padding(start = 48.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start
            ) {
                // Song title & artist
                TrackInfoSection(
                    mediaItem = mediaItem,
                    artistIds = artistsInfo,
                    albumId = albumId,
                    navController = navController,
                    disableScrollingText = disableScrollingText,
                    colorPaletteMode = colorPaletteMode,
                    textoutline = textoutline,
                    dynamicColorPalette = dynamicColorPalette,
                    playerBackgroundColors = playerBackgroundColors,
                    modifier = Modifier.padding(bottom = 24.dp)
                )

                // Seek bar
                TvSeekBar(
                    position = positionAndDurationState.value.first.toFloat(),
                    duration = positionAndDurationState.value.second.toFloat(),
                    onSeek = { pos ->
                        binder.hybridPlayer.seekTo(pos.toLong())
                    },
                    focusRequester = seekBarFocusRequester,
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .padding(bottom = 32.dp)
                )

                // Main controls row (prev, play/pause, next)
                MainControlsRow(
                    binder = binder,
                    playerState = playerState,
                    mediaItem = mediaItem,
                    positionAndDuration = Pair(positionAndDurationState.value.first, positionAndDurationState.value.second),
                    //jumpPrevious = jumpPrevious,
                    playPauseFocusRequester = playPauseFocusRequester,
                    // Traccia quando il focus atterra davvero su Play/Pausa:
                    // ferma il retry del focus iniziale (prima mancava il
                    // collegamento e il retry girava sempre a vuoto).
                    onPlayPauseFocusedChange = { playPauseFocused = it },
                    modifier = Modifier.padding(bottom = 24.dp)
                )

                // Secondary actions row
                SecondaryActionsRow(
                    mediaItem = mediaItem,
                    isShowingLyrics = isShowingLyrics,
                    isShowingVisualizer = isShowingVisualizer,
                    visualizerEnabled = visualizerEnabled,
                    queueLoopType = queueLoopType,
                    onQueueLoopTypeChange = {
                        coroutineScope.launch {
                            appSettingsManager.updateSettings(
                                appSettingsManager.activeSettings.value.copy(queueLoopType = it)
                            )
                        }
                    },
                    onToggleLyrics = {
                        if (isShowingVisualizer) isShowingVisualizer = false
                        isShowingLyrics = !isShowingLyrics
                    },
                    onToggleVisualizer = {
                        if (isShowingLyrics) isShowingLyrics = false
                        isShowingVisualizer = !isShowingVisualizer
                    },
                    onShowQueue = { showQueue = true },
                    onShowMenu = {
                        menuState.display {
                            PlayerMenu(
                                navController = navController,
                                onDismiss = menuState::hide,
                                mediaItem = mediaItem,
                                binder = binder,
                                onClosePlayer = onDismiss,
                                onInfo = {
                                    navController.navigate(
                                        "${NavRoutes.videoOrSongInfo.name}/${mediaItem.mediaId}"
                                    )
                                },
                                disableScrollingText = disableScrollingText
                            )
                        }
                    },
                    onDismiss = onDismiss,
                    modifier = Modifier
                )
            }
        }

        // ── Lyrics overlay ───────────────────────────────────────
        if (isShowingLyrics) {
            TvLyricsOverlay(
                mediaItem = mediaItem,
                positionAndDuration = Pair(positionAndDurationState.value.first, positionAndDurationState.value.second),
                isLandscape = true,
                onDismiss = { isShowingLyrics = false },
                disableScrollingText = disableScrollingText,
                clickLyricsText = true,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(0.45f)
                    .padding(start = 64.dp, top = 48.dp, bottom = 48.dp)
            )
        }

        // ── Visualizer overlay ───────────────────────────────────
        if (isShowingVisualizer) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(0.45f)
                    .padding(start = 64.dp, top = 48.dp, bottom = 48.dp)
            ) {
                NextVisualizer(isDisplayed = true)
            }
        }
    }

    // ── Queue sheet ──────────────────────────────────────────────

    Queue(
        showQueue = showQueue,
        navController = navController,
        onDismiss = {
            coroutineScope.launch {
                appSettingsManager.updateSettings(appSettingsManager.activeSettings.value.copy(queueLoopType = it))
            }
            showQueue = false
        },
        onDiscoverClick = {},
    )

}

// ═══════════════════════════════════════════════════════════════════
// Sub-composables
// ═══════════════════════════════════════════════════════════════════

@Composable
private fun AlbumArtSection(
    mediaItem: MediaItem,
    isPlaying: Boolean,
    showthumbnail: Boolean,
    showCoverThumbnailAnimation: Boolean,
    coverThumbnailAnimation: ThumbnailCoverType,
    thumbnailRoundness: ThumbnailRoundness,
    imageCoverSize: Float,
    isShowingLyrics: Boolean,
    isShowingVisualizer: Boolean,
    onToggleLyrics: () -> Unit,
    onToggleVisualizer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    if (isShowingLyrics || isShowingVisualizer) return // hide art when lyrics/vis shown

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .fillMaxHeight(0.7f),
        contentAlignment = Alignment.Center
    ) {
        val request = remember(mediaItem.mediaId) {
            ImageRequest.Builder(context)
                .data(mediaItem.mediaMetadata.artworkUri.toString().toThumbnail(1200))
                .size(1200, 1200)
                .transformations(LandscapeToSquareTransformation(1200))
                .build()
        }
        val coverPainter = rememberAsyncImagePainter(model = request)

        val baseModifier = Modifier
            .fillMaxSize()
            .clip(thumbnailRoundness.shape())

        if (showCoverThumbnailAnimation && !mediaItem.isVideo) {
            when (coverThumbnailAnimation) {
                ThumbnailCoverType.CD,
                ThumbnailCoverType.Vinyl,
                ThumbnailCoverType.CDWithCover -> {
//                    RotateThumbnailCoverAnimationModern(
//                        painter = coverPainter,
//                        isSongPlaying = isPlaying,
//                        modifier = baseModifier,
//                        state = null, // single item, no pager
//                        pageIndex = 0,
//                        imageCoverSize = imageCoverSize,
//                        type = coverThumbnailAnimation
//                    )
                }
                ThumbnailCoverType.AudioCassette,
                ThumbnailCoverType.AudioCassetteWithCover -> {
//                    AudioCassette(
//                        modifier = baseModifier,
//                        isPlaying = isPlaying,
//                        painter = coverPainter,
//                        playerState = null,
//                        withCover = coverThumbnailAnimation == ThumbnailCoverType.AudioCassetteWithCover
//                    )
                }
                ThumbnailCoverType.Turntable -> {
                    Turntable(
                        modifier = baseModifier,
                        isPlaying = isPlaying,
                        painter = coverPainter,
                    )
                }
            }
        } else {
            Image(
                painter = coverPainter,
                contentDescription = mediaItem.mediaMetadata.title?.toString(),
                contentScale = ContentScale.Fit,
                modifier = baseModifier
            )
        }
    }
}

@Composable
private fun TrackInfoSection(
    mediaItem: MediaItem,
    artistIds: List<Info>?,
    albumId: String?,
    navController: NavController,
    disableScrollingText: Boolean,
    colorPaletteMode: ColorPaletteMode,
    textoutline: Boolean,
    dynamicColorPalette: ColorPalette,
    playerBackgroundColors: PlayerBackgroundColors,
    modifier: Modifier = Modifier,
) {
    val color = colorPalette()
    val titleColor = when (playerBackgroundColors) {
        PlayerBackgroundColors.MidnightOdyssey -> dynamicColorPalette.background2
        else -> color.text
    }
    val subtitleColor = color.text.copy(alpha = 0.7f)

    Column(modifier = modifier) {
        // Title
        Box {
            BasicText(
                text = mediaItem.mediaMetadata.title?.toString() ?: "",
                style = typography().l.semiBold.merge(TextStyle(color = titleColor)),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.applyIfWhenComposable(!disableScrollingText) { basicMarquee() }
            )
            if (textoutline) {
                BasicText(
                    text = mediaItem.mediaMetadata.title?.toString() ?: "",
                    style = typography().l.semiBold.merge(
                        TextStyle(
                            drawStyle = Stroke(width = 1f, join = StrokeJoin.Round),
                            color = if (colorPaletteMode == ColorPaletteMode.Light)
                                Color.White.copy(0.5f) else Color.Black
                        )
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.applyIfWhenComposable(!disableScrollingText) { basicMarquee() }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Artist
        val artistText = mediaItem.mediaMetadata.artist?.toString() ?: ""
        Box {
            BasicText(
                text = artistText,
                style = typography().m.semiBold.merge(TextStyle(color = subtitleColor)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .applyIfWhenComposable(!disableScrollingText) { basicMarquee() }
                    // Focus visibile quando si raggiunge il nome col D-pad
                    .clip(RoundedCornerShape(6.dp))
                    .tvFocusRing(shape = RoundedCornerShape(6.dp), focusedScale = 1.02f)
                    .clickable {
                        // Navigate to artist
                        artistIds?.firstOrNull()?.id?.let { artistId ->
                            navController.navigate("artist/$artistId")
                        }
                    }
            )
            if (textoutline) {
                BasicText(
                    text = artistText,
                    style = typography().m.semiBold.merge(
                        TextStyle(
                            drawStyle = Stroke(width = 0.5f, join = StrokeJoin.Round),
                            color = if (colorPaletteMode == ColorPaletteMode.Light)
                                Color.White.copy(0.5f) else Color.Black
                        )
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.applyIfWhenComposable(!disableScrollingText) { basicMarquee() }
                )
            }
        }
    }
}

/**
 * TV-friendly seek bar: focusable, left/right D-pad steps, large thumb.
 *
 * Ordine dei modificatori (corretto): `focusRequester` e `onFocusChanged`
 * DEVONO precedere `focusable`, altrimenti l'osservatore non riceve gli
 * eventi di focus e il bordo di focus non appare mai.
 */
@Composable
private fun TvSeekBar(
    position: Float,
    duration: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
) {
    val color = colorPalette()
    var isFocused by remember { mutableStateOf(false) }
    val stepMs = 5000f // 5 secondi per ogni pressione del D-pad

    // Sempre gli ultimi valori in chiusura: con l'auto-repeat tenendo
    // premuta la freccia il valore in closure risulterebbe stantio.
    val currentPosition by rememberUpdatedState(position)
    val currentDuration by rememberUpdatedState(duration)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        BasicText(
            text = formatAsDuration(position.toLong()),
            style = typography().xs.semiBold.merge(TextStyle(color = color.text)),
            modifier = Modifier.width(64.dp)
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
                // 1. Agganciamo il requester e l'osservatore PRIMA di rendere focusabile
                .focusRequester(focusRequester)
                .onFocusChanged { isFocused = it.isFocused }
                // 2. Rendiamo il componente focalizzabile
                .focusable()
                // 3. Gestiamo gli input del telecomando in modo prioritario
                .onKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (keyEvent.key) {
                        Key.DirectionLeft -> {
                            onSeek((currentPosition - stepMs).coerceAtLeast(0f))
                            true // Consuma l'evento: il focus resta inchiodato sulla seekbar
                        }

                        Key.DirectionRight -> {
                            onSeek((currentPosition + stepMs).coerceAtMost(currentDuration))
                            true // Consuma l'evento: il focus resta inchiodato sulla seekbar
                        }
                        // Freccia Su e Freccia Giù NON vengono intercettati qui,
                        // permettendo al focus di muoversi naturalmente ai controlli sopra/sotto
                        else -> false
                    }
                }
                // 4. Stile visivo del focus
                .clip(RoundedCornerShape(4.dp))
                .background(color.background2.copy(alpha = 0.4f))
                .border(
                    width = if (isFocused) 2.dp else 0.dp,
                    color = if (isFocused) color.accent else Color.Transparent,
                    shape = RoundedCornerShape(4.dp)
                )
                .padding(vertical = 12.dp)
        ) {
            val progress = if (duration > 0) (position / duration).coerceIn(0f, 1f) else 0f

            // Disegniamo la barra in modo efficiente senza BoxWithConstraints
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.coerceAtLeast(0.001f)) // Evita lo 0f assoluto
                    .background(color.accent)
            )

            // Il pallino segue il progresso usando Modifier.align con un offset basato su frazione
            // Se preferisci mantenerlo millimetrico, puoi rimettere BoxWithConstraints,
            // l'importante è aver corretto l'ordine dei modificatori sopra!
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .graphicsLayer {
                        // Sposta il pallino fluidamente senza scatenare un intero re-layout della UI
                        translationX = progress * size.width - (6.dp.toPx())
                    }
                    .size(12.dp)
                    .background(Color.White, CircleShape)
            )
        }

        BasicText(
            text = formatAsDuration(duration.toLong()),
            style = typography().xs.semiBold.merge(TextStyle(color = color.text)),
            modifier = Modifier.width(64.dp)
        )
    }
}


/**
 * Main transport controls: Previous, Rewind, Play/Pause, Forward, Next
 */
@OptIn(UnstableApi::class)
@Composable
private fun MainControlsRow(
    binder: PlayerService.Binder,
    playerState: PlayerState,
    mediaItem: MediaItem,
    positionAndDuration: Pair<Long, Long>,
    playPauseFocusRequester: FocusRequester,
    onPlayPauseFocusedChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val riTuneClient = binder.riTuneCastClient
    val scope = rememberCoroutineScope()

    Row(
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        // Previous
        TvPlayerButton(
            icon = R.drawable.play_skip_back,
            contentDescription = "Previous",
            onClick = { binder.hybridPlayer.playPrevious() }
        )

        // Rewind 10s
        TvPlayerButton(
            icon = R.drawable.chevron_back,
            contentDescription = "Rewind",
            onClick = {
                val isLocal = binder.hybridPlayer?.currentMediaItem?.isLocal == true
                when (isLocal){
                    true -> {
                        val newPos =
                            ((binder.hybridPlayer.currentPosition ?: 0) - 10000).coerceAtLeast(0)
                        binder.hybridPlayer.seekTo(newPos)
                    }
                    false -> {
                        val newPos = binder.youtubePlayerCurrentSecond.value.minus(10) * 1000
                        binder.hybridPlayer.seekTo(newPos.toLong())
                    }
                }
            }
        )

        // Play / Pause (L'unico che mantiene il controllo del focus per l'avvio)
        TvPlayerButton(
            icon = if (playerState.isPlaying) R.drawable.pause else R.drawable.play,
            contentDescription = if (playerState.isPlaying) "Pause" else "Play",
            onClick = {
                when {
                    GlobalSharedData.upnpCastActive &&
                            binder.upnpCastClient.connectionStatus.value == UpnpConnectionStatus.Connected ->
                        scope.launch {
                            binder.upnpCastClient.sendCommand(
                                UpnpRemoteCommand(
                                    if (playerState.isPlaying) "pause" else "play"
                                )
                            )
                        }

                    !GlobalSharedData.riTuneCastActive -> {
                        if (playerState.isPlaying) {
                            binder.hybridPlayer.pause()
                        } else {
                            binder.hybridPlayer.play()
                        }
                    }

                    else -> {
                        scope.launch {
                            riTuneClient.sendCommand(
                                RiTuneRemoteCommand(
                                    if (playerState.isPlaying) "pause" else "play",
                                    mediaId = mediaItem.mediaId
                                )
                            )
                        }
                    }
                }
            },
            focusRequester = playPauseFocusRequester,
            isPrimary = true,
            onFocusedChange = onPlayPauseFocusedChange
        )

        // Forward 10s
        TvPlayerButton(
            icon = R.drawable.chevron_forward,
            contentDescription = "Forward",
            onClick = {
                val isLocal = binder.hybridPlayer?.currentMediaItem?.isLocal == true
                when (isLocal){
                    true -> {
                        val newPos =
                            ((binder.hybridPlayer?.currentPosition ?: 0) + 10000).coerceAtLeast(0)
                        binder.hybridPlayer?.seekTo(newPos)
                    }
                    false -> {
                        val newPos = binder.youtubePlayerCurrentSecond.value.plus(10) * 1000
                        binder.hybridPlayer.seekTo(newPos.toLong())
                    }
                }
            }
        )

        // Next
        TvPlayerButton(
            icon = R.drawable.play_skip_forward,
            contentDescription = "Next",
            onClick = { binder.hybridPlayer?.playNext() }
        )
    }
}


/**
 * Secondary actions: Loop, Shuffle, Lyrics, Visualizer, Queue, Menu, Close
 */
@OptIn(UnstableApi::class)
@Composable
private fun SecondaryActionsRow(
    mediaItem: MediaItem,
    isShowingLyrics: Boolean,
    isShowingVisualizer: Boolean,
    visualizerEnabled: Boolean,
    queueLoopType: QueueLoopType,
    onQueueLoopTypeChange: (QueueLoopType) -> Unit,
    onToggleLyrics: () -> Unit,
    onToggleVisualizer: () -> Unit,
    onShowQueue: () -> Unit,
    onShowMenu: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = colorPalette()
    val binder = LocalPlayerServiceBinder.current

    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
        // Lasciamo la Row pulita. Saranno i TvPlayerButton interni a ricevere
        // fluidamente il focus in base alla loro posizione sullo schermo.
    ) {
        // Loop
        TvPlayerButton(
            icon = getIconQueueLoopState(queueLoopType),
            contentDescription = "Repeat mode",
            tint = color.accent,
            onClick = {
                onQueueLoopTypeChange(setQueueLoopState(queueLoopType))
            },
        )

        // Shuffle
        TvPlayerButton(
            icon = R.drawable.shuffle,
            contentDescription = "Shuffle",
            tint = color.accent,
            onClick = {
                binder?.hybridPlayer?.shuffleQueue()
            },
        )

        // Lyrics
        TvPlayerButton(
            icon = R.drawable.song_lyrics,
            contentDescription = "Lyrics",
            tint = if (isShowingLyrics) color.accent else color.textDisabled,
            onClick = onToggleLyrics,
        )

        // Visualizer
        if (visualizerEnabled) {
            TvPlayerButton(
                icon = R.drawable.sound_effect,
                contentDescription = "Visualizer",
                tint = if (isShowingVisualizer) color.text else color.textDisabled,
                onClick = onToggleVisualizer,
            )
        }

        // Queue
        TvPlayerButton(
            icon = R.drawable.list,
            contentDescription = "Queue",
            tint = color.accent,
            onClick = onShowQueue,
        )

        // Menu
        TvPlayerButton(
            icon = R.drawable.ellipsis_horizontal,
            contentDescription = "More options",
            tint = color.accent,
            onClick = onShowMenu,
        )

        // Close player
        TvPlayerButton(
            icon = R.drawable.chevron_down,
            contentDescription = "Close player",
            tint = color.text,
            onClick = onDismiss,
        )
    }
}


// ═══════════════════════════════════════════════════════════════════
// Reusable TV button with focus indicator
// ═══════════════════════════════════════════════════════════════════
@Composable
fun TvPlayerButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    tint: Color = colorPalette().text,
    isPrimary: Boolean = false,
    onFocusedChange: (Boolean) -> Unit = {},
) {
    val color = colorPalette()
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    LaunchedEffect(isFocused) {
        onFocusedChange(isFocused)
    }

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.22f else 1f,
        animationSpec = tween(120),
        label = "scale"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(if (isPrimary) 74.dp else 54.dp)
            .scale(scale)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            // 1. Rendiamo il componente focalizzabile in modo nativo
            .focusable(interactionSource = interactionSource)
            // 2. CLICK del telecomando: OK/Enter al KeyDown, SOLO al primo evento
            //    (guardia su repeatCount: tenendo premuto OK non si ripete l'azione)
            .onKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown &&
                    keyEvent.nativeKeyEvent.repeatCount == 0 &&
                    (keyEvent.key == Key.DirectionCenter || keyEvent.key == Key.Enter || keyEvent.key == Key.NumPadEnter)
                ) {
                    onClick() // Esegue l'azione IMMEDIATAMENTE al primo colpo
                    true // Consuma l'evento in modo che non risalga al Box principale
                } else {
                    false
                }
            }
            // 3. Stile visivo identico a prima
            .clip(CircleShape)
            .background(
                when {
                    isFocused -> color.accent
                    isPrimary -> color.accent.copy(alpha = 0.3f)
                    else -> Color.Transparent
                }
            )
            .then(
                if (isFocused) {
                    Modifier.border(3.dp, Color.White, CircleShape)
                } else Modifier
            )
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            tint = when {
                isFocused -> color.onAccent
                isPrimary -> color.accent
                else -> tint
            },
            modifier = Modifier.size(if (isPrimary) 34.dp else 24.dp)
        )
    }
}






/**
 * Simplified lyrics overlay for TV — full-screen left panel
 */
@OptIn(UnstableApi::class)
@Composable
private fun TvLyricsOverlay(
    mediaItem: MediaItem,
    positionAndDuration: Pair<Long, Long>,
    isLandscape: Boolean,
    onDismiss: () -> Unit,
    disableScrollingText: Boolean,
    clickLyricsText: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(
                Color.Black.copy(alpha = 0.6f),
                RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
            )
            .padding(24.dp)
    ) {
        Lyrics(
            mediaId = mediaItem.mediaId,
            isDisplayed = true,
            onDismiss = onDismiss,
            ensureSongInserted = { Database.insert(mediaItem) },
            size = 800.dp,
            mediaMetadataProvider = mediaItem::mediaMetadata,
            durationProvider = { positionAndDuration.second },
            isLandscape = isLandscape,
            clickLyricsText = clickLyricsText,
        )
    }
}