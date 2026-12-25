package it.fast4x.riplay.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.RewriteQueriesToDropUnusedColumns
import androidx.room.Upsert
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.SongEntity
import it.fast4x.riplay.utils.WEBDAV_KEY_PREFIX
import kotlinx.coroutines.flow.Flow


@Dao
interface SongDao {
    @Query(
        """
    SELECT s.* FROM song s
    LEFT JOIN song_artist_cross_ref sac ON sac.songId = s.id
    LEFT JOIN artist a ON a.id = sac.artistId
    WHERE s.isPodcast = 0
      AND s.totalPlayTimeMs = 0
      AND (
        (a.beginYear IS NOT NULL AND a.beginYear >= :decadeStart AND a.beginYear < :decadeEnd)
        OR (s.albumId IS NOT NULL AND EXISTS (
            SELECT 1 FROM album al WHERE al.id = s.albumId 
            AND al.originalYear IS NOT NULL 
            AND al.originalYear >= :decadeStart 
            AND al.originalYear < :decadeEnd
        ))
      )
    LIMIT :limit
"""
    )
    suspend fun getSongsByDecade(decadeStart: Int, decadeEnd: Int, limit: Int): List<Song>

    @Query("SELECT * FROM song WHERE id = :songId")
    suspend fun getById(songId: String): Song?

    @Query("""
    SELECT s.* FROM song s
    INNER JOIN (
        SELECT songId, MAX(timestamp) as lastPlayed
        FROM event
        WHERE timestamp < :olderThan
        GROUP BY songId
    ) e ON e.songId = s.id
    WHERE s.isPodcast = 0
      AND s.totalPlayTimeMs > :minTotalPlayMs
    ORDER BY e.lastPlayed ASC
    LIMIT :limit
""")
    suspend fun getForgottenSongs(
        olderThan: Long,
        minTotalPlayMs: Long = 60_000L,  // almeno 1 minuto ascoltato cumulativo
        limit: Int
    ): List<Song>

    @Query("""
    SELECT MAX(timestamp) FROM event WHERE songId = :songId
""")
    suspend fun getLastPlayedAt(songId: String): Long?

    @Query("""
    SELECT * FROM Song 
    WHERE albumId = :albumId 
      AND isPodcast = 0
    ORDER BY id ASC
    LIMIT :limit
""")
    suspend fun getSongsByAlbum(albumId: String, limit: Int = 100): List<Song>

    @Query("""
    SELECT COUNT(*) FROM Song 
    WHERE albumId = :albumId AND isPodcast = 0
""")
    suspend fun countSongsByAlbum(albumId: String): Int

    @Query("""
    SELECT * FROM Song 
    WHERE isPodcast = 0 
      AND genres IS NOT NULL 
      AND genres != '[]'
    LIMIT :limit
""")
    suspend fun getSongsWithGenres(limit: Int): List<Song>

    // SongDao.kt — aggiungi
    @Query("""
    SELECT * FROM Song 
    WHERE artistsText LIKE '%' || :artistName || '%'
      AND id != :excludeSongId
      AND isPodcast = 0
    LIMIT :limit
""")
    suspend fun getSongsByArtistsTextLike(artistName: String, excludeSongId: String = "", limit: Int): List<Song>

    @Query("""
    SELECT * FROM Song 
    WHERE title LIKE '%' || :title || '%'
      AND id != :excludeSongId
      AND isPodcast = 0
    LIMIT :limit
""")
    suspend fun getSongsByTitleLike(title: String, excludeSongId: String = "", limit: Int): List<Song>

    @Query("""
        SELECT s.* FROM song s
        WHERE s.totalPlayTimeMs = 0
        LIMIT :limit
    """)
    suspend fun getUnplayedSongs(limit: Int = 15): List<Song>

    @Query("""
        SELECT s.* FROM song s
        WHERE s.totalPlayTimeMs > 0
        LIMIT :limit
    """)
    suspend fun getPlayedSongs(limit: Int = 15): List<Song>

    @Query("""
        SELECT * FROM Song WHERE id LIKE '$WEBDAV_KEY_PREFIX%'
    """)
    @RewriteQueriesToDropUnusedColumns
    fun getWebDavSongsAsFlow(): Flow<List<SongEntity>>

    @Upsert
    suspend fun upsert(song: Song)

    // Music Assistant bridge (riplay-bridge): paginazione libreria per /api/v1.
    // Stessa semantica di getSongsByAlbum/countSongsByAlbum, con offset.
    @Query("""
    SELECT * FROM Song
    WHERE isPodcast = 0
    ORDER BY title COLLATE NOCASE ASC
    LIMIT :limit OFFSET :offset
""")
    suspend fun getAllSongsPaged(limit: Int, offset: Int): List<Song>

    @Query("SELECT COUNT(*) FROM Song WHERE isPodcast = 0")
    suspend fun countSongs(): Int

    /**
     * Brani online a cui manca almeno un dato di base (artista, durata, copertina o titolo).
     *
     * Sono esclusi i brani locali/WebDAV e i podcast: per questi un lookup online non
     * avrebbe senso. Il filtro su lunghezza 11 esclude anche gli id esterni
     * (Spotify/Deezer), che non sono videoId YouTube. L'ordine mette davanti i brani
     * a cui manca l'artista, poi quelli
     * senza durata e infine quelli senza sola copertina; a parità di priorita' vengono
     * preferiti i brani piu' ascoltati.
     */
    @Query("""
        SELECT * FROM Song
        WHERE isPodcast = 0
          AND LENGTH(id) = 11
          AND id NOT LIKE 'local:%'
          AND id NOT LIKE 'webdav:%'
          AND (
              artistsText IS NULL OR TRIM(artistsText) = ''
              OR durationText IS NULL OR TRIM(durationText) = '' OR TRIM(durationText) = '0:00'
              OR thumbnailUrl IS NULL OR TRIM(thumbnailUrl) = ''
          )
        ORDER BY
          CASE
              WHEN artistsText IS NULL OR TRIM(artistsText) = '' THEN 0
              WHEN durationText IS NULL OR TRIM(durationText) = '' OR TRIM(durationText) = '0:00' THEN 1
              ELSE 2
          END,
          totalPlayTimeMs DESC,
          ROWID ASC
        LIMIT :limit
    """)
    suspend fun getSongsWithIncompleteMetadata(limit: Int): List<Song>

    /**
     * Aggiorna in-place i soli campi recuperati dal match online, senza cambiare
     * l'id del brano (quindi playlist, like e statistiche restano collegati).
     */
    @Query("""
        UPDATE Song
        SET title = :title,
            artistsText = :artistsText,
            durationText = :durationText,
            thumbnailUrl = :thumbnailUrl
        WHERE id = :id
    """)
    suspend fun updateRecoveredSongMetadata(
        id: String,
        title: String,
        artistsText: String?,
        durationText: String?,
        thumbnailUrl: String?
    ): Int

    @Query("""
    SELECT * FROM Song
    WHERE albumId = :albumId
      AND isPodcast = 0
    ORDER BY id ASC
    LIMIT :limit OFFSET :offset
""")
    suspend fun getSongsByAlbumPaged(albumId: String, limit: Int, offset: Int): List<Song>

}
// Helper extension
suspend fun SongDao.getSongsByDecade(decade: Int, limit: Int): List<Song> =
    getSongsByDecade(decadeStart = decade, decadeEnd = decade + 10, limit = limit)

// Helper per filtrare per generi in memoria (SQLite non ha array)
suspend fun SongDao.getSongsByGenres(genres: List<String>, limit: Int): List<Song> {
    val all = getSongsWithGenres(limit * 5)
    val genresLower = genres.map { it.lowercase() }.toSet()
    return all.filter { song ->
        song.genres.orEmpty().any { it.lowercase() in genresLower }
    }.take(limit)
}
