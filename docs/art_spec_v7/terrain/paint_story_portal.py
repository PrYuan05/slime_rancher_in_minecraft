#!/usr/bin/env python3
"""島際傳送門（story_portal）：3×3 大型傳送台＋光柱（2026-12-09，使用者：「傳送門的貼圖請參考遊戲做出光柱與 3*3 的大型傳送門」
「我說的傳送門是連接島與島的傳送門」）。

SR2 依據：docs/art_spec_v7/references/machines/fandom_BlueTeleporterUnlinked.jpg：
  - 平放的寬平台，中央圓形主機；
  - 一圈米色圓環；
  - 四片往外變寬的藍色翼板；
  - 中央的光點，連線後往上射出光柱（光柱由 StoryPortalRenderer 畫，不在貼圖裡）。

方塊做法：
  - 出生台的傳送墊本來就是 3×3 個 story_portal（SpawnPlateau.buildPad）。每格依四個方向有沒有同類鄰居，算出自己在 3×3 的位置
    （StoryPortalBlock.PART）：center、四個邊（north、south、east、west，缺哪一邊就是哪一邊）、四個角、
    或 single（故事結構裡單獨放的一格）。
  - 9 格的頂面合起來是一整張 48×48 的傳送台；single 用一張 16×16 的縮小版。

貼圖：每個狀態一張 64×64 圖集（story_portal_active.png、story_portal_inactive.png），每格方塊仍是 16 texel／格。
  - (0..47, 0..47)：3×3 頂面。
  - (48..63, 0..15)：single 頂面。
  - (48..63, 16..31)：側面。
  - (48..63, 32..47)：底面。
inactive：主機光點熄滅、翼板燈條和金色燈不亮，光柱也不畫。

輸出：
  - textures/block/story_portal_{active,inactive}.png。
  - models/block/story_portal_<part>_{active,inactive}.json（20 個）。
  - blockstates/story_portal.json。
  - 舊的 story_portal_{active,inactive}.json 留給物品用（改成 single）。
寫入前備份到 .texture_backups/2026-12-09_story_portal/。預覽：build/previews/story_portal.png。
用法（專案根目錄）：python -I docs/art_spec_v7/terrain/paint_story_portal.py [--dry-run]

2026-12-10 改版（使用者：「古代劇情傳送門…修改的正確(更融入自然)」「請先參考在做 然後有需要都可以做大一點」）：
材質設定卡（Material Brief）
1. 這是什麼：SR2 島與島之間的古代傳送台，立在遺跡廣場上（docs/sr2_archkit/archkit_04_portal_top：灰石磚圓台、金色鑲嵌、
   中央發光的圓形傳送面）。原本是磨光的淡紫灰石＋高彩度藍翼板，像剛出廠的機器貼在草地上，和周圍自然地形接不起來。
2. 物理與視覺特性：風化古石（啞光、窄跨度、2~4 px 像素簇、細裂紋），外緣被青苔與草吃進來；圓環改成舊黃銅（金屬，亮邊高對比、
   面上有綠鏽點）；翼板降彩度成古代青金石藍；啟動時中央是 SR2 Ramp_PortalSurface 的粉彩彩虹漩渦（自發光，80/20：外圍石色
   低彩度，焦點高彩度）。
3. 現實參照：長青苔的古羅馬石板廣場（石縫長苔、邊角被草蓋住）；銅器的綠鏽（verdigris）。
4. 原版基準：block/chiseled_stone_bricks（1 px 斜面外框的比例）、block/mossy_stone_bricks（青苔簇的大小與位置：沿下緣與縫隙
   長、2~5 px 一簇）、block/copper 系列（舊銅的綠鏽點）。
寫入前備份到 .texture_backups/2026-12-10_natural_props/。

2026-12-11 降彩度（審查員，使用者核准：「故事傳送門兩側翅膀的顏色還是太飽和，請降飽和，讓它和周圍石材協調，發光焦點只留小面積
（80/20 原則）」）：
  - 翼板從青金石藍 #41679F（S 0.59）改成冷藍灰的古石 WING #8A93A1（S 0.14，V 和 STONE 同級），像同一塊石台上刻出的凸板，
    只比暖灰底石偏冷一點；主機圓盤用同一條色階暗一階（色階組不再多一條）。
  - 翼板燈條只留靠主機的一小段（每片 ≈ 4~6 px），發光像素合計 < 畫面 20%；彩虹核心不變。
  - 側面飾帶同樣改 WING，燈線只留每 8 px 兩點。
寫入前備份到 .texture_backups/2026-12-11_portal_sea/。
"""
from __future__ import annotations

import importlib.util
import json
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image

_spec = importlib.util.spec_from_file_location('rt', Path(__file__).with_name('repaint_terrain_30.py'))
rt = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(rt)

ROOT = rt.ROOT
RES = ROOT / 'src/main/resources/assets/mcslime'
BACKUP = ROOT / '.texture_backups/2026-12-11_portal_sea/story_portal'
PREVIEW = ROOT / 'build/previews/story_portal.png'

PARTS = ['single', 'center', 'north', 'south', 'east', 'west', 'north_east', 'north_west', 'south_east', 'south_west']
# 每個部位在 3×3 裡的 (gx, gz)：西 −1、東 +1；北 −1、南 +1
GRID = {'center': (0, 0), 'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0),
        'north_east': (1, -1), 'north_west': (-1, -1), 'south_east': (1, 1), 'south_west': (-1, 1)}

# 材質色階（暗→亮）
STONE = rt.ramp('#A39D92', 6, 0.30, 12, 20)          # 風化古石（和地圖資料節點同一種淡暖灰石，SR2 遺跡石）
CREAM = rt.ramp('#C9A862', 5, 0.34, 14, 22)          # 舊黃銅圓環、主機外圈
WING = rt.ramp('#8A93A1', 6, 0.30, 12, 20)             # 翼板：冷藍灰古石（2026-12-11 從 #41679F 降彩度，和 STONE 同明度）
MOSS = rt.ramp('#6E8C46', 4, 0.26, 12, 20)            # 青苔
VERD = rt.ramp('#5E9C86', 3, 0.20, 8, 14)             # 銅綠鏽
# SR2 Ramp_PortalSurface：粉彩彩虹（藍 → 粉 → 黃 → 綠 → 青）
RAINBOW = [np.array(c) / 255 for c in ((120, 170, 240), (236, 150, 214), (246, 222, 140), (150, 226, 150), (110, 222, 226))]
GOLD = rt.ramp('#E8B23A', 4, 0.34, 14, 18)            # 金色燈
GLOW = rt.ramp('#5FE3E0', 6, 0.50, 16, 22, 1.1, 0.45)  # 青色傳送光
DEAD = rt.ramp('#3E4A66', 4, 0.20, 8, 14)             # 熄滅的光點


def rgb8(c):
    return np.clip(np.round(np.asarray(c) * 255), 0, 255).astype(np.uint8)


def design(size: int, scale: float, active: bool, seed: int) -> np.ndarray:
    """畫一張 size×size 的傳送台頂面（scale=1 是 48 px 的 3×3 版；single 用 scale≈1/3）。回傳 RGBA uint8。"""
    rng = np.random.default_rng(seed)
    Y, X = np.mgrid[0:size, 0:size]
    c = size / 2
    dx, dy = X + 0.5 - c, Y + 0.5 - c
    r = np.hypot(dx, dy)

    # --- 底：磨光石，細砂粒 2~4 階
    f = 0.6 * _tile_noise(rng, size, 3) + 0.4 * _tile_noise(rng, size, 7)
    lv = np.digitize(f, np.quantile(f, [0.2, 0.65])) + 2
    mat = np.zeros((size, size), int)          # 0 石、1 翼、2 米、3 主機、4 光、5 金、6 燈條
    h = np.zeros((size, size))                 # 高度，用來打左上光

    # --- 翼板：四條對角線方向，從主機往外變寬（梯形），尖端切平
    for sx, sy in ([(1, 1), (1, -1), (-1, 1), (-1, -1)] if scale > 0.5 else []):   # single 太小，不畫翼板
        u = (dx * sx + dy * sy) / np.sqrt(2)                 # 沿翼長
        v = np.abs(dx * sx - dy * sy) / np.sqrt(2)           # 離中線
        r0, r1 = 8.5 * scale, 31.0 * scale
        half = 2.6 * scale + (u - r0) / (r1 - r0) * 4.6 * scale
        wing = (u > r0) & (u < r1) & (v < half)
        mat[wing] = 1; h[wing] = 1
        strip = wing & (v < max(0.7, 0.9 * scale)) & (u > r0 + 3 * scale) & (u < r0 + 8 * scale)   # 燈條只留靠主機一小段
        mat[strip] = 6

    # --- 米色圓環
    ring = (r >= 16.5 * scale) & (r < 19.5 * scale) if scale > 0.5 else (r >= 5.6) & (r < 6.9)
    mat[ring] = 2; h[ring] = 2
    # 圓環上四顆金燈（東西南北）
    for ax, ay in [(0, -1), (0, 1), (1, 0), (-1, 0)]:
        rr = 18.0 * scale if scale > 0.5 else 6.25
        lamp = np.hypot(dx - ax * rr, dy - ay * rr) < (1.3 if scale > 0.5 else 0.8)
        mat[lamp] = 5; h[lamp] = 2.2

    # --- 主機：藍色圓盤＋米色外圈＋中央光點
    hub_r = 9.5 * scale if scale > 0.5 else 4.6
    hub = r < hub_r
    mat[hub] = 3; h[hub] = 2.5
    rim = hub & (r >= hub_r - (1.2 if scale > 0.5 else 0.9))
    mat[rim] = 2
    core_r = 6.0 * scale if scale > 0.5 else 2.6
    core = r < core_r
    mat[core] = 4; h[core] = 2.3

    # --- 上色
    out = np.zeros((size, size, 4), np.uint8); out[..., 3] = 255
    up = np.roll(h, 1, 0); left = np.roll(h, 1, 1); down = np.roll(h, -1, 0); right = np.roll(h, -1, 1)
    lit_edge = (up < h) | (left < h)
    dark_edge = (down < h) | (right < h)
    cast = (up > h) | (left > h)                       # 被左上方高起的零件擋住光：投影
    ang = np.arctan2(dy, dx)
    for y in range(size):
        for x in range(size):
            m = mat[y, x]
            if m == 0:
                k = lv[y, x] - (1 if cast[y, x] else 0)
                col = STONE[k]
            elif m == 1:
                k = 3 + (1 if lit_edge[y, x] else 0) - (2 if dark_edge[y, x] else 0)
                if not (lit_edge[y, x] or dark_edge[y, x]) and abs(abs(dx[y, x]) - abs(dy[y, x])) < 0.2                         and abs(r[y, x] - 25) < 0.8:
                    k = 2                                 # 翼板上一道面板縫
                col = WING[k]
            elif m == 6:
                col = GLOW[3] if active else WING[1]
            elif m == 2:
                k = 3 + (1 if lit_edge[y, x] else 0) - (2 if dark_edge[y, x] else 0)
                col = CREAM[min(4, k)]
            elif m == 5:
                col = (GOLD[3] if lit_edge[y, x] else GOLD[2]) if active else GOLD[0]
            elif m == 3:
                k = 3 + (1 if lit_edge[y, x] else 0) - (2 if dark_edge[y, x] else 0)
                col = WING[max(0, k - 1)]   # 主機圓盤：同一條藍灰石色階，暗一階
            else:   # 光點：中央最亮，兩條螺旋亮紋
                rr = r[y, x] / core_r
                sw = np.cos(2 * ang[y, x] + rr * 4.0)
                if active:   # 粉彩彩虹漩渦：色相沿螺旋轉，中心洗白
                    tt = ((ang[y, x] / (2 * np.pi) + rr * 0.6) % 1.0) * len(RAINBOW)
                    col = RAINBOW[int(tt) % len(RAINBOW)]
                    light = 0.55 if rr < 0.3 else 0.25 if sw > 0.3 else 0.0
                    col = col + (1 - col) * light
                    if rr > 0.85:
                        col = col * 0.82
                else:
                    k = 2 if (sw > 0.5 and rr < 0.8) else 1 if rr < 0.85 else 0
                    col = DEAD[k]
            out[y, x, :3] = rgb8(col)
    # 風化：石面細裂紋、銅環綠鏽點、外緣青苔往內吃（越靠外越多；只長在石面與翼板尖端，不蓋圓環和主機）
    edge = np.minimum.reduce([X, Y, size - 1 - X, size - 1 - Y]).astype(float)
    mn = 0.55 * _tile_noise(rng, size, 4) + 0.45 * _tile_noise(rng, size, 9)
    mn = (mn - mn.min()) / (np.ptp(mn) + 1e-9)
    reach = 5.0 * scale if scale > 0.5 else 1.6
    moss = ((mat == 0) | ((mat == 1) & (r > 26 * scale))) & (mn > 0.32 + 0.5 * np.clip(edge / reach, 0, 1.4))
    for y in range(size):
        for x in range(size):
            if moss[y, x]:
                k = 1 + (1 if mn[y, x] > 0.62 else 0) + (1 if (y > 0 and not moss[y - 1, x]) else 0)
                out[y, x, :3] = rgb8(MOSS[min(3, k)])
            elif mat[y, x] == 2 and active is not None and mn[y, x] > 0.78:
                out[y, x, :3] = rgb8(VERD[1 if mn[y, x] < 0.9 else 2])
    if scale > 0.5:   # 三條細裂紋（1 px，沿石面斜走 3~6 px，旁邊一格次暗緩衝）
        for _ in range(5):
            cx, cy = int(rng.integers(2, size - 2)), int(rng.integers(2, size - 2))
            ddx, ddy = (1 if rng.random() < 0.5 else -1), 1
            for k in range(int(rng.integers(3, 7))):
                xx, yy = (cx + ddx * (k // 2)) % size, (cy + ddy * k) % size
                if mat[yy, xx] == 0 and not moss[yy, xx]:
                    out[yy, xx, :3] = rgb8(STONE[0])
                    if mat[yy, (xx + 1) % size] == 0 and not moss[yy, (xx + 1) % size]:
                        out[yy, (xx + 1) % size, :3] = rgb8(STONE[1])
    # 整個傳送台外緣 1 px 斜面（左上亮、右下暗）
    for k, (sl, col) in enumerate([((0, slice(None)), STONE[5]), ((slice(None), 0), STONE[5]),
                                   ((size - 1, slice(None)), STONE[1]), ((slice(None), size - 1), STONE[1])]):
        sel = np.zeros((size, size), bool); sel[sl] = True
        sel &= (mat == 0) & ~moss
        out[sel, :3] = rgb8(col)
    return out


def _tile_noise(rng, size, k):
    Y, X = np.mgrid[0:size, 0:size]
    f = np.zeros((size, size))
    for a in range(-k, k + 1):
        for b in range(0, k + 1):
            if b == 0 and a <= 0:
                continue
            f += rng.normal() / np.hypot(a, b) * np.cos(2 * np.pi * (a * X + b * Y) / size + rng.uniform(0, 6.3))
    return f


def side(active: bool, seed: int) -> np.ndarray:
    """側面：古石磚（4 px 一層、錯縫），上緣 2 px 黃銅護邊＋ 1 px 暗縫，中段藍灰飾帶夾兩點燈，最下兩層長青苔。"""
    rng = np.random.default_rng(seed)
    a = np.zeros((16, 16, 4), np.uint8); a[..., 3] = 255
    for y in range(16):
        c = y // 4; off = (c % 2) * 4
        for x in range(16):
            xx = (x - off) % 8
            if y % 4 == 3 or xx == 7:
                k = 0
            elif y % 4 == 0 or xx == 0:
                k = 4
            elif xx == 6 or y % 4 == 2:
                k = 2
            else:
                k = 3 if rng.random() < 0.6 else 2
            a[y, x, :3] = rgb8(STONE[k])
    for y in range(12, 16):
        for x in range(16):
            if rng.random() < (0.25 + 0.15 * (y - 12)):
                a[y, x, :3] = rgb8(MOSS[1 + (1 if rng.random() < 0.4 else 0)])
    for x in range(16):
        a[0, x, :3] = rgb8(CREAM[4]); a[1, x, :3] = rgb8(CREAM[3]); a[2, x, :3] = rgb8(STONE[1])
        a[6, x, :3] = rgb8(WING[4]); a[7, x, :3] = rgb8(WING[3])
        a[8, x, :3] = rgb8(GLOW[3] if active and x % 8 in (3, 4) else WING[2])
        a[9, x, :3] = rgb8(WING[1])
    return a


def bottom(seed: int) -> np.ndarray:
    """底面：整面古石磚（和側面同磚形，沒有飾帶和青苔）。"""
    rng = np.random.default_rng(seed)
    a = np.zeros((16, 16, 4), np.uint8); a[..., 3] = 255
    for y in range(16):
        off = ((y // 4) % 2) * 4
        for x in range(16):
            xx = (x - off) % 8
            k = 0 if (y % 4 == 3 or xx == 7) else 4 if (y % 4 == 0 or xx == 0) else 2 if (xx == 6 or y % 4 == 2) else (3 if rng.random() < 0.6 else 2)
            a[y, x, :3] = rgb8(STONE[max(0, k - 1)])
    return a


def atlas(active: bool) -> Image.Image:
    a = np.zeros((64, 64, 4), np.uint8)
    a[0:48, 0:48] = design(48, 1.0, active, 7)
    a[0:16, 48:64] = design(16, 1 / 3, active, 8)
    a[16:32, 48:64] = side(active, 9)
    a[32:48, 48:64] = bottom(10)
    a[48:64, 0:64] = np.tile(bottom(11), (1, 4, 1))   # 沒用到的區域也填同材質，mipmap 不滲色
    a[32:48, 0:48] = np.where(a[32:48, 0:48, 3:4] > 0, a[32:48, 0:48], a[32:48, 0:48])
    return Image.fromarray(a, 'RGBA')


def model(part: str, state: str) -> dict:
    """完整方塊，頂面取 3×3 的那一格（UV 單位 = 64 px 貼圖的 1/4 px）。"""
    if part == 'single':
        top = [12, 0, 16, 4]
    else:
        gx, gz = GRID[part]
        top = [(gx + 1) * 4, (gz + 1) * 4, (gx + 1) * 4 + 4, (gz + 1) * 4 + 4]
    tex = f'mcslime:block/story_portal_{state}'
    side_uv = [12, 4, 16, 8]
    faces = {'up': {'uv': top, 'texture': '#portal', 'cullface': 'up'},
             'down': {'uv': [12, 8, 16, 12], 'texture': '#portal', 'cullface': 'down'}}
    for f in ('north', 'south', 'east', 'west'):
        faces[f] = {'uv': side_uv, 'texture': '#portal', 'cullface': f}
    return {'parent': 'minecraft:block/block',
            'textures': {'portal': tex, 'particle': tex},
            'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': faces}]}


def blockstate() -> dict:
    v = {}
    for state, on in (('active', 'true'), ('inactive', 'false')):
        for p in PARTS:
            v[f'active={on},part={p}'] = {'model': f'mcslime:block/story_portal_{p}_{state}'}
    return {'variants': v}


def write(path: Path, data, dry: bool):
    if dry:
        print('dry', path.relative_to(ROOT))
        return
    if path.exists():
        bk = BACKUP / path.relative_to(RES)
        if not bk.exists():
            bk.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(path, bk)
    path.parent.mkdir(parents=True, exist_ok=True)
    if isinstance(data, Image.Image):
        data.save(path)
    else:
        path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8')
    print('wrote', path.relative_to(ROOT))


def preview(imgs: dict[str, Image.Image]):
    sheet = Image.new('RGBA', (len(imgs) * (64 * 6 + 12), 64 * 6), (34, 34, 40, 255))
    for i, im in enumerate(imgs.values()):
        sheet.alpha_composite(im.resize((384, 384), Image.NEAREST), (i * (384 + 12), 0))
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEW)


def main():
    dry = '--dry-run' in sys.argv
    imgs = {s: atlas(s == 'active') for s in ('active', 'inactive')}
    preview(imgs)
    print('preview', PREVIEW)
    for s, im in imgs.items():
        write(RES / f'textures/block/story_portal_{s}.png', im, dry)
        for p in PARTS:
            write(RES / f'models/block/story_portal_{p}_{s}.json', model(p, s), dry)
        # 舊模型名稱留給物品（items/story_portal.json 指到 story_portal_active）：改成 single
        write(RES / f'models/block/story_portal_{s}.json', model('single', s), dry)
    write(RES / 'blockstates/story_portal.json', blockstate(), dry)


if __name__ == '__main__':
    main()
