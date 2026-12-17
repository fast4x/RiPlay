package it.fast4x.riplay.ui.components

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import it.fast4x.riplay.enums.Season
import it.fast4x.riplay.enums.SeasonEffectIntensity
import it.fast4x.riplay.enums.SeasonEffectMode
import it.fast4x.riplay.enums.SeasonHemisphere
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random


@Serializable
data class SeasonEffectSettings(
    val enabled: Boolean = false,
    val mode: SeasonEffectMode = SeasonEffectMode.Auto,
    val manualSeason: Season = Season.WINTER,
    val hemisphere: SeasonHemisphere = SeasonHemisphere.Auto,
    val intensity: SeasonEffectIntensity = SeasonEffectIntensity.Normal,
)

private val SOUTHERN_TIMEZONE_PREFIXES = listOf(
    "Australia/",
    "Antarctica/",
    "America/Argentina/",
)

private val SOUTHERN_TIMEZONES = setOf(
    "America/Asuncion",
    "America/Buenos_Aires",
    "America/La_Paz",
    "America/Montevideo",
    "America/Santiago",
    "America/Sao_Paulo",
    "Africa/Gaborone",
    "Africa/Harare",
    "Africa/Johannesburg",
    "Africa/Lusaka",
    "Africa/Maputo",
    "Africa/Windhoek",
    "Indian/Antananarivo",
    "Indian/Mauritius",
    "Indian/Reunion",
    "Pacific/Auckland",
    "Pacific/Fiji",
    "Pacific/Tahiti",
)

private val SOUTHERN_COUNTRIES = setOf(
    "AR", "AU", "BO", "BR", "BW", "CL", "FJ", "MG",
    "MU", "MZ", "NA", "NZ", "PY", "UY", "ZA", "ZW"
)

fun isSouthernHemisphere(
    zoneId: String = ZoneId.systemDefault().id,
    countryCode: String = Locale.getDefault().country
): Boolean {
    if (zoneId in SOUTHERN_TIMEZONES || SOUTHERN_TIMEZONE_PREFIXES.any { zoneId.startsWith(it) }) {
        return true
    }
    if (zoneId.startsWith("Europe/") || zoneId.startsWith("Asia/") || zoneId.startsWith("America/New_York")) {
        return false
    }
    return countryCode.uppercase(Locale.ROOT) in SOUTHERN_COUNTRIES
}

fun seasonForMonth(
    month: Month,
    hemisphere: SeasonHemisphere = SeasonHemisphere.Auto
): Season {
    val southern = when (hemisphere) {
        SeasonHemisphere.Auto -> isSouthernHemisphere()
        SeasonHemisphere.Northern -> false
        SeasonHemisphere.Southern -> true
    }
    val northernSeason = when (month) {
        Month.DECEMBER, Month.JANUARY, Month.FEBRUARY -> Season.WINTER
        Month.MARCH, Month.APRIL, Month.MAY -> Season.SPRING
        Month.JUNE, Month.JULY, Month.AUGUST -> Season.SUMMER
        Month.SEPTEMBER, Month.OCTOBER, Month.NOVEMBER -> Season.AUTUMN
    }
    if (!southern) return northernSeason
    return when (northernSeason) {
        Season.WINTER -> Season.SUMMER
        Season.SPRING -> Season.AUTUMN
        Season.SUMMER -> Season.WINTER
        Season.AUTUMN -> Season.SPRING
    }
}

fun currentSeason(
    date: LocalDate = LocalDate.now(),
    hemisphere: SeasonHemisphere = SeasonHemisphere.Auto
): Season = seasonForMonth(date.month, hemisphere)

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

private fun configFor(
    season: Season,
    isDarkTheme: Boolean,
    intensity: SeasonEffectIntensity
): SeasonConfig {
    val base = when (season) {
        Season.WINTER -> SeasonConfig(
            count = 42,
            minSpeedDpPerSec = 16f,
            maxSpeedDpPerSec = 36f,
            swayAmplitudeDp = 12f,
            swayFrequencyHz = 0.45f,
            minSizeDp = 1.8f,
            maxSizeDp = 4.0f,
            palette = if (isDarkTheme) {
                listOf(Color(0x94FFFFFF), Color(0x7AE3F2FD))
            } else {
                listOf(Color(0x7878B8F0), Color(0x6658A5E8))
            },
            shape = ParticleShape.SNOWFLAKE
        )
        Season.SPRING -> SeasonConfig(
            count = 20,
            minSpeedDpPerSec = 14f,
            maxSpeedDpPerSec = 30f,
            swayAmplitudeDp = 20f,
            swayFrequencyHz = 0.55f,
            minSizeDp = 3.2f,
            maxSizeDp = 5.8f,
            palette = if (isDarkTheme) {
                listOf(Color(0x94FFB7C5), Color(0x80FFD1DC), Color(0x90FF8FAB))
            } else {
                listOf(Color(0x88EC407A), Color(0x78D81B60), Color(0x88F06292))
            },
            shape = ParticleShape.PETAL
        )
        Season.SUMMER -> SeasonConfig(
            count = 14,
            minSpeedDpPerSec = 5f,
            maxSpeedDpPerSec = 13f,
            swayAmplitudeDp = 16f,
            swayFrequencyHz = 0.35f,
            minSizeDp = 1.8f,
            maxSizeDp = 3.6f,
            palette = if (isDarkTheme) {
                listOf(Color(0x99FFF176), Color(0x88FFD54F))
            } else {
                listOf(Color(0x99F9A825), Color(0x88EF6C00))
            },
            shape = ParticleShape.FIREFLY,
            upwardDrift = true,
            collectsAtBottom = false
        )
        Season.AUTUMN -> SeasonConfig(
            count = 18,
            minSpeedDpPerSec = 18f,
            maxSpeedDpPerSec = 38f,
            swayAmplitudeDp = 26f,
            swayFrequencyHz = 0.65f,
            minSizeDp = 4.0f,
            maxSizeDp = 7.0f,
            palette = listOf(
                Color(0x94D95D39),
                Color(0x94E09600),
                Color(0x889B2915),
                Color(0x90C86D51)
            ),
            shape = ParticleShape.LEAF
        )
    }

    return when (intensity) {
        SeasonEffectIntensity.Low -> base.copy(
            count = (base.count * 0.55f).roundToInt().coerceAtLeast(8)
        )
        SeasonEffectIntensity.Normal -> base
    }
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
    val xFraction: Float,
    val offsetFromFloorPx: Float,
    val sizePx: Float,
    val color: Color,
    val shape: ParticleShape,
    val rotationDeg: Float,
    val bucketIndex: Int,
    val pileContributionPx: Float,
    val leftPileContributionPx: Float,
    val rightPileContributionPx: Float,
    val lifetimeSec: Float,
    var ageSec: Float = 0f
)

private const val DRIFT_BUCKETS = 32
private const val SETTLED_MIN_LIFETIME_SEC = 18f
private const val SETTLED_MAX_EXTRA_LIFETIME_SEC = 8f
private const val SETTLED_FADE_OUT_SEC = 4f
private const val NORMAL_FRAME_INTERVAL_NANOS = 20_000_000L // ~50 FPS
private const val POWER_SAVE_FRAME_INTERVAL_NANOS = 40_000_000L // ~25 FPS

private fun buildPetalPath(): Path = Path().apply {
    moveTo(0f, 0.9f)
    cubicTo(-0.85f, 0.45f, -0.95f, -0.45f, -0.35f, -0.9f)
    lineTo(0f, -0.55f)
    lineTo(0.35f, -0.9f)
    cubicTo(0.95f, -0.45f, 0.85f, 0.45f, 0f, 0.9f)
    close()
}

private fun buildLeafPath(): Path = Path().apply {
    moveTo(0f, -1.0f)
    cubicTo(0.75f, -0.45f, 0.85f, 0.35f, 0.1f, 0.85f)
    lineTo(0f, 1.1f)
    lineTo(-0.1f, 0.85f)
    cubicTo(-0.85f, 0.35f, -0.75f, -0.45f, 0f, -1.0f)
    close()
}

/**
 * Renders a subtle, ambient seasonal particle overlay based on [season], collecting falling
 * particles naturally along the bottom before gently fading them out.
 */
@Composable
fun SeasonalEffect(
    modifier: Modifier = Modifier,
    season: Season = currentSeason(),
    isDarkTheme: Boolean = true,
    intensity: SeasonEffectIntensity = SeasonEffectIntensity.Normal
) {
    val context = LocalContext.current
    val animatorScale = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
    }
    if (animatorScale <= 0f) return

    val powerManager = remember(context) {
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val config = remember(season, isDarkTheme, intensity) {
        configFor(season, isDarkTheme, intensity)
    }

    val latestBottomInsetPx by rememberUpdatedState(
        WindowInsets.navigationBars.getBottom(density).toFloat()
    )
    val maxPileHeightPx = with(density) { 10.dp.toPx() }
    val windAmplitudePx = with(density) { 6.dp.toPx() }
    val topFadePx = with(density) { 32.dp.toPx() }
    val maxSettled = (config.count * 4).coerceAtMost(160)

    val petalPath = remember { buildPetalPath() }
    val leafPath = remember { buildLeafPath() }

    val particles = remember(season, isDarkTheme, intensity, density) {
        List(config.count) {
            val depth = Random.nextFloat()
            val speedDp = config.minSpeedDpPerSec +
                (0.25f + 0.75f * depth) * (config.maxSpeedDpPerSec - config.minSpeedDpPerSec)
            val sizeDp = config.minSizeDp + depth * (config.maxSizeDp - config.minSizeDp)
            val baseColor = config.palette.random()
            val depthAlpha = baseColor.alpha * (0.55f + 0.45f * depth)

            Particle(
                xFraction = Random.nextFloat(),
                yFraction = Random.nextFloat() * 0.9f,
                speedPxPerSec = with(density) { speedDp.dp.toPx() },
                swayAmplitudePx = with(density) { config.swayAmplitudeDp.dp.toPx() } *
                    (0.7f + 0.3f * depth),
                swayFrequencyHz = config.swayFrequencyHz * (0.8f + Random.nextFloat() * 0.4f),
                phase = Random.nextFloat() * (2f * PI.toFloat()),
                sizePx = with(density) { sizeDp.dp.toPx() },
                color = baseColor.copy(alpha = depthAlpha),
                shape = config.shape,
                upwardDrift = config.upwardDrift
            )
        }
    }

    val settledParticles = remember(season, isDarkTheme, intensity) {
        ArrayDeque<SettledParticle>()
    }
    val bucketHeights = remember(season, isDarkTheme, intensity) {
        FloatArray(DRIFT_BUCKETS)
    }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var simTimeSec by remember(season, intensity) { mutableFloatStateOf(0f) }

    LaunchedEffect(season, isDarkTheme, intensity, lifecycleOwner) {
        settledParticles.clear()
        bucketHeights.fill(0f)
        val twoPi = 2f * PI.toFloat()

        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastStepNanos = withFrameNanos { it }

            while (true) {
                withFrameNanos { nowNanos ->
                    val frameInterval = if (powerManager?.isPowerSaveMode == true) {
                        POWER_SAVE_FRAME_INTERVAL_NANOS
                    } else {
                        NORMAL_FRAME_INTERVAL_NANOS
                    }
                    val elapsedNanos = (nowNanos - lastStepNanos).coerceAtLeast(0L)
                    if (elapsedNanos < frameInterval) return@withFrameNanos

                    val dt = (elapsedNanos / 1_000_000_000f).coerceAtMost(0.08f)
                    lastStepNanos = nowNanos

                    val width = canvasSize.width.toFloat()
                    val height = canvasSize.height.toFloat()
                    val nextTime = simTimeSec + dt
                    val windOffsetPx = sin(nextTime * 0.18f) * windAmplitudePx

                    if (width > 0f && height > 0f) {
                        val floorY = (height - latestBottomInsetPx).coerceAtLeast(1f)

                        var idx = settledParticles.size - 1
                        while (idx >= 0) {
                            val settled = settledParticles[idx]
                            val prevRemaining = settled.lifetimeSec - settled.ageSec
                            settled.ageSec += dt
                            val newRemaining = settled.lifetimeSec - settled.ageSec

                            if (prevRemaining <= SETTLED_FADE_OUT_SEC) {
                                val fraction = (dt / SETTLED_FADE_OUT_SEC).coerceAtMost(1f)
                                reduceBucketHeights(bucketHeights, settled, fraction)
                            }

                            if (newRemaining <= 0f) {
                                settledParticles.removeAt(idx)
                            }
                            idx--
                        }

                        for (p in particles) {
                            val prevYPx = p.yFraction * height
                            val nextYPx = prevYPx + p.speedPxPerSec * dt * if (p.upwardDrift) -1f else 1f

                            if (p.upwardDrift) {
                                val wrapped = nextYPx / height
                                p.yFraction = if (wrapped < 0f) wrapped + 1f else wrapped
                            } else {
                                val swayWave = sin(twoPi * p.swayFrequencyHz * nextTime + p.phase)
                                val currentX = particleX(
                                    xFraction = p.xFraction,
                                    canvasWidth = width,
                                    swayWave = swayWave,
                                    swayAmplitudePx = p.swayAmplitudePx,
                                    windOffsetPx = windOffsetPx
                                )
                                val bucketIdx = ((currentX / width) * DRIFT_BUCKETS)
                                    .toInt()
                                    .coerceIn(0, DRIFT_BUCKETS - 1)
                                val surfaceY = (floorY - p.sizePx - bucketHeights[bucketIdx])
                                    .coerceAtLeast(p.sizePx)

                                if (nextYPx >= surfaceY) {
                                    if (config.collectsAtBottom) {
                                        val landedY = if (prevYPx <= surfaceY + p.sizePx) {
                                            surfaceY
                                        } else {
                                            nextYPx.coerceAtMost((floorY - p.sizePx).coerceAtLeast(0f))
                                        }
                                        val offsetFromFloorPx = (floorY - landedY).coerceAtLeast(0f)

                                        val currentPile = bucketHeights[bucketIdx]
                                        val addMain = (p.sizePx * 0.28f)
                                            .coerceAtMost((maxPileHeightPx - currentPile).coerceAtLeast(0f))
                                        bucketHeights[bucketIdx] =
                                            (currentPile + addMain).coerceAtMost(maxPileHeightPx)

                                        var leftAdd = 0f
                                        var rightAdd = 0f
                                        if (addMain > 0f) {
                                            val neighborMaxAdd = addMain * 0.4f
                                            if (bucketIdx > 0) {
                                                val prev = bucketHeights[bucketIdx - 1]
                                                leftAdd = neighborMaxAdd.coerceAtMost(
                                                    (maxPileHeightPx - prev).coerceAtLeast(0f)
                                                )
                                                bucketHeights[bucketIdx - 1] = prev + leftAdd
                                            }
                                            if (bucketIdx + 1 < DRIFT_BUCKETS) {
                                                val prev = bucketHeights[bucketIdx + 1]
                                                rightAdd = neighborMaxAdd.coerceAtMost(
                                                    (maxPileHeightPx - prev).coerceAtLeast(0f)
                                                )
                                                bucketHeights[bucketIdx + 1] = prev + rightAdd
                                            }
                                        }

                                        if (settledParticles.size >= maxSettled) {
                                            val evicted = settledParticles.removeFirst()
                                            reduceBucketHeights(bucketHeights, evicted, 1f)
                                        }

                                        settledParticles.addLast(
                                            SettledParticle(
                                                xFraction = (currentX / width).coerceIn(0f, 1f),
                                                offsetFromFloorPx = offsetFromFloorPx,
                                                sizePx = p.sizePx,
                                                color = p.color,
                                                shape = p.shape,
                                                rotationDeg = swayWave * 35f,
                                                bucketIndex = bucketIdx,
                                                pileContributionPx = addMain,
                                                leftPileContributionPx = leftAdd,
                                                rightPileContributionPx = rightAdd,
                                                lifetimeSec = SETTLED_MIN_LIFETIME_SEC +
                                                    Random.nextFloat() * SETTLED_MAX_EXTRA_LIFETIME_SEC
                                            )
                                        )
                                    }

                                    p.yFraction = (-p.sizePx * 2f) / height
                                    p.xFraction = Random.nextFloat()
                                } else {
                                    p.yFraction = nextYPx / height
                                }
                            }
                        }
                    }

                    simTimeSec = nextTime
                }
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
        val floorY = (canvasHeight - latestBottomInsetPx).coerceAtLeast(1f)
        val windOffsetPx = sin(t * 0.18f) * windAmplitudePx

        for (s in settledParticles) {
            val fadeAlpha = ((s.lifetimeSec - s.ageSec) / SETTLED_FADE_OUT_SEC).coerceIn(0f, 1f)
            if (fadeAlpha <= 0f) continue
            val settledX = s.xFraction * canvasWidth
            val settledY = (floorY - s.offsetFromFloorPx).coerceIn(0f, canvasHeight)

            drawParticle(
                shape = s.shape,
                color = s.color.copy(alpha = s.color.alpha * fadeAlpha),
                x = settledX,
                y = settledY,
                sizePx = s.sizePx,
                rotationDeg = s.rotationDeg,
                pulseAlpha = 1f,
                petalPath = petalPath,
                leafPath = leafPath
            )
        }

        for (p in particles) {
            val swayWave = sin(twoPi * p.swayFrequencyHz * t + p.phase)
            val x = particleX(
                xFraction = p.xFraction,
                canvasWidth = canvasWidth,
                swayWave = swayWave,
                swayAmplitudePx = p.swayAmplitudePx,
                windOffsetPx = if (p.upwardDrift) 0f else windOffsetPx
            )
            val y = p.yFraction * canvasHeight
            val edgeFade = if (!p.upwardDrift && y < topFadePx) {
                (y / topFadePx).coerceIn(0f, 1f)
            } else {
                1f
            }
            if (edgeFade <= 0f) continue

            val pulseAlpha = if (p.shape == ParticleShape.FIREFLY) {
                0.4f + 0.6f * ((sin(twoPi * 0.7f * t + p.phase) + 1f) * 0.5f)
            } else {
                1f
            }

            drawParticle(
                shape = p.shape,
                color = p.color.copy(alpha = p.color.alpha * edgeFade),
                x = x,
                y = y,
                sizePx = p.sizePx,
                rotationDeg = swayWave * 35f,
                pulseAlpha = pulseAlpha,
                petalPath = petalPath,
                leafPath = leafPath
            )
        }
    }
}

private fun particleX(
    xFraction: Float,
    canvasWidth: Float,
    swayWave: Float,
    swayAmplitudePx: Float,
    windOffsetPx: Float
): Float = positiveModulo(
    xFraction * canvasWidth + swayWave * swayAmplitudePx + windOffsetPx,
    canvasWidth
)

private fun DrawScope.drawParticle(
    shape: ParticleShape,
    color: Color,
    x: Float,
    y: Float,
    sizePx: Float,
    rotationDeg: Float,
    pulseAlpha: Float,
    petalPath: Path,
    leafPath: Path
) {
    when (shape) {
        ParticleShape.SNOWFLAKE -> {
            drawCircle(
                color = color.copy(alpha = color.alpha * 0.28f),
                radius = sizePx * 1.75f,
                center = Offset(x, y)
            )
            drawCircle(
                color = color,
                radius = sizePx,
                center = Offset(x, y)
            )
        }

        ParticleShape.PETAL -> {
            withTransform({
                translate(left = x, top = y)
                rotate(degrees = rotationDeg, pivot = Offset.Zero)
                scale(scaleX = sizePx, scaleY = sizePx, pivot = Offset.Zero)
            }) {
                drawPath(path = petalPath, color = color)
            }
        }

        ParticleShape.LEAF -> {
            withTransform({
                translate(left = x, top = y)
                rotate(degrees = rotationDeg, pivot = Offset.Zero)
                scale(scaleX = sizePx, scaleY = sizePx, pivot = Offset.Zero)
            }) {
                drawPath(path = leafPath, color = color)
            }
        }

        ParticleShape.FIREFLY -> {
            drawCircle(
                color = color.copy(alpha = color.alpha * pulseAlpha * 0.25f),
                radius = sizePx * 2.3f,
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

private fun reduceBucketHeights(
    bucketHeights: FloatArray,
    settled: SettledParticle,
    fraction: Float
) {
    val idx = settled.bucketIndex
    if (settled.pileContributionPx > 0f) {
        bucketHeights[idx] = (bucketHeights[idx] - settled.pileContributionPx * fraction)
            .coerceAtLeast(0f)
    }
    if (idx > 0 && settled.leftPileContributionPx > 0f) {
        bucketHeights[idx - 1] =
            (bucketHeights[idx - 1] - settled.leftPileContributionPx * fraction).coerceAtLeast(0f)
    }
    if (idx + 1 < bucketHeights.size && settled.rightPileContributionPx > 0f) {
        bucketHeights[idx + 1] =
            (bucketHeights[idx + 1] - settled.rightPileContributionPx * fraction).coerceAtLeast(0f)
    }
}

private fun positiveModulo(value: Float, modulus: Float): Float =
    ((value % modulus) + modulus) % modulus
