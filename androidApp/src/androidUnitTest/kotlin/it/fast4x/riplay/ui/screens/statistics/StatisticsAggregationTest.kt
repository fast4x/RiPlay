package it.fast4x.riplay.ui.screens.statistics

import it.fast4x.riplay.enums.StatisticsType
import it.fast4x.riplay.extensions.statistics.data.StatisticsDailyBucket
import it.fast4x.riplay.extensions.statistics.data.StatisticsHourlyBucket
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StatisticsAggregationTest {

    private val zone: ZoneId = ZoneId.of("Europe/Rome")
    private val locale = Locale.ITALY
    private val now: Instant = ZonedDateTime.parse("2026-05-12T18:30:00+02:00[Europe/Rome]").toInstant()

    @Test
    fun weeklyChartSumsDaysOfTheSameWeek() {
        val daily = listOf(
            // Stessa settimana (lunedì 4 maggio 2026 - domenica 10 maggio 2026).
            StatisticsDailyBucket(day = "2026-05-04", playTime = 10_000L, plays = 1),
            StatisticsDailyBucket(day = "2026-05-10", playTime = 5_000L, plays = 2),
            StatisticsDailyBucket(day = "2026-05-12", playTime = 7_000L, plays = 3),
        )

        val chart = buildStatisticsChart(
            type = StatisticsType.ThreeMonths,
            daily = daily,
            hourly = emptyList(),
            locale = locale,
            zone = zone,
            now = now,
        )

        assertEquals(14, chart.size, "Dal 12 febbraio al 12 maggio 2026 ci sono 14 settimane")
        assertEquals("2026-02-09", chart.first().key)
        assertEquals("2026-05-11", chart.last().key)
        assertEquals(15_000L, chart.first { it.key == "2026-05-04" }.playTime)
        assertEquals(3, chart.first { it.key == "2026-05-04" }.plays)
        assertEquals(7_000L, chart.last().playTime)
        assertTrue(chart.last().isCurrent)
    }

    @Test
    fun monthlyChartCoversWholeMonths() {
        val daily = listOf(
            StatisticsDailyBucket(day = "2025-05-20", playTime = 1_000L, plays = 1),
            StatisticsDailyBucket(day = "2026-05-01", playTime = 2_000L, plays = 2),
        )

        val chart = buildStatisticsChart(
            type = StatisticsType.OneYear,
            daily = daily,
            hourly = emptyList(),
            locale = locale,
            zone = zone,
            now = now,
        )

        assertEquals(13, chart.size, "Da maggio 2025 a maggio 2026 inclusi sono 13 mesi")
        assertEquals("2025-05", chart.first().key)
        assertEquals("2026-05", chart.last().key)
        assertEquals(1_000L, chart.first().playTime)
        assertEquals(2_000L, chart.last().playTime)
    }

    @Test
    fun yearlyChartUsesTheYearsWithData() {
        val daily = listOf(
            StatisticsDailyBucket(day = "2023-12-31", playTime = 1_000L, plays = 1),
            StatisticsDailyBucket(day = "2025-01-01", playTime = 2_000L, plays = 2),
            StatisticsDailyBucket(day = "2026-05-12", playTime = 3_000L, plays = 3),
        )

        val chart = buildStatisticsChart(
            type = StatisticsType.All,
            daily = daily,
            hourly = emptyList(),
            locale = locale,
            zone = zone,
            now = now,
        )

        assertEquals(listOf("2023", "2024", "2025", "2026"), chart.map { it.key })
        assertEquals(0L, chart[1].playTime)
        assertEquals(3_000L, chart.last().playTime)
    }

    @Test
    fun rhythmHasTwentyFourHours() {
        val rhythm = buildStatisticsRhythm(
            listOf(StatisticsHourlyBucket(hour = 21, playTime = 42_000L, plays = 7))
        )

        assertEquals(24, rhythm.size)
        assertEquals(42_000L, rhythm[21].playTime)
        assertEquals(7, rhythm[21].plays)
        assertTrue(rhythm.filterIndexed { index, _ -> index != 21 }.all { it.playTime == 0L })
    }

    @Test
    fun daysListenedCountsOnlyDaysWithMusic() {
        val daily = listOf(
            StatisticsDailyBucket(day = "2026-05-10", playTime = 1_000L, plays = 1),
            StatisticsDailyBucket(day = "2026-05-11", playTime = 0L, plays = 0),
            StatisticsDailyBucket(day = "2026-05-12", playTime = 2_000L, plays = 1),
        )

        assertEquals(2, statisticsDaysListened(daily))
    }

    @Test
    fun deltaPercentComparesAgainstPreviousPeriod() {
        assertEquals(20, statisticsDeltaPercent(current = 120L, previous = 100L))
        assertEquals(-50, statisticsDeltaPercent(current = 50L, previous = 100L))
        assertEquals(0, statisticsDeltaPercent(current = 100L, previous = 100L))
        assertNull(statisticsDeltaPercent(current = 10L, previous = 0L))
    }

    @Test
    fun averagePerDayNeverDividesByZero() {
        assertEquals(1_000L, statisticsAveragePerDay(totalPlayTime = 1_000L, days = 0))
        assertEquals(2_000L, statisticsAveragePerDay(totalPlayTime = 10_000L, days = 5))
        assertEquals(0L, statisticsAveragePerDay(totalPlayTime = 0L, days = 3))
    }

    @Test
    fun durationPartsSplitHoursMinutesAndSeconds() {
        val parts = statisticsDurationParts(3_723_000L)

        assertEquals(0L, parts.days)
        assertEquals(1L, parts.hours)
        assertEquals(2L, parts.minutes)
        assertEquals(3L, parts.seconds)

        assertTrue(statisticsDurationParts(-1L).isZero)
        assertEquals(1L, statisticsDurationParts(90_000L).minutes)
    }

    @Test
    fun bestPointIgnoresEmptyCharts() {
        assertNull(statisticsBestPoint(emptyList()))
        assertNull(statisticsBestPoint(listOf(StatisticsChartPoint("a", "a", "a", 0L, 0, false))))
        assertEquals(
            "b",
            statisticsBestPoint(
                listOf(
                    StatisticsChartPoint("a", "a", "a", 10L, 1, false),
                    StatisticsChartPoint("b", "b", "b", 20L, 1, true),
                )
            )?.key
        )
    }

    @Test
    fun sharePercentagesAlwaysSumToHundred() {
        val thirds = statisticsSharePercentages(listOf(1L, 1L, 1L), 3L)
        assertEquals(100, thirds.sum())
        assertEquals(listOf(34, 33, 33), thirds)

        val values = listOf(123_456L, 45_123L, 12_000L, 3_421L)
        val percents = statisticsSharePercentages(values, values.sum())
        assertEquals(100, percents.sum())
        assertTrue(percents.all { it >= 0 })
    }

    @Test
    fun sharePercentagesHandleEmptyAndZeroTotal() {
        assertEquals(emptyList(), statisticsSharePercentages(emptyList(), 100L))
        assertEquals(listOf(0, 0), statisticsSharePercentages(listOf(0L, 0L), 0L))
    }

    @Test
    fun shareAddsOthersSliceAndRespectsMaxSlices() {
        val entries = listOf(
            StatisticsShareEntry("a", 500L),
            StatisticsShareEntry("b", 300L),
            StatisticsShareEntry("c", 100L),
            StatisticsShareEntry("d", 100L),
        )

        val share = statisticsShareOf(
            entries = entries,
            totalPlayTime = 1_000L,
            othersLabel = "Altri",
            maxSlices = 2,
        )

        assertEquals(2, share.topCount)
        assertEquals(listOf("a", "b", "Altri"), share.slices.map { it.label })
        assertEquals(80, share.topPercent)
        assertEquals(20, share.slices.last().percent)
        assertEquals(100, share.slices.sumOf { it.percent })
        assertFalse(share.isEmpty)
    }

    @Test
    fun shareIsHiddenWhenItemsAreNotPartitioned() {
        // Artisti con collaborazioni: la somma supera il tempo totale del periodo.
        val share = statisticsShareOf(
            entries = listOf(StatisticsShareEntry("a", 600L), StatisticsShareEntry("b", 600L)),
            totalPlayTime = 1_000L,
            othersLabel = "Altri",
        )

        assertTrue(share.slices.isEmpty())
        assertTrue(share.isEmpty)
    }

    @Test
    fun shareIsHiddenWithASingleItem() {
        val share = statisticsShareOf(
            entries = listOf(StatisticsShareEntry("a", 1_000L)),
            totalPlayTime = 1_000L,
            othersLabel = "Altri",
        )

        assertEquals(1, share.slices.size)
        assertTrue(share.isEmpty)
    }

    @Test
    fun weekdaysAndMonthsAreLocalizedWithTheAppLocale() {
        val daily = listOf(StatisticsDailyBucket(day = "2026-05-06", playTime = 60_000L, plays = 1))

        val week = buildStatisticsChart(
            type = StatisticsType.OneWeek,
            daily = daily,
            hourly = emptyList(),
            locale = locale,
            zone = zone,
            now = now,
        )

        // Il periodo parte mercoledì 6 maggio 2026.
        assertEquals("mer", week.first().label)
        assertEquals("6 mag", week.first().fullLabel)

        val year = buildStatisticsChart(
            type = StatisticsType.OneYear,
            daily = daily,
            hourly = emptyList(),
            locale = locale,
            zone = zone,
            now = now,
        )

        assertEquals("Mag", year.first().label)
        assertEquals("Maggio 2025", year.first().fullLabel)
        assertEquals("Maggio 2026", year.last().fullLabel)

        // Con un'altra locale le stesse etichette cambiano senza toccare i dati.
        val englishWeek = buildStatisticsChart(
            type = StatisticsType.OneWeek,
            daily = daily,
            hourly = emptyList(),
            locale = Locale.ENGLISH,
            zone = zone,
            now = now,
        )
        assertEquals("Wed", englishWeek.first().label)
        assertEquals("6 May", englishWeek.first().fullLabel)
    }
}
