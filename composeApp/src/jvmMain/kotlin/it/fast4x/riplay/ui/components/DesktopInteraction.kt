package it.fast4x.riplay.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import it.fast4x.riplay.styling.DesktopMotion
import it.fast4x.riplay.ui.theme.RiPlayText

/**
 * Scala fisica per i controlli desktop: cresce leggermente in hover e si
 * "abbassa" alla pressione, con una molla reattiva e interrompibile.
 * Va combinata con `hoverable(interactionSource)` e
 * `clickable(interactionSource = interactionSource, ...)`.
 */
@Composable
fun rememberDesktopPressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    hoverScale: Float = 1.03f,
    pressedScale: Float = 0.95f,
    stiffness: Float = 420f,
    dampingRatio: Float = 0.72f
): Float {
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            !enabled -> 1f
            pressed -> pressedScale
            hovered -> hoverScale
            else -> 1f
        },
        animationSpec = DesktopMotion.smoothSpring(
            dampingRatio = dampingRatio,
            stiffness = stiffness
        ),
        label = "desktopPressScale"
    )
    return scale
}

fun Modifier.desktopScale(scale: Float): Modifier = graphicsLayer {
    scaleX = scale
    scaleY = scale
}

/**
 * Evidenziazione hover per righe/card delle liste desktop: sfondo animato e
 * micro-scala, senza interferire con il clickable del chiamante (usa un
 * interactionSource solo per l'hover).
 */
/**
 * TextButton desktop per dialoghi/menu: hover e pressione con molla, sfondo
 * animato e ripple. Stessa API essenziale di `TextButton` Material.
 */
@Composable
fun DesktopTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val scale = rememberDesktopPressScale(
        interactionSource = interactionSource,
        enabled = enabled,
        hoverScale = 1.03f,
        pressedScale = 0.95f
    )
    val background by animateColorAsState(
        targetValue = when {
            !enabled -> Color.Transparent
            pressed -> Color.White.copy(alpha = 0.12f)
            hovered -> Color.White.copy(alpha = 0.07f)
            else -> Color.Transparent
        },
        animationSpec = DesktopMotion.enterTween<Color>(durationMillis = DesktopMotion.quick),
        label = "desktopTextButtonBg"
    )
    Row(
        horizontalArrangement = Arrangement.Center,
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
            .padding(horizontal = 12.dp, vertical = 8.dp),
        content = content
    )
}

@Composable
fun Modifier.desktopListItemHover(
    shape: Shape = RoundedCornerShape(12.dp),
    hoverColor: Color = RiPlayText.copy(alpha = 0.06f),
    hoverScale: Float = 1.01f
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = if (hovered) hoverScale else 1f,
        animationSpec = DesktopMotion.smoothSpring(dampingRatio = 0.8f, stiffness = 420f),
        label = "listItemHoverScale"
    )
    val background by animateColorAsState(
        targetValue = if (hovered) hoverColor else Color.Transparent,
        animationSpec = DesktopMotion.enterTween<Color>(durationMillis = DesktopMotion.quick),
        label = "listItemHoverBg"
    )
    return this
        .desktopScale(scale)
        .clip(shape)
        .background(background)
        .hoverable(interactionSource)
}

/**
 * IconButton desktop con feedback hover/pressione: scala elastica, sfondo
 * circolare animato e ripple. Sostituisce `IconButton` Material mantenendo
 * la stessa API essenziale (`onClick`, `enabled`, `modifier`, `content`).
 */
@Composable
fun DesktopIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 40.dp,
    hoverScale: Float = 1.08f,
    pressedScale: Float = 0.90f,
    hoverBackground: Color = Color.White.copy(alpha = 0.08f),
    pressedBackground: Color = Color.White.copy(alpha = 0.16f),
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val scale = rememberDesktopPressScale(
        interactionSource = interactionSource,
        enabled = enabled,
        hoverScale = hoverScale,
        pressedScale = pressedScale
    )
    val background by animateColorAsState(
        targetValue = when {
            !enabled -> Color.Transparent
            pressed -> pressedBackground
            hovered -> hoverBackground
            else -> Color.Transparent
        },
        animationSpec = DesktopMotion.enterTween<Color>(durationMillis = DesktopMotion.quick),
        label = "desktopIconButtonBg"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .desktopScale(scale)
            .clip(CircleShape)
            .background(background)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick
            )
            .size(size),
        content = content
    )
}
