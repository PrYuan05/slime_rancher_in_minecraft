"""The mod's own trees (TreeShapes: the ones that grow in the four zones) for the labyrinth's buildings, one way for every building script.

    import mod_trees
    wood, leaves = mod_trees.tree('cypress', (x, y, z), high=8)             # cells -> block states, nothing placed yet
    stood = mod_trees.plant(G, 'ball', (x, y, z), high=11, wide=8.8, keep=KEEP, trees=TREES)

G is the building, {(x, y, z): 'mod:block[state]'}. The foot is the cell of the trunk's lowest piece, on the ground. Sizes are in blocks, SR2's metres
times 0.7. plant() moves the tree up to two blocks when it can't stand where it should, and gives None (and touches nothing) when it finds no place:
every root has a full block under it, no wood goes into anything, no leaf into a cell of keep (roads, mechanisms, beams, geysers), and
the crown stays two blocks (one, where there is no other way) from the crowns in trees, so that each tree is seen by itself.
base is how many blocks the crown's underside is above the foot, for the round trees (ball, dream): without it, as on SR2's tree of that height. A ball
of 6 blocks or more stands on SR2's own trunk, whose roots spread over about 0.4 of the tree's height and need full blocks under them; where there is no room for
them, shape='redwood_tree/spire_1' is a trunk 1 block wide.

Leaves on walls and floors stay cubes in the labyrinth; a tree's leaves carry the state crown (TreeLeavesBlock.CROWN), which gives them their blades:
flame on a cypress, round on the others. A cypress and a ball go from blue at the foot to green at the top like SR2's: their leaves are all
rf_cypress_leaves with the state tone, 1 to 8 (CypressLeavesBlock.TONE), worked out here from each tree's own lowest and highest leaf.
A building whose trees have the mod's trunks already only needs mod_trees.mark(G) before it is saved.

Every trunk is one of the mod's own, never the game's logs. To see that a building keeps to it:
    python scripts/sr2/mod_trees.py check [file.nbt ...]                    # every structure file, if none is named; exit code 1: a tree on a trunk of the game's
    assert not [w for w in mod_trees.game_wood(G) if w[0] == 'trunk']       # in a building script, before it is saved

    kind        SR2's tree            the mod's                                              high
    cypress     FieldsTree01 to 03    rf_cypress_tree, a straight cone as high as asked       5 to 24
    ball        labyTree01a, b, c     rf_cypress_tree/laby_1 (from 10.5) and laby_2, redwood_tree under 6     4 to 18
    dream       labyTree01a, blue     aurora_pine_tree/laby_3, the dream's one great tree   16 to 26
    stilt       overgrownTree         ss_umbrella_tree                                       about 10
    mangrove    overgrownTree, great  ss_mangrove_tree                                       14 to 19
    pine        icetree               crimson_spruce_tree or redwood_tree, aurora leaves     11 to 19   (the mod has no ice tree)
    charwood    magmaTree             ev_charwood_tree                                       10 to 14
    palm        magmaPalmTree         magma_palm_tree                                        4 to 8
    redwood     -                     redwood_tree                                           7 to 19
SR2's greenhouse trees (labyTerrariumTree, a curled stem under one plate of a leaf) have nothing like them in the mod: they need a model of their own.
"""
import collections
import math
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
DATA = os.path.join(HERE, '../../src/main/java/com/pryuan/mcslime/world/terrain/TreeShapesData.java')
FACES = {'north': (1, 0, 0, 1), 'east': (0, -1, 1, 0), 'south': (-1, 0, 0, -1), 'west': (0, 1, -1, 0)}
STATE = '[distance=1,persistent=true,waterlogged=false]'
TEAL, BLUE, PINK, VIOLET = ('mcslime:' + n + '_leaves' for n in ('rf_cypress', 'starlight_blue', 'starlight_pink', 'starlight_violet'))
COBALT = 'mcslime:labyrinth_cobalt_leaves'
DREAM = 'mcslime:dream_canopy'
AURORA, SPRUCE, REDWOOD, CHAR = 'mcslime:aurora_pine_leaves', 'mcslime:crimson_spruce_leaves', 'mcslime:pb_spire_leaves', 'mcslime:ember_red_shrub'
CROWNS = {'mcslime:' + n for n in ('starlight_pink_leaves', 'starlight_blue_leaves', 'starlight_violet_leaves', 'rf_cypress_leaves', 'rf_bonsai_leaves', 'ember_cypress_leaves',
                                   'ember_red_shrub', 'crimson_spruce_leaves', 'pb_spire_leaves', 'pb_frost_shrub', 'aurora_pine_leaves', 'labyrinth_cobalt_leaves', 'dream_canopy')}     # the leaf blocks that have the state crown
GAME_WOOD = re.compile(r'minecraft:(?:\w+_(?:log|wood|hyphae)|(?:stripped_)?(?:mushroom|crimson|warped)_stem)(?![a-z_])')
CUBE_LOGS = re.compile(r'mcslime:(?!(?:stripped_)?(?:cuberry|pogofruit|prickle_pear|polaricherry|mint_mango|pomegranite|phase_lemon)_)\w+_(?:log|wood)(?![a-z_])')    # a fruit tree's log has the shape of a trunk
OLD_WORLDS = {'ss_labyrinth_rift', 'ev_labyrinth_gate'}     # new worlds have the _v2 of these two (StoryStructureBuilder)
Shape = collections.namedtuple('Shape', 'wood leaves first tip high crown fill')     # crown: its balls; fill: where nothing is seen but nobody can go
#        kind: (the shapes it may take, its leaves)
KINDS = {'cypress': (['rf_cypress_tree/straight_1', 'rf_cypress_tree/straight_2'], TEAL),
         'ball': (['rf_cypress_tree/laby_1', 'rf_cypress_tree/laby_2', 'redwood_tree/round_2'], TEAL),
         'dream': (['aurora_pine_tree/laby_3'], DREAM),
         'stilt': (['ss_umbrella_tree/umbrella_1', 'ss_umbrella_tree/umbrella_2', 'ss_umbrella_tree/umbrella_3'], BLUE),
         'mangrove': (['ss_mangrove_tree/mangrove_1', 'ss_mangrove_tree/mangrove_2', 'ss_mangrove_tree/mangrove_3'], BLUE),
         'pine': (['crimson_spruce_tree/spruce_1', 'crimson_spruce_tree/spruce_2', 'redwood_tree/spire_1', 'redwood_tree/spire_2'], AURORA),
         'charwood': (['ev_charwood_tree/ash_1', 'ev_charwood_tree/ash_2'], CHAR),
         'palm': (['magma_palm_tree/palm_3', 'magma_palm_tree/palm_4', 'magma_palm_tree/dwarf_1'], None),
         'redwood': (['redwood_tree/spire_1', 'redwood_tree/spire_2', 'redwood_tree/round_1', 'redwood_tree/round_2'], REDWOOD)}


def _read():
    text = open(DATA, encoding='utf-8').read()
    cells = lambda row: [tuple(int(v) for v in c.split()[:3]) for c in row.split(';') if c]
    out, count = {}, collections.Counter()
    for row in re.findall(r'\{((?:\s*"[^"]*"\s*,?)+)\}', re.sub(r'"\s*\+\s*"', '', text[text.index('ROWS'):])):
        part = re.findall(r'"([^"]*)"', row)
        kind, wood, leaves, crown, fill = part[0].split('/')[0], cells(part[1]), cells(part[2]), [], []
        if len(part) > 4:                                   # a great tree: its crown is written as balls of leaves
            crown, fill = [tuple(map(float, c.split())) for c in part[6].split(';')], cells(part[5])
            for x, y, z, a, b, d, *low in crown:
                leaves += [(i, h, k) for i in range(math.floor(x - a), math.floor(x + a) + 1) for h in range(math.floor(y - b), math.floor(y + b) + 1)
                           for k in range(math.floor(z - d), math.floor(z + d) + 1)
                           if abs((i - x) / a) ** 2.2 + abs((h + .5 - y) / b) ** 2.4 + abs((k - z) / d) ** 2.2 < 1 and (not low or h + .5 > low[0])]
        real = [c for c in wood if c[1] > -90]
        out[part[0]] = Shape(wood, sorted(set(leaves) - set(real)), count[kind], tuple(map(float, part[3].split())), max(c[1] for c in real + leaves) + 1, crown, [c for c in fill if c[1] >= 0])
        count[kind] += len(wood)
    return out


SHAPES = _read()
# SR2's colours on the way from the lowest to the highest leaf, measured in the Prisma Garden: 1 is the bluest, 8 the greenest
TONE_AT = (0, .05, .15, .25, .35, .45, .55, .65, .75, .85, .95, 1)
TONES = {'cypress': (3, 3, 3.1, 3.6, 4.4, 5.3, 6.0, 6.6, 7.1, 7.5, 7.9, 8), 'ball': (1, 1, 1.2, 1.6, 2.2, 3.0, 3.9, 4.9, 5.9, 6.7, 7.2, 7.4)}


def tone(kind, t):
    """which of the eight colours a leaf has, t of the way up its tree (0 to 1)"""
    i = next(i for i in range(1, len(TONE_AT)) if t <= TONE_AT[i])
    a, b = TONES[kind][i - 1:i + 1]
    return round(a + (b - a) * (t - TONE_AT[i - 1]) / (TONE_AT[i] - TONE_AT[i - 1]))


def _states(kind, crown):
    """the block states of a tree's leaves, {cell: block}"""
    if not crown:
        return {}
    low, high = min(c[1] for c in crown), max(c[1] for c in crown) + 1
    out = {}
    for c, block in crown.items():
        if block not in CROWNS:
            out[c] = block + STATE
            continue
        colour = f',tone={tone(kind, (c[1] + .5 - low) / (high - low))}' if block == TEAL and kind in TONES else ''
        out[c] = f'{block}[crown={"flame" if kind == "cypress" else "round"}{colour}]'
    return out


def mark(G):
    """gives the leaves of the mod's trees that stand in G already the state crown: those where the tree's shape has them, and the rest of the
    crown they are part of. Leaves on a wall or on the ground stay blocks, unless the crown closes around them; how many"""
    own = set()
    for c, v in G.items():
        m = re.match(r'mcslime:(\w+_tree)\[(?:facing=(\w+),)?part=(\d+)', v)
        for name, s in SHAPES.items() if m else ():
            i = int(m[3]) - s.first
            if name.split('/')[0] == m[1] and 0 <= i < len(s.wood) and s.wood[i][1] > -90:
                turn, w = FACES[m[2] or 'north'], s.wood[i]
                foot = c[0] - turn[0] * w[0] - turn[1] * w[2], c[1] - w[1], c[2] - turn[2] * w[0] - turn[3] * w[2]
                own.update((foot[0] + turn[0] * a + turn[1] * d, foot[1] + b, foot[2] + turn[2] * a + turn[3] * d) for a, b, d in s.leaves)
    own = {c for c in own if G.get(c, '').split('[')[0] in CROWNS}
    low = min((c[1] for c in own), default=0)

    def hedge(c):                                           # lower than any leaf of the trees, and leaves all the way down to the ground
        x, y, z = c
        while y < low and G.get((x, y, z), '').split('[')[0] in CROWNS:
            y -= 1
        return c[1] < low and (x, y, z) in G and '_tree[' not in G[x, y, z] and solid(G[x, y, z])

    own |= {n for c in own for n in _near(c) if G.get(n, '').split('[')[0] in CROWNS and not hedge(n)}
    side = lambda c: [(c[0] + a, c[1] + b, c[2] + d) for a, b, d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))]
    leans = lambda c: any(n in G and G[n].split('[')[0] not in CROWNS and '_tree[' not in G[n] and solid(G[n]) for n in side(c))
    last = own
    for _ in range(10):                                     # a crown wider than the tree's own; a hedge under it is not part of it
        last = {n for c in last for n in side(c) if n not in own and G.get(n, '').split('[')[0] in CROWNS and not hedge(n) and (not leans(n) or sum(m in own for m in side(n)) > 2)}
        own |= last
    for c in own:
        if 'crown=' not in G[c]:
            G[c] = G[c].split('[')[0] + '[crown=round]'
    return len(own)


def game_wood(G, which=None):
    """the game's own logs, wood and stems in G, piece by piece -> [(what, lowest cell, block, how many)]; what: 'trunk' (it touches leaves: a tree
    must stand on the mod's own trunk, see plant), 'mushroom' (it touches a mushroom's cap) or 'timber' (posts, beams, stalls).
    which: a pattern for other blocks to look at than the game's wood"""
    wood = {c for c, v in G.items() if (which or GAME_WOOD).match(v)}
    out = []
    while wood:
        piece = [wood.pop()]
        for c in piece:
            more = [n for n in _near(c) if n in wood]
            wood.difference_update(more)
            piece += more
        round_it = [G[n].split('[')[0] for c in piece for n in _near(c) if n in G]
        what = 'trunk' if any(v.endswith('_leaves') for v in round_it) else 'mushroom' if any(v.endswith('mushroom_block') for v in round_it) else 'timber'
        foot = min(piece, key=lambda c: (c[1], c))
        out.append((what, foot, G[foot].split('[')[0], len(piece)))
    return sorted(out)


def check(paths=()):
    """looks through structure files (all of them, if none is named) for trees on the game's own trunks -> how many, 0 is right. Trees whose
    trunk is still a pile of the mod's log cubes are listed too, for whoever swaps them (plant); they are no fault"""
    sys.path.insert(0, HERE)
    import check_building
    data = os.path.join(HERE, '../../src/%s/resources/data/mcslime/structure')
    paths = paths or sorted(os.path.join(d, f) for part in ('main', 'generated') for d, _, fs in os.walk(data % part) for f in fs if f.endswith('.nbt'))
    bad = 0
    for path in paths:
        root = check_building.read_nbt(path)
        names = [p.get('Name') or p.get('id') for p in root.get('palette') or root['palettes'][0]]
        if not any(GAME_WOOD.match(n) or CUBE_LOGS.match(n) for n in names):
            continue
        blocks = root['blocks']
        cells = zip(blocks[0].tolist(), blocks[1].tolist()) if isinstance(blocks, tuple) else ((b['pos'], b['state']) for b in blocks)
        name = os.path.basename(path)[:-4]
        G = {tuple(int(v) for v in c): names[i] for c, i in cells}
        cubes = [w for w in game_wood(G, CUBE_LOGS) if w[0] == 'trunk']
        if cubes and name not in OLD_WORLDS:
            print('todo', name, len(cubes), 'on log cubes of the mod:', ', '.join(sorted({w[2] for w in cubes})), 'at', *(w[1] for w in cubes[:4]), '...' if len(cubes) > 4 else '')
        for what, foot, block, many in game_wood(G):
            fault = what == 'trunk' and name not in OLD_WORLDS
            bad += fault
            print('BAD ' if fault else 'ok  ', name, what, block, 'x', many, 'at', foot, '(kept as it was for old worlds)' if what == 'trunk' and not fault else '')
    print(len(paths), 'files,', bad, "trees on the game's own trunks")
    return bad


def _pick(kind, high):
    names = KINDS[kind][0]
    if kind == 'cypress':
        return names[high >= 12]                            # both straight
    if kind == 'ball':
        return names[0] if high >= 10.5 else names[1] if high >= 6 else names[2]
    return min(names, key=lambda n: abs(SHAPES[n].high - high))


# the layers of a cypress: how many blocks, and which
DISCS = {n: [(a, b) for a in range(-4, 5) for b in range(-4, 5) if a * a + b * b <= q] for n, q in ((1, 0), (5, 1), (9, 2), (13, 4), (21, 5), (25, 8), (29, 9), (37, 10))}
DISCS[3] = [(-1, 0), (0, 0), (1, 0)]


def tree(kind, foot, high, facing='north', wide=None, leaves=None, shape=None, base=None):
    """({cell: wood}, {cell: leaves}) of a tree. wide: how wide SR2's crown is (the blades stick out of ours by half a block); leaves: another leaf block; shape: a shape of TreeShapes, if not the one that suits;
    base: how many blocks the underside of a round crown is above the foot"""
    if kind not in KINDS:
        raise ValueError(f'the mod has no tree like {kind}; it has {", ".join(KINDS)}')
    name = shape or _pick(kind, high)
    s, turn, leaf = SHAPES[name], FACES[facing], leaves or KINDS[kind][1]
    at = lambda c: (foot[0] + turn[0] * c[0] + turn[1] * c[2], foot[1] + c[1], foot[2] + turn[2] * c[0] + turn[3] * c[2])
    wood = {at(c): f'mcslime:{name.split("/")[0]}[facing={facing},part={s.first + i}]' for i, c in enumerate(s.wood) if c[1] > -90}
    unseen = next((i for i, c in enumerate(s.wood) if c[1] == -99), None)
    wood.update({at(c): f'mcslime:{name.split("/")[0]}[facing={facing},part={s.first + unseen}]' for c in s.fill if unseen is not None and '/laby_' in name})
    crown = {}
    if kind == 'cypress':                                   # SR2's flame, straight over a straight trunk: widest a quarter of the way up, then to a point
        low = max(1, min(len(s.wood), round(high * .19)))
        r, at_y = max(.8, (wide or 1.4 + high * .2) / 2 - .12), (0, .12, .28, .5, .7, .86, 1)
        for h in range(low, high):
            t = (h - low + .5) / (high - low)
            i = next(i for i in range(6) if t <= at_y[i + 1])
            f = (.66, .9, 1, .84, .6, .36, .1)
            want = r * (f[i] + (f[i + 1] - f[i]) * (t - at_y[i]) / (at_y[i + 1] - at_y[i]))
            many = min(DISCS, key=lambda n: abs(math.sqrt(n / math.pi) - want)) if h < high - 1 else 1     # a layer as wide as a disc of that many blocks
            for a, b in DISCS[many]:
                crown[at((b, h, a) if many == 3 and h % 2 else (a, h, b))] = leaf
    elif '/laby_' in name:                                  # SR2's crown, made as high and as wide as asked over the same trunk
        low, top = min(c[6] for c in s.crown), max(c[1] + c[4] for c in s.crown)
        up = (high - (base or low * high / top)) / (top - low)
        out = (wide or high * .75) / max(max(c[k] + c[k + 3] for c in s.crown) - min(c[k] - c[k + 3] for c in s.crown) for k in (0, 2))
        balls = [(c[0] * out, high - (top - c[1]) * up, c[2] * out, c[3] * out, c[4] * up, c[5] * out) for c in s.crown]
        for x, y, z, a, b, d in balls:
            for i in range(math.floor(x - a), math.ceil(x + a) + 1):
                for k in range(math.floor(z - d), math.ceil(z + d) + 1):
                    for h in range(round(high - (top - low) * up), high):
                        if abs((i - x) / a) ** 2.2 + abs((h + .5 - y) / b) ** 2.4 + abs((k - z) / d) ** 2.2 < 1:
                            crown[at((i, h, k))] = leaf
        for c in _single(crown, wood):
            del crown[c]
    elif kind == 'ball':
        end = max(c[1] for c in s.wood)
        tip = at((s.tip[0], end, s.tip[2]))
        r, bottom = (wide or high * .75) / 2 - .1, foot[1] + (base if base else end if end < 4 and high > end + 2 else end - 1)
        up = foot[1] + high - bottom
        mid = bottom + .36 * up
        for i in range(math.floor(tip[0] - r) - 1, math.ceil(tip[0] + r) + 2):
            for k in range(math.floor(tip[2] - r) - 1, math.ceil(tip[2] + r) + 2):
                for h in range(bottom, foot[1] + high):
                    v = (h + .5 - mid) / (.64 * up if h + .5 > mid else .5 * up)
                    if ((i - tip[0]) ** 2 + (k - tip[2]) ** 2) / r ** 2 + v * v < 1:
                        crown[i, h, k] = leaf
        for c in _single(crown, wood):
            del crown[c]
    else:
        crown = {at(c): leaf for c in s.leaves}
    return wood, _states(kind, {c: v for c, v in crown.items() if c not in wood})


def _single(crown, wood):
    """the leaves that stick out sideways all by themselves: the blades leave a bare patch on them"""
    beside = lambda c, d: (c[0] + d[0], c[1] + d[1], c[2] + d[2]) in crown or (c[0] + d[0], c[1] + d[1], c[2] + d[2]) in wood
    on = {c: [d[1] for d in ((1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1), (0, 1, 0), (0, -1, 0)) if beside(c, d)] for c in crown}
    return [c for c, d in on.items() if d == [0]]


def _near(c, r=1):
    return [(c[0] + a, c[1] + b, c[2] + d) for a in range(-r, r + 1) for b in range(-r, r + 1) for d in range(-r, r + 1) if a or b or d]


def solid(state):
    """whether a trunk can stand on it: a full block, as far as its name tells"""
    return state is not None and not re.search(r'leaves|_tree\[|_slab|_stairs|_wall|fence|water|ring|button|ivy|vine|grass\[|flower|carpet|lantern|chain|pane|bars|lining|pillar_round', state)


def plant(G, kind, foot, high, facing=None, wide=None, leaves=None, shape=None, keep=(), trees=None, stands=solid, free=lambda state: False, least=.6, base=None):
    """the tree in G, as near its place as it can stand -> {'kind', 'foot', 'facing', 'wood', 'leaves'}, or None.
    trees: cells of the crowns that stand already (added to); stands(state): may a trunk stand on it; free(state): what the tree may take the place of;
    least: how much of its crown has to find room"""
    trees = trees if trees is not None else set()
    ways = [facing] if facing else list(FACES)
    room = lambda c: c not in keep and (c not in G or free(G[c]))
    best = None
    steps = sorted(((a, b, c) for a in range(-2, 3) for b in (0, -1, 1) for c in range(-2, 3)), key=lambda d: d[0] ** 2 + d[2] ** 2 + 2.5 * abs(d[1]))
    for gap, (dx, dy, dz) in [(g, d) for g in (2, 1) for d in steps]:
        if best and gap == 1:
            break
        at = foot[0] + dx, foot[1] + dy, foot[2] + dz
        if not stands(G.get((at[0], at[1] - 1, at[2]))) or not room(at):
            continue
        for way in ways:
            wood, crown = tree(kind, at, high, way, wide, leaves, shape, base)
            if not all(room(c) for c in wood) or not all(stands(G.get((c[0], c[1] - 1, c[2]))) for c in wood if c[1] <= at[1]):
                continue
            own = {c for c in crown if room(c) and not any(n in trees for n in _near(c, gap))}
            # only what still hangs together with the trunk
            reach, held = [n for c in wood for n in _near(c) if n in own], set()
            while reach:
                c = reach.pop()
                if c not in held:
                    held.add(c)
                    reach += [n for n in _near(c) if n in own and n not in held]
            if kind == 'cypress':                          # whole all round: what has not its like on the other side of the trunk goes, and no layer may be missing
                a, b = at[0], at[2]
                while True:
                    lone = {c for c in held if (2 * a - c[0], c[1], 2 * b - c[2]) not in held}
                    if not lone:
                        break
                    held -= lone
                up = [h for h in range(at[1], at[1] + high) if (a, h, b) not in wood]
                if any((a, h, b) not in held for h in up):
                    continue
            part = len(held) / max(1, len(crown))
            beside = sum(any(n in G and n not in trees and 'leaves' in G[n] for n in _near(c)) for c in held) / max(1, len(held))       # better not grown into a bush
            score = part - .04 * math.hypot(dx, dz) - .03 * abs(dy) - .3 * beside
            if part >= (least if crown else 0) and (best is None or score > best[0] + .01):
                best = score, at, way, wood, {c: crown[c] for c in held}
        if best and best[0] > .95:
            break
    if best is None:
        return None
    _, at, way, wood, crown = best
    crown = _states(kind, {c: v.split('[')[0] for c, v in crown.items()})          # the colours go by the leaves that found room
    G.update(wood)
    G.update(crown)
    trees.update(crown)
    return {'kind': kind, 'foot': at, 'facing': way, 'wood': wood, 'leaves': crown}


if __name__ == '__main__':
    if sys.argv[1:2] == ['check']:
        sys.exit(1 if check(sys.argv[2:]) else 0)
    # an oak's trunk under leaves of the mod is found, a giant mushroom and a post are not taken for trees
    for top, what in (('mcslime:starlight_blue_leaves[crown=round]', 'trunk'), ('minecraft:red_mushroom_block', 'mushroom'), ('minecraft:glass', 'timber')):
        post = {**{(0, y, 0): 'minecraft:oak_log[axis=y]' for y in range(4)}, (0, 4, 0): top}
        assert game_wood(post) == [(what, (0, 0, 0), 'minecraft:oak_log', 4)], what
    assert not game_wood({(0, 0, 0): 'mcslime:rf_cypress_log[axis=y]', (1, 0, 0): 'minecraft:pumpkin_stem[age=7]', (2, 0, 0): 'minecraft:mangrove_roots'})
    # every kind on a floor of its own: whole, on the ground, its crown on its trunk
    for kind, highs in {'cypress': (5, 6, 8, 11, 15, 22), 'ball': (4, 5, 6, 8, 10, 11, 12, 14, 15, 16, 18), 'dream': (22,), 'stilt': (10,), 'mangrove': (15, 19), 'pine': (12, 19), 'charwood': (10, 14), 'palm': (4, 8), 'redwood': (7, 17)}.items():
        for high in highs:
            G = {(x, y, z): 'minecraft:stone' for x in range(-12, 13) for z in range(-12, 13) for y in range(-5, 0)}
            floor = dict(G)
            t = plant(G, kind, (0, 0, 0), high, free=lambda s: kind == 'mangrove' and s == 'minecraft:stone', stands=lambda s: kind == 'mangrove' or solid(s))
            assert t, (kind, high)
            assert all(re.match(r'mcslime:\w+_tree\[', v) for v in t['wood'].values()) and not game_wood(G), (kind, high)
            tall = max(c[1] for c in (*t['wood'], *t['leaves'])) + 1
            assert kind not in ('cypress', 'ball', 'dream') or tall == high, (kind, high, tall)
            tones = [int(v.split('tone=')[1][:-1]) for _, v in sorted((c[1], v) for c, v in t['leaves'].items() if 'tone=' in v)]
            assert tones == sorted(tones) and bool(tones) == (kind in TONES), (kind, high, tones)
            assert KINDS[kind][1] not in CROWNS or all('crown=' in v for v in t['leaves'].values()), (kind, high)
            assert kind not in ('ball', 'dream') or not _single(t['leaves'], t['wood']), (kind, high)
            bare = {c: v.split('[')[0] if 'crown=' in v else v for c, v in G.items()}
            assert kind in TONES or KINDS[kind][1] not in CROWNS or mark(bare) == len(t['leaves']) and bare == G, (kind, high)
            if kind in ('ball', 'dream'):                   # its crown's underside where it is asked for, roots on the ground, and no way in
                for base in (round(high * .3), round(high * .45)):
                    wood, crown = tree(kind, (0, 0, 0), high, base=base)
                    assert min(c[1] for c in crown) in (base, base + 1) and max(c[1] for c in crown) + 1 == high, (kind, high, base, min(c[1] for c in crown))
            print(kind, high, '->', tall, 'high', max(c[0] for c in (*t['wood'], *t['leaves'])) - min(c[0] for c in (*t['wood'], *t['leaves'])) + 1, 'wide', len(t['wood']), 'wood', len(t['leaves']), 'leaves')
