"""迷宮手輪閥 labyrinth_pipe_valve 的模型（SR2 labyPipeDecoValve_01，sr2_resource 實測）。

SR2 原檔（公尺，軸向 y）：底座圓鼓半徑 2.1、高 1.45（y -0.45..1.0）；圓頂半徑 1.25（1.0..1.6）；頂蓋半徑 0.65；
軸半徑 0.21（1.75..2.5）；三輻手輪 y 2.5..3.25，輻條在 0/120/240 度，末端握把伸到半徑 1.7。
水道入口那四座的場景縮放是 0.58，迷宮換算 1 m = 0.7 格，所以 1 m = 0.58 x 0.7 x 16 = 6.5 px：
圓鼓直徑約 28 px、全長約 24 px（1.5 格），手輪半徑約 11 px。

寫在「軸向 +y、底面貼著 y=0」的本地座標（像素，方塊中心 x=z=8），再依 facing 轉到世界座標：
  - 方塊模型 models/block/pipe_valve/<facing>_<offset>.json：靜態的底座（圓鼓、圓頂、頂蓋、軸），
    offset 是 none／x／y／z：整個閥往世界 +x、+y 或 +z 移半格（8 px），讓它坐在 2x2 水管側面的中線上
    （中線落在兩格之間）。沿著閥自己軸向的偏移沒有意義，當成 none（渲染器也一樣）。
  - 零件模型 models/part/labyrinth_valve_wheel_*.json：會轉的手輪（輪轂、一根輻條），本地座標，
    由 LabyrinthValveRenderer 轉到 facing、繞軸轉，輻條畫三次（120 度）。
圓用 2 px 一列切成長方形（和 gen_pipe_fittings.py 一樣），三張既有的銅配件貼圖（本體、亮帶、暗面），
每面的 UV 照原版自動 UV（16 texel/格，工法 G），座標超出 0..16 的面把 UV 平移回貼圖內。
用法：python -I docs/art_spec_v7/labyrinth/gen_valve_models.py
"""
import json, math, os

ROOT = 'src/main/resources/assets/mcslime'
TEX = 'mcslime:block/labyrinth_pipe_fitting'
TEXS = {'t': TEX, 'l': TEX + '_light', 'd': TEX + '_dark'}
FACES = ('north', 'south', 'east', 'west', 'up', 'down')


def rows(r_out, r_in=None):
    """以 2 px 一列把圓（或圓環）切成長方形 [(a0, a1, b0, b1)]，圓心在 0。"""
    out = []
    R = int(math.ceil(r_out))
    for v in range(-R - (R % 2), R + 1, 2):
        vc = v + 1
        if abs(vc) >= r_out: continue
        wo = int(math.sqrt(r_out * r_out - vc * vc) + 0.5)
        if r_in is not None and abs(vc) < r_in:
            wi = int(math.sqrt(r_in * r_in - vc * vc) + 0.5)
            if wo > wi: out += [(-wo, -wi, v, v + 2), (wi, wo, v, v + 2)]
        elif wo > 0:
            out.append((-wo, wo, v, v + 2))
    return out


def disc(r, y0, y1, t):
    return [((8 + a0, y0, 8 + b0), (8 + a1, y1, 8 + b1), t) for a0, a1, b0, b1 in rows(r)]


def base():
    """靜態底座：圓鼓（本體＋上緣亮帶）、圓頂兩階、頂蓋、軸。"""
    L = disc(14, 0, 8, 't')          # 圓鼓 r 2.1 m
    L += disc(14, 8, 9, 'l')         # 圓鼓上緣的倒角亮帶
    L += disc(8, 9, 11, 'l')         # 圓頂 r 1.25 m
    L += disc(6, 11, 13, 't')
    L += disc(4, 13, 14, 'l')        # 頂蓋 r 0.65 m
    L.append(((6, 14, 6), (10, 19, 10), 'd'))   # 軸 r 0.21 m（4 px 見方），到手輪底
    return L


def wheel_hub():
    # SR2 的輪轂細小（半徑約 0.35 m = 2.3 px）：4 px 見方，頂上 2 px 小蓋
    return [((6, 19, 6), (10, 23, 10), 'l'), ((7, 23, 7), (9, 24, 9), 't')]


def wheel_arm():
    """一根輻條（沿本地 +x），渲染器轉 0/120/240 度各畫一次。"""
    # SR2 的輻條細（約 0.25 m = 2 px），末端握把粗一點（約 0.45 m = 3 px）、長約 0.6 m = 4 px
    return [((10, 20, 7), (15, 22, 9), 'l'),            # 輻桿：r 2..7、2 x 2
            ((15, 19.5, 6.5), (19, 22.5, 9.5), 'l')]   # 末端握把：r 7..11、3 x 3（中心對齊輻桿，半格邊界）


# 本地 -> 世界（像素）：每個 facing 一個 90 度倍數的正旋轉（行列式 +1），把本地 +y 轉到 facing
MAPS = {
    'up':    lambda x, y, z: (x, y, z),
    'down':  lambda x, y, z: (x, 16 - y, 16 - z),
    'north': lambda x, y, z: (x, z, 16 - y),
    'south': lambda x, y, z: (16 - x, z, y),
    'east':  lambda x, y, z: (y, z, x),
    'west':  lambda x, y, z: (16 - y, z, 16 - x),
}


def uv_span(a0, a1):
    """原版自動 UV 的一個軸：超出 0..16 的平移回來（寬度 <= 16）。"""
    w = a1 - a0
    s = a0 % 16
    if s + w > 16: s = 16 - w
    return s, s + w


def face_uvs(f, t):
    x0, y0, z0 = f; x1, y1, z1 = t
    ux = uv_span(x0, x1); uz = uv_span(z0, z1)
    vy = uv_span(16 - y1, 16 - y0)
    return {
        'north': [16 - ux[1], vy[0], 16 - ux[0], vy[1]],
        'south': [ux[0], vy[0], ux[1], vy[1]],
        'east': [16 - uz[1], vy[0], 16 - uz[0], vy[1]],
        'west': [uz[0], vy[0], uz[1], vy[1]],
        'up': [ux[0], uz[0], ux[1], uz[1]],
        'down': [ux[0], 16 - uz[1], ux[1], 16 - uz[0]],
    }


def elements(p0, p1, tex, mapf=None, off=(0, 0, 0)):
    """一個盒子在 16 px 格線上切開（每塊 UV 才能留在一張 16x16 貼圖裡），每塊一個元素。"""
    if mapf:
        a, b = mapf(*p0), mapf(*p1)
        p0 = [min(a[i], b[i]) + off[i] for i in range(3)]
        p1 = [max(a[i], b[i]) + off[i] for i in range(3)]
    cuts = []
    for i in range(3):
        c = [p0[i]] + [g for g in (-16, 0, 16, 32) if p0[i] < g < p1[i]] + [p1[i]]
        cuts.append(list(zip(c, c[1:])))
    return [element((cx[0], cy[0], cz[0]), (cx[1], cy[1], cz[1]), tex)
            for cx in cuts[0] for cy in cuts[1] for cz in cuts[2]]


def element(p0, p1, tex):
    for i in range(3):
        assert -16 <= p0[i] < p1[i] <= 32, (p0, p1)
    uvs = face_uvs(p0, p1)
    for s in FACES:
        for v in uvs[s]: assert 0 <= v <= 16, (p0, p1, s, uvs[s])
    return {'from': list(p0), 'to': list(p1), 'faces': {s: {'uv': uvs[s], 'texture': '#' + tex} for s in FACES}}


def main():
    os.makedirs(f'{ROOT}/models/block/pipe_valve', exist_ok=True)
    variants = {}
    for facing, mapf in MAPS.items():
        axis = {'up': 1, 'down': 1, 'north': 2, 'south': 2, 'east': 0, 'west': 0}[facing]
        for offset, off in (('none', (0, 0, 0)), ('x', (8, 0, 0)), ('y', (0, 8, 0)), ('z', (0, 0, 8))):
            if off[axis]: off = (0, 0, 0)
            els = [e for p0, p1, t in base() for e in elements(p0, p1, t, mapf, off)]
            name = f'{facing}_{offset}'
            json.dump({'parent': 'minecraft:block/block', 'textures': dict(TEXS, particle=TEX), 'elements': els},
                      open(f'{ROOT}/models/block/pipe_valve/{name}.json', 'w'), indent=1)
            variants[f'facing={facing},offset={offset}'] = {'model': f'mcslime:block/pipe_valve/{name}'}
    json.dump({'variants': variants}, open(f'{ROOT}/blockstates/labyrinth_pipe_valve.json', 'w'), indent=1)
    # 物品：直立、不偏移的底座加上靜止的手輪，在物品欄裡看得出是手輪閥
    item_els = [e for p0, p1, t in base() + wheel_hub() for e in elements(p0, p1, t)]
    # 三根輻條：一根沿 +x；另外兩根是沿 -x 的鏡像各轉 +60／-60 度（= 120、240 度）
    for k in range(3):
        for p0, p1, t in wheel_arm():
            if k: p0, p1 = (16 - p1[0], p0[1], p0[2]), (16 - p0[0], p1[1], p1[2])
            for e in elements(p0, p1, t):
                if k: e['rotation'] = {'angle': 60.0 if k == 1 else -60.0, 'axis': 'y', 'origin': [8, 8, 8]}
                item_els.append(e)
    # 物品模型比一格大：display 縮小
    json.dump({'parent': 'minecraft:block/block', 'textures': dict(TEXS, particle=TEX), 'elements': item_els,
               'display': {'gui': {'rotation': [30, 225, 0], 'translation': [0, -2, 0], 'scale': [0.45, 0.45, 0.45]},
                           'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.3, 0.3, 0.3]},
                           'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [0.5, 0.5, 0.5]},
                           'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.3, 0.3, 0.3]},
                           'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 0, 0], 'scale': [0.35, 0.35, 0.35]}}},
              open(f'{ROOT}/models/item/labyrinth_pipe_valve.json', 'w'), indent=1)
    json.dump({'model': {'type': 'minecraft:model', 'model': 'mcslime:item/labyrinth_pipe_valve'}},
              open(f'{ROOT}/items/labyrinth_pipe_valve.json', 'w'), indent=2)
    # 會轉的零件：本地座標（軸向 +y），貼圖都用亮帶
    for name, boxes in (('labyrinth_valve_wheel_hub', wheel_hub()), ('labyrinth_valve_wheel_arm', wheel_arm())):
        json.dump({'textures': {'l': TEXS['l'], 't': TEXS['t']}, 'elements': [e for p0, p1, t in boxes for e in elements(p0, p1, t)]},
                  open(f'{ROOT}/models/part/{name}.json', 'w'), indent=1)
    print('ok', len(variants), 'variants')


if __name__ == '__main__':
    main()
