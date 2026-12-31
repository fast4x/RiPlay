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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.styling.DesktopMotion
import org.jetbrains.compose.resources.DrawableResource
import riplay.composeapp.generated.resources.Res
import riplay.composeapp.generated.resources.arrow_forward

@Composable
fun Title(
    title: String,
    modifier: Modifier = Modifier,
    icon: DrawableResource = Res.drawable.arrow_forward,
    onClick: (() -> Unit)? = null,
) {
    val isClickable = onClick != null
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val background by animateColorAsState(
        targetValue = if (isClickable && hovered) RiPlayText.copy(alpha = 0.05f) else Color.Transparent,
        animationSpec = DesktopMotion.enterTween<Color>(durationMillis = DesktopMotion.quick),
        label = "titleHoverBg"
    )
    val arrowShift by animateFloatAsState(
        targetValue = if (isClickable && hovered) 4f else 0f,
        animationSpec = DesktopMotion.smoothSpring(dampingRatio = 0.8f, stiffness = 500f),
        label = "titleArrowShift"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal))
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = isClickable,
                onClick = { onClick?.invoke() }
            )
            .background(background)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Text(
            text = title,
            style = TextStyle(
                fontSize = typography.titleMedium.fontSize,
                fontWeight = typography.titleMedium.fontWeight,
                color = RiPlayText,
                textAlign = TextAlign.Start
            ),
            modifier = Modifier.weight(1f)

        )

        if (onClick != null) {
            Image(
                painter = org.jetbrains.compose.resources.painterResource(icon),
                contentDescription = null,
                colorFilter = ColorFilter.tint(RiPlayText),
                modifier = Modifier
                    .graphicsLayer { translationX = arrowShift }
                    .padding(end = 12.dp)
                    .size(20.dp)
            )
        }
    }
}
