package it.fast4x.riplay.extensions.databasebackup

import kotlinx.serialization.Serializable

/** Costanti del formato backup completo RiPlay (.riplaybak = archivio ZIP). */
object BackupFormat {
    const val FORMAT_ID = "riplay-backup"
    const val FORMAT_VERSION = 2
    const val FILE_EXTENSION = ".riplaybak"
    const val MIME_TYPE = "application/zip"

    const val MANIFEST_PATH = "manifest.json"
    const val DATABASE_PATH = "database.db"
    const val VAULT_AUDIO_PREFIX = "vault/audio/"
    const val VAULT_THUMBNAILS_PREFIX = "vault/thumbnails/"

    const val VAULT_KIND_AUDIO = "audio"
    const val VAULT_KIND_THUMBNAIL = "thumbnail"

    /** Nome della cartella privata del Vault (deve combaciare con il flavor full). */
    const val VAULT_DEFAULT_DIRECTORY = "MusicVault"
}

@Serializable
data class BackupManifest(
    val format: String = BackupFormat.FORMAT_ID,
    val formatVersion: Int = BackupFormat.FORMAT_VERSION,
    val createdAt: String = "",
    val appVersion: String = "",
    val dbSchemaVersion: Int = 0,
    val database: BackupDatabaseEntry,
    val vaultFiles: List<BackupVaultFileEntry> = emptyList(),
    val missingVaultFiles: List<BackupMissingVaultFile> = emptyList()
)

@Serializable
data class BackupDatabaseEntry(
    val path: String = BackupFormat.DATABASE_PATH,
    val size: Long,
    val sha256: String
)

@Serializable
data class BackupVaultFileEntry(
    val songId: String,
    val kind: String,
    /** Nome suggerito per il ripristino (solo componente nome file, mai un path). */
    val fileName: String,
    /** Percorso dell'entry dentro lo ZIP: vault/audio/... o vault/thumbnails/... */
    val archivePath: String,
    val size: Long,
    val sha256: String
)

@Serializable
data class BackupMissingVaultFile(
    val songId: String,
    val kind: String,
    /** Riferimento DB originale, solo diagnostico. */
    val storedReference: String? = null
)

/** Esito del backup completo. */
data class FullBackupResult(
    val sizeBytes: Long,
    val vaultFiles: Int,
    val missingVaultFiles: Int
)

/** Esito del ripristino (nuovo archivio o legacy .db). */
data class FullRestoreResult(
    val restoredVaultSongs: Int,
    val restoredVaultFiles: Int,
    val missingVaultFiles: Int,
    val legacyDatabaseOnly: Boolean,
    /** ID dei brani per cui invalidare la cache ExoPlayer dopo il riavvio. */
    val affectedSongIds: Set<String>
)
