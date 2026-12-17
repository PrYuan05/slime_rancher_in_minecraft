"""雞窩（chicken_nest）：工法 H 新做（2026-12-18，雞窩＋耕地）。

材質設定卡（Material Brief，已給使用者看：build/nest_soil_material_brief.jpg）
1. 這是什麼：SR2 野雞群的窩（nestChicken01 等），牧場外每群雞旁一個；挖起來掉自己，可以放回去當裝飾。
   2×2 格的淺碗（SR2 碗 2.2×0.8×2.2 m → 32×6×32 px）。
2. 物理與明度：乾草、細枝編成的碗 → 啞光有機纖維、溫潤窄跨度；碗內側比外側暗一階（凹面）、碗底最暗。
   style 是碗外的窩邊零件（SR2 的 branches／rocks／seaweed／shells 都是圍在碗外的一圈），candied 是粉色糖霜碗。
3. 現實參照：鳥巢與乾草堆（纖維朝同一方向繞圈）、樹枝巢、海邊卵石圈與貝殼堆。
4. 原版基準：block/hay_block_top（編織纖維密度）、block/rooted_dirt（纖維簇）→ 纖維改成沿碗的圓周繞圈。

幾何：整個窩是西北格（part=0）的模型（元素伸到 32 px，同 labyrinth_bounce_bloom），其他三格只有形狀。
碗用 2 px 格子的高度圖（碗底 2、內坡 4、碗緣 5~7、外裙 3~4）合併成方塊元素；窩邊零件另加元素。
工法 H：tools/ssbrush_baker.py 剔除被蓋住的面、每面獨立 UV（零重疊、1 px 間距、16 texel／格），世界座標著色：
乾草纖維＝沿圓周方向的 1×3 px 條紋（角度座標雜湊），跨面接得上。

輸出：models/block/chicken_nest_<style>.json、models/block/chicken_nest_part.json、
models/item/chicken_nest_<style>.json、textures/block/chicken_nest_<style>.png。預覽：build/previews/chicken_nest_h/。
用法（worktree 根目錄）：python -I docs/art_spec_v7/nest_soil/build_chicken_nest.py [--dry-run]
"""
from __future__ import annotations

import copy
import json
import math
import sys
from pathlib import Path

import numpy as np

ROOT = Path('.')
sys.path.insert(0, str(ROOT / 'tools'))
sys.path.insert(0, str(ROOT / 'docs/art_spec_v7/models'))
import ssbrush_baker as sb  # noqa: E402
import vanilla_paint as vp  # noqa: E402

RES = ROOT / 'src/main/resources/assets/mcslime'
PREVIEW = ROOT / 'build/previews/chicken_nest_h'
DRY = '--dry-run' in sys.argv
STYLES = ['grass', 'branch', 'candied', 'rock', 'seaweed', 'shell']
C = 16.0   # nest centre (model units, both x and z)

STRAW = {
    'straw': vp.Mat('#b48a4c', 0.085, rim=False, up=0.18, down=0.18),        # 碗外側、碗緣：暖黃乾草
    'inner': vp.Mat('#97703d', 0.08, rim=False, up=0.16, down=0.16, ground=False),   # 碗內坡：暗一階
    'floor': vp.Mat('#7a5732', 0.07, rim=False, up=0.14, down=0.14, ground=False),   # 碗底：最暗
}
CANDY = {
    'straw': vp.Mat('#e69ac0', 0.075, rim=False, up=0.16, down=0.16, extra=['#fff0f6']),   # 粉色糖霜
    'inner': vp.Mat('#cf7fa9', 0.07, rim=False, up=0.14, down=0.14, ground=False),
    'floor': vp.Mat('#b06a8f', 0.07, rim=False, up=0.12, down=0.12, ground=False),
    'sprinkle_a': vp.Mat('#7fd3e8', 0.06, rim=False, up=0.0, down=0.0, ground=False),
    'sprinkle_b': vp.Mat('#f2d35c', 0.06, rim=False, up=0.0, down=0.0, ground=False),
    'sprinkle_c': vp.Mat('#9bdc7a', 0.06, rim=False, up=0.0, down=0.0, ground=False),
}
TRIM = {
    'branch': vp.Mat('#5f3d27', 0.08, rim=False, up=0.15, down=0.2),          # 深褐細枝，比碗暗、略紅
    'rock': vp.Mat('#8c8985', 0.09, rim=False, up=0.2, down=0.2),            # 灰石塊
    'seaweed': vp.Mat('#3f7a5e', 0.08, rim=False, up=0.16, down=0.2),        # 暗青綠海草
    'shell': vp.Mat('#e6d6c0', 0.07, rim=False, up=0.18, down=0.12, extra=['#e7b3ad']),   # 米白貝殼＋淡粉
}


def hsh(*v) -> float:
    h = 0x9E3779B1
    for x in v:
        h = (h ^ (int(x) * 0x85EBCA6B)) * 0xC2B2AE35 & 0xFFFFFFFF
    return (h >> 8 & 0xFFFF) / 65535.0


def bowl() -> list[tuple[tuple, str]]:
    """2 px 格的高度圖 → 合併成方塊元素。回傳 [((x0,y0,z0,x1,y1,z1), 材質)]。"""
    n = 16
    hm = np.zeros((n, n), int)
    key = np.full((n, n), '', object)
    for i in range(n):
        for k in range(n):
            x, z = 2 * i + 1, 2 * k + 1
            d = math.hypot(x - C, z - C)
            if d > 15.2:
                continue
            if d <= 6.5:
                hm[i, k], key[i, k] = 2, 'floor'
            elif d <= 9.5:
                hm[i, k], key[i, k] = 4, 'inner'
            elif d <= 12.8:
                hm[i, k], key[i, k] = 6 + (1 if hsh(i, k, 1) < 0.3 else 0) - (1 if hsh(i, k, 2) < 0.2 else 0), 'straw'
            else:
                hm[i, k], key[i, k] = 3 + (1 if hsh(i, k, 3) < 0.5 else 0), 'straw'
    used = np.zeros((n, n), bool)
    out = []
    for i in range(n):
        for k in range(n):
            if used[i, k] or hm[i, k] == 0:
                continue
            h, kk = hm[i, k], key[i, k]
            w = 1
            while i + w < n and not used[i + w, k] and hm[i + w, k] == h and key[i + w, k] == kk:
                w += 1
            d = 1
            while k + d < n and all(not used[i + a, k + d] and hm[i + a, k + d] == h and key[i + a, k + d] == kk for a in range(w)):
                d += 1
            used[i:i + w, k:k + d] = True
            out.append(((2 * i, 0, 2 * k, 2 * (i + w), int(h), 2 * (k + d)), kk))
    return out


def trim(style: str) -> list[tuple[tuple, str, dict | None]]:
    """窩邊零件：((from+to), 材質, rotation)。"""
    out = []
    if style == 'branch':   # 細枝橫跨在碗緣上，五根，往不同方向斜
        for j in range(5):
            a = j * 2 * math.pi / 5 + 0.4
            cx, cz = C + math.cos(a) * 12.5, C + math.sin(a) * 12.5
            ln = 9 + int(hsh(j, 7) * 4)
            ang = [-45, -22.5, 0, 22.5, 45][j % 5]
            x0, z0 = round(cx - ln / 2), round(cz - 0.5)
            x0, z0 = max(1, min(31 - ln, x0)), max(1, min(30, z0))
            out.append(((x0, 6, z0, x0 + ln, 7, z0 + 1), 'branch', {'origin': [cx, 6, cz], 'axis': 'y', 'angle': ang}))
            out.append(((round(cx) - 1, 6, round(cz) - 2, round(cx), 7, round(cz) + 2), 'branch',
                        {'origin': [cx, 6, cz], 'axis': 'y', 'angle': -ang if ang else 45}))
    elif style == 'rock':   # 外裙上一圈石塊
        for j in range(8):
            a = j * 2 * math.pi / 8 + 0.2
            r = 13.6
            cx, cz = C + math.cos(a) * r, C + math.sin(a) * r
            s = 3 + (1 if hsh(j, 9) < 0.5 else 0)
            hgt = 2 + (1 if hsh(j, 10) < 0.5 else 0)
            x0, z0 = round(cx - s / 2), round(cz - s / 2)
            x0, z0 = max(0, min(32 - s, x0)), max(0, min(32 - s, z0))
            out.append(((x0, 3, z0, x0 + s, 3 + hgt, z0 + s), 'rock', None))
    elif style == 'seaweed':   # 海草片垂掛在碗緣外側
        for j in range(6):
            a = j * 2 * math.pi / 6 + 0.5
            cx, cz = C + math.cos(a) * 13.0, C + math.sin(a) * 13.0
            deg = (-math.degrees(a)) % 180
            snap = min([-45, -22.5, 0, 22.5, 45], key=lambda v: abs(((deg - 90) - v + 90) % 180 - 90))
            x0, z0 = round(cx - 2), round(cz - 0.5)
            x0, z0 = max(0, min(28, x0)), max(0, min(31, z0))
            out.append(((x0, 2, z0, x0 + 4, 8, z0 + 1), 'seaweed', {'origin': [cx, 2, cz], 'axis': 'y', 'angle': snap}))
    elif style == 'shell':   # 碗緣上一圈貝殼
        for j in range(7):
            a = j * 2 * math.pi / 7 + 0.3
            cx, cz = C + math.cos(a) * 12.0, C + math.sin(a) * 12.0
            w, d = (3, 2) if j % 2 else (2, 2)
            x0, z0 = round(cx - w / 2), round(cz - d / 2)
            out.append(((x0, 6, z0, x0 + w, 7, z0 + d), 'shell', None))
    return out


def white(style: str):
    els, keys = [], []
    for b, k in bowl():
        els.append({'from': list(b[:3]), 'to': list(b[3:]), 'faces': {f: {'texture': '#t'} for f in sb.FACES}})
        keys.append(k)
    for b, k, rot in trim(style):
        e = {'from': list(b[:3]), 'to': list(b[3:]), 'faces': {f: {'texture': '#t'} for f in sb.FACES}}
        if rot:
            e['rotation'] = rot
        els.append(e)
        keys.append(k)
    return {'parent': 'minecraft:block/block', 'ambientocclusion': False, 'elements': els}, keys


def design(cv: sb.ScreenSpaceCanvas, keymap: np.ndarray, style: str, seed: int):
    p, n = cv.pos, cv.nrm
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    ang = np.arctan2(z - C, x - C)
    rad = np.hypot(x - C, z - C)
    bowlm = cv.mask & np.isin(keymap, ['straw', 'inner', 'floor'])
    steps = np.zeros(keymap.shape, np.int32)
    # straw fibres wound round the bowl: 1 px wide, 3~4 px long along the circumference, one step up or down
    seg = np.floor(ang * rad / 3.5 + (np.floor(rad) % 2) * 0.5).astype(np.int64)
    ring = np.floor(rad).astype(np.int64)
    lay = np.floor(y).astype(np.int64)
    hv = ((seg * 73856093) ^ (ring * 19349663) ^ (lay * 83492791) ^ seed) & 0xFFFF
    r = hv / 65535.0
    steps[bowlm & (r < 0.28)] += 1
    steps[bowlm & (r > 0.74)] -= 1
    # loose straw ends sticking out of the rim top (a lighter fleck)
    top = n[..., 1] > 0.5
    steps[bowlm & top & (keymap == 'straw') & (r > 0.5) & (r < 0.56)] += 1
    if style == 'candied':
        q = np.floor(p).astype(np.int64)
        h2 = (((q[..., 0] * 92837111) ^ (q[..., 1] * 689287499) ^ (q[..., 2] * 283923481) ^ 77) & 0xFFFF) / 65535.0
        spr = bowlm & top & (keymap == 'straw')
        keymap[spr & (h2 < 0.05)] = 'sprinkle_a'
        keymap[spr & (h2 >= 0.05) & (h2 < 0.10)] = 'sprinkle_b'
        keymap[spr & (h2 >= 0.10) & (h2 < 0.14)] = 'sprinkle_c'
    return keymap, {'straw': steps, 'inner': steps, 'floor': steps}


def bake(style: str, seed: int = 4401):
    model, keys = white(style)
    cubes = sb.parse_mc_model(model)
    removed = sb.cull_hidden_faces(cubes)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    keymap = vp.keymap_from_faces(cv, lambda r: keys[r.cube.idx])
    keymap, extra = design(cv, keymap, style, seed)
    mats = dict(CANDY if style == 'candied' else STRAW)
    mats.update({k: v for k, v in TRIM.items() if k in set(keys)})
    vp.paint(cv, keymap, seed, mats=mats, extra_steps=extra)
    if style == 'shell':   # every other shell is the pale pink one
        m = cv.mask & (keymap == 'shell') & (np.floor(cv.pos[..., 0] / 5).astype(int) % 2 == 0)
        cv.rgba[m, :3] = np.asarray(vp.rgb('#e7b3ad'), np.float32)
    vp.finish(cv, keymap, seed, mats=mats)
    tex = f'mcslime:block/chicken_nest_{style}'
    out = sb.write_uvs_back_to_model(model, rects, W, H, tex, removed)
    out['textures'] = {'0': tex, 'particle': tex}
    for el in out['elements']:
        for f in el['faces'].values():
            f['texture'] = '#0'
    sb.render_preview(cv, PREVIEW / f'chicken_nest_{style}.png',
                      f'chicken_nest_{style} {W}x{H} faces={len(rects)} els={len(out["elements"])}',
                      center=(16, 4, 16), span=36, px_per_unit=8)
    return out, cv.to_image()


def item_model(block_model: dict) -> dict:
    """物品：整個窩平移到 -8..24（中心對齊格子中心），縮小放在物品欄裡。"""
    m = copy.deepcopy(block_model)
    m['parent'] = 'minecraft:block/block'
    for el in m['elements']:
        el['from'] = [el['from'][0] - 8, el['from'][1], el['from'][2] - 8]
        el['to'] = [el['to'][0] - 8, el['to'][1], el['to'][2] - 8]
        if 'rotation' in el:
            o = el['rotation']['origin']
            el['rotation']['origin'] = [o[0] - 8, o[1], o[2] - 8]
    m['display'] = {
        'gui': {'rotation': [30, 225, 0], 'translation': [0, 2, 0], 'scale': [0.42, 0.42, 0.42]},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.25, 0.25, 0.25]},
        'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [0.4, 0.4, 0.4]},
        'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.3, 0.3, 0.3]},
        'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 2, 0], 'scale': [0.3, 0.3, 0.3]},
        'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, 2, 0], 'scale': [0.3, 0.3, 0.3]},
    }
    return m


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    for style in STYLES:
        model, img = bake(style)
        print(style, 'elements', len(model['elements']), 'texture', img.size)
        if DRY:
            continue
        (RES / f'models/block/chicken_nest_{style}.json').write_text(json.dumps(model, indent=1) + '\n', encoding='utf-8')
        (RES / f'models/item/chicken_nest_{style}.json').write_text(json.dumps(item_model(model), indent=1) + '\n', encoding='utf-8')
        img.save(RES / f'textures/block/chicken_nest_{style}.png')
    if not DRY:
        part = {'parent': 'minecraft:block/block', 'textures': {'particle': 'mcslime:block/chicken_nest_grass'}, 'elements': []}
        (RES / 'models/block/chicken_nest_part.json').write_text(json.dumps(part, indent=1) + '\n', encoding='utf-8')


if __name__ == '__main__':
    main()
