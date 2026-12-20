package it.fast4x.riplay.extensions.rewind

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.ui.components.atelier.AtelierSectionHeading
import it.fast4x.riplay.ui.components.atelier.AtelierTheme
import it.fast4x.riplay.ui.components.atelier.atelierShapes
import it.fast4x.riplay.ui.components.atelier.AtelierType
import it.fast4x.riplay.ui.components.atelier.atelierColorsFromApp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import it.fast4x.riplay.R
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.extensions.rewind.data.RewindSlide
import it.fast4x.riplay.extensions.rewind.data.RewindViewModel
import it.fast4x.riplay.extensions.rewind.data.RewindViewModelFactory
import it.fast4x.riplay.extensions.rewind.data.SequentialAnimationContainer
import it.fast4x.riplay.extensions.rewind.data.getRewindSlides
import it.fast4x.riplay.extensions.rewind.slides.AlbumAchievementSlide
import it.fast4x.riplay.extensions.rewind.slides.AnnualListenerSlide
import it.fast4x.riplay.extensions.rewind.slides.ArtistAchievementSlide
import it.fast4x.riplay.extensions.rewind.slides.IntermediateSlide
import it.fast4x.riplay.extensions.rewind.slides.IntroSlide
import it.fast4x.riplay.extensions.rewind.slides.OutroSlideComposable
import it.fast4x.riplay.extensions.rewind.slides.PlaylistAchievementSlide
import it.fast4x.riplay.extensions.rewind.slides.SongAchievementSlide
import it.fast4x.riplay.extensions.rewind.slides.TopAlbumsSlide
import it.fast4x.riplay.extensions.rewind.slides.TopArtistsSlide
import it.fast4x.riplay.extensions.rewind.slides.TopPlaylistsSlide
import it.fast4x.riplay.extensions.rewind.slides.TopSongsSlide
import it.fast4x.riplay.extensions.rewind.utils.getRewindYears
import it.fast4x.riplay.extensions.rewind.utils.rewindYearBrush
import it.fast4x.riplay.extensions.visualbitmap.VisualBitmapCreator
import it.fast4x.riplay.extensions.smoothloader.LoaderScreen
import it.fast4x.riplay.ui.items.RewindItem
import it.fast4x.riplay.utils.colorPalette
import kotlinx.coroutines.delay
import java.util.Calendar


@Composable
fun DynamicRewindSlide(slide: RewindSlide, isPageActive: Boolean) {
    SequentialAnimationContainer(year = slide.year) {
        //VisualBitmapCreator(modifier = Modifier.fillMaxSize()) {
            when (slide) {
                is RewindSlide.IntroSlide -> IntroSlide(slide, isPageActive)
                is RewindSlide.TopSongs -> TopSongsSlide(slide, isPageActive)
                is RewindSlide.TopAlbums -> TopAlbumsSlide(slide, isPageActive)
                is RewindSlide.TopArtists -> TopArtistsSlide(slide, isPageActive)
                is RewindSlide.TopPlaylists -> TopPlaylistsSlide(slide, isPageActive)
                is RewindSlide.SongAchievement -> SongAchievementSlide(slide, isPageActive)
                is RewindSlide.AlbumAchievement -> AlbumAchievementSlide(slide, isPageActive)
                is RewindSlide.PlaylistAchievement -> PlaylistAchievementSlide(slide, isPageActive)
                is RewindSlide.ArtistAchievement -> ArtistAchievementSlide(slide, isPageActive)
                is RewindSlide.OutroSlide -> OutroSlideComposable(slide, isPageActive)
                is RewindSlide.Intermediate -> IntermediateSlide(slide, isPageActive)
                is RewindSlide.AnnualListener -> AnnualListenerSlide(slide, isPageActive)
            }
        //}
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RewindScreen(year: Int? = null) {

    val factory = remember(year) {
        RewindViewModelFactory(year)
    }
    val viewModel = viewModel<RewindViewModel>(
        key = "rewind_${year ?: "default"}",
        factory = factory
    )

    val state by viewModel.uiState.collectAsState()

    // todo export rewind to pdf

    val pages = getRewindSlides(state)

    val pagerState = rememberPagerState(pageCount = { pages.size })

    var autoSwipe by remember { mutableStateOf(false) }
    val autoSwipeDelay by remember { mutableLongStateOf(5000L) }

    if (!state.isLoading)
        Box(modifier = Modifier.fillMaxSize()) {

            HorizontalPager(
                userScrollEnabled = !autoSwipe,
                state = pagerState,
                beyondViewportPageCount = 0,
                modifier = Modifier.fillMaxSize()
            ) { pageIndex ->
                val slide = pages.getOrNull(pageIndex) ?: return@HorizontalPager
                val isPageActive = pagerState.currentPage == pageIndex
                VisualBitmapCreator(
                    modifier = Modifier.fillMaxSize(),
                    controlsModifier = Modifier.navigationBarsPadding()
                ) {
                    DynamicRewindSlide(
                        slide = slide,
                        isPageActive = isPageActive
                    )
                }
            }


            LaunchedEffect(autoSwipe, pages.size) {
                if (!autoSwipe) return@LaunchedEffect
                while (true) {
                    delay(autoSwipeDelay)
                    val nextPage = pagerState.currentPage + 1
                    if (nextPage >= pagerState.pageCount) {
                        pagerState.animateScrollToPage(0)
                        autoSwipe = false
                        return@LaunchedEffect
                    }
                    pagerState.animateScrollToPage(nextPage)
                }
            }


            Box(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(end = 8.dp, bottom = 8.dp)
                    .align(Alignment.BottomEnd)
            ) {
                Image(
                    painter = painterResource(if (autoSwipe) R.drawable.pause else R.drawable.play),
                    contentDescription = "Auto swipe",
                    colorFilter = ColorFilter.tint(colorPalette().text),
                    modifier = Modifier
                        .size(28.dp)
                        .clickable { autoSwipe = !autoSwipe }
                )
            }
    //        Row(
    //            Modifier
    //                .wrapContentHeight()
    //                .fillMaxWidth()
    //                .align(Alignment.BottomCenter)
    //                .padding(bottom = 46.dp),
    //            horizontalArrangement = Arrangement.Center,
    //            verticalAlignment = Alignment.CenterVertically
    //        ) {
    //            Checkbox(
    //                checked = autoSwipe,
    //                onCheckedChange = { autoSwipe = it },
    //                modifier = Modifier.scale(.7f),
    //                colors = androidx.compose.material3.CheckboxDefaults.colors(
    //                    checkedColor = colorPalette().accent,
    //                    uncheckedColor = colorPalette().textDisabled
    //                )
    //            )
    //            Text(
    //                text = "Auto swipe",
    //                color = colorPalette().accent.copy(alpha = 0.7f),
    //                fontSize = 16.sp,
    //                fontWeight = FontWeight.Medium
    //            )
    //        }

            Row(
                Modifier
                    .wrapContentHeight()
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(pages.size) { iteration ->
                    val color = if (pagerState.currentPage == iteration) Color.White else Color.White.copy(alpha = 0.5f)
                    Box(
                        modifier = Modifier
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(color)
                            .size(8.dp)
                    )
                }
            }
        }
    else LoaderScreen()
}


@Composable
fun HomepageRewind(
    showIfEndOfYear: Boolean = false,
    navController: NavController,
    playlistThumbnailSizeDp: Dp,
    endPaddingValues: PaddingValues,
    disableScrollingText: Boolean
) {
    if (showIfEndOfYear && Calendar.getInstance().get(Calendar.MONTH) < 11) return

    getRewindYears().let { years ->
        if (years.isEmpty()) return@let
        AtelierTheme(atelierColorsFromApp(colorPalette()), atelierShapes()) {
            AtelierSectionHeading(
                title = if (showIfEndOfYear) stringResource(R.string.rw_watch_your_rewind) else stringResource(R.string.rewinds),
                onClick = { navController.navigate(NavRoutes.rewind.name) },
            )
        }

        LazyRow(contentPadding = endPaddingValues) {
            items(
                items = years,
                key = { it }
            ) { year ->
                RewindItem(
                    name = year.toString(),
                    showName = false,
                    thumbnailSizeDp = playlistThumbnailSizeDp,
                    thumbnailContent = {
                        // Static gradient: a live AGSL shader for every tile froze
                        // the home page and crashed on some devices.
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(rewindYearBrush(year))
                        ) {
                            Text(
                                text = year.toString(),
                                color = colorPalette().text,
                                fontFamily = AtelierType.display.fontFamily,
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
        }

    }
}