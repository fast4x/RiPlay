package it.fast4x.riplay.ui.screens.settings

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import it.fast4x.riplay.BuildConfig
import it.fast4x.riplay.R
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.musicvault.isMusicVaultPluginAvailable
import it.fast4x.riplay.ui.components.themed.Search
import it.fast4x.riplay.ui.components.themed.HeaderWithIcon
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.secondary
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.getRoundnessShape
import it.fast4x.riplay.utils.getUpdateDownloadUrl
import it.fast4x.riplay.utils.typography


@ExperimentalAnimationApi
@Composable
fun About(
    navController: NavController
) {
    val uriHandler = LocalUriHandler.current
    val search = Search.init(alwaysVisible = true)
    val context = LocalContext.current
    // Flag visibile SOLO quando un plugin compatibile (protocollo MusicVault)
    // e' installato sul dispositivo. La configurazione vive nel plugin.
    val musicVaultPluginAvailable = remember { isMusicVaultPluginAvailable(context) }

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

            if (BuildConfig.FLAVOR == "full")
                SettingsEntry(
                    title = if (musicVaultPluginAvailable) stringResource(R.string.settings_plugins_title) else stringResource(R.string.settings_plugins_no_plugins_detected),
                    text = if (musicVaultPluginAvailable) stringResource(R.string.settings_music_vault_title) else "",
                    onClick = {
                        if (!musicVaultPluginAvailable)
                            uriHandler.openUri("https://github.com/fast4x/MusicVault")
                    },
                    icon = R.drawable.cd
                )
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
