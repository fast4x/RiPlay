package it.fast4x.riplay.plugins

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import it.fast4x.riplay.plugins.model.PluginUiModel
import it.fast4x.riplay.utils.CustomHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.File
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/** Esito di un tentativo di installazione. */
sealed interface PluginInstallResult {
    /** Installer di sistema aperto: l'esito reale si conosce solo al ritorno in app. */
    data class InstallerOpened(val file: File) : PluginInstallResult

    /** Manca il permesso "installa app sconosciute": impostazioni aperte. */
    data object UnknownSourcesRequired : PluginInstallResult

    data class Failed(val reason: String) : PluginInstallResult
}

/**
 * Download e installazione/rimozione degli APK dei plugin.
 *
 * Regole non negoziabili:
 *  - solo `full` installa (policy): in FOSS il pulsante diventa "Ottieni";
 *  - URL validato (https + host ammesso + `.apk`) e **checksum obbligatorio**;
 *  - l'installazione passa sempre dall'installer di sistema, mai silenziosa.
 */
class PluginInstaller(
    private val context: Context,
    private val policy: PluginManagementPolicy,
    private val client: OkHttpClient = CustomHttpClient.okHttpClient
) {

    suspend fun install(
        plugin: PluginUiModel,
        onProgress: (Float?) -> Unit = {}
    ): PluginInstallResult = withContext(Dispatchers.IO) {
        if (!policy.canInstallAndUpdate) {
            return@withContext PluginInstallResult.Failed(
                "Installing plugins is not supported in this build"
            )
        }

        val url = PluginApkResolver.resolveUrl(plugin.apkUrl, plugin.catalogVersion)
            ?: return@withContext PluginInstallResult.Failed("No valid APK URL")

        val expectedSha = plugin.apkSha256
        if (expectedSha.isNullOrBlank()) {
            return@withContext PluginInstallResult.Failed("Missing APK checksum")
        }

        if (!canRequestPackageInstalls()) {
            openUnknownSourcesSettings()
            return@withContext PluginInstallResult.UnknownSourcesRequired
        }

        val target = apkFile(plugin)
        try {
            download(url, target, expectedSha, onProgress)
            openInstaller(target)
        } catch (e: Exception) {
            Timber.e(e, "PluginInstaller: install ${plugin.id} failed")
            runCatching { target.delete() }
            PluginInstallResult.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    fun uninstall(plugin: PluginUiModel): Boolean {
        if (!policy.canUninstall) return false
        val packageName = plugin.packageName ?: return false

        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            Timber.e(it, "PluginInstaller: cannot uninstall $packageName")
            false
        }
    }

    fun openUnknownSourcesSettings(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false

        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            Timber.e(it, "PluginInstaller: cannot open unknown sources settings")
            false
        }
    }

    private suspend fun download(
        url: String,
        target: File,
        expectedSha: String,
        onProgress: (Float?) -> Unit
    ) {
        val digest = MessageDigest.getInstance("SHA-256")
        var written = 0L
        var lastPercent = -1

        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException(
                    "HTTP ${response.code} from ${response.request.url.host}"
                )
            }

            val body = response.body
            val total = body.contentLength().takeIf { it > 0 }

            body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break

                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        written += read

                        if (total != null) {
                            val percent = ((written * 100) / total).toInt()
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent / 100f)
                            }
                        }
                    }
                }
            }
        }

        val computed = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        if (!PluginApkResolver.sha256Matches(expectedSha, computed)) {
            throw IllegalStateException("APK checksum mismatch")
        }
        onProgress(1f)
    }

    private fun apkFile(plugin: PluginUiModel): File {
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: context.cacheDir
        val dir = baseDir.resolve("plugins").apply { mkdirs() }
        return dir.resolve(PluginApkResolver.fileName(plugin.id, plugin.catalogVersion))
    }

    private fun canRequestPackageInstalls(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        return context.packageManager.canRequestPackageInstalls()
    }

    private fun openInstaller(file: File): PluginInstallResult {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return runCatching {
            context.startActivity(intent)
            PluginInstallResult.InstallerOpened(file)
        }.getOrElse {
            Timber.e(it, "PluginInstaller: cannot open the system installer")
            PluginInstallResult.Failed(it.message ?: "Cannot open the system installer")
        }
    }
}
