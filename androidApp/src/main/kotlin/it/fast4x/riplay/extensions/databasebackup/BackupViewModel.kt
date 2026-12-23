package it.fast4x.riplay.extensions.databasebackup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import it.fast4x.riplay.enums.RestoreMode
import it.fast4x.riplay.services.playback.PlayerService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds

sealed class BackupUiState {
    object Idle : BackupUiState()
    object BackingUp : BackupUiState()
    object Restoring : BackupUiState()
    data class Success(val message: String) : BackupUiState()
    data class Error(val message: String) : BackupUiState()
}

class BackupViewModel(
    private val backupManager: DatabaseBackupManager,
    private val context: Context
) : ViewModel(), ViewModelProvider.Factory {

    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BackupViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return BackupViewModel(backupManager, context) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }

    private val _uiState = MutableStateFlow<BackupUiState>(BackupUiState.Idle)
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    @OptIn(UnstableApi::class)
    fun performBackup(backupUri: Uri?) {
        if (backupUri == null) {
            _uiState.value = BackupUiState.Error("Please select a right file.")
            return
        }

        viewModelScope.launch {
            _uiState.value = BackupUiState.BackingUp
            // Con il backup su connessione dedicata (DatabaseBackupManager) il DB resta
            // vivo e operativo: l'arresto del PlayerService non è più richiesto dalla
            // correttezza, lo si tiene solo se si vuole interrompere la riproduzione
            // durante il backup.
            context.stopService(Intent(context, PlayerService::class.java))
            delay(1500.milliseconds)
            try {
                val result = backupManager.backupFull(backupUri)
                val suffix = if (result.missingVaultFiles > 0) {
                    " (${result.missingVaultFiles} MusicVault files missing)"
                } else {
                    ""
                }
                _uiState.value = BackupUiState.Success("Backup completed!$suffix")
            } catch (e: IOException) {
                _uiState.value = BackupUiState.Error("Backup error: ${e.message}")
            } catch (e: Exception) {
                _uiState.value = BackupUiState.Error("Unknown backup error: ${e.message}")
            }
        }
    }

    @OptIn(UnstableApi::class)
    fun performRestore(restoreUri: Uri?, mode: RestoreMode = RestoreMode.REPLACE) {
        if (restoreUri == null) {
            _uiState.value = BackupUiState.Error("Please select a right file.")
            return
        }

        viewModelScope.launch {
            _uiState.value = BackupUiState.Restoring
            context.stopService(Intent(context, PlayerService::class.java))
            delay(1500.milliseconds)
            try {
                val result = backupManager.restoreBackup(restoreUri, mode)
                val details = buildString {
                    if (result.missingVaultFiles > 0) {
                        append(" ${result.missingVaultFiles} MusicVault tracks to download again.")
                    }
                    if (result.legacyDatabaseOnly && result.restoredVaultSongs == 0) {
                        append(" Legacy database backup: MusicVault files are not included.")
                    }
                }
                _uiState.value = BackupUiState.Success(
                    "Backup restored, wait app will restart...$details"
                )
                delay(1500.milliseconds)
                // Il riavvio avviene SOLO dopo un ripristino riuscito.
                restartApp()
            } catch (e: IOException) {
                _uiState.value = BackupUiState.Error("Restore error: ${e.message}")
            } catch (e: Exception) {
                _uiState.value = BackupUiState.Error("Unknown restore error: ${e.message}")
            }
        }
    }

    fun restartApp() {
        val packageManager = context.packageManager
        val launchIntent = packageManager.getLaunchIntentForPackage(context.packageName)
        val restartIntent = Intent.makeRestartActivityTask(launchIntent?.component)
        context.startActivity(restartIntent)
        Runtime.getRuntime().exit(0)
    }
    fun clearState() {
        _uiState.value = BackupUiState.Idle
    }
}
