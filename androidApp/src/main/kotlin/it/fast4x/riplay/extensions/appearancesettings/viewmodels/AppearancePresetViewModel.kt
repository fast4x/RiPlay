package it.fast4x.riplay.extensions.appearancesettings.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.extensions.appearancesettings.repository.AppearancePresetRepository
import it.fast4x.riplay.extensions.appearancesettings.repository.AppearancePresetRepositoryImpl
import it.fast4x.riplay.extensions.appearancesettings.models.AppearancePreset
import it.fast4x.riplay.extensions.appearancesettings.models.AppearanceSettings
import it.fast4x.riplay.extensions.appearancesettings.models.PresetEvent
import it.fast4x.riplay.extensions.appearancesettings.models.PresetSource
import it.fast4x.riplay.extensions.appearancesettings.models.PresetUiState
import it.fast4x.riplay.extensions.appearancesettings.utils.toDomain
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber

class AppearancePresetViewModel(
    private val repository: AppearancePresetRepository
) : ViewModel() {

    val dao = Database.appearancePresetDao()

    val presetList: StateFlow<List<AppearancePreset>> = repository.getAllPresets()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val catalogList: StateFlow<List<AppearancePreset>> = repository.getCatalogPresets()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    val uiState: StateFlow<PresetUiState> = combine(
        presetList,
        catalogList,
        _isSyncing,
        _syncError
    ) { installed, catalog, loading, error ->
        PresetUiState.Success(
            presets = installed,
            catalog = catalog,
            isLoading = loading,
            error = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PresetUiState.Loading
    )

    private val _events = Channel<PresetEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val activePresetId: StateFlow<String?> = repository.getActivePreset()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = "aura"
        )

    init {
        viewModelScope.launch {
            repository.ensurePresetsMigrated() // Migra da sharedPreferences
            syncRemotePresets(force = false) // Usa cache/TTL; forza con refresh manuale
        }
    }

    fun refreshRemotePresets(force: Boolean = true) {
        viewModelScope.launch {
            syncRemotePresets(force = force)
        }
    }

    private suspend fun syncRemotePresets(force: Boolean) {
        if (_isSyncing.value) return

        _isSyncing.value = true
        _syncError.value = null
        try {
            repository.syncRemotePresets(force).collect()
        } catch (e: Exception) {
            Timber.e(e, "AppearancePresetViewModel: syncRemotePresets failed")
            _syncError.value = e.message ?: "Unable to refresh themes"
        } finally {
            _isSyncing.value = false
        }
    }

    fun sharePreset(preset: AppearancePreset) {
        viewModelScope.launch {
            repository.sharePreset(preset)
                .onSuccess { url -> _events.send(PresetEvent.Shared(url)) }
                .onFailure { _events.send(PresetEvent.Error(it.message ?: "Errore condivisione")) }
        }
    }

    /** Importa un tema da link/codice condiviso e lo restituisce (già persistito). */
    suspend fun importSharedPreset(shareUrl: String): Result<AppearancePreset> =
        repository.loadSharedPreset(shareUrl)

    /** Decodifica un tema condiviso senza salvarlo, per la conferma di importazione. */
    suspend fun previewSharedPreset(shareUrl: String): Result<AppearancePreset> =
        repository.previewSharedPreset(shareUrl)

    /** Crea il link condivisibile per un tema (senza applicarlo). */
    suspend fun createShareLink(preset: AppearancePreset): Result<String> =
        repository.sharePreset(preset)
    suspend fun getCurrentActivePreset(): AppearancePreset {
        val id = activePresetId.value
        return dao.getPresetById(id.toString())?.toDomain() ?: AppearancePreset(
            id = "aura_fallback",
            name = "Aura (Default)",
            author = "Fast4x",
            source = PresetSource.BUILTIN,
            settings = AppearanceSettings.Aura.withCarouselAction()
        )
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    AppearancePresetViewModel(
                        repository  = AppearancePresetRepositoryImpl(context)
                    ) as T
            }
    }

}