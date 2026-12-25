"""第三批其餘的 Prisma 機關改用工法 H（2026-12-09，使用者：「你的材質請用新工具 tools/ssbrush_baker.py」）。

2026-12-25 起，獎盃 prisma_core_trophy 改由 docs/art_spec_v7/labyrinth/build_ornaments.py 產生；再跑這支會蓋回舊的樣子。

幾何不動（第三批 build_prisma_models.py 的模型），只把貼圖換成零重疊 UV＋原版式著色（vanilla_paint）：
- 主控台、獎盃（＋物品模型）、穩定閘門、不穩定牆、日晷門（關／開）、能量導管（中心＋各方向的管，關／開）。
- 動畫貼圖的面（.mcmeta：screen、gem、field、rainbow、dial、tarr、導管開啟時的 pipe）保留原 UV 與貼圖，不打包。
- 同一組的模型共用一張圖集（例：獎盃和獎盃物品、導管的各個零件）。同樣的元素只打包一次；
  每個模型各自判斷哪些面被貼死（某個模型裡看不到的面，在別的模型裡可能看得到）。
- tarr_growth 全部是動畫貼圖，不用改。

用法（在專案根目錄）：python -I docs/art_spec_v7/models/rebake_prisma_devices.py [--dry-run]
預覽：build/previews/prisma_devices/。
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
MODELS = RES / 'models/block'
TEX = RES / 'textures/block'
PREVIEW = ROOT / 'build/previews/prisma_devices'
BACKUP = ROOT / '.texture_backups/2026-12-09_prisma_devices_ssbrush'
DRY = '--dry-run' in sys.argv
B = 'mcslime:block/'

ANIMATED = {'screen', 'gem', 'field', 'rainbow', 'dial', 'tarr'}
# 組名 → (模型們, 額外不打包的貼圖變數)
GROUPS = {
    'prisma_core_console': (['prisma_core_console'], set()),
    'prisma_core_trophy': (['prisma_core_trophy', 'prisma_core_trophy_item'], set()),
    'stabilizing_gate': (['stabilizing_gate'], set()),
    'shadow_sundial_door': (['shadow_sundial_door_off', 'shadow_sundial_door_on'], set()),
    'energy_conduit_off': (['energy_conduit_off', 'energy_conduit_north_off', 'energy_conduit_up_off',
                            'energy_conduit_down_off'], set()),
    # 開啟時管子是動畫貼圖（prisma_conduit_on），只打包黃銅環
    'energy_conduit_on': (['energy_conduit_on', 'energy_conduit_item', 'energy_conduit_north_on',
                           'energy_conduit_up_on', 'energy_conduit_down_on'], {'pipe'}),
}


def load(name):
    """讀模型；有備份就讀備份（第三批的原始版本），重跑結果才會一樣。"""
    b = BACKUP / 'models/block' / f'{name}.json'
    p = b if b.exists() else MODELS / f'{name}.json'
    return json.loads(p.read_text(encoding='utf-8'))


def sig(el):
    return json.dumps([el['from'], el['to'], el.get('rotation')], sort_keys=True)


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


def rebake(group, names, skip_extra, seed):
    skip = {'#' + s for s in ANIMATED | skip_extra}
    models = {n: load(n) for n in names}
    union, where_in = [], {}        # 不重複的元素；sig → union 編號
    kept = {}                        # (union 編號, 面) → 材質（任一模型看得到就打包）
    per_model_keep = {}
    for n, m in models.items():
        cubes = sb.parse_mc_model(m, skip_textures=skip)
        sb.cull_hidden_faces(cubes)
        keep = set()
        for c, el in zip(cubes, m['elements']):
            s = sig(el)
            if s not in where_in:
                where_in[s] = len(union)
                union.append({'from': el['from'], 'to': el['to'], **({'rotation': el['rotation']} if 'rotation' in el else {}),
                              'faces': {}})
            u = where_in[s]
            for f in c.faces:
                key = el['faces'][f]['texture'].lstrip('#')
                kept[(u, f)] = key
                keep.add(f)
                union[u]['faces'][f] = {'texture': '#' + key}
            per_model_keep[(n, id(el))] = set(c.faces)
    for el in union:
        if not el['faces']:
            el['faces'] = {}
    white = {'elements': [e for e in union]}
    cubes = sb.parse_mc_model(white)
    for c in cubes:                  # 只打包上面決定要保留的面
        c.faces = [f for f in sb.FACES if (c.idx, f) in kept]
    rects, W, H = sb.pack_unique_uvs(cubes, ppm=1)
    cv = sb.ScreenSpaceCanvas(cubes, rects, W, H)
    keymap = vp.keymap_from_faces(cv, lambda r: kept[(r.cube.idx, r.face)])
    steps = None
    if group.startswith('energy_conduit'):
        # 使用者 2026-12-09：導管「太平坦」→ 管子當圓柱（中心球＋往外的管），黃銅環當圓盤邊，用假法線做立體明暗
        pseudo = cv.pos - 8.0
        for rid, r in enumerate(cv.rects):
            out_axes = [a for a in range(3) if r.cube.frm[a] < 5 or r.cube.to[a] > 11]
            if out_axes and r.cube.to[out_axes[0]] - r.cube.frm[out_axes[0]] < 7:   # 往外伸的管：去掉沿管方向的分量
                m = cv.face_id == rid
                pseudo[m, out_axes[0]] = 0.0
        form = vp.form_steps(cv, pseudo, levels=2, face_weight=0.3)
        steps = {'pipe': form, 'brass': form}
    vp.paint(cv, keymap, seed, extra_steps=steps)
    # 黃銅沿長軸的亮帶（從 45° 兩側各刷一道，吸回色階後變成亮一兩階）
    for eye, x in (((1, 0.35, -1), 2.5), ((-1, 0.35, -1), -2.5)):
        cv.screen_space_brush(eye, (8, 8, 8), (x, -16), (x, 16), 1.0, (1.0, 0.92, 0.62), opacity=0.5, hardness=0.6,
                              where=keymap == 'brass')
    if (keymap == 'core').any():   # 不穩定牆的核心：幾道亮紫的能量紋
        for eye in ((0, 0, -1), (1, 0, 0), (0, 0, 1), (-1, 0, 0), (0, 1, 0)):
            cv.screen_space_brush(eye, (8, 8, 8), (-6, -4), (5, 6), 0.6, vp.rgb('#b07cf0'), opacity=0.9, hardness=0.8,
                                  where=keymap == 'core')
            cv.screen_space_brush(eye, (8, 8, 8), (-2, 6), (6, -5), 0.6, vp.rgb('#b07cf0'), opacity=0.9, hardness=0.8,
                                  where=keymap == 'core')
    vp.finish(cv, keymap, seed)
    uv_of = {(r.cube.idx, r.face): [round(r.px / W * 16, 4), round(r.py / H * 16, 4),
                                     round((r.px + r.pw) / W * 16, 4), round((r.py + r.ph) / H * 16, 4)] for r in rects}
    out = {}
    for n, m in models.items():
        mm = copy.deepcopy(m)
        cubes_n = sb.parse_mc_model(m, skip_textures=skip)
        sb.cull_hidden_faces(cubes_n)
        for c, el in zip(cubes_n, mm['elements']):
            u = where_in[sig(el)]
            faces = {}
            for f, d in el['faces'].items():
                if d.get('texture') in skip:
                    faces[f] = d                       # 動畫貼圖：原樣保留
                elif f in c.faces:
                    nd = {k: v for k, v in d.items() if k not in ('uv', 'texture', 'rotation')}
                    nd['uv'] = uv_of[(u, f)]
                    nd['texture'] = '#0'
                    faces[f] = nd
            el['faces'] = faces
        tex = {k: v for k, v in mm.get('textures', {}).items() if '#' + k in skip}
        tex['0'] = B + group
        tex['particle'] = B + group
        mm['textures'] = tex
        mm.pop('texture_size', None)
        out[n] = mm
    sb.render_preview(cv, PREVIEW / f'{group}.png', f'{group} {W}x{H} faces={len(rects)} colors={vp.color_count(cv, keymap)}')
    return out, cv.to_image()


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    PREVIEW.mkdir(parents=True, exist_ok=True)
    for i, (group, (names, skip_extra)) in enumerate(GROUPS.items()):
        models, img = rebake(group, names, skip_extra, 61 + 7 * i)
        for n, m in models.items():
            write(MODELS / f'{n}.json', m)
        write(TEX / f'{group}.png', img)


if __name__ == '__main__':
    main()
