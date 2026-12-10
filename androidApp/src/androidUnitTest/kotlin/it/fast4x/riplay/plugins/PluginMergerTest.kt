package it.fast4x.riplay.plugins

import it.fast4x.riplay.plugins.model.InstalledPlugin
import it.fast4x.riplay.plugins.model.PluginAvailability
import it.fast4x.riplay.plugins.model.PluginEndpoint
import it.fast4x.riplay.plugins.model.PluginEntryPoint
import it.fast4x.riplay.plugins.model.PluginManifest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PluginMergerTest {

    private val musicVault = PluginManifest(
        id = "musicvault",
        name = "Music Vault",
        author = "fast4x",
        protocol = "musicvault",
        protocolVersion = 1,
        packageName = "com.musicvault.app",
        version = "0.0.3",
        versionCode = 3,
        repoUrl = "https://github.com/fast4x/MusicVault"
    )

    private fun installedMusicVault(versionCode: Long = 3) = InstalledPlugin(
        packageName = "com.musicvault.app",
        label = "Music Vault",
        versionName = "0.0.3",
        versionCode = versionCode,
        endpoints = listOf(
            PluginEndpoint(
                protocol = PluginProtocol.MUSIC_VAULT,
                serviceClassName = "com.musicvault.app.VaultService",
                entryPoint = PluginEntryPoint.LEGACY_MUSICVAULT
            )
        )
    )

    private fun merge(
        catalog: List<PluginManifest> = listOf(musicVault),
        installed: List<InstalledPlugin> = emptyList(),
        enabledIds: Set<String> = emptySet(),
        protocols: Set<PluginProtocol> = setOf(PluginProtocol.MUSIC_VAULT),
        appVersionCode: Int = 123,
        androidSdk: Int = 34
    ) = PluginMerger.merge(catalog, installed, enabledIds, protocols, appVersionCode, androidSdk)

    @Test
    fun `foss build hides musicvault entirely`() {
        val result = merge(protocols = emptySet())

        assertTrue(result.plugins.isEmpty())
        assertEquals(1, result.hiddenCount)
    }

    @Test
    fun `catalog entry not installed is available for install`() {
        val plugin = merge().plugins.single()

        assertTrue(plugin.inCatalog)
        assertFalse(plugin.installed)
        assertFalse(plugin.enabled)
        assertFalse(plugin.updateAvailable)
        assertTrue(plugin.manageable)
        assertEquals(PluginAvailability.AVAILABLE, plugin.availability)
    }

    @Test
    fun `enabled flag is ignored for catalog only entries`() {
        val plugin = merge(enabledIds = setOf("musicvault")).plugins.single()

        assertFalse(plugin.enabled)
    }

    @Test
    fun `installed older plugin reports update available`() {
        val plugin = merge(
            installed = listOf(installedMusicVault(versionCode = 1)),
            enabledIds = setOf("musicvault")
        ).plugins.single()

        assertTrue(plugin.installed)
        assertTrue(plugin.enabled)
        assertTrue(plugin.updateAvailable)
        assertEquals(1L, plugin.installedVersionCode)
        assertEquals(PluginEntryPoint.LEGACY_MUSICVAULT, plugin.endpoints.single().entryPoint)
    }

    @Test
    fun `installed up to date plugin has no update`() {
        val plugin = merge(installed = listOf(installedMusicVault(versionCode = 3)))
            .plugins
            .single()

        assertTrue(plugin.installed)
        assertFalse(plugin.updateAvailable)
    }

    @Test
    fun `unknown protocol is not manageable`() {
        val plugin = merge(catalog = listOf(musicVault.copy(protocol = "future")))
            .plugins
            .single()

        assertEquals(PluginAvailability.UNKNOWN_PROTOCOL, plugin.availability)
        assertNull(plugin.protocol)
        assertFalse(plugin.manageable)
    }

    @Test
    fun `plugin requiring a newer riplay is not manageable`() {
        val plugin = merge(catalog = listOf(musicVault.copy(minRiPlayVersionCode = 999)))
            .plugins
            .single()

        assertEquals(PluginAvailability.NEEDS_APP_UPDATE, plugin.availability)
        assertFalse(plugin.manageable)
    }

    @Test
    fun `plugin requiring a newer android is not manageable`() {
        val plugin = merge(catalog = listOf(musicVault.copy(minAndroidSdk = 99)))
            .plugins
            .single()

        assertEquals(PluginAvailability.NEEDS_APP_UPDATE, plugin.availability)
    }

    @Test
    fun `discovered plugin outside the catalog is listed and enableable`() {
        val discovered = InstalledPlugin(
            packageName = "com.example.plugin",
            label = "Example Plugin",
            versionName = "1.0",
            versionCode = 1,
            endpoints = listOf(
                PluginEndpoint(
                    protocol = PluginProtocol.MUSIC_VAULT,
                    serviceClassName = "com.example.plugin.Service",
                    entryPoint = PluginEntryPoint.EXTENSION
                )
            )
        )

        val plugin = merge(
            catalog = emptyList(),
            installed = listOf(discovered),
            enabledIds = setOf("musicvault")
        ).plugins.single()

        assertFalse(plugin.inCatalog)
        assertTrue(plugin.enabled)
        assertTrue(plugin.manageable)
        // Senza catalogo la chiave di abilitazione è l'id del protocollo,
        // la stessa usata dalle feature dell'app.
        assertEquals("musicvault", plugin.id)
        assertEquals("com.example.plugin", plugin.packageName)
    }

    @Test
    fun `release and debug installed without catalog produce a single card`() {
        val release = installedMusicVault(versionCode = 3)
        val debug = installedMusicVault(versionCode = 4)
            .copy(packageName = "com.musicvault.app.debug")

        val plugin = merge(
            catalog = emptyList(),
            installed = listOf(release, debug),
            enabledIds = setOf("musicvault")
        ).plugins.single()

        assertEquals("musicvault", plugin.id)
        assertEquals("com.musicvault.app", plugin.packageName)
        assertTrue(plugin.enabled)
    }

    @Test
    fun `meta id declared by the plugin wins over the protocol id`() {
        val discovered = InstalledPlugin(
            packageName = "com.example.other",
            label = "Other",
            versionName = "1.0",
            versionCode = 1,
            endpoints = listOf(
                PluginEndpoint(
                    protocol = PluginProtocol.MAINTENANCE,
                    serviceClassName = "com.example.other.Service",
                    entryPoint = PluginEntryPoint.EXTENSION
                )
            ),
            metaId = "other-maintenance"
        )

        val plugin = merge(
            catalog = emptyList(),
            installed = listOf(discovered),
            protocols = setOf(PluginProtocol.MAINTENANCE),
            enabledIds = setOf("other-maintenance")
        ).plugins.single()

        assertEquals("other-maintenance", plugin.id)
        assertTrue(plugin.enabled)
    }

    @Test
    fun `installed plugins are listed before catalog only entries`() {
        val second = musicVault.copy(
            id = "alpha",
            name = "Alpha",
            packageName = "com.example.alpha",
            protocol = "maintenance"
        )

        val result = merge(
            catalog = listOf(musicVault, second),
            installed = listOf(installedMusicVault()),
            protocols = setOf(PluginProtocol.MUSIC_VAULT, PluginProtocol.MAINTENANCE)
        )

        assertEquals(listOf("musicvault", "alpha"), result.plugins.map { it.id })
    }

    @Test
    fun `debug variant of a catalog plugin is merged into a single card`() {
        val debug = installedMusicVault(versionCode = 4)
            .copy(packageName = "com.musicvault.app.debug")

        val plugin = merge(installed = listOf(debug), enabledIds = setOf("musicvault"))
            .plugins
            .single()

        assertTrue(plugin.installed)
        assertEquals("musicvault", plugin.id)
        assertEquals("com.musicvault.app.debug", plugin.packageName)
        assertEquals("com.musicvault.app", plugin.catalogPackageName)
    }

    @Test
    fun `release and debug installed together still produce one card`() {
        val release = installedMusicVault(versionCode = 3)
        val debug = installedMusicVault(versionCode = 4)
            .copy(packageName = "com.musicvault.app.debug")

        val plugin = merge(installed = listOf(release, debug))
            .plugins
            .single()

        // Il match esatto ha priorità sulla variante.
        assertEquals("com.musicvault.app", plugin.packageName)
    }

    @Test
    fun `package sharing the prefix is not treated as a variant`() {
        val lookalike = InstalledPlugin(
            packageName = "com.musicvault.application",
            label = "Music Vault Lookalike",
            versionName = "1.0",
            versionCode = 1,
            endpoints = listOf(
                PluginEndpoint(
                    protocol = PluginProtocol.MUSIC_VAULT,
                    serviceClassName = "com.musicvault.application.Service",
                    entryPoint = PluginEntryPoint.LEGACY_MUSICVAULT
                )
            )
        )

        val result = merge(installed = listOf(lookalike))

        // Stesso protocollo => stessa identità: vince la voce installata,
        // che mantiene il proprio package (non viene fusa con la variante).
        val plugin = result.plugins.single()
        assertEquals("com.musicvault.application", plugin.packageName)
        assertFalse(plugin.inCatalog)
    }
}
