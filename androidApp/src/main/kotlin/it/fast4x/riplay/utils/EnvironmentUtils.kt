package it.fast4x.riplay.utils

import it.fast4x.riplay.data.insert
import it.fast4x.riplay.data.insertMediaItem
import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.core.os.bundleOf
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import it.fast4x.environment.requests.LibraryPage
import io.ktor.client.plugins.ClientRequestException
import io.ktor.http.HttpStatusCode
import it.fast4x.environment.Environment
import it.fast4x.environment.Environment.getBestQuality
import it.fast4x.environment.EnvironmentExt.addToPlaylist
import it.fast4x.environment.EnvironmentExt.likeVideoOrSong
import it.fast4x.environment.EnvironmentExt.removelikeVideoOrSong
import it.fast4x.environment.models.bodies.ContinuationBody
import it.fast4x.environment.models.bodies.SearchBody
import it.fast4x.environment.requests.playlistPage
import it.fast4x.environment.requests.searchPage
import it.fast4x.environment.requests.song
import it.fast4x.environment.utils.EnvironmentPreferenceItem
import it.fast4x.environment.utils.EnvironmentPreferences
import it.fast4x.environment.utils.fromMusicShelfRenderer
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.EXPLICIT_PREFIX
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.commonutils.durationTextToMillis
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.Database.Companion.getLikedAt
import it.fast4x.riplay.data.models.Album
import it.fast4x.riplay.data.models.Artist
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.SongAlbumMap
import it.fast4x.riplay.data.models.SongArtistMap
import it.fast4x.riplay.data.models.SongPlaylistMap
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.musicvault.MusicVaultRepository
import it.fast4x.riplay.enums.MusicVaultState
import it.fast4x.riplay.extensions.lastfm.sendLoveTrack
import it.fast4x.riplay.extensions.lastfm.sendUnloveTrack
import it.fast4x.riplay.extensions.listenbrainz.sendListenBrainzLoveTrack
import it.fast4x.riplay.extensions.listenbrainz.sendListenBrainzUnloveTrack
import it.fast4x.riplay.extensions.appviewmodel.isNetworkConnected
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.screens.settings.isYtSyncEnabled
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.serialization.ExperimentalSerializationApi
import timber.log.Timber
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.absoluteValue
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

val Environment.AlbumItem.asAlbum: Album
    get() = Album (
        id = key,
        title = info?.name,
        thumbnailUrl = thumbnail?.url,
        year = year,
        authorsText = authors?.joinToString(", ") { it.name ?: "" },
    )

fun Environment.Podcast.toPlaylist(browseId: String): Playlist
        = Playlist (
    browseId = browseId,
    name = title,
    isPodcast = true
)

val Environment.PlaylistItem.asPlaylist: Playlist
    get() = Playlist (
        browseId = key,
        name = info?.name.toString(),
        isPodcast = false
    )

val Environment.Podcast.EpisodeItem.asMediaItem: MediaItem
    @UnstableApi
    get() = MediaItem.Builder()
        .setMediaId(videoId)
        .setUri(videoId)
        .setCustomCacheKey(videoId)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(author.toString())
                .setAlbumTitle(title)
                .setArtworkUri(thumbnail.getBestQuality()?.url?.toUri())
                .setExtras(
                    bundleOf(
                        //"albumId" to album?.endpoint?.browseId,
                        "durationText" to durationString,
                        "artistNames" to author,
                        //"artistIds" to authors?.mapNotNull { it.endpoint?.browseId },
                        "isPodcast" to true
                    )
                )

                .build()
        )
        .build()


@UnstableApi
suspend fun Environment.SongItem.toMediaItem(): MediaItem {
    val database = Database
    val localSong = database.song(key).firstOrNull()

    val musicVaultState = localSong?.musicVaultState ?: MusicVaultState.NONE
    val isLocal = localSong?.isLocal ?: false
    val musicVaultFileName = localSong?.musicVaultFileName

    val vaultUri = if (musicVaultState == MusicVaultState.COMPLETED) {
        MusicVaultRepository.resolveMusicVaultUri(musicVaultFileName)
    } else {
        null
    }

    val finalUri = when {
        musicVaultState == MusicVaultState.COMPLETED -> vaultUri ?: key.toUri()
        isLocal -> ContentUris.withAppendedId(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            key.substringAfter(LOCAL_KEY_PREFIX).toLong()
        )
        else -> key.toUri()
    }

    val cacheKey = if (musicVaultState == MusicVaultState.COMPLETED) {
        musicVaultCacheKey(key)
    } else {
        key
    }

    return MediaItem.Builder()
        .setMediaId(key)
        .setUri(finalUri)
        .setCustomCacheKey(cacheKey)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(info?.name)
                .setArtist(
                    authors?.filter { it.name?.matches(Regex("\\s*([,&])\\s*")) == false }
                        ?.joinToString(", ") { it.name ?: "" }
                )
                .setAlbumTitle(album?.name)
                .setArtworkUri(
                    localSong?.let { MusicVaultRepository.resolveThumbnailUri(it) }
                        ?: thumbnail?.url?.toUri()
                )
                .setExtras(
                    bundleOf(
                        "albumId" to album?.endpoint?.browseId,
                        "durationText" to durationText,
                        "artistNames" to authors?.filter { it.endpoint != null }
                            ?.mapNotNull { it.name },
                        "artistIds" to authors?.mapNotNull { it.endpoint?.browseId },
                        EXPLICIT_BUNDLE_TAG to explicit,
                        "setVideoId" to setVideoId,
                        "isOfficialMusicVideo" to isOfficialMusicVideo,
                        "isOfficialUploadByArtistContent" to isOfficialUploadByArtistContent,
                        "isUserGeneratedContent" to isUserGeneratedContent,
                        "isVideo" to !isAudioOnly,

                        "musicVaultState" to musicVaultState.name,
                        "musicVaultFileName" to musicVaultFileName,
                        "musicVaultThumbnailFileName" to localSong?.musicVaultThumbnailFileName,
                        "isLocal" to isLocal
                    )
                )
                .build()
        )
        .build()
}


val Environment.SongItem.asMediaItem: MediaItem
    @UnstableApi
    get() {
        // Se il brano è già stato scaricato in Music Vault, anche le liste
        // online (ricerca, home, playlist remote...) devono costruire un
        // MediaItem locale: altrimenti la riproduzione passa dal player
        // YouTube e offline (o se il video non è più disponibile) fallisce
        // pur avendo il file sul dispositivo.
        val vaultSong = MusicVaultRepository.completedSong(key)
        val vaultUri = vaultSong?.let { MusicVaultRepository.resolveMusicVaultUri(it) }
        val isVault = vaultSong != null && vaultUri != null
        val artworkUri = vaultSong?.let { MusicVaultRepository.resolveThumbnailUri(it) }
            ?: thumbnail?.url?.toUri()

        return MediaItem.Builder()
            .setMediaId(key)
            .setUri(if (isVault) vaultUri else key.toUri())
            .setCustomCacheKey(if (isVault) musicVaultCacheKey(key) else key)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(info?.name)
                    .setArtist(authors?.filter {it.name?.matches(Regex("\\s*([,&])\\s*")) == false }?.joinToString(", ") { it.name ?: "" })
                    .setAlbumTitle(album?.name)
                    .setArtworkUri(artworkUri)
                    .setExtras(
                        bundleOf(
                            "albumId" to album?.endpoint?.browseId,
                            "durationText" to durationText,
                            "artistNames" to authors?.filter { it.endpoint != null }
                                ?.mapNotNull { it.name },
                            "artistIds" to authors?.mapNotNull { it.endpoint?.browseId },
                            EXPLICIT_BUNDLE_TAG to explicit,
                            "setVideoId" to setVideoId,
                            "isOfficialMusicVideo" to isOfficialMusicVideo,
                            "isOfficialUploadByArtistContent" to isOfficialUploadByArtistContent,
                            "isUserGeneratedContent" to isUserGeneratedContent,
                            "isVideo" to !isAudioOnly,
                        ).apply {
                            if (isVault) {
                                putString("musicVaultState", MusicVaultState.COMPLETED.name)
                                putString("musicVaultFileName", vaultSong.musicVaultFileName)
                                putString("musicVaultThumbnailFileName", vaultSong.musicVaultThumbnailFileName)
                                putBoolean("isLocal", true)
                            }
                        }
                    )
                    .build()
            )
            .build()
    }



val Environment.SongItem.asVideoMediaItem: MediaItem
    @UnstableApi
    get() {
        val vaultSong = MusicVaultRepository.completedSong(key)
        val vaultUri = vaultSong?.let { MusicVaultRepository.resolveMusicVaultUri(it) }
        val isVault = vaultSong != null && vaultUri != null
        val artworkUri = vaultSong?.let { MusicVaultRepository.resolveThumbnailUri(it) }
            ?: thumbnail?.url?.toUri()

        return MediaItem.Builder()
            .setMediaId(key)
            .setUri(if (isVault) vaultUri else key.toUri())
            .setCustomCacheKey(if (isVault) musicVaultCacheKey(key) else key)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(info?.name)
                    .setArtist(authors?.filter {it.name?.matches(Regex("\\s*([,&])\\s*")) == false }?.joinToString(", ") { it.name ?: "" })
                    .setAlbumTitle(album?.name)
                    .setArtworkUri(artworkUri)
                    .setExtras(
                        bundleOf(
                            "albumId" to album?.endpoint?.browseId,
                            "durationText" to durationText,
                            "artistNames" to authors?.filter { it.endpoint != null }
                                ?.mapNotNull { it.name },
                            "artistIds" to authors?.mapNotNull { it.endpoint?.browseId },
                            EXPLICIT_BUNDLE_TAG to explicit,
                            "setVideoId" to setVideoId,
                            "isOfficialMusicVideo" to isOfficialMusicVideo,
                            "isOfficialUploadByArtistContent" to isOfficialUploadByArtistContent,
                            "isUserGeneratedContent" to isUserGeneratedContent,
                            "isVideo" to true,
                        ).apply {
                            if (isVault) {
                                putString("musicVaultState", MusicVaultState.COMPLETED.name)
                                putString("musicVaultFileName", vaultSong.musicVaultFileName)
                                putString("musicVaultThumbnailFileName", vaultSong.musicVaultThumbnailFileName)
                                putBoolean("isLocal", true)
                            }
                        }
                    )
                    .build()
            )
            .build()
    }

val Environment.SongItem.asSong: Song
    @UnstableApi
    get() = Song (
        id = key,
        title = info?.name ?: "",
        artistsText = authors?.joinToString(", ") { it.name ?: "" },
        durationText = durationText,
        thumbnailUrl = thumbnail?.url
    )


val Environment.VideoItem.asMediaItem: MediaItem
    @UnstableApi
    get() = MediaItem.Builder()
        .setMediaId(key)
        .setUri(key)
        .setCustomCacheKey(key)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(info?.name)
                .setArtist(authors?.joinToString(", ") { it.name ?: "" })
                .setArtworkUri(thumbnail?.url?.toUri())
                .setExtras(
                    bundleOf(
                        "durationText" to durationText,
                        "artistNames" to authors?.filter { it.endpoint != null }
                            ?.mapNotNull { it.name },
                        "artistIds" to authors?.mapNotNull { it.endpoint?.browseId },
                        "isOfficialMusicVideo" to isOfficialMusicVideo,
                        "isOfficialUploadByArtistContent" to isOfficialUploadByArtistContent,
                        "isUserGeneratedContent" to isUserGeneratedContent,
                        "isVideo" to true,
                        // "artistNames" to if (isOfficialMusicVideo) authors?.filter { it.endpoint != null }?.mapNotNull { it.name } else null,
                        // "artistIds" to if (isOfficialMusicVideo) authors?.mapNotNull { it.endpoint?.browseId } else null,
                    )
                )
                .build()
        )
        .build()

@ExperimentalSerializationApi
@JvmName("ResultInnertubeItemsPageCompleted")
suspend fun Result<Environment.ItemsPage<Environment.SongItem>?>.completed(
    maxDepth: Int =  Int.MAX_VALUE
): Result<Environment.ItemsPage<Environment.SongItem>?> = runCatching {
    val page = getOrThrow()
    val songs = page?.items.orEmpty().toMutableList()
    var continuation = page?.continuation

    var depth = 0
    var continuationsList = arrayOf<String>()
    //continuationsList += continuation.orEmpty()

    println("mediaItem playlist completed() continuation? $continuation")

    while (continuation != null && depth++ < maxDepth) {
        val newSongs = Environment
            .playlistPage(
                body = ContinuationBody(continuation = continuation)
            )
            ?.getOrNull()
            ?.takeUnless { it.items.isNullOrEmpty() } ?: break

        newSongs.items?.let { songs += it.filter { it !in songs } }
        continuation = newSongs.continuation

        //println("mediaItem loop $depth continuation founded ${continuationsList.contains(continuation)} $continuation")
        if (continuationsList.contains(continuation)) break

        continuationsList += continuation.orEmpty()
        //println("mediaItem loop continuationList size ${continuationsList.size}")
    }

    page?.copy(items = songs, continuation = null)
}.also { it.exceptionOrNull()?.printStackTrace() }

@ExperimentalSerializationApi
@JvmName("ResultInnertubePlaylistOrAlbumPageCompleted")
suspend fun Result<Environment.PlaylistOrAlbumPage>.completed(
    maxDepth: Int =  Int.MAX_VALUE
): Result<Environment.PlaylistOrAlbumPage> = runCatching {
    val page = getOrThrow()
    val songsPage = runCatching {
        page.songsPage
    }.onFailure {
        println("Innertube songsPage PlaylistOrAlbumPage>.completed ${it.stackTraceToString()}")
    }
    val itemsPage = songsPage.completed(maxDepth).getOrThrow()
    page.copy(songsPage = itemsPage)
}.onFailure {
    println("Innertube PlaylistOrAlbumPage>.completed ${it.stackTraceToString()}")
}

suspend fun Result<LibraryPage?>.completed(): Result<LibraryPage> = runCatching {
    val page = getOrThrow()
    val items = page?.items?.toMutableList()
    var continuation = page?.continuation
    while (continuation != null) {
        val continuationPage = Environment.libraryContinuation(continuation).getOrNull()
        if (continuationPage != null)
            if (items != null) {
                items += continuationPage.items
            }

        continuation = continuationPage?.continuation
    }
    LibraryPage(
        items = items ?: emptyList(),
        continuation = page?.continuation
    )
}

@ExperimentalSerializationApi
@OptIn(UnstableApi::class)
suspend fun matchSong(song: Song, playlistId : Long = -1L, position : Int = -1, playlist : Playlist? = null): Boolean {

    Timber.d("matchSong called: song = $song playlistId = $playlistId position = $position playlist = $playlist")

    val isExtPlaylist = (song.thumbnailUrl == "") && (song.durationText != "0:00")
    val random4Digit  = Random.nextInt(1000, 10000)

    fun filteredText(text : String): String{
        val filteredText = text
            .lowercase()
            .replace("(", " ")
            .replace(")", " ")
            .replace("-", " ")
            .replace("lyrics", "")
            .replace("vevo", "")
            .replace(" hd", "")
            .replace("official video", "")
            .filter {it.isLetterOrDigit() || it.isWhitespace() || it == '\'' || it == ',' }
            .replace(Regex("\\s+"), " ")
        return filteredText
    }

    val searchQuery = Environment.searchPage(
        body = SearchBody(
            query = filteredText("${cleanPrefix(song.title)} ${song.artistsText}"),
            params = Environment.SearchFilter.Song.value
        ),
        fromMusicShelfRendererContent = Environment.SongItem.Companion::fromMusicShelfRenderer
    )

    val searchResults = searchQuery?.getOrNull()?.items

    Timber.d("matchSong: $searchResults")

    val sourceSongWords = filteredText(cleanPrefix(song.title))
        .split(" ").filter { it.isNotEmpty() }
    val lofi = sourceSongWords.contains("lofi")
    val rock = sourceSongWords.contains("rock")
    val reprise = sourceSongWords.contains("reprise")
    val unplugged = sourceSongWords.contains("unplugged")
    val instrumental = sourceSongWords.contains("instrumental")
    val remix = sourceSongWords.contains("remix")
    val acapella = sourceSongWords.contains("acapella")
    val acoustic = sourceSongWords.contains("acoustic")
    val live = sourceSongWords.contains("live")
    val concert = sourceSongWords.contains("concert")
    val tour = sourceSongWords.contains("tour")
    val redux = sourceSongWords.contains("redux")

    fun shuffle(word: String): String {
        val chars = word.toCharArray()
        for (i in chars.indices) {
            val randomIndex = Random.nextInt(chars.size)
            chars[i] = chars[randomIndex]
        }
        return String(chars)
    }

    fun findSongIndex() : Int {
        for (i in 0..4) {
            val requiredSong = searchResults?.getOrNull(i)
            val requiredSongWords = filteredText(cleanPrefix(requiredSong?.title ?: ""))
                .split(" ").filter { it.isNotEmpty() }

            val songMatched = (requiredSong != null)
                    && (requiredSongWords.any { it in sourceSongWords })
                    && (if (lofi) (requiredSongWords.any { it == "lofi" }) else requiredSongWords.all { it != "lofi" })
                    && (if (rock) (requiredSongWords.any { it == "rock" }) else requiredSongWords.all { it != "rock" })
                    && (if (reprise) (requiredSongWords.any { it == "reprise" }) else requiredSongWords.all { it != "reprise" })
                    && (if (unplugged) (requiredSongWords.any { it == "unplugged" }) else requiredSongWords.all { it != "unplugged" })
                    && (if (instrumental) (requiredSongWords.any { it == "instrumental" }) else requiredSongWords.all { it != "instrumental" })
                    && (if (remix) (requiredSongWords.any { it == "remix" }) else requiredSongWords.all { it != "remix" })
                    && (if (acapella) (requiredSongWords.any { it == "acapella" }) else requiredSongWords.all { it != "acapella" })
                    && (if (acoustic) (requiredSongWords.any { it == "acoustic" }) else requiredSongWords.all { it != "acoustic" })
                    && (if (live) (requiredSongWords.any { it == "live" }) else requiredSongWords.all { it != "live" })
                    && (if (concert) (requiredSongWords.any { it == "concert" }) else requiredSongWords.all { it != "concert" })
                    && (if (tour) (requiredSongWords.any { it == "tour" }) else requiredSongWords.all { it != "tour" })
                    && (if (redux) (requiredSongWords.any { it == "redux" }) else requiredSongWords.all { it != "redux" })
                    && (if (song.asMediaItem.isExplicit) {requiredSong.asMediaItem.isExplicit} else {true})
                    && (if (isExtPlaylist) {(durationTextToMillis(
                requiredSong.durationText ?: ""
            ) - durationTextToMillis(song.durationText ?: "")).absoluteValue <= 2000}
            else {true})

            if (songMatched) return i
        }
        return -1
    }

    // Il match viene calcolato UNA volta sola e riusato
    // (prima findSongIndex() veniva rieseguito anche dentro la transazione)
    val matchedIndex = findSongIndex()
    val matchedSong = searchResults?.getOrNull(matchedIndex)
    val matchedSongId = matchedSong?.asMediaItem?.mediaId
    val artistNameString = matchedSong?.asMediaItem?.mediaMetadata?.artist?.toString() ?: ""

    // Solo album/artisti con browseId REALE: niente più padri con id = ""
    // (prima il filtro era su endpoint != null, ma browseId poteva comunque essere null)
    val realAlbumId = matchedSong?.album?.endpoint?.browseId?.takeIf { it.isNotBlank() }
    val artistPairs = matchedSong?.authors
        ?.mapNotNull { author ->
            author.endpoint?.browseId?.takeIf { it.isNotBlank() }?.let { browseId ->
                browseId to author.name
            }
        }

    Timber.d("matchSong: $matchedIndex $matchedSong $matchedSongId $artistNameString $realAlbumId $artistPairs")

    // Esito della ricerca: viene restituito al chiamante prima di avviare la
    // transazione asincrona, cosi' la ui puo' mostrare un feedback reale.
    val matchedFound = matchedIndex != -1 && matchedSong != null && matchedSongId != null

    Database.asyncTransaction {
        try {
            if (matchedIndex != -1 && matchedSong != null && matchedSongId != null) {
                val ytSync = isYtSyncEnabled() && playlist != null && playlist.isYoutubePlaylist && playlist.isEditable

                Timber.d("matchSong: ytSync $ytSync")

                // 1) PADRE PRIMA DEI FIGLI: insert atteso (suspend) del brano matchato.
                //    Prima: Database.insert(matchedSong.asMediaItem) è fire-and-forget
                //    (lancia una coroutine e ritorna subito), quindi le mappe potevano
                //    essere scritte PRIMA del brano -> FOREIGN KEY constraint failed (787).
                //    insert(song) è @Insert(IGNORE): ritorna -1L se il brano esiste già,
                //    quindi qui il padre è GARANTITO in ogni caso.
                val matchedSongData = matchedSong.asSong.let { s ->
                    s.copy(
                        // stessa gestione del prefisso EXPLICIT fatta da Database.insertMediaItem(mediaItem)
                        title = if (!s.title.startsWith(EXPLICIT_PREFIX, true) && matchedSong.explicit)
                            EXPLICIT_PREFIX + s.title else s.title,
                        isAudioOnly = if (matchedSong.isAudioOnly) 1 else 0
                    )
                }
                insert(matchedSongData)

                Timber.d("matchSong: insert matchedSongData $matchedSongData")

                playlistId.let { plistId ->
                    if (playlistId == -1L || position == -1) return@let

                    // 2) rimozione LOCALE e sincrona della vecchia traccia dalla playlist
                    //    (è una riga figlia: sempre FK-safe, e deve avvenire prima della delete)

                    deleteSongFromPlaylist(song.id, plistId)

                    Timber.d("matchSong: deleteSongFromPlaylist ${song.id} $plistId")

                    // 3) ora che il padre esiste, la mappa playlist -> brano matchato
                    insert(
                        SongPlaylistMap(
                            songId = matchedSongId,
                            playlistId = plistId,
                            position = position
                        ).default()
                    )

                    Timber.d("matchSong: insert SongPlaylistMap ${matchedSongId} $plistId")
                }

                // 4) album solo se c'è un browseId reale (niente Album con id = ""),
                //    thumbnail aggiornata in sequenza, senza coroutine parallele
                realAlbumId?.let { albumId ->
                    insert(
                        Album(id = albumId, title = matchedSong.asMediaItem.mediaMetadata.albumTitle?.toString()),
                        SongAlbumMap(songId = matchedSongId, albumId = albumId, position = null)
                    )

                    Timber.d("matchSong: insert Album $albumId con AongAlbumMap")

                    Database.album(albumId).firstOrNull()?.let { album ->
                        update(album.copy(thumbnailUrl = matchedSong.thumbnail?.url))
                    }

                    Timber.d("matchSong: update Album $albumId")
                }

                // 5) artisti solo con browseId reale (niente Artist con id = "")
                if (!artistPairs.isNullOrEmpty()) {
                    insert(
                        artistPairs.map { (artistId, artistName) ->
                            Artist(id = artistId, name = artistName)
                        },
                        artistPairs.map { (artistId, _) ->
                            SongArtistMap(songId = matchedSongId, artistId = artistId)
                        }
                    )

                    Timber.d("matchSong: insert Artists $artistPairs")
                }

                Database.updateSongArtist(matchedSongId, artistNameString)

                Timber.d("matchSong: updateSongArtist $matchedSongId $artistNameString")

                // 5b) MATCH SINGOLO (nessuna playlist nel contesto).
                //     Quando la funzione è invocata senza playlist (playlistId = -1,
                //     es. icona "match" di SongItem su un brano Spotify/Deezer) il brano
                //     esterno va SOSTITUITO dal brano matchato: spostiamo su quest'ultimo
                //     tutte le SongPlaylistMap (posizione e data di aggiunta comprese) e
                //     conserviamo like e tempo di ascolto del brano originale.
                //     Senza questo passaggio il match "singolo" non produceva alcun
                //     effetto visibile: le mappe restavano legate al brano esterno e,
                //     alla cancellazione dello stesso, venivano rimosse dal CASCADE.
                val standaloneMatch = playlistId == -1L && position == -1

                if (standaloneMatch && song.id != matchedSongId) {
                    val originalSong = Database.getSong(song.id)

                    transferSongPlaylistMaps(song.id, matchedSongId)

                    originalSong?.likedAt?.let { likedAt ->
                        Database.like(matchedSongId, likedAt)

                        Timber.d("matchSong: preserved likedAt $likedAt on $matchedSongId")
                    }

                    originalSong?.totalPlayTimeMs?.takeIf { it > 0 }?.let { playTime ->
                        Database.incrementTotalPlayTimeMs(matchedSongId, playTime)

                        Timber.d("matchSong: preserved totalPlayTimeMs $playTime on $matchedSongId")
                    }
                }


                // 6) cancellazione del brano originale: SOLO dopo aver staccato la
                //    sua SongPlaylistMap (punto 2) e mai se coincide con il brano matchato
                //    (evita di cancellare il brano a cui le mappe appena scritte referenziano)
                if (song.id != matchedSongId && (standaloneMatch || song.thumbnailUrl == "")) {
                    Database.delete(song)

                    Timber.d("matchSong: delete original song $song")
                }

                // 7) operazioni remote YouTube: SOLO rete + eventuale delete di una riga
                //    figlia (FK-safe). Nessuna scrittura locale da cui altro codice dipenda.
                if (ytSync && playlist != null && playlistId != -1L) {
                    CoroutineScope(Dispatchers.IO).launch {
                        if (removeYTSongFromPlaylist(song.id, playlist.browseId ?: "", playlist.id))
                            deleteSongFromPlaylist(song.id, playlistId)
                        addToPlaylist(playlist.browseId ?: "", matchedSongId)
                    }

                    Timber.d("matchSong: addToPlaylist $matchedSongId")
                }

            } else if (playlistId == -1L && position == -1) {

                // Match singolo senza playlist e nessun risultato: il brano resta
                // invariato. Prima questo caso finiva nel ramo sottostante, che
                // cancellava il brano (rimuovendolo con il CASCADE da tutte le
                // playlist) e lo reinseriva con un id casuale SENZA SongPlaylistMap.
                Timber.d("matchSong: standalone match without results, song left untouched ${song.id}")
            } else if (song.id == ((cleanPrefix(song.title) + song.artistsText).filter { it.isLetterOrDigit() })) {

                Timber.d("matchSong: song not matched")

                // Brano non trovato su YouTube: ordine corretto
                // mappa -> brano vecchio -> brano rimpiazzo -> nuova mappa.
                // Prima Database.delete(song) veniva eseguito con la SongPlaylistMap ancora attaccata.
                playlistId.let { plistId ->
                    if (plistId == -1L) return@let
                    deleteSongFromPlaylist(song.id, plistId)
                }

                val songNotFound = song.copy(
                    id = shuffle(song.artistsText + random4Digit + cleanPrefix(song.title) + "56Music")
                        .filter { it.isLetterOrDigit() }
                )
                Database.delete(song)
                insert(songNotFound)
                playlistId.let { plistId ->
                    if (plistId == -1L || position == -1) return@let
                    insert(
                        SongPlaylistMap(
                            songId = songNotFound.id,
                            playlistId = plistId,
                            position = position
                        ).default()
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Nessun errore DB deve più crashare l'app durante l'import
            Timber.e(e, "matchSongInPlaylist: db write failed for song ${song.id} (playlist $playlistId)")
        }
    }

    return matchedFound
}

/**
 * Sposta su un altro brano TUTTI i riferimenti alle playlist di un brano.
 *
 * Serve al match di una canzone "singola" (chiamata senza playlist, ovvero con
 * `playlistId = -1`): il brano esterno (Spotify/Deezer/ecc.) deve essere
 * sostituito dal brano trovato su YouTube in tutte le playlist in cui è già
 * presente, mantenendo posizione, data di aggiunta e setVideoId della mappa
 * originale.
 *
 * Le righe figlie vengono rimosse prima di essere reinserite con il nuovo
 * `songId`: `insert(songPlaylistMap)` è `@Insert(IGNORE)`, quindi se il brano
 * matchato è già presente in quella playlist la riga preesistente non viene
 * duplicata né sovrascritta.
 *
 * Deve essere invocata PRIMA di cancellare il brano originale: a valle il
 * CASCADE della foreign key non deve toccare le mappe appena spostate.
 */
private suspend fun Database.transferSongPlaylistMaps(fromSongId: String, toSongId: String) {
    if (fromSongId == toSongId) return

    Database.songPlaylistMaps(fromSongId).forEach { map ->
        // la riga figlia va staccata dal vecchio padre prima di ricrearla
        deleteSongFromPlaylist(fromSongId, map.playlistId)

        insert(map.copy(songId = toSongId))

        Timber.d("matchSong: moved SongPlaylistMap $fromSongId -> $toSongId (playlist ${map.playlistId}, position ${map.position})")
    }
}

suspend fun updateLocalPlaylist(song: Song){

    val matchedSong = Environment.song(song.id)?.getOrNull()
    val artistsNames = matchedSong?.authors?.filter { it.endpoint != null }?.map { it.name }
    val artistNameString = matchedSong?.asMediaItem?.mediaMetadata?.artist?.toString() ?: ""
    val artistsIds = matchedSong?.authors?.filter { it.endpoint != null }?.map { it.endpoint?.browseId }

    Database.asyncTransaction {
        if (matchedSong != null && song.id == matchedSong.asMediaItem.mediaId) {
            insert(
                Album(id = matchedSong.album?.endpoint?.browseId ?: "", title = matchedSong.asMediaItem.mediaMetadata.albumTitle?.toString()),
                SongAlbumMap(songId = matchedSong.asMediaItem.mediaId, albumId = matchedSong.album?.endpoint?.browseId ?: "", position = null)
            )
            CoroutineScope(Dispatchers.IO).launch {
                val album = Database.album(matchedSong.album?.endpoint?.browseId ?: "").firstOrNull()
                album?.copy(thumbnailUrl = matchedSong.thumbnail?.url)?.let { update(it) }
            }

            if ((artistsNames != null) && (artistsIds != null)) {
                artistsNames.let { artistNames ->
                    artistsIds.let { artistIds ->
                        if (artistNames.size == artistIds.size) {
                            insert(
                                artistNames.mapIndexed { index, artistName ->
                                    Artist(id = (artistIds[index]) ?: "", name = artistName)
                                },
                                artistIds.map { artistId ->
                                    SongArtistMap(songId = song.id, artistId = (artistId) ?: "")
                                }
                            )
                        }
                    }
                }
            }
            Database.updateSongArtist(matchedSong.asMediaItem.mediaId, artistNameString)
        }
    }
}

@ExperimentalSerializationApi
suspend fun addToYtPlaylist(localPlaylistId: Long, position: Int, ytplaylistId: String, mediaItems: List<MediaItem>){
    val canSyncNow = ytplaylistId.isNotBlank() && isNetworkConnected()
    var currentPosition = position

    mediaItems.chunked(50).forEachIndexed { index, items ->
        if (canSyncNow && index > 0) delay(2000)

        // Inserimento locale SEMPRE, così la playlist è aggiornata subito.
        items.forEachIndexed { itemIndex, item ->
            Database.asyncTransaction {
                if (songExist(item.mediaId) == 0){
                    Database.insert(item)
                }
                Database.insert(
                    SongPlaylistMap(
                        songId = item.mediaId,
                        playlistId = localPlaylistId,
                        position = currentPosition + itemIndex
                    ).default()
                )
            }
        }

        if (!canSyncNow) {
            if (ytplaylistId.isNotBlank()) {
                items.forEach { item ->
                    YouTubeSyncQueue.enqueueAddSongToPlaylist(
                        localPlaylistId = localPlaylistId,
                        songId = item.mediaId,
                        position = currentPosition,
                    )
                }
            }
        } else {
            addToPlaylist(ytplaylistId, items.map { it.mediaId })
                .onSuccess {
                    items.forEach { item ->
                        YouTubeSyncQueue.clearPendingPlaylistSong(localPlaylistId, item.mediaId)
                    }
                }
                .onFailure { e ->
                    println("YtMusic addToPlaylist (list of size ${items.size}) error: ${e.stackTraceToString()}")
                    // Fallback singolo: un singolo video non valido fa fallire
                    // l'intero chunk, quindi riprovo brano per brano e accodo
                    // quelli che anche così non passano.
                    items.forEach { item ->
                        addToPlaylist(ytplaylistId, item.mediaId)
                            .onSuccess {
                                YouTubeSyncQueue.clearPendingPlaylistSong(localPlaylistId, item.mediaId)
                            }
                            .onFailure {
                                YouTubeSyncQueue.enqueueAddSongToPlaylist(
                                    localPlaylistId = localPlaylistId,
                                    songId = item.mediaId,
                                    position = currentPosition,
                                )
                            }
                    }
                }
        }

        currentPosition += items.size
    }

    SmartMessage(
        if (canSyncNow)
            "${mediaItems.size} " + appContext().resources.getString(R.string.songs_added_in_yt)
        else
            appContext().resources.getString(R.string.sync_queued_offline),
        context = appContext(),
        durationLong = true
    )
}

@ExperimentalSerializationApi
suspend fun addSongToYtPlaylist(localPlaylistId: Long, position: Int, ytplaylistId: String, mediaItem: MediaItem){
    if (isYtSyncEnabled()) {
        // La modifica locale avviene SEMPRE: l'utente vede subito il brano
        // nella playlist, indipendentemente dallo stato della rete.
        Database.asyncTransaction {
            if (songExist(mediaItem.mediaId) == 0) {
                Database.insertMediaItem(mediaItem)
            }
            insert(
                SongPlaylistMap(
                    songId = mediaItem.mediaId,
                    playlistId = localPlaylistId,
                    position = position
                ).default()
            )
        }

        val canSyncNow = ytplaylistId.isNotBlank() && isNetworkConnected()
        if (!canSyncNow) {
            YouTubeSyncQueue.enqueueAddSongToPlaylist(localPlaylistId, mediaItem.mediaId, position)
            SmartMessage(
                appContext().resources.getString(R.string.songs_add_yt_sync_queued),
                context = appContext(),
                durationLong = true
            )
            return
        }

        addToPlaylist(ytplaylistId, mediaItem.mediaId)
            .onSuccess {
                YouTubeSyncQueue.clearPendingPlaylistSong(localPlaylistId, mediaItem.mediaId)
                SmartMessage(
                    appContext().resources.getString(R.string.songs_add_yt_success),
                    context = appContext(),
                    durationLong = true
                )
            }
            .onFailure {
                YouTubeSyncQueue.enqueueAddSongToPlaylist(localPlaylistId, mediaItem.mediaId, position)
                SmartMessage(
                    appContext().resources.getString(R.string.songs_add_yt_sync_queued),
                    context = appContext(),
                    durationLong = true
                )
            }
    }
}

@ExperimentalSerializationApi
@OptIn(UnstableApi::class)
suspend fun addToOnlineLikedSong(mediaItem: MediaItem){

    if(isEnabledLastFm()) {
        sendLoveTrack(mediaItem.mediaMetadata.artist as String,
            mediaItem.mediaMetadata.title as String
        )
        SmartMessage(
            appContext().resources.getString(R.string.song_liked_lastfm),
            context = appContext(),
            durationLong = false
        )
    }

    if(isEnabledListenBrainz()) {
        sendListenBrainzLoveTrack(
            mediaItem.mediaMetadata.artist as String,
            mediaItem.mediaMetadata.title as String
        )
        SmartMessage(
            appContext().resources.getString(R.string.song_liked_listenbrainz),
            context = appContext(),
            durationLong = false
        )
    }

    if (isYtSyncEnabled()) {
        // Stato desiderato calcolato PRIMA di toccare il DB: se non è già
        // piaciuto (o è "non piaciuto") l'azione è un like, altrimenti unlike.
        val targetLiked = getLikedAt(mediaItem.mediaId) in listOf(-1L, null)

        if (!targetLiked) {
            // Rimozione del like: delega alla funzione dedicata (gestisce anche
            // LastFM/ListenBrainz e la coda offline).
            removeFromOnlineLikedSong(mediaItem)
            return
        }

        // Applico subito in locale: la UI resta coerente anche offline.
        Database.asyncTransaction {
            if (songExist(mediaItem.mediaId) == 0) {
                Database.insertMediaItem(mediaItem)
            }
            like(mediaItem.mediaId, System.currentTimeMillis())
        }

        if (!isNetworkConnected()) {
            YouTubeSyncQueue.enqueueLikeSong(mediaItem.mediaId, true)
            SmartMessage(
                appContext().resources.getString(R.string.songs_liked_yt_sync_queued),
                context = appContext(),
                durationLong = false
            )
        } else {
            val result = likeVideoOrSong(mediaItem.mediaId)

            if (result.isSuccess) {
                YouTubeSyncQueue.clearPendingSong(mediaItem.mediaId)
                SmartMessage(
                    appContext().resources.getString(R.string.songs_liked_yt),
                    context = appContext(),
                    durationLong = false
                )
            } else {
                // La modifica locale è già salvata: la riporto online appena possibile.
                YouTubeSyncQueue.enqueueLikeSong(mediaItem.mediaId, true)
                SmartMessage(
                    appContext().resources.getString(R.string.songs_liked_yt_sync_queued),
                    context = appContext(),
                    durationLong = false
                )
            }
        }
    }
}

@ExperimentalSerializationApi
@OptIn(UnstableApi::class)
suspend fun removeFromOnlineLikedSong(mediaItem: MediaItem){

    if(isEnabledLastFm()) {
        sendUnloveTrack(mediaItem.mediaMetadata.artist as String,
            mediaItem.mediaMetadata.title as String
        )
        SmartMessage(
            appContext().resources.getString(R.string.song_unliked_lastfm),
            context = appContext(),
            durationLong = false
        )
    }

    if(isEnabledListenBrainz()) {
        sendListenBrainzUnloveTrack(
            mediaItem.mediaMetadata.artist as String,
            mediaItem.mediaMetadata.title as String
        )
        SmartMessage(
            appContext().resources.getString(R.string.song_unliked_listenbrainz),
            context = appContext(),
            durationLong = false
        )
    }

    if(isYtSyncEnabled()){
        // Rimozione esplicita del like: in locale la applico sempre.
        Database.asyncTransaction {
            if(songExist(mediaItem.mediaId) == 0){
                Database.insertMediaItem(mediaItem)
            }
            like(mediaItem.mediaId, null)
        }

        if (!isNetworkConnected()) {
            YouTubeSyncQueue.enqueueLikeSong(mediaItem.mediaId, false)
            SmartMessage(
                appContext().resources.getString(R.string.songs_liked_yt_sync_queued),
                context = appContext(),
                durationLong = false
            )
        } else {
            removelikeVideoOrSong(mediaItem.mediaId)
                .onSuccess {
                    YouTubeSyncQueue.clearPendingSong(mediaItem.mediaId)
                    SmartMessage(
                        appContext().resources.getString(R.string.song_unliked_yt),
                        context = appContext(),
                        durationLong = false
                    )
                }
                .onFailure {
                    YouTubeSyncQueue.enqueueLikeSong(mediaItem.mediaId, false)
                    SmartMessage(
                        appContext().resources.getString(R.string.songs_liked_yt_sync_queued),
                        context = appContext(),
                        durationLong = false
                    )
                }
        }
    }
}

@ExperimentalSerializationApi
@OptIn(UnstableApi::class)
suspend fun addToYtLikedSongs(mediaItems: List<MediaItem>){
    if (isYtSyncEnabled()) {
        val online = isNetworkConnected()
        mediaItems.forEachIndexed { index, item ->
            if (online) delay(1000.milliseconds)

            // Applico sempre in locale, indipendentemente dalla rete.
            Database.asyncTransaction {
                if (songExist(item.mediaId) == 0) {
                    Database.insert(item)
                }
                like(item.mediaId, System.currentTimeMillis())
            }

            if (!online) {
                YouTubeSyncQueue.enqueueLikeSong(item.mediaId, true)
                SmartMessage(
                    "${index + 1}/${mediaItems.size} " + appContext().resources.getString(R.string.songs_liked_yt_sync_queued),
                    context = appContext(),
                    durationLong = false
                )
            } else {
                likeVideoOrSong(item.mediaId).onSuccess {
                    YouTubeSyncQueue.clearPendingSong(item.mediaId)
                    SmartMessage(
                        "${index + 1}/${mediaItems.size} " + appContext().resources.getString(R.string.songs_liked_yt),
                        context = appContext(),
                        durationLong = false
                    )
                }.onFailure {
                    YouTubeSyncQueue.enqueueLikeSong(item.mediaId, true)
                    SmartMessage(
                        "${index + 1}/${mediaItems.size} " + appContext().resources.getString(R.string.songs_liked_yt_sync_queued),
                        context = appContext(),
                        durationLong = false
                    )
                }
            }
        }
    }
}

fun InitializeEnvironment(context: Context) {
    EnvironmentPreferences.preference = EnvironmentPreferenceItem(
        p0 = context.resources.getString(R.string.env_CrQ0JjAXgv),
        p1 = context.resources.getString(R.string.env_hNpBzzAn7i),
        p2 = context.resources.getString(R.string.env_lEi9YM74OL),
        p3 = context.resources.getString(R.string.env_C0ZR993zmk),
        p4 = context.resources.getString(R.string.env_w3TFBFL74Y),
        p5 = context.resources.getString(R.string.env_mcchaHCWyK),
        p6 = context.resources.getString(R.string.env_L2u4JNdp7L),
        p7 = context.resources.getString(R.string.env_sqDlfmV4Mt),
        p8 = context.resources.getString(R.string.env_WpLlatkrVv),
        p9 = context.resources.getString(R.string.env_1zNshDpFoh),
        p10 = context.resources.getString(R.string.env_mPVWVuCxJz),
        p11 = context.resources.getString(R.string.env_auDsjnylCZ),
        p12 = context.resources.getString(R.string.env_AW52cvJIJx),
        p13 = context.resources.getString(R.string.env_0RGAyC1Zqu),
        p14 = context.resources.getString(R.string.env_4Fdmu9Jkax),
        p15 = context.resources.getString(R.string.env_kuSdQLhP8I),
        p16 = context.resources.getString(R.string.env_QrgDKwvam1),
        p17 = context.resources.getString(R.string.env_wLwNESpPtV),
        p18 = context. resources.getString(R.string.env_JJUQaehRFg),
        p19 = context.resources.getString(R.string.env_i7WX2bHV6R),
        p20 = context.resources.getString(R.string.env_XpiuASubrV),
        p21 = context.resources.getString(R.string.env_lOlIIVw38L),
        p22 = context.resources.getString(R.string.env_mtcR0FhFEl),
        p23 = context.resources.getString(R.string.env_DTihHAFaBR),
        p24 = context.resources.getString(R.string.env_a4AcHS8CSg),
        p25 = context.resources.getString(R.string.env_krdLqpYLxM),
        p26 = context.resources.getString(R.string.env_ye6KGLZL7n),
        p27 = context.resources.getString(R.string.env_ec09m20YH5),
        p28 = context.resources.getString(R.string.env_LDRlbOvbF1),
        p29 = context. resources.getString(R.string.env_EEqX0yizf2),
        p30 = context.resources.getString(R.string.env_i3BRhLrV1v),
        p31 = context.resources.getString(R.string.env_MApdyHLMyJ),
        p32 = context.resources.getString(R.string.env_hizI7yLjL4),
        p33 = context.resources.getString(R.string.env_rLoZP7BF4c),
        p34 = context.resources.getString(R.string.env_nza34sU88C),
        p35 = context.resources.getString(R.string.env_dwbUvjWUl3),
        p36 = context.resources.getString(R.string.env_fqqhBZd0cf),
        p37 = context.resources.getString(R.string.env_9sZKrkMg8p),
        p38 = context.resources.getString(R.string.env_aQpNCVOe2i),
        p39 = context.resources.getString(R.string.env_XNl2TKXLlB),
        p40 = context.resources.getString(R.string.env_yNjbjspY8v),
        p41 = context.resources.getString(R.string.env_eZueG672lt),
        p42 = context.resources.getString(R.string.env_WkUFhXtC3G),
        p43 = context.resources.getString(R.string.env_z4Xe47r8Vs),


        )
}

