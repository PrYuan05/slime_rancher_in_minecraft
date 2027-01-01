"""The glass of the sky garden's dome, block labyrinth_dome_glass.

Step 0:
  what      the big panes between the dark ribs of the dome over the sky garden (SR2's glassDome); 2,924 blocks at 70%
  made of   thick pale green glass, a little milky, smooth: nothing on it but the light
  like      greenhouse glass, sea glass
  vanilla   light_blue_stained_glass, which stood there: a pane of one colour with a frame. Its frame drew a grid over the whole
            dome and its sides were unequally bright, so that every step of the dome showed. Here there is none, and all six sides are
            as bright as the top. Until 2027-01-01 a frame 4% lighter than the pane was left; the user asked for large panes that do
            not look put together, and it showed in every block and in every piece of a round pane
  frames    the user's recordings of the garden, on the sheet the user has seen (2026-12-24): from inside SR2's dome is pale green
            and shows no seams

Kept plain on purpose: any mark on it would come back in every block and make the grid again.

Writes textures/block/labyrinth_dome_glass.png (and _plain, the same: the bent windows of copper_trim.py are told apart by it), its model, block state and item.
Usage: python -I docs/art_spec_v7/labyrinth/paint_dome_glass.py [--check]
"""
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from sky_kit import save  # noqa: E402

NAME = 'labyrinth_dome_glass'
PANE = 144, 180, 146, 128
SIDES = ('down', 'up', 'north', 'south', 'west', 'east')


def files():
    glass = np.full((16, 16, 4), PANE, np.uint8)
    model = {'type': 'minecraft:model', 'model': f'mcslime:block/{NAME}'}
    return {
        f'textures/block/{NAME}.png': glass, f'textures/block/{NAME}_plain.png': glass,
        f'models/block/{NAME}.json': {
            'parent': 'minecraft:block/block', 'render_type': 'minecraft:translucent',
            'textures': {'all': f'mcslime:block/{NAME}', 'particle': f'mcslime:block/{NAME}'},
            'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'shade_direction_override': 'up',
                          'faces': {f: {'uv': [0, 0, 16, 16], 'texture': '#all', 'cullface': f} for f in SIDES}}]},
        f'blockstates/{NAME}.json': {'variants': {'': {'model': f'mcslime:block/{NAME}'}}},
        f'items/{NAME}.json': {'model': model}}


if __name__ == '__main__' and save(files()) and '--check' in sys.argv:
    raise SystemExit(1)
