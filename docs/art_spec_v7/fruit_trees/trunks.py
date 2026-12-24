"""七種果樹的樹幹、樹枝、樹根：白模和樹皮（工法 H，tools/ssbrush_baker.py）。

繪製前設定卡
1. 這是什麼：果樹的樹幹（底下到樹冠裡，3 到 5 格高）、從樹幹分出去的樹枝、伸進土裡的樹根。
2. 特性：啞光的木頭。每種一種筆觸，照 SR2 自己的貼圖（objPogoTree01、objTreeMango01、objCuberryTree01、objLemonTree01、
   objTreePear01、objPomegraniteTree01、objTreeBark_polaricherry）。
3. 參照：波哥果＝一圈圈往下垂的皺褶；芒果＝直的流紋；立方莓＝扭轉的流紋和凹洞；檸檬、櫻桃＝樺樹的橫斑；刺梨＝木炭，鼓起處有餘燼；花崗石榴＝長波紋和樹節，樹腳是灰藍的石頭。
4. 原版基準：原木側面，16 texel／格，一筆 1 到 2 px，左右常常共用同一色。每種 7 階加點綴色，暗的偏冷、亮的偏暖。

做法：白模（整數 px，斜的用旋轉元素）→ 剔除被蓋住的面 → 每面一塊獨立 UV → 用 3D 座標鋪底紋（繞著樹幹走，轉角和上下段都接得起來）
→ 虛擬相機筆刷（樹幹四周 16 個方向，刷過轉角仍是同一筆）→ 吸回色盤。

    python -I docs/art_spec_v7/fruit_trees/trunks.py <預覽資料夾> [種類…]     只畫，不寫進遊戲
    python -I docs/art_spec_v7/fruit_trees/trunks.py game                      寫進遊戲：textures/block/<種>_trunk.png、
                                                                              models/block/<種>_trunk_<第幾格>.json、<種>_log_root_*.json
"""
import json
import math
import sys
from concurrent.futures import ProcessPoolExecutor
from itertools import repeat
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
ASSETS = ROOT / 'src/main/resources/assets/mcslime'
sys.path.insert(0, str(ROOT / 'tools'))
import ssbrush_baker as sb  # noqa: E402

TAU = 2 * np.pi
RAMPS = {   # dark to light, then the accents
    'pogofruit': ((92, 66, 78), (120, 86, 84), (150, 110, 90), (176, 132, 98), (198, 153, 110), (216, 175, 128), (232, 200, 154), (132, 106, 108)),
    'mint_mango': ((42, 42, 46), (58, 58, 56), (76, 77, 68), (96, 97, 82), (118, 118, 98), (144, 142, 118), (174, 170, 144), (92, 86, 70)),
    'cuberry': ((74, 38, 36), (104, 56, 38), (134, 76, 42), (160, 97, 48), (182, 118, 58), (204, 144, 76), (224, 174, 108), (120, 60, 50)),
    'phase_lemon': ((84, 70, 92), (112, 98, 110), (142, 134, 126), (166, 162, 138), (184, 182, 150), (202, 200, 166), (220, 217, 188), (128, 112, 124)),
    'prickle_pear': ((32, 30, 40), (44, 41, 50), (58, 53, 61), (74, 66, 72), (94, 80, 82), (118, 98, 94), (146, 122, 112), (118, 58, 48), (170, 84, 52), (222, 128, 68)),
    'pomegranite': ((84, 72, 118), (108, 92, 138), (134, 112, 152), (156, 128, 164), (176, 146, 176), (196, 168, 188), (216, 194, 204), (122, 106, 156),
                    (46, 49, 64), (62, 67, 82), (80, 86, 101), (102, 108, 121)),          # its rocks
    'polaricherry': ((58, 34, 54), (80, 44, 62), (104, 55, 71), (128, 66, 82), (150, 80, 94), (174, 100, 108), (198, 130, 130), (92, 56, 78)),
}


def soft(ramp):
    """The user, 2026-12-24: 「對比度太高了也要修喔」. The tones drawn in towards the bark's own middle colour, the dark ones most."""
    r = np.array(ramp, float)
    mid = (r[3] + r[4]) / 2
    keep = np.array([0.46, 0.5, 0.58, 0.8, 0.8, 0.62, 0.55, 0.5, *[0.75] * 4])[:len(r), None]
    if len(r) == 10:                                                            # the embers stay warm, only duller
        keep[7:] = (0.6,), (0.66,), (0.68,)
    return tuple(tuple(int(round(v)) for v in q) for q in mid + (r - mid) * keep)


RAMPS = {kind: soft(ramp) for kind, ramp in RAMPS.items()}
# trunk: (from y, to y, width, x, z) in px, x z from its middle; limbs: (x, y, z, yaw, lean from upright, length, width);
# root: width, height, how far a short one reaches, how it slopes
SHAPES = {
    'pogofruit': ([(0, 5, 16, 0, 0), (5, 10, 22, 0, 0), (10, 21, 28, 0, 0), (21, 28, 22, 0, 0), (28, 64, 16, 0, 0)], [(8, 27, 0, 90, 27.5, 15, 8), (-8, 27, 1, -97.5, 25, 15, 8)], (6, 6, 13, 15)),
    'mint_mango': ([(0, 5, 16, 1, 0), (5, 13, 12, -1, 0), (13, 23, 10, -3, 0), (23, 33, 8, -4, 0), (33, 42, 8, -3, 0), (42, 64, 8, 0, 0)], [(0, 36, 0, 20, 42.5, 18, 4), (0, 36, 0, 140, 42.5, 18, 4), (0, 36, 0, 260, 42.5, 18, 4)], (6, 6, 15, 15)),
    'cuberry': ([(0, 7, 16, 0, 0), (7, 19, 12, 0, 0), (19, 29, 14, 0, 0)], [(3, 27, 0, 90, 15, 20, 8), (-3, 26, 1, -97.5, 25, 20, 6), (0, 17, -4, 200, 47.5, 9, 4)], (6, 6, 13, 15)),
    'phase_lemon': ([(0, 6, 20, 0, 0), (6, 13, 18, 0, 0), (13, 25, 14, 0, 0), (25, 34, 16, 0, 0)], [(4, 29, 4, 45, 35, 16, 6), (4, 29, -4, 135, 35, 16, 6), (-4, 29, -4, 225, 35, 16, 6), (-4, 29, 4, 315, 35, 16, 6), (6, 18, 3, 70, 55, 8, 4)], (8, 6, 12, 15)),
    'pomegranite': ([(0, 8, 18, 0, 0), (8, 18, 14, 0, 0), (18, 34, 12, 0, 0), (34, 80, 10, 0, 0)], [(-3, 30, 0, -90, 57.5, 7, 6)], (6, 8, 15, 15)),
    'prickle_pear': ([(0, 7, 20, 0, 0), (7, 17, 16, 0, 0), (17, 29, 14, 0, 0), (29, 64, 16, 0, 0)], [(5, 14, 2, 75, 62.5, 7, 6)], (6, 6, 18, 12.5)),
    'polaricherry': ([(0, 7, 16, 0, 0), (7, 20, 12, 0, 0), (20, 28, 16, 0, 0)], [(3, 26, 0, 90, 30, 22, 8), (-3, 26, 1, -97.5, 35, 22, 6)], (6, 6, 13, 15)),
}
SPECIES = tuple(SHAPES)
STRAND = {'pogofruit': 5, 'mint_mango': 4.6, 'cuberry': 4.6, 'phase_lemon': 5, 'prickle_pear': 5, 'pomegranite': 7, 'polaricherry': 5}     # px a strand is wide


def white(kind):
    """The white model: its elements (trunk px, x z from the trunk's middle, y up) and what each one is."""
    stem, limbs, (rw, rh, reach, drop) = SHAPES[kind]
    out = []

    def add(a, b, part, at=None, yaw=0.0, lean=0.0, **more):
        e = {'from': list(a), 'to': list(b)}
        if at is not None:
            e['rotation'] = {'x': lean, 'y': yaw, 'z': 0, 'origin': list(at)}
        out.append((e, {'part': part, **more}))

    for y0, y1, w, x, z in stem:
        cuts = [y0, *(y for y in range(16, 96, 16) if y0 < y < y1), y1]
        c, h = (4 if w >= 26 else 3 if w >= 18 else 2 if w >= 12 else 0), w // 2
        for a, b in zip(cuts, cuts[1:]):                                        # corners cut square: a core and a slab on two of its sides
            at = dict(w=w, x=x, z=z, cell=a // 16, end=b % 16 == 0)
            add((x - h, a, z - h + c), (x + h, b, z + h - c), 'stem', **at)
            if c:
                add((x - h + c, a, z - h), (x + h - c, b, z - h + c), 'stem', **at)
                add((x - h + c, a, z + h - c), (x + h - c, b, z + h), 'stem', **at)
    for x, y, z, yaw, lean, long, w in limbs:
        add((x - w // 2, y - 3, z - w // 2), (x + w // 2, y + long, z + w // 2), 'limb', (x, y, z), yaw, lean, w=w, x=x, z=z, cell=y // 16)
    for name, long, off in (('short', reach, 200), ('long', round(reach * 1.35), 260)):     # the roots, painted apart from the trunk
        add((off - rw // 2, -6, 0), (off + rw // 2, rh, long), 'root', (off, 0, 0), 0, drop, w=rw, x=off, z=0, name=name, long=long, h=rh + 6)
    add((320 - 3, 0, -3), (320 + 3, 16, 3), 'post', w=6, x=320, z=0, end=True)                # a log put down by hand
    return out


class Canvas(sb.ScreenSpaceCanvas):
    """The baker's canvas; what a camera sees is worked out once for each direction."""

    def _visible_from(self, to_eye, where=None):
        seen = self.__dict__.setdefault('seen', {})
        k = tuple(np.round(to_eye, 3))
        if k not in seen:
            seen[k] = super()._visible_from(to_eye)
        ys, xs = seen[k]
        if where is None:
            return ys, xs
        m = where[ys, xs]
        return ys[m], xs[m]


class Bark:
    def __init__(self, kind):
        self.kind, self.g = kind, np.random.default_rng([11, *map(ord, kind)])
        self.ramp = np.array(RAMPS[kind], np.float32) / 255
        self.model = white(kind)
        self.cubes = sb.parse_mc_model({'elements': [e for e, _ in self.model]})
        self.removed = sb.cull_hidden_faces(self.cubes)
        gone = set(self.removed)
        for c, (e, i) in zip(self.cubes, self.model):
            if i['part'] == 'stem' and i['end'] and 'up' not in c.faces:         # the cut end of a trunk felled at this block
                c.faces.append('up')
                gone.discard((c.idx, 'up'))
            drop = {'post': (), 'stem': ('down',), 'limb': ('down',), 'root': ('down', 'north')}[i['part']]
            for f in drop:
                if f in c.faces:
                    c.faces.remove(f)
                    gone.add((c.idx, f))
        self.removed = sorted(gone)
        self.rects, self.w, self.h = sb.pack_unique_uvs(self.cubes, 1.0)
        self.c = Canvas(self.cubes, self.rects, self.w, self.h)
        self.around()

    def around(self):
        """Each texel's place on the bark: p round the trunk (0 to 1), y along it (px), per: px round it, and what it is."""
        c, s = self.c, self.c.pos.shape[:2]
        self.p, self.y, self.per = np.zeros(s), np.zeros(s), np.ones(s)
        self.stem, self.end, self.under, self.lip = (np.zeros(s, bool) for _ in range(4))
        segs = SHAPES[self.kind][0]
        for r in self.rects:
            i = self.model[r.cube.idx][1]
            m = (slice(r.py, r.py + r.ph), slice(r.px, r.px + r.pw))
            q = r.cube.to_local(c.pos[m].reshape(-1, 3)).reshape(r.ph, r.pw, 3)
            x, y, z, w = q[..., 0] - i['x'], q[..., 1], q[..., 2] - i['z'], i['w']
            f, turn = r.face, 0.0
            if i['part'] == 'post':
                y = np.abs(y - 8) if f not in ('up', 'down') else y             # its two ends alike, so posts stand on each other without a break
            if i['part'] == 'root':                                             # it lies: along it is away from the trunk, round it is x and up
                x, y, z = x, -z, np.where(f in ('up', 'south'), w / 2, y * 1.0)
                f = 'south' if f in ('up', 'south') else f
                turn = 0.31
            side = {'south': 0, 'east': 1, 'north': 2, 'west': 3}
            if f in side:
                a = (x, -z, -x, z)[side[f]]
                self.p[m] = ((side[f] + 0.5 + np.clip(a / w, -0.5, 0.5)) / 4 + turn) % 1
                self.y[m] = y
            else:                                                               # a ledge: the bark goes on inwards
                far = np.maximum(np.abs(x), np.abs(z))
                k = np.where(np.abs(z) >= np.abs(x), np.where(z > 0, 0, 2), np.where(x > 0, 1, 3))
                a = np.choose(k, (x, -z, -x, z))
                self.p[m] = ((k + 0.5 + np.clip(a / np.maximum(far * 2, 1), -0.5, 0.5)) / 4) % 1
                self.y[m] = r.cube.to[1] + (w / 2 - far)
                if i['part'] == 'post':
                    self.end[m] = True
                    continue
                top = i['part'] == 'limb' or (i.get('end') and (r.cube.idx, 'up') and not any(s0[0] == r.cube.to[1] and s0[2] < w for s0 in segs))
                self.end[m] = bool(top)
            if i['part'] == 'stem':
                self.stem[m] = True
                self.per[m] = 4 * segs[len(segs) // 2 - (len(segs) > 4)][2]      # the same number of strands all the way up
                if f in side:
                    k = next(n for n, s0 in enumerate(segs) if s0[0] <= r.cube.frm[1] < s0[1])
                    if k + 1 < len(segs) and segs[k + 1][2] > segs[k][2]:
                        self.under[m] |= y > segs[k][1] - 2
                    if k + 1 < len(segs) and segs[k + 1][2] < segs[k][2]:
                        self.lip[m] |= y > segs[k][1] - 1
            else:
                self.per[m] = 4 * w
                if i['part'] == 'limb':
                    self.y[m] += i['x'] * 1.7
        self.ink = c.mask & ~self.end

    # ------------------------------------------------------------------------------------------------ the ground texture

    def wave(self, a, kp, wy, n=3):
        """A soft field over the bark: whole turns round the trunk, so it meets itself."""
        g, f = self.g, 0
        for _ in range(n):
            f = f + np.sin(TAU * (g.integers(-kp, kp + 1) * self.p + self.y / wy * g.uniform(0.6, 1.4)) + g.random() * TAU)
        return a * f / n

    def strands(self, sway, twist=0.0, dark=1.0, line=0.2, vary=0.7):
        n = np.maximum(3, np.round(self.per / STRAND[self.kind]))
        f = self.p + (sway * np.sin(TAU * self.y / 46 + 1) + self.wave(sway * 1.3, 2, 34, 4) + twist * self.y) / self.per
        f = f + 0.022 * np.sin(TAU * f * 3 + 1)                                  # some strands broad, some thin
        at = (f % 1) * n
        which, across = at.astype(int), at % 1
        own = 3.2 + vary * np.sin(which * 2.4 + 0.7) + self.wave(0.35, 2, 20)
        t = own + 0.9 * ((across > line) & (across < 0.52)) - 0.8 * (across > 0.76)
        shut = np.sin(TAU * self.y / 27 + which * 2.4) > 0.68
        return np.where(across < line, np.where(shut, own - 0.6, dark), t)

    def ground(self):
        k, y, p = self.kind, self.y, self.p
        if k == 'pogofruit':
            u = y + 1.7 * np.sin(TAU * p * 2 + 0.6) + 1.0 * np.sin(TAU * p * 3 + y / 17) + 0.5 * np.sin(TAU * p * 5 + 2)
            u = u + 1.6 * np.sin(u / 7.3)                                        # folds of uneven height
            d = 1 - (u / 10.5) % 1                                              # 0 at a fold's top, 1 at its foot
            t = 5.4 - 3.0 * d ** 1.6 + self.wave(0.5, 2, 16)
            t = np.where(d > 0.8, np.where(d > 0.9, 0.7, np.where(np.sin(TAU * p * 4 + y) > -0.3, 7, 2)), t)
            return t
        if k == 'mint_mango':
            return self.strands(1.6) - np.clip(1.2 - y / 12, 0, 1.2) + np.clip((y - 20) / 16, 0, 0.8)      # dark at the foot, pale higher up
        if k == 'cuberry':
            return self.strands(2.0, 0.42, 0.9, 0.2, 0.55) + 0.3
        if k == 'prickle_pear':
            return self.strands(1.5, 0, 0.5) - 0.9
        if k == 'pomegranite':
            return self.strands(4.2, 0, 0.2, 0.19, 0.3) + 0.8
        return {'phase_lemon': 4.4, 'polaricherry': 3.4}[k] + self.wave(0.8, 2, 13, 4) + self.wave(0.5, 3, 5)

    # ------------------------------------------------------------------------------------------------ the brush

    def spot(self, where):
        """A texel to paint at, and the camera (one of 16 round the trunk) that looks at it."""
        ys, xs = np.nonzero(where)
        j = int(self.g.integers(len(ys)))
        y, x = ys[j], xs[j]
        n = self.c.nrm[y, x]
        yaw = np.arctan2(n[0], n[2]) if abs(n[1]) < 0.9 else self.g.random() * TAU
        yaw = np.round((yaw + self.g.uniform(-0.45, 0.45)) / (TAU / 16)) * TAU / 16
        return self.c.pos[y, x].copy(), (float(np.sin(yaw)), 0.12 if abs(n[1]) < 0.5 else 0.9, float(np.cos(yaw)))

    def stroke(self, tone, dx, dy, radius=0.62, where=None, at=None):
        at, eye = at or self.spot(self.ink if where is None else self.ink & where)
        near = self.ink & (np.linalg.norm(self.c.pos - at, axis=-1) < np.hypot(dx, dy) + radius + 2.5)
        self.c.screen_space_brush(eye, at, (0, 0), (dx, dy), radius, self.ramp[tone], 1.0, 1.0, near)
        return at, eye

    def strokes(self):
        g, k, many = self.g, self.kind, int(self.ink.sum())
        flat = self.tone0
        lit = (flat > 3.3) & (flat < 6.5)
        if k == 'pogofruit':
            for _ in range(many // 70):
                self.stroke(int(g.choice([6, 5, 5, 3, 3])), g.uniform(3, 7), g.uniform(-0.8, 0.8), 0.6, lit)
        elif k in ('phase_lemon', 'polaricherry'):
            pale, dark = ((6, 5, 3), (0, 1)) if k == 'phase_lemon' else ((5, 4, 2), (1, 0))
            for _ in range(many // 34):                                         # fine streaks round the trunk
                self.stroke(int(g.choice(pale)), g.uniform(3, 8), g.uniform(-0.5, 0.5), 0.55)
            for _ in range(many // (120 if k == 'phase_lemon' else 170)):        # the dark bands: thick in the middle, running out at both ends
                n, tone, bow = g.uniform(5, 12), dark[int(g.random() < 0.3)], g.uniform(-0.8, 0.8)
                at = self.stroke(tone, n / 2, bow, 0.6)
                self.stroke(tone, -n / 2, bow, 0.6, at=at)
                if n > 7:
                    self.stroke(dark[0], n / 5, 0, g.uniform(1.1, 1.7), at=at)
        else:
            slope = {'cuberry': -0.42}.get(k, 0)
            up, dim, n = {'mint_mango': (5, 7, 80), 'cuberry': (6, 2, 130), 'prickle_pear': (4, 1, 90), 'pomegranite': (6, 5, 170)}[k]
            for _ in range(many // n):
                long = g.uniform(3, 8)
                self.stroke(up, slope * long + g.uniform(-0.5, 0.5), long, 0.55, lit if k != 'prickle_pear' else None)
            for _ in range(many // (n * 2)):
                long = g.uniform(3, 7)
                self.stroke(dim, slope * long, long, 0.55)
            if k in ('mint_mango', 'cuberry'):                                  # hollows: dark, long, the lower lip lit
                for _ in range(3 if k == 'cuberry' else 2):
                    long = g.uniform(5, 8)
                    at = self.stroke(1, slope * long, long, 1.9, self.stem)
                    self.stroke(0, slope * long, long, 1.1, at=at)
                    low = (at[0] + np.array([0, -1.6, 0]), at[1])
                    self.stroke(5, 1.4, 0, 0.6, at=low)
            if k == 'pomegranite' or k == 'mint_mango':                        # knots: rings, taller than wide
                for _ in range(5 if k == 'pomegranite' else 1):
                    at = self.spot(self.ink & self.stem)
                    for radius, tone in ((4.1, 5), (3.3, 1), (2.2, 4), (1.1, 1)):
                        self.stroke(tone, 0, 2.0, radius, at=at)
            if k == 'prickle_pear':                                              # embers under the bark: a dull patch, brighter in its middle, cracks left dark
                crack = flat < 0.9
                for _ in range(max(4, many // 420)):
                    at = self.spot(self.ink & ~crack)
                    s, lean = g.uniform(1.5, 2.6), g.uniform(-1, 1)
                    keep = self.c.rgba.copy()
                    self.stroke(7, lean, g.uniform(1.5, 3.5), s, at=at)
                    self.stroke(8, lean * 0.6, 1.2, s * 0.62, at=at)
                    if s > 1.8:
                        self.stroke(9, 0, 0.5, s * 0.34, at=at)
                    self.c.rgba[crack] = keep[crack]

    def rocks(self):
        """The pomegranite stands in grey-blue rocks: its lowest step and its roots."""
        c, g, foot = self.c, self.g, SHAPES[self.kind][0][0][1]
        m = np.zeros(c.mask.shape, bool)
        for r in self.rects:
            i = self.model[r.cube.idx][1]
            if i['part'] == 'root' or (i['part'] == 'stem' and r.cube.to[1] <= foot):
                m[r.py:r.py + r.ph, r.px:r.px + r.pw] = True
        at = c.pos[m]
        grid = np.unique(np.round(at / 7.0), axis=0) * 7.0
        seed = grid + g.uniform(-2.6, 2.6, grid.shape)
        d = np.linalg.norm((at[:, None] - seed[None]) * (1, 1.25, 1), axis=-1)
        two = np.argsort(d, 1)[:, :2]
        near, far = np.take_along_axis(d, two, 1).T
        up = (at - seed[two[:, 0]])[:, 1]
        tone = 9.5 + 0.45 * np.sin(two[:, 0] * 2.1) + 0.32 * np.clip(up, -2, 3)          # each stone lit on its upper side
        c.rgba[m, :3] = self.ramp[np.where(far - near < 1.0, 8, np.clip(np.round(tone), 9, 11)).astype(int)]

    def paint(self):
        c, k = self.c, self.kind
        t = self.ground()
        t = t - 1.3 * self.under + 0.9 * self.lip - 0.7 * (self.stem & (self.y < 1.5))
        self.tone0 = t
        many = len(self.ramp)
        tone = np.where(t >= 6.99, np.clip(np.round(t), 0, many - 1), np.clip(np.round(t), 0, 6)).astype(int)
        c.rgba[..., :3] = self.ramp[tone]
        c.rgba[..., 3] = c.mask
        self.strokes()
        if k == 'pomegranite':
            self.rocks()
        # cut ends: rings of the lighter wood inside a rim of bark
        d = self.y
        for r in self.rects:
            m = (slice(r.py, r.py + r.ph), slice(r.px, r.px + r.pw))
            if self.end[m].any():
                i = self.model[r.cube.idx][1]
                deep = d[m] - r.cube.to[1] if i['part'] in ('stem', 'post') else d[m] - r.cube.to[1] - i['x'] * 1.7
                ring = np.where(deep < 1, 2, np.where(np.floor(deep) % 3 == 1, 4, np.where(np.floor(deep) % 3 == 2, 6, 5)))
                c.rgba[m][..., :3] = self.ramp[ring.astype(int)]
        c.snap_to_palette(self.ramp)
        c.share_horizontal(0.3, 0.1)
        return self


def show(b, path):
    """The trunk alone from six sides, and the unfolded faces."""
    sb.render_preview(b.c, path, b.kind, center=(0, 30, 0), span=74, px_per_unit=5)


START = {'pogofruit': 4, 'mint_mango': 4, 'cuberry': 5, 'phase_lemon': 6, 'pomegranite': 6, 'prickle_pear': 6, 'polaricherry': 5}      # how far from the trunk's middle a root begins


def write(kind):
    """Into the game: the trunk cut into pieces one block high, and the roots in the block beside it."""
    b = Bark(kind).paint()
    b.c.save_png(ASSETS / f'textures/block/{kind}_trunk.png')
    a = np.asarray(b.c.to_image().convert('RGB'))                                       # what flies off when it is broken: a piece of its bark
    big = max((r for r in b.rects if b.model[r.cube.idx][1]['part'] == 'stem' and r.face != 'up'), key=lambda r: min(r.pw, 16) * min(r.ph, 16))
    q = a[big.py:big.py + min(16, big.ph), big.px:big.px + min(16, big.pw)]
    Image.fromarray(np.pad(q, ((0, 16 - q.shape[0]), (0, 16 - q.shape[1]), (0, 0)), 'symmetric')).save(ASSETS / f'textures/block/{kind}_log.png')
    faces = {}
    for r in b.rects:
        u = [round(v, 4) for v in (r.px / b.w * 16, r.py / b.h * 16, (r.px + r.pw) / b.w * 16, (r.py + r.ph) / b.h * 16)]
        faces.setdefault(r.cube.idx, {})[r.face] = {'uv': u, 'texture': '#bark'}
    head = {'parent': 'minecraft:block/block', 'textures': {'particle': f'mcslime:block/{kind}_log', 'bark': f'mcslime:block/{kind}_trunk'}}

    def save(name, elements):
        (ASSETS / f'models/block/{name}.json').write_text(json.dumps({**head, 'elements': elements}, indent=1) + '\n', encoding='utf-8', newline='\r\n')

    pieces = {}
    for n, (e, i) in enumerate(b.model):
        if i['part'] == 'root':
            for k in range(4):
                yaw = -22.5 + 22.5 * k
                x, z = 8 + math.sin(math.radians(yaw)) * START[kind], -8 + math.cos(math.radians(yaw)) * START[kind]
                x += .25 if k == 1 else 0                               # a straight root's side would lie in the plane of the trunk's foot
                w = i['w'] / 2
                box = {'from': [x - w, -6, z], 'to': [x + w, i['h'] - 6, z + i['long']], 'rotation': {'x': SHAPES[kind][2][3], 'y': yaw, 'z': 0, 'origin': [x, 0, z]}}
                box = json.loads(json.dumps(box), parse_float=lambda v: round(float(v), 4))
                save(f'{kind}_log_root_{i["name"]}_{k}', [{**box, 'faces': faces[n]}])
            continue
        if i['part'] == 'post':
            side = {q: {**v, **({'cullface': q} if q in ('up', 'down') else {})} for q, v in faces[n].items()}
            save(f'{kind}_log', [{'from': [5, 0, 5], 'to': [11, 16, 11], 'faces': side}])
            continue
        k = i['cell']
        at = lambda q: [q[0] + 8, q[1] - 16 * k, q[2] + 8]
        box = {'from': at(e['from']), 'to': at(e['to'])}
        assert all(-16 <= v <= 32 for v in box['from'] + box['to']), (kind, box)
        if 'rotation' in e:
            box['rotation'] = {**e['rotation'], 'origin': at(e['rotation']['origin'])}
        f = {q: dict(v) for q, v in faces.get(n, {}).items()}
        if i['part'] == 'stem' and i['end'] and 'up' in f:
            f['up']['cullface'] = 'up'                                          # the cut end: only drawn when the block above is no longer the trunk
        if f:
            pieces.setdefault(k, []).append({**box, 'faces': f})
    for k, elements in pieces.items():
        save(f'{kind}_trunk_{k}', elements)
    return f'{kind} pieces {sorted(pieces)} faces {[sum(len(e["faces"]) for e in pieces[k]) for k in sorted(pieces)]} picture {b.w}'


def job(kind, out):
    b = Bark(kind).paint()
    b.c.save_png(out / f'{kind}_trunk.png')
    show(b, out / f'{kind}_view.png')
    return f'{kind} {len(b.model)} elements {len(b.rects)} faces {b.w}x{b.h}'


if __name__ == '__main__':
    if sys.argv[1] == 'game':
        with ProcessPoolExecutor(4) as pool:
            print(*pool.map(write, SPECIES), sep='\n')
        raise SystemExit
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    with ProcessPoolExecutor(4) as pool:
        print(*pool.map(job, sys.argv[2:] or SPECIES, repeat(out)), sep='\n')
