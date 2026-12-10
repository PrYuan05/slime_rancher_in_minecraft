"""巨型睡蓮葉：照 SR2 的大圓葉（objLabyLilypad01）重畫。

- 小葉 16×16 × 4 款（giant_lilypad_0..3），方塊狀態再隨機轉 0/90/180/270 度。
- 大葉 32×32（giant_lilypad_big），2×2 格，每格取其中一個象限（模型 UV 各取 8×8）。

畫法（作圖方法同 sr2_icons.py）：
- 每格取 8×8 個子點分類，取多數，得到乾淨的形狀；
- 分類有：外面、缺口、中心、葉脈、葉瓣（淚滴形的亮面）、葉面；
- 外框自動加：用十字鄰接找出不透明邊緣，一律塗深色，水面上才看得出輪廓。
遊戲會替上面打光，所以這裡不畫左上光源，只畫葉瓣的亮暗。
"""
from __future__ import annotations

import math
import shutil
import sys
from datetime import date
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
TEX = ROOT / 'src/main/resources/assets/mcslime/textures/block'
PREVIEW = ROOT / 'build/previews'

# SR2 objLabyLilypad01 的取樣（51,118,104）(45,132,118)(43,103,100)(41,91,99)，
# 稍微往綠推，才不會和星光海濱的青色水面混在一起。暗部往藍、亮部往黃綠。
PAL = {
    'D': (30, 72, 84),     # 中心（藍綠，最深）
    'V': (40, 100, 96),    # 葉脈：只比葉面深一階，細線
    'O': (38, 94, 92),     # 外框
    'B': (49, 122, 104),   # 葉面
    'M': (60, 140, 112),   # 葉面亮一階（葉瓣外圈）
    'L': (82, 166, 124),   # 葉瓣
    'H': (118, 192, 138),  # 葉瓣尖端的亮點（往黃綠）
}


def classify(px: float, py: float, n: int, spec: dict) -> str:
    """px, py 是格內座標（0..n），回傳這一點的分類字母，' ' 是透明。"""
    c = n / 2
    dx, dy = px - c, py - c
    r = math.hypot(dx, dy)
    a = math.atan2(dy, dx)
    R = spec['R'] * (1 + spec['wobble'] * math.cos(spec['lobes'] * a + spec['phase']))
    if r > R:
        return ' '
    # 缺口：從中心往外的楔形，越外越寬
    da = (a - spec['notch'] + math.pi) % (2 * math.pi) - math.pi
    if r > spec['notch_r0'] * R and abs(da) < spec['notch_w'] and abs(da) * r < spec['notch_w'] * R * 0.9:
        return ' '
    if r < spec['core'] * n / 16:
        return 'D'
    k = spec['veins']
    step = 2 * math.pi / k
    rel = (a - spec['vein0']) % step
    dv = min(rel, step - rel) * r            # 到最近葉脈的弧長（px）
    if dv < spec['vein_w'] * n / 32:
        return 'V'
    # 葉瓣：兩條葉脈中間的淚滴形，靠外寬、靠中心尖
    mid = abs(rel - step / 2) / (step / 2)   # 0 = 正中間，1 = 葉脈上
    t = (r / R - spec['lobe_r0']) / (spec['lobe_r1'] - spec['lobe_r0'])
    if 0 < t < 1:
        width = spec['lobe_w'] * math.sin(math.pi * t) ** 0.7
        if mid < width:
            return 'H' if (t > 0.55 and mid < width * 0.45) else 'L'
        if mid < width + 0.16:
            return 'M'
    return 'B'


def paint(n: int, spec: dict) -> Image.Image:
    grid = []
    for y in range(n):
        row = []
        for x in range(n):
            votes: dict[str, int] = {}
            for sy in range(8):
                for sx in range(8):
                    ch = classify(x + (sx + 0.5) / 8, y + (sy + 0.5) / 8, n, spec)
                    votes[ch] = votes.get(ch, 0) + 1
            row.append(max(votes, key=lambda k: (votes[k], k != ' ')))
        grid.append(row)
    # 去掉 1 px 的小突起：十字鄰接只有 0～1 格不透明的點（缺口邊上常有）
    for _ in range(2):
        for y in range(n):
            for x in range(n):
                if grid[y][x] == ' ':
                    continue
                k = sum(1 for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1))
                        if 0 <= x + ox < n and 0 <= y + oy < n and grid[y + oy][x + ox] != ' ')
                if k <= 1:
                    grid[y][x] = ' '
    # 十字鄰接的外框（對角不加粗）
    out = [r[:] for r in grid]
    for y in range(n):
        for x in range(n):
            if grid[y][x] == ' ':
                continue
            for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                xx, yy = x + ox, y + oy
                if not (0 <= xx < n and 0 <= yy < n) or grid[yy][xx] == ' ':
                    out[y][x] = 'O'
                    break
    im = Image.new('RGBA', (n, n), (0, 0, 0, 0))
    for y in range(n):
        for x in range(n):
            ch = out[y][x]
            if ch != ' ':
                im.putpixel((x, y), PAL[ch] + (255,))
    return im


SMALL = [
    dict(R=7.6, wobble=0.035, lobes=6, phase=0.4, notch=-0.9, notch_r0=0.05, notch_w=0.24,
         core=1.1, veins=6, vein0=0.2, vein_w=0.75, lobe_r0=0.25, lobe_r1=0.95, lobe_w=0.5),
    dict(R=7.4, wobble=0.045, lobes=7, phase=1.3, notch=2.1, notch_r0=0.05, notch_w=0.24,
         core=1.1, veins=7, vein0=0.9, vein_w=0.75, lobe_r0=0.25, lobe_r1=0.95, lobe_w=0.48),
    dict(R=7.7, wobble=0.03, lobes=5, phase=2.0, notch=0.6, notch_r0=0.05, notch_w=0.24,
         core=1.2, veins=5, vein0=1.6, vein_w=0.8, lobe_r0=0.22, lobe_r1=0.95, lobe_w=0.55),
    dict(R=7.3, wobble=0.05, lobes=8, phase=0.0, notch=-2.4, notch_r0=0.05, notch_w=0.24,
         core=1.0, veins=6, vein0=0.55, vein_w=0.72, lobe_r0=0.28, lobe_r1=0.93, lobe_w=0.5),
]
BIG = dict(R=15.4, wobble=0.025, lobes=9, phase=0.7, notch=-0.75, notch_r0=0.04, notch_w=0.24,
           core=1.0, veins=8, vein0=0.1, vein_w=0.6, lobe_r0=0.2, lobe_r1=0.94, lobe_w=0.55)


def preview(ims: dict[str, Image.Image]) -> None:
    """水面上的樣子：小葉 4 款 × 4 個旋轉，加 2×2 大葉，放大 8 倍。"""
    water = (128, 214, 206, 255)
    S = 8
    sheet = Image.new('RGBA', (16 * 6 * S, 16 * 4 * S), water)
    for i in range(4):
        for rot in range(4):
            im = ims[f'giant_lilypad_{i}'].rotate(-90 * rot)
            sheet.alpha_composite(im.resize((16 * S, 16 * S), Image.NEAREST), (rot * 16 * S, i * 16 * S))
    big = ims['giant_lilypad_big'].resize((32 * S, 32 * S), Image.NEAREST)
    sheet.alpha_composite(big, (4 * 16 * S, 0))
    sheet.alpha_composite(ims['giant_lilypad_big'].rotate(90).resize((32 * S, 32 * S), Image.NEAREST),
                          (4 * 16 * S, 32 * S))
    PREVIEW.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEW / 'giant_lilypad_preview.png')


def main() -> None:
    ims = {f'giant_lilypad_{i}': paint(16, s) for i, s in enumerate(SMALL)}
    ims['giant_lilypad_big'] = paint(32, BIG)
    preview(ims)
    if '--write' not in sys.argv:
        print('預覽：build/previews/giant_lilypad_preview.png（加 --write 才寫入貼圖）')
        return
    backup = ROOT / f'.texture_backups/{date.today():%Y-%m-%d}_lilypad'
    backup.mkdir(parents=True, exist_ok=True)
    old = TEX / 'giant_lilypad.png'
    if old.exists():
        shutil.copy2(old, backup / old.name)
    for name, im in ims.items():
        im.save(TEX / f'{name}.png')
    print(f'寫入 {len(ims)} 張貼圖，舊圖備份在 {backup.relative_to(ROOT)}')


if __name__ == '__main__':
    main()
