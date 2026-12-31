package it.fast4x.riplay.extensions.appearancesettings.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import it.fast4x.riplay.R
import it.fast4x.riplay.extensions.appearancesettings.models.AppearancePreset
import it.fast4x.riplay.ui.components.themed.IconButton
import it.fast4x.riplay.ui.components.themed.rememberAndroidPressScale
import it.fast4x.riplay.ui.styling.medium
import it.fast4x.riplay.utils.getSurfaceShape
import it.fast4x.riplay.utils.typography

@Composable
fun ThemeGalleryOverlay(
    presets: List<AppearancePreset>,
    activePresetId: String?,
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onSelect: (AppearancePreset) -> Unit
) {
    val normalized = query.trim().lowercase()
    val filtered = presets.filter { preset ->
        normalized.isEmpty() ||
            preset.name.lowercase().contains(normalized) ||
            preset.author?.lowercase()?.contains(normalized) == true ||
            preset.tags.any { it.contains(normalized, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ThemeManagerPalette.background0)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = {
                    Text(
                        text = stringResource(R.string.settings_themes_search),
                        color = ThemeManagerPalette.textSecondary,
                        style = typography().xs
                    )
                },
                textStyle = typography().xs.copy(color = ThemeManagerPalette.text),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ThemeManagerPalette.accent,
                    unfocusedBorderColor = ThemeManagerPalette.textDisabled,
                    cursorColor = ThemeManagerPalette.accent,
                    focusedTextColor = ThemeManagerPalette.text,
                    unfocusedTextColor = ThemeManagerPalette.text,
                    focusedPlaceholderColor = ThemeManagerPalette.textSecondary,
                    unfocusedPlaceholderColor = ThemeManagerPalette.textSecondary,
                    focusedContainerColor = ThemeManagerPalette.background1,
                    unfocusedContainerColor = ThemeManagerPalette.background1
                )
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                icon = R.drawable.close,
                color = ThemeManagerPalette.text,
                indication = ripple(false),
                onClick = onClose,
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            Text(
                text = stringResource(R.string.settings_themes_no_results),
                color = ThemeManagerPalette.textSecondary,
                style = typography().s,
                modifier = Modifier.padding(top = 24.dp)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 140.dp),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(filtered, key = { _, preset -> preset.id }) { _, preset ->
                    ThemeGalleryCard(
                        preset = preset,
                        active = preset.id == activePresetId,
                        modifier = Modifier.animateItem(),
                        onClick = { onSelect(preset) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeGalleryCard(
    preset: AppearancePreset,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressScale = rememberAndroidPressScale(
        interactionSource = interactionSource,
        pressedScale = 0.97f
    )
    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(getSurfaceShape())
            .background(
                if (active) ThemeManagerPalette.accent.copy(alpha = 0.16f)
                else ThemeManagerPalette.background1
            )
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            if (!preset.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = preset.imageUrl,
                    contentDescription = preset.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(preset.imageRes ?: R.drawable.theme_preview_placeholder),
                    contentDescription = preset.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (active) {
                Text(
                    text = stringResource(R.string.settings_themes_active_badge),
                    style = typography().xxxs.medium,
                    color = ThemeManagerPalette.onAccent,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .background(
                            ThemeManagerPalette.accent,
                            RoundedCornerShape(50)
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(
                text = preset.name,
                style = typography().s.medium,
                color = ThemeManagerPalette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = preset.author ?: preset.source.name,
                style = typography().xxxs,
                color = ThemeManagerPalette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}