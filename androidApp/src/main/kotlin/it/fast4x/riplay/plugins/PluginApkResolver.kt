package it.fast4x.riplay.plugins

import java.net.URI
import java.util.Locale

/**
 * Regole pure (niente Android) per risolvere e validare l'APK di un plugin.
 * Duplicano volutamente i controlli di `tools/validate_plugins.py` lato app:
 * il catalogo è remoto, quindi non ci si fida di ciò che dichiara.
 */
object PluginApkResolver {

    private val allowedHosts = setOf(
        "github.com",
        "objects.githubusercontent.com",
        "fast4x.github.io",
        "raw.githubusercontent.com"
    )

    /**
     * Risolve `apk.url` sostituendo `{version}` e verifica https, host ammesso
     * ed estensione `.apk`. Ritorna null se non è installabile in sicurezza.
     */
    fun resolveUrl(urlTemplate: String?, version: String?): String? {
        if (urlTemplate.isNullOrBlank()) return null

        val resolved = if (urlTemplate.contains("{version}")) {
            val safeVersion = version?.takeIf { it.isNotBlank() } ?: return null
            urlTemplate.replace("{version}", safeVersion)
        } else {
            urlTemplate
        }

        val uri = runCatching { URI(resolved) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null

        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        if (host !in allowedHosts) return null

        if (!uri.path.orEmpty().lowercase(Locale.ROOT).endsWith(".apk")) return null

        return resolved
    }

    /** Confronto del checksum dichiarato (`sha256:...`) con quello calcolato. */
    fun sha256Matches(expected: String?, computedHex: String): Boolean {
        val expectedHex = expected
            ?.removePrefix("sha256:")
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?: return false
        if (expectedHex.length != 64) return false
        return expectedHex == computedHex.lowercase(Locale.ROOT)
    }

    /** Nome file locale, sanificato. */
    fun fileName(pluginId: String, version: String?): String {
        val raw = "$pluginId-${version ?: "latest"}.apk"
        return raw.replace(Regex("[^A-Za-z0-9._-]"), "_")
    }
}
