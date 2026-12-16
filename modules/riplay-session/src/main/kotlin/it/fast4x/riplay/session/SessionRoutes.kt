package it.fast4x.riplay.session

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.response.respondTextWriter
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.coroutines.flow.transformWhile
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

/**
 * RiPlay Session — endpoint HTTP della Sessione di gruppo.
 *
 * Montati DENTRO l'applicazione Ktor del RelayServer tramite extraModules
 * (stessa porta del server di streaming, nessuna porta nuova). NON installa
 * ContentNegotiation (lo installa gia' il bridge Music Assistant nella stessa
 * app: DuplicatePluginException) ne' IgnoreTrailingSlash (lo installa
 * relayEndpoints): l'encoding JSON e' fatto a mano con [SessionJson].
 *
 * Endpoint, tutti sotto /session/{code} (codice sbagliato o sessione non
 * attiva = 404 senza indizi, stessa convenzione di /relay/{token}):
 * - GET  /session/{code}          pagina ospite (HTML single-file, zero asset esterni)
 * - GET  /session/{code}/state    snapshot JSON (regole, now playing, coda, attese, ospiti)
 * - GET  /session/{code}/events   SSE: snapshot iniziale + push a ogni cambiamento
 * - GET  /session/{code}/cover    cover del brano (?t=<trackId>), servita dall'host
 * - GET  /session/{code}/search   ricerca mediata dall'host (?q=...)
 * - POST /session/{code}/queue    propone/aggiunge un brano
 * - POST /session/{code}/vote     voto su un brano in coda
 * - POST /session/{code}/name     cambio del nome mostrato dell'ospite
 * - POST /session/{code}/skip     voto di skip sul brano corrente
 *
 * Dimensione massima dei body POST: 16 KB (oltre -> 400). I guestId arrivano
 * dal body oppure dall'header X-RiPlay-Guest; id e nomi vengono sanificati dal
 * motore (nessun carattere di controllo in ingresso).
 */
fun Application.sessionEndpoints(engine: SessionEngine = SessionManager.engine) {
    routing {
        route("/session/{code}") {

            // ── pagina ospite ───────────────────────────────────────────────
            get {
                val code = call.parameters["code"]
                if (!engine.codeMatches(code)) {
                    return@get call.respondText("", status = HttpStatusCode.NotFound)
                }
                call.response.headers.append(HttpHeaders.CacheControl, "no-store")
                call.respondText(
                    text = SessionWeb.guestPage,
                    contentType = ContentType.Text.Html.withParameter("charset", "utf-8"),
                )
            }

            // ── snapshot JSON ──────────────────────────────────────────────
            get("/state") {
                val code = call.parameters["code"]
                if (!engine.codeMatches(code)) {
                    return@get call.respondText("", status = HttpStatusCode.NotFound)
                }
                // La pagina ospite passa ?g=<guestId>&n=<nome>: teniamo viva la
                // presenza e ricordiamo il nome mostrato (proponente/votante).
                call.request.queryParameters["g"]?.let { gid ->
                    engine.touchGuest(gid, call.request.queryParameters["n"])
                }
                val snapshot = engine.snapshot()
                    ?: return@get call.respondText("", status = HttpStatusCode.NotFound)
                call.response.headers.append(HttpHeaders.CacheControl, "no-store")
                call.respondText(
                    text = SessionJson.encodeToString(SessionSnapshot.serializer(), snapshot),
                    contentType = ContentType.Application.Json,
                )
            }

            // ── SSE: push dello stato agli ospiti ──────────────────────────
            get("/events") {
                val code = call.parameters["code"]
                if (!engine.codeMatches(code)) {
                    return@get call.respondText("", status = HttpStatusCode.NotFound)
                }
                call.request.queryParameters["g"]?.let { gid ->
                    engine.touchGuest(gid, call.request.queryParameters["n"])
                }
                call.response.headers.append(HttpHeaders.CacheControl, "no-store")
                call.respondTextWriter(ContentType.Text.EventStream) {
                    write("retry: 3000\n\n")
                    flush()
                    engine.state
                        .transformWhile { snapshot ->
                            emit(snapshot)
                            snapshot != null
                        }
                        .collect { snapshot ->
                            if (snapshot == null) {
                                write("event: closed\ndata: {}\n\n")
                            } else {
                                val payload = SessionJson.encodeToString(SessionSnapshot.serializer(), snapshot)
                                write("data: $payload\n\n")
                            }
                            flush()
                        }
                }
            }

            // ── cover del brano (risolta dall'host, con cache) ─────────────
            get("/cover") {
                val code = call.parameters["code"]
                if (!engine.codeMatches(code)) {
                    return@get call.respondText("", status = HttpStatusCode.NotFound)
                }
                val trackId = call.request.queryParameters["t"]?.trim()
                if (trackId.isNullOrEmpty()) {
                    return@get call.respondText("", status = HttpStatusCode.NotFound)
                }
                val snapshot = engine.snapshot()
                    ?: return@get call.respondText("", status = HttpStatusCode.NotFound)
                val track = snapshot.playback.track?.takeIf { it.id == trackId }
                    ?: snapshot.queue.firstOrNull { it.track.id == trackId }?.track
                    ?: snapshot.pending.firstOrNull { it.track.id == trackId }?.track
                    ?: return@get call.respondText("", status = HttpStatusCode.NotFound)
                val cover = SessionCovers.load(engine.host, track)
                    ?: return@get call.respondText("", status = HttpStatusCode.NotFound)
                call.response.headers.append(HttpHeaders.CacheControl, "private, max-age=300")
                call.respondBytes(
                    bytes = cover.bytes,
                    contentType = ContentType.parse(cover.contentType),
                    status = HttpStatusCode.OK,
                )
            }

            // ── ricerca mediata dall'host ──────────────────────────────────
            get("/search") {
                val code = call.parameters["code"]
                if (!engine.codeMatches(code)) {
                    return@get call.respondText("", status = HttpStatusCode.NotFound)
                }
                val query = call.request.queryParameters["q"]
                val guestId = call.request.queryParameters["g"] ?: call.guestHeader()
                val guestName = call.request.queryParameters["n"]
                val results = engine.search(query, guestId, guestName, limit = 20)
                call.response.headers.append(HttpHeaders.CacheControl, "no-store")
                call.respondJson(SearchResponse(results = results))
            }
            // ── proposte / aggiunta in coda ────────────────────────────────
            post("/queue") {
                val code = call.parameters["code"]
                if (!engine.codeMatches(code)) {
                    return@post call.respondText("", status = HttpStatusCode.NotFound)
                }
                val request = call.readJsonOrNull<QueueRequest>()
                    ?: return@post call.respondJson(
                        ErrorResponse("invalid_body"),
                        status = HttpStatusCode.BadRequest,
                    )
                val guestId = request.guestId.ifBlank { call.guestHeader().orEmpty() }
                val response = engine.propose(
                    guestId = guestId,
                    guestName = request.guestName,
                    track = request.track,
                    playNext = request.playNext,
                )
                call.respondJson(response)
            }

            // ── voto su un brano in coda ───────────────────────────────────
            post("/vote") {
                val code = call.parameters["code"]
                if (!engine.codeMatches(code)) {
                    return@post call.respondText("", status = HttpStatusCode.NotFound)
                }
                val request = call.readJsonOrNull<VoteRequest>()
                    ?: return@post call.respondJson(
                        ErrorResponse("invalid_body"),
                        status = HttpStatusCode.BadRequest,
                    )
                val up = when (request.direction.lowercase()) {
                    "up" -> true
                    "down" -> false
                    else -> return@post call.respondJson(
                        ErrorResponse("invalid_direction"),
                        status = HttpStatusCode.BadRequest,
                    )
                }
                val guestId = request.guestId.ifBlank { call.guestHeader().orEmpty() }
                val response = engine.vote(guestId, request.itemId, up)
                call.respondJson(response)
            }

            // ── cambio nome ospite ─────────────────────────────────────────
            post("/name") {
                val code = call.parameters["code"]
                if (!engine.codeMatches(code)) {
                    return@post call.respondText("", status = HttpStatusCode.NotFound)
                }
                val request = call.readJsonOrNull<NameRequest>()
                    ?: return@post call.respondJson(
                        ErrorResponse("invalid_body"),
                        status = HttpStatusCode.BadRequest,
                    )
                val guestId = request.guestId.ifBlank { call.guestHeader().orEmpty() }
                val ok = engine.updateGuestName(guestId, request.guestName)
                call.respondJson(
                    NameResponse(
                        ok = ok,
                        guestName = if (ok) SessionEngine.sanitizeName(request.guestName) else null,
                        reason = if (ok) null else "invalid_name",
                    )
                )
            }

            // ── voto di skip ───────────────────────────────────────────────
            post("/skip") {
                val code = call.parameters["code"]
                if (!engine.codeMatches(code)) {
                    return@post call.respondText("", status = HttpStatusCode.NotFound)
                }
                val request = call.readJsonOrNull<SkipRequest>()
                    ?: return@post call.respondJson(
                        ErrorResponse("invalid_body"),
                        status = HttpStatusCode.BadRequest,
                    )
                val guestId = request.guestId.ifBlank { call.guestHeader().orEmpty() }
                call.respondJson(engine.requestSkip(guestId))
            }
        }
    }
}

// ───────────────────────────── helper interni ─────────────────────────────

private const val MAX_BODY_BYTES = 16 * 1024
private const val GUEST_HEADER = "X-RiPlay-Guest"

private fun ApplicationCall.guestHeader(): String? =
    request.headers[GUEST_HEADER]?.takeIf { it.isNotBlank() }

private suspend inline fun <reified T> ApplicationCall.readJsonOrNull(): T? {
    val declared = request.headers[HttpHeaders.ContentLength]?.toLongOrNull()
    if (declared != null && declared > MAX_BODY_BYTES) return null
    val body = runCatching { receiveText() }.getOrNull() ?: return null
    if (body.length > MAX_BODY_BYTES) return null
    if (body.isBlank()) return null
    return runCatching { SessionJson.decodeFromString<T>(body) }.getOrNull()
}

private suspend inline fun <reified T> ApplicationCall.respondJson(
    value: T,
    status: HttpStatusCode = HttpStatusCode.OK,
) {
    respondText(
        text = SessionJson.encodeToString(value),
        contentType = ContentType.Application.Json,
        status = status,
    )
}
