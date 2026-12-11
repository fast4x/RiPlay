package it.fast4x.riplay.ui.screens.statistics

import it.fast4x.riplay.enums.StatisticsType
import it.fast4x.riplay.extensions.statistics.data.StatisticsDailyBucket
import it.fast4x.riplay.extensions.statistics.data.StatisticsHourlyBucket
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Intervallo di ascolto semiaperto [from, to) in millisecondi epoch. */
data class StatisticsRange(
    val from: Long,
    val to: Long,
) {
    val durationMs: Long get() = (to - from).coerceAtLeast(0L)
}

/**
 * Periodo mostrato dalla schermata e, quando esiste, il periodo precedente della
 * stessa durata usato per il confronto ("+12% rispetto al periodo precedente").
 */
data class StatisticsPeriod(
    val current: StatisticsRange,
    val previous: StatisticsRange?,
)

enum class StatisticsChartGranularity {
    Hourly,
    Daily,
    Weekly,
    Monthly,
    Yearly,
}

/** Un punto del grafico dell'attività di ascolto. */
data class StatisticsChartPoint(
    val key: String,
    val label: String,
    val fullLabel: String,
    val playTime: Long,
    val plays: Int,
    val isCurrent: Boolean,
)

/**
 * Confini del periodo nel fuso orario locale dell'utente.
 *
 * Le vecchie statistiche usavano una finestra scorrevole (`now - 1 giorno`,
 * `now - 7 giorni`, ...) e "Oggi" mostrava le ultime 24 ore invece del giorno di
 * calendario. Qui:
 *  - Oggi è il giorno di calendario locale (dalle 00:00, ora legale inclusa);
 *  - le altre finestre partono dalla mezzanotte locale e includono il giorno
 *    corrente (ultimi 7 giorni, ultimi 30 giorni, ultimi 3/6/12 mesi);
 *  - "Tutto" parte dall'inizio dello storico (timestamp 0).
 * Il periodo precedente ha esattamente la stessa durata e termina dove inizia
 * quello corrente, così il confronto percentuale è sempre omogeneo.
 */
fun statisticsPeriodOf(
    type: StatisticsType,
    zone: ZoneId = ZoneId.systemDefault(),
    now: Instant = Instant.now(),
): StatisticsPeriod {
    val today = LocalDate.ofInstant(now, zone)
    val end = now.toEpochMilli()

    val from = when (type) {
        StatisticsType.Today -> today.atStartOfDay(zone)
        StatisticsType.OneWeek -> today.minusDays(6).atStartOfDay(zone)
        StatisticsType.OneMonth -> today.minusDays(29).atStartOfDay(zone)
        StatisticsType.ThreeMonths -> today.minusMonths(3).atStartOfDay(zone)
        StatisticsType.SixMonths -> today.minusMonths(6).atStartOfDay(zone)
        StatisticsType.OneYear -> today.minusYears(1).atStartOfDay(zone)
        StatisticsType.All -> null
    }?.toInstant()?.toEpochMilli()

    val current = StatisticsRange(
        from = from ?: 0L,
        to = end,
    )

    val previous = if (from == null) {
        null
    } else {
        val length = current.durationMs
        StatisticsRange(from = from - length, to = from)
    }

    return StatisticsPeriod(current = current, previous = previous)
}

fun statisticsChartGranularityOf(type: StatisticsType): StatisticsChartGranularity = when (type) {
    StatisticsType.Today -> StatisticsChartGranularity.Hourly
    StatisticsType.OneWeek, StatisticsType.OneMonth -> StatisticsChartGranularity.Daily
    StatisticsType.ThreeMonths -> StatisticsChartGranularity.Weekly
    StatisticsType.SixMonths, StatisticsType.OneYear -> StatisticsChartGranularity.Monthly
    StatisticsType.All -> StatisticsChartGranularity.Yearly
}

/**
 * Costruisce i punti del grafico "attività" per il periodo indicato.
 *
 * I giorni arrivano da SQLite già aggregati per giorno locale: qui vengono solo
 * raggruppati nella granularità giusta (ora/giorno/settimana/mese/anno) e
 * completati con i periodi a zero, così l'asse temporale non ha buchi.
 *
 * Le etichette di mesi e giorni usano il [locale] passato dal chiamante: è la
 * lingua scelta nelle impostazioni dell'app (LocalLocale), non quella di sistema,
 * così i nomi seguono la lingua dell'interfaccia senza doverli tradurre a mano.
 */
fun buildStatisticsChart(
    type: StatisticsType,
    daily: List<StatisticsDailyBucket>,
    hourly: List<StatisticsHourlyBucket>,
    locale: Locale,
    zone: ZoneId = ZoneId.systemDefault(),
    now: Instant = Instant.now(),
): List<StatisticsChartPoint> {
    val period = statisticsPeriodOf(type, zone, now)
    val granularity = statisticsChartGranularityOf(type)
    val today = LocalDate.ofInstant(now, zone)

    if (granularity == StatisticsChartGranularity.Hourly) {
        val currentHour = LocalDateTime.ofInstant(now, zone).hour
        val byHour = hourly.associateBy { it.hour }
        return (0..23).map { hour ->
            val bucket = byHour[hour]
            StatisticsChartPoint(
                key = hour.toString(),
                label = hour.toString().padStart(2, '0'),
                fullLabel = "${hour.toString().padStart(2, '0')}:00",
                playTime = bucket?.playTime ?: 0L,
                plays = bucket?.plays ?: 0,
                isCurrent = hour == currentHour,
            )
        }
    }

    val byDay = daily.associateBy { it.day }
    val startDate = LocalDate.ofInstant(Instant.ofEpochMilli(period.current.from), zone)

    return when (granularity) {
        StatisticsChartGranularity.Daily -> buildDailyPoints(
            byDay = byDay,
            startDate = startDate,
            today = today,
            locale = locale,
        )

        StatisticsChartGranularity.Weekly -> buildWeeklyPoints(
            byDay = byDay,
            startDate = startDate,
            today = today,
            locale = locale,
        )

        StatisticsChartGranularity.Monthly -> buildMonthlyPoints(
            byDay = byDay,
            startDate = startDate,
            today = today,
            locale = locale,
        )

        StatisticsChartGranularity.Yearly -> buildYearlyPoints(
            byDay = byDay,
            today = today,
        )

        StatisticsChartGranularity.Hourly -> emptyList()
    }
}

private fun buildDailyPoints(
    byDay: Map<String, StatisticsDailyBucket>,
    startDate: LocalDate,
    today: LocalDate,
    locale: Locale,
): List<StatisticsChartPoint> {
    val days = generateSequence(startDate) { date -> date.plusDays(1) }
        .takeWhile { !it.isAfter(today) }
        .toList()

    val compactLabels = days.size <= 7

    return days.map { date ->
        val key = date.toString()
        val bucket = byDay[key]
        StatisticsChartPoint(
            key = key,
            label = if (compactLabels) {
                date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
            } else {
                date.dayOfMonth.toString()
            },
            fullLabel = statisticsDayMonthLabel(date, locale),
            playTime = bucket?.playTime ?: 0L,
            plays = bucket?.plays ?: 0,
            isCurrent = date == today,
        )
    }
}

private fun buildWeeklyPoints(
    byDay: Map<String, StatisticsDailyBucket>,
    startDate: LocalDate,
    today: LocalDate,
    locale: Locale,
): List<StatisticsChartPoint> {
    val firstWeek = startDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val lastWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    val totals = HashMap<LocalDate, Pair<Long, Int>>()
    byDay.forEach { (day, bucket) ->
        val date = runCatching { LocalDate.parse(day) }.getOrNull() ?: return@forEach
        if (date.isBefore(startDate) || date.isAfter(today)) return@forEach
        val week = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val current = totals[week] ?: (0L to 0)
        totals[week] = (current.first + bucket.playTime) to (current.second + bucket.plays)
    }

    return generateSequence(firstWeek) { week -> week.plusWeeks(1) }
        .takeWhile { !it.isAfter(lastWeek) }
        .map { week ->
            val value = totals[week] ?: (0L to 0)
            val weekEnd = week.plusDays(6)
            StatisticsChartPoint(
                key = week.toString(),
                label = statisticsDayMonthLabel(week, locale),
                fullLabel = "${statisticsDayMonthLabel(week, locale)} – " +
                    statisticsDayMonthLabel(weekEnd, locale),
                playTime = value.first,
                plays = value.second,
                isCurrent = week == lastWeek,
            )
        }
        .toList()
}

private fun buildMonthlyPoints(
    byDay: Map<String, StatisticsDailyBucket>,
    startDate: LocalDate,
    today: LocalDate,
    locale: Locale,
): List<StatisticsChartPoint> {
    val firstMonth = YearMonth.from(startDate)
    val lastMonth = YearMonth.from(today)
    val shortFormatter = DateTimeFormatter.ofPattern("MMM", locale)
    val fullFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", locale)

    val totals = HashMap<YearMonth, Pair<Long, Int>>()
    byDay.forEach { (day, bucket) ->
        val date = runCatching { LocalDate.parse(day) }.getOrNull() ?: return@forEach
        if (date.isBefore(startDate) || date.isAfter(today)) return@forEach
        val month = YearMonth.from(date)
        val current = totals[month] ?: (0L to 0)
        totals[month] = (current.first + bucket.playTime) to (current.second + bucket.plays)
    }

    return generateSequence(firstMonth) { month -> month.plusMonths(1) }
        .takeWhile { !it.isAfter(lastMonth) }
        .map { month ->
            val value = totals[month] ?: (0L to 0)
            val reference = month.atDay(1)
            StatisticsChartPoint(
                key = month.toString(),
                label = reference.format(shortFormatter).replaceFirstChar { it.titlecase(locale) },
                fullLabel = reference.format(fullFormatter).replaceFirstChar { it.titlecase(locale) },
                playTime = value.first,
                plays = value.second,
                isCurrent = month == lastMonth,
            )
        }
        .toList()
}

private fun buildYearlyPoints(
    byDay: Map<String, StatisticsDailyBucket>,
    today: LocalDate,
): List<StatisticsChartPoint> {
    val lastYear = today.year
    val totals = HashMap<Int, Pair<Long, Int>>()
    byDay.forEach { (day, bucket) ->
        val date = runCatching { LocalDate.parse(day) }.getOrNull() ?: return@forEach
        if (date.isAfter(today)) return@forEach
        val current = totals[date.year] ?: (0L to 0)
        totals[date.year] = (current.first + bucket.playTime) to (current.second + bucket.plays)
    }

    val firstYear = totals.keys.minOrNull() ?: lastYear

    return (firstYear..lastYear).map { year ->
        val value = totals[year] ?: (0L to 0)
        StatisticsChartPoint(
            key = year.toString(),
            label = year.toString(),
            fullLabel = year.toString(),
            playTime = value.first,
            plays = value.second,
            isCurrent = year == lastYear,
        )
    }
}

/** Formatter "d MMM" riusato per lingua: crearne uno per ogni etichetta è costoso. */
private val dayMonthFormatters = java.util.concurrent.ConcurrentHashMap<Locale, DateTimeFormatter>()

private fun dayMonthFormatter(locale: Locale): DateTimeFormatter =
    dayMonthFormatters[locale] ?: DateTimeFormatter.ofPattern("d MMM", locale)
        .also { dayMonthFormatters[locale] = it }

/** "12 mag": giorno del mese + mese abbreviato nella lingua [locale]. */
internal fun statisticsDayMonthLabel(date: LocalDate, locale: Locale): String =
    date.format(dayMonthFormatter(locale))

/** Numero di giorni distinti con almeno un ascolto nel periodo. */
fun statisticsDaysListened(daily: List<StatisticsDailyBucket>): Int =
    daily.count { it.playTime > 0 }

/**
 * Distribuzione degli ascolti per ora del giorno (0..23) sull'intero periodo:
 * serve al grafico "ritmo di ascolto" e per individuare l'ora preferita.
 */
fun buildStatisticsRhythm(hourly: List<StatisticsHourlyBucket>): List<StatisticsChartPoint> {
    val byHour = hourly.associateBy { it.hour }
    return (0..23).map { hour ->
        val bucket = byHour[hour]
        val label = hour.toString().padStart(2, '0')
        StatisticsChartPoint(
            key = hour.toString(),
            label = label,
            fullLabel = "$label:00",
            playTime = bucket?.playTime ?: 0L,
            plays = bucket?.plays ?: 0,
            isCurrent = false,
        )
    }
}

/** Una voce della classifica usata dall'analisi della quota di ascolto. */
data class StatisticsShareEntry(val label: String, val playTime: Long)

/** Una fetta della ciambella, già arrotondata e pronta per la UI. */
data class StatisticsShareSlice(val label: String, val playTime: Long, val percent: Int)

data class StatisticsShare(
    val slices: List<StatisticsShareSlice>,
    val topCount: Int,
    val topPercent: Int,
) {
    /** Una ciambella con una sola fetta (100%) non aggiunge informazione. */
    val isEmpty: Boolean get() = slices.size < 2
}

/**
 * Percentuali intere che sommano **esattamente** a 100 con il metodo dei resti
 * maggiori: prima si tronca, poi i punti rimanenti vanno alle fette con il resto
 * più alto. Arrotondare ogni valore singolarmente darebbe 99% o 101%.
 */
fun statisticsSharePercentages(values: List<Long>, total: Long): List<Int> {
    if (values.isEmpty()) return emptyList()
    if (total <= 0L) return values.map { 0 }

    val exact = values.map { it.toDouble() * 100.0 / total.toDouble() }
    val result = exact.map { kotlin.math.floor(it).toInt() }.toMutableList()
    var remaining = 100 - result.sum()

    if (remaining > 0) {
        val order = exact.indices.sortedByDescending { exact[it] - result[it] }
        var i = 0
        while (remaining > 0) {
            result[order[i % order.size]] += 1
            remaining -= 1
            i += 1
        }
    } else if (remaining < 0) {
        // Difensivo: capita solo se i valori superano il totale (dati non
        // partizionati). Si tolgono i punti dalle fette più piccole.
        val order = exact.indices.sortedBy { exact[it] }
        var i = 0
        while (remaining < 0) {
            val index = order[i % order.size]
            if (result[index] > 0) {
                result[index] -= 1
                remaining += 1
            }
            i += 1
        }
    }

    return result
}

/**
 * Ripartisce il tempo di ascolto del periodo tra le prime [maxSlices] voci e la
 * fascia "altri".
 *
 * La ciambella è lecita solo se le voci formano una partizione del totale: se la
 * somma delle voci supera il totale (accade per artisti con collaborazioni, album
 * con brani condivisi o playlist sovrapposte) il risultato è vuoto e la card non
 * viene mostrata, invece di disegnare percentuali impossibili.
 */
fun statisticsShareOf(
    entries: List<StatisticsShareEntry>,
    totalPlayTime: Long,
    othersLabel: String,
    maxSlices: Int = 5,
): StatisticsShare {
    if (totalPlayTime <= 0L || maxSlices <= 0) return StatisticsShare(emptyList(), 0, 0)

    val top = entries
        .filter { it.playTime > 0L }
        .sortedByDescending { it.playTime }
        .take(maxSlices)

    if (top.isEmpty()) return StatisticsShare(emptyList(), 0, 0)

    val topPlayTime = top.sumOf { it.playTime }
    // Voci non partizionate: meglio nessun grafico che percentuali sbagliate.
    if (topPlayTime > totalPlayTime) return StatisticsShare(emptyList(), 0, 0)

    val othersPlayTime = totalPlayTime - topPlayTime
    val values = top.map { it.playTime } +
        if (othersPlayTime > 0L) listOf(othersPlayTime) else emptyList()
    val labels = top.map { it.label } +
        if (othersPlayTime > 0L) listOf(othersLabel) else emptyList()
    val percents = statisticsSharePercentages(values, totalPlayTime)

    val slices = values.mapIndexed { index, value ->
        StatisticsShareSlice(label = labels[index], playTime = value, percent = percents[index])
    }

    return StatisticsShare(
        slices = slices,
        topCount = top.size,
        topPercent = slices.take(top.size).sumOf { it.percent },
    )
}

/** Punto con il tempo di ascolto più alto, se presente. */
fun statisticsBestPoint(points: List<StatisticsChartPoint>): StatisticsChartPoint? =
    points.maxByOrNull { it.playTime }?.takeIf { it.playTime > 0 }

/**
 * Variazione percentuale rispetto al periodo precedente.
 * Restituisce null quando il periodo precedente è vuoto (confronto non sensato).
 */
fun statisticsDeltaPercent(current: Long, previous: Long): Int? {
    if (previous <= 0L) return null
    val delta = (current - previous).toDouble() / previous.toDouble() * 100.0
    return kotlin.math.round(delta).toInt()
}

/** Media di ascolto per giorno (giorni con ascolti, almeno 1). */
fun statisticsAveragePerDay(totalPlayTime: Long, days: Int): Long {
    if (totalPlayTime <= 0L) return 0L
    val divisor = days.coerceAtLeast(1)
    return totalPlayTime / divisor
}

/** Scomposizione di una durata in giorni/ore/minuti/secondi per la UI. */
data class StatisticsDurationParts(
    val days: Long,
    val hours: Long,
    val minutes: Long,
    val seconds: Long,
) {
    val isZero: Boolean get() = days == 0L && hours == 0L && minutes == 0L && seconds == 0L
}

fun statisticsDurationParts(millis: Long): StatisticsDurationParts {
    val safe = if (millis < 0L) 0L else millis
    val totalSeconds = safe / 1000
    val totalMinutes = totalSeconds / 60
    return StatisticsDurationParts(
        days = totalMinutes / (60 * 24),
        hours = (totalMinutes / 60) % 24,
        minutes = totalMinutes % 60,
        seconds = totalSeconds % 60,
    )
}
