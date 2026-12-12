package it.fast4x.riplay.ui.items

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Blacklist
import it.fast4x.riplay.enums.BlacklistType
import it.fast4x.riplay.musicvault.MusicVaultRepository
import it.fast4x.riplay.ui.components.themed.Switch
import it.fast4x.riplay.ui.styling.semiBold
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.thumbnailShape
import it.fast4x.riplay.utils.typography

/**
 * Riga della blacklist, allineata al linguaggio visivo di Statistiche/Cronologia:
 * copertina 52 dp, titolo, path, badge "Disattivata", switch per abilitare o
 * sospendere il filtro e azione di rimozione.
 */
@Composable
fun BlacklistItem(
    blacklistedItem: Blacklist,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onEnable: () -> Unit = {},
    onRemove: () -> Unit = {},
    onClick: () -> Unit = {}
) {
    val palette = colorPalette()
    val shape = thumbnailShape()

    var thumbnailUrl by remember(blacklistedItem.type, blacklistedItem.path) {
        mutableStateOf<String?>(null)
    }

    // La copertina viene risolta dall'entità originale (non salvata nella
    // blacklist): per le cartelle/playlist si usa l'icona di categoria.
    LaunchedEffect(blacklistedItem.type, blacklistedItem.path) {
        thumbnailUrl = null
        when (blacklistedItem.type) {
            BlacklistType.Song.name, BlacklistType.Video.name ->
                Database.song(blacklistedItem.path).collect { song ->
                    thumbnailUrl = song?.let { item ->
                        MusicVaultRepository.resolveThumbnailUri(item)?.toString() ?: item.thumbnailUrl
                    }
                }

            BlacklistType.Artist.name ->
                Database.artist(blacklistedItem.path).collect { thumbnailUrl = it?.thumbnailUrl }

            BlacklistType.Album.name ->
                Database.album(blacklistedItem.path).collect { thumbnailUrl = it?.thumbnailUrl }
        }
    }

    val fallbackIcon = when (blacklistedItem.type) {
        BlacklistType.Folder.name -> R.drawable.folder
        BlacklistType.Playlist.name -> R.drawable.playlist
        BlacklistType.Album.name -> R.drawable.album
        BlacklistType.Artist.name -> R.drawable.artist
        BlacklistType.Video.name -> R.drawable.video
        else -> R.drawable.musical_notes
    }

    val titleColor = if (enabled) palette.text else palette.textDisabled
    val subtitleColor = if (enabled) palette.textSecondary else palette.textDisabled

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(shape)
                .background(palette.background2)
                .alpha(if (enabled) 1f else 0.55f),
            contentAlignment = Alignment.Center
        ) {
            if (!thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(shape)
                )
            } else {
                Icon(
                    painter = painterResource(fallbackIcon),
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(
                    text = cleanPrefix(blacklistedItem.name ?: blacklistedItem.path),
                    style = typography().s.semiBold.copy(
                        color = titleColor,
                        textDecoration = if (enabled) TextDecoration.None else TextDecoration.LineThrough
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                if (!enabled) {
                    Spacer(modifier = Modifier.width(8.dp))
                    BasicText(
                        text = stringResource(R.string.blacklist_disabled),
                        style = typography().xxxs.semiBold.copy(color = palette.textSecondary),
                        maxLines = 1,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.background3.copy(alpha = 0.7f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.size(2.dp))

            BasicText(
                text = blacklistedItem.path,
                style = typography().xxs.copy(color = subtitleColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Interruttore compatto: abilita/sospende il filtro senza rimuovere
        // l'elemento dalla blacklist.
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onEnable)
                .padding(vertical = 6.dp, horizontal = 2.dp)
        ) {
            Switch(isChecked = enabled)
        }

        IconButton(onClick = onRemove) {
            Icon(
                painter = painterResource(R.drawable.trash),
                contentDescription = stringResource(R.string.delete),
                tint = palette.red,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
