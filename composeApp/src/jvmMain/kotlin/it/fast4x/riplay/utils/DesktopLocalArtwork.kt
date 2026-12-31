package it.fast4x.riplay.utils

import it.fast4x.riplay.commonutils.LOCAL_KEY_PREFIX
import it.fast4x.riplay.data.models.Song
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Ricerca della copertina per i brani locali importati su desktop:
 *  - immagine con lo stesso nome del file audio (canzone.jpg/png/webp...);
 *  - immagine tipica della cartella (cover/folder/front/album/artwork);
 *  - artwork incorporato nei tag del file (MP3/FLAC/M4A/OGG...) tramite
 *    jaudiotagger, estratto una sola volta in `~/.riplay/local-artwork`.
 *
 * Tutto viene eseguito su IO e in caso di errore restituisce null (la UI
 * mostra il segnaposto con la nota musicale).
 */
object DesktopLocalArtwork {

    private val IMAGE_EXTENSIONS = listOf("jpg", "jpeg", "png", "webp", "bmp")
    private val FOLDER_NAMES = listOf("cover", "folder", "front", "album", "artwork")
    private val cache = ConcurrentHashMap<String, File>()

    @Volatile
    private var loggerConfigured = false

    fun artworkFile(song: Song): File? {
        val raw = (song.mediaId ?: song.id).trim().removePrefix(LOCAL_KEY_PREFIX).trim()
        if (raw.isEmpty() || raw.startsWith("http", true) ||
            raw.startsWith("rtsp", true) || raw.startsWith("content://")
        ) return null
        val audio = File(raw)
        if (!audio.isFile) return null

        val key = "${audio.absolutePath}:${audio.lastModified()}:${audio.length()}"
        cache[key]?.takeIf { it.isFile }?.let { return it }

        val sibling = findSiblingImage(audio)
        if (sibling != null) {
            cache[key] = sibling
            return sibling
        }

        val embedded = extractEmbeddedArtwork(audio, key)
        if (embedded != null) {
            cache[key] = embedded
            return embedded
        }
        return null
    }

    private fun findSiblingImage(audio: File): File? {
        val dir = audio.parentFile ?: return null
        val base = audio.nameWithoutExtension
        val candidates = buildList {
            IMAGE_EXTENSIONS.forEach { ext ->
                add(File(dir, "$base.$ext"))
                add(File(dir, "${base.uppercase()}.$ext"))
            }
            FOLDER_NAMES.forEach { name ->
                IMAGE_EXTENSIONS.forEach { ext ->
                    add(File(dir, "$name.$ext"))
                    add(File(dir, "${name.uppercase()}.$ext"))
                }
            }
        }
        return candidates.firstOrNull { it.isFile && it.length() > 0L }
    }

    private fun extractEmbeddedArtwork(audio: File, key: String): File? {
        if (!loggerConfigured) {
            synchronized(this) {
                if (!loggerConfigured) {
                    runCatching {
                        java.util.logging.Logger.getLogger("org.jaudiotagger").level =
                            java.util.logging.Level.OFF
                    }
                    loggerConfigured = true
                }
            }
        }
        val bytes: ByteArray
        val mime: String?
        try {
            val audioFile = org.jaudiotagger.audio.AudioFileIO.read(audio)
            val artwork = audioFile.tag?.firstArtwork ?: return null
            bytes = artwork.binaryData ?: return null
            mime = artwork.mimeType
        } catch (_: Throwable) {
            return null
        }
        if (bytes.isEmpty()) return null

        val dir = File(System.getProperty("user.home"), ".riplay").resolve("local-artwork")
        if (!dir.exists() && !dir.mkdirs()) return null
        val ext = when {
            mime?.contains("png", ignoreCase = true) == true -> "png"
            mime?.contains("webp", ignoreCase = true) == true -> "webp"
            mime?.contains("bmp", ignoreCase = true) == true -> "bmp"
            else -> "jpg"
        }
        val hash = runCatching {
            java.security.MessageDigest.getInstance("SHA-256")
                .digest(key.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
                .take(32)
        }.getOrElse { key.hashCode().toString() }
        val out = File(dir, "$hash.$ext")
        if (out.isFile && out.length() > 0L) return out
        return runCatching {
            val tmp = File(dir, ".$hash.tmp")
            tmp.writeBytes(bytes)
            if (tmp.renameTo(out)) out else {
                tmp.delete()
                null
            }
        }.getOrNull()
    }
}
