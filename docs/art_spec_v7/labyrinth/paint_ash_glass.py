"""The clear grey glass of the lava zone's floor door, block labyrinth_ash_glass.

Step 0:
  what      the round door of glass in the floor of the floor switch room
  made of   clear glass, a little smoky; the dark cave is seen through it
  like      smoked glass
  vanilla   light_gray_stained_glass, without its frame, as labyrinth_dome_glass has none
  frames    SR2's scene file: envLabGlass, grey (no recording of this room)

Writes textures/block/labyrinth_ash_glass.png, its model, block state and item.
Usage: python -I docs/art_spec_v7/labyrinth/paint_ash_glass.py [--check]
"""
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from sky_kit import save  # noqa: E402

NAME = 'labyrinth_ash_glass'
PANE, FRAME = (150, 146, 156, 104), (158, 154, 164, 114)
SIDES = ('down', 'up', 'north', 'south', 'west', 'east')


def files():
    glass = np.full((16, 16, 4), FRAME, np.uint8)
    glass[1:15, 1:15] = PANE
    model = {'type': 'minecraft:model', 'model': f'mcslime:block/{NAME}'}
    return {
        f'textures/block/{NAME}.png': glass,
        f'models/block/{NAME}.json': {
            'parent': 'minecraft:block/block', 'render_type': 'minecraft:translucent',
            'textures': {'all': f'mcslime:block/{NAME}', 'particle': f'mcslime:block/{NAME}'},
            'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'shade_direction_override': 'up',
                          'faces': {f: {'uv': [0, 0, 16, 16], 'texture': '#all', 'cullface': f} for f in SIDES}}]},
        f'blockstates/{NAME}.json': {'variants': {'': {'model': f'mcslime:block/{NAME}'}}},
        f'items/{NAME}.json': {'model': model}}


if __name__ == '__main__' and save(files()) and '--check' in sys.argv:
    raise SystemExit(1)
