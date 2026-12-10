package it.fast4x.riplay.plugins.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import it.fast4x.riplay.plugins.PluginInstallResult
import it.fast4x.riplay.plugins.PluginInstaller
import it.fast4x.riplay.plugins.PluginRepository
import it.fast4x.riplay.plugins.PluginSnapshot
import it.fast4x.riplay.plugins.model.PluginInstallState
import it.fast4x.riplay.plugins.model.PluginUiModel
import it.fast4x.riplay.plugins.pluginManagementPolicy
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import timber.log.Timber

/** Eventi one-shot per la UI (messaggi, permesso mancante). */
sealed interface PluginsEvent {
    data object UnknownSourcesRequired : PluginsEvent
    data class Error(val message: String) : PluginsEvent
}

data class PluginsUiState(
    val plugins: List<PluginUiModel> = emptyList(),
    /** Plugin in catalogo ma non gestibili da questa build (es. MusicVault in FOSS). */
    val hiddenCount: Int = 0,
    val isLoading: Boolean = true,
    val usingCache: Boolean = false,
    val error: String? = null
) {
    val installed: List<PluginUiModel> get() = plugins.filter { it.installed }
    val available: List<PluginUiModel> get() = plugins.filterNot { it.installed }
}

/**
 * Espone catalogo + installati + stato abilitato alla tab Plugin.
 * Il repository fa il lavoro pesante (rete/discovery); qui solo orchestrazione.
 */
class PluginsViewModel(
    private val repository: PluginRepository,
    private val installer: PluginInstaller
) : ViewModel() {

    private val _state = MutableStateFlow(PluginsUiState())
    val state: StateFlow<PluginsUiState> = _state.asStateFlow()

    private val _installStates = MutableStateFlow<Map<String, PluginInstallState>>(emptyMap())
    val installStates: StateFlow<Map<String, PluginInstallState>> = _installStates.asStateFlow()

    private val _events = Channel<PluginsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val installJobs = mutableMapOf<String, Job>()

    private var loadJob: Job? = null

    fun load(enabledIds: Set<String>, force: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            runCatching { repository.load(enabledIds, force) }
                .onSuccess { snapshot -> _state.value = snapshot.toUiState() }
                .onFailure { error ->
                    Timber.e(error, "PluginsViewModel: load failed")
                    _state.value = _state.value.copy(
                        isLoading = false,
                        error = error.message
                    )
                }
        }
    }

    /** Ri-scoperta dopo install/update/uninstall, senza forzare la rete. */
    fun refreshInstalled(enabledIds: Set<String>) {
        // Al ritorno dall'installer di sistema gli stati "in attesa" non servono più.
        _installStates.value = _installStates.value.mapValues { (_, state) ->
            if (state == PluginInstallState.WaitingForUser) PluginInstallState.Idle else state
        }
        repository.refreshInstalled()
        load(enabledIds, force = false)
    }

    fun install(plugin: PluginUiModel) {
        if (installJobs[plugin.id]?.isActive == true) return

        installJobs[plugin.id] = viewModelScope.launch {
            setInstallState(plugin.id, PluginInstallState.Downloading(null))

            val result = installer.install(plugin) { progress ->
                setInstallState(plugin.id, PluginInstallState.Downloading(progress))
            }

            when (result) {
                is PluginInstallResult.InstallerOpened ->
                    setInstallState(plugin.id, PluginInstallState.WaitingForUser)

                is PluginInstallResult.UnknownSourcesRequired -> {
                    setInstallState(plugin.id, PluginInstallState.Idle)
                    _events.send(PluginsEvent.UnknownSourcesRequired)
                }

                is PluginInstallResult.Failed -> {
                    setInstallState(plugin.id, PluginInstallState.Failed(result.reason))
                    _events.send(PluginsEvent.Error(result.reason))
                }
            }
        }
    }

    fun uninstall(plugin: PluginUiModel) {
        if (installer.uninstall(plugin)) {
            setInstallState(plugin.id, PluginInstallState.WaitingForUser)
        } else {
            viewModelScope.launch {
                _events.send(PluginsEvent.Error("Unable to start the uninstall"))
            }
        }
    }

    private fun setInstallState(pluginId: String, state: PluginInstallState) {
        _installStates.value = _installStates.value + (pluginId to state)
    }

    fun openPluginApp(packageName: String): Boolean =
        repository.openPluginApp(packageName)

    private fun PluginSnapshot.toUiState() = PluginsUiState(
        plugins = plugins,
        hiddenCount = hiddenCount,
        isLoading = false,
        usingCache = usingCache,
        error = error
    )

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    PluginsViewModel(
                        repository = PluginRepository(context.applicationContext),
                        installer = PluginInstaller(
                            context = context.applicationContext,
                            policy = pluginManagementPolicy
                        )
                    ) as T
            }
    }
}
