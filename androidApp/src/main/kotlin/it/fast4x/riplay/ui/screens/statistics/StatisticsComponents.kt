package it.fast4x.riplay.ui.screens.statistics

import it.fast4x.riplay.ui.components.atelier.AtelierType

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.R
import it.fast4x.riplay.ui.components.InfoMessageCard
import it.fast4x.riplay.ui.components.SummaryDeltaChip
import it.fast4x.riplay.ui.components.SummaryMetric
import it.fast4x.riplay.ui.components.SummaryMetricsCard
import it.fast4x.riplay.ui.components.listeningDurationLabel
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.thumbnailShape

/** Durata leggibile (es. "3 h 12 min") localizzata. */
@Composable
fun statisticsDurationLabel(millis: Long): String = listeningDurationLabel(millis)

/**
 * Card di riepilogo del periodo: tempo totale, ascolti, brani/artisti/album
 * distinti e confronto percentuale con il periodo precedente.
 */
@Composable
fun StatisticsSummaryCard(
    title: String,
    periodLabel: String,
    totalsLabel: String,
    totalPlays: Int,
    songs: Int,
    artists: Int,
    albums: Int,
    deltaPercent: Int?,
    deltaLabel: String,
    showListeningTime: Boolean,
    modifier: Modifier = Modifier,
) {
    val delta = deltaPercent
    SummaryMetricsCard(
        title = title,
        subtitle = periodLabel,
        headline = if (showListeningTime) totalsLabel else null,
        metrics = listOf(
            SummaryMetric(totalPlays.toString(), stringResource(R.string.statistics_plays)),
            SummaryMetric(songs.toString(), stringResource(R.string.songs)),
            SummaryMetric(artists.toString(), stringResource(R.string.artists)),
            SummaryMetric(albums.toString(), stringResource(R.string.albums)),
        ),
        modifier = modifier,
        trailing = delta?.let { value ->
            { SummaryDeltaChip(delta = value, label = deltaLabel) }
        },
    )
}

/**
 * Grafico a barre dell'attività di ascolto.
 *
 * Le barre crescono con un'animazione breve (nessuna animazione continua) e il
 * periodo corrente è evidenziato con l'accento. Con molti punti le etichette
 * vengono diradate automaticamente per non accavallarsi.
 */
@Composable
fun StatisticsChartCard(
    title: String,
    subtitle: String?,
    points: List<StatisticsChartPoint>,
    modifier: Modifier = Modifier,
    labelStep: Int = 0,
    peakLabel: String? = null,
) {
    val palette = colorPalette()
    val accent = palette.accent
    val maxPlayTime = points.maxOfOrNull { it.playTime } ?: 0L
    val barSpacing = if (points.size > 20) 1.dp else 3.dp

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = thumbnailShape(),
        colors = CardDefaults.cardColors(containerColor = palette.background1),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = AtelierType.cardTitle.copy(color = colorPalette().text),
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                subtitle?.let {
                    Text(
                        text = it,
                        style = AtelierType.body.copy(color = colorPalette().text),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
                horizontalArrangement = Arrangement.spacedBy(barSpacing),
            ) {
                points.forEach { point ->
                    val target = if (maxPlayTime <= 0L) 0f
                    else (point.playTime.toFloat() / maxPlayTime.toFloat()).coerceIn(0f, 1f)
                    // Un valore piccolo (es. 1 minuto su un massimo di un'ora) è lo
                    // 0.6% di 110 dp: meno di un pixel, quindi sembrava zero. Con
                    // un minimo del 4% ogni valore presente resta visibile.
                    val fraction by animateFloatAsState(
                        targetValue = if (point.playTime > 0L) {
                            target.coerceAtLeast(MIN_BAR_FRACTION)
                        } else 0f,
                        animationSpec = tween(durationMillis = 450),
                        label = "statisticsBar",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(palette.background3.copy(alpha = 0.6f))
                                .align(Alignment.BottomCenter)
                        )
                        if (fraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(fraction)
                                    .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                    .background(
                                        if (point.isCurrent) accent
                                        else accent.copy(alpha = 0.55f)
                                    )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(barSpacing),
            ) {
                points.forEachIndexed { index, point ->
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (showChartLabel(index, points.size, labelStep)) {
                            Text(
                                text = point.label,
                                style = AtelierType.caption.copy(color = colorPalette().text),
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Clip,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            peakLabel?.let {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = it,
                    style = AtelierType.body.copy(color = colorPalette().text),
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Altezza minima (frazione di 110 dp) per rendere visibile una barra non nulla. */
private const val MIN_BAR_FRACTION = 0.04f

private fun showChartLabel(index: Int, size: Int, labelStep: Int): Boolean {
    if (size <= 0) return false
    return when {
        labelStep > 0 -> index % labelStep == 0
        size <= 8 -> true
        size <= 16 -> index % 2 == 0
        else -> {
            val step = (size / 6).coerceAtLeast(1)
            index == 0 || index == size - 1 || index % step == 0
        }
    }
}

@Composable
fun StatisticsSectionHeader(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
) {
    val palette = colorPalette()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = AtelierType.cardTitle.copy(color = colorPalette().text),
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        subtitle?.let {
            Text(
                text = it,
                style = AtelierType.body.copy(color = colorPalette().text),
                color = palette.textSecondary,
                maxLines = 1,
            )
        }
    }
}

/**
 * Riga di classifica: posizione, copertina, titolo, barra di condivisione sul
 * primo classificato e metrica principale/secondaria (tempo e numero di ascolti).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StatisticsRankRow(
    rank: Int,
    title: String,
    subtitle: String?,
    primaryMetric: String,
    secondaryMetric: String?,
    progress: Float,
    thumbnail: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
) {
    val palette = colorPalette()
    val rankColor = if (rank <= 3) palette.accent else palette.textSecondary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = rank.toString(),
            style = AtelierType.cardTitle.copy(color = colorPalette().text),
            color = rankColor,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(24.dp),
        )

        Spacer(modifier = Modifier.width(12.dp))

        Box(modifier = Modifier.size(52.dp)) {
            thumbnail()
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AtelierType.cardTitle.copy(color = colorPalette().text),
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            subtitle?.takeIf { it.isNotBlank() }?.let {
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = it,
                    style = AtelierType.caption.copy(color = colorPalette().text),
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            StatisticsShareBar(fraction = progress)
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = primaryMetric,
                style = AtelierType.cardTitle.copy(color = colorPalette().text),
                color = palette.text,
                maxLines = 1,
            )
            secondaryMetric?.let {
                Text(
                    text = it,
                    style = AtelierType.caption.copy(color = colorPalette().text),
                    color = palette.textSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun StatisticsShareBar(fraction: Float) {
    val palette = colorPalette()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(CircleShape)
            .background(palette.background3.copy(alpha = 0.5f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(CircleShape)
                .background(palette.accent.copy(alpha = 0.85f))
        )
    }
}

@Composable
fun StatisticsMessageCard(
    iconId: Int,
    title: String,
    description: String?,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    InfoMessageCard(
        iconId = iconId,
        title = title,
        description = description,
        modifier = modifier,
        actionLabel = actionLabel,
        onAction = onAction,
    )
}

@Composable
fun StatisticsLoadingBar(visible: Boolean, modifier: Modifier = Modifier) {
    if (visible) {
        LinearProgressIndicator(
            modifier = modifier.fillMaxWidth(),
            color = colorPalette().accent,
            trackColor = colorPalette().background3,
        )
    }
}

/**
 * Ciambella della quota di ascolto: prime voci del periodo + fascia "altri".
 *
 * Le fette riportano sempre la percentuale scritta (una torta senza numeri è
 * illeggibile e l'occhio sottostima gli angoli) e i colori derivano dall'accento
 * del tema, quindi restano coerenti con ogni palette chiaro/scuro.
 */
@Composable
fun StatisticsShareCard(
    title: String,
    summary: String,
    slices: List<StatisticsShareSlice>,
    centerValue: String,
    centerLabel: String,
    modifier: Modifier = Modifier,
) {
    val palette = colorPalette()
    val colors = remember(slices, palette.accent, palette.text) {
        statisticsShareColors(palette.accent, palette.text, slices.size)
    }

    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val progress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 600),
        label = "statisticsShareSweep",
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = thumbnailShape(),
        colors = CardDefaults.cardColors(containerColor = palette.background1),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = AtelierType.cardTitle.copy(color = colorPalette().text),
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = summary,
                    style = AtelierType.body.copy(color = colorPalette().text),
                    color = palette.textSecondary,
                    maxLines = 1,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(132.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 16.dp.toPx()
                        val diameter = (minOf(size.width, size.height) - strokeWidth)
                            .coerceAtLeast(0f)
                        val topLeft = Offset(
                            x = (size.width - diameter) / 2f,
                            y = (size.height - diameter) / 2f,
                        )
                        val arcSize = Size(diameter, diameter)
                        val total = slices.sumOf { it.playTime }.coerceAtLeast(1L)
                        val gap = if (slices.size > 1) 2.5f else 0f

                        var startAngle = -90f
                        slices.forEachIndexed { index, slice ->
                            val sweepFull = 360f * (slice.playTime.toFloat() / total.toFloat())
                            val sweep = (sweepFull * progress - gap).coerceAtLeast(0f)
                            if (sweep > 0f) {
                                drawArc(
                                    color = colors.getOrElse(index) { palette.background3 },
                                    startAngle = startAngle + gap / 2f,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                                )
                            }
                            startAngle += sweepFull * progress
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = centerValue,
                            style = AtelierType.section.copy(color = colorPalette().text),
                            color = palette.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = centerLabel,
                            style = AtelierType.caption.copy(color = colorPalette().text),
                            color = palette.textSecondary,
                            maxLines = 1,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    slices.forEachIndexed { index, slice ->
                        StatisticsShareLegendRow(
                            color = colors.getOrElse(index) { palette.background3 },
                            label = slice.label,
                            percent = slice.percent,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatisticsShareLegendRow(color: Color, label: String, percent: Int) {
    val palette = colorPalette()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = AtelierType.body.copy(color = colorPalette().text),
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "$percent%",
            style = AtelierType.cardTitle.copy(color = colorPalette().text),
            color = palette.textSecondary,
            maxLines = 1,
        )
    }
}

/** Sfumature deterministiche dell'accento: nessun colore casuale tra le fette. */
private fun statisticsShareColors(accent: Color, text: Color, count: Int): List<Color> {
    if (count <= 0) return emptyList()
    val steps = listOf(0f, 0.42f, 0.20f, 0.62f, 0.32f, 0.78f)
    return List(count) { index ->
        val base = lerp(accent, text, steps[index % steps.size])
        if (index >= steps.size) base.copy(alpha = 0.72f) else base
    }
}
