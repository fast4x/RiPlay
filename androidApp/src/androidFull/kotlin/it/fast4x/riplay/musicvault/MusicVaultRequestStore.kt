package it.fast4x.riplay.musicvault

import android.content.Context
import it.fast4x.riplay.utils.appContext

/**
 * Correlazione richiesta/risposta del protocollo MusicVault.
 *
 * Il `request_id` (UUID) è generato da RiPlay all'enqueue e inviato SOLO al
 * service esplicito del plugin: funge quindi da token di correlazione e, di
 * fatto, da verifica di autenticità degli esiti. Viene persistito perché il
 * processo di RiPlay può essere ucciso mentre il plugin sta elaborando (il
 * broadcast di esito riavvia il processo: il receiver deve poter riconoscere
 * la richiesta).
 *
 * - STARTED/PROGRESS/COMPLETED/FAILED vengono accettati solo se il
 *   `request_id` corrisponde a quello pendente per il brano;
 * - COMPLETED/FAILED/annullamento rimuovono la richiesta pendente, così gli
 *   esiti tardivi di richieste vecchie/annullate vengono ignorati.
 */
object MusicVaultRequestStore {

    private const val PREFS_NAME = "music_vault_pending_requests"

    private fun prefs() =
        appContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Registra la richiesta in corso per il brano (sovrascrive eventuali precedenti). */
    fun setPending(songId: String, requestId: String) {
        // commit() e non apply(): il valore deve essere su disco PRIMA del
        // dispatch, perché il processo di RiPlay potrebbe essere ucciso mentre
        // il plugin lavora (il broadcast riavvia il processo e deve ritrovarlo).
        prefs().edit().putString(songId, requestId).commit()
    }

    /** true se [requestId] è quello attualmente pendente per [songId]. */
    fun isPending(songId: String, requestId: String): Boolean {
        if (requestId.isBlank()) return false
        return prefs().getString(songId, null) == requestId
    }

    /** Rimuove la richiesta pendente (esito terminale o annullamento). */
    fun clear(songId: String) {
        prefs().edit().remove(songId).apply()
    }
}
