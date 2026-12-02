# Modulo `simpmusiclyrics`

Client del servizio **SimpMusic Lyrics** (`https://api-lyrics.simpmusic.org`):
rich sync (testi parola per parola con tempi reali) indicizzato per **videoId
YouTube**. Usato da Android (`fetchLyricsIfNeeded`) e desktop
(`DesktopLyricsRepository`).

## Perche' c'e' un livello di throttling

L'API e' **pubblica e senza chiave**, quindi soggetta a rate limit per IP: in
caso di troppe richieste risponde

```
429 {"success":false,"error":{"code":429,"reason":"Too many requests, please try again later"}}
```

Il problema pratico: la stessa canzone viene chiesta quasi contemporaneamente da
piu' superfici (player, PiP, overlay lyrics, pannello testi desktop) e RiPlay
ritenta quando la UI si ricompone. Il risultato era una raffica di chiamate
identiche e il conseguente 429.

`SimpMusicClient` ora evita tutto questo **dentro il modulo**, quindi vale sia
per Android sia per desktop:

| Meccanismo | Comportamento |
|---|---|
| cache dei risultati | un esito (anche "nessun testo") resta valido 10 minuti: nessuna nuova richiesta HTTP |
| single-flight per brano | richieste concorrenti sullo stesso `mediaId` vengono serializzate; le successive leggono la cache |
| blocco globale su 429 | rispetta `Retry-After` (default 5 minuti, massimo 30): le chiamate ritornano subito **senza toccare la rete** |
| cooldown per brano | un errore generico (rete/timeout/5xx) blocca solo quel brano per 60 s |
| brani locali | `mediaId` con prefisso `local:` non viene nemmeno chiamato (il videoId non esiste) |

## API

```kotlin
val result: Result<LyricsResponse>? = SimpMusicClient.lyrics(videoId)
// null -> coroutine cancellata (nessuna cache sporcata)
result?.onSuccess { response -> /* rich sync disponibile? */ }
result?.onFailure { error ->
    if (error is SimpMusicThrottledException) {
        // richiesta NON effettuata: l'API e' in rate limit o il brano e' in cooldown
        println("riprova tra ${error.retryAfterMs / 1000}s")
    }
}

SimpMusicClient.isRateLimited          // true se l'API ha risposto 429 di recente
SimpMusicClient.rateLimitRemainingMs   // ms mancanti allo sblocco
SimpMusicClient.resetThrottling()      // azzera blocchi e cache (debug / cambio proxy)
```

`SimpMusicThrottledException` e' deliberatamente un "provider temporaneamente non
disponibile": i chiamanti devono passare al provider successivo (AMLL TTML DB,
LRCLib, KuGou) **senza mostrare un errore all'utente**.
