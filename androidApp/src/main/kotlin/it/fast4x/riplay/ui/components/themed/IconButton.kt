package it.fast4x.riplay.ui.components.themed

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.Indication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import it.fast4x.riplay.ui.components.tv.tvFocusRing
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.ui.components.ActionPillButton
import it.fast4x.riplay.ui.styling.Motion

@Composable
fun HeaderIconButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    @DrawableRes icon: Int,
    color: Color,
    enabled: Boolean = true,
    indication: Indication? = null,
    iconSize: Dp? = 22.dp
) {
    // Dentro HeaderActionsBar uniforma la dimensione toccabile delle azioni
    // (anche legacy come "⋯", ricerca): fuori dalla barra resta invariato.
    val actionSize = LocalHeaderActionsActionSize.current
    ActionPillButton(
        modifier = modifier.then(actionSize?.let { Modifier.size(it) } ?: Modifier),
        icon = icon,
        //iconSize = iconSize,
        enabled = enabled,
        color = color,
        onClick = onClick,
        onLongClick = onLongClick
    )
    /*
    IconButton(
        icon = icon,
        color = color,
        onClick = onClick,
        enabled = enabled,
        indication = indication,
        modifier = modifier
            .padding(all = 2.dp)
            .size(iconSize ?: 18.dp)
    )

     */
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun IconButton(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    @DrawableRes icon: Int,
    color: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    indication: Indication? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) 0.85f else 1f,
        animationSpec = Motion.smoothSpring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "iconButtonScale"
    )
    Image(
        painter = painterResource(icon),
        contentDescription = null,
        colorFilter = ColorFilter.tint(color),
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            // Indicatore di focus TV (prima del clickable)
            .tvFocusRing(
                shape = CircleShape,
                focusedScale = 1.15f,
                backgroundColor = color.copy(alpha = 0.14f)
            )
            .combinedClickable(
                indication = indication ?: ripple(bounded = false),
                interactionSource = interactionSource,
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .then(modifier)
    )
}

