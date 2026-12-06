package it.fast4x.riplay.extensions.rewind.data

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.extensions.rewind.utils.RewindLog
import it.fast4x.riplay.extensions.rewind.utils.getRewindYear
import it.fast4x.riplay.extensions.rewind.utils.getYearRange
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull


class RewindViewModelFactory(
    private val y: Int? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(RewindViewModel::class.java)) {
            return RewindViewModel(y) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}


class RewindViewModel(y: Int? = null): ViewModel() {

    private val year: Int = y ?: getRewindYear()

    private val _uiState = MutableStateFlow(RewindUiState(year = year))
    val uiState: StateFlow<RewindUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadRewindData()
    }

    /**
     * Loads the rewind once. The previous implementation combined eight Room Flows
     * invalidated by every write on the Event table: starting the song of a slide
     * re-executed all the eight (heavy) aggregations and rebuilt the whole pager,
     * freezing the app. A Rewind is a snapshot of a year, so a single load is enough.
     */
    fun loadRewindData() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = RewindUiState(isLoading = true, year = year)
            val (from, to) = getYearRange(year)
            val startedAt = System.currentTimeMillis()
            // Watchdog: una chiamata SQLite bloccata non è interrompibile (il timeout
            // della coroutine non scatta), quindi il loader viene sbloccato da una
            // coroutine indipendente che gira sul main thread.
            val watchdog = launch {
                delay(WATCHDOG_TIMEOUT_MS)
                if (_uiState.value.isLoading) {
                    RewindLog.e("rewind of $year still loading after $WATCHDOG_TIMEOUT_MS ms, releasing the loader")
                    _uiState.value = RewindUiState(isLoading = false, year = year)
                }
            }
            try {
                // All the queries run in parallel and are isolated from each other:
                // a failure in a single section must not hide the whole summary.
                val state = withTimeoutOrNull(LOAD_TIMEOUT_MS) {
                    coroutineScope {
                        val songsDeferred = async(Dispatchers.IO) {
                            safeLoad("top songs", emptyList<SongMostListened>()) {
                                Database.songMostListenedByYear(from, to, TOP_LIMIT)
                            }
                        }
                        val albumsDeferred = async(Dispatchers.IO) {
                            safeLoad("top albums", emptyList<AlbumMostListened>()) {
                                Database.albumMostListenedByYear(from, to, TOP_LIMIT)
                            }
                        }
                        val artistsDeferred = async(Dispatchers.IO) {
                            safeLoad("top artists", emptyList<ArtistMostListened>()) {
                                Database.artistMostListenedByYear(from, to, TOP_LIMIT)
                            }
                        }
                        val playlistsDeferred = async(Dispatchers.IO) {
                            safeLoad("top playlists", emptyList<PlaylistMostListened>()) {
                                Database.playlistMostListenedByYear(from, to, TOP_LIMIT)
                            }
                        }
                        val songsCountDeferred = async(Dispatchers.IO) {
                            safeLoad<SongsListenedCount?>("songs count", null) {
                                Database.songsListenedCountByYear(from, to)
                            }
                        }
                        val albumsCountDeferred = async(Dispatchers.IO) {
                            safeLoad<AlbumsListenedCount?>("albums count", null) {
                                Database.albumsListenedCountByYear(from, to)
                            }
                        }
                        val artistsCountDeferred = async(Dispatchers.IO) {
                            safeLoad<ArtistsListenedCount?>("artists count", null) {
                                Database.artistsListenedCountByYear(from, to)
                            }
                        }
                        val playlistsCountDeferred = async(Dispatchers.IO) {
                            safeLoad<PlaylistsListenedCount?>("playlists count", null) {
                                Database.playlistsListenedCountByYear(from, to)
                            }
                        }
                        val daysListenedDeferred = async(Dispatchers.IO) {
                            safeLoad("days listened", 0) {
                                Database.listeningDaysByYear(from, to)
                            }
                        }
                        val peakHourDeferred = async(Dispatchers.IO) {
                            safeLoad<ListeningHour?>("favourite hour", null) {
                                Database.favouriteHourByYear(from, to)
                            }
                        }

                        buildUiState(
                            songs = songsDeferred.await(),
                            albums = albumsDeferred.await(),
                            artists = artistsDeferred.await(),
                            playlists = playlistsDeferred.await(),
                            songsCount = songsCountDeferred.await(),
                            albumsCount = albumsCountDeferred.await(),
                            artistsCount = artistsCountDeferred.await(),
                            playlistsCount = playlistsCountDeferred.await(),
                            daysListened = daysListenedDeferred.await(),
                            peakHour = peakHourDeferred.await()?.hour
                        )
                    }
                }
                if (state == null) {
                    // Never leave the screen on an endless loader: the summary is shown
                    // with the sections that were available.
                    RewindLog.e("rewind of $year not loaded within $LOAD_TIMEOUT_MS ms")
                    _uiState.value = RewindUiState(isLoading = false, year = year)
                } else {
                    RewindLog.d(
                        "rewind of $year loaded in ${System.currentTimeMillis() - startedAt} ms " +
                            "(songs=${state.topSongs.size}, albums=${state.topAlbums.size}, " +
                            "artists=${state.topArtists.size}, playlists=${state.topPlaylists.size})"
                    )
                    _uiState.value = state
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                RewindLog.e("error while loading the rewind of $year", e)
                _uiState.value = RewindUiState(isLoading = false, year = year)
            } finally {
                watchdog.cancel()
            }
        }
    }

    private suspend fun <T> safeLoad(
        section: String,
        fallback: T,
        query: suspend () -> T
    ): T = try {
        query()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        RewindLog.e("impossible to load $section", e)
        fallback
    }

    private fun buildUiState(
        songs: List<SongMostListened>,
        albums: List<AlbumMostListened>,
        artists: List<ArtistMostListened>,
        playlists: List<PlaylistMostListened>,
        songsCount: SongsListenedCount?,
        albumsCount: AlbumsListenedCount?,
        artistsCount: ArtistsListenedCount?,
        playlistsCount: PlaylistsListenedCount?,
        daysListened: Int,
        peakHour: Int?
    ): RewindUiState {
        val favSong = songs.firstOrNull()?.let {
            AchievementData(
                title = it.song.title,
                subtitle = it.song.artistsText,
                thumbnailUrl = it.song.thumbnailUrl,
                minutes = it.minutes,
                levelEnum = calculateSongLevel(it.minutes),
                songPreview = it.song
            )
        }

        val favAlbum = albums.firstOrNull()?.let {
            AchievementData(
                title = it.album.title,
                subtitle = it.album.authorsText,
                thumbnailUrl = it.album.thumbnailUrl,
                minutes = it.minutes,
                levelEnum = calculateAlbumLevel(it.minutes),
                songPreview = null
            )
        }

        val favArtist = artists.firstOrNull()?.let {
            AchievementData(
                title = it.artist.name,
                subtitle = null,
                thumbnailUrl = it.artist.thumbnailUrl,
                minutes = it.minutes,
                levelEnum = calculateArtistLevel(it.minutes),
                songPreview = null
            )
        }

        val favPlaylist = playlists.firstOrNull()?.let {
            AchievementData(
                title = it.playlist.name,
                subtitle = "${it.songs} brani",
                thumbnailUrl = null,
                minutes = it.minutes,
                levelEnum = calculatePlaylistLevel(it.minutes),
                songPreview = null
            )
        }

        val totals = TotalsData(
            songsCount = songsCount?.songs ?: 0,
            songsMinutes = songsCount?.minutes ?: 0,
            albumsCount = albumsCount?.albums ?: 0,
            albumsMinutes = albumsCount?.minutes ?: 0,
            artistsCount = artistsCount?.artists ?: 0,
            artistsMinutes = artistsCount?.minutes ?: 0,
            playlistsCount = playlistsCount?.playlists ?: 0,
            playlistsMinutes = playlistsCount?.minutes ?: 0
        )

        return RewindUiState(
            isLoading = false,
            topSongs = songs,
            topAlbums = albums,
            topArtists = artists,
            topPlaylists = playlists,
            favoriteSong = favSong,
            favoriteAlbum = favAlbum,
            favoriteArtist = favArtist,
            favoritePlaylist = favPlaylist,
            totals = totals,
            year = year,
            daysListened = daysListened,
            peakHour = peakHour
        )
    }

    companion object {
        private const val TOP_LIMIT = 10
        private const val LOAD_TIMEOUT_MS = 15_000L
        private const val WATCHDOG_TIMEOUT_MS = 20_000L
    }

    private fun calculateSongLevel(minutes: Long): SongLevel {
        return when (minutes) {
            in 0L..200L -> SongLevel.OBSESSION
            in 201L..500L -> SongLevel.ANTHEM
            in 501L..1000L -> SongLevel.SOUNDTRACK
            in 1001L..3000L -> SongLevel.ETERNAL_FLAME
            else -> SongLevel.UNDEFINED
        }
    }

    private fun calculateAlbumLevel(minutes: Long): AlbumLevel {
        return when (minutes) {
            in 0L..1000L -> AlbumLevel.DEEP_DIVE
            in 1001L..2500L -> AlbumLevel.ON_REPEAT
            in 2501L..5000L -> AlbumLevel.RESIDENT
            in 5001L..8000L -> AlbumLevel.SANCTUARY
            else -> AlbumLevel.UNDEFINED
        }
    }

    private fun calculateArtistLevel(minutes: Long): ArtistLevel {
        return when (minutes) {
            in 0L..2000L -> ArtistLevel.NEW_FAVORITE
            in 2001L..5000L -> ArtistLevel.A_LIST_FAN
            in 5001L..10000L -> ArtistLevel.THE_ARCHIVIST
            in 10001L..20000L -> ArtistLevel.THE_DEVOTEE
            else -> ArtistLevel.UNDEFINED
        }
    }

    private fun calculatePlaylistLevel(minutes: Long): PlaylistLevel {
        return when (minutes) {
            in 0L..500L -> PlaylistLevel.CURATOR
            in 501L..1500L -> PlaylistLevel.MASTERMIND
            in 1501L..3000L -> PlaylistLevel.PHENOMENON
            in 3001L..5000L -> PlaylistLevel.OPUS
            else -> PlaylistLevel.UNDEFINED
        }
    }
}
