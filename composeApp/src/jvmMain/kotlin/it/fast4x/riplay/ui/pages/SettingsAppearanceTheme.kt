package it.fast4x.riplay.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.enums.ThumbnailRoundness
import it.fast4x.riplay.i18n.ds
import it.fast4x.riplay.styling.DesktopAccent
import it.fast4x.riplay.styling.DesktopAppearance
import it.fast4x.riplay.styling.DesktopThemeMode
import it.fast4x.riplay.styling.DesktopThemePreset
import it.fast4x.riplay.ui.components.RiPlayAccent
import it.fast4x.riplay.ui.components.desktopListItemHover
import it.fast4x.riplay.ui.theme.RiPlayText

/**
 * Card standard della tab Aspetto (stessa veste delle card di Generale).
 */
@Composable
private fun AppearanceCard(
    title: String,
    description: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(RiPlayText.copy(alpha = 0.06f))
            .padding(12.dp)
    ) {
        Text(
            text = title,
            color = RiPlayText,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = description,
            color = RiPlayText.copy(alpha = 0.55f),
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        Spacer(Modifier.height(10.dp))
        content()
    }
}

/**
 * Scelta della modalita' tema: Scuro / Nero OLED / Chiaro / Sistema.
 */
@Composable
fun ThemeModeSection() {
    val current = DesktopAppearance.mode
    AppearanceCard(
        title = ds("settings.appearance.theme.title"),
        description = ds("settings.appearance.theme.desc")
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            DesktopThemeMode.entries.forEach { mode ->
                val active = mode == current
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) RiPlayAccent else RiPlayText.copy(alpha = 0.08f))
                        .desktopListItemHover(
                            shape = RoundedCornerShape(10.dp),
                            hoverColor = if (active) Color.White.copy(alpha = 0.16f) else RiPlayText.copy(alpha = 0.12f),
                            hoverScale = 1.03f
                        )
                        .clickable { DesktopAppearance.setMode(mode) }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                ) {
                    Text(
                        text = ds("settings.appearance.theme.${mode.key}"),
                        color = if (active) Color.Black else RiPlayText.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (current == DesktopThemeMode.System) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = ds("settings.appearance.theme.system_hint"),
                color = RiPlayText.copy(alpha = 0.5f),
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
    }
}

/**
 * Galleria dei temi preimpostati (dal catalogo docs/themes): un click
 * applica tema + forma copertine insieme. La card selezionata ha il bordo
 * accent.
 */
@Composable
fun ThemePresetsSection() {
    AppearanceCard(
        title = ds("settings.appearance.presets.title"),
        description = ds("settings.appearance.presets.desc")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            DesktopAppearance.PRESETS.chunked(3).forEach { rowPresets ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowPresets.forEach { preset ->
                        PresetCard(preset = preset, modifier = Modifier.weight(1f))
                    }
                    // mantiene le card della stessa larghezza anche nell'ultima riga
                    repeat(3 - rowPresets.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetCard(preset: DesktopThemePreset, modifier: Modifier = Modifier) {
    val selected = DesktopAppearance.matchesPreset(preset)
    val previewBg = DesktopAppearance.previewBackground(preset)
    val previewText = DesktopAppearance.previewText(preset)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) RiPlayAccent.copy(alpha = 0.14f) else RiPlayText.copy(alpha = 0.05f))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) RiPlayAccent else RiPlayText.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp)
            )
            .desktopListItemHover(
                shape = RoundedCornerShape(10.dp),
                hoverScale = 1.02f
            )
            .clickable { DesktopAppearance.applyPreset(preset) }
            .padding(8.dp)
    ) {
        // anteprima in miniatura del tema: sfondo, testo, accent e forma copertina
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(previewBg)
                .padding(7.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(preset.roundness.shape())
                        .background(RiPlayAccent.copy(alpha = 0.85f))
                )
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Aa",
                        color = previewText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 12.sp
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .width(26.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(previewText.copy(alpha = 0.45f))
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = ds("appearance.preset.${preset.id}.name"),
            color = if (selected) RiPlayAccent else RiPlayText,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = ds("appearance.preset.${preset.id}.desc"),
            color = RiPlayText.copy(alpha = 0.5f),
            fontSize = 10.sp,
            lineHeight = 13.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Forma degli angoli delle copertine (None / Light / Medium / Heavy).
 */
@Composable
fun RoundnessSection() {
    val current = DesktopAppearance.roundness
    AppearanceCard(
        title = ds("settings.appearance.roundness.title"),
        description = ds("settings.appearance.roundness.desc")
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            ThumbnailRoundness.entries.forEach { roundness ->
                val active = roundness == current
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) RiPlayAccent.copy(alpha = 0.14f) else RiPlayText.copy(alpha = 0.06f))
                        .border(
                            width = if (active) 1.5.dp else 1.dp,
                            color = if (active) RiPlayAccent else RiPlayText.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .desktopListItemHover(
                            shape = RoundedCornerShape(10.dp),
                            hoverScale = 1.03f
                        )
                        .clickable { DesktopAppearance.setRoundness(roundness) }
                        .padding(vertical = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(roundness.shape())
                            .background(if (active) RiPlayAccent else RiPlayText.copy(alpha = 0.45f))
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = ds("settings.appearance.roundness.${roundness.name.lowercase()}"),
                        color = if (active) RiPlayAccent else RiPlayText.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

/**
 * Interruttore "Accent dalla copertina": il colore identita' dell'app segue
 * il colore dominante della copertina del brano in riproduzione.
 */
@Composable
fun DynamicCoverAccentSection() {
    val enabled = DesktopAppearance.dynamicCoverAccent
    val coverColor = DesktopAppearance.coverAccentState.value

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(RiPlayText.copy(alpha = 0.06f))
            .desktopListItemHover(
                shape = RoundedCornerShape(12.dp),
                hoverColor = RiPlayText.copy(alpha = 0.09f),
                hoverScale = 1.01f
            )
            .clickable { DesktopAppearance.setDynamicCoverAccent(!enabled) }
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ds("settings.appearance.cover_accent.title"),
                    color = if (enabled) RiPlayAccent else RiPlayText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = ds("settings.appearance.cover_accent.desc"),
                    color = RiPlayText.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = enabled,
                onCheckedChange = { DesktopAppearance.setDynamicCoverAccent(it) },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = RiPlayAccent,
                    checkedThumbColor = Color(0xFF0B0B10),
                    uncheckedTrackColor = RiPlayText.copy(alpha = 0.12f),
                    uncheckedThumbColor = RiPlayText.copy(alpha = 0.75f),
                    uncheckedBorderColor = RiPlayText.copy(alpha = 0.18f)
                )
            )
        }
        if (enabled) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (coverColor != null) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(coverColor)
                            .border(1.dp, RiPlayText.copy(alpha = 0.3f), CircleShape)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = ds(
                            "settings.appearance.cover_accent.active",
                            "color" to DesktopAccent.toHex(coverColor)
                        ),
                        color = RiPlayText.copy(alpha = 0.6f),
                        fontSize = 11.sp
                    )
                } else {
                    Text(
                        text = ds("settings.appearance.cover_accent.waiting"),
                        color = RiPlayText.copy(alpha = 0.5f),
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}
