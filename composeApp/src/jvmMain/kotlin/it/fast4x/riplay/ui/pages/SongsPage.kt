package it.fast4x.riplay.ui.pages

import it.fast4x.riplay.ui.theme.RiPlayText
import it.fast4x.riplay.ui.components.DesktopActionBar
import it.fast4x.riplay.ui.components.DesktopActionPill
import it.fast4x.riplay.ui.components.DesktopControlBar
import it.fast4x.riplay.ui.components.DesktopPlaylistUi
import it.fast4x.riplay.ui.components.DesktopSortControl
import it.fast4x.riplay.ui.components.SelectionCheck
import it.fast4x.riplay.ui.components.SelectionToolbar
import it.fast4x.riplay.ui.components.rememberSongContextActions

import it.fast4x.riplay.i18n.ds

import it.fast4x.riplay.enums.SongSortBy
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.SongEntity
import it.fast4x.riplay.items.SongItem
import it.fast4x.riplay.styling.Dimensions.layoutColumnBottomSpacer
import it.fast4x.riplay.utils.DesktopSortSettings
import it.fast4x.riplay.utils.desktopLabel

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongsPage(
    onSongClick: (Song) -> Unit,
    // STEP 3i: pulsante "+" per aggiungere il brano alla coda di riproduzione
    onAddToQueue: (Song) -> Unit
) {
    val songs = remember { SnapshotStateList<SongEntity>() }

    val sortBy = DesktopSortSettings.songSortByState.value
    val sortOrder = DesktopSortSettings.songSortOrderState.value

    // Selezione multipla (stile Android): long-press o pill "Seleziona"
    var selectMode by remember { mutableStateOf(false) }
    val selected = remember { mutableStateMapOf<String, Song>() }

    fun toggleSelected(song: Song) {
        if (song.id in selected) selected.remove(song.id) else selected[song.id] = song
    }

    LaunchedEffect(sortBy, sortOrder) {
        // Ordinamento come Android (criterio + direzione, persistiti).
        Database.songs(sortBy, sortOrder, showHiddenSongs = 0).collect {
            // il Flow emette la lista COMPLETA ad ogni emissione:
            // senza clear ogni emissione duplicava tutti i brani
            songs.clear()
            songs += it
            selected.keys.retainAll(it.map { entity -> entity.song.id }.toSet())
        }
    }

    val lazyListState = rememberLazyListState()

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Top,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(state = lazyListState) {
            item {
                Column(
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = ds("page.songs", "n" to songs.size),
                        style = TextStyle(
                            fontSize = typography.titleSmall.fontSize,
                            color = RiPlayText,
                            textAlign = TextAlign.Start
                        )
                    )

                    // ControlBar: solo ordinamento (stile Android)
                    DesktopControlBar(modifier = Modifier.padding(top = 6.dp)) {
                        DesktopSortControl(
                            selected = sortBy,
                            options = SongSortBy.entries.map { it to it.desktopLabel() },
                            sortOrder = sortOrder,
                            onSelect = {
                                DesktopSortSettings.setSongSortBy(it)
                                selectMode = false
                                selected.clear()
                            },
                            onToggleOrder = {
                                DesktopSortSettings.toggleSongSortOrder()
                                selectMode = false
                                selected.clear()
                            }
                        )
                    }

                    // Barra azioni: selezione/aggiungi, sostituita dalla barra selezione
                    if (selectMode) {
                        SelectionToolbar(
                            selectedCount = selected.size,
                            totalCount = songs.size,
                            onSelectAll = { selected.putAll(songs.associate { it.song.id to it.song }) },
                            onDeselectAll = { selected.clear() },
                            onAddToPlaylist = {
                                DesktopPlaylistUi.requestAddSongsToPlaylist(selected.values.toList())
                            },
                            onDone = {
                                selectMode = false
                                selected.clear()
                            },
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    } else {
                        DesktopActionBar(modifier = Modifier.padding(top = 6.dp)) {
                            DesktopActionPill(
                                icon = Icons.Filled.PlaylistAdd,
                                label = ds("selection.add_all_to_playlist"),
                                enabled = songs.isNotEmpty()
                            ) {
                                DesktopPlaylistUi.requestAddSongsToPlaylist(songs.map { it.song })
                            }
                            Spacer(Modifier.weight(1f))
                            DesktopActionPill(
                                icon = Icons.Filled.CheckCircle,
                                label = ds("local.select"),
                                enabled = songs.isNotEmpty(),
                                primary = false
                            ) { selectMode = true }
                        }
                    }
                }
            }

            itemsIndexed(
                items = songs,
                key = { _, song -> song.song.id }
            ) { index, entity ->
                val song = entity.song
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                ) {
                    if (selectMode) {
                        SelectionCheck(
                            checked = song.id in selected,
                            onToggle = { toggleSelected(song) },
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                    SongItem(
                        songEntity = entity,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                            .padding(vertical = 4.dp)
                            .combinedClickable(
                                onLongClick = {
                                    if (!selectMode) {
                                        selectMode = true
                                        selected.clear()
                                    }
                                    selected[song.id] = song
                                },
                                onClick = {
                                    if (selectMode) toggleSelected(song)
                                    else onSongClick(song)
                                }
                            ),
                        onAddToQueue = if (selectMode) null else ({ onAddToQueue(song) }),
                        contextActions = if (selectMode) emptyList() else rememberSongContextActions(
                            title = song.title,
                            songForPlaylist = song,
                            videoId = song.id,
                            onPlay = { onSongClick(song) },
                            onAddToQueue = { onAddToQueue(song) }
                        )
                    )
                }
            }

            item(key = "bottom") {
                Spacer(modifier = Modifier.height(layoutColumnBottomSpacer))
            }
        }
    }
}

