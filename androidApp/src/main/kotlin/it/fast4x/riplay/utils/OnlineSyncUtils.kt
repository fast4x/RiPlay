package it.fast4x.riplay.utils

import it.fast4x.riplay.data.update
import it.fast4x.riplay.data.insert
import it.fast4x.riplay.data.insertMediaItem
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.media3.common.util.UnstableApi
import it.fast4x.environment.Environment
import it.fast4x.environment.EnvironmentExt
import it.fast4x.environment.utils.completed
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.Database.Companion.getAlbumsList
import it.fast4x.riplay.data.Database.Companion.getArtistsList
import it.fast4x.riplay.data.Database.Companion.update
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.extensions.preferences.rememberPreference
import it.fast4x.riplay.data.models.Album
import it.fast4x.riplay.data.models.Artist
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.data.models.SongPlaylistMap
import it.fast4x.riplay.extensions.appviewmodel.isNetworkConnected
import it.fast4x.riplay.ui.components.tab.toolbar.Descriptive
import it.fast4x.riplay.ui.components.tab.toolbar.DynamicColor
import it.fast4x.riplay.ui.components.tab.toolbar.MenuIcon
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.screens.settings.isYtSyncEnabled
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import timber.log.Timber

@ExperimentalSerializationApi
suspend fun importYTMPrivatePlaylists(): Boolean {
    if (isYtSyncEnabled() && isNetworkConnected()) {

        SmartMessage(
            message = appContext().resources.getString(R.string.syncing),
            durationLong = true,
            context = appContext(),
        )

        Environment.library("FEmusic_liked_playlists").completed().onSuccess { page ->

            val ytmPrivatePlaylists = page.items.filterIsInstance<Environment.PlaylistItem>()
                .filterNot { it.key == "VLLM" || it.key == "VLSE" }

            val localPlaylists = Database.ytmPrivatePlaylists().firstOrNull()
            val remotePlaylistIds = ytmPrivatePlaylists.map {
                if (it.key.startsWith("VL")) it.key.substringAfter("VL") else it.key
            }

            // Playlist YouTube non più presenti nella libreria remota
            // (rimosse dall'utente su YouTube Music): le togliamo in locale.
            localPlaylists
                ?.filter { playlist -> playlist.browseId != "LM" && playlist.browseId !in remotePlaylistIds }
                ?.forEach { playlist ->
                    Database.asyncTransaction { delete(playlist) }
                }

            ytmPrivatePlaylists.forEach { remotePlaylist ->
                withContext(Dispatchers.IO) {
                    val playlistIdChecked =
                        if (remotePlaylist.key.startsWith("VL")) remotePlaylist.key.substringAfter("VL") else remotePlaylist.key
                    if (playlistIdChecked.isEmpty()) return@withContext

                    // Cerchiamo la playlist locale per browseId su TUTTE le
                    // playlist, non solo quelle sincronizzate: una playlist
                    // "scollegata" (unlink) mantiene il browseId ma ha
                    // isYoutubePlaylist = false.
                    val localPlaylist = Database.playlistWithBrowseId(playlistIdChecked)

                    if (localPlaylist != null && !localPlaylist.isYoutubePlaylist) {
                        // L'utente l'ha convertita in playlist locale: non va
                        // ricreata né risincronizzata.
                        Timber.d("importYTMPrivatePlaylists: skip unlinked playlist $playlistIdChecked")
                        return@withContext
                    }

                    if (localPlaylist == null) {
                        Database.insert(
                            Playlist(
                                name = (remotePlaylist.title) ?: "",
                                browseId = playlistIdChecked,
                                isYoutubePlaylist = true,
                                isEditable = (remotePlaylist.isEditable == true)
                            )
                        )
                    } else {
                        // Il nome locale viene allineato al titolo remoto.
                        // In questo modo si "puliscono" anche i vecchi nomi
                        // con prefisso "account:" delle versioni precedenti.
                        val newName = remotePlaylist.title
                        if (!newName.isNullOrBlank() && localPlaylist.name != newName)
                            Database.updatePlaylistName(newName, localPlaylist.id)
                        if (remotePlaylist.isEditable == true && !localPlaylist.isEditable)
                            Database.update(localPlaylist.copy(isEditable = true))
                    }

                    Database.playlistWithSongsByBrowseId(playlistIdChecked).firstOrNull()?.let {
                          if (it.playlist.id != 0L && it.songs.isEmpty())
                            it.playlist.id.let { id ->
                                ytmPrivatePlaylistSync(
                                    it.playlist,
                                    id
                                )
                            }
                    }
                }
            }

            // La playlist dei brani "Mi piace" viene gestita una sola volta,
            // indipendentemente dal numero di playlist private.
            val ytmLikedSongsPlaylist = Database.playlistWithBrowseId("LM")

            if (ytmLikedSongsPlaylist == null) {
                Database.insert(
                    Playlist(
                        name = "Online liked music",
                        browseId = "LM",
                        isYoutubePlaylist = true,
                        isEditable = true
                    )
                )
            } else {
                // Rimuove eventuali prefissi legacy (es. "account:") accumulati
                // dalle versioni precedenti.
                val likedName = cleanPrefix(ytmLikedSongsPlaylist.name)
                if (likedName.isNotBlank() && likedName != ytmLikedSongsPlaylist.name)
                    Database.updatePlaylistName(likedName, ytmLikedSongsPlaylist.id)
            }

            Database.playlistWithSongsByBrowseId("LM").firstOrNull()?.let {
                if (it.playlist.id != 0L && it.songs.isEmpty())
                    it.playlist.id.let { id ->
                        ytmPrivatePlaylistSync(
                            it.playlist,
                            id
                        )
                    }
            }

        }.onFailure {
            println("Error importing YTM private playlists: ${it.stackTraceToString()}")
            return false
        }
        return true
    } else
        return false
}

@ExperimentalSerializationApi
@OptIn(UnstableApi::class)
fun ytmPrivatePlaylistSync(playlist: Playlist, playlistId: Long) {
    if (!isNetworkConnected()) return

    playlist.let { plist ->
        Database.asyncTransaction {
            runBlocking(Dispatchers.IO) {
                withContext(Dispatchers.IO) {
                    plist.browseId?.let {
                        EnvironmentExt.getPlaylist(
                            playlistId = it
                        ).completed()
                    }
                }
            }?.getOrNull()?.let { remotePlaylist ->
                CoroutineScope(Dispatchers.IO).launch {
                    withContext(Dispatchers.IO) {

                        println("ytmPrivatePlaylistSync Remote playlist editable: ${remotePlaylist.isEditable}")

                        // Update here playlist isEditable flag because library contain playlists but isEditable isn't always available
                        if (remotePlaylist.isEditable == true)
                            Database.update(playlist.copy(isEditable = true))

                        if (remotePlaylist.songs.isNotEmpty()) {
                            //Database.clearPlaylist(playlistId)

                            remotePlaylist.songs
                                .map(Environment.SongItem::asMediaItem)
                                // Insert awaited: Database.upsert(SongPlaylistMap) subito
                                // dopo ha una foreign key verso Song.
                                .onEach { Database.insertMediaItem(it) }
                                .mapIndexed { position, mediaItem ->
                                    SongPlaylistMap(
                                        songId = mediaItem.mediaId,
                                        playlistId = playlistId,
                                        position = position,
                                        setVideoId = mediaItem.mediaMetadata.extras?.getString("setVideoId"),
                                    ).default()
                                }
                                .onEach {
                                    Timber.d("ytmPrivatePlaylistSync synced list of setvideoid ${it.setVideoId}")
                                    Database.upsert(it)
                                }
                        }

                        /*localPlaylistSongs.filter { it.asMediaItem.mediaId !in remotePlaylist.songs.map { it.asMediaItem.mediaId } }
                            .forEach { song ->
                                deleteSongFromPlaylist(song.asMediaItem.mediaId, playlistId)
                            }*/
                    }
                }
            }
        }
    }
}

suspend fun importYTMSubscribedChannels(): Boolean {
    println("importYTMSubscribedChannels isYouTubeSyncEnabled() = ${isYtSyncEnabled()}}")
    if (isYtSyncEnabled() && isNetworkConnected()) {

        SmartMessage(
            message = appContext().resources.getString(R.string.syncing),
            durationLong = true,
            context = appContext(),
        )

        Environment.library("FEmusic_library_corpus_artists").completed().onSuccess { page ->

            val ytmArtists = page.items.filterIsInstance<Environment.ArtistItem>()

            println("YTM artists: $ytmArtists")

            ytmArtists.forEach { remoteArtist ->
                withContext(Dispatchers.IO) {

                    var localArtist = Database.artist(remoteArtist.key).firstOrNull()
                    println("Local artist: $localArtist")
                    println("Remote artist: $remoteArtist")

                    if (localArtist == null) {
                        localArtist = Artist(
                            id = remoteArtist.key,
                            name = remoteArtist.title,
                            thumbnailUrl = remoteArtist.thumbnail?.url,
                            bookmarkedAt = System.currentTimeMillis(),
                            isYoutubeArtist = true
                        )
                        Database.insert(localArtist)
                    } else {
                        localArtist.copy(
                            bookmarkedAt = localArtist.bookmarkedAt ?: System.currentTimeMillis(),
                            thumbnailUrl = remoteArtist.thumbnail?.url,
                            isYoutubeArtist = true
                        ).let { update(it) }
                    }


                }
            }
            val Artists = getArtistsList().firstOrNull()
            Database.asyncTransaction {
                Artists?.filter {artist -> artist?.isYoutubeArtist == true && artist.id !in ytmArtists.map { it.key } }?.forEach { artist ->
                    if (artist != null) update(artist.copy(isYoutubeArtist = false, bookmarkedAt = null))
                }
            }
        }
            .onFailure {
                println("Error importing YTM subscribed artists channels: ${it.stackTraceToString()}")
                return false
            }
        return true
    } else
        return false
}

suspend fun importYTMLikedAlbums(): Boolean {
    println("importYTMLikedAlbums isYouTubeSyncEnabled() = ${isYtSyncEnabled()}}")
    if (isYtSyncEnabled() && isNetworkConnected()) {

        SmartMessage(
            message = appContext().resources.getString(R.string.syncing),
            durationLong = true,
            context = appContext(),
        )

        Environment.library("FEmusic_liked_albums").completed().onSuccess { page ->

            val ytmAlbums = page.items.filterIsInstance<Environment.AlbumItem>()

            println("YTM albums: $ytmAlbums")

            ytmAlbums.forEach { remoteAlbum ->
                withContext(Dispatchers.IO) {

                    var localAlbum = Database.album(remoteAlbum.key).firstOrNull()
                    println("Local album: $localAlbum")
                    println("Remote album: $remoteAlbum")

                    if (localAlbum == null) {
                        localAlbum = Album(
                            id = remoteAlbum.key,
                            title = remoteAlbum.title,
                            thumbnailUrl = remoteAlbum.thumbnail?.url,
                            bookmarkedAt = System.currentTimeMillis(),
                            year = remoteAlbum.year,
                            authorsText = remoteAlbum.authors?.getOrNull(1)?.name,
                            isYoutubeAlbum = true
                        )
                        Database.insert(localAlbum)
                    } else {
                        localAlbum.copy(
                            isYoutubeAlbum = true,
                            bookmarkedAt = localAlbum.bookmarkedAt ?: System.currentTimeMillis(),
                            thumbnailUrl = remoteAlbum.thumbnail?.url)
                            .let { update(it) }
                    }

                }
            }
            val Albums = getAlbumsList().firstOrNull()
            Database.asyncTransaction {
                Albums?.filter {album -> album?.isYoutubeAlbum == true && album.id !in ytmAlbums.map { it.key } }?.forEach { album->
                    if (album != null) update(album.copy(isYoutubeAlbum = false, bookmarkedAt = null))
                }
            }
        }
            .onFailure {
                println("Error importing YTM liked albums: ${it.stackTraceToString()}")
                return false
            }
        return true
    } else
        return false
}

@ExperimentalSerializationApi
suspend fun removeYTSongFromPlaylist(
    songId: String,
    playlistBrowseId: String,
    playlistId: Long,
): Boolean {

    Timber.d("removeYTSongFromPlaylist removeSongFromPlaylist params songId = $songId, playlistBrowseId = $playlistBrowseId, playlistId = $playlistId")

    if (!isYtSyncEnabled()) return false

    // Offline: rimando la rimozione online a quando torna la connessione.
    if (!isNetworkConnected()) {
        YouTubeSyncQueue.enqueueRemoveSongFromPlaylist(playlistId, songId)
        return true
    }

    val songSetVideoId = Database.getSetVideoIdFromPlaylist(songId, playlistId).firstOrNull()
    Timber.d("removeYTSongFromPlaylist removeSongFromPlaylist songSetVideoId = $songSetVideoId")

    // Non presente online: nulla da rimuovere.
    if (songSetVideoId == null) return true

    val success = EnvironmentExt.removeFromPlaylist(
        playlistId = playlistBrowseId,
        videoId = songId,
        setVideoId = songSetVideoId
    ).isSuccess

    if (!success) {
        YouTubeSyncQueue.enqueueRemoveSongFromPlaylist(playlistId, songId)
    }

    return success
}




