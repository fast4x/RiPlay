package it.fast4x.riplay.extensions.appearancesettings.repository

import it.fast4x.riplay.extensions.appearancesettings.models.AppearancePreset
import kotlinx.coroutines.flow.Flow

interface AppearancePresetRepository {

    fun getActivePreset(): Flow<String?>
    fun getAllPresets(): Flow<List<it.fast4x.riplay.extensions.appearancesettings.models.AppearancePreset>>

    /** Temi del catalogo remoto non ancora installati. */
    fun getCatalogPresets(): Flow<List<it.fast4x.riplay.extensions.appearancesettings.models.AppearancePreset>>

    /** Installa (o aggiorna) un tema del catalogo. */
    suspend fun installPreset(id: String)

    fun localPresets(): List<it.fast4x.riplay.extensions.appearancesettings.models.AppearancePreset>

    /** True se l'id appartiene a un tema built-in (read-only). */
    fun isBuiltInPreset(id: String): Boolean

    /** Preset condivisi dalla community — Flow per aggiornamenti in tempo reale */
    fun syncRemotePresets(force: Boolean = false): Flow<Unit>

    /** Carica un preset tramite share-URL o codice */
    suspend fun loadSharedPreset(shareUrl: String): Result<it.fast4x.riplay.extensions.appearancesettings.models.AppearancePreset>

    /** Decodifica un tema condiviso senza salvarlo (per la conferma di importazione). */
    suspend fun previewSharedPreset(shareUrl: String): Result<it.fast4x.riplay.extensions.appearancesettings.models.AppearancePreset>

    /** Pubblica un preset condividendolo con altri utenti */
    suspend fun sharePreset(preset: it.fast4x.riplay.extensions.appearancesettings.models.AppearancePreset): Result<String>

    /** Migra il preset esistente da sharedPreferences e lo inserisce nel database */
    suspend fun ensurePresetsMigrated() // Migra il preset esistente da sharedPreferences e lo inserisce nel database

    /** Inserisce/aggiorna i temi built-in (usato all'avvio e all'apertura del manager). */
    suspend fun ensureBuiltInPresetsExist()
}