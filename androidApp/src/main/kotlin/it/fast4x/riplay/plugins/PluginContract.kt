package it.fast4x.riplay.plugins

/**
 * Contratto generico "RiPlay Extension" (versione 1).
 *
 * Un plugin RiPlay è un'app Android separata che espone un Service esportato
 * con intent-filter su [ACTION_EXTENSION] e dichiara nei meta-data del service
 * il protocollo che implementa.
 *
 * Direzione RiPlay -> plugin (startForegroundService con intent esplicito):
 *   - ACTION_EXTENSION con EXTRA_OP = [OP_ENQUEUE] oppure [OP_CANCEL]
 *
 * Direzione plugin -> RiPlay (broadcast esplicito con setPackage(callback)):
 *   - ACTION_RESULT_STARTED / PROGRESS / COMPLETED / FAILED
 *
 * L'action non identifica il plugin: identifica l'ecosistema. Identità e
 * protocollo arrivano dai meta-data (vedi [META_PROTOCOL]) e dal package nel
 * catalogo. La specifica completa è in docs/plugins/protocol.md.
 *
 * MusicVault v1 usa ancora le action legacy `com.musicvault.action.*`
 * (vedi [it.fast4x.riplay.musicvault.VaultPluginContract]) e viene trattato
 * come entry point alternativo.
 */
object PluginContract {

    /** Versione del contratto generico. Incrementa in caso di breaking change. */
    const val PROTOCOL_VERSION = 1

    // ---------------------------------------------------------------------
    // Azioni RiPlay -> plugin
    // ---------------------------------------------------------------------
    const val ACTION_EXTENSION = "it.fast4x.riplay.plugin.action.EXTENSION"

    // ---------------------------------------------------------------------
    // Azioni plugin -> RiPlay
    // ---------------------------------------------------------------------
    const val ACTION_RESULT_STARTED = "it.fast4x.riplay.plugin.action.RESULT_STARTED"
    const val ACTION_RESULT_PROGRESS = "it.fast4x.riplay.plugin.action.RESULT_PROGRESS"
    const val ACTION_RESULT_COMPLETED = "it.fast4x.riplay.plugin.action.RESULT_COMPLETED"
    const val ACTION_RESULT_FAILED = "it.fast4x.riplay.plugin.action.RESULT_FAILED"

    // ---------------------------------------------------------------------
    // Meta-data del service (identità del plugin)
    // ---------------------------------------------------------------------
    /** Id stabile del plugin, uguale a `id` nel catalogo. */
    const val META_ID = "it.fast4x.riplay.plugin.ID"

    /** Id del protocollo implementato (es. "musicvault"). */
    const val META_PROTOCOL = "it.fast4x.riplay.plugin.PROTOCOL"

    /** Versione del protocollo implementata dal plugin. */
    const val META_PROTOCOL_VERSION = "it.fast4x.riplay.plugin.PROTOCOL_VERSION"

    // ---------------------------------------------------------------------
    // Extra comuni
    // ---------------------------------------------------------------------
    /** Id del protocollo, echo nelle risposte. */
    const val EXTRA_PROTOCOL = "protocol"

    /** Versione del protocollo del mittente, echo nelle risposte. */
    const val EXTRA_PROTOCOL_VERSION = "protocol_version"

    /** Operazione richiesta: [OP_ENQUEUE] o [OP_CANCEL]. */
    const val EXTRA_OP = "op"
    const val OP_ENQUEUE = "enqueue"
    const val OP_CANCEL = "cancel"

    /** Identificativo univoco della richiesta (UUID), echo nelle risposte. */
    const val EXTRA_REQUEST_ID = "request_id"

    /** Package dell'app chiamante: il plugin invia le risposte a questo package. */
    const val EXTRA_CALLBACK_PACKAGE = "callback_package"
}
