package it.fast4x.riplay.session

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI

/** Immagine cover pronta per essere servita agli ospiti. */
internal data class CoverImage(val bytes: ByteArray, val contentType: String)

/**
 * Risoluzione cover lato host per la pagina ospite.
 *
 * Ordine:
 * 1. [SessionHostBridge.cover]: cover locali dell'host (file / content://).
 * 2. download di [SessionTrack.coverUrl] se http(s) (l'host di solito ha
 *    Internet, anche quando il telefono ospite e' in una LAN senza uscita).
 *
 * Tutto e' in cache LRU in memoria (chiave id+url): la pagina ospite chiede
 * /session/{code}/cover?t=<id> e il browser puo' anche cachare la risposta.
 */
internal object SessionCovers {

    private const val MAX_BYTES = 3 * 1024 * 1024
    private const val CACHE_CAPACITY = 48
    private const val CONNECT_TIMEOUT_MS = 2_500
    private const val READ_TIMEOUT_MS = 3_500

    private val cache = object : LinkedHashMap<String, CoverImage>(CACHE_CAPACITY, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CoverImage>?): Boolean =
            size > CACHE_CAPACITY
    }

    private val lock = Any()

    suspend fun load(host: SessionHostBridge, track: SessionTrack): CoverImage? {
        val key = track.id + "|" + (track.coverUrl ?: "")
        synchronized(lock) { cache[key] }?.let { return it }
        val image = withContext(Dispatchers.IO) {
            hostBytes(host, track) ?: remoteBytes(track.coverUrl)
        } ?: return null
        synchronized(lock) { cache[key] = image }
        return image
    }

    private fun hostBytes(host: SessionHostBridge, track: SessionTrack): CoverImage? {
        val bytes = runCatching { host.cover(track) }.getOrNull() ?: return null
        if (bytes.isEmpty() || bytes.size > MAX_BYTES) return null
        return CoverImage(bytes, guessContentType(bytes))
    }

    private fun remoteBytes(raw: String?): CoverImage? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        val url = runCatching { URI(text).toURL() }.getOrNull() ?: return null
        if (url.protocol != "http" && url.protocol != "https") return null
        if (url.host.isNullOrBlank()) return null

        val conn = runCatching { url.openConnection() as HttpURLConnection }.getOrNull() ?: return null
        try {
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.instanceFollowRedirects = true
            conn.requestMethod = "GET"
            conn.setRequestProperty("Accept", "image/webp,image/png,image/jpeg,image/*;q=0.8")
            conn.setRequestProperty("User-Agent", "RiPlay-Session/1.0")
            if (conn.responseCode !in 200..299) return null
            val headerType = conn.contentType
                ?.substringBefore(';')
                ?.trim()
                ?.lowercase()
                .orEmpty()
            if (headerType.isNotEmpty() && !headerType.startsWith("image/")) return null
            if (conn.contentLengthLong > MAX_BYTES) return null
            val bytes = conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > MAX_BYTES) return null
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            }
            if (bytes.isEmpty() || bytes.size > MAX_BYTES) return null
            val type = if (headerType.startsWith("image/")) headerType else guessContentType(bytes)
            return CoverImage(bytes, type)
        } catch (_: Throwable) {
            return null
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    private fun guessContentType(bytes: ByteArray): String {
        fun at(i: Int): Int = if (i < bytes.size) bytes[i].toInt() and 0xFF else -1
        return when {
            at(0) == 0x89 && at(1) == 0x50 && at(2) == 0x4E && at(3) == 0x47 -> "image/png"
            at(0) == 0xFF && at(1) == 0xD8 -> "image/jpeg"
            at(0) == 0x47 && at(1) == 0x49 && at(2) == 0x46 -> "image/gif"
            at(0) == 0x52 && at(1) == 0x49 && at(2) == 0x46 && at(3) == 0x46 &&
                at(8) == 0x57 && at(9) == 0x45 && at(10) == 0x42 && at(11) == 0x50 -> "image/webp"
            else -> "image/jpeg"
        }
    }
}
