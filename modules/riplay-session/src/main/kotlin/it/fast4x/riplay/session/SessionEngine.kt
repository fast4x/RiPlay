package it.fast4x.riplay.session

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom

/**
 * Motore della Sessione di gruppo.
 *
 * Stato in memoria, thread-safe: codice effimero, regole, ospiti presenti,
 * proposte in attesa di approvazione, voti e voti di skip. Non conosce il
 * player dell'host: legge now playing/coda e applica enqueue/skip tramite
 * [SessionHostBridge] (iniettato; di default [InactiveSessionHostBridge]).
 *
 * Il codice della sessione e' generato casualmente (6 caratteri, alfabeto
 * senza caratteri ambigui: niente 0/O/1/I) e vive SOLO in memoria: alla
 * chiusura dell'app o a [stop] la sessione sparisce e il link diventa 404.
 *
 * Tutti i metodi pubblici sono sincronizzati sullo stesso lock: le route Ktor
 * arrivano da thread IO arbitrari, il pannello host arriva dal thread UI.
 */
class SessionEngine(
    private val clock: () -> Long = System::currentTimeMillis,
    private val codeGenerator: () -> String = { generateSessionCode() },
    private val guestTtlMs: Long = GUEST_TTL_MS,
    private val itemIdGenerator: () -> String = { "p-" + randomToken(10) },
) {

    private data class GuestPresence(val name: String?, val lastSeenMs: Long)

    private data class PendingEntry(
        val id: String,
        val track: SessionTrack,
        val guestId: String,
        val proposedBy: String?,
    )

    private class Votes {
        val up = LinkedHashSet<String>()
        val down = LinkedHashSet<String>()
    }

    private val lock = Any()

    private val _state = MutableStateFlow<SessionSnapshot?>(null)
    val state: StateFlow<SessionSnapshot?> = _state.asStateFlow()

    /** Ponte verso il player/coda reali; sostituibile tramite [SessionManager.installHost]. */
    @Volatile
    var host: SessionHostBridge = InactiveSessionHostBridge

    private var active = false
    private var code: String? = null
    private var hostName: String? = null
    private var rules = SessionRules()
    private val guests = LinkedHashMap<String, GuestPresence>()
    // Nome scelto dall'ospite, ricordato per tutta la sessione (anche se la
    // presenza scade): serve per rinominare proponenti e votanti in corsa.
    private val guestNames = LinkedHashMap<String, String>()
    private val pending = LinkedHashMap<String, PendingEntry>()
    // trackId -> guestId di chi ha proposto/aggiunto il brano in coda.
    private val proposers = LinkedHashMap<String, String>()
    private val votes = HashMap<String, Votes>()
    private val skipVotes = LinkedHashSet<String>()
    // Brano a cui si riferiscono i voti di skip correnti: se il brano in
    // riproduzione cambia, i voti accumulati vengono azzerati.
    private var skipVotesTrackId: String? = null

    // ─────────────────────────── ciclo di vita ───────────────────────────

    /**
     * Avvia una nuova sessione (sostituisce l'eventuale precedente) e ritorna
     * lo snapshot iniziale. Il codice viene generato da [codeGenerator].
     */
    fun start(hostName: String?, rules: SessionRules): SessionSnapshot {
        synchronized(lock) {
            this.hostName = sanitizeName(hostName) ?: "RiPlay"
            this.rules = normalizeRules(rules)
            this.code = codeGenerator()
            active = true
            guests.clear()
            guestNames.clear()
            pending.clear()
            proposers.clear()
            votes.clear()
            skipVotes.clear()
            skipVotesTrackId = null
            return publishLocked() ?: SessionSnapshot()
        }
    }

    /** Termina la sessione: codice, ospiti, proposte e voti vengono azzerati. */
    fun stop() {
        synchronized(lock) {
            active = false
            code = null
            hostName = null
            guests.clear()
            guestNames.clear()
            pending.clear()
            proposers.clear()
            votes.clear()
            skipVotes.clear()
            skipVotesTrackId = null
            _state.value = null
        }
    }

    fun snapshot(): SessionSnapshot? = _state.value

    fun isActive(): Boolean = _state.value != null

    /** true se [input] e' il codice della sessione attiva (case-insensitive). */
    fun codeMatches(input: String?): Boolean = synchronized(lock) {
        active && code != null && input != null && input.trim().equals(code, ignoreCase = true)
    }

    /** Aggiorna le regole in corsa (no-op se nessuna sessione attiva). */
    fun setRules(rules: SessionRules): SessionSnapshot? = synchronized(lock) {
        if (!active) return null
        this.rules = normalizeRules(rules)
        publishLocked()
    }

    /**
     * Notifica che il player/coda dell'host sono cambiati: rigenera lo snapshot
     * e sveglia gli ospiti in ascolto. Chiamato dall'adapter host.
     */
    fun onHostChanged() {
        synchronized(lock) { publishLocked() }
    }

    // ───────────────────────────── proposte ──────────────────────────────

    /**
     * Propone un brano. Con `requireApproval` finisce in attesa (e va approvato
     * con [approve]); altrimenti va direttamente in coda tramite il ponte.
     */
    fun propose(
        guestId: String?,
        guestName: String?,
        track: SessionTrack,
        playNext: Boolean = false,
    ): QueueResponse {
        val normalizedTrack = normalizeTrack(track)
            ?: return QueueResponse("rejected", reason = "invalid_track")

        // Decisione (e eventuale ingresso in attesa) sotto lock; il ponte host
        // viene chiamato SEMPRE FUORI dal lock: enqueue/skip possono aver
        // bisogno del Main thread (es. AndroidSessionHost) e chiamarli con il
        // lock del motore tenuto provocherebbe deadlock con UI/ticker.
        var immediateEnqueue = false
        var immediateGuestId: String? = null
        val early: QueueResponse? = synchronized(lock) {
            if (!active) return@synchronized QueueResponse("rejected", reason = "inactive")
            val gid = touchGuestLocked(guestId, guestName)
            if (!rules.allowRequests) {
                publishLocked()
                return@synchronized QueueResponse("rejected", reason = "requests_disabled")
            }
            val duplicate = pending.values.any { it.track.id == normalizedTrack.id } ||
                currentQueueLocked().any { it.id == normalizedTrack.id } ||
                currentPlaybackLocked().track?.id == normalizedTrack.id
            if (duplicate) {
                publishLocked()
                return@synchronized QueueResponse("rejected", reason = "duplicate")
            }
            if (rules.requireApproval) {
                val limit = rules.maxPendingPerGuest
                if (limit <= 0 || pending.values.count { it.guestId == gid } >= limit) {
                    publishLocked()
                    return@synchronized QueueResponse("rejected", reason = "limit_reached")
                }
                val itemId = itemIdGenerator()
                pending[itemId] = PendingEntry(
                    id = itemId,
                    track = normalizedTrack,
                    guestId = gid,
                    proposedBy = displayNameLocked(gid, guestName),
                )
                publishLocked()
                return@synchronized QueueResponse("pending", itemId = itemId)
            }
            immediateEnqueue = true
            immediateGuestId = gid
            null
        }
        if (early != null) return early
        if (!immediateEnqueue) {
            return QueueResponse("rejected", reason = "inactive")
        }

        val queued = runCatching { host.enqueue(normalizedTrack, playNext) }.getOrDefault(false)
        synchronized(lock) {
            if (queued && active) {
                immediateGuestId?.let { proposers[normalizedTrack.id] = it }
            }
            publishLocked()
        }
        return if (queued) QueueResponse("queued")
        else QueueResponse("rejected", reason = "host_unavailable")
    }

    /**
     * L'host approva una proposta in attesa: entra in coda tramite il ponte.
     * L'enqueue avviene fuori dal lock (il ponte puo' richiedere il Main
     * thread); la proposta viene ripristinata se l'host la rifiuta o se la
     * sessione non e' piu' quella di partenza.
     */
    fun approve(itemId: String): Boolean {
        val sessionCode: String?
        val entry: PendingEntry
        synchronized(lock) {
            if (!active) return false
            sessionCode = code
            entry = pending.remove(itemId) ?: return false
        }
        val ok = runCatching { host.enqueue(entry.track, false) }.getOrDefault(false)
        synchronized(lock) {
            if (!ok && active && code == sessionCode) {
                pending[itemId] = entry // ripristina: la proposta resta in attesa
            }
            if (ok && active && code == sessionCode) {
                // Il brano ora e' in coda: ricordiamo chi lo ha proposto cosi'
                // la pagina ospite mostra "Aggiunto da ...".
                proposers[entry.track.id] = entry.guestId
            }
            publishLocked()
        }
        return ok
    }

    /** L'host rifiuta una proposta in attesa. */
    fun reject(itemId: String): Boolean {
        synchronized(lock) {
            if (!active) return false
            val removed = pending.remove(itemId) != null
            publishLocked()
            return removed
        }
    }

    // ─────────────────────────────── ospiti ──────────────────────────────

    /**
     * Cambia il nome mostrato di un ospite: aggiorna le sue proposte in attesa
     * e, tramite snapshot, "Aggiunto da ..." e i votanti dei brani in coda.
     * Ritorna false se la sessione non e' attiva o il nome non e' valido.
     */
    fun updateGuestName(guestId: String?, guestName: String?): Boolean {
        synchronized(lock) {
            if (!active) return false
            val cleaned = sanitizeName(guestName) ?: return false
            val gid = touchGuestLocked(guestId, cleaned)
            rememberNameLocked(gid, cleaned)
            for ((id, p) in pending) {
                if (p.guestId == gid) pending[id] = p.copy(proposedBy = cleaned)
            }
            publishLocked()
            return true
        }
    }

    /**
     * Registra la presenza/il nome dell'ospite senza pubblicare: usato dalle
     * route di lettura (/state, /events) per tenere vivo l'ospite mentre la
     * pagina e' aperta e ricordarne il nome.
     */
    fun touchGuest(guestId: String?, guestName: String?) {
        synchronized(lock) {
            if (!active) return
            touchGuestLocked(guestId, guestName)
        }
    }

    // ─────────────────────────────── voti ────────────────────────────────

    /**
     * Voto su un brano gia' in coda (non sulle proposte in attesa). Toggle:
     * stesso voto ritirato, voto opposto sposta il voto.
     */
    fun vote(guestId: String?, itemId: String, up: Boolean): VoteResponse {
        synchronized(lock) {
            if (!active) return VoteResponse(false, reason = "inactive")
            val gid = touchGuestLocked(guestId, null)
            if (!rules.votingEnabled) {
                publishLocked()
                return VoteResponse(false, reason = "voting_disabled")
            }
            val hostQueue = currentQueueLocked()
            if (hostQueue.none { it.id == itemId }) {
                publishLocked()
                return VoteResponse(false, reason = "item_not_found")
            }
            val v = votes.getOrPut(itemId) { Votes() }
            if (up) {
                if (!v.up.remove(gid)) {
                    v.up.add(gid)
                    v.down.remove(gid)
                }
            } else {
                if (!v.down.remove(gid)) {
                    v.down.add(gid)
                    v.up.remove(gid)
                }
            }
            publishLocked()
            return VoteResponse(true, votesUp = v.up.size, votesDown = v.down.size)
        }
    }

    // ────────────────────────────── skip ─────────────────────────────────

    /**
     * Voto di skip sul brano corrente. In modalita' COLLABORATIVE i voti si
     * sommano e, raggiunta la soglia, il ponte esegue lo skip e i voti si
     * azzerano. Toggle: lo stesso ospite puo' ritirare il proprio voto.
     */
    fun requestSkip(guestId: String?): SkipResponse {
        var required = 1
        var shouldSkip = false

        // Voto e soglia sotto lock; host.skip() FUORI dal lock (puo' richiedere
        // il Main thread e deadlockare con UI/ticker se il lock e' tenuto).
        val early: SkipResponse? = synchronized(lock) {
            if (!active) return@synchronized SkipResponse(false, reason = "inactive")
            touchGuestLocked(guestId, null)
            // I voti valgono solo per il brano corrente: se nel frattempo e'
            // cambiato, si riparte da zero.
            syncSkipVotesWithPlaybackLocked()
            required = rules.skipVotesRequired.coerceAtLeast(1)
            if (rules.skipMode != SkipMode.COLLABORATIVE) {
                publishLocked()
                return@synchronized SkipResponse(
                    false,
                    votes = skipVotes.size,
                    required = required,
                    reason = "skip_not_allowed",
                )
            }
            val gid = normalizeGuestId(guestId)
            if (!skipVotes.remove(gid)) skipVotes.add(gid)
            shouldSkip = skipVotes.size >= required
            publishLocked()
            null
        }
        if (early != null) return early

        if (!shouldSkip) {
            val votes = synchronized(lock) { skipVotes.size }
            return SkipResponse(ok = true, votes = votes, required = required, skipped = false)
        }

        val skipped = runCatching { host.skip() }.getOrDefault(false)
        val votesAfter = synchronized(lock) {
            if (skipped) skipVotes.clear()
            publishLocked()
            skipVotes.size
        }
        return SkipResponse(
            ok = true,
            votes = votesAfter,
            required = required,
            skipped = skipped,
        )
    }

    // ────────────────────────────── ricerca ──────────────────────────────

    /** Ricerca mediata dall'host (libreria + provider online). */
    fun search(query: String?, guestId: String?, guestName: String? = null, limit: Int = 20): List<SessionTrack> {
        val q = sanitizeQuery(query) ?: return emptyList()
        synchronized(lock) {
            if (!active) return emptyList()
            pruneGuestLocked()
            val existed = guests.containsKey(normalizeGuestId(guestId))
            touchGuestLocked(guestId, guestName)
            if (!existed) publishLocked()
        }
        val max = limit.coerceIn(1, 50)
        return runCatching { host.search(q, max) }
            .getOrDefault(emptyList())
            .mapNotNull { normalizeTrack(it) }
            .take(max)
    }

    // ─────────────────────────── stato interno ───────────────────────────

    /** Registra/aggiorna la presenza dell'ospite e ritorna il suo id normalizzato. */
    private fun touchGuestLocked(guestId: String?, guestName: String?): String {
        val gid = normalizeGuestId(guestId)
        val now = clock()
        val existing = guests[gid]
        val cleaned = sanitizeName(guestName)
        val resolved = cleaned ?: existing?.name ?: guestNames[gid]
        if (cleaned != null) rememberNameLocked(gid, cleaned)
        guests[gid] = GuestPresence(resolved, now)
        pruneGuestLocked(now)
        // se il prune ha rimosso l'ospite appena aggiunto (ttl <= 0), lo rimettiamo
        if (gid !in guests) guests[gid] = GuestPresence(resolved, now)
        return gid
    }

    /** Ricorda il nome scelto dall'ospite per tutta la sessione (cap 300). */
    private fun rememberNameLocked(guestId: String, name: String) {
        if (guestId !in guestNames && guestNames.size >= MAX_REMEMBERED_GUESTS) {
            val oldest = guestNames.keys.firstOrNull()
            if (oldest != null) guestNames.remove(oldest)
        }
        guestNames[guestId] = name
    }

    private fun displayNameForGuestLocked(guestId: String): String =
        guestNames[guestId] ?: guests[guestId]?.name ?: DEFAULT_GUEST_NAME

    private fun pruneGuestLocked(now: Long = clock()) {
        if (guestTtlMs <= 0) return
        val cutoff = now - guestTtlMs
        val iterator = guests.entries.iterator()
        while (iterator.hasNext()) {
            if (iterator.next().value.lastSeenMs < cutoff) iterator.remove()
        }
    }

    private fun currentPlaybackLocked(): SessionPlayback =
        runCatching { host.playback() }.getOrDefault(SessionPlayback())

    /**
     * Allinea i voti di skip al brano in riproduzione: se il track id e'
     * cambiato (brano saltato, finito o sostituito) i voti accumulati sul
     * brano precedente vengono azzerati.
     */
    private fun syncSkipVotesWithPlaybackLocked(playback: SessionPlayback = currentPlaybackLocked()) {
        val trackId = playback.track?.id
        if (trackId != skipVotesTrackId) {
            skipVotes.clear()
            skipVotesTrackId = trackId
        }
    }

    private fun currentQueueLocked(): List<SessionTrack> =
        runCatching { host.queue() }.getOrDefault(emptyList())

    private fun publishLocked(): SessionSnapshot? {
        if (!active) {
            _state.value = null
            return null
        }
        pruneGuestLocked()
        val playback = currentPlaybackLocked()
        syncSkipVotesWithPlaybackLocked(playback)
        val hostQueue = currentQueueLocked()
        // Dimentica i proponenti dei brani usciti dalla coda.
        val queuedIds = hostQueue.map { it.id }.toSet()
        proposers.keys.retainAll(queuedIds)
        val queueItems = hostQueue.map { track ->
            val v = votes[track.id]
            val proposedBy = proposers[track.id]?.let { displayNameForGuestLocked(it) }
            SessionQueueItem(
                id = track.id,
                track = track,
                state = SessionItemState.QUEUED,
                proposedBy = proposedBy,
                votesUp = v?.up?.size ?: 0,
                votesDown = v?.down?.size ?: 0,
                votedUpBy = v?.up?.map { displayNameForGuestLocked(it) }?.distinct().orEmpty(),
                votedDownBy = v?.down?.map { displayNameForGuestLocked(it) }?.distinct().orEmpty(),
            )
        }
        val pendingItems = pending.values.map { p ->
            SessionQueueItem(
                id = p.id,
                track = p.track,
                state = SessionItemState.PENDING,
                proposedBy = p.proposedBy ?: displayNameForGuestLocked(p.guestId),
            )
        }
        val snapshot = SessionSnapshot(
            active = true,
            code = code,
            hostName = hostName,
            rules = rules,
            playback = playback,
            queue = queueItems,
            pending = pendingItems,
            guestCount = guests.size,
            skipVotes = skipVotes.size,
            skipVotesRequired = if (rules.skipMode == SkipMode.COLLABORATIVE) {
                rules.skipVotesRequired.coerceAtLeast(1)
            } else 0,
            skipVotedBy = skipVotes.map { displayNameForGuestLocked(it) }.distinct(),
        )
        _state.value = snapshot
        return snapshot
    }

    private fun displayNameLocked(guestId: String, proposedName: String?): String =
        sanitizeName(proposedName) ?: displayNameForGuestLocked(guestId)

    companion object {
        const val TAG = "Session"
        const val CODE_LENGTH = 6
        const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        const val GUEST_TTL_MS = 120_000L
        const val DEFAULT_GUEST_NAME = "Ospite"
        private const val MAX_REMEMBERED_GUESTS = 300

        private val random = SecureRandom()

        /** Codice sessione casuale (default 6 caratteri dall'alfabeto senza ambigui). */
        fun generateSessionCode(length: Int = CODE_LENGTH): String {
            val n = length.coerceIn(4, 12)
            val sb = StringBuilder(n)
            repeat(n) { sb.append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)]) }
            return sb.toString()
        }

        fun randomToken(length: Int): String {
            val alphabet = "abcdefghijklmnopqrstuvwxyz0123456789"
            val n = length.coerceIn(1, 64)
            val sb = StringBuilder(n)
            repeat(n) { sb.append(alphabet[random.nextInt(alphabet.length)]) }
            return sb.toString()
        }

        fun normalizeRules(rules: SessionRules): SessionRules = rules.copy(
            skipVotesRequired = rules.skipVotesRequired.coerceIn(1, 50),
            maxPendingPerGuest = rules.maxPendingPerGuest.coerceIn(0, 10),
        )

        fun normalizeGuestId(raw: String?): String {
            val cleaned = raw?.trim()?.take(64)?.filter { !it.isISOControl() }.orEmpty()
            return if (cleaned.length >= 4) cleaned else "g-" + randomToken(8)
        }

        fun sanitizeName(raw: String?): String? = raw
            ?.trim()
            ?.filter { !it.isISOControl() }
            ?.take(32)
            ?.takeIf { it.isNotBlank() }

        fun sanitizeQuery(raw: String?): String? = raw
            ?.trim()
            ?.filter { !it.isISOControl() }
            ?.take(100)
            ?.takeIf { it.isNotBlank() }

        fun normalizeTrack(track: SessionTrack): SessionTrack? {
            val id = track.id.trim().take(128)
            val title = track.title.trim().filter { !it.isISOControl() }.take(200)
            if (id.isBlank() || title.isBlank()) return null
            return track.copy(
                id = id,
                title = title,
                artist = track.artist?.trim()?.filter { !it.isISOControl() }?.take(200)?.takeIf { it.isNotBlank() },
                album = track.album?.trim()?.filter { !it.isISOControl() }?.take(200)?.takeIf { it.isNotBlank() },
                mediaId = track.mediaId?.trim()?.take(256)?.takeIf { it.isNotBlank() },
                source = track.source?.trim()?.take(32)?.takeIf { it.isNotBlank() },
            )
        }
    }
}
