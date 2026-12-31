package it.fast4x.riplay.ui.components.themed

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import it.fast4x.riplay.ui.styling.Motion

/**
 * Scala di pressione a molla per i controlli Android: reagisce subito al down
 * e torna a 1 con una molla reattiva al rilascio. Interrompibile.
 */
@Composable
fun rememberAndroidPressScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.94f,
    dampingRatio: Float = 0.65f,
    stiffness: Float = Spring.StiffnessMedium
): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed) pressedScale else 1f,
        animationSpec = Motion.smoothSpring(
            dampingRatio = dampingRatio,
            stiffness = stiffness
        ),
        label = "androidPressScale"
    )
    return scale
}
