package it.fast4x.riplay.musicvault

import android.content.Context
import it.fast4x.riplay.MainApplication
import it.fast4x.riplay.extensions.appsettings.models.isPluginEnabled
import it.fast4x.riplay.plugins.PluginProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber


/**
 * Music Vault con delega al plugin esterno (protocollo "MusicVault") se installato.
 */
fun initializeMusicVault(coroutineScope: CoroutineScope, context: Context) {
    // Lo snapshot dei brani completati serve sempre alla riproduzione locale,
    // anche se il plugin viene disabilitato in un secondo momento.
    MusicVaultRepository.startObserving(coroutineScope)

    coroutineScope.launch(Dispatchers.IO) {
        val settings = (context as? MainApplication)?.appSettingsManager?.activeSettings?.value
        if (settings == null || !settings.isPluginEnabled(PluginProtocol.MUSIC_VAULT.id)) {
            Timber.d("MusicVault disabilitato: skip rilevamento plugin")
            return@launch
        }

        val plugins = VaultPluginClient.discoverPlugins(context)
        if (plugins.isEmpty()) {
            Timber.w("MusicVault: nessuna app MusicVault compatibile installata")
        } else {
            Timber.i("MusicVault plugin disponibili: ${plugins.joinToString { "${it.label} (${it.packageName})" }}")
        }
    }
}

/** true se sul dispositivo esiste un plugin compatibile con il protocollo. */
fun isMusicVaultPluginAvailable(context: Context): Boolean =
    VaultPluginClient.isPluginAvailable(context)
