"""Shadow Plort 收集器的石材與底座貼圖，照 skill 工法 H 畫（2026-12-18 使用者：「平面材質太平 中間左右的1/4圓側邊沒有材質
要用工法H去繪製」）。

gen_shadow_collector.py 寫好 10 個模型（fill_0..8、claimed）之後執行：
  1. 用 tools/ssbrush_baker.py 讀模型，石材（#s*）和底座（#t*）的每一面打包成獨立、不重疊的 UV（16 texel/格，1 px 間距）。
     黃銅、錶盤、進料口和看不到的底面（#tD）不打包，保留原樣。
  2. 用世界座標著色：磚的層（每 4 px 一層）和豎縫（每 8 px，上下層錯開半塊）沿著鼓座、罩子、圓頂的圓周走，
     跨元素接得起來；朝光的面亮、背光的面暗（烘焙明暗），越高越亮；2 px 的風化像素簇；每塊石頭的上緣亮一階。
  3. 寫回 10 個模型（同一張 shadow_collector_body.png），再出 render_preview 的 6 視角加 UV 展開圖。
"""
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[2]
sys.path.insert(0, str(REPO / 'tools'))
import ssbrush_baker as sb  # noqa: E402

ROOT = REPO / 'src/main/resources/assets/mcslime'
MD = ROOT / 'models/block/shadow_plort_collector'
TEX = 'shadow_collector_body'
NAMES = [f'fill_{i}' for i in range(9)] + ['claimed']
CX, CZ = 8.0, 8.0
Y_TRAY = -3.0                    # 托盤面（設計 13）
Y_SPRING = 8.0                   # 拱心（設計 24）
LIGHT = np.array([0.55, 0.62, -0.56]); LIGHT /= np.linalg.norm(LIGHT)


def avg(name):
    a = np.asarray(Image.open(ROOT / f'textures/block/{name}.png').convert('RGB'), np.float32) / 255
    return a.reshape(-1, 3).mean(0)


def skip_set(model):
    out = set()
    for e in model['elements']:
        for f in e['faces'].values():
            t = f['texture']
            if not (t.startswith('#s') or (t.startswith('#t') and t != '#tD')):
                out.add(t)
    return out


def paint(cv, stone_ramp, trim_ramp):
    p, n = cv.pos, cv.nrm
    m = cv.mask
    owner_tex = np.full(m.shape, '', object)
    for r in cv.rects:
        owner_tex[r.py:r.py + r.ph, r.px:r.px + r.pw] = r.cube_tex
    stone = m & (owner_tex == 's')
    trim = m & (owner_tex == 't')
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    ny = n[..., 1]
    side = np.abs(ny) < 0.5
    # 烘焙明暗：朝光 +1、背光 −1；越高越亮（罩子上半 +1）
    lit = n @ LIGHT
    steps = np.where(lit > 0.45, 1, 0) - np.where(lit < -0.25, 1, 0)
    steps = steps + np.where(y > Y_SPRING + 10, 1, 0) - np.where(y < Y_TRAY - 6, 1, 0)
    # 風化簇
    steps = steps + cv.cluster_steps(cell=2.0, up=0.16, down=0.18, seed=7)
    # 每塊（每個面）的上緣亮一階、下緣暗一階
    steps = steps + cv.rim_steps(min_side=3)
    # 石材的磚紋：側面（包含罩子正牆、圓頂）每 4 px 一層，豎縫每 8 px、上下層錯半塊；沿圓周量弧長
    course = np.floor((y + 16) / 4).astype(int)
    rh = np.hypot(x - CX, z - CZ)
    ang = np.arctan2(z - CZ, x - CX)
    front = n[..., 2] < -0.9                              # 罩子正牆、拱石正面：沿 x 量
    s_arc = np.where(front, x, rh * ang)
    joint_v = np.floor(s_arc + 4 * (course % 2)) % 8 == 0
    joint_h = np.floor(y + 16) % 4 == 0
    arch_front = front & (y > Y_SPRING) & (np.hypot(x - CX, y - Y_SPRING) > 14.5)   # 拱石：本身就是一塊塊石頭，不再畫縫
    mortar = stone & side & (joint_h | joint_v) & ~arch_front
    # 圓頂（拱心以上、不是正面）：層沿仰角走（弧長 24·φ，每 4 px 一層，和牆面的層接著），豎縫沿方位角；
    # 朝上的斜面也畫，和牆面一樣深（外觀審核：圓頂磚縫比牆面淡）
    dome = stone & (y > Y_SPRING) & ~front
    phi = np.arctan2(np.maximum(y - Y_SPRING, 0), np.maximum(rh, 1e-3))
    d_arc = 24.0 * phi
    d_course = np.floor((Y_SPRING + 16 + d_arc) / 4).astype(int)
    d_joint_h = np.floor(Y_SPRING + 16 + d_arc) % 4 == 0
    d_joint_v = np.floor(rh * ang + 4 * (d_course % 2)) % 8 == 0
    mortar = np.where(dome, d_joint_h | (d_joint_v & (rh > 4)), mortar) & stone & ~arch_front
    steps = steps - np.where(mortar, 2, 0)
    # 托盤面（朝上、r < 18）：同心的一圈縫（r 12）和 4 條放射縫
    up = ny > 0.9
    tray_line = up & stone & ((np.abs(rh - 12) < 0.5) | ((np.abs(np.mod(np.degrees(ang) + 22.5, 45) - 22.5) < 2.5) & (rh < 12)))
    steps = steps - np.where(tray_line, 1, 0)
    # 托盤邊緣的石頭頂面（朝上、r > 17）：外緣受光亮一階、內緣靠托盤暗一階，中間留風化簇 → 至少 3 色
    # （外觀審核：托盤邊緣 3 塊石頭頂面只有 2 色）
    rim_top = up & stone & (rh > 17) & (y < Y_SPRING)
    steps = steps + np.where(rim_top & (rh > 22.5), 1, 0) - np.where(rim_top & (rh < 19.5), 1, 0)
    # 底座：中間一道凹槽（設計 y 2）
    groove = trim & side & (np.abs(y - (-16 + 2.5)) < 0.5)
    steps = steps - np.where(groove, 1, 0)
    cv.paint_ramp(stone_ramp, where=stone, base=3, steps=steps)
    cv.paint_ramp(trim_ramp, where=trim, base=3, steps=steps)
    cv.share_horizontal(prob=0.4, max_delta=0.1, seed=3)


def bake(name, stone_ramp, trim_ramp, preview=False):
    path = MD / f'{name}.json'
    model = json.loads(path.read_text(encoding='utf-8'))
    tex_of = {i: next((f['texture'][1] for f in e['faces'].values() if f['texture'][:2] in ('#s', '#t') and f['texture'] != '#tD'), '')
              for i, e in enumerate(model['elements'])}
    cubes = sb.parse_mc_model(model, skip_textures=skip_set(model))
    # 每面的材質（石 s／底座 t）：同一個元素可能只有部分面要打包
    # 只拿石材、底座互相剔除：黃銅蓋板蓋上（fill）和翻開（claimed）不一樣，算進去的話 10 個模型的貼圖會對不起來
    removed = sb.cull_hidden_faces([c for c in cubes if tex_of[c.idx]])
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1.0, pad=1)
    for r in rects:
        r.cube_tex = model['elements'][r.cube.idx]['faces'][r.face]['texture'][1]
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    paint(cv, stone_ramp, trim_ramp)
    out = sb.write_uvs_back_to_model(model, rects, W, H, f'mcslime:block/{TEX}', removed)
    out['textures'].pop('particle', None)
    out['textures']['particle'] = f'mcslime:block/{TEX}'
    for k in [k for k in out['textures'] if k[:1] in ('s', 't') and k != 'tD']:
        out['textures'].pop(k)
    if preview:
        sb.render_preview(cv, REPO / 'build/previews/shadow_collector_H.png', title=f'shadow_plort_collector/{name}  ({W}x{H})',
                          center=(8.0, 8.0, 8.0), span=50.0, px_per_unit=5)
    return out, cv.to_image(), (W, H)


def main():
    s_avg, t_avg = avg('shadow_collector_stone'), avg('shadow_collector_trim')
    stone_ramp = sb.hue_ramp(s_avg, steps=7, value_step=0.06)
    trim_ramp = sb.hue_ramp(t_avg, steps=7, value_step=0.06)
    images = {}
    for i, name in enumerate(NAMES):
        out, img, size = bake(name, stone_ramp, trim_ramp, preview=(name == 'fill_3'))
        images[name] = np.asarray(img)
        (MD / f'{name}.json').write_text((json.dumps(out, indent=1) + '\n').replace('\n', '\r\n'), encoding='utf-8', newline='')
    ref = images['fill_0']
    for name, a in images.items():
        assert a.shape == ref.shape and np.array_equal(a, ref), f'{name}: the stone atlas differs from fill_0'
    Image.fromarray(ref, 'RGBA').save(ROOT / f'textures/block/{TEX}.png')
    print('baked', len(NAMES), 'models into', TEX, ref.shape[1], 'x', ref.shape[0])
    print('preview', preview_full())


def preview_full(name='fill_3'):
    """整個模型（黃銅、錶盤、進料口也畫）的預覽：每一面照模型裡的貼圖和 UV 取色，6 個角度加石材貼圖的 UV 展開。"""
    from PIL import ImageDraw
    model = json.loads((MD / f'{name}.json').read_text(encoding='utf-8'))
    cubes = sb.parse_mc_model(model)
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=4.0, pad=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    cache = {}
    for r in rects:
        fc = model['elements'][r.cube.idx]['faces'][r.face]
        k = fc['texture']
        while k.startswith('#'): k = model['textures'][k[1:]]
        if k not in cache:
            cache[k] = np.asarray(Image.open(ROOT / f'textures/{k.split(":")[1]}.png').convert('RGBA'), np.float32) / 255
        T = cache[k]; th, tw = T.shape[:2]
        u0, v0, u1, v1 = fc['uv']
        jj, ii = np.mgrid[0:r.ph, 0:r.pw]
        tx = np.clip(((u0 + (u1 - u0) * (ii + .5) / r.pw) / 16 * tw).astype(int), 0, tw - 1)
        ty = np.clip(((v0 + (v1 - v0) * (jj + .5) / r.ph) / 16 * th).astype(int), 0, th - 1)
        cv.rgba[r.py:r.py + r.ph, r.px:r.px + r.pw] = T[ty, tx]
    views = [('正面 north', (0, 0.15, -1)), ('左前 3/4', (-1, 0.5, -1)), ('側面 west', (-1, 0.05, 0)),
             ('左後斜角（使用者截圖的角度）', (-1, 0.45, 0.6)), ('頂視 top', (0, 1, 0.0001)), ('低角度看鼓座和罩子的接縫', (-1, 0.12, 0.25))]
    tiles = [(t, sb.render_view(cv, d, px_per_unit=6, center=(8.0, 6.0, 8.0), span=52.0)) for t, d in views]
    tw = tiles[0][1].width
    atlas = Image.open(ROOT / f'textures/block/{TEX}.png').convert('RGBA')
    k = 3
    uv = Image.new('RGB', (atlas.width * k, atlas.height * k), (30, 30, 34))
    big = atlas.resize((atlas.width * k, atlas.height * k), Image.NEAREST)
    uv.paste(big, (0, 0), big)
    sheet = Image.new('RGB', (tw * 3 + uv.width + 40, max(tw * 2 + 60, uv.height + 40)), (20, 20, 24))
    d = ImageDraw.Draw(sheet)
    from PIL import ImageFont
    try: font = ImageFont.truetype('C:/Windows/Fonts/msjh.ttc', 15)
    except OSError: font = None
    d.text((10, 4), f'shadow_plort_collector/{name}：整個模型（工法 H 石材 + 黃銅、錶盤、進料口）', fill=(230, 230, 230), font=font)
    for i, (t, im) in enumerate(tiles):
        x, y = 10 + (i % 3) * tw, 24 + (i // 3) * (tw + 14)
        sheet.paste(im, (x, y)); d.text((x + 4, y + 2), t, fill=(240, 240, 120), font=font)
    sheet.paste(uv, (tw * 3 + 30, 24)); d.text((tw * 3 + 30, 8), f'{TEX}.png（{atlas.width}x{atlas.height}，每塊一面、不重疊）', fill=(240, 240, 120), font=font)
    out = REPO / 'build/previews/shadow_collector_H_full.png'
    sheet.save(out)
    return out


if __name__ == '__main__':
    main()
