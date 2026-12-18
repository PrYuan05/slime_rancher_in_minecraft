"""迷宮水閘的零件模型（labyrinth_water_gate：SR2 labyWater_gate01 上下兩片；labyrinth_water_disc：自創圓形水閘）。

(a) SR2 原模型 labyWater_gate01_upper／_lower（黃銅雕花）和 _upper_glass／_lower_glass（藍綠玻璃），
    sr2_resource 實測：整扇 19.7 x 27.9 m，厚 1.06 m。水道那兩扇的場景縮放 0.84，迷宮 1 m = 0.7 格，
    所以 1 m = 0.84 x 0.7 x 16 = 9.41 px：整扇約 186 x 262 px = 11.6 x 16.4 格，厚 10 px。
    做法：把每個 mesh 的三角形正投影到門面（x-y），在 2 px 一格的網格上取樣（4 px 時雕花線之間的空隙會被吃掉）（格子中心落在三角形裡就算），
    再把同一列相連的格子併成長方形，相鄰列一樣的長方形往下合併。
(b) 自創的圓形水閘（SR2 沒有）：直徑 15 格，外圈黃銅環、四道內環和十字輻，中間藍綠玻璃，同一套 4 px 網格。

輸出 models/part/labyrinth_water_gate_{upper,lower,upper_glass,lower_glass}.json 與 labyrinth_water_disc{,_glass}.json：
座標是真實像素的 1/8（原版 ModelManager 只收 -16..32），渲染器放大 8 倍。每個元素在 16 px（真實）格線上切開，
UV 照原版自動 UV（真實座標 mod 16），所以放大後一樣是 16 texel/格。門面中心在 x=0，底邊在 y=-15（縮放後），
背面貼著 z=0、往 -z 長出（和 SR2 一樣，前面朝 -z）。
用法：python -I docs/art_spec_v7/labyrinth/gen_water_gate.py [預覽圖.png]
"""
import json, math, os, struct, sys
import numpy as np
from scipy import ndimage

ROOT = 'src/main/resources/assets/mcslime/models/part'
MESH = os.path.join(os.path.dirname(__file__), '../../../../../../sr2_resource/Assets/Mesh')
if not os.path.isdir(MESH):
    MESH = os.path.join(os.path.dirname(__file__), '../../../sr2_resource/Assets/Mesh')
PX_PER_M = 0.84 * 0.7 * 16
CELL = 1            # 網格（真實 px）
SCALE = 8           # 零件模型座標 = 真實 px / SCALE
THICK = 10          # 黃銅厚度（真實 px），SR2 1.06 m
# 玻璃：每一片是一個 1 px 厚的元素（write_glass），只畫正面和背面，在黃銅厚度中間；輪廓用貼圖的 alpha 剪。
# 上下兩片疊在一起的地方不能同一平面（使用者：玻璃「很明顯重疊的閃爍」），所以上片在 6..7 px、下片在 3..4 px 深，
# 中間隔 2 px；圓盤 5..6 px
GLASS_Z = {'upper': (6, 7), 'lower': (3, 4), 'disc': (5, 6)}
TEX = 'mcslime:block/labyrinth_pipe_fitting'
SIDES_TEX = 'mcslime:block/labyrinth_gate_brass_sides'   # 長方形水閘的側面：拉絲沿長邊、深度有明暗（paint_gate_brass_sides.py）
TONES_TEX = 'mcslime:block/labyrinth_brass_tones'   # 64x64 色階圖（paint_brass_tones.py）：0 亮邊 1 亮面 2 固有色 3 暗面 4 凹處
HI, LIGHT, MID, DARK, DEEP = range(5)
# 光從正面看的左上來（使用者：「缺乏陰影變化」）。模型正面朝 -z，+x 在看的人左手邊，所以是 (+x, +y)；
# 倒放的那扇整個繞 z 轉 180 度，另外產生一份光從 (-x, -y) 來的 _flip 零件。
LIGHT_UP = (2 ** -0.5, 2 ** -0.5)


def tile(k, uv=None):
    """色階圖第 k 格裡的 UV：給 uv（0..16 的自動 UV）就縮成 1/4 放進格子；不給就取第 k+8 格（整格單色）正中一個 texel。"""
    if uv is None:
        tu, tv = ((k + 8) % 4) * 4, ((k + 8) // 4) * 4
        return [tu + 1.75, tv + 1.75, tu + 2.0, tv + 2.0]
    tu, tv = (k % 4) * 4, (k // 4) * 4
    return [round(tu + uv[0] / 4, 4), round(tv + uv[1] / 4, 4), round(tu + uv[2] / 4, 4), round(tv + uv[3] / 4, 4)]


def side_tone(n, L):
    d = n[0] * L[0] + n[1] * L[1]
    return HI if d >= 0.8 else LIGHT if d >= 0.3 else MID if d >= -0.3 else DARK


def nodes_world(g):
    def mat(n):
        if 'matrix' in n: return np.array(n['matrix']).reshape(4, 4).T
        t = n.get('translation', [0, 0, 0]); x, y, z, w = n.get('rotation', [0, 0, 0, 1]); s = n.get('scale', [1, 1, 1])
        R = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                      [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                      [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])
        M = np.eye(4); M[:3, :3] = R @ np.diag(s); M[:3, 3] = t; return M
    out = []
    def walk(i, P):
        n = g['nodes'][i]; W = P @ mat(n)
        if 'mesh' in n: out.append((n['mesh'], W))
        for c in n.get('children', []): walk(c, W)
    for r in g['scenes'][g.get('scene', 0)]['nodes']: walk(r, np.eye(4))
    return out


def triangles(path):
    b = open(path, 'rb').read(); l = struct.unpack('<I', b[12:16])[0]; g = json.loads(b[20:20 + l])
    b0 = 20 + l; bl = struct.unpack('<I', b[b0:b0 + 4])[0]; BIN = b[b0 + 8:b0 + 8 + bl]
    def acc(i):
        a = g['accessors'][i]; v = g['bufferViews'][a['bufferView']]
        n = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4}[a['type']]
        dt = {5126: np.float32, 5123: np.uint16, 5125: np.uint32, 5121: np.uint8}[a['componentType']]
        off = v.get('byteOffset', 0) + a.get('byteOffset', 0); st = v.get('byteStride', 0)
        if st and st != n * np.dtype(dt).itemsize:
            raw = np.frombuffer(BIN, np.uint8, count=st * a['count'], offset=off).reshape(a['count'], st)
            return raw[:, :n * np.dtype(dt).itemsize].copy().view(dt).reshape(a['count'], n)
        return np.frombuffer(BIN, dt, count=a['count'] * n, offset=off).reshape(a['count'], n)
    T = []
    for mi, W in nodes_world(g):
        for p in g['meshes'][mi]['primitives']:
            P = acc(p['attributes']['POSITION']).astype(float); P = (W @ np.c_[P, np.ones(len(P))].T).T[:, :3]
            I = acc(p['indices']).ravel().astype(int); T.append(P[I].reshape(-1, 3, 3))
    return np.vstack(T)


X0, Y0 = -9.6, -2.0                     # 整扇的左下角（m）
NX = int(math.ceil(19.75 * PX_PER_M / CELL)); NY = int(math.ceil(27.92 * PX_PER_M / CELL))


def raster(T):
    """格子中心落在任一個三角形（x-y 投影）裡就是 True；[row 由下往上][col]。"""
    m = np.zeros((NY, NX), bool)
    cx = X0 + (np.arange(NX) + 0.5) * CELL / PX_PER_M; cy = Y0 + (np.arange(NY) + 0.5) * CELL / PX_PER_M
    GX, GY = np.meshgrid(cx, cy)
    for t in T[:, :, :2]:
        (ax, ay), (bx, by), (qx, qy) = t
        d = (by - qy) * (ax - qx) + (qx - bx) * (ay - qy)
        if abs(d) < 1e-12: continue
        x0, x1 = t[:, 0].min(), t[:, 0].max(); y0, y1 = t[:, 1].min(), t[:, 1].max()
        i0 = max(0, int((x0 - X0) * PX_PER_M / CELL) - 1); i1 = min(NX, int((x1 - X0) * PX_PER_M / CELL) + 2)
        j0 = max(0, int((y0 - Y0) * PX_PER_M / CELL) - 1); j1 = min(NY, int((y1 - Y0) * PX_PER_M / CELL) + 2)
        if i0 >= i1 or j0 >= j1: continue
        X = GX[j0:j1, i0:i1]; Y = GY[j0:j1, i0:i1]
        l1 = ((by - qy) * (X - qx) + (qx - bx) * (Y - qy)) / d
        l2 = ((qy - ay) * (X - qx) + (ax - qx) * (Y - qy)) / d
        m[j0:j1, i0:i1] |= (l1 >= -1e-9) & (l2 >= -1e-9) & (1 - l1 - l2 >= -1e-9)
    return m


def disc_masks():
    """自創圓形水閘：直徑 15 格 = 240 px（60 格網格），外環、內環、十字輻；玻璃填在環之間。"""
    n = 60; c = (n - 1) / 2
    brass = np.zeros((n, n), bool); glass = np.zeros((n, n), bool)
    for j in range(n):
        for i in range(n):
            x, y = i - c, j - c; r = math.hypot(x, y); a = math.degrees(math.atan2(y, x)) % 90
            if r > 30: continue
            ring = r >= 27 or 19 <= r < 21 or 11 <= r < 13 or r < 4.5
            spoke = (abs(x) < 1.6 or abs(y) < 1.6) and r < 27
            # 環之間的雕花：每 22.5 度一道短弧肋（像 SR2 雕花帶的節奏）
            rib = 21 <= r < 27 and abs(((math.degrees(math.atan2(y, x)) + 11.25) % 22.5) - 11.25) * math.pi / 180 * r < 1.0
            scroll = 13 <= r < 19 and abs(((math.degrees(math.atan2(y, x))) % 45) - 22.5) * math.pi / 180 * r < 0.9
            if ring or spoke or rib or scroll: brass[j, i] = True
            elif r < 27: glass[j, i] = True
    return brass, glass


def rects(m):
    """把網格併成長方形 [(i0, j0, i1, j1)]（含 i0..i1-1、j0..j1-1）：先每列併段，再往上併一樣的段。"""
    open_, out = {}, []
    for j in range(m.shape[0] + 1):
        runs = set()
        if j < m.shape[0]:
            i = 0
            while i < m.shape[1]:
                if m[j, i]:
                    k = i
                    while k < m.shape[1] and m[j, k]: k += 1
                    runs.add((i, k)); i = k
                else: i += 1
        nxt = {}
        for r, j0 in open_.items():
            if r in runs: nxt[r] = j0
            else: out.append((r[0], j0, r[1], j))
        for r in runs:
            if r not in nxt: nxt[r] = j
        open_ = nxt
    return out


RIM = 4             # 黃銅邊緣斜條的寬（px）
RAISE = 2           # 斜條比裡面的填塊凸出（px）：側面看得到亮邊、暗邊
FACE_N = {'up': (0, 1), 'down': (0, -1), 'east': (1, 0), 'west': (-1, 0)}


def uv_span(a0, a1):
    s = a0 % 16
    if s + (a1 - a0) > 16: s = 16 - (a1 - a0)
    return s, s + (a1 - a0)


def side_uv(k, face, xa, xb, ya, yb, za, zb):
    """側面（sides=True）貼 SIDES_TEX 第 k 格（up/down）或第 4+k 格（east/west，轉置）：沿長邊 = 局部座標 mod 16，
    深度 = 真實 z + 16（每一面同一個 z 都取同一列／欄，前緣一律在第 4 列）。1 texel / 真實 px，64x64 圖 -> UV 除以 4。"""
    du, dv = (za + 16) / 4, (zb + 16) / 4
    if face in ('up', 'down'):
        tu, tv = k * 4, 0
        ux = uv_span(xa, xb)
        v0, v1 = (du, dv) if face == 'up' else (dv, du)                # down 的 v=0 在 z1
        return [round(tu + ux[0] / 4, 4), round(tv + v0, 4), round(tu + ux[1] / 4, 4), round(tv + v1, 4)]
    tu, tv = k * 4, 4
    vy = uv_span(-yb, -ya)
    u0, u1 = (dv, du) if face == 'east' else (du, dv)                  # east 的 u=0 在 z1
    return [round(tu + u0, 4), round(tv + vy[0] / 4, 4), round(tu + u1, 4), round(tv + vy[1] / 4, 4)]


def elements(boxes, tex, L=LIGHT_UP, sides=False):
    """真實 px 的盒子 -> 在 16 px 格線切開 -> 縮成 1/SCALE 的元素，UV 用真實座標的原版自動 UV。
    黃銅（tex 不是玻璃 'g'）放進色階圖的格子：
      - 斜條（盒子有轉角欄位）：正面、背面疊在同一平面，取單色（正面亮面，或第 9 欄指定的色階，背面固有色）；
        四個側面依轉過以後的法線和光的方向 L 取亮邊～暗面（帶拉絲紋）；
      - 填塊：正背面固有色、側面暗面（帶拉絲紋）。"""
    els = []
    for box in boxes:
        x0, y0, z0, x1, y1, z1 = box[:6]
        ang = box[6] if len(box) > 6 else 0.0
        org = box[7] if len(box) > 7 else (0, 0)
        cut = lambda a, b: list(zip(*(lambda c: (c[:-1], c[1:]))([a] + [g for g in range(int(a // 16) * 16 + 16, int(b), 16) if a < g < b] + [b])))
        for xa, xb in cut(x0, x1):
            for ya, yb in cut(y0, y1):
                for za, zb in cut(z0, z1):
                    ux = uv_span(xa, xb); uz = uv_span(za, zb); vy = uv_span(-yb, -ya)
                    uvs = {'north': [16 - ux[1], vy[0], 16 - ux[0], vy[1]], 'south': [ux[0], vy[0], ux[1], vy[1]],
                           'east': [16 - uz[1], vy[0], 16 - uz[0], vy[1]], 'west': [uz[0], vy[0], uz[1], vy[1]],
                           'up': [ux[0], uz[0], ux[1], uz[1]], 'down': [ux[0], 16 - uz[1], ux[1], 16 - uz[0]]}
                    f = [round(v / SCALE, 4) for v in (xa, ya, za)]; t = [round(v / SCALE, 4) for v in (xb, yb, zb)]
                    for i in range(3): assert -16 <= f[i] < t[i] <= 32, (f, t)
                    if tex == 'g':                                      # 玻璃：只有正面、背面
                        faces = {k: {'uv': [round(u, 4) for u in uvs[k]], 'texture': '#g'} for k in ('north', 'south')}
                    elif len(box) > 6:                                  # 斜條（含不轉的）
                        c, sn = math.cos(math.radians(ang)), math.sin(math.radians(ang))
                        faces = {'north': {'uv': tile(box[8] if len(box) > 8 else LIGHT), 'texture': '#b'},
                                 'south': {'uv': tile(MID), 'texture': '#b'}}
                        # 側面一律取單色：不轉的會和填塊的側面同一平面，同一條長邊切成幾段的會頭尾疊一點（skill G-2：
                        # 共平面重疊只能是同一張單色）；明暗靠每一面依朝向取的色階
                        for k, (nx, ny) in FACE_N.items():
                            tone = side_tone((nx * c - ny * sn, nx * sn + ny * c), L)
                            faces[k] = ({'uv': side_uv(tone, k, xa, xb, ya, yb, za, zb), 'texture': '#s'} if sides
                                        else {'uv': tile(tone), 'texture': '#b'})
                    else:                                               # 填塊：正面、背面都是平的單色
                        # 側面和不轉的斜條側面常在同一平面上重疊（填塊的邊和條的邊對齊），兩邊都取同一個朝向的單色
                        # （skill G-2：共平面重疊只能是同一張單色），不再是暗面拉絲
                        faces = {k: ({'uv': side_uv(side_tone(n, L), k, xa, xb, ya, yb, za, zb), 'texture': '#s'} if sides
                                     else {'uv': tile(side_tone(n, L)), 'texture': '#b'}) for k, n in FACE_N.items()}
                        faces['north'] = {'uv': tile(MID), 'texture': '#b'}
                        faces['south'] = {'uv': tile(MID), 'texture': '#b'}
                    e = {'from': f, 'to': t, 'faces': faces}
                    if ang:
                        e['rotation'] = {'angle': ang, 'axis': 'z', 'origin': [round(org[0] / SCALE, 4), round(org[1] / SCALE, 4), 0]}
                    els.append(e)
    return els


def disc_bars():
    """自創圓形水閘的黃銅（真實 px，圓心 0，半徑 120 = 7.5 格）：全部用斜放長條拼（使用者：多用斜的）。
    - 外環 108..120、中環 76..84、內環 44..52：各 16 段，每段是一條徑向寬 = 環寬、切向長 = 外緣 16 邊形邊長
      （取偶數 px 置中）的長條，繞圓心轉 22.5 度的倍數；相鄰兩段交錯凸出 1 px（前面不會疊在同一平面上閃）。
    - 八根輻條（0／45／90／135 度）從輪轂到外環，寬 12；輪轂是半徑 20 的 16 邊形（八條長條），比環再凸 1 px。
    - 環之間的肋：22.5 度起每 45 度一根（八根），寬 6，從內環到外環。
    回傳 [(x0, y0, z0, x1, y1, z1, angle)]。"""
    B = []
    def ring(ri, ro):
        half = int(math.ceil(ro * math.tan(math.radians(11.25))))
        for k in range(16):
            a = k * 22.5
            if a > 180: a -= 360
            B.append((ri, -half, -THICK - (1 if k % 2 else 0), ro, half, 0, a))
    ring(108, 120); ring(76, 84); ring(44, 52)
    for a in (0.0, 45.0, 90.0, -45.0):                                      # 輻條：穿過圓心的一整條
        B.append((-108, -6, -THICK + 1, 108, 6, 0, a))
    for a in (22.5, 67.5, 112.5, 157.5):                                    # 肋：內環到外環，兩邊各一段
        B.append((52, -3, -THICK + 1, 108, 3, 0, a)); B.append((-108, -3, -THICK + 1, -52, 3, 0, a))
    half = int(math.ceil(20 * math.tan(math.radians(11.25))))              # 輪轂 r 20
    for a in (0.0, 22.5, 45.0, -22.5):
        B.append((-20, -half, -THICK - 2, 20, half, 0, a)); B.append((-half, -20, -THICK - 2, half, 20, 0, a))
    return B


def gate_bars(mask, cx, y_base, L=LIGHT_UP):
    """長方形水閘一片的黃銅：點陣遮罩 -> 斜放長條（gate_vectorize.bars），回傳盒子（含轉角與轉軸）。
    盒子的 from/to 落在整數 px（UV 不會有半像素）；要放到精確的中心，改用轉軸位置來移：
    繞 o 轉 θ 後盒子中心 = o + R(c − o)，解 o = (I − R)⁻¹(t − R·c)，t 是要的中心、c 是取整後的盒子中心。"""
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))    # python -I 不會自己加腳本目錄
    import gate_vectorize
    out = []
    for bar in gate_vectorize.outline_bars(mask, RIM, with_normal=True):
        bx, by, L_, w, ang, nrm = bar
        x, y = bx * CELL - cx, by * CELL + y_base
        ang = (ang + 90) % 180 - 90                                    # -90..90
        if abs(ang) < 3: ang = 0.0                                     # 幾乎直的：當直的放（差一點點角度的兩個面會在長邊上交錯閃）
        elif abs(abs(ang) - 90) < 3: ang = 90.0
        k = max(1, math.ceil(L_ / 32))                                 # 每段 32 px 以內
        # 外緣（實心的另一邊）朝光：沿外緣加一條 1 px 亮邊，凸出 2 px；背光：1 px 暗邊，凸出 1 px（深度不同，疊到不閃）
        bead = None
        if nrm is not None:
            out_n = (-nrm[0], -nrm[1])
            d = out_n[0] * L[0] + out_n[1] * L[1]
            if d >= 0.5: bead = (HI, 2)
            elif d <= -0.5: bead = (DARK, 1)
        # 一根條切成 k 段時，段和段的交界取整數、剛好接上（以前每段各自取整會頭尾疊 1 px，側面加了拉絲以後那裡會閃）
        # 整根的長度和以前一樣（以前每段 ceil(L/k)、頭尾疊在一起，整根比 L 長一點，斜條轉角的外側才補得滿）
        Lt = L_ + math.ceil(L_ / k) - L_ / k
        cuts = [round(Lt * i / k) for i in range(k + 1)]
        th = math.radians(ang); R = np.array(((math.cos(th), -math.sin(th)), (math.sin(th), math.cos(th))))
        if not (abs(abs(ang) - 90) < 0.01 or abs(ang) < 0.01):          # 斜的：整根條同一個局部座標、同一個轉軸
            X0 = round(x - cuts[-1] / 2); Y0 = round(y - w / 2)
            c = np.array((X0 + cuts[-1] / 2, Y0 + w / 2))
            o = np.linalg.solve(np.eye(2) - R, np.array((x, y)) - R @ c)
            o = (float(o[0]), float(o[1]))
        for i in range(k):
            if abs(abs(ang) - 90) < 0.01 or abs(ang) < 0.01:           # 直或橫：不轉，取整數位置
                if abs(ang) > 45:
                    bw = w; x0 = round(x - w / 2)
                    y0 = round(y - Lt / 2) + cuts[i]; bh = cuts[i + 1] - cuts[i]
                else:
                    bh = w; y0 = round(y - w / 2)
                    x0 = round(x - Lt / 2) + cuts[i]; bw = cuts[i + 1] - cuts[i]
                out.append((x0, y0, -THICK - RAISE, x0 + bw, y0 + bh, 0, 0.0, (0, 0)))
                if bead:                                                # 外緣在 -nrm 那邊
                    on = (-nrm[0], -nrm[1])
                    if abs(on[0]) > abs(on[1]):
                        bx0 = x0 + bw - 1 if on[0] > 0 else x0
                        out.append((bx0, y0, -THICK - RAISE - bead[1], bx0 + 1, y0 + bh, -THICK - RAISE, 0.0, (0, 0), bead[0]))
                    else:
                        by0 = y0 + bh - 1 if on[1] > 0 else y0
                        out.append((x0, by0, -THICK - RAISE - bead[1], x0 + bw, by0 + 1, -THICK - RAISE, 0.0, (0, 0), bead[0]))
                continue
            x0, x1 = X0 + cuts[i], X0 + cuts[i + 1]
            out.append((x0, Y0, -THICK - RAISE, x1, Y0 + w, 0, round(ang, 3), o))
            if bead:                                                    # 本地 +y 轉完是 (-sin, cos)
                up = (-math.sin(th), math.cos(th))
                on = (-nrm[0], -nrm[1])
                by0 = Y0 + w - 1 if on[0] * up[0] + on[1] * up[1] > 0 else Y0
                out.append((x0, by0, -THICK - RAISE - bead[1], x1, by0 + 1, -THICK - RAISE, round(ang, 3), o, bead[0]))
    return out


def gate_fill(mask, cx, y_base):
    """黃銅裡面：遮罩縮 2 px 的方格（不轉）。邊緣的階梯藏在 RIM 寬的斜邊條後面；斜邊條凸出 1 px，像一圈壓邊。"""
    import gate_vectorize
    inner = ndimage.binary_erosion(gate_vectorize.small_holes_filled(mask), iterations=2)
    return [(i0 * CELL - cx, j0 * CELL + y_base, -THICK, i1 * CELL - cx, j1 * CELL + y_base, 0) for i0, j0, i1, j1 in rects(inner)]


def collar_bars():
    """圓形水閘外面不轉的黃銅框（真實 px）：半徑 112..146 的 16 邊形，16 條徑向長條各轉 22.5 度的倍數。
    蓋住牆上開圓洞時方塊一格一格的階梯邊，前面凸出牆面 2 px，後面伸進牆裡；再加 16 顆凸出 2 px 的螺栓。
    z 是相對圓盤背面（牆面前方 16 px 是牆面）。"""
    B = []
    half = int(math.ceil(146 * math.tan(math.radians(11.25))))
    for k in range(16):
        a = k * 22.5
        a = a - 360 if a > 180 else a
        B.append((112, -half, -18, 146, half, -6, a))
        B.append((126, -3, -20, 132, 3, -18, a + 11.25))          # 螺栓：在兩段接縫中間
    return B


FLAT_NAMES = ('hi', 'light', 'mid', 'dark', 'deep')
FLAT_TEX = {n: f'mcslime:block/labyrinth_brass_flat_{n}' for n in FLAT_NAMES}


def hidden_side_faces(els):
    """側面整面都貼著別的元素的實心（往法線方向 0.05 px 處都在別的元素裡面）就看不到：回傳 (元素編號, 面) 的集合。
    切 16 px 格線的接縫、條和裡面的填塊貼在一起的面都是這種；刪掉以後同一平面的側面就不會互相重疊（拉絲貼圖會閃）。"""
    F = np.array([e['from'] for e in els], float) * SCALE; T = np.array([e['to'] for e in els], float) * SCALE
    A = np.array([math.radians(e['rotation']['angle']) if 'rotation' in e else 0.0 for e in els])
    O = np.array([e['rotation']['origin'][:2] if 'rotation' in e else (0, 0) for e in els], float) * SCALE
    def world(i, p):
        c, s_ = math.cos(A[i]), math.sin(A[i])
        return np.stack([c * (p[..., 0] - O[i, 0]) - s_ * (p[..., 1] - O[i, 1]) + O[i, 0],
                         s_ * (p[..., 0] - O[i, 0]) + c * (p[..., 1] - O[i, 1]) + O[i, 1], p[..., 2]], -1)
    corners = np.array([[[F[i, 0], F[i, 1]], [T[i, 0], F[i, 1]], [T[i, 0], T[i, 1]], [F[i, 0], T[i, 1]]] for i in range(len(els))])
    wc = np.array([world(i, np.concatenate([corners[i], np.zeros((4, 1))], 1)) for i in range(len(els))])[..., :2]
    lo, hi = wc.min(1), wc.max(1)                                      # 每個元素在 x-y 的外框
    out = set()
    for i, e in enumerate(els):
        for k in e['faces']:
            if k not in FACE_N: continue
            ax, side = (1, 1) if k == 'up' else (1, 0) if k == 'down' else (0, 1) if k == 'east' else (0, 0)
            o = 1 - ax
            a = np.linspace(F[i, o] + 0.15, T[i, o] - 0.15, max(2, int((T[i, o] - F[i, o]) * 2) + 1))
            z = np.linspace(F[i, 2] + 0.15, T[i, 2] - 0.15, max(2, int((T[i, 2] - F[i, 2]) * 2) + 1))
            g = np.zeros((len(a), len(z), 3)); g[..., o] = a[:, None]; g[..., 2] = z[None, :]
            g[..., ax] = (T if side else F)[i, ax] + (0.05 if side else -0.05)
            P = world(i, g.reshape(-1, 3))
            cand = [j for j in np.nonzero((hi[:, 0] >= P[:, 0].min() - 0.1) & (lo[:, 0] <= P[:, 0].max() + 0.1)
                                          & (hi[:, 1] >= P[:, 1].min() - 0.1) & (lo[:, 1] <= P[:, 1].max() + 0.1))[0] if j != i]
            def in_el(j, Q):
                c, s_ = math.cos(-A[j]), math.sin(-A[j])
                lx = c * (Q[:, 0] - O[j, 0]) - s_ * (Q[:, 1] - O[j, 1]) + O[j, 0]
                ly = s_ * (Q[:, 0] - O[j, 0]) + c * (Q[:, 1] - O[j, 1]) + O[j, 1]
                return ((lx > F[j, 0] + 1e-4) & (lx < T[j, 0] - 1e-4) & (ly > F[j, 1] + 1e-4) & (ly < T[j, 1] - 1e-4)
                        & (Q[:, 2] > F[j, 2] + 1e-4) & (Q[:, 2] < T[j, 2] - 1e-4))
            inside = np.zeros(len(P), bool)
            for j in cand:
                inside |= in_el(j, P)
                if inside.all(): break
            if inside.all(): out.add((i, k)); continue
            # 整面落在另一個元素同方向、同一平面的側面裡（例：1 px 寬的填塊邊貼著斜條的邊）：留大的那面就好
            nrm = world(i, g[:1, :1].reshape(-1, 3) + np.eye(3)[ax] * (1 if side else -1))[0] - world(i, g[:1, :1].reshape(-1, 3))[0]
            back = P - 0.1 * nrm
            for j in cand:
                if in_el(j, back).all() and not in_el(j, P).any():
                    loc = np.array([math.cos(-A[j]) * nrm[0] - math.sin(-A[j]) * nrm[1], math.sin(-A[j]) * nrm[0] + math.cos(-A[j]) * nrm[1]])
                    kj = ('east' if loc[0] > 0 else 'west') if abs(loc[0]) > abs(loc[1]) else ('up' if loc[1] > 0 else 'down')
                    if kj in els[j]['faces'] and (j, kj) not in out:
                        out.add((i, k)); break
    return out


def write_boxes(name, boxes, tex, L=LIGHT_UP, sides=False):
    """黃銅的每一面都是單色（tile(k) 不給 uv）：改用整張單色的貼圖 #f_<色階>（skill G-2 1-2 的 A 做法）。
    寫兩種：<name>.json 一個模型帶五張貼圖（物品模型和 CoplanarFacesTest 用）；渲染器一次只能配一張貼圖，
    所以再依色階拆成 <name>__<色階>.json 五個（同樣的元素，只留那個色階的面）。"""
    els = elements(boxes, tex, L, sides)
    if sides:                                                          # 看不到的側面刪掉（也少畫很多面）
        for i, k in hidden_side_faces(els): del els[i]['faces'][k]
        els = [e for e in els if e['faces']]
    flat = {tuple(tile(k)): k for k in range(5)}
    for e in els:
        for f in e['faces'].values():
            if f['texture'] == '#s': continue                          # 側面：拉絲貼圖，不是單色
            k = flat[tuple(f['uv'])]                                   # 沒有不是單色的面
            f['texture'], f['uv'] = '#f_' + FLAT_NAMES[k], [0, 0, 16, 16]
    texs = {'particle': FLAT_TEX['mid'], **{'f_' + n: FLAT_TEX[n] for n in FLAT_NAMES}, **({'s': SIDES_TEX} if sides else {})}
    json.dump({'ambientocclusion': False, 'textures': texs, 'elements': els}, open(f'{ROOT}/{name}.json', 'w'), separators=(',', ':'))
    for n in FLAT_NAMES:
        part = []
        for e in els:
            fs = {k: v for k, v in e['faces'].items() if v['texture'] == '#f_' + n}
            if fs: part.append({**e, 'faces': fs})
        json.dump({'ambientocclusion': False, 'textures': {'particle': FLAT_TEX[n], 'f_' + n: FLAT_TEX[n]}, 'elements': part},
                  open(f'{ROOT}/{name}__{n}.json', 'w'), separators=(',', ':'))
    if sides:                                                          # 渲染器一次一張貼圖：側面另外一個零件
        part = []
        for e in els:
            fs = {k: v for k, v in e['faces'].items() if v['texture'] == '#s'}
            if fs: part.append({**e, 'faces': fs})
        json.dump({'ambientocclusion': False, 'textures': {'particle': SIDES_TEX, 's': SIDES_TEX}, 'elements': part},
                  open(f'{ROOT}/{name}__sides.json', 'w'), separators=(',', ':'))
    return len(els)


def write(name, m, z0, z1, tex, cx, y_base, cell=None):
    cell = cell or CELL
    boxes = [(i0 * cell - cx, j0 * cell + y_base, z0, i1 * cell - cx, j1 * cell + y_base, z1) for i0, j0, i1, j1 in rects(m)]
    els = elements(boxes, tex)
    json.dump({'ambientocclusion': False, 'render_type': 'minecraft:translucent',
               'textures': {'particle': TEX + '_light', 't': TEX, 'l': TEX + '_light', 'd': TEX + '_dark', 'g': 'minecraft:block/white_stained_glass'},
               'elements': els}, open(f'{ROOT}/{name}.json', 'w'), separators=(',', ':'))
    return len(els)


GLASS_TEX_DIR = 'src/main/resources/assets/mcslime/textures/misc'


def glass_texture(mask):
    """一整片連接玻璃（像原版玻璃開了 connected textures）：只有最外圈有 1 px 亮框、框內側 1 px 淡一點，
    裡面沒有一格一格的接縫；反光斜紋（往右上 45 度）跨整片連續。灰白色，顏色由渲染器染成青綠（GLASS_ARGB）。
    圓弧的輪廓用 alpha 剪（框外 alpha 0），不用幾何。mask[j, i]：j 往上；回傳的圖第 0 列是最上面、第 0 欄是 +x
    那一側（從正面看的左邊，模型的北面 UV 從 +x 開始）。"""
    from PIL import Image
    h, w = mask.shape
    W = 1 << max(4, (w - 1).bit_length()); H = 1 << max(4, (h - 1).bit_length())
    m = mask[::-1, ::-1]                                               # 上下、左右翻成貼圖的方向
    inner = ndimage.binary_erosion(m, iterations=1)
    inner2 = ndimage.binary_erosion(m, iterations=2)
    rgba = np.zeros((H, W, 4), np.uint8)
    rgba[:h, :w][m] = (204, 218, 220, 140)                             # 玻璃本體
    rgba[:h, :w][m & ~inner] = (238, 246, 244, 215)                    # 外框
    rgba[:h, :w][inner & ~inner2] = (196, 210, 212, 175)               # 框內側一圈暗一點（玻璃的厚度）
    # 反光斜紋：一組是 2 px 寬的亮紋＋隔 2 px 的 1 px 細紋，每 41 px 一組，再錯開一組淡的
    yy, xx = np.mgrid[0:h, 0:w]
    d = (xx + yy) % 41
    streak = (d < 2) | (d == 4)
    faint = ((xx + yy + 20) % 41) == 0
    rgba[:h, :w][inner2 & streak] = (250, 255, 253, 215)
    rgba[:h, :w][inner2 & faint & ~streak] = (234, 244, 243, 182)
    return Image.fromarray(rgba, 'RGBA'), W, H


def write_glass(name, mask, z0, z1, cx, y_base, tex_name):
    """一片玻璃 = 一個元素（使用者：「直接改成一整面是同一個元素然後給它擺好完整的連接玻璃」）。
    元素是玻璃的外框長方形，只畫正面和背面；貼圖每 px 一個 texel（縮成 1/SCALE 的零件，渲染器放大 8 倍後是每格 16 texel）。"""
    js, is_ = np.nonzero(mask)
    i0, i1, j0, j1 = is_.min(), is_.max() + 1, js.min(), js.max() + 1
    img, W, H = glass_texture(mask[j0:j1, i0:i1])
    img.save(f'{GLASS_TEX_DIR}/{tex_name}.png')
    w, h = i1 - i0, j1 - j0
    u1, v1 = w * 16 / W, h * 16 / H
    f = [round((i0 - cx) / SCALE, 4), round((j0 + y_base) / SCALE, 4), round(z0 / SCALE, 4)]
    t = [round((i1 - cx) / SCALE, 4), round((j1 + y_base) / SCALE, 4), round(z1 / SCALE, 4)]
    faces = {'north': {'uv': [0, 0, u1, v1], 'texture': '#g'},          # 北面（正面）：u 從 +x 開始
             'south': {'uv': [u1, 0, 0, v1], 'texture': '#g'}}          # 南面（背面）：同一個 texel 對到同一點
    g = f'mcslime:misc/{tex_name}'
    json.dump({'ambientocclusion': False, 'render_type': 'minecraft:translucent', 'textures': {'particle': g, 'g': g},
               'elements': [{'from': f, 'to': t, 'faces': faces}]}, open(f'{ROOT}/{name}.json', 'w'), separators=(',', ':'))
    print(name, 'one element', f, t, 'texture', tex_name, W, 'x', H, 'used', w, 'x', h)
    return 1


def assets(n):
    """方塊狀態（錨點方塊本身不畫：空模型只有粒子貼圖）與物品模型（上下兩片／圓盤本身，縮小顯示）。"""
    A = 'src/main/resources/assets/mcslime'
    json.dump({'textures': {'particle': TEX + '_light'}}, open(f'{A}/models/block/labyrinth_water_gate.json', 'w'), indent=1)
    disp = {'gui': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [0.45, 0.45, 0.45]},
            'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [0.25, 0.25, 0.25]},
            'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [0.5, 0.5, 0.5]},
            'thirdperson_righthand': {'rotation': [0, 180, 0], 'translation': [0, 2, 0], 'scale': [0.2, 0.2, 0.2]},
            'firstperson_righthand': {'rotation': [0, 180, 0], 'translation': [0, 2, 0], 'scale': [0.25, 0.25, 0.25]}}
    for name, parts in (('labyrinth_water_gate', ['labyrinth_water_gate_upper', 'labyrinth_water_gate_lower']),
                        ('labyrinth_water_disc', ['labyrinth_water_disc'])):
        v = {f'facing={f},flip={fl}': {'model': 'mcslime:block/labyrinth_water_gate'}
             for f in ('north', 'south', 'east', 'west') for fl in ('false', 'true')}
        json.dump({'variants': v}, open(f'{A}/blockstates/{name}.json', 'w'), indent=1)
        models = []
        for part in parts:
            json.dump({'parent': f'mcslime:part/{part}', 'display': disp}, open(f'{A}/models/item/{part}.json', 'w'), indent=1)
            models.append({'type': 'minecraft:model', 'model': f'mcslime:item/{part}'})
        item = models[0] if len(models) == 1 else {'type': 'minecraft:composite', 'models': models}
        json.dump({'model': item}, open(f'{A}/items/{name}.json', 'w'), indent=2)


def main():
    os.makedirs(ROOT, exist_ok=True)
    m = {k: raster(triangles(f'{MESH}/labyWater_gate01_{k}.glb')) for k in ('upper', 'lower', 'upper_glass', 'lower_glass')}
    cx = NX * CELL // 2; yb = -120                                                # 門面中心 x=0；底邊 y=-120 px（縮放後 -15：斜條的端頭會稍微超出外框）
    n = {}
    for k in ('upper', 'lower'):
        n[k] = write_boxes(f'labyrinth_water_gate_{k}', gate_bars(m[k], cx, yb) + gate_fill(m[k], cx, yb), 'b', sides=True)
        # 倒放那扇：整扇繞 z 轉 180 度，光的方向在模型裡也跟著反過來
        Lf = (-LIGHT_UP[0], -LIGHT_UP[1])
        n[k + '_flip'] = write_boxes(f'labyrinth_water_gate_{k}_flip', gate_bars(m[k], cx, yb, Lf) + gate_fill(m[k], cx, yb), 'b', Lf, sides=True)
    # 玻璃填滿整片（含黃銅底下）：玻璃的階梯邊緣都藏在黃銅後面
    for k in ('upper', 'lower'):
        n[k + '_glass'] = write_glass(f'labyrinth_water_gate_{k}_glass', ndimage.binary_erosion(m[k] | m[k + '_glass'], iterations=2),
                                      -GLASS_Z[k][1], -GLASS_Z[k][0], cx, yb, f'labyrinth_water_gate_glass_{k}')
    n['disc'] = write_boxes('labyrinth_water_disc', disc_bars(), 'b')
    n['disc_collar'] = write_boxes('labyrinth_water_disc_collar', collar_bars(), 'b')
    gm = np.array([[math.hypot(i - 27.5, j - 27.5) <= 28 for i in range(56)] for j in range(56)])   # 玻璃 r 112，邊緣藏在外環後面
    n['disc_glass'] = write('labyrinth_water_disc_glass', gm, -GLASS_Z['disc'][1], -GLASS_Z['disc'][0], 'g', 112, -112, 4)
    assets(n)
    print('grid', NX, 'x', NY, 'cells of', CELL, 'px =', NX * CELL / 16, 'x', NY * CELL / 16, 'blocks; elements', n)
    if len(sys.argv) > 1:
        from PIL import Image
        S = 4                                                               # 預覽：每 px 4 x 4 取樣，看斜條拼出來的樣子
        cx = NX * CELL // 2
        yy, xx = np.mgrid[NY * S - 1:-1:-1, 0:NX * S]
        X = (xx + 0.5) / S - cx; Y = (yy + 0.5) / S - 120
        img = np.zeros(X.shape + (3,), np.uint8) + 30
        for k, col in (('upper', (60, 140, 140)), ('lower', (50, 120, 130))):
            g = np.repeat(np.repeat(ndimage.binary_erosion(m[k] | m[k + '_glass'], iterations=2), S, 0), S, 1)[::-1]
            img[g] = col
        for k, col in (('upper', (220, 170, 90)), ('lower', (190, 130, 70))):
            for (x0, y0, z0, x1, y1, z1) in gate_fill(m[k], cx, -120):
                img[(X >= x0) & (X <= x1) & (Y >= y0) & (Y <= y1)] = tuple(int(v * 0.9) for v in col)
            for (x0, y0, z0, x1, y1, z1, a, o, *_) in gate_bars(m[k], cx, -120):
                c, s_ = math.cos(math.radians(-a)), math.sin(math.radians(-a))
                u = (X - o[0]) * c - (Y - o[1]) * s_ + o[0]; v = (X - o[0]) * s_ + (Y - o[1]) * c + o[1]
                img[(u >= x0) & (u <= x1) & (v >= y0) & (v <= y1)] = col
        Image.fromarray(img).save(sys.argv[1])
        R = 128; d = np.zeros((2 * R, 2 * R, 3), np.uint8) + 30
        yy, xx = np.mgrid[R - 0.5:-R - 0.5:-1, -R + 0.5:R + 0.5]
        d[np.hypot(xx, yy) <= 112] = (60, 140, 140)
        for (x0, y0, z0, x1, y1, z1, a) in disc_bars():
            c, s_ = math.cos(math.radians(-a)), math.sin(math.radians(-a))
            u = xx * c - yy * s_; v = xx * s_ + yy * c
            d[(u >= x0) & (u <= x1) & (v >= y0) & (v <= y1)] = (220, 170, 90) if z0 <= -THICK else (180, 135, 70)
        Image.fromarray(d).resize((512, 512), Image.NEAREST).save(sys.argv[1].replace('.png', '_disc.png'))


if __name__ == '__main__':
    main()
