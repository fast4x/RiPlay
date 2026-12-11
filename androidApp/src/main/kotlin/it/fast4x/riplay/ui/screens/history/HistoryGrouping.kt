package it.fast4x.riplay.ui.screens.history

import it.fast4x.riplay.data.models.EventWithSong
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Un brano della cronologia con quante volte è stato ascoltato in quella giornata. */
data class HistoryEntry(val played: EventWithSong, val plays: Int)

/** Una giornata della cronologia: le voci sono già uniche per brano. */
data class HistoryDay(val date: LocalDate, val entries: List<HistoryEntry>) {
    val songCount: Int get() = entries.size
    val playCount: Int get() = entries.sumOf { it.plays }
}

/**
 * Raggruppa gli eventi per giorno locale, dal più recente al più vecchio.
 *
 * Dentro la giornata ogni brano compare una sola volta (l'ascolto più recente)
 * con il numero di ascolti fatti quel giorno: la giornata quindi è una timeline
 * pulita, senza la stessa canzone ripetuta per ogni riproduzione.
 */
fun groupHistoryByDay(
    events: List<EventWithSong>,
    zone: ZoneId = ZoneId.systemDefault(),
): List<HistoryDay> {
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

/** Inizio della finestra caricata: mezzanotte locale di [today] meno [days] giorni. */
internal fun historyWindowStart(today: LocalDate, days: Int, zone: ZoneId): Long =
    today.minusDays((days - 1).coerceAtLeast(0).toLong())
        .atStartOfDay(zone)
        .toInstant()
        .toEpochMilli()

/**
 * Formatter riusati per lingua: crearne uno per ogni etichetta sarebbe costoso e
 * le etichette devono seguire la lingua scelta nell'app (LocalLocale).
 */
private val historyFormatters = ConcurrentHashMap<Pair<Locale, String>, DateTimeFormatter>()

private fun historyFormatter(locale: Locale, pattern: String): DateTimeFormatter =
    historyFormatters[locale to pattern]
        ?: DateTimeFormatter.ofPattern(pattern, locale).also { historyFormatters[locale to pattern] = it }

/** Etichetta della giornata: "sab 9 mag", con l'anno se non è quello corrente. */
internal fun historyDayLabel(date: LocalDate, today: LocalDate, locale: Locale): String =
    if (date.year == today.year) {
        date.format(historyFormatter(locale, "EEE d MMM"))
    } else {
        date.format(historyFormatter(locale, "EEE d MMM yyyy"))
    }

/** Intervallo della cronologia: "12 mar 2025 – 11 dic 2026". */
internal fun historyRangeLabel(
    firstMillis: Long,
    lastMillis: Long,
    zone: ZoneId,
    locale: Locale,
): String {
    val formatter = historyFormatter(locale, "d MMM yyyy")
    val first = Instant.ofEpochMilli(firstMillis).atZone(zone).toLocalDate()
    val last = Instant.ofEpochMilli(lastMillis).atZone(zone).toLocalDate()
    return if (first == last) {
        formatter.format(first)
    } else {
        "${formatter.format(first)} – ${formatter.format(last)}"
    }
}
