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
                          the rim of a basin (D), where a corner is a step of one block. The stone slab is the coping on a round
                          parapet (the Terrarium's stage): it stands between labyrinth_sky_smooth_slab and takes that one's own texture
  made of   the wall's own stone. The walls are drawn in stones 4 blocks wide and 2 high (labyrinth_sky_smooth_ctm), so an arch
            corner that lies level with the wall shows the very stones of that wall (mcslime:position_tiled) and its joints run on to
            the arch. What stands askew or is round carries only the wall's rows: a light upper edge in every other row of blocks, a
            joint at the foot of the rows between. The arch's edge is worn light, on its front and round into the opening. The rim's
            corners take the copper band's own textures
  like      the voussoirs of a stone arch; a well's rounded coping
  frames    sky_material_refs/1d_button_room_door.jpg (the wall's joints run to the opening, its edge is rubbed pale), 3_tower_a_door_pipe.jpg
  vanilla   smooth_stone, stone_brick_stairs (light upper edge)

Usage: python -I docs/art_spec_v7/labyrinth/build_round_corners.py [--check]
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from sky_kit import ASSETS, El, STEP, T16, Thing, box, flicker, num, rot, save, tiled  # noqa: E402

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


def arch_corner(low):
    """Top left corner of an opening seen from the south, the opening's middle 32 px to the right of the cell's left side. Its flat
    stone lies level with the wall and is drawn and shaded like it. The rim stands 0.2 or 0.4 px out of the wall and runs on over
    the stone above the opening and beside it: a rim that lay back would show those blocks' edges as dark lines."""
    mid, e = np.array([R, -16.0]), []

    def bar(a, wide, long, deep, faces, tag, s=0.0, r=R, z=8.0):
        out, up = np.array([math.sin(math.radians(a)), math.cos(math.radians(a))]), np.array([math.cos(math.radians(a)), -math.sin(math.radians(a))])
        e.append(El((*(mid + out * (r + wide / 2) + up * s), z), (long, wide, deep), rot(z=-a), 'wall', faces, tag=tag))
    for i, a in enumerate(LEFT):
        stands = STEP * (2 - i % 2)
        bar(a, RIM, math.ceil(2 * (R + RIM) * T16), 16 + 2 * stands, 'south north', 'rim')
        bar(a, 1, math.ceil(2 * R * T16), 16, 'down', 'under')   # right through, so that several in a row leave no gap
        for z in (0.5 - stands, 15.5 + stands):                 # and on out to the rim's front, or from below one sees into the wall between
            bar(a, 1, math.ceil(2 * R * T16), 1, 'down', 'under', r=R + STEP, z=z)      # the two; a hair higher, for there the next one's lies
            e[-1].keep = True
    bar(0, RIM, 7, 16 + 2 * STEP, 'south north', 'rim', -3.5)    # half a stone over the opening's middle, half a one down its side
    bar(-90, RIM, 7, 16 + 2 * STEP, 'south north', 'rim', 3.5)
    for x0, x1, y0, y1 in level(mid, R, 0, 0):
        e.append(box(x0, x1, y0, y1, 0, 16, 'wall', 'south north' + ' up' * (y1 == 16 and x0 < 16) + ' west' * (x0 == 0 <= y0)))
        e[-1].tile = STONE
    return finish('labyrinth_sky_arch_corner', e, low, mid)


DEEP, WIDE = 5, 24 * math.sqrt(2)                               # at 45 degrees: half the panel's thickness, half the opening's width


def askew(e, mid, a, wide, s0, s1, deep, faces, tag):
    """A bar of the slanted opening's edge on its side at a degrees from upright, from s0 to s1 along it."""
    out, up = np.array([math.sin(math.radians(a)), math.cos(math.radians(a))]), np.array([math.cos(math.radians(a)), -math.sin(math.radians(a))])
    e.append(El((*(mid + out * (WIDE + wide / 2) + up * (s0 + s1) / 2), 8), (s1 - s0, wide, 2 * (DEEP + deep)), rot(z=-a), 'wall', faces, tag=tag))


def arch_corner_diagonal(low):
    """The same for an opening at 45 degrees, 3 cells that touch at their corners: a panel 10 px thick in the gate's plane, for the
    wall may stand on one side of it only. Its arch is as wide as the opening, 1.9 px more than the gate, and goes over into the
    post below it; its top lies 1 px under the opening's: a slanted wall leaves cells open above it, where anything that reaches
    higher would show."""
    mid, e = np.array([8 + 16 * math.sqrt(2), 15 - WIDE]), []
    foot = -16 - mid[1]                                         # the upright side's end, at the model's lowest
    for a, wide, s0, s1, deep in ((LEFT[0], RIM, -7.9, 2.1, 2 * STEP), (LEFT[0], 2, 1.5, 4.5, STEP), (LEFT[1], RIM, -7.5, 7.5, STEP), (LEFT[2], RIM, -7.5, 7.5, 2 * STEP), (-90.0, RIM, foot, foot + 5, STEP)):
        askew(e, mid, a, wide, s0, s1, deep, 'south north', 'rim')
    for a, s0, s1, deep in ((LEFT[0], -7, 7, 2 * STEP), (LEFT[1], -7, 7, STEP), (LEFT[2], -7, 7, 2 * STEP), (-90.0, foot, foot + 4, STEP)):
        askew(e, mid, a, 1, s0, s1, deep, 'down', 'under')      # as deep as the rim, so that they meet
        e[-1].true = True
    askew(e, mid, LEFT[0], 1, 4, 7, -STEP, 'south north', 'edge')      # the front where the rim has run out
    e.append(box(mid[0] - 7, mid[0], 15, 16, 8 - DEEP, 8 + DEEP, 'wall', 'south north up down', tag='edge'))
    for x0, x1, y0, y1 in [(-9, 7, 15, 16), (7, 23, 15, 16)] + level(mid, WIDE, -9, 8 - 8 * math.sqrt(2) - DEEP, 15, (*LEFT, -90.0)):
        e.append(box(x0, x1, y0, y1, 8 - DEEP, 8 + DEEP, 'wall', 'south north' + ' up' * (y1 == 16)))
        e[-1].tile, e[-1].slip = STONE, np.array([9.0, 0, 0])
    return finish('labyrinth_sky_arch_corner_diagonal', e, low, mid)


def arch_post(low):
    """A block's height of the leg under it. It is drawn from the opening's own column, but the gate fills that: the block stands in
    the cell beside it. Most of it lies in the wall, so its ends lie a hair inside the block: the wall's top may be open."""
    x, e = 8 + 16 * math.sqrt(2) - WIDE, []
    for x0, x1, deep, faces, tag in ((x - RIM, x, DEEP + STEP, 'south north east', 'rim'), (x - RIM - 3, x - RIM, DEEP, 'south north', '')):
        for y0, y1, f in ((0, 16, faces), (15 - STEP, 16 - STEP, 'up'), (STEP, 1 + STEP, 'down')):
            e.append(box(x0, x1, y0, y1, 8 - deep, 8 + deep, 'wall', f, tag=tag))
            if not tag:
                e[-1].tile, e[-1].slip = STONE, np.array([RIM + 3 - x, 0, 0])
    return finish('labyrinth_sky_arch_post', e, low)


LOW = '_low'                                                    # what stands in the wall's lower rows of blocks, those with a joint at their foot
PALE, RUBBED, JOINT = 3.1, 2.1, -1.9                            # tones over the stone's: two of the wall's light ones and its joints'


def finish(name, e, low, mid=None):
    """One stone with the wall: no patches on it but those that wear makes. low: its cell is in one of the wall's lower rows."""
    for q in e:
        q.seams = (True, True)
    t = Thing(name + LOW * low, e, 1, seed=31, extra=lambda P, L, N, tags: worn(P, L, N, tags, low, mid))
    t.soft = lambda cell, share: 0.0
    return t


def worn(P, L, N, tags, low, mid):
    """The opening's edge is rubbed light, in runs: on the front, and where it is a single panel also round the corner into the
    opening. The wall's joints go through it: across the arch where one meets it, else level. mid: the arch's middle; None for a
    post. level: it lies in the wall's own plane."""
    x, y, z, level = P[..., 0], P[..., 1], P[..., 2], mid is not None and mid[0] == R
    front, rim = np.abs(N[..., 2]) > 0.9, (tags == 'rim') | (tags == 'edge')
    if mid is None:
        along, across, joint = y, 8 + 16 * math.sqrt(2) - WIDE - x, y < 1 if low else np.zeros(x.shape, bool)
    else:
        a = np.degrees(np.arctan2(x - mid[0], y - mid[1]))
        off = np.radians(a - 22.5 * np.round(a / 22.5))         # from the middle of its bar
        along, across = np.radians(a) * R, np.hypot(x - mid[0], y - mid[1]) * np.cos(off) - (R if level else WIDE)
        end = np.where(tags == 'rim', 6, 5.5) + 0.5 * (not level)
        joint = (L[..., 0] > end) & (np.abs(a + 57) < 6) if low else y < -15      # the lowest bar's upper end. It lies on the middle one's, and the
        #                                                       game sees its inside as a side, which has the wall's rows; a 45 degree one's may be a lower face
    run = lambda n, k: np.abs(np.sin(np.floor((along + 200 + k) / n) * 12.9898 + 4.1 * k) * 43758.5453) % 1.0      # 0 to 1, one for every n px along the edge
    out = np.where(rim & front & (across < 1), np.where(run(4, 0) < 0.6, PALE, RUBBED), 0.0)
    out = np.where(rim & front & (across >= 1) & (across < 2), np.where(run(5, 2) < 0.45, RUBBED, 0.6), out)
    if level:                                                   # the blocks under it have no worn edge: it fades out over them
        return np.where(joint & (rim | (tags == 'under')), JOINT, np.minimum(out, 0.6 + 0.35 * (y + 16)))
    inside = ~front & ((tags == 'under') | (tags == 'rim')) & (np.abs(N[..., 1]) < 0.99)
    out = np.where(inside & (np.abs(z - 8) > np.abs(z - 8).max(initial=0, where=inside) - 0.9), np.where(run(5, 7) < 0.7, RUBBED, 0.6), out)
    return np.where(joint & (rim | (tags == 'under')), JOINT, out)


def round_corner(size, h, strips=None):
    """The templates of a corner with a quarter round of size blocks at +x, +z, one for each of its cells: the one at the round's
    middle, the next to +x, the next to +z, the outermost. The bars' tops lie a hair under the boxes', and each other's.
    strips: the column of the texture at which each of the three bars begins."""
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
            x, z, low, u = x - 16 * cx, z - 16 * cz, STEP * (1 + i % 2), strips[i] if strips else int(i * (16 - w) // 2)
            el((x - w / 2, 0, z - depth / 2), (x + w / 2, h, z + depth / 2), {'south': [u, y, u + w, 16]}, a)
            el((x - w / 2, low, z - depth / 2), (x + w / 2, h - low, z + depth / 2), {'up': [u, 16 - depth, u + w, 16], 'down': [u, 0, u + w, depth]}, a)
        out.append({'parent': 'minecraft:block/block', 'textures': {'particle': '#side'}, 'elements': els})
    return out


def whole(size, h, maps, strips=None):
    """All of it in one model as small as an item, the round edge to the front."""
    els = []
    for part, m in enumerate(round_corner(size, h, strips)):
        at = np.array([part % 2, 0, part // 2]) * 16
        for e in m['elements']:
            if e.get('shade_direction_override') == 'up':       # what closes the steps in the top: an item is lit by its normals, there they are dark dashes
                continue
            small = lambda v: [num(c, 4) for c in (np.array(v) + at) / size + (0, 8 - 8 / size, 0)]
            turn = {'rotation': e['rotation'] | {'origin': small(e['rotation']['origin'])}} if 'rotation' in e else {}
            els.append({'from': small(e['from']), 'to': small(e['to']), **turn, 'faces': {f: {k: v for k, v in d.items() if k != 'cullface'} for f, d in e['faces'].items()}})
    return {'parent': 'minecraft:block/block', 'textures': {'particle': maps['side'], **maps}, 'display': {'gui': {'rotation': [30, 315, 0], 'translation': [0, 0, 0], 'scale': [0.625, 0.625, 0.625]}}, 'elements': els}


WALL_SHEET = 'labyrinth_sky_smooth_ctm'                         # 8 x 8 blocks of the wall, one place in it for every place in the world


def plain():
    """16 x 16 px out of the middle of one of the wall's big stones, its colour without a joint; the same as the top of a stone and as its foot."""
    a = np.array(Image.open(ASSETS / f'textures/block/{WALL_SHEET}.png').convert('RGBA'))
    top, foot = (a[y:y + 16, 40:56].copy() for y in (32, 48))
    return {STONE: a[40:56, 44:60].copy(), STONE + '_top': top, STONE + LOW: foot}


STONE, BAND = 'labyrinth_sky_round_corner', 'labyrinth_sky_copper_band'
ROUND = {f'{base}_{kind}_corner{slab}': (size, h, base, side, end) for size, kind in ((1, 'round'), (2, 'wide_round'))
         for base, slab, h, side, end in (('labyrinth_sky', '', 16, STONE + '_top', STONE), (BAND, '', 16, BAND, BAND + '_top'), (BAND, '_slab', 8, BAND, BAND + '_slab_top'))}
SLAB, PLAIN = STONE + '_slab', 'labyrinth_sky_smooth'           # the plain slab's texture has a dark right edge, 2 px: no bar may show it, it would look
ROUND[SLAB], STRIPS = (1, 8, 'labyrinth_sky', PLAIN, PLAIN), {SLAB: (0, 4, 7)}      # like a joint in the middle of the round


def things():
    """Each twice: for the wall's upper rows of blocks and for its lower ones."""
    return [f(low) for f in (arch_corner, arch_corner_diagonal, arch_post) for low in (False, True)]


def rows(high, low):
    """A block state that shows one thing in the wall's upper rows of blocks and another in its lower ones."""
    return {'type': 'mcslime:position_tiled', 'size': 2, 'tiles': [high, high, low, low]}


def laid(t, model, i=None):
    """The model's stone, up to here drawn as single blocks, laid as the wall's. i: the place in the wall's sheet, counted as mcslime:
    position_tiled does; without it the stone takes only the wall's rows."""
    low = t.name.endswith(LOW)
    for e, j in zip(t.els, model['elements']):
        for f, d in j['faces'].items() if e.tile else ():
            dx, dy, dz = (int(v) for v in np.floor((e.c + e.slip) / 16))
            if f in ('up', 'down'):
                continue
            if i is None:
                d['texture'] = '#3' if low == (dy % 2 == 0) else '#2'
                continue
            u, v = (i % 8 + {'south': dx, 'north': -dx, 'west': dz, 'east': -dz}[f]) % 8, (i // 8 - dy) % 8
            d['uv'], d['texture'] = [num(2 * k + q / 8, 4) for k, q in zip((u, v, u, v), tiled(e, f))], '#2'
    used = {d['texture'][1:] for j in model['elements'] for d in j['faces'].values()} | {'particle'}
    maps = model['textures'] | ({'2': f'mcslime:block/{WALL_SHEET}'} if i is not None else {'2': f'mcslime:block/{STONE}_top', '3': f'mcslime:block/{STONE}{LOW}'})
    model['textures'] = {k: v for k, v in sorted(maps.items()) if k in used}
    return model


def shade(model):
    """What lies level with the blocks round it takes the game's soft shade, like them; what is turned cannot."""
    del model['ambientocclusion']
    for e in model['elements']:
        if 'rotation' in e or any(f['texture'] == '#0' for f in e['faces'].values()):
            e['neoforge_data'] = {'ambient_occlusion': False}


BRONZE = 'labyrinth_terrarium_bronze_band'                             # paint_terrarium_bronze.py
ROUND[BRONZE + '_round_corner'] = 1, 16, BRONZE, BRONZE, BRONZE + '_top'


def files(ts):
    out = {f'textures/block/{t.name}.png': t.rgba for t in ts} | {f'textures/block/{k}.png': v for k, v in plain().items()}
    straight, askew, post = ts[:2], ts[2:4], ts[4:]
    name, at = straight[0].name, lambda m, y: {'model': f'mcslime:block/{m}', **({'y': y % 360} if y % 360 else {})}
    for i in range(64):                                         # one for every place in the wall's sheet
        t = straight[i // 8 % 2]
        out[f'models/block/{name}/{i}.json'] = m = t.grid([(0, 0, 0)])[(0, 0, 0)]
        shade(m)
        laid(t, m, i)
        for e in m['elements']:                                 # nothing to draw where the next block closes it
            for f in e['faces'].keys() & {'up', 'west'}:
                e['faces'][f]['cullface'] = f
    for t in askew:
        out[f'models/block/{t.name}.json'] = m = t.grid([(0, 0, 0)], 45.0)[(0, 0, 0)]
        shade(m)
        laid(t, m)
    v = {}                                                      # turn: the opening's middle lies that many eighths round from east, by way of north-east
    for turn in range(8):
        y = -90 * (turn // 2)
        v[f'turn={turn}'] = rows(*(at(t.name, y) for t in askew)) if turn % 2 else {'type': 'mcslime:position_tiled', 'size': 8, 'tiles': [at(f'{name}/{i}', y) for i in range(64)]}
    out[f'blockstates/{name}.json'] = {'variants': v}
    v = {}                                                      # facing: where the opening's own column stands; right: the wall is on that side of it
    for right, cell, first in ((False, (0, 0, 1), 0), (True, (-1, 0, 0), 1)):
        both = [t.name + '_right' * right for t in post]
        for t, model in zip(post, both):
            out[f'models/block/{model}.json'] = m = t.grid([cell], 45.0)[cell]
            shade(m)
            laid(t, m)
            for e in m['elements']:
                for f in e['faces'].keys() & {'up', 'down'}:
                    e['faces'][f]['cullface'] = f
        v |= {f'facing={f},right={str(right).lower()}': rows(*(at(m, 90 * (i - first)) for m in both)) for i, f in enumerate(('north', 'east', 'south', 'west'))}
    post = post[0]
    out[f'blockstates/{post.name}.json'] = {'variants': v}
    out[f'models/item/{post.name}.json'] = post.item(13.0, (20, 25, 0))
    for (size, h) in {v[:2]: 0 for v in ROUND.values()}:
        out |= {f'models/block/round_corner_{size}{"_slab" * (h == 8)}_{k}.json': m for k, m in enumerate(round_corner(size, h))}
    for k, (size, h, _, side, end) in ROUND.items():
        maps, v = {'side': f'mcslime:block/{side}', 'end': f'mcslime:block/{end}'}, {}
        for part in range(size * size):
            model, parent = k + f'_{part}' * (size > 1), f'mcslime:block/round_corner_{size}{"_slab" * (h == 8)}_{part}'
            out[f'models/block/{model}.json'] = {'parent': parent, 'textures': maps}
            if k in STRIPS:
                m = round_corner(size, h, STRIPS[k])[part]
                out[f'models/block/{model}.json'] = m | {'textures': m['textures'] | maps}
            if end == STONE:                                    # the wall's stone goes in rows
                out[f'models/block/{model}{LOW}.json'] = {'parent': parent, 'textures': maps | {'side': f'mcslime:block/{STONE}{LOW}'}}
            for i, f in enumerate(('east', 'south', 'west', 'north')):
                both = [{'model': f'mcslime:block/{m}', **({'y': 90 * i, 'uvlock': True} if i else {})} for m in (model, model + LOW)]
                v[f'facing={f}' + f',part={part}' * (size > 1)] = rows(*both) if end == STONE else both[0]
        out[f'blockstates/{k}.json'] = {'variants': v}
        out[f'models/item/{k}.json'] = whole(size, h, maps, STRIPS.get(k))
    out[f'models/item/{name}.json'] = straight[0].item(13.0, (-18, -28, 0))         # 13 px: turned, its corners stay in the slot
    return out | {f'items/{k}.json': {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{k}'}} for k in (name, post.name, *ROUND)}


if __name__ == '__main__':
    ts, bad = things(), 0
    for t in ts:
        hits = len(flicker(t.bake().els))
        bad += hits
        print(f'{t.name}: {t.counts()[0]} elements, {t.counts()[1]} faces, atlas {t.tw}x{t.th}, {hits} faces that would flicker')
    if bad or save(files(ts)) and '--check' in sys.argv:
        raise SystemExit(1)
