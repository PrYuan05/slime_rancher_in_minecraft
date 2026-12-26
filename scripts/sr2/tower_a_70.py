"""Tower A at 70% (user 2026-12-23: 「照 70% 做」), from sr2_building.py's raw shell to sr2_bld/tower_a.nbt.

A shell made at 0.7 is SR2's shape but rough: single blocks stand out of its faces, its pipes are solid steel, its doors
and fountains are missing. This lays all of that by hand, in the mod's frame (y100), in this order:

  1 clean     no lone blocks out of a face or holes into it, one kind of stone a course (user: 「方塊不要用太雜凸一塊之類的都不太好」)
  2 pipes     SR2's seven lines with the round pipe's own blocks (pipe_lines.py), a flat stone face behind every wall seat
  3 bowls     two basins with still water, stone under the small geysers
  4 fittings  clay pots, the two copper gates' openings, lamps
  5 floor     no holes behind the pipes
  6 plants    tufts on the moss, ivy in a few broad clumps
  7 balcony   the middle geyser's rim: half blocks on a copper band

The mechanisms (geysers, gates, the floor button) are part of the build but are left out of the file: they are listed in
tower_a_mechs.json, like every building's. --with-mechs=<file.nbt> also writes a copy that has them, for photos.

Run from the root of the repo: python -I scripts/sr2/tower_a_70.py <raw .nbt of build_opts> [--out=<.nbt>] [--with-mechs=<.nbt>]
"""
import sys, os, random, collections
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from scipy import ndimage
import sr2_building, check_building
from pipe_lines import Laid, footing

ORIGIN, SIZE, SCALE = (31, 76, 66), (56, 86, 72), 0.7
OUT = 'src/main/resources/data/mcslime/structure/sr2_bld/tower_a.nbt'
FLOOR_BUTTON = (61, 111, 87)          # its low corner; 0.7 west of SR2's, clear of the wall's corners (65, 86) and (65, 90)
L = 'mcslime:labyrinth_'
FLAT = ((1, 0), (-1, 0), (0, 1), (0, -1))
SIX = ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))
SIDE = {(1, 0): 'east', (-1, 0): 'west', (0, 1): 'south', (0, -1): 'north'}
GEYSERS = [(53, 112, 83), (67, 122, 92)]          # the middle cell of each small geyser
GATES = [((61, 112, 74), 0), ((53, 112, 94), 3)]  # the copper gates' first cell and turn (LabyrinthCopperGateBlock)
STONE = ('sky_smooth', 'sky_coursing', 'cream_brick', 'andesite', 'sky_paving')
THIN = ('vine', 'leaves', 'tuft', 'grass_', 'short', 'lantern', 'pot', 'bridge_arch', 'geyser', 'water')

G, log = {}, collections.Counter()
near70 = lambda x, y, z: (x * SCALE, 100 + (y - 100) * SCALE, 20 + (z - 20) * SCALE)     # a place in the 1.0 tower
add = lambda p, d: (p[0] + d[0], p[1] + d[1], p[2] + d[2])


def full(p):
    """a whole block (pipes too)"""
    b = G.get(p)
    return b is not None and not any(w in b for w in THIN)


def stone(p):
    return full(p) and 'pipe' not in G[p] and 'copper' not in G[p]


def wall(p, why):
    """stone at p, of the kind most of the wall around it is"""
    n = collections.Counter(G[q] for a in range(-3, 4) for c in range(-3, 4) for b in (0, 1, -1) for q in [(p[0] + a, p[1] + b, p[2] + c)]
                            if stone(q) and not any(w in G[q] for w in ('moss', 'paving'))).most_common(1)
    G[p] = n[0][0] if n else L + 'sky_smooth'
    log[why] += 1


def fruit_tree(kind, trunk, axis, crown, gone=()):
    """a fruit tree at a wall: one block of trunk and its leaves in one piece. The game draws leaves that touch as one ball (client/render/tree/LeafShape);
    one that stands out by itself is a second, small ball. What was there of the tree, and the cells of gone, make room"""
    x, y, z = trunk
    for p in [(x + a, y + b, z + c) for a in range(-3, 4) for b in range(-3, 5) for c in range(-3, 4)]:
        if f':{kind}_l' in G.get(p, '') or p in gone:
            del G[p]
    for p in [trunk, *crown]:
        assert p not in G, (kind, 'in the way', p, G[p])
        G[p] = f'mcslime:{kind}_leaves[age=0,falls=false]'
    G[trunk] = f'mcslime:{kind}_log[axis={axis},long=false,root=none]'
    log['fruit trees'] += 1


# --- 1 clean ---

def clean(limit):
    """Takes off pieces of up to `limit` blocks that stand out of a face, fills holes of the same size that go into one."""
    A = np.array([p for p in G if full(p)])
    lo = A.min(0) - 2
    V = np.zeros(np.ptp(A, 0) + 5, bool)
    V[tuple((A - lo).T)] = 1
    for fill in (False, True):
        W, todo = ~V if fill else V, set()
        for ax in range(3):
            st = np.zeros((3, 3, 3), bool)
            st[1, 1, 1] = 1
            for a in range(3):
                if a != ax:
                    for e in (0, 2):
                        i = [1, 1, 1]
                        i[a] = e
                        st[tuple(i)] = 1
            lab, k = ndimage.label(W, st)
            small = (lab > 0) & (np.bincount(lab.ravel())[lab] <= limit)
            for s in (1, -1):
                shows, behind = small & ~np.roll(W, s, ax), np.roll(W, -s, ax)
                ok = np.ones(k + 1, bool)
                ok[np.unique(lab[small & ~shows])] = 0          # the whole piece shows on this side
                if not fill:
                    ok[np.unique(lab[small & ~behind])] = 0     # and sits on the wall behind it
                todo |= {tuple(int(v) for v in q + lo) for q in np.argwhere(small & ok[lab])}
        for q in todo:
            b = G.get(q)
            if not fill:
                if b and 'steel' not in b:
                    del G[q]
                    V[tuple(np.array(q) - lo)] = 0
                    log['bumps off'] += 1
            elif b is None:
                nb = [G[r] for r in (add(q, d) for d in ((1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1), (0, -1, 0), (0, 1, 0))) if full(r) and 'steel' not in G[r]]
                if nb:
                    G[q] = collections.Counter(nb).most_common(1)[0][0]
                    V[tuple(np.array(q) - lo)] = 1
                    log['pits filled'] += 1


def one_course(y):
    """each joined-up run of wall at one height is one kind of stone"""
    kind = lambda q: next(s for s in STONE if s in G[q])
    left = {q for q in G if q[1] == y and full(q) and any(s in G[q] for s in STONE) and any(not full((q[0] + a, y, q[2] + b)) for a, b in FLAT)}
    whole = collections.Counter(kind(q) for q in left)
    while left:
        todo = [left.pop()]
        piece = set(todo)
        while todo:
            x, _, z = todo.pop()
            for a in (-1, 0, 1):
                for b in (-1, 0, 1):
                    r = (x + a, y, z + b)
                    if r in left:
                        left.discard(r)
                        piece.add(r)
                        todo.append(r)
        n = collections.Counter(kind(q) for q in piece) if len(piece) >= 12 else whole
        tot = sum(n.values())
        k = 'cream_brick' if n['cream_brick'] >= .45 * tot else 'sky_coursing' if n['sky_coursing'] >= .5 * tot else 'sky_smooth'
        for q in piece:
            G[q] = L + k


def clean_shell():
    for _ in range(3):
        clean(14)
    for y in range(min(q[1] for q in G), max(q[1] for q in G) + 1):
        one_course(y)
    for q in list(G):   # floors: moss or paving, nothing else
        if full(q) and any(s in G[q] for s in ('sky_smooth', 'sky_coursing', 'andesite')) and not full(add(q, (0, 1, 0))) \
                and all(full((q[0] + a, q[1], q[2] + b)) for a, b in FLAT):
            G[q] = L + 'sky_paving'


# --- 2 pipes ---

def pipe_lines():
    s = Laid()
    # 1, x 68: up out of the west floor, over to the wall, under the ledge
    s.seat((68, 113, 85), '+y')
    s.piece('s_long', (68, 114, 85), '+y', '-z')
    s.straight((68, 123, 81), (68, 125, 81))
    s.seat((68, 126, 81), '-y')                    # no support: the wall is a cell away
    # 2, x 75: up the tower's foot, over, and by the elbow to the wall; out of the wall's other face, a grate at its mouth
    s.seat((75, 95, 83), '+y')
    s.straight((75, 96, 83), (75, 111, 83), (103,))
    s.piece('round_support', (75, 108, 83), '+y', '+x')
    s.piece('s_long', (75, 112, 83), '+y', '+x')
    s.straight((79, 121, 83), (79, 122, 83))
    s.piece('elbow', (79, 122, 83), '+y', '-x')
    s.seat((76, 124, 83), '+x')
    s.seat((70, 124, 84), '-x')                    # a cell over, to pass the pipe at x 68
    s.straight((69, 124, 84), (69, 124, 84), axis=0)
    s.piece('round_grate', (68, 124, 84), '-x')
    # 3, x 63: up the south wall to the top
    s.seat((63, 111, 93), '+y')
    s.piece('s_short', (63, 112, 93), '+y', '+z')
    s.straight((63, 119, 96), (63, 143, 96), (119, 132))
    s.piece('round_support', (63, 125, 96), '+y', '-z')
    s.piece('round_support', (63, 137, 96), '+y', '-z')
    s.seat((63, 144, 96), '-y')
    # 4, x 67: short, from the bowl's rim to the ledge above
    s.seat((67, 113, 92), '+y')
    s.straight((67, 114, 92), (67, 119, 92))
    s.piece('round_support', (67, 117, 92), '+y', '-z')
    s.seat((67, 120, 92), '-y')
    # 5: out of the south wall and away
    s.seat((60, 101, 105), '+z')
    s.piece('s_long', (60, 101, 106), '+z', '+y')
    s.straight((60, 105, 115), (60, 105, 134), (119,))
    s.piece('end_cap', (60, 105, 135), '+z')
    # 6 and 7: the slanted ones
    for x, y, z, length in ((62, 108, 101, 11), (72, 96, 107, 5)):
        s.seat((x, y, z), '+z')
        ex, _, ez = s.slanted((x, y, z + 1), '+z', '+x', length)
        s.straight((ex, y, ez + 1), (ex, y, ez + 1), (ez + 1,), axis=2)
        s.piece('end_cap', (ex, y, ez + 2), '+z')
    return s


# copper blocks that stood for the pipes' own fittings: middle, reach
OLD_FITTINGS = [((72.2, 124.2, 83.7), 3), ((75.5, 124.2, 83.6), 3), ((63.7, 111.5, 93.4), 2), ((69.1, 113.4, 85.1), 2.6), ((76.3, 95.3, 83.3), 2.6),
                ((67.3, 113.7, 92.7), 2.4), ((62.6, 108.9, 101.6), 3.2), ((72.4, 108.5, 116), 3.2), ((60.5, 105.1, 118.7), 3.2), ((71.8, 95.8, 105.4), 3.2),
                ((71, 124.2, 84), 2.2), ((68.2, 119.5, 93.5), 3), ((69, 126.9, 80.3), 3.2), ((75.9, 110.6, 83.6), 3.4), ((62.6, 125.2, 96.6), 3), ((63.3, 136.9, 95.6), 3)]


def seat_faces(pipes):
    """A flat stone face behind every seat, and nothing standing before it."""
    for joint in pipes.joints:
        for r, into, before in footing(joint):
            hit = next((n for n, p in enumerate(into) if full(p) and 'pipe' not in G[p]), None)
            if r > 1 and (hit is None or hit > 3):
                continue
            for p in into[:hit if hit is not None else 3]:
                if p not in pipes:
                    wall(p, 'seat bedded')
            if all(full(p) and p not in pipes for p in before) and full(tuple(2 * before[-1][i] - before[-2][i] for i in range(3))):
                continue                           # a side wall, not a loose stone
            for p in before:
                if p not in pipes and full(p):
                    del G[p]
                    log['cleared before a seat'] += 1


def lay_pipes(pipes):
    """The steel goes, the pipes are laid; what the steel leaves in a wall is walled up. Gives the cells the steel was in."""
    global full
    old = {p for p, v in G.items() if 'steel' in v}
    for p in [p for p, v in G.items() if 'copper_band' in v]:
        if any(max(abs(p[i] + .5 - c[i]) for i in range(3)) < r for c, r in OLD_FITTINGS):
            del G[p]
            old.add(p)
            log['old fittings off'] += 1
    for p in old:
        G.pop(p, None)
    for p, v in pipes.items():
        if full(p) and all(full(add(p, d)) for d in SIX):
            log['pipe cells inside a wall'] += 1
        else:
            G[p] = v
    for c in [(75, y, 83) for y in range(96, 112)] + [(68, y, 81) for y in range(123, 126)] + [(63, y, 96) for y in range(119, 144)] \
            + [(67, y, 92) for y in range(114, 120)] + [(60, 105, z) for z in range(115, 135)]:   # nothing inside a straight pipe
        if full(c):
            del G[c]
            old.discard(c)
            log['out of a pipe'] += 1
    for p in old:   # the breach round the elbow, the ledge over x 68, the notch the lowest pipe ran in: solid wall again
        x, y, z = p
        if p not in pipes and G.get(p) is None and ((71 <= x <= 75 and 118 <= y <= 130 and 79 <= z <= 87) or (y >= 127 and 64 <= x <= 72 and 76 <= z <= 85)
                                                    or (z <= 106 and 90 <= y <= 99 and 62 <= x <= 78) or (z <= 100 and 104 <= y <= 112 and x <= 68)):
            wall(p, 'breach closed')
    seat_faces(pipes)
    for _ in range(40):
        put = {}
        for p in old:
            if p in G or p in pipes:
                continue
            nb = [G[q] for q in (add(p, d) for d in SIX) if stone(q)]
            if len(nb) >= 4 or (len(nb) == 3 and any(stone(add(p, d)) and stone((p[0] - d[0], p[1] - d[1], p[2] - d[2])) for d in SIX)):
                put[p] = collections.Counter(nb).most_common(1)[0][0]
        G.update(put)
        log['walled up'] += len(put)
        if not put:
            break
    any_full = full
    full = lambda p: any_full(p) and 'pipe' not in G[p]          # from here on a pipe is not a block to build on
    seat_faces(pipes)
    clean(8)
    clean(8)
    return old


# --- 3 bowls ---

WEST_BOWL = [(53, 81), (54, 81), (55, 81), (55, 82), (55, 83), (55, 84), (52, 85), (53, 85), (54, 85), (55, 85)]                  # y 111
EAST_BOWL = [(67, 81), (68, 81), (69, 81), (67, 82), (70, 82)]                                                                  # y 113, and round
EAST_BOWL_PIPE = [(67, 83), (68, 83), (69, 83), (70, 83), (70, 84), (70, 85), (70, 86)]                                         # the pipe's foot
EAST_BOWL_SEAT = [(67, 84), (68, 84), (69, 84), (69, 85), (69, 86)]             # the pipe's own cells on that side stand in the water
EAST_BOWL_ENDS = [(66, 84), (69, 87)]                                           # stone where that ring of water stops


def bowls(pipes):
    """The lower geyser's bowl a step lower, with a ring of water; the basin under the pipe."""
    for x in range(51, 58):
        for z in range(79, 87):
            if G.get((x, 112, z)) and not G.get((x, 113, z)):
                del G[x, 112, z]
    for x, z in WEST_BOWL:
        G[x, 111, z] = 'minecraft:water'
    for x in (52, 53, 54):
        for z in (82, 83, 84):
            G[x, 111, z] = L + 'sky_smooth'
    for x, z in EAST_BOWL:
        G[x, 113, z] = 'minecraft:water'
        G[x, 112, z] = L + 'sky_smooth'
    for x, z in EAST_BOWL:
        for a, b in FLAT:
            q = (x + a, 113, z + b)
            if q[::2] not in EAST_BOWL and not full(q) and q not in pipes:
                G[q] = L + 'sky_smooth'
                log['rim closed'] += 1


# --- 4 fittings ---

def nearest(q, ok, r=3):
    c0 = [int(v // 1) for v in q]
    return min((c for c in ((c0[0] + i, c0[1] + h, c0[2] + j) for i in range(-r, r + 1) for j in range(-r, r + 1) for h in range(-2, 3)) if ok(c)),
               key=lambda c: (c[0] + .5 - q[0]) ** 2 + (c[2] + .5 - q[2]) ** 2 + (c[1] - q[1]) ** 2, default=None)


def free(c):
    below = (c[0], c[1] - 1, c[2])
    return G.get(c) is None and G.get((c[0], c[1] + 1, c[2])) is None and full(below)


def fittings():
    for (x, y, z), plant, shape in (((62.2, 112.8, 103.8), 'blue', 'low'), ((70.8, 113.1, 89), 'blue', 'round'), ((72.1, 113, 88.1), 'pink', 'tall'),
                                    ((69, 113, 112.2), 'pink', 'round'), ((85, 139.2, 99.3), 'dream', 'tall'), ((86, 139.1, 98.7), 'blue', 'tall')):
        k = .7 / .85                                # these were chosen on the 85% trial
        c = nearest((x * k, 100 + (y - 100) * k, 20 + (z - 20) * k), free)
        if c:
            G[c] = f'{L}pot_{shape}[plant={plant}]'
            log['pots'] += 1
    for q in ((51, 115, 91), (51, 116, 92), (52, 116, 92), (52, 115, 90), (52, 116, 93), (53, 116, 94), (61, 115, 74), (64, 115, 74)):
        if not full(q):                             # level heads over the gates, and the arch's corners
            G[q] = L + 'sky_smooth'
    gates = set()
    for o, turn in GATES:
        n, (dx, dz) = (4, (1, 0)) if turn == 0 else (3, (-1, -1))
        for part in range(4 * n):
            if turn == 0 and part in (12, 15):      # the arch's corners stay wall
                continue
            q = (o[0] + dx * (part % n), o[1] + part // n, o[2] + dz * (part % n))
            assert not full(q), (q, G.get(q))
            gates.add(q)
            G[q] = f'{L}copper_gate[gate=shut,part={part},turn={turn}]'
    for y in range(112, 116):
        for q in ((60, y, 74), (65, y, 74), (50, y, 91), (54, y, 95)):
            assert full(q), ('a way past a gate', q, G.get(q))
    for q in ((62, 116, 74), (63, 116, 74), (51, 116, 92), (52, 116, 93), (53, 116, 94), (61, 115, 74), (64, 115, 74)):
        assert full(q), ('over a gate', q)
    for q in ((78, 120, 99.5), (94.5, 120, 101.5), (75, 120, 128), (79.5, 120, 121)):      # a lamp each side of both gates, inside
        c = nearest(near70(*q), lambda c: G.get(c) is None and sum(full((c[0] + a, c[1], c[2] + b)) for a, b in FLAT) == 1
                    and not full((c[0], c[1] - 1, c[2])) and c not in gates)
        if c:
            d = next(d for d in FLAT if full((c[0] + d[0], c[1], c[2] + d[1])))
            G[c] = f'{L}capsule_lamp[facing={SIDE[-d[0], -d[1]]}]'
            log['lamps'] += 1
    G[63, 111, 88] = L + 'floor_button'             # one cell of floor_button(), kept free of plants
    for x, y, z in gates:                           # the copper sill under each gate
        q = (x, y - 1, z)
        if q in gates or not full(q):
            continue
        G[q] = L + 'sky_copper_band'
        for a, b in FLAT:
            r = (x + a, y - 1, z + b)
            if full(r) and not full((r[0], y, r[2])) and (r[0], y, r[2]) not in gates:
                G[r] = L + 'sky_copper_band'


# --- 5 floor ---

def round_the_pipes(pipes, old):
    for p, v in pipes.items():                      # nothing may sit where a pipe shows
        if G.get(p) != v and any(not full(add(p, d)) for d in SIX):
            G[p] = v
            log['pipe back'] += 1
    for _ in range(3):                              # a lone stone beside a pipe
        for p in [p for p in G if full(p) and sum(full(add(p, d)) for d in SIX) <= 2
                  and any((p[0] + a, p[1] + b, p[2] + c) in pipes for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1))]:
            del G[p]
            log['lone by a pipe'] += 1
    hollow = {(75, y, 83) for y in range(80, 130)} | {(68, y, 85) for y in range(113, 130)} | {(63, y, 93) for y in range(111, 113)} \
        | {(67, y, 92) for y in range(113, 121)}
    for x in range(58, 74):                         # the floor under and behind the pipes: no holes to fall into
        for z in range(78, 98):
            for y in range(104, 113):
                q = (x, y, z)
                if G.get(q) is None and q not in pipes and q not in hollow and (y <= 110 or (66 <= x < 73 and 82 <= z < 89)):
                    G[q] = L + ('sky_paving' if y in (110, 112) else 'sky_smooth')
                    log['floor closed'] += 1
    for p in old:                                   # the north pipe stands clear on its plinth
        if 95 <= p[1] <= 111 and 73 < p[0] < 81 and 79 < p[2] < 87 and p not in pipes and G.pop(p, None):
            log['clear of the north pipe'] += 1
    seat_faces(pipes)


# --- 6 plants ---

def plants():
    ground = [p for p, v in G.items() if p[1] >= 107 and v in (L + 'teal_moss', L + 'sky_paving', L + 'sky_smooth')
              and G.get(add(p, (0, 1, 0))) is None and G.get(add(p, (0, 2, 0))) is None]
    keep = {(g[0] + i, g[2] + j) for g in GEYSERS for i in range(-3, 4) for j in range(-3, 4)}
    for p in ground:
        if (p[0], p[2]) not in keep and 'moss' in G[p] and random.random() < .16:
            G[add(p, (0, 1, 0))] = 'mcslime:ember_teal_tuft' if random.random() < .8 else 'mcslime:ss_blue_tuft'
            log['tufts'] += 1
    face = collections.defaultdict(list)
    for p in list(G):
        if p[1] < 112 or not full(p) or 'pipe' in G[p]:
            continue
        for d in FLAT:
            q = (p[0] + d[0], p[1], p[2] + d[1])
            if G.get(q) is None and not full(add(p, (0, 1, 0))):
                face[q].append(d)
    done = []
    for q in random.sample(sorted(face), len(face)):
        if len(done) >= 16 or any(abs(q[0] - r[0]) + abs(q[1] - r[1]) / 2 + abs(q[2] - r[2]) < 9 for r in done):
            continue
        d = face[q][0]
        on, along = SIDE[-d[0], -d[1]], (abs(d[1]), abs(d[0]))
        tops = [(q[0] + along[0] * s, q[1], q[2] + along[1] * s) for s in (-2, -1, 0, 1, 2)]
        if not all(c in face and d in face[c] for c in tops):
            continue
        for c, n in zip(tops, (2, 4, random.randint(5, 7), 4, 3)):
            for h in range(n):
                e = (c[0], c[1] - h, c[2])
                if G.get(e) is not None or not full((e[0] - d[0], e[1], e[2] - d[1])):
                    break
                G[e] = 'minecraft:vine[' + ','.join(f'{s}={"true" if s == on else "false"}' for s in ('east', 'north', 'south', 'up', 'west')) + ']'
                log['vines'] += 1
        done.append(q)


# --- 7 balcony ---

BALCONY_RIM = [(x, 89) for x in range(65, 70)] + [(65, 90), (69, 90), (70, 90)] + [(64, z) for z in range(90, 95)]


def balcony():
    for x in range(64, 72):
        for z in range(89, 96):
            p, b = (x, 122, z), (x, 121, z)
            if 'copper_band' in G.get(p, ''):
                del G[p]
            if (x, z) in BALCONY_RIM:
                assert G.get(p) is None and full(b), (p, G.get(p), G.get(b))
                G[p] = L + 'sky_copper_band_slab[type=bottom]'
                G[b] = L + 'sky_copper_band'
            elif G.get(p) is None and full(b) and 'pipe' not in G[b]:
                G[b] = L + 'sky_paving'
    band = {p for p, v in G.items() if v == L + 'sky_copper_band'}       # one or two pink blocks alone in a stone wall: stone
    while band:
        todo, run = [band.pop()], []
        while todo:
            p = todo.pop()
            run.append(p)
            for q in [(p[0] + a, p[1] + b, p[2] + c) for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1)]:
                if q in band:
                    band.remove(q)
                    todo.append(q)
        if len(run) < 4:
            for p in run:
                wall(p, 'lone copper')


FOUNTAIN_SOUND = (55, 111, 83)          # unseen, in the water beside the lower geyser (docs/collab/mechanism_sounds/MECHANISM_SOUNDS.md)
BALCONY_ROUNDS = [((65, 90), 'west', [(65, 90), (64, 90), (65, 89), (64, 89)]),     # the round's middle; its cells by part
                  ((69, 90), 'north', [(69, 90), (69, 89), (70, 90), (70, 89)])]


def round_the_balcony():
    """The two corners of the rim were steps of one block: a quarter round 2 x 2 each (user 2026-12-23), so the rim is one curve."""
    for _, facing, cells in BALCONY_ROUNDS:
        for part, (x, z) in enumerate(cells):
            for y, old, new in ((121, 'sky_copper_band', 'sky_copper_band_wide_round_corner'),
                                (122, 'sky_copper_band_slab[type=bottom]', 'sky_copper_band_wide_round_corner_slab')):
                was = G.get((x, y, z))
                assert was == L + old if part < 3 else was is None or 'vine' in was, ('round corner', (x, y, z), was)
                G[x, y, z] = f'{L}{new}[facing={facing},part={part}]'
        x, z = cells[3]                                    # ivy hung on the corner that is round now
        for y in range(120, 100, -1):
            if 'vine' not in G.get((x, y, z), ''):
                break
            del G[x, y, z]


def doorways():
    """The round top corners of both doorways, one in every layer of the wall, and the stone legs the slanted one stands on"""
    for q in ((61, 115, 73), (61, 116, 73), (62, 116, 73)):    # half an arch is all that would fit in this layer: open up to the lintel instead
        assert full(q), q
        del G[q]
    for x, y, z, turn in ((61, 115, 74, 0), (61, 115, 75, 0), (64, 115, 74, 4), (64, 115, 75, 4), (53, 115, 94, 3), (51, 115, 92, 7)):
        assert full((x, y, z)) if turn % 2 == 0 else G.get((x, y, z)) is None, ('arch corner', (x, y, z), G.get((x, y, z)))
        G[x, y, z] = f'{L}sky_arch_corner[turn={turn}]'
    for x, z, facing in ((50, 92, 'east'), (54, 94, 'west')):  # SR2's stone frame goes down to the floor (user 2026-12-23); the arch reaches y 114 itself
        assert full((x, 111, z)) and G.get((x, 114, z)) is None, ('leg', x, z)
        for y in (112, 113):
            assert G.get((x, y, z)) is None, ('leg', (x, y, z), G.get((x, y, z)))
            G[x, y, z] = f'{L}sky_arch_post[facing={facing},right=false]'
    for q in ((54, 115, 94), (51, 115, 91)):                   # two stones hung over the legs and hid the round arch
        assert full(q), q
        del G[q]


def held_vines():
    """A vine keeps only the sides it can hang on: whole stone there, or the same side of the vine above. The game drops the others at the first update."""
    ways = {'east': (1, 0, 0), 'west': (-1, 0, 0), 'north': (0, 0, -1), 'south': (0, 0, 1), 'up': (0, 1, 0)}
    stone = lambda q: full(q) and not any(w in G[q] for w in ('pipe', 'corner', 'leaves', 'copper_gate', 'button', 'water'))
    for p in sorted((p for p, v in G.items() if ':vine' in v), key=lambda p: -p[1]):       # from the top down
        above = G.get((p[0], p[1] + 1, p[2]), '')
        on = [w for w in ways if f'{w}=true' in G[p]]
        keep = [w for w in on if stone(tuple(a + b for a, b in zip(p, ways[w]))) or (w != 'up' and ':vine' in above and f'{w}=true' in above)]
        if keep != on:
            log['vine sides off'] += len(on) - len(keep)
            if keep:
                G[p] = 'minecraft:vine[' + ','.join(f'{w}={"true" if w in keep else "false"}' for w in ('east', 'north', 'south', 'up', 'west')) + ']'
            else:
                del G[p]


def geysers():
    for x, y, z in GEYSERS:
        for i in range(9):
            q = (x + i % 3 - 1, y, z + i // 3 - 1)
            assert G.get(q) is None, ('in the way of a geyser', q, G.get(q))
            assert full((q[0], y - 1, q[2])), ('no floor under a geyser', q)
            G[q] = f'{L}geyser_small[cell={i},patina=true]'


def floor_button():
    """SR2's round button beside the bowl, turned as there: 4 x 4 on the floor and 2 x 2 over it (LabyrinthFloorButtonBlock). Only plants make way for it."""
    ox, oy, oz = FLOOR_BUTTON
    for part in range(20):
        x, z = (1 + part % 2, 1 + (part - 16) // 2) if part >= 16 else (part % 4, part // 4)
        q = (ox + 3 - z, oy + part // 16, oz + x)                           # facing=east: a quarter turn clockwise from north
        was = G.get(q)
        assert was is None or any(w in was for w in ('tuft', 'grass', 'floor_button')), ('in the way of the button', q, was)
        assert part >= 16 or full((q[0], oy - 1, q[2])), ('no floor under the button', q)
        G[q] = f'{L}floor_button[facing=east,part={part},press=up]'
        log['cells cleared for the button'] += was is not None


def check(pipes):
    for joint in pipes.joints:                      # the 3 x 3 behind every seat is stone
        for r, into, _ in footing(joint):
            assert r >= 2 or full(into[0]), ('open behind a seat', joint, into[0])
    for o, out, lean in pipes.supports:             # stone behind both arms of every support
        c = np.cross(out, lean)
        for i in (-2, 2):
            p = tuple(int(v) for v in np.array(o) - 2 * np.array(lean) + i * c)
            assert full(p), ('support in the air', o, p)
    outside = [p for p in G if any(not 0 <= p[i] - ORIGIN[i] < SIZE[i] for i in range(3))]
    assert not outside, ('outside the box', outside[:5])


def fruit_trees():
    """SR2's two treePolaricherry03: balls of leaves 2.2 and 2 blocks wide, straight out of the wall, their middles at (67.4, 97.3, 72.9) and (63.5, 135, 76.3)"""
    for trunk, low, foot in (((67, 97, 72), (67, 96, 71), (67, 96, 72)), ((63, 134, 76), (62, 134, 76), (63, 134, 76))):
        ball = [add(low, (a, b, c)) for a in (0, 1) for b in (0, 1) for c in (0, 1)]
        fruit_tree('polaricherry', trunk, 'z', [p for p in ball if p != trunk], [foot] if 'dream_soil' in G.get(foot, '') else [])


def main():
    args = [a for a in sys.argv[1:] if not a.startswith('--')]
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if a.startswith('--'))
    if len(args) != 1:
        sys.exit(__doc__)
    random.seed(7)
    _, P, k, pal, _ = check_building.load(args[0])
    G.update({tuple(p): pal[i] for p, i in zip((P + np.array(ORIGIN)).tolist(), k.tolist())})
    pipes = pipe_lines()
    clean_shell()
    old = lay_pipes(pipes)
    bowls(pipes)
    fittings()
    round_the_pipes(pipes, old)
    plants()
    balcony()
    geysers()
    for q in ((53, 115, 94), (51, 115, 92)):        # the slanted gate leaves these two to the wall (LabyrinthCopperGateBlock.has)
        del G[q]
    round_the_balcony()
    doorways()
    held_vines()
    for p in [p for p, v in G.items() if 'cut_copper_slab' in v]:        # SR2's fruit trees grow out of the wall, with no pot round their foot
        del G[p]
    fruit_trees()
    floor_button()
    for x, z in EAST_BOWL_PIPE:                     # still water round the pipe's foot too: left open, the bowl would run out into it
        assert G.get((x, 113, z)) is None, (x, z, G.get((x, 113, z)))
        G[x, 113, z] = 'minecraft:water'
    for x, z in EAST_BOWL_SEAT:                     # the water comes up to the pipe, with no gap of air round it (it does not run into it)
        assert 'pipe_med_wall_seat[' in G[x, 113, z], (x, z, G[x, 113, z])
        G[x, 113, z] = G[x, 113, z].replace(']', ',waterlogged=true]')
    for x, z in EAST_BOWL_ENDS:
        assert G.get((x, 113, z)) is None and full((x, 112, z)), (x, z)
        G[x, 113, z] = L + 'sky_smooth'
    assert G[FOUNTAIN_SOUND] == 'minecraft:water'
    G[FOUNTAIN_SOUND] = L + 'sound[sound=labyrinth_fountain,waterlogged=true]'
    check(pipes)
    print(dict(log), dict(pipes.count))
    cells = {tuple(p[i] - ORIGIN[i] for i in range(3)): v for p, v in G.items()}
    mechs = {p for p, v in cells.items() if any(w in v for w in ('geyser', 'copper_gate', 'floor_button'))}
    empty = np.zeros(SIZE, np.int8)
    sr2_building.write_structure(empty, opt.get('out', OUT), {p: v for p, v in cells.items() if p not in mechs}, True)
    if 'with-mechs' in opt:
        sr2_building.write_structure(empty, opt['with-mechs'], cells, True)
    print(f'{len(cells) - len(mechs)} blocks, {len(mechs)} cells of mechanisms left out')


if __name__ == '__main__':
    main()
