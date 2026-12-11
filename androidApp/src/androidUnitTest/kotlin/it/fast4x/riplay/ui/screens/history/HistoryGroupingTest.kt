package it.fast4x.riplay.ui.screens.history

import it.fast4x.riplay.data.models.Event
import it.fast4x.riplay.data.models.EventWithSong
import it.fast4x.riplay.data.models.Song
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HistoryGroupingTest {

    private val zone: ZoneId = ZoneId.of("Europe/Rome")
    private val locale: Locale = Locale.ITALY

    private fun event(id: Long, songId: String, at: String, playTime: Long = 60_000L): EventWithSong {
        val millis = ZonedDateTime.parse(at).toInstant().toEpochMilli()
        return EventWithSong(
            timestampDay = millis / 86_400_000L,
            event = Event(id = id, songId = songId, timestamp = millis, playTime = playTime),
            song = Song(id = songId, title = "Song $songId", durationText = null, thumbnailUrl = null),
        )
    }

    @Test
    fun groupsByLocalDayMostRecentFirst() {
        val events = listOf(
            event(3, "a", "2026-05-12T09:00:00+02:00[Europe/Rome]"),
            event(2, "b", "2026-05-11T22:30:00+02:00[Europe/Rome]"),
            event(1, "c", "2026-05-11T08:15:00+02:00[Europe/Rome]"),
        )

        val days = groupHistoryByDay(events, zone)

        assertEquals(2, days.size)
        assertEquals(LocalDate.of(2026, 5, 12), days[0].date)
        assertEquals(LocalDate.of(2026, 5, 11), days[1].date)
        assertEquals(listOf("b", "c"), days[1].entries.map { it.played.song.id })
    }

    @Test
    fun sameSongIsListedOncePerDayWithItsPlayCount() {
        val events = listOf(
            event(3, "a", "2026-05-12T18:00:00+02:00[Europe/Rome]"),
            event(2, "a", "2026-05-12T09:00:00+02:00[Europe/Rome]"),
            event(1, "a", "2026-05-11T09:00:00+02:00[Europe/Rome]"),
        )

        val days = groupHistoryByDay(events, zone)

        assertEquals(1, days[0].entries.size)
        assertEquals(2, days[0].entries.single().plays)
        assertEquals(1, days[0].songCount)
        assertEquals(2, days[0].playCount)
        // Viene mostrato l'ascolto più recente della giornata.
        assertEquals(3L, days[0].entries.single().played.event.id)
        // Lo stesso brano ricompare nel giorno precedente con il suo conteggio.
        assertEquals(1, days[1].entries.single().plays)
    }

    @Test
    fun dayLabelsAreLocalizedAndAddTheYearOnlyWhenNeeded() {
        val today = LocalDate.of(2026, 5, 12)

        assertEquals("mer 6 mag", historyDayLabel(LocalDate.of(2026, 5, 6), today, locale))
        assertEquals("ven 9 mag 2025", historyDayLabel(LocalDate.of(2025, 5, 9), today, locale))
        // Stessi dati con un'altra lingua: cambiano solo le etichette.
        assertEquals("Wed 6 May", historyDayLabel(LocalDate.of(2026, 5, 6), today, Locale.ENGLISH))
    }

    @Test
    fun rangeLabelUsesTheTwoExtremes() {
        val first = ZonedDateTime.parse("2025-03-12T10:00:00+01:00[Europe/Rome]")
            .toInstant().toEpochMilli()
        val last = ZonedDateTime.parse("2026-12-11T10:00:00+01:00[Europe/Rome]")
            .toInstant().toEpochMilli()

        assertEquals("12 mar 2025 – 11 dic 2026", historyRangeLabel(first, last, zone, locale))
        assertEquals("11 dic 2026", historyRangeLabel(last, last, zone, locale))
    }

    @Test
    fun windowStartIsLocalMidnight() {
        val today = LocalDate.of(2026, 5, 12)

        val start = Instant.ofEpochMilli(historyWindowStart(today, 30, zone)).atZone(zone)
        assertEquals(LocalDate.of(2026, 4, 13), start.toLocalDate())
        assertEquals(0, start.hour)

        val singleDay = Instant.ofEpochMilli(historyWindowStart(today, 1, zone)).atZone(zone)
        assertEquals(LocalDate.of(2026, 5, 12), singleDay.toLocalDate())
        assertEquals(0, singleDay.hour)
    }

    @Test
    fun emptyHistoryHasNoDays() {
        assertTrue(groupHistoryByDay(emptyList(), zone).isEmpty())
    }
}
