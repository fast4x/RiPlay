package it.fast4x.riplay.ui.styling

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Token trasversali di spaziatura.
 * Le metriche di layout specifiche (altezze barre, miniplayer, thumbnail)
 * restano in [Dimensions].
 */
object Spacing {
    val xxs = 2.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

object Stroke {
    val hairline = 1.dp
}

/**
 * Token di motion condivisi da tutta l'app.
 *
 * Le durate sono volutamente brevi: la percezione di fluidita' nasce piu'
 * dalla curva e dalla coreografia (entrata piu' lenta dell'uscita) che dalla
 * durata assoluta. Tutte le transizioni dovrebbero leggere da qui invece di
 * usare tween/spring hard-coded sparsi nei file.
 */
object Motion {
    const val instant = 90
    const val quick = 160
    const val standard = 240
    const val emphasized = 360

    // Entrata e uscita asimmetriche: l'uscita e' ~2/3 dell'entrata cosi' la
    // nuova schermata non "aspetta" che la vecchia finisca di sparire.
    const val enter = 300
    const val exit = 200

    /** Curva standard Material-like: parte decisa, atterra morbida. */
    val standardEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Curva enfatizzata per superfici grandi (player, sheet, hero). */
    val emphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Entrata: decelera verso il punto di riposo. */
    val decelerateEasing = CubicBezierEasing(0f, 0f, 0.2f, 1f)

    /** Uscita: accelera via dallo schermo. */
    val accelerateEasing = CubicBezierEasing(0.4f, 0f, 1f, 1f)

    fun <T> enterTween(
        durationMillis: Int = enter,
        delayMillis: Int = 0,
        easing: androidx.compose.animation.core.Easing = decelerateEasing
    ): TweenSpec<T> = tween(durationMillis = durationMillis, delayMillis = delayMillis, easing = easing)

    fun <T> exitTween(
        durationMillis: Int = exit,
        easing: androidx.compose.animation.core.Easing = accelerateEasing
    ): TweenSpec<T> = tween(durationMillis = durationMillis, easing = easing)

    /** Molla morbida per movimenti collegati al gesto (senza overshoot evidente). */
    fun <T> smoothSpring(
        dampingRatio: Float = 0.9f,
        stiffness: Float = Spring.StiffnessMediumLow
    ): SpringSpec<T> = spring(dampingRatio = dampingRatio, stiffness = stiffness)

    /** Molla piu' reattiva per elementi piccoli (bottoni, indicatori, chip). */
    fun <T> snappySpring(
        dampingRatio: Float = Spring.DampingRatioNoBouncy,
        stiffness: Float = Spring.StiffnessMedium
    ): SpringSpec<T> = spring(dampingRatio = dampingRatio, stiffness = stiffness)

    /** Molla giocosa per micro-feedback (cuore, check, badge). */
    fun <T> bouncySpring(
        dampingRatio: Float = 0.55f,
        stiffness: Float = Spring.StiffnessMedium
    ): SpringSpec<T> = spring(dampingRatio = dampingRatio, stiffness = stiffness)

    /** Durata adattiva in base alla distanza percorsa (px): superfici lontane
     *  non devono sembrare teletrasportate, quelle vicine non devono indugiare. */
    fun adaptiveDuration(distancePx: Float): Int =
        (distancePx / 3f).roundToInt().coerceIn(standard, emphasized)
}

/**
 * True quando l'utente ha disattivato le animazioni (durata animatore = 0).
 * Le transizioni devono degradare a un crossfade brevissimo o a "nessuna".
 */
val LocalReduceMotion = compositionLocalOf { false }
