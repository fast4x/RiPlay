package it.fast4x.riplay.ui.components.themed

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import it.fast4x.riplay.extensions.persist.persistList
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.commonutils.MONTHLY_PREFIX
import it.fast4x.riplay.commonutils.PINNED_PREFIX
import it.fast4x.riplay.commonutils.PIPED_PREFIX
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.data.models.PlaylistPreview
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.ui.items.PlaylistItem
import it.fast4x.riplay.commonutils.toThumbnail
import kotlin.text.startsWith

@Composable
fun Playlist(
    playlist: PlaylistPreview,
    thumbnailSizePx: Int,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    alternative: Boolean = false,
    showName: Boolean = true,
    disableScrollingText: Boolean,
    thumbnailUrl: String? = null,
) {
    var songs by persistList<Song>("playlist${playlist.playlist.id}/songsThumbnails")
    LaunchedEffect(playlist.playlist.id) {
        Database.songsPlaylistTop4Positions(playlist.playlist.id).collect{ songs = it }
    }
    val thumbnails = songs
        .takeWhile { it.thumbnailUrl?.isNotEmpty() ?: false }
        .take(4)
        .map { it.thumbnailUrl.toThumbnail(thumbnailSizePx / 2) }


    PlaylistItem(
        thumbnailContent = {
            if (thumbnailUrl != null) {
                AsyncImage(
                    model = thumbnailUrl.toThumbnail(thumbnailSizePx),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else if (playlist.playlist.browseId == "LM") {
                AsyncImage(
                    model = "https://www.gstatic.com/youtube/media/ytm/images/pbg/liked-music-@1200.png",
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else if (thumbnails.toSet().size == 1) {
                AsyncImage(
                    model = thumbnails.first().toThumbnail(thumbnailSizePx),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                ) {
                    listOf(
                        Alignment.TopStart,
                        Alignment.TopEnd,
                        Alignment.BottomStart,
                        Alignment.BottomEnd
                    ).forEachIndexed { index, alignment ->
                        AsyncImage(
                            model = thumbnails.getOrNull(index),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .align(alignment)
                                .size(thumbnailSizeDp / 2)
                        )
                    }
                }
            }
            if (playlist.playlist.isYoutubePlaylist) {
                // Playlist sincronizzata con YouTube Music.
                Image(
                    painter = painterResource(R.drawable.internet),
                    colorFilter = ColorFilter.tint(
                        Color.Red.copy(0.75f).compositeOver(Color.White)
                    ),
                    modifier = Modifier
                        .padding(all = 5.dp)
                        .background(colorPalette().text, CircleShape)
                        .size(30.dp)
                        .padding(all = 5.dp),
                    contentDescription = "Background Image",
                    contentScale = ContentScale.Fit
                )
            } else if (playlist.playlist.browseId?.isNotEmpty() == true && !playlist.playlist.name.startsWith(
                    PIPED_PREFIX
                )
            ) {
                // Playlist locale che conserva il browseId (scollegata con
                // "Unlink"): stesso indicatore "dispositivo locale" usato
                // nelle liste della Home.
                Image(
                    painter = painterResource(R.drawable.devices),
                    colorFilter = ColorFilter.tint(colorPalette().textDisabled),
                    modifier = Modifier
                        .padding(all = 5.dp)
                        .background(colorPalette().text, CircleShape)
                        .size(30.dp)
                        .padding(all = 5.dp),
                    contentDescription = "Background Image",
                    contentScale = ContentScale.Fit
                )
            }
            if (playlist.playlist.isYoutubePlaylist && !playlist.playlist.isEditable){
                Image(
                    painter = painterResource(R.drawable.locked),
                    colorFilter = ColorFilter.tint(colorPalette().textDisabled),
                    modifier = Modifier
                        .padding(all = 5.dp)
                        .background(colorPalette().text, CircleShape)
                        .size(30.dp)
                        .padding(all = 5.dp)
                        .align(Alignment.BottomStart),
                    contentDescription = "Background Image",
                    contentScale = ContentScale.Fit
                )
            }
            if (playlist.playlist.name.startsWith(PINNED_PREFIX,0,true)) {
                Image(
                    painter = painterResource(R.drawable.pin),
                    colorFilter = ColorFilter.tint(colorPalette().textDisabled),
                    modifier = Modifier
                        .padding(all = 5.dp)
                        .background(colorPalette().text, CircleShape)
                        .size(30.dp)
                        .padding(all = 5.dp),
                    contentDescription = "Background Image",
                    contentScale = ContentScale.Fit
                )
            }
            if (playlist.playlist.name.startsWith(MONTHLY_PREFIX,0,true)) {
                Image(
                    painter = painterResource(R.drawable.stat_month),
                    colorFilter = ColorFilter.tint(colorPalette().textDisabled),
                    modifier = Modifier
                        .padding(all = 5.dp)
                        .background(colorPalette().text, CircleShape)
                        .size(30.dp)
                        .padding(all = 5.dp),
                    contentDescription = "Background Image",
                    contentScale = ContentScale.Fit
                )
            }
            if (playlist.playlist.isPodcast) {
                Image(
                    painter = painterResource(R.drawable.podcast),
                    colorFilter = ColorFilter.tint(colorPalette().textDisabled),
                    modifier = Modifier
                        .padding(all = 5.dp)
                        .background(colorPalette().text, CircleShape)
                        .size(30.dp)
                        .padding(all = 5.dp)
                        .align(Alignment.TopEnd),
                    contentDescription = "Background Image",
                    contentScale = ContentScale.Fit
                )
            }
        },
        songCount = playlist.songCount,
        name = cleanPrefix(playlist.playlist.name),
        channelName = null,
        thumbnailSizeDp = thumbnailSizeDp,
        modifier = modifier,
        alternative = alternative,
        showName = showName,
        disableScrollingText = disableScrollingText
    )
}