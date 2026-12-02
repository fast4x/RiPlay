package it.fast4x.amlldb

import it.fast4x.amlldb.utils.runCatchingCancellable

/**
 * Parser dei file TTML della AMLL TTML DB (https://github.com/amll-dev/amll-ttml-db).
 *
 * Il formato usato dal database e' un TTML semplificato:
 *
 * ```xml
 * <tt ...>
 *   <head><metadata>
 *     <ttm:agent type="person" xml:id="v1"/>
 *     <amll:meta key="musicName" value="..."/>
 *     <amll:meta key="artists" value="..."/>
 *   </metadata></head>
 *   <body dur="03:01.128">
 *     <div begin="00:00.917" end="03:01.128">
 *       <p begin="00:00.917" end="00:03.669" ttm:agent="v1">
 *         <span begin="00:00.917" end="00:01.169">遥</span>
 *         <span begin="00:01.169" end="00:01.385">か</span>
 *         <span ttm:role="x-translation" xml:lang="zh-CN">...</span>
 *         <span ttm:role="x-roman">...</span>
 *       </p>
 *     </div>
 *   </body>
 * </tt>
 * ```
 *
 * Note di implementazione:
 * - i tempi del database sono ASSOLUTI rispetto all'inizio del brano (non
 *   relativi al `<div>` che li contiene), quindi il parser ignora i contenitori;
 * - i valori `begin`/`end` possono essere `hh:mm:ss.mmm`, `mm:ss.mmm`, secondi
 *   (`12.34`), `500ms`, `2.5s`, `1m`, `1h`;
 * - le entita' XML vengono decodificate;
 * - `ttm:role="x-translation"` / `x-roman` / `x-bg` vengono separati dalle
 *   parole cantate (che restano in [AmllLine.words]).
 *
 * Essendo un parser tollerante (nessuna dipendenza XML) un file malformato o
 * parziale non lancia eccezioni: le righe non riconosciute vengono scartate.
 */
object AmllTtmlParser {

    private val metaRegex = Regex("""<amll:meta\b([^>]*?)/?>""", RegexOption.IGNORE_CASE)
    private val lineRegex = Regex(
        """<p\b([^>]*)>(.*?)</p>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )
    private val attrRegex = Regex("""([\w:.-]+)\s*=\s*"([^"]*)"""")
    private val tagRegex = Regex("""<[^>]*>""")
    private val offsetTimeRegex = Regex("""^([\d.]+)(ms|s|m|h)?$""", RegexOption.IGNORE_CASE)

    /** Uno span di primo livello con la sua posizione nel contenuto del `<p>`. */
    private data class SpanNode(
        val attrs: String,
        val inner: String,
        val start: Int,
        val end: Int
    )

    /** Legge un documento TTML e ne restituisce righe + metadati. */
    fun parse(xml: String): AmllLyrics {
        val meta = LinkedHashMap<String, MutableList<String>>()
        metaRegex.findAll(xml).forEach { match ->
            val attrs = attributes(match.groupValues[1])
            val key = attrs["key"]?.takeIf { it.isNotBlank() } ?: return@forEach
            val value = attrs["value"] ?: return@forEach
            meta.getOrPut(key) { mutableListOf() }.add(decodeEntities(value).trim())
        }

        val parsed = ArrayList<AmllLine>()
        lineRegex.findAll(xml).forEach { match ->
            runCatchingCancellable { parseLine(match.groupValues[1], match.groupValues[2]) }
                ?.getOrNull()
                ?.let { parsed.add(it) }
        }

        return AmllLyrics(
            meta = meta.mapValues { it.value.toList() },
            lines = normalize(parsed)
        )
    }

    /** Ordina le righe e chiude le durate mancanti con l'inizio della riga dopo. */
    private fun normalize(lines: List<AmllLine>): List<AmllLine> {
        val sorted = lines.sortedBy { it.startMs }
        return sorted.mapIndexed { index, line ->
            val nextStart = sorted.getOrNull(index + 1)?.startMs
            val end = when {
                line.endMs > line.startMs -> line.endMs
                nextStart != null && nextStart > line.startMs -> nextStart
                else -> line.startMs
            }
            line.copy(endMs = end, words = fillWordEnds(line.words, end), text = line.text.trim())
        }.filter { it.text.isNotEmpty() || it.words.isNotEmpty() }
    }

    /** Chiude le parole senza `end` esplicito con l'inizio della successiva. */
    private fun fillWordEnds(words: List<AmllWord>, lineEndMs: Long): List<AmllWord> {
        if (words.isEmpty()) return words
        val sorted = words.sortedBy { it.startMs }
        return sorted.mapIndexed { index, word ->
            val nextStart = sorted.getOrNull(index + 1)?.startMs
            val end = when {
                word.endMs > word.startMs -> word.endMs
                nextStart != null && nextStart > word.startMs -> nextStart
                else -> lineEndMs.coerceAtLeast(word.startMs)
            }
            if (end == word.endMs) word else word.copy(endMs = end)
        }
    }

    private fun parseLine(attrsRaw: String, innerRaw: String): AmllLine? {
        val attrs = attributes(attrsRaw)
        val begin = parseTime(attrs["begin"]) ?: return null
        val end = parseTime(attrs["end"]) ?: begin

        val inner = stripComments(innerRaw)
        val words = ArrayList<AmllWord>()
        val translations = ArrayList<AmllTranslation>()
        val background = ArrayList<AmllLine>()
        var romanization: String? = null

        topLevelSpans(inner).forEach { span ->
            val spanAttrs = attributes(span.attrs)
            when (spanAttrs["ttm:role"]?.lowercase()) {
                "x-translation" -> {
                    val text = plainText(span.inner)
                    if (text.isNotEmpty())
                        translations.add(AmllTranslation(spanAttrs["xml:lang"], text))
                }

                "x-roman" -> {
                    val text = plainText(span.inner)
                    if (text.isNotEmpty()) romanization = text
                }

                "x-bg" -> {
                    // coro / voce di sottofondo: dentro ci sono span cantati veri
                    val bgWords = ArrayList<AmllWord>()
                    topLevelSpans(span.inner).forEach { bgSpan ->
                        val bgAttrs = attributes(bgSpan.attrs)
                        val start = parseTime(bgAttrs["begin"])
                        val text = decodeEntities(bgSpan.inner).trim()
                        if (start != null && text.isNotEmpty()) {
                            bgWords.add(AmllWord(text, start, parseTime(bgAttrs["end"]) ?: start))
                        }
                    }
                    val bgText = plainText(span.inner)
                    if (bgText.isNotEmpty()) {
                        background.add(
                            AmllLine(startMs = begin, endMs = end, text = bgText, words = bgWords)
                        )
                    }
                }

                else -> {
                    val start = parseTime(spanAttrs["begin"])
                    val text = decodeEntities(span.inner).trim()
                    if (start != null && text.isNotEmpty()) {
                        words.add(AmllWord(text, start, parseTime(spanAttrs["end"]) ?: start))
                    }
                }
            }
        }

        val text = cleanText(sungText(inner))
        if (text.isEmpty() && words.isEmpty()) return null

        return AmllLine(
            startMs = begin,
            endMs = end,
            text = text,
            words = words,
            translations = translations,
            romanization = romanization,
            agent = attrs["ttm:agent"]?.takeIf { it.isNotBlank() },
            background = background
        )
    }

    /**
     * Estrae gli span di PRIMO livello dal contenuto di un `<p>`/`<span>`,
     * gestendo l'annidamento (`x-bg` contiene altri span). Restituisce coppie
     * (attributi, contenuto interno).
     */
    private fun topLevelSpans(inner: String): List<SpanNode> {
        val out = ArrayList<SpanNode>()
        var cursor = 0
        while (true) {
            val open = inner.indexOf("<span", cursor, ignoreCase = true)
            if (open < 0) break
            val attrsEnd = inner.indexOf('>', open)
            if (attrsEnd < 0) break
            // span auto-chiuso: nessun contenuto
            if (inner[attrsEnd - 1] == '/') {
                cursor = attrsEnd + 1
                continue
            }
            val attrs = inner.substring(open + 5, attrsEnd)

            var depth = 1
            var scan = attrsEnd + 1
            var close = -1
            while (scan < inner.length) {
                val nextOpen = inner.indexOf("<span", scan, ignoreCase = true)
                val nextClose = inner.indexOf("</span>", scan, ignoreCase = true)
                if (nextClose < 0) break
                if (nextOpen in 0 until nextClose) {
                    depth++
                    scan = nextOpen + 5
                } else {
                    depth--
                    if (depth == 0) {
                        close = nextClose
                        break
                    }
                    scan = nextClose + 7
                }
            }
            if (close < 0) break
            out.add(
                SpanNode(
                    attrs = attrs,
                    inner = inner.substring(attrsEnd + 1, close),
                    start = open,
                    end = close + 7
                )
            )
            cursor = close + 7
        }
        return out
    }

    /** Testo "pulito" di un frammento XML: via i tag, entita' decodificate. */
    private fun plainText(fragment: String): String =
        decodeEntities(tagRegex.replace(stripComments(fragment), " "))
            .replace(Regex("\\s+"), " ")
            .trim()

    /**
     * Testo CANTATO di una riga: tutto il contenuto del `<p>` meno gli span
     * "non cantati" (`x-translation`, `x-roman`, `x-bg`) e i tag. Include i nodi
     * di testo tra uno span e l'altro, dove i file TTML mettono gli spazi delle
     * lingue occidentali (`</span> <span>`).
     */
    private fun sungText(inner: String): String {
        val spans = topLevelSpans(inner)
        if (spans.isEmpty()) return decodeEntities(tagRegex.replace(inner, " ")).replace(Regex("\\s+"), " ")
        val out = StringBuilder()
        var cursor = 0
        spans.forEach { span ->
            if (span.start > cursor) out.append(inner, cursor, span.start)
            val role = attributes(span.attrs)["ttm:role"]?.lowercase()
            if (role != "x-translation" && role != "x-roman" && role != "x-bg") {
                out.append(span.inner)
            }
            cursor = span.end
        }
        if (cursor < inner.length) out.append(inner, cursor, inner.length)
        return decodeEntities(tagRegex.replace(out, " "))
    }

    /**
     * Compatta gli spazi del testo cantato mantenendo la fedelta' per le lingue
     * CJK: un file TTML indentato introduce a capo e indentazione tra gli span,
     * ma tra due caratteri giapponesi/cinesi lo spazio non va messo.
     */
    private fun cleanText(raw: String): String {
        val parts = raw.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return ""
        val out = StringBuilder(parts[0])
        for (index in 1 until parts.size) {
            val previous = out.last()
            val next = parts[index].first()
            if (!(isCjkNoSpace(previous) && isCjkNoSpace(next))) out.append(' ')
            out.append(parts[index])
        }
        return out.toString()
    }

    /**
     * Scritture che non separano le parole con spazi (han, kana). Duplicata in
     * `composeApp/commonMain/.../WordSpacing.kt` perche' il modulo e' JVM puro e
     * non puo' dipendere dal codice UI.
     */
    private fun isCjkNoSpace(char: Char): Boolean {
        val code = char.code
        return code in 0x3000..0x30FF ||
                code in 0x3400..0x4DBF ||
                code in 0x4E00..0x9FFF ||
                code in 0xF900..0xFAFF ||
                code in 0xFF00..0xFFEF
    }

    private fun stripComments(xml: String): String =
        if (xml.contains("<!--")) xml.replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), " ")
        else xml

    private fun attributes(raw: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        attrRegex.findAll(raw).forEach { map[it.groupValues[1]] = it.groupValues[2] }
        return map
    }

    /**
     * Converte un time expression TTML in millisecondi.
     * Supporta `hh:mm:ss.mmm`, `mm:ss.mmm`, secondi nudi e unita' (`300ms`, `2.5s`, `1m`, `1h`).
     */
    fun parseTime(raw: String?): Long? {
        val value = raw?.trim()?.replace(',', '.')?.takeIf { it.isNotEmpty() } ?: return null
        if (value.contains(':')) {
            val parts = value.split(':')
            val secondsIndex = parts.lastIndex
            val seconds = parts[secondsIndex].toDoubleOrNull() ?: return null
            return when (secondsIndex) {
                1 -> {
                    val minutes = parts[0].toDoubleOrNull() ?: return null
                    (minutes * 60_000.0).toLong() + (seconds * 1_000.0).toLong()
                }

                2 -> {
                    val hours = parts[0].toDoubleOrNull() ?: return null
                    val minutes = parts[1].toDoubleOrNull() ?: return null
                    (hours * 3_600_000.0).toLong() +
                            (minutes * 60_000.0).toLong() +
                            (seconds * 1_000.0).toLong()
                }

                else -> null
            }
        }
        val match = offsetTimeRegex.matchEntire(value) ?: return null
        val number = match.groupValues[1].toDoubleOrNull() ?: return null
        return when (match.groupValues[2].lowercase()) {
            "ms" -> number.toLong()
            "h" -> (number * 3_600_000.0).toLong()
            "m" -> (number * 60_000.0).toLong()
            else -> (number * 1_000.0).toLong()
        }
    }

    /** Decodifica le entita' XML/HTML piu' comuni (incluse quelle numeriche). */
    fun decodeEntities(text: String): String {
        if (!text.contains('&')) return text
        val named = text
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&lt;", "\u003C")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
        if (!named.contains("&#")) return named
        return Regex("""&#(x?)([0-9A-Fa-f]+);""").replace(named) { match ->
            val radix = if (match.groupValues[1].isNotEmpty()) 16 else 10
            val code = match.groupValues[2].toIntOrNull(radix)
            if (code == null) match.value else code.toChar().toString()
        }
    }
}
