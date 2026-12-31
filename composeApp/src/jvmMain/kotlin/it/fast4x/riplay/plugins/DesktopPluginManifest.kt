package it.fast4x.riplay.plugins

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Versione di catalogo supportata dal plugin manager desktop. */
const val DESKTOP_SUPPORTED_CATALOG_SCHEMA_VERSION = 1

/** Protocolli plugin disponibili sul desktop. */
object DesktopPluginProtocols {
    const val MUSIC_VAULT = "musicvault"

    val available: Set<String> = setOf(MUSIC_VAULT)

    fun supports(protocol: String, protocolVersion: Int): Boolean = when (protocol) {
        MUSIC_VAULT -> protocolVersion in 1..1
        else -> false
    }
}

/**
 * Manifest di un plugin desktop.
 *
 * Lo stesso modello descrive:
 *  - il `plugin.json` locale dentro `~/.riplay/plugins/<id>/plugin.json`
 *    (campi `script`/`executable`/`interpreter`/`args`/`engine`);
 *  - una voce di catalogo remoto (`docs/plugins/index.json`), con il blocco
 *    opzionale `desktop` contenente gli artefatti per Windows/Linux/macOS.
 *
 * I campi Android-only del catalogo (`package`, `apk`, `minAndroidSdk`, ...)
 * vengono ignorati senza errori.
 */
@Serializable
data class DesktopPluginManifest(
    val schemaVersion: Int = DESKTOP_SUPPORTED_CATALOG_SCHEMA_VERSION,
    val id: String,
    val name: String,
    val author: String = "",
    @SerialName("author_url") val authorUrl: String? = null,
    val description: String = "",
    val tags: List<String> = emptyList(),
    @SerialName("icon_url") val iconUrl: String? = null,
    val protocol: String,
    val protocolVersion: Int = 1,
    val version: String? = null,
    val versionCode: Long? = null,
    @SerialName("repo_url") val repoUrl: String = "",
    // Solo manifest locale:
    val script: String? = null,
    val executable: String? = null,
    val interpreter: String? = null,
    val engine: String? = null,
    val args: List<String> = emptyList(),
    // Solo catalogo remoto: chiave piattaforma ("windows"/"linux"/"macos").
    val desktop: Map<String, DesktopPluginArtifact> = emptyMap()
)

@Serializable
data class DesktopPluginArtifact(
    val url: String,
    val sha256: String? = null,
    val sizeBytes: Long? = null
)

@Serializable
data class DesktopPluginCatalogResponse(
    val schemaVersion: Int? = null,
    val generatedAt: String? = null,
    val plugins: List<DesktopPluginManifest> = emptyList()
)

/** Plugin desktop rilevato in `~/.riplay/plugins`. */
data class DesktopInstalledPlugin(
    val manifest: DesktopPluginManifest,
    val directory: java.io.File,
    val command: List<String>?,
    val error: String?
) {
    val id: String get() = manifest.id
    val runnable: Boolean get() = command != null && error == null
}

object DesktopPluginManifestCodec {
    val json: kotlinx.serialization.json.Json = kotlinx.serialization.json.Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val ID_RE = Regex("^[a-z0-9][a-z0-9._-]{2,63}$")

    fun isValidId(id: String): Boolean = ID_RE.matches(id)

    fun parse(text: String): DesktopPluginManifest = json.decodeFromString(text)
}
