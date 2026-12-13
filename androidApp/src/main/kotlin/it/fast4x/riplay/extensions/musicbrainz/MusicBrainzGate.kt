package it.fast4x.riplay.extensions.musicbrainz

import it.fast4x.riplay.utils.getAppSettings
import timber.log.Timber

/**
 * Gate globale per la pipeline MusicBrainz.
 *
 * L'impostazione [it.fast4x.riplay.extensions.appsettings.models.AppSettings.isEnabledMusicBrainz]
 * governa TUTTE le chiamate di rete della pipeline (endpoint musicbrainz.org e
 * ricerche Wikipedia collegate). Il controllo è centralizzato qui, così ogni
 * istanza di [MusicBrainz] — creata da worker, servizi e schermate — rispetta
 * lo stesso flag senza dover propagare l'impostazione.
 *
 * Se le impostazioni non sono ancora disponibili (es. primi istanti di avvio o
 * unit test) il gate lascia passare (default storico = abilitato) per non
 * interrompere la pipeline in modo imprevisto.
 */
object MusicBrainzGate {

    fun isEnabled(): Boolean = runCatching {
        getAppSettings().isEnabledMusicBrainz
    }.getOrDefault(true)

    /** Blocca la richiesta quando l'utente ha disattivato MusicBrainz. */
    fun requireEnabled() {
        if (!isEnabled()) {
            Timber.tag("MusicBrainzGate").d("MusicBrainz disabilitato: chiamata di rete ignorata")
            throw MusicBrainzDisabledException()
        }
    }
}

/** Eccezione usata come "cancello" quando MusicBrainz è disabilitato. */
class MusicBrainzDisabledException :
    IllegalStateException("MusicBrainz is disabled by user settings")
