package it.fast4x.riplay.ui.screens.history

import it.fast4x.riplay.ui.components.atelier.AtelierType

import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import it.fast4x.environment.EnvironmentExt
import it.fast4x.environment.requests.HistoryPage
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.EXPLICIT_PREFIX
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.enums.HistoryType
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.extensions.persist.persist
import it.fast4x.riplay.services.playback.PlayerService
import it.fast4x.riplay.ui.components.ButtonsRow
import it.fast4x.riplay.ui.components.GlobalSheetState
import it.fast4x.riplay.ui.components.InfoMessageCard
import it.fast4x.riplay.ui.components.LocalContentTopInset
import it.fast4x.riplay.ui.components.LocalGlobalSheetState
import it.fast4x.riplay.ui.components.SummaryMetric
import it.fast4x.riplay.ui.components.SummaryMetricsCard
import it.fast4x.riplay.ui.components.listeningDurationLabel
import it.fast4x.riplay.ui.components.themed.BoldSectionTitle
import it.fast4x.riplay.ui.components.themed.HeaderActionsBar
import it.fast4x.riplay.ui.components.themed.HeaderWithIcon
import it.fast4x.riplay.ui.components.themed.NonQueuedMediaItemMenuLibrary
import it.fast4x.riplay.ui.components.themed.NowPlayingSongIndicator
import it.fast4x.riplay.ui.components.themed.Search
import it.fast4x.riplay.ui.components.tab.toolbar.asHeaderAction
import it.fast4x.riplay.ui.items.SongItem
import it.fast4x.riplay.ui.screens.settings.isYtLoggedIn
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.px
import it.fast4x.riplay.utils.LazyListContainer
import it.fast4x.riplay.utils.asMediaItem
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.forcePlay
import it.fast4x.riplay.utils.numberFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.ExperimentalSerializationApi
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale

/** Giorni caricati all'apertura e a ogni "Mostra altri". */
private const val INITIAL_WINDOW_DAYS = 30
private const val WINDOW_STEP_DAYS = 30
private const val MAX_EVENTS_PER_WINDOW = 5000

@ExperimentalSerializationApi
@OptIn(ExperimentalFoundationApi::class, ExperimentalAnimationApi::class, UnstableApi::class)
@Composable
fun HistoryList(
    navController: NavController
) {
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val context = LocalContext.current
    val binder = LocalPlayerServiceBinder.current
    val menuState = LocalGlobalSheetState.current
    val palette = colorPalette()

    val thumbnailSizeDp = Dimensions.thumbnails.song
    val thumbnailSizePx = thumbnailSizeDp.px

    val parentalControlEnabled = appSettings.parentalControlEnabled
    val disableScrollingText = appearanceSettings.disableScrollingText
    val locale = LocalLocale.current.platformLocale
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }

    // Quando la top bar si nasconde scrollando, PageContainer porta a 0 il padding
    // del contenuto: l'header sticky recupera solo la parte di status bar che la
    // top bar non copre più, così il titolo del giorno resta leggibile.
    val statusBarInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val stickyHeaderTopPadding =
        (statusBarInset - LocalContentTopInset.current).coerceAtLeast(0.dp)

    val search = Search.init()
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var windowDays by rememberSaveable { mutableIntStateOf(INITIAL_WINDOW_DAYS) }

    val windowStart = remember(today, windowDays) {
        historyWindowStart(today, windowDays, zone)
    }

    // La finestra è per giorni di calendario: ogni giornata mostrata è completa e
    // i conteggi nelle intestazioni non sono mai parziali.
    val eventsFlow = remember(windowStart, parentalControlEnabled) {
        Database.historyEventsSince(windowStart, MAX_EVENTS_PER_WINDOW).map { events ->
            if (parentalControlEnabled) {
                events.filterNot { it.song.title.startsWith(EXPLICIT_PREFIX) }
            } else {
                events
            }
        }
    }
    val events by eventsFlow.collectAsState(initial = null, context = Dispatchers.IO)

    val totalsFlow = remember { Database.historyTotals() }
    val totals by totalsFlow.collectAsState(initial = null, context = Dispatchers.IO)

    val savedType = appSettings.historyType
    val historyType = if (savedType == HistoryType.OnlineHistory && !isYtLoggedIn()) {
        HistoryType.History
    } else {
        savedType
    }
    val isLocalHistory = historyType == HistoryType.History

    // Cronologia online (account collegato): è una fotografia, si carica una volta.
    var historyPage by persist<HistoryPage>("home/historyPage")
    LaunchedEffect(historyType) {
        if (historyType == HistoryType.OnlineHistory && isYtLoggedIn()) {
            historyPage = EnvironmentExt.getHistory(setLogin = true).getOrNull()
        }
    }

    val query = search.input
    val filteredEvents = remember(events, query) {
        events?.filter { matchesSearch(it.song.title, it.song.artistsText, query) }
    }
    val historyDays = remember(filteredEvents, zone) {
        filteredEvents?.let { groupHistoryByDay(it, zone) }
    }
    val onlineSections = remember(historyPage, query) {
        historyPage?.sections
            ?.map { section ->
                section.title to section.songs
                    .filter {
                        matchesSearch(
                            it.title,
                            it.authors?.joinToString { artist -> artist.name.toString() },
                            query,
                        )
                    }
                    .map { it.asMediaItem }
            }
            ?.filter { (_, songs) -> songs.isNotEmpty() }
            .orEmpty()
    }

    val totalsValue = totals
    val summaryRange = remember(totalsValue?.firstTimestamp, totalsValue?.lastTimestamp, zone, locale) {
        val first = totalsValue?.firstTimestamp
        val last = totalsValue?.lastTimestamp
        if (first != null && last != null) historyRangeLabel(first, last, zone, locale) else ""
    }
    val summaryAverage = (totalsValue?.playTime ?: 0L) /
        (totalsValue?.days ?: 0).coerceAtLeast(1)

    // Ora locale dell'ascolto, rispettando la preferenza 12/24 ore del sistema.
    val timeFormatter = remember(context, locale) {
        val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
        SimpleDateFormat(if (is24Hour) "HH:mm" else "h:mm a", locale)
    }

    val buttonsList = buildList {
        add(HistoryType.History to stringResource(R.string.history))
        if (isYtLoggedIn()) add(HistoryType.OnlineHistory to stringResource(R.string.online_history))
    }

    Column(
        modifier = Modifier
            .background(color = palette.background0)
            .fillMaxHeight()
            .fillMaxWidth(
                if (NavigationBarPosition.Right.isCurrent()) Dimensions.contentWidthRightBar else 1f
            )
    ) {
        LazyListContainer(listState) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .background(color = palette.background0)
                    .fillMaxSize()
            ) {
                item(key = "header") {
                    HeaderWithIcon(
                        title = stringResource(R.string.history),
                        iconId = R.drawable.history,
                        enabled = false,
                        showIcon = false,
                        modifier = Modifier,
                        onClick = {},
                        navController = navController
                    )
                }

                item(key = "tabList") {
                    ButtonsRow(
                        buttons = buttonsList,
                        currentValue = historyType,
                        onValueUpdate = {
                            coroutineScope.launch {
                                appSettingsManager.updateSettings(
                                    appSettingsManager.activeSettings.value.copy(historyType = it)
                                )
                            }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                item(key = "search") {
                    Column {
                        HeaderActionsBar(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            secondary = listOf(search.asHeaderAction())
                        )
                        search.SearchBar(this)
                    }
                }

                if (isLocalHistory && events == null) {
                    item(key = "loading") {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = palette.accent,
                            trackColor = palette.background3,
                        )
                    }
                }

                if (isLocalHistory && totalsValue != null && totalsValue.plays > 0) {
                    item(key = "summary") {
                        SummaryMetricsCard(
                            title = stringResource(R.string.history_summary_title),
                            subtitle = summaryRange.ifEmpty { null },
                            headline = listeningDurationLabel(totalsValue.playTime),
                            metrics = listOf(
                                SummaryMetric(
                                    numberFormatter(totalsValue.plays),
                                    stringResource(R.string.statistics_plays),
                                ),
                                SummaryMetric(
                                    numberFormatter(totalsValue.songs),
                                    stringResource(R.string.songs),
                                ),
                                SummaryMetric(
                                    numberFormatter(totalsValue.days),
                                    stringResource(R.string.statistics_days_with_music),
                                ),
                                SummaryMetric(
                                    listeningDurationLabel(summaryAverage),
                                    stringResource(R.string.statistics_daily_average),
                                ),
                            ),
                        )
                    }
                }

                if (isLocalHistory) {
                    val days = historyDays
                    when {
                        days == null -> Unit

                        days.isEmpty() -> item(key = "empty") {
                            if (query.isBlank()) {
                                InfoMessageCard(
                                    iconId = R.drawable.history,
                                    title = stringResource(R.string.history_empty_title),
                                    description = stringResource(R.string.history_empty_description),
                                )
                            } else {
                                InfoMessageCard(
                                    iconId = R.drawable.search,
                                    title = stringResource(R.string.no_results_found),
                                    description = null,
                                )
                            }
                        }

                        else -> {
                            days.forEach { day ->
                                stickyHeader(key = "day_${day.date}") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(palette.background0)
                                    ) {
                                        BoldSectionTitle(
                                            title = historyDayHeader(day.date, today, locale),
                                            modifier = Modifier.padding(top = stickyHeaderTopPadding),
                                            trailingContent = {
                                                Text(
                                                    text = stringResource(
                                                        R.string.history_songs_count,
                                                        numberFormatter(day.songCount)
                                                    ),
                                                    style = AtelierType.label.copy(color = colorPalette().text),
                                                    color = palette.textSecondary,
                                                    maxLines = 1,
                                                )
                                            },
                                        )
                                    }
                                }

                                items(
                                    items = day.entries,
                                    key = { entry -> "event_${entry.played.event.id}" }
                                ) { entry ->
                                    HistoryItemRow(
                                        mediaItem = entry.played.song.asMediaItem,
                                        thumbnailSizeDp = thumbnailSizeDp,
                                        thumbnailSizePx = thumbnailSizePx,
                                        binder = binder,
                                        plays = entry.plays,
                                        timeLabel = timeFormatter.format(Date(entry.played.event.timestamp)),
                                        navController = navController,
                                        menuState = menuState,
                                        disableScrollingText = disableScrollingText,
                                        modifier = Modifier.animateItem(),
                                    )
                                }
                            }

                            val hasOlderEvents = totalsValue?.firstTimestamp
                                ?.let { it < windowStart } == true
                            if (hasOlderEvents) {
                                item(key = "load_more") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        TextButton(onClick = { windowDays += WINDOW_STEP_DAYS }) {
                                            Text(
                                                text = stringResource(R.string.history_load_more),
                                                style = AtelierType.cardTitle.copy(color = colorPalette().text),
                                                color = palette.accent,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (!isLocalHistory) {
                    if (onlineSections.isEmpty()) {
                        item(key = "empty_online") {
                            InfoMessageCard(
                                iconId = R.drawable.history,
                                title = stringResource(R.string.history_empty_title),
                                description = stringResource(R.string.history_empty_description),
                            )
                        }
                    }

                    onlineSections.forEach { (title, songs) ->
                        stickyHeader(key = "online_$title") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(palette.background0)
                            ) {
                                BoldSectionTitle(
                                    title = title,
                                    modifier = Modifier.padding(top = stickyHeaderTopPadding),
                                    trailingContent = {
                                        Text(
                                            text = stringResource(
                                                R.string.history_songs_count,
                                                numberFormatter(songs.size)
                                            ),
                                            style = AtelierType.label.copy(color = colorPalette().text),
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                        )
                                    },
                                )
                            }
                        }

                        items(items = songs, key = { it.mediaId }) { song ->
                            HistoryItemRow(
                                mediaItem = song,
                                thumbnailSizeDp = thumbnailSizeDp,
                                thumbnailSizePx = thumbnailSizePx,
                                binder = binder,
                                plays = 1,
                                timeLabel = null,
                                navController = navController,
                                menuState = menuState,
                                disableScrollingText = disableScrollingText,
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }

                // Mini player flottante: senza questo spazio le ultime righe non si
                // possono portare sopra il player (convenzione di tutte le liste).
                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(Dimensions.bottomSpacer))
                }
            }
        }
    }
}

@Composable
private fun historyDayHeader(date: LocalDate, today: LocalDate, locale: Locale): String {
    return when (ChronoUnit.DAYS.between(date, today)) {
        0L -> stringResource(R.string.today)
        1L -> stringResource(R.string.yesterday)
        else -> remember(date, today, locale) { historyDayLabel(date, today, locale) }
    }
}

@ExperimentalSerializationApi
@OptIn(ExperimentalFoundationApi::class, ExperimentalAnimationApi::class, ExperimentalTextApi::class)
@UnstableApi
@Composable
fun HistoryItemRow(
    mediaItem: MediaItem,
    thumbnailSizeDp: Dp,
    thumbnailSizePx: Int,
    binder: PlayerService.Binder?,
    plays: Int,
    timeLabel: String?,
    navController: NavController,
    menuState: GlobalSheetState,
    disableScrollingText: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = colorPalette()

    SongItem(
        song = mediaItem,
        thumbnailSizeDp = thumbnailSizeDp,
        thumbnailSizePx = thumbnailSizePx,
        onThumbnailContent = {
            NowPlayingSongIndicator(mediaItem.mediaId, binder?.hybridPlayer)
        },
        trailingContent = timeLabel?.let { label ->
            {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = label,
                        style = AtelierType.caption.copy(color = colorPalette().text),
                        color = palette.textSecondary,
                        maxLines = 1,
                    )
                    if (plays > 1) {
                        Text(
                            text = "×$plays",
                            style = AtelierType.label.copy(color = colorPalette().text),
                            color = palette.accent,
                            maxLines = 1,
                        )
                    }
                }
            }
        },
        modifier = Modifier
            .combinedClickable(
                onLongClick = {
                    menuState.display {
                        NonQueuedMediaItemMenuLibrary(
                            navController = navController,
                            mediaItem = mediaItem,
                            onDismiss = { menuState.hide() },
                            onInfo = {
                                navController.navigate(
                                    "${NavRoutes.videoOrSongInfo.name}/${mediaItem.mediaId}"
                                )
                            },
                            disableScrollingText = disableScrollingText,
                        )
                    }
                },
                onClick = {
                    binder?.hybridPlayer?.forcePlay(mediaItem)
                }
            )
            .background(color = palette.background0)
            .animateContentSize()
            .then(modifier)
    )
}

private fun matchesSearch(title: String?, artists: String?, query: String): Boolean {
    if (query.isEmpty()) return true
    val q = query.lowercase()
    return title?.contains(q, ignoreCase = true) == true ||
        artists?.contains(q, ignoreCase = true) == true
}
