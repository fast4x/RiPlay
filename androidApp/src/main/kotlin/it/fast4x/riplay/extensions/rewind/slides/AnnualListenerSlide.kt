package it.fast4x.riplay.extensions.rewind.slides

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.R
import it.fast4x.riplay.extensions.listenerlevel.AnnualListenerLevel
import it.fast4x.riplay.extensions.listenerlevel.ListenerBadge
import it.fast4x.riplay.extensions.rewind.data.AnimatedContent
import it.fast4x.riplay.extensions.rewind.data.AnimationType
import it.fast4x.riplay.extensions.rewind.data.RewindSlide
import it.fast4x.riplay.extensions.rewind.ui.RewindFocusedStat
import it.fast4x.riplay.extensions.rewind.ui.RewindPillBadge
import it.fast4x.riplay.extensions.rewind.ui.RewindSlideBackdrop
import it.fast4x.riplay.extensions.rewind.ui.RewindSlideContent
import it.fast4x.riplay.extensions.rewind.ui.RewindTextMuted
import it.fast4x.riplay.extensions.rewind.ui.RewindTextPrimary
import it.fast4x.riplay.extensions.rewind.ui.RewindTextSecondary
import it.fast4x.riplay.extensions.rewind.ui.rewindAccentForYear
import it.fast4x.riplay.ui.components.atelier.AtelierType
import it.fast4x.riplay.ui.components.atelier.atelierShapes
import kotlinx.coroutines.delay

@Composable
fun AnnualListenerSlide(slide: RewindSlide.AnnualListener, isPageActive: Boolean = false) {
    var isContentVisible by remember { mutableStateOf(false) }

    LaunchedEffect(isPageActive) {
        if (isPageActive) {
            delay(80)
            isContentVisible = true
        } else {
            isContentVisible = false
        }
    }

    val accents = remember(slide.year) { rewindAccentForYear(slide.year) }
    val minutes = remember(slide.minutesListened) {
        slide.minutesListened.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
    }
    val level = remember(minutes) { AnnualListenerLevel.getLevelByMinutes(minutes) }
    val targetProgress = remember(minutes) { AnnualListenerLevel.getProgressInLevel(minutes) }
    val animatedProgress by animateFloatAsState(
        targetValue = if (isContentVisible) targetProgress else 0f,
        animationSpec = tween(durationMillis = 850, delayMillis = 320, easing = FastOutSlowInEasing),
        label = "annualLevelProgress",
    )

    val titleBrush = remember(accents) {
        Brush.verticalGradient(
            colors = listOf(Color.White, Color(0xFFF3F4F6), accents.primary.copy(alpha = 0.88f))
        )
    }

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
                    iconRes = R.drawable.trophy,
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            AnimatedContent(
                isVisible = isContentVisible,
                delay = 160,
                animationType = AnimationType.SPRING_SCALE_IN,
            ) {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(
                                        level.colors.firstOrNull()?.copy(alpha = 0.45f)
                                            ?: accents.primary.copy(alpha = 0.42f),
                                        Color.Transparent,
                                    )
                                ),
                                radius = size.maxDimension * 0.72f,
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    ListenerBadge(
                        size = 92,
                        icon = level.icon,
                        color = Color.White,
                        borderBrush = Brush.linearGradient(level.colors),
                        borderWidth = 4,
                        shadowElevation = 16,
                        shape = CircleShape,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            AnimatedContent(
                isVisible = isContentVisible,
                delay = 260,
                animationType = AnimationType.SLIDE_AND_FADE,
            ) {
                Text(
                    text = level.levelName,
                    style = TextStyle(
                        fontFamily = AtelierType.display.fontFamily,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.8).sp,
                        brush = titleBrush,
                    ),
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Open, focused tabular minutes hero readout
            AnimatedContent(
                isVisible = isContentVisible,
                delay = 340,
                animationType = AnimationType.SPRING_SCALE_IN,
            ) {
                RewindFocusedStat(
                    valueText = slide.minutesListened.toString(),
                    unit = "MIN",
                    numericValue = slide.minutesListened,
                    accent = accents.primary,
                    secondary = accents.secondary,
                    isVisible = isContentVisible,
                    valueFontSize = 62.sp,
                    unitFontSize = 11.5.sp,
                    countUpDelayMillis = 280,
                    showAnchorRule = false,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            AnimatedContent(
                isVisible = isContentVisible,
                delay = 420,
                animationType = AnimationType.SLIDE_AND_FADE,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = level.levelDescription,
                        style = AtelierType.body.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                        ),
                        color = RewindTextSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    // Sleek full-width progress bar directly on the canvas
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(accents.primary, accents.secondary)
                                    )
                                )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Minimal open tier ladder highlighting the earned tier
            AnimatedContent(
                isVisible = isContentVisible,
                delay = 520,
                animationType = AnimationType.SLIDE_AND_FADE,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    AnnualListenerLevel.entries.forEach { entry ->
                        val isEarned = entry == level
                        val isUnlocked = entry.ordinal <= level.ordinal
                        val rowShape = RoundedCornerShape(atelierShapes().artworkSmall)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .background(
                                    if (isEarned) accents.primary.copy(alpha = 0.14f)
                                    else Color.Transparent
                                )
                                .border(
                                    width = if (isEarned) 1.dp else 0.dp,
                                    color = if (isEarned) accents.primary.copy(alpha = 0.36f)
                                    else Color.Transparent,
                                    shape = rowShape,
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isEarned -> accents.primary
                                            isUnlocked -> Color.White.copy(alpha = 0.50f)
                                            else -> Color.White.copy(alpha = 0.14f)
                                        }
                                    )
                            )
                            Text(
                                text = entry.levelName,
                                style = AtelierType.label.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isEarned) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = when {
                                    isEarned -> RewindTextPrimary
                                    isUnlocked -> RewindTextSecondary
                                    else -> RewindTextMuted
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isEarned) {
                                Text(
                                    text = slide.year.toString(),
                                    style = TextStyle(
                                        fontFamily = AtelierType.display.fontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                        color = accents.primary,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
