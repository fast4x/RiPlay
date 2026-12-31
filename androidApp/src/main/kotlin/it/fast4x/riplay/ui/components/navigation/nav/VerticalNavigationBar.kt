package it.fast4x.riplay.ui.components.navigation.nav

import it.fast4x.riplay.ui.components.atelier.AtelierType

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.enums.NavigationBarType
import it.fast4x.riplay.enums.UiType
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.Motion
import it.fast4x.riplay.utils.isLandscape
import it.fast4x.riplay.ui.components.themed.Button
import it.fast4x.riplay.ui.components.tv.LocalIsTv
import it.fast4x.riplay.ui.components.tv.LocalTvNavFocusSignal
import it.fast4x.riplay.ui.components.tv.tvFocusRing
import it.fast4x.riplay.ui.components.tv.tvStartupFocusDone
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.getRoundnessShape
import it.fast4x.riplay.utils.showSearchIconInNav
import kotlinx.coroutines.android.awaitFrame
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

fun Modifier.vertical(enabled: Boolean = true) =
    if (!enabled) this
    else layout { measurable, constraints ->
        // dopo la rotazione la larghezza del testo diventa altezza:
        // la riga non può essere più lunga dello spazio verticale
        val lineConstraints = if (constraints.hasBoundedHeight)
            constraints.copy(maxWidth = constraints.maxHeight)
        else
            constraints.copy(maxWidth = Constraints.Infinity)

        val placeable = measurable.measure(lineConstraints)

        layout(placeable.height, placeable.width) {
            placeable.place(
                x = (placeable.height - placeable.width) / 2,
                y = (placeable.width - placeable.height) / 2
            )
        }
    }

// Shown when "Navigation bar position" is set to "left" or "right"
class VerticalNavigationBar(
    val tabIndex: Int,
    val onTabChanged: (Int) -> Unit,
    navController: NavController,
    modifier: Modifier = Modifier
): AbstractNavigationBar( navController, modifier ) {

    @Composable
    private fun addButton( component: @Composable () -> Unit ) =
        // buttonList() duplicates button instead of updating them
        // Do NOT use it
        super.buttonList.add( component )

    @Composable
    override fun add(buttons: @Composable (@Composable (Int, String, Int, Boolean) -> Unit) -> Unit ) {
        val transition = updateTransition( targetState = tabIndex, label = null )
        val isLandscape: Boolean = isLandscape

        // ── Navigazione TV ─────────────────────────────────────────
        val isTv = LocalIsTv.current
        val tvSignal = LocalTvNavFocusSignal.current
        val firstItemFocusRequester = remember { FocusRequester() }
        // Flag fuori dal loop: solo la PRIMA voce visibile riceve il requester
        var tvFirstAttached = false

        // Focus recovery: l'Activity segnala "D-pad premuto senza focus"
        // → riprende il focus sulla prima voce della navbar
        LaunchedEffect(tvSignal.intValue) {
            if (isTv && tvSignal.intValue > 0)
                runCatching { firstItemFocusRequester.requestFocus() }
        }

        // Focus iniziale all'avvio dell'app (una sola volta per sessione):
        // senza di esso il primo movimento del D-pad non fa nulla.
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

            val textColor by transition.animateColor(
                transitionSpec = {
                    Motion.enterTween(durationMillis = Motion.standard)
                },
                label = "navRailTextColor"
            ) {
                if (it == index)
                    colorPalette().text
                else
                    colorPalette().textDisabled
            }
            val dothAlpha by transition.animateFloat(
                transitionSpec = {
                    Motion.smoothSpring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                },
                label = "navRailDotAlpha"
            ) {
                if (it == index)
                    1f
                else
                    0f
            }
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val pressScale by animateFloatAsState(
                targetValue = if (pressed) 0.94f else 1f,
                animationSpec = Motion.smoothSpring(
                    dampingRatio = 0.65f,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "navRailPressScale"
            )

            val textContent: @Composable () -> Unit = {
                if ( NavigationBarType.IconAndText.isCurrent() )
                    BasicText(
                        text = text,
                        maxLines = 1,
                        softWrap = !isLandscape,
                        style = TextStyle(
                            fontSize = AtelierType.cardTitle.copy(color = colorPalette().text).fontSize,
                            fontWeight = AtelierType.cardTitle.copy(color = colorPalette().text).fontWeight,
                            color = colorPalette().text,
                        ),
                        modifier = Modifier
                            .vertical()
                            .rotate(-90f)
                            .padding(horizontal = 16.dp)
                    )
            }

            val buttonModifier: Modifier =
                if ( NavigationBarType.IconOnly.isCurrent() ) {
                    Modifier
                        .padding( top = 12.dp, bottom = 12.dp )
                            .size(24.dp)
                } else {
                    Modifier.vertical( enabled = !isLandscape )
                            .size( Dimensions.navigationRailIconOffset * 3 )
                            .graphicsLayer {
                                alpha = dothAlpha
                                translationX = (1f - dothAlpha) * -48.dp.toPx()
                                rotationZ = -90f
                            }
                }
            val button = Button( iconId, textColor, 0.dp, 0.dp, Dp.Unspecified, buttonModifier )
            // Ordine: clip → tvFocusRing (osservatore) → focusRequester (solo
            // per la prima voce visibile, usato dal focus recovery TV) → clickable
            var contentModifier = Modifier
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip( getRoundnessShape() )
                .tvFocusRing(
                    shape = getRoundnessShape(),
                    focusedScale = 1.06f
                )
            if (isTv && !tvFirstAttached) {
                tvFirstAttached = true
                contentModifier = contentModifier.focusRequester( firstItemFocusRequester )
            }
            contentModifier = contentModifier
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current
                ) { onTabChanged(index) }
                .padding( vertical = 8.dp )
            val result: @Composable () -> Unit = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = contentModifier
                    ) {
                        button.Draw()
                        textContent()
                    }
            }

            addButton( result )
        }
    }

    @Composable
    override fun BackButton(): NavigationButton {
        val button = super.BackButton()
        button.modifier {
            it.offset( 0.dp, 7.dp )
              .clip( CircleShape )
              .padding( top = 12.dp, bottom = 12.dp )
              .size( 24.dp )
        }
        return button
    }

    @Composable
    override fun SettingsButton(): NavigationButton {
        val button = super.SettingsButton()
        button.modifier {
            it.offset( 0.dp, 7.dp )
              .clip( CircleShape )
              .padding( top = 12.dp, bottom = 12.dp )
              .size( 24.dp )
        }
        return button
    }

    @Composable
    override fun StatsButton(): NavigationButton {
        val button = super.StatsButton()
        button.modifier {
            it.offset( 0.dp, 7.dp )
              .clip( CircleShape )
              .padding( top = 12.dp, bottom = 12.dp )
              .size( 24.dp )
        }
        return button
    }

    @Composable
    override fun SearchButton(): NavigationButton {
        val button = super.SearchButton()
        button.modifier {
            it.offset( 0.dp, 7.dp )
                .clip( CircleShape )
                .padding( top = 12.dp, bottom = 12.dp )
                .size( 24.dp )
        }
        return button
    }

    @Composable
    override fun Draw() {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = modifier
                .width(Dimensions.navigationRailWidth)
                .verticalScroll( rememberScrollState() )
        ) {
            val boxPadding: Dp =
                if( UiType.ViMusic.isCurrent() )
                    50.dp
                else
                    Dp.Hairline
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .padding( top = boxPadding )

            ) {
                if (UiType.ViMusic.isCurrent() && NavRoutes.home.isNotHere(navController))
                    BackButton().Draw()
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                content = { buttonList().forEach { it() } }
            )

            // Only show search icon when UI is ViMusic and
            // setting is turned on

            if( UiType.ViMusic.isCurrent() ) {
                val iconSize: Dp =
                    if( isLandscape )
                        Dimensions.navigationRailWidthLandscape
                    else
                        Dimensions.navigationRailWidth

                if ( showSearchIconInNav() )
                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier.size(iconSize),
                        content = {
                            SearchButton().Draw()
                        }
                    )

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.size(iconSize),
                    content = {
                        StatsButton().Draw()
                    }
                )
                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.size(iconSize),
                    content = {
                        SettingsButton().Draw()
                    }
                )
            }
        }
    }
}