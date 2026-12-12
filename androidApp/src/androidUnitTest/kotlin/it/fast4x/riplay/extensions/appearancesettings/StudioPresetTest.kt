package it.fast4x.riplay.extensions.appearancesettings

import androidx.compose.ui.graphics.Color
import it.fast4x.riplay.enums.ColorPaletteMode
import it.fast4x.riplay.enums.ColorPaletteName
import it.fast4x.riplay.enums.ThumbnailRoundness
import it.fast4x.riplay.extensions.appearancesettings.models.AppearanceSettings
import it.fast4x.riplay.utils.JsonManager
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlin.test.Test
import kotlin.test.assertEquals

class StudioPresetTest {

    @Test
    fun `studio is an opt-in customized dark preset`() {
        val studio = AppearanceSettings.Studio

        assertEquals(ColorPaletteName.Customized, studio.colorPaletteName)
        assertEquals(ColorPaletteMode.Dark, studio.colorPaletteMode)
        assertEquals(ThumbnailRoundness.Medium, studio.thumbnailRoundness)
    }

    @Test
    fun `studio uses the graphite and canvas palettes`() {
        val studio = AppearanceSettings.Studio

        assertEquals(Color(0xFF0F1114).hashCode(), studio.customThemeDark_Background0)
        assertEquals(Color(0xFF3FCE8E).hashCode(), studio.customThemeDark_Accent)
        assertEquals(Color(0xFF06140D).hashCode(), studio.customThemeDark_OnAccent)

        assertEquals(Color(0xFFF7F7F4).hashCode(), studio.customThemeLight_Background0)
        assertEquals(Color(0xFF0B7A52).hashCode(), studio.customThemeLight_Accent)
        assertEquals(Color(0xFFFFFFFF).hashCode(), studio.customThemeLight_OnAccent)
    }

    @Test
    fun `studio settings survive json roundtrip`() {
        val encoded = JsonManager.encodeToString(AppearanceSettings.Studio)
        val decoded = JsonManager.decodeFromString<AppearanceSettings>(encoded)

        assertEquals(AppearanceSettings.Studio, decoded)
    }
}
