# RiPlay Plugin Catalog

**English** · [Italiano](README.it.md)

The plugin catalog is served by GitHub Pages:

```
https://fast4x.github.io/RiPlay/plugins/index.json
```

The app downloads it at most every 6 hours (with `ETag`) and merges three
independent sources:

| Source | Meaning |
|---|---|
| this catalog | plugins that exist and where to download them |
| `PackageManager` | plugins actually installed on the device |
| app settings | plugins enabled by the user |

Per-build availability is **not** in the catalog: it is decided by the app
(see [protocol.md](protocol.md)). A plugin whose protocol is not supported by
the running build is simply not shown, so the FOSS build never manages
Music Vault while still managing plugins that it supports.

## Structure

```
docs/plugins/
  index.json                     generated catalog (do not edit by hand)
  schema/plugin.schema.json      manifest JSON Schema
  schema/index.schema.json       catalog JSON Schema
  protocol.md                    generic discovery/IPC contract
  <author>/<slug>/plugin.json    plugin manifest (source of truth)
  images/<icon>.png              optional icons hosted here
```

## Manifest format

```json
{
  "schemaVersion": 1,
  "id": "musicvault",
  "name": "Music Vault",
  "author": "fast4x",
  "author_url": "https://github.com/fast4x",
  "description": "Keeps a personal copy of tracks and thumbnails in a local vault.",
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
  "desktop": {
    "windows": {
      "url": "https://github.com/fast4x/MusicVault/releases/download/v{version}/MusicVault-desktop-{version}.zip",
      "sha256": "sha256:<64 hex chars>",
      "sizeBytes": 8571
    },
    "linux": { "...": "same structure" },
    "macos": { "...": "same structure" }
  },
  "tags": ["download", "offline", "media"]
}
```

### Rules

- `id` must be unique and match `^[a-z0-9][a-z0-9._-]{2,63}$`.
- `id` is the key used by the app to remember "enabled", so never rename it.
- `protocol` must be one of the protocols known to the app. The Intent action is
  **not** declared here: it is derived from the protocol (see [protocol.md](protocol.md)).
- `package` must be the real `applicationId` of the plugin APK. A plugin built
  with a variant suffix (e.g. `com.musicvault.app.debug`) is matched to this
  entry as the same plugin, so it never shows up twice.
- `version` + `versionCode` must match the published APK: they are what the app
  compares against `PackageManager` to detect updates. Declare both or neither.
- `apk.url` must be `https`, on an allowed host (`github.com`,
  `objects.githubusercontent.com`, `fast4x.github.io`,
  `raw.githubusercontent.com`) and point to a `.apk`. The `{version}` placeholder
  is allowed and resolves to the manifest `version`.
- `apk.sha256` is **mandatory** whenever `apk` is present. It is verified before
  the system installer is opened.
- `desktop` is optional and declares per-platform desktop artifacts (`windows`,
  `linux`, `macos`): `url` must be HTTPS on an allowed host and point to a ZIP,
  `sha256` is mandatory (`sha256:` + 64 hex) and `sizeBytes` is a positive
  integer. RiPlay desktop downloads the ZIP, verifies size and SHA-256 and
  extracts it to `~/.riplay/plugins/<id>/` (zip-slip protection). A manifest may
  declare `desktop` without `apk`/`package`.
- A manifest **without** `apk`/`version` is valid: it is a catalog-only entry
  (distribution handled elsewhere, e.g. a store) and the app offers "Get",
  which opens `repo_url`.
- `description` is free text, max 280 characters. Keep it short: it is shown in
  the settings card for every language.
- `icon_url` is optional. If hosted here it must live under `docs/plugins/images/`.
  When absent, the app uses the installed plugin's real icon.
- No secrets, no signed URLs, no per-user data.

## Protocols and builds

| Protocol | `full` | `foss` | Notes |
|---|---|---|---|
| `musicvault` | yes | no | external APK with bundled Python runtime |
| `maintenance` | planned | planned | reserved id; add it to the flavor config when its integration lands |

Do not add a protocol to a build that does not implement it: the validator only
knows protocol ids, the app decides per flavor through
`availablePluginProtocols`. Keep the table above, `PROTOCOL_FLAVORS` in
`tools/validate_plugins.py` and the app enum in sync.

## Validate and regenerate the catalog

The catalog is generated from manifests: do not edit `index.json` by hand.

```bash
# validate (used by CI)
python tools/validate_plugins.py --root docs/plugins

# regenerate index.json after adding/editing a manifest
python tools/validate_plugins.py --root docs/plugins --write
```

CI installs `jsonschema` and validates manifests and catalog both manually and
against the schemas in `schema/`.

### Update the catalog

The **Update plugin catalog** workflow runs automatically on every push to `main`
that changes `docs/plugins/**` or `tools/validate_plugins.py`. It can also be
started manually from **Actions**. It regenerates `index.json` and pushes it (or
opens a `chore: update plugin catalog` PR when `main` is protected), then triggers
the Pages deployment.

## Adding a plugin

1. Add `docs/plugins/<author>/<slug>/plugin.json`.
2. For an `apk.url` with `{version}`, bump `version`/`versionCode` and `sha256`
   together with the plugin release.
3. Run `python tools/validate_plugins.py --root docs/plugins --write`.
4. Open the PR using the `plugin_submission` template; checks start automatically.

## Install and removal policy

- **full**: the app downloads the APK, verifies `sha256` and opens the system
  installer. Updates use the same path.
- **foss**: no in-app APK installation (`REQUEST_INSTALL_PACKAGES` is not
  declared). The user gets a "Get" action that opens `repo_url`; plugins that
  are already installed can still be enabled, opened and removed.
- Removal always goes through the Android uninstall dialog. The app never
  installs or removes anything silently.
- **desktop**: plugins are isolated sidecar processes installed in
  `~/.riplay/plugins/<id>/` and enabled/disabled from **Settings → Plugins**.
  Remote ZIP installation requires HTTPS, an allowed host (GitHub /
  `fast4x.github.io`), a matching size and SHA-256, and runs only after an
  explicit user confirmation. Uninstall removes the plugin folder; the Music
  Vault folder is user data and is never touched by plugin removal.
