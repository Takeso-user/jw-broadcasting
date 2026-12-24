#!/usr/bin/env python3
"""
generate_changelog.py — Extracts ONLY the latest (topmost) release notes from
chromecast/CHANGELOG.txt for Google Play (max 500 chars) or falls back to git log.

Format of CHANGELOG.txt (newest release first):
  # Lines starting with '#' (single '#') are comments and ignored.
  ## 1.0.1 (build 2) | 2026-12-16
  [ru]
  • Пункт 1

  [en]
  • Item 1
"""

from __future__ import annotations

import argparse
import re
import subprocess
import sys
from pathlib import Path


def run_git(repo_root: Path, args: list[str]) -> str:
    res = subprocess.run(
        ["git", "-C", str(repo_root)] + args,
        capture_output=True,
        text=True,
        check=False,
    )
    if res.returncode != 0:
        return ""
    return res.stdout.strip()


def find_last_tag(repo_root: Path, platform: str) -> str:
    patterns = [f"{platform}-*", "v*"] if platform in ("chromecast", "tizen") else ["v*"]
    for pattern in patterns:
        tag = run_git(repo_root, ["describe", "--tags", "--abbrev=0", "--match", pattern])
        if tag:
            return tag
    return ""


def clean_subject(subject: str) -> str:
    text = re.sub(r"\s*\(#\d+\)\s*$", "", subject).strip()
    text = re.sub(
        r"^(feat|fix|chore|refactor|polish|perf|ci|docs|style|test)(\([^)]*\))?:\s*",
        "",
        text,
        flags=re.IGNORECASE,
    )
    if text:
        text = text[0].upper() + text[1:]
    return text


def collect_commits(repo_root: Path, platform: str, since_ref: str, limit: int) -> list[str]:
    path_filter = []
    if platform == "chromecast":
        path_filter = ["--", "chromecast"]
    elif platform == "tizen":
        path_filter = ["--", "tizen"]

    rev_range = f"{since_ref}..HEAD" if since_ref else "HEAD"
    args = ["log", rev_range, "--no-merges", f"-n{limit}", "--pretty=format:%s"] + path_filter
    raw = run_git(repo_root, args)

    if not raw and since_ref:
        args = ["log", "HEAD", "--no-merges", f"-n{limit}", "--pretty=format:%s"] + path_filter
        raw = run_git(repo_root, args)
    if not raw:
        args = ["log", "HEAD", "--no-merges", f"-n{limit}", "--pretty=format:%s"]
        raw = run_git(repo_root, args)

    seen = set()
    items = []
    for line in raw.splitlines():
        line = line.strip()
        if not line:
            continue
        if re.match(r"^(chore|ci)?(\([^)]*\))?:?\s*(bump|update)\s+(version|versionCode)", line, re.IGNORECASE):
            continue
        cleaned = clean_subject(line)
        key = cleaned.lower()
        if cleaned and key not in seen:
            seen.add(key)
            items.append(cleaned)
    return items


def format_changelog_items(items: list[str], max_chars: int, header: str = "") -> str:
    if not items:
        return "Bug fixes and stability improvements."

    lines = []
    if header:
        lines.append(header)

    for item in items:
        bullet = f"• {item}"
        candidate = "\n".join(lines + [bullet])
        if len(candidate) <= max_chars:
            lines.append(bullet)
        else:
            break

    if not lines or (header and len(lines) == 1):
        first = f"• {items[0]}"
        available = max_chars - (len(header) + 1 if header else 0)
        truncated = first[: max(10, available - 1)].rstrip() + "…"
        lines.append(truncated)

    return "\n".join(lines)[:max_chars]


def clamp_text(text: str, max_chars: int, label: str = "") -> str:
    text = text.strip()
    if len(text) <= max_chars:
        return text
    print(
        f"⚠️ Warning: changelog [{label or 'default'}] length ({len(text)}) exceeds max {max_chars} chars; truncating.",
        file=sys.stderr,
    )
    lines = text.splitlines()
    kept: list[str] = []
    for line in lines:
        candidate = "\n".join(kept + [line])
        if len(candidate) <= max_chars:
            kept.append(line)
        else:
            break
    if kept:
        return "\n".join(kept)
    return text[: max(10, max_chars - 1)].rstrip() + "…"


def parse_latest_release(path: Path) -> tuple[str, dict[str, str]]:
    """
    Parses ONLY the topmost `## ...` release entry from CHANGELOG.txt.
    Returns (release_header, sections_dict).
    """
    raw = path.read_text(encoding="utf-8")
    all_lines = raw.splitlines()

    release_indices = [
        i for i, line in enumerate(all_lines) if re.match(r"^##\s+\S", line.strip())
    ]

    release_header = ""
    if release_indices:
        start = release_indices[0]
        release_header = all_lines[start].strip().lstrip("#").strip()
        end = release_indices[1] if len(release_indices) > 1 else len(all_lines)
        target_lines = all_lines[start + 1 : end]
    else:
        target_lines = all_lines

    sections: dict[str, list[str]] = {}
    current_section: str | None = None
    unsectioned: list[str] = []

    for line in target_lines:
        stripped = line.strip()
        if stripped.startswith("#") or stripped in ("---", "==="):
            continue
        m = re.match(r"^\[([a-zA-Z0-9_-]+)\]$", stripped)
        if m:
            current_section = m.group(1).lower()
            sections.setdefault(current_section, [])
            continue
        if current_section is None:
            unsectioned.append(line.rstrip())
        else:
            sections[current_section].append(line.rstrip())

    parsed: dict[str, str] = {}
    for key, lines in sections.items():
        body = "\n".join(lines).strip()
        if body:
            parsed[key] = body

    if not parsed:
        fallback = "\n".join(unsectioned).strip()
        if fallback:
            parsed["default"] = fallback

    return release_header, parsed


def default_source_path(repo_root: Path, platform: str) -> Path | None:
    if platform == "chromecast":
        return repo_root / "chromecast" / "CHANGELOG.txt"
    if platform == "tizen":
        return repo_root / "tizen" / "CHANGELOG.txt"
    return None


def resolve_localized_notes(
    repo_root: Path,
    platform: str,
    source_file: str,
    from_git: bool,
    since: str,
    limit: int,
    max_chars: int,
    header: str,
) -> tuple[str, str, str]:
    """Returns (release_header, ru_text, en_text)."""
    if not from_git:
        candidate = Path(source_file) if source_file else default_source_path(repo_root, platform)
        if candidate and candidate.is_file():
            release_header, sections = parse_latest_release(candidate)
            if sections:
                default_text = (
                    sections.get("default")
                    or sections.get("en")
                    or sections.get("ru")
                    or next(iter(sections.values()))
                )
                ru_raw = sections.get("ru") or sections.get("ru-ru") or default_text
                en_raw = sections.get("en") or sections.get("en-us") or default_text
                if header:
                    ru_raw = f"{header}\n{ru_raw}"
                    en_raw = f"{header}\n{en_raw}"
                return (
                    release_header,
                    clamp_text(ru_raw, max_chars, "ru"),
                    clamp_text(en_raw, max_chars, "en"),
                )

    since_ref = since or find_last_tag(repo_root, platform)
    items = collect_commits(repo_root, platform, since_ref, limit)
    text = format_changelog_items(items, max_chars, header)
    return "git-fallback", text, text


def main() -> int:
    parser = argparse.ArgumentParser(
        description="Read the latest release entry from CHANGELOG.txt for Google Play."
    )
    parser.add_argument("--platform", choices=["chromecast", "tizen", "all"], default="chromecast")
    parser.add_argument("--source-file", default="", help="Explicit path to CHANGELOG.txt")
    parser.add_argument("--from-git", action="store_true", help="Force generating notes from git commits")
    parser.add_argument("--since", default="", help="Git ref/tag to start from")
    parser.add_argument("--limit", type=int, default=12, help="Max commits to inspect")
    parser.add_argument("--max-chars", type=int, default=500, help="Max output characters (500 for Play)")
    parser.add_argument("--header", default="", help="Optional header line")
    parser.add_argument("--output", default="", help="Write default/Russian changelog to file")
    parser.add_argument("--output-ru", default="", help="Write Russian changelog to file")
    parser.add_argument("--output-en", default="", help="Write English changelog to file")
    parser.add_argument("--write-play-notes", default="", help="Write Google Play release-notes files into this directory")
    args = parser.parse_args()

    repo_root = Path(__file__).resolve().parent.parent
    release_header, ru_text, en_text = resolve_localized_notes(
        repo_root=repo_root,
        platform=args.platform,
        source_file=args.source_file,
        from_git=args.from_git,
        since=args.since,
        limit=args.limit,
        max_chars=args.max_chars,
        header=args.header,
    )

    for path_arg, content in (
        (args.output, ru_text),
        (args.output_ru, ru_text),
        (args.output_en, en_text),
    ):
        if path_arg:
            out_path = Path(path_arg)
            out_path.parent.mkdir(parents=True, exist_ok=True)
            out_path.write_text(content + "\n", encoding="utf-8")

    if args.write_play_notes:
        notes_root = Path(args.write_play_notes)
        ru_targets = [
            notes_root / "ru-RU" / "default.txt",
            notes_root / "ru-RU" / "alpha.txt",
            notes_root / "ru-RU" / "internal.txt",
        ]
        en_targets = [
            notes_root / "en-US" / "default.txt",
            notes_root / "en-US" / "alpha.txt",
            notes_root / "en-US" / "internal.txt",
        ]
        for target in ru_targets:
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(ru_text + "\n", encoding="utf-8")
        for target in en_targets:
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_text(en_text + "\n", encoding="utf-8")

    if release_header:
        print(f"=== Release: {release_header} (ru: {len(ru_text)} chars, en: {len(en_text)} chars) ===")
    print("[ru]")
    print(ru_text)
    if en_text != ru_text:
        print("\n[en]")
        print(en_text)
    return 0


if __name__ == "__main__":
    sys.exit(main())
