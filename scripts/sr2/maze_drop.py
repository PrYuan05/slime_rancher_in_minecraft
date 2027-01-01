"""The drop out of the maze's secret way (dream_maze_secret_70.py) into the Waterworks' outer court (ww_strand_70.py): where it stands, for both.

SR2 has a steel pipe there, 21 across and aslant, out of the floor of the cave's last room through the hole in the court's roof, and a geyser on
either end: one comes and goes. The user wants one way only (no harm in the fall, no flying back, no way round the Shadow door from the Waterworks),
so it is an upright shaft inside the rock behind the court's north-western wall. It ends in a pool, and the way out of that is low: whoever comes back
through it, thrown up by a geyser or not, touches the water, and from there the jetpack's 24 blocks end far below the cave's floor.

  feet 131     the cave; round the hole a frame of turned parts (rim). SR2 has a ring of steel arcs there; the bronze, the rivets and the lining are ours
  y 129..130   a round steel lining in front of the rock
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
SHELL = disc(R + WALL + .1) - HOLE

# --- the frame: how far from the middle its flat sides stand (24 of them), and how high over the floor, in pixels. The corners of the hole's blocks lie 3.61 to 4.47 out
SIDES, IN = 24, 3.35
LIP, BAND, EDGE = (IN, 3.85, 3.5), (3.82, 4.57, 2), (4.54, 4.77, 1)    # a bronze collar, a flat steel band, a thin bronze edge
STUDS, STUD = 8, (4.2, 4, 1)                                    # bronze rivets on the band: how far out, how wide, how high over it
LINING, DEEP = 3.42, 2                                          # the steel lining, two courses of a block


def rim(trim):
    """lays the frame round the hole and its lining (copper_trim: the pieces wait for its place())"""
    turn, mid = np.pi / SIDES, np.array([MID[0], FEET, MID[1]], float)
    X, UP, Z = np.eye(3)
    way = lambda a: (X * np.cos(a) + Z * np.sin(a), Z * np.cos(a) - X * np.sin(a))                   # outwards, and along the edge
    half = lambda r: r * np.tan(turn) + .02                     # of a side that stands r out; .02: parts lie on eighths of a pixel, that leaves no slit between two
    for k in range(SIDES):                                       # one side looks each of the eight ways
        out, side = way(2 * turn * k)

        def ring(lo, hi, low, high, mat, under=0):
            trim.box(mid + out * (lo + hi) / 2 + UP * (low + high) / 32, side, out, UP, (half(hi), (hi - lo) / 2, (high - low) / 32), mat, (0, 0, 1, 1, under, 1))

        for (lo, hi, high), mat in ((LIP, 'bronze'), (BAND, 'steel'), (EDGE, 'bronze')):
            ring(lo, hi, -1.5, high, mat)
        for c in range(DEEP):
            trim.box(mid + out * (LINING + .05) - UP * (c + .5), side, UP, -out, (half(LINING + .1), .5, .05), 'steel', (0, 0, 1, 1, 1, 1))
        ring(LINING + .05, R + .5, -16 * DEEP - 1.5, -16 * DEEP + .5, 'bronze', 1)   # shuts the slit before the rock; behind the lining, or whoever falls along the edge lands on it
    far, wide, high = STUD
    for k in range(STUDS):
        out, side = way(2 * np.pi * k / STUDS)
        for s in np.arange(4) * np.pi / 4:                       # eight sided: a bar from each side to the one across
            trim.box(mid + out * far + UP * (BAND[2] + high / 2 - .25) / 16, out * np.cos(s) + side * np.sin(s), side * np.cos(s) - out * np.sin(s), UP,
                     np.array([wide, wide * np.tan(np.pi / 8), high + .5]) / 32, 'bronze', (1, 1, 0, 0, 0, 1))
