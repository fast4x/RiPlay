package it.fast4x.riplay.ui.items

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.ui.components.atelier.AtelierType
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
    val thumbnailShape = RoundedCornerShape(atelierShapes().card)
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
        }

        if (showName && cleanName != null) {
            ItemInfoContainer(
                horizontalAlignment = infoAlignment,
                modifier = Modifier.fillMaxSize()
            ) {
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
