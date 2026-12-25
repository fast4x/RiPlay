package it.fast4x.riplay.extensions.rewind.data

import androidx.compose.animation.*
import androidx.compose.animation.core.EaseOutQuart
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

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
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                )
                else -> tween(durationMillis = 480, easing = FastOutSlowInEasing)
            }
        } else {
            tween(durationMillis = 180)
        },
        label = "rewindContent"
    )

    Box(
        modifier = Modifier
            .padding(horizontal = if (wide) 0.dp else 4.dp)
            .graphicsLayer {
                alpha = progress.coerceIn(0f, 1f)
                when (animationType) {
                    AnimationType.SLIDE_AND_FADE ->
                        translationY = 28.dp.toPx() * (1f - progress)
                    AnimationType.SLIDE_FROM_UP ->
                        translationY = -20.dp.toPx() * (1f - progress)
                    AnimationType.SCALE_AND_FADE -> {
                        val currentScale = 0.90f + 0.10f * progress
                        scaleX = currentScale
                        scaleY = currentScale
                    }
                    AnimationType.EXPAND_FROM_CENTER -> {
                        val currentScale = 0.85f + 0.15f * progress
                        scaleX = currentScale
                        scaleY = currentScale
                    }
                    AnimationType.SPRING_SCALE_IN -> {
                        val currentScale = 0.88f + 0.12f * progress
                        scaleX = currentScale
                        scaleY = currentScale
                    }
                }
            }
    ) {
        content()
    }
}

/**
 * Animates a numeric stat count-up smoothly from 0 to [targetValue] when [isVisible] is true.
 */
@Composable
fun rememberCountUpLong(
    targetValue: Long,
    isVisible: Boolean,
    delayMillis: Int = 200,
    durationMillis: Int = 900,
): State<Long> {
    val animatedValue = remember { mutableStateOf(0L) }
    LaunchedEffect(targetValue, isVisible) {
        if (!isVisible || targetValue <= 0L) {
            animatedValue.value = if (isVisible) targetValue else 0L
            return@LaunchedEffect
        }
        if (delayMillis > 0) {
            kotlinx.coroutines.delay(delayMillis.toLong())
        }
        val startTime = System.currentTimeMillis()
        while (true) {
            val elapsed = System.currentTimeMillis() - startTime
            val fraction = (elapsed.toFloat() / durationMillis.toFloat()).coerceIn(0f, 1f)
            // Smooth cubic easing (EaseOutCubic)
            val eased = (1.0 - Math.pow(1.0 - fraction.toDouble(), 3.0)).toFloat()
            animatedValue.value = (targetValue * eased).toLong()
            if (fraction >= 1f) {
                animatedValue.value = targetValue
                break
            }
            kotlinx.coroutines.delay(16L)
        }
    }
    return animatedValue
}


