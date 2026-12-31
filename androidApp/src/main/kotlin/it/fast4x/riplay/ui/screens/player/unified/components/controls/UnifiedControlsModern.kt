package it.fast4x.riplay.ui.screens.player.unified.components.controls

import it.fast4x.riplay.ui.components.atelier.AtelierType
import it.fast4x.riplay.ui.components.atelier.atelierShapes

import it.fast4x.riplay.data.insert
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.ui.screens.player.unified.components.AnimatedTrackText
import it.fast4x.riplay.commonutils.setDisLikeState
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Info
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.UiMedia
import it.fast4x.riplay.enums.ColorPaletteMode
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.enums.PlayerBackgroundColors
import it.fast4x.riplay.enums.PlayerControlsType
import it.fast4x.riplay.enums.PlayerPlayButtonType
import it.fast4x.riplay.extensions.appviewmodel.rememberIsNetworkConnected
import it.fast4x.riplay.extensions.smoothloader.Loader
import it.fast4x.riplay.services.playback.common.PlaybackState
import it.fast4x.riplay.services.playback.common.PlayerState
import it.fast4x.riplay.ui.components.themed.CustomElevatedButton
import it.fast4x.riplay.ui.components.themed.IconButton
import it.fast4x.riplay.ui.components.themed.SelectorArtistsDialog
import it.fast4x.riplay.ui.components.themed.AiArtistBadge
import it.fast4x.riplay.ui.screens.settings.isYtSyncEnabled
import it.fast4x.riplay.ui.styling.collapsedPlayerProgressBar
import it.fast4x.riplay.ui.styling.favoritesIcon
import it.fast4x.riplay.utils.addToOnlineLikedSong
import it.fast4x.riplay.utils.appContext
import it.fast4x.riplay.utils.bounceClick
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.copyTextToClipboard
import it.fast4x.riplay.utils.doubleShadowDrop
import it.fast4x.riplay.utils.dropShadow
import it.fast4x.riplay.utils.getLikeState
import it.fast4x.riplay.utils.getUnlikedIcon
import it.fast4x.riplay.utils.mediaItemToggleLike
import it.fast4x.riplay.utils.removeFromOnlineLikedSong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.ExperimentalSerializationApi

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UnifiedControlsModern(
    playbackSpeed: Float,
    playerPlayButtonType: PlayerPlayButtonType,
    onShowSpeedPlayerDialog: () -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    playerState: PlayerState,
) {

    if (playerPlayButtonType != PlayerPlayButtonType.Disabled) {
        CustomElevatedButton(
            backgroundColor = colorPalette().background2.copy(0.95f),
            onClick = {},
            modifier = Modifier
                .size(55.dp)
                .doubleShadowDrop(RoundedCornerShape(atelierShapes().artworkSmall), 4.dp, 8.dp)
                .clip(RoundedCornerShape(atelierShapes().artworkSmall))
                .combinedClickable(
                    indication = ripple(bounded = true),
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {
                        onPrevious()
                    },
                    onLongClick = {}
                )

        ) {
            Image(
                painter = painterResource(R.drawable.play_skip_back),
                contentDescription = null,
                colorFilter = ColorFilter.tint(colorPalette().text),
                modifier = Modifier
                    .padding(10.dp)
                    .size(28.dp)
            )
        }

        if (playerPlayButtonType == PlayerPlayButtonType.CircularRibbed){
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(CircleShape)
                    .combinedClickable(
                        indication = ripple(bounded = false),
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = {
                            if (playerState.isPlaying) {
                                onPause()
                            } else {
                                onPlay()
                            }
                        },
                        onLongClick = onShowSpeedPlayerDialog
                    )
                    .bounceClick()

            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S){
                    Icon(
                        painter = painterResource(R.drawable.a13shape),
                        contentDescription = null,
                        modifier = Modifier
                            .offset(x = (0).dp, y = (0).dp)
                            .blur(7.dp)
                            .size(115.dp),
                        tint = Color.Black.copy(0.75f)
                    )
                }
                Image(
                    painter = painterResource(R.drawable.a13shape),
                    colorFilter = ColorFilter.tint(colorPalette().background2.copy(0.95f)),
                    modifier = Modifier
                        .dropShadow(
                            CircleShape,
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) Color.Black.copy(0.75f) else Color.Transparent,
                            6.dp,
                            0.dp,
                            0.dp,
                            0.dp
                        )
                        .size(100.dp),
                    contentDescription = "Background Image",
                    contentScale = ContentScale.Fit
                )

                if (!playerState.loadPending.isPending) {
                    Image(
                        painter = painterResource(if (playerState.isPlaying) R.drawable.pause else R.drawable.play),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(colorPalette().text),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(30.dp)
                    )
                } else AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(tween(300, delayMillis = 350)),
                    exit = fadeOut(tween(150))
                ) {
                    Loader(size = 64.dp)
                }
            }
        }
        else {
            CustomElevatedButton(
                backgroundColor = colorPalette().background2.copy(0.95f),
                onClick = {},
                modifier = Modifier
                    .doubleShadowDrop(if (playerPlayButtonType != PlayerPlayButtonType.Circle) RoundedCornerShape(atelierShapes().artworkSmall) else CircleShape, 4.dp, 8.dp)
                    .clip(if (playerPlayButtonType != PlayerPlayButtonType.Circle) RoundedCornerShape(atelierShapes().artworkSmall) else CircleShape)
                    .combinedClickable(
                        indication = ripple(bounded = true),
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = {
                            if (playerState.isPlaying) {
                                onPause()
                            } else {
                                onPlay()
                            }
                        },
                        onLongClick = onShowSpeedPlayerDialog
                    )
                    .bounceClick()
                    .width(playerPlayButtonType.width.dp)
                    .height(playerPlayButtonType.height.dp)

            ) {
                /*
          if (playerPlayButtonType == PlayerPlayButtonType.CircularRibbed)
              Image(
                  painter = painterResource(R.drawable.a13shape),
                  colorFilter = ColorFilter.tint(
                      when (colorPaletteName) {
                          ColorPaletteName.PureBlack, ColorPaletteName.ModernBlack -> colorPalette().background4
                          else -> if (isGradientBackgroundEnabled) colorPalette().background1
                          else colorPalette().background2
                      }
                  ),
                  modifier = Modifier
                      .fillMaxSize()
                      .rotate(rotationAngle),
                  contentDescription = "Background Image",
                  contentScale = ContentScale.Fit
              )
           */
                if (playerState.playbackState != PlaybackState.BUFFERING) {
                    Image(
                        painter = painterResource(if (playerState.isPlaying) R.drawable.pause else R.drawable.play),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(colorPalette().text),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(30.dp)
                            .bounceClick()
                    )
                } else CircularProgressIndicator(
                    modifier = Modifier.size(30.dp),
                    color = colorPalette().collapsedPlayerProgressBar
                )

                val fmtSpeed = "%.1fx".format(playbackSpeed).replace(",", ".")
                if (fmtSpeed != "1.0x")
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)

                    ) {
                        BasicText(
                            text = fmtSpeed,
                            style = TextStyle(
                                color = colorPalette().text,
                                fontStyle = AtelierType.caption.fontStyle,
                                fontSize = AtelierType.caption.fontSize
                            ),
                            maxLines = 1,
                            modifier = Modifier
                                .padding(bottom = if (playerPlayButtonType != PlayerPlayButtonType.CircularRibbed) 5.dp else 15.dp)
                        )
                    }
            }
        }

        CustomElevatedButton(
            backgroundColor = colorPalette().background2.copy(0.95f),
            onClick = {},
            modifier = Modifier
                .size(55.dp)
                .doubleShadowDrop(RoundedCornerShape(atelierShapes().artworkSmall), 4.dp, 8.dp)
                .clip(RoundedCornerShape(atelierShapes().artworkSmall))
                .combinedClickable(
                    indication = ripple(bounded = true),
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {
                        onNext()
                    },
                    onLongClick = {}
                )
                .clip(RoundedCornerShape(atelierShapes().artworkSmall))

        ) {
            Image(
                painter = painterResource(R.drawable.play_skip_forward),
                contentDescription = null,
                colorFilter = ColorFilter.tint(colorPalette().text),
                modifier = Modifier
                    .padding(10.dp)
                    .size(28.dp)
            )
        }
    }

    if (playerPlayButtonType == PlayerPlayButtonType.Disabled) {

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier
                .fillMaxWidth()
        ) {
            Box(

            )
            {
                Icon(
                    painter = painterResource(R.drawable.play_skip_back),
                    contentDescription = null,
                    modifier = Modifier
                        .offset(x = (8).dp, y = (8).dp)
                        .blur(4.dp)
                        .size(38.dp),
                    tint = Color.Black
                )
                Image(
                    painter = painterResource(R.drawable.play_skip_back),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(colorPalette().accent),
                    modifier = Modifier
                        .padding(10.dp)
                        .size(34.dp)
                        .combinedClickable(
                            interactionSource = null,
                            indication = null,
                            onClick = {
                                onPrevious()
                            },
                            onLongClick = {}
                        )
                )
            }

            Box(
                modifier = Modifier
                    .bounceClick()
            ) {
                if (playerState.playbackState != PlaybackState.BUFFERING) {
                    Icon(
                        painter = painterResource(if (playerState.isPlaying) R.drawable.pause else R.drawable.play),
                        contentDescription = null,
                        modifier = Modifier
                            .offset(x = (0).dp, y = (0).dp)
                            .blur(7.dp)
                            .size(54.dp),
                        tint = Color.Black
                    )
                    Image(
                        painter = painterResource(if (playerState.isPlaying) R.drawable.pause else R.drawable.play),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(colorPalette().accent),
                        modifier = Modifier
                            .size(44.dp)
                            .align(Alignment.Center)
                            .combinedClickable(
                                interactionSource = null,
                                indication = null,
                                onClick = {
                                    if (playerState.isPlaying) {
                                        onPause()
                                    } else {
                                        onPlay()
                                    }
                                },
                                onLongClick = onShowSpeedPlayerDialog
                            )
                    )
                } else CircularProgressIndicator(
                    modifier = Modifier.size(44.dp),
                    color = colorPalette().collapsedPlayerProgressBar
                )

            }

            Box(


            ) {
                Icon(
                    painter = painterResource(R.drawable.play_skip_forward),
                    contentDescription = null,
                    modifier = Modifier
                        .offset(x = (8).dp, y = (8).dp)
                        .blur(4.dp)
                        .size(38.dp),
                    tint = Color.Black
                )
                Image(
                    painter = painterResource(R.drawable.play_skip_forward),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(colorPalette().accent),
                    modifier = Modifier
                        .padding(10.dp)
                        .size(34.dp)
                        .combinedClickable(
                            interactionSource = null,
                            indication = null,
                            onClick = {
                                onNext()
                            },
                            onLongClick = {}
                        )
                )
            }
        }
    }

}


@OptIn(ExperimentalSerializationApi::class)
@UnstableApi
@ExperimentalFoundationApi
@Composable
fun UnifiedInfoAlbumAndArtistModern(
    navController: NavController,
    albumId: String?,
    media: UiMedia,
    mediaItem: MediaItem,
    title: String?,
    likedAt: Long?,
    artistIds: List<Info>?,
    isExplicit: Boolean,
    artist: String?,
    onCollapse: () -> Unit,
    disableScrollingText: Boolean = false,
    titleSharedModifier: Modifier = Modifier,
    artistSharedModifier: Modifier = Modifier
) {
    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val colorPaletteMode = appearanceSettings.colorPaletteMode
    val playerControlsType = appearanceSettings.playerControlsType

    var showSelectDialog by remember { mutableStateOf(false) }
    val playerBackgroundColors = appearanceSettings.playerBackgroundColors
    val playerInfoShowIcon = appearanceSettings.playerInfoShowIcons

    val isNetworkConnected = rememberIsNetworkConnected()

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .padding(horizontal = 10.dp)
            .fillMaxWidth()
    ) {

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start,
            modifier = Modifier.fillMaxWidth()
        ) {

            if (playerInfoShowIcon) {
                IconButton(
                    icon = if (albumId == null && !media.isLocal) R.drawable.internet else R.drawable.music_album,
                    color = if (albumId == null) colorPalette().textDisabled else colorPalette().text,
                    enabled = albumId != null,
                    onClick = {
                        if (albumId != null) {
                            navController.navigate(route = "${NavRoutes.album.name}/${albumId}")
                            onCollapse()
                        }
                    },
                    modifier = Modifier
                        .size(28.dp)
                )

                Spacer(
                    modifier = Modifier
                        .width(8.dp)
                )
            }

            var modifierTitle = Modifier
                .combinedClickable (
                    indication = ripple(bounded = true),
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {
                        if (albumId != null) {
                            navController.navigate(route = "${NavRoutes.album.name}/${albumId}")
                            onCollapse()
                        }
                    },
                    onLongClick = {
                        copyTextToClipboard(cleanPrefix(title ?: ""), context = appContext())
                    }
                )


            //val textoutline by rememberPreference(TEXT_OUTLINE.key, false)
            val textoutline = appearanceSettings.textoutline

            if (!disableScrollingText) modifierTitle = modifierTitle.basicMarquee()
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
            ) {
                if ( isExplicit )
                    IconButton(
                        icon = R.drawable.explicit,
                        color = colorPalette().text,
                        enabled = true,
                        onClick = {},
                        modifier = Modifier
                            .size(18.dp)
                    )
                Box(
                    modifier = Modifier.then(titleSharedModifier)
                ){
                    AnimatedTrackText(text = cleanPrefix(title ?: "")) { animatedTitle ->
                        Box {
                    BasicText(
                        text = animatedTitle,
                        style = TextStyle(
                            color = if (albumId == null)
                            /*if (showthumbnail) colorPalette().textDisabled else if (colorPaletteMode == ColorPaletteMode.Light) colorPalette().textDisabled.copy(0.35f).compositeOver(Color.Black) else colorPalette().textDisabled.copy(0.35f).compositeOver(Color.White)
                        else colorPalette().text,*/
                                if (colorPaletteMode == ColorPaletteMode.Light || (colorPaletteMode == ColorPaletteMode.System && (!isSystemInDarkTheme()))) colorPalette().textDisabled.copy(0.35f).compositeOver(Color.Black) else colorPalette().textDisabled.copy(0.35f).compositeOver(Color.White)
                            else colorPalette().text,
                            fontStyle = AtelierType.hero.fontStyle,
                                fontWeight = AtelierType.hero.fontWeight,
                                fontSize = AtelierType.hero.fontSize,
                                fontFamily = AtelierType.hero.fontFamily,
                                letterSpacing = AtelierType.hero.letterSpacing
                        ),
                        maxLines = 1,
                        modifier = modifierTitle
                    )
                    BasicText(
                        text = animatedTitle,
                        style = TextStyle(
                            drawStyle = Stroke(width = 1.5f, join = StrokeJoin.Round),
                            color = if (!textoutline) Color.Transparent else if (colorPaletteMode == ColorPaletteMode.Light || (colorPaletteMode == ColorPaletteMode.System && (!isSystemInDarkTheme()))) Color.White.copy(0.5f)
                            else Color.Black,
                            fontStyle = AtelierType.hero.fontStyle,
                                fontWeight = AtelierType.hero.fontWeight,
                                fontSize = AtelierType.hero.fontSize,
                                fontFamily = AtelierType.hero.fontFamily,
                                letterSpacing = AtelierType.hero.letterSpacing
                        ),
                        maxLines = 1,
                        modifier = modifierTitle
                    )
                        }
                    }
                }
            }

            if (playerControlsType == PlayerControlsType.Modern && playerBackgroundColors != PlayerBackgroundColors.MidnightOdyssey)
                Box(
                    modifier = Modifier
                        .weight(0.1f)
                ){
                    IconButton(
                        color = colorPalette().favoritesIcon,
                        icon = getLikeState(mediaItem.mediaId),
                        onClick = {
                            if (!isYtSyncEnabled()) {
                                mediaItem.takeIf { it.mediaId == mediaItem.mediaId }.let { mediaItem ->
                                    if (mediaItem != null) {
                                        Database.asyncQuery {
                                            mediaItemToggleLike(mediaItem)
                                        }
                                    }
                                }
                            } else {
                                CoroutineScope(Dispatchers.IO).launch {

                                    addToOnlineLikedSong(mediaItem)

                                }
                            }
                        },
                        onLongClick = {
                            if (!isYtSyncEnabled()) {
                                Database.asyncTransaction {
                                    if (like(mediaItem.mediaId, setDisLikeState(likedAt)) == 0) {
                                        Database.insert(mediaItem, Song::toggleDislike)
                                    }
                                }
                            } else {
                                CoroutineScope(Dispatchers.IO).launch {
                                    removeFromOnlineLikedSong(mediaItem)
                                }
                            }
                        },
                        modifier = Modifier
                            .padding(start = 5.dp)
                            .size(24.dp)
                    )
                    if (playerBackgroundColors == PlayerBackgroundColors.BlurredCoverColor) {
                        Icon(
                            painter = painterResource(id = getUnlikedIcon()),
                            tint = colorPalette().text,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(start = 5.dp)
                                .size(24.dp)
                        )
                    }
                }
        }


    }


    Spacer(
        modifier = Modifier
            .height(10.dp)
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
        modifier = Modifier
            .padding(horizontal = 10.dp)
            .fillMaxWidth()
    ) {

        if (showSelectDialog)
            SelectorArtistsDialog(
                title = stringResource(R.string.artists),
                onDismiss = { showSelectDialog = false },
                values = artistIds,
                onValueSelected = {
                    navController.navigate(route = "${NavRoutes.artist.name}/${it}")
                    showSelectDialog = false
                    onCollapse()
                }
            )


        if (playerInfoShowIcon) {
            IconButton(
                icon = if (artistIds?.isEmpty() == true && !media.isLocal) R.drawable.internet else R.drawable.music_artist,
                color = if (artistIds?.isEmpty() == true) colorPalette().textDisabled else colorPalette().text,
                onClick = {
                    if (artistIds?.isNotEmpty() == true && artistIds.size > 1)
                        showSelectDialog = true
                    if (artistIds?.isNotEmpty() == true && artistIds.size == 1 && artistIds.firstOrNull()?.id != "") {
                        navController.navigate(route = "${NavRoutes.artist.name}/${artistIds[0].id}")
                        onCollapse()
                    }
                },
                modifier = Modifier
                    .size(24.dp)
                    .padding(start = 2.dp)
            )

            Spacer(
                modifier = Modifier
                    .width(12.dp)
            )
        }

        var modifierArtist = Modifier
            .combinedClickable (
                indication = ripple(bounded = true),
                interactionSource = remember { MutableInteractionSource() },
                onClick = {
                    if (artistIds?.isNotEmpty() == true && artistIds.size > 1)
                        showSelectDialog = true
                    if (artistIds?.isNotEmpty() == true && artistIds.size == 1 && artistIds.firstOrNull()?.id != "") {
                        navController.navigate(route = "${NavRoutes.artist.name}/${artistIds[0].id}")
                        onCollapse()
                    }
                },
                onLongClick = {
                    copyTextToClipboard(artist ?: "", context = appContext())
                }
            )

        val textoutline = appearanceSettings.textoutline
        if (!disableScrollingText) modifierArtist = modifierArtist.basicMarquee()

        // ZoundHub: badge AI dell'artista in riproduzione (click = dettagli)
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {

            Box(
                modifier = Modifier.then(artistSharedModifier)
            ) {
                AnimatedTrackText(text = artist ?: "") { animatedArtist ->
                    Box {
            BasicText(
                text = animatedArtist,
                style = TextStyle(
                    color = if (albumId == null)
                    /*if (showthumbnail) colorPalette().textDisabled else if (colorPaletteMode == ColorPaletteMode.Light) colorPalette().textDisabled.copy(0.35f).compositeOver(Color.Black) else colorPalette().textDisabled.copy(0.35f).compositeOver(Color.White)
                else colorPalette().text,*/
                        if (colorPaletteMode == ColorPaletteMode.Light || (colorPaletteMode == ColorPaletteMode.System && (!isSystemInDarkTheme()))) colorPalette().textDisabled.copy(0.35f).compositeOver(Color.Black) else colorPalette().textDisabled.copy(0.35f).compositeOver(Color.White)
                    else colorPalette().text,
                    fontStyle = AtelierType.body.fontStyle,
                    fontSize = AtelierType.body.fontSize,
                    fontWeight = AtelierType.body.fontWeight,
                    fontFamily = AtelierType.body.fontFamily
                ),
                maxLines = 1,
                modifier = modifierArtist

            )
            BasicText(
                text = animatedArtist,
                style = TextStyle(
                    drawStyle = Stroke(width = 1.5f, join = StrokeJoin.Round),
                    color = if (!textoutline) Color.Transparent else if (colorPaletteMode == ColorPaletteMode.Light || (colorPaletteMode == ColorPaletteMode.System && (!isSystemInDarkTheme()))) Color.White.copy(0.5f)
                    else Color.Black,
                    fontStyle = AtelierType.body.fontStyle,
                    fontSize = AtelierType.body.fontSize,
                    fontWeight = AtelierType.body.fontWeight,
                    fontFamily = AtelierType.body.fontFamily
                ),
                maxLines = 1,
                modifier = modifierArtist

            )
                    }
                }
        }

            AiArtistBadge(artistText = artist)

        }

    }

}