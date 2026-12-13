package it.fast4x.riplay.ui.components.tab.toolbar

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import it.fast4x.riplay.utils.colorPalette

interface Icon {

    @get:DrawableRes
    val iconId: Int
    val color: Color
        @Composable
        get() = colorPalette().text
    val icon: Painter
        @Composable
        get() = painterResource( this.iconId )
    val modifier: Modifier
        get() = Modifier
    val isEnabled: Boolean
        get() = true

    fun onShortClick()
}