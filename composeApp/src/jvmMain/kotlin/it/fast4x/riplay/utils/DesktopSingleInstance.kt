package it.fast4x.riplay.utils

import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.nio.charset.StandardCharsets
import java.nio.file.StandardOpenOption
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Istanza UNICA dell'app desktop.
 *
 * Il problema: rilanciando RiPlay mentre un'istanza e' ancora attiva (tipico
 * quando e' nascosta nel tray) partiva un secondo processo completo. Il
 * secondo processo aggiungeva una seconda icona al tray, inizializzava un
 * secondo KCEF sulla stessa cache CEF gia' in uso (errore di init/Chromium
 * FATAL) e poteva aprire una finestra Chromium indesiderata.
 *
 * Soluzione: prima di qualunque bootstrap (tray, KCEF, database, UI) il
 * processo tenta un lock esclusivo su ~/.riplay/desktop.lock.
 *  - Chi ottiene il lock e' l'istanza primaria: avvia un piccolo listener
 *    TCP su 127.0.0.1 (porta effimera, pubblicata in desktop.ipc) e prosegue.
 *  - Chi NON ottiene il lock e' un secondo avvio: invia "SHOW" al listener
 *    dell'istanza esistente (che ripristina la finestra anche se era nascosta
 *    nel tray) e termina SUBITO, senza creare tray/KCEF/UI.
 *
 * Il lock e' tenuto dal sistema operativo finche' il processo vive: se
 * l'istanza primaria muore (anche in modo anomalo) il lock viene rilasciato
 * automaticamente dal kernel, quindi non restano lock "zombie". Anche il
 * file desktop.ipc puo' rimanere su disco dopo un'uscita: il client accetta
 * solo la risposta "OK" del listener, quindi un file stantio non viene
 * scambiato per un'istanza viva.
 */
object DesktopSingleInstance {

    private const val SHOW_COMMAND = "SHOW"
    private const val OK_RESPONSE = "OK"
    private const val CONNECT_TIMEOUT_MS = 700
    private const val ACQUIRE_TIMEOUT_MS = 3_000L
    private const val RETRY_DELAY_MS = 150L

    private val appDir = File(System.getProperty("user.home"), ".riplay")
    private val lockFile = File(appDir, "desktop.lock")
    private val ipcFile = File(appDir, "desktop.ipc")

    /** Callback registrata da main.kt: mostra/riporta in primo piano la finestra. */
    @Volatile
    var showWindow: (() -> Unit)? = null
        set(value) {
            field = value
            // Un secondo avvio puo' arrivare prima che la composizione abbia
            // registrato la callback: in tal caso la richesta resta in attesa
            // e viene eseguita appena la UI e' pronta.
            if (value != null && pendingShow.compareAndSet(true, false)) {
                postShow(value)
            }
        }

    private val pendingShow = AtomicBoolean(false)

    /** Riferimenti vivi per tutta la durata del processo primario. */
    private var lockChannel: FileChannel? = null
    private var fileLock: FileLock? = null
    private var serverSocket: ServerSocket? = null

    /**
     * Da chiamare come PRIMISSIMA istruzione di main().
     *
     * @return true se questo processo e' l'istanza primaria (deve avviare
     *         l'app); false se un'istanza e' gia' attiva (e' stata avvisata
     *         di mostrare la finestra, questo processo deve uscire).
     */
    fun acquireOrSignalExisting(): Boolean {
        val deadline = System.currentTimeMillis() + ACQUIRE_TIMEOUT_MS
        var waitingLogged = false

        while (true) {
            if (tryBecomePrimary()) {
                return true
            }

            if (signalExisting()) {
                println("[RiPlay-SingleInstance] istanza gia' attiva: finestra ripristinata, esco")
                return false
            }

            if (System.currentTimeMillis() >= deadline) {
                // Non siamo riusciti ne' a prendere il lock ne' a contattare
                // l'istanza esistente: meglio uscire che avviare un duplicato
                // con tray/KCEF in conflitto.
                println("[RiPlay-SingleInstance] impossibile contattare l'istanza " +
                        "esistente: esco per evitare un secondo tray/KCEF")
                return false
            }

            if (!waitingLogged) {
                waitingLogged = true
                println("[RiPlay-SingleInstance] altra istanza in avvio/attiva, attendo...")
            }
            runCatching { Thread.sleep(RETRY_DELAY_MS) }
        }
    }

    /** Tenta di diventare l'istanza primaria. */
    private fun tryBecomePrimary(): Boolean {
        runCatching { appDir.mkdirs() }

        val channel = runCatching {
            FileChannel.open(
                lockFile.toPath(),
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE
            )
        }.getOrElse {
            println("[RiPlay-SingleInstance] impossibile aprire il lock file: ${it.message}")
            return false
        }

        val acquired = try {
            channel.tryLock()
        } catch (_: OverlappingFileLockException) {
            null
        } catch (t: Throwable) {
            println("[RiPlay-SingleInstance] errore acquisendo il lock: ${t.message}")
            null
        }

        if (acquired == null) {
            runCatching { channel.close() }
            return false
        }

        lockChannel = channel
        fileLock = acquired

        // Da qui in poi siamo l'unica istanza: pubblichiamo l'endpoint IPC.
        // Se il listener non parte per un errore imprevisto l'app parte
        // comunque (non blocchiamo l'utente), semplicemente i successivi
        // avvii non potranno ripristinare la finestra.
        runCatching {
            val loopback = InetAddress.getLoopbackAddress()
            val server = ServerSocket(0, 8, loopback)
            serverSocket = server
            val port = server.localPort
            ipcFile.writeText(port.toString(), StandardCharsets.US_ASCII)
            startListener(server)
        }.onFailure {
            println("[RiPlay-SingleInstance] listener IPC non avviato: ${it.message}")
            runCatching { ipcFile.delete() }
        }

        return true
    }

    private fun startListener(server: ServerSocket) {
        Thread({
            while (!server.isClosed) {
                val client = try {
                    server.accept()
                } catch (t: Throwable) {
                    if (!server.isClosed) {
                        println("[RiPlay-SingleInstance] accept fallito: ${t.message}")
                    }
                    continue
                }
                runCatching { handleClient(client) }
                    .onFailure { println("[RiPlay-SingleInstance] client IPC fallito: ${it.message}") }
            }
        }, "riplay-single-instance").apply {
            isDaemon = true
            start()
        }
    }

    private fun handleClient(client: Socket) {
        client.use { socket ->
            socket.soTimeout = 1_000
            val command = socket.getInputStream()
                .bufferedReader(StandardCharsets.UTF_8)
                .readLine()
                ?.trim()
            if (command.equals(SHOW_COMMAND, ignoreCase = true)) {
                requestShow()
                socket.getOutputStream().write("$OK_RESPONSE\n".toByteArray(StandardCharsets.US_ASCII))
                socket.getOutputStream().flush()
            }
        }
    }

    /** Contatta l'istanza primaria; true se ha confermato di aver mostrato la UI. */
    private fun signalExisting(): Boolean {
        val port = readEndpointPort() ?: return false
        return runCatching {
            Socket().use { socket ->
                socket.connect(
                    InetSocketAddress(InetAddress.getLoopbackAddress(), port),
                    CONNECT_TIMEOUT_MS
                )
                socket.soTimeout = CONNECT_TIMEOUT_MS
                val out = socket.getOutputStream()
                out.write("$SHOW_COMMAND\n".toByteArray(StandardCharsets.US_ASCII))
                out.flush()
                val response = socket.getInputStream()
                    .bufferedReader(StandardCharsets.UTF_8)
                    .readLine()
                    ?.trim()
                response.equals(OK_RESPONSE, ignoreCase = true)
            }
        }.getOrDefault(false)
    }

    private fun readEndpointPort(): Int? {
        val text = runCatching { ipcFile.readText(StandardCharsets.US_ASCII).trim() }.getOrNull()
            ?: return null
        val port = text.toIntOrNull() ?: return null
        return port.takeIf { it in 1..65535 }
    }

    private fun requestShow() {
        val callback = showWindow
        if (callback != null) {
            postShow(callback)
        } else {
            pendingShow.set(true)
        }
    }

    private fun postShow(callback: () -> Unit) {
        runCatching {
            java.awt.EventQueue.invokeLater {
                runCatching { callback.invoke() }
                    .onFailure { println("[RiPlay-SingleInstance] showWindow fallita: $it") }
            }
        }.onFailure {
            // Se AWT non e' ancora inizializzato (raro) invochiamo direttamente.
            runCatching { callback.invoke() }
        }
    }
}
