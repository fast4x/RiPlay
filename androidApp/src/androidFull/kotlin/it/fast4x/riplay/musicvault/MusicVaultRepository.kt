package it.fast4x.riplay.musicvault

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.Looper
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.utils.appContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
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

    private data class CachedVaultLocation(val location: Any?)

    // Risolvere un nome nel tree SAF costa una query per ogni figlio visitato.
    // La cache evita di ripetere quel lavoro - soprattutto dal main thread durante
    // la composizione di HomeSongs - e viene popolata/aggiornata su IO.
    private val resolvedVaultLocations = ConcurrentHashMap<String, CachedVaultLocation>()
    private val pendingVaultResolutions = ConcurrentHashMap.newKeySet<String>()
    private val resolutionGeneration = AtomicLong(0L)
    private val initialResolutionCompleted = CompletableDeferred<Unit>()

    @Volatile
    private var vaultTreeFileIndex: Map<String, Uri>? = null

    private var resolutionRevisionState by mutableLongStateOf(0L)

    /**
     * Revisione osservabile in composizione: cambia quando la cache viene
     * popolata, invalidata o aggiornata (es. dopo un download o un cambio cartella).
     */
    val resolutionRevision: Long
        get() = resolutionRevisionState

    /** Attende il primo preriscaldamento delle posizioni Vault già note. */
    suspend fun awaitInitialResolution() = initialResolutionCompleted.await()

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
                    // Preriscalda fuori dal main tutte le risoluzioni dei brani noti.
                    warmVaultResolutionCache(songs)
                    initialResolutionCompleted.complete(Unit)
                }
        }
        // Se cambia la cartella Vault configurata, le posizioni risolte non sono
        // più affidabili: svuota la cache e la ricostruisci sempre su IO.
        scope.launch(Dispatchers.IO) {
            appSettingsManager.activeSettings
                .map { it.musicVaultPath }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    clearVaultResolutionCache()
                    warmVaultResolutionCache(completedSongsById.value.values.toList())
                }
        }
    }

    /** Brano Music Vault completato (snapshot in memoria), se presente. */
    fun completedSong(songId: String): Song? = completedSongsById.value[songId]

    /** Aggiorna subito lo snapshot dopo un download completato (oltre al flow Room). */
    fun updateCompletedSnapshot(song: Song) {
        val previous = completedSongsById.value[song.id]
        invalidateResolvedReference(previous?.musicVaultFileName)
        invalidateResolvedReference(previous?.musicVaultThumbnailFileName)
        invalidateResolvedReference(song.musicVaultFileName)
        invalidateResolvedReference(song.musicVaultThumbnailFileName)
        vaultTreeFileIndex = null
        completedSongsById.value = completedSongsById.value + (song.id to song)
        requestVaultResolution(song.musicVaultFileName)
        requestVaultResolution(song.musicVaultThumbnailFileName)
    }

    /** Rimuove subito un brano dallo snapshot dopo cancellazione/rimozione. */
    fun removeCompletedSnapshot(songId: String) {
        val previous = completedSongsById.value[songId]
        invalidateResolvedReference(previous?.musicVaultFileName)
        invalidateResolvedReference(previous?.musicVaultThumbnailFileName)
        vaultTreeFileIndex = null
        completedSongsById.value = completedSongsById.value - songId
    }

    /**
     * Da chiamare prima di verificare un nuovo file (in particolare un nome
     * legacy senza URI): il file può essere comparso dopo l'ultimo indice SAF.
     */
    fun invalidateCachedResolution(fileName: String?) {
        val normalized = normalizedVaultReference(fileName) ?: return
        resolutionGeneration.incrementAndGet()
        val removed = resolvedVaultLocations.remove(normalized) != null
        val hadTreeIndex = vaultTreeFileIndex != null
        vaultTreeFileIndex = null
        if (removed || hadTreeIndex) {
            resolutionRevisionState += 1
        }
    }

    private fun normalizedVaultReference(fileName: String?): String? =
        fileName?.trim()?.takeIf { it.isNotEmpty() }

    private fun isMainThread(): Boolean = Looper.myLooper() == Looper.getMainLooper()

    private fun invalidateResolvedReference(fileName: String?) {
        val normalized = normalizedVaultReference(fileName) ?: return
        resolutionGeneration.incrementAndGet()
        if (resolvedVaultLocations.remove(normalized) != null) {
            resolutionRevisionState += 1
        }
    }

    private fun clearVaultResolutionCache() {
        resolutionGeneration.incrementAndGet()
        resolvedVaultLocations.clear()
        vaultTreeFileIndex = null
        resolutionRevisionState += 1
    }

    private fun cacheVaultResolution(
        normalized: String,
        location: Any?,
        notifyCompose: Boolean = true
    ) {
        val previous = resolvedVaultLocations.put(
            normalized,
            CachedVaultLocation(location)
        )
        if (notifyCompose && (previous == null || previous.location != location)) {
            resolutionRevisionState += 1
        }
    }

    /** Esegue una risoluzione completa. Da chiamare SOLO fuori dal main thread. */
    private fun resolveVaultLocationAndCache(
        normalized: String,
        notifyCompose: Boolean = true
    ): Any? {
        val generation = resolutionGeneration.get()
        val resolved = resolveMusicVaultLocationNow(normalized)
        if (resolutionGeneration.get() == generation) {
            cacheVaultResolution(normalized, resolved, notifyCompose)
        }
        return resolved
    }

    private fun requestVaultResolution(fileName: String?) {
        val normalized = normalizedVaultReference(fileName) ?: return
        if (resolvedVaultLocations.containsKey(normalized)) return
        if (!pendingVaultResolutions.add(normalized)) return
        (appContext() as MainApplication).appScopeIO.launch {
            try {
                if (!resolvedVaultLocations.containsKey(normalized)) {
                    resolveVaultLocationAndCache(normalized)
                }
            } finally {
                pendingVaultResolutions.remove(normalized)
            }
        }
    }

    private fun warmVaultResolutionCache(songs: List<Song>) {
        val references = LinkedHashSet<String>()
        songs.forEach { song ->
            normalizedVaultReference(song.musicVaultFileName)?.let(references::add)
            normalizedVaultReference(song.musicVaultThumbnailFileName)?.let(references::add)
        }
        val generation = resolutionGeneration.get()
        var resolvedAny = false
        for (reference in references) {
            if (resolutionGeneration.get() != generation) return
            if (!resolvedVaultLocations.containsKey(reference)) {
                resolveVaultLocationAndCache(reference, notifyCompose = false)
                resolvedAny = true
            }
        }
        // Un solo aggiornamento dello stato Compose per l'intero preriscaldamento.
        if (resolvedAny) resolutionRevisionState += 1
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
     *
     * Sul thread principale non viene mai eseguito I/O del DocumentsProvider:
     * si usa la cache e, se manca, si avvia la risoluzione su IO restituendo
     * `null` nel frattempo. Chi compone legge [resolutionRevision] e verrà
     * ricomposto appena il valore in cache è disponibile.
     */
    fun resolveMusicVaultLocation(fileName: String?): Any? {
        val normalized = normalizedVaultReference(fileName) ?: return null

        // Lettura intenzionale dello snapshot Compose: registra la dipendenza
        // anche quando il valore è già in cache, così un'invalidazione successiva
        // (download, cancellazione, cambio cartella) fa ricomporre i chiamanti.
        if (resolutionRevisionState < 0L) return null

        resolvedVaultLocations[normalized]?.let { return it.location }

        if (isMainThread()) {
            requestVaultResolution(normalized)
            return null
        }

        return resolveVaultLocationAndCache(normalized)
    }

    /** Risoluzione completa: esegue query SAF, usare solo fuori dal main thread. */
    private fun resolveMusicVaultLocationNow(normalized: String): Any? {
        val context = appContext()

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
        invalidateResolvedReference(normalized)
        vaultTreeFileIndex = null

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

        val index = vaultTreeFileIndex
            ?: buildVaultTreeFileIndex(context).also { vaultTreeFileIndex = it }
        return index[fileName]
    }

    /**
     * Indicizza una sola volta i figli diretti degli alberi SAF in una query
     * per albero. Iterare `DocumentFile.findFile()` costringeva a una query
     * per ogni documento fino alla corrispondenza, da ripetere per ogni brano.
     */
    private fun buildVaultTreeFileIndex(context: Context): Map<String, Uri> {
        val index = HashMap<String, Uri>()
        for (treeUri in vaultTreeUris(context)) {
            val treeDocumentId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }
                .getOrNull()
            if (treeDocumentId.isNullOrBlank()) continue
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri,
                treeDocumentId
            )
            runCatching {
                val projection = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE
                )
                context.contentResolver.query(
                    childrenUri,
                    projection,
                    null,
                    null,
                    null
                )?.use { cursor ->
                    val idColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    if (idColumn < 0 || nameColumn < 0) return@use
                    while (cursor.moveToNext()) {
                        val documentId = if (cursor.isNull(idColumn)) null else cursor.getString(idColumn)
                        val displayName = if (cursor.isNull(nameColumn)) null else cursor.getString(nameColumn)
                        if (documentId.isNullOrBlank() || displayName.isNullOrBlank()) continue
                        val mimeType = if (mimeColumn >= 0 && !cursor.isNull(mimeColumn)) {
                            cursor.getString(mimeColumn)
                        } else null
                        if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) continue
                        val size = if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) {
                            cursor.getLong(sizeColumn)
                        } else 0L
                        if (size <= 0L) continue
                        val documentUri = DocumentsContract.buildDocumentUriUsingTree(
                            treeUri,
                            documentId
                        )
                        index.putIfAbsent(displayName, documentUri)
                    }
                }
            }.onFailure {
                Timber.w("MusicVault buildVaultTreeFileIndex error on $treeUri: ${it.message}")
            }
        }
        return index
    }
}
