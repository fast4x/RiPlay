package it.fast4x.amlldb

import java.text.Normalizer

/**
 * Match "per titolo + artista" tra una canzone suonata in RiPlay (che arriva da
 * YouTube, quindi senza ID delle piattaforme musicali cinesi/occidentali) e le
 * voci dell'indice della AMLL TTML DB.
 *
 * Strategia (deliberatamente semplice e senza dipendenze):
 * 1. normalizzazione aggressiva (NFKC, minuscolo, accenti rimossi, punteggiatura
 *    via, spazi compattati);
 * 2. varianti del titolo (titolo "pulito" senza parentesi, senza suffisso dopo
 *    " - ", forma "Artista - Titolo", senza "feat."), es.
 *    "Song - Remastered 2011" -> "song";
 * 3. similarita' 0..1: uguaglianza > contenimento > sovrapposizione di token >
 *    distanza di edit (solo per titoli compatti: CJK o parola singola, dove la
 *    tokenizzazione per spazi non dice nulla e un refuso rompe il match);
 * 4. punteggio = 0.62 * titolo + 0.38 * artista, con bonus album e PENALITA'
 *    quando brano e risultati dichiarano "versioni" diverse (live/remix/
 *    instrumental/...): evita di mostrare i testi della versione studio per un
 *    video live o viceversa;
 * 5. soglie minime: sotto queste il brano viene ignorato.
 *
 * Il costo di una ricerca sull'intero indice (decine di migliaia di voci) e'
 * dell'ordine di pochi millisecondi: non serve un indice invertito.
 */
object AmllMatcher {

    /** compatibilita' del titolo sotto la quale il match viene scartato */
    const val MIN_TITLE_SCORE = 0.62

    /** punteggio complessivo minimo per accettare un risultato */
    const val MIN_TOTAL_SCORE = 0.68

    /** penalita' applicata quando le "versioni" (live/remix/...) non combaciano */
    private const val VERSION_MISMATCH_PENALTY = 0.12

    /** risultato di una ricerca */
    data class Match(
        val entry: AmllIndexEntry,
        val titleScore: Double,
        val artistScore: Double,
        val albumBonus: Double = 0.0,
        val versionPenalty: Double = 0.0
    ) {
        val score: Double
            get() = TITLE_WEIGHT * titleScore + ARTIST_WEIGHT * artistScore +
                    albumBonus + versionPenalty
    }

    private const val TITLE_WEIGHT = 0.62
    private const val ARTIST_WEIGHT = 0.38

    private val bracketRegex = Regex("\\([^)]*\\)|\\[[^]]*]|【[^】]*】")
    private val featRegex = Regex("\\s+(feat|ft|featuring)\\b.*$", RegexOption.IGNORE_CASE)
    private val dashRegex = Regex("\\s+[-–—]\\s+")
    private val nonWordRegex = Regex("[^\\p{L}\\p{N}\\s]")
    private val spacesRegex = Regex("\\s+")
    private val combiningMarksRegex = Regex("\\p{Mn}+")

    /**
     * Marcatori che identificano una VERSIONE DIVERSA dello stesso brano: se il
     * video e l'entry non concordano su questi, i testi non sono sincronizzati
     * (intro/assolo diversi), quindi il match va penalizzato.
     */
    private val versionRegex = Regex(
        "\\b(live|remix|remaster(?:ed)?|acoustic|instrumental|karaoke|cover|nightcore|sped up|slowed|8d|demo|extended|orchestral|piano|a cappella|acapella)\\b",
        RegexOption.IGNORE_CASE
    )

    /** Insieme dei marcatori di versione presenti in una stringa normalizzata. */
    fun versionTags(normalized: String): Set<String> =
        if (normalized.isEmpty()) emptySet()
        else versionRegex.findAll(normalized).map { it.value.lowercase() }.toSet()

    /**
     * Minuscolo, NFKC (forme a larghezza piena, legature, apici tipografici),
     * senza accenti, senza punteggiatura, spazi singoli.
     */
    fun normalize(raw: String): String {
        if (raw.isBlank()) return ""
        // NFKC prima di tutto: "ＬＯＶＥ" -> "LOVE", "ﬁne" -> "fine", spazio ideografico -> spazio
        val compat = Normalizer.normalize(raw, Normalizer.Form.NFKC)
            .lowercase()
            .replace('\u2019', '\'')   // apice tipografico -> apostrofo
            .replace('\u2018', '\'')
            .replace("'", "")          // "don't" -> "dont": nel database e' scritto in entrambi i modi
        val stripped = Normalizer.normalize(compat, Normalizer.Form.NFD)
            .replace(combiningMarksRegex, "")
        // & e / diventano spazi: restano token separati
        val cleaned = stripped.replace('&', ' ').replace('/', ' ')
        return nonWordRegex.replace(cleaned, " ")
            .replace(spacesRegex, " ")
            .trim()
    }

    /**
     * Varianti del titolo usate per il confronto (dalla piu' fedele alla piu'
     * permissiva). [artist] serve a riconoscere i titoli YouTube nella forma
     * "Artista - Titolo", frequentissima e altrimenti impossibile da agganciare
     * al titolo "pulito" del database.
     */
    fun titleVariants(title: String, artist: String = ""): List<String> {
        val raw = title.trim()
        val out = LinkedHashSet<String>()
        normalize(raw).takeIf { it.isNotEmpty() }?.let { out.add(it) }

        val withoutBrackets = normalize(bracketRegex.replace(raw, " "))
        if (withoutBrackets.isNotEmpty()) out.add(withoutBrackets)

        // "Artista - Titolo": il titolo vero e' cio' che segue il separatore e
        // il prefisso uguale all'artista va tolto (nel db non c'e'). Si parte
        // dal titolo senza parentesi, cosi' "Artista - Titolo (Official Video)"
        // diventa esattamente "Titolo".
        var stripped = bracketRegex.replace(raw, " ").trim()
        if (artist.isNotBlank()) {
            val artistPrefix = Regex(
                "^\\s*${Regex.escape(artist.trim())}\\s*[-–—:|]\\s*",
                RegexOption.IGNORE_CASE
            )
            stripped = artistPrefix.replace(stripped, "")
        }
        normalize(stripped).takeIf { it.isNotEmpty() }?.let { out.add(it) }

        // segmenti separati da " - ": coprono "Titolo - Remastered 2011",
        // "Titolo - Tema", "Artista - Titolo"
        val segments = dashRegex.split(stripped)
            .map { normalize(it) }
            .filter { it.isNotEmpty() }
        if (segments.size > 1) {
            out.add(segments.first())
            out.add(segments.last())
            segments.forEach { out.add(it) }
        }

        // "feat." / "ft." / "featuring" fuori parentesi: tutto cio' che segue
        // e' un featuring e peggiora il matching con il titolo del database
        val withoutFeat = normalize(featRegex.replace(raw, ""))
        if (withoutFeat.isNotEmpty()) out.add(withoutFeat)

        return out.toList()
    }

    /** Similarita' 0..1 tra due stringhe gia' normalizzate. */
    fun similarity(a: String, b: String): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0

        var best = maxOf(containsScore(a, b), tokenScore(a, b))

        // Refusi e varianti di scrittura: il confronto per caratteri si usa SOLO
        // quando la tokenizzazione non aiuta (titoli compatti: CJK senza spazi o
        // una sola parola). Con due o piu' parole il rischio di confondere
        // "song a" con "song b" sarebbe troppo alto.
        if (best < MIN_TITLE_SCORE && a.none { it == ' ' } && b.none { it == ' ' }) {
            best = maxOf(best, editSimilarity(a, b))
        }
        return best
    }

    /** Contenimento (con bonus sulla lunghezza relativa). */
    private fun containsScore(a: String, b: String): Double {
        if (!a.contains(b) && !b.contains(a)) return 0.0
        val shorter = minOf(a.length, b.length)
        val longer = maxOf(a.length, b.length)
        return 0.72 + 0.23 * (shorter.toDouble() / longer.toDouble())
    }

    /** Sovrapposizione di token: Jaccard + containment. */
    private fun tokenScore(a: String, b: String): Double {
        val setA = a.split(' ').filter { it.isNotEmpty() }.toSet()
        val setB = b.split(' ').filter { it.isNotEmpty() }.toSet()
        if (setA.isEmpty() || setB.isEmpty()) return 0.0
        val common = setA.count { it in setB }
        if (common == 0) return 0.0
        val jaccard = common.toDouble() / (setA + setB).size
        val containment = common.toDouble() / minOf(setA.size, setB.size).toDouble()
        return 0.45 * jaccard + 0.35 * containment
    }

    /**
     * Punteggio dell'artista: conta la POSIZIONE nell'entry. Il primo artista
     * vale pieno; un featuring vale meno (un remix con l'ospite non e' la stessa
     * registrazione).
     */
    private fun artistScore(entry: AmllIndexEntry, artistNorm: String): Double {
        if (artistNorm.isEmpty()) return 0.45
        val exactIndex = entry.normArtists.indexOfFirst { it == artistNorm }
        if (exactIndex == 0) return 1.0
        if (exactIndex > 0) return 0.85
        entry.normArtists.forEachIndexed { index, candidate ->
            if (similarity(candidate, artistNorm) >= 0.9) return if (index == 0) 0.9 else 0.8
        }
        return entry.normArtists.maxOfOrNull { similarity(it, artistNorm) } ?: 0.0
    }

    /**
     * Similarita' basata sulla distanza di edit (Levenshtein): copre refusi e
     * varianti ortografiche ("blueming"/"blumming", "夜に駆ける"/"夜駆ける").
     * I pre-filtri su lunghezza tengono il costo sotto controllo.
     */
    private fun editSimilarity(a: String, b: String): Double {
        val longer = maxOf(a.length, b.length)
        val shorter = minOf(a.length, b.length)
        if (shorter < 4 || longer > 48) return 0.0
        // lunghezze troppo diverse: non e' un refuso, sono stringhe diverse
        if (longer - shorter > (longer * 0.35).toInt().coerceAtLeast(2)) return 0.0
        val distance = levenshtein(a, b)
        return ((1.0 - distance.toDouble() / longer) * 0.9).coerceIn(0.0, 1.0)
    }

    /** Distanza di Levenshtein con due righe di appoggio. */
    private fun levenshtein(a: String, b: String): Int {
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            val charA = a[i - 1]
            for (j in 1..b.length) {
                val cost = if (charA == b[j - 1]) 0 else 1
                current[j] = minOf(
                    previous[j] + 1,          // cancellazione
                    current[j - 1] + 1,       // inserimento
                    previous[j - 1] + cost    // sostituzione
                )
            }
            val swap = previous
            previous = current
            current = swap
        }
        return previous[b.length]
    }

    /**
     * Migliore corrispondenza tra la query (titolo + artista, eventualmente
     * album) e le voci dell'indice. Restituisce null se nulla supera le soglie.
     */
    fun best(
        title: String,
        artist: String,
        album: String? = null,
        entries: List<AmllIndexEntry>
    ): Match? = rank(title, artist, album, entries, limit = 1).firstOrNull()

    /**
     * Candidati ordinati per punteggio decrescente.
     *
     * Con le soglie di default restituisce solo i match "accettabili"; abbassando
     * [minTitleScore]/[minScore] serve a capire *perche'* un brano non viene
     * trovato (diagnostica: quali voci si avvicinano di piu').
     */
    fun rank(
        title: String,
        artist: String,
        album: String? = null,
        entries: List<AmllIndexEntry>,
        limit: Int = 5,
        minTitleScore: Double = MIN_TITLE_SCORE,
        minScore: Double = MIN_TOTAL_SCORE
    ): List<Match> {
        val variants = titleVariants(title, artist)
        if (variants.isEmpty() || entries.isEmpty()) return emptyList()
        val artistNorm = normalize(artist)
        val albumNorm = normalize(album.orEmpty())
        // "versione" dichiarata dal brano in riproduzione (live, remix, ...)
        val queryVersionTags = versionTags(normalize(title))

        val matches = ArrayList<Match>()
        entries.forEach { entry ->
            val titleScore = variants.maxOf { similarity(it, entry.normTitle) }
            if (titleScore < minTitleScore) return@forEach

            val artistScore = artistScore(entry, artistNorm)

            // l'album e' solo un tie-breaker: non penalizza mai un match valido
            val albumBonus = if (albumNorm.isNotEmpty() &&
                entry.albums.any { similarity(normalize(it), albumNorm) >= 0.85 }
            ) 0.04 else 0.0

            // versioni diverse (studio vs live, remix, strumentale...) = testi non
            // sincronizzati: penalita', non esclusione (a volte l'unica versione
            // disponibile nel database e' quella sbagliata, meglio che niente)
            val versionPenalty = if (queryVersionTags == entry.versionTags) 0.0 else {
                val mismatch = (queryVersionTags - entry.versionTags) +
                        (entry.versionTags - queryVersionTags)
                -VERSION_MISMATCH_PENALTY * minOf(mismatch.size, 2)
            }

            val candidate = Match(entry, titleScore, artistScore, albumBonus, versionPenalty)
            if (candidate.score < minScore) return@forEach
            matches.add(candidate)
        }

        return matches
            .sortedWith(
                compareByDescending<Match> { it.score }
                    // a parita' di punteggio preferisci l'id "semplice" (piu' vecchio)
                    .thenBy { it.entry.id.length }
            )
            .take(limit)
    }
}
