package it.fast4x.riplay.ui.screens.player.unified

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.R
import it.fast4x.riplay.services.playback.common.PlaybackState
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.typography
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.enums.PlayerControlsType
import it.fast4x.riplay.services.playback.common.PlayerState
import it.fast4x.riplay.ui.components.themed.PlaybackParamsDialog
import it.fast4x.riplay.ui.screens.player.unified.components.controls.UnifiedControlsEssential
import it.fast4x.riplay.ui.screens.player.unified.components.controls.UnifiedControlsModern
import kotlinx.coroutines.launch
import kotlinx.serialization.ExperimentalSerializationApi

@OptIn(ExperimentalSerializationApi::class)
@UnstableApi
@Composable
fun UnifiedGetControls(
    likedAt: Long?,
    onBlurScaleChange: (Float) -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onSeekTo: (Float) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleRepeatMode: () -> Unit,
    onToggleShuffleMode: () -> Unit,
    playerState: PlayerState,
) {
    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val playerControlsType = appearanceSettings.playerControlsType
    val playerPlayButtonType = appearanceSettings.playerPlayButtonType

    val playbackSpeed = appSettings.playbackSpeed
    val scope = rememberCoroutineScope()

    var showSpeedPlayerDialog by rememberSaveable {
        mutableStateOf(false)
    }

    if (showSpeedPlayerDialog) {
        PlaybackParamsDialog(
            onDismiss = { showSpeedPlayerDialog = false },
        )
    }

    val binder = LocalPlayerServiceBinder.current
    Column(modifier = Modifier.fillMaxWidth()) {

    // Errore visibile: YouTube ha bloccato lo stream di questa sessione e la recovery e' esaurita.
    if (playerState.playbackState == PlaybackState.ERROR && playerState.errorMessage != null) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colorPalette().background2.copy(0.95f))
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            BasicText(
                text = playerState.errorMessage,
                style = typography().xs.copy(color = colorPalette().text),
                modifier = Modifier.weight(1f)
            )
            BasicText(
                text = stringResource(R.string.youtube_stream_blocked_retry),
                style = typography().xs.copy(color = colorPalette().accent),
                modifier = Modifier
                    .padding(start = 12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { binder?.retryAfterStreamBlocked() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
        modifier = Modifier
            .fillMaxWidth()
    ) {

        if (playerControlsType == PlayerControlsType.Essential)
            UnifiedControlsEssential(
                playbackSpeed = playbackSpeed,
                likedAt = likedAt,
                playerPlayButtonType = playerPlayButtonType,
                onShowSpeedPlayerDialog = { showSpeedPlayerDialog = true },
                onPlay = onPlay,
                onPause = onPause,
                onSeekTo = onSeekTo,
                onNext = onNext,
                onPrevious = onPrevious,
                onToggleShuffleMode = onToggleShuffleMode,
                playerState = playerState
            )

        if (playerControlsType == PlayerControlsType.Modern)
            UnifiedControlsModern(
                playbackSpeed = playbackSpeed,
                playerPlayButtonType = playerPlayButtonType,
                onShowSpeedPlayerDialog = { showSpeedPlayerDialog = true },
                onPlay = onPlay,
                onPause = onPause,
                onNext = onNext,
                onPrevious = onPrevious,
                playerState = playerState
            )
    }
    } // Column
}
