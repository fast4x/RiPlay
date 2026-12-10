package it.fast4x.riplay.plugins

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PluginApkResolverTest {

    @Test
    fun `resolves the version placeholder`() {
        val url = PluginApkResolver.resolveUrl(
            "https://github.com/fast4x/MusicVault/releases/download/v{version}/MusicVault.apk",
            "0.0.3"
        )

        assertEquals(
            "https://github.com/fast4x/MusicVault/releases/download/v0.0.3/MusicVault.apk",
            url
        )
    }

    @Test
    fun `placeholder without a version is rejected`() {
        assertNull(
            PluginApkResolver.resolveUrl(
                "https://github.com/a/b/releases/download/v{version}/x.apk",
                null
            )
        )
        assertNull(
            PluginApkResolver.resolveUrl(
                "https://github.com/a/b/releases/download/v{version}/x.apk",
                ""
            )
        )
    }

    @Test
    fun `non https or unknown host is rejected`() {
        assertNull(PluginApkResolver.resolveUrl("http://github.com/a/b/x.apk", "1"))
        assertNull(PluginApkResolver.resolveUrl("https://evil.example.com/x.apk", "1"))
    }

    @Test
    fun `non apk url is rejected`() {
        assertNull(PluginApkResolver.resolveUrl("https://github.com/a/b/readme.txt", "1"))
    }

    @Test
    fun `sha256 comparison is case insensitive and needs a full hash`() {
        val hash = "401b3bad02c74140691dab16752cd0a3c7413fe0739d32dbf7699caeb54d4083"

        assertTrue(PluginApkResolver.sha256Matches("sha256:$hash", hash.uppercase()))
        assertFalse(PluginApkResolver.sha256Matches("sha256:$hash", "00".repeat(32)))
        assertFalse(PluginApkResolver.sha256Matches(null, hash))
        assertFalse(PluginApkResolver.sha256Matches("sha256:abc", hash))
    }

    @Test
    fun `file name is sanitized`() {
        assertEquals("musicvault-0.0.3.apk", PluginApkResolver.fileName("musicvault", "0.0.3"))
        assertEquals("a_b-latest.apk", PluginApkResolver.fileName("a/b", null))
    }
}
