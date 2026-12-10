package it.fast4x.riplay.plugins

/**
 * Protocolli realmente implementati dalla build `foss`.
 *
 * Oggi nessuno: Music Vault è escluso da questa build e i protocolli futuri
 * vanno aggiunti qui quando arriva la loro integrazione. La tab Plugin esiste
 * comunque e mostrerà i plugin dei protocolli dichiarati in questo set.
 */
internal val availablePluginProtocols: Set<PluginProtocol> = emptySet()

/**
 * Capability di gestione della build `foss`: nessuna installazione APK in-app
 * (REQUEST_INSTALL_PACKAGES non è dichiarato). Restano disponibili apertura,
 * abilitazione e rimozione dei plugin già installati.
 */
internal val pluginManagementPolicy: PluginManagementPolicy = object : PluginManagementPolicy {
    override val canInstallAndUpdate: Boolean = false
    override val canUninstall: Boolean = true
    override val canOpenPluginApp: Boolean = true
}
