# Mappa di proprietà delle impostazioni

Documento di riferimento per mantenere coerente la distribuzione dei gruppi tra le
tab di `SettingsScreen`. Obiettivo: ogni famiglia di impostazioni ha una sola pagina
"proprietaria"; le altre pagine possono al massimo esporre scorciatoie, non duplicare
la configurazione.

## Proprietà per pagina

| Pagina | Proprietà | Contenuto tipico |
|--------|-----------|------------------|
| **General** | Sistema, rete e comportamento globale dell'app | aggiornamenti, lingua, rete/DNS/proxy, durata servizio, chiusura automatica, playback runtime, audio, YouTube, output/cast, servizi globali (MusicBrainz/ZoundHub), eventi di ascolto, Android Auto |
| **Ui** | Aspetto dell'interfaccia e liste | tema, font, navigazione, effetti, gestures, visibilità playlist, statistiche/raccomandazioni |
| **Player** | Player e superfici del player | player layout, mini-player, player interface/indicatori, thumbnail, sfondo, song info, timeline, controlli, action bar, lyrics, visualizer, notifica, lockscreen, wallpaper, screen/windows (PiP e floating lyrics) |
| **Home** | Composizione della home | tipo di home e sezioni visibili |
| **Widgets** | Widget | aspetto e manutenzione dei widget |
| **Data** | Dati locali e manutenzione | cache, backup/ripristino del DB locale, playback events, search history |
| **Accounts** | Account, fonti cloud e integrazioni esterne | YouTube Music, WebDAV, LastFM, ListenBrainz, Discord, Music Identifier |
| **Misc** | Strumenti accessori e diagnostica | cartella on-device, alarm, azioni QR, log/debug |
| **Plugins** | Plugin | installati, disponibili, catalogo e refresh |
| **About** | Informazioni e supporto | info app, progetto ufficiale, social, troubleshooting |

## Regole di confine

1. **General** non deve contenere la configurazione dettagliata del player: può
   contenere solo comportamenti globali (es. durata servizio, chiusura app) e
   scorciatoie.
2. **Player** è l'unica proprietaria di layout, mini-player, player interface/indicatori,
   controlli, lyrics, notifica, lockscreen, wallpaper e screen/windows del player.
3. **Ui** è l'unica proprietaria di tema, font, navigazione, effetti, gestures e
   visibilità delle liste.
4. **Data** è l'unica proprietaria di cache, backup/ripristino del database locale, playback events, search history e manutenzione dei dati locali. La pagina usa ora `LazyColumn` con header sticky, come le altre pagine principali; l'ordine dei gruppi è Cache → Backup & Restore → Playback events → Search history.
5. **Accounts** è l'unica proprietaria di credenziali, connessioni ai servizi e fonti musicali cloud basate su account. WebDAV resta qui, subito dopo YouTube Music, perché è una fonte musicale cloud al pari di YouTube Music, non un accessorio.
6. **Misc** raccoglie strumenti accessori (alarm, QR, log) e non deve duplicare
   impostazioni di player o UI.
7. **Plugins** gestisce esclusivamente il ciclo di vita dei plugin.
8. **About** non contiene impostazioni funzionali, solo informazioni e link.
9. **Nessun reset globale** in Ui o Player: le impostazioni sono nel database e l'aspetto
   è gestito dal theme manager. Eventuali ripristini devono essere specifici e vivere
   nella pagina proprietaria del dato (ad esempio Data per il database locale).

## Spostamenti già applicati

- **QR code actions**: da General a Misc. Le azioni QR sono uno strumento accessorio,
  non un'impostazione globale di sistema.
- **WebDAV**: resta in Accounts, subito dopo YouTube Music. È una fonte musicale cloud
  basata su account (come YouTube Music), non un accessorio né un semplice backup locale.
- **Search history**: da General a Data. Data è stata migrata da `verticalScroll` a
  `LazyColumn` con header sticky, così il gruppo usa lo stesso componente delle altre
  pagine (`settingsGroupHeader` + `settingsGroupCard`).
- **Playback events**: da General a Data. Il gruppo è stato collocato prima di Search
  history, con migrazione degli stati `pauseListenHistory`, `unplayableTracksCount` e
  del dialog di conferma per la pulizia dei brani non riproducibili.
- **Player interface**: da General a Player, subito dopo Player layout. Il gruppo
  conserva keep-minimized, blocco swipe-down, Discover, playlist indicator e now-playing
  indicator, con gli stati migrati nella pagina Player.
- **Mini-player**: consolidato in Player dopo Player layout. Il gruppo raccoglie
  `miniPlayertype` (spostato da Player layout), swipe-to-next, show-up-next e
  show-miniplayer-in-settings (provenienti da Ui Navigation).
- **Screen/windows**: da General a Player, dopo Wallpaper, in fondo alla pagina. Il gruppo
  PiP/floating lyrics conserva toggle, modulo PiP, PiP automatico e richiesta permesso
  overlay.
- **Reset globale rimosso**: le pagine Ui e Player non offrono più il reset delle
  impostazioni. Le impostazioni applicative sono persistite nel database e l'aspetto è
  gestito dal theme manager; un reset generico dalle due pagine sarebbe distruttivo e
  non più rappresentativo di un ripristino sicuro.

## Spostamenti candidati (fase successiva)

Non restano spostamenti candidati: la mappa di proprietà è stata applicata. Le pagine
sono ora organizzate per proprietà: sistema/app (General), aspetto (Ui), player
(Player), home, widget, dati (Data), account/fonti cloud (Accounts), strumenti (Misc),
plugin e informazioni.

## Regole per nuove impostazioni

- Scegliere **una sola pagina proprietaria**.
- Se una pagina diversa deve esporre la stessa impostazione, usare un link alla
  pagina proprietaria, non un secondo toggle.
- Inserire il gruppo nell'ordine: impostazione principale → opzioni dipendenti →
  eventuale manutenzione specifica.
- Ogni gruppo deve avere un filtro di ricerca che includa titolo, descrizione e
  valori realmente presenti.
- Le azioni distruttive vanno in fondo e devono dichiarare chiaramente lo scope.
- Le stringhe visibili devono essere in `strings.xml`, non hardcoded.
