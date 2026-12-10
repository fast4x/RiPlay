package it.fast4x.riplay.plugins

import it.fast4x.riplay.plugins.model.InstalledPlugin
import it.fast4x.riplay.plugins.model.PluginAvailability
import it.fast4x.riplay.plugins.model.PluginManifest
import it.fast4x.riplay.plugins.model.PluginMergeResult
import it.fast4x.riplay.plugins.model.PluginUiModel
import java.util.Locale

/**
 * Unisce le tre fonti (catalogo, package installati, preferenze) in una vista
 * unica per la UI. Funzione pura: nessuna dipendenza Android, testabile su JVM.
 */
object PluginMerger {

    fun merge(
        catalog: List<PluginManifest>,
        installed: List<InstalledPlugin>,
        enabledIds: Set<String>,
        availableProtocols: Set<PluginProtocol>,
        appVersionCode: Int,
        androidSdk: Int
    ): PluginMergeResult {
        val collapsedInstalled = collapseVariants(installed)
        val installedByPackage = collapsedInstalled.associateBy { it.packageName.lowercase(Locale.ROOT) }
        val uniqueCatalog = catalog
            .distinctBy { it.id }
            .distinctBy { it.packageName.lowercase(Locale.ROOT) }
        val catalogPackages = uniqueCatalog
            .map { it.packageName.lowercase(Locale.ROOT) }
            .toSet()

        val merged = mutableListOf<PluginUiModel>()
        val consumedPackages = mutableSetOf<String>()
        var hiddenCount = 0

        // 1) Catalogo: decide cosa esiste, la versione disponibile e se è
        //    gestibile da questa build.
        for (manifest in uniqueCatalog) {
            val availability = availabilityOf(
                manifest = manifest,
                availableProtocols = availableProtocols,
                appVersionCode = appVersionCode,
                androidSdk = androidSdk
            )
            if (availability == PluginAvailability.UNAVAILABLE_IN_BUILD) {
                // Requisito: in FOSS MusicVault non deve nemmeno comparire.
                hiddenCount++
                continue
            }

            // Match esatto, altrimenti variante dello stesso plugin (es. build
            // debug con suffisso `.debug`). Le varianti vengono consumate anche
            // quando il match esatto esiste, così non compaiono come doppioni.
            val variants = collapsedInstalled.filter {
                it.matchesCatalogPackage(manifest.packageName, catalogPackages)
            }
            val installedPlugin = installedByPackage[manifest.packageName.lowercase(Locale.ROOT)]
                ?: variants.maxByOrNull { it.versionCode }
            variants.forEach { consumedPackages += it.packageName.lowercase(Locale.ROOT) }
            installedPlugin?.let { consumedPackages += it.packageName.lowercase(Locale.ROOT) }

            merged += toUiModel(manifest, installedPlugin, enabledIds, availability)
        }

        // 2) Plugin installati ma non in catalogo: restano gestibili (senza
        //    informazioni di aggiornamento), purché il protocollo sia supportato.
        for (plugin in collapsedInstalled) {
            if (plugin.packageName.lowercase(Locale.ROOT) in consumedPackages) continue
            if (plugin.endpoints.none { it.protocol in availableProtocols }) {
                hiddenCount++
                continue
            }
            merged += discoveredOnlyModel(plugin, enabledIds)
        }

        val sorted = merged
            .distinctByIdentity()
            .sortedWith(
                compareByDescending<PluginUiModel> { it.installed }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )
        return PluginMergeResult(plugins = sorted, hiddenCount = hiddenCount)
    }

    /**
     * Un plugin installato appartiene a una voce di catalogo se il package
     * coincide oppure se è una variante dello stesso package (`base.<suffix>`,
     * convenzione Android per le build di debug).
     *
     * La variante non viene mai usata se il suo package è a sua volta una voce
     * di catalogo: evita di "rubare" un plugin diverso che condivide il prefisso.
     */
    private fun InstalledPlugin.matchesCatalogPackage(
        catalogPackage: String,
        catalogPackages: Set<String>
    ): Boolean {
        val installedPackage = packageName.lowercase(Locale.ROOT)
        val base = catalogPackage.lowercase(Locale.ROOT)
        if (installedPackage == base) return true
        return installedPackage !in catalogPackages && installedPackage.startsWith("$base.")
    }

    private fun availabilityOf(
        manifest: PluginManifest,
        availableProtocols: Set<PluginProtocol>,
        appVersionCode: Int,
        androidSdk: Int
    ): PluginAvailability {
        val protocol = PluginProtocol.fromId(manifest.protocol)
            ?: return PluginAvailability.UNKNOWN_PROTOCOL
        return when {
            protocol !in availableProtocols -> PluginAvailability.UNAVAILABLE_IN_BUILD
            manifest.minRiPlayVersionCode > appVersionCode -> PluginAvailability.NEEDS_APP_UPDATE
            manifest.minAndroidSdk > androidSdk -> PluginAvailability.NEEDS_APP_UPDATE
            else -> PluginAvailability.AVAILABLE
        }
    }

    private fun toUiModel(
        manifest: PluginManifest,
        installed: InstalledPlugin?,
        enabledIds: Set<String>,
        availability: PluginAvailability
    ): PluginUiModel {
        val installedVersionCode = installed?.versionCode
        val updateAvailable = installed != null &&
            manifest.versionCode != null &&
            installedVersionCode != null &&
            manifest.versionCode > installedVersionCode

        return PluginUiModel(
            id = manifest.id,
            name = manifest.name,
            author = manifest.author,
            authorUrl = manifest.authorUrl,
            description = manifest.description,
            protocolId = manifest.protocol,
            protocol = PluginProtocol.fromId(manifest.protocol),
            packageName = installed?.packageName ?: manifest.packageName,
            catalogPackageName = manifest.packageName,
            repoUrl = manifest.repoUrl.takeIf { it.isNotBlank() },
            iconUrl = manifest.iconUrl,
            catalogVersion = manifest.version,
            catalogVersionCode = manifest.versionCode,
            apkUrl = manifest.apk?.url,
            apkSha256 = manifest.apk?.sha256,
            apkSizeBytes = manifest.apk?.sizeBytes,
            installedVersionName = installed?.versionName,
            installedVersionCode = installedVersionCode,
            installed = installed != null,
            enabled = installed != null && manifest.id in enabledIds,
            updateAvailable = updateAvailable,
            availability = availability,
            inCatalog = true,
            endpoints = installed?.endpoints.orEmpty()
        )
    }

    private fun discoveredOnlyModel(
        plugin: InstalledPlugin,
        enabledIds: Set<String>
    ): PluginUiModel {
        // Chiave di abilitazione = identità del plugin, non il package: così
        // "musicvault" resta la stessa chiave usata dalle feature dell'app e
        // release/debug non sono due plugin diversi.
        val id = plugin.managementId()

        return PluginUiModel(
            id = id,
            name = plugin.label,
            author = "",
            authorUrl = null,
            description = "",
            protocolId = plugin.protocols.joinToString(", ") { it.id },
            protocol = plugin.endpoints.firstOrNull()?.protocol,
            packageName = plugin.packageName,
            catalogPackageName = null,
            repoUrl = null,
            iconUrl = null,
            catalogVersion = null,
            catalogVersionCode = null,
            installedVersionName = plugin.versionName,
            installedVersionCode = plugin.versionCode,
            installed = true,
            enabled = id in enabledIds,
            updateAvailable = false,
            availability = PluginAvailability.AVAILABLE,
            inCatalog = false,
            endpoints = plugin.endpoints
        )
    }

    /**
     * Identità stabile di un plugin rilevato senza catalogo: meta-data se
     * dichiarata, altrimenti l'id del protocollo (la chiave usata dalle feature
     * dell'app, es. "musicvault"), altrimenti il package.
     */
    private fun InstalledPlugin.managementId(): String =
        metaId?.takeIf { it.isNotBlank() }
            ?: protocols.singleOrNull()?.id
            ?: packageName

    /**
     * release e debug dello stesso plugin sono due package ma un solo prodotto:
     * se `base.suffisso`, stessa label e almeno un protocollo in comune,
     * teniamo la voce con il package più corto (la "base").
     */
    private fun collapseVariants(installed: List<InstalledPlugin>): List<InstalledPlugin> {
        if (installed.size < 2) return installed

        val consumed = mutableSetOf<String>()
        val result = mutableListOf<InstalledPlugin>()

        for (plugin in installed.sortedBy { it.packageName.length }) {
            val key = plugin.packageName.lowercase(Locale.ROOT)
            if (key in consumed) continue
            consumed += key

            for (other in installed) {
                val otherKey = other.packageName.lowercase(Locale.ROOT)
                if (otherKey in consumed) continue
                val sameProtocol = other.protocols.any { it in plugin.protocols }
                val sameLabel = other.label.trim().equals(plugin.label.trim(), ignoreCase = true)
                if (sameProtocol && sameLabel && otherKey.startsWith("$key.")) {
                    consumed += otherKey
                }
            }
            result += plugin
        }
        return result
    }

    /**
     * Una card per identità: se due voci confluiscono sullo stesso id (catalogo
     * assente e due implementazioni dello stesso protocollo), vince il match
     * esatto col catalogo, poi la voce installata.
     */
    private fun List<PluginUiModel>.distinctByIdentity(): List<PluginUiModel> =
        groupBy { it.id }.values.map { candidates ->
            candidates.firstOrNull { it.installed && it.catalogPackageName == it.packageName }
                ?: candidates.firstOrNull { it.installed }
                ?: candidates.first()
        }
}
