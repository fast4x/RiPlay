package it.fast4x.riplay.utils

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import it.fast4x.riplay.enums.AlbumSortBy
import it.fast4x.riplay.enums.ArtistSortBy
import it.fast4x.riplay.enums.PlaylistSongSortBy
import it.fast4x.riplay.enums.SongSortBy
import it.fast4x.riplay.enums.SortOrder
import it.fast4x.riplay.i18n.ds
import java.io.File

/**
 * IMPOSTAZIONI DI ORDINAMENTO DESKTOP (parita' con Android, che salva
 * songSortBy/songSortOrder, albumSortBy/albumSortOrder, artistSortBy/
 * artistSortOrder, playlistSongsSortBy/playlistSortOrder nelle preferenze).
 *
 * Stato Compose osservabile + persistenza in ~/.riplay/sort.properties:
 * lo stato e' globale e la UI si ricompone da sola al cambio.
 */
object DesktopSortSettings {

    private val prefsFile: File
        get() = File(System.getProperty("user.home"), ".riplay").resolve("sort.properties")

    val songSortByState: MutableState<SongSortBy> =
        mutableStateOf(readEnum("songs.by", SongSortBy.entries, SongSortBy.DatePlayed))
    val songSortOrderState: MutableState<SortOrder> =
        mutableStateOf(readEnum("songs.order", SortOrder.entries, SortOrder.Descending))

    val albumSortByState: MutableState<AlbumSortBy> =
        mutableStateOf(readEnum("albums.by", AlbumSortBy.entries, AlbumSortBy.Title))
    val albumSortOrderState: MutableState<SortOrder> =
        mutableStateOf(readEnum("albums.order", SortOrder.entries, SortOrder.Ascending))

    val artistSortByState: MutableState<ArtistSortBy> =
        mutableStateOf(readEnum("artists.by", ArtistSortBy.entries, ArtistSortBy.Name))
    val artistSortOrderState: MutableState<SortOrder> =
        mutableStateOf(readEnum("artists.order", SortOrder.entries, SortOrder.Ascending))

    val playlistSongsSortByState: MutableState<PlaylistSongSortBy> =
        mutableStateOf(readEnum("playlist_songs.by", PlaylistSongSortBy.entries, PlaylistSongSortBy.Position))
    val playlistSongsSortOrderState: MutableState<SortOrder> =
        mutableStateOf(readEnum("playlist_songs.order", SortOrder.entries, SortOrder.Ascending))

    val albumSongsSortByState: MutableState<PlaylistSongSortBy> =
        mutableStateOf(readEnum("album_songs.by", PlaylistSongSortBy.entries, PlaylistSongSortBy.Position))
    val albumSongsSortOrderState: MutableState<SortOrder> =
        mutableStateOf(readEnum("album_songs.order", SortOrder.entries, SortOrder.Ascending))

    fun setSongSortBy(value: SongSortBy) {
        songSortByState.value = value
        writePref("songs.by", value.name)
    }

    fun toggleSongSortOrder() {
        songSortOrderState.value = !songSortOrderState.value
        writePref("songs.order", songSortOrderState.value.name)
    }

    fun setAlbumSortBy(value: AlbumSortBy) {
        albumSortByState.value = value
        writePref("albums.by", value.name)
    }

    fun toggleAlbumSortOrder() {
        albumSortOrderState.value = !albumSortOrderState.value
        writePref("albums.order", albumSortOrderState.value.name)
    }

    fun setArtistSortBy(value: ArtistSortBy) {
        artistSortByState.value = value
        writePref("artists.by", value.name)
    }

    fun toggleArtistSortOrder() {
        artistSortOrderState.value = !artistSortOrderState.value
        writePref("artists.order", artistSortOrderState.value.name)
    }

    fun setPlaylistSongsSortBy(value: PlaylistSongSortBy) {
        playlistSongsSortByState.value = value
        writePref("playlist_songs.by", value.name)
    }

    fun togglePlaylistSongsSortOrder() {
        playlistSongsSortOrderState.value = !playlistSongsSortOrderState.value
        writePref("playlist_songs.order", playlistSongsSortOrderState.value.name)
    }

    fun setAlbumSongsSortBy(value: PlaylistSongSortBy) {
        albumSongsSortByState.value = value
        writePref("album_songs.by", value.name)
    }

    fun toggleAlbumSongsSortOrder() {
        albumSongsSortOrderState.value = !albumSongsSortOrderState.value
        writePref("album_songs.order", albumSongsSortOrderState.value.name)
    }

    private inline fun <reified T : Enum<T>> readEnum(
        key: String,
        entries: List<T>,
        default: T
    ): T {
        val raw = readPref(key) ?: return default
        return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default
    }

    private fun readPref(key: String): String? = try {
        val p = java.util.Properties()
        if (prefsFile.isFile) prefsFile.inputStream().use { p.load(it) }
        p.getProperty(key)?.trim()
    } catch (t: Throwable) {
        null
    }

    private fun writePref(key: String, value: String) {
        try {
            val p = java.util.Properties()
            if (prefsFile.isFile) prefsFile.inputStream().use { p.load(it) }
            p.setProperty(key, value)
            prefsFile.parentFile?.mkdirs()
            prefsFile.outputStream().use { p.store(it, "RiPlay desktop sort settings") }
        } catch (t: Throwable) {
            // la persistenza non deve mai rompere l'app
        }
    }
}

// ── Etichette localizzate dei criteri di ordinamento ────────────────────────

fun SongSortBy.desktopLabel(): String = ds(
    when (this) {
        SongSortBy.PlayTime -> "sort.listening_time"
        SongSortBy.RelativePlayTime -> "sort.relative_listening_time"
        SongSortBy.Title -> "sort.title"
        SongSortBy.DateAdded -> "sort.date_added"
        SongSortBy.DatePlayed -> "sort.date_played"
        SongSortBy.DateLiked -> "sort.date_liked"
        SongSortBy.Artist -> "sort.artist"
        SongSortBy.Duration -> "sort.duration"
        SongSortBy.AlbumName -> "sort.album"
    }
)

fun AlbumSortBy.desktopLabel(): String = ds(
    when (this) {
        AlbumSortBy.Title -> "sort.album"
        AlbumSortBy.Year -> "sort.album_year"
        AlbumSortBy.DateAdded -> "sort.date_added"
        AlbumSortBy.Artist -> "sort.artist"
        AlbumSortBy.Songs -> "sort.songs_number"
        AlbumSortBy.Duration -> "sort.duration"
    }
)

fun ArtistSortBy.desktopLabel(): String = ds(
    when (this) {
        ArtistSortBy.Name -> "sort.name"
        ArtistSortBy.DateAdded -> "sort.date_added"
    }
)

fun PlaylistSongSortBy.desktopLabel(): String = ds(
    when (this) {
        PlaylistSongSortBy.Album -> "sort.album"
        PlaylistSongSortBy.AlbumYear -> "sort.album_year"
        PlaylistSongSortBy.Artist -> "sort.artist"
        PlaylistSongSortBy.ArtistAndAlbum -> "sort.artist_album"
        PlaylistSongSortBy.DatePlayed -> "sort.date_played"
        PlaylistSongSortBy.PlayTime -> "sort.listening_time"
        PlaylistSongSortBy.RelativePlayTime -> "sort.relative_listening_time"
        PlaylistSongSortBy.Position -> "sort.position"
        PlaylistSongSortBy.Title -> "sort.title"
        PlaylistSongSortBy.Duration -> "sort.duration"
        PlaylistSongSortBy.DateLiked -> "sort.date_liked"
        PlaylistSongSortBy.DateAdded -> "sort.date_added"
    }
)

