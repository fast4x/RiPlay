package it.fast4x.riplay.ui.screens.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.R
import it.fast4x.riplay.cast.upnp.RelayLinkRow
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.server.RelayManager
import it.fast4x.riplay.server.isMusicAssistantBridgeSupported
import it.fast4x.riplay.ui.components.themed.HeaderWithIcon
import it.fast4x.riplay.ui.components.themed.Search
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.components.themed.settingsGroupCard
import it.fast4x.riplay.ui.components.themed.settingsGroupHeader
import it.fast4x.riplay.ui.components.themed.settingsHeaderItem
import it.fast4x.riplay.ui.components.themed.settingsSearchBarItem
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.bold
import it.fast4x.riplay.utils.LazyListContainer
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.typography
import kotlinx.coroutines.launch

/**
 * Tab "Rete locale" delle impostazioni.
 *
 * Raccoglie tutto ciò che RiPlay espone sulla rete Wi-Fi locale. Per ora
 * ospita il server di streaming (Relay, modulo condiviso `relayserver`) e il
 * Music Assistant bridge (`riplay-bridge`), spostati qui dalla tab Generale
 * senza alcun cambio di comportamento: stessi setting (`streamRelayEnabled`,
 * `maBridgeEnabled`), stessa logica di avvio/stop e riavvio del server.
 *
 * Qui verrà aggiunto il pannello della Sessione di gruppo (codice effimero,
 * QR, regole, ospiti): la tab è il punto unico di configurazione della parte
 * LAN. La scelta del tipo di cast/dispositivo resta invece in Generale,
 * perché è un'uscita audio contestuale al player.
 */
@ExperimentalAnimationApi
@UnstableApi
@Composable
fun NetworkSettings(
    navController: NavController
) {
    val context = LocalContext.current
    val search = Search.init(alwaysVisible = true)
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    val navigationBarPosition = appSettings.navigationBarPosition
    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .background(colorPalette().background0)
            .fillMaxHeight()
            .fillMaxWidth(
                if (navigationBarPosition == NavigationBarPosition.Left ||
                    navigationBarPosition == NavigationBarPosition.Top ||
                    navigationBarPosition == NavigationBarPosition.Bottom
                ) 1f
                else Dimensions.contentWidthRightBar
            )
    ) {
        val state = rememberLazyListState()
        LazyListContainer(
            state = state
        ) {
            LazyColumn(
                state = state,
                contentPadding = PaddingValues(bottom = Dimensions.bottomSpacer)
            ) {
                settingsHeaderItem {
                    HeaderWithIcon(
                        title = stringResource(R.string.tab_network),
                        iconId = R.drawable.share_social,
                        enabled = false,
                        showIcon = true,
                        modifier = Modifier,
                        onClick = {},
                        navController = navController
                    )
                }

                settingsSearchBarItem {
                    search.SearchBar(this)
                }
                // La ricerca filtra anche sulle stringhe storiche del relay:
                // chi cerca "server", "relay" o "streaming" trova comunque la voce.
                if (search.matchesAny(
                        R.string.upnp_relay_server,
                        R.string.upnp_relay_server_info,
                        R.string.ma_bridge_server,
                        R.string.ma_bridge_server_info
                    )
                ) {
                    settingsGroupHeader(title = context.resources.getString(R.string.upnp_relay_server))

                    settingsGroupCard {

                        // Fase 2: server di streaming locale (sorgente per il cast UPnP dei
                        // file locali + sorgente generica per player esterni via playlist M3U)
                        SwitchSettingEntry(
                            title = stringResource(R.string.upnp_relay_server),
                            text = stringResource(R.string.upnp_relay_server_info),
                            isChecked = appSettings.streamRelayEnabled,
                            onCheckedChange = {
                                coroutineScope.launch {
                                    // Avvia o ferma il server di streaming subito
                                    if (it) RelayManager.startIfEnabled(true)
                                    else RelayManager.stop()

                                    val new = appSettingsManager.activeSettings.value.copy(
                                        streamRelayEnabled = it
                                    )
                                    appSettingsManager.updateSettings(new)
                                }
                            },
                            icon = R.drawable.server,
                        )

                        AnimatedVisibility(visible = appSettings.streamRelayEnabled) {
                            Column(
                                modifier = Modifier.padding(start = 45.dp)
                            ) {

                                val relayRunning = RelayManager.running.collectAsState().value
                                val relayUrl = RelayManager.baseUrl.collectAsState().value
                                val clipboard = LocalClipboardManager.current

                                // r2: l'IP LAN puo' cambiare (riconnessione Wi-Fi): a ogni apertura del
                                // selettore ricalcoliamo l'indirizzo mostrato.
                                LaunchedEffect(Unit) { RelayManager.refreshUrl() }

                                Spacer(modifier = Modifier.height(20.dp))

                                if (relayRunning && relayUrl != null) {

                                    fun copyToClipboard(url: String) {
                                        clipboard.setText(AnnotatedString(url))
                                        SmartMessage(
                                            context.resources.getString(R.string.upnp_relay_server_copied),
                                            PopupType.Info,
                                            context = context
                                        )
                                    }

                                    RelayLinkRow(
                                        label = stringResource(R.string.upnp_relay_server_url),
                                        url = relayUrl,
                                        onClick = { copyToClipboard(relayUrl) }
                                    )
                                    RelayLinkRow(
                                        label = stringResource(R.string.upnp_relay_server_playlist),
                                        url = "$relayUrl/playlist.m3u",
                                        onClick = { copyToClipboard("$relayUrl/playlist.m3u") }
                                    )
                                } else if (relayRunning) {
                                    // r2: server in ascolto ma senza IPv4 LAN utilizzabile (Wi-Fi spento,
                                    // rete senza DHCP o range non standard): il server FUNZIONA ma non
                                    // abbiamo un indirizzo da mostrare/copiare.
                                    Text(
                                        text = stringResource(R.string.upnp_relay_server_active),
                                        color = colorPalette().text,
                                        style = typography().xs.bold,
                                        modifier = Modifier.padding(bottom = 2.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.upnp_relay_server_no_ip),
                                        color = colorPalette().text,
                                        style = typography().xs.bold,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                } else {
                                    Text(
                                        text = stringResource(R.string.upnp_relay_server_inactive),
                                        color = colorPalette().text,
                                        style = typography().xs.bold,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                }

                                // Music Assistant (riplay-bridge): espone la libreria via
                                // API REST /api/v1 NELLO STESSO server di streaming. Il
                                // modulo si monta all'avvio del server: un cambio di
                                // setting richiede il riavvio (stop + startIfEnabled con
                                // la nuova configurazione del provider in AndroidRelay).
                                // Il bridge esiste SOLO nella versione FOSS (richiesta
                                // della community Music Assistant): nelle build full
                                // l'interruttore non compare e il modulo non viene mai
                                // montato (actual stub, MusicAssistantBridgeStub.kt).
                                if (isMusicAssistantBridgeSupported) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    SwitchSettingEntry(
                                        title = stringResource(R.string.ma_bridge_server),
                                        text = stringResource(R.string.ma_bridge_server_info),
                                        isChecked = appSettings.maBridgeEnabled,
                                        onCheckedChange = {
                                            coroutineScope.launch {
                                                // Riavvio del server per rimontare/smontare il modulo bridge
                                                RelayManager.stop()
                                                RelayManager.startIfEnabled(appSettings.streamRelayEnabled)

                                                appSettingsManager.updateSettings(
                                                    appSettingsManager.activeSettings.value.copy(maBridgeEnabled = it)
                                                )
                                            }
                                        },
                                        icon = R.drawable.server,
                                    )
                                }

                            }
                        }

                    }
                }


            }
        }
    }
}
