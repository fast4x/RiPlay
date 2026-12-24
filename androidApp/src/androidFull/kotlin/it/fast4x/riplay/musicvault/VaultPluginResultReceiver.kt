package it.fast4x.riplay.musicvault

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.utils.formatAsDuration
import it.fast4x.riplay.utils.getSafeDefaultDir
import it.fast4x.riplay.MainApplication
import it.fast4x.riplay.enums.MusicVaultState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream

/**
 * Receiver dei risultati del plugin esterno "MusicVault" (protocollo v1).
 *
 * Registrato nel manifest del flavor full (androidFull/AndroidManifest.xml),
 * exported: il plugin invia broadcast ESPLICITI verso EXTRA_CALLBACK_PACKAGE.
 *
 * Mappa gli eventi del protocollo sugli stati Music Vault:
 *   STARTED   -> DOWNLOADING
 *   PROGRESS  -> (solo log: lo stato resta DOWNLOADING, niente churn sul DB)
 *   COMPLETED -> eventuale import dei file (modalita' handoff), updateMusicVaultCompleted
 *   FAILED    -> FAILED
 */

const val DEFAULT_MUSICVAULT_DIRECTORY = "MusicVault"

class VaultPluginResultReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                handle(context, intent)
            } catch (e: Exception) {
                Timber.e("VaultPluginResultReceiver handle error: ${e.message}")
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun handle(context: Context, intent: Intent) {
        val songId = intent.getStringExtra(VaultPluginContract.EXTRA_SONG_ID) ?: return
        val requestId = intent.getStringExtra(VaultPluginContract.EXTRA_REQUEST_ID).orEmpty()
        val protocolVersion = intent.getIntExtra(VaultPluginContract.EXTRA_PROTOCOL_VERSION, 0)

        if (protocolVersion < VaultPluginContract.MIN_PROTOCOL_VERSION) {
            Timber.e("VaultPluginResultReceiver: protocollo non supportato v$protocolVersion (${intent.action})")
            return
        }

        // Anti-spoof + anti-esiti-tardivi: il request_id è un UUID generato da
        // RiPlay e inviato SOLO al service esplicito del plugin, quindi un'altra
        // app non può conoscerlo. Gli esiti di richieste annullate o vecchie
        // (request_id non più pendente) vengono scartati.
        if (!MusicVaultRequestStore.isPending(songId, requestId)) {
            Timber.w("VaultPluginResultReceiver ${intent.action} ignorato: request_id non pendente (song=$songId)")
            return
        }

        when (intent.action) {
            VaultPluginContract.ACTION_RESULT_STARTED -> onStarted(songId, requestId)
            VaultPluginContract.ACTION_RESULT_PROGRESS -> onProgress(songId, intent)
            VaultPluginContract.ACTION_RESULT_COMPLETED -> onCompleted(context, songId, requestId, intent)
            VaultPluginContract.ACTION_RESULT_FAILED -> onFailed(songId, requestId, intent)
            else -> {
                Timber.d("VaultPluginResultReceiver: azione ignota ${intent.action}")
                MusicVaultRequestStore.clear(songId)
            }
        }
    }

    private suspend fun currentState(songId: String): MusicVaultState =
        Database.song(songId).firstOrNull()?.musicVaultState ?: MusicVaultState.NONE

    private suspend fun onStarted(songId: String, requestId: String) {
        val state = currentState(songId)
        // DOWNLOADING è incluso per retrocompatibilità con le righe lasciate
        // dal vecchio worker interno.
        if (state != MusicVaultState.QUEUED && state != MusicVaultState.RUNNING &&
            state != MusicVaultState.DOWNLOADING) {
            Timber.d("VaultPluginResultReceiver STARTED ignorato ($songId stato=$state)")
            return
        }
        Timber.d("VaultPluginResultReceiver STARTED $songId requestId=$requestId")
        Database.updateMusicVaultState(songId, MusicVaultState.RUNNING)
    }

    private fun onProgress(songId: String, intent: Intent) {
        val progress = intent.getIntExtra(VaultPluginContract.EXTRA_PROGRESS, -1)
        Timber.d("VaultPluginResultReceiver PROGRESS $songId $progress%")
        // Nessuna persistenza: il progresso resta responsabilita' della notifica del plugin.
    }

    private suspend fun onCompleted(
        context: Context,
        songId: String,
        requestId: String,
        intent: Intent
    ) {
        val state = currentState(songId)
        if (state != MusicVaultState.QUEUED && state != MusicVaultState.RUNNING &&
            state != MusicVaultState.DOWNLOADING) {
            Timber.d("VaultPluginResultReceiver COMPLETED ignorato ($songId stato=$state)")
            MusicVaultRequestStore.clear(songId)
            return
        }

        val resultTitle = intent.getStringExtra(VaultPluginContract.EXTRA_RESULT_TITLE).orEmpty()
        val resultArtist = intent.getStringExtra(VaultPluginContract.EXTRA_RESULT_ARTIST).orEmpty()
        val durationSeconds = intent.getIntExtra(VaultPluginContract.EXTRA_DURATION_SECONDS, 0)

        // I nomi arrivano dal plugin: sanificati (niente separatori/traversal)
        // prima di essere usati su filesystem o SAF.
        val remoteFileName = sanitizeFileName(intent.getStringExtra(VaultPluginContract.EXTRA_FILE_NAME).orEmpty())
        val remoteThumbnailName = sanitizeFileName(intent.getStringExtra(VaultPluginContract.EXTRA_THUMBNAIL_FILE_NAME).orEmpty())
        val remoteFileUri = intent.getStringExtra(VaultPluginContract.EXTRA_FILE_URI).orEmpty()
        val remoteThumbnailUri = intent.getStringExtra(VaultPluginContract.EXTRA_THUMBNAIL_URI).orEmpty()

        // Modalita' handoff: import dei file dal FileProvider del plugin nella
        // cartella Vault di RiPlay (SAF -> content://, default -> nome file).
        // Direct legacy: i nomi arrivano gia' pronti e vengono validati sotto.
        val finalFileName = if (remoteFileUri.isNotBlank())
            importIntoVault(context, remoteFileUri.toUri(), remoteFileName, songId, isThumbnail = false)
        else remoteFileName.takeIf { it.isNotBlank() }

        val finalThumbnailName = if (remoteThumbnailUri.isNotBlank())
            importIntoVault(context, remoteThumbnailUri.toUri(), remoteThumbnailName, songId, isThumbnail = true)
        else remoteThumbnailName.takeIf { it.isNotBlank() }

        // Validazione con la STESSA logica usata in riproduzione: se il file
        // non e' risolvibile (o e' vuoto) non marchiamo COMPLETED (niente brani
        // "fantasma" o troncati).
        // Un nuovo file può non essere nell'indice SAF costruito in precedenza.
        MusicVaultRepository.invalidateCachedResolution(finalFileName)
        if (finalFileName.isNullOrBlank() ||
            MusicVaultRepository.resolveMusicVaultLocation(finalFileName) == null) {
            Timber.e("VaultPluginResultReceiver COMPLETED senza file valido per $songId: segno FAILED")
            MusicVaultRequestStore.clear(songId)
            Database.updateMusicVaultState(songId, MusicVaultState.FAILED)
            return
        }

        val previous = Database.song(songId).firstOrNull()

        // Stessa operazione che svolgeva MusicVaultWorker: inserisce (se
        // mancante) il brano con i metadati reali e marca il download completato.
        // Il DB viene aggiornato PRIMA di cancellare i file precedenti: se il
        // processo muore a meta', il nuovo file resta valido e referenziato.
        val song = Song(
            id = songId,
            title = resultTitle.ifBlank { songId },
            durationText = if (durationSeconds > 0) formatAsDuration(durationSeconds.toLong()) else null,
            thumbnailUrl = null,
            artistsText = resultArtist
        )
        Database.insert(song) // @Insert(IGNORE): non sovrascrive brani esistenti
        Database.updateMusicVaultCompleted(
            id = songId,
            fileName = finalFileName,
            thumbnailFileName = finalThumbnailName.orEmpty()
        )
        MusicVaultRequestStore.clear(songId)

        // Aggiorna subito lo snapshot in memoria usato dai MediaItem online:
        // il flow Room emetterà comunque a breve, ma così non c'è finestra in
        // cui un brano appena scaricato viene ancora instradato su YouTube.
        runCatching {
            Database.getSong(songId)?.let { completedSong ->
                MusicVaultRepository.updateCompletedSnapshot(completedSong)
            }
        }.onFailure {
            Timber.w(it, "VaultPluginResultReceiver: updateCompletedSnapshot failed for $songId")
        }

        // Se il brano aveva gia' un download con nomi diversi, elimina i file
        // precedenti per non lasciare orfani nella cartella Vault.
        if (previous != null) {
            if (!previous.musicVaultFileName.isNullOrBlank() &&
                previous.musicVaultFileName != finalFileName) {
                MusicVaultRepository.deleteFile(previous.musicVaultFileName)
            }
            if (!previous.musicVaultThumbnailFileName.isNullOrBlank() &&
                previous.musicVaultThumbnailFileName != finalThumbnailName) {
                MusicVaultRepository.deleteFile(previous.musicVaultThumbnailFileName)
            }
        }

        Timber.i("VaultPluginResultReceiver COMPLETED $songId fileName=$finalFileName requestId=$requestId")
        MusicVaultEvents.emit(
            MusicVaultEvent.Completed(
                songId = songId,
                fileName = finalFileName,
                thumbnailFileName = finalThumbnailName.orEmpty()
            )
        )
    }

    private suspend fun onFailed(songId: String, requestId: String, intent: Intent) {
        val state = currentState(songId)
        if (state != MusicVaultState.QUEUED && state != MusicVaultState.RUNNING &&
            state != MusicVaultState.DOWNLOADING) {
            Timber.d("VaultPluginResultReceiver FAILED ignorato ($songId stato=$state)")
            MusicVaultRequestStore.clear(songId)
            return
        }
        val message = intent.getStringExtra(VaultPluginContract.EXTRA_ERROR_MESSAGE).orEmpty()
        Timber.e("VaultPluginResultReceiver FAILED $songId requestId=$requestId message=$message")
        Database.updateMusicVaultState(songId, MusicVaultState.FAILED)
        MusicVaultRequestStore.clear(songId)
    }

    /**
     * Copia un file consegnato dal plugin (uri content:// del suo FileProvider)
     * nella cartella Music Vault configurata:
     *  - cartella SAF (content://): crea il documento e copia, ritorna l'uri stringa;
     *  - cartella file: copia nel directory sicuro e ritorna il solo nome file.
     *
     * Il nome viene sanificato (niente separatori/traversal) e reso univoco per
     * brano: due canzoni con lo stesso titolo non possono sovrascriversi o
     * condividere lo stesso file (e quindi cancellarsi a vicenda). Il file
     * viene scritto in modo "atomico" (tmp + rename) con verifica dei byte
     * copiati: un fallimento non lascia file troncati nella Vault.
     */
    private fun importIntoVault(
        context: Context,
        sourceUri: Uri,
        suggestedName: String,
        songId: String,
        isThumbnail: Boolean
    ): String? {
        val safeFinalName = uniqueVaultFileName(suggestedName, songId, isThumbnail)
        if (safeFinalName.isBlank()) {
            Timber.e("VaultPluginResultReceiver importIntoVault: nome file mancante/non valido")
            return null
        }

        var createdDocument: DocumentFile? = null
        var tmpFile: File? = null
        try {
            val savedPath = runCatching {
                (context.applicationContext as MainApplication)
                    .appSettingsManager.activeSettings.value.musicVaultPath
            }.getOrNull().orEmpty()

            val savedTreeUri = savedPath.takeIf { it.startsWith("content://") }?.toUri()
            val safTreeUsable = savedTreeUri != null &&
                ensurePersistedReadPermission(context, savedTreeUri)

            if (savedTreeUri != null && !safTreeUsable) {
                // Senza permesso persistente l'URI funzionerebbe solo fino al
                // riavvio del processo: salviamo nel default privato, sempre
                // risolvibile in futuro.
                Timber.w(
                    "VaultPluginResultReceiver importIntoVault: permesso SAF non persistente " +
                        "per $savedTreeUri, salvo nella cartella privata"
                )
            }

            if (savedTreeUri != null && safTreeUsable) {
                // CASO SAF: cartella scelta dall'utente
                val destDir = DocumentFile.fromTreeUri(context, savedTreeUri)
                if (destDir == null || !destDir.exists() || !destDir.canWrite()) {
                    Timber.e("VaultPluginResultReceiver importIntoVault: cartella SAF non accessibile")
                    return null
                }

                val mimeType = mimeTypeFor(safeFinalName, isThumbnail)
                val tempName = "$safeFinalName.part"
                val partFile = destDir.createFile(mimeType, tempName)
                if (partFile == null) {
                    Timber.e("VaultPluginResultReceiver importIntoVault: createFile null")
                    return null
                }
                createdDocument = partFile

                val copied = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    context.contentResolver.openOutputStream(partFile.uri)?.use { output ->
                        input.copyTo(output)
                    }
                } ?: 0L

                if (copied <= 0L) {
                    Timber.e("VaultPluginResultReceiver importIntoVault: copia SAF vuota, elimino ${partFile.uri}")
                    runCatching { partFile.delete() }
                    createdDocument = null
                    return null
                }

                // Rename verso il nome finale: se il provider non lo supporta
                // lasciamo il documento temporaneo (comunque valido e univoco).
                val finalUri = runCatching {
                    DocumentsContract.renameDocument(
                        context.contentResolver,
                        partFile.uri,
                        safeFinalName
                    )
                }.getOrNull()

                val resolvedUri = finalUri ?: partFile.uri
                createdDocument = null
                Timber.d(
                    "VaultPluginResultReceiver importIntoVault: copiato $copied byte (SAF) -> $resolvedUri"
                )
                return resolvedUri.toString()
            } else {
                // CASO file: cartella di default (privata) di RiPlay
                val destDir = getSafeDefaultDir(context, DEFAULT_MUSICVAULT_DIRECTORY)
                val destFile = File(destDir, safeFinalName)
                val tmp = File(destDir, ".$safeFinalName.${System.nanoTime()}.part")
                tmpFile = tmp

                val copied = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(tmp).use { output ->
                        val bytes = input.copyTo(output)
                        output.fd.sync()
                        bytes
                    }
                } ?: 0L

                if (copied <= 0L || tmp.length() <= 0L) {
                    Timber.e("VaultPluginResultReceiver importIntoVault: copia vuota, elimino ${tmp.name}")
                    runCatching { tmp.delete() }
                    tmpFile = null
                    return null
                }

                // Sostituzione atomica: rename diretto (su filesystem POSIX
                // sostituisce il file), con fallback copia+sync.
                val renamed = runCatching { tmp.renameTo(destFile) }.getOrDefault(false)
                if (!renamed) {
                    if (destFile.exists()) destFile.delete()
                    val renamedAfterDelete = runCatching { tmp.renameTo(destFile) }.getOrDefault(false)
                    if (!renamedAfterDelete) {
                        tmp.inputStream().use { input ->
                            FileOutputStream(destFile).use { output ->
                                input.copyTo(output)
                                output.fd.sync()
                            }
                        }
                        tmp.delete()
                    }
                }
                tmpFile = null

                if (!destFile.exists() || !destFile.isFile || destFile.length() <= 0L) {
                    Timber.e("VaultPluginResultReceiver importIntoVault: file finale non valido ${destFile.absolutePath}")
                    runCatching { destFile.delete() }
                    return null
                }

                Timber.d("VaultPluginResultReceiver importIntoVault: copiato $copied byte -> ${destFile.absolutePath}")
                return safeFinalName
            }
        } catch (e: Exception) {
            // Non lasciare documenti/file parziali
            runCatching { createdDocument?.delete() }
            runCatching { tmpFile?.delete() }
            Timber.e("VaultPluginResultReceiver importIntoVault error: ${e.message}")
            return null
        }
    }

    /**
     * Nome univoco e stabile per brano: base sanificata + songId (e suffisso
     * per la thumbnail) + estensione originale. Evita collisioni tra titoli
     * uguali e rende sicura la cancellazione per singolo brano.
     */
    private fun uniqueVaultFileName(suggestedName: String, songId: String, isThumbnail: Boolean): String {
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
        val idPart = sanitizeId(songId)
        val suffix = if (isThumbnail) "_${idPart}_thumb" else "_$idPart"
        // Limite prudente in caratteri: alcuni filesystem/SAF contano i byte UTF-8.
        val finalBase = base.take(60) + suffix
        return "$finalBase$rawExt"
    }

    private fun sanitizeId(raw: String): String =
        raw.map { ch ->
            if (ch.isLetterOrDigit() || ch == '-' || ch == '_') ch else '_'
        }.joinToString("").take(64).ifBlank { "song" }

    private fun hasPersistedReadPermission(context: Context, treeUri: Uri): Boolean =
        context.contentResolver.persistedUriPermissions.any { permission ->
            permission.isReadPermission && permission.uri.toString() == treeUri.toString()
        }

    /**
     * Verifica che il permesso SAF sia persistente (sopravvive a riavvio/app
     * update). Se manca tenta di acquisirlo; il chiamante usa il fallback
     * privato quando non è possibile.
     */
    private fun ensurePersistedReadPermission(context: Context, treeUri: Uri): Boolean {
        if (hasPersistedReadPermission(context, treeUri)) return true
        return runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }.isSuccess && hasPersistedReadPermission(context, treeUri)
    }

    /**
     * Riduce il nome ricevuto dal plugin al solo basename, scartando path
     * traversal: il plugin (o un'app che si spaccia per lui) non deve poter
     * scrivere/cancellare fuori dalla cartella Vault.
     */
    private fun sanitizeFileName(raw: String): String {
        if (raw.isBlank()) return ""
        val base = raw.replace('\\', '/').substringAfterLast('/').trim()
        if (base.isEmpty() || base == "." || base == "..") return ""
        return base
    }

    private fun mimeTypeFor(fileName: String, isThumbnail: Boolean): String {
        if (isThumbnail || fileName.endsWith(".jpg", true) || fileName.endsWith(".jpeg", true)) {
            return "image/jpeg"
        }
        return when {
            fileName.endsWith(".webm", true) -> "audio/webm"
            fileName.endsWith(".m4a", true)  -> "audio/mp4"
            fileName.endsWith(".mp3", true)  -> "audio/mpeg"
            fileName.endsWith(".opus", true) -> "audio/opus"
            fileName.endsWith(".mp4", true)  -> "video/mp4"
            else -> "application/octet-stream"
        }
    }
}
