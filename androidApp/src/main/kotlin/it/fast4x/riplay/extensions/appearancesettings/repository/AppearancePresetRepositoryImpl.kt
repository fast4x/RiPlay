package it.fast4x.riplay.extensions.appearancesettings.repository

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.core.content.edit
import androidx.core.net.toUri
import it.fast4x.riplay.R
import it.fast4x.riplay.extensions.appearancesettings.utils.toDto
import it.fast4x.riplay.extensions.preferences.PreferenceKey
import it.fast4x.riplay.extensions.preferences.preferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.AppearancePresetEntity
import it.fast4x.riplay.extensions.appearancesettings.models.AppearancePreset
import it.fast4x.riplay.extensions.appearancesettings.models.AppearancePresetDto
import it.fast4x.riplay.extensions.appearancesettings.models.AppearanceSettings
import it.fast4x.riplay.extensions.appearancesettings.models.PresetSource
import it.fast4x.riplay.extensions.appearancesettings.models.RemoteThemesResponse
import it.fast4x.riplay.extensions.appearancesettings.utils.fromCurrentSettings
import it.fast4x.riplay.extensions.appearancesettings.utils.checksum
import it.fast4x.riplay.extensions.appearancesettings.utils.toDomain
import it.fast4x.riplay.extensions.appearancesettings.utils.toEntity
import it.fast4x.riplay.extensions.appearancesettings.utils.validateChecksum
import it.fast4x.riplay.utils.JsonManager
import it.fast4x.riplay.utils.appContext

class AppearancePresetRepositoryImpl(
    private val context: Context
) : AppearancePresetRepository {

    val dao = Database.appearancePresetDao()

    val user_custom_legacy_preset = "user_custom_legacy_preset"

    override fun getAllPresets(): Flow<List<AppearancePreset>> {
        return dao.getAllPresets().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun getCatalogPresets(): Flow<List<AppearancePreset>> {
        return dao.getCatalogPresets().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun installPreset(id: String) {
        dao.setInstalled(id, true)
    }

    override fun getActivePreset(): Flow<String?> {
        return dao.getActivePreset()
    }

    override fun localPresets(): List<AppearancePreset> = BUILT_IN_PRESETS

    override fun isBuiltInPreset(id: String): Boolean =
        BUILT_IN_PRESETS.any { it.id == id }


    override fun syncRemotePresets(force: Boolean): Flow<Unit> = flow {
        val prefs = context.preferences
        val now = System.currentTimeMillis()
        val lastSync = prefs.getLong(PREF_THEMES_LAST_SYNC, 0L)

        // Cache locale: evita una richiesta di rete a ogni apertura del manager.
        if (!force && lastSync > 0 && now - lastSync < SYNC_TTL_MS) {
            emit(Unit)
            return@flow
        }

        val fetch = withContext(Dispatchers.IO) {
            fetchCatalogWithFallback(prefs.getString(PREF_THEMES_ETAG, null))
        }

        if (fetch.notModified) {
            prefs.edit { putLong(PREF_THEMES_LAST_SYNC, now) }
            emit(Unit)
            return@flow
        }

        val response = JsonManager.decodeFromString<RemoteThemesResponse>(fetch.body ?: "{}")

        response.themes.forEach { dto ->
            // I tema del catalogo non sovrascrivono mai i built-in: quelli sono
            // read-only e versionati dal codice dell'app.
            if (!isBuiltInPreset(dto.id)) {
                // Integrità: se il catalogo dichiara un checksum, deve combaciare
                // con le impostazioni ricevute.
                val expectedChecksum = dto.settings.checksum()
                if (!dto.checksum.isNullOrBlank() && dto.checksum != expectedChecksum) {
                    Timber.w("Theme catalog checksum mismatch for ${dto.id}")
                    return@forEach
                }

                val existing = dao.getPresetById(dto.id)
                val isInstalled = existing?.installed ?: false
                val existingDomain = existing?.toDomain()

                val refreshInstalled = shouldRefreshInstalledTheme(
                    installed = isInstalled,
                    existingVersion = existingDomain?.version,
                    catalogVersion = dto.version
                )

                val resolvedSettings = if (isInstalled && existingDomain != null && !refreshInstalled) {
                    // Un tema installato mantiene le sue impostazioni finché la
                    // versione del catalogo non cambia. Al cambio versione il
                    // tema remoto viene aggiornato ai nuovi default.
                    existingDomain.settings
                } else {
                    dto.settings
                }

                val domainPreset = dto.toDomain().copy(
                    source = PresetSource.REMOTE,
                    installed = isInstalled,
                    settings = resolvedSettings,
                    checksum = null // ricalcolato da toEntity sulle impostazioni effettive
                )

                dao.upsertPreset(domainPreset.toEntity())
            }
        }

        // Un catalogo v2 (anche vuoto) o un index legacy non vuoto è una
        // fotografia completa: i temi remoti assenti non esistono più.
        // Un JSON malformato/vuoto senza schemaVersion non deve cancellare nulla.
        if (response.schemaVersion == 2 || response.themes.isNotEmpty()) {
            pruneMissingRemotePresets(response.themes.mapTo(mutableSetOf()) { it.id })
        }

        prefs.edit {
            putLong(PREF_THEMES_LAST_SYNC, now)
            if (!fetch.etag.isNullOrBlank()) putString(PREF_THEMES_ETAG, fetch.etag)
        }

        emit(Unit)

    }.flowOn(Dispatchers.IO)

    private suspend fun pruneMissingRemotePresets(catalogIds: Set<String>) {
        dao.getRemotePresets().forEach { preset ->
            when (remotePresetAction(preset, catalogIds, isBuiltInPreset(preset.id))) {
                RemotePresetAction.DELETE -> dao.deleteRemotePreset(preset.id)
                RemotePresetAction.KEEP_LOCAL -> dao.upsertPreset(
                    preset.copy(source = PresetSource.IMPORTED.name)
                )
                RemotePresetAction.LEAVE -> Unit
            }
        }
    }

    private fun fetchCatalogWithFallback(etag: String?): CatalogFetch {
        return try {
            // Catalogo v2 (con metadati e manifest per tema).
            fetchCatalog(etag, REMOTE_CATALOG_URL)
        } catch (catalogError: Exception) {
            // Retrocompatibilità con i client/cataloghi precedenti.
            try {
                fetchCatalog(null, REMOTE_INDEX_URL)
            } catch (indexError: Exception) {
                indexError.addSuppressed(catalogError)
                throw indexError
            }
        }
    }

    private fun fetchCatalog(etag: String?, url: String = REMOTE_INDEX_URL): CatalogFetch {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5_000
            readTimeout = 5_000
            requestMethod = "GET"
            if (!etag.isNullOrBlank()) setRequestProperty("If-None-Match", etag)
        }

        return try {
            when (val code = connection.responseCode) {
                HttpURLConnection.HTTP_NOT_MODIFIED -> CatalogFetch(null, etag, true)
                in 200..299 -> {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    CatalogFetch(body, connection.getHeaderField("ETag"), false)
                }
                else -> throw IllegalStateException("HTTP $code dal catalogo temi")
            }
        } finally {
            connection.disconnect()
        }
    }

    private data class CatalogFetch(
        val body: String?,
        val etag: String?,
        val notModified: Boolean
    )

    override suspend fun previewSharedPreset(shareUrl: String): Result<AppearancePreset> =
        runCatching {
            resolveSharedPreset(shareUrl).toDomain()
        }

    override suspend fun loadSharedPreset(shareUrl: String): Result<AppearancePreset> =
        runCatching {
            val dto = resolveSharedPreset(shareUrl)

            // Un tema importato non deve mai sovrascrivere un tema esistente
            // o un built-in: in caso di collisione viene creato un nuovo id.
            var domainPreset = dto.toDomain()
            if (isBuiltInPreset(domainPreset.id) || dao.getPresetById(domainPreset.id) != null) {
                domainPreset = domainPreset.copy(
                    id = UUID.randomUUID().toString(),
                    name = "${domainPreset.name} (Imported)"
                )
            }

            dao.upsertPreset(domainPreset.toEntity())
            domainPreset
        }

    private suspend fun resolveSharedPreset(shareUrl: String): AppearancePresetDto {
        val parsed = shareUrl.toUri()
        val data = encodedQueryParameter(parsed, "data")
        val themeId = encodedQueryParameter(parsed, "id")

        // Supporta: link dati, codici RP1, URL catalogo con ?id=...,
        // e URL diretti a un theme.json pubblicato.
        val dto = when {
            !data.isNullOrBlank() -> decodeSharePayload(data)
            shareUrl.startsWith("RP1:", ignoreCase = true) -> decodeSharePayload(shareUrl.substring(4))
            !themeId.isNullOrBlank() -> loadCatalogTheme(themeId)
            isAllowedThemeUrl(parsed) -> fetchThemeManifest(shareUrl)
            else -> throw IllegalArgumentException("URL non valido o tema non riconosciuto")
        }
        dto.validateChecksum()
        return dto
    }

    private fun encodedQueryParameter(uri: Uri, key: String): String? {
        val query = uri.encodedQuery ?: return null
        return query
            .split("&")
            .firstOrNull { it.substringBefore("=") == key }
            ?.substringAfter("=", "")
            ?.let { Uri.decode(it) }
    }

    private fun decodeSharePayload(encodedData: String): AppearancePresetDto {
        // Retrocompatibilità: i vecchi link erano Base64 standard + JSON
        // non compresso, i nuovi sono Base64 URL-safe + gzip.
        val raw = runCatching {
            Base64.decode(encodedData, Base64.NO_WRAP or Base64.URL_SAFE)
        }.getOrElse {
            Base64.decode(encodedData, Base64.DEFAULT)
        }

        val jsonBytes = if (raw.size >= 2 &&
            raw[0] == 0x1f.toByte() &&
            raw[1] == 0x8b.toByte()
        ) gunzip(raw) else raw

        return JsonManager.decodeFromString(jsonBytes.toString(Charsets.UTF_8))
    }

    private suspend fun loadCatalogTheme(themeId: String): AppearancePresetDto {
        val fetch = withContext(Dispatchers.IO) { fetchCatalogWithFallback(null) }
        val body = fetch.body
            ?: throw IllegalArgumentException("Catalogo temi vuoto")
        val response = JsonManager.decodeFromString<RemoteThemesResponse>(body)
        return response.themes.firstOrNull { it.id == themeId }
            ?: throw IllegalArgumentException("Tema '$themeId' non trovato nel catalogo")
    }

    private suspend fun fetchThemeManifest(url: String): AppearancePresetDto {
        val body = withContext(Dispatchers.IO) { fetchText(url) }
        return JsonManager.decodeFromString(body)
    }

    private fun isAllowedThemeUrl(uri: Uri): Boolean {
        if (uri.scheme != "https") return false
        val host = uri.host ?: return false
        return host == "fast4x.github.io" || host == "raw.githubusercontent.com"
    }

    private fun fetchText(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5_000
            readTimeout = 5_000
            requestMethod = "GET"
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }


    override suspend fun sharePreset(preset: AppearancePreset): Result<String> =
        runCatching {
            // Serializza solo i campi diversi dai default: link molto più corti.
            val json = ShareJson.encodeToString(preset.toDto())
            val encoded = Base64.encodeToString(
                gzip(json.toByteArray(Charsets.UTF_8)),
                Base64.NO_WRAP or Base64.URL_SAFE
            )

            require(encoded.length <= MAX_SHARE_LENGTH) {
                "Tema troppo grande per essere condiviso tramite link"
            }

            "$SHARE_LINK_PREFIX$encoded"
        }

    override suspend fun ensurePresetsMigrated() {
        val preferences = context.preferences
        val migrationAlreadyDone =
            preferences.getBoolean(PreferenceKey.LEGACY_THEME_MIGRATION_DONE.key, false)
        val auraExists = dao.getPresetById("aura") != null
        val existingLegacy = dao.getPresetById(user_custom_legacy_preset)

        // La migrazione legacy serve solo alla prima transizione al nuovo
        // sistema temi. Se l'utente ha già cancellato "My old theme", non
        // deve ricomparire a ogni apertura del theme manager o riavvio.
        if (shouldMigrateLegacyThemePreset(
                migrationAlreadyDone = migrationAlreadyDone,
                auraExists = auraExists,
                legacyExists = existingLegacy != null,
            )
        ) {
            // Estrae le impostazioni vecchie usando la vecchia funzione
            val oldSettings = AppearanceSettings.fromCurrentSettings(appContext())

            // Il tema migrato è dell'utente, non un built-in: deve essere eliminabile.
            val customPreset = AppearancePreset(
                id = user_custom_legacy_preset,
                name = "My old theme",
                author = "You",
                source = PresetSource.SHARED,
                settings = oldSettings
            )
            dao.upsertPreset(customPreset.toEntity())

            // Imposto come attivo solo alla prima migrazione.
            dao.setActivePreset(user_custom_legacy_preset)
        } else if (existingLegacy?.isBuiltIn == true) {
            // Fix per le installazioni precedenti in cui il tema migrato
            // era stato marcato erroneamente come built-in (non eliminabile).
            dao.upsertPreset(existingLegacy.copy(isBuiltIn = false))
        }

        if (!migrationAlreadyDone) {
            preferences.edit {
                putBoolean(PreferenceKey.LEGACY_THEME_MIGRATION_DONE.key, true)
            }
        }

        // Upsert dei built-in: aggiunge i nuovi temi e aggiorna le definizioni
        // senza mai toccare gli override dell'utente (salvati in app_settings).
        ensureBuiltInPresetsExist()
    }

    // Chiamato all'avvio e all'apertura del themes manager.
    override suspend fun ensureBuiltInPresetsExist() {
        BUILT_IN_PRESETS.forEach { preset ->
            val entity = preset.toEntity()
            val existing = dao.getPresetById(entity.id)

            // Upsert solo se il built-in è nuovo o è cambiato: evita scritture
            // inutili a ogni avvio e non tocca gli override dell'utente.
            val changed = existing == null ||
                existing.checksum != entity.checksum ||
                existing.version != entity.version ||
                existing.name != entity.name ||
                existing.author != entity.author ||
                existing.imageUrl != entity.imageUrl ||
                existing.localImageRes != entity.localImageRes ||
                existing.description != entity.description ||
                existing.source != entity.source ||
                existing.installed != entity.installed ||
                existing.isBuiltIn != entity.isBuiltIn

            if (changed) {
                dao.upsertPreset(entity)
            }
        }
    }

    companion object {

        /**
         * La migrazione legacy va eseguita una sola volta: solo se non è
         * ancora stata fatta, non esistono built-in (prima transizione) e
         * non esiste già "My old theme".
         */
        internal fun shouldMigrateLegacyThemePreset(
            migrationAlreadyDone: Boolean,
            auraExists: Boolean,
            legacyExists: Boolean,
        ): Boolean = !migrationAlreadyDone && !auraExists && !legacyExists

        private const val REMOTE_INDEX_URL =
            "https://fast4x.github.io/RiPlay/themes/index.json"
        private const val REMOTE_CATALOG_URL =
            "https://fast4x.github.io/RiPlay/themes/catalog.json"
        private const val SHARE_LINK_PREFIX = "riplay://theme?data="
        private const val MAX_SHARE_LENGTH = 8_000

        // Cache del catalogo: 6 ore, con supporto ETag per la validazione.
        private const val PREF_THEMES_LAST_SYNC = "appearance_themes_last_sync"
        private const val PREF_THEMES_ETAG = "appearance_themes_etag"
        private const val SYNC_TTL_MS = 6 * 60 * 60 * 1000L

        // Config dedicata alla condivisione: niente campi a default e niente null,
        // così il payload compresso resta piccolo.
        @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
        private val ShareJson = Json {
            encodeDefaults = false
            explicitNulls = false
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

        private val BUILT_IN_PRESETS = listOf(
            AppearancePreset(
                id = "aura",
                name = "Aura",
                imageRes = R.drawable.theme_preview_aura,
                author = "RiPlay",
                description = "Dynamic, airy and neutral.",
                tags = listOf("dynamic", "minimal", "light", "dark"),
                version = "1.1.0",
                source = PresetSource.BUILTIN,
                settings = AppearanceSettings.Aura.withCarouselAction()
            ),
            AppearancePreset(
                id = "deck",
                name = "Deck",
                imageRes = R.drawable.theme_preview_deck,
                author = "RiPlay",
                description = "Pure black with stacked cover cards and carousel.",
                tags = listOf("dark", "carousel", "editorial"),
                version = "1.1.0",
                source = PresetSource.BUILTIN,
                settings = AppearanceSettings.Deck.withCarouselAction()
            ),
            AppearancePreset(
                id = "zen",
                name = "Zen",
                imageRes = R.drawable.theme_preview_zen,
                author = "RiPlay",
                description = "No artwork, no distractions: just the music.",
                tags = listOf("minimal", "dark", "focus"),
                version = "1.1.0",
                source = PresetSource.BUILTIN,
                settings = AppearanceSettings.Zen.withCarouselAction()
            ),
            AppearancePreset(
                id = "noir",
                name = "Noir",
                imageRes = R.drawable.theme_preview_noir,
                author = "RiPlay",
                description = "Pure black, expanded cover and vinyl mood.",
                tags = listOf("black", "vinyl", "modern"),
                version = "1.1.0",
                source = PresetSource.BUILTIN,
                settings = AppearanceSettings.Noir.withCarouselAction()
            ),
            AppearancePreset(
                id = "prism",
                name = "Prism",
                imageRes = R.drawable.theme_preview_prism,
                author = "RiPlay",
                description = "Animated gradients and sharp shapes.",
                tags = listOf("gradient", "vivid", "experimental"),
                version = "1.1.0",
                source = PresetSource.BUILTIN,
                settings = AppearanceSettings.Prism.withCarouselAction()
            ),
            AppearancePreset(
                id = "groove",
                name = "Groove",
                imageRes = R.drawable.theme_preview_groove,
                author = "RiPlay",
                description = "Cover colors, wavy timeline and playful controls.",
                tags = listOf("colorful", "playful", "cover"),
                version = "1.1.0",
                source = PresetSource.BUILTIN,
                settings = AppearanceSettings.Groove.withCarouselAction()
            ),
            AppearancePreset(
                id = "studio",
                name = "Studio",
                imageRes = R.drawable.theme_preview_studio,
                author = "RiPlay",
                description = "Graphite surfaces and RiPlay green.",
                tags = listOf("dark", "graphite", "green", "editorial"),
                version = "1.1.0",
                source = PresetSource.BUILTIN,
                settings = AppearanceSettings.Studio.withCarouselAction()
            ),
            AppearancePreset(
                id = "atelier",
                name = "Atelier",
                imageRes = R.drawable.theme_preview_studio,
                author = "RiPlay",
                description = "Graphite and amber, circle play button, thin timeline, heavy shapes.",
                tags = listOf("dark", "amber", "editorial", "signature"),
                version = "1.0.0",
                source = PresetSource.BUILTIN,
                settings = AppearanceSettings.Atelier.withCarouselAction()
            ),

        )

        private fun gzip(bytes: ByteArray): ByteArray {
            val output = ByteArrayOutputStream()
            GZIPOutputStream(output).use { it.write(bytes) }
            return output.toByteArray()
        }

        private fun gunzip(bytes: ByteArray): ByteArray =
            GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }
    }
}

internal enum class RemotePresetAction {
    DELETE,
    KEEP_LOCAL,
    LEAVE
}

/**
 * Decide cosa fare a un tema remoto non più presente nel catalogo.
 * Un tema installato non deve sparire dal dispositivo: viene conservato
 * come tema locale/importato. Un tema solo catalogo viene eliminato.
 */
internal fun remotePresetAction(
    preset: AppearancePresetEntity,
    catalogIds: Set<String>,
    isBuiltIn: Boolean
): RemotePresetAction = when {
    preset.id in catalogIds -> RemotePresetAction.LEAVE
    isBuiltIn -> RemotePresetAction.LEAVE
    preset.installed -> RemotePresetAction.KEEP_LOCAL
    else -> RemotePresetAction.DELETE
}

/**
 * Un tema remoto installato mantiene le impostazioni locali finché il
 * catalogo non pubblica una nuova versione. Al cambio versione i default
 * del catalogo possono essere riapplicati.
 */
internal fun shouldRefreshInstalledTheme(
    installed: Boolean,
    existingVersion: String?,
    catalogVersion: String
): Boolean = installed && existingVersion != catalogVersion
