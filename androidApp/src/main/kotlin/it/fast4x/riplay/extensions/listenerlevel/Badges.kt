package it.fast4x.riplay.extensions.listenerlevel

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.R
import it.fast4x.riplay.utils.getRoundnessShape

/**
 * Base circular-ish badge used by every listener level.
 *
 * The border is not hardcoded to a circle: it follows the same roundness of the
 * album covers, read from the appearance settings through [getRoundnessShape]
 * (see `ThumbnailRoundness`), so the badge stays consistent with the rest of
 * the app when the user changes the "roundness" preference.
 */
@Composable
fun ListenerBadge(
    size : Int = 80,
    icon: Int,
    color: Color = Color.White,
    borderBrush: Brush,
    borderWidth: Int = 8,
    shadowElevation: Int = 12,
    shape: Shape? = null
) {
    val badgeShape = shape ?: getRoundnessShape()

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size.dp)
            .clip(badgeShape)
            .shadow((shadowElevation).dp, badgeShape)
            .background(Color.DarkGray)
            .border(
                width = borderWidth.dp,
                brush = borderBrush,
                shape = badgeShape
            )
    ) {
        Icon(
            painter = painterResource(id = icon),
            contentDescription = "Listener Badge",
            tint = color,
            modifier = Modifier.size(size.dp / 2)
        )
    }
}


@Composable
fun IconBadge(
    size : Int = 60,
    icon: Int = R.drawable.star,
    color: Color = Color.White,
    colors: List<Color> = listOf(
        Color(0xFFFFD700), // Gold
        Color(0xFFFFA500)  // Orange
    ),
    borderWidth: Int = 8
) {
    ListenerBadge(
        size = size,
        icon = icon,
        color = color,
        borderBrush = Brush.radialGradient(
            colors = colors
        ),
        borderWidth = borderWidth
    )
}

@Composable
fun IconBadge(level: AnnualListenerLevel, size: Int = 60, borderWidth: Int = 8) =
    IconBadge(
        size = size,
        icon = level.icon,
        colors = level.colors,
        borderWidth = borderWidth
    )

@Composable
fun IconBadge(level: MonthlyListenerLevel, size: Int = 60, borderWidth: Int = 8) =
    IconBadge(
        size = size,
        icon = level.icon,
        colors = level.colors,
        borderWidth = borderWidth
    )