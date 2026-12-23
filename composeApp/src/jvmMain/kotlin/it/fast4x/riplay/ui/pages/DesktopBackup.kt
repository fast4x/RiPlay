package it.fast4x.riplay.ui.pages

import androidx.compose.ui.awt.ComposeWindow
import androidx.room.execSQL
import androidx.room.useWriterConnection
import it.fast4x.riplay.data.DesktopDbRegistry
import it.fast4x.riplay.i18n.ds
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Window
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * BACKUP/RESTORE del database desktop (tab Dati delle Impostazioni).
 *
 * ESPORTA: produces a single `.db` file (VACUUM INTO snapshot), still 100%
 * compatible with Android (which restores raw SQLite `.db` as legacy format).
 *
 * IMPORTA: the format is recognized from the CONTENT:
 *   - raw SQLite `.db` (header "SQLite format 3") -> used directly;
 *   - full Android backup `.riplaybak` (ZIP with manifest.json + database.db
 *     + vault/...): desktop has no MusicVault, so only `database.db` is
 *     extracted after validating manifest format/version, size and SHA-256;
 *     vault entries are ignored without decompressing them (ZipFile random
 *     access);
 *   - legacy desktop ZIP (contains `data.db`, optional `-wal`/`-shm`).
 *
 * Files are written as `data.db.restore-pending` next to the current DB and
 * applied at the NEXT START by DesktopDbRegistry before Room opens the file
 * (safe replacement on Windows without locks/WAL corruption).
 *
 * The AWT FileDialog is always opened on Dispatchers.Main (EDT); only heavy I/O
 * runs on Dispatchers.IO. Extracting an archive is atomic: we write to a
 * temporary file, validate it, and only then promote it to the pending name.
 */
object DesktopBackup {

    private const val DB_ENTRY = "data.db"
    private const val FULL_DB_ENTRY = "database.db"
    private const val MANIFEST_ENTRY = "manifest.json"
    private const val BACKUP_FORMAT_ID = "riplay-backup"
    private const val BACKUP_FORMAT_VERSION = 2
    private const val MAX_MANIFEST_BYTES = 5 * 1024 * 1024
    private const val COPY_BUFFER_SIZE = 64 * 1024

    sealed interface ImportResult {
        data object Cancelled : ImportResult
        data object Scheduled : ImportResult
        data class Invalid(val reason: String) : ImportResult
        data class Failed(val error: String) : ImportResult
    }

    private class InvalidBackupException(message: String) : Exception(message)

    private data class NewBackupDbExpectation(
        val size: Long,
        val sha256: String
    )

    /**
     * Parent del FileDialog = la finestra principale dell'app (trovata tra le
     * finestre AWT vive). Deve essere chiamato solo sul thread EDT/Main.
     */
    private fun parentWindow(): Frame? =
        runCatching {
            Window.getWindows().filterIsInstance<ComposeWindow>().firstOrNull()
        }.getOrNull()

    /**
     * Apre il FileDialog nativo e ritorna (directory, file) oppure null se
     * l'utente annulla. DEVE essere chiamata SOLO sul main thread.
     */
    private fun pickPath(title: String, mode: Int, suggestedFile: String? = null): Pair<String, String>? {
        val parent = parentWindow()
        val dialog = if (parent != null)
            FileDialog(parent, title, mode)
        else
            FileDialog(null as java.awt.Frame?, title, mode)
        if (suggestedFile != null) dialog.file = suggestedFile
        dialog.isVisible = true
        val file = dialog.file ?: return null
        val dir = dialog.directory ?: return null
        return dir to file
    }

    /** Checkpoint WAL: il file principale diventa completo e autonomo. */
    private suspend fun checkpointWal() {
        runCatching {
            withContext(Dispatchers.IO) {
                DesktopDbRegistry.instance.useWriterConnection { conn ->
                    conn.execSQL("PRAGMA wal_checkpoint(TRUNCATE)")
                }
            }
            println("[RiPlay-Backup] checkpoint WAL eseguito")
        }.onFailure {
            println("[RiPlay-Backup] checkpoint WAL non riuscito (${it.message}): segue copia diretta")
        }
    }

    /**
     * Esporta il db come SINGOLO FILE .db (formato compatibile con Android).
     * Ritorna il percorso o null (annullato).
     */
    suspend fun exportBackup(): String? {
        val dbFile = DesktopDbRegistry.databaseFilePath()
        checkpointWal()
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
        val pick = withContext(Dispatchers.Main) {
            pickPath(ds("settings.data.export_backup"), FileDialog.SAVE, "RiPlay-backup-$stamp.db")
        } ?: return null
        return try {
            var target = File(pick.first, pick.second)
            if (!target.name.endsWith(".db")) target = File(target.parentFile, target.name + ".db")

            withContext(Dispatchers.IO) {
                // VACUUM INTO: snapshot compatto e autonomo. SQLite richiede
                // che la destinazione non esista: si passa da un temp.
                val tmp = File.createTempFile("riplay-vacuum", ".db")
                runCatching {
                    tmp.delete()
                    DesktopDbRegistry.instance.useWriterConnection { conn ->
                        conn.execSQL("VACUUM INTO '${tmp.absolutePath.replace("'", "''")}'")
                    }
                }.recoverCatching {
                    dbFile.copyTo(tmp, overwrite = true)
                }
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            println("[RiPlay-Backup] esportato in ${target.absolutePath}")
            target.absolutePath
        } catch (e: Exception) {
            println("[RiPlay-Backup] export FALLITO: ${e.message}")
            throw e
        }
    }

    /**
     * Importa un backup: raw `.db`, nuovo `.riplaybak` completo Android
     * (database.db + manifest, i file Vault vengono ignorati) oppure vecchio
     * zip desktop legacy. Estrazione a ripristino PENDENTE.
     */
    suspend fun importBackup(): ImportResult {
        val pick = withContext(Dispatchers.Main) {
            pickPath(ds("settings.data.import_backup"), FileDialog.LOAD)
        } ?: return ImportResult.Cancelled
        val source = File(pick.first, pick.second)
        return withContext(Dispatchers.IO) { extractToPending(source) }
    }

    /**
     * Restore da un file esterno al file system (es. scaricato da WebDAV):
     * stesso percorso extractToPending dell'import della tab Dati, senza dialog.
     *
     * @return null = ripristino programmato (si applica al PROSSIMO avvio);
     *         stringa = messaggio di errore/invalidita'
     */
    suspend fun scheduleRestoreFromExternalFile(source: File): String? {
        val result = withContext(Dispatchers.IO) { extractToPending(source) }
        return when (result) {
            ImportResult.Scheduled -> null
            is ImportResult.Invalid -> result.reason
            is ImportResult.Failed -> result.error
            ImportResult.Cancelled -> null
        }
    }

    /**
     * Estrazione del backup a file di ripristino PENDENTE (nessun tocco al
     * db corrente in uso). Solo I/O, nessun componente UI.
     */
    private fun extractToPending(source: File): ImportResult {
        val dbFile = DesktopDbRegistry.databaseFilePath()
        val parent = dbFile.parentFile
        if (!source.isFile) return ImportResult.Invalid(ds("settings.data.import_invalid"))

        val tempDb = File(parent, "${DesktopDbRegistry.PENDING_DB}.importing")
        tempDb.delete()

        var walBytes: ByteArray? = null
        var shmBytes: ByteArray? = null

        return try {
            val head = source.inputStream().use { it.readNBytes(16) }
            val isZip = head.size >= 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()
            val isRawDb = head.size >= 15 &&
                String(head.copyOf(15), Charsets.ISO_8859_1).startsWith("SQLite format")

            if (!isZip && !isRawDb) {
                println("[RiPlay-Backup] import: formato non riconosciuto (${source.name})")
                return ImportResult.Invalid(ds("settings.data.import_invalid"))
            }

            if (isZip) {
                val (wal, shm) = extractFromZip(source, tempDb)
                walBytes = wal
                shmBytes = shm
            } else {
                // Backup Android/desktop legacy: il file è direttamente il DB.
                source.inputStream().use { input ->
                    FileOutputStream(tempDb).use { output -> input.copyTo(output) }
                }
            }

            if (!isValidSqliteFile(tempDb)) {
                println("[RiPlay-Backup] import: file estratto non è un DB SQLite valido (${source.name})")
                return ImportResult.Invalid(ds("settings.data.import_invalid"))
            }

            // Promozione atomica a file PENDENTE.
            val pending = File(parent, DesktopDbRegistry.PENDING_DB)
            pending.delete()
            if (!tempDb.renameTo(pending)) {
                tempDb.copyTo(pending, overwrite = true)
                tempDb.delete()
            }
            writeOrDelete(parent, DesktopDbRegistry.PENDING_WAL, walBytes)
            writeOrDelete(parent, DesktopDbRegistry.PENDING_SHM, shmBytes)

            println(
                "[RiPlay-Backup] import: ripristino programmato da ${source.name} " +
                    "(${pending.length()} byte)"
            )
            ImportResult.Scheduled
        } catch (e: InvalidBackupException) {
            println("[RiPlay-Backup] import: backup non valido (${e.message})")
            ImportResult.Invalid(ds("settings.data.import_invalid"))
        } catch (e: Exception) {
            println("[RiPlay-Backup] import FALLITO: ${e.message}")
            ImportResult.Failed(e.message ?: e.javaClass.simpleName)
        } finally {
            tempDb.delete()
        }
    }

    /**
     * Estrae il DB dallo zip:
     *  - se c'è manifest.json -> nuovo formato `.riplaybak` (database.db
     *    validato per size/SHA-256; le entry vault/... non vengono lette);
     *  - altrimenti vecchio zip desktop legacy con data.db (+ -wal/-shm).
     */
    private fun extractFromZip(source: File, destDb: File): Pair<ByteArray?, ByteArray?> {
        ZipFile(source).use { zip ->
            val manifestEntry = zip.getEntry(MANIFEST_ENTRY)
            if (manifestEntry != null && !manifestEntry.isDirectory) {
                val expectation = parseNewBackupManifest(zip, manifestEntry)
                val dbEntry = zip.getEntry(FULL_DB_ENTRY)
                    ?: throw InvalidBackupException("missing $FULL_DB_ENTRY in full backup")
                if (dbEntry.isDirectory) {
                    throw InvalidBackupException("$FULL_DB_ENTRY is a directory")
                }

                val digest = MessageDigest.getInstance("SHA-256")
                var size = 0L
                zip.getInputStream(dbEntry).use { input ->
                    FileOutputStream(destDb).use { output ->
                        val buffer = ByteArray(COPY_BUFFER_SIZE)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            size += read
                        }
                        output.fd.sync()
                    }
                }
                val actualSha = digest.digest().toHex()
                if (size != expectation.size ||
                    !actualSha.equals(expectation.sha256, ignoreCase = true)
                ) {
                    destDb.delete()
                    throw InvalidBackupException("database size/checksum mismatch")
                }
                // Backup completo: il DB è autonomo, niente sidecar.
                return null to null
            }

            // Legacy desktop ZIP: data.db (+ eventuali -wal/-shm).
            var dbEntry: ZipEntry? = null
            var walEntry: ZipEntry? = null
            var shmEntry: ZipEntry? = null
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory) continue
                when (entry.name.substringAfterLast('/')) {
                    DB_ENTRY -> dbEntry = entry
                    "$DB_ENTRY-wal" -> walEntry = entry
                    "$DB_ENTRY-shm" -> shmEntry = entry
                }
            }
            val db = dbEntry ?: throw InvalidBackupException("missing $DB_ENTRY in zip")
            zip.getInputStream(db).use { input ->
                FileOutputStream(destDb).use { output -> input.copyTo(output) }
            }
            val wal = walEntry?.let { entry ->
                zip.getInputStream(entry).use { it.readBytes() }
            }
            val shm = shmEntry?.let { entry ->
                zip.getInputStream(entry).use { it.readBytes() }
            }
            return wal to shm
        }
    }

    private fun parseNewBackupManifest(
        zip: ZipFile,
        entry: ZipEntry
    ): NewBackupDbExpectation {
        if (entry.size > MAX_MANIFEST_BYTES) {
            throw InvalidBackupException("manifest too large")
        }
        val bytes = zip.getInputStream(entry).use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(4 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_MANIFEST_BYTES) {
                    throw InvalidBackupException("manifest too large")
                }
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        }

        val root = runCatching {
            Json.parseToJsonElement(String(bytes, Charsets.UTF_8)).jsonObject
        }.getOrNull() ?: throw InvalidBackupException("manifest invalid JSON")

        val format = root["format"]?.jsonPrimitive?.contentOrNull
        val version = root["formatVersion"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
        val database = root["database"]?.jsonObject
        val dbPath = database?.get("path")?.jsonPrimitive?.contentOrNull
        val size = database?.get("size")?.jsonPrimitive?.contentOrNull?.toLongOrNull()
        val sha256 = database?.get("sha256")?.jsonPrimitive?.contentOrNull

        if (format != BACKUP_FORMAT_ID ||
            version != BACKUP_FORMAT_VERSION ||
            dbPath != FULL_DB_ENTRY ||
            size == null || size <= 0L ||
            sha256.isNullOrBlank()
        ) {
            throw InvalidBackupException(
                "unsupported manifest (format=$format version=$version path=$dbPath)"
            )
        }
        return NewBackupDbExpectation(size = size, sha256 = sha256)
    }

    private fun writeOrDelete(parent: File, name: String, bytes: ByteArray?) {
        val target = File(parent, name)
        if (bytes != null) {
            target.writeBytes(bytes)
        } else {
            target.delete()
        }
    }

    private fun isValidSqliteFile(file: File): Boolean {
        if (!file.isFile || file.length() < 4096L) return false
        val head = runCatching { file.inputStream().use { it.readNBytes(15) } }
            .getOrNull() ?: return false
        return head.size >= 15 &&
            String(head, Charsets.ISO_8859_1).startsWith("SQLite format")
    }

    private fun ByteArray.toHex(): String = joinToString("") { byte -> "%02x".format(byte) }

    /** Percorso del db per la UI (info nella tab Dati). */
    fun dbPathLabel(): String = DesktopDbRegistry.databaseFilePath().absolutePath
}
