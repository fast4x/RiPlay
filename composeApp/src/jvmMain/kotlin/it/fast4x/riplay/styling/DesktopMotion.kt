package it.fast4x.riplay.styling

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import kotlin.math.roundToInt

/**
 * Token di motion per la UI desktop: stessi principi della controparte Android
 * (entrata piu' lunga dell'uscita, curve decelerate/accelerate, molle morbide).
 */
object DesktopMotion {
    const val instant = 90
    const val quick = 160
    const val standard = 220
    const val emphasized = 320

    const val enter = 280
    const val exit = 180

    val standardEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val emphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val decelerateEasing = CubicBezierEasing(0f, 0f, 0.2f, 1f)
    val accelerateEasing = CubicBezierEasing(0.4f, 0f, 1f, 1f)

    fun <T> enterTween(
        durationMillis: Int = enter,
        delayMillis: Int = 0,
        easing: Easing = decelerateEasing
    ): TweenSpec<T> = tween(durationMillis = durationMillis, delayMillis = delayMillis, easing = easing)

    fun <T> exitTween(
        durationMillis: Int = exit,
        easing: Easing = accelerateEasing
    ): TweenSpec<T> = tween(durationMillis = durationMillis, easing = easing)

    fun <T> smoothSpring(
        dampingRatio: Float = 0.9f,
        stiffness: Float = Spring.StiffnessMediumLow
    ): SpringSpec<T> = spring(dampingRatio = dampingRatio, stiffness = stiffness)

    fun adaptiveDuration(distancePx: Float): Int =
        (distancePx / 3f).roundToInt().coerceIn(standard, emphasized)
}
