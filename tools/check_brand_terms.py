#!/usr/bin/env python3
"""Check user-facing string resources for forbidden brand terms.

Usage:
  python tools/check_brand_terms.py
  python tools/check_brand_terms.py --show-legacy
  python tools/check_brand_terms.py --strict
  python tools/check_brand_terms.py --update-baseline

Rules:
- Scans only the text values of Android / desktop / common Compose string
  resources. Key names, comments, source code, logs, URLs and legal docs are
  not scanned.
- Forbidden terms include YouTube, YouTube Music, YT Music, YTM, YT and their
  common localized spellings (e.g. 유튜브, יוטיוב, Јутјуб, ইউটিউব).
- Existing legacy occurrences are stored in tools/brand_terms_baseline.json
  and do not fail the check; any NEW occurrence fails. Use --strict to fail
  on legacy occurrences too.
- A narrow allowlist permits documented technical literals inside specific
  keys (currently the `[RiPlay-YT]` log tag in `error.yt_with_code`).
- --update-baseline rewrites the baseline from the current files. Run it only
  after an intentional translation migration and review the diff.
"""

from __future__ import annotations

import argparse
import fnmatch
import json
import os
import re
import sys
import xml.etree.ElementTree as ET
from dataclasses import dataclass
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent
BASELINE_RELATIVE_PATH = Path("tools") / "brand_terms_baseline.json"

RESOURCE_GLOBS = (
    "androidApp/src/main/res/values*/strings.xml",
    "composeApp/src/jvmMain/resources/i18n/values*/strings.xml",
    "composeApp/src/commonMain/composeResources/values*/strings.xml",
)

URL_RE = re.compile(r"https?://[^\s\"'<>]+", re.IGNORECASE)


@dataclass(frozen=True)
class Rule:
    id: str
    label: str
    pattern: re.Pattern[str]


def _rule(rule_id: str, label: str, pattern: str) -> Rule:
    return Rule(rule_id, label, re.compile(pattern, re.IGNORECASE))


# Order matters: more specific rules run first and consume their matches so
# "YouTube Music" is not also reported as plain "YouTube".
RULES: tuple[Rule, ...] = (
    _rule("youtube_music", "YouTube Music", r"(?<![A-Za-z])youtube\s+music(?![A-Za-z])"),
    _rule("youtube", "YouTube", r"(?<![A-Za-z])youtube(?![A-Za-z])"),
    _rule("yt_music", "YT Music", r"(?<![A-Za-z])yt\s+music(?![A-Za-z])"),
    _rule("ytmusic", "YTMusic", r"(?<![A-Za-z])ytmusic(?![A-Za-z])"),
    _rule("ytm", "YTM", r"(?<![A-Za-z])ytm(?![A-Za-z])"),
    _rule("yt", "YT", r"(?<![A-Za-z])yt(?![A-Za-z])"),
    _rule("ko_youtube", "\uc720\ud29c\ube0c (YouTube)", "\uc720\ud29c\ube0c"),
    _rule("ja_youtube", "\u30e6\u30fc\u30c1\u30e5\u30fc\u30d6 (YouTube)", "\u30e6\u30fc\u30c1\u30e5\u30fc\u30d6"),
    _rule("he_youtube", "\u05d9\u05d5\u05d8\u05d9\u05d5\u05d1 (YouTube)", "\u05d9\u05d5\u05d8\u05d9\u05d5\u05d1"),
    _rule("bn_youtube", "\u0987\u0989\u099f\u09bf\u0989\u09ac (YouTube)", "\u0987\u0989\u099f\u09bf\u0989\u09ac"),
    _rule("or_youtube", "\u0b5f\u0b41\u0b1f\u0b4d\u0b5f\u0b41\u0b2c (YouTube)", "\u0b5f\u0b41\u0b1f\u0b4d\u0b5f\u0b41\u0b2c"),
    _rule("sr_youtube", "\u0458\u0443\u0442\u0458\u0443\u0431 (YouTube)", "\u0458\u0443\u0442\u0458\u0443\u0431"),
    _rule("sr_ytm", "\u0458\u0442\u043c (YTM)", "(?<!\\w)\u0458\u0442\u043c(?!\\w)"),
    _rule("sr_yt", "\u0458\u0442 (YT)", "(?<!\\w)\u0458\u0442(?!\\w)"),
    _rule("ru_youtube", "\u044e\u0442\u0443\u0431 (YouTube)", "\u044e\u0442\u0443\u0431"),
    _rule("ar_youtube", "\u064a\u0648\u062a\u064a\u0648\u0628 (YouTube)", "\u064a\u0648\u062a\u064a\u0648\u0628"),
    _rule("fa_youtube", "\u06cc\u0648\u062a\u06cc\u0648\u0628 (YouTube)", "\u06cc\u0648\u062a\u06cc\u0648\u0628"),
    _rule("ur_youtube", "\u06cc\u0648\u0679\u06cc\u0648\u0679 (YouTube)", "\u06cc\u0648\u0679\u06cc\u0648\u0679"),
    _rule("hi_youtube", "\u092f\u0942\u091f\u094d\u092f\u0942\u092c (YouTube)", "\u092f\u0942\u091f\u094d\u092f\u0942\u092c"),
    _rule("ta_youtube", "\u0baf\u0bc2\u0b9f\u0bbf\u0baf\u0bc2 (YouTube)", "\u0baf\u0bc2\u0b9f\u0bbf\u0baf\u0bc2"),
    _rule("te_youtube", "\u0c2f\u0c42\u0c1f\u0c4d\u0c2f\u0c42\u0c2c (YouTube)", "\u0c2f\u0c42\u0c1f\u0c4d\u0c2f\u0c42\u0c2c"),
    _rule("ml_youtube", "\u0d2f\u0d42\u0d1f\u0d4d\u0d2f\u0d42\u0d2c\u0d4d (YouTube)", "\u0d2f\u0d42\u0d1f\u0d4d\u0d2f\u0d42\u0d2c"),
    _rule("kn_youtube", "\u0caf\u0cc2\u0c9f\u0ccd\u0caf\u0cc2\u0cac\u0ccd (YouTube)", "\u0caf\u0cc2\u0c9f\u0ccd\u0caf\u0cc2\u0cac"),
    _rule("gu_youtube", "\u0aaf\u0ac1\u0a9f\u0acd\u0aaf\u0ac1\u0aac (YouTube)", "\u0aaf\u0ac1\u0a9f\u0acd\u0aaf\u0ac1\u0aac"),
    _rule("pa_youtube", "\u0a2f\u0a42\u0a1f\u0a3f\u0a0a\u0a2c (YouTube)", "\u0a2f\u0a42\u0a1f\u0a3f\u0a0a\u0a2c"),
    _rule("el_youtube", "\u03b3\u03b9\u03bf\u03c5\u03c4\u03b9\u03bf\u03cd\u03bc\u03c0 (YouTube)", "\u03b3\u03b9\u03bf\u03c5\u03c4\u03b9\u03bf\u03cd\u03bc\u03c0"),
)

RULE_BY_ID = {rule.id: rule for rule in RULES}


@dataclass(frozen=True)
class AllowRule:
    file_glob: str
    key: str
    literal: str
    reason: str


# Keep exceptions narrow: per file pattern, exact key and exact literal.
ALLOW_RULES: tuple[AllowRule, ...] = (
    AllowRule(
        file_glob="composeApp/src/jvmMain/resources/i18n/values*/strings.xml",
        key="error.yt_with_code",
        literal="[RiPlay-YT]",
        reason="technical log tag in diagnostic text, not user-facing branding",
    ),
)


@dataclass(frozen=True)
class Violation:
    file: str
    line: int | None
    language: str
    key: str
    rule_id: str
    matched_text: str
    value: str

    @property
    def label(self) -> str:
        return RULE_BY_ID[self.rule_id].label

    @property
    def baseline_key(self) -> tuple[str, str, str]:
        return (self.file, self.key, self.rule_id)


@dataclass(frozen=True)
class ParseFailure:
    file: str
    message: str


def language_from_path(path: Path) -> str:
    folder = path.parent.name
    if folder == "values":
        return "en"
    if folder.startswith("values-"):
        return folder[len("values-"):]
    return folder


def value_suggestion(language: str) -> str:
    if language.lower().startswith("it"):
        return "usa 'Catalogo online' (servizio/libreria/account) oppure 'Online' (brano/player/modalità)"
    if language.lower().startswith("en"):
        return "use 'Online catalog' (service/library/account) or 'Online' (track/player/mode)"
    return "usa il termine approvato nel glossario Crowdin per questa lingua (evita i nomi di brand)"


def allowed_literals(file_rel: str, key: str) -> list[str]:
    return [
        rule.literal
        for rule in ALLOW_RULES
        if rule.key == key and fnmatch.fnmatch(file_rel, rule.file_glob)
    ]


def find_matches(value: str, file_rel: str, key: str) -> list[tuple[str, str]]:
    text = URL_RE.sub(lambda m: " " * len(m.group(0)), value)
    for literal in allowed_literals(file_rel, key):
        text = text.replace(literal, " " * len(literal))

    matches: list[tuple[str, str]] = []
    seen_rules: set[str] = set()
    for rule in RULES:
        for match in rule.pattern.finditer(text):
            if rule.id not in seen_rules:
                seen_rules.add(rule.id)
                matches.append((rule.id, match.group(0)))
        if matches:
            # Consume the matched spans so broader rules do not report them again.
            text = rule.pattern.sub(lambda m: " " * len(m.group(0)), text)
    return matches


def key_line_numbers(text: str) -> dict[str, int]:
    lines: dict[str, int] = {}
    for lineno, line in enumerate(text.splitlines(), 1):
        match = re.search(r'<string\s+name="([^"]+)"', line)
        if match:
            lines.setdefault(match.group(1), lineno)
    return lines


def scan_file(root: Path, path: Path) -> tuple[list[Violation], list[ParseFailure]]:
    rel = path.relative_to(root).as_posix()
    try:
        raw = path.read_text(encoding="utf-8")
        xml_root = ET.fromstring(raw)
    except (OSError, ET.ParseError) as exc:
        return [], [ParseFailure(rel, str(exc))]

    lines = key_line_numbers(raw)
    language = language_from_path(path)
    violations: list[Violation] = []
    for element in xml_root.findall("string"):
        key = element.get("name")
        if not key:
            continue
        value = "".join(element.itertext())
        for rule_id, matched_text in find_matches(value, rel, key):
            violations.append(
                Violation(
                    file=rel,
                    line=lines.get(key),
                    language=language,
                    key=key,
                    rule_id=rule_id,
                    matched_text=matched_text,
                    value=value,
                )
            )
    return violations, []


def scan_repo(root: Path) -> tuple[list[Violation], list[ParseFailure], int]:
    paths: set[Path] = set()
    for pattern in RESOURCE_GLOBS:
        for path in root.glob(pattern):
            if not path.is_file():
                continue
            rel_parts = path.relative_to(root).parts
            if "build" in rel_parts:
                continue
            paths.add(path)

    all_violations: list[Violation] = []
    all_failures: list[ParseFailure] = []
    for path in sorted(paths, key=lambda p: p.as_posix()):
        violations, failures = scan_file(root, path)
        all_violations.extend(violations)
        all_failures.extend(failures)
    return all_violations, all_failures, len(paths)


def load_baseline(path: Path) -> set[tuple[str, str, str]]:
    if not path.is_file():
        return set()
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        raise SystemExit(f"[brand-terms] unable to read baseline {path}: {exc}")
    entries = data.get("entries")
    if not isinstance(entries, dict):
        raise SystemExit(f"[brand-terms] invalid baseline format in {path}: missing 'entries' object")
    baseline: set[tuple[str, str, str]] = set()
    for file_rel, keys in entries.items():
        if not isinstance(keys, dict):
            raise SystemExit(f"[brand-terms] invalid baseline format in {path}: entries for {file_rel}")
        for key, rule_ids in keys.items():
            if not isinstance(rule_ids, list):
                raise SystemExit(f"[brand-terms] invalid baseline format in {path}: {file_rel}/{key}")
            for rule_id in rule_ids:
                baseline.add((file_rel, key, str(rule_id)))
    return baseline


def write_baseline(path: Path, violations: list[Violation]) -> None:
    entries: dict[str, dict[str, list[str]]] = {}
    for violation in violations:
        per_file = entries.setdefault(violation.file, {})
        per_file.setdefault(violation.key, []).append(violation.rule_id)
    for per_file in entries.values():
        for rule_ids in per_file.values():
            rule_ids.sort()
    payload = {"version": 1, "entries": entries}
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(
        json.dumps(payload, ensure_ascii=False, indent=2, sort_keys=True) + "\n",
        encoding="utf-8",
        newline="\n",
    )


def print_violations(title: str, violations: list[Violation]) -> None:
    print(f"{title} ({len(violations)})")
    for violation in violations:
        line_info = f":{violation.line}" if violation.line else ""
        print()
        print(f"  file:     {violation.file}{line_info}")
        print(f"  language: {violation.language}")
        print(f"  key:      {violation.key}")
        print(f"  found:    {violation.label}")
        print(f"  value:    {violation.value}")
        print(f"  fix:      {value_suggestion(violation.language)}")


def write_step_summary(failing: list[Violation], baseline_count: int) -> None:
    summary_path = os.environ.get("GITHUB_STEP_SUMMARY")
    if not summary_path:
        return
    lines = [
        "## Brand terms check",
        "",
        f"Found **{len(failing)}** new forbidden brand term violation(s).",
    ]
    if baseline_count:
        lines.append(f"_{baseline_count} legacy occurrence(s) remain in the baseline._")
    if failing:
        lines.extend([
            "",
            "| File | Language | Key | Found | Fix |",
            "| --- | --- | --- | --- | --- |",
        ])
        for violation in failing:
            file_ref = f"{violation.file}:{violation.line}" if violation.line else violation.file
            fix = value_suggestion(violation.language).replace("|", "\\|")
            found = violation.label.replace("|", "\\|")
            lines.append(
                f"| `{file_ref}` | {violation.language} | `{violation.key}` | {found} | {fix} |"
            )
    try:
        with open(summary_path, "a", encoding="utf-8") as handle:
            handle.write("\n".join(lines) + "\n")
    except OSError:
        pass


def main(argv: list[str] | None = None) -> int:
    for stream in (sys.stdout, sys.stderr):
        reconfigure = getattr(stream, "reconfigure", None)
        if reconfigure is not None:
            try:
                reconfigure(encoding="utf-8", errors="replace")
            except (OSError, ValueError):
                pass

    parser = argparse.ArgumentParser(description="Check translation resources for forbidden brand terms.")
    parser.add_argument("--root", type=Path, default=REPO_ROOT, help="Repository root (default: parent of tools/)")
    parser.add_argument("--strict", action="store_true", help="Fail on legacy baseline occurrences too")
    parser.add_argument("--show-legacy", action="store_true", help="List legacy occurrences from the baseline")
    parser.add_argument("--update-baseline", action="store_true", help="Rewrite tools/brand_terms_baseline.json from current files")
    args = parser.parse_args(argv)

    root = args.root.resolve()
    baseline_path = root / BASELINE_RELATIVE_PATH
    violations, parse_failures, files_scanned = scan_repo(root)
    violations.sort(key=lambda v: (v.file, v.key, v.rule_id))

    if args.update_baseline:
        if parse_failures:
            for failure in parse_failures:
                print(f"[brand-terms] XML parse error in {failure.file}: {failure.message}", file=sys.stderr)
            print("[brand-terms] baseline NOT updated because some resources could not be parsed.", file=sys.stderr)
            return 1
        write_baseline(baseline_path, violations)
        print(
            f"[brand-terms] baseline updated: {len(violations)} legacy occurrence(s) "
            f"across {len({v.file for v in violations})} file(s) -> {BASELINE_RELATIVE_PATH.as_posix()}"
        )
        return 0

    baseline = load_baseline(baseline_path)
    legacy = [v for v in violations if v.baseline_key in baseline]
    new_violations = [v for v in violations if v.baseline_key not in baseline]
    failing = violations if args.strict else new_violations

    if parse_failures:
        for failure in parse_failures:
            message = f"[brand-terms] XML parse error in {failure.file}: {failure.message}"
            print(message, file=sys.stderr)
            if os.environ.get("GITHUB_ACTIONS") == "true":
                print(f"::error file={failure.file}::{message}")

    if failing:
        print_violations("[brand-terms] forbidden brand terms found", failing)
        for violation in failing:
            if os.environ.get("GITHUB_ACTIONS") == "true":
                location = f"file={violation.file}"
                if violation.line:
                    location += f",line={violation.line}"
                message = (
                    f"[{violation.language}] {violation.key}: found '{violation.label}' - "
                    f"{value_suggestion(violation.language)}"
                )
                print(f"::error {location}::{message}")
        print()
        print(
            f"[brand-terms] {len(failing)} new violation(s); checked {files_scanned} resource files. "
            "Fix the translation (in Crowdin for Crowdin-managed files) or add a narrow allowlist rule for legitimate technical text."
        )
        write_step_summary(failing, len(legacy))
        return 1

    if args.show_legacy and legacy:
        print_violations("[brand-terms] legacy occurrences in baseline (not failing)", legacy)
        print()

    summary = (
        f"[brand-terms] OK: no new forbidden brand terms in {files_scanned} resource files"
        f" ({len(legacy)} legacy occurrence(s) remain in baseline)."
    )
    if args.strict and violations:
        # Only reachable if violations appeared between scan and strict evaluation (defensive).
        print("[brand-terms] strict check failed due to remaining legacy occurrences.")
        return 1
    print(summary)
    if os.environ.get("GITHUB_ACTIONS") == "true" and legacy:
        print(f"::notice title=Brand terms baseline::{len(legacy)} legacy occurrence(s) remain in the baseline; migrate them via Crowdin.")
    write_step_summary([], len(legacy))
    return 1 if parse_failures else 0


if __name__ == "__main__":
    raise SystemExit(main())
