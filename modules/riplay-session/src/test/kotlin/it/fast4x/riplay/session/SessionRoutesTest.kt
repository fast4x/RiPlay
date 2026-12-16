package it.fast4x.riplay.session

import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.application.install
import io.ktor.server.routing.IgnoreTrailingSlash
import io.ktor.server.testing.testApplication
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SessionRoutesTest {

    private val host = FakeSessionHost()

    private fun engine(): SessionEngine {
        val e = SessionEngine(codeGenerator = { "K7M2QX" })
        e.host = host
        e.start(
            "Marco",
            SessionRules(
                requireApproval = true,
                skipMode = SkipMode.COLLABORATIVE,
                skipVotesRequired = 2,
            ),
        )
        return e
    }

    @Test
    fun guestPageAndStateOnlyWithValidCode() = testApplication {
        val engine = engine()
        host.tracks.add(track("q1", "Sally", "Vasco"))
        engine.onHostChanged()
        application {
            install(IgnoreTrailingSlash)
            sessionEndpoints(engine)
        }
        val client = createClient { }

        val page = client.get("/session/K7M2QX")
        assertEquals(HttpStatusCode.OK, page.status)
        val html = page.bodyAsText()
        assertTrue(html.contains("RiPlay"))
        assertTrue(html.contains("id=\"app\""))
        // pagina ospite: filtro coda + supporto cover reali (con fallback)
        assertTrue(html.contains("id=\"queueFilter\""))
        assertTrue(html.contains("cover-img"))
        assertTrue(html.contains("paintCover"))
        assertEquals(HttpStatusCode.OK, client.get("/session/K7M2QX/").status)

        // codice errato = 404 senza indizi, identico al relay
        assertEquals(HttpStatusCode.NotFound, client.get("/session/WRONG1").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/session/WRONG1/state").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/session/WRONG1/search?q=x").status)

        val state = client.get("/session/K7M2QX/state")
        assertEquals(HttpStatusCode.OK, state.status)
        val snap = SessionJson.decodeFromString(SessionSnapshot.serializer(), state.bodyAsText())
        assertTrue(snap.active)
        assertEquals("K7M2QX", snap.code)
        assertEquals("Marco", snap.hostName)
        assertEquals(1, snap.queue.size)
    }

    @Test
    fun coverEndpointServesHostImageOnlyForSessionTracks() = testApplication {
        val engine = engine()
        val png = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4
        )
        host.tracks.add(track("q1", "Sally", "Vasco"))
        host.covers["q1"] = png
        engine.onHostChanged()
        application {
            install(IgnoreTrailingSlash)
            sessionEndpoints(engine)
        }
        val client = createClient { }

        // cover fornita dal ponte host (es. file locale / content://)
        val res = client.get("/session/K7M2QX/cover?t=q1")
        assertEquals(HttpStatusCode.OK, res.status)
        assertTrue(res.contentType()?.match(ContentType.Image.PNG) == true)
        assertTrue(res.readRawBytes().contentEquals(png))

        // brano non presente nella sessione / parametro mancante / codice errato
        assertEquals(HttpStatusCode.NotFound, client.get("/session/K7M2QX/cover?t=nope").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/session/K7M2QX/cover").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/session/WRONG1/cover?t=q1").status)
    }

    @Test
    fun queueVoteSkipAndSearchFlow() = testApplication {
        val engine = engine()
        val current = track("q1", "Sally", "Vasco")
        host.tracks.add(current)
        host.current = SessionPlayback(track = current, isPlaying = true, durationMs = 200_000)
        host.searchCatalog = listOf(
            track("r1", "Albachiara", "Vasco"),
            track("r2", "Bollicine", "Vasco"),
        )
        engine.onHostChanged()
        application {
            install(IgnoreTrailingSlash)
            sessionEndpoints(engine)
        }
        val client = createClient { }

        // ricerca mediata dall'host
        val searchBody = client.get("/session/K7M2QX/search?q=alba&g=guest-1").bodyAsText()
        val search = SessionJson.decodeFromString(SearchResponse.serializer(), searchBody)
        assertEquals(listOf("r1"), search.results.map { it.id })

        // proposta -> in attesa di approvazione
        val queueRes = client.post("/session/K7M2QX/queue") {
            contentType(ContentType.Application.Json)
            setBody(
                SessionJson.encodeToString(
                    QueueRequest.serializer(),
                    QueueRequest(guestId = "guest-1", guestName = "Luca", track = track("r1", "Albachiara")),
                )
            )
        }
        assertEquals(HttpStatusCode.OK, queueRes.status)
        val queued = SessionJson.decodeFromString(QueueResponse.serializer(), queueRes.bodyAsText())
        assertEquals("pending", queued.status)
        assertTrue(queued.itemId != null)

        // l'host approva dal pannello (stessa istanza in-process)
        assertTrue(engine.approve(queued.itemId))
        assertEquals(2, engine.snapshot()!!.queue.size)
        // il proponente resta segnalato anche una volta entrato in coda
        assertEquals("Luca", engine.snapshot()!!.queue.first { it.track.id == "r1" }.proposedBy)

        // voto su un brano in coda
        val voteRes = client.post("/session/K7M2QX/vote") {
            contentType(ContentType.Application.Json)
            setBody(
                SessionJson.encodeToString(
                    VoteRequest.serializer(),
                    VoteRequest(guestId = "guest-1", itemId = "q1", direction = "up"),
                )
            )
        }
        assertEquals(HttpStatusCode.OK, voteRes.status)
        val vote = SessionJson.decodeFromString(VoteResponse.serializer(), voteRes.bodyAsText())
        assertTrue(vote.ok)
        assertEquals(1, vote.votesUp)
        assertEquals(listOf("Luca"), engine.snapshot()!!.queue.first { it.track.id == "q1" }.votedUpBy)

        // cambio nome: aggiorna proponente e votante gia' presenti
        val nameRes = client.post("/session/K7M2QX/name") {
            contentType(ContentType.Application.Json)
            setBody(
                SessionJson.encodeToString(
                    NameRequest.serializer(),
                    NameRequest(guestId = "guest-1", guestName = "Luca Rossi"),
                )
            )
        }
        assertEquals(HttpStatusCode.OK, nameRes.status)
        val name = SessionJson.decodeFromString(NameResponse.serializer(), nameRes.bodyAsText())
        assertTrue(name.ok)
        assertEquals("Luca Rossi", engine.snapshot()!!.queue.first { it.track.id == "r1" }.proposedBy)
        assertEquals(listOf("Luca Rossi"), engine.snapshot()!!.queue.first { it.track.id == "q1" }.votedUpBy)

        // skip collaborativo: soglia 2
        val skip1Body = client.post("/session/K7M2QX/skip") {
            contentType(ContentType.Application.Json)
            setBody(SessionJson.encodeToString(SkipRequest.serializer(), SkipRequest("guest-1")))
        }.bodyAsText()
        val skip1 = SessionJson.decodeFromString(SkipResponse.serializer(), skip1Body)
        assertTrue(skip1.ok)
        assertEquals(1, skip1.votes)
        assertFalse(skip1.skipped)
        // chi ha votato lo skip e' esposto con il nome scelto (aggiornato dal /name)
        assertEquals(listOf("Luca Rossi"), engine.snapshot()!!.skipVotedBy)

        val skip2Body = client.post("/session/K7M2QX/skip") {
            contentType(ContentType.Application.Json)
            setBody(SessionJson.encodeToString(SkipRequest.serializer(), SkipRequest("guest-2")))
        }.bodyAsText()
        val skip2 = SessionJson.decodeFromString(SkipResponse.serializer(), skip2Body)
        assertTrue(skip2.skipped)
        assertEquals(1, host.skipCalls)
        assertTrue(engine.snapshot()!!.skipVotedBy.isEmpty())
    }

    @Test
    fun malformedBodiesAndInvalidDirectionAreRejected() = testApplication {
        val engine = engine()
        application {
            install(IgnoreTrailingSlash)
            sessionEndpoints(engine)
        }
        val client = createClient { }

        val badQueue = client.post("/session/K7M2QX/queue") {
            contentType(ContentType.Application.Json)
            setBody("{not json")
        }
        assertEquals(HttpStatusCode.BadRequest, badQueue.status)
        assertTrue(badQueue.bodyAsText().contains("invalid_body"))

        val badVote = client.post("/session/K7M2QX/vote") {
            contentType(ContentType.Application.Json)
            setBody(
                SessionJson.encodeToString(
                    VoteRequest.serializer(),
                    VoteRequest(guestId = "guest-1", itemId = "q1", direction = "sideways"),
                )
            )
        }
        assertEquals(HttpStatusCode.BadRequest, badVote.status)
        assertTrue(badVote.bodyAsText().contains("invalid_direction"))

        // POST con codice errato
        val wrongCode = client.post("/session/WRONG1/queue") {
            contentType(ContentType.Application.Json)
            setBody(
                SessionJson.encodeToString(
                    QueueRequest.serializer(),
                    QueueRequest(guestId = "guest-1", track = track("x")),
                )
            )
        }
        assertEquals(HttpStatusCode.NotFound, wrongCode.status)

        engine.stop()
        assertEquals(HttpStatusCode.NotFound, client.get("/session/K7M2QX/state").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/session/K7M2QX").status)
    }

}
