package it.fast4x.riplay.ui.pages

import it.fast4x.riplay.ui.components.DesktopTextButton

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.i18n.ds
import it.fast4x.riplay.musicvault.DesktopMusicVaultRepository
import it.fast4x.riplay.plugins.DesktopInstalledPlugin
import it.fast4x.riplay.plugins.DesktopPluginCatalog
import it.fast4x.riplay.plugins.DesktopPluginDiscovery
import it.fast4x.riplay.plugins.DesktopPluginInstaller
import it.fast4x.riplay.plugins.DesktopPluginArtifact
import it.fast4x.riplay.plugins.DesktopPluginManifest
import it.fast4x.riplay.plugins.DesktopPluginProtocols
import it.fast4x.riplay.plugins.DesktopPluginSettings
import it.fast4x.riplay.plugins.DesktopPluginVersions
import it.fast4x.riplay.ui.components.RiPlayAccent
import it.fast4x.riplay.ui.components.desktopListItemHover
import it.fast4x.riplay.ui.theme.RiPlayText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.swing.JFileChooser
import javax.swing.UIManager

/**
 * Tab PLUGIN delle impostazioni desktop: discovery/gestione dei plugin
 * sidecar in `~/.riplay/plugins`, installazione da cartella/ZIP o dal
 * catalogo remoto (HTTPS + allowlist + SHA-256), disinstallazione e
 * configurazione della cartella Music Vault.
 */
@Composable
internal fun PluginsTab() {
    val scope = rememberCoroutineScope()
    // Legge la revisione: ogni modifica alle preferenze ricompone la tab.
    val revision = DesktopPluginSettings.revision
    var plugins by remember { mutableStateOf<List<DesktopInstalledPlugin>>(emptyList()) }
    var catalog by remember { mutableStateOf<DesktopPluginCatalog.Snapshot?>(null) }
    var catalogLoading by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var statusOk by remember { mutableStateOf(false) }
    var confirmInstall by remember {
        mutableStateOf<Pair<DesktopPluginManifest, DesktopPluginArtifact>?>(null)
    }
    var confirmUpdate by remember { mutableStateOf(false) }
    var confirmError by remember { mutableStateOf<String?>(null) }

    suspend fun refresh(force: Boolean = true) {
        plugins = withContext(Dispatchers.IO) {
            DesktopPluginDiscovery.invalidate()
            DesktopPluginDiscovery.scan(force = force)
        }
    }

    LaunchedEffect(revision) { refresh() }

    // Carica il catalogo (con cache/TTL) al primo ingresso nella tab.
    LaunchedEffect(Unit) {
        if (catalog == null) {
            catalogLoading = true
            catalog = withContext(Dispatchers.IO) { DesktopPluginCatalog.load(force = false) }
            catalogLoading = false
        }
    }

    fun report(ok: Boolean, message: String) {
        statusOk = ok
        status = message
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = ds("settings.plugins.info"),
            color = RiPlayText.copy(alpha = 0.6f),
            fontSize = 13.sp,
            lineHeight = 19.sp
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionButton(
                label = ds("settings.plugins.install_folder"),
                enabled = !busy,
                primary = true
            ) {
                scope.launch {
                    val dir = withContext(Dispatchers.Main) { chooseDirectory(ds("settings.plugins.install_folder")) }
                        ?: return@launch
                    busy = true
                    status = null
                    val result = withContext(Dispatchers.IO) {
                        DesktopPluginInstaller.installFromDirectory(dir)
                    }
                    result.fold(
                        onSuccess = { id ->
                            report(true, ds("settings.plugins.installed_ok", "id" to id))
                            refresh()
                        },
                        onFailure = { e ->
                            report(false, ds("settings.plugins.operation_failed", "error" to (e.message ?: e.javaClass.simpleName)))
                        }
                    )
                    busy = false
                }
            }
            ActionButton(
                label = ds("settings.plugins.install_zip"),
                enabled = !busy,
                primary = false
            ) {
                scope.launch {
                    val file = withContext(Dispatchers.Main) {
                        chooseFile(ds("settings.plugins.install_zip"), listOf("zip"))
                    } ?: return@launch
                    busy = true
                    status = null
                    val result = withContext(Dispatchers.IO) {
                        DesktopPluginInstaller.installFromZip(file)
                    }
                    result.fold(
                        onSuccess = { id ->
                            report(true, ds("settings.plugins.installed_ok", "id" to id))
                            refresh()
                        },
                        onFailure = { e ->
                            report(false, ds("settings.plugins.operation_failed", "error" to (e.message ?: e.javaClass.simpleName)))
                        }
                    )
                    busy = false
                }
            }
        }

        status?.let {
            Text(
                text = it,
                color = if (statusOk) RiPlayAccent else Color(0xFFFFC107),
                fontSize = 12.sp
            )
        }

        SectionTitle(ds("settings.plugins.installed_title"))
        if (plugins.isEmpty()) {
            Text(
                text = ds("settings.plugins.none"),
                color = RiPlayText.copy(alpha = 0.55f),
                fontSize = 12.sp
            )
        } else {
            plugins.forEach { plugin ->
                // Aggiornamento dal catalogo: stessa logica Android
                // (versione catalogo > versione installata).
                val availableUpdate: Pair<DesktopPluginManifest, DesktopPluginArtifact>? =
                    catalog?.plugins?.firstOrNull { it.id == plugin.id }?.let { candidate ->
                        val artifact = DesktopPluginCatalog.artifactFor(candidate)
                        if (artifact != null && DesktopPluginVersions.isUpdateAvailable(plugin.manifest, candidate)) {
                            candidate to artifact
                        } else null
                    }
                InstalledPluginCard(
                    plugin = plugin,
                    busy = busy,
                    availableUpdate = availableUpdate,
                    onUpdate = { candidate, artifact ->
                        confirmError = null
                        confirmUpdate = true
                        confirmInstall = candidate to artifact
                    },
                    onToggle = { enabled ->
                        DesktopPluginSettings.setEnabled(plugin.id, enabled)
                    },
                    onUninstall = {
                        scope.launch {
                            busy = true
                            status = null
                            val result = withContext(Dispatchers.IO) {
                                DesktopPluginInstaller.uninstall(plugin.id)
                            }
                            result.fold(
                                onSuccess = {
                                    DesktopPluginSettings.setEnabled(plugin.id, true)
                                    report(true, ds("settings.plugins.removed_ok", "id" to plugin.id))
                                    refresh()
                                },
                                onFailure = { e ->
                                    report(false, ds("settings.plugins.operation_failed", "error" to (e.message ?: e.javaClass.simpleName)))
                                }
                            )
                            busy = false
                        }
                    }
                )
            }
        }

        Text(
            text = ds("settings.plugins.safety_note"),
            color = RiPlayText.copy(alpha = 0.4f),
            fontSize = 11.sp,
            lineHeight = 16.sp
        )

        SectionTitle(ds("settings.plugins.catalog_title"))
        ActionButton(
            label = if (catalogLoading) ds("settings.plugins.catalog_loading")
            else ds("settings.plugins.catalog_refresh"),
            enabled = !catalogLoading && !busy,
            primary = false
        ) {
            scope.launch {
                catalogLoading = true
                status = null
                catalog = withContext(Dispatchers.IO) { DesktopPluginCatalog.load(force = true) }
                catalogLoading = false
            }
        }

        catalog?.let { snapshot ->
            snapshot.error?.let { error ->
                Text(
                    text = ds("settings.plugins.catalog_error", "error" to error),
                    color = Color(0xFFFFC107),
                    fontSize = 12.sp
                )
            }
            val installedIds = plugins.map { it.id }.toSet()
            val available = snapshot.plugins.filterNot { it.id in installedIds }
            if (snapshot.plugins.isEmpty()) {
                Text(
                    text = ds("settings.plugins.catalog_empty"),
                    color = RiPlayText.copy(alpha = 0.55f),
                    fontSize = 12.sp
                )
            } else if (available.isEmpty()) {
                Text(
                    text = ds("settings.plugins.catalog_all_installed"),
                    color = RiPlayText.copy(alpha = 0.55f),
                    fontSize = 12.sp
                )
            } else {
                available.forEach { manifest ->
                    CatalogPluginCard(
                        manifest = manifest,
                        platformKey = DesktopPluginCatalog.currentPlatformKey(),
                        busy = busy,
                        onInstall = { artifact ->
                            // Consenso esplicito: l'installazione remota parte
                            // solo dopo la conferma nel dialogo con URL/SHA.
                            confirmError = null
                            confirmUpdate = false
                            confirmInstall = manifest to artifact
                        }
                    )
                }
            }
        }

    }

    confirmInstall?.let { (manifest, artifact) ->
        val resolvedUrl = runCatching {
            DesktopPluginInstaller.resolveArtifactUrl(manifest, artifact)
        }.getOrDefault(artifact.url)
        AlertDialog(
            onDismissRequest = {
                if (!busy) {
                    confirmInstall = null
                    confirmError = null
                    confirmUpdate = false
                }
            },
            title = {
                Text(
                    ds(
                        if (confirmUpdate) "settings.plugins.update_confirm_title"
                        else "settings.plugins.confirm_title"
                    )
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = manifest.name.ifBlank { manifest.id },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (manifest.author.isNotBlank()) {
                        Text(ds("settings.plugins.author", "author" to manifest.author), fontSize = 12.sp)
                    }
                    if (manifest.repoUrl.isNotBlank()) {
                        Text(ds("settings.plugins.repo", "url" to manifest.repoUrl), fontSize = 12.sp)
                    }
                    Text(ds("settings.plugins.confirm_url", "url" to resolvedUrl), fontSize = 11.sp)
                    Text(
                        ds("settings.plugins.confirm_sha", "sha" to (artifact.sha256 ?: "?")),
                        fontSize = 11.sp
                    )
                    artifact.sizeBytes?.let {
                        Text(ds("settings.plugins.confirm_size", "size" to it.toString()), fontSize = 11.sp)
                    }
                    Text(
                        ds("settings.plugins.confirm_note"),
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                    confirmError?.let { error ->
                        Text(
                            text = error,
                            color = Color(0xFFFFC107),
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            },
            confirmButton = {
                DesktopTextButton(
                    enabled = !busy,
                    onClick = {
                        val wasUpdate = confirmUpdate
                        scope.launch {
                            busy = true
                            status = null
                            confirmError = null
                            val result = withContext(Dispatchers.IO) {
                                DesktopPluginInstaller.installFromArtifact(manifest, artifact)
                            }
                            result.fold(
                                onSuccess = { id ->
                                    report(
                                        true,
                                        ds(
                                            if (wasUpdate) "settings.plugins.updated_ok"
                                            else "settings.plugins.installed_ok",
                                            "id" to id
                                        )
                                    )
                                    confirmError = null
                                    confirmInstall = null
                                    confirmUpdate = false
                                    refresh()
                                },
                                onFailure = { e ->
                                    // Il dialogo resta aperto mostrando l'errore
                                    // (es. SHA-256 non corrispondente) cosi'
                                    // il fallimento e' sempre visibile.
                                    val message = ds(
                                        "settings.plugins.operation_failed",
                                        "error" to (e.message ?: e.javaClass.simpleName)
                                    )
                                    report(false, message)
                                    confirmError = message
                                }
                            )
                            busy = false
                        }
                    }
                ) {
                    Text(
                        ds(
                            if (confirmUpdate) "settings.plugins.update"
                            else "settings.plugins.confirm_install"
                        )
                    )
                }
            },
            dismissButton = {
                DesktopTextButton(
                    enabled = !busy,
                    onClick = {
                        confirmInstall = null
                        confirmError = null
                        confirmUpdate = false
                    }
                ) {
                    Text(ds("settings.plugins.cancel"))
                }
            }
        )
    }
}

@Composable
private fun InstalledPluginCard(
    plugin: DesktopInstalledPlugin,
    busy: Boolean,
    availableUpdate: Pair<DesktopPluginManifest, DesktopPluginArtifact>?,
    onUpdate: (DesktopPluginManifest, DesktopPluginArtifact) -> Unit,
    onToggle: (Boolean) -> Unit,
    onUninstall: () -> Unit
) {
    val manifest = plugin.manifest
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(RiPlayText.copy(alpha = 0.06f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = manifest.name.ifBlank { manifest.id },
                    color = RiPlayText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = manifest.id,
                    color = RiPlayText.copy(alpha = 0.45f),
                    fontSize = 11.sp
                )
            }
            val enabled = DesktopPluginSettings.revision.let { DesktopPluginSettings.isEnabled(plugin.id) }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = RiPlayAccent,
                    checkedThumbColor = Color(0xFF0B0B10),
                    uncheckedTrackColor = RiPlayText.copy(alpha = 0.12f),
                    uncheckedThumbColor = RiPlayText.copy(alpha = 0.75f),
                    uncheckedBorderColor = RiPlayText.copy(alpha = 0.18f)
                )
            )
        }
        Text(
            text = ds("settings.plugins.enabled"),
            color = RiPlayText.copy(alpha = 0.45f),
            fontSize = 11.sp
        )
        Text(
            text = if (plugin.runnable) ds("settings.plugins.runnable")
            else ds("settings.plugins.not_runnable", "reason" to (plugin.error ?: "unknown")),
            color = if (plugin.runnable) RiPlayAccent else Color(0xFFFFC107),
            fontSize = 11.sp
        )
        Text(
            text = ds("settings.plugins.version", "version" to (manifest.version ?: "?")),
            color = RiPlayText.copy(alpha = 0.55f),
            fontSize = 11.sp
        )
        if (manifest.author.isNotBlank()) {
            Text(
                text = ds("settings.plugins.author", "author" to manifest.author),
                color = RiPlayText.copy(alpha = 0.55f),
                fontSize = 11.sp
            )
        }
        if (manifest.repoUrl.isNotBlank()) {
            Text(
                text = ds("settings.plugins.repo", "url" to manifest.repoUrl),
                color = RiPlayText.copy(alpha = 0.55f),
                fontSize = 11.sp
            )
        }
        if (availableUpdate != null) {
            val (candidate, artifact) = availableUpdate
            Text(
                text = ds(
                    "settings.plugins.update_available",
                    "version" to (candidate.version ?: "?")
                ),
                color = RiPlayAccent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            ActionButton(
                label = ds("settings.plugins.update"),
                enabled = !busy,
                primary = true,
                onClick = { onUpdate(candidate, artifact) }
            )
        }
        // La cartella Music Vault fa parte della card del plugin (come su
        // Android), non di una sezione separata della pagina.
        if (manifest.protocol == DesktopPluginProtocols.MUSIC_VAULT) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = ds("settings.plugins.vault_title"),
                color = RiPlayText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            val scope = rememberCoroutineScope()
            var vaultPath by remember(manifest.version) {
                mutableStateOf(DesktopMusicVaultRepository.vaultDir().absolutePath)
            }
            Text(
                text = ds("settings.plugins.vault_dir", "path" to vaultPath),
                color = RiPlayText.copy(alpha = 0.55f),
                fontSize = 12.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionButton(
                    label = ds("settings.plugins.vault_change"),
                    enabled = !busy,
                    primary = false
                ) {
                    scope.launch {
                        val dir = withContext(Dispatchers.Main) {
                            chooseDirectory(ds("settings.plugins.vault_change"))
                        } ?: return@launch
                        DesktopPluginSettings.setVaultDir(dir)
                        vaultPath = dir.absolutePath
                    }
                }
                ActionButton(
                    label = ds("settings.plugins.vault_open"),
                    enabled = true,
                    primary = false
                ) {
                    runCatching {
                        val dir = DesktopMusicVaultRepository.vaultDir()
                        if (!dir.exists()) dir.mkdirs()
                        if (java.awt.Desktop.isDesktopSupported()) {
                            java.awt.Desktop.getDesktop().open(dir)
                        } else {
                            println("[RiPlay-Plugins] apertura cartella non supportata: ${dir.absolutePath}")
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        ActionButton(
            label = ds("settings.plugins.uninstall"),
            enabled = !busy,
            primary = false,
            destructive = true,
            onClick = onUninstall
        )
    }
}

@Composable
private fun CatalogPluginCard(
    manifest: DesktopPluginManifest,
    platformKey: String,
    busy: Boolean,
    onInstall: (it.fast4x.riplay.plugins.DesktopPluginArtifact) -> Unit
) {
    val artifact = manifest.desktop[platformKey]
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(RiPlayText.copy(alpha = 0.06f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = manifest.name.ifBlank { manifest.id },
            color = RiPlayText,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        if (manifest.description.isNotBlank()) {
            Text(
                text = manifest.description,
                color = RiPlayText.copy(alpha = 0.6f),
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
        Text(
            text = ds("settings.plugins.version", "version" to (manifest.version ?: "?")),
            color = RiPlayText.copy(alpha = 0.55f),
            fontSize = 11.sp
        )
        if (manifest.author.isNotBlank()) {
            Text(
                text = ds("settings.plugins.author", "author" to manifest.author),
                color = RiPlayText.copy(alpha = 0.55f),
                fontSize = 11.sp
            )
        }
        if (manifest.repoUrl.isNotBlank()) {
            Text(
                text = ds("settings.plugins.repo", "url" to manifest.repoUrl),
                color = RiPlayText.copy(alpha = 0.55f),
                fontSize = 11.sp
            )
        }
        Spacer(Modifier.height(2.dp))
        if (artifact != null) {
            ActionButton(
                label = ds("settings.plugins.catalog_install"),
                enabled = !busy,
                primary = true
            ) { onInstall(artifact) }
        } else {
            Text(
                text = ds("settings.plugins.catalog_no_artifact"),
                color = Color(0xFFFFC107),
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        color = RiPlayText,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 6.dp)
    )
}

@Composable
private fun ActionButton(
    label: String,
    enabled: Boolean,
    primary: Boolean,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val background = when {
        !enabled -> RiPlayAccent.copy(alpha = 0.25f)
        primary -> RiPlayAccent
        destructive -> Color(0xFFFF5252).copy(alpha = 0.16f)
        else -> RiPlayText.copy(alpha = 0.12f)
    }
    val foreground = when {
        !enabled -> RiPlayText.copy(alpha = 0.45f)
        primary -> Color.Black
        destructive -> Color(0xFFFF8A80)
        else -> RiPlayText
    }
    Text(
        text = label,
        color = foreground,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .desktopListItemHover(
                shape = RoundedCornerShape(16.dp),
                hoverScale = 1.04f
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

private fun chooseDirectory(title: String): File? {
    runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }
    val chooser = JFileChooser()
    chooser.dialogTitle = title
    chooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
    return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
        chooser.selectedFile
    } else null
}

private fun chooseFile(title: String, extensions: List<String>): File? {
    runCatching { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()) }
    val chooser = JFileChooser()
    chooser.dialogTitle = title
    chooser.fileSelectionMode = JFileChooser.FILES_ONLY
    chooser.isAcceptAllFileFilterUsed = false
    chooser.fileFilter = object : javax.swing.filechooser.FileFilter() {
        override fun accept(f: File): Boolean =
            f.isDirectory || extensions.any { f.name.endsWith(".$it", ignoreCase = true) }

        override fun getDescription(): String = extensions.joinToString(", ") { ".$it" }
    }
    return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
        chooser.selectedFile
    } else null
}