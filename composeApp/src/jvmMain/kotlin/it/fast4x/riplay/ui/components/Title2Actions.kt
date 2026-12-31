package it.fast4x.riplay.ui.components
import it.fast4x.riplay.ui.theme.RiPlayText

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.styling.DesktopMotion
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import riplay.composeapp.generated.resources.Res
import riplay.composeapp.generated.resources.arrow_forward

@Composable
fun Title2Actions(
    title: String,
    modifier: Modifier = Modifier,
    icon1: DrawableResource? = Res.drawable.arrow_forward,
    icon2: DrawableResource? = Res.drawable.arrow_forward,
    onClick1: (() -> Unit)? = null,
    onClick2: (() -> Unit)? = null,
) {
    val rowInteraction = remember { MutableInteractionSource() }
    val rowHovered by rowInteraction.collectIsHoveredAsState()
    val rowBackground by animateColorAsState(
        targetValue = if (onClick1 != null && rowHovered) RiPlayText.copy(alpha = 0.05f) else Color.Transparent,
        animationSpec = DesktopMotion.enterTween<Color>(durationMillis = DesktopMotion.quick),
        label = "title2RowHoverBg"
    )
    val arrow1Shift by animateFloatAsState(
        targetValue = if (onClick1 != null && rowHovered) 4f else 0f,
        animationSpec = DesktopMotion.smoothSpring(dampingRatio = 0.8f, stiffness = 500f),
        label = "title2Arrow1Shift"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
            .hoverable(rowInteraction)
            .clickable(
                interactionSource = rowInteraction,
                indication = LocalIndication.current,
                enabled = onClick1 != null,
                onClick = { onClick1?.invoke() }
            )
            .background(rowBackground)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            color = RiPlayText
        )
        if (onClick2 != null) {
            val actionInteraction = remember { MutableInteractionSource() }
            val actionHovered by actionInteraction.collectIsHoveredAsState()
            val actionScale = rememberDesktopPressScale(
                interactionSource = actionInteraction,
                hoverScale = 1.12f,
                pressedScale = 0.88f
            )
            val actionBg by animateColorAsState(
                targetValue = if (actionHovered) RiPlayText.copy(alpha = 0.08f) else Color.Transparent,
                animationSpec = DesktopMotion.enterTween<Color>(durationMillis = DesktopMotion.quick),
                label = "title2ActionBg"
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .desktopScale(actionScale)
                    .clip(CircleShape)
                    .background(actionBg)
                    .hoverable(actionInteraction)
                    .clickable(
                        interactionSource = actionInteraction,
                        indication = LocalIndication.current,
                        onClick = { onClick2.invoke() }
                    )
                    .padding(6.dp)
            ) {
                Image(
                    painter = painterResource(icon2 ?: Res.drawable.arrow_forward),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(RiPlayText),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (onClick1 != null) {
            Image(
                painter = painterResource(icon1 ?: Res.drawable.arrow_forward),
                contentDescription = null,
                colorFilter = ColorFilter.tint(RiPlayText),
                modifier = Modifier
                    .graphicsLayer { translationX = arrow1Shift }
                    .padding(start = 4.dp)
                    .size(20.dp)
            )
        }
    }
}
