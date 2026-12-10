package it.fast4x.riplay.extensions.appearancesettings.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.R
import it.fast4x.riplay.extensions.appearancesettings.models.AppearancePreset
import it.fast4x.riplay.extensions.appearancesettings.models.AppearancePresetDto
import it.fast4x.riplay.extensions.appearancesettings.models.PresetEvent
import it.fast4x.riplay.extensions.appearancesettings.models.PresetSource
import it.fast4x.riplay.extensions.appearancesettings.models.ThemeFileJson
import it.fast4x.riplay.extensions.appearancesettings.ui.ThemeImportConfirmDialog
import it.fast4x.riplay.extensions.appearancesettings.ui.ThemePublishDialog
import it.fast4x.riplay.extensions.appearancesettings.ui.ThemeQrDialog
import it.fast4x.riplay.extensions.appearancesettings.utils.toDomain
import it.fast4x.riplay.extensions.appearancesettings.utils.toDto
import it.fast4x.riplay.extensions.appearancesettings.utils.validateChecksum
import it.fast4x.riplay.extensions.appearancesettings.viewmodels.AppearancePresetViewModel
import it.fast4x.riplay.extensions.qrcodeanalyzer.ScanQrScreen
import it.fast4x.riplay.ui.components.themed.IconButton
import it.fast4x.riplay.ui.components.themed.InputTextDialog
import it.fast4x.riplay.utils.JsonManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.FileNotFoundException
import java.net.URLEncoder

@Composable
fun AppearancePresetDialogHost(
    context: Context = LocalContext.current,
    onDismiss: () -> Unit
) {
    val viewModel: AppearancePresetViewModel = viewModel(
        factory = AppearancePresetViewModel.factory(context)
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activePresetId by viewModel.activePresetId.collectAsStateWithLifecycle()
    val syncError by viewModel.syncError.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val appearanceSettings = LocalAppearanceSettingsManager.current

    val coroutineScope = rememberCoroutineScope()

    // Tema selezionato al momento dell'export (non necessariamente quello attivo).
    var pendingExportPreset by remember { mutableStateOf<AppearancePreset?>(null) }

    // Incrementato dopo un salvataggio: il dialog torna alla tab Installati.
    var showInstalledSignal by remember { mutableStateOf(0) }

    var qrScanDialog by remember { mutableStateOf(false) }
    var themeQrContent by remember { mutableStateOf<String?>(null) }
    var themeQrTitle by remember { mutableStateOf("") }
    var publishPreset by remember { mutableStateOf<AppearancePreset?>(null) }
    var pendingImportedTheme by remember { mutableStateOf<AppearancePreset?>(null) }
    var pendingApplyPreset by remember { mutableStateOf<AppearancePreset?>(null) }

    // ---------------------------------------------------------
    // 1. LAUNCHER PER L'EXPORT (Salvataggio su file)
    // ---------------------------------------------------------
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult

        coroutineScope.launch {
            try {
                val basePreset = pendingExportPreset
                    ?: throw IllegalStateException("Nessun tema selezionato per l'export")

                // Se sto esportando il tema attivo includo le personalizzazioni
                // correnti; per gli altri temi esporto lo snapshot salvato nel DB.
                val presetToExport = if (basePreset.id == activePresetId) {
                    basePreset.copy(settings = appearanceSettings.activeSettings.value)
                } else {
                    basePreset
                }
                val json = ThemeFileJson.encodeToString(presetToExport.toDto())

                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                        outputStream.write(json.toByteArray())
                    } ?: throw FileNotFoundException("Impossibile scrivere il file")
                }

                snackbarHostState.showSnackbar(
                    context.getString(R.string.settings_themes_exported)
                )
            } catch (e: Exception) {
                Timber.e(e, "Errore durante l'esportazione del tema")
                snackbarHostState.showSnackbar(context.getString(R.string.error))
            }
        }
    }

    // ---------------------------------------------------------
    // 2. LAUNCHER PER L'IMPORT (Apertura file)
    // ---------------------------------------------------------
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult

        coroutineScope.launch {
            try {
                // Leggo il testo dal file scelto
                val json = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: throw FileNotFoundException("Impossibile leggere il file")
                }

                // Deserializzo e mostro la conferma prima di salvare/applicare.
                val dto = JsonManager.decodeFromString<AppearancePresetDto>(json)
                dto.validateChecksum()
                pendingImportedTheme = dto.toDomain()
            } catch (e: Exception) {
                Timber.e(e, "Errore durante l'importazione del tema (JSON non valido?)")
                snackbarHostState.showSnackbar(context.getString(R.string.settings_themes_invalid_link))
            }
        }
    }

    // ---------------------------------------------------------
    // 3. IMPORT DA LINK/CODICE CONDIVISO
    // ---------------------------------------------------------
    var importLinkDialog by remember { mutableStateOf(false) }

    if (importLinkDialog) {
        InputTextDialog(
            onDismiss = { importLinkDialog = false },
            title = context.getString(R.string.settings_themes_import_link),
            value = "",
            placeholder = context.getString(R.string.settings_themes_import_link_placeholder),
            setValue = { text ->
                importLinkDialog = false
                if (text.isNotBlank()) {
                    coroutineScope.launch {
                        viewModel.previewSharedPreset(text.trim())
                            .onSuccess { preset ->
                                pendingImportedTheme = preset
                            }
                            .onFailure { e ->
                                Timber.e(e, "Errore durante l'importazione del tema da link")
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.settings_themes_invalid_link)
                                )
                            }
                    }
                }
            }
        )
    }

    // ---------------------------------------------------------
    // 4. SALVA LE IMPOSTAZIONI CORRENTI COME NUOVO TEMA
    // ---------------------------------------------------------
    var saveAsNewDialog by remember { mutableStateOf(false) }

    if (saveAsNewDialog) {
        InputTextDialog(
            onDismiss = { saveAsNewDialog = false },
            title = context.getString(R.string.settings_themes_save_as_new),
            value = "",
            placeholder = context.getString(R.string.settings_themes_save_name_placeholder),
            setValue = { name ->
                saveAsNewDialog = false
                coroutineScope.launch {
                    val saved = appearanceSettings.saveAsNewTheme(name)
                    showInstalledSignal++
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.settings_themes_saved_as, saved.name)
                    )
                }
            }
        )
    }

    // ---------------------------------------------------------
    // 5. IMPORTA DA QR CODE
    // ---------------------------------------------------------
    if (qrScanDialog) {
        Dialog(
            onDismissRequest = { qrScanDialog = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                ScanQrScreen { scanned ->
                    qrScanDialog = false
                    coroutineScope.launch {
                        viewModel.previewSharedPreset(scanned)
                            .onSuccess { preset ->
                                pendingImportedTheme = preset
                            }
                            .onFailure { e ->
                                Timber.e(e, "Errore durante l'importazione del tema da QR")
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.settings_themes_invalid_link)
                                )
                            }
                    }
                }

                IconButton(
                    icon = R.drawable.close,
                    color = Color.White,
                    onClick = { qrScanDialog = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(24.dp)
                        .size(28.dp)
                )
            }
        }
    }

    // ---------------------------------------------------------
    // 5b. CONFERMA IMPORTAZIONE
    // ---------------------------------------------------------
    pendingImportedTheme?.let { preset ->
        ThemeImportConfirmDialog(
            preset = preset,
            onDismiss = { pendingImportedTheme = null },
            onConfirm = {
                coroutineScope.launch {
                    appearanceSettings.importAndApplyPreset(preset)
                    pendingImportedTheme = null
                    showInstalledSignal++
                }
            }
        )
    }

    // ---------------------------------------------------------
    // 5c. CONFERMA APPLICAZIONE TEMA
    // ---------------------------------------------------------
    pendingApplyPreset?.let { preset ->
        ThemeApplyConfirmDialog(
            preset = preset,
            onDismiss = { pendingApplyPreset = null },
            onConfirm = {
                pendingApplyPreset = null
                coroutineScope.launch {
                    appearanceSettings.applyPreset(preset)
                    onDismiss()
                }
            }
        )
    }

    // ---------------------------------------------------------
    // 6. MOSTRA QR DEL TEMA
    // ---------------------------------------------------------
    themeQrContent?.let { content ->
        ThemeQrDialog(
            content = content,
            title = themeQrTitle,
            onDismiss = { themeQrContent = null }
        )
    }

    // ---------------------------------------------------------
    // 7. PUBLISH THEME (manifest + GitHub issue)
    // ---------------------------------------------------------
    publishPreset?.let { selected ->
        val preset = if (selected.id == activePresetId) {
            selected.copy(settings = appearanceSettings.activeSettings.value)
        } else {
            selected
        }
        ThemePublishDialog(
            preset = preset,
            onDismiss = { publishPreset = null },
            onCopyManifest = { manifest ->
                runCatching {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("RiPlay theme manifest", manifest))
                }.onFailure { Timber.e(it, "Impossibile copiare il manifest") }
            },
            onOpenGitHub = { manifest, themeName ->
                runCatching {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("RiPlay theme manifest", manifest))
                }.onFailure { Timber.e(it, "Impossibile copiare il manifest") }

                val url = "https://github.com/fast4x/RiPlay/issues/new" +
                    "?template=theme_submission.yml" +
                    "&title=" + URLEncoder.encode("[THEME] $themeName", "UTF-8") +
                    "&labels=theme"

                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }.onSuccess {
                    publishPreset = null
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(
                            context.getString(R.string.settings_themes_publish_copied)
                        )
                    }
                }.onFailure {
                    Timber.e(it, "Impossibile aprire GitHub")
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(
                            context.getString(R.string.settings_themes_publish_no_browser)
                        )
                    }
                }
            }
        )
    }

    LaunchedEffect(syncError) {
        syncError?.let { snackbarHostState.showSnackbar(it) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is PresetEvent.Applied -> {
                    Timber.d("AppearancePreset Applied  \"${event.presetName}\" ")
                    onDismiss()
                }
                is PresetEvent.Shared -> {
                    runCatching {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText("RiPlay theme", event.shareUrl)
                        )
                    }.onFailure { Timber.e(it, "Impossibile copiare il link del tema") }

                    snackbarHostState.showSnackbar(
                        context.getString(R.string.settings_themes_link_copied)
                    )

                    runCatching {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, event.shareUrl)
                        }
                        context.startActivity(
                            Intent.createChooser(sendIntent, null)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.onFailure { Timber.e(it, "Nessuna app per condividere il tema") }
                }
                is PresetEvent.Error -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    // ---------------------------------------------------------
    // UI DIALOG
    // ---------------------------------------------------------
    Box {
        AppearancePresetDialog(
            activePresetId = activePresetId,
            uiState = uiState,
            onDismiss = onDismiss,
            onSelect = {
                pendingApplyPreset = it
            },
            onShare = { preset ->
                // Se condivido il tema attivo includo le personalizzazioni correnti.
                val presetToShare = if (preset.id == activePresetId) {
                    preset.copy(settings = appearanceSettings.activeSettings.value)
                } else {
                    preset
                }
                viewModel.sharePreset(presetToShare)
            },
            onExport = { preset ->
                pendingExportPreset = preset
                val safeName = preset.name
                    .take(24)
                    .replace(Regex("[^A-Za-z0-9._-]"), "_")
                    .ifBlank { "theme" }
                exportLauncher.launch("RP_Theme_$safeName.json")
            },
            onImport = {
                importLauncher.launch("application/json")
            },
            onImportLink = { importLinkDialog = true },
            onScanQr = { qrScanDialog = true },
            onShowQr = { preset ->
                coroutineScope.launch {
                    val content = if (preset.source == PresetSource.REMOTE) {
                        "https://fast4x.github.io/RiPlay/themes/?id=${Uri.encode(preset.id)}"
                    } else {
                        val presetToShare = if (preset.id == activePresetId) {
                            preset.copy(settings = appearanceSettings.activeSettings.value)
                        } else {
                            preset
                        }
                        viewModel.createShareLink(presetToShare).getOrElse { e ->
                            Timber.e(e, "Impossibile creare il link per il QR")
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.settings_themes_invalid_link)
                            )
                            return@launch
                        }
                    }

                    if (content.length > 2000) {
                        snackbarHostState.showSnackbar(
                            context.getString(R.string.settings_themes_qr_too_large)
                        )
                    } else {
                        themeQrTitle = preset.name
                        themeQrContent = content
                    }
                }
            },
            onPublish = { publishPreset = it },
            onInstall = { preset ->
                coroutineScope.launch {
                    appearanceSettings.installPreset(preset)
                    onDismiss()
                }
            },
            onRefresh = { viewModel.refreshRemotePresets(force = true) },
            onSaveAsNew = { saveAsNewDialog = true },
            onSaveChanges = {
                coroutineScope.launch {
                    val saved = appearanceSettings.saveCurrentOverride()
                    if (saved != null) showInstalledSignal++
                    snackbarHostState.showSnackbar(
                        if (saved != null) {
                            context.getString(R.string.settings_themes_saved_named, saved.name)
                        } else {
                            context.getString(R.string.error)
                        }
                    )
                }
            },
            showInstalledSignal = showInstalledSignal,
            onDelete = { deletePresetId ->
                coroutineScope.launch {
                    appearanceSettings.deletePreset(deletePresetId)
                }
            }
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 90.dp)
        )
    }
}