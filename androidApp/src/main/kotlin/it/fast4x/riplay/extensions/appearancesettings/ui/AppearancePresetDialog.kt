package it.fast4x.riplay.extensions.appearancesettings.ui

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import coil.compose.AsyncImage
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.R
import it.fast4x.riplay.extensions.appearancesettings.models.AppearancePreset
import it.fast4x.riplay.extensions.appearancesettings.models.PresetSource
import it.fast4x.riplay.extensions.appearancesettings.models.PresetUiState
import it.fast4x.riplay.ui.components.themed.IconButton
import it.fast4x.riplay.ui.styling.medium
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.getRoundnessShape
import it.fast4x.riplay.utils.typography
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun AppearancePresetDialog(
    activePresetId: String?,
    uiState: it.fast4x.riplay.extensions.appearancesettings.models.PresetUiState,
    onDismiss: () -> Unit,
    onSelect: (it.fast4x.riplay.extensions.appearancesettings.models.AppearancePreset) -> Unit,
    onShare: (it.fast4x.riplay.extensions.appearancesettings.models.AppearancePreset) -> Unit = {},
    onExport: (AppearancePreset) -> Unit,
    onImport: () -> Unit,
    onImportLink: () -> Unit = {},
    onInstall: (AppearancePreset) -> Unit = {},
    onRefresh: () -> Unit = {},
    onSaveAsNew: () -> Unit = {},
    onSaveChanges: () -> Unit = {},
    onScanQr: () -> Unit = {},
    onShowQr: (AppearancePreset) -> Unit = {},
    onPublish: (AppearancePreset) -> Unit = {},
    showInstalledSignal: Int = 0,
    onDelete: (String) -> Unit = {}
) {
    val success = uiState as? PresetUiState.Success
    val installedPresets = success?.presets ?: emptyList()
    val catalogPresets = success?.catalog ?: emptyList()

    var showCatalog by rememberSaveable { mutableStateOf(false) }
    var actionsMenuExpanded by remember { mutableStateOf(false) }
    var showGallery by rememberSaveable { mutableStateOf(false) }
    var galleryQuery by rememberSaveable { mutableStateOf("") }
    val dialogScope = rememberCoroutineScope()
    val presets = if (showCatalog) catalogPresets else installedPresets

    val images = presets.map { it.imageRes ?: R.drawable.theme_preview_placeholder }
    val pagerStateAppearance = rememberPagerState(pageCount = { images.size })

    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val activeIndex = installedPresets.indexOfFirst { it.id == activePresetId }
    val activePreset = installedPresets.firstOrNull { it.id == activePresetId }
    val selectedPreset = presets.getOrNull(pagerStateAppearance.settledPage)
    val activeThemeReadOnly = activePreset?.source == PresetSource.BUILTIN ||
        activePreset?.source == PresetSource.REMOTE
    val activeThemeName = activePreset?.name
    LaunchedEffect(activeIndex, showCatalog) {
        val target = if (showCatalog) {
            if (catalogPresets.isEmpty()) -1 else 0
        } else {
            activeIndex
        }
        if (target >= 0) pagerStateAppearance.scrollToPage(target)
    }

    // Dopo un salvataggio torna alla tab Installati per mostrare il tema salvato.
    LaunchedEffect(showInstalledSignal) {
        if (showInstalledSignal > 0) {
            showCatalog = false
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .background(color = ThemeManagerPalette.background0).fillMaxSize()
    ) {
        // Barra superiore fissa: sempre visibile, non coperta dalle anteprime.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .background(ThemeManagerPalette.background0)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { showCatalog = false },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (!showCatalog) ThemeManagerPalette.accent.copy(alpha = 0.18f)
                            else Color.Transparent
                        )
                ) {
                    Text(
                        text = "${stringResource(R.string.settings_themes_tab_installed)} (${installedPresets.size})",
                        style = if (!showCatalog) typography().xs.medium else typography().xs,
                        color = if (!showCatalog) ThemeManagerPalette.accent else ThemeManagerPalette.textSecondary
                    )
                }
                TextButton(
                    onClick = { showCatalog = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (showCatalog) ThemeManagerPalette.accent.copy(alpha = 0.18f)
                            else Color.Transparent
                        )
                ) {
                    Text(
                        text = "${stringResource(R.string.settings_themes_tab_community)} (${catalogPresets.size})",
                        style = if (showCatalog) typography().xs.medium else typography().xs,
                        color = if (showCatalog) ThemeManagerPalette.accent else ThemeManagerPalette.textSecondary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                val isLoading = success?.isLoading == true || uiState is PresetUiState.Loading
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp),
                        color = ThemeManagerPalette.accent,
                        strokeWidth = 2.dp
                    )
                }

                Box {
                    IconButton(
                        icon = R.drawable.ellipsis_vertical,
                        color = ThemeManagerPalette.text,
                        indication = ripple(false),
                        onClick = { actionsMenuExpanded = true },
                        modifier = Modifier.size(24.dp)
                    )

                    DropdownMenu(
                        expanded = actionsMenuExpanded,
                        onDismissRequest = { actionsMenuExpanded = false },
                        containerColor = ThemeManagerPalette.background1
                    ) {
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = when {
                                            activePreset == null -> stringResource(R.string.settings_themes_save_changes)
                                            activeThemeReadOnly -> stringResource(R.string.settings_themes_save_changes)
                                            else -> stringResource(
                                                R.string.settings_themes_save_changes_named,
                                                activeThemeName ?: ""
                                            )
                                        },
                                        style = typography().xs,
                                        color = ThemeManagerPalette.text
                                    )
                                    Text(
                                        text = if (activeThemeReadOnly) {
                                            stringResource(R.string.settings_themes_save_changes_copy_hint)
                                        } else {
                                            stringResource(R.string.settings_themes_save_changes_hint)
                                        },
                                        style = typography().xxxs,
                                        color = ThemeManagerPalette.textSecondary
                                    )
                                }
                            },
                            leadingIcon = {
                                Image(
                                    painter = painterResource(R.drawable.checked),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(ThemeManagerPalette.textSecondary),
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            onClick = {
                                actionsMenuExpanded = false
                                onSaveChanges()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = stringResource(R.string.settings_themes_save_as_new),
                                        style = typography().xs,
                                        color = ThemeManagerPalette.text
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_themes_save_as_new_hint),
                                        style = typography().xxxs,
                                        color = ThemeManagerPalette.textSecondary
                                    )
                                }
                            },
                            leadingIcon = {
                                Image(
                                    painter = painterResource(R.drawable.add),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(ThemeManagerPalette.textSecondary),
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            onClick = {
                                actionsMenuExpanded = false
                                onSaveAsNew()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = stringResource(R.string.settings_themes_show_qr),
                                        style = typography().xs,
                                        color = ThemeManagerPalette.text
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_themes_show_qr_hint),
                                        style = typography().xxxs,
                                        color = ThemeManagerPalette.textSecondary
                                    )
                                }
                            },
                            leadingIcon = {
                                Image(
                                    painter = painterResource(R.drawable.qr_code),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(ThemeManagerPalette.textSecondary),
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            onClick = {
                                actionsMenuExpanded = false
                                selectedPreset?.let(onShowQr)
                            }
                        )
                        if (selectedPreset != null &&
                            selectedPreset.source != PresetSource.BUILTIN &&
                            selectedPreset.source != PresetSource.REMOTE
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = stringResource(R.string.settings_themes_publish),
                                            style = typography().xs,
                                            color = ThemeManagerPalette.text
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_themes_publish_hint),
                                            style = typography().xxxs,
                                            color = ThemeManagerPalette.textSecondary
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Image(
                                        painter = painterResource(R.drawable.cloud),
                                        contentDescription = null,
                                        colorFilter = ColorFilter.tint(ThemeManagerPalette.textSecondary),
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                onClick = {
                                    actionsMenuExpanded = false
                                    onPublish(selectedPreset)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = stringResource(R.string.settings_themes_scan_qr),
                                        style = typography().xs,
                                        color = ThemeManagerPalette.text
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_themes_scan_qr_hint),
                                        style = typography().xxxs,
                                        color = ThemeManagerPalette.textSecondary
                                    )
                                }
                            },
                            leadingIcon = {
                                Image(
                                    painter = painterResource(R.drawable.qr_code_reader),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(ThemeManagerPalette.textSecondary),
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            onClick = {
                                actionsMenuExpanded = false
                                onScanQr()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = stringResource(R.string.settings_themes_browse_gallery),
                                        style = typography().xs,
                                        color = ThemeManagerPalette.text
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_themes_browse_gallery_hint),
                                        style = typography().xxxs,
                                        color = ThemeManagerPalette.textSecondary
                                    )
                                }
                            },
                            leadingIcon = {
                                Image(
                                    painter = painterResource(R.drawable.menu),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(ThemeManagerPalette.textSecondary),
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            onClick = {
                                actionsMenuExpanded = false
                                showGallery = true
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = stringResource(R.string.settings_themes_refresh),
                                        style = typography().xs,
                                        color = ThemeManagerPalette.text
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_themes_refresh_hint),
                                        style = typography().xxxs,
                                        color = ThemeManagerPalette.textSecondary
                                    )
                                }
                            },
                            leadingIcon = {
                                Image(
                                    painter = painterResource(R.drawable.refresh),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(ThemeManagerPalette.textSecondary),
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            onClick = {
                                actionsMenuExpanded = false
                                onRefresh()
                            }
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            HorizontalPager(
                state = pagerStateAppearance,
                pageSize = PageSize.Fill,
                beyondViewportPageCount = 0,
                modifier = Modifier.fillMaxWidth()
            ) { index ->
                val preset = presets[index]
                val imageModifier = Modifier.align(Alignment.Center)

                if (!preset.imageUrl.isNullOrBlank()) {
                    // Anteprima remota dal catalogo (Coil, già configurato nell'app).
                    AsyncImage(
                        model = preset.imageUrl,
                        contentDescription = preset.name,
                        contentScale = ContentScale.Inside,
                        modifier = imageModifier
                    )
                } else {
                    Image(
                        painter = painterResource(preset.imageRes ?: R.drawable.theme_preview_placeholder),
                        contentDescription = preset.name,
                        contentScale = ContentScale.Inside,
                        modifier = imageModifier
                    )
                }
            }
            if (presets.isEmpty()) {
                Text(
                    text = if (showCatalog) "No community themes yet" else "No themes installed",
                    style = typography().s,
                    color = ThemeManagerPalette.textDisabled,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // Sfumatura dietro titolo/autore: le preview possono essere chiare
            // e il testo del manager usa sempre una palette scura.
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(180.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.72f),
                                Color.Transparent
                            )
                        )
                    )
            )

            AnimatedContent(
                targetState = presets.getOrNull(pagerStateAppearance.currentPage),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.align(Alignment.TopStart).padding(top = 20.dp)
            ) { preset ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                ) {
                    Text(
                        text = preset?.name ?: "",
                        style = typography().xl,
                        color = ThemeManagerPalette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (preset?.source) {
                                PresetSource.BUILTIN -> "Built-in"
                                PresetSource.REMOTE -> "Community"
                                PresetSource.USER -> "Yours"
                                PresetSource.IMPORTED -> "Imported"
                                PresetSource.SHARED -> "Shared"
                                null -> ""
                            },
                            style = typography().xxxs,
                            color = ThemeManagerPalette.textSecondary,
                            maxLines = 1
                        )

                        Text(
                            text = preset?.author?.let { "by $it" } ?: "",
                            style = typography().xs,
                            color = ThemeManagerPalette.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp)
                        )
                    }
                }

                if (preset?.id == activePresetId && !showCatalog)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 96.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(R.drawable.checkmark),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(ThemeManagerPalette.text),
                            modifier = Modifier
                                .size(24.dp)
                        )
                    }
            }
            Box(
                modifier = Modifier
                    .padding(bottom = 30.dp)
                    .padding(horizontal = 15.dp)
                    .background(
                        ThemeManagerPalette.background0.copy(alpha = 0.82f),
                        appearanceSettings.thumbnailRoundness.shape()
                    )
                    .align(Alignment.BottomCenter),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(5.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        icon = R.drawable.chevron_down,
                        color = ThemeManagerPalette.text,
                        indication = ripple(false),
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(24.dp)
                    )
                    if (!showCatalog &&
                        presets.getOrNull(pagerStateAppearance.settledPage)?.source != PresetSource.BUILTIN
                    )
                        IconButton(
                            icon = R.drawable.close,
                            color = ThemeManagerPalette.text,
                            indication = ripple(false),
                            onClick = {
                                val presetId = presets.getOrNull(pagerStateAppearance.settledPage)?.id
                                if (presetId != null) onDelete(presetId)
                            },
                            modifier = Modifier
                                .size(24.dp)
                        )

                    IconButton(
                        icon = R.drawable.share_social,
                        color = ThemeManagerPalette.text,
                        indication = ripple(false),
                        onClick = {
                            val preset = presets.getOrNull(pagerStateAppearance.settledPage)
                            if (preset != null) onShare(preset)
                        },
                        modifier = Modifier
                            .size(24.dp)
                    )

                    IconButton(
                        icon = R.drawable.export,
                        color = ThemeManagerPalette.text,
                        indication = ripple(false),
                        onClick = {
                            val preset = presets.getOrNull(pagerStateAppearance.settledPage)
                            if (preset != null) onExport(preset)
                        },
                        modifier = Modifier
                            .size(24.dp)
                    )
                    IconButton(
                        icon = R.drawable.resource_import,
                        color = ThemeManagerPalette.text,
                        indication = ripple(false),
                        onClick = { onImport() },
                        modifier = Modifier
                            .size(24.dp)
                    )
                    IconButton(
                        icon = R.drawable.link,
                        color = ThemeManagerPalette.text,
                        indication = ripple(false),
                        onClick = { onImportLink() },
                        modifier = Modifier
                            .size(24.dp)
                    )

                    if (showCatalog) {
                        val preset = presets.getOrNull(pagerStateAppearance.settledPage)
                        if (preset != null) {
                            val isInstalled = preset.installed || preset.id == activePresetId
                            IconButton(
                                icon = if (isInstalled) R.drawable.checkmark else R.drawable.download,
                                color = ThemeManagerPalette.text,
                                indication = ripple(false),
                                onClick = {
                                    if (isInstalled) onSelect(preset) else onInstall(preset)
                                },
                                modifier = Modifier
                                    .size(24.dp)
                            )
                        }
                    } else if (presets.getOrNull(pagerStateAppearance.settledPage)?.id != activePresetId) {
                        IconButton(
                            icon = R.drawable.checkmark,
                            color = ThemeManagerPalette.text,
                            indication = ripple(false),
                            onClick = {
                                val preset = presets.getOrNull(pagerStateAppearance.settledPage)
                                if (preset != null) onSelect(preset)
                            },
                            modifier = Modifier
                                .size(24.dp)
                        )
                    }
                }
            }
            Row(
                Modifier
                    .height(20.dp)
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(images.size) { iteration ->
                    val isActive = !showCatalog && activeIndex == iteration
                    val lineWeight = animateFloatAsState(
                        targetValue = if (pagerStateAppearance.currentPage == iteration) 1.5f
                        else if (iteration < pagerStateAppearance.currentPage) 0.5f
                        else 1f,
                        label = "weight",
                        animationSpec = tween(300, easing = EaseInOut)
                    )
                    val color = if (pagerStateAppearance.currentPage == iteration)
                        if (isActive) ThemeManagerPalette.accent
                        else Color.White else
                            if (isActive) ThemeManagerPalette.accent.copy(alpha = 0.5f)
                            else Color.White.copy(alpha = 0.5f)

                    Box(
                        modifier = Modifier
                            .padding(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(color)
                            .weight(lineWeight.value)
                            .size(5.dp)
                    )
                }
            }

            if (showGallery) {
                ThemeGalleryOverlay(
                    presets = presets,
                    activePresetId = activePresetId,
                    query = galleryQuery,
                    onQueryChange = { galleryQuery = it },
                    onClose = { showGallery = false },
                    onSelect = { preset ->
                        showGallery = false
                        val index = presets.indexOf(preset)
                        if (index >= 0) dialogScope.launch {
                            pagerStateAppearance.scrollToPage(index)
                        }
                    }
                )
            }
        }
    }

}