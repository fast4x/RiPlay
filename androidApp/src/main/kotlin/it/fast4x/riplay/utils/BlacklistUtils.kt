package it.fast4x.riplay.utils

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.toMutableStateList
import it.fast4x.environment.Environment
import it.fast4x.riplay.R
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Album
import it.fast4x.riplay.data.models.Artist
import it.fast4x.riplay.data.models.Blacklist
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.data.models.PlaylistPreview
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.SongEntity
import it.fast4x.riplay.enums.BlacklistType
import it.fast4x.riplay.enums.PlaylistType
import it.fast4x.riplay.extensions.ondevice.Folder
import it.fast4x.riplay.ui.components.themed.SmartMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

//****************************************************************************************************************
// Helper condivisi per il confronto con la blacklist.
//****************************************************************************************************************

/**
 * Normalizza un path per il confronto blacklist:
 *  - separatori sempre '/'
 *  - nessuno spazio ai bordi
 *  - nessuno slash iniziale/finale
 *
 * Questo rende confrontabili i path relativi di MediaStore ("Music/Rock/"),
 * i `Folder.fullPath` ("/Music/Rock/") e i path assoluti delle vecchie versioni.
 */
fun normalizeBlacklistPath(path: String?): String =
    path.orEmpty().trim().replace('\\', '/').trim('/')

/**
 * `true` se [candidate] è coperto da una entry blacklist di tipo [type].
 *  - Song/Video/Album/Artist/Playlist -> match esatto sull'id
 *  - Folder -> match esatto oppure su una sottocartella
 */
fun isBlacklistedPath(type: String, blacklistPath: String?, candidate: String?): Boolean {
    val entry = normalizeBlacklistPath(blacklistPath)
    val value = normalizeBlacklistPath(candidate)
    if (entry.isEmpty() || value.isEmpty()) return false
    return when (type) {
        BlacklistType.Folder.name -> value == entry || value.startsWith("$entry/")
        // Il browseId delle playlist può arrivare con o senza il prefisso "VL"
        // (pagine/related vs righe salvate nel DB): il confronto ignora il
        // prefisso, lasciando invariati gli id numerici delle playlist locali.
        BlacklistType.Playlist.name -> value == entry || value.removePrefix("VL") == entry.removePrefix("VL")
        else -> value == entry
    }
}

/** `true` se [candidate] (id dell'entità) è blacklistato per il tipo [type]. */
fun List<Blacklist>?.isBlacklisted(type: BlacklistType, candidate: String?): Boolean =
    this?.any { it.type == type.name && isBlacklistedPath(it.type, it.path, candidate) } == true

/** `true` se brano/video [songId] o la sua cartella [folder] sono blacklistati. */
fun List<Blacklist>?.isBlacklistedSong(songId: String?, folder: String? = null): Boolean =
    isBlacklisted(BlacklistType.Song, songId) ||
            isBlacklisted(BlacklistType.Video, songId) ||
            isBlacklisted(BlacklistType.Folder, folder)

/** Tipo di blacklist corrispondente a un item proveniente da Environment. */
fun Environment.Item.blacklistType(): BlacklistType = when (this) {
    is Environment.SongItem -> if (isAudioOnly) BlacklistType.Song else BlacklistType.Video
    is Environment.VideoItem -> BlacklistType.Video
    is Environment.AlbumItem -> BlacklistType.Album
    is Environment.ArtistItem -> BlacklistType.Artist
    is Environment.PlaylistItem -> BlacklistType.Playlist
}

/** `true` se l'item Environment è blacklistato. */
fun List<Blacklist>?.isBlacklisted(item: Environment.Item?): Boolean =
    item != null && isBlacklisted(item.blacklistType(), item.key)

/**
 * Controllo blacklist per id di un brano, usato dal player:
 * oltre al match diretto sull'id verifica anche la cartella del brano
 * (le entry Folder non sono confrontabili in SQL con `Song.id`).
 */
suspend fun isSongBlacklisted(songId: String): Boolean {
    if (songId.isEmpty()) return false
    if (runCatching { Database.blacklisted(songId) > 0L }.getOrDefault(false)) return true
    val folder = runCatching { Database.songDao().getById(songId)?.folder }.getOrNull() ?: return false
    if (folder.isBlank()) return false
    val folders = runCatching {
        Database.blacklistedN(listOf(BlacklistType.Folder.name))
    }.getOrElse { return false }
    return folders.any { isBlacklistedPath(it.type, it.path, folder) }
}

fun insertOrUpdateBlacklist(
    playlistType: PlaylistType,
    preview: PlaylistPreview
) {
    val type = when (playlistType) {
        PlaylistType.OnDevicePlaylist -> BlacklistType.Folder.name
        else -> BlacklistType.Playlist.name
    }

    val path = when (playlistType) {
        PlaylistType.OnDevicePlaylist -> preview.folder.toString()
        else -> playlistBlacklistPath(preview.playlist) ?: preview.playlist.id.toString()
    }

    val name = preview.playlist.name

    CoroutineScope(Dispatchers.IO).launch {
        Database.upsert(
            Blacklist(
                id = Database.blacklist(type, path),
                type = type,
                name = name,
                path = path
            )
        )
        SmartMessage(appContext().getString(R.string.blacklisted, name), context = appContext())
    }
}

/**
 * Identificatore salvato in blacklist per una playlist:
 *  - playlist online: browseId senza prefisso "VL" (coerente con le sezioni Home)
 *  - playlist locale: id numerico
 */
private fun normalizePlaylistBlacklistPath(browseId: String?): String =
    browseId.orEmpty().trim().removePrefix("VL")

private fun playlistBlacklistPath(playlist: Playlist): String? =
    normalizePlaylistBlacklistPath(playlist.browseId).takeIf { it.isNotEmpty() }
        ?: playlist.id.takeIf { it > 0L }?.toString()

/** Aggiunge alla blacklist una playlist online o locale (pagina playlist, ecc.). */
fun insertOrUpdateBlacklist(
    playlist: Playlist
) {
    val type = BlacklistType.Playlist.name
    val name = playlist.name
    val path = playlistBlacklistPath(playlist) ?: return

    CoroutineScope(Dispatchers.IO).launch {
        Database.upsert(
            Blacklist(
                id = Database.blacklist(type, path),
                type = type,
                name = name,
                path = path
            )
        )
        SmartMessage(appContext().getString(R.string.blacklisted, name), context = appContext())
    }
}

/** Aggiunge alla blacklist una playlist proveniente da una pagina/related online. */
fun insertOrUpdateBlacklist(
    playlist: Environment.PlaylistItem
) {
    insertOrUpdateBlacklist(
        Playlist(
            name = playlist.info?.name ?: playlist.title.orEmpty(),
            browseId = playlist.key
        )
    )
}

fun insertOrUpdateBlacklist(
    album: Album
) {
    val type = BlacklistType.Album.name
    val name = album.title.toString()
    val path = album.id


    CoroutineScope(Dispatchers.IO).launch {
        path.let {
            Database.upsert(
                Blacklist(
                    id = Database.blacklist(type, it),
                    type = type,
                    name = name,
                    path = it
                )
            )
            SmartMessage(appContext().getString(R.string.blacklisted, name), context = appContext())
        }
    }
}

fun insertOrUpdateBlacklist(
    artist: Artist
) {
    val type = BlacklistType.Artist.name
    val name = artist.name.toString()
    val path = artist.id


    CoroutineScope(Dispatchers.IO).launch {
        path.let {
            Database.upsert(
                Blacklist(
                    id = Database.blacklist(type, it),
                    type = type,
                    name = name,
                    path = it
                )
            )
            SmartMessage(appContext().getString(R.string.blacklisted, name), context = appContext())
        }
    }
}

fun insertOrUpdateBlacklist(
    song: Song
) {
    val type = if (song.isVideo) BlacklistType.Video.name else BlacklistType.Song.name
    val name = song.title
    val path = song.id

    CoroutineScope(Dispatchers.IO).launch {
        path.let {
            Database.upsert(
                Blacklist(
                    id = Database.blacklist(type, it),
                    type = type,
                    name = name,
                    path = it
                )
            )
            SmartMessage(appContext().getString(R.string.blacklisted, name), context = appContext())
        }
    }
}

fun insertOrUpdateBlacklist(
    folder: Folder
) {
    val type = BlacklistType.Folder.name
    val name = folder.name
    val path = folder.fullPath

    CoroutineScope(Dispatchers.IO).launch {
        path.let {
            Database.upsert(
                Blacklist(
                    id = Database.blacklist(type, it),
                    type = type,
                    name = name,
                    path = it
                )
            )
            SmartMessage(appContext().getString(R.string.blacklisted, name), context = appContext())
        }
    }
}

