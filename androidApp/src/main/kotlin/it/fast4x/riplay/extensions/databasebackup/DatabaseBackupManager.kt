package it.fast4x.riplay.extensions.databasebackup

import android.content.Context
import android.database.Cursor
import android.database.Cursor.FIELD_TYPE_BLOB
import android.database.Cursor.FIELD_TYPE_FLOAT
import android.database.Cursor.FIELD_TYPE_INTEGER
import android.database.Cursor.FIELD_TYPE_NULL
import android.database.Cursor.FIELD_TYPE_STRING
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import androidx.room.Transactor
import androidx.room.execSQL
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.DatabaseInitializer
import it.fast4x.riplay.data.getDatabaseInitializer
import it.fast4x.riplay.enums.RestoreMode
import it.fast4x.riplay.musicvault.MusicVaultRepository
import it.fast4x.riplay.utils.JsonManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backup/restore del database e dei file MusicVault.
 *
 * - `backupDatabase` resta disponibile per i backup DB-only (es. WebDAV);
 * - `backupFull` produce un archivio ZIP `.riplaybak` con manifest, database
 *   consistente (VACUUM INTO) e file audio/thumbnail del Vault;
 * - `restoreBackup` riconosce automaticamente il nuovo archivio oppure il
 *   vecchio `.db` SQLite.
 *
 * La driver Room KMP (SQLiteConnection/SQLiteStatement/usePrepared) è usata
 * per il travaso transazionale, come nella versione precedente.
 */
class DatabaseBackupManager(
    private val context: Context,
    private val database: Database
) {

    // -------------------------------------------------------------------------
    // Formato backup completo
    // -------------------------------------------------------------------------

    /**
     * Backup completo in un singolo archivio ZIP `.riplaybak`.
     *
     * Ordine delle entry: database, file Vault, manifest (ultimo, così gli hash
     * dei file sono calcolati in un'unica passata in streaming). I file audio
     * già compressi usano DEFLATED a livello BEST_SPEED per non sprecare CPU.
     */
    suspend fun backupFull(backupUri: Uri): FullBackupResult = withContext(Dispatchers.IO) {
        val tempDb = File(context.cacheDir, "riplay-fullbackup-${System.currentTimeMillis()}.db")
        tempDb.delete()
        deleteSidecars(tempDb)

        try {
            createVerifiedDatabaseSnapshot(tempDb)

            val metadata = readSnapshotMetadata(tempDb)
            val sources = mutableListOf<BackupVaultSource>()
            val missing = mutableListOf<BackupMissingVaultFile>()

            fun addSource(songId: String, kind: String, storedReference: String?, required: Boolean) {
                if (!required && storedReference.isNullOrBlank()) return
                val resolvedUri = if (storedReference.isNullOrBlank()) {
                    null
                } else {
                    runCatching { MusicVaultRepository.resolveMusicVaultUri(storedReference) }.getOrNull()
                }
                if (resolvedUri == null) {
                    missing += BackupMissingVaultFile(
                        songId = songId,
                        kind = kind,
                        storedReference = storedReference
                    )
                    Timber.w("backupFull: file Vault mancante songId=$songId kind=$kind ref=$storedReference")
                    return
                }

                val displayName = suggestedVaultDisplayName(songId, kind, storedReference)
                val extension = archiveExtension(displayName)
                    .ifBlank { archiveExtension(resolvedExtensionCandidate(resolvedUri, storedReference)) }
                    .ifBlank { if (kind == BackupFormat.VAULT_KIND_THUMBNAIL) ".jpg" else "" }
                val prefix = if (kind == BackupFormat.VAULT_KIND_THUMBNAIL) {
                    BackupFormat.VAULT_THUMBNAILS_PREFIX
                } else {
                    BackupFormat.VAULT_AUDIO_PREFIX
                }
                val archivePath = prefix + archiveId(songId) + extension

                sources += BackupVaultSource(
                    songId = songId,
                    kind = kind,
                    fileName = displayName,
                    archivePath = archivePath,
                    sourceUri = resolvedUri
                )
            }

            metadata.songs.forEach { song ->
                addSource(song.id, BackupFormat.VAULT_KIND_AUDIO, song.audioFileName, required = true)
                addSource(
                    song.id,
                    BackupFormat.VAULT_KIND_THUMBNAIL,
                    song.thumbnailFileName,
                    required = false
                )
            }

            val vaultEntries = mutableListOf<BackupVaultFileEntry>()
            var databaseEntry: BackupDatabaseEntry? = null
            val countingOut = CountingOutputStream(
                context.contentResolver.openOutputStream(backupUri)
                    ?: error("backupFull: Impossibile aprire la destinazione")
            )

            countingOut.use { counted ->
                ZipOutputStream(BufferedOutputStream(counted)).use { zip ->
                    // 1) Database snapshot
                    val dbDigest = MessageDigest.getInstance("SHA-256")
                    zip.putNextEntry(ZipEntry(BackupFormat.DATABASE_PATH))
                    BufferedInputStream(tempDb.inputStream()).use { input ->
                        val buffer = ByteArray(COPY_BUFFER_SIZE)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            zip.write(buffer, 0, read)
                            dbDigest.update(buffer, 0, read)
                        }
                    }
                    zip.closeEntry()
                    databaseEntry = BackupDatabaseEntry(
                        path = BackupFormat.DATABASE_PATH,
                        size = tempDb.length(),
                        sha256 = dbDigest.digest().toHex()
                    )

                    // 2) File Vault, letti in streaming e hashati mentre vengono copiati
                    zip.setLevel(Deflater.BEST_SPEED)
                    for (source in sources) {
                        val digest = MessageDigest.getInstance("SHA-256")
                        var size = 0L
                        zip.putNextEntry(ZipEntry(source.archivePath))
                        val input = context.contentResolver.openInputStream(source.sourceUri)
                            ?: throw IOException("backupFull: impossibile leggere ${source.archivePath}")
                        input.use { stream ->
                            val buffer = ByteArray(COPY_BUFFER_SIZE)
                            while (true) {
                                val read = stream.read(buffer)
                                if (read < 0) break
                                zip.write(buffer, 0, read)
                                digest.update(buffer, 0, read)
                                size += read
                            }
                        }
                        zip.closeEntry()

                        if (size <= 0L) {
                            throw IOException("backupFull: file Vault vuoto (${source.archivePath})")
                        }
                        vaultEntries += BackupVaultFileEntry(
                            songId = source.songId,
                            kind = source.kind,
                            fileName = source.fileName,
                            archivePath = source.archivePath,
                            size = size,
                            sha256 = digest.digest().toHex()
                        )
                    }

                    // 3) Manifest per ultimo, con hash e dimensioni definitive
                    val manifest = BackupManifest(
                        format = BackupFormat.FORMAT_ID,
                        formatVersion = BackupFormat.FORMAT_VERSION,
                        createdAt = isoNowUtc(),
                        appVersion = appVersionName(),
                        dbSchemaVersion = metadata.schemaVersion,
                        database = databaseEntry ?: error("backupFull: database entry mancante"),
                        vaultFiles = vaultEntries,
                        missingVaultFiles = missing
                    )
                    val manifestBytes = JsonManager.encodeToString(manifest)
                        .toByteArray(Charsets.UTF_8)
                    zip.setLevel(Deflater.DEFAULT_COMPRESSION)
                    zip.putNextEntry(ZipEntry(BackupFormat.MANIFEST_PATH))
                    zip.write(manifestBytes)
                    zip.closeEntry()
                }
            }

            Timber.i(
                "backupFull completato: ${countingOut.count} byte, " +
                    "${vaultEntries.size} file Vault, ${missing.size} mancanti"
            )
            FullBackupResult(
                sizeBytes = countingOut.count,
                vaultFiles = vaultEntries.size,
                missingVaultFiles = missing.size
            )
        } finally {
            tempDb.delete()
            deleteSidecars(tempDb)
        }
    }

    /**
     * Copia il database verso [backupUri] come singolo file SQLite (usato dal
     * backup WebDAV / compatibilità).
     *
     * @return dimensione in byte del backup scritto.
     */
    suspend fun backupDatabase(backupUri: Uri): Long = withContext(Dispatchers.IO) {
        val temp = File(context.cacheDir, "riplay-backup-${System.currentTimeMillis()}.db")
        temp.delete()
        deleteSidecars(temp)

        try {
            createVerifiedDatabaseSnapshot(temp)

            // Copia verso la destinazione scelta dall'utente (SAF)
            context.contentResolver.openOutputStream(backupUri)?.use { out ->
                temp.inputStream().use { it.copyTo(out) }
            } ?: error("backupDatabase: Impossibile aprire la destinazione")

            temp.length()
        } finally {
            temp.delete()
            deleteSidecars(temp)
        }
    }

    /**
     * Crea uno snapshot consistente del DB vivo e lo verifica.
     */
    private suspend fun createVerifiedDatabaseSnapshot(destination: File) {
        destination.delete()
        deleteSidecars(destination)

        // 1. Snapshot CONSISTENTE del database vivo con VACUUM INTO.
        //    VACUUM INTO crea uno snapshot atomico e autonomo (journal DELETE,
        //    nessuna dipendenza da -wal/-shm).
        val createdWithVacuumInto = try {
            getDatabaseInitializer().useWriterConnection { conn ->
                val literalPath = destination.absolutePath.replace("'", "''")
                conn.execSQL("VACUUM INTO '$literalPath'")
            }
            true
        } catch (e: Exception) {
            Timber.w(e, "createVerifiedDatabaseSnapshot: VACUUM INTO fallito, provo la copia consistente")
            destination.delete()
            deleteSidecars(destination)
            false
        }

        if (!createdWithVacuumInto) {
            createConsistentFileCopy(destination)
        }

        verifySnapshot(destination)
    }

    // -------------------------------------------------------------------------
    // Ripristino
    // -------------------------------------------------------------------------

    /**
     * Ripristina automaticamente un backup `.riplaybak` (ZIP) oppure un vecchio
     * file `.db` SQLite.
     */
    suspend fun restoreBackup(
        restoreUri: Uri,
        mode: RestoreMode = RestoreMode.REPLACE
    ): FullRestoreResult = withContext(Dispatchers.IO) {
        if (isZipBackup(restoreUri)) {
            restoreFullZipBackup(restoreUri, mode)
        } else {
            restoreLegacyDatabase(restoreUri, mode)
        }
    }

    /**
     * Ripristino del solo database (formato legacy `.db`), mantenuto per
     * compatibilità con WebDAV e vecchi backup.
     */
    suspend fun smartRestoreDatabase(restoreUri: Uri, mode: RestoreMode) {
        restoreLegacyDatabase(restoreUri, mode)
    }

    private suspend fun restoreLegacyDatabase(
        restoreUri: Uri,
        mode: RestoreMode
    ): FullRestoreResult = withContext(Dispatchers.IO) {
        val tempDb = copyBackupToCacheDb(restoreUri)
        try {
            restoreDatabaseFromFile(tempDb, mode, vaultRefs = null)
        } finally {
            tempDb.delete()
            deleteSidecars(tempDb)
        }

        // I backup .db non contengono i file Vault: verifica quali sono ancora
        // presenti sul dispositivo e bonifica i COMPLETED "fantasma".
        val (missingSongs, affectedIds) = reconcileLegacyVaultSongs()
        MusicVaultCacheInvalidation.mark(context, affectedIds)
        Timber.i(
            "restoreLegacyDatabase completato: $missingSongs brani Vault da riscaricare, " +
                "${affectedIds.size} brani interessati"
        )
        FullRestoreResult(
            restoredVaultSongs = 0,
            restoredVaultFiles = 0,
            missingVaultFiles = missingSongs,
            legacyDatabaseOnly = true,
            affectedSongIds = affectedIds
        )
    }

    private fun isZipBackup(restoreUri: Uri): Boolean {
        val input = context.contentResolver.openInputStream(restoreUri)
            ?: error("Impossibile aprire il file di backup: $restoreUri")
        input.use { stream ->
            val header = ByteArray(4)
            var total = 0
            while (total < header.size) {
                val read = stream.read(header, total, header.size - total)
                if (read < 0) break
                total += read
            }
            return total == 4 &&
                header[0] == 0x50.toByte() &&
                header[1] == 0x4B.toByte() &&
                header[2] == 0x03.toByte() &&
                header[3] == 0x04.toByte()
        }
    }

    private fun copyBackupToCacheDb(restoreUri: Uri): File {
        val internalBackupFile = File(context.cacheDir, "temp_restore_${System.currentTimeMillis()}.db")
        try {
            context.contentResolver.openInputStream(restoreUri)?.use { input ->
                FileOutputStream(internalBackupFile).use { output -> input.copyTo(output) }
            } ?: error("Impossibile leggere il file di backup: $restoreUri")
        } catch (e: Exception) {
            Timber.e("copyBackupToCacheDb: copia fallita: ${e.message}")
            internalBackupFile.delete()
            deleteSidecars(internalBackupFile)
            throw IllegalStateException("copia del backup non riuscita", e)
        }
        if (internalBackupFile.length() == 0L) {
            internalBackupFile.delete()
            deleteSidecars(internalBackupFile)
            throw IllegalStateException("Il file di backup è vuoto o la copia non è completa")
        }
        return internalBackupFile
    }

    private suspend fun restoreFullZipBackup(
        restoreUri: Uri,
        mode: RestoreMode
    ): FullRestoreResult {
        val timestamp = System.currentTimeMillis()
        val stagingDir = File(context.filesDir, ".riplay_restore_$timestamp")
        val tempDb = File(context.cacheDir, "riplay-restore-full-$timestamp.db")
        val movedFiles = mutableListOf<File>()
        var success = false

        return try {
            if (!stagingDir.mkdirs()) {
                throw IOException("Impossibile creare la directory di staging del ripristino")
            }
            tempDb.delete()
            deleteSidecars(tempDb)

            val extracted = mutableMapOf<String, ExtractedBackupEntry>()
            var dbExtracted: ExtractedBackupEntry? = null
            var manifestBytes: ByteArray? = null

            val rawInput = context.contentResolver.openInputStream(restoreUri)
                ?: error("Impossibile aprire il backup: $restoreUri")
            rawInput.use { input ->
                ZipInputStream(BufferedInputStream(input)).use { zip ->
                    val seenNames = mutableSetOf<String>()
                    var entryCount = 0

                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (++entryCount > MAX_ZIP_ENTRIES) {
                            error("Archivio backup con troppe entry")
                        }
                        val name = entry.name ?: error("Entry ZIP senza nome")
                        if (!seenNames.add(name)) {
                            error("Entry duplicata nell'archivio: $name")
                        }

                        when {
                            name == BackupFormat.MANIFEST_PATH -> {
                                manifestBytes = readZipEntryBytesLimited(zip, MAX_MANIFEST_BYTES)
                            }

                            name == BackupFormat.DATABASE_PATH -> {
                                if (dbExtracted != null) error("Database duplicato nell'archivio")
                                val (size, sha) = copyZipEntryToFile(zip, tempDb)
                                dbExtracted = ExtractedBackupEntry(tempDb, size, sha)
                            }

                            isAllowedVaultArchivePath(name) -> {
                                val baseName = name.substringAfterLast('/')
                                val destination = File(stagingDir, "v_${extracted.size}_$baseName")
                                val (size, sha) = copyZipEntryToFile(zip, destination)
                                extracted[name] = ExtractedBackupEntry(destination, size, sha)
                            }

                            else -> error("Entry non consentita nel backup: $name")
                        }
                        zip.closeEntry()
                    }
                }
            }

            val manifestBytesFinal = manifestBytes ?: error("Manifest mancante nel backup")
            val manifest = try {
                JsonManager.decodeFromString<BackupManifest>(
                    String(manifestBytesFinal, Charsets.UTF_8)
                )
            } catch (e: Exception) {
                throw IllegalStateException("Manifest del backup non valido", e)
            }

            validateManifest(manifest, dbExtracted, extracted)
            // Integrità DB (journal DELETE + PRAGMA integrity_check)
            verifySnapshot(tempDb)

            val vaultDir = File(context.filesDir, BackupFormat.VAULT_DEFAULT_DIRECTORY)
            if (!vaultDir.exists() && !vaultDir.mkdirs()) {
                throw IOException("Impossibile creare la cartella Vault")
            }

            val vaultRefs = mutableMapOf<String, RestoredVaultRefs>()
            val reservedNames = mutableSetOf<String>()
            for (entry in manifest.vaultFiles) {
                val stagedFile = extracted[entry.archivePath]?.file
                    ?: error("File Vault mancante nello staging: ${entry.archivePath}")
                val finalName = uniqueRestoredFileName(vaultDir, entry, reservedNames)
                reservedNames += finalName
                val target = File(vaultDir, finalName)
                moveIntoVault(stagedFile, target)
                movedFiles += target

                val refs = vaultRefs.getOrPut(entry.songId) { RestoredVaultRefs() }
                when (entry.kind) {
                    BackupFormat.VAULT_KIND_AUDIO -> refs.audioFileName = finalName
                    BackupFormat.VAULT_KIND_THUMBNAIL -> refs.thumbnailFileName = finalName
                }
            }

            // Travaso DB + riscrittura riferimenti Vault nella stessa transazione
            restoreDatabaseFromFile(tempDb, mode, vaultRefs)
            success = true

            if (mode == RestoreMode.REPLACE) {
                runCatching { cleanupOrphanedVaultFiles(vaultDir) }
                    .onFailure { Timber.w(it, "restoreFullZip: cleanup file Vault orfani fallito") }
            }

            val affectedIds = buildSet {
                addAll(vaultRefs.keys)
                manifest.missingVaultFiles.forEach { add(it.songId) }
            }
            val missingAudioSongIds = manifest.missingVaultFiles
                .filter { it.kind == BackupFormat.VAULT_KIND_AUDIO }
                .map { it.songId }
                .toSet()
            val restoredSongs = vaultRefs.count { !it.value.audioFileName.isNullOrBlank() }
            MusicVaultCacheInvalidation.mark(context, affectedIds)

            Timber.i(
                "restoreFullZip completato: $restoredSongs brani Vault ripristinati, " +
                    "${manifest.vaultFiles.size} file, ${missingAudioSongIds.size} brani da riscaricare"
            )
            FullRestoreResult(
                restoredVaultSongs = restoredSongs,
                restoredVaultFiles = manifest.vaultFiles.size,
                missingVaultFiles = missingAudioSongIds.size,
                legacyDatabaseOnly = false,
                affectedSongIds = affectedIds
            )
        } finally {
            if (!success) {
                // Rollback dei file nuovi: non tocchiamo i file preesistenti perché
                // il nome finale viene scelto per non sovrascrivere nulla.
                movedFiles.forEach { file -> runCatching { file.delete() } }
            }
            runCatching { stagingDir.deleteRecursively() }
            tempDb.delete()
            deleteSidecars(tempDb)
        }
    }

    private fun validateManifest(
        manifest: BackupManifest,
        dbEntry: ExtractedBackupEntry?,
        extracted: Map<String, ExtractedBackupEntry>
    ) {
        if (manifest.format != BackupFormat.FORMAT_ID) {
            error("Formato backup non riconosciuto: ${manifest.format}")
        }
        if (manifest.formatVersion != BackupFormat.FORMAT_VERSION) {
            error("Versione backup non supportata: ${manifest.formatVersion}")
        }
        if (manifest.database.path != BackupFormat.DATABASE_PATH) {
            error("Percorso database non valido nel manifest")
        }
        val db = dbEntry ?: error("Database mancante nell'archivio")
        if (db.size != manifest.database.size) {
            error("Dimensione database non corrispondente al manifest")
        }
        if (!db.sha256.equals(manifest.database.sha256, ignoreCase = true)) {
            error("Checksum database non corrispondente")
        }

        val manifestPaths = mutableSetOf<String>()
        val manifestKeys = mutableSetOf<String>()
        for (entry in manifest.vaultFiles) {
            if (!isAllowedVaultArchivePath(entry.archivePath)) {
                error("Percorso Vault non consentito: ${entry.archivePath}")
            }
            if (!manifestPaths.add(entry.archivePath)) {
                error("Entry Vault duplicata nel manifest: ${entry.archivePath}")
            }
            if (entry.kind != BackupFormat.VAULT_KIND_AUDIO &&
                entry.kind != BackupFormat.VAULT_KIND_THUMBNAIL
            ) {
                error("Tipo file Vault non valido: ${entry.kind}")
            }
            if (entry.songId.isBlank()) error("songId vuoto nel manifest")
            if (!manifestKeys.add("${entry.songId}:${entry.kind}")) {
                error("File Vault duplicato per ${entry.songId} (${entry.kind})")
            }
            val info = extracted[entry.archivePath]
                ?: error("File Vault dichiarato nel manifest ma assente: ${entry.archivePath}")
            if (entry.size <= 0L || info.size != entry.size) {
                error("Dimensione errata per ${entry.archivePath}")
            }
            if (!info.sha256.equals(entry.sha256, ignoreCase = true)) {
                error("Checksum errato per ${entry.archivePath}")
            }
        }
        if (extracted.keys != manifestPaths) {
            val unexpected = extracted.keys - manifestPaths
            error("Archivio contiene file non dichiarati nel manifest: $unexpected")
        }
    }

    private fun isAllowedVaultArchivePath(path: String): Boolean {
        val remainder = when {
            path.startsWith(BackupFormat.VAULT_AUDIO_PREFIX) ->
                path.removePrefix(BackupFormat.VAULT_AUDIO_PREFIX)
            path.startsWith(BackupFormat.VAULT_THUMBNAILS_PREFIX) ->
                path.removePrefix(BackupFormat.VAULT_THUMBNAILS_PREFIX)
            else -> return false
        }
        return remainder.isNotEmpty() &&
            !remainder.contains('/') &&
            !remainder.contains('\\') &&
            SAFE_ARCHIVE_NAME_REGEX.matches(remainder)
    }

    private fun readZipEntryBytesLimited(input: InputStream, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) error("Entry troppo grande nel backup")
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    /** Copia l'entry ZIP corrente su file, calcolando SHA-256; non chiude lo ZIP. */
    private fun copyZipEntryToFile(input: InputStream, destination: File): Pair<Long, String> {
        destination.parentFile?.mkdirs()
        if (destination.exists()) destination.delete()
        val digest = MessageDigest.getInstance("SHA-256")
        var size = 0L
        FileOutputStream(destination).use { out ->
            val buffer = ByteArray(COPY_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                out.write(buffer, 0, read)
                digest.update(buffer, 0, read)
                size += read
            }
            out.fd.sync()
        }
        return size to digest.digest().toHex()
    }

    private fun moveIntoVault(source: File, target: File) {
        target.parentFile?.mkdirs()
        if (target.exists()) {
            throw IOException("File Vault di destinazione già esistente: ${target.absolutePath}")
        }
        val renamed = runCatching { source.renameTo(target) }.getOrDefault(false)
        if (!renamed) {
            FileOutputStream(target).use { out ->
                source.inputStream().use { input -> input.copyTo(out) }
                out.fd.sync()
            }
            source.delete()
        }
        if (!target.exists() || !target.isFile || target.length() <= 0L) {
            runCatching { target.delete() }
            throw IOException("Spostamento file Vault fallito: ${target.absolutePath}")
        }
    }

    private fun uniqueRestoredFileName(
        vaultDir: File,
        entry: BackupVaultFileEntry,
        reservedNames: Set<String>
    ): String {
        val safeSuggested = sanitizeFileName(entry.fileName)
        val archiveBase = entry.archivePath.substringAfterLast('/')
        val ext = archiveExtension(safeSuggested)
            .ifBlank { archiveExtension(archiveBase) }
            .ifBlank { if (entry.kind == BackupFormat.VAULT_KIND_THUMBNAIL) ".jpg" else "" }

        var base = safeSuggested
            .substringBeforeLast('.', safeSuggested)
            .trim()
            .trimEnd('.', ' ')
            .ifBlank { sanitizeId(entry.songId) }

        val idPart = sanitizeId(entry.songId)
        if (!base.contains(idPart)) {
            base += if (entry.kind == BackupFormat.VAULT_KIND_THUMBNAIL) {
                "_${idPart}_thumb"
            } else {
                "_$idPart"
            }
        } else if (entry.kind == BackupFormat.VAULT_KIND_THUMBNAIL &&
            !base.contains("thumb", ignoreCase = true)
        ) {
            base += "_thumb"
        }
        base = base.map { ch ->
            if (ch in "\\/:*?\"<>|" || ch.code < 0x20) '_' else ch
        }.joinToString("").take(100).ifBlank { sanitizeId(entry.songId) }

        var candidate = "$base$ext"
        var counter = 1
        while (candidate in reservedNames || File(vaultDir, candidate).exists()) {
            candidate = "${base}_$counter$ext"
            counter++
        }
        return candidate
    }

    /**
     * Applica al DB appena ripristinato i riferimenti ai file Vault estratti.
     * Le righe COMPLETED del backup senza audio valido vengono riportate a
     * NONE con nomi file azzerati (brano riscaricabile, niente stato fantasma).
     */
    private suspend fun applyRestoredVaultRefs(
        db: Transactor,
        backupCompletedIds: List<String>,
        vaultRefs: Map<String, RestoredVaultRefs>
    ) {
        for (id in backupCompletedIds) {
            val refs = vaultRefs[id]
            val audioName = refs?.audioFileName
            val thumbnailName = refs?.thumbnailFileName
            if (!audioName.isNullOrBlank()) {
                db.usePrepared(
                    "UPDATE Song SET musicVaultState='COMPLETED', " +
                        "musicVaultFileName=?, musicVaultThumbnailFileName=? WHERE id=?"
                ) { stmt ->
                    stmt.bindText(1, audioName)
                    if (!thumbnailName.isNullOrBlank()) {
                        stmt.bindText(2, thumbnailName)
                    } else {
                        stmt.bindNull(2)
                    }
                    stmt.bindText(3, id)
                    stmt.step()
                }
            } else {
                db.usePrepared(
                    "UPDATE Song SET musicVaultState='NONE', " +
                        "musicVaultFileName=NULL, musicVaultThumbnailFileName=NULL WHERE id=?"
                ) { stmt ->
                    stmt.bindText(1, id)
                    stmt.step()
                }
            }
        }
    }

    /**
     * Ripristino DB legacy: verifica i brani COMPLETED e riporta a NONE quelli
     * senza file audio effettivamente risolvibile.
     *
     * @return numero brani Vault mancanti e ID interessati.
     */
    private suspend fun reconcileLegacyVaultSongs(): Pair<Int, Set<String>> {
        return withContext(Dispatchers.IO) {
            var missing = 0
            val affectedIds = mutableSetOf<String>()

            getDatabaseInitializer().useWriterConnection { db ->
                val rows = mutableListOf<Triple<String, String?, String?>>()
                db.usePrepared(
                    "SELECT id, musicVaultFileName, musicVaultThumbnailFileName " +
                        "FROM Song WHERE musicVaultState='COMPLETED'"
                ) { stmt ->
                    while (stmt.step()) {
                        val id = stmt.getText(0)
                        val audio = if (stmt.isNull(1)) null else stmt.getText(1)
                        val thumb = if (stmt.isNull(2)) null else stmt.getText(2)
                        rows += Triple(id, audio, thumb)
                    }
                }

                db.immediateTransaction {
                    for ((id, audio, thumb) in rows) {
                        affectedIds += id
                        val audioOk = !audio.isNullOrBlank() &&
                            MusicVaultRepository.resolveMusicVaultUri(audio) != null
                        if (!audioOk) {
                            missing++
                            db.usePrepared(
                                "UPDATE Song SET musicVaultState='NONE', " +
                                    "musicVaultFileName=NULL, musicVaultThumbnailFileName=NULL " +
                                    "WHERE id=?"
                            ) { stmt ->
                                stmt.bindText(1, id)
                                stmt.step()
                            }
                        } else {
                            val thumbOk = !thumb.isNullOrBlank() &&
                                MusicVaultRepository.resolveMusicVaultUri(thumb) != null
                            if (!thumbOk) {
                                db.usePrepared(
                                    "UPDATE Song SET musicVaultThumbnailFileName=NULL WHERE id=?"
                                ) { stmt ->
                                    stmt.bindText(1, id)
                                    stmt.step()
                                }
                            }
                        }
                    }
                }

                runCatching {
                    db.usePrepared("PRAGMA wal_checkpoint(TRUNCATE)") { it.step() }
                }.onFailure {
                    Timber.w("reconcileLegacyVaultSongs: checkpoint saltato: ${it.message}")
                }
            }

            missing to affectedIds
        }
    }

    private suspend fun cleanupOrphanedVaultFiles(vaultDir: File) {
        val referenced = mutableSetOf<String>()
        getDatabaseInitializer().useWriterConnection { db ->
            db.usePrepared(
                "SELECT musicVaultFileName, musicVaultThumbnailFileName " +
                    "FROM Song WHERE musicVaultState='COMPLETED'"
            ) { stmt ->
                while (stmt.step()) {
                    for (index in 0..1) {
                        if (!stmt.isNull(index)) {
                            val name = stmt.getText(index)
                            if (!name.isNullOrBlank() && !name.contains('/') && !name.contains('\\')) {
                                referenced += name
                            }
                        }
                    }
                }
            }
        }
        vaultDir.listFiles()?.forEach { file ->
            if (file.isFile && file.name !in referenced) {
                runCatching { file.delete() }
            }
        }
    }

    /**
     * Travaso delle tabelle dal file backup SQLite al DB vivo.
     *
     * @param vaultRefs null per ripristino legacy (nessun file Vault incluso);
     *                  mappa songId -> nomi file per il nuovo backup completo.
     */
    private suspend fun restoreDatabaseFromFile(
        internalBackupFile: File,
        mode: RestoreMode,
        vaultRefs: Map<String, RestoredVaultRefs>?
    ) {
        var backupDb: SQLiteDatabase? = null
        try {
            backupDb = SQLiteDatabase.openDatabase(
                internalBackupFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            )
            val backup = checkNotNull(backupDb)

            val ok = backup.readStringOrNull("PRAGMA integrity_check") == "ok"
            if (!ok) throw IllegalStateException("Backup corrotto")

            val tables = backup.readStringList(
                "SELECT name FROM sqlite_master WHERE type='table' " +
                    "AND name NOT LIKE 'sqlite_%' " +
                    "AND name != 'room_master_table'"
            )
            val backupCompletedIds = if (vaultRefs != null) {
                runCatching {
                    backup.readStringList(
                        "SELECT id FROM Song WHERE musicVaultState='COMPLETED'"
                    )
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }

            getDatabaseInitializer().useWriterConnection { db ->
                db.execSQL("PRAGMA foreign_keys = OFF")
                try {
                    db.immediateTransaction {
                        for (table in tables) importTableData(db, backup, table, mode)
                        if (vaultRefs != null) {
                            applyRestoredVaultRefs(db, backupCompletedIds, vaultRefs)
                        }
                    }
                } finally {
                    db.execSQL("PRAGMA foreign_keys = ON")
                }

                // Consolida subito il WAL nel file principale: l'app viene
                // riavviata con Runtime.exit(0) subito dopo il restore.
                runCatching {
                    db.usePrepared("PRAGMA wal_checkpoint(TRUNCATE)") { it.step() }
                }.onFailure {
                    Timber.w("restoreDatabaseFromFile: wal_checkpoint finale saltato: ${it.message}")
                }
            }
            Timber.d("restoreDatabaseFromFile: travaso completato")
        } catch (e: Exception) {
            Timber.e("restoreDatabaseFromFile fallito (rollback automatico): ${e.message}")
            throw e
        } finally {
            backupDb?.close()
        }
    }

    private suspend fun importTableData(
        db: Transactor,
        backupDb: SQLiteDatabase,
        tableName: String,
        mode: RestoreMode
    ) {
        if (!tableName.matches(Regex("[A-Za-z0-9_]+"))) return    // whitelist

        val exists = db.usePrepared("SELECT name FROM sqlite_master WHERE type='table' AND name='$tableName'") {
            it.step()
        }
        if (!exists) return

        if (mode == RestoreMode.REPLACE) {
            try {
                db.usePrepared("DELETE FROM `$tableName`") { it.step() }
                runCatching { db.usePrepared("DELETE FROM sqlite_sequence WHERE name='$tableName'") { it.step() } }
                Timber.d("REPLACE: svuotata $tableName")
            } catch (e: Exception) {
                throw IllegalStateException("Impossibile svuotare $tableName", e)
            }
        }

        val currentColumns = getColumnNames(db, tableName)
        val backupColumns = getBackupColumnNames(backupDb, tableName)
        val commonColumns = currentColumns.intersect(backupColumns).toList()

        if (currentColumns.isEmpty() || backupColumns.isEmpty()) {
            Timber.w("Schema non leggibile per $tableName (main=${currentColumns.size}, backup=${backupColumns.size}), skip")
            return
        }

        if (commonColumns.isEmpty()) {
            Timber.d("Nessuna colonna in comune per $tableName, skip")
            return
        }

        val columnsStr = commonColumns.joinToString(",") { "`$it`" }
        val placeholders = commonColumns.joinToString(",") { "?" }
        val insertSql = "INSERT INTO `$tableName` ($columnsStr) VALUES ($placeholders)"

        var imported = 0
        backupDb.rawQuery("SELECT $columnsStr FROM `$tableName`", null).use { cursor ->
            db.usePrepared(insertSql) { stmt ->
                while (cursor.moveToNext()) {
                    for (i in commonColumns.indices) {
                        when (cursor.getType(i)) {
                            FIELD_TYPE_NULL -> stmt.bindNull(i + 1)
                            FIELD_TYPE_INTEGER -> stmt.bindLong(i + 1, cursor.getLong(i))
                            FIELD_TYPE_FLOAT -> stmt.bindDouble(i + 1, cursor.getDouble(i))
                            FIELD_TYPE_STRING -> stmt.bindText(i + 1, cursor.getString(i))
                            FIELD_TYPE_BLOB -> stmt.bindBlob(i + 1, cursor.getBlob(i))
                            else -> stmt.bindNull(i + 1)
                        }
                    }
                    stmt.step()
                    stmt.reset()
                    stmt.clearBindings()
                    imported++
                }
            }
        }
        Timber.d("Import OK [$tableName] -> $imported righe importate")
    }

    private suspend fun getColumnNames(db: Transactor, tableName: String): List<String> =
        runCatching {
            db.usePrepared("PRAGMA table_info(`$tableName`)") { stmt ->
                buildList {
                    while (stmt.step()) add(stmt.getText(1))
                }
            }
        }.getOrElse { emptyList() }

    private fun getBackupColumnNames(backupDb: SQLiteDatabase, tableName: String): List<String> =
        runCatching {
            backupDb.rawQuery("PRAGMA table_info(`$tableName`)", null).use { c ->
                buildList {
                    while (c.moveToNext()) add(c.getString(1))
                }
            }
        }.getOrElse { emptyList() }

    /** Prima riga, prima colonna (es. "ok" per PRAGMA integrity_check). */
    private fun SQLiteDatabase.readStringOrNull(sql: String): String? =
        rawQuery(sql, null).use { c -> if (c.moveToFirst()) c.getString(0) else null }

    /** Prima riga, prima colonna numerica (es. PRAGMA user_version). */
    private fun SQLiteDatabase.readLongOrNull(sql: String): Long? =
        rawQuery(sql, null).use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null }

    /** Prima colonna di tutte le righe (es. elenco tabelle da sqlite_master). */
    private fun SQLiteDatabase.readStringList(sql: String): List<String> =
        rawQuery(sql, null).use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0)) }
        }

    // -------------------------------------------------------------------------
    // Snapshot DB e helper vari
    // -------------------------------------------------------------------------

    /**
     * Fallback per dispositivi con SQLite < 3.27 (senza VACUUM INTO).
     *
     * Esegue un checkpoint WAL completo e verificato (busy == 0) e poi copia il
     * file principale tenendo aperta una transazione IMMEDIATE sul writer di Room:
     * in questo modo nessun altro writer può modificare/checkpointare il file
     * durante la copia.
     */
    private suspend fun createConsistentFileCopy(destination: File) {
        val dbFile = context.getDatabasePath(DatabaseInitializer.DB_NAME)
        getDatabaseInitializer().useWriterConnection { conn ->
            var busy = -1L
            for (attempt in 0 until 10) {
                conn.usePrepared("PRAGMA wal_checkpoint(TRUNCATE)") { stmt ->
                    busy = if (stmt.step()) stmt.getLong(0) else 0L
                }
                if (busy == 0L) break
                delay(100)
            }
            check(busy == 0L) {
                "Impossibile completare il checkpoint WAL (busy=$busy)"
            }

            conn.immediateTransaction {
                dbFile.inputStream().use { input ->
                    destination.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }
        }
    }

    /**
     * Normalizza lo snapshot in modalità journal DELETE e verifica l'integrità.
     * Apre una copia temporanea in cache, quindi non tocca mai il database vivo.
     */
    private fun verifySnapshot(file: File) {
        check(file.isFile && file.length() > 0L) { "Snapshot del database vuoto" }
        var snapshotDb: SQLiteDatabase? = null
        try {
            val db = SQLiteDatabase.openDatabase(
                file.absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            )
            snapshotDb = db
            // Un backup autonomo non deve dichiarare WAL: al restore verrebbe aperto
            // senza i suoi sidecar e su alcuni dispositivi questo dà errore.
            runCatching { db.execSQL("PRAGMA journal_mode=DELETE") }
            val ok = db.readStringOrNull("PRAGMA integrity_check") == "ok"
            if (!ok) throw IllegalStateException("Snapshot del database corrotto")
        } finally {
            snapshotDb?.close()
            deleteSidecars(file)
        }
    }

    private fun readSnapshotMetadata(dbFile: File): SnapshotMetadata {
        val db = SQLiteDatabase.openDatabase(
            dbFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
        )
        try {
            val schemaVersion = runCatching {
                db.readLongOrNull("PRAGMA user_version")?.toInt() ?: 0
            }.getOrDefault(0)
            val songs = mutableListOf<SnapshotVaultSong>()
            runCatching {
                db.rawQuery(
                    "SELECT id, musicVaultFileName, musicVaultThumbnailFileName " +
                        "FROM Song WHERE musicVaultState='COMPLETED'",
                    null
                ).use { c ->
                    while (c.moveToNext()) {
                        songs += SnapshotVaultSong(
                            id = c.getString(0),
                            audioFileName = if (c.isNull(1)) null else c.getString(1),
                            thumbnailFileName = if (c.isNull(2)) null else c.getString(2)
                        )
                    }
                }
            }.onFailure {
                Timber.w(it, "readSnapshotMetadata: lettura brani Vault fallita")
            }
            return SnapshotMetadata(schemaVersion, songs)
        } finally {
            db.close()
        }
    }

    private fun suggestedVaultDisplayName(
        songId: String,
        kind: String,
        storedReference: String?
    ): String {
        val extracted = extractDisplayName(storedReference)
        val safe = sanitizeFileName(extracted)
        if (safe.isNotBlank()) return safe
        val id = sanitizeId(songId)
        return if (kind == BackupFormat.VAULT_KIND_THUMBNAIL) "${id}_thumb.jpg" else id
    }

    private fun extractDisplayName(reference: String?): String {
        if (reference.isNullOrBlank()) return ""
        return try {
            when {
                reference.startsWith("content://") -> {
                    val docId = runCatching {
                        DocumentsContract.getDocumentId(reference.toUri())
                    }.getOrNull() ?: reference.substringAfterLast('/')
                    val decoded = Uri.decode(docId)
                    val withoutVolume = if (decoded.contains(':')) decoded.substringAfter(':') else decoded
                    withoutVolume.substringAfterLast('/')
                }

                reference.startsWith("file://") -> {
                    runCatching { reference.toUri().path }.getOrNull()
                        ?.let { File(it).name }.orEmpty()
                }

                reference.startsWith("/") -> File(reference).name

                else -> reference.substringAfterLast('/')
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun resolvedExtensionCandidate(uri: Uri, storedReference: String?): String {
        if (storedReference != null) {
            val name = extractDisplayName(storedReference)
            if (name.isNotBlank()) return name
        }
        val path = uri.path
        return if (!path.isNullOrBlank()) File(path).name else ""
    }

    private fun archiveExtension(name: String?): String {
        if (name.isNullOrBlank()) return ""
        val clean = name.substringBefore('?').substringBefore('#').substringAfterLast('/')
        val dot = clean.lastIndexOf('.')
        if (dot <= 0 || dot >= clean.length - 1) return ""
        val ext = clean.substring(dot + 1)
        return if (ext.length in 1..8 && ext.all { it.isLetterOrDigit() }) ".${ext.lowercase()}" else ""
    }

    private fun sanitizeFileName(raw: String): String {
        if (raw.isBlank()) return ""
        val base = raw.replace('\\', '/').substringAfterLast('/').trim()
        if (base.isEmpty() || base == "." || base == "..") return ""
        val cleaned = base.map { ch ->
            if (ch in "\\/:*?\"<>|" || ch.code < 0x20) '_' else ch
        }.joinToString("").trim().trimEnd('.', ' ')
        return cleaned.take(140)
    }

    private fun sanitizeId(raw: String): String {
        val sanitized = raw.map { ch ->
            if (ch.isLetterOrDigit() || ch == '-' || ch == '_') ch else '_'
        }.joinToString("").take(64)
        return sanitized.ifBlank { "song" }
    }

    /** ID sicuro e non ambiguo per il nome dell'entry ZIP (hash se servono escape). */
    private fun archiveId(raw: String): String {
        val simplest = raw.map { ch ->
            if (ch.isLetterOrDigit() || ch == '-' || ch == '_') ch else '_'
        }.joinToString("")
        if (simplest == raw && raw.length <= 64 && raw.isNotBlank()) return raw
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
            .take(4)
            .joinToString("") { byte -> "%02x".format(byte) }
        return "${simplest.take(48).ifBlank { "song" }}_$hash"
    }

    private fun isoNowUtc(): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return format.format(Date())
    }

    private fun appVersionName(): String =
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        }.getOrDefault("")

    private fun ByteArray.toHex(): String = joinToString("") { byte -> "%02x".format(byte) }

    private fun deleteSidecars(dbFile: File) {
        File(dbFile.absolutePath + "-wal").delete()
        File(dbFile.absolutePath + "-shm").delete()
        File(dbFile.absolutePath + "-journal").delete()
    }

    private class CountingOutputStream(out: OutputStream) : FilterOutputStream(out) {
        var count: Long = 0L
            private set

        override fun write(b: Int) {
            out.write(b)
            count++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
            count += len
        }
    }

    private data class SnapshotVaultSong(
        val id: String,
        val audioFileName: String?,
        val thumbnailFileName: String?
    )

    private data class SnapshotMetadata(
        val schemaVersion: Int,
        val songs: List<SnapshotVaultSong>
    )

    private data class BackupVaultSource(
        val songId: String,
        val kind: String,
        val fileName: String,
        val archivePath: String,
        val sourceUri: Uri
    )

    private data class ExtractedBackupEntry(
        val file: File,
        val size: Long,
        val sha256: String
    )

    private data class RestoredVaultRefs(
        var audioFileName: String? = null,
        var thumbnailFileName: String? = null
    )

    companion object {
        private const val COPY_BUFFER_SIZE = 64 * 1024
        private const val MAX_MANIFEST_BYTES = 5 * 1024 * 1024
        private const val MAX_ZIP_ENTRIES = 100_000
        private val SAFE_ARCHIVE_NAME_REGEX = Regex("[A-Za-z0-9._-]+")
    }
}
