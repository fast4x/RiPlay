package it.fast4x.riplay.ui.screens.home

import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import it.fast4x.riplay.BuildConfig
import it.fast4x.riplay.Dependencies
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.commonutils.LOCAL_KEY_PREFIX
import it.fast4x.riplay.R
import it.fast4x.riplay.data.models.toUiChip
import it.fast4x.riplay.enums.CheckUpdateState
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.data.models.toUiMood
import it.fast4x.riplay.enums.HomePageMode
import it.fast4x.riplay.extensions.appviewmodel.rememberIsNetworkConnected
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.extensions.updater.UpdateDialog
import kotlinx.coroutines.launch
import it.fast4x.riplay.ui.components.ScreenContainer
import it.fast4x.riplay.ui.screens.home.homepages.HomePageOnline
import it.fast4x.riplay.ui.screens.home.homepages.HomePageMixed
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.utils.CheckForNewVersion
import it.fast4x.riplay.utils.HomeDataCache
import it.fast4x.riplay.utils.appContext
import kotlinx.serialization.ExperimentalSerializationApi
import timber.log.Timber


@OptIn(ExperimentalMaterial3Api::class)
@ExperimentalMaterialApi
@ExperimentalTextApi
@ExperimentalFoundationApi
@ExperimentalAnimationApi
@ExperimentalComposeUiApi
@ExperimentalSerializationApi
@UnstableApi
@Composable
fun HomeScreen(
    navController: NavController,
    miniPlayer: @Composable () -> Unit = {},
    openTabFromShortcut: Int
) {
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsState().value

    val recommendationService = Dependencies.application.recommendationService

    var showNewversionDialog by rememberSaveable { mutableStateOf(true) }

    val checkUpdateState = appSettings.checkUpdateState

    val isNetworkConnected = rememberIsNetworkConnected()

    // Blocca offline le navigazioni dalla Home (item "disattivati") mostrando un messaggio,
    // senza impedire lo scroll dei contenuti in cache.
    val offlineGuard: (() -> Unit) -> Unit = { action ->
        if (isNetworkConnected) action()
        else SmartMessage(appContext().resources.getString(R.string.no_connection), context = appContext(), type = PopupType.Error)
    }

    val coroutineScope = rememberCoroutineScope()

    val openTabFromShortcut1 by remember{
        mutableIntStateOf(openTabFromShortcut)
    }

    Timber.d("HomeScreen appSettings.homeScreenTabIndex ${appSettings.homeScreenTabIndex} openTabFromShortcut1 $openTabFromShortcut1")

    var tabIndex = appSettings.homeScreenTabIndex
    LaunchedEffect(Unit,appSettings.homeScreenTabIndex) {
        tabIndex = appSettings.homeScreenTabIndex
    }

    val offlineModeEnabled = appSettings.offlineModeEnabled
    LaunchedEffect(Unit, offlineModeEnabled) {
        if (offlineModeEnabled) {
            // Se c'è una Home in cache la mostriamo anche offline; altrimenti fallback su Songs.
            HomeDataCache.restoreFromDiskIfNeeded()
            if (!HomeDataCache.hasData()) {
                appSettingsManager.updateSettings(
                    appSettingsManager.activeSettings.value.copy(
                        homeScreenTabIndex = 1
                    )
                )
            }
        }
    }

    val isEnabledMusicIdentifier = appSettings.enableMusicIdentifier

    val transitionEffect = appSettings.transitionEffect

    val homePageType = appSettings.homePageType

    if (tabIndex == -2) navController.navigate(NavRoutes.search.name)
    if (tabIndex == -3) {
        if (isEnabledMusicIdentifier)
            navController.navigate(NavRoutes.musicIdentifier.name)
        else {
            navController.navigate(NavRoutes.home.name)
            SmartMessage("Music Identifier is disabled", context = LocalContext.current)
        }
    }


    ScreenContainer(
        navController,
        tabIndex,
        {
            coroutineScope.launch {
                appSettingsManager.updateSettings(
                    appSettingsManager.activeSettings.value.copy(homeScreenTabIndex = it)
                )
            }
            Timber.d("HomeScreen clicked  homeScreenTabIndex = $it in db = ${appSettingsManager.activeSettings.value.homeScreenTabIndex}")
        },
        miniPlayer = miniPlayer,
        transitionEffect = transitionEffect,
        navBarContent = { Item ->

            Item(0, stringResource(R.string.home), R.drawable.home, true)
            Item(1, stringResource(R.string.songs), R.drawable.musical_notes, true)
            Item(2, stringResource(R.string.artists), R.drawable.music_artist, true)
            Item(3, stringResource(R.string.albums), R.drawable.music_album, true)
            Item(4, stringResource(R.string.playlists), R.drawable.music_library, true)

        }
    ) { currentTabIndex ->

            when (currentTabIndex) {
                0 -> when(homePageType) {
                    HomePageMode.Mixed -> HomePageMixed(
                        onAlbumClick = {
                            offlineGuard { navController.navigate(route = "${NavRoutes.album.name}/$it") }
                        },
                        onArtistClick = {
                            offlineGuard { navController.navigate(route = "${NavRoutes.artist.name}/$it") }
                        },
                        onPlaylistClick = {
                            offlineGuard { navController.navigate(route = "${NavRoutes.playlist.name}/$it") }
                        },
                        onSearchClick = {
                            offlineGuard { navController.navigate(NavRoutes.search.name) }
                        },
                        onMoodAndGenresClick = { mood ->
                            offlineGuard {
                                navController.currentBackStackEntry?.savedStateHandle?.set(
                                    "mood",
                                    mood.toUiMood()
                                )
                                navController.navigate(NavRoutes.mood.name)
                            }
                        },
                        onChipClick = { chip ->
                            offlineGuard {
                                navController.currentBackStackEntry?.savedStateHandle?.set(
                                    "chip",
                                    chip.toUiChip()
                                )
                                navController.navigate(route = NavRoutes.chip.name)
                            }
                        },
                        onSettingsClick = {
                            navController.navigate(NavRoutes.settings.name)
                        },
                        navController = navController
                    )

                    HomePageMode.Online -> HomePageOnline(
                        recommendationService = recommendationService,
                        onAlbumClick = {
                            offlineGuard { navController.navigate(route = "${NavRoutes.album.name}/$it") }
                        },
                        onArtistClick = {
                            offlineGuard { navController.navigate(route = "${NavRoutes.artist.name}/$it") }
                        },
                        onPlaylistClick = {
                            offlineGuard { navController.navigate(route = "${NavRoutes.playlist.name}/$it") }
                        },
                        onSearchClick = {
                            offlineGuard { navController.navigate(NavRoutes.search.name) }
                        },
                        onMoodAndGenresClick = { mood ->
                            offlineGuard {
                                navController.currentBackStackEntry?.savedStateHandle?.set(
                                    "mood",
                                    mood.toUiMood()
                                )
                                navController.navigate(NavRoutes.mood.name)
                            }
                        },
                        onChipClick = { chip ->
                            offlineGuard {
                                navController.currentBackStackEntry?.savedStateHandle?.set(
                                    "chip",
                                    chip.toUiChip()
                                )
                                navController.navigate(route = NavRoutes.chip.name)
                            }
                        },
                        onSettingsClick = {
                            navController.navigate(NavRoutes.settings.name)
                        },
                        navController = navController
                    )

                    /*
                    HomePageMode.Local -> HomePageLocal(
                            recommendationService = recommendationService,
                            onAlbumClick = {
                                navController.navigate(route = "${NavRoutes.album.name}/$it")
                            },
                            onArtistClick = {
                                navController.navigate(route = "${NavRoutes.artist.name}/$it")
                            },
                            onPlaylistClick = {
                                navController.navigate(route = "${NavRoutes.playlist.name}/$it")
                            },
                            onSearchClick = {
                                navController.navigate(NavRoutes.search.name)
                            },
                            onMoodAndGenresClick = { mood ->
                                navController.currentBackStackEntry?.savedStateHandle?.set(
                                    "mood",
                                    mood.toUiMood()
                                )
                                navController.navigate(NavRoutes.mood.name)
                            },
                            onChipClick = { chip ->
                                navController.currentBackStackEntry?.savedStateHandle?.set(
                                    "chip",
                                    chip.toUiChip()
                                )
                                navController.navigate(route = NavRoutes.chip.name)
                            },
                            onSettingsClick = {
                                navController.navigate(NavRoutes.settings.name)
                            },
                            navController = navController
                        )

                     */

                }



                1 -> HomeSongs(
                    navController = navController,
                    onSearchClick = {
                        navController.navigate(NavRoutes.search.name)
                    },
                    onSettingsClick = {
                        navController.navigate(NavRoutes.settings.name)
                    }
                )

                2 -> HomeArtists(
                    navController = navController,
                    onArtistClick = {
                        if (!it.id.startsWith(LOCAL_KEY_PREFIX))
                            navController.navigate(route = "${NavRoutes.artist.name}/${it.id}")
                        else navController.navigate(route = "${NavRoutes.onDeviceArtist.name}/${it.id}")
                    },
                    onSearchClick = {
                        navController.navigate(NavRoutes.search.name)
                    },
                    onSettingsClick = {
                        navController.navigate(NavRoutes.settings.name)
                    }
                )

                3 -> HomeAlbums(
                    navController = navController,
                    onAlbumClick = {
                        if (!it.id.startsWith(LOCAL_KEY_PREFIX))
                            navController.navigate(route = "${NavRoutes.album.name}/${it.id}")
                        else navController.navigate(route = "${NavRoutes.onDeviceAlbum.name}/${it.id}")
                    },
                    onSearchClick = {
                        navController.navigate(NavRoutes.search.name)
                    },
                    onSettingsClick = {
                        navController.navigate(NavRoutes.settings.name)
                    }
                )

                4 -> HomePlaylists(
                    navController = navController,
                    onPlaylistClick = {
                        if (!it.isOnDevice)
                            navController.navigate(route = "${NavRoutes.localPlaylist.name}/${it.playlist.id}")
                        else
                            navController.navigate(route = "${NavRoutes.onDevicePlaylist.name}/${it.folder?.replace("/", "$")}")
                    },
                    onSearchClick = {
                        navController.navigate(NavRoutes.search.name)
                    },
                    onSettingsClick = {
                        navController.navigate(NavRoutes.settings.name)
                    }

                )

            }
    }


    if (BuildConfig.FLAVOR == "full" && showNewversionDialog) {
        if (checkUpdateState == CheckUpdateState.Enabled)
            UpdateDialog(onClose = { showNewversionDialog = false })

        if (checkUpdateState == CheckUpdateState.OnlyCheck)
            CheckForNewVersion(
                onDismiss = {},
                onClose = { showNewversionDialog = false },
                onNoUpdateAvailable = {}
            )

    }

}
