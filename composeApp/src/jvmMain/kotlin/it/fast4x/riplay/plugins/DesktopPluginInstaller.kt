package it.fast4x.riplay.plugins

import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * Installazione/disinstallazione dei plugin desktop in `~/.riplay/plugins/<id>/`.
 *
 * Non esiste l'installer di sistema Android: il plugin e' una cartella con
 * `plugin.json` + sidecar. Fonti supportate:
 *  - cartella locale (es. `MusicVault/desktop/`);
 *  - ZIP locale (protezione zip-slip);
 *  - artefatto del catalogo remoto: solo HTTPS, host in allowlist, SHA-256
 *    obbligatorio e dimensione massima.
 */
object DesktopPluginInstaller {

    private const val MAX_ARCHIVE_BYTES = 256L * 1024L * 1024L
    private const val MAX_EXTRACTED_BYTES = 512L * 1024L * 1024L

    private val ALLOWED_HOSTS = setOf(
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "fast4x.github.io",
        "raw.githubusercontent.com"
    )

    /** Risolve il placeholder {version} degli URL di catalogo. */
    fun resolveArtifactUrl(manifest: DesktopPluginManifest, artifact: DesktopPluginArtifact): String {
        val url = artifact.url.trim()
        if (!url.contains("{version}")) return url
        val version = manifest.version?.trim().orEmpty()
        require(version.isNotEmpty()) { "Versione plugin mancante per l'URL dell'artefatto" }
        return url.replace("{version}", version)
    }

    fun installFromDirectory(sourceDir: File): Result<String> = runCatching {
        require(sourceDir.isDirectory) { "Cartella plugin non trovata: ${sourceDir.absolutePath}" }
        val pluginDir = findPluginDir(sourceDir)
            ?: error("plugin.json non trovato nella cartella selezionata")
        val manifest = readManifest(pluginDir)
        val target = installFolder(pluginDir, manifest)
        DesktopPluginDiscovery.invalidate()
        target
    }

    fun installFromZip(zipFile: File): Result<String> = runCatching {
        require(zipFile.isFile) { "File ZIP non trovato: ${zipFile.absolutePath}" }
        val tempDir = File(System.getProperty("java.io.tmpdir"), "riplay-plugin-${UUID.randomUUID()}")
        try {
            extractZip(zipFile, tempDir)
            val pluginDir = findPluginDir(tempDir)
                ?: error("plugin.json non trovato nello ZIP")
            val manifest = readManifest(pluginDir)
            installFolder(pluginDir, manifest)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    fun installFromArtifact(manifest: DesktopPluginManifest, artifact: DesktopPluginArtifact): Result<String> = runCatching {
        val url = resolveArtifactUrl(manifest, artifact)
        require(url.startsWith("https://", ignoreCase = true)) {
            "URL artefatto non HTTPS"
        }
        val host = runCatching { URL(url).host.lowercase() }.getOrNull()
            ?: error("URL artefatto non valido")
        require(host in ALLOWED_HOSTS) { "Host non consentito: $host" }
        val expectedSha = artifact.sha256?.trim().orEmpty()
        // Etichetta del manifest o dell'artefatto, obbligatoria per l'installazione remota.
        require(expectedSha.isNotEmpty()) { "SHA-256 mancante per l'artefatto desktop" }
        artifact.sizeBytes?.let { size ->
            require(size in 1..MAX_ARCHIVE_BYTES) { "Dimensione artefatto fuori limite: $size" }
        }

        val tempZip = File.createTempFile("riplay-plugin-", ".zip")
        try {
            val downloadedBytes = download(url, tempZip)
            artifact.sizeBytes?.let { expectedSize ->
                require(downloadedBytes == expectedSize) {
                    "Dimensione artefatto non corrispondente (attesa $expectedSize, ottenuta $downloadedBytes)"
                }
            }
            val actualSha = sha256(tempZip)
            val normalizedExpected = expectedSha.removePrefix("sha256:").lowercase()
            require(actualSha.equals(normalizedExpected, ignoreCase = true)) {
                "SHA-256 non corrispondente (atteso $normalizedExpected, ottenuto $actualSha)"
            }
            val installedId = installFromZip(tempZip).getOrThrow()
            if (installedId != manifest.id) {
                uninstall(installedId)
                error("Id plugin non corrispondente: atteso ${manifest.id}, trovato $installedId")
            }
            manifest.version?.takeIf { it.isNotBlank() }?.let { expectedVersion ->
                val installedVersion = DesktopPluginDiscovery.scan(force = true)
                    .firstOrNull { it.id == installedId }?.manifest?.version
                if (installedVersion != null && installedVersion != expectedVersion) {
                    uninstall(installedId)
                    error("Versione plugin non corrispondente: attesa $expectedVersion, trovata $installedVersion")
                }
            }
            installedId
        } finally {
            tempZip.delete()
        }
    }

    fun uninstall(id: String): Result<Unit> = runCatching {
        require(DesktopPluginManifestCodec.isValidId(id)) { "Id plugin non valido" }
        val root = DesktopPluginDiscovery.pluginsRoot().canonicalFile
        val target = File(root, id).canonicalFile
        require(target.parentFile == root) { "Percorso plugin non valido" }
        if (target.exists() && !target.deleteRecursively()) {
            error("Impossibile rimuovere ${target.absolutePath}")
        }
        DesktopPluginDiscovery.invalidate()
    }

    private fun findPluginDir(dir: File): File? {
        if (File(dir, "plugin.json").isFile || File(dir, "plugin.desktop.json").isFile) return dir
        val children = dir.listFiles { f -> f.isDirectory && !f.name.startsWith(".") }.orEmpty()
        return children.firstOrNull {
            File(it, "plugin.json").isFile || File(it, "plugin.desktop.json").isFile
        }
    }

    private fun readManifest(dir: File): DesktopPluginManifest {
        val file = sequenceOf("plugin.json", "plugin.desktop.json")
            .map { File(dir, it) }
            .firstOrNull { it.isFile }
            ?: error("plugin.json non trovato")
        val manifest = DesktopPluginManifestCodec.parse(file.readText(Charsets.UTF_8))
        require(DesktopPluginManifestCodec.isValidId(manifest.id)) { "Id plugin non valido: ${manifest.id}" }
        require(manifest.protocol in DesktopPluginProtocols.available) {
            "Protocollo non supportato su desktop: ${manifest.protocol}"
        }
        require(DesktopPluginProtocols.supports(manifest.protocol, manifest.protocolVersion)) {
            "Versione protocollo non supportata: ${manifest.protocol} v${manifest.protocolVersion}"
        }
        val (_, error) = resolveLocalEntry(manifest, dir)
        require(error == null) { "Plugin non eseguibile: $error" }
        return manifest
    }

    private fun resolveLocalEntry(manifest: DesktopPluginManifest, dir: File): Pair<List<String>?, String?> {
        manifest.executable?.takeIf { it.isNotBlank() }?.let { rel ->
            val file = File(dir, rel)
            return if (file.isFile) listOf(file.absolutePath) to null
            else null to DesktopPluginDiscovery.ERROR_ENTRY_MISSING
        }
        val script = manifest.script?.takeIf { it.isNotBlank() }
            ?: return null to DesktopPluginDiscovery.ERROR_ENTRY_MISSING
        val scriptFile = File(dir, script).canonicalFile
        val canonicalDir = dir.canonicalFile
        if (scriptFile.parentFile != canonicalDir && !scriptFile.path.startsWith(canonicalDir.path + File.separator)) {
            return null to DesktopPluginDiscovery.ERROR_OUTSIDE_PLUGIN_DIR
        }
        return if (scriptFile.isFile) listOf(script) to null
        else null to DesktopPluginDiscovery.ERROR_ENTRY_MISSING
    }

    private fun installFolder(sourceDir: File, manifest: DesktopPluginManifest): String {
        val root = DesktopPluginDiscovery.pluginsRoot().canonicalFile
        if (!root.exists()) root.mkdirs()
        val target = File(root, manifest.id).canonicalFile
        require(target.parentFile == root) { "Percorso plugin non valido" }

        val staging = File(root, ".${manifest.id}.installing-${UUID.randomUUID()}")
        try {
            staging.mkdirs()
            copyPluginTree(sourceDir, staging)
            // Copia il motore indicato dal manifest (es. MusicVault.py dal repo)
            // accanto al sidecar, se non e' gia' incluso nella cartella/ZIP.
            manifest.engine?.takeIf { it.isNotBlank() }?.let { rel ->
                val engineSource = runCatching { File(sourceDir, rel).canonicalFile }.getOrNull()
                val engineName = File(rel).name
                if (engineSource != null && engineSource.isFile && !File(staging, engineName).isFile) {
                    engineSource.copyTo(File(staging, engineName), overwrite = true)
                }
            }
            // Verifica finale prima di sostituire l'installazione esistente.
            val (_, error) = resolveLocalEntry(manifest, staging)
            require(error == null) { "Plugin installato non valido: $error" }
            if (target.exists() && !target.deleteRecursively()) {
                error("Impossibile aggiornare il plugin esistente: ${target.absolutePath}")
            }
            if (!staging.renameTo(target)) {
                // Fallback cross-filesystem: copia e rimuovi lo staging.
                copyPluginTree(staging, target)
                staging.deleteRecursively()
            }
            DesktopPluginDiscovery.invalidate()
            println("[RiPlay-Plugins] installato '${manifest.id}' v${manifest.version ?: "?"} in ${target.absolutePath}")
            return manifest.id
        } catch (t: Throwable) {
            staging.deleteRecursively()
            throw t
        }
    }

    private val IGNORED_TREE_NAMES = setOf(
        "__pycache__", ".git", ".handoff", ".gradle", "build", "node_modules", ".venv", "venv", "dist"
    )

    private fun copyPluginTree(source: File, target: File) {
        val canonicalSource = source.canonicalFile
        val canonicalTarget = target.canonicalFile
        for (file in canonicalSource.walkTopDown()) {
            val rel = file.relativeTo(canonicalSource).path
            if (rel.isEmpty()) continue
            val segments = rel.split(File.separatorChar)
            if (segments.any { it in IGNORED_TREE_NAMES } || file.name.endsWith(".pyc")) {
                continue
            }
            val dest = File(canonicalTarget, rel)
            if (!dest.canonicalPath.startsWith(canonicalTarget.path + File.separator)) {
                error("Percorso non sicuro nel plugin: $rel")
            }
            if (file.isDirectory) {
                if (!dest.exists()) dest.mkdirs()
            } else if (file.isFile) {
                dest.parentFile?.mkdirs()
                file.copyTo(dest, overwrite = true)
            }
        }
    }

    private fun extractZip(zipFile: File, destDir: File) {
        val canonicalDest = destDir.canonicalFile
        if (!canonicalDest.exists()) canonicalDest.mkdirs()
        var totalBytes = 0L
        ZipFile(zipFile).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val dest = File(canonicalDest, entry.name).canonicalFile
                require(dest.path.startsWith(canonicalDest.path + File.separator)) {
                    "Zip-slip rilevato: ${entry.name}"
                }
                if (entry.isDirectory) {
                    dest.mkdirs()
                    continue
                }
                dest.parentFile?.mkdirs()
                val written = zip.getInputStream(entry).use { input ->
                    FileOutputStream(dest).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            total += read
                            totalBytes += read
                            require(totalBytes <= MAX_EXTRACTED_BYTES) { "ZIP troppo grande" }
                            output.write(buffer, 0, read)
                        }
                        total
                    }
                }
                if (written < 0) error("Estrazione fallita: ${entry.name}")
            }
        }
    }

    private fun download(url: String, dest: File): Long {
        var currentUrl = url
        var connection: HttpURLConnection? = null
        try {
            for (attempt in 0..5) {
                val parsed = URL(currentUrl)
                require(parsed.protocol.equals("https", ignoreCase = true)) { "URL non HTTPS" }
                require(parsed.host.lowercase() in ALLOWED_HOSTS) { "Host non consentito: ${parsed.host}" }
                val conn = (parsed.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 60_000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "RiPlay-Desktop")
                }
                connection = conn
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                        ?: error("Redirect senza Location: HTTP $code")
                    currentUrl = URL(parsed, location).toString()
                    continue
                }
                if (code !in 200..299) error("Download plugin fallito: HTTP $code")
                var total = 0L
                conn.inputStream.use { input ->
                    FileOutputStream(dest).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            total += read
                            require(total <= MAX_ARCHIVE_BYTES) { "Artefatto plugin troppo grande" }
                            output.write(buffer, 0, read)
                        }
                    }
                }
                require(total > 0L) { "Artefatto plugin vuoto" }
                return total
            }
            error("Troppi redirect durante il download del plugin")
        } finally {
            connection?.disconnect()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
