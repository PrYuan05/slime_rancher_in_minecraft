# scripts/

All of these run in Git Bash from the root of a worktree. Python always runs with `python -I`.

## capture/ — game lock, build, capture, comparison sheets
| Script | What it does |
|---|---|
| `lib.sh` | Shared helpers (`lock_take`, `lock_give`, `kill_my_game`, `check_vm_args`). The other scripts source it. It finds the main checkout from `git rev-parse --git-common-dir`, so no paths are hardcoded. |
| `capture.sh <stage> <shot-regex> [log]` | Takes the game lock, runs `MCSLIME_CAPTURE_STAGE=<stage> ./gradlew.bat runClient`, and keeps a 5-minute watchdog. If it hangs, it kills only this worktree's java and retries once. Other `MCSLIME_*` variables you export are passed through. |
| `build_then_capture.sh [<stage> <regex>]` | Runs `./gradlew.bat build` (compile plus all unit tests) under the lock and prints the test and failure counts. If the build passes, it goes on to the capture. |
| `gametest.sh` | Runs `runGameTestServer` under the lock and prints the summary line. It also restores `src/generated/.../models/block/`, which the generators rewrite with LF line endings. |
| `play.sh` | Opens the game (no stage) for the user to look around and holds the lock until the game closes. |
| `ref_sheet.py OUT TITLE NOTE row...` | Builds a sheet with three columns: SR2 reference, before, and after. Each row is `ref.png\|ref label\|before.png\|after.png\|label`. Use `-` for a missing image. |
| `pair_sheet.py <pairs.txt> <out.jpg>` | Smallest before/after sheet. Each line of `pairs.txt` is `label\|before.png\|after.png`. |

Logs go to `build/capture-logs/`, or to `MCSLIME_LOG_DIR` if set. Examples:
```bash
MCSLIME_SHOT_SETS=decor,sluice MCSLIME_M4_MATCH='sluice' bash scripts/capture/capture.sh labyrinth_l1 'labyrinth_l1_' sluice
MCSLIME_CAPTURE_SEED=777 MCSLIME_CAPTURE_STORY_ONLY=7,9 bash scripts/capture/capture.sh story_anchors 'story_' gates
```

## nbt/ — inspecting the generated story structures (`src/generated/resources/data/mcslime/structure/story/*.nbt`)
- `nbtlist.py <nbt>`: palette and block counts, in pure Python.
- `nbtfront.py <nbt> <out.png>`: draws the front face of the structure as a PNG.
- `nbtcells.py <nbt> scripts/nbt/nbtlist.py x,y,z ...`: the block at each cell and the one below it.
- `nbtrow.py <nbt> scripts/nbt/nbtlist.py <x|z> <fixed> <lo,hi> <y0> <y1>`: one row of blocks, top to bottom.
- `nbtleak.py <nbt> - scripts/nbt/nbtlist.py`: fluids that would spill out of the structure.
- `glowsight.py`: checks whether trees hide the lights when seen from the door. Run as `N=<nbt> P=scripts/nbt/nbtlist.py python -I scripts/nbt/glowsight.py`.

## sr2ref/ — measuring SR2 models from `sr2_resource/` (main checkout)
- `glball.py <in.glb> <out.png>`: renders the whole mesh in grey from four views.
- `glbmesh.py <in.glb> <mesh> <out.png>`: renders one named mesh.
- `glbbounds.py` / `glbparts.py <glb...>`: outer bounds and parts, used to get SR2 proportions.
- `render_beam_devices.py <sr2 Assets dir> <out.png>`: renders the beam projector, light source and orb.
- `make_winca.py <out.pem>`: builds a CA bundle from the Windows certificate stores, for yt-dlp (`SSL_CERT_FILE=<out.pem>` plus `--compat-options no-certifi`).

## audio/
- `process_sfx.py <mode> <src.ogg> <dst.ogg> [arg]`: mono, 44.1 kHz, libvorbis q5.
  - `oneshot`: trim below −60 dB, 0.3 s squared fade-out, peak 0.89.
  - `step [dB]`: trim below −55 dB, 0.06 s fade, body RMS −30 dB.
  - `loop [sec]`: equal-power crossfade of the tail into the head (about 3 s for zone beds, 1.5 s for short loops), then check the seam.

## textures/
- `l3_checks.sh`: rewrites `docs/art_spec_v7/labyrinth_l3/check_results.txt`.
- `sky_check.sh`: prints only the ⚠ lines for the `labyrinth_sky_*` textures.
- The checker scripts themselves are in `.claude/skills/minecraft-texture-crafter/scripts/`.

## collab/ (old)
These are from the Antigravity/partner branch model and are no longer used. See `docs/collab/WORKFLOW.md`.
