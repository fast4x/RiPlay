package it.fast4x.riplay.plugins

import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Discovery dei plugin desktop.
 *
 * Equivalente JVM di [it.fast4x.riplay.plugins.DefaultPluginDiscovery]:
 * invece di `PackageManager.queryIntentServices` cerca cartelle con un
 * `plugin.json` dentro `~/.riplay/plugins` (override: env `RIPLAY_PLUGINS_DIR`).
 * Un plugin e' eseguibile come processo sidecar tramite:
 *  - `executable` (binario/script eseguibile nella cartella del plugin), oppure
 *  - `script` + interprete Python (`interpreter` esplicito o `python3`/`python`/`py -3`).
 */
object DesktopPluginDiscovery {

    const val ERROR_ENTRY_MISSING = "entry_missing"
    const val ERROR_PYTHON_NOT_FOUND = "python_not_found"
    const val ERROR_OUTSIDE_PLUGIN_DIR = "outside_plugin_dir"

    private const val CACHE_TTL_MS = 5_000L

    @Volatile
    private var cache: Pair<Long, List<DesktopInstalledPlugin>>? = null

    private val resolvedInterpreters = java.util.concurrent.ConcurrentHashMap<String, List<String>?>()

    fun pluginsRoot(): File {
        val override = System.getenv("RIPLAY_PLUGINS_DIR")?.trim().orEmpty()
        val dir = if (override.isNotEmpty()) File(override)
        else File(System.getProperty("user.home"), ".riplay").resolve("plugins")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun scan(force: Boolean = false): List<DesktopInstalledPlugin> {
        val now = System.currentTimeMillis()
        if (!force) {
            cache?.let { (timestamp, value) ->
                if (now - timestamp < CACHE_TTL_MS) return value
            }
        }
        val plugins = runCatching { discover() }
            .onFailure { println("[RiPlay-Plugins] scan failed: ${it.message}") }
            .getOrDefault(emptyList())
        cache = now to plugins
        return plugins
    }

    fun invalidate() {
        cache = null
        resolvedInterpreters.clear()
    }

    /** Primo plugin MusicVault eseguibile e compatibile, se installato. */
    fun findMusicVault(force: Boolean = false): DesktopInstalledPlugin? =
        scan(force).firstOrNull { plugin ->
            plugin.manifest.protocol == DesktopPluginProtocols.MUSIC_VAULT &&
                DesktopPluginProtocols.supports(plugin.manifest.protocol, plugin.manifest.protocolVersion) &&
                plugin.runnable
        }

    private fun discover(): List<DesktopInstalledPlugin> {
        val root = pluginsRoot()
        val dirs = root.listFiles { f -> f.isDirectory && !f.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() }
            .orEmpty()

        val result = mutableListOf<DesktopInstalledPlugin>()
        for (dir in dirs) {
            val manifestFile = sequenceOf("plugin.json", "plugin.desktop.json")
                .map { File(dir, it) }
                .firstOrNull { it.isFile }
                ?: continue
            val manifest = runCatching {
                DesktopPluginManifestCodec.parse(manifestFile.readText(Charsets.UTF_8))
            }.onFailure {
                println("[RiPlay-Plugins] manifest non valido in ${manifestFile.absolutePath}: ${it.message}")
            }.getOrNull() ?: continue

            if (!DesktopPluginManifestCodec.isValidId(manifest.id)) {
                println("[RiPlay-Plugins] id plugin non valido: ${manifest.id}")
                continue
            }
            if (manifest.protocol !in DesktopPluginProtocols.available) {
                println("[RiPlay-Plugins] protocollo non supportato: ${manifest.protocol} (${dir.name})")
                continue
            }
            if (!DesktopPluginProtocols.supports(manifest.protocol, manifest.protocolVersion)) {
                println(
                    "[RiPlay-Plugins] versione protocollo non supportata: ${manifest.protocol} " +
                        "v${manifest.protocolVersion} (${manifest.id})"
                )
                continue
            }

            val (command, error) = resolveCommand(manifest, dir)
            result += DesktopInstalledPlugin(
                manifest = manifest,
                directory = dir,
                command = command,
                error = error
            )
        }
        return result
    }

    private fun resolveCommand(
        manifest: DesktopPluginManifest,
        dir: File
    ): Pair<List<String>?, String?> {
        val canonicalDir = runCatching { dir.canonicalFile }.getOrElse { dir.absoluteFile }

        manifest.executable?.takeIf { it.isNotBlank() }?.let { rel ->
            val file = runCatching { File(dir, rel).canonicalFile }.getOrNull()
                ?: return null to ERROR_ENTRY_MISSING
            if (!isInside(file, canonicalDir)) return null to ERROR_OUTSIDE_PLUGIN_DIR
            if (!file.isFile) return null to ERROR_ENTRY_MISSING
            return (listOf(file.absolutePath) + manifest.args) to null
        }

        val scriptRel = manifest.script?.takeIf { it.isNotBlank() }
            ?: return null to ERROR_ENTRY_MISSING
        val script = runCatching { File(dir, scriptRel).canonicalFile }.getOrNull()
            ?: return null to ERROR_ENTRY_MISSING
        if (!isInside(script, canonicalDir)) return null to ERROR_OUTSIDE_PLUGIN_DIR
        if (!script.isFile) return null to ERROR_ENTRY_MISSING

        val python = findInterpreter(manifest.interpreter)
            ?: return null to ERROR_PYTHON_NOT_FOUND
        return (python + script.absolutePath + manifest.args) to null
    }

    private fun isInside(file: File, parent: File): Boolean {
        val parentPath = parent.path.trimEnd(File.separatorChar)
        return file.path == parentPath || file.path.startsWith(parentPath + File.separator)
    }

    private fun findInterpreter(requested: String?): List<String>? {
        val key = requested?.trim().orEmpty()
        resolvedInterpreters[key]?.let { return it }

        val isWindows = System.getProperty("os.name").lowercase().contains("win")
        val candidates = mutableListOf<List<String>>()
        if (key.isNotEmpty()) candidates += listOf(key)
        if (isWindows) {
            candidates += listOf(listOf("python"), listOf("py", "-3"), listOf("python3"))
        } else {
            candidates += listOf(listOf("python3"), listOf("python"))
        }

        var found: List<String>? = null
        for (candidate in candidates) {
            try {
                val process = ProcessBuilder(candidate + "--version")
                    .redirectErrorStream(true)
                    .start()
                val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
                val exited = process.waitFor(3, TimeUnit.SECONDS)
                if (!exited) process.destroyForcibly()
                if (exited && process.exitValue() == 0 && output.contains("Python 3")) {
                    found = candidate
                    break
                }
            } catch (_: Exception) {
                // candidato non disponibile: prova il successivo
            }
        }
        // ConcurrentHashMap non accetta valori null: cache solo gli esiti positivi.
        if (found != null) resolvedInterpreters[key] = found
        return found
    }
}
