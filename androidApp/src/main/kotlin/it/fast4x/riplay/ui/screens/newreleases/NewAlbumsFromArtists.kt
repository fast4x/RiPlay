package it.fast4x.riplay.ui.screens.newreleases

import it.fast4x.riplay.ui.components.atelier.AtelierType

import android.annotation.SuppressLint
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import it.fast4x.riplay.extensions.persist.persist
import it.fast4x.environment.Environment
import it.fast4x.environment.requests.discoverPageNewAlbums
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.R
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.data.models.Artist
import it.fast4x.riplay.ui.components.themed.HeaderWithIcon
import it.fast4x.riplay.ui.items.AlbumItem
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.px
import it.fast4x.riplay.ui.styling.center
import it.fast4x.riplay.extensions.smoothloader.LoaderScreen
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.LazyListContainer

@ExperimentalTextApi
@UnstableApi
@SuppressLint("SuspiciousIndentation")
@ExperimentalFoundationApi
@ExperimentalAnimationApi
@Composable
fun NewAlbumsFromArtists(
    navController: NavController
) {
    var discoverPage by persist<Result<Environment.DiscoverPageAlbums>>("home/discoveryAlbums")

    LoaderScreen(show = discoverPage == null)

    LaunchedEffect(Unit) {
        discoverPage = Environment.discoverPageNewAlbums()
    }

    var preferitesArtists by remember { mutableStateOf<List<Artist>>(emptyList()) }
    LaunchedEffect(Unit) {
        Database.preferitesArtistsByName().collect { preferitesArtists = it }
    }

    val thumbnailSizeDp = Dimensions.thumbnails.album + 24.dp
    val thumbnailSizePx = thumbnailSizeDp.px

    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value


    val navigationBarPosition = appSettings.navigationBarPosition

    val showSearchTab = appSettings.showSearchTab

    val lazyGridState = rememberLazyGridState()

    val disableScrollingText = appearanceSettings.disableScrollingText

    // Lista derivata (non persistita e senza accumulo): in precedenza il
    // codice faceva `newReleaseAlbumsFiltered += album` DENTRO la composizione,
    // duplicando gli album ad ogni recomposition e facendo crescere la lista
    // salvata in modo indefinito.
    val favoriteArtistNames = remember(preferitesArtists) {
        preferitesArtists.mapNotNull { it.name?.trim()?.lowercase() }.toSet()
    }

    val newReleaseAlbumsFiltered = remember(discoverPage, favoriteArtistNames) {
        discoverPage
            ?.getOrNull()
            ?.newReleaseAlbums
            .orEmpty()
            .filter { album ->
                album.authors.orEmpty().any { author ->
                    author.name?.trim()?.lowercase()?.let { it in favoriteArtistNames } == true
                }
            }
            .distinctBy { it.key }
            .sortedByDescending { it.year?.toIntOrNull() ?: 0 }
    }


    Column(
        modifier = Modifier
            .background(colorPalette().background0)
            //.fillMaxSize()
            .fillMaxHeight()
            .fillMaxWidth(
                if (navigationBarPosition == NavigationBarPosition.Left ||
                    navigationBarPosition == NavigationBarPosition.Top ||
                    navigationBarPosition == NavigationBarPosition.Bottom
                ) 1f
                else Dimensions.contentWidthRightBar
            )
    ) {

        /***************/
        if (discoverPage?.getOrNull() != null) {
            LazyListContainer(
                state = lazyGridState,
            ) {
                LazyVerticalGrid(
                    state = lazyGridState,
                    columns = GridCells.Adaptive(Dimensions.thumbnails.album + 24.dp),
                    //contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
                    modifier = Modifier
                        .background(colorPalette().background0)
                    //.fillMaxSize()
                ) {
                    item(
                        key = "header",
                        contentType = 0,
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        HeaderWithIcon(
                            title = stringResource(R.string.new_albums_of_your_artists),
                            iconId = R.drawable.search,
                            enabled = true,
                            showIcon = !showSearchTab,
                            modifier = Modifier,
                            onClick = {},
                            navController = navController
                        )

                    }

                    if (newReleaseAlbumsFiltered.isNotEmpty()) {
                        items(
                            items = newReleaseAlbumsFiltered,
                            key = { it.key }) {
                            AlbumItem(
                                album = it,
                                thumbnailSizePx = thumbnailSizePx,
                                thumbnailSizeDp = thumbnailSizeDp,
                                alternative = true,
                                modifier = Modifier
                                    .animateItem()
                                    .clickable(onClick = {
                                        navController.navigate(route = "${NavRoutes.album.name}/${it.key}")
                                    }),
                                disableScrollingText = disableScrollingText
                            )
                        }
                    } else {
                        item(
                            key = "noAlbums",
                            contentType = 0,
                        ) {
                            BasicText(
                                text = stringResource(R.string.there_are_no_new_releases_for_your_favorite_artists),
                                style = AtelierType.cardTitle.copy(color = colorPalette().textSecondary).center,
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .padding(all = 16.dp)
                            )
                        }
                    }
                    item(
                        key = "footer",
                        contentType = 0,
                    ) {
                        Spacer(modifier = Modifier.height(Dimensions.bottomSpacer))
                    }
                }
            }

        }
        /***************/


    }

}
