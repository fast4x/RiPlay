package it.fast4x.riplay.session

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionEngineTest {

    private var now = 1_000_000L
    private var itemCounter = 0
    private val host = FakeSessionHost()

    private fun engine(rules: SessionRules = SessionRules()): SessionEngine {
        val e = SessionEngine(
            clock = { now },
            codeGenerator = { "K7M2QX" },
            guestTtlMs = 120_000L,
            itemIdGenerator = { "p-" + (++itemCounter) },
        )
        e.host = host
        e.start("Festa di Test", rules)
        return e
    }

    // ─────────────────────────── lifecycle ───────────────────────────

    @Test
    fun startAndStopLifecycle() {
        val e = SessionEngine(codeGenerator = { "K7M2QX" })
        assertNull(e.snapshot())
        assertFalse(e.codeMatches("K7M2QX"))

        val snap = e.start("Marco", SessionRules())
        assertTrue(snap.active)
        assertEquals("K7M2QX", snap.code)
        assertEquals("Marco", snap.hostName)
        assertTrue(e.codeMatches("k7m2qx"))
        assertTrue(e.codeMatches("  K7M2QX  "))
        assertFalse(e.codeMatches("AAAAAA"))
        assertFalse(e.codeMatches(null))
        assertNotNull(e.snapshot())

        e.stop()
        assertNull(e.snapshot())
        assertFalse(e.codeMatches("K7M2QX"))
        assertFalse(e.isActive())
    }

    @Test
    fun generatedCodesHaveExpectedShape() {
        repeat(50) {
            val code = SessionEngine.generateSessionCode()
            assertEquals(6, code.length)
            code.forEach { ch -> assertTrue(ch in SessionEngine.CODE_ALPHABET, "char $ch") }
        }
        assertTrue(SessionEngine.CODE_ALPHABET.none { it in "01OI" })
    }

    @Test
    fun hostNameAndRulesAreSanitized() {
        val e = SessionEngine(codeGenerator = { "K7M2QX" })
        val snap = e.start("   \u0007  ", SessionRules(skipVotesRequired = 999, maxPendingPerGuest = -5))
        assertEquals("RiPlay", snap.hostName)
        assertEquals(50, snap.rules.skipVotesRequired)
        assertEquals(0, snap.rules.maxPendingPerGuest)
    }

    // ─────────────────────────── proposte ────────────────────────────

    @Test
    fun proposeWithApprovalThenApprove() {
        val e = engine(SessionRules(requireApproval = true, maxPendingPerGuest = 2))
        val r1 = e.propose("guest-1", "Luca", track("t1"))
        assertEquals("pending", r1.status)
        assertEquals("p-1", r1.itemId)
        assertEquals(1, e.snapshot()!!.pending.size)
        assertEquals(0, e.snapshot()!!.queue.size)
        assertEquals("Luca", e.snapshot()!!.pending[0].proposedBy)

        assertTrue(e.approve("p-1"))
        assertTrue(e.snapshot()!!.pending.isEmpty())
        assertEquals(listOf("t1"), host.enqueued.map { it.id })
        assertEquals(1, e.snapshot()!!.queue.size)
        assertFalse(e.approve("p-1"))
    }

    @Test
    fun proposeLimitsAndDuplicates() {
        val e = engine(SessionRules(requireApproval = true, maxPendingPerGuest = 1))
        assertEquals("pending", e.propose("guest-1", "Luca", track("t1")).status)
        assertEquals("duplicate", e.propose("guest-2", "Giulia", track("t1")).reason)

        val limit = e.propose("guest-1", "Luca", track("t2"))
        assertEquals("rejected", limit.status)
        assertEquals("limit_reached", limit.reason)

        assertEquals("pending", e.propose("guest-2", "Giulia", track("t3")).status)
        assertTrue(e.reject("p-1"))
        assertFalse(e.reject("p-1"))
        assertEquals("pending", e.propose("guest-1", "Luca", track("t4")).status)

        host.tracks.add(track("t9"))
        host.current = SessionPlayback(track = track("t8"))
        e.reject("p-2")
        e.reject("p-3")
        assertEquals("duplicate", e.propose("guest-3", "Marco", track("t9")).reason)
        assertEquals("duplicate", e.propose("guest-3", "Marco", track("t8")).reason)
    }

    @Test
    fun proposeWithoutApprovalEnqueuesDirectly() {
        val e = engine(SessionRules(requireApproval = false))
        val r = e.propose("guest-1", "Luca", track("t1"))
        assertEquals("queued", r.status)
        assertEquals(listOf("t1"), host.enqueued.map { it.id })

        host.enqueueResult = false
        val r2 = e.propose("guest-1", "Luca", track("t2"))
        assertEquals("rejected", r2.status)
        assertEquals("host_unavailable", r2.reason)
    }

    @Test
    fun proposeRejectsDisabledRequestsAndInvalidTracks() {
        val e = engine(SessionRules(allowRequests = false))
        assertEquals("requests_disabled", e.propose("guest-1", "Luca", track("t1")).reason)

        val e2 = engine(SessionRules(requireApproval = false))
        val invalid = e2.propose("guest-1", "Luca", SessionTrack(id = "x", title = "   "))
        assertEquals("invalid_track", invalid.reason)
        val noId = e2.propose("guest-1", "Luca", SessionTrack(id = " ", title = "Titolo"))
        assertEquals("invalid_track", noId.reason)
    }

    @Test
    fun approveRestoresPendingWhenHostUnavailable() {
        val e = engine(SessionRules(requireApproval = true))
        val pendingId = e.propose("guest-1", "Luca", track("t1")).itemId!!
        host.enqueueResult = false
        assertFalse(e.approve(pendingId))
        assertEquals(1, e.snapshot()!!.pending.size)
        host.enqueueResult = true
        assertTrue(e.approve(pendingId))
        assertTrue(e.snapshot()!!.pending.isEmpty())
    }

    // ───────────────────────────── voti ──────────────────────────────

    @Test
    fun voteToggleAndSwitch() {
        host.tracks.add(track("q1"))
        val e = engine(SessionRules(votingEnabled = true))
        val up = e.vote("guest-1", "q1", true)
        assertTrue(up.ok)
        assertEquals(1, up.votesUp)
        assertEquals(0, up.votesDown)
        assertEquals(1, e.snapshot()!!.queue[0].votesUp)

        val up2 = e.vote("guest-2", "q1", true)
        assertEquals(2, up2.votesUp)

        // lo stesso ospite sposta il voto da up a down
        val switched = e.vote("guest-1", "q1", false)
        assertTrue(switched.ok)
        assertEquals(1, switched.votesUp)
        assertEquals(1, switched.votesDown)

        // toggle: ritiro del voto
        val off = e.vote("guest-1", "q1", false)
        assertEquals(1, off.votesUp)
        assertEquals(0, off.votesDown)

        assertEquals("item_not_found", e.vote("guest-1", "missing", true).reason)

        // le proposte in attesa non si votano
        val pendingId = e.propose("guest-1", "Luca", track("p1")).itemId!!
        assertEquals("item_not_found", e.vote("guest-1", pendingId, true).reason)

        e.setRules(SessionRules(votingEnabled = false))
        assertEquals("voting_disabled", e.vote("guest-1", "q1", true).reason)
    }

    // ───────────────────────────── skip ──────────────────────────────

    @Test
    fun collaborativeSkipThresholdAndToggle() {
        val current = track("q1")
        host.tracks.add(current)
        host.current = SessionPlayback(track = current, isPlaying = true)
        val e = engine(SessionRules(skipMode = SkipMode.COLLABORATIVE, skipVotesRequired = 3))

        val r1 = e.requestSkip("guest-1")
        assertTrue(r1.ok)
        assertEquals(1, r1.votes)
        assertFalse(r1.skipped)
        assertEquals(1, e.snapshot()!!.skipVotes)

        val r2 = e.requestSkip("guest-2")
        assertEquals(2, r2.votes)

        // toggle: guest-2 ritira il voto
        val r2b = e.requestSkip("guest-2")
        assertEquals(1, r2b.votes)

        val r3 = e.requestSkip("guest-3")
        assertEquals(2, r3.votes)
        assertEquals(0, host.skipCalls)

        val r4 = e.requestSkip("guest-4")
        assertTrue(r4.skipped)
        assertEquals(1, host.skipCalls)
        assertEquals(0, e.snapshot()!!.skipVotes)
        assertEquals(3, e.snapshot()!!.skipVotesRequired)
    }

    @Test
    fun skipVotesResetWhenTrackChanges() {
        val a = track("q1", "Sally")
        val b = track("q2", "Albachiara")
        host.tracks.add(a)
        host.tracks.add(b)
        host.current = SessionPlayback(track = a, isPlaying = true)
        val e = engine(SessionRules(skipMode = SkipMode.COLLABORATIVE, skipVotesRequired = 3))

        e.updateGuestName("guest-1", "Luca")
        e.updateGuestName("guest-2", "Giulia")
        assertEquals(1, e.requestSkip("guest-1").votes)
        assertEquals(2, e.requestSkip("guest-2").votes)
        assertEquals(2, e.snapshot()!!.skipVotes)
        assertEquals(listOf("Luca", "Giulia"), e.snapshot()!!.skipVotedBy)

        // rinomina in corsa: anche il nome dello skipper cambia
        e.updateGuestName("guest-1", "Luca Rossi")
        assertEquals(listOf("Luca Rossi", "Giulia"), e.snapshot()!!.skipVotedBy)

        // il brano cambia (finisce o viene saltato dall'host): voti azzerati
        host.current = SessionPlayback(track = b, isPlaying = true)
        e.onHostChanged()
        assertEquals(0, e.snapshot()!!.skipVotes)
        assertTrue(e.snapshot()!!.skipVotedBy.isEmpty())

        // sul nuovo brano si riparte da zero: nessuno skip immediato
        val next = e.requestSkip("guest-1")
        assertEquals(1, next.votes)
        assertFalse(next.skipped)
        assertEquals(0, host.skipCalls)

        // anche un voto arrivato senza onHostChanged si riallinea al brano corrente
        host.current = SessionPlayback(track = a, isPlaying = true)
        val again = e.requestSkip("guest-2")
        assertEquals(1, again.votes)
        assertFalse(again.skipped)
        assertEquals(0, host.skipCalls)
    }

    @Test
    fun skipNotAllowedOutsideCollaborative() {
        host.tracks.add(track("q1"))
        val e = engine(SessionRules(skipMode = SkipMode.HOST_ONLY))
        val r = e.requestSkip("guest-1")
        assertFalse(r.ok)
        assertEquals("skip_not_allowed", r.reason)
        assertEquals(0, e.snapshot()!!.skipVotes)

        e.setRules(SessionRules(skipMode = SkipMode.OFF))
        assertEquals("skip_not_allowed", e.requestSkip("guest-1").reason)
        assertEquals(0, e.snapshot()!!.skipVotesRequired)
        assertEquals(0, host.skipCalls)
    }

    // ─────────────────────────── ospiti / ricerca ─────────────────────

    @Test
    fun guestCountTracksPresenceAndPrunesAfterTtl() {
        val e = engine()
        e.propose("guest-aaaa", "Luca", track("t1"))
        assertEquals(1, e.snapshot()!!.guestCount)
        e.propose("guest-bbbb", "Giulia", track("t2"))
        assertEquals(2, e.snapshot()!!.guestCount)

        now += 121_000L
        e.onHostChanged()
        assertEquals(0, e.snapshot()!!.guestCount)

        e.propose("guest-aaaa", "Luca", track("t3"))
        assertEquals(1, e.snapshot()!!.guestCount)
    }

    @Test
    fun searchDelegatesToHostAndSanitizes() {
        host.searchCatalog = listOf(
            track("a", "Albachiara"),
            track("b", "Bollicine"),
            track("c", "Alba chiara"),
        )
        val e = engine()
        val res = e.search("  albachiara  ", "guest-1", "Luca")
        assertEquals(listOf("a"), res.map { it.id })
        assertEquals("albachiara" to 20, host.searches.last())

        assertTrue(e.search("   ", "guest-1").isEmpty())
        assertTrue(e.search(null, "guest-1").isEmpty())
        assertFalse(host.searches.any { it.first.isBlank() })
        assertEquals(1, e.snapshot()!!.guestCount)
    }

    @Test
    fun snapshotReflectsHostChangesOnNotify() {
        val e = engine()
        assertEquals(null, e.snapshot()!!.playback.track)
        assertTrue(e.snapshot()!!.queue.isEmpty())

        val current = track("q1", "Sally", "Vasco Rossi")
        host.current = SessionPlayback(track = current, isPlaying = true, positionMs = 1500, durationMs = 240_000)
        host.tracks.add(current)
        e.onHostChanged()

        val snap = e.snapshot()!!
        assertEquals("Sally", snap.playback.track!!.title)
        assertTrue(snap.playback.isPlaying)
        assertEquals(1, snap.queue.size)
    }

    // ─────────────────── threading del ponte host ────────────────────

    @Test
    fun hostBridgeIsCalledOutsideEngineLock() {
        // Regressione ANR: il ponte host (AndroidSessionHost) durante enqueue/skip
        // puo' richiedere il Main thread; se il motore tenesse il lock durante la
        // chiamata, un altro thread che rientra nel motore (ticker Main che chiama
        // notifyHostChanged) resterebbe bloccato -> deadlock. Qui simuliamo un
        // ponte che rientra nel motore da un thread separato e verifichiamo che
        // approve() e skip() completino senza bloccarsi.
        val e = engine(
            SessionRules(
                requireApproval = true,
                skipMode = SkipMode.COLLABORATIVE,
                skipVotesRequired = 1,
            )
        )
        val reentered = java.util.concurrent.atomic.AtomicBoolean(false)
        e.host = object : SessionHostBridge {
            override fun playback(): SessionPlayback = SessionPlayback(track = track("q1"))
            override fun queue(): List<SessionTrack> = listOf(track("q1"))
            override fun enqueue(track: SessionTrack, playNext: Boolean): Boolean {
                val t = Thread {
                    e.onHostChanged()
                    reentered.set(true)
                }
                t.start()
                t.join(1_500)
                return reentered.get()
            }

            override fun skip(): Boolean {
                val t = Thread {
                    e.onHostChanged()
                    reentered.set(true)
                }
                t.start()
                t.join(1_500)
                return reentered.get()
            }
        }

        val pendingId = e.propose("guest-1", "Luca", track("p1")).itemId!!
        assertTrue(e.approve(pendingId), "approve non deve andare in deadlock col lock")
        assertTrue(reentered.get())

        reentered.set(false)
        val skip = e.requestSkip("guest-1")
        assertTrue(skip.skipped)
        assertTrue(reentered.get(), "skip non deve andare in deadlock col lock")
    }

    // ────────────────── proponenti e votanti per nome ──────────────────

    @Test
    fun proposerNameIsKeptInQueueAndUpdatesOnRename() {
        val e = engine(SessionRules(requireApproval = true))
        val id = e.propose("guest-1", "Ospite 45", track("t1", "Sally")).itemId!!
        assertEquals("Ospite 45", e.snapshot()!!.pending[0].proposedBy)
        assertTrue(e.approve(id))
        assertEquals("Ospite 45", e.snapshot()!!.queue[0].proposedBy)

        // il cambio nome aggiorna anche il brano gia' in coda
        assertTrue(e.updateGuestName("guest-1", "Luca"))
        assertEquals("Luca", e.snapshot()!!.queue[0].proposedBy)
        assertFalse(e.updateGuestName("guest-1", "   "))

        // anche senza approvazione il proponente viene ricordato in coda
        val e2 = engine(SessionRules(requireApproval = false))
        assertEquals("queued", e2.propose("guest-2", "Giulia", track("t2")).status)
        assertEquals("Giulia", e2.snapshot()!!.queue.first { it.track.id == "t2" }.proposedBy)
    }

    @Test
    fun votersAreExposedByNameAndRenameApplies() {
        val e = engine(SessionRules(votingEnabled = true))
        host.tracks.add(track("q1", "Sally"))
        e.onHostChanged()
        assertTrue(e.vote("guest-1", "q1", up = true).ok)
        assertTrue(e.vote("guest-2", "q1", up = true).ok)
        e.updateGuestName("guest-1", "Luca")
        e.updateGuestName("guest-2", "Giulia")

        var item = e.snapshot()!!.queue[0]
        assertEquals(listOf("Luca", "Giulia"), item.votedUpBy)
        assertTrue(item.votedDownBy.isEmpty())

        assertTrue(e.vote("guest-2", "q1", up = false).ok)
        item = e.snapshot()!!.queue[0]
        assertEquals(listOf("Luca"), item.votedUpBy)
        assertEquals(listOf("Giulia"), item.votedDownBy)

        // rinomina: il nome del votante cambia in corsa
        assertTrue(e.updateGuestName("guest-2", "Anna"))
        item = e.snapshot()!!.queue[0]
        assertEquals(listOf("Anna"), item.votedDownBy)
    }

    // ───────────────────────────── JSON ──────────────────────────────

    @Test
    fun snapshotJsonRoundTrip() {
        val current = track("q1", "Sally", "Vasco Rossi")
        host.tracks.add(current)
        host.current = SessionPlayback(track = current, isPlaying = true, positionMs = 1200, durationMs = 240_000)
        val e = engine(SessionRules(requireApproval = true))
        e.propose("guest-1", "Luca", track("p1", "Luna"))

        val snap = e.snapshot()!!
        val json = SessionJson.encodeToString(SessionSnapshot.serializer(), snap)
        val back = SessionJson.decodeFromString(SessionSnapshot.serializer(), json)
        assertEquals(snap, back)
        assertTrue(json.contains("\"active\":true"))
        assertTrue(json.contains("\"code\":\"K7M2QX\""))

        val request = QueueRequest(guestId = "g", guestName = "Luca", track = track("x"), playNext = true)
        val requestJson = SessionJson.encodeToString(QueueRequest.serializer(), request)
        assertEquals(request, SessionJson.decodeFromString(QueueRequest.serializer(), requestJson))
    }

}
