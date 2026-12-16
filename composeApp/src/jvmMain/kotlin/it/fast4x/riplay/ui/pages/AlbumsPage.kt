package it.fast4x.riplay.ui.pages
import it.fast4x.riplay.ui.theme.RiPlayText

import it.fast4x.riplay.i18n.ds

import it.fast4x.riplay.enums.SortOrder
import it.fast4x.riplay.enums.AlbumSortBy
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
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Album
import it.fast4x.riplay.items.AlbumItem
import it.fast4x.riplay.items.filterHiddenZoundHubAiDesktop
import it.fast4x.riplay.styling.Dimensions.albumThumbnailSize
import it.fast4x.riplay.styling.Dimensions.layoutColumnBottomSpacer

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumsPage(
    onAlbumClick: (Album) -> Unit
) {
    val albums = remember { SnapshotStateList<Album>() }

    LaunchedEffect(Unit) {
        Database.albums(AlbumSortBy.Title, SortOrder.Ascending).collect {
            // STEP 3b: il Flow emette la lista COMPLETA ad ogni emissione:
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
                        //.padding(horizontal = 12.dp)
                        .padding(vertical = 4.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = ds("page.albums", "n" to visibleAlbums.size),
                        style = TextStyle(
                            fontSize = typography.titleSmall.fontSize,
                            //fontWeight = typography.titleSmall.fontWeight,
                            color = RiPlayText,
                            textAlign = TextAlign.Start
                        )

                    )
                }
            }
            itemsIndexed(
                items = visibleAlbums,
                key = { _, album -> album.id }
            ) { index, album ->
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
                            onLongClick = {

                            },
                            onClick = {
                                onAlbumClick(album)
                            }
                        )
                )
            }

            item(key = "bottom") {
                Spacer(modifier = Modifier.height(layoutColumnBottomSpacer))
            }
        }
    }
}