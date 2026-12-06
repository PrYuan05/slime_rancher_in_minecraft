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


def mix(c1, c2, f):
    f = clamp(f, 0.0, 1.0)
    return tuple(round(a + (b - a) * f) for a, b in zip(c1, c2))


def smoothstep(e0, e1, x):
    t = clamp((x - e0) / (e1 - e0), 0.0, 1.0)
    return t * t * (3 - 2 * t)


def tone(R, t):
    """連續光影（使用者回饋：不要跳色）：t 0 亮 → 1 暗，沿色階 light → main → shadow → core 平滑內插。
    色階本身已經做了色相偏移（亮部往黃、暗部往藍紫），內插時色相也跟著平順轉。"""
    stops = [R[1], R[2], R[3], R[4]]
    u = clamp(t, 0, 0.999) * 2.4                                    # 大面只用到 light→shadow 之間，core 只在最暗處帶到一點
    i = int(u)
    return mix(stops[i], stops[i + 1], u - i)


def shade_species(sp, pos, nrm, rim, shell):
    """回傳 (rgb, alpha)。所有花紋都用柔邊（smoothstep）跟底色混合，只有 Twin 保留硬分色。"""
    x, y, z = pos                                                  # 臉在 −z（north 面，SlimeFace 錨點 z = −4.8），背在 +z
    Rm = RAMPS[sp]
    t = level(pos, nrm)
    base = tone(Rm, t)
    a = (max(230, ALPHA.get(sp, 150)) if rim else ALPHA.get(sp, 150)) if shell else 255
    if not shell:                                                  # 內核：比外殼暗一點、不透明
        if sp == "sloomber":
            u = clamp((y - 1) / 8, 0, 1)
            return mix(tone(SLOOM_PINK, t + 0.2), tone(SLOOM_MID, t + 0.2), smoothstep(0.2, 0.8, u)), 255
        return tone(Rm, t * 0.6 + 0.35), 255
    dark = tone(Rm, min(1.0, t + 0.38))                            # 同色相的深一階（花紋用，不換色相）
    if sp == "tabby":                                              # 虎斑：柔邊條紋（中心深、兩側漸淡）
        if y > 6.0 and z > -3.5:
            ph = ((x + 6) % 3.2) / 3.2
            w = 1 - smoothstep(0.0, 0.22, abs(ph - 0.15))
            base = mix(base, dark, w * smoothstep(6.0, 7.5, y))
    elif sp == "boom":                                             # 爆炸：裂紋是硬邊的亮黃線（使用者：不要漸變），焦痕區硬邊暗一階
        cell, edge = voronoi(nrm, BOOM_SEEDS)
        if edge < 0.045:
            base = H(50, 66, 99)
        elif cell % 3 == 0:
            base = dark
    elif sp in ("hunter", "ringtail"):                             # 眼罩帶：邊緣往身體色漸淡
        w = smoothstep(5.4, 6.4, y) * (1 - smoothstep(8.2, 9.2, y)) * (1 - smoothstep(-0.5, 1.5, z))
        base = mix(base, tone(Rm, 0.95) if sp == "ringtail" else mix(dark, Rm[5], 0.5), w)
        if sp == "ringtail":
            m_ = (1 - smoothstep(4.5, 5.8, y)) * (1 - smoothstep(-4.5, -2.5, z)) * (1 - smoothstep(2.5, 4.0, abs(x)))
            base = mix(base, Rm[1], m_)
    elif sp == "angler":                                           # 淺色肚子（往下漸亮）
        base = mix(base, Rm[1], (1 - smoothstep(3.0, 6.0, y)) * (1 - smoothstep(-3.5, -0.5, z)) * 0.8)
    elif sp == "quantum":                                          # 頭頂漩渦：柔邊琥珀
        if nrm[1] > 0.3:
            ang = math.atan2(z, x)
            r = math.hypot(x, z)
            ph = ((ang + r * 0.9) % (2 * math.pi)) / (2 * math.pi)
            w = (1 - smoothstep(0.0, 0.12, abs(ph - 0.11))) * smoothstep(0.3, 0.7, nrm[1])
            base = mix(base, H(36, 76, 74), w)
    elif sp == "dervish":                                          # 行星帶：中心深、上下漸淡
        w = max(1 - smoothstep(0.0, 0.9, abs(y - 4.0)), 1 - smoothstep(0.0, 0.8, abs(y - 8.5)))
        base = mix(base, dark, w * 0.85)
    elif sp == "saber":                                            # 正面下半一大塊圓的深褐口吻（像河馬臉，使用者截圖），邊緣柔和融進奶油色身體
        e = math.hypot(x / 4.6, (y - 4.6) / 3.2)
        m_ = (1 - smoothstep(0.85, 1.15, e)) * (1 - smoothstep(-4.6, -2.2, z))
        base = mix(base, tone(SABER_MUZZLE, t), m_)
    elif sp == "twin":                                             # 雙子：唯一保留硬分色的（使用者指定）
        # 紅藍交界從觀看者的右上經過嘴巴到左下（嘴在臉空間 (1.3, −0.6) → 身體 x = −1.3、y = 5.4）；
        # 交界的左上側（觀看者左＝身體 +x）是藍色。交界有一點 S 形彎曲（像 SR2 的漩渦），並有一道淡色亮線。
        k = 1.25
        d = (y - 5.4) + k * (x + 1.3) + 0.9 * math.sin((y - 5.4) * 0.55)
        if d > 0.55:
            base = tone(TWIN_BLUE, t)
            if 0.55 < d < 1.6 and nrm[2] < 0:                      # 藍色區邊緣一道淺藍（漩渦的內圈）
                base = mix(base, TWIN_BLUE[1], 0.6)
        elif d > -0.15:
            base = TWIN_BLUE[0]
    elif sp == "mosaic":                                           # 馬賽克：每片碎片一個顏色、硬邊（使用者：不要漸變），接縫淡藍白
        cell, edge = voronoi(nrm, MOSAIC_SEEDS)
        if edge < 0.06:
            base = (200, 222, 240)
        else:
            base = tone(MOSAIC_TINTS[cell % len(MOSAIC_TINTS)], t)
    elif sp == "sloomber":                                         # 下粉 → 中紫 → 上藍，連續漸層
        u = clamp((y - 1.5) / 9.5, 0, 1)
        lo, mid, hi = tone(SLOOM_PINK, t), tone(SLOOM_MID, t), base
        base = mix(lo, mid, smoothstep(0.0, 0.5, u)) if u < 0.5 else mix(mid, hi, smoothstep(0.5, 1.0, u))
    elif sp == "fire":                                             # 下緣往橘漸變（火光反射）
        base = mix(base, H(20, 84, 94), 1 - smoothstep(1.5, 5.0, y))
    elif sp == "cotton":                                           # 棉花：柔和奶油胸口柔光＋下緣暖蜜桃絨毛陰影（不偏灰泥）
        belly = (1 - smoothstep(2.2, 6.2, y)) * (1 - smoothstep(-4.8, -1.0, z)) * (1 - smoothstep(2.2, 5.0, abs(x)))
        base = mix(base, hexrgb("#FCE5A4"), belly * 0.42)
        low_warm = (1 - smoothstep(0.4, 3.2, y))
        base = mix(base, hexrgb("#D89D4C"), low_warm * 0.25)
    return base, a


# 各種的色階（多數照 slime_specs.json；審核後要改色的在這裡覆寫）
RAMPS = {sp: ramp_of(sp) for sp in SPECS}
RAMPS["tabby"] = ramp_hsv(204, 14, 78)                             # 略微拉開明度跨度（>= 0.27），保留銀灰虎斑質感
# 棉花：依 SR2 官方色 #ECC473 搭配 SLYNYRD 暖奶油蜂蜜曲線（高光柔奶黃、暗部轉暖焦糖琥珀，絕不灰暗髒泥）
RAMPS["cotton"] = [hexrgb(c) for c in ("#FFF7D6", "#FCE09A", "#EFC572", "#D6A04E", "#B87D38", "#8C5826")]
RAMPS["fire"] = ramp_hsv(358, 84, 90)                              # 實心紅色果凍
RAMPS["yolky"] = ramp_hsv(46, 82, 98)                              # 亮黃蛋黃
RAMPS["saber"] = ramp_hsv(44, 20, 90)                              # SR2 遊戲內：奶油色身體（使用者截圖），口吻才是深褐色
SABER_MUZZLE = ramp_hsv(28, 46, 56)
RAMPS["crystal"] = ramp_hsv(232, 38, 94)                           # 淡藍紫半透明（規格色盤太深）
RAMPS["twin"] = ramp_hsv(340, 48, 99)                              # SR2 遊戲內實機：發光粉紅與淡青半透明雙子
TWIN_BLUE = ramp_hsv(192, 52, 99)
SLOOM_PINK = ramp_hsv(312, 34, 98)
SLOOM_MID = ramp_hsv(276, 32, 98)
MOSAIC_TINTS = [
    ramp_hsv(150, 62, 92),  # mint
    ramp_hsv(34,  78, 98),  # amber/gold
    ramp_hsv(334, 62, 96),  # magenta/rose
    ramp_hsv(194, 68, 96),  # cyan
    ramp_hsv(52,  76, 98),  # warm yellow
    ramp_hsv(256, 60, 94),  # violet
]
BOOM_SEEDS = sphere_seeds(9, 7)
_PHI = (1 + 5 ** 0.5) / 2
_ICO_RAW = [
    (-1, _PHI, 0), (1, _PHI, 0), (-1, -_PHI, 0), (1, -_PHI, 0),
    (0, -1, _PHI), (0, 1, _PHI), (0, -1, -_PHI), (0, 1, -_PHI),
    (_PHI, 0, -1), (_PHI, 0, 1), (-_PHI, 0, -1), (-_PHI, 0, 1),
]
MOSAIC_SEEDS = [tuple(c / math.sqrt(x*x + y*y + z*z) for c in (x, y, z)) for (x, y, z) in _ICO_RAW]
# 半透明程度（使用者要求評估）：照 SR2 的材質感分三級
#   不透明 255：有毛、岩石、皮革感的（Tabby、Cotton、Rock、Hunter、Ringtail、Saber、Batty、Boom、Dervish、Tangle、Angler、Flutter）
#   半透明 195-205：發光或柔軟果凍感，但要看得出顏色與花紋的（Fire、Rad、Phosphor、Sloomber、Yolky 的蛋黃、Twin 遊戲內發光粉青）
#   透明 130：玻璃／水晶／量子這種「看得到裡面」本身就是特徵的（Crystal、Mosaic、Quantum）
#   Pink／Honey／Puddle 照原本的手繪貼圖（約 115），不在這裡處理。
OPAQUE = {"tabby", "cotton", "rock", "hunter", "ringtail", "saber", "batty", "boom", "dervish", "tangle", "angler", "flutter"}
SEMI = {"fire", "rad", "phosphor", "sloomber", "yolky", "twin"}
CLEAR = {"crystal", "mosaic", "quantum"}
ALPHA = {**{k: 255 for k in OPAQUE}, **{k: 205 for k in SEMI}, **{k: 130 for k in CLEAR}, "twin": 182}

SKIP = {"pink", "honey", "puddle", "tarr", "boom"}               # boom：使用者決定用 Antigravity 原本的裂紋貼圖


def paint(sp, old):
    im = Image.new("RGBA", (64, 64))                                # 從空白開始（沒用到的 texel 保持透明）
    for shell in (True, False):
        for tu, tv, pos, nrm, rim, d in texels(shell):
            rgb, a = shade_species(sp, pos, nrm, rim, shell)
            im.putpixel((tu, tv), tuple(rgb) + (a,))
    # 依原版生物色數標準（8~48 色）做無抖動中位切分量化，同時完整保留原始 alpha 透明通道
    max_cols = 36 if sp in ("mosaic", "sloomber", "twin") else 24
    mask_pts = [(x, y, im.getpixel((x, y))) for y in range(64) for x in range(64) if im.getpixel((x, y))[3] > 0]
    if mask_pts:
        strip = Image.new("RGB", (len(mask_pts), 1))
        for idx, (_, _, px) in enumerate(mask_pts):
            strip.putpixel((idx, 0), px[:3])
        q = strip.quantize(colors=max_cols, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE).convert("RGB")
        for idx, (x, y, px) in enumerate(mask_pts):
            r, g, b = q.getpixel((idx, 0))
            im.putpixel((x, y), (r, g, b, px[3]))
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
