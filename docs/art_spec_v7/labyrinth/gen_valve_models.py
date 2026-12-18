"""迷宮手輪閥 labyrinth_pipe_valve 的模型（SR2 labyPipeDecoValve_01，sr2_resource 實測）。

SR2 原檔（公尺，軸向 y）：底座圓鼓半徑 2.1、高 1.45（y -0.45..1.0）；圓頂半徑 1.25（1.0..1.6）；頂蓋半徑 0.65；
軸半徑 0.21（1.75..2.5）；三輻手輪 y 2.5..3.25，輻條在 0/120/240 度，末端握把伸到半徑 1.7。
水道入口那四座的場景縮放是 0.58，迷宮換算 1 m = 0.7 格，所以 1 m = 0.58 x 0.7 x 16 = 6.5 px：
圓鼓直徑約 28 px、全長約 24 px（1.5 格），手輪半徑約 11 px。

寫在「軸向 +y、底面貼著 y=0」的本地座標（像素，方塊中心 x=z=8），再依 facing 轉到世界座標：
  - 方塊模型 models/block/pipe_valve/<本地偏移>.json：靜態的底座（圓鼓、圓頂、頂蓋、軸），只寫朝上（+y）的。
    blockstate 的 offset 是 none／x／y／z：整個閥往世界 +x、+y 或 +z 移半格（8 px），讓它坐在 2x2 水管側面的
    中線上（中線落在兩格之間）。沿著閥自己軸向的偏移沒有意義，當成 none（渲染器也一樣）。
    六個 facing 用 blockstate 的 x／y 旋轉（和原版避雷針一樣）共用模型；世界偏移轉回本地後只會是
    無、本地 ±x、±z 其中之一，所以最多 5 個模型（none、xp、xn、zp、zn），不是 6 x 4 個。
  - 零件模型 models/part/labyrinth_valve_wheel_*.json：會轉的手輪（輪轂、一根輻條），本地座標，
    由 LabyrinthValveRenderer 轉到 facing、繞軸轉，輻條畫三次（120 度）。
圓用八個斜放（0／22.5／45／-22.5 度，各兩個方向）的長條拼成 16 邊形。
明暗（使用者：「缺乏陰影變化」）：貼圖是一張 64x64 的色階圖 labyrinth_brass_tones（paint_brass_tones.py，
4x4 格、每格 16x16 一個色階：0 亮邊、1 亮面、2 固有色、3 暗面、4 凹處），每一面依它朝哪裡取一格：
  - 16 邊形的每一個側面依法線和光的方向（從正面看左上；本地 +x、+z）取 0～3 階，左上亮、右下暗；
  - 每一層露出來的頂面輪流取亮邊／亮面，疊出一圈一圈的亮邊；底面暗；軸是凹處，最暗；
  - 會轉的手輪：轉的時候光不能跟著轉，所以只依本地上下分：頂面亮、側面固有色、底面暗；
    輪輻、握把、輪轂、輪轂蓋的頂面各高 1 px（22／23／24／25）。
每面的 UV 是原版自動 UV（16 texel/格，工法 G）縮成 1/4 放進那一格。
用法：python -I docs/art_spec_v7/labyrinth/gen_valve_models.py
"""
import json, math, os

ROOT = 'src/main/resources/assets/mcslime'
TEX = 'mcslime:block/labyrinth_brass_tones'
FLAT_NAMES = ('hi', 'light', 'mid', 'dark', 'deep')
TEXS = {'b': TEX, **{f'f_{n}': f'mcslime:block/labyrinth_brass_flat_{n}' for n in FLAT_NAMES}}
HI, LIGHT, MID, DARK, DEEP = range(5)          # 色階圖的格子
LIGHT_DIR = (2 ** -0.5, 0.0, 2 ** -0.5)         # 本地：從正面看左上（入口那幾座朝南：本地 +x 是西、+z 是上）


def side_tone(n):
    d = n[0] * LIGHT_DIR[0] + n[2] * LIGHT_DIR[2]
    return HI if d >= 0.8 else LIGHT if d >= 0.3 else MID if d >= -0.3 else DARK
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


ANGLES = (0.0, 22.5, 45.0, -22.5)


def gon(a, side, y0, y1, t, top=True, bottom=True, c=(8, 8)):
    """t：頂面的色階（側面依方向、底面暗）。"""
    """斜的圓：正 16 邊形柱（內切半徑 a），用八個長條拼成：長 2a（直徑）、寬一個邊長 side，
    沿 0／22.5／45／-22.5 度各一條、再轉 90 度各一條。每條的兩端就是 16 邊形的兩條對邊。
    side 取最接近 2a·tan(11.25°) 的偶數 px（置中才對齊格線）。頂面、底面八片疊在同一平面上，
    改用單一 texel 取樣（同色），疊在一起不會閃。"""
    x, z = c
    e = 2 * a * math.tan(math.radians(11.25))
    assert side % 2 == 0 and abs(side - e) / 2 <= 0.2, (a, side, e)   # 角上突出或缺口不到 0.2 px
    L = []
    for ang in ANGLES:
        L.append(((x - a, y0, z - side // 2), (x + a, y1, z + side // 2), t, ang, top, bottom))
        L.append(((x - side // 2, y0, z - a), (x + side // 2, y1, z + a), t, ang, top, bottom))
    return L


def octagon(a, y0, y1, t, top=True, bottom=True, c=(8, 8)):
    """小的圓：正方形（邊長 2a）和轉 45 度的同一個正方形拼成正八邊形（內切半徑 a）。"""
    x, z = c
    return [((x - a, y0, z - a), (x + a, y1, z + a), t, ang, top, bottom) for ang in (0.0, 45.0)]


def base(wall=False):
    """靜態底座：圓鼓（本體＋上緣亮帶）、圓頂兩階、頂蓋、軸。每一層是斜放長條拼成的 16 邊形
    （使用者：多用斜的）。被上一層蓋住的頂面、壓住的底面不畫。
    wall：裝在岩壁上的那種（offset none）。閥本身離牆一格，後面是一塊黃銅底板貼牆、一段短管接到閥
    （使用者：背後要有底座和短管，看起來像真的接在管線上）。"""
    # 圓周就是斜條的末端面（使用者：用斜的方塊的側面當作弧形）：16 邊形的邊長 2a·tan(11.25°) 要剛好等於斜條的寬
    # （偶數 px，置中才對齊格線），否則角上會突出或缺一點。a = 5／10／15 時差不到 0.02 px（半徑一律取 5 的倍數，skill G-2），
    # 頂面輪流亮邊／亮面：每一階的外緣一圈亮邊；正面同一層同一個單色、同一個深度
    L = gon(15, 6, 0, 8, MID, top=False)              # 圓鼓 r 2.1 m（被亮帶整個蓋住）；半徑取 5 的倍數（G-2），不另做 r 16 的法蘭
    L += gon(15, 6, 8, 9, LIGHT, bottom=False)        # 圓鼓上緣的倒角亮帶
    L += gon(10, 4, 9, 11, HI, bottom=False)          # 圓頂 r 1.25 m
    L += gon(5, 2, 11, 13, LIGHT, bottom=False)
    L += octagon(3, 13, 14, HI)                       # 頂蓋 r 0.65 m：小，正方形和轉 45 度的正方形拼成正八邊形
    L.append(((6, 14, 6), (10, 19, 10), DEEP, 0.0, True, False, DEEP))   # 軸 r 0.21 m（4 px 見方），到手輪底：凹處最暗
    if wall:
        L.append(((-2, -16, -2), (18, -15, 18), MID, 0.0, True, True, DARK))   # 貼牆的黃銅底板 20 x 20
        L += octagon(4, -15, 0, DARK, top=False, bottom=False)          # 短管 r 4 px（正八邊形），從底板接到圓鼓
    return L


def wheel_hub():
    # SR2 的輪轂細小（半徑約 0.35 m = 2.3 px）：4 px 見方，頂上 2 px 小蓋；比握把高 1 px，蓋再高 1 px
    return [((6, 19, 6), (10, 24, 10), LIGHT), ((7, 24, 7), (9, 25, 9), HI)]


def wheel_arm():
    """一根輻條（沿本地 +x），渲染器轉 0/120/240 度各畫一次。"""
    # SR2 的輻條細（約 0.25 m = 2 px），末端握把粗一點（約 0.45 m = 3 px）、長約 0.6 m = 4 px。
    # 握把取 4 x 4、長 3 px：2 px 輻桿上要置中又對齊 1 px 格線，截面只能是偶數（3 px 會落在半像素上）
    # 輻桿頂 22、握把頂 23（差 1 px）
    return [((10, 20, 7), (16, 22, 9), MID),            # 輻桿：r 2..8、2 x 2
            ((16, 19, 6), (19, 23, 10), HI)]           # 末端握把：r 8..11、4 x 4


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


def tile(k, uv=None):
    """色階圖第 k 格裡的 UV：給 uv（0..16 的自動 UV）就縮成 1/4 放進格子；不給就取第 k+8 格（整格單色）正中一個 texel。"""
    if uv is None:
        tu, tv = ((k + 8) % 4) * 4, ((k + 8) // 4) * 4
        return [tu + 1.75, tv + 1.75, tu + 2.0, tv + 2.0]
    tu, tv = (k % 4) * 4, (k // 4) * 4
    return [tu + uv[0] / 4, tv + uv[1] / 4, tu + uv[2] / 4, tv + uv[3] / 4]


def tones_for(top_tone, sides='dir', bottom=DARK):
    """每一面取哪一格：側面 'dir' = 依方向，或固定一格。"""
    return {'up': top_tone, 'down': bottom, 'sides': sides}


def elements(p0, p1, tone, mapf=None, off=(0, 0, 0), angle=0.0, top=True, bottom=True, flat=False):
    """一個盒子在 16 px 格線上切開（每塊 UV 才能留在一張 16x16 貼圖裡），每塊一個元素；切開處的內面不畫。
    angle 不為 0 時整個盒子繞自己的中心軸（y）轉，切開的每塊用同一個轉軸。"""
    p0 = [p0[i] + off[i] for i in range(3)]
    p1 = [p1[i] + off[i] for i in range(3)]
    cuts = []
    for i in range(3):
        c = [p0[i]] + [g for g in (-16, 0, 16, 32) if p0[i] < g < p1[i]] + [p1[i]]
        cuts.append(list(zip(c, c[1:])))
    out = []
    for cx in cuts[0]:
        for cy in cuts[1]:
            for cz in cuts[2]:
                e = element((cx[0], cy[0], cz[0]), (cx[1], cy[1], cz[1]), tone, angle)
                f = e['faces']
                if cx[0] != p0[0]: f.pop('west')
                if cx[1] != p1[0]: f.pop('east')
                if cz[0] != p0[2]: f.pop('north')
                if cz[1] != p1[2]: f.pop('south')
                if cy[0] != p0[1] or not bottom: f.pop('down')
                if cy[1] != p1[1] or not top: f.pop('up')
                if flat:                                   # 疊在同一平面的頂／底面：單色
                    for k in ('up', 'down'):
                        if k in f: f[k]['uv'] = tile(tone['up'] if k == 'up' else tone['down'])
                if angle:
                    e['rotation'] = {'angle': angle, 'axis': 'y', 'origin': [(p0[0] + p1[0]) / 2, 8, (p0[2] + p1[2]) / 2]}
                out.append(e)
    return out


def boxes(L, off=(0, 0, 0)):
    """base()／wheel_*() 的盒子 -> 元素。"""
    out = []
    for b in L:
        p0, p1, t = b[:3]
        a, top, bottom = (b[3], b[4], b[5]) if len(b) > 3 else (0.0, True, True)
        tone = tones_for(t, b[6]) if len(b) > 6 else tones_for(t) if len(b) > 3 else tones_for(t, MID)
        out += elements(p0, p1, tone, None, off, a, top, bottom, flat=len(b) > 3)   # 圓的每一層（含 0 度那兩條）頂底面都單色
    return out


NORMALS = {'north': (0, 0, -1), 'south': (0, 0, 1), 'east': (1, 0, 0), 'west': (-1, 0, 0)}


def element(p0, p1, tone, angle=0.0):
    """tone：tones_for(...)。側面 'dir' 時依轉過 angle（繞 y，右手定則）後的法線取色階。"""
    for i in range(3):
        assert -16 <= p0[i] < p1[i] <= 32, (p0, p1)
    uvs = face_uvs(p0, p1)
    for s in FACES:
        for v in uvs[s]: assert 0 <= v <= 16, (p0, p1, s, uvs[s])
    c, sn = math.cos(math.radians(angle)), math.sin(math.radians(angle))
    faces = {}
    for s in FACES:
        if s in ('up', 'down'): k = tone[s]
        elif tone['sides'] == 'dir':
            x, _, z = NORMALS[s]
            k = side_tone((x * c + z * sn, 0, -x * sn + z * c))
        else: k = tone['sides']
        faces[s] = {'uv': tile(k, uvs[s]), 'texture': '#b'}
    return {'from': list(p0), 'to': list(p1), 'faces': faces}


# blockstate 旋轉（原版避雷針的寫法）：先繞 x 轉 rx，再繞 y 轉 ry，把朝上的模型轉到 facing
ROT = {'up': (0, 0), 'down': (180, 0), 'north': (90, 0), 'south': (90, 180), 'east': (90, 90), 'west': (90, 270)}


def rot_world(v, rx, ry):
    """本地向量 -> 世界向量：blockstate x=90 把 +y 轉到北（-z），y=90 把北轉到東（順時針俯視）。"""
    x, y, z = v
    for _ in range(rx // 90): x, y, z = x, z, -y
    for _ in range(ry // 90): x, y, z = -z, y, x
    return (x, y, z)


def local_offset(facing, world):
    """世界偏移（8 px 沿某軸）轉成本地偏移的名字：none／xp／xn／zp／zn。"""
    rx, ry = ROT[facing]
    for name, v in (('xp', (8, 0, 0)), ('xn', (-8, 0, 0)), ('zp', (0, 0, 8)), ('zn', (0, 0, -8)), ('none', (0, 8, 0))):
        if rot_world(v, rx, ry) == world: return name
    for v in ((0, 8, 0), (0, -8, 0)):
        if rot_world(v, rx, ry) == world: return 'none'
    raise AssertionError((facing, world))


def flat_faces(els):
    """單色取樣的面（tile(k) 不給 uv）改用整張單色的貼圖 #f_<色階>（skill G-2 1-2 的 A 做法）。"""
    flat = {tuple(tile(k)): k for k in range(5)}
    for e in els:
        for f in e['faces'].values():
            k = flat.get(tuple(f['uv']))
            if k is not None: f['texture'], f['uv'] = '#f_' + FLAT_NAMES[k], [0, 0, 16, 16]
    return els


def dump(obj, path):
    if 'elements' in obj: flat_faces(obj['elements'])
    """一個元素一行（原本 indent=1 每個模型 6500 行，難審）。"""
    if 'elements' in obj:
        head = {k: v for k, v in obj.items() if k != 'elements'}
        txt = json.dumps(head, separators=(', ', ': '))[:-1] + ', "elements": [\n' + \
              ',\n'.join('  ' + json.dumps(e, separators=(',', ':')) for e in obj['elements']) + '\n]}\n'
        json.loads(txt)
    else:
        txt = json.dumps(obj, indent=1) + '\n'
    with open(path, 'w', encoding='utf-8', newline='\r\n') as f: f.write(txt)


LOCAL = {'none': (0, 0, 0), 'xp': (8, 0, 0), 'xn': (-8, 0, 0), 'zp': (0, 0, 8), 'zn': (0, 0, -8)}


def main():
    d = f'{ROOT}/models/block/pipe_valve'
    os.makedirs(d, exist_ok=True)
    for f in os.listdir(d): os.remove(os.path.join(d, f))     # 舊的 <facing>_<offset> 24 個
    variants, used, counts = {}, set(), {}
    for facing, (rx, ry) in ROT.items():
        for offset, world in (('none', None), ('x', (8, 0, 0)), ('y', (0, 8, 0)), ('z', (0, 0, 8))):
            name = 'none' if world is None else local_offset(facing, world)
            used.add(name)
            v = {'model': f'mcslime:block/pipe_valve/{name}'}
            if rx: v['x'] = rx
            if ry: v['y'] = ry
            variants[f'facing={facing},offset={offset}'] = v
    for name in sorted(used):
        els = boxes(base(wall=(name == 'none')), LOCAL[name])
        counts[name] = len(els)
        dump({'parent': 'minecraft:block/block', 'ambientocclusion': False, 'textures': dict(TEXS, particle=TEX), 'elements': els}, f'{d}/{name}.json')
    dump({'variants': variants}, f'{ROOT}/blockstates/labyrinth_pipe_valve.json')
    # 物品：直立、不偏移的底座加上靜止的手輪，在物品欄裡看得出是手輪閥
    item_els = boxes(base() + wheel_hub())
    # 三根輻條：一根沿 +x；另外兩根是沿 -x 的鏡像各轉 +60／-60 度（= 120、240 度）
    for k in range(3):
        for p0, p1, t in wheel_arm():
            if k: p0, p1 = (16 - p1[0], p0[1], p0[2]), (16 - p0[0], p1[1], p1[2])
            for e in elements(p0, p1, tones_for(t, MID)):
                if k: e['rotation'] = {'angle': 60.0 if k == 1 else -60.0, 'axis': 'y', 'origin': [8, 8, 8]}
                item_els.append(e)
    counts['item'] = len(item_els)
    # 物品模型比一格大：display 縮小
    dump({'parent': 'minecraft:block/block', 'ambientocclusion': False, 'textures': dict(TEXS, particle=TEX),
          'display': {'gui': {'rotation': [30, 225, 0], 'translation': [0, -2, 0], 'scale': [0.45, 0.45, 0.45]},
                      'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.3, 0.3, 0.3]},
                      'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [0.5, 0.5, 0.5]},
                      'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.3, 0.3, 0.3]},
                      'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 0, 0], 'scale': [0.35, 0.35, 0.35]}},
          'elements': item_els}, f'{ROOT}/models/item/labyrinth_pipe_valve.json')
    dump({'model': {'type': 'minecraft:model', 'model': 'mcslime:item/labyrinth_pipe_valve'}}, f'{ROOT}/items/labyrinth_pipe_valve.json')
    # 會轉的零件：本地座標（軸向 +y）。渲染器（LabyrinthValveRenderer）一個零件只能配一張貼圖
    # （labyrinth_brass_tones），所以每一面都要取 #b，不能有 #f_<色階>
    for name, bx in (('labyrinth_valve_wheel_hub', wheel_hub()), ('labyrinth_valve_wheel_arm', wheel_arm())):
        els = flat_faces(boxes(bx))
        assert all(f['texture'] == '#b' for e in els for f in e['faces'].values()), name
        counts[name] = len(els)
        dump({'ambientocclusion': False, 'textures': dict(TEXS), 'elements': els}, f'{ROOT}/models/part/{name}.json')
    print('ok', len(variants), 'variants, models', counts)


if __name__ == '__main__':
    main()
