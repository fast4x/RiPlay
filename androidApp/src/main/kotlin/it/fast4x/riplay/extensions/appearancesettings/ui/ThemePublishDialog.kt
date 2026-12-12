package it.fast4x.riplay.extensions.appearancesettings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import it.fast4x.riplay.R
import it.fast4x.riplay.extensions.appearancesettings.models.AppearancePreset
import it.fast4x.riplay.extensions.appearancesettings.models.AppearancePresetDto
import it.fast4x.riplay.extensions.appearancesettings.models.ThemePublishJson
import it.fast4x.riplay.extensions.appearancesettings.utils.checksum
import it.fast4x.riplay.ui.styling.medium
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.getDialogShape
import it.fast4x.riplay.utils.getSurfaceShape
import it.fast4x.riplay.utils.typography

private val THEME_ID_REGEX = Regex("^[a-z0-9][a-z0-9._-]{2,63}$")
private val SEMVER_REGEX = Regex("^\\d+\\.\\d+\\.\\d+$")
private val TAG_REGEX = Regex("^[a-z0-9-]{1,24}$")

@Composable
fun ThemePublishDialog(
    preset: AppearancePreset,
    onDismiss: () -> Unit,
    onCopyManifest: (String) -> Unit,
    onOpenGitHub: (manifest: String, themeName: String) -> Unit
) {
    var themeId by remember { mutableStateOf(preset.id) }
    var name by remember { mutableStateOf(preset.name) }
    var author by remember { mutableStateOf(preset.author ?: "You") }
    var authorUrl by remember { mutableStateOf(preset.authorUrl ?: "") }
    var description by remember { mutableStateOf(preset.description ?: "") }
    var version by remember { mutableStateOf(preset.version) }
    var tags by remember { mutableStateOf(preset.tags.joinToString(", ")) }
    var previewUrl by remember { mutableStateOf(preset.imageUrl ?: "") }
    var copied by remember { mutableStateOf(false) }

    val parsedTags = tags.split(",")
        .map { it.trim().lowercase() }
        .filter { it.isNotEmpty() }
        .distinct()

    val valid = THEME_ID_REGEX.matches(themeId.trim()) &&
        name.trim().isNotEmpty() &&
        author.trim().isNotEmpty() &&
        SEMVER_REGEX.matches(version.trim()) &&
        parsedTags.all { TAG_REGEX.matches(it) } &&
        (authorUrl.isBlank() || authorUrl.startsWith("https://")) &&
        (previewUrl.isBlank() || previewUrl.startsWith("https://"))

    val manifest = remember(
        themeId, name, author, authorUrl, description, version, tags, previewUrl, preset.settings
    ) {
        ThemePublishJson.encodeToString(
            AppearancePresetDto(
                id = themeId.trim(),
                name = name.trim(),
                imageUrl = previewUrl.trim().ifBlank { null },
                author = author.trim(),
                authorUrl = authorUrl.trim().ifBlank { null },
                description = description.trim().ifBlank { null },
                version = version.trim(),
                tags = tags.split(",")
                    .map { it.trim().lowercase() }
                    .filter { it.isNotEmpty() }
                    .distinct(),
                checksum = preset.settings.checksum(),
                settings = preset.settings
            )
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .padding(16.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                color = ThemeManagerPalette.background1,
                shape = getDialogShape(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = stringResource(R.string.settings_themes_publish_title),
                        style = typography().l.medium,
                        color = ThemeManagerPalette.text
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .background(
                                ThemeManagerPalette.background2,
                                getSurfaceShape()
                            )
                            .padding(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_themes_publish_steps_title),
                            style = typography().xs.medium,
                            color = ThemeManagerPalette.text
                        )
                        Text(
                            text = stringResource(R.string.settings_themes_publish_steps),
                            style = typography().xxs,
                            color = ThemeManagerPalette.textSecondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    PublishField(themeId, { themeId = it }, stringResource(R.string.settings_themes_publish_id))
                    PublishField(name, { name = it }, stringResource(R.string.settings_themes_publish_name))
                    PublishField(author, { author = it }, stringResource(R.string.settings_themes_publish_author))
                    PublishField(
                        authorUrl,
                        { authorUrl = it },
                        stringResource(R.string.settings_themes_publish_author_url)
                    )
                    PublishField(
                        description,
                        { description = it },
                        stringResource(R.string.settings_themes_publish_description),
                        maxLines = 3
                    )
                    PublishField(version, { version = it }, stringResource(R.string.settings_themes_publish_version))
                    PublishField(tags, { tags = it }, stringResource(R.string.settings_themes_publish_tags))
                    PublishField(
                        previewUrl,
                        { previewUrl = it },
                        stringResource(R.string.settings_themes_publish_preview)
                    )

                    if (!valid) {
                        Text(
                            text = stringResource(R.string.settings_themes_publish_invalid),
                            style = typography().xxs,
                            color = ThemeManagerPalette.red,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = stringResource(R.string.cancel),
                                color = ThemeManagerPalette.text
                            )
                        }
                        TextButton(
                            enabled = valid,
                            onClick = {
                                copied = true
                                onCopyManifest(manifest)
                            }
                        ) {
                            Text(
                                text = stringResource(R.string.settings_themes_publish_copy),
                                color = if (valid) ThemeManagerPalette.accent else ThemeManagerPalette.textDisabled
                            )
                        }
                        TextButton(
                            enabled = valid,
                            onClick = { onOpenGitHub(manifest, name.trim()) }
                        ) {
                            Text(
                                text = stringResource(R.string.settings_themes_publish_open),
                                color = if (valid) ThemeManagerPalette.accent else ThemeManagerPalette.textDisabled
                            )
                        }
                    }

                    if (copied) {
                        Text(
                            text = stringResource(R.string.settings_themes_publish_copied),
                            style = typography().xxs,
                            color = ThemeManagerPalette.accent,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PublishField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    maxLines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, color = ThemeManagerPalette.textSecondary) },
        singleLine = maxLines == 1,
        maxLines = maxLines,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(top = 8.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ThemeManagerPalette.accent,
            unfocusedBorderColor = ThemeManagerPalette.textDisabled,
            cursorColor = ThemeManagerPalette.accent,
            focusedTextColor = ThemeManagerPalette.text,
            unfocusedTextColor = ThemeManagerPalette.text,
            focusedLabelColor = ThemeManagerPalette.textSecondary,
            unfocusedLabelColor = ThemeManagerPalette.textSecondary,
            focusedContainerColor = ThemeManagerPalette.background1,
            unfocusedContainerColor = ThemeManagerPalette.background1
        )
    )
}

