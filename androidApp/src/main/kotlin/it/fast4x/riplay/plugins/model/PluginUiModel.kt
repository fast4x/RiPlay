package it.fast4x.riplay.plugins.model

import it.fast4x.riplay.plugins.PluginProtocol

/** Come RiPlay raggiunge il service del plugin. */
enum class PluginEntryPoint {
    /** Convenzione attuale: action EXTENSION + meta-data. */
    EXTENSION,

    /** Action legacy del vendor (solo MusicVault v1). */
    LEGACY_MUSICVAULT
}

/** Endpoint dichiarato da un service del plugin. */
data class PluginEndpoint(
    val protocol: PluginProtocol,
    val serviceClassName: String,
    val entryPoint: PluginEntryPoint
)

/** Plugin realmente installato sul dispositivo, rilevato dal PackageManager. */
data class InstalledPlugin(
    val packageName: String,
    val label: String,
    val versionName: String?,
    val versionCode: Long,
    val endpoints: List<PluginEndpoint>,
    /** Identità dichiarata dal plugin in [it.fast4x.riplay.plugins.PluginContract.META_ID]. */
    val metaId: String? = null
) {
    val protocols: Set<PluginProtocol>
        get() = endpoints.mapTo(LinkedHashSet()) { it.protocol }
}

/**
 * Stato di un plugin rispetto alla build in esecuzione.
 *
 * - [AVAILABLE]: protocollo implementato da questa build, plugin gestibile.
 * - [UNAVAILABLE_IN_BUILD]: protocollo noto ma non in questa build (es.
 *   MusicVault in FOSS). La card non viene mostrata.
 * - [NEEDS_APP_UPDATE]: il plugin richiede una versione di RiPlay più recente.
 * - [UNKNOWN_PROTOCOL]: il catalogo è più nuovo dell'app.
 */
enum class PluginAvailability {
    AVAILABLE,
    UNAVAILABLE_IN_BUILD,
    NEEDS_APP_UPDATE,
    UNKNOWN_PROTOCOL
}

/**
 * Vista unica catalogo x installato x abilitato, consumata dalla UI.
 * Contiene dati puri (nessuna dipendenza Android) per essere testabile.
 */
data class PluginUiModel(
    val id: String,
    val name: String,
    val author: String,
    val authorUrl: String?,
    val description: String,
    val protocolId: String,
    val protocol: PluginProtocol?,
    val packageName: String?,
    val repoUrl: String?,
    val iconUrl: String?,
    val catalogVersion: String?,
    val catalogVersionCode: Long?,
    /** URL dell'APK così com'è nel catalogo (può contenere `{version}`). */
    val apkUrl: String? = null,
    /** Checksum obbligatorio per installare: senza, l'installazione è rifiutata. */
    val apkSha256: String? = null,
    val apkSizeBytes: Long? = null,
    val installedVersionName: String?,
    val installedVersionCode: Long?,
    val installed: Boolean,
    val enabled: Boolean,
    val updateAvailable: Boolean,
    val availability: PluginAvailability,
    val inCatalog: Boolean,
    /**
     * Package dichiarato dal catalogo. Può differire da [packageName] quando
     * sul dispositivo è installata una variante (es. `...app.debug`).
     */
    val catalogPackageName: String? = null,
    val endpoints: List<PluginEndpoint> = emptyList()
) {
    /** true solo se questa build può davvero usare/gestire il plugin. */
    val manageable: Boolean
        get() = availability == PluginAvailability.AVAILABLE
}

/** Esito del merge: plugin visibili + quanti sono stati nascosti per build. */
data class PluginMergeResult(
    val plugins: List<PluginUiModel>,
    val hiddenCount: Int
)
