"""Tower B at 70%, from sr2_building.py's raw shell to sr2_bld/tower_b.nbt, the way tower_a_70.py does Tower A.

SR2's pipes and wall rings are left out of the raw shell (build_opts in tower_b_mechs.json) and laid here with their own
blocks. The moon ring is the 70% one, four cells (LabyrinthMoonRingBlock, part 0 to 3). The Shadow door is the 4 x 4 one
(style=vault_small): only its doorway is laid here, the door itself is LabyrinthLayout's (--door puts it in too, for photos only).

Run from the root of the repo: python -I scripts/sr2/tower_b_70.py <raw .nbt> [--out=<.nbt>] [--door=false|true (open)]
                               python -I scripts/sr2/tower_b_70.py <a finished tower_b.nbt> --trees=only     (its two cypresses, nothing else)
                               python -I scripts/sr2/tower_b_70.py <a finished tower_b.nbt> --fruit=only     (the fruit trees of the room, nothing else)
"""
import sys, os, random, collections
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
import sr2_building, check_building
import mod_trees
import tower_a_70 as kit
from tower_a_70 import G, log, add, wall, L, FLAT, SIX
from pipe_lines import Laid, footing

RAW, ORIGIN, SIZE = (-26, 65, 46), (-26, 52, 46), (80, 102, 67)      # the raw shell has no pipes, so it starts higher
OUT = 'src/main/resources/data/mcslime/structure/sr2_bld/tower_b.nbt'

def pipe_lines():
    s = Laid()
    # 1, x 13: out of the south wall and down, the way SR2's west pipe goes
    s.seat((13, 96, 98), '+z')
    s.straight((13, 96, 99), (13, 96, 105), (102,))
    s.piece('elbow', (13, 94, 108), '+y', '-z')
    s.straight((13, 54, 108), (13, 93, 108), (73, 92))
    s.piece('end_cap', (13, 53, 108), '-y')
    # 2, x 20: the east pipe, out higher up and down; behind the wall it goes on, turns up and into the ceiling
    s.seat((20, 109, 99), '+z')
    s.straight((20, 109, 100), (20, 109, 102))
    s.piece('elbow', (20, 107, 105), '+y', '-z')
    s.straight((20, 63, 105), (20, 106, 105), (84, 105))
    s.piece('end_cap', (20, 62, 105), '-y')
    s.seat((20, 109, 93), '-z')
    s.piece('elbow', (20, 109, 92), '-z', '+y')
    s.straight((20, 112, 90), (20, 112, 90), axis=1)
    s.seat((20, 113, 90), '-y')
    # 3, x 17: straight up through the room
    s.seat((17, 108, 88), '+y')
    s.straight((17, 109, 88), (17, 112, 88))
    s.seat((17, 113, 88), '-y')
    # 4, x 23: the one beside it. SR2's is bent, but the room is 7 cells high here and the bend with its two seats needs 9
    s.seat((23, 107, 82), '+y')
    s.straight((23, 108, 82), (23, 112, 82))
    s.seat((23, 113, 82), '-y')
    # 5: the grate the water runs out of
    s.seat((19, 112, 85), '+x')
    s.straight((20, 112, 85), (20, 112, 85), axis=0)
    s.piece('round_grate', (21, 112, 85), '+x')
    return s


def trims():
    """SR2's metal trim is a brown band: where it shows at a side it is the light copper one, as on Tower A, and stone behind.
    Only the windows' frames (SR2's labyrinthWindowPlatform01) stay steel."""
    for (x, y, z), v in list(G.items()):
        if 'steel' in v and not ((109 <= y <= 113 and x <= 14) or 121 <= y <= 127):
            shows = any(G.get((x + a, y, z + b)) is None for a, b in FLAT)
            G[x, y, z] = L + ('sky_copper_band' if shows else 'sky_smooth')
            log['trim' if shows else 'trim in a wall'] += 1


def runs(cells):
    """the cells of one height that touch, corners too"""
    left = set(cells)
    while left:
        todo = [left.pop()]
        run = set(todo)
        while todo:
            x, y, z = todo.pop()
            near = {(x + a, y, z + b) for a in (-1, 0, 1) for b in (-1, 0, 1)} & left
            left -= near
            run |= near
            todo += near
        yield run


def tidy():
    """No odd copper blocks and no short sticks on a wall (user: 「方塊不要用太雜凸一塊之類的都不太好」)."""
    copper = {p for p, v in G.items() if v == L + 'sky_copper_band'}
    under = {p for p in copper if add(p, (0, 1, 0)) in copper}                       # a band is one block high
    short = {p for run in runs(copper - under) if len(run) < 10 for p in run}
    for p in under | short:
        G[p] = L + 'sky_smooth'
        log['odd copper'] += 1
    heights = collections.Counter(p[1] for p in copper - under - short)
    for reach in (1, 2):                           # stone with nothing over or under it, up to 2 high and a few cells long
        # (on the round tower only: the treads of the winding stairs east of it hang free too)
        thin = {p for p in G if kit.stone(p) and add(p, (0, reach, 0)) not in G and add(p, (0, -1, 0)) not in G and all(add(p, (0, n, 0)) in G for n in range(reach))}
        for run in runs(thin):
            if len(run) <= 8 and all(np.hypot(x + .5 - 16, z + .5 - 80) < 23 for x, _, z in run) and any(kit.stone((x + a, y, z + b)) for x, y, z in run for a, b in FLAT):
                for p in run:
                    for n in range(reach):
                        del G[add(p, (0, n, 0))]
                        log['sticks off'] += 1
    for y in [y for y, n in heights.items() if n >= 30 and (y < 105 or y > 112)]:     # SR2's bands go all the way round
        for (x, h, z) in [p for p in G if p[1] == y and kit.stone(p)]:
            if 15.5 <= np.hypot(x + .5 - 16, z + .5 - 80) <= 22 and any('vine' in (G.get((x + a, y, z + b)) or 'vine') for a, b in FLAT):    # ivy may hang before it
                G[x, y, z] = L + 'sky_copper_band'
                log[f'band y {y}'] += 1


# SR2's puddles on the pipe room's floor (middle, reach), a cell deep here: only where the floor is open and holds the water.
# Level with the floor beside them (y 107): a cell lower nobody could step out of them again
PUDDLES = [((24.2, 73), 9.2), ((27.6, 84), 5), ((24, 89.2), 7)]


def puddles():
    y = 106
    for h in (106, 107):                           # a hole a cell wide in the wall beside the water
        G[18, h, 65] = L + 'sky_smooth'
    for x in (30, 31):                             # a crossing: at 70% the round platform is 2 cells up from the floor
        for z in (79, 80, 81):
            assert G.get((x, 106, z)) is None and kit.full((29, 106, z)) and kit.full((32, 106, z))
            G[x, 106, z] = L + 'sky_paving'
    wet = {(x, z) for x in range(14, 34) for z in range(63, 98) if any(np.hypot(x + .5 - c[0], z + .5 - c[1]) < r for c, r in PUDDLES)
           and kit.stone((x, y - 1, z)) and G.get((x, y, z)) is None}
    while True:
        dry = {(x, z) for x, z in wet if any((x + a, z + b) not in wet and not kit.full((x + a, y, z + b)) for a, b in FLAT)}
        if not dry:
            break
        wet -= dry
    for x, z in wet:
        G[x, y, z] = 'minecraft:water'
    log['water'] += len(wet)


def lay_pipes(pipes):
    hidden = {p for p, v in pipes.items() if 'wall_seat' not in v and kit.full(p) and all(kit.full(add(p, d)) for d in SIX)}
    log['pipe cells inside a wall'] += len(hidden)
    G.update({p: v for p, v in pipes.items() if p not in hidden})
    kit.seat_faces(pipes)
    any_full = kit.full
    kit.full = lambda p: any_full(p) and 'pipe' not in G[p]          # from here on a pipe is not a block to build on
    kit.seat_faces(pipes)
    for _ in range(3):
        kit.clean(8)


# --- the top room (its floor is y 127) ---

ROOM = (7.5, 80.3)
RINGS = [((9, 132, 85), 'north', False), ((7, 132, 74), 'south', False), ((4, 132, 84), 'south', True), ((12, 132, 76), 'north', True)]
RING_CELLS = {False: [(0, 0, 0), (-1, 1, 0), (1, 1, 0), (-1, -1, 0), (1, -1, 0), (0, 1, 0), (0, -1, 0)],        # LabyrinthWallGearRingBlock:
              True: [(0, 0, 0), (-1, 1, -1), (1, 1, 1), (-1, -1, -1), (1, -1, 1), (0, 1, 0), (0, -1, 0)]}       # right, up, back
MOON_AT = (7, 128, 80)                                                                                           # facing east: right is +z
MOON = [(0, 0), (0, 3), (-1, 2), (1, 2)]                                                                         # LabyrinthMoonRingBlock.OFFSETS
TREES = [('mint_mango', 6, 85), ('polaricherry', 4, 77), ('pogofruit', 12, 84), ('prickle_pear', 13, 80), ('cuberry', 10, 75)]
CROWNS = {                                          # two stand close to the wall, which cut a corner of the crown off from the rest: there the leaves are in one piece
    'mint_mango': [(x, y, z) for y in (130, 131) for x, z in ((5, 84), (6, 84), (7, 84), (6, 85), (7, 85))],
    'pogofruit': [(x, y, z) for y in (130, 131) for x, z in ((11, 83), (12, 83), (11, 84), (12, 84), (11, 85))]}

BUSHES = [(1, 79), (1, 80), (2, 81), (6, 75), (7, 74), (8, 74), (9, 86), (10, 85), (13, 77), (13, 82), (13, 83)]

def ring_room(at, way, slanted):
    """(cells that stay free for a gear ring, cells that are stone behind it)"""
    sign = 1 if way == 'north' else -1              # as in top_room: right is east for north, back is south
    if not slanted:
        return [add(at, (a, u, 0)) for a in (-1, 0, 1) for u in (-1, 0, 1)], [add(at, (a, u, sign)) for a in (-1, 0, 1) for u in (-1, 0, 1)]
    # the ring runs along (1, 1) in x, z; its back is toward (sign, -sign)
    ring = [(t, t) for t in (-1, 0, 1)]
    corners = [(sign, 0), (0, -sign)]
    behind = [(t + sign, t - sign) for t in (-1, 0, 1)]
    return tuple([add(at, (a, u, b)) for a, b in cells for u in (-1, 0, 1)] for cells in (ring + corners, behind))


def top_room():
    fruit = [t[0] for t in TREES]
    for p, v in list(G.items()):                   # the converter's trees and pots, and what stood for the moon ring: laid again below
        near = np.hypot(p[0] + .5 - ROOM[0], p[2] + .5 - ROOM[1])
        bush = 'cobalt_leaves' in v and near < 8 and 128 <= p[1] <= 134        # SR2's bushes stand low, under the rings
        if any(f + '_l' in v for f in fruit) or ('dream_soil' in v or 'cut_copper_slab' in v) or (near < 2.6 and 128 <= p[1] <= 133) or bush:
            del G[p]
    for x in range(-2, 18):                        # one level floor from wall to wall
        for z in range(70, 91):
            if np.hypot(x + .5 - ROOM[0], z + .5 - ROOM[1]) < 7.5 and not kit.full((x, 129, z)):
                if kit.full((x, 128, z)):
                    del G[x, 128, z]
                    log['room floor levelled'] += 1
                G[x, 127, z] = L + 'teal_moss'
    for (x, y, z), way, slanted in RINGS:
        sign = 1 if way == 'north' else -1         # right is east for north, back is south
        for part, (r, u, b) in enumerate(RING_CELLS[slanted]):
            q = (x + r * sign, y + u, z + b * sign)
            G[q] = f'{L}wall_gear_ring[diagonal={str(slanted).lower()},facing={way},part={part}]'
        free, back = ring_room((x, y, z), way, slanted)
        for q in free:                              # a slanted ring stands across the corners of the wall: they would cover its stone rim
            if q in G and 'gear_ring' not in G[q]:
                log['cut free of a ring'] += 1
                del G[q]
        for q in back:
            wall(q, 'behind a ring') if not kit.full(q) else None
    for part, (r, u) in enumerate(MOON):
        G[add(MOON_AT, (0, u, r))] = f'{L}moon_ring[facing=east,part={part}]'
    for x, z in BUSHES:
        for q in ((x, 128, z), (x, 129, z)) if (x + z) % 2 else ((x, 128, z),):
            if q not in G:
                G[q] = L + 'cobalt_leaves[distance=1,persistent=true,waterlogged=false]'
    fruit_trees()


def fruit_trees():
    for kind, x, z in TREES:
        G[x, 128, z] = 'mcslime:dream_soil'
        for a, b in FLAT:
            if not kit.full((x + a, 128, z + b)):
                G[x + a, 128, z + b] = L + 'sky_copper_band_slab[type=bottom,waterlogged=false]'
        if kind in CROWNS:
            kit.fruit_tree(kind, (x, 129, z), 'y', CROWNS[kind])
            continue
        G[x, 129, z] = f'mcslime:{kind}_log[axis=y]'
        crown = [(x, 130, z)] + [(x + a, 130, z + b) for a in (-1, 0, 1) for b in (-1, 0, 1) if (a, b) != (0, 0)] + [(x + a, 131, z + b) for a, b in FLAT] + [(x, 131, z)]
        for q in crown:
            if q not in G:
                G[q] = f'mcslime:{kind}_leaves[distance=1,persistent=true,waterlogged=false]'


DOOR_AT = (4, 94, 65)                               # the door's lower left cell, seen from the south; it runs along x
DOOR = {part: (DOOR_AT[0] + (part - 1) % 4, DOOR_AT[1] + 3 - (part - 1) // 4, DOOR_AT[2]) for part in range(1, 17)}

PLATFORM = ((5.5, 59.5), 4.5)                      # the round platform the door opens onto: SR2's MidCourtyard/labyrinthPlatform01 (1), y 90.8..93.8

def door_platform():
    """Three blocks high, its top level with the doorway's floor, a copper band round the edge (SR2's labyTrim_ring01_a)."""
    (cx, cz), reach = PLATFORM
    disc = {(x, z) for x in range(-1, 13) for z in range(53, 66) if np.hypot(x + .5 - cx, z + .5 - cz) < reach}
    for x, z in disc:
        rim = any((x + a, z + b) not in disc and not kit.full((x + a, 93, z + b)) for a, b in FLAT)
        for y in (91, 92, 93):
            if not kit.full((x, y, z)) or (y == 93 and z < 64 and G.get((x, 94, z)) is None):
                G[x, y, z] = L + ('sky_smooth' if y < 93 else 'sky_copper_band' if rim else 'sky_paving')
                log['platform'] += 1


def shadow_doorway():
    """SR2's Shadow door stands askew in the round wall; here it stands straight, so the hole is cut 4 x 4 through the wall: open
    in front of it and behind, a pier at each side up to the wall, and the arch's two corners in the door's own top corner cells."""
    x0, y0, z = DOOR_AT
    for y in range(y0, y0 + 4):
        for x in range(x0, x0 + 4):
            for q in ((x, y, z - 2), (x, y, z - 1), (x, y, z), (x, y, z + 1)):
                if q in G:
                    del G[q]
                    log['doorway'] += 1
        for x in (x0 - 1, x0 + 4):
            wall((x, y, z), 'door pier')
    for x in range(x0, x0 + 4):                    # moss up to a stone sill, no wall's foot left in the floor
        for dz in (-2, -1, 0, 1):
            if kit.stone((x, y0 - 1, z + dz)):
                G[x, y0 - 1, z + dz] = L + ('sky_smooth' if dz == 0 else 'teal_moss')
        G[x, y0 - 1, z] = L + 'sky_smooth'
    for part, turn in ((1, 0), (4, 4)):
        G[DOOR[part]] = f'{L}sky_arch_corner[turn={turn}]'


def beside_tower_a():
    """Where the two towers meet, the cells are Tower A's."""
    _, P, _, _, _ = check_building.load(kit.OUT)
    for p in {tuple(q) for q in (P + np.array(kit.ORIGIN)).tolist()} & set(G):
        del G[p]
        log["tower A's"] += 1


def check(pipes):
    for joint in pipes.joints:                      # the 3 x 3 behind every seat is stone
        for r, into, _ in footing(joint):
            assert r >= 2 or kit.full(into[0]), ('open behind a seat', joint, into[0])
    lost = [p for p, v in pipes.items() if 'wall_seat' in v and G.get(p) != v]
    assert not lost, ('part of a seat is gone', lost)
    for (x, y, z), way, slanted in RINGS:
        assert sum('wall_gear_ring' in G.get((x + a, y + b, z + c), '') for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1)) == 7
        free, back = ring_room((x, y, z), way, slanted)
        assert not [q for q in free if q in G and 'gear_ring' not in G[q]], ('a ring stuck in the wall', (x, y, z))
        assert all(kit.full(q) for q in back), ('open behind a ring', (x, y, z))
    moon = {add(MOON_AT, (0, u, r)): f'{L}moon_ring[facing=east,part={part}]' for part, (r, u) in enumerate(MOON)}
    assert {p: v for p, v in G.items() if 'moon_ring' in v} == moon
    # its stone base stands 0.6 out of its own cell, the ring is 3.5 wide and 3.9 high, and one walks through it: all that stays open
    room = {add(MOON_AT, (a, 0, b)) for a in (-1, 0, 1) for b in (-1, 0, 1)} | {add(MOON_AT, (a, u, b)) for a in (-1, 0, 1) for u in range(4) for b in range(-2, 3) if a == 0 or abs(b) < 2}
    assert not [p for p in room - set(moon) if p in G], ('in the moon ring', [(p, G[p]) for p in room - set(moon) if p in G])
    assert all(kit.full(add(MOON_AT, (a, -1, b))) for a in (-1, 0, 1) for b in (-1, 0, 1)), 'no floor under the moon ring'
    x0, y0, z0 = DOOR_AT                            # the door fills its doorway: no way past it, and free to walk on both sides
    assert all(DOOR[p] not in G for p in range(1, 17) if p not in (1, 4)), 'something in the doorway'
    for x in range(x0, x0 + 4):
        assert kit.full((x, y0 + 4, z0)), ('open over the door', x)
        for z in range(z0 - 9, z0 + 3):
            assert kit.full((x, y0 - 1, z)) and (z == z0 or not any(G.get((x, y, z)) for y in range(y0, y0 + 4))), ('before the door', x, z)
    for y in range(y0, y0 + 4):
        assert kit.full((x0 - 1, y, z0)) and kit.full((x0 + 4, y, z0)), ('a way past the door', y)
    for q, v in G.items():                          # still water: nothing open at its sides or under it
        if v.endswith(':water'):
            assert all(G.get(add(q, d)) for d in SIX if d[1] < 1), ('water runs out', q)
    outside = [p for p in G if any(not 0 <= p[i] - ORIGIN[i] < SIZE[i] for i in range(3))]
    assert not outside, ('outside the box', outside[:5])


def lift_chains():
    """Nothing hangs into the way: a chain or lamp keeps two blocks free over the floor under it (one bumps into them)."""
    floor = lambda x, y, z: L in G.get((x, y, z), '') and 'chain' not in G[x, y, z]
    for x, y, z in sorted(p for p, v in G.items() if 'iron_chain' in v or ':lantern' in v):
        if floor(x, y - 1, z) or floor(x, y - 2, z):
            v = G.pop((x, y, z))
            if ':lantern' in v and 'iron_chain' in G.get((x, y + 1, z), ''):
                G[x, y + 1, z] = v
            log['chains lifted'] += 1


# FieldsTree01: the old one's cells (from, to), foot, height, width
CYPRESSES = (((40, 103, 81), (48, 118, 89), (44, 103, 85), 14, 4.7), ((36, 103, 74), (38, 111, 76), (37, 104, 75), 6, 2.4))


def trees():
    """the mod's own cypresses (mod_trees.py) where SR2 has its two"""
    _, P, _, _, _ = check_building.load(kit.OUT)
    keep, crowns = set(map(tuple, (P + np.array(kit.ORIGIN)).tolist())), set()                 # Tower A stands beside the tall one
    for lo, hi, foot, high, wide in CYPRESSES:
        for p in [p for p, v in G.items() if ('cypress_l' in v or 'cypress_tree' in v) and all(a <= b <= c for a, b, c in zip(lo, p, hi))]:
            del G[p]
        stood = mod_trees.plant(G, 'cypress', foot, high, wide=wide, keep=keep, trees=crowns)
        assert stood, foot
        log['cypresses'] += 1
        print('cypress', foot, 'stands at', stood['foot'], len(stood['leaves']), 'leaves')


def main():
    args = [a for a in sys.argv[1:] if not a.startswith('--')]
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if a.startswith('--'))
    if len(args) != 1:
        sys.exit(__doc__)
    random.seed(7)
    if 'only' in (opt.get('trees'), opt.get('fruit')):
        _, P, k, pal, _ = check_building.load(args[0])
        G.update({tuple(p): pal[i] for p, i in zip((P + np.array(ORIGIN)).tolist(), k.tolist())})
        trees() if opt.get('trees') == 'only' else fruit_trees()
        sr2_building.write_structure(np.zeros(SIZE, np.int8), opt.get('out', OUT), {tuple(p[i] - ORIGIN[i] for i in range(3)): v for p, v in G.items()}, True)
        return
    _, P, k, pal, _ = check_building.load(args[0])
    G.update({tuple(p): pal[i] for p, i in zip((P + np.array(RAW)).tolist(), k.tolist())})
    trims()
    kit.clean_shell()
    pipes = pipe_lines()
    lay_pipes(pipes)
    tidy()
    puddles()
    top_room()
    G[6, 128, 74] = L + 'cobalt_leaves[distance=1,persistent=true,waterlogged=false]'      # holes one could fall into and not leave
    for h in (107, 108):
        G[21, h, 83] = L + 'sky_smooth'
    door_platform()
    shadow_doorway()
    beside_tower_a()
    lift_chains()
    full = lambda p: any(w in G.get(p, '') for w in ('sky_', 'cream_brick', 'andesite', 'teal_moss'))
    for p in [p for p, v in G.items() if v in (L + 'sky_smooth', L + 'sky_copper_band') and np.hypot(p[0] + .5 - 16, p[2] + .5 - 80) < 23 and sum(full(add(p, d)) for d in SIX) < 2]:
        v = G.pop(p)                                # a block by itself, held by one side only; the band goes on behind it
        for q in (add(p, (i, 0, j)) for i, j in FLAT):
            if 'copper' in v and full(q):
                G[q] = v
        log['lone blocks'] += 1
    trees()
    kit.held_vines()
    check(pipes)
    if 'door' in opt:
        G.update({DOOR[p]: f'mcslime:shadow_sundial_door[axis=x,open={opt["door"]},part={p},style=vault_small]' for p in DOOR if p not in (1, 4)})
    print(dict(log), dict(pipes.count))
    cells = {tuple(p[i] - ORIGIN[i] for i in range(3)): v for p, v in G.items()}
    sr2_building.write_structure(np.zeros(SIZE, np.int8), opt.get('out', OUT), cells, True)
    print(len(cells), 'blocks')


if __name__ == '__main__':
    main()
