package it.fast4x.riplay.extensions.rewind.slides

import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.R
import it.fast4x.riplay.extensions.rewind.data.AnimatedContent
import it.fast4x.riplay.extensions.rewind.data.AnimationType
import it.fast4x.riplay.extensions.rewind.data.RewindSlide
import it.fast4x.riplay.extensions.rewind.ui.RewindGlassCard
import it.fast4x.riplay.extensions.rewind.ui.RewindPillBadge
import it.fast4x.riplay.extensions.rewind.ui.RewindSlideBackdrop
import it.fast4x.riplay.extensions.rewind.ui.RewindSlideContent
import it.fast4x.riplay.extensions.rewind.ui.RewindTextMuted
import it.fast4x.riplay.extensions.rewind.ui.RewindTextPrimary
import it.fast4x.riplay.extensions.rewind.ui.RewindTextSecondary
import it.fast4x.riplay.extensions.rewind.ui.rewindAccentForYear
import it.fast4x.riplay.ui.components.atelier.AtelierType
import it.fast4x.riplay.ui.components.atelier.atelierShapes

@Composable
fun IntroSlide(slide: RewindSlide.IntroSlide, isPageActive: Boolean) {
    var isContentVisible by remember { mutableStateOf(false) }

    LaunchedEffect(isPageActive) {
        isContentVisible = isPageActive
    }

    val accents = remember(slide.year) { rewindAccentForYear(slide.year) }

    val infiniteTransition = rememberInfiniteTransition(label = "introPulse")
    val nudge by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "nudge"
    )
    val badgeScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "badgeScale"
    )

    RewindSlideBackdrop(
        accent = accents.primary,
        secondary = accents.secondary,
        year = slide.year,
    ) {
        RewindSlideContent(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                AnimatedContent(
                    isVisible = isContentVisible,
                    delay = 0,
                    animationType = AnimationType.SPRING_SCALE_IN,
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .graphicsLayer {
                                scaleX = badgeScale
                                scaleY = badgeScale
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        accents.primary.copy(alpha = 0.28f),
                                        accents.secondary.copy(alpha = 0.20f),
                                    )
                                )
                            )
                            .border(1.dp, accents.primary.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.app_icon),
                            contentDescription = "RiPlay",
                            tint = accents.primary,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                AnimatedContent(isVisible = isContentVisible, delay = 120) {
                    RewindPillBadge(
                        text = "${stringResource(R.string.rw_riplay)} · ${stringResource(R.string.rw_rewind)}",
                        accent = accents.primary,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                AnimatedContent(
                    isVisible = isContentVisible,
                    delay = 240,
                    animationType = AnimationType.SCALE_AND_FADE,
                ) {
                    Text(
                        text = slide.year.toString(),
                        fontFamily = AtelierType.display.fontFamily,
                        color = RewindTextPrimary,
                        fontSize = 84.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-3).sp,
                        lineHeight = 86.sp,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                AnimatedContent(isVisible = isContentVisible, delay = 360) {
                    Text(
                        text = stringResource(R.string.your_in_music, slide.year),
                        style = AtelierType.section.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = accents.primary,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                AnimatedContent(isVisible = isContentVisible, delay = 520) {
                    RewindGlassCard(contentPadding = 20.dp) {
                        Text(
                            text = stringResource(
                                R.string.rw_your_listening_your_discoveries_your_obsessions_get_ready_to_relive_your_most_unforgettable_musical_moments
                            ),
                            style = AtelierType.body.copy(fontSize = 15.sp, lineHeight = 22.sp),
                            color = RewindTextPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(atelierShapes().artwork))
                                .background(Color.White.copy(alpha = 0.06f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.information_circle),
                                contentDescription = null,
                                tint = accents.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = stringResource(
                                    R.string.rw_remember_your_privacy_is_respected_all_data_used_is_only_in_your_device_and_managed_by_you
                                ),
                                style = AtelierType.caption.copy(lineHeight = 16.sp),
                                color = RewindTextSecondary,
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                }
            }

            AnimatedContent(isVisible = isContentVisible, delay = 720) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.rw_swipe_to_get_started),
                        style = AtelierType.label.copy(fontWeight = FontWeight.Medium),
                        color = RewindTextSecondary,
                    )
                    Icon(
                        painter = painterResource(id = R.drawable.chevron_forward),
                        contentDescription = "Scroll",
                        tint = RewindTextMuted,
                        modifier = Modifier
                            .size(16.dp)
                            .graphicsLayer { translationX = nudge },
                    )
                }
            }
        }
    }
}
