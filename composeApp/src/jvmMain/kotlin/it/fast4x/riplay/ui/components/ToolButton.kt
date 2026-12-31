package it.fast4x.riplay.ui.components
import it.fast4x.riplay.ui.theme.RiPlayText

import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Composable
fun ToolButton(
    icon: DrawableResource,
    onAction: () -> Unit,
    enabled: Boolean = true,
    size: Dp = 28.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberDesktopPressScale(
        interactionSource = interactionSource,
        enabled = enabled,
        hoverScale = 1.08f,
        pressedScale = 0.92f
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .desktopScale(scale)
            .clip(RoundedCornerShape(size / 2))
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled
            ) {
                onAction()
            }
            .sizeIn(size + 12.dp, size + 12.dp)
            .border(1.dp, RiPlayText.copy(alpha = 0.2f), RoundedCornerShape(size / 2))
    ) {
        Image(
            painter = painterResource(icon),
            colorFilter = ColorFilter.tint(if (enabled) RiPlayText else Color.Gray),
            contentDescription = null,
            modifier = Modifier
                .size(size)
                .padding(horizontal = 4.dp)

        )
    }
}
