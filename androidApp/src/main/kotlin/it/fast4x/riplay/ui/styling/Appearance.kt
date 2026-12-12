package it.fast4x.riplay.ui.styling

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

data class Appearance(
    val colorPalette: ColorPalette,
    val typography: Typography,
    val thumbnailShape: Shape
) {
    companion object : Saver<Appearance, List<Any>> {
        @Suppress("UNCHECKED_CAST")
        override fun restore(value: List<Any>): Appearance {
            val radius = normalizeRadiusDp(value[2] as Int).dp
            return Appearance(
                colorPalette = ColorPalette.restore(value[0] as List<Any>),
                typography = Typography.restore(value[1] as List<Any>),
                thumbnailShape = if (radius <= 0.dp) RectangleShape else RoundedCornerShape(radius)
            )
        }

        override fun SaverScope.save(value: Appearance): List<Any> {
            return listOf(
                with(ColorPalette.Companion) { save(value.colorPalette) },
                with(Typography.Companion) { save(value.typography) },
                when (value.thumbnailShape) {
                    RectangleShape,
                    RoundedCornerShape(0.dp) -> 0
                    RoundedCornerShape(4.dp) -> 4
                    RoundedCornerShape(8.dp) -> 8
                    RoundedCornerShape(12.dp) -> 12
                    else -> 0
                }

            )
        }
    }
}

val LocalAppearance = staticCompositionLocalOf<Appearance> { error("No appearance provided") }
