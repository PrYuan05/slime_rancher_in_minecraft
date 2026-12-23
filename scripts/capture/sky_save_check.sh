#!/usr/bin/env bash
# usage: bash scripts/capture/sky_save_check.sh <old-worktree> [new] [make] [open] [keep]      (no step named = new make open)
# Does the world stand up to the new Sky map (#224, in main since #243)? Run from a worktree of today's main that has the
# sky_save_check stage; <old-worktree> is one of the main before it (ce638c412) with the same stage.
#   new   a fresh world: through the portal, on foot to the foot of each of the five bridges, out by the plaza's gate
#   make  the OLD version: a fresh world that has only seen the portal's landing at view distance 8, with some progress, things in
#         the player's hands, money, upgrades and a teleporter and chest in either level (saved as ssc_old)
#   open  a COPY of that world opened with today's version, which backs its labyrinth up and lays it again: the same walk
#   keep  the same copy, but marked as today's map first, so that nothing is laid again: what it was like before the reset
#         was written, with photos of the seam where the way ends
# Only worlds named ssc_* in the two worktrees' own run/saves are made, copied or removed: never the user's saves.
# Each step goes through capture.sh (game lock, muted, watchdog). Photos: run/screenshots/sky_save_<step>_*.png
set -u
HERE="$(cd "$(dirname "$0")/../.." && pwd)"
OLD="$(cd "$1" && pwd)" || exit 2; shift
STEPS="${*:-new make open}"
LOGD="$HERE/build/capture-logs"; mkdir -p "$LOGD"
export MCSLIME_LOG_DIR="$LOGD" MCSLIME_CAPTURE_SEED=777
# unlocked in the made world, and looked at in every step: the Twin, a harmonizer, a Shadow door, a statue door and a collector
export MCSLIME_SSC_FLAG=link:labyrinth_twin_return,harmonizer:gold,labyrinth:sky_sundial,labyrinth:lava_sky_shortcut,labyrinth:collector_lava_tank_booster

fresh() { rm -rf "$1/run/saves/$2"; }   # only ever called with an ssc_ name below
results() { echo "== $1"; sed -n 's/.*\[SkySaveCheck\] RESULT //p' "$(ls -t "$LOGD/ssc_$1".*.log | head -1)"; }

for step in $STEPS; do
  case "$step" in
    new) fresh "$HERE" ssc_new
         (cd "$HERE" && MCSLIME_SSC_MODE=new MCSLIME_SSC_WORLD=ssc_new bash scripts/capture/capture.sh sky_save_check '^sky_save_new_' ssc_new) ;;
    make) fresh "$OLD" ssc_old
         (cd "$OLD" && MCSLIME_SSC_MODE=make MCSLIME_SSC_WORLD=ssc_old MCSLIME_SSC_VIEW=8 bash scripts/capture/capture.sh sky_save_check '^sky_save_make_' ssc_make) ;;
    open|keep) [ -f "$OLD/run/saves/ssc_old/level.dat" ] || { echo "no $OLD/run/saves/ssc_old: run the make step first"; exit 1; }
         fresh "$HERE" ssc_copy
         mkdir -p "$HERE/run/saves" && cp -r "$OLD/run/saves/ssc_old" "$HERE/run/saves/ssc_copy"
         if [ "$step" = keep ]; then
           sed -n 's/.* MAP_VERSION = \([0-9]*\);.*/\1/p' "$HERE/src/main/java/com/pryuan/mcslime/world/labyrinth/LabyrinthLayout.java" \
             > "$HERE/run/saves/ssc_copy/dimensions/mcslime/grey_labyrinth/mcslime_map_version.txt"
         fi
         (cd "$HERE" && MCSLIME_SSC_MODE=$step MCSLIME_SSC_WORLD=ssc_copy bash scripts/capture/capture.sh sky_save_check "^sky_save_${step}_" "ssc_$step") ;;
    *) echo "unknown step $step"; exit 2 ;;
  esac
  results "$step"
done

cat <<'T'
== expected (as measured in the game, 2026-12-23)
new : landing yes; five ways yes (about 271 core, 233 lava, 373 dream, 429 water, 297 terrarium steps); one twin at 28,116,-15; four doors of 28; gate yes
open: opened at the portal's landing, marker [1, backup ...], a backup; then the same as new, but no twin (it has burst) and its
      return portal up (look: 9 x RETURN_PAD is story_portal); the flagged door, statues, harmonizer and collector look it; belongings
      the same as in make, teleporters on channel 3: 1 (2 in make)
keep: opened where the player left, marker [1], no backup; landing yes; way core NO, the other four yes (about 157 lava,
      125 dream, 130 water, 219 terrarium); one twin at 88,81,70; no sky_sundial_east door; gate yes
T
