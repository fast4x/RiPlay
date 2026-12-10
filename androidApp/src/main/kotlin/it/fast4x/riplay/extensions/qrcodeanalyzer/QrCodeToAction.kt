package it.fast4x.riplay.extensions.qrcodeanalyzer

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import android.net.Uri
import it.fast4x.environment.Environment
import it.fast4x.environment.requests.song
import it.fast4x.riplay.MainApplication
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.services.playback.PlayerService
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.utils.LOCAL_KEY_PREFIX
import it.fast4x.riplay.utils.appContext
import it.fast4x.riplay.utils.asMediaItem
import it.fast4x.riplay.utils.forcePlay
import it.fast4x.riplay.utils.isExplicit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(UnstableApi::class)
suspend fun qrCodeToAction(content: String, binder: PlayerService.Binder, navController: NavController){
    if (content.isNotEmpty()) {

        if (isThemeLink(content)) {
            themeLinkToAction(content)
            return
        }

        val context = appContext()
        val appSettingsManager = (context as MainApplication).appSettingsManager

        val parts = content.split(":")

        if (parts.size >= 3) {
            val action = parts[1]
            val isLocal = parts[2] == LOCAL_KEY_PREFIX
            val mediaId = if (isLocal) parts[3] else parts[2]

            when(action) {
                "play" -> {
                    val mediaItem = if (!isLocal)
                        Environment.song(mediaId)?.getOrNull()?.asMediaItem
                    else Database.songDao().getById(mediaId)?.asMediaItem

                    mediaItem?.let { media ->
                        withContext(Dispatchers.Main) {
                            if (!media.isExplicit && !appSettingsManager.activeSettings.value.parentalControlEnabled)
                                binder.hybridPlayer.forcePlay(media)
                            else
                                SmartMessage(
                                    "Parental control is enabled",
                                    PopupType.Warning,
                                    context = context
                                )
                        }
                    }
                }
                "artist" -> { navController.navigate(route = "${NavRoutes.artist.name}/$mediaId")}
                "album" -> { navController.navigate(route = "${NavRoutes.album.name}/$mediaId")}
                "localPlaylist" -> { navController.navigate(route = "${NavRoutes.localPlaylist.name}/$mediaId") }
                "playlist" -> { navController.navigate(route = "${NavRoutes.playlist.name}/$mediaId") }

            }

        }
    }
}

/** True per link/codici tema supportati (deep link, catalogo, manifest, RP1). */
fun isThemeLink(content: String): Boolean {
    if (content.startsWith("RP1:", ignoreCase = true)) return true

    val uri = runCatching { Uri.parse(content) }.getOrNull() ?: return false

    if (uri.scheme == "riplay" && uri.host == "theme") return true

    if (uri.scheme == "https" && uri.host == "fast4x.github.io") {
        val path = uri.path ?: return false
        if (!path.startsWith("/RiPlay/themes")) return false
        return uri.getQueryParameter("id") != null ||
            uri.getQueryParameter("data") != null ||
            path.endsWith("theme.json")
    }

    if (uri.scheme == "https" && uri.host == "raw.githubusercontent.com") {
        val path = uri.path ?: return false
        return path.contains("/themes/") && path.endsWith("theme.json")
    }

    return false
}

/** Importa un tema da un deep link/codice e lo applica. */
suspend fun themeLinkToAction(content: String) {
    val context = appContext()
    val manager = (context as MainApplication).appearanceSettingsManager

    manager.appearanncePresetRepository.loadSharedPreset(content)
        .onSuccess { preset ->
            manager.applyPreset(preset)
            withContext(Dispatchers.Main) {
                SmartMessage(
                    "Theme applied: ${preset.name}",
                    type = PopupType.Info,
                    context = context
                )
            }
        }
        .onFailure {
            withContext(Dispatchers.Main) {
                SmartMessage(
                    "Invalid or unsupported theme link",
                    type = PopupType.Warning,
                    context = context
                )
            }
        }
}
