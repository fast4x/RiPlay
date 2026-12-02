package it.fast4x.amlldb

/**
 * Conversioni dal modello TTML ai formati gia' usati dalla pipeline lyrics di
 * RiPlay (Android e desktop leggono entrambi LRC a righe e LRC "enhanced" con i
 * tempi per parola).
 */

/** `mm:ss.cc` (centesimi): il formato atteso dai parser LRC/karaoke di RiPlay. */
internal fun formatLrcTime(ms: Long): String {
    val total = ms.coerceAtLeast(0L)
    val minutes = total / 60_000L
    val seconds = (total % 60_000L) / 1_000L
    val centis = (total % 1_000L) / 10L
    return buildString {
        append(minutes.toString().padStart(2, '0'))
        append(':')
        append(seconds.toString().padStart(2, '0'))
        append('.')
        append(centis.toString().padStart(2, '0'))
    }
}

/**
 * Neutralizza i caratteri che romperebbero il parsing LRC (`<` e `>` delimitano
 * i timestamp delle parole, gli a capo chiudono la riga).
 */
private fun escapeForLrc(text: String): String =
    text.replace("<", "\u2039")
        .replace(">", "\u203A")
        .replace("\r", " ")
        .replace("\n", " ")

/** Testo semplice (nessun timecode), una riga per riga di lyrics. */
fun AmllLyrics.toPlainLyrics(): String =
    lines.joinToString("\n") { it.text.trim() }.trim()

/**
 * LRC classico a righe: `[mm:ss.xx]testo`.
 * Usabile come `Lyrics.synced` (sincronizzazione per riga).
 */
fun AmllLyrics.toLrc(): String =
    lines.joinToString("\n") { line ->
        "[${formatLrcTime(line.startMs)}]${escapeForLrc(line.text.trim())}"
    }

/**
 * LRC "enhanced" (rich sync) con i tempi REALI di ogni parola:
 * `[mm:ss.xx]<mm:ss.xx>parola<mm:ss.xx>parola ...`
 *
 * E' il formato consumato da `LRCLyricsKaraokeParser` (Android) e da
 * `parseRichSyncLyrics` (desktop), quindi si innesta senza modifiche ai renderer.
 * Le righe senza tempi per parola restano righe semplici.
 */
fun AmllLyrics.toEnhancedLrc(): String =
    lines.joinToString("\n") { line ->
        val words = line.words.filter { it.text.isNotBlank() }
        val head = "[${formatLrcTime(line.startMs)}]"
        if (words.size <= 1) {
            head + escapeForLrc(line.text.trim())
        } else {
            buildString {
                append(head)
                words.forEachIndexed { index, word ->
                    if (index > 0) append(' ')
                    append('<').append(formatLrcTime(word.startMs)).append('>')
                    append(escapeForLrc(word.text))
                }
            }
        }
    }

/** Riga di traduzione principale (se presente), utile per la UI. */
fun AmllLine.translationText(): String? = translations.firstOrNull()?.text
