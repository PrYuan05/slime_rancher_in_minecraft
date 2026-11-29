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


SOIL = dict(L=H(30, 48, 62), l=H(28, 52, 58), B=H(25, 60, 48), b=H(24, 62, 44), S=H(20, 66, 35), D=H(14, 70, 27), O=H(6, 72, 19))   # 介於原版 farmland_moist（V20–43）與 dirt（V35–73）之間
GRAN = dict(W=H(168, 24, 92), L=H(176, 44, 88), B=H(184, 62, 78), S=H(196, 66, 62))   # 降一點亮度，在深色土上不搶戲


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
    crack = [((x + o1) % 16, (5 + (x // 3) % 2 + o2) % 16) for x in range(0, 7)]   # 只留橫向細裂紋（使用者要求去掉縱向深色塊）
    cset = set(crack)
    for x, y in cset:
        key[y][x] = "D"                                          # 側面裂紋淡一階（D 核心＋S 緩衝），退到背景
    for x, y in cset:
        p_ = (x, (y + 1) % 16)
        if p_ not in cset:
            key[p_[1]][p_[0]] = "S"
    for _ in range(3):                                           # 清孤兒像素
        for y in range(16):
            for x in range(16):
                nb = [key[(y + dy) % 16][(x + dx) % 16] for dy in (-1, 0, 1) for dx in (-1, 0, 1) if dx or dy]
                if key[y][x] not in nb:
                    key[y][x] = max(sorted(set(nb)), key=nb.count)          # sorted：平手時固定順序（不受 hash 隨機化影響）
    g = [[SOIL[k] for k in r] for r in key]
    # 側面不放結晶（營養成分在頂面的 overlay 上）
    for qx, qy in ():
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
    """營養土側面：壓實的土層＋淡淡的橫向細裂紋（環面無縫；不放結晶、不放縱向裂紋）。
    底材是程序雜訊：產生多個種子的候選，交給檢核工具篩選（18 項全部 ✅），
    再從通過的候選裡挑「兩條對角線方向的明暗相關性最接近」的一張——沒有偏斜的條紋，最像不規則的土塊。"""
    import importlib.util
    spec = importlib.util.spec_from_file_location("ta", ROOT / "tools" / "texture_audit" / "inspect_texture.py")
    ta = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(ta)
    def lum_(c):
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]
    def aniso(g):
        L = [[lum_(g[y][x]) for x in range(16)] for y in range(16)]
        m = sum(map(sum, L)) / 256
        def corr(dx, dy):
            return sum((L[y][x] - m) * (L[(y + dy) % 16][(x + dx) % 16] - m) for y in range(16) for x in range(16))
        v = corr(0, 0) or 1
        return abs(corr(1, 1) - corr(1, -1)) / v + abs(corr(2, 2) - corr(2, -2)) / v
    best = None
    for seed in range(400):
        g = _soil(seed)
        im = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                im.putpixel((x, y), g[y][x])
        rep, _ = ta.audit(im, "block")
        if all(l == "✅" for _, _, l, _ in rep.rows):
            a_ = aniso(g)
            if best is None or a_ < best[0]:
                best = (a_, seed, g)
    if best is None:
        raise SystemExit("找不到全部通過的營養土側面種子")
    print(f"   nutrient_soil_side：種子 {best[1]} 全部通過（對角偏斜度 {best[0]:.2f}，候選中最低）")
    return {"": best[2]}


_FURROW = {}


def _furrow(seed):
    """頂面：照原版耕地（block/farmland）的結構重畫——每 16 px 兩道縱向犁溝（週期 8 px），
    每道溝有自己的逐列偏移（±1 px 的隨機遊走，環面連續）。橫切面：脊頂亮 → 右坡漸暗 → 溝底最暗 → 左坡朝光漸亮。"""
    import random
    rnd = random.Random(seed)
    def walk():
        while True:
            j = [0]
            for _ in range(15):
                step = rnd.choice((-1, 0, 1))
                if len(j) >= 3 and j[-1] == j[-2] == j[-3]:
                    step = 1 if j[-1] == -1 else -1 if j[-1] == 1 else rnd.choice((-1, 1))   # 同一偏移最多連續 3 列（往離開邊界的方向），避免 >4 px 的直線
                j.append(max(-1, min(1, j[-1] + step)))
            run = 1
            while run < 16 and j[-run - 1] == j[-1]:
                run += 1
            head = 1
            while head < 16 and j[head] == j[0]:
                head += 1
            if abs(j[15] - j[0]) <= 1 and not (j[15] == j[0] and run + head > 3):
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
                    key[y][x] = max(sorted(set(nb)), key=nb.count)          # sorted：平手時固定順序（不受 hash 隨機化影響）
    g = [[SOIL[k] for k in r] for r in key]
    _FURROW["j1"], _FURROW["j2"], _FURROW["seed"] = j1, j2, seed
    return g


def _overlay(j1, j2, seed):
    """營養 overlay（透明，疊在耕地頂面的第二個元素上）：細碎的青色礦物粉末。
    每粒是斜向的兩段小點（不是方塊）：亮色一對斜點＋暗色一對斜點，每種顏色成對、無孤兒。
    每道粉末旁邊，模型會放一根平躺的 3D 碎晶（位置與方向由這裡記下的 flecks 決定，見 build_machines.py 的 nutrient_bits）。
    粉末不跨越方塊邊界（座標 1–14），碎晶才不會被環繞到方塊另一側。"""
    import random
    rnd = random.Random(seed * 7 + 3)
    g, glow = blank(), blank()
    used = set()
    tones = (("W", "B"), ("L", "S"), ("L", "B"), ("B", "S"), ("W", "S"))
    flecks = []
    for a, b in tones:
        for _ in range(300):
            x, y = rnd.randrange(16), rnd.randrange(16)
            d = rnd.choice((1, -1))                              # 往右下或左下斜
            pts = [(x, y, a), (x + d, y + 1, a), (x + 2 * d, y + 1, b), (x + 3 * d, y + 2, b)]
            if not all(1 <= px_ <= 14 and 1 <= py_ <= 14 for px_, py_, _ in pts):
                continue
            cells = {((px_ + dx) % 16, (py_ + dy) % 16) for px_, py_, _ in pts for dx in (-2, -1, 0, 1, 2) for dy in (-1, 0, 1, 2)}
            if not cells & used:
                break
        flecks.append({"cx": sum(p_[0] for p_ in pts) / 4 + 0.5, "cz": sum(p_[1] for p_ in pts) / 4 + 0.5, "dx": 3 * d, "dz": 2})
        used |= {(px_ % 16, py_ % 16) for px_, py_, _ in pts}
        used |= cells
        for px_, py_, k in pts:
            g[py_ % 16][px_ % 16] = GRAN[k]
            if k == a:
                glow[py_ % 16][px_ % 16] = GRAN[k]
    _FURROW["flecks"] = flecks
    return g, glow


def _facets(pal, seed, ncell, keys, emboss=0.9):
    """環面 Voronoi 刻面：每個刻面一個色階（keys 依亮度分配），刻面邊界左上亮、右下暗（像 amethyst_block／gravel 的切面）。"""
    import random
    rnd = random.Random(seed)
    pts = [(rnd.uniform(0, 16), rnd.uniform(0, 16)) for _ in range(ncell)]
    lv = [rnd.random() for _ in range(ncell)]
    def near(x, y):
        best = None
        for i, (px_, py_) in enumerate(pts):
            dx = min(abs(x - px_), 16 - abs(x - px_))
            dy = min(abs(y - py_), 16 - abs(y - py_))
            d = dx * dx + dy * dy
            if best is None or d < best[0]:
                best = (d, i)
        return best[1]
    cid = [[near(x + 0.5, y + 0.5) for x in range(16)] for y in range(16)]
    order = sorted(range(ncell), key=lambda i: lv[i])
    rank = {i: r / max(1, ncell - 1) for r, i in enumerate(order)}
    nk = len(keys)
    key = [[keys[min(nk - 2, int(rank[cid[y][x]] * (nk - 1)))] for x in range(16)] for y in range(16)]
    lighter = {keys[i]: keys[i - 1] for i in range(1, nk)}
    darker = {keys[i]: keys[i + 1] for i in range(nk - 1)}
    for y in range(16):
        for x in range(16):
            c = cid[y][x]
            up, left = cid[(y - 1) % 16][x], cid[y][(x - 1) % 16]
            down, right = cid[(y + 1) % 16][x], cid[y][(x + 1) % 16]
            if (down != c or right != c) and key[y][x] in darker:
                key[y][x] = darker[key[y][x]]                    # 刻面右下緣：暗一階
            elif (up != c or left != c) and key[y][x] in lighter and rnd.random() < emboss:
                key[y][x] = lighter[key[y][x]]                   # 刻面左上緣：亮一階
    for _ in range(3):                                           # 清孤兒像素
        for y in range(16):
            for x in range(16):
                nb = [key[(y + dy) % 16][(x + dx) % 16] for dy in (-1, 0, 1) for dx in (-1, 0, 1) if dx or dy]
                if key[y][x] not in nb:
                    key[y][x] = max(sorted(set(nb)), key=nb.count)          # sorted：平手時固定順序（不受 hash 隨機化影響）
    return [[pal[k] for k in r] for r in key]


CRYS = dict(W=H(166, 22, 96), L=H(174, 40, 90), B=H(184, 58, 80), b=H(186, 60, 76), S=H(196, 64, 66), D=H(208, 66, 54), O=H(220, 66, 42))


def _pick(name, gen, kind="block", tries=500):
    import importlib.util
    spec = importlib.util.spec_from_file_location("ta", ROOT / "tools" / "texture_audit" / "inspect_texture.py")
    ta = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(ta)
    stats = {}
    for seed in range(tries):
        g = gen(seed)
        im = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                im.putpixel((x, y), g[y][x])
        rep, _ = ta.audit(im, kind)
        bad = [n for n, _, l, _ in rep.rows if l != "✅"]
        if not bad:
            print(f"   {name}：種子 {seed} 全部通過")
            return g
        for n in bad:
            stats[n] = stats.get(n, 0) + 1
    raise SystemExit(f"{name} 找不到全部通過的種子：{stats}")


@tex("nutrient_crystal", "block")
def _():
    """3D 碎晶用的結晶材質（青藍刻面，參考原版 amethyst_block 的刻面結構）。碎晶元素各面從不同位置取 2×3 px 的小窗。"""
    return {"": _pick("nutrient_crystal", lambda s: _facets(CRYS, s, 7, ["W", "L", "B", "b", "S", "D", "O"]))}


@tex("nutrient_soil", "block")
def _():
    """營養土頂面底圖（犁溝，像原版耕地）。產生候選後，底圖本身與「底圖＋營養 overlay」的合成圖都要 18 項全部 ✅。"""
    import importlib.util
    spec = importlib.util.spec_from_file_location("ta", ROOT / "tools" / "texture_audit" / "inspect_texture.py")
    ta = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(ta)
    def toimg(g):
        im = Image.new("RGBA", (16, 16))
        for y in range(16):
            for x in range(16):
                im.putpixel((x, y), g[y][x])
        return im
    def ok(im, kind):
        rep, _ = ta.audit(im, kind)
        return [n for n, _, l, _ in rep.rows if l != "✅"]
    stats = {}
    for seed in range(800):
        g = _furrow(seed)
        bad = ok(toimg(g), "block")
        if not bad:
            ov, ovg = _overlay(_FURROW["j1"], _FURROW["j2"], seed)
            comp = [[ov[y][x] if ov[y][x][3] else g[y][x] for x in range(16)] for y in range(16)]
            bad = ["合成" + str(n) for n in ok(toimg(comp), "block")] + ["overlay" + str(n) for n in ok(toimg(ov), "overlay")]
            if not bad:
                print(f"   nutrient_soil（犁溝底圖＋營養 overlay）：種子 {seed} 全部通過")
                _FURROW["overlay"] = (ov, ovg, comp, _FURROW["flecks"])
                return {"": g}
        for n in bad:
            stats[n] = stats.get(n, 0) + 1
    raise SystemExit(f"找不到全部通過的營養土種子：{stats}")


@tex("nutrient_overlay", "overlay", glow=True)
def _():
    ov, ovg, comp, flecks = _FURROW["overlay"]
    save("nutrient_soil_composite_preview", comp)               # 只給人看的合成圖（不放進資源）
    import json
    (OUT / "nutrient_overlay_flecks.json").write_text(json.dumps(flecks, indent=1) + "\n", encoding="utf-8")   # 給模型放平躺碎晶用
    return {"": ov, "_glow": ovg}


# ---------------------------------------------------------------- 菜園框與角落圓頂（SR2：白色欄杆＋藍螺栓；白殼投放器＋綠色齒輪口＋藍帶向上箭頭）
YEL = dict(W=H(56, 18, 99), L=H(54, 52, 98), B=H(48, 74, 95), b=H(46, 76, 92), S=H(40, 80, 82), D=H(30, 80, 66))


@tex("garden_rail_top", "chiseled")
def _():
    """欄杆頂面（沿 u 方向延伸）。模型的框寬 8 px，取 v 4–12 這段：上緣亮線、白色主體＋兩顆藍螺栓、下緣陰影。"""
    g = blank(CREAM["B"])
    for x in range(16):
        g[0][x] = CREAM["W"]; g[1][x] = CREAM["L"]; g[2][x] = CREAM["B"] if x % 6 in (0, 1) else CREAM["L"]; g[3][x] = CREAM["B"]
        g[4][x] = CREAM["W"]                                     # 欄杆上緣倒角（受光）
        g[11][x] = CREAM["S"]; g[12][x] = CREAM["b"]             # 欄杆下緣倒角（背光）
        g[13][x] = CREAM["S"] if x % 6 in (3, 4) else CREAM["b"]; g[14][x] = CREAM["S"]; g[15][x] = CREAM["D"]
    for y in range(5, 11):                                       # 主體：上半偏亮、下半偏暗的柔和簇（左右對稱）
        for x in range(16):
            g[y][x] = (CREAM["L"] if y == 5 and x % 8 in (2, 3, 4, 5) else
                       CREAM["L"] if y == 6 and x % 8 in (3, 4) else
                       CREAM["b"] if y == 9 and x % 8 in (0, 1, 6, 7) else
                       CREAM["b"] if y == 10 and x % 8 in (1, 2, 5, 6) else CREAM["B"])
    for bx in (3, 11):                                           # 藍螺栓 2×2：上排亮、下排暗（成對，無孤兒）
        g[7][bx] = BLUE["L"]; g[7][bx + 1] = BLUE["L"]
        g[8][bx] = BLUE["S"]; g[8][bx + 1] = BLUE["S"]
    for x in range(16):
        g[0][x] = CREAM["W"]; g[15][x] = CREAM["D"]
    for y in range(16):
        g[y][0] = g[y][0] if y in (0, 15) else (CREAM["L"] if y < 8 else g[y][0])
        g[y][15] = CREAM["S"] if 1 <= y <= 14 else g[y][15]
    return {"": g}


@tex("garden_rail_side", "chiseled")
def _():
    """欄杆側面。模型的框高 5 px，取 v 0–5 這段：上緣亮線、白色主體、一道凹槽、下緣陰影。"""
    g = panel(CREAM)
    for x in range(1, 15):
        g[1][x] = CREAM["W"]; g[2][x] = CREAM["L"]; g[3][x] = CREAM["B"]; g[4][x] = CREAM["S"]   # 上段 5 px：給框用
        g[8][x] = CREAM["S"]; g[9][x] = CREAM["L"]                # 下段一道凹槽（上緣陰影、下緣受光）
    return {"": g}


@tex("garden_dome_side", "planks")
def _():
    """圓頂側面（16 邊形每面只看得到最左 ~4 px，所以只用橫向條帶）：上兩帶白殼，下兩帶藍色底座；每帶最下一行最暗。"""
    rows = [["W", "L", "B", "S"], ["L", "B", "b", "S"], ["L", "B", "b", "S"], ["B", "b", "S", "D"]]
    g = blank()
    for band in range(4):
        pal = CREAM if band < 2 else BLUE
        for j, k in enumerate(rows[band]):
            for x in range(16):
                kk = k
                if k == "B" and (x + band * 5) % 7 in (0, 1):   # 微差簇（2 px）
                    kk = "b"
                g[band * 4 + j][x] = pal[kk]
    return {"": g}


@tex("garden_dome_front", "chiseled", glow=True)
def _():
    """投放器正面：米白面板；上方深色凹口（凹：左上暗）裡一個萊姆綠齒輪圖示；下方藍帶上一個深色向上箭頭。"""
    g = panel(CREAM)
    glow = blank()
    def recess(x, y, d):
        tt = (x + 0.5 - 8) + (y + 0.5 - 6.5)
        return NAVY["O"] if tt < -2 else NAVY["D"] if tt < 2 else NAVY["S"] if tt < 4 else NAVY["B"]   # 凹：右下內壁受光
    disc(g, 8, 6.5, 4.6, recess)
    def ring(x, y, d):
        tt = (x + 0.5 - 8) + (y + 0.5 - 6.5)
        return LIME["W"] if tt < -2.5 else LIME["L"] if tt < -1 else LIME["B"] if tt < 1.5 else LIME["S"]
    disc(g, 8, 6.5, 3.0, ring, ring=1.8)
    disc(glow, 8, 6.5, 3.0, ring, ring=1.8)
    for (x, y) in ((7, 2), (8, 2), (11, 6), (11, 7), (4, 6), (4, 7)):   # 齒輪的齒（上、左、右；下方不放，免得和箭頭連成鑰匙孔）
        g[y][x] = LIME["B"]; glow[y][x] = LIME["B"]
    for x in range(2, 14):
        g[11][x] = CREAM["B"]                                    # 凹口和藍帶之間留 1 px 米白間隔
    for y in range(12, 14):                                      # 藍帶
        for x in range(2, 14):
            g[y][x] = BLUE["L"] if y == 12 else BLUE["S"]
    for x, y in ((7, 12), (8, 12), (6, 13), (7, 13), (8, 13), (9, 13)):   # 小小的向上箭頭（深色）
        g[y][x] = NAVY["D"]
    return {"": g, "_glow": glow}


@tex("garden_dome_top", "chiseled")
def _():
    """圓頂頂蓋：米白面板＋一圈圓形接縫（凹：上半陰影、下半受光），強調圓頂；黃燈改成模型上的 3D 小圓燈（lamp_yellow）。"""
    g = panel(CREAM)
    def seam(x, y, d):
        tt = (x + 0.5 - 8) + (y + 0.5 - 8)
        return CREAM["S"] if tt < 0 else CREAM["L"]
    disc(g, 8, 8, 5.2, seam, ring=4.2)
    return {"": g}


@tex("lamp_yellow", "chiseled", glow=True)
def _():
    """黃色燈罩（3D 小圓燈用；小燈的每一面從中央取小窗）：亮核在左上、往右下漸暗，1 px 斜面外框。"""
    g = blank()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x + 0.5 - 6.5, y + 0.5 - 6.5)            # 亮核偏左上
            k = "W" if d < 2.5 else "L" if d < 5 else "B" if d < 8 else "b" if d < 10 else "S"
            if (x // 2 + y // 2) % 2 == 0 and k in ("L", "B", "b"):          # 2×2 的稜面微差簇（燈罩的切面）
                k = {"L": "W", "B": "L", "b": "B"}[k] if (x // 2) % 2 == 0 else {"L": "B", "B": "b", "b": "S"}[k]
            g[y][x] = YEL[k]
    for i in range(16):
        g[0][i] = YEL["W"]; g[i][0] = YEL["W"]; g[15][i] = YEL["D"]; g[i][15] = YEL["S"]
    for y in range(1, 15):                                       # 清孤兒像素（併入周圍最多的顏色）
        for x in range(1, 15):
            nb = [g[y + dy][x + dx] for dy in (-1, 0, 1) for dx in (-1, 0, 1) if dx or dy]
            if g[y][x] not in nb:
                g[y][x] = max(set(nb), key=nb.count)
    glow = [row[:] for row in g]
    return {"": g, "_glow": glow}


STONE = dict(W=H(42, 4, 91), L=H(46, 4, 85), B=H(220, 6, 76), b=H(222, 7, 72), S=H(228, 9, 63), D=H(236, 12, 53), O=H(246, 16, 42))


@tex("garden_paver", "chiseled")
def _():
    """菜園欄杆外側的淺灰地磚（SR2 原作欄杆外就是這種石板）：1 px 斜面外框＋柔和的石面像素簇。"""
    g = panel(STONE)
    for x, y in ((4, 3), (5, 3), (9, 6), (10, 6), (3, 8), (3, 9), (12, 9), (12, 10), (7, 11), (8, 11), (6, 5), (7, 5),
                 (11, 3), (12, 3), (5, 12), (6, 12), (9, 9), (9, 10), (2, 5), (2, 6), (11, 12), (12, 12), (8, 3), (8, 4)):
        g[y][x] = STONE["b"] if g[y][x] == STONE["B"] else STONE["B"]                   # 石面顆粒（2 px 簇）
    return {"": g}


# ---------------------------------------------------------------- 大型精煉爐（SR2 精煉爐：深槍灰球殼、淺灰環帶、萊姆綠煙囪、投入艙口、橘黃底座）
GUN = dict(W=H(45, 4, 80), L=H(40, 3, 68), B=H(210, 8, 55), b=H(212, 9, 51), S=H(220, 12, 43), D=H(232, 16, 34), O=H(245, 20, 25))
ORG = dict(W=H(50, 30, 99), L=H(44, 56, 98), B=H(36, 78, 96), b=H(34, 80, 92), S=H(26, 84, 84), D=H(16, 84, 71), O=H(8, 82, 56))


@tex("refinery_casing", "chiseled")
def _():
    """精煉爐外殼方塊（玩家蓋結構用）：深槍灰金屬板，1 px 斜面外框，四角 2×2 鉚釘（上暗下亮＝凹陷的螺孔），中央一道橫向接縫。"""
    g = panel(GUN)
    for x, y in ((2, 2), (12, 2), (2, 12), (12, 12)):           # 鉚釘貼著四個角（不排成眼睛）
        g[y][x] = GUN["O"]; g[y][x + 1] = GUN["O"]; g[y + 1][x] = GUN["S"]; g[y + 1][x + 1] = GUN["S"]
    for x, y in ((6, 6), (7, 6), (9, 9), (9, 10), (5, 10), (6, 10), (10, 4), (11, 4), (4, 7), (4, 8)):   # 金屬板的微差簇
        g[y][x] = GUN["b"] if g[y][x] == GUN["B"] else GUN["B"]
    return {"": g}


@tex("refinery_base_top", "chiseled")
def _():
    """精煉爐底座方塊頂面：橘黃金屬底板（SR2 圖示的底盤），四角深色螺栓。"""
    g = panel(ORG)
    for x, y in ((6, 4), (7, 4), (9, 7), (10, 7), (5, 9), (5, 10), (8, 11), (9, 11)):   # 金屬板的微差簇
        g[y][x] = ORG["b"] if g[y][x] == ORG["B"] else ORG["B"]
    for x, y in ((2, 2), (12, 2), (2, 12), (12, 12)):
        g[y][x] = GUN["D"]; g[y][x + 1] = GUN["D"]; g[y + 1][x] = GUN["S"]; g[y + 1][x + 1] = GUN["S"]
    return {"": g}


@tex("refinery_base_side", "chiseled")
def _():
    """精煉爐底座方塊側面：上 4 px 是橘黃底板的厚度，下面是深槍灰底座＋兩道通風槽。"""
    g = panel(GUN, mottle=False)
    for y in range(2, 14):
        for x in range(2, 14):
            g[y][x] = GUN["B"] if (x + y) % 5 else GUN["b"]
    for y, ks in ((0, "W"), (1, "L"), (2, "B"), (3, "S")):
        for x in range(16):
            g[y][x] = ORG[ks]
    for y0 in (7, 11):
        for x in range(4, 12):
            g[y0 - 1][x] = GUN["S"]; g[y0][x] = GUN["O"]; g[y0 + 1][x] = GUN["L"]
    for y in range(4, 16):
        g[y][15] = GUN["S"] if y < 15 else GUN["O"]
    return {"": g}


@tex("refinery_terminal_front", "chiseled", glow=True)
def _():
    """精煉爐終端（＝現有的 refinery 方塊）正面：和組成後的精煉爐同一套語言——組成後這一格就是投入艙口，
    所以照艙口畫：深槍灰面板、上緣橘色護唇、中間萊姆綠凸環＋深色投入孔（比艙口小一號）、下方兩角綠色指示燈；
    另外在護唇下加一條青色狀態燈條，表示這是終端。"""
    g = panel(GUN)
    glow = blank()
    for x in range(1, 15):                                       # 橘色護唇（同艙口）
        g[1][x] = ORG["W"] if x < 6 else ORG["L"]; g[2][x] = ORG["B"]; g[3][x] = ORG["S"]
    for x in range(5, 11):                                       # 青色狀態燈條
        g[5][x] = CYAN["L"]; glow[5][x] = CYAN["L"]
        g[6][x] = CYAN["B"]; glow[6][x] = CYAN["B"]
    def ring(x, y, d):
        tt = (x + 0.5 - 8) + (y + 0.5 - 10.5)
        return LIME["W"] if tt < -2.5 else LIME["L"] if tt < -0.5 else LIME["B"] if tt < 1.5 else LIME["S"]
    disc(g, 8, 10.5, 3.6, ring, ring=2.0)
    disc(glow, 8, 10.5, 3.6, ring, ring=2.0)
    disc(g, 8, 10.5, 2.0, lambda x, y, d: GUN["O"] if (x + y) < 17 else GUN["D"])
    for x, y in ((2, 13), (3, 13), (12, 13), (13, 13)):          # 下方兩角綠色指示燈（同艙口）
        g[y][x] = LIME["L"]; glow[y][x] = LIME["L"]
    return {"": g, "_glow": glow}


@tex("refinery_shell", "planks")
def _():
    """組成後的球殼（16 邊形每面只看得到 ~6–9 px，所以只用橫向條帶）：深槍灰金屬板，每帶最下一行是接縫。"""
    rows = [["W", "L", "B", "S"], ["L", "B", "b", "S"], ["L", "B", "b", "D"], ["B", "b", "S", "D"]]
    g = blank()
    for band in range(4):
        for j, k in enumerate(rows[band]):
            for x in range(16):
                kk = k
                if k in ("B", "b") and (x + band * 5) % 7 in (0, 1):
                    kk = "b" if k == "B" else "B"
                g[band * 4 + j][x] = GUN[kk]
    for band in range(4):                                       # 鉚釘（2 px，錯開）
        x = (band * 7 + 3) % 14
        g[band * 4 + 1][x] = GUN["D"]; g[band * 4 + 1][x + 1] = GUN["D"]
    return {"": g}


@tex("refinery_hatch", "chiseled", glow=True)
def _():
    """投入艙口（送進物品的地方）：深槍灰艙門、上緣橘色護唇、中央萊姆綠凸環＋深色投入孔＋內圈小綠環、門上兩顆綠色指示燈。"""
    g = panel(GUN)
    glow = blank()
    for x in range(1, 15):
        g[1][x] = ORG["W"] if x < 6 else ORG["L"]; g[2][x] = ORG["B"]; g[3][x] = ORG["S"]
    def ring(x, y, d):
        tt = (x + 0.5 - 8) + (y + 0.5 - 9.5)
        return LIME["W"] if tt < -3 else LIME["L"] if tt < -1 else LIME["B"] if tt < 2 else LIME["S"]
    disc(g, 8, 9.5, 4.6, ring, ring=3.0)
    disc(glow, 8, 9.5, 4.6, ring, ring=3.0)
    def hole(x, y, d):
        tt = (x + 0.5 - 8) + (y + 0.5 - 9.5)
        return GUN["O"] if tt < -1 else GUN["D"]
    disc(g, 8, 9.5, 3.0, hole)
    disc(g, 8, 9.5, 1.6, lambda x, y, d: LIME["B"], ring=0.6)
    disc(glow, 8, 9.5, 1.6, lambda x, y, d: LIME["B"], ring=0.6)
    for x, y in ((2, 13), (3, 13), (12, 13), (13, 13)):          # 兩顆綠色指示燈放在下方兩角（放上方會和圓環排成一張臉）
        g[y][x] = LIME["L"]; glow[y][x] = LIME["L"]
    return {"": g, "_glow": glow}


# ---------------------------------------------------------------- 晶粉收購攤（村莊市集風格＋SR2 晶粉市場）
SPR = dict(W=H(40, 48, 63), L=H(36, 54, 54), B=H(33, 58, 46), b=H(33, 57, 42), S=H(28, 64, 34), D=H(22, 72, 26), O=H(16, 78, 17))   # 以原版 spruce_planks（H30–36、V33–53）為基準
CHALK = dict(L=H(152, 26, 38), B=H(162, 34, 29), b=H(164, 28, 26), S=H(170, 40, 18), D=H(174, 42, 14))     # 墨綠黑板
CHK = dict(W=H(60, 6, 92), L=H(150, 10, 80))                                                                 # 粉筆白
EMR = dict(W=H(128, 14, 99), L=H(134, 47, 96), B=H(140, 80, 82), S=H(148, 88, 62), D=H(156, 90, 44))       # 以原版 item/emerald 為基準
PLP = dict(W=H(345, 20, 99), L=H(338, 42, 99), B=H(330, 58, 90), S=H(322, 64, 78))                         # 粉紅晶粉


PAPER = dict(W=H(50, 14, 95), L=H(48, 20, 90), B=H(38, 28, 84), b=H(36, 30, 81), S=H(22, 38, 73), D=H(14, 44, 63))  # 羊皮紙（原版 item/paper 的暖白）
INK = dict(B=H(18, 72, 22), L=H(22, 60, 32))                                                                 # 墨水（深棕黑，不是純黑）
RED = dict(L=H(6, 66, 86), B=H(2, 74, 72), S=H(354, 78, 56))                                                 # 跌價箭頭


@tex("market_chalk_tile", "chiseled")
def _():
    """價格看板的一格：2 px 雲杉木框＋墨綠黑板（淡淡的粉筆擦痕簇）。
    版面（BER 疊上，不畫在貼圖上）：上方 x5–10、y2–7 晶粉圖示；下方 y9–13、x3–13 粉筆數字「價格＋漲跌箭頭」（market_digits 小字）。"""
    g = blank(CHALK["B"])
    for i in range(16):
        g[0][i] = SPR["W"]; g[i][0] = SPR["W"]; g[1][i] = SPR["L"]; g[i][1] = SPR["L"]
        g[15][i] = SPR["O"]; g[i][15] = SPR["D"]; g[14][i] = SPR["S"]; g[i][14] = SPR["S"]
    g[0][15] = SPR["B"]; g[15][0] = SPR["B"]; g[1][14] = SPR["B"]; g[14][1] = SPR["S"]; g[1][15] = SPR["S"]; g[15][1] = SPR["S"]
    for y in range(2, 14):                                       # 黑板：上方偏亮、下方偏暗的柔和簇
        for x in range(2, 14):
            g[y][x] = CHALK["L"] if y < 4 and x % 5 in (1, 2, 3) else CHALK["S"] if y > 11 and x % 4 in (0, 1) else CHALK["B"]
    for x, y in ((3, 6), (4, 6), (11, 5), (12, 5), (3, 8), (4, 8), (11, 8), (12, 8), (7, 8), (8, 8), (5, 10), (6, 10), (9, 11), (10, 11),
                 (3, 12), (3, 13), (12, 11), (12, 12), (7, 13), (8, 13), (2, 4), (2, 5), (13, 6), (13, 7)):
        g[y][x] = CHALK["b"]                                     # 粉筆擦痕（2 px 簇，避開圖示與數字的位置）
    return {"": g}


@tex("market_sign", "chiseled")
def _():
    """價格牌（獨立方塊）：1 px 雲杉木框＋羊皮紙。
    版面：上方 y2–8 留給大字價格（market_digits 大字 5×7，BER 疊上，最多 2 位數）；
    下方一行「晶粉圖示（x2–5、y10–13，BER 疊上）▸ 翡翠（畫在貼圖上）」＝ 1 顆晶粉換幾顆綠寶石。"""
    g = blank(PAPER["B"])
    for y in range(2, 14):                                       # 羊皮紙：上亮下暗的柔和簇（2 px 以上）
        for x in range(2, 14):
            m_ = min(x, 15 - x)
            g[y][x] = PAPER["L"] if y < 6 and (m_ // 2 + y) % 3 == 0 else PAPER["b"] if y > 7 and (m_ // 2 + y) % 3 != 1 else PAPER["B"]
    for i in range(1, 15):                                       # 紙面凹在框裡：上、左內緣陰影；下、右內緣受光
        g[1][i] = PAPER["S"]; g[i][1] = PAPER["S"]; g[14][i] = PAPER["L"]; g[i][14] = PAPER["L"]
    g[14][1] = PAPER["S"]; g[1][14] = PAPER["S"]
    for i in range(16):                                          # 木框用雲杉的中、暗階（和紙面明度差 > 22%，色階不會串在一起）
        g[0][i] = SPR["B"]; g[i][0] = SPR["B"]; g[15][i] = SPR["D"]; g[i][15] = SPR["D"]
    g[0][15] = SPR["S"]; g[15][0] = SPR["S"]; g[15][15] = SPR["O"]; g[15][14] = SPR["O"]; g[14][15] = SPR["O"]
    for i in (3, 4, 9, 10):                                      # 框上的木紋微差（2 px 簇）
        g[0][i] = SPR["b"]; g[i][0] = SPR["b"]
    for x, y in ((6, 11), (7, 12), (6, 13)):                     # 墨水小箭頭 ▸
        g[y][x] = INK["L"]
    g[12][6] = INK["L"]
    GEM = [".LLL.", "LLBBS", "BBBSS", ".SSDD"]                   # 小翡翠（切割寶石剪影，左上亮、右下暗），佔 x 9–13、y 10–13
    for y, row in enumerate(GEM):
        for x, ch in enumerate(row):
            if ch != ".":
                g[10 + y][9 + x] = EMR[ch]
    return {"": g}


# ---------------------------------------------------------------- 價格數字字型（BER 用）
SMALL = {   # 3×5
    "0": ["###", "#.#", "#.#", "#.#", "###"], "1": [".#.", "##.", ".#.", ".#.", "###"], "2": ["##.", "..#", ".#.", "#..", "###"],
    "3": ["##.", "..#", ".#.", "..#", "##."], "4": ["#.#", "#.#", "###", "..#", "..#"], "5": ["###", "#..", "##.", "..#", "##."],
    "6": [".##", "#..", "###", "#.#", "###"], "7": ["###", "..#", ".#.", ".#.", ".#."], "8": ["###", "#.#", "###", "#.#", "###"],
    "9": ["###", "#.#", "###", "..#", "##."], "up": [".#.", "###", ".#.", ".#.", ".#."], "down": [".#.", ".#.", ".#.", "###", ".#."],
    "flat": ["...", "...", "###", "...", "..."], "plus": ["...", ".#.", "###", ".#.", "..."],
}
BIG = {     # 5×7
    "0": [".###.", "##.##", "##.##", "##.##", "##.##", "##.##", ".###."], "1": ["..##.", ".###.", "..##.", "..##.", "..##.", "..##.", ".####"],
    "2": [".###.", "##.##", "...##", "..##.", ".##..", "##...", "#####"], "3": ["####.", "...##", "...##", ".###.", "...##", "...##", "####."],
    "4": ["...##", "..###", ".####", "##.##", "#####", "...##", "...##"], "5": ["#####", "##...", "####.", "...##", "...##", "##.##", ".###."],
    "6": [".###.", "##...", "####.", "##.##", "##.##", "##.##", ".###."], "7": ["#####", "...##", "..##.", "..##.", ".##..", ".##..", ".##.."],
    "8": [".###.", "##.##", "##.##", ".###.", "##.##", "##.##", ".###."], "9": [".###.", "##.##", "##.##", ".####", "...##", "...##", ".###."],
}
ORDER = ["0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "up", "down", "flat", "plus"]


def digit_sheet():
    """64×32：y0–7 粉筆小字（3×5，每格 4×8，字在格內 (0,1)）、y8–15 墨水小字、y16–23 墨水大字（5×7，每格 6×8，字在 (0,0)）、y24–31 粉筆大字。
    粉筆字：主體 CHK W，最下一列 CHK L（粉筆往下變淡）；墨水字：主體 INK B，最上一列 INK L。箭頭：漲＝翡翠綠、跌＝紅、持平＝字色。"""
    g = [[(0, 0, 0, 0)] * 64 for _ in range(32)]
    def put(glyph, ox, oy, main, soft, soft_row):
        for y, row in enumerate(glyph):
            for x, ch in enumerate(row):
                if ch == "#":
                    g[oy + y][ox + x] = soft if y == soft_row else main
    for i, k in enumerate(ORDER):
        gl = SMALL[k]
        if k == "up":
            put(gl, i * 4, 1, EMR["L"], EMR["W"], 0); put(gl, i * 4, 9, EMR["S"], EMR["B"], 0)
        elif k == "down":
            put(gl, i * 4, 1, RED["L"], RED["B"], 4); put(gl, i * 4, 9, RED["B"], RED["S"], 4)
        else:
            put(gl, i * 4, 1, CHK["W"], CHK["L"], 4); put(gl, i * 4, 9, INK["B"], INK["L"], 0)
    for i, k in enumerate(ORDER[:10]):
        put(BIG[k], i * 6, 16, INK["B"], INK["L"], 0)
        put(BIG[k], i * 6, 24, CHK["W"], CHK["L"], 6)
    return g


def save_any(name, g, d=OUT):
    im = Image.new("RGBA", (len(g[0]), len(g)))
    for y, row in enumerate(g):
        for x, c in enumerate(row):
            im.putpixel((x, y), c)
    d.mkdir(parents=True, exist_ok=True)
    im.save(d / f"{name}.png")
    return im


def glyph(sheet, k, big, ink):
    """從字型表取一個字（回傳 RGBA 小圖）。"""
    i = ORDER.index(k)
    if big:
        return sheet.crop((i * 6, 16 if ink else 24, i * 6 + 5, (16 if ink else 24) + 7))
    return sheet.crop((i * 4, (8 if ink else 0) + 1, i * 4 + 3, (8 if ink else 0) + 6))


def examples(sheet):
    """預覽用合成圖（BER 實際畫出來的樣子；不放進資源）：4× 放大，晶粉圖示用專案現有的物品貼圖。"""
    exd = HERE / "textures" / "examples"
    item = ROOT / "src/main/resources/assets/mcslime/textures/item"
    Z = 4
    def compose(base, parts, icon, icon_box):
        im = Image.open(OUT / f"{base}.png").convert("RGBA").resize((16 * Z, 16 * Z), Image.NEAREST)
        x0, y0, sz = icon_box
        ic = Image.open(item / f"{icon}.png").convert("RGBA").resize((sz * Z, sz * Z), Image.NEAREST if sz * Z % 16 == 0 else Image.LANCZOS)
        im.alpha_composite(ic, (x0 * Z, y0 * Z))
        for gl, x, y in parts:
            im.alpha_composite(gl.resize((gl.width * Z, gl.height * Z), Image.NEAREST), (x * Z, y * Z))
        return im
    exd.mkdir(parents=True, exist_ok=True)
    for name, icon, price, trend in (("pink", "pink_plort", "12", "up"), ("honey", "honey_plort", "5", "down"), ("puddle", "puddle_plort", "14", "flat")):
        # 看板：價格靠右對齊到 x 9，箭頭在 x 11–13
        parts, x = [], 9 - 4 * (len(price) - 1) - 2
        for ch in price:
            parts.append((glyph(sheet, ch, False, False), x, 9)); x += 4
        parts.append((glyph(sheet, trend, False, False), 11, 9))
        compose("market_chalk_tile", parts, icon, (5, 2, 6)).save(exd / f"board_{name}.png")
        # 價格牌：大字置中
        w = 6 * len(price) - 1
        x = 8 - (w + 1) // 2
        parts = []
        for ch in price:
            parts.append((glyph(sheet, ch, True, True), x, 2)); x += 6
        compose("market_sign", parts, icon, (2, 10, 4)).save(exd / f"sign_{name}.png")


def main():
    for name, (kind, glow, fn) in TEX.items():
        for suf, g in fn().items():
            save(name + suf, g)
    sheet = save_any("market_digits", digit_sheet())
    examples(sheet)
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
    r = subprocess.run([sys.executable, "-I", str(audit), str(OUT / "market_digits.png"), "--kind", "overlay", "--out", str(prev)], capture_output=True, text=True)
    print(("❌" if r.returncode else "✅") + " market_digits (overlay，字型表只看色彩規則)" + "".join("\n     " + l for l in r.stdout.splitlines() if "❌" in l or "⚠️" in l))
    print("FAILED" if bad else "ALL PASS (no ❌)")


if __name__ == "__main__":
    main()
