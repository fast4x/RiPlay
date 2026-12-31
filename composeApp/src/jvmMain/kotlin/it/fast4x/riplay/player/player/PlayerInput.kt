package player

import it.fast4x.riplay.ui.components.DesktopTextButton

import it.fast4x.riplay.i18n.ds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.ui.components.RiPlayAccent
import it.fast4x.riplay.ui.theme.RiPlayText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import upload.pickLocalMediaPath

/**
 * DIALOG "APRI MEDIA" (input manuale del player).
 *
 * Sostituisce la barra di input che stava compressa nella colonna sinistra
 * sotto i controlli del player. Serve per caricare un media "a mano":
 *  - URL o ID YouTube -> motore KCEF;
 *  - percorso di file locale o URL di stream (http/rtsp/mms/file) -> VLCJ.
 * Il routing automatico lo fa [DesktopPlayerManager.route] in base al testo.
 *
 * Il valore confermato viene scritto nello stato `manualInput` condiviso con
 * [DesktopVideoSource]; "Sfoglia file..." apre il file picker locale.
 */
@Composable
fun PlayerInputDialog(
    initialUrl: String,
    hasActiveManualInput: Boolean,
    onDismiss: () -> Unit,
    onPlay: (String) -> Unit,
    onClearManual: () -> Unit
) {
    var url by remember { mutableStateOf(initialUrl) }
    val scope = rememberCoroutineScope()

    fun browse() {
        scope.launch {
            val path = withContext(Dispatchers.IO) { pickLocalMediaPath() }
            if (!path.isNullOrBlank()) url = path
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = ds("player.open_media.title"),
                color = RiPlayText,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = ds("player.open_media.desc"),
                    color = RiPlayText.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = ds("local.input_hint"),
                            color = RiPlayText.copy(alpha = 0.45f),
                            fontSize = 13.sp,
                            maxLines = 1
                        )
                    },
                    textStyle = TextStyle(color = RiPlayText, fontSize = 13.sp),
                    shape = RoundedCornerShape(12.dp),
                    trailingIcon = {
                        IconButton(
                            onClick = { url = "" },
                            enabled = url.isNotBlank(),
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = ds("local.clear_url"),
                                tint = if (url.isNotBlank()) RiPlayText.copy(alpha = 0.7f)
                                else RiPlayText.copy(alpha = 0.25f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = RiPlayAccent,
                        unfocusedBorderColor = RiPlayText.copy(alpha = 0.20f),
                        focusedContainerColor = RiPlayText.copy(alpha = 0.05f),
                        unfocusedContainerColor = RiPlayText.copy(alpha = 0.05f),
                        cursorColor = RiPlayAccent
                    )
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DesktopTextButton(onClick = { browse() }) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            tint = RiPlayAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = ds("player.open_media.browse"),
                            color = RiPlayAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        confirmButton = {
            DesktopTextButton(
                onClick = {
                    val target = url.trim()
                    if (target.isNotEmpty()) onPlay(target)
                },
                enabled = url.isNotBlank()
            ) {
                Text(
                    text = ds("player.open_media.play"),
                    color = if (url.isNotBlank()) RiPlayAccent else RiPlayText.copy(alpha = 0.35f),
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (hasActiveManualInput) {
                    DesktopTextButton(onClick = onClearManual) {
                        Text(
                            text = ds("player.open_media.clear_manual"),
                            color = Color(0xFFFF6B6B),
                            fontSize = 13.sp
                        )
                    }
                }
                DesktopTextButton(onClick = onDismiss) {
                    Text(ds("common.cancel"), color = RiPlayText.copy(alpha = 0.7f))
                }
            }
        }
    )
}