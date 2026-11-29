"""史萊姆身體貼圖（64×64）：用 3D 位置畫，花紋跨面連續

問題：原本的身體貼圖是一面一面畫的（north/south/east/west/up/down 各自一塊），但身體是圓角果凍，
面與面之間是圓滑相接的，所以條紋、裂紋、分色在面的邊界上會斷掉，看起來像六面體。

做法：照 `SlimeBodyMesh.buildBase` 的貼圖配置與 `roundPoint`，算出每個 texel 落在圓角身體上的 3D 位置與法線，
在 3D 空間裡畫花紋（漸層、條紋、裂紋、新月分色、玻璃碎片、漩渦），再量化到這種史萊姆的色階（保持像素風）。
外殼（shell）是半透明果凍：中間透明度照 Pink 的手繪原圖（約 115），每面最外圈 1 px 較不透明（約 230，輪廓）；
內核（core）不透明、色調較深。

用法：python3 docs/art_spec_v7/slime_tex/paint_slime_textures.py [--install]
  預設輸出到 docs/art_spec_v7/slime_tex/out/ 與對照圖；--install 寫進 textures/entity/slime/。
  Pink／Honey／Puddle（手繪原圖）與 Tarr 不重畫。
"""
from __future__ import annotations

import colorsys
import json
import math
import sys
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
DST = ROOT / "src/main/resources/assets/mcslime/textures/entity/slime"
SPECS = json.loads((HERE.parent / "slime_specs.json").read_text(encoding="utf-8"))["species"]
INSTALL = "--install" in sys.argv

# ---- 與 SlimeBodyMesh.java 相同的常數
GRID_SHELL = [0, 1, 2.5, 4, 6, 8, 9.5, 11, 12]
GRID_CORE = [0, 1, 2, 3, 4, 5, 6, 7, 8]
RADII_SHELL = (3.5, 5.0, 2.5)
RADII_CORE = (3.0, 3.5, 2.0)
SHELL_FRAME = [(0, 0), (12, 0), (24, 0), (36, 0), (48, 0), (0, 24)]
SHELL_FULL = [(1, 13), (13, 13), (25, 13), (37, 13), (49, 13), (13, 25)]
CORE_FRAME = [(0, 40), (8, 40), (16, 40), (24, 40), (32, 40), (40, 40)]
CORE_FULL = [(1, 49), (9, 49), (17, 49), (25, 49), (33, 49), (41, 49)]


def clamp(v, a, b):
    return max(a, min(b, v))


def round_point(p, lo, hi, r):
    rs, rt, rb = r
    cx, cy, cz = clamp(p[0], lo[0] + rs, hi[0] - rs), clamp(p[1], lo[1] + rb, hi[1] - rt), clamp(p[2], lo[2] + rs, hi[2] - rs)
    dx, dy, dz = p[0] - cx, p[1] - cy, p[2] - cz
    ry = rt if dy > 0 else rb
    ex, ey, ez = dx / rs, dy / ry, dz / rs
    n = math.sqrt(ex * ex + ey * ey + ez * ez)
    if n < 1e-9:
        return p, (0.0, 1.0, 0.0)
    pos = (cx + ex / n * rs, cy + ey / n * ry, cz + ez / n * rs)
    nn = (ex / n / rs, ey / n / ry, ez / n / rs)
    m = math.sqrt(sum(c * c for c in nn))
    return pos, tuple(c / m for c in nn)


def face_frame(d, lo, hi):
    x0, y0, z0 = lo
    x1, y1, z1 = hi
    return [((x1, y1, z0), (x0, y1, z0), (x1, y0, z0)), ((x0, y1, z1), (x1, y1, z1), (x0, y0, z1)),
            ((x1, y1, z1), (x1, y1, z0), (x1, y0, z1)), ((x0, y1, z0), (x0, y1, z1), (x0, y0, z0)),
            ((x0, y1, z0), (x1, y1, z0), (x0, y1, z1)), ((x0, y0, z1), (x1, y0, z1), (x0, y0, z0))][d]


def texels(shell):
    """回傳 [(tu, tv, pos, normal, rim)]：每個用得到的 texel 在身體上的位置。rim＝每面最外圈（輪廓）。"""
    lo, hi = ((-6, 0, -6), (6, 12, 6)) if shell else ((-4, 1, -4), (4, 9, 4))
    n = 12 if shell else 8
    R = RADII_SHELL if shell else RADII_CORE
    frame, full = (SHELL_FRAME, SHELL_FULL) if shell else (CORE_FRAME, CORE_FULL)
    out = []
    for d in range(6):
        f0, f1, f2 = face_frame(d, lo, hi)

        def at(a, b):
            p = tuple(f0[k] + a / n * (f1[k] - f0[k]) + b / n * (f2[k] - f0[k]) for k in range(3))
            return round_point(p, lo, hi, R)
        fu, fv = frame[d]
        for i in range(n):
            for j in range(n):
                if i in (0, n - 1) or j in (0, n - 1):
                    pos, nrm = at(i + 0.5, j + 0.5)
                    out.append((fu + i, fv + j, pos, nrm, True, d))
        cu, cv = full[d]
        for k in range(n - 2):
            for l in range(n - 2):
                pos, nrm = at(k + 1.5, l + 1.5)
                out.append((cu + k, cv + l, pos, nrm, False, d))
    return out


def hexrgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def H(h, s, v):
    r, g, b = colorsys.hsv_to_rgb((h % 360) / 360, clamp(s, 0, 100) / 100, clamp(v, 0, 100) / 100)
    return (round(r * 255), round(g * 255), round(b * 255))


def ramp_of(sp, override=None):
    """色階（亮→暗）：sheen, light, main, shadow, core, outline。可用 override 改主色（例如 Cotton 改米白）。"""
    p = SPECS[sp]["palette"]
    keys = ["sheen", "light", "main", "shadow", "core", "outline"]
    r = [hexrgb(p[k]) for k in keys]
    if override:
        r = override
    return r


def ramp_hsv(h, s, v):
    """自訂主色的 6 階（亮部往黃、暗部往藍紫）。"""
    def tw(hh, t, deg):
        d = (t - hh + 540) % 360 - 180
        return hh + clamp(d, -deg, deg)
    return [H(tw(h, 60, 14), s * 0.25, min(99, v + 14)), H(tw(h, 60, 7), s * 0.7, min(98, v + 7)), H(h, s, v),
            H(tw(h, 250, 10), s + 6, v - 12), H(tw(h, 250, 20), s + 10, v - 24), H(tw(h, 250, 28), s + 12, v - 36)]


def level(pos, nrm, bias=0.0):
    """光影（0 亮 → 1 暗）：上方亮、下方暗，左上前方再亮一點；再加 bias。"""
    L = (-0.35, 0.8, -0.48)
    lam = sum(a * b for a, b in zip(nrm, L))
    v = 0.55 - 0.45 * lam + (6 - pos[1]) * 0.02 + bias
    return clamp(v, 0, 1)


def pick(R, t):
    """t 0..1 → 色階索引（只用 light/main/shadow 三階當大面，sheen 與 core 留給點綴）。"""
    i = 1 + int(clamp(t, 0, 0.999) * 3)
    return R[min(i, 3)]


# ---------------------------------------------------------------- 3D 花紋工具
import random


def sphere_seeds(n, seed):
    rnd = random.Random(seed)
    pts = []
    for _ in range(n):
        z = rnd.uniform(-1, 1)
        t = rnd.uniform(0, 2 * math.pi)
        r = math.sqrt(1 - z * z)
        pts.append((r * math.cos(t), z, r * math.sin(t)))
    return pts


def voronoi(nrm, seeds):
    d = sorted((sum((a - b) ** 2 for a, b in zip(nrm, s)), i) for i, s in enumerate(seeds))
    return d[0][1], math.sqrt(d[1][0]) - math.sqrt(d[0][0])     # 所屬格、離邊界的距離


def shade_species(sp, pos, nrm, rim, shell):
    """回傳 (rgb, alpha)。"""
    x, y, z = pos                                                  # 臉在 −z（north 面，SlimeFace 錨點 z = −4.8），背在 +z
    Rm = RAMPS[sp]
    t = level(pos, nrm)
    base = pick(Rm, t)
    a = (max(230, ALPHA.get(sp, 150)) if rim else ALPHA.get(sp, 150)) if shell else 255
    if not shell:                                                  # 內核：較深、不透明（Sloomber 的內核跟著上藍下粉，透出來才不會像一塊方塊）
        if sp == "sloomber":
            return pick(SLOOM_PINK if y < 5 else SLOOM_MID, t), 255
        return (Rm[3] if t > 0.45 else Rm[2]), 255
    if sp == "tabby":                                              # 頭頂到背部的深色虎斑條紋（前臉乾淨）
        if y > 6.5 and z > -3.5 and (x + 6) % 3.2 < 1.0:
            base = Rm[3] if t < 0.6 else Rm[4]
    elif sp == "boom":                                             # 紅色身體＋焦黑斑塊＋發亮的黃色裂紋（3D Voronoi 邊界）
        cell, edge = voronoi(nrm, BOOM_SEEDS)
        if edge < 0.045:
            base = H(48, 70, 99)
        elif cell % 3 == 0:
            base = Rm[4]
    elif sp == "hunter":                                           # 眼睛高度的深色臉罩帶（正面）
        if 5.8 < y < 8.8 and z < 0.5:                             # 包住前半圈的臉罩
            base = Rm[5]
    elif sp == "ringtail":                                         # 浣熊眼罩（眼睛高度的深色帶）＋臉下半淺色口吻
        if 6.0 < y < 8.6 and z < 0.5:
            base = Rm[5]
        elif y < 5.5 and z < -3.5 and abs(x) < 3.5:
            base = Rm[1]
    elif sp == "angler":                                           # 淺色肚子
        if y < 5 and z < -2:
            base = Rm[1]
    elif sp == "quantum":                                          # 頭頂琥珀色漩渦
        if nrm[1] > 0.55:
            ang = math.atan2(z, x)
            r = math.hypot(x, z)
            if (ang + r * 0.9) % (2 * math.pi) < 1.4:
                base = H(36, 80, 70)
    elif sp == "dervish":                                          # 身體兩道深紫色水平帶（像行星帶）
        if 3.4 < y < 4.6 or 8.0 < y < 9.0:
            base = Rm[4]
    elif sp == "saber":                                            # 背上 3 道深色短條紋（劍齒虎紋）
        if z > 2.5 and y > 5 and (x + 6) % 3.4 < 1.0:
            base = Rm[4]
    elif sp == "twin":                                             # 紅色身體＋一側淡藍新月（3D 區域，分界一道亮線）
        d1 = sum(a * b for a, b in zip(nrm, (0.70, 0.45, -0.55)))
        d2 = sum(a * b for a, b in zip(nrm, (0.30, 0.35, -0.89)))
        crescent = d1 > 0.12 and d2 < 0.66
        if crescent:
            base = pick(TWIN_BLUE, t)
            if d1 < 0.20:
                base = TWIN_BLUE[0]
    elif sp == "mosaic":                                           # 藍色玻璃＋大片彩色碎片（每片一色）＋淡色接縫
        cell, edge = voronoi(nrm, MOSAIC_SEEDS)
        if edge < 0.08:
            base, a = (232, 246, 255), 210
        else:
            base = pick(MOSAIC_TINTS[cell % len(MOSAIC_TINTS)], t)
    elif sp == "sloomber":                                         # 上藍下粉的垂直漸層
        u = clamp((y - 2) / 9, 0, 1)
        base = pick(SLOOM_PINK if u < 0.42 else (SLOOM_MID if u < 0.7 else Rm), t)
    elif sp == "fire":                                             # 紅色果凍，下緣偏橘（火光反射）
        if y < 3.5:
            base = H(18, 86, 92)
    return base, a


# 各種的色階（多數照 slime_specs.json；審核後要改色的在這裡覆寫）
RAMPS = {sp: ramp_of(sp) for sp in SPECS}
RAMPS["cotton"] = ramp_hsv(36, 30, 90)                             # 暖米色：原本的橘褐太深、純米白又太淺（使用者回饋）
RAMPS["fire"] = ramp_hsv(358, 84, 90)                              # 實心紅色果凍
RAMPS["yolky"] = ramp_hsv(46, 82, 98)                              # 亮黃蛋黃
RAMPS["crystal"] = ramp_hsv(232, 38, 94)                           # 淡藍紫半透明（規格色盤太深）
TWIN_BLUE = ramp_hsv(212, 72, 92)
SLOOM_PINK = ramp_hsv(312, 34, 98)
SLOOM_MID = ramp_hsv(276, 32, 98)
MOSAIC_TINTS = [ramp_hsv(208, 66, 88), ramp_hsv(176, 58, 86), ramp_hsv(118, 56, 80), ramp_hsv(28, 76, 96), ramp_hsv(196, 40, 96)]
BOOM_SEEDS = sphere_seeds(9, 7)
MOSAIC_SEEDS = sphere_seeds(11, 3)
# 半透明程度（使用者要求評估）：照 SR2 的材質感分三級
#   不透明 255：有毛、岩石、皮革感的（Tabby、Cotton、Rock、Hunter、Ringtail、Saber、Batty、Boom、Dervish、Tangle、Angler、Flutter、Twin）
#   半透明 205：發光或柔軟果凍感，但要看得出顏色與花紋的（Fire、Rad、Phosphor、Sloomber、Yolky 的蛋黃）
#   透明 130：玻璃／水晶／量子這種「看得到裡面」本身就是特徵的（Crystal、Mosaic、Quantum）
#   Pink／Honey／Puddle 照原本的手繪貼圖（約 115），不在這裡處理。
OPAQUE = {"tabby", "cotton", "rock", "hunter", "ringtail", "saber", "batty", "boom", "dervish", "tangle", "angler", "flutter", "twin"}
SEMI = {"fire", "rad", "phosphor", "sloomber", "yolky"}
CLEAR = {"crystal", "mosaic", "quantum"}
ALPHA = {**{k: 255 for k in OPAQUE}, **{k: 205 for k in SEMI}, **{k: 130 for k in CLEAR}}

SKIP = {"pink", "honey", "puddle", "tarr"}


def paint(sp, old):
    im = Image.new("RGBA", (64, 64))                                # 從空白開始（沒用到的 texel 保持透明）
    for shell in (True, False):
        for tu, tv, pos, nrm, rim, d in texels(shell):
            rgb, a = shade_species(sp, pos, nrm, rim, shell)
            im.putpixel((tu, tv), tuple(rgb) + (a,))
    return im


def main():
    out = DST if INSTALL else HERE / "out"
    out.mkdir(parents=True, exist_ok=True)
    names = [s for s in SPECS if s not in SKIP]
    sheet = Image.new("RGBA", (len(names) * 132, 2 * 132), (60, 60, 70, 255))
    for i, sp in enumerate(names):
        src = DST / f"{sp}_slime.png"
        old = Image.open(src).convert("RGBA") if src.exists() else None
        new = paint(sp, old)
        new.save(out / f"{sp}_slime.png")
        if old is not None:
            sheet.alpha_composite(old.resize((128, 128), Image.NEAREST), (i * 132 + 2, 2))
        sheet.alpha_composite(new.resize((128, 128), Image.NEAREST), (i * 132 + 2, 134))
    sheet.save(HERE / "compare_old_new.png")
    print("painted", len(names), "->", out)


if __name__ == "__main__":
    main()
