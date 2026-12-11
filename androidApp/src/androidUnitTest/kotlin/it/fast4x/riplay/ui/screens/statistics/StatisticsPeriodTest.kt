package it.fast4x.riplay.ui.screens.statistics

import it.fast4x.riplay.enums.StatisticsType
import it.fast4x.riplay.extensions.statistics.data.StatisticsDailyBucket
import it.fast4x.riplay.extensions.statistics.data.StatisticsHourlyBucket
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StatisticsPeriodTest {

    private val zone: ZoneId = ZoneId.of("Europe/Rome")
    private val locale = Locale.ITALY

    private fun instant(text: String): Instant = ZonedDateTime.parse(text).toInstant()

    private fun localDate(millis: Long): LocalDate =
        LocalDate.ofInstant(Instant.ofEpochMilli(millis), zone)

    private fun millis(date: LocalDate): Long = date.atStartOfDay(zone).toInstant().toEpochMilli()

    @Test
    fun todayStartsAtLocalMidnight() {
        val now = instant("2026-05-12T18:30:00+02:00[Europe/Rome]")

        val period = statisticsPeriodOf(StatisticsType.Today, zone, now)

        assertEquals(
            millis(LocalDate.of(2026, 5, 12)),
            period.current.from,
            "Il periodo \"Oggi\" deve iniziare a mezzanotte locale",
        )
        assertEquals(now.toEpochMilli(), period.current.to)
    }

    @Test
    fun todaySurvivesDaylightSavingTime() {
        // Il 29 marzo 2026 in Italia si passa da +01:00 a +02:00 alle 02:00.
        val now = instant("2026-03-29T12:00:00+02:00[Europe/Rome]")
        val period = statisticsPeriodOf(StatisticsType.Today, zone, now)

        val expectedFrom = ZonedDateTime
            .of(2026, 3, 29, 0, 0, 0, 0, zone)
            .toInstant()
            .toEpochMilli()

        assertEquals(expectedFrom, period.current.from)
        // Dalla mezzanotte (CET, +01:00) alle 12:00 (CEST, +02:00) passano 11 ore reali.
        assertEquals(11 * 60 * 60 * 1000L, period.current.durationMs)
    }

    @Test
    fun lastWeekIncludesTodayAndSixPreviousDays() {
        val now = instant("2026-05-12T18:30:00+02:00[Europe/Rome]")
        val period = statisticsPeriodOf(StatisticsType.OneWeek, zone, now)

        assertEquals(millis(LocalDate.of(2026, 5, 6)), period.current.from)
        assertEquals(6L, ChronoUnit.DAYS.between(localDate(period.current.from), localDate(now.toEpochMilli())))
    }

    @Test
    fun previousPeriodHasTheSameLengthAndEndsWhereCurrentStarts() {
        val now = instant("2026-05-12T18:30:00+02:00[Europe/Rome]")

        StatisticsType.entries
            .filter { it != StatisticsType.All }
            .forEach { type ->
                val period = statisticsPeriodOf(type, zone, now)
                val previous = assertNotNull(period.previous, "Manca il periodo precedente per $type")

                assertEquals(period.current.from, previous.to, "Il precedente deve terminare dove inizia l'attuale ($type)")
                assertEquals(period.current.durationMs, previous.durationMs, "Durate diverse per $type")
                assertTrue(previous.from < previous.to)
            }
    }

    @Test
    fun allHasNoPreviousPeriodAndStartsAtZero() {
        val now = instant("2026-05-12T18:30:00+02:00[Europe/Rome]")
        val period = statisticsPeriodOf(StatisticsType.All, zone, now)

        assertEquals(0L, period.current.from)
        assertEquals(now.toEpochMilli(), period.current.to)
        assertNull(period.previous)
    }

    @Test
    fun dailyChartFillsMissingDays() {
        val now = instant("2026-05-12T18:30:00+02:00[Europe/Rome]")
        val daily = listOf(
            StatisticsDailyBucket(day = "2026-05-06", playTime = 60_000L, plays = 1),
            StatisticsDailyBucket(day = "2026-05-12", playTime = 120_000L, plays = 2),
        )

        val chart = buildStatisticsChart(
            type = StatisticsType.OneWeek,
            daily = daily,
            hourly = emptyList(),
            locale = locale,
            zone = zone,
            now = now,
        )

        assertEquals(7, chart.size, "La settimana deve avere 7 punti anche con giorni vuoti")
        assertEquals(60_000L, chart.first().playTime)
        assertEquals(0L, chart[1].playTime)
        assertEquals(120_000L, chart.last().playTime)
        assertTrue(chart.last().isCurrent, "L'ultimo punto deve essere il giorno corrente")
    }

    @Test
    fun hourlyChartHasTwentyFourBuckets() {
        val now = instant("2026-05-12T18:30:00+02:00[Europe/Rome]")
        val hourly = listOf(
            StatisticsHourlyBucket(hour = 0, playTime = 30_000L, plays = 1),
            StatisticsHourlyBucket(hour = 18, playTime = 90_000L, plays = 2),
        )

        val chart = buildStatisticsChart(
            type = StatisticsType.Today,
            daily = emptyList(),
            hourly = hourly,
            locale = locale,
            zone = zone,
            now = now,
        )

        assertEquals(24, chart.size)
        assertEquals(30_000L, chart[0].playTime)
        assertEquals(90_000L, chart[18].playTime)
        assertTrue(chart[18].isCurrent, "L'ora corrente deve essere evidenziata")
        assertTrue(chart.none { it.isCurrent && it.key != "18" })
    }
}
