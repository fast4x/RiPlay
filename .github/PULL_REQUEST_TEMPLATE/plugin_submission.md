## Plugin submission

- Plugin id:
- Plugin name:
- Protocol:
- Version / versionCode:
- Package:

### Checklist

- [ ] Added `docs/plugins/<author>/<slug>/plugin.json`
- [ ] Ran `python tools/validate_plugins.py --root docs/plugins --write`
- [ ] Ran `python tools/validate_plugins.py --root docs/plugins`
- [ ] The id is unique and will not be renamed (it is the enable/disable key)
- [ ] `package` matches the real APK `applicationId`
- [ ] `version` / `versionCode` match the published APK
- [ ] `apk.sha256` matches the published artifact
- [ ] `apk.url` points to an immutable release asset
- [ ] `protocol` is known to the app and implemented by the target build(s)
- [ ] Tested the plugin with RiPlay (enable, run, update, remove)

### Notes

Add any relevant notes, screenshots or changelog here.
