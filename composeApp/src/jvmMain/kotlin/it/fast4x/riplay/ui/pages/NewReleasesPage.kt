package it.fast4x.riplay.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.environment.Environment
import it.fast4x.environment.requests.discoverPage
import it.fast4x.riplay.i18n.ds
import it.fast4x.riplay.items.AlbumItem
import it.fast4x.riplay.ui.components.EmptyState
import it.fast4x.riplay.ui.components.RiPlayAccent
import it.fast4x.riplay.ui.components.SkeletonList
import it.fast4x.riplay.ui.theme.RiPlayText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * NUOVE USCITE (parita' desktop di NewReleasesScreen/NewAlbums Android):
 * griglia degli album appena usciti forniti da Environment.discoverPage
 * (stessa sorgente della sezione "New releases" di YouTube Music).
 * Click su una copertina = dettaglio album.
 */
@Composable
fun NewReleasesPage(
    onAlbumClick: (String) -> Unit
) {
    var loading by remember { mutableStateOf(true) }
    var albums by remember { mutableStateOf<List<Environment.AlbumItem>>(emptyList()) }
    var reloadTick by remember { mutableStateOf(0) }

    LaunchedEffect(reloadTick) {
        loading = true
        val result = withContext(Dispatchers.IO) {
            runCatching { Environment.discoverPage("", "").getOrNull()?.newReleaseAlbums }.getOrNull()
                .orEmpty()
                .distinctBy { it.key }
        }
        albums = result
        loading = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            loading && albums.isEmpty() -> SkeletonList(rows = 8)
            albums.isEmpty() -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                EmptyState(
                    icon = Icons.Filled.NewReleases,
                    title = ds("newreleases.empty.title"),
                    subtitle = ds("newreleases.empty.desc")
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(RiPlayAccent.copy(alpha = 0.15f))
                        .clickable { reloadTick++ }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        tint = RiPlayAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.padding(horizontal = 3.dp))
                    Text(
                        text = ds("newreleases.retry"),
                        color = RiPlayAccent,
                        fontSize = 12.sp
                    )
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 150.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                        ) {
                            Text(
                                text = ds("nav.new_releases"),
                                style = typography.titleLarge,
                                color = RiPlayText
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(RiPlayText.copy(alpha = 0.08f))
                                    .clickable { reloadTick++ }
                                    .padding(7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = ds("newreleases.retry"),
                                    tint = RiPlayText.copy(alpha = 0.75f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    items(
                        items = albums,
                        key = { it.key }
                    ) { album ->
                        AlbumItem(
                            album = album,
                            thumbnailSizeDp = 142.dp,
                            alternative = true,
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .clickable { onAlbumClick(album.key) }
                        )
                    }
                    item(key = "bottom", span = { GridItemSpan(maxLineSpan) }) {
                        Spacer(Modifier.height(40.dp))
                    }
                }
            }
        }
    }
}