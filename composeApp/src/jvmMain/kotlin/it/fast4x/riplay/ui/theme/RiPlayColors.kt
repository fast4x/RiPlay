package it.fast4x.riplay.ui.theme

import androidx.compose.ui.graphics.Color
import it.fast4x.riplay.styling.DesktopAppearance

/**
 * COLORI REATTIVI DEL TEMA DESKTOP.
 *
 * Getter di sola lettura sullo stato [DesktopAppearance]: dentro una
 * composizione la lettura iscrive il composable alle variazioni, quindi al
 * cambio tema (Impostazioni -> Aspetto) l'intera UI si aggiorna da sola.
 *
 *  - [RiPlayText]: testo e icone primarie (bianco nei temi scuri, scuro in quello chiaro);
 *  - [RiPlayBackground]: sfondo base della finestra;
 *  - [RiPlaySurface]: superfici di card/pannelli;
 *  - [RiPlayDivider]: divisori tra colonne;
 *  - [RiPlayPanel]: pannelli flottanti quasi opachi (coda, testi).
 */
val RiPlayText: Color get() = DesktopAppearance.text
val RiPlayBackground: Color get() = DesktopAppearance.background
val RiPlaySurface: Color get() = DesktopAppearance.surface
val RiPlayDivider: Color get() = DesktopAppearance.divider
val RiPlayPanel: Color get() = DesktopAppearance.panel
