package it.fast4x.riplay.utils

import it.fast4x.environment.EnvironmentExt
import it.fast4x.riplay.MainApplication
import it.fast4x.riplay.commonutils.LOCAL_KEY_PREFIX
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.YouTubeSyncOperation
import it.fast4x.riplay.data.models.YouTubeSyncOperationType
import it.fast4x.riplay.extensions.appsettings.models.AppSettings
import it.fast4x.riplay.extensions.appviewmodel.isNetworkConnected
import it.fast4x.riplay.ui.screens.settings.isYtSyncEnabled
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Coda persistente delle operazioni di sincronizzazione con YouTube Music.
 *
 * Regole di funzionamento:
 *  - è attiva SOLO se l'utente è loggato e la sincronizzazione è abilitata
 *    nelle impostazioni account ([isYtSyncEnabled]);
 *  - i chiamanti applicano comunque la modifica in locale e usano questa coda
 *    solo per la parte online: se sono offline o la chiamata remota fallisce,
 *    l'operazione viene salvata su DB e riproposta in seguito;
 *  - per la stessa entità logica ([YouTubeSyncOperation.dedupeKey]) vale
 *    l'ultima operazione scelta dall'utente (like seguito da unlike = nulla,
 *    add seguito da remove = nulla, ecc.);
 *  - le operazioni vengono eseguite in ordine di accodamento, così ad esempio
 *    una playlist viene creata prima di ricevere i brani.
 *
 * L'elaborazione viene innescata:
 *  - al ripristino della connessione (observer di rete in MainApplication);
 *  - all'avvio dell'app;
 *  - dal worker periodico YouTubeSyncWorker.
 */
object YouTubeSyncQueue {

    private const val TAG = "YouTubeSyncQueue"
    private const val PLAYLIST_CHUNK_SIZE = 50
    private const val MAX_ATTEMPTS_BEFORE_SKIP = 5

    private val mutex = Mutex()

    private val _isProcessing = MutableStateFlow(false)
    /** true mentre la coda sta effettivamente eseguendo operazioni verso YouTube. */
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    /**
     * Costruisce una chiave stabile per l'account/profilo YouTube attivo a
     * partire dalle impostazioni. Usa email account + canale/profilo: entrambi
     * vengono aggiornati da RiPlay al login e al cambio profilo.
     *
     * Il channel handle distingue i profili/brand account di uno stesso
     * account Google; l'email distingue account diversi. Se mancano entrambi
     * (informazioni account non ancora caricate) si prova con pageId/authUser.
     */
    fun ownerKeyFor(settings: AppSettings): String? {
        val email = settings.ytAccountEmail.trim().lowercase()
        val channel = settings.ytAccountChannelHandle.trim().lowercase()

        if (email.isNotBlank() || channel.isNotBlank()) {
            return "email:$email|channel:$channel"
        }

        val pageId = settings.ytPageId.trim()
        val authUser = settings.ytAuthUser.trim()
        if (pageId.isNotBlank() || authUser.isNotBlank()) {
            return "page:$pageId|auth:$authUser"
        }

        return null
    }

    /** Chiave dell'account/profilo attivo in questo momento, o null se non determinabile. */
    fun currentOwnerKey(): String? = runCatching {
        (appContext() as MainApplication).appSettingsManager.activeSettings.value
    }.getOrNull()?.let(::ownerKeyFor)

    // ---------------------------------------------------------------------
    // API di accodamento
    // ---------------------------------------------------------------------

    /** Accoda il like/unlike di una canzone (target = videoId). */
    suspend fun enqueueLikeSong(songId: String, liked: Boolean) = enqueue(
        type = if (liked) YouTubeSyncOperationType.LIKE_SONG else YouTubeSyncOperationType.UNLIKE_SONG,
        targetId = songId,
        dedupeKey = "song:$songId",
    )

    /** Accoda il follow/unfollow di un artista (target = channelId). */
    suspend fun enqueueFollowArtist(channelId: String, follow: Boolean) = enqueue(
        type = if (follow) YouTubeSyncOperationType.FOLLOW_ARTIST else YouTubeSyncOperationType.UNFOLLOW_ARTIST,
        targetId = channelId,
        dedupeKey = "artist:$channelId",
    )

    /** Accoda il like/unlike di un album o playlist remoto (target = playlistId). */
    suspend fun enqueueLikeAlbum(playlistId: String, like: Boolean) = enqueue(
        type = if (like) YouTubeSyncOperationType.LIKE_ALBUM else YouTubeSyncOperationType.UNLIKE_ALBUM,
        targetId = playlistId,
        dedupeKey = "album:$playlistId",
    )

    /** Accoda la creazione di una playlist nata localmente (target = id locale). */
    suspend fun enqueueCreatePlaylist(localPlaylistId: Long, name: String) = enqueue(
        type = YouTubeSyncOperationType.CREATE_PLAYLIST,
        targetId = localPlaylistId.toString(),
        payload = name,
        dedupeKey = "create-playlist:$localPlaylistId",
    )

    /** Accoda la rinomina di una playlist (target = id locale). */
    suspend fun enqueueRenamePlaylist(localPlaylistId: Long, name: String) = enqueue(
        type = YouTubeSyncOperationType.RENAME_PLAYLIST,
        targetId = localPlaylistId.toString(),
        payload = name,
        dedupeKey = "rename-playlist:$localPlaylistId",
    )

    /** Accoda l'eliminazione di una playlist remota (target = browseId). */
    suspend fun enqueueDeletePlaylist(browseId: String) = enqueue(
        type = YouTubeSyncOperationType.DELETE_PLAYLIST,
        targetId = browseId,
        dedupeKey = "delete-playlist:$browseId",
    )

    /** Accoda l'aggiunta di un brano a una playlist (target = id locale playlist). */
    suspend fun enqueueAddSongToPlaylist(
        localPlaylistId: Long,
        songId: String,
        position: Int? = null,
    ) = enqueue(
        type = YouTubeSyncOperationType.ADD_SONG_TO_PLAYLIST,
        targetId = localPlaylistId.toString(),
        secondaryId = songId,
        position = position,
        dedupeKey = "playlist-song:$localPlaylistId:$songId",
    )

    /** Accoda la rimozione di un brano da una playlist (target = id locale playlist). */
    suspend fun enqueueRemoveSongFromPlaylist(
        localPlaylistId: Long,
        songId: String,
    ) = enqueue(
        type = YouTubeSyncOperationType.REMOVE_SONG_FROM_PLAYLIST,
        targetId = localPlaylistId.toString(),
        secondaryId = songId,
        dedupeKey = "playlist-song:$localPlaylistId:$songId",
    )

    /**
     * Rimuove un'eventuale operazione pendente per la stessa entità logica.
     * Da chiamare quando un'operazione opposta è stata eseguita con successo
     * direttamente online: evita che al prossimo giro la coda "annulli" la
     * scelta più recente dell'utente.
     */
    suspend fun clearPending(dedupeKey: String) {
        if (dedupeKey.isBlank()) return
        try {
            val owner = currentOwnerKey()
            withContext(Dispatchers.IO) {
                Database.youtubeSyncOperationDao().deleteByOwnerAndDedupeKey(owner, dedupeKey)
            }
        } catch (e: Exception) {
            Timber.e(e, "$TAG clearPending error for $dedupeKey")
        }
    }

    suspend fun clearPendingSong(songId: String) = clearPending("song:$songId")

    suspend fun clearPendingArtist(channelId: String) = clearPending("artist:$channelId")

    suspend fun clearPendingAlbum(playlistId: String) = clearPending("album:$playlistId")

    suspend fun clearPendingPlaylistSong(localPlaylistId: Long, songId: String) =
        clearPending("playlist-song:$localPlaylistId:$songId")

    /**
     * Rimuove tutte le operazioni pendenti relative a una playlist locale.
     * Da usare quando la playlist viene scollegata da YouTube Music: senza
     * questa pulizia la [CREATE_PLAYLIST] ancora in coda ricreerebbe la
     * playlist online al prossimo giro di sincronizzazione.
     */
    suspend fun clearPendingForLocalPlaylist(localPlaylistId: Long) {
        try {
            withContext(Dispatchers.IO) {
                Database.youtubeSyncOperationDao().deleteByTargetId(localPlaylistId.toString())
            }
            Timber.d("$TAG cleared pending operations for local playlist $localPlaylistId")
        } catch (e: Exception) {
            Timber.e(e, "$TAG clearPendingForLocalPlaylist error for $localPlaylistId")
        }
    }

    /**
     * Svuota la coda del solo account/profilo attivo (azione esplicita
     * dell'utente). Le operazioni di altri profili restano intatte.
     */
    suspend fun clearCurrentOwnerQueue() {
        try {
            val owner = currentOwnerKey()
            withContext(Dispatchers.IO) {
                Database.youtubeSyncOperationDao().clearForOwner(owner)
            }
            Timber.d("$TAG queue cleared for owner=$owner")
        } catch (e: Exception) {
            Timber.e(e, "$TAG clearCurrentOwnerQueue error")
        }
    }

    private suspend fun enqueue(
        type: YouTubeSyncOperationType,
        targetId: String,
        secondaryId: String? = null,
        position: Int? = null,
        payload: String? = null,
        dedupeKey: String,
    ) {
        // La coda ha senso solo con sincronizzazione attiva e account collegato.
        if (!isYtSyncEnabled()) return
        if (targetId.isBlank()) return

        try {
            val owner = currentOwnerKey()
            withContext(Dispatchers.IO) {
                val now = System.currentTimeMillis()
                val dao = Database.youtubeSyncOperationDao()
                // Ultimo stato vince: rimuovo eventuali operazioni pendenti
                // sulla stessa entità logica (per lo stesso profilo) prima di
                // inserire la nuova.
                dao.deleteByOwnerAndDedupeKey(owner, dedupeKey)
                dao.insert(
                    YouTubeSyncOperation(
                        type = type.name,
                        targetId = targetId,
                        secondaryId = secondaryId,
                        position = position,
                        payload = payload,
                        dedupeKey = dedupeKey,
                        createdAt = now,
                        updatedAt = now,
                        ownerKey = owner,
                    )
                )
            }
            Timber.d("$TAG enqueued $type target=$targetId secondary=$secondaryId dedupe=$dedupeKey owner=$owner")
        } catch (e: Exception) {
            Timber.e(e, "$TAG enqueue error for $type target=$targetId")
        }
    }
    // ---------------------------------------------------------------------
    // Elaborazione
    // ---------------------------------------------------------------------

    /** Avvia l'elaborazione in background senza bloccare il chiamante. */
    fun processAsync() {
        CoroutineScope(Dispatchers.IO).launch { process() }
    }

    /**
     * Consuma la coda, in ordine, finché ci sono operazioni eseguibili.
     * Se un'operazione fallisce si interrompe: le successive potrebbero
     * dipendere da quella (es. brani di una playlist non ancora creata) e
     * verranno riproposte al prossimo trigger.
     */
    suspend fun process() {
        if (!isYtSyncEnabled() || !isNetworkConnected()) return

        mutex.withLock {
            if (!isYtSyncEnabled() || !isNetworkConnected()) return

            val dao = Database.youtubeSyncOperationDao()
            val pending = try {
                dao.getAll()
            } catch (e: Exception) {
                Timber.e(e, "$TAG unable to read queue")
                return
            }

            if (pending.isEmpty()) return

            val activeOwner = currentOwnerKey()
            _isProcessing.value = true
            try {
                Timber.d("$TAG processing ${pending.size} pending operation(s) for owner=$activeOwner")
                var synced = 0

                for (operation in pending) {
                    if (!isYtSyncEnabled() || !isNetworkConnected()) break

                    // Esegui solo le operazioni del profilo attivo. Quelle di
                    // altri account/profili restano in coda (in pausa) e
                    // verranno eseguite quando l'utente tornerà su quel profilo.
                    // ownerKey null = operazione legacy: la eseguo una tantum.
                    if (operation.ownerKey != null && operation.ownerKey != activeOwner) {
                        continue
                    }

                    val result = try {
                        execute(operation)
                    } catch (e: Exception) {
                        Result.failure(e)
                    }

                    if (result.isSuccess) {
                        dao.deleteById(operation.id)
                        synced++
                    } else {
                        val error = result.exceptionOrNull()
                        Timber.w(error, "$TAG operation ${operation.type} failed, will retry later")
                        dao.markFailed(operation.id, error?.message, System.currentTimeMillis())
                        // Mantengo l'ordine tra operazioni correlate: se una fallisce
                        // mi fermo, così la successiva (es. brani di una playlist non
                        // ancora creata) non viene eseguita fuori sequenza.
                        // Dopo troppi tentativi però passo oltre per non bloccare
                        // definitivamente tutta la coda: l'operazione resta salvata
                        // e verrà riprovata in un ciclo successivo.
                        if (operation.attempts + 1 >= MAX_ATTEMPTS_BEFORE_SKIP) {
                            continue
                        }
                        break
                    }
                }

                if (synced > 0) {
                    Timber.d("$TAG synced $synced operation(s)")
                }
            } finally {
                _isProcessing.value = false
            }
        }
    }

    private suspend fun execute(operation: YouTubeSyncOperation): Result<Unit> {
        return when (operation.operationType) {
            YouTubeSyncOperationType.LIKE_SONG ->
                EnvironmentExt.likeVideoOrSong(operation.targetId).map { }

            YouTubeSyncOperationType.UNLIKE_SONG ->
                EnvironmentExt.removelikeVideoOrSong(operation.targetId).map { }

            YouTubeSyncOperationType.FOLLOW_ARTIST ->
                EnvironmentExt.subscribeChannel(operation.targetId).map { }

            YouTubeSyncOperationType.UNFOLLOW_ARTIST ->
                EnvironmentExt.unsubscribeChannel(operation.targetId).map { }

            YouTubeSyncOperationType.LIKE_ALBUM ->
                EnvironmentExt.likePlaylistOrAlbum(operation.targetId).map { }

            YouTubeSyncOperationType.UNLIKE_ALBUM ->
                EnvironmentExt.removelikePlaylistOrAlbum(operation.targetId).map { }

            YouTubeSyncOperationType.CREATE_PLAYLIST ->
                executeCreatePlaylist(operation)

            YouTubeSyncOperationType.RENAME_PLAYLIST ->
                executeRenamePlaylist(operation)

            YouTubeSyncOperationType.DELETE_PLAYLIST ->
                EnvironmentExt.deletePlaylist(operation.targetId).map { }

            YouTubeSyncOperationType.ADD_SONG_TO_PLAYLIST ->
                executeAddSongToPlaylist(operation)

            YouTubeSyncOperationType.REMOVE_SONG_FROM_PLAYLIST ->
                executeRemoveSongFromPlaylist(operation)

            null -> Result.success(Unit)
        }
    }

    private suspend fun executeCreatePlaylist(operation: YouTubeSyncOperation): Result<Unit> {
        val localPlaylistId = operation.targetId.toLongOrNull() ?: return Result.success(Unit)
        val name = operation.payload ?: return Result.success(Unit)

        val playlist = Database.playlistWithSongs(localPlaylistId).firstOrNull()?.playlist
            ?: return Result.success(Unit) // playlist eliminata nel frattempo

        // Se ha già un browseId remoto non c'è nulla da creare.
        if (!playlist.browseId.isNullOrBlank()) {
            // Playlist scollegata dall'utente (unlink): NON va ricollegata.
            if (!playlist.isYoutubePlaylist) {
                Timber.d("$TAG skip creation: playlist $localPlaylistId is local/unlinked")
            }
            return Result.success(Unit)
        }

        val remoteId = EnvironmentExt.createPlaylist(name).getOrNull()
            ?.removePrefix("VL")
            ?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("createPlaylist returned no id"))

        Database.update(
            playlist.copy(
                browseId = remoteId,
                isYoutubePlaylist = true,
                isEditable = true,
            )
        )

        // La playlist può aver già raccolto brani mentre era locale:
        // li riporto online ora che esiste un id remoto.
        uploadLocalSongsToPlaylist(localPlaylistId, remoteId)

        return Result.success(Unit)
    }

    private suspend fun uploadLocalSongsToPlaylist(localPlaylistId: Long, remotePlaylistId: String) {
        val songs = Database.playlistWithSongs(localPlaylistId).firstOrNull()?.songs ?: return
        if (songs.isEmpty()) return

        // Solo i brani online possono essere caricati su YouTube.
        val onlineSongIds = songs
            .map { it.id }
            .filterNot { it.startsWith(LOCAL_KEY_PREFIX) }
        if (onlineSongIds.isEmpty()) return

        onlineSongIds.chunked(PLAYLIST_CHUNK_SIZE).forEach { chunk ->
            val result = EnvironmentExt.addToPlaylist(remotePlaylistId, chunk)
            if (result.isFailure) {
                // Non propago: i brani restano riproponibili al prossimo giro.
                Timber.w("$TAG uploadLocalSongsToPlaylist partial failure: ${result.exceptionOrNull()}")
            }
        }
    }

    private suspend fun executeRenamePlaylist(operation: YouTubeSyncOperation): Result<Unit> {
        val localPlaylistId = operation.targetId.toLongOrNull() ?: return Result.success(Unit)
        val name = operation.payload ?: return Result.success(Unit)

        val playlist = Database.playlistWithSongs(localPlaylistId).firstOrNull()?.playlist
            ?: return Result.success(Unit)

        // Playlist scollegata da YouTube (unlink): nessuna modifica remota.
        if (!playlist.isYoutubePlaylist) return Result.success(Unit)

        val browseId = playlist.browseId?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("playlist not yet remote"))

        return EnvironmentExt.renamePlaylist(browseId, name).map { }
    }

    private suspend fun executeAddSongToPlaylist(operation: YouTubeSyncOperation): Result<Unit> {
        val localPlaylistId = operation.targetId.toLongOrNull() ?: return Result.success(Unit)
        val songId = operation.secondaryId ?: return Result.success(Unit)

        val playlist = Database.playlistWithSongs(localPlaylistId).firstOrNull()?.playlist
            ?: return Result.success(Unit) // playlist eliminata

        // Playlist scollegata da YouTube (unlink): nessuna modifica remota.
        if (!playlist.isYoutubePlaylist) return Result.success(Unit)

        val browseId = playlist.browseId?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("playlist not yet remote"))

        return EnvironmentExt.addToPlaylist(browseId, songId).map { }
    }

    private suspend fun executeRemoveSongFromPlaylist(operation: YouTubeSyncOperation): Result<Unit> {
        val localPlaylistId = operation.targetId.toLongOrNull() ?: return Result.success(Unit)
        val songId = operation.secondaryId ?: return Result.success(Unit)

        val playlist = Database.playlistWithSongs(localPlaylistId).firstOrNull()?.playlist
            ?: return Result.success(Unit)

        // Playlist scollegata da YouTube (unlink): nessuna modifica remota.
        if (!playlist.isYoutubePlaylist) return Result.success(Unit)

        val browseId = playlist.browseId?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("playlist not yet remote"))

        // Se non ho il setVideoId il brano non è (ancora) presente online:
        // non c'è nulla da rimuovere.
        val setVideoId = Database.getSetVideoIdFromPlaylist(songId, localPlaylistId).firstOrNull()
            ?: return Result.success(Unit)

        return EnvironmentExt.removeFromPlaylist(browseId, songId, setVideoId).map { }
    }


}

