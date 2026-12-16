package it.fast4x.riplay.server

import io.ktor.server.application.Application
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import java.io.File
import java.io.InputStream
import java.net.NetworkInterface
import java.security.SecureRandom

/**
 * RiPlay Relay — server di streaming locale (Fase 2), engine Ktor CIO.
 *
 * Modulo condiviso relayserver: identico comportamento su Android e desktop.
 *
 * Doppio ruolo:
 * 1. sorgente per il cast UPnP/DLNA (Android) dei contenuti senza URL diretto
 *    (file locali, Music Vault, content://): il `SetAVTransportURI` punta a
 *    `http://<ip-telefono>:<porta>/relay/<token>/s/<id>` e l'altoparlante scarica
 *    lo stream dal telefono
 * 2. sorgente generica per software esterni (VLC, browser, altri RiPlay):
 *    playlist M3U della coda corrente + endpoint info, protetti da token
 *
 * Sicurezza:
 * - token di accesso casuale, generato al primo avvio e persistente (link M3U stabili)
 * - solo i brani nel registro (whitelist) sono servibili
 * - il server ascolta solo sulla LAN: nessuna esposizione oltre la rete locale
 *
 * Le parti dipendenti dalla piattaforma sono iniettate dal chiamante
 * (androidApp -> AndroidRelay.kt, composeApp jvmMain -> DesktopRelay.kt):
 * - [RelayStreamSource]: da dove vengono i byte dei brani (file/content Android,
 *   percorsi file desktop, buffer nei test)
 * - [RelayTokenStore]: dove persiste il token di accesso (SharedPreferences su
 *   Android, ~/.riplay/relay.properties su desktop)
 *
 * Moduli aggiuntivi sulla STESSA applicazione Ktor (stessa porta, stesso token):
 * - [extraModules]: funzioni opzionali che installano ulteriori routing/plugins
 *   nell'applicazione del relay, invocate DOPO relayEndpoints con il token
 *   corrente. Oggi ospita il bridge Music Assistant (modulo riplay-bridge,
 *   API /api/v1 della libreria per il provider Python esterno): il bridge non
 *   apre porte nuove e non eroga byte, pubblica solo URL verso /relay/<token>/s/<id>.
 *   null/assente = applicazione identica a prima (solo relay).
 */
class RelayServer(
    private val registry: RelayRegistry,
    source: RelayStreamSource? = null,
    private val tokenStore: RelayTokenStore? = null,
    private val preferredPort: Int = DEFAULT_PORT,
    private val extraModules: (Application.(token: String) -> Unit)? = null,
) {

    /** Sorgente dei byte: iniettabile nei test, obbligatoria in produzione. */
    private val effectiveSource: RelayStreamSource = source ?: NullRelaySource

    private var embedded: io.ktor.server.engine.EmbeddedServer<*, *>? = null

    @Volatile
    var actualPort: Int = preferredPort
        private set

    @Volatile
    var token: String = loadOrCreateToken()
        private set

    val isRunning: Boolean
        get() = embedded != null

    /**
     * Avvia il server su [preferredPort] o, se occupata, sulle successive
     * (fino a [PORT_ATTEMPTS]). Ritorna true se avviato.
     *
     * r2: log diagnostici con tag esplicito (visibili anche filtrando logcat per
     * tag) e catch su Throwable: un errore di classe mancante (es. R8 in build
     * release) e' un Error e prima della r2 usciva dal loop senza log utile.
     * Nota Ktor 3.6: start(wait=false) e' sincrono (runBlocking) e rilancia gli
     * errori di bind: il catch qui e' attendibile.
     *
     * r3: host esplicito "0.0.0.0" (default della funzione embeddedServer in Ktor
     * 3.6, reso esplicito qui per garantire l'ascolto su TUTTE le interfacce: con
     * un bind su loopback il server risultava avviato ma nessun client della LAN
     * poteva collegarsi). Log del bind esplicito nel messaggio di avvio.
     */
    fun start(): Boolean {
        if (embedded != null) return true
        repeat(PORT_ATTEMPTS) { attempt ->
            val port = preferredPort + attempt
            try {
                RelayLog.i(TAG, "start: tentativo bind 0.0.0.0:%d (%d/%d)", port, attempt + 1, PORT_ATTEMPTS)
                val server = embeddedServer(CIO, host = "0.0.0.0", port = port) {
                    relayEndpoints(token = token, registry = registry, source = effectiveSource)
                    // Moduli aggiuntivi nella STESSA applicazione Ktor (stessa porta,
                    // stesso token): oggi il bridge Music Assistant (riplay-bridge).
                    // Vedi BridgeIntegration.kt (androidApp) e DesktopBridge.kt (desktop).
                    extraModules?.invoke(this, token)
                }
                server.start(wait = false)
                embedded = server
                actualPort = port
                RelayLog.i(
                    TAG, "server AVVIATO su 0.0.0.0:%d (tutte le interfacce; token %s...)",
                    port, token.take(4)
                )
                return true
            } catch (e: Throwable) {
                RelayLog.w(
                    e, TAG, "porta %d non disponibile (tentativo %d/%d): %s: %s",
                    port, attempt + 1, PORT_ATTEMPTS, e.javaClass.name, e.message
                )
            }
        }
        RelayLog.e(
            TAG, "nessuna porta libera da %d a %d (bind su 0.0.0.0, tutte le interfacce)",
            preferredPort, preferredPort + PORT_ATTEMPTS - 1
        )
        return false
    }

    fun stop() {
        runCatching { embedded?.stop(500, 1_000) }
        embedded = null
        RelayLog.i(TAG, "server FERMATO")
    }

    /** Origin del server (schema://ip:porta) sull'interfaccia LAN consigliata. */
    fun originUrl(): String? {
        val ip = firstLanIpv4() ?: return null
        return "http://$ip:$actualPort"
    }

    /** Base URL del server sull'interfaccia Wi-Fi/LAN corrente (null se offline). */
    fun baseUrl(): String? {
        val ip = firstLanIpv4()
        if (ip == null) {
            RelayLog.w(TAG, "baseUrl: nessun indirizzo IPv4 LAN rilevato (Wi-Fi spento o solo VPN/cellulare?)")
            return null
        }
        return "http://$ip:$actualPort/relay/$token"
    }

    /** URL stream per una traccia (usato dal cast per il SetAVTransportURI). */
    fun streamUrlFor(track: RelayTrack): String? =
        baseUrl()?.let { RelayUris.streamUrl(it, track) }

    // ─────────────────── Token ───────────────────

    private fun loadOrCreateToken(): String {
        tokenStore?.load()?.let { return it }
        val bytes = ByteArray(12)
        SecureRandom().nextBytes(bytes)
        val token = bytes.joinToString("") { "%02x".format(it) }
        tokenStore?.save(token)
        return token
    }

    companion object {

        /** Tag per i log diagnostici (filtrabile anche in console/logcat). */
        const val TAG = "RelayServer"

        const val DEFAULT_PORT = 8765
        const val PORT_ATTEMPTS = 10

        private val VIRTUAL_INTERFACE_HINTS = listOf(
            "virtualbox", "vbox", "host-only", "host only", "vmware", "hyper-v", "vethernet",
            "virtual", "docker", "wsl", "bluetooth", "tap-", "tap windows", "openvpn",
            "wireguard", "tailscale", "zerotier", "hamachi", "radmin", "teredo", "tunnel",
            "wan miniport", "ras async", "p2p-", "rmnet", "dummy", "iftype53", "zt", "wg",
        )

        private fun isVirtualLike(label: String): Boolean =
            VIRTUAL_INTERFACE_HINTS.any { label.contains(it) }

        private fun isWirelessLike(label: String): Boolean =
            label.contains("wi-fi") || label.contains("wifi") ||
                label.contains("wireless") || label.contains("wlan")

        private fun isEthernetLike(label: String): Boolean =
            label.contains("ethernet") || label.startsWith("eth") || label.contains("en0")

        /**
         * IPv4 scelto dal sistema per la rotta di default (stessa tecnica di
         * `ip route get`: un socket UDP "connect" non invia pacchetti e fa
         * scegliere al kernel l'indirizzo sorgente). Su desktop con Wi-Fi/internet
         * restituisce l'IP reale della scheda in uso; null se non c'e' rotta.
         */
        private fun defaultRouteIpv4(): String? = runCatching {
            java.net.DatagramSocket().use { socket ->
                socket.connect(java.net.InetSocketAddress("192.0.2.1", 81))
                socket.localAddress?.hostAddress?.substringBefore('/')
            }
        }.getOrNull()?.takeIf { it.isNotBlank() && !it.startsWith("127.") && !it.startsWith("169.254.") }

        /**
         * Tutti gli indirizzi IPv4 LAN utilizzabili, ordinati per preferenza
         * (il primo e' quello consigliato: [LanAddress.recommended]).
         *
         * Fix multi-interfaccia (desktop Windows con VirtualBox/VMware/VPN):
         * la vecchia logica sceglieva il primo nome che iniziava con "eth":
         * l'adapter "VirtualBox Host-Only Ethernet Adapter" di Java ha nome
         * `ethernet_32776` e display "VirtualBox ...", quindi veniva scelto
         * 192.168.56.1 (irraggiungibile dagli altri device della Wi-Fi).
         * Ora:
         * 1. si scartano loopback, point-to-point, 169.254.x e interfacce
         *    virtuali note (VirtualBox, VMware, Hyper-V, VPN, Bluetooth, TAP...);
         * 2. si premia l'indirizzo scelto per la rotta di default (Wi-Fi/cavo
         *    realmente connesso a Internet);
         * 3. si premiano Wi-Fi/wireless, poi ethernet, poi site-local.
         */
        fun lanAddresses(): List<LanAddress> {
            val defaultRoute = defaultRouteIpv4()
            val raw = mutableListOf<LanCandidateInput>()

            runCatching {
                NetworkInterface.getNetworkInterfaces().asSequence().forEach { nif ->
                    if (!nif.isUp || nif.isLoopback || nif.isPointToPoint) return@forEach
                    val name = nif.name.orEmpty()
                    val display = runCatching { nif.displayName }.getOrNull().orEmpty()
                    nif.inetAddresses.asSequence()
                        .filter { !it.isLoopbackAddress }
                        .filterIsInstance<java.net.Inet4Address>()
                        .forEach { address ->
                            val host = address.hostAddress?.substringBefore('/') ?: return@forEach
                            raw.add(
                                LanCandidateInput(
                                    ip = host,
                                    interfaceName = name,
                                    displayName = display.ifBlank { name },
                                    isSiteLocal = address.isSiteLocalAddress,
                                )
                            )
                        }
                }
            }

            val withRecommended = orderLanCandidates(raw, defaultRoute)
            RelayLog.d(
                TAG, "interfacce LAN: %s (rotta default=%s)",
                withRecommended.joinToString {
                    "${it.displayName}/${it.interfaceName}=${it.ip}${if (it.recommended) "*" else ""}"
                },
                defaultRoute ?: "<nessuna>"
            )
            return withRecommended
        }

        /**
         * Ordinamento puro (testabile senza socket reali): scarta indirizzi
         * link-local e interfacce virtuali, poi ordina per preferenza con il
         * primo marcato [LanAddress.recommended].
         */
        internal fun orderLanCandidates(
            raw: List<LanCandidateInput>,
            defaultRoute: String?,
        ): List<LanAddress> {
            val candidates = raw
                .filter { !it.ip.startsWith("169.254.") && !it.ip.startsWith("127.") }
                .filter { candidate ->
                    val label = "${candidate.displayName} ${candidate.interfaceName}".lowercase()
                    !isVirtualLike(label)
                }
                .map { candidate ->
                    val label = "${candidate.displayName} ${candidate.interfaceName}".lowercase()
                    LanAddress(
                        ip = candidate.ip,
                        interfaceName = candidate.interfaceName,
                        displayName = candidate.displayName,
                        recommended = false,
                        preferredOrder = when {
                            candidate.ip == defaultRoute -> 0
                            isWirelessLike(label) -> 1
                            isEthernetLike(label) -> 2
                            candidate.isSiteLocal -> 3
                            else -> 4
                        },
                    )
                }
                .distinctBy { it.ip }
                .sortedWith(compareBy<LanAddress> { it.preferredOrder }.thenBy { it.ip })
            return candidates.mapIndexed { index, address ->
                address.copy(recommended = index == 0)
            }
        }

        /**
         * Miglior IPv4 LAN disponibile (il primo di [lanAddresses]): usato per
         * URL del relay, QR e link ospite. Resta compatibile con i chiamanti
         * storici; per mostrare alternative (multi-interfaccia) usare
         * [lanAddresses].
         */
        fun firstLanIpv4(): String? = lanAddresses().firstOrNull()?.ip
    }
}

/**
 * Indirizzo IPv4 LAN utilizzabile dal relay/sessione, con l'etichetta
 * dell'interfaccia di rete (per mostrare eventuali indirizzi alternativi
 * quando il PC/telefono ha piu' interfacce: Wi-Fi + adapter virtuali).
 */
data class LanAddress(
    val ip: String,
    val interfaceName: String,
    val displayName: String,
    val recommended: Boolean = false,
    val preferredOrder: Int = 4,
)

/** Interfaccia candidata grezza (input all'ordinamento puro testabile). */
internal data class LanCandidateInput(
    val ip: String,
    val interfaceName: String,
    val displayName: String,
    val isSiteLocal: Boolean = true,
)

/**
 * Persistenza del token di accesso del relay (link M3U stabili tra riavvii).
 * Implementazioni: SharedPreferences su Android ("relay_prefs"), file
 * ~/.riplay/relay.properties su desktop.
 */
interface RelayTokenStore {
    /** Token salvato in precedenza, o null se mai generato. */
    fun load(): String?

    /** Salva il token generato. Chiamato una sola volta (primo avvio). */
    fun save(token: String)
}

/**
 * Sorgente di riserva quando nessuna sorgente reale e' stata iniettata
 * (istanze di test/diagnostica): nessun brano e' servibile, risponde sempre 404.
 */
private object NullRelaySource : RelayStreamSource {
    override fun probe(track: RelayTrack): RelayMeta? = null
    override fun open(track: RelayTrack, range: HttpRange?): InputStream? = null
}

/** MIME type dal nome file (per il Content-Type verso i renderer). */
object RelayMime {

    /**
     * Hook per resolver di estensioni specifici della piattaforma. Android lo
     * imposta su android.webkit.MimeTypeMap (stesso comportamento della versione
     * pre-refactor: MimeTypeMap PRIMA, poi la tabella interna); desktop lo lascia
     * null e usa solo la tabella interna.
     */
    @Volatile
    var extensionResolver: ((extension: String) -> String?)? = null

    fun fromFileName(fileName: String?): String? {
        if (fileName.isNullOrBlank()) return null
        // Nome con o senza percorso: l'ultimo segmento dopo '/' (senza slash = nome gia' nudo).
        // CORREZIONE durante la migrazione al modulo condiviso: la versione Android usava
        // substringAfterLast('/', "") che ritorna STRINGA VUOTA quando il nome non contiene
        // slash (es. "song.mp3" da getFileNameFromUri/ContentResolver DISPLAY_NAME): l'estensione
        // andava perduta, fallbackFor non era mai raggiunto e i file uscivano quasi sempre
        // come application/octet-stream. Con missingDelimiterValue = fileName il nome resta
        // intatto e la tabella MIME funziona (Content-Type corretto verso renderer UPnP/VLC).
        val base = fileName.substringAfterLast('/', fileName)
        // Nessun punto = nessuna estensione: null ("" come default e' qui corretto).
        val extension = base.substringAfterLast('.', "").lowercase()
        if (extension.isBlank()) return null
        return extensionResolver?.invoke(extension) ?: fallbackFor(extension)
    }

    /**
     * Estensioni audio/video comuni che il resolver di piattaforma a volte non
     * conosce (MIME dell'ultima versione Android; desktop copre anche wma/aiff/
     * ape/wv/mka che MimeTypeMap non mappa comunque).
     */
    private fun fallbackFor(extension: String): String? = when (extension) {
        "mp3" -> "audio/mpeg"
        "m4a", "mp4", "aac" -> "audio/mp4"
        "flac" -> "audio/flac"
        "ogg", "oga" -> "audio/ogg"
        "opus" -> "audio/ogg"
        "wav" -> "audio/wav"
        "m3u", "m3u8" -> "audio/x-mpegurl"
        // estensioni extra per il desktop (VLC serve un Content-Type valido)
        "wma" -> "audio/x-ms-wma"
        "aif", "aiff" -> "audio/aiff"
        "ape" -> "audio/x-ape"
        "wv" -> "audio/x-wavpack"
        "mka" -> "audio/x-matroska"
        else -> null
    }
}

/**
 * Compone più moduli opzionali per [RelayServer.extraModules] (stessa
 * applicazione Ktor, stessa porta): i moduli nulli (feature disabilitata)
 * vengono semplicemente saltati. Ritorna null se non c'e' alcun modulo attivo
 * (applicazione identica a prima).
 *
 * Usato da androidApp (AndroidRelay.kt) e desktop (DesktopRelay.kt) per montare
 * insieme il bridge Music Assistant (riplay-bridge, opzionale) e la Sessione
 * di gruppo (riplay-session, sempre montata: risponde 404 finche' nessuna
 * sessione e' attiva).
 */
fun combineExtraModules(
    vararg modules: (Application.(token: String) -> Unit)?
): (Application.(token: String) -> Unit)? {
    val active = modules.filterNotNull()
    if (active.isEmpty()) return null
    return { token ->
        active.forEach { module -> module(this, token) }
    }
}
