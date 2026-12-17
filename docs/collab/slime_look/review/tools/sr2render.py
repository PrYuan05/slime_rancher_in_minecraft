# SR2 glb 讀檔 + 簡易 z-buffer 渲染（透視：和 trait_look 截圖同一台相機；正交：附 16 texel/格的格線）
import json, struct, os
import numpy as np

MESH = os.environ.get('SR2_MESH', r'C:/Users/hoeyl/Documents/Minecraft Modding/slime_rancher_in_minecraft/sr2_resource/Assets/Mesh')


def _node_mats(g):
    def mat(n):
        if 'matrix' in n:
            return np.array(n['matrix']).reshape(4, 4).T
        t = n.get('translation', [0, 0, 0]); r = n.get('rotation', [0, 0, 0, 1]); s = n.get('scale', [1, 1, 1])
        x, y, z, w = r
        R = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                      [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                      [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])
        M = np.eye(4); M[:3, :3] = R @ np.diag(s); M[:3, 3] = t
        return M
    out = []
    def walk(i, P):
        n = g['nodes'][i]; W = P @ mat(n)
        if 'mesh' in n:
            out.append((n.get('name'), n['mesh'], W))
        for c in n.get('children', []):
            walk(c, W)
    for r in g['scenes'][g.get('scene', 0)]['nodes']:
        walk(r, np.eye(4))
    return out


_cache = {}


def load(fname):
    """回傳 (N,3,3) 三角形（SR2 座標，臉朝 +z，身體 y 0..1）。"""
    if fname in _cache:
        return _cache[fname]
    b = open(os.path.join(MESH, fname), 'rb').read()
    l = struct.unpack('<I', b[12:16])[0]; g = json.loads(b[20:20 + l])
    b0 = 20 + l; bl = struct.unpack('<I', b[b0:b0 + 4])[0]; BIN = b[b0 + 8:b0 + 8 + bl]

    def acc(i):
        a = g['accessors'][i]; v = g['bufferViews'][a['bufferView']]
        n = {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4}[a['type']]
        dt = {5126: np.float32, 5123: np.uint16, 5125: np.uint32, 5121: np.uint8}[a['componentType']]
        off = v.get('byteOffset', 0) + a.get('byteOffset', 0); st = v.get('byteStride', 0)
        isz = n * np.dtype(dt).itemsize
        if st and st != isz:
            raw = np.frombuffer(BIN, np.uint8, count=st * a['count'], offset=off).reshape(a['count'], st)
            return raw[:, :isz].copy().view(dt).reshape(a['count'], n)
        return np.frombuffer(BIN, dt, count=a['count'] * n, offset=off).reshape(a['count'], n)
    tris = []
    for name, mi, Wm in _node_mats(g):
        for p in g['meshes'][mi]['primitives']:
            P = acc(p['attributes']['POSITION']).astype(float)
            P = (Wm @ np.c_[P, np.ones(len(P))].T).T[:, :3]
            I = acc(p['indices']).ravel().astype(int) if 'indices' in p else np.arange(len(P))
            tris.append(P[I].reshape(-1, 3, 3))
    T = np.vstack(tris)
    _cache[fname] = T
    return T


def xform(T, M):
    P = T.reshape(-1, 3)
    P = (M @ np.c_[P, np.ones(len(P))].T).T[:, :3]
    return P.reshape(-1, 3, 3)


def trs(t=(0, 0, 0), ry=0.0, rx=0.0, rz=0.0, s=1.0, q=None):
    """平移＋旋轉（度）＋等比縮放；q＝四元數 (x,y,z,w) 時用它取代 rx/ry/rz。"""
    M = np.eye(4)
    if q is not None:
        x, y, z, w = q
        R = np.array([[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
                      [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
                      [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]])
    else:
        a, b, c = np.radians([rx, ry, rz])
        Rx = np.array([[1, 0, 0], [0, np.cos(a), -np.sin(a)], [0, np.sin(a), np.cos(a)]])
        Ry = np.array([[np.cos(b), 0, np.sin(b)], [0, 1, 0], [-np.sin(b), 0, np.cos(b)]])
        Rz = np.array([[np.cos(c), -np.sin(c), 0], [np.sin(c), np.cos(c), 0], [0, 0, 1]])
        R = Rz @ Ry @ Rx
    M[:3, :3] = R * s; M[:3, 3] = t
    return M


# ---------------- 相機 ----------------
def mc_camera(pos_feet, yaw, pitch, fov_v, W, H, eye=1.62):
    """Minecraft 相機：yaw 0 看 +z、90 看 -x；pitch 正＝往下看。回傳把世界點投到螢幕的函式。"""
    e = np.array([pos_feet[0], pos_feet[1] + eye, pos_feet[2]], float)
    yr, pr = np.radians(yaw), np.radians(pitch)
    f = np.array([-np.sin(yr) * np.cos(pr), -np.sin(pr), np.cos(yr) * np.cos(pr)])
    r = np.cross(f, [0, 1, 0]); r /= np.linalg.norm(r)
    u = np.cross(r, f)
    fy = (H / 2) / np.tan(np.radians(fov_v) / 2)

    def proj(P):
        d = P - e
        z = d @ f; x = d @ r; y = d @ u
        sx = W / 2 + fy * x / z; sy = H / 2 - fy * y / z
        return np.stack([sx, sy, z], -1)
    proj.e = e; proj.f = f; proj.fy = fy
    return proj


def ortho_camera(view, ppu, W, H, center=(0, 0.5, 0)):
    """正交：view= front(看臉, 從 +z) / side(從 +x) / back / top。ppu＝每 SR2 單位幾像素。"""
    c = np.array(center, float)
    if view == 'front':
        r, u, f = np.array([1, 0, 0]), np.array([0, 1, 0]), np.array([0, 0, -1])
    elif view == 'back':
        r, u, f = np.array([-1, 0, 0]), np.array([0, 1, 0]), np.array([0, 0, 1])
    elif view == 'side':   # 從 +x 看（和 trait_look 側面同一邊），臉朝左
        r, u, f = np.array([0, 0, -1]), np.array([0, 1, 0]), np.array([-1, 0, 0])
    elif view == 'top':    # 從上往下看，臉朝下方
        r, u, f = np.array([1, 0, 0]), np.array([0, 0, -1]), np.array([0, -1, 0])
    else:
        raise ValueError(view)

    def proj(P):
        d = P - c
        return np.stack([W / 2 + ppu * (d @ r), H / 2 - ppu * (d @ u), 10 + d @ f], -1)
    proj.r, proj.u = r, u
    return proj


# ---------------- 光柵化 ----------------
def raster(parts, proj, W, H, light=(0.35, 0.8, 0.5)):
    """parts: list of (tris_world, rgb)。回傳 color(H,W,3) float、id(H,W) int(-1＝空)、depth。"""
    img = np.zeros((H, W, 3)); ids = np.full((H, W), -1, int); zb = np.full((H, W), np.inf)
    L = np.array(light, float); L /= np.linalg.norm(L)
    for pid, (T, rgb) in enumerate(parts):
        S = proj(T.reshape(-1, 3)).reshape(-1, 3, 3)
        n = np.cross(T[:, 1] - T[:, 0], T[:, 2] - T[:, 0])
        n /= np.linalg.norm(n, axis=1)[:, None] + 1e-12
        shade = 0.45 + 0.55 * np.abs(n @ L)   # 雙面（翅膀、薄片）
        for t, sh in zip(S, shade):
            if np.any(t[:, 2] <= 0.05):
                continue
            x0 = max(int(np.floor(t[:, 0].min())), 0); x1 = min(int(np.ceil(t[:, 0].max())), W - 1)
            y0 = max(int(np.floor(t[:, 1].min())), 0); y1 = min(int(np.ceil(t[:, 1].max())), H - 1)
            if x1 < x0 or y1 < y0:
                continue
            xs, ys = np.meshgrid(np.arange(x0, x1 + 1) + .5, np.arange(y0, y1 + 1) + .5)
            a, b, c = t[:, :2]
            d = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])
            if abs(d) < 1e-12:
                continue
            w1 = ((b[1] - c[1]) * (xs - c[0]) + (c[0] - b[0]) * (ys - c[1])) / d
            w2 = ((c[1] - a[1]) * (xs - c[0]) + (a[0] - c[0]) * (ys - c[1])) / d
            w3 = 1 - w1 - w2
            m = (w1 >= -1e-6) & (w2 >= -1e-6) & (w3 >= -1e-6)
            z = w1 * t[0, 2] + w2 * t[1, 2] + w3 * t[2, 2]
            sub = zb[y0:y1 + 1, x0:x1 + 1]
            up = m & (z < sub)
            sub[up] = z[up]
            img[y0:y1 + 1, x0:x1 + 1][up] = np.array(rgb) / 255.0 * sh
            ids[y0:y1 + 1, x0:x1 + 1][up] = pid
    return img, ids, zb
