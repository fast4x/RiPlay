package it.fast4x.riplay.extensions.appearancesettings

import it.fast4x.riplay.enums.MiniPlayerType
import it.fast4x.riplay.enums.PlayerControlsType
import it.fast4x.riplay.enums.PlayerInfoType
import it.fast4x.riplay.enums.ThumbnailRoundness
import it.fast4x.riplay.enums.ThumbnailType
import it.fast4x.riplay.extensions.appearancesettings.models.AppearanceSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BuiltInPresetRulesTest {

    @Test
    fun `every carousel theme exposes the expand player action`() {
        listOf(
            "Aura" to AppearanceSettings.Aura,
            "Deck" to AppearanceSettings.Deck,
            "Zen" to AppearanceSettings.Zen,
            "Noir" to AppearanceSettings.Noir,
            "Prism" to AppearanceSettings.Prism,
            "Groove" to AppearanceSettings.Groove,
            "Studio" to AppearanceSettings.Studio,
        ).forEach { (name, settings) ->
            val applied = settings.withCarouselAction()
            if (applied.carousel) {
                assertTrue(
                    applied.expandedPlayerToggle,
                    "$name has carousel but not expandedPlayerToggle"
                )
            }
        }
    }

    @Test
    fun `deck uses the modern stacked cover layout`() {
        val deck = AppearanceSettings.Deck.withCarouselAction()

        assertEquals(ThumbnailType.Modern, deck.thumbnailType)
        assertEquals(PlayerInfoType.Modern, deck.playerInfoType)
        assertTrue(deck.carousel)
        assertTrue(deck.expandedPlayerToggle)
        assertEquals(ThumbnailRoundness.Medium, deck.thumbnailRoundness)
    }

    @Test
    fun `noir uses modern info and expanded cover without carousel`() {
        val noir = AppearanceSettings.Noir.withCarouselAction()

        assertEquals(PlayerInfoType.Modern, noir.playerInfoType)
        assertEquals(ThumbnailType.Modern, noir.thumbnailType)
        assertEquals(ThumbnailRoundness.Medium, noir.thumbnailRoundness)
        assertFalse(noir.carousel)
        assertFalse(noir.expandedPlayerToggle)
    }

    @Test
    fun `aura stays neutral and exposes the expand action`() {
        val aura = AppearanceSettings.Aura.withCarouselAction()

        assertEquals(ThumbnailRoundness.None, aura.thumbnailRoundness)
        assertEquals(PlayerInfoType.Essential, aura.playerInfoType)
        assertTrue(aura.carousel)
        assertTrue(aura.expandedPlayerToggle)
    }

    @Test
    fun `zen stays minimal without carousel`() {
        val zen = AppearanceSettings.Zen.withCarouselAction()

        assertEquals(MiniPlayerType.Essential, zen.miniPlayerType)
        assertFalse(zen.carousel)
        assertFalse(zen.expandedPlayerToggle)
    }

    @Test
    fun `prism keeps the gradient but removes the carousel noise`() {
        val prism = AppearanceSettings.Prism.withCarouselAction()

        assertEquals(PlayerInfoType.Modern, prism.playerInfoType)
        assertEquals(PlayerControlsType.Modern, prism.playerControlsType)
        assertEquals(ThumbnailRoundness.Medium, prism.thumbnailRoundness)
        assertFalse(prism.carousel)
        assertTrue(prism.expandedPlayerToggle)
    }

    @Test
    fun `groove keeps wavy and ribbed signature with modern info and mini player`() {
        val groove = AppearanceSettings.Groove.withCarouselAction()

        assertEquals(PlayerInfoType.Modern, groove.playerInfoType)
        assertEquals(MiniPlayerType.Modern, groove.miniPlayerType)
        assertEquals(ThumbnailRoundness.Medium, groove.thumbnailRoundness)
        assertTrue(groove.carousel)
        assertTrue(groove.expandedPlayerToggle)
    }
}
