package it.fast4x.riplay.services.playback

import it.fast4x.riplay.commonutils.mediaSessionArtworkUrl
import java.net.URI

/** Public Google artwork only. Signed URLs, local files and private sources are not rewritten. */
internal object NowPlayingArtworkPolicy {
    private val hosts = setOf("lh3.googleusercontent.com", "yt3.googleusercontent.com", "yt3.ggpht.com")
    const val SIZE = 1200
    const val MAX_BYTES = 5 * 1024 * 1024L
    const val CACHE_BYTES = 32 * 1024 * 1024L
    const val CACHE_FILES = 24
    private val sized = Regex("=w1200-h1200(?:-[A-Za-z0-9_]+)*$")

    fun target(source: String?): String? {
        if (source == null || source.length > 4096) return null
        val uri = runCatching { URI(source) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", true) || uri.host?.lowercase() !in hosts ||
            uri.rawUserInfo != null || uri.port != -1 || uri.rawQuery != null || uri.rawFragment != null ||
            uri.rawPath.isNullOrEmpty()) return null
        val hd = source.mediaSessionArtworkUrl(SIZE)
        return hd.takeIf { sized.containsMatchIn(it) }
    }

    data class Key(val mediaId: String, val source: String, val target: String)
    fun key(mediaId: String?, source: String?): Key? =
        if (mediaId.isNullOrEmpty() || source == null) null else target(source)?.let { Key(mediaId, source, it) }
}
