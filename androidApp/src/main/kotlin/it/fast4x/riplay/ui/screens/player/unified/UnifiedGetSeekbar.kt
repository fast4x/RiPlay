package it.fast4x.riplay.ui.screens.player.unified

import it.fast4x.riplay.ui.components.atelier.AtelierType
import it.fast4x.riplay.ui.components.atelier.atelierShapes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.R
import it.fast4x.riplay.enums.ColorPaletteMode
import it.fast4x.riplay.enums.PauseBetweenSongs
import it.fast4x.riplay.enums.PlayerTimelineType
import it.fast4x.riplay.ui.components.SeekBar
import it.fast4x.riplay.ui.components.SeekBarAudioForms
import it.fast4x.riplay.ui.components.SeekBarSegmentColored
import it.fast4x.riplay.ui.components.SeekBarSinusoidalWave
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.formatAsDuration
import it.fast4x.riplay.utils.isCompositionLaunched
import it.fast4x.riplay.utils.rememberPlayerPositionAndDurationState
import kotlinx.coroutines.delay
import timber.log.Timber

@UnstableApi
@Composable
fun UnifiedGetSeekBar(
    mediaId: String,
    onSeekTo: (Float) -> Unit = {},
    onPause: () -> Unit = {},
    onPlay: () -> Unit = {},
) {

    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val playerTimelineType = appearanceSettings.playerTimelineType
    var scrubbingPosition by remember(mediaId) {
        mutableStateOf<Long?>(null)
    }
    LaunchedEffect(scrubbingPosition) {
        if (scrubbingPosition != null) {
            onSeekTo((scrubbingPosition ?: 0).toFloat())
        }
    }

    val binder = LocalPlayerServiceBinder.current

    val positionAndDurationState = rememberPlayerPositionAndDurationState(binder)
    val durationState = remember {
        derivedStateOf { positionAndDurationState.value.second }   // da usare solo dove devo passare solo la durata
    }

    val transparentbar = appearanceSettings.transparentBar
    val animatedPosition = remember { Animatable(positionAndDurationState.value.first.toFloat()) }
    var isSeeking by remember { mutableStateOf(false) }
    val showRemainingSongTime = appearanceSettings.showRemainingSongTime
    val pauseBetweenSongs = appSettings.pauseBetweenSongs

    val compositionLaunched = isCompositionLaunched()
    LaunchedEffect(mediaId) {
        if (compositionLaunched) animatedPosition.animateTo(0f)
    }
    val colorPaletteMode = appearanceSettings.colorPaletteMode
    LaunchedEffect(positionAndDurationState.value.first) {
        if (!isSeeking && !animatedPosition.isRunning)
            animatedPosition.animateTo(
                positionAndDurationState.value.first.toFloat(), tween(
                    durationMillis = 1000,
                    easing = LinearEasing
                )
            )
    }
    val textoutline = appearanceSettings.textoutline

    val seekWithTap = appearanceSettings.seekWithTap
    val seekTimeWithTap = appearanceSettings.seekTimeWithTap

    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(horizontal = 10.dp)
            .fillMaxWidth()
    ) {

        if (playerTimelineType != PlayerTimelineType.Default
            && playerTimelineType != PlayerTimelineType.Wavy
            && playerTimelineType != PlayerTimelineType.FakeAudioBar
            && playerTimelineType != PlayerTimelineType.ThinBar
            && playerTimelineType != PlayerTimelineType.ColoredBar
        )
            SeekBar(
                value = scrubbingPosition ?: positionAndDurationState.value.first,
                minimumValue = 0,
                maximumValue = durationState.value,
                onDragStart = {
                    scrubbingPosition = it
                },
                onDrag = { delta ->
                    scrubbingPosition = if (positionAndDurationState.value.second != C.TIME_UNSET) {
                        scrubbingPosition?.plus(delta)?.coerceIn(0, positionAndDurationState.value.second)
                    } else {
                        null
                    }
                },
                onDragEnd = {
                    scrubbingPosition = null
                },
                color = colorPalette().accent,
                backgroundColor = if (transparentbar) Color.Transparent else colorPalette().textSecondary,
                shape = RoundedCornerShape(atelierShapes().artworkSmall),
                barHeight = 14.dp
            )


        if (playerTimelineType == PlayerTimelineType.Default)
        /*
        ModernSeekbar(
            value = (scrubbingPosition ?: position) / duration.toFloat(),
            onValueChange = {
                val newPosition = (it * duration).toLong()
                scrubbingPosition = newPosition
            },
            onDragEnd = {
                scrubbingPosition = null
            },
            totalDurationMs = duration,
//                trackHeight = 8.dp,
//                thumbRadius = 10.dp,
//                thumbRadiusExpanded = 12.dp,
//                backgroundColor = if (transparentbar) Color.Transparent else colorPalette().textSecondary,
        )
    */
            SeekBar(
                value = scrubbingPosition ?: positionAndDurationState.value.first,
                minimumValue = 0,
                maximumValue = durationState.value,
                onDragStart = {
                    scrubbingPosition = it
                },
                onDrag = { delta ->
                    scrubbingPosition = if (positionAndDurationState.value.second != C.TIME_UNSET) {
                        scrubbingPosition?.plus(delta)?.coerceIn(0, positionAndDurationState.value.second)
                    } else {
                        null
                    }
                },
                onDragEnd = {
                    scrubbingPosition = null
                },
                color = colorPalette().accent,
                backgroundColor = if (transparentbar) Color.Transparent else colorPalette().textSecondary,
                shape = RoundedCornerShape(atelierShapes().artworkSmall),
            )

        if (playerTimelineType == PlayerTimelineType.ThinBar)
            SeekBar(
                value = scrubbingPosition ?: positionAndDurationState.value.first,
                minimumValue = 0,
                maximumValue = durationState.value,
                onDragStart = {
                    scrubbingPosition = it
                },
                onDrag = { delta ->
                    scrubbingPosition = if (positionAndDurationState.value.second != C.TIME_UNSET) {
                        scrubbingPosition?.plus(delta)?.coerceIn(0, positionAndDurationState.value.second)
                    } else {
                        null
                    }
                },
                onDragEnd = {
                    scrubbingPosition = null
                },
                color = colorPalette().accent,
                backgroundColor = if (transparentbar) Color.Transparent else colorPalette().textSecondary,
                shape = RoundedCornerShape(atelierShapes().artworkSmall),
                barHeight = 1.dp,
                scrubberRadius = 4.dp
            )


        if (playerTimelineType == PlayerTimelineType.Wavy) {
            SeekBarSinusoidalWave(
                value = scrubbingPosition ?: positionAndDurationState.value.first,
                minimumValue = 0,
                maximumValue = durationState.value,
                onDragStart = {
                    scrubbingPosition = it
                },
                onDrag = { delta ->
                    scrubbingPosition = if (positionAndDurationState.value.second != C.TIME_UNSET) {
                        scrubbingPosition?.plus(delta)?.coerceIn(0, positionAndDurationState.value.second)
                    } else {
                        null
                    }
                },
                onDragEnd = {
                    scrubbingPosition = null
                },
                color = colorPalette().accent,
                backgroundColor = if (transparentbar) Color.Transparent else colorPalette().textSecondary,
            )

        }

        if (playerTimelineType == PlayerTimelineType.FakeAudioBar)
            SeekBarAudioForms(
                value = scrubbingPosition ?: positionAndDurationState.value.first,
                minimumValue = 0,
                maximumValue = durationState.value,
                onDragStart = {
                    scrubbingPosition = it
                },
                onDrag = { delta ->
                    scrubbingPosition = if (positionAndDurationState.value.second != C.TIME_UNSET) {
                        scrubbingPosition?.plus(delta)?.coerceIn(0, positionAndDurationState.value.second)
                    } else {
                        null
                    }
                },
                onDragEnd = {
                    scrubbingPosition = null
                },
                color = colorPalette().accent,
                backgroundColor = if (transparentbar) Color.Transparent else colorPalette().textSecondary,
            )


        if (playerTimelineType == PlayerTimelineType.ColoredBar)
            SeekBarSegmentColored(
                value = scrubbingPosition ?: positionAndDurationState.value.first,
                minimumValue = 0,
                maximumValue = durationState.value,
                onDragStart = {
                    scrubbingPosition = it
                },
                onDrag = { delta ->
                    scrubbingPosition = if (positionAndDurationState.value.second != C.TIME_UNSET) {
                        scrubbingPosition?.plus(delta)?.coerceIn(0, positionAndDurationState.value.second)
                    } else {
                        null
                    }
                },
                onDragEnd = {
                    scrubbingPosition = null
                },
                color = colorPalette().accent,
                backgroundColor = if (transparentbar) Color.Transparent else colorPalette().textSecondary,
            )
    }

    Spacer(
        modifier = Modifier
            .height(8.dp)
    )


    // fast seek
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(horizontal = if (playerTimelineType != PlayerTimelineType.FakeAudioBar) 20.dp else 15.dp)
            .fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .clickable(
                    enabled = seekWithTap,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(false),
                    onClick = {
                        val skippedPosition = seekTimeWithTap.milliseconds
                        Timber.d("UnifiedGetSeekbar fast seek position ${positionAndDurationState.value.first} skippedPosition $skippedPosition")
                        onSeekTo(( positionAndDurationState.value.first - skippedPosition).toFloat())
                    }
                )
        ){
            if (seekWithTap)
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                ){
                    Icon(
                        painter =  painterResource(R.drawable.play),
                        contentDescription = "",
                        tint = colorPalette().text,
                        modifier = Modifier
                            .size(10.dp)
                            .rotate(180f)
                            .offset((5).dp, 0.dp)
                    )
                    Icon(
                        painter =  painterResource(R.drawable.play),
                        contentDescription = "",
                        tint = colorPalette().text,
                        modifier = Modifier
                            .size(10.dp)
                            .rotate(180f)
                    )
                }
            Box{
                BasicText(
                    text = formatAsDuration(positionAndDurationState.value.first),
                    style = AtelierType.caption.copy(color = colorPalette().text),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                BasicText(
                    text = formatAsDuration(positionAndDurationState.value.first),
                    style = AtelierType.caption.copy(color = colorPalette().text).merge(TextStyle(
                        drawStyle = Stroke(width = 1.0f, join = StrokeJoin.Round),
                        color = if (!textoutline) Color.Transparent else if (colorPaletteMode == ColorPaletteMode.Light || (colorPaletteMode == ColorPaletteMode.System && (!isSystemInDarkTheme()))) Color.White.copy(0.5f)
                        else Color.Black)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }


        if (positionAndDurationState.value.second != C.TIME_UNSET) {
            var timeRemaining by remember { mutableIntStateOf( 0 ) }
            timeRemaining = (positionAndDurationState.value.second.toInt() - positionAndDurationState.value.first.toInt())
            var paused by remember { mutableStateOf(false) }

            if (pauseBetweenSongs != PauseBetweenSongs.`0`)
                LaunchedEffect(timeRemaining) {
                    if (
                        timeRemaining.toLong() < 500
                    ) {
                        paused = true
                        onPause()
                        delay(pauseBetweenSongs.number)
                        onPlay()
                        paused = false
                    }
                }

            if (!paused) {

                if (showRemainingSongTime)
                    Box {
                        BasicText(
                            text = "-${formatAsDuration(timeRemaining.toLong())}",
                            style = AtelierType.caption.copy(color = colorPalette().text),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(horizontal = 5.dp)
                        )
                        BasicText(
                            text = "-${formatAsDuration(timeRemaining.toLong())}",
                            style = AtelierType.caption.copy(color = colorPalette().text).merge(TextStyle(
                                drawStyle = Stroke(width = 1.0f, join = StrokeJoin.Round),
                                color = if (!textoutline) Color.Transparent else if (colorPaletteMode == ColorPaletteMode.Light || (colorPaletteMode == ColorPaletteMode.System && (!isSystemInDarkTheme()))) Color.White.copy(0.5f)
                                else Color.Black)),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(horizontal = 5.dp)
                        )

                    } else {
                    /* Image(
                         painter = painterResource(R.drawable.pause),
                         colorFilter = ColorFilter.tint(colorPalette().accent),
                         modifier = Modifier
                             .size(20.dp),
                         contentDescription = "Background Image",
                         contentScale = ContentScale.Fit
                     ) */
                }

                /*
                BasicText(
                    text = "-${formatAsDuration(timeRemaining.toLong())} / ${formatAsDuration(duration)}",
                    style = AtelierType.caption.copy(color = colorPalette().text),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                 */
                //fast seek
                Row(
                    modifier = Modifier
                        .clickable(
                            enabled = seekWithTap,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(false),
                            onClick = {
                                onSeekTo(( positionAndDurationState.value.first + seekTimeWithTap.milliseconds).toFloat())
                            }
                        )
                ){
                    Box{
                        BasicText(
                            text = formatAsDuration(durationState.value),
                            style = AtelierType.caption.copy(color = colorPalette().text),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        BasicText(
                            text = formatAsDuration(durationState.value),
                            style = AtelierType.caption.copy(color = colorPalette().text).merge(
                                TextStyle(
                                    drawStyle = Stroke(width = 1.0f, join = StrokeJoin.Round),
                                    color = if (!textoutline) Color.Transparent else if (colorPaletteMode == ColorPaletteMode.Light || (colorPaletteMode == ColorPaletteMode.System && (!isSystemInDarkTheme()))) Color.White.copy(
                                        0.5f
                                    )
                                    else Color.Black
                                )
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (seekWithTap)
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterVertically)
                        ){
                            Icon(
                                painter =  painterResource(R.drawable.play),
                                contentDescription = "",
                                tint = colorPalette().text,
                                modifier = Modifier
                                    .size(10.dp)
                                    .offset((5).dp, 0.dp)
                            )
                            Icon(
                                painter =  painterResource(R.drawable.play),
                                contentDescription = "",
                                tint = colorPalette().text,
                                modifier = Modifier
                                    .size(10.dp)
                            )
                        }
                }

            }

        }
    }


}