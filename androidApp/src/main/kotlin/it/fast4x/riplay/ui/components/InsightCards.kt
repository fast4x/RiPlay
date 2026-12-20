package it.fast4x.riplay.ui.components

import it.fast4x.riplay.ui.components.atelier.AtelierType

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.R
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.thumbnailShape

/** Una metrica compatta da mostrare nelle card di sintesi (valore sopra, label sotto). */
data class SummaryMetric(val value: String, val label: String)

/**
 * Card di sintesi condivisa da Statistiche e Cronologia: filo di luce in alto,
 * titolo + sottotitolo, valore principale opzionale, contenuto accessorio a
 * destra e una riga di metriche. Stesso linguaggio visivo in tutta l'app.
 */
@Composable
fun SummaryMetricsCard(
    title: String,
    subtitle: String?,
    metrics: List<SummaryMetric>,
    modifier: Modifier = Modifier,
    headline: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = colorPalette()
    val accent = palette.accent

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = thumbnailShape(),
        colors = CardDefaults.cardColors(containerColor = palette.background1),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Filo di luce in alto: dà profondità senza shader o animazioni.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(accent, accent.copy(alpha = 0.15f), Color.Transparent)
                        )
                    )
            )

            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = AtelierType.section.copy(color = colorPalette().text),
                            color = palette.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
                    trailing?.invoke()
                }

                headline?.let {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = it,
                        style = TextStyle(
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.text,
                            letterSpacing = (-0.5).sp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (metrics.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        metrics.forEach { metric ->
                            SummaryMetricTile(
                                value = metric.value,
                                label = metric.label,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SummaryMetricTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val palette = colorPalette()
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.background2.copy(alpha = 0.55f))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = AtelierType.cardTitle.copy(color = colorPalette().text),
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = AtelierType.caption.copy(color = colorPalette().text),
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Variazione percentuale rispetto al periodo precedente. */
@Composable
fun SummaryDeltaChip(delta: Int, label: String) {
    val palette = colorPalette()
    val positive = delta >= 0
    val tint = if (positive) palette.blue else palette.red
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = if (positive) "▲" else "▼",
            style = AtelierType.caption.copy(color = colorPalette().text),
            color = tint,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = if (positive) "+$delta%" else "$delta%",
            style = AtelierType.cardTitle.copy(color = colorPalette().text),
            color = tint,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = AtelierType.caption.copy(color = colorPalette().text),
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Card informativa (vuoto / errore) con icona, testo e azione opzionale. */
@Composable
fun InfoMessageCard(
    iconId: Int,
    title: String,
    description: String?,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val palette = colorPalette()
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = thumbnailShape(),
        colors = CardDefaults.cardColors(containerColor = palette.background1),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                painter = painterResource(iconId),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(32.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = AtelierType.section.copy(color = colorPalette().text),
                color = palette.text,
                textAlign = TextAlign.Center,
            )
            description?.let {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = it,
                    style = AtelierType.body.copy(color = colorPalette().text),
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(text = actionLabel, color = palette.accent)
                }
            }
        }
    }
}

/** Durata leggibile (es. "3 h 12 min") localizzata. */
@Composable
fun listeningDurationLabel(millis: Long): String {
    val safe = if (millis < 0L) 0L else millis
    val totalMinutes = safe / 60_000L
    val days = totalMinutes / (60 * 24)
    val hours = (totalMinutes / 60) % 24
    val minutes = totalMinutes % 60
    val seconds = (safe / 1000L) % 60

    return when {
        days > 0 -> stringResource(R.string.statistics_duration_days_hours, days.toInt(), hours.toInt())
        hours > 0 -> stringResource(R.string.statistics_duration_hours_minutes, hours.toInt(), minutes.toInt())
        minutes > 0 -> stringResource(R.string.statistics_duration_minutes, minutes.toInt())
        else -> stringResource(R.string.statistics_duration_minutes_seconds, 0, seconds.toInt())
    }
}
