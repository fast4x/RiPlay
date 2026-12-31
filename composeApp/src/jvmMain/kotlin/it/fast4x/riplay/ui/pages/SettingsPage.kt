package it.fast4x.riplay.ui.pages
import it.fast4x.riplay.ui.theme.RiPlayText

import it.fast4x.riplay.i18n.ds

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import org.cef.CefClient
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import it.fast4x.environment.models.responses.CachedAccountProfile
import it.fast4x.riplay.player.kcef.KcefEngine
import it.fast4x.riplay.player.kcef.KcefState
import it.fast4x.riplay.ui.components.RiPlayAccent
import it.fast4x.riplay.ui.components.desktopListItemHover
import it.fast4x.zoundhub.ZoundHubCatalogState
import it.fast4x.riplay.items.formatZoundHubDateDesktop
import it.fast4x.riplay.extensions.zoundhub.DesktopZoundHub
import it.fast4x.riplay.utils.DesktopCloseToTray
import it.fast4x.riplay.server.DesktopMusicAssistantBridge
import it.fast4x.riplay.server.DesktopRelaySettings
import it.fast4x.riplay.server.RelayManager
import it.fast4x.riplay.session.SessionManager
import it.fast4x.riplay.session.SessionRules
import it.fast4x.riplay.session.SkipMode
import it.fast4x.riplay.utils.DesktopKaraokeOverlay
import it.fast4x.riplay.utils.DesktopMiniPlayer
import it.fast4x.riplay.utils.DesktopOnboarding
// STEP 5d: check AGGIORNAMENTI desktop (stesso file .ver di Android)
import it.fast4x.riplay.utils.DesktopUpdateChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.cef.browser.CefBrowser

/**
 * PRIMO LIVELLO di IMPOSTAZIONI del desktop, con le tab
 * organizzate come la parte Android (ui/screens/settings/SettingsScreen.kt):
 *
 *  - tab DATI (come DataSettings Android): esporta/importa un BACKUP del
 *    database della libreria (zip del db Room, struttura identica tra
 *    desktop e Android: stessi modelli e migrazioni). Vedi DesktopBackup.
 *  - tab ACCOUNT (come AccountsSettings Android): login YouTube Music con
 *    il browser integrato KCEF, replica di AccountLogin Android
 *    (WebView -> cookie -> Environment.cookie + accountInfo). Vedi
 *    DesktopAccountManager.
 *
 * La struttura e' pensata per ACCOGLIERE NUOVE TAB in futuro (aspetto,
 * player, ecc.) seguendo l'evoluzione delle impostazioni Android.
 */
@Composable
fun SettingsPage(initialTab: SettingsTab = SettingsTab.GENERAL) {
    val coroutineScope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf(initialTab) }
    // Tab richiesta dall'esterno (es. onboarding -> Account o Aspetto)
    LaunchedEffect(initialTab) { activeTab = initialTab }
    // Ricerca in-page delle impostazioni: filtra l'indice e apre la tab della voce scelta
    var searchQuery by remember { mutableStateOf("") }

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Top,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {

        // ── Titolo pagina ───────────────────────────────────────────────
        Text(
            text = ds("nav.settings"),
            style = typography.titleLarge,
            color = RiPlayText,
            modifier = Modifier.padding(bottom = 4.dp)
        )

        // Campo di ricerca delle impostazioni (sotto il titolo): quando c'e'
        // una query si mostrano i risultati indicizzati al posto delle tab.
        SettingsSearchField(
            query = searchQuery,
            onQueryChange = { searchQuery = it }
        )

        if (searchQuery.isNotBlank()) {
            SettingsSearchResults(
                query = searchQuery,
                onOpenTab = { tab ->
                    activeTab = tab
                    searchQuery = ""
                }
            )
            return@Column
        }

        // ── Barra delle tab: SEGMENTED CONTROL a larghezza piena ────────
        // I chip staccati sembravano pulsanti
        // inseriti indipendentemente. Ora e' UNA barra unica: contenitore
        // arrotondato con bordo sottile, segmenti EQUI-estesi (weight 1f),
        // icona + etichetta, segmento attivo evidenziato dall'accent dentro
        // la barra. Occhio subito al gruppo: "sono una toolbar di tab".
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 14.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(RiPlayText.copy(alpha = 0.06f))
                .border(1.dp, RiPlayText.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                .padding(4.dp)
        ) {
            SettingsTab.values().forEach { tab ->
                val active = tab == activeTab
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) RiPlayAccent else Color.Transparent)
                        .desktopListItemHover(
                            shape = RoundedCornerShape(12.dp),
                            hoverColor = if (active) Color.White.copy(alpha = 0.16f)
                            else RiPlayText.copy(alpha = 0.07f),
                            hoverScale = 1.02f
                        )
                        .clickable { activeTab = tab }
                        .padding(vertical = 9.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = if (active) Color.Black else RiPlayText.copy(alpha = 0.65f),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = ds(tab.labelKey),
                        color = if (active) Color.Black else RiPlayText.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        when (activeTab) {
            SettingsTab.GENERAL -> GeneralTab()
            SettingsTab.PLAYER -> PlayerTab()
            SettingsTab.ASPETTO -> AppearanceTab()
            SettingsTab.DATA -> DataTab(coroutineScope)
            SettingsTab.NETWORK -> NetworkTab()
            SettingsTab.ACCOUNTS -> AccountsTab()
            SettingsTab.PLUGINS -> PluginsTab()
            SettingsTab.ABOUT -> AboutTab()
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────────
// TAB GENERALE
// ─────────────────────────────────────────────────────────────────────────────────

@Composable
private fun GeneralTab() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

        // Il toggle legge/scrive DesktopMiniPlayer.enabled (stato
        // Compose + persistenza immediata su disco): main.kt reagisce
        // all'istante (se la principale e' minimizzata, la mini appare/scompare).
        GeneralSwitchCard(
            title = ds("settings.miniplayer.title"),
            description = ds("settings.miniplayer.desc"),
            checked = DesktopMiniPlayer.enabled,
            onChecked = { DesktopMiniPlayer.setEnabledMiniPlayer(it) }
        )

        // La X nasconde l'app nel tray
        // (musica prosegue, doppio click sull'icona per riaprirla, "Esci da
        // RiPlay" nel menu del tray esce davvero); OFF (default) -> la X
        // esce dall'app. main.kt legge DesktopCloseToTray.enabled alla
        // chiusura e decide.
        GeneralSwitchCard(
            title = ds("settings.closetotray.title"),
            description = ds("settings.closetotray.desc"),
            checked = DesktopCloseToTray.enabled,
            onChecked = { DesktopCloseToTray.setEnabledCloseToTray(it) }
        )

        // Overlay karaoke. ON -> una piccola
        // finestra sempre in primo piano mostra la riga di testo corrente
        // (+ la successiva) sincronizzata con la riproduzione, trascinabile
        // e con posizione ricordata (logica in DesktopKaraokeOverlay);
        // richiede testi sincronizzati, altrimenti mostra titolo e artista.
        GeneralSwitchCard(
            title = ds("settings.karaoke.title"),
            description = ds("settings.karaoke.desc"),
            checked = DesktopKaraokeOverlay.enabled,
            onChecked = { DesktopKaraokeOverlay.setEnabledKaraokeOverlay(it) }
        )

        // STEP 4a: limite della cache del browser integrato (kcef-cache).
        // La pulizia parte all'avvio successivo SOLO se la cache supera la
        // soglia scelta: cancella le cartelle rigenerabili (cache HTTP/JS/GPU,
        // Service Worker), NON tocca cookie e login; il bundle CEF (kcef/)
        // resta intatto (nessuna re-estrazione, nessun re-download).
        CacheLimitCard()

        // Il server di streaming locale (Relay) e il Music Assistant bridge
        // sono stati spostati nella tab "Rete locale" (NetworkTab), insieme alla
        // futura Sessione di gruppo: qui in Generale resta solo il resto.
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// TAB RETE LOCALE: server di streaming + (futura) sessione di gruppo
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Tutto ciò che RiPlay espone sulla rete Wi-Fi locale. Oggi contiene la card
 * del server di streaming (Relay, modulo condiviso relayserver) con lo stesso
 * setting dell'app Android ("RiPlay streaming server" nella tab "Rete locale"):
 * serve agli altri dispositivi della LAN la playlist M3U della coda corrente e
 * i brani locali, con token d'accesso e supporto seek (Range HTTP), piu' il
 * Music Assistant bridge (stessa porta/stesso token).
 *
 * Spostata dalla tab Generale senza cambi di comportamento (stessi setting e
 * stessa persistenza). Qui verra' aggiunto il pannello della Sessione di
 * gruppo: la tab e' il punto unico di configurazione della parte LAN.
 */
@Composable
private fun NetworkTab() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Server di streaming locale (Relay) + Music Assistant bridge
        RelayServerCard()
        // Sessione di gruppo: codice effimero, link ospite, regole
        SessionCard()
    }
}

/**
 * Card standard della tab Generale: titolo + descrizione a
 * sinistra, interruttore a destra. Il titolo e' colorato con l'accento
 * quando l'opzione e' attiva. Il cambio e' IMMEDIATO (clic su tutta la
 * card o direttamente sull'interruttore, nessun "salva").
 */
@Composable
private fun GeneralSwitchCard(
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

/** Preset del limite cache (MB -> etichetta); "Mai" e' gestita a parte (0). */
private val CacheLimitOptions = listOf(
    500 to "500 MB",
    1024 to "1 GB",
    2048 to "2 GB",
    4096 to "4 GB"
)

/**
 * STEP 4a: card della tab Generale per il LIMITE della cache del browser
 * integrato (kcef-cache). Stile della GeneralSwitchCard ma con SELEZIONE a
 * chip (come la barra delle tab): 500 MB / 1 GB (predefinito) / 2 GB /
 * 4 GB / Mai. Il click persiste SUBITO il valore (kcef.properties via
 * KcefEngine.setCacheLimitMb); la pulizia si applica al PROSSIMO avvio
 * (mentre CEF gira i file della cache sono lockati, non si puo' pulire ora).
 * La riga "in uso" e' un'istantanea all'apertura della pagina (read-only).
 */
@Composable
private fun CacheLimitCard() {
    val usedMb = remember { KcefEngine.cacheDirSizeBytes() / (1024 * 1024) }
    var limitMb by remember { mutableStateOf(KcefEngine.cacheLimitMb) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(RiPlayText.copy(alpha = 0.06f))
            .border(1.dp, RiPlayText.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = ds("settings.cefcache.title"),
            color = if (limitMb > 0) RiPlayAccent else RiPlayText,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = ds("settings.cefcache.desc"),
            color = RiPlayText.copy(alpha = 0.55f),
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = ds("settings.cefcache.now", "size" to "$usedMb MB"),
            color = RiPlayText.copy(alpha = 0.45f),
            fontSize = 11.sp
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CacheLimitOptions.forEach { (mb, label) ->
                val active = limitMb == mb
                Text(
                    text = label,
                    color = if (active) Color.Black else RiPlayText.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) RiPlayAccent else RiPlayText.copy(alpha = 0.08f))
                        .desktopListItemHover(
                            shape = RoundedCornerShape(12.dp),
                            hoverColor = if (active) Color.White.copy(alpha = 0.16f)
                            else RiPlayText.copy(alpha = 0.12f),
                            hoverScale = 1.04f
                        )
                        .clickable {
                            if (limitMb != mb) {
                                limitMb = mb
                                KcefEngine.setCacheLimitMb(mb)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
            // "Mai": pulizia disattivata (limite = 0)
            val offActive = limitMb == 0
            Text(
                text = ds("settings.cefcache.off"),
                color = if (offActive) Color.Black else RiPlayText.copy(alpha = 0.85f),
                fontSize = 12.sp,
                fontWeight = if (offActive) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (offActive) RiPlayAccent else RiPlayText.copy(alpha = 0.08f))
                    .desktopListItemHover(
                        shape = RoundedCornerShape(12.dp),
                        hoverColor = if (offActive) Color.White.copy(alpha = 0.16f)
                        else RiPlayText.copy(alpha = 0.12f),
                        hoverScale = 1.04f
                    )
                    .clickable {
                        if (limitMb != 0) {
                            limitMb = 0
                            KcefEngine.setCacheLimitMb(0)
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = ds("settings.cefcache.applied_next_start"),
            color = RiPlayText.copy(alpha = 0.35f),
            fontSize = 11.sp
        )
    }
}

/**
 * Card del server di streaming locale (Relay) nella tab Rete locale.
 * Struttura: GeneralSwitchCard (interruttore con persistenza immediata via
 * DesktopRelaySettings, che avvia/ferma il server all'istante) +, quando
 * attivo, lo stato reale del server con gli indirizzi copiabili (URL base e
 * playlist M3U della coda corrente), replica Android della sezione
 * "RiPlay streaming server" di GeneralSettings.
 *
 * Il ricalcolo dell'indirizzo parte a ogni apertura della pagina: l'IP LAN
 * puo' cambiare (nuova rete, riconnessione Wi-Fi), stesso comportamento di
 * RelayManager.refreshUrl su Android.
 */
@Composable
private fun RelayServerCard() {
    val clipboard = LocalClipboardManager.current
    val relayRunning by RelayManager.running.collectAsState()
    val relayUrl by RelayManager.baseUrl.collectAsState()
    val enabled = DesktopRelaySettings.enabled

    // Conferma di copia inline (es. SmartMessage Android): sparisce da sola
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            kotlinx.coroutines.delay(2_000)
            copied = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(RiPlayText.copy(alpha = 0.06f))
            .border(1.dp, RiPlayText.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ds("settings.relay.title"),
                    color = if (enabled) RiPlayAccent else RiPlayText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = ds("settings.relay.desc"),
                    color = RiPlayText.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = enabled,
                onCheckedChange = { DesktopRelaySettings.setDesktopRelayEnabled(it) },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = RiPlayAccent,
                    checkedThumbColor = Color(0xFF0B0B10),
                    uncheckedTrackColor = RiPlayText.copy(alpha = 0.12f),
                    uncheckedThumbColor = RiPlayText.copy(alpha = 0.75f),
                    uncheckedBorderColor = RiPlayText.copy(alpha = 0.18f)
                )
            )
        }

        AnimatedVisibility(visible = enabled) {
            Column {
                Spacer(Modifier.height(8.dp))
                LaunchedEffect(Unit) { RelayManager.refreshUrl() }

                if (relayRunning && relayUrl != null) {
                    RelayAddressRow(
                        label = ds("settings.relay.url"),
                        url = relayUrl.orEmpty(),
                        onCopy = {
                            clipboard.setText(AnnotatedString(relayUrl.orEmpty()))
                            copied = true
                        }
                    )
                    RelayAddressRow(
                        label = ds("settings.relay.playlist"),
                        url = "${relayUrl.orEmpty()}/playlist.m3u",
                        onCopy = {
                            clipboard.setText(AnnotatedString("${relayUrl.orEmpty()}/playlist.m3u"))
                            copied = true
                        }
                    )
                    // Indirizzi alternativi (multi-interfaccia: es. PC con VirtualBox/VPN,
                    // esclusi dal consigliato che sceglie la scheda della rotta di default).
                    val otherAddresses = RelayManager.lanAddresses().filter { !it.recommended }
                    if (otherAddresses.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = ds("settings.network.other_addresses"),
                            color = RiPlayText.copy(alpha = 0.55f),
                            fontSize = 11.sp
                        )
                        otherAddresses.forEach { alt ->
                            val base = RelayManager.relayBaseUrlFor(alt.ip)
                            if (base != null) {
                                RelayAddressRow(
                                    label = "${alt.displayName.ifBlank { alt.interfaceName }} · ${alt.ip}",
                                    url = base,
                                    onCopy = {
                                        clipboard.setText(AnnotatedString(base))
                                        copied = true
                                    }
                                )
                            }
                        }
                    }
                    if (copied) {
                        Text(
                            text = ds("settings.relay.copied"),
                            color = RiPlayAccent,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                } else if (relayRunning) {
                    // Server in ascolto ma senza IPv4 LAN utilizzabile: il server
                    // FUNZIONA ma non abbiamo un indirizzo da mostrare/copiare.
                    Text(
                        text = ds("settings.relay.active"),
                        color = RiPlayText.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = ds("settings.relay.no_ip"),
                        color = RiPlayText.copy(alpha = 0.5f),
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                } else {
                    Text(
                        text = ds("settings.relay.inactive"),
                        color = RiPlayText.copy(alpha = 0.5f),
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }

                // Music Assistant (riplay-bridge): espone la libreria via API /api/v1
                // NELLO STESSO server di streaming (stessa porta e stesso token, nessuna
                // porta in piu'). Richiede il server attivo: per questo l'interruttore
                // vive DENTRO la card del relay. Il riavvio per montare/smontare il
                // modulo e' gestito da DesktopMusicAssistantBridge.setMaBridgeEnabled.
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ds("settings.ma.title"),
                            color = if (DesktopMusicAssistantBridge.enabled) RiPlayAccent else RiPlayText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = ds("settings.ma.desc"),
                            color = RiPlayText.copy(alpha = 0.55f),
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = DesktopMusicAssistantBridge.enabled,
                        onCheckedChange = { DesktopMusicAssistantBridge.setMaBridgeEnabled(it) },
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
        }
    }
}

/**
 * Riga indirizzo del relay (desktop): etichetta + URL colorato con l'accento,
 * click su tutta la riga = copia negli appunti (stesso comportamento della
 * RelayLinkRow di UpnpCastSelector su Android).
 */
@Composable
private fun RelayAddressRow(
    label: String,
    url: String,
    onCopy: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .desktopListItemHover(
                shape = RoundedCornerShape(8.dp),
                hoverScale = 1.01f
            )
            .clickable { onCopy() }
            .padding(horizontal = 4.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = RiPlayText.copy(alpha = 0.55f),
            fontSize = 11.sp
        )
        Text(
            text = url,
            color = RiPlayAccent,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * Card della Sessione di gruppo (modulo riplay-session) nella tab Rete locale.
 * Avvio/stop con codice effimero; quando attiva mostra codice, link ospite
 * copiabile, ospiti collegati e regole modificabili in corsa. La sessione
 * vive in memoria nel processo: chiusa l'app, il link diventa 404.
 */
@Composable
private fun SessionCard() {
    val clipboard = LocalClipboardManager.current
    val session by SessionManager.state.collectAsState()
    val relayRunning by RelayManager.running.collectAsState()
    val relayUrl by RelayManager.baseUrl.collectAsState()

    var ruleApproval by remember { mutableStateOf(true) }
    var ruleVoting by remember { mutableStateOf(true) }
    var ruleSkip by remember { mutableStateOf(true) }
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            kotlinx.coroutines.delay(2_000)
            copied = false
        }
    }

    val active = session != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(RiPlayText.copy(alpha = 0.06f))
            .border(1.dp, RiPlayText.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ds("settings.session.title"),
                    color = if (active) RiPlayAccent else RiPlayText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (active || relayRunning) ds("settings.session.desc")
                    else ds("settings.session.needs_server"),
                    color = RiPlayText.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = active,
                enabled = relayRunning || active,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        SessionManager.start(
                            hostName = System.getProperty("user.name")?.let { "RiPlay di $it" } ?: "RiPlay",
                            rules = SessionRules(
                                requireApproval = ruleApproval,
                                votingEnabled = ruleVoting,
                                skipMode = if (ruleSkip) SkipMode.COLLABORATIVE else SkipMode.HOST_ONLY,
                            ),
                        )
                    } else {
                        SessionManager.stop()
                    }
                },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = RiPlayAccent,
                    checkedThumbColor = Color(0xFF0B0B10),
                    uncheckedTrackColor = RiPlayText.copy(alpha = 0.12f),
                    uncheckedThumbColor = RiPlayText.copy(alpha = 0.75f),
                    uncheckedBorderColor = RiPlayText.copy(alpha = 0.18f)
                )
            )
        }

        AnimatedVisibility(visible = active) {
            val current = session
            if (current != null) {
                Column {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = ds("settings.session.code_label"),
                        color = RiPlayText.copy(alpha = 0.55f),
                        fontSize = 11.sp
                    )
                    Text(
                        text = current.code.orEmpty(),
                        color = RiPlayText,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val guestUrl = SessionManager.originFromRelayBaseUrl(relayUrl)
                        ?.let { origin -> current.code?.let { SessionManager.guestUrl(origin, it) } }
                    if (guestUrl != null) {
                        Spacer(Modifier.height(6.dp))
                        RelayAddressRow(
                            label = ds("settings.session.link_label"),
                            url = guestUrl,
                            onCopy = {
                                clipboard.setText(AnnotatedString(guestUrl))
                                copied = true
                            }
                        )
                        if (copied) {
                            Text(
                                text = ds("settings.session.copied"),
                                color = RiPlayAccent,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                    // Link ospite alternativi per le altre interfacce LAN
                    val sessionCode = current.code
                    if (sessionCode != null) {
                        val otherAddresses = RelayManager.lanAddresses().filter { !it.recommended }
                        if (otherAddresses.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = ds("settings.network.other_addresses"),
                                color = RiPlayText.copy(alpha = 0.55f),
                                fontSize = 11.sp
                            )
                            otherAddresses.forEach { alt ->
                                RelayManager.originUrlFor(alt.ip)?.let { origin ->
                                    val altUrl = SessionManager.guestUrl(origin, sessionCode)
                                    RelayAddressRow(
                                        label = "${alt.displayName.ifBlank { alt.interfaceName }} · ${alt.ip}",
                                        url = altUrl,
                                        onCopy = {
                                            clipboard.setText(AnnotatedString(altUrl))
                                            copied = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = ds("settings.session.guests", "count" to current.guestCount),
                        color = RiPlayText.copy(alpha = 0.55f),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    // Richieste in attesa: card dedicata in evidenza (tinta accento +
                    // bordo) per distinguerla dalle normali impostazioni. L'host
                    // approva (entra in coda) o rifiuta.
                    if (current.pending.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(RiPlayAccent.copy(alpha = 0.14f))
                                .border(1.dp, RiPlayAccent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = ds("settings.session.pending_title"),
                                    color = RiPlayAccent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(RiPlayAccent)
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = current.pending.size.toString(),
                                        color = Color(0xFF0B0B10),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = ds("settings.session.pending_hint"),
                                color = RiPlayText.copy(alpha = 0.65f),
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                            current.pending.forEachIndexed { index, item ->
                                if (index > 0) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp)
                                            .height(1.dp)
                                            .background(RiPlayAccent.copy(alpha = 0.25f))
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                ) {
                                    Text(
                                        text = item.track.title,
                                        color = RiPlayText,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            item.track.artist,
                                            item.proposedBy?.let {
                                                ds("settings.session.proposed_by", "name" to it)
                                            }
                                        ).joinToString(" · "),
                                        color = RiPlayText.copy(alpha = 0.55f),
                                        fontSize = 11.sp
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(top = 6.dp)
                                    ) {
                                        Text(
                                            text = ds("settings.session.approve"),
                                            color = Color(0xFF0B0B10),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(RiPlayAccent)
                                                .clickable { SessionManager.approve(item.id) }
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = ds("settings.session.reject"),
                                            color = RiPlayText.copy(alpha = 0.75f),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { SessionManager.reject(item.id) }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SessionRuleRow(
                        title = ds("settings.session.rule_approval"),
                        description = ds("settings.session.rule_approval_desc"),
                        checked = current.rules.requireApproval
                    ) { value ->
                        ruleApproval = value
                        SessionManager.updateRules { it.copy(requireApproval = value) }
                    }
                    SessionRuleRow(
                        title = ds("settings.session.rule_voting"),
                        description = ds("settings.session.rule_voting_desc"),
                        checked = current.rules.votingEnabled
                    ) { value ->
                        ruleVoting = value
                        SessionManager.updateRules { it.copy(votingEnabled = value) }
                    }
                    SessionRuleRow(
                        title = ds("settings.session.rule_skip"),
                        description = ds("settings.session.rule_skip_desc"),
                        checked = current.rules.skipMode == SkipMode.COLLABORATIVE
                    ) { value ->
                        ruleSkip = value
                        val mode = if (value) SkipMode.COLLABORATIVE else SkipMode.HOST_ONLY
                        SessionManager.updateRules { it.copy(skipMode = mode) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionRuleRow(
    title: String,
    description: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (checked) RiPlayAccent else RiPlayText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                color = RiPlayText.copy(alpha = 0.55f),
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
        Spacer(Modifier.width(10.dp))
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

// ─────────────────────────────────────────────────────────────────────────────
// TAB DATI: backup del database
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun DataTab(coroutineScope: kotlinx.coroutines.CoroutineScope) {
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var statusOk by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

        Text(
            text = ds("settings.data.info"),
            color = RiPlayText.copy(alpha = 0.6f),
            fontSize = 13.sp,
            lineHeight = 19.sp
        )

        Text(
            text = ds("settings.data.db_path", "path" to DesktopBackup.dbPathLabel()),
            color = RiPlayText.copy(alpha = 0.35f),
            fontSize = 11.sp
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {

            // ESPORTA
            Text(
                text = ds("settings.data.export_backup"),
                color = if (busy) RiPlayText.copy(alpha = 0.4f) else Color.Black,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (busy) RiPlayAccent.copy(alpha = 0.3f) else RiPlayAccent)
                    .clickable(enabled = !busy) {
                        coroutineScope.launch {
                            busy = true
                            status = null
                            try {
                                val path = DesktopBackup.exportBackup()
                                status = path?.let { ds("settings.data.export_done", "path" to it) }
                                statusOk = path != null
                            } catch (e: Exception) {
                                status = ds("settings.data.export_failed", "error" to (e.message ?: ""))
                                statusOk = false
                            }
                            busy = false
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )

            // IMPORTA
            Text(
                text = ds("settings.data.import_backup"),
                color = if (busy) RiPlayText.copy(alpha = 0.4f) else RiPlayText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (busy) RiPlayText.copy(alpha = 0.08f) else RiPlayText.copy(alpha = 0.16f))
                    .clickable(enabled = !busy) {
                        coroutineScope.launch {
                            busy = true
                            status = null
                            when (val result = DesktopBackup.importBackup()) {
                                is DesktopBackup.ImportResult.Scheduled -> {
                                    status = ds("settings.data.import_done")
                                    statusOk = true
                                }
                                is DesktopBackup.ImportResult.Invalid -> {
                                    status = result.reason
                                    statusOk = false
                                }
                                is DesktopBackup.ImportResult.Failed -> {
                                    status = ds("settings.data.import_failed", "error" to result.error)
                                    statusOk = false
                                }
                                DesktopBackup.ImportResult.Cancelled -> {}
                            }
                            busy = false
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }

        status?.let {
            Text(
                text = it,
                color = if (statusOk) RiPlayAccent else Color(0xFFFFC107),
                fontSize = 12.sp
            )
        }

        // ── ZoundHub: badge AI + catalogo locale ──
        ZoundHubCard(coroutineScope)
    }
}

/**
 * Card ZoundHub della tab Dati: toggle del badge AI, stato del catalogo
 * locale (ultimo aggiornamento + numero artisti AI) e refresh manuale.
 * Il catalogo NON viene mai scaricato in automatico (scelta di progetto).
 */
@Composable
private fun ZoundHubCard(coroutineScope: kotlinx.coroutines.CoroutineScope) {
    val store = DesktopZoundHub.store
    val state by store.state.collectAsState()
    var refreshing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageOk by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

        GeneralSwitchCard(
            title = ds("settings.zoundhub.title"),
            description = ds("settings.zoundhub.desc"),
            checked = DesktopZoundHub.enabled,
            onChecked = { DesktopZoundHub.setEnabledZoundHub(it) }
        )

        // Filtro "nascondi contenuti AI": rimuove dalle liste i contenuti di
        // artisti segnalati come AI (richiede il catalogo scaricato).
        GeneralSwitchCard(
            title = ds("settings.zoundhub.hide_ai"),
            description = ds("settings.zoundhub.hide_ai.desc"),
            checked = DesktopZoundHub.hidden,
            onChecked = { DesktopZoundHub.setHiddenZoundHub(it) }
        )

        Text(
            text = when {
                state.status == ZoundHubCatalogState.Status.Failed ->
                    ds("settings.zoundhub.failed", "error" to (state.error ?: ""))
                state.fetchedAt != null ->
                    ds(
                        "settings.zoundhub.status",
                        "date" to formatZoundHubDateDesktop(state.fetchedAt),
                        "count" to state.artistCount.toString()
                    )
                else ->
                    ds("settings.zoundhub.never")
            },
            color = if (state.status == ZoundHubCatalogState.Status.Failed) Color(0xFFFFC107)
                    else RiPlayText.copy(alpha = 0.55f),
            fontSize = 12.sp
        )

        Text(
            text = if (refreshing || state.status == ZoundHubCatalogState.Status.Loading)
                ds("settings.zoundhub.updating")
            else ds("settings.zoundhub.update_now"),
            color = if (refreshing || state.status == ZoundHubCatalogState.Status.Loading)
                RiPlayText.copy(alpha = 0.4f)
            else Color.Black,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (refreshing || state.status == ZoundHubCatalogState.Status.Loading)
                        RiPlayAccent.copy(alpha = 0.3f) else RiPlayAccent
                )
                .clickable(enabled = !refreshing) {
                    coroutineScope.launch {
                        refreshing = true
                        message = null
                        store.refresh().fold(
                            onSuccess = {
                                message = ds("settings.zoundhub.done")
                                messageOk = true
                            },
                            onFailure = {
                                message = ds("settings.zoundhub.failed", "error" to (it.message ?: ""))
                                messageOk = false
                            }
                        )
                        refreshing = false
                    }
                }
                .padding(horizontal = 14.dp, vertical = 8.dp)
        )

        message?.let {
            Text(
                text = it,
                color = if (messageOk) RiPlayAccent else Color(0xFFFFC107),
                fontSize = 12.sp
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// TAB ACCOUNT: Accounts con il browser integrato
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun AccountsTab() {
    val coroutineScope = rememberCoroutineScope()

    // account corrente (dalla persistenza ~/.riplay/account.properties)
    var account by remember {
        mutableStateOf<DesktopAccountManager.StoredAccount?>(DesktopAccountManager.load())
    }
    var verifying by remember { mutableStateOf(false) }
    var loginActive by remember { mutableStateOf(false) }
    var loginBrowser by remember { mutableStateOf<CefBrowser?>(null) }
    // Client KCEF DEDICATO al login (con cattura header Cookie).
    // Null finche' non e' pronto: l'area mostra il messaggio "in preparazione"
    // e POI crea il browser su questo client. Se la creazione fallisse, la
    // factory ricade sul client del motore (resta l'enumerazione nativa).
    var loginClientReady by remember { mutableStateOf<CefClient?>(null) }
    // Esito della verifica dell'account (null = nessun
    // messaggio, false = cookie raccolto ma verifica non riuscita)
    var loginStatus by remember { mutableStateOf<Boolean?>(null) }
    val kcefState by KcefEngine.state.collectAsState()

    // URL corrente del browser di login (loginUrl iniziale o
    // signinUrl del profilo scelto). key(loginUrl) ricrea il browser KCEF
    // quando cambia (stesso effetto del webView.loadUrl(signinUrl) Android,
    // usando SOLO le API gia' usate qui: createBrowser + closeBrowserCompat).
    var loginUrl by remember { mutableStateOf(DesktopAccountManager.loginUrl()) }
    // Cache profili per il selettore (come Android)
    var cachedAccounts by remember { mutableStateOf<List<CachedAccountProfile>>(emptyList()) }
    var showSelector by remember { mutableStateOf(false) }
    // true dopo la PRIMA scelta di profilo in questa sessione di login:
    // evita di riproporre il selettore a ogni raccolta cookie
    var switchedOnce by remember { mutableStateOf(false) }
    // Dopo lo switch aspetta che il cookie raccolto sia DIVERSO
    // dal precedente (la navigazione su signinUrl richiede qualche secondo;
    // il primo harvest puo' ancora vedere il vecchio profilo)
    var pendingSwitchWait by remember { mutableStateOf(false) }
    var lastHarvestedCookie by remember { mutableStateOf("") }

    // Diagnostica di polling VISIBILE in UI. Prima i log finivano
    // solo in console: un harvest che falliva in silenzio lasciava la tab su
    // "In attesa del completamento dell'accesso..." per sempre, senza alcun
    // indizio su cosa stesse succedendo.
    var pollCount by remember { mutableStateOf(0) }
    var pollDiag by remember { mutableStateOf<DesktopAccountManager.HarvestDiag?>(null) }
    // guardia anti-doppia-esecuzione: polling e bottone "Verifica adesso"
    // passano tutti da processHarvest, mai due volte in parallelo
    var processing by remember { mutableStateOf(false) }
    var switchWaitCycles by remember { mutableStateOf(0) }
    // ultimo cookie GIA' elaborato in questa sessione: con il selettore
    // profili aperto il polling non deve ri-verificare lo stesso cookie
    // ogni 2 s (churn di rete inutile: salva/verifica/lista profili)
    var lastProcessedCookie by remember { mutableStateOf<String?>(null) }

    // Elaborazione di UN ciclo raccolta+verifica, condivisa dal
    // polling (ogni 2 s) e dal bottone "Verifica adesso" (forzata). Prima
    // la logica viveva SOLO dentro LaunchedEffect: un'eccezione non catturata
    // uccideva la coroutine e la tab restava "In attesa..." senza feedback.
    // runCatching nel loop + try/finally qui = nessuna via d'uscita silenziosa.
    suspend fun processHarvest(force: Boolean) {
        if (processing) return
        processing = true
        try {
            val result = DesktopAccountManager.harvestWithDiag()
            pollCount++
            pollDiag = result.diag
            val cookie = result.cookie
            if (cookie == null) {
                println("[RiPlay-Account] ciclo polling: ${result.diag} (visitate ${result.visitedCookies}, youtube ${result.ytCookies})")
                return
            }
            // Dopo lo switch di profilo, ignora i cicli che vedono
            // ancora il VECCHIO cookie (la navigazione su signinUrl sta girando)
            // e accetta comunque dopo ~30 cicli (60 s) per non bloccare l'area
            if (pendingSwitchWait) {
                if (cookie == lastHarvestedCookie && switchWaitCycles < 30) {
                    switchWaitCycles++
                    return
                }
                pendingSwitchWait = false
                switchWaitCycles = 0
            }
            // Cookie gia' elaborato in questa sessione (es. selettore
            // profili aperto): nessuna ri-verifica finche' non arriva un NUOVO
            // cookie (o il bottone forza una ri-verifica)
            if (!force && cookie == lastProcessedCookie) return
            lastProcessedCookie = cookie
            lastHarvestedCookie = cookie
            println("[RiPlay-Account] cookie di login raccolto (${cookie.length} caratteri)")
            // SALVA SUBITO il cookie e imposta Environment PRIMA
            // della verifica, cosi' accountInfo e tutte le chiamate girano da
            // utente autenticato (stesso ordine di Android) e, anche se la
            // verifica fallisse, il cookie resta su disco e viene ripristinato
            // al prossimo avvio
            // Il profilo scelto in precedenza (pageId/authUser) viene
            // portato AVANTI (come Android: il nuovo login NON cancella
            // ytPageId/ytAuthUser finche' il selettore non sceglie un profilo)
            val prev = account
            val provisional = DesktopAccountManager.StoredAccount(
                cookie = cookie,
                pageId = prev?.pageId,
                authUser = prev?.authUser
            )
            DesktopAccountManager.save(provisional)
            DesktopAccountManager.applyToEnvironment(provisional)
            val visitor = DesktopAccountManager.fetchVisitorData()
            val info = DesktopAccountManager.fetchAccountInfo()
            // Profili dell'utente (getAccountsList, come Android) ->
            // in cache: alimenta il selettore in questa e nelle prossime sessioni
            val accounts = DesktopAccountManager.fetchAccountsList()
            if (!accounts.isNullOrEmpty())
                cachedAccounts = accounts
            val completeBase = provisional.copy(
                visitorData = visitor,
                name = info?.name ?: prev?.name,
                email = info?.email ?: prev?.email,
                channelHandle = info?.channelHandle ?: prev?.channelHandle,
                thumbnailUrl = info?.thumbnailUrl ?: prev?.thumbnailUrl,
                cachedAccounts = accounts ?: prev?.cachedAccounts
            )
            // Se il profilo non e' mai stato scelto (account singolo: il selettore
            // appare solo con piu' profili) auto-seleziona il profilo di
            // default ESATTAMENTE come fa Android (dove il selettore gira
            // sempre e ytPageId/ytAuthUser sono sempre impostati)
            val complete = DesktopAccountManager.withDefaultProfile(completeBase)
            DesktopAccountManager.save(complete)
            // Ri-applica ALL'Environment l'account COMPLETO
            // (pageId/authUser/visitorData inclusi: prima veniva applicato
            // solo il provisional col solo cookie) - e aggiorna lo stato
            // login osservabile per la home online.
            DesktopAccountManager.applyToEnvironment(complete)
            account = complete
            loginStatus = info?.name != null
            // Se ci sono piu' profili e non ne e' stato scelto
            // nessuno in questa sessione, resta aperto e mostra il selettore
            // (come CachedAccountsSelectorDialog Android); alla scelta il
            // browser naviga su signinUrl e il polling raccoglie il NUOVO
            // cookie del profilo scelto, poi l'area si chiude.
            if (!switchedOnce && cachedAccounts.size > 1) {
                showSelector = true
            } else {
                loginActive = false
            }
        } finally {
            processing = false
        }
    }

    // alla prima apertura della tab con un account salvato: verifica che il
    // cookie sia ancora valido (accountInfo, come fa Android all'avvio)
    LaunchedEffect(activeTabKey(account, loginActive)) {
        val stored = account ?: return@LaunchedEffect
        if (verifying || loginActive) return@LaunchedEffect
        verifying = true
        val info = DesktopAccountManager.fetchAccountInfo()
        if (info != null && info.name != null) {
            val refreshed = stored.copy(
                name = info.name ?: stored.name,
                email = info.email ?: stored.email,
                channelHandle = info.channelHandle ?: stored.channelHandle,
                thumbnailUrl = info.thumbnailUrl ?: stored.thumbnailUrl
            )
            account = refreshed
            DesktopAccountManager.save(refreshed)
            println("[RiPlay-Account] verifica OK: ${refreshed.name}")
        } else {
            println("[RiPlay-Account] verifica fallita: il cookie potrebbe essere scaduto")
            loginStatus = false
        }
        verifying = false
    }

    // POLLING di raccolta cookie durante il login (ogni 2 s), come la
    // WebViewClient Android che raccoglie i cookie all'arrivo su music.youtube.com
    LaunchedEffect(loginActive, kcefState) {
        if (!loginActive) return@LaunchedEffect
        println("[RiPlay-Account] attesa login nel browser integrato...")
        DesktopAccountManager.beginLoginCapture()
        if (loginClientReady == null && kcefState is KcefState.Ready) {
            loginClientReady = withContext(Dispatchers.IO) {
                DesktopAccountManager.provideLoginClient()
            }
        }
        while (isActive && loginActive) {
            delay(2000)
            runCatching { processHarvest(force = false) }
                .onFailure { println("[RiPlay-Account] ciclo polling errore: ${it.message}") }
        }
    }

    // Dismetti il browser quando l'area di login si chiude (login riuscito,
    // logout, cambio tab): il player KCEF resta intoccato (browser separato)
    if (loginActive) {
        DisposableEffect(Unit) {
            onDispose {
                loginBrowser?.let { b -> runCatching { b.closeBrowserCompat() } }
                loginBrowser = null
                DesktopAccountManager.endLoginCapture()
                println("[RiPlay-Account] browser login chiuso")
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

        Text(
            text = ds("settings.accounts.info"),
            color = RiPlayText.copy(alpha = 0.6f),
            fontSize = 13.sp,
            lineHeight = 19.sp
        )

        val logged = account != null
        Text(
            text = if (logged)
                ds("settings.accounts.logged_as", "name" to (account?.name ?: "Account online"))
            else
                ds("settings.accounts.not_logged"),
            color = if (logged) RiPlayAccent else RiPlayText.copy(alpha = 0.7f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )

        // CARD account (avatar + nome + email)
        if (logged) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(RiPlayText.copy(alpha = 0.06f))
                    .padding(12.dp)
            ) {
                account?.thumbnailUrl?.let { url ->
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(22.dp))
                    )
                }
                Column {
                    Text(
                        text = account?.name ?: "Account online",
                        color = RiPlayText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    account?.email?.takeIf { it.isNotBlank() }?.let {
                        Text(text = it, color = RiPlayText.copy(alpha = 0.5f), fontSize = 12.sp)
                    }
                    if (verifying)
                        Text(
                            text = ds("settings.accounts.verifying"),
                            color = RiPlayText.copy(alpha = 0.4f),
                            fontSize = 11.sp
                        )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {

            if (!logged && !loginActive) {
                // ACCEDI
                Text(
                    text = ds("settings.accounts.login"),
                    color = Color.Black,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(RiPlayAccent)
                        .clickable {
                            KcefEngine.start() // idempotente: il motore serve al browser di login
                            loginStatus = null
                            // STEP 3ai: azzera anche la diagnostica di polling
                            pollCount = 0
                            pollDiag = null
                            lastProcessedCookie = null
                            loginActive = true
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }

            if (logged) {
                // ESCI
                Text(
                    text = ds("settings.accounts.logout"),
                    color = RiPlayText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(RiPlayText.copy(alpha = 0.16f))
                        .clickable {
                            DesktopAccountManager.logout()
                            account = null
                            // Chiude anche selettore/browser/diagnostica
                            showSelector = false
                            loginActive = false
                            pollCount = 0
                            pollDiag = null
                            lastProcessedCookie = null
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        // Feedback VISIBILE quando il cookie e' stato raccolto
        // ma la verifica dell'account non e' riuscita
        if (loginStatus == false) {
            Text(
                text = ds("settings.accounts.verify_failed"),
                color = Color(0xFFFFC107),
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }

        // SCELTA DEL PROFILO (come CachedAccountsSelectorDialog
        // Android, resa come pannello inline della tab). Appare quando la
        // cache dei profili (getAccountsList) contiene piu' di un account/profilo.
        if (showSelector && cachedAccounts.isNotEmpty()) {
            Text(
                text = ds("settings.accounts.select_account"),
                color = RiPlayText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                cachedAccounts.forEach { profile ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(RiPlayText.copy(alpha = 0.08f))
                            .desktopListItemHover(
                                shape = RoundedCornerShape(12.dp),
                                hoverScale = 1.01f
                            )
                            .clickable {
                                showSelector = false
                                switchedOnce = true
                                coroutineScope.launch {
                                    DesktopAccountManager.selectProfile(profile, account)
                                    account = DesktopAccountManager.load()
                                    // naviga il browser integrato su signinUrl:
                                    // il vecchio browser viene smontato e ne nasce
                                    // uno nuovo sull'URL del profilo (key(loginUrl))
                                    loginBrowser?.let { b -> runCatching { b.closeBrowserCompat() } }
                                    loginBrowser = null
                                    loginUrl = DesktopAccountManager.switchUrl(profile)
                                        ?: DesktopAccountManager.loginUrl()
                                    // aspetta il NUOVO cookie del profilo (diverso
                                    // dall'attuale) prima di chiudere l'area
                                    lastHarvestedCookie = account?.cookie ?: ""
                                    pendingSwitchWait = true
                                    println("[RiPlay-Account] switch profilo: browser su $loginUrl")
                                }
                            }
                            .padding(10.dp)
                    ) {
                        profile.thumbnailUrl?.takeIf { it.isNotBlank() }?.let { url ->
                            AsyncImage(
                                model = url,
                                contentDescription = null,
                                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(18.dp))
                            )
                        }
                        Column {
                            Text(
                                text = profile.name ?: profile.channelHandle ?: "Account online",
                                color = RiPlayText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            profile.email?.takeIf { it.isNotBlank() }?.let {
                                Text(text = it, color = RiPlayText.copy(alpha = 0.5f), fontSize = 11.sp)
                            }
                        }
                        if (profile.isSelected == true ||
                            (profile.pageId != null && profile.pageId == account?.pageId)) {
                            Text(
                                text = "\u2713",
                                color = RiPlayAccent,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                // mantiene l'account corrente (profilo di default) e chiude
                Text(
                    text = ds("settings.accounts.keep_account"),
                    color = RiPlayText.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(RiPlayText.copy(alpha = 0.10f))
                        .clickable {
                            showSelector = false
                            loginActive = false
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        // ── AREA DI LOGIN (browser KCEF incorporato) ────────────────────
        if (loginActive && !showSelector) {
            Text(
                text = ds("settings.accounts.login_instructions"),
                color = RiPlayText.copy(alpha = 0.6f),
                fontSize = 12.sp,
                lineHeight = 17.sp
            )

            when (val s = kcefState) {
                is KcefState.Ready -> key(loginUrl) {
                    // Ll browser di login vive su un client KCEF
                    // DEDICATO (slot handler propri: la cattura header Cookie
                    // non tocca il client del player). Finche' non e' pronto
                    // si mostra "in preparazione"; se la creazione fallisse
                    // la factory ricade sul client del motore.
                    val dedicatedClient: CefClient? = loginClientReady
                    if (dedicatedClient == null) {
                        Text(
                            text = ds("settings.accounts.kcef_not_ready", "state" to ds("kcef.preparing_short")),
                            color = Color(0xFFFFC107),
                            fontSize = 12.sp
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(420.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black)
                        ) {
                            androidx.compose.ui.awt.SwingPanel(
                                factory = {
                                    var b = loginBrowser
                                    if (b == null) {
                                        val client: CefClient = dedicatedClient
                                            ?: KcefEngine.clientOrNull()
                                            ?: error("client CEF assente in stato Ready")
                                        // v46 (jcefmaven): createBrowser(url, osr=false, transparent=false)
                                        b = client.createBrowser(
                                            loginUrl,
                                            false,
                                            false
                                        )
                                        loginBrowser = b
                                        b.createImmediately() // la factory gira sull'EDT
                                        println("[RiPlay-Account] browser login aperto su $loginUrl (client dedicato)")
                                    }
                                    b.uiComponent
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                else -> Text(
                    text = ds("settings.accounts.kcef_not_ready", "state" to kcefStateLabel(s)),
                    color = Color(0xFFFFC107),
                    fontSize = 12.sp
                )
            }

            Text(
                text = ds("settings.accounts.waiting_login"),
                color = RiPlayText.copy(alpha = 0.45f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            // Diagnostica LIVE del polling.
            if (pollCount > 0) {
                val detail = when (pollDiag) {
                    DesktopAccountManager.HarvestDiag.NO_MANAGER -> ds("settings.accounts.poll_nomanager")
                    DesktopAccountManager.HarvestDiag.NO_COOKIES -> ds("settings.accounts.poll_none")
                    DesktopAccountManager.HarvestDiag.NO_YT_COOKIES -> ds("settings.accounts.poll_noyt")
                    DesktopAccountManager.HarvestDiag.NO_SAPISID -> ds("settings.accounts.poll_noauth")
                    DesktopAccountManager.HarvestDiag.VISIT_REFUSED -> ds("settings.accounts.poll_visitrefused")
                    DesktopAccountManager.HarvestDiag.OK -> ds("settings.accounts.poll_found")
                    null -> ""
                }
                Text(
                    text = ds("settings.accounts.poll_attempts", "n" to pollCount, "detail" to detail),
                    color = RiPlayText.copy(alpha = 0.45f),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Verifica manuale immediata (il polling ogni 2 s resta
            // attivo): forza un ciclo di raccolta+verifica e aggiorna anche la
            // diagnostica, utile se l'accesso nel browser e' gia' completato.
            Text(
                text = ds("settings.accounts.verify_now"),
                color = RiPlayText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(16.dp))
                    .background(RiPlayText.copy(alpha = 0.16f))
                    .clickable {
                        if (!processing) coroutineScope.launch { processHarvest(force = true) }
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }

        // ── STEP 3ao: SEZIONI ACCOUNT Android (AccountsSettings) ────────────
        // WebDAV (account cloud + backup/restore db), Last.fm (scrobble),
        // ListenBrainz (ascolti), Discord (rich presence). Stessa scheda
        // dell'Account YouTube Music, replicano AccountsSettings.kt Android.
        // Vedi SettingsPageAccounts.kt.
        WebDavAccountsSection()
        LastFmAccountsSection()
        ListenBrainzAccountsSection()
        DiscordAccountsSection()
    }
}

/** chiave per ri-verificare l'account salvato a ogni ingresso nella tab */
private fun activeTabKey(account: DesktopAccountManager.StoredAccount?, loginActive: Boolean): Any =
    "${account?.cookie?.length ?: 0}/$loginActive"

private fun kcefStateLabel(s: KcefState): String = when (s) {
    KcefState.NotStarted, KcefState.Locating -> ds("kcef.preparing")
    is KcefState.Downloading -> ds("kcef.downloading")
    KcefState.Extracting -> ds("kcef.extracting")
    KcefState.Installing -> ds("kcef.installing")
    KcefState.Initializing -> ds("kcef.starting")
    else -> ds("kcef.preparing_short")
}

/** tab delle Impostazioni: Generale, Aspetto, Dati, Account, Info */
enum class SettingsTab(val labelKey: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    GENERAL("settings.tab.general", Icons.Filled.Tune),
    PLAYER("settings.tab.player", Icons.Filled.PlayArrow),
    ASPETTO("settings.tab.appearance", Icons.Filled.Palette),
    DATA("settings.tab.data", Icons.Filled.Backup),
    NETWORK("settings.tab.network", Icons.Filled.Share),
    ACCOUNTS("settings.tab.accounts", Icons.Filled.AccountCircle),
    PLUGINS("settings.tab.plugins", Icons.Filled.Extension),
    ABOUT("settings.tab.about", Icons.Filled.Info)
}

// ─────────────────────────────────────────────────────────────────────────────
// TAB ABOUT
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun AboutTab() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

        // Riga di presentazione (Android: "RiPlay <versione> by fast4x")
        Text(
            text = ds("settings.about.tagline", "version" to DesktopUpdateChecker.localVersion),
            color = RiPlayText.copy(alpha = 0.85f),
            fontSize = 14.sp
        )

        // Riapre il wizard di benvenuto (onboarding del primo avvio)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(RiPlayText.copy(alpha = 0.06f))
                .desktopListItemHover(
                    shape = RoundedCornerShape(12.dp),
                    hoverColor = RiPlayText.copy(alpha = 0.09f),
                    hoverScale = 1.01f
                )
                .clickable { DesktopOnboarding.replay() }
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = ds("settings.about.replay_onboarding"),
                color = RiPlayText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        // Sezione AGGIORNAMENTI con controllo
        UpdatesSection()

        AboutSectionTitle(ds("settings.about.social"))
        AboutEntry(
            title = ds("settings.about.telegram"),
            subtitle = ds("settings.about.telegram_info"),
            url = "https://t.me/riplay_app"
        )
        AboutEntry(
            title = ds("settings.about.reddit"),
            subtitle = ds("settings.about.reddit_info"),
            url = "https://www.reddit.com/r/RiMusicApp/"
        )

        AboutSectionTitle(ds("settings.about.project"))
        AboutEntry(
            title = ds("settings.about.github"),
            subtitle = ds("settings.about.github_info"),
            url = "https://github.com/fast4x/RiPlay"
        )
        AboutEntry(
            title = ds("settings.about.releases"),
            subtitle = ds("settings.about.releases_info"),
            url = "https://github.com/fast4x/RiPlay/releases/latest"
        )

        AboutSectionTitle(ds("settings.about.troubleshooting"))
        AboutEntry(
            title = ds("settings.about.report_issue"),
            subtitle = ds("settings.about.github_redirect"),
            url = "https://github.com/fast4x/RiPlay/issues/new?assignees=&labels=bug&template=bug_report.yaml"
        )
        AboutEntry(
            title = ds("settings.about.request_feature"),
            subtitle = ds("settings.about.github_redirect"),
            url = "https://github.com/fast4x/RiPlay/issues/new?assignees=&labels=enhancement&template=feature_request.yaml"
        )
    }
}

/**
 * Aggiornamenti della tab About: controllo manuale con
 * feedback inline (stessa logica del check automatico all'avvio, che vive in
 * ThreeColumnsApp). Il risultato "nuova versione" apre la pagina releases.
 */
@Composable
private fun UpdatesSection() {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var result by remember { mutableStateOf<DesktopUpdateChecker.UpdateCheckResult?>(null) }

    Column {
        AboutSectionTitle(ds("settings.about.updates"))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(RiPlayText.copy(alpha = 0.06f))
                .clickable {
                    if (result is DesktopUpdateChecker.UpdateCheckResult.Checking) return@clickable
                    result = DesktopUpdateChecker.UpdateCheckResult.Checking
                    scope.launch {
                        result = DesktopUpdateChecker.check()
                    }
                }
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(ds("settings.about.check_updates"), color = RiPlayText, fontSize = 14.sp)
            Text(
                ds("settings.about.check_updates_info", "version" to DesktopUpdateChecker.localVersion),
                color = RiPlayText.copy(alpha = 0.55f),
                fontSize = 12.sp
            )
        }

        // esito del controllo (in attesa / aggiornata / nuova versione)
        when (val r = result) {
            is DesktopUpdateChecker.UpdateCheckResult.Checking -> Text(
                ds("settings.about.update_checking"),
                color = RiPlayText.copy(alpha = 0.55f),
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp)
            )
            is DesktopUpdateChecker.UpdateCheckResult.UpToDate -> Text(
                ds("settings.about.update_uptodate"),
                color = Color(0xFF63D66E),
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp)
            )
            is DesktopUpdateChecker.UpdateCheckResult.Available -> Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(RiPlayAccent.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    ds("settings.about.update_available", "version" to r.versionName),
                    color = RiPlayAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(8.dp))
                // Download DIRETTO dell'installer se disponibile
                Text(
                    ds("settings.about.update_download"),
                    color = RiPlayAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { DesktopUpdateChecker.openInstallerDownload(r.versionName) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    ds("settings.about.update_open_releases"),
                    color = RiPlayText.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { DesktopUpdateChecker.openReleasesPage() }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            is DesktopUpdateChecker.UpdateCheckResult.Failed, null -> if (result != null) Text(
                ds("settings.about.update_failed"),
                color = RiPlayText.copy(alpha = 0.45f),
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp)
            )
        }
    }
}

@Composable
private fun AboutSectionTitle(text: String) {
    Text(
        text = text,
        color = RiPlayAccent,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 6.dp)
    )
}

/** voce cliccabile della tab About (equivalente desktop di SettingsEntry Android) */
@Composable
private fun AboutEntry(title: String, subtitle: String, url: String) {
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
            .clickable { openInBrowser(url) }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(title, color = RiPlayText, fontSize = 14.sp)
        if (subtitle.isNotBlank())
            Text(subtitle, color = RiPlayText.copy(alpha = 0.55f), fontSize = 12.sp)
    }
}

/**
 * Apre l'URL nel browser predefinito del sistema (l'equivalente desktop di
 * LocalUriHandler.openUri su Android). Best-effort: in mancanza di un
 * browser configurabile l'errore va in console e non blocca la UI.
 */
private fun openInBrowser(url: String) {
    runCatching {
        val desktop = java.awt.Desktop.getDesktop()
        if (desktop.isSupported(java.awt.Desktop.Action.BROWSE))
            desktop.browse(java.net.URI(url))
    }.onFailure { it.printStackTrace() }
}

/**
 * v46 (jcefmaven): replica di KCEFBrowser.dispose() (stopLoad + setCloseAllowed
 * + close(true)) con le API org.cef standard (dispose() NON esiste su
 * CefBrowser in jcef-api: stessa estensione gia' usata in KcefYouTubePlayer).
 * Sostituisce la vecchia chiamata b.dispose() nella chiusura del browser di
 * login (post-logout e cambio tab).
 */
private fun CefBrowser.closeBrowserCompat() {
    runCatching { stopLoad() }
    runCatching { setCloseAllowed() }
    runCatching { close(true) }
}
