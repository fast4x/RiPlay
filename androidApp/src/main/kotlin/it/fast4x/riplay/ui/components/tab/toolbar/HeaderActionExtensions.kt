package it.fast4x.riplay.ui.components.tab.toolbar

import androidx.compose.runtime.Composable
import it.fast4x.riplay.R
import it.fast4x.riplay.ui.components.themed.HeaderAction

/**
 * Adatta un'azione della toolbar ([MenuIcon]) a una voce di `HeaderActionsBar`,
 * così le pagine Home (Artists/Albums/Playlists) usano la stessa action bar
 * delle schermate di dettaglio mantenendo le azioni esistenti.
 */
@Composable
fun MenuIcon.asHeaderAction(): HeaderAction = HeaderAction(
    icon = iconId,
    label = menuIconTitle,
    enabled = isEnabled,
    onClick = { onShortClick() }
)

/** Adatta un [Randomizer] (icona dado) a una voce di `HeaderActionsBar`. */
@Composable
fun <T> Randomizer<T>.asHeaderAction(label: String): HeaderAction {
    val items = getItems()
    return HeaderAction(
        icon = R.drawable.dice,
        label = label,
        enabled = items.isNotEmpty(),
        onClick = { if (items.isNotEmpty()) onClick(Randomizer.nextInt(items.size)) }
    )
}
