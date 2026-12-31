package it.fast4x.riplay.ui.pages

import it.fast4x.riplay.ui.components.DesktopTextButton
import it.fast4x.riplay.ui.theme.RiPlayText
import it.fast4x.riplay.ui.components.ContextMenuAction
import it.fast4x.riplay.ui.components.DesktopActionBar
import it.fast4x.riplay.ui.components.DesktopActionPill
import it.fast4x.riplay.ui.components.DesktopControlBar
import it.fast4x.riplay.ui.components.DesktopPlaylistUi
import it.fast4x.riplay.ui.components.DesktopSortControl
import it.fast4x.riplay.ui.components.RiPlayAccent
import it.fast4x.riplay.ui.components.SelectionCheck
import it.fast4x.riplay.ui.components.SelectionToolbar
import it.fast4x.riplay.ui.components.rememberSongContextActions

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.PlaylistRemove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.enums.PlaylistSongSortBy
import it.fast4x.riplay.enums.SortOrder
import it.fast4x.riplay.i18n.ds
import it.fast4x.riplay.items.SongItem
import it.fast4x.riplay.items.SongTypeBadge
import it.fast4x.riplay.items.filterHiddenZoundHubAiDesktop
import it.fast4x.riplay.styling.Dimensions.layoutColumnBottomSpacer
import it.fast4x.riplay.utils.DesktopSortSettings
import it.fast4x.riplay.utils.LoadImage
import it.fast4x.riplay.utils.desktopLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * Brani di una playlist LOCALE del db (parita' desktop di LocalPlaylistSongs
 * Android): elenco brani con ordinamento (criterio + direzione), riordino
 * tramite trascinamento (o menu su/giu') quando ordinati per posizione
 * crescente, selezione multipla e aggiunta a playlist.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlaylistSongsPage(
    playlist: Playlist,
    onSongClick: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onPlayCollection: ((List<Song>, Song) -> Unit)? = null,
    onDeleted: () -> Unit = {}
) {
    val songs = remember { SnapshotStateList<Song>() }
    val scope = rememberCoroutineScope()

    var currentName by remember(playlist.id) { mutableStateOf(playlist.name ?: "") }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    val sortBy = DesktopSortSettings.playlistSongsSortByState.value
    val sortOrder = DesktopSortSettings.playlistSongsSortOrderState.value
    val reorderEnabled = sortBy == PlaylistSongSortBy.Position && sortOrder == SortOrder.Ascending

    // Selezione multipla
    var selectMode by remember(playlist.id) { mutableStateOf(false) }
    val selected = remember(playlist.id) { mutableStateMapOf<String, Song>() }

    fun toggleSelected(song: Song) {
        if (song.id in selected) selected.remove(song.id) else selected[song.id] = song
    }

    LaunchedEffect(playlist.id, sortBy, sortOrder) {
        Database.songsPlaylist(playlist.id, sortBy, sortOrder).collect { entities ->
            songs.clear()
            songs += entities.map { it.song }
            selected.keys.retainAll(songs.map { it.id }.toSet())
        }
    }

    // Filtro "nascondi contenuti AI" (ZoundHub): attivo solo con catalogo pronto.
    val visibleSongs = songs.filterHiddenZoundHubAiDesktop { it.artistsText }

    fun moveSong(song: Song, direction: Int) {
        if (!reorderEnabled) return
        val visibleIdx = visibleSongs.indexOfFirst { it.id == song.id }
        val targetSong = visibleSongs.getOrNull(visibleIdx + direction) ?: return
        val fromIdx = songs.indexOfFirst { it.id == song.id }
        val toIdx = songs.indexOfFirst { it.id == targetSong.id }
        if (fromIdx < 0 || toIdx < 0) return
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val positions = Database.playlistPositions(playlist.id)
                    val fromPos = positions.getOrNull(fromIdx) ?: fromIdx
                    val toPos = positions.getOrNull(toIdx) ?: toIdx
                    Database.move(playlist.id, fromPos, toPos)
                }
            }
        }
    }

    fun moveSongDrag(fromId: String, toId: String) {
        if (!reorderEnabled) return
        val fromIdx = songs.indexOfFirst { it.id == fromId }
        val toIdx = songs.indexOfFirst { it.id == toId }
        if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) return
        val moved = songs.removeAt(fromIdx)
        songs.add(toIdx, moved)
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    val positions = Database.playlistPositions(playlist.id)
                    val fromPos = positions.getOrNull(fromIdx) ?: fromIdx
                    val toPos = positions.getOrNull(toIdx) ?: toIdx
                    Database.move(playlist.id, fromPos, toPos)
                }
            }
        }
    }

    fun removeSong(song: Song) {
        scope.launch(Dispatchers.IO) {
            runCatching { Database.deleteSongFromPlaylist(song.id, playlist.id) }
        }
    }

    val lazyListState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(
        lazyListState = lazyListState,
        scrollThreshold = 40.dp
    ) { from, to ->
        val fromId = from.key as? String
        val toId = to.key as? String
        if (fromId != null && toId != null) moveSongDrag(fromId, toId)
    }

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Top,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(state = lazyListState) {
            item(key = "header") {
                PlaylistHeaderRow(
                    playlist = playlist,
                    currentName = currentName,
                    songCount = visibleSongs.size,
                    onPlayAll = if (onPlayCollection != null && visibleSongs.isNotEmpty()) {
                        { onPlayCollection(visibleSongs.toList(), visibleSongs.first()) }
                    } else null,
                    onRenameClick = { showRename = true },
                    onDeleteClick = { showDelete = true }
                )
            }
            item(key = "controls") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                ) {
                    // ControlBar: solo ordinamento (stile Android)
                    DesktopControlBar {
                        DesktopSortControl(
                            selected = sortBy,
                            options = PlaylistSongSortBy.entries.map { it to it.desktopLabel() },
                            sortOrder = sortOrder,
                            onSelect = {
                                DesktopSortSettings.setPlaylistSongsSortBy(it)
                                selectMode = false
                                selected.clear()
                            },
                            onToggleOrder = {
                                DesktopSortSettings.togglePlaylistSongsSortOrder()
                                selectMode = false
                                selected.clear()
                            }
                        )
                    }

                    // Barra azioni / selezione
                    if (selectMode) {
                        SelectionToolbar(
                            selectedCount = selected.size,
                            totalCount = visibleSongs.size,
                            onSelectAll = { selected.putAll(visibleSongs.associateBy { it.id }) },
                            onDeselectAll = { selected.clear() },
                            onAddToPlaylist = {
                                DesktopPlaylistUi.requestAddSongsToPlaylist(
                                    selected.values.toList(),
                                    currentName
                                )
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
                                enabled = visibleSongs.isNotEmpty()
                            ) {
                                DesktopPlaylistUi.requestAddSongsToPlaylist(visibleSongs, currentName)
                            }
                            Spacer(Modifier.weight(1f))
                            DesktopActionPill(
                                icon = Icons.Filled.CheckCircle,
                                label = ds("local.select"),
                                enabled = visibleSongs.isNotEmpty(),
                                primary = false
                            ) { selectMode = true }
                        }
                    }
                }
            }

            itemsIndexed(
                items = visibleSongs,
                key = { _, song -> song.id }
            ) { index, song ->
                val baseActions = rememberSongContextActions(
                    title = song.title,
                    videoId = song.id,
                    onPlay = { onSongClick(song) },
                    onAddToQueue = { onAddToQueue(song) },
                    songForPlaylist = song
                )
                val extraActions = buildList {
                    if (reorderEnabled && index > 0) add(
                        ContextMenuAction(
                            label = ds("playlist.action.move_up"),
                            icon = Icons.Filled.ArrowUpward,
                            onClick = { moveSong(song, -1) }
                        )
                    )
                    if (reorderEnabled && index < visibleSongs.lastIndex) add(
                        ContextMenuAction(
                            label = ds("playlist.action.move_down"),
                            icon = Icons.Filled.ArrowDownward,
                            onClick = { moveSong(song, 1) }
                        )
                    )
                    add(
                        ContextMenuAction(
                            label = ds("playlist.action.remove_song"),
                            icon = Icons.Filled.PlaylistRemove,
                            destructive = true,
                            onClick = { removeSong(song) }
                        )
                    )
                }
                ReorderableItem(
                    state = reorderableState,
                    key = song.id
                ) { isDragging ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .background(
                                if (isDragging) RiPlayAccent.copy(alpha = 0.10f)
                                else Color.Transparent,
                                RoundedCornerShape(10.dp)
                            )
                    ) {
                        if (selectMode) {
                            SelectionCheck(
                                checked = song.id in selected,
                                onToggle = { toggleSelected(song) },
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                        if (reorderEnabled && !selectMode) {
                            Icon(
                                imageVector = Icons.Filled.DragHandle,
                                contentDescription = ds("sort.position"),
                                tint = RiPlayText.copy(alpha = 0.4f),
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .size(20.dp)
                                    .draggableHandle()
                            )
                        }
                        SongItem(
                            title = song.title,
                            authors = song.artistsText,
                            duration = song.durationText,
                            thumbnailSizeDp = 50.dp,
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
                            thumbnailContent = {
                                song.thumbnailUrl?.let { LoadImage(it) }
                            },
                            onAddToQueue = if (selectMode) null else ({ onAddToQueue(song) }),
                            contextActions = if (selectMode) emptyList() else baseActions + extraActions,
                            metadataBadge = { SongTypeBadge(song) }
                        )
                    }
                }
            }
            item(key = "bottom") {
                Spacer(modifier = Modifier.height(layoutColumnBottomSpacer))
            }
        }
    }

    if (showRename) {
        PlaylistNameDialog(
            title = ds("playlist.action.rename"),
            initial = currentName,
            confirmLabel = ds("playlist.action.save"),
            onDismiss = { showRename = false },
            onConfirm = { name ->
                showRename = false
                currentName = name
                scope.launch(Dispatchers.IO) {
                    runCatching { Database.updatePlaylistName(name, playlist.id) }
                }
            }
        )
    }
    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = {
                Text(
                    text = ds("playlist.action.delete"),
                    color = RiPlayText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = ds("playlist.delete.confirm", "name" to currentName),
                    color = RiPlayText.copy(alpha = 0.7f),
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                DesktopTextButton(
                    onClick = {
                        showDelete = false
                        scope.launch(Dispatchers.IO) {
                            runCatching {
                                Database.clearPlaylist(playlist.id)
                                Database.delete(playlist.copy(name = currentName))
                            }
                        }
                        onDeleted()
                    }
                ) {
                    Text(ds("playlist.action.delete"), color = Color(0xFFFF6B6B), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                DesktopTextButton(onClick = { showDelete = false }) {
                    Text(ds("common.cancel"), color = RiPlayText.copy(alpha = 0.7f))
                }
            }
        )
    }
}


@Composable
private fun PlaylistHeaderRow(
    playlist: Playlist,
    currentName: String,
    songCount: Int,
    onPlayAll: (() -> Unit)?,
    onRenameClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .fillMaxWidth()
    ) {
        Text(
            text = "${currentName.ifBlank { playlist.name ?: "" }} ($songCount)",
            style = TextStyle(
                fontSize = typography.titleSmall.fontSize,
                color = RiPlayText,
                textAlign = TextAlign.Start
            ),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (onPlayAll != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(RiPlayAccent.copy(alpha = 0.15f))
                        .clickable(onClick = onPlayAll)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = RiPlayAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = ds("playlist.action.play_all"),
                        color = RiPlayAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(RiPlayText.copy(alpha = 0.08f))
                    .clickable(onClick = onRenameClick)
                    .padding(7.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = ds("playlist.action.rename"),
                    tint = RiPlayText.copy(alpha = 0.8f),
                    modifier = Modifier.size(16.dp)
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(RiPlayText.copy(alpha = 0.08f))
                    .clickable(onClick = onDeleteClick)
                    .padding(7.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = ds("playlist.action.delete"),
                    tint = Color(0xFFFF6B6B),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

