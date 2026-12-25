package it.fast4x.riplay.extensions.rewind.slides

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.toThumbnail
import it.fast4x.riplay.extensions.rewind.data.AlbumLevel
import it.fast4x.riplay.extensions.rewind.data.AnimatedContent
import it.fast4x.riplay.extensions.rewind.data.AnimationType
import it.fast4x.riplay.extensions.rewind.data.RewindSlide
import it.fast4x.riplay.extensions.rewind.data.singularizeIfOne
import it.fast4x.riplay.extensions.rewind.ui.RewindAchievementCard
import it.fast4x.riplay.extensions.rewind.ui.RewindArtworkFrame
import it.fast4x.riplay.extensions.rewind.ui.RewindEmptyStateCard
import it.fast4x.riplay.extensions.rewind.ui.RewindPillBadge
import it.fast4x.riplay.extensions.rewind.ui.RewindSlideBackdrop
import it.fast4x.riplay.extensions.rewind.ui.RewindSlideContent
import it.fast4x.riplay.extensions.rewind.ui.RewindTextPrimary
import it.fast4x.riplay.extensions.rewind.ui.RewindTextSecondary
import it.fast4x.riplay.extensions.rewind.ui.rewindAccentForYear
import it.fast4x.riplay.extensions.rewind.utils.rewindPauseMedia
import it.fast4x.riplay.extensions.rewind.utils.rewindPlayMedia
import it.fast4x.riplay.ui.components.atelier.AtelierType
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun AlbumAchievementSlide(slide: RewindSlide.AlbumAchievement, isPageActive: Boolean = false) {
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

    val accents = remember(slide.year) { rewindAccentForYear(slide.year + 1) }
    val hasAlbum = slide.albumTitle.isNotBlank() && (slide.level != AlbumLevel.UNDEFINED)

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
                    iconRes = R.drawable.album,
                )
            }

            Spacer(modifier = Modifier.height(26.dp))

            if (!hasAlbum) {
                AnimatedContent(
                    isVisible = isContentVisible,
                    delay = 200,
                    animationType = AnimationType.SLIDE_AND_FADE,
                ) {
                    RewindEmptyStateCard(
                        title = stringResource(slide.level.title),
                        subtitle = stringResource(slide.level.goal),
                        accent = accents.primary,
                        iconRes = R.drawable.album,
                    )
                }
            } else {
                AnimatedContent(
                    isVisible = isContentVisible,
                    delay = 180,
                    animationType = AnimationType.SPRING_SCALE_IN,
                ) {
                    RewindArtworkFrame(
                        model = slide.albumArtUri.toString().toThumbnail(1200),
                        contentDescription = slide.albumTitle,
                        accent = accents.primary,
                        placeholderIconRes = R.drawable.album,
                        sizeFraction = 0.62f,
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                AnimatedContent(isVisible = isContentVisible, delay = 280) {
                    Text(
                        text = slide.albumTitle,
                        fontFamily = AtelierType.display.fontFamily,
                        color = RewindTextPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.6).sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (slide.artistName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))

                    AnimatedContent(isVisible = isContentVisible, delay = 360) {
                        Text(
                            text = slide.artistName,
                            style = AtelierType.section.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = RewindTextSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
                            stringResource(slide.level.goal, slide.minutesListened),
                            slide.minutesListened,
                        ),
                        description = stringResource(slide.level.description),
                        accent = accents.primary,
                        minutesValue = slide.minutesListened,
                        isVisible = isContentVisible,
                    )
                }
            }
        }
    }
}
