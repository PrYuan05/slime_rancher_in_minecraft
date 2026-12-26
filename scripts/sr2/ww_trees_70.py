"""The Waterworks' trees: SR2's seventeen fruit trees at 70 %, all pogofruit (treePogo02/03) and cuberry (treeCuberry02/03).

Where: measured from SR2's scenes (zoneLabStrandEntrance, zoneLabStrandEntranceMain_B), mod coordinates. The logs and leaves are the mod's
own fruit trees', so the game shapes trunk, crown and fruit (client/render/tree/FruitTrees). The 02 kind stands on the ground, 2.8 blocks high:
a trunk of two blocks under nine leaves and five (3.7 high: with fewer the crown is a tent, not SR2's ball). The 03 kind grows out of a wall, a
pillar or a round wall planter, 1.5 to 2.1 high: one block of trunk under four leaves and two (2.7 high).

  python -X utf8 scripts/sr2/ww_trees_70.py [building ...] [--dry] [--out=<folder>]

puts them into the buildings' files as they are (a second time changes nothing), and the planters' parts at the end of the linings' list. Run it
after a building's own script.
"""
import gzip
import json
import math
import struct
import sys

import numpy as np

import sr2_building
import ww_lining as lin

WAY = {'n': (0, -1), 's': (0, 1), 'w': (-1, 0), 'e': (1, 0)}
# kind, the trunk's (lowest) block, the way it grows out of its wall ('': it stands on the ground), its planter's rim (None: none)
TREES = {
    'courtyard': [('cuberry', (-174, 91, 198), 's', None), ('cuberry', (-178, 63, 246), 'e', None), ('pogofruit', (-159, 86, 210), '', None),
                  ('pogofruit', (-166, 85, 239), '', None), ('pogofruit', (-160, 94, 197), 's', None), ('pogofruit', (-136, 89, 239), 'w', None)],
    'upper': [('cuberry', (-132, 89, 303), 'n', 'steel'), ('pogofruit', (-158, 93, 268), 's', 'steel')],
    'lower_a': [('pogofruit', (-167, 85, 174), '', None), ('cuberry', (-113, 73, 173), 's', 'bronze')],
    'lower_b': [('pogofruit', (-58, 73, 156), 's', None)],
    'lower_c': [('cuberry', (-49, 73, 217), 'w', None), ('pogofruit', (-70, 71, 195), '', None)],
    'pavilion': [('cuberry', (-88, 75, 265), '', None), ('cuberry', (-114, 75, 265), '', None)],
    'tower': [('cuberry', (-40, 59, 274), 'n', 'steel'), ('pogofruit', (-75, 69, 288), 'e', 'steel')]}
# trees of ours that SR2 does not have, and the stone trough the lower tunnel's cuberry stood on
GONE = {'courtyard': [(-166, 87, 255)], 'tower': [(-64, 84, 314), (-41, 84, 313)]}
TROUGH = {'lower_a': [(-114, 72, 173), (-112, 72, 173)]}
SMALL = ('grass', 'coral', 'anemone', 'ivy', 'flower', 'seaweed')     # plants that make room for a tree


def bowl(rim):
    """SR2's round wall planter (labyrinthPlanter_WallPlanterTree01), 1.8 blocks across: a metal rim on a bowl of pale stone, earth in it. It
    lies round the middle of its block, so that its back is sunk in the wall and it stands out 1.4 blocks, as in SR2"""
    els = []
    n3 = lambda v: [round(float(x), 3) + 0.0 for x in v]

    def stave(mid, Q, size, faces):
        """a piece with whole px for its corners; where it can have none it moves along by up to half a px"""
        for by in sorted((k / 10 for k in range(-5, 6)), key=abs):
            got = lin.whole_px(np.array(mid, float) + Q[:, 0] * by, Q, size)
            if got:
                break
        lo, o = got
        a = [round(v, 3) + 0.0 for v in lin.euler(Q)]
        on = [i for i in range(3) if abs(a[i]) > 1e-3]
        e = {'from': n3(lo), 'to': n3(lo + np.array(size)), 'shade_direction_override': 'up', 'faces': faces}
        if o is not None:
            e['rotation'] = {'origin': n3(o), 'axis': 'xyz'[on[0]], 'angle': a[on[0]]} if len(on) == 1 else {'origin': n3(o), **{'xyz'[i]: a[i] for i in range(3)}}
        els.append(e)

    metal = lambda tone: {'uv': [4, 4, 5, 5], 'texture': f'#{rim}_{tone}'}
    for i in range(16):                                         # the rim, 5 px high; every other piece a hair lower and leaning, so that no two tops lie in one plane
        phi = i * math.pi / 8
        out = np.array((math.sin(phi), 0, math.cos(phi)))
        side = 'mid' if abs(out[2]) > .6 else 'dark'
        lean = math.radians(2 * (i % 2))
        up, face = np.array((0, math.cos(lean), 0)) + out * math.sin(lean), out * math.cos(lean) - np.array((0, math.sin(lean), 0))
        stave(8 + out * 14 + (0, 6.5 - i % 2 * .2, 0), np.stack([np.cross(up, face), up, face], 1), (6, 5, 2),
              {'south': metal(side), 'north': metal('dark'), 'up': metal('light'), 'down': metal('deep')})
    r, deep = 12.6, 9                                           # the bowl: a half ball pressed flat, in staves
    for t0, t1, n in ((0, 34, 16), (34, 62, 12), (62, 90, 6)):
        t0, t1 = math.radians(t0), math.radians(t1)
        m = (t0 + t1) / 2
        for i in range(n):
            phi = (i + .5 * (n == 12)) * 2 * math.pi / n
            flat = np.array((math.sin(phi), 0, math.cos(phi)))
            out = lin.norm(flat * math.cos(m) / r - np.array((0, math.sin(m) / deep, 0)))
            up = lin.norm(np.cross(out, np.cross((0, 1., 0), out)))
            wide = 2 * math.ceil(r * math.cos(t0) * math.tan(math.pi / n))
            high = math.ceil(math.hypot(r * (math.cos(t0) - math.cos(t1)), deep * (math.sin(t1) - math.sin(t0))))
            q = np.array((8, 12, 8)) + flat * r * math.cos(m) - (0, deep * math.sin(m), 0) - out
            stave(q, np.stack([np.cross(up, out), up, out], 1), (wide, high, 2),
                  {'south': {'uv': lin.uv8([78 + i % 3 * 4, 68, 78 + i % 3 * 4 + wide, 68 + high]), 'texture': f'#pale@{lin.light(out)}'}})
    for k in range(-14, 14, 2):                                 # the earth, level with the foot of the tree, out to under the rim
        half = {0: 14, 2: 14, 4: 13, 6: 12, 8: 11, 10: 9, 12: 5}[k if k >= 0 else -k - 2]
        els.append({'from': [8 - half, 15, 8 + k], 'to': [8 + half, 16, 10 + k], 'faces': {'up': {'uv': None, 'texture': '!minecraft:block/coarse_dirt'}}})
    cut = []
    for e in els:                                               # a picture is 16 px wide: the earth in pieces that keep to it
        if e['faces'].get('up', {}).get('uv', 0) is not None:
            cut.append(e)
            continue
        x0, _, z0 = e['from']
        x1, _, z1 = e['to']
        for a, b in ((x0, min(x1, 0)), (max(x0, 0), min(x1, 16)), (max(x0, 16), x1)):
            if b > a:
                u, v = a % 16, z0 % 16
                cut.append({'from': [a, 15, z0], 'to': [b, 16, z1], 'shade_direction_override': 'up', 'faces': {'up': {'uv': [u, v, u + b - a, v + 2], 'texture': '!minecraft:block/coarse_dirt'}}})
    bits = sum(1 << x + 4 * y + 16 * z for x in range(4) for y in (1, 2, 3) for z in range(4))
    return lin.part(cut, bits)


def free(s):
    return s is None or 'minecraft:light' in s


def fell(G, f):
    """takes a small tree away: its logs up from f, and the leaves round them"""
    x, y, z = f
    n = 0
    for p in [(x, y + h, z) for h in range(3)] + [(x + a, y + h, z + b) for a in range(-1, 2) for b in range(-1, 2) for h in range(5)]:
        if '_log[' in (G.get(p) or '') or '_leaves[' in (G.get(p) or ''):
            del G[p]
            n += 1
    return n


def plant(name, G, trees=None):
    """the building's trees. G: cell -> state. What it had to do to other things: [text]"""
    said = []
    for f in GONE.get(name, []):
        fell(G, f)
    for p in TROUGH.get(name, []):
        if 'stone' in (G.get(p) or ''):
            del G[p]
    for kind, f, way, rim in trees or TREES[name]:
        x, y, z = f
        fell(G, f)
        log, leaf = f'mcslime:{kind}_log[axis=%s,long=false,root=none]', f'mcslime:{kind}_leaves[age=%d,falls=false]'
        if way:
            dx, dz = WAY[way]
            sx, sz = dz, dx
            at = lambda o, s, h: (x + dx * o + sx * s, y + h, z + dz * o + sz * s)
            wood = {f: log % ('y' if rim else 'x' if dx else 'z')}
            tops = lambda k: ([at(0, 0, 2), at(1, 0, 2)], [at(1, 0, 2), at(1, k, 2)])       # where the wall leans over the tree: both a block further out
            crown = max(([at(o, s, 1) for o in (0, 1) for s in (0, k)] + top for k in (1, -1) for top in tops(k)), key=lambda c: sum(free(G.get(p)) for p in c))
            holds = (x, y - 1, z) if rim else at(-1, 0, 0)
            if rim:
                old = G.get((x, y - 1, z))
                assert free(old) or 'lining' in old or 'waterworks' in old, (name, f, 'in the way of the planter', old)
                G[x, y - 1, z] = bowl(rim)
        else:
            wood = {f: log % 'y', (x, y + 1, z): log % 'y'}
            crown = [(x + a, y + 2 + h, z + b) for h in (0, 1) for a in (-1, 0, 1) for b in (-1, 0, 1) if not (h and a and b)]
            holds = (x, y - 1, z)
        assert not free(G.get(holds)), (name, f, 'nothing holds it')
        for p, s in wood.items():
            old = G.get(p)
            if not free(old):
                assert any(v in old for v in SMALL), (name, f, 'in the way', p, old)
                said.append(f'{p}: {old} makes room for a trunk')
            G[p] = s
        grown = [p for p in crown if free(G.get(p))]
        assert len(grown) * 2 > len(crown), (name, f, 'no room for the leaves')
        if len(grown) < len(crown):
            said.append(f'{f}: {len(crown) - len(grown)} of {len(crown)} leaves have no room')
        low = min(p[1] for p in grown)
        for p in grown:                                         # ripe round the lower edge; at the corners of a wide crown the fruit would hang clear of the leaves
            G[p] = leaf % (3 if p[1] == low and (way or (p[0] == x) != (p[2] == z)) else 0)
    return said


FOLDER = 'src/main/resources/data/mcslime/structure/sr2_bld/'


def read(path):
    """size, {cell: state}, with a block entity's data behind it as write_structure takes it: state{id:...,Key:1.5}"""
    b = gzip.open(path, 'rb').read()
    at = 0

    def take(fmt):
        nonlocal at
        v = struct.unpack_from('>' + fmt, b, at)
        at += struct.calcsize('>' + fmt)
        return v if len(v) > 1 else v[0]

    def text():
        nonlocal at
        n = take('H')
        at += n
        return b[at - n:at].decode('utf-8')

    def value(tag):
        if tag == 3:
            return take('i')
        if tag == 5:
            return take('f')
        if tag == 8:
            return text()
        if tag == 9:
            inner, n = take('b'), take('i')
            return [value(inner) for _ in range(n)]
        assert tag == 10, tag
        d = {}
        while (t := take('b')) != 0:
            k = text()
            d[k] = value(t)
        return d

    take('b')
    text()
    root = value(10)
    assert not root['entities'] and at == len(b), path
    pal = [p['Name'] + ('[' + ','.join(f'{k}={v}' for k, v in p['Properties'].items()) + ']' if p.get('Properties') else '') for p in root['palette']]
    return root['size'], {tuple(q['pos']): pal[q['state']] + ('{' + ','.join(f'{k}:{v}' for k, v in q['nbt'].items()) + '}' if 'nbt' in q else '') for q in root['blocks']}


def main():
    names = [a for a in sys.argv[1:] if not a.startswith('--')] or list(TREES)
    out = next((a[6:] for a in sys.argv[1:] if a.startswith('--out=')), FOLDER)
    lin.open_parts()
    for name in names:
        size, cells = read(f'{FOLDER}ww_{name}.nbt')
        o = json.load(open(f'{FOLDER}ww_{name}_mechs.json', encoding='utf-8'))['origin_mod_y100']
        G = {tuple(a + b for a, b in zip(p, o)): s for p, s in cells.items()}
        was = dict(G)
        for t in plant(name, G):
            print(name, t)
        changed = sum(was.get(p) != G.get(p) for p in was.keys() | G.keys())
        here = {tuple(a - b for a, b in zip(p, o)): s for p, s in G.items()}
        assert all(0 <= p[i] < size[i] for p in here for i in range(3)), name
        print(name, len(TREES[name]), 'trees,', changed, 'cells changed')
        if '--dry' not in sys.argv and changed:
            sr2_building.write_structure(np.zeros(size, np.int8), f'{out}ww_{name}.nbt', here, True)
    if '--dry' not in sys.argv and lin.NEW:
        print('linings:', lin.write())


if __name__ == '__main__':
    main()
