package it.fast4x.riplay.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandIn
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.Alignment
import it.fast4x.riplay.enums.TransitionEffect
import it.fast4x.riplay.ui.styling.Motion

/**
 * Transizioni di navigazione unificate per tutta l'app (Android).
 *
 * Regole di coreografia:
 *  - entrata ~300 ms con curva decelerata (arriva e si posa);
 *  - uscita ~200 ms con curva accelerata (libera subito il posto);
 *  - nelle slide la schermata uscente scorre solo di 1/4 (parallax), l'entrante
 *    percorre tutta la larghezza/altezza;
 *  - in pop le direzioni sono specchiate rispetto al push;
 *  - con "riduci animazioni" attivo si degrada a un crossfade brevissimo.
 */
private const val PARALLAX_FRACTION = 4

private val enterFadeDelay = 20

fun AnimatedContentTransitionScope<*>.riPlayEnter(
    effect: TransitionEffect,
    forward: Boolean,
    reduceMotion: Boolean = false
): EnterTransition {
    if (effect == TransitionEffect.None) return EnterTransition.None

    if (reduceMotion) {
        return fadeIn(
            animationSpec = Motion.enterTween(durationMillis = Motion.quick)
        )
    }

    return when (effect) {
        TransitionEffect.None -> EnterTransition.None

        TransitionEffect.Fade -> fadeIn(
            animationSpec = Motion.enterTween(delayMillis = enterFadeDelay)
        )

        TransitionEffect.Scale -> scaleIn(
            animationSpec = Motion.enterTween(),
            initialScale = 0.92f
        ) + fadeIn(
            animationSpec = Motion.enterTween(delayMillis = enterFadeDelay)
        )

        TransitionEffect.Expand -> expandIn(
            animationSpec = Motion.enterTween(
                durationMillis = Motion.emphasized,
                easing = Motion.emphasizedEasing
            ),
            expandFrom = Alignment.TopStart,
            clip = false
        )

        TransitionEffect.SlideVertical -> slideIntoContainer(
            towards = if (forward) SlideDirection.Up else SlideDirection.Down,
            animationSpec = Motion.enterTween(),
            initialOffset = if (forward) { { it } } else { { it / PARALLAX_FRACTION } }
        )

        TransitionEffect.SlideHorizontal -> slideIntoContainer(
            towards = if (forward) SlideDirection.Left else SlideDirection.Right,
            animationSpec = Motion.enterTween(),
            initialOffset = if (forward) { { it } } else { { it / PARALLAX_FRACTION } }
        ) + fadeIn(
            animationSpec = Motion.enterTween(delayMillis = enterFadeDelay)
        )
    }
}

fun AnimatedContentTransitionScope<*>.riPlayExit(
    effect: TransitionEffect,
    forward: Boolean,
    reduceMotion: Boolean = false
): ExitTransition {
    if (effect == TransitionEffect.None) return ExitTransition.None

    if (reduceMotion) {
        return fadeOut(
            animationSpec = Motion.exitTween(durationMillis = Motion.instant + 30)
        )
    }

    return when (effect) {
        TransitionEffect.None -> ExitTransition.None

        TransitionEffect.Fade -> fadeOut(
            animationSpec = Motion.exitTween()
        )

        TransitionEffect.Scale -> scaleOut(
            animationSpec = Motion.exitTween(),
            targetScale = 0.96f
        ) + fadeOut(
            animationSpec = Motion.exitTween()
        )

        TransitionEffect.Expand -> shrinkOut(
            animationSpec = Motion.exitTween(),
            shrinkTowards = Alignment.TopStart,
            clip = false
        )

        TransitionEffect.SlideVertical -> slideOutOfContainer(
            towards = if (forward) SlideDirection.Up else SlideDirection.Down,
            animationSpec = Motion.exitTween(),
            targetOffset = if (forward) { { it / PARALLAX_FRACTION } } else { { it } }
        )

        TransitionEffect.SlideHorizontal -> slideOutOfContainer(
            towards = if (forward) SlideDirection.Left else SlideDirection.Right,
            animationSpec = Motion.exitTween(),
            targetOffset = if (forward) { { it / PARALLAX_FRACTION } } else { { it } }
        ) + fadeOut(
            animationSpec = Motion.exitTween()
        )
    }
}

/**
 * ContentTransform completo per AnimatedContent (tab, pagine interne).
 * forward = targetState > initialState.
 */
fun AnimatedContentTransitionScope<*>.riPlayContentTransform(
    effect: TransitionEffect,
    forward: Boolean,
    reduceMotion: Boolean = false
): ContentTransform {
    val transform = riPlayEnter(effect, forward, reduceMotion) togetherWith
        riPlayExit(effect, forward, reduceMotion)

    return when (effect) {
        TransitionEffect.SlideHorizontal,
        TransitionEffect.SlideVertical,
        TransitionEffect.Scale -> transform.using(SizeTransform(clip = false))
        else -> transform
    }
}
