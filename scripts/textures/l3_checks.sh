#!/bin/bash
# Regenerate docs/art_spec_v7/labyrinth_l3/check_results.txt (run from the worktree root)
I=.claude/skills/minecraft-texture-crafter/scripts/inspect_vanilla_texture.py
T=src/main/resources/assets/mcslime/textures/block
O=docs/art_spec_v7/labyrinth_l3/check_results.txt
export PYTHONIOENCODING=utf-8
: > $O
run() { echo "=== $1 (--kind $2)" >> $O; python -X utf8 -I $I $T/$1.png --kind $2 -o build/previews/labyrinth_l3/audit_$1.png 2>&1 | grep '^  \[' >> $O; }
for c in wine indigo cream lilac; do for s in "" _v1 _v2; do run labyrinth_${c}_brick$s bricks; done; done
for n in dream_grass_block_top dream_grass_block_top_v1 dream_grass_block_top_v2 dream_grass_block_side dream_soil labyrinth_coral_block lava_plant_soil; do run $n block; done
echo "=== model UV（L3 的模型，含新加的變體模型）" >> $O
python -X utf8 -I .claude/skills/minecraft-texture-crafter/scripts/inspect_model_uv.py labyrinth_pipe terrarium_display potted_lava_plant giant_lily_pad_ labyrinth_wine_brick labyrinth_indigo_brick labyrinth_cream_brick labyrinth_lilac_brick dream_grass_block 2>&1 | grep "^模型" >> $O
for n in dream_tuft dream_canopy dream_wisteria labyrinth_coral labyrinth_coral_fan labyrinth_anemone lava_plant terrarium_glass giant_lily_pad; do run $n auto; done
grep -c "⚠" $O
