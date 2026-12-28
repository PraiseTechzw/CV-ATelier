#!/usr/bin/env python3
"""Generate semantic release tags, categorized CHANGELOG.md entries, and rich GitHub Release notes."""

from __future__ import annotations

import argparse
import datetime as dt
import re
import subprocess
from pathlib import Path

SEMVER_RE = re.compile(r"^v?(\d+)\.(\d+)\.(\d+)$")
CONVENTIONAL_RE = re.compile(
    r"^(?P<type>[a-zA-Z]+)(?:\((?P<scope>[^)]+)\))?(?P<breaking>!)?: (?P<subject>.+)$"
)

SECTION_ORDER = [
    ("breaking", "🚨 Breaking Changes"),
    ("feat", "✨ New Features"),
    ("ui", "🎨 Design & Polish"),
    ("fix", "🐛 Bug Fixes"),
    ("perf", "⚡ Performance"),
    ("refactor", "♻️ Refactoring"),
    ("docs", "📚 Documentation"),
    ("test", "🧪 Tests"),
    ("chore", "🧰 Maintenance & CI"),
    ("other", "📝 Other Updates"),
]

CHANGELOG_HEADER = """# Changelog

All notable changes to **CV Atelier** (built by **Praise Masunga**) are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and releases use [Semantic Versioning](https://semver.org/).

"""


def run_git(*args: str) -> str:
    result = subprocess.run(
        ["git", *args],
        check=False,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
    )
    return result.stdout.strip()


def latest_semver_tag() -> str | None:
    raw = run_git("tag", "--list", "v*", "--sort=-version:refname")
    for line in raw.splitlines():
        tag = line.strip()
        if SEMVER_RE.match(tag):
            return tag
    return None


def parse_semver(tag: str) -> tuple[int, int, int]:
    match = SEMVER_RE.match(tag.strip())
    if not match:
        return (1, 0, 0)
    return (int(match.group(1)), int(match.group(2)), int(match.group(3)))


def bump_version(current: tuple[int, int, int], level: str) -> str:
    major, minor, patch = current
    if level == "major":
        return f"v{major + 1}.0.0"
    if level == "minor":
        return f"v{major}.{minor + 1}.0"
    return f"v{major}.{minor}.{patch + 1}"


def compute_version_code(tag: str) -> int:
    major, minor, patch = parse_semver(tag)
    return max(1, major * 10000 + minor * 100 + patch)


def collect_commits(since_tag: str | None) -> list[tuple[str, str]]:
    rev_range = f"{since_tag}..HEAD" if since_tag else "HEAD"
    raw = run_git("log", rev_range, "--no-merges", "--pretty=format:%h%x1f%s")
    commits: list[tuple[str, str]] = []
    for line in raw.splitlines():
        if "\x1f" not in line:
            continue
        short_sha, subject = line.split("\x1f", 1)
        subject = subject.strip()
        if not subject:
            continue
        if "[skip ci]" in subject or subject.startswith("chore(release):"):
            continue
        commits.append((short_sha.strip(), subject))
    return commits


def detect_bump(commits: list[tuple[str, str]], requested: str) -> str:
    if requested in {"patch", "minor", "major"}:
        return requested
    has_minor = False
    for _, subject in commits:
        if "BREAKING CHANGE" in subject:
            return "major"
        match = CONVENTIONAL_RE.match(subject)
        if match:
            if match.group("breaking"):
                return "major"
            if match.group("type").lower() == "feat":
                has_minor = True
    return "minor" if has_minor else "patch"


def categorize_commits(commits: list[tuple[str, str]]) -> dict[str, list[str]]:
    grouped: dict[str, list[str]] = {key: [] for key, _ in SECTION_ORDER}
    for sha, subject in commits:
        match = CONVENTIONAL_RE.match(subject)
        if match:
            ctype = match.group("type").lower()
            scope = match.group("scope")
            breaking = bool(match.group("breaking"))
            clean_subject = match.group("subject").strip()
            formatted_scope = f"**{scope}:** " if scope else ""
            bullet = f"- {formatted_scope}{clean_subject} (`{sha}`)"
            if breaking:
                grouped["breaking"].append(bullet)
            elif ctype == "feat":
                grouped["feat"].append(bullet)
            elif ctype in {"style", "ui", "design"}:
                grouped["ui"].append(bullet)
            elif ctype == "fix":
                grouped["fix"].append(bullet)
            elif ctype == "perf":
                grouped["perf"].append(bullet)
            elif ctype == "refactor":
                grouped["refactor"].append(bullet)
            elif ctype == "docs":
                grouped["docs"].append(bullet)
            elif ctype == "test":
                grouped["test"].append(bullet)
            elif ctype in {"chore", "ci", "build"}:
                grouped["chore"].append(bullet)
            else:
                grouped["other"].append(bullet)
        else:
            lower = subject.lower()
            bullet = f"- {subject} (`{sha}`)"
            if any(word in lower for word in ("fix", "bug", "error", "crash")):
                grouped["fix"].append(bullet)
            elif any(word in lower for word in ("add", "new", "implement", "feature")):
                grouped["feat"].append(bullet)
            elif any(word in lower for word in ("polish", "ui", "animation", "splash", "design", "theme")):
                grouped["ui"].append(bullet)
            else:
                grouped["other"].append(bullet)
    return grouped


def build_changelog_section(
    tag: str,
    prev_tag: str | None,
    repo: str,
    grouped: dict[str, list[str]],
) -> str:
    today = dt.date.today().isoformat()
    lines = [f"## [{tag}] — {today}", ""]
    if prev_tag and repo:
        lines.append(
            f"[Full diff: `{prev_tag}...{tag}`](https://github.com/{repo}/compare/{prev_tag}...{tag})"
        )
        lines.append("")

    has_any = False
    for key, heading in SECTION_ORDER:
        items = grouped.get(key, [])
        if not items:
            continue
        has_any = True
        lines.append(f"### {heading}")
        lines.extend(items)
        lines.append("")

    if not has_any:
        lines.append("### ✨ Highlights")
        lines.append("- Maintenance build and verified Android APK release.")
        lines.append("")

    return "\n".join(lines).rstrip() + "\n"


def build_release_notes(tag: str, section_body: str, repo: str) -> str:
    install_url = (
        f"https://github.com/{repo}/releases/download/{tag}/CV-Atelier-{tag}-android.apk"
        if repo
        else f"CV-Atelier-{tag}-android.apk"
    )
    notes = [
        f"## CV Atelier {tag}",
        "",
        "> **Crafted for every opportunity** — Native Android CV Vault, AI Tailor Studio, Job Image Scanner, Full-Fidelity Certificate Merger, Autonomous Application Agent, Gmail & WhatsApp Channels, and Application Tracker.",
        "",
        "### 📦 Installable Android APK",
        f"1. Download **`CV-Atelier-{tag}-android.apk`** below ([direct link]({install_url})).",
        "2. On your Android phone (Android 7.0+), tap the downloaded APK file.",
        "3. Allow **Install unknown apps** if prompted by Android, then tap **Install**.",
        "",
        "*(If a production keystore is configured in repository secrets, `CV-Atelier-"
        f"{tag}-release.apk` is also attached.)*",
        "",
        "---",
        "",
        section_body.strip(),
        "",
        "---",
        "",
        "### 👤 Builder",
        "Built with care by **Praise Masunga** (`praisemasunga8@gmail.com`).",
        "",
    ]
    return "\n".join(notes)


def update_changelog_file(changelog_path: Path, tag: str, section_text: str) -> None:
    if changelog_path.exists():
        existing = changelog_path.read_text(encoding="utf-8")
    else:
        existing = CHANGELOG_HEADER

    if f"## [{tag}]" in existing:
        return

    marker = "## ["
    if marker in existing:
        idx = existing.index(marker)
        updated = existing[:idx].rstrip() + "\n\n" + section_text + "\n" + existing[idx:]
    else:
        updated = existing.rstrip() + "\n\n" + section_text

    changelog_path.write_text(updated, encoding="utf-8")


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate CV Atelier changelog and release notes.")
    parser.add_argument("--repo", default="", help="GitHub repository slug (owner/repo)")
    parser.add_argument("--bump", default="auto", choices=["auto", "patch", "minor", "major"])
    parser.add_argument("--ref-type", default="branch")
    parser.add_argument("--ref-name", default="main")
    parser.add_argument("--changelog", default="CHANGELOG.md")
    parser.add_argument("--notes-out", default="release_notes.md")
    parser.add_argument("--github-output", default="")
    args = parser.parse_args()

    prev_tag = latest_semver_tag()
    if args.ref_type == "tag" and SEMVER_RE.match(args.ref_name):
        target_tag = args.ref_name
        # If running on an existing tag, diff against the previous tag if available
        all_tags = [t.strip() for t in run_git("tag", "--list", "v*", "--sort=-version:refname").splitlines() if SEMVER_RE.match(t.strip())]
        prev_for_log = next((t for t in all_tags if t != target_tag), None)
        commits = collect_commits(prev_for_log)
    else:
        commits = collect_commits(prev_tag)
        if prev_tag is None:
            target_tag = "v1.0.0"
        else:
            bump_level = detect_bump(commits, args.bump)
            target_tag = bump_version(parse_semver(prev_tag), bump_level)
        prev_for_log = prev_tag

    grouped = categorize_commits(commits)
    section = build_changelog_section(target_tag, prev_for_log, args.repo, grouped)
    notes = build_release_notes(target_tag, section, args.repo)

    update_changelog_file(Path(args.changelog), target_tag, section)
    Path(args.notes_out).write_text(notes, encoding="utf-8")

    version_name = target_tag.lstrip("v")
    version_code = compute_version_code(target_tag)

    if args.github_output:
        with open(args.github_output, "a", encoding="utf-8") as fh:
            fh.write(f"tag={target_tag}\n")
            fh.write(f"previous_tag={prev_for_log or ''}\n")
            fh.write(f"version_name={version_name}\n")
            fh.write(f"version_code={version_code}\n")

    print(
        f"Prepared release {target_tag} (versionCode={version_code}, "
        f"{len(commits)} commits since {prev_for_log or 'initial commit'})."
    )


if __name__ == "__main__":
    main()
