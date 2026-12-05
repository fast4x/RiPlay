package it.fast4x.riplay.extensions.rewind.slides

import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.extensions.rewind.utils.safeShaderBackground
import com.mikepenz.hypnoticcanvas.shaders.GradientFlow
import it.fast4x.riplay.R
import it.fast4x.riplay.extensions.listenerlevel.AnnualLevelChart
import it.fast4x.riplay.extensions.listenerlevel.AnnualListenerLevel
import it.fast4x.riplay.extensions.rewind.data.AnimatedContent
import it.fast4x.riplay.extensions.rewind.data.AnimationType
import it.fast4x.riplay.extensions.rewind.data.RewindSlide
import it.fast4x.riplay.extensions.rewind.data.slideTitleFontSize
import it.fast4x.riplay.extensions.visualbitmap.VisualBitmapCreator
import it.fast4x.riplay.ui.items.SongItem
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.px
import kotlinx.coroutines.delay


@Composable
fun AnnualListenerSlide(slide: RewindSlide.AnnualListener, isPageActive: Boolean = false) {

        var isContentVisible by remember { mutableStateOf(false) }

        LaunchedEffect(isPageActive) {
            if (isPageActive) {
                delay(100)
                isContentVisible = true
            } else {
                isContentVisible = false
            }
        }

        // The badge is computed from the minutes of the selected year, not from the
        // current year (as annualListenerLevel() did): the previous implementation
        // always showed the level of the ongoing year.
        val level = remember(slide.minutesListened) {
            AnnualListenerLevel.getLevelByMinutes(slide.minutesListened.toInt())
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeShaderBackground(
                    shader = GradientFlow,
                    fallbackBrush = slide.backgroundBrush
                ),
            contentAlignment = Alignment.Center
        ) {

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {

                AnimatedContent(
                    isVisible = isContentVisible,
                    delay = 500,
                    animationType = AnimationType.SPRING_SCALE_IN
                ) {
                    Text(
                        text = slide.title,
                        color = Color.White,
                        fontSize = slideTitleFontSize,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                AnimatedContent(
                    isVisible = isContentVisible,
                    delay = 500,
                    animationType = AnimationType.SLIDE_FROM_UP
                ) {
                    Text(
                        text = "Your Badge ${slide.year}",
                        color = Color.White,
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                AnimatedContent(
                    isVisible = isContentVisible,
                    delay = 500,
                    animationType = AnimationType.SLIDE_FROM_UP
                ) {
                    Text(
                        text = stringResource(R.string.rw_minutes, slide.minutesListened.toString()),
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }

                AnimatedContent(
                    isVisible = isContentVisible,
                    delay = 500,
                    animationType = AnimationType.SLIDE_FROM_UP
                ) {
                    Column {
                        AnnualLevelChart(level = level)
                    }
                }


            }
        }

}