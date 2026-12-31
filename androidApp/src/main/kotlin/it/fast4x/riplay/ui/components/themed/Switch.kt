package it.fast4x.riplay.ui.components.themed

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.ui.styling.Motion
import it.fast4x.riplay.utils.drawCircle
import it.fast4x.riplay.utils.colorPalette

@Composable
fun Switch(
    isChecked: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = updateTransition(targetState = isChecked, label = null)

    val backgroundColor by transition.animateColor(
        transitionSpec = {
            Motion.enterTween<Color>(durationMillis = Motion.standard)
        },
        label = "switchTrackColor"
    ) {
        if (it) colorPalette().accent else colorPalette().background1
    }

    val color by transition.animateColor(
        transitionSpec = {
            Motion.enterTween<Color>(durationMillis = Motion.standard)
        },
        label = "switchThumbColor"
    ) {
        if (it) colorPalette().onAccent else colorPalette().textDisabled
    }

    val offset by transition.animateDp(
        transitionSpec = {
            Motion.smoothSpring(
                dampingRatio = 0.7f,
                stiffness = Spring.StiffnessMedium
            )
        },
        label = "switchThumbOffset"
    ) {
        if (it) 36.dp else 12.dp
    }

    val thumbScale by transition.animateFloat(
        transitionSpec = {
            Motion.smoothSpring(
                dampingRatio = 0.6f,
                stiffness = Spring.StiffnessMedium
            )
        },
        label = "switchThumbScale"
    ) {
        if (it) 1.08f else 1f
    }

    Canvas(
        modifier = modifier
            .size(width = 48.dp, height = 24.dp)
    ) {
        drawRoundRect(
            color = backgroundColor,
            cornerRadius = CornerRadius(x = 12.dp.toPx(), y = 12.dp.toPx()),
        )

        drawCircle(
            color = color,
            radius = 8.dp.toPx() * thumbScale,
            center = size.center.copy(x = offset.toPx()),
            shadow = Shadow(
                color = Color.Black.copy(alpha = if (isChecked) 0.4f else 0.1f),
                blurRadius = 8.dp.toPx(),
                offset = Offset(x = -1.dp.toPx(), y = 1.dp.toPx())
            )
        )
    }
}
