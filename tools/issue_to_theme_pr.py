#!/usr/bin/env python3
"""Convert a theme submission issue into a manifest ready for a PR.

The issue body is produced by .github/ISSUE_TEMPLATE/theme_submission.yml.
The manifest JSON is the source of truth; issue header fields are used for
display and for the preview attachment.
"""

from __future__ import annotations

import argparse
import json
import os
import re
import subprocess
import sys
import urllib.request
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from validate_themes import ID_RE, SEMVER_RE, dump_json, validate_theme  # noqa: E402

MAX_BODY = 128 * 1024
MAX_IMAGE = 8 * 1024 * 1024
ERROR_FILE = Path("theme-submission-error.txt")


def section(body: str, label: str) -> str:
    pattern = rf"^###\s+{re.escape(label)}\s*$(.*?)(?=^###\s+|\Z)"
    match = re.search(pattern, body, re.MULTILINE | re.DOTALL)
    return match.group(1).strip() if match else ""


def strip_fence(text: str) -> str:
    match = re.search(r"```(?:json)?\s*(.*?)\s*```", text, re.DOTALL | re.IGNORECASE)
    return match.group(1).strip() if match else text.strip()


def slug(value: str, fallback: str) -> str:
    cleaned = re.sub(r"[^a-z0-9]+", "-", value.lower()).strip("-")
    return (cleaned or fallback)[:40]


def find_image_url(text: str) -> str | None:
    for url in re.findall(r"https?://[^\s)\]]+", text):
        if (
            "user-attachments/assets" in url
            or "user-images.githubusercontent.com" in url
            or "private-user-images" in url
        ):
            return url
    return None


def download_image(url: str, target_base: Path) -> Path:
    request = urllib.request.Request(
        url, headers={"User-Agent": "RiPlayThemeBot/1.0"}
    )
    with urllib.request.urlopen(request, timeout=30) as response:
        content_type = response.headers.get_content_type()
        data = response.read(MAX_IMAGE + 1)

    if len(data) > MAX_IMAGE:
        raise ValueError("preview image is larger than 8 MB")

    extension = {
        "image/png": ".png",
        "image/jpeg": ".jpg",
        "image/webp": ".webp",
        "image/gif": ".gif",
    }.get(content_type, ".png")

    target_base.parent.mkdir(parents=True, exist_ok=True)
    target = target_base.with_suffix(extension)
    target.write_bytes(data)
    return target


def fail(errors: list[str]) -> int:
    message = "\n".join(f"- {error}" for error in errors)
    ERROR_FILE.write_text(
        "Automatic theme submission failed:\n\n" + message + "\n\n"
        "Please fix the manifest and open a new issue (or edit this one and ask a maintainer).\n",
        encoding="utf-8",
    )
    for error in errors:
        print(f"error: {error}", file=sys.stderr)
    return 1


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--root", default="docs/themes")
    parser.add_argument("--event", default=os.environ.get("GITHUB_EVENT_PATH"))
    parser.add_argument("--meta", default="theme-submission-meta.json")
    args = parser.parse_args()

    if not args.event:
        return fail(["GITHUB_EVENT_PATH is not set"])

    try:
        event = json.loads(Path(args.event).read_text(encoding="utf-8"))
    except Exception as exc:  # noqa: BLE001
        return fail([f"cannot read event payload: {exc}"])

    issue = event.get("issue") or {}
    body = issue.get("body") or ""
    issue_number = issue.get("number")

    if not body:
        return fail(["the issue body is empty"])
    if len(body.encode("utf-8")) > MAX_BODY:
        return fail(["the issue body is too large"])

    manifest_text = strip_fence(section(body, "theme.json manifest"))
    if not manifest_text:
        return fail(["missing the 'theme.json manifest' section"])

    try:
        theme = json.loads(manifest_text)
    except Exception as exc:  # noqa: BLE001
        return fail([f"manifest is not valid JSON: {exc}"])

    if not isinstance(theme, dict):
        return fail(["manifest must be a JSON object"])

    theme_id = theme.get("id")
    if not isinstance(theme_id, str) or not ID_RE.match(theme_id):
        return fail(["manifest id is invalid"])
    if not isinstance(theme.get("version"), str) or not SEMVER_RE.match(theme["version"]):
        return fail(["manifest version must be semver"])

    errors = validate_theme(theme, Path("theme.json"), None)

    root = Path(args.root)
    if not root.is_dir():
        return fail([f"theme root not found: {root}"])

    # Reject duplicate ids before writing anything.
    for manifest_path in sorted(root.glob("**/theme.json")):
        try:
            existing = json.loads(manifest_path.read_text(encoding="utf-8"))
        except Exception:
            continue
        if existing.get("id") == theme_id:
            errors.append(f"theme id '{theme_id}' already exists in the catalog")
            break

    preview_section = section(body, "Preview image")
    image_url = find_image_url(preview_section)
    if image_url:
        try:
            image_name = theme_id.replace(".", "-")
            preview_path = download_image(image_url, root / "images" / image_name)
            theme["image_url"] = (
                "https://fast4x.github.io/RiPlay/themes/images/" + preview_path.name
            )
        except Exception as exc:  # noqa: BLE001
            errors.append(f"cannot download the preview image: {exc}")
    elif not theme.get("image_url"):
        errors.append("a preview image attachment (or image_url) is required")

    if errors:
        return fail(errors)

    author_slug = slug(str(theme.get("author", "")), "community")
    theme_slug = slug(str(theme.get("name", "")), theme_id.split(".")[-1])
    target = root / author_slug / theme_slug / "theme.json"
    if target.exists():
        return fail([f"manifest path already exists: {target}"])

    dump_json(target, theme)

    validate_script = Path(__file__).resolve().parent / "validate_themes.py"
    result = subprocess.run(
        [sys.executable, str(validate_script), "--root", str(root), "--write"],
        text=True,
        capture_output=True,
    )
    if result.returncode != 0:
        return fail(["catalog validation failed", (result.stderr or result.stdout).strip()])

    branch = "theme/" + slug(theme_id, "theme")
    meta = {
        "id": theme_id,
        "name": str(theme.get("name", "")),
        "branch": branch,
        "pr_title": f"Add theme: {theme.get('name', theme_id)}",
        "manifest": target.as_posix(),
        "preview": preview_path.as_posix() if image_url else None,
        "issue": issue_number,
    }
    dump_json(Path(args.meta), meta)

    output = os.environ.get("GITHUB_OUTPUT")
    if output:
        with open(output, "a", encoding="utf-8") as fh:
            for key, value in meta.items():
                fh.write(f"{key}={value}\n")

    print(json.dumps(meta, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

