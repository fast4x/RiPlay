package it.fast4x.riplay.utils

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import it.fast4x.riplay.styling.DesktopAppearance
import it.fast4x.riplay.ui.theme.RiPlayText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import riplay.composeapp.generated.resources.Res
import riplay.composeapp.generated.resources.loader
import java.io.File

@Composable
fun LoadImage(url: String) = AsyncImage(
    model = url,
    contentDescription = null,
    placeholder = painterResource(Res.drawable.loader),
    error = painterResource(Res.drawable.loader),
    fallback = painterResource(Res.drawable.loader),
    contentScale = ContentScale.Crop,
    modifier = Modifier
        .clip(DesktopAppearance.roundness.shape())
        .fillMaxSize()
)

private sealed interface LocalImageState {
    data object Loading : LocalImageState
    data class Loaded(val bitmap: ImageBitmap) : LocalImageState
    data object Failed : LocalImageState
}

/**
 * Carica un'immagine da file locale decodificandola direttamente con Skia.
 *
 * Coil sul desktop non gestisce in modo affidabile gli URI `file:` di Windows
 * (e ricava il formato dall'estensione, mentre le copertine del Vault possono
 * essere WebP con estensione `.jpg`): qui i byte vengono decodificati per
 * contenuto, cosi' la cover compare sempre negli item.
 */
@Composable
fun LocalFileImage(
    file: File,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    val state by produceState<LocalImageState>(
        initialValue = LocalImageState.Loading,
        key1 = file.absolutePath,
        key2 = file.lastModified()
    ) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = file.readBytes()
                if (bytes.isEmpty()) null
                else org.jetbrains.skia.Image.makeFromEncoded(bytes).toComposeImageBitmap()
            }.getOrNull()?.let { LocalImageState.Loaded(it) } ?: LocalImageState.Failed
        }
    }
    val imageModifier = modifier
        .clip(DesktopAppearance.roundness.shape())
        .fillMaxSize()
    when (val current = state) {
        is LocalImageState.Loaded -> Image(
            bitmap = current.bitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = imageModifier
        )
        LocalImageState.Loading -> Image(
            painter = painterResource(Res.drawable.loader),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = imageModifier
        )
        LocalImageState.Failed -> LocalArtworkPlaceholder(modifier = imageModifier)
    }
}

@Composable
fun LocalArtworkPlaceholder(modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(DesktopAppearance.roundness.shape())
            .fillMaxSize()
    ) {
        Icon(
            imageVector = Icons.Filled.Audiotrack,
            contentDescription = null,
            tint = RiPlayText.copy(alpha = 0.35f),
            modifier = Modifier.fillMaxSize(0.55f)
        )
    }
}
