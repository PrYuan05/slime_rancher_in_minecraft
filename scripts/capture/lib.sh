#!/usr/bin/env bash
# Shared helpers for the capture scripts. Source it: . scripts/capture/lib.sh
# WT   = the worktree you run from (git toplevel)
# MAIN = the main checkout (holds docs/collab/locks/game.lock, sr2_resource/, the shared build/ jars)
# LOGS = where run logs go (MCSLIME_LOG_DIR, else build/capture-logs inside the worktree)
WT="$(git rev-parse --show-toplevel)"
MAIN="$(cd "$(git rev-parse --git-common-dir)/.." && pwd)"
LOCK="$MAIN/docs/collab/locks/game.lock"
LOGS="${MCSLIME_LOG_DIR:-$WT/build/capture-logs}"
mkdir -p "$LOGS"

# lock_take "<what>": wait (up to 2 h) for the shared game lock, then write an owner line.
# Every gradle run that builds, tests or opens the game holds this lock.
lock_take() {
  local i
  for i in $(seq 1 1440); do
    if mkdir "$LOCK" 2>/dev/null; then
      LOCK_TAG="owner: $(basename "$WT") ($(git rev-parse --abbrev-ref HEAD)), $1, $(date '+%F %T')"
      echo "$LOCK_TAG" > "$LOCK/owner"
      trap lock_give EXIT
      return 0
    fi
    sleep 5
  done
  echo "STILL LOCKED: $(cat "$LOCK/owner" 2>/dev/null)"; return 3
}

# lock_give: release the lock, but only if it is still ours.
lock_give() {
  if [ -n "$LOCK_TAG" ] && [ "$(cat "$LOCK/owner" 2>/dev/null)" = "$LOCK_TAG" ]; then
    rm -r "$LOCK"; LOCK_TAG=""
  fi
}

# kill_my_game: stop only the java started from this worktree (never the user's own game, never the daemon).
kill_my_game() {
  local name; name="$(basename "$WT")"
  powershell -NoProfile -Command "Get-CimInstance Win32_Process -Filter \"name='java.exe'\" | Where-Object { \$_.CommandLine -match '$name' -and \$_.CommandLine -notmatch 'GradleDaemon' } | ForEach-Object { Stop-Process -Id \$_.ProcessId -Force }"
}

# check_vm_args: captures must never leave captureStage in the IntelliJ run args.
check_vm_args() {
  local f="$WT/build/moddev/clientRunVmArgs.txt" n
  n=$(grep -c captureStage "$f" 2>/dev/null || true)
  if [ "${n:-0}" != "0" ]; then echo "WARNING: $f has captureStage ($n) - remove it"; fi
}
