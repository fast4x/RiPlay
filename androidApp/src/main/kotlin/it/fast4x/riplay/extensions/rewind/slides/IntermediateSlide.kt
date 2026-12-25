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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.R
import it.fast4x.riplay.extensions.rewind.data.AnimatedContent
import it.fast4x.riplay.extensions.rewind.data.AnimationType
import it.fast4x.riplay.extensions.rewind.data.RewindSlide
import it.fast4x.riplay.extensions.rewind.ui.RewindClockRingStat
import it.fast4x.riplay.extensions.rewind.ui.RewindFocusedStat
import it.fast4x.riplay.extensions.rewind.ui.RewindPillBadge
import it.fast4x.riplay.extensions.rewind.ui.RewindSlideBackdrop
import it.fast4x.riplay.extensions.rewind.ui.RewindSlideContent
import it.fast4x.riplay.extensions.rewind.ui.RewindTextMuted
import it.fast4x.riplay.extensions.rewind.ui.RewindTextPrimary
import it.fast4x.riplay.extensions.rewind.ui.extractMetricParts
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
    val primaryParts = remember(slide.message) { extractMetricParts(slide.message) }
    val secondaryParts = remember(slide.message1) { extractMetricParts(slide.message1) }
    val hasNumericData = primaryParts.numericValue != null ||
        primaryParts.isClockTime ||
        secondaryParts.numericValue != null
    val isChapterIntro = slide.subMessage.isNotBlank() &&
        slide.subMessage1.isNotBlank() &&
        !hasNumericData
    val isPeakHourSlide = !isChapterIntro && primaryParts.isClockTime && primaryParts.clockHour != null

    // Split chapter headline (e.g. "your NUMBERS", "your TOP", "your HISTORY", "your BADGE")
    // into stacked lead line + oversized hero word.
    val headlineWords = remember(slide.subMessage) {
        slide.subMessage.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    }
    val leadLine = remember(headlineWords) {
        if (headlineWords.size >= 2) headlineWords.dropLast(1).joinToString(" ") else ""
    }
    val heroWord = remember(headlineWords, slide.subMessage) {
        if (headlineWords.isNotEmpty()) headlineWords.last() else slide.subMessage.trim()
    }

    val infiniteTransition = rememberInfiniteTransition(label = "intermediateMotion")
    val posterRingScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "posterRingScale",
    )

    val displayBrush = remember(accentPair) {
        Brush.verticalGradient(
            colors = listOf(Color.White, Color(0xFFF3F4F6), accentPair.primary.copy(alpha = 0.88f))
        )
    }

    RewindSlideBackdrop(
        accent = accentPair.primary,
        secondary = accentPair.secondary,
        year = slide.year,
        isActive = isPageActive,
        animated = true,
    ) {
        RewindSlideContent(
            scrollable = true,
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                AnimatedContent(
                    isVisible = isContentVisible,
                    delay = 60,
                    animationType = AnimationType.SCALE_AND_FADE,
                ) {
                    RewindPillBadge(
                        text = slide.title,
                        accent = accentPair.primary,
                        iconRes = if (isChapterIntro) R.drawable.sparkles else null,
                    )
                }

                Spacer(modifier = Modifier.height(if (isChapterIntro) 24.dp else 30.dp))

                when {
                    isChapterIntro -> {
                        // Editorial chapter poster framed by a subtle breathing halo ring
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(250.dp)
                                    .graphicsLayer {
                                        scaleX = posterRingScale
                                        scaleY = posterRingScale
                                    }
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                accentPair.primary.copy(alpha = 0.14f),
                                                accentPair.secondary.copy(alpha = 0.05f),
                                                Color.Transparent,
                                            )
                                        )
                                    )
                                    .border(
                                        width = 1.dp,
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                accentPair.primary.copy(alpha = 0.28f),
                                                Color.White.copy(alpha = 0.04f),
                                            )
                                        ),
                                        shape = CircleShape,
                                    )
                            )

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                            ) {
                                AnimatedContent(
                                    isVisible = isContentVisible,
                                    delay = 140,
                                    animationType = AnimationType.SLIDE_AND_FADE,
                                ) {
                                    Text(
                                        text = slide.message.trim().uppercase(),
                                        style = AtelierType.overline.copy(
                                            fontSize = 11.5.sp,
                                            letterSpacing = 3.2.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = accentPair.primary.copy(alpha = 0.90f),
                                        textAlign = TextAlign.Center,
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                if (leadLine.isNotEmpty()) {
                                    AnimatedContent(
                                        isVisible = isContentVisible,
                                        delay = 220,
                                        animationType = AnimationType.SLIDE_AND_FADE,
                                    ) {
                                        Text(
                                            text = leadLine,
                                            style = TextStyle(
                                                fontFamily = AtelierType.display.fontFamily,
                                                fontSize = 30.sp,
                                                fontWeight = FontWeight.Medium,
                                                letterSpacing = 0.8.sp,
                                                color = RewindTextPrimary.copy(alpha = 0.82f),
                                            ),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                }

                                AnimatedContent(
                                    isVisible = isContentVisible,
                                    delay = 300,
                                    animationType = AnimationType.SPRING_SCALE_IN,
                                ) {
                                    Text(
                                        text = heroWord,
                                        style = TextStyle(
                                            fontFamily = AtelierType.display.fontFamily,
                                            fontSize = 64.sp,
                                            fontWeight = FontWeight.Black,
                                            lineHeight = 66.sp,
                                            letterSpacing = (-2.2).sp,
                                            brush = displayBrush,
                                        ),
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        autoSize = TextAutoSize.StepBased(
                                            minFontSize = 30.sp,
                                            maxFontSize = 64.sp,
                                        ),
                                    )
                                }

                                Spacer(modifier = Modifier.height(22.dp))

                                AnimatedContent(
                                    isVisible = isContentVisible,
                                    delay = 400,
                                    animationType = AnimationType.SCALE_AND_FADE,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(52.dp)
                                            .height(3.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(accentPair.primary, accentPair.secondary)
                                                )
                                            )
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        AnimatedContent(
                            isVisible = isContentVisible,
                            delay = 480,
                            animationType = AnimationType.SLIDE_AND_FADE,
                        ) {
                            Text(
                                text = slide.message1.trim(),
                                style = AtelierType.overline.copy(
                                    fontSize = 11.5.sp,
                                    letterSpacing = 1.8.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = RewindTextMuted,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        AnimatedContent(
                            isVisible = isContentVisible,
                            delay = 560,
                            animationType = AnimationType.SLIDE_AND_FADE,
                        ) {
                            Text(
                                text = slide.subMessage1.trim(),
                                fontFamily = AtelierType.display.fontFamily,
                                color = RewindTextPrimary.copy(alpha = 0.94f),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 24.sp),
                            )
                        }
                    }

                    isPeakHourSlide -> {
                        // Minimal radial 24h dial filling clockwise up to the exact favourite hour/minute
                        AnimatedContent(
                            isVisible = isContentVisible,
                            delay = 180,
                            animationType = AnimationType.SPRING_SCALE_IN,
                        ) {
                            RewindClockRingStat(
                                timeText = primaryParts.valueText,
                                hour = primaryParts.clockHour,
                                minute = primaryParts.clockMinute ?: 0,
                                label = slide.subMessage,
                                accent = accentPair.primary,
                                secondary = accentPair.secondary,
                                isVisible = isContentVisible,
                            )
                        }

                        if (slide.message1.isNotBlank()) {
                            Spacer(modifier = Modifier.height(24.dp))

                            AnimatedContent(
                                isVisible = isContentVisible,
                                delay = 360,
                                animationType = AnimationType.SCALE_AND_FADE,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(36.dp)
                                        .height(1.dp)
                                        .background(Color.White.copy(alpha = 0.16f))
                                )
                            }

                            Spacer(modifier = Modifier.height(22.dp))

                            AnimatedContent(
                                isVisible = isContentVisible,
                                delay = 440,
                                animationType = AnimationType.SLIDE_AND_FADE,
                            ) {
                                RewindFocusedStat(
                                    valueText = secondaryParts.valueText,
                                    unit = secondaryParts.unit.ifBlank { slide.subMessage1 },
                                    numericValue = secondaryParts.numericValue,
                                    kicker = secondaryParts.prefix,
                                    accent = accentPair.secondary,
                                    secondary = accentPair.primary,
                                    isVisible = isContentVisible,
                                    valueFontSize = 54.sp,
                                    unitFontSize = 11.sp,
                                    countUpDelayMillis = 360,
                                    showAnchorRule = false,
                                )
                            }
                        }
                    }

                    else -> {
                        // Open, borderless dual-stat monument (Totals & Year in Numbers)
                        AnimatedContent(
                            isVisible = isContentVisible,
                            delay = 180,
                            animationType = AnimationType.SPRING_SCALE_IN,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                            ) {
                                RewindFocusedStat(
                                    valueText = primaryParts.valueText,
                                    unit = primaryParts.unit,
                                    numericValue = primaryParts.numericValue,
                                    kicker = primaryParts.prefix,
                                    accent = accentPair.primary,
                                    secondary = accentPair.secondary,
                                    isVisible = isContentVisible,
                                    valueFontSize = 86.sp,
                                    unitFontSize = 12.5.sp,
                                    countUpDelayMillis = 160,
                                    showAnchorRule = true,
                                )
                                if (slide.subMessage.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = slide.subMessage.trim().uppercase(),
                                        style = AtelierType.overline.copy(
                                            fontSize = 10.5.sp,
                                            letterSpacing = 1.6.sp,
                                        ),
                                        color = RewindTextMuted,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }

                        if (slide.message1.isNotBlank()) {
                            Spacer(modifier = Modifier.height(34.dp))

                            AnimatedContent(
                                isVisible = isContentVisible,
                                delay = 360,
                                animationType = AnimationType.SLIDE_AND_FADE,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp),
                                ) {
                                    RewindFocusedStat(
                                        valueText = secondaryParts.valueText,
                                        unit = secondaryParts.unit,
                                        numericValue = secondaryParts.numericValue,
                                        kicker = secondaryParts.prefix,
                                        accent = accentPair.secondary,
                                        secondary = accentPair.primary,
                                        isVisible = isContentVisible,
                                        valueFontSize = 54.sp,
                                        unitFontSize = 11.5.sp,
                                        countUpDelayMillis = 360,
                                        showAnchorRule = false,
                                    )
                                    if (slide.subMessage1.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = slide.subMessage1.trim().uppercase(),
                                            style = AtelierType.overline.copy(
                                                fontSize = 10.sp,
                                                letterSpacing = 1.6.sp,
                                            ),
                                            color = RewindTextMuted,
                                            textAlign = TextAlign.Center,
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
}
