package it.fast4x.riplay.extensions.rewind

import it.fast4x.riplay.ui.components.themed.rememberAndroidPressScale

import androidx.compose.ui.graphics.graphicsLayer

import androidx.compose.foundation.interaction.MutableInteractionSource

import androidx.compose.foundation.LocalIndication

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import it.fast4x.riplay.extensions.rewind.ui.RewindSwipeCue
import it.fast4x.riplay.extensions.rewind.ui.RewindTextPrimary
import it.fast4x.riplay.extensions.rewind.ui.RewindTextSecondary
import it.fast4x.riplay.extensions.rewind.ui.RewindYearCardContent
import it.fast4x.riplay.extensions.rewind.ui.rewindAccentForYear
import it.fast4x.riplay.extensions.rewind.utils.getRewindYears
import it.fast4x.riplay.extensions.smoothloader.LoaderScreen
import it.fast4x.riplay.extensions.visualbitmap.VisualBitmapCreator
import it.fast4x.riplay.ui.components.atelier.AtelierSectionHeading
import it.fast4x.riplay.ui.components.atelier.AtelierTheme
import it.fast4x.riplay.ui.components.atelier.AtelierType
import it.fast4x.riplay.ui.components.atelier.atelierColorsFromApp
import it.fast4x.riplay.ui.components.atelier.atelierShapes
import it.fast4x.riplay.ui.items.RewindItem
import it.fast4x.riplay.utils.colorPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar


@Composable
fun DynamicRewindSlide(slide: RewindSlide, isPageActive: Boolean) {
    SequentialAnimationContainer(year = slide.year) {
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
    }
}

@Composable
fun RewindScreen(year: Int? = null) {
    val factory = remember(year) {
        RewindViewModelFactory(year)
    }
    val viewModel = viewModel<RewindViewModel>(
        key = "rewind_${year ?: "default"}",
        factory = factory,
    )

    val state by viewModel.uiState.collectAsState()
    val pages = getRewindSlides(state)
    val pagerState = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()

    var autoSwipe by remember { mutableStateOf(false) }
    val autoSwipeDelay by remember { mutableLongStateOf(5000L) }
    val accent = remember(state.year) { rewindAccentForYear(state.year ?: 0).primary }

    AtelierTheme(atelierColorsFromApp(colorPalette()), atelierShapes()) {
        if (!state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        // Edge taps are observed on the ancestor of the pager without consuming
                        // the gesture, so HorizontalPager keeps receiving every drag.
                        if (pages.size > 1) {
                            Modifier.pointerInput(pages.size) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val up = waitForUpOrCancellation()
                                    if (up == null || up.isConsumed || down.isConsumed) {
                                        return@awaitEachGesture
                                    }

                                    val width = size.width.toFloat()
                                    val edgeWidth = width * 0.28f
                                    when {
                                        down.position.x <= edgeWidth -> {
                                            val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                            if (prev != pagerState.currentPage) {
                                                scope.launch { pagerState.animateScrollToPage(prev) }
                                            }
                                        }
                                        down.position.x >= width - edgeWidth -> {
                                            val next = (pagerState.currentPage + 1)
                                                .coerceAtMost(pages.lastIndex)
                                            if (next != pagerState.currentPage) {
                                                scope.launch { pagerState.animateScrollToPage(next) }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Modifier
                        }
                    )
            ) {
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
                        controlsModifier = Modifier
                            .navigationBarsPadding()
                            .padding(start = 8.dp, bottom = 6.dp)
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

                // Modern top segmented story progress bar
                if (pages.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(pages.size) { index ->
                            val isPast = index < pagerState.currentPage
                            val isCurrent = index == pagerState.currentPage
                            var segmentFilled by remember(pagerState.currentPage, autoSwipe, index) {
                                mutableStateOf(isPast || (isCurrent && !autoSwipe))
                            }
                            LaunchedEffect(pagerState.currentPage, autoSwipe, index) {
                                if (isCurrent && autoSwipe) {
                                    segmentFilled = true
                                }
                            }
                            val fill by animateFloatAsState(
                                targetValue = if (segmentFilled) 1f else 0f,
                                animationSpec = if (isCurrent && autoSwipe) {
                                    tween(durationMillis = autoSwipeDelay.toInt(), easing = LinearEasing)
                                } else {
                                    tween(durationMillis = 240)
                                },
                                label = "storySegment$index",
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.20f))
                                    .clickable {
                                        scope.launch { pagerState.animateScrollToPage(index) }
                                    }
                            ) {
                                if (fill > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(fill)
                                            .clip(CircleShape)
                                            .background(if (isCurrent) accent else Color.White.copy(alpha = 0.85f))
                                    )
                                }
                            }
                        }
                    }
                }

                // Shared directional swipe cue (above the page counter, outside shared screenshots)
                if (pages.size > 1) {
                    val isFirstPage = pagerState.currentPage == 0
                    val isLastPage = pagerState.currentPage == pages.lastIndex
                    val cueText = when {
                        isFirstPage -> stringResource(R.string.rw_swipe_to_get_started)
                        isLastPage -> stringResource(R.string.rw_swipe_back)
                        else -> stringResource(R.string.rw_swipe_to_continue)
                    }
                    RewindSwipeCue(
                        text = cueText,
                        accent = accent,
                        showBackArrow = !isFirstPage,
                        showForwardArrow = !isLastPage,
                        onBackClick = {
                            val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                            if (prev != pagerState.currentPage) {
                                scope.launch { pagerState.animateScrollToPage(prev) }
                            }
                        },
                        onForwardClick = {
                            val next = (pagerState.currentPage + 1).coerceAtMost(pages.lastIndex)
                            if (next != pagerState.currentPage) {
                                scope.launch { pagerState.animateScrollToPage(next) }
                            }
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 52.dp),
                    )
                }

                // Compact page counter pill (bottom-center)
                if (pages.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 14.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "${(pagerState.currentPage + 1).toString().padStart(2, '0')} / ${pages.size.toString().padStart(2, '0')}",
                            style = AtelierType.caption.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp,
                            ),
                            color = RewindTextSecondary,
                        )
                    }
                }

                // Sleek auto-swipe play/pause pill (bottom-end)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = 16.dp, bottom = 10.dp)
                        .clip(CircleShape)
                        .background(
                            if (autoSwipe) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.12f)
                        )
                        .border(
                            width = 1.dp,
                            color = if (autoSwipe) accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.18f),
                            shape = CircleShape,
                        )
                        .clickable { autoSwipe = !autoSwipe }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        painter = painterResource(if (autoSwipe) R.drawable.pause else R.drawable.play),
                        contentDescription = "Auto swipe",
                        tint = if (autoSwipe) accent else RewindTextPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (autoSwipe) "AUTO" else "PLAY",
                        style = AtelierType.overline.copy(
                            fontSize = 10.sp,
                            letterSpacing = 1.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = RewindTextPrimary,
                    )
                }
            }
        } else {
            LoaderScreen()
        }
    }
}


@Composable
fun HomepageRewind(
    showIfEndOfYear: Boolean = false,
    navController: NavController,
    playlistThumbnailSizeDp: Dp,
    endPaddingValues: PaddingValues,
    disableScrollingText: Boolean,
) {
    if (showIfEndOfYear && (Calendar.getInstance()[Calendar.MONTH] in 3..<11)) return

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
                key = { it },
            ) { year ->
                val interactionSource = remember { MutableInteractionSource() }
                val pressScale = rememberAndroidPressScale(
                    interactionSource = interactionSource,
                    pressedScale = 0.95f
                )
                RewindItem(
                    name = year.toString(),
                    showName = false,
                    thumbnailSizeDp = playlistThumbnailSizeDp,
                    thumbnailContent = {
                        RewindYearCardContent(year = year)
                    },
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = null,
                            fadeOutSpec = null,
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
        }
    }
}
