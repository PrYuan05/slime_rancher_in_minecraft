"""主塔水閘會沉下去的下片（labyrinth_tower_gate；SR2 objLaby_waterGateDoor01 的下片，2026-12-25）。

水工廠主塔四扇水閘的上片（玻璃和大弧）蓋在建築裡（scripts/sr2/ww_tower_70.py 的 window），不會動。下片是大弧底下的四分之一圓：
外弧、中弧、內弧，外弧和中弧之間一條 S 形、一個圓環和三個小拱，最裡面的四分之一圓是玻璃（照使用者錄影 12-20 的 302.5 秒描的）。
鋼是偏灰的那一種（SR2 水閘的材質 envTechLabMetalTrim01，2026-12-25 使用者同意換），色碼和水工廠的 waterworks_grey_steel_flat_* 同一組（docs/art_spec_v7/waterworks/paint_ww_metals.py）。兩種大小跟著建築的兩種開口：
  tall 上層：圓心在地板，建築的弧半徑 9.5
  low  下層：圓心在地板下 3 格，半徑 10.2
下片外緣停在建築那條弧的內側（弧寬 9 px，再留 1 px），所以兩邊不會重疊閃爍。

輸出 part_models/labyrinth_tower_gate_{tall,low}.json、_glass.json 和 textures/block/labyrinth_tower_gate.png。
單位是真實像素（16 = 1 格）：x 從圓心往外、y 從圓心往上、z 往前（正面朝 +z，z = 0 是牆面）。
用法（repo 根目錄）：python -X utf8 -I docs/art_spec_v7/labyrinth/gen_tower_gate.py [預覽圖.png]
"""
import json
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent))
from materials import tones  # noqa: E402

A = 'src/main/resources/assets/mcslime/'
NAME = 'labyrinth_tower_gate'
SIZES = {'tall': 9.5, 'low': 10.2}                 # 建築那條弧的半徑（格）
FRONT, DEEP = -2, 6                                # 正面離牆面幾 px、多厚
TONES = dict(zip(('light', 'mid', 'dark', 'deep'), tones('grey_steel')[::-1]))   # 貼圖的四格，左上、右上、左下、右下
CELL = {t: [8 * (i % 2) + 3, 8 * (i // 2) + 3, 8 * (i % 2) + 4, 8 * (i // 2) + 4] for i, t in enumerate(TONES)}


def arc(out, cx, cy, r, wide, a0, a1, front=FRONT, deep=DEEP):
    """一條鋼弧，圓心和半徑用 px，角度從 +x 往上量；切成約 13 px 一段的直條"""
    k = max(2, math.ceil(abs(math.radians(a1 - a0)) * r / 13))
    d = (a1 - a0) / k
    for i in range(k):
        phi = a0 + (i + .5) * d
        size = 2 * (r + wide / 2) * math.tan(math.radians(abs(d)) / 2)
        out.append((cx + r * math.cos(math.radians(phi)), cy + r * math.sin(math.radians(phi)), size, wide, phi, front, deep))


def line(out, points, wide, front, deep):
    """一條折線，每段一根直條，兩端各多伸一點把轉角補滿"""
    for i, ((x0, y0), (x1, y1)) in enumerate(zip(points, points[1:])):
        long = math.hypot(x1 - x0, y1 - y0)
        out.append(((x0 + x1) / 2, (y0 + y1) / 2, long + 1.5, wide, math.degrees(math.atan2(y1 - y0, x1 - x0)) + 90, front, deep))


def curve(points, k=3):
    """穿過這些點的平滑曲線（Catmull-Rom），每兩點之間切 k 段"""
    q = [points[0], *points, points[-1]]
    out = []
    for a, b, c, d in zip(q, q[1:], q[2:], q[3:]):
        for t in (i / k for i in range(k)):
            out.append(tuple(.5 * (2 * b[m] + (c[m] - a[m]) * t + (2 * a[m] - 5 * b[m] + 4 * c[m] - d[m]) * t * t + (3 * b[m] - a[m] - 3 * c[m] + d[m]) * t ** 3) for m in (0, 1)))
    return out + [points[-1]]


# 照使用者錄影 302.525 秒那一格描的中線：圖上的 px，圓心在 (800, 495)，外弧半徑橫 510、直 565（鏡頭有一點斜）
WAVE = [(340, 495), (340, 430), (365, 380), (420, 345), (470, 310), (492, 260), (497, 190), (495, 120), (520, 70), (570, 42), (625, 45), (670, 75), (710, 100), (750, 106), (800, 104)]
RING = [(652, 145), (638, 112), (600, 95), (560, 110), (545, 145), (552, 175), (572, 198)]
HANG = [[(410, 145), (445, 190), (440, 240), (410, 280), (370, 297), (325, 292)], [(681, -52), (690, 5), (705, 30), (735, 45), (800, 45)]]
SMALL = [(392, 495), (392, 430), (415, 395), (470, 385)]


def leaf(kind):
    big = SIZES[kind] * 16 - 4.5 - 1 - 4.5          # 外弧中線
    bars, glass = [], big * .46
    trace = lambda pts: [((800 - x) / 510 * big, (495 - y) / 565 * big) for x, y in curve(pts)]
    for r in (big, big * .65, glass):
        arc(bars, 0, 0, r, 9, 0, 90)
    line(bars, trace(WAVE), 7, FRONT - 1, 4.5)
    for pts in (RING, *HANG, SMALL):
        line(bars, trace(pts), 6, FRONT - 1.5, 3.5)
    bars.append((3, big / 2, big, 6, 0, FRONT + .7, 7.4))                                   # 靠柱子的直框，跟著下片一起沉
    return bars, glass


def elements(bars):
    out = []
    for i, (x, y, long, wide, phi, front, deep) in enumerate(bars):
        front -= .04 * (i % 13)                     # 相接的直條會疊到，前後各差一點，兩面才不會落在同一個平面
        n = lambda v: round(v, 3)
        faces = {'south': 'mid', 'north': 'mid'}
        turn = (phi - 90) % 360                     # 長邊先沿 x，外側朝 +y，再轉到位
        for f, a in (('up', phi), ('down', phi + 180)):
            s = math.sin(math.radians(a))
            faces[f] = 'light' if s > .5 else 'deep' if s < -.5 else 'dark'
        out.append({'from': [n(x - long / 2), n(y - wide / 2), n(front - deep)], 'to': [n(x + long / 2), n(y + wide / 2), n(front)],
                    'rotation': {'origin': [n(x), n(y), n(front)], 'axis': 'z', 'angle': n(turn)}, 'faces': {f: {'uv': CELL[t]} for f, t in faces.items()}})
    return out


def pane(r):
    """最裡面的四分之一圓玻璃：4 px 寬一條，頂端藏在弧後面"""
    out = []
    for x in range(0, int(r), 4):
        top = round(math.sqrt(max(0, r * r - (x + 2) ** 2)), 2)
        out.append({'from': [x, 0, FRONT - 4], 'to': [min(x + 4, r), top, FRONT - 3], 'faces': {f: {'uv': [3, 3, 4, 4]} for f in ('north', 'south')}})
    return out


def main():
    dump = lambda name, els: open(A + f'part_models/{name}.json', 'w', encoding='utf-8', newline='\n').write(json.dumps({'elements': els}, separators=(',', ':')) + '\n')
    sheet = Image.new('RGBA', (16, 16))
    for i, colour in enumerate(TONES.values()):
        sheet.paste(colour, (8 * (i % 2), 8 * (i // 2), 8 * (i % 2) + 8, 8 * (i // 2) + 8))
    sheet.save(A + f'textures/block/{NAME}.png')
    shots = []
    for kind in SIZES:
        bars, r = leaf(kind)
        dump(f'{NAME}_{kind}', elements(bars))
        dump(f'{NAME}_{kind}_glass', pane(r))
        print(kind, len(bars), 'bars')
        im = Image.new('RGB', (180 * 4, 180 * 4), (120, 100, 130))
        d = ImageDraw.Draw(im)
        for x in range(0, int(r), 4):
            d.rectangle([x * 4 + 20, 700 - 4 * math.sqrt(max(0, r * r - (x + 2) ** 2)), x * 4 + 36, 700], fill=(120, 160, 190))
        for x, y, long, wide, phi, _, _ in bars:
            c, s = math.cos(math.radians(phi)), math.sin(math.radians(phi))
            d.polygon([(20 + 4 * (x + a * wide / 2 * c - b * long / 2 * s), 700 - 4 * (y + a * wide / 2 * s + b * long / 2 * c)) for a, b in ((1, 1), (1, -1), (-1, -1), (-1, 1))], fill=TONES['mid'])
        if kind == 'low':
            d.rectangle([0, 700 - 3 * 64, 720, 720], fill=(90, 50, 80))
        shots.append(im)
    if len(sys.argv) > 1:
        both = Image.new('RGB', (1460, 720), 'white')
        for i, im in enumerate(shots):
            both.paste(im, (i * 740, 0))
        both.save(sys.argv[1])


main()
