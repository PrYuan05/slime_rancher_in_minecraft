"""迷宮 2x2 水管的另外三種配件（SR2 sr2_resource 實測，場景檔 zoneLab* 統計）：
  labyrinth_pipe_support  管夾支架 labyPipeSupport_01（29 處）：Ω 形銅帶跨過水管，兩腳外撇釘在牆上，45° 斜撐
                          （迷宮的 2x2 水管都貼著牆走，所以管夾整組轉 90° 釘在牆上）
  labyrinth_pipe_port     觀察窗 labyPipe01_glassPort（28 處）：水管頂上開一道窗，銅框、玻璃，看得到裡面的水
  labyrinth_pipe_burst    破管 labyPipe01_burst（9 處）：水管的盲端炸開，破口的碎片斜著往外翻，往下滴水
規則（使用者：「不論迷宮還是光影在做物件時都忘記可以用斜的去做」）：圓、弧、斜的部分一律用 22.5°／45° 的斜條拼，
不用階梯或直角方塊堆；不開 rescale；from/to 取整數；相鄰重疊的斜條錯開 1 px 深，正面不共面（不閃爍）。

座標：以水管中心線為原點的像素座標 (h, u, d)：h 水平、u 向上、d 沿著水管（一格 16）。每個元素整個交給一格
（元素可以伸出那格 16 px 以內，Minecraft 允許 -16..32），UV 寫明（不用自動 UV，旋轉元素才不會超出 0..16）。

用法（在 worktree 根目錄）：python -I docs/art_spec_v7/labyrinth/gen_pipe_support_port_burst.py [--preview]
"""
import json, math, os, sys, zipfile

ROOT = 'src/main/resources/assets/mcslime'
FIT = 'mcslime:block/labyrinth_pipe_fitting'
TEXS = {
    't': FIT, 'l': FIT + '_light', 'd': FIT + '_dark',   # 2026-12-18 配件黃銅改成拉絲金屬（paint_pipe_fitting.py），這三件共用
    'p': 'mcslime:block/labyrinth_pipe',                 # 水管本體（64x64 圖集，左上是管身）
    'w': 'mcslime:block/labyrinth_pipe_port_water',      # 窗裡的水（原版 water_still 染成迷宮水色，會動）
    'g': 'mcslime:block/labyrinth_pipe_port_glass',      # 窗玻璃
}
R_PIPE = 13.5          # 水管半徑（LabyrinthPipeBlock 13.5）
TAN = math.tan(math.radians(11.25))


def bar(h, u, L, T, d0, d1, ang, tex, rot_axis=None):
    """一根長條：中心 (h, u)，長 L（沿 ang 方向，ang 是從 +h 往 +u 的角度）、厚 T、深 d0..d1。
    rot_axis 給 'tangent' 時表示另一種斜法（見 tilt）。"""
    return {'h': h, 'u': u, 'L': L, 'T': T, 'd0': d0, 'd1': d1, 'ang': ang, 'tex': tex}


def tilt(h, u, W, T, d0, d1, side, ang, tex):
    """破口的翻片：一片 W 寬、T 厚、沿水管 d0..d1 長的板，貼在管口 side（'top','bottom','left','right'），
    以靠管身那端為軸往外翻 ang 度（繞切線軸，單軸旋轉）。"""
    return {'tilt': True, 'h': h, 'u': u, 'W': W, 'T': T, 'd0': d0, 'd1': d1, 'side': side, 'ang': ang, 'tex': tex}


def ring_bars(R, T, phis, d_even, d_odd, tex, L=None):
    """沿半徑 R 的 16 邊形取一段：phis 是中心角（22.5 的倍數），偶數根和奇數根的深度錯開。"""
    out = []
    L = L or int(math.ceil(2 * R * TAN)) + 1
    for k, phi in enumerate(phis):
        r = math.radians(phi)
        d0, d1 = d_even if k % 2 == 0 else d_odd
        out.append(bar(R * math.cos(r), R * math.sin(r), L, T, d0, d1, phi + 90, tex))
    return out


# ---------------------------------------------------------------- 三種配件的幾何（水管中心座標）

def support():
    """Ω 管夾：半徑 14.5 的半圈銅帶（9 根斜條）跨過水管，兩側直腳到地（地面 u = -16），腳外撇成平腳掌，
    腳和掌之間一根 45° 斜撐。"""
    E = ring_bars(14.5, 3, [k * 22.5 for k in range(9)], (5, 11), (6, 10), 't', L=7)
    for s in (-1, 1):
        E.append(bar(s * 14.5, -6.5, 13, 3, 5, 11, 90, 't'))             # 直腳
        E.append(bar(s * 19.5, -14.5, 11, 3, 4, 12, 0, 'l'))             # 外撇的腳掌
        E.append(bar(s * 19, -8, 11, 2, 6, 10, -45 * s, 't'))           # 45° 斜撐（腳上段到腳掌外端）
        E.append(bar(s * 23, -12.5, 2, 1, 7, 9, 0, 'd'))                 # 腳掌上的螺栓
    return E


def on_wall(elements, side):
    """把落地的管夾轉成釘在牆上：side -1 牆在 -h（腳朝 -h），+1 牆在 +h。整組繞水管中心轉 ∓90°。"""
    out = []
    for e in elements:
        e = dict(e)
        h, u = e['h'], e['u']
        if side < 0:
            e['h'], e['u'], e['ang'] = u, -h, e['ang'] - 90
        else:
            e['h'], e['u'], e['ang'] = -u, h, e['ang'] + 90
        out.append(e)
    return out


def port(section):
    """觀察窗的一格（上半管）。section：'first'、'mid'、'last'（窗沿 +d 走）。
    管殼：半徑 12.5、厚 2 的 16 邊形，只留 0°、22.5° 和 157.5°、180°；45°、135° 換成較厚的亮銅窗框；
    中間 67.5°～112.5° 是窗，上面一片平玻璃（u 10），裡面 u 4 一層水面。窗的兩端：一圈 16 邊形的銅箍。"""
    E = []
    for k, phi in enumerate((0, 22.5, 157.5, 180)):
        r = math.radians(phi)
        E.append(bar(12.5 * math.cos(r), 12.5 * math.sin(r), 6, 2, 0, 16, phi + 90, 'p'))
    for phi in (45, 135):
        r = math.radians(phi)
        E.append(bar(12.5 * math.cos(r), 12.5 * math.sin(r), 7, 3, 0, 16, phi + 90, 'l'))
    lo, hi = (4, 16) if section == 'first' else (0, 12) if section == 'last' else (0, 16)
    E.append(bar(0, 10.5, 14, 1, lo, hi, 0, 'g'))                         # 平玻璃
    E += [bar(s * 5.5, 3.5, 11, 1, 0, 16, 0, 'w') for s in (-1, 1)]       # 水面（兩片，各 11 寬）
    if section != 'mid':
        d = (1, 4) if section == 'first' else (12, 15)
        dodd = (2, 3) if section == 'first' else (13, 14)
        E += ring_bars(14, 3, [k * 22.5 for k in range(9)], d, dodd, 't', L=7)   # 窗端的銅箍（上半圈）
    return E


def burst():
    """破管：水管最後一格（開口朝 +d）。管殼是半徑 12.5、厚 2 的整圈 16 邊形，每根從 d 0 長到參差不齊的
    破口（d 6～16）；上下左右四片翻片斜著往外翻 22.5°／45°；管裡 d 2～5 疊四片轉 0／22.5／45／-22.5 的水面方片，
    拼成滿管水的 16 邊形（四片不同深度，不共面）。"""
    E = []
    ends = [16, 11, 14, 8, 15, 10, 13, 7, 16, 12, 9, 14, 11, 16, 8, 13]   # 參差的破口
    for k in range(16):
        phi = k * 22.5
        r = math.radians(phi)
        d1 = ends[k]
        if k % 4 == 0:
            d1 = 6                                                         # 四個翻片的位置，管殼只到 6
        E.append(bar(12.5 * math.cos(r), 12.5 * math.sin(r), 6, 2, 0, d1, phi + 90, 'p'))
    for side, ang in (('top', 45), ('bottom', 22.5), ('left', 22.5), ('right', 45)):
        E.append(tilt(0, 0, 6, 3, 6, 15, side, ang, "p"))
    for i, a in enumerate((0, 22.5, 45, -22.5)):
        E.append(bar(0, 0, 18, 18, 2 + i, 3 + i, a, 'w'))                  # 管裡的水面（靜止的水，不是水源；L、T 是方片邊長）
    return E


# ---------------------------------------------------------------- 轉成 Minecraft 元素

CROSS = {'x': ('y', 'z'), 'y': ('x', 'z'), 'z': ('x', 'y')}


def up_index(axis):
    """這個方向的水管，兩個橫軸裡哪一個朝上（0 第一個、1 第二個）。"""
    return 0 if axis == 'x' else 1


def to_pab(axis, h, u):
    """(h, u) 換成 (pa, pb)：pa、pb 是 x、y、z 順序裡跳過水管方向的兩個橫軸。"""
    return (u, h) if up_index(axis) == 0 else (h, u)


def snap(c, size):
    """中心 c、長 size：調成 from/to 都是整數（中心對齊 0.5，長度奇偶跟著調）。"""
    c = round(c * 2) / 2
    size = int(round(size))
    if (c - size / 2) != int(c - size / 2):
        size += 1
    return c, size


def face_uvs(tex, sx, sy, sz):
    """六面的 UV，依面的大小（16 texel/格）；水管圖集 64 px，一格 4 uv。"""
    k = 0.25 if tex == 'p' else 1.0
    def uv(w, h): return [0, 0, round(min(w, 16) * k, 4), round(min(h, 16) * k, 4)]
    return {'north': {'uv': uv(sx, sy), 'texture': '#' + tex}, 'south': {'uv': uv(sx, sy), 'texture': '#' + tex},
            'east': {'uv': uv(sz, sy), 'texture': '#' + tex}, 'west': {'uv': uv(sz, sy), 'texture': '#' + tex},
            'up': {'uv': uv(sx, sz), 'texture': '#' + tex}, 'down': {'uv': uv(sx, sz), 'texture': '#' + tex}}


def world_box(e, axis, positive):
    """元素在「水管中心座標」下的世界 from/to、旋轉軸與角度、旋轉原點（尚未減去格子原點）。座標單位 px，
    水管中心在 (0, 0)，d 是這一格裡沿水管的深度（positive=False 時翻成 16-d）。"""
    c0, c1 = CROSS[axis]
    dd0, dd1 = (e['d0'], e['d1']) if positive else (16 - e['d1'], 16 - e['d0'])
    lo, hi = {}, {}
    if e.get('tilt'):
        # 翻片：貼在管口的那一側，沿水管長 d0..d1，繞切線軸以靠管身那端為軸翻出去
        side = e['side']
        n_h, n_u = {'top': (0, 1), 'bottom': (0, -1), 'left': (-1, 0), 'right': (1, 0)}[side]
        r = 12.5
        ch, cu = n_h * r, n_u * r
        # 板：法向是徑向（厚 T），切向寬 W
        tw = (e['W'], e['T']) if n_u != 0 else (e['T'], e['W'])         # (h 寬, u 寬)
        bh, bu = to_pab(axis, ch, cu)
        wa, wb = to_pab(axis, *tw)
        lo[c0], hi[c0] = bh - wa / 2, bh + wa / 2
        lo[c1], hi[c1] = bu - wb / 2, bu + wb / 2
        lo[axis], hi[axis] = dd0, dd1
        root = dd0 if positive else dd1                                      # 靠管身那端
        # 切線軸：上下兩片繞 h 軸，左右兩片繞 u 軸；h、u 換成世界軸
        t_axis = (c1 if up_index(axis) == 0 else c0) if n_u != 0 else (c0 if up_index(axis) == 0 else c1)
        # 往外翻的方向：用旋轉矩陣試算正負，讓板的自由端遠離中心
        ang = e['ang']
        origin = {c0: bh, c1: bu, axis: root}
        sign = tilt_sign(axis, t_axis, (bh, bu), root, dd0 + dd1 - root, c0, c1)
        return lo, hi, t_axis, ang * sign, origin
    a_h, a_u = math.cos(math.radians(e['ang'])), math.sin(math.radians(e['ang']))
    da, db = to_pab(axis, a_h, a_u)
    ang = math.degrees(math.atan2(db, da))                                  # 長軸在 (pa, pb) 平面上的方向
    ang = (ang + 90) % 180 - 90                                              # -90..90
    if abs(ang) <= 45 + 1e-6:
        base, rot = 0, ang                                                   # 長軸沿 pa，轉 rot
    else:
        base, rot = 1, ang - 90 if ang > 0 else ang + 90                     # 長軸沿 pb
    ca, cb = to_pab(axis, e['h'], e['u'])
    L, T = e['L'], e['T']
    sa, sb = (L, T) if base == 0 else (T, L)
    ca, sa = snap(ca, sa)
    cb, sb = snap(cb, sb)
    lo[c0], hi[c0] = ca - sa / 2, ca + sa / 2
    lo[c1], hi[c1] = cb - sb / 2, cb + sb / 2
    lo[axis], hi[axis] = dd0, dd1
    rot = round(rot / 22.5) * 22.5
    # 26.3 單軸旋轉是右手法則逆時針；x 軸的 (y, z) 和 z 軸的 (x, y) 都是 pa→pb 逆時針
    origin = {c0: ca, c1: cb, axis: (dd0 + dd1) / 2}
    return lo, hi, axis if rot != 0 else None, rot, origin


def tilt_sign(axis, t_axis, center, root, tip, c0, c1):
    """翻片繞 t_axis 轉 +ang 時，自由端是否往外（離中心線）；是就回傳 +1。"""
    import numpy as np
    sys.path.insert(0, 'tools')
    from ssbrush_baker import rot_matrix
    idx = {'x': 0, 'y': 1, 'z': 2}
    p_root = np.zeros(3); p_tip = np.zeros(3)
    p_root[idx[c0]], p_root[idx[c1]] = center
    p_root[idx[axis]] = root
    p_tip[:] = p_root
    p_tip[idx[axis]] = tip
    R = rot_matrix(t_axis, 30)
    q = R @ (p_tip - p_root) + p_root
    rad = lambda p: math.hypot(p[idx[c0]], p[idx[c1]])
    return 1 if rad(q) > rad(p_tip) else -1


def cell_of(lo, hi, cells, axis):
    """元素交給哪一格：候選格裡，元素伸出那格最少的一格（要在 -16..32 以內）。cells 是 (a, b)。"""
    c0, c1 = CROSS[axis]
    best, bestv = None, 1e9
    for a, b in cells:
        oa, ob = (a - 2) * 16, (b - 2) * 16
        over = max(0, oa - lo[c0]) + max(0, lo[c0] + 0 - oa - 16 + (hi[c0] - lo[c0])) \
            + max(0, ob - lo[c1]) + max(0, hi[c1] - ob - 16)
        over = max(0, oa - lo[c0]) + max(0, hi[c0] - oa - 16) + max(0, ob - lo[c1]) + max(0, hi[c1] - ob - 16)
        fits = lo[c0] - oa >= -16 and hi[c0] - oa <= 32 and lo[c1] - ob >= -16 and hi[c1] - ob <= 32
        if fits and over < bestv:
            best, bestv = (a, b), over
    if best is None:
        raise ValueError(f'no cell for {lo} {hi}')
    return best


def build(elements, axis, positive, cells):
    """把元素分到各格，回傳 {(a, b): [Minecraft 元素]}。"""
    c0, c1 = CROSS[axis]
    out = {c: [] for c in cells}
    for e in elements:
        lo, hi, raxis, ang, origin = world_box(e, axis, positive)
        a, b = cell_of(lo, hi, cells, axis)
        off = {c0: (a - 2) * 16, c1: (b - 2) * 16, axis: 0}
        f = [lo[k] - off[k] for k in 'xyz']
        t = [hi[k] - off[k] for k in 'xyz']
        for v in f + t:
            assert abs(v - round(v)) < 1e-6 and -16 <= v <= 32, (f, t, e)
        f, t = [int(round(v)) for v in f], [int(round(v)) for v in t]
        el = {'from': f, 'to': t, 'faces': face_uvs(e['tex'], t[0] - f[0], t[1] - f[1], t[2] - f[2])}
        if raxis is not None and ang != 0:
            o = [origin[k] - off[k] for k in 'xyz']
            el['rotation'] = {'angle': ang, 'axis': raxis, 'origin': o}
        out[(a, b)].append(el)
    return out


# ---------------------------------------------------------------- 寫檔

def dump(path, obj):
    with open(path, 'w', encoding='utf-8', newline='') as f:
        f.write((json.dumps(obj, indent=1) + '\n').replace('\n', '\r\n'))


def textures():
    """觀察窗的水（原版 water_still 每格染成 Waterworks 水色 #2DD4BF，保留動畫）和玻璃。"""
    from PIL import Image
    jar = next(p for p in ('build/moddev/artifacts/minecraft-patched-26.3.0.118.jar',
                           '../../../build/moddev/artifacts/minecraft-patched-26.3.0.118.jar') if os.path.exists(p))
    z = zipfile.ZipFile(jar)
    import io
    water = Image.open(io.BytesIO(z.read('assets/minecraft/textures/block/water_still.png'))).convert('RGBA')
    tint = (0x2D, 0xD4, 0xBF)
    px = water.load()
    for y in range(water.height):
        for x in range(water.width):
            r, g, b, a = px[x, y]
            px[x, y] = (r * tint[0] // 255, g * tint[1] // 255, b * tint[2] // 255, a)
    tex = f'{ROOT}/textures/block'
    water.save(f'{tex}/labyrinth_pipe_port_water.png')
    dump(f'{tex}/labyrinth_pipe_port_water.png.mcmeta', {'animation': {'frametime': 2}})
    # 玻璃：淡青、很透，左上到右下兩道斜的亮痕（2～3 px 一段）
    g = Image.new('RGBA', (16, 16), (196, 236, 232, 46))
    gp = g.load()
    for i in range(16):
        for (x0, w) in ((2, 2), (9, 1)):
            x = x0 + i // 2
            y = i
            for k in range(w):
                if 0 <= x + k < 16 and y % 8 < 5:
                    gp[x + k, y] = (232, 250, 246, 110)
    for x in range(16):
        gp[x, 0] = (150, 200, 196, 90)
        gp[x, 15] = (150, 200, 196, 90)
    g.save(f'{tex}/labyrinth_pipe_port_glass.png')


def write():
    textures()
    md = f'{ROOT}/models/block/pipe_fitting'
    os.makedirs(md, exist_ok=True)
    empty = 'mcslime:block/pipe_fitting/empty'
    # 支架：管子四周 4x4 去掉管子自己的 2x2 和地面那一排
    # 管夾釘在管子旁邊的牆上（迷宮的 2x2 水管都貼牆走，沒有貼地的）：positive 表示牆在 +h，否則在 -h
    for kind in ('support',):
        variants = {}
        for axis in 'xyz':
            for positive in (False, True):
                cells = []
                if axis != 'y':
                    wall_h = 3 if positive else 0
                    for a in range(4):
                        for b in range(4):
                            h_i, u_i = (b, a) if up_index(axis) == 0 else (a, b)
                            if h_i == wall_h or (1 <= a <= 2 and 1 <= b <= 2): continue
                            cells.append((a, b))
                    built = build(on_wall(support(), 1 if positive else -1), axis, True, cells)
                else:
                    built = {}
                for part in range(16):
                    a, b = part % 4, part // 4
                    key = f'axis={axis},part={part},positive={str(positive).lower()}'
                    els = built.get((a, b))
                    if not els:
                        variants[key] = {'model': empty}
                        continue
                    name = f'{kind}_{axis}{"p" if positive else "n"}_{part}'
                    dump(f'{md}/{name}.json', {'parent': 'minecraft:block/block', 'textures': dict(TEXS, particle=FIT), 'elements': els})
                    variants[key] = {'model': f'mcslime:block/pipe_fitting/{name}'}
        dump(f'{ROOT}/blockstates/labyrinth_pipe_{kind}.json', {'variants': variants})
    # 破管：管子最後一格的 2x2（開口朝 + 若 positive）
    variants = {}
    for axis in 'xyz':
        for positive in (False, True):
            cells = [(a, b) for a in (1, 2) for b in (1, 2)]
            built = build(burst(), axis, positive, cells) if axis != 'y' else {}
            for part in range(16):
                a, b = part % 4, part // 4
                key = f'axis={axis},part={part},positive={str(positive).lower()}'
                els = built.get((a, b))
                if not els:
                    variants[key] = {'model': empty}
                    continue
                name = f'burst_{axis}{"p" if positive else "n"}_{part}'
                dump(f'{md}/{name}.json', {'parent': 'minecraft:block/block', 'textures': dict(TEXS, particle=FIT), 'elements': els})
                variants[key] = {'model': f'mcslime:block/pipe_fitting/{name}'}
    dump(f'{ROOT}/blockstates/labyrinth_pipe_burst.json', {'variants': variants})
    # 觀察窗：管子上半的兩格（LabyrinthPipeBlock 的 corner），三段；其他狀態照一般水管
    with open(f'{ROOT}/blockstates/labyrinth_pipe.json', encoding='utf-8') as f:
        plain = json.load(f)['variants']
    variants = {}
    for axis in 'xyz':
        for corner in range(4):
            da, db = (0 if corner & 1 else 1), (0 if corner & 2 else 1)      # LabyrinthPipeBlock.state 的反算
            a, b = da + 1, db + 1
            u_i = a if up_index(axis) == 0 else b
            for section in ('first', 'mid', 'last'):
                key = f'axis={axis},corner={corner},section={section}'
                if axis == 'y' or u_i != 2:
                    variants[key] = plain[f'axis={axis},corner={corner}']
                    continue
                cells = [(a2, b2) for a2 in (1, 2) for b2 in (1, 2)
                         if (a2 if up_index(axis) == 0 else b2) == 2]
                built = build(port(section), axis, True, cells)
                name = f'port_{axis}_{corner}_{section}'
                dump(f'{md}/{name}.json', {'parent': 'minecraft:block/block', 'render_type': 'minecraft:translucent',
                                           'textures': dict(TEXS, particle=TEXS['p']), 'elements': built[(a, b)]})
                variants[key] = {'model': f'mcslime:block/pipe_fitting/{name}'}
    dump(f'{ROOT}/blockstates/labyrinth_pipe_port.json', {'variants': variants})
    print('ok')


# ---------------------------------------------------------------- 預覽（世界座標組合，點雲投影）

COLORS = {'t': (163, 108, 65), 'l': (173, 120, 73), 'd': (60, 44, 40), 'p': (92, 88, 124),
          'w': (45, 190, 170), 'g': (200, 240, 236)}


def preview(out):
    import numpy as np
    from PIL import Image, ImageDraw
    sys.path.insert(0, 'tools')
    from ssbrush_baker import parse_mc_model
    pipe_r = R_PIPE

    def scene(kind, axis):
        els = []
        if kind == 'support':
            cells = [(a, b) for a in range(4) for b in range(4)
                     if ((b, a) if up_index(axis) == 0 else (a, b))[0] != 0 and not (1 <= a <= 2 and 1 <= b <= 2)]
            for slice_, d0 in ((0, 0),):
                for (a, b), es in build(on_wall(support(), -1), axis, True, cells).items():
                    els += [(a, b, 0, e) for e in es]
        elif kind == 'port':
            for i, sec in enumerate(('first', 'mid', 'mid', 'last')):
                cells = [(a2, b2) for a2 in (1, 2) for b2 in (1, 2) if (a2 if up_index(axis) == 0 else b2) == 2]
                for (a, b), es in build(port(sec), axis, True, cells).items():
                    els += [(a, b, i, e) for e in es]
        else:
            cells = [(a, b) for a in (1, 2) for b in (1, 2)]
            for (a, b), es in build(burst(), axis, True, cells).items():
                els += [(a, b, 0, e) for e in es]
        return els

    def points(axis, els, extra_pipe):
        c0, c1 = CROSS[axis]
        idx = {'x': 0, 'y': 1, 'z': 2}
        P, C = [], []
        for a, b, sl, el in els:
            m = {'elements': [el]}
            cube = parse_mc_model(m)[0]
            off = np.zeros(3)
            off[idx[c0]] = (a - 2) * 16
            off[idx[c1]] = (b - 2) * 16
            off[idx[axis]] = sl * 16
            tex = list(el['faces'].values())[0]['texture'][1:]
            col = np.array(COLORS[tex]) / 255
            for face, n in (('north', (0, 0, -1)), ('south', (0, 0, 1)), ('east', (1, 0, 0)), ('west', (-1, 0, 0)), ('up', (0, 1, 0)), ('down', (0, -1, 0))):
                f, t = cube.frm, cube.to
                g = np.mgrid[0:1:24j, 0:1:24j].reshape(2, -1).T
                ax = [i for i in range(3) if n[i] == 0]
                k = [i for i in range(3) if n[i] != 0][0]
                p = np.zeros((len(g), 3))
                p[:, ax[0]] = f[ax[0]] + g[:, 0] * (t[ax[0]] - f[ax[0]])
                p[:, ax[1]] = f[ax[1]] + g[:, 1] * (t[ax[1]] - f[ax[1]])
                p[:, k] = t[k] if n[k] > 0 else f[k]
                w = cube.to_world(p) + off
                nw = cube.normal_to_world(n)
                shade = nw[0] ** 2 * 0.6 + nw[2] ** 2 * 0.8 + nw[1] ** 2 * (1.0 if nw[1] > 0 else 0.5)
                P.append(w); C.append(np.tile(col * shade, (len(w), 1)))
        if extra_pipe:
            # 前後兩格一般水管（圓柱近似），看接縫
            n_sl = extra_pipe
            th = np.linspace(0, 2 * np.pi, 160)
            for d in np.linspace(-16 * 2, 16 * (n_sl + 2), 400):
                if 0 <= d <= 16 * n_sl: continue
                p = np.zeros((len(th), 3))
                p[:, idx[c0]] = pipe_r * np.cos(th)
                p[:, idx[c1]] = pipe_r * np.sin(th)
                p[:, idx[axis]] = d
                P.append(p); C.append(np.tile(np.array(COLORS['p']) / 255 * 0.8, (len(th), 1)))
        return np.concatenate(P), np.concatenate(C)

    def view(P, C, to_eye, span=80, S=320, center=None):
        to_eye = np.array(to_eye, float); fwd = -to_eye / np.linalg.norm(to_eye)
        up0 = np.array([0, 1, 0.]) if abs(fwd[1]) < 0.95 else np.array([0, 0, 1.])
        right = np.cross(fwd, up0); right /= np.linalg.norm(right); up = np.cross(right, fwd)
        ctr = P.mean(0) if center is None else np.array(center)
        sx = (P - ctr) @ right; sy = (P - ctr) @ up; dep = (P - ctr) @ fwd
        xi = ((sx / span + 0.5) * S).astype(int); yi = ((-sy / span + 0.5) * S).astype(int)
        ok = (xi >= 0) & (xi < S) & (yi >= 0) & (yi < S)
        img = np.zeros((S, S, 3)) + 0.16
        order = np.argsort(-dep[ok])
        img[yi[ok][order], xi[ok][order]] = C[ok][order]
        return Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8))

    rows = []
    for kind, pipe_slices in (('support', 1), ('port', 4), ('burst', 1)):
        axis = 'z'
        els = scene(kind, axis)
        P, C = points(axis, els, pipe_slices if kind != 'burst' else 0)
        if kind == 'burst':
            # 只畫後面的水管
            th = np.linspace(0, 2 * np.pi, 160)
            ex = []
            for d in np.linspace(-48, 0, 200):
                p = np.zeros((len(th), 3)); p[:, 0] = R_PIPE * np.cos(th); p[:, 1] = R_PIPE * np.sin(th); p[:, 2] = d; ex.append(p)
            ex = np.concatenate(ex)
            P = np.concatenate([P, ex]); C = np.concatenate([C, np.tile(np.array(COLORS['p']) / 255 * 0.8, (len(ex), 1))])
        ctr = (0, 0, 8 * pipe_slices)
        tiles = [view(P, C, e, center=ctr) for e in ((0, 0, 1), (1, 0, 0), (0, 1, 0.001), (1, 0.7, 1.2), (-1, 0.5, 0.6))]
        rows.append((kind, tiles))
    S = 320
    sheet = Image.new('RGB', (S * 5 + 12, (S + 24) * len(rows) + 6), (24, 24, 24))
    d = ImageDraw.Draw(sheet)
    for i, (kind, tiles) in enumerate(rows):
        for j, t in enumerate(tiles):
            sheet.paste(t, (2 + j * (S + 2), 24 + i * (S + 24)))
        d.text((6, 6 + i * (S + 24)), kind + '  (front / side / top / iso / iso2)', fill=(255, 230, 120))
    sheet.save(out)
    print('preview', out)


if __name__ == '__main__':
    if '--write' in sys.argv:
        write()
    if '--preview' in sys.argv:
        preview('build/previews/pipe_support_port_burst.png')
