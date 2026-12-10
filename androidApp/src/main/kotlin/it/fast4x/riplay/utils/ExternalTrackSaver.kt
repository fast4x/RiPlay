package it.fast4x.riplay.utils

import it.fast4x.riplay.commonutils.EXPLICIT_PREFIX
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.insert
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.SongPlaylistMap
import kotlinx.coroutines.CancellationException
import timber.log.Timber

/**
 * Converte il brano trovato su YouTube Music in una [Song] pronta per il database.
 *
 * Il titolo esplicito viene marcato con [EXPLICIT_PREFIX] esattamente come fa
 * Database.insertMediaItem(mediaItem), cosi' il brano importato si comporta come
 * uno scaricato normalmente dall'app.
 *
 * @param explicit flag "explicit" proveniente dalla fonte esterna (es. colonna
 *        `Explicit` del CSV Spotify). Viene messo in OR con il flag del video
 *        YouTube: la traccia convertita conserva l'informazione della playlist
 *        di origine anche quando il video non e' marcato come esplicito.
 */
fun MatchedTrack.toSong(explicit: Boolean = false): Song = candidate.asSong.let { song ->
    val isExplicit = explicit || candidate.explicit
    song.copy(
        title = if (!song.title.startsWith(EXPLICIT_PREFIX, true) && isExplicit)
            EXPLICIT_PREFIX + song.title else song.title,
        isAudioOnly = if (candidate.isAudioOnly) 1 else 0
    )
}

/**
 * Salva il brano trovato su YouTube Music e lo aggiunge alla playlist indicata.
 *
 * Usata da tutti i flussi di importazione da fonti esterne (url Spotify e file
 * CSV Spotify/Deezer): le scritture sul database sono eseguite una per una sul
 * dispatcher IO e protette singolarmente, cosi' che nessuna eccezione possa
 * sfuggire al chiamante e l'esito riportato rifletta la reale scrittura.
 *
 * @return true se il brano e' stato salvato e collegato alla playlist,
 *         false se il brano va considerato scartato
 */
suspend fun saveMatchedSong(
    match: MatchedTrack,
    playlistId: Long,
    position: Int
): Boolean {
    val candidate = match.candidate

    // conversione protetta: un candidate incompleto non deve crashare l'app
    val mediaItem = try {
        candidate.asMediaItem
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "saveMatchedSong: unable to build MediaItem from the match candidate")
        return false
    }

    // un mediaId vuoto renderebbe il salvataggio inutile e potenzialmente dannoso
    if (mediaItem.mediaId.isBlank()) {
        Timber.e("saveMatchedSong: matched song has an empty mediaId, skipped")
        return false
    }

    // salvataggio del brano: protetto
    try {
        Database.insert(mediaItem)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "saveMatchedSong: db insert failed for ${mediaItem.mediaId}")
        return false
    }

    // collegamento alla playlist: protetto
    try {
        Database.insert(
            SongPlaylistMap(
                songId = mediaItem.mediaId,
                playlistId = playlistId,
                position = position
            ).default()
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Timber.e(e, "saveMatchedSong: db link to playlist failed for ${mediaItem.mediaId}")
        return false
    }

    return true
}
