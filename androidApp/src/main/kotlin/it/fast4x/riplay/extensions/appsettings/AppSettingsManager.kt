package it.fast4x.riplay.extensions.appsettings

import it.fast4x.riplay.data.Database
import it.fast4x.riplay.extensions.appsettings.models.AppSettings
import it.fast4x.riplay.plugins.PluginProtocol
import it.fast4x.riplay.utils.JsonManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import timber.log.Timber

class AppSettingsManager {

    val dao = Database.appSettingsDao()

    private val _activeSettings = MutableStateFlow(AppSettings())
    val activeSettings: StateFlow<AppSettings> = _activeSettings.asStateFlow()

    // Le impostazioni vengono salvate come oggetto completo: due salvataggi
    // concorrenti (es. picker cartella + altro effetto) potrebbero
    // sovrascriversi a vicenda perdendo l'ultima modifica. Il Mutex serializza
    // la lettura-modifica-scrittura.
    private val updateMutex = Mutex()

    @Volatile
    var isInitialized = false

    // Completo anche quando l'inizializzazione fallisce (initialize() ha già
    // un catch che ripiega sui default): chi aspetta non deve attendere per
    // sempre un aggiornamento del StateFlow che potrebbe non arrivare.
    private val initializationCompleted = CompletableDeferred<Unit>()

    suspend fun initialize() {
        try {
            dao.ensureBaselineRowExists()
            Timber.d("AppSettingsManager inizializzazione AppSettings dal DB")
            val json = dao.getSettings().first()
            if (json != "{}") {
                val loaded = JsonManager.decodeFromString<AppSettings>(json)
                val migrated = loaded
                    .migratePluginSettings()
                    .migrateSeasonEffectSettings(json)
                _activeSettings.value = migrated
                // Persistiamo la migrazione una sola volta: evita di rifarla a
                // ogni avvio se l'utente non tocca altre impostazioni.
                if (migrated != loaded) {
                    dao.updateSettings(JsonManager.encodeToString(migrated))
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "AppSettingsManager Errore inizializzazione AppSettings dal DB, uso i default")

        } finally {
            isInitialized = true
            initializationCompleted.complete(Unit)
        }
    }

    // Da versione con plugin manager: il vecchio flag booleano diventa una voce
    // in enabledPluginIds. Idempotente, non azzera il campo legacy.
    private fun AppSettings.migratePluginSettings(): AppSettings =
        if (musicVaultEnabled && PluginProtocol.MUSIC_VAULT.id !in enabledPluginIds)
            copy(enabledPluginIds = enabledPluginIds + PluginProtocol.MUSIC_VAULT.id)
        else this

    private fun AppSettings.migrateSeasonEffectSettings(rawJson: String): AppSettings {
        val root = runCatching { JsonManager.parseToJsonElement(rawJson).jsonObject }.getOrNull()
            ?: return this
        if ("seasonEffect" !in root) {
            val legacyEnabled = root["isSnowEffectEnabled"]?.jsonPrimitive?.booleanOrNull == true
            if (legacyEnabled) {
                return copy(seasonEffect = seasonEffect.copy(enabled = true))
            }
        }
        return this
    }

    suspend fun waitForInitialization(): AppSettings {
        // Attendere il completamento esplicito evita il lost wake-up: il valore
        // di isInitialized può cambiare senza una nuova emissione di activeSettings.
        initializationCompleted.await()
        return _activeSettings.value
    }


    suspend fun updateSettings(newSettings: AppSettings) {
        updateMutex.withLock {
            val settings = JsonManager.encodeToString(newSettings)
            Timber.d("AppSettingsManager updateSettings")
            _activeSettings.value = newSettings // Aggiorna la RAM istantaneamente
            dao.updateSettings(settings) // Aggiorna il DB
        }
    }

    /**
     * Aggiorna le impostazioni partendo SEMPRE dal valore più recente: evita
     * che una copia letta in precedenza sovrascriva modifiche concorrenti
     * (es. la cartella di auto backup scelta dall'utente).
     */
    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        updateMutex.withLock {
            val updated = transform(_activeSettings.value)
            val json = JsonManager.encodeToString(updated)
            _activeSettings.value = updated
            dao.updateSettings(json)
        }
    }

// Da usare in debug per intercettare la provenienza della chiamata
//    suspend fun updateSettings(newSettings: AppSettings) {
//        val json = DbSettingsJson.encodeToString(newSettings)
//
//        // LOG PARANOICO: Intercetta TUTTI i salvataggi
//        Timber.e("BREAK!!! SALVATAGGIO INTERCETTATO !!! lunghezza json = ${json.length} JSON: $json")
//
//        // L'eccezione finta per avere lo stack trace CHIUDI
//
//        //println("BREAK!!! STACK TRACE DEL SALVATAGGIO !!!")
//        //Exception("BREAK!!! Chi sta salvando?").printStackTrace()
//
//        _activeSettings.value = newSettings
//        dao.updateSettings(json)
//    }


}
