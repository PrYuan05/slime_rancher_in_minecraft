"""餘燼山谷迷宮入口（ev_labyrinth_gate_v2）要用、模組裡還沒有的六件：大圓拱、外牆的圓框、浮空歪石、枯樹、鐘乳石尖、粗紅藤。

繪製前設定卡
1. 這是什麼（尺寸都是 SR2 zoneGorgeGateTransfer 的模型 × 70%，1 m = 11.2 px）
     labyrinth_lilac_arch       labyBlock_Arch_C   隧道裡一圈圈的圓石拱：內寬 9 格、外寬 13 格、厚 2 格，半圓分 9 段；拱腳用一般方塊往下接
     labyrinth_wine_ring        外牆圓龕一層層的邊   酒紅石的半圓框，四種大小：三層圓龕的邊（半徑 5.5、8.25、11 格）和小門洞（2.6 格）
     labyrinth_floating_stone   labyBlock_CurvedBlock01、02   大廳裡浮在半空、歪著的方石，磨圓的邊，約 1.6 格
     ember_dead_tree            magmaTree02        沒有葉子的焦黑枯樹，約 5 格寬、11 格高，枝條往上翹
     ember_stalactite           CaveStal01、02     洞頂岩石往下收的尖端，2 格長；上面粗的部分用岩石方塊疊
     ember_red_vine             decoFieldsVines07_Red   大廳裡從洞頂扭到平台邊的粗藤莖，粗約半格，貼著小葉；整條沿一條平滑的曲線，每半格一節，接縫藏在下一節裡
2. 特性：拱和浮石是迷宮的淡紫石磚，邊緣磨亮，內緣一道酒紅石；樹是焦木，幾乎全黑、邊緣一點暗紫；鐘乳石和洞頂同一種深紫岩；藤莖暗紅、葉尖亮紅。都不發光。
3. 現實參照：羅馬拱的楔形石；火災後的枯木；石灰岩洞的鐘乳石。
4. 原版基準：block/stone_bricks 的磨亮上緣；block/pointed_dripstone 的收尖比例。
色階直接取自模組已有的貼圖：labyrinth_lilac_brick、labyrinth_wine_brick、ev_charwood_log、ember_boulder_rock_dark_violet、ember_red_shrub。
圓的、斜的都用斜放元素，不用階梯。

    python -I docs/art_spec_v7/ember_gate/build_gate_parts.py [--check]
"""
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / 'docs/art_spec_v7/labyrinth'))
import sky_kit as kit  # noqa: E402
from sky_kit import ASSETS, El, Thing, box, flicker, rot, save  # noqa: E402

JAVA = ROOT / 'src/main/java/com/pryuan/mcslime/block/EmberGatePartsData.java'
BAD = []


def ramp(name, n=9, lo=0.0, hi=1.0):
    """A texture's own colours from dark to light, n of them."""
    im = np.array(Image.open(ASSETS / f'textures/block/{name}.png').convert('RGB')).reshape(-1, 3)[:256] / 255
    im = im[np.argsort(im @ (0.3, 0.59, 0.11), kind='stable')]
    at = np.linspace(lo, hi, n) * (len(im) - 1)
    return [tuple(im[max(0, int(a) - 3):int(a) + 4].mean(0)) for a in at]


def made(name, els, main, other=None, off=0.0, seed=1, extra=None):
    """Baked with those textures' colours in place of the kit's stone and metal."""
    was = dict(kit.MATS)
    kit.MATS['stone'] = (ramp(main), off, 0.0, 1.4, 0.6)
    if other:
        kit.MATS['metal'] = (ramp(other), 0.3, 0.0, 1.0, 0.3)
    try:
        bad = flicker(els)
        if bad:
            BAD.append(f'{name}: {len(bad)} faces flicker {[(b, els[b[0]].c.round(2).tolist(), els[b[2]].c.round(2).tolist()) for b in bad[:4]]}')
        return Thing(name, els, seed=seed, extra=extra).bake()
    finally:
        kit.MATS.clear()
        kit.MATS.update(was)


# ---------------------------------------------------------------- the round arch: 9 bars of a half circle

R0, R1, DEEP = 72.2, 103.8, 32.0                                  # px; its legs' blocks reach from 72 to 104


def arch():
    long = math.ceil(2 * R1 * math.tan(math.radians(11.25)))
    joint = lambda P, L, N, tags: np.where((np.abs(np.abs(L[..., 0]) - 0.5) < 0.6) & (tags == 'stone'), -1.7, 0.0) - np.where((np.abs(L[..., 0]) > long / 2 - 1.1) & (tags == 'stone'), 1.3, 0.0)
    whole = [El((8, 8, 8), (long, R1 - R0, DEEP - 0.6), None, 'stone', 'north south east west up down', tag='stone'),
             El((8, 8 - (R1 - R0) / 2 + 2.2, 8), (long - 13, 5, DEEP), None, 'metal', 'north south east west up down', tag='band')]
    t = made('labyrinth_lilac_arch', whole, 'labyrinth_lilac_brick', 'labyrinth_wine_brick', 1.0, 5, joint)
    out, parts, mid = {f'textures/block/{t.name}.png': t.rgba}, [], (R0 + R1) / 2
    for i in range(9):
        a = 22.5 * (i - 4)
        turn, at = rot(z=-a), np.array([8 + mid * math.sin(math.radians(a)), mid * math.cos(math.radians(a)), 15.5])   # half a px proud of its legs' faces
        cell = np.floor(at / 16).astype(int)
        cell[2] = 0
        els = []
        for n, e in enumerate(t.els):
            thin = 0.25 * (i % 2) * 2                              # every other bar a hair thinner, so that no two fronts lie in one plane
            q = El(at + turn @ (e.c - 8), 2 * e.h - np.array([0, 0.1 * (i % 2), thin]), turn, e.mat, ' '.join(e.faces))
            j = q.json(tuple(cell))
            if min(j['from'] + j['to']) < -16 or max(j['from'] + j['to']) > 32:
                j = kit.within(j)
                if j is None:
                    raise SystemExit(f'arch: no room for bar {i}')
            j['faces'] = {f: {'uv': t.uv[(n, f)], 'texture': '#0'} for f in e.faces}
            els.append(j)
        out[f'models/block/{t.name}/{i}.json'] = {'ambientocclusion': False, 'textures': t.maps(), 'elements': els}
        parts.append(cell.tolist())
    out[f'blockstates/{t.name}.json'] = {'variants': {f'axis={x},part={i}': {'model': f'mcslime:block/{t.name}/{i}', **({'y': 90} if x == 'z' else {})} for x in 'xz' for i in range(9)}}
    return t, out, parts


# ---------------------------------------------------------------- the round rims of the wall's niche

# inner and outer radius in blocks, how many bars to the half circle, how deep (the first 3 px stand out of the wall)
RIMS = ((4.75, 6.2, 13, 35), (7.5, 8.95, 17, 35), (10.25, 11.75, 21, 35), (2.55, 3.75, 9, 19))


def rims():
    out, all_cells, states, things = {}, [], {}, []
    for size, (r0, r1, n, deep) in enumerate(RIMS):
        step = 180 / (n - 1)
        long, thick, mid = math.ceil(2 * r1 * 16 * math.tan(math.radians(step / 2))), round((r1 - r0) * 16), (r0 + r1) * 8
        joint = lambda P, L, N, tags: np.where(np.abs(L[..., 0]) > long / 2 - 1.1, -1.5, 0.0) + np.where(np.abs(L[..., 1]) > thick / 2 - 1.6, 0.9, 0.0) - np.where(np.abs(np.abs(L[..., 1]) - thick / 2 + 3.4) < 0.6, 1.2, 0.0)
        t = made(f'labyrinth_wine_ring_{size}', [El((8, 8, 8), (long, thick, deep), None, 'stone', 'north east west up down')], 'labyrinth_wine_brick', off=0.5, seed=20 + size, extra=joint)
        things.append(t)
        out[f'textures/block/labyrinth_wine_ring/{size}.png'] = t.rgba
        tex = {k: f'mcslime:block/labyrinth_wine_ring/{size}' for k in ('0', 'particle')}
        cells = []
        for i in range(n):
            a = step * (i - (n - 1) / 2)
            at = np.array([8 + mid * math.sin(math.radians(a)), 8 + mid * math.cos(math.radians(a)), deep / 2 - 3])
            q = El(at, (long, thick - 0.2 * (i % 2), deep - 0.3 * (i % 2)), rot(z=-a), 'stone', 'north east west up down')
            first = np.floor(at / 16).astype(int)
            best = None
            for dx, dy in ((0, 0), (0, -1), (1, 0), (-1, 0), (0, 1), (1, -1), (-1, -1), (1, 1), (-1, 1)):
                cell = (int(first[0]) + dx, int(first[1]) + dy, 0)
                j = q.json(cell)
                if best is None and min(j['from'] + j['to']) >= -16 and max(j['from'] + j['to']) <= 32 and list(cell[:2]) not in cells:
                    best = cell, j
            if best is None:
                raise SystemExit(f'rim {size}: no room for bar {i}')
            j = best[1]
            j['faces'] = {f: {'uv': t.uv[(0, f)], 'texture': '#0'} for f in q.faces}
            out[f'models/block/labyrinth_wine_ring/{size}_{i}.json'] = {'ambientocclusion': False, 'textures': tex, 'elements': [j]}
            cells.append(list(best[0][:2]))
        for i in range(21):
            states[f'part={i},size={size}'] = {'model': f'mcslime:block/labyrinth_wine_ring/{size}_{min(i, n - 1)}'}
        all_cells.append(cells)
    out['blockstates/labyrinth_wine_ring.json'] = {'variants': states}
    return things, out, all_cells


# ---------------------------------------------------------------- a stone afloat

def stone():
    turn = rot(x=27, z=19)
    els = [El((8, 8, 8), s, turn, 'stone') for s in ((26, 20, 19.2), (19.2, 26, 20), (20, 19.2, 26))]
    worn = lambda P, L, N, tags: np.where(np.abs(L).max(-1) > 12.4, 0.7, -0.8) + 0.8 * N[..., 1]
    t = made('labyrinth_floating_stone', els, 'labyrinth_lilac_brick', off=-0.2, seed=9, extra=worn)
    out = {f'textures/block/{t.name}.png': t.rgba, f'models/item/{t.name}.json': t.item(), f'items/{t.name}.json': item(t.name)}
    for (k, _), m in t.models().items():
        out[f'models/block/{t.name}/{k}.json'] = m
    out[f'blockstates/{t.name}.json'] = {'variants': {f'tilt={k}': {'model': f'mcslime:block/{t.name}/{k}'} for k in range(4)}}
    return t, out


def item(name):
    return {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{name}'}}


# ---------------------------------------------------------------- the dead tree

def limb(pts, w0, w1):
    """Bars along a line of points (px from the trunk's foot), thinner to the end; each a little into the last."""
    out = []
    pts = [np.array(p, float) for p in pts]
    total, gone = sum(np.linalg.norm(b - a) for a, b in zip(pts, pts[1:])), 0.0
    for a, b in zip(pts, pts[1:]):
        d = b - a
        ln = np.linalg.norm(d)
        w = max(1, round(w0 + (w1 - w0) * (gone + ln / 2) / total))
        gone += ln
        d /= ln
        side = np.cross(d, (0, 0, 1)) if abs(d[2]) < 0.8 else np.cross(d, (1, 0, 0))
        side /= np.linalg.norm(side)
        m = np.column_stack([side, d, np.cross(side, d)])
        whole = math.ceil(ln + w * 0.5)                           # it runs on into the next one's foot
        n = math.ceil(whole / 30)
        at = [round(whole * k / n) for k in range(n + 1)]
        for s0, s1 in zip(at, at[1:]):
            out.append(El(a + d * (s0 + s1) / 2 + (8, 0, 8), (w, s1 - s0, w), m, 'stone'))
    return out


def tree():
    # traced from magmaTree02 at 70 %: a trunk that leans one way and back, arms on alternate sides that turn up
    els = limb([(0, 0, 0), (3, 30, -2), (-4, 62, 3), (2, 96, 0), (-3, 130, 4), (1, 172, 1)], 9, 2)
    els += limb([(2, 40, -1), (20, 50, 4), (30, 74, 8), (29, 100, 12)], 5, 2)
    els += limb([(24, 60, 6), (38, 72, 0), (42, 92, -4)], 3, 1)
    els += limb([(-3, 60, 3), (-20, 72, -4), (-31, 96, -8), (-30, 124, -7)], 5, 2)
    els += limb([(-26, 85, -6), (-39, 96, -2), (-43, 114, 1)], 3, 1)
    els += limb([(0, 84, 1), (4, 96, 20), (0, 118, 30), (3, 140, 31)], 4, 1)
    els += limb([(1, 100, 0), (-5, 110, -18), (0, 132, -28), (-3, 150, -29)], 4, 1)
    els += limb([(-2, 122, 3), (14, 134, 6), (20, 154, 3)], 3, 1)
    els += limb([(-1, 140, 4), (-13, 150, 0), (-17, 168, -3)], 3, 1)
    for a in (20, 110, 200, 290):                                  # its roots
        c, s = math.cos(math.radians(a)), math.sin(math.radians(a))
        els += limb([(2 * c, 7, 2 * s), (9 * c, 2.5, 9 * s), (15 * c, 0.5, 15 * s)], 5, 3)
    grain = lambda P, L, N, tags: 0.9 * np.sin(P[..., 1] * 0.35 + np.round(L[..., 0]) * 2.1) - 0.6
    t = made('ember_dead_tree', els, 'ev_charwood_log', off=-0.6, seed=3, extra=grain)
    cells = sorted({tuple(np.floor(e.c / 16).astype(int).tolist()) for e in t.els}, key=lambda c: (c[1], abs(c[0]) + abs(c[2]), c))
    grid = t.grid(cells)
    cells = [c for c in cells if grid[c]['elements']]
    out = {f'textures/block/{t.name}.png': t.rgba, f'models/item/{t.name}.json': t.item(), f'items/{t.name}.json': item(t.name)}
    for i, c in enumerate(cells):
        out[f'models/block/{t.name}/{i}.json'] = grid[c]
    turn = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    out[f'blockstates/{t.name}.json'] = {'variants': {f'facing={f},part={i}': {'model': f'mcslime:block/{t.name}/{i}', **({'y': y} if y else {})} for f, y in turn.items() for i in range(len(cells))}}
    return t, out, cells


# ---------------------------------------------------------------- the end of a stalactite

def stalactite():
    els, y = [], 16.0
    for w, h, off in ((13, 7, 0), (10, 8, 1), (7, 7, -1), (4, 6, 0.8), (2, 4, 0.9)):
        c = np.array([8 + off, y - h / 2, 8 - off / 2])
        els += [El(c, (w, h, w), rot(y=11), 'stone', 'north south east west down'), El(c + (0, 0.25, 0), (w, h - 0.7, w), rot(y=56), 'stone', 'north south east west down')]
        y -= h - 0.4
    t = made('ember_stalactite', els, 'ember_boulder_rock_dark_violet', off=0.3, seed=7, extra=lambda P, L, N, tags: 0.05 * (P[..., 1] - 2))
    out = {f'textures/block/{t.name}.png': t.rgba, f'models/item/{t.name}.json': t.item(), f'items/{t.name}.json': item(t.name)}
    out[f'models/block/{t.name}.json'] = t.models((0.0,))[(0, 0)]
    out[f'blockstates/{t.name}.json'] = {'variants': {'': [{'model': f'mcslime:block/{t.name}', **({'y': y} if y else {})} for y in (0, 90, 180, 270)]}}
    return t, out


# ---------------------------------------------------------------- the thick red vines, each along one smooth line

# where each goes, from the roof to the pit {u past the wall's face, h over the floor, w to the right}, in blocks as in EmberGateRuins
VINES = (((60, 11, -9.1), (59.5, 5.8, -8), (60.7, 2.7, -6.8), (62.2, 1.2, -6.4), (63.5, -.4, -6.6), (64.5, -2.6, -7.6), (65, -7, -8.4)),
         ((74.5, 11, 5.6), (72.8, 5.4, 7.3), (71.9, 2.7, 8), (69, 1, 7), (66, .1, 6.6), (63, -1.3, 6.4), (61.5, -4, 7)),
         ((74.5, 11, -4.6), (76, 5.6, -5.4), (76.5, 2.2, -7.2), (77, -.6, -9.2), (75.5, -3.7, -10.4), (74.5, -8, -11)),
         ((90.5, 14, 6), (90.4, 8.8, 6.6), (92.8, 6, 6.6), (94.3, 2.8, 6.4), (95.1, .8, 6.6), (97.5, -1.8, 9)),
         ((104.2, 13, -8.3), (104.6, 7.5, -8.5), (104.6, 3.4, -9.1), (103.6, .6, -8.8), (101.5, -1.6, -9.6)))
# cells on their way that are wall or floor already {u, h, w}; LabyrinthGatewayTest says when one is missing
ROCK = {(59, 10, -9), (59, 11, -9), (74, 9, -5), (74, 9, -4), (74, 10, -5), (74, 10, -4), (74, 10, 5), (74, 10, 6), (74, 11, -5), (74, 11, -4),
        (74, 11, 5), (74, 11, 6), (75, -5, -10), (75, -4, -10), (75, 9, -5), (75, 10, -5), (76, -4, -10), (90, 13, 6), (90, 14, 6), (95, -1, 8),
        (96, -2, 8), (96, -2, 9), (96, -1, 8), (96, -1, 9), (97, -3, 9), (97, -2, 9), (97, -1, 9), (105, 5, -8)}
STEP, LIGHT = 7.0, 5                                              # px from joint to joint; tones by how far a face looks up


def curve(pts, v):
    """The line through the points in px of the template (x, y, z): a round bend at each, a slow sway to both sides between them, a joint every STEP px."""
    p = np.array([((0.5 - w) * 16, h * 16, u * 16) for u, h, w in pts])
    along = lambda q: np.r_[0, np.cumsum(np.linalg.norm(np.diff(q, axis=0), axis=1))]
    knots = np.sqrt(np.linalg.norm(np.diff(p, axis=0), axis=1))    # centripetal, so that it never loops at a near pair
    t = np.r_[0, np.cumsum(knots)]
    slope = np.gradient(p, t, axis=0)
    q = []
    for i in range(len(p) - 1):
        f = np.linspace(0, 1, 60, endpoint=False)[:, None]
        h = t[i + 1] - t[i]
        q.append((1 + 2 * f) * (1 - f) ** 2 * p[i] + f * (1 - f) ** 2 * h * slope[i] + f * f * (3 - 2 * f) * p[i + 1] + f * f * (f - 1) * h * slope[i + 1])
    q = np.vstack(q + [p[-1:]])
    s = along(q)
    q = np.column_stack([np.interp(np.arange(0, s[-1], 1.0), s, q[:, k]) for k in range(3)])
    s = np.arange(len(q))
    fade = np.clip(np.minimum(s, s[-1] - s) / 40, 0, 1)
    d = np.gradient(q, axis=0)
    d /= np.linalg.norm(d, axis=1)[:, None]
    a = np.cross(d, (0.3, 0.2, 0.93) if abs(d[:, 1]).mean() > 0.6 else (0, 1, 0))
    a /= np.linalg.norm(a, axis=1)[:, None]
    b = np.cross(d, a)
    q = q + (fade * 7 * np.sin(s / 17 + 1.7 * v))[:, None] * a + (fade * 4 * np.sin(s / 23 + 2.9 * v + 1))[:, None] * b
    k = np.hanning(25)[1:-1]                                      # what is left of a corner
    wide = np.pad(q, ((11, 11), (0, 0)), 'reflect', reflect_type='odd')
    q = np.column_stack([np.convolve(wide[:, c], k / k.sum(), 'valid') for c in range(3)])
    s = along(q)
    return np.column_stack([np.interp(np.linspace(0, s[-1], round(s[-1] / STEP) + 1), s, q[:, k]) for k in range(3)])


def vines():
    protos = []                                                   # one face a tone; a length takes the one that its own faces' light asks for
    for tone in range(LIGHT):
        for v in range(3):
            protos.append(El((40 * v, 40 * tone, 0), (18, 14, 2), None, 'stone', 'north', tag=f'stem{tone}'))
        protos.append(El((160, 40 * tone, 0), (9, 9, 2), None, 'metal', 'north', tag=f'leaf{tone}'))
    for e in protos:
        e.seams = (True, True)

    def look(P, L, N, tags):
        tone = np.zeros(tags.shape)
        for t in range(LIGHT):
            tone[(tags == f'stem{t}') | (tags == f'leaf{t}')] = 0.75 * (t - (LIGHT - 1) / 2)
        streak = 0.7 * np.sin(L[..., 0] * 1.25 + 0.5 * np.sin(L[..., 1] * 0.45 + P[..., 0] * 0.05))
        leaf = np.char.startswith(tags.astype(str), 'leaf')
        return 0.8 + tone + np.where(leaf, 0.9 - 0.12 * np.abs(L[..., 1]), streak)

    t = made('ember_red_vine', protos, 'ember_red_shrub', 'ember_red_shrub', 1.7, 13, look)
    at = {e.tag + ('' if e.tag[0] == 'l' else str(n % 4)): t.uv[(n, 'north')] for n, e in enumerate(t.els)}
    out, states, cells = {f'textures/block/{t.name}.png': t.rgba}, {}, []
    count, sharpest = 0, 0
    for v, pts in enumerate(VINES):
        q, rng = curve(pts, v), np.random.default_rng(40 + v)
        parts, side, n = {}, np.array([1.0, 0, 0]), len(q) - 1

        def put(e, wide, tag, wall):
            nonlocal count
            cell = tuple(np.floor(e.c / 16).astype(int).tolist())
            if (cell[2], cell[1], -cell[0]) in ROCK:               # its middle is in the wall: the nearest open cell draws what shows of it
                near = [tuple(int(cell[k] + o[k]) for k in range(3)) for o in np.ndindex(3, 3, 3) for o in [np.array(o) - 1]]
                near = [c for c in near if (c[2], c[1], -c[0]) not in ROCK and np.linalg.norm(np.clip(e.c, np.array(c) * 16, np.array(c) * 16 + 16) - e.c) < wall]
                if not near:
                    return
                cell = min(near, key=lambda c: np.linalg.norm(np.array(c) * 16 + 8 - e.c))
            j = e.json(cell)
            if min(j['from'] + j['to']) < -16 or max(j['from'] + j['to']) > 32:
                raise SystemExit(f'vine {v}: a length reaches too far')
            for f in e.faces:
                axis = {'east': 0, 'west': 0, 'up': 1, 'down': 1, 'south': 2, 'north': 2}[f]
                normal = e.m[:, axis] * (1 if f in ('east', 'up', 'south') else -1)
                tone = int(np.clip(round((LIGHT - 1) * (0.5 + 0.42 * normal[1] + 0.12 * normal[2])), 0, LIGHT - 1))
                x0, y0, x1, y1 = at[f'{tag}{tone}' + ('' if tag == 'leaf' else str(wide))]
                a, b = [2 * e.h[k] for k in {0: (2, 1), 1: (0, 2), 2: (0, 1)}[axis]]
                a, b = min(a, (x1 - x0) * t.tw / 16), min(b, (y1 - y0) * t.th / 16)
                dx = ((x1 - x0) - a * 16 / t.tw) / 2
                j['faces'][f] = {'uv': [kit.num(k, 4) for k in (x0 + dx, y0, x0 + dx + a * 16 / t.tw, y0 + b * 16 / t.th)], 'texture': '#0'}
            parts.setdefault(cell, []).append(j)
            count += 1

        for i in range(n):
            d = q[i + 1] - q[i]
            ln = np.linalg.norm(d)
            d /= ln
            side = side - d * (side @ d)                           # carried along the line, so that nothing turns between two lengths
            side /= np.linalg.norm(side)
            m = np.column_stack([side, d, np.cross(side, d)])
            k = (i + 0.5) / n
            w = 7.4 + 2.6 * abs(2 * k - 1) ** 1.6 + 0.35 * math.sin(i * 0.55 + v)         # thicker to both ends, without a step
            bend = 0 if i in (0, n - 1) else max(np.degrees(np.arccos(np.clip(d @ (x / np.linalg.norm(x)), -1, 1))) for x in (q[i] - q[i - 1], q[i + 2] - q[i + 1]))
            sharpest = max(sharpest, bend)
            for b in range(2):
                roll = 45 * b + 22.5 * (i % 2)
                put(El((q[i] + q[i + 1]) / 2, (w - 0.3 * b, ln + 3.2 + 0.5 * b, w - 0.3 * b), m @ rot(y=roll), 'stone'), int(rng.integers(3)), 'stem', w * 0.6)
            for b in range(2):                                     # small leaves lying close, their tips on towards the pit
                turn = m @ rot(y=137.5 * (2 * i + b) + 9 * rng.random())
                tilt = turn @ rot(x=64 + 14 * rng.random())
                put(El(q[i] + d * ln * (0.25 + 0.5 * b) + turn @ np.array([0, 0, w / 2 + 1.3]), (3.4 + 1.8 * rng.random(), 1, 5.0 + 1.4 * rng.random()), tilt, 'metal'), 0, 'leaf', 1)
        order = sorted(parts, key=lambda c: (-c[1], c))
        cells.append([[c[2], c[1], -c[0]] for c in order])
        for i, c in enumerate(order):
            out[f'models/block/{t.name}/{v}_{i}.json'] = {'ambientocclusion': False, 'textures': t.maps(), 'elements': parts[c]}
    most = max(len(c) for c in cells)
    for v, c in enumerate(cells):
        for i in range(most):
            states[f'part={i},vine={v}'] = {'model': f'mcslime:block/{t.name}/{v}_{min(i, len(c) - 1)}'}
    out[f'blockstates/{t.name}.json'] = {'variants': states}
    print(f'{t.name}: {count} elements in {sum(len(c) for c in cells)} cells, no joint turns more than {sharpest:.0f} degrees')
    return t, out, cells


def java(parts, cells, rings, ropes):
    row = lambda cs: ', '.join('{' + ', '.join(str(v) for v in c) + '}' for c in cs)
    rows = ',\n            '.join('{' + row(r) + '}' for r in rings)
    lines = ',\n            '.join('{' + row(r) + '}' for r in ropes)
    return f'''package com.pryuan.mcslime.block;

/** Where the parts of the Ember gate's arch and dead tree stand, written by docs/art_spec_v7/ember_gate/build_gate_parts.py with their models: change them there. */
public final class EmberGatePartsData {{
    /** The arch's nine bars from its middle at the height it springs from: along its span, up, along its depth (it is 2 deep). */
    public static final int[][] ARCH = {{{row(parts)}}};
    /** The wall's rims by size, each one's bars from the cell in the middle of its circle: along the wall, up. */
    public static final int[][][] RINGS = {{
            {rows}}};
    /** The thick red vines in the hall, each one's cells: past the wall's face, over the floor, to the right (EmberGateRuins' u, h, w). */
    public static final int[][][] VINES = {{
            {lines}}};
    /** The dead tree's cells from its foot, facing north: east, up, south. */
    public static final int[][] TREE = {{{row(cells)}}};

    private EmberGatePartsData() {{}}
}}
'''


if __name__ == '__main__':
    (a, fa, parts), (s, fs), (t, ft, cells), (c, fc), (v, fv, ropes), (rs, fr, rings) = arch(), stone(), tree(), stalactite(), vines(), rims()
    for q in (a, s, t, c, v, *rs):
        print(f'{q.name}: {len(q.els)} elements, {sum(len(e.faces) for e in q.els)} faces, {q.tw}x{q.th}')
    if BAD:
        raise SystemExit('\n'.join(BAD))
    want = java(parts, cells, rings, ropes).replace('\n', '\r\n').encode('utf-8')
    same = JAVA.exists() and JAVA.read_bytes() == want
    if not same and '--check' not in sys.argv:
        JAVA.write_bytes(want)
    sys.exit(1 if (save({**fa, **fs, **ft, **fc, **fv, **fr}) or not same) and '--check' in sys.argv else 0)
