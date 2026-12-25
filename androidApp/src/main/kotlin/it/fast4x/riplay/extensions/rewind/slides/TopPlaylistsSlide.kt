package it.fast4x.riplay.extensions.rewind.slides

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.extensions.rewind.data.AnimatedContent
import it.fast4x.riplay.extensions.rewind.data.AnimationType
import it.fast4x.riplay.extensions.rewind.data.RewindSlide
import it.fast4x.riplay.extensions.rewind.data.singularizeIfOne
import it.fast4x.riplay.extensions.rewind.ui.RewindEmptyStateCard
import it.fast4x.riplay.extensions.rewind.ui.RewindLeaderboardHero
import it.fast4x.riplay.extensions.rewind.ui.RewindPillBadge
import it.fast4x.riplay.extensions.rewind.ui.RewindPlaylistThumbnail
import it.fast4x.riplay.extensions.rewind.ui.RewindRankedRow
import it.fast4x.riplay.extensions.rewind.ui.RewindSlideBackdrop
import it.fast4x.riplay.extensions.rewind.ui.RewindSlideContent
import it.fast4x.riplay.extensions.rewind.ui.RewindTextPrimary
import it.fast4x.riplay.extensions.rewind.ui.formatLeaderboardTitle
import it.fast4x.riplay.extensions.rewind.ui.rewindAccentForYear
import it.fast4x.riplay.ui.components.atelier.AtelierType
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.px
import kotlinx.coroutines.delay

@Composable
fun TopPlaylistsSlide(slide: RewindSlide.TopPlaylists, isPageActive: Boolean = false) {
    var isContentVisible by remember { mutableStateOf(false) }

    LaunchedEffect(isPageActive) {
        if (isPageActive) {
            delay(80)
            isContentVisible = true
        } else {
            isContentVisible = false
        }
    }

    val accents = remember(slide.year) { rewindAccentForYear(slide.year + 3) }
    val validPlaylists = remember(slide.playlists) { slide.playlists.filterNotNull() }
    val first = validPlaylists.firstOrNull()
    val rest = remember(validPlaylists) { validPlaylists.drop(1) }
    val maxMinutes = remember(validPlaylists) { validPlaylists.maxOfOrNull { it.minutes } ?: 1L }
    val thumbPx = Dimensions.thumbnails.song.px

    RewindSlideBackdrop(
        accent = accents.primary,
        secondary = accents.secondary,
        year = slide.year,
        isActive = isPageActive,
        animated = true,
    ) {
        RewindSlideContent(
            horizontalPadding = 20.dp,
            verticalArrangement = Arrangement.Center,
        ) {
            AnimatedContent(
                isVisible = isContentVisible,
                delay = 60,
                animationType = AnimationType.SCALE_AND_FADE,
            ) {
                RewindPillBadge(
                    text = slide.year.toString(),
                    accent = accents.primary,
                    iconRes = R.drawable.playlist,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            AnimatedContent(
                isVisible = isContentVisible,
                delay = 160,
                animationType = AnimationType.SLIDE_AND_FADE,
            ) {
                val heading = remember(slide.title, slide.year) {
                    formatLeaderboardTitle(slide.title, slide.year)
                }
                Text(
                    text = heading,
                    fontFamily = AtelierType.display.fontFamily,
                    color = RewindTextPrimary,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.1.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 25.sp),
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            if (validPlaylists.isEmpty()) {
                AnimatedContent(
                    isVisible = isContentVisible,
                    delay = 280,
                    animationType = AnimationType.SLIDE_AND_FADE,
                ) {
                    RewindEmptyStateCard(
                        title = stringResource(R.string.rw_playlistlevel_undefined_title_oops),
                        subtitle = stringResource(
                            R.string.rw_playlistlevel_undefined_goal_it_seems_like_you_haven_t_listened_to_any_playlists
                        ),
                        accent = accents.primary,
                        iconRes = R.drawable.playlist,
                    )
                }
            } else {
                if (first != null) {
                    AnimatedContent(
                        isVisible = isContentVisible,
                        delay = 260,
                        wide = true,
                        animationType = AnimationType.SPRING_SCALE_IN,
                    ) {
                        RewindLeaderboardHero(
                            title = cleanPrefix(first.playlist.name),
                            subtitle = singularizeIfOne(
                                stringResource(R.string.rw_songs, first.songs.toString()),
                                first.songs.toLong(),
                            ),
                            minutes = first.minutes,
                            thumbnailModel = null,
                            accent = accents.primary,
                            secondary = accents.secondary,
                            isActive = isContentVisible,
                            placeholderIconRes = R.drawable.playlist,
                            customThumbnail = {
                                RewindPlaylistThumbnail(
                                    playlist = first.playlist,
                                    thumbnailSizePx = thumbPx * 2,
                                    accent = accents.primary,
                                )
                            },
                        )
                    }
                }

                if (rest.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))

                    AnimatedContent(
                        isVisible = isContentVisible,
                        delay = 380,
                        wide = true,
                        animationType = AnimationType.SLIDE_AND_FADE,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            rest.forEachIndexed { index, entry ->
                                RewindRankedRow(
                                    rank = index + 2,
                                    title = cleanPrefix(entry.playlist.name),
                                    subtitle = singularizeIfOne(
                                        stringResource(R.string.rw_songs, entry.songs.toString()),
                                        entry.songs.toLong(),
                                    ),
                                    minutes = entry.minutes,
                                    maxMinutes = maxMinutes,
                                    thumbnailModel = null,
                                    accent = accents.primary,
                                    placeholderIconRes = R.drawable.playlist,
                                    isRowActive = isContentVisible,
                                    customThumbnail = {
                                        RewindPlaylistThumbnail(
                                            playlist = entry.playlist,
                                            thumbnailSizePx = thumbPx,
                                            accent = accents.primary,
                                        )
                                    },
                                )
                                if (index < rest.lastIndex) {
                                    HorizontalDivider(
                                        color = Color.White.copy(alpha = 0.08f),
                                        thickness = 0.5.dp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
