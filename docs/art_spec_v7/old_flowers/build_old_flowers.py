"""舊的花和蘑菇換成立體形狀，留自己的顏色和發光（使用者 2026-12-24 看圖 74 後同意）。
設定卡：
1. 這是什麼：四個生態域地面上的小花、發光菇，和迷宮牆上的層孔菌。
2. 特性：有機、啞光；發光的只有原本就發光的。葉和瓣朝上的一面亮、背面暗一階。
3. 現實參照：粉鈴花形＝鈴蘭／風鈴草；蓮座花形＝鳳梨科；黃花形＝野罌粟、雛菊；鐘形菇＝鬼傘；平頂菇＝靈芝。
4. 原版基準：block/poppy（花頭大小）、block/pitcher_crop（葉）、block/red_mushroom（菇的大小）。
同一個形狀的幾種靠花頭的構造分，不只換顏色。每格 16 像素；都是薄片，沒有共平面重疊。

    python -I docs/art_spec_v7/old_flowers/build_old_flowers.py [--check] [--to <資料夾>]
"""
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / 'labyrinth'))
import numpy as np  # noqa: E402

import sky_kit as kit  # noqa: E402
from build_sky_plants import at, bent, blade, leaf, one, stalk, stems, two  # noqa: E402
from leaf_kit import Leaf, NONE, Sheet, Sprite, ramp, rot, table  # noqa: E402

# 顏色都取自舊貼圖
TEAL = ramp('#134e55', '#1b666c', '#24838a', '#2ca0a4', '#3cb0b4', '#5cc8c6')
AURORA = ramp('#3a9fc4', '#4cc4e0', '#68ecff', '#7af4ff', '#a6fbff')
LILAC = ramp('#8f6fd0', '#b58cf0', '#d09cff', '#e6b4ff', '#f3d8ff')
OLIVE = ramp('#3b441c', '#4f5a24', '#5f6a2b', '#6f7a32', '#8f9a44', '#a9b35a')
BELL = ramp('#124b58', '#17606b', '#258d8f', '#36aea1', '#54cdb6', '#7aebcd')
GOLD = ramp('#853314', '#a45019', '#c07524', '#dba543', '#f5d66b')
JADE = ramp('#174f43', '#1f6857', '#28906e', '#38a07e', '#58b893', '#7fd0aa')
STAR = ramp('#a84cc0', '#cc62dc', '#ec7cf8', '#f282fe', '#fbb0ff')
SUN = ramp('#e0b83c', '#f6dc5c', '#fff888', '#fffcc0')
FROST = ramp('#2f535f', '#3f6977', '#4d7987', '#5d8795', '#7fb0c0', '#a4d4e2')
ICE = ramp('#5fb4d8', '#74cbec', '#89e1fd', '#a9eaff', '#d8f7ff')
CHAR = ramp('#3e1a12', '#57261a', '#74361a', '#84462a', '#a05c38', '#b8764a')
FIRE = ramp('#a83c12', '#d8581a', '#f8762a', '#ff8438', '#ffa658')
DAISY = ramp('#8f5e14', '#b87d1c', '#cfa227', '#e5c946', '#faee6e')
EYE = ramp('#7a3a20', '#b85a18', '#e07a1f', '#f09a3c')
STEM = ramp('#8c94ac', '#adb5cc', '#ced4e0', '#e4e8f0')
BLUE = ramp('#17407a', '#23599a', '#2d73c6', '#3890f8', '#50a8ff', '#a4e4ff')
ROSE = ramp('#7a2a58', '#97406e', '#c3538e', '#f468b2', '#ff80ca', '#ffd2f2')
PURPLE = ramp('#301d53', '#3e266b', '#4d2f86', '#7242a7', '#a366cc', '#e49aff')
PALE = ramp('#8878aa', '#a290c2', '#b9a6d6', '#d8cbe8', '#efe6f6')
SHELF = ramp('#3a2360', '#4a2d78', '#5d3e8c', '#6f4a9e', '#8257ae', '#9668bd', '#ab7ccb', '#c497db', '#dcb8ea')
GILL = ramp('#4b3f68', '#625483', '#7c6c9b', '#9787b3', '#b3a4ca')
DROP = ramp('#53c0db', '#86e2f2')


def ring(sp, key, end, yaw, lean, n, tilt, r=0.0, first=0.0):
    """n petals round the upper end of a stem, each tilted out by tilt degrees."""
    m = rot(y=yaw) @ rot(x=lean)
    out = []
    for i in range(n):
        q = m @ rot(y=first + 360 / n * i)
        out.append(Leaf.stood(key + '_', sp[key + '_'], end + q @ np.array([0, .05 * (i % 3), r]), q @ rot(x=tilt + 1.5 * (i % 3)), 'south north', key))
    return out


def flat(sp, key, end, yaw, lean, up=0.0, turn=0.0, faces='south north', back=None):
    """A sprite lying across the upper end of a stem, its south side up."""
    m = rot(y=yaw) @ rot(x=lean)
    return Leaf(key, sp[key], end + m @ np.array([0, up, 0]), m @ rot(y=turn) @ rot(x=-90), faces, back)


# ------------------------------------------------------------------ 粉鈴花形

def aurora():
    """極光花：五枝細莖往外散，每枝一朵張開的小鈴，紫色的裙邊翻出來。"""
    sp = {}
    two(sp, 'leaf', blade([1, 1, 2, 2, 2, 1], TEAL, 3, foot=1.4, tip=1, rib=False), TEAL)
    stems(sp, '43233232221', TEAL, 11, 9, 7)
    one(sp, 'hook', table('4', '3'), TEAL)
    sp['bell'] = Sprite(5, 4).put(table('..3..', '.343.', '.232.'), AURORA).put(table('24342'), LILAC, 0, 3)
    els = []
    for i, (yaw, n, lean) in enumerate(((10, 11, 6), (85, 9, 17), (155, 7, 22), (225, 9, 14), (300, 7, 25))):
        planes, end = stalk(sp, f'stem{n}', at(.7, yaw), yaw, lean, 31 * i)
        hook, over = stalk(sp, 'hook', end - np.array([0, .3, 0]), yaw, 68, 31 * i)
        els += planes + hook
        els += [Leaf.hung('bell', sp['bell'], over + np.array([0, .5, 0]), rot(y=yaw) @ rot(x=-14) @ rot(y=q)) for q in (20 + 17 * i, 110 + 17 * i)]
    return sp, els + [leaf(sp, 'leaf', at(1.0, y), y, a) for y, a in ((50, 34), (125, 42), (195, 36), (270, 44))]


def teal_bell():
    """青綠垂鈴花：一枝高莖彎下來，一側掛三朵長鈴，金色花萼；腳邊是寬葉。"""
    sp = {}
    two(sp, 'leaf', blade([1, 2, 3, 4, 4, 3, 2], OLIVE, 3, foot=1.4, tip=1), OLIVE)
    stems(sp, '343323322211', OLIVE, 12, 7)
    one(sp, 'arch', table('4', '3', '3', '3'), OLIVE)
    long = table('.343.', '.343.', '.243.', '23432', '1.3.1')
    sp['bell'] = Sprite(5, 6).put(table('..4..'), GOLD).put(long, BELL, 0, 1)
    sp['small'] = Sprite(3, 4).put(table('.3.'), GOLD).put(table('343', '243', '2.2'), BELL, 0, 1)
    els, end = stalk(sp, 'stem12', at(2.8, 305), 125, 3, 10)
    a, p = stalk(sp, 'arch', end - np.array([0, .3, 0]), 125, 48, 10)
    b, q = stalk(sp, 'arch', p - np.array([0, .3, 0]), 125, 94, 10)
    els += a + b
    m = rot(y=125)
    for key, top, t in (('bell', q + np.array([0, .3, 0]), 8), ('small', p + m @ np.array([.2, .2, -.6]), 40), ('bell', end + m @ np.array([0, -.2, -2.6]), 65)):
        els += [Leaf.hung(key, sp[key], top, m @ rot(x=-5) @ rot(y=t + w)) for w in (0, 90)]
    c, top = stalk(sp, 'stem7', at(1.0, 320), 320, 20, 40)
    els += c + [Leaf.hung('small', sp['small'], top + rot(y=320) @ np.array([0, .2, 1.0]), rot(y=320) @ rot(y=t)) for t in (15, 105)]
    return sp, els + [leaf(sp, 'leaf', at(.9, y), y, l) for y, l in ((30, 52), (95, 44), (175, 56), (250, 42))]


# ------------------------------------------------------------------ 蓮座花形

def star_bloom():
    """星綻花：窄葉平鋪一圈，中間一朵大的尖瓣星形花，黃心。"""
    sp = {}
    two(sp, 'leaf', blade([1, 2, 2, 3, 3, 3, 2], JADE, 3, foot=1.4, tip=1), JADE)
    two(sp, 'petal', table('.4.', '.4.', '343', '343', '232', '.1.'), STAR)
    two(sp, 'tiny', table('4', '3', '2'), STAR)
    stems(sp, '33232211', JADE, 8, 5)
    one(sp, 'eye', table('.2.', '232', '.2.'), SUN)
    one(sp, 'dot', table('32', '21'), SUN)
    els = [leaf(sp, 'leaf', at(.9, y), y, (62, 74, 66, 78, 64, 72, 69)[i]) for i, y in enumerate((8, 60, 112, 160, 212, 264, 316))]
    planes, end = stalk(sp, 'stem8', at(.3, 40), 40, 4, 15)
    els += planes + ring(sp, 'petal', end, 40, 14, 6, 66, .3) + [flat(sp, 'eye', end, 40, 14, 1.4, 20, 'south')]
    planes, end = stalk(sp, 'stem5', at(1.2, 220), 220, 26, 35)
    return sp, els + planes + ring(sp, 'tiny', end, 220, 30, 5, 58, .2) + [flat(sp, 'dot', end, 220, 30, .9, 20, 'south')]


def frost():
    """冰晶尖刺花：直挺的冰藍尖葉圍一圈，中間三支冰晶尖刺，沒有花瓣。"""
    sp = {}
    two(sp, 'leaf', blade([1, 1, 2, 2, 3, 3, 3], FROST, 3, foot=1.4, tip=2), FROST)
    two(sp, 'in', blade([1, 1, 2, 2, 2, 2, 2, 2], FROST, 4, foot=1.8, tip=1, rib=False), FROST)
    one(sp, 'spike', table('..4..', '..4..', '..4..', '.343.', '.343.', '.342.', '24321', '.342.', '.232.', '.121.'), ICE)
    one(sp, 'shard', table('.4.', '.4.', '343', '342', '232', '121'), ICE)
    els = [leaf(sp, 'leaf', at(1.5, y), y, (44, 54, 47, 57, 45, 52)[i]) for i, y in enumerate((15, 72, 135, 192, 250, 312))]
    els += [leaf(sp, 'in', at(1.0, y), y, a) for y, a in ((45, 24), (165, 28), (285, 22))]
    for key, yaw, r, lean, turn in (('spike', 100, .2, 3, 12), ('shard', 230, 1.4, 17, 35), ('shard', 350, 1.5, 21, 60)):
        els += stalk(sp, key, at(r, yaw, 1.6 if key == 'spike' else .6), yaw, lean, turn)[0]
    return sp, els


# ------------------------------------------------------------------ 黃花形

def ember_spike():
    """餘燼尖刺花：焦紅的莖，花瓣又窄又尖、往上豎，像一團火；三朵高低不同。"""
    sp = {}
    two(sp, 'leaf', blade([1, 1, 1, 2, 2, 1], CHAR, 3, foot=1.4, tip=2, rib=False), CHAR)
    stems(sp, '433232211', CHAR, 9, 7, 5)
    sp['petal'] = Sprite(2, 5).put(table('.4', '43', '33', '32'), FIRE).put(table('21'), SUN, 0, 4)
    sp['petal_'] = Sprite(2, 5).put(table('3.', '23', '12', '11', '10'), FIRE)
    one(sp, 'core', table('3', '3', '2'), SUN)
    els = []
    for i, (yaw, r, n, lean, tilt) in enumerate(((30, .8, 9, 4, 38), (150, 2.6, 7, 9, 44), (265, 3.0, 5, 13, 34))):
        planes, end = stalk(sp, f'stem{n}', at(r, yaw), yaw, lean, 27 * i)
        els += planes + ring(sp, 'petal', end - np.array([0, .3, 0]), yaw, lean, 5, tilt, .35, 25 * i)
        els += stalk(sp, 'core', end - np.array([0, .2, 0]), yaw, lean, 40)[0]
        els += [leaf(sp, 'leaf', at(r + .4, yaw + a), yaw + a, 30 + 6 * i) for a in (55, 200)]
    return sp, els


def ochre_poppy():
    """赭黃罌粟：寬瓣捧成杯子，瓣底深紅；一大一中，加一個垂頭的花苞。"""
    sp = {}
    two(sp, 'leaf', blade([1, 2, 3, 2, 3, 2, 1], OLIVE, 3, foot=1.4, tip=1), OLIVE)
    stems(sp, '433232221', OLIVE, 9, 6, 8)
    big = table('.44.', '4344', '3433', '2332', '.00.')
    sp['cup'], sp['cup_'] = Sprite(4, 5).put(big, GOLD), Sprite(4, 5).put(np.where(big == NONE, NONE, np.maximum(big - 1, 0)), GOLD)
    small = table('.4.', '434', '323', '.0.')
    sp['low'], sp['low_'] = Sprite(3, 4).put(small, GOLD), Sprite(3, 4).put(np.where(small == NONE, NONE, np.maximum(small - 1, 0)), GOLD)
    one(sp, 'seed', table('4', '3'), OLIVE)
    sp['bud'] = Sprite(3, 4).put(table('.3.', '343', '232'), OLIVE).put(table('.3.'), GOLD, 0, 3)
    els = []
    for i, (yaw, r, n, lean, key, tilt) in enumerate(((20, .7, 9, 5, 'cup', 30), (140, 2.6, 6, 10, 'low', 36))):
        planes, end = stalk(sp, f'stem{n}', at(r, yaw), yaw, lean, 33 * i)
        els += planes + ring(sp, key, end - np.array([0, .3, 0]), yaw, lean + 6, 5, tilt, .5, 15) + stalk(sp, 'seed', end, yaw, lean + 6, 40)[0]
    planes, end = stalk(sp, 'stem8', at(2.0, 260), 260, 9, 20)
    els += planes + [Leaf.hung('bud', sp['bud'], end + rot(y=260) @ np.array([0, .4, .9]), rot(y=260) @ rot(x=-22) @ rot(y=t)) for t in (30, 120)]
    return sp, els + [leaf(sp, 'leaf', at(1.4, y), y, a) for y, a in ((75, 40), (195, 48), (310, 42))]


def sun_daisy():
    """烈陽雛菊：一圈細瓣的大圓花盤朝上攤平，橘色花心鼓起來。"""
    sp = {}
    two(sp, 'leaf', blade([1, 2, 2, 2, 1], OLIVE, 3, foot=1.4, tip=1, rib=False), OLIVE)
    stems(sp, '4332322211', OLIVE, 10, 7, 6)
    big = table('..4.4..', '.34343.', '4324234', '.3222.4', '4322233', '.43234.', '..4.3..')
    small = table('.4.4.', '43234', '.222.', '43234', '.4.3.')
    for key, t in (('big', big), ('small', small)):
        one(sp, key, t, DAISY)
        one(sp, key + '_', np.where(t == NONE, NONE, np.maximum(t - 2, 0)), DAISY)
    one(sp, 'eye', table('.3.', '323', '.2.'), EYE)
    one(sp, 'dot', table('32', '21'), EYE)
    els = []
    for i, (yaw, r, n, lean, key, tip) in enumerate(((330, .6, 10, 4, 'big', 20), (95, 3.0, 7, 9, 'small', 32), (215, 3.4, 6, 10, 'big', 6))):
        planes, end = stalk(sp, f'stem{n}', at(r, yaw), yaw, lean, 23 * i + 11)
        els += planes + [flat(sp, key, end, yaw, tip, .2, 19 * i, back=key + '_'), flat(sp, 'eye' if key == 'big' else 'dot', end, yaw, tip, .9, 19 * i, 'south')]
        els.append(leaf(sp, 'leaf', at(r + .3, yaw + 40), yaw + 70, 32 + 6 * i))
    return sp, els


# ------------------------------------------------------------------ 蘑菇

def disc(d, tones):
    """A round sprite; tones: from its middle out."""
    r = d / 2
    out = np.full((d, d), NONE)
    for j in range(d):
        for i in range(d):
            q = np.hypot(i + .5 - r, j + .5 - r) / r
            if q < (.9 if d == 3 else 1.04):
                lit = 1 if (i + j) < d * .75 and .35 < q < .8 else 0
                out[j, i] = tones[min(len(tones) - 1, int(q * len(tones)))] + lit
    return out


def cap(foot, m, y, rings, top, gills):
    """A cap: rings of eight slanted panels, a lid and a floor of gills. rings: ((panels in turn), radius at its upper edge, height of that edge, slope from upright)."""
    els = []
    for keys, r, h, slope in rings:
        for i in range(8):
            q, key = m @ rot(y=45 * i), keys[i % len(keys)]
            els.append(Leaf.hung(key, foot[1][key], foot[0] + q @ np.array([0, y + h, r]), q @ rot(x=-slope), 'south'))
    for (key, h), face in ((top, 'south'), (gills, 'north')):
        els.append(Leaf(key, foot[1][key], foot[0] + m @ np.array([0, y + h, 0]), m @ rot(x=-90), face))
    return els


def glow_blue():
    """蔚藍發光菇：高高的鐘形，一大兩小，菌傘往下長、下緣亮。"""
    sp = {}
    one(sp, 'wall', table('343', '343', '232', '232', '454'), BLUE)
    one(sp, 'wallb', table('232', '232', '232', '121', '343'), BLUE)
    one(sp, 'low', table('43', '32', '44'), BLUE)
    one(sp, 'lowb', table('32', '21', '33'), BLUE)
    one(sp, 'lid', disc(4, [4, 3]), BLUE)
    one(sp, 'lid2', disc(3, [4, 3]), BLUE)
    one(sp, 'gill', disc(8, [1, 2, 3, 1]), BLUE)
    one(sp, 'gill2', disc(4, [1, 2]), BLUE)
    one(sp, 'stem', table('121', '232', '232', '232', '121'), STEM)
    one(sp, 'stem2', table('12', '23', '12'), STEM)
    els = []
    for yaw, r, lean, big in ((40, .8, 3, 1), (165, 4.6, 10, 0), (285, 4.8, 13, 0)):
        p, m = at(r, yaw), rot(y=yaw) @ rot(x=lean)
        els += [Leaf.stood('stem' if big else 'stem2', sp['stem' if big else 'stem2'], p, m @ rot(y=q)) for q in (0, 90)]
        els += cap((p, sp), m, 0, [(('wall', 'wallb'), 1.8, 8.7, 21)], ('lid', 8.72), ('gill', 4.4)) if big \
            else cap((p, sp), m, 0, [(('low', 'lowb'), 1.3, 4.8, 22)], ('lid2', 4.82), ('gill2', 2.2))
    return sp, els


def glow_pink():
    """櫻粉發光菇：矮胖的圓傘頂在長一點的柄上，淺色斑點，一大兩小往外歪。"""
    sp = {}
    one(sp, 'slope', table('444', '353', '333'), ROSE)
    one(sp, 'slopeb', table('333', '333', '533'), ROSE)
    one(sp, 'hem', table('2332', '4444'), ROSE)
    one(sp, 'hemb', table('1221', '4444'), ROSE)
    one(sp, 'low', table('44', '35'), ROSE)
    one(sp, 'lowb', table('33', '33'), ROSE)
    one(sp, 'hem2', table('23', '44'), ROSE)
    lid = disc(4, [4, 4])
    lid[1, 2] = 5
    one(sp, 'lid', lid, ROSE)
    one(sp, 'lid2', disc(3, [4, 4]), ROSE)
    one(sp, 'gill', disc(8, [1, 2, 1, 2]), ROSE)
    one(sp, 'gill2', disc(5, [1, 2, 1]), ROSE)
    one(sp, 'stem', table('121', '232', '232', '232', '121'), STEM)
    one(sp, 'stem2', table('12', '23', '12'), STEM)
    els = []
    for yaw, r, lean, big in ((20, 1.2, 5, 1), (150, 4.6, 17, 0), (270, 5.0, 14, 0)):
        p, m = at(r, yaw), rot(y=yaw) @ rot(x=lean)
        els += [Leaf.stood('stem' if big else 'stem2', sp['stem' if big else 'stem2'], p, m @ rot(y=q)) for q in (0, 90)]
        els += cap((p, sp), m, 0, [(('slope', 'slopeb'), 1.75, 7.6, 53), (('hem', 'hemb'), 4.1, 5.9, 5)], ('lid', 7.65), ('gill', 4.5)) if big \
            else cap((p, sp), m, 0, [(('low', 'lowb'), 1.2, 5.0, 50), (('hem2',), 2.65, 3.8, 5)], ('lid2', 5.05), ('gill2', 2.5))
    return sp, els


def plate(sp, name, c, m, d):
    """A flat round cap: lid, gills and a rim all round."""
    r = d / 2 * .924 + .1
    els = [Leaf(name, sp[name], c + m @ np.array([0, .5, 0]), m @ rot(x=-90), 'south'), Leaf(name + 'g', sp[name + 'g'], c - m @ np.array([0, .45, 0]), m @ rot(x=-90), 'north')]
    return els + [Leaf(name + 'r', sp[name + 'r'], c + q @ np.array([0, 0, r]), q, 'south') for q in (m @ rot(y=45 * i) for i in range(8))]


def plates(sp, colours, under, sizes):
    for d in sizes:
        t = disc(d, [5, 3, 4, 3, 2] if d > 6 else [5, 4, 3])
        one(sp, f'p{d}', t, colours)
        one(sp, f'p{d}g', disc(d, [2, 1, 2, 1]), under)
        w = int(np.ceil(.83 * d / 2 + .2))
        one(sp, f'p{d}r', table('3' * w), colours)


def spiral():
    """紫羅蘭螺旋菇：三片平頂圓傘繞著一根菌柄往上轉，越上面越小。"""
    sp = {}
    plates(sp, PURPLE, PURPLE, (8, 6, 4))
    one(sp, 'stem', table('343', '232', '343', '232', '343', '232', '232', '121'), PALE)
    p, m = at(0, 0), rot(z=3)
    els = [Leaf.stood('stem', sp['stem'], p, m @ rot(y=q)) for q in (22, 112)]
    for d, y, yaw, r in ((8, 3.2, 20, 1.6), (6, 5.9, 150, 1.6), (4, 8.6, 280, .4)):
        els += plate(sp, f'p{d}', np.array([8, y, 8]) + rot(y=yaw)[:, 2] * r, rot(y=yaw) @ rot(x=9), d)
    return sp, els


def shelf():
    """層孔菌：三片鼓起來的半圓傘從牆裡長出來，每片是兩層圓盤，側面完整包住。傘面有一圈圈的生長紋和放射狀的短紋，根部深、邊緣淺；
    下面是淺色菌褶，邊緣掛著原本的藍綠色小光珠。面朝北，牆在 z = 16。每一點的顏色照它離根部多遠、在哪個方向算，所以兩層的紋路接得上。"""
    sp, els, rng = {}, [], np.random.default_rng(5)
    sp['bead'] = Sprite(1, 1).put(table('1'), DROP)
    bands = (2, 3, 2, 4, 3, 5, 4, 6, 5, 7)
    for k, (d, x, y, z, yaw) in enumerate(((10, 7.0, 7.6, 14.0, 3), (8, 11.4, 3.4, 14.6, -8), (6, 3.4, 2.6, 14.9, 8))):
        m, c = rot(y=yaw) @ rot(x=-4), np.array([x, y, z])
        streak = rng.choice([-1, 0, 0, 1], (24, 5))                  # a tone up or down for a stretch of a fibre

        def tone(u, v):                                               # from the root on the wall, x and outwards
            r = np.hypot(u, v)
            way = int((np.degrees(np.arctan2(u, v)) + 180) / 15) % 24
            return int(np.clip(bands[min(9, int(r / (d / 2 + 16 - z) * 10))] + streak[way, min(4, int(r / 2))], 0, 8))

        def lid(size, name, h):
            """A round cap's upper side, without the rows inside the wall, and its rim."""
            deep = min(size, int(np.ceil(size / 2 + 15.95 - z)))
            t = np.full((deep, size), NONE)
            for q in range(deep):                                     # rows from the front to the wall
                for p in range(size):
                    u, v = p + .5 - size / 2, size / 2 - q - .5
                    if np.hypot(u, v) / (size / 2) <= 1.08:
                        t[q, p] = tone(u, v + 16 - z)
            one(sp, name, t, SHELF)
            return Leaf(name, sp[name], c + m @ np.array([0, h, -(size - deep) / 2]), m @ rot(x=-90), 'south'), deep

        top, _ = lid(d - (4 if d > 6 else 2), f'top{k}', 3.0)
        low, deep = lid(d, f'low{k}', 2.0)
        gill = np.full((deep, d), NONE)
        for q in range(deep):
            for p in range(d):
                u, v = p + .5 - d / 2, d / 2 - q - .5
                if np.hypot(u, v) / (d / 2) <= 1.08:
                    gill[q, p] = 4 if np.hypot(u, v) > d / 2 - 1.3 else 1 + int((np.degrees(np.arctan2(u, v + 16 - z)) + 180) / 18) % 2 * 2
        one(sp, f'gill{k}', gill, GILL)
        els += [top, low, Leaf(f'gill{k}', sp[f'gill{k}'], c + m @ np.array([0, .05, -(d - deep) / 2]), m @ rot(x=-90), 'north')]
        for i, way in enumerate((-90, -45, 0, 45, 90)):
            q = m @ rot(y=180 + way)
            for size, name, h, rows in ((d - (4 if d > 6 else 2), f'n{k}{i}', 2.52, (5,)), (d, f'r{k}{i}', 1.0, (7, 4))):
                r, w = size / 2 * .924 + .08, int(np.ceil(.83 * size / 2 + .1))
                at0 = rng.integers(0, 4)
                one(sp, name, np.array([[t + ((v + at0) // 2 % 2 if a == 0 else -((v + at0 + 1) // 2 % 2)) for v in range(w)] for a, t in enumerate(rows)]), SHELF)
                els.append(Leaf(name, sp[name], c + q @ np.array([0, h, r]), q, 'south'))
        for way in {10: (-52, -14, 33), 8: (-30, 24), 6: (12,)}[d]:
            els += [Leaf.hung('bead', sp['bead'], c + m @ rot(y=180 + way) @ np.array([0, .15, d / 2 * .924 - .7]), rot(y=way + t)) for t in (20, 110)]
    return sp, els


PLANTS = {'aurora_flower': aurora, 'ev_teal_bell': teal_bell, 'star_bloom_flower': star_bloom, 'pb_frost_flower': frost, 'ember_spike_flower': ember_spike,
          'ev_ochre_poppy': ochre_poppy, 'ev_sun_daisy': sun_daisy, 'starlight_glow_shroom_blue': glow_blue, 'starlight_glow_shroom_pink': glow_pink,
          'ss_spiral_shroom': spiral, 'labyrinth_shelf_fungus': shelf}


def files():
    out = {}
    for name, make in PLANTS.items():
        sp, els = make()
        bad = kit.flicker(els)
        if bad:
            raise SystemExit(f'{name}: flickers {bad[:3]}')
        sheet = Sheet(name + '_shape', sp)
        m = sheet.model(els)
        if name == 'labyrinth_shelf_fungus':
            for e in m['elements']:
                e['light_emission'] = 7
        out[f'models/block/{name}.json'], out[f'textures/block/{name}_shape.png'] = m, sheet.rgba
        p = np.concatenate([[e.c + e.m @ (e.h * np.array([a, b, 0])) for a in (-1, 1) for b in (-1, 1)] for e in els])
        print(f'{name}: {len(els)} planes, {sum(len(e["faces"]) for e in m["elements"])} faces, {np.round(p.min(0), 1)}..{np.round(p.max(0), 1)}, sheet {sheet.size}')
    return out


if __name__ == '__main__':
    out = files()
    if '--to' in sys.argv:                                          # samples only: next to the game's files, not into them
        from PIL import Image
        root = Path(sys.argv[sys.argv.index('--to') + 1])
        for k, v in out.items():
            (root / k).parent.mkdir(parents=True, exist_ok=True)
            (root / k).write_text(json.dumps(v)) if isinstance(v, dict) else Image.fromarray(v).save(root / k)
    else:
        sys.exit(1 if kit.save(out) and '--check' in sys.argv else 0)
