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

# kill_my_game: stop only the java programs this script started from this worktree (never another worktree's, the user's own game or the daemon).
# The worktree's whole path has to match, up to the next separator: by its bare name "joint-test" also stopped the tests that ran in
# "joint-test-1225" (2026-12-25). And a program has to be younger than this script.
STARTED=$(date +%s)
kill_my_game() {
  MCS_PATH="$(cygpath -w "$WT")" MCS_SINCE="$STARTED" powershell -NoProfile -Command '
    $path = [regex]::Escape($env:MCS_PATH) + "(?![\w.-]|\\\.claude\\worktrees\\)"
    $since = [DateTimeOffset]::FromUnixTimeSeconds([long]$env:MCS_SINCE).LocalDateTime
    Get-CimInstance Win32_Process -Filter "name=`"java.exe`"" |
      Where-Object { $_.CommandLine -and $_.CreationDate -ge $since -and ($_.CommandLine -replace "/", "\") -match $path -and $_.CommandLine -notmatch "GradleDaemon" } |
      ForEach-Object { "closing program $($_.ProcessId)"; Stop-Process -Id $_.ProcessId -Force }'
}

# sound_off / sound_on: capture games run muted (user 2026-12-23). The master volume in this worktree's run/options.txt
# is kept in run/.master_volume while it is 0, so a run that was cut off is put right by the next sound_on.
sound_off() {
  local o="$WT/run/options.txt" k="$WT/run/.master_volume" v
  mkdir -p "$WT/run"; touch "$o"
  if [ ! -f "$k" ]; then
    v=$(sed -n 's/^soundCategory_master:\([0-9.]*\).*/\1/p' "$o" | head -1); echo "${v:-1.0}" > "$k"
  fi
  set_master 0.0
}
sound_on() {
  local k="$WT/run/.master_volume"
  [ -f "$k" ] || return 0
  set_master "$(cat "$k")" && rm -f "$k"
}
set_master() {
  local o="$WT/run/options.txt"
  if grep -q '^soundCategory_master:' "$o"; then sed -i "s/^soundCategory_master:[0-9.]*/soundCategory_master:$1/" "$o"
  else echo "soundCategory_master:$1" >> "$o"; fi
}

# check_vm_args: captures must never leave captureStage in the IntelliJ run args.
check_vm_args() {
  local f="$WT/build/moddev/clientRunVmArgs.txt" n
  n=$(grep -c captureStage "$f" 2>/dev/null || true)
  if [ "${n:-0}" != "0" ]; then echo "WARNING: $f has captureStage ($n) - remove it"; fi
}
