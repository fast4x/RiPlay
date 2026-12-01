package it.fast4x.riplay.extensions.rewind.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.mikepenz.hypnoticcanvas.shaders.BlackCherryCosmos
import com.mikepenz.hypnoticcanvas.shaders.GoldenMagma
import com.mikepenz.hypnoticcanvas.shaders.GradientFlow
import com.mikepenz.hypnoticcanvas.shaders.Heat
import com.mikepenz.hypnoticcanvas.shaders.InkFlow
import com.mikepenz.hypnoticcanvas.shaders.OilFlow
import com.mikepenz.hypnoticcanvas.shaders.PurpleLiquid
import it.fast4x.riplay.data.Database
import timber.log.Timber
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

@Composable
fun getRewindYears(limit: Int = 5): List<Int> {
    val yearsState = produceState(initialValue = emptyList<Int>(), key1 = limit) {
        runCatching {
            Database.rewindYears(limit = limit).collect { value = it }
        }.onFailure {
            Timber.w(it, "getRewindYears: unable to load the years with listening data")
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
 * Brush used as background when the device can't render AGSL runtime shaders
 * (Android < 13). Without a fallback the shader background is simply transparent.
 */
fun rewindFallbackBrush(): Brush = Brush.horizontalGradient(
    listOf(Color(0xFFE91E63), Color(0xFF9C27B0), Color(0xFF3F51B5))
)

fun shadersList() = listOf(
    GradientFlow,
    BlackCherryCosmos,
    GoldenMagma,
    Heat(),
    PurpleLiquid,
    InkFlow,
    OilFlow
)

fun colorsList() = listOf(
    listOf(Color(0xFFE91E63), Color(0xFF9C27B0), Color(0xFF3F51B5)),
    listOf(Color(0xFFE7D858), Color(0xFF733B81)),
    listOf(Color(0xFF5A6CD2), Color(0xFF1DB954)),
    listOf(Color(0xFF2196F3), Color(0xFF3F51B5)),
    listOf(Color(0xFFFF9800), Color(0xFFFF5722)),
    listOf(Color(0xFFE91E63), Color(0xFF9C27B0)),
    listOf(Color(0xFF1DB954), Color(0xFFBBA0A0)),
)