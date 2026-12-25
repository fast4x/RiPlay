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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import it.fast4x.riplay.ui.components.atelier.atelierShapes
import java.util.Locale

@Composable
fun IntroSlide(slide: RewindSlide.IntroSlide, isPageActive: Boolean) {
    var isContentVisible by remember { mutableStateOf(false) }

    LaunchedEffect(isPageActive) {
        isContentVisible = isPageActive
    }

    val accents = remember(slide.year) { rewindAccentForYear(slide.year) }

    val infiniteTransition = rememberInfiniteTransition(label = "introMotion")
    val haloScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "haloScale",
    )

    val yearBrush = remember(accents) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White,
                Color(0xFFF3F4F6),
                accents.primary.copy(alpha = 0.88f),
            )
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
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                // Multi-ring emblem with soft breathing halo
                AnimatedContent(
                    isVisible = isContentVisible,
                    delay = 0,
                    animationType = AnimationType.SPRING_SCALE_IN,
                ) {
                    Box(
                        modifier = Modifier.size(96.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .graphicsLayer {
                                    scaleX = haloScale
                                    scaleY = haloScale
                                }
                                .clip(CircleShape)
                                .border(
                                    width = 1.dp,
                                    color = accents.primary.copy(alpha = 0.28f),
                                    shape = CircleShape,
                                )
                        )
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            accents.primary.copy(alpha = 0.28f),
                                            accents.secondary.copy(alpha = 0.22f),
                                        )
                                    )
                                )
                                .border(1.2.dp, accents.primary.copy(alpha = 0.55f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.app_icon),
                                contentDescription = "RiPlay",
                                tint = RewindTextPrimary,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Crisp tracked eyebrow pill
                AnimatedContent(isVisible = isContentVisible, delay = 100) {
                    RewindPillBadge(
                        text = "${stringResource(R.string.rw_riplay)} · ${stringResource(R.string.rw_rewind)}",
                        accent = accents.primary,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Monumental gradient year numeral
                AnimatedContent(
                    isVisible = isContentVisible,
                    delay = 220,
                    animationType = AnimationType.SCALE_AND_FADE,
                ) {
                    Text(
                        text = slide.year.toString(),
                        style = TextStyle(
                            fontFamily = AtelierType.display.fontFamily,
                            brush = yearBrush,
                            fontSize = 104.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-4.5).sp,
                            lineHeight = 102.sp,
                            textAlign = TextAlign.Center,
                        ),
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 60.sp,
                            maxFontSize = 104.sp,
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Tracked uppercase sub-headline (avoids repeating the giant year above)
                AnimatedContent(isVisible = isContentVisible, delay = 340) {
                    val subtitle = stringResource(R.string.rw_your_year_in_music)
                    Text(
                        text = remember(subtitle) { subtitle.uppercase(Locale.getDefault()) },
                        style = AtelierType.overline.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 2.4.sp,
                        ),
                        color = accents.primary,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(modifier = Modifier.height(26.dp))

                // Hairline gradient rule
                AnimatedContent(
                    isVisible = isContentVisible,
                    delay = 420,
                    animationType = AnimationType.SCALE_AND_FADE,
                ) {
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(accents.primary, accents.secondary)
                                )
                            )
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Open editorial narrative copy: tracked uppercase rhythm lines separated
                // cleanly from the sentence-case closing invitation.
                AnimatedContent(isVisible = isContentVisible, delay = 500) {
                    val rawCopy = stringResource(
                        R.string.rw_your_listening_your_discoveries_your_obsessions_get_ready_to_relive_your_most_unforgettable_musical_moments
                    )
                    val lines = remember(rawCopy) {
                        rawCopy.split('\n').map(String::trim).filter(String::isNotEmpty)
                    }
                    val beatLines = remember(lines) {
                        if (lines.size > 1) lines.dropLast(1) else emptyList()
                    }
                    val closingLine = remember(lines, rawCopy) {
                        lines.lastOrNull() ?: rawCopy
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                    ) {
                        if (beatLines.isNotEmpty()) {
                            Text(
                                text = remember(beatLines) {
                                    beatLines.joinToString("\n") { it.uppercase(Locale.getDefault()) }
                                },
                                style = AtelierType.overline.copy(
                                    fontSize = 12.sp,
                                    lineHeight = 22.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.6.sp,
                                ),
                                color = RewindTextPrimary.copy(alpha = 0.88f),
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                        Text(
                            text = closingLine,
                            style = AtelierType.body.copy(
                                fontSize = 15.sp,
                                lineHeight = 23.sp,
                                fontWeight = FontWeight.Normal,
                            ),
                            color = RewindTextSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Single-tier frosted privacy note
                AnimatedContent(isVisible = isContentVisible, delay = 620) {
                    val privacyShape = RoundedCornerShape(atelierShapes().artwork)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(privacyShape)
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), privacyShape)
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.information_circle),
                            contentDescription = null,
                            tint = accents.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(
                                R.string.rw_remember_your_privacy_is_respected_all_data_used_is_only_in_your_device_and_managed_by_you
                            ),
                            style = AtelierType.caption.copy(
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Normal,
                            ),
                            color = RewindTextSecondary,
                            textAlign = TextAlign.Start,
                        )
                    }
                }
            }
        }
    }
}
