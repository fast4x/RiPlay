package it.fast4x.riplay.services.helpers

import android.content.Context
import android.media.audiofx.AudioEffect
import android.media.audiofx.Equalizer
import timber.log.Timber
import kotlin.math.roundToInt
import it.fast4x.riplay.MainApplication
import it.fast4x.riplay.utils.appContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration.Companion.milliseconds

class EqualizerHelper(private val context: Context) {

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val appSettingsManager = (appContext() as MainApplication).appSettingsManager

    private fun currentSettings() = appSettingsManager.activeSettings.value

    private val _eqReady = MutableStateFlow(false)
    val eqReady: StateFlow<Boolean> = _eqReady

    private val _preampDb = MutableStateFlow(0f)   // offset in dB, negativo
    val preampDb: StateFlow<Float> = _preampDb // Lo usiamo per l'indicatore di pre-amplificazione nella UI

    fun percentToMb(percent: Float): Int = ((percent - 0.5f) * 1600).roundToInt()  // ±800

    // Tutti gli accessi all'effetto Equalizer (creazione, abilitazione, curve,
    // rilascio) sono serializzati da questo lock: il setup gira su Dispatchers.IO,
    // mentre i toggle della UI arrivano dal main thread.
    private val stateLock = Any()
    private var equalizer: Equalizer? = null
    private var setupJob: Job? = null

    // La persistenza delle impostazioni dell'EQ avviene in background.
    // Teniamo solo l'ultimo stato desiderato: se l'utente cambia rapidamente
    // switch/preset, una scrittura vecchia non può sovrascrivere quella nuova
    // lasciando UI e effetto hardware disallineati.
    private data class PendingEqSettings(
        val enabled: Boolean,
        val presetName: String,
        val bands: String
    )

    private var pendingSettings: PendingEqSettings? = null
    private val persistMutex = Mutex()

    fun loadSettings(): Triple<Boolean, String?, Map<Short, Float>>? {
        return try {
            val s = currentSettings()
            val isEnabled = s.eqEnabled
            val presetName = s.eqPreset
            val bandsString = s.eqBands

            Timber.d("EqualizerHelper EQ-LOAD inst=${System.identityHashCode(this)} enabled=${s.eqEnabled} bands='${s.eqBands.take(20)}'")

            val bandsMap = if (bandsString.isNotEmpty()) {
                val values = bandsString.split(",").map { it.toFloat() }
                buildMap {
                    values.forEachIndexed { index, fl ->
                        put(index.toShort(), fl)
                    }
                }
            } else {
                emptyMap()
            }
            Triple(isEnabled, presetName, bandsMap)
        } catch (e: Exception) {
            Timber.d("EqualizerHelper Error loading prefs ${e.message}")
            null
        }
    }

    fun setup(audioSessionId: Int = 0) {
        var created: Equalizer? = null
        try {
            synchronized(stateLock) {
                releaseEqualizerLocked()

                // Priority 0, AudioSessionId (0 = Globale)
                created = Equalizer(0, audioSessionId)
                restoreStateLocked(created!!)

                equalizer = created
                _eqReady.value = true
                Timber.d("EqualizerHelper Equalizer globale inizializzato. Bande disponibili: ${created?.numberOfBands}")
            }
        } catch (e: Exception) {
            synchronized(stateLock) {
                created?.let { eq ->
                    if (equalizer === eq) equalizer = null
                    runCatching { eq.setEnabled(false) }
                    runCatching { eq.release() }
                }
                _eqReady.value = false
            }
            Timber.e("EqualizerHelper Errore inizializzazione (il device potrebbe non supportare EQ) ${e.message}")
        }
    }

    fun setupWithRetry(audioSessionId: Int = 0, maxAttempts: Int = 15) {
        synchronized(stateLock) {
            setupJob?.cancel()
            setupJob = scope.launch {
                repeat(maxAttempts) { attempt ->
                    if (trySetup(audioSessionId)) {
                        Timber.d("EqualizerHelper setup OK al tentativo ${attempt + 1}")
                        return@launch
                    }
                    delay(1000.milliseconds)
                }
                Timber.e("EqualizerHelper setup fallito dopo $maxAttempts tentativi")
            }
        }
    }

    private fun trySetup(audioSessionId: Int): Boolean {
        var created: Equalizer? = null
        return try {
            synchronized(stateLock) {
                releaseEqualizerLocked()
                created = Equalizer(0, audioSessionId)
                val eq = created!!
                Timber.d("EqualizerHelper EQ-SETUP inst=${System.identityHashCode(this)}")

                val range = eq.bandLevelRange
                Timber.d("EqualizerHelper setup EQ range: min=${range[0]} max=${range[1]} zeroDbPercent=${getZeroDbPercent(range[0], range[1])}")
                eq.setBandLevel(0, ((range[0] + range[1]) / 2).toShort())  // lancia se l'effetto è busto

                restoreStateLocked(eq)
                equalizer = eq
                created = null
                _eqReady.value = true
                true
            }
        } catch (e: Exception) {
            synchronized(stateLock) {
                created?.let { eq ->
                    if (equalizer === eq) equalizer = null
                    // Se l'effetto è stato creato ma non siamo riusciti a configurarlo,
                    // non lasciamo mai un'istanza nativa orfana (che potrebbe restare
                    // attiva anche se l'app la considera spenta).
                    runCatching { eq.setEnabled(false) }
                    runCatching { eq.release() }
                }
                _eqReady.value = false
            }
            Timber.d("EqualizerHelper setup non pronto (${e.message}) → retry")
            false
        }
    }

    fun applyAndSave(enabled: Boolean, presetName: String, cfg: EqualizerConfig, bandLevels: Map<Short, Float>) {
        val bandsString = bandLevels.keys.sorted()
            .map { bandLevels[it] ?: 0.5f }
            .joinToString(",")

        synchronized(stateLock) {
            val eq = equalizer
            if (eq == null) {
                Timber.d("EqualizerHelper EQ-SAVE inst=${System.identityHashCode(this)} enabled=$enabled (effect non pronto)")
            } else {
                try {
                    if (enabled) {
                        applyCurveLocked(bandLevels, eq)
                        setEffectEnabledOrThrow(eq, true)
                    } else {
                        // Spegnere PRIMA di toccare la curva: la promessa verso
                        // l'utente è che con lo switch OFF l'effetto sia bypassato.
                        setEffectEnabledOrThrow(eq, false)
                        applyCurveLocked(bandLevels, eq)
                    }
                    Timber.d("EqualizerHelper EQ-SAVE inst=${System.identityHashCode(this)} enabled=$enabled")
                } catch (e: Exception) {
                    Timber.e(e, "EqualizerHelper applyAndSave: impossibile applicare enabled=$enabled")
                    // Non lasciamo un effetto potenzialmente ancora attivo se il
                    // setEnabled è fallito: il release lo rimuove dal percorso audio.
                    releaseEqualizerLocked()
                    if (enabled) {
                        // Se non siamo riusciti ad accendere l'effetto, non
                        // salviamo uno stato che la UI mostrerebbe come attivo.
                        schedulePersist(false, presetName, bandsString)
                        return
                    }
                }
            }
        }

        schedulePersist(enabled, presetName, bandsString)
    }

    private fun schedulePersist(enabled: Boolean, presetName: String, bands: String) {
        synchronized(stateLock) {
            pendingSettings = PendingEqSettings(enabled, presetName, bands)
        }
        scope.launch {
            persistMutex.withLock {
                while (true) {
                    val toSave = synchronized(stateLock) {
                        pendingSettings?.also { pendingSettings = null }
                    } ?: return@withLock
                    runCatching {
                        appSettingsManager.updateSettings { current ->
                            current.copy(
                                eqEnabled = toSave.enabled,
                                eqPreset = toSave.presetName,
                                eqBands = toSave.bands
                            )
                        }
                    }.onFailure { e ->
                        Timber.e(e, "EqualizerHelper errore salvataggio impostazioni EQ")
                    }
                }
            }
        }
    }

    private fun setEffectEnabledOrThrow(eq: Equalizer, enabled: Boolean) {
        val status = eq.setEnabled(enabled)
        if (status != AudioEffect.SUCCESS) {
            throw IllegalStateException("setEnabled($enabled) fallito con stato $status")
        }
    }

    fun applyCurve(percents: Map<Short, Float>) {
        synchronized(stateLock) {
            val eq = equalizer ?: return
            applyCurveLocked(percents, eq)
        }
    }

    private fun applyCurveLocked(percents: Map<Short, Float>, eq: Equalizer) {
        try {
            val range = eq.bandLevelRange
            val min = range[0]; val max = range[1]

            // 1. forma logica: percent → mB
            val levels = (0 until eq.numberOfBands).map { i ->
                percentToLevel(percents[i.toShort()] ?: 0.5f, min, max)
            }

            // 2. headroom: il boost massimo determina l'offset uniforme
            val maxBoost = levels.max()
            val offset = if (maxBoost > 0) -maxBoost else 0

            // 3. forma fisica: livelli shiftati nell'effetto
            levels.forEachIndexed { i, level ->
                eq.setBandLevel(i.toShort(),
                    (level + offset).coerceIn(min.toInt(), max.toInt()).toShort())
            }

            // 4. pubblica l'offset per la UI
            _preampDb.value = offset / 100f

            Timber.d("EqualizerHelper EQ-CURVE inst=${System.identityHashCode(this)} offset=$offset levels=${levels.joinToString()}")
        } catch (e: Exception) {
            Timber.e(e, "EqualizerHelper applyCurve: ${e.message}")
        }
    }

    fun saveBands(presetName: String, bandLevels: Map<Short, Float>) {
        val bandsString = bandLevels.keys.sorted()
            .map { bandLevels[it] ?: 0.5f }
            .joinToString(",")
        val enabled = currentSettings().eqEnabled
        schedulePersist(enabled, presetName, bandsString)
    }

    private fun restoreStateLocked(eq: Equalizer) {
        val s = currentSettings()
        val range = eq.bandLevelRange
        val bandsCount = eq.numberOfBands
        val zero = getZeroDbPercent(range[0], range[1])

        val saved = s.eqBands.split(",").mapNotNull { it.toFloatOrNull() }
        val map = (0 until bandsCount).associate { i ->
            i.toShort() to (saved.getOrNull(i) ?: zero)
        }

        if (s.eqEnabled) {
            applyCurveLocked(map, eq)
            setEffectEnabledOrThrow(eq, true)
        } else {
            // Disabilitiamo prima di applicare la curva: un riavvio del servizio
            // con EQ spento non deve mai lasciare l'effetto attivo sul percorso audio.
            setEffectEnabledOrThrow(eq, false)
            applyCurveLocked(map, eq)
        }
    }

    private fun percentToLevel(percent: Float, minLevel: Short, maxLevel: Short): Short {
        //val range = (max - min).toFloat()
        //val level = min + (range * percent)
        val shapeMaxMb = 800
        val levelMb = ((percent - 0.5f) * 2 * shapeMaxMb).roundToInt()
        val level = (levelMb + 0).coerceIn(minLevel.toInt(), maxLevel.toInt()).toShort()
        return level //.roundToInt().toShort()
    }

    fun getEqualizerConfig(): EqualizerConfig? {
        synchronized(stateLock) {
            val eq = equalizer ?: return null
            return try {
                val bands = eq.numberOfBands
                val range = eq.bandLevelRange
                val bandConfigs = (0 until bands).map { index ->
                    BandConfig(
                        index = index.toShort(),
                        centerFreq = eq.getCenterFreq(index.toShort()),
                        currentLevel = eq.getBandLevel(index.toShort())
                    )
                }
                EqualizerConfig(minLevel = range[0], maxLevel = range[1], bands = bandConfigs)
            } catch (e: Exception) {
                null
            }
        }
    }

    fun reset(customFlatPercent: Float? = null) {
        synchronized(stateLock) {
            val eq = equalizer ?: return
            try {
                val range = eq.bandLevelRange
                val minLevel = range[0]
                val maxLevel = range[1]
                val bandsCount = eq.numberOfBands

                val trueFlatPercent = customFlatPercent ?: getZeroDbPercent(minLevel, maxLevel)

                val flatMap = (0 until bandsCount).associate { i -> i.toShort() to trueFlatPercent }
                val cfg = getEqualizerConfig() ?: return
                val currentEnabled = runCatching { eq.enabled }.getOrDefault(false)
                applyAndSave(currentEnabled, "Flat", cfg, flatMap)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun releaseEqualizerLocked() {
        val eq = equalizer
        equalizer = null
        _eqReady.value = false
        if (eq != null) {
            // Disabilitiamo prima del release: anche in caso di release parziale
            // l'effetto non deve restare a processare l'audio.
            runCatching { eq.setEnabled(false) }
            runCatching { eq.release() }
        }
    }

    fun release() {
        synchronized(stateLock) {
            setupJob?.cancel()
            setupJob = null
            releaseEqualizerLocked()
        }
    }

    fun setEnabled(enabled: Boolean) {
        val s = currentSettings()
        synchronized(stateLock) {
            val eq = equalizer
            if (eq != null) {
                try {
                    setEffectEnabledOrThrow(eq, enabled)
                    Timber.d("EqualizerHelper EQ-SET enabled=$enabled")
                } catch (e: Exception) {
                    Timber.d("EqualizerHelper Errore set enabled ${e.message}")
                    releaseEqualizerLocked()
                    if (enabled) {
                        schedulePersist(false, s.eqPreset, s.eqBands)
                        return
                    }
                }
            }
        }
        schedulePersist(enabled, s.eqPreset, s.eqBands)
    }

    fun isEnabled(): Boolean {
        synchronized(stateLock) {
            return try {
                equalizer?.enabled ?: false
            } catch (e: Exception) {
                false
            }
        }
    }

    private fun getZeroDbPercent(min: Short, max: Short): Float {
        val minF = min.toFloat()
        val maxF = max.toFloat()
        val range = maxF - minF

        if (range == 0f) return 0.5f

        val zeroPercent = (0f - minF) / range

        return zeroPercent.coerceIn(0f, 1f)
    }

}

data class EqualizerConfig(
    val minLevel: Short,
    val maxLevel: Short,
    val bands: List<BandConfig>
)

data class BandConfig(
    val index: Short,
    val centerFreq: Int, // in milliHertz
    val currentLevel: Short
)
