#!/usr/bin/env bash
# usage: bash scripts/capture/play.sh
# Opens the game from the current worktree (no capture stage) for the user to look around, holding the game lock;
# releases it when the game closes.
. "$(dirname "$0")/lib.sh"
lock_take "game open for the user" || exit 3
sound_on   # in case a muted capture run was cut off
cd "$WT" && env -u MCSLIME_CAPTURE_STAGE ./gradlew.bat runClient --console=plain > "$LOGS/play.log" 2>&1
echo "game exit $?"
lock_give
