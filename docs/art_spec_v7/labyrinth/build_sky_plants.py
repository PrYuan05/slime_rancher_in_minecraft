"""天空區的 8 種植物：陶罐裡的六種、黃花、塔 E 的紅闊葉草。

繪製前設定卡
1. 這是什麼：迷宮塔裡外的盆栽和野花。SR2 每一型陶罐固定配一種植物，也長在地上。現在用 ss_pink_tuft、ss_blue_tuft、ev_amber_tuft、
   ember_teal_tuft 代替。
     labyrinth_broad_grass          闊葉草        decoFieldsTallGrass01／02            陶罐 01、地上（142＋56 叢）
     labyrinth_crimson_broad_grass  紅闊葉草      同上，材質 objFieldsVines03_Red      塔 E（28 叢）
     labyrinth_rosette_flower       蓮座花        decoOvergrownFlower03B               陶罐 04
     labyrinth_bud_grass            細葉苞花      decoOvergrownGrass01A                陶罐 03
     labyrinth_plume_grass          穗草          decoOvergrownGrass03B                陶罐 02
     labyrinth_bell_flower          粉鈴花        decoFieldsFlower13                   陶罐 01B（破的）、地上
     labyrinth_violet_grass         紫葉草        decoMagmaGrass01A，一盆六叢          陶罐 04B
     labyrinth_amber_poppy          黃花          decoFieldsFlower05／06               地上
2. 特性：有機、啞光。葉片朝上的一面亮、背面暗一階；闊葉有中肋，左半亮右半暗；葉子分兩節往外彎，不是直板。
3. 現實參照：闊葉草＝玉簪；蓮座花＝火鶴鳳梨；細葉苞花＝天堂鳥；穗草＝狼尾草；粉鈴花＝鈴蘭；紫葉草＝紫背萬年青；黃花＝野罌粟。
4. 原版基準：block/short_grass（葉寬 1～2 px）、block/pitcher_crop（大葉的中肋）、block/poppy（花頭大小）。尺寸照 SR2 模型的 70%（1 公尺＝11.2 px）。

    python -I docs/art_spec_v7/labyrinth/build_sky_plants.py [--check] [--pots]      # --pots: also the overlays for the sky area's clay pots
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import numpy as np  # noqa: E402

import sky_kit as kit  # noqa: E402
from leaf_kit import Leaf, NONE, Sheet, Sprite, ramp, rot, table  # noqa: E402

GREEN = ramp('#173f39', '#1d5345', '#276a53', '#358261', '#4a9a6e', '#6cb37c', '#95cb8b')
CRIMSON = ramp('#3b1430', '#541c3b', '#702846', '#8d3852', '#a84d60', '#c26a70', '#d88f87')
SAGE = ramp('#23424a', '#2f575c', '#406d6f', '#558582', '#6f9e95', '#90b8aa', '#b7d3c1')      # greyer than the broad leaves, as in the user's daylight recording
VIOLET = ramp('#1f1238', '#2b1a4a', '#392460', '#4a3076', '#5e428d', '#785ba7', '#9a80c3')
WINE = ramp('#35122f', '#4a193b', '#612447', '#7a3054', '#944263', '#ae5d77', '#c98391')
PINK = ramp('#9a4560', '#bd5f78', '#de8092', '#f29ca6', '#f9b9bd', '#fddad8')
AMBER = ramp('#8a4a22', '#b06a28', '#d58d36', '#ebae4d', '#f6c969', '#fbe09a')
PLUME = ramp('#6b4248', '#8a5a55', '#ab7765', '#c8967a', '#dfb493', '#efcfae', '#f9e6ca')
BELL = ramp('#93424f', '#b65c61', '#d47b77', '#e99c91', '#f6bfae', '#fcdccb')


def blade(widths, colours, base=3, lean=0, foot=1.6, tip=1.0, rib=True):
    """A leaf, tip up: a width for every row. Left of the rib it is a tone lighter, right of it a tone darker; darker towards its foot."""
    h, w = len(widths), max(widths)
    out = np.full((h, w), NONE)
    for j, k in enumerate(widths):
        x0 = (w - k + (1 if lean and j < h * 0.4 else 0)) // 2
        for i in range(k):
            side = 0 if k == 1 else (1 if i < k // 2 else (0 if rib and k > 2 and i == k // 2 else -1))
            lit = tip if j < (0.34 if i < k / 2 - .1 else 0.14) * h else 0      # the light runs down the left edge
            t = base + lit - (foot if j > (0.70 if side < 0 else 0.80) * h else foot / 2 if j > (0.48 if side < 0 else 0.60) * h else 0)
            out[j, x0 + i] = int(round(t + side))
    return out


def two(sheet, key, tones, colours, down=1):
    """The leaf's upper side and, a tone darker, its underside."""
    sheet[key] = Sprite(tones.shape[1], tones.shape[0]).put(tones, colours)
    sheet[key + '_'] = Sprite(tones.shape[1], tones.shape[0]).put(np.where(tones == NONE, NONE, np.maximum(tones - down, 0)), colours)


def one(sheet, key, tones, colours):
    sheet[key] = Sprite(tones.shape[1], tones.shape[0]).put(tones, colours)


def leaf(sp, key, foot, yaw, lean):
    """A leaf from its foot, leaning out to yaw by lean degrees; its light side is the one it turns up."""
    return Leaf.stood(key + '_', sp[key + '_'], foot, rot(y=yaw) @ rot(x=lean), 'south north', key)


def bent(sp, low, high, foot, yaw, a, b):
    """A leaf in two parts: the lower one leans by a, the upper one by b."""
    p = leaf(sp, low, foot, yaw, a)
    return [p, leaf(sp, high, p.tip() - 0.35 * p.m[:, 1], yaw + 1.5, b)]


def stalk(sp, key, foot, yaw=0.0, lean=0.0, turn=0.0):
    """A stem or a flower head: two planes crossed, so it stands out from every side. Gives back the planes and its upper end."""
    m = rot(y=yaw) @ rot(x=lean) @ rot(y=turn - yaw)
    out = [Leaf.stood(key, sp[key], foot, m @ rot(y=q)) for q in (0, 90)]
    return out, out[0].tip()


def stems(sp, tones, colours, *lengths):
    """'stem12' and so on: the same stem, cut at its foot."""
    for n in lengths:
        one(sp, f'stem{n}', table(*tones[:n]), colours)


def at(r, yaw, y=0.0):
    return np.array([8 + r * math.sin(math.radians(yaw)), y, 8 + r * math.cos(math.radians(yaw))])


# --- the eight plants: every function gives (sprites, [parts of each variant])

def broad(colours):
    sp = {}
    two(sp, 'low', blade([5, 5, 5, 4, 4, 3], colours, 3, foot=1.2, tip=0), colours)
    two(sp, 'high', blade([1, 2, 3, 3, 4, 4, 5, 5], colours, 3, foot=0, tip=1), colours)
    two(sp, 'long', blade([1, 1, 2, 3, 3, 4, 4, 5, 5, 5], colours, 3, foot=0, tip=1), colours)
    two(sp, 'lowb', blade([4, 4, 4, 3, 3], colours, 3, foot=1.2, tip=0), colours)
    two(sp, 'highb', blade([1, 2, 3, 4, 4], colours, 3, foot=0, tip=1), colours)
    two(sp, 'mid', blade([2, 4, 4, 5, 5, 5, 5, 5, 4, 4, 3, 3], colours, 4, foot=2, tip=1), colours)
    a, b = [], []
    for yaw, r, low, high, u, v in ((20, .6, 'low', 'long', 10, 20), (140, .9, 'low', 'long', 26, 42), (262, .9, 'low', 'high', 42, 62), (78, .8, 'lowb', 'highb', 34, 62), (205, .8, 'lowb', 'highb', 20, 38), (318, .7, 'lowb', 'highb', 30, 56)):
        a += bent(sp, low, high, at(r, yaw), yaw, u, v)
    for i, yaw in enumerate((8, 62, 121, 176, 238, 299)):
        b += bent(sp, 'low', 'high', at(.8, yaw), yaw, (48, 40, 50, 42, 46, 52)[i], (72, 78, 70, 80, 74, 68)[i])
    b += [leaf(sp, 'mid', at(.6, 35), 35, 9), leaf(sp, 'mid', at(.7, 215), 212, 21)]
    return sp, [a, b]


def rosette():
    sp = {}
    two(sp, 'low', blade([4, 4, 4, 4, 3, 3], SAGE, 3, foot=1.4, tip=0), SAGE)
    two(sp, 'high', blade([1, 2, 3, 3, 4, 4, 4], SAGE, 3, foot=0, tip=1), SAGE)
    two(sp, 'in', blade([1, 2, 3, 4, 4, 4, 4, 4, 3, 3], SAGE, 4, foot=1.6, tip=1), SAGE)
    stems(sp, '33232222111111', SAGE, 14, 11)
    bud = Sprite(3, 5).put(table('4.4', '343', '232'), PINK).put(table('343', '.2.'), SAGE, 0, 3)
    sp['bud'], sp['shut'] = bud, Sprite(3, 4).put(table('.4.', '343'), PINK).put(table('343', '.2.'), SAGE, 0, 2)
    els = []
    for i, yaw in enumerate((4, 57, 106, 158, 214, 262, 315)):
        els += bent(sp, 'low', 'high', at(1.0, yaw), yaw, (40, 50, 44, 52, 42, 48, 46)[i], (62, 74, 66, 76, 64, 72, 70)[i])
    for i, yaw in enumerate((30, 122, 205, 290)):
        els.append(leaf(sp, 'in', at(.6, yaw), yaw, (14, 22, 17, 25)[i]))
    for key, head, yaw, lean, turn in (('stem14', 'bud', 75, 5, 20), ('stem11', 'shut', 250, 17, 50)):
        planes, end = stalk(sp, key, at(.5, yaw), yaw, lean, turn)
        els += planes + stalk(sp, head, end - np.array([0, .3, 0]), yaw, lean + 6, turn + 30)[0]
    return sp, [els]


def buds():
    sp = {}
    two(sp, 'thin', blade([1, 1, 2, 2, 2, 2, 2, 1, 1], SAGE, 3, foot=1.4, tip=1, rib=False), SAGE)
    two(sp, 'thin2', blade([1, 1, 2, 2, 2, 2], SAGE, 3, foot=.8, tip=1, rib=False), SAGE)
    two(sp, 'sheath', blade([1, 2, 2, 2, 1], SAGE, 4, foot=1, tip=1, rib=False), SAGE)
    stems(sp, '3323232222111', SAGE, 13)
    sp['bud'] = Sprite(3, 5).put(table('..4', '.43', '342', '231'), AMBER).put(table('.3.'), SAGE, 0, 4)
    els = []
    for i, yaw in enumerate((10, 85, 150, 228, 300)):
        els += bent(sp, 'thin', 'thin2', at(.7, yaw), yaw, (20, 32, 16, 28, 36)[i], (48, 60, 40, 66, 58)[i])
    planes, end = stalk(sp, 'stem13', at(.3, 60), 60, 8, 25)
    els += planes + stalk(sp, 'bud', end - np.array([0, .3, 0]), 60, 34, 40)[0]
    return sp, [els + [leaf(sp, 'sheath', at(1.0, 60, 6.5), 240, 20)]]


def plume():
    sp = {}
    two(sp, 'thin', blade([1, 1, 2, 2, 2, 2, 2, 2, 1, 1], SAGE, 3, foot=1.4, tip=1, rib=False), SAGE)
    two(sp, 'thin2', blade([1, 1, 1, 2, 2, 2, 2], SAGE, 3, foot=.6, tip=1, rib=False), SAGE)
    stems(sp, '2323232222211111', SAGE, 16, 15, 14, 12, 10)
    one(sp, 'head', table('.6.', '56.', '.54', '45.', '.43', '43.', '.32', '32.', '.2.'), PLUME)
    one(sp, 'headb', table('.6.', '.55', '44.', '.43', '33.', '.32', '.2.'), PLUME)
    els = []
    for i, yaw in enumerate((15, 70, 130, 196, 255, 320)):
        els += bent(sp, 'thin', 'thin2', at(1.2, yaw), yaw, (24, 34, 20, 30, 26, 36)[i], (54, 66, 44, 62, 50, 72)[i])
    for i, (yaw, r, n, lean, key) in enumerate(((0, .2, 15, 2, 'head'), (55, 1.6, 14, 9, 'headb'), (140, 1.5, 12, 13, 'head'), (222, 1.7, 10, 16, 'headb'), (300, 1.6, 16, 8, 'head'))):
        planes, end = stalk(sp, f'stem{n}', at(r, yaw), yaw, lean, 17 * i)
        els += planes + stalk(sp, key, end - np.array([0, 1.2, 0]), yaw, lean + 3, 17 * i + 45)[0]
    return sp, [els]


def bells():
    sp = {}
    two(sp, 'leaf', blade([1, 2, 3, 3, 3, 3, 2, 2], GREEN, 3, foot=1.4, tip=1), GREEN)
    stems(sp, '332323222221111', GREEN, 15, 13, 11, 14)
    one(sp, 'hook', table('3', '3', '2'), GREEN)
    sp['bell'] = Sprite(3, 4).put(table('.3.'), GREEN).put(table('343', '453', '.2.'), BELL, 0, 1)
    els = []
    for i, (yaw, r, n, lean) in enumerate(((20, .5, 15, 5), (110, .9, 13, 8), (200, .9, 11, 10), (290, .8, 14, 7))):
        planes, end = stalk(sp, f'stem{n}', at(r, yaw), yaw, lean, 21 * i)
        hook, over = stalk(sp, 'hook', end - np.array([0, .3, 0]), yaw, 62, 21 * i)
        els += planes + hook
        m = rot(y=yaw) @ rot(x=8)
        els += [Leaf.hung('bell', sp['bell'], over + np.array([0, .4, 0]), m @ rot(y=q)) for q in (31 + 13 * i, 121 + 13 * i)]
        if i in (0, 2):                                         # a second bell lower on the stem
            low = end - 5.5 * planes[0].m[:, 1] + 1.6 * rot(y=yaw + 100)[:, 2]
            els += [Leaf.hung('bell', sp['bell'], low, rot(y=yaw + 100) @ rot(x=6) @ rot(y=q)) for q in (17, 107)]
    els += [leaf(sp, 'leaf', at(1.0, y), y, a) for y, a in ((65, 24), (160, 32), (250, 20), (335, 30))]
    return sp, [els]


def violet():
    sp = {}

    def strap(widths):
        t = blade(widths, VIOLET, 3, foot=0, tip=1)
        h = len(widths)
        up, under = Sprite(t.shape[1], h).put(t, VIOLET), Sprite(t.shape[1], h).put(np.where(t == NONE, NONE, t - 1), VIOLET)
        red = np.where(np.arange(h)[:, None] >= h * 0.6, t, NONE)
        return up.put(np.where(red == NONE, NONE, red - 1), WINE), under.put(np.where(red == NONE, NONE, red - 2), WINE)

    sp['strap'], sp['strap_'] = strap([1, 2, 3, 3, 3, 3, 3, 3, 2, 2])
    sp['small'], sp['small_'] = strap([1, 2, 2, 3, 3, 3, 2, 2])
    sp['long'], sp['long_'] = strap([1, 2, 2, 3, 3, 3, 3, 3, 3, 2, 2, 2])
    els = []
    for i, yaw in enumerate(range(0, 360, 45)):
        els.append(leaf(sp, 'strap', at(2.4, yaw + 5), yaw + 5 + (6, -7, 4, -5, 7, -6, 5, -4)[i], (40, 52, 44, 56, 38, 50, 46, 54)[i]))
    for i, yaw in enumerate(range(20, 380, 60)):
        els.append(leaf(sp, 'long', at(1.2, yaw), yaw, (17, 26, 13, 23, 19, 28)[i]))
    for i, yaw in enumerate((50, 140, 235, 325)):
        els.append(leaf(sp, 'small', at(3.6, yaw), yaw, (60, 66, 58, 64)[i]))
    return sp, [els]


def poppies():
    sp = {}
    two(sp, 'leaf', blade([1, 2, 2, 2, 2, 1], GREEN, 3, foot=1.4, tip=1, rib=False), GREEN)
    stems(sp, '323232222111', GREEN, 12, 11, 9, 8)
    up = table('.44.4', '45443', '43234', '34344', '.44.3')      # five petals round a dark eye
    down = np.where(up == NONE, NONE, np.maximum(up - 2, 0))
    one(sp, 'head', up, AMBER)
    one(sp, 'head_', down, AMBER)
    sp['head'].put(table('1'), ramp('#a9552a', '#c26a30'), 2, 2)
    small = table('.44.', '4344', '4434', '.43.')
    one(sp, 'small', small, AMBER)
    one(sp, 'small_', np.where(small == NONE, NONE, small - 2), AMBER)
    kinds = []
    for v in range(2):
        els = []
        spots = (((25, 2.0, 12, 6, 'head', 62), (100, 4.4, 9, 8, 'small', 48), (170, 3.4, 11, 5, 'head', 74), (235, 4.8, 8, 12, 'head', 55), (310, 4.2, 11, 9, 'small', 66)),
                 ((60, 3.0, 11, 7, 'head', 70), (140, 4.6, 8, 10, 'head', 52), (215, 2.6, 12, 4, 'small', 60), (285, 4.4, 9, 9, 'head', 64)))[v]
        for i, (yaw, r, n, lean, head, flat) in enumerate(spots):
            planes, end = stalk(sp, f'stem{n}', at(r, yaw), yaw, lean, 23 * i + 11)
            els += planes
            m = rot(y=yaw + 15 * (i % 2)) @ rot(x=flat) @ rot(z=19 * i)
            els.append(Leaf(head + '_', sp[head + '_'], end + np.array([0, .25, 0]), m, 'south north', head))
            els.append(leaf(sp, 'leaf', at(r + .3, yaw + 40), yaw + 60, 24 + 5 * i))
        kinds.append(els)
    return sp, kinds


PLANTS = {'labyrinth_broad_grass': lambda: broad(GREEN), 'labyrinth_crimson_broad_grass': lambda: broad(CRIMSON), 'labyrinth_rosette_flower': rosette,
          'labyrinth_bud_grass': buds, 'labyrinth_plume_grass': plume, 'labyrinth_bell_flower': bells, 'labyrinth_violet_grass': violet, 'labyrinth_amber_poppy': poppies}
SOIL = {'low': 10.8, 'round': 14.8, 'tall': 18.8}                # where the earth lies in the clay pots


def files():
    out = {}
    for name, make in PLANTS.items():
        sp, kinds = make()
        sheet = Sheet(name, sp)
        for k, els in enumerate(kinds):
            bad = kit.flicker(els)
            if bad:
                raise SystemExit(f'{name} {k}: flickers {bad[:3]}')
            low = min((e.c + e.m @ (e.h * np.array([0, s, 0])))[1] for e in els for s in (-1, 1))
            out[f'models/block/{name}{"_" + str(k) if len(kinds) > 1 else ""}.json'] = sheet.model(els)
            p = np.concatenate([[e.c + e.m @ (e.h * np.array([a, b, 0])) for a in (-1, 1) for b in (-1, 1)] for e in els])
            print(f'{name} {k}: {len(els)} planes, {np.round(np.ptp(p, 0), 1)} px, lowest {low:.1f}, {sheet.size} px sheet {sheet.used:.0%}')
            if '--pots' in sys.argv and k == 0:
                for pot, y in SOIL.items():
                    out[f'models/block/labyrinth_pot/{pot}_plant_{name[10:]}.json'] = sheet.model(els, (0, y - .3, 0))
        out[f'textures/block/{name}.png'] = sheet.rgba
        models = [f'mcslime:block/{name}{"_" + str(k) if len(kinds) > 1 else ""}' for k in range(len(kinds))]
        out[f'blockstates/{name}.json'] = {'variants': {'': [{'model': m, **({'y': y} if y else {})} for m in models for y in (0, 90, 180, 270)]}}
        out[f'models/item/{name}.json'] = sheet.item(kinds[0], 15.5, (15, 30, 0))
        out[f'items/{name}.json'] = {'model': {'type': 'minecraft:model', 'model': f'mcslime:item/{name}'}}
    return out


if __name__ == '__main__':
    sys.exit(1 if kit.save(files()) and '--check' in sys.argv else 0)
