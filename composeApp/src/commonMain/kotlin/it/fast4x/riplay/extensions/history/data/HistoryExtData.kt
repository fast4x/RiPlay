package it.fast4x.riplay.extensions.history.data

import androidx.compose.runtime.Immutable

/**
 * Numeri complessivi della cronologia di ascolto (tutto lo storico).
 *
 * Sono calcolati sulla tabella Event e non sulla lista caricata dalla UI: la
 * cronologia mostra una finestra di giorni, ma il riepilogo deve restare esatto.
 * Solo gli eventi con `playTime > 0` contano come ascolti (le righe create
 * all'avvio di un brano e mai completate non falsano i numeri).
 */
@Immutable
data class HistoryTotals(
    val plays: Int = 0,
    val songs: Int = 0,
    val days: Int = 0,
    val playTime: Long = 0L,
    val firstTimestamp: Long? = null,
    val lastTimestamp: Long? = null,
)
