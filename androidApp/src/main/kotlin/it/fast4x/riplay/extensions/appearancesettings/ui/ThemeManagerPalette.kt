package it.fast4x.riplay.extensions.appearancesettings.ui

import androidx.compose.ui.graphics.Color
import it.fast4x.riplay.ui.styling.DefaultDarkColorPalette

/**
 * Palette fissa del Themes Manager.
 *
 * Il manager mostra anteprime di temi diversi e non deve cambiare contrasto
 * in base al tema attivo: usa sempre una UI dark con testo chiaro.
 */
val ThemeManagerPalette = DefaultDarkColorPalette.copy(
    background0 = Color(0xFF0B0B0D),
    background1 = Color(0xFF17171A),
    background2 = Color(0xFF242429),
    background3 = Color(0xFF3A3A41),
    background4 = Color(0xFF2A2A2F),
    text = Color(0xFFF2F2F3),
    textSecondary = Color(0xFFB6B6BC),
    textDisabled = Color(0xFF77777D),
    iconButtonPlayer = Color(0xFFF2F2F3)
)
