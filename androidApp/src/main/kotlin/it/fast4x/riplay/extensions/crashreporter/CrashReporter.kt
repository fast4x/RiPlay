package it.fast4x.riplay.extensions.crashreporter

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import it.fast4x.environment.Environment
import it.fast4x.riplay.BuildConfig
import it.fast4x.riplay.utils.appContext
import it.fast4x.riplay.utils.isTVDevice
import it.fast4x.riplay.utils.isTabletDevice
import java.io.File
import java.io.FileWriter
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.time.LocalDateTime
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

class CrashReporter (private val LOG_PATH: String) : Thread.UncaughtExceptionHandler {

    /**
     * Memoria persistente dei crash, letta dalla MainActivity al prossimo
     * avvio ([it.fast4x.riplay.MainActivity.showLastCrashIfNeeded]):
     * se il processo precedente è morto con un crash poco prima, il report
     * con lo stack trace viene mostrato UNA volta. Questo elimina il
     * classico "lampeggio" a ciclo infinito su Android TV: se l'apertura
     * automatica di CrashReporterActivity viene bloccata dal sistema
     * (background activity start), l'utente/developer vede comunque il
     * report al lancio successivo.
     */
    companion object {
        const val PREF_STARTUP_GUARD = "riplay_startup_guard"
        const val KEY_CRASH_COUNT = "consecutive_crashes"
        const val KEY_LAST_STACK = "last_stack"
        const val KEY_LAST_CRASH_TS = "last_crash_ts"
    }

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        // Questo handler NON DEVE MAI lanciare a sua volta: se lo facesse il
        // processo morirebbe senza lasciare traccia e — tipico scenario
        // Android TV — l'app "lampeggia" dal launcher senza spiegazioni.
        try {
            // Save crash log to a file
            saveCrashLog(thread, throwable)

            // Build crash log to sent to crash activity
            val stringWriter = StringWriter()
            val printWriter = PrintWriter(stringWriter)
            headerLines(thread).forEach { printWriter.append(it).append('\n') }
            throwable.printStackTrace(printWriter)
            val stackTrace = stringWriter.toString()

            // Ricorda il crash per il prossimo avvio (vedi companion object)
            rememberCrashForNextLaunch(stackTrace)

            CrashReporterActivity.start(appContext(), stackTrace)
        } catch (_: Throwable) {
            // mai rilanciare dall'handler: il kill qui sotto deve avvenire comunque
        }

        // Terminate the app or perform any other necessary action
        android.os.Process.killProcess(android.os.Process.myPid());
        exitProcess(1)
    }

    /**
     * Intestazione unica del report, usata sia per il testo mostrato/condiviso
     * (CrashReporterActivity + startup guard) sia per i file di log: prima era
     * duplicata in tre punti ed era facile che andassero fuori sincrono.
     *
     * Ogni riga e' gia' protetta internamente: questo codice gira dentro
     * l'UncaughtExceptionHandler e non deve MAI lanciare.
     */
    private fun headerLines(thread: Thread): List<String> = listOf(
        "------------------------------------------------- ",
        "--- RiPlay ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) ",
        "--- Crash Event ${LocalDateTime.now()} ",
        "--- Thread: ${thread.name} ",
        deviceLine(),
        networkLine(),
        "------------------------------------------------- "
    )

    /**
     * Dispositivo + versione Android in forma compatta.
     *
     * Volutamente senza Build.FINGERPRINT / Build.ID / identificatori: il report
     * viene mostrato a schermo in CrashReporterActivity e gli utenti lo copiano
     * nelle issue pubbliche. manufacturer + model + device + release + API level
     * bastano per capire se un crash e' specifico di un OEM, di un TV box o di un
     * livello API.
     */
    private fun deviceLine(): String = runCatching {
        val flags = buildList {
            if (runCatching { isTVDevice() }.getOrDefault(false)) add("TV")
            if (runCatching { isTabletDevice() }.getOrDefault(false)) add("tablet")
        }
        val abi = runCatching { Build.SUPPORTED_ABIS?.joinToString("/").orEmpty() }.getOrDefault("")
        buildString {
            append("--- Device: ")
            append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
            append(" (").append(Build.DEVICE).append(") · Android ")
            append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(')')
            if (flags.isNotEmpty()) append(" · ").append(flags.joinToString(", "))
            if (abi.isNotEmpty()) append(" · ABI: ").append(abi)
        }
    }.getOrElse { "--- Device: unknown (${it.javaClass.simpleName})" }

    /**
     * Contesto di rete al momento del crash: stato della connessione, trasporto,
     * VPN e provider DNS effettivamente in uso (DoH configurato o resolver di
     * sistema). Serve a distinguere un bug di logica da un errore di rete/DNS
     * (es. UnknownHostException mentre il device era offline o con DNS rotto).
     */
    private fun networkLine(): String = runCatching {
        val cm = appContext().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val network = cm?.activeNetwork
        val caps = if (network != null) cm.getNetworkCapabilities(network) else null

        val state = when {
            cm == null -> "unknown"
            network == null -> "offline"
            caps == null -> "connected"
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) -> "online"
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> "connected (not validated)"
            else -> "connected (no internet capability)"
        }

        val transport = when {
            caps == null -> null
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "vpn"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
            else -> "other"
        }
        val hasVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true && transport != "vpn"

        val dns = runCatching { Environment.dnsToUse ?: "system" }.getOrDefault("unknown")
        buildString {
            append("--- Network: ").append(state)
            if (transport != null) append(" · transport: ").append(transport)
            if (hasVpn) append(" · VPN")
            append(" · DNS: ").append(dns)
        }
    }.getOrElse { "--- Network: unknown (${it.javaClass.simpleName})" }

    private fun rememberCrashForNextLaunch(stackTrace: String) {
        try {
            val prefs = appContext()
                .getSharedPreferences(PREF_STARTUP_GUARD, Context.MODE_PRIVATE)
            // commit() e NON apply(): il processo sta per essere ucciso e con
            // apply() la scrittura asincrona potrebbe andare perduta.
            prefs.edit()
                .putInt(KEY_CRASH_COUNT, prefs.getInt(KEY_CRASH_COUNT, 0) + 1)
                .putString(KEY_LAST_STACK, stackTrace.take(20_000))
                .putLong(KEY_LAST_CRASH_TS, System.currentTimeMillis())
                .commit()
        } catch (_: Throwable) {
        }
    }

    private fun saveCrashLog(thread: Thread, throwable: Throwable) {
        try {

            val logFile = File(
                LOG_PATH,
                "RiPlay_crash_log.txt"
            )
            if (!logFile.exists()) {
                logFile.createNewFile()
            }

            FileWriter(logFile, true).use { writer ->
                headerLines(thread).forEach { writer.append(it).append('\n') }
                printFullStackTrace(throwable,PrintWriter(writer))
            }

            // Copia anche nello storage esterno dell'app:
            // /storage/emulated/0/Android/data/<pkg>/files/logs/
            // molto più facile da recuperare via adb (o da un file manager)
            // su un Android TV, senza bisogno di permessi di root.
            try {
                val extDir = appContext().getExternalFilesDir(null)
                    ?.resolve("logs")
                    ?.apply { mkdirs() }
                if (extDir != null) {
                    FileWriter(File(extDir, "RiPlay_crash_log.txt"), true).use { writer ->
                        headerLines(thread).forEach { writer.append(it).append('\n') }
                        printFullStackTrace(throwable, PrintWriter(writer))
                    }
                }
            } catch (_: Exception) {
            }

        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun printFullStackTrace(throwable: Throwable, printWriter: PrintWriter) {
        //printWriter.println()
        printWriter.print("FullStackTrace: \n")
        printWriter.print(throwable.toString()+"\n")
        throwable.stackTrace.forEach { element ->
            printWriter.print("\t $element \n")
        }
        val cause = throwable.cause
        if (cause != null) {
            printWriter.print("Caused by:\t")
            printFullStackTrace(cause, printWriter)
        }
        printWriter.print("\n")
    }

    fun getCurrentDate(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return sdf.format(Date())
    }
}
