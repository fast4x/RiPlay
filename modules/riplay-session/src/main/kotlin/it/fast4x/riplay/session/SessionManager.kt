package it.fast4x.riplay.session

import kotlinx.coroutines.flow.StateFlow

/**
 * Facciata singleton della Sessione di gruppo (stesso stile di RelayManager):
 * il pannello nelle impostazioni, l'adapter host e le route Ktor condividono
 * questa unica istanza di [SessionEngine].
 *
 * Lo stato vive SOLO in memoria nel processo dell'host: nessuna persistenza,
 * nessun account, nessun dato su disco. Chiusa l'app (o premuto "Termina
 * sessione"), il codice non esiste piu' e il link ospite risponde 404.
 */
object SessionManager {

    /** Motore condiviso: stato, regole, proposte, voti. */
    val engine: SessionEngine = SessionEngine()

    /** Snapshot reattivo della sessione (null = nessuna sessione attiva). */
    val state: StateFlow<SessionSnapshot?> get() = engine.state

    val isActive: Boolean get() = engine.isActive()

    /** Installa il ponte verso il player/coda reali dell'host (PR 3/4). */
    fun installHost(bridge: SessionHostBridge) {
        engine.host = bridge
    }

    /** Avvia una sessione con codice effimero e regole date. */
    fun start(hostName: String? = null, rules: SessionRules = SessionRules()): SessionSnapshot =
        engine.start(hostName, rules)

    fun stop() = engine.stop()

    fun setRules(rules: SessionRules) {
        engine.setRules(rules)
    }

    fun updateRules(transform: (SessionRules) -> SessionRules) {
        val current = engine.snapshot()?.rules ?: SessionRules()
        engine.setRules(transform(current))
    }

    /** L'host approva/rifiuta una proposta in attesa. */
    fun approve(itemId: String): Boolean = engine.approve(itemId)
    fun reject(itemId: String): Boolean = engine.reject(itemId)

    /** Notifica cambi di coda/now playing dell'host (aggiorna gli ospiti). */
    fun notifyHostChanged() = engine.onHostChanged()

    /** Percorso relativo della pagina ospite (es. /session/K7M2QX). */
    fun guestPath(code: String): String = "/session/" + code.trim().uppercase()

    /** URL completo della pagina ospite dato l'origin dell'host (es. http://192.168.1.23:8765). */
    fun guestUrl(origin: String, code: String): String = origin.trimEnd('/') + guestPath(code)

    /**
     * Estrae l'origin (schema://host:porta) dal baseUrl del relay
     * (`http://host:porta/relay/<token>`): la pagina ospite vive sulla STESSA
     * porta del server di streaming, ma fuori dal path /relay/<token>.
     */
    fun originFromRelayBaseUrl(relayBaseUrl: String?): String? {
        val base = relayBaseUrl?.trim().orEmpty()
        if (base.isEmpty()) return null
        val origin = base.substringBefore("/relay/").trimEnd('/')
        return origin.takeIf { it.startsWith("http://") || it.startsWith("https://") }
    }
}
