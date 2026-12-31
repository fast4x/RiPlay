package it.fast4x.riplay.musicvault

import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.enums.MusicVaultState
import it.fast4x.riplay.extensions.webdav.formatAsDuration
import it.fast4x.riplay.plugins.DesktopPluginSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

/**
 * Music Vault lato desktop (equivalente di MusicVaultService Android).
 *
 * Gestisce enqueue/cancel/delete, tiene il request_id pendente e traduce gli
 * eventi del sidecar [DesktopMusicVaultClient] negli stessi stati DB usati da
 * Android: QUEUED -> RUNNING -> COMPLETED/FAILED, con import del file nella
 * cartella Vault locale.
 */
object DesktopMusicVaultService {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _lastErrors = MutableStateFlow<Map<String, String>>(emptyMap())
    val lastErrors: StateFlow<Map<String, String>> = _lastErrors.asStateFlow()

    private fun log(message: String) {
        println("[RiPlay-MusicVault] $message")
    }

    private fun setError(songId: String, message: String) {
        _lastErrors.value = _lastErrors.value + (songId to message)
    }

    private fun clearError(songId: String) {
        if (songId in _lastErrors.value) {
            _lastErrors.value = _lastErrors.value - songId
        }
    }

    /**
     * Da chiamare una volta all'avvio dell'app: le richieste rimaste pendenti
     * da una sessione precedente (processo RiPlay chiuso/crash) vengono
     * riconciliate a FAILED, cosi' il brano non resta bloccato in QUEUED.
     */
    fun initialize() {
        scope.launch { reconcilePending() }
    }

    suspend fun reconcilePending() {
        val pending = DesktopMusicVaultRequestStore.snapshot()
        if (pending.isEmpty()) return
        for ((songId, requestId) in pending) {
            if (!DesktopMusicVaultRequestStore.isPending(songId, requestId)) continue
            val state = currentState(songId)
            if (state == MusicVaultState.QUEUED || state == MusicVaultState.RUNNING ||
                state == MusicVaultState.DOWNLOADING
            ) {
                runCatching { Database.updateMusicVaultState(songId, MusicVaultState.FAILED) }
            }
            DesktopMusicVaultRequestStore.clear(songId)
            log("richiesta pendente riconciliata a FAILED: song=$songId request=$requestId")
        }
    }

    fun enqueue(song: Song) {
        scope.launch {
            try {
                Database.insert(song)
                Database.updateMusicVaultState(song.id, MusicVaultState.QUEUED)
                clearError(song.id)

                val requestId = UUID.randomUUID().toString()
                DesktopMusicVaultRequestStore.setPending(song.id, requestId)

                val result = DesktopMusicVaultClient.dispatchDownload(song, requestId)
                if (result.sent) {
                    log("enqueue ${song.id} -> ${result.plugin?.directory?.name} request=$requestId")
                } else {
                    val reason = result.reason ?: "Plugin MusicVault non disponibile"
                    log("enqueue ${song.id} fallito: $reason")
                    DesktopMusicVaultRequestStore.clear(song.id)
                    val nextState = if (result.plugin == null && result.reason?.startsWith("Nessun plugin") == true) {
                        MusicVaultState.NONE
                    } else {
                        MusicVaultState.FAILED
                    }
                    Database.updateMusicVaultState(song.id, nextState)
                    setError(song.id, reason)
                    if (nextState == MusicVaultState.FAILED) {
                        DesktopMusicVaultEvents.emit(DesktopMusicVaultEvent.Failed(song.id, reason))
                    }
                }
            } catch (t: Throwable) {
                log("enqueue ${song.id} eccezione: ${t.message}")
                runCatching { DesktopMusicVaultRequestStore.clear(song.id) }
                runCatching { Database.updateMusicVaultState(song.id, MusicVaultState.FAILED) }
                val message = t.message ?: t.javaClass.simpleName
                setError(song.id, message)
                DesktopMusicVaultEvents.emit(DesktopMusicVaultEvent.Failed(song.id, message))
            }
        }
    }

    fun cancel(songId: String) {
        val requestId = DesktopMusicVaultRequestStore.current(songId)
        DesktopMusicVaultClient.dispatchCancel(songId)
        DesktopMusicVaultRequestStore.clear(songId)
        clearError(songId)
        if (requestId != null) {
            runCatching {
                File(DesktopPluginSettings.stagingRoot(), requestId).deleteRecursively()
            }
        }
        scope.launch {
            try {
                val song = Database.getSong(songId)
                if (song != null) DesktopMusicVaultRepository.deleteFiles(song)
                Database.clearMusicVault(songId)
                DesktopMusicVaultEvents.emit(DesktopMusicVaultEvent.Removed(songId))
                log("cancel $songId: stato e file locali rimossi")
            } catch (t: Throwable) {
                log("cancel $songId errore: ${t.message}")
            }
        }
    }

    fun deleteSong(song: Song) {
        scope.launch {
            try {
                DesktopMusicVaultRepository.deleteFiles(song)
                Database.clearMusicVault(song.id)
                clearError(song.id)
                DesktopMusicVaultEvents.emit(DesktopMusicVaultEvent.Removed(song.id))
            } catch (t: Throwable) {
                log("deleteSong ${song.id} errore: ${t.message}")
            }
        }
    }

    /** Chiamato dal thread di lettura del sidecar: sposta il lavoro sul dispatcher IO. */
    fun onEvent(event: DesktopMusicVaultSidecarEvent) {
        scope.launch { handleEvent(event) }
    }

    private suspend fun currentState(songId: String): MusicVaultState =
        runCatching { Database.getSong(songId)?.musicVaultState }.getOrNull() ?: MusicVaultState.NONE

    private suspend fun handleEvent(event: DesktopMusicVaultSidecarEvent) {
        if (event.protocolVersion < DesktopMusicVaultContract.MIN_PROTOCOL_VERSION) {
            log("evento ${event.type} ignorato: protocollo v${event.protocolVersion} non supportato")
            return
        }
        if (event.songId.isBlank() || event.requestId.isBlank()) return
        if (!DesktopMusicVaultRequestStore.isPending(event.songId, event.requestId)) {
            log("evento ${event.type} ignorato: request_id non pendente (song=${event.songId})")
            return
        }

        when (event.type) {
            DesktopMusicVaultContract.EVENT_STARTED -> onStarted(event)
            DesktopMusicVaultContract.EVENT_PROGRESS -> {
                log("progress ${event.songId}: ${event.progress ?: 0}%")
            }
            DesktopMusicVaultContract.EVENT_COMPLETED -> onCompleted(event)
            DesktopMusicVaultContract.EVENT_FAILED -> onFailed(event)
            else -> log("evento sconosciuto: ${event.type}")
        }
    }

    private suspend fun onStarted(event: DesktopMusicVaultSidecarEvent) {
        val state = currentState(event.songId)
        if (state != MusicVaultState.QUEUED && state != MusicVaultState.RUNNING &&
            state != MusicVaultState.DOWNLOADING
        ) {
            log("STARTED ignorato (${event.songId} stato=$state)")
            return
        }
        Database.updateMusicVaultState(event.songId, MusicVaultState.RUNNING)
        log("STARTED ${event.songId} request=${event.requestId}")
    }

    private suspend fun onCompleted(event: DesktopMusicVaultSidecarEvent) {
        val songId = event.songId
        val state = currentState(songId)
        if (state != MusicVaultState.QUEUED && state != MusicVaultState.RUNNING &&
            state != MusicVaultState.DOWNLOADING
        ) {
            log("COMPLETED ignorato ($songId stato=$state)")
            DesktopMusicVaultRequestStore.clear(songId)
            return
        }

        val remoteFileName = DesktopMusicVaultRepository.sanitizeFileName(
            event.fileName.ifBlank { File(event.filePath).name }
        )
        val remoteThumbnailName = DesktopMusicVaultRepository.sanitizeFileName(
            event.thumbnailFileName.ifBlank {
                if (event.thumbnailPath.isNotBlank()) File(event.thumbnailPath).name else ""
            }
        )

        val stagedFilePath = validateStagedOutput(event.filePath)
        val stagedThumbnailPath = validateStagedOutput(event.thumbnailPath)
        if (event.filePath.isNotBlank() && stagedFilePath.isEmpty()) {
            log("COMPLETED $songId: file_path fuori staging o non valido, ignorato")
        }
        if (event.thumbnailPath.isNotBlank() && stagedThumbnailPath.isEmpty()) {
            log("COMPLETED $songId: thumbnail_path fuori staging o non valido, ignorato")
        }

        val finalFileName = if (stagedFilePath.isNotEmpty()) {
            DesktopMusicVaultRepository.importFile(
                sourcePath = stagedFilePath,
                suggestedName = remoteFileName,
                songId = songId,
                isThumbnail = false
            )
        } else {
            remoteFileName.takeIf { it.isNotBlank() && DesktopMusicVaultRepository.resolveFile(it) != null }
        }

        val finalThumbnailName = if (stagedThumbnailPath.isNotEmpty()) {
            DesktopMusicVaultRepository.importFile(
                sourcePath = stagedThumbnailPath,
                suggestedName = remoteThumbnailName,
                songId = songId,
                isThumbnail = true
            )
        } else {
            remoteThumbnailName.takeIf { it.isNotBlank() && DesktopMusicVaultRepository.resolveFile(it) != null }
        }

        if (finalFileName.isNullOrBlank() || DesktopMusicVaultRepository.resolveFile(finalFileName) == null) {
            log("COMPLETED senza file valido per $songId: segno FAILED")
            DesktopMusicVaultRequestStore.clear(songId)
            Database.updateMusicVaultState(songId, MusicVaultState.FAILED)
            val message = "File consegnato dal plugin non valido o mancante"
            setError(songId, message)
            DesktopMusicVaultEvents.emit(DesktopMusicVaultEvent.Failed(songId, message))
            cleanupStaging(event.requestId)
            return
        }

        val previous = Database.getSong(songId)
        val song = Song(
            id = songId,
            title = event.resultTitle.ifBlank { previous?.title ?: songId },
            durationText = if (event.durationSeconds > 0) {
                formatAsDuration(event.durationSeconds.toLong() * 1000L)
            } else {
                previous?.durationText
            },
            thumbnailUrl = previous?.thumbnailUrl,
            artistsText = event.resultArtist.ifBlank { previous?.artistsText },
            isAudioOnly = previous?.isAudioOnly ?: 1
        )
        if (previous == null) {
            Database.insert(song)
        } else {
            // insert() e' IGNORE su conflitto: aggiorna i metadati con i campi
            // restituiti dal plugin senza toccare il resto della riga.
            runCatching { Database.updateSongTitle(songId, song.title) }
            song.artistsText?.takeIf { it.isNotBlank() }?.let {
                runCatching { Database.updateSongArtist(songId, it) }
            }
            song.durationText?.takeIf { it.isNotBlank() }?.let {
                runCatching { Database.updateDurationText(songId, it) }
            }
        }
        Database.updateMusicVaultCompleted(
            id = songId,
            fileName = finalFileName,
            thumbnailFileName = finalThumbnailName.orEmpty()
        )
        DesktopMusicVaultRequestStore.clear(songId)
        clearError(songId)

        if (previous != null) {
            if (!previous.musicVaultFileName.isNullOrBlank() && previous.musicVaultFileName != finalFileName) {
                DesktopMusicVaultRepository.deleteFile(previous.musicVaultFileName)
            }
            if (!previous.musicVaultThumbnailFileName.isNullOrBlank() &&
                previous.musicVaultThumbnailFileName != finalThumbnailName
            ) {
                DesktopMusicVaultRepository.deleteFile(previous.musicVaultThumbnailFileName)
            }
        }

        cleanupStaging(event.requestId)
        log("COMPLETED $songId fileName=$finalFileName request=${event.requestId}")
        DesktopMusicVaultEvents.emit(
            DesktopMusicVaultEvent.Completed(
                songId = songId,
                fileName = finalFileName,
                thumbnailFileName = finalThumbnailName.orEmpty()
            )
        )
    }

    private suspend fun onFailed(event: DesktopMusicVaultSidecarEvent) {
        val songId = event.songId
        val state = currentState(songId)
        if (state != MusicVaultState.QUEUED && state != MusicVaultState.RUNNING &&
            state != MusicVaultState.DOWNLOADING
        ) {
            log("FAILED ignorato ($songId stato=$state)")
            DesktopMusicVaultRequestStore.clear(songId)
            return
        }
        val message = event.errorMessage.ifBlank { "Salvataggio in Music Vault non riuscito" }
        log("FAILED $songId request=${event.requestId}: $message")
        Database.updateMusicVaultState(songId, MusicVaultState.FAILED)
        DesktopMusicVaultRequestStore.clear(songId)
        setError(songId, message)
        cleanupStaging(event.requestId)
        DesktopMusicVaultEvents.emit(DesktopMusicVaultEvent.Failed(songId, message))
    }

    /**
     * Il sidecar consegna i file nella propria cartella di staging: qualunque
     * path esterno (path traversal, symlink, file arbitrario del sistema) viene
     * rifiutato prima dell'import nella Vault.
     */
    private fun validateStagedOutput(rawPath: String): String {
        if (rawPath.isBlank()) return ""
        val root = runCatching { DesktopPluginSettings.stagingRoot().canonicalFile }.getOrNull()
            ?: return ""
        val file = runCatching { File(rawPath).canonicalFile }.getOrNull() ?: return ""
        if (!file.path.startsWith(root.path + File.separator)) return ""
        if (!file.isFile || file.length() <= 0L) return ""
        return file.absolutePath
    }

    /** Chiamato dal client quando il sidecar termina senza evento terminale. */
    fun onProcessExit(songId: String, requestId: String, exitCode: Int) {
        scope.launch {
            if (!DesktopMusicVaultRequestStore.isPending(songId, requestId)) return@launch
            val state = currentState(songId)
            if (state != MusicVaultState.QUEUED && state != MusicVaultState.RUNNING &&
                state != MusicVaultState.DOWNLOADING
            ) {
                DesktopMusicVaultRequestStore.clear(songId)
                return@launch
            }
            val message = "Il plugin MusicVault si e' chiuso inaspettatamente (exit code $exitCode)"
            log("process exit $songId request=$requestId exit=$exitCode")
            Database.updateMusicVaultState(songId, MusicVaultState.FAILED)
            DesktopMusicVaultRequestStore.clear(songId)
            setError(songId, message)
            cleanupStaging(requestId)
            DesktopMusicVaultEvents.emit(DesktopMusicVaultEvent.Failed(songId, message))
        }
    }

    private fun cleanupStaging(requestId: String) {
        if (requestId.isBlank()) return
        runCatching {
            File(DesktopPluginSettings.stagingRoot(), requestId).deleteRecursively()
        }
    }

    /** Da chiamare all'uscita dell'app. */
    fun shutdown() {
        DesktopMusicVaultClient.shutdown()
    }
}
