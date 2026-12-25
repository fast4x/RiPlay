package it.fast4x.riplay.extensions.rewind.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import it.fast4x.riplay.R
import it.fast4x.riplay.extensions.rewind.utils.rewindPalettes
import it.fast4x.riplay.extensions.rewind.utils.rewindYearBrush
import it.fast4x.riplay.ui.components.atelier.AtelierType
import it.fast4x.riplay.ui.components.atelier.atelierShapes

/** Palette used by the whole yearly Rewind. */
@Immutable
data class RewindAccent(val primary: Color, val secondary: Color)

/** Same deterministic palette used by the rewind year cards and the slide backgrounds. */
fun rewindAccentForYear(year: Int): RewindAccent {
    val palette = rewindPalettes[Math.floorMod(year, rewindPalettes.size)]
    return RewindAccent(primary = palette.first, secondary = palette.second)
}

val RewindTextPrimary = Color(0xFFF3F4F6)
val RewindTextSecondary = Color(0xFFA1A8B3)
val RewindTextMuted = Color(0xFF808893)

/** Full screen backdrop shared by every Rewind slide. */
@Composable
fun RewindSlideBackdrop(
    accent: Color,
    secondary: Color,
    year: Int,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val baseBrush = remember(year) { rewindYearBrush(year) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBrush)
            .drawBehind {
                val topGlow = Offset(size.width * 0.12f, size.height * 0.06f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.34f), Color.Transparent),
                        center = topGlow,
                        radius = size.maxDimension * 0.72f,
                    ),
                    radius = size.maxDimension * 0.72f,
                    center = topGlow,
                )
                val bottomGlow = Offset(size.width * 0.92f, size.height * 0.92f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondary.copy(alpha = 0.24f), Color.Transparent),
                        center = bottomGlow,
                        radius = size.maxDimension * 0.66f,
                    ),
                    radius = size.maxDimension * 0.66f,
                    center = bottomGlow,
                )
            },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/** Column that keeps the slide content clear of the story progress bar and bottom controls. */
@Composable
fun RewindSlideContent(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 24.dp,
    verticalArrangement: Arrangement.Vertical = Arrangement.Center,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    scrollable: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = horizontalPadding, end = horizontalPadding, top = 44.dp, bottom = 72.dp)
            .then(if (scrollable) Modifier.verticalScroll(scrollState) else Modifier),
        verticalArrangement = verticalArrangement,
        horizontalAlignment = horizontalAlignment,
        content = content,
    )
}

/** Translucent glass card used by every Rewind panel. */
@Composable
fun RewindGlassCard(
    modifier: Modifier = Modifier,
    accentBorder: Color? = null,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(atelierShapes().card)
    val borderColor = accentBorder?.copy(alpha = 0.42f) ?: Color.White.copy(alpha = 0.12f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.035f))
                )
            )
            .border(1.dp, borderColor, shape)
            .padding(contentPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/** Small capsule with an optional leading icon. */
@Composable
fun RewindPillBadge(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier,
    iconRes: Int? = null,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.36f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = text,
            style = AtelierType.caption.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** One row of the yearly rankings. */
@Composable
fun RewindRankedRow(
    rank: Int,
    title: String,
    subtitle: String?,
    minutes: Long,
    maxMinutes: Long,
    thumbnailModel: String?,
    accent: Color,
    placeholderIconRes: Int,
    modifier: Modifier = Modifier,
    circularThumbnail: Boolean = false,
) {
    val thumbnailShape = if (circularThumbnail) CircleShape else RoundedCornerShape(atelierShapes().artworkSmall)
    val progress = if (maxMinutes > 0L) (minutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f) else 0f
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = rank.toString().padStart(2, '0'),
            style = AtelierType.caption.copy(fontWeight = FontWeight.Bold),
            color = accent,
            modifier = Modifier.width(24.dp),
        )
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(thumbnailShape)
                .background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(placeholderIconRes),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.35f),
                modifier = Modifier.size(18.dp),
            )
            if (!thumbnailModel.isNullOrBlank()) {
                AsyncImage(
                    model = thumbnailModel,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize().clip(thumbnailShape),
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AtelierType.cardTitle.copy(fontWeight = FontWeight.SemiBold),
                color = RewindTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = AtelierType.caption,
                    color = RewindTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = stringResource(R.string.rw_minutes, minutes.toString()),
                style = AtelierType.caption.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress)
                        .clip(CircleShape)
                        .background(accent),
                )
            }
        }
    }
}

/** Square artwork with a soft accent glow and an icon placeholder. */
@Composable
fun RewindArtworkFrame(
    model: String?,
    contentDescription: String?,
    accent: Color,
    placeholderIconRes: Int,
    modifier: Modifier = Modifier,
    sizeFraction: Float = 0.64f,
    shape: Shape? = null,
) {
    val frameShape = shape ?: RoundedCornerShape(atelierShapes().artworkLarge)
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        val frameSize = maxWidth * sizeFraction.coerceIn(0.2f, 0.9f)
        Box(
            modifier = Modifier
                .size(frameSize)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.30f), Color.Transparent),
                        ),
                        radius = size.maxDimension * 0.74f,
                    )
                }
                .clip(frameShape)
                .background(Color.White.copy(alpha = 0.07f))
                .border(1.dp, accent.copy(alpha = 0.38f), frameShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(placeholderIconRes),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.30f),
                modifier = Modifier.size(frameSize * 0.30f),
            )
            if (!model.isNullOrBlank()) {
                AsyncImage(
                    model = model,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize().clip(frameShape),
                )
            }
        }
    }
}

/** Achievement explanation panel shown by the yearly highlight slides. */
@Composable
fun RewindAchievementCard(
    levelTitle: String,
    goalText: String,
    description: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    RewindGlassCard(
        modifier = modifier.fillMaxWidth(),
        accentBorder = accent,
        contentPadding = 20.dp,
    ) {
        Text(
            text = levelTitle,
            style = AtelierType.section.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp),
            color = accent,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = goalText,
            style = AtelierType.label.copy(fontWeight = FontWeight.SemiBold),
            color = RewindTextPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = description,
            style = AtelierType.body.copy(lineHeight = 19.sp),
            color = RewindTextSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

/** Cover shown in the Rewind years list. */
@Composable
fun RewindYearCardContent(year: Int, modifier: Modifier = Modifier) {
    val accents = remember(year) { rewindAccentForYear(year) }
    val baseBrush = remember(year) { rewindYearBrush(year) }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(baseBrush)
            .drawBehind {
                val topGlow = Offset(size.width * 0.90f, size.height * 0.06f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accents.primary.copy(alpha = 0.46f), Color.Transparent),
                        center = topGlow,
                        radius = size.minDimension * 0.72f,
                    ),
                    radius = size.minDimension * 0.72f,
                    center = topGlow,
                )
                val bottomGlow = Offset(size.width * 0.05f, size.height * 0.98f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accents.secondary.copy(alpha = 0.34f), Color.Transparent),
                        center = bottomGlow,
                        radius = size.minDimension * 0.64f,
                    ),
                    radius = size.minDimension * 0.64f,
                    center = bottomGlow,
                )
            },
    ) {
        val padding = maxWidth * 0.09f
        val sparkleSize = maxWidth * 0.10f
        val yearFontSize = (maxWidth.value * 0.30f).coerceIn(20f, 54f).sp
        Column(
            modifier = Modifier.fillMaxSize().padding(padding),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.rw_rewind).uppercase(),
                    style = AtelierType.overline,
                    color = RewindTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    painter = painterResource(R.drawable.sparkles),
                    contentDescription = null,
                    tint = accents.primary,
                    modifier = Modifier.size(sparkleSize),
                )
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = year.toString(),
                    fontFamily = AtelierType.display.fontFamily,
                    color = RewindTextPrimary,
                    fontSize = yearFontSize,
                    lineHeight = (yearFontSize.value * 0.95f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1).sp,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = stringResource(R.string.rw_your_music_story),
                    style = AtelierType.caption,
                    color = RewindTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
