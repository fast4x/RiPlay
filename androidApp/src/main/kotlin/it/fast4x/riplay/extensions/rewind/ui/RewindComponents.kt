package it.fast4x.riplay.extensions.rewind.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.toThumbnail
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Playlist
import it.fast4x.riplay.extensions.rewind.data.rememberCountUpLong
import it.fast4x.riplay.extensions.rewind.utils.rewindPalettes
import it.fast4x.riplay.extensions.rewind.utils.rewindYearBrush
import it.fast4x.riplay.ui.components.atelier.AtelierType
import it.fast4x.riplay.ui.components.atelier.atelierShapes
import kotlinx.coroutines.flow.collect
import kotlin.random.Random

/** Palette used by the whole yearly Rewind. */
@Immutable
data class RewindAccent(val primary: Color, val secondary: Color)

/** Same deterministic palette used by the rewind year cards and the slide backgrounds. */
fun rewindAccentForYear(year: Int): RewindAccent {
    val palette = rewindPalettes[Math.floorMod(year, rewindPalettes.size)]
    // Text accented with the raw palette can disappear into the tinted gradients.
    // Lift the accent tones used by the slides so every label stays readable.
    return RewindAccent(
        primary = lerp(palette.first, Color.White, 0.08f),
        secondary = lerp(palette.second, Color.White, 0.28f),
    )
}

val RewindTextPrimary = Color(0xFFF7F8FA)
val RewindTextSecondary = Color(0xFFD0D7E3)
val RewindTextMuted = Color(0xFFAAB4C5)

private data class RewindStarPosition(
    val x: Float,
    val y: Float,
    val radius: Float,
    val alpha: Float,
    val hasRays: Boolean,
)

private fun rewindStarsFor(year: Int): List<RewindStarPosition> {
    val random = Random(year * 31 + 2024)
    return List(24) {
        RewindStarPosition(
            x = 0.03f + random.nextFloat() * 0.94f,
            y = 0.03f + random.nextFloat() * 0.92f,
            radius = 0.0017f + random.nextFloat() * 0.004f,
            alpha = 0.22f + random.nextFloat() * 0.45f,
            hasRays = random.nextFloat() < 0.25f,
        )
    }
}

/** Full screen backdrop shared by every Rewind slide. */
@Composable
fun RewindSlideBackdrop(
    accent: Color,
    secondary: Color,
    year: Int,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    animated: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val baseBrush = remember(year) { rewindYearBrush(year) }
    val stars = remember(year) { rewindStarsFor(year) }
    val transition = if (animated && isActive) {
        rememberInfiniteTransition(label = "rewindBackdropPulse")
    } else {
        null
    }
    val glowPulse = if (transition != null) {
        transition.animateFloat(
            initialValue = 0.86f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "rewindBackdropGlow",
        ).value
    } else {
        1f
    }
    val starSweep = if (transition != null) {
        transition.animateFloat(
            initialValue = -0.2f,
            targetValue = 1.2f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = 5000
                    -0.2f at 0
                    -0.2f at 1900
                    1.2f at 2700
                    1.2f at 5000
                },
                repeatMode = RepeatMode.Restart,
            ),
            label = "rewindBackdropShootingStar",
        ).value
    } else {
        -0.2f
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBrush)
            .drawBehind {
                val topGlow = Offset(size.width * 0.12f, size.height * 0.06f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.34f * glowPulse), Color.Transparent),
                        center = topGlow,
                        radius = size.maxDimension * 0.72f,
                    ),
                    radius = size.maxDimension * 0.72f,
                    center = topGlow,
                )
                val bottomGlow = Offset(size.width * 0.92f, size.height * 0.92f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(secondary.copy(alpha = 0.24f * glowPulse), Color.Transparent),
                        center = bottomGlow,
                        radius = size.maxDimension * 0.66f,
                    ),
                    radius = size.maxDimension * 0.66f,
                    center = bottomGlow,
                )

                // Keep the colourful gradient but darken it like the V3 design so
                // accent and neutral labels keep enough contrast against the backdrop.
                drawRect(color = Color(0xFF05070B).copy(alpha = 0.62f))

                // Subtle orbit arcs and a deterministic star field, like the V3 redesign.
                val orbitCenter = Offset(size.width * 0.5f, size.height * 0.42f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.05f),
                    radius = size.width * 0.66f,
                    center = orbitCenter,
                    style = Stroke(width = 1.dp.toPx()),
                )
                drawCircle(
                    color = accent.copy(alpha = 0.06f),
                    radius = size.width * 0.80f,
                    center = orbitCenter,
                    style = Stroke(width = 1.dp.toPx()),
                )
                stars.forEach { star ->
                    val center = Offset(star.x * size.width, star.y * size.height)
                    val radius = star.radius * size.minDimension
                    val alpha = (star.alpha * (0.65f + 0.35f * glowPulse)).coerceIn(0f, 1f)
                    drawCircle(
                        color = Color.White.copy(alpha = alpha),
                        radius = radius,
                        center = center,
                    )
                    if (star.hasRays) {
                        val rayColor = Color.White.copy(alpha = alpha * 0.55f)
                        drawLine(
                            color = rayColor,
                            start = Offset(center.x - radius * 2.6f, center.y),
                            end = Offset(center.x + radius * 2.6f, center.y),
                            strokeWidth = 0.8.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = rayColor,
                            start = Offset(center.x, center.y - radius * 2.6f),
                            end = Offset(center.x, center.y + radius * 2.6f),
                            strokeWidth = 0.8.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }
                if (starSweep > 0f && starSweep < 1f) {
                    val head = Offset(
                        size.width * (1.10f - 1.20f * starSweep),
                        size.height * (0.10f + 0.08f * starSweep),
                    )
                    val tail = Offset(
                        head.x + size.width * 0.16f,
                        head.y - size.height * 0.012f,
                    )
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.82f)),
                            start = tail,
                            end = head,
                        ),
                        start = tail,
                        end = head,
                        strokeWidth = 1.7.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.95f),
                                accent.copy(alpha = 0.32f),
                                Color.Transparent,
                            ),
                            center = head,
                            radius = 12.dp.toPx(),
                        ),
                        radius = 12.dp.toPx(),
                        center = head,
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.95f),
                        radius = 2.4.dp.toPx(),
                        center = head,
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = year.toString(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 12.dp),
            textAlign = TextAlign.Center,
            fontFamily = AtelierType.display.fontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 120.sp,
            letterSpacing = (-2.5).sp,
            color = Color.White.copy(alpha = 0.07f),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 72.sp, maxFontSize = 120.sp),
        )
        content()
    }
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
    isRowActive: Boolean = true,
    customThumbnail: (@Composable () -> Unit)? = null,
) {
    val thumbnailShape = if (circularThumbnail) CircleShape else RoundedCornerShape(atelierShapes().artworkSmall)
    val progress = if (maxMinutes > 0L) (minutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f) else 0f
    val rowAlpha = animateFloatAsState(
        targetValue = if (isRowActive) 1f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "rewindRankedRowAlpha",
    ).value
    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = rowAlpha }
            .padding(vertical = 7.dp),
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
            if (customThumbnail != null) {
                customThumbnail()
            } else {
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
data class RewindMetricParts(
    val valueText: String,
    val numericValue: Long?,
    val prefix: String,
    val unit: String,
    val isClockTime: Boolean = false,
    val clockHour: Int? = null,
    val clockMinute: Int? = null,
)

private val clockMetricRegex = Regex("""(?<!\d)(\d{1,2}):(\d{2})(?!\d)""")
private val numberMetricRegex = Regex("""\d+(?:[.,'’\u00A0\u202F ]\d+)*""")

/**
 * Splits a localized Rewind metric such as "1,234 songs" or "18:00" into the
 * pieces used by the animated stat components. All the formatting stays intact.
 */
fun extractMetricParts(text: String): RewindMetricParts {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return RewindMetricParts("", null, "", "")

    val clockMatch = clockMetricRegex.find(trimmed)
    if (clockMatch != null) {
        val hour = clockMatch.groupValues[1].toIntOrNull()
        val minute = clockMatch.groupValues[2].toIntOrNull()
        if (hour != null && minute != null && hour in 0..23 && minute in 0..59) {
            return RewindMetricParts(
                valueText = clockMatch.value,
                numericValue = null,
                prefix = trimmed.substring(0, clockMatch.range.first).trim(),
                unit = trimmed.substring(clockMatch.range.last + 1).trim(),
                isClockTime = true,
                clockHour = hour,
                clockMinute = minute,
            )
        }
    }

    val numberMatch = numberMetricRegex.find(trimmed)
        ?: return RewindMetricParts(valueText = trimmed, numericValue = null, prefix = "", unit = "")
    val token = numberMatch.value
    return RewindMetricParts(
        valueText = token,
        numericValue = token.filter { it.isDigit() }.toLongOrNull(),
        prefix = trimmed.substring(0, numberMatch.range.first).trim(),
        unit = trimmed.substring(numberMatch.range.last + 1).trim(),
    )
}

/** Formats e.g. "Top Songs 2025" as "TOP SONGS" for the leaderboard heading. */
fun formatLeaderboardTitle(title: String, year: Int): String {
    return title
        .replace(year.toString(), "")
        .trim(' ', '·', '-', '–', '—', '|')
        .uppercase()
}

/** Bottom navigation cue shared by every Rewind slide. */
@Composable
fun RewindSwipeCue(
    text: String,
    accent: Color,
    showBackArrow: Boolean,
    showForwardArrow: Boolean,
    onBackClick: () -> Unit,
    onForwardClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, accent.copy(alpha = 0.22f), CircleShape)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (showBackArrow) {
            SwipeCueArrow(
                iconRes = R.drawable.chevron_back,
                accent = accent,
                onClick = onBackClick,
            )
        }
        Text(
            text = text,
            style = AtelierType.label.copy(fontWeight = FontWeight.Medium),
            color = RewindTextSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        if (showForwardArrow) {
            SwipeCueArrow(
                iconRes = R.drawable.chevron_forward,
                accent = accent,
                onClick = onForwardClick,
            )
        }
    }
}

@Composable
private fun SwipeCueArrow(iconRes: Int, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** Friendly placeholder used when a leaderboard has no entries. */
@Composable
fun RewindEmptyStateCard(
    title: String,
    subtitle: String,
    accent: Color,
    iconRes: Int,
    modifier: Modifier = Modifier,
) {
    RewindGlassCard(
        modifier = modifier,
        accentBorder = accent,
        contentPadding = 24.dp,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.12f))
                .border(1.dp, accent.copy(alpha = 0.32f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = AtelierType.section.copy(fontWeight = FontWeight.Bold),
            color = RewindTextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = AtelierType.body,
            color = RewindTextSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

/** Playlist artwork used in the leaderboard hero and rows. */
@Composable
fun RewindPlaylistThumbnail(
    playlist: Playlist?,
    thumbnailSizePx: Int,
    accent: Color,
    modifier: Modifier = Modifier,
    iconSize: Dp = 48.dp,
) {
    val thumbnails = produceState(
        initialValue = emptyList<String?>(),
        playlist?.id,
        thumbnailSizePx,
    ) {
        val playlistId = playlist?.id
        if (playlistId == null) {
            value = emptyList()
            return@produceState
        }
        Database.songsPlaylistTop4Positions(playlistId).collect { songs ->
            value = songs
                .mapNotNull { it.thumbnailUrl?.toThumbnail((thumbnailSizePx / 2).coerceAtLeast(1)) }
                .take(4)
        }
    }.value
    val shape = RoundedCornerShape(atelierShapes().artworkLarge)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = 0.42f),
                        Color(0xFF141820),
                        accent.copy(alpha = 0.20f),
                    )
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            thumbnails.isEmpty() -> {
                Icon(
                    painter = painterResource(R.drawable.playlist),
                    contentDescription = playlist?.name,
                    tint = accent,
                    modifier = Modifier.size(iconSize),
                )
            }
            thumbnails.size == 1 -> {
                AsyncImage(
                    model = thumbnails.first(),
                    contentDescription = playlist?.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            }
            else -> {
                val tiles = List(4) { thumbnails.getOrNull(it) }
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        PlaylistThumbTile(tiles[0], accent, iconSize, Modifier.weight(1f).fillMaxHeight())
                        PlaylistThumbTile(tiles[1], accent, iconSize, Modifier.weight(1f).fillMaxHeight())
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        PlaylistThumbTile(tiles[2], accent, iconSize, Modifier.weight(1f).fillMaxHeight())
                        PlaylistThumbTile(tiles[3], accent, iconSize, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistThumbTile(model: String?, accent: Color, iconSize: Dp, modifier: Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            Box(modifier = Modifier.matchParentSize().background(Color.White.copy(alpha = 0.05f)))
            Icon(
                painter = painterResource(R.drawable.playlist),
                contentDescription = null,
                tint = accent.copy(alpha = 0.7f),
                modifier = Modifier.size(iconSize / 2),
            )
        }
    }
}

/** Top entry of a yearly leaderboard: larger artwork, title and animated minutes. */
@Composable
fun RewindLeaderboardHero(
    title: String,
    subtitle: String?,
    minutes: Long,
    thumbnailModel: String?,
    accent: Color,
    secondary: Color,
    isActive: Boolean,
    placeholderIconRes: Int,
    modifier: Modifier = Modifier,
    circularThumbnail: Boolean = false,
    customThumbnail: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(atelierShapes().hero)
    val thumbnailShape = if (circularThumbnail) CircleShape else RoundedCornerShape(atelierShapes().artworkLarge)
    val animatedMinutes = rememberCountUpLong(
        targetValue = minutes,
        isVisible = isActive,
        delayMillis = 240,
        durationMillis = 900,
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        accent.copy(alpha = 0.24f),
                        Color.White.copy(alpha = 0.055f),
                        secondary.copy(alpha = 0.18f),
                    )
                )
            )
            .border(1.dp, accent.copy(alpha = 0.42f), shape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(92.dp)
                .clip(thumbnailShape)
                .background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            if (customThumbnail != null) {
                customThumbnail()
            } else {
                Icon(
                    painter = painterResource(placeholderIconRes),
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.35f),
                    modifier = Modifier.size(30.dp),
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
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "01",
                style = AtelierType.caption.copy(fontWeight = FontWeight.ExtraBold),
                color = accent,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = AtelierType.cardTitle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                color = RewindTextPrimary,
                maxLines = 2,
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
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = stringResource(R.string.rw_minutes, animatedMinutes.value.toString()),
                style = AtelierType.caption.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
                maxLines = 1,
            )
        }
    }
}

/** Large animated statistic used by the "year in numbers" style slides. */
@Composable
fun RewindFocusedStat(
    valueText: String,
    unit: String,
    numericValue: Long?,
    accent: Color,
    secondary: Color,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
    kicker: String = "",
    valueFontSize: TextUnit = 64.sp,
    unitFontSize: TextUnit = 12.sp,
    countUpDelayMillis: Int = 200,
    showAnchorRule: Boolean = true,
) {
    val animatedValue = rememberCountUpLong(
        targetValue = numericValue ?: 0L,
        isVisible = isVisible && numericValue != null,
        delayMillis = countUpDelayMillis,
        durationMillis = 900,
    )
    val displayValue = if (numericValue != null) animatedValue.value.toString() else valueText
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (kicker.isNotBlank()) {
            Text(
                text = kicker.uppercase(),
                style = AtelierType.overline.copy(letterSpacing = 1.6.sp),
                color = RewindTextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = displayValue,
                fontFamily = AtelierType.display.fontFamily,
                fontSize = valueFontSize,
                fontWeight = FontWeight.Black,
                color = RewindTextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(
                    minFontSize = (valueFontSize.value * 0.45f).coerceAtLeast(12f).sp,
                    maxFontSize = valueFontSize,
                ),
            )
            if (unit.isNotBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = unit.uppercase(),
                    style = AtelierType.overline.copy(
                        fontSize = unitFontSize,
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = accent,
                    maxLines = 2,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
            }
        }
        if (showAnchorRule) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(2.dp)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(accent, secondary))),
            )
        }
    }
}

/** Radial 24h dial for the favourite listening hour. */
@Composable
fun RewindClockRingStat(
    timeText: String,
    hour: Int?,
    minute: Int,
    label: String,
    accent: Color,
    secondary: Color,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    val targetProgress = (
        (hour ?: 0) * 60 + minute.coerceIn(0, 59)
    ).coerceIn(0, 1439).toFloat() / 1440f
    val animatedProgress = animateFloatAsState(
        targetValue = if (isVisible) targetProgress else 0f,
        animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
        label = "rewindClockRingProgress",
    ).value

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        val dialSize = maxWidth.coerceAtMost(250.dp)
        Box(
            modifier = Modifier
                .size(dialSize)
                .drawBehind {
                    val stroke = 9.dp.toPx()
                    val arcSize = Size(size.width - stroke * 2f, size.height - stroke * 2f)
                    drawArc(
                        color = Color.White.copy(alpha = 0.10f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(stroke, stroke),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    if (animatedProgress > 0.001f) {
                        drawArc(
                            brush = Brush.sweepGradient(listOf(accent, secondary, accent)),
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            topLeft = Offset(stroke, stroke),
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 28.dp),
            ) {
                Text(
                    text = timeText,
                    fontFamily = AtelierType.display.fontFamily,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Black,
                    color = RewindTextPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = label.uppercase(),
                    style = AtelierType.overline.copy(letterSpacing = 1.5.sp),
                    color = RewindTextSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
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
    minutesValue: Long? = null,
    isVisible: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val goalParts = remember(goalText) { extractMetricParts(goalText) }
    val animatedMinutes = rememberCountUpLong(
        targetValue = minutesValue ?: 0L,
        isVisible = isVisible && minutesValue != null,
        delayMillis = 260,
        durationMillis = 800,
    )
    val displayedGoal = if (minutesValue != null && goalParts.numericValue != null) {
        goalText.replaceFirst(goalParts.valueText, animatedMinutes.value.toString())
    } else {
        goalText
    }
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
            text = displayedGoal,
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
