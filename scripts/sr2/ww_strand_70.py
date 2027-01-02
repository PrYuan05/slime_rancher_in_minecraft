"""The Waterworks' outer court at 70%, to sr2_bld/ww_strand.nbt.

SR2's cellWaterworksEntryStrand (zoneLabStrandEntrance) is a rock cave with buildings let into it. The rock is SR2's own, one bit
a block (ww_strand_rock.py); everything built is cut from sizes measured in the model, in half blocks, so that walls stay flat and
rounds stay round. A half block becomes a stair or a slab. Frame and helpers: ww_corridor_70.py, whose north door (x -287..-280,
z 165, floor 74) is this building's south door. Buildings stand symmetrical about x = -283.5, the middle of that door.

  portal cave   z 63..87, floor 92: the way in, a plaza in a bronze ring, ruins; a bronze arch leads out
  dish          middle (-283.5, 106.5), 27 across, water at 86; two pipes lead to the corner platforms, floor 87, with an alcove each
  drums         what the dish stands on, down to y 42; round platforms and geysers between them
  south front   z 144: the great arch, a half-round platform (81) and the hall that slopes down to the gold ring door
  below y 36    open: SR2's abyss
  maze's drop   middle (-303, 77), in the rock behind the north-western wall, y 80..117: where one falls in from Dreamland's maze (maze_drop.py)

The mechanisms and the falling water are left out of the file and listed in ww_strand_mechs.json; --with-mechs=<file.nbt> also
writes a copy that has them, for photos.

Run from the root of the repo: python -I scripts/sr2/ww_strand_70.py [--out=<.nbt>] [--with-mechs=<.nbt>]
"""
import sys, os, re, json, random, collections
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage
import sr2_building
import ww_stones as stones
import ww_corridor_70 as ww
import maze_drop as drop
from ww_corridor_70 import G, MECH, POOLS, L, WATER, SOUTH, NORTH, STAIR, SIDE, FLAT, add, full, put, ivy, kelp, reef, statue, log

OUT = 'src/main/resources/data/mcslime/structure/sr2_bld/ww_strand.nbt'
LO, HI = np.array((-334, 36, 58)), np.array((-232, 128, 165))
ww.HI = HI
CX, CZ = -283.5, 106.5                                       # the court's middle line, and the dish on it
KIND = ['', ww.WALL, ww.STONE, ww.FLOOR, ww.STEEL, ww.SAND, L + 'violet_rock', 'mcslime:sr2_soft_rock', L + 'dusk_brick', L + 'lilac_brick', 'mcslime:sr2_soft_rock_dark', WATER]
AIR, WALL, STONE, FLOOR, STEEL, SAND, ROCK, PINK, DUSK, LILAC, DARK, WET = range(12)
CUT = {WALL, STONE, FLOOR, ROCK, PINK, DUSK, LILAC}   # these have stairs and slabs
FALLS = {}                                                   # name -> the cells of falling water


# --- the cave ---

BX, BY, BZ = np.meshgrid(*[np.arange(a, b) + .5 for a, b in zip(LO, HI)], indexing='ij', sparse=True)
COURT = [(-319, 98), (-319, 129), (-304, 144), (-263, 144), (-248, 129), (-255.5, 101), (-266, 94), (-268, 84), (-292, 83), (-303, 83), (-316, 89), (-321, 98)]
ROOF = ([58, 88, 100, 115, 130, 165], [106, 107, 112, 118, 121.5, 121.5])
CAVE = (-275.5, 75)
ALCOVES = ((-1, CX - 32), (1, CX + 32))                      # which side, and the middle of its round room (z 145.5)


def polygon(points, x, z):
    hit = np.zeros(np.broadcast_shapes(x.shape, z.shape), bool)
    for (a, b), (c, d) in zip(points, points[1:] + points[:1]):
        if b != d:
            hit ^= ((b > z) != (d > z)) & (x < a + (z - b) * (c - a) / (d - b))
    return hit


def toward_court(x, z, side, ax):
    """how far from the alcove's middle towards the court, and how far off that line"""
    a, b = (x - ax) * -side, z - 145.5
    return (a - b) / 2 ** .5, (a + b) / 2 ** .5


def hall_floor(z):
    return np.clip(81 - .5 * np.floor(np.maximum(z - 145, 0)), 74, 81)


def rooms(x, y, z):
    """the open space, but for the rock and what is built in it"""
    dx = np.abs(x - CX)
    arch = lambda u, y0, spring, r: (y > y0) & ((y < spring) & (u < r) | (u * u + (np.maximum(y, spring) - spring) ** 2 < r * r) & (y >= spring))
    a = polygon(COURT, x, z) & (y < np.interp(z, *ROOF)) & (y > np.where((z < 94) & (x > -290), 80, 0))
    a = a | (np.hypot(x - CAVE[0], z - CAVE[1]) < 12.5) & (y > 92) & (y < 104)
    a = a | (np.abs(x + 276.5) < 5) & (z > 80) & (z < 96) & (y > 91) & (y < 101)
    a = a | (dx > 11) & (dx < 16.5) & (z > 143) & (z < 145) & (y > 84) & (y < 103)                                   # sunk panels
    a = a | (z > 143) & (z < 147) & arch(dx, 81, 104, 6.5) | (z >= 147) & (z < 150) & arch(dx, np.minimum(hall_floor(z), 81), 98, 6.5)
    a = a | (z >= 150) & (z < 163) & arch(dx, hall_floor(z), 98.5, 8.5)
    a = a | (z >= 163) & (z < 165) & arch(dx, 74, 78, 3.5)
    for side, ax in ALCOVES:
        t, u = toward_court(x, z, side, ax)
        r = np.hypot(x - ax, z - 145.5)
        a = a | (r < 6.5) & (y > 87) & (y < 92.5 + .8 * np.sqrt(np.clip(42.25 - r * r, 0, None))) | (t > 0) & (t < 9.4) & arch(np.abs(u), 87, 91, 3.2)
    return a


def cave():
    """whole blocks: the rock of SR2's cave, and a shell round whatever is open. Gives the open cells and the material of the rest."""
    d = np.load(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'ww_strand_rock.npz'))
    rock = np.unpackbits(d['rock'])[:np.prod(d['shape'])].reshape(d['shape']).astype(bool)
    o = LO - d['lo']
    rock = rock[tuple(slice(int(a), int(a + n)) for a, n in zip(o, HI - LO))]
    smooth = ndimage.gaussian_filter(rock.astype(np.float32), .8) > .45                                              # no single blocks sticking out
    hanging = rock & (BY > 88) & (BZ > 98) & (BZ < 142)       # but the stalactites keep their points
    rock = smooth | hanging & (ndimage.convolve(rock.astype(np.int8), ndimage.generate_binary_structure(3, 1).astype(np.int8)) >= 4)
    parts, n = ndimage.label(rock)
    rock = np.isin(parts, 1 + np.flatnonzero(np.bincount(parts.ravel())[1:] > 60))
    room = np.broadcast_to(rooms(BX, BY, BZ), rock.shape)
    built = np.broadcast_to((BZ > 142.5) | (np.hypot(BX - CAVE[0], BZ - CAVE[1]) < 11) & (BY > 92) & (BY < 102) | (np.abs(BX + 276.5) < 5) & (BZ > 80) & (BZ < 92) & (BY > 91) & (BY < 101), rock.shape)
    rock &= ~(room & built)                                   # the halls and the way out of the portal cave are kept clear of it
    air = room & ~rock
    parts, n = ndimage.label(air)
    air = parts == parts[tuple(np.array((-284, 95, 120)) - LO)]
    thick = np.sqrt((np.mgrid[-3:4, -3:4, -3:4] ** 2).sum(0)) < 3.1
    mass = ndimage.binary_dilation(air, thick) & ~air
    kind = np.zeros(rock.shape, np.int8)
    kind[mass] = ROCK
    top = np.where(BX < CX, 110, 117) + np.where(BZ > 140, 20, 0)
    kind[mass & ~rock & (BZ > 98) & (BY < top)] = WALL
    kind[mass & (np.hypot(BX - CAVE[0], BZ - CAVE[1]) < 17) & (BY > 84)] = PINK
    kind[mass & (kind == ROCK) & (np.floor(BY + .8 * np.sin(BX / 9) + .8 * np.cos(BZ / 7)) % 9 == 0)] = DARK          # the rock's beds, whole courses
    return air, mass, kind


# --- what is built, in half blocks ---

M = None


def paint(kind, box, shape=None, over=None):
    """box: x0, x1, y0, y1, z0, z1; shape: a test on (x, y, z) of the half blocks' middles; over: only where these are"""
    s = tuple(slice(max(0, int(round(2 * (box[2 * i] - LO[i])))), max(0, int(round(2 * (box[2 * i + 1] - LO[i]))))) for i in range(3))
    m = M[s]
    if not m.size:
        return
    x, y, z = np.meshgrid(*[np.arange(n) * .5 + .25 + LO[i] + s[i].start * .5 for i, n in enumerate(m.shape)], indexing='ij', sparse=True)
    hit = np.ones(m.shape, bool) if shape is None else np.broadcast_to(shape(x, y, z), m.shape)
    m[hit if over is None else hit & np.isin(m, over)] = kind


def drum(kind, x, z, r, y0, y1, inner=0, **k):
    paint(kind, (x - r - 1, x + r + 1, y0, y1, z - r - 1, z + r + 1), lambda a, b, c: (np.hypot(a - x, c - z) < r) & (np.hypot(a - x, c - z) >= inner), **k)


def platform(x, z, r, y0, y1, body=WALL, slots=()):
    """a round platform: smooth sides, a dark rim round its top and its foot, paving"""
    drum(body, x, z, r, y0, y1)
    drum(STEEL, x, z, r, y1 - 1, y1, r - 1.3)
    drum(FLOOR, x, z, r - 1.3, y1 - 1, y1)
    drum(STEEL, x, z, r, y0, y0 + 1, r - 1.3)
    for deg in slots:                                         # SR2's long oval holes
        a = np.radians(deg)
        q = np.floor([x + (r - .4) * np.cos(a), z - (r - .4) * np.sin(a)])
        mid = (y0 + y1) // 2
        paint(STEEL, (q[0], q[0] + 1, mid - 1, mid + 2, q[1], q[1] + 1), over=[body])


def upright_ring(kind, x, y, r0, r1, z0, z1, low):
    paint(kind, (x - r1 - 1, x + r1 + 1, low, y + r1 + 1, z0, z1), lambda a, b, c: (np.hypot(a - x, b - y) < r1) & (np.hypot(a - x, b - y) >= r0))


def horseshoe(kind, x, spring, r0, r1, z0, z1, low):
    d = lambda a, b: np.where(b < spring, np.abs(a - x), np.hypot(a - x, b - spring))
    paint(kind, (x - r1 - 1, x + r1 + 1, low, spring + r1 + 1, z0, z1), lambda a, b, c: (d(a, b) < r1) & (d(a, b) >= r0))


def dish():
    notch = lambda x, z: np.hypot(x - CX, z - 121.5)          # the bite out of its south side, over the geyser
    within = lambda x, z, m: (np.hypot(x - CX, z - CZ) < 13.5 - m) & (notch(x, z) > 5.5 + m)
    b = (CX - 15, CX + 15, 75, 88, CZ - 15, CZ + 15)
    paint(WALL, b, lambda x, y, z: (y < 84) & within(x, z, 0) & ((np.hypot(x - CX, z - CZ) / 13.6) ** 2 + ((86 - y) / 10) ** 2 < 1))
    paint(DUSK, b, lambda x, y, z: (y > 82) & (y < 84) & within(x, z, .4))
    paint(STEEL, b, lambda x, y, z: (y > 84) & (y < 87) & within(x, z, 0) & ~within(x, z, 2.3))
    paint(DUSK, b, lambda x, y, z: (y > 84) & (y < 85) & within(x, z, 2.3))
    paint(WET, b, lambda x, y, z: (y > 85) & (y < 86) & within(np.floor(x) + .5, np.floor(z) + .5, 2.3))
    paint(AIR, b, lambda x, y, z: (y > 86) & within(x, z, 2.3))
    drum(DUSK, CX, CZ, 8.7, 85, 86, 7.4, over=[WET])          # what the bronze ring lies on
    paint(SAND, b, lambda x, y, z: (y > 85) & (y < 86) & (np.hypot((np.floor(x) + .5 - CX + 7.5) / 1.5, np.floor(z) + .5 - 98.5) < 3), over=[WET])


def trim():
    """the halls' vaults and slopes again, in half blocks"""
    s = (slice(None), slice(None), slice(2 * (131 - LO[2]), None))
    x, y, z = np.meshgrid(*[np.arange(n) * .5 + .25 + a for n, a in zip(M.shape, LO)], indexing='ij', sparse=True)
    m, open_ = M[s], np.broadcast_to(rooms(x, y, z[..., s[2]]), M[s].shape)
    old = m == AIR
    m[open_ & (m == WALL)] = AIR
    block = lambda a: a.reshape(a.shape[0] // 2, 2, a.shape[1] // 2, 2, a.shape[2] // 2, 2).any((1, 3, 5)).repeat(2, 0).repeat(2, 1).repeat(2, 2)
    beside = ndimage.binary_dilation(m == WALL, iterations=2)
    m[old & ~open_ & block(open_) & beside & (z[..., s[2]] > 143)] = WALL


def lower_levels():
    platform(CX, 142.5, 21.75, 42, 51, slots=(60, 75, 90, 105, 120))
    platform(CX, CZ, 13, 42, 54, slots=(150, 180, 210, 0, 30, -30))
    paint(WALL, (CX - 14, CX + 14, 54, 64, CZ, CZ + 14), lambda x, y, z: np.hypot(x - CX, z - CZ) < 13)
    paint(STEEL, (CX - 14, CX + 14, 63, 64, CZ, CZ + 14), lambda x, y, z: (np.hypot(x - CX, z - CZ) < 13) & (np.hypot(x - CX, z - CZ) >= 11.7))
    paint(FLOOR, (CX - 14, CX + 14, 63, 64, CZ, CZ + 14), lambda x, y, z: np.hypot(x - CX, z - CZ) < 11.7)
    for deg in (250, 290):
        a = np.radians(deg)
        q = np.floor([CX + 12.5 * np.cos(a), CZ - 12.5 * np.sin(a)])
        paint(STEEL, (q[0], q[0] + 1, 57, 61, q[1], q[1] + 1), over=[WALL])
    drum(WALL, CX, CZ, 7.5, 54, 65)
    drum(WALL, CX, CZ, 8.7, 65, 78)
    drum(STEEL, CX, CZ, 8.7, 65, 66, 7)
    # a shelf between it and the geyser's mouth, SR2 has a gap: who is thrown against the dish's underside drops here, not to where no way leads up
    paint(WALL, (CX - 6, CX + 6, 72, 75, CZ + 5, 120), lambda x, y, z: np.abs(x - CX) < 5)
    platform(-298.5, 112.5, 8.2, 75, 78)
    platform(-308.5, 137.5, 8, 59, 74, slots=(20, 45, 70))
    platform(-301.5, 114.5, 4.5, 48, 55)
    platform(-260.5, 137.5, 4.5, 50, 58)
    drum(ROCK, -313.5, 110.5, 8, 56, 63)                      # the ledge under the big geyser
    drum(WALL, -299.5, 94.5, 3.2, 74, 77)


def corners():
    for side, ax in ALCOVES:
        platform(CX + side * 26, 139.5, 7, 78, 87, slots=(200, 250, 290, 340))
        b = (ax - 14, ax + 14, 86, 97, 131, 153)
        room = lambda x, y, z: (np.hypot(x - ax, z - 145.5) < 6.6) | (np.abs(toward_court(x, z, side, ax)[1]) < 3.3) & between(toward_court(x, z, side, ax)[0], 0, 9.5)
        paint(FLOOR, (*b[:2], 86, 87, *b[4:]), room, over=[WALL])

        def frame(x, y, z):
            t, u = toward_court(x, z, side, ax)
            r = np.where(y < 91, np.abs(u), np.hypot(u, y - 91))
            return between(t, 8.6, 10.3) & (r >= 3.2) & (r < 5.3)
        paint(DUSK, b, frame)
        q = CX + side * 21.5                                  # the pipe's flat seat on the platform and on the dish's rim
        paint(STEEL, (q - 2.5, q + 2.5, 82, 87, 135, 138))
        q = CX + side * 8.5
        paint(STEEL, (q - 2.5, q + 2.5, 82, 87, 114, 118))


between = lambda v, a, b: (v > a) & (v < b)


def south_front():
    dx = lambda x: np.abs(x - CX)
    for a, b in ((10, 11), (16.5, 17.5), (19.5, 20.5)):        # dark strips from top to bottom
        paint(STEEL, (CX - 21, CX + 21, 36, 104, 144, 145), lambda x, y, z: between(dx(np.floor(x) + .5), a, b), over=[WALL])
    paint(LILAC, (CX - 17, CX + 17, 84, 103, 145, 146), lambda x, y, z: between(dx(x), 11, 16.5), over=[WALL])
    for y in (83, 103):
        paint(STONE, (CX - 21, CX + 21, y, y + 1, 144, 145), over=[WALL])
    horseshoe(STEEL, CX, 104, 6.5, 7.5, 144, 145, 101)
    paint(AIR, (CX - 10, CX + 10, 104, 114, 138, 144), lambda x, y, z: np.hypot(x - CX, y - 104) < 9.6, over=[ROCK, PINK, DARK])       # no stalactite across it
    horseshoe(STONE, CX, 98, 6.5, 8, 147, 150, 81)
    platform(CX, 143.5, 8.5, 72, 81, slots=(70, 110))           # a block nearer than SR2's: a running leap off the geyser must reach it
    for side in (-1, 1):
        platform(CX + 7.5 * side, 143, 3.5, 78, 82)
    # its back half gives way to the hall's slope, or the way back up would end at a ledge
    paint(AIR, (CX - 9, CX + 9, 74, 83, 145, 153), lambda x, y, z: (dx(x) < np.where(z < 150, 6.5, 8.5)) & (y > hall_floor(z)))
    paint(FLOOR, (CX - 9, CX + 9, 72, 81.5, 144, 165), lambda x, y, z: (dx(x) < 8.5) & (y < hall_floor(z)) & (y > hall_floor(z) - 1.6), over=[WALL])
    for y in (89, 98):
        paint(STONE, (CX - 10, CX + 10, y, y + 1, 150, 163), over=[WALL])
    # the balcony with the slime fountain, over the door
    half = lambda r: lambda x, y, z: np.hypot(x - CX, z - 163) < r
    paint(DUSK, (CX - 9, CX + 9, 84, 85, 154, 163), half(6.5))
    paint(DUSK, (CX - 9, CX + 9, 85, 88, 154, 163), half(8.5))
    paint(STEEL, (CX - 9, CX + 9, 87, 88, 154, 163), lambda x, y, z: between(np.hypot(x - CX, z - 163), 7.3, 8.5))
    upright_ring(STEEL, CX, 96.5, 4.4, 5.6, 162, 163, 88)
    paint(LILAC, (CX - 6, CX + 6, 90, 102, 163, 164), lambda x, y, z: np.hypot(x - CX, y - 96.5) < 4.4, over=[WALL])


def side_walls():
    paint(DUSK, (-320, -318, 75, 83, 98, 133), lambda x, y, z: x < -318)                                            # SR2's thick band of stone
    east = lambda x, z: 0.0 + (-248 + (z - 129) * 7.5 / 28 - x) * .966                                               # how far a point stands before the east wall
    paint(DUSK, (-262, -244, 75, 83, 103, 133), lambda x, y, z: between(east(x, z), -1, 1))
    for y in (75, 82):
        paint(STONE, (-320, -318, y, y + 1, 98, 133), over=[DUSK])
        paint(STONE, (-262, -244, y, y + 1, 103, 133), over=[DUSK])
    paint(STONE, (-321, -319, 103, 104, 98, 136), over=[WALL])
    paint(STONE, (-262, -244, 103, 104, 103, 136), over=[WALL])
    # planters: a stone trough of two blocks, sand in it
    paint(DUSK, (-319, -317, 86, 88, 106, 127))
    paint(SAND, (-319, -318, 87, 88, 107, 126))
    for y in (84, 90):
        paint(DUSK, (-262, -244, y, y + 2, 109, 128), lambda x, y, z: between(east(np.floor(x) + .5, np.floor(z) + .5), -1, 2.2))
        paint(SAND, (-262, -244, y + 1, y + 2, 110, 127), lambda x, y, z: between(east(np.floor(x) + .5, np.floor(z) + .5), -1, 1.1))


def portal_cave():
    x0, z0 = CAVE
    ground = lambda x, y, z: np.hypot(x - x0, z - z0) < 13.4
    paint(PINK, (-290, -261, 88, 92, 60, 90), ground, over=[AIR])
    paint(SAND, (-290, -261, 91, 92, 60, 90), ground, over=[PINK, ROCK, DARK])
    drum(FLOOR, x0, z0 - .5, 8.6, 91, 92)
    # the arch out to the court
    c = -276.5
    paint(PINK, (c - 9, c + 9, 92, 105, 85, 88), over=[AIR])
    paint(DUSK, (c - 6, c + 6, 92, 103, 84, 89), lambda x, y, z: (y < 97) | (np.hypot(x - c, y - 97) < 6))
    paint(AIR, (c - 4, c + 4, 92, 101, 84, 89), lambda x, y, z: np.where(y < 95.5, np.abs(x - c), np.hypot(x - c, y - 95.5)) < 3.5)
    horseshoe(STONE, c, 95.5, 3.5, 4.5, 84, 89, 92)
    # sand runs down from it to the dish's rim
    for a, b, y in ((88, 90, 92), (90, 91.5, 91), (91.5, 93, 90), (93, 94.5, 89), (94.5, 96, 88)):
        a, b = np.floor(a), np.floor(b)
        paint(PINK, (-287, -266, 84, y - 1, a, b), lambda x, y, z: np.abs(x - c) < 5.5 + (z - 88) * .6, over=[AIR])
        paint(SAND, (-287, -266, y - 1, y, a, b), lambda x, y, z: np.abs(x - c) < 5.5 + (z - 88) * .6, over=[AIR, PINK, ROCK, DARK])
        paint(AIR, (-284, -269, y, y + 7, a, b), over=[ROCK, PINK, DARK])
    # ruins: a broken wall in the west, one in the north with its lintel, and the portal's own frame, which looks south-west
    for z1, h in ((75, 97), (78, 100), (82, 101), (84, 95)):
        paint(STONE, (-289, -286.5, 92, h, 73, z1), over=[AIR])
    for x1, h in ((-279, 100), (-275, 101), (-273, 97)):
        paint(STONE, (-282, x1, 92, h, 65, 67), over=[AIR])
    n = lambda x, z: (-(x + 268) + (z - 71)) / 2 ** .5
    u = lambda x, z: ((x + 268) + (z - 71)) / 2 ** .5
    paint(DUSK, (-275, -261, 92, 101, 64, 78), lambda x, y, z: (np.abs(n(x, z)) < 1.1) & (np.abs(u(x, z)) < 3.8))
    paint(STONE, (-275, -261, 100, 102, 64, 78), lambda x, y, z: (np.abs(n(x, z)) < 1.6) & (np.abs(u(x, z)) < 4.6))
    paint(DUSK, (-276, -260, 92, 92.5, 63, 79), lambda x, y, z: between(n(x, z), -1.6, 2.4) & (np.abs(u(x, z)) < 4))
    paint(AIR, (-275, -261, 92.5, 100, 64, 78), lambda x, y, z: (np.abs(n(x, z)) < 1.1) & (np.where(y < 96.5, np.abs(u(x, z)), np.hypot(u(x, z), y - 96.5)) < 2.2))
    paint(STONE, (-268, -264, 92, 96, 76, 85), lambda x, y, z: np.hypot(x + 266, y - 93.5) < np.where((z > 83) | (z < 77), 2, 1.55), over=[AIR])       # a fallen column


def blocks(hull):
    """half blocks to blocks"""
    n = HI - LO
    V = M.reshape(n[0], 2, n[1], 2, n[2], 2).transpose(0, 2, 4, 1, 3, 5).reshape(*n, 8)
    V = np.where(hull[..., None], V, 0)
    same = (V == V[..., :1]).all(-1)
    for p in np.argwhere(same & (V[..., 0] > 0)):
        G[tuple(int(v) for v in p + LO)] = KIND[V[tuple(p)][0]]
    for p in np.argwhere(~same):
        v = V[tuple(p)]
        some = v[v > 0]
        k = int(np.bincount(some).argmax())
        kind = ''
        if len(some) < 8:
            kind = STAIR.get((v > 0).reshape(2, 2, 2).tobytes()) if k in CUT else None
            if kind is None:
                if len(some) < 4:
                    continue
                kind = ''
        G[tuple(int(a) for a in p + LO)] = (KIND[k]) + kind


def sand_slope():
    """the rock's bare steps beside the way down lie under sand too"""
    for x in range(-292, -262):
        for z in range(84, 97):
            for y in range(94, 85, -1):
                if (x, y, z) in G:
                    if G[x, y, z] in (KIND[ROCK], KIND[PINK], KIND[DARK]) and abs(x + 276) < 8 + (z - 88) * .5 and (x, y + 1, z) in ww.INSIDE:
                        G[x, y, z] = KIND[SAND]
                    break


def lone_rocks():
    """single blocks that stick out of the rock's face go"""
    near = ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))
    again = True
    while again:
        again = [p for p, s in G.items() if s in (KIND[ROCK], KIND[PINK], KIND[DARK]) and sum(tuple(np.add(p, d).tolist()) in G for d in near) <= 1]
        for p in again:
            del G[p]
            log['lone rock taken off'] += 1


# --- pipes, chains, geysers ---

def large_pipe(x, z, y0, y1, rings=()):
    ring = ((0, 0), (1, 0), (2, 0), (3, 0), (4, 0), (4, 1), (4, 2), (4, 3), (4, 4), (3, 4), (2, 4), (1, 4), (0, 4), (0, 3), (0, 2), (0, 1))
    for y in range(y0, y1):
        for k, (a, b) in enumerate(ring):
            G[x - 2 + a, y, z - 2 + b] = f'{L}pipe_large[axis=y,part={k},ring={"true" if y in rings else "false"}]'


GEYSERS = {}


def geyser(name, x, y, z):
    for a in range(5):
        for b in range(5):
            GEYSERS[x - 2 + a, y, z - 2 + b] = f'{L}geyser[cell={a + 5 * b},patina=true]'
    log['geysers'] += 1


def chain(x, z, y, joints):
    """the thick bars that the dish and the platforms hang on"""
    h = y
    while (x, h, z) not in G:
        G[x, h, z] = f'{L}pipe_thin[angle=straight,axis=y,ring={"true" if h in joints or h == y else "false"}]'
        h += 1
        assert h < HI[1], ('nothing to hang from', x, z)
    G[x, h - 1, z] = f'{L}pipe_thin[angle=straight,axis=y,ring=true]'
    log['chains'] += 1


def pipes():
    s = ww.Laid()
    for side, lean in ((-1, '-x'), (1, '+x')):                # the two that lead from the dish to the corner platforms
        x = -284 + side * 9
        s.seat((x, 84, 118), '+z')
        end = s.slanted((x, 84, 119), '+z', lean, 13)
        assert end == (x + side * 13, 84, 133), end
        s.seat((x + side * 13, 84, 134), '-z')
    for z in (107, 116, 125):                                 # three that pour from the west wall
        s.seat((-319, 96, z), '+x')
        s.straight((-318, 96, z), (-318, 96, z), axis=0)
        s.piece('elbow', (-317, 96, z), '+x', '-y')
        s.piece('round_grate', (-315, 93, z), '-y')
        FALLS[f'西牆水管 z {z}'] = [(-315 + a, z + b, 92) for a, b in ((0, 0), *FLAT)]
    top = 100                                                 # a bent one from the roof into the west rock
    while not full((-306, top, 97)):
        top += 1
    s.seat((-306, top - 1, 97), '-y')
    s.straight((-306, top - 2, 97), (-306, 104, 97), (105,))
    end = s.slanted((-306, 103, 97), '-y', '+z', 4)
    s.straight((end[0], end[1] - 1, end[2]), (end[0], 93, end[2]), (96,))
    s.piece('elbow', (end[0], 92, end[2]), '-y', '-x')
    x = end[0] - 3
    s.straight((x, 90, end[2]), (-315, 90, end[2]), (-312,), axis=0)
    s.seat((-316, 90, end[2]), '+x')
    s.seat((-274, 73, 107), '+x')                             # and one out of the drum under the dish, pouring into the deep
    s.straight((-273, 73, 107), (-270, 73, 107), (-272,))
    s.piece('elbow', (-269, 73, 107), '+x', '-y')
    s.straight((-267, 70, 107), (-267, 60, 107), (68,))
    s.piece('round_grate', (-267, 59, 107), '-y')
    FALLS['大盤底座水管，落進深處'] = [(-267 + a, 107 + b, 58) for a, b in ((0, 0), *FLAT)]
    FALLS['大盤東側滿出來的水'] = [(-270, z, 86) for z in (111, 112, 113)]
    top = 104
    while not full((-275, top, 104)):
        top += 1
    s.seat((-275, top - 1, 104), '-y')                        # and one from the roof into the dish
    s.straight((-275, top - 2, 104), (-275, 109, 104), (111,))
    s.piece('round_grate', (-275, 108, 104), '-y')
    FALLS['天花板水管，落進大盤'] = [(-275 + a, 104 + b, 107) for a, b in ((0, 0), *FLAT)]
    for joint in s.joints:
        for r, into, before in ww.footing(joint, 1):
            if G.get(into[0]) is None or not full(into[0]):
                G[into[0]] = KIND[ROCK if joint[1] == (0, -1, 0) else WALL]
                log['seat bedded'] += 1
    for p, v in s.items():
        if p in G:
            log['stone cut for a pipe'] += 1
        G[p] = v
    # three of them stand 2 or 3 blocks nearer to where they lead than SR2's do: a player steers less far in the air than there
    large_pipe(-284, 122, 51, 74, (52, 62, 73))
    geyser('大盤缺口下', -284, 74, 122)
    large_pipe(-284, 132, 51, 64, (52, 63))
    geyser('平台前', -284, 64, 132)
    large_pipe(-298, 96, 77, 96, (78, 86, 95))
    geyser('西北高管', -298, 96, 96)
    geyser('西岩台', -312, 63, 110)
    for x in (-298, -270):
        chain(x, 107, 87, (97,))
    for a, b in ((-304, 142), (-313, 133)):
        for x in (a, -568 - a):
            chain(x, b, 87, (98,))
    chain(-302, 114, 55, (64,))
    chain(-261, 137, 58, (66,))
    return s


def columns():
    for x in (-292, -277):
        ww.pillar(x, 142, 82, 103)
        ww.pillar(x, 142, 51, 78)
        for z in (149, 159):
            y0 = int(np.ceil(hall_floor(z + 1.)))
            for a in (0, 1):
                for b in (0, 1):
                    for y in range(72, y0 + 1):
                        G[x + a, y, z + b] = KIND[STONE]
            ww.pillar(x, z, y0, 84 if z == 159 else 98, ((0, 0), (0, 1), (1, 0), (1, 1)))
    ww.pillar(-319, 128, 60, 101)
    ww.pillar(-250, 128, 60, 101)
    ww.pillar(-285, 89, 91, 103)
    ww.pillar(-270, 89, 91, 103)
    for x, z in ((-286, 70), (-280, 68), (-271, 66)):
        ww.pillar(x, z, 92, 99)


# --- lamps, furniture, plants ---

def boulder_gaps():
    """by shape, the cells of its box that no stone reaches: the block leaves them out"""
    java = open('src/main/java/com/pryuan/mcslime/block/LabyrinthBoulderData.java', encoding='utf-8').read()
    out = {}
    for name, body in re.findall(r'Boulder BOULDER(\w*) = new Boulder\([^{]*new double\[\]\[\]\[\]\{(.*?)\}\);', java, re.S):
        depth, k, empty = 0, 0, set()
        for m in re.finditer(r'[{}]|[-\d.]+', re.sub(r'//.*|/\*.*?\*/', '', body, flags=re.S)):
            if m[0] == '{':
                depth += 1
                filled = False if depth == 1 else filled
            elif m[0] == '}':
                depth -= 1
                if depth == 0:
                    if not filled:
                        empty.add(k)
                    k += 1
            else:
                filled = True
        out[name.lower()] = empty
    return out


def boulder(shape, x, y, z, facing='north'):
    """a rock of several cells whose low corner is x, y, z"""
    w, h, d = {'': (2, 2, 2), '_tall': (2, 3, 2), '_wide': (3, 2, 2), '_group': (2, 1, 2)}[shape]
    cells = {(x + a, y + c, z + b): a + w * (b + d * c) for c in range(h) for b in range(d) for a in range(w)}
    cells = {p: k for p, k in cells.items() if k not in GAPS[shape]}
    if any(p in G or p in MECH or p in ww.KEEP for p in cells) or not all(full((x + a, y - 1, z + b)) for a in range(w) for b in range(d)):
        log['no room: boulder'] += 1
        return
    for p, k in cells.items():
        G[p] = f'{L}violet_boulder{shape}[facing={facing},part={k}]'
    log['boulders'] += 1


GAPS = boulder_gaps()


ring = ww.ring


def rings():
    """SR2's bronze rings and arches, with the mod's own round frames"""
    ring(9, (-284, 77, 162), 'north', 1)                      # the ring door; its foot is under the floor, like SR2's under the sand
    ring(7, (-284, 77, 163), 'south')                         # and in the doorway, for those who come from the corridor
    ring(13, (-284, 77, 162), 'north', 3)                     # the arch round it
    ring(17, (-284, 104, 143), 'north', 8)                    # over the great arch, on its pillars
    ring(9, (-277, 95, 83), 'north', 4, legs=3)               # both faces of the arch out of the portal cave
    ring(9, (-277, 95, 89), 'south', 4, legs=3)
    ring(17, (-276, 92, 74), 'up')                            # round the portal cave's plaza
    under = {(x, 86, z) for x in range(-277, -272) for z in range(102, 107)}
    ring(17, (-284, 86, 106), 'up', skip=under)               # in the dish, on its stone foot in the water; not where the roof's water comes down


def ornaments():
    for x in (-298, -270):                                    # SR2's dark diamonds, let into the sunk panels
        for y in (88, 96):
            for a, b in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
                G[x + a, y + b, 145] = KIND[STEEL]
            G[x, y, 144] = f'{L}swirl_medallion[facing=north]'
    for x, side in ((-293, 'east'), (-275, 'west')):          # SR2's round bronze lamps in the hall: a light in the wall, a bronze ring round it
        G[x, 84, 154] = 'minecraft:pearlescent_froglight'
        d = 1 if side == 'east' else -1
        assert full((x, 84, 153)) and (x + d, 84, 154) not in G, (x, G.get((x, 84, 153)), G.get((x + d, 84, 154)))
        ring(3, (x + d, 84, 154), side)
    G[-277, 101, 84] = f'{L}swirl_medallion[facing=north]'
    G[-277, 101, 89] = f'{L}swirl_medallion[facing=south]'
    G[-284, 96, 162] = statue('startled', NORTH, 'wall', 6.4)
    FALLS['史萊姆噴泉'] = [(-284, 161, 95)]


def balcony_pool():
    cells = {(x, z) for x in range(-292, -275) for z in range(156, 163) if np.hypot(x + .5 - CX, z + .5 - 163) < 6.4}
    ww.pool('陽台史萊姆噴泉', cells, 87, KIND[DUSK])
    POOLS['大噴泉盤'] = {p for p, b in G.items() if b == WATER and p[1] == 85}


def furniture():
    for x, z, look, size in ((-291, 116, 0, 1.7), (-277, 116, 0, 1.7), (-296, 112, 2, 1.5)):                       # stone slimes on the dish's rim
        put((x + .5, 87, z + .5), statue('smiling', look, 'floor', size), 2, note='stone slimes')
    for a in (('', -313, 87, 141), ('_group', -306, 87, 142), ('_group', -254, 87, 141), ('', -320, 87, 148), ('_wide', -304, 78, 107), ('', -297, 78, 117), ('_wide', -296, 51, 136),
              ('_group', -272, 51, 134), ('', -268, 51, 140), ('_group', -300, 51, 141), ('_tall', -319, 63, 104), ('_group', -308, 63, 106), ('_group', -313, 74, 134), ('_wide', -290, 64, 116),
              ('', -285, 92, 82), ('_group', -271, 92, 81), ('_group', -281, 92, 65)):
        boulder(*a)
    for q, shape, plant in (((-284, 92, 78), 'round', 'blue'), ((-284.5, 92, 80), 'tall', 'dream'), ((-270, 92, 83), 'low', 'pink'), ((-290, 74, 161), 'round', 'none'), ((-277.6, 74, 161), 'low', 'blue')):
        put(q, f'{L}pot_{shape}[plant={plant}]', 2, note='pots')


def drift(x, z, r, y, k=1.0):
    """sand let into the paving, as in the corridor"""
    ww.sand(x, z, r, y, k)


def plants():
    for a in ((CX + 2, 139.5, 3.2, 81, 1.5), (CX - 6, 158, 2.4, 74), (CX + 6, 161, 2, 74), (-257, 139, 3.4, 87, 1.2), (-251, 146, 3.4, 87), (-311, 139, 2, 87), (-316, 146, 2, 87),
              (-292, 137, 4.5, 51, 1.5), (-274, 138, 4.6, 51, 1.6), (-283, 141, 3, 51), (-300, 113, 3, 78), (-310, 136, 3, 74), (CX, 117, 3, 64, 2)):
        drift(*a)
    big = lambda i: L + ('broad_grass' if i % 4 else 'bud_grass')
    beds = sorted(p for p, b in G.items() if b == KIND[SAND] and p[1] in (85, 87, 91) and p[2] > 105 and (p[0] < -315 or p[0] > -262) and add(p, (0, 1, 0)) not in G)
    for i, p in enumerate(beds):                              # the planters are full
        if random.random() < .85:
            G[add(p, (0, 1, 0))] = big(i)
            log['planter plants'] += 1
    grass = [(-291, 86, 97), (-288, 86, 99), (-276, 86, 96), (-273, 87, 98), (-297, 87, 103), (-271, 87, 111), (-294, 87, 114), (-290, 81, 141), (-277, 81, 141), (-293, 82, 141), (-275, 82, 141),
             (-303, 78, 113), (-294, 78, 118), (-298, 78, 106), (-303, 55, 113), (-300, 55, 116), (-262, 58, 139), (-259, 58, 136), (-311, 74, 133), (-304, 74, 140), (-294, 64, 112), (-274, 64, 113),
             (-318, 63, 113), (-309, 63, 114), (-300, 51, 139), (-267, 51, 137), (-290, 51, 143), (-277, 51, 143), (-296, 51, 131), (-272, 51, 130), (-280, 91, 90), (-273, 91, 90), (-283, 92, 85), (-270, 92, 86),
             (-266, 92, 74), (-285, 92, 74), (-290, 74, 157), (-278, 74, 157), (-321, 87, 142), (-247, 87, 143), (-311, 87, 135), (-256, 87, 134)]
    for i, q in enumerate(grass):
        put(q, big(i), 2, note='seaweed')
    for x in (-291, -289, -279, -277):                        # the balcony's
        for z in (158, 160):
            put((x + .5, 88, z), big(1), 1, note='balcony plants')
    for x in range(-292, -275):                               # seaweed over the balcony's front
        for z in range(154, 163):
            if full((x, 85, z)) and (x, 84, z) not in G and (x < -287 or x > -281):
                kelp(x, z, 84, random.randint(2, 6))
    for y, x0, x1 in ((85, -319, -316), (83, -262, -245), (89, -262, -245)):                                       # and under the planters
        for z in range(107, 127):
            for x in range(x0, x1):
                if (x, y, z) in ww.INSIDE and (x, y, z) not in G and full((x, y + 1, z)) and random.random() < .4:
                    kelp(x, z, y, random.randint(1, 4))
    for x, y, z, h in ((-305, 63, 113, (2, 1)), (-296, 51, 141, (2, 3, 1)), (-271, 51, 142, (1, 2)), (-292, 64, 109, (1, 2)), (-276, 64, 109, (2, 1)), (-302, 78, 116, (1,)), (-312, 74, 140, (1, 2))):
        reef(x, y, z, h)
    wet = lambda c: G.get(c) == WATER and c in POOLS['大噴泉盤'] and G.get(add(c, (0, 1, 0))) is None
    for q in ((-291, 85, 112), (-276, 85, 113), (-287, 85, 101), (-279, 85, 110), (-284, 85, 104), (-294, 85, 106), (-273, 85, 107)):
        put(q, L + random.choice(('coral', 'coral_fan', 'anemone')) + '[waterlogged=true]', 2, wet, 'corals in water')
    edge = lambda y, x0, x1, z0, z1: [(x, z) for x in range(x0, x1) for z in range(z0, z1) if full((x, y + 1, z)) and (x, y, z) not in G and (x, y, z) in ww.INSIDE]
    for y, box, share in ((83, (-298, -269, 93, 121), .10), (85, (-317, -316, 106, 127), 0), (77, (-307, -290, 104, 121), .12), (71, (-292, -275, 136, 144), .2), (77, (-317, -302, 132, 147), .1), (77, (-265, -250, 132, 147), .1)):
        for x, z in edge(y, *box):                            # seaweed hangs from the undersides, near the rims
            if random.random() < share:
                kelp(x, z, y, random.randint(2, 5))
    for x, y, z, side, n in ((-317, 87, 110, 'west', (3, 5, 4)), (-317, 87, 118, 'west', (2, 4, 6, 3)), (-317, 87, 124, 'west', (4, 2)), (-290, 87, 155, 'south', (2, 4)), (-277, 87, 155, 'south', (4, 3)),
                             (-289, 109, 147, 'west', (3, 5)), (-278, 109, 147, 'east', (5, 3))):
        ivy(x, y, z, side, n)


def light(air):
    """SR2's cave is dim but never black: unseen lights through the open space, brighter down where its water glows"""
    for x in range(-330, -236, 7):
        for z in range(64, 165, 7):
            for y in (41, 48, 55, 62, 69, 76, 83, 90, 97, 105, 113):
                shift = 3 if y in (48, 62, 76, 90, 105) else 0
                p = (x + shift, y, z + shift)
                if p in ww.INSIDE and p not in G and p not in MECH and p not in GEYSERS and p not in ww.KEEP:
                    G[p] = f'minecraft:light[level=15,waterlogged=false]'
                    log['unseen lights'] += 1
    for p in ((-277, 97, 85), (-284, 79, 163), (-297, 80, 109)):     # the two doorways and under the dish's west rim
        assert p not in G and p not in MECH, p
        G[p] = 'minecraft:light[level=15,waterlogged=false]'


def maze_drop():
    """the lower half of the shaft that comes down from the maze's secret way: a pool at its foot, a low way out of it through the water, an arch in the court's wall"""
    water, top = set(), drop.TOP_WATER
    for x, z in drop.HOLE:
        r = np.hypot(x + .5 - drop.MID[0], z + .5 - drop.MID[1])
        water |= {(x, y, z) for y in range(top - (r < 2 and z < 78) - (r < 3.2 and z < 79), top + 1)}
    water |= {(x, top, z) for x in drop.OUT for z in range(81, 87)}
    water |= {(x, top, z) for x in range(-308, -299) for z in range(84, 92) if np.hypot(x + .5 - drop.MID[0], z + .5 - 86.5) < 4}
    free = {(x, y, z) for x, z in drop.HOLE for y in range(top + 1, drop.SEAM)}
    free |= {(x, top + 1, z) for x in drop.OUT for z in range(81, 84)}                  # two blocks with the water: nobody gets through dry
    for z in range(84, 90):
        free |= {(x, y, z) for x in drop.OUT for y in range(top + 1, top + 4)} | {(x, top + 4, z) for x in drop.OUT[1:3]}
    assert not water & ww.INSIDE
    free -= ww.INSIDE
    G.update({p: KIND[ROCK] for p in water | free if p not in G})
    bed = lambda x, y, z: np.floor(y + .5 + .8 * np.sin((x + .5) / 9) + .8 * np.cos((z + .5) / 7)) % 9 == 0 if y < drop.SEAM - 4 else y == drop.SEAM - 1
    n = drop.WALL
    ball = [(a, b, c) for a in range(-n, n + 1) for b in range(-n, n + 1) for c in range(-n, n + 1) if a * a + b * b + c * c < 9.7]
    low = {q for q in water | free if q[1] <= top + 5}                                   # rock round the pool and the way out; the shaft's own wall is the maze's
    for p in ({add(q, d) for q in low for d in ball} | {(x, y, z) for x, z in drop.SHELL for y in range(top + 1, drop.SEAM)}) - ww.INSIDE - water - free:
        G.setdefault(p, KIND[DARK if bed(*p) else ROCK])
    for p in free:
        assert G[p] in (KIND[ROCK], KIND[DARK]), ('the shaft cuts into something', p, G[p])
        del G[p]
    for x, side in ((drop.OUT[0], 'west'), (drop.OUT[-1], 'east')):                     # the arch's shoulders
        for z in range(84, 90):
            if (x, top + 4, z) in G:
                G[x, top + 4, z] = f'{KIND[ROCK]}_stairs[facing={side},half=top,shape=straight,waterlogged=false]'
    for p in water:
        assert full(p), ('no rock to sink the pool in', p, G.get(p))
        G[p] = WATER
    POOLS['迷宮密室豎井底的水池'] = water
    ww.INSIDE.update(free)
    for y in (top + 1, 96, 109):                                                # SR2's lights go down with its pipe
        G[drop.MID[0], y, drop.MID[1]] = 'minecraft:light[level=15,waterlogged=false]'
    G[drop.MID[0], top + 1, 82] = 'minecraft:light[level=15,waterlogged=false]'
    log['cells of the drop from the maze'] += len(free)


def mechanisms():
    MECH[-321, 88, 145] = 'mcslime:shadow_plort_collector[claimed=false,facing=east,fill=0]'
    MECH.update(GEYSERS)
    for name, tops in FALLS.items():
        cells = []
        for x, z, y in tops:
            while y >= LO[1] and ((x, y, z) not in G or any(w in G[x, y, z] for w in ('light', 'grass', 'kelp', 'ivy'))):
                G.pop((x, y, z), None)
                if (x, y, z) not in MECH:                     # not the geyser it falls on
                    cells.append((x, y, z))
                y -= 1
        FALLS[name] = cells
        MECH.update({p: 'minecraft:water[level=8]' for p in cells if p not in MECH})


# --- written down ---

def write_mechs(path, lo, size):
    at = lambda sx, sy, sz: [round(.7 * (sx - 1378), 1), round(100 + .7 * (sy - 73), 1), round(20 - .7 * (sz + 1059), 1)]
    entry = lambda kind, node, mod, sr2, **more: {'kind': kind, 'sr2_node': node, 'struct': [int(a - b) for a, b in zip(mod, lo)] if mod else None, 'mod': mod, 'sr2_centre_mod': at(*sr2) if sr2 else None, **more}
    spout = 'SR2 是一直噴；mod 的噴泉有人靠近或每隔一陣子才噴。mod／struct 是中心格（cell=12），整座 5×5×1。'
    size5 = 'SR2 這一座是 ⌀3.5，但管口 ⌀5.7；用 5×5 的大噴泉剛好蓋住 ⌀4.75 的粗管。'
    mechs = [
        entry('傳送門落點 labyPortalArch', 'labyPortalArch', [-270, 93, 73], (995, 69, -1132), block='門在洞的東牆、面向西（joint_mends.json 的補丁；SR2 的門面向西南）：灰磚門柱、銅邊、稜鏡光幕，光墊在 map.json', note='光幕的圖塊只能直放，斜的拱門看起來會斷成一階一階，所以改成正的。洞只有 25 寬、12 高，用的是小一號的門。'),
        entry('間歇泉（大盤缺口正下方）', 'labyGeyser', [-284, 74, 122], (972, 37, -1210), block='mcslime:labyrinth_geyser[patina=true]', note=spout + size5),
        entry('間歇泉（入口平台前）', 'labyGeyser (3)', [-284, 64, 132], (972, 23, -1221), block='mcslime:labyrinth_geyser[patina=true]', note=spout + size5),
        entry('間歇泉（西北高管）', 'labyGeyser (1)', [-298, 96, 96], (949, 68, -1165), block='mcslime:labyrinth_geyser[patina=true]', note=spout + size5),
        entry('間歇泉（西岩台，1.48 倍）', 'labyGeyser_0 (2)', [-312, 63, 110], (929, 21, -1188), block='mcslime:labyrinth_geyser[patina=true]', note=spout),
        entry('間歇泉（斜的，在天花板粗管口）', 'labyGeyser (2)', None, (940, 92, -1160), block='沒有蓋：SR2 用它和西北高管那座把玩家噴上天花板的斜鋼管，回到夢境的迷宮密室；使用者決定這條路只能往下'),
        entry('暗影收集器 WallLighting', 'shadowPlortDoor', [-321, 88, 145], (917, 54, -1238), block='mcslime:shadow_plort_collector[facing=east]', cells='3×3×3，中心格在 mod'),
        entry('寶箱 ×2（東、西凹室）', 'treasure container', None, None, near=[[-245, 87, 145.7], [-308.8, 87, 145.6]], block='還沒放'),
    ]
    sounds = [('envWaterfallGorgeMedium', (958.3, 57.7, -1164.0)), ('envLabPipes', (951.2, 96.7, -1154.7)), ('envLabPipes', (945.9, 123.6, -1143.1)), ('envCaveLabCorners', (937.4, 125.9, -1145.2)),
              ('envLabSeaLight', (997.6, 3.0, -1201.6)), ('envLabSeaLight', (943.6, 1.8, -1208.0)), ('envLabSeaLight', (946.8, 2.6, -1180.3)), ('envLabPipes', (986.4, 38.0, -1196.4)),
              ('envLabPipes', (984.3, 48.9, -1205.6)), ('envLabPipes', (955.3, 51.1, -1208.9)), ('envLabPipesGrate', (929.1, 64.1, -1207.6)), ('envLabPipesGrate', (928.8, 63.8, -1195.4)),
              ('envLabPipesGrate', (928.5, 63.9, -1183.3)), ('envLabPipesGrate', (985.6, 83.2, -1178.7)), ('envCaveLabCorners', (1019.3, 58.4, -1238.8)), ('envCaveLabCorners', (926.4, 57.0, -1240.0))]
    pools = []
    for name, c in POOLS.items():
        y = max(p[1] for p in c)                              # the water's surface, and what stands round that
        rim = {add(p, (a, 0, b)) for p in c if p[1] == y for a, b in FLAT} - c
        pools.append({'name': name, 'surface_y': round(y + .89, 2), 'rim_top_y': min(y + (2 if full(add(q, (0, 1, 0))) else 1) for q in rim), 'cells_mod': [list(p) for p in sorted(c)]})
    falls = []
    for name, c in FALLS.items():
        runs = collections.defaultdict(list)
        for x, y, z in c:
            runs[x, z].append(y)
        falls.append({'name': name, 'columns_mod': [[x, z, min(v), max(v)] for (x, z), v in sorted(runs.items())]})
    doc = {'building': 'ww_strand', 'sr2_cell': 'zoneLabStrandEntrance/cellWaterworksEntryStrand', 'origin_mod_y100': [int(v) for v in lo], 'size': [int(v) for v in size], 'scale': .7,
           'scale_note': '使用者：「照 SR2 重蓋」、「70%」。x = 0.7(SR2x-1378)，y = 100+0.7(SR2y-73)，z = 20-0.7(SR2z+1059)；放進地圖的位置還沒決定。',
           'build_steps': ['python -I scripts/sr2/ww_strand_rock.py <SR2 匯出>/…/zoneLabStrandEntrance.glb：岩洞轉成方塊，存 ww_strand_rock.npz（只有岩洞要改時才重跑）', 'python -I scripts/sr2/ww_strand_70.py'],
           'joins': 'ww_corridor：南門 x -287..-280、z 165、地面站立高度 74，兩棟沒有共用的格子。dream_maze_secret：西北牆後面岩石裡的豎井（中心 x -303、z 77，直徑 8），這一棟蓋 y 80..117，上半段 y 118..130 在 dream_maze_secret，兩棟沒有共用的格子；只能從夢境往下。',
           'maze_drop_note': '從夢境迷宮密室（腳高 131）掉進水池（水面 82.89）：落差 48 格，水有 1 到 3 格深，不受傷。出口是南邊 2 格高、水深 1 格的矮水道（x -305..-302、z 81..83），出去是牆上的拱和岩台（站立高度 83）。水道一定會碰到水，被間歇泉噴高的玩家到這裡升級背包也要從水面重算 24 格，最高到 y 108 左右，離洞穴地面還差 23 格。水道不要加高，也不要把水拿掉，不然從西北間歇泉可以飛回去，繞過暗影寶石門。位置和大小在 scripts/sr2/maze_drop.py。',
           'note': '結構座標 = mod − origin。機關和落水不放進 nbt（要看全貌：--with-mechs=<檔案>）。near 是 SR2 的位置，還沒定到格子。y 36 以下是開的，等於 SR2 的深淵；放進地圖時要決定掉下去怎麼辦。',
           'mechs': mechs, 'falls': falls, 'falls_note': 'columns_mod 是 [x, z, 最低 y, 最高 y]，用落水方塊（water level=8）填。',
           'ambient_sounds': [{'sr2_source': n, 'mod': at(*p)} for n, p in sounds],
           'sound_note': 'ambient_sounds 是 SR2 的音源位置，這裡都還沒放音源方塊；水管聲、格柵聲和燈聲由方塊標籤 mcslime:ambience/* 自己播。',
           'pools': pools, 'pools_note': '水只准在 cells_mod 這些格子（check_building.py 會查）。',
           'stand_ins': ['大盤到角落平台的粗管：SR2 ⌀4.2，用 ⌀3 的中管（粗管沒有斜段和彎頭）', '吊桿：SR2 是粗鐵桿加大環，用 ⌀0.9 的細管加箍', '大盤的雕花木金圈：石磚底座上面放 ⌀17 銅環（SR2 寬 2 格、鏤空；銅環寬不到 1 格）', '南牆菱形飾牌：鋼方塊拼的菱形加漩渦圓牌', '圓壁燈：牆裡的光加 ⌀3 銅環',
                         '寬葉海草：現有的兩種海草', '圓柱：天空區圓角 2×2', '噴泉史萊姆臉：石頭史萊姆放大到 6.4 格'],
           'not_built': ['天花板西北 ⌀21 的超大斜管（SR2 從這裡通夢境的迷宮密室；改成牆後面直的岩石豎井，只能往下）', '破水管和散落的管段', '粗鎖鏈的扣環', '深淵的青色光和霧（現在只有看不見的光源，沒有顏色）']}
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(stones.texts(doc), f, ensure_ascii=False, indent=1)
        f.write('\n')


def build():
    global M
    random.seed(11)
    air, mass, kind = cave()
    M = kind.repeat(2, 0).repeat(2, 1).repeat(2, 2)
    trim()
    lower_levels()
    dish()
    side_walls()
    corners()
    south_front()
    portal_cave()
    blocks(air | mass)
    ww.INSIDE.update(tuple(p) for p in (np.argwhere(air) + LO).tolist())
    sand_slope()
    lone_rocks()
    del G[-270, 88, 96]                                       # one block of sand against the cave's wall
    G[-270, 87, 96] = KIND[SAND]
    del G[-284, 86, 113]                                      # a corner of the dish's rim that stands on the water
    s = pipes()
    columns()
    balcony_pool()
    ornaments()
    rings()
    mechanisms()
    ww.KEEP.update(MECH)
    ww.KEEP.update((x, y, z) for x in range(-285, -282) for y in range(74, 84) for z in range(138, 165))               # ways that stay clear
    ww.KEEP.update((x, y, z) for x in range(-278, -275) for y in range(88, 96) for z in range(76, 96))
    furniture()
    plants()
    light(air)
    maze_drop()
    ww.check(s)
    for p in MECH:
        assert p not in G, ('in the way of a mechanism', p, G.get(p), MECH[p])


def main():
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if a.startswith('--'))
    build()
    P = np.array(list(G))
    lo, size = P.min(0), np.ptp(P, 0) + 1
    empty = np.zeros(size, np.int8)
    local = lambda d: {tuple(int(v) for v in np.array(p) - lo): v for p, v in sorted(stones.ours(d).items())}
    sr2_building.write_structure(empty, opt.get('out', OUT), local(G), True)
    if 'with-mechs' in opt:
        sr2_building.write_structure(empty, opt['with-mechs'], local({**G, **MECH}), True)
    write_mechs(opt.get('out', OUT)[:-4] + '_mechs.json', lo, size)
    print(dict(log))
    print('origin', lo.tolist(), 'size', size.tolist(), len(G), 'blocks,', len(MECH), 'cells of mechanisms and falling water left out')


if __name__ == '__main__':
    main()
