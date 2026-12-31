package it.fast4x.riplay.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.ui.styling.LocalReduceMotion
import it.fast4x.riplay.ui.styling.Motion

/**
 * Entrata progressiva per card/sezioni: fade + slide verso l'alto + leggera
 * scala, con ritardo proporzionale a [index]. Usa graphicsLayer (nessun salto
 * di layout, nessuna recomposizione per frame) e rispetta "riduci animazioni".
 */
@Composable
fun StaggeredReveal(
    index: Int,
    modifier: Modifier = Modifier,
    stepMillis: Int = 26,
    maxDelaySteps: Int = 8,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduceMotion) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = Motion.standard,
                    delayMillis = index.coerceIn(0, maxDelaySteps) * stepMillis,
                    easing = Motion.decelerateEasing
                )
            )
        }
    }
    Box(
        modifier = modifier.graphicsLayer {
            val p = progress.value
            alpha = p
            translationY = (1f - p) * 16.dp.toPx()
            val s = 0.97f + 0.03f * p
            scaleX = s
            scaleY = s
        },
        contentAlignment = contentAlignment,
        content = content
    )
}
