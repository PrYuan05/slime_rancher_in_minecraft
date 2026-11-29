#!/usr/bin/env python3
"""mcslime 機器共用材質庫（16×16，minecraft-texture-crafter 規則）。

執行：python3 docs/art_spec_v7/machines/paint_textures.py
輸出：docs/art_spec_v7/machines/textures/<name>.png（＋ <name>_glow.png 發光層）
接著：python3 -I tools/texture_audit/inspect_texture.py <png> --kind <kind>（paint 腳本最後會自動全部跑一次）
"""
from __future__ import annotations

import colorsys
import math
import subprocess
import sys
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
OUT = HERE / "textures"
ROOT = HERE.parents[2]


def H(h, s, v, a=255):
    r, g, b = colorsys.hsv_to_rgb((h % 360) / 360, s / 100, v / 100)
    return (round(r * 255), round(g * 255), round(b * 255), a)


# ---------------------------------------------------------------- 色盤（Step 2：亮部往暖、暗部往冷；結構階 ΔV 8–14%，微差副色 <5%）
# 每條：W 極亮 / L 亮 / B 固有 / b 微差副色 / S 暗 / D 極暗 / O 外框
CREAM = dict(W=H(50, 4, 97), L=H(46, 6, 93), B=H(40, 9, 85), b=H(37, 10, 82), S=H(18, 11, 73), D=H(345, 11, 62), O=H(312, 14, 50))
NAVY = dict(W=H(212, 26, 80), L=H(218, 36, 67), B=H(228, 46, 54), b=H(230, 48, 50), S=H(238, 52, 42), D=H(248, 56, 33), O=H(256, 60, 24))
LIME = dict(W=H(66, 32, 99), L=H(74, 52, 96), B=H(82, 72, 90), b=H(84, 74, 87), S=H(98, 76, 78), D=H(122, 72, 64), O=H(148, 66, 48))
BLUE = dict(W=H(200, 30, 98), L=H(206, 48, 94), B=H(214, 66, 86), b=H(216, 68, 82), S=H(226, 72, 70), D=H(238, 74, 56), O=H(250, 72, 42))
METAL = dict(W=H(48, 5, 95), L=H(40, 4, 86), B=H(212, 8, 77), b=H(214, 9, 73), S=H(224, 12, 64), D=H(236, 16, 54), O=H(248, 21, 43))
CYAN = dict(W=H(168, 24, 99), L=H(176, 44, 96), B=H(186, 66, 88), b=H(188, 68, 84), S=H(196, 72, 76), D=H(204, 70, 64), O=H(210, 66, 52))


def blank(c=(0, 0, 0, 0)):
    return [[c for _ in range(16)] for _ in range(16)]


def save(name, g):
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), g[y][x])
    OUT.mkdir(parents=True, exist_ok=True)
    im.save(OUT / f"{name}.png")


def from_ascii(rows, legend, base=None):
    g = blank() if base is None else [r[:] for r in base]
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in legend:
                g[y][x] = legend[ch]
    return g


# 共用的面板外框＋內部像素簇（中央 12×12 左右對稱；上方偏亮、下方偏暗，左上光源）
MOTTLE = [                     # 柔和塑膠：上方大片亮簇，往下逐漸出現不規則的微差簇（不排成任何圖形），全部 ≥2 px
    "LLLL....LLLL",
    "LL........LL",
    "......LL....",
    "....bb......",
    "...bb....b..",
    ".........bb.",
    ".bb......bb.",
    "..b....bb...",
    "........b...",
    "...bb......b",
    "..bbb...bbbb",
    "bbbb..bbbbbb",
]


def panel(p, mottle=True):
    g = blank(p["B"])
    for i in range(16):
        g[0][i] = p["W"]; g[i][0] = p["W"]
        g[15][i] = p["D"]; g[i][15] = p["S"]
        if 1 <= i <= 14:
            g[1][i] = p["L"]; g[i][1] = p["L"]
            g[14][i] = p["S"]; g[i][14] = p["b"]
    g[15][15] = p["O"]; g[14][15] = p["D"]; g[15][14] = p["O"]
    g[0][15] = p["L"]; g[15][0] = p["L"]; g[14][1] = p["S"]; g[1][14] = p["b"]; g[14][14] = p["D"]
    if mottle:
        for y, row in enumerate(MOTTLE):
            for x, ch in enumerate(row):
                if ch != ".":
                    g[y + 2][x + 2] = p[ch]
    return g


def disc(g, cx, cy, r, c, ring=None):
    """數學圓：每列取 |dx| ≤ √(r²−dy²) 的跨度；中心在像素格之間（7.5）時左右上下完全對稱、階梯單調。"""
    for y in range(16):
        for x in range(16):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if d <= r and (ring is None or d > ring):
                g[y][x] = c(x, y, d) if callable(c) else c
    return g


TEX = {}   # name -> (kind, glow?)


def tex(name, kind, glow=False):
    def deco(fn):
        TEX[name] = (kind, glow, fn)
        return fn
    return deco


@tex("cream_panel", "chiseled")
def _():
    g = panel(CREAM)
    for x, y in ((3, 3), (11, 3), (3, 11), (11, 11)):          # 四角螺絲（2×2 像素簇，左上暗＝凹陷）
        g[y][x] = CREAM["D"]; g[y][x + 1] = CREAM["D"]; g[y + 1][x] = CREAM["S"]; g[y + 1][x + 1] = CREAM["S"]
    return {"": g}


@tex("navy_panel", "chiseled")
def _():
    g = panel(NAVY)
    for i in range(3, 13):                                       # 內凹面板：上、左內緣在陰影裡，下、右內緣受光
        g[3][i] = NAVY["D"]; g[i][3] = NAVY["D"]; g[12][i] = NAVY["L"]; g[i][12] = NAVY["L"]
    g[12][3] = NAVY["S"]; g[3][12] = NAVY["S"]
    for y in range(4, 12):
        for x in range(4, 12):
            g[y][x] = NAVY["S"] if y == 4 or x == 4 else NAVY["B"]
    for y, x0 in ((7, 6), (9, 8)):                              # 兩道淡淡的微差簇
        g[y][x0] = NAVY["b"]; g[y][x0 + 1] = NAVY["b"]; g[y][x0 + 2] = NAVY["b"]
    return {"": g}


@tex("navy_vent", "chiseled")
def _():
    g = panel(NAVY, mottle=False)
    for y0 in (4, 8, 12):                                        # 三道橫向通風槽：槽上緣陰影、槽內最暗、槽下緣受光
        for x in range(3, 13):
            g[y0 - 1][x] = NAVY["S"]; g[y0][x] = NAVY["O"]
            if y0 < 12:
                g[y0 + 1][x] = NAVY["L"] if 4 <= x <= 11 else NAVY["B"]
    for y in (6, 10):
        for x in (5, 6, 9, 10):
            g[y][x] = NAVY["b"]
    return {"": g}

@tex("cream_stave", "planks")
def _():
    rows = ["WWLLLLLLWWLLLLLL", "BBbbBBBBBBbbBBBB", "BBBBBbbBBBBBBbbB", "SSSSDDSSSSSSDDSS"]
    g = blank()
    for band in range(4):
        r = rows[1:] if band % 2 else rows[1:]
        for j, row in enumerate(rows):
            s = row[band * 3:] + row[:band * 3]                 # 每列錯開，避免平鋪成格線
            for x, ch in enumerate(s):
                g[band * 4 + j][x] = CREAM[ch]
    return {"": g}


@tex("metal_band", "planks")
def _():
    rows = ["WWLLLLLLWWLLLLLL", "LLBBBBbbBBBBLLBB", "BBbbBBBBBbbBBBBB", "SSDDSSSSSSDDSSSS"]
    g = blank()
    for band in range(4):
        for j, row in enumerate(rows):
            s = row[band * 5:] + row[:band * 5]
            for x, ch in enumerate(s):
                g[band * 4 + j][x] = METAL[ch]
    for band in range(4):                                       # 鉚釘（2 px 簇，錯開）
        x = (band * 7 + 3) % 15
        g[band * 4 + 1][x] = METAL["D"]; g[band * 4 + 1][x + 1] = METAL["D"]
    return {"": g}


@tex("lime_light", "chiseled", glow=True)
def _():
    g = panel(NAVY)
    glow = blank()
    for y in range(5, 11):                                      # 中央橫向燈條（6 px 高、圓角）
        for x in range(2, 14):
            if (y in (5, 10)) and x in (2, 13):
                continue
            c = LIME["W"] if y == 6 and 4 <= x <= 10 else LIME["L"] if y in (5, 6) else LIME["B"] if y in (7, 8) else LIME["S"] if y == 9 else LIME["D"]
            g[y][x] = c; glow[y][x] = c
    for x in range(3, 13):
        g[4][x] = NAVY["D"]; g[11][x] = NAVY["L"]
    return {"": g, "_glow": glow}


@tex("glass", "chiseled")
def _():
    a = lambda c, al: (c[0], c[1], c[2], al)
    g = blank(a(H(190, 18, 93), 96))
    for y in range(16):
        for x in range(16):
            k = (x + y) % 7                                     # 很淡的斜向色帶（玻璃厚度變化）
            if k in (2, 3):
                g[y][x] = a(H(194, 22, 89), 110)
            elif k == 4:
                g[y][x] = a(H(198, 25, 86), 120)
    for y in range(16):
        for x in range(16):
            if x + y in (9, 10) or x + y in (13,):              # 左上的斜向高光條（沿 / 方向）
                if x + y <= 13 and x <= 9 and y <= 9:
                    g[y][x] = a(H(60, 6, 98), 200)
            if 18 <= x + y <= 19 and 4 <= x <= 13 and 4 <= y <= 13:
                g[y][x] = a(H(186, 24, 97), 150)
    for i in range(16):
        g[0][i] = a(H(185, 12, 97), 230); g[i][0] = a(H(185, 12, 97), 230)
        g[15][i] = a(H(205, 28, 72), 230); g[i][15] = a(H(205, 28, 72), 230)
    g[0][15] = a(H(195, 20, 84), 230); g[15][0] = a(H(195, 20, 84), 230)
    return {"": g}


@tex("screen", "chiseled", glow=True)
def _():
    g = panel(NAVY, mottle=False)
    glow = blank()
    def put(x, y, c):
        g[y][x] = c; glow[y][x] = c
    for y in range(3, 13):
        for x in range(3, 13):
            put(x, y, CYAN["S"] if (y in (3, 12) or x in (3, 12)) else CYAN["B"])
    for y in (4, 11):                                           # 螢幕上下緣的柔和漸層（左上亮）
        for x in range(4, 12):
            put(x, y, CYAN["b"] if y == 11 else CYAN["L"])
    for x in range(4, 10):                                      # 畫面內容：兩條資料列（靠左上）＋一個萊姆綠指示條
        put(x, 5, CYAN["W"]); put(x, 6, CYAN["L"])
    for x in range(4, 8):
        put(x, 8, CYAN["L"])
    for x in range(5, 11):
        put(x, 10, LIME["B"])
    put(9, 10, LIME["L"]); put(10, 10, LIME["L"])
    for i in range(2, 14):
        g[2][i] = NAVY["D"]; g[i][2] = NAVY["D"]; g[13][i] = NAVY["S"]; g[i][13] = NAVY["S"]
    return {"": g, "_glow": glow}

@tex("port_ring", "chiseled", glow=True)
def _():
    g = panel(CREAM)
    glow = blank()
    def ring(x, y, d):                                          # 萊姆綠環：凸起，左上最亮、右下暗
        t = (x + 0.5 - 8) + (y + 0.5 - 8)
        return LIME["W"] if t < -6 else LIME["L"] if t < -2 else LIME["B"] if t < 3 else LIME["S"]
    disc(g, 8, 8, 6.6, ring, ring=4.4)
    disc(glow, 8, 8, 6.6, ring, ring=4.4)
    def hole(x, y, d):                                          # 洞口：凹陷，左上內壁在陰影、右下內壁受光
        t = (x + 0.5 - 8) + (y + 0.5 - 8)
        return NAVY["O"] if t < -2 else NAVY["D"] if t < 2 else NAVY["S"] if t < 4 else NAVY["B"]
    disc(g, 8, 8, 4.4, hole)
    return {"": g, "_glow": glow}

@tex("window_frame", "chiseled")
def _():
    g = panel(CREAM)
    def bezel(x, y, d):                                         # 米白塑膠凸框（左上亮、右下暗），SR2 的機器窗都是這種白框
        t = (x + 0.5 - 8) + (y + 0.5 - 8)
        return CREAM["W"] if t < -4 else CREAM["L"] if t < 0 else CREAM["S"] if t < 4 else CREAM["D"]
    disc(g, 8, 8, 6.6, bezel, ring=4.8)
    def pane(x, y, d):                                          # 深色玻璃：凹陷，左上暗；一道斜向反光
        t = (x + 0.5 - 8) + (y + 0.5 - 8)
        if -5 <= t <= -3 and d > 1.6:
            return CYAN["L"]
        return NAVY["O"] if t < -3.5 else NAVY["D"] if t < -0.5 else NAVY["S"] if t < 2.5 else NAVY["B"] if t < 4.5 else NAVY["L"]
    disc(g, 8, 8, 4.8, pane)
    return {"": g}

@tex("market_tile", "chiseled")
def _():
    g = panel(NAVY)
    for i in range(3, 13):                                      # 米白圖示框（凸起：左上亮、右下暗）
        g[3][i] = CREAM["L"]; g[i][3] = CREAM["L"]; g[10][i] = CREAM["S"]; g[i][12] = CREAM["S"]
    for y in range(3, 13):
        g[y][13] = NAVY["B"]
    g[11][2] = NAVY["L"]
    for y in range(4, 10):
        for x in range(4, 12):
            g[y][x] = NAVY["S"] if y < 5 or x < 5 else NAVY["b"]   # 圖示凹槽（晶粉圖示由 BER 疊上）
    for x in range(4, 12):
        g[12][x] = LIME["B"] if x < 9 else NAVY["S"]            # 價格條
    g[12][4] = LIME["L"]; g[12][5] = LIME["L"]
    return {"": g}


@tex("feeder_panel", "chiseled")
def _():
    g = panel(NAVY)
    for cy in (4.6, 11.4):                                      # 上下兩顆米白圓鈕（凸起：左上亮、右下暗）
        def btn(x, y, d, cy=cy):
            t = (x + 0.5 - 8) + (y + 0.5 - cy)
            return CREAM["W"] if t < -2 else CREAM["L"] if t < 0.5 else CREAM["B"] if t < 2.5 else CREAM["S"]
        disc(g, 8, cy, 3.2, btn)
    for x, y in ((7, 3), (6, 4), (7, 4), (8, 4), (7, 5)):       # 上鈕刻「+」（出餌），下鈕刻「O」（暫停）
        g[y][x] = NAVY["S"]
    for x, y in ((7, 10), (8, 10), (6, 11), (9, 11), (7, 12), (8, 12)):
        g[y][x] = NAVY["S"]
    return {"": g}

@tex("speaker", "chiseled")
def _():
    g = panel(CREAM)
    def cone(x, y, d):                                          # 同心環逐階變暗（凹錐），每階 ΔV 小，邊界柔和
        t = (x + 0.5 - 8) + (y + 0.5 - 8)
        if d > 5.8:
            return NAVY["L"] if t < 0 else NAVY["B"]            # 外框（凸：左上亮）
        if d > 5.0:
            return NAVY["B"] if t < 0 else NAVY["b"]
        if d > 4.2:
            return NAVY["b"] if t < 0 else NAVY["S"]
        if d > 3.4:
            return NAVY["S"] if t < 0 else NAVY["D"]
        if d > 2.4:
            return NAVY["D"] if t < 0 else NAVY["O"]
        return METAL["L"] if t < 0 else METAL["S"]              # 中央防塵蓋（凸）
    disc(g, 8, 8, 6.6, cone)
    return {"": g}

@tex("pod_window", "chiseled")
def _():
    g = panel(METAL)
    # 彩虹斜紋：沿 / 方向，左上粉（亮）→ 紫 → 右下藍（暗）；結構階 8%、微差階 4%
    stripes = [H(342, 36, 98), H(334, 44, 94), H(300, 40, 86), H(286, 42, 82), H(232, 46, 74), H(220, 50, 70)]
    for y in range(3, 13):
        for x in range(3, 13):
            k = ((x + y) - 6) * 6 // 19
            g[y][x] = stripes[min(5, max(0, k))]
    for i in range(3, 13):                                      # 內框：凹陷的窗框，上左略暗、下右略亮（都用中間調，不搶畫面）
        g[2][i] = METAL["b"]; g[i][2] = METAL["b"]; g[13][i] = METAL["B"]; g[i][13] = METAL["B"]
    return {"": g}

@tex("corral_post", "chiseled", glow=True)
def _():
    g = panel(BLUE)
    glow = blank()
    for y in range(2, 14):                                      # 中央直向萊姆綠燈條（4 px 寬、上下圓角）
        for x in range(6, 10):
            c = LIME["W"] if x == 7 and 3 <= y <= 9 else LIME["L"] if x in (6, 7) else LIME["B"] if x == 8 else LIME["S"]
            g[y][x] = c; glow[y][x] = c
        g[y][5] = BLUE["D"]; g[y][10] = BLUE["L"]
    return {"": g, "_glow": glow}


@tex("barrier_glass", "overlay")
def _():
    g = blank()
    for y in range(16):
        for x in range(16):
            al = 70 if y > 2 else 120
            tone = H(182, 24, 98) if y < 6 else H(186, 28, 95) if y < 10 else H(191, 31, 92) if y < 13 else H(203, 34, 89)
            g[y][x] = (*tone[:3], al)
    for x in range(16):
        g[0][x] = (*LIME["L"][:3], 230); g[1][x] = (*LIME["S"][:3], 200)
        g[15][x] = (*CYAN["D"][:3], 170)
    return {"": g}


SOIL = dict(L=H(30, 42, 86), l=H(27, 46, 82), B=H(22, 55, 74), b=H(20, 57, 70), S=H(12, 60, 61), D=H(2, 58, 51), O=H(350, 55, 41))
GRAN = dict(W=H(168, 22, 98), L=H(176, 42, 95), B=H(184, 62, 86), S=H(196, 68, 70))


def _soil(seed):
    import random
    rnd = random.Random(seed)
    gv = [[rnd.random() for _ in range(4)] for _ in range(4)]
    def n(x, y):                                                 # 環面平滑雜訊（4 px 格）
        fx, fy = (x % 16) / 4, (y % 16) / 4
        i, j = int(fx), int(fy)
        u, v = fx - i, fy - j
        u, v = u * u * (3 - 2 * u), v * v * (3 - 2 * v)
        a, b = gv[j % 4][i % 4], gv[j % 4][(i + 1) % 4]
        c, d = gv[(j + 1) % 4][i % 4], gv[(j + 1) % 4][(i + 1) % 4]
        return (a * (1 - u) + b * u) * (1 - v) + (c * (1 - u) + d * u) * v
    val = [[n(x, y) + 0.9 * (n(x, y) - n(x + 1, y + 1)) for x in range(16)] for y in range(16)]   # 浮雕：土丘左上亮
    flat = sorted(v for r in val for v in r)
    q = lambda p: flat[int(p * 255)]
    t1, t2, t3, t4 = q(0.12), q(0.42), q(0.76), q(0.91)
    key = [["S" if v < t1 else "b" if v < t2 else "B" if v < t3 else "l" if v < t4 else "L" for v in r] for r in val]
    # 細龜裂紋（1 px 核心 O；正下方一格 D 緩衝），半封閉、跨邊界環面連續
    o1, o2 = rnd.randrange(16), rnd.randrange(16)
    crack = [((x + o1) % 16, (5 + (x // 3) % 2 + o2) % 16) for x in range(0, 7)] + \
            [((9 + o1 + (y // 4) % 2) % 16, (y + o2 + 9) % 16) for y in range(0, 5)]
    cset = set(crack)
    for x, y in cset:
        key[y][x] = "O"
    for x, y in cset:
        p_ = (x, (y + 1) % 16)
        if p_ not in cset:
            key[p_[1]][p_[0]] = "D"
    for _ in range(3):                                           # 清孤兒像素
        for y in range(16):
            for x in range(16):
                nb = [key[(y + dy) % 16][(x + dx) % 16] for dy in (-1, 0, 1) for dx in (-1, 0, 1) if dx or dy]
                if key[y][x] not in nb:
                    key[y][x] = max(set(nb), key=nb.count)
    g = [[SOIL[k] for k in r] for r in key]
    # 肥料結晶：2×2（上排亮刻面、下排固有色）＋正下方一對深色土影；每個象限一顆，分佈均衡
    for qx, qy in ((0, 0), (8, 0), (0, 8), (8, 8)):
        for _ in range(20):
            gx, gy = qx + rnd.randrange(1, 6), qy + rnd.randrange(1, 5)
            cells = [(gx, gy), (gx + 1, gy), (gx, gy + 1), (gx + 1, gy + 1), (gx, gy + 2), (gx + 1, gy + 2)]
            if not any((x % 16, y % 16) in cset for x, y in cells):
                break
        small = (qx, qy) in ((8, 0), (0, 8))                    # 大小交錯（2×2 與 2×1），平鋪時不排成規則格子
        g[gy][gx] = GRAN["L"]; g[gy][gx + 1] = GRAN["L"]
        if small:
            g[gy + 1][gx] = SOIL["D"]; g[gy + 1][gx + 1] = SOIL["D"]
        else:
            g[gy + 1][gx] = GRAN["B"]; g[gy + 1][gx + 1] = GRAN["B"]
            g[(gy + 2) % 16][gx] = SOIL["D"]; g[(gy + 2) % 16][gx + 1] = SOIL["D"]
    soil_vals = set(SOIL.values())
    for _ in range(2):                                           # 放完結晶後再清一次土的孤兒像素
        for y in range(16):
            for x in range(16):
                if g[y][x] not in soil_vals:
                    continue
                nb = [g[(y + dy) % 16][(x + dx) % 16] for dy in (-1, 0, 1) for dx in (-1, 0, 1) if dx or dy]
                if g[y][x] not in nb:
                    sn = [c for c in nb if c in soil_vals]
                    g[y][x] = max(set(sn), key=sn.count)
    return g


@tex("nutrient_soil_side", "block")
def _():
    """營養土側面：壓實的赭橘黏土＋細龜裂紋＋青藍肥料結晶（環面無縫）。
    底材是程序雜訊：產生多個種子的候選，交給檢核工具篩選，取第一張全部 ✅ 的（篩選本身就是 Step 4 的檢核）。"""
    import importlib.util
    spec = importlib.util.spec_from_file_location("ta", ROOT / "tools" / "texture_audit" / "inspect_texture.py")
    ta = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(ta)
    for seed in range(400):
        g = _soil(seed)
        im = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                im.putpixel((x, y), g[y][x])
        rep, _ = ta.audit(im, "block")
        if all(l == "✅" for _, _, l, _ in rep.rows):
            print(f"   nutrient_soil_side：種子 {seed} 全部通過")
            return {"": g}
    raise SystemExit("找不到全部通過的營養土種子")


def _furrow(seed):
    """頂面：照原版耕地（block/farmland）的結構重畫——每 16 px 兩道縱向犁溝（週期 8 px），
    每道溝有自己的逐列偏移（±1 px 的隨機遊走，環面連續）。橫切面：脊頂亮 → 右坡漸暗 → 溝底最暗 → 左坡朝光漸亮。"""
    import random
    rnd = random.Random(seed)
    def walk():
        while True:
            j = [0]
            for _ in range(15):
                j.append(max(-1, min(1, j[-1] + rnd.choice((-1, 0, 0, 1)))))
            if abs(j[15] - j[0]) <= 1:
                return j
    j1, j2 = walk(), walk()
    prof = ["L", "B", "b", "S", "D", "S", "B", "l"]                 # p = 0（脊頂）… 4（溝底）… 7
    key = [[""] * 16 for _ in range(16)]
    for y in range(16):
        c1, c2 = 4 + j1[y], 12 + j2[y]
        for x in range(16):
            d1 = ((x - c1 + 8) % 16) - 8
            d2 = ((x - c2 + 8) % 16) - 8
            d = d1 if abs(d1) <= abs(d2) else d2
            key[y][x] = prof[(d + 4) % 8]
    for _ in range(5):                                            # 脊上的微差簇（2 列高，避免死平）
        x, y = rnd.randrange(16), rnd.randrange(16)
        for yy in (y, (y + 1) % 16):
            if key[yy][x] == "B":
                key[yy][x] = "b"
            elif key[yy][x] == "L":
                key[yy][x] = "l"
    for _ in range(3):
        for y in range(16):
            for x in range(16):
                nb = [key[(y + dy) % 16][(x + dx) % 16] for dy in (-1, 0, 1) for dx in (-1, 0, 1) if dx or dy]
                if key[y][x] not in nb:
                    key[y][x] = max(set(nb), key=nb.count)
    g = [[SOIL[k] for k in r] for r in key]
    # 肥料結晶沉在溝底：兩顆 2×2（上排亮刻面、下排固有色）＋一顆 2×1，下方一對最深的土影
    used = set()
    for i, (jj, c0) in enumerate(((j1, 4), (j2, 12), (j1, 4))):
        for _ in range(30):
            y = rnd.randrange(16)
            if all(((y + k) % 16) not in used for k in range(-1, 4)):
                break
        x = (c0 + jj[y]) % 16
        big = i < 2
        g[y][x] = GRAN["L"]; g[y][(x + 1) % 16] = GRAN["L"]
        rows = 3 if big else 2
        if big:
            g[(y + 1) % 16][x] = GRAN["B"]; g[(y + 1) % 16][(x + 1) % 16] = GRAN["B"]
        g[(y + rows - 1) % 16][x] = SOIL["O"]; g[(y + rows - 1) % 16][(x + 1) % 16] = SOIL["O"]
        used.update((y + k) % 16 for k in range(rows))
    return g


@tex("nutrient_soil", "block")
def _():
    """營養土頂面（犁溝）。產生多個種子的候選，交給檢核工具篩選，取第一張全部 ✅ 的。"""
    import importlib.util
    spec = importlib.util.spec_from_file_location("ta", ROOT / "tools" / "texture_audit" / "inspect_texture.py")
    ta = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(ta)
    stats = {}
    for seed in range(600):
        g = _furrow(seed)
        im = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                im.putpixel((x, y), g[y][x])
        rep, _ = ta.audit(im, "block")
        bad = [n for n, _, l, _ in rep.rows if l != "✅"]
        for n in bad:
            stats[n] = stats.get(n, 0) + 1
        if not bad:
            print(f"   nutrient_soil（犁溝頂面）：種子 {seed} 全部通過")
            return {"": g}
    raise SystemExit(f"找不到全部通過的犁溝種子：{stats}")


def main():
    for name, (kind, glow, fn) in TEX.items():
        for suf, g in fn().items():
            save(name + suf, g)
    # 檢核（Step 4）
    audit = ROOT / "tools" / "texture_audit" / "inspect_texture.py"
    prev = HERE / "textures" / "audit"
    bad = 0
    for name, (kind, glow, _) in TEX.items():
        targets = [(name, kind)] + ([(name + "_glow", "overlay")] if glow else [])
        for n, k in targets:
            r = subprocess.run([sys.executable, "-I", str(audit), str(OUT / f"{n}.png"), "--kind", k, "--out", str(prev)], capture_output=True, text=True)
            lines = [l for l in r.stdout.splitlines() if ("❌" in l or "⚠️" in l)]
            status = "❌" if r.returncode else ("⚠️" if lines else "✅")
            bad += r.returncode != 0
            print(f"{status} {n} ({k})" + ("".join("\n     " + l for l in lines)))
    print("FAILED" if bad else "ALL PASS (no ❌)")


if __name__ == "__main__":
    main()
