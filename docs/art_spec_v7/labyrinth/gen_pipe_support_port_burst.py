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
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import round16

ROOT = 'src/main/resources/assets/mcslime'
FIT = 'mcslime:block/labyrinth_pipe_fitting'
TEXS = {
    't': FIT, 'l': FIT + '_light', 'd': FIT + '_dark', 'B': FIT + '_bright',   # 2026-12-18 配件黃銅改成拉絲金屬（paint_pipe_fitting.py），這三件共用
    'p': 'mcslime:block/labyrinth_pipe',                 # 水管本體（64x64 圖集，左上是管身）
    'w': 'mcslime:block/labyrinth_pipe_port_water',      # 窗裡的水（原版 water_still 染成迷宮水色，會動）
    'g': 'mcslime:block/labyrinth_pipe_port_glass',      # 窗玻璃
    'F': FIT + '_flat',                                  # 圓形零件的正面：整張同一色（只有側面畫拉絲、明暗）
    'Fd': FIT + '_flat_dark',                            # 圓形零件的背面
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


# ---------------------------------------------------------------- 烘焙明暗（協調 session：「缺乏陰影變化」）
# 遊戲只依最接近的軸向打光，斜 22.5° 的面全部一樣亮。所以每根斜條依它朝外的方向自己選一階亮度：
# 光從左上方來（h 往左、u 往上），朝光的最亮（B），背光的最暗（d）；亮材質（l）整體高一階。
LIGHT = (-0.45, 0.89)
TONES = ['d', 't', 'l', 'B']


def tone(phi, tex):
    """朝外方向 phi 度（從 +h 往 +u）的斜條用哪一階：tex 是材質（'t' 本體、'l' 亮件），其他貼圖不變。"""
    if tex not in ('t', 'l', 'd'):
        return tex
    r = math.radians(phi)
    dot = math.cos(r) * LIGHT[0] + math.sin(r) * LIGHT[1]
    k = 3 if dot > 0.45 else 2 if dot > 0 else 1 if dot > -0.45 else 0
    k += 1 if tex == 'l' else -1 if tex == 'd' else 0
    return TONES[max(0, min(3, k))]


def ring_bars(R, T, phis, d_even, d_odd, tex, L=None):
    """沿半徑 R 的 16 邊形取一段：phis 是中心角（22.5 的倍數），偶數根和奇數根的深度錯開。"""
    out = []
    L = L or int(math.ceil(2 * R * TAN)) + 1
    for k, phi in enumerate(phis):
        r = math.radians(phi)
        d0, d1 = d_even if k % 2 == 0 else d_odd
        e = bar(R * math.cos(r), R * math.sin(r), L, T, d0, d1, phi + 90, tone(phi, tex))
        e['phi'], e['mat'] = phi, tex                                        # 轉向後（on_wall）要重選亮度
        out.append(e)
    return out


# ---------------------------------------------------------------- 三種配件的幾何（水管中心座標）

def support():
    """Ω 管夾：半徑 14.5 的半圈銅帶（9 根斜條）跨過水管，兩側直腳到地（地面 u = -16），腳外撇成平腳掌，
    腳和掌之間一根 45° 斜撐。"""
    # 0° 和 180° 那兩根和直腳在同一直線上（面共平面會閃），不畫，直腳往上接到 22.5° 那根
    E = ring_bars(14.5, 3, [k * 22.5 for k in range(1, 8)], (6, 10), (5, 11), 't', L=7)
    for s in (-1, 1):
        E.append(bar(s * 14.5, -5, 16, 3, 5, 11, 90, 't'))               # 直腳（u -13..3）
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
        turn = -90 if side < 0 else 90
        if side < 0:
            e['h'], e['u'], e['ang'] = u, -h, e['ang'] - 90
        else:
            e['h'], e['u'], e['ang'] = -u, h, e['ang'] + 90
        if 'phi' in e:
            e['phi'] += turn
            e['tex'] = tone(e['phi'], e['mat'])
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
        E.append(bar(12.5 * math.cos(r), 12.5 * math.sin(r), 9, 3, 0, 16, phi + 90, tone(phi, 'l')))   # 長 9：和窗端銅箍的斜條（長 7）側面不共平面
    lo, hi = (4, 16) if section == 'first' else (0, 12) if section == 'last' else (0, 16)
    E.append(bar(0, 10.5, 14, 1, lo, hi, 0, 'g'))                         # 平玻璃
    E += [bar(s * 5.5, 3.5, 11, 1, 0, 16, 0, 'w') for s in (-1, 1)]       # 水面（兩片，各 11 寬）
    for e in E: e['open_ends'] = True              # d 0、16 兩端貼著下一格水管：端面不畫（見 build）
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
        E.append(dict(bar(12.5 * math.cos(r), 12.5 * math.sin(r), 6, 2, 0, d1, phi + 90, 'p'), open_ends=True))
    for side, ang in (('top', 45), ('bottom', 22.5), ('left', 22.5), ('right', 45)):
        E.append(tilt(0, 0, 4, 3, 6, 15, side, ang, "p"))           # 寬 4（管殼條寬 6）：側面不和管殼共平面
    for i, a in enumerate((0, 22.5, 45, -22.5)):
        E.append(bar(0, 0, 18, 18, 2 + i, 3 + i, a, 'w'))                  # 管裡的水面（靜止的水，不是水源；L、T 是方片邊長）
    return E


# ---------------------------------------------------------------- #180 的三種舊配件，改用斜條重做（工法 G-2）
# 原本 gen_pipe_fittings.py 用 2 px 一列的長方形堆出圓，邊緣是階梯；使用者：「先修模型讓他斜放」。
# 大小、深度照舊（SR2 labyPipeDecoCap_01、labyPipeGrate、labyPipeConnectorWall_01），佔的格子也照舊，放置邏輯不動。

def ring16(Rc, T, d0, d1, tex, L=None, back=False):
    """整圈 16 邊形（22.5° 一根斜條），中心半徑 Rc、厚 T，同一個深度；每根依朝向選亮度。
    前後兩面不畫（正面由 face_plate 的鏤空面片畫，背面藏著）；back=True 時留背面（取單一暗色）。"""
    E = ring_bars(Rc, T, [k * 22.5 for k in range(16)], (d0, d1), (d0, d1), tex, L)
    for e in E: e['no_axial'] = True; e['keep_back'] = back
    return E


def disc16(R, d0, d1, tex, back=False):
    """實心 16 邊形圓盤的側面：一圈厚 3 的 16 邊形斜條（外緣半徑 R），每段朝外的那一面就是圓周，依朝向選亮度；
    盤面（前、後）由 face_plate 的面片畫，裡面是空的。"""
    return ring16(R - 1.5, 3, d0, d1, tex, back=back)


def face_plate(name, S, d, back=None):
    # back：背面面片的深度。不要放在 0（格子邊界上）：邊界上的面會拿隔壁方塊（牆、水管）的光，整片變黑
    """一片朝外的零厚度面片（深度 d，邊長 2S，水管中心為圓心），貼 labyrinth_pipe_face_<name>.png（鏤空，
    依位置畫好受光、凹槽、亮邊與拉絲）。每一層一張，只畫這一層露出來的環或圓。"""
    return {'plate': name, 'S': S, 'd': d, 'back': back, 'tex': 'f_' + name}


# 每一層的面：(名字, 半邊長 S, [(內緣, 外緣, 樣式, 材質)])；內外緣是 16 邊形的邊心距
FACE_LAYERS = {
    'cap_rim': (16, [(14, 16, 'rim', 'light')]),     # 14 以內是本體（前面被本體蓋住；背面兩片不重疊，不閃）
    'cap_body': (16, [(0, 14, 'face', 'base'), (7, 8.5, 'groove', 'base')]),
    'cap_boss': (16, [(0, 6, 'boss', 'light')]),
    'grate_rim': (16, [(13, 16, 'rim', 'light')]),
    'flange_collar': (16, [(13, 16, 'rim', 'light')]),
    'flange_disc': (32, [(16, 26, 'face', 'base'), (16, 17.5, 'groove', 'base')]),
    'flange_rim': (32, [(23, 26, 'rim', 'light')]),
}


def split_long(E):
    """正放（0°／90°）的元素長或寬超過 16 px 時切成幾段（UV 不能超過一格 16 texel），每段長度取整數、端點對齊整數。"""
    out = []
    for e in E:
        if e.get('tilt') or e.get('plate') or e.get('round') or e['ang'] % 90 != 0 or (e['L'] <= 16 and e['T'] <= 16):
            out.append(e); continue
        along_h = (e['ang'] % 180 == 0)
        def cuts(c, size):
            n = int(math.ceil(size / 16))
            lo = c - size / 2
            edges = [lo + round(size * k / n) for k in range(n + 1)]
            return [((edges[k] + edges[k + 1]) / 2, edges[k + 1] - edges[k]) for k in range(n)]
        sh, su = (e['L'], e['T']) if along_h else (e['T'], e['L'])
        for ch, wh in cuts(e['h'], sh):
            for cu, wu in cuts(e['u'], su):
                f = dict(e); f['h'], f['u'], f['ang'] = ch, cu, 0
                f['L'], f['T'] = wh, wu
                out.append(f)
    return out


# 2026-12-18 使用者：「你明明可以用斜的方塊的側面當作弧形……也只在他側面畫圖」。圓周就是斜條自己的側面（round16），
# 不再用「正面鏤空面片 + 一圈側面斜條」兩組拼（大小對不準，會突出或留縫）。每一層自己一組，層和層前後錯開 ≥ 1 px。

def rnd(pieces, d0, d1, tex, back=False):
    """一層圓形零件：round16 的方塊，深 d0..d1（從管口往外量），材質 tex（外圈面依朝向選亮度），back 留背面。"""
    return {'round': pieces, 'd0': d0, 'd1': d1, 'tex': tex, 'back': back}


def fit_cap():
    """管口銅蓋：本體（圓盤 R15，深 0..6）、一圈凸台（R10，6..8）、頂凸（R5，8..10），頂上一顆轉 45° 的小方凸。"""
    return [rnd(round16.disc(15), 0, 6, 't', back=True), rnd(round16.disc(10), 6, 8, 'l'),
            rnd(round16.disc(5), 8, 10, 'l'), bolt(0, 0, 4, 10, 11, 45)]


def bolt(h, u, size, d0, d1, ang):
    """小凸點（螺栓、鉚釘）：正面亮件色，上側面最亮、下側面最暗（光從上方來）。"""
    e = bar(h, u, size, size, d0, d1, ang, 'l')
    e['bolt'] = True
    return e


def fit_grate(axis):
    """管口圓格柵：16 邊形圓框（外 15、厚 3、深 0..3），框內六根直柵（寬 2，深 1..2，收在框的內圈 12 以內）
    和一道暗色橫檔（深 0..1）。柵條沿「上下」（水平的管子），直立的管子沿 x。"""
    E = [rnd(round16.ring(15, 3), 0, 3, 'l', back=True)]
    along = 0 if axis == 'y' else 90
    for x in (-10, -6, -2, 2, 6, 10):
        half = int(math.sqrt(12 ** 2 - (abs(x) + 1) ** 2))
        c = (x, 0) if along == 90 else (0, x)
        E.append(bar(c[0], c[1], 2 * half, 2, 1, 2, along, 't'))
    E.append(bar(0, 0, 22, 2, 0, 1, along + 90, 'd'))
    return E


def fit_flange():
    """牆面管座：套環（圓環外 15、厚 3、深 0..15）、貼牆的大圓盤（R25，深 0..3）、外圈凸緣（圓環外 25、厚 3，3..5）、
    六顆八角螺栓（3..6 和轉 45° 的 3..5）。"""
    E = [rnd(round16.ring(15, 3), 0, 15, 'l'), rnd(round16.disc(25), 0, 3, 't'), rnd(round16.ring(25, 3), 3, 5, 'l')]
    for k in range(6):
        t = math.radians(30 + 60 * k)
        cx, cy = round(19 * math.cos(t)), round(19 * math.sin(t))
        E.append(bolt(cx, cy, 4, 3, 6, 0))
        E.append(bolt(cx, cy, 4, 3, 5, 45))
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
    # 26.3 單軸旋轉是右手法則逆時針；x 軸的 (y, z) 和 z 軸的 (x, y) 都是 pa→pb 逆時針，
    # 但 y 軸是 z→x，也就是 (x, z) 的 pb→pa，所以直立水管的角度要反號（2026-12-18 直立管上的銅蓋、管座有缺口）
    if axis == 'y':
        rot = -rot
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


def face_corners(name, f, t):
    """一個面的 UV 原點 (u=0,v=0) 與 (1,1) 兩角的座標（照 skill 工法 H 的六面表）。"""
    x0, y0, z0 = f; x1, y1, z1 = t
    return {
        'north': ((x1, y1, z0), (x0, y0, z0)), 'south': ((x0, y1, z1), (x1, y0, z1)),
        'east': ((x1, y1, z1), (x1, y0, z0)), 'west': ((x0, y1, z0), (x0, y0, z1)),
        'up': ((x0, y1, z0), (x1, y1, z1)), 'down': ((x0, y0, z1), (x1, y0, z0)),
    }[name]


def plate_cells(e, axis, positive, cells, out, front):
    """面片切到各格：每一格一片零厚度元素，只有朝外那一面；UV 依世界位置對到面片貼圖（2S px），
    所以每一格接得剛好，貼圖上下左右照水管中心座標 (h 往右、u 往上)。透明的格不放。"""
    from PIL import Image
    c0, c1 = CROSS[axis]
    S = e['S']
    rear = {'east': 'west', 'west': 'east', 'up': 'down', 'down': 'up', 'south': 'north', 'north': 'south'}[front]
    sides = [(front, e['d'])] + ([(rear, e['back'])] if e.get('back') is not None else [])
    img = Image.open(f"{ROOT}/textures/block/labyrinth_pipe_face_{e['plate']}.png")
    k = 16 / (2 * S)                                  # 貼圖 px → UV 單位
    for (a, b) in cells:
        oa, ob = (a - 2) * 16, (b - 2) * 16
        pa0, pa1 = max(oa, -S), min(oa + 16, S)
        pb0, pb1 = max(ob, -S), min(ob + 16, S)
        if pa0 >= pa1 or pb0 >= pb1: continue
        def hu(pa, pb): return (pb, pa) if up_index(axis) == 0 else (pa, pb)
        # 這一格範圍內有沒有不透明的像素
        hs = sorted([hu(pa0, pb0)[0], hu(pa1, pb1)[0]]); us = sorted([hu(pa0, pb0)[1], hu(pa1, pb1)[1]])
        box = (int(hs[0] + S), int(S - us[1]), int(hs[1] + S), int(S - us[0]))
        if img.crop(box).getextrema()[3][1] == 0: continue
        for fn, dep in sides:
            dd = dep if positive else 16 - dep
            lo = {c0: pa0 - oa, c1: pb0 - ob, axis: dd}
            hi = {c0: pa1 - oa, c1: pb1 - ob, axis: dd}
            f = [lo[q] for q in 'xyz']; t = [hi[q] for q in 'xyz']
            p00, p11 = face_corners(fn, f, t)
            def uv(p):
                w = {q: p[i] + (oa if q == c0 else ob if q == c1 else 0) for i, q in enumerate('xyz')}
                h, u = hu(w[c0], w[c1])
                return (h + S) * k, (S - u) * k
            (u0, v0), (u1, v1) = uv(p00), uv(p11)
            out[(a, b)].append({'from': f, 'to': t, 'faces': {fn: {'uv': [round(u0, 4), round(v0, 4), round(u1, 4), round(v1, 4)],
                                                                 'texture': '#' + e['tex']}}})


FN = {'x': ('west', 'east'), 'y': ('down', 'up'), 'z': ('north', 'south')}   # 每個軸的 (小端, 大端) 面


def round_cells(e, axis, positive, cells, out, front, rear):
    """round16 的一層轉成元素：旋轉中心在水管中心；外圈面（圓環還有內圈面）依朝向選亮度，正面同一張單色平面，
    長邊兩側（藏在相鄰長條裡）不畫，圓盤朝圓心那端也不畫。"""
    c0, c1 = CROSS[axis]
    swap = up_index(axis) == 0                       # (h, u) → (pa, pb) 對調：轉向反過來
    dd0, dd1 = (e['d0'], e['d1']) if positive else (16 - e['d1'], 16 - e['d0'])
    for pc in e['round']:
        (a0, b0), (a1, b1) = pc['lo'], pc['hi']
        rot, (ridx, rs) = pc['rot'], pc['rim']
        if swap:
            a0, b0, a1, b1, rot, ridx = b0, a0, b1, a1, -rot, 1 - ridx
        if axis == 'y':
            rot = -rot                                # 26.3 的 y 軸是 z→x，(x, z) 平面的反方向
        lo = {c0: a0, c1: b0, axis: dd0}
        hi = {c0: a1, c1: b1, axis: dd1}
        # 交給轉好以後中心所在的那一格（四個象限都分得到），伸出那格超過 -16..32 才改用 cell_of
        ma, mb = (a0 + a1) / 2, (b0 + b1) / 2
        g = math.radians(rot if axis != 'y' else -rot)
        ca, cb = ma * math.cos(g) - mb * math.sin(g), ma * math.sin(g) + mb * math.cos(g)
        a, b = int(math.floor(ca / 16)) + 2, int(math.floor(cb / 16)) + 2
        if (a, b) not in cells or not (lo[c0] - (a - 2) * 16 >= -16 and hi[c0] - (a - 2) * 16 <= 32
                                         and lo[c1] - (b - 2) * 16 >= -16 and hi[c1] - (b - 2) * 16 <= 32):
            a, b = cell_of(lo, hi, cells, axis)
        off = {c0: (a - 2) * 16, c1: (b - 2) * 16, axis: 0}
        f = [lo[k] - off[k] for k in 'xyz']
        t = [hi[k] - off[k] for k in 'xyz']
        for v in f + t:
            assert abs(v - round(v)) < 1e-6 and -16 <= v <= 32, (f, t, e['d0'])
        f, t = [int(round(v)) for v in f], [int(round(v)) for v in t]
        faces = face_uvs('t', t[0] - f[0], t[1] - f[1], t[2] - f[2])
        rax = [c0, c1][ridx]
        rim, hub = FN[rax][1 if rs > 0 else 0], FN[rax][0 if rs > 0 else 1]
        keep = {rim: tone(pc['theta'], e['tex']), front: 'F'}
        if pc['kind'] == 'ring': keep[hub] = tone(pc['theta'] + 180, e['tex'])
        if e.get('back'): keep[rear] = 'Fd'
        el = {'from': f, 'to': t, 'faces': {}}
        for fn, tx in keep.items():
            fc = dict(faces[fn]); fc['texture'] = '#' + tx
            if tx in ('F', 'Fd'): fc['uv'] = [0, 0, 1, 1]      # 單色平面：取一個 texel（整張同色）
            el['faces'][fn] = fc
        if rot:
            el['rotation'] = {'angle': rot, 'axis': axis, 'origin': [-off[c] if c != axis else (dd0 + dd1) / 2 for c in 'xyz']}
        out[(a, b)].append(el)


def build(elements, axis, positive, cells):
    """把元素分到各格，回傳 {(a, b): [Minecraft 元素]}。"""
    c0, c1 = CROSS[axis]
    out = {c: [] for c in cells}
    FACES = {'x': ('east', 'west'), 'y': ('up', 'down'), 'z': ('south', 'north')}
    front, rear = FACES[axis] if positive else FACES[axis][::-1]
    for e in elements:
        if e.get('round'):
            round_cells(e, axis, positive, cells, out, front, rear)
            continue
        if e.get('plate'):
            plate_cells(e, axis, positive, cells, out, front)
            continue
        lo, hi, raxis, ang, origin = world_box(e, axis, positive)
        a, b = cell_of(lo, hi, cells, axis)
        off = {c0: (a - 2) * 16, c1: (b - 2) * 16, axis: 0}
        f = [lo[k] - off[k] for k in 'xyz']
        t = [hi[k] - off[k] for k in 'xyz']
        for v in f + t:
            assert abs(v - round(v)) < 1e-6 and -16 <= v <= 32, (f, t, e)
        f, t = [int(round(v)) for v in f], [int(round(v)) for v in t]
        el = {'from': f, 'to': t, 'faces': face_uvs(e['tex'], t[0] - f[0], t[1] - f[1], t[2] - f[2])}
        if e.get('no_axial'):
            # 正面由鏤空面片畫；背面要嘛藏著，要嘛（最底層）取單一暗色，彼此重疊時不閃
            el['faces'].pop(front, None)
            if e.get('keep_back'):
                el['faces'][rear] = {'uv': [4, 3, 4.5, 3.5], 'texture': '#d'}
            else:
                el['faces'].pop(rear, None)
        if e.get('open_ends'):
            # 貼著下一格水管的端面（d 0／16）不畫：彼此共平面又重疊會閃，也看不到
            if e['d0'] == 0: el['faces'].pop(rear, None)
            if e['d1'] == 16: el['faces'].pop(front, None)
        if e.get('bolt'):
            el['faces'].pop(rear, None)          # 底面埋在下一層裡，和同一顆的另一半共平面，不畫
            # 小凸點：上側面最亮、下側面最暗（光從上方）
            if 'up' in el['faces'] and axis != 'y': el['faces']['up']['texture'] = '#B'
            if 'down' in el['faces'] and axis != 'y': el['faces']['down']['texture'] = '#d'
        if e.get('strip'):
            # 穿過圓心的長條：沿長邊的兩個側面藏在別根長條裡面，拿掉（只留兩端，兩端就是 16 邊形的邊）
            ext = {k: t[i] - f[i] for i, k in enumerate('xyz')}
            short = c0 if ext[c0] < ext[c1] else c1
            for fn in FACES[short]:
                el['faces'].pop(fn, None)
        if raxis is not None and ang != 0:
            o = [origin[k] - off[k] for k in 'xyz']
            el['rotation'] = {'angle': ang, 'axis': raxis, 'origin': o}
        out[(a, b)].append(el)
    return out


# ---------------------------------------------------------------- 寫檔

def used_textures(els):
    """模型只列出元素用到的貼圖（加 particle）。"""
    keys = {f['texture'][1:] for el in els for f in el['faces'].values()}
    return dict({k: TEXS[k] for k in sorted(keys)}, particle=FIT)


def dump(path, obj):
    if isinstance(obj, dict) and 'elements' in obj:
        # 不開 AO：同一層重疊的單色正面大小不同，AO 依頂點內插會在角落算出不同亮度而閃（協調 session 2026-12-18）
        obj = dict(obj, ambientocclusion=False)
    with open(path, 'w', encoding='utf-8', newline='') as f:
        f.write((json.dumps(obj, indent=1) + '\n').replace('\n', '\r\n'))


def face_textures():
    """圓形零件正面、背面的單色平面（2026-12-18：只在側面畫圖）。整張 16x16 同一色，遠處 mipmap 也同一色，
    同一層互相重疊的正面顏色、法向、受光完全一樣，不會閃。正面取配件黃銅的固有色，背面暗一階。"""
    from PIL import Image
    T = f'{ROOT}/textures/block/'
    src = Image.open(T + 'labyrinth_pipe_fitting.png').convert('RGB')
    px = [src.getpixel((x, y)) for y in range(16) for x in range(16)]
    avg = tuple(round(sum(c[i] for c in px) / len(px)) for i in range(3))
    Image.new('RGB', (16, 16), avg).save(T + 'labyrinth_pipe_fitting_flat.png')
    Image.new('RGB', (16, 16), tuple(round(c * 0.7) for c in avg)).save(T + 'labyrinth_pipe_fitting_flat_dark.png')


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
    face_textures()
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
    # #180 的銅蓋、格柵、管座：佔的格子照原本的 blockstate（有模型的那些 part），放置邏輯不動
    for kind in ('cap', 'grate', 'flange'):
        bs_path = f'{ROOT}/blockstates/labyrinth_pipe_{kind}.json'
        with open(bs_path, encoding='utf-8') as f:
            old = json.load(f)['variants']
        for fn in os.listdir(md):
            if fn.startswith(kind + '_'): os.remove(f'{md}/{fn}')
        variants = {}
        for axis in 'xyz':
            for positive in (False, True):
                pos = str(positive).lower()
                cells = [(pt % 4, pt // 4) for pt in range(16)
                         if old[f'axis={axis},part={pt},positive={pos}']['model'] != empty]
                geo = split_long(fit_cap() if kind == 'cap' else fit_grate(axis) if kind == 'grate' else fit_flange())
                built = build(geo, axis, positive, cells)
                for part in range(16):
                    a, b = part % 4, part // 4
                    key = f'axis={axis},part={part},positive={pos}'
                    els = built.get((a, b))
                    # 有方塊、但沒有元素的格（圓的那一角由隔壁格的元素伸過來畫）用空模型
                    if not els:
                        variants[key] = {'model': empty}
                        continue
                    name = f'{kind}_{axis}{"p" if positive else "n"}_{part}'
                    dump(f'{md}/{name}.json', {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout',
                                               'textures': used_textures(els), 'elements': els})
                    variants[key] = {'model': f'mcslime:block/pipe_fitting/{name}'}
        dump(bs_path, {'variants': variants})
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
    consolidate()
    print('ok')


# ---------------------------------------------------------------- 一份模型 + blockstate 旋轉（使用者 2026-12-18「改成一份模型用旋轉」）
# 上面先照每個方向各算一份（方便確認幾何），這裡只留基準方向（朝北：axis=z、往 -z）那一份，
# 其他方向改成 blockstate 的 x/y 旋轉（同 dispenser：x 先轉、y 後轉，x=90 北→下，y=90 北→東），刪掉其他方向的模型檔。

def rot_vec(v, rx, ry):
    x, y, z = v
    for _ in range(rx // 90): x, y, z = x, z, -y          # x=90：北 (0,0,-1) → 下 (0,-1,0)
    for _ in range(ry // 90): x, y, z = -z, y, x          # y=90：北 (0,0,-1) → 東 (1,0,0)
    return (x, y, z)


ROTS = [(0, 0), (0, 90), (0, 180), (0, 270), (90, 0), (270, 0), (90, 90), (90, 180), (90, 270), (270, 90), (270, 180),
        (270, 270), (180, 0), (180, 90), (180, 180), (180, 270)]
AX = {'x': (1, 0, 0), 'y': (0, 1, 0), 'z': (0, 0, 1)}


def neg(v): return tuple(-c for c in v)


def cell_centre(axis, a, b):
    """4x4 裡第 (a, b) 格的中心，相對水管中心（格為單位，沿水管方向 0）。"""
    c0, c1 = CROSS[axis]
    w = {c0: a - 1.5, c1: b - 1.5, axis: 0.0}
    return tuple(w[q] for q in 'xyz')


def base_cell(axis_t, a, b, axis_b, rx, ry):
    """目標方向的第 (a, b) 格，是基準方向的哪一格（旋轉後落在這裡）。"""
    t = cell_centre(axis_t, a, b)
    for a2 in range(4):
        for b2 in range(4):
            r = rot_vec(cell_centre(axis_b, a2, b2), rx, ry)
            if all(abs(r[i] - t[i]) < 1e-6 for i in range(3)):
                return a2, b2
    raise ValueError((axis_t, a, b, rx, ry))


def pick_rot(ok):
    for rx, ry in ROTS:
        if ok(rx, ry): return rx, ry
    raise ValueError('no rotation')


def consolidate():
    md = f'{ROOT}/models/block/pipe_fitting'
    empty = 'mcslime:block/pipe_fitting/empty'
    up = (0, 1, 0)
    for kind in ('cap', 'grate', 'flange', 'support', 'burst'):
        bs = f'{ROOT}/blockstates/labyrinth_pipe_{kind}.json'
        with open(bs, encoding='utf-8') as f:
            old = json.load(f)['variants']
        variants, keep = {}, set()
        for key, v in old.items():
            kv = dict(x.split('=') for x in key.split(','))
            axis, part, positive = kv['axis'], int(kv['part']), kv['positive'] == 'true'
            if v['model'] == empty:
                variants[key] = v
                continue
            if kind == 'support':
                # 牆在 +h（positive）或 -h；h 是 x 軸水管的 z、z 軸水管的 x。基準：z 軸、牆在 -x
                h = 'z' if axis == 'x' else 'x'
                wall_t = AX[h] if positive else neg(AX[h])
                rx, ry = pick_rot(lambda rx, ry: rot_vec((-1, 0, 0), rx, ry) == wall_t and rot_vec(up, rx, ry) == up
                                  and rot_vec((0, 0, 1), rx, ry) in (AX[axis], neg(AX[axis])))
            else:
                front_t = AX[axis] if positive else neg(AX[axis])
                need_up = kind == 'burst' or axis != 'y'
                rx, ry = pick_rot(lambda rx, ry: rot_vec((0, 0, -1), rx, ry) == front_t
                                  and (not need_up or rot_vec(up, rx, ry) == up))
            a2, b2 = base_cell(axis, part % 4, part // 4, 'z', rx, ry)
            base_key = f'axis=z,part={a2 + 4 * b2},positive=' + ('false' if kind != 'support' else 'false')
            base_model = old[base_key]['model']
            if base_model == empty:
                raise ValueError(f'{kind} {key}: base cell {base_key} is empty')
            nv = {'model': base_model}
            if rx: nv['x'] = rx
            if ry: nv['y'] = ry
            variants[key] = nv
            keep.add(base_model.split('/')[-1])
        dump(bs, {'variants': variants})
        for fn in os.listdir(md):
            if fn.startswith(kind + '_') and fn[:-5] not in keep:
                os.remove(f'{md}/{fn}')
    # 觀察窗：基準是 z 軸；x 軸用 y 旋轉，若 +z 轉到 -x，first/last 對調
    bs = f'{ROOT}/blockstates/labyrinth_pipe_port.json'
    with open(bs, encoding='utf-8') as f:
        old = json.load(f)['variants']
    variants, keep = {}, set()
    corner_of = {}
    for corner in range(4):
        da, db = (0 if corner & 1 else 1), (0 if corner & 2 else 1)
        corner_of[(da + 1, db + 1)] = corner
    for key, v in old.items():
        kv = dict(x.split('=') for x in key.split(','))
        axis, corner, section = kv['axis'], int(kv['corner']), kv['section']
        if 'pipe_fitting/port_' not in v['model']:
            variants[key] = v
            continue
        if axis == 'z':
            variants[key] = v
            keep.add(v['model'].split('/')[-1])
            continue
        rx, ry = pick_rot(lambda rx, ry: rx == 0 and rot_vec((0, 0, 1), rx, ry) in (AX[axis], neg(AX[axis])))
        flip = rot_vec((0, 0, 1), rx, ry) == neg(AX[axis])
        da, db = (0 if corner & 1 else 1), (0 if corner & 2 else 1)
        a2, b2 = base_cell(axis, da + 1, db + 1, 'z', rx, ry)
        sec = {'first': 'last', 'last': 'first', 'mid': 'mid'}[section] if flip else section
        base = old[f'axis=z,corner={corner_of[(a2, b2)]},section={sec}']
        nv = {'model': base['model']}
        if ry: nv['y'] = ry
        variants[key] = nv
        keep.add(base['model'].split('/')[-1])
    dump(bs, {'variants': variants})
    for fn in os.listdir(md):
        if fn.startswith('port_') and fn[:-5] not in keep:
            os.remove(f'{md}/{fn}')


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
