package it.fast4x.riplay.commonutils

// Restricted to the Google image CDN hosts that support these dimensions.
private val artworkUrlPattern = Regex(
    """https?://(?:lh3\.googleusercontent\.com|yt3\.googleusercontent\.com|yt3\.ggpht\.com)(/[^\s?#\\]+)([?#].*)?""",
    RegexOption.IGNORE_CASE
)
private val artworkDimension = Regex("[whs][0-9]+")
private val artworkOption = Regex("[A-Za-z0-9_]+")
private val invalidArtworkEscape = Regex("%(?![0-9A-Fa-f]{2})")

/**
 * Requests a square artwork size without stacking size options on existing URLs.
 * Shared by platform callers; the requested size is chosen by each caller.
 * Unrecognized, local and potentially signed URLs are left untouched.
 */
fun String.mediaSessionArtworkUrl(size: Int): String {
    if (size <= 0 || any { it.isWhitespace() || it.isISOControl() || it == '\\' }) return this
    if (invalidArtworkEscape.containsMatchIn(this)) return this
    val match = artworkUrlPattern.matchEntire(this) ?: return this
    val path = match.groupValues[1]
    val tail = match.groupValues[2]
    // Query parameters may authenticate the original path; do not rewrite it.
    if (tail.startsWith('?')) return this
    // Only transform the final path segment; do not alter encoded path data.
    val lastSlash = path.lastIndexOf('/')
    val segment = path.substring(lastSlash + 1)
    if (segment.isEmpty() || segment == "." || segment == "..") return this
    val equals = segment.lastIndexOf('=')
    val base = substring(0, length - tail.length)
    if (equals < 0) return "$base=w$size-h$size$tail"
    if (equals == 0) return this
    val options = segment.substring(equals + 1).split('-')
    if (options.any { !artworkOption.matches(it) } || options.none { artworkDimension.matches(it) }) return this
    val keep = options.filterNot { artworkDimension.matches(it) }
    val normalized = (listOf("w$size", "h$size") + keep).joinToString("-")
    return base.substring(0, base.lastIndexOf('=') + 1) + normalized + tail
}
