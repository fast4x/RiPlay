package it.fast4x.riplay.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.i18n.ds
import it.fast4x.riplay.ui.components.RiPlayAccent
import it.fast4x.riplay.ui.components.desktopListItemHover
import it.fast4x.riplay.ui.theme.RiPlayText
import it.fast4x.riplay.utils.DesktopEqualizer
import it.fast4x.riplay.utils.DesktopEqualizerPreset
import it.fast4x.riplay.utils.DesktopPlayerSettings
import it.fast4x.riplay.utils.DesktopRepeatMode

/**
 * TAB "PLAYER" delle impostazioni desktop (parita' con la tab Player di
 * Android, limitata alle opzioni realmente supportate dai motori desktop):
 *  - auto-radio in coda;
 *  - massimo brani accodati dalle raccolte;
 *  - shuffle globale;
 *  - modalita' di ripetizione (Off / Tutto / Brano).
 */
@Composable
fun PlayerTab() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PlayerSwitchCard(
            title = ds("settings.player.autoradio.title"),
            description = ds("settings.player.autoradio.desc"),
            checked = DesktopPlayerSettings.autoRadioEnabled,
            onChecked = { DesktopPlayerSettings.setAutoRadio(it) }
        )
        PlayerSwitchCard(
            title = ds("settings.player.shuffle.title"),
            description = ds("settings.player.shuffle.desc"),
            checked = DesktopPlayerSettings.shuffleEnabled,
            onChecked = { DesktopPlayerSettings.setShuffleEnabled(it) }
        )
        PlayerChoiceCard(
            title = ds("settings.player.repeat.title"),
            description = ds("settings.player.repeat.desc")
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                DesktopRepeatMode.entries.forEach { mode ->
                    val active = DesktopPlayerSettings.repeatMode == mode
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
                            .clickable { DesktopPlayerSettings.setRepeatMode(mode) }
                            .padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = ds("settings.player.repeat.${mode.key}"),
                            color = if (active) Color.Black else RiPlayText.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
        PlayerChoiceCard(
            title = ds("settings.player.maxqueue.title"),
            description = ds("settings.player.maxqueue.desc")
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                DesktopPlayerSettings.MAX_QUEUE_OPTIONS.forEach { option ->
                    val active = DesktopPlayerSettings.maxQueueItems == option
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
                            .clickable { DesktopPlayerSettings.setMaxQueueItems(option) }
                            .padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = option.toString(),
                            color = if (active) Color.Black else RiPlayText.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        // Equalizer: si applica ai brani riprodotti dal motore locale (VLC)
        PlayerSwitchCard(
            title = ds("settings.player.equalizer.title"),
            description = ds("settings.player.equalizer.desc"),
            checked = DesktopEqualizer.enabled,
            onChecked = { DesktopEqualizer.setEnabled(it) }
        )
        PlayerChoiceCard(
            title = ds("settings.player.equalizer.presets_title"),
            description = ds("settings.player.equalizer.presets_desc")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DesktopEqualizerPreset.entries.chunked(4).forEach { rowPresets ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowPresets.forEach { preset ->
                            val active = DesktopEqualizer.enabled && DesktopEqualizer.preset == preset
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
                                    .clickable { DesktopEqualizer.setPreset(preset) }
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                            ) {
                                Text(
                                    text = ds("settings.player.equalizer.${preset.key}"),
                                    color = if (active) Color.Black else RiPlayText.copy(alpha = 0.85f),
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            }
                        }
                        repeat(4 - rowPresets.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerSwitchCard(
    title: String,
    description: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(RiPlayText.copy(alpha = 0.06f))
            .border(1.dp, RiPlayText.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
            .desktopListItemHover(
                shape = RoundedCornerShape(14.dp),
                hoverColor = RiPlayText.copy(alpha = 0.08f),
                hoverScale = 1.01f
            )
            .clickable { onChecked(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (checked) RiPlayAccent else RiPlayText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = description,
                color = RiPlayText.copy(alpha = 0.55f),
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChecked,
            colors = SwitchDefaults.colors(
                checkedTrackColor = RiPlayAccent,
                checkedThumbColor = Color(0xFF0B0B10),
                uncheckedTrackColor = RiPlayText.copy(alpha = 0.12f),
                uncheckedThumbColor = RiPlayText.copy(alpha = 0.75f),
                uncheckedBorderColor = RiPlayText.copy(alpha = 0.18f)
            )
        )
    }
}

@Composable
private fun PlayerChoiceCard(
    title: String,
    description: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(RiPlayText.copy(alpha = 0.06f))
            .border(1.dp, RiPlayText.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = title,
            color = RiPlayText,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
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
