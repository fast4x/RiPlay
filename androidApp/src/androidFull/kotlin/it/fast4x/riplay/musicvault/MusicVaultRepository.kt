package it.fast4x.riplay.musicvault

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.utils.appContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File
import androidx.core.net.toUri
import it.fast4x.riplay.MainApplication
import it.fast4x.riplay.utils.getSafeDefaultDir
import timber.log.Timber

object MusicVaultRepository {

    val appSettingsManager = (appContext() as MainApplication).appSettingsManager

    /**
     * Snapshot in memoria dei brani con download completato.
     *
     * Serve ai call-site non-suspend (es. `Environment.SongItem.asMediaItem`)
     * per capire, senza query bloccanti sul main thread, che un brano scaricato
     * deve essere riprodotto dal file locale e non dal player online.
     */
    private val completedSongsById = MutableStateFlow<Map<String, Song>>(emptyMap())

    @Volatile
    private var observerStarted = false

    /** Avvia l'osservazione unica della tabella per tenere aggiornato lo snapshot. */
    fun startObserving(scope: CoroutineScope) {
        if (observerStarted) return
        observerStarted = true
        scope.launch(Dispatchers.IO) {
            Database.musicVaultSongs()
                .catch { e ->
                    Timber.e(e, "MusicVaultRepository: osservazione brani completati interrotta")
                }
                .collect { songs ->
                    completedSongsById.value = songs.associateBy { it.id }
                }
        }
    }

    /** Brano Music Vault completato (snapshot in memoria), se presente. */
    fun completedSong(songId: String): Song? = completedSongsById.value[songId]

    /** Aggiorna subito lo snapshot dopo un download completato (oltre al flow Room). */
    fun updateCompletedSnapshot(song: Song) {
        completedSongsById.value = completedSongsById.value + (song.id to song)
    }

    /** Rimuove subito un brano dallo snapshot dopo cancellazione/rimozione. */
    fun removeCompletedSnapshot(songId: String) {
        completedSongsById.value = completedSongsById.value - songId
    }

    private fun getSavedPath(): String? {
        val path = appSettingsManager.activeSettings.value.musicVaultPath
        return path?.takeIf { it.isNotBlank() }
    }

    fun getOutputDir(): String {
        val savedPath = getSavedPath()

        return if (savedPath != null && savedPath.startsWith("content://")) {
            // L'utente ha scelto una cartella esterna: converto per yt-dlp
            runCatching {
                DocumentFile.fromTreeUri(appContext(), savedPath.toUri())
                    ?.let { getRealPathFromUri(appContext(), it.uri) }
            }.getOrNull()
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
            val split = docId.split(":", limit = 2)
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
     * Cartelle in cui possono trovarsi i file del Vault.
     *
     * Oltre alla cartella privata attuale (`filesDir/MusicVault`) si includono
     * le posizioni storiche usate dalle versioni precedenti
     * (`getExternalFilesDir(DIRECTORY_MUSIC)`): i brani scaricati prima del
     * cambio di default altrimenti risultano "file mancante" dopo l'update.
     */
    private fun vaultDirectories(context: Context): List<File> {
        val paths = LinkedHashSet<String>()
        fun add(file: File?) {
            if (file != null) paths += file.absolutePath
        }

        // Attuale cartella di default (creata da getSafeDefaultDir al bisogno)
        add(File(context.filesDir, DEFAULT_MUSICVAULT_DIRECTORY))
        // Legacy: getExternalFilesDir(Environment.DIRECTORY_MUSIC)
        add(runCatching { context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) }.getOrNull())
        // Legacy/alternativi: .../files/MusicVault o .../files/Music/MusicVault
        add(runCatching { context.getExternalFilesDir(null) }.getOrNull()?.let {
            File(it, DEFAULT_MUSICVAULT_DIRECTORY)
        })
        add(runCatching { context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) }.getOrNull()?.let {
            File(it, DEFAULT_MUSICVAULT_DIRECTORY)
        })
        // Cartella configurata (path pubblico derivato da SAF, se ricavabile)
        add(runCatching {
            getOutputDir().takeIf { it.isNotBlank() }?.let(::File)
        }.getOrNull())

        return paths.map(::File).filter { it.path.isNotBlank() }
    }

    /** File esiste, è un file leggibile e non è vuoto. */
    private fun usableFile(file: File?): File? {
        if (file == null) return null
        return runCatching {
            file.takeIf { it.exists() && it.isFile && it.canRead() && it.length() > 0L }
        }.onFailure {
            Timber.w("MusicVaultRepository usableFile error ${file.absolutePath}: ${it.message}")
        }.getOrNull()
    }

    /** Documento SAF esistente, leggibile e non vuoto. */
    private fun usableDocument(context: Context, uri: Uri): Uri? {
        return runCatching {
            val document = DocumentFile.fromSingleUri(context, uri) ?: return@runCatching null
            document.takeIf {
                it.exists() && it.isFile && it.canRead() && it.length() > 0L
            }?.uri
        }.onFailure {
            Timber.w("MusicVaultRepository usableDocument error $uri: ${it.message}")
        }.getOrNull()
    }

    /** Tutti gli alberi SAF per cui l'app ha ancora un permesso di lettura persistente. */
    private fun vaultTreeUris(context: Context): List<Uri> {
        val result = LinkedHashSet<String>()

        getSavedPath()?.takeIf { it.startsWith("content://") }?.let { result += it }

        runCatching {
            context.contentResolver.persistedUriPermissions.forEach { permission ->
                if (!permission.isReadPermission) return@forEach
                val value = permission.uri.toString()
                // I permessi di tipo tree coprono i documenti figli; ignoriamo
                // eventuali grant singoli che non sono alberi SAF.
                if (value.startsWith("content://") && value.contains("/tree/")) {
                    result += value
                }
            }
        }.onFailure {
            Timber.w("MusicVaultRepository vaultTreeUris error: ${it.message}")
        }

        return result.map { it.toUri() }
    }

    /** Nome file ricavabile da un URI documento SAF (per il fallback di ricerca). */
    private fun fileNameFromDocumentUri(uriString: String): String {
        return runCatching {
            val uri = uriString.toUri()
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
                ?: uri.lastPathSegment.orEmpty()
            val decoded = Uri.decode(docId)
            val withoutVolume = if (decoded.contains(':')) decoded.substringAfter(':') else decoded
            withoutVolume.substringAfterLast('/').trim()
        }.getOrDefault("")
    }

    private fun findByName(context: Context, fileName: String): Any? {
        if (fileName.isBlank()) return null

        for (dir in vaultDirectories(context)) {
            usableFile(File(dir, fileName))?.let { return it }
        }

        findInVaultTree(context, fileName)?.let { return it }
        return null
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
     *  2. posizioni legacy (`getExternalFilesDir(DIRECTORY_MUSIC)` e simili);
     *  3. path pubblico derivato dalla cartella SAF configurata
     *     (retrocompatibilità con i download in modalità "direct");
     *  4. ricerca per nome dentro tutte le cartelle SAF con permesso persistente.
     *
     * Un file vuoto o non leggibile viene considerato non risolvibile, così
     * non viene mai marcato COMPLETED un download troncato.
     *
     * @return [Uri] per i documenti SAF, [File] per i file su filesystem,
     *         `null` se il file non esiste o non è accessibile.
     */
    fun resolveMusicVaultLocation(fileName: String?): Any? {
        if (fileName.isNullOrBlank()) return null
        val context = appContext()
        val normalized = fileName.trim()

        return when {
            normalized.startsWith("content://") -> {
                usableDocument(context, normalized.toUri())
                    ?: runCatching {
                        findInVaultTree(context, fileNameFromDocumentUri(normalized))
                    }.getOrNull()
            }

            normalized.startsWith("file://") -> {
                val path = runCatching { normalized.toUri().path }.getOrNull()
                usableFile(path?.let(::File))
                    ?: path?.let { findByName(context, File(it).name) }
            }

            normalized.startsWith("/") -> {
                usableFile(File(normalized))
                    ?: findByName(context, File(normalized).name)
            }

            else -> findByName(context, normalized)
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
        val normalized = fileName.trim()

        when {
            normalized.startsWith("content://") -> {
                // Cancella tramite SAF
                try {
                    DocumentFile.fromSingleUri(context, normalized.toUri())?.delete()
                } catch (e: Exception) {
                    Timber.e("MusicVault deleteFile SAF error: ${e.message}")
                }
            }
            normalized.startsWith("/") || normalized.startsWith("file://") -> {
                // Cancella path assoluto
                runCatching {
                    val file = if (normalized.startsWith("file://")) {
                        normalized.toUri().path?.let(::File)
                    } else {
                        File(normalized)
                    }
                    file?.delete()
                }
            }
            else -> {
                // Tutte le cartelle candidate (default attuale + legacy)
                vaultDirectories(context).forEach { dir ->
                    runCatching { File(dir, normalized).delete() }
                }
                // Retrocompatibilità: download "direct" nelle cartelle SAF
                runCatching {
                    vaultTreeUris(context).forEach { tree ->
                        DocumentFile.fromTreeUri(context, tree)
                            ?.findFile(normalized)
                            ?.let { doc -> DocumentFile.fromSingleUri(context, doc.uri)?.delete() }
                    }
                }
            }
        }
    }

    /**
     * Cerca un documento per nome dentro le cartelle SAF note.
     * Serve per i download "direct" legacy e come rete di sicurezza se l'URI
     * memorizzato non è più risolvibile direttamente ma il file esiste ancora
     * in una cartella per cui abbiamo il permesso persistente.
     */
    private fun findInVaultTree(context: Context, fileName: String): Uri? {
        if (fileName.isBlank()) return null

        for (treeUri in vaultTreeUris(context)) {
            val found = runCatching {
                DocumentFile.fromTreeUri(context, treeUri)
                    ?.findFile(fileName)
                    ?.takeIf { it.exists() && it.isFile && it.canRead() && it.length() > 0L }
                    ?.uri
            }.onFailure {
                Timber.w("MusicVault findInVaultTree error on $treeUri: ${it.message}")
            }.getOrNull()

            if (found != null) return found
        }
        return null
    }
}
