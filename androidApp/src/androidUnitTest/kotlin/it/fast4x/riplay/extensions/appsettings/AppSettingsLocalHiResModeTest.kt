package it.fast4x.riplay.extensions.appsettings

import it.fast4x.riplay.enums.LocalHiResMode
import it.fast4x.riplay.extensions.appsettings.models.AppSettings
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Compatibilità del JSON delle impostazioni con il nuovo campo
 * [AppSettings.localHiResMode]:
 *  - le installazioni esistenti non hanno la chiave -> default Auto;
 *  - un valore enum sconosciuto (upgrade/downgrade) viene coercito al default,
 *    come fa JsonManager con coerceInputValues;
 *  - il valore scelto deve sopravvivere a encode/decode.
 */
@OptIn(ExperimentalSerializationApi::class)
class AppSettingsLocalHiResModeTest {

    // Stessa configurazione di JsonManager (it.fast4x.riplay.utils.JsonManager).
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }

    @Test
    fun defaultModeIsAuto() {
        assertEquals(LocalHiResMode.Auto, AppSettings().localHiResMode)
    }

    @Test
    fun legacyJsonWithoutTheNewFieldFallsBackToAuto() {
        val legacy = """{"skipSilenceEnabled":true,"playbackSpeed":1.25}"""

        val settings = json.decodeFromString<AppSettings>(legacy)

        assertEquals(LocalHiResMode.Auto, settings.localHiResMode)
        assertEquals(true, settings.skipSilenceEnabled)
        assertEquals(1.25f, settings.playbackSpeed, 0.0f)
    }

    @Test
    fun modeSurvivesEncodeDecodeRoundTrip() {
        val encoded = json.encodeToString(AppSettings(localHiResMode = LocalHiResMode.Compatibility))

        val decoded = json.decodeFromString<AppSettings>(encoded)

        assertEquals(LocalHiResMode.Compatibility, decoded.localHiResMode)
    }

    @Test
    fun unknownModeValueFallsBackToAuto() {
        val unknown = """{"localHiResMode":"SomeFutureMode"}"""

        assertEquals(LocalHiResMode.Auto, json.decodeFromString<AppSettings>(unknown).localHiResMode)
    }
}
