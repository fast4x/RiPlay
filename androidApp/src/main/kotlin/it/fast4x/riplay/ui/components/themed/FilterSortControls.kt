package it.fast4x.riplay.ui.components.themed

import it.fast4x.riplay.ui.components.atelier.AtelierType
import it.fast4x.riplay.ui.components.atelier.atelierShapes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import it.fast4x.riplay.utils.drawCircle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.ui.styling.Motion
import it.fast4x.riplay.utils.colorPalette

/** Voce del menu [ChoiceMenu]: valore + etichetta + icona. */
data class ChoiceOption<T>(val value: T, val label: String, val iconId: Int)

/**
 * Superficie della control bar (filtro + ordinamento), identica alla variante
 * docked di `HeaderActionsBar`: stesso sfondo, bordo e arrotondamento, così le
 * due barre di ogni Home risultano visivamente coerenti.
 */
@Composable
fun ControlBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(atelierShapes().card))
            .background(colorPalette().background1)
            .border(1.dp, colorPalette().text.copy(alpha = 0.08f), RoundedCornerShape(atelierShapes().card))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        content = content
    )
}

/**
 * Chip compatto e uniforme (altezza fissa 36dp) usato nelle control bar di
 * HomeSongs / HomeArtists / HomeAlbums / HomePlaylists sia per il filtro che
 * per l'ordinamento. Tap sull'intero chip = [onClick]; [trailing] opzionale
 * (es. freccia asc/desc) gestisce un proprio click senza attivare [onClick].
 *
 * Lo sfondo è lasciato trasparente: il contenitore è [ControlBar].
 */
@Composable
fun ControlChip(
    iconId: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val palette = colorPalette()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = Motion.smoothSpring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "controlChipScale"
    )
    val chipBackground by animateColorAsState(
        targetValue = if (pressed) palette.text.copy(alpha = 0.12f) else Color.Transparent,
        animationSpec = Motion.enterTween<Color>(durationMillis = Motion.quick),
        label = "controlChipBg"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(36.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(atelierShapes().artworkSmall))
            .background(chipBackground, RoundedCornerShape(atelierShapes().artworkSmall))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(horizontal = 8.dp)
    ) {
        Icon(
            painter = painterResource(iconId),
            contentDescription = null,
            tint = colorPalette().textSecondary,
            modifier = Modifier
                .size(18.dp)
                .padding(end = 6.dp)
        )
        Text(
            text = label,
            style = AtelierType.label,
            color = colorPalette().textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(end = 4.dp)
        )
        trailing?.invoke()
    }
}

/**
 * Menu di scelta semplice (solo testo) per i filtri per tipo/origine.
 * Stile coerente con [EnumsMenu] ma senza icone, così da accettare coppie
 * (valore -> etichetta) già pronte (es. `buttonsList`).
 */
@Composable
fun <T> ChoiceMenu(
    title: String,
    selected: T,
    options: List<ChoiceOption<T>>,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
) {
    val colorPalette = colorPalette()
    Column(
        modifier = Modifier
            .padding(all = 10.dp)
            .background(color = colorPalette.background1, shape = RoundedCornerShape(8.dp))
            .padding(vertical = 16.dp)
    ) {
        BasicText(
            text = title,
            style = AtelierType.cardTitle.copy(color = colorPalette().text),
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 24.dp)
        )
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            options.forEach { option ->
                val isSelected = option.value == selected
                val rowInteraction = remember { MutableInteractionSource() }
                val rowPressed by rowInteraction.collectIsPressedAsState()
                val rowScale by animateFloatAsState(
                    targetValue = if (rowPressed) 0.985f else 1f,
                    animationSpec = Motion.smoothSpring(
                        dampingRatio = 0.7f,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "choiceRowScale"
                )
                val rowBackground by animateColorAsState(
                    targetValue = if (rowPressed) colorPalette.text.copy(alpha = 0.10f)
                    else Color.Transparent,
                    animationSpec = Motion.enterTween<Color>(durationMillis = Motion.quick),
                    label = "choiceRowBg"
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = rowScale
                            scaleY = rowScale
                        }
                        .clip(RoundedCornerShape(10.dp))
                        .background(rowBackground, RoundedCornerShape(10.dp))
                        .clickable(
                            interactionSource = rowInteraction,
                            indication = LocalIndication.current
                        ) {
                            onDismiss()
                            onSelect(option.value)
                        }
                        .padding(vertical = 12.dp, horizontal = 24.dp)
                        .fillMaxWidth()
                ) {
                    // Indicatore di selezione (pallino), coerente con EnumsMenu
                    if (isSelected) {
                        Canvas(
                            modifier = Modifier
                                .size(18.dp)
                                .background(color = colorPalette.accent, shape = CircleShape)
                        ) {
                            drawCircle(
                                color = colorPalette.onAccent,
                                radius = 4.dp.toPx(),
                                center = size.center,
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.4f),
                                    blurRadius = 4.dp.toPx(),
                                    offset = Offset(x = 0f, y = 1.dp.toPx())
                                )
                            )
                        }
                    } else {
                        Spacer(
                            modifier = Modifier
                                .size(18.dp)
                                .border(width = 1.dp, color = colorPalette.textDisabled, shape = CircleShape)
                        )
                    }
                    Icon(
                        painter = painterResource(option.iconId),
                        contentDescription = null,
                        tint = if (isSelected) colorPalette.accent else colorPalette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    BasicText(
                        text = option.label,
                        style = AtelierType.body.copy(color = colorPalette().text).copy(
                            color = if (isSelected) colorPalette.accent else colorPalette.text
                        )
                    )
                }
            }
        }
    }
}
