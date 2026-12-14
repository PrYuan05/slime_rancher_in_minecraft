#!/usr/bin/env bash
# usage: bash scripts/capture/build_then_capture.sh [<stage> <shot-regex>]
# Holds the game lock for `./gradlew.bat build` (compile + all unit tests); if it passes and a stage is given,
# goes straight on to capture.sh. `test --rerun` forces the tests to run even when Gradle has cached results. Prints the tests/failures counts from build/test-results.
set -u
. "$(dirname "$0")/lib.sh"
lock_take "build+test" || exit 3
cd "$WT" && ./gradlew.bat build test --rerun --no-watch-fs --console=plain > "$LOGS/build.log" 2>&1; rc=$?
lock_give
echo "build exit $rc: $(grep -E 'BUILD (SUCCESSFUL|FAILED)' "$LOGS/build.log" | tail -1)"
grep -E "error:|FAILED|tests completed" "$LOGS/build.log" | head -15
python -I - <<'PY'
import glob, re
t = f = 0
for p in glob.glob('build/test-results/test/*.xml'):
    h = open(p, encoding='utf-8').read(600)
    m = re.search(r'tests="(\d+)".*?failures="(\d+)"', h, re.S)
    if m: t += int(m[1]); f += int(m[2])
print(f'unit tests: {t}, failures: {f}')
PY
[ $rc -ne 0 ] && exit $rc
[ $# -ge 2 ] && exec bash "$(dirname "$0")/capture.sh" "$1" "$2"
exit 0
