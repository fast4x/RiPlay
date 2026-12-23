package it.fast4x.riplay.ui.components.themed

import it.fast4x.riplay.utils.colorPalette

import it.fast4x.riplay.ui.components.atelier.AtelierType

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

class TextIconButton(
    val text: String,
    iconId: Int,
    color: Color,
    padding: Dp,
    size: Dp,
    forceWidth: Dp = Dp.Unspecified,
    modifier: Modifier = Modifier
): Button( iconId, color, padding, size, forceWidth, modifier ) {

    @Composable
    override fun Draw() {
        Column (
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceAround,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp)
                               .fillMaxSize()
        ){
            super.Draw()
            Spacer( modifier = Modifier.height( 5.dp ) )
            BasicText(
                text = text,
                style =  TextStyle(
                    fontSize = AtelierType.caption.fontSize,
                    fontWeight = AtelierType.cardTitle.copy(color = colorPalette().text).fontWeight,
                    fontFamily = AtelierType.cardTitle.copy(color = colorPalette().text).fontFamily,
                    color = color,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}