package it.fast4x.riplay.extensions.rewind.slides

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.R
import it.fast4x.riplay.extensions.rewind.data.AnimatedContent
import it.fast4x.riplay.extensions.rewind.data.AnimationType
import it.fast4x.riplay.extensions.rewind.data.RewindSlide
import it.fast4x.riplay.extensions.rewind.ui.RewindPillBadge
import it.fast4x.riplay.extensions.rewind.ui.RewindSlideBackdrop
import it.fast4x.riplay.extensions.rewind.ui.RewindSlideContent
import it.fast4x.riplay.extensions.rewind.ui.RewindTextPrimary
import it.fast4x.riplay.extensions.rewind.ui.RewindTextSecondary
import it.fast4x.riplay.extensions.rewind.ui.rewindAccentForYear
import it.fast4x.riplay.ui.components.atelier.AtelierType

@Composable
fun OutroSlideComposable(slide: RewindSlide.OutroSlide, isPageActive: Boolean) {
    var isContentVisible by remember { mutableStateOf(false) }

    LaunchedEffect(isPageActive) {
        isContentVisible = isPageActive
    }

    val accents = remember(slide.year) { rewindAccentForYear(slide.year) }

    val infiniteTransition = rememberInfiniteTransition(label = "outroMotion")
    val haloScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "haloScale",
    )

    val titleBrush = remember(accents) {
        Brush.verticalGradient(
            colors = listOf(Color.White, Color(0xFFF3F4F6), accents.secondary.copy(alpha = 0.88f))
        )
    }

    RewindSlideBackdrop(
        accent = accents.secondary,
        secondary = accents.primary,
        year = slide.year,
        isActive = isPageActive,
        animated = true,
    ) {
        RewindSlideContent(
            scrollable = true,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Multi-ring breathing emblem mirroring IntroSlide
            AnimatedContent(
                isVisible = isContentVisible,
                delay = 0,
                animationType = AnimationType.SPRING_SCALE_IN,
            ) {
                Box(
                    modifier = Modifier.size(116.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .graphicsLayer {
                                scaleX = haloScale
                                scaleY = haloScale
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        accents.secondary.copy(alpha = 0.30f),
                                        accents.primary.copy(alpha = 0.10f),
                                        Color.Transparent,
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(86.dp)
                            .clip(CircleShape)
                            .border(1.dp, accents.secondary.copy(alpha = 0.30f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            accents.secondary.copy(alpha = 0.30f),
                                            accents.primary.copy(alpha = 0.18f),
                                        )
                                    )
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.heart),
                                contentDescription = "Heart",
                                tint = RewindTextPrimary,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            AnimatedContent(
                isVisible = isContentVisible,
                delay = 160,
                animationType = AnimationType.SPRING_SCALE_IN,
            ) {
                Text(
                    text = stringResource(R.string.rw_thank_you),
                    style = TextStyle(
                        fontFamily = AtelierType.display.fontFamily,
                        fontSize = 52.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-1.8).sp,
                        lineHeight = 54.sp,
                        brush = titleBrush,
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    autoSize = TextAutoSize.StepBased(minFontSize = 28.sp, maxFontSize = 52.sp),
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            AnimatedContent(
                isVisible = isContentVisible,
                delay = 280,
                animationType = AnimationType.SCALE_AND_FADE,
            ) {
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(listOf(accents.secondary, accents.primary))
                        )
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Open editorial closing copy (no heavy outer box)
            AnimatedContent(isVisible = isContentVisible, delay = 380) {
                Text(
                    text = stringResource(
                        R.string.rw_the_music_you_love_is_a_piece_of_you_sharing_it_is_the_best_way_to_connect_with_others
                    ),
                    style = AtelierType.body.copy(
                        fontSize = 15.5.sp,
                        lineHeight = 24.sp,
                    ),
                    color = RewindTextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            AnimatedContent(isVisible = isContentVisible, delay = 500) {
                Text(
                    text = stringResource(
                        R.string.rw_keep_listening_keep_sharing_keep_loving_never_hate_anyone
                    ),
                    style = AtelierType.section.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 24.sp,
                    ),
                    color = RewindTextPrimary.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                )
            }

            Spacer(modifier = Modifier.height(30.dp))

            AnimatedContent(isVisible = isContentVisible, delay = 620) {
                RewindPillBadge(
                    text = "${stringResource(R.string.rw_riplay)} ${stringResource(R.string.rw_rewind)} · ${slide.year}",
                    accent = accents.primary,
                    iconRes = R.drawable.app_icon,
                )
            }
        }
    }
}
