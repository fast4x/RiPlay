package it.fast4x.riplay.musicvault

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.utils.appContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
import androidx.core.net.toUri
import it.fast4x.riplay.MainApplication
import it.fast4x.riplay.utils.getSafeDefaultDir
import timber.log.Timber

object MusicVaultRepository {

    val appSettingsManager = (appContext() as MainApplication).appSettingsManager
    private fun getSavedPath(): String? {
        val path = appSettingsManager.activeSettings.value.musicVaultPath
        return path.takeIf { it?.isNotBlank() == true }
    }

    fun getOutputDir(): String {
        val savedPath = getSavedPath()

        return if (savedPath != null && savedPath.startsWith("content://")) {
            // L'utente ha scelto una cartella esterna: converto per yt-dlp
            DocumentFile.fromTreeUri(appContext(), savedPath.toUri())
                ?.let { getRealPathFromUri(appContext(), it.uri) }
                ?: getSafeDefaultDir(appContext(), DEFAULT_MUSICVAULT_DIRECTORY).absolutePath
        } else {
            // L'utente non ha scelto niente (""), o ha resettato: uso la cartella sicura dell'app
            getSafeDefaultDir(appContext(), DEFAULT_MUSICVAULT_DIRECTORY).absolutePath
        }
    }

    fun getOutputUri(): Uri? {
        val savedPath = getSavedPath()

        return if (savedPath != null && savedPath.startsWith("content://")) {
            Timber.d("MusicVaultRepository getOutputUri: savedPath $savedPath")
            // Cartella esterna: ritorno l'URI content://
            savedPath.toUri()
        } else {
            // Cartella di default: ritorno l'URI file:// della cartella dell'app
            val uri = Uri.fromFile(getSafeDefaultDir(appContext(), DEFAULT_MUSICVAULT_DIRECTORY))
            Timber.d("MusicVaultRepository getOutputUri: uri $uri")
            uri
        }
    }

    private fun getRealPathFromUri(context: Context, uri: Uri): String? {
        return DocumentFile.fromTreeUri(context, uri)?.uri?.let { treeUri ->
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val split = docId.split(":")
            val type = split[0]
            if (type.equals("primary", ignoreCase = true)) {
                "${Environment.getExternalStorageDirectory()}/${split.getOrNull(1) ?: ""}"
            } else {
                // SD card o percorso secondario
                "/storage/$type/${split.getOrNull(1) ?: ""}"
            }
        }
    }

    /**
     * Risolve la localizzazione fisica di un file del Vault.
     *
     * È l'UNICA fonte di verità per capire dove si trova un file scaricato dal
     * plugin: va usata da riproduzione, UI, coda, cast e bridge invece di
     * comporre a mano `File(getOutputDir(), fileName)`.
     *
     * Ordine di ricerca per i nomi file relativi:
     *  1. cartella privata di default (`filesDir/MusicVault`, modalità handoff);
     *  2. path pubblico derivato dalla cartella SAF configurata
     *     (retrocompatibilità con i download in modalità "direct");
     *  3. ricerca per nome dentro la cartella SAF configurata
     *     (retrocompatibilità con i download "direct" scritti dal plugin).
     *
     * @return [Uri] per i documenti SAF, [File] per i file su filesystem,
     *         `null` se il file non esiste o non è accessibile.
     */
    fun resolveMusicVaultLocation(fileName: String?): Any? {
        if (fileName.isNullOrBlank()) return null
        val context = appContext()

        return when {
            fileName.startsWith("content://") -> runCatching {
                DocumentFile.fromSingleUri(context, fileName.toUri())
                    ?.takeIf { it.exists() }
                    ?.uri
            }.getOrNull()

            fileName.startsWith("file://") -> runCatching {
                fileName.toUri().path?.let { path -> File(path).takeIf { it.exists() } }
            }.getOrNull()

            fileName.startsWith("/") -> File(fileName).takeIf { it.exists() }

            else -> {
                // 1) cartella privata di default (handoff)
                File(getSafeDefaultDir(context, DEFAULT_MUSICVAULT_DIRECTORY), fileName)
                    .takeIf { it.exists() }
                // 2) path pubblico risolto dalla cartella SAF configurata
                    ?: runCatching {
                        File(getOutputDir(), fileName).takeIf { it.exists() }
                    }.getOrNull()
                // 3) ricerca nel tree SAF configurato
                    ?: findInVaultTree(context, fileName)
            }
        }
    }

    /** Variante [Uri] di [resolveMusicVaultLocation] per MediaItem/ExoPlayer. */
    fun resolveMusicVaultUri(fileName: String?): Uri? =
        when (val location = resolveMusicVaultLocation(fileName)) {
            is Uri -> location
            is File -> Uri.fromFile(location)
            else -> null
        }

    fun resolveMusicVaultUri(song: Song): Uri? =
        resolveMusicVaultUri(song.musicVaultFileName)

    /** true se il file audio del brano è presente e leggibile. */
    fun fileExists(song: Song): Boolean =
        resolveMusicVaultLocation(song.musicVaultFileName) != null

    fun getSongs(): Flow<List<Song>> =
        Database.musicVaultSongs()
            .map { songs ->
                songs.filter { song ->
                    resolveMusicVaultLocation(song.musicVaultFileName) != null
                }
            }

    /** Uri della thumbnail locale del Vault, se presente (altrimenti null). */
    fun resolveThumbnailUri(song: Song): Uri? =
        resolveMusicVaultUri(song.musicVaultThumbnailFileName)

    fun deleteFiles(song: Song) {
        deleteFile(song.musicVaultFileName)
        deleteFile(song.musicVaultThumbnailFileName)
    }

    /** Usato dal DataSource ExoPlayer: ritorna [Uri] o [File] (o null). */
    fun resolveAudioFile(song: Song): Any? =
        resolveMusicVaultLocation(song.musicVaultFileName)

    fun deleteFile(fileName: String?) {
        if (fileName.isNullOrEmpty()) return
        val context = appContext()

        when {
            fileName.startsWith("content://") -> {
                // Cancella tramite SAF
                try {
                    DocumentFile.fromSingleUri(context, fileName.toUri())?.delete()
                } catch (e: Exception) {
                    Timber.e("MusicVault deleteFile SAF error: ${e.message}")
                }
            }
            fileName.startsWith("/") || fileName.startsWith("file://") -> {
                // Cancella path assoluto
                runCatching {
                    val file = if (fileName.startsWith("file://")) File(fileName.toUri().path!!) else File(fileName)
                    file.delete()
                }
            }
            else -> {
                // Cartella di default (handoff)
                runCatching {
                    File(getSafeDefaultDir(context, DEFAULT_MUSICVAULT_DIRECTORY), fileName).delete()
                }
                // Retrocompatibilità: download "direct" nella cartella pubblica/SAF
                runCatching {
                    File(getOutputDir(), fileName).delete()
                }
                runCatching {
                    findInVaultTree(context, fileName)?.let { uri ->
                        DocumentFile.fromSingleUri(context, uri)?.delete()
                    }
                }
            }
        }
    }

    /**
     * Cerca un documento per nome dentro la cartella SAF configurata.
     * Serve solo per i download "direct" legacy, in cui il plugin scriveva il
     * file direttamente nella cartella pubblica e RiPlay memorizzava il solo nome.
     */
    private fun findInVaultTree(context: Context, fileName: String): Uri? {
        val savedPath = getSavedPath() ?: return null
        if (!savedPath.startsWith("content://")) return null

        return runCatching {
            DocumentFile.fromTreeUri(context, savedPath.toUri())
                ?.findFile(fileName)
                ?.takeIf { it.exists() && it.isFile }
                ?.uri
        }.onFailure {
            Timber.e("MusicVault findInVaultTree error: ${it.message}")
        }.getOrNull()
    }
}