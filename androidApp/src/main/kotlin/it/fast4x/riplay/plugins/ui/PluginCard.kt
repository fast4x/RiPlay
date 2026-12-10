package it.fast4x.riplay.plugins.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import it.fast4x.riplay.R
import it.fast4x.riplay.plugins.model.PluginAvailability
import it.fast4x.riplay.plugins.model.PluginInstallState
import it.fast4x.riplay.plugins.model.PluginUiModel
import it.fast4x.riplay.ui.components.themed.Switch
import it.fast4x.riplay.ui.screens.settings.SettingsGroupDivider
import it.fast4x.riplay.ui.styling.secondary
import it.fast4x.riplay.ui.styling.semiBold
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.typography

/**
 * Card di un plugin dentro la tab Plugin.
 *
 * Mostra solo ciò che è già disponibile in questa fase: icona reale dell'app
 * installata (o icona generica), nome, stato, switch di abilitazione e apertura
 * dell'app del plugin. Installazione/aggiornamento/rimozione arrivano con il
 * PluginInstaller.
 */
@Composable
fun PluginCard(
    plugin: PluginUiModel,
    canOpen: Boolean,
    canInstall: Boolean,
    canUninstall: Boolean,
    installState: PluginInstallState?,
    onToggle: (Boolean) -> Unit,
    onOpen: () -> Unit,
    onInstall: () -> Unit,
    onRemove: () -> Unit,
    onGet: () -> Unit,
    footer: (@Composable () -> Unit)? = null
) {
    val toggleable = plugin.installed && plugin.manageable

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = toggleable) { onToggle(!plugin.enabled) }
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            PluginIcon(
                packageName = plugin.packageName,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f)
            ) {
                BasicText(
                    text = plugin.name,
                    style = typography().s.semiBold.copy(color = colorPalette().text),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val subtitle = pluginSubtitle(plugin)
                if (subtitle.isNotBlank()) {
                    BasicText(
                        text = subtitle,
                        style = typography().xxs.secondary.copy(color = colorPalette().textSecondary),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (toggleable) {
                Switch(isChecked = plugin.enabled)
            }
        }

        PluginActions(
            plugin = plugin,
            canOpen = canOpen,
            canInstall = canInstall,
            canUninstall = canUninstall,
            installState = installState,
            onOpen = onOpen,
            onInstall = onInstall,
            onRemove = onRemove,
            onGet = onGet
        )

        footer?.invoke()
    }
}

@Composable
private fun PluginActions(
    plugin: PluginUiModel,
    canOpen: Boolean,
    canInstall: Boolean,
    canUninstall: Boolean,
    installState: PluginInstallState?,
    onOpen: () -> Unit,
    onInstall: () -> Unit,
    onRemove: () -> Unit,
    onGet: () -> Unit
) {
    val state = installState ?: PluginInstallState.Idle

    val showInstall = !plugin.installed && canInstall && plugin.apkUrl != null
    val showUpdate = plugin.installed && plugin.updateAvailable && canInstall && plugin.apkUrl != null
    val showGet = plugin.repoUrl != null && (
        (!plugin.installed && !showInstall) || (plugin.installed && !canInstall)
        )
    val showOpen = plugin.installed && canOpen
    val showRemove = plugin.installed && canUninstall
    val failed = state as? PluginInstallState.Failed

    val hasActions = showInstall || showUpdate || showGet || showOpen || showRemove
    if (!hasActions && state == PluginInstallState.Idle) return

    SettingsGroupDivider()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        when (state) {
            is PluginInstallState.Downloading -> ActionStatus(
                text = stringResource(
                    R.string.settings_plugins_downloading,
                    ((state.progress ?: 0f) * 100).toInt()
                )
            )

            is PluginInstallState.WaitingForUser -> ActionStatus(
                text = stringResource(R.string.settings_plugins_waiting_system)
            )

            else -> if (hasActions) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    if (showInstall) {
                        ActionText(stringResource(R.string.settings_plugins_install), onInstall)
                    }
                    if (showUpdate) {
                        ActionText(stringResource(R.string.settings_plugins_update), onInstall)
                    }
                    if (showGet) {
                        ActionText(stringResource(R.string.settings_plugins_get), onGet)
                    }
                    if (showOpen) {
                        ActionText(stringResource(R.string.settings_plugins_open), onOpen)
                    }
                    if (showRemove) {
                        ActionText(
                            text = stringResource(R.string.settings_plugins_remove),
                            onClick = onRemove,
                            danger = true
                        )
                    }
                }
            }
        }

        if (failed != null) {
            BasicText(
                text = stringResource(R.string.settings_plugins_action_failed, failed.reason),
                style = typography().xxs.copy(color = colorPalette().red),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun ActionText(text: String, onClick: () -> Unit, danger: Boolean = false) {
    BasicText(
        text = text,
        style = typography().xs.semiBold.copy(
            color = if (danger) colorPalette().red else colorPalette().accent
        ),
        modifier = Modifier.clickable { onClick() }
    )
}

@Composable
private fun ActionStatus(text: String) {
    BasicText(
        text = text,
        style = typography().xs.semiBold.copy(color = colorPalette().accent),
        modifier = Modifier.padding(vertical = 10.dp)
    )
}

/**
 * Icona reale del package installato; se il plugin non è installato (o l'icona
 * non è leggibile) usa l'icona generica del catalogo.
 */
@Composable
fun PluginIcon(packageName: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap: Bitmap? = remember(packageName) {
        packageName?.let { pkg ->
            runCatching {
                context.packageManager.getApplicationIcon(pkg).toBitmap(96, 96)
            }.getOrNull()
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            modifier = modifier
        )
    } else {
        Image(
            painter = painterResource(R.drawable.ic_plugin),
            contentDescription = null,
            colorFilter = ColorFilter.tint(colorPalette().textSecondary),
            modifier = modifier
        )
    }
}

@Composable
private fun pluginSubtitle(plugin: PluginUiModel): String {
    val version = plugin.installedVersionName ?: plugin.catalogVersion

    return when {
        plugin.availability == PluginAvailability.NEEDS_APP_UPDATE ->
            stringResource(R.string.settings_plugins_not_supported)

        plugin.availability == PluginAvailability.UNKNOWN_PROTOCOL ->
            stringResource(R.string.settings_plugins_unknown_protocol)

        plugin.updateAvailable && plugin.catalogVersion != null ->
            stringResource(R.string.settings_plugins_update_available, plugin.catalogVersion)

        plugin.installed && version != null ->
            stringResource(R.string.settings_plugins_installed_version, version)

        !plugin.installed && plugin.description.isNotBlank() -> plugin.description

        !plugin.installed && version != null ->
            stringResource(R.string.settings_plugins_version, version)

        else -> plugin.author
    }
}
