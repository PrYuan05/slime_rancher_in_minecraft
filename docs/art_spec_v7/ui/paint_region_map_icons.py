"""區域地圖（M 鍵）的圖示與雲朵（2026-12-11，使用者：「要做地圖」）。參考 docs/collab/reference_sr2_map/。

SR2 的地圖：扁平色塊、白色圓角框、青色標題膠囊、米白的區名膠囊、右下的資料數膠囊；
未揭開的地方蓋著一團團白色雲（上亮、右下帶淡紫陰影與一圈淡紫邊），玩家是粉紅圓點加白箭頭。

輸出 textures/gui/map/：
  cloud.png   64×64  雲團一顆：雲散開時從整片雲裡分出來、被吹走的那些（整片雲由程式畫，配色相同）
  player.png  16×16  粉紅圓點＋白框＋朝上的白箭頭（畫面依玩家面向旋轉）
  node.png    16×16  已啟動的地圖資料節點：青色圓點、白框、小笑臉
  portal.png  16×16  已發現的傳送門：彩虹圓環、白心
  ranch.png   16×16  牧場／出生平台：粉紅屋頂、米白牆
  pill.png    16×16  白色圓（膠囊兩端與中段用它拉伸，顏色由程式著色）
  frame.png   32×32  白色圓角框（九宮格：四角 12 px）
  zoom_bar.png 16×64 左下直立的縮放條（上「＋」下「－」，中間軌道；滑塊由程式畫）
用法（worktree 根目錄）：python -I docs/art_spec_v7/ui/paint_region_map_icons.py
"""
from pathlib import Path

import numpy as np
from PIL import Image

OUT = Path('src/main/resources/assets/mcslime/textures/gui/map')


def rgba(hx, a=255):
    hx = hx.lstrip('#')
    return (int(hx[0:2], 16), int(hx[2:4], 16), int(hx[4:6], 16), a)


def grid(n):
    y, x = np.mgrid[0:n, 0:n]
    return x + 0.5, y + 0.5


def save(name, a):
    OUT.mkdir(parents=True, exist_ok=True)
    Image.fromarray(a, 'RGBA').save(OUT / name)
    print('wrote', OUT / name)


def cloud():
    n = 64
    x, y = grid(n)
    c = n / 2
    d = np.hypot(x - c, y - c)
    a = np.zeros((n, n, 4), np.uint8)
    inside = d < 30.5
    # light from the top left: the puff's shade steps by how far toward the lower right a point lies
    t = ((x - c) * 0.55 + (y - c) * 0.85) / 30.0          # -1 top-left .. 1 bottom-right
    # the palette of the merged cover (RegionMapClient.paintCloudCover), so a puff breaking off the mass matches it
    a[inside] = rgba('#eef2fa')
    a[inside & (t > 0.35)] = rgba('#dce4f3')
    a[inside & (t < -0.40) & (d < 22)] = rgba('#fbfcfe')
    rim = inside & (d >= 28.0) & (t > -0.1)
    a[rim] = rgba('#b4c2e0')
    save('cloud.png', a)


def disc_icon(fill, ring, n=16, r_out=7.4, ring_w=1.3):
    x, y = grid(n)
    d = np.hypot(x - n / 2, y - n / 2)
    a = np.zeros((n, n, 4), np.uint8)
    a[d < r_out] = rgba(ring)
    a[d < r_out - ring_w] = rgba(fill)
    return a, x, y, d


def player():
    a, x, y, d = disc_icon('#ff5f9e', '#ffffff')
    a[(d < 7.4) & (d >= 6.1) & (y > 10)] = rgba('#f2e9f7')          # the ring's lower edge a touch shaded
    # an arrow pointing up: a triangle from y=3 to y=9, and a short stem
    tri = (y > 3.2) & (y < 9.2) & (np.abs(x - 8) < (y - 3.2) * 0.62 + 0.4)
    stem = (y >= 9.2) & (y < 12.2) & (np.abs(x - 8) < 1.1)
    a[tri | stem] = rgba('#ffffff')
    save('player.png', a)


def node():
    a, x, y, d = disc_icon('#33c9c9', '#ffffff')
    for ex in (5.5, 10.5):
        a[np.hypot(x - ex, y - 6.5) < 1.2] = rgba('#eafffd')
    mouth = (np.hypot(x - 8, y - 8.0) < 4.0) & (y > 8.6) & ~(np.hypot(x - 8, y - 4.6) < 5.2)
    a[mouth | ((y > 8.5) & (y < 11.5) & (np.abs(x - 8) < 3.2))] = rgba('#eafffd')
    save('node.png', a)


def portal():
    n = 16
    x, y = grid(n)
    d = np.hypot(x - 8, y - 8)
    a = np.zeros((n, n, 4), np.uint8)
    ang = (np.degrees(np.arctan2(x - 8, -(y - 8))) + 360) % 360
    bands = ['#ffd45c', '#ffad5e', '#ff8f86', '#ff8dc9', '#c99bff', '#7fd3ff']
    ring = (d < 7.4) & (d >= 3.6)
    for i, c in enumerate(bands):
        a[ring & (ang >= i * 60) & (ang < (i + 1) * 60)] = rgba(c)
    a[(d < 7.4) & (d >= 6.4)] = rgba('#ffffff')
    a[d < 3.6] = rgba('#ffffff')
    a[d < 2.2] = rgba('#fff6d8')
    save('portal.png', a)


def ranch():
    n = 16
    a = np.zeros((n, n, 4), np.uint8)
    x, y = grid(n)
    a[(np.hypot(x - 8, y - 8) < 7.4)] = rgba('#ffffff')
    a[(np.hypot(x - 8, y - 8) < 6.2)] = rgba('#ffe7a8')
    roof = (y > 3.0) & (y < 8.0) & (np.abs(x - 8) < (y - 3.0) * 1.05 + 0.6)
    a[roof] = rgba('#ff6f8f')
    a[roof & (y > 6.9)] = rgba('#d9506f')
    wall = (y >= 8.0) & (y < 12.6) & (np.abs(x - 8) < 3.6)
    a[wall] = rgba('#fff8ec')
    a[(y >= 9.6) & (y < 12.6) & (np.abs(x - 8) < 1.1)] = rgba('#9a6a4a')   # the door
    save('ranch.png', a)


def pill():
    n = 16
    x, y = grid(n)
    a = np.zeros((n, n, 4), np.uint8)
    a[np.hypot(x - 8, y - 8) < 7.9] = rgba('#ffffff')
    save('pill.png', a)


def zoom_bar():
    # SR2's upright zoom bar (left bottom): a cream capsule with a "+" cap, a "-" cap and a track; the knob is drawn by code
    w, h = 16, 64
    x, y = np.mgrid[0:h, 0:w][1] + 0.5, np.mgrid[0:h, 0:w][0] + 0.5
    a = np.zeros((h, w, 4), np.uint8)
    cy = np.clip(y, 8, h - 8)
    body = np.hypot(x - 8, y - cy) < 7.6
    a[body] = rgba('#f8f1dc')
    a[body & ~(np.hypot(x - 8, y - cy) < 6.6)] = rgba('#d9cfb6')
    for yc, fill in ((8, '#ff7fae'), (h - 8, '#ff7fae')):
        a[np.hypot(x - 8, y - yc) < 5.2] = rgba(fill)
    a[(np.abs(y - 8) < 0.8) & (np.abs(x - 8) < 3.2)] = rgba('#ffffff')
    a[(np.abs(x - 8) < 0.8) & (np.abs(y - 8) < 3.2)] = rgba('#ffffff')
    a[(np.abs(y - (h - 8)) < 0.8) & (np.abs(x - 8) < 3.2)] = rgba('#ffffff')
    a[(np.abs(x - 8) < 1.2) & (y > 15) & (y < h - 15)] = rgba('#5b4a3c')
    save('zoom_bar.png', a)


def frame():
    # a 32 x 32 nine-slice: 12 px corners; a 4 px white border around a rounded window, transparent inside the window
    n = 32
    x, y = grid(n)
    a = np.zeros((n, n, 4), np.uint8)

    def rounded(inset, rad):
        cx = np.clip(x, inset + rad, n - inset - rad)
        cy = np.clip(y, inset + rad, n - inset - rad)
        return np.hypot(x - cx, y - cy) <= rad

    outer = rounded(0.0, 12.0)
    inner = rounded(4.0, 8.0)
    a[outer & ~inner] = rgba('#fbf7ee')
    a[outer & ~inner & ~rounded(1.0, 11.0)] = rgba('#d9d2c2')    # a thin darker outer line
    save('frame.png', a)


if __name__ == '__main__':
    cloud()
    player()
    node()
    portal()
    ranch()
    pill()
    zoom_bar()
    frame()
