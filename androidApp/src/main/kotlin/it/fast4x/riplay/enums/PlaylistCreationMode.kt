package it.fast4x.riplay.enums

import it.fast4x.riplay.R

/**
 * Come vengono create le nuove playlist quando la sincronizzazione con
 * YouTube Music è attiva.
 *
 *  - [Ask]:     viene chiesto ogni volta se la playlist deve essere locale
 *               (solo su questo dispositivo) o sincronizzata;
 *  - [Local]:   le playlist nascono sempre locali e non vengono mai inviate
 *               al profilo YouTube Music;
 *  - [Synced]:  le playlist nascono (o vengono accodate per la creazione)
 *               sul profilo YouTube Music attivo.
 *
 * Quando la sincronizzazione è disattivata la playlist è sempre locale,
 * indipendentemente da questo valore.
 */
enum class PlaylistCreationMode {
    Ask,
    Local,
    Synced;

    val iconRes: Int
        get() = when (this) {
            Ask -> R.drawable.help_circle
            Local -> R.drawable.devices
            Synced -> R.drawable.sync
        }

    val titleRes: Int
        get() = when (this) {
            Ask -> R.string.playlist_creation_mode_ask
            Local -> R.string.playlist_creation_mode_local
            Synced -> R.string.playlist_creation_mode_synced
        }
}
