"""牧場三格高設備塔照 SR2 外形重做（工法 H，2026-12-09）。

2026-12-25 起這些模型改由 docs/art_spec_v7/facilities/build_ranch_machines.py 產生。這支留著當紀錄，不要再執行，會蓋掉新的模型。
2026-12-25 起寶藏艙（treasure_pod）改由 docs/art_spec_v7/facilities/build_field_devices.py 產生，這支不要再拿來做寶藏艙，會蓋掉新的模型。

使用者：「我的吸結晶基那類的可以都做模型一下」→ 選了「所有牧場設施」，一次一個給使用者看。

SR2 依據（docs/art_spec_v7/references/machines/）：
- fandom_SR2CorralPlortCollector.jpg：兩個白色圓角膠囊並排；上半深灰螢幕框＋米色卡片（深色圓角方塊裡一個灰 X，
  下面「XO」）、螢幕上方兩顆白色圓鈕；下半外側各一個深色圓窗（綠色花瓣燈）；底部藍色帶＋深色向上箭頭；
  中間一根白色圓柱：藍色底、兩圈萊姆綠燈帶、頂上藍環＋黃色發光圓蓋。
- fandom_SR2CorralAutofeeder.jpg、fandom_SR2CorralMusicBox.jpg：之後的餵食器、音樂盒。

我們的塔只有一格寬，收集器的兩個膠囊合成一個：正面＝螢幕＋中間的燈柱（燈帶數＝等級 1～3），
兩側各一個圓窗（原本在外側的那兩個），藍色帶的箭頭在燈柱左右。
座標：中間那一格的模型座標，y −16 是地面（塔的最下一格），整數、16 texel／格、零重疊 UV。
發光的零件（燈帶、圓蓋、花瓣燈）是獨立元素，加 light_emission。

用法（在專案根目錄）：python -I docs/art_spec_v7/models/build_ranch_towers.py [模型...] [--dry-run]
預覽：build/previews/ranch_towers/。
"""
from __future__ import annotations

import json
import shutil
import sys
from pathlib import Path

import numpy as np

ROOT = Path('.')
sys.path.insert(0, str(ROOT / 'tools'))
sys.path.insert(0, str(ROOT / 'docs/art_spec_v7/models'))
import ssbrush_baker as sb  # noqa: E402
import vanilla_paint as vp  # noqa: E402

RES = ROOT / 'src/main/resources/assets/mcslime'
PREVIEW = ROOT / 'build/previews/ranch_towers'
BACKUP = ROOT / '.texture_backups/2026-12-09_ranch_towers'
DRY = '--dry-run' in sys.argv
B = 'mcslime:block/'

MATS = {
    'shell': vp.Mat('#e7e5ee', 0.055, up=0.08, down=0.08),                       # 白色亮面塑膠
    'blue': vp.Mat('#2f84d4', 0.075, up=0.15, down=0.15),                        # 底部藍色帶
    'arrow': vp.Mat('#243a66', 0.06, rim=False, ground=False, up=0.0, down=0.0),
    'frame': vp.Mat('#4c5068', 0.07, rim=False, ground=False, up=0.1, down=0.1),  # 螢幕外框
    'card': vp.Mat('#eee0b8', 0.05, rim=False, ground=False, up=0.0, down=0.0),   # 米色卡片
    'icon': vp.Mat('#565c76', 0.06, rim=False, ground=False, up=0.0, down=0.0),
    'xmark': vp.Mat('#a5aabf', 0.06, rim=False, ground=False, up=0.0, down=0.0),
    'text': vp.Mat('#2b2e40', 0.05, rim=False, ground=False, up=0.0, down=0.0),
    'lime': vp.Mat('#b3ec3a', 0.08, rim=False, ground=False, up=0.0, down=0.0, extra=['#ecffb4']),
    'slot': vp.Mat('#8f9a86', 0.06, rim=False, ground=False, up=0.0, down=0.0),   # 沒亮的燈帶
    'cap': vp.Mat('#f1e44c', 0.07, rim=False, ground=False, up=0.0, down=0.0, extra=['#fffbcc']),
    'rubber': vp.Mat('#3e4154', 0.07, rim=False, ground=False, up=0.1, down=0.1),
    'hole': vp.Mat('#22242f', 0.05, rim=False, ground=False, up=0.0, down=0.0),
    'petal': vp.Mat('#62e04e', 0.07, rim=False, ground=False, up=0.0, down=0.0, extra=['#cbffb4']),
    'gap': vp.Mat('#8d92a6', 0.065, up=0.12, down=0.12),                          # 膠囊之間的金屬
    'pill': vp.Mat('#cfd2e4', 0.05, rim=False, ground=False, up=0.0, down=0.0),   # 餵食器的速度膠囊
    'panel': vp.Mat('#3c9ad6', 0.07, rim=False, ground=False, up=0.1, down=0.1),  # 音樂盒的藍色喇叭板
    'ring': vp.Mat('#ece2d2', 0.05, rim=False, ground=False, up=0.05, down=0.05), # 米色圓環／錐盆
    'glow': vp.Mat('#f7e65a', 0.07, rim=False, ground=False, up=0.0, down=0.0, extra=['#fffbd0']),   # 黃色燈條
    'led': vp.Mat('#1c1e28', 0.04, rim=False, ground=False, up=0.0, down=0.0),   # 入口深處的 LED 板（發光元素，底色深）
    'eye': vp.Mat('#6dff3e', 0.05, rim=False, ground=False, up=0.0, down=0.0, extra=['#d4ffb8']),   # 史萊姆雙眼 LED
    # 寶藏艙
    'podshell': vp.Mat('#cfdcec', 0.05, up=0.08, down=0.08),                     # 上下淺灰藍外殼
    'podbase': vp.Mat('#8a90a2', 0.065, up=0.12, down=0.12),                     # 底座
    'seam': vp.Mat('#2c3447', 0.05, rim=False, ground=False, up=0.0, down=0.0),  # 蓋子接縫／扣環
    'cyan': vp.Mat('#3f86a3', 0.05, rim=False, ground=False, up=0.0, down=0.0, extra=['#7fb4c6']),   # 扣環上的藍燈（使用者：太亮藍，壓暗降飽和）
    'latch': vp.Mat('#4a5266', 0.075, rim=True, ground=False, up=0.18, down=0.18),   # 扣環：深灰藍金屬，有邊框與明暗
    'hi': vp.Mat('#f4f8ff', 0.03, rim=False, ground=False, up=0.0, down=0.0),    # 頂殼高光
    'rb0': vp.Mat('#ff9e7a', 0.05, rim=False, ground=False, up=0.0, down=0.0),               # 彩虹殼：橘粉
    'rb1': vp.Mat('#f77fb6', 0.05, rim=False, ground=False, up=0.0, down=0.0),               #         粉紅
    'rb2': vp.Mat('#df78f0', 0.05, rim=False, ground=False, up=0.0, down=0.0),               #         桃紫
    'rb3': vp.Mat('#a476f2', 0.05, rim=False, ground=False, up=0.0, down=0.0),               #         紫
    'rb4': vp.Mat('#4b97f0', 0.05, rim=False, ground=False, up=0.0, down=0.0),               #         藍
    # 倉庫（筒倉）
    'tank': vp.Mat('#2b3862', 0.07, up=0.12, down=0.12),                         # 深藍圓頂儲存槽
    'tankdark': vp.Mat('#1f2640', 0.06, rim=False, ground=False, up=0.08, down=0.08),   # 支腳之間的深色核心
    'spanel': vp.Mat('#e7e5ee', 0.055, up=0.08, down=0.08),                      # 出口面板（同 shell，另一個 key 方便畫螢幕）
    # 稻草人（SR2 Scareslime）
    'tarr': vp.Mat('#26232f', 0.07, rim=False, ground=False, up=0.12, down=0.12, extra=['#4a4560']),   # 黑色球頭（帶一點紫）
    'teeth': vp.Mat('#eeecf2', 0.04, rim=False, ground=False, up=0.0, down=0.0),  # 白色眼睛／牙齒
    'coil': vp.Mat('#2e2d38', 0.07, rim=False, ground=False, up=0.1, down=0.1),   # 黑色彈簧
    'button': vp.Mat('#c9363c', 0.06, rim=False, ground=False, up=0.0, down=0.0, extra=['#ec7068']),   # 右眼的紅色鈕扣
    # 焚化爐（SR2 Incinerator）
    'core': vp.Mat('#25232e', 0.06, rim=False, ground=False, up=0.1, down=0.1),    # 腳中間的黑色芯
    'stripe': vp.Mat('#ffa83c', 0.06, rim=False, ground=False, up=0.0, down=0.0, extra=['#ffd27a']),   # 芯上發光的橘色斜紋
    'flame': vp.Mat('#fff1c2', 0.05, rim=False, ground=False, up=0.0, down=0.0, extra=['#ffe39a', '#fffbe8']),   # 白熱燈管
    'dome': vp.Mat('#2c2f42', 0.07, up=0.12, down=0.12),                          # 頂上深色圓蓋
    # 精煉廠（SR2 Refinery）
    'rshell': vp.Mat('#8c93a8', 0.06, rim=False, ground=False, up=0.1, down=0.1),   # 灰藍色球殼
    'rband': vp.Mat('#c3c8d8', 0.04, rim=False, ground=False, up=0.0, down=0.0),    # 球上方那圈淺色線
    'rdark': vp.Mat('#4d5068', 0.07, up=0.12, down=0.12),                          # 支架、煙囪口
    'navy': vp.Mat('#38385c', 0.07, up=0.12, down=0.12),                           # 深藍底座
    'hatch': vp.Mat('#56556f', 0.06, rim=False, ground=False, up=0.08, down=0.08), # 正面艙門
}
GLOW = {'lime', 'cap', 'petal', 'glow', 'led', 'eye', 'cyan', 'stripe', 'flame'}


# ------------------------------------------------------------------ 幾何
# 收集器（使用者 2026-12-09：「兩個並排放很奇怪 可以順應直角嗎?」「一處只能蒐集兩種」）：
# 裝在圍欄的直角轉角外側，兩個膠囊沿著轉角的兩邊排成 L 形，各自朝外；柱子在 L 的內角（x 8、z −8）。
# 每個膠囊放一種晶粉：正面上半螢幕、下半圓窗（吸晶粉的口）。內角有燈柱（亮幾段＝等級）和抱住柱子的夾環。
#   膠囊 A：x 2～14、z −2～10，朝 +z（裝置的 FACING）
#   膠囊 B：x 14～26、z −14～−2，朝 +x（FACING 往左轉 90°，Direction.getCounterClockWise）
# 對應 CorralMount.CORNER 的佔地。兩個膠囊用同一套「膠囊座標」設計（正面 +z、x 2～14、背面 z −2），
# B 的元素和 texel 都用 to_b／from_b 換算。
def to_b(box):
    """膠囊座標的盒子 → 膠囊 B 的模型座標（正面 +z 轉成 +x）：X = z + 16，Z = −x。"""
    x0, y0, z0, x1, y1, z1 = box
    return (z0 + 16, y0, -x1, z1 + 16, y1, -x0)


def capsule(out, top=20):
    """膠囊座標的一個膠囊。out：外側圓角在哪邊（−1＝左、+1＝右；另一邊貼著內角的燈柱）。"""
    x0, x1 = 2, 14
    ox0, ox1 = (x0 - 1, x0) if out < 0 else (x1, x1 + 1)
    return [
        ((x0, -16, -2, x1, -15, 11), 'shell'),          # 腳（往前撇 1 px）
        ((x0, -15, -2, x1, top, 6), 'shell'),           # 主體（後段）
        ((x0, -15, 6, x1, -7, 10), 'shell'),            # 主體前段：入口下面
        ((x0, 3, 6, x1, top, 10), 'shell'),             #           入口上面
        ((ox0, -15, -1, ox1, top - 2, 9), 'shell'),     # 外側圓角
        ((x0 + 1, top, -1, x1 - 1, top + 1, 9), 'shell'),   # 頂部收邊
        ((x0 + 3, top + 1, 0, x1 - 3, top + 2, 8), 'shell'),
        ((3, 4, 10, 13, 17, 11), 'frame'),              # 螢幕
        ((4, 18, 10, 6, 20, 11), 'shell'),              # 兩顆圓鈕
        ((10, 18, 10, 12, 20, 11), 'shell'),
    ] + mouth(8, -2, 3, x0, x1, -7, 3, 7, 10) + eyes(8, -2, 3, 10)   # 正面凹進去的入口（吸晶粉的口）＋史萊姆雙眼


def collector(tier):
    els = [(b, k, 'A') for b, k in capsule(-1)] + [(to_b(b), k, 'B') for b, k in capsule(+1)]
    els += [((4, 8, -12, 12, 11, -4), 'shell', 'C'),    # 抱住柱子的夾環（柱子在 x 8、z −8）
            ((5, 2, -4, 11, 14, -2), 'shell', 'C'),     # A 往後接到夾環的支架
            ((12, 2, -11, 14, 14, -5), 'shell', 'C')]   # B 往旁邊接到夾環的支架
    # 內角燈柱（x 14～20、z −2～4，貼著 A 的右側和 B 的左側）：藍色底 → 三段燈帶 → 白色柱身 → 藍環 → 黃色圓蓋
    c = (14, 20, -2, 4)
    els += [((c[0], -16, c[2], c[1], -12, c[3]), 'blue', 'C')]
    y = -12
    for i in range(3):
        els.append(((c[0], y, c[2], c[1], y + 1, c[3]), 'shell', 'C'))
        els.append(((c[0], y + 1, c[2], c[1], y + 3, c[3]), 'lime' if i < tier else 'slot', 'C'))
        y += 3
    els += [((c[0], y, c[2], c[1], 1, c[3]), 'shell', 'C'),
            ((c[0], 1, c[2], c[1], 2, c[3]), 'blue', 'C'),
            ((c[0] + 1, 2, c[2] + 1, c[1] - 1, 3, c[3] - 1), 'cap', 'C')]
    return els


def disc(cx, cy, r, z0, z1, key):
    """正面朝 +z 的圓盤，用不重疊的直條元素拼成（每一欄高度取圓的弦長，相同高度的相鄰欄合併）。
    cx, cy：圓心（模型單位，落在格線上）；r：半徑（整數）。"""
    cols = []
    for i in range(-r, r):
        h = int(round(np.sqrt(max(r * r - (i + 0.5) ** 2, 0.0)) - 0.15))
        cols.append((i, max(h, 1)))
    els, start = [], 0
    for k in range(1, len(cols) + 1):
        if k == len(cols) or cols[k][1] != cols[start][1]:
            i0, h = cols[start]
            i1 = cols[k - 1][0] + 1
            els.append(((cx + i0, cy - h, z0, cx + i1, cy + h, z1), key))
            start = k
    return els


def chords(cx, r):
    cols = {}
    for i in range(-r, r):
        h = int(round(np.sqrt(max(r * r - (i + 0.5) ** 2, 0.0)) - 0.15))
        cols[cx + i] = max(h, 1)
    return cols


def holed_slab(cx, cy, r, x0, x1, y0, y1, z0, z1, key):
    """(x0..x1, y0..y1, z0..z1) 中間挖一個半徑 r 的圓洞（相同高度的相鄰欄合併成一個元素）。"""
    cols, els, x = chords(cx, r), [], x0
    while x < x1:
        h = cols.get(x, 0)
        x_end = x + 1
        while x_end < x1 and cols.get(x_end, 0) == h:
            x_end += 1
        if h == 0:
            els.append(((x, y0, z0, x_end, y1, z1), key))
        else:
            if cy - h > y0:
                els.append(((x, y0, z0, x_end, cy - h, z1), key))
            if cy + h < y1:
                els.append(((x, cy + h, z0, x_end, y1, z1), key))
        x = x_end
    return els


def annulus(cx, cy, r_in, r_out, z0, z1, key):
    """圓環（內半徑 r_in、外半徑 r_out），一欄一個（或上下兩個）元素。"""
    outer, inner, els = chords(cx, r_out), chords(cx, r_in), []
    for x, ho in sorted(outer.items()):
        hi = inner.get(x, 0)
        if hi == 0:
            els.append(((x, cy - ho, z0, x + 1, cy + ho, z1), key))
        elif ho > hi:
            els.append(((x, cy - ho, z0, x + 1, cy - hi, z1), key))
            els.append(((x, cy + hi, z0, x + 1, cy + ho, z1), key))
    return els


def mouth(cx, cy, r, x0, x1, y0, y1, z_led, z_front, key='shell'):
    """入口（使用者 2026-12-09：「大史萊姆嘴巴凹下去作為入口」「感覺太直了」）：正面朝 +z 的一塊
    (x0..x1, y0..y1, z_led..z_front)，挖一個喇叭口：最前面 1 px 半徑 r + 1，裡面半徑 r，洞底是一片發光的 LED 板
    (z_led − 1..z_led)，綠色太陽由 design_mouth 畫上去；洞壁和台階（米色）也由 design_mouth 刷。"""
    # 使用者 2026-12-09：「他的吸出口會稍微突出來」：喇叭口外面再一圈白色唇邊，凸出正面 1 px
    return ([((x0, y0, z_led - 1, x1, y1, z_led), 'led')]
            + holed_slab(cx, cy, r, x0, x1, y0, y1, z_led, z_front - 1, key)
            + holed_slab(cx, cy, r + 1, x0, x1, y0, y1, z_front - 1, z_front, key)
            + annulus(cx, cy, r + 1, r + 2, z_front, z_front + 1, key))


def eyes(cx, cy, r, z_front):
    """史萊姆雙眼 LED：唇邊外面左上、右上（45°）各一顆 2×2 的螢光綠燈，凸出正面 1 px。"""
    d = (r + 2.5) * np.sqrt(0.5)
    y = int(round(cy + d)) - 1
    xl, xr = int(round(cx - d)) - 1, int(round(cx + d)) - 1
    return [((xl, y, z_front, xl + 2, y + 2, z_front + 1), 'eye'),
            ((xr, y, z_front, xr + 2, y + 2, z_front + 1), 'eye')]


def design_mouth(cv, keymap, cx, cy, r, z_led, z_front):
    """入口：洞壁和喇叭口的台階刷米色，洞底 LED 板畫綠色太陽（圓環＋8 道光芒），中間留深色（作物剪影／空著）。"""
    p, n = cv.pos, cv.nrm
    dx, dy = p[..., 0] - cx, p[..., 1] - cy
    rr = np.hypot(dx, dy)
    inside = cv.mask & (rr < r + 1.01) & (p[..., 2] > z_led - 0.01) & (p[..., 2] < z_front + 1.01) & (keymap != 'led') & (keymap != 'eye')
    wall = n[..., 2] < 0.5
    ledge = (n[..., 2] > 0.5) & (np.abs(p[..., 2] - (z_front - 1)) < 1e-3)
    keymap[inside & (wall | ledge)] = 'ring'
    led = cv.mask & (keymap == 'led') & (n[..., 2] > 0.5) & (np.abs(p[..., 2] - z_led) < 1e-3) & (rr < r + 0.01)
    # 用 texel 中心算（像素格的中心）
    fx, fy = np.floor(p[..., 0] + 1e-4) + 0.5 - cx, np.floor(p[..., 1] + 1e-4) + 0.5 - cy
    pr = np.hypot(fx, fy)
    ang = np.degrees(np.arctan2(fy, fx)) % 45.0
    ray = (ang < 12.0) | (ang > 33.0)
    keymap[led & (pr > 0.42 * r) & (pr < 0.68 * r)] = 'lime'
    keymap[led & (pr > 0.80 * r) & (pr < 1.0 * r) & ray] = 'lime'
    return keymap


def local_pos(cv):
    out = cv.pos.copy()
    for rid, r in enumerate(cv.rects):
        m = cv.face_id == rid
        out[m] = r.cube.to_local(cv.pos[m])
    return out


# ------------------------------------------------------------------ 面上的圖案
def at(p, x, y):
    """texel 中心落在 (x, y) 那一格（模型單位，左下角）。"""
    return (np.floor(p[..., 0]) == x) & (np.floor(p[..., 1]) == y)


def glyph(mask_face, p, x0, y_top, rows):
    out = np.zeros(mask_face.shape, bool)
    for j, row in enumerate(rows):
        for i, ch in enumerate(row):
            if ch == '#':
                out |= at(p, x0 + i, y_top - j)
    return out & mask_face


def design_screen(cv, keymap, dx, y0=4, y1=17, front_z=10):
    """米色卡片＋深色圓角方塊（空的；X 和數量由 DynamicZoneDeviceRenderer 畫在上面）。"""
    p, n = cv.pos, cv.nrm
    fx, fy = np.floor(p[..., 0]) - dx, np.floor(p[..., 1])
    face = cv.mask & (keymap == 'frame') & (n[..., 2] > 0.5) & (np.abs(p[..., 2] - front_z) < 1e-3) \
        & (fx >= 3) & (fx <= 12)
    card = face & (fx >= 4) & (fx <= 11) & (fy >= y0 + 1) & (fy <= y1 - 2)
    corner = card & ((fx == 4) | (fx == 11)) & ((fy == y0 + 1) | (fy == y1 - 2))
    keymap[card & ~corner] = 'card'
    icon = card & (fx >= 5) & (fx <= 10) & (fy >= y1 - 8) & (fy <= y1 - 3)
    icorner = icon & ((fx == 5) | (fx == 10)) & ((fy == y1 - 8) | (fy == y1 - 3))
    keymap[icon & ~icorner] = 'icon'
    return keymap


def design_band(cv, keymap, y_band=-7):
    """（單膠囊座標）膠囊下段刷成藍色帶，上緣幾格白色磨損；正面中間一個深色向上箭頭。"""
    p, n = cv.pos, cv.nrm
    shell = cv.mask & (keymap == 'shell') & (p[..., 1] < 0) & (p[..., 2] > -2.01)
    side = np.abs(n[..., 1]) < 0.5
    keymap[shell & side & (p[..., 1] < y_band) & (p[..., 1] > -15)] = 'blue'
    edge = cv.mask & (keymap == 'blue') & side & (np.floor(p[..., 1]) == y_band - 1)
    along = np.floor(p[..., 0] + p[..., 2] + 1e-4).astype(int)
    wear = np.random.default_rng(5).random(64) < 0.3
    keymap[edge & wear[along % 64]] = 'shell'
    front = cv.mask & (keymap == 'blue') & (n[..., 2] > 0.5) & (np.abs(p[..., 2] - 10) < 1e-3)
    keymap[glyph(front, p, 6, -8, ['.##.', '####', '.##.', '.##.', '.##.'])] = 'arrow'
    return keymap


def design_porthole(cv, keymap):
    """（單膠囊座標）正面凹進去的入口：洞壁米色、洞底綠色太陽 LED。"""
    return design_mouth(cv, keymap, 8, -2, 3, 7, 10)


class CapsuleView:
    """把屬於某個膠囊的 texel 換成單膠囊座標（B：x = −Z、z = X − 16；法線同樣轉），其餘 texel 不在 mask 裡。"""
    def __init__(self, cv, which, part):
        self.mask = cv.mask & (part == which)
        pos, nrm = cv.pos.copy(), cv.nrm.copy()
        if which == 'B':
            pos[..., 0], pos[..., 2] = -cv.pos[..., 2], cv.pos[..., 0] - 16
            nrm[..., 0], nrm[..., 2] = -cv.nrm[..., 2], cv.nrm[..., 0]
        self.pos, self.nrm = pos, nrm


def design_collector_factory(els):
    def design(cv, keymap):
        parts = np.array([e[2] for e in els], dtype=object)
        # face_id 指的是 rect；rect 對回元素
        idx = np.array([r.cube.idx for r in cv.rects])
        part = np.where(cv.face_id >= 0, parts[idx[np.maximum(cv.face_id, 0)]], '')
        for which in ('A', 'B'):
            view = CapsuleView(cv, which, part)
            keymap = design_screen(view, keymap, 0, front_z=11)
            keymap = design_band(view, keymap)
            keymap = design_porthole(view, keymap)
        return keymap
    return design


# 圓鈕中心（模型座標）：A 在正面 z 10～11；B 是同一組換到 +x 那面
BOLTS = [(5.0, 19.0, 10.5), (11.0, 19.0, 10.5), (26.5, 19.0, -5.0), (26.5, 19.0, -11.0)]


def steps_collector(cv, keymap):
    """燈柱、圓鈕、夾環是圓的：圓柱／球面明暗；主體白殼不做漸層（交給遊戲打光）。"""
    ax = vp.form_steps(cv, vp.axis_normals(cv), levels=1, face_weight=0.4)
    p = cv.pos
    column = (p[..., 0] > 13.99) & (p[..., 0] < 20.01) & (p[..., 2] > -2.01) & (p[..., 2] < 4.01) & (p[..., 1] < 3.01)
    collar = (p[..., 2] < -3.99) & (p[..., 2] > -12.01) & (p[..., 0] < 12.01) & (p[..., 1] > 7.99) & (p[..., 1] < 11.01)
    bc = np.array(BOLTS)
    d = np.linalg.norm(p[..., None, :] - bc, axis=-1)
    near = bc[np.argmin(d, axis=-1)]
    bolt = (p[..., 1] > 17.99) & (np.min(d, axis=-1) < 2.0)
    bolt_steps = vp.form_steps(cv, p - near, levels=2, face_weight=0.2)
    collar_steps = vp.form_steps(cv, (p - np.array([8.0, 0.0, -8.0])) * np.array([1, 0, 1]), levels=1, face_weight=0.3)
    shell = np.where(bolt, bolt_steps, np.where(column, ax, np.where(collar, collar_steps, 0)))
    return {'shell': shell,
            'blue': np.where(column, ax, 0),
            'cap': vp.form_steps(cv, vp.sphere_normals(cv, (17, 1, 1)), levels=1, face_weight=0.3)}


# ------------------------------------------------------------------ 收集器（並排版，備用）
# 圍欄沒有直角轉角可以裝 L 形時（菱形、尖角三角形、圓形的某些位置）才用：兩個膠囊並排在柱子外側，
# 對應 CorralMount.STRAIGHT 的佔地（橫向 ±1.0625 格、前後 z −3～10）。方塊狀態 twin=true。
TWIN_CAPS = {'L': (-7, 5, -1), 'R': (11, 23, +1)}   # 膠囊 x 範圍、外側方向
TWIN_DX = {'L': -9, 'R': 9}                          # 相對單膠囊（x 3～13）的位移


def twin_capsule(side, top=20):
    x0, x1, out = TWIN_CAPS[side]
    ox0, ox1 = (x0 - 1, x0) if out < 0 else (x1, x1 + 1)
    cx = (x0 + x1) // 2
    dx = TWIN_DX[side]
    return [
        ((x0, -16, -3, x1, -15, 10), 'shell'),
        ((x0, -15, -3, x1, top, 5), 'shell'),
        ((x0, -15, 5, x1, -7, 9), 'shell'),
        ((x0, 3, 5, x1, top, 9), 'shell'),
        ((ox0, -15, -2, ox1, top - 2, 8), 'shell'),
        ((x0 + 1, top, -2, x1 - 1, top + 1, 8), 'shell'),
        ((x0 + 3, top + 1, -1, x1 - 3, top + 2, 7), 'shell'),
        ((3 + dx, 4, 9, 13 + dx, 17, 10), 'frame'),
        ((4 + dx, 18, 9, 6 + dx, 20, 10), 'shell'),
        ((10 + dx, 18, 9, 12 + dx, 20, 10), 'shell'),
    ] + mouth(cx, -2, 3, x0, x1, -7, 3, 6, 9) + eyes(cx, -2, 3, 9)


def collector_twin(tier):
    els = twin_capsule('L') + twin_capsule('R')
    els += [((5, -15, -3, 11, 19, 2), 'gap'),
            ((5, 2, -5, 11, 14, -3), 'shell'),
            ((4, 8, -12, 12, 11, -5), 'shell')]
    els += [((6, -15, 2, 10, -12, 10), 'blue')]
    y = -12
    for i in range(3):
        els.append(((6, y, 2, 10, y + 1, 10), 'shell'))
        els.append(((6, y + 1, 2, 10, y + 3, 10), 'lime' if i < tier else 'slot'))
        y += 3
    els += [((6, y, 2, 10, 1, 10), 'shell'),
            ((6, 1, 2, 10, 2, 10), 'blue'),
            ((6, 2, 2, 10, 3, 10), 'cap')]
    return els


def design_twin(cv, keymap):
    p, n = cv.pos, cv.nrm
    for side in TWIN_CAPS:
        keymap = design_screen(cv, keymap, TWIN_DX[side])
    caps = (p[..., 0] < 5.01) | (p[..., 0] > 10.99)
    shell = cv.mask & (keymap == 'shell') & (p[..., 1] < 0) & caps & (p[..., 2] > -3.01)
    side = np.abs(n[..., 1]) < 0.5
    keymap[shell & side & (p[..., 1] < -7) & (p[..., 1] > -15)] = 'blue'
    edge = cv.mask & (keymap == 'blue') & side & caps & (np.floor(p[..., 1]) == -8)
    along = np.floor(p[..., 0] + p[..., 2] + 1e-4).astype(int)
    wear = np.random.default_rng(5).random(64) < 0.3
    keymap[edge & wear[along % 64]] = 'shell'
    front = cv.mask & (keymap == 'blue') & (n[..., 2] > 0.5) & (np.abs(p[..., 2] - 9) < 1e-3)
    for xa in (-3, 15):
        keymap[glyph(front, p, xa, -8, ['.##.', '####', '.##.', '.##.', '.##.'])] = 'arrow'
    for cx in (-1, 17):
        keymap = design_mouth(cv, keymap, cx, -2, 3, 6, 9)
    return keymap


TWIN_BOLTS = [(5 + d, 19.0, 9.0) for d in (-9, 9)] + [(11 + d, 19.0, 9.0) for d in (-9, 9)]


def steps_twin(cv, keymap):
    ax = vp.form_steps(cv, vp.axis_normals(cv), levels=1, face_weight=0.4)
    p = cv.pos
    column = (p[..., 0] > 5.99) & (p[..., 0] < 10.01) & (p[..., 2] > 1.99) & (p[..., 1] < 3.01)
    collar = (p[..., 2] < -4.99) & (p[..., 1] > 7.99) & (p[..., 1] < 11.01)
    bc = np.array(TWIN_BOLTS)
    d = np.linalg.norm(p[..., None, :] - bc, axis=-1)
    near = bc[np.argmin(d, axis=-1)]
    bolt = (p[..., 1] > 17.99) & (p[..., 2] > 8.99) & (np.min(d, axis=-1) < 2.0)
    bolt_steps = vp.form_steps(cv, p - near, levels=2, face_weight=0.2)
    collar_steps = vp.form_steps(cv, (p - np.array([8.0, 0.0, -8.0])) * np.array([1, 0, 1]), levels=1, face_weight=0.3)
    shell = np.where(bolt, bolt_steps, np.where(column, ax, np.where(collar, collar_steps, 0)))
    return {'shell': shell, 'blue': np.where(column, ax, 0),
            'cap': vp.form_steps(cv, vp.sphere_normals(cv, (8, 1, 7)), levels=1, face_weight=0.3)}


# ------------------------------------------------------------------ 自動餵食器（fandom_SR2CorralAutofeeder.jpg）
# 一個白色膠囊（14 px 寬），一樣掛在圍欄柱外側（背後夾環抱住柱子）。正面由上而下：兩顆圓鈕、螢幕（米色卡片＋
# 深色方塊，下面一條速度膠囊，亮幾格＝等級）、藍環黃色按鈕、大圓窗（8 片綠色花瓣，食物從這裡裝進去）、藍色帶＋箭頭。
# 右側一條白色分節軟管從頂上繞到圓窗旁。食物從背後頂上射過柵欄進圍欄（DynamicZoneBlockEntity.tickAutoFeeder）。
def feeder(tier):
    top = 21
    els = [
        ((1, -16, -3, 15, -15, 10), 'shell'),           # 腳
        ((1, -15, -3, 15, top, 9), 'shell'),            # 主體
        ((0, -15, -2, 1, top - 2, 8), 'shell'),         # 兩側圓角
        ((15, -15, -2, 16, top - 2, 8), 'shell'),
        ((2, top, -2, 14, top + 1, 8), 'shell'),        # 頂部收邊
        ((4, top + 1, -1, 12, top + 2, 7), 'shell'),
        ((3, 4, 9, 13, 18, 10), 'frame'),               # 螢幕
        ((4, 19, 9, 6, 21, 10), 'shell'),               # 兩顆圓鈕
        ((10, 19, 9, 12, 21, 10), 'shell'),
        ((6, 1, 9, 10, 2, 11), 'blue'),                 # 按鈕：藍環
        ((6, 2, 9, 10, 3, 11), 'cap'),                  #       黃色圓頂
        ((16, -4, 2, 19, 15, 5), 'shell'),              # 右側軟管
        ((16, -7, 2, 19, -4, 5), 'shell'),              #   下彎頭
        ((16, 15, 2, 19, 18, 5), 'shell'),              #   上彎頭
        ((5, 2, -5, 11, 14, -3), 'shell'),              # 往後接到柱子的支架
        ((4, 8, -12, 12, 11, -5), 'shell'),             # 抱住柱子的夾環
    ] + disc(8, -4, 5, 9, 10, 'rubber')                 # 大圓窗（食物從這裡裝進去）
    return els


def design_feeder_factory(tier):
    def design(cv, keymap):
        p, n = cv.pos, cv.nrm
        # 螢幕：卡片＋深色方塊（y1＝18：方塊 fy 10～15，卡片 fy 5～16）；卡片下方一條速度膠囊
        keymap = design_screen(cv, keymap, 0, y0=4, y1=18)
        face = cv.mask & (n[..., 2] > 0.5) & (np.abs(p[..., 2] - 10) < 1e-3) & (keymap == 'card')
        fx, fy = np.floor(p[..., 0]), np.floor(p[..., 1])
        pill = face & (fx >= 5) & (fx <= 10) & (fy >= 6) & (fy <= 7)
        keymap[pill] = 'pill'
        for i, bx in enumerate((5, 7, 9)):          # 3 段、每段 2 px：亮幾段＝等級
            keymap[pill & ((fx == bx) | (fx == bx + 1))] = 'cap' if i < tier else 'slot'
        # 藍色帶（y < −9）＋正面中間的箭頭
        caps = cv.mask & (keymap == 'shell') & (p[..., 0] < 16.01) & (p[..., 2] > -3.01) & (p[..., 1] < 0)
        side = np.abs(n[..., 1]) < 0.5
        keymap[caps & side & (p[..., 1] < -9) & (p[..., 1] > -15)] = 'blue'
        edge = cv.mask & (keymap == 'blue') & side & (np.floor(p[..., 1]) == -10)
        along = np.floor(p[..., 0] + p[..., 2] + 1e-4).astype(int)
        wear = np.random.default_rng(7).random(64) < 0.3
        keymap[edge & wear[along % 64]] = 'shell'
        front = cv.mask & (keymap == 'blue') & (n[..., 2] > 0.5) & (np.abs(p[..., 2] - 9) < 1e-3)
        keymap[glyph(front, p, 6, -10, ['.##.', '####', '.##.', '.##.'])] = 'arrow'
        # 大圓窗：8 片花瓣
        win = cv.mask & (keymap == 'rubber') & (n[..., 2] > 0.5) & (np.abs(p[..., 2] - 10) < 1e-3)
        x, y = p[..., 0] - 8, p[..., 1] + 4
        r = np.hypot(x, y)
        keymap[win & (r < 4.0)] = 'hole'
        ang = np.arctan2(y, x)
        keymap[win & (r > 1.6) & (r < 3.7) & (np.cos(8 * ang) > 0.3)] = 'petal'
        # 軟管：每 3 px 一圈深色接環
        hose = cv.mask & (keymap == 'shell') & (p[..., 0] > 15.99) & (p[..., 2] > 1.99) & (p[..., 2] < 5.01)
        keymap[hose & (np.floor(p[..., 1]) % 3 == 0) & (p[..., 1] > -4) & (p[..., 1] < 15)] = 'rubber'
        return keymap
    return design


FEEDER_BOLTS = [(5.0, 20.0, 9.0), (11.0, 20.0, 9.0)]


def steps_feeder(cv, keymap):
    p = cv.pos
    bc = np.array(FEEDER_BOLTS)
    d = np.linalg.norm(p[..., None, :] - bc, axis=-1)
    near = bc[np.argmin(d, axis=-1)]
    bolt = (p[..., 1] > 18.99) & (p[..., 2] > 8.99) & (np.min(d, axis=-1) < 2.0)
    hose = (p[..., 0] > 15.99) & (p[..., 2] > 1.99) & (p[..., 2] < 5.01)
    collar = (p[..., 2] < -4.99) & (p[..., 1] > 7.99) & (p[..., 1] < 11.01)
    ax = vp.form_steps(cv, vp.axis_normals(cv), levels=1, face_weight=0.4)
    collar_steps = vp.form_steps(cv, (p - np.array([8.0, 0.0, -8.0])) * np.array([1, 0, 1]), levels=1, face_weight=0.3)
    shell = np.where(bolt, vp.form_steps(cv, p - near, levels=2, face_weight=0.2),
                     np.where(hose, ax, np.where(collar, collar_steps, 0)))
    return {'shell': shell, 'rubber': np.where(hose, ax, 0),
            'cap': vp.form_steps(cv, vp.sphere_normals(cv, (8, 1, 10)), levels=1, face_weight=0.3)}


# ------------------------------------------------------------------ 音樂盒（fandom_SR2CorralMusicBox.jpg）
# 高高的白色柱子，掛在圍欄柱外側（背後夾環抱住柱子，柱子在 z −8）。上半是圓頭：藍色方板上一個大喇叭（米色錐盆、
# 深色中心、四角螺絲），下面一個小高音喇叭。下半是兩根白色側柱，外側一條發光的黃色燈條，中間凹進去一疊圓環；
# 從最下面往上亮起的圓環數＝等級。高度剛好 3 格（y −16～32）。
def music_box(tier):
    els = [
        ((0, -16, -3, 16, -15, 10), 'shell'),           # 底座（往外撇）
        ((1, -15, -2, 4, 8, 8), 'shell'),               # 左右側柱
        ((12, -15, -2, 15, 8, 8), 'shell'),
        ((0, -13, 1, 1, 7, 6), 'glow'),                 # 外側黃色燈條
        ((15, -13, 1, 16, 7, 6), 'glow'),
        ((4, -15, -2, 12, 8, -1), 'shell'),             # 圓環後面的背板
        ((6, -15, -1, 10, 8, 3), 'rubber'),             # 中間的芯
        ((2, 7, -1, 14, 8, 8), 'shell'),                # 頭部下緣（圓角）
        ((1, 8, -2, 15, 28, 9), 'shell'),               # 頭部
        ((0, 10, -1, 1, 26, 8), 'shell'),               # 頭部左右圓角
        ((15, 10, -1, 16, 26, 8), 'shell'),
        ((2, 28, -1, 14, 30, 8), 'shell'),              # 圓頂
        ((4, 30, 0, 12, 31, 7), 'shell'),
        ((3, 16, 9, 13, 26, 10), 'panel'),              # 藍色喇叭板
        ((5, 12, -5, 11, 15, -2), 'shell'),             # 往後接到夾環的支架
        ((4, 12, -12, 12, 15, -5), 'shell'),            # 抱住柱子的夾環
    ]
    # 一疊圓環（由下往上 5 個）；從最下面往上亮，亮幾圈＝等級（最上面那圈會被頭部擋住一半，不用來表示等級）
    for i, y in enumerate((-13, -9, -5, -1, 3)):
        lit = i < tier
        els.append(((5, y, -1, 11, y + 2, 5), 'glow' if lit else 'ring'))
    els += disc(8, 21, 4, 10, 11, 'rubber')              # 大喇叭
    els += disc(8, 11, 3, 9, 10, 'rubber')               # 小高音喇叭
    return els


def design_music(cv, keymap):
    p, n = cv.pos, cv.nrm
    # 喇叭：外圈深色橡膠，裡面挖成深色（米色錐盆由 DynamicZoneDeviceRenderer 畫在上面，跟著節拍一鼓一縮）
    for cy, r_out, zf in ((21, 4, 11), (11, 3, 10)):
        on = cv.mask & (keymap == 'rubber') & (n[..., 2] > 0.5) & (np.abs(p[..., 2] - zf) < 1e-3) & (np.abs(p[..., 1] - cy) < r_out + 0.01)
        r = np.hypot(p[..., 0] - 8, p[..., 1] - cy)
        keymap[on & (r < r_out - 0.9)] = 'hole'
    # 喇叭板四角的螺絲
    face = cv.mask & (keymap == 'panel') & (n[..., 2] > 0.5)
    for x, y in ((4, 24), (11, 24), (4, 17), (11, 17)):
        keymap[face & at(p, x, y)] = 'shell'
    return keymap


def steps_music(cv, keymap):
    ax = vp.form_steps(cv, vp.axis_normals(cv), levels=1, face_weight=0.4)
    p = cv.pos
    rings = (p[..., 0] > 4.99) & (p[..., 0] < 11.01) & (p[..., 1] < 5.01) & (p[..., 2] > -1.01) & (p[..., 2] < 5.01)
    collar = (p[..., 2] < -4.99) & (p[..., 1] > 11.99) & (p[..., 1] < 15.01)
    collar_steps = vp.form_steps(cv, (p - np.array([8.0, 0.0, -8.0])) * np.array([1, 0, 1]), levels=1, face_weight=0.3)
    ring_steps = vp.form_steps(cv, (p - np.array([8.0, p[..., 1].mean() * 0, 2.0])) * np.array([1, 0, 1]), levels=1, face_weight=0.3)
    return {'shell': np.where(collar, collar_steps, 0),
            'ring': np.where(rings, ring_steps, 0),
            'rubber': np.where(rings, ax, 0)}


# ------------------------------------------------------------------ 灑水器（fandom_GardenSprinkler SR2.jpg）
# SR2：花園邊框上沿著兩條長邊跑一根白色水管，水管上有黑色噴頭（白色環扣）朝花園裡噴。
# 我們的灑水器裝在 9×9 花園的一個角（花園邊框角塊的上面一格），模型座標：y 0＝邊框頂面；
# 朝外＝+z（FACING）和 +x（FACING 往左轉，Direction.getCounterClockWise）；花園在 −x、−z。
# 水管用金屬灰（白色會和白色邊框混在一起），接頭、環扣、收口用白色，噴頭黑色。
# 邊框外側有 5 px 高的擋邊（外側半格，x 8～16 或 z 8～16），水管貼著擋邊內側跑在邊框頂面上：
#   水管 A 沿 −z（x 3～7）、水管 B 沿 −x（z 3～7），各延伸一格到隔壁的邊框上（到 −16）。
#   角落的接頭（x、z 2～8）上面是旋轉噴頭。等級＝噴頭數：Lv1 只有旋轉噴頭，Lv2 加水管 A 上的噴頭，Lv3 再加水管 B 上的。
def sprinkler_pipe(nozzle):
    """水管 A（沿 −z、x 3～7）。nozzle：中間（z −10～−6）裝一個朝 −x 的黑色噴頭。"""
    def seg(z0, z1):
        return [((3, 0, z0, 7, 3, z1), 'gap'), ((4, 3, z0, 6, 4, z1), 'gap')]   # 金屬灰水管：和白色邊框分得開
    els = [((2, 0, -16, 8, 5, -15), 'shell')]          # 尾端的收口
    if nozzle:
        els += seg(-15, -10) + seg(-6, 2)
        els += [((2, 0, -10, 8, 5, -6), 'shell'),       # 環扣
                ((2, 5, -9, 8, 6, -7), 'blue'),
                ((-2, 1, -9, 2, 4, -7), 'rubber')]      # 噴頭，朝花園裡（−x）
    else:
        els += seg(-15, 2)
    return els


def swap_xz(box):
    x0, y0, z0, x1, y1, z1 = box
    return (z0, y0, x0, z1, y1, x1)


def sprinkler(tier):
    els = sprinkler_pipe(tier >= 2) + [(swap_xz(b), k) for b, k in sprinkler_pipe(tier >= 3)]
    els += [
        ((2, 0, 2, 8, 2, 8), 'shell'),                  # 角落接頭
        ((2, 2, 2, 8, 3, 8), 'blue'),
        ((2, 3, 2, 8, 6, 8), 'shell'),
        ((3, 6, 3, 7, 7, 7), 'shell'),
        ((4, 7, 4, 6, 9, 6), 'gap'),                    # 旋轉軸
        ((3, 9, 3, 7, 12, 7), 'rubber'),                # 旋轉噴頭
        ((4, 12, 4, 6, 13, 6), 'shell'),
    ]
    return els


def design_sprinkler(cv, keymap):
    p, n = cv.pos, cv.nrm
    rub = cv.mask & (keymap == 'rubber')
    # 旋轉噴頭朝花園的兩面各兩個噴孔；水管上噴頭的尖端一個噴孔
    head = rub & (p[..., 1] > 9) & (p[..., 1] < 12)
    for x, z in ((4, 3), (5, 3)):
        keymap[head & (n[..., 2] < -0.5) & at(p, x, 10)] = 'hole'
    for z in (4, 5):
        keymap[head & (n[..., 0] < -0.5) & (np.floor(p[..., 2] + 1e-4) == z) & (np.floor(p[..., 1] + 1e-4) == 10)] = 'hole'
    tip_a = rub & (n[..., 0] < -0.5) & (p[..., 0] < -1.99) & (np.floor(p[..., 1] + 1e-4) == 2) & (np.floor(p[..., 2] + 1e-4) == -8)
    tip_b = rub & (n[..., 2] < -0.5) & (p[..., 2] < -1.99) & (np.floor(p[..., 1] + 1e-4) == 2) & (np.floor(p[..., 0] + 1e-4) == -8)
    keymap[tip_a | tip_b] = 'hole'
    return keymap


def steps_sprinkler(cv, keymap):
    ax = vp.form_steps(cv, vp.axis_normals(cv), levels=1, face_weight=0.4)
    return {'shell': ax, 'rubber': ax, 'gap': ax}


# ------------------------------------------------------------------ 花園圓頂（fandom_GardenDefault SR2.jpg）
# SR2：白色圓頂（像頭盔），正面一個凹進去的圓形入口（像史萊姆張大的嘴：米色洞壁，洞底一圈發光的綠色太陽：圓環＋8 道光芒），
# 下緣一圈藍色帶上有深色向上箭頭，頂上一顆藍色圓鈕，左上角一顆黃色小燈。
# 我們的圓頂裝在花園邊框角塊上面一格，正面（+z）朝外。種下的作物由 GardenDomeRenderer 畫成螢光綠剪影，在洞底 LED 的深色中心，
# 「已種／總數」寫在入口上方的白色圓頂正面（墊高前 y 16～19、z 14）。
DOME_LIFT = 5        # 邊框外側擋邊高 5 px，整個圓頂墊高到擋邊上，藍色帶才不會被擋住
DOME_EYE = (8, 10 + DOME_LIFT)   # 圓形入口的圓心（模型單位），GardenDomeRenderer 用同一個位置


def lift(els, dy):
    return [((b[0], b[1] + dy, b[2], b[3], b[4] + dy, b[5]), k) for b, k in els]


def garden_dome():
    return [((2, 0, 2, 14, DOME_LIFT, 14), 'shell')] + lift(garden_dome_body(), DOME_LIFT)   # 墊高的底座


def garden_dome_body():
    els = [
        ((1, 0, 2, 15, 4, 14), 'blue'), ((2, 0, 1, 14, 4, 15), 'blue'),      # 藍色帶（圓角方形）
        ((1, 4, 2, 15, 16, 10), 'shell'), ((2, 4, 1, 14, 16, 2), 'shell'),   # 白色主體（後段）
        ((1, 4, 10, 2, 16, 14), 'shell'), ((14, 4, 10, 15, 16, 14), 'shell'),   # 入口兩側
        ((2, 16, 2, 14, 19, 14), 'shell'),                                   # 圓頂
        ((3, 19, 3, 13, 21, 13), 'shell'),
        ((5, 21, 5, 11, 22, 11), 'shell'),
        ((6, 22, 6, 10, 23, 10), 'blue'),                                    # 頂上的藍色圓鈕
    ]
    els += mouth(DOME_EYE[0], DOME_EYE[1] - DOME_LIFT, 4, 2, 14, 4, 16, 11, 15)   # 正面凹進去的入口，洞底綠色 LED
    els += eyes(DOME_EYE[0], DOME_EYE[1] - DOME_LIFT, 4, 15)                      # 史萊姆雙眼 LED
    return els


def design_dome(cv, keymap):
    p, n = cv.pos, cv.nrm
    cx, cy = DOME_EYE
    keymap = design_mouth(cv, keymap, cx, cy, 4, 11, 15)
    fx, fy = np.floor(p[..., 0] + 1e-4), np.floor(p[..., 1] + 1e-4)
    # 藍色帶正面的深色向上箭頭（x 6～10、y 0～4）
    band = cv.mask & (keymap == 'blue') & (n[..., 2] > 0.5) & (p[..., 1] < DOME_LIFT + 4.01)
    fy = fy - DOME_LIFT
    arrow = ((fy == 3) & (fx >= 7) & (fx <= 8)) | ((fy == 2) & (fx >= 6) & (fx <= 9)) | ((fy <= 1) & (fx >= 7) & (fx <= 8))
    keymap[band & arrow] = 'text'
    return keymap


def steps_dome(cv, keymap):
    sph = vp.form_steps(cv, vp.sphere_normals(cv, (8, 6 + DOME_LIFT, 8)), levels=1, face_weight=0.35)
    return {'shell': sph, 'blue': sph}


# ------------------------------------------------------------------ 晶粉入口（fandom_SR2PlortMarket.jpg 中間那台）
# SR2 市場正中間的賣晶粉口：圓角膠囊（SR2 是粉紅；使用者 2026-12-09：「顏色都跟自動吸晶一樣」→ 白殼＋藍色帶，同收集器），正面一個凹進去、唇邊凸出的圓形入口（米色洞壁、洞底綠色太陽 LED），
# 入口左上右上兩顆會閃的綠色雙眼 LED，底部藍色帶＋深色向上箭頭，頂上收圓。單一方塊，高 24 px（1.5 格），
# 正面 +z。
INTAKE_MOUTH = (8, 13, 3)   # 入口圓心 x、y 與洞半徑（喇叭口 4、唇邊 5）


def plort_intake():
    cx, cy, r = INTAKE_MOUTH
    els = [
        ((2, 0, 3, 14, 6, 13), 'blue'), ((3, 0, 2, 13, 6, 14), 'blue'),       # 底部藍色帶（圓角）
        ((2, 6, 3, 14, 20, 9), 'shell'), ((3, 6, 2, 13, 20, 3), 'shell'),       # 主體後段
        ((2, 6, 9, 3, 20, 13), 'shell'), ((13, 6, 9, 14, 20, 13), 'shell'),     # 入口兩側（圓角）
        ((3, 6, 9, 13, 8, 14), 'shell'), ((3, 18, 9, 13, 20, 14), 'shell'),     # 入口上下
        ((3, 20, 3, 13, 22, 13), 'shell'),                                     # 頂部收圓
        ((4, 22, 4, 12, 23, 12), 'shell'), ((5, 23, 5, 11, 24, 11), 'shell'),
    ]
    els += mouth(cx, cy, r, 3, 13, 8, 18, 10, 14, key='shell')
    els += eyes(cx, cy, r, 14)
    return els


def design_intake(cv, keymap):
    p, n = cv.pos, cv.nrm
    cx, cy, r = INTAKE_MOUTH
    keymap = design_mouth(cv, keymap, cx, cy, r, 10, 14)
    front = cv.mask & (keymap == 'blue') & (n[..., 2] > 0.5) & (np.abs(p[..., 2] - 14) < 1e-3)
    keymap[glyph(front, p, 6, 4, ['.##.', '####', '.##.', '.##.'])] = 'arrow'
    # 藍色帶上緣幾格白色磨損（和收集器一樣）
    side = np.abs(n[..., 1]) < 0.5
    edge = cv.mask & (keymap == 'blue') & side & (np.floor(p[..., 1]) == 5)
    along = np.floor(p[..., 0] + p[..., 2] + 1e-4).astype(int)
    wear = np.random.default_rng(7).random(64) < 0.3
    keymap[edge & wear[along % 64] & ~(front & (p[..., 0] > 4.99) & (p[..., 0] < 11.01))] = 'shell'   # 箭頭上方不磨
    return keymap


def steps_intake(cv, keymap):
    """同收集器：白殼和藍色帶不做漸層（交給遊戲打光）。"""
    return {}


# ------------------------------------------------------------------ 寶藏艙（fandom_TreasurePod1SR2.jpg ＋ wiki 位置截圖）
# SR2 的寶藏艙，做成球體（使用者 2026-12-09：「可以改成球體嗎?」）：半徑 7 px 的球（y 2～16，球心 y 9），坐在一個小小的
# 灰色底座上；中段一圈彩虹殼（橘粉→粉紅→桃紫→紫→藍的斜條紋），彩虹殼上一條深色蓋子接縫、正面中間往上凸一段，上下兩段
# 淺灰藍外殼（上段左前一點高光），正面下方一個深色扣環中間一條藍燈。正面 +z（打開後方塊就移除，所以只有關著的樣子）。
POD_C, POD_R = (8, 8, 8), 7     # 球心（x, y, z）與半徑（使用者：底座少一層 → 底座 1 px，球往下移 1）
POD_RAINBOW = (POD_C[1] - 4, POD_C[1] + 5)   # 彩虹殼的 y 範圍


def hdisc(cx, cz, r, y0, y1, key):
    """水平的圓盤（XZ 平面上半徑 r，y0..y1）：沿 x 一欄一個元素，相同寬度的相鄰欄合併。"""
    cols, els, xs = chords(cx, r), [], sorted(chords(cx, r))
    i = 0
    while i < len(xs):
        h, j = cols[xs[i]], i + 1
        while j < len(xs) and cols[xs[j]] == h:
            j += 1
        els.append(((xs[i], y0, cz - h, xs[j - 1] + 1, y1, cz + h), key))
        i = j
    return els


def pod_layers():
    """球一層一層（1 px 高），相同半徑的相鄰層合併：[(y0, y1, r)]。"""
    cx, cy, cz = POD_C
    out = []
    for y in range(cy - POD_R, cy + POD_R):
        r = int(round(np.sqrt(max(POD_R ** 2 - (y + 0.5 - cy) ** 2, 0.0)) + 0.2))
        r = max(r, 2)
        if out and out[-1][2] == r and not (out[-1][1] in POD_RAINBOW):
            out[-1] = (out[-1][0], y + 1, r)
        else:
            out.append((y, y + 1, r))
    return out


def treasure_pod():
    cx, cy, cz = POD_C
    els = hdisc(cx, cz, 3, 0, cy - POD_R, 'podbase')         # 底座（1 px）
    for y0, y1, r in pod_layers():
        key = 'rb0' if POD_RAINBOW[0] <= y0 < POD_RAINBOW[1] else 'podshell'
        els += hdisc(cx, cz, r, y0, y1, key)
    # 正面扣環：貼在 y 3..6 那幾層的正面
    ly = cy - 7                                              # 扣環底（球的最底層）
    zf = max(e[0][5] for e in els if e[0][1] < ly + 3 and e[0][4] > ly + 1 and e[0][0] <= 8 < e[0][3])   # 扣環涵蓋的層裡最前面那層
    els += [((5, ly, zf, 11, ly + 3, zf + 1), 'latch'), ((7, ly + 1, zf + 1, 9, ly + 2, zf + 2), 'cyan')]   # 扣環＋中間一小格燈
    return els


def design_pod(cv, keymap):
    p, n = cv.pos, cv.nrm
    cx, cy, cz = POD_C
    band = cv.mask & (keymap == 'rb0')
    side = np.abs(n[..., 1]) < 0.5
    # 彩虹斜條紋：繞球一圈的位置（弧長，周長約 44 px），越往上越往右偏（同 SR2 圖示），條紋 3 px 寬、每兩列右移 1 px；
    # 正面從左到右是橘粉→粉紅→桃紫→紫→藍
    ang = np.arctan2(p[..., 0] - cx, p[..., 2] - cz)         # 正面 (+z) 是 0，往 +x（看正面的右邊）增加
    # 使用者 2026-12-09：「不同面要有連接性」：條紋與接縫只看 texel 在球上的位置（方位角＋它自己那一列），
    # 所以側面、層與層之間朝上／朝下的台階都畫同一套，跨面接得起來
    col = np.floor(ang / (2 * np.pi) * 44.0 + 7.5 + 1e-4)
    fy = np.floor(p[..., 1] - 0.5 * n[..., 1] + 1e-4)       # 朝上的面屬於下面那一列、朝下的面屬於上面那一列
    idx = (np.floor((col - np.floor((fy - POD_RAINBOW[0]) / 2)) / 3.0).astype(int)) % 5
    for k in range(5):
        keymap[band & (idx == k)] = f'rb{k}'
    # 蓋子接縫：球心那一列一圈，正面中間（弧長 ±3 px 內）往上凸兩列
    rb = cv.mask & np.isin(keymap, ['rb0', 'rb1', 'rb2', 'rb3', 'rb4'])
    a = np.abs(ang) * POD_R
    keymap[rb & (a >= 4.0) & (fy == cy)] = 'seam'
    keymap[rb & (a >= 3.0) & (a < 4.0) & (fy == cy + 1)] = 'seam'
    keymap[rb & (a < 3.0) & (fy == cy + 2)] = 'seam'
    # 上段外殼左前一點高光
    hi = cv.mask & (keymap == 'podshell') & (fy == cy + 5) & (ang < -0.35) & (ang > -0.95)
    keymap[hi] = 'hi'
    return keymap


def steps_pod(cv, keymap):
    body = vp.form_steps(cv, vp.sphere_normals(cv, POD_C), levels=1, face_weight=0.4)
    out = {'podshell': body}   # 彩虹條紋不加明暗（不然條紋會糊成色塊）
    out['podbase'] = vp.form_steps(cv, vp.axis_normals(cv), levels=1, face_weight=0.4)
    return out


# ------------------------------------------------------------------ 倉庫（fandom_SR2SiloTier1.jpg、fandom_SR2SiloTier4.jpg）
# 使用者 2026-12-10：蓋法改成 SR2 塔式＋側邊面板。2 格高：白色圓底座＋四支白色支腳（中間深色核心）、白色環、深藍色圓頂
# 儲存槽（白色細環線），頂上白色小蓋＋一根亮綠燈的天線。每個出口是貼在槽身側面的白色面板：深色螢幕上直排 3 個格子按鈕
# （SiloRenderer 畫物品與數量、選中的格子外框亮綠），下方一個深色吸入口＋綠色 LED（會一閃一閃）。每升級一次多一片面板，
# 槽身也長高一節。模型框架 = facing=north：出口 0 在 −z，之後順時針（+x、+z、−x）。下半格的模型畫整座倉庫（y 到 32），
# 上半格只有碰撞箱。SiloBlock／SiloRenderer 的面板、按鈕座標要和這裡一致。
SILO_TOP = {1: 16, 2: 19, 3: 22, 4: 25}   # 圓頂開始收的那層（圓頂 5 層＋白蓋 1 層＋天線燈，最高 T+7 ≤ 32）
SILO_DIRS = [(0, -1), (1, 0), (0, 1), (-1, 0)]   # 出口 0..3 的朝外方向（北、東、南、西）


def rot_box(box, k):
    """把北面（−z）座標的盒子繞方塊中心順時針轉 k 次 90°（北→東→南→西）。"""
    x0, y0, z0, x1, y1, z1 = box
    for _ in range(k):
        # (dx, dz) → (−dz, dx)
        x0, z0, x1, z1 = 16 - z1, x0, 16 - z0, x1
    return (x0, y0, z0, x1, y1, z1)


def silo_panel(k):
    """出口面板（北面座標，轉 k 次）：白框 x 3..13、y 2..18、z 0..3（圓角），綠色 LED 在吸入口右邊（從前面看是左邊）。"""
    parts = [((4, 2, 0, 12, 18, 3), 'spanel'), ((3, 3, 0, 4, 17, 3), 'shell'), ((12, 3, 0, 13, 17, 3), 'shell'),
             ((9, 2, -1, 11, 4, 0), 'eye')]
    return [(rot_box(b, k), key) for b, key in parts]


def silo(ports):
    T = SILO_TOP[ports]
    els = hdisc(8, 8, 7, 0, 2, 'shell')                       # 白色圓底座
    # 使用者 2026-12-10：「底部不用收縮」：底下不做細支腳，白色槽座和槽身一樣寬（design 畫一圈金屬環線）
    els += hdisc(8, 8, 6, 2, 8, 'shell')                      # 白色槽座
    els += hdisc(8, 8, 7, 8, 10, 'shell')                     # 白色環
    els += hdisc(8, 8, 6, 10, T, 'tank')                      # 槽身
    for i, r in enumerate((6, 5, 5, 4, 3)):                   # 圓頂
        els += hdisc(8, 8, r, T + i, T + i + 1, 'tank')
    els += hdisc(8, 8, 2, T + 5, T + 6, 'shell')              # 頂上白蓋
    els += [((11, T + 3, 11, 12, T + 6, 12), 'rubber'),       # 天線
            ((11, T + 6, 11, 13, T + 7, 13), 'eye')]          # 天線頂的綠燈
    for k in range(ports):
        els += silo_panel(k)
    return els


def to_north(cv, n):
    """每個 texel 轉回北面座標（u = 面板上由左到右的 x，北面看過去），回傳 (u, 是哪個出口)。"""
    p = cv.pos
    u = np.full(p.shape[:2], -99.0)
    port = np.full(p.shape[:2], -1)
    for k, (dx, dz) in enumerate(SILO_DIRS):
        m = (np.abs(n[..., 0] - dx) < 0.5) & (np.abs(n[..., 2] - dz) < 0.5)
        x, z = p[..., 0] - 8, p[..., 2] - 8
        for _ in range(k):   # 逆時針轉回去：(dx, dz) → (dz, −dx)
            x, z = z, -x
        u = np.where(m, x + 8, u)
        port = np.where(m, k, port)
    return u, port


def design_silo_factory(ports):
    T = SILO_TOP[ports]

    def design(cv, keymap):
        p, n = cv.pos, cv.nrm
        fy = np.floor(p[..., 1] + 1e-4)
        u, port = to_north(cv, n)
        fu = np.floor(u + 1e-4)
        front = cv.mask & (keymap == 'spanel') & (port >= 0)
        # 只畫朝外那一面（面板正面在離中心 8 px 的地方）
        out = front & ((np.abs(p[..., 0] - 8) > 7.9) | (np.abs(p[..., 2] - 8) > 7.9))
        keymap[out & (fu >= 4) & (fu < 12) & (fy >= 5) & (fy < 17)] = 'hole'     # 深色螢幕
        for r in (6, 10, 14):                                                     # 三個格子按鈕（由下到上：格子 3、2、1）
            keymap[out & (fu >= 5) & (fu < 11) & (fy >= r) & (fy < r + 3)] = 'frame'
        keymap[out & (fu >= 5) & (fu < 9) & (fy >= 2) & (fy < 4)] = 'hole'        # 吸入口
        keymap[out & ((fu == 4) | (fu == 11)) & (fy == 17)] = 'gap'               # 兩顆鉚釘
        # 白色槽座中間一圈金屬環線
        base = cv.mask & (keymap == 'shell') & (np.abs(n[..., 1]) < 0.5) & (fy == 5) & (port < 0)
        keymap[base & (np.hypot(p[..., 0] - 8, p[..., 2] - 8) < 6.6)] = 'gap'
        # 槽身的白色細環線，每 4 列一條
        tank = cv.mask & (keymap == 'tank') & (np.abs(n[..., 1]) < 0.5)
        for y in range(11, T - 1, 4):
            keymap[tank & (fy == y)] = 'shell'
        return keymap
    return design


def steps_silo_factory(ports):
    T = SILO_TOP[ports]

    def steps(cv, keymap):
        return {'tank': vp.form_steps(cv, vp.sphere_normals(cv, (8, T - 4, 8)), levels=1, face_weight=0.4),
                'shell': vp.form_steps(cv, vp.axis_normals(cv), levels=1, face_weight=0.4)}
    return steps


# ------------------------------------------------------------------ 採收機（花園角落；SR2 沒有這台，照牧場設施同一家族設計）
# 白殼＋藍色底帶（同收集器／晶粉入口），朝花園那面（模型 +z）是「史萊姆嘴」吸入口＋一閃一閃的綠色雙眼，
# 朝外那面（模型 −z）是米色螢幕卡片（DynamicZoneDeviceRenderer 畫作物圖示和數量），頂上一顆綠色嫩芽燈。
# 方塊狀態把模型 +z 轉向花園（y = 北 0／東 90／南 180／西 270，facing 是朝外的方向）。
HARV_MOUTH = (8, 10, 3)   # 使用者 2026-12-10：吸入口再高一格


def harvester():
    cx, cy, r = HARV_MOUTH
    els = [((2, 0, 3, 14, 4, 13), 'blue'), ((3, 0, 2, 13, 4, 14), 'blue'),          # 藍色底帶（和花園欄桿同高）
           ((2, 4, 3, 14, 14, 9), 'shell'), ((3, 4, 2, 13, 14, 3), 'shell'),         # 機身後半＋背面（螢幕）
           ((2, 4, 9, 3, 14, 13), 'shell'), ((13, 4, 9, 14, 14, 13), 'shell'),       # 吸入口兩側
           ((3, 4, 9, 13, 6, 14), 'shell'),                                          # 吸入口下面
           ((3, 14, 3, 13, 16, 13), 'shell'), ((4, 16, 4, 12, 17, 12), 'shell'),     # 圓頂
           ((7, 17, 7, 9, 18, 9), 'rubber'), ((6, 18, 7, 10, 19, 9), 'petal')]       # 嫩芽燈
    els += mouth(cx, cy, r, 3, 13, 6, 14, 10, 14, key='shell') + eyes(cx, cy, r, 14)
    return els


def design_harvester(cv, keymap):
    p, n = cv.pos, cv.nrm
    keymap = design_mouth(cv, keymap, *HARV_MOUTH, 10, 14)
    fx, fy = np.floor(p[..., 0] + 1e-4), np.floor(p[..., 1] + 1e-4)
    back = cv.mask & (keymap == 'shell') & (n[..., 2] < -0.5) & (np.abs(p[..., 2] - 2) < 1e-3)
    # 使用者 2026-12-10：「要有地方可以顯示收到的作物與數量」：朝外那面是深色螢幕（x 3..12、y 4..13），
    # 上面 2×2 個米色格子（x 4..6 / 9..11、y 10..12 / 5..7），像物品欄一樣，DynamicZoneDeviceRenderer
    # 在每格畫一種收到的作物圖示＋數量（格子中心 x 5.5 / 10.5、y 11.5 / 6.5 px）
    # 使用者：「後面顯示的看起來很突兀 把它變圓一點」：螢幕四角各削 2 格（圓角）、格子外角也削圓，
    # 螢幕外圍一圈淺金屬邊（gap）把深色螢幕和白殼接起來
    sx, sy = fx - 7.5, fy - 8.5                     # 螢幕中心
    ring = back & (np.abs(sx) <= 4.5) & (np.abs(sy) <= 4.5) & (np.abs(sx) + np.abs(sy) <= 8.0)
    keymap[ring] = 'gap'
    screen = back & (np.abs(sx) <= 4.5) & (np.abs(sy) <= 4.5) & (np.abs(sx) + np.abs(sy) <= 7.0)         & ~((np.abs(sx) == 4.5) & (np.abs(sy) >= 3.5)) & ~((np.abs(sy) == 4.5) & (np.abs(sx) >= 3.5))
    keymap[screen] = 'frame'
    for x0 in (4, 9):
        for y0 in (5, 10):
            cell = back & (fx >= x0) & (fx <= x0 + 2) & (fy >= y0) & (fy <= y0 + 2)
            ox, oy = (x0 if x0 == 4 else x0 + 2), (y0 if y0 == 5 else y0 + 2)   # 格子朝外的那個角
            keymap[cell & ~((fx == ox) & (fy == oy))] = 'card'
    # 藍色底帶頂上一列白色磨損（同晶粉入口），螢幕正下方除外
    band = cv.mask & (keymap == 'blue') & (np.abs(n[..., 1]) < 0.5) & (fy == 3)
    keymap[band & ~((fx >= 5) & (fx <= 10))] = 'shell'
    return keymap


def steps_harvester(cv, keymap):
    return {'shell': vp.form_steps(cv, vp.axis_normals(cv), levels=1, face_weight=0.4)}


# ------------------------------------------------------------------ 稻草人（fandom_GardenScareslime SR2.jpg）
# SR2 的 Scareslime：白色角座上一根黑色彈簧，頂著一顆黑色圓球（像 Tarr），正面白色兇眼＋鋸齒大笑嘴，頭頂一根歪歪的小梗。
# 正面 +z（facing，朝花園外）。球心 (8, 18, 8)、半徑 6。
SCARE_C, SCARE_R = (8, 18, 8), 6


def sphere(c, R, key, y0=None, y1=None):
    cx, cy, cz = c
    els, prev = [], None
    for y in range(cy - R if y0 is None else y0, cy + R if y1 is None else y1):
        r = max(1, int(round(np.sqrt(max(R ** 2 - (y + 0.5 - cy) ** 2, 0.0)) + 0.2)))
        if prev and prev[2] == r:
            prev = (prev[0], y + 1, r)
            continue
        if prev:
            els += hdisc(cx, cz, prev[2], prev[0], prev[1], key)
        prev = (y, y + 1, r)
    if prev:
        els += hdisc(cx, cz, prev[2], prev[0], prev[1], key)
    return els


# 使用者 2026-12-10：「眼睛都小點 嘴巴大點 然後形狀可以不用侷限一層一層疊可以斜著做 像我做巨蛋那樣」
# 球頭改成「斜板殼」：每片是 w×h、厚 t 的板，先繞 x 傾斜 θ、再繞 y 轉 φ（26.3 的 x/y/z 三軸旋轉，origin＝球心），
# 外面貼在半徑 R 的切平面上。赤道 8 片（φ＝0、45…），上下各 8 片傾斜 45°、錯開半片（φ＝22.5、67.5…），頂底各一片小蓋。
# 臉直接畫在各片自己的 texel 格線上（不是投影），像素才會方正：嘴橫跨赤道正面 3 片＋兩側嘴角，眼睛在上排正面兩片。
SCARE_PANELS = {}   # 元素 index → (環, φ)


def scare_panel(phi, theta, w, h, t, ring, key='tarr'):
    cx, cy, cz = SCARE_C
    box = (cx - w / 2, cy - h / 2, cz + SCARE_R - t, cx + w / 2, cy + h / 2, cz + SCARE_R)
    phi = (phi + 180) % 360 - 180
    rot = {'x': -theta, 'y': phi, 'z': 0, 'origin': [cx, cy, cz]}
    return box, key, rot, (ring, phi)


def scarecrow():
    els = hdisc(8, 8, 4, 0, 1, 'shell') + hdisc(8, 8, 3, 1, 2, 'shell')     # 白色角座
    for y in range(2, 12):                                                   # 彈簧：每兩列一圈
        els += hdisc(8, 8, 2 if y % 2 == 0 else 1, y, y + 1, 'coil')
    cx, cy, cz = SCARE_C
    els += [((cx - 3, cy - 4, cz - 3, cx + 3, cy + 4, cz + 3), 'tarr')]     # 內芯（擋住板縫後面）
    # 五圈，每圈 8 片都對齊 φ＝0、45、90…（像巨蛋的正向＋斜向板）：赤道 ±18°、±36°、±61°，再加頂底蓋
    panels = [scare_panel(k * 45, 0, 5, 4, 3, 'E') for k in range(8)]
    for th, w, h, ring in ((36, 4, 4, 'U'), (-36, 4, 4, 'L'), (61, 3, 3, 'U2'), (-61, 3, 3, 'L2')):
        panels += [scare_panel(k * 45, th, w, h, 3, ring) for k in range(8)]
    panels += [scare_panel(22.5, 90, 4, 4, 2, 'T'), scare_panel(22.5, -90, 4, 4, 2, 'B')]
    for box, key, rot, tag in panels:
        SCARE_PANELS[len(els)] = tag
        els.append((box, key, rot))
    top = cy + SCARE_R
    els += [((8, top, 8, 9, top + 2, 9), 'coil'), ((9, top + 2, 8, 10, top + 3, 9), 'coil')]  # 頭頂小梗
    return els


# 臉（每片 5×5，列由上到下；字元：# 白、R 紅鈕扣、x 鈕扣縫、h 反光）
# 使用者 2026-12-10：「可以用 minecraft texture crafter 的 space brush」——臉改用工法 H 的螢幕空間筆刷：
# 從正前方的虛擬相機（只塗面向相機、沒被擋住的 texel），在螢幕平面上畫形狀，筆觸直接跨過斜板之間的接縫。
# 螢幕座標：原點＝球心，x 往右（看的人的右邊＝模型 +x）、y 往上，單位＝模型 px。
# 正面看的 13×13 像素臉（一格＝螢幕上 1 px，第 6 欄／第 6 列＝球心），用相機投影到看得到的斜板上（工法 H 的 project_image 作法）。
# # 白（兇眼／牙）、R 紅鈕扣、x 鈕扣縫線孔
SCARE_FACE = [
    '.............',
    '.............',
    '........RRR..',   # 右眼：紅色鈕扣
    '..##....RxR..',   # 左眼：小的白色兇眼（外側高、內側往下壓）
    '..###...RRR..',
    '.............',
    '.#.........#.',   # 嘴角往上翹
    '.##.#.#.#.##.',   # 上排鋸齒牙
    '..#########..',
    '...#.#.#.#...',   # 下排鋸齒牙
    '.............',
    '.............',
    '.............',
]


def scare_face_key(sx, sy):
    col = np.floor(sx + 6.5).astype(int)
    row = np.floor(6.5 - sy).astype(int)
    key = np.full(sx.shape, '', dtype=object)
    ok = (col >= 0) & (col < 13) & (row >= 0) & (row < 13)
    for i in np.flatnonzero(ok):
        key[i] = {'#': 'teeth', 'R': 'button', 'x': 'seam'}.get(SCARE_FACE[row[i]][col[i]], '')
    return key


def design_scarecrow(cv, keymap):
    body = keymap == 'tarr'
    ys, xs = cv._visible_from((0, 0, 1), where=body)
    sxy = cv._screen(ys, xs, (0, 0, 1), SCARE_C)
    k = scare_face_key(sxy[:, 0], sxy[:, 1])
    sel = k != ''
    keymap[ys[sel], xs[sel]] = k[sel]
    # 左上一點反光：從左上方的相機刷一小塊
    eye_dir = (-0.6, 0.9, 0.7)
    ys, xs = cv._visible_from(eye_dir, where=keymap == 'tarr')
    sxy = cv._screen(ys, xs, eye_dir, SCARE_C)
    hit = np.hypot(sxy[:, 0] - 0.0, sxy[:, 1] - 3.4) <= 1.1
    keymap[ys[hit], xs[hit]] = 'hi'
    return keymap


def steps_scarecrow(cv, keymap):
    return {'tarr': vp.form_steps(cv, vp.sphere_normals(cv, SCARE_C), levels=1, face_weight=0.4),
            'shell': vp.form_steps(cv, vp.axis_normals(cv), levels=1, face_weight=0.4)}


# ------------------------------------------------------------------ 焚化爐（fandom_SR2 Incinerator *.jpg）
# 使用者 2026-12-10：保留 3 格高。方塊模型最高 2 格，所以拆成上下兩個獨立模型（NeoForge standalone model），
# 由 IncineratorRenderer 疊起來畫：incinerator_lower（0～2 格）、incinerator_upper（畫在 +2 格，0～19 px）。
# 下段：底盤、四隻斜放的腳（藍色靴子＋往內傾的白色鰭，用旋轉板做）、中間黑芯帶發光斜紋、白色領圈＋藍帶、燈管下段。
# 上段：燈管上段、白色帽圈＋藍帶、深色圓蓋。燈管周圍的橘色光暈和火舌仍由 renderer 動態畫。
# 使用者 2026-12-10：「感覺小台太多了? 底座連接怪怪的」→ 整支放大（燈管 14 px、帽子 20 px 寬，總高約 3.4 格），
# 每隻腳改成一整塊：藍色腳掌貼地，白色鰭從腳掌上直接往上、往內斜到領圈底下（不再是飄在外面的方塊）。
# 使用者 2026-12-10：「可以突出來一點現在上方太大個」→ 腳往外伸（腳掌到徑向 16、鰭傾斜 20°），
# 上半部縮小（燈管 12 px、帽子 16 px 寬）。
INC_TUBE_R = 6


def incinerator_lower():
    els = hdisc(8, 8, 6, 0, 18, 'core')                                       # 黑芯（直接站在灰燼地上）
    for k in range(4):
        phi = (45 + 90 * k + 180) % 360 - 180
        # 使用者：「底座連接腳要粗一點吧? 還有不要懸空」：腳掌 8 寬、鰭 6 寬 5 厚；
        # 鰭繞球心傾斜時外側底角會被抬高，所以鰭從 y −5 開始（埋進地面），整隻腳貼地
        els.append(((4, 0, 15, 12, 5, 24), 'blue', {'x': 0, 'y': phi, 'z': 0, 'origin': [8, 0, 8]}))       # 腳掌（徑向 7～16）
        els.append(((5, -5, 15, 11, 18, 20), 'shell', {'x': -20, 'y': phi, 'z': 0, 'origin': [8, 0, 8]}))  # 鰭：從地面斜到領圈下
    els += hdisc(8, 8, 8, 17, 19, 'shell') + hdisc(8, 8, 8, 19, 20, 'blue') + hdisc(8, 8, 7, 20, 21, 'shell')   # 領圈＋藍帶
    els += hdisc(8, 8, INC_TUBE_R, 21, 32, 'flame')                           # 燈管下段
    return els


def incinerator_upper():
    els = hdisc(8, 8, INC_TUBE_R, 0, 12, 'flame')                             # 燈管上段（世界 2.0～2.75 格）
    els += hdisc(8, 8, 7, 12, 13, 'shell')                                    # 帽子往外翻的下緣
    els += hdisc(8, 8, 8, 13, 14, 'shell') + hdisc(8, 8, 8, 14, 15, 'blue') + hdisc(8, 8, 8, 15, 17, 'shell')
    els += hdisc(8, 8, 7, 17, 18, 'shell')
    els += hdisc(8, 8, 5, 18, 20, 'dome') + hdisc(8, 8, 4, 20, 21, 'dome') + hdisc(8, 8, 2, 21, 22, 'dome')
    return els


def design_incinerator(cv, keymap):
    p, n = cv.pos, cv.nrm
    core = cv.mask & (keymap == 'core') & (np.abs(n[..., 1]) < 0.5)
    ang = np.arctan2(p[..., 2] - 8, p[..., 0] - 8)
    u = np.floor((ang + np.pi) / (2 * np.pi) * 24)
    fy = np.floor(p[..., 1] - n[..., 1] * 0.01)
    keymap[core & (((u + fy) % 4) < 2)] = 'stripe'                            # 斜紋（2 px 寬）
    return keymap


def steps_incinerator(cv, keymap):
    return {'shell': vp.form_steps(cv, vp.axis_normals(cv), levels=1, face_weight=0.4),
            'dome': vp.form_steps(cv, vp.sphere_normals(cv, (8, 18, 8)), levels=1, face_weight=0.4)}


# ------------------------------------------------------------------ 精煉廠（fandom_Refinery SR2.jpg）
# 3×3×3 多方塊成形後：中層正中間的方塊畫 refinery_formed_body（球＋底座＋艙門），頂層正中間畫 refinery_formed_chimneys。
# 兩個模型都能用整個 −16～32（3×3×3），正面 +z（終端機那面）。桶身是矮胖的階梯圓柱（REF_C 只當反光投影的中心）。
# slab_sphere 是第一版圓球用的，現在沒用到，留著給之後的球形設施。
REF_C, REF_R = (8, 10, 8), 18


def slab_sphere(c, R, key, t=4):
    """斜板拼成的球：赤道與 ±22.5°、±45° 各 16 片，±67.5° 8 片，頂底各一片。"""
    cx, cy, cz = c
    els = []
    def panel(phi, theta, w, h):
        phi = (phi + 180) % 360 - 180
        box = (cx - w / 2, cy - h / 2, cz + R - t, cx + w / 2, cy + h / 2, cz + R)
        els.append((box, key, {'x': -theta, 'y': phi, 'z': 0, 'origin': [cx, cy, cz]}))
    for th, n, w in ((0, 16, 8), (22.5, 16, 8), (-22.5, 16, 8), (45, 16, 6), (-45, 16, 6), (67.5, 8, 8), (-67.5, 8, 8)):
        for k in range(n):
            panel(k * 360 / n + (0 if n == 16 else 22.5), th, w, 8)
    panel(0, 90, 8, 8), panel(45, 90, 8, 8), panel(0, -90, 8, 8)
    els.append(((cx - 10, cy - 10, cz - 10, cx + 10, cy + 10, cz + 10), key))   # 內芯（擋住板縫後面）
    return els


def refinery_body():
    # 使用者 2026-12-10：「連蓋他有點太圓了 然後腳座怪怪的」→ 改成矮胖的階梯桶身（寬 38、高 30），
    # 直壁＋突出的帶圈＋平一點的蓋子；腳改成細支架，從深藍底座外緣斜著往內撐住桶底
    els = hdisc(8, 8, 21, -16, -14, 'navy') + hdisc(8, 8, 19, -14, -13, 'navy')            # 深藍底座（兩階）
    # 四根細支架（4×4）：旋轉中心放在各自的腳底（徑向 21），先往內傾 22.5° 再轉向中心，
    # 這樣元素座標不會超出 −16～32（中心放 (8, y, 8) 的話未旋轉的 y 會到 −23，遊戲拒絕載入）
    for sx, sz, phi in ((1, 1, 45), (1, -1, 135), (-1, 1, -45), (-1, -1, -135)):
        ox, oz = 8 + 15 * sx, 8 + 15 * sz
        els.append(((ox - 2, -15, oz - 2, ox + 2, -1, oz + 2), 'rdark', {'x': -22.5, 'y': phi, 'z': 0, 'origin': [ox, -14, oz]}))
    els += hdisc(8, 8, 8, -8, -6, 'rdark')                                                 # 桶底中心
    els += (hdisc(8, 8, 11, -6, -4, 'rshell') + hdisc(8, 8, 14, -4, -2, 'rshell')         # 下半碗
            + hdisc(8, 8, 16, -2, 1, 'rshell') + hdisc(8, 8, 17, 1, 4, 'rshell'))
    els += hdisc(8, 8, 18, 4, 13, 'rshell')                                                # 直壁
    els += hdisc(8, 8, 19, 13, 15, 'rband')                                                # 突出的帶圈（分開蓋子）
    els += (hdisc(8, 8, 17, 15, 18, 'rshell') + hdisc(8, 8, 15, 18, 20, 'rshell')         # 蓋子，往上收成平頂
            + hdisc(8, 8, 12, 20, 22, 'rshell') + hdisc(8, 8, 8, 22, 23, 'rshell'))
    # 正面艙門：圓角方塊貼在直壁前面（前面 z 28）
    els += [((2, -2, 20, 14, 12, 28), 'hatch'), ((1, 0, 20, 15, 10, 27), 'hatch'), ((3, -3, 20, 13, 13, 27), 'hatch')]
    return els


def refinery_chimneys():
    """頂層正中間的方塊（本地 y 0＝頂層底部＝桶身 y 16）：三支煙囪，中間直立，左右往外斜 35°。"""
    els = []
    for tilt in (0, 35, -35):
        rot = {'x': 0, 'y': 0, 'z': tilt, 'origin': [8, -2, 8]}
        part = hdisc(8, 8, 3, 0, 13, 'rshell') + hdisc(8, 8, 3, 13, 15, 'lime') + hdisc(8, 8, 4, 15, 18, 'rdark')
        els += [(b, k, rot) for b, k in part]
    return els


def design_refinery(cv, keymap):
    p, n = cv.pos, cv.nrm
    cx, cy, cz = REF_C
    fy = np.floor(p[..., 1] - n[..., 1] * 0.01 + 1e-4)
    fx = np.floor(p[..., 0] - n[..., 0] * 0.01 + 1e-4)
    shell = cv.mask & (keymap == 'rshell')
    # 蓋子左上一塊反光（從正面相機投影到蓋子上）
    ys, xs = cv._visible_from((0, 0, 1), where=shell & (fy >= 15))
    sxy = cv._screen(ys, xs, (0, 0, 1), REF_C)
    hit = (np.hypot((sxy[:, 0] + 9.0) / 1.6, sxy[:, 1] - 7.5) <= 1.3) | (np.hypot(sxy[:, 0] + 4.5, sxy[:, 1] - 10.5) <= 0.8)
    keymap[ys[hit], xs[hit]] = 'hi'
    # 艙門正面：中間綠色光圈（深色孔＋中心綠點），上方兩角綠燈，頂端一條藍色弧
    front = cv.mask & (keymap == 'hatch') & (n[..., 2] > 0.5)
    d = np.hypot(fx + 0.5 - 8, fy + 0.5 - 3)
    keymap[front & (d <= 4.3)] = 'lime'
    keymap[front & (d <= 2.9)] = 'hole'
    keymap[front & (d <= 1.2)] = 'lime'
    keymap[front & (fy == 9) & ((fx == 3) | (fx == 12))] = 'lime'
    keymap[front & (fy == 12) & (fx >= 5) & (fx <= 10)] = 'blue'
    return keymap


def steps_refinery(cv, keymap):
    return {'rshell': vp.form_steps(cv, vp.axis_normals(cv), levels=1, face_weight=0.4),
            'rdark': vp.form_steps(cv, vp.axis_normals(cv), levels=1, face_weight=0.4),
            'navy': vp.form_steps(cv, vp.axis_normals(cv), levels=1, face_weight=0.4)}


TOWERS = {
    'garden_dome': (garden_dome, design_dome, steps_dome, 341),
    'treasure_pod': (treasure_pod, design_pod, steps_pod, 361),
    'harvester': (harvester, design_harvester, steps_harvester, 381),
    'scarecrow': (scarecrow, design_scarecrow, steps_scarecrow, 391),
    'incinerator_lower': (incinerator_lower, design_incinerator, steps_incinerator, 401),
    'refinery_formed_body': (refinery_body, design_refinery, steps_refinery, 411),
    'refinery_formed_chimneys': (refinery_chimneys, design_refinery, steps_refinery, 412),
    'incinerator_upper': (incinerator_upper, design_incinerator, steps_incinerator, 402),
    'silo_p1': (lambda: silo(1), design_silo_factory(1), steps_silo_factory(1), 371),
    'silo_p2': (lambda: silo(2), design_silo_factory(2), steps_silo_factory(2), 371),
    'silo_p3': (lambda: silo(3), design_silo_factory(3), steps_silo_factory(3), 371),
    'silo_p4': (lambda: silo(4), design_silo_factory(4), steps_silo_factory(4), 371),
    'plort_intake': (plort_intake, design_intake, steps_intake, 351),
    'sprinkler': (lambda: sprinkler(1), design_sprinkler, steps_sprinkler, 331),
    'sprinkler_lv2': (lambda: sprinkler(2), design_sprinkler, steps_sprinkler, 331),
    'sprinkler_lv3': (lambda: sprinkler(3), design_sprinkler, steps_sprinkler, 331),
    'plort_collector_tower': (lambda: collector(1), design_collector_factory, steps_collector, 301),
    'plort_collector_tower_lv2': (lambda: collector(2), design_collector_factory, steps_collector, 301),
    'plort_collector_tower_lv3': (lambda: collector(3), design_collector_factory, steps_collector, 301),
    'plort_collector_twin_tower': (lambda: collector_twin(1), design_twin, steps_twin, 301),
    'plort_collector_twin_tower_lv2': (lambda: collector_twin(2), design_twin, steps_twin, 301),
    'plort_collector_twin_tower_lv3': (lambda: collector_twin(3), design_twin, steps_twin, 301),
    'slime_music_box_tower': (lambda: music_box(1), design_music, steps_music, 321),
    'slime_music_box_tower_lv2': (lambda: music_box(2), design_music, steps_music, 321),
    'slime_music_box_tower_lv3': (lambda: music_box(3), design_music, steps_music, 321),
    'auto_feeder_tower': (lambda: feeder(1), design_feeder_factory(1), steps_feeder, 311),
    'auto_feeder_tower_lv2': (lambda: feeder(2), design_feeder_factory(2), steps_feeder, 311),
    'auto_feeder_tower_lv3': (lambda: feeder(3), design_feeder_factory(3), steps_feeder, 311),
}

DISPLAY_TOWER = {   # 塔高 −16～22、寬 x −9～25；物品欄縮小，中心 y≈3
    'gui': {'rotation': [30, 225, 0], 'translation': [0, 1.5, 0], 'scale': [0.3, 0.3, 0.3]},
    'ground': {'translation': [0, 3, 0], 'scale': [0.17, 0.17, 0.17]},
    'fixed': {'translation': [0, 1.5, 0], 'scale': [0.38, 0.38, 0.38]},
    'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.22, 0.22, 0.22]},
    'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 1.5, 0], 'scale': [0.25, 0.25, 0.25]},
    'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, 1.5, 0], 'scale': [0.25, 0.25, 0.25]},
}


def display_for(center_px, rot_scale):
    """物品顯示：把模型內容的中心（模型單位）移回畫面中心。ItemTransform 是 translate → rotate(XYZ) → scale。"""
    out = {}
    o = np.array(center_px, dtype=float) - 8.0
    for k, (rot, sc) in rot_scale.items():
        rx, ry, rz = np.radians(rot)
        Rx = np.array([[1, 0, 0], [0, np.cos(rx), -np.sin(rx)], [0, np.sin(rx), np.cos(rx)]])
        Ry = np.array([[np.cos(ry), 0, np.sin(ry)], [0, 1, 0], [-np.sin(ry), 0, np.cos(ry)]])
        Rz = np.array([[np.cos(rz), -np.sin(rz), 0], [np.sin(rz), np.cos(rz), 0], [0, 0, 1]])
        v = Rx @ Ry @ Rz @ (o * sc)
        out[k] = {'rotation': list(rot), 'translation': [round(float(-c), 2) for c in v], 'scale': [sc, sc, sc]}
    return out


DISPLAY_SPRINKLER = display_for((-4, 6, -4), {   # 內容 x、z −16～8，y 0～13
    'gui': ((30, 225, 0), 0.45), 'ground': ((0, 0, 0), 0.25), 'fixed': ((0, 0, 0), 0.5),
    'thirdperson_righthand': ((75, 45, 0), 0.3), 'firstperson_righthand': ((0, 45, 0), 0.35),
    'firstperson_lefthand': ((0, 225, 0), 0.35)})


DISPLAY_POD = display_for((8, 8, 8), {
    'gui': ((30, 225, 0), 0.55), 'ground': ((0, 0, 0), 0.25), 'fixed': ((0, 0, 0), 0.5),
    'head': ((0, 0, 0), 1.0), 'thirdperson_righthand': ((75, 45, 0), 0.375),
    'firstperson_righthand': ((0, 45, 0), 0.4), 'firstperson_lefthand': ((0, 225, 0), 0.4)})


DISPLAY_SILO = display_for((8, 12, 8), {
    'gui': ((30, 225, 0), 0.42), 'ground': ((0, 0, 0), 0.2), 'fixed': ((0, 0, 0), 0.4),
    'head': ((0, 0, 0), 0.8), 'thirdperson_righthand': ((75, 45, 0), 0.3),
    'firstperson_righthand': ((0, 45, 0), 0.3), 'firstperson_lefthand': ((0, 225, 0), 0.3)})


DISPLAY_INTAKE = display_for((8, 12, 8), {
    'gui': ((30, 225, 0), 0.5), 'ground': ((0, 0, 0), 0.25), 'fixed': ((0, 0, 0), 0.5),
    'head': ((0, 0, 0), 1.0), 'thirdperson_righthand': ((75, 45, 0), 0.375),
    'firstperson_righthand': ((0, 45, 0), 0.4), 'firstperson_lefthand': ((0, 225, 0), 0.4)})


def white(els):
    out = []
    for e in els:
        el = {'from': list(e[0][:3]), 'to': list(e[0][3:]),
              'faces': {f: {'texture': '#' + e[1]} for f in sb.FACES}}
        if len(e) > 2 and e[2]:   # 斜板（稻草人球頭）：26.3 的旋轉
            el['rotation'] = e[2]
        if e[1] in GLOW:
            el['light_emission'] = 15
        out.append(el)
    return {'parent': 'minecraft:block/block', 'elements': out}


def bake(name):
    geo, design, steps_fn, seed = TOWERS[name]
    els = geo()
    if design is design_collector_factory:
        design = design_collector_factory(els)
    model = white(els)
    cubes = sb.parse_mc_model(model)
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    keys = np.array([els[r.cube.idx][1] for r in cv.rects], dtype=object)
    keymap = np.where(cv.face_id >= 0, keys[np.maximum(cv.face_id, 0)], '')
    keymap = design(cv, keymap)
    vp.paint(cv, keymap, seed, mats=MATS, extra_steps=steps_fn(cv, keymap), ground_y=0.0 if name in ('plort_intake', 'treasure_pod', 'harvester', 'scarecrow', 'incinerator_lower') or name == 'incinerator_upper' or name.startswith('silo_p') else -16.0)
    vp.finish(cv, keymap, seed, mats=MATS)
    out = sb.write_uvs_back_to_model(model, rects, W, H, B + name, removed)
    out['textures'] = {'0': B + name, 'particle': B + name}
    # 史萊姆雙眼 LED 用自己那張會一閃一閃的貼圖（ranch_led_eye.png＋.mcmeta 動畫；元素本身 light_emission 15）
    # 使用者 2026-12-09：「讓他會一閃一閃 可以用粒子並且 emissive texture」
    if any(e[1] == 'eye' for e in els):
        out['textures']['eye'] = B + 'ranch_led_eye'
        for e, el in zip(els, out['elements']):
            box, key = e[0], e[1]
            if key != 'eye':
                continue
            dx, dy, dz = box[3] - box[0], box[4] - box[1], box[5] - box[2]
            for f, face in el['faces'].items():
                w, h = {'north': (dx, dy), 'south': (dx, dy), 'east': (dz, dy), 'west': (dz, dy), 'up': (dx, dz), 'down': (dx, dz)}[f]
                face['texture'] = '#eye'
                face['uv'] = [0, 0, w, h]
                face.pop('rotation', None)
    if name == 'sprinkler':   # 方塊模型兼物品模型（items/sprinkler.json 直接用它）
        out['display'] = DISPLAY_SPRINKLER
    if name == 'plort_intake':   # 同上（items/plort_intake.json）
        out['display'] = DISPLAY_INTAKE
    if name in ('treasure_pod', 'harvester', 'scarecrow'):
        out['display'] = DISPLAY_POD
    if name.startswith('silo_p'):   # silo_p1 兼物品模型（models/item/silo.json 繼承它）
        out['display'] = DISPLAY_SILO
    sb.render_preview(cv, PREVIEW / f'{name}.png', f'{name} {W}x{H} faces={len(rects)} colors={vp.color_count(cv, keymap)}',
                      center=(14, 4, -2) if name.startswith('plort_collector_tower') else (8, 8, 2) if 'music' in name
                      else (-4, 5, -4) if name.startswith('sprinkler') else (8, 14, 8) if name == 'garden_dome' else (8, 12, 8) if name == 'plort_intake' else (8, 8, 8) if name in ('treasure_pod', 'harvester') else (8, 14, 8) if name == 'scarecrow' else (8, 14, 8) if name == 'incinerator_lower' else (8, 6, 8) if name == 'refinery_formed_body' else (8, 12, 8) if name == 'refinery_formed_chimneys' else (8, 11, 8) if name == 'incinerator_upper' else (8, 13, 8) if name.startswith('silo_p') else (8, 4, 2),
                      span=56 if name == 'refinery_formed_body' else 40 if name.startswith('silo_p') else 34 if name.startswith('sprinkler') else 32 if name in ('garden_dome', 'plort_intake', 'treasure_pod', 'harvester', 'scarecrow', 'incinerator_upper') else 40 if name == 'incinerator_lower' else 46, px_per_unit=6)
    return out, cv.to_image()


def write(path: Path, data):
    if DRY:
        print('（試跑）', path)
        return
    if path.exists():
        dst = BACKUP / path.relative_to(RES)
        dst.parent.mkdir(parents=True, exist_ok=True)
        if not dst.exists():
            shutil.copy2(path, dst)
    path.parent.mkdir(parents=True, exist_ok=True)
    if hasattr(data, 'save'):
        data.save(path)
    else:
        path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    print('寫入', path)


# 單獨的圍欄設施（餵食器、音樂盒）裝在圍欄直角轉角時斜 45°（使用者 2026-12-09：「facility 在側面只有一個時可以擺斜 45 度嗎」
# 「所有單獨的牧場設施」）：同一個模型，每個元素繞方塊中心 (8, y, 8) 轉 +45°（正面 +z 轉向右手邊 +x），
# 方塊狀態 diag=true 用它；facing 的 y 轉角照舊。DynamicZoneDeviceRenderer 畫的螢幕／喇叭也多轉 45°。
DIAG_TOWERS = ('auto_feeder_tower', 'slime_music_box_tower')


def diag_model(model):
    out = json.loads(json.dumps(model))
    for el in out['elements']:
        el['rotation'] = {'angle': 45, 'axis': 'y', 'origin': [8, 8, 8]}
    return out


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    PREVIEW.mkdir(parents=True, exist_ok=True)
    names = [a for a in sys.argv[1:] if not a.startswith('--')] or list(TOWERS)
    for name in names:
        model, img = bake(name)
        write(RES / f'models/block/{name}.json', model)
        write(RES / f'textures/block/{name}.png', img)
        if name.split('_lv')[0] in DIAG_TOWERS:
            write(RES / f'models/block/{name}_diag.json', diag_model(model))
    for item, tower in (('plort_collector', 'plort_collector_tower'), ('auto_feeder', 'auto_feeder_tower'),
                        ('slime_music_box', 'slime_music_box_tower')):
        if tower in names:
            write(RES / f'models/block/{item}_item.json', {'parent': B + tower, 'display': DISPLAY_TOWER})


if __name__ == '__main__':
    main()
