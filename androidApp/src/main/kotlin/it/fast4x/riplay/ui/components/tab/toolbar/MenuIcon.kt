package it.fast4x.riplay.ui.components.tab.toolbar

import androidx.compose.runtime.Composable
import it.fast4x.riplay.ui.components.themed.MenuEntry

interface MenuIcon: Icon {

    @get:Composable
    val menuIconTitle: String

    @Composable
    fun ListMenuItem() {
        MenuEntry(
            icon,
            menuIconTitle,
            ::onShortClick,
        )
    }
}