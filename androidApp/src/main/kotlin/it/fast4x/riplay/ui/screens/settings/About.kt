package it.fast4x.riplay.ui.screens.settings

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import it.fast4x.riplay.BuildConfig
import it.fast4x.riplay.Dependencies
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.R
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.ui.components.themed.HeaderWithIcon
import it.fast4x.riplay.ui.components.themed.InputTextDialog
import it.fast4x.riplay.ui.components.themed.Search
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.utils.colorPalette
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch


@ExperimentalAnimationApi
@Composable
fun About(
    navController: NavController
) {
    val uriHandler = LocalUriHandler.current
    val search = Search.init(alwaysVisible = true)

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
            .verticalScroll(rememberScrollState())
    ) {
        HeaderWithIcon(
            title = stringResource(R.string.about),
            iconId = R.drawable.information,
            enabled = false,
            showIcon = true,
            modifier = Modifier,
            onClick = {},
            navController = navController
        )

        /*
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
        ) {
            BasicText(
                text = "RiPlay ${BuildConfig.VERSION_NAME} (${BuildConfig.FLAVOR}${if(BuildConfig.DEBUG) " DEBUG" else ""})  by fast4x",
                style = typography().s.secondary
            )
        }

         */

        search.SearchBar(this)

        SettingsGroupSpacer()

        SettingsEntryGroupText(title = stringResource(R.string.information))

        SettingsCardContainer {
            SettingsEntry(
                title = "RiPlay",
                titleSecondary = "${BuildConfig.VERSION_NAME} - ${BuildConfig.FLAVOR.uppercase()}${if(BuildConfig.DEBUG) " - DEBUG" else ""}",
                text= "by fast4x",
                onClick = {},
                icon = R.drawable.information_circle,
            )

        }

        if (search.matchesAny(R.string.title_official_project_page, R.string.social_github, R.string.view_the_source_code, R.string.download_latest_version_from_github_you_will_find_the_file_in_the_notification_area_and_you_can_install_by_clicking_on_it)) {
            SettingsGroupSpacer()

            SettingsEntryGroupText(title = stringResource(R.string.title_official_project_page))

            SettingsCardContainer {
            SettingsEntry(
                title = stringResource(R.string.social_github),
                titleSecondary = stringResource(R.string.view_the_source_code),
                text = "",
                onClick = {
                    uriHandler.openUri("https://github.com/fast4x/RiPlay")
                }, icon = R.drawable.link,
            )

            if (BuildConfig.FLAVOR == "full")
                SettingsGroupDivider()

            if (BuildConfig.FLAVOR == "full")
                SettingsEntry(
                    title = stringResource(R.string.social_github),
                    titleSecondary = stringResource(R.string.download_latest_version_from_github_you_will_find_the_file_in_the_notification_area_and_you_can_install_by_clicking_on_it),
                    text = "",
                    onClick = {
                        uriHandler.openUri("https://github.com/fast4x/RiPlay/releases/latest")
                    }, icon = R.drawable.download,
                )
            }
        }

        if (search.matchesAny(R.string.social, R.string.social_telegram, R.string.social_telegram_info, R.string.social_reddit, R.string.social_reddit_info)) {
            SettingsGroupSpacer()

            SettingsEntryGroupText(title = stringResource(R.string.social))

            SettingsCardContainer {
            SettingsEntry(
                title = stringResource(R.string.social_telegram),
                titleSecondary = stringResource(R.string.social_telegram_info),
                text = "",
                onClick = {
                    uriHandler.openUri("https://t.me/riplay_app")
                }, icon = R.drawable.share_social,
            )

            SettingsGroupDivider()

            SettingsEntry(
                title = stringResource(R.string.social_reddit),
                titleSecondary = stringResource(R.string.social_reddit_info),
                text = "",
                onClick = {
                    uriHandler.openUri("https://www.reddit.com/r/RiMusicApp/")
                }, icon = R.drawable.share_social,
            )
            }
        }

        if (search.matchesAny(R.string.troubleshooting, R.string.report_an_issue, R.string.you_will_be_redirected_to_github, R.string.request_a_feature_or_suggest_an_idea, R.string.contributors)) {
            SettingsGroupSpacer()

            SettingsEntryGroupText(title = stringResource(R.string.troubleshooting))

            SettingsCardContainer {
            SettingsEntry(
                title = stringResource(R.string.report_an_issue),
                titleSecondary = stringResource(R.string.you_will_be_redirected_to_github),
                text = "",
                onClick = {
                    uriHandler.openUri("https://github.com/fast4x/RiPlay/issues/new?assignees=&labels=bug&template=bug_report.yaml")
                }, icon = R.drawable.alert_circle,
            )


            SettingsGroupDivider()

            SettingsEntry(
                title = stringResource(R.string.request_a_feature_or_suggest_an_idea),
                titleSecondary = stringResource(R.string.you_will_be_redirected_to_github),
                text = "",
                onClick = {
                    uriHandler.openUri("https://github.com/fast4x/RiPlay/issues/new?assignees=&labels=enhancement&template=feature_request.yaml")
                }, icon = R.drawable.sparkles,
            )
            }
        }


            val context = LocalContext.current
            val appSettingsManager = LocalAppSettingsManager.current
            val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value
            val logDebugEnabled = appSettings.logDebugEnabled

            var fileName by remember { mutableStateOf("") }
            var isExporting by rememberSaveable { mutableStateOf(false) }
            var exportCrashlog by remember { mutableStateOf(false) }

            val noLogAvailable = stringResource(R.string.no_log_available)
            val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
                if (uri == null) return@rememberLauncherForActivityResult

                val file = File(context.filesDir.resolve("logs"),
                    if (exportCrashlog) "RiPlay_crash_log.txt" else "RiPlay_log.txt"
                )
                if (!file.exists()) {
                    SmartMessage(noLogAvailable, type = PopupType.Info, context = context)
                    return@rememberLauncherForActivityResult
                }

                context.applicationContext.contentResolver.openOutputStream(uri)
                    ?.use { outputStream ->
                        FileInputStream(file).use { inputStream ->
                            inputStream.copyTo(outputStream)
                        }
                    }
            }

            val coroutineScope = rememberCoroutineScope()

            if (isExporting) {
                InputTextDialog(
                    onDismiss = { isExporting = false },
                    title = stringResource(R.string.enter_the_name_of_log_export),
                    value = "",
                    placeholder = stringResource(R.string.enter_the_name_of_log_export),
                    setValue = { txt ->
                        fileName = txt
                        try {
                            @SuppressLint("SimpleDateFormat")
                            val dateFormat = SimpleDateFormat("yyyyMMddHHmmss")
                            exportLauncher.launch("RMLog_${txt.take(20)}_${dateFormat.format(Date())}")
                        } catch (e: ActivityNotFoundException) {
                            SmartMessage(context.resources.getString(R.string.info_not_find_app_create_doc),
                                type = PopupType.Warning, context = context)
                        }
                    }
                )
            }

            if (search.matchesAny(R.string.debug, R.string.enable_log_debug, R.string.if_enabled_create_a_log_file_to_highlight_errors, R.string.done, R.string.restart_is_not_required, R.string.export_log, R.string.export_crash_log, R.string.is_always_enabled)) {
                SettingsGroupSpacer()

                SettingsEntryGroupText(title = stringResource(R.string.debug))

                SettingsCardContainer {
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
                                if (file.exists()) file.delete()
                                val filec = File(context.filesDir.resolve("logs"), "RiPlay_crash_log.txt")
                                if (filec.exists()) filec.delete()
                            } else {
                                SmartMessage(context.resources.getString(R.string.done), type = PopupType.Info, context = context)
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
                    if (BuildConfig.DEBUG) {
                        SettingsGroupDivider()

                        SettingsEntry(
                            title = "Test Crash",
                            titleSecondary = "Trigger a simulated crash to verify CrashReporter",
                            text = "",
                            onClick = {
                                throw RuntimeException("Simulated crash for CrashReporter testing")
                            },
                            icon = R.drawable.alert_circle,
                        )
                    }
                }
            }


//        SettingsGroupSpacer()
//
//        Title(
//            title = stringResource(R.string.contributors)
//        )
//
//        SettingsEntryGroupText(title = "${ countTranslators() } " + stringResource(R.string.translators))
//        SettingsDescription(text = stringResource(R.string.in_alphabetical_order))
//        ShowTranslators()
//
//        SettingsGroupSpacer()
//
//        SettingsEntryGroupText(title = "${ countDevelopers() } " + "Developers / Designers")
//        SettingsDescription(text = stringResource(R.string.in_alphabetical_order))
//        ShowDevelopers()

        SettingsGroupSpacer(
            modifier = Modifier.height(Dimensions.bottomSpacer)
        )
    }
}
