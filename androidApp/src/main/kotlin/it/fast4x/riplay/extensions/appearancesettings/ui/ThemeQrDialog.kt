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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import it.fast4x.riplay.R
import it.fast4x.riplay.extensions.qrcodeanalyzer.QrCodeExporter
import it.fast4x.riplay.extensions.qrcodeanalyzer.generateQrCode
import it.fast4x.riplay.ui.styling.medium
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.getDialogShape
import it.fast4x.riplay.utils.getRoundnessShape
import it.fast4x.riplay.utils.typography
import kotlinx.coroutines.launch

@Composable
fun ThemeQrDialog(
    content: String,
    title: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bitmap = remember(content) { generateQrCode(content, 768) }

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
                        text = title,
                        style = typography().l.medium,
                        color = ThemeManagerPalette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.settings_themes_show_qr_hint),
                        style = typography().xxs,
                        color = ThemeManagerPalette.textSecondary,
                        modifier = Modifier.padding(top = 4.dp)
                    )

                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = title,
                            modifier = Modifier
                                .padding(vertical = 16.dp)
                                .size(280.dp)
                                .background(Color.White, getRoundnessShape())
                                .padding(8.dp)
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.settings_themes_qr_too_large),
                            style = typography().xxs,
                            color = ThemeManagerPalette.red,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = stringResource(R.string.cancel),
                                color = ThemeManagerPalette.text
                            )
                        }
                        if (bitmap != null) {
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        QrCodeExporter.shareQrCode(
                                            context,
                                            bitmap,
                                            "RiPlayThemeQr.png"
                                        )
                                    }
                                }
                            ) {
                                Text(
                                    text = stringResource(R.string.qrcode_export_share_print),
                                    color = ThemeManagerPalette.accent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
