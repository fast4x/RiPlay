package it.fast4x.riplay.utils

import it.fast4x.environment.EnvironmentExt
import it.fast4x.environment.utils.completed
import it.fast4x.riplay.commonutils.LOCAL_KEY_PREFIX
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.insertMediaItem
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.data.models.SongPlaylistMap
import it.fast4x.riplay.enums.PlaylistCreationMode
import it.fast4x.riplay.extensions.appviewmodel.isNetworkConnected
import it.fast4x.riplay.ui.screens.settings.isYtSyncEnabled
import kotlinx.coroutines.flow.firstOrNull
import timber.log.Timber

/**
 * Creazione delle playlist con supporto alle playlist **solo locali**.
 *
 * Una playlist locale:
 *  - vive esclusivamente nel database del dispositivo;
 *  - ha [Playlist.browseId] nullo e [Playlist.isYoutubePlaylist] false;
 *  - non viene mai accodata alla [YouTubeSyncQueue], quindi non viene
 *    creata né modificata sul profilo YouTube Music.
 *
 * Questo permette di usare RiPlay come player completamente offline anche
 * con la sincronizzazione attiva nelle impostazioni.
 */

/** Crea una playlist locale non sincronizzata e ne restituisce l'id (-1 in caso di errore). */
suspend fun createLocalPlaylist(name: String): Long =
    Database.insert(
        Playlist(
            name = name,
            browseId = null,
            isYoutubePlaylist = false,
            isEditable = true
        )
    )

/**
 * Crea una playlist sul profilo YouTube Music attivo.
 * Se non c'è rete (o la creazione remota fallisce) la playlist viene creata
 * localmente e la creazione remota viene messa in coda.
 *
 * @return la playlist creata (locale o remota), oppure null in caso di errore.
 */
suspend fun createSyncedPlaylist(name: String): Playlist? {
    val remoteId = if (isNetworkConnected()) {
        runCatching {
            EnvironmentExt.createPlaylist(name).getOrNull()
                ?.removePrefix("VL")
                ?.takeIf { it.isNotBlank() }
        }.onFailure {
            Timber.w(it, "createSyncedPlaylist: remote creation failed for $name")
        }.getOrNull()
    } else null

    return if (remoteId != null) {
        val id = Database.insert(
            Playlist(
                name = name,
                browseId = remoteId,
                isYoutubePlaylist = true,
                isEditable = true
            )
        )
        if (id == -1L) null
        else Playlist(
            id = id,
            name = name,
            browseId = remoteId,
            isYoutubePlaylist = true,
            isEditable = true
        )
    } else {
        val id = createLocalPlaylist(name)
        if (id == -1L) {
            null
        } else {
            // La playlist esiste già localmente: quando tornerà la rete verrà
            // creata sul profilo YouTube e i brani aggiunti nel frattempo
            // verranno riportati online.
            runCatching { YouTubeSyncQueue.enqueueCreatePlaylist(id, name) }
            Playlist(id = id, name = name)
        }
    }
}

/**
 * Crea la playlist applicando la [mode] scelta dall'utente.
 *
 * - [PlaylistCreationMode.Local] oppure sincronizzazione non attiva
 *   -> playlist locale non sincronizzata;
 * - [PlaylistCreationMode.Synced] -> playlist sincronizzata (con fallback locale);
 * - [PlaylistCreationMode.Ask] -> se la sincronizzazione è attiva si comporta
 *   come [PlaylistCreationMode.Synced] (il chiamante dovrebbe chiedere prima
 *   all'utente), altrimenti playlist locale.
 *
 * @return la playlist creata, oppure null in caso di errore.
 */
suspend fun createPlaylistByMode(name: String, mode: PlaylistCreationMode): Playlist? {
    val localOnly = mode == PlaylistCreationMode.Local || !isYtSyncEnabled()
    return if (localOnly) {
        val id = createLocalPlaylist(name)
        if (id == -1L) null else Playlist(id = id, name = name)
    } else {
        createSyncedPlaylist(name)
    }
}

/**
 * Converte una playlist sincronizzata in una playlist locale:
 * azzera il collegamento remoto, cancella le operazioni di sincronizzazione
 * ancora in coda per quella playlist e la rende di nuovo modificabile.
 *
 * I brani restano intatti: la playlist continua a esistere solo sul dispositivo.
 *
 * Nota: il [Playlist.browseId] viene **mantenuto**. Serve come "tombstone" per
 * far capire alle procedure di import (`importYTMPrivatePlaylists`) che questa
 * playlist è stata scollegata volontariamente dall'utente e non deve essere
 * ricreata/risincronizzata al prossimo giro. Il collegamento effettivo è
 * determinato da [Playlist.isYoutubePlaylist] = false.
 */
suspend fun convertPlaylistToLocal(playlist: Playlist) {
    try {
        // Annulla eventuali operazioni pendenti (creazione/rinomina/brani)
        // riferite a questa playlist locale: altrimenti al prossimo giro di
        // sincronizzazione verrebbe ricreata online.
        YouTubeSyncQueue.clearPendingForLocalPlaylist(playlist.id)

        Database.update(
            playlist.copy(
                isYoutubePlaylist = false,
                isEditable = true
            )
        )
        Timber.d("Playlist ${playlist.id} (${playlist.browseId}) converted to local")
    } catch (e: Exception) {
        Timber.e(e, "convertPlaylistToLocal error for playlist ${playlist.id}")
    }
}

/**
 * Ricollega al profilo YouTube Music una playlist locale (tipicamente una
 * playlist convertita con "Unlink").
 *
 * La procedura allinea **i due lati**:
 *  1. verifica che la playlist remota esista ancora;
 *  2. se non esiste (o non era mai stata creata), la crea su YouTube Music;
 *  3. carica sul remoto i brani locali mancanti (solo brani online);
 *  4. riscarica la playlist remota e porta in locale i brani remoti mancanti,
 *     aggiornando ordine e `setVideoId` (necessario per le rimozioni future);
 *  5. marca la playlist come sincronizzata.
 *
 * I brani che esistono solo come file locali (`local:...`) non possono essere
 * caricati su YouTube e restano in coda alla playlist locale.
 *
 * @return [Result.success] se la playlist è stata ricollegata e allineata.
 */
suspend fun relinkPlaylistToYouTube(playlist: Playlist): Result<Unit> {
    if (!isYtSyncEnabled())
        return Result.failure(IllegalStateException("Online catalog sync is not enabled"))
    if (!isNetworkConnected())
        return Result.failure(IllegalStateException("No network connection"))

    val localSongs = Database.playlistWithSongs(playlist.id).firstOrNull()?.songs.orEmpty()
    val displayName = cleanPrefix(playlist.name)

    // ----- 1. La playlist remota esiste ancora? -------------------------
    var remoteId = playlist.browseId?.removePrefix("VL")?.takeIf { it.isNotBlank() }
    var remotePage = remoteId?.let { id ->
        EnvironmentExt.getPlaylist(id).completed().getOrNull()
    }

    if (remoteId != null && remotePage == null) {
        // Errore di rete/API: non creiamo una copia per non duplicare la playlist.
        return Result.failure(IllegalStateException("Unable to reach the online catalog"))
    }

    if (remotePage != null && remotePage.playlist.info?.name.isNullOrBlank()) {
        // Il browse non ha restituito l'header: la playlist non esiste più.
        Timber.d("relinkPlaylistToYouTube: remote playlist $remoteId no longer exists")
        remotePage = null
        remoteId = null
    }

    // ----- 2. La crea se necessario --------------------------------------
    if (remoteId == null) {
        val createdId = EnvironmentExt.createPlaylist(displayName).getOrNull()
            ?.removePrefix("VL")
            ?.takeIf { it.isNotBlank() }
            ?: return Result.failure(
                IllegalStateException("Unable to create the playlist in the online catalog")
            )

        // Salviamo subito il nuovo browseId: se i passi successivi falliscono,
        // un nuovo tentativo riparte da questa playlist senza crearne un'altra.
        Database.update(playlist.copy(browseId = createdId))
        remoteId = createdId
        remotePage = null
    }

    val remotePlaylistId = remoteId
        ?: return Result.failure(
            IllegalStateException("Unable to create the playlist in the online catalog")
        )

    if (remotePage?.isEditable == false) {
        return Result.failure(
            IllegalStateException("The online catalog playlist is not editable")
        )
    }

    // ----- 3. Locale -> remoto: carica i brani mancanti -------------------
    val remoteSongIds = remotePage?.songs?.map { it.key }?.toSet().orEmpty()
    val missingOnRemote = localSongs
        .map { it.id }
        .filterNot { it.startsWith(LOCAL_KEY_PREFIX) }
        .filterNot { it in remoteSongIds }
        .distinct()

    if (missingOnRemote.isNotEmpty()) {
        missingOnRemote.chunked(50).forEach { chunk ->
            val result = EnvironmentExt.addToPlaylist(remotePlaylistId, chunk)
            if (result.isFailure) {
                return Result.failure(
                    result.exceptionOrNull()
                        ?: IllegalStateException("Unable to upload songs to the online catalog")
                )
            }
        }
    }

    // ----- 4. Remoto -> locale: allinea brani, ordine e setVideoId --------
    val alignedPage = EnvironmentExt.getPlaylist(remotePlaylistId).completed().getOrNull()
        ?: return Result.failure(
            IllegalStateException("Unable to read the aligned playlist")
        )

    var position = 0
    alignedPage.songs.forEach { songItem ->
        val mediaItem = songItem.asMediaItem
        Database.insertMediaItem(mediaItem)
        Database.upsert(
            SongPlaylistMap(
                songId = mediaItem.mediaId,
                playlistId = playlist.id,
                position = position++,
                setVideoId = songItem.setVideoId
                    ?: mediaItem.mediaMetadata.extras?.getString("setVideoId")
            ).default()
        )
    }

    // Brani solo locali (file su dispositivo): restano nella playlist locale.
    val alignedRemoteIds = alignedPage.songs.map { it.key }.toSet()
    localSongs
        .map { it.id }
        .filterNot { it in alignedRemoteIds }
        .forEach { songId ->
            Database.upsert(
                SongPlaylistMap(
                    songId = songId,
                    playlistId = playlist.id,
                    position = position++
                ).default()
            )
        }

    // ----- 5. Marca la playlist come sincronizzata -----------------------
    Database.update(
        playlist.copy(
            name = displayName,
            browseId = remotePlaylistId,
            isYoutubePlaylist = true,
            isEditable = alignedPage.isEditable != false
        )
    )
    YouTubeSyncQueue.clearPendingForLocalPlaylist(playlist.id)

    Timber.d("relinkPlaylistToYouTube: playlist ${playlist.id} linked to $remotePlaylistId")
    return Result.success(Unit)
}
