#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(git rev-parse --show-toplevel)"
cd "$REPO_ROOT"

usage() {
  cat <<'EOF'
Usage:
  bash scripts/collab/sync_partner.sh                        # Fetch & inspect all origin/partner/* and origin/claude/* branches
  bash scripts/collab/sync_partner.sh <remote-branch>        # Fetch & inspect a specific remote branch (e.g. origin/partner/ai-collab)
  bash scripts/collab/sync_partner.sh --merge <remote-branch> # Fetch & cleanly merge the partner branch into main (--no-ff)
  bash scripts/collab/sync_partner.sh -h | --help            # Show this help message
EOF
}

MERGE_MODE=0
TARGET_BRANCH=""

while [[ $# -gt 0 ]]; do
  case "$1" in
    -h|--help)
      usage
      exit 0
      ;;
    --merge)
      MERGE_MODE=1
      shift
      if [[ $# -eq 0 ]]; then
        echo "[sync-partner] ERROR: --merge requires a <remote-branch> argument." >&2
        usage >&2
        exit 1
      fi
      TARGET_BRANCH="$1"
      shift
      ;;
    *)
      if [[ -z "$TARGET_BRANCH" ]]; then
        TARGET_BRANCH="$1"
        shift
      else
        echo "[sync-partner] ERROR: Unexpected argument: $1" >&2
        usage >&2
        exit 1
      fi
      ;;
  esac
done

echo "[sync-partner] Fetching all remotes (--all --prune)..."
if [[ -n "$(git remote)" ]]; then
  git fetch --all --prune
  git fetch origin '+refs/heads/partner/*:refs/remotes/origin/partner/*' '+refs/heads/claude/*:refs/remotes/origin/claude/*' 2>/dev/null || true
else
  echo "[sync-partner] No git remotes configured; skipping fetch."
fi

inspect_branch() {
  local branch="$1"
  echo ""
  echo "========================================================================"
  echo "Partner Branch: $branch"
  echo "========================================================================"

  if ! git rev-parse --verify "$branch" >/dev/null 2>&1; then
    echo "[sync-partner] ERROR: Branch '$branch' does not exist." >&2
    return 1
  fi

  local ahead_count
  ahead_count="$(git rev-list --count "main..$branch" 2>/dev/null || echo "0")"
  echo "Commits ahead of main: $ahead_count"

  if [[ "$ahead_count" -gt 0 ]]; then
    echo ""
    echo "--- Commits (main..$branch) ---"
    git log --oneline -n 20 "main..$branch"
  fi

  echo ""
  echo "--- Changed Files vs main (git diff --stat main...$branch) ---"
  local diff_stat
  diff_stat="$(git diff --stat "main...$branch")"
  if [[ -n "$diff_stat" ]]; then
    echo "$diff_stat"
  else
    echo "(no file differences vs main)"
  fi

  echo ""
  echo "--- Partner Progress (docs/collab/PARTNER_PROGRESS.md) ---"
  if git cat-file -e "$branch:docs/collab/PARTNER_PROGRESS.md" 2>/dev/null; then
    git show "$branch:docs/collab/PARTNER_PROGRESS.md"
  else
    echo "(docs/collab/PARTNER_PROGRESS.md not present on $branch)"
  fi
}

if [[ "$MERGE_MODE" -eq 1 ]]; then
  CURRENT_BRANCH="$(git rev-parse --abbrev-ref HEAD)"
  if [[ "$CURRENT_BRANCH" != "main" ]]; then
    echo "[sync-partner] ERROR: --merge must be run from 'main' (currently on '$CURRENT_BRANCH')." >&2
    exit 1
  fi

  if [[ -n "$(git status --porcelain)" ]]; then
    echo "[sync-partner] ERROR: Working tree is not clean. Commit or stash changes before merging." >&2
    exit 1
  fi

  inspect_branch "$TARGET_BRANCH"

  echo ""
  echo "[sync-partner] Merging '$TARGET_BRANCH' into 'main' (--no-ff)..."
  git merge --no-ff "$TARGET_BRANCH" -m "merge: integrate partner branch $TARGET_BRANCH into main"
  echo "[sync-partner] Merge completed cleanly."
  exit 0
fi

if [[ -n "$TARGET_BRANCH" ]]; then
  inspect_branch "$TARGET_BRANCH"
  exit 0
fi

mapfile -t PARTNER_BRANCHES < <(
  git for-each-ref --format='%(refname:short)' \
    'refs/remotes/origin/partner/*' \
    'refs/remotes/origin/claude/*'
)

if [[ "${#PARTNER_BRANCHES[@]}" -eq 0 ]]; then
  echo "[sync-partner] No remote partner branches found matching origin/partner/* or origin/claude/*."
  echo "[sync-partner] Ready to proceed on main."
  exit 0
fi

echo "[sync-partner] Found ${#PARTNER_BRANCHES[@]} partner branch(es): ${PARTNER_BRANCHES[*]}"
for br in "${PARTNER_BRANCHES[@]}"; do
  inspect_branch "$br"
done
