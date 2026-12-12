package it.fast4x.riplay.ui.screens.home.homepages

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import it.fast4x.environment.models.bodies.NextBody
import it.fast4x.environment.requests.HomePage
import it.fast4x.environment.requests.chartsPageComplete
import it.fast4x.environment.requests.discoverPage
import it.fast4x.environment.requests.relatedPage
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.LocalPlayerAwareWindowInsets
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.R
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.enums.PlayEventsType
import it.fast4x.riplay.enums.UiType
import it.fast4x.riplay.data.models.Artist
import it.fast4x.riplay.data.models.PlaylistPreview
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.enums.BlacklistType
import it.fast4x.riplay.enums.HomePageSection
import it.fast4x.riplay.enums.HomeType
import it.fast4x.riplay.ui.components.LocalGlobalSheetState
import it.fast4x.riplay.ui.components.PullToRefreshBox
import it.fast4x.riplay.ui.components.themed.HeaderWithIcon
import it.fast4x.riplay.ui.components.themed.MultiFloatingActionsContainer
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.px
import it.fast4x.riplay.ui.screens.welcome.WelcomeMessage
import it.fast4x.riplay.utils.isLandscape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.ui.screens.settings.isYtLoggedIn
import it.fast4x.riplay.utils.isLocal
import it.fast4x.riplay.ui.components.ButtonsRow
import it.fast4x.riplay.ui.components.themed.IconButton
import androidx.compose.ui.draw.alpha
import it.fast4x.riplay.extensions.appviewmodel.rememberIsNetworkConnected
import it.fast4x.riplay.ui.components.themed.OfflineBanner
import it.fast4x.riplay.utils.HomeDataCache
import it.fast4x.riplay.utils.isBlacklisted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import timber.log.Timber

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
fun HomePageMixed(
    navController: NavController,
    onAlbumClick: (String) -> Unit,
    onArtistClick: (String) -> Unit,
    onPlaylistClick: (String) -> Unit,
    onSearchClick: () -> Unit,
    onMoodAndGenresClick: (mood: Environment.Mood.Item) -> Unit,
    onChipClick: (chip: Environment.Chip) -> Unit,
    onSettingsClick: () -> Unit
) {
    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val binder = LocalPlayerServiceBinder.current
    val menuState = LocalGlobalSheetState.current
    val windowInsets = LocalPlayerAwareWindowInsets.current
    val playEventType = appSettings.playEventsType
    val isOnline = rememberIsNetworkConnected()

    var trending by remember { mutableStateOf<Song?>(null) }

    var relatedPage by remember { mutableStateOf<Environment.RelatedPage?>(null) }

    var discoverPage by remember { mutableStateOf<Environment.DiscoverPage?>(null) }

    var homePage by remember { mutableStateOf<HomePage?>(null) }

    var chartsPage by remember { mutableStateOf<Environment.ChartsPage?>(null) }
    var chartsPageInit by remember { mutableStateOf<Environment.ChartsPage?>(null) }

    var preferitesArtists by remember { mutableStateOf<List<Artist>>(emptyList()) }

    var localMonthlyPlaylists by remember { mutableStateOf<List<PlaylistPreview>>(emptyList()) }
    LaunchedEffect(Unit) {
        Database.monthlyPlaylistsPreview("").collect { localMonthlyPlaylists = it }
    }

    val showRelatedAlbums = appSettings.showRelatedAlbums
    val showSimilarArtists = appSettings.showSimilarArtists
    val showNewAlbumsArtists = appSettings.showNewAlbumsArtists
    val showPlaylistMightLike = appSettings.showPlaylistMightLike
    val showMoodsAndGenres = appSettings.showMoodsAndGenres
    val showNewAlbums = appSettings.showNewAlbums
    val showMonthlyPlaylistInQuickPicks = appSettings.showMonthlyPlaylistInQuickPicks
    val showTips = appSettings.showTips
    val showCharts = appSettings.showCharts
    val showListenerLevels = appSettings.showListenerLevels
    val refreshScope = rememberCoroutineScope()

    val selectedCountryCode = appSettings.selectedCountryCode

    val parentalControlEnabled = appSettings.parentalControlEnabled

    val blacklisted = remember {
        // Tutte le tipologie: le sezioni Home contengono brani, album, artisti
        // e playlist, ognuno con la propria entry di blacklist.
        Database.blacklisted(BlacklistType.entries.map { it.name })
    }.collectAsState(initial = null, context = Dispatchers.IO)

    val loadDataMutex = Mutex()

    suspend fun loadData() {
        loadDataMutex.withLock {
            try {
                withContext(Dispatchers.IO) {
                    // Ripristina la cache persistente (Home disponibile all'avvio/offline).
                    HomeDataCache.restoreFromDiskIfNeeded()

                    // 1. Charts
                    if (showCharts) {
                        val countryChanged = HomeDataCache.lastCountryCode != selectedCountryCode.name

                        if (chartsPage == null || countryChanged) {
                            // Provo a leggere dalla cache se il paese non è cambiato
                            if (!countryChanged && HomeDataCache.chartsPage != null) {
                                chartsPage = HomeDataCache.chartsPage
                            } else {
                                // Chiamata API con .getOrNull()
                                val result = Environment.chartsPageComplete(countryCode = selectedCountryCode.name).getOrNull()
                                chartsPage = result
                                // Salvo in cache solo se la chiamata ha avuto successo
                                if (result != null) {
                                    HomeDataCache.chartsPage = result
                                    HomeDataCache.lastCountryCode = selectedCountryCode.name
                                }
                            }
                        }
                    }

                    // 2. Controllo se è necessario caricare i dati
                    val needsLoading = homePage == null ||
                            ((showNewAlbums || showNewAlbumsArtists || showMoodsAndGenres) && discoverPage == null) ||
                            relatedPage == null

                    if (!needsLoading) return@withContext

                    // 3. Play Events
                    when (playEventType) {
                        PlayEventsType.MostPlayed -> {
                            val songs = Database.trending(3).distinctUntilChanged().first()
                            val song = songs.firstOrNull { item ->
                                !blacklisted.value.isBlacklisted(BlacklistType.Song, item.id) &&
                                        !blacklisted.value.isBlacklisted(BlacklistType.Video, item.id)
                            }
                            val songId = if (song?.isLocal == true) song.mediaId else song?.id

                            if (relatedPage == null || trending?.id != song?.id || trending?.mediaId != song?.id) {
                                // Leggo dalla cache se la canzone corrisponde
                                if (HomeDataCache.relatedPage != null && HomeDataCache.trending?.id == song?.id) {
                                    relatedPage = HomeDataCache.relatedPage
                                } else {
                                    // Chiamata API con .getOrNull()
                                    val result = Environment.relatedPage(
                                        NextBody(videoId = (songId ?: "HZnNt9nnEhw"))
                                    )?.getOrNull()
                                    relatedPage = result
                                    if (result != null) {
                                        HomeDataCache.relatedPage = result
                                    }
                                }
                            }
                            trending = song
                            HomeDataCache.trending = trending
                        }

                        PlayEventsType.LastPlayed, PlayEventsType.CasualPlayed -> {
                            val numSongs = if (playEventType == PlayEventsType.LastPlayed) 3 else 50
                            val songs = Database.lastPlayed(numSongs).distinctUntilChanged().first()
                            val song = (if (playEventType == PlayEventsType.LastPlayed) songs
                            else songs.shuffled()).firstOrNull { item ->
                                !blacklisted.value.isBlacklisted(BlacklistType.Song, item.id) &&
                                        !blacklisted.value.isBlacklisted(BlacklistType.Video, item.id)
                            }
                            val songId = if (song?.isLocal == true) song.mediaId else song?.id

                            if (relatedPage == null || trending?.id != song?.id || trending?.mediaId != song?.id) {
                                // Leggo dalla cache se la canzone corrisponde
                                if (HomeDataCache.relatedPage != null && HomeDataCache.trending?.id == song?.id) {
                                    relatedPage = HomeDataCache.relatedPage
                                } else {
                                    // Chiamata API con .getOrNull()
                                    val result = Environment.relatedPage(
                                        NextBody(videoId = (songId ?: "HZnNt9nnEhw"))
                                    )?.getOrNull()
                                    relatedPage = result
                                    if (result != null) {
                                        HomeDataCache.relatedPage = result
                                    }
                                }
                            }
                            trending = song
                            HomeDataCache.trending = trending
                        }
                    }

                    // 4. Discover Page
                    if (showNewAlbums || showNewAlbumsArtists || showMoodsAndGenres) {
                        if (discoverPage == null && HomeDataCache.discoverPage != null) {
                            discoverPage = HomeDataCache.discoverPage
                        } else if (discoverPage == null) {
                            // Chiamata API con .getOrNull()
                            val result = Environment.discoverPage(appSettings.languageApp.code, appSettings.contentCountry.code).getOrNull()
                            discoverPage = result
                            if (result != null) {
                                HomeDataCache.discoverPage = result
                            }
                        }
                    }

                    // 5. Home Page
                    if (homePage == null && HomeDataCache.homePage != null) {
                        homePage = HomeDataCache.homePage
                    } else if (homePage == null) {
                        // Chiamata API con .getOrNull()
                        val result = EnvironmentExt.getHomePage(setLogin = isYtLoggedIn()).getOrNull()
                        homePage = result
                        if (result != null) {
                            HomeDataCache.homePage = result
                        }
                    }
                    HomeDataCache.persistToDisk()
                }
            } catch (e: Exception) {
                Timber.e("Explore loadData failed: ${e.message}")
            }
        }
    }

    var refreshing by remember { mutableStateOf(false) }

    fun refresh() {
        if (refreshing) return
        trending = null
        refreshScope.launch(Dispatchers.IO) {
            refreshing = true
            loadData()
            delay(500)
            refreshing = false
        }
    }

    LaunchedEffect(Unit, playEventType, selectedCountryCode) {
        loadData()
    }


    LaunchedEffect(Unit) {
        Database.preferitesArtistsByName().collect { preferitesArtists = it }
    }

    val songThumbnailSizeDp = Dimensions.thumbnails.song
    val songThumbnailSizePx = songThumbnailSizeDp.px
    val albumThumbnailSizeDp = 108.dp
    val albumThumbnailSizePx = albumThumbnailSizeDp.px
    val artistThumbnailSizeDp = 92.dp
    val artistThumbnailSizePx = artistThumbnailSizeDp.px
    val playlistThumbnailSizeDp = 108.dp
    val playlistThumbnailSizePx = playlistThumbnailSizeDp.px

    val scrollState = rememberScrollState()
    val quickPicksLazyGridState = rememberLazyGridState()
    val moodAngGenresLazyGridState = rememberLazyGridState()
    val chartsPageSongLazyGridState = rememberLazyGridState()
    val chartsPageArtistLazyGridState = rememberLazyGridState()
    val chipsLazyGridState = rememberLazyGridState()

    val endPaddingValues = windowInsets.only(WindowInsetsSides.End).asPaddingValues()

    val sectionTextModifier = Modifier
        .padding(horizontal = 16.dp)
        .padding(top = 24.dp, bottom = 8.dp)
        .padding(endPaddingValues)

    val showSearchTab = appSettings.showSearchTab

    val hapticFeedback = LocalHapticFeedback.current

    val disableScrollingText = appearanceSettings.disableScrollingText

    val buttonsList = listOf(
        HomePageSection.Home to HomePageSection.Home.textName
    ).toMutableList().apply {
        add(HomePageSection.ForYou to HomePageSection.ForYou.textName)
        add(HomePageSection.Other to HomePageSection.Other.textName)
    }


    var homePageSection by rememberSaveable { mutableStateOf(HomePageSection.Home) }
    val homeType = appSettings.homeType

    val scope = rememberCoroutineScope()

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

                Row (
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, end = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        WelcomeMessage()
                    }

                    IconButton(
                        modifier = Modifier
                            .size(24.dp),
                        icon = when (homeType) {
                            HomeType.Tabbed -> R.drawable.singlepage
                            else -> R.drawable.multipage
                        },
                        onClick = {
                            scope.launch {
                                appSettingsManager.updateSettings(
                                    appSettingsManager.activeSettings.value.copy(homeType = when (homeType) {
                                        HomeType.Tabbed -> HomeType.Classic
                                        else ->  HomeType.Tabbed
                                    })
                                )
                            }
                        },
                        color = colorPalette().text,
                    )
                }

                if (homeType == HomeType.Tabbed) {
                    ButtonsRow(
                        buttons = buttonsList,
                        currentValue = homePageSection,
                        onValueUpdate = {
                            homePageSection = it
                        },
                        modifier = Modifier.padding(all = 12.dp)
                    )
                }

// START SECTION HOME



    AnimatedVisibility(
        visible = homePageSection == HomePageSection.Home || homeType == HomeType.Classic
    ) {
        HomePageMixedSections(
            navController = navController,
            showListenerLevels = showListenerLevels,
            showTips = showTips,
            onAlbumClick = onAlbumClick,
            onArtistClick = onArtistClick,
            onPlaylistClick = onPlaylistClick,
            playlistThumbnailSizeDp = playlistThumbnailSizeDp,
            playlistThumbnailSizePx = playlistThumbnailSizePx,
            disableScrollingText = disableScrollingText,
            endPaddingValues = endPaddingValues,
            menuState = menuState,
            onPlayEventTypeClick = {
                scope.launch {
                    appSettingsManager.updateSettings(
                        appSettingsManager.activeSettings.value.copy(playEventsType = it)
                    )
                }
            },
            binder = binder,
            trending = trending,
            relatedInit = relatedPage,
            discoverPageInit = discoverPage,
            playEventType = playEventType,
            quickPicksLazyGridState = quickPicksLazyGridState,
            songThumbnailSizeDp = songThumbnailSizeDp,
            songThumbnailSizePx = songThumbnailSizePx,
            hapticFeedback = hapticFeedback,
            itemInHorizontalGridWidth = itemInHorizontalGridWidth,
            preferitesArtists = preferitesArtists,
            showNewAlbumsArtists = showNewAlbumsArtists,
            showNewAlbums = showNewAlbums,
            sectionTextModifier = sectionTextModifier,
            albumThumbnailSizeDp = albumThumbnailSizeDp,
            albumThumbnailSizePx = albumThumbnailSizePx,
            showRelatedAlbums = showRelatedAlbums,
            showSimilarArtists = showSimilarArtists,
            artistThumbnailSizeDp = artistThumbnailSizeDp,
            artistThumbnailSizePx = artistThumbnailSizePx,
            showPlaylistMightLike = showPlaylistMightLike,
            blacklisted = blacklisted
        )
    }

// END SECTION HOME

//START SECTION MOOD AND GENRES

    AnimatedVisibility(
        visible = homePageSection == HomePageSection.Other || homeType == HomeType.Classic
    ) {
        MoodAndGenresPart(
            homePageInit = homePage,
            chipsLazyGridState = chipsLazyGridState,
            endPaddingValues = endPaddingValues,
            onChipClick = onChipClick,
            showMoodsAndGenres = showMoodsAndGenres,
            discoverPageInit = discoverPage,
            navController = navController,
            moodAndGenresLazyGridState = moodAngGenresLazyGridState,
            onMoodAndGenresClick = onMoodAndGenresClick,
            playlistThumbnailSizeDp = playlistThumbnailSizeDp,
            playlistThumbnailSizePx = playlistThumbnailSizePx,
            disableScrollingText = disableScrollingText,
            showMonthlyPlaylistInQuickPicks = showMonthlyPlaylistInQuickPicks,
            localMonthlyPlaylists = localMonthlyPlaylists,
            moodAngGenresLazyGridState = moodAngGenresLazyGridState,
            showCharts = showCharts,
            chartsPageInit = chartsPage,
            selectedCountryCode = selectedCountryCode,
            menuState = menuState,
            onSelectCountryCode = {
                refreshScope.launch {
                    appSettingsManager.updateSettings(
                        appSettingsManager.activeSettings.value.copy(selectedCountryCode = it)
                    )
                }
            },
            onPlaylistClick = onPlaylistClick,
            chartsPageSongLazyGridState = chartsPageSongLazyGridState,
            parentalControlEnabled = parentalControlEnabled,
            songThumbnailSizeDp = songThumbnailSizeDp,
            songThumbnailSizePx = songThumbnailSizePx,
            binder = binder,
            itemWidth = itemWidth,
            chartsPageArtistLazyGridState = chartsPageArtistLazyGridState,
            onArtistClick = onArtistClick,
            blacklisted = blacklisted
        )
    }

// END SECTION MOOD AND GENRES

// START SECTION FOR YOU

                AnimatedVisibility(
                    visible = homePageSection == HomePageSection.ForYou || homeType == HomeType.Classic
                ) {
                    ForYouPart(
                        homePageInit = homePage,
                        endPaddingValues = endPaddingValues,
                        disableScrollingText = disableScrollingText,
                        navController = navController,
                        albumThumbnailSizeDp = albumThumbnailSizeDp,
                        albumThumbnailSizePx = albumThumbnailSizePx,
                        binder = binder,
                        artistThumbnailSizeDp = artistThumbnailSizeDp,
                        artistThumbnailSizePx = artistThumbnailSizePx,
                        playlistThumbnailSizeDp = playlistThumbnailSizeDp,
                        playlistThumbnailSizePx = playlistThumbnailSizePx,
                        blacklisted = blacklisted,
                        //relatedPageResult = relatedPageResult,
                    )
                }
// END SECTION FOR YOU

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


