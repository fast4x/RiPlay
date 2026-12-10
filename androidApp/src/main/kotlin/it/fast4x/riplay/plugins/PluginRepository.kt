package it.fast4x.riplay.plugins

import android.content.Context
import android.os.Build
import androidx.core.content.edit
import it.fast4x.riplay.BuildConfig
import it.fast4x.riplay.extensions.preferences.preferences
import it.fast4x.riplay.plugins.model.PluginCatalogResponse
import it.fast4x.riplay.plugins.model.PluginManifest
import it.fast4x.riplay.plugins.model.PluginUiModel
import it.fast4x.riplay.utils.CustomHttpClient
import it.fast4x.riplay.utils.JsonManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber

/** Fotografia pronta per la UI. */
data class PluginSnapshot(
    val plugins: List<PluginUiModel> = emptyList(),
    /** Plugin in catalogo ma non gestibili da questa build (es. MusicVault in FOSS). */
    val hiddenCount: Int = 0,
    /** true se il catalogo mostrato viene dalla cache perché il refresh è fallito. */
    val usingCache: Boolean = false,
    val error: String? = null
)

/**
 * Unica porta verso il mondo dei plugin: catalogo remoto (ETag + TTL come i temi),
 * discovery dei package installati e merge.
 */
class PluginRepository(
    private val context: Context,
    private val discovery: PluginDiscovery = DefaultPluginDiscovery,
    private val client: OkHttpClient = CustomHttpClient.okHttpClient,
    private val clock: () -> Long = System::currentTimeMillis
) {

    @Volatile
    private var memoryCatalog: List<PluginManifest>? = null

    suspend fun load(
        enabledIds: Set<String>,
        force: Boolean = false
    ): PluginSnapshot = withContext(Dispatchers.IO) {
        val catalogResult = runCatching { loadCatalog(force) }
        val catalog = catalogResult.getOrNull() ?: cachedCatalog()

        val installed = runCatching { discovery.scan(context) }
            .onFailure { Timber.e(it, "PluginRepository: discovery failed") }
            .getOrDefault(emptyList())

        val merged = PluginMerger.merge(
            catalog = catalog,
            installed = installed,
            enabledIds = enabledIds,
            availableProtocols = availablePluginProtocols,
            appVersionCode = BuildConfig.VERSION_CODE,
            androidSdk = Build.VERSION.SDK_INT
        )

        PluginSnapshot(
            plugins = merged.plugins,
            hiddenCount = merged.hiddenCount,
            usingCache = catalogResult.isFailure,
            error = catalogResult.exceptionOrNull()?.message
        ).also { snapshot ->
            // Diagnostica: se un plugin compare due volte, qui si vede subito
            // quale package è stato rilevato e se è stato agganciato al catalogo.
            Timber.d(
                "PluginRepository: " + snapshot.plugins.joinToString { plugin ->
                    "${plugin.id}[${plugin.packageName}] installed=${plugin.installed} " +
                        "enabled=${plugin.enabled} v=${plugin.installedVersionCode}"
                } + " hidden=${snapshot.hiddenCount}"
            )
        }
    }

    /** Forza la ri-scoperta dopo install/update/uninstall. */
    fun refreshInstalled() = discovery.invalidate()

    fun openPluginApp(packageName: String): Boolean =
        discovery.openPluginApp(context, packageName)

    private fun loadCatalog(force: Boolean): List<PluginManifest> {
        val prefs = context.preferences
        val nowMs = clock()
        val cachedJson = prefs.getString(PREF_CATALOG_JSON, null)
        val lastSync = prefs.getLong(PREF_LAST_SYNC, 0L)

        if (!force && cachedJson != null && nowMs - lastSync in 0 until SYNC_TTL_MS) {
            return decode(cachedJson)
        }

        val fetch = fetch(prefs.getString(PREF_ETAG, null))
        if (fetch.notModified) {
            val catalog = cachedJson?.let(::decode) ?: emptyList()
            memoryCatalog = catalog
            prefs.edit { putLong(PREF_LAST_SYNC, nowMs) }
            return catalog
        }

        val body = fetch.body
            ?: throw IllegalStateException("Empty response from the plugin catalog")
        val catalog = decode(body)
        memoryCatalog = catalog

        prefs.edit {
            putString(PREF_CATALOG_JSON, body)
            putLong(PREF_LAST_SYNC, nowMs)
            if (fetch.etag.isNullOrBlank()) remove(PREF_ETAG) else putString(PREF_ETAG, fetch.etag)
        }
        return catalog
    }

    private fun cachedCatalog(): List<PluginManifest> {
        memoryCatalog?.let { return it }
        val json = context.preferences.getString(PREF_CATALOG_JSON, null) ?: return emptyList()
        return runCatching { decode(json) }
            .onFailure { Timber.w(it, "PluginRepository: cached catalog is unreadable") }
            .getOrDefault(emptyList())
    }

    private fun decode(json: String): List<PluginManifest> {
        val response = JsonManager.decodeFromString<PluginCatalogResponse>(json)
        response.requireSupportedSchema()
        return response.plugins
    }

    private fun fetch(etag: String?): CatalogFetch {
        val request = Request.Builder()
            .url(REMOTE_CATALOG_URL)
            .apply { if (!etag.isNullOrBlank()) header("If-None-Match", etag) }
            .build()

        client.newCall(request).execute().use { response ->
            return when {
                response.code == HTTP_NOT_MODIFIED -> CatalogFetch(null, etag, notModified = true)
                response.isSuccessful -> CatalogFetch(
                    body = response.body.string(),
                    etag = response.header("ETag"),
                    notModified = false
                )
                else -> throw IllegalStateException(
                    "HTTP ${response.code} from the plugin catalog"
                )
            }
        }
    }

    private data class CatalogFetch(
        val body: String?,
        val etag: String?,
        val notModified: Boolean
    )

    companion object {
        private const val REMOTE_CATALOG_URL =
            "https://fast4x.github.io/RiPlay/plugins/index.json"

        // Stessa politica dei temi: cache 6 ore + ETag.
        private const val PREF_CATALOG_JSON = "plugins_catalog_json"
        private const val PREF_LAST_SYNC = "plugins_catalog_last_sync"
        private const val PREF_ETAG = "plugins_catalog_etag"
        private const val SYNC_TTL_MS = 6 * 60 * 60 * 1000L
        private const val HTTP_NOT_MODIFIED = 304
    }
}
