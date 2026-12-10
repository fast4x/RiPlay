package it.fast4x.riplay.plugins.ui

import androidx.compose.runtime.Composable
import it.fast4x.riplay.plugins.PluginProtocol
import it.fast4x.riplay.plugins.model.PluginUiModel

/**
 * Punto di estensione per le righe di impostazione specifiche di un plugin.
 *
 * Volutamente minimale: i plugin "complessi" configurano sé stessi nella loro
 * app, RiPlay mostra solo le impostazioni che deve conoscere (es. la cartella
 * della Music Vault, perché è RiPlay a importarvi i file).
 */
@Composable
fun PluginSpecificSettings(plugin: PluginUiModel) {
    when (plugin.protocol) {
        PluginProtocol.MUSIC_VAULT -> MusicVaultPluginSettings()
        else -> Unit
    }
}
