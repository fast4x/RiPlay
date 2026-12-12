#!/usr/bin/env python3
"""Validate (and optionally regenerate) the RiPlay theme catalog.

Usage:
  python tools/validate_themes.py --root docs/themes
  python tools/validate_themes.py --root docs/themes --write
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
CHECKSUM_RE = re.compile(r"^sha256:[a-f0-9]{64}$")

REQUIRED_FIELDS = ("id", "name", "author", "version", "settings")
BUILTIN_IDS = {"aura", "deck", "zen", "noir", "prism", "groove", "studio"}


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
    schema = load_json(schema_path)
    cls = getattr(jsonschema, "Draft202012Validator", None)
    if cls is None:
        return None
    return cls(schema)


def validate_theme(theme: dict, path: Path, validator) -> list[str]:
    errors: list[str] = []

    for key in REQUIRED_FIELDS:
        if key not in theme:
            errors.append(f"{path}: missing required field '{key}'")

    if not isinstance(theme.get("id"), str) or not ID_RE.match(theme.get("id", "")):
        errors.append(f"{path}: invalid id (must match {ID_RE.pattern})")
    if theme.get("id") in BUILTIN_IDS:
        errors.append(f"{path}: id '{theme.get('id')}' is reserved for a built-in theme")

    if not isinstance(theme.get("name"), str) or not theme.get("name", "").strip():
        errors.append(f"{path}: name must be a non-empty string")
    if not isinstance(theme.get("author"), str) or not theme.get("author", "").strip():
        errors.append(f"{path}: author must be a non-empty string")

    version = theme.get("version")
    if not isinstance(version, str) or not SEMVER_RE.match(version):
        errors.append(f"{path}: version must be semver (e.g. 1.0.0)")

    tags = theme.get("tags", [])
    if not isinstance(tags, list) or not all(isinstance(t, str) and TAG_RE.match(t) for t in tags):
        errors.append(f"{path}: tags must be a list of lowercase slugs")
    elif len(tags) > 12:
        errors.append(f"{path}: at most 12 tags are allowed")

    if not isinstance(theme.get("settings"), dict):
        errors.append(f"{path}: settings must be an object (delta of AppearanceSettings)")

    checksum = theme.get("checksum")
    if checksum is not None and (not isinstance(checksum, str) or not CHECKSUM_RE.match(checksum)):
        errors.append(f"{path}: checksum must be 'sha256:' + 64 hex chars")

    for url_field in ("image_url", "author_url", "share_url"):
        value = theme.get(url_field)
        if value is not None and (not isinstance(value, str) or not value.startswith("https://")):
            errors.append(f"{path}: {url_field} must be an https URL")

    if validator is not None:
        for err in sorted(validator.iter_errors(theme), key=lambda e: list(e.path)):
            errors.append(f"{path}: schema: {err.message}")

    return errors


def validate_preview(theme: dict, root: Path, manifest: Path) -> list[str]:
    image_url = theme.get("image_url")
    if not isinstance(image_url, str):
        return []
    prefix = "https://fast4x.github.io/RiPlay/themes/"
    if not image_url.startswith(prefix):
        return []
    # La query (es. ?v=2) serve a invalidare la cache di Coil/Pages:
    # per la verifica locale va ignorata.
    url_path = urlsplit(image_url).path
    prefix_path = urlsplit(prefix).path
    candidate = root / url_path[len(prefix_path):]
    if not candidate.is_file():
        return [f"{manifest}: preview image not found: {candidate}"]
    return []


def catalog_entry(theme: dict, manifest: Path, root: Path) -> dict:
    entry = {k: v for k, v in theme.items()}
    entry["manifest"] = manifest.relative_to(root).as_posix()
    return entry


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", default="docs/themes")
    parser.add_argument("--write", action="store_true", help="regenerate catalog.json and index.json")
    args = parser.parse_args()

    root = Path(args.root)
    if not root.is_dir():
        print(f"error: theme root not found: {root}", file=sys.stderr)
        return 2

    theme_validator = schema_validator(root / "schema" / "theme.schema.json")
    catalog_validator = schema_validator(root / "schema" / "catalog.schema.json")

    errors: list[str] = []
    entries: list[dict] = []
    seen_ids: dict[str, Path] = {}

    manifests = sorted(root.glob("**/theme.json"))
    if not manifests:
        print(f"error: no theme.json manifests found under {root}", file=sys.stderr)
        return 1

    for manifest in manifests:
        try:
            theme = load_json(manifest)
        except Exception as exc:  # noqa: BLE001
            errors.append(f"{manifest}: invalid JSON: {exc}")
            continue

        errors.extend(validate_theme(theme, manifest, theme_validator))
        errors.extend(validate_preview(theme, root, manifest))

        theme_id = theme.get("id")
        if isinstance(theme_id, str):
            if theme_id in seen_ids:
                errors.append(f"{manifest}: duplicate id '{theme_id}' (also in {seen_ids[theme_id]})")
            else:
                seen_ids[theme_id] = manifest

        entries.append(catalog_entry(theme, manifest, root))

    entries.sort(key=lambda item: item.get("id", ""))

    catalog = {
        "schemaVersion": 2,
        "generatedAt": datetime.now(timezone.utc).replace(microsecond=0).isoformat().replace("+00:00", "Z"),
        "themes": entries,
    }
    legacy = {"themes": [{k: v for k, v in e.items() if k != "manifest"} for e in entries]}

    if catalog_validator is not None:
        for err in sorted(catalog_validator.iter_errors(catalog), key=lambda e: list(e.path)):
            errors.append(f"catalog: schema: {err.message}")

    catalog_path = root / "catalog.json"
    index_path = root / "index.json"

    if not args.write:
        try:
            existing = load_json(catalog_path)
        except Exception as exc:  # noqa: BLE001
            errors.append(f"{catalog_path}: cannot read catalog: {exc}")
        else:
            if existing.get("schemaVersion") != 2:
                errors.append(f"{catalog_path}: schemaVersion must be 2")
            if existing.get("themes") != entries:
                errors.append(
                    f"{catalog_path}: catalog is out of date. Run: python tools/validate_themes.py --root {root} --write"
                )

        try:
            existing_index = load_json(index_path)
        except Exception as exc:  # noqa: BLE001
            errors.append(f"{index_path}: cannot read legacy index: {exc}")
        else:
            if existing_index.get("themes") != legacy["themes"]:
                errors.append(
                    f"{index_path}: legacy index is out of date. Run: python tools/validate_themes.py --root {root} --write"
                )

    if errors:
        for err in errors:
            print(f"error: {err}", file=sys.stderr)
        print(f"\n{len(errors)} error(s) found.", file=sys.stderr)
        return 1

    if args.write:
        if catalog_path.is_file():
            try:
                old = load_json(catalog_path)
                if old.get("themes") == entries and isinstance(old.get("generatedAt"), str):
                    catalog["generatedAt"] = old["generatedAt"]
            except Exception:
                pass
        dump_json(catalog_path, catalog)
        dump_json(index_path, legacy)
        print(f"wrote {catalog_path} and {index_path} ({len(entries)} theme(s))")
    else:
        print(f"OK: {len(entries)} theme(s) validated")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())

