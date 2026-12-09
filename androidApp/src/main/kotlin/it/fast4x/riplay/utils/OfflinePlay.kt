package it.fast4x.riplay.utils

import androidx.media3.common.MediaItem
import androidx.navigation.NavController
import it.fast4x.riplay.R
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.extensions.appviewmodel.isNetworkConnected
import it.fast4x.riplay.services.playback.PlayerService
import it.fast4x.riplay.ui.components.themed.SmartMessage

/**
 * Avvia la riproduzione di un contenuto online solo se c'è rete.
 * Offline mostra un messaggio invece di aprire il player (evita il crash di Coil
 * quando il player prova a risolvere/streammare un brano online senza connessione).
 *
 * Il controllo usa [isNetworkConnected] (tiene conto anche della modalità offline)
 * ed è utilizzabile anche dentro onClick non-composable.
 */
fun playOnline(binder: PlayerService.Binder?, mediaItem: MediaItem) {
    if (isNetworkConnected()) {
        binder?.hybridPlayer?.forcePlay(mediaItem)
    } else {
        SmartMessage(
            appContext().resources.getString(R.string.no_connection),
            context = appContext(),
            type = PopupType.Error
        )
    }
}

/**
 * Naviga a una destinazione ONLINE (album/artista/playlist/ecc.) solo con
 * connessione; offline mostra un messaggio e blocca la navigazione.
 */
fun navigateOnline(navController: NavController, route: String) {
    if (isNetworkConnected()) {
        navController.navigate(route)
    } else {
        SmartMessage(
            appContext().resources.getString(R.string.no_connection),
            context = appContext(),
            type = PopupType.Error
        )
    }
}
