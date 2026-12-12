package it.fast4x.riplay.extensions.appearancesettings.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import it.fast4x.riplay.R
import it.fast4x.riplay.extensions.appearancesettings.models.AppearancePreset
import it.fast4x.riplay.ui.styling.medium
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.getDialogShape
import it.fast4x.riplay.utils.getRoundnessShape
import it.fast4x.riplay.utils.typography

@Composable
fun ThemeImportConfirmDialog(
    preset: AppearancePreset,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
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
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = ThemeManagerPalette.background1,
                shape = getDialogShape(),
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.settings_themes_import_confirm_title),
                        style = typography().l.medium,
                        color = ThemeManagerPalette.text
                    )

                    if (!preset.imageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = preset.imageUrl,
                            contentDescription = preset.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .size(140.dp)
                                .background(Color.Black, getRoundnessShape())
                        )
                    } else {
                        Image(
                            painter = painterResource(preset.imageRes ?: R.drawable.theme_preview_placeholder),
                            contentDescription = preset.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .size(140.dp)
                                .background(Color.Black, getRoundnessShape())
                        )
                    }

                    Text(
                        text = preset.name,
                        style = typography().m.medium,
                        color = ThemeManagerPalette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    Text(
                        text = stringResource(
                            R.string.settings_themes_import_confirm_message,
                            preset.author
                                ?: stringResource(R.string.settings_themes_import_unknown_author)
                        ),
                        style = typography().xxs,
                        color = ThemeManagerPalette.textSecondary,
                        modifier = Modifier.padding(top = 4.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = stringResource(R.string.cancel),
                                color = ThemeManagerPalette.text
                            )
                        }
                        TextButton(onClick = onConfirm) {
                            Text(
                                text = stringResource(R.string.settings_themes_import_confirm_action),
                                color = ThemeManagerPalette.accent
                            )
                        }
                    }
                }
            }
        }
    }
}
