package it.fast4x.riplay.session

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * RiPlay Session — modelli della Sessione di gruppo (coda condivisa in LAN).
 *
 * Tutto serializzabile in JSON con kotlinx.serialization: gli stessi oggetti
 * viaggiano su /session/<code>/state (snapshot per la pagina ospite) e sui
 * POST /queue, /vote, /skip. Niente dipendenze Android: il modulo e' JVM puro.
 *
 * Filosofia: nessun account, nessun cloud. La sessione vive in memoria nel
 * processo host (SessionManager): codice effimero, muore con l'app.
 */

/** Configurazione JSON condivisa (tollerante a campi nuovi/sconosciuti). */
val SessionJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
}

/** Come si puo' saltare il brano in riproduzione. */
@Serializable
enum class SkipMode {
    /** Skip non disponibile per gli ospiti. */
    OFF,
    /** Solo l'host (pannello in RiPlay) puo' saltare. */
    HOST_ONLY,
    /** Gli ospiti votano e lo skip scatta al raggiungimento della soglia. */
    COLLABORATIVE,
}

/** Regole della sessione, decise dall'host e modificabili in corsa. */
@Serializable
data class SessionRules(
    val allowRequests: Boolean = true,
    val requireApproval: Boolean = true,
    val votingEnabled: Boolean = true,
    val skipMode: SkipMode = SkipMode.COLLABORATIVE,
    val skipVotesRequired: Int = 4,
    val maxPendingPerGuest: Int = 2,
)

/**
 * Brano della sessione. [mediaId] e [source] sono per l'host (come risolvere
 * il brano sul player), [id] e' la chiave stabile usata per voti/duplicati.
 */
@Serializable
data class SessionTrack(
    val id: String,
    val title: String,
    val artist: String? = null,
    val album: String? = null,
    val coverUrl: String? = null,
    val durationMs: Long? = null,
    val mediaId: String? = null,
    val source: String? = null,
)

@Serializable
enum class SessionItemState { PENDING, QUEUED }

/**
 * Elemento di coda come visto dagli ospiti: chi lo ha proposto/aggiunto
 * ([proposedBy]) e i nomi mostrati dei votanti (votedUpBy/votedDownBy), cosi'
 * la pagina ospite puo' mostrare "Aggiunto da ..." e chi ha votato ▲/▼.
 * I nomi sono gli pseudonimi scelti dagli ospiti (nessun account).
 */
@Serializable
data class SessionQueueItem(
    val id: String,
    val track: SessionTrack,
    val state: SessionItemState = SessionItemState.QUEUED,
    val proposedBy: String? = null,
    val votesUp: Int = 0,
    val votesDown: Int = 0,
    val votedUpBy: List<String> = emptyList(),
    val votedDownBy: List<String> = emptyList(),
)

/** Stato del player dell'host (chi suona, se in play e a che punto). */
@Serializable
data class SessionPlayback(
    val track: SessionTrack? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long? = null,
)

/**
 * Fotografia completa della sessione servita a /state e via SSE.
 * Non contiene identificativi tecnici degli ospiti (guestId) ne' dati
 * personali: solo il numero di ospiti collegati, gli pseudonimi scelti dagli
 * ospiti (proponenti e votanti) e i conteggi dei voti.
 */
@Serializable
data class SessionSnapshot(
    val active: Boolean = false,
    val code: String? = null,
    val hostName: String? = null,
    val rules: SessionRules = SessionRules(),
    val playback: SessionPlayback = SessionPlayback(),
    val queue: List<SessionQueueItem> = emptyList(),
    val pending: List<SessionQueueItem> = emptyList(),
    val guestCount: Int = 0,
    val skipVotes: Int = 0,
    val skipVotesRequired: Int = 0,
    /** Pseudonimi di chi ha votato lo skip sul brano corrente. */
    val skipVotedBy: List<String> = emptyList(),
)

// ─────────────────────── richieste / risposte HTTP ───────────────────────

@Serializable
data class QueueRequest(
    val guestId: String = "",
    val guestName: String? = null,
    val track: SessionTrack,
    val playNext: Boolean = false,
)

/** status: "pending" | "queued" | "rejected". */
@Serializable
data class QueueResponse(
    val status: String,
    val reason: String? = null,
    val itemId: String? = null,
)

@Serializable
data class VoteRequest(
    val guestId: String = "",
    val itemId: String,
    /** "up" oppure "down". */
    val direction: String,
)

@Serializable
data class VoteResponse(
    val ok: Boolean,
    val votesUp: Int = 0,
    val votesDown: Int = 0,
    val reason: String? = null,
)

@Serializable
data class SkipRequest(val guestId: String = "")

@Serializable
data class SkipResponse(
    val ok: Boolean,
    val votes: Int = 0,
    val required: Int = 0,
    val skipped: Boolean = false,
    val reason: String? = null,
)

@Serializable
data class SearchResponse(val results: List<SessionTrack> = emptyList())

@Serializable
data class NameRequest(
    val guestId: String = "",
    val guestName: String? = null,
)

@Serializable
data class NameResponse(
    val ok: Boolean,
    val guestName: String? = null,
    val reason: String? = null,
)

@Serializable
data class ErrorResponse(val error: String)
