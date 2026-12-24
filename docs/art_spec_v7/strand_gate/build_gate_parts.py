"""星光海岸迷宮入口（ss_labyrinth_rift_v2）要用、模組裡還沒有的五件：大白拱的圓邊、鐘形大菇叢、平頂大菇、傘樹的樹幹、垂下來的粗根。

繪製前設定卡
1. 這是什麼（尺寸都是 SR2 zoneStrandLabyrinthGate 的模型 × 70%，1 m = 11.2 px）
     strand_arch          labyBlock_Arch16m            深淵上四道大白拱的圓邊：內半徑 10.5 格、寬 1.3 格，半圓分 29 段；拱身後面和拱腳用一般方塊
     strand_bell_shrooms  overgrownMushroom03 到 05    鐘形的菇一叢四朵，最高 4 格
     strand_shelf_shroom  overgrownMushroom01、02      平頂的大菇，彎菇柄，菇傘寬 3.6 格
     strand_tree          overgrownTreeTrunk02、Roots02   傘樹的樹幹：根拱起、枝條往上翹，高 7 格；樹冠用粉紅樹葉方塊
     strand_roots         overgrownRoots05、06         從岩壁彎出來再垂下的粗根，分三叉，11 格長
2. 特性：拱是迷宮的淺白紫石磚，磨亮的邊；菇傘是深紫，邊緣較亮，菇柄淡紫；樹幹和花園裡的樹同一種淡紫木；根是暗褐色。都不發光。
3. 現實參照：羅馬拱的楔形石；墨汁鬼傘（鐘形）、平菇；傘松；榕樹氣根。
4. 原版基準：block/stone_bricks 的磨亮上緣；block/mushroom_block 的低對比菇面；block/mangrove_roots。
色階直接取自模組已有的貼圖：labyrinth_pale_brick、starlight_violet_leaves、ss_mangrove_wood、cuberry_log。
圓的、斜的都用斜放元素，不用階梯。

    python docs/art_spec_v7/strand_gate/build_gate_parts.py [--check]
"""
import importlib.util
import math
import sys
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parents[3]
spec = importlib.util.spec_from_file_location('ember_parts', ROOT / 'docs/art_spec_v7/ember_gate/build_gate_parts.py')
ember = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ember)
import sky_kit as kit  # noqa: E402
from sky_kit import El, lid, rot, save, staves  # noqa: E402

JAVA = ROOT / 'src/main/java/com/pryuan/mcslime/block/StrandGatePartsData.java'
made, item, BAD = ember.made, ember.item, ember.BAD


def limb(pts, w0, w1, every=9.0):
    """ember's limb along the smooth line through the points, in short lengths, so that no joint shows a bend or a step."""
    p = np.array(pts, float)
    t = np.r_[0, np.cumsum(np.sqrt(np.linalg.norm(np.diff(p, axis=0), axis=1)))]
    slope, q = np.gradient(p, t, axis=0), []
    for i in range(len(p) - 1):
        f, h = np.linspace(0, 1, 40, endpoint=False)[:, None], t[i + 1] - t[i]
        q.append((1 + 2 * f) * (1 - f) ** 2 * p[i] + f * (1 - f) ** 2 * h * slope[i] + f * f * (3 - 2 * f) * p[i + 1] + f * f * (f - 1) * h * slope[i + 1])
    q = np.vstack(q + [p[-1:]])
    s = np.r_[0, np.cumsum(np.linalg.norm(np.diff(q, axis=0), axis=1))]
    at = np.linspace(0, s[-1], max(2, round(s[-1] / every) + 1))
    out = []
    for i, e in enumerate(ember.limb([[np.interp(a, s, q[:, k]) for k in range(3)] for a in at], w0, w1)):
        if e.h[0] < 1.4:                                           # a twig is square
            e.m = e.m @ rot(y=30 * (i % 2))
            out.append(e)
            continue
        for b in range(2):                                        # eight-sided, every other length turned a little: no face lies in the next one's plane
            out.append(El(e.c, 2 * e.h - np.array([0.4, 0.6, 0.4]) * b, e.m @ rot(y=45 * b + 22.5 * (i % 2)), 'stone'))
    return out


# ---------------------------------------------------------------- the round edge of the great pale arches

R0, R1, BARS = 10.5, 11.8, 29                                     # blocks; the bars to the half circle


def fitted(j):
    """An element that a model may hold, turned round another point if it has to be, or None."""
    return j if min(j['from'] + j['to']) >= -16 and max(j['from'] + j['to']) <= 32 else kit.within(j)


def arch():
    """A half circle across the way, its middle half a block up in cell (0, 0) and on that cell's west side: bars a block deep, in front, between and behind."""
    step, mid = 180 / (BARS - 1), (R0 + R1) * 8
    long, thick = math.ceil(32 * R1 * math.tan(math.radians(step / 2))), round((R1 - R0) * 16)
    joint = lambda P, L, N, tags: (np.where(np.abs(L[..., 0]) > long / 2 - 1.1, -1.4, 0.0) + np.where(np.abs(L[..., 1]) > thick / 2 - 1.6, 0.8, 0.0)
                                   - np.where(np.abs(np.abs(L[..., 1]) - thick / 2 + 3.5) < 0.6, 1.1, 0.0))
    t = made('strand_arch', [El((8, 8, 8), (long, thick, 19), None, 'stone', 'north south east west up down')], 'labyrinth_pale_brick', off=0.4, seed=31, extra=joint)
    out, states, cells = {f'textures/block/{t.name}.png': t.rgba}, {}, []
    for i in range(BARS):
        a = step * (i - (BARS - 1) / 2)
        s, c = math.sin(math.radians(a)), math.cos(math.radians(a))
        near = sorted(np.ndindex(26, 14), key=lambda n: (n[0] - 13 + 0.5 - mid / 16 * s) ** 2 + (n[1] - 1 - mid / 16 * c) ** 2)
        for kind, (z0, z1) in {'front': (-3, 16), 'middle': (0, 16), 'back': (0, 19)}.items():
            q = El((mid * s, 8 + mid * c, (z0 + z1) / 2), (long, thick - 0.2 * (i % 2), z1 - z0 - 0.3 * (i % 2) * (kind != 'middle')), rot(z=-a), 'stone',
                   {'front': 'north ', 'middle': '', 'back': 'south '}[kind] + 'up down' + ' east west' * (i in (0, BARS - 1)))
            if len(cells) == i:                                    # it stands in an open cell inside the ring, so that no stone of the arch is lost to it
                for n in near:
                    at = (n[0] - 13, n[1] - 1)
                    if math.hypot(at[0] + 0.5, at[1]) < 11.13 and list(at) not in cells and fitted(q.json((*at, 0))):
                        cells.append(list(at))
                        break
                else:
                    raise SystemExit(f'arch: no room for bar {i}')
            j = fitted(q.json((*cells[i], 0)))
            if j is None:
                raise SystemExit(f'arch: bar {i} reaches too far')
            j['faces'] = {f: {'uv': t.uv[(0, f)], 'texture': '#0'} for f in q.faces}
            out[f'models/block/{t.name}/{kind}_{i}.json'] = {'ambientocclusion': False, 'textures': t.maps(), 'elements': [j]}
            states[f'part={i},side={kind}'] = {'model': f'mcslime:block/{t.name}/{kind}_{i}', 'y': 90}
    out[f'blockstates/{t.name}.json'] = {'variants': dict(sorted(states.items()))}
    return t, out, cells


# ---------------------------------------------------------------- what grows

def tiers(x, z, y, r, steps, n=12, mat='stone', tag='cap'):
    """A round cap from its rim up: r its radius there; steps (length along the side, degrees that side leans in)."""
    out = []
    for ln, lean in steps:
        a = math.radians(lean)
        top = r - ln * math.sin(a)
        y1 = y + ln * math.cos(a)
        out += staves(max(1.0, top - 2), top, y1 - ln, y1, n, mat, 'south', 180, x, z, lean, tag)
        y, r = y1, top
    out.append(lid(r * 0.98, y - 3, y + 0.35, mat, x, z, tag=tag))
    out.append(El((x, y - 1.95, z), (2 * r * 0.96, 3, 2 * r * 0.96), rot(y=45), mat, 'up', tag=tag))
    return out


def under(x, z, y, r, mat='metal', tag='gill'):
    """The cap's underside: four bars across each other, a sixteen-sided disc."""
    w = math.ceil(2 * r * math.tan(math.radians(22.5)) - 0.05)
    if r < 22:
        return [El((x, y + 1 + 0.2 * k, z), (2 * round(r) - 1, 2, w), rot(y=45 * k), mat, 'down', tag=tag) for k in range(4)]
    half = round(r)                                               # too wide for one model: eight bars from the middle out
    return [El(np.array([x, y + 1 + 0.2 * k, z]) + rot(y=45 * k) @ np.array([half / 2, 0, 0]), (half, 2, w), rot(y=45 * k), mat, 'down', tag=tag) for k in range(8)]


def bell(x, z, foot, r, high, lean=(0, 0)):
    """overgrownMushroom05: a tall bell on a stem that shows a third of its length."""
    y = foot + 0.36 * high
    out = limb([(x, foot, z), (x + lean[0] * 0.5, foot + 0.3 * high, z + lean[1] * 0.5), (x + lean[0], y + 5, z + lean[1])], 0.72 * r, 0.6 * r)
    for e in out:
        e.mat, e.tag = 'metal', 'stem'
    cx, cz, side = x + lean[0] + 8, z + lean[1] + 8, 0.64 * high
    return out + under(cx, cz, y, r - 1.2) + tiers(cx, cz, y, r, [(max(2, round(0.13 * side)), 24), (round(0.62 * side), 9), (round(0.2 * side), 34), (max(2, round(0.13 * side)), 66)], 8 if r < 9 else 12)


FLESH = lambda P, L, N, tags: np.where(tags == 'cap', 0.8 * np.clip(N[..., 1], 0, 1) + 0.5 * np.sin(L[..., 1] * 0.8 + L[..., 0] * 0.3), np.where(tags == 'gill', -1.6 + 0.9 * (np.round(L[..., 0]) % 3 == 0), 0.35 * np.sin(L[..., 0] * 1.4)))


def grown(name, els, main, other, off, seed, extra):
    """A thing of several cells that can be turned four ways: its textures, models, states and cells, the foot's first."""
    t = made(name, els, main, other, off, seed, extra)
    cells = sorted({tuple(np.floor(e.c / 16).astype(int).tolist()) for e in t.els}, key=lambda c: (abs(c[1]), abs(c[0]) + abs(c[2]), c))
    if cells[0] != (0, 0, 0):
        cells = [(0, 0, 0)] + [c for c in cells if c != (0, 0, 0)]
    grid = t.grid(cells)
    cells = [c for c in cells if grid[c]['elements']]
    if cells[0] != (0, 0, 0):
        raise SystemExit(f'{name}: nothing in its first cell')
    out = {f'textures/block/{name}.png': t.rgba, f'models/item/{name}.json': t.item(), f'items/{name}.json': item(name)}
    for i, c in enumerate(cells):
        out[f'models/block/{name}/{i}.json'] = grid[c]
    return t, out, cells


def states(name, cells, most):
    turn = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    return {f'blockstates/{name}.json': {'variants': {f'facing={f},part={i}': {'model': f'mcslime:block/{name}/{min(i, len(cells) - 1)}', **({'y': y} if y else {})}
                                                     for f, y in turn.items() for i in range(most)}}}


def shrooms():
    els = bell(0, 0, 0, 16, 62, (2, 1)) + bell(21, 8, 0, 10, 38, (3, 1)) + bell(-18, 11, 0, 8, 30, (-2, 1)) + bell(7, -21, 0, 7, 24, (1, -2))
    return grown('strand_bell_shrooms', els, 'starlight_violet_leaves', 'ss_mangrove_wood', 0.6, 41, FLESH)


def shelf():
    els = limb([(0, 0, 9), (0, 9, 5), (1, 22, -3), (1, 36, -9)], 12, 8)
    for e in els:
        e.mat, e.tag = 'metal', 'stem'
    x, z = 9.0, -2.0
    els += under(x, z, 35, 26) + tiers(x, z, 35, 27, [(3, -30), (4, 8), (5, 48), (11, 74)], 16)
    return grown('strand_shelf_shroom', els, 'starlight_violet_leaves', 'ss_mangrove_wood', 0.6, 43, FLESH)


GRAIN = lambda P, L, N, tags: 0.8 * np.sin(P[..., 1] * 0.33 + np.round(L[..., 0]) * 2.1) - 0.3


def tree():
    els = limb([(0, 26, 0), (2, 44, 1), (-1, 60, 2), (1, 74, 1)], 10, 8)
    for pts, w in (([(1, 70, 1), (14, 82, 6), (30, 92, 8), (40, 110, 6)], 6), ([(20, 86, 7), (24, 98, 18), (26, 114, 26)], 3), ([(0, 72, 1), (-14, 80, -4), (-30, 92, -10), (-37, 112, -12)], 6),
                   ([(-20, 85, -6), (-24, 98, 6), (-26, 114, 14)], 3), ([(1, 72, 2), (6, 86, -14), (4, 98, -28), (8, 114, -34)], 5), ([(0, 74, 2), (-5, 88, 16), (-4, 100, 28), (-8, 114, 32)], 5)):
        els += limb(pts, w, max(1, w - 3))
    for a in (15, 85, 160, 230, 300):                              # it stands on its roots
        c, s, k = math.cos(math.radians(a)), math.sin(math.radians(a)), 1 + 0.12 * math.sin(a)
        els += limb([(1 * c, 32, 1 * s), (10 * c * k, 27, 10 * s * k), (18 * c * k, 15, 18 * s * k), (20 * c * k, 0, 20 * s * k)], 5, 3)
    els += limb([(0, 0, 0), (0, 16, 1), (0, 30, 0)], 3, 5)
    return grown('strand_tree', els, 'ss_mangrove_wood', None, -0.6, 45, GRAIN)


def roots():
    """Out of the wall behind it (south), over a bend and down: its first cell is where it leaves the wall."""
    els = limb([(0, 6, 20), (0, 9, 6), (-1, 8, -8), (-2, 0, -20), (-1, -16, -27), (1, -40, -28), (0, -66, -26), (2, -92, -28), (1, -120, -26), (3, -146, -27), (2, -166, -26)], 12, 3)
    els += limb([(1, -44, -28), (14, -50, -26), (23, -64, -23), (25, -86, -24), (23, -112, -22), (25, -130, -23)], 6, 2)
    els += limb([(0, -70, -26), (-10, -77, -30), (-18, -92, -33), (-19, -118, -31), (-17, -142, -33)], 5, 2)
    return grown('strand_roots', els, 'cuberry_log', None, -1.0, 47, GRAIN)


def java(ring, things):
    row = lambda cs: ', '.join('{' + ', '.join(str(v) for v in c) + '}' for c in cs)
    fields = '\n'.join(f'    /** {n}: its cells from the first, facing north: east, up, south. */\n    public static final int[][] {k} = {{{row(c)}}};' for k, n, c in things)
    return f'''package com.pryuan.mcslime.block;

/** Where the parts of the Strand gate's arches and growths stand, written by docs/art_spec_v7/strand_gate/build_gate_parts.py with their models: change them there. */
public final class StrandGatePartsData {{
    /** The great arch's bars from the cell at the middle of its circle (which lies half a block up in it, on its north side): along z, up. */
    public static final int[][] ARCH = {{{row(ring)}}};
{fields}

    private StrandGatePartsData() {{}}
}}
'''


if __name__ == '__main__':
    BAD.clear()
    a, files, ring = arch()
    made_ = [('BELL', shrooms()), ('SHELF', shelf()), ('TREE', tree()), ('ROOTS', roots())]
    most = max(len(c) for _, (_, _, c) in made_)
    for _, (t, f, c) in made_:
        files |= f | states(t.name, c, most)
    for q in (a, *(t for _, (t, _, _) in made_)):
        print(f'{q.name}: {len(q.els)} elements, {sum(len(e.faces) for e in q.els)} faces, {q.tw}x{q.th}')
    if BAD:
        raise SystemExit('\n'.join(BAD))
    want = java(ring, [(k, t.name, c) for k, (t, _, c) in made_]).replace('\n', '\r\n').encode('utf-8')
    same = JAVA.exists() and JAVA.read_bytes() == want
    if not same and '--check' not in sys.argv:
        JAVA.write_bytes(want)
    sys.exit(1 if (save(files) or not same) and '--check' in sys.argv else 0)
