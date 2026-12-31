package it.fast4x.riplay.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.enums.SortOrder
import it.fast4x.riplay.i18n.ds
import it.fast4x.riplay.styling.DesktopMotion
import it.fast4x.riplay.ui.theme.RiPlayText

/**
 * Barra dei controlli di ordinamento/filtro, ispirata alla ControlBar di
 * Android: contenitore con superficie e bordo leggeri che raggruppa i chip
 * (es. ordinamento). Tenuta separata dalla barra azioni/selezione.
 */
@Composable
fun DesktopControlBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(RiPlayText.copy(alpha = 0.05f))
            .border(0.5.dp, RiPlayText.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        content = content
    )
}

/**
 * Azione leggera (icona + etichetta) usata nella barra azioni e nella barra
 * di selezione: niente sfondo pieno, così non compete con i chip di
 * ordinamento.
 */
@Composable
fun DesktopActionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    accent: Color = RiPlayText.copy(alpha = 0.72f),
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tint = if (enabled) accent else accent.copy(alpha = 0.35f)
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val scale = rememberDesktopPressScale(
        interactionSource = interactionSource,
        enabled = enabled,
        hoverScale = 1.02f,
        pressedScale = 0.95f
    )
    val background by animateColorAsState(
        targetValue = when {
            !enabled -> Color.Transparent
            pressed -> accent.copy(alpha = 0.16f)
            hovered -> accent.copy(alpha = 0.08f)
            else -> Color.Transparent
        },
        animationSpec = DesktopMotion.enterTween<Color>(durationMillis = DesktopMotion.quick),
        label = "desktopActionButtonBg"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .desktopScale(scale)
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 9.dp, vertical = 7.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/** Spunta di riga per la modalita' selezione multipla. */
@Composable
fun SelectionCheck(
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onToggle,
        modifier = modifier.size(34.dp)
    ) {
        Icon(
            imageVector = if (checked) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (checked) RiPlayAccent else RiPlayText.copy(alpha = 0.4f),
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Barra della selezione multipla: contenitore accentato che sostituisce la
 * barra azioni quando la selezione e' attiva. Raggruppa conteggio,
 * seleziona/deseleziona tutto, aggiungi a playlist e chiusura.
 */
@Composable
fun SelectionToolbar(
    selectedCount: Int,
    totalCount: Int,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(RiPlayAccent.copy(alpha = 0.10f))
            .border(0.5.dp, RiPlayAccent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = ds("local.selected_count", "n" to selectedCount),
            color = RiPlayAccent,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.width(8.dp))
        DesktopActionButton(
            icon = Icons.Filled.SelectAll,
            label = ds("local.select_all"),
            enabled = totalCount > 0 && selectedCount < totalCount,
            accent = RiPlayAccent
        ) { onSelectAll() }
        DesktopActionButton(
            icon = Icons.Filled.Clear,
            label = ds("local.deselect_all"),
            enabled = selectedCount > 0,
            accent = RiPlayAccent
        ) { onDeselectAll() }
        DesktopActionButton(
            icon = Icons.Filled.PlaylistAdd,
            label = ds("action.add_to_playlist"),
            enabled = selectedCount > 0,
            accent = RiPlayAccent
        ) { onAddToPlaylist() }
        DesktopActionButton(
            icon = Icons.Filled.Close,
            label = ds("selection.done"),
            accent = RiPlayText.copy(alpha = 0.65f)
        ) { onDone() }
    }
}


/**
 * Chip di ordinamento in stile ControlChip Android: icona + criterio corrente
 * (apre il menu dei criteri) e freccia separata che inverte la direzione
 * Ascending/Descending. Pensato per stare dentro [DesktopControlBar].
 */
@Composable
fun <T> DesktopSortControl(
    selected: T,
    options: List<Pair<T, String>>,
    sortOrder: SortOrder,
    onSelect: (T) -> Unit,
    onToggleOrder: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selected }?.second.orEmpty()
    val rotation by animateFloatAsState(
        targetValue = if (sortOrder == SortOrder.Ascending) 0f else 180f,
        label = "sort-order-rotation"
    )
    val sortInteraction = remember { MutableInteractionSource() }
    val sortHovered by sortInteraction.collectIsHoveredAsState()
    val sortPressed by sortInteraction.collectIsPressedAsState()
    val sortScale = rememberDesktopPressScale(
        interactionSource = sortInteraction,
        hoverScale = 1.02f,
        pressedScale = 0.96f
    )
    val sortBackground by animateColorAsState(
        targetValue = when {
            sortPressed -> RiPlayText.copy(alpha = 0.12f)
            sortHovered -> RiPlayText.copy(alpha = 0.07f)
            else -> Color.Transparent
        },
        animationSpec = DesktopMotion.enterTween<Color>(durationMillis = DesktopMotion.quick),
        label = "desktopSortChipBg"
    )
    val toggleInteraction = remember { MutableInteractionSource() }
    val toggleHovered by toggleInteraction.collectIsHoveredAsState()
    val togglePressed by toggleInteraction.collectIsPressedAsState()
    val toggleScale = rememberDesktopPressScale(
        interactionSource = toggleInteraction,
        hoverScale = 1.10f,
        pressedScale = 0.88f
    )
    val toggleBackground by animateColorAsState(
        targetValue = when {
            togglePressed -> RiPlayText.copy(alpha = 0.14f)
            toggleHovered -> RiPlayText.copy(alpha = 0.08f)
            else -> Color.Transparent
        },
        animationSpec = DesktopMotion.enterTween<Color>(durationMillis = DesktopMotion.quick),
        label = "desktopSortToggleBg"
    )

    Box(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .height(34.dp)
                .clip(RoundedCornerShape(10.dp))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(34.dp)
                    .desktopScale(sortScale)
                    .clip(RoundedCornerShape(10.dp))
                    .background(sortBackground)
                    .hoverable(sortInteraction)
                    .clickable(
                        interactionSource = sortInteraction,
                        indication = LocalIndication.current
                    ) { expanded = true }
                    .padding(horizontal = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Sort,
                    contentDescription = null,
                    tint = RiPlayText.copy(alpha = 0.6f),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = selectedLabel,
                    color = RiPlayText.copy(alpha = 0.75f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .height(34.dp)
                    .desktopScale(toggleScale)
                    .clip(RoundedCornerShape(8.dp))
                    .background(toggleBackground)
                    .hoverable(toggleInteraction)
                    .clickable(
                        interactionSource = toggleInteraction,
                        indication = LocalIndication.current,
                        onClick = onToggleOrder
                    )
                    .padding(horizontal = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.ArrowUpward,
                    contentDescription = ds("sort.toggle_order"),
                    tint = RiPlayText.copy(alpha = 0.7f),
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer { rotationZ = rotation }
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (value, label) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable {
                            expanded = false
                            onSelect(value)
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    if (value == selected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = RiPlayAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                    } else {
                        Spacer(Modifier.width(26.dp))
                    }
                    Text(
                        text = label,
                        color = RiPlayText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}


/**
 * Barra azioni neutra (stile HeaderActionsBar Android): contenitore con
 * superficie e bordo leggeri, separato dalla ControlBar e sostituito dalla
 * [SelectionToolbar] accentata quando la selezione e' attiva.
 */
@Composable
fun DesktopActionBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(RiPlayText.copy(alpha = 0.04f))
            .border(0.5.dp, RiPlayText.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp),
        content = content
    )
}

/**
 * Pill di azione per la barra azioni: [primary] = azione principale accentata
 * (sfondo accent leggero + testo/icona accent), altrimenti azione secondaria
 * neutra (sfondo leggero + testo normale).
 */
@Composable
fun DesktopActionPill(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    primary: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val contentColor = if (primary) RiPlayAccent else RiPlayText.copy(alpha = 0.8f)
    val background = if (primary) {
        RiPlayAccent.copy(alpha = if (enabled) 0.14f else 0.06f)
    } else {
        RiPlayText.copy(alpha = if (enabled) 0.08f else 0.04f)
    }
    val tint = if (enabled) contentColor else contentColor.copy(alpha = 0.35f)
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val scale = rememberDesktopPressScale(
        interactionSource = interactionSource,
        enabled = enabled,
        hoverScale = 1.03f,
        pressedScale = 0.95f
    )
    val animatedBackground by animateColorAsState(
        targetValue = when {
            !enabled -> background
            pressed -> contentColor.copy(alpha = if (primary) 0.24f else 0.16f)
            hovered -> contentColor.copy(alpha = if (primary) 0.20f else 0.13f)
            else -> background
        },
        animationSpec = DesktopMotion.enterTween<Color>(durationMillis = DesktopMotion.quick),
        label = "desktopActionPillBg"
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .desktopScale(scale)
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(animatedBackground)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

