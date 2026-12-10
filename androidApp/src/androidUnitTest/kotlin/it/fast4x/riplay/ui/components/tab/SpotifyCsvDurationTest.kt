package it.fast4x.riplay.ui.components.tab

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Durazione dichiarata dalla riga del CSV esterno (fonte Spotify/Exportify).
 * Exportify scrive la colonna "Track Duration (ms)"; altri tool usano "Duration (ms)".
 */
class SpotifyCsvDurationTest {

    @Test
    fun exportifyTrackDurationColumn() {
        assertEquals(
            180_000L,
            ImportSongsFromSpotifyCSV.spotifyCsvDurationMs(mapOf("Track Duration (ms)" to "180000"))
        )
    }

    @Test
    fun legacyDurationColumn() {
        assertEquals(
            90_000L,
            ImportSongsFromSpotifyCSV.spotifyCsvDurationMs(mapOf("Duration (ms)" to "90000"))
        )
    }

    @Test
    fun preferTrackDurationWhenBothPresent() {
        assertEquals(
            180_000L,
            ImportSongsFromSpotifyCSV.spotifyCsvDurationMs(
                mapOf("Duration (ms)" to "1", "Track Duration (ms)" to "180000")
            )
        )
    }

    @Test
    fun missingColumnsYieldNull() {
        assertNull(ImportSongsFromSpotifyCSV.spotifyCsvDurationMs(emptyMap()))
    }

    @Test
    fun invalidValuesYieldNull() {
        assertNull(ImportSongsFromSpotifyCSV.spotifyCsvDurationMs(mapOf("Track Duration (ms)" to "abc")))
    }

    @Test
    fun blankValueYieldNull() {
        assertNull(ImportSongsFromSpotifyCSV.spotifyCsvDurationMs(mapOf("Track Duration (ms)" to "")))
    }
}
