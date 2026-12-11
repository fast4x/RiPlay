package it.fast4x.riplay.extensions.listenerlevel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import it.fast4x.riplay.LocalPlayerAwareWindowInsets
import it.fast4x.riplay.R
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.extensions.timeline.AnimatedVerticalTimeline
import it.fast4x.riplay.ui.styling.bold
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.getRoundnessShape
import it.fast4x.riplay.utils.typography
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/* ------------------------------------------------------------------------- */
/* State                                                                     */
/* ------------------------------------------------------------------------- */

@Composable
fun rememberAnnualLevelState(
    year: Int = Calendar.getInstance().get(Calendar.YEAR)
): AnnualLevelState? {
    var state by remember(year) { mutableStateOf<AnnualLevelState?>(null) }
    LaunchedEffect(year) {
        state = AnnualListenerLevel.stateOf(Database.minutesListenedByYear(year).first())
    }
    return state
}

@Composable
fun rememberMonthlyLevelState(
    year: Int = Calendar.getInstance().get(Calendar.YEAR),
    monthIndex: Int = Calendar.getInstance().get(Calendar.MONTH)
): MonthlyLevelState? {
    var state by remember(year, monthIndex) { mutableStateOf<MonthlyLevelState?>(null) }
    LaunchedEffect(year, monthIndex) {
        state = MonthlyListenerLevel.stateOf(
            Database.minutesListenedByYearMonth(year, monthIndex + 1).first()
        )
    }
    return state
}

/** Same state of [rememberMonthlyLevelState] but never null (0 minutes while loading). */
@Composable
fun monthlyLevelState(
    y: Int = Calendar.getInstance().get(Calendar.YEAR),
    m: Int = Calendar.getInstance().get(Calendar.MONTH)
): MonthlyLevelState = rememberMonthlyLevelState(y, m) ?: MonthlyListenerLevel.stateOf(0L)

/** Same state of [rememberAnnualLevelState] but never null (0 minutes while loading). */
@Composable
fun annualLevelState(
    y: Int = Calendar.getInstance().get(Calendar.YEAR)
): AnnualLevelState = rememberAnnualLevelState(y) ?: AnnualListenerLevel.stateOf(0L)

/* ------------------------------------------------------------------------- */
/* Screen                                                                    */
/* ------------------------------------------------------------------------- */

private val levelChipShape = RoundedCornerShape(12.dp)

/**
 * Shape of the external containers (cards, legend rows, home banner): it follows
 * the roundness chosen in the appearance settings, exactly like the album
 * covers and the listener badges do.
 */
@Composable
private fun levelCardShape(): Shape = getRoundnessShape()

@Composable
fun ListenerLevelScreen() {
    val scrollState = rememberScrollState()
    val windowInsets = LocalPlayerAwareWindowInsets.current

    val year = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val monthIndex = remember { Calendar.getInstance().get(Calendar.MONTH) }

    val annual = rememberAnnualLevelState(year)
    val monthly = rememberMonthlyLevelState(year, monthIndex)

    var selectedTab by remember { mutableIntStateOf(0) }

    val tabs = listOf(
        stringResource(R.string.ll_overview),
        stringResource(R.string.ll_legend)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(windowInsets.asPaddingValues())
            .padding(horizontal = 16.dp)
    ) {
        ListenerLevelHeader(
            colors = annual?.level?.colors ?: monthly?.level?.colors
        )

        LevelTabSwitcher(
            tabs = tabs,
            selected = selectedTab,
            onSelect = { selectedTab = it },
            modifier = Modifier.padding(bottom = 18.dp)
        )

        Crossfade(
            targetState = selectedTab,
            animationSpec = tween(durationMillis = 260),
            label = "listenerLevelTab"
        ) { tab ->
            when (tab) {
                0 -> ListenerLevelOverview(
                    annual = annual,
                    monthly = monthly,
                    year = year,
                    monthIndex = monthIndex
                )
                else -> ListenerLevelLegend(
                    annual = annual,
                    monthly = monthly
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}

@Composable
private fun ListenerLevelHeader(colors: List<Color>?) {
    val palette = colorPalette()
    val gradient = colors ?: listOf(palette.accent, palette.accent)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(gradient)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.trophy),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column {
            Text(
                text = stringResource(R.string.listener_levels),
                style = typography().xl.bold,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.ll_levels_subtitle),
                style = typography().xxs,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun LevelTabSwitcher(
    tabs: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = colorPalette()
    val shape = RoundedCornerShape(50)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.background2.copy(alpha = 0.55f))
            .padding(4.dp)
    ) {
        tabs.forEachIndexed { index, title ->
            val active = index == selected
            val background by animateFloatAsState(
                targetValue = if (active) 1f else 0f,
                animationSpec = tween(durationMillis = 220),
                label = "tabBackground"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(palette.accent.copy(alpha = background))
                    .clickable { onSelect(index) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = title,
                    style = typography().xs.bold,
                    color = if (active) palette.onAccent else palette.textSecondary
                )
            }
        }
    }
}



/* ------------------------------------------------------------------------- */
/* Shared visuals                                                            */
/* ------------------------------------------------------------------------- */

private fun formatMinutes(value: Long): String =
    String.format(Locale.getDefault(), "%,d", value)

private fun formatMinutes(value: Int): String = formatMinutes(value.toLong())

@Composable
private fun rememberShimmerProgress(): Float {
    val transition = rememberInfiniteTransition(label = "levelShimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "levelShimmerProgress"
    )
    return progress
}

/**
 * Very cheap "light sweep" effect: it only draws a translucent diagonal band
 * on top of the content, without shaders or layout work.
 */
private fun Modifier.levelShimmer(progress: Float, strength: Float = 0.09f): Modifier =
    drawWithContent {
        drawContent()
        val band = size.width * 0.6f
        val startX = -band + (size.width + band * 2f) * progress
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = strength),
                    Color.Transparent
                ),
                start = Offset(startX, 0f),
                end = Offset(startX + band, size.height)
            )
        )
    }

@Composable
private fun PulsingBadge(
    colors: List<Color>,
    content: @Composable () -> Unit
) {
    val badgeShape = getRoundnessShape()
    val transition = rememberInfiniteTransition(label = "badgePulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "badgePulseValue"
    )

    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(78.dp)
                .graphicsLayer {
                    val scale = 1f + 0.14f * pulse
                    scaleX = scale
                    scaleY = scale
                    alpha = 0.40f - 0.22f * pulse
                }
                .clip(badgeShape)
                .background(
                    Brush.radialGradient(listOf(colors.last(), Color.Transparent)),
                    badgeShape
                )
        )
        content()
    }
}


@Composable
fun LevelProgressBar(
    progress: Float,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    height: Dp = 12.dp
) {
    val palette = colorPalette()
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
        label = "levelProgressBar"
    )
    val shimmer = rememberShimmerProgress()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = if (palette.isDark) 0.35f else 0.10f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animated)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(colors))
                .levelShimmer(shimmer, strength = 0.35f)
        )
    }
}

@Composable
private fun LevelCardSkeleton(colors: List<Color>) {
    val shimmer = rememberShimmerProgress()
    val palette = colorPalette()
    val badgeShape = getRoundnessShape()
    val cardShape = levelCardShape()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 168.dp)
            .clip(cardShape)
            .background(palette.background1)
            .border(
                width = 1.dp,
                color = palette.background3.copy(alpha = 0.35f),
                shape = cardShape
            )
            .levelShimmer(shimmer, strength = 0.06f)
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(badgeShape)
                    .background(colors.last().copy(alpha = 0.25f))
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.45f)
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(palette.background3.copy(alpha = 0.5f))
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.7f)
                        .height(18.dp)
                        .clip(CircleShape)
                        .background(palette.background3.copy(alpha = 0.35f))
                )
            }
        }
        Spacer(modifier = Modifier.height(22.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(CircleShape)
                .background(palette.background3.copy(alpha = 0.35f))
        )
    }
}


@Composable
private fun LevelHeroCard(
    title: String,
    levelName: String,
    description: String,
    minutes: Long,
    progress: Float,
    minutesToNextLevel: Int,
    maxLevelReached: Boolean,
    colors: List<Color>,
    badge: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = colorPalette()
    val shimmer = rememberShimmerProgress()
    val cardShape = levelCardShape()
    val percent = (progress.coerceIn(0f, 1f) * 100f).roundToInt()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.background1)
            .background(
                Brush.linearGradient(
                    listOf(
                        colors.first().copy(alpha = 0.34f),
                        colors.last().copy(alpha = 0.12f),
                        Color.Transparent
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        colors.first().copy(alpha = 0.55f),
                        colors.last().copy(alpha = 0.22f)
                    )
                ),
                shape = cardShape
            )
            .levelShimmer(shimmer)
    ) {
        Box(
            modifier = Modifier
                .size(180.dp)
                .align(Alignment.TopEnd)
                .offset(x = 50.dp, y = (-60).dp)
                .background(
                    Brush.radialGradient(
                        listOf(colors.last().copy(alpha = 0.30f), Color.Transparent)
                    ),
                    CircleShape
                )
        )

        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                badge()
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = typography().xxs.bold,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = levelName,
                        style = typography().l.bold,
                        color = palette.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = description,
                        style = typography().xxs,
                        color = palette.textSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "$percent%",
                    style = typography().s.bold,
                    color = colors.last()
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = if (maxLevelReached) stringResource(R.string.ll_max_level_reached)
                    else stringResource(
                        R.string.ll_minutes_to_next_level,
                        formatMinutes(minutesToNextLevel)
                    ),
                    style = typography().xxs,
                    color = palette.textSecondary,
                    textAlign = TextAlign.End
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            LevelProgressBar(progress = progress, colors = colors)

            Spacer(modifier = Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.time),
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.ll_minutes_listened) + ": " +
                            stringResource(R.string.ll_minutes_value, formatMinutes(minutes)),
                    style = typography().xxs,
                    color = palette.textSecondary
                )
            }
        }
    }
}


@Composable
private fun SectionLabel(
    text: String,
    trailing: String? = null,
    modifier: Modifier = Modifier
) {
    val palette = colorPalette()

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(16.dp)
                .clip(CircleShape)
                .background(palette.accent)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = typography().s.bold,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!trailing.isNullOrEmpty()) {
            Text(
                text = trailing,
                style = typography().xxs.bold,
                color = palette.accent,
                modifier = Modifier
                    .clip(levelChipShape)
                    .background(palette.accent.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun LevelExpandToggle(
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = colorPalette()
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 250),
        label = "expandToggle"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp)
            .clip(levelChipShape)
            .clickable { onToggle() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.ll_level_path),
            style = typography().xs,
            color = palette.textSecondary,
            modifier = Modifier.weight(1f)
        )
        Icon(
            painter = painterResource(R.drawable.chevron_down),
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier
                .size(20.dp)
                .rotate(rotation)
        )
    }
}

/**
 * Horizontal ladder with every level of the path; the reached ones are fully
 * visible, the locked ones are dimmed and the current one is highlighted.
 */
@Composable
private fun <T> LevelPathRow(
    levels: List<T>,
    currentIndex: Int,
    levelName: @Composable (T) -> String,
    levelBadge: @Composable (T) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = colorPalette()
    val scrollState = rememberScrollState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        levels.forEachIndexed { index, level ->
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(
                            if (index <= currentIndex) accent.copy(alpha = 0.7f)
                            else palette.textDisabled.copy(alpha = 0.3f)
                        )
                )
            }

            val unlocked = index <= currentIndex
            val isCurrent = index == currentIndex

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(88.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        if (isCurrent) palette.accent.copy(alpha = 0.12f)
                        else Color.Transparent
                    )
                    .padding(vertical = 10.dp, horizontal = 4.dp)
                    .alpha(if (unlocked) 1f else 0.38f)
            ) {
                levelBadge(level)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = levelName(level),
                    style = typography().xxxs,
                    color = if (isCurrent) palette.accent else palette.textSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    lineHeight = 11.sp,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}


/* ------------------------------------------------------------------------- */
/* Overview                                                                  */
/* ------------------------------------------------------------------------- */

@Composable
private fun rememberMonthName(monthIndex: Int): String = remember(monthIndex) {
    val calendar = Calendar.getInstance().apply {
        set(Calendar.MONTH, monthIndex)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val name = java.text.SimpleDateFormat("MMMM", Locale.getDefault()).format(calendar.time)
    name.replaceFirstChar { char ->
        if (char.isLowerCase()) char.titlecase(Locale.getDefault()) else char.toString()
    }
}

@Composable
private fun ListenerLevelOverview(
    annual: AnnualLevelState?,
    monthly: MonthlyLevelState?,
    year: Int,
    monthIndex: Int
) {
    val palette = colorPalette()
    val monthName = rememberMonthName(monthIndex)
    val fallbackColors = listOf(palette.accent, palette.accent)

    var showMonthlyDetails by remember { mutableStateOf(false) }
    var showAnnualDetails by remember { mutableStateOf(false) }

    Column {
        /* ----------------------------- monthly ----------------------------- */
        SectionLabel(
            text = stringResource(R.string.ll_your_monthly_level),
            trailing = monthName
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (monthly == null) {
            LevelCardSkeleton(colors = fallbackColors)
        } else {
            LevelHeroCard(
                title = stringResource(R.string.ll_current_level),
                levelName = monthly.level.levelName,
                description = monthly.level.levelDescription,
                minutes = monthly.minutes,
                progress = monthly.progress,
                minutesToNextLevel = monthly.minutesToNextLevel,
                maxLevelReached = monthly.isMaxLevel,
                colors = monthly.level.colors,
                badge = {
                    PulsingBadge(colors = monthly.level.colors) {
                        IconBadge(monthly.level, 62, 8)
                    }
                }
            )
        }

        LevelExpandToggle(
            expanded = showMonthlyDetails,
            onToggle = { showMonthlyDetails = !showMonthlyDetails }
        )

        AnimatedVisibility(
            visible = showMonthlyDetails,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column {
                LevelPathRow(
                    levels = MonthlyListenerLevel.entries,
                    currentIndex = monthly?.level?.ordinal ?: 0,
                    levelName = { it.levelName },
                    levelBadge = { level -> IconBadge(level, 44, 6) },
                    accent = monthly?.level?.colors?.last() ?: palette.accent
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.ll_levels_history),
                    style = typography().xxs.bold,
                    color = palette.textSecondary
                )
                AnimatedVerticalTimeline(MonthlyListenerHistoryItems())
            }
        }

        Spacer(modifier = Modifier.height(26.dp))

        /* ------------------------------ annual ----------------------------- */
        SectionLabel(
            text = stringResource(R.string.ll_your_annual_level),
            trailing = year.toString()
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (annual == null) {
            LevelCardSkeleton(colors = fallbackColors)
        } else {
            LevelHeroCard(
                title = stringResource(R.string.ll_current_level),
                levelName = annual.level.levelName,
                description = annual.level.levelDescription,
                minutes = annual.minutes,
                progress = annual.progress,
                minutesToNextLevel = annual.minutesToNextLevel,
                maxLevelReached = annual.isMaxLevel,
                colors = annual.level.colors,
                badge = {
                    PulsingBadge(colors = annual.level.colors) {
                        IconBadge(annual.level, 62, 8)
                    }
                }
            )
        }

        LevelExpandToggle(
            expanded = showAnnualDetails,
            onToggle = { showAnnualDetails = !showAnnualDetails }
        )

        AnimatedVisibility(
            visible = showAnnualDetails,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            LevelPathRow(
                levels = AnnualListenerLevel.entries,
                currentIndex = annual?.level?.ordinal ?: 0,
                levelName = { it.levelName },
                levelBadge = { level -> IconBadge(level, 44, 6) },
                accent = annual?.level?.colors?.last() ?: palette.accent
            )
        }
    }
}


/* ------------------------------------------------------------------------- */
/* Legend                                                                    */
/* ------------------------------------------------------------------------- */

@Composable
private fun legendRange(minMinutes: Int, maxMinutes: Int): String =
    if (maxMinutes == Int.MAX_VALUE)
        stringResource(R.string.ll_minutes_range_from, formatMinutes(minMinutes))
    else
        stringResource(R.string.ll_minutes_range, formatMinutes(minMinutes), formatMinutes(maxMinutes))

@Composable
private fun LegendIntro(modifier: Modifier = Modifier) {
    val palette = colorPalette()
    val cardShape = levelCardShape()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(palette.background1)
            .border(1.dp, palette.background3.copy(alpha = 0.35f), cardShape)
            .padding(14.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.information_circle),
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = stringResource(R.string.ll_level_legend),
                style = typography().s.bold,
                color = palette.text
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.ll_levels_intro),
                style = typography().xxs,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun LegendRow(
    name: String,
    description: String,
    range: String,
    isCurrent: Boolean,
    isUnlocked: Boolean,
    colors: List<Color>,
    badge: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = colorPalette()
    val shape = levelCardShape()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (isCurrent) colors.last().copy(alpha = 0.14f)
                else palette.background1.copy(alpha = 0.65f)
            )
            .border(
                width = 1.dp,
                color = if (isCurrent) colors.last().copy(alpha = 0.55f)
                else palette.background3.copy(alpha = 0.30f),
                shape = shape
            )
            .alpha(if (isUnlocked) 1f else 0.55f)
            .padding(12.dp)
    ) {
        badge()
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    style = typography().s.bold,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isCurrent) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.ll_current_level),
                        style = typography().xxxs.bold,
                        color = palette.onAccent,
                        modifier = Modifier
                            .clip(levelChipShape)
                            .background(palette.accent)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = range,
                style = typography().xxs.bold,
                color = palette.accent
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = typography().xxs,
                color = palette.textSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ListenerLevelLegend(
    annual: AnnualLevelState?,
    monthly: MonthlyLevelState?
) {
    val annualMinutes = annual?.minutes ?: 0L
    val monthlyMinutes = monthly?.minutes ?: 0L

    Column(modifier = Modifier.fillMaxWidth()) {
        LegendIntro()

        Spacer(modifier = Modifier.height(20.dp))

        SectionLabel(text = stringResource(R.string.ll_annual_levels))
        Spacer(modifier = Modifier.height(10.dp))

        AnnualListenerLevel.entries.forEach { level ->
            LegendRow(
                name = level.levelName,
                description = level.levelDescription,
                range = legendRange(level.minMinutes, level.maxMinutes),
                isCurrent = annual?.level == level,
                isUnlocked = annualMinutes >= level.minMinutes.toLong(),
                colors = level.colors,
                badge = { IconBadge(level, 46, 6) }
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        Spacer(modifier = Modifier.height(14.dp))

        SectionLabel(text = stringResource(R.string.ll_monthly_levels))
        Spacer(modifier = Modifier.height(10.dp))

        MonthlyListenerLevel.entries.forEach { level ->
            LegendRow(
                name = level.levelName,
                description = level.levelDescription,
                range = legendRange(level.minMinutes, level.maxMinutes),
                isCurrent = monthly?.level == level,
                isUnlocked = monthlyMinutes >= level.minMinutes.toLong(),
                colors = level.colors,
                badge = { IconBadge(level, 46, 6) }
            )
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}


/* ------------------------------------------------------------------------- */
/* Home page banner                                                          */
/* ------------------------------------------------------------------------- */

@Composable
private fun RowScope.HomeBannerLevel(
    title: String,
    levelName: String?,
    progress: Float?,
    colors: List<Color>,
    badge: @Composable () -> Unit
) {
    val palette = colorPalette()

    Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            badge()
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = typography().xxxs.bold,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = levelName ?: "—",
                    style = typography().xs.bold,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        LevelProgressBar(
            progress = progress ?: 0f,
            colors = colors,
            height = 6.dp
        )
    }
}

@Composable
fun HomepageListenerLevelBadges(navController: NavController) {
    val palette = colorPalette()
    val annual = rememberAnnualLevelState()
    val monthly = rememberMonthlyLevelState()

    val monthlyColors = monthly?.level?.colors ?: listOf(palette.accent, palette.accent)
    val annualColors = annual?.level?.colors ?: listOf(palette.accent, palette.accent)
    val shimmer = rememberShimmerProgress()
    val shape = levelCardShape()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(shape)
            .background(palette.background1)
            .background(
                Brush.linearGradient(
                    listOf(
                        monthlyColors.first().copy(alpha = 0.26f),
                        annualColors.last().copy(alpha = 0.12f),
                        Color.Transparent
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        monthlyColors.first().copy(alpha = 0.45f),
                        annualColors.last().copy(alpha = 0.35f)
                    )
                ),
                shape = shape
            )
            .levelShimmer(shimmer, strength = 0.07f)
            .clickable { navController.navigate(NavRoutes.listenerLevel.name) }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.trophy),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.listener_levels),
                style = typography().xs.bold,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                painter = painterResource(R.drawable.chevron_forward),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            HomeBannerLevel(
                title = stringResource(R.string.ll_your_monthly_level),
                levelName = monthly?.level?.levelName,
                progress = monthly?.progress,
                colors = monthlyColors,
                badge = { if (monthly != null) IconBadge(monthly.level, 44, 6) }
            )

            Box(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .align(Alignment.CenterVertically)
                    .width(1.dp)
                    .height(52.dp)
                    .background(palette.background3.copy(alpha = 0.45f))
            )

            HomeBannerLevel(
                title = stringResource(R.string.ll_your_annual_level),
                levelName = annual?.level?.levelName,
                progress = annual?.progress,
                colors = annualColors,
                badge = { if (annual != null) IconBadge(annual.level, 44, 6) }
            )
        }
    }
}

