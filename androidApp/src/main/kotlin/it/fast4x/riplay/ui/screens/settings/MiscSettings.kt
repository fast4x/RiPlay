package it.fast4x.riplay.ui.screens.settings

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import it.fast4x.riplay.Dependencies
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.R
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.extensions.alarm.loadAlarms
import it.fast4x.riplay.extensions.alarm.nextTriggerAtMillis
import it.fast4x.riplay.ui.components.themed.Search
import it.fast4x.riplay.ui.components.themed.HeaderWithIcon
import it.fast4x.riplay.ui.components.themed.InputTextDialog
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.LocalAppearance
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import it.fast4x.riplay.ui.components.themed.settingsSearchBarItem
import it.fast4x.riplay.ui.components.themed.settingsHeaderItem
import it.fast4x.riplay.ui.components.themed.settingsGroupHeader
import it.fast4x.riplay.ui.components.themed.settingsGroupCard

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("BatteryLife")
@ExperimentalAnimationApi
@Composable
fun MiscSettings(
    navController: NavController
) {
    val context = LocalContext.current
    val search = Search.init(alwaysVisible = true)
    val (colorPalette, _, _) = LocalAppearance.current
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val navigationBarPosition = appSettings.navigationBarPosition

    val logDebugEnabled = appSettings.logDebugEnabled

    var fileName by remember {
        mutableStateOf("")
    }

    var text by remember { mutableStateOf(null as String?) }

    val noLogAvailable = stringResource(R.string.no_log_available)
    var exportCrashlog by remember{ mutableStateOf(false) }

    val exportLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult

            val file =
                File(context.filesDir.resolve("logs"),
                    if (exportCrashlog) "RiPlay_crash_log.txt" else  "RiPlay_log.txt"
                )
            if (file.exists()) {
                text = file.readText()
            } else {
                SmartMessage(noLogAvailable, type = PopupType.Info, context = context)
                return@rememberLauncherForActivityResult
            }

            context.applicationContext.contentResolver.openOutputStream(uri)
                ?.use { outputStream ->
                    FileInputStream( file ).use { inputStream ->
                        inputStream.copyTo(outputStream)
                    }
                }

        }

    var isExporting by rememberSaveable {
        mutableStateOf(false)
    }


    if (isExporting) {
        InputTextDialog(
            onDismiss = {
                isExporting = false
            },
            title = stringResource(R.string.enter_the_name_of_log_export),
            value = "",
            placeholder = stringResource(R.string.enter_the_name_of_log_export),
            setValue = { txt ->
                fileName = txt
                try {
                    @SuppressLint("SimpleDateFormat")
                    val dateFormat = SimpleDateFormat("yyyyMMddHHmmss")
                    exportLauncher.launch("RMLog_${txt.take(20)}_${dateFormat.format(
                        Date()
                    )}")
                } catch (e: ActivityNotFoundException) {
                    SmartMessage(context.resources.getString(R.string.info_not_find_app_create_doc),
                        type = PopupType.Warning, context = context)
                }
            }
        )
    }

    val coroutineScope = rememberCoroutineScope()


    val savedAlarms = remember { loadAlarms(context) }
    val nextAlarmMillis = savedAlarms
        .filter { it.enabled }
        .minOfOrNull { it.nextTriggerAtMillis() }
    val nextAlarmText = nextAlarmMillis?.let {
        SimpleDateFormat("EEE HH:mm", Locale.getDefault()).format(Date(it))
    } ?: context.resources.getString(R.string.alarm_none)

    Column(
        modifier = Modifier
            .background(colorPalette.background0)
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
        LazyColumn(
            state = rememberLazyListState(),
            contentPadding = PaddingValues(bottom = Dimensions.bottomSpacer)
        ) {
            settingsHeaderItem {
                HeaderWithIcon(
                    title = stringResource(R.string.tab_miscellaneous),
                    iconId = R.drawable.equalizer,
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



            if (search.matchesAny(R.string.settings_title_on_device_music_folder, R.string.settings_music_vault_restore_default_folder)) {
                settingsGroupHeader(title = context.resources.getString(R.string.settings_title_on_device_music_folder))

                settingsGroupCard {
                    // Cartella di riferimento per la libreria on-device (OnDeviceViewModel).
                    // Resta il campo "folderPath": nessuna modifica al flusso HomeSongs/OnDevice.
                    FolderSetting(
                        title = "",
                        value = appSettings.folderPath,
                        onValueChange = { newPath ->
                            coroutineScope.launch {
                                appSettingsManager.updateSettings(
                                    appSettingsManager.activeSettings.value.copy(folderPath = newPath)
                                )
                            }
                        }
                    )
                }
            }



            if (search.matchesAny(R.string.alarm_title, R.string.alarm_subtitle, R.string.alarm_add, R.string.alarm_fade_in, R.string.alarm_auto_stop, R.string.alarm_none)) {
                settingsGroupHeader(title = context.resources.getString(R.string.alarm_title))

                settingsGroupCard {

                    SettingsEntry(
                        title = stringResource(R.string.alarm_title),
                        text = stringResource(R.string.alarm_subtitle),
                        icon = R.drawable.alarm,
                        valueText = nextAlarmText,
                        showChevron = true,
                        onClick = { navController.navigate(NavRoutes.alarm.name) }
                    )

                }
            }

            if (search.matchesAny(R.string.title_qrcode_to_actions, R.string.enable_create_and_read_qrcode, R.string.info_create_and_read_qr_code_for_artist_album_playlist_song)) {
                settingsGroupHeader(title = context.resources.getString(R.string.title_qrcode_to_actions))

                settingsGroupCard {

                    if (search.matchesAny(R.string.title_qrcode_to_actions)) {
                        SwitchSettingEntry(
                            title = stringResource(R.string.enable_create_and_read_qrcode),
                            text = stringResource(R.string.info_create_and_read_qr_code_for_artist_album_playlist_song),
                            isChecked = appSettings.qrCodeToActions,
                            onCheckedChange = {
                                coroutineScope.launch {
                                    val new = appSettingsManager.activeSettings.value.copy(qrCodeToActions = it)
                                    appSettingsManager.updateSettings(new)
                                }
                            }, icon = R.drawable.qr_code_reader,
                        )
                    }

                }
            }

            if (search.matchesAny(R.string.debug, R.string.enable_log_debug, R.string.if_enabled_create_a_log_file_to_highlight_errors, R.string.done, R.string.restart_is_not_required, R.string.export_log, R.string.export_crash_log, R.string.is_always_enabled)) {
                settingsGroupHeader(title = context.resources.getString(R.string.debug))


                settingsGroupCard {

                    SwitchSettingEntry(
                        title = stringResource(R.string.enable_log_debug),
                        text = stringResource(R.string.if_enabled_create_a_log_file_to_highlight_errors),
                        isChecked = logDebugEnabled,
                        onCheckedChange = {
                            Dependencies.application.initializeLog(it)

                            coroutineScope.launch {
                                val new = appSettingsManager.activeSettings.value.copy(logDebugEnabled = it)
                                appSettingsManager.updateSettings(new)
                            }

                            if (!it) {
                                val file = File(context.filesDir.resolve("logs"), "RiPlay_log.txt")
                                if (file.exists())
                                    file.delete()

                                val filec =
                                    File(context.filesDir.resolve("logs"), "RiPlay_crash_log.txt")
                                if (filec.exists())
                                    filec.delete()


                            } else {
                                SmartMessage(
                                    context.resources.getString(R.string.done),
                                    type = PopupType.Info, context = context
                                )
                            }
                        }, icon = R.drawable.text,
                    )
                    ImportantSettingsDescription(text = stringResource(R.string.restart_is_not_required))
                    SettingsGroupDivider()

                    ButtonBarSettingEntry(
                        isEnabled = logDebugEnabled,
                        title = stringResource(R.string.export_log),
                        text = "",
                        icon = R.drawable.export,
                        onClick = {
                            exportCrashlog = false
                            isExporting = true
                        }
                    )
                    SettingsGroupDivider()

                    ButtonBarSettingEntry(
                        title = stringResource(R.string.export_crash_log),
                        text = stringResource(R.string.is_always_enabled),
                        icon = R.drawable.export,
                        onClick = {
                            exportCrashlog = true
                            isExporting = true
                        }
                    )
            

            }
            }

    }
        }
}
