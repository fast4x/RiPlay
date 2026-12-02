# Modulo `amlldb` — AMLL TTML DB per RiPlay

Integrazione del database comunitario **AMLL TTML DB**
(<https://github.com/amll-dev/amll-ttml-db>) nella pipeline lyrics di RiPlay,
sia Android (`androidApp`) sia desktop (`composeApp/jvmMain`).

## Perche' — potenzialita'

La AMLL TTML DB e' la piu' grande raccolta aperta di **testi TTML con i tempi
reali di ogni parola/sillaba** (stesso standard usato da Apple Music), con in
piu' — cosa che nessun provider gia' usato da RiPlay offre:

| Dato nel TTML | Utilita' per RiPlay | Stato |
| --- | --- | --- |
| tempi per parola/sillaba (`<span begin end>`) | karaoke word-by-word preciso, senza euristica sulla durata | **integrato** |
| righe con `end` esplicito | interludi corretti (nessuna riga "appesa") | **integrato** |
| `ttm:role="x-translation"` + `xml:lang` | traduzione ufficiale della riga | parsata, non ancora mostrata |
| `ttm:role="x-roman"` | romanizzazione (furigana/romaji) | parsata, non ancora mostrata |
| `ttm:agent` (v1, v2, ...) | layout duetti (due voci) | parsato, non ancora usato |
| `ttm:role="x-bg"` | cori/background separati dalla riga principale | parsato |
| `<amll:meta>` (autore, ISRC, id NCM/QQ/Apple/Spotify) | crediti + dedup tra store | **integrato** (log/crediti) |

Copertura: Netease Cloud Music (garantita dal progetto), QQ Music, Apple Music,
Spotify. Licenza dei dati: CC0 1.0 per la parte originale dei contributori.
Il progetto chiede di citare il database e l'autore della trascrizione
(`AmllLyrics.author`), disponibile nei metadati di ogni file.

## Struttura del database (e come lo si interroga)

```
{ncm-lyrics|qq-lyrics|am-lyrics|spotify-lyrics}/{ID_PIATTAFORMA}.ttml
{ncm-lyrics|qq-lyrics|am-lyrics|spotify-lyrics}/index.jsonl
```

Gli ID sono quelli **della piattaforma musicale**, non dei video YouTube: i
brani di RiPlay non hanno un ID in comune, quindi il modulo fa un match
**titolo + artista** sull'indice di piattaforma e da li' ricava l'ID.

Le risposte sono disponibili anche da mirror ufficiali (solo Netease), elencati
nel README del database: `amll-ttml-db.stevexmh.net`, `amlldb.bikonoo.com`,
`amll.mirror.dimeta.top`, `amll-ttml-db.gbclstudio.cn`.

## API del modulo

```kotlin
AmllTtmlDb.cacheDir = File(dir, "amlldb")   // una volta, all'avvio
AmllTtmlDb.proxy = java.net.Proxy(...)      // opzionale, prima del primo uso
AmllTtmlDb.logger = { Timber.d(it) }        // opzionale

// ricerca + download + conversione (null = nessun match)
val result: AmllResult? = AmllTtmlDb.lyrics(
    title = "Idol",
    artist = "YOASOBI",
    album = null
)
result?.enhancedLrc  // [mm:ss.xx]<mm:ss.xx>parola ...  (karaoke)
result?.lrc          // [mm:ss.xx]riga                (sincronizzato a righe)
result?.plain        // testo semplice
result?.lyrics       // modello completo (parole, traduzioni, coro, agent)
result?.author       // credito dell'autore della trascrizione

// solo ricerca (nessun download TTML)
AmllTtmlDb.search("Idol", "YOASOBI")   // AmllMatcher.Match(entry, score...)

// gia' noto l'ID di piattaforma
AmllTtmlDb.lyricsById(AmllTtmlDb.PLATFORM_NCM, "1983292457")
```

Conversioni pure (nessuna rete), utili per test o per salvare in cache il TTML
grezzo:

```kotlin
val lyrics: AmllLyrics = AmllTtmlParser.parse(ttmlXml)
lyrics.toEnhancedLrc(); lyrics.toLrc(); lyrics.toPlainLyrics()
```

## Cache

```
{cacheDir}/ncm-lyrics/index.jsonl.gz          indice (TTL 7 giorni)
{cacheDir}/ttml/ncm-lyrics-1983292457.ttml.gz singolo brano (TTL 30 giorni)
```

- tutto e' salvato **gzip** e riletto riconoscendo il magic number, perche' i
  mirror possono servire i file gia' compressi;
- il TTL scaduto non butta via nulla: il file vecchio resta la rete di sicurezza
  quando la rete non risponde;
- `AmllTtmlDb.clearCache()` svuota memoria + disco;
- `AmllTtmlDb.enabled = false` disattiva ogni accesso di rete.

## Punti di integrazione

### Android

1. `androidApp/.../MainApplication.kt` (in `onCreate`, dopo `Dependencies.init`):
   `AmllTtmlDb.cacheDir = cacheDir.resolve("amlldb")` + `logger`.
2. `androidApp/.../MainActivity.kt` (blocco proxy): il client HTTP del modulo
   riceve lo stesso proxy dell'app.
3. `androidApp/.../ui/screens/player/common/Lyrics.kt` → `fetchLyricsIfNeeded`:
   nel ramo **word-by-word** la catena e' `SimpMusic (rich sync per videoId)` →
   **AMLL TTML DB** (match titolo+artista). Al successo salva in un colpo
   `fixed` + `synced` + `lrcSynced`, quindi player, PiP, overlay lyrics e
   `LyricsOverlayContent` funzionano senza altre modifiche.

   La funzione e' protetta da due guardie (una sola catena per brano/modalita'):

   - **no-match cache** (`lyricsNoMatchUntil`, TTL 10 minuti): se nessun provider
     conosce il brano non si ritenta a ogni ricomposizione di player/PiP/overlay;
   - **tentativo in corso** (`lyricsAttemptStartedAt`): una seconda chiamata
     mentre la catena e' in volo esce subito, senza duplicare le richieste.

   Correlato: i flag `onChecked*` significano *"provider consultato"*, non *"ha
   trovato"*. Nel composable di `Lyrics` il vecchio `checkLyrics = !checkLyrics`
   scritto in composizione (con chiave del `LaunchedEffect`) e' stato sostituito
   da un singolo retry ritardato: era quello a generare il loop infinito di
   `fetchLyricsIfNeeded` quando i provider rispondevano "non trovato".

### Desktop

1. `composeApp/src/jvmMain/kotlin/main.kt` → `bootstrapDesktopApp()`:
   `cacheDir = ~/.riplay/amlldb`, `logger = println`.
2. `composeApp/.../player/lyrics/DesktopLyricsRepository.kt` → `resolve()`:
   cache db → SimpMusic → **AMLL TTML DB** → LRCLib → KuGou. Il rich sync
   prodotto passa dal parser gia' esistente (`parseRichSyncLyrics`), quindi si
   vede nel pannello testi e nell'overlay karaoke.

### Renderer

`composeApp/src/commonMain/.../utils/WordSpacing.kt` aggiunge
`needsSpaceBetweenWords` / `joinWordsText`: i provider parola-per-parola
spezzano il giapponese in sillabe e senza questo controllo il karaoke
mostrerebbe `遥 か 遠 く に` invece di `遥か遠くに`. Usato da:

- `androidApp`: `LyricRow` (player), `PipKaraokeLine`, `LyricsOverlayContent`
- `composeApp/jvmMain`: `WordByWordText` (pannello testi),
  `DesktopKaraokeOverlay`, `parseRichSyncLyrics`

## Diagnostica: cosa cercare nei log

Ogni passo della ricerca e' loggato (Android: `Timber`; desktop: stdout) con il
prefisso `[AMLL-DB]`. Il log dell'app deve mostrare almeno:

```
[AMLL-DB] ricerca titolo='...' artista='...' album='...' piattaforme=ncm-lyrics,qq-lyrics,...
[AMLL-DB] TTML da github: ncm-lyrics/1983292457        (primo download)
[AMLL-DB] ncm-lyrics: match '祝福' - YOASOBI id=1983292457 score=1.00
[AMLL-DB] ncm-lyrics/1983292457 '祝福' righe=42 parole=true
```

Se il brano **non** c'e' nel database si vede comunque il tentativo, con i
candidati piu' vicini (utile per capire se il problema e' il match o l'assenza):

```
[AMLL-DB] ricerca titolo='...' artista='...' ...
[AMLL-DB] ncm-lyrics: nessun match su 12480 voci; piu' vicini: 'Titolo' - Artista (titolo=0.74 artista=1.00 tot=0.84)
[AMLL-DB] nessun risultato per '...' - '...'
```

Un "non trovato" viene ricordato per **10 minuti** (`MISS_TTL_MS`) e le
richieste successive lo dicono esplicitamente:

```
[AMLL-DB] gia' cercato senza esito: '...' - '...' (riprovo tra 573s)
```

Lato applicazione (Android) il tentativo e' tracciato anche a livello `info`,
cosi' si distingue "il modulo non e' stato chiamato" da "il modulo non ha
trovato nulla":

```
fetchLyricsIfNeeded AMLL: cerco title='...' artist='...'
fetchLyricsIfNeeded AMLL: nessun testo per '...' - '...'
```

Per forzare una nuova ricerca (es. dopo aver aggiunto un file al database):

```kotlin
AmllTtmlDb.clearCache()   // indici, TTML e cache dei "non trovati"
```


`AmllMatcher`:

1. normalizzazione: **NFKC** (forme a larghezza piena, legature, spazio
   ideografico), minuscolo, accenti rimossi con `Normalizer`, apostrofi tolti
   (`don't` = `dont`), punteggiatura via, spazi compattati);
2. varianti del titolo: titolo intero, senza parentesi/quadre, senza suffisso
   dopo ` - `, senza `feat./ft.`, e — fondamentale per YouTube — il titolo nella
   forma **"Artista - Titolo"** (il prefisso uguale all'artista viene rimosso:
   `"YOASOBI - 祝福 (Official Video)"` diventa `"祝福"`);
3. similarita' 0..1: uguaglianza > contenimento > sovrapposizione di token
   (Jaccard + containment) > **distanza di edit** (Levenshtein) applicata solo ai
   titoli "compatti" (CJK o parola singola), dove la tokenizzazione per spazi non
   dice nulla e un refuso (`Blumming`/`Blueming`) romperebbe il match;
4. punteggio `0.62 * titolo + 0.38 * artista`, con artista **posizionale** (il
   primo artista vale 1.0, un featuring 0.85), bonus album come tie-breaker e
   **penalita' di versione** (`-0.12` per marcatore, max 2) quando brano ed entry
   dichiarano versioni diverse: `live`, `remix`, `remaster(ed)`, `acoustic`,
   `instrumental`, `karaoke`, `cover`, `nightcore`, `sped up`, `slowed`, `8d`,
   `demo`, `extended`, `orchestral`, `piano`, `a cappella`. Non e' un'esclusione:
   se il database ha solo la versione "sbagliata" il testo arriva comunque, ma se
   c'e' quella giusta vince;
5. soglie: titolo >= 0.62, totale >= 0.68 — sotto queste il brano viene
   ignorato (meglio nessun testo che un testo fuori sync).

## Limiti noti / prossimi passi

- il match titolo+artista e' euristico: titoli molto "sporchi" (cover, live,
  remix con nomi diversi) possono non trovare il file;
- la prima ricerca scarica l'indice della piattaforma (~0.5 MB gzip per
  Netease): per questo il timeout lato app e' 90 s e le ricerche successive
  sono istantanee dalla cache;
- **durata non usata**: l'indice (`index.jsonl`) NON contiene la durata dei
  brani, quindi non si puo' filtrare a monte; il file TTML invece dichiara
  `body dur` (durata della traccia del database). Un affinamento possibile e'
  usare la durata **dopo** il download come reranking/rifiuto quando il divario
  e' grande (es. video live +60 s). Da calibrare: un "Official Video" supera
  spesso la traccia di 20-40 s, quindi la soglia deve essere generosa
  (indicativamente >15-20 s o >8%) per non scartare match corretti;
- **ISRC non disponibile lato YouTube**: il database lo espone, ma RiPlay non
  ha l'ISRC del brano in riproduzione. Diventerebbe l'identificatore perfetto se
  in futuro arrivasse da Spotify/MusicBrainz o dai tag dei file locali;
- la tokenizzazione spezza le lingue senza spazi: per il cinese la similarita'
  per caratteri aiuta, ma un titolo interamente in un altro alfabeto
  (romaji vs kana/kanji) resta un caso non coperto senza tabelle di
  traslitterazione;
- traduzioni, romanizzazione, `ttm:agent` e cori sono gia' nel modello ma non
  ancora mostrati dalla UI: sono i prossimi passi piu' naturali (seconda riga
  sotto la principale, colori per voce nei duetti);
- il credito dell'autore e' nei log: valutare una voce "lyrics by ..." nel
  pannello testi.

## Verifica

```
gradlew :amlldb:test
```

`src/test/kotlin/.../AmllTtmlDbTest.kt` valida su un estratto reale del database:

- parsing di metadati, parole, traduzione, romanizzazione, coro (`x-bg`);
- `parseTime` per tutte le forme di time expression TTML;
- formato `enhanced LRC` contro le regex effettivamente usate dai parser
  Android (`LRCLyricsKaraokeParser`) e desktop (`parseRichSyncLyrics`);
- parsing di `index.jsonl` e matching (match corretto, match giapponese,
  rifiuto di un falso positivo).
