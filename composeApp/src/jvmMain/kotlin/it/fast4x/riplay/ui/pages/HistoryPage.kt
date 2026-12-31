package it.fast4x.riplay.ui.pages

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.EventWithSong
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.extensions.history.data.HistoryTotals
import it.fast4x.riplay.i18n.ds
import it.fast4x.riplay.items.SongItem
import it.fast4x.riplay.items.SongTypeBadge
import it.fast4x.riplay.ui.components.EmptyState
import it.fast4x.riplay.ui.components.RiPlayAccent
import it.fast4x.riplay.ui.components.desktopListItemHover
import it.fast4x.riplay.ui.components.rememberSongContextActions
import it.fast4x.riplay.ui.theme.RiPlayText
import it.fast4x.riplay.utils.LoadImage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Un brano della cronologia con quante volte e' stato ascoltato in quella giornata. */
data class HistoryEntry(val played: EventWithSong, val plays: Int)

/** Una giornata della cronologia: voci uniche per brano (ascolto piu' recente). */
data class HistoryDay(val date: LocalDate, val entries: List<HistoryEntry>) {
    val songCount: Int get() = entries.size
    val playCount: Int get() = entries.sumOf { it.plays }
}

/**
 * Raggruppa gli eventi per giorno locale, dal piu' recente al piu' vecchio;
 * dentro la giornata ogni brano compare UNA volta con il conteggio ascolti.
 * Stessa semantica di HistoryGrouping di Android.
 */
fun groupHistoryByDay(events: List<EventWithSong>, zone: ZoneId): List<HistoryDay> {
    if (events.isEmpty()) return emptyList()
    val byDay = LinkedHashMap<LocalDate, MutableList<EventWithSong>>()
    events.forEach { event ->
        val date = Instant.ofEpochMilli(event.event.timestamp).atZone(zone).toLocalDate()
        byDay.getOrPut(date) { mutableListOf() }.add(event)
    }
    return byDay.entries
        .sortedByDescending { it.key }
        .map { (date, dayEvents) ->
            val ordered = dayEvents.sortedByDescending { it.event.timestamp }
            val playsBySong = HashMap<String, Int>()
            ordered.forEach { playsBySong[it.song.id] = (playsBySong[it.song.id] ?: 0) + 1 }
            val entries = ordered
                .distinctBy { it.song.id }
                .map { HistoryEntry(played = it, plays = playsBySong[it.song.id] ?: 1) }
            HistoryDay(date = date, entries = entries)
        }
}

private const val HISTORY_INITIAL_DAYS = 30
private const val HISTORY_STEP_DAYS = 30
private const val HISTORY_MAX_EVENTS = 5000

/**
 * CRONOLOGIA DI ASCOLTO (parita' desktop di HistoryScreen Android): eventi
 * della tabella Event raggruppati per giorno (finestra scorrevole di 30
 * giorni, estendibile), riepilogo complessivo e riproduzione al click.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HistoryPage(
    onSongClick: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = remember { LocalDate.now(zone) }
    val locale = rememberAppLocale()
    var windowDays by remember { mutableStateOf(HISTORY_INITIAL_DAYS) }

    val totals by remember { Database.historyTotals() }
        .collectAsState(initial = HistoryTotals())

    val windowStart = remember(today, windowDays) {
        today.minusDays((windowDays - 1).coerceAtLeast(0).toLong())
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
    }
    val events by produceState(initialValue = emptyList<EventWithSong>(), windowStart) {
        Database.historyEventsSince(windowStart, HISTORY_MAX_EVENTS).collect { value = it }
    }
    val days = remember(events, zone) { groupHistoryByDay(events, zone) }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item(key = "title") {
            Text(
                text = ds("nav.history"),
                style = typography.titleLarge,
                color = RiPlayText,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        item(key = "totals") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                HistoryMetric(
                    title = ds("stats.metric.plays"),
                    value = totals.plays.toString(),
                    modifier = Modifier.weight(1f)
                )
                HistoryMetric(
                    title = ds("stats.metric.songs"),
                    value = totals.songs.toString(),
                    modifier = Modifier.weight(1f)
                )
                HistoryMetric(
                    title = ds("history.metric.days"),
                    value = totals.days.toString(),
                    modifier = Modifier.weight(1f)
                )
                HistoryMetric(
                    title = ds("stats.metric.time"),
                    value = formatListeningDuration(totals.playTime),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (events.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Filled.History,
                    title = ds("history.empty.title"),
                    subtitle = ds("history.empty.desc")
                )
            }
        } else {
            days.forEach { day ->
                item(key = "day-${day.date}") {
                    HistoryDayHeader(day = day, today = today, locale = locale)
                }
                items(day.entries, key = { "entry-${day.date}-${it.played.song.id}" }) { entry ->
                    val song = entry.played.song
                    val actions = rememberSongContextActions(
                        title = song.title,
                        videoId = song.id,
                        onPlay = { onSongClick(song) },
                        onAddToQueue = { onAddToQueue(song) },
                        songForPlaylist = song
                    )
                    SongItem(
                        title = song.title,
                        authors = song.artistsText,
                        duration = if (entry.plays > 1) "${song.durationText} · ×${entry.plays}" else song.durationText,
                        thumbnailSizeDp = 50.dp,
                        modifier = Modifier
                            .animateItem()
                            .padding(horizontal = 8.dp)
                            .padding(vertical = 3.dp)
                            .combinedClickable(
                                onLongClick = {},
                                onClick = { onSongClick(song) }
                            ),
                        thumbnailContent = {
                            song.thumbnailUrl?.let { url -> LoadImage(url) }
                        },
                        onAddToQueue = { onAddToQueue(song) },
                        songId = song.id,
                        contextActions = actions,
                        metadataBadge = { SongTypeBadge(song) }
                    )
                }
            }
            item(key = "more") {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                ) {
                    Text(
                        text = ds("history.load_more"),
                        color = RiPlayAccent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .background(
                                RiPlayAccent.copy(alpha = 0.13f),
                                RoundedCornerShape(16.dp)
                            )
                            .desktopListItemHover(
                                shape = RoundedCornerShape(16.dp),
                                hoverColor = RiPlayAccent.copy(alpha = 0.20f),
                                hoverScale = 1.04f
                            )
                            .combinedClickable(
                                onLongClick = {},
                                onClick = { windowDays += HISTORY_STEP_DAYS }
                            )
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                }
            }
        }
        item(key = "bottom") { Spacer(Modifier.height(40.dp)) }
    }
}

@Composable
private fun HistoryMetric(title: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(RiPlayText.copy(alpha = 0.06f))
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Text(text = title, color = RiPlayText.copy(alpha = 0.55f), fontSize = 10.sp)
        Text(text = value, color = RiPlayAccent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun HistoryDayHeader(day: HistoryDay, today: LocalDate, locale: Locale) {
    val label = when (day.date) {
        today -> ds("history.today")
        today.minusDays(1) -> ds("history.yesterday")
        else -> runCatching {
            val fmt = if (day.date.year == today.year)
                DateTimeFormatter.ofPattern("EEE d MMM", locale)
            else
                DateTimeFormatter.ofPattern("EEE d MMM yyyy", locale)
            day.date.format(fmt)
        }.getOrDefault(day.date.toString())
    }
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 4.dp, start = 4.dp, end = 4.dp)
    ) {
        Text(
            text = label,
            color = RiPlayText,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = ds("history.day_summary", "songs" to day.songCount, "plays" to day.playCount),
            color = RiPlayText.copy(alpha = 0.45f),
            fontSize = 11.sp
        )
    }
}
