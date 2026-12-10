package it.fast4x.riplay.utils

/**
 * Avanzamento di un'importazione da una fonte esterna (file CSV o url Spotify).
 *
 * @param current numero di tracce gia' elaborate
 * @param total numero totale di tracce da elaborare
 * @param trackName titolo della traccia in corso di elaborazione
 */
data class ExternalImportProgress(
    val current: Int,
    val total: Int,
    val trackName: String? = null
)

/**
 * Esito di un'importazione da file di una playlist esterna.
 *
 * @param imported brani salvati (convertiti + ancora da convertire)
 * @param converted brani gia' convertiti in una traccia YouTube
 * @param toConvert brani rimasti come segnaposto Spotify/Deezer, da convertire a mano
 * @param skipped righe scartate perche' prive dei dati essenziali
 * @param failed righe interrotte da un errore imprevisto
 * @param total righe lette dal file
 * @param error messaggio di errore bloccante (importazione non eseguita)
 */
data class ExternalImportResult(
    val imported: Int = 0,
    val converted: Int = 0,
    val toConvert: Int = 0,
    val skipped: Int = 0,
    val failed: Int = 0,
    val total: Int = 0,
    val error: String? = null
) {
    val isSuccess: Boolean get() = error == null && imported > 0
}

/**
 * Scelta dell'utente quando la playlist da importare esiste gia'.
 *
 * [AddToExisting] mantiene il comportamento storico: le tracce vengono accodate
 * alla playlist gia' presente con lo stesso nome. [CreateNew] crea una playlist
 * con un nome libero (es. "Nome (2)"), [Cancel] interrompe l'importazione.
 */
enum class ExistingPlaylistAction { AddToExisting, CreateNew, Cancel }
