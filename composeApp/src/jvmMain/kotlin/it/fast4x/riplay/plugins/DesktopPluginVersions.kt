package it.fast4x.riplay.plugins

/**
 * Confronto versioni dei plugin desktop (parita' con PluginMerger Android).
 *
 * Usa `versionCode` quando presente su entrambi i manifest; se manca ripiega
 * sulla versione semantica (`0.0.5` > `0.0.4`, con padding a destra).
 */
object DesktopPluginVersions {

    fun isUpdateAvailable(
        installed: DesktopPluginManifest,
        candidate: DesktopPluginManifest
    ): Boolean {
        val installedCode = installed.versionCode
        val candidateCode = candidate.versionCode
        if (installedCode != null && candidateCode != null) {
            return candidateCode > installedCode
        }
        val installedParts = parseVersion(installed.version) ?: return false
        val candidateParts = parseVersion(candidate.version) ?: return false
        return compareParts(candidateParts, installedParts) > 0
    }

    private fun parseVersion(raw: String?): List<Long>? {
        val clean = raw?.trim().orEmpty()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
        if (clean.isEmpty()) return null
        val parts = clean.split('.').map { part ->
            part.trim().toLongOrNull() ?: return null
        }
        return parts.takeIf { it.isNotEmpty() }
    }

    private fun compareParts(candidate: List<Long>, installed: List<Long>): Int {
        val size = maxOf(candidate.size, installed.size)
        for (i in 0 until size) {
            val a = candidate.getOrElse(i) { 0L }
            val b = installed.getOrElse(i) { 0L }
            if (a != b) return a.compareTo(b)
        }
        return 0
    }
}
