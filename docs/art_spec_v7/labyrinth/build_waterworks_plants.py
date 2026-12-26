"""Waterworks 的海草和手指珊瑚（6 個方塊）。

繪製前設定卡
1. 這是什麼：Strand 下方水室裡最多的植物，長在沙地、花槽和水裡。
     labyrinth_broad_seaweed          寬葉海草      decoSeaweed05／06（259＋29 叢）
     labyrinth_bubble_seaweed         泡泡海草      decoSeaweed03（53 叢）
     labyrinth_tall_bubble_seaweed    高泡泡海草    decoSeaweed02／04（108＋18 叢；04 是一株高的旁邊圍幾株矮的）
     labyrinth_blue_finger_coral      藍手指珊瑚    bushReef02（105 叢）
     labyrinth_pink_finger_coral      粉紅手指珊瑚  bushReef01（51 叢，其中 28 叢旁邊多幾支小管）
     labyrinth_yellow_finger_coral    黃手指珊瑚    bushReef03（35 叢）
2. 特性：海草啞光、柔軟，寬葉邊緣是大波浪，朝上的一面亮、背面暗一階；細莖扁扁的，由深青藍往上變成灰綠，氣囊淺綠帶粉白。
   珊瑚是粗短的圓頭手指，會發光：藍色根部最深、指尖最亮；粉紅相反，根部最亮；黃色由灰綠到奶油黃（SR2 白光下奶油黃，紫光下杏桃色）。底座是暗紫的小礁石，不發光。
3. 現實參照：寬葉海草＝裙帶菜（葉緣波浪、中肋）；泡泡海草＝馬尾藻（細莖上一顆顆氣囊）；手指珊瑚＝軸孔珊瑚、指形軟珊瑚。
4. 原版基準：block/large_fern（葉叢的明度）、block/kelp（細莖和氣囊）、block/sea_pickle（會發光的圓頭短柱）。
   尺寸照 SR2 模型的 50%（1 公尺＝8 px，使用者 2026-12-23 定的）。葉子和手指的方向、長度、粗細取自 SR2 模型，顏色照使用者的錄影
   （play4 第 000 段 2:42、2:48、4:48，第 001 段 3:04、4:24），只把那裡的紫光拿掉一些。

    python -I docs/art_spec_v7/labyrinth/build_waterworks_plants.py [--check]
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import numpy as np  # noqa: E402

import sky_kit as kit  # noqa: E402
from build_sky_plants import bent, leaf, one, two  # noqa: E402
from leaf_kit import Leaf, NONE, Sheet, Sprite, ramp, rot, table  # noqa: E402

BROAD = ramp('#1d3c43', '#264f55', '#2e6465', '#387b71', '#47927c', '#63ab8d', '#8cc6a4')
RIB = ramp('#2f5c5e', '#43796f', '#5c9682', '#7fb397')
STEM = ramp('#34525f', '#40656f', '#527a7f', '#68928e', '#80a89d', '#98bdac')
BUBBLE = ramp('#4a7d84', '#5d9594', '#75ada5', '#90c3b6', '#acd6c8', '#c9e5da')
BLUE = ramp('#1a2f73', '#21418f', '#2b57ae', '#3a70cc', '#5089e2', '#6ea5f1', '#8fbffa', '#b4d8fd')
PINK = ramp('#a52a74', '#c63a8b', '#e452a3', '#f670b8', '#fd93cd', '#ffb6df', '#ffd8ee')
YELLOW = ramp('#62623f', '#87794a', '#b19158', '#d8ad68', '#f0c67d', '#fadb9c', '#fff0c6')
WINE = ramp('#34163a', '#481d48', '#5f2857', '#783668', '#93487c', '#b06494')              # the blue coral's foot
SLATE = ramp('#2b2440', '#393052', '#483d65', '#594c77', '#6d5d8c', '#8675a3')             # the pink one's
LIP = ramp('#7c4688', '#a35fa6', '#c883c2', '#e2a8da')                                     # the edge its fingers grow out of


# ------------------------------------------------------------------------------------------------ boxes with a sprite on each face

NORMAL = {'up': (0, 1, 0), 'down': (0, -1, 0), 'north': (0, 0, -1), 'south': (0, 0, 1), 'west': (-1, 0, 0), 'east': (1, 0, 0)}
SIDES = ('south', 'north', 'east', 'west')


class Stick(kit.El):
    """A box w x h x w, its foot at a point, h px long towards its own y. skins: {face: sprite}, drawn as seen from outside, foot down."""

    def __init__(self, foot, m, w, h, skins, glow=0):
        super().__init__(np.array(foot, float) + m @ np.array([0, h / 2, 0]), (w, h, w), m, 'skin', ' '.join(skins))
        self.skins, self.glow = skins, glow

    def end(self, back=0.0):
        return self.c + self.m @ np.array([0, self.h[1] - back, 0])


class Skins(Sheet):
    """A sheet for leaves and boxes."""

    def element(self, e, by=(0, 0, 0), scale=1.0, mid=None):
        if isinstance(e, Leaf):
            return super().element(e, by, scale, mid)
        c = e.c + np.array(by, float) if mid is None else 8 + scale * (e.c - mid)
        h, d = e.h * scale, 3 if scale == 1.0 else 4
        out = {'from': [kit.num(v, d) for v in c - h], 'to': [kit.num(v, d) for v in c + h]}
        turns = [kit.num(v) for v in kit.euler(e.m)]
        axes = [(k, v) for k, v in zip('xyz', turns) if v]
        if axes:
            out['rotation'] = {'origin': [kit.num(v, d) for v in c], **({'axis': axes[0][0], 'angle': axes[0][1]} if len(axes) == 1 else dict(zip('xyz', turns)))}
        out['shade_direction_override'] = 'up'
        if e.glow:
            out['light_emission'] = e.glow
        out['faces'] = {f: {'uv': self.middle(e, f), 'texture': '#0'} for f in e.faces}
        return out

    def middle(self, e, f):
        """The uv of a face: its sprite, or as much of the sprite's middle as the face is large."""
        _, _, w, h = self.at[e.skins[f]]
        s = 2 * e.h
        du, dv = (w - s[2 if f in ('east', 'west') else 0]) / 2, (h - s[2 if f in ('up', 'down') else 1]) / 2
        a, b, c, d = self.uv(e.skins[f])
        k = 16 / self.size
        return [kit.num(v, 4) for v in (a + du * k, b + dv * k, c - du * k, d - dv * k)]

    def model(self, els, by=(0, 0, 0)):
        return self.solid(super().model(els, by), els)

    def item(self, els, size=15.0, turn=(20, 30, 0)):
        return self.solid(super().item(els, size, turn), els)

    @staticmethod
    def solid(m, els):
        if not isinstance(els[0], Leaf):
            del m['render_type']
        return m


def lit(m, f):
    """How light a side is, 0 to 3, by the game's own shading: turned up, north and south, east and west, turned down."""
    n = m @ np.array(NORMAL[f], float)
    v = n[0] ** 2 * .6 + n[2] ** 2 * .8 + n[1] ** 2 * (1 if n[1] > 0 else .5)
    return 3 if v > .87 else 2 if v > .73 else 1 if v > .6 else 0


def grain(seed, w, h, share):
    """-1 here and there, in runs of two."""
    r = np.random.default_rng(int(round(seed * 10)))
    out = np.zeros((h, w), int)
    for j in range(h):
        if r.random() < share:
            i = r.integers(0, max(1, w - 1))
            out[j, i:i + 2] = -1
    return out


def tones(rows, w, colours, more=0):
    """Rows of one tone each -> whole numbers into the ramp."""
    return np.clip(np.round(np.repeat(np.array(rows, float)[:, None], w, 1)).astype(int) + more, 0, len(colours) - 1)


def ring(sp, key, y0, y1, side, rows, colours, x=8.0, z=8.0):
    """A round slice: four boxes across each other, side px wide and as long as that makes an outline with eight sides."""
    long, out = side / math.tan(math.radians(22.5)), []
    for k in range(3):
        one(sp, f'{key}{k}', tones(np.array(rows) - (0, .6, .3)[k], side, colours), colours)
    one(sp, f'{key}t', tones([rows[0] + .6] * math.ceil(long), side, colours), colours)
    for k in range(4):
        e = kit.El((x, (y0 + y1) / 2 - .2 * k, z), (side, y1 - y0, long), rot(y=45 * k), 'skin', 'south north up')
        a = f'{key}{(0, 2, 1, 2)[k]}'
        e.skins, e.glow = {'south': a, 'north': a, 'up': f'{key}t'}, 0
        out.append(e)
    return out


def cone(sp, key, y0, r0, r1, length, rows, colours, x=8.0, z=8.0):
    """A round slice that narrows or widens: eight plates, length px long, r0 px from the axis at height y0 and r1 at their upper end,
    each as wide as closes them where they are widest. rows: tones from the top. Gives back the plates and the height of that end."""
    dy, side = math.sqrt(length ** 2 - (r1 - r0) ** 2), 2 * max(r0, r1) * math.tan(math.radians(22.5)) + .02
    turn, w, out = math.degrees(math.atan2(r0 - r1, dy)), math.ceil(side), []
    for k in range(3):
        one(sp, f'{key}{k}', tones(np.array(rows) - (0, .5, .25)[k], w, colours, grain(w * 11 + k + length, w, length, .14)), colours)
    for k in range(8):
        m = rot(y=45 * k) @ rot(x=-turn)
        c = rot(y=45 * k) @ (np.array([0, y0 + dy / 2, (r0 + r1) / 2]) + rot(x=-turn) @ np.array([0, 0, -.5])) + np.array([x, 0, z])
        e = kit.El(c, (side, length, 1), m, 'skin', 'south')
        e.skins, e.glow = {'south': f'{key}{(0, 2, 1, 2)[k % 4]}'}, 0
        out.append(e)
    return out, y0 + dy


def lid(sp, key, y, r, tone, colours, x=8.0, z=8.0):
    """What closes a hollow foot: two squares across each other."""
    w = math.floor(2 * r * .77)
    one(sp, key, np.full((w, w), tone), colours)
    out = []
    for k in range(2):
        e = kit.El((x, y - .5 - .2 * k, z), (w, 1, w), rot(y=45 * k), 'skin', 'up')
        e.skins, e.glow = {'up': key}, 0
        out.append(e)
    return out


def used(sp, kinds):
    """Without the sprites that nothing shows."""
    names = {k for els in kinds for e in els for k in ((e.mat, e.upper) if isinstance(e, Leaf) else e.skins.values())}
    return {k: v for k, v in sp.items() if k in names}, kinds


# ------------------------------------------------------------------------------------------------ the corals

def finger_skins(sp, key, w, h, colours, rows, tip, by=(-1.5, -.7, .1, .8)):
    """The sides of a finger in the four lights of lit(), its end and the smaller knob on it. rows: tones from its end to its foot."""
    rows = np.interp(np.arange(h), np.linspace(0, h - 1, len(rows)), rows)
    for k, add in enumerate(by):
        t = np.repeat((rows + add)[:, None], w, 1)
        t[:, -1] -= .45 * (w > 2)                               # rounder: its right edge turns away
        one(sp, f'{key}{k}', np.clip(np.round(t).astype(int) + grain(h * 5 + k + w, w, h, .2), 0, len(colours) - 1), colours)
        one(sp, f'{key}k{k}', np.full((1, w - 1), int(round(np.clip(tip + add, 0, len(colours) - 1)))), colours)
    one(sp, f'{key}e', np.full((w, w), int(round(rows[0]))), colours)
    one(sp, f'{key}c', np.full((w - 1, w - 1), int(round(min(tip + .7, len(colours) - 1)))), colours)


def finger(key, foot, yaw, lean, w, h, n=0, glow=(0, 0), knob=True):
    """A finger leaning out to yaw by lean degrees, and the knob that rounds its end. n: its number, which turns it a little on its own axis."""
    m = rot(y=yaw) @ rot(x=lean) @ rot(y=n * 47 % 41 - 20)
    body = Stick(foot, m, w, h, {**{f: f'{key}{lit(m, f)}' for f in SIDES}, 'up': f'{key}e'}, glow[0])
    if not knob:
        return [body]
    return [body, Stick(body.end(), m, w - 1, 1, {**{f: f'{key}k{lit(m, f)}' for f in SIDES}, 'up': f'{key}c'}, glow[1])]


def lean_all(els, angle, yaw, drop):
    """The whole thing leaning, as many of SR2's do in the sand of a planter."""
    m, o = rot(y=yaw) @ rot(x=angle) @ rot(y=-yaw), np.array([8.0, 0, 8.0])
    for e in els:
        e.c, e.m = m @ (e.c - o) + o - np.array([0, drop, 0]), m @ e.m
    return els


# from SR2's bushReef02: (yaw, lean from upright, length)
BLUE_FINGERS = ((142, 17, 9), (-115, 27, 11), (34, 32, 10), (-176, 36, 10), (-24, 39, 10), (120, 42, 12), (-55, 47, 12), (75, 48, 12), (-146, 49, 12),
                (157, 55, 12), (24, 59, 11), (-98, 61, 10), (103, 66, 11), (-69, 71, 12), (-9, 70, 12), (50, 74, 10), (138, 77, 10), (-160, 78, 11))
# from SR2's bushReef01, whose fingers first grow outward and then up: (yaw, lean and length of the lower part, of the upper part, thickness)
PINK_FINGERS = ((15, 6, 7, 2, 6, 3), (195, 14, 7, 5, 4, 2), (62, 27, 8, 8, 5, 3), (133, 25, 7, 4, 6, 2), (206, 29, 8, 10, 4, 3), (278, 27, 7, 6, 6, 2), (341, 29, 8, 9, 4, 2),
                (30, 43, 7, 14, 4, 2), (105, 42, 8, 12, 4, 2), (172, 44, 7, 16, 4, 2), (243, 42, 7, 12, 5, 2), (311, 43, 8, 14, 4, 2))
# from SR2's bushReef03: foot and tip in px from the middle of its foot, thickness; one third, the other two are turned 120 degrees
YELLOW_FINGERS = (((-1.3, 3.5, -2.1), (-5.9, 19, -.2), 3), ((-3.4, 7.2, -1.6), (-9.5, 15.3, 6), 3), ((-2.8, 6.2, -2.8), (-9.3, 14.6, -8.2), 2), ((-1.8, 3.6, -1.2), (-12.5, 7.7, 3.8), 2),
                  ((-3.9, 12.3, -1.2), (-9.8, 17.3, -.9), 2), ((-7.9, 6.2, 1.1), (-11.9, 12.1, 3.6), 2), ((-6.1, 10.9, -5.4), (-8.0, 17.6, -3.6), 2), ((-2.3, 4.3, -2.1), (-10.2, 6.5, -9.5), 2),
                  ((-4.6, 4.1, -.7), (-13.4, 5.4, -3.4), 2))


def blue():
    sp, kinds = {}, []
    for h in sorted({f[2] for f in BLUE_FINGERS}):
        finger_skins(sp, f'f{h}', 3, h, BLUE, (5.4, 4.9, 4.1, 3.3, 2.5, 1.7, 1, .5, 0), 6.4)
    for v in range(2):
        low, y = cone(sp, 'p', 0, 4.4, 5.3, 3, (2.5, 1.6, .7), WINE)
        high, y = cone(sp, 'q', y - .02, 5.3, 3.6, 4, (4.2, 3.5, 3.1, 2.7), WINE)
        els = low + high + lid(sp, 'r', y, 3.6, 1, WINE)
        for i, (yaw, lean, h) in enumerate(BLUE_FINGERS):
            up = rot(y=yaw) @ rot(x=lean) @ np.array([0, 1.0, 0])
            els += finger(f'f{h}', np.array([7.6, 7.0, 8]) + .3 * up, yaw, lean, 3, h, i, (6, 12), lean < 73)
        kinds.append(lean_all(els, 14, 65, .8) if v else els)
    return sp, kinds


def pink():
    sp, kinds = {}, []
    for w in (2, 3):
        for h in range(4, 9):
            finger_skins(sp, f'u{w}{h}', w, h, PINK, (1.5, 1.9, 2.3, 2.7), 1.8, (-1.3, -.7, .1, .8))
            finger_skins(sp, f'l{w}{h}', w, h, PINK, (2.9, 3.7, 4.6, 5.6, 6), 2, (-1.2, -.7, .1, .6))

    def grow(els, x, y, z, fingers):
        for i, (yaw, a, n, b, m, w) in enumerate(fingers):
            low = finger(f'l{w}{n}', np.array([x, y, z]) + .9 * rot(y=yaw)[:, 2], yaw, a, w, n, i, (13, 13), False)
            els += low
            if m:
                els += finger(f'u{w}{m}', low[0].end(.8), yaw + i % 3 * 4 - 4, b, w, m, i + 1, (9, 9), w > 2)

    for v in range(3):
        els, y = cone(sp, 'p', 0, 5.0, 3.7, 6, (3.3, 2.4, 2.8, 1.9, 2.2, .9), SLATE, 7.6, 7.8)
        more, y = cone(sp, 'q', y - .02, 3.7, 2.7, 5, (4.1, 3, 3.6, 2.6, 3.1), SLATE, 7.6, 7.8)
        els += more + ring(sp, 'r', y - .5, y + .5, 3, (2,), LIP, 7.6, 7.8)
        grow(els, 7.6, y - 1.2, 7.8, PINK_FINGERS)
        if v == 2:                                              # SR2's other kind: small tubes round the large one
            for x, z, h, few in ((12.6, 13.4, 6, ((20, 24, 6, 4, 5, 2), (150, 28, 6, 0, 0, 2), (-100, 24, 5, 0, 0, 2))), (2.4, 13.2, 4, ((-30, 26, 5, 0, 0, 2), (120, 18, 6, 0, 0, 2))),
                                 (14.8, 5.2, 3, ((60, 22, 5, 0, 0, 2),))):
                els += ring(sp, f's{h}', 0, h, 2, np.linspace(4, 1, h), SLATE, x, z)
                grow(els, x, h - .8, z, few)
        kinds.append(lean_all(els, 15, 200, .8) if v == 1 else els)
    return used(sp, kinds)


def yellow():
    sp, kinds = {}, []

    def need(w, h):
        if f'f{w}{h}0' not in sp:
            finger_skins(sp, f'f{w}{h}', w, h, YELLOW, (5.4, 5, 4.4, 3.7, 3, 2.2, 1.5, .8) if h > 9 else (5.2, 4.7, 4.1, 3.5), 5.9, (-1.3, -.6, .1, .7))
        return f'f{w}{h}'

    for v in range(2):
        els = ring(sp, 'p', 0, 3, 3, (2, 1, 0), YELLOW) + finger(need(3, 19), (8, 1, 8), 80, 3, 3, 19, 11, (7, 11))
        for turn in range(3):
            r = rot(y=120 * turn)
            for i, (a, b, w) in enumerate(YELLOW_FINGERS):
                a, b = r @ np.array(a), r @ np.array(b)
                d = (b - a) / np.linalg.norm(b - a)
                h = int(round(np.linalg.norm(b - a) + 1.5))
                yaw, lean = math.degrees(math.atan2(d[0], d[2])), math.degrees(math.acos(d[1]))
                els += finger(need(w, h), np.array([8, 0, 8]) + b + .8 * d - h * d, yaw, lean, w, h, 7 * turn + i, (7, 11), w > 2)
        kinds.append(lean_all(els, 16, -40, .6) if v else els)
    return sp, kinds


# ------------------------------------------------------------------------------------------------ the seaweeds

# the broad leaves, tip up: outlines from SR2's objSeaweed02, one texel a px; r: the rib, a tone of its own
LEAF_A = ('...55...', '..5665..', '..5r55..', '.55r455.', '.54r445.', '554r445.', '544r4455', '.44r4445',
          '.43r3444', '443r334.', '433r333.', '433r3333', '.32r3333', '.32r222.', '..2r22..', '..1r1...', '...1....')
LEAF_B = ('....55..', '...5665.', '..55r55.', '..54r45.', '.554r45.', '.544r4..', '.544r..5', '..44r.55',
          '..43r455', '.443r445', '.433r44.', '.433r33.', '..32r33.', '..32r22.', '...2r22.', '...1r1..', '....1...')
LEAF_C = ('..55..', '.5665.', '.55r5.', '554r5.', '544r45', '.44r45', '.43r4.', '433r3.', '432r33', '.32r33', '.22r2.', '..1r1.', '...1..')


def broad():
    sp = {}
    for key, rows, cut in (('a', LEAF_A, 8), ('b', LEAF_B, 8), ('c', LEAF_C, 0)):
        for part, r, y in ((('h', rows[:cut], 0), ('l', rows[cut:], cut)) if cut else (('', rows, 0),)):
            two(sp, key + part, table(*(q.replace('r', '.') for q in r)), BROAD)
            rib = np.array([[NONE if c != 'r' else int(round(3 - 3 * (y + j) / (len(rows) - 1))) for c in q] for j, q in enumerate(r)])
            sp[key + part].put(rib, RIB)
            sp[key + part + '_'].put(np.where(rib == NONE, NONE, np.maximum(rib - 1, 0)), RIB)

    def grow(leaves):
        out = []
        for key, x, z, yaw, a, b in leaves:
            foot = (8 + x, 0, 8 + z)
            out += [leaf(sp, key, foot, yaw, a)] if key == 'c' else bent(sp, key + 'l', key + 'h', foot, yaw, a, b)
        return out

    # decoSeaweed05 and 06: (leaf, foot, yaw, lean of its lower half, of its upper half)
    return sp, [grow((('a', -.6, 0, 132, 9, 22), ('a', -1.4, -1.0, -140, 24, 38), ('a', .6, 1.4, 84, 32, 74), ('b', -1.8, .6, -72, 18, 34), ('b', -.6, 1.6, -14, 30, 48), ('b', .6, -1.2, 164, 36, 70))),
                grow((('c', -3.0, 3.8, 4, 22, 0), ('c', 1.8, -6.0, 176, 14, 0), ('c', 2.4, 7.4, 70, 15, 0), ('a', -4.4, -7.0, -122, 16, 38), ('a', 6.0, 2.2, 56, 22, 46), ('b', 2.8, -2.8, 82, 22, 50),
                      ('c', -6.2, -2.2, -74, 20, 0), ('c', 5.6, -5.4, 134, 34, 0), ('c', -1.0, -.6, -96, 8, 0), ('b', -4.6, 1.0, -52, 32, 60), ('c', 1.0, 2.4, 24, 21, 0)))]


# decoSeaweed02 to 04's cards, one texel a px. s: the stem, its tone rising from the ground; digits: the bubbles
TALL = ('.......45..', '.......55..', '.......43..', '..54...s...', '..55...s...', '..34..s....', '...s..s.45.', '...s..s.54.', '...s.s..s..', '....ss.s...', '....sss....',
        '.45..s.....', '.54..s.....', '..s..s..45.', '..s..s..55.', '...s.s..43.', '....ss..s..', '.....s.s...', '.....ss....', '.....s.....', '.54.ss.....', '.43.s......',
        '..s.s..45..', '...ss..54..', '....s..s...', '....s.s....', '....ss.....', '.....s.....', '....ss.....', '....ss.....', '....ss.....')
MID = ('...45....', '...55....', '...43....', '...s..45.', '...s..55.', '...s..43.', '....s.s..', '....s.s..', '45..ss...', '54..s....', '.s..s....', '.s..s.45.',
       '..s.s.54.', '...ss.s..', '....ss...', '....s....', '.45.s....', '.54.s....', '..s.s....', '...ss....', '....s....', '...ss....', '...ss....', '...ss....')
FORK = ('.54......', '.55...45.', '.34...55.', '..s...43.', '..s...s..', '...s..s..', '...s.s...', '54.s.s...', '45.ss....', '.s..s....', '..s.s....', '...ss....',
        '....s.45.', '....s.54.', '....s.s..', '....ss...', '...ss....', '...ss....', '...ss....')
TWIG = ('...45..', '...55..', '...43..', '...s...', '...s.45', '..s..54', '..s.s..', '..ss...', '..s....', '54s....', '43.s...', '.s.s...', '..ss...', '...s...', '...s...', '..ss...', '..ss...', '..ss...')
SPRIG = ('.45..', '.55..', '.43..', '.s...', '.s.45', '..s54', '..ss.', '..s..', '..s..', '.ss..', '.ss..')


def weed(sp, key, rows, bend=0):
    """bend: rows at the top that make a card of their own."""
    h = len(rows)
    stem = np.array([[int(round(4.8 * (h - 1 - j) / (h - 1))) if c == 's' else NONE for c in r] for j, r in enumerate(rows)])
    air = table(*(r.replace('s', '.') for r in rows))
    air = np.where(air == NONE, NONE, air - (np.arange(h)[:, None] > h * .62))      # darker near the ground
    for part, a, b in ((('h', 0, bend), ('l', bend, h)) if bend else (('', 0, h),)):
        sp[key + part] = Sprite(len(rows[0]), b - a).put(stem[a:b], STEM).put(air[a:b], BUBBLE)


def cards(sp, places):
    """places: (card, x, z, yaw it faces, lean towards yaw, lean of its bent upper part)."""
    out = []
    for key, x, z, yaw, a, *b in places:
        low = Leaf.stood(key + 'l' * bool(b), sp[key + 'l' * bool(b)], (8 + x, 0, 8 + z), rot(y=yaw) @ rot(x=a))
        out.append(low)
        if b:
            out.append(Leaf.stood(key + 'h', sp[key + 'h'], low.tip(), rot(y=yaw) @ rot(x=b[0])))
    return out


def weeds():
    sp = {}
    for key, rows, bend in (('tall', TALL, 9), ('mid', MID, 6), ('fork', FORK, 0), ('twig', TWIG, 0), ('sprig', SPRIG, 0)):
        weed(sp, key, rows, bend)
    return sp


def bubble():
    sp = weeds()
    # decoSeaweed03
    return used(sp, [cards(sp, (('fork', -2.6, 1.2, 28, 8), ('fork', 1.6, 2.6, 118, 14), ('twig', 3.4, -3.0, 46, 22), ('twig', -3.0, -2.6, -148, 19), ('twig', 1.4, -.8, -20, 6), ('sprig', -5.6, 6.0, 65, 12),
                                ('sprig', 1.4, -6.0, 170, 20), ('sprig', 6.0, 3.6, 100, 16))),
                     cards(sp, (('fork', 1.2, -1.4, 70, 9), ('fork', -1.8, 2.2, -24, 12), ('twig', -4.2, -2.4, -110, 20), ('twig', 3.8, 2.6, 160, 15), ('sprig', 5.2, -4.4, 40, 18), ('sprig', -5.0, 4.8, -70, 14),
                                ('sprig', .4, 6.4, 10, 20)))])


def tall():
    sp = weeds()
    # decoSeaweed02: the tall one bends back at its top, two or three lower ones beside it
    return used(sp, [cards(sp, (('tall', .3, .3, 45, 2, -26), ('mid', -.6, .6, 137, 5, 24), ('twig', -1.8, -2.2, -130, 13), ('fork', 2.4, -1.8, 100, 17), ('sprig', .8, 3.6, 12, 22), ('sprig', -3.6, 1.0, -70, 26))),
                     cards(sp, (('tall', -.4, -.2, -60, 3, 24), ('mid', .8, .4, 34, 6, -22), ('fork', -2.2, 2.0, -20, 15), ('twig', 2.6, 1.6, 78, 18), ('sprig', -.6, -3.6, 176, 20), ('sprig', 3.8, -2.4, 130, 24)))])


# ------------------------------------------------------------------------------------------------ files

PLANTS = {'labyrinth_broad_seaweed': broad, 'labyrinth_bubble_seaweed': bubble, 'labyrinth_tall_bubble_seaweed': tall,
          'labyrinth_blue_finger_coral': blue, 'labyrinth_pink_finger_coral': pink, 'labyrinth_yellow_finger_coral': yellow}


def reach(els):
    return np.concatenate([[e.c + e.m @ (e.h * np.array([a, b, c])) for a in (-1, 1) for b in (-1, 1) for c in (-1, 1)] for e in els])


def files():
    out = {}
    for name, make in PLANTS.items():
        sp, kinds = make()
        kinds = [els if isinstance(els[0], Leaf) else kit.drop_unseen(els, 2.0) for els in kinds]
        sheet = Skins(name, sp)
        for k, els in enumerate(kinds):
            bad = kit.flicker(els)
            if bad:
                raise SystemExit(f'{name} {k}: flickers {bad[:3]}')
            out[f'models/block/{name}_{k}.json'] = sheet.model(els)
            p = reach(els)
            print(f'{name} {k}: {len(els)} elements, {sum(len(e.faces) for e in els)} faces, {np.round(np.ptp(p, 0), 1)} px, lowest {p[:, 1].min():.1f}, {sheet.size} px sheet {sheet.used:.0%}')
        out[f'textures/block/{name}.png'] = sheet.rgba
        out[f'blockstates/{name}.json'] = {'variants': {'': [{'model': f'mcslime:block/{name}_{k}', **({'y': y} if y else {})} for k in range(len(kinds)) for y in (0, 90, 180, 270)]}}
        out[f'models/item/{name}.json'] = sheet.item(kinds[0], 15.5, (15, 30, 0))
        out[f'items/{name}.json'] = {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{name}'}}
    return out


if __name__ == '__main__':
    sys.exit(1 if kit.save(files()) and '--check' in sys.argv else 0)
