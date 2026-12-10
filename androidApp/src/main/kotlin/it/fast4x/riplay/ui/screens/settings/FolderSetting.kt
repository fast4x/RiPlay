package it.fast4x.riplay.ui.screens.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import it.fast4x.riplay.R
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.readablePathFromTreeUri
import kotlinx.coroutines.launch

/**
 * Riga impostazioni riutilizzabile per scegliere una cartella tramite il picker
 * SAF ([ActivityResultContracts.OpenDocumentTree]).
 *
 * @param value       valore attualmente salvato (path leggibile oppure URI
 *                    `content://` a seconda di [storeAsUri]).
 * @param onValueChange invocata con il nuovo valore scelto (o `""` per il reset).
 * @param storeAsUri  se `true` salva l'URI tree completo `content://...` (necessario
 *                    per la Music Vault: volume-agnostico e con permesso SAF
 *                    persistente). Se `false` salva un percorso leggibile ma che
 *                    PRESERVA il volume (es. `/storage/1234-5678/Musik/DickBrave`
 *                    per la SD), come riferimento per la libreria on-device.
 */
@Composable
fun FolderSetting(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    storeAsUri: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val displayPath = when {
        value.isBlank() -> "/" // default: cartella non impostata
        value.startsWith("content://") ->
            readablePathFromTreeUri(value.toUri()) ?: value
        else -> value
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            // Music Vault: salviamo l'URI tree completo (content://), volume-agnostico.
            // On-device: salviamo un path leggibile ma col volume preservato
            // (bug "sdcard troncata a /Musik/..." risolto mantenendo il volume).
            val newValue = if (storeAsUri)
                it.toString()
            else
                readablePathFromTreeUri(it) ?: it.toString()
            scope.launch { onValueChange(newValue) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { folderPicker.launch(null) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        if (title.isNotEmpty()) {
            Text(
                text = title,
                color = colorPalette().text
            )
            Spacer(modifier = Modifier.height(2.dp))
        }
        Text(
            text = displayPath,
            color = colorPalette().textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(24.dp))
        // Reset alla cartella di default (stringa vuota)
        if (value.isNotBlank()) {
            Text(
                text = stringResource(R.string.settings_music_vault_restore_default_folder),
                color = colorPalette().text,
                modifier = Modifier.clickable { scope.launch { onValueChange("") } }
            )
        }
    }
}
