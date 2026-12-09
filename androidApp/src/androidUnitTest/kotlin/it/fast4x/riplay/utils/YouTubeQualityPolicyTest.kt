package it.fast4x.riplay.utils

import it.fast4x.androidyoutubeplayer.core.player.YouTubePlayerVideoQuality
import it.fast4x.riplay.enums.YouTubeVideoQuality
import it.fast4x.riplay.extensions.appsettings.models.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeQualityPolicyTest {

    @Test
    fun withoutDataSavingThePreferenceIsKept() {
        val settings = AppSettings(youtubeVideoQuality = YouTubeVideoQuality.P1080)

        assertEquals(
            YouTubePlayerVideoQuality.Mode.P1080,
            YouTubeQualityPolicy.effectiveMode(settings, metered = false),
        )
        assertEquals(
            YouTubePlayerVideoQuality.Mode.P1080,
            YouTubeQualityPolicy.effectiveMode(settings, metered = true),
        )
        assertFalse(YouTubeQualityPolicy.isDataSavingActive(settings, metered = true))
    }

    @Test
    fun manualDataSavingCapsOnEveryNetwork() {
        val settings = AppSettings(
            youtubeVideoQuality = YouTubeVideoQuality.P1080,
            youtubeDataSaving = true,
        )

        assertEquals(
            YouTubePlayerVideoQuality.Mode.P360,
            YouTubeQualityPolicy.effectiveMode(settings, metered = false),
        )
        assertEquals(
            YouTubePlayerVideoQuality.Mode.P360,
            YouTubeQualityPolicy.effectiveMode(settings, metered = true),
        )
    }

    @Test
    fun mobileOnlyDataSavingAppliesOnlyOnMeteredNetworks() {
        val settings = AppSettings(
            youtubeVideoQuality = YouTubeVideoQuality.P720,
            youtubeDataSavingOnMobile = true,
        )

        assertEquals(
            YouTubePlayerVideoQuality.Mode.P720,
            YouTubeQualityPolicy.effectiveMode(settings, metered = false),
        )
        assertEquals(
            YouTubePlayerVideoQuality.Mode.P360,
            YouTubeQualityPolicy.effectiveMode(settings, metered = true),
        )
        assertFalse(YouTubeQualityPolicy.isDataSavingActive(settings, metered = false))
        assertTrue(YouTubeQualityPolicy.isDataSavingActive(settings, metered = true))
    }

    @Test
    fun autoPreferenceIsCappedButLowerChoiceIsRespected() {
        val auto = AppSettings(youtubeDataSaving = true)
        assertEquals(
            YouTubePlayerVideoQuality.Mode.P360,
            YouTubeQualityPolicy.effectiveMode(auto, metered = true),
        )

        val low = AppSettings(
            youtubeVideoQuality = YouTubeVideoQuality.P144,
            youtubeDataSaving = true,
        )
        assertEquals(
            YouTubePlayerVideoQuality.Mode.P144,
            YouTubeQualityPolicy.effectiveMode(low, metered = true),
        )
    }
}
