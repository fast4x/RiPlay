package it.fast4x.riplay.ui.components.atelier

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import it.fast4x.riplay.utils.colorPalette

/**
 * Sfondo ambient del Now Playing: grafite + bagliore ambra, molto leggero.
 * Il bagliore respira lentamente (9s) e si ferma naturalmente coi frame.
 * Usa la palette dinamica dell'utente (accent + background0).
 */
@Composable
fun Modifier.atelierAmbientBackground(): Modifier {
    val palette = colorPalette()
    val transition = rememberInfiniteTransition(label = "atelier-ambient")
    val glow by transition.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "atelier-ambient-glow",
    )
    return drawBehind {
        drawRect(palette.background0)
        drawRect(
            Brush.radialGradient(
                colors = listOf(
                    palette.accent.copy(alpha = glow),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.5f, size.height * 0.18f),
                radius = size.maxDimension * 0.8f,
            )
        )
        drawRect(
            Brush.verticalGradient(
                colors = listOf(Color.Transparent, palette.background0.copy(alpha = 0.85f)),
                startY = size.height * 0.50f,
                endY = size.height,
            )
        )
    }
}
