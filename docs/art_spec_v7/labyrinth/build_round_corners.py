"""Pieces that go from square to round between the sky buildings' blocks.

Step 0:
  what      arch corner   turns the top corner of a door opening into a quarter of a round arch, 2 blocks in radius: the copper
                          gate's (tower_a_70's list of joins, C). It stands in the opening's corner cell and reaches one cell on
                          and one down. A second one is for an opening at 45 degrees, 3 cells that touch at their corners: a panel
                          10 px thick in the gate's plane that ends at the stone's edge, for the wall may stand on one side of it
                          only
            round corner  a block or a slab whose one upright edge is a quarter round, for a wall's end; and one 2 blocks wide, for
                          the rim of a basin (D), where a corner is a step of one block
  made of   the wall's own stone, without the frame that labyrinth_sky_smooth has on a single block: the walls round it are drawn
            in stones 4 blocks wide. Only the arch has a lighter worn edge. The rim's corners take the copper band's own textures
  like      the voussoirs of a stone arch; a well's rounded coping
  vanilla   smooth_stone, stone_brick_stairs (light upper edge)

Usage: python -I docs/art_spec_v7/labyrinth/build_round_corners.py [--check]
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from sky_kit import ASSETS, El, STEP, T16, Thing, box, flicker, num, rot, save  # noqa: E402

R = 32                                                          # the arch's radius, px; its middle lies 16 px under the corner cell


def arch_corner(askew=False):
    """Top left corner of an opening seen from the south: three slabs along the arch, boxes behind their backs. Straight: what the
    slabs reach out of the opening lies in the wall. askew: the opening's middle is one cell's diagonal away and the stone begins
    1.9 px beside the arch."""
    x, end, half, e = 8 + 16 * math.sqrt(2) if askew else R, 33.9 if askew else R, 5 if askew else 8, []
    long = math.ceil(2 * R * T16)
    for i, a in enumerate((-22.5, -45.0, -67.5)):
        out, m, t = np.array([math.sin(math.radians(a)), math.cos(math.radians(a))]), rot(z=-a), 2 if askew and i == 2 else 5
        at = lambda d: (*(np.array([x, -16.0]) + out * d), 8.0)
        e.append(El(at(R + t / 2), (long, t, 2 * half - 2 * STEP * (1 + i % 2)), m, 'wall', 'south north up', tag='edge'))
        e.append(El(at(R + 0.5), (long, 1, 2 * half), m, 'wall', 'down', tag='under'))       # right through, so that several in a row leave no gap
    for a, b, y0, y1 in ((0, 5, 2, 16), (5, 9, 7, 16), (9, 14, 11, 16)) if not askew else ((0, 7, 2, 16), (7, 11, 7, 16), (11, 16, 11, 16), (0, 5, -2, 2), (0, 3, -6, -2), (0, 2, -16, -6)):
        e.append(box(x - end + a, x - end + b, y0, y1, 8 - half, 8 + half, 'wall', 'south north' + ' up' * (y1 == 16) + ' west' * (a == 0) + ' down' * (askew and a == 0)))
    return Thing('labyrinth_sky_arch_corner' + '_diagonal' * askew, e, 1, seed=31, extra=edges)


def edges(P, L, N, tags):
    return np.where((tags == 'edge') & (np.abs(N[..., 2]) > 0.9) & (L[..., 1] < -1.4), 0.8, 0.0)


def round_corner(size, h):
    """The templates of a corner with a quarter round of size blocks at +x, +z, one for each of its cells: the one at the round's
    middle, the next to +x, the next to +z, the outermost. The bars' tops lie a hair under the boxes', and each other's."""
    r, depth, y, out = 16 * size, 6, 16 - h, []
    flat, w = round(r * T16, 1), math.ceil(2 * r * T16)
    for cz, cx in ((0, 0), (0, 1), (1, 0), (1, 1))[:size * size]:
        els = []

        def el(a, b, faces, turn=None):
            d = {'from': [num(v) for v in a], 'to': [num(v) for v in b]}
            if turn:
                d['rotation'] = {'origin': [num((p + q) / 2) for p, q in zip(a, b)], 'axis': 'y', 'angle': turn}
            flush = {'north': a[2] == cz == 0, 'west': a[0] == cx == 0, 'down': True, 'up': h == 16}
            d['faces'] = {f: {'uv': [num(v) for v in uv], 'texture': '#end' if f in ('up', 'down') else '#side', **({'cullface': f} if not turn and flush.get(f) else {})} for f, uv in faces.items()}
            els.append(d)

        def block(x0, x1, z0, z1, east=False, south=False):
            f = {'up': [x0, z0, x1, z1], 'down': [x0, 16 - z1, x1, 16 - z0]}
            f |= {'west': [z0, y, z1, 16]} if x0 == cx == 0 else {}
            f |= {'north': [16 - x1, y, 16 - x0, 16]} if z0 == cz == 0 else {}
            f |= {'east': [16 - z1, y, 16 - z0, 16]} if east else {}
            f |= {'south': [x0, y, x1, 16]} if south else {}
            el((x0, 0, z0), (x1, h, z1), f)
        if size == 1:
            block(0, flat, 0, 16, south=True), block(flat, 16, 0, flat, east=True), block(flat, 11, flat, 11)
        elif (cx, cz) == (0, 0):
            block(0, 16, 0, 16)
        elif cz == 0:
            block(0, 16, 0, flat, east=True), block(0, 10, flat, 16)
        elif cx == 0:
            block(0, flat, 0, 16, south=True), block(flat, 16, 0, 10)
        else:
            block(0, 6, 0, 6)
        for i, a in enumerate((22.5, 45.0, 67.5)):
            x, z = ((r - depth / 2) * f(math.radians(a)) for f in (math.sin, math.cos))
            if (x // 16, z // 16) != (cx, cz) and size > 1:
                continue
            x, z, low, u = x - 16 * cx, z - 16 * cz, STEP * (1 + i % 2), i * (16 - w) // 2
            el((x - w / 2, 0, z - depth / 2), (x + w / 2, h, z + depth / 2), {'south': [u, y, u + w, 16]}, a)
            el((x - w / 2, low, z - depth / 2), (x + w / 2, h - low, z + depth / 2), {'up': [u, 16 - depth, u + w, 16], 'down': [u, 0, u + w, depth]}, a)
        out.append({'parent': 'minecraft:block/block', 'ambientocclusion': False, 'textures': {'particle': '#side'}, 'elements': els})
    return out


def whole(size, h, maps):
    """All of it in one model as small as an item, the round edge to the front."""
    els = []
    for part, m in enumerate(round_corner(size, h)):
        at = np.array([part % 2, 0, part // 2]) * 16
        for e in m['elements']:
            small = lambda v: [num(c, 4) for c in (np.array(v) + at) / size + (0, 8 - 8 / size, 0)]
            turn = {'rotation': e['rotation'] | {'origin': small(e['rotation']['origin'])}} if 'rotation' in e else {}
            els.append({'from': small(e['from']), 'to': small(e['to']), **turn, 'faces': {f: {k: v for k, v in d.items() if k != 'cullface'} for f, d in e['faces'].items()}})
    return {'parent': 'minecraft:block/block', 'textures': {'particle': maps['side'], **maps}, 'display': {'gui': {'rotation': [30, 315, 0], 'translation': [0, 0, 0], 'scale': [0.625, 0.625, 0.625]}}, 'elements': els}


def plain():
    """16 x 16 px out of the middle of one of the wall's big stones: its colour without a joint."""
    a = np.array(Image.open(ASSETS / 'textures/block/labyrinth_sky_smooth_ctm.png').convert('RGBA'))
    return a[40:56, 44:60].copy()


STONE, BAND = 'labyrinth_sky_round_corner', 'labyrinth_sky_copper_band'
ROUND = {f'{base}_{kind}_corner{slab}': (size, h, base, side, end) for size, kind in ((1, 'round'), (2, 'wide_round'))
         for base, slab, h, side, end in (('labyrinth_sky', '', 16, STONE, STONE), (BAND, '', 16, BAND, BAND + '_top'), (BAND, '_slab', 8, BAND, BAND + '_slab_top'))}


def things():
    return [arch_corner(), arch_corner(True)]


def files(ts):
    out = {f'textures/block/{t.name}.png': t.rgba for t in ts}
    for t, yaw in zip(ts, (0.0, 45.0)):
        out[f'models/block/{t.name}.json'] = m = t.grid([(0, 0, 0)], yaw)[(0, 0, 0)]
        for e in m['elements']:                                 # nothing to draw where the next block closes it
            for f, flush in (('up', e['to'][1] == 16), ('west', e['from'][0] == 0)):
                if flush and f in e['faces'] and (f == 'up' or not yaw) and e.get('rotation', {}).get('axis') != 'z':
                    e['faces'][f]['cullface'] = f
    name = ts[0].name                                           # turn: the opening's middle lies that many eighths round from east, by way of north-east
    out[f'blockstates/{name}.json'] = {'variants': {f'turn={e}': {'model': f'mcslime:block/{ts[e % 2].name}', **({'y': y} if (y := -90 * (e // 2) % 360) else {})} for e in range(8)}}
    out[f'textures/block/{STONE}.png'] = plain()
    for (size, h) in {v[:2]: 0 for v in ROUND.values()}:
        out |= {f'models/block/round_corner_{size}{"_slab" * (h == 8)}_{k}.json': m for k, m in enumerate(round_corner(size, h))}
    for k, (size, h, _, side, end) in ROUND.items():
        maps, v = {'side': f'mcslime:block/{side}', 'end': f'mcslime:block/{end}'}, {}
        for part in range(size * size):
            model = k + f'_{part}' * (size > 1)
            out[f'models/block/{model}.json'] = {'parent': f'mcslime:block/round_corner_{size}{"_slab" * (h == 8)}_{part}', 'textures': maps}
            v |= {f'facing={f}' + f',part={part}' * (size > 1): {'model': f'mcslime:block/{model}', **({'y': 90 * i, 'uvlock': True} if i else {})} for i, f in enumerate(('east', 'south', 'west', 'north'))}
        out[f'blockstates/{k}.json'] = {'variants': v}
        out[f'models/item/{k}.json'] = whole(size, h, maps)
    out[f'models/item/{name}.json'] = ts[0].item(turn=(-18, -28, 0))
    return out | {f'items/{k}.json': {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{k}'}} for k in (name, *ROUND)}


if __name__ == '__main__':
    ts, bad = things(), 0
    for t in ts:
        hits = len(flicker(t.bake().els))
        bad += hits
        print(f'{t.name}: {t.counts()[0]} elements, {t.counts()[1]} faces, atlas {t.tw}x{t.th}, {hits} faces that would flicker')
    if bad or save(files(ts)) and '--check' in sys.argv:
        raise SystemExit(1)
