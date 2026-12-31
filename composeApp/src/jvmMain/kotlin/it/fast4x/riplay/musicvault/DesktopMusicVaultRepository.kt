package it.fast4x.riplay.musicvault

import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.enums.MusicVaultState
import it.fast4x.riplay.plugins.DesktopPluginSettings
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

/**
 * Music Vault lato desktop: cartella locale gestita da RiPlay, import
 * atomico dei file consegnati dal plugin e risoluzione dei file per la
 * riproduzione/UI.
 *
 * Non serve SAF/FileProvider: tutto vive nel file system dell'utente.
 */
object DesktopMusicVaultRepository {

    const val DEFAULT_DIRECTORY_NAME = "MusicVault"

    fun vaultDir(): File = DesktopPluginSettings.vaultDir()

    fun resolveFile(fileName: String?): File? {
        val safe = sanitizeFileName(fileName.orEmpty())
        if (safe.isBlank()) return null
        val dir = runCatching { vaultDir().canonicalFile }.getOrNull() ?: return null
        val file = runCatching { File(dir, safe).canonicalFile }.getOrNull() ?: return null
        if (file.parentFile != dir) return null
        return file.takeIf { it.isFile && it.length() > 0L }
    }

    fun fileExists(song: Song): Boolean = resolveFile(song.musicVaultFileName) != null

    /** true se il brano e' scaricato nella Vault e il file esiste ancora. */
    fun isPlayable(song: Song?): Boolean {
        if (song == null) return false
        val state = song.musicVaultState
        if (state != MusicVaultState.COMPLETED && state != MusicVaultState.FILE_MISSING) return false
        return resolveFile(song.musicVaultFileName) != null
    }

    /** Stato effettivo per la UI (COMPLETED con file sparito => FILE_MISSING). */
    fun effectiveState(song: Song?): MusicVaultState {
        val state = song?.musicVaultState ?: MusicVaultState.NONE
        return if (state == MusicVaultState.COMPLETED && !fileExists(song!!)) {
            MusicVaultState.FILE_MISSING
        } else {
            state
        }
    }

    /**
     * Importa un file consegnato dal plugin (path locale nello staging) nella
     * cartella Vault, con nome univoco per brano e scrittura atomica.
     *
     * @return nome file finale nella Vault, oppure null in caso di errore.
     */
    fun importFile(
        sourcePath: String,
        suggestedName: String,
        songId: String,
        isThumbnail: Boolean
    ): String? {
        val source = runCatching { File(sourcePath) }.getOrNull()
        if (source == null || !source.isFile || source.length() <= 0L) return null
        val vault = vaultDir()
        if (!vault.exists() && !vault.mkdirs()) return null

        val name = suggestedName.ifBlank { source.name }
        val finalName = uniqueVaultFileName(name, songId, isThumbnail)
        if (finalName.isBlank()) return null

        val dest = File(vault, finalName)
        val tmp = File(vault, ".${finalName}.importing-${UUID.randomUUID()}")
        return try {
            source.inputStream().use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            if (tmp.length() != source.length()) {
                tmp.delete()
                return null
            }
            try {
                Files.move(
                    tmp.toPath(),
                    dest.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
                )
            } catch (_: Exception) {
                Files.move(tmp.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            finalName
        } catch (t: Throwable) {
            println("[RiPlay-MusicVault] import fallito (${source.name}): ${t.message}")
            tmp.delete()
            null
        }
    }

    fun deleteFile(fileName: String?) {
        val safe = sanitizeFileName(fileName.orEmpty())
        if (safe.isBlank()) return
        runCatching { resolveFile(safe)?.delete() }
    }

    fun deleteFiles(song: Song) {
        deleteFile(song.musicVaultFileName)
        deleteFile(song.musicVaultThumbnailFileName)
    }

    fun thumbnailFile(song: Song): File? = resolveFile(song.musicVaultThumbnailFileName)

    /**
     * Nome univoco nella Vault: stesso schema di Android
     * (`<base>_<songId>[_thumb].<ext>`) per non far sovrascrivere brani con lo
     * stesso titolo.
     */
    fun uniqueVaultFileName(suggestedName: String, songId: String, isThumbnail: Boolean): String {
        val safeName = sanitizeFileName(suggestedName)
        if (safeName.isBlank()) return ""
        val dot = safeName.lastIndexOf('.')
        val rawBase = if (dot > 0) safeName.substring(0, dot) else safeName
        val rawExt = if (dot > 0) safeName.substring(dot) else ""
        val base = rawBase
            .map { ch -> if (ch in "\\/:*?\"<>|" || ch.code < 0x20) '_' else ch }
            .joinToString("")
            .trim()
            .trimEnd('.', ' ')
            .ifBlank { "track" }
        val idPart = songId.map { ch ->
            if (ch.isLetterOrDigit() || ch == '-' || ch == '_') ch else '_'
        }.joinToString("").take(64).ifBlank { "song" }
        val suffix = if (isThumbnail) "_${idPart}_thumb" else "_$idPart"
        val finalBase = base.take(60) + suffix
        return "$finalBase$rawExt"
    }

    /** Riduce il nome al solo basename, scartando path traversal. */
    fun sanitizeFileName(raw: String): String {
        if (raw.isBlank()) return ""
        val base = raw.replace('\\', '/').substringAfterLast('/').trim()
        if (base.isEmpty() || base == "." || base == "..") return ""
        return base
    }
}
