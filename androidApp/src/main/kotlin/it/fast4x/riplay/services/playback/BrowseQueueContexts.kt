package it.fast4x.riplay.services.playback

import java.util.UUID

/** Snapshots belong to Android's browse protocol, not to the playback engine. */
internal class BrowseQueueContexts<T>(
    private val idOf: (T) -> String,
    private val maxContexts: Int = 128,
    private val maxSongs: Int = 20_000
) {
    init { require(maxContexts > 0 && maxSongs > 0) }

    data class Snapshot<T>(val token: String, val key: String, val songs: List<T>)
    data class Selection<T>(val songs: List<T>, val index: Int)
    data class Request(val id: String, val token: String? = null, val index: Int? = null)

    // Access ordered, synchronized. Each result owns its list; no shared mutable queue.
    private val snapshots = LinkedHashMap<String, Snapshot<T>>(16, 0.75f, true)
    private val latestByKey = mutableMapOf<String, String>()
    private var retainedSongs = 0

    @Synchronized
    fun remember(key: String, songs: List<T>): Snapshot<T> {
        val existing = latestByKey[key]?.let { snapshots[it] }
        if (existing != null && existing.songs == songs) return snapshots.getValue(existing.token)
        val snapshot = Snapshot(UUID.randomUUID().toString(), key, songs.toList())
        snapshots[snapshot.token] = snapshot
        latestByKey[key] = snapshot.token
        retainedSongs += snapshot.songs.size
        // Keep at least the new snapshot, even for one exceptionally large playlist.
        while (snapshots.size > 1 && (snapshots.size > maxContexts || retainedSongs > maxSongs)) {
            val iterator = snapshots.entries.iterator()
            val evicted = iterator.next().value
            retainedSongs -= evicted.songs.size
            if (latestByKey[evicted.key] == evicted.token) latestByKey.remove(evicted.key)
            iterator.remove()
        }
        return snapshot
    }

    @Synchronized
    fun latest(key: String): Snapshot<T>? {
        val token = latestByKey[key] ?: return null
        return snapshots[token]
    }

    @Synchronized
    fun select(request: Request): Selection<T>? {
        // Never substitute a different context, even if it happens to contain this song.
        val snapshot = request.token?.let { snapshots[it] } ?: return null
        val index = request.index ?: return null
        if (snapshot.songs.getOrNull(index)?.let(idOf) != request.id) return null
        return Selection(snapshot.songs, index)
    }

    @Synchronized
    fun findExactSong(id: String): T? = snapshots.values.toList().asReversed()
        .firstNotNullOfOrNull { snapshot -> snapshot.songs.firstOrNull { idOf(it) == id } }

    companion object {
        private const val PREFIX = "songs/"
        private const val CONTEXT_PREFIX = "songs/context/"

        fun mediaId(token: String, index: Int, id: String): String = "$CONTEXT_PREFIX$token/$index/$id"

        fun parse(mediaId: String): Request? {
            if (mediaId.startsWith(CONTEXT_PREFIX)) {
                val parts = mediaId.removePrefix(CONTEXT_PREFIX).split('/', limit = 3)
                if (parts.size != 3 || parts[0].isBlank() || parts[2].isBlank()) return null
                val index = parts[1].toIntOrNull()?.takeIf { it >= 0 } ?: return null
                return Request(parts[2], parts[0], index)
            }
            // Old Android Auto caches may still contain songs/<id>.
            if (mediaId.startsWith(PREFIX)) {
                return mediaId.removePrefix(PREFIX).takeIf { it.isNotBlank() }?.let { Request(it) }
            }
            // Some Media3 clients use the canonical song ID directly. It still
            // needs an exact lookup; never infer a queue for an unqualified ID.
            return mediaId.takeIf { it.isNotBlank() && '/' !in it }?.let { Request(it) }
        }

        fun <T> window(selection: Selection<T>, maxItems: Int = 50, itemsBefore: Int = 15): Selection<T> {
            require(selection.index in selection.songs.indices && maxItems > 0 && itemsBefore >= 0)
            if (selection.songs.size <= maxItems) return selection
            val start = (selection.index - itemsBefore).coerceIn(0, selection.songs.size - maxItems)
            return Selection(selection.songs.subList(start, start + maxItems), selection.index - start)
        }
    }
}
