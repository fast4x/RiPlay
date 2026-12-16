package it.fast4x.riplay.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.data.models.PlaylistPreview
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.SongPlaylistMap
import it.fast4x.riplay.enums.PlaylistSortBy
import it.fast4x.riplay.enums.SortOrder
import it.fast4x.riplay.i18n.ds
import it.fast4x.riplay.ui.theme.RiPlayText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * STATO GLOBALE del flusso "Aggiungi a playlist" desktop: il menu
 * contestuale di un brano chiama [requestAddToPlaylist]; il dialog montato
 * alla radice dell'app (ThreeColumnsApp) mostra l'elenco delle playlist
 * locali e aggiunge il brano in coda alla scelta.
 */
object DesktopPlaylistUi {

    val pendingSongState: MutableState<Song?> = mutableStateOf(null)

    fun requestAddToPlaylist(song: Song) {
        pendingSongState.value = song
    }

    fun cancel() {
        pendingSongState.value = null
    }

    /**
     * Aggiunge [song] in fondo alla playlist [playlistId]:
     *  - upsert del brano (sicurezza FK per i brani online non ancora nel db);
     *  - posizione = max(position) + 1;
     *  - insert della mappa playlist->brano (FK CASCADE su playlist/brano).
     * Ritorna true in caso di successo.
     */
    suspend fun addSongToPlaylist(song: Song, playlistId: Long): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                Database.upsert(song)
                val maxPos = Database.getSongMaxPositionToPlaylist(playlistId)
                val nextPos = if (maxPos < 0) 0 else maxPos + 1
                Database.insert(
                    SongPlaylistMap(
                        songId = song.id,
                        playlistId = playlistId,
                        position = nextPos
                    ).default()
                )
                true
            }.getOrDefault(false)
        }

    /** Crea una playlist locale e ci aggiunge subito il brano. */
    suspend fun createPlaylistWithSong(name: String, song: Song): Long? =
        withContext(Dispatchers.IO) {
            runCatching {
                val id = Database.insert(
                    Playlist(
                        name = name.trim(),
                        browseId = null,
                        isYoutubePlaylist = false,
                        isEditable = true
                    )
                )
                if (id == -1L) return@runCatching null
                addSongToPlaylist(song, id)
                id
            }.getOrNull()
        }
}

/**
 * Dialog "Aggiungi a playlist": elenco delle playlist esistenti + voce per
 * crearne una nuova al volo con il nome digitato.
 */
@Composable
fun AddToPlaylistDialog() {
    val song = DesktopPlaylistUi.pendingSongState.value ?: return
    val scope = rememberCoroutineScope()

    val playlists by remember {
        Database.playlistPreviews(PlaylistSortBy.Name, SortOrder.Ascending)
    }.collectAsState(initial = emptyList())

    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    fun createAndAdd() {
        val name = newName.trim()
        if (name.isEmpty()) return
        scope.launch {
            DesktopPlaylistUi.createPlaylistWithSong(name, song)
            DesktopPlaylistUi.cancel()
        }
    }

    AlertDialog(
        onDismissRequest = { DesktopPlaylistUi.cancel() },
        title = {
            Text(
                text = ds("playlist.add.title"),
                color = RiPlayText,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
            ) {
                Text(
                    text = ds("playlist.add.song", "title" to song.title),
                    color = RiPlayText.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                    maxLines = 1
                )

                if (creating) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = ds("playlist.new.hint"),
                                color = RiPlayText.copy(alpha = 0.45f),
                                fontSize = 13.sp
                            )
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { createAndAdd() }),
                        textStyle = androidx.compose.ui.text.TextStyle(color = RiPlayText, fontSize = 13.sp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RiPlayAccent,
                            unfocusedBorderColor = RiPlayText.copy(alpha = 0.25f),
                            cursorColor = RiPlayAccent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TextButton(onClick = { creating = false; newName = "" }) {
                            Text(ds("common.cancel"), color = RiPlayText.copy(alpha = 0.7f))
                        }
                        TextButton(onClick = { createAndAdd() }, enabled = newName.isNotBlank()) {
                            Text(ds("playlist.add.create"), color = RiPlayAccent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, RiPlayAccent.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .clickable { creating = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = RiPlayAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = ds("playlist.new.title"),
                            color = RiPlayAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (playlists.isEmpty()) {
                        Text(
                            text = ds("playlist.add.empty"),
                            color = RiPlayText.copy(alpha = 0.5f),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                        ) {
                            items(playlists, key = { it.playlist.id }) { preview ->
                                PlaylistPickRow(
                                    preview = preview,
                                    onPick = {
                                        scope.launch {
                                            DesktopPlaylistUi.addSongToPlaylist(song, preview.playlist.id)
                                            DesktopPlaylistUi.cancel()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!creating) {
                TextButton(onClick = { DesktopPlaylistUi.cancel() }) {
                    Text(ds("common.close"), color = RiPlayText.copy(alpha = 0.7f))
                }
            }
        }
    )
}

@Composable
private fun PlaylistPickRow(preview: PlaylistPreview, onPick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(RiPlayText.copy(alpha = 0.06f))
            .clickable(onClick = onPick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.LibraryMusic,
            contentDescription = null,
            tint = RiPlayText.copy(alpha = 0.6f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = preview.playlist.name ?: "",
                color = RiPlayText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
            Text(
                text = ds("playlist.song_count", "n" to preview.songCount),
                color = RiPlayText.copy(alpha = 0.45f),
                fontSize = 11.sp
            )
        }
        Icon(
            imageVector = Icons.Filled.PlaylistAdd,
            contentDescription = null,
            tint = RiPlayAccent,
            modifier = Modifier.size(18.dp)
        )
    }
}
