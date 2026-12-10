package it.fast4x.riplay.plugins.model

/** Stato transitorio di installazione/rimozione di un plugin, per la UI. */
sealed interface PluginInstallState {
    data object Idle : PluginInstallState

    /** Download in corso; `progress` è null se il server non dichiara la dimensione. */
    data class Downloading(val progress: Float?) : PluginInstallState

    /** Installer/dialogo di sistema aperto: si aspetta il ritorno in app. */
    data object WaitingForUser : PluginInstallState

    data class Failed(val reason: String) : PluginInstallState
}
