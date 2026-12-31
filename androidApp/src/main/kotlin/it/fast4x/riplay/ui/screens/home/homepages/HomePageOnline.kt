package it.fast4x.riplay.ui.screens.home.homepages

import it.fast4x.riplay.ui.components.StaggeredReveal

import it.fast4x.riplay.ui.components.atelier.AtelierSectionHeading

import android.annotation.SuppressLint
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import it.fast4x.environment.Environment
import it.fast4x.environment.EnvironmentExt
import it.fast4x.environment.requests.discoverPage
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.LocalPlayerAwareWindowInsets
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.R
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.enums.UiType
import it.fast4x.riplay.enums.BlacklistType
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.extensions.experimental.recommendationstrategy.service.RecommendationService
import it.fast4x.riplay.extensions.listenerlevel.HomepageListenerLevelBadges
import it.fast4x.riplay.ui.components.LocalGlobalSheetState
import it.fast4x.riplay.ui.components.PullToRefreshBox
import it.fast4x.riplay.ui.components.themed.HeaderWithIcon
import it.fast4x.riplay.ui.components.themed.MultiFloatingActionsContainer
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.px
import it.fast4x.riplay.utils.isLandscape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.ui.screens.settings.isYtLoggedIn
import it.fast4x.riplay.extensions.rewind.HomepageRewind
import it.fast4x.riplay.extensions.smoothloader.Loader
import it.fast4x.riplay.ui.components.themed.ChipItemColored
import it.fast4x.riplay.ui.components.themed.MoodItemColored
import it.fast4x.riplay.ui.components.atelier.AtelierHomeGreeting
import it.fast4x.riplay.ui.components.atelier.AtelierOnlineSection
import it.fast4x.riplay.ui.components.atelier.AtelierTheme
import it.fast4x.riplay.ui.components.atelier.atelierShapes
import it.fast4x.riplay.ui.components.atelier.atelierColorsFromApp
import it.fast4x.riplay.ui.components.themed.rememberZoundHubAiHiddenPredicate
import it.fast4x.riplay.ui.components.themed.zoundHubArtistNames
import androidx.compose.ui.draw.alpha
import it.fast4x.riplay.extensions.appviewmodel.rememberIsNetworkConnected
import it.fast4x.riplay.ui.components.themed.OfflineBanner
import it.fast4x.riplay.utils.HomeDataCache
import it.fast4x.riplay.utils.isBlacklisted
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

@ExperimentalSerializationApi
@OptIn(ExperimentalMaterial3Api::class)
@ExperimentalMaterialApi
@ExperimentalTextApi
@SuppressLint("SuspiciousIndentation", "UnusedBoxWithConstraintsScope")
@ExperimentalFoundationApi
@ExperimentalAnimationApi
@ExperimentalComposeUiApi
@UnstableApi
@Composable
fun HomePageOnline(
    navController: NavController,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit,
    onSearchClick: () -> Unit,
    onMoodAndGenresClick: (mood: Environment.Mood.Item) -> Unit,
    onChipClick: (chip: Environment.Chip) -> Unit,
    onSettingsClick: () -> Unit,
    recommendationService: RecommendationService
) {
    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val appSettingsIsInitialized = appSettingsManager.isInitialized
    //Timber.d("HOME-GATE loaded=${appSettingsIsInitialized}")
    val binder = LocalPlayerServiceBinder.current
    val menuState = LocalGlobalSheetState.current
    val windowInsets = LocalPlayerAwareWindowInsets.current
    val playEventType = appSettings.playEventsType
    val isOnline = rememberIsNetworkConnected()

    // usata per i mood ed i generi
    var discoverPage by remember { mutableStateOf(HomeDataCache.discoverPage) }
    var homePage by remember { mutableStateOf(HomeDataCache.homePage) }

    val showMoodsAndGenres = appSettings.showMoodsAndGenres
    val showListenerLevels = appSettings.showListenerLevels
    val refreshScope = rememberCoroutineScope()

    val blacklisted = remember {
        // Tutte le tipologie: le sezioni Home contengono brani, album, artisti
        // e playlist, ognuno con la propria entry di blacklist.
        Database.blacklisted(BlacklistType.entries.map { it.name })
    }.collectAsState(initial = null, context = Dispatchers.IO)

    val loadDataMutex = Mutex()

    suspend fun loadData() {
        loadDataMutex.withLock {
            //Timber.d("HOME-LOAD start: cache home=${HomeDataCache.homePage != null} discover=${HomeDataCache.discoverPage != null}")
            try {
                withContext(Dispatchers.IO) {
                    // Ripristina la cache persistente (Home disponibile all'avvio/offline).
                    HomeDataCache.restoreFromDiskIfNeeded()

                    //  Leggo  dalla cache, POI la chiamata
                    if (homePage == null && HomeDataCache.homePage != null) {
                        homePage = HomeDataCache.homePage
                    }

                    if (homePage == null) {

                        var attempt = 0
                        while (homePage == null && attempt < 3) {
//                            Timber.d(
//                                "HOME-ATTEMPT scope=${coroutineContext[CoroutineName]?.name} " +
//                                        "active=${coroutineContext[Job]?.isActive}"
//                            )

                            try {
                                homePage = EnvironmentExt.getHomePage(setLogin = isYtLoggedIn())
//                                .onFailure {
//                                    Timber.e(it, "HOME-LOAD homePage attempt $attempt failed")
//                                }
                                    .getOrNull()
                            } catch (e: CancellationException) {
                                // SE questo scope era serviceScope e il service è stato ricreato nel frattempo,
                                // IL SERVIZIO NUOVO ha uno scope nuovo: logga l'identità del service corrente:
                                Timber.d("HOME-CANCELLATION — serviceScope.isActive=${binder?.serviceScope?.coroutineContext?.isActive}")
                                throw e
                            }
                            attempt++
                            if (homePage == null && attempt < 3) {
                                //Timber.d("HOME-LOAD empty (attempt $attempt), retrying")
                                delay((500L * attempt).milliseconds)   // backoff: 500, 1000, 2000ms
                            }
                        }
                        HomeDataCache.homePage = homePage


//                        Timber.d("HOME-LOAD isYtLoggedIn=${isYtLoggedIn()}")
//                        val result = EnvironmentExt.getHomePage(setLogin = isYtLoggedIn()).getOrNull()
//                        homePage = result
//                        HomeDataCache.homePage = result
//                        Timber.d("HOME-LOAD api result: ${result != null}, err=${EnvironmentExt.getHomePage(setLogin = isYtLoggedIn()).exceptionOrNull()?.message}")
                    }

                    if (showMoodsAndGenres) {
                        if (discoverPage == null && HomeDataCache.discoverPage != null) {
                            discoverPage = HomeDataCache.discoverPage
                        }
                        if (discoverPage == null) {
                            val result = Environment.discoverPage(appSettings.languageApp.code, appSettings.contentCountry.code).getOrNull()
                            //Timber.d("HOME-LOAD discoverPage api result: ${result != null}, err=${Environment.discoverPage(appSettings.languageApp.code, appSettings.contentCountry.code).exceptionOrNull()?.message}")
                            discoverPage = result
                            if (result != null) {
                                HomeDataCache.discoverPage = result
                            }
                        }
                    }
                    // Salva su disco per le prossime aperture (anche offline).
                    HomeDataCache.persistToDisk()
                }
            } catch (e: Exception ) {
                Timber.e(e, "HOME-LOAD FAILED")   // ← l'eccezione INTERA, non solo il messaggio!
            }
            //Timber.d("HOME-LOAD end: home=${homePage != null} discover=${discoverPage != null} related=${relatedPage != null}")
        }
    }

    var refreshing by remember { mutableStateOf(false) }

    fun refresh() {
        if (refreshing) return

        HomeDataCache.clear()

        homePage = null
        discoverPage = null

        refreshScope.launch(Dispatchers.IO) {
            refreshing = true
            loadData()
            delay(500.milliseconds)
            refreshing = false
        }
    }

    LaunchedEffect( appSettingsIsInitialized, playEventType) {
        //Timber.d("HOME-EFFECT start loaded=$appSettingsIsInitialized")
        if (!appSettingsIsInitialized) return@LaunchedEffect

        val playEventChanged = HomeDataCache.lastPlayEventType != playEventType

        if (playEventChanged) {
            HomeDataCache.relatedPage = null
            HomeDataCache.trending = null
            HomeDataCache.lastPlayEventType = playEventType

        }

        loadData()

        if (HomeDataCache.homePage != null) homePage = HomeDataCache.homePage
        if (HomeDataCache.discoverPage != null) discoverPage = HomeDataCache.discoverPage

    }

    val songThumbnailSizeDp = Dimensions.thumbnails.song - 10.dp
    val songThumbnailSizePx = songThumbnailSizeDp.px
    val albumThumbnailSizeDp = Dimensions.thumbnails.album
    val albumThumbnailSizePx = albumThumbnailSizeDp.px
    val artistThumbnailSizeDp = Dimensions.thumbnails.artist
    val artistThumbnailSizePx = artistThumbnailSizeDp.px
    val playlistThumbnailSizeDp = Dimensions.thumbnails.playlist
    val playlistThumbnailSizePx = playlistThumbnailSizeDp.px

    val scrollState = rememberScrollState()
    //val quickPicksLazyGridState = rememberLazyGridState()
    val moodAngGenresLazyGridState = rememberLazyGridState()
    val chipsLazyGridState = rememberLazyGridState()

    val endPaddingValues = windowInsets.only(WindowInsetsSides.End).asPaddingValues()

    val sectionTextModifier = Modifier
        .padding(horizontal = 16.dp)
        .padding(top = 24.dp, bottom = 8.dp)
        .padding(endPaddingValues)

    val showSearchTab = appSettings.showSearchTab

    val hapticFeedback = LocalHapticFeedback.current

    val disableScrollingText = appearanceSettings.disableScrollingText

    // Filtro "nascondi contenuti AI" (ZoundHub): attivo solo con catalogo pronto.
    val zoundHubAiHidden = rememberZoundHubAiHiddenPredicate()


    PullToRefreshBox(
        refreshing = refreshing,
        onRefresh = { refresh() }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth(
                    if (NavigationBarPosition.Right.isCurrent())
                        Dimensions.contentWidthRightBar
                    else
                        1f
                )

        ) {
            val quickPicksLazyGridItemWidthFactor =
                if (isLandscape && maxWidth * 0.475f >= 320.dp) {
                    0.475f
                } else {
                    0.9f
                }
            val itemInHorizontalGridWidth = maxWidth * quickPicksLazyGridItemWidthFactor

            val moodItemWidthFactor =
                if (isLandscape && maxWidth * 0.475f >= 320.dp) 0.475f else 0.9f
            val itemWidth = maxWidth * moodItemWidthFactor

            Column(
                modifier = Modifier
                    .background(colorPalette().background0)
                    .fillMaxHeight()
                    .verticalScroll(scrollState)
                    .alpha(if (isOnline) 1f else 0.55f)
            ) {

                if (!isOnline) OfflineBanner()

                if (UiType.ViMusic.isCurrent())
                    HeaderWithIcon(
                        title = if (!isYtLoggedIn()) stringResource(R.string.quick_picks)
                        else stringResource(R.string.home),
                        iconId = R.drawable.search,
                        enabled = true,
                        showIcon = !showSearchTab,
                        modifier = Modifier,
                        onClick = onSearchClick,
                        navController = navController
                    )

                if (UiType.RiPlay.isCurrent())
                    AtelierTheme(atelierColorsFromApp(colorPalette()), atelierShapes()) {
                        AtelierHomeGreeting()
                    }

                if (showListenerLevels)
                    HomepageListenerLevelBadges(navController)

                HomepageRewind(
                    showIfEndOfYear = true,
                    navController = navController,
                    playlistThumbnailSizeDp = playlistThumbnailSizeDp,
                    endPaddingValues = endPaddingValues,
                    disableScrollingText = disableScrollingText
                )

                homePage?.let { page ->

                    AtelierTheme(atelierColorsFromApp(colorPalette()), atelierShapes()) {
                        page.sections.forEach { section ->
                            if (section.items.isEmpty() || section.items.firstOrNull()?.key == null) return@forEach

                            val visibleItems: List<Environment.Item> = section.items.filterNotNull().filter { item ->
                                !blacklisted.value.isBlacklisted(item) &&
                                    item.zoundHubArtistNames()?.let { zoundHubAiHidden(it) } != true
                            }
                            if (visibleItems.isEmpty()) return@forEach

                            AtelierOnlineSection(
                                section = section,
                                items = visibleItems,
                                binder = binder,
                                navController = navController,
                                menuState = menuState,
                                hapticFeedback = hapticFeedback,
                                disableScrollingText = disableScrollingText,
                            )
                        }
                    }


                    if (showMoodsAndGenres) {
                        if (page.chips?.isNotEmpty() == true) {
                            AtelierTheme(atelierColorsFromApp(colorPalette()), atelierShapes()) {
                                StaggeredReveal(index = 1) {
                                    AtelierSectionHeading(title = stringResource(R.string.mood))
                                }
                            }

                            LazyHorizontalGrid(
                                state = chipsLazyGridState,
                                rows = GridCells.Fixed(4),
                                flingBehavior = ScrollableDefaults.flingBehavior(),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height((songThumbnailSizeDp + Dimensions.itemsVerticalPadding) * 4)
                            ) {
                                items(
                                    items = homePage?.chips?.sortedBy { it.title } ?: emptyList(),
                                    key = { it.endpoint?.params.toString() }
                                ) {
                                    ChipItemColored(
                                        chip = it,
                                        onClick = { it.endpoint?.browseId?.let { _ -> onChipClick(it) } },
                                        modifier = Modifier
                                            .padding(4.dp)
                                    )
                                }
                            }
                        }




                        discoverPage?.let { page ->
                            //Timber.d("HomePage discoverPage: genres ${page.moods.size}")
                            if (page.moods.isNotEmpty()) {
                                AtelierTheme(atelierColorsFromApp(colorPalette()), atelierShapes()) {
                                    StaggeredReveal(index = 2) {
                                        AtelierSectionHeading(
                                        title = stringResource(R.string.genres),
                                        onClick = { navController.navigate(NavRoutes.moodsPage.name) },
                                    )
                                    }
                                }

                                LazyHorizontalGrid(
                                    state = moodAngGenresLazyGridState,
                                    rows = GridCells.Fixed(4),
                                    flingBehavior = ScrollableDefaults.flingBehavior(),
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((songThumbnailSizeDp + Dimensions.itemsVerticalPadding) * 4)
                                ) {
                                    items(
                                        items = page.moods.sortedBy { it.title },
                                        key = { it.endpoint.params ?: it.title }
                                    ) {
                                        MoodItemColored(
                                            mood = it,
                                            onClick = {
                                                it.endpoint.browseId?.let { _ ->
                                                    onMoodAndGenresClick(
                                                        it
                                                    )
                                                }
                                            },
                                            modifier = Modifier
                                                .padding(4.dp)
                                        )
                                    }
                                }
                            }

                        }
                    }
                } ?: Loader() // Se homepage è vuota visualizziamo il loader

                /****** END HOMEPAGE CONTENT *******/

                Spacer(modifier = Modifier.height(Dimensions.bottomSpacer))
            }





            val showFloatingIcon = appSettings.showFloatingIcon
            if (UiType.ViMusic.isCurrent() && showFloatingIcon)
                MultiFloatingActionsContainer(
                    iconId = R.drawable.search,
                    onClick = onSearchClick,
                    onClickSettings = onSettingsClick,
                    onClickSearch = onSearchClick
                )

        }

    }
}


