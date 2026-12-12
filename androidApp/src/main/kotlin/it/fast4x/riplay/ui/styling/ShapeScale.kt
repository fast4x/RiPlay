package it.fast4x.riplay.ui.styling

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.enums.ThumbnailRoundness

/**
 * Scala di forma unica dell'app, derivata dalla preferenza utente
 * [ThumbnailRoundness]. Non usare raggi fissi nei componenti:
 *
 * - artwork / card / righe: [ThumbnailRoundness.shape]
 * - superfici e pannelli: [surfaceShape]
 * - dialoghi: [dialogShape]
 * - bottom sheet: [sheetShape]
 */
object ShapeOffsets {
    val surface = 4.dp
    val dialog = 8.dp
    val sheet = 8.dp
}

fun shapeAtRadius(radius: Dp): Shape =
    if (radius <= 0.dp) RectangleShape else RoundedCornerShape(radius)

fun ThumbnailRoundness.surfaceShape(): Shape =
    shapeAtRadius(radius + ShapeOffsets.surface)

fun ThumbnailRoundness.dialogShape(): Shape =
    shapeAtRadius(radius + ShapeOffsets.dialog)

fun ThumbnailRoundness.sheetShape(): Shape {
    val sheetRadius = radius + ShapeOffsets.sheet
    return if (sheetRadius <= 0.dp) {
        RectangleShape
    } else {
        // Un bottom sheet arrotonda solo gli angoli superiori.
        RoundedCornerShape(topStart = sheetRadius, topEnd = sheetRadius)
    }
}

/**
 * Normalizza un raggio salvato da una versione precedente sui quattro valori
 * supportati. Serve per la migrazione di [Appearance]: le vecchie versioni
 * salvavano 8/12/16dp, mentre la scala attuale è 0/4/8/12dp.
 */
fun normalizeRadiusDp(saved: Int): Int = when {
    saved <= 0 -> 0
    saved <= 4 -> 4
    saved <= 8 -> 8
    else -> 12
}

fun thumbnailRoundnessFromRadius(saved: Int): ThumbnailRoundness = when (normalizeRadiusDp(saved)) {
    0 -> ThumbnailRoundness.None
    4 -> ThumbnailRoundness.Light
    8 -> ThumbnailRoundness.Medium
    else -> ThumbnailRoundness.Heavy
}
