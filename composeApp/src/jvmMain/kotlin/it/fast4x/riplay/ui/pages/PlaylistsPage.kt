package it.fast4x.riplay.ui.pages

import it.fast4x.riplay.ui.components.DesktopTextButton
import it.fast4x.riplay.ui.theme.RiPlayText

import it.fast4x.riplay.i18n.ds

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.environment.Environment
import it.fast4x.environment.models.bodies.BrowseBody
import it.fast4x.environment.requests.playlistPage
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.data.models.PlaylistPreview
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.enums.PlaylistSortBy
import it.fast4x.riplay.enums.SortOrder
import it.fast4x.riplay.i18n.ds
import it.fast4x.riplay.items.PlaylistItem
import it.fast4x.riplay.styling.Dimensions.layoutColumnBottomSpacer
import it.fast4x.riplay.ui.components.ContextMenuAction
import it.fast4x.riplay.ui.components.DesktopPlaylistUi
import it.fast4x.riplay.ui.components.RiPlayAccent
import it.fast4x.riplay.ui.components.RiPlayContextMenu
import it.fast4x.riplay.utils.LoadImage
import it.fast4x.riplay.utils.asSong
import it.fast4x.riplay.utils.completed
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import riplay.composeapp.generated.resources.Res
import riplay.composeapp.generated.resources.library

/**
 * STEP 3b: pagina PLAYLISTS della navigazione desktop in stile Android
 * (equivalente desktop di HomePlaylists/elenco playlist del db).
 * Le playlist arrivano dal database (Database.playlistPreviews ordinate
 * per nome); la thumbnail e' la prima immagine salvata per la playlist
 * (Database.playlistThumbnailUrls, come fa Android) con fallback icona
 * libreria. Il click passa la PlaylistPreview all'app, che apre la
 * schermata YouTube (se c'e' un browseId) oppure i brani della playlist
 * locale.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlaylistsPage(
    onPlaylistClick: (PlaylistPreview) -> Unit
) {
    val playlists = remember { SnapshotStateList<PlaylistPreview>() }
    val scope = rememberCoroutineScope()

    // Gestione playlist locali: nuova / rinomina / elimina
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Playlist?>(null) }
    var deleteTarget by remember { mutableStateOf<Playlist?>(null) }

    LaunchedEffect(Unit) {
        Database.playlistPreviews(PlaylistSortBy.Name, SortOrder.Ascending).collect {
            playlists.clear()
            playlists += it
        }
    }

    val lazyListState = rememberLazyListState()

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Top,
        modifier = Modifier
            .fillMaxSize()
    ) {
        LazyColumn(
            state = lazyListState,
        ) {
            item {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = ds("page.playlists", "n" to playlists.size),
                        style = TextStyle(
                            fontSize = typography.titleSmall.fontSize,
                            color = RiPlayText,
                            textAlign = TextAlign.Start
                        )
                    )
                    // Nuova playlist locale
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(RiPlayAccent.copy(alpha = 0.15f))
                            .clickable { showCreateDialog = true }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = RiPlayAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = ds("playlist.new.title"),
                            color = RiPlayAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            itemsIndexed(
                items = playlists,
                key = { _, preview -> preview.playlist.id }
            ) { index, preview ->
                val localEditable = preview.playlist.isEditable != false &&
                        (preview.playlist.browseId.isNullOrBlank() || !preview.playlist.isYoutubePlaylist)
                val actions = buildList {
                    add(
                        ContextMenuAction(
                            label = ds("playlist.action.open"),
                            icon = Icons.Filled.PlayArrow,
                            onClick = { onPlaylistClick(preview) }
                        )
                    )
                    add(
                        ContextMenuAction(
                            label = ds("playlist.action.add_to_playlist"),
                            icon = Icons.Filled.PlaylistAdd,
                            onClick = {
                                scope.launch {
                                    val songs = loadPlaylistSongsForDialog(preview)
                                    if (songs.isNotEmpty()) {
                                        DesktopPlaylistUi.requestAddSongsToPlaylist(songs, preview.playlist.name)
                                    }
                                }
                            }
                        )
                    )
                    if (localEditable) {
                        add(
                            ContextMenuAction(
                                label = ds("playlist.action.rename"),
                                icon = Icons.Filled.Edit,
                                onClick = { renameTarget = preview.playlist }
                            )
                        )
                        add(
                            ContextMenuAction(
                                label = ds("playlist.action.delete"),
                                icon = Icons.Filled.Delete,
                                destructive = true,
                                onClick = { deleteTarget = preview.playlist }
                            )
                        )
                    }
                }
                RiPlayContextMenu(
                    actions = actions,
                    modifier = Modifier.animateItem()
                ) {
                    PlaylistItem(
                        thumbnailContent = {
                            PlaylistThumbnail(playlistId = preview.playlist.id)
                        },
                        songCount = preview.songCount,
                        name = preview.playlist.name,
                        channelName = null,
                        thumbnailSizeDp = 60.dp,
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(vertical = 4.dp)
                            .combinedClickable(
                                onLongClick = {},
                                onClick = {
                                    onPlaylistClick(preview)
                                }
                            )
                    )
                }
            }

            item(key = "bottom") {
                Spacer(modifier = Modifier.height(layoutColumnBottomSpacer))
            }
        }
    }

    // ── Dialog: nuova playlist ──────────────────────────────────────────
    if (showCreateDialog) {
        PlaylistNameDialog(
            title = ds("playlist.new.title"),
            initial = "",
            confirmLabel = ds("playlist.action.create"),
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                showCreateDialog = false
                scope.launch(Dispatchers.IO) {
                    Database.insert(
                        Playlist(
                            name = name,
                            browseId = null,
                            isYoutubePlaylist = false,
                            isEditable = true
                        )
                    )
                }
            }
        )
    }

    // ── Dialog: rinomina playlist ───────────────────────────────────────
    renameTarget?.let { target ->
        PlaylistNameDialog(
            title = ds("playlist.action.rename"),
            initial = target.name ?: "",
            confirmLabel = ds("playlist.action.save"),
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                renameTarget = null
                scope.launch(Dispatchers.IO) {
                    runCatching { Database.updatePlaylistName(name, target.id) }
                }
            }
        )
    }

    // ── Dialog: conferma eliminazione ───────────────────────────────────
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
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
                    text = ds("playlist.delete.confirm", "name" to (target.name ?: "")),
                    color = RiPlayText.copy(alpha = 0.7f),
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                DesktopTextButton(
                    onClick = {
                        deleteTarget = null
                        scope.launch(Dispatchers.IO) {
                            runCatching {
                                Database.clearPlaylist(target.id)
                                Database.delete(target)
                            }
                        }
                    }
                ) {
                    Text(ds("playlist.action.delete"), color = Color(0xFFFF6B6B), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                DesktopTextButton(onClick = { deleteTarget = null }) {
                    Text(ds("common.cancel"), color = RiPlayText.copy(alpha = 0.7f))
                }
            }
        )
    }
}

/** Dialog con campo di testo per creare o rinominare una playlist. */
@Composable
internal fun PlaylistNameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                color = RiPlayText,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = {
                    Text(
                        text = ds("playlist.new.hint"),
                        color = RiPlayText.copy(alpha = 0.45f),
                        fontSize = 13.sp
                    )
                },
                textStyle = TextStyle(color = RiPlayText, fontSize = 13.sp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RiPlayAccent,
                    unfocusedBorderColor = RiPlayText.copy(alpha = 0.25f),
                    cursorColor = RiPlayAccent
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            DesktopTextButton(
                onClick = { onConfirm(name.trim()) },
                enabled = name.isNotBlank()
            ) {
                Text(confirmLabel, color = RiPlayAccent, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            DesktopTextButton(onClick = onDismiss) {
                Text(ds("common.cancel"), color = RiPlayText.copy(alpha = 0.7f))
            }
        }
    )
}

/**
 * Thumbnail di una playlist dal db (prima immagine salvata), con
 * fallback icona libreria quando la playlist non ha immagini.
 */
@Composable
private fun PlaylistThumbnail(playlistId: Long) {
    val thumbnailUrl by produceState<String?>(initialValue = null, key1 = playlistId) {
        value = withContext(Dispatchers.IO) {
            Database.playlistThumbnailUrls(playlistId).first().firstOrNull()
        }
    }

    if (thumbnailUrl != null) {
        LoadImage(thumbnailUrl!!)
    } else {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(Res.drawable.library),
                colorFilter = ColorFilter.tint(RiPlayText.copy(alpha = 0.6f)),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            )
        }
    }
}

/**
 * Recupera i brani di una playlist per "Aggiungi brani a playlist":
 * playlist YouTube -> playlistPage (+ continuazioni); playlist locale o
 * fallback -> brani salvati nel db.
 */
private suspend fun loadPlaylistSongsForDialog(preview: PlaylistPreview): List<Song> =
    withContext(Dispatchers.IO) {
        val browseId = preview.playlist.browseId
        if (!browseId.isNullOrBlank()) {
            val remote = runCatching {
                Environment.playlistPage(BrowseBody(browseId = browseId))
                    ?.completed()
                    ?.getOrNull()
                    ?.songsPage
                    ?.items
                    ?.map { it.asSong }
                    ?.distinctBy { it.id }
            }.getOrNull()
            if (!remote.isNullOrEmpty()) return@withContext remote
        }
        runCatching { Database.playlistSongs(preview.playlist.id).first() }
            .getOrDefault(emptyList())
    }

