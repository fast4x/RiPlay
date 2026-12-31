package it.fast4x.riplay.ui.components.themed

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextOverflow
import it.fast4x.riplay.ui.components.atelier.AtelierType
import it.fast4x.riplay.ui.components.atelier.atelierShapes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.fast4x.environment.Environment
import it.fast4x.riplay.LocalAppearanceSettingsManager
import it.fast4x.riplay.utils.colorPalette
import kotlin.random.Random

@Composable
fun ChipItemColored(
    chip: Environment.Chip,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(atelierShapes().artwork)
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberAndroidPressScale(
        interactionSource = interactionSource,
        pressedScale = 0.96f
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .width(160.dp)
            .height(50.dp)
            .clip(shape)
            .background(colorPalette().background1)
            .border(1.dp, colorPalette().text.copy(alpha = 0.08f), shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current
            ) { onClick() }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        BasicText(
            text = chip.title,
            style = AtelierType.label.copy(color = colorPalette().text),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun ChipGridItemColored(
    chip: Environment.Chip,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    thumbnailSizeDp: Dp
) {
    val appearanceSettingsManager = LocalAppearanceSettingsManager.current
    val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    val thumbnailRoundness = appearanceSettings.thumbnailRoundness

    val stripeColor = Color(255, Random.nextInt(256), Random.nextInt(256), Random.nextInt(256))

    val chipColor by remember { derivedStateOf { stripeColor } }

    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberAndroidPressScale(
        interactionSource = interactionSource,
        pressedScale = 0.95f
    )
    Column (
        verticalArrangement = Arrangement.SpaceAround,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .size(thumbnailSizeDp,thumbnailSizeDp)
            .padding(5.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current
            ) { onClick() }

    ) {
        Row(
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize(0.9f)
                .clip(thumbnailRoundness.shape())

        ) {
            Row(
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(color = chipColor)
                    .padding(start = 10.dp)
                    .fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .background(color = colorPalette().background4)
                        .fillMaxSize()
                ) {

                    BasicText(
                        text = chip.title,
                        style = TextStyle(
                            color = colorPalette().text,
                            fontStyle = AtelierType.cardTitle.copy(color = colorPalette().text).fontStyle,
                            fontWeight = AtelierType.cardTitle.copy(color = colorPalette().text).fontWeight
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp)
                            .align(Alignment.CenterStart),
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

