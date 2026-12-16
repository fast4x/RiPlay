package it.fast4x.riplay.utils

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import java.io.File

/**
 * Modalita' di ripetizione della riproduzione desktop (stessa semantica
 * delle icone loop/repeat-one di Android).
 */
enum class DesktopRepeatMode(val key: String) {
    Off("off"),
    All("all"),
    One("one");

    companion object {
        fun fromKey(raw: String?): DesktopRepeatMode? =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) || it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

/**
 * IMPOSTAZIONI DEL PLAYER DESKTOP (stesso file ~/.riplay/queue.properties
 * dell'auto-radio e della coda salvata, chiavi separate).
 *
 *  - autoRadioEnabled: radio automatica quando la coda sta per finire (default ON);
 *  - maxQueueItems: massimo di brani accodati dalle raccolte (25/50/100/200);
 *  - shuffleEnabled: il prossimo brano viene scelto a caso tra quelli in coda;
 *  - repeatMode: Off / All (ricomincia il ciclo) / One (ripete il brano corrente).
 *
 * Stato Compose osservabile: la UI (pannello coda, overlay player, tab
 * Player delle impostazioni) si aggiorna da sola a ogni modifica.
 */
object DesktopPlayerSettings {

    const val MAX_QUEUE_DEFAULT = 50
    val MAX_QUEUE_OPTIONS = listOf(25, 50, 100, 200)

    val autoRadioEnabledState: MutableState<Boolean> = mutableStateOf(true)
    val maxQueueItemsState: MutableState<Int> = mutableStateOf(MAX_QUEUE_DEFAULT)
    val shuffleEnabledState: MutableState<Boolean> = mutableStateOf(false)
    val repeatModeState: MutableState<DesktopRepeatMode> = mutableStateOf(DesktopRepeatMode.Off)

    val autoRadioEnabled: Boolean get() = autoRadioEnabledState.value
    val maxQueueItems: Int get() = maxQueueItemsState.value
    val shuffleEnabled: Boolean get() = shuffleEnabledState.value
    val repeatMode: DesktopRepeatMode get() = repeatModeState.value

    private const val KEY_AUTORADIO = "autoradio.enabled"
    private const val KEY_SHUFFLE = "player.shuffle"
    private const val KEY_REPEAT = "player.repeat"
    private const val KEY_MAX_QUEUE = "player.maxqueue"

    private val prefsFile: File
        get() = File(System.getProperty("user.home"), ".riplay").resolve("queue.properties")

    private var initializeCalled = false

    /** Chiamare UNA volta all'avvio (bootstrap main.kt). */
    fun initialize() {
        if (initializeCalled) return
        initializeCalled = true
        autoRadioEnabledState.value = readPref(KEY_AUTORADIO)?.lowercase() != "false"
        shuffleEnabledState.value = readPref(KEY_SHUFFLE)?.equals("true", ignoreCase = true) == true
        repeatModeState.value = DesktopRepeatMode.fromKey(readPref(KEY_REPEAT)) ?: DesktopRepeatMode.Off
        maxQueueItemsState.value = readPref(KEY_MAX_QUEUE)?.toIntOrNull()
            ?.coerceIn(1, 500)
            ?: MAX_QUEUE_DEFAULT
        println(
            "[RiPlay-PlayerSettings] autoradio=${autoRadioEnabledState.value} shuffle=${shuffleEnabledState.value} " +
                    "repeat=${repeatModeState.value.key} maxQueue=${maxQueueItemsState.value}"
        )
    }

    fun setAutoRadio(enabled: Boolean) {
        autoRadioEnabledState.value = enabled
        writePref(KEY_AUTORADIO, enabled.toString())
    }

    fun setShuffleEnabled(enabled: Boolean) {
        shuffleEnabledState.value = enabled
        writePref(KEY_SHUFFLE, enabled.toString())
    }

    fun setRepeatMode(mode: DesktopRepeatMode) {
        repeatModeState.value = mode
        writePref(KEY_REPEAT, mode.key)
    }

    /** Cicla Off -> All -> One -> Off (come il pulsante loop del player). */
    fun cycleRepeatMode() {
        val next = when (repeatModeState.value) {
            DesktopRepeatMode.Off -> DesktopRepeatMode.All
            DesktopRepeatMode.All -> DesktopRepeatMode.One
            DesktopRepeatMode.One -> DesktopRepeatMode.Off
        }
        setRepeatMode(next)
    }

    fun setMaxQueueItems(value: Int) {
        maxQueueItemsState.value = value
        writePref(KEY_MAX_QUEUE, value.toString())
    }

    private fun readPref(key: String): String? = try {
        val p = java.util.Properties()
        if (prefsFile.isFile) prefsFile.inputStream().use { p.load(it) }
        p.getProperty(key)?.trim()
    } catch (t: Throwable) {
        null
    }

    private fun writePref(key: String, value: String) {
        try {
            val p = java.util.Properties()
            if (prefsFile.isFile) prefsFile.inputStream().use { p.load(it) }
            p.setProperty(key, value)
            prefsFile.parentFile?.mkdirs()
            prefsFile.outputStream().use { p.store(it, "RiPlay desktop playback queue") }
        } catch (t: Throwable) {
            // silenzioso: la persistenza non deve mai rompere l'app
        }
    }
}
