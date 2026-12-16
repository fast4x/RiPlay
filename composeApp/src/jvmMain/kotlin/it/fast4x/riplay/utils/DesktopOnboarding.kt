package it.fast4x.riplay.utils

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import java.io.File

/**
 * ONBOARDING del primo avvio desktop (equivalente desktop di welcome/
 * onboarding di Android): una finestra modale con benvenuto + scelte rapide
 * (accedi a YouTube Music, importa la musica locale, scegli il tema).
 *
 * Lo stato "gia' visto" e' persistito in ~/.riplay/app.properties
 * (chiave onboarding.done) e puo' essere riaperto da Impostazioni -> Info
 * (DesktopOnboarding.replay()).
 */
object DesktopOnboarding {

    private const val PREF_KEY = "onboarding.done"

    val visibleState: MutableState<Boolean> = mutableStateOf(false)

    private val prefsFile: File
        get() = File(System.getProperty("user.home"), ".riplay").resolve("app.properties")

    private var initializeCalled = false

    /** Chiamare UNA volta all'avvio (bootstrap main.kt) PRIMA della prima UI. */
    fun initialize() {
        if (initializeCalled) return
        initializeCalled = true
        val done = try {
            val p = java.util.Properties()
            if (prefsFile.isFile) prefsFile.inputStream().use { p.load(it) }
            p.getProperty(PREF_KEY)?.trim()?.equals("true", ignoreCase = true) == true
        } catch (t: Throwable) {
            true // in dubbio non mostrare il wizard (non bloccare l'uso dell'app)
        }
        visibleState.value = !done
        println("[RiPlay-Onboarding] primo avvio=${visibleState.value} (done=$done)")
    }

    /** Chiude il wizard e segna "gia' visto". */
    fun complete() {
        visibleState.value = false
        try {
            val p = java.util.Properties()
            if (prefsFile.isFile) prefsFile.inputStream().use { p.load(it) }
            p.setProperty(PREF_KEY, "true")
            prefsFile.parentFile?.mkdirs()
            prefsFile.outputStream().use { p.store(it, "RiPlay desktop preferences") }
        } catch (t: Throwable) {
            // silenzioso
        }
    }

    /** Riapre il wizard (voce "Rivedi il benvenuto" in Impostazioni -> Info). */
    fun replay() {
        visibleState.value = true
    }
}
