package it.fast4x.riplay.ui.components.themed

import androidx.compose.foundation.shape.RoundedCornerShape

import it.fast4x.riplay.ui.components.atelier.AtelierType
import it.fast4x.riplay.ui.components.atelier.atelierShapes

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.R
import it.fast4x.riplay.ui.components.LocalGlobalSheetState
import it.fast4x.riplay.ui.styling.Motion
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.globalContext

/**
 * Singola azione mostrata da [HeaderActionsBar].
 *
 * @param icon drawable dell'icona
 * @param label etichetta leggibile (contentDescription per le icone,
 *        testo dell'azione primaria, voce del menu di overflow)
 * @param enabled abilita/disabilita l'azione
 * @param active evidenzia lo stato attivo (es. ricerca aperta)
 * @param hint messaggio mostrato al long-press (ex `SmartMessage`)
 */
data class HeaderAction(
    @DrawableRes val icon: Int,
    val label: String,
    val enabled: Boolean = true,
    val active: Boolean = false,
    val hint: String? = null,
    val onClick: () -> Unit,
)

/** Variante visiva della barra azioni. */
enum class HeaderActionsVariant {
    /** Barra ancorata sotto l'header (surface semi-trasparente, larga tutta la riga). */
    Docked,

    /** Play-bar sovrapposta all'artwork (surface più opaca, larga quanto il contenuto). */
    Floating,
}

/**
 * Dimensione toccabile uniforme delle azioni dentro la barra.
 * `ActionPillButton` (quindi anche i pulsanti legacy come "⋯", ricerca, QR)
 * legge questo valore e si porta a 44dp; fuori dalla barra resta invariato.
 */
val LocalHeaderActionsActionSize = staticCompositionLocalOf<Dp?> { null }

/**
 * Entrata progressiva di una singola azione dell'header: parte da alpha 0 e
 * scala 0.9 e raggiunge 1 con un ritardo proporzionale all'indice. Usa
 * graphicsLayer cosi' il layout non salta e non ci sono recomposizioni per
 * frame.
 */
@Composable
private fun StaggeredActionSlot(
    index: Int,
    content: @Composable () -> Unit
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = Motion.standard,
                delayMillis = index.coerceAtMost(8) * 26,
                easing = Motion.decelerateEasing
            )
        )
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.graphicsLayer {
            alpha = progress.value
            val s = 0.9f + 0.1f * progress.value
            scaleX = s
            scaleY = s
        }
    ) {
        content()
    }
}

/** Contenitore comune (surface) delle due overload di [HeaderActionsBar]. */
@Composable
private fun HeaderActionsContainer(
    modifier: Modifier,
    isFloating: Boolean,
    horizontalArrangement: Arrangement.Horizontal,
    content: @Composable RowScope.() -> Unit,
) {
    val palette = colorPalette()
    CompositionLocalProvider(LocalHeaderActionsActionSize provides 44.dp) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = horizontalArrangement,
            modifier = modifier
                .then(if (isFloating) Modifier else Modifier.fillMaxWidth())
                .clip(RoundedCornerShape(atelierShapes().card))
            .background(palette.background1)
            .border(1.dp, palette.text.copy(alpha = 0.08f), RoundedCornerShape(atelierShapes().card))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            content = content
        )
    }
}

/**
 * Barra azioni unificata (ex `FastPlayActionsBar` + le righe `HeaderIconButton`
 * copiate nelle schermate).
 *
 * Layout: [primaryContent] oppure la pill primaria con etichetta, poi le azioni
 * [secondary] come icone, quindi l'overflow "⋯" a destra (solo [HeaderActionsVariant.Docked]).
 *
 * L'overflow apre il global bottom sheet: se [overflowContent] è fornito viene
 * usato così com'è (menu ricchi già esistenti, es. `PlaylistsItemMenu`), altrimenti
 * viene generato un [Menu] dalle voci [overflow].
 */
@Composable
fun HeaderActionsBar(
    modifier: Modifier = Modifier,
    variant: HeaderActionsVariant = HeaderActionsVariant.Docked,
    primary: HeaderAction? = null,
    primaryContent: (@Composable () -> Unit)? = null,
    secondary: List<HeaderAction> = emptyList(),
    overflow: List<HeaderAction> = emptyList(),
    overflowContent: (@Composable () -> Unit)? = null,
    primaryFocusRequester: FocusRequester? = null,
) {
    val palette = colorPalette()
    val menuState = LocalGlobalSheetState.current
    val isFloating = variant == HeaderActionsVariant.Floating
    val hasOverflow = overflow.isNotEmpty() || overflowContent != null

    HeaderActionsContainer(
        modifier = modifier,
        isFloating = isFloating,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (primaryContent != null) {
            StaggeredActionSlot(index = 0) { primaryContent() }
        } else primary?.let { action ->
            StaggeredActionSlot(index = 0) {
                PrimaryActionPill(
                    action = action,
                    modifier = primaryFocusRequester?.let { Modifier.focusRequester(it) } ?: Modifier
                )
            }
        }

        secondary.forEachIndexed { index, action ->
            val color = when {
                !action.enabled -> palette.textDisabled
                action.active -> palette.accent
                else -> palette.text
            }
            StaggeredActionSlot(index = index + 1) {
                HeaderIconButton(
                    icon = action.icon,
                    color = color,
                    enabled = action.enabled,
                    modifier = Modifier
                        .size(44.dp)
                        .semantics { contentDescription = action.label },
                    onClick = action.onClick,
                    onLongClick = action.hint?.let { hint ->
                        { SmartMessage(hint, context = globalContext()) }
                    }
                )
            }
        }

        if (!isFloating) Spacer(modifier = Modifier.weight(1f))

        if (hasOverflow) {
            StaggeredActionSlot(index = secondary.size + 1) {
                HeaderIconButton(
                    icon = R.drawable.ellipsis_horizontal,
                    color = palette.text,
                    modifier = Modifier.size(44.dp),
                    onClick = {
                        menuState.display {
                            if (overflowContent != null) {
                                overflowContent()
                            } else {
                                Menu {
                                    overflow.forEach { action ->
                                        MenuEntry(
                                            icon = action.icon,
                                            text = action.label,
                                            enabled = action.enabled,
                                            onClick = {
                                                menuState.hide()
                                                action.onClick()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                )
            }
        }
    }
}

/**
 * Overload "contenitore": applica la surface della barra azioni a contenuti
 * arbitrari (righe azioni legacy con menu ricchi già esistenti), così tutte le
 * schermate condividono lo stesso stile anche durante la migrazione graduale.
 */
@Composable
fun HeaderActionsBar(
    modifier: Modifier = Modifier,
    variant: HeaderActionsVariant = HeaderActionsVariant.Docked,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.SpaceBetween,
    primary: HeaderAction? = null,
    secondary: List<HeaderAction> = emptyList(),
    overflow: List<HeaderAction> = emptyList(),
    overflowContent: (@Composable () -> Unit)? = null,
    primaryFocusRequester: FocusRequester? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val palette = colorPalette()
    val menuState = LocalGlobalSheetState.current
    val isFloating = variant == HeaderActionsVariant.Floating
    val hasOverflow = overflow.isNotEmpty() || overflowContent != null

    HeaderActionsContainer(
        modifier = modifier,
        isFloating = isFloating,
        horizontalArrangement = horizontalArrangement
    ) {
        primary?.let { action ->
            StaggeredActionSlot(index = 0) {
                PrimaryActionPill(
                    action = action,
                    modifier = primaryFocusRequester?.let { Modifier.focusRequester(it) } ?: Modifier
                )
            }
        }
        secondary.forEachIndexed { index, action ->
            val color = when {
                !action.enabled -> palette.textDisabled
                action.active -> palette.accent
                else -> palette.text
            }
            StaggeredActionSlot(index = index + 1) {
                HeaderIconButton(
                    icon = action.icon,
                    color = color,
                    enabled = action.enabled,
                    modifier = Modifier
                        .size(44.dp)
                        .semantics { contentDescription = action.label },
                    onClick = action.onClick,
                    onLongClick = action.hint?.let { hint ->
                        { SmartMessage(hint, context = globalContext()) }
                    }
                )
            }
        }
        content()

        if (hasOverflow) {
            StaggeredActionSlot(index = secondary.size + 2) {
                HeaderIconButton(
                    icon = R.drawable.ellipsis_horizontal,
                    color = palette.text,
                    modifier = Modifier.size(44.dp),
                    onClick = {
                        menuState.display {
                            if (overflowContent != null) {
                                overflowContent()
                            } else {
                                Menu {
                                    overflow.forEach { action ->
                                        MenuEntry(
                                            icon = action.icon,
                                            text = action.label,
                                            enabled = action.enabled,
                                            onClick = {
                                                menuState.hide()
                                                action.onClick()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                )
            }
        }
    }
}

/** Pill primaria con icona + etichetta, tinta d'accento (CTA della schermata). */
@Composable
private fun PrimaryActionPill(
    action: HeaderAction,
    modifier: Modifier = Modifier,
) {
    val palette = colorPalette()
    val contentColor = if (action.enabled) palette.accent else palette.textDisabled

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clip(RoundedCornerShape(atelierShapes().artworkSmall))
        .background(contentColor.copy(alpha = 0.16f))
            .clickable(enabled = action.enabled, onClick = action.onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 14.dp)
    ) {
        Image(
            painter = painterResource(action.icon),
            contentDescription = null,
            colorFilter = ColorFilter.tint(contentColor),
            modifier = Modifier.size(20.dp)
        )
        BasicText(
            text = action.label,
            style = AtelierType.cardTitle.copy(color = contentColor),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

