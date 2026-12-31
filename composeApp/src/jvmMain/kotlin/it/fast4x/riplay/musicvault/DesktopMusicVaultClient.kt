package it.fast4x.riplay.musicvault

import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.plugins.DesktopInstalledPlugin
import it.fast4x.riplay.plugins.DesktopPluginDiscovery
import it.fast4x.riplay.plugins.DesktopPluginProtocols
import it.fast4x.riplay.plugins.DesktopPluginSettings
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.BufferedWriter
import java.io.File
import java.io.OutputStreamWriter
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

/**
 * Client del plugin MusicVault desktop.
 *
 * Equivalente di [it.fast4x.riplay.musicvault.VaultPluginClient] Android:
 *  - discovery: cartella `~/.riplay/plugins` (DesktopPluginDiscovery);
 *  - dispatch: avvia il sidecar come processo e scrive la richiesta NDJSON
 *    su stdin;
 *  - callback: legge gli eventi NDJSON da stdout e li inoltra a
 *    [DesktopMusicVaultService.onEvent];
 *  - cancel: invia `cancel` e termina il processo, pulendo lo staging.
 */
object DesktopMusicVaultClient {

    data class DispatchResult(
        val sent: Boolean,
        val plugin: DesktopInstalledPlugin? = null,
        val reason: String? = null
    )

    private data class RunningJob(
        val process: Process,
        val writer: BufferedWriter,
        val requestId: String,
        val songId: String,
        val stagingDir: File
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val running = ConcurrentHashMap<String, RunningJob>()

    private fun logFile(): File =
        File(DesktopPluginSettings.stagingRoot(), "plugin.log")

    private fun log(message: String) {
        println("[RiPlay-MusicVault] $message")
        runCatching {
            logFile().appendText("${java.time.Instant.now()} $message\n")
        }
    }

    /** Plugin MusicVault disponibile, abilitato e con entry eseguibile. */
    fun resolvePlugin(forceDiscovery: Boolean = false): DesktopInstalledPlugin? {
        if (!DesktopPluginSettings.isEnabled(DesktopPluginProtocols.MUSIC_VAULT)) return null
        return DesktopPluginDiscovery.findMusicVault(forceDiscovery)
    }

    fun isPluginAvailable(forceDiscovery: Boolean = false): Boolean = resolvePlugin(forceDiscovery) != null

    fun dispatchDownload(song: Song, requestId: String): DispatchResult {
        val plugin = resolvePlugin()
            ?: return DispatchResult(
                sent = false,
                reason = "Nessun plugin MusicVault desktop installato o abilitato"
            )
        val command = plugin.command
            ?: return DispatchResult(sent = false, reason = "Plugin MusicVault non eseguibile")

        val stagingDir = File(DesktopPluginSettings.stagingRoot(), requestId)
        if (!stagingDir.exists()) stagingDir.mkdirs()
        val targetDir = DesktopPluginSettings.vaultDir()

        val request = buildJsonObject {
            put(DesktopMusicVaultContract.KEY_OP, DesktopMusicVaultContract.OP_ENQUEUE)
            put(DesktopMusicVaultContract.KEY_PROTOCOL_VERSION, DesktopMusicVaultContract.PROTOCOL_VERSION)
            put(DesktopMusicVaultContract.KEY_REQUEST_ID, requestId)
            put(DesktopMusicVaultContract.KEY_SONG_ID, song.id)
            put(DesktopMusicVaultContract.KEY_URL, "https://youtube.com/watch?v=${song.id}")
            put(DesktopMusicVaultContract.KEY_TITLE, song.title)
            put(DesktopMusicVaultContract.KEY_ARTIST, song.artistsText.orEmpty())
            put(DesktopMusicVaultContract.KEY_OUTPUT_DIR, stagingDir.absolutePath)
            put(DesktopMusicVaultContract.KEY_TARGET_DIR, targetDir.absolutePath)
            put(DesktopMusicVaultContract.KEY_DELIVERY, DesktopMusicVaultContract.DELIVERY_HANDOFF)
            put(DesktopMusicVaultContract.KEY_CALLBACK_PACKAGE, DesktopMusicVaultContract.CALLBACK_PACKAGE)
        }.toString()

        val process: Process = try {
            val builder = ProcessBuilder(command)
                .directory(plugin.directory)
                .redirectErrorStream(false)
            builder.environment()["PYTHONUNBUFFERED"] = "1"
            builder.environment()["PYTHONIOENCODING"] = "utf-8"
            builder.start()
        } catch (t: Throwable) {
            stagingDir.deleteRecursively()
            return DispatchResult(false, plugin, "Avvio plugin fallito: ${t.message ?: t.javaClass.simpleName}")
        }

        val writer = BufferedWriter(OutputStreamWriter(process.outputStream, Charsets.UTF_8))
        val job = RunningJob(process, writer, requestId, song.id, stagingDir)
        running[requestId] = job

        // stderr del sidecar -> log (non deve mai bloccare il processo)
        thread(isDaemon = true, name = "musicvault-stderr-$requestId") {
            runCatching {
                process.errorStream.bufferedReader(Charsets.UTF_8).use { reader ->
                    reader.forEachLine { line -> if (line.isNotBlank()) log("[plugin] $line") }
                }
            }
        }

        // stdout: eventi NDJSON
        thread(isDaemon = true, name = "musicvault-stdout-$requestId") {
            var terminalSeen = false
            try {
                process.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isBlank()) continue
                        val event = parseEvent(line) ?: continue
                        if (event.type == DesktopMusicVaultContract.EVENT_COMPLETED ||
                            event.type == DesktopMusicVaultContract.EVENT_FAILED
                        ) {
                            terminalSeen = true
                        }
                        DesktopMusicVaultService.onEvent(event)
                        if (terminalSeen) {
                            // Un processo sidecar per richiesta: dopo l'evento
                            // terminale chiudiamo stdin cosi' il plugin esce
                            // in modo pulito e libera il processo.
                            runCatching { synchronized(writer) { writer.close() } }
                        }
                    }
                }
            } catch (t: Throwable) {
                log("lettura stdout fallita ($requestId): ${t.message}")
            } finally {
                val exited = runCatching {
                    process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS)
                }.getOrDefault(false)
                if (!exited) {
                    runCatching { process.destroy() }
                    if (!runCatching { process.waitFor(2, java.util.concurrent.TimeUnit.SECONDS) }.getOrDefault(false)) {
                        runCatching { process.destroyForcibly() }
                    }
                }
                val exit = runCatching { process.exitValue() }.getOrDefault(-1)
                running.remove(requestId)
                if (!terminalSeen) {
                    DesktopMusicVaultService.onProcessExit(song.id, requestId, exit)
                }
            }
        }

        return try {
            synchronized(writer) {
                writer.write(request)
                writer.newLine()
                writer.flush()
            }
            log("dispatch ${song.id} -> ${plugin.directory.name} ($requestId, staging=${stagingDir.absolutePath})")
            DispatchResult(true, plugin)
        } catch (t: Throwable) {
            runCatching { synchronized(writer) { writer.close() } }
            runCatching { process.destroyForcibly() }
            running.remove(requestId)
            stagingDir.deleteRecursively()
            DispatchResult(
                false,
                plugin,
                "Invio richiesta al plugin fallito: ${t.message ?: t.javaClass.simpleName}"
            )
        }
    }

    /**
     * Annulla il lavoro per un brano: invia `cancel` al sidecar e termina il
     * processo dopo un breve grace period, rimuovendo lo staging dedicato.
     */
    fun dispatchCancel(songId: String) {
        val targets = running.values.filter { it.songId == songId }
        if (targets.isEmpty()) {
            log("cancel $songId: nessun processo attivo")
            return
        }
        for (job in targets) {
            runCatching {
                synchronized(job.writer) {
                    job.writer.write(
                        buildJsonObject {
                            put(DesktopMusicVaultContract.KEY_OP, DesktopMusicVaultContract.OP_CANCEL)
                            put(DesktopMusicVaultContract.KEY_SONG_ID, songId)
                            put(DesktopMusicVaultContract.KEY_REQUEST_ID, job.requestId)
                            put(DesktopMusicVaultContract.KEY_PROTOCOL_VERSION, DesktopMusicVaultContract.PROTOCOL_VERSION)
                        }.toString()
                    )
                    job.writer.newLine()
                    job.writer.flush()
                }
            }.onFailure { log("cancel $songId: invio fallito (${it.message})") }

            thread(isDaemon = true, name = "musicvault-cancel-${job.requestId}") {
                runCatching { Thread.sleep(400L) }
                runCatching { job.process.destroy() }
                runCatching { if (!job.process.waitFor(1500, java.util.concurrent.TimeUnit.MILLISECONDS)) job.process.destroyForcibly() }
                running.remove(job.requestId)
                job.stagingDir.deleteRecursively()
            }
        }
        log("cancel $songId: ${targets.size} processo/i")
    }

    /** Termina tutti i processi sidecar (chiamato all'uscita dell'app). */
    fun shutdown() {
        for (job in running.values) {
            runCatching { job.process.destroy() }
            runCatching { job.stagingDir.deleteRecursively() }
        }
        running.clear()
    }

    private fun parseEvent(line: String): DesktopMusicVaultSidecarEvent? = runCatching {
        val obj = json.parseToJsonElement(line).jsonObject
        DesktopMusicVaultSidecarEvent(
            type = obj.string(DesktopMusicVaultContract.KEY_EVENT).lowercase(),
            protocolVersion = obj.int(DesktopMusicVaultContract.KEY_PROTOCOL_VERSION) ?: 0,
            requestId = obj.string(DesktopMusicVaultContract.KEY_REQUEST_ID),
            songId = obj.string(DesktopMusicVaultContract.KEY_SONG_ID),
            progress = obj.int(DesktopMusicVaultContract.KEY_PROGRESS),
            resultTitle = obj.string(DesktopMusicVaultContract.KEY_RESULT_TITLE),
            resultArtist = obj.string(DesktopMusicVaultContract.KEY_RESULT_ARTIST),
            durationSeconds = obj.int(DesktopMusicVaultContract.KEY_DURATION_SECONDS) ?: 0,
            filePath = obj.string(DesktopMusicVaultContract.KEY_FILE_PATH),
            fileName = obj.string(DesktopMusicVaultContract.KEY_FILE_NAME),
            thumbnailPath = obj.string(DesktopMusicVaultContract.KEY_THUMBNAIL_PATH),
            thumbnailFileName = obj.string(DesktopMusicVaultContract.KEY_THUMBNAIL_FILE_NAME),
            errorMessage = obj.string(DesktopMusicVaultContract.KEY_ERROR_MESSAGE)
        )
    }.onFailure {
        log("evento non valido: '$line' (${it.message})")
    }.getOrNull()

    private fun JsonObject.string(key: String): String =
        runCatching { get(key)?.jsonPrimitive?.contentOrNull }.getOrNull().orEmpty()

    private fun JsonObject.int(key: String): Int? =
        runCatching { get(key)?.jsonPrimitive?.intOrNull }.getOrNull()
}

/** Evento NDJSON ricevuto dal sidecar MusicVault. */
data class DesktopMusicVaultSidecarEvent(
    val type: String,
    val protocolVersion: Int,
    val requestId: String,
    val songId: String,
    val progress: Int?,
    val resultTitle: String,
    val resultArtist: String,
    val durationSeconds: Int,
    val filePath: String,
    val fileName: String,
    val thumbnailPath: String,
    val thumbnailFileName: String,
    val errorMessage: String
)
