package it.fast4x.riplay.ui.screens.player.unified.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import it.fast4x.riplay.enums.PlayerTransitionAnimation
import it.fast4x.riplay.ui.styling.Motion

val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/**
 * Shared bounds per blocchi di testo (titolo/artista) tra mini-player e player
 * espanso: il testo "vola" insieme alla copertina e il contenuto sfuma in
 * entrata/uscita invece di apparire di scatto.
 */
@Composable
fun rememberPlayerSharedTextModifier(
    sharedTransitionScope: SharedTransitionScope?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
    key: String,
    animationType: PlayerTransitionAnimation
): Modifier {
    val sts = sharedTransitionScope ?: return Modifier
    val avs = animatedVisibilityScope ?: return Modifier
    return with(sts) {
        Modifier.sharedBounds(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = avs,
            enter = fadeIn(
                animationSpec = Motion.enterTween(delayMillis = 60)
            ),
            exit = fadeOut(
                animationSpec = Motion.exitTween(durationMillis = Motion.quick)
            ),
            boundsTransform = { initial, target ->
                PlayerTransitionAnimation.playerBoundsAnimation(
                    animationType,
                    initial,
                    target
                )
            }
        )
    }
}

/**
 * Testo che reagisce al cambio traccia con fade + leggero scorrimento
 * verticale. [content] riceve il testo corrente del target animato, cosi'
 * durante la transizione convivono vecchio e nuovo contenuto.
 */
@Composable
fun AnimatedTrackText(
    text: String,
    modifier: Modifier = Modifier,
    content: @Composable (String) -> Unit
) {
    AnimatedContent(
        targetState = text,
        modifier = modifier,
        transitionSpec = {
            (fadeIn(
                Motion.enterTween(durationMillis = Motion.standard)
            ) + slideInVertically(
                Motion.enterTween(durationMillis = Motion.standard)
            ) { it / 8 }) togetherWith
                    (fadeOut(
                        Motion.exitTween(durationMillis = Motion.quick)
                    ) + slideOutVertically(
                        Motion.exitTween(durationMillis = Motion.quick)
                    ) { -it / 8 })
        },
        label = "animatedTrackText"
    ) { animatedText ->
        content(animatedText)
    }
}
