#!/usr/bin/env python3
"""第 D 批貼圖：劇情結構與迷宮的方塊（模型材質 session，2026-12-09）。

來源：地形 session 整理的「還沒畫好」清單 A 類（佔位圖）與 B 類（太單調），加上 models_textures.md 第二批表裡剩下的方塊。
共用 docs/art_spec_v7/terrain/repaint_terrain_30.py 的管線（環面雜訊、左上光、分位數量化、色相偏移色階）。

材質設定卡（Step 0）
- labyrinth_stone_brick／_pale_brick：Grey Labyrinth 的淡紫灰大塊石材。現實：切割凝灰岩、石灰岩方石（ashlar）。
  原版骨架：stone_bricks（兩層 8 px、16 px 寬、錯開 8 px），磚面 3 色微差砂粒、上左緣亮、右下緣暗、灰縫最暗。
- labyrinth_dark_brick：深色小磚。原版骨架 deepslate_bricks 的小磚比例（四層 4 px、8 px 寬、錯開 4 px）。深色分流 1（亮部近灰、暗部往藍紫）。
- gilded_labyrinth_brick：大塊石材的灰縫改成黃銅鑲條（SR2 迷宮牆的金色飾條）。鑲條上緣、左緣亮，交叉點一顆亮釘。
- labyrinth_void_crack：深色小磚被一道紫色虛空裂縫貫穿：裂縫 1 px 亮芯，兩側 1 px 紫色暈染，上下接得起來。
- geyser：SR2 mesh_labyGeyser01（5 m 寬、1.5 m 高的低圓台，邊上一圈凸唇）。方塊仍是整格（在地形裡不能留洞），
  頂上加一圈高 2 px 的石唇（3..13）圍住噴口。矽華（geyserite）噴口。現實：黃石公園間歇泉的矽華台地，淡灰米色層狀殼，掛著橘色（鐵）與青色（藻）礦物條。
  側面＝水平層狀殼＋往下流的礦物條；頂面＝一圈圈台地圍著噴口，口內青色水光（原本六面都是噴口，改成 cube_bottom_top）。
- map_data_node_locked／_unlocked：SR2 地圖資料節點（一根柱子）。磨光軟岩柱身，中央一條資料燈條；頂面是圓形全息地圖螢幕。
  locked：燈條和螢幕暗、灰藍；unlocked：青色發光，螢幕上有小島輪廓，黃銅框。改成 cube_bottom_top，底面磨光石。
- plort_door_closed／_open：SR2 pb_labyPlortDoor_frame（6 m 方形石框中間圓洞，圓門塞在洞裡）。改成非立方體模型：
  3 px 寬的石框（上、下、左、右四條，全深）＋往內縮 1 px 的門板（圓門畫在門板上，四角是門洞的暗角，琥珀金圓槽）。
  open：門板和下框消失（碰撞本來就只剩頂上 2 px），框的內側面亮出一道青色符文槽。
- plort_statue_idle／_active：雕成史萊姆臉的石像（照原版雕紋砂岩刻苦力怕臉的做法）。眼睛、嘴巴是凹刻（凹處暗、下緣亮）。
  active：眼睛金色發光、嘴巴青色。頂面是一個放 plort 的圓碗（active 時碗裡有發光的 plort）。
  SR2 pb_ruinSlimeStatue02（3.9 m 的圓頂史萊姆石像，小圓眼、微笑）：改成非立方體模型，3 px 台座＋四層往上收的圓頂身體
  ＋頭頂的 plort 碗。正面（facing）用臉的貼圖（auto UV，各層正面接成一張臉），其他面用素面石頭。
  臉的比例參考使用者給的 SR2 Powderfall 石頭雪人（灰色圓石、小眼、微笑）。
- aurora_bridge_faint／_solid：Powderfall 的極光橋（半透明薄板；SR2 AuroraStrip 是很薄的彎曲光帶，模型從 6 px 改成 3 px 厚）。極光帶：薄荷綠→天藍→薰衣草紫，波浪狀橫帶緩慢流動（.mcmeta 動畫）。
  faint：很淡（白天快消失）；solid：亮而不透明度高。模型是 y 10..16 的薄板，側面只用到貼圖最上 6 列。
- sr2_part_cyan_glow：間歇泉資源點的發光青色零件。發光體：飽和青色底、亮青白的流動簇、少量深青。

寫入前備份到 .texture_backups/2026-12-09_batch_d/（只備份第一次）。預覽 build/previews/batch_d.png。
用法（專案根目錄）：python -I docs/art_spec_v7/batch_d/paint_batch_d.py [--dry-run]
"""
from __future__ import annotations

import json
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / 'terrain'))
import repaint_terrain_30 as rt  # noqa: E402
from repaint_terrain_30 import (N, XX, YY, ramp, to_img, tnoise, lit, quant, deorphan, share_h,  # noqa: E402
                                polished, disc, hx)

ROOT = HERE.parents[2]
ASSETS = ROOT / 'src/main/resources/assets/mcslime'
TEX = ASSETS / 'textures'
BACKUP = ROOT / '.texture_backups/2026-12-09_batch_d'
PREVIEW = ROOT / 'build/previews/batch_d.png'

STONE = '#A39BB5'
PALE = '#CBC4D8'
DARK = '#5C566E'
GOLD = '#D9A441'
VOID = '#A66BF0'
CYAN = '#46D6E6'


def rgb(c) -> np.ndarray:
    return np.clip(np.round(np.asarray(c) * 255), 0, 255).astype(np.uint8)


# ---------------------------------------------------------------- 方石磚

def masonry(seed, base, course_h, brick_w, offset, steps=6, span=0.30, chips=0.10):
    """回傳 (idx, pal, seam_mask, is_row_seam)。idx：0 灰縫、1 縫旁暗緣、2..3 磚面、4 亮緣、5 角上亮點。"""
    rng = np.random.default_rng(seed)
    pal = ramp(base, steps, span, 12, 22)
    idx = np.zeros((N, N), int)
    grain = 0.65 * tnoise(rng, 5, 5) + 0.35 * tnoise(rng, 8, 8)
    seam = np.zeros((N, N), bool)
    row_seam = np.zeros((N, N), bool)
    ncourse = N // course_h
    tilt = rng.uniform(-0.12, 0.12, (ncourse, N // brick_w + 1))
    for y in range(N):
        c = y // course_h
        ly = y % course_h
        xo = (offset * c) % brick_w
        for x in range(N):
            lx = (x - xo) % brick_w
            b = ((x - xo) // brick_w) % (N // brick_w)
            if ly == course_h - 1:
                seam[y, x] = row_seam[y, x] = True
                continue
            if lx == brick_w - 1:
                seam[y, x] = True
                continue
            g = grain[y, x] + tilt[c, b]
            v = 2 if g < 0.42 else 3 if g < 0.78 else 4
            if ly == 0 or lx == 0:
                v = 4 if rng.random() > 0.18 else 3
                if ly == 0 and lx == 0:
                    v = 5
            if ly == course_h - 2 or lx == brick_w - 2:
                v = 1 if rng.random() > 0.25 else 2
            idx[y, x] = v
    idx[seam] = 0
    # 缺角：少數磚角往裡缺一格，露出灰縫色
    for _ in range(int(chips * 16)):
        y, x = rng.integers(0, N, 2)
        if not seam[y, x] and (seam[(y + 1) % N, x] or seam[y, (x + 1) % N]) and idx[y, x] <= 2:
            idx[y, x] = 1
    face = ~seam
    idx = np.where(face, deorphan(np.where(face, idx, 3), face), idx)
    return idx, pal, seam, row_seam


def labyrinth_big(seed, base):
    idx, pal, _, _ = masonry(seed, base, 8, 16, 8)
    return to_img(idx, pal)


def labyrinth_dark(seed):
    idx, pal, _, _ = masonry(seed, DARK, 8, 16, 8, span=0.24)
    return to_img(idx, pal)


def gilded(seed):
    """和 labyrinth_stone_brick 同一個磚形與色階（放在一起磚縫對得上）。下層磚換成黃銅飾條（SR2 envLabyBrickTrim01_bronze）：
    整條橫貫，上緣亮、下緣暗，中間兩道刻線，兩道刻線之間每 8 px 一顆鉚釘；左右接到隔壁方塊不斷，疊起來是石、銅相間的飾帶。"""
    idx, pal, seam, row = masonry(seed, STONE, 8, 16, 8)
    img = np.array(to_img(idx, pal))
    G = [rgb(c) for c in ramp(GOLD, 6, 0.46, 16, 22, 1.1, 0.7)]
    rng = np.random.default_rng(seed)
    grain = tnoise(rng, 6, 2)
    for y in range(8, 15):
        for x in range(N):
            v = 3 if grain[y, x] < 0.55 else 2
            if y == 8:
                v = 5 if x % 6 else 4
            elif y == 14:
                v = 1
            elif y in (10, 12):
                v = 1                      # 刻線
            elif y == 11:
                v = 3 if x % 8 not in (3, 4) else (5 if x % 8 == 3 else 4)   # 鉚釘
            img[y, x, :3] = G[v]
    for x in range(N):
        img[11, x, :3] = G[2] if x % 8 not in (3, 4) else img[11, x, :3]
    return Image.fromarray(img, 'RGBA')


def void_crack(seed):
    """和 labyrinth_dark_brick 同一個磚形與色階。虛空的光從灰縫裡透出來：橫縫、直縫各有一段發紫光
    （灰縫本來就跨方塊接續，所以光也接得起來），再加一道從發光灰縫斜切過磚面的細裂縫。"""
    rng = np.random.default_rng(seed)
    idx, pal, seam, row = masonry(seed, DARK, 8, 16, 8, span=0.24)
    img = np.array(to_img(idx, pal))
    V = [rgb(c) for c in ramp(VOID, 5, 0.50, 20, 18, 1.15, 0.55)]
    glow = np.zeros((N, N), bool)
    # 光沿著灰縫走成一條階梯：下層直縫 x=7 → 中間橫縫 y=7 往右 → 上層直縫 x=15 → 接到上面那格的底縫 y=15 往左回到 x=7。
    # 疊起來是一道往右上斜的連續裂光，不會變成每格一個符號。
    glow[8:15, 7] = True
    glow[7, 7:16] = True
    glow[0:7, 15] = True
    glow[15, 7:16] = True
    crack = [(10, 6), (10, 5), (11, 4)]                                   # 一小段分岔切進上層磚面
    for y, x in zip(*np.nonzero(glow & seam)):
        img[y, x, :3] = V[3] if (x + y) % 3 else V[4]
    for x, y in crack:
        img[y, x, :3] = V[2]
    # 發光旁的磚面染一點紫（只染緊鄰、且不是灰縫的格子）
    near = np.zeros_like(glow)
    for x, y in crack:
        near[y, x] = True
    halo = np.zeros_like(glow)
    for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        halo |= np.roll(np.roll(glow & seam, dy, 0), dx, 1)
    halo &= ~seam & ~near & (rng.random((N, N)) < 0.6)
    for y, x in zip(*np.nonzero(halo)):
        img[y, x, :3] = V[0]
    return Image.fromarray(img, 'RGBA')


# ---------------------------------------------------------------- 間歇泉

SINTER = '#B2A8BA'   # 帶紫的矽華灰：和 sr2_soft_rock、迷宮石同一個色系，放在地形裡不突兀


def geyser_side(seed):
    rng = np.random.default_rng(seed)
    pal = ramp(SINTER, 6, 0.24, 12, 22)
    # 水平層狀殼：每 3~4 列一層，層緣往下垂（波浪）
    wave = 0.6 * np.sin(2 * np.pi * XX / N * 2 + 1.3) + 0.4 * np.sin(2 * np.pi * XX / N * 3)
    layer = ((YY + wave * 0.9) % 4)
    h = 0.55 * tnoise(rng, 6, 3) + 0.45 * (layer / 4)
    idx = quant(lit(h, 0.6), [0.10, 0.22, 0.30, 0.24, 0.14]) + 1
    idx = np.where(layer < 0.8, np.maximum(idx, 4), idx)       # 每層上緣亮（台地的唇）
    idx = np.where(layer > 3.2, 1, idx)                        # 層下緣暗
    idx = share_h(idx, rng, 0.35)
    idx = deorphan(idx)
    img = np.array(to_img(idx, pal))
    O = [rgb(c) for c in ramp('#D98A4A', 4, 0.30, 14, 18)]
    T = [rgb(c) for c in ramp('#4FB3A4', 4, 0.30, 14, 18)]
    # 礦物條：整條貫穿上下（環面接續，疊起來是一條不斷的流痕），只在每層殼的下緣（暗列）顯色，
    # 其餘列淡一階，像水沿著台地一層層往下流
    # 礦物沉積：只在幾層殼的下緣（暗列上方那一列）留 2~4 px 的橫向色帶，橘（鐵）、青（藻）各兩處，位置錯開，
    # 平鋪時不會排成直條
    for x0, y0, w, ramp_c in ((2, 2, 4, O), (9, 6, 3, T), (12, 11, 4, O), (4, 14, 3, T)):
        for k in range(w):
            x = (x0 + k) % N
            col = [yy for yy in range(N) if layer[yy, x] > 3.2]
            y = min(col, key=lambda yy: abs(yy - y0)) - 1 if col else y0
            img[y % N, x, :3] = ramp_c[1 if 0 < k < w - 1 else 2]
    return Image.fromarray(img, 'RGBA')


def geyser_top(seed):
    rng = np.random.default_rng(seed)
    pal = ramp(SINTER, 6, 0.30, 12, 22)
    r = np.hypot(XX + 0.5 - 8, YY + 0.5 - 8)
    t = (XX + 0.5 - 8) + (YY + 0.5 - 8)
    ring = (r + 0.8 * tnoise(rng, 3, 3)) % 2.6
    idx = np.where(ring < 0.8, 2, np.where(t < 0, 4, 3))
    idx = np.where((ring >= 0.8) & (ring < 1.4) & (t < 0), 5, idx)
    idx = deorphan(idx)
    img = np.array(to_img(idx, pal))
    P = [rgb(c) for c in pal]
    W = [rgb(c) for c in ramp(CYAN, 5, 0.46, 18, 20, 1.1, 0.6)]
    for y, x in zip(*np.nonzero((r <= 4.6) & (r > 3.4))):
        img[y, x, :3] = P[5] if t[y, x] < -2 else P[4] if t[y, x] < 2 else P[2]
    for y, x in zip(*np.nonzero((r <= 3.4) & (r > 2.4))):
        img[y, x, :3] = W[1] if t[y, x] < 0 else W[2]
    for y, x in zip(*np.nonzero(r <= 2.4)):
        img[y, x, :3] = W[4] if t[y, x] < -1.5 else W[3]
    return Image.fromarray(img, 'RGBA')


# ---------------------------------------------------------------- 地圖資料節點

def data_node_side(seed, on):
    idx, pal = polished(seed, rt.POLISH, (0, 0, 15, 15))
    img = np.array(to_img(idx, pal))
    P = [rgb(c) for c in pal]
    NAVY = [rgb(c) for c in ramp('#34406A', 4, 0.24, 10, 18)]
    gl = ramp(CYAN, 5, 0.46, 18, 20, 1.1, 0.6) if on else ramp('#6F7C98', 5, 0.26, 8, 16)
    G = [rgb(c) for c in gl]
    B = [rgb(c) for c in ramp(GOLD, 4, 0.40, 16, 22, 1.1, 0.7)] if on else [rgb(c) for c in ramp('#8E8899', 4, 0.26, 8, 16)]
    # 中央燈條槽 x 6..9：外框 1 px 暗槽，內 2 px 燈
    for y in range(2, 14):
        img[y, 6, :3] = NAVY[0]; img[y, 9, :3] = NAVY[1]
        for x in (7, 8):
            lv = 4 if (y - 2) % 4 == 0 else 3 if (y - 2) % 4 == 1 else 2 if on else 1
            img[y, x, :3] = G[lv if x == 7 else max(0, lv - 1)]
    for x in range(6, 10):
        img[1, x, :3] = B[3 if x < 8 else 2]
        img[14, x, :3] = B[1 if x > 7 else 2]
    # 兩側凹刻線
    for y in range(3, 13):
        img[y, 3, :3] = P[2]; img[y, 4, :3] = P[4] if y > 3 else P[3]
        img[y, 12, :3] = P[2]; img[y, 11, :3] = P[4] if y > 3 else P[3]
    return Image.fromarray(img, 'RGBA')


ISLANDS = ["................",
           "................",
           "................",
           ".....##.........",
           "....####........",
           "....###.....#...",
           ".....#.....###..",
           "..........####..",
           "...##......##...",
           "..####..........",
           "..###.....##....",
           "...#.....####...",
           ".........###....",
           "................",
           "................",
           "................"]


def data_node_top(seed, on):
    idx, pal = polished(seed, rt.POLISH, (0, 0, 15, 15))
    img = np.array(to_img(idx, pal))
    P = [rgb(c) for c in pal]
    r = np.hypot(XX + 0.5 - 8, YY + 0.5 - 8)
    t = (XX + 0.5 - 8) + (YY + 0.5 - 8)
    rim = [rgb(c) for c in ramp(GOLD, 4, 0.40, 16, 22, 1.1, 0.7)] if on else [rgb(c) for c in ramp('#8E8899', 4, 0.26, 8, 16)]
    glass = [rgb(c) for c in (ramp('#2C8FB0', 5, 0.40, 16, 20, 1.1, 0.7) if on else ramp('#3C4560', 5, 0.20, 8, 16))]
    for y, x in zip(*np.nonzero((r <= 7.2) & (r > 6.1))):
        img[y, x, :3] = rim[3] if t[y, x] < -3 else rim[2] if t[y, x] < 3 else rim[1]
    for y, x in zip(*np.nonzero((r > 7.2) & (r <= 7.9) & (t > 3))):
        img[y, x, :3] = P[1]
    screen = r <= 6.1
    for y, x in zip(*np.nonzero(screen)):
        grid = (x % 4 == 1) or (y % 4 == 1)
        img[y, x, :3] = glass[1] if grid else glass[0]
        if t[y, x] < -6.5:
            img[y, x, :3] = glass[2]
    if on:
        for y, row in enumerate(ISLANDS):
            for x, ch in enumerate(row):
                if ch == '#' and screen[y, x]:
                    edge = (row[x - 1] != '#') or (ISLANDS[y - 1][x] != '#')
                    img[y, x, :3] = glass[4] if edge else glass[3]
        img[7, 8, :3] = rgb(hx('#FFE9A8')); img[8, 7, :3] = rgb(hx('#F4C860'))   # 你在這裡
    return Image.fromarray(img, 'RGBA')


def plain_bottom(seed):
    idx, pal = polished(seed, rt.POLISH, (0, 0, 15, 15))
    return to_img(idx, pal)


# ---------------------------------------------------------------- Plort 門

def plort_door_frame(seed):
    """門框（SR2 pb_labyPlortDoor_frame：方形石框中間一個圓洞）。模型的框條寬 3 px，auto UV 取到貼圖外圈 3 px：
    外緣 1 px 斜面（左上亮、右下暗）；框條最靠門洞的那 1 px（x、y = 2 和 13）是往洞裡轉的倒角：
    上框底緣、左框右緣朝下／朝右，背光；下框頂緣、右框左緣朝上／朝左，受光。"""
    idx, pal = polished(seed, '#B3A9C2', (0, 0, 15, 15))
    idx[2, 2:14] = 1; idx[2:14, 2] = 1          # 門洞上、左緣：背光
    idx[13, 3:14] = 4; idx[3:14, 13] = 4        # 門洞下、右緣：朝光
    return to_img(idx, pal)


def plort_door(seed, open_):
    """closed：門洞裡的圓門（模型的門板 3..13，往內縮 1 px）。貼圖只有 3..12 這 10×10 看得到：
    圓門 r 4.8，四角是門洞的暗角；門上一圈琥珀金圓槽和中心 plort 形嵌槽。
    open：門板消失，只剩框，框的內側面用這張：中間一道發光的青色符文槽（深度方向 z 6..9）。"""
    if open_:
        idx, pal = polished(seed + 1, '#B3A9C2', (0, 0, 15, 15))
        img = np.array(to_img(idx, pal))
        L = [rgb(c) for c in ramp(CYAN, 5, 0.46, 18, 20, 1.1, 0.6)]
        for x in range(N):
            for y in range(N):
                if 6 <= x <= 9:
                    img[y, x, :3] = L[4] if x in (7, 8) and y % 4 != 3 else L[2]
                elif x in (5, 10):
                    img[y, x, :3] = L[0]
        return Image.fromarray(img, 'RGBA')
    idx, pal = polished(seed, '#A69CB6', (3, 3, 12, 12))
    img = np.array(to_img(idx, pal))
    P = [rgb(c) for c in pal]
    L = [rgb(c) for c in ramp('#D29A3E', 5, 0.40, 16, 22, 1.1, 0.7)]
    r = np.hypot(XX + 0.5 - 8, YY + 0.5 - 8)
    t = (XX + 0.5 - 8) + (YY + 0.5 - 8)
    hole = rgb(hx('#3A3248'))
    for y, x in zip(*np.nonzero(r > 4.9)):
        if 3 <= x <= 12 and 3 <= y <= 12:
            img[y, x, :3] = hole                  # 圓門外的四角：門洞深處
    for y, x in zip(*np.nonzero((r <= 4.9) & (r > 4.1))):
        img[y, x, :3] = P[4] if t[y, x] < -1 else P[3] if t[y, x] < 2 else P[1]   # 圓門外緣斜面
    for y, x in zip(*np.nonzero((r <= 3.6) & (r > 2.7))):
        img[y, x, :3] = L[3] if t[y, x] < -1 else L[2] if t[y, x] < 2 else L[1]   # 琥珀金圓槽
    d = np.abs(XX + 0.5 - 8) + np.abs(YY + 0.5 - 8)
    for y, x in zip(*np.nonzero(d <= 1.6)):
        img[y, x, :3] = rgb(hx('#2A2438'))        # 中心 plort 嵌槽
    return Image.fromarray(img, 'RGBA')


# ---------------------------------------------------------------- Plort 雕像

FACE = ["................",
        "................",
        "................",
        "................",
        "....EE....EE....",
        "....EE....EE....",
        "....EE....EE....",
        "................",
        "................",
        "...M........M...",
        "....M......M....",
        ".....MMMMMM.....",
        "................",
        "................",
        "................",
        "................"]


def statue_side(seed, active):
    idx, pal, _, _ = masonry(seed, '#A79FB8', 8, 16, 8, chips=0.0)
    # 雕像是整塊石頭，不要磚縫：改用磨光面＋框
    idx, pal = polished(seed, '#A79FB8', (0, 0, 15, 15))
    img = np.array(to_img(idx, pal))
    P = [rgb(c) for c in pal]
    E = [rgb(c) for c in ramp('#F2C14E', 4, 0.40, 16, 22, 1.1, 0.7)]
    M = [rgb(c) for c in ramp(CYAN, 4, 0.42, 18, 20, 1.1, 0.6)]
    for y, row in enumerate(FACE):
        for x, ch in enumerate(row):
            if ch == '.':
                continue
            above = FACE[y - 1][x] == ch
            if active:
                c = E if ch == 'E' else M
                img[y, x, :3] = c[3] if not above else c[2]
            else:
                img[y, x, :3] = P[0] if not above else P[1]
            # 凹刻：下緣亮（光從左上照進凹槽，照到下壁）
            if y + 1 < N and FACE[y + 1][x] == '.':
                img[y + 1, x, :3] = P[5]
            if x + 1 < N and FACE[y][x + 1] == '.':
                img[y, x + 1, :3] = P[4]
    # 臉頰（淡紅暈，SR2 史萊姆的腮紅）
    for (x, y) in ((3, 8), (12, 8)):
        img[y, x, :3] = rgb(hx('#C99AAE'))
    return Image.fromarray(img, 'RGBA')


def statue_plain(seed):
    """雕像的側面與底面：同一塊石頭的素面，中間一道水平刻線（台座和頭的分界）。"""
    idx, pal = polished(seed, '#A79FB8', (0, 0, 15, 15))
    idx[11, 1:15] = 1
    idx[12, 1:15] = 4
    return to_img(idx, pal)


def statue_top(seed, active):
    idx, pal = polished(seed, '#A79FB8', (0, 0, 15, 15))
    img = np.array(to_img(idx, pal))
    P = [rgb(c) for c in pal]
    r = np.hypot(XX + 0.5 - 8, YY + 0.5 - 8)
    t = (XX + 0.5 - 8) + (YY + 0.5 - 8)
    for y, x in zip(*np.nonzero((r <= 5.0) & (r > 4.1))):
        img[y, x, :3] = P[5] if t[y, x] < -2 else P[4] if t[y, x] < 2 else P[2]
    bowl = r <= 4.1
    for y, x in zip(*np.nonzero(bowl)):
        img[y, x, :3] = P[2] if t[y, x] < 0 else P[3]          # 碗內：左上那側背光
    for y, x in zip(*np.nonzero(bowl & (t < -3.5))):
        img[y, x, :3] = P[1]
    if active:
        G = [rgb(c) for c in ramp('#F07CC0', 5, 0.44, 18, 20, 1.1, 0.6)]
        d = np.abs(XX + 0.5 - 8) + np.abs(YY + 0.5 - 8)
        for y, x in zip(*np.nonzero(d <= 2.6)):
            img[y, x, :3] = G[4] if (x + y) < 15 and d[y, x] <= 1.6 else G[3] if t[y, x] < 1 else G[2]
    return Image.fromarray(img, 'RGBA')


# ---------------------------------------------------------------- 極光橋（動畫）

# 使用者給的 SR2 參考（2026-12-09）：夜裡的極光橋是半透明光帶，橫向由青→淡藍→薰衣草紫→粉紅漸層，
# 橋面上有順著橋身的細光條（極光的光幕）；白天幾乎是淡白紫、很透明，只看得到淡淡的光條。沒有格線或邊框。
AURORA_NIGHT = ['#6FD8EA', '#8AB4F2', '#B596EE', '#EE92D2']
AURORA_DAY = ['#CFE3F2', '#D6DAF4', '#DDD3F2', '#EAD6EE']
AURORA_HI = {'night': '#FFF0FA', 'day': '#FFFFFF'}


def aurora_frames(seed, solid, frames=16):
    """光條順著貼圖 y 方向（模型側面只用最上 6 列，看到的是光條的一小段）。
    顏色：沿 x 一個週期 6 段（青→淡藍→紫→粉→紫→淡藍），和光條同方向，變成彩色光幕；光條：每欄一個亮度（1 px 亮線＋兩側次亮），
    亮度再乘上一個沿 y 往前流的閃光波，16 幀插值播放。色數 4 色相 × 3 亮度。"""
    cycle = [0, 1, 2, 3, 2, 1]        # 青→淡藍→紫→粉→紫→淡藍，循環接得起來
    streak = np.zeros(N)
    for x0, w in ((1, 1.0), (5, 0.7), (8, 1.0), (12, 0.8), (14, 0.5)):
        streak[x0 % N] = max(streak[x0 % N], w)
        for d in (-1, 1):
            streak[(x0 + d) % N] = max(streak[(x0 + d) % N], w * 0.45)
    pal = AURORA_NIGHT if solid else AURORA_DAY
    hi = hx(AURORA_HI['night' if solid else 'day'])
    cols = np.array([[hx(c) * (1 - m) + hi * m for m in (0.0, 0.35, 0.7)] for c in pal])   # [色相][亮度]
    alpha = np.array([150, 185, 215]) if solid else np.array([38, 62, 92])
    out = []
    for f in range(frames):
        wave = 0.55 + 0.45 * np.sin(2 * np.pi * (YY / N - f / frames) + 0.6 * np.sin(2 * np.pi * XX / N))
        band = ((XX + 0.5) / N * len(cycle)).astype(int) % len(cycle)   # 顏色順著光條排（SR2：彩色的光幕條紋）
        hue_i = np.array(cycle)[band]
        b = streak[XX] * wave
        lv = np.where(b > 0.6, 2, np.where(b > 0.22, 1, 0))
        a = np.zeros((N, N, 4), np.uint8)
        a[..., :3] = rgb(cols[hue_i, lv])
        a[..., 3] = alpha[lv]
        out.append(Image.fromarray(a, 'RGBA'))
    return out


# ---------------------------------------------------------------- 發光青色零件

def cyan_glow(seed):
    rng = np.random.default_rng(seed)
    pal = ramp(CYAN, 6, 0.40, 18, 20, 1.1, 0.6)
    h = 0.6 * tnoise(rng, 3, 3) + 0.4 * tnoise(rng, 6, 6)
    idx = quant(lit(h, 0.9), [0.08, 0.18, 0.32, 0.24, 0.12, 0.06])
    idx = share_h(idx, rng, 0.3)
    idx = deorphan(idx)
    return to_img(idx, pal)


# ---------------------------------------------------------------- 輸出

def build():
    t: dict[str, Image.Image] = {}
    t['labyrinth_stone_brick'] = labyrinth_big(201, STONE)
    t['labyrinth_pale_brick'] = labyrinth_big(202, PALE)
    t['labyrinth_dark_brick'] = labyrinth_dark(203)
    t['gilded_labyrinth_brick'] = gilded(204)
    t['labyrinth_void_crack'] = void_crack(205)
    t['geyser'] = geyser_side(211)
    t['geyser_top'] = geyser_top(212)
    for on, k in ((False, 'locked'), (True, 'unlocked')):
        t[f'map_data_node_{k}'] = data_node_side(221, on)
        t[f'map_data_node_{k}_top'] = data_node_top(222, on)
    t['map_data_node_bottom'] = plain_bottom(223)
    t['plort_door_frame'] = plort_door_frame(230)
    t['plort_door_closed'] = plort_door(231, False)
    t['plort_door_open'] = plort_door(231, True)
    for on, k in ((False, 'idle'), (True, 'active')):
        t[f'plort_statue_{k}'] = statue_side(241, on)
        t[f'plort_statue_{k}_top'] = statue_top(242, on)
    t['plort_statue_side'] = statue_plain(243)
    t['sr2_part_cyan_glow'] = cyan_glow(251)
    anim = {'aurora_bridge_faint': aurora_frames(261, False), 'aurora_bridge_solid': aurora_frames(261, True)}
    return t, anim


MODELS = {   # 改成 cube_bottom_top 的模型：模型名 → (top, bottom, side)
    'map_data_node_locked': ('map_data_node_locked_top', 'map_data_node_bottom', 'map_data_node_locked'),
    'map_data_node_unlocked': ('map_data_node_unlocked_top', 'map_data_node_bottom', 'map_data_node_unlocked'),
}
DIRS = ('north', 'south', 'west', 'east', 'up', 'down')


def box(frm, to, tex, cull=False, skip=()):
    """一個元素；tex 是 str（六面同一張）或 dict（方向 → 貼圖變數）。不給 uv＝原版 auto UV（1 px = 1 texel）。"""
    faces = {}
    for d in DIRS:
        if d in skip:
            continue
        t = tex if isinstance(tex, str) else tex.get(d, tex.get('*'))
        f = {'texture': t}
        if cull:
            f['cullface'] = d
        faces[d] = f
    return {'from': list(frm), 'to': list(to), 'faces': faces}


def element_models():
    m = {}
    # 間歇泉：整格（cullface）＋頂上一圈 2 px 石唇
    rim = {'*': '#top'}
    m['geyser'] = {'parent': 'minecraft:block/block', 'textures': {
        'top': 'mcslime:block/geyser_top', 'side': 'mcslime:block/geyser', 'particle': 'mcslime:block/geyser'},
        'elements': [box((0, 0, 0), (16, 16, 16), {'up': '#top', 'down': '#top', '*': '#side'}, cull=True),
                     box((3, 16, 3), (13, 18, 5), rim, skip=('down',)),
                     box((3, 16, 11), (13, 18, 13), rim, skip=('down',)),
                     box((3, 16, 5), (5, 18, 11), rim, skip=('down',)),
                     box((11, 16, 5), (13, 18, 11), rim, skip=('down',))]}
    # Plort 門：門面朝南北（axis=x 不轉，axis=z 由 blockstate 轉 90°）
    frame = {'*': '#frame'}
    bars = [box((0, 13, 0), (16, 16, 16), frame), box((0, 0, 0), (3, 13, 16), frame),
            box((13, 0, 0), (16, 13, 16), frame)]
    m['plort_door_closed'] = {'parent': 'minecraft:block/block', 'textures': {
        'frame': 'mcslime:block/plort_door_frame', 'door': 'mcslime:block/plort_door_closed',
        'particle': 'mcslime:block/plort_door_frame'},
        'elements': bars + [box((3, 0, 0), (13, 3, 16), frame),
                            box((3, 3, 1), (13, 13, 15), {'north': '#door', 'south': '#door', '*': '#frame'})]}
    inner = {'*': '#frame', 'down': '#glow'}
    m['plort_door_open'] = {'parent': 'minecraft:block/block', 'textures': {
        'frame': 'mcslime:block/plort_door_frame', 'glow': 'mcslime:block/plort_door_open',
        'particle': 'mcslime:block/plort_door_frame'},
        'elements': [box((0, 13, 0), (16, 16, 16), inner),
                     box((0, 0, 0), (3, 13, 16), {'*': '#frame', 'east': '#glow'}),
                     box((13, 0, 0), (16, 13, 16), {'*': '#frame', 'west': '#glow'})]}
    # Plort 雕像：台座＋四層圓頂＋頭頂碗；正面朝北（blockstate 依 facing 轉）
    for k in ('idle', 'active'):
        tx = {'front': f'mcslime:block/plort_statue_{k}', 'side': 'mcslime:block/plort_statue_side',
              'top': f'mcslime:block/plort_statue_{k}_top', 'particle': 'mcslime:block/plort_statue_side'}
        body = {'north': '#front', 'up': '#top', 'down': '#side', '*': '#side'}
        m[f'plort_statue_{k}'] = {'parent': 'minecraft:block/block', 'textures': tx, 'elements': [
            box((0, 0, 0), (16, 3, 16), {'up': '#top', '*': '#side'}),
            box((1, 3, 1), (15, 9, 15), body, skip=('down',)),
            box((2, 9, 2), (14, 12, 14), body, skip=('down',)),
            box((3, 12, 3), (13, 14, 13), body, skip=('down',)),
            box((5, 14, 5), (11, 15, 11), body, skip=('down',)),
            box((6, 15, 6), (10, 16, 10), {'*': '#side', 'up': '#top'}, skip=('down',))]}
    # 極光橋：3 px 薄板（頂面貼齊 16，和碰撞箱的頂面一致）
    for k in ('faint', 'solid'):
        m[f'aurora_bridge_{k}'] = {'parent': 'minecraft:block/block', 'render_type': 'minecraft:translucent',
                                   'textures': {'all': f'mcslime:block/aurora_bridge_{k}',
                                                'particle': f'mcslime:block/aurora_bridge_{k}'},
                                   'elements': [dict(box((0, 13, 0), (16, 16, 16), '#all'), shade=False)]}
    return m


def backup(p: Path):
    if p.exists():
        bk = BACKUP / p.relative_to(ASSETS)
        if not bk.exists():
            bk.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(p, bk)


def preview(t, anim):
    names = list(t) + list(anim)
    sc, tile, cols = 5, 2, 6
    cell = N * tile * sc
    rows = (len(names) + cols - 1) // cols
    sheet = Image.new('RGBA', (cols * (cell + 8), rows * (cell + 18)), (34, 34, 40, 255))
    d = ImageDraw.Draw(sheet)
    for i, n in enumerate(names):
        im = t[n] if n in t else anim[n][0]
        tt = Image.new('RGBA', (N * tile, N * tile), (60, 66, 84, 255))
        for a in range(tile):
            for b in range(tile):
                tt.alpha_composite(im, (a * N, b * N))
        x, y = (i % cols) * (cell + 8), (i // cols) * (cell + 18)
        sheet.alpha_composite(tt.resize((cell, cell), Image.NEAREST), (x, y + 14))
        d.text((x, y), n, fill=(230, 230, 230, 255))
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEW)
    print('preview', PREVIEW.relative_to(ROOT))


def main():
    t, anim = build()
    preview(t, anim)
    if '--dry-run' in sys.argv:
        return
    for n, im in t.items():
        p = TEX / f'block/{n}.png'
        backup(p)
        im.save(p)
    meta = json.dumps({'animation': {'frametime': 4, 'interpolate': True}}, indent=2) + '\n'
    for n, fr in anim.items():
        p = TEX / f'block/{n}.png'
        backup(p)
        s = Image.new('RGBA', (N, N * len(fr)))
        for i, f in enumerate(fr):
            s.paste(f, (0, i * N))
        s.save(p)
        (p.parent / (p.name + '.mcmeta')).write_text(meta, encoding='utf-8')
    for m, (top, bottom, side) in MODELS.items():
        p = ASSETS / f'models/block/{m}.json'
        backup(p)
        p.write_text(json.dumps({'parent': 'minecraft:block/cube_bottom_top', 'textures': {
            'top': f'mcslime:block/{top}', 'bottom': f'mcslime:block/{bottom}', 'side': f'mcslime:block/{side}'}},
            indent=2) + '\n', encoding='utf-8')
    em = element_models()
    for m, js in em.items():
        p = ASSETS / f'models/block/{m}.json'
        backup(p)
        p.write_text(json.dumps(js, indent=2) + '\n', encoding='utf-8')
    print('wrote', len(t) + len(anim), 'textures,', len(MODELS) + len(em), 'models')


if __name__ == '__main__':
    main()
