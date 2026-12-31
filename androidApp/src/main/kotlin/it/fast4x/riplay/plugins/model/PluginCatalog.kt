package it.fast4x.riplay.plugins.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Versione di catalogo che questa build sa leggere. */
const val SUPPORTED_CATALOG_SCHEMA_VERSION = 1

/**
 * Risposta di `https://fast4x.github.io/RiPlay/plugins/index.json`.
 * I campi sconosciuti sono ignorati: un catalogo più nuovo non deve rompere
 * una build precedente.
 */
@Serializable
data class PluginCatalogResponse(
    val schemaVersion: Int? = null,
    val generatedAt: String? = null,
    val plugins: List<PluginManifest> = emptyList()
) {
    /**
     * Fallisce se il catalogo dichiara uno schema più nuovo di quello
     * supportato: meglio non mostrare nulla che interpretare male i dati.
     */
    fun requireSupportedSchema() {
        val version = schemaVersion ?: return
        require(version <= SUPPORTED_CATALOG_SCHEMA_VERSION) {
            "Unsupported plugin catalog schemaVersion: $version"
        }
    }
}

/** Manifest di un plugin (`docs/plugins/<author>/<slug>/plugin.json`). */
@Serializable
data class PluginManifest(
    val schemaVersion: Int = SUPPORTED_CATALOG_SCHEMA_VERSION,
    val id: String,
    val name: String,
    val author: String = "",
    @SerialName("author_url") val authorUrl: String? = null,
    val description: String = "",
    val tags: List<String> = emptyList(),
    @SerialName("icon_url") val iconUrl: String? = null,
    val protocol: String,
    val protocolVersion: Int = 1,
    @SerialName("package") val packageName: String = "",
    val minAndroidSdk: Int = 0,
    val minRiPlayVersionCode: Int = 0,
    val version: String? = null,
    val versionCode: Long? = null,
    @SerialName("repo_url") val repoUrl: String = "",
    val apk: PluginApk? = null
)

@Serializable
data class PluginApk(
    val url: String,
    val sha256: String? = null,
    val sizeBytes: Long? = null
)
