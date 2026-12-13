package it.fast4x.riplay.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.R
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.plugins.PluginProtocol
import it.fast4x.riplay.plugins.model.PluginUiModel
import it.fast4x.riplay.plugins.pluginManagementPolicy
import it.fast4x.riplay.plugins.ui.PluginCard
import it.fast4x.riplay.plugins.ui.PluginSpecificSettings
import it.fast4x.riplay.plugins.viewmodel.PluginsEvent
import it.fast4x.riplay.plugins.viewmodel.PluginsViewModel
import it.fast4x.riplay.ui.components.themed.ConfirmationDialog
import it.fast4x.riplay.ui.components.themed.HeaderWithIcon
import it.fast4x.riplay.ui.components.themed.Search
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.components.themed.settingsGroupCard
import it.fast4x.riplay.ui.components.themed.settingsGroupHeader
import it.fast4x.riplay.ui.components.themed.settingsHeaderItem
import it.fast4x.riplay.ui.components.themed.settingsSearchBarItem
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.LocalAppearance
import kotlinx.coroutines.launch

private const val PLUGINS_DOCS_URL =
    "https://github.com/fast4x/RiPlay/tree/main/docs/plugins"

/**
 * Tab "Plugin": catalogo + plugin installati + abilitazione.
 *
 * Presente in entrambi i flavor. Cosa compare dipende dai protocolli
 * dichiarati in `availablePluginProtocols`: in FOSS MusicVault è assente e
 * viene conteggiato solo nella nota "N non disponibili".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PluginsSettings(navController: NavController) {
    val context = LocalContext.current
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val enabledIds = appSettings.enabledPluginIds
    val (colorPalette, _, _) = LocalAppearance.current
    val search = Search.init(alwaysVisible = true)
    val coroutineScope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val viewModel: PluginsViewModel = viewModel(factory = PluginsViewModel.factory(context))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val installStates by viewModel.installStates.collectAsStateWithLifecycle()
    val policy = pluginManagementPolicy

    var pendingAction by remember { mutableStateOf<PendingPluginAction?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                PluginsEvent.UnknownSourcesRequired -> SmartMessage(
                    context.getString(R.string.settings_plugins_unknown_sources),
                    type = PopupType.Warning,
                    context = context
                )

                is PluginsEvent.Error -> SmartMessage(
                    event.message,
                    type = PopupType.Warning,
                    context = context
                )
            }
        }
    }

    val latestEnabledIds by rememberUpdatedState(enabledIds)

    LaunchedEffect(enabledIds) {
        viewModel.load(enabledIds)
    }

    // Al ritorno dall'installer di sistema (o da un'altra app) ri-scopriamo i
    // package: il catalogo resta in cache, la discovery viene invalidata.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshInstalled(latestEnabledIds)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun setEnabled(plugin: PluginUiModel, enabled: Boolean) {
        coroutineScope.launch {
            appSettingsManager.updateSettings { current ->
                val ids = if (enabled) current.enabledPluginIds + plugin.id
                else current.enabledPluginIds - plugin.id
                current.copy(
                    enabledPluginIds = ids,
                    // Mirror del vecchio flag: un eventuale downgrade non perde
                    // l'impostazione di Music Vault.
                    musicVaultEnabled = if (plugin.id == PluginProtocol.MUSIC_VAULT.id) enabled
                    else current.musicVaultEnabled
                )
            }
        }
    }

    fun openPlugin(plugin: PluginUiModel) {
        val packageName = plugin.packageName ?: return
        if (!viewModel.openPluginApp(packageName)) {
            SmartMessage(
                context.getString(R.string.settings_plugins_cannot_open),
                type = PopupType.Warning,
                context = context
            )
        }
    }

    fun matches(plugin: PluginUiModel): Boolean =
        search.matches(plugin.name) ||
            (plugin.author.isNotBlank() && search.matches(plugin.author)) ||
            (plugin.description.isNotBlank() && search.matches(plugin.description))

    // Le stringhe del DSL vengono risolte qui: il corpo di LazyColumn non è
    // composable e non può chiamare stringResource.
    val installedTitle = stringResource(R.string.settings_plugins_installed)
    val availableTitle = stringResource(R.string.settings_plugins_available)
    val availableEmptyTitle = stringResource(R.string.settings_plugins_available_empty)
    val noResultsText = stringResource(R.string.no_results_found)
    val loadingText = stringResource(R.string.settings_plugins_loading)
    val docsHint = stringResource(R.string.settings_plugins_click_to_visit_the_github_plugins_page)
    val catalogTitle = stringResource(R.string.settings_plugins_catalog)
    val docsTitle = stringResource(R.string.settings_plugins_docs)
    val refreshTitle = stringResource(R.string.settings_plugins_refresh)
    val offlineText = stringResource(R.string.settings_plugins_offline)
    val hiddenText = if (state.hiddenCount > 0) {
        stringResource(R.string.settings_plugins_hidden, state.hiddenCount)
    } else null

    Column(
        modifier = Modifier
            .background(colorPalette.background0)
            .fillMaxHeight()
            .fillMaxWidth(
                if (appSettings.navigationBarPosition == NavigationBarPosition.Left ||
                    appSettings.navigationBarPosition == NavigationBarPosition.Top ||
                    appSettings.navigationBarPosition == NavigationBarPosition.Bottom
                ) 1f else Dimensions.contentWidthRightBar
            )
    ) {
        LazyColumn(
            state = rememberLazyListState(),
            contentPadding = PaddingValues(bottom = Dimensions.bottomSpacer)
        ) {
            settingsHeaderItem {
                HeaderWithIcon(
                    title = stringResource(R.string.settings_plugins_title),
                    iconId = R.drawable.ic_plugin,
                    enabled = false,
                    showIcon = true,
                    modifier = Modifier,
                    onClick = {},
                    navController = navController
                )
            }

            settingsSearchBarItem { search.SearchBar(this) }

            val installed = state.plugins.filter { it.installed && matches(it) }
            val available = state.plugins.filter { !it.installed && matches(it) }

            if (state.isLoading && state.plugins.isEmpty()) {
                settingsGroupCard {
                    SettingsEntry(
                        title = loadingText,
                        text = "",
                        onClick = {}
                    )
                }
            }

            if (installed.isNotEmpty()) {
                settingsGroupHeader(title = installedTitle)
                settingsGroupCard {
                    installed.forEachIndexed { index, plugin ->
                        if (index > 0) SettingsGroupDivider()
                        val footer: (@Composable () -> Unit)? =
                            if (plugin.enabled) ({ PluginSpecificSettings(plugin) }) else null
                        PluginCard(
                            plugin = plugin,
                            canOpen = policy.canOpenPluginApp,
                            canInstall = policy.canInstallAndUpdate,
                            canUninstall = policy.canUninstall,
                            installState = installStates[plugin.id],
                            onToggle = { setEnabled(plugin, it) },
                            onOpen = { openPlugin(plugin) },
                            onInstall = {
                                pendingAction = if (plugin.installed) {
                                    PendingPluginAction.Update(plugin)
                                } else {
                                    PendingPluginAction.Install(plugin)
                                }
                            },
                            onRemove = { pendingAction = PendingPluginAction.Remove(plugin) },
                            onGet = { plugin.repoUrl?.let { uriHandler.openUri(it) } },
                            footer = footer
                        )
                    }
                }
            }

            if (!(state.isLoading && state.plugins.isEmpty())) {
                settingsGroupHeader(title = availableTitle)
                settingsGroupCard {
                    if (available.isEmpty()) {
                        SettingsEntry(
                            title = if (search.input.isBlank()) availableEmptyTitle else noResultsText,
                            text = "",
                            onClick = {}
                        )
                    } else {
                        available.forEachIndexed { index, plugin ->
                            if (index > 0) SettingsGroupDivider()
                            PluginCard(
                                plugin = plugin,
                                canOpen = false,
                                canInstall = policy.canInstallAndUpdate,
                                canUninstall = false,
                                installState = installStates[plugin.id],
                                onToggle = {},
                                onOpen = {},
                                onInstall = { pendingAction = PendingPluginAction.Install(plugin) },
                                onRemove = {},
                                onGet = { plugin.repoUrl?.let { uriHandler.openUri(it) } }
                            )
                        }
                    }
                }
            }

            if (search.matchesAny(R.string.settings_plugins_catalog, R.string.settings_plugins_docs, R.string.settings_plugins_click_to_visit_the_github_plugins_page, R.string.settings_plugins_refresh)) {
            settingsGroupHeader(title = catalogTitle)
            settingsGroupCard {
                SettingsEntry(
                    title = docsTitle,
                    text = docsHint,
                    icon = R.drawable.link,
                    showChevron = true,
                    onClick = { uriHandler.openUri(PLUGINS_DOCS_URL) }
                )
                SettingsGroupDivider()
                ButtonBarSettingEntry(
                    title = refreshTitle,
                    text = "",
                    icon = R.drawable.refresh,
                    onClick = { viewModel.load(enabledIds, force = true) }
                )
            }
            }

            if (hiddenText != null) {
                item { SettingsDescription(text = hiddenText) }
            }

            if (state.usingCache && state.plugins.isNotEmpty()) {
                item { SettingsDescription(text = offlineText) }
            }

            item { SettingsGroupSpacer() }
        }
    }

    pendingAction?.let { action ->
        when (action) {
            is PendingPluginAction.Install -> ConfirmationDialog(
                text = stringResource(
                    R.string.settings_plugins_install_confirm,
                    action.plugin.name,
                    action.plugin.catalogVersion.orEmpty()
                ),
                confirmText = stringResource(R.string.settings_plugins_install),
                onConfirm = { viewModel.install(action.plugin) },
                onDismiss = { pendingAction = null }
            )

            is PendingPluginAction.Update -> ConfirmationDialog(
                text = stringResource(
                    R.string.settings_plugins_update_confirm,
                    action.plugin.name,
                    action.plugin.catalogVersion.orEmpty()
                ),
                confirmText = stringResource(R.string.settings_plugins_update),
                onConfirm = { viewModel.install(action.plugin) },
                onDismiss = { pendingAction = null }
            )

            is PendingPluginAction.Remove -> ConfirmationDialog(
                text = stringResource(
                    R.string.settings_plugins_remove_confirm,
                    action.plugin.name
                ),
                confirmText = stringResource(R.string.settings_plugins_remove),
                onConfirm = { viewModel.uninstall(action.plugin) },
                onDismiss = { pendingAction = null }
            )
        }
    }
}

private sealed interface PendingPluginAction {
    data class Install(val plugin: PluginUiModel) : PendingPluginAction
    data class Update(val plugin: PluginUiModel) : PendingPluginAction
    data class Remove(val plugin: PluginUiModel) : PendingPluginAction
}

