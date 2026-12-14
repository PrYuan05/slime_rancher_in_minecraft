S=.claude/skills/minecraft-texture-crafter/scripts; T=src/main/resources/assets/mcslime/textures/block
chk(){ out=$(PYTHONIOENCODING=utf-8 python -X utf8 -I $S/inspect_vanilla_texture.py $T/labyrinth_sky_$1.png --kind $2 2>&1 | grep -E "^\s+\[[0-9]+\]" | grep "⚠️" | grep -v "僅供參考"); echo "=== $1 ($2)"; [ -n "$out" ] && echo "$out"; }
for n in ashlar ashlar_v1 ashlar_v2 ashlar_v3 coursing coursing_v1 cornice pilaster voussoir keystone; do chk $n bricks; done
for n in smooth smooth_v1 pilaster_top; do chk $n chiseled; done
for n in copper_band copper_band_top; do chk $n chiseled; done
