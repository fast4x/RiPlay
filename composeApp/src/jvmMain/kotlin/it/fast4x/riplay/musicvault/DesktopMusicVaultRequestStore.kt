package it.fast4x.riplay.musicvault

import it.fast4x.riplay.plugins.DesktopPluginSettings
import java.util.Properties

/**
 * Correlazione richiesta/risposta del protocollo MusicVault su desktop.
 *
 * Stessa semantica di [it.fast4x.riplay.musicvault.MusicVaultRequestStore]
 * Android: il request_id generato da RiPlay e' l'unico accettato per quel
 * brano; gli esiti di richieste annullate o vecchie vengono scartati.
 * Persistito su file per riconciliare le richieste rimaste appese dopo un
 * riavvio dell'app.
 */
object DesktopMusicVaultRequestStore {

    private val lock = Any()

    private fun load(): Properties {
        val props = Properties()
        val file = DesktopPluginSettings.pendingRequestsFile()
        if (file.isFile) {
            runCatching { file.inputStream().use { props.load(it) } }
        }
        return props
    }

    private fun store(props: Properties) {
        runCatching {
            val file = DesktopPluginSettings.pendingRequestsFile()
            file.parentFile?.mkdirs()
            file.outputStream().use { props.store(it, "RiPlay desktop MusicVault pending requests") }
        }.onFailure {
            println("[RiPlay-MusicVault] salvataggio richieste pendenti fallito: ${it.message}")
        }
    }

    fun setPending(songId: String, requestId: String) = synchronized(lock) {
        val props = load()
        props.setProperty(songId, requestId)
        store(props)
    }

    fun isPending(songId: String, requestId: String): Boolean = synchronized(lock) {
        if (requestId.isBlank()) return false
        load().getProperty(songId) == requestId
    }

    fun current(songId: String): String? = synchronized(lock) {
        load().getProperty(songId)
    }

    fun clear(songId: String) = synchronized(lock) {
        val props = load()
        if (props.remove(songId) != null) store(props)
    }

    fun snapshot(): Map<String, String> = synchronized(lock) {
        val props = load()
        props.stringPropertyNames().associateWith { props.getProperty(it) }
    }
}
