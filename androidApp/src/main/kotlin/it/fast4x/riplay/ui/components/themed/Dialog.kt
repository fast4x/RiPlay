package it.fast4x.riplay.ui.components.themed

import it.fast4x.riplay.ui.components.atelier.AtelierType

import it.fast4x.riplay.ui.components.atelier.atelierShapes

import it.fast4x.riplay.data.models.icon
import it.fast4x.riplay.data.insertMediaItem
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Checkbox
import androidx.compose.material.CheckboxDefaults
import androidx.compose.material.Text
import androidx.compose.material.TextField
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import coil.compose.AsyncImage
import coil.request.ImageRequest
import it.fast4x.environment.Environment
import it.fast4x.environment.EnvironmentExt
import it.fast4x.environment.models.bodies.SearchBody
import it.fast4x.environment.models.responses.CachedAccountProfile
import it.fast4x.environment.requests.searchPage
import it.fast4x.environment.utils.fromMusicShelfRenderer
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.Database.Companion.update
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.R
import it.fast4x.riplay.enums.ColorPaletteMode
import it.fast4x.riplay.enums.ValidationType
import it.fast4x.riplay.data.models.Artist
import it.fast4x.riplay.data.models.Info
import it.fast4x.riplay.ui.styling.favoritesIcon
import it.fast4x.riplay.ui.styling.shimmer
import it.fast4x.riplay.ui.styling.center
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.commonutils.toThumbnail
import it.fast4x.riplay.utils.drawCircle
import it.fast4x.riplay.utils.isLandscape
import it.fast4x.riplay.utils.isValidIP
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.data.models.Album
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.data.models.Queues
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.SongAlbumMap
import it.fast4x.riplay.data.models.SongArtistMap
import it.fast4x.riplay.data.models.SongPlaylistMap
import it.fast4x.riplay.data.models.WebDavAccount
import it.fast4x.riplay.data.models.defaultQueue
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.extensions.persist.persist
import it.fast4x.riplay.ui.items.SongItem
import it.fast4x.riplay.ui.screens.settings.isYtSyncEnabled
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.px
import it.fast4x.riplay.utils.appContext
import it.fast4x.riplay.utils.asMediaItem
import it.fast4x.riplay.utils.asSong
import it.fast4x.riplay.utils.isValidHex
import it.fast4x.riplay.utils.isValidHttpUrl
import it.fast4x.riplay.utils.removeYTSongFromPlaylist
import it.fast4x.riplay.utils.getRoundnessShape
import it.fast4x.riplay.utils.getUpdateDownloadUrl
import it.fast4x.riplay.utils.isLocal
import it.fast4x.riplay.utils.thumbnailShape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import timber.log.Timber
import kotlin.collections.forEach
import kotlin.toString


@Composable
fun ConfirmationDialog(
    text: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    onCheckBox: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    cancelText: String = stringResource(R.string.cancel),
    confirmText: String = stringResource(R.string.confirm),
    checkBoxText: String = "",
    onCancel: () -> Unit = onDismiss,
    cancelBackgroundPrimary: Boolean = false,
    confirmBackgroundPrimary: Boolean = true
) {

    var checkedState by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colorPalette().background1,
        modifier = modifier,

        text = {
            Column {
                Text(
                    text = text,
                    style = AtelierType.body.copy(color = colorPalette().text)
                )

                if (checkBoxText.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 16.dp)
                    ) {
                        Checkbox(
                            checked = checkedState,
                            onCheckedChange = {
                                checkedState = it
                                onCheckBox(it)
                            }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = checkBoxText,
                            style = AtelierType.body.copy(color = colorPalette().text)
                        )
                    }
                }
            }
        },

        confirmButton = {
            DialogTextButton(
                text = confirmText,
                primary = confirmBackgroundPrimary,
                onClick = {
                    onConfirm()
                    onDismiss()
                }
            )
        },


        dismissButton = {
            DialogTextButton(
                text = cancelText,
                primary = cancelBackgroundPrimary,
                onClick = onCancel
            )
        }
    )
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
inline fun DefaultDialog(
    noinline onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    crossinline content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            horizontalAlignment = horizontalAlignment,
            modifier = modifier
                .padding(all = 10.dp)
                .background(
                    color = colorPalette().background1,
                    shape = getRoundnessShape()
                )
                .padding(horizontal = 24.dp, vertical = 16.dp),
            content = content
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ValueSelectorDialog(
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
    title: String,
    titleSecondary: String? = null,
    selectedValue: T,
    values: List<T>,
    onValueSelected: (T) -> Unit,
    valueText: @Composable (T) -> String = { it.toString() }
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = modifier,
            shape = getRoundnessShape(),
            tonalElevation = 6.dp,
            color = colorPalette().background1
        ) {
            Column(
                modifier = Modifier
                    .padding(vertical = 24.dp)
            ) {
                // Header
                Text(
                    text = title,
                    style = AtelierType.cardTitle.copy(color = colorPalette().text),
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                if (titleSecondary != null) {
                    Text(
                        text = titleSecondary,
                        style = AtelierType.label.copy(color = colorPalette().text),
                        color = colorPalette().background1,
                        modifier = Modifier
                            .padding(horizontal = 24.dp)
                            .padding(top = 8.dp)
                    )
                }

                // Divider
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = colorPalette().accent
                )

                // List
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                ) {
                    values.forEach { value ->
                        val isSelected = selectedValue == value

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = isSelected,
                                    onClick = {
                                        onValueSelected(value)
                                        onDismiss()
                                    },
                                    role = androidx.compose.ui.semantics.Role.RadioButton
                                )
                                .padding(horizontal = 24.dp, vertical = 8.dp)
                        ) {

                            RadioButton(
                                selected = isSelected,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = colorPalette().accent,
                                    unselectedColor = colorPalette().text
                                )
                            )

                            Spacer(Modifier.width(12.dp))

                            Text(
                                text = valueText(value),
                                style = AtelierType.body.copy(color = colorPalette().text).merge(
                                    TextStyle(color = if (isSelected) colorPalette().accent else colorPalette().text)
                                )
                            )
                        }
                    }
                }

                // Footer
                Box(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(end = 24.dp, top = 12.dp)
                ) {
                    TextButton (onClick = onDismiss) {
                        Text(stringResource(R.string.cancel), color = colorPalette().text)
                    }
                }
            }
        }
    }
}


@Composable
fun SelectorWebDavAccountDialog(
    onDismiss: () -> Unit,
    title: String,
    values: List<WebDavAccount>,
    onValueSelected: (WebDavAccount) -> Unit,
    modifier: Modifier = Modifier,
    onNewAccount: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()

    var accountToDelete by remember {
        mutableStateOf<WebDavAccount?>(null)
    }

    accountToDelete?.let { account ->
        val message = if (account.isMusicSource) {
            stringResource(R.string.webdav_account_dialog_delete_music_source, account.name)
        } else {
            stringResource(R.string.webdav_account_dialog_delete_backup, account.name)
        }

        ConfirmationDialog(
            text = message,
            onDismiss = {
                accountToDelete = null
            },
            onConfirm = {
                coroutineScope.launch {
                    Timber.d("SelectorWebDavAccountDialog Deleting account ${account.name}")
                    Database.webDavAccountDao().deleteAccountAndAllData(account)
                    accountToDelete = null
                    onDismiss()
                }
            }
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(atelierShapes().card),
            tonalElevation = 6.dp,
            color = colorPalette().background1
        ) {
            Column(
                modifier = Modifier.padding(vertical = 24.dp)
            ) {

                Text(
                    text = title,
                    style = AtelierType.cardTitle.copy(color = colorPalette().text),
                    modifier = Modifier.padding(horizontal = 24.dp)
                )


                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = colorPalette().accent
                )

                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                ) {
                    values.distinct().sortedBy { it.isMusicSource }.forEach { account ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(40.dp)
                                .clickable {
                                    onValueSelected(account)
                                    onDismiss()
                                }
                                .padding(horizontal = 24.dp, vertical = 6.dp)
                                .background(
                                    colorPalette().accent
                                        .copy(alpha = if (account.isMusicSource) .2f else .5f),
                                    getRoundnessShape()
                                )
                        ) {
                            Icon(
                                painter = painterResource(id = account.icon),
                                contentDescription = null,
                                tint = colorPalette().text,
                                modifier = Modifier
                                    .size(24.dp)
                                    .padding(start = 4.dp)
                            )
                            Spacer(Modifier.width(12.dp))

                            Text(
                                text = account.name,
                                style = AtelierType.body.copy(color = colorPalette().text),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            IconButton(
                                onClick = {
                                    accountToDelete = account
                                },
                                icon = R.drawable.trash,
                                color = colorPalette().text,
                                modifier = Modifier
                                    .size(24.dp)
                                    .padding(end = 4.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = colorPalette().accent
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(12.dp)
                        .fillMaxWidth()
                ) {
                    TextButton(onClick = onNewAccount) {
                        Text(
                            stringResource(R.string.webdav_account_dialog_add_new),
                            color = colorPalette().text
                        )
                    }

                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel), color = colorPalette().text)
                    }
                }
            }
        }
    }
}

@Composable
fun SelectorDialog(
    onDismiss: () -> Unit,
    title: String,
    values: List<Info>?,
    onValueSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    showItemsIcon: Boolean = false
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(atelierShapes().card),
            tonalElevation = 6.dp,
            color = colorPalette().background1
        ) {
            Column(
                modifier = Modifier.padding(vertical = 24.dp)
            ) {
                // Title
                Text(
                    text = title,
                    style =  AtelierType.cardTitle.copy(color = colorPalette().text),
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                // Divider
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = colorPalette().accent
                )

                // List
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                ) {
                    values?.distinct()?.forEach { value ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onValueSelected(value.id)
                                    onDismiss()
                                }
                                .padding(horizontal = 24.dp, vertical = 12.dp)
                        ) {
                            if (showItemsIcon) {
                                Icon(
                                    painter = painterResource(id = R.drawable.playlist),
                                    contentDescription = null,
                                    tint = colorPalette().text,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                            }

                            Text(
                                text = value.name ?: "Not selectable",
                                style = AtelierType.body.copy(color = colorPalette().text),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Footer
                Box(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(end = 24.dp, top = 8.dp)
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel), color = colorPalette().text)
                    }
                }
            }
        }
    }
}

@ExperimentalSerializationApi
@Composable
fun SelectorArtistsDialog(
    onDismiss: () -> Unit,
    title: String,
    values: List<Info>?,
    onValueSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val configuration = LocalConfiguration.current
    val screenWidth = configuration.screenWidthDp.dp
    val screenHeight = configuration.screenHeightDp.dp

    val dialogSize = if (isLandscape) (screenHeight * 0.85f) else (screenWidth * 0.85f)

    //val thumbnailRoundness by rememberPreference(THUMBNAIL_ROUNDNESS.key, ThumbnailRoundness.Light)
    val thumbnailRoundness = appearanceSettings.thumbnailRoundness
    //val colorPaletteMode by rememberPreference(COLOR_PALETTE_MODE.key, ColorPaletteMode.Dark)
    val colorPaletteMode = appearanceSettings.colorPaletteMode

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = modifier
                .size(dialogSize)
                .clip(thumbnailRoundness.shape()),
            color = colorPalette().background1,
            tonalElevation = 8.dp
        ) {
            if (values != null) {
                val pagerState = rememberPagerState(pageCount = { values.size })

                Box {
                    HorizontalPager(state = pagerState) { pageIndex ->
                        val browseId = values[pageIndex].id

                        var artist by persist<Artist?>("artist/$browseId/artist")

                        LaunchedEffect(browseId) {
                            Database.artist(browseId).collect { artist = it }
                        }

                        LaunchedEffect(Unit) {
                            if (artist?.thumbnailUrl == null) {
                                withContext(Dispatchers.IO) {
                                    EnvironmentExt.getArtistPage(browseId = browseId)
                                        .onSuccess { page ->
                                            artist?.copy(thumbnailUrl = page.artist.thumbnail?.url)
                                                ?.let { update(it) }

                                            Database.artist(browseId).collect { artist = it }
                                        }
                                }
                            }
                        }

                        Box {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(artist?.thumbnailUrl?.toThumbnail(1200))
                                    .crossfade(true)
                                    .build(),
                                contentDescription = values[pageIndex].name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable {
                                        onDismiss()
                                        onValueSelected(browseId)
                                    }
                            )

                            // Badge
                            if (artist?.isYoutubeArtist == true) {
                                Image(
                                    painter = painterResource(R.drawable.internet),
                                    contentDescription = "Online artist",
                                    colorFilter = ColorFilter.tint(
                                        Color.Red.copy(alpha = 0.75f).compositeOver(Color.White)
                                    ),
                                    modifier = Modifier
                                        .padding(10.dp)
                                        .size(32.dp)
                                        .align(Alignment.TopStart)
                                )
                            }


                            values[pageIndex].name?.let { name ->
                                val cleanName = cleanPrefix(name)
                                val textStyle = AtelierType.body.copy(color = colorPalette().text)

                                val strokeColor = if (colorPaletteMode == ColorPaletteMode.Light ||
                                    (colorPaletteMode == ColorPaletteMode.System && !isSystemInDarkTheme())) {
                                    Color.White.copy(alpha = 0.5f)
                                } else {
                                    Color.Black
                                }

                                Box(modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 24.dp)
                                    .padding(horizontal = 16.dp)
                                ) {

                                    Text(
                                        text = cleanName,
                                        style = textStyle.merge(
                                            TextStyle(
                                                drawStyle = Stroke(
                                                    width = 5f,
                                                    pathEffect = null
                                                ),
                                                color = strokeColor
                                            )
                                        ),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )

                                    Text(
                                        text = cleanName,
                                        style = textStyle.merge(TextStyle(color = (colorPalette().text))),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    // Pages navigation
                    Row(
                        Modifier
                            .height(20.dp)
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        repeat(values.size) { iteration ->
                            val isSelected = pagerState.currentPage == iteration
                            val color = if (isSelected) colorPalette().text
                            else colorPalette().text.copy(alpha = 0.3f)

                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .size(if (isSelected) 10.dp else 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun InputNumericDialog(
    onDismiss: () -> Unit,
    title: String,
    value: String,
    valueMin: String,
    placeholder: String,
    setValue: (String) -> Unit,
    modifier: Modifier = Modifier
) {

    var text by remember { mutableStateOf(value) }

    var errorMessage by remember { mutableStateOf<String?>(null) }

    val errorEmpty = stringResource(R.string.value_cannot_be_empty)
    val errorGreater = stringResource(R.string.value_must_be_greater_than)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(atelierShapes().card),
            tonalElevation = 6.dp,
            color = colorPalette().background1
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(min = 280.dp)
            ) {
                // Title
                Text(
                    text = title,
                    style = AtelierType.cardTitle.copy(color = colorPalette().text),
                    color = colorPalette().text
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Input
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it.take(10)
                        errorMessage = null
                    },
                    label = { Text(placeholder, color = colorPalette().textSecondary) },
                    isError = errorMessage != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    supportingText = {
                        errorMessage?.let {
                            Text(
                                text = it,
                                color = colorPalette().red,
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colorPalette().accent,
                        unfocusedBorderColor = colorPalette().textDisabled,
                        cursorColor = colorPalette().text,
                        focusedTextColor = colorPalette().text,
                        unfocusedTextColor = colorPalette().text
                    )
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel), color = colorPalette().textSecondary)
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    TextButton(
                        onClick = {

                            val numericValue = text.toIntOrNull()

                            when {
                                text.isEmpty() -> {
                                    errorMessage = errorEmpty
                                }
                                numericValue == null -> {
                                    errorMessage = errorEmpty
                                }
                                numericValue < (valueMin.toIntOrNull() ?: 0) -> {
                                    errorMessage = "$errorGreater $valueMin"
                                }
                                else -> {
                                    setValue(text)
                                    onDismiss()
                                }
                            }
                        }
                    ) {
                        Text(stringResource(R.string.confirm), color = colorPalette().text)
                    }
                }
            }
        }
    }
}


@Composable
fun InputTextDialog(
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
    title: String,
    value: String,
    setValueRequireNotNull: Boolean = true,
    placeholder: String,
    setValue: (String) -> Unit,
    validationType: ValidationType = ValidationType.None,
    prefix: String = "",
) {

    var text by remember { mutableStateOf(cleanPrefix(value)) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var usePrefix by remember { mutableStateOf(value.startsWith(prefix)) }

    val errorEmpty = stringResource(R.string.value_cannot_be_empty)
    val errorIp = stringResource(R.string.value_must_be_ip_address)
    val errorHex = stringResource(R.string.value_must_be_hex)
    val errorUrl = stringResource(R.string.value_must_be_valid_url)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(atelierShapes().card),
            tonalElevation = 6.dp,
            color = colorPalette().background1
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(min = 280.dp)
            ) {
                // Title
                Text(
                    text = title,
                    style = AtelierType.cardTitle.copy(color = colorPalette().text),
                    color = colorPalette().text
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Input
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        errorMessage = null
                    },
                    label = { Text(placeholder, color = colorPalette().textSecondary) },
                    isError = errorMessage != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (validationType == ValidationType.Ip)
                            KeyboardType.Number else KeyboardType.Text
                    ),
                    supportingText = {
                        errorMessage?.let { error ->
                            Text(
                                text = error,
                                color = colorPalette().red,
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colorPalette().accent,
                        unfocusedBorderColor = colorPalette().textDisabled,
                        cursorColor = colorPalette().accent,
                        focusedTextColor = colorPalette().text,
                        unfocusedTextColor = colorPalette().text,
                        focusedLabelColor = colorPalette().textSecondary,
                        unfocusedLabelColor = colorPalette().textSecondary,
                        focusedPlaceholderColor = colorPalette().textSecondary,
                        unfocusedPlaceholderColor = colorPalette().textSecondary,
                        focusedContainerColor = colorPalette().background1,
                        unfocusedContainerColor = colorPalette().background1,
                        errorTextColor = colorPalette().red
                    )
                )

                // Checkbox
                if (prefix.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Checkbox(
                            checked = usePrefix,
                            onCheckedChange = { usePrefix = it }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.set_custom_value),
                            style = AtelierType.body.copy(color = colorPalette().text),
                            color = colorPalette().text
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.cancel), color = colorPalette().text)
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    TextButton(
                        onClick = {

                            val currentValue = text.trim()

                            when {
                                // 1. Check empty
                                (currentValue.isEmpty() && setValueRequireNotNull) -> {
                                    errorMessage = errorEmpty
                                }
                                // 2. Check IP
                                (validationType == ValidationType.Ip && currentValue.isNotEmpty() && !isValidIP(currentValue)) -> {
                                    errorMessage = errorIp
                                }
                                // 3. Check Hex
                                (validationType == ValidationType.Hex && currentValue.isNotEmpty() && !isValidHex(currentValue)) -> {
                                    errorMessage = errorHex
                                }
                                // 4. Check URL
                                (validationType == ValidationType.Url && currentValue.isNotEmpty() && !isValidHttpUrl(currentValue)) -> {
                                    errorMessage = errorUrl
                                }
                                // 5. Success
                                else -> {
                                    val finalValue = if (usePrefix && prefix.isNotEmpty()) {
                                        prefix + cleanPrefix(currentValue)
                                    } else {
                                        cleanPrefix(currentValue)
                                    }
                                    setValue(finalValue)
                                    onDismiss()
                                }
                            }
                        }
                    ) {
                        Text(stringResource(R.string.confirm), color = colorPalette().text)
                    }
                }
            }
        }
    }
}


@Composable
inline fun StringListDialog(
    title: String,
    addTitle: String,
    addPlaceholder: String,
    removeTitle: String,
    conflictTitle: String,
    list: List<String>,
    crossinline add: (String) -> Unit,
    crossinline remove: (String) -> Unit,
    noinline onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showStringAddDialog by remember {
        mutableStateOf(false)
    }
    var showStringRemoveDialog by remember {
        mutableStateOf(false)
    }
    var removingItem by remember { mutableStateOf("") }
    var errorDialog by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = modifier
                .padding(all = 10.dp)
                .background(color = colorPalette().background1, shape = RoundedCornerShape(atelierShapes().card))
                .padding(vertical = 16.dp)
                .defaultMinSize(Dp.Unspecified, 250.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 24.dp),
            ) {
                BasicText(
                    text = title,
                    style = AtelierType.section.copy(color = colorPalette().text),
                    modifier = Modifier
                        //.padding(vertical = 8.dp, horizontal = 24.dp)
                )
                Image(
                    painter = painterResource(R.drawable.add),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(colorPalette().text),
                    modifier = Modifier
                        //.padding(vertical = 8.dp, horizontal = 24.dp)
                        .clickable { showStringAddDialog = true }
                )
//                DialogTextButton(
//                    text = addTitle,
//                    primary = true,
//                    onClick = {
//                        showStringAddDialog = true
//                    }
//                )
            }

            Spacer(modifier = Modifier.height(5.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                list.forEach { item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.folder),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(colorPalette().red),
                            modifier = Modifier
                                .size(24.dp)
                                //.padding(vertical = 8.dp, horizontal = 24.dp)
                        )
                        BasicText(
                            text = item,
                            style = AtelierType.cardTitle.copy(color = colorPalette().textSecondary),
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                //.padding(horizontal = 24.dp, vertical = 8.dp)
                        )
                        Image(
                            painter = painterResource(R.drawable.trash),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(colorPalette().red),
                            modifier = Modifier
                                .size(24.dp)
                                //.padding(vertical = 8.dp, horizontal = 24.dp)
                                .clickable {
                                    removingItem = item
                                    showStringRemoveDialog = true
                                }
                        )
//                        Icon(
//                            painter = painterResource(R.drawable.trash),
//                            contentDescription = null,
//                            tint = Color.Red,
//                            modifier = Modifier.clickable {
//                                removingItem = item
//                                showStringRemoveDialog = true
//                            }
//                        )
                    }
                }
            }

        }

    }

    if (showStringAddDialog) {
        InputTextDialog(
            onDismiss = { showStringAddDialog = false },
            placeholder = addPlaceholder,
            setValue = {
                if (it !in list) {
                    add(it)
                } else {
                    errorDialog = true
                }
            },
            title = addTitle,
            value = ""
        )
    }

    if (showStringRemoveDialog) {
        ConfirmationDialog(
            text = removeTitle,
            onDismiss = { showStringRemoveDialog = false },
            onConfirm = {
                remove(removingItem)
            }
        )
    }

    if (errorDialog) {
        DefaultDialog(
            onDismiss = {errorDialog = false},
            modifier = modifier
        ) {
            BasicText(
                text = conflictTitle,
                style = AtelierType.body.copy(color = colorPalette().text).center,
                modifier = Modifier
                    .padding(all = 16.dp)
            )

            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
            ) {

                DialogTextButton(
                    text = stringResource(R.string.confirm),
                    primary = true,
                    onClick = {
                        errorDialog = false
                    }
                )
            }
        }
    }

}


@Composable
fun NewVersionDialog (
    updatedProductName: String,
    updatedVersionName: String,
    updatedVersionCode: Int,
    onDismiss: () -> Unit,
    onClose: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    DefaultDialog(
        onDismiss = onClose,
        content = {
            BasicText(
                text = stringResource(R.string.update_available),
                style = AtelierType.section.copy(color = colorPalette().text),
            )
            Spacer(modifier = Modifier.height(10.dp))
            BasicText(
                text = String.format(stringResource(R.string.app_update_dialog_new),updatedVersionName),
                style = AtelierType.cardTitle.copy(color = colorPalette().text),
            )
            Spacer(modifier = Modifier.height(10.dp))
            BasicText(
                text = stringResource(R.string.actions_you_can_do),
                style = AtelierType.cardTitle.copy(color = colorPalette().textSecondary),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(bottom = 20.dp)
                    .fillMaxWidth()
            ) {
                BasicText(
                    text = stringResource(R.string.open_the_github_releases_web_page_and_download_latest_version),
                    style = AtelierType.label.copy(color = colorPalette().textSecondary),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(0.8f)
                )
                Image(
                    painter = painterResource(R.drawable.internet),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(colorPalette().shimmer),
                    modifier = Modifier
                        .size(30.dp)
                        .clickable {
                            onDismiss()
                            uriHandler.openUri("https://github.com/fast4x/RiPlay/releases/latest")
                        }
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(bottom = 20.dp)
                    .fillMaxWidth()
            ) {
                BasicText(
                    text = stringResource(R.string.download_latest_version_from_github_you_will_find_the_file_in_the_notification_area_and_you_can_install_by_clicking_on_it),
                    style = AtelierType.label.copy(color = colorPalette().textSecondary),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(0.8f)
                )
                Image(
                    painter = painterResource(R.drawable.downloaded),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(colorPalette().shimmer),
                    modifier = Modifier
                        .size(30.dp)
                        .clickable {
                            onDismiss()
                            uriHandler.openUri(getUpdateDownloadUrl(updatedVersionName))
                        }
                )
            }
//            Row(
//                horizontalArrangement = Arrangement.SpaceBetween,
//                verticalAlignment = Alignment.CenterVertically,
//                modifier = Modifier
//                    .padding(bottom = 20.dp)
//                    .fillMaxWidth()
//            ) {
//                BasicText(
//                    text = stringResource(R.string.f_droid_users_can_wait_for_the_update_info),
//                    style = AtelierType.label.copy(color = colorPalette().textSecondary),
//                    maxLines = 4,
//                    overflow = TextOverflow.Ellipsis,
//                    modifier = Modifier.fillMaxWidth()
//                )
//            }
        }

    )
}

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlurParamsDialog(
    onDismiss: () -> Unit,
    scaleValue: (Float) -> Unit,
    darkenFactorValue: (Float) -> Unit
) {
    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val defaultStrength = 25f
    val blurStrength = appearanceSettings.blurStrength
    val blurDarkenFactor = appearanceSettings.blurDarkenFactor

    val coroutineScope = rememberCoroutineScope()

    DefaultDialog(
        onDismiss = {
            scaleValue(blurStrength)
            darkenFactorValue(blurDarkenFactor)
            onDismiss()
        }
    ) {

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
        ) {
            IconButton(
                onClick = {
                    coroutineScope.launch {
                        val new = appearanceSettingsManager.activeSettings.value.copy(blurStrength = defaultStrength)
                        appearanceSettingsManager.updatePreset(new)
                    }
                },
                icon = R.drawable.droplet,
                color = colorPalette().favoritesIcon,
                modifier = Modifier
                    .size(24.dp)
            )

            SliderControl(
                state = blurStrength,
                onSlide = {
                    coroutineScope.launch {
                        val new = appearanceSettingsManager.activeSettings.value.copy(blurStrength = it)
                        appearanceSettingsManager.updatePreset(new)
                    }
                },
                onSlideComplete = {},
                toDisplay = { "%.0f".format(it) },
                range = 0f..100f,
                steps = 99
            )

            /*
            CustomSlider(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 5.dp),
                value = blurStrength,
                onValueChange = {
                    blurStrength = it
                },
                valueRange = 0f..50f,
                gap = 1,
                //showIndicator = true,
                thumb = { thumbValue ->
                    CustomSliderDefaults.Thumb(
                        thumbValue = "%.0f".format(blurStrength),
                        color = Color.Transparent,
                        size = 40.dp,
                        modifier = Modifier.background(
                            brush = Brush.linearGradient(listOf(colorPalette.background1, colorPalette.favoritesIcon)),
                            shape = CircleShape
                        )
                    )
                },
                track = { sliderPositions ->
                    Box(
                        modifier = Modifier
                            .track()
                            .border(
                                width = 1.dp,
                                color = Color.LightGray.copy(alpha = 0.4f),
                                shape = CircleShape
                            )
                            .background(Color.White)
                            .padding(1.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .progress(sliderPositions = sliderPositions)
                                .background(
                                    brush = Brush.linearGradient(
                                        listOf(
                                            colorPalette.favoritesIcon,
                                            Color.Red
                                        )
                                    )
                                )
                        )
                    }
                }
            )
            */
        }
    }
}
    @androidx.annotation.OptIn(UnstableApi::class)
    @Composable
    fun ThumbnailOffsetDialog(
        onDismiss: () -> Unit,
        spacingValue: (Float) -> Unit,
        spacingValueL: (Float) -> Unit,
        fadeValue: (Float) -> Unit,
        fadeValueEx: (Float) -> Unit,
        imageCoverSizeValue: (Float) -> Unit
    ) {
        val appearanceSettingsManager = LocalAppearanceSettingsManager.current
        val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value

        val defaultFade = 5f
        val defaultSpacing = 0f
        val defaultImageCoverSize = 50f
        val thumbnailSpacing = appearanceSettings.thumbnailSpacing
        val thumbnailSpacingL = appearanceSettings.thumbnailSpacingL
        val thumbnailFade = appearanceSettings.thumbnailFade
        val thumbnailFadeEx = appearanceSettings.thumbnailFadeEx
        val fadingedge = appearanceSettings.fadingedge
        val imageCoverSize = appearanceSettings.imageCoverSize
        val showCoverThumbnailAnimation = appearanceSettings.showCoverThumbnailAnimation
        val expandedplayer = appearanceSettings.expandedPlayer

        val coroutineScope = rememberCoroutineScope()
        DefaultDialog(
            onDismiss = {
                spacingValue(thumbnailSpacing)
                spacingValueL(thumbnailSpacingL)
                fadeValue(thumbnailFade)
                fadeValueEx(thumbnailFadeEx)
                imageCoverSizeValue(imageCoverSize)
                onDismiss()
            }
        ) {
            if (showCoverThumbnailAnimation) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                ) {
                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                val new =
                                    appearanceSettingsManager.activeSettings.value.copy(imageCoverSize = defaultImageCoverSize)
                                appearanceSettingsManager.updatePreset(new)
                            }
                        },
                        icon = R.drawable.music_album,
                        color = colorPalette().favoritesIcon,
                        modifier = Modifier
                            .size(24.dp)
                    )

                    SliderControl(
                        state = imageCoverSize,
                        onSlide = {
                            coroutineScope.launch {
                                val new = appearanceSettingsManager.activeSettings.value.copy(imageCoverSize = it)
                                appearanceSettingsManager.updatePreset(new)
                            }
                        },
                        onSlideComplete = {
                            imageCoverSizeValue(imageCoverSize)
                        },
                        toDisplay = { "%.0f".format(it) },
                        steps = 10,
                        range = 50f..100f
                    )
                }
            }

            if(fadingedge && !isLandscape) {
                if (expandedplayer) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                    ) {
                        IconButton(
                            onClick = {
                                coroutineScope.launch {
                                    val new = appearanceSettingsManager.activeSettings.value.copy(thumbnailFadeEx = defaultFade)
                                    appearanceSettingsManager.updatePreset(new)
                                }
                            },
                            icon = R.drawable.droplet,
                            color = colorPalette().favoritesIcon,
                            modifier = Modifier
                                .size(24.dp)
                        )

                        SliderControl(
                            state = thumbnailFadeEx,
                            onSlide = {
                                coroutineScope.launch {
                                    val new = appearanceSettingsManager.activeSettings.value.copy(thumbnailFadeEx = it)
                                    appearanceSettingsManager.updatePreset(new)
                                }
                            },
                            onSlideComplete = {},
                            toDisplay = { "%.0f".format(it) },
                            steps = 9,
                            range = 0f..10f
                        )

                        /*
                CustomSlider(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 5.dp),
                    value = thumbnailOffset,
                    onValueChange = {
                        thumbnailOffset = it
                    },
                    valueRange = 0f..50f,
                    gap = 1,
                    //showIndicator = true,
                    thumb = { thumbValue ->
                        CustomSliderDefaults.Thumb(
                            thumbValue = "%.0f".format(thumbnailOffset),
                            color = Color.Transparent,
                            size = 40.dp,
                            modifier = Modifier.background(
                                brush = Brush.linearGradient(
                                    listOf(
                                        colorPalette.background1,
                                        colorPalette.favoritesIcon
                                    )
                                ),
                                shape = CircleShape
                            )
                        )
                    },
                    track = { sliderPositions ->
                        Box(
                            modifier = Modifier
                                .track()
                                .border(
                                    width = 1.dp,
                                    color = Color.LightGray.copy(alpha = 0.4f),
                                    shape = CircleShape
                                )
                                .background(Color.White)
                                .padding(1.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Box(
                                modifier = Modifier
                                    .progress(sliderPositions = sliderPositions)
                                    .background(
                                        brush = Brush.linearGradient(
                                            listOf(
                                                colorPalette.favoritesIcon,
                                                Color.Red
                                            )
                                        )
                                    )
                            )
                        }
                    }
                )
                */
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                    ) {
                        IconButton(
                            onClick = {
                                coroutineScope.launch {
                                    val new = appearanceSettings.copy(thumbnailFade = defaultFade)
                                    appearanceSettingsManager.updatePreset(new)
                                }
                            },
                            icon = R.drawable.droplet,
                            color = colorPalette().favoritesIcon,
                            modifier = Modifier
                                .size(24.dp)
                        )

                        SliderControl(
                            state = thumbnailFade,
                            onSlide = {
                                coroutineScope.launch {
                                    val new = appearanceSettings.copy(thumbnailFade = it)
                                    appearanceSettingsManager.updatePreset(new)
                                }
                            },
                            onSlideComplete = {},
                            toDisplay = { "%.0f".format(it) },
                            steps = 9,
                            range = 0f..10f
                        )
                    }
                }
            }
            if (expandedplayer && !isLandscape) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                ) {
                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                val new = appearanceSettings.copy(thumbnailSpacing = defaultSpacing)
                                appearanceSettingsManager.updatePreset(new)
                            }
                        },
                        icon = R.drawable.burger,
                        color = colorPalette().favoritesIcon,
                        modifier = Modifier
                            .size(24.dp)
                    )

                    SliderControl(
                        state = thumbnailSpacing,
                        onSlide = {
                            coroutineScope.launch {
                                val new = appearanceSettings.copy(thumbnailSpacing = it)
                                appearanceSettingsManager.updatePreset(new)
                            }
                        },
                        onSlideComplete = {},
                        toDisplay = { "%.0f".format(it) },
                        range = -50f..50f
                    )

                    /*
                CustomSlider(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 5.dp),
                    value = thumbnailSpacing,
                    onValueChange = {
                        thumbnailSpacing = it
                    },
                    valueRange = -50f..50f,
                    gap = 1,
                    //showIndicator = true,
                    thumb = { thumbValue ->
                        CustomSliderDefaults.Thumb(
                            thumbValue = "%.0f".format(thumbnailSpacing),
                            color = Color.Transparent,
                            size = 40.dp,
                            modifier = Modifier.background(
                                brush = Brush.linearGradient(
                                    listOf(
                                        colorPalette.background1,
                                        colorPalette.favoritesIcon
                                    )
                                ),
                                shape = CircleShape
                            )
                        )
                    },
                    track = { sliderPositions ->
                        Box(
                            modifier = Modifier
                                .track()
                                .border(
                                    width = 1.dp,
                                    color = Color.LightGray.copy(alpha = 0.4f),
                                    shape = CircleShape
                                )
                                .background(Color.White)
                                .padding(1.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Box(
                                modifier = Modifier
                                    .progress(sliderPositions = sliderPositions)
                                    .background(
                                        brush = Brush.linearGradient(
                                            listOf(
                                                colorPalette.favoritesIcon,
                                                Color.Red
                                            )
                                        )
                                    )
                            )
                        }
                    }
                )
                 */
                }
            }
            if (isLandscape) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                ) {
                    IconButton(
                        onClick = {
                            coroutineScope.launch {
                                val new =
                                    appearanceSettings.copy(thumbnailSpacingL = defaultSpacing)
                                appearanceSettingsManager.updatePreset(new)
                            }
                        },
                        icon = R.drawable.burger,
                        color = colorPalette().favoritesIcon,
                        modifier = Modifier
                            .size(24.dp)
                            .rotate(90f)
                    )

                    SliderControl(
                        state = thumbnailSpacingL,
                        onSlide = {
                            coroutineScope.launch {
                                val new = appearanceSettings.copy(thumbnailSpacingL = it)
                                appearanceSettingsManager.updatePreset(new)
                            }
                        },
                        onSlideComplete = {},
                        toDisplay = { "%.0f".format(it) },
                        range = -50f..50f
                    )
                }
            }
        }
    }




@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun AppearancePresetDialog(
    onDismiss: () -> Unit,
    onClick0: () -> Unit,
    onClick1: () -> Unit,
    onClick2: () -> Unit,
    onClick3: () -> Unit,
    onClick4: () -> Unit,
    onClick5: () -> Unit
) {
    val images = listOf(
        R.drawable.theme_preview_aura,
        R.drawable.theme_preview_deck,
        R.drawable.theme_preview_zen,
        R.drawable.theme_preview_noir,
        R.drawable.theme_preview_prism,
        R.drawable.theme_preview_groove
    )
    val pagerStateAppearance = rememberPagerState(pageCount = { images.size })

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .background(color = colorPalette().background1)
        ){
            Box(
                modifier = Modifier
            ){
                HorizontalPager(
                    state = pagerStateAppearance,
                    pageSize = PageSize.Fill,
                    modifier = Modifier
                        .fillMaxSize()
                ) { index ->
                    Image(
                        painter = painterResource(images[index]),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        colorFilter = null,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .padding(bottom = 30.dp)
                        .padding(end = 15.dp)
                        .background(colorPalette().accent, CircleShape)
                        .align(Alignment.BottomEnd),
                ) {
                    IconButton(
                        icon = R.drawable.checkmark,
                        color = colorPalette().background0,
                        indication = ripple(false),
                        onClick = if (pagerStateAppearance.settledPage == 0) onClick0
                        else if (pagerStateAppearance.settledPage == 1) onClick1
                        else if (pagerStateAppearance.settledPage == 2) onClick2
                        else if (pagerStateAppearance.settledPage == 3) onClick3
                        else if (pagerStateAppearance.settledPage == 4) onClick4
                        else onClick5,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(30.dp)
                    )
                }
                Row(
                    Modifier
                        .height(20.dp)
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter),
                    horizontalArrangement = Arrangement.Center
                ) {
                    repeat(images.size) { iteration ->
                        val lineWeight = animateFloatAsState(
                            targetValue = if (pagerStateAppearance.currentPage == iteration) {1.5f} else {
                                if (iteration < pagerStateAppearance.currentPage) {0.5f} else {1f}
                            }, label = "weight", animationSpec = tween(300, easing = EaseInOut)
                        )
                        val color = if (pagerStateAppearance.currentPage == iteration) Color.White else Color.White.copy(alpha = 0.5f)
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
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun LyricsSizeDialog(
    onDismiss: () -> Unit,
    sizeValue: (Float) -> Unit,
    sizeValueL: (Float) -> Unit,
) {
    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    var lyricsSize = appearanceSettings.lyricsSize
    var lyricsSizeL = appearanceSettings.lyricsSizeL
    DefaultDialog(
        onDismiss = {
            sizeValue(lyricsSize)
            sizeValueL(lyricsSizeL)
            onDismiss()
        }
    ) {

        if (!isLandscape) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                IconButton(
                    onClick = {
                        lyricsSize = 20f
                    },
                    icon = R.drawable.text,
                    color = colorPalette().favoritesIcon,
                    modifier = Modifier
                        .size(24.dp)
                )

                SliderControl(
                    state = lyricsSize,
                    onSlide = { lyricsSize = it },
                    onSlideComplete = {},
                    toDisplay = { "%.0f".format(it) },
                    steps = 82,
                    range = 18f..100f
                )
            }
        }
        if (isLandscape) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                IconButton(
                    onClick = {
                        lyricsSizeL = 20f
                    },
                    icon = R.drawable.text,
                    color = colorPalette().favoritesIcon,
                    modifier = Modifier
                        .size(24.dp)
                )

                SliderControl(
                    state = lyricsSizeL,
                    onSlide = { lyricsSizeL = it },
                    onSlideComplete = {},
                    toDisplay = { "%.0f".format(it) },
                    range = 18f..100f
                )
            }
        }
    }
}

@Composable
fun InProgressDialog(
    total : Int,
    done : Int,
    text : String,
    onDismiss: (() -> Unit)? = null,
) {
    DefaultDialog(
        onDismiss = {if (onDismiss != null) {onDismiss()}},
        modifier = Modifier
            .fillMaxWidth(if (isLandscape) 0.3f else 0.8f)
    ) {
        BasicText(
            text = text,
            style = TextStyle(
                textAlign = TextAlign.Center,
                fontSize = AtelierType.section.fontSize,
                fontWeight = AtelierType.section.fontWeight,
                fontFamily = AtelierType.section.fontFamily,
                color = colorPalette().text
            ),
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier
            .height(10.dp)
        )
        BasicText(
            text = "$done / $total",
            style = TextStyle(
                textAlign = TextAlign.Center,
                fontStyle = AtelierType.cardTitle.copy(color = colorPalette().text).fontStyle,
                color = colorPalette().text
            ),
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@ExperimentalSerializationApi
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun SongMatchingDialog(
    songToRematch: Song,
    playlistId: Long,
    position: Int,
    playlist: Playlist?,
    onDismiss: (() -> Unit)
) {
    Dialog(
        onDismissRequest = { onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth(if (isLandscape) 0.5f else 0.9f)
                .fillMaxHeight(if (isLandscape) 0.9f else 0.7f)
                .background(color = colorPalette().background1, shape = RoundedCornerShape(atelierShapes().card))
        ) {
            fun filteredText(text: String): String {
                val filteredText = text
                    .lowercase()
                    .replace("(", " ")
                    .replace(")", " ")
                    .replace("-", " ")
                    .replace("lyrics", "")
                    .replace("vevo", "")
                    .replace(" hd", "")
                    .replace("official video", "")
                    .filter { it.isLetterOrDigit() || it.isWhitespace() || it == '\'' || it == ',' }
                    .replace(Regex("\\s+"), " ")
                return filteredText
            }

            var songsList by remember { mutableStateOf<List<Environment.SongItem?>>(emptyList()) }
            var searchText by remember { mutableStateOf(filteredText("${cleanPrefix(songToRematch.title)} ${songToRematch.artistsText}")) }
            var startSearch by remember { mutableStateOf(false) }
            val songThumbnailSizeDp = Dimensions.thumbnails.song
            val songThumbnailSizePx = songThumbnailSizeDp.px

            LaunchedEffect(Unit, startSearch) {
                withContext(Dispatchers.IO) {
                    val searchQuery = Environment.searchPage(
                        body = SearchBody(
                            query = searchText,
                            params = Environment.SearchFilter.Song.value
                        ),
                        fromMusicShelfRendererContent = Environment.SongItem.Companion::fromMusicShelfRenderer
                    )

                    songsList = searchQuery?.getOrNull()?.items ?: emptyList()
                    startSearch = false
                }
            }

            SongItem(
                song = songToRematch,
                thumbnailSizeDp = songThumbnailSizeDp,
                thumbnailSizePx = songThumbnailSizePx,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextField(
                    value = searchText,
                    onValueChange = { it ->
                        searchText = it
                    },
                    singleLine = true,
                    colors = TextFieldDefaults.textFieldColors(
                        textColor = colorPalette().text,
                        unfocusedIndicatorColor = colorPalette().text
                    ),
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .weight(1f)
                )
                IconButton(
                    icon = R.drawable.search,
                    color = Color.Black,
                    onClick = {
                        startSearch = true
                    },
                    modifier = Modifier
                        .background(shape = RoundedCornerShape(4.dp), color = Color.White)
                        .padding(all = 4.dp)
                        .size(24.dp)
                        .align(Alignment.CenterVertically)
                        .weight(0.1f)
                )
            }

            if (songsList.isNotEmpty()) {
                LazyColumn {
                    itemsIndexed(songsList) { _, song ->
                        val artistsNames = song?.authors?.filter { it.endpoint != null }?.map { it.name }
                        val artistsIds = song?.authors?.filter { it.endpoint != null }?.map { it.endpoint?.browseId }
                        val artistNameString = song?.asMediaItem?.mediaMetadata?.artist?.toString() ?: ""
                        if (song != null) {
                            Row(
                                horizontalArrangement = Arrangement.Start,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SongItem(
                                    song = song,
                                    thumbnailSizePx = songThumbnailSizePx,
                                    thumbnailSizeDp = songThumbnailSizeDp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp)
                                        .clickable(onClick = {
                                            Database.asyncTransaction {
                                                val context = appContext().applicationContext
                                                var errorMessageResId: Int? = null

                                                try {
                                                    // 1. Rimozione del vecchio collegamento.
                                                    //    Nel match "singolo" (playlistId = -1) le mappe
                                                    //    vengono spostate al punto 3, dopo l'inserimento
                                                    //    del nuovo brano: qui non c'e' nulla da staccare.
                                                    if (playlistId == -1L) {
                                                        // nessuna playlist nel contesto
                                                    } else if (isYtSyncEnabled() && playlist?.isYoutubePlaylist == true && playlist.isEditable) {
                                                        // Chiamata di rete YT, protetta: un errore non deve
                                                        // interrompere il rematch locale
                                                        try {
                                                            if (removeYTSongFromPlaylist(
                                                                    songToRematch.id,
                                                                    playlist.browseId ?: "",
                                                                    playlistId
                                                                )
                                                            )
                                                                deleteSongFromPlaylist(
                                                                    songToRematch.id,
                                                                    playlistId
                                                                )
                                                        } catch (e: Exception) {
                                                            Timber.w(e, "SongMatchingDialog: YT song removal failed")
                                                        }
                                                    } else {
                                                        deleteSongFromPlaylist(
                                                            songToRematch.id,
                                                            playlistId
                                                        )
                                                    }

                                                    // 2. Inserimento della song solo se assente
                                                    if (songExist(song.asSong.id) == 0) {
                                                        Database.insertMediaItem(song.asMediaItem)
                                                    }

                                                    // 3. Nuova associazione song-playlist.
                                                    //    Con una playlist nel contesto si crea la mappa;
                                                    //    nel match "singolo" si spostano sul nuovo brano tutte
                                                    //    le mappe esistenti (posizione e data di aggiunta comprese)
                                                    //    e si elimina il segnaposto ormai inutilizzabile.
                                                    if (playlistId != -1L) {
                                                        insert(
                                                            SongPlaylistMap(
                                                                songId = song.asMediaItem.mediaId,
                                                                playlistId = playlistId,
                                                                position = position
                                                            ).default()
                                                        )
                                                    } else {
                                                        Database.songPlaylistMaps(songToRematch.id).forEach { map ->
                                                            deleteSongFromPlaylist(songToRematch.id, map.playlistId)
                                                            insert(map.copy(songId = song.asMediaItem.mediaId))
                                                        }

                                                        if (songToRematch.id != song.asMediaItem.mediaId) {
                                                            delete(songToRematch)
                                                        }
                                                    }

                                                    // 4. Album + associazione song-album SOLO se il browseId è valido:
                                                    //    con id vuoto si aveva un insert di Album con id "" che alla
                                                    //    seconda occorrenza violava il constraint UNIQUE/FK -> crash
                                                    val albumBrowseId = song.album?.endpoint?.browseId
                                                    if (!albumBrowseId.isNullOrBlank()) {
                                                        insert(
                                                            Album(
                                                                id = albumBrowseId,
                                                                title = song.asMediaItem.mediaMetadata.albumTitle?.toString()
                                                            ),
                                                            SongAlbumMap(
                                                                songId = song.asMediaItem.mediaId,
                                                                albumId = albumBrowseId,
                                                                position = null
                                                            )
                                                        )
                                                    }

                                                    // 5. Aggiornamento copertina album (prima girava sul main thread)
                                                    runCatching {
                                                        if (!albumBrowseId.isNullOrBlank()) {
                                                            Database.album(albumBrowseId).firstOrNull()?.let { album ->
                                                                update(album.copy(thumbnailUrl = song.thumbnail?.url))
                                                            }
                                                        }
                                                    }.onFailure { e ->
                                                        Timber.w(e, "SongMatchingDialog: album cover update failed")
                                                    }

                                                    // 6. Aggiunta alla playlist YT (chiamata di rete, protetta)
                                                    if (isYtSyncEnabled() && playlist?.isYoutubePlaylist == true && playlist.isEditable) {
                                                        runCatching {
                                                            EnvironmentExt.addToPlaylist(
                                                                playlist.browseId ?: "",
                                                                song.asMediaItem.mediaId
                                                            )
                                                        }.onFailure { e ->
                                                            Timber.w(e, "SongMatchingDialog: YT addToPlaylist failed")
                                                        }
                                                    }

                                                    // 7. Artisti: solo coppie nome/id valide e coerenti
                                                    if (artistsNames != null && artistsIds != null && artistsNames.size == artistsIds.size) {
                                                        val artistsToInsert = artistsNames
                                                            .mapIndexed { index, artistName ->
                                                                artistName to (artistsIds.getOrNull(index) ?: "")
                                                            }
                                                            .filter { (_, artistId) -> artistId.isNotBlank() }
                                                        if (artistsToInsert.isNotEmpty()) {
                                                            insert(
                                                                artistsToInsert.map { (artistName, artistId) ->
                                                                    Artist(
                                                                        id = artistId,
                                                                        name = artistName
                                                                    )
                                                                },
                                                                artistsToInsert.map { (_, artistId) ->
                                                                    SongArtistMap(
                                                                        songId = song.asMediaItem.mediaId,
                                                                        artistId = artistId
                                                                    )
                                                                }
                                                            )
                                                        }
                                                    }

                                                    // 8. Testo artista
                                                    runCatching {
                                                        Database.updateSongArtist(
                                                            song.asMediaItem.mediaId,
                                                            artistNameString
                                                        )
                                                    }.onFailure { e ->
                                                        Timber.w(e, "SongMatchingDialog: updateSongArtist failed")
                                                    }
                                                } catch (e: CancellationException) {
                                                    throw e
                                                } catch (e: Throwable) {
                                                    Timber.e(e, "SongMatchingDialog: rematch failed for ${songToRematch.title}")
                                                    errorMessageResId = R.string.error_song_rematch_failed
                                                }

                                                // Feedback all'utente, sempre sul main thread
                                                withContext(Dispatchers.Main) {
                                                    val failureResId = errorMessageResId
                                                    SmartMessage(
                                                        context.getString(failureResId ?: R.string.info_song_rematch_completed),
                                                        type = if (failureResId != null) PopupType.Warning else PopupType.Success,
                                                        context = context
                                                    )
                                                }
                                            }

                                            onDismiss()
                                        })
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlaybackParamsDialog(
    onDismiss: () -> Unit,
) {
    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val binder = LocalPlayerServiceBinder.current
    val defaultSpeed = remember { 1f }
    val defaultPitch = remember { 1f }
    val defaultDuration = remember { 0f }
    val defaultStrength = remember { 25f }
    val defaultBassboost = remember { 0.5f }
    val playbackSpeed = appSettings.playbackSpeed
    val playbackPitch = appSettings.playbackPitch
    val playbackDuration = appSettings.playbackDuration
    val blurStrength = appearanceSettings.blurStrength
    val bassBoost = appSettings.bassBoostLevel

    val coroutineScope = rememberCoroutineScope()

    DefaultDialog(
        onDismiss = onDismiss
    ) {
        TitleSection(stringResource(R.string.controls_header_customize))

        Row(
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
        ) {
            TitleMiniSection(stringResource(R.string.controls_title_blur_effect))
        }
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
        ) {
            IconButton(
                onClick = {
                    coroutineScope.launch {
                        val new = appearanceSettings.copy(blurStrength = defaultStrength)
                        appearanceSettingsManager.updatePreset(new)
                    }
                },
                icon = R.drawable.droplet,
                color = colorPalette().favoritesIcon,
                modifier = Modifier
                    .size(20.dp)
            )
            SliderControl(
                state = blurStrength,
                onSlide = {
                    coroutineScope.launch {
                        val new = appearanceSettings.copy(blurStrength = it)
                        appearanceSettingsManager.updatePreset(new)
                    }
                },
                onSlideComplete = {},
                toDisplay = { "%.0f".format(it) },
                range = 0f..50f
            )

        }

        Row(
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
        ) {
            TitleMiniSection(stringResource(R.string.controls_title_medley_duration))
        }
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
        ) {
            IconButton(
                onClick = {
                    coroutineScope.launch {
                        val new = appSettings.copy(playbackDuration = defaultDuration)
                        appSettingsManager.updateSettings(new)
                    }
                },
                icon = R.drawable.playbackduration,
                color = colorPalette().favoritesIcon,
                modifier = Modifier
                    .size(20.dp)
            )

            SliderControl(
                state = playbackDuration,
                onSlide = {
                    coroutineScope.launch {
                        val new = appSettings.copy(playbackDuration = it)
                        appSettingsManager.updateSettings(new)
                    }
                },
                onSlideComplete = {},
                // Mostra il valore corrente dello slider (prima veniva formattata la
                // variabile letta alla composizione, quindi il numero restava fermo
                // durante il trascinamento e non rifletteva il limite impostato).
                toDisplay = { "%.0f".format(it) },
                range = 0f..60f,
                steps = 59
            )

        }

        Row(
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
        ) {
            TitleMiniSection(stringResource(R.string.controls_title_playback_speed))
        }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                IconButton(
                    onClick = {
                        coroutineScope.launch {
                            val new = appSettings.copy(playbackSpeed = defaultSpeed)
                            appSettingsManager.updateSettings(new)
                        }

                        binder?.hybridPlayer?.playbackParameters =
                            PlaybackParameters(defaultSpeed, playbackPitch)

                    },
                    icon = R.drawable.slow_motion,
                    color = colorPalette().favoritesIcon,
                    modifier = Modifier
                        .size(20.dp)
                )

                SliderControl(
                    state = playbackSpeed,
                    onSlide = {
                        binder?.hybridPlayer?.playbackParameters =
                            PlaybackParameters(it, playbackPitch)

                        coroutineScope.launch {
                            val new = appSettings.copy(playbackSpeed = it)
                            appSettingsManager.updateSettings(new)
                        }
                    },
                    onSlideComplete = {},
                    toDisplay = { "%.1fx".format(playbackSpeed) },
                    range = 0.1f..5f
                )

            }

        Row(
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
        ) {
            TitleMiniSection(stringResource(R.string.controls_title_playback_pitch))
        }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                IconButton(
                    onClick = {
                        binder?.hybridPlayer?.playbackParameters =
                            PlaybackParameters(playbackSpeed, defaultPitch)

                        coroutineScope.launch {
                            val new = appSettings.copy(playbackPitch = defaultPitch)
                            appSettingsManager.updateSettings(new)
                        }
                    },
                    icon = R.drawable.equalizer,
                    color = colorPalette().favoritesIcon,
                    modifier = Modifier
                        .size(20.dp)
                )

                SliderControl(
                    state = playbackPitch,
                    onSlide = {
                        binder?.hybridPlayer?.playbackParameters =
                            PlaybackParameters(playbackSpeed, it)

                        coroutineScope.launch {
                            val new = appSettings.copy(playbackPitch = it)
                            appSettingsManager.updateSettings(new)
                        }
                    },
                    onSlideComplete = {},
                    toDisplay = { "%.1fx".format(playbackPitch) },
                    range = 0.1f..5f,
                    isEnabled = binder?.currentMediaItemAsSong?.isLocal == true
                )

            }

        Row(
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
        ) {
            TitleMiniSection(stringResource(R.string.settings_bass_boost_level))
        }
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
        ) {
            IconButton(
                onClick = {
                    coroutineScope.launch {
                        val new = appSettings.copy(bassBoostLevel = defaultBassboost)
                        appSettingsManager.updateSettings(new)
                    }
                },
                icon = R.drawable.musical_notes,
                color = colorPalette().favoritesIcon,
                modifier = Modifier
                    .size(20.dp)
            )

            SliderControl(
                isEnabled = appSettings.bassBoostEnabled,
                state = bassBoost,
                onSlide = {
                    coroutineScope.launch {
                        val new = appSettings.copy(bassBoostLevel = it)
                        appSettingsManager.updateSettings(new)
                    }
                },
                onSlideComplete = {},
                toDisplay = { "%.1f".format(bassBoost) },
                range = 0.0f..1.0f
            )

        }

    }
}

@Composable
fun <T> ValueSelectorDialogBody(
    onDismiss: () -> Unit,
    title: String,
    selectedValue: T?,
    values: List<T>,
    onValueSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    valueText: @Composable (T) -> String = { it.toString() }
) = Column(modifier = modifier) {
    val colorPalette = colorPalette()

    BasicText(
        text = title,
        style = AtelierType.cardTitle.copy(color = colorPalette().text),
        modifier = Modifier.padding(vertical = 8.dp, horizontal = 24.dp)
    )

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        values.forEach { value ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .clickable(
                        onClick = {
                            onDismiss()
                            onValueSelected(value)
                        }
                    )
                    .padding(vertical = 12.dp, horizontal = 24.dp)
                    .fillMaxWidth()
            ) {
                if (selectedValue == value) Canvas(
                    modifier = Modifier
                        .size(18.dp)
                        .background(
                            color = colorPalette.accent,
                            shape = CircleShape
                        )
                ) {
                    drawCircle(
                        color = colorPalette.onAccent,
                        radius = 4.dp.toPx(),
                        center = size.center,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.4f),
                            blurRadius = 4.dp.toPx(),
                            offset = Offset(x = 0f, y = 1.dp.toPx())
                        )
                    )
                } else Spacer(
                    modifier = Modifier
                        .size(18.dp)
                        .border(
                            width = 1.dp,
                            color = colorPalette.textDisabled,
                            shape = CircleShape
                        )
                )

                BasicText(
                    text = valueText(value),
                    style = AtelierType.body.copy(color = colorPalette().text)
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .align(Alignment.End)
            .padding(end = 24.dp)
    ) {
        DialogTextButton(
            text = stringResource(R.string.cancel),
            onClick = onDismiss
        )
    }
}

@Composable
inline fun EditQueueDialog(
    modifier: Modifier = Modifier,
    noinline onDismiss: () -> Unit,
    queue: Queues?,
    setValueRequireNotNull: Boolean = true,
    crossinline setValue: (Queues) -> Unit,
) {
    val inError = remember { mutableStateOf(false) }
    val txtFieldError = remember { mutableStateOf("") }
    val txtField = remember { mutableStateOf(cleanPrefix(queue?.title ?: "")) }
    val value_cannot_empty = stringResource(R.string.value_cannot_be_empty)
    val checkedStateAcceptSong = remember{
        mutableStateOf(queue?.acceptSong ?: true)
    }
    val checkedStateAcceptVideo = remember{
        mutableStateOf(queue?.acceptVideo ?: true)
    }
    val checkedStateAcceptPodcast = remember{
        mutableStateOf(queue?.acceptPodcast ?: true)
    }

    inError.value = txtField.value.isEmpty()



    Dialog(onDismissRequest = {
        if (!inError.value) onDismiss()
    }) {
        Column(
            modifier = modifier
                .padding(all = 10.dp)
                .background(color = colorPalette().background1, shape = RoundedCornerShape(atelierShapes().card))
                .padding(vertical = 16.dp)
                .defaultMinSize(Dp.Unspecified, 190.dp)
        ) {
            BasicText(
                text = if (queue == null) stringResource(R.string.queue_create_new_queue) else queue.title.toString(),
                style = AtelierType.cardTitle.copy(color = colorPalette().text),
                modifier = Modifier
                    .padding(vertical = 8.dp, horizontal = 24.dp)
            )

            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
            ) {

                TextField(
                    modifier = Modifier
                        .fillMaxWidth(0.9f),
                    maxLines = 20,
                    colors = TextFieldDefaults.textFieldColors(
                        placeholderColor = colorPalette().textDisabled,
                        cursorColor = colorPalette().text,
                        textColor = colorPalette().text,
                        backgroundColor = if (txtFieldError.value.isEmpty()) colorPalette().background1 else colorPalette().red,
                        focusedIndicatorColor = colorPalette().accent,
                        unfocusedIndicatorColor = colorPalette().textDisabled
                    ),
                    leadingIcon = {
                        /*
                        Image(
                            painter = painterResource(R.drawable.app_icon),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(colorPalette.background0),
                            modifier = Modifier
                                .width(30.dp)
                                .height(30.dp)
                                .clickable(
                                    enabled = true,
                                    onClick = { onDismiss() }
                                )
                        )
                         */

                    },
                    placeholder = { Text(text = if (queue == null) stringResource(R.string.queue_name_of_the_queue) else "") },
                    value = txtField.value,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    onValueChange = {
                        txtField.value = it
                    })
            }

            Spacer(modifier = Modifier.height(10.dp))


            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                Checkbox(
                    checked = checkedStateAcceptSong.value == true,
                    onCheckedChange = {
                        checkedStateAcceptSong.value = it
                    },
                    colors = CheckboxDefaults.colors(
                        checkedColor = colorPalette().accent,
                        uncheckedColor = colorPalette().text
                    ),
                    modifier = Modifier
                        .scale(0.7f)
                )
                BasicText(
                    text = stringResource(R.string.queue_accept_song),
                    style = AtelierType.body.copy(color = colorPalette().text),
                    maxLines = 2,
                    modifier = Modifier
                )

            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                Checkbox(
                    checked = checkedStateAcceptVideo.value == true,
                    onCheckedChange = {
                        checkedStateAcceptVideo.value = it
                    },
                    colors = CheckboxDefaults.colors(
                        checkedColor = colorPalette().accent,
                        uncheckedColor = colorPalette().text
                    ),
                    modifier = Modifier
                        .scale(0.7f)
                )
                BasicText(
                    text = stringResource(R.string.queue_accept_video),
                    style = AtelierType.body.copy(color = colorPalette().text),
                    maxLines = 2,
                    modifier = Modifier
                )

            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                Checkbox(
                    checked = checkedStateAcceptPodcast.value == true,
                    onCheckedChange = {
                        checkedStateAcceptPodcast.value = it
                    },
                    colors = CheckboxDefaults.colors(
                        checkedColor = colorPalette().accent,
                        uncheckedColor = colorPalette().text
                    ),
                    modifier = Modifier
                        .scale(0.7f)
                )
                BasicText(
                    text = stringResource(R.string.queue_accept_podcast),
                    style = AtelierType.body.copy(color = colorPalette().text),
                    maxLines = 2,
                    modifier = Modifier
                )

            }

            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                DialogTextButton(
                    text = stringResource(R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier
                )

                DialogTextButton(
                    text = stringResource(R.string.confirm),
                    onClick = {
                        if (txtField.value.isEmpty() && setValueRequireNotNull) {
                            txtFieldError.value = value_cannot_empty
                            inError.value = true
                            return@DialogTextButton
                        }

                        inError.value = false

                        var newQueue = Queues(
                            title = cleanPrefix(txtField.value),
                            acceptSong = checkedStateAcceptSong.value == true,
                            acceptVideo = checkedStateAcceptVideo.value == true,
                            acceptPodcast = checkedStateAcceptPodcast.value == true,
                            position = null,
                            isSelected = false
                        )
                        if (queue != null) {
                            newQueue = newQueue.copy(
                                id = queue.id,
                                position = queue.position,
                                isSelected = queue.isSelected
                            )
                        }

                        setValue (newQueue)

                        onDismiss()

                    },
                    primary = true
                )
            }

        }
    }

}

@Composable
fun QueuesDialog(
    onSelect: (Queues) -> Unit,
    onDismiss: () -> Unit
) {
    DefaultDialog(
        onDismiss = onDismiss
    ) {
        BasicText(
            text = stringResource(R.string.queue_select_queue),
            style = AtelierType.cardTitle.copy(color = colorPalette().text),
            modifier = Modifier
                .padding(vertical = 8.dp, horizontal = 24.dp)
        )
        val queueslist by Database.queues().collectAsState( emptyList())

        MenuEntry(
            icon = R.drawable.enqueue,
            text = defaultQueue().title.toString(),
            secondaryText = "1 " + stringResource(R.string.songs),
            onClick = {
                onDismiss()
                onSelect(defaultQueue())
            }
        )

        queueslist.forEach { queue ->
            MenuEntry(
                icon = R.drawable.enqueue,
                text = queue.title.toString(),
                secondaryText = "1 " + stringResource(R.string.songs),
                onClick = {
                    onDismiss()
                    onSelect(queue)
                }
            )
        }
    }
}

@Composable
fun AccountInfoDialog(
    accountName: String,
    accountEmail: String? = null,
    accountChannelHandle: String? = null,
    onDismiss: () -> Unit
) {
    DefaultDialog(
        onDismiss = onDismiss,
        modifier = Modifier
            .padding(all = 16.dp)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        BasicText(
            text = stringResource(R.string.information),
            style = AtelierType.section.copy(color = colorPalette().text),
        )
        Spacer(modifier = Modifier.height(10.dp))
        BasicText(
            text = "User: $accountName",
            style = AtelierType.cardTitle.copy(color = colorPalette().textSecondary),
        )
        Spacer(modifier = Modifier.height(10.dp))
        accountEmail?.let {
            BasicText(
                text = "Email: $it",
                style = AtelierType.cardTitle.copy(color = colorPalette().textSecondary),
            )
            Spacer(modifier = Modifier.height(10.dp))
        }
        accountChannelHandle?.let {
            BasicText(
                text = "Channel: $it",
                style = AtelierType.cardTitle.copy(color = colorPalette().textSecondary),
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

    }
}

@Composable
fun CachedAccountsSelectorDialog(
    cachedAccounts: List<CachedAccountProfile>,
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
    title: String,
    titleSecondary: String? = null,
    onValueSelected: (CachedAccountProfile) -> Unit,
    valueText: @Composable (CachedAccountProfile) -> String = { it.toString() }
){
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = modifier,
            shape = getRoundnessShape(),
            tonalElevation = 6.dp,
            color = colorPalette().background1
        ) {
            Column(
                modifier = Modifier
                    .padding(vertical = 24.dp)
            ) {
                // Header
                Text(
                    text = title,
                    style = AtelierType.cardTitle.copy(color = colorPalette().text),
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                if (titleSecondary != null) {
                    Text(
                        text = titleSecondary,
                        style = AtelierType.label.copy(color = colorPalette().text),
                        color = colorPalette().background1,
                        modifier = Modifier
                            .padding(horizontal = 24.dp)
                            .padding(top = 8.dp)
                    )
                }

                // Divider
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = colorPalette().accent
                )

                // List
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                ) {
                    cachedAccounts.forEach { account ->
                        val isSelected = account.name == appSettings.ytAccountName //account.isSelected

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = isSelected,
                                    onClick = {
                                        onValueSelected(account)
                                        onDismiss()
                                    },
                                    role = androidx.compose.ui.semantics.Role.RadioButton
                                )
                                .padding(horizontal = 24.dp, vertical = 8.dp)
                        ) {

                            RadioButton(
                                selected = isSelected,
                                onClick = null,
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = colorPalette().accent,
                                    unselectedColor = colorPalette().text
                                )
                            )

                            Spacer(Modifier.width(12.dp))
                            AsyncImage(
                                model = account.thumbnailUrl,
                                contentDescription = null,
                                modifier = Modifier
                                    .height(45.dp)
                                    .clip(thumbnailShape())
                            )

                            Spacer(Modifier.width(12.dp))

                            Text(
                                text = account.name.toString(),
                                style = AtelierType.body.copy(color = colorPalette().text).merge(
                                    TextStyle(color = if (isSelected) colorPalette().accent else colorPalette().text)
                                )
                            )
                        }
                    }
                }

                // Footer
                Box(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(end = 24.dp, top = 12.dp)
                ) {
                    TextButton (onClick = onDismiss) {
                        Text(stringResource(R.string.cancel), color = colorPalette().text)
                    }
                }
            }
        }
    }
}