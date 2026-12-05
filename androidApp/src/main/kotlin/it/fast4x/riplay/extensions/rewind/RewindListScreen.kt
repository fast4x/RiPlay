package it.fast4x.riplay.extensions.rewind

import android.annotation.SuppressLint
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.LocalPlayerAwareWindowInsets
import it.fast4x.riplay.R
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.ui.components.themed.HeaderWithIcon
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.px
import it.fast4x.riplay.extensions.rewind.utils.getRewindYears
import it.fast4x.riplay.extensions.rewind.utils.rewindYearBrush
import it.fast4x.riplay.ui.items.RewindItem
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.LazyListContainer

@ExperimentalTextApi
@UnstableApi
@SuppressLint("SuspiciousIndentation")
@ExperimentalFoundationApi
@ExperimentalAnimationApi
@Composable
fun RewindListScreen(
    navController: NavController
) {

    val thumbnailSizeDp = Dimensions.thumbnails.album + 24.dp
    val thumbnailSizePx = thumbnailSizeDp.px

    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value

//    val navigationBarPosition by rememberPreference(
//        NAVIGATION_BAR_POSITION.key,
//        NavigationBarPosition.Bottom
//    )
    val navigationBarPosition = appSettings.navigationBarPosition

    //val showSearchTab by rememberPreference(SHOW_SEARCH_TAB.key, false)
    val showSearchTab = appSettings.showSearchTab

    val lazyGridState = rememberLazyGridState()

    //val disableScrollingText by rememberPreference(DISABLE_SCROLLING_TEXT.key, false)
    val disableScrollingText = appearanceSettings.disableScrollingText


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
            //.padding(WindowInsets.navigationBars.asPaddingValues().calculateTopPadding())
    ) {

        /***************/
        getRewindYears(10).let { years ->
            LazyListContainer(
                state = lazyGridState,
            ) {
                LazyVerticalGrid(
                    state = lazyGridState,
                    columns = GridCells.Adaptive(Dimensions.thumbnails.album + 24.dp),
                    contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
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
                            title = stringResource(R.string.rewinds),
                            iconId = R.drawable.stat_year,
                            enabled = true,
                            showIcon = !showSearchTab,
                            modifier = Modifier,
                            onClick = {},
                            navController = navController
                        )

                    }

                    items(
                        items = years,
                        key = { it }
                    ) { year ->
                        RewindItem(
                            name = year.toString(),
                            showName = false,
                            thumbnailSizeDp = thumbnailSizeDp,
                            thumbnailContent = {
                                // Static gradient (one draw call): the previous live
                                // AGSL shader compiled a program for every tile and
                                // animated all of them at every frame, which froze
                                // the screen and crashed on devices with a broken
                                // shader compiler.
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(rewindYearBrush(year))
                                ) {
                                    Text(
                                        text = year.toString(),
                                        color = colorPalette().text,
                                        fontSize = 40.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.Center,
                                        lineHeight = 60.sp,
                                        modifier = Modifier.align(Alignment.Center)
                                    )
                                }
                            },
                            modifier = Modifier
                                .animateItem(
                                    fadeInSpec = null,
                                    fadeOutSpec = null
                                )
                                .clickable(
                                    onClick = { navController.navigate(route = "${NavRoutes.rewind.name}/${year}") }
                                ),
                            disableScrollingText = disableScrollingText,
                            alternative = true,
                        )
                    }
                    if (years.isEmpty()) {
                        item(
                            key = "empty",
                            contentType = 1,
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            Text(
                                text = stringResource(R.string.rw_no_rewinds_yet),
                                color = colorPalette().textDisabled,
                                fontSize = 16.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 32.dp)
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
