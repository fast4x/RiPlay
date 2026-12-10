# RiPlay plugin protocol (v1)

Host-side contract between RiPlay and an external plugin app. The full story of a
single protocol (extras, delivery modes, error codes) belongs to that protocol's
documentation, e.g. [MusicVault PROTOCOL.md](https://github.com/fast4x/MusicVault/blob/main/PROTOCOL.md).

This folder describes the **generic discovery handshake** shared by every plugin:
it is what lets RiPlay find plugins without knowing them in advance.

## Two layers, do not mix them

| Layer | Lives in | Purpose |
|---|---|---|
| **Manifest** | `docs/plugins/<author>/<slug>/plugin.json` | catalog metadata: name, version, APK URL, checksum |
| **Protocol** | the plugin APK (Intent extras, replies) | runtime IPC between RiPlay and the plugin |

The manifest never declares an Intent action. **Actions are derived by RiPlay from
the protocol id**, so a remote catalog cannot make the host query arbitrary intents.

## Discovery

RiPlay queries:

```
it.fast4x.riplay.plugin.action.EXTENSION
```

with `PackageManager.queryIntentServices(..., GET_META_DATA)`. Every exported
service that answers must also declare these metadata:

```xml
<service
    android:name=".MyPluginService"
    android:exported="true">

    <intent-filter>
        <action android:name="it.fast4x.riplay.plugin.action.EXTENSION" />
    </intent-filter>

    <meta-data android:name="it.fast4x.riplay.plugin.ID"
               android:value="myplugin" />
    <meta-data android:name="it.fast4x.riplay.plugin.PROTOCOL"
               android:value="maintenance" />
    <meta-data android:name="it.fast4x.riplay.plugin.PROTOCOL_VERSION"
               android:value="1" />
</service>
```

Rules:

- a service without a valid `PROTOCOL` is ignored (the action alone is not identity);
- `META_ID` is the stable plugin identity. When a plugin is not in the catalog,
  RiPlay uses `META_ID` as the enable/disable key; if it is missing, it falls
  back to the protocol id (e.g. `musicvault`), then to the package name;
- `PROTOCOL` must be one of the protocols known to the app build;
- `PROTOCOL_VERSION` must be inside the range accepted by the host for that protocol;
- one app may expose several services, one per protocol; RiPlay groups them by package;
- the app must be a normal, launchable Android app: RiPlay shows the real package,
  version and repo link, and the user must explicitly enable it.

### Legacy: MusicVault

MusicVault v1 predates this convention and is kept working unchanged:

```
com.musicvault.action.ENQUEUE / com.musicvault.action.CANCEL
com.musicvault.action.RESULT_STARTED / RESULT_PROGRESS / RESULT_COMPLETED / RESULT_FAILED
```

RiPlay discovers it through those actions and treats it as `protocol = musicvault`.
New MusicVault releases may additionally declare the `EXTENSION` action + metadata:
the host prefers the modern entry point and falls back to the legacy one.

## Request

```kotlin
Intent(ACTION_EXTENSION).apply {
    setClassName(pluginPackage, serviceClassName)
    putExtra("protocol", "maintenance")
    putExtra("protocol_version", 1)
    putExtra("op", "enqueue")          // or "cancel"
    putExtra("request_id", uuid)       // echoed back in every reply
    putExtra("callback_package", context.packageName)
    // protocol-specific extras follow (song id, url, target dir, ...)
}
startForegroundService(intent)         // explicit intent: allowed on Android 12+
```

`op` exists because the generic action cannot carry the operation in its name.
`request_id` is mandatory: it is how RiPlay correlates replies and rejects stale ones.

## Replies

The plugin broadcasts back with an explicit `setPackage(callbackPackage)`:

```
it.fast4x.riplay.plugin.action.RESULT_STARTED
it.fast4x.riplay.plugin.action.RESULT_PROGRESS
it.fast4x.riplay.plugin.action.RESULT_COMPLETED
it.fast4x.riplay.plugin.action.RESULT_FAILED
```

Every reply repeats `protocol`, `request_id` and `protocol_version`.
RiPlay sanitizes every incoming string (file names, URIs) before touching the
filesystem and ignores replies for unknown or completed requests.

## Version negotiation

- `protocol_version` is sent in the request and echoed in the reply.
- A host that does not know a protocol version ignores the reply instead of guessing.
- Breaking changes bump `protocolVersion` in the manifest **and** the accepted range
  in the app; both sides can then coexist during the migration.

## Security model (host side)

1. no dynamic code loading: the plugin runs in its own process/APK;
2. protocol ids are a compile-time whitelist, never taken from the catalog;
3. only `https` URLs and an allowlist of hosts for APK/icon downloads;
4. `sha256` of the APK is verified before handing it to the system installer;
5. install/uninstall always go through the system UI, with an explicit user action;
6. the catalog only advertises packages: the user still has to enable the plugin.

## Checklist for a new protocol

1. define the extras and the reply payload (document them in the plugin repo);
2. add the protocol id to the app enum and to `PROTOCOL_FLAVORS` in
   `tools/validate_plugins.py`;
3. declare `availablePluginProtocols` in the flavor source sets that really
   implement it (`androidFull`, `androidFoss`);
4. add the manifest `<queries><intent><action .../></intent></queries>` entry for
   the builds that support it (package visibility on Android 11+);
5. publish the plugin manifest under `docs/plugins/<author>/<slug>/plugin.json`.
