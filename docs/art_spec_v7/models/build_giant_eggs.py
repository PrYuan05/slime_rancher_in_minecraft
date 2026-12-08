"""巨蛋：其他六種蛋改用 giant_egg_briar（使用者定稿）的 42 元素圓蛋結構。第三批，2026-12-08。

giant_egg_briar 本身不動。對 candied、hen_hen、painted、sea、stony、thunder：
1. 模型：複製 briar 的元素（含 UV 與旋轉），貼圖換成各自的 80×80。
2. 貼圖：把 briar 每一面 UV 區塊裡的每個 texel 反推回蛋表面的 3D 位置，再依「蛋表面上的位置」上色，
   所以花紋跨面、跨元素都接得上（例：海蛋的深藍腰帶繞一圈、彩蛋左右兩半對半分）。
   - hen_hen：奶油色蛋殼，淺褐雀斑
   - stony：深石板灰，淺灰石斑
   - sea：上半藍、中間深藍波浪帶、下半奶油色
   - painted：左右兩半，藍紫／橘，中間鋸齒分界
   - candied：粉紅，白色四角星閃光，頂上一圈洋紅漩渦
   - thunder：奶油色，深綠斑點，腰間一道黃色閃電鋸齒（深綠描邊）
遊戲會替每一面打光，貼圖只畫很淡的上亮下暗（工法 G 第 6 點）。

用法：python -I docs/art_spec_v7/models/build_giant_eggs.py [--dry-run] [--preview]
"""
from __future__ import annotations

import colorsys
import json
import math
import random
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image

RES = Path('src/main/resources/assets/mcslime')
BACKUP = Path('.texture_backups/2026-12-08_batch3_nodes_prisma_eggs')
EGGS = ('candied', 'hen_hen', 'painted', 'sea', 'stony', 'thunder')
SIZE = 80
DRY = '--dry-run' in sys.argv


# ------------------------------------------------------------ briar 幾何 → 每個 texel 的 3D 位置
def rot_matrix(r):
    def rx(a):
        c, s = math.cos(a), math.sin(a)
        return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])

    def ry(a):
        c, s = math.cos(a), math.sin(a)
        return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])

    def rz(a):
        c, s = math.cos(a), math.sin(a)
        return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])

    if 'axis' in r:
        a = math.radians(r['angle'])
        return {'x': rx, 'y': ry, 'z': rz}[r['axis']](a)
    return rz(math.radians(r.get('z', 0))) @ ry(math.radians(r.get('y', 0))) @ rx(math.radians(r.get('x', 0)))


def face_point(face, f, t, s, v):
    (x1, y1, z1), (x2, y2, z2) = f, t
    lx, ly, lz = x1 + (x2 - x1) * s, y2 - (y2 - y1) * v, z1 + (z2 - z1) * s
    return {
        'north': (x2 - (x2 - x1) * s, ly, z1),
        'south': (lx, ly, z2),
        'east': (x2, ly, z2 - (z2 - z1) * s),
        'west': (x1, ly, lz),
        'up': (lx, y2, z1 + (z2 - z1) * v),
        'down': (lx, y1, z2 - (z2 - z1) * v),
    }[face]


NORMAL = {'north': (0, 0, -1), 'south': (0, 0, 1), 'east': (1, 0, 0), 'west': (-1, 0, 0), 'up': (0, 1, 0), 'down': (0, -1, 0)}


def texel_map(model):
    """{(u, v): (3D 點, 法向量)}，u、v 是 80×80 貼圖的像素。"""
    k = SIZE / 16
    out = {}
    for el in model['elements']:
        f, t = el['from'], el['to']
        r = el.get('rotation')
        m = rot_matrix(r) if r else np.eye(3)
        o = np.array(r['origin']) if r else np.zeros(3)
        for face, fd in el['faces'].items():
            u0, v0, u1, v1 = (c * k for c in fd['uv'])
            if abs(u1 - u0) < 1e-6 or abs(v1 - v0) < 1e-6:
                continue
            for py in range(int(math.floor(min(v0, v1))), int(math.ceil(max(v0, v1)))):
                for px in range(int(math.floor(min(u0, u1))), int(math.ceil(max(u0, u1)))):
                    s = (px + 0.5 - u0) / (u1 - u0)
                    v = (py + 0.5 - v0) / (v1 - v0)
                    if not (0 <= s <= 1 and 0 <= v <= 1) or not (0 <= px < SIZE and 0 <= py < SIZE):
                        continue
                    p = m @ (np.array(face_point(face, f, t, s, v)) - o) + o
                    n = m @ np.array(NORMAL[face])
                    out[(px, py)] = (p, n)
    return out


# ------------------------------------------------------------ 花紋
def hexc(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def shade(c, f):
    h, s, v = colorsys.rgb_to_hsv(*(x / 255 for x in c))
    r, g, b = colorsys.hsv_to_rgb(h, min(0.9, s), max(0.0, min(0.97, v * f)))
    return round(r * 255), round(g * 255), round(b * 255)


def hash3(q, seed):
    x, y, z = q
    h = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791) ^ (seed * 2654435761)
    return ((h * 2654435761) & 0xFFFFFFFF) / 0xFFFFFFFF


class Egg:
    def __init__(self, pts):
        arr = np.array([p for p, _ in pts.values()])
        self.lo, self.hi = arr.min(0), arr.max(0)
        self.c = (self.lo + self.hi) / 2
        self.pts = pts

    def coords(self, p):
        h = (p[1] - self.lo[1]) / (self.hi[1] - self.lo[1])
        theta = math.atan2(p[2] - self.c[2], p[0] - self.c[0])
        return h, theta

    def centers(self, n, seed, hmin=0.0, hmax=1.0):
        rng = random.Random(seed)
        cand = [p for p, _ in self.pts.values() if hmin <= self.coords(p)[0] <= hmax]
        rng.shuffle(cand)
        picked = []
        for p in cand:
            if len(picked) >= n:
                break
            if all(np.linalg.norm(p - q) > 3.2 for q in picked):
                picked.append(p)
        return picked


def grain(p, seed, amp=0.04):
    """2 px 大小的微紋理（3D 格點，跨面接得上）。"""
    q = tuple(int(math.floor(c / 2.0)) for c in p)
    return 1.0 + (hash3(q, seed) - 0.5) * 2 * amp


def spots(p, centers, r):
    d = min((np.linalg.norm(p - q) for q in centers), default=99)
    return d / r


def paint(name, egg):
    img = Image.new('RGBA', (SIZE, SIZE), (0, 0, 0, 0))
    seed = sum(map(ord, name))
    if name == 'stony':
        big = egg.centers(16, seed)
    elif name == 'thunder':
        big = egg.centers(12, seed, 0.0, 1.0)
    elif name == 'hen_hen':
        big = egg.centers(40, seed)
    else:
        big = egg.centers(22, seed)
    for (px, py), (p, n) in egg.pts.items():
        h, th = egg.coords(p)
        lightf = 0.94 + 0.08 * h
        if name == 'hen_hen':
            c = hexc('#f2e4c2')
            d = spots(p, big, 1.1)
            if d < 1.0:
                c = hexc('#b88d62') if d < 0.6 else hexc('#cfab80')
        elif name == 'stony':
            c = hexc('#4b5159')
            d = spots(p, big, 2.6)
            if d < 1.0:
                c = hexc('#a3a9b1') if d < 0.55 else hexc('#7f868f')
        elif name == 'sea':
            band = 0.47 + 0.05 * math.sin(th * 4)
            if h > band + 0.16:
                c = hexc('#4fb0e6')
            elif h > band:
                c = hexc('#1f4f9c')
            elif h > band - 0.03:
                c = hexc('#2f6cb4')
            else:
                c = hexc('#f1e4c3')
        elif name == 'painted':
            # 左右兩半：沿 x 分界，分界線做 2 px 鋸齒
            zig = 1.0 if int((p[1] + p[2]) / 2) % 2 else -1.0
            c = hexc('#6b5ad8') if p[0] - egg.c[0] + zig * 0.6 < 0 else hexc('#f29a3a')
        elif name == 'candied':
            c = hexc('#f5a8c9')
            if h > 0.72:                                        # 頂上洋紅漩渦
                r = (1 - h) / 0.28
                if math.sin(th * 2 + r * 9) > 0.35:
                    c = hexc('#d2428e')
            d = spots(p, big, 2.4)                               # 白色四角星
            if d < 1.0 and h <= 0.72:
                q = min(big, key=lambda b: np.linalg.norm(p - b))
                dv = p - q
                axisish = min(abs(dv[1]), math.hypot(dv[0], dv[2])) < 0.7
                if d < 0.3 or axisish:
                    c = hexc('#fff3f9')
        elif name == 'thunder':
            c = hexc('#f0e6c6')
            d = spots(p, big, 1.9)
            if d < 1.0:
                c = hexc('#2f5c3b') if d < 0.65 else hexc('#4c7a55')
            # 腰間閃電：三角波鋸齒，黃色，上下 1 px 深綠描邊
            tri = abs(((th / (2 * math.pi) * 6) % 1.0) - 0.5) * 2      # 0..1
            mid = 0.42 + 0.16 * tri
            dy = (h - mid) * (egg.hi[1] - egg.lo[1])
            if abs(dy) < 1.0:
                c = hexc('#f4c838')
            elif abs(dy) < 1.8:
                c = hexc('#2f5c3b')
        c = shade(c, lightf * grain(p, seed))
        img.putpixel((px, py), c + (255,))
    return img


# ------------------------------------------------------------ 預覽（簡單投影，檢查花紋是否跨面接上）
def preview(texs, pts):
    W = 200
    sheet = Image.new('RGBA', (W * len(texs), W), (60, 60, 66, 255))
    yaw, pitch = math.radians(35), math.radians(-20)
    for i, (name, tex) in enumerate(texs.items()):
        zbuf = np.full((W, W), -1e9)
        canvas = Image.new('RGBA', (W, W), (0, 0, 0, 0))
        for (px, py), (p, n) in pts.items():
            q = p - np.array([8, 8, 8])
            x = q[0] * math.cos(yaw) - q[2] * math.sin(yaw)
            z = q[0] * math.sin(yaw) + q[2] * math.cos(yaw)
            y = q[1] * math.cos(pitch) - z * math.sin(pitch)
            z = q[1] * math.sin(pitch) + z * math.cos(pitch)
            sx, sy = int(W / 2 + x * 7), int(W / 2 - y * 7)
            for ox in range(-3, 4):
                for oy in range(-3, 4):
                    X, Y = sx + ox, sy + oy
                    if 0 <= X < W and 0 <= Y < W and zbuf[Y, X] < -z:
                        zbuf[Y, X] = -z
                        canvas.putpixel((X, Y), tex.getpixel((px, py)))
        sheet.alpha_composite(canvas, (i * W, 0))
    out = Path('build/previews/giant_eggs_preview.png')
    out.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out)
    print('預覽', out)


def main():
    src = RES / 'models/block/giant_egg_briar.json'
    briar = json.loads(src.read_text(encoding='utf-8'))
    pts = texel_map(briar)
    egg = Egg(pts)
    texs = {n: paint(n, egg) for n in EGGS}
    if '--preview' in sys.argv:
        briar_tex = Image.open(RES / 'textures/block/giant_egg_briar.png').convert('RGBA')
        preview({'briar': briar_tex, **texs}, pts)
    if DRY:
        print(f'（試跑）{len(pts)} 個 texel 對到蛋表面')
        return
    for n in EGGS:
        mp = RES / f'models/block/giant_egg_{n}.json'
        tp = RES / f'textures/block/giant_egg_{n}.png'
        for p in (mp, tp):
            b = BACKUP / p
            if p.exists() and not b.exists():
                b.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(p, b)
        m = json.loads(json.dumps(briar))
        m['textures'] = {'1': f'mcslime:block/giant_egg_{n}', 'particle': f'mcslime:block/giant_egg_{n}'}
        mp.write_text(json.dumps(m, indent=2) + '\n', encoding='utf-8')
        texs[n].save(tp)
    print(f'寫入 {len(EGGS)} 顆蛋（模型＋80×80 貼圖）')


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    main()
