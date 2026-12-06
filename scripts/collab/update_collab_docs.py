#!/usr/bin/env python3
"""Auto-sync collaboration telemetry in docs/collab/PROGRESS.md.

Updates ONLY the `<!-- AUTO-SYNC:START --> ... <!-- AUTO-SYNC:END -->` block
without overwriting human-written milestone notes. Also supports appending a
dated milestone entry via `--milestone "<note>"` and verifies `docs/collab/GOAL.md`.
"""

from __future__ import annotations

import argparse
import datetime as dt
import subprocess
import sys
from pathlib import Path

AUTO_START = "<!-- AUTO-SYNC:START -->"
AUTO_END = "<!-- AUTO-SYNC:END -->"
MILESTONE_END = "<!-- MILESTONE-LOG:END -->"


def run_git(repo_root: Path, *args: str) -> tuple[int, str]:
    proc = subprocess.run(
        ["git", *args],
        cwd=str(repo_root),
        capture_output=True,
        text=True,
        check=False,
    )
    return proc.returncode, proc.stdout.strip()


def resolve_repo_root() -> Path:
    fallback = Path(__file__).resolve().parents[2]
    rc, out = run_git(fallback, "rev-parse", "--show-toplevel")
    if rc == 0 and out:
        return Path(out)
    return fallback


def get_status_summary(repo_root: Path) -> str:
    rc, branch_line = run_git(repo_root, "status", "-sb")
    if rc != 0:
        return "Unable to read git status"
    lines = branch_line.splitlines()
    header = lines[0] if lines else "## unknown"
    staged = 0
    unstaged = 0
    untracked = 0
    for line in lines[1:]:
        if line.startswith("??"):
            untracked += 1
        else:
            if len(line) >= 1 and line[0] != " ":
                staged += 1
            if len(line) >= 2 and line[1] != " ":
                unstaged += 1
    if staged == 0 and unstaged == 0 and untracked == 0:
        return f"`{header}` (clean working tree)"
    return (
        f"`{header}` (staged: {staged}, modified/unstaged: {unstaged}, "
        f"untracked: {untracked})"
    )


def build_telemetry_block(repo_root: Path, goal_exists: bool) -> str:
    now_utc = dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%d %H:%M:%S UTC")

    rc_branch, current_branch = run_git(repo_root, "rev-parse", "--abbrev-ref", "HEAD")
    if rc_branch != 0 or not current_branch:
        current_branch = "unknown"

    # Prefer `main` ref for latest main telemetry; fall back to HEAD if unavailable.
    rc_main, _ = run_git(repo_root, "rev-parse", "--verify", "main")
    target_ref = "main" if rc_main == 0 else "HEAD"

    _, commit_hash = run_git(repo_root, "rev-parse", target_ref)
    _, commit_short = run_git(repo_root, "rev-parse", "--short", target_ref)
    _, commit_date = run_git(repo_root, "show", "-s", "--format=%ci", target_ref)
    _, commit_author = run_git(repo_root, "show", "-s", "--format=%an", target_ref)
    _, commit_subject = run_git(repo_root, "show", "-s", "--format=%s", target_ref)
    _, changed_files = run_git(
        repo_root, "show", "--stat", "--stat-width=100", "--format=", target_ref
    )
    _, recent_log = run_git(
        repo_root,
        "log",
        "-n",
        "10",
        "--date=short",
        "--pretty=format:- `%h` (%ad) %s — %an",
        target_ref,
    )

    status_summary = get_status_summary(repo_root)
    goal_status = "OK (`docs/collab/GOAL.md` present)" if goal_exists else "WARNING (`docs/collab/GOAL.md` missing!)"

    changed_block = changed_files if changed_files else "(no file changes recorded)"
    recent_block = recent_log if recent_log else "- (no commits found)"

    return "\n".join(
        [
            AUTO_START,
            f"- **Last Auto-Sync (UTC)**: `{now_utc}`",
            f"- **Active Branch**: `{current_branch}` (Telemetry Ref: `{target_ref}`)",
            f"- **Latest Commit**: `{commit_short}` (`{commit_hash}`)",
            f"- **Commit Timestamp**: `{commit_date}`",
            f"- **Commit Author**: `{commit_author}`",
            f"- **Commit Subject**: {commit_subject}",
            f"- **Tracked Status**: {status_summary}",
            f"- **GOAL.md Check**: {goal_status}",
            "",
            "### Latest Commit Changed Files",
            "```text",
            changed_block,
            "```",
            "",
            "### Recent Commits (`git log -n 10`)",
            recent_block,
            AUTO_END,
        ]
    )


def append_milestone(content: str, note: str) -> str:
    today = dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%d")
    entry = f"- `{today}`：{note.strip()}\n"
    if MILESTONE_END in content:
        return content.replace(MILESTONE_END, f"{entry}{MILESTONE_END}", 1)
    if AUTO_START in content:
        return content.replace(AUTO_START, f"{entry}\n{AUTO_START}", 1)
    return content.rstrip() + "\n" + entry


def update_progress_file(repo_root: Path, milestone: str | None) -> int:
    goal_path = repo_root / "docs" / "collab" / "GOAL.md"
    progress_path = repo_root / "docs" / "collab" / "PROGRESS.md"

    goal_exists = goal_path.is_file()
    if not goal_exists:
        print(
            "[collab-sync] WARNING: docs/collab/GOAL.md does not exist!",
            file=sys.stderr,
        )

    if not progress_path.is_file():
        print(
            f"[collab-sync] ERROR: {progress_path} not found.",
            file=sys.stderr,
        )
        return 1

    content = progress_path.read_text(encoding="utf-8")

    if milestone:
        content = append_milestone(content, milestone)

    telemetry_block = build_telemetry_block(repo_root, goal_exists)

    if AUTO_START in content and AUTO_END in content:
        start_idx = content.index(AUTO_START)
        end_idx = content.index(AUTO_END) + len(AUTO_END)
        updated = content[:start_idx] + telemetry_block + content[end_idx:]
    else:
        updated = content.rstrip() + "\n\n" + telemetry_block + "\n"

    if not updated.endswith("\n"):
        updated += "\n"

    progress_path.write_text(updated, encoding="utf-8")
    print(f"[collab-sync] Updated {progress_path.relative_to(repo_root)} (GOAL.md: {'OK' if goal_exists else 'MISSING'}).")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(
        description="Update docs/collab/PROGRESS.md telemetry block and optionally append a milestone note."
    )
    parser.add_argument(
        "--milestone",
        type=str,
        default=None,
        help="Optional dated milestone note to append to docs/collab/PROGRESS.md.",
    )
    args = parser.parse_args()

    repo_root = resolve_repo_root()
    return update_progress_file(repo_root, args.milestone)


if __name__ == "__main__":
    sys.exit(main())
