package it.fast4x.riplay.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.ui.theme.RiPlayText

/**
 * BLOCCO SEGNAPOSTO con effetto "respiro" per gli stati di caricamento:
 * sostituisce il vecchio loader circolare nelle liste (piu' professionale,
 * da app desktop moderna). Il colore segue il tema (RiPlayText attenuato).
 */
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(8.dp)
) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.07f,
        targetValue = 0.16f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
        label = "skeleton-alpha"
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(RiPlayText.copy(alpha = alpha))
    )
}

/**
 * Lista segnaposto di righe brano (miniatura quadrata + due righe di testo).
 */
@Composable
fun SkeletonList(
    rows: Int = 8,
    modifier: Modifier = Modifier,
    thumbnailSize: Dp = 50.dp
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        repeat(rows) { index ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkeletonBox(modifier = Modifier.size(thumbnailSize))
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    SkeletonBox(
                        modifier = Modifier
                            .fillMaxWidth(if (index % 2 == 0) 0.62f else 0.48f)
                            .height(13.dp),
                        shape = RoundedCornerShape(4.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    SkeletonBox(
                        modifier = Modifier
                            .fillMaxWidth(0.34f)
                            .height(10.dp),
                        shape = RoundedCornerShape(4.dp)
                    )
                }
            }
        }
    }
}

/**
 * Scheletro della Home online durante il primo caricamento: titolo di
 * sezione + fila di card (cover + didascalia).
 */
@Composable
fun HomeSkeleton(modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        repeat(2) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SkeletonBox(
                    modifier = Modifier
                        .width(140.dp)
                        .height(16.dp),
                    shape = RoundedCornerShape(5.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(4) { col ->
                        Column(modifier = Modifier.width(130.dp)) {
                            SkeletonBox(
                                modifier = Modifier.size(130.dp),
                                shape = RoundedCornerShape(10.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            SkeletonBox(
                                modifier = Modifier
                                    .fillMaxWidth(if (col % 2 == 0) 0.85f else 0.65f)
                                    .height(11.dp),
                                shape = RoundedCornerShape(4.dp)
                            )
                            Spacer(Modifier.height(6.dp))
                            SkeletonBox(
                                modifier = Modifier
                                    .fillMaxWidth(0.45f)
                                    .height(9.dp),
                                shape = RoundedCornerShape(4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * STATO VUOTO centrato (icona + titolo + sottotitolo): usato quando una
 * ricerca non produce risultati o una lista e' ancora vuota.
 */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 36.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = RiPlayText.copy(alpha = 0.22f),
            modifier = Modifier
                .size(46.dp)
                .alpha(0.9f)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            color = RiPlayText.copy(alpha = 0.75f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = subtitle,
                color = RiPlayText.copy(alpha = 0.45f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
