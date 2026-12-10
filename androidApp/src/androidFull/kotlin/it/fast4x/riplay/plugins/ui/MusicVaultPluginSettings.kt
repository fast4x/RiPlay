package it.fast4x.riplay.plugins.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.R
import it.fast4x.riplay.ui.screens.settings.FolderSetting
import kotlinx.coroutines.launch

/**
 * Riga specifica di Music Vault: la cartella in cui RiPlay importa i file
 * consegnati dal plugin. Vive nel flavor `full` perché solo quella build
 * gestisce il protocollo musicvault.
 */
@Composable
fun MusicVaultPluginSettings() {
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val scope = rememberCoroutineScope()

    FolderSetting(
        title = stringResource(R.string.settings_music_vault_folder),
        value = appSettings.musicVaultPath,
        onValueChange = { newPath ->
            scope.launch {
                appSettingsManager.updateSettings { it.copy(musicVaultPath = newPath) }
            }
        },
        storeAsUri = true
    )
}
