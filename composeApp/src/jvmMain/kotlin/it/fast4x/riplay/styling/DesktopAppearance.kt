package it.fast4x.riplay.styling

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import it.fast4x.riplay.enums.ThumbnailRoundness
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Modalita' del tema desktop.
 *
 *  - Dark:       tema scuro "classico" (sfondo antracite, testi chiari);
 *  - PitchBlack: nero OLED puro (come PureBlack/ModernBlack di Android);
 *  - Light:      tema chiaro ad alto contrasto (come "Paper Light" del catalogo);
 *  - System:     segue il tema chiaro/scuro del sistema operativo.
 */
enum class DesktopThemeMode(val key: String) {
    Dark("dark"),
    PitchBlack("pitch_black"),
    Light("light"),
    System("system");

    companion object {
        fun fromKey(raw: String?): DesktopThemeMode? =
            entries.firstOrNull {
                it.key.equals(raw?.trim(), ignoreCase = true) || it.name.equals(raw?.trim(), ignoreCase = true)
            }
    }
}

/**
 * Tema preimpostato del desktop: replica i temi built-in del catalogo
 * (docs/themes: classico, Pure Black, Paper Light, Studio Artwork, Lyrics
 * Focus) applicando la stessa delta di impostazioni usata da Android
 * (colorPaletteMode / colorPaletteName / thumbnailRoundness).
 */
data class DesktopThemePreset(
    val id: String,
    val mode: DesktopThemeMode,
    val roundness: ThumbnailRoundness
)

/**
 * STATO GLOBALE DELL'ASPETTO DESKTOP (tema, forma copertine, accent
 * dinamico dalla copertina).
 *
 * Stesso schema di [DesktopAccent]: proprieta' in ~/.riplay/app.properties,
 * stato Compose osservabile cosi' ogni composable che legge i colori si
 * ricompone da solo al cambio. Chiamare [initialize] UNA volta all'avvio
 * (main.kt) PRIMA della prima UI.
 */
object DesktopAppearance {

    private const val PREF_MODE = "ui.theme.mode"
    private const val PREF_ROUNDNESS = "ui.thumbnail.roundness"
    private const val PREF_DYNAMIC_ACCENT = "ui.cover.accent"

    val modeState: MutableState<DesktopThemeMode> = mutableStateOf(DesktopThemeMode.Dark)
    val roundnessState: MutableState<ThumbnailRoundness> = mutableStateOf(ThumbnailRoundness.Medium)
    val dynamicCoverAccentState: MutableState<Boolean> = mutableStateOf(false)
    val coverAccentState: MutableState<Color?> = mutableStateOf(null)
    val systemDarkState: MutableState<Boolean> = mutableStateOf(true)

    /** Temi preimpostati (id usati anche come chiavi i18n appearance.preset.<id>.*). */
    val PRESETS: List<DesktopThemePreset> = listOf(
        DesktopThemePreset("classic", DesktopThemeMode.Dark, ThumbnailRoundness.Medium),
        DesktopThemePreset("pureblack", DesktopThemeMode.PitchBlack, ThumbnailRoundness.Medium),
        DesktopThemePreset("paper", DesktopThemeMode.Light, ThumbnailRoundness.Light),
        DesktopThemePreset("studio", DesktopThemeMode.Dark, ThumbnailRoundness.Light),
        DesktopThemePreset("lyrics", DesktopThemeMode.PitchBlack, ThumbnailRoundness.Heavy)
    )

    // ── letture reattive ─────────────────────────────────────────────────

    val mode: DesktopThemeMode get() = modeState.value
    val roundness: ThumbnailRoundness get() = roundnessState.value
    val dynamicCoverAccent: Boolean get() = dynamicCoverAccentState.value

    /** true se il tema effettivo e' scuro (Dark/PitchBlack o System scuro). */
    val isDark: Boolean
        get() = when (modeState.value) {
            DesktopThemeMode.Light -> false
            DesktopThemeMode.System -> systemDarkState.value
            else -> true
        }

    val isPitchBlack: Boolean get() = modeState.value == DesktopThemeMode.PitchBlack

    // ── COLORI DEL TEMA ──────────────────────────────────────────────────
    // Tutta la UI legge questi colori tramite i getter RiPlayText /
    // RiPlayBackground / RiPlaySurface / RiPlayDivider / RiPlayPanel
    // (ui/theme/RiPlayColors.kt): al cambio di tema si ricompone da sola.

    /** Sfondo base della finestra. */
    val background: Color
        get() = when {
            !isDark -> Color(0xFFF4F5F8)
            isPitchBlack -> Color(0xFF000000)
            else -> Color(0xFF101014)
        }

    /** Superficie delle card/pannelli. */
    val surface: Color
        get() = when {
            !isDark -> Color(0xFFFFFFFF)
            isPitchBlack -> Color(0xFF0A0A0A)
            else -> Color(0xFF17181F)
        }

    /** Colore del testo primario (e delle icone). */
    val text: Color
        get() = if (isDark) Color(0xFFFFFFFF) else Color(0xFF16171D)

    /** Divisori tra colonne/pannelli. */
    val divider: Color
        get() = if (isDark) Color(0xFF4D4D55) else Color(0xFFD5D8E0)

    /** Pannelli flottanti (coda, testi): quasi opachi, coerenti col tema. */
    val panel: Color
        get() = if (isDark) Color(0xF2101110) else Color(0xF2FAFAFC)

    /** Testo/icona SOPRA l'accent (pulsanti pieni): resta bianco in ogni tema. */
    val onAccent: Color get() = Color.White

    // ── ACCENT EFFETTIVO (manuale o dinamico dalla copertina) ────────────

    val effectiveAccent: Color
        get() = if (dynamicCoverAccentState.value) {
            coverAccentState.value ?: DesktopAccent.accent
        } else {
            DesktopAccent.accent
        }

    val effectiveAccentLight: Color
        get() = lighten(effectiveAccent, 0.30f)

    // ── PERSISTENZA ──────────────────────────────────────────────────────

    private val prefsFile: File
        get() = File(System.getProperty("user.home"), ".riplay").resolve("app.properties")

    private var initializeCalled = false

    /** Chiamare UNA volta all'avvio (main.kt) PRIMA della prima UI. */
    fun initialize() {
        if (initializeCalled) return
        initializeCalled = true
        systemDarkState.value = detectSystemDark()
        modeState.value = DesktopThemeMode.fromKey(readPref(PREF_MODE)) ?: DesktopThemeMode.Dark
        roundnessState.value = ThumbnailRoundness.entries
            .firstOrNull { it.name.equals(readPref(PREF_ROUNDNESS), ignoreCase = true) }
            ?: ThumbnailRoundness.Medium
        dynamicCoverAccentState.value = readPref(PREF_DYNAMIC_ACCENT)?.equals("true", ignoreCase = true) == true
        println(
            "[RiPlay-Appearance] tema=${modeState.value.key} roundness=${roundnessState.value.name} " +
                    "coverAccent=${dynamicCoverAccentState.value} systemDark=${systemDarkState.value}"
        )
    }

    fun setMode(m: DesktopThemeMode) {
        modeState.value = m
        writePref(PREF_MODE, m.key)
    }

    fun setRoundness(r: ThumbnailRoundness) {
        roundnessState.value = r
        writePref(PREF_ROUNDNESS, r.name)
    }

    fun setDynamicCoverAccent(enabled: Boolean) {
        dynamicCoverAccentState.value = enabled
        if (!enabled) coverAccentState.value = null
        writePref(PREF_DYNAMIC_ACCENT, enabled.toString())
    }

    /** Applica un tema preimpostato (modalita' + forma copertine). */
    fun applyPreset(preset: DesktopThemePreset) {
        modeState.value = preset.mode
        roundnessState.value = preset.roundness
        writePref(PREF_MODE, preset.mode.key)
        writePref(PREF_ROUNDNESS, preset.roundness.name)
    }

    /** true se [preset] coincide con l'aspetto attuale. */
    fun matchesPreset(preset: DesktopThemePreset): Boolean =
        modeState.value == preset.mode && roundnessState.value == preset.roundness

    /**
     * Applica una delta di impostazioni nel formato theme.json del catalogo
     * (stesse chiavi di AppearanceSettings Android): colorPaletteMode,
     * colorPaletteName, thumbnailRoundness. Le chiavi assenti sono ignorate.
     */
    fun applySettingsDelta(settings: Map<String, String>) {
        val modeFromDelta = run {
            val byName = when (settings["colorPaletteName"]?.lowercase()) {
                "pureblack", "modernblack" -> DesktopThemeMode.PitchBlack
                else -> null
            }
            val byMode = when (settings["colorPaletteMode"]?.lowercase()) {
                "light" -> DesktopThemeMode.Light
                "dark" -> DesktopThemeMode.Dark
                "pitchblack" -> DesktopThemeMode.PitchBlack
                "system" -> DesktopThemeMode.System
                else -> null
            }
            byMode ?: byName
        }
        modeFromDelta?.let { setMode(it) }
        ThumbnailRoundness.entries
            .firstOrNull { it.name.equals(settings["thumbnailRoundness"], ignoreCase = true) }
            ?.let { setRoundness(it) }
    }

    /** Rilegge il tema del sistema e aggiorna lo stato (per la modalita' System). */
    fun refreshSystemTheme() {
        val dark = detectSystemDark()
        if (dark != systemDarkState.value) systemDarkState.value = dark
    }

    /** Colore di anteprima (sfondo) per la card di un preset. */
    fun previewBackground(preset: DesktopThemePreset): Color = when (preset.mode) {
        DesktopThemeMode.Light -> Color(0xFFF4F5F8)
        DesktopThemeMode.PitchBlack -> Color(0xFF000000)
        DesktopThemeMode.System -> if (systemDarkState.value) Color(0xFF101014) else Color(0xFFF4F5F8)
        DesktopThemeMode.Dark -> Color(0xFF101014)
    }

    /** Colore di anteprima (testo) per la card di un preset. */
    fun previewText(preset: DesktopThemePreset): Color = when (preset.mode) {
        DesktopThemeMode.Light -> Color(0xFF16171D)
        DesktopThemeMode.System -> if (systemDarkState.value) Color.White else Color(0xFF16171D)
        else -> Color.White
    }

    // ── ACCENT DINAMICO DALLA COPERTINA ──────────────────────────────────

    /**
     * Estrae dalla copertina un colore accent leggibile (pixel piu' saturi
     * e luminosi, media pesata; tonalita' portata in un range usabile).
     * Download + decodifica su IO: chiamare da una coroutine; ritorna null
     * se l'immagine non e' disponibile o decodificabile (si tiene l'accent
     * manuale).
     */
    suspend fun extractCoverAccent(url: String): Color? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = java.net.URI(url).toURL().openConnection().apply {
                connectTimeout = 4_000
                readTimeout = 4_000
                setRequestProperty("User-Agent", "Mozilla/5.0 (RiPlay desktop)")
            }
            val img = conn.getInputStream().use { javax.imageio.ImageIO.read(it) } ?: return@runCatching null
            val w = 32
            val h = 32
            val scaled = java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB)
            scaled.createGraphics().apply { drawImage(img, 0, 0, w, h, null); dispose() }
            var accR = 0.0
            var accG = 0.0
            var accB = 0.0
            var totalWeight = 0.0
            for (y in 0 until h) for (x in 0 until w) {
                val rgb = scaled.getRGB(x, y)
                val r = ((rgb shr 16) and 0xFF) / 255f
                val g = ((rgb shr 8) and 0xFF) / 255f
                val b = (rgb and 0xFF) / 255f
                val max = maxOf(r, g, b)
                val min = minOf(r, g, b)
                val sat = if (max <= 0f) 0f else (max - min) / max
                // pixel grigi/scuri pesano poco: vince il colore caratterizzante
                val weight = (0.10 + sat * sat) * max
                accR += r * weight
                accG += g * weight
                accB += b * weight
                totalWeight += weight
            }
            if (totalWeight <= 0.0) return@runCatching null
            val r = (accR / totalWeight).toFloat()
            val g = (accG / totalWeight).toFloat()
            val b = (accB / totalWeight).toFloat()
            // normalizza in HSV: saturazione minima e luminosita' usabile come accent
            val max = maxOf(r, g, b)
            val min = minOf(r, g, b)
            val d = max - min
            if (max <= 0f) return@runCatching null
            val sat = d / max
            if (sat < 0.12f) return@runCatching null // copertina monocroma: niente accent
            val hue = when {
                d <= 0f -> 0f
                max == r -> 60f * (((g - b) / d) % 6f)
                max == g -> 60f * ((b - r) / d + 2f)
                else -> 60f * ((r - g) / d + 4f)
            }.let { if (it < 0f) it + 360f else it }
            val s = sat.coerceIn(0.55f, 0.80f)
            val v = max.coerceIn(0.58f, 0.92f)
            hsvToColor(hue, s, v)
        }.getOrNull()
    }

    // ── helper ───────────────────────────────────────────────────────────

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
            // la persistenza non deve mai rompere l'app
        }
    }

    private fun lighten(c: Color, fraction: Float): Color = Color(
        red = c.red + (1f - c.red) * fraction,
        green = c.green + (1f - c.green) * fraction,
        blue = c.blue + (1f - c.blue) * fraction,
        alpha = c.alpha
    )

    private fun hsvToColor(h: Float, s: Float, v: Float): Color {
        val hh = (((h % 360f) + 360f) % 360f) / 60f
        val i = hh.toInt()
        val f = hh - i
        val p = v * (1f - s)
        val q = v * (1f - s * f)
        val t = v * (1f - s * (1f - f))
        return when (i % 6) {
            0 -> Color(v, t, p)
            1 -> Color(q, v, p)
            2 -> Color(p, v, t)
            3 -> Color(p, q, v)
            4 -> Color(t, p, v)
            else -> Color(v, p, q)
        }
    }

    /**
     * Rilevamento del tema scuro del sistema senza dipendenze esterne:
     *  - Windows: registro (AppsUseLightTheme);
     *  - macOS: defaults AppleInterfaceStyle;
     *  - Linux: gsettings color-scheme (GNOME).
     * In caso di errore o SO non riconosciuto: true (scuro, default app).
     */
    private fun detectSystemDark(): Boolean = runCatching {
        val os = System.getProperty("os.name").lowercase()
        when {
            os.contains("win") -> {
                val p = ProcessBuilder(
                    "reg", "query",
                    "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                    "/v", "AppsUseLightTheme"
                ).redirectErrorStream(true).start()
                val out = p.inputStream.bufferedReader().use { it.readText() }
                p.waitFor()
                !out.contains("0x0")
            }
            os.contains("mac") -> {
                val p = ProcessBuilder("defaults", "read", "-g", "AppleInterfaceStyle")
                    .redirectErrorStream(true).start()
                val out = p.inputStream.bufferedReader().use { it.readText() }
                p.waitFor()
                out.contains("Dark", ignoreCase = true)
            }
            else -> {
                val p = ProcessBuilder(
                    "gsettings", "get", "org.gnome.desktop.interface", "color-scheme"
                ).redirectErrorStream(true).start()
                val out = p.inputStream.bufferedReader().use { it.readText() }
                p.waitFor()
                out.contains("dark", ignoreCase = true)
            }
        }
    }.getOrDefault(true)
}
