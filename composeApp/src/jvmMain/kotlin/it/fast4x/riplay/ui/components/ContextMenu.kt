package it.fast4x.riplay.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.ui.theme.RiPlayText

/**
 * Voce di un menu contestuale desktop (tasto destro).
 */
data class ContextMenuAction(
    val label: String,
    val icon: ImageVector? = null,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

/**
 * MENU CONTESTUALE su tasto destro (equivalente desktop dei menu long-press
 * di Android). Avvolge [content]: al click destro apre un DropdownMenu
 * ancorato al punto del puntatore; il click sinistro e i gesti normali
 * arrivano intatti al contenuto.
 *
 * Nota: l'evento viene letto in [PointerEventPass.Initial] cosi' il menu
 * funziona anche sopra elementi cliccabili (righe brano, card, ecc.).
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun RiPlayContextMenu(
    actions: List<ContextMenuAction>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var menuOffset by remember { mutableStateOf(DpOffset.Zero) }
    val density = LocalDensity.current

    Box(
        modifier = modifier.pointerInput(actions) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type == PointerEventType.Press && event.button == PointerButton.Secondary) {
                        val pos = event.changes.firstOrNull()?.position
                        if (pos != null && actions.isNotEmpty()) {
                            menuOffset = with(density) { DpOffset(pos.x.toDp(), pos.y.toDp()) }
                            expanded = true
                        }
                        event.changes.forEach { it.consume() }
                    }
                }
            }
        }
    ) {
        content()
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            offset = menuOffset
        ) {
            actions.forEach { action ->
                DropdownMenuRow(action = action) {
                    expanded = false
                    action.onClick()
                }
            }
        }
    }
}

@Composable
private fun DropdownMenuRow(action: ContextMenuAction, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .desktopListItemHover(
                shape = RoundedCornerShape(10.dp),
                hoverColor = RiPlayText.copy(alpha = 0.08f),
                hoverScale = 1.02f
            )
            .clickable(enabled = action.enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        if (action.icon != null) {
            Icon(
                imageVector = action.icon,
                contentDescription = null,
                tint = when {
                    !action.enabled -> RiPlayText.copy(alpha = 0.35f)
                    action.destructive -> Color(0xFFFF6B6B)
                    else -> RiPlayAccent
                },
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = action.label,
            color = when {
                !action.enabled -> RiPlayText.copy(alpha = 0.35f)
                action.destructive -> Color(0xFFFF6B6B)
                else -> RiPlayText
            },
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * Azioni contestuali STANDARD per un brano: riproduci, aggiungi alla coda,
 * copia titolo e copia link YouTube Music (per i brani online).
 */
@Composable
fun rememberSongContextActions(
    title: String?,
    videoId: String?,
    onPlay: (() -> Unit)?,
    onAddToQueue: (() -> Unit)?,
    songForPlaylist: it.fast4x.riplay.data.models.Song? = null
): List<ContextMenuAction> {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val list = ArrayList<ContextMenuAction>(5)
    if (songForPlaylist != null) {
        list += ContextMenuAction(
            label = it.fast4x.riplay.i18n.ds("action.add_to_playlist"),
            icon = androidx.compose.material.icons.Icons.Filled.PlaylistAdd,
            onClick = {
                it.fast4x.riplay.ui.components.DesktopPlaylistUi.requestAddToPlaylist(songForPlaylist)
            }
        )
    }
    if (onPlay != null) {
        list += ContextMenuAction(
            label = it.fast4x.riplay.i18n.ds("player.play"),
            icon = Icons.Filled.PlayArrow,
            onClick = onPlay
        )
    }
    if (onAddToQueue != null) {
        list += ContextMenuAction(
            label = it.fast4x.riplay.i18n.ds("action.add_to_queue"),
            icon = Icons.Filled.Add,
            onClick = onAddToQueue
        )
    }
    if (!title.isNullOrBlank()) {
        list += ContextMenuAction(
            label = it.fast4x.riplay.i18n.ds("action.copy_title"),
            icon = Icons.Filled.ContentCopy,
            onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(title)) }
        )
    }
    if (!videoId.isNullOrBlank() &&
        !videoId.startsWith(it.fast4x.riplay.commonutils.LOCAL_KEY_PREFIX)
    ) {
        list += ContextMenuAction(
            label = it.fast4x.riplay.i18n.ds("action.copy_link"),
            icon = Icons.Filled.Link,
            onClick = {
                clipboard.setText(
                    androidx.compose.ui.text.AnnotatedString("https://music.youtube.com/watch?v=$videoId")
                )
            }
        )
    }
    addMusicVaultAction(list, songForPlaylist)
    return list
}

/**
 * Azione contestuale Music Vault allineata agli stati Android:
 *  - NONE / FAILED -> salva nel Vault (solo se il plugin desktop e' pronto);
 *  - QUEUED / RUNNING / DOWNLOADING -> annulla il download;
 *  - COMPLETED / FILE_MISSING -> elimina la copia locale.
 * I brani gia' locali/WebDAV non hanno senso nel Vault.
 */
private fun addMusicVaultAction(
    list: MutableList<ContextMenuAction>,
    song: it.fast4x.riplay.data.models.Song?
) {
    if (song == null) return
    val id = song.id
    if (id.isBlank() ||
        id.startsWith(it.fast4x.riplay.commonutils.LOCAL_KEY_PREFIX) ||
        id.startsWith(it.fast4x.riplay.utils.WEBDAV_KEY_PREFIX)
    ) return

    val state = it.fast4x.riplay.musicvault.DesktopMusicVaultRepository.effectiveState(song)
    when (state) {
        it.fast4x.riplay.enums.MusicVaultState.QUEUED,
        it.fast4x.riplay.enums.MusicVaultState.RUNNING,
        it.fast4x.riplay.enums.MusicVaultState.DOWNLOADING -> {
            list += ContextMenuAction(
                label = it.fast4x.riplay.i18n.ds("action.musicvault_cancel"),
                icon = Icons.Filled.Close,
                onClick = { it.fast4x.riplay.musicvault.DesktopMusicVaultService.cancel(song.id) }
            )
        }
        it.fast4x.riplay.enums.MusicVaultState.COMPLETED,
        it.fast4x.riplay.enums.MusicVaultState.FILE_MISSING -> {
            list += ContextMenuAction(
                label = it.fast4x.riplay.i18n.ds("action.musicvault_delete"),
                icon = Icons.Filled.Delete,
                destructive = true,
                onClick = { it.fast4x.riplay.musicvault.DesktopMusicVaultService.deleteSong(song) }
            )
        }
        else -> {
            if (it.fast4x.riplay.musicvault.DesktopMusicVaultClient.isPluginAvailable()) {
                list += ContextMenuAction(
                    label = it.fast4x.riplay.i18n.ds("action.musicvault_save"),
                    icon = Icons.Filled.Download,
                    onClick = { it.fast4x.riplay.musicvault.DesktopMusicVaultService.enqueue(song) }
                )
            }
        }
    }
}
