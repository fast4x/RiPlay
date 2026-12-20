package it.fast4x.riplay.ui.items

import it.fast4x.riplay.ui.components.atelier.AtelierType

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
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
import coil.compose.AsyncImage
import it.fast4x.environment.Environment
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.data.models.Album
import it.fast4x.riplay.ui.components.themed.TextPlaceholder
import it.fast4x.riplay.ui.components.themed.AiArtistBadge
import it.fast4x.riplay.ui.styling.shimmer
import it.fast4x.riplay.utils.applyIf
import it.fast4x.riplay.commonutils.toThumbnail
import it.fast4x.riplay.ui.styling.youtubeItemTintColor
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.thumbnailShape

@Composable
fun AlbumItem(
    album: Album,
    thumbnailSizePx: Int,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    homePage: Boolean = false,
    iconSize: Dp = 0.dp,
    alternative: Boolean = false,
    yearCentered: Boolean = true,
    showAuthors: Boolean = false,
    disableScrollingText: Boolean,
    isYoutubeAlbum: Boolean = false
) {
    AlbumItem(
        thumbnailUrl = album.thumbnailUrl,
        title = album.title,
        authors = album.authorsText,
        year = album.year,
        yearCentered = yearCentered,
        thumbnailSizePx = thumbnailSizePx,
        thumbnailSizeDp = thumbnailSizeDp,
        homePage = homePage,
        iconSize = iconSize,
        alternative = alternative,
        showAuthors = showAuthors,
        modifier = modifier,
        disableScrollingText = disableScrollingText,
        isYoutubeAlbum = isYoutubeAlbum
    )
}

@Composable
fun AlbumItem(
    album: Environment.AlbumItem,
    thumbnailSizePx: Int,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    alternative: Boolean = false,
    yearCentered: Boolean? = true,
    showAuthors: Boolean? = false,
    isYoutubeAlbum: Boolean = false,
    disableScrollingText: Boolean
) {
    AlbumItem(
        thumbnailUrl = album.thumbnail?.url,
        title = album.info?.name,
        authors = album.authors?.joinToString(", ") { it.name ?: "" },
        year = album.year,
        yearCentered = yearCentered == true,
        thumbnailSizePx = thumbnailSizePx,
        thumbnailSizeDp = thumbnailSizeDp,
        alternative = alternative,
        modifier = modifier,
        disableScrollingText = disableScrollingText,
        isYoutubeAlbum = isYoutubeAlbum
    )
}


@Composable
fun AlbumItem(
    thumbnailUrl: String?,
    title: String?,
    authors: String?,
    year: String?,
    yearCentered: Boolean = true,
    thumbnailSizePx: Int,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    homePage: Boolean = false,
    iconSize: Dp = 0.dp,
    alternative: Boolean = false,
    showAuthors: Boolean = false,
    disableScrollingText: Boolean,
    isYoutubeAlbum: Boolean = false
) {
    val thumbnailModel = remember(thumbnailUrl, thumbnailSizePx) {
        thumbnailUrl?.toThumbnail(thumbnailSizePx)?.let { cleanPrefix(it) }
    }

    val cleanTitle = remember(title) { cleanPrefix(title ?: "") }
    val cleanAuthors = remember(authors) { authors?.let { cleanPrefix(it) } }

    val thumbnailShape = thumbnailShape()

    val textAlignment = remember(yearCentered) {
        if (yearCentered) Alignment.CenterHorizontally else Alignment.Start
    }

    val youtubeIconSize = remember(homePage, iconSize) {
        if (homePage) 0.3 * iconSize else 40.dp
    }

    ItemContainer(
        alternative = alternative,
        thumbnailSizeDp = thumbnailSizeDp,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box {
            AsyncImage(
                model = thumbnailModel,
                contentDescription = null,
                modifier = Modifier
                    .clip(thumbnailShape)
                    .requiredSize(thumbnailSizeDp)
            )
            if (isYoutubeAlbum) {
                Image(
                    painter = painterResource(R.drawable.internet),
                    colorFilter = ColorFilter.tint(youtubeItemTintColor),
                    modifier = Modifier
                        .size(youtubeIconSize)
                        .padding(all = 5.dp),
                    contentDescription = "Background Image",
                    contentScale = ContentScale.Fit
                )
            }
        }

        ItemInfoContainer {
            BasicText(
                text = cleanTitle,
                style = AtelierType.cardTitle.copy(color = colorPalette().text),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .applyIf(!disableScrollingText) { basicMarquee(iterations = Int.MAX_VALUE) }
                    .align(textAlignment)
            )

            if (!alternative || showAuthors) {
                cleanAuthors?.let {
                    // ZoundHub: badge AI propagato dall'artista dell'album
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.align(textAlignment)
                    ) {
                        BasicText(
                            text = it,
                            style = AtelierType.label.copy(color = colorPalette().textSecondary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .applyIf(!disableScrollingText) { basicMarquee(iterations = Int.MAX_VALUE) }
                        )

                        AiArtistBadge(artistText = authors)
                    }
                }
            }

            BasicText(
                text = year ?: "",
                style = AtelierType.caption.copy(color = colorPalette().textSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .align(textAlignment)
            )
        }
    }
}

/*
@Composable
fun AlbumItem(
    thumbnailUrl: String?,
    title: String?,
    authors: String?,
    year: String?,
    yearCentered: Boolean? = true,
    thumbnailSizePx: Int,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    homePage: Boolean = false,
    iconSize: Dp = 0.dp,
    alternative: Boolean = false,
    showAuthors: Boolean? = false,
    disableScrollingText: Boolean,
    isYoutubeAlbum: Boolean = false
) {
    ItemContainer(
        alternative = alternative,
        thumbnailSizeDp = thumbnailSizeDp,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box {
            AsyncImage(
                model = thumbnailUrl?.toThumbnail(thumbnailSizePx)?.let { it1 -> cleanPrefix(it1) },
                contentDescription = null,
                //contentScale = ContentScale.Crop,
                modifier = Modifier
                    .clip(thumbnailShape())
                    .requiredSize(thumbnailSizeDp)
            )
            if (isYoutubeAlbum) {
                Image(
                    painter = painterResource(R.drawable.internet),
                    colorFilter = ColorFilter.tint(Color.Red.copy(0.75f).compositeOver(Color.White)),
                    modifier = Modifier
                        .size(if (homePage) 0.3*iconSize else 40.dp)
                        .padding(all = 5.dp),
                    contentDescription = "Background Image",
                    contentScale = ContentScale.Fit
                )
            }
        }
        ItemInfoContainer {
            BasicText(
                text = cleanPrefix(title ?: ""),
                style = AtelierType.cardTitle.copy(color = colorPalette().text),
                maxLines = 1, //if (alternative) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .applyIf(!disableScrollingText) { basicMarquee(iterations = Int.MAX_VALUE) }
                    .align(
                        if (yearCentered == true) Alignment.CenterHorizontally else Alignment.Start)
            )

            if (!alternative || showAuthors == true) {
                authors?.let {
                    BasicText(
                        text = cleanPrefix(authors),
                        style = AtelierType.label.copy(color = colorPalette().textSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .applyIf(!disableScrollingText) { basicMarquee(iterations = Int.MAX_VALUE) }
                            .align(
                                if (yearCentered == true) Alignment.CenterHorizontally else Alignment.Start)
                    )
                }
            }

            BasicText(
                text = year ?: "",
                style = AtelierType.caption.copy(color = colorPalette().textSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .align(
                        if (yearCentered == true) Alignment.CenterHorizontally else Alignment.Start)
            )
        }
    }
}

 */

@Composable
fun AlbumItemPlaceholder(
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    alternative: Boolean = false
) {
    ItemContainer(
        alternative = alternative,
        thumbnailSizeDp = thumbnailSizeDp,
        modifier = modifier
    ) {
        Spacer(
            modifier = Modifier
                .background(color = colorPalette().shimmer, shape = thumbnailShape())
                .size(thumbnailSizeDp)
        )

        ItemInfoContainer {
            TextPlaceholder()

            if (!alternative) {
                TextPlaceholder()
            }

            TextPlaceholder(
                modifier = Modifier
                    .padding(top = 4.dp)
            )
        }
    }
}
