package it.fast4x.riplay.ui.screens.settings

import it.fast4x.riplay.ui.components.atelier.AtelierType

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.R
import it.fast4x.riplay.cast.upnp.RelayLinkRow
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.extensions.qrcodeanalyzer.generateQrCode
import it.fast4x.riplay.server.RelayManager
import it.fast4x.riplay.session.SessionManager
import it.fast4x.riplay.session.SessionRules
import it.fast4x.riplay.session.SkipMode
import it.fast4x.riplay.server.isMusicAssistantBridgeSupported
import it.fast4x.riplay.ui.components.themed.HeaderWithIcon
import it.fast4x.riplay.ui.components.themed.Search
import it.fast4x.riplay.ui.components.themed.SecondaryTextButton
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.components.themed.settingsGroupCard
import it.fast4x.riplay.ui.components.themed.settingsGroupHeader
import it.fast4x.riplay.ui.components.themed.settingsHeaderItem
import it.fast4x.riplay.ui.components.themed.settingsSearchBarItem
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.utils.LazyListContainer
import it.fast4x.riplay.utils.colorPalette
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
/**
 * Permesso di runtime introdotto da Android 17 (API 37): senza
 * ACCESS_LOCAL_NETWORK il sistema blocca il traffico verso/da la LAN per
 * l'app (il loopback resta permesso: per questo il browser sul telefono
 * funziona comunque, ma altri dispositivi in Wi-Fi non raggiungono il relay).
 * Su versioni precedenti non serve nulla.
 */
private const val LOCAL_NETWORK_PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"

private fun hasLocalNetworkPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < 37 ||
        ContextCompat.checkSelfPermission(context, LOCAL_NETWORK_PERMISSION) == PackageManager.PERMISSION_GRANTED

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

    // Sessione di gruppo: stato reattivo del motore condiviso + regole scelte
    // dal pannello (in memoria: la sessione è effimera per definizione).
    val session by SessionManager.state.collectAsState()
    val relayActive by RelayManager.running.collectAsState()
    val relayBase by RelayManager.baseUrl.collectAsState()
    var ruleApproval by rememberSaveable { mutableStateOf(true) }
    var ruleVoting by rememberSaveable { mutableStateOf(true) }
    var ruleSkip by rememberSaveable { mutableStateOf(true) }

    // Android 17+: il server di streaming e la sessione di gruppo sono
    // raggiungibili dalla LAN solo con ACCESS_LOCAL_NETWORK concesso. Lo
    // chiediamo quando l'utente attiva una delle due funzioni (e mostriamo un
    // avviso cliccabile se il permesso manca mentre il relay e' gia' attivo).
    var permissionRevision by remember { mutableStateOf(0) }
    val localNetworkGranted = remember(permissionRevision) { hasLocalNetworkPermission(context) }
    var pendingLocalAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val localNetworkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRevision++
        val action = pendingLocalAction
        pendingLocalAction = null
        if (granted) {
            action?.invoke()
        } else {
            SmartMessage(
                context.resources.getString(R.string.local_network_permission_needed),
                PopupType.Warning,
                context = context
            )
        }
    }
    fun withLocalNetworkPermission(action: () -> Unit) {
        if (localNetworkGranted) {
            action()
        } else {
            pendingLocalAction = action
            localNetworkLauncher.launch(LOCAL_NETWORK_PERMISSION)
        }
    }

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
                            onCheckedChange = { checked ->
                                if (!checked) {
                                    coroutineScope.launch {
                                        // Senza server di streaming la sessione non e'
                                        // piu' raggiungibile: la chiudiamo insieme al relay.
                                        if (SessionManager.isActive) SessionManager.stop()
                                        RelayManager.stop()
                                        appSettingsManager.updateSettings(
                                            appSettingsManager.activeSettings.value.copy(
                                                streamRelayEnabled = false
                                            )
                                        )
                                    }
                                } else {
                                    // Android 17+: senza ACCESS_LOCAL_NETWORK il server
                                    // non sarebbe raggiungibile dalla LAN.
                                    withLocalNetworkPermission {
                                        coroutineScope.launch {
                                            RelayManager.startIfEnabled(true)
                                            appSettingsManager.updateSettings(
                                                appSettingsManager.activeSettings.value.copy(
                                                    streamRelayEnabled = true
                                                )
                                            )
                                        }
                                    }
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

                                if (!localNetworkGranted) {
                                    Text(
                                        text = stringResource(R.string.local_network_permission_needed),
                                        color = colorPalette().accent,
                                        style = AtelierType.cardTitle.copy(color = colorPalette().text),
                                        modifier = Modifier
                                            .padding(bottom = 8.dp)
                                            .clickable { localNetworkLauncher.launch(LOCAL_NETWORK_PERMISSION) }
                                    )
                                }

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

                                    // Indirizzi alternativi (multi-interfaccia: es. VPN/adapter
                                    // virtuali esclusi dal consigliato): link copiabili per la Wi-Fi.
                                    val otherAddresses = RelayManager.lanAddresses().filter { !it.recommended }
                                    if (otherAddresses.isNotEmpty()) {
                                        Text(
                                            text = stringResource(R.string.lan_other_addresses),
                                            color = colorPalette().textSecondary,
                                            style = AtelierType.cardTitle.copy(color = colorPalette().text),
                                            modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                                        )
                                        otherAddresses.forEach { alt ->
                                            val altBase = RelayManager.relayBaseUrlFor(alt.ip)
                                            if (altBase != null) {
                                                RelayLinkRow(
                                                    label = "${alt.displayName.ifBlank { alt.interfaceName }} · ${alt.ip}",
                                                    url = altBase,
                                                    onClick = { copyToClipboard(altBase) }
                                                )
                                            }
                                        }
                                    }
                                } else if (relayRunning) {
                                    // r2: server in ascolto ma senza IPv4 LAN utilizzabile (Wi-Fi spento,
                                    // rete senza DHCP o range non standard): il server FUNZIONA ma non
                                    // abbiamo un indirizzo da mostrare/copiare.
                                    Text(
                                        text = stringResource(R.string.upnp_relay_server_active),
                                        color = colorPalette().text,
                                        style = AtelierType.cardTitle.copy(color = colorPalette().text),
                                        modifier = Modifier.padding(bottom = 2.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.upnp_relay_server_no_ip),
                                        color = colorPalette().text,
                                        style = AtelierType.cardTitle.copy(color = colorPalette().text),
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                } else {
                                    Text(
                                        text = stringResource(R.string.upnp_relay_server_inactive),
                                        color = colorPalette().text,
                                        style = AtelierType.cardTitle.copy(color = colorPalette().text),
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

                // ── Sessione di gruppo (modulo riplay-session) ──────────────
                // Avvio/stop con codice effimero + regole. La sessione vive in
                // memoria nel processo: chiusa l'app, il link diventa 404.
                if (search.matchesAny(
                        R.string.group_session_title,
                        R.string.group_session_info,
                        R.string.group_session_code,
                        R.string.group_session_link
                    )
                ) {
                    settingsGroupHeader(title = context.resources.getString(R.string.group_session_title))

                    settingsGroupCard {
                        SwitchSettingEntry(
                            title = stringResource(R.string.group_session_title),
                            text = if (session != null || relayActive) {
                                stringResource(R.string.group_session_info)
                            } else {
                                stringResource(R.string.group_session_requires_server)
                            },
                            isChecked = session != null,
                            isEnabled = relayActive || session != null,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    // Android 17+: sessione raggiungibile dalla LAN
                                    // solo con ACCESS_LOCAL_NETWORK concesso.
                                    withLocalNetworkPermission {
                                        SessionManager.start(
                                            hostName = Build.MODEL,
                                            rules = SessionRules(
                                                requireApproval = ruleApproval,
                                                votingEnabled = ruleVoting,
                                                skipMode = if (ruleSkip) SkipMode.COLLABORATIVE else SkipMode.HOST_ONLY,
                                            ),
                                        )
                                    }
                                } else {
                                    SessionManager.stop()
                                }
                            },
                            icon = R.drawable.share_social,
                        )

                        AnimatedVisibility(visible = session != null) {
                            val current = session
                            if (current != null) {
                                val guestUrl = SessionManager.originFromRelayBaseUrl(relayBase)
                                    ?.let { origin -> current.code?.let { SessionManager.guestUrl(origin, it) } }
                                Column(modifier = Modifier.padding(start = 45.dp)) {
                                    Spacer(modifier = Modifier.height(14.dp))

                                    if (!localNetworkGranted) {
                                        Text(
                                            text = stringResource(R.string.local_network_permission_needed),
                                            color = colorPalette().accent,
                                            style = AtelierType.cardTitle.copy(color = colorPalette().text),
                                            modifier = Modifier
                                                .padding(bottom = 8.dp)
                                                .clickable { localNetworkLauncher.launch(LOCAL_NETWORK_PERMISSION) }
                                        )
                                    }

                                    Text(
                                        text = stringResource(R.string.group_session_code),
                                        color = colorPalette().textSecondary,
                                        style = AtelierType.cardTitle.copy(color = colorPalette().text),
                                    )
                                    Text(
                                        text = current.code ?: "",
                                        color = colorPalette().text,
                                        style = AtelierType.hero.copy(color = colorPalette().text),
                                        modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                                    )

                                    val qr = remember(guestUrl) { guestUrl?.let { generateQrCode(it, 512) } }
                                    if (qr != null) {
                                        Image(
                                            bitmap = qr.asImageBitmap(),
                                            contentDescription = stringResource(R.string.group_session_qr),
                                            modifier = Modifier.size(170.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.group_session_qr),
                                            color = colorPalette().textSecondary,
                                            style = AtelierType.cardTitle.copy(color = colorPalette().text),
                                            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                                        )
                                    }
                                    if (guestUrl != null) {
                                        val clipboard = LocalClipboardManager.current
                                        RelayLinkRow(
                                            label = stringResource(R.string.group_session_link),
                                            url = guestUrl,
                                            onClick = {
                                                clipboard.setText(AnnotatedString(guestUrl))
                                                SmartMessage(
                                                    context.resources.getString(R.string.group_session_copied),
                                                    PopupType.Info,
                                                    context = context
                                                )
                                            }
                                        )
                                    }

                                    // Link ospite alternativi per le altre interfacce LAN
                                    // (stessa sessione, IP diverso: es. PC con VPN/adapter virtuali).
                                    val sessionCode = current.code
                                    if (sessionCode != null) {
                                        val otherAddresses = RelayManager.lanAddresses().filter { !it.recommended }
                                        if (otherAddresses.isNotEmpty()) {
                                            val clipboard = LocalClipboardManager.current
                                            Text(
                                                text = stringResource(R.string.lan_other_addresses),
                                                color = colorPalette().textSecondary,
                                                style = AtelierType.cardTitle.copy(color = colorPalette().text),
                                                modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                                            )
                                            otherAddresses.forEach { alt ->
                                                RelayManager.originUrlFor(alt.ip)?.let { origin ->
                                                    val altUrl = SessionManager.guestUrl(origin, sessionCode)
                                                    RelayLinkRow(
                                                        label = "${alt.displayName.ifBlank { alt.interfaceName }} · ${alt.ip}",
                                                        url = altUrl,
                                                        onClick = {
                                                            clipboard.setText(AnnotatedString(altUrl))
                                                            SmartMessage(
                                                                context.resources.getString(R.string.group_session_copied),
                                                                PopupType.Info,
                                                                context = context
                                                            )
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Text(
                                        text = stringResource(R.string.group_session_guests, current.guestCount),
                                        color = colorPalette().textSecondary,
                                        style = AtelierType.cardTitle.copy(color = colorPalette().text),
                                        modifier = Modifier.padding(top = 6.dp)
                                    )

                                    // Richieste in attesa: card dedicata in evidenza
                                    // (tinta accento + bordo) per distinguerla dalle
                                    // normali impostazioni. L'host approva (entra in coda
                                    // tramite AndroidSessionHost) o rifiuta.
                                    if (current.pending.isNotEmpty()) {
                                        val requestShape = RoundedCornerShape(12.dp)
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(requestShape)
                                                .background(colorPalette().accent.copy(alpha = 0.14f))
                                                .border(1.dp, colorPalette().accent.copy(alpha = 0.6f), requestShape)
                                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = stringResource(R.string.group_session_pending_title),
                                                    color = colorPalette().accent,
                                                    style = AtelierType.section.copy(color = colorPalette().text),
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(50))
                                                        .background(colorPalette().accent)
                                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = current.pending.size.toString(),
                                                        color = colorPalette().onAccent,
                                                        style = AtelierType.cardTitle.copy(color = colorPalette().text)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = stringResource(R.string.group_session_pending_hint),
                                                color = colorPalette().textSecondary,
                                                style = AtelierType.body.copy(color = colorPalette().text),
                                                modifier = Modifier.padding(top = 2.dp)
                                            )
                                            current.pending.forEachIndexed { index, item ->
                                                if (index > 0) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(top = 10.dp)
                                                            .height(1.dp)
                                                            .background(colorPalette().accent.copy(alpha = 0.25f))
                                                    )
                                                }
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 10.dp)
                                                ) {
                                                Text(
                                                    text = item.track.title,
                                                    color = colorPalette().text,
                                                    style = AtelierType.section.copy(color = colorPalette().text),
                                                )
                                                Text(
                                                    text = listOfNotNull(
                                                        item.track.artist,
                                                        item.proposedBy?.let {
                                                            context.resources.getString(
                                                                R.string.group_session_proposed_by,
                                                                it
                                                            )
                                                        }
                                                    ).joinToString(" · "),
                                                    color = colorPalette().textSecondary,
                                                    style = AtelierType.cardTitle.copy(color = colorPalette().text),
                                                )
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        modifier = Modifier.padding(top = 6.dp)
                                                    ) {
                                                        SecondaryTextButton(
                                                            text = stringResource(R.string.group_session_approve),
                                                            onClick = {
                                                                if (SessionManager.approve(item.id)) {
                                                                    SmartMessage(
                                                                        context.resources.getString(
                                                                            R.string.group_session_approved
                                                                        ),
                                                                        PopupType.Info,
                                                                        context = context
                                                                    )
                                                                } else {
                                                                    SmartMessage(
                                                                        context.resources.getString(
                                                                            R.string.group_session_approve_failed
                                                                        ),
                                                                        PopupType.Warning,
                                                                        context = context
                                                                    )
                                                                }
                                                            }
                                                        )
                                                        SecondaryTextButton(
                                                            text = stringResource(R.string.group_session_reject),
                                                            onClick = { SessionManager.reject(item.id) },
                                                            alternative = true
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    SwitchSettingEntry(
                                        title = stringResource(R.string.group_session_rule_approval),
                                        text = stringResource(R.string.group_session_rule_approval_info),
                                        isChecked = current.rules.requireApproval,
                                        onCheckedChange = { value ->
                                            ruleApproval = value
                                            SessionManager.updateRules { it.copy(requireApproval = value) }
                                        },
                                        icon = R.drawable.server,
                                    )
                                    SwitchSettingEntry(
                                        title = stringResource(R.string.group_session_rule_voting),
                                        text = stringResource(R.string.group_session_rule_voting_info),
                                        isChecked = current.rules.votingEnabled,
                                        onCheckedChange = { value ->
                                            ruleVoting = value
                                            SessionManager.updateRules { it.copy(votingEnabled = value) }
                                        },
                                        icon = R.drawable.server,
                                    )
                                    SwitchSettingEntry(
                                        title = stringResource(R.string.group_session_rule_skip),
                                        text = stringResource(R.string.group_session_rule_skip_info),
                                        isChecked = current.rules.skipMode == SkipMode.COLLABORATIVE,
                                        onCheckedChange = { value ->
                                            ruleSkip = value
                                            val mode = if (value) SkipMode.COLLABORATIVE else SkipMode.HOST_ONLY
                                            SessionManager.updateRules { it.copy(skipMode = mode) }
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
