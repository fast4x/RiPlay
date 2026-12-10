package it.fast4x.riplay.plugins

/**
 * Protocolli realmente implementati dalla build `full`.
 *
 * Aggiungere qui un protocollo solo quando esiste il codice che lo gestisce:
 * la discovery scansiona le action di questi protocolli e nient'altro.
 */
internal val availablePluginProtocols: Set<PluginProtocol> = setOf(
    PluginProtocol.MUSIC_VAULT
)

/**
 * Capability di gestione della build `full`: il manifest dichiara
 * REQUEST_INSTALL_PACKAGES, quindi può scaricare e installare APK di plugin.
 */
internal val pluginManagementPolicy: PluginManagementPolicy = object : PluginManagementPolicy {
    override val canInstallAndUpdate: Boolean = true
    override val canUninstall: Boolean = true
    override val canOpenPluginApp: Boolean = true
}
