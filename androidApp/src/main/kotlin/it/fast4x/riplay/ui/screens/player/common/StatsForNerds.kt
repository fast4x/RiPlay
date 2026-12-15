package it.fast4x.riplay.ui.screens.player.common

import android.annotation.SuppressLint
import android.os.Build
import android.text.format.Formatter
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import it.fast4x.androidyoutubeplayer.core.player.PlayerConstants
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.LocalPlayerServiceState
import it.fast4x.riplay.R
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Format
import it.fast4x.riplay.enums.PlayerBackgroundColors
import it.fast4x.riplay.enums.PlayerType
import it.fast4x.riplay.services.playback.ActiveEngine
import it.fast4x.riplay.ui.styling.color
import it.fast4x.riplay.ui.styling.medium
import it.fast4x.riplay.ui.styling.onOverlay
import it.fast4x.riplay.ui.styling.overlay
import it.fast4x.riplay.utils.LOCAL_KEY_PREFIX
import it.fast4x.riplay.utils.WEBDAV_KEY_PREFIX
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.isLandscape
import it.fast4x.riplay.utils.isLocal
import it.fast4x.riplay.utils.isMusicVault
import it.fast4x.riplay.utils.isWebDav
import it.fast4x.riplay.utils.typography
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
@RequiresApi(Build.VERSION_CODES.ECLAIR)
@SuppressLint("LongLogTag")
@UnstableApi
@Composable
fun StatsForNerds(
    mediaId: String,
    isDisplayed: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    AnimatedVisibility(
        visible = isDisplayed,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        val appearanceSettingsManager = LocalAppearanceSettingsManager.current
        val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value
        val appSettings = LocalAppSettingsManager.current.activeSettings.collectAsStateWithLifecycle().value

        var format by remember {
            mutableStateOf<Format?>(null)
        }
        val showThumbnail = appearanceSettings.showThumbnail
        val statsForNerds = appearanceSettings.statsfornerds
        val playerType = appearanceSettings.playerType
        val transparentBackgroundActionBarPlayer = appearanceSettings.transparentBackgroundActionBarPlayer
        val blackgradient = appearanceSettings.blackgradient
        val playerBackgroundColors = appearanceSettings.playerBackgroundColors

        var statsfornerdsfull by rememberSaveable { mutableStateOf(false) }
        val rotationAngle by animateFloatAsState(
            targetValue = if (statsfornerdsfull) 180f else 0f,
            animationSpec = tween(durationMillis = 500)
        )

        LaunchedEffect(mediaId) {
            Database.format(mediaId).distinctUntilChanged().collectLatest { currentFormat ->
                format = currentFormat
            }
        }

        val binder = LocalPlayerServiceBinder.current
        val player = binder?.hybridPlayer
        val activeEngine = if (player != null)
            player.activeEngineFlow.collectAsStateWithLifecycle().value
        else ActiveEngine.EXOPLAYER
        val youtubePlaybackQuality = if (binder != null)
            binder.youtubePlaybackQuality.collectAsStateWithLifecycle().value
        else PlayerConstants.PlaybackQuality.UNKNOWN
        val youtubeBufferedFraction = if (binder != null)
            binder.youtubePlayerBufferedFraction.collectAsStateWithLifecycle().value
        else 0f
        val exoSourceFormat = if (binder != null)
            binder.exoSourceAudioFormat.collectAsStateWithLifecycle().value
        else null
        val currentMediaItem = LocalPlayerServiceState.current.mediaInfo?.mediaItem

        val isYoutubeSource = activeEngine == ActiveEngine.YOUTUBE
        val source = resolveStatsSource(
            isYoutube = isYoutubeSource,
            isWebDav = currentMediaItem?.isWebDav == true,
            isMusicVault = currentMediaItem?.isMusicVault == true,
            isLocal = currentMediaItem?.isLocal == true,
            mediaId = mediaId,
            webDavKeyPrefix = WEBDAV_KEY_PREFIX,
            localKeyPrefix = LOCAL_KEY_PREFIX,
        )
        val isLocalFileSource = source == StatsSource.LOCAL_FILE || source == StatsSource.MUSIC_VAULT
        val locationUri = currentMediaItem?.localConfiguration?.uri?.toString()
            ?: mediaId.takeIf {
                it.startsWith("http") || it.startsWith("webdav:") || it.startsWith("file:")
            }

        val unknown = stringResource(R.string.audio_quality_format_unknown)
        val channelMono = stringResource(R.string.stats_channel_mono)
        val channelStereo = stringResource(R.string.stats_channel_stereo)
        val channelFormat = stringResource(R.string.stats_channel_format)

        val input = StatsInput(
            mediaId = mediaId,
            source = source,
            youtubeQuality = youtubePlaybackQuality,
            youtubeBufferedFraction = youtubeBufferedFraction,
            preferredQuality = appSettings.youtubeVideoQuality.displayName,
            mediaMimeType = format?.mimeType,
            sourceMimeType = exoSourceFormat?.mimeType,
            bitrate = exoSourceFormat?.bitrate?.takeIf { it > 0 }?.toLong()
                ?: format?.bitrate?.takeIf { it > 0 },
            sizeBytes = if (isLocalFileSource) format?.contentLength?.takeIf { it > 0 } else null,
            itag = format?.itag,
            loudnessDb = format?.loudnessDb,
            sampleRate = exoSourceFormat?.sampleRate,
            channelCount = exoSourceFormat?.channelCount,
            isHiRes = exoSourceFormat?.isHiRes == true,
            location = locationUri,
        )
        val content = buildStatsContent(
            input = input,
            unknown = unknown,
            hiResLabel = stringResource(R.string.stats_hi_res),
            formatFileSize = { Formatter.formatShortFileSize(context, it) },
            formatChannels = { count ->
                when (count) {
                    1 -> channelMono
                    2 -> channelStereo
                    else -> channelFormat.format(count)
                }
            },
        )


        if (showThumbnail && (!statsForNerds || playerType == PlayerType.Essential)) {
            StatsOverlay(
                content = content,
                onDismiss = onDismiss,
                modifier = modifier,
            )
        }

        if (statsForNerds && (!showThumbnail || playerType == PlayerType.Modern)) {
            val statsBackgroundAlpha = if (
                transparentBackgroundActionBarPlayer ||
                ((playerBackgroundColors == PlayerBackgroundColors.CoverColorGradient) ||
                    (playerBackgroundColors == PlayerBackgroundColors.ThemeColorGradient)) && blackgradient
            ) 0.0f else 0.7f
            val detailScrollState = rememberScrollState()

            Column {
                StatsCompactBar(
                    content = content,
                    backgroundAlpha = statsBackgroundAlpha,
                    isExpanded = statsfornerdsfull,
                    rotationAngle = rotationAngle,
                    onToggle = { statsfornerdsfull = !statsfornerdsfull },
                    modifier = modifier,
                )
                AnimatedVisibility(visible = statsfornerdsfull) {
                    StatsDetailList(
                        content = content,
                        backgroundAlpha = statsBackgroundAlpha,
                        scrollState = detailScrollState,
                        modifier = modifier,
                    )
                }
            }
        }
    }
}


@Composable
private fun StatsOverlay(
    content: StatsContent,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val overlayColor = colorPalette().onOverlay
    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onDismiss() })
            }
            .background(colorPalette().overlay)
            .fillMaxSize()
    ) {
        SelectionContainer(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(all = 16.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(horizontalAlignment = Alignment.End) {
                    for (item in content.detailItems) {
                        BasicText(
                            text = statsFieldLabel(item.field),
                            style = typography().xs.medium.color(overlayColor)
                        )
                    }
                }
                Column {
                    for (item in content.detailItems) {
                        BasicText(
                            text = statsItemValue(item, content),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = typography().xs.medium.color(overlayColor)
                                .copy(fontFamily = FontFamily.Monospace)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsCompactBar(
    content: StatsContent,
    backgroundAlpha: Float,
    isExpanded: Boolean,
    rotationAngle: Float,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val textColor = colorPalette().text
    val toggleLabel = stringResource(
        if (isExpanded) R.string.stats_hide_details else R.string.stats_show_details
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .background(colorPalette().background2.copy(alpha = backgroundAlpha))
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .fillMaxWidth(if (isLandscape) 0.8f else 1f)
    ) {
        SelectionContainer(modifier = modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                for (item in content.primaryItems) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp)
                    ) {
                        BasicText(
                            text = statsItemValue(item, content),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = typography().xs.medium.color(textColor)
                                .copy(fontFamily = FontFamily.Monospace)
                        )
                        BasicText(
                            text = statsFieldLabel(item.field),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = typography().xxs.color(textColor.copy(alpha = 0.7f))
                        )
                    }
                }
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .weight(0.3f)
                .height(44.dp)
                .clickable(
                    role = Role.Button,
                    onClickLabel = toggleLabel,
                    onClick = onToggle,
                )
                .semantics {
                    contentDescription = toggleLabel
                }
        ) {
            Image(
                painter = painterResource(R.drawable.chevron_up),
                contentDescription = null,
                colorFilter = ColorFilter.tint(textColor),
                modifier = Modifier
                    .size(18.dp)
                    .rotate(rotationAngle)
            )
        }
    }
}


@Composable
private fun StatsDetailList(
    content: StatsContent,
    backgroundAlpha: Float,
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
) {
    val textColor = colorPalette().text
    SelectionContainer {
        Column(
            modifier = modifier
                .background(colorPalette().background2.copy(alpha = backgroundAlpha))
                .fillMaxWidth(if (isLandscape) 0.8f else 1f)
                .heightIn(max = if (isLandscape) 132.dp else 208.dp)
                .verticalScroll(scrollState)
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            for (rowItems in content.detailItems.chunked(2)) {
                Row(
                    verticalAlignment = Alignment.Top,
                    modifier = modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    for (item in rowItems) {
                        Column(
                            modifier = modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                        ) {
                            BasicText(
                                text = statsFieldLabel(item.field),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = typography().xxs.color(textColor.copy(alpha = 0.7f))
                            )
                            BasicText(
                                text = statsItemValue(item, content),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = typography().xs.medium.color(textColor)
                                    .copy(fontFamily = FontFamily.Monospace)
                            )
                        }
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun statsSourceLabel(source: StatsSource): String = when (source) {
    StatsSource.ONLINE -> stringResource(R.string.stats_source_online)
    StatsSource.LOCAL_FILE -> stringResource(R.string.stats_source_local_file)
    StatsSource.MUSIC_VAULT -> stringResource(R.string.settings_music_vault_title)
    StatsSource.WEBDAV -> stringResource(R.string.webdav)
    StatsSource.DIRECT_URL -> stringResource(R.string.stats_source_direct_url)
}

@Composable
private fun statsFieldLabel(field: StatsField): String = when (field) {
    StatsField.ID -> stringResource(R.string.id)
    StatsField.SOURCE -> stringResource(R.string.stats_source)
    StatsField.QUALITY -> stringResource(R.string.quality)
    StatsField.PREFERRED_QUALITY -> stringResource(R.string.stats_preferred_quality)
    StatsField.BUFFERED -> stringResource(R.string.stats_buffered)
    StatsField.LOUDNESS -> stringResource(R.string.loudness)
    StatsField.FORMAT -> stringResource(R.string.stats_format)
    StatsField.BITRATE -> stringResource(R.string.bitrate)
    StatsField.SIZE -> stringResource(R.string.size)
    StatsField.ITAG -> stringResource(R.string.itag)
    StatsField.AUDIO -> stringResource(R.string.stats_audio)
    StatsField.LOCATION -> stringResource(R.string.stats_location)
}

@Composable
private fun statsItemValue(item: StatsItem, content: StatsContent): String =
    if (item.field == StatsField.SOURCE) statsSourceLabel(content.source) else item.value

