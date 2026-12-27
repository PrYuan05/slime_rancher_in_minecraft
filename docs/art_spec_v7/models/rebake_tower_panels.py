"""三格高設備塔（Plort 收集器、自動餵食器、音樂盒）的面板重做（2026-12-09）。

2026-12-25 起這些模型改由 docs/art_spec_v7/facilities/build_ranch_machines.py 產生。這支留著當紀錄，不要再執行，會蓋掉新的模型。

使用者看了塔的截圖：「這些面板都修一下」。

問題：面板（螢幕、餵食面板、進料口、喇叭、Lv2/Lv3 加裝的米色面板）在 texel 密度那一輪被切成上下兩塊
（y=16 的方塊邊界），兩塊各自用原版自動 UV：下半塊取 16×16 圖示的「上面」幾列、上半塊取「下面」幾列，
所以圖示被切開、上下顛倒疊在一起（螢幕的藍條跑到最上面、餵食面板的 +／− 被切半、進料口只剩半圈）。

做法（工法 H）：
- 同一塊面板的上下兩塊合回一個元素（模型座標允許 −16～32，不需要為了 UV 切開）。
- 每個塔模型的面板一起打包成一張零重疊 UV 的貼圖 `<模型>_panels.png`，16 texel／格，照面板實際大小畫，
  不再把 16×16 的圖示塞進 8×12 的面。
- 正面的圖案用程式畫（vanilla_paint 色階）：
  - 螢幕：深藍外框、青色螢幕、兩行字、萊姆綠的量條。
  - 進料口：米色板、萊姆綠圓環、深色洞口（上緣有陰影）。
  - 餵食面板：深藍板、上下兩顆米色圓鈕，分別是 + 和 −，底下一盞萊姆綠燈。
  - 喇叭：米色板、深藍喇叭盆、中間灰色防塵蓋。
  - 加裝面板：米色板、四角鉚釘、中間一條萊姆綠燈條。
- 其餘零件（柱身、底座、燈環）的貼圖和 UV 都不動。
- 物品圖示原本是「單格」那個方塊模型（每面都是平面圖示），改成縮小的塔（`<id>_item.json`）。

用法（在專案根目錄）：python -I docs/art_spec_v7/models/rebake_tower_panels.py [--dry-run]
預覽：build/previews/tower_panels/。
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
sys.path.insert(0, str(ROOT / 'docs/art_spec_v7/models'))
import ssbrush_baker as sb  # noqa: E402
import vanilla_paint as vp  # noqa: E402

RES = ROOT / 'src/main/resources/assets/mcslime'
PREVIEW = ROOT / 'build/previews/tower_panels'
BACKUP = ROOT / '.texture_backups/2026-12-09_tower_panels'
DRY = '--dry-run' in sys.argv
B = 'mcslime:block/'

TOWERS = ['plort_collector_tower', 'plort_collector_tower_lv2', 'plort_collector_tower_lv3',
          'auto_feeder_tower', 'slime_music_box_tower']
ITEMS = {'plort_collector': 'plort_collector_tower', 'auto_feeder': 'auto_feeder_tower',
         'slime_music_box': 'slime_music_box_tower'}
PANEL_TEX = {'screen', 'port_ring', 'feeder_panel', 'speaker', 'cream_panel'}

NAVY = '#4a578a'
CREAM = '#d9d2c5'
MATS = {
    'navy': vp.Mat(NAVY, 0.08, ground=False, up=0.08, down=0.08),
    'cream': vp.Mat(CREAM, 0.07, ground=False, up=0.1, down=0.1),
    'scr': vp.Mat('#369dc2', 0.08, rim=False, up=0.0, down=0.0, ground=False),
    'txt': vp.Mat('#8fe3ee', 0.06, rim=False, up=0.0, down=0.0, ground=False),
    'lime': vp.Mat('#74cc35', 0.09, rim=False, up=0.0, down=0.0, ground=False),
    'hole': vp.Mat('#2b2554', 0.07, rim=False, up=0.0, down=0.0, ground=False),
    'cone': vp.Mat('#3d4677', 0.08, rim=False, up=0.0, down=0.0, ground=False),
    'cap': vp.Mat('#a3abc0', 0.08, rim=False, up=0.0, down=0.0, ground=False),
    'rivet': vp.Mat('#8f8a9c', 0.08, rim=False, up=0.0, down=0.0, ground=False),
    'btn': vp.Mat('#ece7da', 0.07, rim=False, up=0.0, down=0.0, ground=False),
}
FRAME = {'screen': 'navy', 'feeder_panel': 'navy', 'port_ring': 'cream', 'speaker': 'cream', 'cream_panel': 'cream'}

DISPLAY_TOWER = {   # 塔高 −16～29（45 單位），縮到物品欄放得下；中心 y=6.5
    'gui': {'rotation': [30, 225, 0], 'translation': [0, 0.5, 0], 'scale': [0.3, 0.3, 0.3]},
    'ground': {'translation': [0, 3, 0], 'scale': [0.15, 0.15, 0.15]},
    'fixed': {'translation': [0, 0.5, 0], 'scale': [0.33, 0.33, 0.33]},
    'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.2, 0.2, 0.2]},
    'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 1, 0], 'scale': [0.22, 0.22, 0.22]},
    'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, 1, 0], 'scale': [0.22, 0.22, 0.22]},
}


def merge_panels(elements):
    """面板元素依（貼圖, x, z 範圍）分組，y 相接的合成一塊。回傳 (其他元素, 面板 [(kind, from, to)])。"""
    others, groups = [], {}
    for el in elements:
        f, to = el['from'], el['to']
        fd = front_dir(f, to)
        t = el['faces'].get(fd, {}).get('texture', '').lstrip('#')   # 看朝外那一面（側面常是別的貼圖）
        if t in PANEL_TEX and 'rotation' not in el and to[1] - f[1] >= 2:   # 頂蓋（1 格高的圓盤）不算
            groups.setdefault((t, f[0], f[2], to[0], to[2]), []).append((f[1], to[1]))
        else:
            others.append(el)
    panels = []
    for (t, x1, z1, x2, z2), ys in groups.items():
        ys.sort()
        lo, hi = ys[0]
        for a, b in ys[1:]:
            if abs(a - hi) < 1e-6:
                hi = b
            else:
                panels.append((t, [x1, lo, z1], [x2, hi, z2]))
                lo, hi = a, b
        panels.append((t, [x1, lo, z1], [x2, hi, z2]))
    return others, panels


def front_dir(f, to):
    """面板朝外的方向：元素中心離塔心 (8, 8) 較遠的那一軸。"""
    cx, cz = (f[0] + to[0]) / 2 - 8, (f[2] + to[2]) / 2 - 8
    if abs(cz) >= abs(cx):
        return 'south' if cz > 0 else 'north'
    return 'east' if cx > 0 else 'west'


BACK = {'south': 'north', 'north': 'south', 'east': 'west', 'west': 'east'}


def front_coords(cv, rid, f, to, face):
    """正面 texel 的 (a, b)：a＝從觀看者左邊算起的格數，b＝從上面算起的格數（texel 中心，+0.5）。"""
    m = cv.face_id == rid
    p = cv.pos[m]
    if face == 'south':
        a = p[:, 0] - f[0]
    elif face == 'north':
        a = to[0] - p[:, 0]
    elif face == 'east':
        a = to[2] - p[:, 2]
    else:
        a = p[:, 2] - f[2]
    b = to[1] - p[:, 1]
    return m, a, b


def design(kind, a, b, w, h):
    """正面圖案：回傳 (材質名陣列, 額外階數陣列)。"""
    key = np.full(a.shape, FRAME[kind], dtype=object)
    st = np.zeros(a.shape, dtype=np.int32)
    ai, bi = np.floor(a).astype(int), np.floor(b).astype(int)

    def circle(cx, cy, r_in, r_out, k, shade=0):
        d = np.hypot(a - cx, b - cy)
        sel = (d >= r_in) & (d < r_out)
        key[sel] = k
        if shade:   # 光從左上：左上半 +1、右下半 −1
            s = (a - cx) + (b - cy)
            st[sel & (s < -0.8)] += shade
            st[sel & (s > 0.8)] -= shade
        return sel

    if kind == 'screen':
        sx1, sx2, sy1, sy2 = 1, w - 1, 1, h - 4              # 螢幕
        scr = (ai >= sx1) & (ai < sx2) & (bi >= sy1) & (bi < sy2)
        key[scr] = 'scr'
        st[scr & (bi == sy1)] -= 1                           # 上緣被外框遮住的陰影
        st[scr & (ai == sx2 - 1) & (bi > sy1)] -= 1
        st[scr & (ai == sx1) & (bi > sy1)] += 1
        key[scr & (bi == sy1 + 1) & (ai >= sx1 + 1) & (ai < sx2 - 1)] = 'txt'      # 第一行字
        key[scr & (bi == sy1 + 3) & (ai >= sx1 + 1) & (ai < sx1 + 4)] = 'txt'      # 第二行（短）
        key[scr & (bi == sy2 - 2) & (ai >= sx1 + 1) & (ai < sx2 - 2)] = 'lime'     # 量條
        key[(bi == h - 2) & (ai == w // 2 - 1)] = 'lime'                           # 下面的指示燈
        key[(bi == h - 2) & (ai == w // 2)] = 'lime'
    elif kind == 'port_ring':
        cx, cy = w / 2, h / 2
        r = min(w, h) / 2
        ri = r - 1.9
        circle(cx, cy, ri, r - 0.2, 'lime', shade=1)
        hole = circle(cx, cy, 0, ri, 'hole')
        st[hole & (b - cy < -ri * 0.3)] -= 1                 # 洞口上緣在陰影裡
        st[hole & (b - cy > ri * 0.45)] += 1
    elif kind == 'feeder_panel':
        cx = w / 2
        for cy, sign in ((3.5, '+'), (9.5, '-')):          # 兩顆鈕分開（h=15：0.6～6.4、6.6～12.4），燈在第 13 列；cy 落在格子中心
            circle(cx, cy, 0, 2.95, 'btn', shade=1)
            bar = (np.abs(b - cy) < 0.5) & (np.abs(a - cx) < 1.6)
            key[bar] = 'navy'
            st[bar] = -1
            if sign == '+':
                vb = (np.abs(a - cx) <= 1.0) & (np.abs(b - cy) < 1.6)   # 寬度是偶數，直槓用 2 px
                key[vb] = 'navy'
                st[vb] = -1
        light = (bi == h - 2) & (np.abs(a - cx) < 2.5)
        key[light] = 'lime'
    elif kind == 'speaker':
        cx, cy = w / 2, h / 2
        r = min(w, h) / 2 - 0.6
        circle(cx, cy, r * 0.62, r, 'cone', shade=1)
        circle(cx, cy, r * 0.3, r * 0.62, 'cone', shade=-1)    # 內圈往裡凹：右下反而亮
        circle(cx, cy, 0, r * 0.3, 'cap', shade=1)
        st[(key == 'cone') & (np.abs(np.hypot(a - cx, b - cy) - r * 0.62) < 0.5)] -= 1   # 摺邊
    elif kind == 'cream_panel':
        for x in (1, w - 2):
            for y in (1, h - 2):
                key[(ai == x) & (bi == y)] = 'rivet'
        if h >= 8 and w >= 4:
            strip = (np.abs(a - w / 2) < 1.0) & (bi >= 3) & (bi < h - 3)
            key[strip] = 'lime'
    return key, st


def bake(name, seed):
    src = RES / f'models/block/{name}.json'
    model = json.loads(src.read_text(encoding='utf-8'))
    if 'panels' in model.get('textures', {}):
        backup = BACKUP / src.relative_to(RES)
        if not backup.exists():
            raise SystemExit(f'{name} 已經是新版，但找不到備份 {backup}，不能重做')
        model = json.loads(backup.read_text(encoding='utf-8'))
    others, panels = merge_panels(model['elements'])
    # 面板子模型：只放面板，朝塔內的背面不畫
    sub = {'parent': 'minecraft:block/block', 'elements': []}
    fronts = []
    for kind, f, to in panels:
        fd = front_dir(f, to)
        fronts.append(fd)
        sub['elements'].append({'from': f, 'to': to,
                                'faces': {fc: {'texture': '#' + kind} for fc in sb.FACES if fc != BACK[fd]}})
    cubes = sb.parse_mc_model(sub)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    keymap = np.full(cv.mask.shape, '', dtype=object)
    extra = np.zeros(cv.mask.shape, dtype=np.int32)
    for rid, r in enumerate(cv.rects):
        kind, f, to = panels[r.cube.idx]
        m = cv.face_id == rid
        keymap[m] = FRAME[kind]
        if r.face != fronts[r.cube.idx]:
            continue
        w, h = (to[2] - f[2]) if r.face in ('east', 'west') else (to[0] - f[0]), to[1] - f[1]
        m, a, b = front_coords(cv, rid, f, to, r.face)
        k, s = design(kind, a, b, round(w), round(h))
        keymap[m] = k
        extra[m] = s
    vp.paint(cv, keymap, seed, mats=MATS, extra_steps={k: extra for k in MATS})
    vp.finish(cv, keymap, seed, mats=MATS)
    baked = sb.write_uvs_back_to_model(sub, rects, W, H, B + f'{name}_panels')
    out = copy.deepcopy(model)
    used = {fc['texture'].lstrip('#') for el in others for fc in el['faces'].values()}   # 其他零件還在用的留著（例：餵食器頂蓋的 port_ring）
    out['textures'] = {k: v for k, v in model['textures'].items() if k not in PANEL_TEX or k in used}
    out['textures']['panels'] = B + f'{name}_panels'
    for el in baked['elements']:
        for fc in el['faces'].values():
            fc['texture'] = '#panels'
    out['elements'] = others + baked['elements']
    fronts_img = []
    img = cv.to_image()
    for rid, r in enumerate(cv.rects):
        if r.face == fronts[r.cube.idx]:
            fronts_img.append(img.crop((r.px, r.py, r.px + r.pw, r.py + r.ph)).resize((r.pw * 12, r.ph * 12), 0))
    if fronts_img:
        from PIL import Image
        sheet = Image.new('RGBA', (sum(f.width + 12 for f in fronts_img), max(f.height for f in fronts_img)), (40, 40, 46, 255))
        x = 0
        for f in fronts_img:
            sheet.alpha_composite(f, (x, 0))
            x += f.width + 12
        sheet.save(PREVIEW / f'{name}_fronts.png')
    sb.render_preview(cv, PREVIEW / f'{name}.png', f'{name}_panels {W}x{H} panels={len(panels)} '
                      f'colors={vp.color_count(cv, keymap)}', center=(8, 8, 8), span=40, px_per_unit=6)
    print(name, '面板', [(k, f, t) for k, f, t in panels], '貼圖', W, 'x', H)
    return out, cv.to_image()


def write(path: Path, data):
    if DRY:
        print('（試跑）', path)
        return
    if path.exists():
        dst = BACKUP / path.relative_to(RES)
        dst.parent.mkdir(parents=True, exist_ok=True)
        if not dst.exists():
            shutil.copy2(path, dst)
    path.parent.mkdir(parents=True, exist_ok=True)
    if hasattr(data, 'save'):
        data.save(path)
    else:
        path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    print('寫入', path)


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    PREVIEW.mkdir(parents=True, exist_ok=True)
    for i, name in enumerate(TOWERS):
        model, img = bake(name, 131 + 7 * i)
        write(RES / f'models/block/{name}.json', model)
        write(RES / f'textures/block/{name}_panels.png', img)
    for item, tower in ITEMS.items():
        write(RES / f'models/block/{item}_item.json', {'parent': B + tower, 'display': DISPLAY_TOWER})
        write(RES / f'items/{item}.json', {'model': {'type': 'minecraft:model', 'model': B + f'{item}_item'}})


if __name__ == '__main__':
    main()
