package it.fast4x.riplay.ui.pages
import it.fast4x.riplay.ui.theme.RiPlayText
import it.fast4x.riplay.ui.components.ContextMenuAction
import it.fast4x.riplay.ui.components.DesktopControlBar
import it.fast4x.riplay.ui.components.DesktopPlaylistUi
import it.fast4x.riplay.ui.components.DesktopSortControl
import it.fast4x.riplay.ui.components.RiPlayContextMenu

import it.fast4x.riplay.i18n.ds

import it.fast4x.riplay.enums.AlbumSortBy
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.fast4x.environment.EnvironmentExt
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Album
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.items.AlbumItem
import it.fast4x.riplay.items.filterHiddenZoundHubAiDesktop
import it.fast4x.riplay.styling.Dimensions.albumThumbnailSize
import it.fast4x.riplay.styling.Dimensions.layoutColumnBottomSpacer
import it.fast4x.riplay.utils.DesktopSortSettings
import it.fast4x.riplay.utils.asSong
import it.fast4x.riplay.utils.desktopLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumsPage(
    onAlbumClick: (Album) -> Unit
) {
    val albums = remember { SnapshotStateList<Album>() }
    val scope = rememberCoroutineScope()

    val sortBy = DesktopSortSettings.albumSortByState.value
    val sortOrder = DesktopSortSettings.albumSortOrderState.value

    LaunchedEffect(sortBy, sortOrder) {
        Database.albums(sortBy, sortOrder).collect {
            // il Flow emette la lista COMPLETA ad ogni emissione:
            // senza clear ogni emissione duplicava tutti gli album
            albums.clear()
            albums += it
        }
    }

    // Filtro "nascondi contenuti AI" (ZoundHub): attivo solo con catalogo pronto.
    val visibleAlbums = albums.filterHiddenZoundHubAiDesktop { it.authorsText }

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
                        text = ds("page.albums", "n" to visibleAlbums.size),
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
                            options = AlbumSortBy.entries.map { it to it.desktopLabel() },
                            sortOrder = sortOrder,
                            onSelect = { DesktopSortSettings.setAlbumSortBy(it) },
                            onToggleOrder = { DesktopSortSettings.toggleAlbumSortOrder() }
                        )
                    }
                }
            }
            itemsIndexed(
                items = visibleAlbums,
                key = { _, album -> album.id }
            ) { index, album ->
                val actions = listOf(
                    ContextMenuAction(
                        label = ds("playlist.action.open"),
                        icon = Icons.Filled.PlayArrow,
                        onClick = { onAlbumClick(album) }
                    ),
                    ContextMenuAction(
                        label = ds("albums.action.add_to_playlist"),
                        icon = Icons.Filled.PlaylistAdd,
                        onClick = {
                            scope.launch {
                                val songs = loadAlbumSongsForDialog(album.id)
                                if (songs.isNotEmpty()) {
                                    DesktopPlaylistUi.requestAddSongsToPlaylist(songs, album.title)
                                }
                            }
                        }
                    )
                )
                RiPlayContextMenu(
                    actions = actions,
                    modifier = Modifier.animateItem()
                ) {
                    AlbumItem(
                        album = album,
                        alternative = false,
                        showAuthors = true,
                        yearCentered = false,
                        thumbnailSizeDp = albumThumbnailSize,
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .padding(vertical = 4.dp)
                            .combinedClickable(
                                onLongClick = {},
                                onClick = { onAlbumClick(album) }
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

/**
 * Recupera i brani di un album per "Aggiungi a playlist": stessa sorgente
 * della pagina album (EnvironmentExt.getAlbum) con fallback sul db locale.
 */
private suspend fun loadAlbumSongsForDialog(albumId: String): List<Song> = withContext(Dispatchers.IO) {
    val remote = runCatching {
        EnvironmentExt.getAlbum(albumId).getOrNull()
            ?.songs
            ?.map { it.asSong }
            ?.distinctBy { it.id }
    }.getOrNull()
    if (!remote.isNullOrEmpty()) return@withContext remote
    runCatching { Database.albumSongsList(albumId) }.getOrDefault(emptyList())
}

