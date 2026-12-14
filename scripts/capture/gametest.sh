#!/usr/bin/env bash
# usage: bash scripts/capture/gametest.sh
# Runs runGameTestServer under the game lock and prints the summary line. Afterwards it restores the generated block
# models (the generators rewrite unchanged models with LF line endings).
. "$(dirname "$0")/lib.sh"
lock_take "runGameTestServer" || exit 3
cd "$WT" && ./gradlew.bat runGameTestServer --no-watch-fs --console=plain > "$LOGS/gametest.log" 2>&1; rc=$?
lock_give
grep -E "required tests (passed|failed)|tests failed|All [0-9]+ required" "$LOGS/gametest.log" | tail -3
git checkout -- src/generated/resources/assets/mcslime/models/block/ 2>/dev/null
exit $rc
