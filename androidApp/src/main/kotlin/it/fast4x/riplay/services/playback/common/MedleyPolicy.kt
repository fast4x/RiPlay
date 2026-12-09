package it.fast4x.riplay.services.playback.common

data class MedleyDecision(
    val shouldSkip: Boolean,
    val mediaId: String? = null,
)

/**
 * Valuta un tick della modalità medley ("Medley duration" = durata massima di
 * riproduzione di ogni brano prima di passare al successivo, 0 = disattivata).
 *
 * Regole:
 *  - [limitSeconds] <= 0 disattiva la modalità: nessun salto, nessun timer;
 *  - nessun salto se il player non sta suonando (in pausa la posizione è ferma
 *    e il brano non deve cambiare sotto il dito dell'utente);
 *  - un solo salto per brano entro [skipRetryMs]: la posizione del nuovo brano
 *    può non essere ancora riallineata (soprattutto con il motore online, dove
 *    arriva dalla WebView) e senza guard si innescherebbe una raffica di
 *    handlePlayNext;
 *  - dopo il cooldown il salto viene ritentato sullo stesso brano: handlePlayNext
 *    ha un debounce interno di 2s e può aver ignorato la prima richiesta.
 */
fun evaluateMedleyTick(
    isPlaying: Boolean,
    mediaId: String?,
    positionMs: Long,
    limitSeconds: Int,
    lastSkippedMediaId: String?,
    lastSkipAtMs: Long,
    nowMs: Long,
    skipRetryMs: Long,
): MedleyDecision {
    if (limitSeconds <= 0) return MedleyDecision(shouldSkip = false)
    if (!isPlaying) return MedleyDecision(shouldSkip = false)
    if (mediaId == null) return MedleyDecision(shouldSkip = false)
    if (positionMs < limitSeconds * 1000L) return MedleyDecision(shouldSkip = false)

    val justSkipped = mediaId == lastSkippedMediaId && nowMs - lastSkipAtMs < skipRetryMs
    return if (justSkipped) {
        MedleyDecision(shouldSkip = false)
    } else {
        MedleyDecision(shouldSkip = true, mediaId = mediaId)
    }
}
