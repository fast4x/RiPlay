package it.fast4x.riplay.ui.components.navigation.nav

import androidx.compose.ui.platform.LocalConfiguration

import androidx.compose.runtime.key


import android.annotation.SuppressLint
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import it.fast4x.riplay.ui.components.atelier.atelierShapes
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.enums.NavigationBarType
import it.fast4x.riplay.enums.UiType
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.Motion
import it.fast4x.riplay.ui.components.themed.Button
import it.fast4x.riplay.ui.components.themed.TextIconButton
import it.fast4x.riplay.utils.applyIf
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.showSearchIconInNav
import it.fast4x.riplay.utils.showStatsIconInNav
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import it.fast4x.riplay.ui.components.tv.LocalIsTv
import it.fast4x.riplay.ui.components.tv.LocalTvNavFocusSignal
import it.fast4x.riplay.ui.components.tv.tvFocusRing
import it.fast4x.riplay.ui.components.tv.tvStartupFocusDone
import it.fast4x.riplay.utils.getRoundnessShape
import it.fast4x.riplay.R
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

// Shown when "Navigation bar position" is set to "top" or "bottom"
class HorizontalNavigationBar(
    val tabIndex: Int,
    val onTabChanged: (Int) -> Unit,
    navController: NavController,
    modifier: Modifier = Modifier
) : AbstractNavigationBar(navController, modifier) {

    private fun navButtonProperties(): Modifier {
        val padding: Dp = 4.dp
        val size: Dp = 24.dp
        val border: Shape = CircleShape

        return Modifier.padding(all = padding)
            .size(size)
            .clip(shape = border)
    }

    @Composable
    private fun addButton(button: Button, modifier: Modifier = Modifier) =
        buttonList.add {
            Box(modifier = modifier, contentAlignment = Alignment.Center) { button.Draw() }
        }

    @SuppressLint("ComposableNaming")
    @Composable
    private fun addButton(index: Int, button: Button, modifier: Modifier = Modifier) =
        buttonList.add(index) {
            Box(modifier = modifier, contentAlignment = Alignment.Center) { button.Draw() }
        }

    @Composable
    private fun bottomPadding(): Dp = 0.dp

    private fun topPadding(): Dp = 0.dp

    @Composable
    override fun add(buttons: @Composable (@Composable (Int, String, Int, Boolean) -> Unit) -> Unit) {
        val transition = updateTransition(targetState = tabIndex, label = null)

        // ── Navigazione TV ─────────────────────────────────────────
        val isTv = LocalIsTv.current
        val tvSignal = LocalTvNavFocusSignal.current
        val firstItemFocusRequester = remember { FocusRequester() }
        // Flag fuori dal loop: solo la PRIMA voce visibile riceve il requester
        var tvFirstAttached = false

        // Focus recovery su segnale dell'Activity
        LaunchedEffect(tvSignal.intValue) {
            if (isTv && tvSignal.intValue > 0)
                runCatching { firstItemFocusRequester.requestFocus() }
        }

        // Focus iniziale all'avvio (una sola volta per sessione)
        LaunchedEffect(Unit) {
            if (isTv && !tvStartupFocusDone) {
                tvStartupFocusDone = true
                awaitFrame()
                delay(400.milliseconds)
                runCatching { firstItemFocusRequester.requestFocus() }
            }
        }

        buttonList.clear()

        buttons { index, text, iconId, visible ->
            if (!visible) return@buttons

            val color by transition.animateColor(
                transitionSpec = {
                    Motion.enterTween<Color>(durationMillis = Motion.standard)
                },
                label = "navTabColor"
            ) {
                if (it == index) colorPalette().accent else colorPalette().textDisabled
            }
            val indicatorBackground by transition.animateColor(
                transitionSpec = {
                    Motion.enterTween<Color>(durationMillis = Motion.standard)
                },
                label = "navTabIndicator"
            ) {
                if (it == index) colorPalette().accent.copy(alpha = 0.16f) else Color.Transparent
            }
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val pressScale by animateFloatAsState(
                targetValue = if (pressed) 0.93f else 1f,
                animationSpec = Motion.smoothSpring(
                    dampingRatio = 0.65f,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "navTabPressScale"
            )

            val button: Button =
                if (NavigationBarType.IconOnly.isCurrent())
                    Button(iconId, color, 12.dp, 20.dp)
                else
                    TextIconButton(text, iconId, color, 0.dp, Dimensions.navigationRailIconOffset * 3)

            var contentModifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(RoundedCornerShape(atelierShapes().artworkSmall))
                .background(indicatorBackground, RoundedCornerShape(atelierShapes().artworkSmall))
                .tvFocusRing(shape = getRoundnessShape(), focusedScale = 1.06f)
            if (isTv && !tvFirstAttached) {
                tvFirstAttached = true
                contentModifier = contentModifier.focusRequester(firstItemFocusRequester)
            }
            contentModifier = contentModifier
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current
                ) { onTabChanged(index) }



            addButton(button, contentModifier)
        }
    }

    @Composable
    override fun BackButton(): NavigationButton {
        val button = super.BackButton()
        button.modifier = this.navButtonProperties()
        return button
    }

    @Composable
    override fun SettingsButton(): NavigationButton {
        val button = super.SettingsButton()
        button.modifier = this.navButtonProperties()
        return button
    }

    @Composable
    override fun StatsButton(): NavigationButton {
        val button = super.StatsButton()
        button.modifier = this.navButtonProperties()
        return button
    }

    @Composable
    override fun SearchButton(): NavigationButton {
        val button = super.SearchButton()
        button.modifier = this.navButtonProperties()
        return button
    }

    @Composable
    override fun Draw() {

        // Stato per l'animazione di entrata
        var visible by remember { mutableStateOf(false) }

        // Attiva l'animazione al primo avvio
        LaunchedEffect(Unit) {
            visible = true
        }

        val isNavbarBottom = NavigationBarPosition.Bottom.isCurrent()
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val scrollableTabs = screenWidth < 54.dp * buttonList.size
    val tabScrollState = rememberScrollState()
    val scrollStep = with(LocalDensity.current) { 84.dp.toPx() }
        val navButtons = remember(tabIndex) { buttonList }
        val density = LocalDensity.current
        val bottomInset = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
        val topInset = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
        val atelierScale = atelierShapes()
        val atelierBarShape = if (isNavbarBottom) {
            RoundedCornerShape(topStart = atelierScale.card, topEnd = atelierScale.card)
        } else {
            RoundedCornerShape(bottomStart = atelierScale.card, bottomEnd = atelierScale.card)
        }

        val contentPadding = if (isNavbarBottom) {
            PaddingValues(bottom = bottomInset)
        } else {
            PaddingValues(top = topInset)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (NavigationBarPosition.Bottom.isCurrent()) Arrangement.Bottom else Arrangement.Top,
            modifier = modifier
                .fillMaxWidth()
                .background(colorPalette().background0)
        ) {

            // Definizione delle transizioni
            val enterTransition = if (isNavbarBottom) {
                slideInVertically(
                    initialOffsetY = { fullHeight -> fullHeight },
                    animationSpec = Motion.enterTween(durationMillis = Motion.emphasized)
                ) + fadeIn(animationSpec = Motion.enterTween(durationMillis = Motion.emphasized))
            } else {
                // Se è in alto, scende dall'alto
                slideInVertically(
                    initialOffsetY = { fullHeight -> -fullHeight },
                    animationSpec = Motion.enterTween(durationMillis = Motion.emphasized)
                ) + fadeIn(animationSpec = Motion.enterTween(durationMillis = Motion.emphasized))
            }

            AnimatedVisibility(
                visible = visible,
                enter = enterTransition,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceAround,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isNavbarBottom) Dimensions.navigationBarHeight + bottomInset else 40.dp + topInset)
                        .applyIf(isNavbarBottom) {
                            padding(contentPadding)
                        }
                        .clip(atelierBarShape)
                        .background(colorPalette().background0).border(1.dp, colorPalette().text.copy(alpha = 0.08f), atelierBarShape)
                ) {

                    if (UiType.ViMusic.isCurrent() && NavRoutes.home.isNotHere(navController))
                        BackButton().Draw()

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Transparent)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxSize()
                                .then(if (scrollableTabs) Modifier.horizontalScroll(tabScrollState) else Modifier)
                                .then(if (scrollableTabs) Modifier.requiredWidth(84.dp * buttonList.size) else Modifier),
                            content = { buttonList.forEachIndexed { idx, button -> key(idx) { Box(Modifier.weight(1f)) { button() } } } }
                        )

                        // Affordance di scroll: sfumatura + chevron cliccabile
                        if (scrollableTabs && tabScrollState.canScrollBackward) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .fillMaxHeight()
                                    .width(32.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(colorPalette().background0, Color.Transparent)
                                        )
                                    )
                                    .clickable { tabScrollState.dispatchRawDelta(-scrollStep) },
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.chevron_back),
                                    contentDescription = "Scorri a sinistra",
                                    colorFilter = ColorFilter.tint(colorPalette().text),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        if (scrollableTabs && tabScrollState.canScrollForward) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .fillMaxHeight()
                                    .width(32.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(Color.Transparent, colorPalette().background0)
                                        )
                                    )
                                    .clickable { tabScrollState.dispatchRawDelta(scrollStep) },
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.chevron_forward),
                                    contentDescription = "Scorri a destra",
                                    colorFilter = ColorFilter.tint(colorPalette().text),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                    }

                    if (UiType.ViMusic.isCurrent() && showSearchIconInNav())
                        SearchButton()

                    if (UiType.ViMusic.isCurrent())
                        SettingsButton().Draw()

                    if (UiType.ViMusic.isCurrent() && showStatsIconInNav())
                        StatsButton()
                }
            }
        }
    }
}

