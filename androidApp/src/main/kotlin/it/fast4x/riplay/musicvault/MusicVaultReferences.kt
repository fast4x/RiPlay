package it.fast4x.riplay.musicvault

/**
 * Utility pure (senza dipendenze Android) per interpretare i riferimenti
 * salvati in `Song.musicVaultFileName` / `Song.musicVaultThumbnailFileName`.
 *
 * Un riferimento può essere:
 *  - un nome file relativo alla cartella Vault ("canzone_abc123.mp3");
 *  - un path assoluto ("/storage/.../canzone_abc123.mp3");
 *  - un URI `file://`;
 *  - un URI SAF (`content://.../document/primary%3AMusic%2Fcanzone_abc123.mp3`).
 *
 * Da qui si ricava il nome del file per la ricerca di recupero quando il
 * riferimento salvato non è più risolvibile (device cambiato, albero SAF
 * cambiato, file spostato, ripristino di un backup, ecc.).
 */

private val VAULT_THUMBNAIL_EXTENSIONS =
    setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")

/** true se il nome file (o il riferimento) è una thumbnail del Vault. */
fun isVaultThumbnailFileName(fileName: String): Boolean =
    fileName.trim().substringAfterLast('/').substringAfterLast('.').lowercase() in
        VAULT_THUMBNAIL_EXTENSIONS

/**
 * Nome file ricavabile da un riferimento del Vault (nome, path o URI).
 * Per gli URI SAF il nome è l'ultimo segmento del documentId decodificato.
 */
fun vaultFileNameFromReference(reference: String): String {
    val raw = reference.trim()
    if (raw.isEmpty()) return ""

    if (raw.startsWith("content://")) {
        val decoded = percentDecodeVaultSegment(raw.substringAfterLast('/'))
        return decoded.substringAfter(':').substringAfterLast('/').trim()
    }

    val withoutQuery = raw.substringBefore('?').substringBefore('#')
    val decoded = if (withoutQuery.startsWith("file://")) {
        percentDecodeVaultSegment(withoutQuery)
    } else {
        withoutQuery
    }
    return decoded.substringAfterLast('/').substringAfterLast('\\').trim()
}

/**
 * true se [fileName] sembra essere il file (audio o thumbnail) del brano
 * [songId]. I nomi generati da RiPlay terminano con `_<songId>` (o
 * `_<songId>_thumb` per la copertina); quelli legacy di yt-dlp con
 * `[<songId>]`. Sono accettati anche i nomi con suffisso di deduplica
 * (`_1`, `_2`, ...) creati dal ripristino dei backup.
 *
 * Il confronto avviene solo sul nome e richiede che l'id sia delimitato da
 * caratteri non alfanumerici, per non confondere id che sono prefissi di altri.
 */
fun vaultFileNameMatchesSongId(
    fileName: String,
    songId: String,
    forThumbnail: Boolean,
): Boolean {
    val id = songId.trim()
    if (id.isEmpty()) return false

    val base = fileName.trim().substringAfterLast('/').substringAfterLast('\\')
    if (base.isEmpty() || '.' !in base) return false
    if (isVaultThumbnailFileName(base) != forThumbnail) return false

    var stem = base.substringBeforeLast('.')
    if (forThumbnail && stem.endsWith("_thumb", ignoreCase = true)) {
        stem = stem.dropLast("_thumb".length)
    }

    val candidates = buildList {
        add(id)
        sanitizeVaultSongId(id).takeIf { it.isNotBlank() && it != id }?.let(::add)
    }
    return candidates.any { candidate -> containsSongIdToken(stem, candidate) }
}

/** Stessa sanitizzazione usata da chi genera i nomi file del Vault. */
fun sanitizeVaultSongId(raw: String): String =
    raw.map { ch ->
        if (ch.isLetterOrDigit() || ch == '-' || ch == '_') ch else '_'
    }.joinToString("").take(64).ifBlank { "song" }

private fun containsSongIdToken(stem: String, id: String): Boolean {
    var index = stem.indexOf(id, ignoreCase = true)
    while (index >= 0) {
        val before = stem.getOrNull(index - 1)
        val after = stem.getOrNull(index + id.length)
        val beforeOk = before == null || !before.isLetterOrDigit()
        val afterOk = after == null || !after.isLetterOrDigit()
        if (beforeOk && afterOk) return true
        index = stem.indexOf(id, index + 1, ignoreCase = true)
    }
    return false
}

private fun percentDecodeVaultSegment(segment: String): String {
    if ('%' !in segment) return segment
    val out = java.io.ByteArrayOutputStream(segment.length)
    var index = 0
    while (index < segment.length) {
        val ch = segment[index]
        if (ch == '%' && index + 2 < segment.length) {
            val hi = segment[index + 1].digitToIntOrNull(16)
            val lo = segment[index + 2].digitToIntOrNull(16)
            if (hi != null && lo != null) {
                out.write((hi shl 4) or lo)
                index += 3
                continue
            }
        }
        val bytes = ch.toString().toByteArray(Charsets.UTF_8)
        out.write(bytes, 0, bytes.size)
        index++
    }
    return out.toString("UTF-8")
}
