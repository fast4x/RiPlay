package it.fast4x.riplay.ui.screens.settings

import android.annotation.SuppressLint
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.enums.ArtistNature
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalBackupManager
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.R
import it.fast4x.riplay.enums.CacheType
import it.fast4x.riplay.enums.CoilDiskCacheMaxSize
import it.fast4x.riplay.enums.ExoPlayerCacheLocation
import it.fast4x.riplay.enums.ExoPlayerDiskCacheMaxSize
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.ui.components.themed.CacheSpaceIndicator
import it.fast4x.riplay.ui.components.themed.ConfirmationDialog
import it.fast4x.riplay.ui.components.themed.HeaderIconButton
import it.fast4x.riplay.ui.components.themed.Search
import it.fast4x.riplay.ui.components.themed.HeaderWithIcon
import it.fast4x.riplay.ui.components.themed.InputNumericDialog
import it.fast4x.riplay.ui.components.themed.settingsGroupCard
import it.fast4x.riplay.ui.components.themed.settingsGroupHeader
import it.fast4x.riplay.ui.components.themed.settingsHeaderItem
import it.fast4x.riplay.ui.components.themed.settingsSearchBarItem
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.utils.LazyListContainer
import it.fast4x.riplay.utils.RestartPlayerService
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.extensions.databasebackup.BackupFormat
import it.fast4x.riplay.extensions.databasebackup.BackupUiState
import it.fast4x.riplay.ui.components.themed.DefaultDialog
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.components.themed.formatZoundHubDate
import it.fast4x.zoundhub.ZoundHubCatalogState
import it.fast4x.riplay.extensions.zoundhub.ZoundHubClient
import it.fast4x.riplay.utils.typography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.Date

@SuppressLint("SuspiciousIndentation")
@OptIn(ExperimentalCoilApi::class)
@ExperimentalAnimationApi
@UnstableApi
@Composable
fun DataSettings(
    navController: NavController
) {
    val context = LocalContext.current
    val search = Search.init(alwaysVisible = true)
    val binder = LocalPlayerServiceBinder.current
    val backupViewModel = LocalBackupManager.current
    val backupUiState by backupViewModel.uiState.collectAsState()

    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val coroutineScope = rememberCoroutineScope()
    var restartService by rememberSaveable { mutableStateOf(false) }

    val pauseSearchHistory = appSettings.pauseSearchHistory
    val queriesCount by remember {
        Database.queriesCount().distinctUntilChanged()
    }.collectAsState(initial = 0)

    val pauseListenHistory = appSettings.isPauseListenHistoryEnabled
    val unplayableTracksCount by remember {
        Database.unplayableTracksDao().countAll().distinctUntilChanged()
    }.collectAsState(initial = 0)
    var clearUnplayableTracks by remember { mutableStateOf(false) }
    if (clearUnplayableTracks) {
        ConfirmationDialog(
            text = stringResource(R.string.do_you_really_want_to_clear_all_unplayable_tracks),
            onDismiss = { clearUnplayableTracks = false },
            onConfirm = { coroutineScope.launch { Database.unplayableTracksDao().clearAll() } }
        )
    }

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BackupFormat.MIME_TYPE)
    ) { uri ->
        backupViewModel.performBackup(uri)
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        backupViewModel.performRestore(uri)
    }

    LaunchedEffect(backupUiState) {
        when (val state = backupUiState) {
            is BackupUiState.Success -> {
                SmartMessage(state.message, context = context, durationLong = true, type = PopupType.Success)
                backupViewModel.clearState()
            }
            is BackupUiState.Error -> {
                SmartMessage(state.message, context = context, durationLong = true, type = PopupType.Error)
                backupViewModel.clearState()
            }
            else -> {}
        }
    }

    val coilDiskCacheMaxSize = appSettings.coilDiskCacheMaxSize


    var showCoilCustomDiskCacheDialog by remember { mutableStateOf(false) }
    val coilCustomDiskCache = appSettings.coilCustomDiskCache
    var showExoPlayerCustomDiskCacheDialog by remember { mutableStateOf(false) }
    val exoPlayerCustomCache = appSettings.exoPlayerCustomCache
    val exoPlayerDiskCacheMaxSize = appSettings.exoPlayerDiskCacheMaxSize
    val exoPlayerCacheLocation = appSettings.exoPlayerCacheLocation
    var cleanCacheOfflineSongs by remember { mutableStateOf(false) }

    if (cleanCacheOfflineSongs) {
        ConfirmationDialog(
            text = stringResource(R.string.do_you_really_want_to_delete_cache),
            onDismiss = {
                cleanCacheOfflineSongs = false
            },
            onConfirm = {
                binder?.cache?.keys?.forEach { song ->
                    binder.cache.removeResource(song)
                }
            }
        )
    }

    var isExporting by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }

    if (isExporting) {
        ConfirmationDialog(
            text = stringResource(R.string.export_the_database),
            onDismiss = { isExporting = false },
            onConfirm = {
                @SuppressLint("SimpleDateFormat")
                val dateFormat = SimpleDateFormat("yyyyMMddHHmmss")
                backupLauncher.launch(
                    "riplay_${dateFormat.format(Date())}${BackupFormat.FILE_EXTENSION}"
                )
            }
        )
    }
    if (isImporting) {
        ConfirmationDialog(
            text = stringResource(R.string.import_the_database),
            onDismiss = { isImporting = false },
            onConfirm = {
                // Accetta sia il nuovo .riplaybak (ZIP) sia i vecchi .db:
                // il riconoscimento avviene sul contenuto (magic bytes).
                restoreLauncher.launch(arrayOf("*/*"))
            }
        )
    }

    var cleanCacheImages by remember {
        mutableStateOf(false)
    }

    if (cleanCacheImages) {
        ConfirmationDialog(
            text = stringResource(R.string.do_you_really_want_to_delete_cache),
            onDismiss = {
                cleanCacheImages = false
            },
            onConfirm = {
                Coil.imageLoader(context).diskCache?.clear()
            }
        )
    }

    if (showCoilCustomDiskCacheDialog) {
        InputNumericDialog(
            title = stringResource(R.string.set_custom_cache),
            placeholder = stringResource(R.string.enter_value_in_mb),
            value = coilCustomDiskCache.toString(),
            valueMin = "32",
            onDismiss = { showCoilCustomDiskCacheDialog = false },
            setValue = {
                //Log.d("customCache", it)
                coroutineScope.launch {
                    val new = appSettingsManager.activeSettings.value.copy(
                        coilCustomDiskCache = it.toInt()
                    )
                    appSettingsManager.updateSettings(new)
                }

                showCoilCustomDiskCacheDialog = false
                restartService = true
            }
        )
        RestartPlayerService(restartService, onRestart = { restartService = false } )
    }

    if (showExoPlayerCustomDiskCacheDialog) {
        InputNumericDialog(
            title = stringResource(R.string.set_custom_cache),
            placeholder = stringResource(R.string.enter_value_in_mb),
            value = exoPlayerCustomCache.toString(),
            valueMin = "32",
            onDismiss = { showExoPlayerCustomDiskCacheDialog = false },
            setValue = {
                coroutineScope.launch {
                    val new = appSettingsManager.activeSettings.value.copy(
                        exoPlayerCustomCache = it.toInt()
                    )
                    appSettingsManager.updateSettings(new)
                }

                showExoPlayerCustomDiskCacheDialog = false
                restartService = true
            }
        )
        RestartPlayerService(restartService, onRestart = { restartService = false } )
    }


    Column(
        modifier = Modifier
            .background(colorPalette().background0)
            //.fillMaxSize()
            .fillMaxHeight()
            .fillMaxWidth(
                if (NavigationBarPosition.Right.isCurrent())
                    Dimensions.contentWidthRightBar
                else
                    1f
            )

    ) {
        val state = rememberLazyListState()
        LazyListContainer(
            state = state
        ) {
            LazyColumn(
                state = state,
                contentPadding = PaddingValues(bottom = Dimensions.bottomSpacer)
            ) {
                settingsHeaderItem {
                    HeaderWithIcon(
                        title = stringResource(R.string.tab_data),
                        iconId = R.drawable.server,
                        enabled = false,
                        showIcon = true,
                        modifier = Modifier,
                        onClick = {},
                        navController = navController
                    )
                }

                settingsSearchBarItem {
                    search.SearchBar(this)
                }


        if (search.matchesAny(R.string.cache, R.string.image_cache_max_size, R.string.used, R.string.song_cache_max_size, R.string.set_cache_location, R.string.info_private_cache_location_can_t_cleaned)) {
            settingsGroupHeader(title = context.resources.getString(R.string.cache))

            settingsGroupCard {
                Coil.imageLoader(context).diskCache?.let { diskCache ->
                    var diskCacheSize by remember { mutableLongStateOf(0L) }
                    LaunchedEffect(key1 = diskCache, key2 = cleanCacheImages, coilDiskCacheMaxSize) {
                        withContext(Dispatchers.IO) {
                            try {
                                diskCache.size
                            } catch (e: Exception) {
                                Timber.e("Errore durante il calcolo della cache immagini: $e")
                                0L
                            }
                        }.let { size ->
                            diskCacheSize = size
                        }
                    }

                    EnumValueSelectorSettingsEntry(
                        title = stringResource(R.string.image_cache_max_size),
                        titleSecondary = when (coilDiskCacheMaxSize) {
                            CoilDiskCacheMaxSize.Custom -> Formatter.formatShortFileSize(context, diskCacheSize) +
                                    "/${Formatter.formatShortFileSize(context, coilCustomDiskCache.toLong() * 1000 * 1000)}" +
                                    stringResource(R.string.used)
                            else -> Formatter.formatShortFileSize(context, diskCacheSize) +
                                    stringResource(R.string.used) +
                                    " (${diskCacheSize * 100 / coilDiskCacheMaxSize.bytes}%)"
                        },
                        trailingContent = {
                            HeaderIconButton(
                                icon = R.drawable.trash,
                                enabled = true,
                                color = colorPalette().text,
                                onClick = { cleanCacheImages = true }
                            )
                        },
                        selectedValue = coilDiskCacheMaxSize,
                        onValueSelected = {
                            coroutineScope.launch {
                                val new = appSettingsManager.activeSettings.value.copy(
                                    coilDiskCacheMaxSize = it
                                )
                                appSettingsManager.updateSettings(new)
                            }

                            if (it == CoilDiskCacheMaxSize.Custom) {
                                showCoilCustomDiskCacheDialog = true
                            } else restartService = true
                        },
                        valueText = { it.displayName }
                    )
                    RestartPlayerService(restartService, onRestart = { restartService = false } )

                    key(coilDiskCacheMaxSize) {
                        CacheSpaceIndicator(cacheType = CacheType.Images, horizontalPadding = 20.dp)
                    }

                    if (binder?.cache != null) SettingsGroupDivider()
                }

                binder?.cache?.let { cache ->
                    var diskCacheSize by remember { mutableLongStateOf(0L) }
                    LaunchedEffect(key1 = cache, key2 = cleanCacheOfflineSongs, exoPlayerDiskCacheMaxSize) {
                        withContext(Dispatchers.IO) {
                            try {
                                cache.cacheSpace
                            } catch (e: Exception) {
                                Timber.e("Errore durante il calcolo dello spazio cache: $e")
                                0L
                            }
                        }.let { size ->
                            diskCacheSize = size
                        }
                    }

                    //SettingsGroup {
                    EnumValueSelectorSettingsEntry(
                        title = stringResource(R.string.song_cache_max_size),
                        titleSecondary = when (exoPlayerDiskCacheMaxSize) {
                            ExoPlayerDiskCacheMaxSize.Disabled -> ""
                            ExoPlayerDiskCacheMaxSize.Custom -> Formatter.formatShortFileSize(context, diskCacheSize) +
                                    "/${Formatter.formatShortFileSize(context,
                                        exoPlayerCustomCache.toLong() * 1000 * 1000
                                    )}" + " ${stringResource(R.string.used)}"
                            else -> Formatter.formatShortFileSize(context, diskCacheSize) +
                                    " ${stringResource(R.string.used)}" +
                                    when (exoPlayerDiskCacheMaxSize) {
                                        ExoPlayerDiskCacheMaxSize.Unlimited-> ""
                                        // only needed because of UNLIMITED
                                        else -> " (${diskCacheSize * 100 / exoPlayerDiskCacheMaxSize.bytes}%)"
                                    }
                        },
                        trailingContent = {
                            HeaderIconButton(
                                icon = R.drawable.trash,
                                enabled = true,
                                color = colorPalette().text,
                                onClick = { cleanCacheOfflineSongs = true }
                            )
                        },
                        selectedValue = exoPlayerDiskCacheMaxSize,
                        onValueSelected = {
                            Timber.d("DataSettings exoPlayerDiskCacheMaxSize: $it")
                            if (it == ExoPlayerDiskCacheMaxSize.Custom) {
                                showExoPlayerCustomDiskCacheDialog = true
                            } else restartService = true

                            coroutineScope.launch {
                                val new = appSettingsManager.activeSettings.value.copy(
                                    exoPlayerDiskCacheMaxSize = it
                                )
                                appSettingsManager.updateSettings(new)
                            }
                        },
                        valueText = { it.displayName }
                    )
                    RestartPlayerService(restartService, onRestart = { restartService = false } )

                    key(exoPlayerDiskCacheMaxSize) {
                        CacheSpaceIndicator(cacheType = CacheType.CachedSongs, horizontalPadding = 20.dp)
                    }
                    //}
                }


                    if (Coil.imageLoader(context).diskCache != null || binder?.cache != null)
                        SettingsGroupDivider()

                EnumValueSelectorSettingsEntry(
                    title = stringResource(R.string.set_cache_location),
                    selectedValue = exoPlayerCacheLocation,
                    onValueSelected = {
                        coroutineScope.launch {
                            val new = appSettingsManager.activeSettings.value.copy(
                                exoPlayerCacheLocation = it
                            )
                            appSettingsManager.updateSettings(new)
                        }

                        restartService = true
                    },
                    valueText = { it.displayName }, icon = R.drawable.folder,
                )

                SettingsDescription(stringResource(R.string.info_private_cache_location_can_t_cleaned))
                RestartPlayerService(restartService, onRestart = { restartService = false } )
            }
        }

        if (search.matchesAny(R.string.title_backup_and_restore, R.string.save_to_backup, R.string.export_the_database, R.string.personal_preference, R.string.restore_from_backup, R.string.import_the_database, R.string.restore_from_other_backup, R.string.import_the_database_be_carefull, R.string.existing_data_will_be_overwritten, R.string.riplay_app_name)) {
            settingsGroupHeader(title = context.resources.getString(R.string.title_backup_and_restore))

            settingsGroupCard {
                SettingsEntry(
                    isEnabled = backupUiState is BackupUiState.Idle,
                    title = stringResource(R.string.save_to_backup),
                    titleSecondary = stringResource(R.string.export_the_database),
                    text = "",
                    onClick = {
                        isExporting = true
                    }, icon = R.drawable.copy,
                )
                SettingsDescription(text = stringResource(R.string.personal_preference))
                if (backupUiState is BackupUiState.BackingUp || backupUiState is BackupUiState.Restoring) {
                    DefaultDialog(
                        onDismiss = {}
                    ) {
                        Image(
                            painter = painterResource(R.drawable.server),
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                            colorFilter = ColorFilter.tint(colorPalette().text)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (backupUiState is BackupUiState.BackingUp) stringResource(R.string.backup_in_progress) else stringResource(R.string.restore_in_progress),
                            style = typography().m,
                            color = colorPalette().text
                        )
                    }
                }

                SettingsGroupDivider()

                SettingsEntry(
                    isEnabled = backupUiState is BackupUiState.Idle,
                    title = stringResource(R.string.restore_from_backup),
                    titleSecondary = stringResource(R.string.import_the_database),
                    text = "",
                    onClick = {
                        //restoreFromOtherFileExtension = false
                        isImporting = true
                    }, icon = R.drawable.sync,
                )
        //        SettingsEntry(
        //            title = stringResource(R.string.restore_from_other_backup),
        //            text = stringResource(R.string.import_the_database_be_carefull),
        //            onClick = {
        //                restoreFromOtherFileExtension = true
        //                isImporting = true
        //            }
        //, icon = R.drawable.sync,        )
                ImportantSettingsDescription(text = stringResource(
                    R.string.existing_data_will_be_overwritten,
                    stringResource(R.string.riplay_app_name)
                ))
            }
        }

                if (search.matchesAny(R.string.player_pause_listen_history, R.string.player_pause_listen_history_info, R.string.reset_unplayable_tracks, R.string.clear_unplayable_tracks_summary, R.string.clear_unplayable_tracks, R.string.no_unplayable_tracks)) {
                    settingsGroupHeader(title = context.resources.getString(R.string.playback_events))

                    settingsGroupCard {

                        if (search.matchesAny(R.string.player_pause_listen_history)) {
                            SwitchSettingEntry(
                                title = stringResource(R.string.player_pause_listen_history),
                                text = stringResource(R.string.player_pause_listen_history_info),
                                isChecked = pauseListenHistory,
                                onCheckedChange = {
                                    coroutineScope.launch {
                                        appSettingsManager.updateSettings(
                                            appSettingsManager.activeSettings.value.copy(
                                                isPauseListenHistoryEnabled = it
                                            )
                                        )
                                    }
                                    restartService = true
                                }, icon = R.drawable.history,
                            )
                            RestartPlayerService(restartService, onRestart = { restartService = false })

                            SettingsGroupDivider()

                            SettingsEntry(
                                title = stringResource(R.string.reset_unplayable_tracks),
                                titleSecondary = stringResource(R.string.clear_unplayable_tracks_summary),
                                text = if (unplayableTracksCount > 0) {
                                    stringResource(R.string.clear_unplayable_tracks, unplayableTracksCount)
                                } else {
                                    stringResource(R.string.no_unplayable_tracks)
                                },
                                isEnabled = unplayableTracksCount > 0,
                                onClick = { clearUnplayableTracks = true }, icon = R.drawable.alert_circle,
                            )
                        }

                    }
                }

                if (search.matchesAny(R.string.pause_search_history, R.string.neither_save_new_searched_query, R.string.clear_search_history, R.string.delete, R.string.search_queries, R.string.history_is_empty)) {
                    settingsGroupHeader(title = context.resources.getString(R.string.search_history))

                    settingsGroupCard {

                        SwitchSettingEntry(
                            title = stringResource(R.string.pause_search_history),
                            text = stringResource(R.string.neither_save_new_searched_query),
                            isChecked = pauseSearchHistory,
                            onCheckedChange = {
                                coroutineScope.launch {
                                    appSettingsManager.updateSettings(
                                        appSettingsManager.activeSettings.value.copy(
                                            pauseSearchHistory = it
                                        )
                                    )
                                }
                                restartService = true
                            }, icon = R.drawable.pause,
                        )
                        RestartPlayerService(restartService, onRestart = { restartService = false })

                        SettingsGroupDivider()

                        SettingsEntry(
                            title = stringResource(R.string.clear_search_history),
                            text = if (queriesCount > 0) {
                                "${stringResource(R.string.delete)} " + queriesCount + stringResource(R.string.search_queries)
                            } else {
                                stringResource(R.string.history_is_empty)
                            },
                            isEnabled = queriesCount > 0,
                            onClick = { Database.asyncTransaction(Database::clearQueries) }, icon = R.drawable.trash,
                        )

                    }
                }

            }
        }
    }
}
