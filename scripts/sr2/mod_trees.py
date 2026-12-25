"""The mod's own trees (TreeShapes: the ones that grow in the four zones) for the labyrinth's buildings, one way for every building script.

    import mod_trees
    wood, leaves = mod_trees.tree('cypress', (x, y, z), high=8)             # cells -> block states, nothing placed yet
    stood = mod_trees.plant(G, 'ball', (x, y, z), high=11, wide=8.8, keep=KEEP, trees=TREES)

G is the building, {(x, y, z): 'mod:block[state]'}. The foot is the cell of the trunk's lowest piece, on the ground. Sizes are in blocks, SR2's metres
times 0.7. plant() moves the tree up to two blocks when it can't stand where it should, and gives None (and touches nothing) when it finds no place:
every root has a full block under it, no wood goes into anything, no leaf into a cell of keep (roads, mechanisms, beams, geysers), and
the crown stays two blocks (one, where there is no other way) from the crowns in trees, so that each tree is seen by itself.

    kind        SR2's tree            the mod's                                              high
    cypress     FieldsTree01 to 03    rf_cypress_tree, a straight cone as high as asked       5 to 24
    ball        labyTree01a, b, c     redwood_tree's brown trunk, a round crown, blue below  5 to 18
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

HERE = os.path.dirname(os.path.abspath(__file__))
DATA = os.path.join(HERE, '../../src/main/java/com/pryuan/mcslime/world/terrain/TreeShapesData.java')
FACES = {'north': (1, 0, 0, 1), 'east': (0, -1, 1, 0), 'south': (-1, 0, 0, -1), 'west': (0, 1, -1, 0)}
STATE = '[distance=1,persistent=true,waterlogged=false]'
TEAL, BLUE, PINK, VIOLET = ('mcslime:' + n + '_leaves' for n in ('rf_cypress', 'starlight_blue', 'starlight_pink', 'starlight_violet'))
AURORA, SPRUCE, REDWOOD, CHAR = 'mcslime:aurora_pine_leaves', 'mcslime:crimson_spruce_leaves', 'mcslime:pb_spire_leaves', 'mcslime:ember_red_shrub'
Shape = collections.namedtuple('Shape', 'wood leaves first tip high')
#        kind: (the shapes it may take, its leaves)
KINDS = {'cypress': (['rf_cypress_tree/cypress_1', 'rf_cypress_tree/cypress_2', 'rf_cypress_tree/cypress_3'], TEAL),
         'ball': (['redwood_tree/spire_1', 'redwood_tree/round_1', 'redwood_tree/round_2'], (TEAL, BLUE)),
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
        kind, wood, leaves = part[0].split('/')[0], cells(part[1]), cells(part[2])
        if len(part) > 4:                                   # a great tree: its crown is written as balls of leaves
            for c in part[6].split(';'):
                x, y, z, a, b, d = map(float, c.split())
                leaves += [(i, h, k) for i in range(math.floor(x - a), math.floor(x + a) + 1) for h in range(math.floor(y - b), math.floor(y + b) + 1)
                           for k in range(math.floor(z - d), math.floor(z + d) + 1)
                           if abs((i - x) / a) ** 2.2 + abs((h + .5 - y) / b) ** 2.4 + abs((k - z) / d) ** 2.2 < 1]
        real = [c for c in wood if c[1] > -90]
        out[part[0]] = Shape(wood, sorted(set(leaves) - set(real)), count[kind], tuple(map(float, part[3].split())), max(c[1] for c in real + leaves) + 1)
        count[kind] += len(wood)
    return out


SHAPES = _read()


def _pick(kind, high):
    names = KINDS[kind][0]
    if kind == 'cypress':
        return names[1] if high >= 10 else names[0] if high >= 8 else names[2]
    if kind == 'ball':
        return names[0] if high >= 10 else names[1] if high >= 7 else names[2]
    return min(names, key=lambda n: abs(SHAPES[n].high - high))


def tree(kind, foot, high, facing='north', wide=None, leaves=None, shape=None):
    """({cell: wood}, {cell: leaves}) of a tree. wide: how wide SR2's crown is (the blades stick out of ours by half a block); leaves: another leaf block, or (upper, lower); shape: a shape of TreeShapes, if not the one that suits"""
    if kind not in KINDS:
        raise ValueError(f'the mod has no tree like {kind}; it has {", ".join(KINDS)}')
    name = shape or _pick(kind, high)
    s, turn, colour = SHAPES[name], FACES[facing], leaves or KINDS[kind][1]
    upper, lower = colour if isinstance(colour, tuple) else (colour, colour)
    at = lambda c: (foot[0] + turn[0] * c[0] + turn[1] * c[2], foot[1] + c[1], foot[2] + turn[2] * c[0] + turn[3] * c[2])
    wood = {at(c): f'mcslime:{name.split("/")[0]}[facing={facing},part={s.first + i}]' for i, c in enumerate(s.wood) if c[1] > -90}
    crown = {}
    if kind == 'cypress':                                   # SR2's flame, straight over the trunk (the wild one leans): widest low down, then to a point
        low, r = min(2, high - 4), max(.8, (wide or 1.4 + high * .2) / 2 - .35)
        for h in range(low, high):
            t = (h - low + .5) / (high - low)
            wide_here = r * (.72 + 1.1 * t if t < .25 else 1 - .85 * ((t - .25) / .75) ** 1.35)
            cross = 1 if high < 13 or t < .75 else 0                        # a crown thinner than a cross comes apart, if it is not a tall one's tip
            corner = ((1, 1), (-1, 1), (-1, -1), (1, -1))[(h * 3 + foot[0] + foot[2]) % 4] if cross and h < high - 1 else (0, 0)      # no plain columns
            for a in range(-4, 5):
                for b in range(-4, 5):
                    if math.hypot(a, b) <= max(wide_here + .25, cross if h < high - 1 else 0) or (a, b) in ((0, 1), corner):
                        crown[at((a, h, b))] = upper
    elif kind == 'ball':
        end = max(c[1] for c in s.wood)
        tip = at((s.tip[0], end, s.tip[2]))
        r, bottom = (wide or high * .75) / 2 - .1, foot[1] + (end if end < 4 and high > end + 2 else end - 1)
        up = foot[1] + high - bottom
        mid = bottom + .36 * up
        for i in range(math.floor(tip[0] - r) - 1, math.ceil(tip[0] + r) + 2):
            for k in range(math.floor(tip[2] - r) - 1, math.ceil(tip[2] + r) + 2):
                for h in range(bottom, foot[1] + high):
                    v = (h + .5 - mid) / (.64 * up if h + .5 > mid else .5 * up)
                    if ((i - tip[0]) ** 2 + (k - tip[2]) ** 2) / r ** 2 + v * v < 1:
                        crown[i, h, k] = upper if h + .5 > mid + .08 * up * math.sin(i * .9 + k * .7) else lower
    else:
        crown = {at(c): upper for c in s.leaves}
    return wood, {c: v + STATE for c, v in crown.items() if c not in wood}


def _near(c, r=1):
    return [(c[0] + a, c[1] + b, c[2] + d) for a in range(-r, r + 1) for b in range(-r, r + 1) for d in range(-r, r + 1) if a or b or d]


def solid(state):
    """whether a trunk can stand on it: a full block, as far as its name tells"""
    return state is not None and not re.search(r'leaves|_tree\[|_slab|_stairs|_wall|fence|water|ring|button|ivy|vine|grass\[|flower|carpet|lantern|chain|pane|bars|lining|pillar_round', state)


def plant(G, kind, foot, high, facing=None, wide=None, leaves=None, shape=None, keep=(), trees=None, stands=solid, free=lambda state: False, least=.6):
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
            wood, crown = tree(kind, at, high, way, wide, leaves, shape)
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
            part = len(held) / max(1, len(crown))
            score = part - .04 * math.hypot(dx, dz) - .03 * abs(dy)
            if part >= (least if crown else 0) and (best is None or score > best[0] + .01):
                best = score, at, way, wood, {c: crown[c] for c in held}
        if best and best[0] > .95:
            break
    if best is None:
        return None
    _, at, way, wood, crown = best
    G.update(wood)
    G.update(crown)
    trees.update(crown)
    return {'kind': kind, 'foot': at, 'facing': way, 'wood': wood, 'leaves': crown}


if __name__ == '__main__':
    # every kind on a floor of its own: whole, on the ground, its crown on its trunk
    for kind, highs in {'cypress': (5, 6, 8, 11, 15, 22), 'ball': (5, 8, 12, 15), 'stilt': (10,), 'mangrove': (15, 19), 'pine': (12, 19), 'charwood': (10, 14), 'palm': (4, 8), 'redwood': (7, 17)}.items():
        for high in highs:
            G = {(x, y, z): 'minecraft:stone' for x in range(-12, 13) for z in range(-12, 13) for y in range(-5, 0)}
            floor = dict(G)
            t = plant(G, kind, (0, 0, 0), high, free=lambda s: kind == 'mangrove' and s == 'minecraft:stone', stands=lambda s: kind == 'mangrove' or solid(s))
            assert t, (kind, high)
            tall = max(c[1] for c in (*t['wood'], *t['leaves'])) + 1
            assert kind not in ('cypress', 'ball') or tall == high, (kind, high, tall)
            print(kind, high, '->', tall, 'high', max(c[0] for c in (*t['wood'], *t['leaves'])) - min(c[0] for c in (*t['wood'], *t['leaves'])) + 1, 'wide', len(t['wood']), 'wood', len(t['leaves']), 'leaves')
