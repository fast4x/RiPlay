package it.fast4x.riplay.plugins

/**
 * Protocolli (contratti IPC) noti a RiPlay.
 *
 * ATTENZIONE: le costanti di questo enum sono **id di protocollo**, non action.
 * L'action di discovery è una sola per tutto l'ecosistema
 * ([PluginContract.ACTION_EXTENSION]): identifica "app plugin RiPlay", mentre
 * `id` identifica *quale contratto* il plugin implementa (meta-data
 * [PluginContract.META_PROTOCOL] e campo `protocol` del catalogo).
 *
 * La disponibilità per build NON sta qui: è dichiarata in
 * `availablePluginProtocols` nei source set di flavor (`androidFull`,
 * `androidFoss`), così un protocollo esiste solo dove esiste l'integrazione.
 *
 * Aggiungere un protocollo significa:
 *  1. aggiungerlo a questo enum;
 *  2. dichiararlo in [availablePluginProtocols] dei flavor che lo implementano;
 *  3. aggiungere l'action EXTENSION in `<queries>` del manifest di quei flavor;
 *  4. aggiungerlo alla whitelist in `tools/validate_plugins.py`.
 */
enum class PluginProtocol(
    val id: String,
    val supportedVersions: IntRange,
    /**
     * Action di discovery usate dalle versioni legacy del plugin, prima della
     * convenzione `it.fast4x.riplay.plugin.action.EXTENSION`.
     */
    val legacyDiscoveryActions: List<String> = emptyList()
) {

    /**
     * MusicVault v1: le action sono del vendor e non si possono cambiare senza
     * rompere il plugin già distribuito. Restano supportate come fallback.
     */
    MUSIC_VAULT(
        id = "musicvault",
        supportedVersions = 1..1,
        legacyDiscoveryActions = listOf("com.musicvault.action.ENQUEUE")
    ),

    /**
     * Id di protocollo (NON un'action) riservato a un futuro plugin di
     * manutenzione libreria: nessuna build lo implementa ancora.
     */
    MAINTENANCE(
        id = "maintenance",
        supportedVersions = 1..1
    );

    companion object {
        fun fromId(id: String?): PluginProtocol? = entries.firstOrNull { it.id == id }
    }
}
