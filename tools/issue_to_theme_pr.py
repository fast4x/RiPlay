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
MAX_MANIFEST = 256 * 1024
MAX_IMAGE = 8 * 1024 * 1024
ERROR_FILE = Path("theme-submission-error.txt")

HEADING_RE = re.compile(r"^(#{2,6})\s+(.+?)\s*$", re.MULTILINE)
FENCE_RE = re.compile(r"```.*?```", re.DOTALL)


def normalize_heading(value: str) -> str:
    return re.sub(r"[^a-z0-9]+", " ", value.lower()).strip()


def parse_sections(body: str) -> dict[str, str]:
    fences = [(match.start(), match.end()) for match in FENCE_RE.finditer(body)]

    def in_fence(position: int) -> bool:
        return any(start <= position < end for start, end in fences)

    headings = [match for match in HEADING_RE.finditer(body) if not in_fence(match.start())]
    sections: dict[str, str] = {}
    for index, match in enumerate(headings):
        start = match.end()
        end = headings[index + 1].start() if index + 1 < len(headings) else len(body)
        sections[normalize_heading(match.group(2))] = body[start:end].strip()
    return sections


def section(body: str, label: str) -> str:
    sections = parse_sections(body)
    key = normalize_heading(label)
    if key in sections:
        return sections[key]
    # GitHub issue forms append "(optional)" to optional field labels.
    for name, value in sections.items():
        if name.startswith(key + " "):
            return value
    return ""


def strip_fence(text: str) -> str:
    match = re.search(r"```(?:json)?\s*(.*?)\s*```", text, re.DOTALL | re.IGNORECASE)
    return match.group(1).strip() if match else text.strip()


def looks_like_theme(value) -> bool:
    return (
        isinstance(value, dict)
        and isinstance(value.get("id"), str)
        and (
            isinstance(value.get("settings"), dict)
            or isinstance(value.get("version"), str)
            or isinstance(value.get("name"), str)
        )
    )


def parse_json_theme(text: str) -> dict | None:
    if not text:
        return None

    for candidate in (strip_fence(text), text.strip()):
        try:
            value = json.loads(candidate)
            if looks_like_theme(value):
                return value
        except Exception:
            pass

    decoder = json.JSONDecoder()
    for match in re.finditer(r"\{", text):
        try:
            value, _ = decoder.raw_decode(text[match.start():])
        except Exception:
            continue
        if looks_like_theme(value):
            return value

    return None


def fetch_text(url: str) -> str:
    request = urllib.request.Request(
        url, headers={"User-Agent": "RiPlayThemeBot/1.0"}
    )
    with urllib.request.urlopen(request, timeout=30) as response:
        data = response.read(MAX_MANIFEST + 1)

    if len(data) > MAX_MANIFEST:
        raise ValueError("manifest is larger than 256 KB")
    return data.decode("utf-8-sig", errors="replace")


def extract_manifest(body: str) -> dict | None:
    for label in ("theme.json manifest", "theme manifest", "manifest"):
        value = parse_json_theme(section(body, label))
        if value:
            return value

    for block in re.findall(r"```(?:json)?\s*(.*?)\s*```", body, re.DOTALL | re.IGNORECASE):
        value = parse_json_theme(block)
        if value:
            return value

    value = parse_json_theme(body)
    if value:
        return value

    # Fallback: the user attached the manifest as a file, or pasted a URL.
    for url in re.findall(r"https?://[^\s)\]\"'>]+", body):
        if not any(
            host in url
            for host in (
                "user-attachments",
                "raw.githubusercontent.com",
                "fast4x.github.io",
            )
        ):
            continue
        try:
            value = parse_json_theme(fetch_text(url))
        except Exception:
            continue
        if value:
            return value

    return None


def slug(value: str, fallback: str) -> str:
    cleaned = re.sub(r"[^a-z0-9]+", "-", value.lower()).strip("-")
    return (cleaned or fallback)[:40]


def find_candidate_urls(text: str) -> list[str]:
    urls: list[str] = []
    for url in re.findall(r"https?://[^\s)\]\"'>]+", text):
        if any(
            host in url
            for host in (
                "user-attachments",
                "user-images.githubusercontent.com",
                "private-user-images",
                "raw.githubusercontent.com",
                "/assets/",
            )
        ):
            urls.append(url)
    return urls


def image_extension(data: bytes) -> str | None:
    if data.startswith(b"\x89PNG\r\n\x1a\n"):
        return ".png"
    if data.startswith(b"\xff\xd8\xff"):
        return ".jpg"
    if data.startswith(b"GIF87a") or data.startswith(b"GIF89a"):
        return ".gif"
    if data.startswith(b"RIFF") and data[8:12] == b"WEBP":
        return ".webp"
    return None


def download_image(url: str, target_base: Path) -> Path:
    request = urllib.request.Request(
        url, headers={"User-Agent": "RiPlayThemeBot/1.0"}
    )
    with urllib.request.urlopen(request, timeout=30) as response:
        data = response.read(MAX_IMAGE + 1)

    if len(data) > MAX_IMAGE:
        raise ValueError("preview image is larger than 8 MB")

    extension = image_extension(data)
    if extension is None:
        raise ValueError("attachment is not a supported image")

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

    theme = extract_manifest(body)
    if theme is None:
        headings = ", ".join(sorted(parse_sections(body).keys())) or "none"
        return fail([
            "could not find a theme JSON manifest. "
            "Paste the manifest content (recommended) or attach the theme.json file. "
            f"Headings found: {headings}"
        ])

    theme_id = theme.get("id")
    if not isinstance(theme_id, str) or not ID_RE.match(theme_id):
        return fail(["manifest id is invalid"])

    # I manifest esportati con encodeDefaults=false possono omettere
    # version/settings quando coincidono con i default.
    if not isinstance(theme.get("settings"), dict):
        theme["settings"] = {}

    version = theme.get("version")
    if version is None or (isinstance(version, str) and not version.strip()):
        theme["version"] = "1.0.0"
    elif isinstance(version, str):
        theme["version"] = version.strip()

    if not isinstance(theme.get("version"), str) or not SEMVER_RE.match(theme["version"]):
        return fail([f"manifest version must be semver, got {theme.get('version')!r}"])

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
    candidate_urls = find_candidate_urls(preview_section)
    for url in find_candidate_urls(body):
        if url not in candidate_urls:
            candidate_urls.append(url)

    preview_path = None
    preview_error = None
    for image_url in candidate_urls:
        try:
            image_name = theme_id.replace(".", "-")
            preview_path = download_image(image_url, root / "images" / image_name)
            theme["image_url"] = (
                "https://fast4x.github.io/RiPlay/themes/images/" + preview_path.name
            )
            break
        except Exception as exc:  # noqa: BLE001
            preview_error = exc

    if preview_path is None and preview_error is not None:
        print(
            f"warning: preview image could not be downloaded: {preview_error}",
            file=sys.stderr,
        )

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
        "preview": preview_path.as_posix() if preview_path else None,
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

