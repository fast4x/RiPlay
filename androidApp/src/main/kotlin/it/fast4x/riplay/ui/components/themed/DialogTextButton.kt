package it.fast4x.riplay.ui.components.themed

import it.fast4x.riplay.ui.components.atelier.AtelierType

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.ui.styling.color
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.getRoundnessShape

@Composable
fun DialogTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
) {
    val textColor = when {
        !enabled -> colorPalette().textDisabled
        primary -> colorPalette().onAccent
        else -> colorPalette().text
    }

    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberAndroidPressScale(
        interactionSource = interactionSource,
        enabled = enabled,
        pressedScale = 0.94f
    )
    BasicText(
        text = text,
        style = AtelierType.body.copy(color = colorPalette().text).color(textColor),
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(getRoundnessShape())
            .background(if (primary) colorPalette().accent else Color.Transparent)
            //.background(if (primary) colorPalette.accent else colorPalette.background4)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick
            )
            .padding(horizontal = 20.dp, vertical = 16.dp)
    )
}
