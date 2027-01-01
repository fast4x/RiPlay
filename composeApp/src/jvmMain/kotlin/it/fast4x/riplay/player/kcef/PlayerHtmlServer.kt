package it.fast4x.riplay.player.kcef

import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import org.cef.browser.CefBrowser

/**
 * Pagina del player YouTube IFrame API - REPLICA DEL MECCANISMO ANDROID
 * con contesto embed ACCETTATO da YouTube (verifica empirica ottobre 2026).
 *
 * STEP 2r (dal test v17 utente: errore YT 152 su TUTTI i video anche con
 * history.replaceState sulla homepage): ESPERIMENTI DIRETTI sulla pagina
 * embed di YouTube (GetEmbeddedPlayer, previewPlayabilityStatus nel HTML)
 * cambiando SOLO il Referer della richiesta:
 *  - Referer ASSENTE                     -> ERROR "Errore di configurazione
 *                                           del video player" (153/152);
 *  - Referer https://www.youtube.com/    -> ERROR "Questo video non e'
 *                                           disponibile"  == IL CASO v16/v17
 *                                           (152 su TUTTI i video);
 *  - Referer http://127.0.0.1:PORT/      -> UNPLAYABLE "Questo video non e'
 *                                           disponibile"  == IL CASO step2k
 *                                           (code 150/152);
 *  - Referer https://youtube.com/ (APEX) -> OK          == IL CASO ANDROID
 *                                           (loadDataWithBaseURL apex);
 *  - Referer http://localhost:PORT/      -> OK (il NOME localhost e'
 *                                           accettato, l'IP letterale no);
 *  - Referer domini terzi normali        -> OK (embed normale da sito).
 * LA POLITICA E' STRING-BASED: YouTube decide dal valore del Referer.
 *
 * FIX: la pagina player gira su http://localhost:PORT (server loopback
 * LOCALE che serve l'HTML con i parametri interni SOSTITUITI PRIMA del
 * caricamento, meccanismo Android <<injectedVideoId>>/<<injectedPlayerVars>>):
 * il browser invia spontaneamente Referer "http://localhost:PORT/" che
 * YouTube ACCETTA (verificato con i parametri widget reali: origin/forgin
 * localhost -> OK). Nessun mascheramento, nessuna intercettazione, nessun
 * documento scritto a runtime: origine ONESTA che supera la validazione.
 *
 * CANALE ANDROID (parita' massima, attivo per le richieste embed):
 * KcefEngine.installEmbedRefererPolicy() impone sulle richieste
 * https://www.youtube.com/embed/... il Referer apex "https://youtube.com/"
 * (lo stesso che Android produce con loadDataWithBaseURL): combinazione
 * Referer apex + parametri widget localhost verificata ACCETTATA (OK).
 * getResourceHandler resta SEMPRE null: nessun CefResourceHandler custom,
 * quindi nessun rischio NoSuchMethodError open/read del glue nativo.
 *
 * Bridge JS (invariato, usato da [KcefYouTubePlayer]): riplayLoad,
 * riplayCue, riplayPlay, riplayPause, riplayStop, riplaySeekTo,
 * riplaySetVolume, riplaySetMuted, riplaySetRate, riplayState (polling
 * Kotlin ogni 250 ms). Diagnostica: righe console [RiPlay-YT] instradate
 * da KcefEngine sul log applicativo.
 *
 * ATTENZIONE: nel JS qui sotto NON usare template literal: la stringa e'
 * una raw string Kotlin e il "$" verrebbe interpolato dal compilatore.
 * Non usare sequenze slash-asterisco nei commenti Kotlin (i block comment
 * Kotlin si annidano: rischio "Unclosed comment").
 */
object PlayerHtmlServer {

    /**
     * Prefisso dell'URL della pagina player: il server locale e' raggiunto
     * col NOME "localhost" (NON con l'IP letterale 127.0.0.1: la politica
     * embed di YouTube rifiuta il Referer con IP di loopback, verificato
     * empiricamente; il nome localhost e' invece ACCETTATO).
     */
    internal const val LOCAL_URL_PREFIX = "http://localhost:"

    /** Marker console emesso dalla pagina player quando e' attiva. */
    internal const val PAGE_ACTIVE_MARKER = "pagina player avviata"

    /**
     * playerVars IDENTICI all'autolock IFramePlayerOptions del fork AYP
     * (ordine di inserimento Android compreso), con UNA differenza dovuta:
     * "origin" e' l'espressione JS dinamica location.origin (validata
     * step2k/2n: con un valore hardcoded i postMessage iframe-pagina
     * vengono scartati; il widget ufficiale la sovrascrive comunque con
     * l'origine reale della pagina, quindi dinamico e' l'unico coerente).
     * L'origin resta una variabile interna del player: vive DENTRO la
     * pagina e non viene mai appesa a nessuna URL del browser.
     */
    internal const val AYP_PLAYER_VARS_JSON =
        """{"autoplay":1,"mute":0,"origin":location.origin,"controls":0,"enablejsapi":1,"fs":0,"rel":0,"iv_load_policy":3,"cc_load_policy":0}"""

    /**
     * Provider dell'HTML del player, impostato da [KcefYouTubePlayer.attach
     * Browser] prima di creare il browser: restituisce la pagina con i
     * parametri interni GIA' SOSTITUITI (meccanismo Android), consumando
     * l'eventuale videoId in attesa. Chiamato a ogni richiesta del server
     * locale (l'HTML viene rigenerato per riflettere il videoId corrente).
     */
    @Volatile
    var pageHtmlProvider: (() -> String)? = null

    /**
     * Callback invocata quando la pagina player e' ATTIVA (load end della
     * pagina locale oppure marker console): [KcefYouTubePlayer] la usa per
     * inviare un eventuale videoId arrivato mentre la pagina non era
     * ancora pronta.
     */
    @Volatile
    var onPageConfirmed: (() -> Unit)? = null

    /** true quando la pagina player e' attiva (load end o marker console). */
    @Volatile
    internal var pageActive: Boolean = false

    /**
     * Azzera lo stato della sessione pagina: chiamato da attachBrowser
     * prima della creazione di un NUOVO browser.
     */
    fun resetPageSession() {
        synchronized(this) {
            pageActive = false
        }
    }

    /**
     * HTML del player con i parametri interni SOSTITUITI (meccanismo
     * identico ad Android WebViewYouTubePlayer.initWebView):
     * "<<injectedVideoId>>" -> 'videoId' quotato oppure undefined,
     * "<<injectedPlayerVars>>" -> playerVars autolock AYP (origin dinamico).
     *
     * STEP 3p: [autoplay] = false quando il videoId cotto nella pagina era
     * arrivato come CUE (cueVideoById: carica il brano SENZA avviarlo,
     * richiesta "all'avvio carica il primo brano della coda nel player e
     * se premo play parte"): la pagina nasce con autoplay=0 e onReady NON
     * chiama playVideo: il brano resta pronto in attesa del play
     * dell'utente (stessa semantica del riplayCue sulle pagine attive).
     */
    fun playerPageHtml(
        injectedVideoId: String?,
        autoplay: Boolean = true,
        startSeconds: Float = 0f
    ): String =
        PLAYER_HTML
            .replace("<<injectedVideoId>>", injectedVideoId ?: "undefined")
            .replace("<<injectedAutoplay>>", if (autoplay) "1" else "0")
            // posizione di ripresa del RECUPERO STALL (0 = dall'inizio): numero
            // finito e non negativo, mai testo libero dentro il JS della pagina
            .replace(
                "<<injectedStart>>",
                (if (startSeconds.isFinite() && startSeconds > 0f) startSeconds.toInt() else 0).toString()
            )
            .replace("<<injectedPlayerVars>>", AYP_PLAYER_VARS_JSON)

    // ------------------------------------------------------------------
    // Coordinamento della pagina (chiamato da KcefEngine sui callback CEF)
    // ------------------------------------------------------------------

    /**
     * Load end del main frame: per l'URL del server locale la pagina e'
     * attiva (ponte JS pronto, conferma e sblocco del videoId in attesa).
     * Qualunque altra URL e' inattesa e viene solo loggata (nessun
     * meccanismo di ripristino: il server locale e' l'UNICO canale).
     */
    fun onMainFrameLoadEnd(browser: CefBrowser, url: String?, httpStatusCode: Int) {
        if (url == null) return
        if (url.startsWith(LOCAL_URL_PREFIX)) {
            if (!pageActive) {
                pageActive = true
                KcefEngine.logKcef(
                    "pagina player ATTIVA: http://localhost (origine onesta accettata dalla " +
                            "politica embed YouTube), ponte JS pronto"
                )
                onPageConfirmed?.invoke()
            }
            return
        }
        KcefEngine.logKcef("load end main frame inatteso (pagina player non coinvolta): $url")
    }

    /**
     * Conferma SECONDARIA dell'attivazione: il marker console
     * ([PAGE_ACTIVE_MARKER]) arriva dal JS della pagina player. Se il load
     * end non ha ancora confermato, qui si sblocca l'invio del videoId.
     */
    fun tryMarkActiveFromConsole(consoleMessage: String) {
        if (pageActive) return
        if (!consoleMessage.contains(PAGE_ACTIVE_MARKER)) return
        pageActive = true
        KcefEngine.logKcef("pagina player ATTIVA (marker console): ponte JS pronto")
        onPageConfirmed?.invoke()
    }

    // ------------------------------------------------------------------
    // Server locale (solo loopback, porta effimera, raggiunto come localhost)
    // ------------------------------------------------------------------

    @Volatile
    private var server: HttpServer? = null

    @Volatile
    private var serverV6: HttpServer? = null

    /**
     * Avvia (se serve) il server e restituisce l'URL della pagina player
     * nella forma http://localhost:PORT/player.html. Il binding e' sul
     * loopback IPv4; se disponibile viene aggiunto ANCHE il loopback IPv6
     * sulla STESSA porta (localhost puo' risolvere a ::1: Chromium prova
     * entrambi gli indirizzi, il doppio binding elimina ogni attesa).
     * Serve l'HTML del player GIA' SOSTITUITO dal provider: nessuna cache.
     */
    fun ensureLocalServer(): String = synchronized(this) {
        val s = server ?: HttpServer.create(
            InetSocketAddress(InetAddress.getLoopbackAddress(), 0),
            0
        ).also { srv ->
            srv.createContext("/player.html") { exchange ->
                try {
                    val html = pageHtmlProvider?.invoke() ?: playerPageHtml(null)
                    val bytes = html.toByteArray(Charsets.UTF_8)
                    exchange.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
                    exchange.responseHeaders.add("Cache-Control", "no-store")
                    exchange.sendResponseHeaders(200, bytes.size.toLong())
                    exchange.responseBody.use { it.write(bytes) }
                } catch (_: Exception) {
                    // client disconnesso a meta' risposta: ignorato
                } finally {
                    runCatching { exchange.close() }
                }
            }
            srv.executor = null
            srv.start()
            server = srv
        }
        // Secondo binding IPv6 sulla stessa porta (best effort)
        if (serverV6 == null) {
            runCatching {
                val v6 = HttpServer.create(InetSocketAddress("::1", s.address.port), 0)
                v6.createContext("/player.html") { exchange ->
                    try {
                        val html = pageHtmlProvider?.invoke() ?: playerPageHtml(null)
                        val bytes = html.toByteArray(Charsets.UTF_8)
                        exchange.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
                        exchange.responseHeaders.add("Cache-Control", "no-store")
                        exchange.sendResponseHeaders(200, bytes.size.toLong())
                        exchange.responseBody.use { it.write(bytes) }
                    } catch (_: Exception) {
                    } finally {
                        runCatching { exchange.close() }
                    }
                }
                v6.executor = null
                v6.start()
                serverV6 = v6
                KcefEngine.logKcef("server pagina player: loopback IPv4 + IPv6 sulla porta ${s.address.port}")
            }.onFailure {
                KcefEngine.logKcef("server pagina player: solo loopback IPv4 sulla porta ${s.address.port} (IPv6 non disponibile)")
            }
        }
        "http://localhost:${s.address.port}/player.html"
    }

    fun stop() {
        synchronized(this) {
            runCatching { server?.stop(0) }
            runCatching { serverV6?.stop(0) }
            server = null
            serverV6 = null
        }
    }
}

/**
 * HTML del player, struttura allineata al fork AYP Android
 * (ayp_youtube_player.html) con i SEGNAPOSTO identici:
 *  - "<<injectedVideoId>>": stringa quotata del videoId oppure undefined
 *    (sostituito PRIMA del caricamento, come Android);
 *  - "<<injectedPlayerVars>>": playerVars autolock IFramePlayerOptions
 *    (AYP) con origin dinamico location.origin;
 *  - IFrame API da https://youtube.com/iframe_api con defer (no www, AYP);
 *  - preconnect/dns-prefetch come AYP;
 *  - diagnostica [RiPlay-YT] (probe codec, stati, errori) del desktop;
 *  - bridge desktop riplay* (equivalente delle chiamate evaluateJavascript
 *    che Android fa sulle funzioni loadVideo/cueVideo/playVideo/ecc.).
 * Il player nasce in onYouTubeIframeAPIReady come su Android: se la pagina
 * contiene un videoId parte subito (autoplay=1 nei playerVars), altrimenti
 * resta pronto e i video arrivano via riplayLoad/riplayCue.
 */
private val PLAYER_HTML = """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8">
<link rel="preconnect" href="https://youtube.com">
<link rel="preconnect" href="https://www.youtube.com">
<link rel="dns-prefetch" href="https://ytimg.com">
<style>
  html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; overflow: hidden; position: relative; }
  #youTubePlayerDOM { width: 100%; height: 100%; }
  iframe { width: 100%; height: 100%; border: 0; }
  #segnaposto { width: 100%; height: 100%; display: flex; align-items: center; justify-content: center; background: #000; color: #8a8a8a; font: 14px sans-serif; text-align: center; padding: 24px; box-sizing: border-box; }
  /* STEP 3k (richiesta utente n.7): il TITOLO del video (in alto) e il
     LOGO YouTube (watermark in basso a destra) dell'embed restano
     CLICCABILI e mandano su youtube.com. Su Android l'utente non li vede
     perche' la WebView e' coperta dall'interfaccia dell'app; qui il
     browser e' visibile, quindi due livelli TRASPARENTI intercettano i
     click su quelle zone prima che arrivino all'iframe (solo blocco
     click: NESSUNA modifica a playerVars, al bridge riplay* e alla
     catena di riproduzione verificata). */
  #guardTitolo { position: absolute; top: 0; left: 0; width: 100%; height: 70px; z-index: 3; background: transparent; cursor: default; }
  #guardLogo { position: absolute; bottom: 0; right: 0; width: 190px; height: 90px; z-index: 3; background: transparent; cursor: default; }
  /* STEP 3o (richiesta utente n.6 "nel player all'interno del browser risulta
     cliccabile il pulsante di condivisione, disattivalo come fatto con gli
     altri click"): terzo livello trasparente per il pulsante CONDIVIDI
     dell'embed: sta nella barra controlli in basso, SUBITO A SINISTRA della
     zona logo gia' intercettata (il logo copre gli ultimi 190px: il pulsante
     condivisione e' il gruppo successivo). La larghezza si adatta:
     max(0px, 100% - 430px) con tetto 120px => nei player PICCOLI (colonna
     di sinistra ~23% della finestra) la larghezza calcolata scende a 0 e il
     guard scompare, cosi' non copre la barra di avanzamento; nei player
     piu' larghi copre solo il gruppo condivisione. */
  #guardCondividi { position: absolute; bottom: 0; right: 180px; height: 80px; width: max(0px, calc(100% - 430px)); max-width: 120px; z-index: 3; background: transparent; cursor: default; }
</style>
</head>
<body>
<div id="youTubePlayerDOM">
  <div id="segnaposto">Nessun video in riproduzione.<br>Seleziona una canzone nell'app RiPlay:<br>il player YouTube parte qui.</div>
</div>
<div id="guardTitolo"></div>
<div id="guardLogo"></div>
<div id="guardCondividi"></div>
<script>
  console.log('[RiPlay-YT] pagina player avviata, origine=' + location.origin + ', UA=' + navigator.userAgent);
</script>
<!-- defer come AYP: lo script differito gira DOPO il parsing, quindi dopo
     la definizione di onYouTubeIframeAPIReady qui sotto (niente corsa). -->
<script src="https://youtube.com/iframe_api" defer
        onerror="console.error('[RiPlay-YT] iframe_api NON caricato (rete/DNS/proxy?)')"></script>
<script>
  // === PARAMETRI INTERNI SOSTITUITI NELLA PAGINA PRIMA DEL CARICAMENTO ===
  // (meccanismo identico ad Android: WebViewYouTubePlayer.initWebView
  // sostituisce i segnaposto nell'HTML locale e poi carica la pagina)
  var bakedVideoId = <<injectedVideoId>>;   // stringa quotata oppure undefined
  // STEP 3p: 1 = il video nel documento parte da solo (load normale);
  // 0 = il video nel documento e' stato arrivato come CUE (caricato ma
  // NON avviato: all'avvio dell'app il primo brano della coda salvata).
  var bakedAutoplay = <<injectedAutoplay>>;
  // Posizione (secondi) da cui riprende il video nel documento: usata solo
  // dal RECUPERO STALL di Kotlin (ricreazione del browser a meta' brano).
  var bakedStart = <<injectedStart>>;

  var player = null;
  var apiReady = false;
  var pendingLoad = null;
  var pendingCue = null;
  // STEP 3e: ultimo video richiesto (load o cue). Serve al recupero del
  // tasto play quando il player non esiste (load perduto/pagina ricominciata):
  // il play ricarica l'ultimo video invece di restare muto.
  var lastRequested = null;
  var lastState = -99;
  var lastErr = 0;
  var activationLogged = false;

  // === RECUPERO STALL / ERRORE 5 A META' BRANO (porting desktop della patch
  // Android; gli stessi numeri sono stati misurati in laboratorio) ===
  // Sintomo: a volte YouTube (stream protection lato server) serve solo i
  // primi ~60 s del brano: il buffer si ferma a 60.0 s, dopo ~25 s da inizio
  // sessione arrivano risposte senza media e l'IFrame lancia onError(5) a
  // ct ~40-45 s; i seek oltre il buffer restano appesi. Qui: (1) un'ancora
  // di posizione consapevole dei seek, (2) un recupero IN PAGINA limitato
  // (loadVideoById alla posizione corrente) all'errore 5 dopo PLAYING,
  // (3) il rilevatore "buffer fermo a ~60 s" che avvisa Kotlin tramite il
  // campo cap di riplayState. La decisione di ricreare il browser e' di Kotlin.
  var REC_MAX_ATTEMPTS = 2;   // recuperi in pagina per caricamento
  var REC_MIN_PROGRESS = 5;   // secondi di avanzamento perche' un recupero valga
  var rec = {
    pos: 0,            // ultima posizione "buona" (ct mentre PLAYING)
    seekTarget: -1,    // seek richiesto e non ancora atterrato (-1 = nessuno)
    played: false,     // questo caricamento e' arrivato a PLAYING
    paused: false,     // pausa richiesta dall'host (l'errore non si recupera)
    att: 0,            // recuperi in pagina eseguiti
    resumeAt: 0,       // posizione dell'ultimo recupero
    count: 0,          // recuperi totali (riportato a Kotlin)
    capBe: 0,          // buffer a cui e' stato visto il tetto (0 = mai)
    cap: 0,            // 1 = rilevato "buffer fermo a ~60 s"
    suspectLogged: false,
    beMax: 0, beSince: 0, ctAtBeSince: 0, be: 0,
    lastTick: 0
  };
  function recReset(startSec) {
    lastErr = 0;
    rec.pos = startSec || 0; rec.seekTarget = -1; rec.played = false; rec.paused = false;
    rec.att = 0; rec.resumeAt = startSec || 0; rec.count = 0; rec.capBe = 0; rec.cap = 0;
    rec.suspectLogged = false; rec.beMax = 0; rec.beSince = Date.now();
    rec.ctAtBeSince = startSec || 0; rec.be = 0;
  }
  function recNoteState(st) {
    if (st === 1) rec.played = true;
  }
  function recPosUpdate(ct) {
    if (lastState !== 1) return;
    if (rec.seekTarget >= 0) {
      // il seek e' atterrato quando il player riproduce vicino al bersaglio;
      // finche' non atterra l'ancora resta la posizione PRIMA del seek
      if (Math.abs(ct - rec.seekTarget) < 6) { rec.pos = ct; rec.seekTarget = -1; }
      return;
    }
    rec.pos = ct;
  }
  // rec.pos viene dal polling di riplayState (puo' rallentare a finestra nascosta mentre l'audio continua):
  // all'errore si rilegge la posizione dal player (query sincrona), mai all'indietro. Seek non atterrato: non si tocca.
  function recSyncPos() {
    if (rec.seekTarget >= 0 || !player || !player.getCurrentTime) return;
    try {
      var c = player.getCurrentTime();
      if (typeof c === 'number' && c === c && c > rec.pos) rec.pos = c;
    } catch (e) {}
  }
  // Firma del tetto letta AL MOMENTO DELL'ERRORE (il timer recTick puo' essere fermo a finestra nascosta):
  // buffer a ~60 s e posizione a meno di 3 s dalla sua fine. Imposta capBe/cap come il rilevatore a timer.
  function recCapAtError() {
    if (rec.capBe > 0 || !player) return;
    try {
      var dur = player.getDuration() || 0;
      var be = (player.getVideoLoadedFraction ? (player.getVideoLoadedFraction() || 0) : 0) * dur;
      var at = rec.pos; // con un seek non atterrato rec.pos e' ancora la posizione pre-seek
      if (dur > 0 && be >= 59 && be <= 61.5 && be < dur - 2 && at >= be - 3) {
        rec.capBe = be; rec.cap = 1;
        console.log('[RiPlay-YT][REC] STALL-SUSPECT cap-at-error be=' + be.toFixed(1) + ' ct=' + at.toFixed(1));
      }
    } catch (e) {}
  }
  function recVideoId() {
    try {
      var vd = player && player.getVideoData ? player.getVideoData() : null;
      if (vd && vd.video_id) return vd.video_id;
    } catch (e) {}
    if (lastRequested && lastRequested.id) return lastRequested.id;
    return bakedVideoId || null;
  }
  function recHasVideo() {
    return !!recVideoId();
  }
  function recShouldRecover() {
    if (!rec.played || rec.paused) return false;            // avvio a freddo e pausa: invariati
    if (rec.att >= REC_MAX_ATTEMPTS) return false;
    if (rec.att > 0 && (rec.pos - rec.resumeAt) < REC_MIN_PROGRESS) return false;
    if (rec.capBe > 0 && rec.pos >= rec.capBe - 3) return false; // al tetto: stessa iframe inutile
    return true;
  }
  // Recupero per un errore arrivato PRIMA di PLAYING (es. code=2/5 transitorio
  // all'avvio del brano): stesso budget limitato, solo se un video e' stato
  // richiesto e il player non e' in pausa.
  function recShouldRecoverStart() {
    if (rec.paused || !recHasVideo()) return false;
    return rec.att < REC_MAX_ATTEMPTS;
  }
  function recTryRecover(why) {
    var id = recVideoId();
    if (!id || !player || !player.loadVideoById) return false;
    var resume = rec.played
      ? Math.max(0, rec.pos - 1)
      : Math.max(0, (lastRequested && lastRequested.start) || rec.pos || 0);
    rec.att++; rec.count++; rec.resumeAt = resume; rec.seekTarget = -1;
    rec.cap = 0; rec.capBe = 0; rec.suspectLogged = false;
    rec.beMax = 0; rec.beSince = Date.now(); rec.ctAtBeSince = resume;
    lastRequested = { id: id, start: resume };
    lastErr = 0;
    console.log('[RiPlay-YT][REC] RECOVER ' + why + ' video=' + id + ' resume=' + resume.toFixed(1)
      + ' att=' + rec.att + '/' + REC_MAX_ATTEMPTS);
    try { player.loadVideoById({ videoId: id, startSeconds: resume }); } catch (e) {
      console.error('[RiPlay-YT][REC] loadVideoById fallito: ' + e);
      return false;
    }
    return true;
  }
  // Rilevatore del tetto: buffer (loadedFraction * durata) fermo a ~60 s per
  // >=10 s mentre ct avanza di >=6 s, con 5-40 s di audio ancora davanti.
  function recTick() {
    var now = Date.now();
    if (now - rec.lastTick < 900) return;
    rec.lastTick = now;
    if (!player || !player.getCurrentTime || !rec.played) return;
    var ct = 0, dur = 0, fr = 0;
    try {
      ct = player.getCurrentTime() || 0;
      dur = player.getDuration() || 0;
      fr = player.getVideoLoadedFraction ? (player.getVideoLoadedFraction() || 0) : 0;
    } catch (e) { return; }
    var be = fr * dur;
    rec.be = be;
    if (be > rec.beMax + 0.5) {
      rec.beMax = be; rec.beSince = now; rec.ctAtBeSince = ct;
      if (rec.cap && be > 61.5) { rec.cap = 0; rec.suspectLogged = false; }
      return;
    }
    var frozenFor = now - rec.beSince;
    var adv = ct - rec.ctAtBeSince;
    var ahead = be - ct;
    if (lastState === 1 && frozenFor >= 10000 && adv >= 6
        && be >= 59 && be <= 61.5 && ahead >= 5 && ahead <= 40 && dur > 0 && be < dur - 2) {
      rec.cap = 1;
      rec.capBe = be;
      if (!rec.suspectLogged) {
        rec.suspectLogged = true;
        console.log('[RiPlay-YT][REC] STALL-SUSPECT buffer fermo a ' + be.toFixed(1) + 's da '
          + (frozenFor / 1000).toFixed(0) + 's, ct=' + ct.toFixed(1) + ' dur=' + dur.toFixed(0));
      }
    }
  }
  setInterval(recTick, 1000);

  console.log('[RiPlay-YT] pagina inizializzata, origine=' + location.origin
    + ', videoId nel documento=' + (bakedVideoId ? bakedVideoId : 'NESSUNO'));
  // Contesto embed che il browser dichiarera' a YouTube: la pagina host e'
  // http://localhost (nome accettato dalla politica embed; l'IP 127.0.0.1 e
  // www.youtube.com sono RIFIUTATI con errore 152, verifica empirica).
  console.log('[RiPlay-YT] contesto embed: href=' + location.href
    + ' origin=' + location.origin + ' (Referer browser = origine pagina)');

  // Probe delle capacita' multimediali del build CEF: YouTube serve H.264/AAC
  // oppure VP9/Opus (o AV1). Se tutti i codec risultano '' (vuoto) il bundle
  // CEF non ha i codec e il player mostra "An error occurred".
  (function () {
    try {
      var v = document.createElement('video');
      var r = {
        mse: ('MediaSource' in window) ? 'si' : 'no',
        h264: v.canPlayType('video/mp4; codecs="avc1.42E01E"'),
        h264_hi: v.canPlayType('video/mp4; codecs="avc1.64001f"'),
        aac: v.canPlayType('audio/mp4; codecs="mp4a.40.2"'),
        vp9: v.canPlayType('video/webm; codecs="vp9"'),
        opus: v.canPlayType('audio/webm; codecs="opus"'),
        av1: v.canPlayType('video/mp4; codecs="av01.0.05M.08"')
      };
      console.log('[RiPlay-YT] codec supportati: ' + JSON.stringify(r));
    } catch (e) {
      console.error('[RiPlay-YT] probe codec fallita: ' + e);
    }
  })();

  window.addEventListener('error', function (e) {
    console.error('[RiPlay-YT] errore JS: ' + (e.message || e.type)
      + ' @' + (e.filename || '?') + ':' + (e.lineno || 0));
  });
  window.addEventListener('unhandledrejection', function (e) {
    console.error('[RiPlay-YT] promise non gestita: ' + e.reason);
  });

  // Se l'IFrame API non arriva entro 10 s MA un video e' stato richiesto,
  // il player non puo' nascere: di solito significa youtube.com non
  // raggiungibile dal browser CEF.
  setTimeout(function () {
    if (!player && (pendingLoad || pendingCue)) {
      console.error('[RiPlay-YT] IFrame API non pronta dopo 10s, video in attesa ('
        + (pendingLoad ? pendingLoad.id : pendingCue.id)
        + '): iframe_api bloccato o pagina non attiva');
    }
  }, 10000);

  // STEP 3e: secondo tentativo di caricamento dell'IFrame API. Il primo
  // script usa youtube.com (come AYP); se dopo 4 s YT non c'e' ancora
  // (rete lenta / DNS lento / avvio graduale) si riprova via www.youtube.com
  // PRIMA di dichiarare la pagina morta: un brano cliccato non deve restare
  // in coda per sempre.
  setTimeout(function () {
    if (!window.YT || !window.YT.Player) {
      console.log('[RiPlay-YT] iframe_api non ancora disponibile: secondo tentativo via www.youtube.com');
      var s2 = document.createElement('script');
      s2.src = 'https://www.youtube.com/iframe_api';
      s2.onerror = function () {
        console.error('[RiPlay-YT] secondo tentativo iframe_api fallito (rete/DNS/proxy?)');
      };
      document.head.appendChild(s2);
    }
  }, 4000);

  function onYouTubeIframeAPIReady() {
    if (apiReady) return; // guardia: evita doppia invocazione
    apiReady = true;
    console.log('[RiPlay-YT] IFrame API pronta (origine pagina=' + location.origin
      + ', videoId documento=' + (bakedVideoId ? bakedVideoId : 'NESSUNO') + ')');
    // Il video nel documento parte da solo (autoplay=1 nei playerVars):
    // non va ricaricato se un riplayLoad arrivato durante il caricamento
    // aveva lo stesso id.
    if (bakedVideoId) {
      if (pendingLoad && pendingLoad.id === bakedVideoId) pendingLoad = null;
      if (pendingCue && pendingCue.id === bakedVideoId) pendingCue = null;
    }
    // STEP 3p: autoplay solo se il video nel documento NON e' un cue
    // (bakedAutoplay=0: il player nasce col brano caricato e fermo).
    if (bakedVideoId) recReset(bakedStart);
    createPlayer(bakedVideoId || null, bakedVideoId && bakedAutoplay);
    if (pendingLoad) { var r = pendingLoad; pendingLoad = null; window.riplayLoad(r.id, r.start); }
    else if (pendingCue) { var c = pendingCue; pendingCue = null; window.riplayCue(c.id, c.start); }
  }

  // Corsa critica cache: se www-widgetapi.js finisce di caricarsi PRIMA che
  // questo blocco definisca il callback, YouTube non lo chiamerebbe mai:
  // YT.ready invoca subito la funzione se l'API e' gia' pronta.
  if (window.YT && YT.ready) {
    YT.ready(function () { onYouTubeIframeAPIReady(); });
  }

  // Creazione del player IDENTICA ad AYP (ayp_youtube_player.html,
  // onYouTubeIframeAPIReady): videoId del documento se presente,
  // playerVars sostituiti nella pagina (autolock IFramePlayerOptions).
  function createPlayer(id, autoplay) {
    var playerConfig = {
      height: '100%',
      width: '100%',
      playerVars: <<injectedPlayerVars>>,
      events: {
        onReady: function() {
          console.log('[RiPlay-YT] player pronto (videoId=' + (id ? id : 'NESSUNO') + ')');
          // STEP 3f: diagnostica AUTOPOLICY. hasBeenActive=false e un video
          // che resta in unstarted (stato -1 -> 3 -> -1) indicano che la
          // policy user activation di Chromium sta bloccando l'autoplay:
          // l'app inviera' un CLICK REALE via CEF (input nativo) per
          // attivare l'iframe. Questo log e' la prova della catena.
          try {
            if (navigator.userActivation) {
              console.log('[RiPlay-YT] userActivation: hasBeenActive=' + navigator.userActivation.hasBeenActive
                + ', isActive=' + navigator.userActivation.isActive);
            } else {
              console.log('[RiPlay-YT] userActivation: API non disponibile in questo Chromium');
            }
          } catch (e3f) {}
          // Parita' AYP (onReady): sblocca autoplay/encrypted-media
          // sull'iframe e unMute immediato (AYP forza anche volume=100:
          // qui no, il volume desktop e' gestito dall'app via riplaySetVolume).
          try {
            if (player.unMute) player.unMute();
            if (player.getIframe) {
              var f = player.getIframe();
              if (f) f.setAttribute('allow', 'autoplay; encrypted-media');
            }
          } catch (e2) {
            console.log('[RiPlay-YT] onReady unlock: ' + e2);
          }
          if (autoplay && player.playVideo) player.playVideo();
        },
        onStateChange: function(e) {
          if (e.data !== lastState) {
            console.log('[RiPlay-YT] stato: ' + lastState + ' -> ' + e.data
              + '  (-1 unstarted, 0 ended, 1 playing, 2 paused, 3 buffering, 5 cued)');
            lastState = e.data;
          }
          if (e.data === 1) lastErr = 0; // la riproduzione riparte: errore precedente superato
          recNoteState(e.data);
        },
        onError: function(e) {
          var code = e.data || 0;
          // code=2 senza alcun video richiesto/caricato e' un artefatto del
          // player vuoto (play/seeking prima di un brano): NON e' un errore
          // della riproduzione e non deve arrivare alla UI.
          if (code === 2 && !recHasVideo()) {
            console.warn('[RiPlay-YT] ERRORE PLAYER YT code=2 ignorato: nessun video caricato/richiesto');
            return;
          }
          // code=2 con un video valido ma non ancora partito: un solo/bounded
          // retry di loadVideoById prima di inoltrarlo (parametro transitorio
          // dell'iframe al primo load).
          if (code === 2 && recShouldRecoverStart()) {
            console.error('[RiPlay-YT] ERRORE PLAYER YT code=2 prima di PLAYING: recupero in pagina');
            if (recTryRecover('error2')) return;
          }
          // recupero in pagina dell'errore 5 dopo PLAYING (limitato): l'errore
          // viene INGHIOTTITO e Kotlin non lo vede; se il budget e' finito, se
          // la pausa e' dell'utente o se la posizione e' al tetto, passa
          // invariato a Kotlin, che ricrea il browser.
          if (code === 5 && rec.played) { recSyncPos(); recCapAtError(); }
          if (code === 5 && recShouldRecover()) {
            console.error('[RiPlay-YT] ERRORE PLAYER YT code=5 dopo PLAYING a ct=' + rec.pos.toFixed(1)
              + ': recupero in pagina');
            if (recTryRecover('error5')) return;
          }
          if (code === 5 && !rec.played && recShouldRecoverStart()) {
            console.error('[RiPlay-YT] ERRORE PLAYER YT code=5 prima di PLAYING: recupero in pagina');
            if (recTryRecover('error5-start')) return;
          }
          lastErr = code;
          console.error('[RiPlay-YT] ERRORE PLAYER YT code=' + lastErr
            + ' (2=parametro invalido, 5=errore html5/codec/rete, 100=video inesistente/privato,'
            + ' 101/150=incorporamento vietato, 152/153=contesto embed rifiutato)'
            + ' video=' + JSON.stringify(player && player.getVideoData ? player.getVideoData() : {}));
        }
      }
    };
    if (id) { playerConfig.videoId = id; }
    // ripresa dopo ricreazione del browser: playerVars.start (solo per il
    // video cotto nel documento, solo alla prima creazione)
    if (id && id === bakedVideoId && bakedStart > 0) {
      playerConfig.playerVars.start = bakedStart;
      console.log('[RiPlay-YT] ripresa a ' + bakedStart + ' s (playerVars.start)');
    }
    console.log('[RiPlay-YT] creo YT.Player videoId=' + (id ? id : 'NESSUNO (pagina senza video)')
      + ' autoplay=' + (autoplay ? 1 : 0)
      + ' playerVars=' + JSON.stringify(playerConfig.playerVars));
    player = new YT.Player('youTubePlayerDOM', playerConfig);
  }

  function riplayLoad(id, start) {
    lastErr = 0;
    lastRequested = { id: id, start: start || 0 };
    recReset(start || 0);
    console.log('[RiPlay-YT] load videoId=' + id + ' start=' + (start || 0));
    if (!apiReady) { pendingLoad = { id: id, start: start || 0 }; console.log('[RiPlay-YT] load in attesa della API'); return; }
    if (!player) { console.log('[RiPlay-YT] load senza player: creo il player con autoplay'); createPlayer(id, true); return; }
    player.loadVideoById({ videoId: id, startSeconds: start || 0 });
    console.log('[RiPlay-YT] load eseguito sul player esistente');
  }

  function riplayCue(id, start) {
    lastRequested = { id: id, start: start || 0 };
    recReset(start || 0);
    lastErr = 0;
    console.log('[RiPlay-YT] cue videoId=' + id + ' start=' + (start || 0));
    if (!apiReady) { pendingCue = { id: id, start: start || 0 }; return; }
    if (!player) { createPlayer(id, false); return; }
    player.cueVideoById({ videoId: id, startSeconds: start || 0 });
  }

  // STEP 3e: play CON recupero. Prima: se il player non esisteva il play
  // restava muto (il tasto sembrava morto). Ora: player assente ma un
  // video e' stato richiesto -> si ricarica l'ultimo video richiesto
  // (stessa via di riplayLoad, con tutti i suoi controlli); se l'API non
  // e' ancora pronta il load resta in coda e partira' con la API.
  function riplayPlay() {
    // STEP 3f: diagnostica una tantum della user activation al momento del
    // play: hasBeenActive=false qui = la policy blocchera' playVideo
    // (il click reale dell'app deve arrivare PRIMA di questa chiamata).
    if (!activationLogged) {
      activationLogged = true;
      try {
        console.log('[RiPlay-YT] riplayPlay: userActivation.hasBeenActive='
          + (navigator.userActivation ? navigator.userActivation.hasBeenActive : 'n/d'));
      } catch (e) {}
    }
    rec.paused = false;
    var loadedId = '';
    try {
      var vd = player && player.getVideoData ? player.getVideoData() : null;
      loadedId = vd && vd.video_id ? vd.video_id : '';
    } catch (e) {}
    // Nessun video nel player (app in attesa/segnaposto): playVideo() su un
    // player vuoto genera l'errore 2 di YouTube. Se c'e' un video richiesto
    // lo carichiamo, altrimenti non facciamo nulla.
    if (player && !loadedId) {
      if (lastRequested) {
        console.log('[RiPlay-YT] play su player senza video: ricarico il video richiesto');
        var lr = lastRequested;
        pendingLoad = null;
        pendingCue = null;
        riplayLoad(lr.id, lr.start || 0);
      } else {
        console.log('[RiPlay-YT] play senza video caricato/richiesto: ignorato');
      }
      return;
    }
    if (player && player.playVideo) { player.playVideo(); return; }
    console.log('[RiPlay-YT] play senza player attivo: recupero con il video richiesto in precedenza');
    if (lastRequested) {
      var r = lastRequested;
      pendingLoad = null;
      pendingCue = null;
      riplayLoad(r.id, r.start);
    } else {
      console.log('[RiPlay-YT] play senza player e senza video richiesto: nulla da recuperare');
    }
  }
  function riplayPause() { rec.paused = true; if (player && player.pauseVideo) player.pauseVideo(); }
  function riplayStop()  { rec.paused = true; if (player && player.stopVideo)  player.stopVideo(); }
  function riplaySeekTo(sec) {
    if (player && player.seekTo) { rec.seekTarget = sec; player.seekTo(sec, true); }
  }

  function riplaySetVolume(v) {
    if (player && player.setVolume) {
      if (player.unMute) player.unMute();
      player.setVolume(Math.max(0, Math.min(100, v | 0)));
    }
  }

  function riplaySetMuted(m) {
    if (!player) return;
    if (m && player.mute) player.mute();
    else if (!m && player.unMute) player.unMute();
  }

  function riplaySetRate(r) { if (player && player.setPlaybackRate) player.setPlaybackRate(r); }

  function riplayState() {
    if (!player || !player.getPlayerState) return JSON.stringify({ s: -99, t: 0, d: 0, v: 100, m: true, err: lastErr });
    var t = 0, d = 0, v = 100, m = true;
    try {
      t = player.getCurrentTime() || 0;
      d = player.getDuration() || 0;
      v = player.getVolume() || 0;
      m = !!player.isMuted();
    } catch (e) {}
    recPosUpdate(t);
    recTick();
    var vid = recVideoId() || '';
    // errore 2 del player vuoto non deve restare nello stato dopo un load
    if (lastErr === 2 && !vid) lastErr = 0;
    // campi di recupero (ignorati dai Kotlin che non li conoscono):
    // p = ancora di posizione, sk = seek in sospeso (-1 nessuno), be = buffer
    // in secondi, cap = tetto ~60 s rilevato, pl = questo caricamento ha
    // riprodotto, pa = pausa host, rc = recuperi in pagina eseguiti,
    // vid = videoId corrente (per scartare errori stale di un altro brano)
    return JSON.stringify({ s: lastState, t: t, d: d, v: v, m: m, err: lastErr,
      vid: vid, p: rec.pos, sk: rec.seekTarget, be: rec.be, cap: rec.cap,
      pl: rec.played ? 1 : 0, pa: rec.paused ? 1 : 0, rc: rec.count });
  }
</script>
</body>
</html>
"""
