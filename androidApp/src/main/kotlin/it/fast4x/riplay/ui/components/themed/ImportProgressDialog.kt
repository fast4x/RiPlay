package it.fast4x.riplay.ui.components.themed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import it.fast4x.riplay.R
import it.fast4x.riplay.ui.styling.semiBold
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.typography

/**
 * Dialog di avanzamento condiviso da tutti i flussi di importazione da fonti
 * esterne (url Spotify, file CSV Spotify/Deezer).
 *
 * Non e' dismissibile: l'importazione prosegue finche' il chiamante non cambia
 * stato, cosi' il dialog non resta mai bloccato su un valore intermedio.
 */
@Composable
fun ImportProgressDialog(
    title: String,
    current: Int,
    total: Int,
    trackName: String? = null
) {
    Dialog(onDismissRequest = { }) {
        Surface(
            modifier = Modifier.widthIn(min = 280.dp),
            shape = RoundedCornerShape(8.dp),
            tonalElevation = 6.dp,
            color = colorPalette().background1
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = typography().s.semiBold,
                    color = colorPalette().text
                )

                Spacer(modifier = Modifier.height(16.dp))

                ProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    progress = if (total > 0) current.toFloat() / total.toFloat() else null
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = if (total > 0)
                        stringResource(
                            R.string.importing_spotify_playlist_progress,
                            current,
                            total
                        )
                    else stringResource(R.string.importing_spotify_playlist_waiting),
                    style = typography().xs,
                    color = colorPalette().textSecondary
                )

                trackName?.let { name ->
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = name,
                        style = typography().xs,
                        color = colorPalette().textDisabled,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Dialog di esito per le importazioni da file: mostra quanti brani sono stati
 * importati, quanti sono stati convertiti automaticamente in tracce YouTube e
 * quanti restano da convertire a mano (icona di conversione in SongItem).
 */
@Composable
fun ExternalImportResultDialog(
    title: String,
    imported: Int,
    converted: Int,
    toConvert: Int,
    total: Int,
    error: String? = null,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(min = 280.dp),
            shape = RoundedCornerShape(8.dp),
            tonalElevation = 6.dp,
            color = colorPalette().background1
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = typography().s.semiBold,
                    color = colorPalette().text
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (error != null) {
                    Text(
                        text = error,
                        style = typography().xs,
                        color = colorPalette().red
                    )
                } else {
                    Text(
                        text = stringResource(R.string.info_import_result_imported, imported) +
                            "\n" + stringResource(R.string.info_import_result_converted, converted, total) +
                            "\n" + stringResource(R.string.info_import_result_to_convert, toConvert),
                        style = typography().xs,
                        color = colorPalette().textSecondary,
                        textAlign = TextAlign.Start
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.close), color = colorPalette().text)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
            }
        }
    }
}

/**
 * Conferma da mostrare quando la playlist che si sta importando esiste gia'.
 *
 * L'utente puo' accodare i brani alla playlist esistente (comportamento storico),
 * creare una nuova playlist con un nome libero oppure annullare l'importazione.
 * La chiusura del dialog equivale ad annullare, per non modificare nulla per errore.
 */
@Composable
fun ExistingPlaylistDialog(
    playlistName: String,
    onAddToExisting: () -> Unit,
    onCreateNew: () -> Unit,
    onCancel: () -> Unit
) {
    Dialog(onDismissRequest = onCancel) {
        Surface(
            modifier = Modifier.widthIn(min = 280.dp),
            shape = RoundedCornerShape(8.dp),
            tonalElevation = 6.dp,
            color = colorPalette().background1
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.import_playlist_exists_title),
                    style = typography().s.semiBold,
                    color = colorPalette().text
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.import_playlist_exists_message, playlistName),
                    style = typography().xs,
                    color = colorPalette().textSecondary,
                    textAlign = TextAlign.Start
                )

                Spacer(modifier = Modifier.height(16.dp))

                TextButton(
                    onClick = onAddToExisting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.import_playlist_exists_add),
                        color = colorPalette().accent,
                        style = typography().xs.semiBold
                    )
                }

                TextButton(
                    onClick = onCreateNew,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.import_playlist_exists_create_new),
                        color = colorPalette().text,
                        style = typography().xs
                    )
                }

                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.import_playlist_exists_cancel),
                        color = colorPalette().textSecondary,
                        style = typography().xs
                    )
                }
            }
        }
    }
}
