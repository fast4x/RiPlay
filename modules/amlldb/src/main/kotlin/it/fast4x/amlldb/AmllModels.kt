package it.fast4x.amlldb

/**
 * Una parola (o sillaba, per le lingue CJK) con i tempi REALI ricavati dal TTML.
 * [endMs] e' sempre >= [startMs]: il parser chiude le parole senza `end`
 * esplicito con l'inizio della parola successiva.
 */
data class AmllWord(
    val text: String,
    val startMs: Long,
    val endMs: Long
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

/** Traduzione (`ttm:role="x-translation"`) o traslitterazione di una riga. */
data class AmllTranslation(
    val lang: String?,
    val text: String
)

/**
 * Una riga del TTML (`<p>`) con le parole sincronizzate e gli extra che il
 * formato AMLL porta con se' (traduzioni, romanizzazione, cantante, coro).
 */
data class AmllLine(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val words: List<AmllWord> = emptyList(),
    val translations: List<AmllTranslation> = emptyList(),
    val romanization: String? = null,
    /** `ttm:agent`: nei duetti distingue i cantanti (v1, v2, ...) */
    val agent: String? = null,
    /** righe di coro / voci di sottofondo (`ttm:role="x-bg"`) */
    val background: List<AmllLine> = emptyList()
)

/**
 * Testo completo estratto da un file TTML della AMLL TTML DB.
 *
 * [meta] contiene le chiavi `<amll:meta>` del file (musicName, artists, album,
 * ncmMusicId / qqMusicId / appleMusicId / spotifyId, isrc, ttmlAuthorGithubLogin
 * ...): sono le stesse informazioni dell'indice e vanno mostrate come credito
 * dell'autore delle lyrics quando si usa il database.
 */
data class AmllLyrics(
    val meta: Map<String, List<String>>,
    val lines: List<AmllLine>
) {

    val musicName: String
        get() = meta["musicName"]?.firstOrNull().orEmpty()

    val artists: List<String>
        get() = meta["artists"].orEmpty()

    val albums: List<String>
        get() = meta["album"].orEmpty()

    val isrc: String?
        get() = meta["isrc"]?.firstOrNull()

    /** Autore della trascrizione (credito richiesto dalla licenza CC0 del db) */
    val author: String?
        get() = meta["ttmlAuthorGithubLogin"]?.firstOrNull()

    /** true se almeno una riga ha i tempi reali parola per parola */
    val hasWordTimings: Boolean
        get() = lines.any { it.words.size > 1 }
}

/** Risultato completo di una ricerca/lettura sulla AMLL TTML DB. */
data class AmllResult(
    /** piattaforma/ID usati per scaricare il file (es. "ncm-lyrics" + "1983292457") */
    val platform: String,
    val id: String,
    val lyrics: AmllLyrics,
    /** LRC classico a righe: `[mm:ss.xx]testo` */
    val lrc: String,
    /** LRC "enhanced" parola per parola: `[mm:ss.xx]<mm:ss.xx>parola ...` */
    val enhancedLrc: String,
    /** testo semplice senza timecode */
    val plain: String
) {
    val title: String get() = lyrics.musicName
    val artists: List<String> get() = lyrics.artists
    val author: String? get() = lyrics.author
}
