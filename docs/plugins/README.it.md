# Catalogo plugin di RiPlay

[English](README.md) · **Italiano**

Il catalogo dei plugin è servito da GitHub Pages:

```
https://fast4x.github.io/RiPlay/plugins/index.json
```

L'app lo scarica al massimo ogni 6 ore (con `ETag`) e unisce tre fonti
indipendenti:

| Fonte | Significato |
|---|---|
| questo catalogo | quali plugin esistono e dove scaricarli |
| `PackageManager` | quali plugin sono davvero installati sul dispositivo |
| impostazioni app | quali plugin l'utente ha abilitato |

La disponibilità per build **non** sta nel catalogo: la decide l'app (vedi
[protocol.md](protocol.md)). Un plugin il cui protocollo non è supportato dalla
build in esecuzione non viene mostrato: così la build FOSS non gestisce Music
Vault, ma gestisce i plugin che supporta.

## Struttura

```
docs/plugins/
  index.json                     catalogo generato (non modificare a mano)
  schema/plugin.schema.json      JSON Schema del manifest
  schema/index.schema.json       JSON Schema del catalogo
  protocol.md                    contratto generico di discovery/IPC
  <autore>/<slug>/plugin.json    manifest del plugin (fonte di verità)
  images/<icona>.png             icone opzionali ospitate qui
```

## Formato del manifest

```json
{
  "schemaVersion": 1,
  "id": "musicvault",
  "name": "Music Vault",
  "author": "fast4x",
  "author_url": "https://github.com/fast4x",
  "description": "Salva brani e copertine in una cartella locale gestita da RiPlay.",
  "protocol": "musicvault",
  "protocolVersion": 1,
  "package": "com.musicvault.app",
  "minAndroidSdk": 24,
  "version": "0.0.3",
  "versionCode": 3,
  "repo_url": "https://github.com/fast4x/MusicVault",
  "apk": {
    "url": "https://github.com/fast4x/MusicVault/releases/download/v{version}/MusicVault.apk",
    "sha256": "sha256:401b3bad02c74140691dab16752cd0a3c7413fe0739d32dbf7699caeb54d4083",
    "sizeBytes": 53137240
  },
  "tags": ["download", "offline", "media"]
}
```

### Regole

- `id` univoco, pattern `^[a-z0-9][a-z0-9._-]{2,63}$`.
- `id` è la chiave con cui l'app ricorda "abilitato": non va mai rinominato.
- `protocol` deve essere uno dei protocolli noti all'app. L'action Intent **non**
  si dichiara qui: deriva dal protocollo (vedi [protocol.md](protocol.md)).
- `package` deve essere l'`applicationId` reale dell'APK del plugin. Un plugin
  compilato con suffisso di variante (es. `com.musicvault.app.debug`) viene
  associato a questa voce come lo stesso plugin, quindi non compare due volte.
- `version` + `versionCode` devono combaciare con l'APK pubblicato: sono ciò che
  l'app confronta con `PackageManager` per rilevare gli aggiornamenti.
  Dichiararli entrambi o nessuno dei due.
- `apk.url` deve essere `https`, su un host ammesso (`github.com`,
  `objects.githubusercontent.com`, `fast4x.github.io`,
  `raw.githubusercontent.com`) e puntare a un `.apk`. Il placeholder `{version}`
  è ammesso e viene risolto con la `version` del manifest.
- `apk.sha256` è **obbligatorio** quando `apk` è presente. Viene verificato
  prima di aprire l'installer di sistema.
- `desktop` è opzionale e dichiara gli artefatti per piattaforma desktop
  (`windows`, `linux`, `macos`): `url` HTTPS su host ammessi che punta a uno
  ZIP, `sha256` obbligatorio (`sha256:` + 64 hex) e `sizeBytes` positivo.
  Su desktop RiPlay scarica lo ZIP, verifica SHA-256 ed estrae in
  `~/.riplay/plugins/<id>/` (protezione zip-slip). Il blocco `desktop` può
  esistere senza `apk`/`package`.
- Un manifest **senza** `apk`/`version` è valido: è una voce di solo catalogo
  (distribuzione altrove, es. store) e l'app mostra "Ottieni", che apre `repo_url`.
- `description` è testo libero, massimo 280 caratteri. Tienila breve: viene
  mostrata nella card delle impostazioni per tutte le lingue.
- `icon_url` è opzionale. Se ospitata qui deve stare in `docs/plugins/images/`.
  Se assente, l'app usa l'icona reale del plugin installato.
- Nessun segreto, nessun URL firmato, nessun dato per-utente.

## Protocolli e build

| Protocollo | `full` | `foss` | Note |
|---|---|---|---|
| `musicvault` | sì | no | APK esterno con runtime Python incluso |
| `maintenance` | pianificato | pianificato | id riservato: va aggiunto alla config del flavor quando arriva l'integrazione |

Non aggiungere un protocollo a una build che non lo implementa: il validatore
conosce solo gli id, l'app decide per flavor tramite `availablePluginProtocols`.
Tieni allineati questa tabella, `PROTOCOL_FLAVORS` in
`tools/validate_plugins.py` e l'enum dell'app.

## Validare e rigenerare il catalogo

Il catalogo è generato dai manifest: non modificare `index.json` a mano.

```bash
# validazione (usata dalla CI)
python tools/validate_plugins.py --root docs/plugins

# rigenera index.json dopo aver aggiunto/modificato un manifest
python tools/validate_plugins.py --root docs/plugins --write
```

La CI installa `jsonschema` e valida manifest e catalogo sia manualmente sia
contro gli schemi in `schema/`.

### Aggiornare il catalogo

Il workflow **Update plugin catalog** parte da solo a ogni push su `main` che
tocca `docs/plugins/**` o `tools/validate_plugins.py`. Può anche essere avviato
a mano da **Actions**. Rigenera `index.json` e lo pubblica (o apre una PR
`chore: update plugin catalog` se `main` è protetto), poi avvia il deploy Pages.

## Aggiungere un plugin

1. Aggiungi `docs/plugins/<autore>/<slug>/plugin.json`.
2. Se `apk.url` usa `{version}`, aggiorna insieme `version`/`versionCode` e
   `sha256` con la release del plugin.
3. Esegui `python tools/validate_plugins.py --root docs/plugins --write`.
4. Apri la PR con il template `plugin_submission`; i check partono da soli.

## Policy di installazione e rimozione

- **full**: l'app scarica l'APK, verifica lo `sha256` e apre l'installer di
  sistema. Gli aggiornamenti usano lo stesso percorso.
- **foss**: nessuna installazione APK in-app (`REQUEST_INSTALL_PACKAGES` non è
  dichiarato). L'utente ha l'azione "Ottieni" che apre `repo_url`; i plugin già
  installati possono comunque essere abilitati, aperti e rimossi.
- La rimozione passa sempre dal dialogo di disinstallazione Android. L'app non
  installa né rimuove mai nulla in silenzio.
