# RiPlay Theme Catalog

[English](README.md) · **Italiano**

Il catalogo dei temi è servito da GitHub Pages:

```
https://fast4x.github.io/RiPlay/themes/catalog.json   (v2, consigliato)
https://fast4x.github.io/RiPlay/themes/index.json    (legacy, fallback)
```

L'app scarica il catalogo al massimo ogni 6 ore (con ETag) e mostra in **Community**
tutti i temi del catalogo remoto, inclusi quelli già installati (con indicatore di
stato). I temi built-in restano separati.

## Struttura

```
docs/themes/
  catalog.json                 catalogo v2 generato dai manifest
  index.json                   fallback legacy
  schema/catalog.schema.json   JSON Schema del catalogo
  schema/theme.schema.json     JSON Schema del manifest
  <author>/<slug>/theme.json   manifest del tema (fonte di verità)
  images/<preview>.png         anteprime
```

## Formato `theme.json`

```json
{
  "id": "author.slug",
  "name": "Theme name",
  "author": "Author",
  "author_url": "https://example.com/author",
  "description": "Short description",
  "version": "1.0.0",
  "tags": ["dark", "minimal"],
  "image_url": "https://fast4x.github.io/RiPlay/themes/images/preview.png",
  "settings": {
    "blurStrength": 50.0,
    "colorPaletteName": "Dynamic"
  }
}
```

### Regole

- `id` deve essere univoco e non può coincidere con un tema built-in
  (`aura`, `deck`, `zen`, `noir`, `prism`, `groove`, `studio`).
- `settings` è una **delta**: contiene solo i campi diversi dai default di
  `AppearanceSettings`. I campi mancanti usano i default dell'app.
- `version` segue il formato semver (`1.0.0`).
- `image_url` è opzionale ma consigliato: se presente deve puntare a un'immagine pubblica (es. GitHub Pages / raw).
- `checksum` è opzionale; se presente è `sha256:` + hash delle impostazioni.
- L'app ignora i temi con id built-in e non aggiorna silenziosamente le
  impostazioni di un tema già installato.
- Se un tema viene rimosso dal catalogo, al successivo sync completo l'app
  elimina le copie non installate e conserva quelle installate come temi locali.
- Quando cambi le impostazioni di un tema pubblicato, incrementa `version`: le
  copie installate si aggiornano al successivo sync solo se cambia la versione.

## Validare e rigenerare il catalogo

Il catalogo è generato dai manifest: non modificare `catalog.json` a mano.

```bash
# verifica (usato dalla CI)
python tools/validate_themes.py --root docs/themes

# rigenera catalog.json e index.json dopo aver aggiunto/modificato un manifest
python tools/validate_themes.py --root docs/themes --write
```

La CI installa `jsonschema` e valida manifest e catalogo sia manualmente sia
contro gli schemi in `schema/`.

### Aggiornare il catalogo dopo una rimozione

Il workflow **Update theme catalog** parte automaticamente a ogni push su
`main` che modifica `docs/themes/**` o `tools/validate_themes.py`. Può anche
essere avviato manualmente:

1. aprire **Actions**;
2. selezionare **Update theme catalog**;
3. premere **Run workflow** sul branch `main`.

Il workflow rigenera `catalog.json` e `index.json` con
`validate_themes.py --write`. Se `main` è protetto apre automaticamente una PR
`chore: update theme catalog`; se il push diretto è consentito aggiorna `main` e
avvia anche il deploy su GitHub Pages.

## Pubblicare un tema

### Dall'app (percorso consigliato)

1. Nel Themes Manager selezionare il tema personale.
2. Menu `⋮` → **Publish theme**.
3. Compilare id, nome, autore, descrizione, versione, tag e preview.
4. **Copy manifest** oppure **Open GitHub issue**.
5. Nell'issue incollare il manifest e, se possibile, allegare la preview, quindi inviare.
   La preview è consigliata ma non obbligatoria.

La GitHub Action `theme-submission.yml` intercetta l'issue, valida il manifest,
crea branch + commit + PR e commenta il link. La PR avvia automaticamente il
workflow `themes.yml` di validazione del catalogo.

> **Nota per i maintainer:** per permettere la creazione automatica delle PR,
> abilitare in *Settings → Actions → General → Workflow permissions* l'opzione
> **Allow GitHub Actions to create and approve pull requests**. Senza questa
> opzione il branch viene comunque creato e l'issue riceve un commento con il
> link per aprire la PR manualmente.

### Con una PR manuale

1. Nel Themes Manager usare **Condividi** o **Esporta** per ottenere il JSON.
2. Aggiungere `docs/themes/<author>/<slug>/theme.json` e l'immagine in
   `docs/themes/images/`.
3. Eseguire `python tools/validate_themes.py --root docs/themes --write`.
4. Aprire la PR; i controlli partono automaticamente.

## Condivisione, QR e import

- Export file: JSON delta.
- Share: link/codice `riplay://theme?...`.
- **Show QR code**: QR con URL catalogo (`?id=...`) per i temi community,
  oppure deep link per i temi personali.
- Import: file, link, QR, URL catalogo con `?id=<theme-id>` o URL diretto a
  `theme.json` (host `fast4x.github.io` / `raw.githubusercontent.com`).


