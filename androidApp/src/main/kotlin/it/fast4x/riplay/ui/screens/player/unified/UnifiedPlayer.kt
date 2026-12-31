package it.fast4x.riplay.ui.screens.player.unified

import it.fast4x.riplay.ui.components.atelier.atelierAmbientBackground

import it.fast4x.riplay.ui.components.atelier.AtelierType
import it.fast4x.riplay.ui.components.atelier.atelierShapes


import it.fast4x.riplay.data.insert
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.RenderEffect
import android.graphics.Shader
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.paint
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.mikepenz.hypnoticcanvas.shaderBackground
import com.mikepenz.hypnoticcanvas.shaders.BlackCherryCosmos
import com.mikepenz.hypnoticcanvas.shaders.BubbleRings
import com.mikepenz.hypnoticcanvas.shaders.GlossyGradients
import com.mikepenz.hypnoticcanvas.shaders.GoldenMagma
import com.mikepenz.hypnoticcanvas.shaders.GradientFlow
import com.mikepenz.hypnoticcanvas.shaders.Heat
import com.mikepenz.hypnoticcanvas.shaders.IceReflection
import com.mikepenz.hypnoticcanvas.shaders.InkFlow
import com.mikepenz.hypnoticcanvas.shaders.MeshGradient
import com.mikepenz.hypnoticcanvas.shaders.MesmerizingLens
import com.mikepenz.hypnoticcanvas.shaders.OilFlow
import com.mikepenz.hypnoticcanvas.shaders.PrismGlass
import com.mikepenz.hypnoticcanvas.shaders.PurpleLiquid
import com.mikepenz.hypnoticcanvas.shaders.SpectralAurora
import com.mikepenz.hypnoticcanvas.shaders.Stage
import com.mikepenz.hypnoticcanvas.shaders.Stripy
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import it.fast4x.environment.Environment
import it.fast4x.environment.models.NavigationEndpoint
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.LocalPlayerServiceState
import it.fast4x.riplay.LocalSelectedQueue
import it.fast4x.riplay.R
import it.fast4x.riplay.appRunningInBackground
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.commonutils.durationTextToMillis
import it.fast4x.riplay.commonutils.setDisLikeState
import it.fast4x.riplay.commonutils.toThumbnail
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Info
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.defaultQueue
import it.fast4x.riplay.data.models.toUiMedia
import it.fast4x.riplay.enums.AnimatedGradient
import it.fast4x.riplay.enums.BackgroundProgress
import it.fast4x.riplay.enums.ColorPaletteMode
import it.fast4x.riplay.enums.ColorPaletteName
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.enums.PlayerBackgroundColors
import it.fast4x.riplay.enums.PlayerType
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.enums.QueueLoopType
import it.fast4x.riplay.enums.QueueType
import it.fast4x.riplay.enums.SongsNumber
import it.fast4x.riplay.enums.SwipeAnimationNoThumbnail
import it.fast4x.riplay.enums.ThumbnailCoverType
import it.fast4x.riplay.enums.ThumbnailType
import it.fast4x.riplay.extensions.equalizer.InternalEqualizerScreen
import it.fast4x.riplay.extensions.voice.VoiceCommand
import it.fast4x.riplay.extensions.voice.VoiceCommandExecutor
import it.fast4x.riplay.extensions.voice.VoiceCommandHelpDialog
import it.fast4x.riplay.extensions.voice.VoiceCommandParser
import it.fast4x.riplay.extensions.voice.rememberVoiceCommandController
import it.fast4x.riplay.cast.ritune.models.RiTuneRemoteCommand
import it.fast4x.riplay.cast.upnp.models.UpnpConnectionStatus
import it.fast4x.riplay.cast.upnp.models.UpnpRemoteCommand
import it.fast4x.riplay.enums.AudioVisualizerStyle
import it.fast4x.riplay.enums.CollapseValue
import it.fast4x.riplay.enums.PlayerTransitionAnimation
import it.fast4x.riplay.enums.QrType
import it.fast4x.riplay.extensions.appviewmodel.rememberIsNetworkConnected
import it.fast4x.riplay.extensions.artworkcovermix.ArtworkRepository
import it.fast4x.riplay.extensions.artworkcovermix.CoverMixBackground
import it.fast4x.riplay.extensions.hypnoticcanvasshaderfallback.shaderBackgroundFallback
import it.fast4x.riplay.extensions.qrcodeanalyzer.GenerateQrButton
import it.fast4x.riplay.musicvault.MusicVaultButton
import it.fast4x.riplay.ui.components.ActionPillButton
import it.fast4x.riplay.ui.screens.player.common.Queue
import it.fast4x.riplay.ui.components.DelayedControls
import it.fast4x.riplay.ui.components.LocalGlobalSheetState
import it.fast4x.riplay.ui.components.SheetBody
import it.fast4x.riplay.ui.components.themed.AddToPlaylistPlayerMenu
import it.fast4x.riplay.ui.components.themed.AudioCassette
import it.fast4x.riplay.ui.components.themed.BlurParamsDialog
import it.fast4x.riplay.ui.components.themed.CircularSlider
import it.fast4x.riplay.ui.components.themed.ConfirmationDialog
import it.fast4x.riplay.ui.components.themed.DefaultDialog
import it.fast4x.riplay.ui.components.themed.IconButton
import it.fast4x.riplay.ui.components.themed.NowPlayingSongIndicator
import it.fast4x.riplay.ui.components.themed.PlayerMenu
import it.fast4x.riplay.ui.components.themed.RotateThumbnailCoverAnimationModern
import it.fast4x.riplay.ui.components.themed.SecondaryTextButton
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.components.themed.ThumbnailOffsetDialog
import it.fast4x.riplay.ui.components.themed.Turntable
import it.fast4x.riplay.ui.components.themed.animateBrushRotation
import it.fast4x.riplay.ui.screens.player.common.Lyrics
import it.fast4x.riplay.ui.screens.player.common.NextVisualizer
import it.fast4x.riplay.ui.screens.player.common.StatsForNerds
import it.fast4x.riplay.ui.screens.player.unified.components.rememberPlayerSharedTextModifier
import it.fast4x.riplay.ui.screens.settings.isYtSyncEnabled
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.Motion
import it.fast4x.riplay.ui.styling.collapsedPlayerProgressBar
import it.fast4x.riplay.ui.styling.dynamicColorPaletteOf
import it.fast4x.riplay.ui.styling.favoritesIcon
import it.fast4x.riplay.ui.styling.favoritesOverlay
import it.fast4x.riplay.ui.styling.px
import it.fast4x.riplay.utils.BlurTransformation
import it.fast4x.riplay.utils.DisposableListener
import it.fast4x.riplay.utils.GlobalSharedData
import it.fast4x.riplay.utils.LandscapeToSquareTransformation
import it.fast4x.riplay.utils.SearchOnlineEntity
import it.fast4x.riplay.utils.addNext
import it.fast4x.riplay.utils.addToOnlineLikedSong
import it.fast4x.riplay.utils.animatedGradient
import it.fast4x.riplay.utils.applyIf
import it.fast4x.riplay.utils.asSong
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.applyIfWhenComposable
import it.fast4x.riplay.utils.currentWindow
import it.fast4x.riplay.utils.detectGestures
import it.fast4x.riplay.utils.doubleShadowDrop
import it.fast4x.riplay.utils.formatAsDuration
import it.fast4x.riplay.utils.formatAsTime
import it.fast4x.riplay.utils.getBitmapFromUrl
import it.fast4x.riplay.utils.getIconQueueLoopState
import it.fast4x.riplay.utils.getLikeState
import it.fast4x.riplay.utils.hide
import it.fast4x.riplay.utils.horizontalFadingEdge
import it.fast4x.riplay.utils.isAtLeastAndroid13
import it.fast4x.riplay.utils.isExplicit
import it.fast4x.riplay.utils.isLandscape
import it.fast4x.riplay.utils.isVideo
import it.fast4x.riplay.utils.mediaItemToggleLike
import it.fast4x.riplay.utils.mediaItems
import it.fast4x.riplay.utils.playAtIndex
import it.fast4x.riplay.utils.playNext
import it.fast4x.riplay.utils.playPrevious
import it.fast4x.riplay.utils.rememberSavableAnimatable
import it.fast4x.riplay.utils.removeFromOnlineLikedSong
import it.fast4x.riplay.utils.saturate
import it.fast4x.riplay.utils.seamlessPlay
import it.fast4x.riplay.utils.setQueueLoopState
import it.fast4x.riplay.utils.shuffleQueue
import it.fast4x.riplay.utils.origin
import it.fast4x.riplay.utils.playerArtistKey
import it.fast4x.riplay.utils.playerArtworkKey
import it.fast4x.riplay.utils.playerTitleKey
import it.fast4x.riplay.utils.rememberPlayerPositionAndDurationState
import it.fast4x.riplay.utils.verticalfadingEdge2
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import timber.log.Timber
import kotlin.Float.Companion.POSITIVE_INFINITY
import kotlin.enums.enumEntries
import kotlin.math.absoluteValue
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.milliseconds

@ExperimentalSerializationApi
@ExperimentalPermissionsApi
@ExperimentalMaterial3Api
@ExperimentalComposeUiApi
@ExperimentalTextApi
@SuppressLint(
    "SuspiciousIndentation", "RememberReturnType", "NewApi",
    "UnusedBoxWithConstraintsScope"
)
@ExperimentalFoundationApi
@ExperimentalAnimationApi
@UnstableApi
@Composable
fun UnifiedPlayer(
    navController: NavController,
    videoPlayerView: @Composable () -> Unit,
    onDismiss: () -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    backProgressFraction: () -> Float = { 0f },  // predictive back progress
) {

    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle()

    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle()

    // Se le impostazioni app e/o appearance non sono pronte, torniamo indietro in attesa che siano pronte
    if (!appSettingsManager.isInitialized || !appearanceSettingsManager.isInitialized) return

    val menuState = LocalGlobalSheetState.current

    val coroutineScope = rememberCoroutineScope()

    val routeKeySuffix = navController.currentDestination?.route
    val artworkKey = playerArtworkKey(routeKeySuffix)
    val titleSharedModifier = rememberPlayerSharedTextModifier(
        sharedTransitionScope = sharedTransitionScope,
        animatedVisibilityScope = animatedVisibilityScope,
        key = playerTitleKey(routeKeySuffix),
        animationType = appearanceSettings.value.playerTransitionAnimation
    )
    val artistSharedModifier = rememberPlayerSharedTextModifier(
        sharedTransitionScope = sharedTransitionScope,
        animatedVisibilityScope = animatedVisibilityScope,
        key = playerArtistKey(routeKeySuffix),
        animationType = appearanceSettings.value.playerTransitionAnimation
    )
    var isExiting by remember { mutableStateOf(false) }

    var openingFlight by remember { mutableStateOf(false) }

    // Serve a resettare il volo della cover nella transizione
    LaunchedEffect(Unit) {
        openingFlight = true                      // il volo di apertura è iniziato
        delay(700.milliseconds)         // durata massima del volo (preset più lento)
        openingFlight = false
    }

    val transitionActive = sharedTransitionScope?.isTransitionActive == true
    val dragEnabled = !isExiting && !transitionActive

//    LaunchedEffect(sharedTransitionScope?.isTransitionActive) {
//        Timber.d("UnifiedPlayer SHARED isTransitionActive=${sharedTransitionScope?.isTransitionActive}")
//    }

    @Composable
    fun artworkShared(key: String): Modifier {
        val sts = sharedTransitionScope ?: return Modifier
        val avs = animatedVisibilityScope ?: return Modifier
        return with(sts) {
            Modifier.sharedElement(
                rememberSharedContentState(key),
                animatedVisibilityScope = avs,
                boundsTransform = { initial, target ->
//                    Timber.d(
//                        "FLIGHT initial=[${initial.left.roundToInt()},${initial.top.roundToInt()} → ${initial.right.roundToInt()},${initial.bottom.roundToInt()}] " +
//                                "target=[${target.left.roundToInt()},${target.top.roundToInt()} → ${target.right.roundToInt()},${target.bottom.roundToInt()}]"
//                    )
                    PlayerTransitionAnimation.playerBoundsAnimation(
                        appearanceSettings.value.playerTransitionAnimation,
                        initial,
                        target
                    )
                }
            )
        }
    }

    // Da applicare alle sezioni testuali o altri blocchi ma non alla cover
    val contentAlpha by animateFloatAsState(
        targetValue = if (sharedTransitionScope?.isTransitionActive == true) 0f else 1f,
        animationSpec = Motion.enterTween(delayMillis = 80),
        label = "playerContentAlpha",
    )

    val playerThumbnailSize = appearanceSettings.value.playerThumbnailSize
    val playerThumbnailSizeL = appearanceSettings.value.playerThumbnailSizeL

    val disablePlayerHorizontalSwipe = appearanceSettings.value.disablePlayerHorizontalSwipe
    val showlyricsthumbnail = appearanceSettings.value.showLyricsThumbnail

    val binder = LocalPlayerServiceBinder.current

    binder?.hybridPlayer ?: return
    if (binder.hybridPlayer.currentTimeline.windowCount == 0) return

    val playerState = LocalPlayerServiceState.current

    var isRotated by rememberSaveable { mutableStateOf(false) }
    val rotationAngle by animateFloatAsState(
        targetValue = if (isRotated) 360F else 0f,
        animationSpec = tween(durationMillis = 200), label = ""
    )

    val visualizerEnabled = appearanceSettings.value.audioVisualizerStyleInPlayer != AudioVisualizerStyle.NONE

    val blurStrength = appearanceSettings.value.blurStrength
    val thumbnailSpacing = appearanceSettings.value.thumbnailSpacing
    val thumbnailSpacingL = appearanceSettings.value.thumbnailSpacingL
    val thumbnailFade = appearanceSettings.value.thumbnailFade
    val thumbnailFadeEx = appearanceSettings.value.thumbnailFadeEx
    val imageCoverSize = appearanceSettings.value.imageCoverSize

    var showBlurPlayerDialog by rememberSaveable {
        mutableStateOf(false)
    }
    var showThumbnailOffsetDialog by rememberSaveable {
        mutableStateOf(false)
    }
    var isShowingLyrics by rememberSaveable {
        mutableStateOf(false)
    }
    val showvisthumbnail = appearanceSettings.value.showvisthumbnail

    var isShowingVisualizer by rememberSaveable {
        mutableStateOf(false)
    }

    if (showBlurPlayerDialog) {

        BlurParamsDialog(
            onDismiss = { showBlurPlayerDialog = false },
            scaleValue = {
                coroutineScope.launch {
                    val new = appearanceSettingsManager.activeSettings.value.copy(blurStrength = it)
                    appearanceSettingsManager.updatePreset(new)
                }
            },
            darkenFactorValue = {
                coroutineScope.launch {
                    val new = appearanceSettingsManager.activeSettings.value.copy(blurDarkenFactor = it)
                    appearanceSettingsManager.updatePreset(new)
                }
            }
        )

    }

    if (showThumbnailOffsetDialog) {

        ThumbnailOffsetDialog(
            onDismiss = { showThumbnailOffsetDialog = false },
            spacingValue = {
                coroutineScope.launch {
                    val new = appearanceSettingsManager.activeSettings.value.copy(thumbnailSpacing = it)
                    appearanceSettingsManager.updatePreset(new)
                }
            },
            spacingValueL = {
                coroutineScope.launch {
                    val new = appearanceSettingsManager.activeSettings.value.copy(thumbnailSpacingL = it)
                    appearanceSettingsManager.updatePreset(new)
                }
            },
            fadeValue = {
                coroutineScope.launch {
                    val new = appearanceSettingsManager.activeSettings.value.copy(thumbnailFade = it)
                    appearanceSettingsManager.updatePreset(new)
                }
            },
            fadeValueEx = {
                coroutineScope.launch {
                    val new = appearanceSettingsManager.activeSettings.value.copy(thumbnailFadeEx = it)
                    appearanceSettingsManager.updatePreset(new)
                }
            },
            imageCoverSizeValue = {
                coroutineScope.launch {
                    val new = appearanceSettingsManager.activeSettings.value.copy(imageCoverSize = it)
                    appearanceSettingsManager.updatePreset(new)
                }
            }
        )
    }


    val context = LocalContext.current

    val voiceCommandExecutor = remember(binder, appSettingsManager) {
        VoiceCommandExecutor(context, binder, appSettingsManager)
    }
    var showVoiceCommandHelp by rememberSaveable { mutableStateOf(false) }
    // isPlaybackRunning and resumePlayback are essential in hands-free mode:
    // without them the controller never knows whether a song is playing, waits
    // for nothing before opening the detector, and — worse — never resumes the
    // song after a recognition session that found no command, leaving the
    // player stuck in silence.
    val voiceCommandController = rememberVoiceCommandController(
        isPlaybackRunning = { playerState.isPlaying }
    ) { transcript, _ ->
        if (!appSettings.value.voiceCommandsHandsFree) {
            SmartMessage(
                message = context.resources.getString(R.string.voice_you_said, transcript),
                context = context
            )
        }
        val command = VoiceCommandParser.parse(transcript)
        if (command == VoiceCommand.Unknown) {
            if (!appSettings.value.voiceCommandsHandsFree) {
                SmartMessage(
                    message = context.resources.getString(R.string.voice_unknown_command),
                    type = PopupType.Error,
                    context = context
                )
            }
            return@rememberVoiceCommandController
        }
        val result = voiceCommandExecutor.execute(command)
        SmartMessage(
            message = result.message,
            type = if (result.isError) PopupType.Error else PopupType.Success,
            context = context
        )
    }

    SideEffect {
        voiceCommandController.resumePlayback = {
            binder.hybridPlayer.play()
        }
        voiceCommandController.onHandsFreeAborted = {
            coroutineScope.launch {
                appSettingsManager.updateSettings(
                    appSettingsManager.activeSettings.value.copy(voiceCommandsHandsFree = false)
                )
            }
            SmartMessage(
                message = context.resources.getString(R.string.voice_hands_free_stopped),
                type = PopupType.Warning,
                context = context
            )
        }
        voiceCommandController.onRecognitionUnavailable = {
            SmartMessage(
                message = context.resources.getString(R.string.voice_unavailable),
                type = PopupType.Error,
                context = context
            )
        }
    }

    LaunchedEffect(appSettings.value.voiceCommandsHandsFree) {
        // La modalità hand free ha vari bug da sistemare quindi al momento la disattiviamo
        //voiceCommandController.setHandsFreeMode(appSettings.value.voiceCommandsHandsFree)
        voiceCommandController.setHandsFreeMode(false)
    }

    if (showVoiceCommandHelp) {
        VoiceCommandHelpDialog(
            isHandsFree = appSettings.value.voiceCommandsHandsFree,
            onHandsFreeChange = { enabled ->
                coroutineScope.launch {
                    appSettingsManager.updateSettings(
                        appSettingsManager.activeSettings.value.copy(voiceCommandsHandsFree = enabled)
                    )
                }
            },
            onDismiss = { showVoiceCommandHelp = false }
        )
    }

    val selectedQueue = LocalSelectedQueue.current
    var mediaItems by remember {
        mutableStateOf(binder.hybridPlayer.currentTimeline?.mediaItems)
    }
    var mediaItemIndex by remember {
        mutableIntStateOf((if (binder.hybridPlayer?.mediaItemCount == 0) -1 else binder.hybridPlayer?.currentMediaItemIndex) ?: 0)
    }
    val queueDurationExpanded = appearanceSettings.value.queueDurationExpanded
    val miniQueueExpanded = appearanceSettings.value.miniQueueExpanded
    val statsExpanded = appearanceSettings.value.statsExpanded
    val actionExpanded = appearanceSettings.value.actionExpanded
    val colorPaletteName = appearanceSettings.value.colorPaletteName

    fun PagerState.offsetForPage(page: Int) = (currentPage - page) + currentPageOffsetFraction

    fun PagerState.startOffsetForPage(page: Int): Float {
        return offsetForPage(page).coerceAtLeast(0f)
    }

    fun PagerState.endOffsetForPage(page: Int): Float {
        return offsetForPage(page).coerceAtMost(0f)
    }

    class CirclePath(private val progress: Float, private val origin: Offset = Offset(0f, 0f)) :
        Shape {
        override fun createOutline(
            size: Size, layoutDirection: LayoutDirection, density: Density
        ): Outline {

            val center = Offset(
                x = size.center.x - ((size.center.x - origin.x) * (1f - progress)),
                y = size.center.y - ((size.center.y - origin.y) * (1f - progress)),
            )
            val radius = (sqrt(
                size.height * size.height + size.width * size.width
            ) * .5f) * progress

            return Outline.Generic(Path().apply {
                addOval(
                    Rect(
                        center = center,
                        radius = radius,
                    )
                )
            })
        }
    }


    val queueLoopType = appSettings.value.queueLoopType

    binder.hybridPlayer?.DisposableListener {
        object : Player.Listener {
//            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
//                nullableMediaItem = mediaItem
//            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                mediaItems = timeline.mediaItems
                mediaItemIndex = binder.hybridPlayer?.currentMediaItemIndex ?: 0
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
                super.onRepeatModeChanged(repeatMode)
            }

        }
    }

    val mediaItem = playerState.mediaInfo?.mediaItem ?: return

    val pagerState = rememberPagerState(pageCount = { mediaItems?.size ?: 0}, initialPage = mediaItemIndex,)
    val pagerStateFS = rememberPagerState(pageCount = { mediaItems?.size ?: 0 }, initialPage = mediaItemIndex,)
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()
    val isDraggedFS by pagerStateFS.interactionSource.collectIsDraggedAsState()

    var isShowingSleepTimerDialog by rememberSaveable {
        mutableStateOf(false)
    }

    var delayedSleepTimer by rememberSaveable {
        mutableStateOf(false)
    }

    val sleepTimerMillisLeft by (binder.sleepTimerMillisLeft
        ?: flowOf(null))
        .collectAsState(initial = null)

    val positionAndDurationState = rememberPlayerPositionAndDurationState(binder)
    val durationState = remember {
        derivedStateOf { positionAndDurationState.value.second }   // da usare solo dove devo passare solo la durata
    }

    val timeRemaining by remember {
        derivedStateOf {
            positionAndDurationState.value.second.toInt() - positionAndDurationState.value.first.toInt()
        }
    }

    val windowInsets = WindowInsets.systemBars

    var albumInfo by remember {
        mutableStateOf(mediaItem.mediaMetadata.extras?.getString("albumId")?.let { albumId ->
            Info(albumId, null)
        })
    }

    var artistsInfo by remember {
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
    val actionspacedevenly = appearanceSettings.value.actionsSpacedEvenly
    val expandedplayer = appearanceSettings.value.expandedPlayer

    var updateBrush by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit, showlyricsthumbnail) {
        if (showlyricsthumbnail) {
            val new = appearanceSettingsManager.activeSettings.value.copy(expandedPlayer = false)
            appearanceSettingsManager.updatePreset(new)
        }
    }

    LaunchedEffect(mediaItem.mediaId) {
        withContext(Dispatchers.IO) {
            albumInfo = Database.songAlbumInfo(mediaItem.mediaId)
            artistsInfo = Database.songArtistInfo(mediaItem.mediaId)
        }
        updateBrush = true
    }


    val ExistIdsExtras =
        mediaItem.mediaMetadata.extras?.getStringArrayList("artistIds")?.size.toString()
    val ExistAlbumIdExtras = mediaItem.mediaMetadata.extras?.getString("albumId")

    var albumId = albumInfo?.id
    if (albumId == null) albumId = ExistAlbumIdExtras

    var artistIds = arrayListOf<String>()
    var artistNames = arrayListOf<String>()


    artistsInfo?.forEach { (id) -> artistIds = arrayListOf(id) }
    if (ExistIdsExtras.equals(0)
            .not()
    ) mediaItem.mediaMetadata.extras?.getStringArrayList("artistIds")?.toCollection(artistIds)

    artistsInfo?.forEach { (name) -> artistNames = arrayListOf(name) }
    if (ExistIdsExtras.equals(0)
            .not()
    ) mediaItem.mediaMetadata.extras?.getStringArrayList("artistNames")?.toCollection(artistNames)

    if (artistsInfo?.isEmpty() == true && ExistIdsExtras.equals(0).not()) {
        artistsInfo = artistNames.let { artistNames ->
            artistIds.let { artistIds ->
                artistNames.zip(artistIds).map {
                    Info(it.second, it.first)
                }
            }
        }
    }

    var likedAt by rememberSaveable {
        mutableStateOf<Long?>(null)
    }

    LaunchedEffect(mediaItem.mediaId) {
        withContext(Dispatchers.IO) {
            Database.likedAt(mediaItem.mediaId).distinctUntilChanged().collect { likedAt = it }
        }
        updateBrush = true
    }


    var coverMixArtworks by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(mediaItem.mediaId) {
        coverMixArtworks = ArtworkRepository.artworksFor(
            context = context,
            mediaId = mediaItem.mediaId,
            rawTitle = mediaItem.mediaMetadata.title?.toString().orEmpty(),
            artist = mediaItem.mediaMetadata.artist?.toString()
                ?: mediaItem.mediaMetadata.extras?.getStringArrayList("artistNames")?.firstOrNull(),
            fallbackThumb = mediaItem.mediaMetadata.artworkUri.toString(),
            forceRefresh = false
        )
    }

    LaunchedEffect(mediaItemIndex, mediaItems) {
        val next = mediaItems?.getOrNull(mediaItemIndex + 1) ?: return@LaunchedEffect
        ArtworkRepository.artworksFor(
            context = context,
            mediaId = next.mediaId,
            rawTitle = next.mediaMetadata.title?.toString().orEmpty(),
            artist = next.mediaMetadata.artist?.toString()
                ?: next.mediaMetadata.extras?.getStringArrayList("artistNames")?.firstOrNull(),
            fallbackThumb = next.mediaMetadata.artworkUri.toString()
        )
    }

    val showthumbnail = appearanceSettings.value.showThumbnail

    val showButtonPlayerAddToPlaylist = appearanceSettings.value.showButtonPlayerAddToPlaylist
    val showButtonPlayerLoop = appearanceSettings.value.showButtonPlayerLoop
    val showButtonPlayerLyrics = appearanceSettings.value.showButtonPlayerLyrics
    val expandedplayertoggle = appearanceSettings.value.expandedPlayerToggle
    val showButtonPlayerShuffle = appearanceSettings.value.showButtonPlayerShuffle
    val showButtonPlayerSleepTimer = appearanceSettings.value.showButtonPlayerSleepTimer
    val showButtonPlayerMenu = appearanceSettings.value.showButtonPlayerMenu
    val showButtonPlayerStartRadio = appearanceSettings.value.showButtonPlayerStartRadio
    val showButtonPlayerSystemEqualizer = appearanceSettings.value.showButtonPlayerSystemEqualizer
    val showButtonPlayerVideo = appearanceSettings.value.showButtonPlayerVideo

    val showTotalTimeQueue = appearanceSettings.value.showTotalTimeQueue
    val backgroundProgress = appearanceSettings.value.backgroundProgress


    var showCircularSlider by rememberSaveable {
        mutableStateOf(false)
    }
    val showsongs = appearanceSettings.value.showsongs
    val showalbumcover = appearanceSettings.value.showalbumcover
    val tapqueue = appearanceSettings.value.tapqueue
    val swipeUpQueue = appearanceSettings.value.swipeUpQueue
    val playerType = appearanceSettings.value.playerType
    val queueType = appearanceSettings.value.queueType
    val noblur = appearanceSettings.value.noblur
    val fadingedge = appearanceSettings.value.fadingedge
    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp
    val screenHeight = configuration.screenHeightDp.dp

    //val jumpPrevious = appearanceSettings.jumpPrevious

    if (isShowingSleepTimerDialog) {
        if (sleepTimerMillisLeft != null) {
            ConfirmationDialog(
                text = stringResource(R.string.stop_sleep_timer),
                cancelText = stringResource(R.string.no),
                confirmText = stringResource(R.string.stop),
                onDismiss = { isShowingSleepTimerDialog = false },
                onConfirm = {
                    binder.cancelAutoCloseTimer()
                    delayedSleepTimer = false
                    //onDismiss()
                }
            )
        } else {
            DefaultDialog(
                onDismiss = { isShowingSleepTimerDialog = false }
            ) {
                var amount by rememberSaveable {
                    mutableStateOf(1)
                }

                BasicText(
                    text = stringResource(R.string.set_sleep_timer),
                    style = AtelierType.cardTitle.copy(color = colorPalette().text),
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
                                style = AtelierType.cardTitle.copy(color = colorPalette().text)
                            )
                        }

                        Box(contentAlignment = Alignment.Center) {
                            BasicText(
                                text = stringResource(
                                    R.string.left,
                                    formatAsDuration(amount * 5 * 60 * 1000L)
                                ),
                                style = AtelierType.cardTitle.copy(color = colorPalette().text),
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
                                style = AtelierType.cardTitle.copy(color = colorPalette().text)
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

                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier
                        .padding(bottom = 20.dp)
                        .fillMaxWidth()
                ) {
                    SecondaryTextButton(
                        text = stringResource(R.string.set_to) + " "
                                + formatAsDuration(timeRemaining.toLong())
                                + " " + stringResource(R.string.end_of_song),
                        onClick = {
                            binder.startAutoCloseTimer(timeRemaining.toLong())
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
                            binder.startAutoCloseTimer(amount * 5 * 60 * 1000L)
                            isShowingSleepTimerDialog = false
                        },
                        icon = R.drawable.checkmark,
                        color = colorPalette().accent
                    )
                }
            }
        }
    }

    val color = colorPalette()
    var dynamicColorPalette by remember { mutableStateOf(color) }
    var dominant by rememberSaveable { mutableStateOf(0) }
    var vibrant by rememberSaveable { mutableStateOf(0) }
    var lightVibrant by rememberSaveable { mutableStateOf(0) }
    var darkVibrant by rememberSaveable { mutableStateOf(0) }
    var muted by rememberSaveable { mutableStateOf(0) }
    var lightMuted by rememberSaveable { mutableStateOf(0) }
    var darkMuted by rememberSaveable { mutableStateOf(0) }

    val colorPaletteMode = appearanceSettings.value.colorPaletteMode

    var lightTheme =
        colorPaletteMode == ColorPaletteMode.Light || (colorPaletteMode == ColorPaletteMode.System && (!isSystemInDarkTheme()))
    var ratio = if (lightTheme) 1f else 0.5f

    fun Color.darkenBy(): Color {
        return copy(
            red = red * ratio,
            green = green * ratio,
            blue = blue * ratio,
            alpha = alpha
        )
    }

    val playerBackgroundColors = appearanceSettings.value.playerBackgroundColors
    val animatedGradient = appearanceSettings.value.animatedGradient
    val isGradientBackgroundEnabled =
        playerBackgroundColors == PlayerBackgroundColors.ThemeColorGradient ||
                playerBackgroundColors == PlayerBackgroundColors.CoverColorGradient ||
                playerBackgroundColors == PlayerBackgroundColors.AnimatedGradient

    LaunchedEffect(mediaItem.mediaId, updateBrush) {
        if (playerBackgroundColors == PlayerBackgroundColors.CoverColorGradient ||
            playerBackgroundColors == PlayerBackgroundColors.CoverColor ||
            playerBackgroundColors == PlayerBackgroundColors.AnimatedGradient || updateBrush
        ) {
            try {
                val bitmap = getBitmapFromUrl(
                    context,
                    binder.hybridPlayer?.currentWindow?.mediaItem?.mediaMetadata?.artworkUri.toString().toThumbnail(1200)
                        .toString()
                )

                if (bitmap == null) {
                    dynamicColorPalette = color
                } else {
                    dynamicColorPalette = dynamicColorPaletteOf(
                        bitmap,
                        !lightTheme
                    ) ?: color

                    val scaledBitmap = Bitmap.createScaledBitmap(bitmap, 100, 100, false)
                    val palette = Palette.from(scaledBitmap).generate()

                    dominant = palette.getDominantColor(dynamicColorPalette.accent.toArgb())
                    vibrant = palette.getVibrantColor(dynamicColorPalette.accent.toArgb())
                    lightVibrant = palette.getLightVibrantColor(dynamicColorPalette.accent.toArgb())
                    darkVibrant = palette.getDarkVibrantColor(dynamicColorPalette.accent.toArgb())
                    muted = palette.getMutedColor(dynamicColorPalette.accent.toArgb())
                    lightMuted = palette.getLightMutedColor(dynamicColorPalette.accent.toArgb())
                    darkMuted = palette.getDarkMutedColor(dynamicColorPalette.accent.toArgb())
                }

            } catch (e: Exception) {
                dynamicColorPalette = color
            }

        }
    }

    var sizeShader by remember { mutableStateOf(Size.Zero) }

    val shaderA = LinearGradientShader(
        Offset(sizeShader.width / 2f, 0f),
        Offset(sizeShader.width / 2f, sizeShader.height),
        listOf(
            dynamicColorPalette.background2,
            colorPalette().background2,
        ),
        listOf(0f, 1f)
    )

    val shaderB = LinearGradientShader(
        Offset(sizeShader.width / 2f, 0f),
        Offset(sizeShader.width / 2f, sizeShader.height),
        listOf(
            colorPalette().background1,
            dynamicColorPalette.accent,
        ),
        listOf(0f, 1f)
    )

    val shaderMask = LinearGradientShader(
        Offset(sizeShader.width / 2f, 0f),
        Offset(sizeShader.width / 2f, sizeShader.height),
        listOf(
            //Color.White,
            colorPalette().background2,
            Color.Transparent,
        ),
        listOf(0f, 1f)
    )

    val brushA by animateBrushRotation(shaderA, sizeShader, 20_000, true)
    val brushB by animateBrushRotation(shaderB, sizeShader, 12_000, false)
    val brushMask by animateBrushRotation(shaderMask, sizeShader, 15_000, true)

    val (thumbnailSizeDp, thumbnailSizePx) = Dimensions.thumbnails.player.song.let {
        it to (it - 64.dp).px
    }

    val blurRadius = if ((isShowingLyrics && !isShowingVisualizer) || !noblur)
        blurStrength.toInt() else 0

    val request = remember(mediaItem.mediaId, showthumbnail, blurRadius) {
        ImageRequest.Builder(context)
            .data(
                mediaItem.mediaMetadata.artworkUri.toString().toThumbnail(1200)
            )
            .size(1200, 1200)
            .transformations(
                listOf(
                    LandscapeToSquareTransformation(1200),
                    if (showthumbnail) {
                        BlurTransformation(scale = 0.5f, radius = blurStrength.toInt())
                    } else {
                        BlurTransformation(scale = 0.5f, radius = blurRadius)
                    }
                )
            )
            .build()
    }

    val painter = rememberAsyncImagePainter(model = request)


    var totalPlayTimes = 0L
    mediaItems?.forEach {
        totalPlayTimes += it.mediaMetadata.extras?.getString("durationText")?.let { it1 ->
            durationTextToMillis(it1)
        } ?: 0
    }


    //val thumbnailTapEnabled by rememberPreference(THUMBNAIL_TAP_ENABLED.key, true)
    val thumbnailTapEnabled = appearanceSettings.value.thumbnailTapEnabled
    //val showNextSongsInPlayer by rememberPreference(SHOW_NEXT_SONGS_IN_PLAYER.key, false)
    val showNextSongsInPlayer = appearanceSettings.value.showNextSongsInPlayer

    var showQueue by rememberSaveable { mutableStateOf(false) }
    var showSearchEntity by rememberSaveable { mutableStateOf(false) }

    val transparentBackgroundActionBarPlayer = appearanceSettings.value.transparentBackgroundActionBarPlayer

    val showTopActionsBar = appearanceSettings.value.showTopActionsBar
    val showPlayerActionsBar = appearanceSettings.value.showPlayerActionsBar

    var containerModifier = Modifier
        .padding(bottom = 0.dp)
    var deltaX by rememberSaveable { mutableFloatStateOf(0f) }
    val blackgradient = appearanceSettings.value.blackgradient
    val bottomgradient = appearanceSettings.value.bottomGradient
    val disableScrollingText = appearanceSettings.value.disableScrollingText
    val discoverIsEnabled = appSettings.value.discoverIsEnabled
    val titleExpanded = appearanceSettings.value.titleExpanded
    val timelineExpanded = appearanceSettings.value.timelineExpanded
    val controlsExpanded = appearanceSettings.value.controlsExpanded

    val showCoverThumbnailAnimation = appearanceSettings.value.showCoverThumbnailAnimation
    val coverThumbnailAnimation = appearanceSettings.value.coverThumbnailAnimation

    var valueGrad by rememberSaveable { mutableIntStateOf(2) }
    val gradients = enumEntries<AnimatedGradient>().toTypedArray()
    var tempGradient by rememberSaveable { mutableStateOf(AnimatedGradient.Linear) }

    val albumCoverRotation = appearanceSettings.value.albumCoverRotation
    var circleOffsetY by rememberSaveable { mutableFloatStateOf(0f) }

    // Animiamo lo sfondo dello shader per tutti i background animati in base allo stato del player, si muove quando è in play
    var targetShaderSpeed by remember(playerState.isPlaying) { mutableFloatStateOf(if (playerState.isPlaying) .5f else 0f) }
    val animatedTargetShaderValue by animateFloatAsState(
        targetValue = targetShaderSpeed,
        animationSpec = tween(durationMillis = 250),
        label = "progress"
    )


    if (animatedGradient == AnimatedGradient.Random) {
        LaunchedEffect(mediaItem.mediaId) {
            valueGrad = (2..14).random()
        }
        tempGradient = gradients[valueGrad]
    }

    if (playerBackgroundColors == PlayerBackgroundColors.BlurredCoverMix) {
        CoverMixBackground(
            artworks = coverMixArtworks,
            fallbackColors = listOf(dynamicColorPalette.background1, dynamicColorPalette.accent),
            //modifier = Modifier.matchParentSize()
        )
    } else if (playerBackgroundColors == PlayerBackgroundColors.MidnightOdyssey) {
        containerModifier = containerModifier
            .background(dynamicColorPalette.accent.copy(0.8f).compositeOver(Color.Black))
    } else if (playerBackgroundColors == PlayerBackgroundColors.AtelierAmbient) {
        containerModifier = containerModifier.atelierAmbientBackground()
    } else if (!isGradientBackgroundEnabled) {
        if (playerBackgroundColors == PlayerBackgroundColors.BlurredCoverColor && (playerType == PlayerType.Essential || (showthumbnail && (!albumCoverRotation)))) {
            containerModifier = containerModifier
                .background(dynamicColorPalette.background1)
                .paint(
                    painter = painter,
                    contentScale = ContentScale.Crop,
                    sizeToIntrinsics = false
                )
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        1.0f to if (bottomgradient) if (colorPaletteMode == ColorPaletteMode.Light) Color.White.copy(
                            if (isLandscape) 0.8f else 0.75f
                        ) else Color.Black.copy(if (isLandscape) 0.8f else 0.75f) else Color.Transparent,
                        startY = if (isLandscape) 600f else if (expandedplayer) 1300f else 950f,
                        endY = POSITIVE_INFINITY
                    )
                )
                .background(
                    if (bottomgradient) if (isLandscape) if (colorPaletteMode == ColorPaletteMode.Light) Color.White.copy(
                        0.25f
                    ) else Color.Black.copy(0.25f) else Color.Transparent else Color.Transparent
                )
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        //if (thumbnailTapEnabled && !showthumbnail) {
                        if (thumbnailTapEnabled) {
                            if (isShowingVisualizer) isShowingVisualizer = false
                            isShowingLyrics = !isShowingLyrics
                        }
                    },
//                    onDoubleClick = {
//                        if (!showlyricsthumbnail && !showvisthumbnail)
//                            showthumbnail = !showthumbnail
//                    },
                    onLongClick = {
                        if (showthumbnail || (isShowingLyrics && !isShowingVisualizer) || !noblur)
                            showBlurPlayerDialog = true
                    }
                )
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, dragAmount ->
                            deltaX = dragAmount
                        },
                        onDragStart = {
                            //Log.d("mediaItemGesture","ondragStart offset ${it}")
                        },
                        onDragEnd = {
                            if (!disablePlayerHorizontalSwipe && playerType == PlayerType.Essential) {
                                if (deltaX > 5) {
                                    binder.hybridPlayer?.playPrevious()
                                    Timber.d("OnlinePlayer Swipe to LEFT 1 deltaX $deltaX")
                                } else if (deltaX < -5) {
                                    binder.hybridPlayer?.playNext()
                                    Timber.d("OnlinePlayer Swipe to RIGHT 1 deltaX $deltaX")
                                }

                            }

                        }

                    )
                }

        } else if (playerBackgroundColors == PlayerBackgroundColors.ColorPalette) {
            containerModifier = containerModifier
                .drawBehind {
                    val colors = listOf(
                        Color(dominant),
                        Color(vibrant),
                        Color(lightVibrant),
                        Color(darkVibrant),
                        Color(muted),
                        Color(lightMuted),
                        Color(darkMuted)
                    )
                    val boxheight = (size.height) / 7
                    colors.forEachIndexed { i, color ->
                        drawRect(
                            color = colors[i],
                            topLeft = Offset(0f, i * boxheight),
                            size = Size(size.width, boxheight)
                        )
                    }
                }
        } else if (playerBackgroundColors == PlayerBackgroundColors.CoverColor) {
            containerModifier = containerModifier
                .background(dynamicColorPalette.background1)
        } else if (playerBackgroundColors == PlayerBackgroundColors.ThemeColor) {
            containerModifier = containerModifier
                .background(color.background1)
        }
    } else {
        // Aggiungiamo un background generale in modo da non rendere il background invisibile
        containerModifier = containerModifier.background(dynamicColorPalette.background0)

        when (playerBackgroundColors) {

            PlayerBackgroundColors.AnimatedGradient -> {
                if (animatedGradient == AnimatedGradient.FluidCoverColorGradient ||
                    animatedGradient == AnimatedGradient.FluidThemeColorGradient
                ) {
                    containerModifier = containerModifier
                        .onSizeChanged {
                            sizeShader = Size(it.width.toFloat(), it.height.toFloat())
                        }
                        .applyIfWhenComposable(isAtLeastAndroid13) {
                            drawBehind {
                                drawRect(brush = brushA)
                                drawRect(brush = brushMask, blendMode = BlendMode.DstOut)
                                drawRect(brush = brushB, blendMode = BlendMode.DstAtop)
                            }
                        }
                        .applyIfWhenComposable(!isAtLeastAndroid13) {
                            shaderBackgroundFallback(
                                AnimatedGradient.FluidThemeColorGradient,
                                speed = animatedTargetShaderValue
                            )
                        }
                } else if ((animatedGradient == AnimatedGradient.Random && tempGradient == gradients[2]) || animatedGradient == AnimatedGradient.Linear) {
                    containerModifier = containerModifier
                        .onSizeChanged {
                            sizeShader = Size(it.width.toFloat(), it.height.toFloat())
                        }
                        .applyIfWhenComposable(isAtLeastAndroid13) {
                            animatedGradient(
                                playerState.isPlaying,
                                saturate(dominant).darkenBy(),
                                saturate(vibrant).darkenBy(),
                                saturate(lightVibrant).darkenBy(),
                                saturate(darkVibrant).darkenBy(),
                                saturate(muted).darkenBy(),
                                saturate(lightMuted).darkenBy(),
                                saturate(darkMuted).darkenBy()
                            )
                        }
                        .applyIfWhenComposable(!isAtLeastAndroid13) {
                            shaderBackgroundFallback(
                                AnimatedGradient.Linear,
                                speed = animatedTargetShaderValue
                            )
                        }
                } else if ((animatedGradient == AnimatedGradient.Random && tempGradient == gradients[3]) || animatedGradient == AnimatedGradient.Mesh) {
                    containerModifier = containerModifier
                        .onSizeChanged {
                            sizeShader = Size(it.width.toFloat(), it.height.toFloat())
                        }
                        .applyIfWhenComposable(!appRunningInBackground && isAtLeastAndroid13) {
                            shaderBackground(
                                MeshGradient(
                                    arrayOf(
                                        saturate(vibrant).darkenBy(),
                                        saturate(lightVibrant).darkenBy(),
                                        saturate(darkVibrant).darkenBy(),
                                        saturate(muted).darkenBy(),
                                        saturate(lightMuted).darkenBy(),
                                        saturate(darkMuted).darkenBy(),
                                        saturate(dominant).darkenBy()
                                    ),
                                    scale = 1f
                                )
                            )
                        }
                        .applyIfWhenComposable(!isAtLeastAndroid13) {
                            shaderBackgroundFallback(
                                AnimatedGradient.Mesh,
                                speed = animatedTargetShaderValue
                            )
                        }
                } else if ((animatedGradient == AnimatedGradient.Random && tempGradient == gradients[4]) || animatedGradient == AnimatedGradient.MesmerizingLens) {
                    containerModifier = containerModifier
                        .onSizeChanged {
                            sizeShader = Size(it.width.toFloat(), it.height.toFloat())
                        }
                        .applyIfWhenComposable(isAtLeastAndroid13) {
                            shaderBackground(
                                MesmerizingLens,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .applyIfWhenComposable(!isAtLeastAndroid13) {
                            shaderBackgroundFallback(
                                AnimatedGradient.MesmerizingLens,
                                speed = animatedTargetShaderValue
                            )
                        }
                } else if ((animatedGradient == AnimatedGradient.Random && tempGradient == gradients[5]) || animatedGradient == AnimatedGradient.GlossyGradients) {
                    containerModifier = containerModifier
                        .onSizeChanged {
                            sizeShader = Size(it.width.toFloat(), it.height.toFloat())
                        }
                        .applyIfWhenComposable(isAtLeastAndroid13) {
                            shaderBackground(
                                GlossyGradients,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .applyIfWhenComposable(!isAtLeastAndroid13) {
                            shaderBackgroundFallback(
                                AnimatedGradient.GlossyGradients,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .background(if (!lightTheme) Color.Black.copy(0.2f) else Color.Transparent)
                } else if ((animatedGradient == AnimatedGradient.Random && tempGradient == gradients[6]) || animatedGradient == AnimatedGradient.GradientFlow) {
                    containerModifier = containerModifier
                        .onSizeChanged {
                            sizeShader = Size(it.width.toFloat(), it.height.toFloat())
                        }
                        .applyIfWhenComposable(isAtLeastAndroid13) {
                            shaderBackground(
                                GradientFlow,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .applyIfWhenComposable(!isAtLeastAndroid13) {
                            shaderBackgroundFallback(
                                AnimatedGradient.GradientFlow,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .background(if (!lightTheme) Color.Black.copy(0.2f) else Color.Transparent)
                } else if ((animatedGradient == AnimatedGradient.Random && tempGradient == gradients[7]) || animatedGradient == AnimatedGradient.PurpleLiquid) {
                    containerModifier = containerModifier
                        .onSizeChanged {
                            sizeShader = Size(it.width.toFloat(), it.height.toFloat())
                        }
                        .applyIfWhenComposable(isAtLeastAndroid13) {
                            shaderBackground(
                                PurpleLiquid,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .applyIfWhenComposable(!isAtLeastAndroid13) {
                            shaderBackgroundFallback(
                                AnimatedGradient.PurpleLiquid,
                                speed = animatedTargetShaderValue
                            )
                        }
                } else if ((animatedGradient == AnimatedGradient.Random && tempGradient == gradients[8]) || animatedGradient == AnimatedGradient.InkFlow) {
                    containerModifier = containerModifier
                        .onSizeChanged {
                            sizeShader = Size(it.width.toFloat(), it.height.toFloat())
                        }
                        .applyIfWhenComposable(isAtLeastAndroid13) {
                            shaderBackground(
                                InkFlow,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .applyIfWhenComposable(!isAtLeastAndroid13) {
                            shaderBackgroundFallback(
                                AnimatedGradient.InkFlow,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .background(if (lightTheme) Color.White.copy(0.4f) else Color.Transparent)
                } else if ((animatedGradient == AnimatedGradient.Random && tempGradient == gradients[9]) || animatedGradient == AnimatedGradient.OilFlow) {
                    containerModifier = containerModifier
                        .onSizeChanged {
                            sizeShader = Size(it.width.toFloat(), it.height.toFloat())
                        }
                        .applyIfWhenComposable(isAtLeastAndroid13) {
                            shaderBackground(
                                OilFlow,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .applyIfWhenComposable(!isAtLeastAndroid13) {
                            shaderBackgroundFallback(
                                AnimatedGradient.OilFlow,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .background(if (lightTheme) Color.White.copy(0.4f) else Color.Transparent)
                } else if ((animatedGradient == AnimatedGradient.Random && tempGradient == gradients[10]) || animatedGradient == AnimatedGradient.IceReflection) {
                    containerModifier = containerModifier
                        .onSizeChanged {
                            sizeShader = Size(it.width.toFloat(), it.height.toFloat())
                        }
                        .applyIfWhenComposable(isAtLeastAndroid13) {
                            shaderBackground(
                                IceReflection,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .applyIfWhenComposable(!isAtLeastAndroid13) {
                            shaderBackgroundFallback(
                                AnimatedGradient.IceReflection,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .background(if (!lightTheme) Color.Black.copy(0.3f) else Color.Transparent)
                        .background(if (lightTheme) Color.White.copy(0.4f) else Color.Transparent)
                } else if ((animatedGradient == AnimatedGradient.Random && tempGradient == gradients[11]) || animatedGradient == AnimatedGradient.Stage) {
                    containerModifier = containerModifier
                        .onSizeChanged {
                            sizeShader = Size(it.width.toFloat(), it.height.toFloat())
                        }
                        .applyIfWhenComposable(isAtLeastAndroid13) {
                            shaderBackground(
                                Stage,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .applyIfWhenComposable(!isAtLeastAndroid13) {
                            shaderBackgroundFallback(
                                AnimatedGradient.Stage,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .background(if (!lightTheme) Color.Black.copy(0.3f) else Color.Transparent)
                } else if ((animatedGradient == AnimatedGradient.Random && tempGradient == gradients[12]) || animatedGradient == AnimatedGradient.GoldenMagma) {
                    containerModifier = containerModifier
                        .onSizeChanged {
                            sizeShader = Size(it.width.toFloat(), it.height.toFloat())
                        }
                        .applyIfWhenComposable(isAtLeastAndroid13) {
                            shaderBackground(
                                GoldenMagma,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .applyIfWhenComposable(!isAtLeastAndroid13) {
                            shaderBackgroundFallback(
                                AnimatedGradient.GoldenMagma,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .background(if (!lightTheme) Color.Black.copy(0.2f) else Color.Transparent)
                        .background(if (lightTheme) Color.White.copy(0.3f) else Color.Transparent)
                } else if ((animatedGradient == AnimatedGradient.Random && tempGradient == gradients[13]) || animatedGradient == AnimatedGradient.BlackCherryCosmos) {
                    containerModifier = containerModifier
                        .onSizeChanged {
                            sizeShader = Size(it.width.toFloat(), it.height.toFloat())
                        }
                        .applyIfWhenComposable(isAtLeastAndroid13) {
                            shaderBackground(
                                BlackCherryCosmos,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .applyIfWhenComposable(!isAtLeastAndroid13) {
                            shaderBackgroundFallback(
                                AnimatedGradient.BlackCherryCosmos,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .background(if (lightTheme) Color.White.copy(0.35f) else Color.Transparent)
                } else if ((animatedGradient == AnimatedGradient.Random && tempGradient == gradients[14]) || animatedGradient == AnimatedGradient.SpectralAura) {
                    containerModifier = containerModifier
                        .onSizeChanged {
                            sizeShader = Size(it.width.toFloat(), it.height.toFloat())
                        }
                        .applyIfWhenComposable(isAtLeastAndroid13) {
                            shaderBackground(
                                SpectralAurora(),
                                speed = animatedTargetShaderValue
                            )
                        }
                        .applyIfWhenComposable(!isAtLeastAndroid13) {
                            shaderBackgroundFallback(
                                AnimatedGradient.SpectralAura,
                                speed = animatedTargetShaderValue
                            )
                        }
                } else if ((animatedGradient == AnimatedGradient.Random && tempGradient == gradients[15]) || animatedGradient == AnimatedGradient.PrismGlass) {
                    containerModifier = containerModifier
                        .onSizeChanged {
                            sizeShader = Size(it.width.toFloat(), it.height.toFloat())
                        }
                        .applyIfWhenComposable(isAtLeastAndroid13) {
                            shaderBackground(
                                PrismGlass(),
                                speed = animatedTargetShaderValue
                            )
                        }
                        .applyIfWhenComposable(!isAtLeastAndroid13) {
                            shaderBackgroundFallback(
                                AnimatedGradient.PrismGlass,
                                speed = animatedTargetShaderValue
                            )
                        }
                } else if ((animatedGradient == AnimatedGradient.Random && tempGradient == gradients[16]) || animatedGradient == AnimatedGradient.Heat) {
                    containerModifier = containerModifier
                        .onSizeChanged {
                            sizeShader = Size(it.width.toFloat(), it.height.toFloat())
                        }
                        .applyIfWhenComposable(isAtLeastAndroid13) {
                            shaderBackground(
                                Heat(),
                                speed = animatedTargetShaderValue
                            )
                        }
                        .applyIfWhenComposable(!isAtLeastAndroid13) {
                            shaderBackgroundFallback(
                                AnimatedGradient.Heat,
                                speed = animatedTargetShaderValue
                            )
                        }
                } else if ((animatedGradient == AnimatedGradient.Random && tempGradient == gradients[17]) || animatedGradient == AnimatedGradient.Stripy) {
                    containerModifier = containerModifier
                        .onSizeChanged {
                            sizeShader = Size(it.width.toFloat(), it.height.toFloat())
                        }
                        .applyIfWhenComposable(isAtLeastAndroid13) {
                            shaderBackground(
                                Stripy(),
                                speed = animatedTargetShaderValue
                            )
                        }
                        .applyIfWhenComposable(!isAtLeastAndroid13) {
                            shaderBackgroundFallback(
                                AnimatedGradient.Stripy,
                                speed = animatedTargetShaderValue
                            )
                        }
                } else if ((animatedGradient == AnimatedGradient.Random && tempGradient == gradients[18]) || animatedGradient == AnimatedGradient.BubbleRings) {
                    containerModifier = containerModifier
                        .onSizeChanged {
                            sizeShader = Size(it.width.toFloat(), it.height.toFloat())
                        }
                        .applyIfWhenComposable(isAtLeastAndroid13) {
                            shaderBackground(
                                BubbleRings,
                                speed = animatedTargetShaderValue
                            )
                        }
                        .applyIfWhenComposable(!isAtLeastAndroid13) {
                            shaderBackgroundFallback(
                                AnimatedGradient.BubbleRings,
                                speed = animatedTargetShaderValue
                            )
                        }
                }
            }

            else -> {
                containerModifier = containerModifier
                    .background(
                        Brush.verticalGradient(
                            0.5f to if (playerBackgroundColors == PlayerBackgroundColors.CoverColorGradient) dynamicColorPalette.background1 else colorPalette().background1,
                            1.0f to if (blackgradient) Color.Black
                            else if ((playerBackgroundColors == PlayerBackgroundColors.CoverColorGradient) && transparentBackgroundActionBarPlayer) dynamicColorPalette.background2
                            else colorPalette().background2,
                            //0.0f to colorPalette().background0,
                            //1.0f to colorPalette().background2,
                            startY = 0.0f,
                            endY = 1500.0f
                        )
                    )

            }
        }

    }

    val isLandscape = isLandscape

    val riTuneClient = binder.riTuneCastClient

    LaunchedEffect(mediaItem) {

        // Ensure that the song is in database
        withContext(Dispatchers.IO) {
            Database.insert(mediaItem.asSong)

            Database.likedAt(mediaItem.mediaId).distinctUntilChanged().collect { likedAt = it }

            albumInfo = Database.songAlbumInfo(mediaItem.mediaId)
            artistsInfo = Database.songArtistInfo(mediaItem.mediaId)
        }
        updateBrush = true

    }


    val thumbnailRoundness = appearanceSettings.value.thumbnailRoundness

    val controlsContent: @Composable (
        modifier: Modifier
    ) -> Unit = { modifierValue ->
        UnifiedControls(
            titleSharedModifier = titleSharedModifier,
            artistSharedModifier = artistSharedModifier,
            navController = navController,
            onCollapse = onDismiss,
            expandedplayer = expandedplayer,
            titleExpanded = titleExpanded,
            timelineExpanded = timelineExpanded,
            controlsExpanded = controlsExpanded,
            isShowingLyrics = isShowingLyrics,
            media = mediaItem.toUiMedia(durationState.value),
            title = mediaItem.mediaMetadata.title?.toString() ?: "",
            artist = mediaItem.mediaMetadata.artist?.toString(),
            artistIds = artistsInfo,
            albumId = albumId,
            modifier = modifierValue,
            onBlurScaleChange = {
                coroutineScope.launch {
                    val new = appearanceSettingsManager.activeSettings.value.copy(blurStrength = it)
                    appearanceSettingsManager.updatePreset(new)
                }
            },
            isExplicit = mediaItem.isExplicit,
            onPlay = {
                when {
                    GlobalSharedData.upnpCastActive &&
                            binder.upnpCastClient.connectionStatus.value == UpnpConnectionStatus.Connected ->
                        CoroutineScope(Dispatchers.IO).launch {
                            binder.upnpCastClient.sendCommand(UpnpRemoteCommand("play"))
                        }

                    !GlobalSharedData.riTuneCastActive -> binder.hybridPlayer.play()

                    else ->
                        CoroutineScope(Dispatchers.IO).launch {
                            riTuneClient.sendCommand(
                                RiTuneRemoteCommand("play", mediaId = mediaItem.mediaId)
                            )
                        }
                }
            },
            onPause = {
                when {
                    GlobalSharedData.upnpCastActive &&
                            binder.upnpCastClient.connectionStatus.value == UpnpConnectionStatus.Connected ->
                        CoroutineScope(Dispatchers.IO).launch {
                            binder.upnpCastClient.sendCommand(UpnpRemoteCommand("pause"))
                        }

                    !GlobalSharedData.riTuneCastActive ->
                        binder.hybridPlayer.pause()

                    else ->
                        CoroutineScope(Dispatchers.IO).launch {
                            riTuneClient.sendCommand(
                                RiTuneRemoteCommand("pause")
                            )
                        }
                }
            },
            onSeekTo = {
                when {
                    GlobalSharedData.upnpCastActive &&
                            binder.upnpCastClient.connectionStatus.value == UpnpConnectionStatus.Connected ->
                        CoroutineScope(Dispatchers.IO).launch {
                            binder.upnpCastClient.sendCommand(
                                UpnpRemoteCommand("seek", position = it.div(1000))
                            )
                        }

                    !GlobalSharedData.riTuneCastActive -> binder.hybridPlayer.seekTo(it.toLong())

                    else ->
                        CoroutineScope(Dispatchers.IO).launch {
                            riTuneClient.sendCommand(
                                RiTuneRemoteCommand("seek", position = it.div(1000))
                            )
                        }
                }
            },
            onNext = { binder.hybridPlayer.playNext() },
            onPrevious = { binder.hybridPlayer.playPrevious() },
            playerState = playerState,
        )
    }

    var showControls by rememberSaveable { mutableStateOf(true) }
    DelayedControls(delayControls = showControls) {
        showControls = false
    }


    val videoThumbnailContent: @Composable (
        modifier: Modifier,
    ) -> Unit = { innerModifier ->

        Box(
            modifier = innerModifier
                .background(Color.Transparent)
        ) {
            AnimatedVisibility(
                modifier = Modifier
                    .zIndex(1f)
                    .align(Alignment.Center),
                visible = showControls && it.fast4x.riplay.utils.isLandscape,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .background(Color.Gray.copy(alpha = .4f), RoundedCornerShape(atelierShapes().hero))
                        .fillMaxWidth(0.9f)
                        .fillMaxHeight(0.6f)
                        .detectGestures(
                            detectPlayerGestures = true,
                            onTap = {
                                showControls = !showControls
                                //Timber.d("OnlinePlayer inside showControls - $showControls")
                            }
                        )
                ) {
                    controlsContent(Modifier
                        .padding(top = 20.dp)
                        .align(Alignment.Center)
                    )

                    if (showButtonPlayerVideo)
                        Image(
                            painter = painterResource(R.drawable.left_and_right_arrows),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(if (playerBackgroundColors == PlayerBackgroundColors.MidnightOdyssey) dynamicColorPalette.background2 else colorPalette().collapsedPlayerProgressBar),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .clickable {
                                    showSearchEntity = true
                                }
                                .rotate(rotationAngle)
                                .padding(top = 20.dp, start = 20.dp)
                                .size(24.dp)

                        )

                    Image(
                        painter = painterResource(R.drawable.ellipsis_vertical),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(if (playerBackgroundColors == PlayerBackgroundColors.MidnightOdyssey) dynamicColorPalette.background2 else colorPalette().collapsedPlayerProgressBar),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clickable {
                                menuState.display {
                                    PlayerMenu(
                                        navController = navController,
                                        onDismiss = menuState::hide,
                                        mediaItem = mediaItem,
                                        binder = binder,
                                        onClosePlayer = {
                                            onDismiss()
                                        },
                                        onInfo = {
                                            navController.navigate("${NavRoutes.videoOrSongInfo.name}/${mediaItem.mediaId}")
                                        },
                                        disableScrollingText = disableScrollingText
                                    )
                                }
                            }
                            .rotate(rotationAngle)
                            .padding(top = 20.dp, end = 20.dp)
                            .size(24.dp)

                    )
                }
            }

            AnimatedVisibility(
                modifier = Modifier
                    .zIndex(1f)
                    .align(Alignment.Center),
                visible = !showControls && it.fast4x.riplay.utils.isLandscape,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .detectGestures(
                            detectPlayerGestures = true,
                            onSwipeToLeft = {
                                binder.hybridPlayer?.playNext()
                            },
                            onSwipeToRight = {
                                binder.hybridPlayer?.playPrevious()
                            },
                            onTap = {
                                showControls = !showControls
                                Timber.d("OnlinePlayer inside showControls - $showControls")
                            }
                        )
                ) {}
            }

            if (sharedTransitionScope?.isTransitionActive == false && (appSettings.value.videoContentMode.normal || appSettings.value.forceUserVideoPlayback)) videoPlayerView()
        }

    }

    val textoutline = appearanceSettings.value.textoutline


    var songPlaylist by rememberSaveable {
        mutableIntStateOf(0)
    }
    LaunchedEffect(Unit, mediaItem.mediaId) {
        withContext(Dispatchers.IO) {
            songPlaylist = Database.songUsedInPlaylists(mediaItem.mediaId)
        }
    }

    val playlistindicator = appearanceSettings.value.playlistIndicator
    val carousel = appearanceSettings.value.carousel
    val carouselSize = appearanceSettings.value.carouselSize

    val showButtonPlayerDiscover = appearanceSettings.value.showButtonPlayerDiscover
    val hazeState = remember { HazeState() }

    val equalizer = LocalPlayerServiceBinder.current?.equalizer

    val density = LocalDensity.current
    val bottomInset = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val contentPadding = PaddingValues(bottom = bottomInset)
    val collapseDistance = with(density) { screenHeight.toPx() }
    val isNetworkConnected = rememberIsNetworkConnected()

    val currentDiscoveryReason = binder.currentDiscoveryReason.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {
        val actionsBarContent: @Composable () -> Unit = {
            if ((!showButtonPlayerAddToPlaylist &&
                        !showButtonPlayerLoop &&
                        !showButtonPlayerShuffle &&
                        !showButtonPlayerLyrics &&
                        !showButtonPlayerSleepTimer &&
                        !showButtonPlayerSystemEqualizer &&
                        //!showButtonPlayerArrow &&
                        !showButtonPlayerMenu &&
                        !showButtonPlayerStartRadio &&
                        !expandedplayertoggle &&
                        !showButtonPlayerDiscover &&
                        !showButtonPlayerVideo) ||
                (!showlyricsthumbnail && isShowingLyrics && !actionExpanded)
            ) {
                Row {}
            } else

                Row(
                    modifier = Modifier
                        .align(if (isLandscape) Alignment.BottomEnd else Alignment.BottomCenter)
                        //.requiredHeight(if (showNextSongsInPlayer && (showlyricsthumbnail || (!isShowingLyrics || miniQueueExpanded))) 100.dp else 60.dp)
                        .height(Dimensions.navigationBarHeight + bottomInset + 20.dp)
                        .padding(contentPadding)
                        .fillMaxWidth(if (isLandscape) 0.8f else 1f)
                        .applyIfWhenComposable(tapqueue) { clickable { showQueue = true } }
                        .background(
                            colorPalette().background2.copy(
                                alpha = if ((transparentBackgroundActionBarPlayer) || ((playerBackgroundColors == PlayerBackgroundColors.CoverColorGradient) || (playerBackgroundColors == PlayerBackgroundColors.ThemeColorGradient)) && blackgradient) 0.0f else 0.7f // 0.0 > 0.1
                            )
                        )
                        .pointerInput(Unit) {
                            if (swipeUpQueue)
                                detectVerticalDragGestures(
                                    onVerticalDrag = { _, dragAmount ->
                                        if (dragAmount < 0) showQueue = true
                                    }
                                )
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // MINI QUEUE / NEXT SONGS SECTION
                        if (showNextSongsInPlayer && (showlyricsthumbnail || !isShowingLyrics || miniQueueExpanded)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .background(colorPalette().background2.copy(alpha = if (transparentBackgroundActionBarPlayer) 0.0f else 0.3f))
                                    .padding(horizontal = 12.dp)
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                val nextMediaItemIndex = binder.hybridPlayer?.nextMediaItemIndex
                                val pagerStateQueue = rememberPagerState(pageCount = { mediaItems?.size ?: 0 })
                                val scope = rememberCoroutineScope()
                                val fling = PagerDefaults.flingBehavior(state = pagerStateQueue, snapPositionalThreshold = 0.15f, pagerSnapDistance = PagerSnapDistance.atMost(showsongs.number))
                                pagerStateQueue.LaunchedEffectScrollToPage((binder.hybridPlayer?.currentMediaItemIndex ?: 0) + 1)

                                // Freccia sinistra/destra
                                Icon(
                                    painter = painterResource(id = if (pagerStateQueue.currentPage > (binder.hybridPlayer?.currentMediaItemIndex ?: 0)) R.drawable.chevron_forward else if (pagerStateQueue.currentPage == (binder.hybridPlayer?.currentMediaItemIndex)) R.drawable.play else R.drawable.chevron_back),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(25.dp)
                                        .clip(CircleShape)
                                        .clickable(
                                            indication = ripple(bounded = false),
                                            interactionSource = remember { MutableInteractionSource() }) {
                                            scope.launch {
                                                if (!appRunningInBackground) pagerStateQueue.animateScrollToPage(
                                                    (binder.hybridPlayer?.currentMediaItemIndex
                                                        ?: 0) + 1
                                                )
                                                else pagerStateQueue.scrollToPage(
                                                    (binder.hybridPlayer?.currentMediaItemIndex
                                                        ?: 0) + 1
                                                )
                                            }
                                        },
                                    tint = colorPalette().accent
                                )

                                val threePagesPerViewport = object : PageSize {
                                    override fun Density.calculateMainAxisPageSize(availableSpace: Int, pageSpacing: Int): Int {
                                        return if (showsongs == SongsNumber.`1`) availableSpace else ((availableSpace - 2 * pageSpacing) / (showsongs.number))
                                    }
                                }

                                HorizontalPager(state = pagerStateQueue, pageSize = threePagesPerViewport, pageSpacing = 10.dp, flingBehavior = fling, modifier = Modifier.weight(1f)) { index ->
                                    if (index !in 0 until (binder.hybridPlayer?.mediaItemCount ?: 0)) return@HorizontalPager

                                    Row(
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.combinedClickable(
                                            onClick = { binder.hybridPlayer?.playAtIndex(index) },
                                            onLongClick = {
                                                if (index in (mediaItems?.indices ?: IntRange(0,0))) {
                                                    binder.hybridPlayer?.getMediaItemAt(index)?.let {
                                                        binder.hybridPlayer?.addNext(it, queue = selectedQueue ?: defaultQueue())
                                                    }

                                                    scope.launch {
                                                        binder.hybridPlayer?.currentMediaItemIndex?.let {
                                                            if (!appRunningInBackground) pagerStateQueue.animateScrollToPage(
                                                                it + 1
                                                            )
                                                            else pagerStateQueue.scrollToPage(it + 1)
                                                        }
                                                    }
                                                    SmartMessage(context.resources.getString(R.string.addednext), type = PopupType.Info, context = context)
                                                }
                                            }
                                        )
                                    ) {
                                        if (showalbumcover) {
                                            AsyncImage(
                                                model = ImageRequest.Builder(LocalContext.current)
                                                    .data(binder.hybridPlayer?.getMediaItemAt(index)
                                                        ?.mediaMetadata?.artworkUri.toString().toThumbnail(1200)
                                                    ).size(1200, 1200).transformations(LandscapeToSquareTransformation(1200)).build(),
                                                contentDescription = null, contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .padding(end = 5.dp)
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .size(35.dp)
                                            )
                                        }

                                        Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
                                            // USO DEL NUOVO OUTLINETEXT
                                            OutlineText(
                                                text = cleanPrefix(binder.hybridPlayer?.getMediaItemAt(index)?.mediaMetadata?.title?.toString() ?: ""),
                                                style = TextStyle(color = colorPalette().text, fontSize = AtelierType.label.fontSize),
                                                disableScrollingText = disableScrollingText,
                                                textoutline = textoutline,
                                                colorPaletteMode = colorPaletteMode
                                            )
                                            OutlineText(
                                                text = binder.hybridPlayer?.getMediaItemAt(index)?.mediaMetadata?.artist?.toString() ?: "",
                                                style = TextStyle(color = colorPalette().text, fontSize = AtelierType.label.fontSize),
                                                disableScrollingText = disableScrollingText,
                                                textoutline = textoutline,
                                                colorPaletteMode = colorPaletteMode
                                            )
                                        }
                                    }
                                }

                                if (showsongs == SongsNumber.`1`) {
                                    IconButton(
                                        icon = R.drawable.trash,
                                        color = Color.White,
                                        enabled = true,
                                        onClick = {
                                            nextMediaItemIndex?.let {binder.hybridPlayer?.removeMediaItem(it) }
                                        },
                                        modifier = Modifier
                                            .weight(0.07f)
                                            .size(40.dp)
                                            .padding(vertical = 7.5.dp))
                                }
                            }
                        }

                        // AZIONI PRINCIPALI ROW
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = if (actionspacedevenly) Arrangement.SpaceEvenly else Arrangement.SpaceBetween,
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 5.dp)
                                .fillMaxWidth()
                        ) {
                            MusicVaultButton(mediaItem.asSong, size = 28.dp)

                            if (appSettings.value.enableVoiceInput) IconButton(
                                icon = R.drawable.mic,
                                // Accent while a recognition session runs AND
                                // while the hands-free guard keeps the raw
                                // capture open waiting for a voice: the button
                                // then matches the "microphone in use" the
                                // system privacy indicator shows, instead of
                                // looking switched off while the mic is held.
                                color = if (voiceCommandController.isListening ||
                                    voiceCommandController.isMicMonitoring
                                ) colorPalette().accent else colorPalette().text,
                                enabled = true,
                                onClick = { voiceCommandController.startListening() },
                                onLongClick = { showVoiceCommandHelp = true },
                                modifier = Modifier.size(24.dp)
                            )

                            if (showButtonPlayerVideo) IconButton(
                                icon = R.drawable.left_and_right_arrows,
                                color = colorPalette().accent, enabled = true,
                                onClick = {
                                    binder.hybridPlayer.pause()
                                    showSearchEntity = true
                                          }, modifier = Modifier.size(28.dp))

                            if (showButtonPlayerDiscover) IconButton(
                                icon = R.drawable.star_brilliant, color = if (discoverIsEnabled) colorPalette().text else colorPalette().textDisabled,
                                onClick = {
                                    coroutineScope.launch {
                                        val new =
                                            appSettingsManager.activeSettings.value.copy(discoverIsEnabled = !discoverIsEnabled)
                                        appSettingsManager.updateSettings(new)
                                    }
                                },
                                onLongClick = { SmartMessage(context.resources.getString(R.string.discoverinfo), context = context) },
                                modifier = Modifier.size(28.dp)
                            )

                            if (showButtonPlayerAddToPlaylist) IconButton(
                                icon = R.drawable.add_in_playlist,
                                color = if (songPlaylist > 0 && playlistindicator) if (colorPaletteName == ColorPaletteName.PureBlack) Color.Black else colorPalette().text else colorPalette().accent,
                                onClick = {
                                    menuState.display {
                                        AddToPlaylistPlayerMenu(navController = navController,
                                            onDismiss = {
                                                menuState.hide()
                                                coroutineScope.launch(Dispatchers.IO) { songPlaylist = Database.songUsedInPlaylists(mediaItem.mediaId) } },
                                            mediaItem = mediaItem, binder = binder, onClosePlayer = { onDismiss() })
                                    }
                                },
                                modifier = Modifier
                                    .size(28.dp)
                                    .applyIfWhenComposable(songPlaylist > 0 && playlistindicator) {
                                        background(
                                            color.accent,
                                            CircleShape
                                        )
                                    }
                                    .applyIfWhenComposable(songPlaylist > 0 && playlistindicator) {
                                        padding(
                                            all = 5.dp
                                        )
                                    }
                            )

                            if (showButtonPlayerLoop) IconButton(icon = getIconQueueLoopState(queueLoopType), color = colorPalette().accent,
                                onClick = {
                                    coroutineScope.launch {
                                        val new = appSettingsManager.activeSettings.value.copy(
                                            queueLoopType = setQueueLoopState(queueLoopType)
                                        )
                                        appSettingsManager.updateSettings(new)
                                    }
                                },
                                modifier = Modifier.size(24.dp))

                            if (showButtonPlayerShuffle) IconButton(icon = R.drawable.shuffle, color = colorPalette().accent, enabled = true, onClick = { binder.hybridPlayer?.shuffleQueue() }, modifier = Modifier.size(24.dp))

                            if (showButtonPlayerLyrics) IconButton(
                                icon = R.drawable.song_lyrics, color = if (isShowingLyrics) colorPalette().accent else Color.Gray, enabled = true,
                                onClick = { if (isShowingVisualizer) isShowingVisualizer = !isShowingVisualizer; isShowingLyrics = !isShowingLyrics }, modifier = Modifier.size(28.dp)
                            )

                            if (!isLandscape || ((playerType == PlayerType.Essential) && !showthumbnail)) if (expandedplayertoggle && !showlyricsthumbnail) IconButton(icon = R.drawable.minmax, color = if (expandedplayer) colorPalette().accent else Color.Gray,
                                enabled = true,
                                onClick = {
                                    coroutineScope.launch {
                                        val new =
                                            appearanceSettingsManager.activeSettings.value.copy(expandedPlayer = !expandedplayer)
                                        appearanceSettingsManager.updatePreset(new)
                                    }
                                },
                                modifier = Modifier.size(24.dp))

                            if (visualizerEnabled) IconButton(icon = R.drawable.sound_effect, color = if (isShowingVisualizer) colorPalette().text else colorPalette().textDisabled, enabled = true, onClick = { if (isShowingLyrics) isShowingLyrics = !isShowingLyrics; isShowingVisualizer = !isShowingVisualizer }, modifier = Modifier.size(28.dp))

                            if (showButtonPlayerSleepTimer) {
                                if (sleepTimerMillisLeft == null) {
                                    IconButton(icon = R.drawable.sleep, color = Color.Gray, enabled = true, onClick = { isShowingSleepTimerDialog = true }, modifier = Modifier.size(24.dp))
                                } else {
                                    BasicText(text = formatAsDuration(sleepTimerMillisLeft ?: 0), style = AtelierType.hero.copy(color = colorPalette().text), modifier = Modifier.clickable { isShowingSleepTimerDialog = true })
                                }
                            }

                            if (showButtonPlayerSystemEqualizer) IconButton(icon = R.drawable.equalizer, color = colorPalette().accent, enabled = true, onClick = { equalizer?.let { menuState.display { SheetBody { InternalEqualizerScreen(it) } } } }, modifier = Modifier.size(24.dp))

                            if (showButtonPlayerStartRadio) IconButton(icon = R.drawable.radio, color = colorPalette().accent, enabled = true, onClick = { binder.stopRadio(); binder.hybridPlayer?.seamlessPlay(mediaItem); binder.setupRadio(NavigationEndpoint.Endpoint.Watch(videoId = mediaItem.mediaId)) }, modifier = Modifier.size(28.dp))

                            IconButton(icon = R.drawable.list, color = colorPalette().accent, enabled = true, onClick = { showQueue = true }, modifier = Modifier.size(28.dp))

                            // UNIFICAZIONE DEL MENU: Sia orizzontale che verticale in un solo blocco logico
                            if (showButtonPlayerMenu || isLandscape) {
                                IconButton(
                                    icon = if (isLandscape) R.drawable.ellipsis_horizontal else R.drawable.ellipsis_vertical,
                                    color = colorPalette().accent,
                                    onClick = {
                                        menuState.display {
                                            PlayerMenu(navController = navController, onDismiss = menuState::hide, mediaItem = mediaItem, binder = binder, onClosePlayer = { onDismiss() }, onInfo = { navController.navigate("${NavRoutes.videoOrSongInfo.name}/${mediaItem.mediaId}") }, disableScrollingText = disableScrollingText)
                                        }
                                    },
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }
        }

        val clickLyricsText = appearanceSettings.value.clickLyricsText
        val extraspace = appearanceSettings.value.extraSpace

        val nextmedia = if ((binder.hybridPlayer?.mediaItemCount ?: 0) > 1
            && (binder.hybridPlayer?.currentMediaItemIndex ?: 0) + 1 < (binder.hybridPlayer?.mediaItemCount ?: 0)
        )
            binder.hybridPlayer?.getMediaItemAt((binder.hybridPlayer?.currentMediaItemIndex ?: 0) + 1) else MediaItem.EMPTY

        var songPlaylist1 by rememberSaveable {
            mutableStateOf(0)
        }
        LaunchedEffect(Unit, nextmedia?.mediaId) {
            withContext(Dispatchers.IO) {
                nextmedia?.mediaId?.let {
                    songPlaylist1 = Database.songUsedInPlaylists(it)
                }

            }
        }

        var songLiked by rememberSaveable {
            mutableStateOf(0)
        }

        LaunchedEffect(Unit, nextmedia?.mediaId) {
            withContext(Dispatchers.IO) {
                nextmedia?.mediaId?.let {
                    songLiked = Database.songliked(it)
                }

            }
        }

        val thumbnailType = appearanceSettings.value.thumbnailType
        val statsfornerds = appearanceSettings.value.statsfornerds
        val topPadding = appearanceSettings.value.topPadding

        val swipeAnimationNoThumbnail = appearanceSettings.value.swipeAnimationNoThumbnail

//        val collapseOffset = remember { Animatable(0f) }
//        val collapseThresholdPx = with(LocalDensity.current) { 140.dp.toPx() }
//        val dragProgress = (collapseOffset.value / collapseThresholdPx).coerceIn(0f, 1f)

        if ( isLandscape ) {

            // START LANDSCAPE SECTION

            // ThumbnailContent lo nascondiamo se è una canzone ma solo se l'utente non ha cliccato esplicitamente in un video
            videoThumbnailContent(
                if (mediaItem.isVideo &&
                     (appSettings.value.forceUserVideoPlayback
                    || appSettings.value.videoContentMode.normal)
                ){
                    Modifier
                        //.fillMaxWidth() // Serve a stirare in orizzontale il video, ma taglia leggermente in altezza
                        .fillMaxSize() // Come fillMaxWidth ma ci assicuriamo di occupare tutto lo spazio del parent
                        .aspectRatio(16f / 9f)
                } else
                    Modifier.hide()
            )

            // Visualizziamo la cover se è una canzone e l'utente non ha cliccato specificatamente su un video
            if (!mediaItem.isVideo
                || (!appSettings.value.forceUserVideoPlayback && appSettings.value.videoContentMode.audioOnly)
            ) {

                val collapseState = remember(collapseDistance) {
                    AnchoredDraggableState(
                        initialValue = CollapseValue.Open,
                        anchors = DraggableAnchors {
                            CollapseValue.Open at 0f
                            CollapseValue.Dismissed at collapseDistance
                        },
                        positionalThreshold = { _ -> with(density) { 140.dp.toPx() } },
                        velocityThreshold = { with(density) { 125.dp.toPx() } },
                        snapAnimationSpec = spring(
                            dampingRatio = 0.9f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        decayAnimationSpec = exponentialDecay(),
                    )
                }

                LaunchedEffect(collapseState) {
                    snapshotFlow { collapseState.settledValue }
                        .collect { target ->
                            if (target == CollapseValue.Dismissed && !isExiting) {
                                isExiting = true
                                onDismiss()   // bounds catturati al punto di rilascio
                            }
                        }
                }

                Box(
                    modifier = Modifier
                        // Modalità nuova con anchorable
                        .offset { IntOffset(0, collapseState.offset.roundToInt()) }
                        .anchoredDraggable(
                            state = collapseState,
                            orientation = Orientation.Vertical,
                            enabled = !isExiting && sharedTransitionScope?.isTransitionActive == false,
                        )
                        .graphicsLayer {
                            val progress =
                                (collapseState.offset / collapseDistance).coerceIn(0f, 1f)
                            val s = 1f - 0.04f * progress
                            scaleX = s; scaleY = s
                            shape = RoundedCornerShape(24.dp * progress)
                            clip = true
                        }
                        .applyIfWhenComposable(queueType == QueueType.Modern) {
                            hazeEffect(
                                state = hazeState,
                                style = HazeDefaults.style(
                                    backgroundColor = Color.Transparent,
                                    tint = HazeTint(
                                        if (lightTheme) Color.White.copy(0.5f) else Color.Black.copy(
                                            0.5f
                                        )
                                    ),
                                    blurRadius = 8.dp
                                )
                            )
                        }
                ) {


                            if ((playerBackgroundColors == PlayerBackgroundColors.BlurredCoverColor && playerType == PlayerType.Modern && (!showthumbnail || albumCoverRotation)) || (animatedGradient == AnimatedGradient.Random && tempGradient == gradients[14])) {
                                val fling = PagerDefaults.flingBehavior(
                                    state = pagerStateFS,
                                    snapPositionalThreshold = 0.20f
                                )
                                binder.hybridPlayer.currentMediaItemIndex?.let {
                                    pagerStateFS.LaunchedEffectScrollToPage(it)
                                }


                                if (!showQueue) {
                                    pagerStateFS.LaunchedEffectPlayAtIndexOnUserSwipe(
                                        player = binder.hybridPlayer ?: return@Box
                                    )

                                }

                                HorizontalPager(
                                    state = pagerStateFS,
                                    beyondViewportPageCount = 2,
                                    flingBehavior = fling,
                                    snapPosition = SnapPosition.Center,
                                    userScrollEnabled = !((albumCoverRotation || (animatedGradient == AnimatedGradient.Random && tempGradient == gradients[14])) && (isShowingLyrics || showthumbnail)),
                                    modifier = Modifier
                                        .fillMaxSize()
                                ) { index ->
                                    if (!(index < (binder.hybridPlayer.mediaItemCount ?: 0) && index >= 0)) return@HorizontalPager

                                    var currentRotation by rememberSaveable {
                                        mutableFloatStateOf(0f)
                                    }

                                    val rotation = rememberSavableAnimatable(currentRotation)

                                    LaunchedEffect(playerState.isPlaying, pagerStateFS.settledPage) {
                                        if (playerState.isPlaying && index == pagerStateFS.settledPage) {
                                            rotation.animateTo(
                                                targetValue = currentRotation + 360f,
                                                animationSpec = infiniteRepeatable(
                                                    animation = tween(30000, easing = LinearEasing),
                                                    repeatMode = RepeatMode.Restart
                                                )
                                            ) {
                                                currentRotation = value
                                            }
                                        } else {
                                            if (currentRotation > 0f && index == pagerStateFS.settledPage) {
                                                rotation.animateTo(
                                                    targetValue = currentRotation + 10,
                                                    animationSpec = tween(
                                                        1250,
                                                        easing = LinearOutSlowInEasing
                                                    )
                                                ) {
                                                    currentRotation = value
                                                }
                                            }
                                        }
                                    }

                                    val blurRadius = if ((isShowingLyrics && !isShowingVisualizer) || !noblur)
                                        blurStrength.toInt() else 0

                                    val request = remember(index, binder.hybridPlayer.getMediaItemAt(index)?.mediaId, showthumbnail, blurRadius) {
                                        ImageRequest.Builder(context)
                                            .data(
                                                binder.hybridPlayer.getMediaItemAt(index)?.mediaMetadata?.artworkUri.toString()
                                                    .toThumbnail(1200)
                                            )
                                            .size(1200, 1200)
                                            .transformations(
                                                listOf(
                                                    LandscapeToSquareTransformation(1200),
                                                    if (showthumbnail) {
                                                        BlurTransformation(scale = 0.5f, radius = blurStrength.toInt())
                                                    } else {
                                                        BlurTransformation(scale = 0.5f, radius = blurRadius)
                                                    }
                                                )
                                            )
                                            .build()
                                    }

                                    AsyncImage(
                                        model = request,
                                        contentDescription = "",
                                        contentScale = if ((albumCoverRotation || (animatedGradient == AnimatedGradient.Random && tempGradient == gradients[14])) && (isShowingLyrics || showthumbnail || albumCoverRotation)) ContentScale.Fit else ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .zIndex(if (index == pagerStateFS.currentPage) 1f else 0.9f)
                                            .applyIfWhenComposable(albumCoverRotation || (animatedGradient == AnimatedGradient.Random && tempGradient == gradients[14])) {
                                                graphicsLayer {
                                                    scaleX =
                                                        if (isShowingLyrics || showthumbnail || albumCoverRotation) (screenWidth / screenHeight) + 0.5f else 1f
                                                    scaleY =
                                                        if (isShowingLyrics || showthumbnail || albumCoverRotation) (screenWidth / screenHeight) + 0.5f else 1f
                                                    rotationZ =
                                                        if ((index == pagerStateFS.settledPage) && (isShowingLyrics || showthumbnail || albumCoverRotation)) rotation.value else 0f
                                                }
                                            }
                                            .combinedClickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = {
                                                    if (thumbnailTapEnabled && !showthumbnail) {
                                                        if (isShowingVisualizer) isShowingVisualizer =
                                                            false
                                                        isShowingLyrics = !isShowingLyrics
                                                    }
                                                },
//                                        onDoubleClick = {
//                                            if (!showlyricsthumbnail && !showvisthumbnail)
//                                                showthumbnail = !showthumbnail
//                                        },
                                                onLongClick = {
                                                    if (showthumbnail || (isShowingLyrics && !isShowingVisualizer) || !noblur)
                                                        showBlurPlayerDialog = true
                                                }
                                            )
                                    )
                                }

                                Column(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0.0f to Color.Transparent,
                                                1.0f to if (bottomgradient) if (lightTheme) Color.White.copy(
                                                    if (isLandscape) 0.8f else 0.75f
                                                ) else Color.Black.copy(if (isLandscape) 0.8f else 0.75f) else Color.Transparent,
                                                startY = if (isLandscape) 600f else if (expandedplayer) 1300f else 950f,
                                                endY = POSITIVE_INFINITY
                                            )
                                        )
                                        .background(
                                            if (bottomgradient) if (isLandscape) if (lightTheme) Color.White.copy(
                                                0.25f
                                            ) else Color.Black.copy(0.25f) else Color.Transparent else Color.Transparent
                                        )
                                ) {}
                            }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = containerModifier
                            .padding(top = if (playerType == PlayerType.Essential) 40.dp else 20.dp)
                            .padding(top = if (extraspace) 10.dp else 0.dp)
                            .fillMaxSize()
                            .drawBehind {
                                if (backgroundProgress == BackgroundProgress.Both || backgroundProgress == BackgroundProgress.Player) {
                                    drawRect(
                                        color = color.favoritesOverlay,
                                        topLeft = Offset.Zero,
                                        size = Size(
                                            width = positionAndDurationState.value.first.toFloat() /
                                                    positionAndDurationState.value.second.absoluteValue * size.width,
                                            height = size.maxDimension
                                        )
                                    )
                                }
                            }
                    ) {
                        Column(
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxHeight(.7f)
                                .fillMaxWidth(.4f)
                                .animateContentSize()
                        ) {



                            if (isShowingVisualizer && !showvisthumbnail && playerType == PlayerType.Essential) {
                                Box(
                                    modifier = Modifier
                                        .then(
                                            artworkShared(artworkKey)
                                        )
                                        .fillMaxWidth(0.5f)
                                        .pointerInput(Unit) {
                                            detectHorizontalDragGestures(
                                                onHorizontalDrag = { change, dragAmount ->
                                                    deltaX = dragAmount
                                                },
                                                onDragStart = {
                                                },
                                                onDragEnd = {
                                                    if (!disablePlayerHorizontalSwipe) {
                                                        if (deltaX > 5) {
                                                            binder.hybridPlayer?.playPrevious()
                                                            Timber.d("OnlinePlayer Swipe to LEFT 2 deltaX $deltaX")
                                                        } else if (deltaX < -5) {
                                                            binder.hybridPlayer?.playNext()
                                                            Timber.d("OnlinePlayer Swipe to RIGHT 2 deltaX $deltaX")
                                                        }

                                                    }

                                                }

                                            )
                                        }
                                ) {
                                    NextVisualizer(
                                        isDisplayed = isShowingVisualizer
                                    )
                                }
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .navigationBarsPadding()
                            ) {
                                if (!showlyricsthumbnail) {
                                    Lyrics(
                                        mediaId = mediaItem.mediaId,
                                        isDisplayed = isShowingLyrics,
                                        onDismiss = {
                                            isShowingLyrics = false
                                        },
                                        ensureSongInserted = {
                                            coroutineScope.launch(Dispatchers.IO) {
                                                Database.insert(mediaItem)
                                            }
                                        },
                                        size = 1000.dp,
                                        mediaMetadataProvider = mediaItem::mediaMetadata,
                                        durationProvider = { durationState.value },
                                        isLandscape = isLandscape,
                                        clickLyricsText = clickLyricsText,
                                        modifier = Modifier
                                            .pointerInput(Unit) {
                                                detectHorizontalDragGestures(
                                                    onHorizontalDrag = { change, dragAmount ->
                                                        deltaX = dragAmount
                                                    },
                                                    onDragStart = {
                                                    },
                                                    onDragEnd = {
                                                        if (!disablePlayerHorizontalSwipe) {
                                                            if (deltaX > 5) {
                                                                binder.hybridPlayer.playPrevious()
                                                                Timber.d("OnlinePlayer Swipe to LEFT 3 deltaX $deltaX")
                                                            } else if (deltaX < -5) {
                                                                binder.hybridPlayer.playNext()
                                                                Timber.d("OnlinePlayer Swipe to RIGHT 3 deltaX $deltaX")
                                                            }

                                                        }

                                                    }

                                                )
                                            }
                                    )
                                }
                            }

                            if (playerType == PlayerType.Modern) {
                                BoxWithConstraints(
                                    contentAlignment = Alignment.Center,
                                ) {

                                    if (showthumbnail) {
                                        if (!isShowingVisualizer) {
                                            val fling = PagerDefaults.flingBehavior(
                                                state = pagerState,
                                                snapPositionalThreshold = 0.25f
                                            )
                                            val pageSpacing =
                                                thumbnailSpacingL.toInt() * 0.01 * (screenWidth) - (2.5 * playerThumbnailSizeL.padding.dp)

                                            LaunchedEffect(
                                                pagerState,
                                                binder.hybridPlayer?.currentMediaItemIndex
                                            ) {
                                                binder.hybridPlayer?.currentMediaItemIndex?.let {
                                                    if (appRunningInBackground || isShowingLyrics) {
                                                        pagerState.scrollToPage(it)
                                                    } else {
                                                        pagerState.animateScrollToPage(it)
                                                    }
                                                }

                                            }

                                            if (!showQueue) {
                                                //PATH
                                                pagerState.LaunchedEffectPlayAtIndexOnUserSwipe(
                                                    player = binder.hybridPlayer ?: return@BoxWithConstraints
                                                )

                                            }


                                            // LYRICS IN LANDSCAPE
                                            if (isShowingLyrics) {
                                                Lyrics(
                                                    mediaId = mediaItem.mediaId,
                                                    isDisplayed = isShowingLyrics,
                                                    onDismiss = {
                                                        isShowingLyrics = false
                                                    },
                                                    ensureSongInserted = {
                                                        coroutineScope.launch(Dispatchers.IO) {
                                                            Database.insert(mediaItem)
                                                        }
                                                    },
                                                    size = 1000.dp,
                                                    mediaMetadataProvider = mediaItem::mediaMetadata,
                                                    durationProvider = { durationState.value },
                                                    isLandscape = isLandscape,
                                                    clickLyricsText = clickLyricsText,
                                                )
                                            } else
                                            HorizontalPager(
                                                state = pagerState,
                                                pageSize = PageSize.Fixed(thumbnailSizeDp),
                                                pageSpacing = thumbnailSpacingL.toInt() * 0.01 * (screenWidth) - (2.5 * playerThumbnailSizeL.padding.dp),
                                                contentPadding = PaddingValues(
                                                    start = ((maxWidth - maxHeight) / 2).coerceAtLeast(
                                                        0.dp
                                                    ),
                                                    end = ((maxWidth - maxHeight) / 2 + if (pageSpacing < 0.dp) (-(pageSpacing)) else 0.dp).coerceAtLeast(
                                                        0.dp
                                                    )
                                                ),
                                                beyondViewportPageCount = 3,
                                                flingBehavior = fling,
                                                userScrollEnabled = !disablePlayerHorizontalSwipe,
                                                modifier = Modifier
                                                    .padding(
                                                        all = (if (thumbnailType == ThumbnailType.Modern) -(10.dp) else 0.dp).coerceAtLeast(
                                                            0.dp
                                                        )
                                                    )
                                                    .applyIfWhenComposable(fadingedge) { horizontalFadingEdge() }
                                            ) { index ->
                                                if (!(index < (binder.hybridPlayer.mediaItemCount ?: 0) && index >= 0)) return@HorizontalPager

                                                val request = remember(index, binder.hybridPlayer.getMediaItemAt(index)?.mediaId) {
                                                    ImageRequest.Builder(context)
                                                        .data(
                                                            binder.hybridPlayer.getMediaItemAt(index)?.mediaMetadata?.artworkUri.toString()
                                                                .toThumbnail(1200)
                                                        )
                                                        .size(1200, 1200)
                                                        .transformations(LandscapeToSquareTransformation(1200))
                                                        .build()
                                                }

                                                val coverPainter = rememberAsyncImagePainter(model = request)

                                                val coverModifier = Modifier
                                                    .fillMaxSize()
                                                    .aspectRatio(1f)
                                                    .padding(all = playerThumbnailSizeL.padding.dp)
                                                    .applyIfWhenComposable(thumbnailType == ThumbnailType.Modern) {
                                                        padding(
                                                            all = 14.dp
                                                        )
                                                    }
                                                    .applyIfWhenComposable(
                                                        thumbnailType == ThumbnailType.Modern
                                                                && coverThumbnailAnimation != ThumbnailCoverType.AudioCassette
                                                                && coverThumbnailAnimation != ThumbnailCoverType.AudioCassetteWithCover
                                                                && !isShowingLyrics
                                                    ) {
                                                        doubleShadowDrop(
                                                            if (showCoverThumbnailAnimation && binder.hybridPlayer?.getMediaItemAt(
                                                                    index
                                                                )?.isVideo == false
                                                            ) CircleShape else RoundedCornerShape(atelierShapes().hero),
                                                            4.dp,
                                                            8.dp
                                                        )
                                                    }
                                                    .clip(RoundedCornerShape(atelierShapes().hero))
                                                    .graphicsLayer {
                                                        val pageOffSet =
                                                            ((pagerState.currentPage - index) + pagerState.currentPageOffsetFraction).absoluteValue
                                                        alpha = lerp(
                                                            start = 0.9f,
                                                            stop = 1f,
                                                            fraction = 1f - pageOffSet.coerceIn(
                                                                0f,
                                                                1f
                                                            )
                                                        )
                                                        scaleY = lerp(
                                                            start = 0.85f,
                                                            stop = 1f,
                                                            fraction = 1f - pageOffSet.coerceIn(
                                                                0f,
                                                                5f
                                                            )
                                                        )
                                                        scaleX = lerp(
                                                            start = 0.85f,
                                                            stop = 1f,
                                                            fraction = 1f - pageOffSet.coerceIn(
                                                                0f,
                                                                5f
                                                            )
                                                        )
                                                    }
                                                    .combinedClickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null,
                                                        onClick = {
                                                            Timber.d("UnifiedPlayer thumbnail onClick index $index pagerState.settledPage ${pagerState.settledPage} thumbnailTapEnabled $thumbnailTapEnabled")
                                                            if (index == pagerState.settledPage && thumbnailTapEnabled) {
                                                                if (isShowingVisualizer) isShowingVisualizer =
                                                                    false
                                                                isShowingLyrics = !isShowingLyrics
                                                            }
                                                            if (index != pagerState.settledPage) {
                                                                binder.hybridPlayer?.playAtIndex(
                                                                    index
                                                                )
                                                            }
                                                        },
                                                        onLongClick = {
                                                            if (index == pagerState.settledPage)
                                                                showThumbnailOffsetDialog = true
                                                        }
                                                    )

                                                if (!binder.hybridPlayer.getMediaItemAt(index).isVideo) {
                                                    if (showCoverThumbnailAnimation) {
                                                        when (coverThumbnailAnimation) {
                                                            ThumbnailCoverType.CD, ThumbnailCoverType.Vinyl, ThumbnailCoverType.CDWithCover -> {
                                                                RotateThumbnailCoverAnimationModern(
                                                                    painter = coverPainter,
                                                                    isSongPlaying = playerState.isPlaying,
                                                                    modifier = coverModifier
                                                                        .zIndex(
                                                                            if (index == pagerState.currentPage) 1f
                                                                            else if (index == (pagerState.currentPage + 1) || index == (pagerState.currentPage - 1)) 0.85f
                                                                            else if (index == (pagerState.currentPage + 2) || index == (pagerState.currentPage - 2)) 0.78f
                                                                            else if (index == (pagerState.currentPage + 3) || index == (pagerState.currentPage - 3)) 0.73f
                                                                            else if (index == (pagerState.currentPage + 4) || index == (pagerState.currentPage - 4)) 0.68f
                                                                            else if (index == (pagerState.currentPage + 5) || index == (pagerState.currentPage - 5)) 0.63f
                                                                            else 0.57f
                                                                        ),
                                                                    state = pagerState,
                                                                    pageIndex = index,
                                                                    imageCoverSize = imageCoverSize,
                                                                    type = coverThumbnailAnimation
                                                                )
                                                            }
                                                            ThumbnailCoverType.AudioCassette, ThumbnailCoverType.AudioCassetteWithCover -> {
                                                                AudioCassette(
                                                                    modifier = coverModifier
                                                                        .zIndex(
                                                                            if (index == pagerState.currentPage) 1f
                                                                            else if (index == (pagerState.currentPage + 1) || index == (pagerState.currentPage - 1)) 0.85f
                                                                            else if (index == (pagerState.currentPage + 2) || index == (pagerState.currentPage - 2)) 0.78f
                                                                            else if (index == (pagerState.currentPage + 3) || index == (pagerState.currentPage - 3)) 0.73f
                                                                            else if (index == (pagerState.currentPage + 4) || index == (pagerState.currentPage - 4)) 0.68f
                                                                            else if (index == (pagerState.currentPage + 5) || index == (pagerState.currentPage - 5)) 0.63f
                                                                            else 0.57f
                                                                        ),
                                                                    isPlaying = playerState.isPlaying && (index == pagerState.settledPage),
                                                                    painter = coverPainter,
                                                                    playerState = playerState,
                                                                    withCover = coverThumbnailAnimation == ThumbnailCoverType.AudioCassetteWithCover
                                                                )
                                                            }
                                                            ThumbnailCoverType.Turntable -> {
                                                                Turntable(
                                                                    modifier = coverModifier
                                                                        .zIndex(
                                                                            if (index == pagerState.currentPage) 1f
                                                                            else if (index == (pagerState.currentPage + 1) || index == (pagerState.currentPage - 1)) 0.85f
                                                                            else if (index == (pagerState.currentPage + 2) || index == (pagerState.currentPage - 2)) 0.78f
                                                                            else if (index == (pagerState.currentPage + 3) || index == (pagerState.currentPage - 3)) 0.73f
                                                                            else if (index == (pagerState.currentPage + 4) || index == (pagerState.currentPage - 4)) 0.68f
                                                                            else if (index == (pagerState.currentPage + 5) || index == (pagerState.currentPage - 5)) 0.63f
                                                                            else 0.57f
                                                                        ),
                                                                    isPlaying = playerState.isPlaying && (index == pagerState.settledPage),
                                                                    painter = coverPainter,
                                                                )
                                                            }
                                                        }

                                                    }
                                                    else
                                                        Box(
                                                            modifier = Modifier
                                                                .zIndex(
                                                                    if (index == pagerState.currentPage) 1f
                                                                    else if (index == (pagerState.currentPage + 1) || index == (pagerState.currentPage - 1)) 0.85f
                                                                    else if (index == (pagerState.currentPage + 2) || index == (pagerState.currentPage - 2)) 0.78f
                                                                    else if (index == (pagerState.currentPage + 3) || index == (pagerState.currentPage - 3)) 0.73f
                                                                    else if (index == (pagerState.currentPage + 4) || index == (pagerState.currentPage - 4)) 0.68f
                                                                    else if (index == (pagerState.currentPage + 5) || index == (pagerState.currentPage - 5)) 0.63f
                                                                    else 0.57f
                                                                )
                                                        ) {
                                                            Image(
                                                                painter = coverPainter,
                                                                contentDescription = "",
                                                                contentScale = ContentScale.Fit,
                                                                modifier = coverModifier
                                                            )
                                                            if (isDragged && index == binder.hybridPlayer.currentMediaItemIndex) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .align(Alignment.Center)
                                                                        .matchParentSize()
                                                                ) {
                                                                    NowPlayingSongIndicator(
                                                                        binder.hybridPlayer.getMediaItemAt(
                                                                            binder.hybridPlayer.currentMediaItemIndex ?: return@Box
                                                                        ).mediaId ?: "", binder.hybridPlayer,
                                                                        Dimensions.thumbnails.album
                                                                    )
                                                                }
                                                            }
                                                        }
                                                } else {
                                                    // if isVideo
                                                    Box(
                                                        modifier = Modifier
                                                            .zIndex(
                                                                if (index == pagerState.currentPage) 1f
                                                                else if (index == (pagerState.currentPage + 1) || index == (pagerState.currentPage - 1)) 0.85f
                                                                else if (index == (pagerState.currentPage + 2) || index == (pagerState.currentPage - 2)) 0.78f
                                                                else if (index == (pagerState.currentPage + 3) || index == (pagerState.currentPage - 3)) 0.73f
                                                                else if (index == (pagerState.currentPage + 4) || index == (pagerState.currentPage - 4)) 0.68f
                                                                else if (index == (pagerState.currentPage + 5) || index == (pagerState.currentPage - 5)) 0.63f
                                                                else 0.57f
                                                            )
                                                    ) {
                                                        Image(
                                                            painter = coverPainter,
                                                            contentDescription = "",
                                                            contentScale = ContentScale.Fit,
                                                            modifier = Modifier
                                                                .fillMaxSize(.85f)
                                                                .align(Alignment.Center)
                                                        )
                                                    }
                                                }
                                            }


                                        }
                                    }
                                    if (isShowingVisualizer) {
                                        Box(
                                            modifier = Modifier
                                                .pointerInput(Unit) {
                                                    detectHorizontalDragGestures(
                                                        onHorizontalDrag = { change, dragAmount ->
                                                            deltaX = dragAmount
                                                        },
                                                        onDragStart = {
                                                        },
                                                        onDragEnd = {
                                                            if (!disablePlayerHorizontalSwipe) {
                                                                if (deltaX > 5) {
                                                                    binder.hybridPlayer?.playPrevious()
                                                                    Timber.d("OnlinePlayer Swipe to LEFT 4 deltaX $deltaX")
                                                                } else if (deltaX < -5) {
                                                                    binder.hybridPlayer?.playNext()
                                                                    Timber.d("OnlinePlayer Swipe to RIGHT 4 deltaX $deltaX")
                                                                }

                                                            }

                                                        }

                                                    )
                                                }
                                        ) {
                                            NextVisualizer(
                                                isDisplayed = isShowingVisualizer
                                            )
                                        }
                                    }
                                }
                            } else {
                                val shadowShape = if (showCoverThumbnailAnimation && !mediaItem.isVideo)
                                    CircleShape else RoundedCornerShape(atelierShapes().hero)
                                val coverModifier = Modifier
                                    .applyIfWhenComposable(thumbnailType == ThumbnailType.Modern) {
                                        padding(
                                            all = 14.dp
                                        )
                                    }
                                    .applyIfWhenComposable(thumbnailType == ThumbnailType.Modern && !isShowingLyrics) {
                                        doubleShadowDrop(
                                            shadowShape,
                                            8.dp,
                                            4.dp
                                        )
                                    }
                                    .clip(shadowShape)
                                    .graphicsLayer { alpha = contentAlpha }

                                if (!mediaItem.isVideo) {
                                    AnimatedContent(
                                        targetState = mediaItem.mediaMetadata.artworkUri.toString(),
                                        transitionSpec = {
                                            fadeIn(
                                                Motion.enterTween(durationMillis = Motion.standard)
                                            ) togetherWith
                                                    fadeOut(
                                                        Motion.exitTween(durationMillis = Motion.quick)
                                                    )
                                        },
                                        label = "playerCoverCrossfadeModern"
                                    ) { targetArtworkUri ->
                                        val request = remember(targetArtworkUri) {
                                            ImageRequest.Builder(context)
                                                .data(targetArtworkUri.toThumbnail(1200))
                                                .size(1200, 1200)
                                                .transformations(LandscapeToSquareTransformation(1200))
                                                .build()
                                        }
                                        val coverPainter = rememberAsyncImagePainter(model = request)
                                        Image(
                                            painter = coverPainter,
                                            contentDescription = "",
                                            contentScale = ContentScale.Fit,
                                            modifier = coverModifier
                                        )
                                    }
                                }
                            }

                        }
                        Column(
                            verticalArrangement = Arrangement.SpaceEvenly,
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (playerType == PlayerType.Essential || isShowingVisualizer) {
                                controlsContent(
                                    Modifier
                                        .applyIfWhenComposable(playerType == PlayerType.Essential) {
                                            fillMaxHeight(.6f)
                                        }

                                )
                            } else {

                                val index = (if (!showthumbnail) {
                                    if (pagerStateFS.currentPage > (binder.hybridPlayer.currentTimeline.windowCount ?: 0)) 0 else pagerStateFS.currentPage
                                } else if (pagerState.currentPage > (binder.hybridPlayer.currentTimeline.windowCount ?: 0)) 0 else pagerState.currentPage).coerceIn(
                                    0,
                                    ((binder.hybridPlayer.mediaItemCount ?: 0)) - 1
                                )
                                if (!(index < (binder.hybridPlayer.mediaItemCount ?: 0) && index >= 0)) return

                                UnifiedControls(
                                    titleSharedModifier = titleSharedModifier,
                                    artistSharedModifier = artistSharedModifier,
                                    navController = navController,
                                    onCollapse = onDismiss,
                                    onBlurScaleChange = {
                                        coroutineScope.launch {
                                            val new = appearanceSettingsManager.activeSettings.value.copy(blurStrength = it)
                                            appearanceSettingsManager.updatePreset(new)
                                        }
                                    },
                                    expandedplayer = expandedplayer,
                                    titleExpanded = titleExpanded,
                                    timelineExpanded = timelineExpanded,
                                    controlsExpanded = controlsExpanded,
                                    isShowingLyrics = isShowingLyrics,
                                    media = binder.hybridPlayer?.getMediaItemAt(index)
                                        ?.toUiMedia(durationState.value) ?: return,
                                    title = binder.hybridPlayer?.getMediaItemAt(index)?.mediaMetadata?.title?.toString(),
                                    artist = binder.hybridPlayer?.getMediaItemAt(index)?.mediaMetadata?.artist?.toString(),
                                    artistIds = artistsInfo,
                                    albumId = albumId,
                                    isExplicit = binder.hybridPlayer?.getMediaItemAt(index)?.isExplicit == true,
                                    modifier = Modifier
                                        .padding(vertical = 8.dp),
                                    onPlay = {
                                        if (!GlobalSharedData.riTuneCastActive) {
                                           binder.hybridPlayer.play()
                                        } else
                                            CoroutineScope(Dispatchers.IO).launch {
                                                riTuneClient.sendCommand(
                                                    RiTuneRemoteCommand(
                                                        "play",
                                                        mediaId = binder.hybridPlayer.getMediaItemAt(index).mediaId
                                                    )
                                                )
                                            }
                                    },
                                    onPause = {
                                        if (!GlobalSharedData.riTuneCastActive) {
                                            binder.hybridPlayer.pause()
                                        } else
                                            CoroutineScope(Dispatchers.IO).launch {
                                                riTuneClient.sendCommand(
                                                    RiTuneRemoteCommand("pause")
                                                )
                                            }
                                    },
                                    onSeekTo = {
                                        if (!GlobalSharedData.riTuneCastActive) {
                                            binder.hybridPlayer.seekTo(it.toLong())
                                        } else
                                            CoroutineScope(Dispatchers.IO).launch {
                                                riTuneClient.sendCommand(
                                                    RiTuneRemoteCommand(
                                                        "seek",
                                                        position = it.div(1000)
                                                    )
                                                )
                                            }
                                    },
                                    onNext = { binder.hybridPlayer.playNext() },
                                    onPrevious = { binder.hybridPlayer.playPrevious() },
                                    playerState = playerState,
                                )

                            }
                            if (!showthumbnail || playerType == PlayerType.Modern) {
                                StatsForNerds(
                                    mediaId = mediaItem.mediaId,
                                    isDisplayed = statsfornerds,
                                    onDismiss = {}
                                )
                            }

                            if (showPlayerActionsBar)
                                actionsBarContent()
                        }
                    }

                }
            }

            // END LANDSCAPE SECTION

        } else {
            // START PORTRAIT SECTION
            val collapseState = remember(collapseDistance) {
                AnchoredDraggableState(
                    initialValue = CollapseValue.Open,
                    anchors = DraggableAnchors {
                        CollapseValue.Open at 0f
                        CollapseValue.Dismissed at collapseDistance
                    },
                    positionalThreshold = { _ -> with(density) { 140.dp.toPx() } },
                    velocityThreshold = { with(density) { 125.dp.toPx() } },
                    snapAnimationSpec = spring(
                        dampingRatio = 0.9f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    decayAnimationSpec = exponentialDecay(),
                )
            }

            LaunchedEffect(collapseState) {
                snapshotFlow { collapseState.settledValue }
                    .collect { target ->
                        if (target == CollapseValue.Dismissed && !isExiting) {
                            isExiting = true
                            onDismiss()   // bounds catturati al punto di rilascio
                        }
                    }
            }
//            LaunchedEffect(Unit) { Timber.d("UnifiedPlayer PORTRAIT DRAG-STATE init=${collapseState.currentValue}") }
//            LaunchedEffect(Unit) {
//                Timber.d("UnifiedPlayer PORTRAIT ANCHORS dist=${collapseDistance} anchors=${collapseState.anchors.size}")
//            }
//
//            Timber.d("UnifiedPlayer PORTRAIT DRAG-ENABLED enabled=$dragEnabled inTransition=$transitionActive isExiting=$isExiting")

            Box(
                modifier = Modifier
                    // Modalità nuova con anchorable
                    .offset {
                        val backPx = backProgressFraction() * collapseDistance * 0.35f
                        IntOffset(0, (collapseState.offset + backPx).roundToInt())
                    }
                    .anchoredDraggable(
                        state = collapseState,
                        orientation = Orientation.Vertical,
                        enabled = dragEnabled,
                    )
                    .graphicsLayer {
                        val progress = (collapseState.offset / collapseDistance).coerceIn(0f, 1f)
                        val s = 1f - 0.04f * progress
                        scaleX = s; scaleY = s
                        shape = RoundedCornerShape(24.dp * progress)
                        clip = true
                    }
                    /* // Modalità senza anchorable
                    .offset { IntOffset(0, collapseOffset.value.roundToInt()) }
                    .graphicsLayer {
                        val s = 1f - 0.04f * dragProgress
                        scaleX = s; scaleY = s
                    }
                     */
                    /*
                    .clip(RoundedCornerShape(24.dp * dragProgress))
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, dragAmount ->
                                val inTransition = sharedTransitionScope?.isTransitionActive == true
                                //Timber.d("UnifiedPlayer PORTRAIT COLLAPSE drag=$dragAmount inTransition=$inTransition")
                                if (inTransition || isExiting || dragBlocked) return@detectVerticalDragGestures
                                coroutineScope.launch {
                                    collapseOffset.snapTo(
                                        (collapseOffset.value + dragAmount).coerceAtLeast(0f)
                                    )
                                }
                            },
                            onDragEnd = {
                                if (isExiting) return@detectVerticalDragGestures
                                if (!isExiting && collapseOffset.value > collapseThresholdPx) {
                                    coroutineScope.launch {
                                        isExiting = true
                                        collapseOffset.stop()
                                        onDismiss()
                                    }
                                }
                                else coroutineScope.launch {
                                    collapseOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                }
                            },
                            onDragCancel = {
                                coroutineScope.launch {
                                    collapseOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                }
                            }
                        )
                    }

                     */
                    .applyIfWhenComposable(queueType == QueueType.Modern) {
                        hazeEffect(
                            state = hazeState,
                            style = HazeDefaults.style(
                                backgroundColor = Color.Transparent,
                                tint = HazeTint(
                                    if (lightTheme) Color.White.copy(0.5f) else Color.Black.copy(
                                        0.5f
                                    )
                                ),
                                blurRadius = 8.dp
                            )
                        )
                    }
            ) {
                if ((playerBackgroundColors == PlayerBackgroundColors.BlurredCoverColor && playerType == PlayerType.Modern && (!showthumbnail || albumCoverRotation)) || (animatedGradient == AnimatedGradient.Random && tempGradient == gradients[14])) {
                    val fling = PagerDefaults.flingBehavior(
                        state = pagerStateFS,
                        snapPositionalThreshold = 0.30f
                    )
                    val scaleAnimationFloat by animateFloatAsState(
                        if (isDraggedFS) 0.85f else 1f, label = ""
                    )
                    binder.hybridPlayer.currentMediaItemIndex.let {
                        pagerStateFS.LaunchedEffectScrollToPage(it)
                    }


                    if (!showQueue) {
                        pagerStateFS.LaunchedEffectPlayAtIndexOnUserSwipe(
                            player = binder.hybridPlayer ?: return@Box,
                            delayBeforePlayMs = if (swipeAnimationNoThumbnail == SwipeAnimationNoThumbnail.Fade) 0L else 400L
                        )
                    }
                    HorizontalPager(
                        state = pagerStateFS,
                        beyondViewportPageCount = if (swipeAnimationNoThumbnail != SwipeAnimationNoThumbnail.Circle || albumCoverRotation && (isShowingLyrics || showthumbnail)) 1 else 0,
                        flingBehavior = fling,
                        userScrollEnabled = !((albumCoverRotation || (animatedGradient == AnimatedGradient.Random && tempGradient == gradients[14])) && (isShowingLyrics || showthumbnail)),
                        modifier = Modifier
                            .background(colorPalette().background1)
                            .pointerInteropFilter {
                                circleOffsetY = it.y
                                false
                            }
                    ) { index ->
                        if (!(index < (binder.hybridPlayer.mediaItemCount ?: 0) && index >= 0)) return@HorizontalPager

                        var currentRotation by rememberSaveable {
                            mutableFloatStateOf(0f)
                        }

                        val rotation = rememberSavableAnimatable(currentRotation)

                        LaunchedEffect(playerState.isPlaying, pagerStateFS.settledPage) {
                            if (playerState.isPlaying && index == pagerStateFS.settledPage) {
                                rotation.animateTo(
                                    targetValue = currentRotation + 360f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(30000, easing = LinearEasing),
                                        repeatMode = RepeatMode.Restart
                                    )
                                ) {
                                    currentRotation = value
                                }
                            } else {
                                if (currentRotation > 0f && index == pagerStateFS.settledPage) {
                                    rotation.animateTo(
                                        targetValue = currentRotation + 10,
                                        animationSpec = tween(
                                            1250,
                                            easing = LinearOutSlowInEasing
                                        )
                                    ) {
                                        currentRotation = value
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .applyIfWhenComposable((albumCoverRotation || (animatedGradient == AnimatedGradient.Random && tempGradient == gradients[14])) && (isShowingLyrics || showthumbnail || albumCoverRotation)) {
                                    zIndex(if (index == pagerStateFS.currentPage) 1f else 0.9f)
                                }
                                .applyIfWhenComposable(swipeAnimationNoThumbnail == SwipeAnimationNoThumbnail.Scale && isDraggedFS) {
                                    graphicsLayer {
                                        scaleY = scaleAnimationFloat
                                        scaleX = scaleAnimationFloat
                                    }
                                }
                        ) {

                            val blurRadius = if ((isShowingLyrics && !isShowingVisualizer) || !noblur)
                                blurStrength.toInt() else 0

                            val request = remember(index, binder.hybridPlayer?.getMediaItemAt(index)?.mediaId, showthumbnail, blurRadius) {
                                ImageRequest.Builder(context)
                                    .data(
                                        binder.hybridPlayer.getMediaItemAt(index).mediaMetadata.artworkUri.toString()
                                            .toThumbnail(1200)
                                    )
                                    .size(1200, 1200)
                                    .transformations(
                                        listOf(
                                            LandscapeToSquareTransformation(1200),
                                            if (showthumbnail) {
                                                BlurTransformation(scale = 0.5f, radius = blurStrength.toInt())
                                            } else {
                                                BlurTransformation(scale = 0.5f, radius = blurRadius)
                                            }
                                        )
                                    )
                                    .build()
                            }

                            AsyncImage(
                                model = request,
                                contentDescription = "",
                                contentScale = if ((albumCoverRotation || (animatedGradient == AnimatedGradient.Random && tempGradient == gradients[14])) && (isShowingLyrics || showthumbnail || albumCoverRotation)) ContentScale.Fit else ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .applyIfWhenComposable(albumCoverRotation || (animatedGradient == AnimatedGradient.Random && tempGradient == gradients[14])) {
                                        graphicsLayer {
                                            scaleX =
                                                if (isShowingLyrics || showthumbnail || albumCoverRotation) (screenHeight / screenWidth) + 0.5f else 1f
                                            scaleY =
                                                if (isShowingLyrics || showthumbnail || albumCoverRotation) (screenHeight / screenWidth) + 0.5f else 1f
                                            rotationZ =
                                                if ((index == pagerStateFS.settledPage) && (isShowingLyrics || showthumbnail || albumCoverRotation)) rotation.value else 0f
                                        }
                                    }
                                    .applyIfWhenComposable(swipeAnimationNoThumbnail == SwipeAnimationNoThumbnail.Fade && !showthumbnail) {
                                        graphicsLayer {
                                            val pageOffset = pagerStateFS.currentPageOffsetFraction
                                            translationX = pageOffset * size.width
                                            alpha = 1 - pageOffset.absoluteValue
                                        }
                                    }
                                    .applyIfWhenComposable(swipeAnimationNoThumbnail == SwipeAnimationNoThumbnail.Carousel && isDraggedFS) { //by sinasamaki
                                        graphicsLayer {
                                            val startOffset = pagerStateFS.startOffsetForPage(index)
                                            translationX = size.width * (startOffset * .99f)
                                            alpha = (2f - startOffset) / 2f
                                            val blur = (startOffset * 20f).coerceAtLeast(0.1f)
                                            renderEffect = RenderEffect
                                                .createBlurEffect(
                                                    blur, blur, Shader.TileMode.DECAL
                                                ).asComposeRenderEffect()
                                            val scale = 1f - (startOffset * .1f)
                                            scaleX = scale
                                            scaleY = scale
                                        }
                                    }
                                    .applyIfWhenComposable(swipeAnimationNoThumbnail == SwipeAnimationNoThumbnail.Circle && !showthumbnail) { //by sinasamaki
                                        graphicsLayer {
                                            val pageOffset = pagerStateFS.offsetForPage(index)
                                            translationX = size.width * pageOffset

                                            val endOffset = pagerStateFS.endOffsetForPage(index)
                                            shadowElevation = 20f

                                            shape = CirclePath(
                                                progress = 1f - endOffset.absoluteValue,
                                                origin = Offset(
                                                    size.width,
                                                    circleOffsetY,
                                                )
                                            )

                                            clip = true

                                            val absoluteOffset =
                                                pagerStateFS.offsetForPage(index).absoluteValue
                                            val scale = 1f + (absoluteOffset.absoluteValue * .4f)

                                            scaleX = scale
                                            scaleY = scale

                                            val startOffset = pagerStateFS.startOffsetForPage(index)
                                            alpha = (2f - startOffset) / 2f
                                        }
                                    }
                                    .clip(RoundedCornerShape(20.dp))
                                    .combinedClickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {
                                            if (thumbnailTapEnabled && !showthumbnail) {
                                                if (isShowingVisualizer) isShowingVisualizer = false
                                                isShowingLyrics = !isShowingLyrics
                                            }
                                        },
                                        onDoubleClick = {
                                            if (!showlyricsthumbnail && !showvisthumbnail) {
                                                coroutineScope.launch {
                                                    val new =
                                                        appearanceSettingsManager.activeSettings.value.copy(
                                                            showThumbnail = !showthumbnail
                                                        )
                                                    appearanceSettingsManager.updatePreset(new)
                                                }
                                            }
                                        },
                                        onLongClick = {
                                            if (showthumbnail || (isShowingLyrics && !isShowingVisualizer) || !noblur)
                                                showBlurPlayerDialog = true
                                        }
                                    )
                            )
                            if ((swipeAnimationNoThumbnail == SwipeAnimationNoThumbnail.Scale) && isDraggedFS) {
                                Column {
                                    Spacer(
                                        modifier = Modifier
                                            .applyIfWhenComposable((screenWidth <= (screenHeight / 2)) && (showlyricsthumbnail || (!expandedplayer && !isShowingLyrics))) {
                                                height(screenWidth)
                                            }
                                            .applyIfWhenComposable((screenWidth > (screenHeight / 2)) || expandedplayer || (isShowingLyrics && !showlyricsthumbnail)) {
                                                weight(
                                                    1f
                                                )
                                            })

                                    Box(
                                        modifier = Modifier
                                            .applyIfWhenComposable(!expandedplayer && (!isShowingLyrics || showlyricsthumbnail)) {
                                                weight(
                                                    1f
                                                )
                                            }
                                    ) {
                                        UnifiedControls(
                                            titleSharedModifier = titleSharedModifier,
                                            artistSharedModifier = artistSharedModifier,
                                            navController = navController,
                                            onCollapse = onDismiss,
                                            onBlurScaleChange = {
                                                coroutineScope.launch {
                                                    val new =
                                                        appearanceSettingsManager.activeSettings.value.copy(blurStrength = it)
                                                    appearanceSettingsManager.updatePreset(new)
                                                }
                                            },
                                            expandedplayer = expandedplayer,
                                            titleExpanded = titleExpanded,
                                            timelineExpanded = timelineExpanded,
                                            controlsExpanded = controlsExpanded,
                                            isShowingLyrics = isShowingLyrics,
                                            media = binder.hybridPlayer?.getMediaItemAt(index)
                                                ?.toUiMedia(durationState.value) ?: return@Box,
                                            title = binder.hybridPlayer?.getMediaItemAt(index)?.mediaMetadata?.title?.toString(),
                                            artist = binder.hybridPlayer?.getMediaItemAt(index)?.mediaMetadata?.artist?.toString(),
                                            artistIds = artistsInfo,
                                            albumId = albumId,
                                            isExplicit = binder.hybridPlayer?.getMediaItemAt(index)?.isExplicit == true,
                                            modifier = Modifier
                                                .graphicsLayer { alpha = contentAlpha }
                                                .padding(vertical = 4.dp)
                                                .fillMaxWidth(),
                                            onPlay = {
                                                if (!GlobalSharedData.riTuneCastActive) {
                                                    binder.hybridPlayer.play()
                                                } else
                                                    CoroutineScope(Dispatchers.IO).launch {
                                                        riTuneClient.sendCommand(
                                                            RiTuneRemoteCommand(
                                                                "play",
                                                                mediaId = binder.hybridPlayer.getMediaItemAt(
                                                                    index
                                                                )?.mediaId
                                                            )
                                                        )
                                                    }
                                            },
                                            onPause = {
                                                if (!GlobalSharedData.riTuneCastActive) {
                                                    binder.hybridPlayer.pause()
                                                } else
                                                    CoroutineScope(Dispatchers.IO).launch {
                                                        riTuneClient.sendCommand(
                                                            RiTuneRemoteCommand("pause")
                                                        )
                                                    }
                                            },
                                            onSeekTo = {
                                                if (!GlobalSharedData.riTuneCastActive) {
                                                    binder.hybridPlayer.seekTo(it.toLong())
                                                } else
                                                    CoroutineScope(Dispatchers.IO).launch {
                                                        riTuneClient.sendCommand(
                                                            RiTuneRemoteCommand(
                                                                "seek",
                                                                position = it.div(1000)
                                                            )
                                                        )
                                                    }
                                            },
                                            onNext = { binder.hybridPlayer.playNext() },
                                            onPrevious = { binder.hybridPlayer.playPrevious() },
                                            playerState = playerState,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    1.0f to if (bottomgradient) if (colorPaletteMode == ColorPaletteMode.Light) Color.White.copy(
                                        if (isLandscape) 0.8f else 0.75f
                                    ) else Color.Black.copy(if (isLandscape) 0.8f else 0.75f) else Color.Transparent,
                                    startY = if (isLandscape) 600f else if (expandedplayer) 1300f else 950f,
                                    endY = POSITIVE_INFINITY
                                )
                            )
                            .background(
                                if (bottomgradient) if (isLandscape) if (colorPaletteMode == ColorPaletteMode.Light) Color.White.copy(
                                    0.25f
                                ) else Color.Black.copy(0.25f) else Color.Transparent else Color.Transparent
                            )
                    ) {}
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = containerModifier
                        //.padding(top = 10.dp)
                        .drawBehind {
                            if (backgroundProgress == BackgroundProgress.Both || backgroundProgress == BackgroundProgress.Player) {
                                drawRect(
                                    color = color.favoritesOverlay,
                                    topLeft = Offset.Zero,
                                    size = Size(
                                        width = positionAndDurationState.value.first.toFloat() /
                                                positionAndDurationState.value.second.absoluteValue * size.width,
                                        height = size.maxDimension
                                    )
                                )
                            }
                        }
                ) {


                    if (showTopActionsBar && !it.fast4x.riplay.utils.isLandscape) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .padding(
                                    windowInsets
                                        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                                        .asPaddingValues()
                                )
                                //.padding(top = 5.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .height(44.dp)
                        ) {

                            ActionPillButton(
                                icon = R.drawable.chevron_down,
                                color = if (playerBackgroundColors == PlayerBackgroundColors.MidnightOdyssey) dynamicColorPalette.background2 else colorPalette().collapsedPlayerProgressBar,
                                onClick = {
                                    onDismiss()
                                },
                            )

                            // todo add permanent badge
//                            DiscoveryBadge(
//                                discoveryInfo = currentDiscoveryReason.value,
//                                //modifier = Modifier.padding(bottom = 8.dp)
//                            )

                            GenerateQrButton(
                                Modifier,
                                QrType.play, mediaItem.mediaId
                            )

                            Text(
                                mediaItem.origin,
                                color = colorPalette().text,
                                style = AtelierType.overline,
                            )


                            if (!showButtonPlayerMenu)
                                ActionPillButton(
                                    icon = R.drawable.ellipsis_vertical,
                                    color = if (playerBackgroundColors == PlayerBackgroundColors.MidnightOdyssey) dynamicColorPalette.background2 else colorPalette().collapsedPlayerProgressBar,
                                    onClick = {
                                        menuState.display {
                                            PlayerMenu(
                                                navController = navController,
                                                onDismiss = menuState::hide,
                                                mediaItem = mediaItem,
                                                binder = binder,
                                                onClosePlayer = {
                                                    onDismiss()
                                                },
                                                onInfo = {
                                                    navController.navigate("${NavRoutes.videoOrSongInfo.name}/${mediaItem.mediaId}")
                                                },
                                                disableScrollingText = disableScrollingText
                                            )
                                        }
                                    },
                                )

                        }


                    }

                    if (topPadding && !showTopActionsBar) {
                        Spacer(
                            modifier = Modifier
                                .padding(
                                    windowInsets
                                        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                                        .asPaddingValues()
                                )
                                .height(30.dp)
                        )
                    }

                    BoxWithConstraints(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .applyIfWhenComposable(
                                !it.fast4x.riplay.utils.isLandscape &&
                                        (screenWidth <= (screenHeight / 2)) && (showlyricsthumbnail || (!expandedplayer && !isShowingLyrics))
                            ) {
                                height(
                                    screenWidth
                                )
                            }
                            .applyIfWhenComposable(
                                !it.fast4x.riplay.utils.isLandscape &&
                                        (screenWidth > (screenHeight / 2)) || expandedplayer || (isShowingLyrics && !showlyricsthumbnail)
                            ) {
                                weight(
                                    1f
                                )
                            }
                            .applyIfWhenComposable(it.fast4x.riplay.utils.isLandscape && mediaItem.isVideo) {
                                height(screenHeight)
                                width(screenWidth)
                            }
                    ) {
//                        Timber.d("PlayerCover showthumbnail=$showthumbnail playerType=$playerType " +
//                                "forceVideo=${appSettings.forceUserVideoPlayback} vcm=${appSettings.videoContentMode} " +
//                                "isVideo=${mediaItem.isVideo} lyrics=$isShowingLyrics vis=$isShowingVisualizer")

                        // PORTRAIT MODE CON VISUALIZZAZIONE COVER
                        if (showthumbnail
                            && ((!appSettings.value.forceUserVideoPlayback && appSettings.value.videoContentMode.audioOnly)
                                    || (appSettings.value.videoContentMode.normal && !mediaItem.isVideo))
                            ) {

                            if ((!isShowingLyrics && !isShowingVisualizer) || (isShowingVisualizer && showvisthumbnail) || (isShowingLyrics && showlyricsthumbnail)) {
                                if (playerType == PlayerType.Modern) {
                                    val fling = PagerDefaults.flingBehavior(
                                        state = pagerState,
                                        snapPositionalThreshold = 0.25f
                                    )

                                    binder.hybridPlayer.currentMediaItemIndex.let {
                                        pagerState.LaunchedEffectScrollToPage(it)
                                    }


                                    if (!showQueue) {
                                        //PATCH
                                        pagerState.LaunchedEffectPlayAtIndexOnUserSwipe(
                                            player = binder.hybridPlayer ?: return@BoxWithConstraints
                                        )

                                    }

                                    val pageSpacing =
                                        (thumbnailSpacing.toInt() * 0.01 * (screenHeight) - if (carousel) (3 * carouselSize.size.dp) else (2 * playerThumbnailSize.padding.dp))
                                    val animatePageSpacing by animateDpAsState(
                                        if (expandedplayer) (thumbnailSpacing.toInt() * 0.01 * (screenHeight) - if (carousel) (3 * carouselSize.size.dp) else (2 * carouselSize.size.dp)) else 10.dp,
                                        label = ""
                                    )

                                    val animatePadding by animateDpAsState(
                                        if (expandedplayer) carouselSize.size.dp else playerThumbnailSize.padding.dp
                                    )


                                    VerticalPager(
                                        state = pagerState,
                                        pageSize = PageSize.Fixed(if (maxWidth < maxHeight) maxWidth else maxHeight),
                                        contentPadding = PaddingValues(
                                            top = (maxHeight - (if (maxWidth < maxHeight) maxWidth else maxHeight)) / 2,
                                            bottom = (maxHeight - (if (maxWidth < maxHeight) maxWidth else maxHeight)) / 2 + if (pageSpacing < 0.dp) (-(pageSpacing)) else 0.dp
                                        ),
                                        pageSpacing = animatePageSpacing,
                                        beyondViewportPageCount = 2,
                                        flingBehavior = fling,
                                        userScrollEnabled = expandedplayer || !disablePlayerHorizontalSwipe,
                                        modifier = Modifier
                                            .padding(
                                                all = (if (expandedplayer) 0.dp else if (thumbnailType == ThumbnailType.Modern) -(10.dp) else 0.dp).coerceAtLeast(
                                                    0.dp
                                                )
                                            )
                                            .applyIfWhenComposable(fadingedge) {
                                                verticalfadingEdge2(
                                                    fade = (if (expandedplayer) thumbnailFadeEx else thumbnailFade) * 0.05f,
                                                    showTopActionsBar,
                                                    topPadding,
                                                    expandedplayer
                                                )
                                            }
                                    ) { index ->
                                        if (!(index < (binder.hybridPlayer.mediaItemCount ?: 0) && index >= 0)) return@VerticalPager

                                        val request = remember(index, binder.hybridPlayer.getMediaItemAt(index)?.mediaId) {
                                            ImageRequest.Builder(context)
                                                .data(
                                                    binder.hybridPlayer.getMediaItemAt(index).mediaMetadata.artworkUri.toString()
                                                        .toThumbnail(1200)
                                                )
                                                .size(1200, 1200)
                                                .transformations(LandscapeToSquareTransformation(1200))
                                                .build()
                                        }

                                        val coverPainter = rememberAsyncImagePainter(model = request)

                                        val coverModifier = Modifier
                                            .then(
                                                if (index == mediaItemIndex) artworkShared(
                                                    artworkKey
                                                )
                                                else Modifier
                                            )
                                            .fillMaxSize()
                                            .aspectRatio(1f)
                                            .padding(all = animatePadding)
                                            .applyIfWhenComposable(thumbnailType == ThumbnailType.Modern) {
                                                padding(
                                                    all = 14.dp
                                                )
                                            }
                                            .applyIfWhenComposable(
                                                thumbnailType == ThumbnailType.Modern
                                                        && coverThumbnailAnimation != ThumbnailCoverType.AudioCassette
                                                        && coverThumbnailAnimation != ThumbnailCoverType.AudioCassetteWithCover
                                                        && !isShowingLyrics
                                            ) {
                                                doubleShadowDrop(
                                                    if (showCoverThumbnailAnimation && binder.hybridPlayer?.getMediaItemAt(
                                                            index
                                                        )?.isVideo == false
                                                    ) CircleShape else RoundedCornerShape(atelierShapes().hero),
                                                    4.dp,
                                                    8.dp
                                                )
                                            }
                                            .clip(RoundedCornerShape(atelierShapes().hero))
                                            .applyIfWhenComposable(carousel) {
                                                graphicsLayer {
                                                    val pageOffSet =
                                                        ((pagerState.currentPage - index) + pagerState.currentPageOffsetFraction).absoluteValue
                                                    alpha = lerp(
                                                        start = 0.9f,
                                                        stop = 1f,
                                                        fraction = 1f - pageOffSet.coerceIn(
                                                            0f,
                                                            1f
                                                        )
                                                    )
                                                    scaleY = lerp(
                                                        start = 0.9f,
                                                        stop = 1f,
                                                        fraction = 1f - pageOffSet.coerceIn(
                                                            0f,
                                                            5f
                                                        )
                                                    )
                                                    scaleX = lerp(
                                                        start = 0.9f,
                                                        stop = 1f,
                                                        fraction = 1f - pageOffSet.coerceIn(
                                                            0f,
                                                            5f
                                                        )
                                                    )
                                                }
                                            }
                                            .combinedClickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = {
                                                    if (index == pagerState.settledPage && thumbnailTapEnabled) {
                                                        if (isShowingVisualizer) isShowingVisualizer =
                                                            false
                                                        isShowingLyrics = !isShowingLyrics
                                                    }
                                                    if (index != pagerState.settledPage) {
                                                        binder.hybridPlayer?.playAtIndex(index)
                                                    }
                                                },
                                                onLongClick = {
                                                    if (index == pagerState.settledPage && (expandedplayer || fadingedge))
                                                        showThumbnailOffsetDialog = true
                                                }
                                            )

                                        if (!binder.hybridPlayer.getMediaItemAt(index).isVideo) {
                                            if (showCoverThumbnailAnimation) {
                                                when (coverThumbnailAnimation) {
                                                    ThumbnailCoverType.CD, ThumbnailCoverType.Vinyl, ThumbnailCoverType.CDWithCover -> {
                                                        RotateThumbnailCoverAnimationModern(
                                                            painter = coverPainter,
                                                            isSongPlaying = playerState.isPlaying,
                                                            modifier = coverModifier
                                                                .zIndex(
                                                                    if (index == pagerState.currentPage) 1f
                                                                    else if (index == (pagerState.currentPage + 1) || index == (pagerState.currentPage - 1)) 0.85f
                                                                    else if (index == (pagerState.currentPage + 2) || index == (pagerState.currentPage - 2)) 0.78f
                                                                    else if (index == (pagerState.currentPage + 3) || index == (pagerState.currentPage - 3)) 0.73f
                                                                    else if (index == (pagerState.currentPage + 4) || index == (pagerState.currentPage - 4)) 0.68f
                                                                    else if (index == (pagerState.currentPage + 5) || index == (pagerState.currentPage - 5)) 0.63f
                                                                    else 0.57f
                                                                ),
                                                            state = pagerState,
                                                            pageIndex = index,
                                                            imageCoverSize = imageCoverSize,
                                                            type = coverThumbnailAnimation
                                                        )
                                                    }

                                                    ThumbnailCoverType.AudioCassette, ThumbnailCoverType.AudioCassetteWithCover -> {
                                                        AudioCassette(
                                                            modifier = coverModifier
                                                                .zIndex(
                                                                    if (index == pagerState.currentPage) 1f
                                                                    else if (index == (pagerState.currentPage + 1) || index == (pagerState.currentPage - 1)) 0.85f
                                                                    else if (index == (pagerState.currentPage + 2) || index == (pagerState.currentPage - 2)) 0.78f
                                                                    else if (index == (pagerState.currentPage + 3) || index == (pagerState.currentPage - 3)) 0.73f
                                                                    else if (index == (pagerState.currentPage + 4) || index == (pagerState.currentPage - 4)) 0.68f
                                                                    else if (index == (pagerState.currentPage + 5) || index == (pagerState.currentPage - 5)) 0.63f
                                                                    else 0.57f
                                                                ),
                                                            isPlaying = playerState.isPlaying && (index == pagerState.settledPage),
                                                            painter = coverPainter,
                                                            playerState = playerState,
                                                            withCover = coverThumbnailAnimation == ThumbnailCoverType.AudioCassetteWithCover
                                                        )
                                                    }
                                                    ThumbnailCoverType.Turntable -> {
                                                        Turntable(
                                                            modifier = coverModifier
                                                                .zIndex(
                                                                    if (index == pagerState.currentPage) 1f
                                                                    else if (index == (pagerState.currentPage + 1) || index == (pagerState.currentPage - 1)) 0.85f
                                                                    else if (index == (pagerState.currentPage + 2) || index == (pagerState.currentPage - 2)) 0.78f
                                                                    else if (index == (pagerState.currentPage + 3) || index == (pagerState.currentPage - 3)) 0.73f
                                                                    else if (index == (pagerState.currentPage + 4) || index == (pagerState.currentPage - 4)) 0.68f
                                                                    else if (index == (pagerState.currentPage + 5) || index == (pagerState.currentPage - 5)) 0.63f
                                                                    else 0.57f
                                                                ),
                                                            isPlaying = playerState.isPlaying && (index == pagerState.settledPage),
                                                            painter = coverPainter,
                                                        )
                                                    }
                                                }
                                            } else
                                                Box(
                                                    modifier = Modifier
                                                        .zIndex(
                                                            if (index == pagerState.currentPage) 1f
                                                            else if (index == (pagerState.currentPage + 1) || index == (pagerState.currentPage - 1)) 0.85f
                                                            else if (index == (pagerState.currentPage + 2) || index == (pagerState.currentPage - 2)) 0.78f
                                                            else if (index == (pagerState.currentPage + 3) || index == (pagerState.currentPage - 3)) 0.73f
                                                            else if (index == (pagerState.currentPage + 4) || index == (pagerState.currentPage - 4)) 0.68f
                                                            else if (index == (pagerState.currentPage + 5) || index == (pagerState.currentPage - 5)) 0.63f
                                                            else 0.57f
                                                        )
                                                ) {

                                                    val isVideo =
                                                        rememberSaveable {
                                                            binder.hybridPlayer.getMediaItemAt(
                                                                index
                                                            ).isVideo
                                                        }
                                                    if (!isVideo)
                                                        Image(
                                                            painter = coverPainter,
                                                            contentDescription = "",
                                                            contentScale = ContentScale.Fit,
                                                            modifier = coverModifier
                                                        )

                                                    if (isDragged && expandedplayer && index == (binder.hybridPlayer?.currentMediaItemIndex ?: 0)) {
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.Center)
                                                                .matchParentSize()
                                                        ) {
                                                            NowPlayingSongIndicator(
                                                                binder.hybridPlayer.getMediaItemAt(
                                                                    binder.hybridPlayer.currentMediaItemIndex ?: return@Box
                                                                ).mediaId ?: "", binder.hybridPlayer,
                                                                Dimensions.thumbnails.album
                                                            )
                                                        }
                                                    }
                                                }
                                        } else {
                                            // if isVideo
                                            Box(
                                                modifier = coverModifier
                                                    .zIndex(
                                                        if (index == pagerState.currentPage) 1f
                                                        else if (index == (pagerState.currentPage + 1) || index == (pagerState.currentPage - 1)) 0.85f
                                                        else if (index == (pagerState.currentPage + 2) || index == (pagerState.currentPage - 2)) 0.78f
                                                        else if (index == (pagerState.currentPage + 3) || index == (pagerState.currentPage - 3)) 0.73f
                                                        else if (index == (pagerState.currentPage + 4) || index == (pagerState.currentPage - 4)) 0.68f
                                                        else if (index == (pagerState.currentPage + 5) || index == (pagerState.currentPage - 5)) 0.63f
                                                        else 0.57f
                                                    )
                                            ) {
                                                Image(
                                                    painter = coverPainter,
                                                    contentDescription = "",
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier
                                                        .fillMaxSize(.85f)
                                                        .align(Alignment.Center)
                                                )
                                            }
                                        }

                                    }

                                } else {
                                    // playerType=Essential in PORTRAIT MODE

                                    val shadowShape = if (showCoverThumbnailAnimation && !mediaItem.isVideo)
                                        CircleShape else RoundedCornerShape(atelierShapes().hero)
                                    val coverModifier = Modifier
//                                        .applyIf(!it.fast4x.riplay.utils.isLandscape) {
//                                            fillMaxSize()
//                                        }
                                        .applyIfWhenComposable(thumbnailType == ThumbnailType.Modern) {
                                            padding(
                                                all = 14.dp
                                            )
                                        }
                                        .applyIfWhenComposable(thumbnailType == ThumbnailType.Modern && !isShowingLyrics) {
                                            doubleShadowDrop(
                                                shadowShape,
                                                8.dp,
                                                4.dp
                                            )
                                        }
                                        .clip(shadowShape)
                                        .graphicsLayer { alpha = contentAlpha }

                                    AnimatedContent(
                                        targetState = mediaItem.mediaMetadata.artworkUri.toString(),
                                        transitionSpec = {
                                            fadeIn(
                                                Motion.enterTween(durationMillis = Motion.standard)
                                            ) togetherWith
                                                    fadeOut(
                                                        Motion.exitTween(durationMillis = Motion.quick)
                                                    )
                                        },
                                        label = "playerCoverCrossfadeEssential"
                                    ) { targetArtworkUri ->
                                        val request = remember(targetArtworkUri) {
                                            ImageRequest.Builder(context)
                                                .data(targetArtworkUri.toThumbnail(1200))
                                                .size(1200, 1200)
                                                .transformations(LandscapeToSquareTransformation(1200))
                                                .build()
                                        }
                                        val coverPainter = rememberAsyncImagePainter(model = request)
                                        Image(
                                            painter = coverPainter,
                                            contentDescription = "",
                                            contentScale = ContentScale.Fit,
                                            modifier = coverModifier
                                        )
                                    }
                                }
                            }

                            NextVisualizer(
                                isDisplayed = isShowingVisualizer
                            )
                        }

                        Box(
                            modifier = Modifier
                                .pointerInput(Unit) {
                                    detectHorizontalDragGestures(
                                        onHorizontalDrag = { change, dragAmount ->
                                            deltaX = dragAmount
                                        },
                                        onDragStart = {
                                        },
                                        onDragEnd = {
                                            if (!disablePlayerHorizontalSwipe) {
                                                if (deltaX > 5) {
                                                    binder.hybridPlayer.playPrevious()
                                                    Timber.d("OnlinePlayer Swipe to LEFT 5 deltaX $deltaX")
                                                } else if (deltaX < -5) {
                                                    binder.hybridPlayer.playNext()
                                                    Timber.d("OnlinePlayer Swipe to RIGHT 5 deltaX $deltaX")
                                                }

                                            }

                                        }

                                    )
                                }
                        ) {
                            if (!showlyricsthumbnail)
                                Lyrics(
                                    mediaId = mediaItem.mediaId,
                                    isDisplayed = isShowingLyrics,
                                    onDismiss = {
                                        isShowingLyrics = false
                                    },
                                    ensureSongInserted = {
                                        coroutineScope.launch(Dispatchers.IO) {
                                            Database.insert(mediaItem)
                                        }
                                    },
                                    size = 1000.dp,
                                    mediaMetadataProvider = mediaItem::mediaMetadata,
                                    durationProvider = { durationState.value },
                                    isLandscape = isLandscape,
                                    clickLyricsText = clickLyricsText,
                                )
                            if (!showvisthumbnail)
                                NextVisualizer(
                                    isDisplayed = isShowingVisualizer
                                )
                        }

                        val animatePadding by animateDpAsState(
                            if (expandedplayer) carouselSize.size.dp else playerThumbnailSize.padding.dp
                        )

                        val coverModifier = Modifier
                            .applyIf(!it.fast4x.riplay.utils.isLandscape) {
                                fillMaxSize()
                            }
                            .applyIfWhenComposable(!it.fast4x.riplay.utils.isLandscape && !mediaItem.isVideo) {
                                aspectRatio(1f)
                            }
                            .applyIfWhenComposable(!it.fast4x.riplay.utils.isLandscape) {
                                padding(all = animatePadding)
                            }
                            //.padding(all = animatePadding)
                            .applyIfWhenComposable(playerType == PlayerType.Modern && thumbnailType == ThumbnailType.Modern && !isShowingLyrics) {
                                padding(
                                    all = 14.dp
                                )
//                                doubleShadowDrop(
//                                    if (showCoverThumbnailAnimation && !mediaItem.isVideo) CircleShape else RoundedCornerShape(atelierShapes().hero),
//                                    4.dp,
//                                    8.dp
//                                )
                            }
                            .clip(RoundedCornerShape(atelierShapes().hero))

                        //use video player in portrait mode
                        videoThumbnailContent(
                            if (
                                mediaItem.isVideo &&
                                (!isShowingVisualizer
                                || appSettings.value.forceUserVideoPlayback
                                || appSettings.value.videoContentMode.normal)
                            ){
                                coverModifier
                                    .then(
                                        artworkShared(artworkKey)
                                    )
                            } else
                                Modifier.hide()

                        )

                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .applyIfWhenComposable(!expandedplayer && (!isShowingLyrics || showlyricsthumbnail)) {
                                weight(
                                    1f
                                )
                            }
                            .applyIfWhenComposable(playerBackgroundColors == PlayerBackgroundColors.MidnightOdyssey) {
                                background(
                                    Brush.verticalGradient(
                                        0.0f to Color(0xff141414),
                                        1.0f to Color.Black,
                                        startY = 0f,
                                        endY = POSITIVE_INFINITY
                                    ),
                                    RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
                                )
                            }
                    ) {
                        if (playerBackgroundColors == PlayerBackgroundColors.MidnightOdyssey && !isShowingLyrics) {
                            Box {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .offset(0.dp, (-15).dp)
                                        .size(30.dp)
                                        .background(Color.DarkGray.copy(0.5f), CircleShape)
                                ) {
                                    IconButton(
                                        color = colorPalette().favoritesIcon,
                                        icon = getLikeState(mediaItem.mediaId),
                                        onClick = {
                                            if (!isYtSyncEnabled()) {
                                                coroutineScope.launch(Dispatchers.IO){
                                                    mediaItem.takeIf { it.mediaId == mediaItem.mediaId }
                                                        ?.let { mediaItem ->
                                                            mediaItemToggleLike(mediaItem)
                                                        }
                                                }
                                            } else {
                                                coroutineScope.launch(Dispatchers.IO) {
                                                    addToOnlineLikedSong(mediaItem)
                                                }
                                            }
                                        },
                                        onLongClick = {
                                            if (!isYtSyncEnabled()) {
                                                    coroutineScope.launch(Dispatchers.IO) {
                                                        mediaItem.takeIf { it.mediaId == mediaItem.mediaId }
                                                            ?.let { mediaItem ->
                                                                if (Database.like(
                                                                        mediaItem.mediaId,
                                                                        setDisLikeState(likedAt)
                                                                    ) == 0
                                                                ) {
                                                                    Database.insert(
                                                                        mediaItem,
                                                                        Song::toggleDislike
                                                                    )
                                                                }
                                                            }
                                                    }

                                            } else {
                                                coroutineScope.launch(Dispatchers.IO) {
                                                    removeFromOnlineLikedSong(mediaItem)
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .size(24.dp)
                                            .align(Alignment.Center)
                                    )
                                }
                            }
                        }
                        if (!expandedplayer || !isShowingLyrics || queueDurationExpanded) {
                            if (showTotalTimeQueue)
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.time),
                                        colorFilter = ColorFilter.tint(colorPalette().accent),
                                        modifier = Modifier
                                            .size(20.dp)
                                            .padding(horizontal = 5.dp),
                                        contentDescription = "Background Image",
                                        contentScale = ContentScale.Fit
                                    )

                                    Box {
                                        BasicText(
                                            text = " ${formatAsTime(totalPlayTimes)}",
                                            style = AtelierType.label.merge(
                                                TextStyle(
                                                    textAlign = TextAlign.Center,
                                                    color = colorPalette().text,
                                                )
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        BasicText(
                                            text = " ${formatAsTime(totalPlayTimes)}",
                                            style = AtelierType.label.merge(
                                                TextStyle(
                                                    textAlign = TextAlign.Center,
                                                    drawStyle = Stroke(
                                                        width = 1f,
                                                        join = StrokeJoin.Round
                                                    ),
                                                    color = if (!textoutline) Color.Transparent
                                                    else if (colorPaletteMode == ColorPaletteMode.Light ||
                                                        (colorPaletteMode == ColorPaletteMode.System && (!isSystemInDarkTheme()))
                                                    )
                                                        Color.White.copy(0.5f)
                                                    else Color.Black,
                                                )
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }


                            Spacer(
                                modifier = Modifier
                                    .height(10.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .applyIfWhenComposable(!expandedplayer && (!isShowingLyrics || showlyricsthumbnail)) {
                                    weight(
                                        1f
                                    )
                                }) {
                            if (playerType == PlayerType.Essential || isShowingLyrics || isShowingVisualizer) {
                                controlsContent(
                                    Modifier
                                        .padding(vertical = 4.dp)
                                        .fillMaxWidth(),
                                    //.weight(1f)

                                )
                            } else if (!(swipeAnimationNoThumbnail == SwipeAnimationNoThumbnail.Scale && isDraggedFS)) {
                                val index = (if (!showthumbnail) {
                                    if (pagerStateFS.currentPage > (binder.hybridPlayer.currentTimeline.windowCount ?: 0)) 0 else pagerStateFS.currentPage
                                } else if (pagerState.currentPage > (binder.hybridPlayer.currentTimeline.windowCount ?: 0)) 0 else pagerState.currentPage).coerceIn(
                                    0,
                                    (binder.hybridPlayer.mediaItemCount ?: 0) - 1
                                )

                                UnifiedControls(
                                    titleSharedModifier = titleSharedModifier,
                                    artistSharedModifier = artistSharedModifier,
                                    navController = navController,
                                    onCollapse = onDismiss,
                                    onBlurScaleChange = {
                                        coroutineScope.launch {
                                            val new = appearanceSettingsManager.activeSettings.value.copy(blurStrength = it)
                                            appearanceSettingsManager.updatePreset(new)
                                        }
                                    },
                                    expandedplayer = expandedplayer,
                                    titleExpanded = titleExpanded,
                                    timelineExpanded = timelineExpanded,
                                    controlsExpanded = controlsExpanded,
                                    isShowingLyrics = isShowingLyrics,
                                    media = binder.hybridPlayer?.getMediaItemAt(index)
                                        ?.toUiMedia(durationState.value) ?: return@Box,
                                    title = binder.hybridPlayer?.getMediaItemAt(index)?.mediaMetadata?.title?.toString(),
                                    artist = binder.hybridPlayer?.getMediaItemAt(index)?.mediaMetadata?.artist?.toString(),
                                    artistIds = artistsInfo,
                                    albumId = albumId,
                                    isExplicit = binder.hybridPlayer?.getMediaItemAt(index)?.isExplicit == true,
                                    modifier = Modifier
                                        .padding(vertical = 4.dp)
                                        .fillMaxWidth(),
                                    onPlay = {
                                        if (!GlobalSharedData.riTuneCastActive) {
                                            binder.hybridPlayer.play()
                                        } else
                                            CoroutineScope(Dispatchers.IO).launch {
                                                withContext(Dispatchers.Main) {
                                                    riTuneClient.sendCommand(
                                                        RiTuneRemoteCommand(
                                                            "play",
                                                            mediaId = binder.hybridPlayer.getMediaItemAt(
                                                                index
                                                            )?.mediaId
                                                        )
                                                    )
                                                }
                                            }
                                    },
                                    onPause = {
                                        if (!GlobalSharedData.riTuneCastActive) {
                                            binder.hybridPlayer.pause()
                                        } else
                                            CoroutineScope(Dispatchers.IO).launch {
                                                riTuneClient.sendCommand(
                                                    RiTuneRemoteCommand("pause")
                                                )
                                            }
                                    },
                                    onSeekTo = {
                                        if (!GlobalSharedData.riTuneCastActive) {
                                            binder.hybridPlayer.seekTo(it.toLong())
                                        } else
                                            CoroutineScope(Dispatchers.IO).launch {
                                                riTuneClient.sendCommand(
                                                    RiTuneRemoteCommand(
                                                        "seek",
                                                        position = it.div(1000)
                                                    )
                                                )
                                            }
                                    },
                                    onNext = { binder.hybridPlayer.playNext() },
                                    onPrevious = { binder.hybridPlayer.playPrevious() },
                                    playerState = playerState,
                                )

                            }
                        }

                        if (!showthumbnail || playerType == PlayerType.Modern) {
                            if (!isShowingLyrics || statsExpanded) {
                                StatsForNerds(
                                    mediaId = mediaItem.mediaId,
                                    isDisplayed = statsfornerds,
                                    onDismiss = {}
                                )
                            }
                        }

                        if (showPlayerActionsBar)
                            actionsBarContent()
                    }
                }
            }
        }


        Queue (
            showQueue = showQueue,
            navController = navController,
            onDismiss = {
                coroutineScope.launch {
                    val new = appSettingsManager.activeSettings.value.copy(queueLoopType = it)
                    appSettingsManager.updateSettings(new)
                }
                showQueue = false
            },
            onDiscoverClick = {
                coroutineScope.launch {
                    val new = appSettingsManager.activeSettings.value.copy(discoverIsEnabled = it)
                    appSettingsManager.updateSettings(new)
                }
            },

        )

        SearchOnlineEntity(
            navController = navController,
            showSheet = showSearchEntity,
            onDismiss = { isUserVideoSelected ->
                // Se video content mode = audio only, forziamo la visualizzazione del video su richiesta dell'utente
                // Verrà resettato dal service quando andrà alla successiva o precedente
                if (appSettings.value.videoContentMode.audioOnly && isUserVideoSelected)
                    coroutineScope.launch {
                        appSettingsManager.updateSettings(
                            appSettings.value.copy(forceUserVideoPlayback = true)
                        )
                    }

                showSearchEntity = false
            },
            query = "${mediaItem.mediaMetadata.artist.toString()} - ${mediaItem.mediaMetadata.title.toString()}",
            filter = if (mediaItem.isVideo) Environment.SearchFilter.Song else Environment.SearchFilter.Video,
            disableScrollingText = disableScrollingText
        )


    }

}

@Composable
@OptIn(UnstableApi::class)
private fun PagerState.LaunchedEffectScrollToPage(
    index: Int
) {
    val pagerState = this
    LaunchedEffect(pagerState, index) {
        if (index !in 0 until pagerState.pageCount) return@LaunchedEffect
        if (pagerState.currentPage == index && pagerState.settledPage == index) return@LaunchedEffect
        if (!appRunningInBackground) {
            pagerState.animateScrollToPage(index)
        } else {
            pagerState.scrollToPage(index)
        }
    }
}

@Composable
@OptIn(UnstableApi::class)
private fun PagerState.LaunchedEffectPlayAtIndexOnUserSwipe(
    player: Player,
    enabled: Boolean = true,
    delayBeforePlayMs: Long = 0L
) {
    val pagerState = this

    LaunchedEffect(pagerState, enabled) {
        if (!enabled) return@LaunchedEffect

        var previousPage = pagerState.settledPage
        var userGestureSeen = false

        launch {
            pagerState.interactionSource.interactions.collect { interaction ->
                if (interaction is DragInteraction.Start) {
                    userGestureSeen = true
                }
            }
        }

        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                if (previousPage != page) {
                    if (userGestureSeen) {
                        if (delayBeforePlayMs > 0L) delay(delayBeforePlayMs)

                        val currentIndex = player.currentMediaItemIndex
                        val mediaItemCount = player.mediaItemCount

                        if (page != currentIndex && page in 0 until mediaItemCount) {
                            Timber.w(
                                "UnifiedPlayer playAtIndex from USER pager swipe page=$page current=$currentIndex count=$mediaItemCount"
                            )
                            player.playAtIndex(page)
                        }
                    } else {
                        Timber.d(
                            "UnifiedPlayer ignored PROGRAMMATIC pager change page=$page current=${player.currentMediaItemIndex}"
                        )
                    }
                }

                previousPage = page
                userGestureSeen = false
            }
    }
}

@Composable
fun OutlineText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    disableScrollingText: Boolean,
    textoutline: Boolean,
    colorPaletteMode: ColorPaletteMode
) {
    Box(modifier = modifier) {
        // Livello Sfondo (Bordo/Outline)
        BasicText(
            text = text,
            style = style.merge(
                TextStyle(
                    drawStyle = Stroke(width = 0.25f, join = StrokeJoin.Round),
                    color = if (!textoutline) Color.Transparent
                    else if (colorPaletteMode == ColorPaletteMode.Light || (colorPaletteMode == ColorPaletteMode.System && (!isSystemInDarkTheme()))) Color.White.copy(0.65f)
                    else Color.Black
                )
            ),
            maxLines = 1,
            modifier = Modifier.applyIfWhenComposable(!disableScrollingText) { basicMarquee() }
        )
        // Livello Principale (Testo riempito)
        BasicText(
            text = text,
            style = style,
            maxLines = 1,
            modifier = Modifier.applyIfWhenComposable(!disableScrollingText) { basicMarquee() }
        )
    }
}
