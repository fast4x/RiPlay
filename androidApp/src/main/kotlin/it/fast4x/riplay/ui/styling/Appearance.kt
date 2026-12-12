package it.fast4x.riplay.ui.styling

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import it.fast4x.riplay.enums.ThumbnailRoundness

data class Appearance(
    val colorPalette: ColorPalette,
    val typography: Typography,
    val thumbnailRoundness: ThumbnailRoundness,
) {
    val thumbnailShape: Shape
        get() = thumbnailRoundness.shape()

    companion object : Saver<Appearance, List<Any>> {
        @Suppress("UNCHECKED_CAST")
        override fun restore(value: List<Any>): Appearance {
            return Appearance(
                colorPalette = ColorPalette.restore(value[0] as List<Any>),
                typography = Typography.restore(value[1] as List<Any>),
                thumbnailRoundness = thumbnailRoundnessFromRadius(value[2] as Int),
            )
        }

        override fun SaverScope.save(value: Appearance): List<Any> {
            return listOf(
                with(ColorPalette.Companion) { save(value.colorPalette) },
                with(Typography.Companion) { save(value.typography) },
                // Manteniamo il formato storico (raggio in dp) per compatibilità.
                value.thumbnailRoundness.radius.value.toInt(),
            )
        }
    }
}

val LocalAppearance = staticCompositionLocalOf<Appearance> { error("No appearance provided") }
