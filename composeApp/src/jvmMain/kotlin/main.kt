import androidx.compose.ui.window.application
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.setSingletonImageLoaderFactory
import it.fast4x.environment.Environment
import it.fast4x.riplay.i18n.DesktopI18n
import it.fast4x.riplay.i18n.ds
import it.fast4x.riplay.getAsyncImageLoader
import it.fast4x.riplay.ui.ThreeColumnsApp
import it.fast4x.riplay.ui.initialWindowState
import it.fast4x.riplay.ui.saveDesktopWindowPrefs
import it.fast4x.riplay.ui.theme.DesktopTheme
import it.fast4x.riplay.commonutils.initializeEnvironment
import it.fast4x.riplay.player.kcef.KcefEngine
import it.fast4x.riplay.player.kcef.KcefState
import it.fast4x.riplay.utils.DesktopAppInfo
import it.fast4x.riplay.utils.DesktopCloseToTray
import it.fast4x.riplay.utils.DesktopKaraokeOverlay
import it.fast4x.riplay.utils.DesktopKaraokeOverlayWindow
import it.fast4x.riplay.utils.DesktopMiniPlayer
import it.fast4x.riplay.utils.DesktopMiniPlayerWindow
import it.fast4x.riplay.utils.DesktopPlaybackHub
import it.fast4x.riplay.utils.DesktopSingleInstance
import it.fast4x.riplay.utils.DesktopTray
import it.fast4x.riplay.utils.WindowsAppIdentity
import org.jetbrains.compose.resources.painterResource
import riplay.composeapp.generated.resources.Res
import riplay.composeapp.generated.resources.app_icon
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.delay
import it.fast4x.riplay.ui.components.RiPlayAccent
import it.fast4x.riplay.server.DesktopRelaySettings
import it.fast4x.riplay.server.RelayManager
import it.fast4x.riplay.server.installDesktopRelayServer
import it.fast4x.riplay.server.installDesktopMusicAssistantBridge
import it.fast4x.riplay.utils.DesktopUpdateChecker


// Entrypoint storico "MainKt": resta come alias per retrocompatibilita' con
// le run configuration IDE gia' esistenti (es. Android Studio "Desktop", che
// esegue MainKt.main()). L'entrypoint ufficiale dell'app desktop e'
// RiPlay.main() in RiPlay.kt (impostato in build.gradle.kts): su Linux il
// toolkit AWT/X11 ricava WM_CLASS dal nome della classe main, quindi deve
// essere "RiPlay" e non "MainKt" (v. commento in RiPlay.kt).
fun main() = riplayEntry()

@OptIn(ExperimentalCoilApi::class)
fun riplayEntry() {
    // Istanza unica: se RiPlay e' gia' in esecuzione (anche solo nel tray)
    // questo secondo processo chiede all'istanza esistente di mostrare la
    // finestra ed esce PRIMA di bootstrap/tray/KCEF/UI. Senza questo guard
    // il secondo avvio creava una seconda icona nel tray, un secondo KCEF
    // sulla stessa cache (errore di inizializzazione) e una finestra
    // Chromium indesiderata.
    if (!DesktopSingleInstance.acquireOrSignalExisting()) {
        return
    }

    // Inizializzazione completa prima di tutto
    bootstrapDesktopApp()

    application {
        // NB: questo scope NON deve contenere effetti collaterali: solo UI.
        // setSingletonImageLoaderFactory DEVE stare in composizione (e' una
        // funzione @Composable) ed e' idempotente (SingletonImageLoader.setSafe).
        setSingletonImageLoaderFactory { context ->
            getAsyncImageLoader(context)
        }

        // La finestra RICORDA come era stata
        // lasciata (massimizzata o con la sua dimensione). Il salvataggio
        // avviene alla chiusura (pulsante chiudi della title bar o Alt+F4:
        // entrambi passano da onCloseRequest).
        val windowState = remember { initialWindowState() }

        // TRAY ICON. La visibilita' della finestra
        // e' ora uno stato: chiudere (X della title bar o Alt+F4) NASCONDE
        // l'app nel tray (la musica continua, come nei player desktop), il
        // doppio click sull'icona o "Mostra RiPlay" la riapre, "Esci da
        // RiPlay" nel menu del tray esce DAVVERO. Se il sistema non ha tray,
        // la chiusura torna a uscire dall'app (comportamento precedente).
        // STEP 12b (richiesta utente): il nascondimento nel tray NON e' piu'
        // automatico: avviene SOLO con l'interruttore "Icona nel tray alla
        // chiusura" ATTIVO (Impostazioni -> Generale, default OFF, stato in
        // DesktopCloseToTray). Con l'opzione spenta la X ESCE dall'app, come
        // un programma normale; con l'opzione attiva vale tutto lo step 9.
        var windowVisible by remember { mutableStateOf(true) }

        // Callback per il tray: registrate UNA volta (remember). showWindow
        // riporta la finestra visibile, de-minimizzata e in primo piano;
        // requestExit e' l'uscita completa (salva le preferenze finestra).
        remember {
            val showMainWindow: () -> Unit = {
                windowVisible = true
                windowState.isMinimized = false
                DesktopTray.bringToFrontLater()
            }
            DesktopTray.showWindow = showMainWindow
            // Un secondo avvio dell'app (desktop single-instance) chiede
            // all'istanza gia' attiva di riportare la finestra a schermo.
            DesktopSingleInstance.showWindow = showMainWindow
            DesktopTray.requestExit = {
                saveDesktopWindowPrefs(windowState)
                it.fast4x.riplay.musicvault.DesktopMusicVaultService.shutdown()
                exitApplication()
            }
            true
        }

        fun closeWindowOrHide() {
            saveDesktopWindowPrefs(windowState)
            if (DesktopCloseToTray.enabled && DesktopTray.running) {
                // opzione ATTIVA -> nasconde nel tray: la
                // riproduzione prosegue, il doppio click sull'icona riapre
                windowVisible = false
            } else {
                // opzione OFF (default) oppure tray non disponibile:
                // uscita vera dall'app
                it.fast4x.riplay.musicvault.DesktopMusicVaultService.shutdown()
                exitApplication()
            }
        }

        // SPLASHSCREEN di avvio. Finestra senza bordi SEMPRE OPACA (niente transparent: su alcune
        // configurazioni Windows la trasparenza non e' supportata e mostra
        // uno sfondo bianco; opaca e' garantita ovunque) con logo, nome e
        // versione: copre la fase di composizione/primo caricamento.
        // La finestra principale viene resa visibile SUBITO (compone sotto
        // la splash, che e' alwaysOnTop) e la splash esce dopo
        // SPLASH_MIN_VISIBLE_MS dall'avvio.
        var splashVisible by remember { mutableStateOf(true) }
        var mainVisible by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            mainVisible = true
            delay(SPLASH_MIN_VISIBLE_MS)
            splashVisible = false
        }

        if (splashVisible) {
            Window(
                onCloseRequest = { /* la splash non e' chiudibile: esce da sola */ },
                title = "RiPlay",
                icon = painterResource(Res.drawable.app_icon),
                undecorated = true,
                resizable = false,
                alwaysOnTop = true,
                state = rememberWindowState(
                    width = 440.dp,
                    height = 320.dp,
                    position = WindowPosition(Alignment.Center)
                )
            ) {
                DesktopSplash()
            }
        }

        Window(
            icon = painterResource(Res.drawable.app_icon),
            visible = mainVisible && windowVisible,
            onCloseRequest = { closeWindowOrHide() },
            state = windowState,
            title = "RiPlay",
            undecorated = true
        ) {
            DesktopTheme {
                // STEP 3z2 (macOS): l'UI principale e' composta -> sblocca il
                // gate di KcefEngine (kcef-init non tocca le natives CEF prima
                // di questo momento o del timeout interno di 20s): evita la
                // sovrapposizione dlopen framework CEF / class-loading EDT
                // vista nel crash report macOS (AWT-EventQueue-0). Su
                // Windows/Linux la chiamata e' un no-op.
                LaunchedEffect(Unit) {
                    KcefEngine.notifyUiReady()
                }
                ThreeColumnsApp(
                    windowScope = this,
                    windowState = windowState,
                    onMinimize = {
                        windowState.isMinimized = true
                    },
                    onToggleMaximize = {
                        windowState.placement =
                            if (windowState.placement == WindowPlacement.Maximized)
                                WindowPlacement.Floating
                            else
                                WindowPlacement.Maximized
                        saveDesktopWindowPrefs(windowState)
                    },
                    onClose = {
                        closeWindowOrHide()
                    }
                )
            }
        }

        // -------------------------------------------------------------
        // MODALITA' MINIMALE stile PiP.
        // La mini player esiste SOLO quando:
        //  - l'opzione e' attiva nelle Impostazioni (tab Generale, default OFF);
        //  - la finestra principale e' ICONIFICATA (windowState.isMinimized
        //    e' uno stato Compose osservabile: ogni minimizzazione/ripristino
        //    ricompone QUESTO scope e apre/chiude la mini da solo);
        //  - la principale e' effettivamente attiva (non nascosta nel tray:
        //    in quel caso l'utente ha scelto "app nel solo tray", e il doppio
        //    click sull'icona del tray resta il modo per tornare).
        // Il click sulla copertina della mini (e il doppio click sul tray e il
        // click sulla taskbar) riportano la principale a schermo: isMinimized
        // torna false e la mini esce dalla composizione -> si chiude da sola.
        if (DesktopMiniPlayer.enabled &&
            windowState.isMinimized &&
            mainVisible && windowVisible
        ) {
            DesktopMiniPlayerWindow(
                onRestore = {
                    windowState.isMinimized = false
                    DesktopTray.bringToFrontLater()
                }
            )
        }

        // -------------------------------------------------------------
        // OVERLAY KARAOKE. Finestra flottante
        // sempre in primo piano con la riga di testo corrente (+ la
        // successiva) sincronizzata sul timestamp del player. Esiste SOLO
        // quando:
        //  - l'opzione e' attiva (Impostazioni -> Generale, default OFF);
        //  - c'e' un brano caricato: la lambda DesktopPlaybackHub.currentSong
        //    legge lo stato Compose `nowPlayingSong` di ThreeColumnsApp e
        //    invocarla QUI in composizione iscrive QUESTO scope ai suoi
        //    cambiamenti -> la finestra appare quando parte la musica e
        //    sparisce da sola se non c'e' nulla in riproduzione.
        // Indipendente da minimizzazione/tray: con l'app ridotta a icona
        // (o nascosta nel tray) l'overlay resta: e' li' che serve.
        if (DesktopKaraokeOverlay.enabled && DesktopPlaybackHub.currentSong() != null) {
            DesktopKaraokeOverlayWindow()
        }
    }
}

/** durata minima visiva dello splashscreen (STEP 4f) */
private const val SPLASH_MIN_VISIBLE_MS = 1_600L

/**
 * Scorciatoia globale dell'app Ctrl+Maiusc+K: accende/spegne l'overlay
 * karaoke (stesso effetto del toggle in Impostazioni). Installata una sola
 * volta via KeyboardFocusManager: intercetta i tasti in qualunque finestra
 * dell'app che ha il focus.
 */
private fun installKaraokeShortcut() {
    runCatching {
        java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager()
            .addKeyEventDispatcher { event ->
                if (event.id == java.awt.event.KeyEvent.KEY_PRESSED &&
                    event.isControlDown && event.isShiftDown &&
                    event.keyCode == java.awt.event.KeyEvent.VK_K
                ) {
                    DesktopKaraokeOverlay.setEnabledKaraokeOverlay(!DesktopKaraokeOverlay.enabled)
                    true
                } else {
                    false
                }
            }
    }
}
/**
 * Bootstrap NON-composable dell'app, una sola volta per processo
 * (guardia atomica: chiamata ripetuta = no-op). L'ORDINE e' lo stesso che
 * aveva l'inizializzazione dentro application{}:
 *  1. WindowsAppIdentity.setup(): AUMID + DisplayName di registro per la
 *     notifica multimediale di Windows ("app sconosciuta" -> "RiPlay");
 *  2. initializeEnvironment(): DEVE precedere QUALUNQUE accesso
 *     all'object Environment (bug "login perso" / host vuoto: vedi
 *     commento storico step3ak) - qui e' ancora piu' presto di prima;
 *  3. DesktopI18n.initialize(): lingua UI = scelta salvata o di sistema,
 *     prima della prima UI;
 *  4. KcefEngine.start(): installazione/inizializzazione KCEF in background;
 *  5. restoreAtStartup(): account YouTube Music salvato -> Environment.cookie.
 */
private val BOOTSTRAP_DONE = java.util.concurrent.atomic.AtomicBoolean(false)

private fun bootstrapDesktopApp() {
    if (!BOOTSTRAP_DONE.compareAndSet(false, true)) return

    WindowsAppIdentity.setup()

    initializeEnvironment()

    // AMLL TTML DB (modulo amlldb): cache su disco degli indici di piattaforma
    // (ncm/qq/am/spotify) e dei file TTML gia' scaricati. Stessa cartella dei
    // dati desktop (~/.riplay), cosi' gli aggiornamenti non la toccano.
    it.fast4x.amlldb.AmllTtmlDb.cacheDir =
        java.io.File(System.getProperty("user.home"), ".riplay").resolve("amlldb")
    it.fast4x.amlldb.AmllTtmlDb.logger = { println(it) }

    // Server di streaming locale (Relay, modulo condiviso relayserver):
    // wiring desktop (sorgente file, token in ~/.riplay/relay.properties)
    // e, se l'interruttore era attivo alla chiusura precedente, avvio
    // immediato: la playlist M3U e' servibile prima ancora che la UI composta.
    // NB: non tocca Environment, ma resta DOPO initializeEnvironment per
    // mantenere l'ordine documentato del bootstrap (vedi doc sotto).
    installDesktopRelayServer()
    // Music Assistant (riplay-bridge): wiring desktop del bridge libreria.
    // Il modulo Ktor /api/v1 viene montato NELLO STESSO application del
    // relay quando l'interruttore della SettingsPage e' attivo (chiave
    // 'ma.enabled' in ~/.riplay/relay.properties). Nessuna porta in piu':
    // stessa porta e stesso token del relay. Va PRIMA di startIfEnabled:
    // il provider del relay legge lo stato del bridge alla creazione del server.
    installDesktopMusicAssistantBridge()
    if (DesktopRelaySettings.enabled) {
        RelayManager.startIfEnabled(true)
    }
    println("[RiPlay-Env] endpoint host='${Environment._1Vv31MecRl}' accountMenu='${Environment._qkHMinedvm}' origin='${Environment._XsHo8IdebO}'")
    if (Environment._1Vv31MecRl.isBlank())
        println("[RiPlay-Env] ATTENZIONE: host vuoto -> controllare le chiavi env_* (es. CrQ0JjAXgv) in gradle.properties")

    DesktopI18n.initialize()

    // Impostazioni player (auto-radio, shuffle, repeat, max coda), equalizer
    // e onboarding primo avvio: caricati PRIMA della prima UI.
    it.fast4x.riplay.utils.DesktopPlayerSettings.initialize()
    it.fast4x.riplay.utils.DesktopEqualizer.initialize()
    it.fast4x.riplay.utils.DesktopOnboarding.initialize()
    // Scorciatoie globali (Ctrl+K command palette, F1 guida, tasti multimediali)
    it.fast4x.riplay.utils.DesktopShortcuts.installGlobalDispatcher()
    // Colore accent salvato: PRIMA della prima UI
    it.fast4x.riplay.styling.DesktopAccent.initialize()
    // Tema (Dark/PitchBlack/Light/System), forma copertine e accent dinamico:
    // anche questi PRIMA della prima UI, cosi' la finestra nasce gia' col tema
    // scelto e non fa scatti di colore all'avvio.
    it.fast4x.riplay.styling.DesktopAppearance.initialize()

    // Scorciatoia Ctrl+Maiusc+K per l'overlay karaoke
    installKaraokeShortcut()

    // Icona nel TRAY con mini-controlli (parte qui: DesktopI18n e'
    // gia' pronto per le etichette; i comandi player arrivano piu' tardi
    // da ThreeColumnsApp via DesktopPlaybackHub, la finestra si aggancia
    // nella composizione qui sotto)
    DesktopTray.start()

    KcefEngine.start()

    it.fast4x.riplay.ui.pages.DesktopAccountManager.restoreAtStartup()

    // Music Vault desktop: riconcilia eventuali richieste rimaste pendenti
    // da una sessione precedente (processo chiuso/crash) prima della UI.
    it.fast4x.riplay.musicvault.DesktopMusicVaultService.initialize()

    // Quando l'init CEF completa, KCEF/Chromium puo' aver RISCRITTO l'AUMID del processo.
    // Un thread daemon attende lo stato Ready (o un timeout generoso) e poi
    // VERIFICA con GetCurrentProcessExplicitAppUserModelID che l'AUMID sia
    // ancora il nostro, ripristinandolo se e' cambiato (log chiaro nel
    // terminale per la diagnosi remota). Nessun impatto su Linux/macOS.
    Thread {
        runCatching {
            val deadline = System.currentTimeMillis() + 120_000L
            while (System.currentTimeMillis() < deadline) {
                val s = KcefEngine.state.value
                if (s is KcefState.Ready || s is KcefState.Failed) break
                Thread.sleep(1_000L)
            }
            WindowsAppIdentity.reassertAfterCef()
            // ultima verifica a freddo (l'utente puo' aver gia' avviato un
            // brano: qui l'identita' del processo deve essere quella giusta)
            Thread.sleep(30_000L)
            WindowsAppIdentity.reassertAfterCef()
            // Diagnostica delle sessioni SMTC REALI di sistema: enumera
            // le sessioni multimediali e stampa il SourceAppUserModelId di ognuna
            // (l'AUMID che Windows usa per cercare il nome dell'app nella
            // notifica). Con un brano in riproduzione vediamo l'id effettivo
            // della sessione: se e' diverso dal nostro, sappiamo cosa registrare.
            // Due letture (+45s e +105s) per dare il tempo di avviare un brano.
            Thread.sleep(15_000L)
            WindowsAppIdentity.runSmtcSessionDiagnostic("45s")
            Thread.sleep(60_000L)
            WindowsAppIdentity.runSmtcSessionDiagnostic("105s")
        }.onFailure { it.printStackTrace() }
    }.apply {
        name = "riplay-identity-watch"
        isDaemon = true
        start()
    }
}

/**
 * Contenuto dello splashscreen: sfondo scuro PIASTRELLATO a
 * tutta finestra (la finestra e' OPACA: nessuna dipendenza dal supporto
 * trasparenza del sistema) con card arrotondata, logo, nome, versione e
 * indicatore di caricamento. Nessun accesso a Environment o al database:
 * la splash e' puramente visiva.
 */
@androidx.compose.runtime.Composable
private fun DesktopSplash() {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFF0B0B10)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.padding(16.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF15151F))
                .border(1.dp, RiPlayAccent.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                .padding(horizontal = 32.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                androidx.compose.foundation.Image(
                    painter = painterResource(Res.drawable.app_icon),
                    contentDescription = "RiPlay",
                    modifier = Modifier.size(96.dp)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "RiPlay",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "v${DesktopUpdateChecker.localVersion} (Desktop) ${DesktopAppInfo.TAGLINE}",
                    color = Color.White.copy(alpha = 0.45f),
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(24.dp))
                CircularProgressIndicator(
                    color = RiPlayAccent,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = ds("splash.loading"),
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 12.sp
                )
            }
        }
    }
}
