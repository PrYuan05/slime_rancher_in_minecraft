"""The stained glass of the Terrarium's lookout, six pale panes: textures only, scripts/sr2/copper_trim.py lays them between its bronze lines.

Step 0:
  what      the panes of the half dome over the lookout's garden (SR2's StainedGlass_Glass in zoneLabyrinthTerrarium_JungleGlacier)
  made of   milky coloured glass with the day behind it: it hides what stands outside and glows in very pale colours
  like      opalescent church glass, the pale fields of a Tiffany window
  vanilla   the six stained glasses that stood there. Theirs are strong colours, 40% there, with a frame of 64%: the frame drew a
            grid over the whole window and the pane between was grey rather than pale. Here a pane is 82% there and has no frame
  frames    the user's recording of the garden (play4/seg_010, 29 to 39 s, 14:48 on the game's clock), on the greenhouse group's
            sheet of building 11b. Panes measured there, away from the sun: violet eacefe, blue dff2fa, mint c9f8d8, peach f9be99,
            yellow f0e096, pink fee6f6. SR2 lays 6b9bff, a47af5, 57f394, f4a85a, f4f076 and lets the sun wash them out

A colour here is what makes the pane look so over the maze's sky by day (c8bed7). One colour to a picture on purpose, as in labyrinth_dome_glass:
a pane is laid from its corner in every piece of the window, so that any mark on it would come back in each and make the grid again; and pieces
that overlap show twice as strong there, the less so the denser the glass is.

Writes textures/block/labyrinth_stained_glass_<colour>.png, named after the game's glass each stands in for.
Usage: python docs/art_spec_v7/labyrinth/paint_stained_glass.py [--check]
"""
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from sky_kit import save  # noqa: E402

THERE = 210                                                            # of 255: how much of a pane is glass, the rest is what lies behind
PANES = {'pink': (255, 219, 236), 'magenta': (241, 210, 255), 'light_blue': (195, 231, 255),
         'yellow': (255, 244, 148), 'orange': (255, 197, 143), 'lime': (194, 248, 210)}


def files():
    return {f'textures/block/labyrinth_stained_glass_{name}.png': np.full((16, 16, 4), (*c, THERE), np.uint8) for name, c in PANES.items()}


if __name__ == '__main__' and save(files()) and '--check' in sys.argv:
    raise SystemExit(1)
