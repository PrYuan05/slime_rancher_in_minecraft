"""Dots and dashes along the joints of a round model, found without the game.

A round part is many turned bars. Where two of them meet, a hair of a bar's side or ledge shows, thinner than a screen
pixel. If that hair is lit unlike the faces beside it, it comes out as a dotted or dashed line. Rays for sky leaks and a
test for faces in one plane never see this: nothing leaks and nothing flickers. So this draws the whole object the way
the game lights it and counts single pixels lighter or darker than what lies on both sides of them.

A pixel is as bright as the texel it shows times the game's light for the way it looks (up 1.0, north and
south 0.8, east and west 0.6, down 0.5, nearest axis), or 1.0 with "shade_direction_override": "up". Minecraft 26.3 does
not read "shade": false any more; a model that still has it is reported.

Run: python scripts/sr2/check_hairlines.py [object ...] [--png=<folder>] [--assets=<assets/mcslime folder>]
     objects: see OBJECTS. Exit code 1 if any has hairs or the old key.
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'src', 'main', 'resources', 'assets', 'mcslime')
LIGHT = {(1, 1): 1.0, (1, -1): 0.5, (0, 1): 0.6, (0, -1): 0.6, (2, 1): 0.8, (2, -1): 0.8}
TOLD = {'up': 1.0, 'down': 0.5, 'east': 0.6, 'west': 0.6, 'north': 0.8, 'south': 0.8}     # "shade_direction_override"
# hair pixels in 10,000 allowed. When the user saw the dots the pillars had 104 and 53 and the geyser 95; real edges and
# joints leave 14 to 19, 47 and 2 to 4
LIMIT = {'pillar': 25, 'geyser': 50, 'lower': 10, 'main': 10}
F = {'east': [(1, 1, 1), (1, 0, 1), (1, 0, 0), (1, 1, 0)], 'west': [(0, 1, 0), (0, 0, 0), (0, 0, 1), (0, 1, 1)],
     'up': [(0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)], 'down': [(0, 0, 1), (0, 0, 0), (1, 0, 0), (1, 0, 1)],
     'south': [(0, 1, 1), (0, 0, 1), (1, 0, 1), (1, 1, 1)], 'north': [(1, 1, 0), (1, 0, 0), (0, 0, 0), (0, 1, 0)]}
CELLS = {'middle': (0, 0), 'north': (0, -1), 'north_east': (1, -1), 'east': (1, 0), 'south_east': (1, 1), 'south': (0, 1),
         'south_west': (-1, 1), 'west': (-1, 0), 'north_west': (-1, -1)}


def pillar(name, layers, turn=None):
    more = {} if turn is None else {'turn': str(turn)}
    return name, [((dx, y, dz), {'cell': c, 'layer': str(y), **more}) for y in range(layers) for c, (dx, dz) in CELLS.items()]


def geyser(patina):
    return 'labyrinth_geyser', [((c % 5 - 2, 0, c // 5 - 2), {'cell': str(c), 'patina': patina}) for c in range(25)]


def small_geyser(patina):
    return 'labyrinth_geyser_small', [((c % 3 - 1, 0, c // 3 - 1), {'cell': str(c), 'patina': patina}) for c in range(9)]


OBJECTS = {'pillar_tapered': pillar('labyrinth_pillar_tapered', 13), 'pillar_ringed': pillar('labyrinth_pillar_ringed', 21, 0),
           'pillar_ringed_1': pillar('labyrinth_pillar_ringed', 21, 1), 'geyser_copper': geyser('false'), 'geyser_patina': geyser('true'),
           'lower_bridge_arches': ('labyrinth_bridge_arch', 'lower_bridge'), 'main_bridge_arches': ('labyrinth_bridge_arch', 'main_bridge'),
           'pillar_tapered_small': pillar('labyrinth_pillar_tapered_small', 9), 'pillar_ringed_small': pillar('labyrinth_pillar_ringed_small', 15, 0),
           'pillar_ringed_small_1': pillar('labyrinth_pillar_ringed_small', 15, 1), 'geyser_small_copper': small_geyser('false'), 'geyser_small_patina': small_geyser('true')}

# the small geyser is the big one at 0.6: looked at from as much nearer, so both fill the picture alike and share a limit
# (at one distance the smaller has more edge for its area: 80 against 48, and the big one drawn as small has 87)
# the small pillars are the big ones at 0.7, looked at from as much nearer for the same reason
ZOOM = {'labyrinth_geyser_small': 1 / 0.6, 'labyrinth_pillar_tapered_small': 1 / 0.7, 'labyrinth_pillar_ringed_small': 1 / 0.7}


def built(root, block, name):
    """(the block's cells in a structure, the open faces of the full blocks round them as (quad, axis, sign))."""
    import check_building
    _, P, k, pal, _ = check_building.load(os.path.join(root, '..', '..', 'data', 'mcslime', 'structure', 'sr2_bld', name + '.nbt'))
    at = {tuple(p): pal[i] for p, i in zip(P.tolist(), k.tolist())}
    full = {p for p, s in at.items() if s.startswith('mcslime:labyrinth') and block not in s and not any(w in s for w in ('leaves', 'slab'))}
    cells = [(p, dict(q.split('=') for q in s[s.index('[') + 1:-1].split(','))) for p, s in at.items() if s.startswith(f'mcslime:{block}[')]
    near = {(x + a, y + b, z + c) for (x, y, z), _ in cells for a in (-1, 0, 1) for b in (-1, 0, 1) for c in (-1, 0, 1)}
    cubes = []
    for p in full & near:
        for f, d in (('east', (1, 0, 0)), ('west', (-1, 0, 0)), ('up', (0, 1, 0)), ('down', (0, -1, 0)), ('south', (0, 0, 1)), ('north', (0, 0, -1))):
            if tuple(a + b for a, b in zip(p, d)) not in full:
                ax = int(np.argmax(np.abs(d)))
                cubes.append(((np.array(p) + np.array(F[f])) * 16.0, ax, d[ax]))
    return cells, cubes


def turn(ax, d):
    c, s = math.cos(math.radians(d)), math.sin(math.radians(d))
    return np.array({'x': [[1, 0, 0], [0, c, -s], [0, s, c]], 'y': [[c, 0, s], [0, 1, 0], [-s, 0, c]], 'z': [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[ax])


class Assets:
    def __init__(self, root):
        self.root, self.models, self.images, self.old = root, {}, {}, set()

    def model(self, ref):
        """(elements, textures) with parents followed."""
        if ref not in self.models:
            p = os.path.join(self.root, 'models', *ref.split(':')[1].split('/')) + '.json'
            d = json.load(open(p, encoding='utf-8'))
            els, tex = self.model(d['parent']) if d.get('parent', '').startswith('mcslime:') else ([], {})
            els = d.get('elements', els)
            if any('shade' in e for e in els):
                self.old.add(ref)
            self.models[ref] = els, {**tex, **d.get('textures', {})}
        return self.models[ref]

    def texels(self, tex, key, uv):
        """The brightness of each texel, and the uv as (u0, v0, u1, v1) in texels."""
        while key.startswith('#'):
            key = tex[key[1:]]
        if key.startswith('minecraft:'):                        # the round tubes' glass, one colour
            return np.full((16, 16), 0.6), uv
        if key not in self.images:
            im = Image.open(os.path.join(self.root, 'textures', *key.split(':')[1].split('/')) + '.png').convert('L')
            self.images[key] = np.asarray(im.crop((0, 0, im.width, im.width)), float) / 255
        a = self.images[key]
        return a, tuple(v * a.shape[0] / 16 for v in uv)

    def applied(self, block, state):
        d = json.load(open(os.path.join(self.root, 'blockstates', block + '.json'), encoding='utf-8')) if block not in self.models else self.models[block]
        self.models[block] = d
        ok = lambda w: all(state.get(k) in str(v).split('|') for k, v in w.items())
        if 'variants' in d:
            got = [v for k, v in d['variants'].items() if ok(dict(q.split('=') for q in k.split(',') if q))]
        else:
            got = [p['apply'] for p in d['multipart'] if ok(p.get('when', {}))]
        return [g[0] if isinstance(g, list) else g for g in got]


def assemble(assets, block, cells):
    """(quads n x 4 x 3 in px, [light, texels, uv, uv turn] of each)."""
    Q, B = [], []
    for off, state in cells:
        for m in assets.applied(block, state):
            els, tex = assets.model(m['model'])
            Y = turn('x', 0) if not m.get('y') else turn('y', -m['y'])
            X = turn('x', -m['x']) if m.get('x') else np.eye(3)
            for e in els:
                a, b = np.array(e['from'], float), np.array(e['to'], float)
                r, M, o = e.get('rotation'), np.eye(3), np.zeros(3)
                if r:
                    o = np.array(r['origin'], float)
                    M = turn(r['axis'], r['angle']) if 'angle' in r else turn('z', r.get('z', 0)) @ turn('y', r.get('y', 0)) @ turn('x', r.get('x', 0))
                for s, f in e['faces'].items():
                    q = (np.array([a + (b - a) * np.array(c) for c in F[s]]) - o) @ M.T + o
                    q = (q - 8) @ (Y @ X).T + 8 + np.array(off) * 16
                    n = np.cross(q[1] - q[0], q[2] - q[1])
                    k = int(np.argmax(np.abs(np.round(n / np.linalg.norm(n), 4))))
                    lit = TOLD[e['shade_direction_override']] if 'shade_direction_override' in e else LIGHT[k, 1 if n[k] > 0 else -1]
                    Q.append(q)
                    B.append((lit, *assets.texels(tex, f['texture'], f.get('uv', [0, 0, 16, 16])), f.get('rotation', 0) // 90))
    return np.array(Q), B


def draw(Q, B, yaw, pitch, at, scale, size):
    """Straight-on view of the part around `at`: (face number, brightness) per pixel, -1 where there is nothing."""
    a, p = math.radians(yaw), math.radians(pitch)
    f = -np.array([math.cos(p) * math.sin(a), math.sin(p), math.cos(p) * math.cos(a)])      # looking along f
    r = np.array([math.cos(a), 0, -math.sin(a)])
    u = np.cross(r, f)
    P = Q - at
    X, Y, Z = P @ r * scale + size / 2, size / 2 - P @ u * scale, P @ f
    depth, who, lum = np.full((size, size), 1e9), np.full((size, size), -1), np.full((size, size), -1.0)
    n = np.cross(Q[:, 1] - Q[:, 0], Q[:, 2] - Q[:, 1])
    for i in np.nonzero((n @ f < 0) & (X.max(1) > 0) & (X.min(1) < size) & (Y.max(1) > 0) & (Y.min(1) < size))[0]:
        x0, x1 = max(0, math.floor(X[i].min())), min(size, math.ceil(X[i].max()) + 1)
        y0, y1 = max(0, math.floor(Y[i].min())), min(size, math.ceil(Y[i].max()) + 1)
        o, e, g = (np.array([X[i, k], Y[i, k]]) for k in (0, 1, 3))
        e, g = e - o, g - o
        det = e[0] * g[1] - e[1] * g[0]
        if abs(det) < 1e-9:
            continue
        gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5 - o[0], np.arange(y0, y1) + 0.5 - o[1])
        s, t = (gx * g[1] - gy * g[0]) / det, (gy * e[0] - gx * e[1]) / det
        z = Z[i, 0] + s * (Z[i, 1] - Z[i, 0]) + t * (Z[i, 3] - Z[i, 0])
        win = depth[y0:y1, x0:x1]
        ok = (s >= 0) & (s <= 1) & (t >= 0) & (t <= 1) & (z < win)
        win[ok] = z[ok]
        who[y0:y1, x0:x1][ok] = i
        light, tex, (u0, v0, u1, v1), quarter = B[i]    # corner 0 is the texture's top left, 1 its bottom left, 3 its top right
        a_, b_ = t[ok], s[ok]                           # along u, along v
        for _ in range(quarter):
            a_, b_ = b_, 1 - a_
        lum[y0:y1, x0:x1][ok] = light * tex[np.clip((v0 + b_ * (v1 - v0)).astype(int), 0, tex.shape[0] - 1),
                                            np.clip((u0 + a_ * (u1 - u0)).astype(int), 0, tex.shape[1] - 1)]
    flat = np.abs(n[:, 1]) > 0.99 * np.linalg.norm(n, axis=1)
    return who, lum, (who >= 0) & flat[who] & (abs(pitch) < 12)


def hairs(who, lum, step=0.10, same=0.30):
    """Pixels of a face darker than both neighbours, or lighter than both (left and right, or above and below), that belong
    to other faces: a texture's own grain does not count. The two sides need not be alike (up to `same` apart): between a
    slab's top and its slanted edge a dashed line was missed while they had to be."""
    out = np.zeros(lum.shape, bool)
    for ax in (0, 1):
        a, b = np.roll(lum, 1, ax), np.roll(lum, -1, ax)
        full = (a > 0) & (b > 0) & (lum > 0) & (who != np.roll(who, 1, ax)) & (who != np.roll(who, -1, ax))
        m = (a + b) / 2
        with np.errstate(divide='ignore', invalid='ignore'):
            hit = full & (abs(a - b) < same * m) & ((lum < np.minimum(a, b) - step * m) | (lum > np.maximum(a, b) + step * m))
        edge = [slice(None)] * 2
        edge[ax] = [0, -1]
        hit[tuple(edge)] = False
        out |= hit
    return out


def views(Q, seed=4, spots=None):
    """(yaw, pitch, point looked at, screen px per model px): all round, level to steep, near and at 8 blocks or so."""
    rng = np.random.default_rng(seed)
    lo, hi = Q.reshape(-1, 3).min(0), Q.reshape(-1, 3).max(0)
    for k in range(16):
        if spots:                                       # a long building: look at one of its cells at a time
            yield 22.5 * k + rng.uniform(0, 22.5), rng.choice([-25, 4, 18, 35, 60]), (np.array(spots[rng.integers(len(spots))]) + 0.5) * 16, rng.choice([2.3, 3.7, 6.1])
            continue
        at = (lo + hi) / 2
        at[1] = lo[1] + (hi[1] - lo[1]) * ((k * 5 % 16) + 0.5) / 16
        yield 22.5 * k + rng.uniform(0, 22.5), rng.choice([-25, 4, 18, 35, 60]) if hi[1] - lo[1] > 32 else rng.choice([12, 25, 40, 60, 80]), at, rng.choice([2.3, 3.7, 6.1])


def check(name, root=ROOT, png=None):
    assets = Assets(root)
    block, cells = OBJECTS[name]
    cubes, spots = [], None
    if isinstance(cells, str):
        cells, cubes = built(root, block, cells)
        spots = [p for p, s in cells if s.get('part') != '0']
    Q, B = assemble(assets, block, cells)
    own = len(Q)
    if cubes:
        Q = np.concatenate([Q, [q for q, *_ in cubes]])
        B += [(LIGHT[ax, sg], np.full((16, 16), 0.78), (0, 0, 16, 16), 0) for _, ax, sg in cubes]
    total, seen, worst = 0, 0, (0, None)
    for i, (yaw, pitch, at, scale) in enumerate(views(Q, spots=spots)):
        who, lum, edge_on = draw(Q, B, yaw, pitch, at, scale * ZOOM.get(block, 1), 420)
        h = hairs(who, lum) & ~edge_on & (who < own)                  # a real ledge seen from the side is a thin line too, and should be
        total, seen = total + int(h.sum()), seen + int(((who >= 0) & (who < own)).sum())
        if h.sum() > worst[0]:
            worst = int(h.sum()), (round(yaw), int(pitch), float(scale))
        if png:
            im = np.repeat((np.clip(np.where(lum > 0, lum, 0.1), 0, 1) * 255).astype(np.uint8)[:, :, None], 3, 2)
            im[h] = (255, 0, 0)
            Image.fromarray(im).save(os.path.join(png, f'{name}_{i:02d}.png'))
    share = total / max(1, seen) * 1e4
    print(f'{name}: {len(Q)} faces, {total} hair pixels of {seen} ({share:.1f} in 10,000), most in one view {worst}'
          + (f'; "shade" is not read in 26.3: {sorted(assets.old)}' if assets.old else ''))
    return share, assets.old


if __name__ == '__main__':
    opt = dict(a[2:].split('=', 1) for a in sys.argv[1:] if a.startswith('--'))
    names = [a for a in sys.argv[1:] if not a.startswith('--')] or list(OBJECTS)
    got = [check(n, opt.get('assets', ROOT), opt.get('png')) for n in names]
    sys.exit(any(s > LIMIT[n.split('_')[0]] or old for n, (s, old) in zip(names, got)))
