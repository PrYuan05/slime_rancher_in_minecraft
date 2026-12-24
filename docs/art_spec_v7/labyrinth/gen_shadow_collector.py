"""SR2 Shadow Plort 收集器（objLabyShadowPlortCollector）的方塊模型，第二版（2026-12-18，使用者：「收集器要修成斜的、現在太雜」）。

尺寸照 sr2_resource 原檔（plortCollector_base、ShadowPlortDial、techDepositorPort01）：圓鼓座直徑 3.08 m，
後半是罩子（正面看是拱形），前半是低鼓座＋凸起的邊緣圍著托盤，罩子正面貼半圓錶盤，錶盤中間是進料口。
比例 1 m = 15.6 px，方塊放在 3x3x3 的正中間，模型座標 -16..32，朝北（錶盤看 -z），blockstate 依 facing 轉 y。

四層，每層一種主要材質（工法 G-2：圓的部分全用 22.5° 斜條拼，不用階梯）：
  底座  奶油色石邊（trim）：16 邊形外擴的一圈，貼地
  筒身  灰紫石（stone）：16 邊形鼓座、前半的凸緣、後半的拱形罩子（拱用繞 z 軸的斜條）
  錶盤  深紫錶面＋亮青色格（dial / dial_lit），外圈一道黃銅半環
  徽章  進料口：黃銅圈＋青色口（port）
烘焙明暗（G-2 第 6 點）：斜條依朝外的方向選 4 階亮度（光從左上前方），正面、頂面是畫好明暗的鏤空面片
（受光側亮、背光側暗、外緣 1 px 亮邊、凹槽最暗），面片略大於後面那圈斜條（不露縫）。
2026-12-24 起錶盤、黃銅環、進料口和蓋板都由 build_shadow_dial.py 照 SR2 重做；這支只留石材和底座。改完石材要接著跑它，
再刪掉這支寫出來、已經沒有模型在用的 shadow_collector_face_*.png、shadow_collector_brass_*.png。
輸出 fill_0..8（亮了幾格）和 claimed（全亮、蓋板翻開）。BASE 是 SR2 地面（設計 y=0）在模型裡的高度。"""
import json, math, os, sys
from PIL import Image
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import round16

ROOT = 'src/main/resources/assets/mcslime'
TEXD = ROOT + '/textures/block/'
K = 48 / 3.08                       # px per SR2 metre
BASE = -16                          # 設計 y=0（收集器的地面）在模型的高度
TAN = math.tan(math.radians(11.25))
CX, CZ = 8, 8

# 材質：每種 4 階（0 最暗 … 3 最亮），2 是固有色
MATS = {'s': 'shadow_collector_stone', 't': 'shadow_collector_trim', 'b': 'labyrinth_pipe_fitting'}
BRASS = ['labyrinth_pipe_fitting_dark', 'labyrinth_pipe_fitting', 'labyrinth_pipe_fitting_light', 'labyrinth_pipe_fitting_bright']
TONE_SCALE = [0.62, 0.82, 1.0, 1.16]
LIGHT = (0.55, 0.62, -0.56)          # 光從左上前方來（朝北的收集器：左是 +x，前是 -z）


def tex_key(mat, k):
    return f'{mat}{k}'


FLAT = {'sF': 'shadow_collector_stone_flat', 'tF': 'shadow_collector_trim_flat', 'bF': 'shadow_collector_brass_flat',
        'tD': 'shadow_collector_trim_flat_dark'}


def tex_path(mat, k):
    if mat == 'b': return 'mcslime:block/' + BRASS[k]
    return f'mcslime:block/{MATS[mat]}' + ('' if k == 2 else f'_tone{k}')


def tone_of(nx, ny, nz, mat):
    d = nx * LIGHT[0] + ny * LIGHT[1] + nz * LIGHT[2]
    return 3 if d > 0.45 else 2 if d > 0.0 else 1 if d > -0.45 else 0


# ---------------------------------------------------------------- 元素

def snap(c, size):
    """讓 c ± size/2 落在整數上。"""
    return math.floor(c) + 0.5 if size % 2 else float(round(c))


def ybar(cx, cz, L, T, y0, y1, theta, mat, k):
    """水平的長條（長 L 沿 theta 方向、寬 T），theta 在 x-z 平面從 +x 往 +z 量；繞 y 軸轉（26.3：右手，+x 轉向 -z）。"""
    a = (-theta + 90) % 180 - 90                       # 元素長軸沿 x 時要轉的角度（-90..90）
    if abs(a) <= 45 + 1e-6:
        sx, sz, rot = L, T, a
    else:
        sx, sz, rot = T, L, a - 90 if a > 0 else a + 90
    rot = round(rot / 22.5) * 22.5
    cx, cz = snap(cx, sx), snap(cz, sz)
    return {'from': [cx - sx / 2, y0, cz - sz / 2], 'to': [cx + sx / 2, y1, cz + sz / 2], 'tex': tex_key(mat, k),
            'rot': ('y', rot, [cx, (y0 + y1) / 2, cz]) if rot else None}


def zbar(cx, cy, L, T, z0, z1, theta, mat, k):
    """在 x-y 平面的長條（拱），theta 從 +x 往 +y 量；繞 z 軸轉（右手，+x 轉向 +y）。"""
    a = (theta + 90) % 180 - 90
    if abs(a) <= 45 + 1e-6:
        sx, sy, rot = L, T, a
    else:
        sx, sy, rot = T, L, a - 90 if a > 0 else a + 90
    rot = round(rot / 22.5) * 22.5
    cx, cy = snap(cx, sx), snap(cy, sy)
    return {'from': [cx - sx / 2, cy - sy / 2, z0], 'to': [cx + sx / 2, cy + sy / 2, z1], 'tex': tex_key(mat, k),
            'rot': ('z', rot, [cx, cy, (z0 + z1) / 2]) if rot else None}


def ring_y(Rc, T, y0, y1, mat, phis=None, L=None, k=None):
    """繞 y 軸的 16 邊形一圈（鼓座、底座），中心半徑 Rc、厚 T；phi 從 +x 往 +z 量。"""
    phis = phis if phis is not None else [k * 22.5 for k in range(16)]
    L = L or int(math.ceil(2 * (Rc + T / 2) * TAN)) + 1
    out = []
    for phi in phis:
        r = math.radians(phi)
        nx, nz = math.cos(r), math.sin(r)
        e = ybar(CX + Rc * nx, CZ + Rc * nz, L, T, y0, y1, phi + 90, mat, tone_of(nx, 0, nz, mat) if k is None else k)
        e['skip'] = ('up', 'down')                    # 上下面由面片畫
        out.append(e)
    return out


def arch_z(cx, cy, Rc, T, z0, z1, mat, L=None):
    """罩子的拱：繞 z 軸的半個 16 邊形（phi 0..180，從 +x 往 +y），中心半徑 Rc、厚 T，沿 z 從 z0 到 z1。"""
    L = L or int(math.ceil(2 * (Rc + T / 2) * TAN)) + 1
    out = []
    for j in range(9):
        phi = j * 22.5
        r = math.radians(phi)
        nx, ny = math.cos(r), math.sin(r)
        e = zbar(cx + Rc * nx, cy + Rc * ny, L, T, z0, z1, phi + 90, mat, tone_of(nx, ny, 0, mat))
        e['skip'] = ('north',)                        # 正面由面片畫
        out.append(e)
    return out


def box(x0, y0, z0, x1, y1, z1, mat, k=2, skip=()):
    return {'from': [x0, y0, z0], 'to': [x1, y1, z1], 'tex': tex_key(mat, k), 'rot': None, 'skip': skip}


# ---------------------------------------------------------------- 面片（零厚度、鏤空、依位置畫好明暗）

PLATES = {}


def plate(name, axis_face, center, S, depth, painter, emit=False):
    """一片零厚度的面片：axis_face 是朝向（'up' 或 'north'），覆蓋 center ± S（px），深度 depth；
    painter(u, v) 回傳顏色或 None（u 往右、v 往上，以 center 為原點，單位 px）。貼圖 2S x 2S（16 texel/格）。"""
    W = 2 * S
    img = Image.new('RGBA', (W, W), (0, 0, 0, 0))
    for py in range(W):
        for px in range(W):
            c = painter(px + 0.5 - S, S - (py + 0.5))
            if c: img.putpixel((px, py), tuple(c) + (255,))
    PLATES[name] = img
    return {'plate': name, 'face': axis_face, 'center': center, 'S': S, 'depth': depth, 'emit': emit}


def apo16(u, v):
    return max(u * math.cos(math.radians(22.5 * j)) + v * math.sin(math.radians(22.5 * j)) for j in range(16))


def shade(base, k):
    return tuple(max(0, min(255, int(c * TONE_SCALE[k]))) for c in base)


def grain(img_name, u, v, base):
    """疊上材質原本的紋理（對固有色的偏差），不洗平明暗。"""
    t = SRC[img_name]
    c = t.getpixel((int(u) % 16, int(-v) % 16))[:3]
    return tuple(c[i] - AVG[img_name][i] for i in range(3))


def add(c, d, f=0.8):
    return tuple(max(0, min(255, int(c[i] + f * d[i]))) for i in range(3))


SRC, AVG = {}, {}


def load_src():
    for m, n in [('s', 'shadow_collector_stone'), ('t', 'shadow_collector_trim'), ('b', 'labyrinth_pipe_fitting'),
                 ('d', 'shadow_collector_dial'), ('g', 'shadow_collector_dial_lit'), ('p', 'shadow_collector_port')]:
        im = Image.open(TEXD + n + '.png').convert('RGB')
        SRC[m] = im
        px = [im.getpixel((x, y)) for y in range(16) for x in range(16)]
        AVG[m] = tuple(sum(c[i] for c in px) / len(px) for i in range(3))


def lit_k(u, v, r, flat=False):
    """位置 (u, v) 在半徑 r 的圓上的受光階（左上亮、右下暗）；flat 給大平面用（漸層小）。"""
    g = (u * -0.6 + v * 0.8) / max(r, 1e-6)
    if flat: return 3 if g > 0.55 else 2 if g > -0.45 else 1
    return 3 if g > 0.45 else 2 if g > -0.1 else 1 if g > -0.55 else 0


# ---------------------------------------------------------------- 幾何

def Yd(px):                     # 設計高度（px，從地面）→ 模型 y
    return BASE + px


R_FOOT, R_DRUM, R_RIM_IN = 24, 24, 18            # 外緣的邊心距（px）
H_FOOT, H_DRUM, H_RIM = 3, 13, 16                # 底座頂、鼓座頂（托盤面）、凸緣頂
Z_FACE = 3                                       # 罩子正面（z）：半圓筒兩端那段的前緣（CZ − W/2）
ARCH_R, ARCH_W = 24, 3                           # 罩子拱外緣半徑、厚（24：兩側剛好貼齊 3x3 的邊，和左右磚柱之間沒有縫）
ARCH_CY = 24                                     # 拱心高度（設計 px）；拱頂 = 24 + 24 = 48（模型 32，上限）
DIAL_R, DIAL_CY = 13, 23                       # 錶盤半徑（黃銅外圈 13..15 蓋住邊）、圓心高
PORT_R, PORT_IN, PORT_CY = 5, 3, 24            # 進料口黃銅圈外、內半徑，圓心高


def round_els(pieces, axis, c, d0, d1, mat, front=True, back=False, k=None, hub_face=True, proud=None):
    """round16 的一層（2026-12-18 使用者：用斜條的側面當圓周、只在側面畫圖）：axis 'y' 是水平的圓（a=x、b=z，
    深度沿 y，正面朝上），'z' 是直立的圓（a=x、b=y，深度沿 z，正面朝北）。外圈面依朝向選亮度（k 指定時固定），
    圓環的內圈面也畫；正面用該材質的單色平面（同一層重疊的正面同色、不閃），長邊兩側不畫。"""
    out = []
    cx, cy, cz = c
    for pc in pieces:
        (a0, b0), (a1, b1) = pc['lo'], pc['hi']
        th = math.radians(pc['theta'])
        idx, sg = pc['rim']
        if axis == 'y':
            f, t = [cx + a0, d0, cz + b0], [cx + a1, d1, cz + b1]
            rot = ('y', -pc['rot'], [cx, (d0 + d1) / 2, cz]) if pc['rot'] else None   # 26.3 的 y 軸是 z→x
            names = [('west', 'east'), ('north', 'south')][idx]
            names_t = [('north', 'south'), ('west', 'east')][idx]
            n = (math.cos(th), 0, math.sin(th)); fr, bk = 'up', 'down'
        else:
            f, t = [cx + a0, cy + b0, d0], [cx + a1, cy + b1, d1]
            rot = ('z', pc['rot'], [cx, cy, (d0 + d1) / 2]) if pc['rot'] else None
            names = [('west', 'east'), ('down', 'up')][idx]
            names_t = [('down', 'up'), ('west', 'east')][idx]
            n = (math.cos(th), math.sin(th), 0); fr, bk = 'north', 'south'
        rim, hub = names[1 if sg > 0 else 0], names[0 if sg > 0 else 1]
        only = {rim: tex_key(mat, tone_of(*n, mat) if k is None else k)}
        if pc['kind'] == 'ring' and hub_face: only[hub] = tex_key(mat, tone_of(-n[0], -n[1], -n[2], mat))
        if proud is not None:
            # 交錯的石塊（2026-12-18：正面不共平面才能畫紋理）：proud(i) 的那幾塊正面多 1 px，兩端露出來的那 1 px 要畫
            i = pieces.index(pc)
            if proud(i):
                if axis == 'y': t[1] += 1
                else: f[2] -= 1
                for nm in names_t: only[nm] = tex_key(mat, 1)
        if front: only[fr] = mat + 'F' if proud is None else tex_key(mat, 2)   # 交錯的石塊不重疊：正面畫真的石紋
        if back: only[bk] = back
        if not only: continue
        out.append({'from': f, 'to': t, 'tex': None, 'rot': rot, 'only': only})
    return out


def dome_els(R, yc, mat):
    """罩子的半圓頂（2026-12-18 使用者：鼓座和上面的拱沒接起來）：和鼓座同圓心、同半徑。每個平面方向 θ（0..180，
    朝牆那半圈）一根「肋」：肋平面（a 往外、b 往上）裡是 round16 的四分之一圓盤（0..90°），肋厚 W；先繞 x 轉
    斜條的角度、再繞 y 轉到 θ。只畫外端面（圓頂的圓周，依朝向選亮度）；θ = 0、180 那兩根的側面就是正面（單色）。
    90° 那根（頂上的柱）每根肋都一樣，只留一根。"""
    out = []
    W = round16.width(R)
    for i in range(9):
        th = 22.5 * i
        for k in range(5):
            if k == 4 and i != 0: continue
            pc = round16._piece(22.5 * k, 0, R, W / 2)
            (a0, b0), (a1, b1) = pc['lo'], pc['hi']
            idx, sg = pc['rim']
            # 未旋轉：c 沿 x、b 沿 y、a 沿 z；繞 x 轉 −rot（z→y），再繞 y 轉 90−θ（z→x）
            f, t = [CX - W / 2, yc + b0, CZ + a0], [CX + W / 2, yc + b1, CZ + a1]
            # θ = 0 / 180 的肋從正面退 1 px（Z_FACE+1），讓前面的拱石（正面在 Z_FACE−1、Z_FACE）不和它共平面
            if i == 0: t[0] = CX + W / 2 - 1
            if i == 8: f[0] = CX - W / 2 + 1
            rim = [('north', 'south'), ('down', 'up')][idx][1 if sg > 0 else 0]
            ph = math.radians(22.5 * k); tr = math.radians(th)
            n = (math.cos(ph) * math.cos(tr), math.sin(ph), math.cos(ph) * math.sin(tr))
            only = {rim: tex_key(mat, tone_of(*n, mat))}
            out.append({'from': f, 'to': t, 'tex': None, 'rot': ('xyz', (-pc['rot'], 90 - th, 0), [CX, yc, CZ]), 'only': only})
    return out


def tray_els():
    """托盤（鼓座頂，凸緣圍起來的前半圈 r < 18）：沿 z 每 2 px 一條不旋轉的長條，寬度剛好蓋過 r 18、角落不出 16 邊形。"""
    out = []
    y1 = Yd(H_DRUM)
    z1 = Z_FACE
    while z1 > CZ - R_RIM_IN:
        z0 = max(z1 - 2, CZ - R_RIM_IN - 1)
        dn, df = CZ - z1, CZ - z0
        h = math.ceil(math.sqrt(max(0, R_RIM_IN ** 2 - dn ** 2)))
        assert math.hypot(h, df) <= R_DRUM - 0.5, (z0, z1, h)
        out.append(box(CX - h, y1 - 1, z0, CX + h, y1, z1, 's', 2, skip=('north', 'south', 'east', 'west', 'down')))
        out[-1]['only'] = {'up': 's2'}
        z1 = z0
    return out


def geometry(fill, claimed):
    E = []
    C = (CX, 0, CZ)
    # 底座（trim）：圓盤 R24，最底下 1 px 最暗（接地陰影），底面貼齊 y=0 而且有面；頂面藏在鼓座下，不畫
    E += round_els(round16.disc(R_FOOT), 'y', C, Yd(0), Yd(1), 't', front=False, back='tD', k=0)
    E += round_els(round16.disc(R_FOOT), 'y', C, Yd(1), Yd(H_FOOT), 't', front=False)
    # 筒身（stone）：鼓座圓盤 R24，頂面不畫（托盤另外鋪，不共平面）
    E += round_els(round16.disc(R_DRUM), 'y', C, Yd(H_FOOT), Yd(H_DRUM), 's', front=False)
    # 托盤：幾條不旋轉、不重疊的長條，外緣的鋸齒落在凸緣（r 18..24）底下
    E += tray_els()
    # 前半圈的凸緣（圓環外 24、厚 6）：相鄰的石塊交錯高 1 px
    E += round_els([p for p in round16.ring(R_DRUM, R_DRUM - R_RIM_IN) if 180 < p['theta'] < 360],
                   'y', C, Yd(H_DRUM), Yd(H_RIM) - 1, 's', proud=lambda i: i % 2 == 0)
    # 罩子：從鼓座同一個 16 邊形往上長的半圓筒（同圓心、同半徑、厚 6），上面接半圓頂；正面是一道平牆
    y_spring = Yd(ARCH_CY)
    E += round_els(round16.ring(R_DRUM, R_DRUM - R_RIM_IN, half_turn=True), 'y', C, Yd(H_DRUM), y_spring - 5, 's',
                   front=False, hub_face=False)
    E.append(box(CX - R_DRUM, Yd(H_DRUM), Z_FACE, CX + R_DRUM, y_spring, CZ, 's', 2,
                 skip=('south', 'down', 'up', 'east', 'west')))
    E[-1]['only'] = {'north': 's2'}
    E += dome_els(R_DRUM, y_spring, 's')
    # 拱面：一圈拱石（外 24、內 15），單數塊往前凸 1 px；中間錶盤後面一片底板（退 1 px）
    E += round_els(round16.ring(R_DRUM, R_DRUM - 15, half_turn=True), 'z', (CX, y_spring, 0), Z_FACE, Z_FACE + 1, 's',
                   proud=lambda i: i % 2 == 0)
    E.append(box(CX - 15, y_spring, Z_FACE + 1, CX + 15, y_spring + 15, Z_FACE + 2, 's', 1,
                 skip=('south', 'down', 'up', 'east', 'west')))
    E[-1]['only'] = {'north': 's1'}
    # 錶盤：1 px 凸出罩面，依 fill 亮格（亮青色的面片發光）；外圈黃銅半環（外 15、厚 2）
    E.append(plate(f'dial_{8 if claimed else fill}', 'north', (CX, Yd(DIAL_CY), Z_FACE - 1), 16, Z_FACE - 1,
                   lambda u, v, f=(8 if claimed else fill): paint_dial(u, v, f), emit=True))
    E += round_els(round16.ring(DIAL_R + 2, 2, half_turn=True), 'z', (CX, Yd(DIAL_CY), 0), Z_FACE - 2, Z_FACE, 'b')
    # 徽章：進料口（黃銅圈 外 5、厚 2，凸出 3 px）＋青色口
    E += round_els(round16.ring(PORT_R, 2), 'z', (CX, Yd(PORT_CY), 0), Z_FACE - 4, Z_FACE - 1, 'b')
    E.append(plate('port', 'north', (CX, Yd(PORT_CY), Z_FACE - 3), 16, Z_FACE - 3, paint_port, emit=True))
    # 托盤上的兩片黃銅蓋板（領完獎勵後往兩側翻開 45°）
    E += flaps(claimed)
    return E


def ring_z(cx, cy, Rc, T, z0, z1, mat):
    L = int(math.ceil(2 * (Rc + T / 2) * TAN)) + 1
    out = []
    for j in range(16):
        phi = j * 22.5
        r = math.radians(phi)
        out.append(zbar(cx + Rc * math.cos(r), cy + Rc * math.sin(r), L, T, z0, z1, phi + 90, mat,
                        tone_of(math.cos(r), math.sin(r), 0, mat)))
    return out


def flaps(open_):
    """托盤上的兩片蓋板：每片是半個 16 邊形，用 4 根平行長條拼（沿 x，寬 4），開的時候繞外側鉸鏈轉 45°。"""
    out = []
    y0 = Yd(H_DRUM)
    # 外緣伸進凸緣的石塊裡 2 px（使用者 2026-12-19：「把下面的那個黃土色直接插進旁邊牆壁」），
    # 蓋上時外側的斷面和最前一條的前面都埋在石頭裡，不畫
    R = R_RIM_IN + 2
    for side in (-1, 1):
        zcs = (-17, -13, -9)                       # 停在錶盤外圈前面（z 3），翻開時碰不到錶盤
        for j, zc in enumerate(zcs):
            dz = zc + 2
            w = int(math.sqrt(max(0, R * R - dz * dz)))
            if w < 3: continue
            xa, xb = (CX - w, CX - 1) if side < 0 else (CX + 1, CX + w)
            z0 = CZ + zc - (2 if j == 0 else 0)
            buried = () if open_ else (('west',) if side < 0 else ('east',)) + (('north',) if j == 0 else ())
            sk = (('north',) if j > 0 else ()) + (('south',) if j < len(zcs) - 1 else ()) + (() if open_ else ('down',)) + buried
            e = box(xa, y0, z0, xb, y0 + 1, CZ + zc + 4, 'b', 2 if j % 2 else 3, skip=sk)
            e['edge'] = True
            if open_:
                e['rot'] = ('z', -45 * side, [xa if side < 0 else xb, y0, CZ])
            out.append(e)
    return out


# ---------------------------------------------------------------- 面片畫法

def paint_foot_top(u, v):
    r = apo16(u, v)
    if not (R_DRUM - 0.5 <= r <= R_FOOT + 0.5): return None
    k = lit_k(u, -v, r)
    if r > R_FOOT - 0.6: k = 3 if k >= 2 else 0
    return add(shade(AVG['t'], k), grain('t', u, v, None))


def paint_drum_top(u, v):
    """鼓座頂面：前半是凹下去的托盤（最暗一圈內緣陰影），後半在罩子底下看不到。"""
    r = apo16(u, v)
    if r > (R_RIM_IN if v > -2 else R_DRUM) + 0.5: return None      # 前半到托盤邊，後半（罩子底下）到鼓座外緣
    k = 1 if r > R_RIM_IN - 1.5 else lit_k(u, -v, R_RIM_IN, flat=True) - 1
    return add(shade(AVG['s'], max(0, k)), grain('s', u, v, None))


def paint_rim_top(u, v):
    r = apo16(u, v)
    if v < -2 or not (R_RIM_IN - 0.5 <= r <= R_DRUM + 0.5): return None   # 只畫前半（面片的 v 往北為正）
    k = lit_k(u, -v, r)
    if r > R_DRUM - 0.6 or r < R_RIM_IN + 0.4: k = 3 if (u * -0.6 - v * 0.8) > 0 else 1
    return add(shade(AVG['s'], k), grain('s', u, v, None))


def paint_hood_back(u, v):
    c = paint_hood_face(-u, v)
    return shade(AVG['s'], 1) if c else None


def paint_hood_face(u, v):
    """罩子正面：拱形（直邊＋半圓），受光左上；外緣 1 px 亮邊（左上）／暗邊（右下）；錶盤後面也畫（被錶盤蓋住）。"""
    y = v + 30                                   # 設計高度（面片中心在 30）
    x = u
    if y < H_DRUM: return None                  # 從鼓座頂開始（不和鼓座的面重疊）
    yc = ARCH_CY
    if y <= yc:
        if abs(x) > ARCH_R + 0.5: return None
        edge = ARCH_R + 0.5 - abs(x)
        rr = ARCH_R
    else:
        d = apo16(x, y - yc) if True else 0
        if d > ARCH_R + 0.5: return None
        edge = ARCH_R + 0.5 - d
        rr = ARCH_R
    g = (-x * 0.6 + (y - yc) * 0.8) / rr
    k = 3 if g > 0.5 else 2 if g > -0.4 else 1
    if edge < 1.0: k = 3 if g > -0.1 else 0
    return add(shade(AVG['s'], k), grain('s', u, v, None))


def paint_dial(u, v, fill):
    """半圓錶盤：8 格（從左到右），亮了 fill 格；格線 1 px 暗；外緣 1 px。"""
    if v < -0.5: return None
    r = math.hypot(u, v)
    d = apo16(u, v)
    if d > DIAL_R + 0.5: return None
    ang = math.degrees(math.atan2(v, -u))        # 0 在左、180 在右
    seg = min(7, int(ang // 22.5))
    on_line = abs(ang - round(ang / 22.5) * 22.5) * math.pi / 180 * r < 0.6 and r > 3
    if on_line or d > DIAL_R - 0.6: return shade(AVG['d'], 0)
    if r < PORT_R + 0.5: return shade(AVG['d'], 1)
    base = AVG['g'] if seg < fill else AVG['d']
    k = 3 if (-u * 0.6 + v * 0.8) / DIAL_R > 0.4 else 2
    return shade(base, k if seg < fill else k - 1)


def paint_dial_rim(u, v):
    if v < -0.5: return None
    d = apo16(u, v)
    if not (DIAL_R - 0.5 <= d <= DIAL_R + 3.5): return None
    k = lit_k(u, v, d)
    if d > DIAL_R + 2.6: k = 3 if k >= 2 else 0
    return add(shade(AVG['b'], k), grain('b', u, v, None))


def paint_port(u, v):
    """進料口的青色口（黃銅圈是 round16 的圓環）：半徑 PORT_IN + 0.5，受光左上。"""
    d = apo16(u, v)
    if d > PORT_IN + 0.5: return None
    g = (-u * 0.6 + v * 0.8) / PORT_IN
    return shade(AVG['p'], 3 if g > 0.5 else 2 if g > -0.3 else 1)


# ---------------------------------------------------------------- 轉成 Minecraft 元素

UVFACE = {
    'north': lambda f, t: [16 - t[0] % 16 or 0, 16 - t[1], 16 - f[0], 16 - f[1]],
}


def cut16(e):
    """未旋轉的元素在 0、16 切開，每段的面都落在一格裡（16 texel/格）。"""
    if e.get('rot'): return [e]
    f, t = e['from'], e['to']
    def cuts(a, b): return sorted(set([a, b] + [v for v in (0, 16) if a < v < b]))
    out = []
    xs, ys, zs = cuts(f[0], t[0]), cuts(f[1], t[1]), cuts(f[2], t[2])
    for i in range(len(xs) - 1):
        for j in range(len(ys) - 1):
            for k in range(len(zs) - 1):
                n = dict(e)
                n['from'], n['to'] = [xs[i], ys[j], zs[k]], [xs[i + 1], ys[j + 1], zs[k + 1]]
                cut = [('west', i > 0), ('east', i < len(xs) - 2), ('down', j > 0), ('up', j < len(ys) - 2),
                       ('north', k > 0), ('south', k < len(zs) - 2)]
                n['skip'] = tuple(e.get('skip', ())) + tuple(fn for fn, c in cut if c)   # 切口的面不畫（共平面）
                out.append(n)
    return out


def split_long(e):
    """旋轉的長條沿長軸超過 16 px 時切成幾段（每段 ≤ 16）。"""
    if not e.get('rot'): return [e]
    f, t = e['from'], e['to']
    ext = [t[i] - f[i] for i in range(3)]
    ax = max(range(3), key=lambda i: ext[i])
    n = int(math.ceil(ext[ax] / 16 - 1e-9))
    if n <= 1: return [e]
    out = []
    step = ext[ax] / n
    for j in range(n):
        a = dict(e)
        a['from'], a['to'] = list(f), list(t)
        a['from'][ax] = f[ax] + round(j * step)
        a['to'][ax] = f[ax] + round((j + 1) * step)
        lo, hi = [('west', 'east'), ('down', 'up'), ('north', 'south')][ax]
        a['skip'] = tuple(e.get('skip', ())) + ((lo,) if j > 0 else ()) + ((hi,) if j < n - 1 else ())
        out.append(a)
    return out


def auto_uv(f, t):
    """原版自動 UV（照位置在格子裡的座標），每面 ≤ 16。"""
    x0, y0, z0 = [v - 16 * math.floor(min(v, w - 1e-9) / 16) for v, w in zip(f, t)]
    x1, y1, z1 = [x0 + (t[0] - f[0]), y0 + (t[1] - f[1]), z0 + (t[2] - f[2])]
    x0, x1, y0, y1, z0, z1 = [max(0, min(16, v)) for v in (x0, x1, y0, y1, z0, z1)]
    return {'north': [16 - x1, 16 - y1, 16 - x0, 16 - y0], 'south': [x0, 16 - y1, x1, 16 - y0],
            'east': [16 - z1, 16 - y1, 16 - z0, 16 - y0], 'west': [z0, 16 - y1, z1, 16 - y0],
            'up': [x0, z0, x1, z1], 'down': [x0, 16 - z1, x1, 16 - z0]}


def to_mc(e):
    out = []
    for p in split_long(e):
        for q in cut16(p):
            f, t = q['from'], q['to']
            for v in f + t:
                assert abs(v - round(v)) < 1e-6 and -16 <= v <= 32, (f, t)
            f, t = [int(round(v)) for v in f], [int(round(v)) for v in t]
            uv = auto_uv(f, t)
            faces = {}
            for fn in uv:
                if fn in q.get('skip', ()): continue
                if 'only' in q and fn not in q['only']: continue
                w = {'north': t[0] - f[0], 'south': t[0] - f[0], 'east': t[2] - f[2], 'west': t[2] - f[2],
                     'up': t[0] - f[0], 'down': t[0] - f[0]}[fn]
                h = {'north': t[1] - f[1], 'south': t[1] - f[1], 'east': t[1] - f[1], 'west': t[1] - f[1],
                     'up': t[2] - f[2], 'down': t[2] - f[2]}[fn]
                if w <= 0 or h <= 0: continue
                tk = q['only'][fn] if 'only' in q else q['tex']
                u = uv[fn] if not q.get('rot') else [0, 0, min(w, 16), min(h, 16)]   # 斜條：從貼圖左上角取 w x h（16 texel/格）
                if tk in FLAT: u = [0, 0, 1, 1]                                      # 單色平面：取一個 texel
                if q.get('edge') and fn in ('north', 'south', 'east', 'west'):
                    # 薄板的側邊：用暗一階的黃銅，取貼圖有花紋的那一列（第 2、3 列整列同色，側邊會像沒貼圖；使用者 2026-12-19）
                    tk = 'bE'
                    a = min(uv[fn][0], 16 - min(w, 16)) if not q.get('rot') else 0
                    u = [a, 0, a + min(w, 16), h]
                faces[fn] = {'uv': [round(c, 4) for c in u], 'texture': '#' + tk}
            if not faces: continue   # 切開後一面都不剩的段（26.3 讀到 0 面的元素會整個模型讀不進來，變紫黑格子）
            el = {'from': f, 'to': t, 'faces': faces}
            if q.get('rot'):
                ax, ang, o = q['rot']
                if ax == 'xyz':   # 兩軸以上（26.3：先 x、再 y、最後 z）
                    el['rotation'] = {'x': ang[0], 'y': ang[1], 'z': ang[2], 'origin': o}
                else:
                    el['rotation'] = {'angle': ang, 'axis': ax, 'origin': o}
            out.append(el)
    return out


def plate_elements(p):
    """面片切成每格一片（只有朝外那一面），每片縮到該格有畫的範圍（透明的地方不留面，免得和別的面共平面），
    UV 照位置對到面片貼圖（1 texel = 1 px）。"""
    img = PLATES[p['plate']]
    S, (cx, cy, cz), face, d = p['S'], p['center'], p['face'], p['depth']
    k = 16 / (2 * S)
    out = []
    for g1 in range(-16, 32, 16):
        for g2 in range(-16, 32, 16):
            if face == 'up':     # 貼圖 x = 世界 x，貼圖 y = 世界 z
                a0, a1 = max(g1, cx - S), min(g1 + 16, cx + S); b0, b1 = max(g2, cz - S), min(g2 + 16, cz + S)
                if a0 >= a1 or b0 >= b1: continue
                tb = (a0 - cx + S, b0 - cz + S, a1 - cx + S, b1 - cz + S)
            else:                # 貼圖 y = -世界 y；north 貼圖 x = -世界 x，south 貼圖 x = 世界 x
                a0, a1 = max(g1, cx - S), min(g1 + 16, cx + S); b0, b1 = max(g2, cy - S), min(g2 + 16, cy + S)
                if a0 >= a1 or b0 >= b1: continue
                tx = (cx + S - a1, cx + S - a0) if face == 'north' else (a0 - cx + S, a1 - cx + S)
                tb = (tx[0], S - (b1 - cy), tx[1], S - (b0 - cy))
            tb = tuple(int(round(v)) for v in tb)
            bb = img.crop(tb).getchannel('A').getbbox()
            if not bb: continue
            t0, u0, t1, u1 = tb[0] + bb[0], tb[1] + bb[1], tb[0] + bb[2], tb[1] + bb[3]
            uv = [round(c * k, 4) for c in (t0, u0, t1, u1)]
            if face == 'up':
                el = {'from': [t0 + cx - S, d, u0 + cz - S], 'to': [t1 + cx - S, d, u1 + cz - S]}
            else:
                y0, y1 = cy + S - u1, cy + S - u0
                x0, x1 = (cx + S - t1, cx + S - t0) if face == 'north' else (t0 + cx - S, t1 + cx - S)
                el = {'from': [x0, y0, d], 'to': [x1, y1, d]}
            el['from'] = [int(round(v)) for v in el['from']]; el['to'] = [int(round(v)) for v in el['to']]
            el['faces'] = {face: {'uv': uv, 'texture': '#' + p['plate']}}
            if p.get('emit'): el['light_emission'] = 12
            out.append(el)
    return out


BRASS_EDGE = 'shadow_collector_brass_edge'


def brass_edge_texture():
    """蓋板（1 px 厚）側邊專用：暗黃銅的 3 階，每 2 px 換一次（任何 1 px 高、2 px 以上寬的一段都有明暗），
    上下列錯開 1 px；每 7 px 一個最暗的小凹點。使用者 2026-12-19：蓋板外側沒有貼圖。"""
    mid, lit, drk, seam = (156, 102, 62), (182, 126, 70), (128, 78, 48), (104, 58, 38)
    runs = [(mid, 2), (lit, 2), (mid, 2), (drk, 2), (lit, 2), (drk, 2), (mid, 2), (lit, 2)]
    seq = [c for c, n in runs for _ in range(n)]
    im = Image.new('RGB', (16, 16))
    for y in range(16):
        for x in range(16):
            c = seq[(x + y) % len(seq)]
            if (x + 3 * y) % 7 == 0 and c == drk: c = seam
            im.putpixel((x, y), c)
    im.save(TEXD + BRASS_EDGE + '.png')


def tone_textures():
    """看不到的底面（tD）和黃銅圈正面（bF）用的整張單色 16x16。石材和底座的貼圖由 bake_shadow_collector.py 照工法 H 畫。"""
    brass_edge_texture()
    for key, m, f in (('bF', 'b', 1.0), ('tD', 't', 0.62)):
        Image.new('RGB', (16, 16), tuple(round(c * f) for c in AVG[m])).save(TEXD + FLAT[key] + '.png')


def model(fill, claimed, md):
    els = []
    used = set()
    for e in geometry(fill, claimed):
        if 'plate' in e:
            name = e['plate']
            PLATES[name].save(TEXD + f'shadow_collector_face_{name}.png')
            for el in plate_elements(e):
                els.append(el)
            used.add(name)
        else:
            els += to_mc(e)
    tex = {}
    for el in els:
        for fc in el['faces'].values():
            key = fc['texture'][1:]
            if key in PLATES:
                tex[key] = f'mcslime:block/shadow_collector_face_{key}'
            elif key in FLAT:
                tex[key] = 'mcslime:block/' + FLAT[key]
            elif key == 'bE':
                tex[key] = 'mcslime:block/' + BRASS_EDGE
            else:
                tex[key] = tex_path(key[0], int(key[1]))
    tex['particle'] = tex_path('s', 2)
    return {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'ambientocclusion': False,
            'textures': tex, 'elements': els}


def main():
    load_src()
    tone_textures()
    md = os.path.join(ROOT, 'models/block/shadow_plort_collector')
    os.makedirs(md, exist_ok=True)
    n = {}
    for f in range(9):
        m = model(f, False, md)
        n[f] = len(m['elements'])
        dump(os.path.join(md, 'fill_%d.json' % f), m)
    dump(os.path.join(md, 'claimed.json'), model(8, True, md))
    print('elements per model', n)
    import bake_shadow_collector   # 石材、底座：工法 H（零重疊 UV、世界座標著色），改寫上面 10 個模型
    bake_shadow_collector.main()


def dump(path, obj):
    with open(path, 'w', encoding='utf-8', newline='') as fh:
        fh.write((json.dumps(obj, indent=1) + '\n').replace('\n', '\r\n'))


if __name__ == '__main__':
    main()
