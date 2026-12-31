package it.fast4x.riplay.ui.components.themed

import it.fast4x.riplay.ui.components.atelier.AtelierType

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.enums.GenericMenuItem
import it.fast4x.riplay.ui.styling.Motion
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.drawCircle

@Composable
fun EnumsMenu(
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
    title: String,
    titleSecondary: String? = null,
    selectedValue: GenericMenuItem,
    values: List<GenericMenuItem>,
    onValueSelected: (GenericMenuItem) -> Unit,
    valueText: @Composable (GenericMenuItem) -> String = { it.toString() },
    hideSelectedIndicator: Boolean = false
) {
    val colorPalette = colorPalette()

    Column(
        modifier = modifier
            .padding(all = 10.dp)
            .background(color = colorPalette.background1, shape = RoundedCornerShape(8.dp))
            .padding(vertical = 16.dp)
    ) {
        BasicText(
            text = title,
            style = AtelierType.cardTitle.copy(color = colorPalette().text),
            modifier = Modifier
                .padding(vertical = 8.dp, horizontal = 24.dp)
        )
        if (titleSecondary != null) {
            BasicText(
                text = titleSecondary,
                style = AtelierType.label.copy(color = colorPalette().text),
                modifier = Modifier
                    .padding(vertical = 8.dp, horizontal = 24.dp)
            )
        }
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
        ) {
            values.forEach { value ->
                val rowInteraction = remember { MutableInteractionSource() }
                val rowPressed by rowInteraction.collectIsPressedAsState()
                val rowScale by animateFloatAsState(
                    targetValue = if (rowPressed) 0.985f else 1f,
                    animationSpec = Motion.smoothSpring(
                        dampingRatio = 0.7f,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "enumRowScale"
                )
                val rowBackground by animateColorAsState(
                    targetValue = if (rowPressed) colorPalette.text.copy(alpha = 0.10f)
                    else Color.Transparent,
                    animationSpec = Motion.enterTween<Color>(durationMillis = Motion.quick),
                    label = "enumRowBg"
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = rowScale
                            scaleY = rowScale
                        }
                        .clip(RoundedCornerShape(10.dp))
                        .background(rowBackground, RoundedCornerShape(10.dp))
                        .clickable(
                            interactionSource = rowInteraction,
                            indication = LocalIndication.current
                        ) {
                            onDismiss()
                            onValueSelected(value)
                        }
                        .padding(vertical = 12.dp, horizontal = 24.dp)
                        .fillMaxWidth()
                ) {
                    if (!hideSelectedIndicator) {
                        if (selectedValue.titleId == value.titleId) {
                            Canvas(
                                modifier = Modifier
                                    .size(18.dp)
                                    .background(
                                        color = colorPalette.accent,
                                        shape = CircleShape
                                    )
                            ) {
                                drawCircle(
                                    color = colorPalette.onAccent,
                                    radius = 4.dp.toPx(),
                                    center = size.center,
                                    shadow = Shadow(
                                        color = Color.Black.copy(alpha = 0.4f),
                                        blurRadius = 4.dp.toPx(),
                                        offset = Offset(x = 0f, y = 1.dp.toPx())
                                    )
                                )
                            }
                        } else {
                            Spacer(
                                modifier = Modifier
                                    .size(18.dp)
                                    .border(
                                        width = 1.dp,
                                        color = colorPalette.textDisabled,
                                        shape = CircleShape
                                    )
                            )
                        }
                    }

                    Image(
                        painter = painterResource(value.iconId),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(colorPalette().text),
                        modifier = Modifier
                            .size(15.dp)
                    )

                    BasicText(
                        text = valueText(value),
                        style = AtelierType.body.copy(color = colorPalette().text)
                    )
                }
            }
        }

    }

}