package it.fast4x.riplay.ui.screens.statistics

import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.LocalPlayerAwareWindowInsets
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.LocalSelectedQueue
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.commonutils.toThumbnail
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.defaultQueue
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.enums.StatisticsCategory
import it.fast4x.riplay.enums.StatisticsType
import it.fast4x.riplay.ui.components.ButtonsRow
import it.fast4x.riplay.ui.components.LocalGlobalSheetState
import it.fast4x.riplay.ui.components.SwipeablePlaylistItem
import it.fast4x.riplay.ui.components.themed.HeaderWithIcon
import it.fast4x.riplay.ui.components.themed.NonQueuedMediaItemMenu
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.px
import it.fast4x.riplay.utils.addNext
import it.fast4x.riplay.utils.asMediaItem
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.forcePlayAtIndex
import it.fast4x.riplay.utils.numberFormatter
import it.fast4x.riplay.utils.thumbnailShape
import it.fast4x.riplay.utils.updateOnlineAlbum
import it.fast4x.riplay.utils.updateOnlineArtist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.ExperimentalSerializationApi
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * Statistiche di ascolto di un periodo.
 *
 * Riepilogo compatto (tempo, ascolti, brani/artisti/album distinti, confronto con
 * il periodo precedente), grafico dell'attività, ritmo di ascolto per ora e
 * classifica della categoria selezionata con tempo e numero di ascolti per voce.
 * Tutti i numeri arrivano da aggregati sull'intervallo locale esatto del periodo:
 * niente finestre scorrevoli, niente somme cumulative di sempre.
 */
@OptIn(ExperimentalAnimationApi::class, ExperimentalTextApi::class)
@ExperimentalSerializationApi
@UnstableApi
@Composable
fun StatisticsPage(
    navController: NavController,
    statisticsType: StatisticsType,
    onSwipeToLeft: () -> Unit = {},
    onSwipeToRight: () -> Unit = {}
) {
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val binder = LocalPlayerServiceBinder.current
    val menuState = LocalGlobalSheetState.current
    val windowInsets = LocalPlayerAwareWindowInsets.current
    val localSelectedQueue = LocalSelectedQueue.current
    val scope = rememberCoroutineScope()

    val disableScrollingText = appearanceSettings.disableScrollingText
    val navigationBarPosition = appSettings.navigationBarPosition
    val showStatsListeningTime = appSettings.showStatsListeningTime
    val maxStatisticsItems = appSettings.maxStatisticsItems
    val statisticsCategory = appSettings.statisticsCategory

    val thumbnailSizeDp = 52.dp
    val thumbnailSizePx = thumbnailSizeDp.px
    val songThumbnailSizeDp = Dimensions.thumbnails.song
    val songThumbnailSizePx = songThumbnailSizeDp.px

    // Un ViewModel per scheda: il periodo cambia il dataset, quindi ogni tab
    // mantiene il proprio stato e non mostra per un attimo i dati di un'altra.
    val viewModel = viewModel<StatisticsViewModel>(key = "statistics_${statisticsType.name}")
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Etichette di mesi/giorni nella lingua dell'app (impostazione interna, non
    // quella di sistema): LocalLocale espone la locale della configurazione.
    val appLocale = LocalLocale.current.platformLocale

    LaunchedEffect(statisticsType, maxStatisticsItems, appLocale) {
        viewModel.load(
            type = statisticsType,
            limit = maxStatisticsItems.number.toInt(),
            locale = appLocale,
        )
    }

    val buttonsList = listOf(
        StatisticsCategory.Songs to stringResource(R.string.songs),
        StatisticsCategory.Artists to stringResource(R.string.artists),
        StatisticsCategory.Albums to stringResource(R.string.albums),
        StatisticsCategory.Playlists to stringResource(R.string.playlists)
    )

    val (titleRes, iconRes) = when (statisticsType) {
        StatisticsType.Today -> R.string.today to R.drawable.stat_today
        StatisticsType.OneWeek -> R.string._1_week to R.drawable.stat_week
        StatisticsType.OneMonth -> R.string._1_month to R.drawable.stat_month
        StatisticsType.ThreeMonths -> R.string._3_month to R.drawable.stat_3months
        StatisticsType.SixMonths -> R.string._6_month to R.drawable.stat_6months
        StatisticsType.OneYear -> R.string._1_year to R.drawable.stat_year
        StatisticsType.All -> R.string.all to R.drawable.calendar_clear
    }

    val periodTitle = stringResource(titleRes)
    val periodLabel = statisticsPeriodLabel(state, statisticsType, appLocale)
    val totalsLabel =
        if (showStatsListeningTime) statisticsDurationLabel(state.totals.totalPlayTime) else ""

    val deltaPercent = remember(state.totals.totalPlayTime, state.previousTotals?.totalPlayTime) {
        statisticsDeltaPercent(
            current = state.totals.totalPlayTime,
            previous = state.previousTotals?.totalPlayTime ?: 0L
        )
    }

    val activityPeak = remember(state.activity) { statisticsBestPoint(state.activity) }
    val rhythmPeak = remember(state.rhythm) { statisticsBestPoint(state.rhythm) }

    val listState = rememberLazyListState()
    val maxSongPlayTime = state.songs.firstOrNull()?.playTime ?: 0L
    val maxArtistPlayTime = state.artists.firstOrNull()?.playTime ?: 0L
    val maxAlbumPlayTime = state.albums.firstOrNull()?.playTime ?: 0L
    val maxPlaylistPlayTime = state.playlists.firstOrNull()?.playTime ?: 0L

    val categoryTitle = when (statisticsCategory) {
        StatisticsCategory.Songs -> stringResource(R.string.statistics_top_songs)
        StatisticsCategory.Artists -> stringResource(R.string.statistics_top_artists)
        StatisticsCategory.Albums -> stringResource(R.string.statistics_top_albums)
        StatisticsCategory.Playlists -> stringResource(R.string.statistics_top_playlists)
    }
    val categoryCount = when (statisticsCategory) {
        StatisticsCategory.Songs -> state.songs.size
        StatisticsCategory.Artists -> state.artists.size
        StatisticsCategory.Albums -> state.albums.size
        StatisticsCategory.Playlists -> state.playlists.size
    }

    // Quota di ascolto: le voci sono già ordinate per tempo decrescente.
    val shareOthersLabel = stringResource(R.string.statistics_share_others)
    val shareEntries = remember(
        state.songs,
        state.artists,
        state.albums,
        state.playlists,
        statisticsCategory
    ) {
        when (statisticsCategory) {
            StatisticsCategory.Songs -> state.songs.map {
                StatisticsShareEntry(label = cleanPrefix(it.song.title), playTime = it.playTime)
            }

            StatisticsCategory.Artists -> state.artists.map {
                StatisticsShareEntry(label = it.artist.name ?: "", playTime = it.playTime)
            }

            StatisticsCategory.Albums -> state.albums.map {
                StatisticsShareEntry(label = it.album.title ?: "", playTime = it.playTime)
            }

            StatisticsCategory.Playlists -> state.playlists.map {
                StatisticsShareEntry(label = it.playlist.name, playTime = it.playTime)
            }
        }
    }
    val share = remember(shareEntries, state.totals.totalPlayTime, shareOthersLabel) {
        if (showStatsListeningTime) {
            statisticsShareOf(
                entries = shareEntries,
                totalPlayTime = state.totals.totalPlayTime,
                othersLabel = shareOthersLabel,
                maxSlices = SHARE_MAX_SLICES,
            )
        } else {
            StatisticsShare(emptyList(), 0, 0)
        }
    }

    Box(
        modifier = Modifier
            .background(colorPalette().background0)
            .fillMaxHeight()
            .fillMaxWidth(
                if (navigationBarPosition == NavigationBarPosition.Right) Dimensions.contentWidthRightBar else 1f
            )
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = windowInsets.only(WindowInsetsSides.End).asPaddingValues()
        ) {
            item(key = "header") {
                HeaderWithIcon(
                    title = periodTitle,
                    iconId = iconRes,
                    enabled = true,
                    showIcon = true,
                    onClick = {},
                    modifier = Modifier,
                    navController = navController
                )
            }

            item(key = "categories") {
                ButtonsRow(
                    buttons = buttonsList,
                    currentValue = statisticsCategory,
                    onValueUpdate = {
                        scope.launch {
                            appSettingsManager.updateSettings(
                                appSettingsManager.activeSettings.value.copy(
                                    statisticsCategory = it
                                )
                            )
                        }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            item(key = "loading") {
                StatisticsLoadingBar(visible = state.isLoading)
            }

            if (state.error && !state.hasData) {
                item(key = "error") {
                    StatisticsMessageCard(
                        iconId = R.drawable.musical_notes,
                        title = stringResource(R.string.statistics_error),
                        description = null,
                        actionLabel = stringResource(R.string.statistics_retry),
                        onAction = {
                            viewModel.load(
                                type = statisticsType,
                                limit = maxStatisticsItems.number.toInt(),
                                locale = appLocale,
                                force = true,
                            )
                        }
                    )
                }
            } else if (!state.isLoading && !state.hasData) {
                item(key = "empty") {
                    StatisticsMessageCard(
                        iconId = R.drawable.musical_notes,
                        title = stringResource(R.string.statistics_empty_title),
                        description = stringResource(R.string.statistics_empty_description),
                    )
                }
            }

            if (state.hasData) {
                item(key = "summary") {
                    StatisticsSummaryCard(
                        title = periodTitle,
                        periodLabel = periodLabel,
                        totalsLabel = totalsLabel,
                        totalPlays = state.totals.totalPlays,
                        songs = state.totals.songs,
                        artists = state.totals.distinctArtists,
                        albums = state.totals.distinctAlbums,
                        deltaPercent = deltaPercent,
                        deltaLabel = stringResource(R.string.statistics_vs_previous),
                        showListeningTime = showStatsListeningTime,
                    )
                }

                if (showStatsListeningTime && state.activity.isNotEmpty()) {
                    item(key = "activity") {
                        StatisticsChartCard(
                            title = stringResource(R.string.statistics_activity),
                            subtitle = stringResource(R.string.statistics_daily_average) + ": " +
                                statisticsDurationLabel(
                                    statisticsAveragePerDay(
                                        totalPlayTime = state.totals.totalPlayTime,
                                        days = state.daysListened,
                                    )
                                ),
                            points = state.activity,
                            peakLabel = activityPeak?.let { peak ->
                                stringResource(R.string.statistics_peak) + ": " +
                                    statisticsDurationLabel(peak.playTime) + " · " + peak.fullLabel
                            },
                        )
                    }
                }

                if (showStatsListeningTime) {
                    item(key = "rhythm") {
                        StatisticsChartCard(
                            title = stringResource(R.string.statistics_by_hour),
                            subtitle = rhythmPeak?.let { peak ->
                                stringResource(R.string.statistics_favourite_hour) + ": " + peak.fullLabel
                            },
                            points = state.rhythm,
                            labelStep = 3,
                        )
                    }
                }

                if (!share.isEmpty) {
                    item(key = "share") {
                        StatisticsShareCard(
                            title = stringResource(R.string.statistics_share),
                            summary = stringResource(
                                R.string.statistics_share_top_summary,
                                share.topCount,
                                share.topPercent
                            ),
                            slices = share.slices,
                            centerValue = statisticsDurationLabel(state.totals.totalPlayTime),
                            centerLabel = stringResource(R.string.statistics_listening_time),
                        )
                    }
                }

                item(key = "category_header") {
                    StatisticsSectionHeader(
                        title = categoryTitle,
                        subtitle = stringResource(
                            R.string.statistics_items_count,
                            numberFormatter(categoryCount)
                        ),
                    )
                }

                if (statisticsCategory == StatisticsCategory.Songs) {
                    itemsIndexed(
                        items = state.songs,
                        key = { _, item -> "song_${item.song.id}" }
                    ) { index, item ->
                        val song = item.song
                        SwipeablePlaylistItem(
                            mediaItem = song.asMediaItem,
                            onPlayNext = {
                                binder?.hybridPlayer?.addNext(
                                    song.asMediaItem,
                                    queue = localSelectedQueue ?: defaultQueue()
                                )
                            }
                        ) {
                            StatisticsRankRow(
                                rank = index + 1,
                                title = cleanPrefix(song.title),
                                subtitle = song.artistsText,
                                primaryMetric = statisticsDurationLabel(item.playTime),
                                secondaryMetric = stringResource(
                                    R.string.statistics_plays_count,
                                    numberFormatter(item.plays)
                                ),
                                progress = if (maxSongPlayTime > 0L) {
                                    item.playTime.toFloat() / maxSongPlayTime.toFloat()
                                } else 0f,
                                onClick = {
                                    binder?.stopRadio()
                                    binder?.hybridPlayer?.forcePlayAtIndex(
                                        state.songs.map { it.song.asMediaItem },
                                        index
                                    )
                                },
                                onLongClick = {
                                    menuState.display {
                                        NonQueuedMediaItemMenu(
                                            navController = navController,
                                            onDismiss = { menuState.hide() },
                                            mediaItem = song.asMediaItem,
                                            onInfo = {
                                                navController.navigate(
                                                    "${NavRoutes.videoOrSongInfo.name}/${song.id}"
                                                )
                                            },
                                            disableScrollingText = disableScrollingText,
                                        )
                                    }
                                },
                                thumbnail = {
                                    AsyncImage(
                                        model = ImageRequest.Builder(LocalContext.current)
                                            .data(song.thumbnailUrl?.toThumbnail(songThumbnailSizePx))
                                            .setHeader("User-Agent", "Mozilla/5.0")
                                            .build(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(thumbnailShape())
                                    )
                                },
                            )
                        }
                    }
                }

                if (statisticsCategory == StatisticsCategory.Artists) {
                    itemsIndexed(
                        items = state.artists,
                        key = { _, item -> "artist_${item.artist.id}" }
                    ) { index, item ->
                        val artist = item.artist
                        if (artist.thumbnailUrl == "null") {
                            LaunchedEffect(artist.id) { updateOnlineArtist(artist.id) }
                        }
                        StatisticsRankRow(
                            rank = index + 1,
                            title = artist.name ?: "",
                            subtitle = null,
                            primaryMetric = statisticsDurationLabel(item.playTime),
                            secondaryMetric = stringResource(
                                R.string.statistics_plays_count,
                                numberFormatter(item.plays)
                            ),
                            progress = if (maxArtistPlayTime > 0L) {
                                item.playTime.toFloat() / maxArtistPlayTime.toFloat()
                            } else 0f,
                            onClick = {
                                if (artist.id.isNotEmpty()) {
                                    navController.navigate("${NavRoutes.artist.name}/${artist.id}")
                                }
                            },
                            thumbnail = {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(artist.thumbnailUrl?.toThumbnail(thumbnailSizePx))
                                        .setHeader("User-Agent", "Mozilla/5.0")
                                        .build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                            },
                        )
                    }
                }

                if (statisticsCategory == StatisticsCategory.Albums) {
                    itemsIndexed(
                        items = state.albums,
                        key = { _, item -> "album_${item.album.id}" }
                    ) { index, item ->
                        val album = item.album
                        if (album.thumbnailUrl == "null") {
                            LaunchedEffect(album.id) { updateOnlineAlbum(album.id) }
                        }
                        StatisticsRankRow(
                            rank = index + 1,
                            title = album.title ?: "",
                            subtitle = album.authorsText,
                            primaryMetric = statisticsDurationLabel(item.playTime),
                            secondaryMetric = stringResource(
                                R.string.statistics_plays_count,
                                numberFormatter(item.plays)
                            ),
                            progress = if (maxAlbumPlayTime > 0L) {
                                item.playTime.toFloat() / maxAlbumPlayTime.toFloat()
                            } else 0f,
                            onClick = {
                                if (album.id.isNotEmpty()) {
                                    navController.navigate("${NavRoutes.album.name}/${album.id}")
                                }
                            },
                            thumbnail = {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(album.thumbnailUrl?.toThumbnail(thumbnailSizePx))
                                        .setHeader("User-Agent", "Mozilla/5.0")
                                        .build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(thumbnailShape())
                                )
                            },
                        )
                    }
                }

                if (statisticsCategory == StatisticsCategory.Playlists) {
                    itemsIndexed(
                        items = state.playlists,
                        key = { _, item -> "playlist_${item.playlist.id}" }
                    ) { index, item ->
                        val playlist = item.playlist
                        StatisticsRankRow(
                            rank = index + 1,
                            title = playlist.name,
                            subtitle = stringResource(
                                R.string.statistics_items_count,
                                numberFormatter(item.songCount)
                            ),
                            primaryMetric = statisticsDurationLabel(item.playTime),
                            secondaryMetric = stringResource(
                                R.string.statistics_plays_count,
                                numberFormatter(item.plays)
                            ),
                            progress = if (maxPlaylistPlayTime > 0L) {
                                item.playTime.toFloat() / maxPlaylistPlayTime.toFloat()
                            } else 0f,
                            onClick = {
                                val playlistId = playlist.id.toString()
                                val browseId = cleanPrefix(playlist.browseId ?: "")
                                val route = if (browseId.isNotEmpty()) {
                                    "${NavRoutes.playlist.name}/$browseId"
                                } else {
                                    "${NavRoutes.localPlaylist.name}/$playlistId"
                                }
                                navController.navigate(route)
                            },
                            thumbnail = {
                                PlaylistRankThumbnail(
                                    playlistId = playlist.id,
                                    sizeDp = thumbnailSizeDp,
                                    sizePx = thumbnailSizePx,
                                )
                            },
                        )
                    }
                }
            }

            // Il mini player è flottante sopra la bottom bar: senza questo spazio
            // finale le ultime righe della classifica non possono essere portate
            // abbastanza in alto per essere lette (convenzione usata da tutte le
            // liste dell'app).
            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(Dimensions.bottomSpacer))
            }
        }
    }
}

@Composable
private fun statisticsPeriodLabel(
    state: StatisticsUiState,
    type: StatisticsType,
    locale: Locale,
): String {
    if (type == StatisticsType.All) {
        val first = state.activity.firstOrNull()?.fullLabel
        val last = state.activity.lastOrNull()?.fullLabel
        return if (first != null && last != null) "$first – $last" else ""
    }

    val period = state.period ?: return ""
    val zone = remember { ZoneId.systemDefault() }
    val start = remember(period) {
        Instant.ofEpochMilli(period.current.from).atZone(zone).toLocalDate()
    }
    val end = remember(period) {
        Instant.ofEpochMilli(period.current.to).atZone(zone).toLocalDate()
    }

    val startLabel = "${statisticsDayMonthLabel(start, locale)} ${start.year}"
    val endLabel = "${statisticsDayMonthLabel(end, locale)} ${end.year}"

    return if (start == end) startLabel else "$startLabel – $endLabel"
}

/** Numero massimo di voci con nome nella ciambella della quota di ascolto. */
private const val SHARE_MAX_SLICES = 5

/**
 * Copertina composita (fino a 4 miniature) usata nella classifica delle playlist.
 */
@Composable
private fun PlaylistRankThumbnail(playlistId: Long, sizeDp: Dp, sizePx: Int) {
    val thumbnails by remember(playlistId) {
        Database.playlistThumbnailUrls(playlistId)
            .distinctUntilChanged()
            .map { list -> list.map { it.toThumbnail(sizePx / 2) } }
    }.collectAsState(initial = emptyList(), context = Dispatchers.IO)

    val shape = thumbnailShape()
    val urls = thumbnails.take(4)

    when {
        urls.isEmpty() -> Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(colorPalette().background2)
        )

        urls.size == 1 -> AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(urls.first())
                .setHeader("User-Agent", "Mozilla/5.0")
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
        )

        else -> Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
        ) {
            listOf(
                Alignment.TopStart, Alignment.TopEnd,
                Alignment.BottomStart, Alignment.BottomEnd
            ).forEachIndexed { idx, align ->
                urls.getOrNull(idx)?.let { url ->
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(url)
                            .setHeader("User-Agent", "Mozilla/5.0")
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .align(align)
                            .size(sizeDp / 2)
                    )
                }
            }
        }
    }
}
