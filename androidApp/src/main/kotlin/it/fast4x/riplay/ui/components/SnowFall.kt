package it.fast4x.riplay.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.enums.Season
import java.time.LocalDate
import java.time.Month
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

fun seasonForMonth(month: Month): Season = when (month) {
    Month.DECEMBER, Month.JANUARY, Month.FEBRUARY -> Season.WINTER
    Month.MARCH, Month.APRIL, Month.MAY -> Season.SPRING
    Month.JUNE, Month.JULY, Month.AUGUST -> Season.SUMMER
    Month.SEPTEMBER, Month.OCTOBER, Month.NOVEMBER -> Season.AUTUMN
}

fun currentSeason(
    date: LocalDate = LocalDate.now(),
    mapper: (Month) -> Season = ::seasonForMonth
): Season = mapper(date.month)

private enum class ParticleShape {
    SNOWFLAKE,
    PETAL,
    FIREFLY,
    LEAF
}

private data class SeasonConfig(
    val count: Int,
    val minSpeedDpPerSec: Float,
    val maxSpeedDpPerSec: Float,
    val swayAmplitudeDp: Float,
    val swayFrequencyHz: Float,
    val minSizeDp: Float,
    val maxSizeDp: Float,
    val palette: List<Color>,
    val shape: ParticleShape,
    val upwardDrift: Boolean = false,
    val collectsAtBottom: Boolean = true
)

private fun configFor(season: Season, isDarkTheme: Boolean): SeasonConfig = when (season) {
    Season.WINTER -> SeasonConfig(
        count = 48,
        minSpeedDpPerSec = 24f,
        maxSpeedDpPerSec = 55f,
        swayAmplitudeDp = 14f,
        swayFrequencyHz = 0.6f,
        minSizeDp = 2f,
        maxSizeDp = 4.5f,
        palette = if (isDarkTheme) {
            listOf(Color(0xCCFFFFFF), Color(0x99E3F2FD))
        } else {
            listOf(Color(0x9990CAF9), Color(0x8064B5F6))
        },
        shape = ParticleShape.SNOWFLAKE
    )
    Season.SPRING -> SeasonConfig(
        count = 22,
        minSpeedDpPerSec = 18f,
        maxSpeedDpPerSec = 42f,
        swayAmplitudeDp = 24f,
        swayFrequencyHz = 0.75f,
        minSizeDp = 3.5f,
        maxSizeDp = 6.5f,
        palette = if (isDarkTheme) {
            listOf(Color(0xCCFFB7C5), Color(0xB3FFD1DC), Color(0xCCFF8FAB))
        } else {
            listOf(Color(0xBBF06292), Color(0xB3EC407A), Color(0xCCF48FB1))
        },
        shape = ParticleShape.PETAL
    )
    Season.SUMMER -> SeasonConfig(
        count = 15,
        minSpeedDpPerSec = 7f,
        maxSpeedDpPerSec = 18f,
        swayAmplitudeDp = 18f,
        swayFrequencyHz = 0.45f,
        minSizeDp = 2f,
        maxSizeDp = 4f,
        palette = if (isDarkTheme) {
            listOf(Color(0xDDFFF176), Color(0xCCFFD54F))
        } else {
            listOf(Color(0xCCF9A825), Color(0xBBFF8F00))
        },
        shape = ParticleShape.FIREFLY,
        upwardDrift = true,
        collectsAtBottom = false
    )
    Season.AUTUMN -> SeasonConfig(
        count = 20,
        minSpeedDpPerSec = 25f,
        maxSpeedDpPerSec = 58f,
        swayAmplitudeDp = 32f,
        swayFrequencyHz = 0.85f,
        minSizeDp = 4.5f,
        maxSizeDp = 8f,
        palette = listOf(
            Color(0xCCD95D39),
            Color(0xCCF0A202),
            Color(0xCC9B2915),
            Color(0xCCC86D51)
        ),
        shape = ParticleShape.LEAF
    )
}

private class Particle(
    var xFraction: Float,
    var yFraction: Float,
    val speedPxPerSec: Float,
    val swayAmplitudePx: Float,
    val swayFrequencyHz: Float,
    val phase: Float,
    val sizePx: Float,
    val color: Color,
    val shape: ParticleShape,
    val upwardDrift: Boolean
)

private class SettledParticle(
    val x: Float,
    val y: Float,
    val sizePx: Float,
    val color: Color,
    val shape: ParticleShape,
    val rotationDeg: Float,
    val lifetimeSec: Float,
    var ageSec: Float = 0f
)

private const val SETTLED_MIN_LIFETIME_SEC = 7f
private const val SETTLED_MAX_EXTRA_LIFETIME_SEC = 4f
private const val SETTLED_FADE_OUT_SEC = 2f

/**
 * Renders an ambient seasonal particle overlay based on [season], collecting falling particles
 * along the bottom and automatically removing them after their lifetime expires.
 */
@Composable
fun SeasonalEffect(
    modifier: Modifier = Modifier,
    season: Season = currentSeason(),
    isDarkTheme: Boolean = true
) {
    val density = LocalDensity.current
    val config = remember(season, isDarkTheme) { configFor(season, isDarkTheme) }
    val bottomInsetPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val settledBandPx = with(density) { 8.dp.toPx() }
    val maxSettled = config.count * 2

    val particles = remember(season, isDarkTheme, density) {
        List(config.count) {
            val speedDp = config.minSpeedDpPerSec +
                Random.nextFloat() * (config.maxSpeedDpPerSec - config.minSpeedDpPerSec)
            val sizeDp = config.minSizeDp +
                Random.nextFloat() * (config.maxSizeDp - config.minSizeDp)

            Particle(
                xFraction = Random.nextFloat(),
                yFraction = Random.nextFloat(),
                speedPxPerSec = with(density) { speedDp.dp.toPx() },
                swayAmplitudePx = with(density) { config.swayAmplitudeDp.dp.toPx() },
                swayFrequencyHz = config.swayFrequencyHz * (0.75f + Random.nextFloat() * 0.5f),
                phase = Random.nextFloat() * (2f * PI.toFloat()),
                sizePx = with(density) { sizeDp.dp.toPx() },
                color = config.palette.random(),
                shape = config.shape,
                upwardDrift = config.upwardDrift
            )
        }
    }

    val settledParticles = remember(season, isDarkTheme) { mutableListOf<SettledParticle>() }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var simTimeSec by remember(season) { mutableFloatStateOf(0f) }

    LaunchedEffect(season, isDarkTheme) {
        settledParticles.clear()
        var lastFrameNanos = withFrameNanos { it }
        val twoPi = 2f * PI.toFloat()

        while (true) {
            withFrameNanos { nowNanos ->
                val dt = ((nowNanos - lastFrameNanos).coerceAtLeast(0L) / 1_000_000_000f)
                    .coerceAtMost(0.05f)
                lastFrameNanos = nowNanos

                val width = canvasSize.width.toFloat()
                val height = canvasSize.height.toFloat()
                val nextTime = simTimeSec + dt

                if (width > 0f && height > 0f) {
                    val floorY = (height - bottomInsetPx).coerceAtLeast(1f)
                    val floorFraction = (floorY / height).coerceIn(0f, 1f)

                    for (i in settledParticles.lastIndex downTo 0) {
                        val settled = settledParticles[i]
                        settled.ageSec += dt
                        if (settled.ageSec >= settled.lifetimeSec) {
                            settledParticles.removeAt(i)
                        }
                    }

                    for (p in particles) {
                        val deltaY = (p.speedPxPerSec / height) * dt * if (p.upwardDrift) -1f else 1f
                        p.yFraction += deltaY

                        if (p.upwardDrift) {
                            if (p.yFraction < 0f) p.yFraction += 1f
                        } else if (p.yFraction >= floorFraction) {
                            if (config.collectsAtBottom) {
                                val swayWave = sin(twoPi * p.swayFrequencyHz * nextTime + p.phase)
                                val landedX = positiveModulo(
                                    p.xFraction * width + swayWave * p.swayAmplitudePx,
                                    width
                                )
                                val landedY = (floorY - p.sizePx - Random.nextFloat() * settledBandPx)
                                    .coerceAtLeast(0f)
                                if (settledParticles.size >= maxSettled) {
                                    settledParticles.removeAt(0)
                                }
                                settledParticles.add(
                                    SettledParticle(
                                        x = landedX,
                                        y = landedY,
                                        sizePx = p.sizePx,
                                        color = p.color,
                                        shape = p.shape,
                                        rotationDeg = swayWave * 35f,
                                        lifetimeSec = SETTLED_MIN_LIFETIME_SEC +
                                            Random.nextFloat() * SETTLED_MAX_EXTRA_LIFETIME_SEC
                                    )
                                )
                            }
                            p.yFraction = -p.sizePx / height
                            p.xFraction = Random.nextFloat()
                        }
                    }
                }

                simTimeSec = nextTime
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
    ) {
        val canvasWidth = size.width
        val canvasHeight = size.height
        if (canvasWidth <= 0f || canvasHeight <= 0f) return@Canvas

        val t = simTimeSec
        val twoPi = 2f * PI.toFloat()

        for (s in settledParticles) {
            val fadeAlpha = ((s.lifetimeSec - s.ageSec) / SETTLED_FADE_OUT_SEC).coerceIn(0f, 1f)
            drawParticle(
                shape = s.shape,
                color = s.color.copy(alpha = s.color.alpha * fadeAlpha),
                x = s.x,
                y = s.y,
                sizePx = s.sizePx,
                rotationDeg = s.rotationDeg,
                pulseAlpha = 1f
            )
        }

        for (p in particles) {
            val swayWave = sin(twoPi * p.swayFrequencyHz * t + p.phase)
            val x = positiveModulo(p.xFraction * canvasWidth + swayWave * p.swayAmplitudePx, canvasWidth)
            val y = p.yFraction * canvasHeight
            val pulseAlpha = if (p.shape == ParticleShape.FIREFLY) {
                0.45f + 0.55f * ((sin(twoPi * 0.8f * t + p.phase) + 1f) * 0.5f)
            } else {
                1f
            }

            drawParticle(
                shape = p.shape,
                color = p.color,
                x = x,
                y = y,
                sizePx = p.sizePx,
                rotationDeg = swayWave * 35f,
                pulseAlpha = pulseAlpha
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawParticle(
    shape: ParticleShape,
    color: Color,
    x: Float,
    y: Float,
    sizePx: Float,
    rotationDeg: Float,
    pulseAlpha: Float
) {
    when (shape) {
        ParticleShape.SNOWFLAKE -> {
            drawCircle(
                color = color,
                radius = sizePx,
                center = Offset(x, y)
            )
        }

        ParticleShape.PETAL, ParticleShape.LEAF -> {
            val aspect = if (shape == ParticleShape.PETAL) 0.7f else 0.55f
            rotate(degrees = rotationDeg, pivot = Offset(x, y)) {
                drawOval(
                    color = color,
                    topLeft = Offset(x - sizePx, y - sizePx * aspect),
                    size = Size(sizePx * 2f, sizePx * 2f * aspect)
                )
            }
        }

        ParticleShape.FIREFLY -> {
            drawCircle(
                color = color.copy(alpha = color.alpha * pulseAlpha * 0.35f),
                radius = sizePx * 2.1f,
                center = Offset(x, y)
            )
            drawCircle(
                color = color.copy(alpha = color.alpha * pulseAlpha),
                radius = sizePx,
                center = Offset(x, y)
            )
        }
    }
}

private fun positiveModulo(value: Float, modulus: Float): Float =
    ((value % modulus) + modulus) % modulus
