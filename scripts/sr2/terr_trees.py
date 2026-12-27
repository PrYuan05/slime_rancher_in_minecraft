"""The Terrarium's trees, as the mod's own (mod_trees.py): SR2's FieldsTree is a cypress, its labyTree01 a round tree.

A building's plants() holds each tree's place with the simple tree it had before (kit.cypress or its own), so that everything planted after it, grass
and flowers by a die, falls as it always did. swap() then takes those out and plants the mod's, as high as SR2's at 70% or as high as there is room for.
The great trees with one leaf (labyTerrariumTree) stay as they are: the mod has nothing like them yet.
"""
import collections
import contextlib
import glob
import json
import os
import re

import numpy as np

import check_building
import curl_plants
import dream_kit as kit
import mod_trees

WAITING = []                                                        # (kind, foot, high, wide, {cell: state} that hold its place)
EARTH = (kit.MOSS, kit.LILAC, kit.PAVING, kit.SMOOTH, kit.ROCK)      # where a cypress may stand, if not on the ground its place is on
LOW = re.compile('tuft|poppy|pebbles')                              # what a crown may take the place of
STEM = mod_trees.SHAPES['rf_cypress_tree/straight_1'].first
TRUNK = f'mcslime:rf_cypress_tree[facing=north,part={STEM}]'          # the trunk of a small tree that keeps its own leaves: the foot of the mod's straight one


@contextlib.contextmanager
def place(kind, foot, high, wide):
    """what is put into the building inside this holds the place of a tree"""
    before, planted = dict(kit.G), {p for *_, own in WAITING for p in own}
    yield
    own = {p: v for p, v in kit.G.items() if p not in before or v != before[p] and p in planted}      # one tree's trunk may take another's leaf
    if not own:                                                     # there was no room, or it stands far outside
        return
    logs = [p for p, v in own.items() if '_log' in v or '_fence' in v]
    WAITING.append((kind, min(logs, key=lambda p: p[1]) if logs else foot, high, wide, own))


def cypress(p, high, wide, sr2=None, **how):
    """kit.cypress for now; sr2: the size of SR2's tree at 70%, if the building has made it lower"""
    tall, across = (sr2[1], min(sr2[0], sr2[2])) if sr2 else (high, wide)
    with place('cypress', p, max(5, min(24, round(tall))), across):
        kit.cypress(p, high, wide, **how)


def round_tree(leaves, parts):
    """place() for SR2's labyTree01, whose leaves are the part leaves: from the foot of its trunk to the top of its crown"""
    trunk = next(q for q in parts(r'labyTree01[abc]?_LOD00') if leaves['path'].startswith(q['path'] + '/'))
    x, y, z = trunk['mid'][0], trunk['lo'][1], trunk['mid'][2]
    return place('ball', (int(np.floor(x)), round(y), int(np.floor(z))), max(5, min(18, round(leaves['hi'][1] - y))), max(leaves['size'][0], leaves['size'][2]))


def neighbours(name):
    """the cells of the other buildings of the Terrarium that lie near"""
    P = np.array(list(kit.G))
    lo, hi, out = P.min(0) - 4, P.max(0) + 4, set()
    for f in sorted(glob.glob(f'{kit.BLD}/terr_*.nbt')):
        other = os.path.basename(f)[:-4]
        if other != name and not other.startswith('terr_shot'):
            data = json.load(open(f[:-4] + '_mechs.json', encoding='utf-8'))
            o = np.array(data['origin_mod_y100'])
            if (o <= hi).all() and (o + data['size'] >= lo).all():
                Q = check_building.load(f)[1] + o
                out |= {tuple(q) for q in Q[((Q >= lo) & (Q <= hi)).all(1)].tolist()}
    return out


def swap(name, mechs=()):
    """the mod's trees in place of those that held their places. mechs: what the building's lists() names, kept free all round"""
    G, log = kit.G, collections.Counter()
    soil = {t[1]: G.get((t[1][0], t[1][1] - 1, t[1][2])) for t in WAITING}                   # a tree stays on the ground it stood on, not beside its bed
    for *_, own in WAITING:
        for p, v in own.items():
            if G.get(p) == v:
                del G[p]
    keep = set(kit.KEEP) | neighbours(name) | (set(curl_plants.cells(name)) if name in curl_plants.PLACES else set())
    for m in mechs:
        if isinstance(m.get('at'), (list, tuple)):
            x, y, z = (int(np.floor(v)) for v in m['at'])
            keep |= {(x + a, y + h, z + b) for a in (-1, 0, 1) for b in (-1, 0, 1) for h in range(3)}
    crowns, new = set(), []
    for kind, foot, high, wide, _ in sorted(WAITING, key=lambda t: -t[2]):
        own, stood = soil[foot], None
        grounds = [lambda s: s == own] if mod_trees.solid(own) else []
        grounds += [lambda s: s in EARTH] if kind == 'cypress' else []
        for stands, h in [(g, h) for g in grounds for h in range(high, 4, -1)]:
            stood = mod_trees.plant(G, kind, foot, h, wide=max(1.8, wide * h / high), keep=keep, trees=crowns, stands=stands, free=lambda s: bool(LOW.search(s)))
            if stood:
                break
        new.append((kind, stood['foot'] if stood else foot, high, h if stood else None))
        log[kind if stood else f'no place for a {kind}'] += 1
    WAITING.clear()
    for p in [p for p, v in G.items() if '_cypress_log' in v]:       # those that stay as they are still stand on a trunk of the mod's, not on a cube of wood
        G[p] = TRUNK
        log['small ones that got a trunk'] += 1
    print(name, 'trees:', dict(log))
    for t in new:
        print('   %-8s %-18s as high as SR2: %s, here: %s' % t)
