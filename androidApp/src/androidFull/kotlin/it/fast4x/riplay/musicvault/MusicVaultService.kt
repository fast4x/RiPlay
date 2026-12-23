package it.fast4x.riplay.musicvault

import android.content.Context
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.enums.MusicVaultState
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.ui.components.themed.SmartMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.UUID

/**
 * Servizio Music Vault - comunicazione con eventuale plugin esterno installato.
 */
object MusicVaultService {

    fun enqueue(context: Context, song: Song) {
        // Tutto dentro una coroutine IO: lo stato QUEUED viene scritto PRIMA
        // del dispatch (niente race con STARTED/COMPLETED) e la scrittura DB
        // non blocca il thread dell'interfaccia.
        CoroutineScope(Dispatchers.IO).launch {
            // Garantisce che la riga esista (insert IGNORE: non sovrascrive)
            // così l'update di stato ha sempre un record da aggiornare.
            Database.insert(song)
            Database.updateMusicVaultState(song.id, MusicVaultState.QUEUED)

            val requestId = UUID.randomUUID().toString()
            MusicVaultRequestStore.setPending(song.id, requestId)

            when (val result = VaultPluginClient.dispatchDownload(context, song, requestId)) {
                is VaultPluginClient.DispatchResult.Sent -> {
                    Timber.d("MusicVaultService enqueue ${song.id} -> ${result.plugin.packageName}")
                }
                is VaultPluginClient.DispatchResult.NoPlugin -> {
                    Timber.e("MusicVaultService enqueue ${song.id}: ${result.reason}")
                    MusicVaultRequestStore.clear(song.id)
                    Database.updateMusicVaultState(song.id, MusicVaultState.NONE)
                    SmartMessage(
                        message = result.reason,
                        type = PopupType.Error,
                        durationLong = true,
                        context = context
                    )
                }
                is VaultPluginClient.DispatchResult.Error -> {
                    Timber.e("MusicVaultService enqueue ${song.id} error: ${result.reason}")
                    MusicVaultRequestStore.clear(song.id)
                    Database.updateMusicVaultState(song.id, MusicVaultState.FAILED)
                    SmartMessage(
                        message = result.reason,
                        type = PopupType.Error,
                        durationLong = true,
                        context = context
                    )
                }
            }
        }
    }

    fun cancel(context: Context, songId: String) {
        // Il plugin rimuove il job dalla coda / ignora l'esito del lavoro in corso
        VaultPluginClient.dispatchCancel(context, songId)
        // Gli esiti tardivi di questa richiesta non devono più essere accettati
        MusicVaultRequestStore.clear(songId)

        CoroutineScope(Dispatchers.IO).launch {
            // Pulizia locale immediata: file + stato + evento Removed.
            // clearMusicVault azzera ANCHE i nomi file: usare
            // updateMusicVaultCompleted() (default COMPLETED) lascerebbe il
            // brano "completato" senza file, quindi non riproducibile.
            val song = Database.song(songId).firstOrNull() ?: return@launch
            MusicVaultRepository.deleteFiles(song)
            Database.clearMusicVault(songId)
            MusicVaultRepository.removeCompletedSnapshot(songId)
            MusicVaultEvents.emit(
                MusicVaultEvent.Removed(
                    songId = songId
                )
            )
        }
    }

    fun deleteSong(context: Context, song: Song) {
        CoroutineScope(Dispatchers.IO).launch {
            MusicVaultRepository.deleteFiles(song)
            try {
                Database.clearMusicVault(song.id)
                MusicVaultRepository.removeCompletedSnapshot(song.id)
            } catch (e: Exception) {
              Timber.e("MusicVaultService deleteSong error ${e.message}")
            }
        }
    }

}
