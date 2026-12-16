package it.fast4x.riplay.utils

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import it.fast4x.riplay.player.vlcj.VlcjFrameController
import java.io.File

/**
 * Preset dell'equalizzatore desktop (10 bande VLC: 60Hz..16kHz).
 * Le amplificazioni sono in dB (-20..+20, range libVLC).
 */
enum class DesktopEqualizerPreset(
    val key: String,
    val amps: FloatArray,
    val preamp: Float = 0f
) {
    Flat("flat", floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    Rock("rock", floatArrayOf(5f, 4f, 2f, -1f, -2f, 1f, 3f, 4f, 4f, 4f), -1f),
    Pop("pop", floatArrayOf(-1f, 1f, 3f, 4f, 3f, 1f, -1f, -2f, -2f, -1f)),
    Jazz("jazz", floatArrayOf(3f, 2f, 1f, 2f, -1f, -1f, 0f, 1f, 2f, 3f)),
    Classical("classical", floatArrayOf(4f, 3f, 2f, 0f, -1f, -1f, 0f, 2f, 3f, 4f), -1f),
    BassBoost("bass_boost", floatArrayOf(9f, 7f, 5f, 3f, 1f, 0f, 0f, 0f, 0f, 0f), -3f),
    TrebleBoost("treble_boost", floatArrayOf(0f, 0f, 0f, 0f, 0f, 2f, 4f, 6f, 8f, 9f), -3f),
    Vocal("vocal", floatArrayOf(-2f, -1f, 0f, 2f, 4f, 4f, 2f, 1f, 0f, -1f));

    companion object {
        fun fromKey(raw: String?): DesktopEqualizerPreset? =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) || it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

/**
 * EQUALIZZATORE DESKTOP (motore locale VLCJ).
 *
 * Si applica ai brani riprodotti con il motore locale (file, WebDAV),
 * tramite l'API equalizer di libVLC (10 bande, range -20..+20 dB).
 * I brani YouTube Music (KCEF/Chromium) non sono equalizzabili: la UI lo
 * spiega chiaramente.
 *
 * Stato Compose osservabile + persistenza in ~/.riplay/app.properties.
 */
object DesktopEqualizer {

    private const val KEY_ENABLED = "audio.equalizer.enabled"
    private const val KEY_PRESET = "audio.equalizer.preset"

    val enabledState: MutableState<Boolean> = mutableStateOf(false)
    val presetState: MutableState<DesktopEqualizerPreset> = mutableStateOf(DesktopEqualizerPreset.Flat)

    val enabled: Boolean get() = enabledState.value
    val preset: DesktopEqualizerPreset get() = presetState.value

    private val prefsFile: File
        get() = File(System.getProperty("user.home"), ".riplay").resolve("app.properties")

    private var initializeCalled = false

    fun initialize() {
        if (initializeCalled) return
        initializeCalled = true
        enabledState.value = readPref(KEY_ENABLED)?.equals("true", ignoreCase = true) == true
        presetState.value = DesktopEqualizerPreset.fromKey(readPref(KEY_PRESET)) ?: DesktopEqualizerPreset.Flat
        println("[RiPlay-Equalizer] enabled=${enabledState.value} preset=${presetState.value.key}")
    }

    fun setEnabled(value: Boolean) {
        enabledState.value = value
        writePref(KEY_ENABLED, value.toString())
    }

    fun setPreset(value: DesktopEqualizerPreset) {
        presetState.value = value
        writePref(KEY_PRESET, value.key)
        // se l'equalizzatore e' attivo, cambiare preset lo accende subito
        if (!enabledState.value && value != DesktopEqualizerPreset.Flat) {
            setEnabled(true)
        }
    }

    /** Applica lo stato corrente al controller VLCJ (null = equalizer spento). */
    fun applyTo(vlcj: VlcjFrameController?) {
        vlcj ?: return
        if (enabledState.value) {
            vlcj.setEqualizer(presetState.value.amps, presetState.value.preamp)
        } else {
            vlcj.setEqualizer(null, 0f)
        }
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
            prefsFile.outputStream().use { p.store(it, "RiPlay desktop preferences") }
        } catch (t: Throwable) {
            // silenzioso
        }
    }
}
