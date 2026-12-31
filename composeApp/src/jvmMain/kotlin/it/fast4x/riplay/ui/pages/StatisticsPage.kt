package it.fast4x.riplay.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.extensions.statistics.data.AlbumListened
import it.fast4x.riplay.extensions.statistics.data.ArtistListened
import it.fast4x.riplay.extensions.statistics.data.PlaylistListened
import it.fast4x.riplay.extensions.statistics.data.SongListened
import it.fast4x.riplay.extensions.statistics.data.StatisticsDailyBucket
import it.fast4x.riplay.extensions.statistics.data.StatisticsHourlyBucket
import it.fast4x.riplay.extensions.statistics.data.StatisticsTotals
import it.fast4x.riplay.i18n.DesktopI18n
import it.fast4x.riplay.i18n.ds
import it.fast4x.riplay.ui.components.EmptyState
import it.fast4x.riplay.ui.components.RiPlayAccent
import it.fast4x.riplay.ui.components.desktopListItemHover
import it.fast4x.riplay.ui.components.RiPlayContextMenu
import it.fast4x.riplay.ui.components.SkeletonList
import it.fast4x.riplay.ui.components.rememberSongContextActions
import it.fast4x.riplay.ui.theme.RiPlayText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * PERIODO delle statistiche desktop (stessi intervalli di StatisticsType
 * di Android: giorno di calendario locale, ultimi 7/30 giorni, 3/6/12 mesi,
 * tutto lo storico).
 */
enum class StatisticsPeriod(val key: String) {
    Today("today"),
    Week("week"),
    Month("month"),
    ThreeMonths("three_months"),
    SixMonths("six_months"),
    Year("year"),
    All("all")
}

/** Snapshot caricato per il periodo selezionato. */
data class StatisticsSnapshot(
    val totals: StatisticsTotals = StatisticsTotals(),
    val previousTotals: StatisticsTotals? = null,
    val daily: List<StatisticsDailyBucket> = emptyList(),
    val hourly: List<StatisticsHourlyBucket> = emptyList(),
    val songs: List<SongListened> = emptyList(),
    val artists: List<ArtistListened> = emptyList(),
    val albums: List<AlbumListened> = emptyList(),
    val playlists: List<PlaylistListened> = emptyList()
)

/** Un punto del grafico attivita' (barra + etichetta sotto). */
data class StatisticsBar(
    val label: String,
    val showLabel: Boolean,
    val playTime: Long,
    val plays: Int
)

/**
 * STATISTICHE DI ASCOLTO (parita' desktop di StatisticsPage Android):
 * riepilogo del periodo con confronto col periodo precedente, grafico
 * dell'attivita', classifica brani/artisti/album/playlist.
 * I dati arrivano dagli aggregati condivisi di Database (tabella Event).
 */
@Composable
fun StatisticsPage(
    onSongClick: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit
) {
    var period by remember { mutableStateOf(StatisticsPeriod.Week) }
    var loading by remember { mutableStateOf(true) }
    var snapshot by remember { mutableStateOf<StatisticsSnapshot?>(null) }

    LaunchedEffect(period) {
        loading = true
        snapshot = withContext(Dispatchers.IO) {
            runCatching {
                val zone = ZoneId.systemDefault()
                val today = LocalDate.now(zone)
                val now = Instant.now().toEpochMilli()
                val from = when (period) {
                    StatisticsPeriod.Today -> today.atStartOfDay(zone).toInstant().toEpochMilli()
                    StatisticsPeriod.Week -> today.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
                    StatisticsPeriod.Month -> today.minusDays(29).atStartOfDay(zone).toInstant().toEpochMilli()
                    StatisticsPeriod.ThreeMonths -> today.minusMonths(3).atStartOfDay(zone).toInstant().toEpochMilli()
                    StatisticsPeriod.SixMonths -> today.minusMonths(6).atStartOfDay(zone).toInstant().toEpochMilli()
                    StatisticsPeriod.Year -> today.minusYears(1).atStartOfDay(zone).toInstant().toEpochMilli()
                    StatisticsPeriod.All -> 0L
                }
                val previous = if (period == StatisticsPeriod.All) null else {
                    val length = (now - from).coerceAtLeast(0L)
                    Database.statisticsTotals(from - length, from)
                }
                StatisticsSnapshot(
                    totals = Database.statisticsTotals(from, now),
                    previousTotals = previous,
                    daily = Database.statisticsDailyListening(from, now),
                    hourly = Database.statisticsHourlyListening(from, now),
                    songs = Database.statisticsSongsMostListened(from, now, 10),
                    artists = Database.statisticsArtistsMostListened(from, now, 10),
                    albums = Database.statisticsAlbumsMostListened(from, now, 10),
                    playlists = Database.statisticsPlaylistsMostListened(from, now, 10)
                )
            }.getOrNull()
        }
        loading = false
    }

    val locale = rememberAppLocale()
    val zone = remember { ZoneId.systemDefault() }
    val today = remember(period) { LocalDate.now(zone) }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item(key = "title") {
            Text(
                text = ds("stats.title"),
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                color = RiPlayText,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        item(key = "periods") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 12.dp)
            ) {
                StatisticsPeriod.entries.forEach { p ->
                    val active = p == period
                    Text(
                        text = ds("stats.period.${p.key}"),
                        color = if (active) Color.Black else RiPlayText.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) RiPlayAccent else RiPlayText.copy(alpha = 0.08f))
                            .clickable { period = p }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        val data = snapshot
        if (loading && data == null) {
            item(key = "skeleton") { SkeletonList(rows = 6) }
        } else if (data == null || (data.totals.totalPlays == 0 && data.totals.totalPlayTime == 0L)) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Filled.GraphicEq,
                    title = ds("stats.empty.title"),
                    subtitle = ds("stats.empty.desc")
                )
            }
        } else {
            item(key = "summary") {
                StatisticsSummary(snapshot = data)
            }
            item(key = "chart") {
                StatisticsActivityCard(
                    snapshot = data,
                    period = period,
                    today = today,
                    zone = zone,
                    locale = locale
                )
            }
            if (data.songs.isNotEmpty()) {
                item(key = "songs-title") { StatisticsSectionTitle(ds("stats.top.songs")) }
                items(data.songs, key = { "song-${it.song.id}" }) { listened ->
                    val song = listened.song
                    val actions = rememberSongContextActions(
                        title = song.title,
                        videoId = song.id,
                        onPlay = { onSongClick(song) },
                        onAddToQueue = { onAddToQueue(song) },
                        songForPlaylist = song
                    )
                    RiPlayContextMenu(
                        actions = actions,
                        modifier = Modifier.animateItem()
                    ) {
                        StatLeaderRow(
                            rank = data.songs.indexOf(listened) + 1,
                            imageUrl = song.thumbnailUrl,
                            title = song.title,
                            subtitle = song.artistsText,
                            trailing = "${formatListeningDuration(listened.playTime)} · ${ds("stats.plays", "n" to listened.plays)}",
                            onClick = { onSongClick(song) }
                        )
                    }
                }
            }
            if (data.artists.isNotEmpty()) {
                item(key = "artists-title") { StatisticsSectionTitle(ds("stats.top.artists")) }
                items(data.artists, key = { "artist-${it.artist.id}" }) { listened ->
                    StatLeaderRow(
                        modifier = Modifier.animateItem(),
                        rank = data.artists.indexOf(listened) + 1,
                        imageUrl = listened.artist.thumbnailUrl,
                        title = listened.artist.name ?: "",
                        subtitle = null,
                        trailing = "${formatListeningDuration(listened.playTime)} · ${ds("stats.plays", "n" to listened.plays)}",
                        onClick = { onOpenArtist(listened.artist.id) }
                    )
                }
            }
            if (data.albums.isNotEmpty()) {
                item(key = "albums-title") { StatisticsSectionTitle(ds("stats.top.albums")) }
                items(data.albums, key = { "album-${it.album.id}" }) { listened ->
                    StatLeaderRow(
                        modifier = Modifier.animateItem(),
                        rank = data.albums.indexOf(listened) + 1,
                        imageUrl = listened.album.thumbnailUrl,
                        title = listened.album.title ?: "",
                        subtitle = listened.album.authorsText,
                        trailing = "${formatListeningDuration(listened.playTime)} · ${ds("stats.plays", "n" to listened.plays)}",
                        onClick = { onOpenAlbum(listened.album.id) }
                    )
                }
            }
            if (data.playlists.isNotEmpty()) {
                item(key = "playlists-title") { StatisticsSectionTitle(ds("stats.top.playlists")) }
                items(data.playlists, key = { "playlist-${it.playlist.id}" }) { listened ->
                    StatLeaderRow(
                        modifier = Modifier.animateItem(),
                        rank = data.playlists.indexOf(listened) + 1,
                        imageUrl = null,
                        title = listened.playlist.name ?: "",
                        subtitle = ds("playlist.song_count", "n" to listened.songCount),
                        trailing = "${formatListeningDuration(listened.playTime)} · ${ds("stats.plays", "n" to listened.plays)}",
                        onClick = { onOpenPlaylist(listened.playlist) }
                    )
                }
            }
        }
        item(key = "bottom") { Spacer(Modifier.height(40.dp)) }
    }
}

@Composable
private fun StatisticsSectionTitle(text: String) {
    Text(
        text = text,
        color = RiPlayText,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 16.dp, bottom = 6.dp)
    )
}

/**
 * Riepilogo del periodo: 4 metriche + confronto percentuale col periodo
 * precedente (quando esiste).
 */
@Composable
private fun StatisticsSummary(snapshot: StatisticsSnapshot) {
    val totals = snapshot.totals
    val delta = snapshot.previousTotals?.let { prev ->
        if (prev.totalPlayTime > 0L) {
            ((totals.totalPlayTime - prev.totalPlayTime) * 100.0 / prev.totalPlayTime).toInt()
        } else null
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatMetricCard(
                title = ds("stats.metric.time"),
                value = formatListeningDuration(totals.totalPlayTime),
                subtitle = delta?.let { d ->
                    ds(if (d >= 0) "stats.delta.up" else "stats.delta.down", "pct" to kotlin.math.abs(d))
                },
                modifier = Modifier.weight(1f)
            )
            StatMetricCard(
                title = ds("stats.metric.plays"),
                value = totals.totalPlays.toString(),
                subtitle = ds("stats.metric.songs_value", "n" to totals.songs),
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatMetricCard(
                title = ds("stats.metric.artists"),
                value = totals.distinctArtists.toString(),
                subtitle = null,
                modifier = Modifier.weight(1f)
            )
            StatMetricCard(
                title = ds("stats.metric.albums"),
                value = totals.distinctAlbums.toString(),
                subtitle = null,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StatMetricCard(
    title: String,
    value: String,
    subtitle: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(RiPlayText.copy(alpha = 0.06f))
            .border(1.dp, RiPlayText.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(text = title, color = RiPlayText.copy(alpha = 0.55f), fontSize = 11.sp)
        Spacer(Modifier.height(3.dp))
        Text(text = value, color = RiPlayAccent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        if (subtitle != null) {
            Text(text = subtitle, color = RiPlayText.copy(alpha = 0.5f), fontSize = 11.sp)
        }
    }
}

/** Card del grafico attivita' (barre per ora/giorno/settimana/mese/anno). */
@Composable
private fun StatisticsActivityCard(
    snapshot: StatisticsSnapshot,
    period: StatisticsPeriod,
    today: LocalDate,
    zone: ZoneId,
    locale: Locale
) {
    val bars = remember(period, snapshot) { buildStatisticsBars(period, snapshot, today, zone, locale) }
    val maxValue = bars.maxOfOrNull { it.playTime }?.coerceAtLeast(1L) ?: 1L
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(RiPlayText.copy(alpha = 0.06f))
            .border(1.dp, RiPlayText.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Text(
            text = ds("stats.activity.title"),
            color = RiPlayText,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(if (bars.size > 20) 1.dp else 3.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        ) {
            bars.forEach { bar ->
                val fraction = (bar.playTime.toFloat() / maxValue.toFloat()).coerceIn(0.02f, 1f)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(fraction)
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                        .background(if (bar.playTime >= maxValue) RiPlayAccent else RiPlayAccent.copy(alpha = 0.45f))
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (bars.size > 20) 1.dp else 3.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            bars.forEach { bar ->
                Text(
                    text = if (bar.showLabel) bar.label else "",
                    color = RiPlayText.copy(alpha = 0.45f),
                    fontSize = if (bars.size > 20) 8.sp else 10.sp,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Riga classifica (brano/artista/album/playlist): posizione, copertina,
 * titolo/sottotitolo e metrica a destra.
 */
@Composable
private fun StatLeaderRow(
    rank: Int,
    imageUrl: String?,
    title: String,
    subtitle: String?,
    trailing: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .desktopListItemHover(shape = RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Text(
            text = "$rank",
            color = if (rank <= 3) RiPlayAccent else RiPlayText.copy(alpha = 0.45f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(24.dp)
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(RiPlayText.copy(alpha = 0.08f))
        ) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = (title.firstOrNull() ?: ' ').uppercase(),
                    color = RiPlayText.copy(alpha = 0.5f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = RiPlayText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = RiPlayText.copy(alpha = 0.5f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = trailing,
            color = RiPlayText.copy(alpha = 0.55f),
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}

/** Locale dell'app (segue la lingua scelta nelle impostazioni desktop). */
@Composable
internal fun rememberAppLocale(): Locale {
    val lang = DesktopI18n.language
    return remember(lang) {
        runCatching {
            val code = lang.code
            if (code.isBlank() || code.equals("system", ignoreCase = true)) Locale.getDefault()
            else Locale.forLanguageTag(code.replace('_', '-'))
        }.getOrDefault(Locale.getDefault())
    }
}

/** Durata compatta e leggibile: 3h 12m, 45m, 12s. */
internal fun formatListeningDuration(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalMinutes = safe / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L -> "${hours}h ${minutes}m"
        minutes > 0L -> "${minutes}m"
        else -> "${safe / 1000L}s"
    }
}

/**
 * Costruisce le barre del grafico attivita' dal giornaliero/orario del
 * periodo, con la granularita' adatta (ora, giorno, settimana, mese, anno)
 * e le etichette localizzate.
 */
private fun buildStatisticsBars(
    period: StatisticsPeriod,
    snapshot: StatisticsSnapshot,
    today: LocalDate,
    zone: ZoneId,
    locale: Locale
): List<StatisticsBar> {
    val dailyMap = snapshot.daily.associateBy { it.day }
    val isoDay = DateTimeFormatter.ISO_LOCAL_DATE
    return when (period) {
        StatisticsPeriod.Today -> {
            val hourlyMap = snapshot.hourly.associateBy { it.hour }
            (0..23).map { h ->
                val b = hourlyMap[h]
                StatisticsBar(
                    label = "%02d".format(h),
                    showLabel = h % 4 == 0,
                    playTime = b?.playTime ?: 0L,
                    plays = b?.plays ?: 0
                )
            }
        }

        StatisticsPeriod.Week, StatisticsPeriod.Month -> {
            val days = if (period == StatisticsPeriod.Week) 7 else 30
            val start = today.minusDays((days - 1).toLong())
            val labelFmt = DateTimeFormatter.ofPattern(
                if (period == StatisticsPeriod.Week) "EEE" else "d", locale
            )
            (0 until days).map { i ->
                val date = start.plusDays(i.toLong())
                val b = dailyMap[date.format(isoDay)]
                StatisticsBar(
                    label = date.format(labelFmt),
                    showLabel = if (period == StatisticsPeriod.Week) true else i % 5 == 0,
                    playTime = b?.playTime ?: 0L,
                    plays = b?.plays ?: 0
                )
            }
        }

        StatisticsPeriod.ThreeMonths -> {
            val firstDay = today.minusMonths(3)
            var weekStart = firstDay.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val buckets = snapshot.daily.mapNotNull { b ->
                runCatching { LocalDate.parse(b.day, isoDay) to b }.getOrNull()
            }
            val labelFmt = DateTimeFormatter.ofPattern("d MMM", locale)
            val out = ArrayList<StatisticsBar>()
            var index = 0
            while (!weekStart.isAfter(today)) {
                val weekEnd = weekStart.plusDays(6)
                val inWeek = buckets.filter { (d, _) -> !d.isBefore(weekStart) && !d.isAfter(weekEnd) }
                out += StatisticsBar(
                    label = weekStart.format(labelFmt),
                    showLabel = index % 2 == 0,
                    playTime = inWeek.sumOf { it.second.playTime },
                    plays = inWeek.sumOf { it.second.plays }
                )
                weekStart = weekStart.plusWeeks(1)
                index++
            }
            out
        }

        StatisticsPeriod.SixMonths, StatisticsPeriod.Year -> {
            val months = if (period == StatisticsPeriod.SixMonths) 6 else 12
            val startMonth = YearMonth.from(today).minusMonths((months - 1).toLong())
            val endMonth = YearMonth.from(today)
            val buckets = snapshot.daily.mapNotNull { b ->
                runCatching { YearMonth.from(LocalDate.parse(b.day, isoDay)) to b }.getOrNull()
            }
            val labelFmt = DateTimeFormatter.ofPattern("MMM", locale)
            val out = ArrayList<StatisticsBar>()
            var m = startMonth
            while (!m.isAfter(endMonth)) {
                val inMonth = buckets.filter { it.first == m }
                out += StatisticsBar(
                    label = m.format(labelFmt),
                    showLabel = true,
                    playTime = inMonth.sumOf { it.second.playTime },
                    plays = inMonth.sumOf { it.second.plays }
                )
                m = m.plusMonths(1)
            }
            out
        }

        StatisticsPeriod.All -> {
            val buckets = snapshot.daily.mapNotNull { b ->
                runCatching { LocalDate.parse(b.day, isoDay) to b }.getOrNull()
            }
            val currentYear = today.year
            val minYear = buckets.minOfOrNull { it.first.year } ?: currentYear
            (minYear..currentYear).map { year ->
                val inYear = buckets.filter { it.first.year == year }
                StatisticsBar(
                    label = year.toString(),
                    showLabel = true,
                    playTime = inYear.sumOf { it.second.playTime },
                    plays = inYear.sumOf { it.second.plays }
                )
            }.ifEmpty { listOf(StatisticsBar(currentYear.toString(), true, 0L, 0)) }
        }
    }
}