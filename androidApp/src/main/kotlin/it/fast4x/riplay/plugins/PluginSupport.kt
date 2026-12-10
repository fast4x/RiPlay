package it.fast4x.riplay.plugins

/**
 * true se la build corrente include l'integrazione di [protocol].
 *
 * Sostituisce i controlli `BuildConfig.FLAVOR == "full"` sparsi nel codice:
 * la capacità è legata al protocollo, non al nome del flavor.
 */
fun isProtocolSupported(protocol: PluginProtocol): Boolean =
    protocol in availablePluginProtocols

/** true se questa build può gestire Music Vault (full). */
fun isMusicVaultFeatureAvailable(): Boolean =
    isProtocolSupported(PluginProtocol.MUSIC_VAULT)
