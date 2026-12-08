"""Prisma／Grey Labyrinth 機關：非立方體模型＋零件貼圖。第三批，2026-12-08。

照 SR2 遊戲畫面（docs/collab/models_review/sr2_prisma_reference.png）重做，工法 G：
整數元素、16 texel／格、自動 UV（16×16 貼圖時 UV＝元素座標 1:1），旋轉只用 ±22.5°、不開 rescale。
會動的部分：
- .mcmeta 動畫：鏡片脈動、靶心光圈往外擴、金色穩定場閃爍、不穩定牆彩虹流動、Tarr 油膜、主控台螢幕、日晷日→月。
- BER（Java）：和諧鐘被敲時像原版鐘一樣擺（HarmonizerRenderer）、獎盃上的稜鏡鑽石旋轉上下浮（PrismaCoreTrophyRenderer）。
  BER 畫的幾何和這裡的 HARMONIZER_BELL／TROPHY_GEM 一致，物品模型用它們的靜態版本。

寫入 src/main/resources/assets/mcslime/（這些模型是手寫資源，不是 datagen 產物），覆寫前備份到
.texture_backups/2026-12-08_batch3_nodes_prisma_eggs/。

用法：python -I docs/art_spec_v7/models/build_prisma_models.py [--dry-run] [--sheet]
"""
from __future__ import annotations

import colorsys
import json
import math
import shutil
import sys
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / 'batch2'))
sys.path.insert(0, str(HERE.parent / 'terrain'))
import paint_terrain as pt  # noqa: E402
from paint_nodes_prisma import GOLD, STONE, VIOLET_STONE, bevel, disc, put, ramp, scale_sv, van  # noqa: E402

RES = Path('src/main/resources/assets/mcslime')
TEX = RES / 'textures/block'
BACKUP = Path('.texture_backups/2026-12-08_batch3_nodes_prisma_eggs')
DRY = '--dry-run' in sys.argv

FACES = ('down', 'east', 'north', 'south', 'up', 'west')
HARMONIZER_COLORS = {'gold': '#f5c22e', 'blue': '#3f8cff', 'red': '#f04a3e', 'violet': '#b060f0', 'emerald': '#2fd483'}


# =============================================================== 零件貼圖
def new():
    return Image.new('RGBA', (16, 16), (0, 0, 0, 0))


def hsv(h, s, v, a=255):
    r, g, b = colorsys.hsv_to_rgb((h % 360) / 360, max(0, min(0.9, s)), max(0, min(0.97, v)))
    return round(r * 255), round(g * 255), round(b * 255), a


LAB_STONE = ramp('#8e8aa6', 6, 0.36, 0.76, cold_target=265)    # Labyrinth 淺灰紫石
BRASS = ramp('#c99a32', 6, 0.34, 0.93)
COPPER = ramp('#b8744a', 6, 0.26, 0.84, warm=12, cold=26, cold_target=330)
CYAN = ramp('#4fdcf0', 6, 0.45, 0.98)


def tex_static():
    out = {}
    out['prisma_stone'] = pt.remap(pt.transform(van('polished_andesite'), True, 3, 5), LAB_STONE[1:])
    out['prisma_stone_dark'] = pt.remap(pt.transform(van('polished_deepslate'), True, 0, 0), VIOLET_STONE[1:])
    out['prisma_brass'] = pt.remap(pt.transform(van('gold_block'), False, 0, 0), BRASS[1:])
    # 銅鐘：鑄造金屬，沿鐘身直向的異向性光澤（工法 A-5），不用磚紋骨架；底部幾道銅綠垂流
    cu = new()
    sheen = {3: 2, 4: 3, 5: 2, 11: 1}                          # 直向亮帶（x → 提亮階數）
    for y in range(16):
        for x in range(16):
            idx = 2 + sheen.get(x, 0) - (1 if y >= 13 else 0)
            if (x * 7 + y * 3) % 11 == 0 and x not in sheen:   # 鑄造的細小凹痕（2 px 直向）
                idx -= 1
            put(cu, x, y, COPPER[max(0, min(5, idx))])
    verd = ramp('#4fae94', 4, 0.42, 0.70)
    for x, top in ((1, 11), (7, 12), (9, 10), (14, 12)):
        for y in range(top, 16):
            put(cu, x, y, verd[2 if y == top else 1])
    out['prisma_copper'] = cu
    # 投射器鏡面：淡青玻璃＋兩道斜向白條紋（SR2 畫面上的鏡盤）
    m = new()
    for y in range(16):
        for x in range(16):
            k = (x + y) % 16
            c = CYAN[2] if k in (4, 5, 11) else CYAN[3]
            if (x + y) % 3 == 0 and k not in (4, 5, 11):
                c = CYAN[2]
            if k in (4, 5) or k == 11:
                c = CYAN[5] if k != 5 else CYAN[4]
            put(m, x, y, c)
    out['prisma_mirror'] = m
    # 不穩定牆內層：暗紫晶核
    out['prisma_wall_core'] = pt.remap(pt.transform(van('amethyst_block'), True, 5, 2),
                                       ramp('#3a2456', 5, 0.10, 0.36, cold_target=280))
    # 日晷門板：深紫黑石
    door = pt.remap(pt.transform(van('polished_blackstone'), True, 0, 0), VIOLET_STONE[:5])
    out['prisma_door'] = door
    return out


def symbols():
    """和諧鐘頂環上的符號（8×5 的面取樣 u 4..12、v 2..7）：翠綠＝葉、藍＝水滴、紅＝火、紫＝月、金＝雙子。"""
    shapes = {
        'emerald': ['...##...', '..####..', '.##.###.', '..##.#..', '...#....'],
        'blue': ['...#....', '..###...', '.#####..', '.##.##..', '..###...'],
        'red': ['..#..#..', '..##.##.', '.######.', '.##..##.', '..####..'],
        'violet': ['..###...', '.##.....', '.##.....', '.##.....', '..###...'],
        'gold': ['.##..##.', '#..##..#', '#..##..#', '#..##..#', '.##..##.'],
    }
    out = {}
    for name, hx in HARMONIZER_COLORS.items():
        for state in ('off', 'on'):
            pal = ramp(hx, 6, 0.40, 0.98)
            if state == 'off':
                pal = [scale_sv(c, 0.5, 0.6) for c in pal]
            im = pt.remap(van('gold_block'), BRASS[1:5])
            for y in range(1, 8):                               # 環內底板：該色的暗面
                for x in range(3, 13):
                    put(im, x, y, pal[1])
            for j, row in enumerate(shapes[name]):
                for i, ch in enumerate(row):
                    if ch == '#':
                        put(im, 4 + i, 2 + j, pal[5] if j < 2 else pal[4] if j < 4 else pal[3])
            out[f'prisma_symbol_{name}_{state}'] = im
    return out


def anim_lens():
    """光源鏡片：暖白核心＋金邊，亮度脈動。"""
    frames = []
    for k in range(16):
        f = 1.0 + 0.12 * math.sin(2 * math.pi * k / 16)
        im = new()
        pal = [scale_sv(c, 1.0, f) for c in ramp('#ffd25a', 6, 0.62, 0.98)]
        for y in range(16):
            for x in range(16):
                d = math.hypot(x - 6.8, y - 6.8) / 6.5
                put(im, x, y, pal[max(0, min(5, round((1 - d) * 5)))])
        frames.append(im)
    return frames, {'frametime': 2, 'interpolate': True}


def bullseye(state):
    """靶心（中心 (7.5, 5.5)，配合球體元素的自動 UV）。on：光圈往外擴。"""
    off_pal = ramp('#56677f', 6, 0.22, 0.62, cold_target=240)
    on_pal = ramp('#b8ff6a', 6, 0.50, 0.98)                  # SR2 的靶心是黃綠光
    n = 8 if state == 'on' else 1
    frames = []
    for k in range(n):
        im = pt.remap(van('gold_block'), BRASS[1:5])
        for y in range(16):
            for x in range(16):
                r = math.hypot(x - 7.5, y - 5.5)
                if r > 5.6:
                    continue
                ring = int(r) % 2 == 0
                if state == 'off':
                    c = off_pal[4] if ring else off_pal[1]
                else:
                    wave = (r - k * 0.75) % 6 < 1.4                # 往外擴的亮環
                    c = on_pal[5] if wave else (on_pal[3] if ring else on_pal[1])
                put(im, x, y, c)
        frames.append(im)
    return frames, ({'frametime': 2} if n > 1 else None)


def anim_field():
    """穩定場：半透明金色，亮點輪流閃。"""
    gold = ramp('#ffd55a', 6, 0.55, 0.98)
    pts = [(2, 3), (11, 2), (6, 7), (13, 9), (4, 12), (9, 13), (14, 14), (1, 8)]
    frames = []
    for k in range(8):
        im = new()
        for y in range(16):
            for x in range(16):
                put(im, x, y, gold[2] if (x * 3 + y * 5 + k) % 7 else gold[3], 96 if (y + k) % 4 else 120)
        for i, (x, y) in enumerate(pts):
            if (i + k) % 4 == 0:
                put(im, x, y, gold[5], 230)
                for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    put(im, x + ox, y + oy, gold[4], 170)
            elif (i + k) % 4 == 1:
                put(im, x, y, gold[4], 190)
        frames.append(im)
    return frames, {'frametime': 3}


def anim_rainbow():
    """不穩定牆外層：半透明彩虹，沿對角線流動（週期 16，平鋪無縫）。"""
    skel = pt.transform(van('amethyst_block'), True, 0, 0)
    vals = sorted({round(pt.lum(skel.getpixel((x, y)))) for y in range(16) for x in range(16)})
    frames = []
    for k in range(16):
        im = new()
        for y in range(16):
            for x in range(16):
                r = vals.index(round(pt.lum(skel.getpixel((x, y))))) / max(1, len(vals) - 1)
                h = ((x + y + k) % 16) / 16 * 360
                put(im, x, y, hsv(h + 300, 0.55 - 0.25 * r, 0.62 + 0.33 * r)[:3], 120 + round(70 * r))
        frames.append(im)
    return frames, {'frametime': 3, 'interpolate': True}


def anim_tarr():
    """Tarr：黑紫基底，一道彩虹油膜光帶慢慢掃過。"""
    base = pt.remap(van('sculk'), ramp('#2a1a3e', 6, 0.06, 0.34, cold_target=280))
    frames = []
    for k in range(16):
        im = base.copy()
        for y in range(16):
            for x in range(16):
                d = (x - y + 16 - k * 2) % 32
                if d < 5:
                    p = im.getpixel((x, y))
                    c = hsv((x * 22 + y * 9 + k * 20) % 360, 0.70, 0.62 + 0.30 * (pt.lum(p) / 255) - 0.06 * abs(d - 2))
                    put(im, x, y, c[:3])
        frames.append(im)
    return frames, {'frametime': 3}


def anim_screen():
    """主控台螢幕：深藍底、掃描線往下、三條讀數長短變化、Prisma 菱形閃爍。"""
    bg = ramp('#1c2140', 5, 0.10, 0.34, cold_target=250)
    bars = [(255, 110, 190), (255, 214, 96), (96, 232, 255)]
    frames = []
    for k in range(16):
        im = new()
        for y in range(16):
            for x in range(16):
                put(im, x, y, bg[2] if y == (k % 16) else bg[1] if (x + y) % 5 else bg[0])
        for i, row in enumerate((4, 7, 10)):
            ln = 4 + round(3 + 2.5 * math.sin(2 * math.pi * (k / 16 + i / 3)))
            for x in range(3, 3 + ln):
                put(im, x, row, bars[i])
        lit = k % 4 < 2
        for x, y in ((12, 5), (11, 6), (13, 6), (12, 7)):
            put(im, x, y, (236, 244, 255) if lit else (150, 170, 230))
        frames.append(im)
    return frames, {'frametime': 4}


def anim_dial():
    """日晷：太陽（金色、外圈光芒）慢慢轉成月亮（紫白新月），再轉回來。"""
    sun = ramp('#ffcf4a', 5, 0.55, 0.98)
    moon = ramp('#b9a0ff', 5, 0.50, 0.97)
    frames = []
    for k in range(16):
        t = 0.5 - 0.5 * math.cos(2 * math.pi * k / 16)        # 0 太陽 → 1 月亮 → 0
        im = pt.remap(van('polished_blackstone'), VIOLET_STONE[:5])
        for y in range(16):
            for x in range(16):
                r = math.hypot(x - 7.5, y - 9.5)              # 日晷盤元素取樣 u 4..12、v 6..14
                if r <= 3.2:
                    shade = 4 if x + y < 16 else 3 if x + y < 19 else 2
                    c = sun[shade]
                    cut = math.hypot(x - 7.5 - 2.2 * t, y - 9.5 + 1.0 * t) < 2.8 * t
                    if t > 0.05:
                        m = moon[shade]
                        c = tuple(round(a * (1 - t) + b * t) for a, b in zip(c, m))
                        if cut:
                            c = VIOLET_STONE[1]
                    put(im, x, y, c)
                elif r <= 4.1:
                    put(im, x, y, GOLD[3] if x + y < 17 else GOLD[1])
        frames.append(im)
    return frames, {'frametime': 6, 'interpolate': True}


def anim_gem():
    """獎盃稜鏡鑽石：粉／青／紫刻面，亮帶掃過。由 BER 綁定，BER 自己選格。"""
    facets = [(255, 170, 222), (150, 232, 255), (186, 132, 255), (110, 120, 230)]
    frames = []
    for k in range(8):
        im = new()
        for y in range(16):
            for x in range(16):
                c = facets[(x // 4 + y // 4) % 4]
                if ((x + y) - k * 4) % 32 < 2:
                    c = (255, 246, 252)
                put(im, x, y, c)
        frames.append(im)
    return frames, {'frametime': 3}


def conduit(state):
    """導管：深紫石管身，兩道銅金束環，on 時中間一條青色能量線往前流。"""
    n = 8 if state == 'on' else 1
    frames = []
    line = CYAN if state == 'on' else ramp('#3c4656', 6, 0.14, 0.36, cold_target=240)
    for k in range(n):
        im = pt.remap(pt.transform(van('polished_deepslate'), True, 2, 0), VIOLET_STONE[1:5])
        for i in range(16):
            for j in (7, 8):
                lit = state == 'on' and (i + k * 2) % 8 < 3
                put(im, i, j, line[5] if lit else line[3])
                put(im, j, i, line[5] if lit else line[3])
        for b in (2, 13):
            for i in range(16):
                put(im, b, i, BRASS[4] if i < 8 else BRASS[2])
        frames.append(im)
    return frames, ({'frametime': 2} if n > 1 else None)


def textures():
    """{名稱: (格子列表, mcmeta 或 None)}"""
    out = {k: ([v], None) for k, v in tex_static().items()}
    out.update({k: ([v], None) for k, v in symbols().items()})
    out['prisma_lens'] = anim_lens()
    out['prisma_bullseye_off'] = bullseye('off')
    out['prisma_bullseye_on'] = bullseye('on')
    out['prisma_field'] = anim_field()
    out['prisma_rainbow'] = anim_rainbow()
    out['prisma_tarr'] = anim_tarr()
    out['prisma_screen'] = anim_screen()
    out['prisma_dial'] = anim_dial()
    out['prisma_gem'] = anim_gem()
    out['prisma_conduit_off'] = conduit('off')
    out['prisma_conduit_on'] = conduit('on')
    return out


# =============================================================== 幾何（像素座標）
# 元素：(x1, y1, z1, x2, y2, z2, 貼圖鍵[, {面: 貼圖鍵}][, (軸, 角度, ox, oy, oz)])
def octagon_xy(x1, x2, y1, y2, z1, z2, key, cut=1):
    """xy 平面上的八角形（兩塊十字疊起來）。"""
    return [(x1 + cut, y1, z1, x2 - cut, y2, z2, key), (x1, y1 + cut, z1, x2, y2 - cut, z2, key)]


def octagon_xz(x1, x2, z1, z2, y1, y2, key, cut=1):
    return [(x1 + cut, y1, z1, x2 - cut, y2, z2, key), (x1, y1, z1 + cut, x2, y2, z2 - cut, key)]


def rot(specs, r):
    return [s + (r,) for s in specs]


# 光源（朝北發光）：貼牆的石背板＋金框，凸出八角鏡座與發光鏡片
LIGHT_SOURCE = [
    (1, 1, 13, 15, 15, 16, 'dark'),
    (2, 2, 12, 14, 14, 13, 'brass'),
    *octagon_xy(4, 12, 4, 12, 8, 12, 'brass', 2),
    (5, 5, 8, 11, 11, 12, 'brass'),
    *octagon_xy(5, 11, 5, 11, 7, 8, 'lens'),
]

# 輻射投射器（鏡面朝北）：八角發光底座、石柱、叉形托架、往後仰 22.5° 的 10 px 鏡盤
RADIANT_PROJECTOR = [
    *octagon_xz(2, 14, 2, 14, 0, 2, 'dark', 2),
    (3, 0, 3, 13, 2, 13, 'dark'),
    *octagon_xz(3, 13, 3, 13, 2, 3, 'glow', 2),
    (6, 3, 6, 10, 5, 10, 'stone'),
    (2, 5, 7, 14, 6, 9, 'brass'),
    (2, 6, 7, 3, 11, 9, 'brass'),
    (13, 6, 7, 14, 11, 9, 'brass'),
]
_DISC_FRONT = [(5, 6, 7, 11, 16, 8, 'mirror'), (3, 8, 7, 13, 14, 8, 'mirror'), (4, 7, 7, 12, 15, 8, 'mirror')]
_DISC_BACK = [(5, 6, 8, 11, 16, 9, 'brass'), (3, 8, 8, 13, 14, 9, 'brass'), (4, 7, 8, 12, 15, 9, 'brass')]
RADIANT_PROJECTOR += rot(_DISC_FRONT + _DISC_BACK, ('x', 22.5, 8, 11, 8))

# 光球：石底座、金柱、四面都是靶心的球（上下面金色）
_ORB_CAPS = {'up': 'brass', 'down': 'brass'}
LIGHT_ORB = [
    *octagon_xz(3, 13, 3, 13, 0, 2, 'stone', 2),
    (7, 2, 7, 9, 5, 9, 'brass'),
    (4, 6, 3, 12, 14, 13, 'eye', _ORB_CAPS),
    (3, 6, 4, 13, 14, 12, 'eye', _ORB_CAPS),
    (4, 5, 4, 12, 15, 12, 'eye', _ORB_CAPS),
]

# 和諧鐘：銅金鐘架（方塊模型），鐘身＋頂環由 HarmonizerRenderer 畫（樞軸在橫樑 y=14）
HARMONIZER_YOKE = [
    (0, 0, 4, 3, 1, 12, 'stone'),
    (13, 0, 4, 16, 1, 12, 'stone'),
    (0, 1, 6, 2, 14, 10, 'brass'),
    (14, 1, 6, 16, 14, 10, 'brass'),
    (0, 14, 6, 16, 16, 10, 'brass'),
    (7, 14, 5, 9, 16, 6, 'symbol'),
    (7, 14, 10, 9, 16, 11, 'symbol'),
]
HARMONIZER_BELL = [
    (2, 1, 2, 14, 3, 14, 'copper'),
    (3, 3, 3, 13, 6, 13, 'copper'),
    (4, 6, 4, 12, 8, 12, 'copper'),
    (5, 8, 5, 11, 9, 11, 'copper'),
    (4, 9, 7, 12, 14, 9, 'symbol'),
]

# 能量導管：6×6 管身，像柵欄一樣連到旁邊的導管／和諧鐘／主控台
CONDUIT_CORE = [(5, 5, 5, 11, 11, 11, 'pipe'), (4, 4, 4, 12, 5, 12, 'brass'), (4, 11, 4, 12, 12, 12, 'brass')]
CONDUIT_ARM = {
    'north': [(5, 5, 0, 11, 11, 5, 'pipe')],
    'up': [(5, 12, 5, 11, 16, 11, 'pipe')],
    'down': [(5, 0, 5, 11, 4, 11, 'pipe')],
}

# 穩定閘門：四角金柱＋上下石框，中間半透明金色穩定場
STABILIZING_GATE = [
    (0, 0, 0, 2, 16, 2, 'brass'), (14, 0, 0, 16, 16, 2, 'brass'),
    (0, 0, 14, 2, 16, 16, 'brass'), (14, 0, 14, 16, 16, 16, 'brass'),
    (2, 0, 0, 14, 1, 1, 'stone'), (2, 0, 15, 14, 1, 16, 'stone'), (0, 0, 2, 1, 1, 14, 'stone'), (15, 0, 2, 16, 1, 14, 'stone'),
    (2, 15, 0, 14, 16, 1, 'stone'), (2, 15, 15, 14, 16, 16, 'stone'), (0, 15, 2, 1, 16, 14, 'stone'), (15, 15, 2, 16, 16, 14, 'stone'),
    (1, 1, 1, 15, 15, 15, 'field'),
]

# 不穩定牆：仍是整格；外層半透明彩虹，內層暗紫晶核
UNSTABLE_WALL = [(1, 1, 1, 15, 15, 15, 'core'), (0, 0, 0, 16, 16, 16, 'rainbow', 'cull')]

# Tarr 增生：4 團階梯狀黑色肉瘤，最高 12 px，表面彩虹油膜
TARR_GROWTH = [
    (2, 0, 3, 10, 6, 11, 'tarr'), (3, 6, 4, 9, 9, 10, 'tarr'), (4, 9, 5, 8, 12, 9, 'tarr'),
    (9, 0, 8, 15, 5, 14, 'tarr'), (10, 5, 9, 14, 8, 13, 'tarr'),
    (8, 0, 1, 13, 4, 7, 'tarr'), (9, 4, 2, 12, 6, 6, 'tarr'),
    (1, 0, 10, 5, 3, 15, 'tarr'),
]

# Prisma 核心主控台（螢幕朝北）：石講台、柱、往前傾 22.5° 的金框螢幕
_TILT = ('x', -22.5, 8, 11, 8)
PRISMA_CORE_CONSOLE = [
    *octagon_xz(3, 13, 3, 13, 0, 2, 'stone', 2),
    (5, 2, 6, 11, 10, 12, 'stone'),
    (4, 9, 5, 12, 10, 13, 'brass'),
    (2, 10, 3, 14, 12, 13, 'brass', _TILT),
    (3, 12, 4, 13, 13, 12, 'screen', {'down': 'brass'}, _TILT),
]

# Prisma 核心獎盃：金色底座（方塊模型），上方的稜鏡鑽石由 PrismaCoreTrophyRenderer 畫（會轉、上下浮）
TROPHY_PEDESTAL = [
    *octagon_xz(3, 13, 3, 13, 0, 2, 'brass', 2),
    (6, 2, 6, 10, 6, 10, 'brass'),
    (4, 6, 4, 12, 8, 12, 'brass'),
    (5, 8, 5, 11, 9, 11, 'stone'),
]
TROPHY_GEM = [
    (7, 9, 7, 9, 10, 9, 'gem'), (6, 10, 6, 10, 11, 10, 'gem'), (5, 11, 5, 11, 13, 11, 'gem'),
    (6, 13, 6, 10, 14, 10, 'gem'), (7, 14, 7, 9, 15, 9, 'gem'),
]


# 暗影日晷門：四角石柱＋上方拱楣（四面都是拱門），關著時中間有門板，四面門板上嵌日晷盤與金色太陽光芒
def sundial(open_):
    els = [
        (0, 0, 0, 3, 13, 3, 'stone'), (13, 0, 0, 16, 13, 3, 'stone'),
        (0, 0, 13, 3, 13, 16, 'stone'), (13, 0, 13, 16, 13, 16, 'stone'),
        (0, 13, 0, 16, 16, 16, 'stone'),
    ]
    # 拱肩：每一面開口上緣兩側各一塊，讓開口變成拱形
    for a, b in ((3, 5), (11, 13)):
        els += [(a, 11, 0, b, 13, 3, 'stone'), (a, 11, 13, b, 13, 16, 'stone'),
                (0, 11, a, 3, 13, b, 'stone'), (13, 11, a, 16, 13, b, 'stone')]
    els += [(3, 12, 0, 13, 13, 1, 'brass'), (3, 12, 15, 13, 13, 16, 'brass'),
            (0, 12, 3, 1, 13, 13, 'brass'), (15, 12, 3, 16, 13, 13, 'brass')]
    if open_:
        return els
    els.append((2, 0, 2, 14, 11, 14, 'door'))
    els.append((3, 11, 3, 13, 13, 13, 'door'))
    # 每一面的日晷盤（6×6，動畫）＋四道光芒
    dial = [(4, 2, 1, 12, 10, 2, 'dial')]
    spikes = [(7, 10, 1, 9, 12, 2, 'brass'), (7, 0, 1, 9, 2, 2, 'brass'), (3, 5, 1, 4, 7, 2, 'brass'), (12, 5, 1, 13, 7, 2, 'brass'),
              (4, 9, 1, 5, 11, 2, 'brass'), (11, 9, 1, 12, 11, 2, 'brass')]
    for s in dial + spikes:
        x1, y1, z1, x2, y2, z2, k = s
        els.append((x1, y1, z1, x2, y2, z2, k))                         # 北
        els.append((16 - x2, y1, 16 - z2, 16 - x1, y2, 16 - z1, k))     # 南
        els.append((z1, y1, 16 - x2, z2, y2, 16 - x1, k))               # 西
        els.append((16 - z2, y1, x1, 16 - z1, y2, x2, k))               # 東
    return els


# =============================================================== JSON
def element(spec):
    x1, y1, z1, x2, y2, z2, key = spec[:7]
    over, r, cull = {}, None, False
    for extra in spec[7:]:
        if extra == 'cull':
            cull = True
        elif isinstance(extra, dict):
            over = extra
        elif isinstance(extra, tuple):
            r = extra
    faces = {}
    for f in FACES:
        d = {'texture': '#' + over.get(f, key)}
        if cull:
            d['cullface'] = f
        faces[f] = d
    el = {'faces': faces, 'from': [float(x1), float(y1), float(z1)]}
    if r:
        axis, angle, ox, oy, oz = r
        el['rotation'] = {'angle': float(angle), 'axis': axis, 'origin': [float(ox), float(oy), float(oz)]}
    el['to'] = [float(x2), float(y2), float(z2)]
    return el


def model(particle, textures, specs, render_type=None):
    d = {'parent': 'minecraft:block/block'}
    if render_type:
        d['render_type'] = render_type
    tex = {'particle': 'mcslime:block/' + particle}
    tex.update({k: 'mcslime:block/' + v for k, v in textures.items()})
    d['textures'] = dict(sorted(tex.items()))
    d['elements'] = [element(s) for s in specs]
    return d


def facing_states(m):
    return {'variants': {f'facing={f}': ({'model': m} | ({'y': y} if y else {}))
                         for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}}


def item(m):
    return {'model': {'type': 'minecraft:model', 'model': m}}


B = 'mcslime:block/'
COMMON = {'stone': 'prisma_stone', 'dark': 'prisma_stone_dark', 'brass': 'prisma_brass'}


def outputs():
    out = {}
    out['models/block/light_source.json'] = model('prisma_stone_dark', COMMON | {'lens': 'prisma_lens'}, LIGHT_SOURCE)
    out['models/block/radiant_projector.json'] = model(
        'prisma_stone_dark', COMMON | {'glow': 'sr2_part_cyan_glow', 'mirror': 'prisma_mirror'}, RADIANT_PROJECTOR)
    for st in ('off', 'on'):
        out[f'models/block/light_orb_{st}.json'] = model('prisma_stone', COMMON | {'eye': f'prisma_bullseye_{st}'}, LIGHT_ORB)
    for c in HARMONIZER_COLORS:
        for st in ('off', 'on'):
            t = COMMON | {'copper': 'prisma_copper', 'symbol': f'prisma_symbol_{c}_{st}'}
            out[f'models/block/harmonizer_{c}_{st}.json'] = model('prisma_brass', t, HARMONIZER_YOKE)
        out[f'models/block/harmonizer_{c}_item.json'] = model(
            'prisma_brass', COMMON | {'copper': 'prisma_copper', 'symbol': f'prisma_symbol_{c}_on'}, HARMONIZER_YOKE + HARMONIZER_BELL)
        out[f'items/harmonizer_{c}.json'] = item(f'{B}harmonizer_{c}_item')
    # 導管
    parts = []
    for st in ('off', 'on'):
        t = COMMON | {'pipe': f'prisma_conduit_{st}'}
        out[f'models/block/energy_conduit_{st}.json'] = model(f'prisma_conduit_{st}', t, CONDUIT_CORE)
        for arm, specs in CONDUIT_ARM.items():
            out[f'models/block/energy_conduit_{arm}_{st}.json'] = model(f'prisma_conduit_{st}', t, specs)
        p = 'true' if st == 'on' else 'false'
        parts.append({'apply': {'model': f'{B}energy_conduit_{st}'}, 'when': {'powered': p}})
        for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
            a = {'model': f'{B}energy_conduit_north_{st}', 'uvlock': False} | ({'y': y} if y else {})
            parts.append({'apply': a, 'when': {f: 'true', 'powered': p}})
        for f in ('up', 'down'):
            parts.append({'apply': {'model': f'{B}energy_conduit_{f}_{st}'}, 'when': {f: 'true', 'powered': p}})
    out['blockstates/energy_conduit.json'] = {'multipart': parts}
    out['models/block/energy_conduit_item.json'] = model(
        'prisma_conduit_on', COMMON | {'pipe': 'prisma_conduit_on'},
        CONDUIT_CORE + CONDUIT_ARM['north'] + [(5, 5, 11, 11, 11, 16, 'pipe')])
    out['items/energy_conduit.json'] = item(f'{B}energy_conduit_item')
    out['models/block/stabilizing_gate.json'] = model('prisma_brass', COMMON | {'field': 'prisma_field'},
                                                      STABILIZING_GATE, 'minecraft:translucent')
    out['models/block/unstable_wall.json'] = model('prisma_wall_core', {'core': 'prisma_wall_core', 'rainbow': 'prisma_rainbow'},
                                                   UNSTABLE_WALL, 'minecraft:translucent')
    out['models/block/tarr_growth.json'] = model('prisma_tarr', {'tarr': 'prisma_tarr'}, TARR_GROWTH)
    out['models/block/prisma_core_console.json'] = model('prisma_stone', COMMON | {'screen': 'prisma_screen'}, PRISMA_CORE_CONSOLE)
    out['blockstates/prisma_core_console.json'] = facing_states(f'{B}prisma_core_console')
    out['models/block/prisma_core_trophy.json'] = model('prisma_brass', COMMON, TROPHY_PEDESTAL)
    out['models/block/prisma_core_trophy_item.json'] = model('prisma_brass', COMMON | {'gem': 'prisma_gem'},
                                                             TROPHY_PEDESTAL + TROPHY_GEM)
    out['items/prisma_core_trophy.json'] = item(f'{B}prisma_core_trophy_item')
    for st, open_ in (('off', False), ('on', True)):
        out[f'models/block/shadow_sundial_door_{st}.json'] = model(
            'prisma_stone', COMMON | {'door': 'prisma_door', 'dial': 'prisma_dial'}, sundial(open_))
    out['items/shadow_sundial_door.json'] = item(f'{B}shadow_sundial_door_off')
    return out


def check(files):
    for rel, d in files.items():
        for el in d.get('elements', []):
            a, b = el['from'], el['to']
            for i in range(3):
                assert float(a[i]).is_integer() and float(b[i]).is_integer() and 0 <= a[i] < b[i] <= 16, (rel, el)
            if 'rotation' in el:
                assert el['rotation']['angle'] in (-22.5, 22.5, -45, 45), rel


# =============================================================== 寫入
def backup(path):
    b = BACKUP / path
    if path.exists() and not b.exists():
        b.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(path, b)
        m = path.with_suffix(path.suffix + '.mcmeta')
        if m.exists():
            shutil.copy2(m, b.with_suffix(b.suffix + '.mcmeta'))


def sheet(texs):
    names = sorted(texs)
    cols = 8
    rows = (len(names) + cols - 1) // cols
    im = Image.new('RGBA', (cols * 150, rows * 150), (50, 50, 56, 255))
    for i, n in enumerate(names):
        f = texs[n][0][0].resize((128, 128), Image.NEAREST)
        im.alpha_composite(f, ((i % cols) * 150 + 11, (i // cols) * 150 + 11))
    p = Path('build/previews/prisma_parts.png')
    p.parent.mkdir(parents=True, exist_ok=True)
    im.save(p)
    print('預覽', p)


def main():
    texs = textures()
    files = outputs()
    check(files)
    if '--sheet' in sys.argv:
        sheet(texs)
    if DRY:
        print(f'（試跑）{len(texs)} 張貼圖、{len(files)} 個 JSON')
        return
    for name, (frames, meta) in texs.items():
        p = TEX / f'{name}.png'
        backup(p)
        strip = Image.new('RGBA', (16, 16 * len(frames)))
        for i, f in enumerate(frames):
            strip.paste(f, (0, 16 * i))
        strip.save(p)
        m = p.with_suffix('.png.mcmeta')
        if meta:
            m.write_text(json.dumps({'animation': meta}, indent=2) + '\n', encoding='utf-8')
        elif m.exists():
            m.unlink()
    for rel, d in files.items():
        p = RES / rel
        backup(p)
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(json.dumps(d, indent=2) + '\n', encoding='utf-8')
    print(f'寫入 {len(texs)} 張貼圖、{len(files)} 個 JSON')


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    main()
