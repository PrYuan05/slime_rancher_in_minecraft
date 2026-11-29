#!/usr/bin/env python3
"""Auto-sync Partner AI (Claude Code) telemetry in docs/collab/PARTNER_PROGRESS.md.

Mirrors scripts/collab/update_collab_docs.py, updating ONLY the
`<!-- PARTNER-AUTO-SYNC:START --> ... <!-- PARTNER-AUTO-SYNC:END -->` block
without overwriting human/agent-written deliverable tables or open questions.

Safe to invoke on `main`: when on `main`, it exits cleanly with code 0 without
modifying `docs/collab/PARTNER_PROGRESS.md`.
"""

from __future__ import annotations

import datetime as dt
import subprocess
import sys
from pathlib import Path

AUTO_START = "<!-- PARTNER-AUTO-SYNC:START -->"
AUTO_END = "<!-- PARTNER-AUTO-SYNC:END -->"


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


def resolve_base_ref(repo_root: Path) -> str | None:
    for candidate in ("origin/main", "main"):
        rc, _ = run_git(repo_root, "rev-parse", "--verify", candidate)
        if rc == 0:
            return candidate
    return None


def build_telemetry_block(repo_root: Path, current_branch: str) -> str:
    now_utc = dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%d %H:%M:%S UTC")

    _, head_full = run_git(repo_root, "rev-parse", "HEAD")
    _, head_short = run_git(repo_root, "rev-parse", "--short", "HEAD")

    base_ref = resolve_base_ref(repo_root)
    if base_ref:
        rc_mb, merge_base_short = run_git(
            repo_root, "merge-base", base_ref, "HEAD"
        )
        if rc_mb == 0 and merge_base_short:
            _, mb_short = run_git(
                repo_root, "rev-parse", "--short", merge_base_short
            )
            base_display = f"`{mb_short}` (merge-base with `{base_ref}`)"
        else:
            _, base_short = run_git(repo_root, "rev-parse", "--short", base_ref)
            base_display = f"`{base_short}` (`{base_ref}`)"
        _, diff_files = run_git(
            repo_root, "diff", "--name-status", f"{base_ref}...HEAD"
        )
    else:
        base_display = "`unknown` (`origin/main` not found)"
        diff_files = ""

    _, wt_status = run_git(repo_root, "status", "--short")
    _, recent_log = run_git(
        repo_root,
        "log",
        "-n",
        "10",
        "--date=short",
        "--pretty=format:- `%h` (%ad) %s — %an",
        "HEAD",
    )

    diff_block = diff_files if diff_files else "(no committed file differences vs base)"
    recent_block = recent_log if recent_log else "- (no commits found)"

    lines = [
        AUTO_START,
        f"- **Last Partner Auto-Sync (UTC)**: `{now_utc}`",
        f"- **Partner Branch**: `{current_branch}`",
        f"- **HEAD Commit**: `{head_short}` (`{head_full}`)",
        f"- **Base `origin/main` Commit**: {base_display}",
        "",
        f"### Files Changed Relative to `{base_ref or 'origin/main'}` (`git diff --name-status`)",
        "```text",
        diff_block,
        "```",
    ]

    if wt_status:
        lines.extend(
            [
                "",
                "### Uncommitted Working Tree Status (`git status --short`)",
                "```text",
                wt_status,
                "```",
            ]
        )

    lines.extend(
        [
            "",
            "### Recent Commits on Partner Branch (`git log -n 10`)",
            recent_block,
            AUTO_END,
        ]
    )

    return "\n".join(lines)


def update_partner_progress(repo_root: Path) -> int:
    rc_branch, current_branch = run_git(
        repo_root, "rev-parse", "--abbrev-ref", "HEAD"
    )
    if rc_branch != 0 or not current_branch:
        current_branch = "unknown"

    if current_branch == "main":
        print("On main branch; skipping partner auto-sync.")
        return 0

    progress_path = repo_root / "docs" / "collab" / "PARTNER_PROGRESS.md"
    if not progress_path.is_file():
        print(
            f"[partner-sync] ERROR: {progress_path} not found.",
            file=sys.stderr,
        )
        return 1

    content = progress_path.read_text(encoding="utf-8")
    telemetry_block = build_telemetry_block(repo_root, current_branch)

    if AUTO_START in content and AUTO_END in content:
        start_idx = content.index(AUTO_START)
        end_idx = content.index(AUTO_END) + len(AUTO_END)
        updated = content[:start_idx] + telemetry_block + content[end_idx:]
    else:
        updated = content.rstrip() + "\n\n" + telemetry_block + "\n"

    if not updated.endswith("\n"):
        updated += "\n"

    progress_path.write_text(updated, encoding="utf-8")
    print(
        f"[partner-sync] Updated {progress_path.relative_to(repo_root)} "
        f"(branch: {current_branch})."
    )
    return 0


def main() -> int:
    repo_root = resolve_repo_root()
    return update_partner_progress(repo_root)


if __name__ == "__main__":
    sys.exit(main())
