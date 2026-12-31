package it.fast4x.riplay.musicvault

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

/**
 * Ripristino differito dei file Music Vault contenuti in un backup completo.
 *
 * Il DB viene applicato da [it.fast4x.riplay.data.DesktopDbRegistry] al
 * prossimo avvio (prima che Room apra il file); i file del Vault seguono lo
 * stesso ciclo: [DesktopBackup] li estrae in modo sicuro in una cartella
 * temporanea, li promuove qui come PENDING e all'avvio successivo vengono
 * spostati nella cartella Vault configurata.
 */
object DesktopVaultRestore {

    private fun riplayDir(): File = File(System.getProperty("user.home"), ".riplay")

    fun pendingDir(): File = riplayDir().resolve("vault-restore-pending")

    /** Cartella temporanea (stessa unita' del pending per rename atomico). */
    fun createTempDir(): File {
        val dir = File(riplayDir(), ".vault-restore-tmp-${UUID.randomUUID()}")
        dir.mkdirs()
        return dir
    }

    /** Promuove la cartella temporanea a pending (sostituendo un pending precedente). */
    fun stage(tempDir: File) {
        val pending = pendingDir()
        if (pending.exists()) pending.deleteRecursively()
        val hasFiles = tempDir.isDirectory &&
            tempDir.listFiles()?.any { it.isFile } == true
        if (!hasFiles) {
            tempDir.deleteRecursively()
            return
        }
        tempDir.parentFile?.mkdirs()
        if (!tempDir.renameTo(pending)) {
            copyDir(tempDir, pending)
            tempDir.deleteRecursively()
        }
        println("[RiPlay-Backup] file Vault in attesa di ripristino: ${pending.listFiles()?.size ?: 0}")
    }

    fun clearPending() {
        val pending = pendingDir()
        if (pending.exists()) pending.deleteRecursively()
    }

    /**
     * Applica i file Vault in attesa (chiamato dopo il ripristino del DB).
     * I nomi sono ridotti al solo basename e risolti dentro la cartella Vault:
     * nessun path esterno puo' essere scritto.
     */
    fun applyPending() {
        val pending = pendingDir()
        if (!pending.isDirectory) return
        val vault = runCatching { DesktopMusicVaultRepository.vaultDir().canonicalFile }
            .getOrNull()
        if (vault == null) {
            println("[RiPlay-Backup] Vault non risolvibile, ripristino file annullato")
            return
        }
        if (!vault.exists()) vault.mkdirs()
        var moved = 0
        var failed = 0
        val files = pending.listFiles()?.filter { it.isFile }.orEmpty()
        for (file in files) {
            val safeName = DesktopMusicVaultRepository.sanitizeFileName(file.name)
            if (safeName.isBlank()) continue
            val target = runCatching { File(vault, safeName).canonicalFile }.getOrNull()
            if (target == null || target.parentFile != vault) {
                failed++
                continue
            }
            val ok = runCatching {
                Files.move(
                    file.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
                )
                true
            }.getOrDefault(false)
            if (ok) moved++ else failed++
        }
        pending.deleteRecursively()
        println("[RiPlay-Backup] file Vault ripristinati: $moved (falliti: $failed) in ${vault.absolutePath}")
    }

    private fun copyDir(source: File, target: File) {
        target.mkdirs()
        source.listFiles().orEmpty().forEach { file ->
            if (file.isFile) {
                file.copyTo(File(target, file.name), overwrite = true)
            }
        }
    }
}
