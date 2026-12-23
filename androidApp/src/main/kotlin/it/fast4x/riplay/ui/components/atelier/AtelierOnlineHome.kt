package it.fast4x.riplay.ui.components.atelier

import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.serialization.ExperimentalSerializationApi
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import it.fast4x.environment.Environment
import it.fast4x.environment.models.NavigationEndpoint
import it.fast4x.environment.requests.HomePage
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.R
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.musicvault.MusicVaultButton
import it.fast4x.riplay.ui.screens.settings.isYtLoggedIn
import it.fast4x.riplay.services.playback.PlayerService
import it.fast4x.riplay.ui.components.GlobalSheetState
import it.fast4x.riplay.ui.components.themed.NonQueuedMediaItemMenu
import it.fast4x.riplay.utils.asMediaItem
import it.fast4x.riplay.utils.asSong
import it.fast4x.riplay.utils.asVideoMediaItem
import it.fast4x.riplay.utils.insertOrUpdateBlacklist
import it.fast4x.riplay.utils.navigateOnline
import it.fast4x.riplay.utils.playOnline
import it.fast4x.riplay.utils.toMediaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * Fase 1 — resa Atelier delle sezioni di HomePageOnline.
 *
 * Le sezioni arrivano intatte da homePage.sections: qui cambia solo il modo in
 * cui vengono disegnate (header, card, pannello brani). Click, long-press,
 * filtri blacklist/ZoundHub e navigazione restano quelli di HomePageOnline.
 */


private const val ATELIER_SONG_PREVIEW_COUNT = 4

/**
 * Saluto della Home in stile Atelier (stessi testi e stesso account dello
 * WelcomeMessage esistente; solo la resa cambia).
 */
@Composable
fun AtelierHomeGreeting() {
    val colors = LocalAtelier.current
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = when (hour) {
        in 6..12 -> stringResource(R.string.good_morning)
        in 13..17 -> stringResource(R.string.good_afternoon)
        in 18..23 -> stringResource(R.string.good_evening)
        else -> stringResource(R.string.good_night)
    }
    val message = if (isYtLoggedIn()) "$greeting, ${appSettings.ytAccountName}" else greeting

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 10.dp, bottom = 2.dp),
    ) {
        Text(
            text = message.uppercase(),
            style = AtelierType.overline,
            color = colors.accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.atelier_your_music),
            style = AtelierType.display,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}


/** Header Atelier per blocchi esterni alle sezioni (Rewind, mood, generi). */
@Composable
fun AtelierSectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalAtelier.current
    val baseModifier = modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .padding(top = 26.dp, bottom = 12.dp)
    val rowModifier = if (onClick != null) baseModifier.clickable(onClick = onClick) else baseModifier

    Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            style = AtelierType.section,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onClick != null) {
            Image(
                painter = painterResource(R.drawable.chevron_forward),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                colorFilter = ColorFilter.tint(colors.textSecondary),
            )
        }
    }
}

@Composable
fun AtelierOnlineSection(
    section: HomePage.Section,
    items: List<Environment.Item>,
    binder: PlayerService.Binder?,
    navController: NavController,
    menuState: GlobalSheetState,
    hapticFeedback: HapticFeedback,
    disableScrollingText: Boolean,
) {
    // Pannello brani solo se la sezione e' composta interamente da brani:
    // eventuali sezioni miste passano dal carosello, cosi' nessun item viene perso.
    val isSongSection = items.isNotEmpty() && items.all { it is Environment.SongItem }

    AtelierOnlineSectionHeader(label = section.label, title = section.title)

    if (isSongSection) {
        AtelierOnlineSongBoard(
            items = items,
            binder = binder,
            navController = navController,
            menuState = menuState,
            hapticFeedback = hapticFeedback,
            disableScrollingText = disableScrollingText,
        )
    } else {
        AtelierOnlineCarousel(
            items = items,
            binder = binder,
            navController = navController,
        )
    }
}

@Composable
private fun AtelierOnlineSectionHeader(label: String?, title: String?) {
    val colors = LocalAtelier.current
    val primary = title?.takeIf { it.isNotBlank() } ?: label?.takeIf { it.isNotBlank() } ?: return
    val overline = label?.takeIf { it.isNotBlank() && it != primary }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 26.dp, bottom = 12.dp),
    ) {
        if (overline != null) {
            Text(
                text = overline,
                style = AtelierType.overline,
                color = colors.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
        }
        Text(
            text = primary,
            style = AtelierType.section,
            color = colors.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AtelierOnlineCover(
    url: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(LocalAtelierShapes.current.artworkLarge),
) {
    val colors = LocalAtelier.current
    Box(modifier.clip(shape).background(colors.surfaceRaised)) {
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

@Composable
private fun AtelierOnlineMediaCard(
    title: String?,
    subtitle: String?,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    artworkShape: Shape = RoundedCornerShape(LocalAtelierShapes.current.artworkLarge),
) {
    val colors = LocalAtelier.current
    Column(modifier.width(148.dp).clickable(onClick = onClick)) {
        AtelierOnlineCover(
            url = imageUrl,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            shape = artworkShape,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = title.orEmpty(),
            style = AtelierType.cardTitle,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = subtitle.orEmpty(),
            style = AtelierType.label,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AtelierOnlineCarousel(
    items: List<Environment.Item>,
    binder: PlayerService.Binder?,
    navController: NavController,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(count = items.size) { index ->
            when (val item = items[index]) {
                is Environment.AlbumItem -> AtelierOnlineMediaCard(
                    title = item.info?.name,
                    subtitle = item.authors?.joinToString(", ") { it.name ?: "" },
                    imageUrl = item.thumbnail?.size(400),
                    onClick = { navigateOnline(navController, "${NavRoutes.album.name}/${item.key}") },
                )

                is Environment.ArtistItem -> AtelierOnlineMediaCard(
                    title = item.info?.name,
                    subtitle = item.subscribersCountText,
                    imageUrl = item.thumbnail?.size(400),
                    onClick = { navigateOnline(navController, "${NavRoutes.artist.name}/${item.key}") },
                    artworkShape = CircleShape,
                )

                is Environment.PlaylistItem -> AtelierOnlineMediaCard(
                    title = item.info?.name,
                    subtitle = item.channel?.name,
                    imageUrl = item.thumbnail?.size(400),
                    onClick = {
                        navigateOnline(
                            navController,
                            if (!item.key.startsWith("MPSP"))
                                "${NavRoutes.playlist.name}/${item.key}"
                            else
                                "${NavRoutes.podcast.name}/${item.key}",
                        )
                    },
                )

                is Environment.VideoItem -> AtelierOnlineMediaCard(
                    title = item.info?.name,
                    subtitle = item.authors?.joinToString(", ") { it.name ?: "" },
                    imageUrl = item.thumbnail?.size(400),
                    onClick = {
                        binder?.stopRadio()
                        playOnline(binder, item.asMediaItem)
                    },
                )

                is Environment.SongItem -> AtelierOnlineMediaCard(
                    title = item.info?.name,
                    subtitle = item.authors?.joinToString(", ") { it.name ?: "" },
                    imageUrl = item.thumbnail?.size(400),
                    onClick = { playOnline(binder, item.asMediaItem) },
                )

                else -> Unit
            }
        }
    }
}

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterialApi::class, ExperimentalTextApi::class, ExperimentalSerializationApi::class)
@Composable
private fun AtelierOnlineSongBoard(
    items: List<Environment.Item>,
    binder: PlayerService.Binder?,
    navController: NavController,
    menuState: GlobalSheetState,
    hapticFeedback: HapticFeedback,
    disableScrollingText: Boolean,
) {
    val colors = LocalAtelier.current
    val songs = items.filterIsInstance<Environment.SongItem>()
    val currentId = binder?.hybridPlayer?.currentMediaItem?.mediaId
    val shape = RoundedCornerShape(LocalAtelierShapes.current.card)
    var expanded by rememberSaveable { mutableStateOf(false) }
    val visibleSongs = if (expanded || songs.size <= ATELIER_SONG_PREVIEW_COUNT) songs else songs.take(ATELIER_SONG_PREVIEW_COUNT)

    Column(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.hairline, shape)
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        visibleSongs.forEachIndexed { index, song ->
            AtelierOnlineSongRow(
                song = song,
                isCurrent = song.key.isNotEmpty() && song.key == currentId,
                onClick = {
                    CoroutineScope(Dispatchers.IO).launch {
                        val mediaItem = if (song.isAudioOnly) song.toMediaItem() else song.asVideoMediaItem
                        binder?.stopRadio()
                        withContext(Dispatchers.Main) { playOnline(binder, mediaItem) }
                        binder?.setupRadio(NavigationEndpoint.Endpoint.Watch(videoId = mediaItem.mediaId))
                    }
                },
                onLongClick = {
                    menuState.display {
                        NonQueuedMediaItemMenu(
                            navController = navController,
                            onDismiss = { menuState.hide() },
                            mediaItem = song.asMediaItem,
                            onInfo = { navController.navigate("${NavRoutes.videoOrSongInfo.name}/${song.key}") },
                            disableScrollingText = disableScrollingText,
                            onBlacklist = { insertOrUpdateBlacklist(song.asSong) },
                        )
                    }
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                },
            )
            if (index < visibleSongs.lastIndex || songs.size > visibleSongs.size) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 68.dp, end = 8.dp),
                    thickness = 1.dp,
                    color = colors.hairline,
                )
            }
        }

        if (songs.size > ATELIER_SONG_PREVIEW_COUNT) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = if (expanded) stringResource(R.string.show_less)
                    else "${stringResource(R.string.view_all)} (${songs.size})",
                    style = AtelierType.label,
                    color = colors.accent,
                )
                Spacer(Modifier.width(4.dp))
                Image(
                    painter = painterResource(if (expanded) R.drawable.chevron_up else R.drawable.chevron_down),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    colorFilter = ColorFilter.tint(colors.accent),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AtelierOnlineSongRow(
    song: Environment.SongItem,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = LocalAtelier.current
    // La durata che arriva nelle sezioni e' dentro gli extras del MediaItem
    // (stesso percorso del vecchio SongItem), non sempre in song.durationText.
    val mediaItem = remember(song) { song.asMediaItem }
    // Le sezioni "two-row" della Home non portano sempre la durata: se manca
    // (extras e durationText nulli) proviamo con la durata salvata in libreria.
    val dbSong by remember(song.key) { Database.song(song.key) }
        .collectAsStateWithLifecycle(initialValue = null)
    val duration = remember(mediaItem, dbSong?.durationText) {
        mediaItem.mediaMetadata.extras?.getString("durationText")
            ?: song.durationText
            ?: dbSong?.durationText
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AtelierOnlineCover(
            url = song.thumbnail?.size(200),
            modifier = Modifier.size(46.dp),
            shape = RoundedCornerShape(LocalAtelierShapes.current.artworkSmall),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = song.info?.name.orEmpty(),
                style = AtelierType.cardTitle,
                color = if (isCurrent) colors.accent else colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = song.authors?.joinToString(", ") { it.name ?: "" }.orEmpty(),
                style = AtelierType.label,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            duration?.let {
                Text(it, style = AtelierType.caption, color = colors.textTertiary)
                Spacer(Modifier.width(6.dp))
            }
            // Stesso pulsante usato dal vecchio SongItem: si mostra solo con
            // plugin MusicVault attivo e disponibile.
            Box(Modifier.size(20.dp)) {
                MusicVaultButton(song = song.asSong, size = 20.dp)
            }
        }
    }
}
