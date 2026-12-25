package it.fast4x.riplay.extensions.songmetadata

import it.fast4x.environment.Environment
import it.fast4x.environment.requests.song
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Album
import it.fast4x.riplay.data.models.Artist
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.SongAlbumMap
import it.fast4x.riplay.data.models.SongArtistMap
import it.fast4x.riplay.extensions.appviewmodel.isNetworkConnected
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber

/**
 * Dati che possono essere recuperati online per completare una [Song].
 * I campi sono opzionali: viene applicato solo cio' che il match online fornisce.
 */
data class RecoveredSongMetadata(
    val title: String? = null,
    val artistsText: String? = null,
    val durationText: String? = null,
    val thumbnailUrl: String? = null,
) {
    val hasAnyField: Boolean
        get() = !title.isNullOrBlank() || !artistsText.isNullOrBlank() ||
            !durationText.isNullOrBlank() || !thumbnailUrl.isNullOrBlank()
}

/** Numero massimo di brani analizzati in una singola esecuzione del recupero. */
const val MAX_SONGS_PER_METADATA_RECOVERY = 100

private const val CANDIDATE_LIMIT = 100
private val youTubeVideoIdRegex = Regex("^[A-Za-z0-9_-]{11}$")

/**
 * Un brano ha metadati incompleti quando manca almeno uno dei dati che l'app
 * usa normalmente per mostrarlo: artista, durata, copertina o titolo.
 */
fun Song.hasIncompleteMetadata(): Boolean =
    title.isBlank() ||
        artistsText.isNullOrBlank() ||
        !durationText.hasUsableDuration() ||
        thumbnailUrl.isNullOrBlank()

/**
 * Il recupero online ha senso solo per brani di YouTube Music: l'id e' il videoId
 * e permette di ritrovare esattamente lo stesso brano.
 */
fun Song.isEligibleForMetadataRecovery(): Boolean =
    isPodcast == 0 && youTubeVideoIdRegex.matches(id) && hasIncompleteMetadata()

/**
 * Completa i soli campi mancanti del brano con i dati del match online.
 * I valori gia' presenti (ad esempio un artista modificato a mano) non vengono mai
 * sovrascritti.
 */
fun Song.withRecoveredMetadata(recovered: RecoveredSongMetadata): Song = copy(
    title = if (title.isBlank()) {
        recovered.title?.trim()?.takeIf { it.isNotBlank() } ?: title
    } else title,
    artistsText = artistsText?.takeIf { it.isNotBlank() }
        ?: recovered.artistsText?.trim()?.takeIf { it.isNotBlank() },
    durationText = if (durationText.hasUsableDuration()) {
        durationText
    } else {
        recovered.durationText?.trim()?.takeIf { it.hasUsableDuration() } ?: durationText
    },
    thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() }
        ?: recovered.thumbnailUrl?.trim()?.takeIf { it.isNotBlank() },
)

private fun String?.hasUsableDuration(): Boolean =
    !isNullOrBlank() && trim() != "0:00"

private fun Environment.SongItem.toRecoveredMetadata(): RecoveredSongMetadata {
    val artistNames = authors.orEmpty()
        .mapNotNull { it.name?.trim()?.takeIf { name -> name.isNotEmpty() } }
        .distinct()
    return RecoveredSongMetadata(
        title = info?.name?.trim()?.takeIf { it.isNotEmpty() },
        artistsText = artistNames.joinToString(", ").takeIf { it.isNotEmpty() },
        durationText = durationText?.trim()?.takeIf { it.isNotEmpty() && it != "0:00" },
        thumbnailUrl = thumbnail?.url?.trim()?.takeIf { it.isNotEmpty() },
    )
}

private val recoveryMutex = Mutex()
private val attemptedSongIds = mutableSetOf<String>()

/**
 * Cerca online i metadati mancanti dei brani salvati e li ripristina in-place.
 *
 * Il videoId di una [Song] di YouTube Music viene risolto con un lookup diretto
 * (stesso brano, nessuna ricerca fuzzy), quindi artista, durata, copertina e titolo
 * vengono scritti solo se mancanti. L'id del brano non cambia: playlist, like e
 * statistiche restano collegati. Se possibile vengono anche ripristinate le
 * associazioni ad artista e album.
 *
 * Viene eseguita una sola volta alla volta (mutex) e non ritenta nella stessa
 * sessione un brano gia' analizzato.
 *
 * @return il numero di brani aggiornati.
 */
suspend fun recoverMissingSongMetadata(
    maxSongs: Int = MAX_SONGS_PER_METADATA_RECOVERY,
): Int {
    if (maxSongs <= 0 || !isNetworkConnected()) return 0

    return recoveryMutex.withLock {
        var recovered = 0
        var attemptedThisRun = 0

        // Dopo un recupero riuscito il brano esce dalla query: si rilegge finche'
        // ci sono candidati nuovi, cosi' il limite vale per singola esecuzione.
        while (attemptedThisRun < maxSongs) {
            val candidates = try {
                Database.songDao().getSongsWithIncompleteMetadata(CANDIDATE_LIMIT)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Timber.w(e, "SongMetadataRecovery: lettura dei brani incompleti fallita")
                return@withLock recovered
            }

            val songsToRecover = candidates
                .asSequence()
                .filter { it.isEligibleForMetadataRecovery() }
                .filterNot { it.id in attemptedSongIds }
                .take(maxSongs - attemptedThisRun)
                .toList()
            if (songsToRecover.isEmpty()) break

            for (song in songsToRecover) {
                attemptedSongIds += song.id
                attemptedThisRun++
                val updated = try {
                    recoverSongMetadata(song)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    Timber.w(e, "SongMetadataRecovery: lookup fallito per ${song.id}")
                    false
                }
                if (updated) recovered++
            }
        }

        if (recovered > 0) {
            Timber.i("SongMetadataRecovery: metadati ripristinati per $recovered brani")
        }
        recovered
    }
}

private suspend fun recoverSongMetadata(song: Song): Boolean {
    val matchedSong = Environment.song(song.id)?.getOrNull()
        ?.takeIf { it.key == song.id }
        ?: return false

    val recovered = matchedSong.toRecoveredMetadata()
    if (!recovered.hasAnyField) return false

    val updated = song.withRecoveredMetadata(recovered)
    if (updated == song) return false

    val updatedRows = Database.songDao().updateRecoveredSongMetadata(
        id = song.id,
        title = updated.title,
        artistsText = updated.artistsText,
        durationText = updated.durationText,
        thumbnailUrl = updated.thumbnailUrl,
    )
    if (updatedRows <= 0) return false

    try {
        persistRecoveredRelations(song.id, matchedSong)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        // I metadati del brano sono gia' stati ripristinati: un problema sulle
        // associazioni album/artista non deve annullare il recupero.
        Timber.w(e, "SongMetadataRecovery: associazioni album/artisti non aggiornate per ${song.id}")
    }
    return true
}

private suspend fun persistRecoveredRelations(songId: String, matchedSong: Environment.SongItem) {
    val albumId = matchedSong.album?.endpoint?.browseId?.takeIf { it.isNotBlank() }
    if (albumId != null) {
        Database.insert(
            album = Album(
                id = albumId,
                title = matchedSong.album?.name?.takeIf { it.isNotBlank() },
                thumbnailUrl = matchedSong.thumbnail?.url?.takeIf { it.isNotBlank() },
            ),
            songAlbumMap = SongAlbumMap(
                songId = songId,
                albumId = albumId,
                position = null,
            ),
        )
    }

    val artists = matchedSong.authors.orEmpty()
        .mapNotNull { author ->
            val artistId = author.endpoint?.browseId?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val artistName = author.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Artist(id = artistId, name = artistName)
        }
        .distinctBy { it.id }
    if (artists.isNotEmpty()) {
        Database.insert(
            artists = artists,
            songArtistMaps = artists.map { SongArtistMap(songId = songId, artistId = it.id) },
        )
    }
}
