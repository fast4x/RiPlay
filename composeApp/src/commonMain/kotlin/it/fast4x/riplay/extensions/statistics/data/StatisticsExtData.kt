package it.fast4x.riplay.extensions.statistics.data

import androidx.compose.runtime.Immutable
import androidx.room.Embedded
import it.fast4x.riplay.data.models.Album
import it.fast4x.riplay.data.models.Artist
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.data.models.Song

/**
 * Aggregati di ascolto di un intervallo di tempo [from, to).
 *
 * Tutti i valori sono calcolati sulla tabella Event (una riga = un ascolto) e non
 * sulla tabella Song: `Song.totalPlayTimeMs` è un contatore cumulativo di sempre e
 * non può essere usato per un periodo specifico.
 *
 * Gli eventi con `playTime = 0` (brano saltato prima che il tempo di ascolto fosse
 * registrato) sono esclusi per coerenza tra tempo, numero di ascolti e classifiche.
 */
@Immutable
data class StatisticsTotals(
    val totalPlayTime: Long = 0L,
    val totalPlays: Int = 0,
    val songs: Int = 0,
    val artists: Int = 0,
    val albums: Int = 0,
    // Fallback usati quando le tabelle di collegamento (SongArtistMap/SongAlbumMap)
    // non sono popolate, ad esempio per i brani locali senza metadati completi.
    val artistsByName: Int = 0,
    val albumsBySong: Int = 0,
) {
    /** Artisti distinti nel periodo, con fallback sul testo artista del brano. */
    val distinctArtists: Int get() = if (artists > 0) artists else artistsByName

    /** Album distinti nel periodo, con fallback sull'albumId salvato nel brano. */
    val distinctAlbums: Int get() = if (albums > 0) albums else albumsBySong
}

/** Un giorno (locale) di ascolti, con tempo totale e numero di ascolti. */
@Immutable
data class StatisticsDailyBucket(
    val day: String,
    val playTime: Long,
    val plays: Int,
)

/** Un'ora del giorno (locale, 0..23) di ascolti aggregati sul periodo. */
@Immutable
data class StatisticsHourlyBucket(
    val hour: Int,
    val playTime: Long,
    val plays: Int,
)

@Immutable
data class SongListened(
    @Embedded val song: Song,
    val playTime: Long,
    val plays: Int,
)

@Immutable
data class ArtistListened(
    @Embedded val artist: Artist,
    val playTime: Long,
    val plays: Int,
)

@Immutable
data class AlbumListened(
    @Embedded val album: Album,
    val playTime: Long,
    val plays: Int,
)

@Immutable
data class PlaylistListened(
    @Embedded val playlist: Playlist,
    val songCount: Int,
    val playTime: Long,
    val plays: Int,
)
