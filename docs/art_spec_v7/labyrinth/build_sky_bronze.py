"""迷宮天空區的淡青銅：銅邊、銅格柵、圓框、直段和轉角、物品圖示，一次產生。

繪製前設定卡
1. 這是什麼：天空區、長路、核心大廳牆上的銅邊（一整條連續的包邊），和圓門、圓窗外面的圓框。零件都貼著牆。
   使用者 2026-12-25 從圖 119b 選乙（「算了你改淡的那版 乙 這版對比太大」），圓框也要更圓（「銅圓框的材質與模型（圓一點）也要調」）。
2. 特性：包漿的老青銅，半光面。每一塊的接縫、上緣亮邊、綠鏽都收斂，和旁邊的灰石放在一起要柔和。
   亮度和牆的比例照 SR2：銅邊約是旁邊石頭的 0.8 倍。
3. 現實參照：老教堂的青銅圓窗框（兩側斜、中間一道平脊），青銅包邊的長條接縫。
4. 原版基準：block/copper_block（相鄰色階差很小、整片連續）、block/exposed_copper（綠鏽只佔幾格）。

組成
- labyrinth_sky_copper_band：8×8 格一張（position_tiled），四張輪流，每列高 16 px、每塊長 64 px，接縫位置和以前一樣。
- labyrinth_brass_ring_d*：真的圓。沿圓周排直條，每條是一段圓管：外側面、一或兩片斜面、中間的平脊。
  隔一條的平脊低 0.02 px，所以相鄰兩條不會在同一個平面上閃爍。格子、名字、狀態、碰撞都沒有改。
  每一格另外帶著「往外再長一段」的零件（面上有 tintindex），d 是單數的還有 *_up、*_down、*_left、*_right（那半邊是直的）；
  要畫哪一個由遊戲看隔壁方塊決定（client/render/BrassRingModels），建築檔不用改。
- labyrinth_brass_ring_d7w14：同一個圓、銅條寬 14 px 的圓框（圖 104 第 2 版，使用者 2026-12-29：照建議做）。熔岩河的圓門只用上半圈，
  下面接兩段 14 px 的直段當腳：SR2 那扇門外面是一道兩腳落地的銅拱（labyTrim_arch03_b 加 labyTrim_box03_b），寬 0.89 格（70%）。
- labyrinth_brass_band_w*：同一個剖面的直段；inner_* 是兩段直的相交，outer_* 是補在轉角的小方柱。
- labyrinth_brass_corner_w*：方框的轉角，四分之一圈，外半徑一格，寬度和直段一樣是 4 到 14 px（圖 104）。寬 4 px 的和 d2 的圓框同一個樣子。
- labyrinth_bronze_ring：圓框和直段共用的一張 64×64 貼圖，每一種零件一組橫列，沿著弧走的細線。
銅鏈和吊牌在 build_sky_pendants.py，色階從這裡拿。

    python -X utf8 docs/art_spec_v7/labyrinth/build_sky_bronze.py [--check]
"""
import sys
from math import acos, atan2, ceil, cos, degrees, hypot, pi, radians, sin, tan
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import numpy as np  # noqa: E402
from PIL import Image  # noqa: E402

from materials import tones  # noqa: E402
from sky_kit import ASSETS, euler, rot, save  # noqa: E402

ORDER = ['groove', 'deep', 'dark', 'low', 'warm', 'mid', 'light', 'shine']
RAMP = dict(zip(ORDER, tones('bronze'))) | {'olive': tones('bronze_olive')[0]}          # materials.json


def picture(tones):
    """An array of tone names ('' is a hole) as RGBA rows."""
    rgb = {k: [int(v[i:i + 2], 16) for i in (1, 3, 5)] + [255] for k, v in RAMP.items()} | {'': [0, 0, 0, 0]}
    return np.array([[rgb[t] for t in row] for row in tones], np.uint8)


# ================================================================= the band, 8 x 8 blocks
N, B = 128, 16


def rank(a):
    return a.ravel().argsort().argsort().reshape(a.shape) / a.size


def cloud(seed, wide, high):
    """Soft patches that wrap at 128 px, evenly spread over 0 .. 1."""
    gx, gy = N // wide, N // high
    g = np.random.default_rng(seed).random((gy, gx))
    y, x = np.meshgrid(np.arange(N) / N * gy, np.arange(N) / N * gx, indexing='ij')
    j, i = y.astype(int), x.astype(int)
    v, u = (t * t * (3 - 2 * t) for t in (y - j, x - i))
    at = lambda b, a: g[b % gy, a % gx]
    return rank((at(j, i) * (1 - u) + at(j, i + 1) * u) * (1 - v) + (at(j + 1, i) * (1 - u) + at(j + 1, i + 1) * u) * v)


def mixed(*parts):
    return rank(sum(w * c for w, c in parts))


def settle(t, where, rounds=4):
    """No pixel stands alone in its colour."""
    for _ in range(rounds):
        near = np.stack([np.roll(t, s, a) for a, s in ((0, 1), (0, -1), (1, 1), (1, -1))])
        alone = (near != t).all(0) & where
        if not alone.any():
            break
        for y, x in zip(*np.nonzero(alone)):
            kinds, count = np.unique(near[:, y, x], return_counts=True)
            t[y, x] = kinds[count.argmax()]
    return t


def seams(row):
    return [(32 * (row % 2) + 64 * k) % N for k in range(2)]


def side(seed):
    t, x = np.full((N, N), 'low', dtype=object), np.arange(N)
    blotch = mixed((0.6, cloud(11 + seed, 16, 8)), (0.4, cloud(12 + seed, 8, 4)))
    stain = mixed((0.55, cloud(23 + seed, 16, 8)), (0.45, cloud(24 + seed, 4, 4)))
    for row in range(N // B):
        y, up, lo = row * B, cloud(100 + row + seed, 16, 64)[0], cloud(200 + row + seed, 16, 64)[0]
        near = np.min([np.minimum((x - s) % N, (s - x) % N) for s in seams(row)], 0)
        t[y], t[y + 1], t[y + 2] = np.where(up > 0.45, 'shine', 'light'), np.where(up > 0.62, 'light', 'mid'), 'dark'
        for k in range(3, 12):
            b, s = blotch[y + k], stain[y + k] + np.clip(1 - near / 7, 0, 1) * 0.13
            t[y + k] = np.select([s > 0.975, b < 0.17, b > 0.60], ['olive', 'dark', 'warm'], 'low')
        t[y + 12], t[y + 13], t[y + 14], t[y + 15] = np.where(lo > 0.5, 'light', 'mid'), 'low', 'deep', 'groove'
    t = settle(t, np.isin(np.arange(N) % B, range(3, 12))[:, None] & np.ones((N, N), bool))
    for row in range(N // B):
        y = row * B
        for s in seams(row):
            t[y + 2:y + 14, s], t[y:y + 2, s], t[y + 3:y + 12, (s + 1) % N] = 'deep', ['mid', 'low'], 'mid'
    return t


def top():
    n = mixed((0.4, cloud(31, 32, 16)), (0.35, cloud(37, 16, 8)), (0.25, cloud(43, 8, 4)))
    stain = mixed((0.5, cloud(41, 8, 8)), (0.5, cloud(42, 4, 4)))
    t = np.select([n < 0.30, n < 0.80], ['low', 'warm'], 'mid').astype(object)
    y, x = np.meshgrid(np.arange(N), np.arange(N), indexing='ij')
    sx, sy = (x + 32 * ((y // 64) % 2)) % 64, y % 64
    near = np.minimum(np.minimum(sx, 63 - sx), np.minimum(sy, 63 - sy))
    t[stain + np.clip(1 - near / 6, 0, 1) * 0.05 > 0.992] = 'olive'
    t = settle(t, np.ones((N, N), bool))
    t[(sx == 0) | (sy == 0)] = 'light'
    t[(sx == 63) | (sy == 63)] = 'deep'
    return t


def one(t, ok, want):
    """The quietest block without a joint: for corners, the item and what flies about when it breaks."""
    def odd(j, i):
        b = t[j * B:j * B + B, i * B:i * B + B]
        return sum(abs((b == k).mean() - v) for k, v in want.items()) + (b[:, 0] != b[:, -1]).sum() * 0.02
    _, j, i = min((odd(j, i), j, i) for j in range(8) for i in range(8) if ok(j, i))
    return t[j * B:j * B + B, i * B:i * B + B]


def band():
    s, t = [side(k * 1000) for k in range(4)], top()
    side1 = one(s[0], lambda j, i: not any(q // B == i or (q + 1) % N // B == i for q in seams(j)), {'dark': 0.12, 'warm': 0.2, 'olive': 0})
    top1 = one(t, lambda j, i: j % 4 in (1, 2) and (i + 2 * (j // 4)) % 4 in (1, 2), {'low': 0.25, 'mid': 0.1, 'olive': 0})
    made = {'_ctm': s[0], '_ctm_v1': s[1], '_ctm_v2': s[2], '_ctm_v3': s[3], '': side1, '_top_ctm': t, '_slab_top_ctm': t, '_top': top1, '_slab_top': top1}
    return {f'textures/block/labyrinth_sky_copper_band{k}.png': picture(v) for k, v in made.items()}


# ================================================================= the frames
WIDE = {7: 14}                                     # another width of a size: labyrinth_brass_ring_d7w14
WIDTH = {2: 4, 3: 4, 4: 5, 5: 6, 6: 7, 7: 8, 8: 8, 9: 9, 11: 10, 13: 11, 15: 12, 17: 14}        # BrassRingMath.RING_WIDTH
RISE = 0.02                                       # neighbouring bars' crests lie this much apart, never in one plane; more shows as a dark line from low down
STEP = 0.2                                        # what closes a leg's end lies behind the plates by so much each
HAIR = 0.02                                       # past the cut between two bars, so that rounding leaves no crack
UNDER = {-1: 0.25, 0: 0.2, 1: 0.15}               # px: the plates on the inner slope, the crest, the outer slope
LAY = 0.012                                        # px between two plates of one tone that overlap: the least the test for faces in one plane lets pass
FOOT = 2.0                                        # px that stand straight out of the wall
THIN = 0.12                                       # px: how much thinner an arc's end is where it runs on into what it meets
# the strip's rows from the top: what each part shows across its width, the outer half first
ROWS = {'out': ['low', 'dark'], 'steep': ['low', 'warm'], 'flat': ['mid', 'light'], 'one3': ['warm', 'mid', 'light'], 'one2': ['mid', 'light'],
        'flat_': ['mid', 'low'], 'steep_': ['low', 'dark'], 'one3_': ['mid', 'low', 'dark'], 'one2_': ['low', 'dark'], 'in': ['dark', 'deep'],
        'c2': ['mid', 'warm'], 'c3': ['dark', 'mid', 'dark'], 'c4': ['dark', 'mid', 'warm', 'dark'], 'c5': ['dark', 'warm', 'mid', 'warm', 'dark'],
        'c6': ['dark', 'warm', 'mid', 'mid', 'warm', 'dark'], 'c7': ['dark', 'warm', 'mid', 'light', 'mid', 'warm', 'dark'],
        'c9': ['low_', 'warm_', 'mid', 'mid', 'light_', 'mid', 'warm_', 'warm_', 'low_'], 'cap': ['mid'] * 5}                                     # an end that stands open has the tone of the ring round it: a deep one looked like a black dot
# the broadest crest: (row, px along, how long, tone) where the sheen runs broader or gives out, and one patch of verdigris; a tone with _ stays as it is
CALM = [(4, 6, 13, 'shine'), (4, 33, 9, 'shine'), (3, 2, 21, 'light'), (5, 28, 17, 'light'), (2, 25, 14, 'warm'), (6, 5, 16, 'low'), (1, 34, 12, 'low'),
        (8, 12, 10, 'dark'), (0, 40, 11, 'dark'), (7, 22, 6, 'olive'), (8, 23, 4, 'olive')]
AT = {k: (sum(len(v) for v in list(ROWS.values())[:i]), len(ROWS[k])) for i, k in enumerate(ROWS)}


def strip():
    """48 px along the arc, and 16 more that repeat its start. Over a long stretch the metal grows a tone lighter or darker; tarnish lies in the crest's grooves.
    The broadest crest, of the frames 14 px wide, is quiet: five even lines on nine pixels made a wide arch look like planed wood (sheet 104). One broad sheen
    lies along its middle, as on every narrower frame, and the edges fall off to both sides."""
    def line(seed, wide):
        n, x = 48 // wide, np.arange(48) / wide
        g, i = np.random.default_rng(seed).random(n), x.astype(int)
        f = (x - i) ** 2 * (3 - 2 * (x - i))
        return (g[i % n] * (1 - f) + g[(i + 1) % n] * f).argsort().argsort() / 47
    t, long = np.full((64, 64), 'low', dtype=object), line(5, 16)
    for k, (y, n) in AT.items():
        stain, glint = line(sum(map(ord, k)) + 50, 8), line(sum(map(ord, k)) + 90, 12)
        for j, tone in enumerate(ROWS[k]):
            for x in range(48):
                c = tone
                if tone in ('warm', 'low') and long[x] < 0.34:
                    c = ORDER[ORDER.index(tone) - 1]
                if tone == 'light' and glint[x] > 0.72:
                    c = 'shine'
                if tone == 'dark' and k[0] == 'c' and k != 'cap' and stain[x] > 0.80:
                    c = 'olive'
                t[y + j, x] = c.rstrip('_')
        if k == 'c9':
            for j, x, run, tone in CALM:
                t[y + j, (np.arange(run) + x) % 48] = tone
        t[y:y + n, 48:] = t[y:y + n, :16]
    return picture(t)


def section(w):
    """Half the frame's profile from its edge inwards: (px across, px out) of each leaning plate; the crest's width; the plates' rows."""
    if w >= 9:
        a = 2 * cos(radians(66))
        return [(a, 2 * sin(radians(66))), (2.5 - a, (4 - (2.5 - a) ** 2) ** 0.5)], w - 5, ['steep', 'flat']
    across, long = (2, 3) if w >= 7 else (1, 2)
    return [(across, (long * long - across * across) ** 0.5)], w - 2 * across, [f'one{long}']


def lining(w, thin):
    """The same profile `thin` px further in on every side: what fits inside the frame. Its width, its foot's height, and the three of section()."""
    plates, crest, names = section(w)
    line = [(w / 2, 0.0), (w / 2, FOOT)]                                           # the profile's corners from the wall up to the middle of the crest
    for dx, dz in plates:
        line.append((line[-1][0] - dx, line[-1][1] + dz))
    line.append((0.0, line[-1][1]))
    side = []
    for (x0, z0), (x1, z1) in zip(line, line[1:]):
        long = hypot(x1 - x0, z1 - z0)
        nx, nz = (z1 - z0) / long, (x0 - x1) / long                                # its outward side
        side.append((nx, nz, nx * x0 + nz * z0 - thin))
    corner = []
    for (a, b, c), (d, e, f) in zip(side, side[1:]):
        k = a * e - b * d
        corner.append(((c * e - b * f) / k, (a * f - c * d) / k))
    return 2 * corner[0][0], corner[0][1], [(a[0] - b[0], b[1] - a[1]) for a, b in zip(corner, corner[1:])], 2 * corner[-1][0], names


def r3(v):
    return round(float(v) + 0.0, 3)


def closed(wide, deep):
    """An end face."""
    y = AT['cap'][0]
    return {'uv': [0, r3(y / 4), r3(wide / 4), r3((y + deep) / 4)], 'rotation': 90, 'texture': '#ring'}


def within(e):
    """The same box turned about another point, if it would lie more than a cell outside its own before the turn: the game takes only -16 .. 32."""
    lo, hi, r = np.array(e['from'], float), np.array(e['to'], float), e['rotation']
    if lo.min() < -16 or hi.max() > 32:
        m, o, c, h = rot(x=r.get('x', 0), y=r.get('y', 0), z=r['z'] if 'z' in r else r['angle']), np.array(r['origin'], float), (lo + hi) / 2, (hi - lo) / 2
        there, axis = o + m @ (c - o), np.linalg.svd(np.eye(3) - m)[2][2]
        c = np.clip(c, -16 + h, 32 - h)
        c[2] += axis @ (there - c) / axis[2]                                       # no turn moves it along its own axis
        r['origin'] = [r3(v) for v in np.linalg.pinv(np.eye(3) - m) @ (there - m @ c)]
        e['from'], e['to'] = [r3(v) for v in c - h], [r3(v) for v in c + h]


def bar(els, cx, cy, psi, reach, turns, w, low, s, ends=()):
    """One straight piece. (cx, cy): the middle of its width in the cell; psi: its turn; reach: half its length along that middle; turns: the angle it makes
    with the piece at its left ('west') and at its right end (0 beside a straight leg): both are cut along the line that halves it, so every plate meets its
    neighbour. low: how many RISE its crest stands under a leg's, so that no two that meet lie in one plane; s: where its side walls (from the left) and its plates (from the right) begin on the strip;
    ends: 'west', 'east' if closed."""
    plates, crest, names = section(w)
    if low:
        plates[-1] = (plates[-1][0], plates[-1][1] - RISE * low)
    high, less, bent = FOOT + sum(p[1] for p in plates), RISE * low, any(turns)
    # how far a plate whose outer edge lies x px outside the middle runs to either side: a hair past the cut, and a lower bar's upper plates by `under` more,
    # in under the higher ones beside them, so that no eye gets in between (less at a sharp turn, where it would stick out and the plates cross further anyway)
    at = lambda x, under=0: tuple(reach + x * tan(t / 2) + (HAIR + (under * min(1, radians(8) / abs(t)) if low else 0) if t else 0) for t in turns)
    outer_ = at(w / 2)

    def face(name, run, y, rows, begin=1):
        long = sum(run)
        a = min(s[begin] % 48 + outer_[begin] - run[begin], 64 - long)             # a bar of a large ring may be longer than the 16 px that repeat
        return {'uv': [r3(a / 4), r3(y / 4), r3((a + long) / 4), r3((y + rows) / 4)], 'texture': '#ring'}

    def box(mid, out, run, across, z0, z1, faces, tilt=0.0):
        ox, oy = cx - sin(radians(psi)) * mid, cy + cos(radians(psi)) * mid
        els.append({'from': [r3(ox - run[0]), r3(oy - across), r3(z0)], 'to': [r3(ox + run[1]), r3(oy + across), r3(z1)],
                    'rotation': {'origin': [r3(ox), r3(oy), r3(16 - out)], **({'x': r3(tilt), 'y': 0, 'z': r3(psi)} if tilt else {'axis': 'z', 'angle': r3(psi)})}, 'faces': faces})

    y, yi = AT['out'][0], AT['in'][0]
    shut = lambda x, by: tuple(v - by for v in at(x))                              # an end face lies so much behind the end of the plates over it
    box(0, 0, outer_, w / 2, 16 - FOOT, 16 - less, {'up': face('out', outer_, y, FOOT - less, 0), 'down': face('in', outer_, yi, FOOT - less, 0),
                                                    'south': {'uv': [1, 1, r3(1 + sum(outer_) / 8), r3(1 + w / 8)], 'texture': '#back', 'cullface': 'south'}})
    free = () if bent else ends                                                    # a leg's end may be seen: its plates have ends of their own, and what closes the rest lies behind them, STEP by STEP
    x, dep, back, thick = w / 2, FOOT, 0.0, 1.3 if w >= 9 else 0.8 if w >= 7 else 0.5
    for (dx, dz), k in zip(plates, names):
        lean, wide, m, d = degrees(atan2(dz, dx)), hypot(dx, dz), x - dx / 2, dep + dz / 2
        for sign, name, edge in ((1, k, x), (-1, k + '_', dx - x)):
            run, (yk, n) = at(edge, UNDER[sign] if k == names[-1] else 0), AT[name]
            box(sign * m, d, run, wide / 2 + 0.01, 16 - d, 16.5 - d, {'north': face(name, run, yk, n)}, sign * lean)     # a hair wider: plates that only just touch let single pixels through
            if free:
                box(sign * m, d, shut(edge, back), wide / 2, 16 - d, 16 + thick - d, {q: closed(wide, thick) for q in free}, sign * lean)
        x, dep, back = x - dx, dep + dz, back + (STEP if free else 0)
    (yk, n), half_up = AT[f'c{crest}'], (high + FOOT) / 2
    run = at(crest / 2, UNDER[0])
    box(0, high, run, crest / 2 + 0.05, 16 - high, 16.5 - high, {'north': face('c', run, yk, n)})
    if ends:                                                                       # three steps; a bar's lie a hair inside the plates over them, so that nothing sticks out between cells
        shy, back, brim = (0.05, 0.05, 0) if bent else (0, back, 0.05)
        mid = (w + crest) / 4
        box(0, 0, shut(w / 2, back), w / 2, 16 - FOOT, 16, {q: closed(w, FOOT) for q in ends})
        box(0, high - shy, shut(crest / 2, back), crest / 2 + brim, 16 - high + shy, 16 - half_up, {q: closed(crest + 2 * brim, high - shy - half_up) for q in ends})
        box(0, half_up, shut(mid, back), mid - shy, 16 - half_up, 16 - FOOT, {q: closed(2 * (mid - shy), half_up - FOOT) for q in ends})


def sleeve(els, cx, cy, psi, reach, turns, w, s, thin, last=None):
    """A piece that goes on beyond the cell, `thin` px thinner: where an arc runs into another frame, the band or a wall, its end is hidden in there. `last`: which
    end that is, 'west' or 'east'; it is closed as far as it may rise over a lower frame. Other arguments as for bar()."""
    wide, foot, plates, crest, names = lining(w, thin)
    high = foot + sum(p[1] for p in plates)
    at = lambda x: tuple(reach + (x * tan(t / 2) + thin if t else 0) for t in turns)
    outer_ = at(w / 2)

    def face(name, run, rows, begin=1):
        (y, n), long = AT[name], sum(run)
        a, y = min(s[begin] % 48 + outer_[begin] - run[begin], 64 - long), y + (n - rows) / 2
        return {'uv': [r3(a / 4), r3(y / 4), r3((a + long) / 4), r3((y + rows) / 4)], 'texture': '#ring'}

    def box(mid, out, run, across, z0, z1, faces, tilt=0.0):
        ox, oy = cx - sin(radians(psi)) * mid, cy + cos(radians(psi)) * mid
        els.append({'from': [r3(ox - run[0]), r3(oy - across), r3(z0)], 'to': [r3(ox + run[1]), r3(oy + across), r3(z1)],
                    'rotation': {'origin': [r3(ox), r3(oy), r3(16 - out)], **({'x': r3(tilt), 'y': 0, 'z': r3(psi)} if tilt else {'axis': 'z', 'angle': r3(psi)})}, 'faces': faces})

    run = at(wide / 2)
    box(0, 0, run, wide / 2, 16 - foot, 16, {'up': face('out', run, foot, 0), 'down': face('in', run, foot, 0)})
    x, dep = wide / 2, foot
    for (dx, dz), k in zip(plates, names):
        lean, long, m, d = degrees(atan2(dz, dx)), hypot(dx, dz), x - dx / 2, dep + dz / 2
        for sign, name, edge in ((1, k, x), (-1, k + '_', dx - x)):
            run = at(edge)
            box(sign * m, d, run, long / 2, 16 - d, 16.5 - d, {'north': face(name, run, long)}, sign * lean)
        x, dep = x - dx, dep + dz
    run = at(crest / 2)
    box(0, high, run, crest / 2, 16 - high, 16.5 - high, {'north': face(f'c{round(crest)}', run, crest)})
    if last:
        mid, half_up = (wide + crest) / 4, (high + foot) / 2
        box(0, high, run, crest / 2, 16 - high, 16 - half_up, {last: closed(crest, high - half_up)})
        box(0, half_up, at(mid), mid, 16 - half_up, 16 - foot, {last: closed(2 * mid, half_up - foot)})
        box(0, foot, outer_, wide / 2, 16 - foot, 15.5, {last: closed(wide, foot - 0.5)})             # (clear of the wall: the game looks where its corners are)


def ring_cells(d, w=None):
    """The cells that BrassRingMath gives copper to, (column, row from the bottom)."""
    r, w = 8 * d, w or WIDTH[d]
    ok = lambda x, y: (2 * (r - w)) ** 2 <= (2 * x + 1 - 2 * r) ** 2 + (2 * y + 1 - 2 * r) ** 2 < (2 * r) ** 2
    return [(a, b) for b in range(d) for a in range(d) if any(ok(a * 16 + i, b * 16 + j) for i in range(16) for j in range(16))]


def ring_runs(d, w=None):
    """[from, to, cell]: the frame's middle line, against the clock, cut where it leaves a cell."""
    r, w, n = 8.0 * d, w or WIDTH[d], 7200
    rm, a = r - w / 2, (np.arange(n) + 0.5) * 2 * pi / n
    cx, cy = np.floor((r + rm * np.cos(a)) / 16).astype(int), np.floor((r + rm * np.sin(a)) / 16).astype(int)
    cut = [i for i in range(n) if (cx[i], cy[i]) != (cx[i - 1], cy[i - 1])]
    runs = [[i * 2 * pi / n, (cut[(k + 1) % len(cut)] + (n if k == len(cut) - 1 else 0)) * 2 * pi / n, (int(cx[i]), int(cy[i]))] for k, i in enumerate(cut)]
    k = 0
    while k < len(runs):                                                           # a run shorter than 3 px goes to the longer one beside it
        long = runs[k][1] - runs[k][0]
        if long * rm < 3 and len(runs) > 8:
            p, q = runs[k - 1], runs[(k + 1) % len(runs)]
            if p[1] - p[0] > q[1] - q[0]:
                p[1] += long
            else:
                q[0] -= long
            runs.pop(k)
            continue
        k += 1
    return runs


def beyond(w, g, right, up):
    """How many px the short and the longer piece reach beyond a cell that the arc leaves at the angle g: both edges should be past the cell's side."""
    x, y = abs(cos(g)), abs(sin(g))
    short = min(max(3.5, w / 2 * (1 if right and up else x / y if right else y / x) + 0.5), 8)
    return short, min(short + 8, 12)


def ring(d, w=None):
    """{cell: elements}, and for an odd size {(cell, way): elements}.

    Each run of the middle line becomes bars of equal length, an even number round the whole circle. After them a cell holds, for either end, how the ring goes on
    beyond it: a few px, and some more. Where the ring's next cell is missing, the game draws the first of the two whose end face would lie inside something
    (BrassRingModels). `tintindex` says to which cell the end leads, 3 * (up + 1) + right + 1 as one looks at the front, 9 more for the longer one, and 18 more
    for the end face that has to be hidden.

    way: the outermost cell on each side with its half towards 'down', 'up', 'left' or 'right' straight, for a leg that goes on there. Of an odd size the ring's
    middle runs through that cell: beyond it the ring bends in again, away from the leg."""
    r, w, runs = 8.0 * d, w or WIDTH[d], ring_runs(d, w)
    rm = r - w / 2
    most = 2 * acos(1 - 0.28 / r)                                                  # a bar leaves the circle by no more than 0.28 px
    parts = [max(1, ceil((b - a) / most - 0.12)) for a, b, _ in runs]
    if sum(parts) % 2:
        parts[max(range(len(runs)), key=lambda i: (runs[i][1] - runs[i][0]) / parts[i])] += 1
    out, halves = {c: [] for c in ring_cells(d, w)}, {}
    bars = [(a + (b - a) * (j + 0.5) / many, (b - a) / many / 2, c, [e for e, k in (('west', 0), ('east', many - 1)) if j == k]) for (a, b, c), many in zip(runs, parts) for j in range(many)]
    turns = [(bars[i - 1][1] + h, h + bars[(i + 1) % len(bars)][1]) for i, (_, h, _, _) in enumerate(bars)]        # the angle to the bar before and to the next one

    def one(els, i):
        f, h, c, ends = bars[i]
        m = rm * cos(h)                                                             # its middle's distance: every joint lies on the circle, whatever the bars' lengths
        bar(els, 16 - (r + m * cos(f) - 16 * c[0]), r + m * sin(f) - 16 * c[1], 90 - degrees(f), rm * sin(h), turns[i], w, 1 - i % 2, (rm * (f - h), -rm * (f + h)), ends)

    for i, (f, h, c, ends) in enumerate(bars):
        one(out[c], i)

    def onward(els, c, i, step, far, thin, mark):
        """The next `far` px of the ring after bar i, towards greater or smaller angles."""
        first, k = len(els), 0
        while far > 0.5:
            t, i, k = turns[i][step > 0], (i + step) % len(bars), k + 1
            f, h, _, _ = bars[i]
            full, m = 2 * rm * sin(h), rm * cos(h)
            long = min(far, full)
            back = step * (long - full) / 2                                         # from that bar's middle towards the bar before
            x, y = m * cos(f) - sin(f) * back, m * sin(f) + cos(f) * back
            ends, begin = (t, 0 if long < full else turns[i][step > 0]), (rm * (f - h) + (full - long if step < 0 else 0), -rm * (f + h) + (full - long if step > 0 else 0))
            sleeve(els, 16 - (r + x - 16 * c[0]), r + y - 16 * c[1], 90 - degrees(f), long / 2, ends if step > 0 else ends[::-1], w, begin,
                   thin + RISE * (k % 2 == 0), None if long < far - 0.5 else 'east' if step > 0 else 'west')
            far -= long
        for e in els[first:]:
            within(e)
            for face in e['faces'].values():
                face['tintindex'] = mark + 18 * (e is els[-1])                      # its foot's end face

    for i, (f, h, c, ends) in enumerate(bars):
        for end in ends:
            step = 1 if end == 'east' else -1
            to, g = bars[(i + step) % len(bars)][2], f + step * h                    # where the two meet, on a border that the arc crosses at a slant
            for longer, far in enumerate(beyond(w, g, to[0] - c[0], to[1] - c[1])):
                onward(out[c], c, i, step, far, THIN + 2 * RISE * longer, 9 * longer + 3 * (to[1] - c[1] + 1) + to[0] - c[0] + 1)
    for c, ways in (((d - 1, d // 2), ('down', 'up')), ((d // 2, d - 1), ('right', 'left')), ((0, d // 2), ('up', 'down')), ((d // 2, 0), ('left', 'right'))) if d % 2 else ():
        own = [i for i, b in enumerate(bars) if b[2] == c]
        many, mid = len(own), len(own) // 2
        for way, name in zip((-1, 1), ways):                                        # towards smaller and greater angles
            if many % 2:                                                            # a bar lies across the middle: from its joint on the kept side on it leans out to the leg's line
                kept, i = own[mid + 1:] if way < 0 else own[:mid], own[mid]
                h = bars[i][1]
                joint = np.array([rm * cos(h), -way * rm * sin(h)])
            else:                                                                   # a joint lies there: straight on from it
                kept, i = own[mid:] if way < 0 else own[:mid], own[mid - 1] if way < 0 else own[mid]
                h = bars[i][1]
                joint = np.array([rm, 0.0])
            a, b = (joint, np.array([rm, 8.0])) if way > 0 else (np.array([rm, -8.0]), joint)            # (outwards, along the ring) from the middle of the cell's side
            lean = atan2(a[0] - b[0], b[1] - a[1])                                  # its front's turn against the outermost bar's
            was = 0 if many % 2 else way * h                                        # the same of the bar whose place it takes
            old = turns[i][0] if way > 0 else turns[i][1]                           # at the kept end it is cut where that one was
            kept_turn = 2 * way * (lean - was) + old
            both = (kept_turn, -2 * lean or 1e-9) if way > 0 else (2 * lean or 1e-9, kept_turn)                        # (never 0: it reaches a hair into the leg)
            x, y = (a + b) / 2
            f, long = bars[i][0] - was, hypot(*(b - a))                             # that side of the ring
            begin = rm * f + a[1]
            els = []
            for k in kept:
                one(els, k)
            ends = [e for e in ('west', 'east') if e == ('east' if way > 0 else 'west') or not kept]
            bar(els, 16 - (r + x * cos(f) - y * sin(f) - 16 * c[0]), r + x * sin(f) + y * cos(f) - 16 * c[1], 90 - degrees(f + lean), long / 2, both, w, 1 + i % 2, (begin, -begin - long), ends)
            halves[c, name] = els
    return out, halves


CORNERS = ((0, 0), (0, 1), (1, 1), (1, 0))                                         # LabyrinthBrassCornerBlock.TURN: lower left, upper left, upper right, lower right


def corner(w):
    """{(column, row): elements} of the four corners of a frame w px wide, made of the rings' own bars: a quarter turn each, a block in radius.
    Each crest lies at a height of its own (bar(), low): round so small a bend a broad bar crosses not only the next one but the two after it too, and what lies in
    one plane flickers. They go down and up again by no more than two steps at a time, the ends too, which meet the straight pieces (0) or another corner; the
    backs differ in the same way."""
    lows, backs = (1, 3, 5, 4, 2), (1, 2, 0, 3, 4)
    many = len(lows)
    r, rm, h, out = 16, 16 - w / 2, pi / 4 / many, {}
    for q, c in enumerate(((1, 1), (0, 1), (0, 0), (1, 0))):
        els = out[c] = []
        for j in range(many):
            f = q * pi / 2 + h * (2 * j + 1)
            m = rm * cos(h)
            ends, n = [e for e, k in (('west', 0), ('east', many - 1)) if j == k], len(els)
            bar(els, 16 - (r + m * cos(f) - 16 * c[0]), r + m * sin(f) - 16 * c[1], 90 - degrees(f), rm * sin(h), (2 * h, 2 * h), w, lows[j], (rm * (f - h), -rm * (f + h)), ends)
            els[n]['to'][2] = r3(16 - LAY * backs[j])
    return out


# the straight legs: turn 0 .. 3 hug the cell's lower, left, upper, right edge as one looks at the front; 'west' is their left end
LEFT = {0: np.array([1, 0, 0]), 1: np.array([0, 1, 0]), 2: np.array([-1, 0, 0]), 3: np.array([0, -1, 0])}
OPP = {'east': 'west', 'west': 'east', 'up': 'down', 'down': 'up'}
NAMES = {(1, 0, 0): 'east', (-1, 0, 0): 'west', (0, 1, 0): 'up', (0, -1, 0): 'down', (0, 0, 1): 'south', (0, 0, -1): 'north'}


def edge(turn, w):
    """The middle of a leg along that edge, and its turn."""
    return ((8, w / 2, 180), (16 - w / 2, 8, -90), (8, 16 - w / 2, 0), (w / 2, 8, 90))[turn]


def leg(turn, w, ends=('west', 'east'), length=16.0, shift=0.0):
    """A straight piece along that edge; shift: px towards its left end."""
    x, y, psi = edge(turn, w)
    els = []
    bar(els, x + LEFT[turn][0] * shift, y + LEFT[turn][1] * shift, psi, length / 2, (0, 0), w, 0, (0, 0), ends)
    return els


def turned(els, q, back=None, about=8.0):
    """The elements turned by q round the cell's middle, or that point; their backs then lie on the side `back`."""
    out = []
    for e in els:
        r, lo, hi = e['rotation'], np.array(e['from'], float), np.array(e['to'], float)
        m = rot(x=r.get('x', 0), y=r.get('y', 0), z=r['z'] if 'z' in r else r['angle'])
        o = np.array(r['origin'], float)
        c, m2, h = q @ (o + m @ ((lo + hi) / 2 - o) - about) + about, q @ m, (hi - lo) / 2
        a = euler(m2)
        faces = {k: ({**v, 'cullface': back} if 'cullface' in v else v) for k, v in e['faces'].items()}
        out.append({'from': [r3(v) for v in c - h], 'to': [r3(v) for v in c + h], 'rotation': {'origin': [r3(v) for v in c], 'x': r3(a[0]), 'y': r3(a[1]), 'z': r3(a[2])}, 'faces': faces})
    return out


def inner(turn, w, way):
    """Two legs that meet in a corner: a second one runs out along the wall at the left (way 1) or right end of the first."""
    wall, end = LEFT[turn] * way, 'west' if way > 0 else 'east'
    first = leg(turn, w, (OPP[end],))
    axis = np.cross([0, 0, 1], wall)                                               # a quarter turn that lays the back, +z, against that wall
    q = np.outer(axis, axis) + np.array([[0, -axis[2], axis[1]], [axis[2], 0, -axis[0]], [-axis[1], axis[0], 0]])
    return first + turned(leg(turn, w, (end,), 16 - FOOT, way * FOOT / 2), q, NAMES[tuple(int(v) for v in wall)])


def outer(turn, w, way):
    """Round the outside of a corner from one leg to the next: four short pieces, 22.5 degrees each, turned about the wall's edge. Each point of the profile runs
    from the end of the one leg's line to that of the other's, so nothing stands out."""
    plates, crest, names = section(w)
    (x, y, psi), along = edge(turn, w), LEFT[turn] * -way
    hub, axis = np.array([x, y, 16.0]) - 8 * along, np.cross([0, 0, -1], along)    # the wall's edge; about it a turn from the front towards the other leg
    k_ = np.array([[0, -axis[2], axis[1]], [axis[2], 0, -axis[0]], [-axis[1], axis[0], 0]])
    middle, half = cos(radians(11.25)), sin(radians(11.25))                        # of a chord whose ends lie at a depth of 1
    els = []
    for i, low in enumerate((LAY, 3 * LAY, 4 * LAY, 2 * LAY)):                     # their sides overlap at the wall's edge, all one tone there: each that much lower than the legs'
        piece, long = [], lambda depth: 2 * (half * depth + HAIR)

        def box(mid, out, along_, across, z0, z1, faces, tilt=0.0):
            ox, oy = hub[0] - sin(radians(psi)) * mid, hub[1] + cos(radians(psi)) * mid
            piece.append({'from': [r3(ox - along_ / 2), r3(oy - across), r3(z0)], 'to': [r3(ox + along_ / 2), r3(oy + across), r3(z1)],
                          'rotation': {'origin': [r3(ox), r3(oy), r3(16 - out)], 'x': r3(tilt), 'y': 0, 'z': r3(psi)}, 'faces': faces})

        def face(key, along_, row=0, rows=None):
            (yk, n), a = AT[key], 25 + 2 * i                                       # the stretch of the strip with the least tarnish
            return {'uv': [r3(a / 4), r3((yk + row) / 4), r3((a + along_) / 4), r3((yk + row + (rows or n)) / 4)], 'texture': '#ring'}

        x_, dep = w / 2, FOOT
        deep = FOOT * middle + low * plates[0][1] * middle / plates[0][0] + 0.05   # the sides reach in under the first slope
        box(0, 0, long(FOOT), w / 2 - low, 16 - deep, 16, {'up': face('out', long(FOOT)), 'down': face('in', long(FOOT))})
        for (dx, dz), k in zip(plates, names):
            n = AT[k][1]
            cut = n if i in (1, 2) else 1                                          # between these two the light changes, and slopes that cross show their ends: one row at a time, so those stay small
            dx, dz = dx / cut, dz / cut
            for j in range(cut):
                lean, wide, m, d, run = degrees(atan2(dz * middle, dx)), hypot(dx, dz * middle), x_ - dx / 2, (dep + dz / 2) * middle, long(dep + dz)
                for sign, name, row in ((1, k, j), (-1, k + '_', n - n // cut - j)):
                    up = d + j % 2 * LAY / cos(radians(lean))                      # rows of one slope overlap a hair
                    box(sign * m, up, run, wide / 2 + 0.01, 16 - up, 16.5 - up, {'north': face(name, run, row, n // cut)}, sign * lean)
                x_, dep = x_ - dx, dep + dz
        box(0, dep * middle, long(dep), crest / 2 + 0.05, 16 - dep * middle, 16.5 - dep * middle, {'north': face(f'c{crest}', long(dep))})
        a = radians(11.25 + 22.5 * i)
        els += turned(piece, np.eye(3) + sin(a) * k_ + (1 - cos(a)) * k_ @ k_, None, hub)
    return els


def model(els):
    return {'parent': 'minecraft:block/block', 'ambientocclusion': False,
            'textures': {'particle': 'mcslime:block/labyrinth_sky_copper_band', 'ring': 'mcslime:block/labyrinth_bronze_ring', 'back': 'mcslime:block/labyrinth_sky_copper_band_top_ctm'},
            'elements': els}


def icon(d, wide=None, at=(8, 8), ro=7.6):
    """A small ring, a little broader the larger the frame is; at: its middle, px from the upper left."""
    t = np.full((16, 16), '', dtype=object)
    wide = wide or 2.1 + 0.15 * d
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - at[0], at[1] - (y + 0.5)
            q, lit = hypot(dx, dy), cos(atan2(dy, dx) - radians(135))
            if ro - wide <= q < ro:
                k = (ro - q) / wide
                if k < 0.25 or k > 0.85:
                    t[y, x] = 'deep' if lit > -0.3 else 'groove'
                elif k < 0.55:
                    t[y, x] = 'shine' if lit > 0.8 else 'light' if lit > 0.2 else 'mid' if lit > -0.5 else 'low'
                else:
                    t[y, x] = 'mid' if lit > 0.3 else 'low' if lit > -0.5 else 'dark'
    return picture(t)


FACINGS = {'north': {}, 'east': {'y': 90}, 'south': {'y': 180}, 'west': {'y': 270}, 'up': {'x': 270}, 'down': {'x': 90}}


def item(name, picture):
    """The files of an item that shows a flat picture."""
    return {f'items/{name}.json': {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{name}'}},
            f'models/item/{name}.json': {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'mcslime:item/{name}'}}, f'textures/item/{name}.png': picture}


def files():
    out = band()
    out['textures/block/labyrinth_bronze_ring.png'] = strip()
    for d, w in [(d, None) for d in WIDTH] + list(WIDE.items()):
        name = f'labyrinth_brass_ring_d{d}' + (f'w{w}' if w else '')
        made, halves = ring(d, w)
        faces = [v for els in made.values() for e in els for v in e['faces'].values()]
        print(f'{name}: {len(made)} cells, {sum("tintindex" not in v for v in faces)} faces, {sum("tintindex" in v for v in faces)} more at the ends, {len(halves)} halves')
        out.update({f'models/block/brass_ring/{name}_c{x}_{y}.json': model(v) for (x, y), v in made.items()})
        out.update({f'models/block/brass_ring/{name}_c{x}_{y}_{way}.json': model(v) for ((x, y), way), v in halves.items()})
        if w:                                                                      # (the block states and items of the others were written by paint_brass_frame.py)
            out.update(item(name, icon(d, 4.6)))
            out[f'blockstates/{name}.json'] = {'variants': {f'cell={i},facing={f}': {'model': f'mcslime:block/brass_ring/{name}_c{x}_{y}', **turn} for i, (x, y) in enumerate(ring_cells(d, w)) for f, turn in FACINGS.items()}}
        else:
            out[f'textures/item/{name}.png'] = icon(d)
    states = {}
    for width in range(4, 15):
        w = width - 1 if width == 13 else width                                    # as below
        if w == width:
            made = corner(w)
            out.update({f'models/block/brass_corner/labyrinth_brass_corner_w{w}_t{t}.json': model(made[c]) for t, c in enumerate(CORNERS)})
        states.update({f'facing={f},turn={t},width={width}': {'model': f'mcslime:block/brass_corner/labyrinth_brass_corner_w{w}_t{t}', **turn} for t in range(4) for f, turn in FACINGS.items()})
    out['blockstates/labyrinth_brass_corner.json'] = {'variants': states}
    out.update(item('labyrinth_brass_corner', icon(7, 5.4, (15.2, 15.2), 14.2)))
    for width in range(4, 15):
        w = width - 1 if width == 13 else width                                    # no ring is 13 px wide: its leg is drawn like the 12 px one
        for turn in range(4):
            for shape, els in {'straight': leg(turn, w), 'inner_left': inner(turn, w, 1), 'inner_right': inner(turn, w, -1), 'outer_left': outer(turn, w, 1), 'outer_right': outer(turn, w, -1)}.items():
                out[f'models/block/brass_band/labyrinth_brass_band_w{width}_t{turn}_{shape}.json'] = model(els)
    far = max(abs(v - 8) for m in out.values() if isinstance(m, dict) for e in m.get('elements', ()) for v in e['from'] + e['to'])
    assert far <= 24, far
    return out


if __name__ == '__main__':
    where = Path(sys.argv[sys.argv.index('--to') + 1]) if '--to' in sys.argv else ASSETS
    sys.exit(1 if save(files(), where) and '--check' in sys.argv else 0)
