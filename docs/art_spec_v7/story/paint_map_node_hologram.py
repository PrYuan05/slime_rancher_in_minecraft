"""地圖資料節點的浮空全息圖示（2026-12-11）。

使用者給的 SR2 實機截圖：節點上方浮著一個面向玩家的圖示——粗亮的白青圓環、環內半透明深藍圓盤、
一張青色史萊姆笑臉（厚厚的月牙笑嘴：嘴角上翹、上緣中間微凹、下緣圓；兩顆小圓眼貼在嘴角外上方。使用者 2026-12-11「笑容不對」「笑容在修」並給了 SR2 特寫），圓環外上下左右各一個三角箭頭。
畫成 64×64（MapDataNodeRenderer 畫成約 1.1 格寬），像素畫：每個像素都是下面色盤裡的一色，
光暈用 1 px 低透明度的外圈，不用噴槍漸層。

輸出：textures/misc/map_node_hologram.png。預覽：build/previews/map_node_hologram.png。
用法（worktree 根目錄）：python -I docs/art_spec_v7/story/paint_map_node_hologram.py
"""
from pathlib import Path

import numpy as np
from PIL import Image

OUT = Path('src/main/resources/assets/mcslime/textures/misc/map_node_hologram.png')
N = 64   # 使用者：「看要不要單單笑容改 32*32」→ 圖示 64×64，臉在圓環裡約佔 32×32
C = (N - 1) / 2

CORE = (232, 255, 255, 255)     # ring core: near-white cyan
RING = (120, 232, 242, 255)     # ring edges, arrows
HALO = (96, 214, 232, 110)      # soft 1 px glow outside the ring and arrows
DISC = (22, 56, 92, 170)        # the translucent navy disc
DISC_EDGE = (36, 88, 130, 190)  # its rim just inside the ring
FACE = (150, 244, 248, 255)     # the slime face
FACE_LO = (98, 206, 226, 255)   # the mouth's lower lip, a step darker


def main():
    a = np.zeros((N, N, 4), np.uint8)
    Y, X = np.mgrid[0:N, 0:N]
    d = np.hypot(X - C, Y - C)

    def put(mask, col):
        a[mask] = col

    k = N / 32   # every size below is in 32-px units
    put(d < 8.8 * k, DISC)
    put((d >= 7.9 * k) & (d < 8.8 * k), DISC_EDGE)
    put((d >= 8.8 * k) & (d < 9.7 * k), RING)
    put((d >= 9.7 * k) & (d < 10.9 * k), CORE)
    put((d >= 10.9 * k) & (d < 11.7 * k), RING)
    put((d >= 11.7 * k) & (d < 12.5 * k), HALO)
    # four arrows: triangles pointing out, a gap past the halo
    for ax, ay in ((0, -1), (0, 1), (-1, 0), (1, 0)):
        along = (X - C) * ax + (Y - C) * ay            # distance out along the arrow
        across = np.abs((X - C) * ay - (Y - C) * ax)   # distance from its axis
        tri = (along > 12.9 * k) & (along < 15.9 * k) & (across < (15.9 * k - along) * 0.95 + 0.1)
        put(tri, RING)
        put(tri & (along < 14.2 * k) & (across < 1.2 * k), CORE)
    # the face, after the user's SR2 close-up (2026-12-11「笑容在修」): a thick crescent smile - corners raised, the top
    # edge dipping a little in the middle, a round bottom - and two small round eyes just outside and over its corners.
    # Face units: x from the centre, y = 0 at the top edge's middle; f scales it into the disc.
    f, oy = 0.82, C - 0.5
    fx, fy = (X - C) / f, (Y - oy) / f
    for ex in (-14.9, 14.9):   # a clear gap (about 2 px) to the mouth's corner, so the eye stays a dot
        put(np.hypot(fx - ex, fy + 7.0) < 3.0, FACE)
    # the bottom: a superellipse, so it stays wide and only rounds off near the ends (使用者：「下方再寬一點不要收太尖」)
    lowm = np.abs(fx / 11.0) ** 4.0 + np.abs((fy + 0.2) / 10.0) ** 4.0
    low = lowm < 1.0
    high = np.hypot(fx, fy + 15.75) < 15.75   # cuts the top: 4 units of dip across the mouth
    mouth = low & ~high
    put(mouth, FACE)
    put(mouth & (lowm >= 0.55) & (fy > 3), FACE_LO)
    OUT.parent.mkdir(parents=True, exist_ok=True)
    img = Image.fromarray(a, 'RGBA')
    img.save(OUT)
    prev = Image.new('RGBA', (N * 4, N * 4), (60, 70, 80, 255))
    prev.alpha_composite(img.resize((N * 4, N * 4), Image.NEAREST))
    Path('build/previews').mkdir(parents=True, exist_ok=True)
    prev.save('build/previews/map_node_hologram.png')
    print('wrote', OUT)


if __name__ == '__main__':
    main()
