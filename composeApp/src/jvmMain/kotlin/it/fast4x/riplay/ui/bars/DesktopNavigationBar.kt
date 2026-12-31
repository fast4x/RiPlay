package it.fast4x.riplay.ui.bars

import it.fast4x.riplay.i18n.ds
import it.fast4x.riplay.ui.components.desktopScale
import it.fast4x.riplay.ui.components.rememberDesktopPressScale

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.ui.components.RiPlayAccent
import it.fast4x.riplay.ui.theme.RiPlayDivider
import it.fast4x.riplay.ui.theme.RiPlaySurface
import it.fast4x.riplay.ui.theme.RiPlayText
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import riplay.composeapp.generated.resources.Res
import riplay.composeapp.generated.resources.album
import riplay.composeapp.generated.resources.artists
import riplay.composeapp.generated.resources.folder
import riplay.composeapp.generated.resources.home
import riplay.composeapp.generated.resources.library
import riplay.composeapp.generated.resources.musical_notes
import riplay.composeapp.generated.resources.search
import riplay.composeapp.generated.resources.settings

/**
 * Sezioni della libreria desktop (stesse voci della navigazione Android).
 */
enum class DesktopSection(val label: String) {
    HOME("Home"),
    NEW_RELEASES("Nuove uscite"),
    SEARCH("Search"),
    SONGS("Songs"),
    ARTISTS("Artists"),
    ALBUMS("Albums"),
    PLAYLISTS("Playlists"),
    LOCAL("Locali"),
    STATISTICS("Statistiche"),
    HISTORY("Cronologia"),
    SETTINGS("Impostazioni")
}

/**
 * Navigazione desktop: RAIL LATERALE VERTICALE (stile app musicali desktop)
 * al posto della barra in basso "da telefono".
 *
 * Le voci sono raggruppate per intento:
 *  - Scopri: Home, Cerca;
 *  - Libreria: Brani, Artisti, Album, Playlist;
 *  - Locale: File locali;
 *  - Impostazioni fissata in fondo.
 * Ogni voce ha pill accent quando attiva e un leggero hover; l'etichetta e'
 * sotto l'icona come nella barra precedente.
 */
@Composable
fun DesktopNavigationBar(
    currentSection: DesktopSection,
    onSectionSelected: (DesktopSection) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
        modifier = modifier
            .fillMaxHeight()
            .width(84.dp)
            .background(RiPlaySurface)
            .padding(vertical = 10.dp)
    ) {
        val groups = listOf(
            listOf(DesktopSection.HOME, DesktopSection.NEW_RELEASES, DesktopSection.SEARCH),
            listOf(
                DesktopSection.SONGS,
                DesktopSection.ARTISTS,
                DesktopSection.ALBUMS,
                DesktopSection.PLAYLISTS
            ),
            listOf(DesktopSection.LOCAL),
            listOf(DesktopSection.STATISTICS, DesktopSection.HISTORY)
        )
        // Le voci scorrono se la finestra e' bassa; Impostazioni resta fissa in fondo.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            groups.forEachIndexed { index, group ->
                if (index > 0) RailGroupDivider()
                group.forEach { section ->
                    RailItem(
                        section = section,
                        active = section == currentSection,
                        onClick = { onSectionSelected(section) }
                    )
                }
            }
        }
        RailGroupDivider()
        RailItem(
            section = DesktopSection.SETTINGS,
            active = currentSection == DesktopSection.SETTINGS,
            onClick = { onSectionSelected(DesktopSection.SETTINGS) }
        )
    }
}

@Composable
private fun RailGroupDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        HorizontalDivider(color = RiPlayDivider.copy(alpha = 0.45f), thickness = 1.dp)
    }
}

@Composable
private fun RailItem(
    section: DesktopSection,
    active: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val scale = rememberDesktopPressScale(
        interactionSource = interactionSource,
        hoverScale = 1.04f,
        pressedScale = 0.95f
    )

    val iconRes: DrawableResource? = when (section) {
        DesktopSection.HOME -> Res.drawable.home
        DesktopSection.NEW_RELEASES -> null
        DesktopSection.SEARCH -> Res.drawable.search
        DesktopSection.SONGS -> Res.drawable.musical_notes
        DesktopSection.ARTISTS -> Res.drawable.artists
        DesktopSection.ALBUMS -> Res.drawable.album
        DesktopSection.PLAYLISTS -> Res.drawable.library
        DesktopSection.LOCAL -> Res.drawable.folder
        DesktopSection.STATISTICS, DesktopSection.HISTORY -> null
        DesktopSection.SETTINGS -> Res.drawable.settings
    }
    val tint = if (active) RiPlayAccent else RiPlayText.copy(alpha = if (hovered) 0.85f else 0.5f)
    val pill = when {
        active -> RiPlayAccent.copy(alpha = 0.14f)
        hovered -> RiPlayText.copy(alpha = 0.07f)
        else -> Color.Transparent
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .padding(horizontal = 4.dp, vertical = 3.dp)
            .fillMaxWidth()
            .desktopScale(scale)
            .clip(RoundedCornerShape(14.dp))
            .background(pill)
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .padding(vertical = 7.dp)
    ) {
        if (iconRes != null) {
            Image(
                painter = painterResource(iconRes),
                colorFilter = ColorFilter.tint(tint),
                contentDescription = sectionLabel(section),
                modifier = Modifier.size(21.dp)
            )
        } else {
            Icon(
                imageVector = when (section) {
                    DesktopSection.HISTORY -> Icons.Filled.History
                    DesktopSection.NEW_RELEASES -> Icons.Filled.NewReleases
                    else -> Icons.Filled.BarChart
                },
                contentDescription = sectionLabel(section),
                tint = tint,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = sectionLabel(section),
            color = tint,
            fontSize = 10.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Etichetta localizzata della sezione di navigazione. */
private fun sectionLabel(section: DesktopSection): String = when (section) {
    DesktopSection.HOME -> ds("nav.home")
    DesktopSection.NEW_RELEASES -> ds("nav.new_releases")
    DesktopSection.SEARCH -> ds("nav.search")
    DesktopSection.SONGS -> ds("nav.songs")
    DesktopSection.ARTISTS -> ds("nav.artists")
    DesktopSection.ALBUMS -> ds("nav.albums")
    DesktopSection.PLAYLISTS -> ds("nav.playlists")
    DesktopSection.LOCAL -> ds("nav.local")
    DesktopSection.STATISTICS -> ds("nav.statistics")
    DesktopSection.HISTORY -> ds("nav.history")
    DesktopSection.SETTINGS -> ds("nav.settings")
}
