"""The drop out of the maze's secret way (dream_maze_secret_70.py) into the Waterworks' outer court (ww_strand_70.py): where it stands, for both.

SR2 has a steel pipe there, 21 across and aslant, out of the floor of the cave's last room through the hole in the court's roof, and a geyser on
either end: one comes and goes. The user wants one way only (no harm in the fall, no flying back, no way round the Shadow door from the Waterworks),
so it is an upright shaft inside the rock behind the court's north-western wall. It ends in a pool, and the way out of that is low: whoever comes back
through it, thrown up by a geyser or not, touches the water, and from there the jetpack's 24 blocks end far below the cave's floor.

  feet 131     the cave; a steel ring in the floor round the hole, as round SR2's pipe
  y 118..130   the shaft in the maze's pale rock (in dream_maze_secret)
  y 83..117    the same shaft in the court's violet rock (in ww_strand)
  y 80..82     the pool; its water stands at 82.89, the court's ledge outside at 83
"""
import numpy as np

MID, R, WALL = (-303, 77), 4.0, 3                                # the shaft's middle (a corner of four blocks), its radius, the rock round it
FEET, SEAM = 131, 118                                           # the cave's floor; the lowest layer of the maze's half
TOP_WATER, OUT = 82, range(-305, -301)                          # the pool's top layer; the way out, across


def disc(r):
    """the columns of the shaft (or of what is round it)"""
    n = int(r) + 1
    return {(MID[0] + a, MID[1] + b) for a in range(-n, n) for b in range(-n, n) if np.hypot(a + .5, b + .5) < r}


HOLE = disc(R)
RING = disc(R + 1.05) - HOLE
SHELL = disc(R + WALL + .1) - HOLE
