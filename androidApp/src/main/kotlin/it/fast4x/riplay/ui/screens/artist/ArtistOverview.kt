package it.fast4x.riplay.ui.screens.artist

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import coil.compose.AsyncImage
import it.fast4x.environment.Environment
import it.fast4x.environment.EnvironmentExt
import it.fast4x.environment.models.BrowseEndpoint
import it.fast4x.environment.requests.ArtistPage
import it.fast4x.environment.utils.ArtistDiscographyType
import it.fast4x.environment.utils.completed
import it.fast4x.riplay.ui.components.tv.tvFocusRing
import it.fast4x.riplay.ui.components.tv.LocalIsTv
import androidx.compose.ui.focus.FocusRequester
import kotlinx.coroutines.delay
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.LocalPlayerAwareWindowInsets
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.LocalSelectedQueue
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.commonutils.toThumbnail
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.enums.UiType
import it.fast4x.riplay.extensions.fastshare.FastShare
import it.fast4x.riplay.data.models.Album
import it.fast4x.riplay.data.models.Artist
import it.fast4x.riplay.data.models.ArtistDiscography
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.data.models.defaultQueue
import it.fast4x.riplay.enums.QrType
import it.fast4x.riplay.extensions.appviewmodel.rememberIsNetworkConnected
import it.fast4x.riplay.extensions.qrcodeanalyzer.GenerateQrButton
import it.fast4x.riplay.extensions.zoundhub.ZoundHubSpotifyResolverDialog
import it.fast4x.riplay.extensions.zoundhub.openZoundHubArtistSuggestion
import it.fast4x.riplay.extensions.musicbrainz.MBMetadataHelper
import it.fast4x.riplay.extensions.musicbrainz.MusicBrainz
import it.fast4x.riplay.extensions.musicbrainz.repository.ArtistRepository
import it.fast4x.riplay.services.playback.MediaLibraryServiceCallback
import it.fast4x.riplay.utils.thumbnailShape
import it.fast4x.riplay.utils.typography
import it.fast4x.riplay.ui.components.CustomModalBottomSheet
import it.fast4x.riplay.ui.components.LocalGlobalSheetState
import it.fast4x.riplay.ui.components.SwipeablePlaylistItem
import it.fast4x.riplay.ui.components.themed.AutoResizeText
import it.fast4x.riplay.ui.components.themed.Menu
import it.fast4x.riplay.ui.components.themed.MenuEntry
import it.fast4x.riplay.ui.components.themed.FontSizeRange
import it.fast4x.riplay.ui.components.themed.HeaderIconButton
import it.fast4x.riplay.ui.components.themed.MultiFloatingActionsContainer
import it.fast4x.riplay.ui.components.themed.NonQueuedMediaItemMenu
import it.fast4x.riplay.ui.components.themed.SecondaryTextButton
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.components.themed.Title
import it.fast4x.riplay.ui.components.themed.Title2Actions
import it.fast4x.riplay.ui.items.AlbumItem
import it.fast4x.riplay.ui.items.ArtistItem
import it.fast4x.riplay.ui.items.PlaylistItem
import it.fast4x.riplay.ui.items.SongItem
import it.fast4x.riplay.ui.items.VideoItem
import it.fast4x.riplay.ui.screens.settings.isYtSyncEnabled
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.px
import it.fast4x.riplay.utils.addNext
import it.fast4x.riplay.ui.styling.align
import it.fast4x.riplay.utils.asMediaItem
import it.fast4x.riplay.utils.applyIf
import it.fast4x.riplay.utils.enqueue
import it.fast4x.riplay.utils.fadingEdge
import it.fast4x.riplay.utils.isLandscape
import it.fast4x.riplay.ui.styling.secondary
import it.fast4x.riplay.ui.styling.semiBold
import it.fast4x.riplay.ui.components.themed.ExternalLinksSection
import it.fast4x.riplay.ui.components.themed.FastPlayActionsBar
import it.fast4x.riplay.ui.components.themed.InfoBar
import it.fast4x.riplay.ui.components.themed.KeywordChips
import it.fast4x.riplay.ui.components.themed.LayoutWithAdaptiveThumbnail
import it.fast4x.riplay.extensions.smoothloader.LoaderScreen
import it.fast4x.riplay.ui.components.themed.RatingBar
import it.fast4x.riplay.ui.components.themed.rememberZoundHubMatch
import it.fast4x.riplay.ui.components.themed.ZoundHubArtistSection
import it.fast4x.riplay.utils.asAlbum
import it.fast4x.riplay.utils.cleanWikipediaText
import it.fast4x.riplay.utils.forcePlay
import it.fast4x.riplay.utils.forcePlayFromBeginning
import it.fast4x.riplay.utils.isPrimaryAction
import it.fast4x.riplay.utils.YouTubeSyncQueue
import it.fast4x.riplay.utils.insertOrUpdateBlacklist
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import timber.log.Timber
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

@ExperimentalSerializationApi
@OptIn(ExperimentalMaterial3Api::class)
@ExperimentalTextApi
@SuppressLint("SuspiciousIndentation")
@UnstableApi
@ExperimentalFoundationApi
@ExperimentalAnimationApi
@Composable
fun ArtistOverview(
    navController: NavController,
    browseId: String?,
    disableScrollingText: Boolean,
    onNavigateTo: () -> Unit
) {

    if (browseId == null) return

    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val binder = LocalPlayerServiceBinder.current
    val windowInsets = LocalPlayerAwareWindowInsets.current
    val selectedQueue = LocalSelectedQueue.current

    val songThumbnailSizeDp = Dimensions.thumbnails.song
    val songThumbnailSizePx = songThumbnailSizeDp.px
    val albumThumbnailSizeDp = 108.dp
    val albumThumbnailSizePx = albumThumbnailSizeDp.px
    val artistThumbnailSizeDp = 92.dp
    val artistThumbnailSizePx = artistThumbnailSizeDp.px
    val playlistThumbnailSizeDp = 108.dp
    val playlistThumbnailSizePx = playlistThumbnailSizeDp.px

    val endPaddingValues = windowInsets.only(WindowInsetsSides.End).asPaddingValues()

    //val thumbnailRoundness by rememberPreference(THUMBNAIL_ROUNDNESS.key, ThumbnailRoundness.Light)
    val thumbnailRoundness = appearanceSettings.thumbnailRoundness

    val context = LocalContext.current

    val artist by Database.artist(browseId)
        .collectAsState(initial = null)

    var artistPage by remember { mutableStateOf<ArtistPage?>(null) }

    var itemsBrowseId by remember { mutableStateOf("") }
    var itemsParams by remember { mutableStateOf("") }
    var itemsSectionName by remember { mutableStateOf("") }
    var showArtistItems by rememberSaveable { mutableStateOf(false) }
    var songsBrowseId by remember { mutableStateOf("") }
    var songsParams by remember { mutableStateOf("") }

    var showArtistSongsInLibrary by rememberSaveable { mutableStateOf(false) }

    val hapticFeedback = LocalHapticFeedback.current
    val parentalControlEnabled = appSettings.parentalControlEnabled
    val menuState = LocalGlobalSheetState.current

    var readMore by remember { mutableStateOf(false) }

    var showFastShare by remember { mutableStateOf(false) }

    // ZoundHub: dialog di risoluzione Spotify ID (suggestion artista)
    var showSpotifyResolverDialog by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()

    // ── TV: focus iniziale sull'azione principale (Play) ─────────
    // Come per l'album: il D-pad parte dai controlli Play/Shuffle
    // nell'header della pagina artista.
    val isTv = LocalIsTv.current
    val playActionsFocusRequester = remember { FocusRequester() }
    LaunchedEffect(isTv, artistPage != null) {
        if (!isTv || artistPage == null) return@LaunchedEffect
        awaitFrame()
        repeat(10) {
            if (runCatching { playActionsFocusRequester.requestFocus() }.isSuccess)
                return@LaunchedEffect
            delay(100.milliseconds)
        }
    }

    LoaderScreen(show = artistPage == null)

    // ZoundHub: risoluzione dell'Spotify ID mancante prima della
    // suggestion (Wikidata automatica o ricerca manuale Spotify).
    // FUORI dalla LazyColumn: i Dialog vanno in scope composable puro.
    if (showSpotifyResolverDialog) {
        ZoundHubSpotifyResolverDialog(
            artistName = artist?.name ?: artistPage?.artist?.info?.name.orEmpty(),
            onDismiss = { showSpotifyResolverDialog = false },
            onResolved = { spotifyId, _ ->
                // persiste la scelta utente: la prossima apertura
                // della pagina apre la suggestion in direct mode
                coroutineScope.launch(Dispatchers.IO) {
                    artist?.let { Database.update(it.copy(spotifyId = spotifyId)) }
                }
                SmartMessage(
                    context.resources.getString(R.string.zoundhub_resolver_saved),
                    context = context
                )
                openZoundHubArtistSuggestion(
                    context,
                    artist,
                    artistPage?.artist?.info?.name,
                    spotifyIdOverride = spotifyId
                )
            }
        )
    }

    LaunchedEffect(browseId) {
        if (artistPage == null) {
            launch(Dispatchers.IO) {
                EnvironmentExt.getArtistPage(browseId = browseId)
                    .onSuccess { currentArtistPage ->
                        artistPage = currentArtistPage
                        val artist = Artist(
                            id = browseId,
                            youtubeChannelId = browseId,
                            name = currentArtistPage.artist.info?.name,
                            thumbnailUrl = currentArtistPage.artist.thumbnail?.url,
                            timestamp = System.currentTimeMillis(),
                            bookmarkedAt = artist?.bookmarkedAt,
                            isYoutubeArtist = artist?.isYoutubeArtist == true,
                            genres = artist?.genres,
                            artistType = artist?.artistType,
                            countryCode = artist?.countryCode,
                            beginYear = artist?.beginYear,
                            tags = artist?.tags,
                            rating = artist?.rating,
                            ratingVotes = artist?.ratingVotes,
                            wikipediaUrl = artist?.wikipediaUrl,
                            description = artist?.description,
                            disambiguation = artist?.disambiguation,
                            wikipediaBio = artist?.wikipediaBio,
                            links = artist?.links,
                            mbId = artist?.mbId,
                        )
                        val savedId = ArtistRepository().upsertSmart(artist)
                        if (savedId != browseId) {
                            // Il merge "smart" (per mbId/nome) può salvare l'artista
                            // su un id diverso. La pagina è però indicizzata per
                            // browseId: garantiamo anche questa riga (ereditando lo
                            // stato locale) così follow e preferiti funzionano.
                            val merged = Database.artistDao().getById(savedId)
                            Database.artistDao().upsert(
                                artist.copy(
                                    bookmarkedAt = merged?.bookmarkedAt,
                                    isYoutubeArtist = merged?.isYoutubeArtist == true
                                )
                            )
                        }
                        /*
                        Database.upsert(
                            Artist(
                                id = browseId,
                                youtubeChannelId = browseId,
                                name = currentArtistPage.artist.info?.name,
                                thumbnailUrl = currentArtistPage.artist.thumbnail?.url,
                                timestamp = System.currentTimeMillis(),
                                bookmarkedAt = artist?.bookmarkedAt,
                                isYoutubeArtist = artist?.isYoutubeArtist == true,
                                genres = artist?.genres,
                                artistType = artist?.artistType,
                                countryCode = artist?.countryCode,
                                beginYear = artist?.beginYear,
                                tags = artist?.tags,
                                rating = artist?.rating,
                                ratingVotes = artist?.ratingVotes,
                                wikipediaUrl = artist?.wikipediaUrl,
                                description = artist?.description,
                                disambiguation = artist?.disambiguation,
                                wikipediaBio = artist?.wikipediaBio,
                                links = artist?.links,
                                mbId = artist?.mbId,
                            )
                        )

                         */
                    }
            }.invokeOnCompletion {
                launch(Dispatchers.IO) {
                    val mbclient = MusicBrainz()
                    val mdHelper = MBMetadataHelper(mbclient)
                    mdHelper.onArtistViewed(browseId)
                }
            }
        }




    }

    var updateDiscografyIfBookmarked by remember { mutableStateOf(false) }

    LaunchedEffect(updateDiscografyIfBookmarked) {
        if (updateDiscografyIfBookmarked) {
            val onlineAlbumsDiscography = EnvironmentExt.getArtistDiscography(browseId).getOrNull()
            Timber.d("ArtistOverview onlineAlbumsDiscography: $onlineAlbumsDiscography")

            val onlineSinglesDiscography = EnvironmentExt.getArtistDiscography(browseId,
                ArtistDiscographyType.Single).getOrNull()
            Timber.d("ArtistOverview onlineSinglesDiscography: $onlineSinglesDiscography")
            if (onlineAlbumsDiscography == null && onlineSinglesDiscography == null) {
                return@LaunchedEffect
            }
            val albums = onlineAlbumsDiscography?.items?.filterIsInstance<Environment.AlbumItem>()?.map { it.asAlbum } ?: emptyList()
            val singles = onlineSinglesDiscography?.items?.filterIsInstance<Environment.AlbumItem>()?.map { it.asAlbum } ?: emptyList()

            if (albums.isEmpty() && singles.isEmpty()) return@LaunchedEffect

            Timber.d("ArtistOverview save to database albums $albums singles $singles")

            withContext(Dispatchers.IO) {
                Database.insert(ArtistDiscography(browseId, albums, singles))
            }

            updateDiscografyIfBookmarked = false
        }
    }

    FastShare(
        showFastShare,
        onDismissRequest = { showFastShare = false},
        content = artist ?: return
    )

    val isNetworkConnected = rememberIsNetworkConnected()

    LayoutWithAdaptiveThumbnail(
        thumbnailLandscapeContent = {
            Box(
                modifier = Modifier
                    .fillMaxWidth(.4f)
                    .aspectRatio(1f)
            ) {
                AsyncImage(
                    model = artistPage?.artist?.thumbnail?.url?.toThumbnail(1200),
                    contentDescription = "loading...",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center)
                        .fadingEdge(
                            top = WindowInsets.systemBars
                                .asPaddingValues()
                                .calculateTopPadding() + Dimensions.fadeSpacingTop,
                            bottom = Dimensions.fadeSpacingBottom
                        )
                )
                if (artist?.isYoutubeArtist == true) {
                    Image(
                        painter = painterResource(R.drawable.internet),
                        colorFilter = ColorFilter.tint(
                            Color.Red.copy(0.75f).compositeOver(Color.White)
                        ),
                        modifier = Modifier
                            .size(40.dp)
                            .padding(all = 5.dp)
                            .offset(10.dp, 10.dp),
                        contentDescription = "Background Image",
                        contentScale = ContentScale.Fit
                    )
                }
            }


        }
    ) {
        Box(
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
        ) {

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
            ) {

                item {
                    val modifierArt = Modifier.fillMaxWidth()

                    Box(
                        modifier = modifierArt
                    ) {

                        if (!isLandscape)
                            Box {
                                AsyncImage(
                                    model = artistPage?.artist?.thumbnail?.url?.toThumbnail(1200),
                                    contentDescription = "loading...",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.Center)
                                        .fadingEdge(
                                            top = WindowInsets.systemBars
                                                .asPaddingValues()
                                                .calculateTopPadding() + Dimensions.fadeSpacingTop,
                                            bottom = Dimensions.fadeSpacingBottom
                                        )
                                )
                                if (artist?.isYoutubeArtist == true) {
                                    Image(
                                        painter = painterResource(R.drawable.internet),
                                        colorFilter = ColorFilter.tint(
                                            Color.Red.copy(0.75f).compositeOver(Color.White)
                                        ),
                                        modifier = Modifier
                                            .size(40.dp)
                                            .padding(all = 5.dp)
                                            .offset(10.dp, 10.dp),
                                        contentDescription = "Background Image",
                                        contentScale = ContentScale.Fit
                                    )
                                }
                            }

                        AutoResizeText(
                            text = artistPage?.artist?.info?.name ?: "",
                            style = typography().l.semiBold,
                            fontSizeRange = FontSizeRange(32.sp, 38.sp),
                            fontWeight = typography().l.semiBold.fontWeight,
                            fontFamily = typography().l.semiBold.fontFamily,
                            color = typography().l.semiBold.color,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 30.dp)
                                .applyIf(!disableScrollingText) {
                                    basicMarquee(
                                        iterations = Int.MAX_VALUE
                                    )
                                }

                        )

                        GenerateQrButton(
                            Modifier.align(Alignment.TopCenter)
                                .padding(top = 5.dp),
                            QrType.artist, browseId
                        )

                        HeaderIconButton(
                            icon = R.drawable.share_social,
                            color = colorPalette().text,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 5.dp, end = 5.dp),
                            onClick = {
                                showFastShare = true
                            }
                        )

                        FastPlayActionsBar(
                            playButtonFocusRequester = playActionsFocusRequester,
                            modifier = Modifier
                                .fillMaxWidth(.5f)
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 50.dp),
                            onPlayNowClick = {
                                CoroutineScope(Dispatchers.IO).launch {
                                    artistPage?.sections?.firstOrNull { sec -> sec.items.firstOrNull() is Environment.SongItem }
                                        .let {
                                            songsBrowseId = it?.moreEndpoint?.browseId.toString()
                                            songsParams = it?.moreEndpoint?.params.toString()
                                        }
                                    if (songsBrowseId.isNotEmpty())
                                        EnvironmentExt.getArtistItemsPage(
                                            BrowseEndpoint(
                                                browseId = songsBrowseId,
                                                params = songsParams
                                            )
                                        ).completed().getOrNull()
                                            ?.items
                                            ?.map { it as Environment.SongItem }
                                            ?.map { it.asMediaItem }
                                            .let {
                                                if (it != null)
                                                    withContext(Dispatchers.Main) {
                                                        binder?.hybridPlayer?.forcePlayFromBeginning(it)
                                                    }
                                            }
                                }
                            },
                            onShufflePlayClick = {
                                CoroutineScope(Dispatchers.IO).launch {
                                    artistPage?.sections?.firstOrNull { sec -> sec.items.firstOrNull() is Environment.SongItem }
                                        .let {
                                            songsBrowseId = it?.moreEndpoint?.browseId.toString()
                                            songsParams = it?.moreEndpoint?.params.toString()
                                        }
                                    if (songsBrowseId.isNotEmpty())
                                        EnvironmentExt.getArtistItemsPage(
                                            BrowseEndpoint(
                                                browseId = songsBrowseId,
                                                params = songsParams
                                            )
                                        ).completed().getOrNull()
                                            ?.items
                                            ?.map { it as Environment.SongItem }
                                            ?.map { it.asMediaItem }
                                            .let {
                                                if (it != null)
                                                    withContext(Dispatchers.Main) {
                                                        binder?.hybridPlayer?.forcePlayFromBeginning(it.shuffled())
                                                    }
                                            }
                                }
                            }
                        )

                    }

                    artistPage?.subscribers?.let {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                        ) {
                            BasicText(
                                text = String.format(
                                    stringResource(R.string.artist_subscribers),
                                    it
                                ),
                                style = typography().xs.semiBold,
                                maxLines = 1
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(top = 10.dp, bottom = 8.dp)
                            .fillMaxWidth()
                    ) {
                        SecondaryTextButton(
                            text = if (artist?.bookmarkedAt == null) stringResource(R.string.follow) else stringResource(
                                R.string.following
                            ),
                            onClick = {
                                val channelId = artistPage?.artist?.channelId
                                    ?: artist?.youtubeChannelId
                                    ?: browseId
                                // Se la riga locale non esiste (es. artista non ancora
                                // in DB o salvato dal merge su un id diverso), la
                                // creiamo dai dati della pagina: follow non deve
                                // essere un no-op.
                                val localArtist = artist ?: Artist(
                                    id = browseId,
                                    youtubeChannelId = channelId,
                                    name = artistPage?.artist?.info?.name,
                                    thumbnailUrl = artistPage?.artist?.thumbnail?.url,
                                    timestamp = System.currentTimeMillis()
                                )

                                val follow = localArtist.bookmarkedAt == null
                                val bookmarkedAt =
                                    if (follow) System.currentTimeMillis() else null

                                // Aggiornamento locale immediato: la UI riflette
                                // subito la scelta anche se offline.
                                coroutineScope.launch(Dispatchers.Main) {
                                    withContext(Dispatchers.IO) {
                                        Database.artistDao().upsert(
                                            localArtist.copy(
                                                bookmarkedAt = bookmarkedAt,
                                                isYoutubeArtist =
                                                    if (isYtSyncEnabled()) follow
                                                    else localArtist.isYoutubeArtist
                                            )
                                        )
                                    }


                                    binder?.notifyAndroidAutoChildrenChanged(
                                        MediaLibraryServiceCallback.MediaId.ARTISTS_IN_LIBRARY
                                    )
                                    binder?.notifyAndroidAutoChildrenChanged(
                                        MediaLibraryServiceCallback.MediaId.ARTISTS_ONDEVICE
                                    )
                                    binder?.notifyAndroidAutoChildrenChanged(
                                        MediaLibraryServiceCallback.MediaId.ARTISTS_FAVORITES
                                    )

                                }

                                if (bookmarkedAt != null) // Aggiorna discografia
                                    updateDiscografyIfBookmarked = true

                                if (isYtSyncEnabled()) {
                                    if (channelId != null) {
                                        CoroutineScope(Dispatchers.IO).launch {
                                            val queued = if (!isNetworkConnected) {
                                                YouTubeSyncQueue.enqueueFollowArtist(channelId, follow)
                                                true
                                            } else {
                                                val result = if (follow)
                                                    EnvironmentExt.subscribeChannel(channelId)
                                                else
                                                    EnvironmentExt.unsubscribeChannel(channelId)

                                                if (result.isFailure) {
                                                    YouTubeSyncQueue.enqueueFollowArtist(channelId, follow)
                                                    true
                                                } else {
                                                    YouTubeSyncQueue.clearPendingArtist(channelId)
                                                    false
                                                }
                                            }

                                            if (queued) SmartMessage(
                                                context.resources.getString(R.string.sync_queued_offline),
                                                context = context
                                            )
                                        }
                                    }
                                }

                            },
                            alternative = artist?.bookmarkedAt == null,
                            modifier = Modifier.isPrimaryAction()
                        )

                        artistPage?.shuffleEndpoint?.let { endpoint ->
                            HeaderIconButton(
                                modifier = Modifier.padding(end = 5.dp),
                                icon = R.drawable.shuffle,
                                enabled = true,
                                color = colorPalette().text,
                                onClick = {
                                    binder?.stopRadio()
                                    binder?.playRadio(endpoint)
                                },
                                onLongClick = {
                                    SmartMessage(
                                        context.resources.getString(R.string.info_shuffle),
                                        context = context
                                    )
                                },
                            )
                        }

                        artistPage?.radioEndpoint?.let { endpoint ->
                            HeaderIconButton(
                                icon = R.drawable.radio,
                                enabled = true,
                                color = colorPalette().text,
                                onClick = {
                                    binder?.stopRadio()
                                    binder?.playRadio(endpoint)
                                },
                                onLongClick = {
                                    SmartMessage(
                                        context.resources.getString(R.string.info_start_radio),
                                        context = context
                                    )
                                },

                            )
                        }

                        // Menu dell'artista: da qui si può aggiungere l'artista
                        // online alla blacklist (l'entità è già persistita sopra).
                        artist?.let { currentArtist ->
                            HeaderIconButton(
                                icon = R.drawable.ellipsis_horizontal,
                                color = colorPalette().text,
                                onClick = {
                                    menuState.display {
                                        val artistThumbnailSizeDp = Dimensions.thumbnails.song + 20.dp
                                        Menu {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(end = 12.dp)
                                            ) {
                                                ArtistItem(
                                                    artist = currentArtist,
                                                    thumbnailSizePx = artistThumbnailSizeDp.px,
                                                    thumbnailSizeDp = artistThumbnailSizeDp,
                                                    disableScrollingText = disableScrollingText,
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            MenuEntry(
                                                icon = R.drawable.alert_circle,
                                                text = stringResource(R.string.add_to_blacklist),
                                                onClick = {
                                                    menuState.hide()
                                                    insertOrUpdateBlacklist(currentArtist)
                                                }
                                            )
                                        }
                                    }
                                },
                                onLongClick = {
                                    SmartMessage(
                                        context.resources.getString(R.string.add_to_blacklist),
                                        context = context
                                    )
                                }
                            )
                        }

                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .background(colorPalette().background1.copy(alpha = 0.7f))
                    ) {
                        Title(
                            title = stringResource(R.string.title_info_and_community),
                            icon = if (readMore) R.drawable.chevron_up else R.drawable.chevron_down,
                            onClick = {
                                readMore = !readMore
                            },
                        )
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                        ) {
                            // ZoundHub: match AI per questo artista (catalogo locale,
                            // badge visibile anche nelle righe di liste e player)
                            val zoundHubMatch = rememberZoundHubMatch(
                                artistPage?.artist?.info?.name ?: artist?.name
                            )

                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .padding(bottom = 8.dp)
                                    .fillMaxWidth()
                                    .tvFocusRing(focusedScale = 1f)
                                    .clickable {
                                        readMore = !readMore
                                    }
                            ) {
                                RatingBar(artist?.rating, 0)
                                if (artist?.rating != null)
                                    Spacer(modifier = Modifier.padding(horizontal = 20.dp))

                                if ((artist?.beginYear ?: 0) > 0)
                                    InfoBar(artist?.beginYear.toString(), artist?.countryCode)
                            }

                            AnimatedVisibility(readMore && artist?.keywords?.isNotEmpty() == true) {
                                artist?.keywords?.let { keywords ->
                                    Column(
                                        modifier = Modifier
                                            .padding(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.title_keywords),
                                            color = colorPalette().text,
                                            style =  typography().xs.semiBold,
                                        )

                                        KeywordChips(keywords)
                                    }
                                }
                            }

                            AnimatedVisibility(readMore && artist?.links?.isNotEmpty() == true) {
                                Column(
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.title_external_links),
                                        color = colorPalette().text,
                                        style = typography().xs.semiBold,
                                    )
                                    ExternalLinksSection(artist?.links)
                                }
                            }

                            val artistBio = (artist?.wikipediaBio ?: artistPage?.description)?.cleanWikipediaText()
                            AnimatedVisibility(readMore && artistBio?.isNotEmpty() == true) {
                                Column(
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.title_bio),
                                        color = colorPalette().text,
                                        style = typography().xs.semiBold,
                                    )
                                    artistBio?.let { description ->
                                        Row(
                                            modifier = Modifier
                                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                        ) {

                                            BasicText(
                                                text = "“",
                                                style = typography().xxs.semiBold,
                                                modifier = Modifier
                                                    .offset(y = (-8).dp)
                                                    .align(Alignment.Top)
                                            )

                                            BasicText(
                                                text = description,
                                                style = typography().xxs.secondary.align(TextAlign.Justify),
                                                modifier = Modifier
                                                    .padding(horizontal = 8.dp)
                                                    .weight(1f)
                                            )
                                            BasicText(
                                                text = "„",
                                                style = typography().xxs.semiBold,
                                                modifier = Modifier
                                                    .offset(y = 4.dp)
                                                    .align(Alignment.Bottom)
                                            )

                                        }
                                    }
                                }
                            }

                            // ZoundHub: dettagli del segnale AI dell'artista
                            AnimatedVisibility(readMore && zoundHubMatch != null) {
                                zoundHubMatch?.let {
                                    ZoundHubArtistSection(match = it)
                                }
                            }

                            // ZoundHub: "Suggerisci artista" — apre il form GitHub
                            // issue pre-compilato del repo xoundbyte/zoundhub per
                            // proporre l'artista al catalogo. L'URL Spotify arriva
                            // dal resolver MusicBrainz quando disponibile (Ponte
                            // ZoundHub); se assente parte il dialog di risoluzione
                            // (Wikidata automatica + ricerca manuale nel browser con
                            // incolla-URL), e l'ID confermato viene salvato nel db.
                            AnimatedVisibility(visible = readMore && zoundHubMatch == null) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .padding(top = 8.dp)
                                        .fillMaxWidth()
                                ) {
                                    SecondaryTextButton(
                                        text = stringResource(R.string.zoundhub_suggest_artist),
                                        onClick = {
                                            val knownSpotifyId = artist?.spotifyId
                                            if (knownSpotifyId != null) {
                                                SmartMessage(
                                                    context.resources.getString(R.string.zoundhub_suggest_artist_opening),
                                                    context = context
                                                )
                                                openZoundHubArtistSuggestion(
                                                    context,
                                                    artist,
                                                    artistPage?.artist?.info?.name
                                                )
                                            } else {
                                                showSpotifyResolverDialog = true
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                /* todo implement music graph
                item {
                    Title(
                        title = "MusicBrainz Insights",
                        onClick = {
                            menuState.display {
                                ArtistInsightsScreen(
                                    browseId,
                                    onArtistClick = { navController.navigate("${NavRoutes.artist.name}/$it") },
                                    onAlbumClick = {}
                                ) { menuState.hide() }
                            }
                            //navController.navigate(route = "${NavRoutes.artistInsights.name}/$browseId")
                        },
                    )
                }
                 */

                item {
                    Title(
                        title = stringResource(R.string.library),
                        onClick = {
                            showArtistSongsInLibrary = true
                        },
                    )
                }


                artistPage?.sections?.forEach() { it ->
                    //println("ArtistOverviewModern title: ${it.title} browseId: ${it.moreEndpoint?.browseId} params: ${it.moreEndpoint?.params}")
                    item {
                        if (it.items.firstOrNull() is Environment.SongItem) {
                            Title(
                                title = it.title,
                                enableClick = it.moreEndpoint?.browseId != null,
                                onClick = {
                                    //println("ArtistOverviewModern onClick: browseId: ${it.moreEndpoint?.browseId} params: ${it.moreEndpoint?.params}")
                                    if (it.moreEndpoint?.browseId != null) {
                                        itemsBrowseId = it.moreEndpoint?.browseId.toString()
                                        itemsParams = it.moreEndpoint?.params.toString()
                                        itemsSectionName = it.title
                                        showArtistItems = true
                                    }

                                },
                            )
                        } else {
                            Title2Actions(
                                title = it.title,
                                enableClick = it.moreEndpoint?.browseId != null,
                                onClick1 = {
                                    //println("ArtistOverviewModern onClick: browseId: ${it.moreEndpoint?.browseId} params: ${it.moreEndpoint?.params}")
                                    if (it.moreEndpoint?.browseId != null) {
                                        itemsBrowseId = it.moreEndpoint?.browseId.toString()
                                        itemsParams = it.moreEndpoint?.params.toString()
                                        itemsSectionName = it.title
                                        showArtistItems = true
                                    }

                                },
                                icon2 = R.drawable.dice,
                                onClick2 = {
                                    if (it.items.isEmpty()) return@Title2Actions
                                    val idItem = it.items.get(
                                        if (it.items.size > 1)
                                            Random(System.currentTimeMillis()).nextInt(
                                                0,
                                                it.items.size - 1
                                            )
                                        else 0
                                    ).key

                                    onNavigateTo()

                                    navController.navigate(route = "${NavRoutes.album.name}/${idItem}")
                                }
                            )
                        }
                    }
                    if (it.items.firstOrNull() is Environment.SongItem) {
                        items(it.items) { item ->
                            when (item) {
                                is Environment.SongItem -> {
                                    if (parentalControlEnabled && item.explicit) return@items

                                    println("Innertube artistmodern SongItem: ${item.info?.name}")

                                    SwipeablePlaylistItem(
                                        mediaItem = item.asMediaItem,
                                        onPlayNext = {
                                            binder?.hybridPlayer?.addNext(
                                                item.asMediaItem,
                                                queue = selectedQueue ?: defaultQueue()
                                            )
                                        },
                                        onEnqueue = {
                                            binder?.hybridPlayer?.enqueue(item.asMediaItem, queue = it)
                                        }
                                    ) {
                                        SongItem(
                                            song = item,
                                            thumbnailSizePx = songThumbnailSizePx,
                                            thumbnailSizeDp = songThumbnailSizeDp,
                                            modifier = Modifier
                                                .tvFocusRing(focusedScale = 1f)
                                                .combinedClickable(
                                                    onLongClick = {
                                                        menuState.display {
                                                            NonQueuedMediaItemMenu(
                                                                navController = navController,
                                                                onDismiss = {
                                                                    menuState.hide()
                                                                    //forceRecompose = true
                                                                },
                                                                mediaItem = item.asMediaItem,
                                                                onInfo = {
                                                                    onNavigateTo()
                                                                    navController.navigate("${NavRoutes.videoOrSongInfo.name}/${item.key}")
                                                                },
                                                                disableScrollingText = disableScrollingText,
                                                            )
                                                        };
                                                        hapticFeedback.performHapticFeedback(
                                                            HapticFeedbackType.LongPress
                                                        )
                                                    },
                                                    onClick = {
                                                        binder?.stopRadio()
                                                        coroutineScope.launch {
                                                            artistPage?.sections?.firstOrNull { sec -> sec.items.firstOrNull() is Environment.SongItem }
                                                                .let {
                                                                    songsBrowseId =
                                                                        it?.moreEndpoint?.browseId.toString()
                                                                    songsParams =
                                                                        it?.moreEndpoint?.params.toString()
                                                                }
                                                            if (songsBrowseId.isNotEmpty())
                                                                BrowseEndpoint(
                                                                    browseId = songsBrowseId,
                                                                    params = songsParams
                                                                ).let { endpoint ->
                                                                    val artistSongs =
                                                                        EnvironmentExt.getArtistItemsPage(
                                                                            endpoint
                                                                        )
                                                                            .completed()
                                                                            .getOrNull()
                                                                            ?.items
                                                                            ?.map { it as Environment.SongItem }
                                                                            ?.map { it.asMediaItem }

                                                                    withContext(Dispatchers.Main) {
                                                                        binder?.hybridPlayer?.forcePlay(
                                                                            item.asMediaItem
                                                                        )

                                                                        if (artistSongs != null) {
                                                                            binder?.hybridPlayer?.addMediaItems(
                                                                                artistSongs.filterNot { it.mediaId == item.key })
                                                                        }
                                                                    }

                                                                }
                                                        }
                                                    }
                                                )
                                        )
                                    }
                                }

                                else -> {}
                            }
                        }
                    } else {
                        item {
                            LazyRow(contentPadding = endPaddingValues) {
                                items(it.items) { item ->
                                    when (item) {
                                        is Environment.SongItem -> {}

                                        is Environment.AlbumItem -> {
                                            println("Innertube artistmodern AlbumItem: ${item.info?.name}")
                                            var albumById by remember { mutableStateOf<Album?>(null) }
                                            LaunchedEffect(item) {
                                                CoroutineScope(Dispatchers.IO).launch {
                                                    albumById =
                                                        Database.album(item.key).firstOrNull()
                                                }
                                            }
                                            AlbumItem(
                                                album = item,
                                                alternative = true,
                                                thumbnailSizePx = albumThumbnailSizePx,
                                                thumbnailSizeDp = albumThumbnailSizeDp,
                                                disableScrollingText = disableScrollingText,
                                                isYoutubeAlbum = albumById?.isYoutubeAlbum == true,
                                                modifier = Modifier
                                                    .tvFocusRing(focusedScale = 1f)
                                                    .clickable(onClick = {
                                                    onNavigateTo()
                                                    navController.navigate("${NavRoutes.album.name}/${item.key}")
                                                })

                                            )
                                        }

                                        is Environment.ArtistItem -> {
                                            println("Innertube v ArtistItem: ${item.info?.name}")
                                            var artistById by remember {
                                                mutableStateOf<Artist?>(
                                                    null
                                                )
                                            }
                                            LaunchedEffect(item) {
                                                CoroutineScope(Dispatchers.IO).launch {
                                                    artistById =
                                                        Database.artist(item.key).firstOrNull()
                                                }
                                            }
                                            ArtistItem(
                                                artist = item,
                                                thumbnailSizePx = artistThumbnailSizePx,
                                                thumbnailSizeDp = artistThumbnailSizeDp,
                                                disableScrollingText = disableScrollingText,
                                                isYoutubeArtist = artistById?.isYoutubeArtist == true,
                                                modifier = Modifier
                                                    .tvFocusRing(focusedScale = 1f)
                                                    .clickable(onClick = {
                                                    onNavigateTo()
                                                    navController.navigate("${NavRoutes.artist.name}/${item.key}")
                                                })
                                            )
                                        }

                                        is Environment.PlaylistItem -> {
                                            println("Innertube v PlaylistItem: ${item.info?.name}")
                                            var playlistById by remember {
                                                mutableStateOf<Playlist?>(
                                                    null
                                                )
                                            }
                                            LaunchedEffect(item) {
                                                CoroutineScope(Dispatchers.IO).launch {
                                                    playlistById =
                                                        Database.playlist(item.key.substringAfter("VL"))
                                                            .firstOrNull()
                                                }
                                            }
                                            PlaylistItem(
                                                playlist = item,
                                                alternative = true,
                                                thumbnailSizePx = playlistThumbnailSizePx,
                                                thumbnailSizeDp = playlistThumbnailSizeDp,
                                                disableScrollingText = disableScrollingText,
                                                isYoutubePlaylist = playlistById?.isYoutubePlaylist == true,
                                                modifier = Modifier
                                                    .tvFocusRing(focusedScale = 1f)
                                                    .clickable(onClick = {
                                                    onNavigateTo()
                                                    navController.navigate("${NavRoutes.playlist.name}/${item.key}")
                                                })
                                            )
                                        }

                                        is Environment.VideoItem -> {
                                            println("Innertube v VideoItem: ${item.info?.name}")
                                            VideoItem(
                                                video = item,
                                                thumbnailHeightDp = playlistThumbnailSizeDp,
                                                thumbnailWidthDp = playlistThumbnailSizeDp,
                                                disableScrollingText = disableScrollingText
                                            )
                                        }
                                    }

                                }
                            }
                        }
                    }
                }

                item(key = "bottom") {
                    Spacer(modifier = Modifier.height(Dimensions.bottomSpacer))
                }

            }

            val showFloatingIcon = appSettings.showFloatingIcon
            if (UiType.ViMusic.isCurrent() && showFloatingIcon)
                artistPage?.radioEndpoint?.let { endpoint ->

                    MultiFloatingActionsContainer(
                        iconId = R.drawable.radio,
                        onClick = {
                            binder?.stopRadio()
                            binder?.playRadio(endpoint)
                        },
                        onClickSettings = {
                            onNavigateTo()
                            navController.navigate(NavRoutes.search.name)
                        },
                        onClickSearch = {
                            onNavigateTo()
                            navController.navigate(NavRoutes.settings.name)
                        }
                    )

                }


            CustomModalBottomSheet(
                showSheet = showArtistItems,
                onDismissRequest = { showArtistItems = false },
                containerColor = colorPalette().background2,
                contentColor = colorPalette().background2,
                modifier = Modifier
                    .fillMaxWidth(),
                dragHandle = {
                    Surface(
                        modifier = Modifier.padding(vertical = 0.dp),
                        color = colorPalette().background0,
                        shape = thumbnailShape()
                    ) {}
                },
                shape = thumbnailRoundness.shape()
            ) {
                ArtistOverviewItems(
                    navController,
                    artistName = cleanPrefix(artist?.name ?: ""),
                    sectionName = itemsSectionName,
                    browseId = itemsBrowseId,
                    params = itemsParams,
                    disableScrollingText = false,
                    onDismiss = { showArtistItems = false }
                )
            }

            CustomModalBottomSheet(
                showSheet = showArtistSongsInLibrary,
                onDismissRequest = { showArtistSongsInLibrary = false },
                containerColor = colorPalette().background2,
                contentColor = colorPalette().background2,
                modifier = Modifier
                    .fillMaxWidth(),
                dragHandle = {
                    Surface(
                        modifier = Modifier.padding(vertical = 0.dp),
                        color = colorPalette().background0,
                        shape = thumbnailShape()
                    ) {}
                },
                shape = thumbnailRoundness.shape()
            ) {
                ArtistLibrarySongs(
                    navController = navController,
                    browseId = browseId,
                    artistName = cleanPrefix(artist?.name ?: ""),
                    onDismiss = { showArtistSongsInLibrary = false }
                )
            }

        }
    }

}
