package it.fast4x.riplay.plugins

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import java.io.File
import java.util.Properties

/**
 * Preferenze desktop dei plugin e di Music Vault, in
 * `~/.riplay/plugins.properties` (stesso modello dei file .properties usati
 * da player/coda desktop).
 */
object DesktopPluginSettings {

    private val prefsFile: File
        get() = File(System.getProperty("user.home"), ".riplay").resolve("plugins.properties")

    /** Revisione osservabile: la UI si ricompone dopo ogni modifica. */
    val revisionState: MutableState<Int> = mutableStateOf(0)
    val revision: Int get() = revisionState.value

    private fun load(): Properties {
        val props = Properties()
        val file = prefsFile
        if (file.isFile) {
            runCatching { file.inputStream().use { props.load(it) } }
        }
        return props
    }

    @Synchronized
    private fun update(block: (Properties) -> Unit) {
        val props = load()
        block(props)
        runCatching {
            val file = prefsFile
            file.parentFile?.mkdirs()
            file.outputStream().use { props.store(it, "RiPlay desktop plugins") }
        }.onFailure {
            println("[RiPlay-Plugins] salvataggio preferenze fallito: ${it.message}")
        }
        revisionState.value = revisionState.value + 1
    }

    /** Abilitazione plugin (default: abilitato se installato, disabilitabile dalla UI). */
    fun isEnabled(id: String): Boolean {
        // Lettura osservabile: i composable che mostrano lo Switch si
        // ricompongono quando setEnabled incrementa la revisione.
        revisionState.value
        val raw = load().getProperty("enabled.$id")?.trim()
        return raw.isNullOrEmpty() || !raw.equals("false", ignoreCase = true)
    }

    fun setEnabled(id: String, enabled: Boolean) = update { it.setProperty("enabled.$id", enabled.toString()) }

    fun vaultDir(): File {
        val raw = load().getProperty("musicvault.vaultDir")?.trim().orEmpty()
        val dir = if (raw.isNotEmpty()) File(raw)
        else File(System.getProperty("user.home"), ".riplay").resolve("MusicVault")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun setVaultDir(dir: File) {
        update { it.setProperty("musicvault.vaultDir", dir.absolutePath) }
    }

    /**
     * Cartella di staging del plugin: ogni richiesta ha una sottocartella
     * dedicata (`<root>/<request_id>`), cosi' l'annullamento o la pulizia non
     * toccano altri download.
     */
    fun stagingRoot(): File {
        val dir = File(System.getProperty("user.home"), ".riplay")
            .resolve("plugin-staging")
            .resolve(DesktopPluginProtocols.MUSIC_VAULT)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /** Persistenza delle richieste pendenti (riconciliazione dopo un riavvio). */
    fun pendingRequestsFile(): File =
        File(System.getProperty("user.home"), ".riplay").resolve("musicvault-pending.properties")
}
