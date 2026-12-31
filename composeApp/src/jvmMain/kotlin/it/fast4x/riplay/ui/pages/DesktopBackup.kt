package it.fast4x.riplay.ui.pages

import androidx.compose.ui.awt.ComposeWindow
import androidx.room.execSQL
import androidx.room.useWriterConnection
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.DesktopDbRegistry
import it.fast4x.riplay.i18n.ds
import it.fast4x.riplay.musicvault.DesktopMusicVaultRepository
import it.fast4x.riplay.musicvault.DesktopVaultRestore
import it.fast4x.riplay.utils.DesktopUpdateChecker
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
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * BACKUP/RESTORE del database desktop e del Music Vault (tab Dati).
 *
 * ESPORTA: archivio `.riplaybak` compatibile con il formato completo Android
 * (`manifest.json` + `database.db` + eventuali `vault/audio/...` e
 * `vault/thumbnails/...` con SHA-256 per ogni file). Il database e' uno snapshot
 * VACUUM INTO autonomo.
 *
 * IMPORTA: il formato e' riconosciuto dal CONTENUTO:
 *   - raw SQLite `.db` (header "SQLite format 3") -> usato direttamente;
 *   - backup completo `.riplaybak` (ZIP con manifest.json + database.db
 *     + vault/...): DB estratto dopo validazione manifest/size/SHA-256, file
 *     Vault estratti in staging sicuro (zip-slip, path containment, size/SHA)
 *     e promossi a ripristino PENDENTE;
 *   - legacy desktop ZIP (contiene `data.db`, optional `-wal`/`-shm`).
 *
 * DB e file Vault vengono applicati al PROSSIMO AVVIO da DesktopDbRegistry
 * (prima che Room apra il file) e DesktopVaultRestore, senza lock su Windows.
 */
object DesktopBackup {

    private const val DB_ENTRY = "data.db"
    private const val FULL_DB_ENTRY = "database.db"
    private const val MANIFEST_ENTRY = "manifest.json"
    private const val BACKUP_FORMAT_ID = "riplay-backup"
    private const val BACKUP_FORMAT_VERSION = 2
    private const val VAULT_AUDIO_PREFIX = "vault/audio/"
    private const val VAULT_THUMBNAILS_PREFIX = "vault/thumbnails/"
    private const val VAULT_KIND_AUDIO = "audio"
    private const val VAULT_KIND_THUMBNAIL = "thumbnail"
    private const val MAX_MANIFEST_BYTES = 5 * 1024 * 1024
    private const val MAX_VAULT_FILES = 50_000
    private const val MAX_VAULT_TOTAL_BYTES = 100L * 1024L * 1024L * 1024L
    private const val COPY_BUFFER_SIZE = 64 * 1024
    private val SHA256_RE = Regex("^[a-f0-9]{64}$")

    sealed interface ImportResult {
        data object Cancelled : ImportResult
        data object Scheduled : ImportResult
        data class Invalid(val reason: String) : ImportResult
        data class Failed(val error: String) : ImportResult
    }

    private class InvalidBackupException(message: String) : Exception(message)

    private data class NewBackupDbExpectation(
        val size: Long,
        val sha256: String,
        val vaultFiles: List<NewBackupVaultExpectation>
    )

    private data class NewBackupVaultExpectation(
        val songId: String,
        val kind: String,
        val fileName: String,
        val archivePath: String,
        val size: Long,
        val sha256: String
    )

    private data class ZipExtractResult(
        val wal: ByteArray?,
        val shm: ByteArray?,
        /** Staging dei file Vault (solo backup completo), da promuovere a fine import. */
        val tempVaultDir: File?,
        val fullBackup: Boolean
    )

    private fun parentWindow(): Frame? =
        runCatching {
            Window.getWindows().filterIsInstance<ComposeWindow>().firstOrNull()
        }.getOrNull()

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
     * Esporta DB + file Music Vault in un archivio `.riplaybak` compatibile
     * con Android. Ritorna il percorso o null (annullato).
     */
    suspend fun exportBackup(): String? {
        val dbFile = DesktopDbRegistry.databaseFilePath()
        checkpointWal()
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
        val pick = withContext(Dispatchers.Main) {
            pickPath(ds("settings.data.export_backup"), FileDialog.SAVE, "RiPlay-backup-$stamp.riplaybak")
        } ?: return null
        return try {
            var target = File(pick.first, pick.second)
            if (!target.name.endsWith(".riplaybak", ignoreCase = true)) {
                target = File(target.parentFile, target.name + ".riplaybak")
            }

            withContext(Dispatchers.IO) {
                val tmpDb = File.createTempFile("riplay-vacuum", ".db")
                val stagingZip = File.createTempFile("riplay-backup", ".zip")
                try {
                    runCatching {
                        tmpDb.delete()
                        DesktopDbRegistry.instance.useWriterConnection { conn ->
                            conn.execSQL("VACUUM INTO '${tmpDb.absolutePath.replace("'", "''")}'")
                        }
                    }.recoverCatching {
                        dbFile.copyTo(tmpDb, overwrite = true)
                    }
                    writeFullBackupZip(stagingZip, tmpDb)
                    stagingZip.copyTo(target, overwrite = true)
                } finally {
                    tmpDb.delete()
                    stagingZip.delete()
                }
            }
            println("[RiPlay-Backup] esportato in ${target.absolutePath}")
            target.absolutePath
        } catch (e: Exception) {
            println("[RiPlay-Backup] export FALLITO: ${e.message}")
            throw e
        }
    }

    private suspend fun writeFullBackupZip(zipFile: File, dbFile: File) {
        val songs = runCatching { Database.musicVaultSongs().first() }.getOrDefault(emptyList())
        val audioToSong = mutableMapOf<String, String>()
        val thumbToSong = mutableMapOf<String, String>()
        for (song in songs) {
            song.musicVaultFileName?.takeIf { it.isNotBlank() }?.let {
                audioToSong[DesktopMusicVaultRepository.sanitizeFileName(it).lowercase()] = song.id
            }
            song.musicVaultThumbnailFileName?.takeIf { it.isNotBlank() }?.let {
                thumbToSong[DesktopMusicVaultRepository.sanitizeFileName(it).lowercase()] = song.id
            }
        }

        val vaultDir = DesktopMusicVaultRepository.vaultDir()
        val vaultFiles = vaultDir.listFiles()
            ?.filter { it.isFile && it.length() > 0L && !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() }
            .orEmpty()

        val vaultEntries = ArrayList<JsonObject>()
        ZipOutputStream(FileOutputStream(zipFile).buffered()).use { zip ->
            for (file in vaultFiles) {
                val safeName = DesktopMusicVaultRepository.sanitizeFileName(file.name)
                if (safeName.isBlank()) continue
                val key = safeName.lowercase()
                val isThumb = key in thumbToSong || (!key.contains("_thumb") && hasImageExtension(safeName) && key !in audioToSong)
                val kind = if (isThumb) VAULT_KIND_THUMBNAIL else VAULT_KIND_AUDIO
                val songId = (if (isThumb) thumbToSong[key] else audioToSong[key]) ?: safeName
                val archivePath = (if (isThumb) VAULT_THUMBNAILS_PREFIX else VAULT_AUDIO_PREFIX) + safeName
                val (size, sha) = writeZipEntry(zip, archivePath, file)
                vaultEntries += buildJsonObject {
                    put("songId", songId)
                    put("kind", kind)
                    put("fileName", safeName)
                    put("archivePath", archivePath)
                    put("size", size)
                    put("sha256", sha)
                }
            }

            val (dbSize, dbSha) = writeZipEntry(zip, FULL_DB_ENTRY, dbFile)
            val manifest = buildJsonObject {
                put("format", BACKUP_FORMAT_ID)
                put("formatVersion", BACKUP_FORMAT_VERSION)
                put("createdAt", java.time.Instant.now().toString())
                put(
                    "appVersion",
                    runCatching { DesktopUpdateChecker.localVersion }.getOrNull() ?: "desktop"
                )
                put("dbSchemaVersion", 0)
                put(
                    "database",
                    buildJsonObject {
                        put("path", FULL_DB_ENTRY)
                        put("size", dbSize)
                        put("sha256", dbSha)
                    }
                )
                put("vaultFiles", JsonArray(vaultEntries))
                put("missingVaultFiles", JsonArray(emptyList()))
            }
            val manifestBytes = Json.encodeToString(JsonObject.serializer(), manifest)
                .toByteArray(Charsets.UTF_8)
            zip.putNextEntry(ZipEntry(MANIFEST_ENTRY))
            zip.write(manifestBytes)
            zip.closeEntry()
        }
        println("[RiPlay-Backup] archivio completo: ${vaultFiles.size} file Vault")
    }

    private fun writeZipEntry(zip: ZipOutputStream, name: String, source: File): Pair<Long, String> {
        zip.putNextEntry(ZipEntry(name))
        val digest = MessageDigest.getInstance("SHA-256")
        var size = 0L
        source.inputStream().use { input ->
            val buffer = ByteArray(COPY_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                zip.write(buffer, 0, read)
                digest.update(buffer, 0, read)
                size += read
            }
        }
        zip.closeEntry()
        return size to digest.digest().toHex()
    }

    private fun hasImageExtension(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")
    }

    /**
     * Importa un backup: raw `.db`, completo `.riplaybak` (DB + file Vault)
     * oppure vecchio zip desktop legacy. Estrazione a ripristino PENDENTE.
     */
    suspend fun importBackup(): ImportResult {
        val pick = withContext(Dispatchers.Main) {
            pickPath(ds("settings.data.import_backup"), FileDialog.LOAD)
        } ?: return ImportResult.Cancelled
        val source = File(pick.first, pick.second)
        return withContext(Dispatchers.IO) { extractToPending(source) }
    }

    suspend fun scheduleRestoreFromExternalFile(source: File): String? {
        val result = withContext(Dispatchers.IO) { extractToPending(source) }
        return when (result) {
            ImportResult.Scheduled -> null
            is ImportResult.Invalid -> result.reason
            is ImportResult.Failed -> result.error
            ImportResult.Cancelled -> null
        }
    }

    private fun extractToPending(source: File): ImportResult {
        val dbFile = DesktopDbRegistry.databaseFilePath()
        val parent = dbFile.parentFile
        if (!source.isFile) return ImportResult.Invalid(ds("settings.data.import_invalid"))

        val tempDb = File(parent, "${DesktopDbRegistry.PENDING_DB}.importing")
        tempDb.delete()

        var walBytes: ByteArray? = null
        var shmBytes: ByteArray? = null
        var tempVaultDir: File? = null
        var fullBackup = false
        var committed = false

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
                val result = extractFromZip(source, tempDb)
                walBytes = result.wal
                shmBytes = result.shm
                tempVaultDir = result.tempVaultDir
                fullBackup = result.fullBackup
            } else {
                source.inputStream().use { input ->
                    FileOutputStream(tempDb).use { output -> input.copyTo(output) }
                }
            }

            if (!isValidSqliteFile(tempDb)) {
                println("[RiPlay-Backup] import: file estratto non e' un DB SQLite valido (${source.name})")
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

            if (fullBackup && tempVaultDir != null) {
                DesktopVaultRestore.stage(tempVaultDir)
                tempVaultDir = null
            } else {
                DesktopVaultRestore.clearPending()
            }
            committed = true

            println(
                "[RiPlay-Backup] import: ripristino programmato da ${source.name} " +
                    "(${pending.length()} byte)" + if (fullBackup) " [con file Vault]" else ""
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
            if (!committed && tempVaultDir != null) tempVaultDir.deleteRecursively()
        }
    }

    /**
     * Estrae il DB dallo zip:
     *  - se c'e' manifest.json -> backup completo `.riplaybak` (database.db
     *    validato per size/SHA-256; file Vault estratti in staging sicuro);
     *  - altrimenti vecchio zip desktop legacy con data.db (+ -wal/-shm).
     */
    private fun extractFromZip(source: File, destDb: File): ZipExtractResult {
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

                val tempVaultDir = if (expectation.vaultFiles.isNotEmpty()) {
                    val dir = DesktopVaultRestore.createTempDir()
                    try {
                        extractVaultFiles(zip, expectation.vaultFiles, dir)
                        dir
                    } catch (t: Throwable) {
                        dir.deleteRecursively()
                        throw t
                    }
                } else null
                return ZipExtractResult(null, null, tempVaultDir, fullBackup = true)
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
            return ZipExtractResult(wal, shm, null, fullBackup = false)
        }
    }

    private fun extractVaultFiles(
        zip: ZipFile,
        vaultFiles: List<NewBackupVaultExpectation>,
        tempVaultDir: File
    ) {
        val canonicalDir = tempVaultDir.canonicalFile
        if (!canonicalDir.exists()) canonicalDir.mkdirs()
        var totalBytes = 0L
        val usedNames = mutableSetOf<String>()
        for (expectation in vaultFiles) {
            val entry = zip.getEntry(expectation.archivePath)
                ?: throw InvalidBackupException("missing vault entry ${expectation.archivePath}")
            if (entry.isDirectory) {
                throw InvalidBackupException("vault entry is a directory: ${expectation.archivePath}")
            }
            val base = DesktopMusicVaultRepository.sanitizeFileName(expectation.fileName)
                .ifBlank { DesktopMusicVaultRepository.sanitizeFileName(expectation.archivePath.substringAfterLast('/')) }
            if (base.isBlank()) {
                throw InvalidBackupException("invalid vault file name: ${expectation.archivePath}")
            }
            var candidate = base
            var counter = 1
            while (!usedNames.add(candidate.lowercase())) {
                val dot = base.lastIndexOf('.')
                candidate = if (dot > 0) {
                    "${base.substring(0, dot)}_$counter${base.substring(dot)}"
                } else {
                    "${base}_$counter"
                }
                counter++
            }
            val dest = File(canonicalDir, candidate).canonicalFile
            if (dest.parentFile != canonicalDir) {
                throw InvalidBackupException("vault path escape: ${expectation.archivePath}")
            }
            val digest = MessageDigest.getInstance("SHA-256")
            var size = 0L
            zip.getInputStream(entry).use { input ->
                FileOutputStream(dest).use { output ->
                    val buffer = ByteArray(COPY_BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        size += read
                        totalBytes += read
                        if (totalBytes > MAX_VAULT_TOTAL_BYTES) {
                            throw InvalidBackupException("vault content too large")
                        }
                    }
                    output.fd.sync()
                }
            }
            val sha = digest.digest().toHex()
            if (size != expectation.size || !sha.equals(expectation.sha256, ignoreCase = true)) {
                throw InvalidBackupException("vault entry size/checksum mismatch: ${expectation.archivePath}")
            }
        }
        println("[RiPlay-Backup] file Vault estratti in staging: ${vaultFiles.size}")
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

        val vaultFiles = mutableListOf<NewBackupVaultExpectation>()
        val vaultArray = root["vaultFiles"]?.let { runCatching { it.jsonArray }.getOrNull() }
        if (vaultArray != null) {
            if (vaultArray.size > MAX_VAULT_FILES) {
                throw InvalidBackupException("too many vault files in manifest")
            }
            for (element in vaultArray) {
                val obj = runCatching { element.jsonObject }.getOrNull()
                    ?: throw InvalidBackupException("invalid vault file entry")
                val songId = obj["songId"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val kind = obj["kind"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val fileName = obj["fileName"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val archivePath = obj["archivePath"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val fileSize = obj["size"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: -1L
                val fileSha = obj["sha256"]?.jsonPrimitive?.contentOrNull.orEmpty().lowercase()
                if (kind != VAULT_KIND_AUDIO && kind != VAULT_KIND_THUMBNAIL) {
                    throw InvalidBackupException("invalid vault kind: $kind")
                }
                if (!isAllowedVaultArchivePath(archivePath)) {
                    throw InvalidBackupException("vault entry not allowed: $archivePath")
                }
                if (fileSize < 0L || !SHA256_RE.matches(fileSha)) {
                    throw InvalidBackupException("invalid vault entry metadata: $archivePath")
                }
                vaultFiles += NewBackupVaultExpectation(
                    songId = songId,
                    kind = kind,
                    fileName = fileName,
                    archivePath = archivePath,
                    size = fileSize,
                    sha256 = fileSha
                )
            }
        }
        return NewBackupDbExpectation(size = size, sha256 = sha256, vaultFiles = vaultFiles)
    }

    private fun isAllowedVaultArchivePath(path: String): Boolean {
        val remainder = when {
            path.startsWith(VAULT_AUDIO_PREFIX) -> path.removePrefix(VAULT_AUDIO_PREFIX)
            path.startsWith(VAULT_THUMBNAILS_PREFIX) -> path.removePrefix(VAULT_THUMBNAILS_PREFIX)
            else -> return false
        }
        if (remainder.isEmpty() || remainder.contains('/') || remainder.contains('\\')) return false
        return DesktopMusicVaultRepository.sanitizeFileName(remainder) == remainder &&
            remainder != "." && remainder != ".."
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
