#!/usr/bin/env bash
# usage: bash scripts/capture/capture.sh <stage> <shot-regex> [log-name]
# Runs `MCSLIME_CAPTURE_STAGE=<stage> ./gradlew.bat runClient` from the current worktree while holding the game lock.
# Any other MCSLIME_* variables you export (MCSLIME_SHOT_SETS, MCSLIME_M4_MATCH, MCSLIME_CAPTURE_SEED, ...) pass through.
# Watchdog: if the game has started but no new screenshot matching <shot-regex> appears for 5 min (or the game never
# starts within 7 min), it kills only this worktree's java and retries once. Screenshots land in run/screenshots/.
# The game runs muted; the volume is put back afterwards (sound_off / sound_on in lib.sh).
set -u
. "$(dirname "$0")/lib.sh"
STAGE="$1"; RX="$2"; NAME="${3:-cap_$1}"
lock_take "capture $STAGE" || exit 3
trap 'sound_on; lock_give' EXIT
sound_off
cd "$WT" && mkdir -p run/screenshots
ls run/screenshots/ | grep -E "$RX" | while read -r f; do rm -f "run/screenshots/$f"; done
for try in 1 2; do
  LOG="$LOGS/$NAME.$try.log"
  MCSLIME_CAPTURE_STAGE="$STAGE" ./gradlew.bat runClient --no-watch-fs --console=plain > "$LOG" 2>&1 &
  GP=$!; launched=$(date +%s); last=$launched; n=0; started=0; stuck=0
  while kill -0 $GP 2>/dev/null; do
    sleep 10
    if [ $started -eq 0 ] && grep -q "FMLLoader" "$LOG"; then started=1; last=$(date +%s); fi
    c=$(ls run/screenshots/ | grep -cE "$RX")
    if [ "$c" != "$n" ]; then n=$c; last=$(date +%s); fi
    now=$(date +%s)
    if { [ $started -eq 1 ] && [ $((now - last)) -gt 300 ]; } || { [ $started -eq 0 ] && [ $((now - launched)) -gt 420 ]; }; then
      echo "STUCK >5 min (try $try, shots $n): killing this worktree's game"; kill_my_game; kill $GP 2>/dev/null; stuck=1; break
    fi
  done
  wait $GP; rc=$?
  echo "$STAGE try $try exit $rc, shots $n, log $LOG"
  [ $stuck -eq 0 ] && break
done
sound_on
lock_give
grep -E "BUILD|error:|Exception in" "$LOG" | head -6
ls run/screenshots/ | grep -E "$RX"
check_vm_args
