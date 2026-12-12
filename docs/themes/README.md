# RiPlay Theme Catalog

**English** · [Italiano](README.it.md)

The theme catalog is served by GitHub Pages:

```
https://fast4x.github.io/RiPlay/themes/catalog.json   (v2, recommended)
https://fast4x.github.io/RiPlay/themes/index.json    (legacy, fallback)
```

The app downloads the catalog at most every 6 hours (with ETag) and shows in
**Community** all themes from the remote catalog, including installed ones (with
a status indicator). Built-in themes remain separate.

## Structure

```
docs/themes/
  catalog.json                 v2 catalog generated from manifests
  index.json                   legacy fallback
  schema/catalog.schema.json   catalog JSON Schema
  schema/theme.schema.json     manifest JSON Schema
  <author>/<slug>/theme.json   theme manifest (source of truth)
  images/<preview>.png         previews
```

## `theme.json` format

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

### Rules

- `id` must be unique and must not match a built-in theme
  (`aura`, `deck`, `zen`, `noir`, `prism`, `groove`, `studio`).
- `settings` is a **delta**: it contains only the fields that differ from the
  `AppearanceSettings` defaults. Missing fields use the app defaults.
- `version` follows semver (`1.0.0`).
- `image_url` is optional but recommended: if present, it must point to a public
  image (e.g. GitHub Pages / raw).
- `checksum` is optional; if present it is `sha256:` + the settings hash.
- The app ignores themes with a built-in id and does not silently update the
  settings of an already installed theme.
- If a theme is removed from the catalog, the next full sync deletes uninstalled
  copies and keeps installed ones as local themes.
- When you change a published theme’s settings, bump `version`: installed copies
  are updated on the next sync only when the catalog version changes.

## Validate and regenerate the catalog

The catalog is generated from manifests: do not edit `catalog.json` by hand.

```bash
# validate (used by CI)
python tools/validate_themes.py --root docs/themes

# regenerate catalog.json and index.json after adding/editing a manifest
python tools/validate_themes.py --root docs/themes --write
```

CI installs `jsonschema` and validates manifests and catalog both manually and
against the schemas in `schema/`.

### Update the catalog after a removal

The **Update theme catalog** workflow runs automatically on every push to
`main` that changes `docs/themes/**` or `tools/validate_themes.py`. It can also
be started manually:

1. open **Actions**;
2. select **Update theme catalog**;
3. click **Run workflow** on the `main` branch.

The workflow regenerates `catalog.json` and `index.json` with
`validate_themes.py --write`. If `main` is protected it automatically opens a
`chore: update theme catalog` PR; if direct pushes are allowed it updates `main`
and also triggers the GitHub Pages deployment.

## Publishing a theme

### From the app (recommended)

1. In the Themes Manager, select your personal theme.
2. Open the `⋮` menu → **Publish theme**.
3. Fill in id, name, author, description, version, tags and preview.
4. Use **Copy manifest** or **Open GitHub issue**.
5. In the issue, paste the manifest and, if possible, attach the preview, then
   submit. The preview is recommended but optional.

The `theme-submission.yml` GitHub Action picks up the issue, validates the
manifest, creates a branch + commit + PR and comments the link. The PR
automatically starts the `themes.yml` catalog validation workflow.

> **Maintainer note:** to allow automatic PR creation, enable
> *Settings → Actions → General → Workflow permissions* →
> **Allow GitHub Actions to create and approve pull requests**. Without this
> option the branch is still created and the issue receives a comment with the
> link to open the PR manually.

### With a manual PR

1. In the Themes Manager, use **Share** or **Export** to get the JSON.
2. Add `docs/themes/<author>/<slug>/theme.json` and the image under
   `docs/themes/images/`.
3. Run `python tools/validate_themes.py --root docs/themes --write`.
4. Open the PR; checks start automatically.

## Sharing, QR and import

- Export file: delta JSON.
- Share: `riplay://theme?...` link/code.
- **Show QR code**: QR with the catalog URL (`?id=...`) for community themes,
  or a deep link for personal themes.
- Import: file, link, QR, catalog URL with `?id=<theme-id>` or a direct
  `theme.json` URL (hosts `fast4x.github.io` / `raw.githubusercontent.com`).
