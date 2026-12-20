package it.fast4x.riplay.ui.components.themed

import it.fast4x.riplay.ui.components.atelier.AtelierType

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

    BasicText(
        text = text,
        style = AtelierType.body.copy(color = colorPalette().text).color(textColor),
        modifier = modifier
            .clip(getRoundnessShape())
            .background(if (primary) colorPalette().accent else Color.Transparent)
            //.background(if (primary) colorPalette.accent else colorPalette.background4)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    )
}
