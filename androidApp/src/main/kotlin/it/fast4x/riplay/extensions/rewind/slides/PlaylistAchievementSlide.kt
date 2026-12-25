package it.fast4x.riplay.extensions.rewind.slides

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.extensions.rewind.data.AnimatedContent
import it.fast4x.riplay.extensions.rewind.data.AnimationType
import it.fast4x.riplay.extensions.rewind.data.PlaylistLevel
import it.fast4x.riplay.extensions.rewind.data.RewindSlide
import it.fast4x.riplay.extensions.rewind.data.singularizeIfOne
import it.fast4x.riplay.extensions.rewind.ui.RewindAchievementCard
import it.fast4x.riplay.extensions.rewind.ui.RewindEmptyStateCard
import it.fast4x.riplay.extensions.rewind.ui.RewindPillBadge
import it.fast4x.riplay.extensions.rewind.ui.RewindPlaylistThumbnail
import it.fast4x.riplay.extensions.rewind.ui.RewindSlideBackdrop
import it.fast4x.riplay.extensions.rewind.ui.RewindSlideContent
import it.fast4x.riplay.extensions.rewind.ui.RewindTextPrimary
import it.fast4x.riplay.extensions.rewind.ui.RewindTextSecondary
import it.fast4x.riplay.extensions.rewind.ui.rewindAccentForYear
import it.fast4x.riplay.extensions.rewind.utils.rewindPauseMedia
import it.fast4x.riplay.extensions.rewind.utils.rewindPlayMedia
import it.fast4x.riplay.ui.components.atelier.AtelierType
import it.fast4x.riplay.ui.components.atelier.atelierShapes
import it.fast4x.riplay.ui.styling.px
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun PlaylistAchievementSlide(slide: RewindSlide.PlaylistAchievement, isPageActive: Boolean = false) {
    var isContentVisible by remember { mutableStateOf(false) }
    val binder = LocalPlayerServiceBinder.current

    LaunchedEffect(isPageActive) {
        if (isPageActive) {
            rewindPlayMedia(slide.song, binder)
            delay(80)
            isContentVisible = true
        } else {
            rewindPauseMedia(binder)
            isContentVisible = false
        }
    }

    val accents = remember(slide.year) { rewindAccentForYear(slide.year + 3) }
    val frameShape = RoundedCornerShape(atelierShapes().hero)
    val hasPlaylist = slide.playlistName.isNotBlank() && (slide.level != PlaylistLevel.UNDEFINED)

    RewindSlideBackdrop(
        accent = accents.primary,
        secondary = accents.secondary,
        year = slide.year,
        isActive = isPageActive,
        animated = true,
    ) {
        RewindSlideContent(
            scrollable = true,
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedContent(
                isVisible = isContentVisible,
                delay = 60,
                animationType = AnimationType.SCALE_AND_FADE,
            ) {
                RewindPillBadge(
                    text = slide.title,
                    accent = accents.primary,
                    iconRes = R.drawable.playlist,
                )
            }

            Spacer(modifier = Modifier.height(26.dp))

            if (!hasPlaylist) {
                AnimatedContent(
                    isVisible = isContentVisible,
                    delay = 200,
                    animationType = AnimationType.SLIDE_AND_FADE,
                ) {
                    RewindEmptyStateCard(
                        title = stringResource(slide.level.title),
                        subtitle = stringResource(slide.level.goal),
                        accent = accents.primary,
                        iconRes = R.drawable.playlist,
                    )
                }
            } else {
                AnimatedContent(
                    isVisible = isContentVisible,
                    delay = 180,
                    animationType = AnimationType.SPRING_SCALE_IN,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.58f)
                            .aspectRatio(1f)
                            .drawBehind {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        listOf(accents.primary.copy(alpha = 0.38f), Color.Transparent)
                                    ),
                                    radius = size.maxDimension * 0.72f,
                                )
                            }
                            .clip(frameShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), frameShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (slide.playlist != null) {
                            RewindPlaylistThumbnail(
                                playlist = slide.playlist,
                                thumbnailSizePx = 300.dp.px,
                                accent = accents.primary,
                                iconSize = 72.dp,
                            )
                        } else {
                            Icon(
                                painter = painterResource(id = R.drawable.playlist),
                                contentDescription = "Playlist Icon",
                                modifier = Modifier.size(72.dp),
                                tint = accents.primary,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                AnimatedContent(isVisible = isContentVisible, delay = 280) {
                    Text(
                        text = cleanPrefix(slide.playlistName),
                        fontFamily = AtelierType.display.fontFamily,
                        color = RewindTextPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.6).sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (slide.songCount > 0) {
                    Spacer(modifier = Modifier.height(4.dp))

                    AnimatedContent(isVisible = isContentVisible, delay = 360) {
                        Text(
                            text = singularizeIfOne(
                                stringResource(R.string.rw_songs, slide.songCount.toString()),
                                slide.songCount.toLong(),
                            ),
                            style = AtelierType.section.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = RewindTextSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                AnimatedContent(
                    isVisible = isContentVisible,
                    delay = 460,
                    animationType = AnimationType.SLIDE_AND_FADE,
                ) {
                    RewindAchievementCard(
                        levelTitle = stringResource(slide.level.title),
                        goalText = singularizeIfOne(
                            stringResource(slide.level.goal, slide.totalMinutes),
                            slide.totalMinutes,
                        ),
                        description = stringResource(slide.level.description),
                        accent = accents.primary,
                        minutesValue = slide.totalMinutes,
                        isVisible = isContentVisible,
                    )
                }
            }
        }
    }
}
