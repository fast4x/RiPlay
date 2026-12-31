package it.fast4x.riplay.extensions.rewind

import androidx.compose.runtime.remember

import it.fast4x.riplay.ui.components.themed.rememberAndroidPressScale

import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.foundation.interaction.MutableInteractionSource

import androidx.compose.foundation.LocalIndication

import android.annotation.SuppressLint
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.LocalPlayerAwareWindowInsets
import it.fast4x.riplay.R
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.extensions.rewind.ui.RewindYearCardContent
import it.fast4x.riplay.extensions.rewind.utils.getRewindYears
import it.fast4x.riplay.ui.components.atelier.AtelierTheme
import it.fast4x.riplay.ui.components.atelier.AtelierType
import it.fast4x.riplay.ui.components.atelier.atelierColorsFromApp
import it.fast4x.riplay.ui.components.atelier.atelierShapes
import it.fast4x.riplay.ui.components.themed.HeaderWithIcon
import it.fast4x.riplay.ui.items.RewindItem
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.utils.LazyListContainer
import it.fast4x.riplay.utils.colorPalette

@ExperimentalTextApi
@UnstableApi
@SuppressLint("SuspiciousIndentation")
@ExperimentalFoundationApi
@ExperimentalAnimationApi
@Composable
fun RewindListScreen(
    navController: NavController
) {
    val thumbnailSizeDp = Dimensions.thumbnails.album + 28.dp

    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val navigationBarPosition = appSettings.navigationBarPosition
    val showSearchTab = appSettings.showSearchTab
    val disableScrollingText = appearanceSettings.disableScrollingText
    val lazyGridState = rememberLazyGridState()

    AtelierTheme(atelierColorsFromApp(colorPalette()), atelierShapes()) {
        Column(
            modifier = Modifier
                .background(colorPalette().background0)
                .fillMaxHeight()
                .fillMaxWidth(
                    if ((navigationBarPosition == NavigationBarPosition.Left) ||
                        (navigationBarPosition == NavigationBarPosition.Top) ||
                        (navigationBarPosition == NavigationBarPosition.Bottom)
                    ) 1f
                    else Dimensions.contentWidthRightBar
                )
        ) {
            getRewindYears(10).let { years ->
                LazyListContainer(
                    state = lazyGridState,
                ) {
                    LazyVerticalGrid(
                        state = lazyGridState,
                        columns = GridCells.Adaptive(thumbnailSizeDp),
                        contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.background(colorPalette().background0)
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
                            val interactionSource = remember { MutableInteractionSource() }
                            val pressScale = rememberAndroidPressScale(
                                interactionSource = interactionSource,
                                pressedScale = 0.95f
                            )
                            RewindItem(
                                name = year.toString(),
                                showName = false,
                                thumbnailSizeDp = thumbnailSizeDp,
                                thumbnailContent = {
                                    RewindYearCardContent(year = year)
                                },
                                modifier = Modifier
                                    .animateItem(
                                        fadeInSpec = null,
                                        fadeOutSpec = null
                                    )
                                    .graphicsLayer {
                                        scaleX = pressScale
                                        scaleY = pressScale
                                    }
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = LocalIndication.current
                                    ) {
                                        navController.navigate(route = "${NavRoutes.rewind.name}/$year")
                                    },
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
                                    style = AtelierType.body,
                                    color = colorPalette().textDisabled,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 48.dp)
                                )
                            }
                        }

                        item(
                            key = "footer",
                            contentType = 0,
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            Spacer(modifier = Modifier.height(Dimensions.bottomSpacer))
                        }
                    }
                }
            }
        }
    }
}
