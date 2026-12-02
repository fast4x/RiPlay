package it.fast4x.riplay.ui.screens.player.common

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.TextField
import androidx.compose.material.TextFieldDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import it.fast4x.environment.Environment
import it.fast4x.environment.models.bodies.NextBody
import it.fast4x.environment.requests.lyrics
import it.fast4x.kugou.KuGou
import it.fast4x.lrclib.LrcLib
import it.fast4x.lrclib.models.Track
import it.fast4x.riplay.Dependencies
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.enums.ColorPaletteMode
import it.fast4x.riplay.enums.Languages
import it.fast4x.riplay.enums.LyricsAlignment
import it.fast4x.riplay.enums.LyricsBackground
import it.fast4x.riplay.enums.LyricsColor
import it.fast4x.riplay.enums.LyricsFontSize
import it.fast4x.riplay.enums.LyricsHighlight
import it.fast4x.riplay.enums.LyricsOutline
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.enums.Romanization
import it.fast4x.riplay.data.models.Lyrics
import it.fast4x.riplay.ui.components.LocalGlobalSheetState
import it.fast4x.riplay.ui.components.themed.DefaultDialog
import it.fast4x.riplay.ui.components.themed.IconButton
import it.fast4x.riplay.ui.components.themed.InputTextDialog
import it.fast4x.riplay.ui.components.themed.Menu
import it.fast4x.riplay.ui.components.themed.MenuEntry
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.components.themed.TitleSection
import it.fast4x.riplay.ui.styling.DefaultDarkColorPalette
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.PureBlackColorPalette
import it.fast4x.riplay.ui.styling.center
import it.fast4x.riplay.ui.styling.color
import it.fast4x.riplay.utils.languageDestination
import it.fast4x.riplay.utils.needsSpaceBetweenWords
import it.fast4x.riplay.utils.languageToName
import it.fast4x.riplay.ui.styling.medium
import it.fast4x.riplay.utils.copyTextToClipboard
import it.fast4x.riplay.utils.verticalFadingEdge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import dev.rebelonion.translator.Language
import dev.rebelonion.translator.Translator
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.extensions.lyricshelper.models.LRCLyricLine
import it.fast4x.riplay.extensions.lyricshelper.parsers.LRCLyricsKaraokeParser
import it.fast4x.riplay.utils.isLocal
import it.fast4x.riplay.utils.thumbnailShape
import it.fast4x.riplay.utils.typography
import it.fast4x.riplay.ui.components.themed.LyricsSizeDialog
import it.fast4x.riplay.utils.applyIf
import it.fast4x.riplay.ui.styling.ColorPalette
import it.fast4x.riplay.utils.LatestValueProvider
import it.fast4x.riplay.utils.SynchronizedLyricsLines
import it.fast4x.riplay.utils.toLyricLine
import kotlinx.coroutines.CoroutineScope
import kotlinx.serialization.ExperimentalSerializationApi
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import java.util.concurrent.ConcurrentHashMap
import androidx.compose.ui.unit.TextUnit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.services.playback.PlayerService
import it.fast4x.riplay.extensions.smoothloader.Loader
import it.fast4x.riplay.utils.CustomHttpClient
import it.fast4x.riplay.utils.appContext
import it.fast4x.riplay.utils.getRoundnessShape
import it.fast4x.riplay.utils.rememberPrecisePositionAndDurationState
import it.fast4x.simpmusiclyrics.SimpMusicClient
import it.fast4x.simpmusiclyrics.SimpMusicThrottledException
import it.fast4x.riplay.commonutils.LOCAL_KEY_PREFIX
import it.fast4x.amlldb.AmllTtmlDb


val RainbowColors = listOf(Color.Red, Color.Magenta, Color.Blue, Color.Cyan, Color.Green, Color.Yellow, Color.Red)
val RainbowColorsdark = listOf(Color.Black.copy(0.35f).compositeOver(Color.Red), Color.Black.copy(0.35f).compositeOver(Color.Magenta), Color.Black.copy(0.35f).compositeOver(Color.Blue), Color.Black.copy(0.35f).compositeOver(Color.Cyan), Color.Black.copy(0.35f).compositeOver(Color.Green), Color.Black.copy(0.35f).compositeOver(Color.Yellow), Color.Black.copy(0.35f).compositeOver(Color.Red))
val RainbowColors2 = listOf(Color.Red.copy(0.3f), Color.Magenta.copy(0.3f), Color.Blue.copy(0.3f), Color.Cyan.copy(0.3f), Color.Green.copy(0.3f), Color.Yellow.copy(0.3f), Color.Red.copy(0.3f))


@OptIn(ExperimentalSerializationApi::class)
@UnstableApi
@Composable
fun Lyrics(
    mediaId: String,
    isDisplayed: Boolean,
    onDismiss: () -> Unit,
    size: Dp,
    mediaMetadataProvider: () -> MediaMetadata,
    durationProvider: () -> Long,
    //positionProvider: () -> Long = { 0L },
    ensureSongInserted: () -> Unit,
    modifier: Modifier = Modifier,
    clickLyricsText: Boolean,
    trailingContent: (@Composable () -> Unit)? = null,
    isLandscape: Boolean,
) {
    if (!isDisplayed) return

    val context = LocalContext.current
    val menuState = LocalGlobalSheetState.current
    val currentView = LocalView.current
    val binder = LocalPlayerServiceBinder.current
    val coroutineScope = rememberCoroutineScope()

    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val positionAndDurationState = rememberPrecisePositionAndDurationState(binder)
    val positionProvider = remember { LatestValueProvider(positionAndDurationState.value.first) }
    positionProvider.value = positionAndDurationState.value.first

    val showlyricsthumbnail = appearanceSettings.showLyricsThumbnail
    val isShowingSynchronizedLyrics = appearanceSettings.isShowingSynchronizedLyrics
    val isShowingSynchronizedWordByWordLyrics = appearanceSettings.isShowingSynchronizedWordByWordLyrics
    
    val currentLyrics by Database.lyrics(mediaId).collectAsState(initial = null)

    var invalidLrc by remember(mediaId, isShowingSynchronizedLyrics) { mutableStateOf(false) }
    var isPicking by remember(mediaId, isShowingSynchronizedLyrics) { mutableStateOf(false) }

    val lyricsColor = appearanceSettings.lyricsColor
    val lyricsOutline = appearanceSettings.lyricsOutline
    
    val thumbnailSize = Dimensions.thumbnails.player.song
    val colorPaletteMode = appearanceSettings.colorPaletteMode

    var isEditing by remember(mediaId, isShowingSynchronizedLyrics) { mutableStateOf(false) }
    
    val lyricsText = when {
        isShowingSynchronizedLyrics && !isShowingSynchronizedWordByWordLyrics -> currentLyrics?.synced ?: ""
        isShowingSynchronizedWordByWordLyrics && isShowingSynchronizedLyrics -> currentLyrics?.lrcSynced ?: ""
        else -> currentLyrics?.fixed ?: ""
    }

    var textTranslated by remember { mutableStateOf("") }
    var isError by remember(mediaId, isShowingSynchronizedLyrics) { mutableStateOf(false) }
    var isErrorSync by remember(mediaId, isShowingSynchronizedLyrics) { mutableStateOf(false) }

    var showLanguagesList by remember { mutableStateOf(false) }
    var translateEnabled by remember { mutableStateOf(false) }

    val romanization = appearanceSettings.romanization
    val showSecondLine = appearanceSettings.showSecondLine
    val otherLanguageApp = appSettings.otherLanguageApp
    val lyricsBackground = appearanceSettings.lyricsBackground


    if (showLanguagesList) {
        translateEnabled = false
        menuState.display {
            Menu {
                Row(modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    TitleSection(title = stringResource(R.string.languages))
                }
                MenuEntry(icon = R.drawable.translate, text = stringResource(R.string.do_not_translate), onClick = {
                    menuState.hide(); showLanguagesList = false; translateEnabled = false
                })
                MenuEntry(icon = R.drawable.translate, text = stringResource(R.string._default), secondaryText = languageToName(otherLanguageApp), onClick = {
                    menuState.hide(); showLanguagesList = false; translateEnabled = true
                })
                Languages.entries.forEach {
                    if (it != Languages.System) MenuEntry(icon = R.drawable.translate, text = languageToName(it), onClick = {
                        menuState.hide()
                        coroutineScope.launch {
                            appSettingsManager.updateSettings(
                                appSettingsManager.activeSettings.value.copy(otherLanguageApp = it)
                            )
                        }
                        showLanguagesList = false
                        translateEnabled = true
                    })
                }
            }
        }
    }

    val languageDestination = languageDestination(otherLanguageApp)

    val translator =  Translator(CustomHttpClient.okHttpClient)

    var copyToClipboard by remember { mutableStateOf(false) }
    if (copyToClipboard) { lyricsText?.let { copyTextToClipboard(it, context) }; copyToClipboard = false }

    var copyTranslatedToClipboard by remember { mutableStateOf(false) }
    if (copyTranslatedToClipboard) { textTranslated.let { copyTextToClipboard(it, context) }; copyTranslatedToClipboard = false }

    val lyricsFontSize = appearanceSettings.lyricsFontSize
    val showBackgroundLyrics = appearanceSettings.showBackgroundLyrics
    val playerEnableLyricsPopupMessage = appearanceSettings.playerEnableLyricsPopupMessage
    
    var checkedLyricsLrc by remember(mediaId) { mutableStateOf(false) }
    var checkedLyricsKugou by remember(mediaId) { mutableStateOf(false) }
    var checkedLyricsInnertube by remember(mediaId) { mutableStateOf(false) }
    var checkedLyricsSimpLrc by remember(mediaId) { mutableStateOf(false) }
    var checkLyrics by remember { mutableStateOf(false) }
    val lyricsHighlight = appearanceSettings.lyricsHighlight
    val lyricsAlignment = appearanceSettings.lyricsAlignment
    val lyricsSizeAnimate = appearanceSettings.lyricsSizeAnimate

    val mediaMetadata = mediaMetadataProvider()
    var artistName by rememberSaveable { mutableStateOf(mediaMetadata.artist?.toString().orEmpty()) }
    var title by rememberSaveable { mutableStateOf(cleanPrefix(mediaMetadata.title?.toString().orEmpty())) }

    val lyricsSize = appearanceSettings.lyricsSize
    val lyricsSizeL = appearanceSettings.lyricsSizeL
    val customSize = if (isLandscape) lyricsSizeL else lyricsSize
    var showLyricsSizeDialog by rememberSaveable { mutableStateOf(false) }

    val lightTheme = colorPaletteMode == ColorPaletteMode.Light || (colorPaletteMode == ColorPaletteMode.System && (!isSystemInDarkTheme()))
    val landscapeControls = appearanceSettings.landscapeControls

    if (showLyricsSizeDialog) {
        LyricsSizeDialog(onDismiss = { showLyricsSizeDialog = false },
            sizeValue = {
                coroutineScope.launch {
                    val new = appearanceSettingsManager.activeSettings.value.copy(lyricsSize = it)
                    appearanceSettingsManager.updatePreset(new)
                }
            },
            sizeValueL = {
                coroutineScope.launch {
                    val new = appearanceSettingsManager.activeSettings.value.copy(lyricsSizeL = it)
                    appearanceSettingsManager.updatePreset(new)
                }
            })
    }

    LaunchedEffect(mediaMetadata.title, mediaMetadata.artist) {
        artistName = mediaMetadata.artist?.toString().orEmpty()
        title = cleanPrefix(mediaMetadata.title?.toString().orEmpty())
    }


    @Composable
    fun translateLyrics(output: MutableState<String>, textToTranslate: String, isSync: Boolean, destinationLanguage: Language = Language.AUTO) {
        LaunchedEffect(showSecondLine, romanization, textToTranslate, destinationLanguage){
            var destLanguage = destinationLanguage
            val result = withContext(Dispatchers.IO) {
                try {
                    val helperTranslation = translator.translate(textToTranslate, Language.CHINESE_TRADITIONAL, Language.AUTO)
                    if (destinationLanguage == Language.AUTO) {
                        destLanguage = if (helperTranslation.translatedText == textToTranslate) Language.CHINESE_TRADITIONAL else helperTranslation.sourceLanguage
                    }
                    val mainTranslation = translator.translate(textToTranslate, destLanguage, Language.AUTO)
                    val outputText = if (textToTranslate.isEmpty()) ""
                    else if (!showSecondLine || (mainTranslation.sourceText == mainTranslation.translatedText)) {
                        if (romanization == Romanization.Off) if (translateEnabled) mainTranslation.translatedText else textToTranslate
                        else if (romanization == Romanization.Original) if (helperTranslation.sourceText == helperTranslation.translatedText) helperTranslation.sourcePronunciation else mainTranslation.sourcePronunciation ?: mainTranslation.sourceText
                        else if (romanization == Romanization.Translated) mainTranslation.translatedPronunciation ?: mainTranslation.translatedText
                        else if (helperTranslation.sourceText == helperTranslation.translatedText) helperTranslation.sourcePronunciation else mainTranslation.sourcePronunciation ?: mainTranslation.sourceText
                    } else {
                        if (romanization == Romanization.Off) textToTranslate + "\\n[${mainTranslation.translatedText}]"
                        else if (romanization == Romanization.Original) {
                            if (helperTranslation.sourceText == helperTranslation.translatedText) helperTranslation.sourcePronunciation
                            else mainTranslation.sourcePronunciation ?: mainTranslation.sourceText + "\\n[${mainTranslation.translatedText}]"
                        } else if (romanization == Romanization.Translated) textToTranslate + "\\n[${mainTranslation.translatedPronunciation ?: mainTranslation.translatedText}]"
                        else if (helperTranslation.sourceText == helperTranslation.translatedText) helperTranslation.sourcePronunciation
                        else mainTranslation.sourcePronunciation ?: mainTranslation.sourceText + "\\n[${mainTranslation.translatedPronunciation ?: mainTranslation.translatedText}]"
                    }
                    outputText?.replace("\\r", "\r")?.replace("\\n", "\n")
                } catch (e: Exception) { 
                    Timber.e("Lyrics translation error ${e.stackTraceToString()}")
                    //showPlaceholder = false
                    output.value = appContext().resources.getString(R.string.an_error_has_occurred_while_fetching_the_lyrics)
                }
            }
            val translatedText = if (result.toString() == "kotlin.Unit") "" else result.toString()
            //showPlaceholder = false
            output.value = translatedText
            textTranslated = translatedText
        }
    }

    LaunchedEffect(Unit, mediaId, isShowingSynchronizedLyrics, isShowingSynchronizedWordByWordLyrics, checkLyrics) {
        launchLyricsFetch("$mediaId|$isShowingSynchronizedLyrics|$isShowingSynchronizedWordByWordLyrics") {
            fetchLyricsIfNeeded(
                mediaId = mediaId,
                artistName = artistName,
                title = title,
                currentLyrics = currentLyrics,
                isShowingSynchronizedWordByWordLyrics = isShowingSynchronizedWordByWordLyrics,
                isShowingSynchronizedLyrics = isShowingSynchronizedLyrics,
                mediaMetadata = mediaMetadata,
                durationProvider = durationProvider,
                playerEnableLyricsPopupMessage = playerEnableLyricsPopupMessage,
                context = context,
                onCheckedLrc = { checkedLyricsLrc = it },
                onCheckedKugou = { checkedLyricsKugou = it },
                onCheckedInnertube = { checkedLyricsInnertube = it },
                onCheckedSimpLrc = { checkedLyricsSimpLrc = it },
                onError = {
                    isError = it
                    //Timber.e("Lyrics fetchLyricsIfNeeded onError $it")
                }
            )
        }
    }


     // todo  To improve actually not stable
    if (isShowingSynchronizedLyrics && lyricsText.isNotEmpty()) {
        val mutState = remember { mutableStateOf("") }
        if (translateEnabled)
            translateLyrics(mutState, lyricsText, true, languageDestination)
    } else if (!isShowingSynchronizedLyrics && lyricsText.isNotEmpty()) {
        val mutState = remember { mutableStateOf("") }
        if (translateEnabled)
            translateLyrics(mutState, lyricsText, false, languageDestination)
    }


    if (isEditing) {
        InputTextDialog(
            onDismiss = { isEditing = false },
            setValueRequireNotNull = false,
            title = stringResource(R.string.enter_the_lyrics),
            value = lyricsText ?: "",
            placeholder = stringResource(R.string.enter_the_lyrics),
            setValue = {
                coroutineScope.launch {
                    ensureSongInserted()
                    Database.upsert(
                        Lyrics(
                            songId = mediaId,
                            fixed = if (isShowingSynchronizedLyrics) currentLyrics?.fixed else it,
                            synced = if (isShowingSynchronizedLyrics) it else currentLyrics?.synced,
                        )
                    )
                }
            }
        )
    }


    @Composable
    fun SelectLyricFromTrack(tracks: List<Track>, lyrics: Lyrics?) {
        menuState.display {
            Menu {
                MenuEntry(icon = R.drawable.chevron_back, text = stringResource(R.string.cancel), onClick = { menuState.hide() })
                Row {
                    TextField(value = title, onValueChange = { title = it }, singleLine = true, colors = TextFieldDefaults.textFieldColors(textColor = colorPalette().text, unfocusedIndicatorColor = colorPalette().text), modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .weight(1f))
                    TextField(value = artistName, onValueChange = { artistName = it }, singleLine = true, colors = TextFieldDefaults.textFieldColors(textColor = colorPalette().text, unfocusedIndicatorColor = colorPalette().text), modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .weight(1f))
                    IconButton(icon = R.drawable.search, color = Color.Black, onClick = { isPicking = false; menuState.hide(); isPicking = true }, modifier = Modifier
                        .background(shape = RoundedCornerShape(4.dp), color = Color.White)
                        .padding(4.dp)
                        .size(24.dp)
                        .align(Alignment.CenterVertically)
                        .weight(0.2f))
                }
                tracks.forEach {
                    MenuEntry(icon = R.drawable.text, text = "${it.artistName} - ${it.trackName}", secondaryText = "${stringResource(R.string.sort_duration)} ${it.duration.seconds.toComponents { m, s, _ -> "$m:${s.toString().padStart(2, '0')}" }} ${stringResource(R.string.id)} ${it.id}", onClick = {
                        coroutineScope.launch {
                            Database.upsert(
                                Lyrics(
                                    songId = mediaId,
                                    fixed = lyrics?.fixed,
                                    synced = it.syncedLyrics.orEmpty()
                                )
                            )
                            menuState.hide()
                        }
                    })
                }
                MenuEntry(icon = R.drawable.chevron_back, text = stringResource(R.string.cancel), onClick = { menuState.hide() })
            }
        }
        isPicking = false
    }


    if (isPicking && isShowingSynchronizedLyrics) {
        var loading by remember { mutableStateOf(true) }
        val tracks = remember { mutableStateListOf<Track>() }
        var error by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            runCatching {
                LrcLib.lyrics(artist = artistName, title = title)?.onSuccess {
                    if (it.isNotEmpty() && playerEnableLyricsPopupMessage) coroutineScope.launch { SmartMessage(context.resources.getString(R.string.info_lyrics_tracks_found_on_s).format("LrcLib.net"), type = PopupType.Success, context = context) }
                    else if (playerEnableLyricsPopupMessage) coroutineScope.launch { SmartMessage(context.resources.getString(R.string.info_lyrics_tracks_not_found_on_s).format("LrcLib.net"), type = PopupType.Error, durationLong = true, context = context) }
                    if (it.isEmpty()) {
                        menuState.display { /* Menu ricerca */ }
                        isPicking = false
                    }
                    tracks.clear(); tracks.addAll(it); loading = false; error = false
                }?.onFailure {
                    Timber.e("Lyrics LRCLIB fetch error 1 ${it.stackTraceToString()}")
                    if (playerEnableLyricsPopupMessage) coroutineScope.launch { SmartMessage(context.resources.getString(R.string.an_error_has_occurred_while_fetching_the_lyrics).format("LrcLib.net"), type = PopupType.Error, durationLong = true, context = context) }
                    loading = false; error = true
                }
            }.onFailure { Timber.e("Lyrics LRCLIB get error 1 ${it.stackTraceToString()}") }
        }
        if (loading) DefaultDialog(onDismiss = { isPicking = false }) { CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally)) }
        if (tracks.isNotEmpty()) SelectLyricFromTrack(tracks = tracks, lyrics = currentLyrics)
    }

    if (isShowingSynchronizedLyrics) {
        DisposableEffect(Unit) {
            currentView.keepScreenOn = true
            onDispose { currentView.keepScreenOn = false }
        }
    }


    // Un solo "riprova" automatico se, all'avvio, non c'e' testo e nessun
    // provider risulta ancora consultato (es. player non pronto al primo giro).
    //
    // PRIMA qui c'era `checkLyrics = !checkLyrics` scritto DURANTE la
    // composizione: con un provider che non marcava "checked" in caso negativo
    // la condizione restava vera per sempre e ogni ricomposizione rilanciava
    // fetchLyricsIfNeeded -> loop infinito di richieste e di log.
    var autoRetried by remember(mediaId, isShowingSynchronizedLyrics) { mutableStateOf(false) }
    LaunchedEffect(
        mediaId,
        isShowingSynchronizedLyrics,
        isShowingSynchronizedWordByWordLyrics,
        lyricsText,
        checkedLyricsLrc,
        checkedLyricsKugou,
        checkedLyricsInnertube,
        checkedLyricsSimpLrc
    ) {
        if (autoRetried) return@LaunchedEffect
        if (lyricsText.isNotEmpty()) return@LaunchedEffect
        if (checkedLyricsLrc || checkedLyricsKugou || checkedLyricsInnertube || checkedLyricsSimpLrc) return@LaunchedEffect
        delay(700)
        autoRetried = true
        checkLyrics = !checkLyrics
    }


    AnimatedVisibility(visible = isDisplayed, enter = fadeIn(), exit = fadeOut()) {
        Box(contentAlignment = Alignment.Center, modifier = modifier
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .fillMaxSize()
            .background(if (!showlyricsthumbnail) Color.Transparent else Color.Black.copy(0.8f))
            .clip(thumbnailShape())) {

            // Error Banner
            AnimatedVisibility(visible = (isError && lyricsText.isEmpty()) || (invalidLrc && isShowingSynchronizedLyrics), enter = slideInVertically { -it }, exit = slideOutVertically { -it }, modifier = Modifier.align(Alignment.TopCenter)) {
                BasicText(text = stringResource(R.string.an_error_has_occurred_while_fetching_the_lyrics), style = typography().xs.center.medium.color(PureBlackColorPalette.text), modifier = Modifier
                    .background(
                        if (!showlyricsthumbnail) Color.Transparent else Color.Black.copy(
                            0.4f
                        )
                    )
                    .padding(8.dp)
                    .fillMaxWidth())
            }

            if (lyricsText.isNotEmpty()) {
                if (isShowingSynchronizedLyrics) {
                    val density = LocalDensity.current

                    val synchronizedLyrics = remember(isShowingSynchronizedLyrics, isShowingSynchronizedWordByWordLyrics, lyricsText) {
                        val sentences = if (!isShowingSynchronizedWordByWordLyrics) LrcLib.Lyrics(lyricsText).sentences.toLyricLine()
                        else LRCLyricsKaraokeParser
                            .parse(currentLyrics?.lrcSynced ?: "", isOnline = binder?.hybridPlayer?.currentMediaItem?.isLocal == true)
                        invalidLrc = false
                        SynchronizedLyricsLines(sentences, positionProvider)
                    }

                    val lazyListState = rememberLazyListState()


                    LaunchedEffect(synchronizedLyrics, density) {
                        val centerOffset = with(density) { (-thumbnailSize.div(if (!showlyricsthumbnail && !isLandscape) if (trailingContent == null) 2 else 1 else if (trailingContent == null) 3 else 2)).roundToPx() }
                        lazyListState.animateScrollToItem(index = synchronizedLyrics.index + 1, scrollOffset = centerOffset)
                        while (isActive) {
                            delay(33)
                            if (!synchronizedLyrics.update()) continue
                            lazyListState.animateScrollToItem(index = synchronizedLyrics.index + 1, scrollOffset = centerOffset)
                        }
                    }

                    var modifierBG = Modifier.verticalFadingEdge()
                    if (showBackgroundLyrics && showlyricsthumbnail) modifierBG = modifierBG.background(colorPalette().accent)

                    LazyColumn(state = lazyListState, userScrollEnabled = true, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = modifierBG.background(if (isDisplayed && !showlyricsthumbnail) if (lyricsBackground == LyricsBackground.Black) Color.Black.copy(0.6f) else if (lyricsBackground == LyricsBackground.White) Color.White.copy(0.4f) else Color.Transparent else Color.Transparent)) {
                        item(key = "header", contentType = 0) { Spacer(modifier = Modifier.height(thumbnailSize)) }
                        itemsIndexed(items = synchronizedLyrics.sentences) { index, sentence ->
                            val isActive = index == synchronizedLyrics.index
                            val progressInsideLine = if (isActive) (positionProvider() - sentence.timeMs) else -1L

//                            if (isActive) {
//                                Timber.d("DEBUG_TIME Posizione Player: ${positionProvider()} | Inizio Riga: ${sentence.timeMs} | Risultato: ${progressInsideLine}")
//                            }

                            var translatedText by remember { mutableStateOf("") }
                            val trimmedSentence = sentence.text.trim()
                            if (showSecondLine || translateEnabled || romanization != Romanization.Off) {
                                val mutState = remember { mutableStateOf("") }
                                // todo  To improve actually not stable
                                if (translateEnabled)
                                    translateLyrics(mutState, trimmedSentence, true, languageDestination)
                                translatedText = mutState.value
                            } else {
                                translatedText = trimmedSentence
                            }

                            val infiniteTransition = rememberInfiniteTransition()
                            val offset by infiniteTransition.animateFloat(initialValue = 0f, targetValue = 1f, animationSpec = infiniteRepeatable(animation = tween(10000, easing = LinearEasing), repeatMode = RepeatMode.Reverse), label = "")

                            val styleParams = getLyricsStyleParams(
                                index = index,
                                activeIndex = synchronizedLyrics.index,
                                showThumbnail = showlyricsthumbnail,
                                lightTheme = lightTheme,
                                lyricsColor = lyricsColor,
                                lyricsOutline = lyricsOutline,
                                lyricsAlignment = lyricsAlignment,
                                lyricsHighlight = lyricsHighlight,
                                lyricsSizeAnimate = lyricsSizeAnimate,
                                colorPaletteMode = colorPaletteMode,
                                colorPalette = colorPalette(),
                                fontSize = lyricsFontSize,
                                customSize = customSize,
                                offset = offset
                            )


                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                if (!showlyricsthumbnail) {

                                    if (styleParams.useOutline) {
                                        val style = getOutlineTextStyle(styleParams, customSize)
                                        val rowModifier = getRowModifier(
                                            params = styleParams,
                                            isActive = isActive,
                                            index = index,
                                            activeIndex = synchronizedLyrics.index,
                                            alignment = lyricsAlignment,
                                            sizeAnimate = lyricsSizeAnimate,
                                            clickLyricsText = clickLyricsText,
                                            binder = binder,
                                            sentence = sentence,
                                            positionProvider = positionProvider,
                                            onDismiss = onDismiss,
                                            modifier = Modifier.padding(vertical = 4.dp, horizontal = 32.dp),
                                            applyHighlight = true,
                                            highlightColor = styleParams.highlightColor
                                        ).align(getAlignment(lyricsAlignment))

                                        if (isShowingSynchronizedWordByWordLyrics) LyricRow(sentence, isActive, progressInsideLine, style, rowModifier) else BasicText(text = translatedText, style = style, modifier = rowModifier)
                                    }

                                    else if (styleParams.useRainbow) {
                                        val style = getRainbowTextStyle(
                                            params = styleParams,
                                            offset = offset,
                                            isActive = isActive
                                        )
                                        val rowModifier = getRowModifier(
                                            params = styleParams,
                                            isActive = isActive,
                                            index = index,
                                            activeIndex = synchronizedLyrics.index,
                                            alignment = lyricsAlignment,
                                            sizeAnimate = lyricsSizeAnimate,
                                            clickLyricsText = clickLyricsText,
                                            binder = binder,
                                            sentence = sentence,
                                            positionProvider = positionProvider,
                                            onDismiss = onDismiss,
                                            modifier = Modifier.padding(vertical = 4.dp, horizontal = 32.dp),
                                            applyHighlight = true,
                                            highlightColor = styleParams.highlightColor
                                        ).align(getAlignment(lyricsAlignment))

                                        if (isShowingSynchronizedWordByWordLyrics) LyricRow(sentence, isActive, progressInsideLine, style, rowModifier) else BasicText(text = translatedText, style = style, modifier = rowModifier)
                                    }

                                    else {
                                        val style = getStandardTextStyle(styleParams, isActive)
                                        val rowModifier = getRowModifier(
                                            params = styleParams,
                                            isActive = isActive,
                                            index = index,
                                            activeIndex = synchronizedLyrics.index,
                                            alignment = lyricsAlignment,
                                            sizeAnimate = lyricsSizeAnimate,
                                            clickLyricsText = clickLyricsText,
                                            binder = binder,
                                            sentence = sentence,
                                            positionProvider = positionProvider,
                                            onDismiss = onDismiss,
                                            modifier = Modifier.padding(vertical = 4.dp, horizontal = 32.dp),
                                            applyHighlight = true,
                                            highlightColor = styleParams.highlightColor
                                        ).align(getAlignment(lyricsAlignment))

                                        if (isShowingSynchronizedWordByWordLyrics) LyricRow(sentence, isActive, progressInsideLine, style, rowModifier) else BasicText(text = translatedText, style = style, modifier = rowModifier)
                                    }
                                }

                                else {
                                    val style = getThumbnailTextStyle(styleParams, isActive)
                                    val rowModifier = Modifier
                                        .padding(vertical = 4.dp, horizontal = 32.dp)
                                        .align(getAlignment(lyricsAlignment))
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = if (clickLyricsText) ripple(true) else null,
                                            onClick = {
                                                if (clickLyricsText) seekToLyric(
                                                    binder,
                                                    sentence
                                                ) else onDismiss()
                                            })
                                    if (isShowingSynchronizedWordByWordLyrics) LyricRow(sentence, isActive, progressInsideLine, style, rowModifier) else BasicText(text = translatedText, style = style, modifier = rowModifier)
                                }
                            }
                        }
                        item(key = "footer", contentType = 0) { Spacer(modifier = Modifier.height(thumbnailSize)) }
                    }
                } else {

                    var translatedText by remember { mutableStateOf("") }
                    if (showSecondLine || translateEnabled || romanization != Romanization.Off) {
                        val translatedLines = mutableListOf<String>()
                        val lyricsLines = remember(lyricsText) { lyricsText.lines() }
                        lyricsLines.forEachIndexed { index, line ->
                            key(index) {
                                if (line.isBlank()) {
                                    translatedLines.add(line)
                                } else {
                                    val mutState = remember { mutableStateOf("") }
                                    // todo  To improve actually not stable
                                    if (translateEnabled)
                                        translateLyrics(mutState, line, false, languageDestination)
                                    translatedLines.add(mutState.value)
                                }
                            }
                        }
                        translatedText = translatedLines.joinToString("\n")
                    } else { translatedText = lyricsText }

                    Column(modifier = Modifier
                        .verticalFadingEdge()
                        .background(
                            if (isDisplayed && !showlyricsthumbnail) if (lyricsBackground == LyricsBackground.Black) Color.Black.copy(
                                0.4f
                            ) else if (lyricsBackground == LyricsBackground.White) Color.White.copy(
                                0.4f
                            ) else Color.Transparent else Color.Transparent
                        )) {
                        Box(modifier = Modifier
                            .verticalFadingEdge()
                            .verticalScroll(rememberScrollState())
                            .fillMaxWidth()
                            .padding(vertical = size / 4, horizontal = 32.dp), contentAlignment = Alignment.Center) {
                            val infiniteTransition = rememberInfiniteTransition()
                            val offset by infiniteTransition.animateFloat(initialValue = 0f, targetValue = 1f, animationSpec = infiniteRepeatable(animation = tween(10000, easing = LinearEasing), repeatMode = RepeatMode.Reverse), label = "")

                            val styleParams = getLyricsStyleParams(0, 0, showlyricsthumbnail, lightTheme, lyricsColor, lyricsOutline, lyricsAlignment, lyricsHighlight, lyricsSizeAnimate, colorPaletteMode, colorPalette(), lyricsFontSize, customSize, offset)

                            if (!showlyricsthumbnail) {
                                if (styleParams.useOutline) {
                                    BasicText(text = translatedText, style = getFixedOutlineTextStyle(styleParams), modifier = Modifier.align(getAlignment(lyricsAlignment)))
                                } else if (styleParams.useRainbow) {
                                    BasicText(text = translatedText, style = getFixedRainbowTextStyle(styleParams, offset), modifier = Modifier.align(getAlignment(lyricsAlignment)))
                                } else if (styleParams.useStandard) {
                                    BasicText(text = translatedText, style = getFixedStandardTextStyle(styleParams), modifier = Modifier.align(getAlignment(lyricsAlignment)))
                                }
                            } else {
                                BasicText(text = translatedText, style = getThumbnailTextStyle(styleParams, isActive = true), modifier = Modifier.align(getAlignment(lyricsAlignment)))
                            }
                        }
                    }
                }
            }

            // Placeholder
            if ((lyricsText.isEmpty() && !isError)) {
                //Timber.d("Lyrics placeholder checkedLyricsLrc = $checkedLyricsLrc checkedLyricsKugou $checkedLyricsKugou")
                //if (isShowingSynchronizedLyrics && (checkedLyricsLrc || checkedLyricsKugou)) return@Box
                //Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.shimmer()) { repeat(4) { TextPlaceholder(color = colorPalette().onOverlayShimmer, modifier = Modifier.alpha(1f - it * 0.1f)) } }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Loader()
                    if (checkedLyricsLrc || checkedLyricsKugou || checkedLyricsSimpLrc)
                        Text(
                            text = stringResource(R.string.loading_please_wait),
                            fontStyle = typography().s.fontStyle,
                            color = colorPalette().text,
                            modifier = Modifier.padding(top = 20.dp)
                        )
                }
            }


            if (trailingContent != null) {
                Box(modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.4f)) { trailingContent() }
            }

            //Controls
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(if (trailingContent == null) 0.30f else 0.22f)
            ) {
                if (isLandscape && !showlyricsthumbnail)
                    IconButton(
                        icon = R.drawable.chevron_back,
                        color = colorPalette().accent,
                        enabled = true,
                        onClick = onDismiss,
                        modifier = Modifier
                            .padding(all = 8.dp)
                            .align(Alignment.BottomStart)
                            .size(30.dp)
                    )

                if (showlyricsthumbnail)
                    IconButton(
                        icon = R.drawable.text,
                        color = DefaultDarkColorPalette.text,
                        enabled = true,
                        onClick = {
                            menuState.display {
                                Menu {
                                    MenuEntry(
                                        icon = R.drawable.text,
                                        text = stringResource(R.string.light),
                                        secondaryText = "",
                                        onClick = {
                                            menuState.hide()
                                            coroutineScope.launch {
                                                val new =
                                                    appearanceSettingsManager.activeSettings.value.copy(lyricsFontSize = LyricsFontSize.Light)
                                                appearanceSettingsManager.updatePreset(new)
                                            }
                                        }
                                    )
                                    MenuEntry(
                                        icon = R.drawable.text,
                                        text = stringResource(R.string.medium),
                                        secondaryText = "",
                                        onClick = {
                                            menuState.hide()
                                            coroutineScope.launch {
                                                val new =
                                                    appearanceSettingsManager.activeSettings.value.copy(lyricsFontSize = LyricsFontSize.Medium)
                                                appearanceSettingsManager.updatePreset(new)
                                            }
                                        }
                                    )
                                    MenuEntry(
                                        icon = R.drawable.text,
                                        text = stringResource(R.string.heavy),
                                        secondaryText = "",
                                        onClick = {
                                            menuState.hide()
                                            coroutineScope.launch {
                                                val new =
                                                    appearanceSettingsManager.activeSettings.value.copy(lyricsFontSize = LyricsFontSize.Heavy)
                                                appearanceSettingsManager.updatePreset(new)
                                            }
                                        }
                                    )
                                    MenuEntry(
                                        icon = R.drawable.text,
                                        text = stringResource(R.string.large),
                                        secondaryText = "",
                                        onClick = {
                                            menuState.hide()
                                            coroutineScope.launch {
                                                val new =
                                                    appearanceSettingsManager.activeSettings.value.copy(lyricsFontSize = LyricsFontSize.Large)
                                                appearanceSettingsManager.updatePreset(new)
                                            }
                                        }
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .padding(all = 8.dp)
                            .align(Alignment.BottomEnd)
                            .size(24.dp)
                    )
            }
            /* // is not required to show controls in the lyrics screen
            if (!showlyricsthumbnail && isDisplayed && isLandscape && landscapeControls) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    if (lightTheme) Color.White.copy(0.5f) else Color.Black.copy(
                                        0.5f
                                    )
                                ),
                                startY = 0f,
                                endY = POSITIVE_INFINITY
                            ),
                        )
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                ){
                    Image(
                        painter = painterResource(R.drawable.play_skip_back),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(colorPalette().text),
                        modifier = Modifier
                            .clickable(
                                indication = ripple(bounded = false),
                                interactionSource = remember { MutableInteractionSource() },
                                onClick = {
                                    if (jumpPrevious == "") {
                                        coroutineScope.launch {
                                            val new = appearanceSettings.copy(jumpPrevious = "0")
                                            appearanceSettingsManager.updatePreset(new)
                                        }
                                    }
                                    if (binder?.player?.hasPreviousMediaItem() == false || (jumpPrevious != "0" && (binder?.player?.currentPosition
                                            ?: 0) > jumpPrevious.toInt() * 1000)
                                    ) {
                                        if (binder?.player?.currentMediaItem?.isLocal == true) {
                                            binder?.player?.seekTo(0)
                                        } else {
                                            binder?.onlinePlayer?.seekTo(0f)
                                        }
                                    } else binder?.player?.playPrevious()
                                }
                            )
                            .rotate(rotationAngle)
                            .padding(horizontal = 15.dp)
                            .size(30.dp)

                    )
                    Box {
                        Box(modifier = Modifier
                            .align(Alignment.Center)
                            .size(45.dp)
                            .background(colorPalette().accent, RoundedCornerShape(15.dp))
                        ){}
                        Image(
                            painter = painterResource(if (binder?.player?.isPlaying == true) R.drawable.pause else R.drawable.play),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(if (colorPaletteName == ColorPaletteName.PureBlack) Color.Black else colorPalette().text),
                            modifier = Modifier
                                .clickable(
                                    indication = ripple(bounded = false),
                                    interactionSource = remember { MutableInteractionSource() },
                                    onClick = {
                                        if (binder?.player?.isPlaying == true) {
                                            binder.callPause({})
                                        } else {
                                            binder?.player?.play()
                                        }
                                    },
                                )
                                .align(Alignment.Center)
                                .rotate(rotationAngle)
                                .padding(horizontal = 15.dp)
                                .size(36.dp)

                        )
                    }
                    Image(
                        painter = painterResource(R.drawable.play_skip_forward),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(colorPalette().text),
                        modifier = Modifier
                            .clickable(
                                indication = ripple(bounded = false),
                                interactionSource = remember { MutableInteractionSource() },
                                onClick = {
                                    binder?.player?.playNext()
                                }
                            )
                            .rotate(rotationAngle)
                            .padding(horizontal = 15.dp)
                            .size(30.dp)

                    )
                }

            }
            */

            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(0.3f)
                    .padding(PaddingValues(start = 15.dp, bottom = 10.dp))
                    .background(colorPalette().accent.copy(alpha = 0.4f), getRoundnessShape())
            ) {
                Text(
                    text = when {
                        isShowingSynchronizedLyrics && isShowingSynchronizedWordByWordLyrics -> stringResource(R.string.lyrics_word_by_word)
                        isShowingSynchronizedLyrics && !isShowingSynchronizedWordByWordLyrics -> stringResource(R.string.lyrics_line_by_line)
                        else -> stringResource(R.string.lyrics_fulltext)
                    },
                    style = typography().xxs.medium.color(colorPalette().text),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .height(24.dp)
                        .padding(top = 5.dp)
                        .align(Alignment.Center)
                        .clickable {
                            when {
                                isShowingSynchronizedLyrics && isShowingSynchronizedWordByWordLyrics -> {
                                    coroutineScope.launch {
                                        val new = appearanceSettingsManager.activeSettings.value.copy(
                                            isShowingSynchronizedWordByWordLyrics = false
                                        )
                                        appearanceSettingsManager.updatePreset(new)
                                    }
                                }

                                isShowingSynchronizedLyrics && !isShowingSynchronizedWordByWordLyrics -> {
                                    coroutineScope.launch {
                                        val new =
                                            appearanceSettingsManager.activeSettings.value.copy(isShowingSynchronizedLyrics = false)
                                        appearanceSettingsManager.updatePreset(new)
                                    }
                                }

                                else -> {
                                    coroutineScope.launch {
                                        val new = appearanceSettingsManager.activeSettings.value.copy(
                                            isShowingSynchronizedLyrics = true,
                                            isShowingSynchronizedWordByWordLyrics = true
                                        )
                                        appearanceSettingsManager.updatePreset(new)
                                    }
                                }
                            }
                        }
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .fillMaxWidth(0.2f)
            ) {


                if (showlyricsthumbnail)
                    IconButton(
                        icon = R.drawable.translate,
                        color = if (translateEnabled) colorPalette().text else colorPalette().textDisabled,
                        enabled = true,
                        onClick = {
                            translateEnabled = !translateEnabled
                            if (translateEnabled) showLanguagesList = true
                        },
                        modifier = Modifier
                            .padding(bottom = 10.dp)
                            .align(Alignment.BottomStart)
                            .size(24.dp)
                    )


                Image(
                    painter = painterResource(R.drawable.ellipsis_vertical),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(DefaultDarkColorPalette.text),
                    modifier = Modifier
                        .padding(all = 4.dp)
                        .clickable(
                            indication = ripple(bounded = false),
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = {
                                menuState.display {
                                    Menu {
                                        if (isLandscape && !showlyricsthumbnail) {
                                            MenuEntry(
                                                icon = if (landscapeControls) R.drawable.checkmark else R.drawable.play,
                                                text = stringResource(R.string.toggle_controls_landscape),
                                                enabled = true,
                                                onClick = {
                                                    menuState.hide()
                                                    coroutineScope.launch {
                                                        val new = appearanceSettingsManager.activeSettings.value.copy(
                                                            landscapeControls = !landscapeControls
                                                        )
                                                        appearanceSettingsManager.updatePreset(new)
                                                    }
                                                }
                                            )
                                        }
                                        MenuEntry(
                                            icon = R.drawable.text,
                                            enabled = true,
                                            text = stringResource(R.string.lyricsalignment),
                                            onClick = {
                                                menuState.display {
                                                    Menu {
                                                        MenuEntry(
                                                            icon = R.drawable.arrow_left,
                                                            text = stringResource(R.string.direction_left),
                                                            secondaryText = "",
                                                            onClick = {
                                                                menuState.hide()
                                                                coroutineScope.launch {
                                                                    val new =
                                                                        appearanceSettingsManager.activeSettings.value.copy(
                                                                            lyricsAlignment = LyricsAlignment.Left
                                                                        )
                                                                    appearanceSettingsManager.updatePreset(
                                                                        new
                                                                    )
                                                                }
                                                            }
                                                        )
                                                        MenuEntry(
                                                            icon = R.drawable.arrow_down,
                                                            text = stringResource(R.string.center),
                                                            secondaryText = "",
                                                            onClick = {
                                                                menuState.hide()
                                                                coroutineScope.launch {
                                                                    val new =
                                                                        appearanceSettingsManager.activeSettings.value.copy(
                                                                            lyricsAlignment = LyricsAlignment.Center
                                                                        )
                                                                    appearanceSettingsManager.updatePreset(
                                                                        new
                                                                    )
                                                                }
                                                            }
                                                        )
                                                        MenuEntry(
                                                            icon = R.drawable.arrow_right,
                                                            text = stringResource(R.string.direction_right),
                                                            secondaryText = "",
                                                            onClick = {
                                                                menuState.hide()
                                                                coroutineScope.launch {
                                                                    val new =
                                                                        appearanceSettingsManager.activeSettings.value.copy(
                                                                            lyricsAlignment = LyricsAlignment.Right
                                                                        )
                                                                    appearanceSettingsManager.updatePreset(
                                                                        new
                                                                    )
                                                                }
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        )

                                        if (!showlyricsthumbnail)
                                            MenuEntry(
                                                icon = R.drawable.text,
                                                enabled = true,
                                                text = stringResource(R.string.lyrics_size),
                                                onClick = {
                                                    menuState.display {
                                                        Menu {
                                                            MenuEntry(
                                                                icon = R.drawable.text,
                                                                text = stringResource(R.string.light),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsFontSize = LyricsFontSize.Light
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.text,
                                                                text = stringResource(R.string.medium),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsFontSize = LyricsFontSize.Medium
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.text,
                                                                text = stringResource(R.string.heavy),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsFontSize = LyricsFontSize.Heavy
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.text,
                                                                text = stringResource(R.string.large),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsFontSize = LyricsFontSize.Large
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.text,
                                                                text = stringResource(R.string.custom),
                                                                secondaryText = stringResource(R.string.lyricsSizeSecondary),
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsFontSize = LyricsFontSize.Custom
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                },
                                                                onLongClick = {
                                                                    showLyricsSizeDialog =
                                                                        !showLyricsSizeDialog
                                                                },
                                                            )
                                                        }
                                                    }
                                                }
                                            )
                                        if (!showlyricsthumbnail)
                                            MenuEntry(
                                                icon = R.drawable.droplet,
                                                enabled = true,
                                                text = stringResource(R.string.lyricscolor),
                                                onClick = {
                                                    menuState.display {
                                                        Menu {
                                                            MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.theme),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsColor = LyricsColor.Thememode
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.white),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsColor = LyricsColor.White
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.black),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsColor = LyricsColor.Black
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.accent),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsColor = LyricsColor.Accent
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.fluidrainbow),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsColor = LyricsColor.FluidRainbow
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            /*MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.fluidtheme),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    lyricsColor = LyricsColor.FluidTheme
                                                                }
                                                            )*/
                                                        }
                                                    }
                                                }
                                            )
                                        if (!showlyricsthumbnail)
                                            MenuEntry(
                                                icon = R.drawable.horizontal_bold_line,
                                                enabled = true,
                                                text = stringResource(R.string.lyricsoutline),
                                                onClick = {
                                                    menuState.display {
                                                        Menu {
                                                            MenuEntry(
                                                                icon = R.drawable.close,
                                                                text = stringResource(R.string.none),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsOutline = LyricsOutline.None
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.horizontal_bold_line,
                                                                text = stringResource(R.string.theme),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsOutline = LyricsOutline.Thememode
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.horizontal_bold_line,
                                                                text = stringResource(R.string.white),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsOutline = LyricsOutline.White
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.horizontal_bold_line,
                                                                text = stringResource(R.string.black),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsOutline = LyricsOutline.Black
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.fluidrainbow),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsOutline = LyricsOutline.Rainbow
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            if (isShowingSynchronizedLyrics) {
                                                                MenuEntry(
                                                                    icon = R.drawable.droplet,
                                                                    text = stringResource(R.string.glow),
                                                                    secondaryText = "",
                                                                    onClick = {
                                                                        menuState.hide()
                                                                        coroutineScope.launch {
                                                                            val new =
                                                                                appearanceSettingsManager.activeSettings.value.copy(
                                                                                    lyricsOutline = LyricsOutline.Glow
                                                                                )
                                                                            appearanceSettingsManager.updatePreset(
                                                                                new
                                                                            )
                                                                        }
                                                                    }
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            )

                                        //if (!showlyricsthumbnail)
                                        MenuEntry(
                                            icon = R.drawable.translate,
                                            text = stringResource(
                                                R.string.translate_to,
                                                otherLanguageApp
                                            ),
                                            enabled = true,
                                            onClick = {
                                                menuState.hide()
                                                translateEnabled = true
                                            }
                                        )
                                        MenuEntry(
                                            icon = R.drawable.translate,
                                            text = stringResource(R.string.translate_to_other_language),
                                            enabled = true,
                                            onClick = {
                                                menuState.hide()
                                                showLanguagesList = true
                                            }
                                        )

                                        MenuEntry(
                                            icon = if (romanization == Romanization.Original || romanization == Romanization.Translated || romanization == Romanization.Both) R.drawable.checkmark else R.drawable.text,
                                            enabled = true,
                                            text = stringResource(R.string.toggle_romanization),
                                            onClick = {
                                                menuState.display {
                                                    Menu {
                                                        MenuEntry(
                                                            icon = if (romanization == Romanization.Off) R.drawable.checkmark else R.drawable.text,
                                                            text = stringResource(R.string.turn_off),
                                                            secondaryText = "",
                                                            onClick = {
                                                                menuState.hide()
                                                                coroutineScope.launch {
                                                                    val new =
                                                                        appearanceSettingsManager.activeSettings.value.copy(
                                                                            romanization = Romanization.Off
                                                                        )
                                                                    appearanceSettingsManager.updatePreset(
                                                                        new
                                                                    )
                                                                }
                                                            }
                                                        )
                                                        MenuEntry(
                                                            icon = if (romanization == Romanization.Original || (romanization == Romanization.Both && !showSecondLine)) R.drawable.checkmark else R.drawable.text,
                                                            text = stringResource(R.string.original_lyrics),
                                                            secondaryText = "",
                                                            onClick = {
                                                                menuState.hide()
                                                                coroutineScope.launch {
                                                                    val new =
                                                                        appearanceSettingsManager.activeSettings.value.copy(
                                                                            romanization = Romanization.Original
                                                                        )
                                                                    appearanceSettingsManager.updatePreset(
                                                                        new
                                                                    )
                                                                }
                                                            }
                                                        )
                                                        MenuEntry(
                                                            icon = if (romanization == Romanization.Translated) R.drawable.checkmark else R.drawable.text,
                                                            text = stringResource(R.string.translated_lyrics),
                                                            secondaryText = "",
                                                            onClick = {
                                                                menuState.hide()
                                                                coroutineScope.launch {
                                                                    val new =
                                                                        appearanceSettingsManager.activeSettings.value.copy(
                                                                            romanization = Romanization.Translated
                                                                        )
                                                                    appearanceSettingsManager.updatePreset(
                                                                        new
                                                                    )
                                                                }
                                                            }
                                                        )
                                                        if (showSecondLine) {
                                                            MenuEntry(
                                                                icon = if (romanization == Romanization.Both) R.drawable.checkmark else R.drawable.text,
                                                                text = stringResource(R.string.both),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                romanization = Romanization.Both
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        )
                                        MenuEntry(
                                            icon = if (showSecondLine) R.drawable.checkmark else R.drawable.close,
                                            text = stringResource(R.string.showsecondline),
                                            enabled = true,
                                            onClick = {
                                                menuState.hide()
                                                coroutineScope.launch {
                                                    val new =
                                                        appearanceSettingsManager.activeSettings.value.copy(showSecondLine = !showSecondLine)
                                                    appearanceSettingsManager.updatePreset(new)
                                                }
                                            }
                                        )

                                        if (!showlyricsthumbnail && isShowingSynchronizedLyrics) {
                                            MenuEntry(
                                                icon = if (lyricsSizeAnimate) R.drawable.checkmark else R.drawable.close,
                                                text = stringResource(R.string.lyricsanimate),
                                                enabled = true,
                                                onClick = {
                                                    menuState.hide()
                                                    coroutineScope.launch {
                                                        val new = appearanceSettingsManager.activeSettings.value.copy(
                                                            lyricsSizeAnimate = !lyricsSizeAnimate
                                                        )
                                                        appearanceSettingsManager.updatePreset(new)
                                                    }
                                                }
                                            )
                                        }

                                        if (!showlyricsthumbnail)
                                            MenuEntry(
                                                icon = R.drawable.horizontal_bold_line_rounded,
                                                enabled = true,
                                                text = stringResource(R.string.highlight),
                                                onClick = {
                                                    menuState.display {
                                                        Menu {
                                                            MenuEntry(
                                                                icon = R.drawable.horizontal_straight_line,
                                                                text = stringResource(R.string.none),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsHighlight = LyricsHighlight.None
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.horizontal_straight_line,
                                                                text = stringResource(R.string.white),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsHighlight = LyricsHighlight.White
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.horizontal_straight_line,
                                                                text = stringResource(R.string.black),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsHighlight = LyricsHighlight.Black
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            )

                                        if (!showlyricsthumbnail)
                                            MenuEntry(
                                                icon = R.drawable.droplet,
                                                enabled = true,
                                                text = stringResource(R.string.lyricsbackground),
                                                onClick = {
                                                    menuState.display {
                                                        Menu {
                                                            MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.none),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsBackground = LyricsBackground.None
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.white),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsBackground = LyricsBackground.White
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                            MenuEntry(
                                                                icon = R.drawable.droplet,
                                                                text = stringResource(R.string.black),
                                                                secondaryText = "",
                                                                onClick = {
                                                                    menuState.hide()
                                                                    coroutineScope.launch {
                                                                        val new =
                                                                            appearanceSettingsManager.activeSettings.value.copy(
                                                                                lyricsBackground = LyricsBackground.Black
                                                                            )
                                                                        appearanceSettingsManager.updatePreset(
                                                                            new
                                                                        )
                                                                    }
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            )

                                        MenuEntry(
                                            icon = R.drawable.song_lyrics,
                                            text = stringResource(R.string.lyrics_type),
                                            onClick = {
                                                menuState.display {
                                                    Menu {
                                                        MenuEntry(
                                                            icon = R.drawable.text,
                                                            text = stringResource(R.string.unsynchronized_lyrics),
                                                            secondaryText = "",
                                                            trailingContent = {
                                                                if (!isShowingSynchronizedLyrics && !isShowingSynchronizedWordByWordLyrics)
                                                                    Image(
                                                                        painter = painterResource(R.drawable.checkmark),
                                                                        contentDescription = null,
                                                                        colorFilter = ColorFilter.tint(
                                                                            colorPalette().text
                                                                        )
                                                                    )
                                                            },
                                                            onClick = {
                                                                coroutineScope.launch {
                                                                    val new =
                                                                        appearanceSettingsManager.activeSettings.value.copy(
                                                                            isShowingSynchronizedLyrics = false,
                                                                            isShowingSynchronizedWordByWordLyrics = false
                                                                        )
                                                                    appearanceSettingsManager.updatePreset(
                                                                        new
                                                                    )
                                                                }
                                                            }
                                                        )
                                                        MenuEntry(
                                                            icon = R.drawable.time,
                                                            text = stringResource(R.string.synchronized_lyrics),
                                                            secondaryText = stringResource(
                                                                R.string.provided_by
                                                            ) + " kugou.com and LrcLib.net",
                                                            trailingContent = {
                                                                if (isShowingSynchronizedLyrics && !isShowingSynchronizedWordByWordLyrics)
                                                                    Image(
                                                                        painter = painterResource(R.drawable.checkmark),
                                                                        contentDescription = null,
                                                                        colorFilter = ColorFilter.tint(
                                                                            colorPalette().text
                                                                        )
                                                                    )
                                                            },
                                                            onClick = {
                                                                coroutineScope.launch {
                                                                    val new =
                                                                        appearanceSettingsManager.activeSettings.value.copy(
                                                                            isShowingSynchronizedLyrics = true,
                                                                            isShowingSynchronizedWordByWordLyrics = false
                                                                        )
                                                                    appearanceSettingsManager.updatePreset(
                                                                        new
                                                                    )
                                                                }
                                                            }
                                                        )

                                                        MenuEntry(
                                                            icon = R.drawable.time,
                                                            text = stringResource(R.string.synchronized_karaoke_lyrics),
                                                            secondaryText = stringResource(
                                                                R.string.provided_by
                                                            ) + " SimpMusic Lyrics",
                                                            trailingContent = {
                                                                if (isShowingSynchronizedWordByWordLyrics)
                                                                    Image(
                                                                        painter = painterResource(R.drawable.checkmark),
                                                                        contentDescription = null,
                                                                        colorFilter = ColorFilter.tint(
                                                                            colorPalette().text
                                                                        )
                                                                    )
                                                            },
                                                            onClick = {
                                                                coroutineScope.launch {
                                                                    val new =
                                                                        appearanceSettingsManager.activeSettings.value.copy(
                                                                            isShowingSynchronizedLyrics = true,
                                                                            isShowingSynchronizedWordByWordLyrics = true
                                                                        )
                                                                    appearanceSettingsManager.updatePreset(
                                                                        new
                                                                    )
                                                                }
                                                            }
                                                        )

                                                    }
                                                }
                                            }
                                        )

                                        MenuEntry(
                                            icon = R.drawable.title_edit,
                                            text = stringResource(R.string.edit_lyrics),
                                            onClick = {
                                                menuState.hide()
                                                isEditing = true
                                            }
                                        )

                                        MenuEntry(
                                            icon = R.drawable.copy,
                                            text = stringResource(R.string.copy_lyrics),
                                            onClick = {
                                                menuState.hide()
                                                copyToClipboard = true
                                            }
                                        )

                                        MenuEntry(
                                            icon = R.drawable.copy,
                                            text = stringResource(R.string.copy_translated_lyrics),
                                            onClick = {
                                                menuState.hide()
                                                copyTranslatedToClipboard = true
                                            }
                                        )

                                        MenuEntry(
                                            icon = R.drawable.search,
                                            text = stringResource(R.string.search_lyrics_online),
                                            onClick = {
                                                menuState.hide()
                                                val mediaMetadata =
                                                    binder?.hybridPlayer?.currentMediaItem?.mediaMetadata
                                                        ?: return@MenuEntry

                                                try {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_WEB_SEARCH).apply {
                                                            putExtra(
                                                                SearchManager.QUERY,
                                                                "${cleanPrefix(mediaMetadata.title.toString())} ${mediaMetadata.artist} lyrics"
                                                            )
                                                        }
                                                    )
                                                } catch (e: ActivityNotFoundException) {
                                                    SmartMessage(
                                                        context.resources.getString(R.string.info_not_find_app_browse_internet),
                                                        type = PopupType.Warning, context = context
                                                    )
                                                }
                                            }
                                        )

                                        MenuEntry(
                                            icon = R.drawable.sync,
                                            text = stringResource(R.string.fetch_lyrics_again),
                                            enabled = lyricsText != "",
                                            onClick = {
                                                menuState.hide()
//                                                Database.asyncTransaction {
//                                                    upsert(
//                                                        Lyrics(
//                                                            songId = mediaId,
//                                                            fixed = if (isShowingSynchronizedLyrics) lyrics?.fixed else null,
//                                                            synced = if (isShowingSynchronizedLyrics) null else lyrics?.synced,
//                                                        )
//                                                    )
//                                                }
                                            }
                                        )

                                        if (isShowingSynchronizedLyrics) {
                                            MenuEntry(
                                                icon = R.drawable.sync,
                                                text = stringResource(R.string.pick_from) + " LrcLib.net",
                                                onClick = {
                                                    menuState.hide()
                                                    isPicking = true
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        )
                        .padding(all = 8.dp)
                        .size(20.dp)
                        .align(Alignment.BottomEnd)
                )
            }
        }
    }
}


@Composable
private fun getLyricsStyleParams(
    index: Int,
    activeIndex: Int,
    showThumbnail: Boolean,
    lightTheme: Boolean,
    lyricsColor: LyricsColor,
    lyricsOutline: LyricsOutline,
    lyricsAlignment: LyricsAlignment,
    lyricsHighlight: LyricsHighlight,
    lyricsSizeAnimate: Boolean,
    colorPaletteMode: ColorPaletteMode,
    colorPalette: ColorPalette,
    fontSize: LyricsFontSize,
    customSize: Float,
    offset: Float
): LyricsStyleParams {

    val isActive = index == activeIndex
    val highlightColor = when (lyricsHighlight) {
        LyricsHighlight.White -> Color.White.copy(0.5f)
        LyricsHighlight.Black -> Color.Black.copy(0.5f)
        else -> Color.Transparent
    }

    val useOutline = !showThumbnail && (lyricsOutline == LyricsOutline.White || lyricsOutline == LyricsOutline.Black || lyricsOutline == LyricsOutline.Thememode || lyricsOutline == LyricsOutline.Rainbow)
    val useRainbow = !showThumbnail && (lyricsColor == LyricsColor.FluidRainbow)
    val useStandard = !showThumbnail && !useOutline && !useRainbow && (lyricsColor == LyricsColor.Thememode || lyricsColor == LyricsColor.White || lyricsColor == LyricsColor.Black || lyricsColor == LyricsColor.Accent)

    return LyricsStyleParams(
        isActive, showThumbnail, lightTheme, lyricsColor, lyricsOutline, lyricsAlignment, lyricsHighlight, lyricsSizeAnimate,
        colorPaletteMode, colorPalette, fontSize, highlightColor, offset, customSize, useOutline, useRainbow, useStandard
    )
}

data class LyricsStyleParams(
    val isActive: Boolean,
    val showThumbnail: Boolean,
    val lightTheme: Boolean,
    val lyricsColor: LyricsColor,
    val lyricsOutline: LyricsOutline,
    val lyricsAlignment: LyricsAlignment,
    val lyricsHighlight: LyricsHighlight,
    val lyricsSizeAnimate: Boolean,
    val colorPaletteMode: ColorPaletteMode,
    val colorPalette: ColorPalette,
    val fontSize: LyricsFontSize,
    val highlightColor: Color,
    val offset: Float,
    val customSize: Float,
    val useOutline: Boolean,
    val useRainbow: Boolean,
    val useStandard: Boolean
)


@Composable
private fun getThumbnailTextStyle(params: LyricsStyleParams, isActive: Boolean): TextStyle {
    val color = if (params.isActive) PureBlackColorPalette.text else PureBlackColorPalette.textDisabled
    return TextStyle(color = color, fontWeight = FontWeight.Medium, fontSize = getFontSize(params.fontSize, params.customSize))
}


fun getOutlineTextStyle(params: LyricsStyleParams, customSize: Float): TextStyle {
    val color = when (params.lyricsOutline) {
        LyricsOutline.White -> Color.White
        LyricsOutline.Black -> Color.Black
        LyricsOutline.Thememode -> if (params.colorPaletteMode == ColorPaletteMode.Light) Color.White else Color.Black
        else -> Color.Transparent
    }
    val width = getStrokeWidth(params.fontSize, params.lyricsOutline, params.isActive, customSize)
    return TextStyle(color = color, fontSize = getFontSize(params.fontSize, customSize), drawStyle = Stroke(width = width, join = StrokeJoin.Round))
}


@Composable
private fun getRainbowBrush(params: LyricsStyleParams, isActive: Boolean): ShaderBrush {
    val colors = if (params.lightTheme) RainbowColors else RainbowColorsdark
    val offset = params.offset
    return remember(offset) {
        object : ShaderBrush() {
            override fun createShader(size: Size): Shader {
                val wo = size.width * offset; val ho = size.height * offset
                return LinearGradientShader(colors = if (params.isActive) colors else RainbowColors2, from = Offset(wo, ho), to = Offset(wo + size.width, ho + size.height), tileMode = TileMode.Mirror)
            }
        }
    }
}


/** Limite di attesa per ogni provider di testi. */
private const val LYRICS_FETCH_TIMEOUT = 15_000L

/**
 * Limite piu' generoso per la AMLL TTML DB: alla prima richiesta il modulo
 * scarica l'indice di piattaforma (JSONL compresso, ~0.5 MB) e poi il file
 * TTML; le richieste successive leggono tutto dalla cache su disco.
 */
private const val LYRICS_AMLL_TIMEOUT = 90_000L

/**
 * Invoca un provider di testi con un limite di attesa: al timeout
 * restituisce null invece di bloccare la catena dei fallback.
 */
private suspend fun <T> withLyricsTimeout(
    timeoutMs: Long = LYRICS_FETCH_TIMEOUT,
    block: suspend () -> T?
): T? =
    try {
        withTimeout(timeoutMs) { block() }
    } catch (_: TimeoutCancellationException) {
        null
    }

/** Recuperi di testi in corso: evita di ripetere lo stesso download. */
private val lyricsFetchInFlight: MutableSet<String> = ConcurrentHashMap.newKeySet()

/**
 * Esiti NEGATIVI per "brano + modalita'" (es. `videoid|word`): quando nessun
 * provider conosce la canzone non ha senso ritentare a ogni ricomposizione del
 * player, del PiP o dell'overlay. Scaduto il TTL si riprova.
 */
private val lyricsNoMatchUntil = ConcurrentHashMap<String, Long>()
private const val LYRICS_NO_MATCH_TTL_MS = 10 * 60_000L

/**
 * Istante di inizio del tentativo in corso per la stessa chiave: se la UI
 * richiede di nuovo i testi mentre la catena e' gia' in volo, la nuova
 * richiesta esce subito (un solo giro di provider per volta).
 */
private val lyricsAttemptStartedAt = ConcurrentHashMap<String, Long>()
private const val LYRICS_ATTEMPT_STALE_MS = 3 * 60_000L

/** Chiave della richiesta: identifica brano + tipo di testo cercato. */
private fun lyricsAttemptKey(
    mediaId: String,
    isShowingSynchronizedLyrics: Boolean,
    isShowingSynchronizedWordByWordLyrics: Boolean
): String = buildString {
    append(mediaId)
    append('|')
    append(
        when {
            isShowingSynchronizedLyrics && isShowingSynchronizedWordByWordLyrics -> "word"
            isShowingSynchronizedLyrics -> "line"
            else -> "plain"
        }
    )
}

/** Ricorda che per questa chiave non esiste alcun testo (evita retry infiniti). */
private fun markLyricsNoMatch(attemptKey: String) {
    val now = System.currentTimeMillis()
    lyricsNoMatchUntil[attemptKey] = now + LYRICS_NO_MATCH_TTL_MS
    lyricsAttemptStartedAt.remove(attemptKey)
    // manutenzione opportunistica: niente timer in background
    if (lyricsNoMatchUntil.size > 128) {
        lyricsNoMatchUntil.entries.removeAll { it.value <= now }
        lyricsAttemptStartedAt.entries.removeAll { now - it.value > LYRICS_ATTEMPT_STALE_MS }
    }
}

/**
 * Esegue il recupero in uno scope applicativo: prosegue anche se la UI
 * esce dalla composizione e le richieste gia' in corso non vengono
 * duplicate.
 */
internal fun launchLyricsFetch(key: String, fetch: suspend () -> Unit) {
    if (!lyricsFetchInFlight.add(key)) return
    Dependencies.application.appScopeIO.launch {
        try {
            fetch()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e("launchLyricsFetch error ${e.stackTraceToString()}")
        } finally {
            lyricsFetchInFlight.remove(key)
        }
    }
}

@OptIn(ExperimentalSerializationApi::class)
suspend fun fetchLyricsIfNeeded(
    mediaId: String, artistName: String, title: String, currentLyrics: Lyrics?,
    isShowingSynchronizedWordByWordLyrics: Boolean, isShowingSynchronizedLyrics: Boolean,
    mediaMetadata: MediaMetadata, durationProvider: () -> Long, playerEnableLyricsPopupMessage: Boolean,
    context: Context,
    onCheckedLrc: (Boolean) -> Unit,
    onCheckedKugou: (Boolean) -> Unit,
    onCheckedInnertube: (Boolean) -> Unit,
    onCheckedSimpLrc: (Boolean) -> Unit,
    onError: (Boolean) -> Unit
) {
    withContext(Dispatchers.IO) {
        val attemptKey = lyricsAttemptKey(
            mediaId = mediaId,
            isShowingSynchronizedLyrics = isShowingSynchronizedLyrics,
            isShowingSynchronizedWordByWordLyrics = isShowingSynchronizedWordByWordLyrics
        )
        val now = System.currentTimeMillis()

        // 1) gia' provato senza esito: nessun provider conosce questo brano.
        //    Senza questo controllo la UI (player + PiP + overlay) rilanciava la
        //    catena a ogni ricomposizione: richieste e log senza fine.
        lyricsNoMatchUntil[attemptKey]?.let { expiresAt ->
            if (expiresAt > now) {
                Timber.d(
                    "fetchLyricsIfNeeded: nessun testo per '$attemptKey', non ritento " +
                            "(${(expiresAt - now) / 1000}s)"
                )
                onError(true)
                return@withContext
            }
            lyricsNoMatchUntil.remove(attemptKey)
        }

        // 2) tentativo gia' in corso per lo stesso brano/modalita'
        val startedAt = lyricsAttemptStartedAt[attemptKey]
        if (startedAt != null && now - startedAt < LYRICS_ATTEMPT_STALE_MS) {
            Timber.d("fetchLyricsIfNeeded: tentativo gia' in corso per '$attemptKey'")
            onError(true)
            return@withContext
        }
        lyricsAttemptStartedAt[attemptKey] = now

        var foundAnything = false
        var attempted = false

        //Timber.d("fetchLyricsIfNeeded currentLyrics?.lrcSynced ${currentLyrics?.lrcSynced}")
        if (isShowingSynchronizedLyrics && isShowingSynchronizedWordByWordLyrics && currentLyrics?.lrcSynced == null) {
            attempted = true
            var foundWordByWord = false

            // 1) SimpMusic: rich sync indicizzato per videoId (match esatto).
            //    Sulle tracce locali il videoId non esiste: si passa ad AMLL.
            if (mediaId.startsWith(LOCAL_KEY_PREFIX)) {
                Timber.d("fetchLyricsIfNeeded brano locale: SimpMusic saltato")
            } else {
                runCatching {
                    withLyricsTimeout { SimpMusicClient.lyrics(mediaId) }?.onSuccess { response ->
                        Timber.d("fetchLyricsIfNeeded success ${response.success}")
                        val lyricsData = if (response.success) response.data.firstOrNull() else null
                        if (lyricsData != null && lyricsData.richSyncLyrics.isNotBlank()) {
                            val lyricsToUpdate = Lyrics(
                                songId = mediaId,
                                fixed = lyricsData.plainLyric,
                                synced = lyricsData.syncedLyrics,
                                lrcSynced = lyricsData.richSyncLyrics
                            )

                            Timber.d("fetchLyricsIfNeeded upsert lyricsToUpdate $lyricsToUpdate")
                            Database.upsert(lyricsToUpdate)
                            foundWordByWord = true
                        } else {
                            Timber.d("fetchLyricsIfNeeded SimpMusic senza rich sync")
                        }
                    }?.onFailure { error ->
                        // Il throttling significa che la richiesta NON e' stata
                        // fatta (429 recente o brano in cooldown): caso atteso.
                        if (error is SimpMusicThrottledException)
                            Timber.i("fetchLyricsIfNeeded SimpMusic non disponibile: ${error.message}")
                        else
                            Timber.d("fetchLyricsIfNeeded error $error")
                    }
                }.onFailure { Timber.e("fetchLyricsIfNeeded Simpmusic get error ${it.stackTraceToString()}") }
            }

            // 2) AMLL TTML DB: database comunitario con tempi REALI per parola
            //    (https://github.com/amll-dev/amll-ttml-db). La ricerca e' per
            //    titolo + artista sull'indice di piattaforma, con cache su disco.
            if (!foundWordByWord) {
                Timber.i("fetchLyricsIfNeeded AMLL: cerco title='$title' artist='$artistName'")
                runCatching {
                    withLyricsTimeout(LYRICS_AMLL_TIMEOUT) {
                        AmllTtmlDb.lyrics(
                            title = title,
                            artist = artistName,
                            album = mediaMetadata.albumTitle?.toString()
                        )
                    }?.let { amll ->
                        if (amll.enhancedLrc.isNotBlank()) {
                            Timber.i("fetchLyricsIfNeeded AMLL ${amll.platform}/${amll.id} '${amll.title}' autore=${amll.author}")
                            Database.upsert(
                                Lyrics(
                                    songId = mediaId,
                                    fixed = currentLyrics?.fixed ?: amll.plain,
                                    synced = amll.lrc,
                                    lrcSynced = amll.enhancedLrc
                                )
                            )
                            foundWordByWord = true
                        }
                    }
                }.onFailure { Timber.e("fetchLyricsIfNeeded AMLL error ${it.stackTraceToString()}") }
                if (!foundWordByWord) Timber.i("fetchLyricsIfNeeded AMLL: nessun testo per '$title' - '$artistName'")
            }

            // "checked" significa PROVIDER CONSULTATO, non "ha trovato": e' anche
            // il segnale che spegne il retry automatico della UI.
            onCheckedSimpLrc(true)
            foundAnything = foundWordByWord
            if (foundWordByWord) {
                onError(false)
            } else {
                if (playerEnableLyricsPopupMessage)
                    SmartMessage(
                        "Lyrics Karaoke not available",
                        type = PopupType.Warning,
                        context = context
                    )
                onError(true)
            }

        } else if (isShowingSynchronizedLyrics && !isShowingSynchronizedWordByWordLyrics && currentLyrics?.synced == null) {
            attempted = true
            Timber.d("fetchLyricsIfNeeded inizio ricerca lyrics")
            // Attende la durata al massimo per ~2 secondi, poi prosegue senza filtro
            var duration = withContext(Dispatchers.Main) { durationProvider() }
            var durationAttempts = 0
            while (duration == C.TIME_UNSET && durationAttempts < 20) {
                delay(100); duration = withContext(Dispatchers.Main) { durationProvider() }
                durationAttempts++
            }
            if (duration == C.TIME_UNSET) duration = 0L

            runCatching {
                val lrcLyrics = withLyricsTimeout {
                    LrcLib.lyrics(artist = artistName, title = title, duration = duration.milliseconds, album = mediaMetadata.albumTitle?.toString())
                }?.getOrNull()

                if (lrcLyrics != null && (lrcLyrics.text.isNotEmpty() || lrcLyrics.sentences.isNotEmpty())) {
                    Timber.d("fetchLyricsIfNeeded trovato su lrclib")
                    onError(false)
                    Database.upsert(Lyrics(songId = mediaId, fixed = currentLyrics?.fixed, synced = lrcLyrics.text))
                    foundAnything = true
                } else {
                    Timber.d("fetchLyricsIfNeeded lrclib vuoto o fallito, provo su kugou")
                    foundAnything = fetchFromKugou(
                        mediaMetadata, duration, playerEnableLyricsPopupMessage, context, mediaId,
                        currentLyrics, onError = onError, onCheckedKugou = onCheckedKugou
                    )
                }
            }.onFailure { Timber.e("fetchLyricsIfNeeded get error ${it.stackTraceToString()}") }

            onCheckedLrc(true)

        } else if (!isShowingSynchronizedLyrics && currentLyrics?.fixed == null) {
            attempted = true
            onError(false)
            runCatching {
                withLyricsTimeout { Environment.lyrics(NextBody(videoId = mediaId)) }?.onSuccess { fixedLyrics ->
                    if (!fixedLyrics.isNullOrBlank()) {
                        Database.upsert(Lyrics(songId = mediaId, fixed = fixedLyrics, synced = currentLyrics?.synced))
                        foundAnything = true
                    } else {
                        onError(true)
                    }
                }?.onFailure { onError(true) }
            }.onFailure { Timber.e("fetchLyricsIfNeeded Innertube error ${it.stackTraceToString()}"); onError(true) }
            onCheckedInnertube(true)
        }

        // Tentativo concluso: se nessun provider aveva il testo, la chiave va in
        // "no match" per un po' e la UI non rilancia la catena a ogni ricomposizione.
        lyricsAttemptStartedAt.remove(attemptKey)
        if (attempted && !foundAnything) markLyricsNoMatch(attemptKey)
    }
}

suspend fun fetchFromKugou(
    mediaMetadata: MediaMetadata,
    duration: Long,
    playerEnableLyricsPopupMessage: Boolean,
    context: Context,
    mediaId: String,
    currentLyrics: Lyrics?,
    onError: (Boolean) -> Unit,
    onCheckedKugou: (Boolean) -> Unit
): Boolean {
    var found = false
    runCatching {
        withLyricsTimeout { KuGou.lyrics(artist = mediaMetadata.artist?.toString() ?: "", title = cleanPrefix(mediaMetadata.title?.toString() ?: ""), duration = duration / 1000) }?.onSuccess { lyrics ->
//            if ((it?.value?.isNotEmpty() == true || it?.sentences?.isNotEmpty() == true) && playerEnableLyricsPopupMessage)
//                SmartMessage(context.resources.getString(R.string.info_lyrics_found_on_s).format("KuGou.com"), type = PopupType.Success, context = context)
//            else if (playerEnableLyricsPopupMessage)
//                SmartMessage(context.resources.getString(R.string.info_lyrics_not_found_on_s).format("KuGou.com"), type = PopupType.Error, durationLong = true, context = context)

            val text = lyrics?.value.orEmpty()
            if (text.isNotBlank()) {
                found = true
                onError(false)
                Database.upsert(Lyrics(songId = mediaId, fixed = currentLyrics?.fixed, synced = text))
            } else {
                onError(true)
            }
            onCheckedKugou(true)
        }?.onFailure {
//            if (playerEnableLyricsPopupMessage)
//                SmartMessage(context.resources.getString(R.string.info_lyrics_not_found_on_s).format("KuGou.com"), type = PopupType.Error, durationLong = true, context = context)
            onError(true)
        }
    }.onFailure { Timber.e("Lyrics Kugou error ${it.stackTraceToString()}"); onError(true) }
    onCheckedKugou(true)
    return found
}

fun getFontSize(fontSize: LyricsFontSize, customSize: Float): TextUnit {
    return when (fontSize) {
        LyricsFontSize.Light -> 18.sp  // T ipico Medium/Large, adatta se necessario
        LyricsFontSize.Medium -> 22.sp
        LyricsFontSize.Heavy -> 26.sp
        LyricsFontSize.Large -> 32.sp
        LyricsFontSize.Custom -> customSize.sp
    }
}


fun getStrokeWidth(
    fontSize: LyricsFontSize,
    lyricsOutline: LyricsOutline,
    isActive: Boolean,
    customSize: Float
): Float {
    return when (fontSize) {
        LyricsFontSize.Large -> if (lyricsOutline == LyricsOutline.White) 6.0f
        else if (lyricsOutline == LyricsOutline.Black) 10.0f
        else 0f
        LyricsFontSize.Heavy -> if (lyricsOutline == LyricsOutline.White) 3f
        else if (lyricsOutline == LyricsOutline.Black) 7f
        else 0f
        LyricsFontSize.Medium -> if (lyricsOutline == LyricsOutline.White) 2f
        else if (lyricsOutline == LyricsOutline.Black) 6f
        else 0f
        LyricsFontSize.Light -> if (lyricsOutline == LyricsOutline.White) 1.3f
        else if (lyricsOutline == LyricsOutline.Black) 5.3f
        else 0f
        LyricsFontSize.Custom -> if (lyricsOutline == LyricsOutline.White) (customSize / 5.6f)
        else if (lyricsOutline == LyricsOutline.Black) (customSize / 3.4f)
        else 0f
    }
}

/**
 * Restituisce l'allineamento generico per il Modifier.align().
 * Nota: Modifier.align usa Alignment (es. Alignment.Center), non Alignment.Horizontal.
 */
fun getAlignment(lyricsAlignment: LyricsAlignment): Alignment {
    return when (lyricsAlignment) {
        LyricsAlignment.Left -> Alignment.CenterStart
        LyricsAlignment.Right -> Alignment.CenterEnd
        LyricsAlignment.Center -> Alignment.Center
    }
}

/**
 * Esegue il seek del player al timestamp della riga cliccata.
 */
@androidx.annotation.OptIn(UnstableApi::class)
fun seekToLyric(binder: PlayerService.Binder?, sentence: LRCLyricLine) {
    val positionMs = sentence.timeMs
    binder?.hybridPlayer?.seekTo(positionMs)
}


fun getRainbowBrush(lightTheme: Boolean, offset: Float, isActive: Boolean): ShaderBrush {
    val colors = if (lightTheme) RainbowColors else RainbowColorsdark
    val colorsDimmed = RainbowColors2

    val targetColors = if (isActive) colors else colorsDimmed

    return object : ShaderBrush() {
        override fun createShader(size: Size): Shader {
            val widthOffset = size.width * offset
            val heightOffset = size.height * offset
            return LinearGradientShader(
                colors = targetColors,
                from = Offset(widthOffset, heightOffset),
                to = Offset(widthOffset + size.width, heightOffset + size.height),
                tileMode = TileMode.Mirror
            )
        }
    }
}


fun getFixedOutlineTextStyle(params: LyricsStyleParams): TextStyle {
    val color = when (params.lyricsOutline) {
        LyricsOutline.White -> Color.White
        LyricsOutline.Black -> Color.Black
        LyricsOutline.Thememode -> if (params.colorPaletteMode == ColorPaletteMode.Light) Color.White else Color.Black
        else -> Color.Transparent
    }

    val width = getStrokeWidth(params.fontSize, params.lyricsOutline, true, params.customSize)

    return TextStyle(
        textAlign = when(params.lyricsAlignment) {
            LyricsAlignment.Left -> TextAlign.Start
            LyricsAlignment.Right -> TextAlign.End
            else -> TextAlign.Center
        },
        color = color,
        fontSize = getFontSize(params.fontSize, params.customSize),
        drawStyle = Stroke(width = width, join = StrokeJoin.Round)
    )
}


fun getFixedStandardTextStyle(params: LyricsStyleParams): TextStyle {
    val color = when (params.lyricsColor) {
        LyricsColor.White -> Color.White
        LyricsColor.Black -> Color.Black
        LyricsColor.Thememode -> params.colorPalette.text
        LyricsColor.Accent -> params.colorPalette.accent
        else -> params.colorPalette.text
    }
    return TextStyle(
        fontWeight = FontWeight.Medium,
        color = color,
        fontSize = getFontSize(params.fontSize, params.customSize),
        textAlign = when(params.lyricsAlignment) {
            LyricsAlignment.Left -> TextAlign.Start
            LyricsAlignment.Right -> TextAlign.End
            else -> TextAlign.Center
        }
    )
}


fun getStandardTextStyle(params: LyricsStyleParams, isActive: Boolean): TextStyle {
    val color = when (params.lyricsColor) {
        LyricsColor.White -> Color.White
        LyricsColor.Black -> Color.Black
        LyricsColor.Thememode -> params.colorPalette.text
        LyricsColor.Accent -> params.colorPalette.accent
        else -> params.colorPalette.text
    }
    return TextStyle(
        fontWeight = FontWeight.Medium,
        color = color,
        fontSize = getFontSize(params.fontSize, params.customSize),
        textAlign = when(params.lyricsAlignment) {
            LyricsAlignment.Left -> TextAlign.Start
            LyricsAlignment.Right -> TextAlign.End
            else -> TextAlign.Center
        }
    )
}


fun getRainbowTextStyle(params: LyricsStyleParams, offset: Float, isActive: Boolean): TextStyle {
    return TextStyle(
        brush = getRainbowBrush(params.lightTheme, offset, isActive),
        fontSize = getFontSize(params.fontSize, params.customSize),
        fontWeight = FontWeight.Medium,
        drawStyle = Stroke(
            width = getStrokeWidth(params.fontSize, params.lyricsOutline, isActive, params.customSize),
            join = StrokeJoin.Round
        )
    )
}


/**
 * Costruisce il Modifier per una riga di testo sincronizzata.
 * Gestisce padding, allineamento, animazioni, click e highlight.
 */
@Composable
@UnstableApi
fun getRowModifier(
    params: LyricsStyleParams,
    isActive: Boolean,
    index: Int,
    activeIndex: Int,
    alignment: LyricsAlignment,
    sizeAnimate: Boolean,
    clickLyricsText: Boolean,
    binder: PlayerService.Binder?,
    sentence: LRCLyricLine,
    positionProvider: () -> Long,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    applyHighlight: Boolean = false,
    highlightColor: Color = Color.Transparent
): Modifier {
    return modifier
        .padding(vertical = 4.dp, horizontal = 32.dp)
        .applyIf(sizeAnimate) {
            graphicsLayer {
                transformOrigin = when (alignment) {
                    LyricsAlignment.Center -> TransformOrigin(0.5f, 0.5f)
                    LyricsAlignment.Left -> TransformOrigin(0f, 0.5f)
                    LyricsAlignment.Right -> TransformOrigin(1f, 0.5f)
                }
                scaleY = if (isActive) 1.05f else 0.85f
                scaleX = if (isActive) 1.05f else 0.85f
            }
        }
        .graphicsLayer { alpha = if (isActive) 1f else 0.6f }
        .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = if (clickLyricsText) ripple(true) else null,
            onClick = {
                if (clickLyricsText) {
                    seekToLyric(binder, sentence)
                } else {
                    onDismiss()
                }
            }
        )

        .applyIf(applyHighlight && isActive) {
            background(highlightColor, RoundedCornerShape(6.dp))
            fillMaxWidth()
        }
}

fun getFixedRainbowTextStyle(params: LyricsStyleParams, offset: Float): TextStyle {
    return TextStyle(
        brush = getRainbowBrush(params.lightTheme, offset, true),
        fontSize = getFontSize(params.fontSize, 20f),
        fontWeight = FontWeight.Medium,
        textAlign = when(params.lyricsAlignment) {
            LyricsAlignment.Left -> TextAlign.Start
            LyricsAlignment.Right -> TextAlign.End
            else -> TextAlign.Center
        },
        drawStyle = Stroke(
            width = getStrokeWidth(params.fontSize, params.lyricsOutline, true, 20f),
            join = StrokeJoin.Round
        )
    )
}



@Composable
fun LyricRow(
    line: LRCLyricLine,
    isActive: Boolean,
    progressMs: Long,
    style1: TextStyle,
    modifier: Modifier
) {

//    if (isActive)
//        Timber.d("Lyrics LyricRow isActive: $isActive  line $line")

    val isLineStarted = progressMs >= 0

    val annotatedString = buildAnnotatedString {
        line.words.forEachIndexed { index, word ->

            val wordEndTime = word.startTimeInTheLineMs + word.durationMs

            val isWordPassed = isLineStarted && progressMs >= wordEndTime

            val isWordActive = isLineStarted &&
                    (progressMs >= word.startTimeInTheLineMs) &&
                    !isWordPassed

            val style = when {
                isWordActive -> SpanStyle(
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )

                isWordPassed -> SpanStyle(
                    color = Color.Gray.copy(alpha = 0.6f),
                    fontSize = 24.sp
                )

                isActive -> SpanStyle(
                    color = Color.Gray.copy(alpha = 0.5f),
                    fontSize = 24.sp
                )

                else -> SpanStyle(
                    color = Color.DarkGray,
                    fontSize = 20.sp
                )
            }

            withStyle(style) {
                // niente spazio tra due unita' CJK consecutive: i provider
                // parola-per-parola spezzano il giapponese in sillabe
                if (index > 0 &&
                    needsSpaceBetweenWords(line.words[index - 1].text, word.text)
                ) append(" ")
                append(word.text)
            }
        }
    }

    Text(
        text = annotatedString,
        style = style1,
        modifier = modifier
    )
}


/*@Composable
fun SelectLyricFromTrack(
    tracks: List<Track>,
    mediaId: String,
    lyrics: Lyrics?
) {
    val menuState = LocalMenuState.current

    menuState.display {
        Menu {
            MenuEntry(
                icon = R.drawable.chevron_back,
                text = stringResource(R.string.cancel),
                onClick = { menuState.hide() }
            )
            tracks.forEach {
                MenuEntry(
                    icon = R.drawable.text,
                    text = "${it.artistName} - ${it.trackName}",
                    secondaryText = "(${stringResource(R.string.sort_duration)} ${
                        it.duration.seconds.toComponents { minutes, seconds, _ ->
                            "$minutes:${seconds.toString().padStart(2, '0')}"
                        }
                    } ${stringResource(R.string.id)} ${it.id}) ",
                    onClick = {
                        menuState.hide()
                        Database.asyncTransaction {
                            upsert(
                                Lyrics(
                                    songId = mediaId,
                                    fixed = lyrics?.fixed,
                                    synced = it.syncedLyrics.orEmpty()
                                )
                            )
                        }
                    }
                )
            }
            MenuEntry(
                icon = R.drawable.chevron_back,
                text = stringResource(R.string.cancel),
                onClick = { menuState.hide() }
            )
        }
    }
}*/