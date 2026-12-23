package it.fast4x.riplay.ui.items

import it.fast4x.riplay.ui.components.atelier.AtelierType

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.times
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.ui.components.atelier.atelierShapes
import it.fast4x.riplay.utils.applyIf
import it.fast4x.riplay.utils.colorPalette

@Composable
fun RewindItem(
    thumbnailContent: @Composable BoxScope.() -> Unit,
    name: String?,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    homePage: Boolean = false,
    iconSize: Dp = 0.dp,
    alternative: Boolean = false,
    showName: Boolean = true,
    disableScrollingText: Boolean,
) {
    val colorPalette = colorPalette()
    val atelierShapeScale = atelierShapes()
    val thumbnailShape = androidx.compose.foundation.shape.RoundedCornerShape(atelierShapeScale.card)

    val localIconSize = remember(homePage, iconSize) {
        if (homePage) 0.2 * iconSize else 30.dp
    }

    val accentFilter = remember(colorPalette.accent) {
        ColorFilter.tint(colorPalette.accent)
    }

    val iconOverlayModifier = remember(localIconSize, colorPalette.text) {
        Modifier
            .padding(all = 5.dp)
            .background(colorPalette.text, CircleShape)
            .size(localIconSize)
            .padding(all = 5.dp)
    }

    val cleanName = remember(name) { name?.let { cleanPrefix(it) } }

    val infoAlignment = remember(alternative) {
        if (alternative) Alignment.CenterHorizontally else Alignment.Start
    }

    ItemContainer(
        alternative = alternative,
        thumbnailSizeDp = thumbnailSizeDp,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .clip(thumbnailShape)
                .background(color = colorPalette.background4)
                .requiredSize(thumbnailSizeDp)
        ) {
            thumbnailContent()

            if (name != null) {
                Image(
                    painter = painterResource(R.drawable.stat_year),
                    colorFilter = accentFilter,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = iconOverlayModifier
                )
            }
        }

        ItemInfoContainer(
            horizontalAlignment = infoAlignment,
            modifier = Modifier.fillMaxSize()
        ) {
            if (showName && cleanName != null) {
                BasicText(
                    text = cleanName,
                    style = AtelierType.cardTitle.copy(color = colorPalette().text),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .applyIf(!disableScrollingText) { basicMarquee(iterations = Int.MAX_VALUE) }
                )
            }
        }
    }
}

/*
@Composable
fun RewindItem(
    thumbnailContent: @Composable BoxScope.() -> Unit,
    name: String?,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    homePage: Boolean = false,
    iconSize: Dp = 0.dp,
    alternative: Boolean = false,
    showName: Boolean = true,
    disableScrollingText: Boolean,
) {
    val localIconSize = remember { if (homePage) 0.2*iconSize else 30.dp }
    ItemContainer(
        alternative = alternative,
        thumbnailSizeDp = thumbnailSizeDp,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .clip(thumbnailShape())
                .background(color = colorPalette().background4)
                .requiredSize(thumbnailSizeDp)
        ) {
            thumbnailContent()

            name?.let {
                Image(
                    painter = painterResource(R.drawable.stat_year),
                    colorFilter = ColorFilter.tint(colorPalette().accent),
                    modifier = Modifier
                        .padding(all = 5.dp)
                        .background(colorPalette().text, CircleShape)
                        .size(localIconSize)
                        .padding(all = 5.dp),
                    contentDescription = "Background Image",
                    contentScale = ContentScale.Fit
                )
            }
        }


        ItemInfoContainer(
            horizontalAlignment = if (alternative) Alignment.CenterHorizontally else Alignment.Start,
            modifier = Modifier
                .fillMaxSize()
        ) {
            if (showName)
                if (name != null) {
                    BasicText(
                        text = cleanPrefix(name),
                        style = AtelierType.cardTitle.copy(color = colorPalette().text),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .applyIf(!disableScrollingText) { basicMarquee(iterations = Int.MAX_VALUE) }
                    )
                }

        }
    }
}

 */