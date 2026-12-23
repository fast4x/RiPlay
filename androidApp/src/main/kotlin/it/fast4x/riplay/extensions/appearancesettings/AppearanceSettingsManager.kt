package it.fast4x.riplay.extensions.appearancesettings

import it.fast4x.riplay.data.Database
import it.fast4x.riplay.extensions.appearancesettings.models.AppearancePreset
import it.fast4x.riplay.extensions.appearancesettings.models.AppearanceSettings
import it.fast4x.riplay.extensions.appearancesettings.models.PresetSource
import it.fast4x.riplay.extensions.appearancesettings.repository.AppearancePresetRepository
import it.fast4x.riplay.extensions.appearancesettings.repository.AppearancePresetRepositoryImpl
import it.fast4x.riplay.extensions.appearancesettings.utils.checksum
import it.fast4x.riplay.extensions.appearancesettings.utils.toDomain
import it.fast4x.riplay.extensions.appearancesettings.utils.toEntity
import it.fast4x.riplay.extensions.appsettings.models.AppSettings
import it.fast4x.riplay.utils.JsonManager
import it.fast4x.riplay.utils.appContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import timber.log.Timber
import java.util.UUID

class AppearanceSettingsManager {

    val daoAppearance = Database.appearancePresetDao()
    val daoApp = Database.appSettingsDao()

    val appearanncePresetRepository: AppearancePresetRepository =
        AppearancePresetRepositoryImpl(
            appContext()
        )

    private val _activeSettings = MutableStateFlow(AppearanceSettings())
    val activeSettings: StateFlow<AppearanceSettings> = _activeSettings.asStateFlow()

    @Volatile
    var isInitialized = false

    private val _activeId = MutableStateFlow("atelier")
    val activeId: StateFlow<String> = _activeId.asStateFlow()

    suspend fun initialize() {

        try {
            // Verifico se presente almeno aura il preset di default
            val defaultPreset = daoAppearance.getPresetById("aura")
            if (defaultPreset == null) {
                // Prima installazione: migro il preset esistente da sharedPreferences
                // e inserisco i built-in (ensurePresetsMigrated li crea alla fine).
                appearanncePresetRepository.ensurePresetsMigrated()
                Timber.d("AppearanceSettingsManager init: Default presets inserted and migrated user preset")
            } else {
                // Utenti esistenti: upsert dei built-in per recepire nuovi temi
                // e definizioni aggiornate senza toccare gli override utente.
                appearanncePresetRepository.ensureBuiltInPresetsExist()
                Timber.d("AppearanceSettingsManager init: Default preset aura already exists")
            }
        } catch (e: Exception) {
            Timber.e(e, "AppearanceSettingsManager init: Error checking default preset aura")
        }

        try {
            // Leggo l'ID e ASPETTO il risultato
            val storedActivePresetId = daoAppearance.getActivePreset().first()
            val id = storedActivePresetId ?: "atelier"
            if (storedActivePresetId == null) daoAppearance.setActivePreset(id)
            _activeId.value = id
            Timber.d("AppearanceSettingsManager init: Loaded active ID -> $id")

            // L'utente ha delle personalizzazioni attive?
            val customAppearanceSettings = daoApp.getActiveAppearanceSettings().first()

            if (customAppearanceSettings != "{}" && !customAppearanceSettings.isEmpty()) {
                _activeSettings.value = JsonManager.decodeFromString<AppearanceSettings>(customAppearanceSettings)
                Timber.d("AppearanceSettingsManager init: Successfully loaded CUSTOM settings for $id")
            } else {
                val entity = daoAppearance.getPresetById(id)
                if (entity != null) {
                    val settings =
                        JsonManager.decodeFromString<AppearanceSettings>(entity.settingsJson)
                    Timber.d("AppearanceSettingsManager init: Successfully loaded settings for $id")
                    _activeSettings.value = settings
                } else {
                    Timber.w("AppearanceSettingsManager init: Preset $id not found in DB, falling back to defaults")
                }
            }

        } catch (e: Exception) {
            Timber.e(e, "AppearanceSettingsManager init: Error loading appearance settings from DB")
        } finally {
            isInitialized = true
        }
    }

    suspend fun waitForInitialization(): AppearanceSettings {
        // Se l'Application ha già finito, ritorna subito i dati
        if (isInitialized) {
            return _activeSettings.value
        }

        // Se l'Application è ancora in esecuzione, aspettiamo il primo aggiornamento del Flow
        return _activeSettings.first { isInitialized }
    }

    suspend fun applyPreset(preset: AppearancePreset) {
        daoAppearance.setActivePreset(preset.id)
        _activeSettings.value = preset.settings
        _activeId.value = preset.id

        // L'utente ha scelto di tornare al template di default, quindi resetto le personalizzazioni
        daoApp.updateActiveAppearanceSettings("{}")

        Timber.d("AppearanceSettingsManager applyPreset: Applied preset -> ${preset.id}")
    }

    suspend fun updatePreset(settings: AppearanceSettings) {
        val currentId = _activeId.value
        Timber.d("AppearanceSettingsManager updatePreset: saved current preset id -> $currentId")

        // Sovrascrive le impostazioni di default del preset
        //daoAppearance.updatePresetSettings(currentId, DbSettingsJson.encodeToString(settings))

        // Aggiorno subito la ram
        _activeSettings.value = settings
        // Salva le impostazioni personalizzate nella tabella app_settings senza sovrascrivere il preset corrente
        daoApp.updateActiveAppearanceSettings(JsonManager.encodeToString(settings))

    }

    suspend fun importAndApplyPreset(preset: AppearancePreset) {

        // Un tema importato è dell'utente ed è sempre installato.
        var presetToImport = preset.copy(
            source = PresetSource.IMPORTED,
            installed = true
        )

        // Non sovrascrivere mai un tema esistente o un built-in:
        // in caso di collisione l'import crea un nuovo tema.
        if (isBuiltInPreset(presetToImport.id) ||
            daoAppearance.getPresetById(presetToImport.id) != null
        ) {
            presetToImport = presetToImport.copy(
                id = UUID.randomUUID().toString(), // Nuovo ID univoco
                name = "${presetToImport.name} (Imported)"
            )
        }

        daoAppearance.upsertPreset(presetToImport.toEntity())
        daoAppearance.setActivePreset(presetToImport.id)
        _activeSettings.value = presetToImport.settings
        _activeId.value = presetToImport.id

        // L'utente ha scelto di importare il template, quindi resetto le personalizzazioni
        daoApp.updateActiveAppearanceSettings("{}")
    }

    /** Salva le impostazioni correnti come nuovo tema dell'utente. */
    suspend fun saveAsNewTheme(name: String, author: String = "You"): AppearancePreset {
        val preset = AppearancePreset(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifBlank { "My theme" },
            author = author,
            source = PresetSource.USER,
            installed = true,
            version = "1.0.0",
            updatedAt = System.currentTimeMillis(),
            settings = _activeSettings.value
        )

        daoAppearance.upsertPreset(preset.toEntity())
        daoAppearance.setActivePreset(preset.id)
        _activeId.value = preset.id
        _activeSettings.value = preset.settings
        daoApp.updateActiveAppearanceSettings("{}")

        return preset
    }

    /**
     * Salva le personalizzazioni correnti nel tema attivo.
     * Se il tema attivo è built-in o del catalogo (read-only), crea una copia utente.
     */
    suspend fun saveCurrentOverride(): AppearancePreset? {
        val entity = daoAppearance.getPresetById(_activeId.value) ?: return null
        val settings = _activeSettings.value

        if (entity.isBuiltIn || entity.source == PresetSource.REMOTE.name) {
            return saveAsNewTheme("${entity.name} Custom")
        }

        val updated = entity.copy(
            settingsJson = JsonManager.encodeToString(settings),
            checksum = settings.checksum(),
            source = PresetSource.USER.name,
            updatedAt = System.currentTimeMillis(),
            installed = true
        )
        daoAppearance.upsertPreset(updated)
        daoApp.updateActiveAppearanceSettings("{}")

        return updated.toDomain()
    }

    /** Installa un tema dal catalogo e lo applica. */
    suspend fun installPreset(preset: AppearancePreset) {
        val installed = preset.copy(
            installed = true,
            source = if (isBuiltInPreset(preset.id)) PresetSource.BUILTIN else PresetSource.REMOTE,
            updatedAt = System.currentTimeMillis()
        )

        daoAppearance.upsertPreset(installed.toEntity())
        applyPreset(installed)
    }

    suspend fun deletePreset(id: String) {
        val entity = daoAppearance.getPresetById(id) ?: return
        if (isBuiltInPreset(id)) return

        // Se sto eliminando il tema attivo, prima applico un fallback valido.
        // Per gli altri temi NON devo toccare gli override del tema attivo.
        if (_activeId.value == id) {
            // Se non esiste un fallback valido non elimino il tema attivo,
            // per evitare di lasciare l'app senza un preset applicabile.
            val fallback = daoAppearance.getPresetById("aura") ?: return
            applyPreset(fallback.toDomain())
        }

        // I temi del catalogo non vengono cancellati: tornano disponibili
        // nella sezione Community come "non installati".
        if (entity.source == PresetSource.REMOTE.name) {
            daoAppearance.setInstalled(id, false)
        } else {
            daoAppearance.deletePreset(id)
        }
    }

    // I preset di default sono definiti in un'unica fonte di verità nel repository.
    private fun isBuiltInPreset(id: String): Boolean =
        appearanncePresetRepository.isBuiltInPreset(id)

}