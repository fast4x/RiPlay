package it.fast4x.riplay.plugins

import it.fast4x.riplay.plugins.model.PluginCatalogResponse
import it.fast4x.riplay.utils.JsonManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PluginCatalogTest {

    private val catalogJson = """
        {
          "schemaVersion": 1,
          "generatedAt": "2026-12-10T00:00:00Z",
          "plugins": [
            {
              "schemaVersion": 1,
              "id": "musicvault",
              "name": "Music Vault",
              "author": "fast4x",
              "author_url": "https://github.com/fast4x",
              "description": "Local vault",
              "protocol": "musicvault",
              "protocolVersion": 1,
              "package": "com.musicvault.app",
              "minAndroidSdk": 24,
              "version": "0.0.3",
              "versionCode": 3,
              "repo_url": "https://github.com/fast4x/MusicVault",
              "apk": {
                "url": "https://github.com/fast4x/MusicVault/releases/download/v{version}/MusicVault.apk",
                "sha256": "sha256:401b3bad02c74140691dab16752cd0a3c7413fe0739d32dbf7699caeb54d4083",
                "sizeBytes": 53137240
              },
              "tags": ["download", "offline"],
              "some_future_field": true
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `decodes snake case manifest fields`() {
        val response = JsonManager.decodeFromString<PluginCatalogResponse>(catalogJson)
        response.requireSupportedSchema()

        val plugin = response.plugins.single()
        assertEquals("musicvault", plugin.id)
        assertEquals("com.musicvault.app", plugin.packageName)
        assertEquals("https://github.com/fast4x", plugin.authorUrl)
        assertEquals("https://github.com/fast4x/MusicVault", plugin.repoUrl)
        assertEquals(3L, plugin.versionCode)
        assertEquals(24, plugin.minAndroidSdk)
        assertEquals(53137240L, plugin.apk?.sizeBytes)
        assertTrue(plugin.apk?.url?.contains("{version}") == true)
    }

    @Test
    fun `unknown fields do not break decoding`() {
        val response = JsonManager.decodeFromString<PluginCatalogResponse>(catalogJson)
        assertEquals(1, response.plugins.size)
    }

    @Test
    fun `newer schema version is rejected`() {
        val response = JsonManager.decodeFromString<PluginCatalogResponse>(
            """{"schemaVersion":2,"plugins":[]}"""
        )

        assertFailsWith<IllegalArgumentException> { response.requireSupportedSchema() }
    }

    @Test
    fun `missing schema version is accepted`() {
        val response = JsonManager.decodeFromString<PluginCatalogResponse>(
            """{"plugins":[]}"""
        )

        response.requireSupportedSchema()
        assertTrue(response.plugins.isEmpty())
    }
}
