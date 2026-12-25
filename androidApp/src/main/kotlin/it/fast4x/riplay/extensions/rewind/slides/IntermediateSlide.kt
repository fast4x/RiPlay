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
import kotlinx.coroutines.delay

@Composable
fun IntermediateSlide(slide: RewindSlide.Intermediate, isPageActive: Boolean = false) {
    var isContentVisible by remember { mutableStateOf(false) }

    LaunchedEffect(isPageActive) {
        if (isPageActive) {
            delay(80)
            isContentVisible = true
        } else {
            isContentVisible = false
        }
    }

    // Shift palette subtly per title so consecutive stat/chapter slides feel varied yet cohesive
    val accentPair = remember(slide.year, slide.title) {
        rewindAccentForYear(slide.year + slide.title.hashCode().and(0xFF))
    }
    val isChapterIntro = slide.subMessage.isNotBlank() && slide.subMessage1.isNotBlank()

    val infiniteTransition = rememberInfiniteTransition(label = "swipeCue")
    val nudge by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = EaseInOutCubic),
            repeatMode = RepeatMode.Reverse
        ),
        label = "nudge"
    )

    RewindSlideBackdrop(
        accent = accentPair.primary,
        secondary = accentPair.secondary,
        year = slide.year,
    ) {
        RewindSlideContent(
            scrollable = true,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                AnimatedContent(
                    isVisible = isContentVisible,
                    delay = 100,
                    animationType = AnimationType.SCALE_AND_FADE,
                ) {
                    RewindPillBadge(
                        text = slide.title,
                        accent = accentPair.primary,
                        iconRes = R.drawable.sparkles,
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                if (isChapterIntro) {
                    // Editorial chapter transition poster layout
                    AnimatedContent(
                        isVisible = isContentVisible,
                        delay = 220,
                        animationType = AnimationType.SLIDE_AND_FADE,
                    ) {
                        Text(
                            text = slide.message,
                            fontFamily = AtelierType.display.fontFamily,
                            color = RewindTextPrimary,
                            fontSize = 42.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 46.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 42.sp),
                        )
                    }
                    AnimatedContent(
                        isVisible = isContentVisible,
                        delay = 320,
                        animationType = AnimationType.SLIDE_AND_FADE,
                    ) {
                        Text(
                            text = slide.subMessage,
                            fontFamily = AtelierType.display.fontFamily,
                            color = accentPair.primary,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 38.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 32.sp),
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    AnimatedContent(
                        isVisible = isContentVisible,
                        delay = 420,
                        animationType = AnimationType.SCALE_AND_FADE,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(56.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(accentPair.primary, accentPair.secondary)
                                    )
                                )
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    AnimatedContent(
                        isVisible = isContentVisible,
                        delay = 520,
                        animationType = AnimationType.SLIDE_AND_FADE,
                    ) {
                        Text(
                            text = slide.message1,
                            fontFamily = AtelierType.display.fontFamily,
                            color = RewindTextSecondary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = 24.sp),
                        )
                    }
                    AnimatedContent(
                        isVisible = isContentVisible,
                        delay = 620,
                        animationType = AnimationType.SLIDE_AND_FADE,
                    ) {
                        Text(
                            text = slide.subMessage1,
                            fontFamily = AtelierType.display.fontFamily,
                            color = RewindTextPrimary,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 30.sp),
                        )
                    }
                } else {
                    // Metric spotlight cards layout
                    AnimatedContent(
                        isVisible = isContentVisible,
                        delay = 220,
                        animationType = AnimationType.SPRING_SCALE_IN,
                    ) {
                        StatHighlightCard(
                            primaryText = slide.message,
                            secondaryText = slide.subMessage,
                            accent = accentPair.primary,
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    AnimatedContent(
                        isVisible = isContentVisible,
                        delay = 380,
                        animationType = AnimationType.SPRING_SCALE_IN,
                    ) {
                        StatHighlightCard(
                            primaryText = slide.message1,
                            secondaryText = slide.subMessage1,
                            accent = accentPair.secondary,
                        )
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
                        text = stringResource(R.string.rw_swipe_to_continue),
                        style = AtelierType.label.copy(fontWeight = FontWeight.Medium),
                        color = RewindTextSecondary,
                    )
                    Icon(
                        painter = painterResource(id = R.drawable.chevron_forward),
                        contentDescription = "Swipe",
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

@Composable
private fun StatHighlightCard(
    primaryText: String,
    secondaryText: String,
    accent: Color,
) {
    RewindGlassCard(
        accentBorder = accent,
        contentPadding = 24.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = primaryText,
                fontFamily = AtelierType.display.fontFamily,
                color = RewindTextPrimary,
                fontSize = 38.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1).sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 38.sp),
            )
            if (secondaryText.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = secondaryText,
                    style = AtelierType.body.copy(fontWeight = FontWeight.Medium),
                    color = accent,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
