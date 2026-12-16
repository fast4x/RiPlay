package it.fast4x.riplay.session

/**
 * Ponte host finto per i test JVM: coda in memoria, ricerca filtrabile,
 * enqueue/skip configurabili (per simulare host disponibile o assente).
 */
internal class FakeSessionHost : SessionHostBridge {

    var current: SessionPlayback = SessionPlayback()
    val tracks: MutableList<SessionTrack> = mutableListOf()
    var searchCatalog: List<SessionTrack> = emptyList()
    var enqueueResult: Boolean = true
    var skipResult: Boolean = true
    val enqueued: MutableList<SessionTrack> = mutableListOf()
    var skipCalls: Int = 0
    val searches: MutableList<Pair<String, Int>> = mutableListOf()
    val covers: MutableMap<String, ByteArray> = mutableMapOf()

    override fun playback(): SessionPlayback = current

    override fun queue(): List<SessionTrack> = tracks.toList()

    override fun search(query: String, limit: Int): List<SessionTrack> {
        searches.add(query to limit)
        return searchCatalog
            .filter { it.title.contains(query, ignoreCase = true) || (it.artist ?: "").contains(query, ignoreCase = true) }
            .take(limit)
    }

    override fun enqueue(track: SessionTrack, playNext: Boolean): Boolean {
        if (!enqueueResult) return false
        enqueued.add(track)
        if (playNext) tracks.add(0, track) else tracks.add(track)
        return true
    }

    override fun skip(): Boolean {
        skipCalls++
        if (!skipResult) return false
        if (tracks.isNotEmpty()) tracks.removeAt(0)
        current = SessionPlayback(isPlaying = false)
        return true
    }

    override fun cover(track: SessionTrack): ByteArray? = covers[track.id]
}

internal fun track(id: String, title: String = "Brano $id", artist: String = "Artista") =
    SessionTrack(id = id, title = title, artist = artist)
