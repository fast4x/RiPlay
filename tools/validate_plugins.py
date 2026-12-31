#!/usr/bin/env python3
"""Validate (and optionally regenerate) the RiPlay plugin catalog.

Usage:
  python tools/validate_plugins.py --root docs/plugins
  python tools/validate_plugins.py --root docs/plugins --write
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from datetime import datetime, timezone
from pathlib import Path
from urllib.parse import urlsplit

ID_RE = re.compile(r"^[a-z0-9][a-z0-9._-]{2,63}$")
SEMVER_RE = re.compile(r"^\d+\.\d+\.\d+$")
TAG_RE = re.compile(r"^[a-z0-9-]{1,24}$")
SHA256_RE = re.compile(r"^sha256:[a-f0-9]{64}$")
PACKAGE_RE = re.compile(r"^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z][a-zA-Z0-9_]*)+$")

# Protocols known to the app. Per-build availability is decided by the app code
# (PluginProtocol enum + availablePluginProtocols in each flavor source set):
# here it only documents the ecosystem and rejects unknown protocols.
# Keep this table in sync with docs/plugins/README.md.
PROTOCOL_FLAVORS: dict[str, tuple[str, ...]] = {
    "musicvault": ("full",),
    "maintenance": ("full", "foss"),
}

APK_URL_HOSTS = {
    "github.com",
    "objects.githubusercontent.com",
    "fast4x.github.io",
    "raw.githubusercontent.com",
}
ICON_URL_PREFIX = "https://fast4x.github.io/RiPlay/plugins/"

REQUIRED_FIELDS = (
    "schemaVersion",
    "id",
    "name",
    "author",
    "description",
    "protocol",
    "protocolVersion",
    "repo_url",
)

DESKTOP_PLATFORMS = ("windows", "linux", "macos")


def load_json(path: Path):
    with path.open("r", encoding="utf-8") as fh:
        return json.load(fh)


def dump_json(path: Path, value) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8", newline="\n") as fh:
        json.dump(value, fh, ensure_ascii=False, indent=2)
        fh.write("\n")


def schema_validator(schema_path: Path):
    try:
        import jsonschema  # type: ignore
    except Exception:
        return None
    if not schema_path.is_file():
        return None
    schema = load_json(schema_path)
    cls = getattr(jsonschema, "Draft202012Validator", None)
    if cls is None:
        return None
    return cls(schema)


def is_https_url(value: str) -> bool:
    if not isinstance(value, str) or not value.startswith("https://"):
        return False
    return bool(urlsplit(value).hostname)


def validate_https_url(field: str, value, path: Path, hosts: set[str] | None = None) -> list[str]:
    if not is_https_url(value):
        return [f"{path}: {field} must be an https URL"]
    if hosts is not None:
        host = urlsplit(value).hostname or ""
        if host not in hosts:
            allowed = ", ".join(sorted(hosts))
            return [f"{path}: {field} host '{host}' is not allowed (allowed: {allowed})"]
    return []


def validate_apk(plugin: dict, path: Path) -> list[str]:
    apk = plugin.get("apk")
    if apk is None:
        # Install metadata is optional: catalog-only entries are valid and the
        # app falls back to repo_url ("Get" button).
        return []
    if not isinstance(apk, dict):
        return [f"{path}: apk must be an object"]

    errors: list[str] = []
    url = apk.get("url")
    resolved = url.replace("{version}", "0.0.0") if isinstance(url, str) else url
    errors.extend(validate_https_url("apk.url", resolved, path, APK_URL_HOSTS))

    if isinstance(resolved, str):
        clean_path = urlsplit(resolved).path.lower()
        if not clean_path.endswith(".apk"):
            errors.append(f"{path}: apk.url must point to a .apk file")

    if "{version}" in str(url) and not isinstance(plugin.get("version"), str):
        errors.append(f"{path}: apk.url uses {{version}} but 'version' is missing")

    sha = apk.get("sha256")
    if not isinstance(sha, str) or not SHA256_RE.match(sha):
        errors.append(f"{path}: apk.sha256 must be 'sha256:' + 64 hex chars")

    size = apk.get("sizeBytes")
    if size is not None and (not isinstance(size, int) or isinstance(size, bool) or size <= 0):
        errors.append(f"{path}: apk.sizeBytes must be a positive integer")

    return errors


def validate_desktop(plugin: dict, path: Path) -> list[str]:
    desktop = plugin.get("desktop")
    if desktop is None:
        return []
    if not isinstance(desktop, dict) or not desktop:
        return [f"{path}: desktop must be a non-empty object"]
    errors: list[str] = []
    unknown = sorted(set(desktop) - set(DESKTOP_PLATFORMS))
    if unknown:
        errors.append(f"{path}: desktop has unknown platform(s): {', '.join(unknown)}")
    for platform in DESKTOP_PLATFORMS:
        artifact = desktop.get(platform)
        if artifact is None:
            continue
        if not isinstance(artifact, dict):
            errors.append(f"{path}: desktop.{platform} must be an object")
            continue
        url = artifact.get("url")
        resolved = url.replace("{version}", "0.0.0") if isinstance(url, str) else url
        errors.extend(validate_https_url(f"desktop.{platform}.url", resolved, path, APK_URL_HOSTS))
        if isinstance(resolved, str):
            clean_path = urlsplit(resolved).path.lower()
            if not clean_path.endswith(".zip"):
                errors.append(f"{path}: desktop.{platform}.url must point to a .zip file")
        if "{version}" in str(url) and not isinstance(plugin.get("version"), str):
            errors.append(
                f"{path}: desktop.{platform}.url uses {{version}} but 'version' is missing"
            )
        sha = artifact.get("sha256")
        if not isinstance(sha, str) or not SHA256_RE.match(sha):
            errors.append(
                f"{path}: desktop.{platform}.sha256 must be 'sha256:' + 64 hex chars"
            )
        size = artifact.get("sizeBytes")
        if size is not None and (
            not isinstance(size, int) or isinstance(size, bool) or size <= 0
        ):
            errors.append(f"{path}: desktop.{platform}.sizeBytes must be a positive integer")
    return errors


def validate_plugin(plugin: dict, path: Path, validator) -> list[str]:
    errors: list[str] = []

    for key in REQUIRED_FIELDS:
        if key not in plugin:
            errors.append(f"{path}: missing required field '{key}'")

    if plugin.get("schemaVersion") != 1:
        errors.append(f"{path}: schemaVersion must be 1")

    plugin_id = plugin.get("id")
    if not isinstance(plugin_id, str) or not ID_RE.match(plugin_id):
        errors.append(f"{path}: invalid id (must match {ID_RE.pattern})")

    for field in ("name", "author", "description"):
        value = plugin.get(field)
        if not isinstance(value, str) or not value.strip():
            errors.append(f"{path}: {field} must be a non-empty string")

    description = plugin.get("description")
    if isinstance(description, str) and len(description) > 280:
        errors.append(f"{path}: description is longer than 280 characters")

    protocol = plugin.get("protocol")
    if not isinstance(protocol, str) or protocol not in PROTOCOL_FLAVORS:
        known = ", ".join(sorted(PROTOCOL_FLAVORS))
        errors.append(f"{path}: unknown protocol {protocol!r} (known: {known})")

    protocol_version = plugin.get("protocolVersion")
    if (
        not isinstance(protocol_version, int)
        or isinstance(protocol_version, bool)
        or protocol_version < 1
    ):
        errors.append(f"{path}: protocolVersion must be an integer >= 1")

    package = plugin.get("package")
    if package is not None:
        if not isinstance(package, str) or not PACKAGE_RE.match(package):
            errors.append(f"{path}: package must be a valid Android application id")
    elif "apk" in plugin:
        errors.append(f"{path}: package is required when apk is present")
    elif "desktop" not in plugin:
        errors.append(f"{path}: package is required")

    for field in ("repo_url", "author_url"):
        value = plugin.get(field)
        if value is not None:
            errors.extend(validate_https_url(field, value, path))

    if "icon_url" in plugin:
        errors.extend(validate_https_url("icon_url", plugin.get("icon_url"), path))

    version = plugin.get("version")
    if version is not None and (not isinstance(version, str) or not SEMVER_RE.match(version)):
        errors.append(f"{path}: version must be semver (e.g. 1.0.0)")

    version_code = plugin.get("versionCode")
    if version_code is not None and (
        not isinstance(version_code, int) or isinstance(version_code, bool) or version_code < 1
    ):
        errors.append(f"{path}: versionCode must be an integer >= 1")

    if ("version" in plugin) != ("versionCode" in plugin):
        errors.append(f"{path}: version and versionCode must be declared together")

    min_sdk = plugin.get("minAndroidSdk")
    if min_sdk is not None and (
        not isinstance(min_sdk, int) or isinstance(min_sdk, bool) or min_sdk < 21
    ):
        errors.append(f"{path}: minAndroidSdk must be an integer >= 21")

    min_app = plugin.get("minRiPlayVersionCode")
    if min_app is not None and (
        not isinstance(min_app, int) or isinstance(min_app, bool) or min_app < 0
    ):
        errors.append(f"{path}: minRiPlayVersionCode must be an integer >= 0")

    tags = plugin.get("tags", [])
    if not isinstance(tags, list) or not all(
        isinstance(tag, str) and TAG_RE.match(tag) for tag in tags
    ):
        errors.append(f"{path}: tags must be a list of lowercase slugs")
    elif len(tags) > 12:
        errors.append(f"{path}: at most 12 tags are allowed")

    errors.extend(validate_apk(plugin, path))
    errors.extend(validate_desktop(plugin, path))

    if validator is not None:
        for err in sorted(validator.iter_errors(plugin), key=lambda e: list(e.path)):
            errors.append(f"{path}: schema: {err.message}")

    return errors


def validate_icon(plugin: dict, root: Path, manifest: Path) -> list[str]:
    icon_url = plugin.get("icon_url")
    if not isinstance(icon_url, str) or not icon_url.startswith(ICON_URL_PREFIX):
        return []
    # La query (es. ?v=2) serve a invalidare la cache: per la verifica locale
    # va ignorata.
    url_path = urlsplit(icon_url).path
    prefix_path = urlsplit(ICON_URL_PREFIX).path
    candidate = root / url_path[len(prefix_path):]
    if not candidate.is_file():
        return [f"{manifest}: icon not found: {candidate}"]
    return []


def catalog_entry(plugin: dict, manifest: Path, root: Path) -> dict:
    entry = {k: v for k, v in plugin.items()}
    entry["manifest"] = manifest.relative_to(root).as_posix()
    return entry


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", default="docs/plugins")
    parser.add_argument("--write", action="store_true", help="regenerate index.json")
    args = parser.parse_args()

    root = Path(args.root)
    if not root.is_dir():
        print(f"error: plugin root not found: {root}", file=sys.stderr)
        return 2

    plugin_validator = schema_validator(root / "schema" / "plugin.schema.json")
    index_validator = schema_validator(root / "schema" / "index.schema.json")

    errors: list[str] = []
    entries: list[dict] = []
    seen_ids: dict[str, Path] = {}

    manifests = sorted(root.glob("**/plugin.json"))
    if not manifests:
        print(f"error: no plugin.json manifests found under {root}", file=sys.stderr)
        return 1

    for manifest in manifests:
        try:
            plugin = load_json(manifest)
        except Exception as exc:  # noqa: BLE001
            errors.append(f"{manifest}: invalid JSON: {exc}")
            continue

        errors.extend(validate_plugin(plugin, manifest, plugin_validator))
        errors.extend(validate_icon(plugin, root, manifest))

        plugin_id = plugin.get("id")
        if isinstance(plugin_id, str):
            if plugin_id in seen_ids:
                errors.append(
                    f"{manifest}: duplicate id '{plugin_id}' (also in {seen_ids[plugin_id]})"
                )
            else:
                seen_ids[plugin_id] = manifest

        entries.append(catalog_entry(plugin, manifest, root))

    entries.sort(key=lambda item: item.get("id", ""))

    catalog = {
        "schemaVersion": 1,
        "generatedAt": datetime.now(timezone.utc)
        .replace(microsecond=0)
        .isoformat()
        .replace("+00:00", "Z"),
        "plugins": entries,
    }

    if index_validator is not None:
        for err in sorted(index_validator.iter_errors(catalog), key=lambda e: list(e.path)):
            errors.append(f"index: schema: {err.message}")

    index_path = root / "index.json"

    if not args.write:
        try:
            existing = load_json(index_path)
        except Exception as exc:  # noqa: BLE001
            errors.append(f"{index_path}: cannot read catalog: {exc}")
        else:
            if existing.get("schemaVersion") != 1:
                errors.append(f"{index_path}: schemaVersion must be 1")
            if existing.get("plugins") != entries:
                errors.append(
                    f"{index_path}: catalog is out of date. "
                    f"Run: python tools/validate_plugins.py --root {root} --write"
                )

    if errors:
        for err in errors:
            print(f"error: {err}", file=sys.stderr)
        print(f"\n{len(errors)} error(s) found.", file=sys.stderr)
        return 1

    if args.write:
        if index_path.is_file():
            try:
                old = load_json(index_path)
                if old.get("plugins") == entries and isinstance(old.get("generatedAt"), str):
                    catalog["generatedAt"] = old["generatedAt"]
            except Exception:
                pass
        dump_json(index_path, catalog)
        print(f"wrote {index_path} ({len(entries)} plugin(s))")
    else:
        print(f"OK: {len(entries)} plugin(s) validated")
        for entry in entries:
            flavors = "/".join(PROTOCOL_FLAVORS.get(entry.get("protocol"), ()))
            print(
                f"  {entry.get('id', '?'):<20} "
                f"protocol={entry.get('protocol')} flavors={flavors or '?'}"
            )

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
