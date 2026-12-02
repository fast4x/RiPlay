package it.fast4x.amlldb

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Una voce dell'indice di piattaforma (`[platform]/index.jsonl`) della AMLL
 * TTML DB: identifica un file TTML tramite l'ID della piattaforma musicale.
 *
 * L'indice del database e' un JSONL in cui ogni riga ha la forma:
 *
 * ```json
 * {"id":"1983292457","metadata":[["artists",["YOASOBI"]],["musicName",["祝福"]],
 *  ["ncmMusicId",["1983292457"]],["qqMusicId",["001KEjQl07j8DG"]], ...],
 *  "rawLyricFile":"1707033916660-39523898-506d891b.ttml"}
 * ```
 *
 * Lo stesso file puo' comparire piu' volte (storico delle revisioni): il parser
 * tiene l'ULTIMA occorrenza, che e' quella corrente.
 */
data class AmllIndexEntry(
    /** ID del brano NELLA piattaforma della cartella (ncm / qq / am / spotify) */
    val id: String,
    /** cartella del database: [AmllTtmlDb.PLATFORM_NCM] e compagnia */
    val platform: String,
    val title: String,
    val artists: List<String>,
    val albums: List<String>,
    val isrc: String?,
    /** nome del file in `raw-lyrics/` (per ricondurre alla revisione originale) */
    val rawLyricFile: String?
) {

    /** titolo normalizzato (minuscolo, senza accenti/punteggiatura) per il matching */
    val normTitle: String by lazy { AmllMatcher.normalize(title) }

    /** artisti normalizzati, nell'ordine dichiarati nel file */
    val normArtists: List<String> by lazy {
        artists.map { AmllMatcher.normalize(it) }.filter { it.isNotEmpty() }
    }

    /** marcatori di versione presenti nel titolo (live, remix, instrumental...) */
    val versionTags: Set<String> by lazy { AmllMatcher.versionTags(normTitle) }

    val displayArtists: String
        get() = artists.joinToString(", ")

    override fun toString(): String = "$platform/$id - $title - $displayArtists"
}

/**
 * Parser tollerante degli indici JSONL della AMLL TTML DB.
 *
 * Non usa `@Serializable` perche' la struttura `metadata` e' una lista di
 * coppie [chiave, valori] e il formato puo' cambiare: qui leggiamo solo i campi
 * che servono e scartiamo le righe rotte senza interrompere il caricamento.
 */
object AmllIndexParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    fun parse(platform: String, jsonl: String): List<AmllIndexEntry> {
        // LinkedHashMap: l'ultima revisione di un id vince, l'ordine resta stabile
        val byId = LinkedHashMap<String, AmllIndexEntry>()
        jsonl.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line == "null") return@forEach
            val entry = runCatching { parseLine(platform, line) }.getOrNull() ?: return@forEach
            byId[entry.id] = entry
        }
        return byId.values.toList()
    }

    private fun parseLine(platform: String, line: String): AmllIndexEntry? {
        val root = json.parseToJsonElement(line) as? JsonObject ?: return null
        val id = root["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val metadata = metadataMap(root["metadata"])
        val title = metadata["musicName"]?.firstOrNull()?.takeIf { it.isNotBlank() } ?: return null
        return AmllIndexEntry(
            id = id,
            platform = platform,
            title = title,
            artists = metadata["artists"].orEmpty().filter { it.isNotBlank() },
            albums = metadata["album"].orEmpty().filter { it.isNotBlank() },
            isrc = metadata["isrc"]?.firstOrNull()?.takeIf { it.isNotBlank() },
            rawLyricFile = root["rawLyricFile"]?.jsonPrimitive?.contentOrNull
        )
    }

    /** `[["chiave",["valore1","valore2"]], ...]` -> mappa chiave -> valori */
    private fun metadataMap(element: JsonElement?): Map<String, List<String>> {
        val array = element as? JsonArray ?: return emptyMap()
        val out = LinkedHashMap<String, MutableList<String>>()
        array.forEach { pair ->
            val items = pair as? JsonArray ?: return@forEach
            val key = runCatching {
                items.getOrNull(0)?.jsonPrimitive?.contentOrNull
            }.getOrNull() ?: return@forEach
            val values = runCatching { items.getOrNull(1)?.jsonArray }.getOrNull().orEmpty()
                .mapNotNull { it.jsonPrimitive.contentOrNull }
            out.getOrPut(key) { mutableListOf() }.addAll(values)
        }
        return out
    }
}
