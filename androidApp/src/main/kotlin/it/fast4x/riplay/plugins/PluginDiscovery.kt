package it.fast4x.riplay.plugins

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.os.SystemClock
import it.fast4x.riplay.plugins.model.InstalledPlugin
import it.fast4x.riplay.plugins.model.PluginEndpoint
import it.fast4x.riplay.plugins.model.PluginEntryPoint
import timber.log.Timber

/**
 * Scoperta dei plugin installati sul dispositivo.
 *
 * L'implementazione è unica (nessun flavor check): cosa cercare dipende da
 * [availablePluginProtocols], dichiarato nei source set di flavor. In FOSS,
 * senza `musicvault`, l'action legacy di MusicVault non viene nemmeno interrogata.
 */
interface PluginDiscovery {

    /** Plugin installati compatibili con questa build. */
    fun scan(context: Context, force: Boolean = false): List<InstalledPlugin>

    /** Invalida la cache (dopo install/update/uninstall). */
    fun invalidate()

    /** Apre l'app del plugin, se ha una activity di lancio. */
    fun openPluginApp(context: Context, packageName: String): Boolean
}

object DefaultPluginDiscovery : PluginDiscovery {

    /** Cache breve: la scan viene chiamata anche da composable "caldi". */
    private const val CACHE_TTL_MS = 5_000L

    @Volatile
    private var cache: Pair<Long, List<InstalledPlugin>>? = null

    override fun scan(context: Context, force: Boolean): List<InstalledPlugin> {
        val now = SystemClock.elapsedRealtime()
        if (!force) {
            cache?.let { (timestamp, value) ->
                if (now - timestamp < CACHE_TTL_MS) return value
            }
        }

        val plugins = runCatching { discover(context.applicationContext) }
            .onFailure { Timber.e(it, "PluginDiscovery: scan failed") }
            .getOrDefault(emptyList())

        cache = now to plugins
        return plugins
    }

    override fun invalidate() {
        cache = null
    }

    override fun openPluginApp(context: Context, packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return false
        return runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrElse {
            Timber.e(it, "PluginDiscovery: cannot open $packageName")
            false
        }
    }

    private fun discover(context: Context): List<InstalledPlugin> {
        val pm = context.packageManager
        val endpointsByPackage = LinkedHashMap<String, MutableList<PluginEndpoint>>()
        val metaIdByPackage = mutableMapOf<String, String>()

        // 1) Entry point attuale: action unica, identità nei meta-data.
        for (info in queryServices(pm, PluginContract.ACTION_EXTENSION)) {
            val service = info.serviceInfo ?: continue
            val meta = service.metaData ?: continue
            val protocol = PluginProtocol.fromId(meta.getString(PluginContract.META_PROTOCOL))
                ?: continue
            if (protocol !in availablePluginProtocols) continue

            val protocolVersion = meta.getInt(PluginContract.META_PROTOCOL_VERSION, 0)
            if (protocolVersion !in protocol.supportedVersions) {
                Timber.w(
                    "PluginDiscovery: ${service.packageName} declares ${protocol.id} " +
                        "v$protocolVersion, supported ${protocol.supportedVersions}"
                )
                continue
            }

            meta.getString(PluginContract.META_ID)
                ?.takeIf { it.isNotBlank() }
                ?.let { metaIdByPackage.putIfAbsent(service.packageName, it) }

            endpointsByPackage
                .getOrPut(service.packageName) { mutableListOf() }
                .add(PluginEndpoint(protocol, service.name, PluginEntryPoint.EXTENSION))
        }

        // 2) Fallback legacy: solo per i protocolli che lo dichiarano.
        for (protocol in availablePluginProtocols.filter { it.legacyDiscoveryActions.isNotEmpty() }) {
            for (action in protocol.legacyDiscoveryActions) {
                for (info in queryServices(pm, action)) {
                    val service = info.serviceInfo ?: continue
                    val endpoints = endpointsByPackage
                        .getOrPut(service.packageName) { mutableListOf() }
                    if (endpoints.any { it.protocol == protocol }) continue
                    endpoints.add(
                        PluginEndpoint(protocol, service.name, PluginEntryPoint.LEGACY_MUSICVAULT)
                    )
                }
            }
        }

        val plugins = endpointsByPackage.mapNotNull { (packageName, endpoints) ->
            toInstalledPlugin(pm, packageName, endpoints, metaIdByPackage[packageName])
        }
        Timber.d("PluginDiscovery: ${plugins.map { "${it.packageName}${it.protocols}" }}")
        return plugins
    }

    @Suppress("DEPRECATION")
    private fun toInstalledPlugin(
        pm: PackageManager,
        packageName: String,
        endpoints: List<PluginEndpoint>,
        metaId: String?
    ): InstalledPlugin? {
        val info = try {
            packageInfo(pm, packageName)
        } catch (e: PackageManager.NameNotFoundException) {
            Timber.w("PluginDiscovery: package vanished: $packageName")
            return null
        } catch (e: Exception) {
            Timber.e(e, "PluginDiscovery: cannot read package $packageName")
            return null
        }

        val appInfo = info.applicationInfo ?: return null
        val label = runCatching { pm.getApplicationLabel(appInfo).toString() }
            .getOrNull()
            ?.takeUnless { it.isBlank() }
            ?: packageName

        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
            info.longVersionCode
        else
            info.versionCode.toLong()

        return InstalledPlugin(
            packageName = packageName,
            label = label,
            versionName = info.versionName,
            versionCode = versionCode,
            endpoints = endpoints.distinctBy { "${it.protocol.id}:${it.serviceClassName}" },
            metaId = metaId
        )
    }

    @Suppress("DEPRECATION")
    private fun packageInfo(pm: PackageManager, packageName: String): PackageInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        else
            pm.getPackageInfo(packageName, 0)

    @Suppress("DEPRECATION")
    private fun queryServices(pm: PackageManager, action: String): List<ResolveInfo> {
        val intent = Intent(action)
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                pm.queryIntentServices(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.GET_META_DATA.toLong())
                )
            else
                pm.queryIntentServices(intent, PackageManager.GET_META_DATA)
        } catch (e: Exception) {
            Timber.e(e, "PluginDiscovery: queryIntentServices($action) failed")
            emptyList()
        }
    }
}
