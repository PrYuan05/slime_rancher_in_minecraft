"""Mosaic 史萊姆重做（v2，照使用者給的兩張實機圖）：透明珍珠虹彩玻璃磁磚殼＋裡面發光的暖色果凍。

參考（使用者提供）：
  1. 正面特寫：圓球、五／六邊形大磁磚（像足球）、白色細接縫、殼是透明珍珠白帶淡紫粉虹彩，
     裡面果凍上黃綠、下橘黃，深棕眼、深紅嘴。
  2. SR1 實機（戴領結）：一般史萊姆的圓頂身形，頭頂正中一片五邊形，周圍一圈六邊形；
     磁磚是平面刻面，殼透明帶虹彩，裡面核心發出暖黃光。

幾何：Goldberg 多面體（測地球的對偶）＝ 12 片五邊形＋其餘六邊形，頭頂朝上一片五邊形。
磁磚頂點投影到 SlimeBodyMesh 標準外殼（-6..6 × 0..12 × -6..6、圓角 3.5/5/2.5）再做同一個 deform，
所以大小、身形和一般史萊姆一樣。

用法（repo 根目錄）：
  python -I docs/art_spec_v7/slime_tex/mosaic_glass/design_mosaic.py sheet <out.jpg>
  python -I docs/art_spec_v7/slime_tex/mosaic_glass/design_mosaic.py java <freq>     # 印出 Java 用的磁磚表
"""
import colorsys
import math
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.spatial import ConvexHull

LO, HI, RAD = np.array([-6.0, 0, -6]), np.array([6.0, 12, 6]), (3.5, 5.0, 2.5)
SAG0, SAG_K, FOOT_H, FOOT_W, FOOT_PRESS = 0.18, 1.2, 0.08, 0.04, 0.6
DOME_H, DOME_IN, DOME_UP, VOL = 0.65, 0.07, 0.9, 0.5
CENTER = np.array([0, 6.0, 0])


def clamp(v, a, b):
    return a if v < a else b if v > b else v


def smooth(e0, e1, x):
    t = clamp((x - e0) / (e1 - e0), 0, 1)
    return t * t * (3 - 2 * t)


def round_point(p):
    rs, rt, rb = RAD
    c = np.array([clamp(p[0], LO[0] + rs, HI[0] - rs), clamp(p[1], LO[1] + rb, HI[1] - rt), clamp(p[2], LO[2] + rs, HI[2] - rs)])
    d = p - c
    ry = rt if d[1] > 0 else rb
    e = np.array([d[0] / rs, d[1] / ry, d[2] / rs])
    n = np.linalg.norm(e)
    return p.copy() if n < 1e-9 else c + e / n * np.array([rs, ry, rs])


def to_shell(d, k=1.0):
    """單位方向 → 標準外殼表面上的點（k < 1 = 往中心縮，給內部果凍用）。"""
    d = d / np.abs(d).max()
    p = round_point(CENTER + d * 6.0)
    return CENTER + (p - CENTER) * k


def deform(p, sag=SAG0, ground=1.0):
    """= SlimeBodyMesh.deform（STANDARD，靜止）。"""
    p = np.atleast_2d(p)
    hm = 1 / (1 + VOL * sag)
    out = np.empty_like(p)
    for i, (x, y, z) in enumerate(p):
        h = clamp(y / 12, 0, 1)
        s = 1 + sag * (1 - h * h * (3 - 2 * h)) * SAG_K
        foot = (1 - smooth(0, FOOT_H * 2, h)) * ground
        s *= 1 + FOOT_W * foot
        wd = smooth(DOME_H, 1, h)
        s *= 1 - DOME_IN * wd
        rr = clamp((x * x + z * z) / 36, 0, 1)
        lift = DOME_UP * wd * (1 - rr)
        out[i] = (x * s, (y * (1 - FOOT_PRESS * foot) + lift) * hm, z * s)
    return out


# ---- Goldberg 多面體 -----------------------------------------------------------------
def icosphere(freq):
    t = (1 + 5 ** 0.5) / 2
    v = np.array([[-1, t, 0], [1, t, 0], [-1, -t, 0], [1, -t, 0], [0, -1, t], [0, 1, t], [0, -1, -t], [0, 1, -t],
                  [t, 0, -1], [t, 0, 1], [-t, 0, -1], [-t, 0, 1]], float)
    v /= np.linalg.norm(v, axis=1)[:, None]
    # 轉一下讓一個頂點正朝上（→ 對偶後頭頂是一片五邊形）
    a = v[0]
    axis = np.cross(a, [0, 1, 0]); s = np.linalg.norm(axis); c = np.dot(a, [0, 1, 0])
    axis /= s; K = np.array([[0, -axis[2], axis[1]], [axis[2], 0, -axis[0]], [-axis[1], axis[0], 0]])
    R = np.eye(3) + K * s + K @ K * (1 - c)
    v = v @ R.T
    faces = ConvexHull(v).simplices
    pts = {tuple(np.round(p, 6)): p for p in v}
    for f in faces:
        A, B, C = v[f]
        for i in range(freq + 1):
            for j in range(freq + 1 - i):
                k = freq - i - j
                p = (A * i + B * j + C * k) / freq
                p /= np.linalg.norm(p)
                pts[tuple(np.round(p, 6))] = p
    return np.array(list(pts.values()))


def goldberg(freq):
    """回傳 tiles：每片 = (中心方向, [角點方向...] 依外側看逆時針)。"""
    g = icosphere(freq)
    hull = ConvexHull(g)
    cent = []
    for s in hull.simplices:
        c = g[s].mean(axis=0); cent.append(c / np.linalg.norm(c))
    cent = np.array(cent)
    tiles = []
    for vi, p in enumerate(g):
        adj = [k for k, s in enumerate(hull.simplices) if vi in s]
        corners = cent[adj]
        # 依外側看排序
        u = np.cross(p, [0.31, 0.77, 0.55]); u /= np.linalg.norm(u); w = np.cross(p, u)
        ang = [math.atan2(np.dot(c - p, w), np.dot(c - p, u)) for c in corners]
        corners = corners[np.argsort(ang)]
        tiles.append((p, corners))
    return tiles


# ---- 外觀 -----------------------------------------------------------------------------
def hx(h):
    return np.array([int(h[i:i + 2], 16) / 255 for i in (1, 3, 5)])


JELLY = [(0.00, hx("#EF9466")), (0.28, hx("#F6B13E")), (0.52, hx("#F2D24A")), (0.78, hx("#B9D24E")), (1.00, hx("#8CC258"))]  # 底蜜桃橘 → 黃 → 頂黃綠（取自使用者參考圖 1）
L0 = np.array([0.3, 1.0, -0.55]); L0 /= np.linalg.norm(L0)
SPEC = np.array([-0.36, 0.52, -0.78]); SPEC /= np.linalg.norm(SPEC)


def jelly(h):
    for (a, ca), (b, cb) in zip(JELLY, JELLY[1:]):
        if h <= b:
            t = (h - a) / (b - a)
            return ca * (1 - t) + cb * t
    return JELLY[-1][1]


def irid(nv, seed):
    """虹彩：越斜看越有顏色（淡紫 → 青 → 粉），正對時接近透明珍珠白。"""
    pal = [hx("#9C7FE0"), hx("#E58CC4"), hx("#7FD3EC"), hx("#B79CF0"), hx("#F2D98C")]   # 淡紫、粉、淡青、薰衣草白、香檳
    t = ((1 - nv) * 2.2 + seed * 1.7) % len(pal)
    i = int(t); f = t - i
    c = pal[i] * (1 - f) + pal[(i + 1) % len(pal)] * f
    w = 0.30 * nv   # 正對時偏白（珍珠感），斜看時顏色濃
    return c * (1 - w) + np.ones(3) * w


def cam(yaw, pitch):
    y, p = math.radians(yaw), math.radians(pitch)
    fwd = np.array([-math.sin(y) * math.cos(p), -math.sin(p), math.cos(y) * math.cos(p)])
    eye = np.array([0, 5.5, 0]) - fwd * 40
    right = np.cross(fwd, [0, 1, 0]); right /= np.linalg.norm(right)
    up = np.cross(right, fwd)
    return eye, fwd, right, up


def render(freq, yaw, pitch, px=300, ss=3, bg=(150, 166, 182), seam_w=2.0, face=True):
    tiles = goldberg(freq)
    W = px * ss
    eye, fwd, right, up = cam(yaw, pitch)
    sc = W / 17.0
    oy = 0.56 if pitch < 40 else 0.48

    def proj(v):
        d = v - eye
        return (W / 2 + np.dot(d, right) * sc, W * oy - np.dot(d, up) * sc), np.dot(d, fwd)

    polys = []
    # 1. 內部果凍：縮小 0.90 的同一個外殼（平滑、漸層、發光）
    jt = goldberg(4)
    for c, cs in jt:
        for k in range(len(cs)):
            tri = deform(np.array([to_shell(c, 0.90), to_shell(cs[k], 0.90), to_shell(cs[(k + 1) % len(cs)], 0.90)]))
            n = np.cross(tri[1] - tri[0], tri[2] - tri[0]); n /= np.linalg.norm(n)
            if np.dot(n, tri.mean(0) - eye) > 0:
                continue
            h = clamp(tri.mean(0)[1] / 11, 0, 1)
            glow = max(0, np.dot(n, -fwd)) ** 3 * 0.10   # 正中央透出來的暖光（參考圖 2）
            col = jelly(h) * (0.74 + 0.26 * max(0, np.dot(n, L0))) + glow
            polys.append((proj(tri.mean(0))[1] + 2.0, [proj(x)[0] for x in tri], tuple(int(255 * clamp(v, 0, 1)) for v in col) + (235,), "f"))
    # 2. 玻璃磁磚：每片一個平面法線（刻面感）
    for ti, (c, cs) in enumerate(tiles):
        C = deform(to_shell(c))[0]
        V = deform(np.array([to_shell(x) for x in cs]))
        n = np.zeros(3)
        for k in range(len(V)):
            n += np.cross(V[k] - C, V[(k + 1) % len(V)] - C)
        n /= np.linalg.norm(n)
        view = (eye - C); view /= np.linalg.norm(view)
        nv = abs(np.dot(n, view))
        facing = np.dot(n, view) > 0
        seed = ((ti * 7919) % 13) / 13
        col = irid(nv, seed) * (0.85 + 0.15 * max(0, np.dot(n, L0)))
        spec = max(0, np.dot(n, SPEC)) ** 24
        col = np.clip(col + spec, 0, 1)
        flash = 0.55 if (ti * 37) % 11 == 0 else 0.0   # 少數磁磚剛好反到天光，整片泛白（參考圖 1 左上那片）
        col = np.clip(col + flash * 0.5, 0, 1)
        a = (0.20 + 0.55 * (1 - nv) ** 1.2 + 0.6 * spec + flash) * (1.0 if facing else 0.45)
        polys.append((proj(C)[1], [proj(x)[0] for x in V], tuple(int(255 * v) for v in col) + (int(255 * min(1, a)),), "f"))
        # 接縫：白色亮邊（往磁磚內縮一點，像斜邊反光）
        ea = 0.85 if facing else 0.28
        for k in range(len(V)):
            a0, a1 = V[k], V[(k + 1) % len(V)]
            polys.append((proj((a0 + a1) / 2)[1] - 0.02, [proj(a0)[0], proj(a1)[0]], (248, 250, 255, int(255 * ea)), "e"))
    if face and abs(yaw) < 70:
        for fx in (-2.2, 2.2):
            polys.append(face_disc(fx, 0.9, 0.62, proj, (70, 30, 20, 255)))
        polys.append(face_smile(proj))
    polys.sort(key=lambda q: -q[0])
    img = Image.new("RGBA", (W, W), bg + (255,))
    for d, pts, rgba, kind in polys:
        lay = Image.new("RGBA", (W, W), (0, 0, 0, 0))
        dr = ImageDraw.Draw(lay)
        if kind == "e":
            dr.line(pts, fill=rgba, width=int(ss * seam_w))
        elif kind == "l":
            dr.line(pts, fill=rgba, width=ss * 4, joint="curve")
        else:
            dr.polygon(pts, fill=rgba)
        img = Image.alpha_composite(img, lay)
    return img.resize((px, px), Image.LANCZOS).convert("RGB")


def surf(fx, fy, dz=0.15):
    p = round_point(np.array([-fx, 6 + fy, -6.0]))
    q = deform(p)[0]
    n = q - CENTER; n /= np.linalg.norm(n)
    return q + n * dz


def face_disc(fx, fy, r, proj, rgba):
    pts = [surf(fx + r * 0.8 * math.cos(a), fy + r * math.sin(a), 0.35) for a in np.linspace(0, 2 * math.pi, 14)]
    return (proj(surf(fx, fy))[1] - 3, [proj(p)[0] for p in pts], rgba, "f")


def face_smile(proj):
    pts = [surf(1.3 * math.cos(a), -0.2 + 0.8 * math.sin(a), 0.35) for a in np.linspace(math.pi * 1.15, math.pi * 1.85, 9)]
    return (proj(surf(0, -0.4))[1] - 3, [proj(p)[0] for p in pts], (120, 20, 24, 255), "l")


def sheet(out, refs):
    f = ImageFont.truetype("C:/Windows/Fonts/msjh.ttc", 24)
    fs = ImageFont.truetype("C:/Windows/Fonts/msjh.ttc", 17)
    views = [("正面", 0, 10), ("斜前", 40, 18), ("側面", 90, 8), ("背面", 180, 10), ("上方", 20, 62)]
    px = 250
    rows = [(2, "磁磚大（42 片：12 五邊形＋30 六邊形）"), (3, "磁磚小（92 片：12 五邊形＋80 六邊形）")]
    W = 20 + 300 + 20 + px * len(views) + 20
    H = 80 + len(rows) * (px + 40) + 110
    img = Image.new("RGB", (W, H), (26, 26, 34))
    d = ImageDraw.Draw(img)
    d.text((14, 12), "Mosaic 重做 v2：照你給的兩張實機圖（透明虹彩玻璃磁磚＋裡面發光的暖色果凍）", font=f, fill=(255, 236, 170))
    y = 80
    for i, r in enumerate(refs):
        im = Image.open(r).convert("RGB"); im.thumbnail((300, 300))
        img.paste(im, (20, y)); y += im.height + 8
    d.text((20, y), "你給的參考圖", font=fs, fill=(210, 210, 220))
    for j, (lab, *_r) in enumerate(views):
        d.text((340 + j * px + 6, 52), lab, font=fs, fill=(210, 210, 220))
    for i, (fq, lab) in enumerate(rows):
        yy = 80 + i * (px + 40)
        for j, (_, yaw, pitch) in enumerate(views):
            img.paste(render(fq, yaw, pitch, px), (340 + j * px, yy))
        d.text((340, yy + px + 6), lab, font=fs, fill=(255, 255, 255))
    yy = 80 + len(rows) * (px + 40) + 6
    for k, t in enumerate(["殼：五／六邊形平面玻璃磁磚，頭頂正中一片五邊形；正面看幾乎透明（看得到裡面），斜面和邊緣泛淡紫、青、粉的虹彩。",
                           "接縫：白色細亮線。裡面：比殼小一圈的平滑果凍（殼的 0.9 倍），頂部黃綠 → 中間黃 → 下面蜜桃橘，會微微發光。",
                           "大小、身形、跳躍壓扁都和一般史萊姆相同（磁磚頂點取在同一個外殼上）。臉照常用向量臉，這裡只畫示意。"]):
        d.text((340, yy + k * 28), t, font=fs, fill=(200, 200, 210))
    img.save(out, quality=92)


def java(freq):
    tiles = goldberg(freq)
    print("// tiles", len(tiles))
    print("static final float[][] TILE_CENTER = {" + ", ".join("{%.4ff, %.4ff, %.4ff}" % tuple(c) for c, _ in tiles) + "};")
    print("static final float[][][] TILE_CORNERS = {" + ", ".join("{" + ", ".join("{%.4ff, %.4ff, %.4ff}" % tuple(x) for x in cs) + "}" for _, cs in tiles) + "};")


if __name__ == "__main__":
    if sys.argv[1] == "sheet":
        sheet(sys.argv[2], sys.argv[3:])
    else:
        java(int(sys.argv[2]))
