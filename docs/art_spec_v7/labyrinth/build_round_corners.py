"""Pieces that go from square to round between the sky buildings' blocks.

Step 0:
  what      arch corner   turns the top corner of a door opening into a quarter of a round arch, 2 blocks in radius: the copper
                          gate's (tower_a_70's list of joins, C). It stands in the opening's corner cell and reaches one cell on
                          and one down. A second one is for an opening at 45 degrees, 3 cells that touch at their corners: a panel
                          10 px thick in the gate's plane that runs on into the stone's edge, for the wall may stand on one side of
                          it only
            arch post     a block's height of the leg that the slanted arch stands on. SR2's doors have a stone frame of their own
                          (labyrinthDoor_frame) with two legs down to the floor; in a straight wall its blocks are the legs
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

R, RIM = 32, 3                                                  # the arch's radius, px, and how wide the worn rim along its edge is
LEFT = (-22.5, -45.0, -67.5)                                    # the left half's slanted sides, degrees from upright


def level(mid, r, x0, stop, y1=16, sides=LEFT):
    """The flat stone between the corner and the rim in level strips (x0, x1, y0, y1) from y1 down, each as high as it can be: its lower corner
    stays out of the opening and its upper one under the rim. Cut every 16 px, where a texture ends. stop: nothing is wanted left
    of it."""
    sides = [(math.sin(math.radians(a)), math.cos(math.radians(a))) for a in sides]
    at = lambda y, far: max(mid[0] + (far - (y - mid[1]) * c) / s for s, c in sides)
    out = []
    while y1 > -16 and at(y1, r + RIM) > stop:
        x1 = math.ceil(at(y1, r + RIM) + 0.05)
        h = next(h for h in (4, 3, 2, 1) if x1 <= at(y1 - h, r) - 0.2 and not y1 - h < 0 < y1)
        xs = [*range(x0, x1, 16), x1]
        out += [(a, b, y1 - h, y1) for a, b in zip(xs, xs[1:])]
        y1 -= h
    return out


def arch_corner():
    """Top left corner of an opening seen from the south, the opening's middle 32 px to the right of the cell's left side. Its flat
    stone lies level with the wall and is drawn and shaded like it. The rim stands 0.2 or 0.4 px out of the wall and runs on over
    the stone above the opening and beside it: a rim that lay back would show those blocks' edges as dark lines."""
    mid, e = np.array([R, -16.0]), []

    def bar(a, wide, long, deep, faces, tag, s=0.0):
        out, up = np.array([math.sin(math.radians(a)), math.cos(math.radians(a))]), np.array([math.cos(math.radians(a)), -math.sin(math.radians(a))])
        e.append(El((*(mid + out * (R + wide / 2) + up * s), 8), (long, wide, deep), rot(z=-a), 'wall', faces, tag=tag))
    for i, a in enumerate(LEFT):
        bar(a, RIM, math.ceil(2 * (R + RIM) * T16), 16 + 2 * STEP * (1 + i % 2), 'south north', 'rim')
        bar(a, 1, math.ceil(2 * R * T16), 16, 'down', 'under')   # right through, so that several in a row leave no gap
        bar(a, 1, math.ceil(2 * R * T16), 16 - 2 * STEP * (1 + i % 2), 'south north', 'edge')      # closes the slit under the rim
        e[-1].keep = True
    bar(0, RIM, 7, 16 + 4 * STEP, 'south north', 'rim', -3.5)    # half a stone over the opening's middle, half a one down its side
    bar(-90, RIM, 7, 16 + 4 * STEP, 'south north', 'rim', 3.5)
    for x0, x1, y0, y1 in level(mid, R, 0, 0):
        e.append(box(x0, x1, y0, y1, 0, 16, 'wall', 'south north' + ' up' * (y1 == 16 and x0 < 16) + ' west' * (x0 == 0 <= y0)))
        e[-1].tile = STONE
    return finish('labyrinth_sky_arch_corner', e)


DEEP, WIDE = 5, 24 * math.sqrt(2)                               # at 45 degrees: half the panel's thickness, half the opening's width


def askew(e, mid, a, wide, s0, s1, deep, faces, tag):
    """A bar of the slanted opening's edge on its side at a degrees from upright, from s0 to s1 along it."""
    out, up = np.array([math.sin(math.radians(a)), math.cos(math.radians(a))]), np.array([math.cos(math.radians(a)), -math.sin(math.radians(a))])
    e.append(El((*(mid + out * (WIDE + wide / 2) + up * (s0 + s1) / 2), 8), (s1 - s0, wide, 2 * (DEEP + deep)), rot(z=-a), 'wall', faces, tag=tag))


def arch_corner_diagonal():
    """The same for an opening at 45 degrees, 3 cells that touch at their corners: a panel 10 px thick in the gate's plane, for the
    wall may stand on one side of it only. Its arch is as wide as the opening, 1.9 px more than the gate, and goes over into the
    post below it; its top lies 1 px under the opening's: a slanted wall leaves cells open above it, where anything that reaches
    higher would show."""
    mid, e = np.array([8 + 16 * math.sqrt(2), 15 - WIDE]), []
    foot = -16 - mid[1]                                         # the upright side's end, at the model's lowest
    for a, wide, s0, s1, deep in ((LEFT[0], RIM, -7.9, 2.1, STEP), (LEFT[0], 2, 1.5, 4.5, 2 * STEP), (LEFT[1], RIM, -7.5, 7.5, 2 * STEP), (LEFT[2], RIM, -7, 8, STEP), (-90.0, RIM, foot, foot + 5, 2 * STEP)):
        askew(e, mid, a, wide, s0, s1, deep, 'south north', 'rim')
    for a, s0, s1, deep in ((LEFT[0], -7, 7, -STEP), (LEFT[1], -7, 7, -2 * STEP), (LEFT[2], -7, 7, -STEP), (-90.0, foot, foot + 4, -2 * STEP)):
        askew(e, mid, a, 1, s0, s1, 0, 'down', 'under')
        askew(e, mid, a, 1, s0, s1, deep, 'south north', 'edge')
        e[-1].keep = True
    e.append(box(mid[0] - 7, mid[0], 15, 16, 8 - DEEP, 8 + DEEP, 'wall', 'south north up down', tag='edge'))
    for x0, x1, y0, y1 in [(-9, 7, 15, 16), (7, 23, 15, 16)] + level(mid, WIDE, -9, 8 - 8 * math.sqrt(2) - DEEP, 15, (*LEFT, -90.0)):
        e.append(box(x0, x1, y0, y1, 8 - DEEP, 8 + DEEP, 'wall', 'south north' + ' up' * (y1 == 16)))
        e[-1].tile, e[-1].slip = STONE, np.array([9.0, 0, 0])
    return finish('labyrinth_sky_arch_corner_diagonal', e)


def arch_post():
    """A block's height of the leg under it. It is drawn from the opening's own column, but the gate fills that: the block stands in
    the cell beside it. Most of it lies in the wall, so its ends lie a hair inside the block: the wall's top may be open."""
    x, e = 8 + 16 * math.sqrt(2) - WIDE, []
    for x0, x1, deep, faces, tag in ((x - RIM, x, DEEP + 2 * STEP, 'south north east', 'rim'), (x - RIM - 3, x - RIM, DEEP, 'south north', '')):
        for y0, y1, f in ((0, 16, faces), (15 - STEP, 16 - STEP, 'up'), (STEP, 1 + STEP, 'down')):
            e.append(box(x0, x1, y0, y1, 8 - deep, 8 + deep, 'wall', f, tag=tag))
            if not tag:
                e[-1].tile, e[-1].slip = STONE, np.array([RIM + 3 - x, 0, 0])
    return finish('labyrinth_sky_arch_post', e)


def finish(name, e):
    """One stone with the wall: no patches on it, no light row along the rim's outside, no dark one along its edge."""
    for q in e:
        q.seams = (True, True)
    t = Thing(name, e, 1, seed=31, extra=worn)
    t.soft = lambda cell, share: 0.0
    return t


def worn(P, L, N, tags):
    """The rim's edge, a texel wide, is rubbed lighter."""
    return np.where((np.abs(N[..., 2]) > 0.9) & ((tags == 'edge') | (tags == 'rim') & (L[..., 1] < -0.4)), 0.8, 0.0)


def round_corner(size, h):
    """The templates of a corner with a quarter round of size blocks at +x, +z, one for each of its cells: the one at the round's
    middle, the next to +x, the next to +z, the outermost. The bars' tops lie a hair under the boxes', and each other's."""
    r, depth, y, out = 16 * size, 6, 16 - h, []
    flat, w = round(r * T16, 3), round(2 * r * T16 + 0.04, 3)       # the sides meet at their very ends: what ran on past the next one showed as a line
    for cz, cx in ((0, 0), (0, 1), (1, 0), (1, 1))[:size * size]:
        els = []

        def el(a, b, faces, turn=None):
            d = {'from': [num(v) for v in a], 'to': [num(v) for v in b]}
            if turn:                                            # only what is level with the blocks round it takes their soft shade
                d['rotation'] = {'origin': [num((p + q) / 2) for p, q in zip(a, b)], 'axis': 'y', 'angle': turn}
                d['neoforge_data'] = {'ambient_occlusion': False}
            flush = {'north': a[2] == cz == 0, 'west': a[0] == cx == 0, 'down': True, 'up': h == 16}
            d['faces'] = {f: {'uv': [num(v) for v in uv], 'texture': '#end' if f in ('up', 'down') else '#side', **({'cullface': f} if not turn and flush.get(f) else {})} for f, uv in faces.items()}
            els.append(d)

        def block(x0, x1, z0, z1, east=False, south=False, step=''):
            f = {'up': [x0, z0, x1, z1], 'down': [x0, 16 - z1, x1, 16 - z0]}
            f |= {'west': [z0, y, z1, 16]} if x0 == cx == 0 else {}
            f |= {'north': [16 - x1, y, 16 - x0, 16]} if z0 == cz == 0 else {}
            f |= {'east': [16 - z1, y, 16 - z0, 16]} if east else {}
            f |= {'south': [x0, y, x1, 16]} if south else {}
            el((x0, 0, z0), (x1, h, z1), f)
            deep = 2 * STEP
            for end, a in (('up', h - deep), ('down', 0)) if step else ():      # step: the sides where the bars' ends lie lower.
                v = z1 - deep if end == 'up' else 16 - z1       # One saw in there: it is closed, lit and drawn like the end itself
                f = {'south': {'uv': [x0, v, x1, v + deep]}, 'east': {'uv': [x1 - deep, z0, x1, z1] if end == 'up' else [x1 - deep, 16 - z1, x1, 16 - z0], 'rotation': 90 if end == 'up' else 270}}
                els.append({'from': [num(x0), num(a), num(z0)], 'to': [num(x1), num(a + deep), num(z1)], 'shade_direction_override': end, 'neoforge_data': {'ambient_occlusion': False},
                            'faces': {k: {**f[k], 'uv': [num(q) for q in f[k]['uv']], 'texture': '#end'} for k in ('south', 'east') if k in step}})
        if size == 1:
            block(0, flat, 0, 16, south=True, step='east'), block(flat, 16, 0, flat, east=True, step='south'), block(flat, 11, flat, 11, step='south east')
        elif (cx, cz) == (0, 0):
            block(0, 16, 0, 16)
        elif cz == 0:
            block(0, 16, 0, flat, east=True, step='south'), block(0, 10, flat, 16, step='south east')
        elif cx == 0:
            block(0, flat, 0, 16, south=True, step='east'), block(flat, 16, 0, 10, step='south east')
        else:
            block(0, 6, 0, 6, step='south east')
        for i, a in enumerate((22.5, 45.0, 67.5)):
            x, z = ((r - depth / 2) * f(math.radians(a)) for f in (math.sin, math.cos))
            if (x // 16, z // 16) != (cx, cz) and size > 1:
                continue
            x, z, low, u = x - 16 * cx, z - 16 * cz, STEP * (1 + i % 2), int(i * (16 - w) // 2)
            el((x - w / 2, 0, z - depth / 2), (x + w / 2, h, z + depth / 2), {'south': [u, y, u + w, 16]}, a)
            el((x - w / 2, low, z - depth / 2), (x + w / 2, h - low, z + depth / 2), {'up': [u, 16 - depth, u + w, 16], 'down': [u, 0, u + w, depth]}, a)
        out.append({'parent': 'minecraft:block/block', 'textures': {'particle': '#side'}, 'elements': els})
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
    return [arch_corner(), arch_corner_diagonal(), arch_post()]


def shade(model):
    """What lies level with the blocks round it takes the game's soft shade, like them; what is turned cannot."""
    del model['ambientocclusion']
    for e in model['elements']:
        if 'rotation' in e or any(f['texture'] == '#0' for f in e['faces'].values()):
            e['neoforge_data'] = {'ambient_occlusion': False}


def files(ts):
    out = {f'textures/block/{t.name}.png': t.rgba for t in ts}
    for t, yaw in zip(ts, (0.0, 45.0)):
        out[f'models/block/{t.name}.json'] = m = t.grid([(0, 0, 0)], yaw)[(0, 0, 0)]
        shade(m)
        for e in m['elements'] if not yaw else ():              # nothing to draw where the next block closes it
            for f in ('up', 'west'):
                if f in e['faces']:
                    e['faces'][f]['cullface'] = f
    name = ts[0].name                                           # turn: the opening's middle lies that many eighths round from east, by way of north-east
    out[f'blockstates/{name}.json'] = {'variants': {f'turn={e}': {'model': f'mcslime:block/{ts[e % 2].name}', **({'y': y} if (y := -90 * (e // 2) % 360) else {})} for e in range(8)}}
    post, v = ts[2], {}                                         # facing: where the opening's own column stands; right: the wall is on that side of it
    for right, cell, first in ((False, (0, 0, 1), 0), (True, (-1, 0, 0), 1)):
        model = post.name + '_right' * right
        out[f'models/block/{model}.json'] = m = post.grid([cell], 45.0)[cell]
        shade(m)
        for e in m['elements']:
            for f in e['faces'].keys() & {'up', 'down'}:
                e['faces'][f]['cullface'] = f
        v |= {f'facing={f},right={str(right).lower()}': {'model': f'mcslime:block/{model}', **({'y': y} if (y := 90 * (i - first) % 360) else {})} for i, f in enumerate(('north', 'east', 'south', 'west'))}
    out[f'blockstates/{post.name}.json'] = {'variants': v}
    out[f'models/item/{post.name}.json'] = post.item(turn=(20, 25, 0))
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
    return out | {f'items/{k}.json': {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{k}'}} for k in (name, post.name, *ROUND)}


if __name__ == '__main__':
    ts, bad = things(), 0
    for t in ts:
        hits = len(flicker(t.bake().els))
        bad += hits
        print(f'{t.name}: {t.counts()[0]} elements, {t.counts()[1]} faces, atlas {t.tw}x{t.th}, {hits} faces that would flicker')
    if bad or save(files(ts)) and '--check' in sys.argv:
        raise SystemExit(1)
