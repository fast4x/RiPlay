package it.fast4x.riplay.plugins

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Catalogo remoto dei plugin per il desktop.
 *
 * Usa lo stesso `index.json` di Android: le voci senza blocco `desktop`
 * (o senza artefatto per la piattaforma corrente) restano visibili ma non
 * installabili dal catalogo; l'installazione locale (cartella/ZIP) resta
 * comunque disponibile.
 */
object DesktopPluginCatalog {

    private const val REMOTE_CATALOG_URL = "https://fast4x.github.io/RiPlay/plugins/index.json"
    private const val SYNC_TTL_MS = 6 * 60 * 60 * 1000L

    data class Snapshot(
        val plugins: List<DesktopPluginManifest> = emptyList(),
        val usingCache: Boolean = false,
        val error: String? = null
    )

    private val json get() = DesktopPluginManifestCodec.json

    private fun cacheFile(): File =
        File(System.getProperty("user.home"), ".riplay").resolve("plugins-catalog.json")

    fun currentPlatformKey(): String {
        val os = System.getProperty("os.name").lowercase()
        return when {
            os.contains("win") -> "windows"
            os.contains("mac") || os.contains("darwin") -> "macos"
            else -> "linux"
        }
    }

    fun artifactFor(manifest: DesktopPluginManifest): DesktopPluginArtifact? =
        manifest.desktop[currentPlatformKey()]

    suspend fun load(force: Boolean = false): Snapshot = withContext(Dispatchers.IO) {
        val cache = cacheFile()
        val fresh = cache.isFile && System.currentTimeMillis() - cache.lastModified() < SYNC_TTL_MS
        if (!force && fresh) {
            val cached = runCatching { decode(cache.readText(Charsets.UTF_8)) }.getOrNull()
            if (cached != null) return@withContext Snapshot(plugins = cached, usingCache = true)
        }
        val fallback = runCatching {
            if (cache.isFile) decode(cache.readText(Charsets.UTF_8)) else null
        }.getOrNull()

        val fetched = runCatching { fetch() }
        fetched.fold(
            onSuccess = { (body, manifests) ->
                runCatching {
                    cache.parentFile?.mkdirs()
                    cache.writeText(body, Charsets.UTF_8)
                }
                Snapshot(plugins = manifests, usingCache = false)
            },
            onFailure = { error ->
                Snapshot(
                    plugins = fallback.orEmpty(),
                    usingCache = fallback != null,
                    error = error.message ?: error.javaClass.simpleName
                )
            }
        )
    }

    private fun fetch(): Pair<String, List<DesktopPluginManifest>> {
        val connection = (URL(REMOTE_CATALOG_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "RiPlay-Desktop")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code dal catalogo plugin")
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return body to decode(body)
        } finally {
            connection.disconnect()
        }
    }

    private fun decode(body: String): List<DesktopPluginManifest> {
        val response = json.decodeFromString<DesktopPluginCatalogResponse>(body)
        response.schemaVersion?.let { version ->
            require(version <= DESKTOP_SUPPORTED_CATALOG_SCHEMA_VERSION) {
                "schemaVersion catalogo non supportato: $version"
            }
        }
        return response.plugins
    }
}
