"""天空區弧形拱石 labyrinth_sky_arch（2026-12-13 審查：盲拱要是圓的倒 U，不是方洞＋平楣）。

一個方塊、兩個屬性（見 src/main/java/com/pryuan/mcslime/block/ArchStoneBlock.java）：
  facing：從這塊石頭指向開口（被切掉的那一側）
  part  ：r1      半徑 1 格的四分之一圓，3 格寬的拱：開口最上一列的左右兩格
          r2_side 半徑 2 格，5 格寬的拱：開口最上一列靠拱腳那一格
          r2_top  半徑 2 格，5 格寬的拱：r2_side 旁邊那一格
模型是一列列 1 px 高的長方體（跟 Java 碰撞箱同一個 solidWidth 公式），正面（南北）畫放射狀的楔形拱石，
弧形內面（往下、往開口的面）用平滑石。

用法：python -I docs/art_spec_v7/labyrinth_l6/paint_sky_stone_arch.py [--dry-run]
（paint_sky_stone.py 的 main() 也會呼叫 build()。）
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import paint_sky_stone as base  # noqa: E402

B = 'mcslime:block/'
PARTS = {   # part: (半徑 px, 區域內這格的左下角, 楔形石間隔角度)
    'r1': (16, (0, 0), 22.5),
    'r2_side': (32, (0, 16), 15.0),
    'r2_top': (32, (16, 16), 15.0),
}
RING = 9          # 拱圈厚度 px


def solid_width(part, y):
    """和 ArchStoneBlock.solidWidth 一樣（模型空間：開口在 +x）。"""
    yc = y + 0.5
    if part == 'r1':
        w = 16 - math.sqrt(max(0.0, 256 - yc * yc))
    elif part == 'r2_side':
        w = 32 - math.sqrt(max(0.0, 1024 - (yc + 16) ** 2))
    else:
        w = 16 - math.sqrt(max(0.0, 1024 - (yc + 16) ** 2))
    return int(max(0, min(16, math.floor(w + 0.5))))


def rows(part):
    """合併等寬的列：[(y0, y1, w)]。"""
    out, y = [], 0
    while y < 16:
        w, y1 = solid_width(part, y), y + 1
        while y1 < 16 and solid_width(part, y1) == w:
            y1 += 1
        if w > 0:
            out.append((y, y1, w))
        y = y1
    return out


def front(part):
    """正面：以開口那一邊的圓心算半徑與角度，拱圈內畫楔形石（放射狀接縫），拱圈外是平滑石。"""
    R, (ox, oy), step = PARTS[part]
    cx = R                                     # 圓心在區域的 (R, 0)
    cv = base.Canvas(base.STONE)
    smooth = base.TEXTURES['smooth']
    stones = {}
    outside = []
    for j in range(16):
        for i in range(16):
            X, Y = ox + i + 0.5, oy + (15 - j) + 0.5
            dx, dy = X - cx, Y
            r = math.hypot(dx, dy)
            th = math.degrees(math.atan2(dy, -dx))
            if r < R or r >= R + RING:
                cv.set(i, j, smooth.get(i, j))
                if r >= R + RING:
                    outside.append((i, j))
                continue
            stones.setdefault(int(th // step), []).append((i, j, r, th))
    for k, px in stones.items():
        off = (0, 1, 0, -1, 1, 0)[k % 6]
        lv = (base.clamp(3 + off, 2, 5), base.clamp(4 + off, 3, 6), base.clamp(5 + off, 3, 6))
        base.face(cv, [(i, j) for i, j, _, _ in px], 170 + k * 7 + len(part), lv, micro=0.4)
        for i, j, r, th in px:
            d = r - R
            if d < 1:
                cv.set(i, j, 1)                   # 拱圈內緣（弧形下緣的暗邊）
            elif d < 2:
                cv.set(i, j, 2)
            elif d >= RING - 1:
                cv.set(i, j, 1)                   # 拱圈外緣
            elif d >= RING - 2:
                cv.set(i, j, 6)                   # 外緣受光
            a = math.radians(th - k * step) * r   # 離這塊石頭起點接縫的弧長
            if a < 1.0 and k > 0:
                cv.set(i, j, 0)                   # 放射狀接縫
            elif a < 2.0 and k > 0 and 1 <= d < RING - 2:
                cv.set(i, j, base.clamp(cv.get(i, j) + 2, 5, 7))   # 接縫旁受光
    if outside:
        base.face(cv, outside, 190 + len(part), (4, 5, 6), micro=0.5)
    return cv


def model(part):
    tex = B + f'labyrinth_sky_arch_{part}'
    els = []
    rs = rows(part)
    for n, (y0, y1, w) in enumerate(rs):
        v0, v1 = 16 - y1, 16 - y0
        faces = {
            'south': {'uv': [0, v0, w, v1], 'texture': '#front', 'cullface': 'south'},
            'north': {'uv': [w, v0, 0, v1], 'texture': '#front', 'cullface': 'north'},
            'east': {'uv': [0, v0, 16, v1], 'texture': '#inner', **({'cullface': 'east'} if w == 16 else {})},
            'west': {'uv': [0, v0, 16, v1], 'texture': '#inner', 'cullface': 'west'},
            'down': {'uv': [0, 0, w, 16], 'texture': '#inner', **({'cullface': 'down'} if y0 == 0 and w == 16 else {})},
        }
        if n == len(rs) - 1:
            faces['up'] = {'uv': [0, 0, w, 16], 'texture': '#inner', **({'cullface': 'up'} if y1 == 16 else {})}
        els.append({'from': [0, y0, 0], 'to': [w, y1, 16], 'faces': faces})
    return {'parent': 'minecraft:block/block', 'ambientocclusion': True,
            'textures': {'particle': tex, 'front': tex, 'inner': B + 'labyrinth_sky_smooth'}, 'elements': els}


def blockstate():
    rot = {'east': 0, 'south': 90, 'west': 180, 'north': 270}
    v = {}
    for f, y in rot.items():
        for part in PARTS:
            m = {'model': B + f'labyrinth_sky_arch_{part}'}
            if y:
                m['y'] = y
            v[f'facing={f},part={part}'] = m
    return {'variants': v}


def build():
    tex = {f'arch_{p}': front(p) for p in PARTS}
    files = {f'models/block/labyrinth_sky_arch_{p}.json': model(p) for p in PARTS}
    files['blockstates/labyrinth_sky_arch.json'] = blockstate()
    files['items/labyrinth_sky_arch.json'] = {'model': {'type': 'minecraft:model', 'model': B + 'labyrinth_sky_arch_r1'}}
    return tex, files


def preview(path):
    """3 格寬與 5 格寬的拱正面（拱腳是 voussoir、拱頂上方 keystone），平面圖。"""
    from PIL import Image
    tex = {k: v.image() for k, v in build()[0].items()}
    T = {n: base.TEXTURES[n].image() for n in ('voussoir', 'keystone', 'ashlar', 'smooth')}
    vx = T['voussoir'].transpose(Image.Transpose.ROTATE_90)
    out = Image.new('RGBA', (16 * 16, 16 * 7), (40, 40, 48, 255))

    def put(im, c, r, mirror=False, mask=None):
        if mirror:
            im = im.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
        out.alpha_composite(im, (c * 16, (6 - r) * 16))

    def cut(part, mirror):
        im = tex[f'arch_{part}'].copy()
        px = im.load()
        for j in range(16):
            w = solid_width(part, 15 - j)
            for i in range(w, 16):
                px[i, j] = (40, 40, 48, 255)
        return im.transpose(Image.Transpose.FLIP_LEFT_RIGHT) if mirror else im

    # 3 格寬：牆 x 0..4（開口 1..3），5 格寬：x 7..13（開口 8..12）
    for c in range(16):
        for r in range(7):
            put(T['ashlar'], c, r)
    for c, r in [(1, 0), (2, 0), (3, 0), (1, 1), (2, 1), (3, 1), (2, 2)]:
        out.paste((40, 40, 48, 255), (c * 16, (6 - r) * 16, c * 16 + 16, (6 - r) * 16 + 16))
    for r in range(3):
        put(T['voussoir'], 0, r)
        put(T['voussoir'], 4, r)
    out.paste(cut('r1', False), (1 * 16, (6 - 2) * 16))
    out.paste(cut('r1', True), (3 * 16, (6 - 2) * 16))
    put(T['keystone'], 2, 3)
    put(vx, 1, 3)
    put(vx, 3, 3)
    for c in range(8, 13):
        for r in range(0, 3):
            out.paste((40, 40, 48, 255), (c * 16, (6 - r) * 16, c * 16 + 16, (6 - r) * 16 + 16))
    out.paste((40, 40, 48, 255), (10 * 16, (6 - 3) * 16, 10 * 16 + 16, (6 - 3) * 16 + 16))
    for r in range(3):
        put(T['voussoir'], 7, r)
        put(T['voussoir'], 13, r)
    out.paste(cut('r2_side', False), (8 * 16, (6 - 2) * 16))
    out.paste(cut('r2_top', False), (9 * 16, (6 - 2) * 16))
    out.paste(cut('r2_top', True), (11 * 16, (6 - 2) * 16))
    out.paste(cut('r2_side', True), (12 * 16, (6 - 2) * 16))
    for c in (8, 9, 11, 12):
        out.paste(cut('r1', False) if False else T['ashlar'], (c * 16, (6 - 3) * 16))
    out.paste((40, 40, 48, 255), (10 * 16, (6 - 2) * 16, 10 * 16 + 16, (6 - 2) * 16 + 16))
    put(T['keystone'], 10, 3)
    for c in (8, 9, 11, 12):
        put(vx, c, 3)
    out.resize((out.width * 4, out.height * 4), Image.NEAREST).save(path)


if __name__ == '__main__':
    import json
    sys.stdout.reconfigure(encoding='utf-8')
    tex, files = build()
    if base.DRY:
        print('dry run')
    for n, cv in tex.items():
        base.write_png(base.TEX / f'{base.P}{n}.png', cv.image())
    for rel, data in files.items():
        if not base.DRY:
            (base.RES / rel).write_text(json.dumps(data, indent=2, ensure_ascii=False) + chr(10), encoding='utf-8')
    base.PREVIEW.mkdir(parents=True, exist_ok=True)
    preview(base.PREVIEW / 'sky_arch_front.png')
    print(f'arch: {len(tex)} textures, {len(files)} json; rows', {p: len(rows(p)) for p in PARTS})
