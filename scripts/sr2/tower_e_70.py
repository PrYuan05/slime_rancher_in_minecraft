"""Tower E at 70%, from sr2_building.py's raw shell to sr2_bld/tower_e.nbt, the way tower_a_70.py and tower_c_70.py do theirs.

The raw shell (build_opts in tower_e_mechs.json) has SR2's walls, but the room inside is rough: the ceiling's thin plates and
gold rings come out as loose blocks, ivy fills the doorway. The room is round, so everything in it is laid again from circles
round one middle block, at SR2's own heights and radii at 70%:

  1 shell     copper back to stone, no lone blocks, each storey of the outside in one circle and one stone
  2 room      the round room with its ledge and dished ceiling, the two stone rings round the geyser, the door
  3 bands     SR2's copper trims, the windows' frames, the two gold rings on the ceiling
  4 fittings  round pillars, carved slime heads, lamps, copper pendants, pots, ivy, rocks, plants, the small tree on the ledge

The geyser, the Twin statue and the projector are not in the file: tower_e_mechs.json lists them, like every building's.
--with-mechs=<file.nbt> also writes a copy with the geyser, for photos.

Run from the root of the repo: python -I scripts/sr2/tower_e_70.py <raw .nbt> [--out=<.nbt>] [--with-mechs=<.nbt>]
                               python -I scripts/sr2/tower_e_70.py <a finished tower_e.nbt> --fruit=only     (its fruit tree, nothing else)
                               python -I scripts/sr2/tower_e_70.py <a finished tower_e.nbt> --heads=only     (its carved slime heads, nothing else)
"""
import sys, os, random, collections
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import sr2_building, check_building
import tower_a_70 as kit
from tower_a_70 import G, log, add, L, FLAT, SIDE

ORIGIN, SIZE = (-67, 44, 49), (40, 114, 42)
OUT = 'src/main/resources/data/mcslime/structure/sr2_bld/tower_e.nbt'
COPPER, SMOOTH, BRICK, PAVING, MOSS = (L + n for n in ('sky_copper_band', 'sky_smooth', 'sky_coursing', 'sky_paving', 'teal_moss'))
SOLID = {COPPER, SMOOTH, BRICK, PAVING, MOSS, L + 'cream_brick', L + 'sky_ashlar', L + 'andesite'}
AXIS = (-47.25, 70.1)                   # SR2's middle of the tower
CX, CZ = -48, 70                        # the middle block of the room: (a, b) below are blocks east and south of it
ROOM, LEDGE = 12.6, 10.5                # the room's radius below and above the ledge (SR2 13.4 and 10.6, to the wall's face)
CAPITALS = [(11, -6), (0, -12), (11, 6), (0, 12), (-11, 6), (-11, -6)]          # the last is over the door and has no pillar
TURNS = (2, 0, 4, 0, 2)                 # which way the stone rings on the pillars face
BOTTLES = [(-3, 5), (3, -5), (-5, -3)]
DOOR = np.radians(215.5)                # from east to south, as SR2's doorway in the ring wall
GEYSER = (CX, 99, CZ)
STATUE = (CX + 10, 117, CZ)

at = lambda a, y, b: (CX + a, y, CZ + b)
rad = lambda p: float(np.hypot(p[0] - CX, p[2] - CZ))
out = lambda p: float(np.hypot(p[0] + .5 - AXIS[0], p[2] + .5 - AXIS[1]))
solid = lambda p: G.get(p) in SOLID
DISC = [(a, b) for a in range(-19, 20) for b in range(-19, 20)]


def corner(a, b):
    """the facing of a quarter round in a notch of a round's outline (LabyrinthRoundCornerBlock)"""
    return {(1, 0): 'north', (1, 1): 'east', (0, 1): 'south', (0, 0): 'west'}[int(a > 0), int(b > 0)]


# --- 1 shell ---

# SR2's outside from the bottom up, each storey one circle so that no block stands out of the wall by itself (SR2 at 70%:
# 16.9 blocks, the skirt 17.9, the eaves 17.5; a step between two storeys is a whole block here, or it comes out ragged)
WALL, WIDE = 17.6, 18.5
STOREYS = [(44, 61, WALL, BRICK), (62, 86, WIDE, SMOOTH), (87, 112, WALL, BRICK), (113, 130, WALL, SMOOTH), (131, 137, WALL, BRICK), (138, 138, WALL, SMOOTH),
           (139, 144, WIDE, SMOOTH)] + [(145 + n, 145 + n, r, SMOOTH) for n, r in enumerate((17.6, 16.8, 16.3, 15.7, 14.9, 14.0, 12.4, 10.5, 8.7, 6.0))]
on_ledge = lambda p: p[2] < 56 and -48 < p[0] < -35 and 126 <= p[1] <= 131        # the small tree's


def outline():
    """Every storey of the outside in its circle and its one stone (a plain course under a copper trim); ivy outside moves with the wall."""
    ivy = [p for p, v in G.items() if ':vine' in v and out(p) > 14]
    for p in ivy:
        del G[p]
    for y0, y1, r, stone in STOREYS:
        for y in range(y0, y1 + 1):
            for a, b in DISC:
                p = at(a, y, b)
                if out(p) > r:
                    if solid(p) and not on_ledge(p):
                        del G[p]
                        log['wall off'] += 1
                elif out(p) > r - 1.6:
                    log['wall on'] += not solid(p)
                    G[p] = SMOOTH if y in (97, 112) else stone
    for a, b in DISC:                               # the step before the door: SR2 stands two pots on it
        p = at(a, 98, b)
        turn = abs(np.degrees(np.arctan2(p[2] + .5 - AXIS[1], p[0] + .5 - AXIS[0]) - DOOR) % 360)
        if WALL < out(p) <= WIDE + .4 and min(turn, 360 - turn) <= 21:
            G[p] = PAVING
            G[add(p, (0, -1, 0))] = SMOOTH
    d = np.array((np.cos(DOOR), np.sin(DOOR)))      # round the doorway: SR2 set a flat arch of plain stone in the wall, half a block back (Arch16m_extended)
    for a, b in DISC:
        q = np.array((CX + a + .5 - AXIS[0], CZ + b + .5 - AXIS[1]))
        aside = abs(float(q[0] * d[1] - q[1] * d[0]))
        if q @ d < 10 or not 15 < np.hypot(*q) <= WALL:
            continue
        for y in range(99, 108):
            if aside <= {106: 3.5, 107: 2.5}.get(y, 4.5):
                if np.hypot(*q) > WALL - 1:
                    del G[at(a, y, b)]
                else:
                    G[at(a, y, b)] = SMOOTH
                log['arch round the door'] += 1
        if np.hypot(*q) > WALL - 1 and aside <= 4.5:
            G[at(a, 98, b)] = PAVING
    for p in ivy:
        spots = [q for i in (-1, 0, 1) for j in (-1, 0, 1) for q in [add(p, (i, 0, j))] if G.get(q) is None and any(solid(add(q, (i, 0, j))) for i, j in FLAT)]
        if spots:
            q = min(spots, key=lambda q: (abs(q[0] - p[0]) + abs(q[2] - p[2]), q))
            on = {SIDE[d] for d in FLAT if solid(add(q, (d[0], 0, d[1])))}
            G[q] = 'minecraft:vine[' + ','.join(f'{w}={str(w in on).lower()}' for w in ('east', 'north', 'south', 'up', 'west')) + ']'
            log['vines'] += 1


# --- 2 room ---

def is_open(r, y):
    if y < 118:
        return r <= ROOM
    if y < 122:
        return r <= LEDGE
    return r <= 8.8 if y == 122 else 3.7 < r <= 7.2 if y == 123 else False


def room():
    for a, b in DISC:
        r = float(np.hypot(a, b))
        if r > ROOM + 2:
            continue
        for y in range(99, 125):
            p = at(a, y, b)
            if is_open(r, y):
                G.pop(p, None)
            elif y < 118 or r < LEDGE + 2:
                G[p] = BRICK if y < 113 else SMOOTH
        if r <= ROOM:
            G[at(a, 98, b)] = PAVING if r <= 2.9 or 4.2 < r <= 6.9 else MOSS      # stone round the geyser and under the ring
    for a, b in CAPITALS:
        for i, j in DISC:
            if np.hypot(i - a, j - b) <= 2.3 and LEDGE < np.hypot(i, j) <= ROOM:
                for y in range(114, 118):
                    G[at(i, y, j)] = SMOOTH


def ring(y0, y1, door):
    """A round wall one block thick, 11 across, its outline smoothed with quarter rounds."""
    wall = {(a, b) for a, b in DISC if 4.2 < np.hypot(a, b) <= 5.4}
    notch = {(a, b) for a, b in DISC if abs(a) >= 3 and abs(b) >= 3 and (a, b) not in wall
             and (a - np.sign(a), b) in wall and (a, b - np.sign(b)) in wall}
    for y in range(y0, y1 + 1):
        shut = lambda a, b: not (door and y < 102 and 16 <= np.degrees(np.arctan2(b, a)) % 360 <= 50)
        for a, b in wall:
            if shut(a, b):
                G[at(a, y, b)] = SMOOTH
        for a, b in notch:
            if shut(a, b):
                G[at(a, y, b)] = f'{L}sky_round_corner[facing={corner(a, b)}]'


def door():
    """SR2's arched doorway, 4 wide, through the wall to the north-west, in a plain stone frame."""
    d = np.array((np.cos(DOOR), np.sin(DOOR)))
    for a, b in DISC:
        q = np.array((CX + a + .5 - AXIS[0], CZ + b + .5 - AXIS[1]))
        along, aside = float(q @ d), abs(float(q[0] * d[1] - q[1] * d[0]))
        if along < 10 or np.hypot(*q) > 19:
            continue
        for y in range(99, 108):
            p = at(a, y, b)
            if aside <= (2.05 if y < 103 else 1.3 if y == 103 else 0):
                G.pop(p, None)
            elif solid(p) and aside <= (3.3 if y < 104 else 2.4 if y == 104 else 0) and np.hypot(a, b) > ROOM:
                G[p] = SMOOTH
        if aside <= 2.05 and G.get(at(a, 98, b)) is not None:
            G[at(a, 98, b)] = PAVING


# --- 3 bands ---

def bands():
    for y in (98, 113, 130):                        # round the outside
        for a, b in DISC:
            p = at(a, y, b)
            if solid(p) and 15 < out(p) < 19 and any(not solid(q) and out(q) > out(p) for q in (add(p, (i, 0, j)) for i, j in FLAT)):
                G[p] = COPPER
                log[f'band y {y}'] += 1
    for y in (117, 118, 121):                       # round the room: under the ledge, along its lip, round the ceiling
        for a, b in DISC:
            p = at(a, y, b)
            if solid(p) and rad(p) <= ROOM + 1.5 and any(not solid(q) and rad(q) < rad(p) + .1 for q in (add(p, (i, 0, j)) for i, j in FLAT)):
                G[p] = COPPER


UPPER = [(-63.8, 67.3), (-61.9, 61.8), (-58.2, 57.3), (-53.2, 54.4), (-47.4, 53.2), (-41.6, 54.2), (-36.6, 57.2), (-32.8, 61.6), (-30.8, 67), (-30.6, 72.9), (-63.8, 73.2)]
LOWER = [(-63.6, 66.1), (-57.2, 56.6), (-52, 54), (-46.2, 53.3), (-40.5, 54.8), (-35.6, 58), (-32.2, 62.7), (-30.5, 68.3), (-31, 74.1), (-64.1, 71.9)]


def windows():
    """SR2's narrow windows: a copper frame one block wide in the outside of the wall."""
    for places, y0, y1 in ((UPPER, 133, 136), (LOWER, 91, 93)):
        for x, z in places:
            face = [(a, b) for a, b in DISC if all(solid(at(a, y, b)) for y in range(y0, y1 + 1))
                    and any(all(not solid(at(a + i, y, b + j)) for y in range(y0, y1 + 1)) and out(at(a + i, 0, b + j)) > out(at(a, 0, b)) for i, j in FLAT)]
            a, b = min(face, key=lambda c: np.hypot(CX + c[0] + .5 - x, CZ + c[1] + .5 - z))
            for y in range(y0, y1 + 1):
                G[at(a, y, b)] = COPPER
            log['windows'] += 1


RING_PX = {7: 8, 11: 10}                            # BrassRingMath.RING_WIDTH


def brass_ring(d, y):
    """a gold ring flat against the ceiling over y: LabyrinthBrassRingBlock facing=down, cells row by row (right is west, up is north)"""
    r, w = 8 * d, RING_PX[d]
    px = np.arange(16 * d) * 2 + 1 - 2 * r
    q = px[:, None] ** 2 + px[None, :] ** 2
    on = (q >= (2 * (r - w)) ** 2) & (q < (2 * r) ** 2)             # [v, u]
    n = 0
    for cy in range(d):
        for cx in range(d):
            if on[cy * 16:cy * 16 + 16, cx * 16:cx * 16 + 16].any():
                p = at(d // 2 - cx, y, d // 2 - cy)
                assert G.get(p) is None and solid(add(p, (0, 1, 0))), ('gold ring', d, p, G.get(p))
                G[p] = f'{L}brass_ring_d{d}[cell={n},facing=down]'
                n += 1


# --- 4 fittings ---

WAYS = ('middle', 'north', 'north_east', 'east', 'south_east', 'south', 'south_west', 'west', 'north_west')
STEP = ((0, 0), (0, -1), (1, -1), (1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0), (-1, -1))


def pillar(kind, a, b, layers, turn=None):
    """3 x 3 cells a layer; where the wall or a ring stands in one, the pillar runs into it"""
    for layer in range(layers):
        for cell, (i, j) in zip(WAYS, STEP):
            p = at(a + i, 99 + layer, b + j)
            assert cell != 'middle' or not solid(p), ('a pillar in a wall', kind, p)
            if not solid(p):
                G[p] = f'{L}pillar_{kind}_small[cell={cell},layer={layer}' + (f',turn={turn}]' if turn is not None else ']')


HEADS = [('laughing', -5, -9, 15, 35), ('startled', 5, -9, 1, 52), ('startled', 5, 9, 7, 53), ('laughing', -5, 9, 9, 30)]

HEAD = 4.2


def heads():
    """SR2's carved slime heads, as wide as the Twin statue between them (user, 2026-12-30; 70 % of SR2's are 3.6), half in the ledge; barriers fill the body so that nobody walks through it."""
    for kind, a, b, turn, tilt in HEADS:
        p = at(a, 117, b)
        assert G.get(p) is None, ('a head in a wall', p, G.get(p))
        G[p] = f'mcslime:ruin_slime_statue_{kind}[rotation={turn}]{{id:mcslime:ruin_slime_statue,Scale:{HEAD},Tilt:{tilt}}}'
        for i in (-1, 0, 1):
            for h in (0, 1, 2, 3):
                for j in (-1, 0, 1):
                    q = add(p, (i, h, j))
                    if q not in G and i * i + (h - 1.3 * HEAD / 3.6) ** 2 + j * j < (1.4 * HEAD / 3.6) ** 2:
                        G[q] = 'minecraft:barrier'
                        log['barriers'] += 1


def strand(a, y, b, chain, ends):
    """a chain from the ceiling over (a, b) down to y, then the states of `ends` from the top down"""
    top = next(h for h in range(y, 126) if solid(at(a, h, b)))
    for i, h in enumerate(range(top - 1, y - 1, -1)):
        assert at(a, h, b) not in G, ('in the way of a strand', a, h, b)
        G[at(a, h, b)] = f"{L}{chain}[piece={'cap' if i == 0 else 'rod' if i % 2 else 'joint'}]"
    for i, v in enumerate(ends):
        assert at(a, y - 1 - i, b) not in G, ('in the way of a strand', a, y - 1 - i, b)
        G[at(a, y - 1 - i, b)] = v


#           a, b, lowest end at 1.0, pendant, rotation: SR2's labyHanging01..06, all inside the smaller gold ring
STRANDS = [(0, -2, 126.6, 'plate', 0), (-2, 1, 126.6, 'plate', 3), (2, -1, 127.7, None, 0), (0, 2, 126.2, None, 0), (1, -2, 126.0, 'flower', 1), (-2, 0, 126.0, 'flower', 4),
           (-1, -2, 128.1, 'ring', 5), (-1, 2, 128.1, 'ring', 0), (1, 2, 128.4, 'loop', 4), (1, 0, 127.7, 'loop', 5), (2, 1, 124.5, 'loop', 5)]


def lamps():
    for a, b, r in ((7, -10, 2), (12, 0, 4), (7, 10, 6), (-7, 10, 10)):                     # on the wall, 5 high
        for h in range(5):
            p = at(a, 102 + h, b)
            assert p not in G, ('wall lamp', p, G.get(p))
            G[p] = f'{L}wall_lamp[part={h},rotation={r}]'
    for a, b, side in ((-6, -11, 'south'), (-12, -1, 'east')):
        assert at(a, 102, b) not in G
        G[at(a, 102, b)] = f'{L}capsule_lamp[facing={side}]'
    for a, b, r, kind in ((9, 8, 15, 'staff_lamp'), (11, 3, 11, 'staff_lamp_single')):
        for h in (0, 1):
            assert at(a, 99 + h, b) not in G, ('staff lamp', a, b)
            G[at(a, 99 + h, b)] = f'{L}{kind}[part={h},rotation={r}]'
    for a, b, r, y, kind in ((-4, 0, 6, 117, 'hanging_lamp'), (-1, -4, 13, 117, 'hanging_lamp'), (4, -1, 12, 114, 'ring_lamp'), (-1, 4, 7, 114, 'ring_lamp')):
        strand(a, y + 2, b, 'lamp_chain', [f'{L}{kind}[part={p},rotation={r}]' for p in (1, 0)])
    for a, b, low, pendant, turn in STRANDS:
        ends = [f'{L}copper_pendant_{pendant}[rotation={turn}]'] if pendant else []
        strand(a, int(round(100 + (low - 100) * .7)) + len(ends), b, 'copper_chain', ends)


IVY_WAYS = {'east': (1, 0, 0), 'north': (0, 0, -1), 'south': (0, 0, 1), 'west': (-1, 0, 0)}


def ivy(leaves):
    """SR2's red and blue ivy lies on the walls; the raw shell has it as whole leaf blocks in and before them."""
    hung = {}
    for p, colour in leaves.items():
        if rad(p) > ROOM + 1.5 or p[1] < 99:
            continue
        spots = [q for i in (-1, 0, 1) for h in (0, -1, 1) for j in (-1, 0, 1) for q in [add(p, (i, h, j))]
                 if q[1] >= 99 and rad(q) <= ROOM and q not in G and any(solid(add(q, d)) for d in IVY_WAYS.values())]
        if spots:
            hung.setdefault(min(spots, key=lambda q: (sum(abs(q[k] - p[k]) for k in range(3)), q)), colour)
    hangable = lambda q: q[1] >= 99 and rad(q) <= ROOM and q not in G and any(solid(add(q, d)) for d in IVY_WAYS.values())
    for p in sorted(hung):                          # nothing shorter than three
        if add(p, (0, 1, 0)) in hung:
            continue
        run = [p]
        while add(run[-1], (0, -1, 0)) in hung:
            run.append(add(run[-1], (0, -1, 0)))
        for step in (-1, 1):
            q = add(run[-1] if step < 0 else p, (0, step, 0))
            while len(run) < 3 and hangable(q) and q not in hung:
                hung[q] = hung[p]
                run.append(q)
                q = add(q, (0, step, 0))
    for _ in range(2):                              # no holes in a hanging
        for p in list(hung):
            q = add(p, (0, -2, 0))
            m = add(p, (0, -1, 0))
            if hung.get(q) == hung[p] and m not in hung and m not in G and any(solid(add(m, d)) for d in IVY_WAYS.values()):
                hung[m] = hung[p]
    left = set(hung)
    while left:                                     # no lone tufts of it either
        todo = [left.pop()]
        piece = set(todo)
        while todo:
            p = todo.pop()
            near = {q for i in (-1, 0, 1) for h in (-1, 0, 1) for j in (-1, 0, 1) for q in [add(p, (i, h, j))] if q in left and hung[q] == hung[p]}
            left -= near
            piece |= near
            todo += near
        if len(piece) < 3:
            for p in piece:
                del hung[p]
                log['lone ivy off'] += 1
    for p, colour in hung.items():
        faces = {w: solid(add(p, d)) for w, d in IVY_WAYS.items()}
        tip = hung.get(add(p, (0, -1, 0))) != colour
        G[p] = f'{L}{colour}_ivy[' + ','.join(f'{w}={str(v).lower()}' for w, v in faces.items()) + f',tip={str(tip).lower()}]'
        log[colour + ' ivy'] += 1


POTS = [('low', 'blue', p) for p in ((-45.4, 130, 52.6), (-37, 130, 55.9), (-63.4, 99, 64.3), (-58.9, 99, 57.2), (-45.1, 99, 82.7), (-49.2, 99, 82.6), (-59.2, 99, 74.9), (-60, 99, 66.4),
                                     (-48.5, 99, 75.8), (-51.8, 99, 74), (-53.2, 99, 68.8))] \
    + [('low', 'pink', p) for p in ((-42.7, 99, 66.3), (-51.1, 99, 65.5), (-55.5, 99, 59.4), (-49.5, 99, 57.5), (-45.2, 99, 57.6), (-34.7, 99, 66.9), (-37.6, 99, 61.9))] \
    + [('tall', 'dream', p) for p in ((-62.8, 99, 63.1), (-37.7, 130, 55.3))] + [('tall', 'pink', p) for p in ((-45.5, 99, 64.4), (-35.3, 99, 65.5))]
#        middle of SR2's rocks at 1.0
ROCKS = [(-51.8, 143, 68), (-61, 143, 64.6), (-63.8, 143.3, 64.2), (-60.6, 112.6, 91.6), (-76.2, 112.4, 87.4), (-90.4, 98.7, 72.6), (-70.7, 98.7, 83.8), (-81.8, 98.8, 103.4), (-59.3, 98.7, 92.8),
         (-55.5, 98.8, 77.4), (-68.6, 98.7, 93.4), (-67.5, 98.7, 96.3), (-72.6, 98.7, 92.8), (-64.9, 98.7, 87.2), (-62.4, 98.7, 92.6), (-72.2, 98.8, 109.4), (-64, 98.8, 99.6), (-72.2, 98.8, 74),
         (-85, 98.7, 73.3), (-92.2, 98.7, 82.2), (-72.9, 112.5, 97.2), (-73.8, 112.5, 86.6), (-85, 98.8, 83.8), (-69.8, 98.7, 88.3)]
LEAF_PILES = {'blue': [(-34.3, 73.2), (-50.2, 67.8), (-48.8, 66.5), (-45.2, 66.2), (-43.4, 69.4), (-51.2, 69.7), (-48.6, 73.7), (-46.2, 73.8), (-35.4, 75)],
              'red': [(-38.4, 80.4), (-37.1, 78.6), (-33.6, 70)]}
# the red-pink flowers of the 1.0 tower, three patches along the wall and two at the ring, at 1.0
FLOWERS = [(-82, 85), (-82, 87), (-82, 95), (-82, 97), (-81, 84), (-81, 86), (-81, 88), (-81, 94), (-81, 96), (-81, 98), (-80, 83), (-80, 85), (-80, 87), (-80, 95), (-80, 97), (-80, 99), (-79, 84),
           (-79, 86), (-79, 88), (-79, 94), (-79, 96), (-79, 98), (-78, 85), (-78, 95), (-78, 97), (-77, 84), (-77, 96), (-71, 106), (-70, 105), (-70, 107), (-69, 104), (-69, 106), (-68, 105),
           (-67, 104), (-67, 106), (-66, 105), (-66, 107), (-65, 106), (-59, 96), (-59, 98), (-58, 95), (-58, 97), (-57, 94), (-57, 96), (-57, 98), (-56, 95), (-56, 97), (-56, 99), (-55, 96), (-55, 98)]


def at70(x, y, z):
    return x * .7, 100 + (y - 100) * .7, 20 + (z - 20) * .7


def kept(p):
    """where nothing small may stand: the geyser, the way in, the Twin statue"""
    a, b = p[0] - CX, p[2] - CZ
    way = abs(a * np.sin(DOOR) - b * np.cos(DOOR)) < 1.6 and a * np.cos(DOOR) + b * np.sin(DOOR) > 0
    return max(abs(a), abs(b)) <= 1 or (p[1] == 99 and way) or (p[1] == 99 and (a, b) in ((3, 2), (4, 3), (5, 2), (4, 2), (3, 3), (5, 3), (5, 4), (6, 4), (6, 3), (4, 4)))


def small_things():
    free = lambda c: G.get(c) is None and solid(add(c, (0, -1, 0))) and not kept(c)
    for shape, plant, q in POTS:
        c = kit.nearest((q[0], q[1] + .4, q[2]), free)
        assert c, ('no place for a pot', q)
        G[c] = f'{L}pot_{shape}[plant={plant}]'
        log['pots'] += 1
    for q in ROCKS:
        c = kit.nearest(at70(*q), free, 4)
        if c:
            G[c] = L + 'violet_pebbles'
        log['rocks' if c else 'no place for a rock'] += 1
    for x, z, plant in [(x, z, p) for p, k in (('mcslime:ss_blue_tuft', 'blue'), (L + 'ruby_grass', 'red')) for x, z in LEAF_PILES[k]]:
        for i, j in ((0, 0), (.9, .3), (-.4, .9)):  # a pile is 2.2 across
            c = kit.nearest((x + i, 99.2, z + j), lambda c: free(c) and c[1] == 99, 1)
            if c:
                G[c] = plant
                log['leaf piles'] += 1
    for x, z in FLOWERS:
        c = (int(np.floor((x + .5) * .7)), 99, int(np.floor(20 + (z + .5 - 20) * .7)))
        if free(c) and G[add(c, (0, -1, 0))] == MOSS:
            G[c] = 'mcslime:ss_pink_tuft'
            log['flowers'] += 1
    for p in [p for p, v in G.items() if v == MOSS]:
        q = add(p, (0, 1, 0))
        if free(q) and add(q, (0, 1, 0)) not in G and random.random() < .1:
            G[q] = 'mcslime:ember_teal_tuft'
            log['tufts'] += 1


def tree():
    """SR2's small polaricherry (treePolaricherry03), growing out of the wall over the ledge: a ball 2.1 blocks wide, its middle at (-43.9, 133.6, 53)"""
    for y in (130, 131, 132, 133, 134, 135):
        for x in (-46, -45, -44, -43):
            for z in (51, 52, 53):
                if G.get((x, y, z)) and not solid((x, y, z)):
                    del G[x, y, z]
    back = next(z for z in range(52, 58) if solid((-45, 133, z)))
    trunk = (-45, 133, back - 1)
    kit.fruit_tree('polaricherry', trunk, 'z', [p for p in ((x, y, z) for x in (-45, -44) for y in (133, 134) for z in (back - 2, back - 1)) if p != trunk])


def geyser():
    for i in range(9):
        q = add(GEYSER, (i % 3 - 1, 0, i // 3 - 1))
        assert G.get(q) is None, ('in the way of the geyser', q, G.get(q))
        G[q] = f'{L}geyser_small[cell={i},patina=false]'


def check():
    outside = [p for p in G if any(not 0 <= p[i] - ORIGIN[i] < SIZE[i] for i in range(3))]
    assert not outside, ('outside the box', outside[:5])
    for i in (-1, 0, 1):
        for j in (-1, 0, 1):
            for y in range(99, 121):                # the geyser lifts 21.7 blocks
                assert G.get(add(GEYSER, (i, y - 99, j))) is None or y > 116 and 'copper_chain' in G[add(GEYSER, (i, y - 99, j))] or 'pendant' in G[add(GEYSER, (i, y - 99, j))], \
                    ('over the geyser', i, y, j, G[add(GEYSER, (i, y - 99, j))])
            assert solid(add(GEYSER, (i, -1, j)))
    for h in range(4):
        for i in (-1, 0, 1):
            for j in (-1, 0, 1):
                q = add(STATUE, (i, h, j))
                assert not solid(q) or rad(q) > LEDGE, ('in the statue', q)
    # on foot, two high, one step up at most: from outside the door to the geyser, and all round the room
    stand = lambda p: solid(add(p, (0, -1, 0))) and all(G.get(add(p, (0, h, 0))) is None or any(w in G[add(p, (0, h, 0))] for w in ('ivy', 'vine', 'tuft', 'grass')) for h in (0, 1))
    start = min((at(a, 99, b) for a, b in DISC if stand(at(a, 99, b)) and out(at(a, 0, b)) > 14), key=lambda p: abs(np.arctan2(p[2] + .5 - AXIS[1], p[0] + .5 - AXIS[0]) % (2 * np.pi) - DOOR))
    seen, todo = {start}, [start]
    while todo:
        p = todo.pop()
        for i, j in FLAT:
            q = add(p, (i, 0, j))
            if q not in seen and stand(q):
                seen.add(q)
                todo.append(q)
    assert any(max(abs(p[0] - CX), abs(p[2] - CZ)) == 2 for p in seen), 'no way to the geyser'
    log['floor one can walk'] = len(seen)
    log['floor one cannot reach'] = sum(stand(at(a, 99, b)) and at(a, 99, b) not in seen for a, b in DISC if np.hypot(a, b) <= ROOM)
    for p, v in G.items():                          # nothing hangs or stands on air
        if any(w in v for w in ('chain', 'hanging_lamp', 'ring_lamp', 'pendant')):
            assert G.get(add(p, (0, 1, 0))) is not None, ('hangs on nothing', p, v)
        if any(w in v for w in ('pot_', 'tuft', 'pebbles', 'staff_lamp', 'ruby_grass')):
            assert G.get(add(p, (0, -1, 0))) is not None, ('stands on nothing', p, v)


def write(path):
    cells = {tuple(p[i] - ORIGIN[i] for i in range(3)): v for p, v in G.items()}
    sr2_building.write_structure(np.zeros(SIZE, np.int8), path, cells, True)
    print(path, len(cells), 'blocks')


def main():
    args = [a for a in sys.argv[1:] if not a.startswith('--')]
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if a.startswith('--'))
    if len(args) != 1:
        sys.exit(__doc__)
    random.seed(7)
    _, P, k, pal, _ = check_building.load(args[0])
    G.update({tuple(p): pal[i] for p, i in zip((P + np.array(ORIGIN)).tolist(), k.tolist())})
    if 'only' in (opt.get('fruit'), opt.get('heads')):
        for kind, a, b, turn, tilt in HEADS:        # always: a file that is read in has lost how large its heads are
            x, y, z = at(a, 117, b)
            for q in [q for q, v in G.items() if max(abs(q[0] - x), abs(q[1] - y), abs(q[2] - z)) <= 4 and ('ruin_slime_statue' in v or v == 'minecraft:barrier')]:
                del G[q]
        heads()
        if opt.get('fruit') == 'only':
            tree()
        write(opt.get('out', OUT))
        return
    leaves = {}
    for p, v in list(G.items()):                    # the converter's stand-ins, laid again below; its copper is stone until 3
        if 'starlight_blue_leaves' in v or 'crimson_spruce_leaves' in v:
            leaves[p] = 'blue' if 'blue' in v else 'crimson'
        if v == COPPER:
            G[p] = SMOOTH
        elif not solid(p) and ':vine' not in v:
            del G[p]
    kit.clean_shell()
    outline()
    room()
    ring(99, 103, True)
    ring(106, 108, False)
    door()
    bands()
    windows()
    brass_ring(7, 122)
    brass_ring(11, 123)
    for (a, b), turn in zip(CAPITALS, TURNS):
        pillar('ringed', a, b, 15, turn)
    for a, b in BOTTLES:
        pillar('tapered', a, b, 9)
    heads()
    lamps()
    ivy(leaves)
    small_things()
    tree()
    kit.held_vines()
    check()
    print(dict(log))
    write(opt.get('out', OUT))
    if 'with-mechs' in opt:
        geyser()
        write(opt['with-mechs'])


if __name__ == '__main__':
    main()
