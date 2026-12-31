package it.fast4x.riplay.utils

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.runtime.Composable
import it.fast4x.riplay.enums.TransitionEffect
import it.fast4x.riplay.navigation.riPlayContentTransform
import it.fast4x.riplay.ui.styling.LocalReduceMotion

/**
 * Transizione per AnimatedContent (tab bar e pagine interne).
 * La logica vive in [riPlayContentTransform] cosi' NavHost, ScreenContainer,
 * SimpleScreenContainer e PageContainer restano sempre allineati.
 */
@Composable
fun transition(
    transitionEffect: TransitionEffect = TransitionEffect.SlideHorizontal
): AnimatedContentTransitionScope<Int>.() -> ContentTransform {
    val reduceMotion = LocalReduceMotion.current
    return {
        riPlayContentTransform(
            effect = transitionEffect,
            forward = targetState > initialState,
            reduceMotion = reduceMotion
        )
    }
}
