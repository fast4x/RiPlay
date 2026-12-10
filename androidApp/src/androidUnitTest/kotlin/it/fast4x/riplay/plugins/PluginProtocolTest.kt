package it.fast4x.riplay.plugins

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PluginProtocolTest {

    @Test
    fun `fromId maps known protocols`() {
        assertEquals(PluginProtocol.MUSIC_VAULT, PluginProtocol.fromId("musicvault"))
        assertEquals(PluginProtocol.MAINTENANCE, PluginProtocol.fromId("maintenance"))
    }

    @Test
    fun `fromId returns null for unknown or missing ids`() {
        assertNull(PluginProtocol.fromId("nope"))
        assertNull(PluginProtocol.fromId(null))
        assertNull(PluginProtocol.fromId(""))
    }

    @Test
    fun `musicvault keeps its legacy discovery action`() {
        assertTrue(
            PluginProtocol.MUSIC_VAULT.legacyDiscoveryActions
                .contains("com.musicvault.action.ENQUEUE")
        )
    }

    @Test
    fun `new protocols do not declare legacy actions`() {
        assertTrue(PluginProtocol.MAINTENANCE.legacyDiscoveryActions.isEmpty())
    }

    @Test
    fun `protocol versions start at one`() {
        assertEquals(1, PluginProtocol.MUSIC_VAULT.supportedVersions.first)
        assertEquals(1, PluginProtocol.MAINTENANCE.supportedVersions.first)
    }
}
