package it.fast4x.riplay.ui.styling

import androidx.compose.ui.unit.dp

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

object Motion {
    const val quick = 180
    const val standard = 220
    const val emphasized = 280
}
