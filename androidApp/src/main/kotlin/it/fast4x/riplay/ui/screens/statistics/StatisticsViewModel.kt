package it.fast4x.riplay.ui.screens.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.enums.StatisticsType
import it.fast4x.riplay.extensions.statistics.data.AlbumListened
import it.fast4x.riplay.extensions.statistics.data.ArtistListened
import it.fast4x.riplay.extensions.statistics.data.PlaylistListened
import it.fast4x.riplay.extensions.statistics.data.SongListened
import it.fast4x.riplay.extensions.statistics.data.StatisticsDailyBucket
import it.fast4x.riplay.extensions.statistics.data.StatisticsHourlyBucket
import it.fast4x.riplay.extensions.statistics.data.StatisticsTotals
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
import timber.log.Timber
import java.time.ZoneId
import java.util.Locale

/**
 * Stato completo della schermata Statistiche per un singolo periodo.
 */
data class StatisticsUiState(
    val isLoading: Boolean = true,
    val type: StatisticsType? = null,
    val period: StatisticsPeriod? = null,
    val totals: StatisticsTotals = StatisticsTotals(),
    val previousTotals: StatisticsTotals? = null,
    /** Grafico dell'attività (ore/giorni/settimane/mesi/anni in base al periodo). */
    val activity: List<StatisticsChartPoint> = emptyList(),
    /** Distribuzione degli ascolti per ora del giorno (0..23). */
    val rhythm: List<StatisticsChartPoint> = emptyList(),
    val daysListened: Int = 0,
    val songs: List<SongListened> = emptyList(),
    val artists: List<ArtistListened> = emptyList(),
    val albums: List<AlbumListened> = emptyList(),
    val playlists: List<PlaylistListened> = emptyList(),
    val error: Boolean = false,
) {
    val hasData: Boolean get() = totals.totalPlays > 0 || totals.totalPlayTime > 0
}

private data class StatisticsSnapshot(
    val totals: StatisticsTotals,
    val previousTotals: StatisticsTotals?,
    val daily: List<StatisticsDailyBucket>,
    val hourly: List<StatisticsHourlyBucket>,
    val songs: List<SongListened>,
    val artists: List<ArtistListened>,
    val albums: List<AlbumListened>,
    val playlists: List<PlaylistListened>,
)

/**
 * Carica in parallelo tutti gli aggregati di un periodo.
 *
 * Il vecchio schermo osservava cinque Room Flow sull'intera tabella Event:
 * ogni scrittura (anche il solo avvio di un brano) rieseguiva tutte le query di
 * aggregazione e ricostruiva la lista. Le statistiche sono un'istantanea di un
 * periodo, quindi vengono lette una volta sola, con timeout e cache breve per
 * rendere immediato il passaggio da una scheda all'altra.
 */
class StatisticsViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(StatisticsUiState())
    val uiState: StateFlow<StatisticsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var cachedKey: String? = null
    private var cachedAt: Long = 0L
    private var cachedState: StatisticsUiState? = null

    fun load(
        type: StatisticsType,
        limit: Int,
        locale: Locale,
        force: Boolean = false,
    ) {
        val key = "${type.name}_${limit}_${locale.toLanguageTag()}"
        val cached = cachedState
        if (!force && key == cachedKey && cached != null &&
            System.currentTimeMillis() - cachedAt < CACHE_TTL_MS
        ) {
            _uiState.value = cached.copy(isLoading = false, type = type)
            return
        }

        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, type = type, error = false)
            val startedAt = System.currentTimeMillis()
            val period = statisticsPeriodOf(type)
            val zone = ZoneId.systemDefault()

            // Una query SQLite bloccata non è interrompibile dal timeout della
            // coroutine: il loader viene sbloccato da un watchdog indipendente.
            val watchdog = launch {
                delay(WATCHDOG_TIMEOUT_MS)
                if (_uiState.value.isLoading) {
                    Timber.e("statistics: load of $key still running after $WATCHDOG_TIMEOUT_MS ms")
                    _uiState.value = _uiState.value.copy(isLoading = false, error = true)
                }
            }

            try {
                val snapshot = withTimeoutOrNull(LOAD_TIMEOUT_MS) {
                    loadSnapshot(period, limit.coerceAtLeast(1))
                }

                if (snapshot == null) {
                    Timber.e("statistics: load of $key not completed within $LOAD_TIMEOUT_MS ms")
                    _uiState.value = _uiState.value.copy(isLoading = false, error = true)
                } else {
                    val state = buildUiState(type, period, snapshot, zone, locale)
                    cachedKey = key
                    cachedAt = System.currentTimeMillis()
                    cachedState = state
                    _uiState.value = state
                    Timber.d(
                        "statistics: $key loaded in ${System.currentTimeMillis() - startedAt} ms " +
                            "(plays=${state.totals.totalPlays}, songs=${state.songs.size}, " +
                            "artists=${state.artists.size}, albums=${state.albums.size}, " +
                            "playlists=${state.playlists.size})"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Timber.e(e, "statistics: error while loading $key")
                _uiState.value = _uiState.value.copy(isLoading = false, error = true)
            } finally {
                watchdog.cancel()
            }
        }
    }

    private suspend fun loadSnapshot(period: StatisticsPeriod, limit: Int): StatisticsSnapshot =
        coroutineScope {
            val from = period.current.from
            val to = period.current.to

            val totalsDeferred = async(Dispatchers.IO) {
                safeLoad("totals", StatisticsTotals()) { Database.statisticsTotals(from, to) }
            }
            val previousTotalsDeferred = async(Dispatchers.IO) {
                period.previous?.let { previous ->
                    safeLoad<StatisticsTotals?>("previous totals", null) {
                        Database.statisticsTotals(previous.from, previous.to)
                    }
                }
            }
            val dailyDeferred = async(Dispatchers.IO) {
                safeLoad("daily listening", emptyList<StatisticsDailyBucket>()) {
                    Database.statisticsDailyListening(from, to)
                }
            }
            val hourlyDeferred = async(Dispatchers.IO) {
                safeLoad("hourly listening", emptyList<StatisticsHourlyBucket>()) {
                    Database.statisticsHourlyListening(from, to)
                }
            }
            val songsDeferred = async(Dispatchers.IO) {
                safeLoad("top songs", emptyList<SongListened>()) {
                    Database.statisticsSongsMostListened(from, to, limit)
                }
            }
            val artistsDeferred = async(Dispatchers.IO) {
                safeLoad("top artists", emptyList<ArtistListened>()) {
                    Database.statisticsArtistsMostListened(from, to, limit)
                }
            }
            val albumsDeferred = async(Dispatchers.IO) {
                safeLoad("top albums", emptyList<AlbumListened>()) {
                    Database.statisticsAlbumsMostListened(from, to, limit)
                }
            }
            val playlistsDeferred = async(Dispatchers.IO) {
                safeLoad("top playlists", emptyList<PlaylistListened>()) {
                    Database.statisticsPlaylistsMostListened(from, to, limit)
                }
            }

            StatisticsSnapshot(
                totals = totalsDeferred.await(),
                previousTotals = previousTotalsDeferred.await(),
                daily = dailyDeferred.await(),
                hourly = hourlyDeferred.await(),
                songs = songsDeferred.await(),
                artists = artistsDeferred.await(),
                albums = albumsDeferred.await(),
                playlists = playlistsDeferred.await(),
            )
        }

    private fun buildUiState(
        type: StatisticsType,
        period: StatisticsPeriod,
        snapshot: StatisticsSnapshot,
        zone: ZoneId,
        locale: Locale,
    ): StatisticsUiState = StatisticsUiState(
        isLoading = false,
        type = type,
        period = period,
        totals = snapshot.totals,
        previousTotals = snapshot.previousTotals,
        activity = buildStatisticsChart(
            type = type,
            daily = snapshot.daily,
            hourly = snapshot.hourly,
            locale = locale,
            zone = zone,
        ),
        rhythm = buildStatisticsRhythm(snapshot.hourly),
        daysListened = statisticsDaysListened(snapshot.daily),
        songs = snapshot.songs,
        artists = snapshot.artists,
        albums = snapshot.albums,
        playlists = snapshot.playlists,
        error = false,
    )

    private suspend fun <T> safeLoad(
        section: String,
        fallback: T,
        query: suspend () -> T,
    ): T = try {
        query()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Timber.e(e, "statistics: impossible to load $section")
        fallback
    }

    companion object {
        private const val LOAD_TIMEOUT_MS = 15_000L
        private const val WATCHDOG_TIMEOUT_MS = 20_000L
        private const val CACHE_TTL_MS = 10_000L
    }
}
