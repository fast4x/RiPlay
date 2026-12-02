package it.fast4x.riplay.utils

/**
 * Spaziatura dei testi "parola per parola" (rich sync) nel karaoke.
 *
 * I provider di lyrics sincronizzate (SimpMusic, AMLL TTML DB, LRC enhanced)
 * spezzano la riga in unita' minime: parole per le lingue latine, spesso
 * singoli caratteri/sillabe per giapponese e cinese. I renderer del karaoke
 * uniscono queste unita' con uno spazio, che per le lingue CJK e' sbagliato:
 * "遥 か 遠 く に" invece di "遥か遠くに".
 *
 * Questa funzione decide se tra due unita' consecutive va inserito lo spazio.
 */
fun needsSpaceBetweenWords(previous: String, next: String): Boolean {
    val last = previous.lastOrNull { !it.isWhitespace() } ?: return next.isNotBlank()
    val first = next.firstOrNull { !it.isWhitespace() } ?: return false
    return !(isCjkNoSpace(last) && isCjkNoSpace(first))
}

/** Unisce i testi delle unita' di una riga rispettando la spaziatura CJK. */
fun joinWordsText(words: List<String>): String {
    if (words.isEmpty()) return ""
    if (words.size == 1) return words[0].trim()
    val out = StringBuilder()
    var lastChar: Char? = null
    words.forEach { word ->
        val text = word.trim()
        if (text.isEmpty()) return@forEach
        if (lastChar != null && needsSpaceBetweenWords(lastChar.toString(), text)) out.append(' ')
        out.append(text)
        lastChar = text.last()
    }
    return out.toString()
}

/** Lettere di scritture che NON separano le parole con spazi (han, kana). */
private fun isCjkNoSpace(char: Char): Boolean {
    val code = char.code
    return code in 0x3000..0x30FF ||   // punteggiatura CJK, hiragana, katakana
            code in 0x3400..0x4DBF ||  // CJK unified ideographs extension A
            code in 0x4E00..0x9FFF ||  // CJK unified ideographs
            code in 0xF900..0xFAFF ||  // CJK compatibility ideographs
            code in 0xFF00..0xFFEF     // forme a larghezza piena (katakana, ／)
}
