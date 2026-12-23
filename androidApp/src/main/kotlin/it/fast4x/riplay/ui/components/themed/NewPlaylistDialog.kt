package it.fast4x.riplay.ui.components.themed

import it.fast4x.riplay.ui.components.atelier.AtelierType

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.R
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.enums.PlaylistCreationMode
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.ui.screens.settings.isYtSyncEnabled
import it.fast4x.riplay.utils.appContext
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.createPlaylistByMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Dialog unico per la creazione di una playlist.
 *
 * Con la sincronizzazione YouTube Music attiva permette di scegliere se la
 * nuova playlist deve essere:
 *  - **locale**, quindi salvata solo su questo dispositivo e mai inviata al
 *    profilo YouTube Music;
 *  - **sincronizzata**, quindi creata sul profilo (o accodata se offline).
 *
 * Il comportamento di default è configurabile dalle impostazioni
 * (`Impostazioni > Account > Comportamento creazione playlist`).
 *
 * @param onCreate invocato con la playlist effettivamente creata.
 */
@Composable
fun NewPlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (Playlist) -> Unit,
    initialName: String = "",
    title: String = stringResource(R.string.new_playlist),
    allowEmptyName: Boolean = false,
) {
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val mode = appSettings.playlistCreationMode
    val syncEnabled = isYtSyncEnabled()

    var pendingName by remember { mutableStateOf(initialName) }
    var askLocalOrSynced by remember { mutableStateOf(false) }

    fun create(name: String, localOnly: Boolean) {
        val playlistName = name.trim()
        askLocalOrSynced = false
        onDismiss()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val playlist = createPlaylistByMode(
                    name = playlistName,
                    mode = if (localOnly) PlaylistCreationMode.Local else PlaylistCreationMode.Synced
                )
                if (playlist == null) {
                    SmartMessage(
                        message = appContext().resources.getString(R.string.error_playlist_creation),
                        type = PopupType.Error,
                        context = appContext()
                    )
                } else {
                    onCreate(playlist)
                }
            } catch (e: Exception) {
                Timber.e(e, "NewPlaylistDialog: error creating playlist $playlistName")
                SmartMessage(
                    message = appContext().resources.getString(R.string.error_playlist_creation),
                    type = PopupType.Error,
                    context = appContext()
                )
            }
        }
    }

    if (askLocalOrSynced) {
        AlertDialog(
            // Indietro/click fuori: si torna al nome invece di chiudere tutto.
            onDismissRequest = { askLocalOrSynced = false },
            containerColor = colorPalette().background1,
            title = {
                Text(
                    text = stringResource(R.string.playlist_creation_mode_ask_title),
                    style = AtelierType.section.copy(color = colorPalette().text),
                    color = colorPalette().text
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.playlist_creation_mode_ask_text),
                    style = AtelierType.body.copy(color = colorPalette().text),
                    color = colorPalette().text
                )
            },
            confirmButton = {
                DialogTextButton(
                    text = stringResource(R.string.playlist_creation_mode_local),
                    primary = true,
                    onClick = { create(pendingName, localOnly = true) }
                )
            },
            dismissButton = {
                DialogTextButton(
                    text = stringResource(R.string.playlist_creation_mode_synced),
                    onClick = { create(pendingName, localOnly = false) }
                )
            }
        )
    } else {
        // Quando la modalità è fissa (Locale/Sincronizzata) o la sync è
        // disattivata non c'è una seconda scelta: mostriamo il tipo nel titolo
        // così l'utente capisce subito cosa verrà creato.
        val effectiveTitle = when {
            !syncEnabled || mode == PlaylistCreationMode.Local ->
                "$title - ${stringResource(R.string.playlist_creation_mode_local)}"
            mode == PlaylistCreationMode.Synced ->
                "$title - ${stringResource(R.string.playlist_creation_mode_synced)}"
            else -> title
        }

        InputTextDialog(
            // ATTENZIONE: InputTextDialog invoca onDismiss() subito dopo
            // setValue(). Se qui passassimo direttamente il dismiss esterno,
            // il dialog verrebbe chiuso prima di poter mostrare la scelta
            // locale/sincronizzata. Chiudiamo quindi tutto solo se l'utente
            // ha annullato (nessuna scelta in corso).
            onDismiss = {
                if (!askLocalOrSynced) onDismiss()
            },
            title = effectiveTitle,
            value = pendingName,
            setValueRequireNotNull = !allowEmptyName,
            placeholder = stringResource(R.string.enter_the_playlist_name),
            setValue = { value ->
                pendingName = value
                when {
                    // Senza sincronizzazione attiva non c'è nulla da chiedere:
                    // la playlist è per forza locale.
                    !syncEnabled -> create(value, localOnly = true)
                    mode == PlaylistCreationMode.Local -> create(value, localOnly = true)
                    mode == PlaylistCreationMode.Synced -> create(value, localOnly = false)
                    // Mostra il secondo dialog (locale vs sincronizzata).
                    else -> askLocalOrSynced = true
                }
            }
        )
    }
}
