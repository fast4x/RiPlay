package it.fast4x.riplay.extensions.rewind.data

import androidx.compose.animation.*
import androidx.compose.animation.core.EaseOutQuart
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import it.fast4x.riplay.R

enum class AnimationType {
    SLIDE_AND_FADE,
    SCALE_AND_FADE,
    EXPAND_FROM_CENTER,
    SLIDE_FROM_UP,
    SPRING_SCALE_IN
}

@Composable
fun SequentialAnimationContainer(
    modifier: Modifier = Modifier,
    year: Int,
    content: @Composable () -> Unit
) {
    var isVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        isVisible = true
    }

    // Only the alpha is animated here: wrapping the whole slide in an
    // AnimatedVisibility composed the page from scratch at every state change,
    // which produced a visible "snap" instead of a fade.
    val alpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 600, easing = EaseOutQuart),
        label = "rewindSlideAlpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { this.alpha = alpha }
    ) {
        Box(modifier = Modifier
            .padding(horizontal = 12.dp)
            .align(Alignment.BottomCenter)
            .zIndex(2f)) {
            Text(
                text = stringResource(R.string.rw_riplay_rewind),
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Start,
                lineHeight = 60.sp,
                modifier = Modifier.padding(WindowInsets.systemBars.asPaddingValues())
            )
        }
        content()
    }
}

@Composable
fun AnimatedContent(
    isVisible: Boolean,
    delay: Int,
    wide: Boolean = false,
    animationType: AnimationType = AnimationType.SLIDE_AND_FADE,
    content: @Composable () -> Unit
) {
    // The delay was previously ignored: every element of a slide appeared at the
    // same time. It is now used to show the content in sequence.
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(isVisible, delay) {
        if (isVisible && delay > 0) {
            kotlinx.coroutines.delay(delay.toLong())
        }
        visible = isVisible
    }

    // The space of the content is always reserved and only alpha/scale/translation
    // are animated (draw phase): an AnimatedVisibility modified the layout at every
    // frame, forcing the auto sized texts to be measured again and again, which made
    // the "slide from up" animations visibly stutter.
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (visible) {
            when (animationType) {
                AnimationType.SPRING_SCALE_IN -> spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
                else -> tween(durationMillis = 450, easing = FastOutSlowInEasing)
            }
        } else {
            tween(durationMillis = 220)
        },
        label = "rewindContent"
    )

    Box(
        modifier = Modifier
            .padding(horizontal = if (wide) 0.dp else 12.dp)
            .graphicsLayer {
                alpha = progress.coerceIn(0f, 1f)
                when (animationType) {
                    AnimationType.SLIDE_AND_FADE ->
                        translationX = size.width * (1f - progress)
                    AnimationType.SLIDE_FROM_UP ->
                        translationY = -size.height * (1f - progress)
                    AnimationType.SCALE_AND_FADE -> {
                        val currentScale = 0.6f + 0.4f * progress
                        scaleX = currentScale
                        scaleY = currentScale
                    }
                    AnimationType.EXPAND_FROM_CENTER -> {
                        val currentScale = 0.01f + 0.99f * progress
                        scaleX = currentScale
                        scaleY = currentScale
                    }
                    AnimationType.SPRING_SCALE_IN -> {
                        val currentScale = 0.7f + 0.3f * progress
                        scaleX = currentScale
                        scaleY = currentScale
                    }
                }
            }
    ) {
        content()
    }
}

