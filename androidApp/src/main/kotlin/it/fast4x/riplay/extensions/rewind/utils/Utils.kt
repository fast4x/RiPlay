package it.fast4x.riplay.extensions.rewind.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import it.fast4x.riplay.data.Database
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar
import java.util.TimeZone
import kotlin.collections.listOf

/**
 * Year used when the Rewind is opened without an explicit year.
 * The summary of the current year is meaningful only when the year is almost over
 * (November/December), otherwise the last complete year is used. Previously this
 * returned 0 for most of the year, producing completely empty rewinds.
 */
fun getRewindYear(): Int {
    val calendar = Calendar.getInstance()
    val currentYear = calendar.get(Calendar.YEAR)
    val currentMonth = calendar.get(Calendar.MONTH)
    return if (currentMonth >= Calendar.NOVEMBER) currentYear else currentYear - 1
}

/**
 * Start (inclusive) and end (exclusive) timestamps in milliseconds of the given year.
 * The boundaries are computed in UTC to stay consistent with the way the events
 * were historically grouped by year (strftime() with the 'unixepoch' modifier).
 */
fun getYearRange(year: Int): Pair<Long, Long> {
    val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    calendar.clear()
    calendar.set(year, Calendar.JANUARY, 1, 0, 0, 0)
    val from = calendar.timeInMillis
    calendar.set(year + 1, Calendar.JANUARY, 1, 0, 0, 0)
    return from to calendar.timeInMillis
}

private const val REWIND_YEARS_TIMEOUT_MS = 4_000L
private const val REWIND_YEARS_CACHE_TTL_MS = 5 * 60 * 1000L

/**
 * The list of years is cached in memory: without it every opening of the rewind
 * screen (and every home page) executed a query on the whole Event table.
 */
private object RewindYearsCache {
    @Volatile private var years: List<Int> = emptyList()
    @Volatile private var loadedAt: Long = 0L

    fun get(): List<Int>? = years.takeIf {
        it.isNotEmpty() && System.currentTimeMillis() - loadedAt < REWIND_YEARS_CACHE_TTL_MS
    }

    fun put(value: List<Int>) {
        years = value
        loadedAt = System.currentTimeMillis()
    }
}

private fun yearsBetween(minTimestamp: Long, maxTimestamp: Long, limit: Int): List<Int> {
    val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    calendar.timeInMillis = maxTimestamp
    val lastYear = calendar.get(Calendar.YEAR)
    calendar.timeInMillis = minTimestamp
    val firstYear = calendar.get(Calendar.YEAR)
    return (lastYear downTo firstYear).take(limit)
}

private suspend fun loadRewindYears(limit: Int): List<Int> = withContext(Dispatchers.IO) {
    val range = Database.listeningYearsRange()
    val oldest = range.minTimestamp
    val newest = range.maxTimestamp
    if (oldest == null || newest == null || newest < oldest) emptyList()
    else yearsBetween(oldest, newest, limit)
}

/**
 * Years with listening data, newest first.
 *
 * This used to collect a Room Flow (re-executed at every write on the Event table
 * with a DISTINCT + ORDER BY on strftime() over the whole table) and to show
 * nothing until the first emission: on big libraries the screen stayed empty and
 * the UI looked frozen. Now the data is loaded once, off the main thread, with a
 * timeout and a memory cache.
 */
@Composable
fun getRewindYears(limit: Int = 5): List<Int> {
    val yearsState = produceState(
        initialValue = RewindYearsCache.get() ?: emptyList(),
        key1 = limit
    ) {
        RewindYearsCache.get()?.let { value = it }
        val startedAt = System.currentTimeMillis()
        val loaded = try {
            withTimeoutOrNull(REWIND_YEARS_TIMEOUT_MS) { loadRewindYears(limit) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            RewindLog.e("impossible to load the years with listening data", e)
            null
        }
        if (loaded != null) {
            RewindLog.d("years loaded in ${System.currentTimeMillis() - startedAt} ms: $loaded")
            if (loaded.isNotEmpty()) RewindYearsCache.put(loaded)
            value = loaded
        } else {
            // Never leave the rewind screen empty: at least the last year is shown.
            val fallback = listOf(getRewindYear())
            RewindLog.w("years not available, fallback to $fallback")
            value = fallback
        }
    }
    val calendar = remember { Calendar.getInstance() }
    val currentMonth = calendar.get(Calendar.MONTH)
    val currentYear = calendar.get(Calendar.YEAR)
    return remember(yearsState.value, currentMonth, currentYear) {
        yearsState.value.dropWhile {
            if (currentMonth >= Calendar.NOVEMBER) false else it >= currentYear
        }
    }
}

/**
 * Deterministic gradient for a year: it is always the same for the same year and
 * it costs a single draw call (no shader compilation, no per frame animation).
 *
 * Il Rewind non usa più gli shader AGSL: costavano un programma compilato e un
 * loop di animazione per ogni slide/tile, senza un beneficio percepibile rispetto
 * a questi gradienti.
 */
fun rewindYearBrush(year: Int): Brush {
    val pair = rewindPalettes[Math.floorMod(year, rewindPalettes.size)]
    return Brush.linearGradient(
        colors = listOf(
            Color(0xFF0A0C10),
            pair.first.copy(alpha = 0.55f),
            pair.second.copy(alpha = 0.45f),
        )
    )
}

internal val rewindPalettes = listOf(
    Color(0xFFF2A65A) to Color(0xFFE05D78),
    Color(0xFF2EE6A6) to Color(0xFF3A86FF),
    Color(0xFFFF7A59) to Color(0xFFB465DA),
    Color(0xFF5FA8FF) to Color(0xFF8C6EFF),
    Color(0xFFE8C85E) to Color(0xFF9B6BFA),
    Color(0xFF38D9E6) to Color(0xFF7B61FF),
)
