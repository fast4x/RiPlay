package it.fast4x.simpmusiclyrics

/**
 * Eccezione "di comodo" usata quando la richiesta a SimpMusic NON viene
 * effettuata perche' l'API e' in rate limit (429) o perche' lo stesso brano e'
 * gia' stato richiesto da poco.
 *
 * I chiamanti (vedi `fetchLyricsIfNeeded` su Android e `DesktopLyricsRepository`
 * su desktop) la trattano come "provider temporaneamente non disponibile":
 * passano al provider successivo senza mostrare un errore all'utente.
 *
 * @property retryAfterMs millisecondi mancanti prima di poter riprovare
 */
class SimpMusicThrottledException(
    val retryAfterMs: Long,
    message: String = "SimpMusic: richiesta non ripetuta, riprova tra ${retryAfterMs / 1000}s"
) : IllegalStateException(message)
