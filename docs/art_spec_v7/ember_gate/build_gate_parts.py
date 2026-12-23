"""餘燼山谷迷宮入口（ev_labyrinth_gate_v2）要用、模組裡還沒有的六件：大圓拱、外牆的圓框、浮空歪石、枯樹、鐘乳石尖、粗紅藤。

繪製前設定卡
1. 這是什麼（尺寸都是 SR2 zoneGorgeGateTransfer 的模型 × 70%，1 m = 11.2 px）
     labyrinth_lilac_arch       labyBlock_Arch_C   隧道裡一圈圈的圓石拱：內寬 9 格、外寬 13 格、厚 2 格，半圓分 9 段；拱腳用一般方塊往下接
     labyrinth_wine_ring        外牆圓龕一層層的邊   酒紅石的半圓框，四種大小：三層圓龕的邊（半徑 5.5、8.25、11 格）和小門洞（2.6 格）
     labyrinth_floating_stone   labyBlock_CurvedBlock01、02   大廳裡浮在半空、歪著的方石，磨圓的邊，約 1.6 格
     ember_dead_tree            magmaTree02        沒有葉子的焦黑枯樹，約 5 格寬、11 格高，枝條往上翹
     ember_stalactite           CaveStal01、02     洞頂岩石往下收的尖端，2 格長；上面粗的部分用岩石方塊疊
     ember_red_vine             decoFieldsVines07_Red   大廳裡從洞頂扭到平台邊的粗藤莖，粗約 1 格，長滿小葉；一格一段，照藤的走向斜放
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


# ---------------------------------------------------------------- a length of the thick red vine

SLOPES = (0, 22.5, 45, 67.5, 90)


def vine():
    """One length along +z through the cell's middle, turned by its slope and by 45 degrees; the lengths take turns in three rolls 15 degrees apart, so no two share a plane."""
    base = [El((8, 8, 8), (13, 13, 25), rot(z=0), 'stone', 'north south east west up down', tag='stem'),
            El((8, 8, 8), (12.4, 12.4, 26), rot(z=45), 'stone', 'north south east west up down', tag='stem')]
    rng = np.random.default_rng(11)
    for i in range(9):                                             # leaves all round it, their tips out and forward
        a, along = 360 / 9 * i * 4 + 13, -10 + 2.5 * i
        m = rot(z=a) @ rot(x=-(28 + 9 * (i % 3)))
        at = rot(z=a) @ np.array([0, 8.4, 0]) + (8, 8, 8 + along)
        base.append(El(at, (6 + i % 3, 1, 7 + i % 2), m, 'metal', 'north south east west up down', tag='leaf'))
    rough = lambda P, L, N, tags: np.where(tags == 'stem', 1.1 * np.sin(P[..., 2] * 0.9 + 3 * np.sin(P[..., 0] * 0.8)) - 0.4, 0.7)
    t = made('ember_red_vine', base, 'ember_red_shrub', 'ember_red_shrub', 1.9, 13, rough)
    out = {f'textures/block/{t.name}.png': t.rgba, f'models/item/{t.name}.json': t.item(), f'items/{t.name}.json': item(t.name)}
    states = {}
    for k, slope in enumerate(SLOPES):
        for diag in (0, 1):
            for roll in (0, 1, 2):
                els = []
                turn = rot(y=-45 * diag) @ rot(x=slope) @ rot(z=15 * roll)
                for n, e in enumerate(t.els):
                    j = El(turn @ (e.c - 8) + 8, 2 * e.h, turn @ e.m, e.mat, ' '.join(e.faces)).json((0, 0, 0))
                    j['faces'] = {f: {'uv': t.uv[(n, f)], 'texture': '#0'} for f in e.faces}
                    els.append(j)
                out[f'models/block/{t.name}/{k}_{diag}_{roll}.json'] = {'ambientocclusion': False, 'textures': t.maps(), 'elements': els}
                for f, y in (('south', 0), ('west', 90), ('north', 180), ('east', 270)):
                    states[f'diagonal={"true" if diag else "false"},facing={f},roll={roll},slope={k}'] = {'model': f'mcslime:block/{t.name}/{k}_{diag}_{roll}', **({'y': y} if y else {})}
    out[f'blockstates/{t.name}.json'] = {'variants': states}
    return t, out


def java(parts, cells, rings):
    row = lambda cs: ', '.join('{' + ', '.join(str(v) for v in c) + '}' for c in cs)
    rows = ',\n            '.join('{' + row(r) + '}' for r in rings)
    return f'''package com.pryuan.mcslime.block;

/** Where the parts of the Ember gate's arch and dead tree stand, written by docs/art_spec_v7/ember_gate/build_gate_parts.py with their models: change them there. */
public final class EmberGatePartsData {{
    /** The arch's nine bars from its middle at the height it springs from: along its span, up, along its depth (it is 2 deep). */
    public static final int[][] ARCH = {{{row(parts)}}};
    /** The wall's rims by size, each one's bars from the cell in the middle of its circle: along the wall, up. */
    public static final int[][][] RINGS = {{
            {rows}}};
    /** The dead tree's cells from its foot, facing north: east, up, south. */
    public static final int[][] TREE = {{{row(cells)}}};

    private EmberGatePartsData() {{}}
}}
'''


if __name__ == '__main__':
    (a, fa, parts), (s, fs), (t, ft, cells), (c, fc), (v, fv), (rs, fr, rings) = arch(), stone(), tree(), stalactite(), vine(), rims()
    for q in (a, s, t, c, v, *rs):
        print(f'{q.name}: {len(q.els)} elements, {sum(len(e.faces) for e in q.els)} faces, {q.tw}x{q.th}')
    if BAD:
        raise SystemExit('\n'.join(BAD))
    want = java(parts, cells, rings).replace('\n', '\r\n').encode('utf-8')
    same = JAVA.exists() and JAVA.read_bytes() == want
    if not same and '--check' not in sys.argv:
        JAVA.write_bytes(want)
    sys.exit(1 if (save({**fa, **fs, **ft, **fc, **fv, **fr}) or not same) and '--check' in sys.argv else 0)
