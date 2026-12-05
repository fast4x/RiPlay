package it.fast4x.riplay.ui.screens.settings

import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.R
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.extensions.appviewmodel.rememberIsNetworkConnected
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.utils.YouTubeSyncQueue
import it.fast4x.riplay.utils.colorPalette
import kotlinx.coroutines.launch

/**
 * Sezione impostazioni che mostra lo stato della coda di sincronizzazione
 * YouTube Music (like, artisti, album, playlist) e permette di forzare un
 * nuovo tentativo o di svuotarla.
 *
 * Va mostrata solo quando l'utente è loggato e la sincronizzazione è attiva.
 */
@Composable
fun YouTubeSyncQueueSettings() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isNetworkConnected = rememberIsNetworkConnected()

    val dao = remember { Database.youtubeSyncOperationDao() }
    val appSettings = LocalAppSettingsManager.current.activeSettings
        .collectAsStateWithLifecycle().value
    val ownerKey = YouTubeSyncQueue.ownerKeyFor(appSettings)
    val countFlow = remember(dao, ownerKey) { dao.countForOwner(ownerKey) }
    val latestFlow = remember(dao, ownerKey) { dao.observeLatestForOwner(ownerKey) }

    val pendingCount by countFlow.collectAsStateWithLifecycle(initialValue = 0)
    val latestOperation by latestFlow.collectAsStateWithLifecycle(initialValue = null)
    val isProcessing by YouTubeSyncQueue.isProcessing.collectAsStateWithLifecycle()

    val lastError = latestOperation?.lastError?.takeIf { it.isNotBlank() }

    val statusText = when {
        isProcessing -> stringResource(R.string.yt_sync_in_progress)
        pendingCount == 0 -> stringResource(R.string.yt_sync_queue_empty)
        else -> stringResource(R.string.yt_sync_queue_pending, pendingCount)
    }

    SettingsEntry(
        title = stringResource(R.string.yt_sync_queue_title),
        titleSecondary = statusText,
        text = lastError
            ?.let { stringResource(R.string.yt_sync_queue_last_error, it.take(180)) }
            ?: stringResource(R.string.yt_sync_queue_description),
        onClick = {},
        icon = R.drawable.sync,
        showChevron = false,
        showDivider = true,
        trailingContent = if (isProcessing) {
            {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
            }
        } else null,
    )

    SettingsGroupDivider()

    ButtonBarSettingEntry(
        title = stringResource(R.string.yt_sync_now),
        text = stringResource(R.string.yt_sync_now_description),
        icon = R.drawable.sync,
        iconColor = colorPalette().text,
        isEnabled = pendingCount > 0 && isNetworkConnected && !isProcessing,
        onClick = {
            if (!isNetworkConnected) {
                SmartMessage(
                    context.resources.getString(R.string.yt_sync_offline),
                    context = context
                )
            } else {
                coroutineScope.launch { YouTubeSyncQueue.process() }
            }
        }
    )

    SettingsGroupDivider()

    ButtonBarSettingEntry(
        title = stringResource(R.string.yt_sync_clear_queue),
        text = stringResource(R.string.yt_sync_clear_queue_description),
        icon = R.drawable.trash,
        iconColor = colorPalette().red,
        isEnabled = pendingCount > 0 && !isProcessing,
        onClick = {
            coroutineScope.launch {
                YouTubeSyncQueue.clearCurrentOwnerQueue()
                SmartMessage(
                    context.resources.getString(R.string.yt_sync_clear_done),
                    context = context
                )
            }
        }
    )
}
