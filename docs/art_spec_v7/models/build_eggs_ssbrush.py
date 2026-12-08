"""巨蛋：縮 12%＋工法 H 重畫（2026-12-09，使用者：「巨蛋要縮 12%」「你的材質請用新工具 tools/ssbrush_baker.py」）。

- 幾何：全部 7 顆都用使用者的 briar 結構（42 個三軸旋轉元素），繞底部中心 (8, 0, 8) 縮成 0.88 倍。
  SR2 `GiantEggBriar` 1.09×1.30 m → 0.98×1.17 格；縮完約 1.0×1.12 格。
- briar：使用者畫的貼圖與 UV 不動，只縮幾何。
- sea、candied：使用者 2026-12-09「這兩顆蛋用舊的版本」→ 用第三批的模型與 80×80 貼圖（備份裡的原檔），一樣只縮幾何。
- 其他 6 顆：用 tools/ssbrush_baker.py 重新打包零重疊 UV（16 texel／格），花紋全部用世界座標畫，
  所以跨過旋轉元素的接縫仍然連續；不再是 80×80（非 2 的次方）的 2D 重上色。

用法（在專案根目錄）：python -I docs/art_spec_v7/models/build_eggs_ssbrush.py [--dry-run]
預覽：build/previews/eggs_ssbrush/。
"""
from __future__ import annotations

import copy
import json
import shutil
import sys
from pathlib import Path

import numpy as np

ROOT = Path('.')
sys.path.insert(0, str(ROOT / 'tools'))
import ssbrush_baker as sb  # noqa: E402
sys.path.insert(0, str(ROOT / 'docs/art_spec_v7/models'))
import vanilla_paint as vp  # noqa: E402

RES = ROOT / 'src/main/resources/assets/mcslime'
MODELS = RES / 'models/block'
TEX = RES / 'textures/block'
PREVIEW = ROOT / 'build/previews/eggs_ssbrush'
BACKUP = ROOT / '.texture_backups/2026-12-09_eggs_ssbrush'
DRY = '--dry-run' in sys.argv
SCALE = 0.88
PIVOT = np.array([8.0, 0.0, 8.0])
B = 'mcslime:block/'


def rgb(hx):
    hx = hx.lstrip('#')
    return np.array([int(hx[i:i + 2], 16) / 255 for i in (0, 2, 4)])


def scale_model(m):
    out = copy.deepcopy(m)
    for el in out['elements']:
        for k in ('from', 'to'):
            el[k] = [round(float(v), 5) for v in (np.array(el[k]) - PIVOT) * SCALE + PIVOT]
        if 'rotation' in el and 'origin' in el['rotation']:
            el['rotation']['origin'] = [round(float(v), 5) for v in (np.array(el['rotation']['origin']) - PIVOT) * SCALE + PIVOT]
    out.pop('groups', None)
    return out


# ------------------------------------------------------------------ 世界座標的花紋工具
def cell_hash(pos, cell, seed):
    q = np.floor(pos / cell).astype(np.int64)
    h = (q[..., 0] * 73856093) ^ (q[..., 1] * 19349663) ^ (q[..., 2] * 83492791) ^ (seed * 2654435761)
    return (h & 0xFFFF) / 65535.0


def blobs(cv, cell, coverage, seed):
    """像素簇：世界座標格子裡隨機挑一些格子（2~4 px 的團），兩層不同大小疊起來，不會是單點雜訊。"""
    a = cell_hash(cv.pos, cell, seed) < coverage
    b = cell_hash(cv.pos + cell / 2, cell, seed + 7) < coverage * 0.6
    return cv.mask & (a | b)


def azimuth(cv):
    return np.arctan2(cv.pos[..., 2] - 8, cv.pos[..., 0] - 8)


# 每顆蛋：材質色階（中間那一階）＋區域圖。區域裡用 ±1 階的像素簇，大色塊的邊界乾淨（原版龍蛋、嗅探獸蛋的畫法）。
def egg_mats(spec):
    return {k: vp.Mat(c, 0.09, rim=False, ground=False, up=0.2, down=0.2) for k, c in spec.items()}


def paint_regions(cv, regions: dict, mats: dict, seed: int, steps=None):
    """regions：{材質: 遮罩}，後面的蓋前面的。"""
    keymap = np.full(cv.mask.shape, '', dtype=object)
    for k, m in regions.items():
        keymap[cv.mask & m] = k
    vp.paint(cv, keymap, seed, mats=mats, extra_steps=steps)
    return keymap


def paint_stony(cv):
    mats = egg_mats({'shell': '#464c5c', 'fleck': '#7f8698'})
    return mats, paint_regions(cv, {'shell': cv.mask, 'fleck': blobs(cv, 2.6, 0.22, 11)}, mats, 3)


def paint_sea(cv):
    y, a = cv.pos[..., 1], azimuth(cv)
    edge = 9.0 + 1.4 * np.sin(3 * a) + 0.6 * np.sin(7 * a + 1)
    edge2 = 13.2 + 0.9 * np.sin(4 * a + 2)
    mats = egg_mats({'cream': '#e4dabd', 'blue': '#3f9fe0', 'deep': '#21539f', 'foam': '#bde4f7'})
    top = y > edge
    regions = {'cream': cv.mask, 'blue': top, 'deep': (top & (y < edge + 1.8)) | (np.abs(y - edge2) < 0.6),
               'foam': top & blobs(cv, 2.2, 0.08, 21) & (y > edge + 2.5)}
    return mats, paint_regions(cv, regions, mats, 4)


def paint_painted(cv):
    y, a = cv.pos[..., 1], azimuth(cv)
    zig = 0.35 * np.abs(((y / 2.5) % 2) - 1) - 0.17           # 鋸齒邊
    mats = egg_mats({'orange': '#ec962f', 'purple': '#6249d0'})
    return mats, paint_regions(cv, {'orange': cv.mask, 'purple': np.cos(a) + zig < 0}, mats, 7)


def paint_candied(cv):
    y, a = cv.pos[..., 1], azimuth(cv)
    spiral = ((y + 3.0 * a / np.pi) / 4.5) % 1.0
    mats = egg_mats({'pink': '#f2a8ca', 'stripe': '#cf4b93', 'sugar': '#fbe2ee'})
    regions = {'pink': cv.mask, 'stripe': spiral < 0.22, 'sugar': blobs(cv, 1.8, 0.06, 31) & (spiral > 0.3)}
    return mats, paint_regions(cv, regions, mats, 9)


def paint_hen_hen(cv):
    mats = egg_mats({'cream': '#ecdcb3', 'spot': '#ad7a4e'})
    return mats, paint_regions(cv, {'cream': cv.mask, 'spot': blobs(cv, 2.2, 0.12, 41)}, mats, 10)


def paint_thunder(cv):
    y, a = cv.pos[..., 1], azimuth(cv)
    bolt = np.zeros(cv.mask.shape, bool)
    rim = np.zeros(cv.mask.shape, bool)
    for k, yc in enumerate((15.0, 11.5)):              # 上半部兩道閃電紋
        d = np.abs(y - (yc + 0.9 * (2 * np.abs(((a * 6 / np.pi + k) % 2) - 1) - 1)))
        bolt |= d < 0.55
        rim |= (d >= 0.55) & (d < 1.05)
    low = y < 8.5
    mats = egg_mats({'cream': '#e9dfba', 'green': '#336e3e', 'yellow': '#f0bf2c'})
    regions = {'cream': cv.mask, 'green': rim | (low & blobs(cv, 2.4, 0.09, 51)),
               'yellow': bolt | (low & blobs(cv, 1.8, 0.05, 52))}
    return mats, paint_regions(cv, regions, mats, 12)


PAINTERS = {'stony': paint_stony, 'painted': paint_painted, 'hen_hen': paint_hen_hen, 'thunder': paint_thunder}
KEEP_OLD = ('sea', 'candied')   # 使用者：「這兩顆蛋用舊的版本」（paint_sea／paint_candied 留著備查）


def write(path: Path, data):
    if DRY:
        print('（試跑）', path)
        return
    if path.exists():
        dst = BACKUP / path.relative_to(RES)
        dst.parent.mkdir(parents=True, exist_ok=True)
        if not dst.exists():
            shutil.copy2(path, dst)
    if hasattr(data, 'save'):
        data.save(path)
    else:
        path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    print('寫入', path)


def main():
    PREVIEW.mkdir(parents=True, exist_ok=True)
    src = BACKUP / 'models/block/giant_egg_briar.json'
    briar = json.loads((src if src.exists() else MODELS / 'giant_egg_briar.json').read_text(encoding='utf-8'))
    scaled = scale_model(briar)
    write(MODELS / 'giant_egg_briar.json', scaled)          # 使用者的 UV 與貼圖不動
    for name in KEEP_OLD:                                     # 舊版：備份裡的模型縮小，貼圖換回備份
        old = json.loads((BACKUP / f'models/block/giant_egg_{name}.json').read_text(encoding='utf-8'))
        write(MODELS / f'giant_egg_{name}.json', scale_model(old))
        if not DRY:
            shutil.copy2(BACKUP / f'textures/block/giant_egg_{name}.png', TEX / f'giant_egg_{name}.png')
            print('換回舊貼圖', TEX / f'giant_egg_{name}.png')

    white = copy.deepcopy(scaled)
    white.pop('texture_size', None)
    for el in white['elements']:
        # 工法 G：元素尺寸取整數 px（中心與旋轉不動），每一面才會剛好 16 texel／格
        f, to = np.array(el['from']), np.array(el['to'])
        c, s = (f + to) / 2, np.maximum(1, np.round(to - f))
        el['from'] = [float(v) for v in np.round(c - s / 2)]
        el['to'] = [float(v) for v in np.round(c - s / 2) + s]
        el['faces'] = {f: {'texture': '#1'} for f in el['faces']}
    for name, painter in PAINTERS.items():
        cubes = sb.parse_mc_model(white)
        removed = sb.cull_hidden_faces(cubes)
        rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
        cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
        mats, keymap = painter(cv)
        vp.finish(cv, keymap, len(name), mats=mats)
        model = sb.write_uvs_back_to_model(white, rects, W, H, B + f'giant_egg_{name}', removed)
        model['textures'] = {'0': B + f'giant_egg_{name}', 'particle': B + f'giant_egg_{name}'}
        write(MODELS / f'giant_egg_{name}.json', model)
        write(TEX / f'giant_egg_{name}.png', cv.to_image())
        sb.render_preview(cv, PREVIEW / f'giant_egg_{name}.png', f'giant_egg_{name} {W}x{H} faces={len(rects)}',
                          center=(8, 9, 8), span=24, px_per_unit=10)


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    main()
