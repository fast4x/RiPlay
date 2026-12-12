package it.fast4x.riplay.utils

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Shape
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.fast4x.riplay.Dependencies
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.LocalPlayerServiceBinder
import it.fast4x.riplay.MainApplication
import it.fast4x.riplay.cast.ritune.models.RiTuneDevice
import it.fast4x.riplay.cast.upnp.models.UpnpDevice
import it.fast4x.riplay.ui.styling.LocalAppearance
import it.fast4x.riplay.ui.styling.dialogShape
import it.fast4x.riplay.ui.styling.sheetShape
import it.fast4x.riplay.ui.styling.surfaceShape

@Composable
fun getAppSettingsForComposable() = LocalAppSettingsManager.current.activeSettings.collectAsStateWithLifecycle().value

fun getAppSettings() = (appContext() as MainApplication).appSettingsManager.activeSettings.value

@Composable
fun typography() = LocalAppearance.current.typography

@Composable
@ReadOnlyComposable
fun colorPalette() = LocalAppearance.current.colorPalette

@Composable
fun thumbnailShape() = LocalAppearance.current.thumbnailShape

@Composable
fun showSearchIconInNav() = getAppSettingsForComposable().showSearchTab

@Composable
fun showStatsIconInNav() = getAppSettingsForComposable().showStatsInNavbar

fun appContext(): Context = Dependencies.application.applicationContext
fun globalContext(): Context = Dependencies.application
fun getlastFmSessionKey() = getAppSettings().lastFMSessionToken

@Composable
@ReadOnlyComposable
fun getRoundnessShape(): Shape = LocalAppearance.current.thumbnailShape

@Composable
@ReadOnlyComposable
fun getSurfaceShape(): Shape = LocalAppearance.current.thumbnailRoundness.surfaceShape()

@Composable
@ReadOnlyComposable
fun getDialogShape(): Shape = LocalAppearance.current.thumbnailRoundness.dialogShape()

@Composable
@ReadOnlyComposable
fun getSheetShape(): Shape = LocalAppearance.current.thumbnailRoundness.sheetShape()

fun isPersistentQueueEnabled() = getAppSettings().persistentQueue
fun isPipModeAutoEnabled() = getAppSettings().enablePictureInPictureAuto
fun isEnabledLastFm() = getAppSettings().isEnabledLastFM && getlastFmSessionKey().isNotEmpty()

fun getListenBrainzToken() = getAppSettings().listenBrainzToken

// Server ListenBrainz impostato dall'utente: vuoto = server ufficiale.
// Viene normalizzato in base URL API completo prima dell'uso (vedi ListenBrainzService).
fun getListenBrainzServerUrl() = getAppSettings().listenBrainzServerUrl

fun isEnabledListenBrainz() = getAppSettings().isEnabledListenBrainz && getListenBrainzToken().isNotEmpty()


object GlobalSharedData {
    var riTuneDevices: MutableState<List<RiTuneDevice>> = mutableStateOf(emptyList())
    var riTuneConnected = mutableStateOf(false)
    var riTuneError: MutableState<String?> = mutableStateOf(null)
    val riTuneCastActive: Boolean
        get() = riTuneDevices.value.any { it.selected }

    var upnpDevices: MutableState<List<UpnpDevice>> = mutableStateOf(emptyList())
    var upnpConnected = mutableStateOf(false)
    var upnpError: MutableState<String?> = mutableStateOf(null)
    val upnpCastActive: Boolean
        get() = upnpDevices.value.any { it.selected }

    // Server di streaming locale (Fase 2): stato per la UI (selettore cast, impostazioni)
    var relayServerRunning = mutableStateOf(false)
    var relayServerUrl: MutableState<String?> = mutableStateOf(null)

    var chromecastConnected = mutableStateOf(false)

    var androidAutoConnected = mutableStateOf(false)
}


