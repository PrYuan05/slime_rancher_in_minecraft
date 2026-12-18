"""手輪閥與水閘的離線預覽（不開遊戲）：照遊戲畫的方式把模型 JSON 畫出來。

- 每一面用遊戲實際綁的貼圖和模型裡的 UV 取色：方塊模型用自己的 textures；方塊實體渲染器（BER）畫的零件
  照 PartModel 的做法，整個零件用渲染器指定的那一張貼圖（改前是 labyrinth_pipe_fitting_light）。
- 面的明暗用原版的方向光（上 1.0、南北 0.8、東西 0.6、下 0.5，斜面照法線內插）；不畫環境光遮蔽與迷宮的燈光。
- 背面剔除、深度緩衝；玻璃最後畫，照渲染器的染色 0xA050B4B0 半透明疊上去。
- 正交投影；改前和改後同一個角度用同一個比例尺。

用法：python -I preview_gate_valve.py <輸出資料夾>
改前取 git 的某個版本（main 沒有這兩個東西，用推上去的 PR 版本），改後讀工作目錄。
"""
import io, json, math, os, subprocess, sys, zipfile
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

REPO = Path(__file__).resolve().parents[3]
ASSETS = 'src/main/resources/assets/mcslime'
GLASS_ARGB = (0x50 / 255, 0xB4 / 255, 0xB0 / 255, 0xA0 / 255)
BEFORE_GATE, BEFORE_VALVE = '2832cd997', '16ddc4153'     # PR #201 / #199 推上去的版本（使用者上次看過的）
BEFORE_SIDES = '705fd1e33'                                 # 水閘側面加材質之前（側面一面一色；玻璃已是一片一個元素）


# ---------- 讀檔（某個 git 版本或工作目錄） ----------
def read_bytes(rev, path):
    if rev is None:
        return (REPO / path).read_bytes()
    return subprocess.run(['git', '-C', str(REPO), 'show', f'{rev}:{path}'], capture_output=True, check=True).stdout


_JAR = None


def vanilla_png(path):
    global _JAR
    if _JAR is None:
        for cur in [REPO, *REPO.parents]:
            d = cur / 'build/moddev/artifacts'
            if d.is_dir():
                for f in sorted(d.iterdir()):
                    if f.name.startswith('minecraft-patched-') and f.suffix == '.jar' and 'sources' not in f.name:
                        _JAR = zipfile.ZipFile(f); break
            if _JAR: break
    return _JAR.read(path)


_TEX = {}


def texture(rev, tid):
    key = (rev, tid)
    if key not in _TEX:
        ns, p = tid.split(':') if ':' in tid else ('minecraft', tid)
        path = f'assets/{ns}/textures/{p}.png'
        raw = read_bytes(rev, 'src/main/resources/' + path) if ns == 'mcslime' else vanilla_png(path)
        im = Image.open(io.BytesIO(raw)).convert('RGBA')
        mcmeta = f'assets/{ns}/textures/{p}.png.mcmeta'
        animated = (REPO / 'src/main/resources' / mcmeta).exists() if ns == 'mcslime' else mcmeta in (_JAR.namelist() if _JAR else [])
        if animated and im.height > im.width: im = im.crop((0, 0, im.width, im.width))   # 動畫（有 .mcmeta）：第一格
        _TEX[key] = np.asarray(im, np.float32) / 255
    return _TEX[key]


def model(rev, name):
    m = json.loads(read_bytes(rev, f'{ASSETS}/models/{name}.json'))
    tex = dict(m.get('textures', {}))
    par = m.get('parent', '')
    while par.startswith('mcslime:'):
        pm = json.loads(read_bytes(rev, f'{ASSETS}/models/{par[8:]}.json'))
        for k, v in pm.get('textures', {}).items(): tex.setdefault(k, v)
        m.setdefault('elements', pm.get('elements'))
        par = pm.get('parent', '')
    return m, tex


# ---------- 幾何 ----------
def rot(axis, deg):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return {'x': np.array([[1, 0, 0], [0, c, -s], [0, s, c]]), 'y': np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]]),
            'z': np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])}[axis]


def affine(lin=np.eye(3), t=(0, 0, 0)):
    m = np.eye(4); m[:3, :3] = lin; m[:3, 3] = t
    return m


def T(x, y, z): return affine(t=(x, y, z))
def R(axis, deg): return affine(rot(axis, deg))
def S(k): return affine(np.eye(3) * k)


def chain(*ms):
    out = np.eye(4)
    for m in ms: out = out @ m
    return out


DIRN = {'north': (0, 0, -1), 'south': (0, 0, 1), 'east': (1, 0, 0), 'west': (-1, 0, 0), 'up': (0, 1, 0), 'down': (0, -1, 0)}


def face_frame(d, f, t):
    x0, y0, z0 = f; x1, y1, z1 = t
    dx, dy, dz = x1 - x0, y1 - y0, z1 - z0
    return {'north': ((x1, y1, z0), (-dx, 0, 0), (0, -dy, 0)), 'south': ((x0, y1, z1), (dx, 0, 0), (0, -dy, 0)),
            'east': ((x1, y1, z1), (0, 0, -dz), (0, -dy, 0)), 'west': ((x0, y1, z0), (0, 0, dz), (0, -dy, 0)),
            'up': ((x0, y1, z0), (dx, 0, 0), (0, 0, dz)), 'down': ((x0, y0, z1), (dx, 0, 0), (0, 0, -dz))}[d]


def quads(rev, name, M, override=None, glass=False, mark=None, all_faces=False):
    """一個模型 -> 面的清單（世界座標 P0、A、B、法線、uv、貼圖）。override：BER 零件整個用這張貼圖。"""
    m, tex = model(rev, name)
    out = []
    for el in m.get('elements') or []:
        f, t = el['from'], el['to']
        L = np.eye(3); org = np.zeros(3)
        if 'rotation' in el:
            r = el['rotation']; org = np.array(r['origin'], float)
            L = rot(r['axis'], r['angle']) if 'axis' in r else rot('z', r.get('z', 0)) @ rot('y', r.get('y', 0)) @ rot('x', r.get('x', 0))
            assert not r.get('rescale')
        faces = el['faces']
        if all_faces: faces = {d: dict(next(iter(faces.values())), uv=[0, 0, 16, 16]) for d in DIRN}   # 剖面圖：玻璃畫成實心的薄盒
        for d, fc in faces.items():
            if 'uv' not in fc: continue
            p0, a, b = (np.array(v, float) for v in face_frame(d, f, t))
            p0 = L @ (p0 - org) + org; a = L @ a; b = L @ b
            n = L @ np.array(DIRN[d], float)
            P0 = (M @ np.append(p0, 1))[:3]; A = M[:3, :3] @ a; B = M[:3, :3] @ b
            N = M[:3, :3] @ n; N /= np.linalg.norm(N)
            if override: tid = override
            else:
                k = fc['texture']
                for _ in range(8):
                    if not k.startswith('#'): break
                    k = tex[k[1:]]
                tid = k
            out.append((P0, A, B, N, fc['uv'], tid, glass, mark))
    return out


def shade(n):
    x, y, z = n
    return min(1.0, x * x * 0.6 + y * y * ((3 + y) / 4) + z * z * 0.8)


# ---------- 畫 ----------
def basis(to_eye):
    e = np.array(to_eye, float); e /= np.linalg.norm(e)
    up = np.array([0, 1, 0.0]) if abs(e[1]) < 0.95 else np.array([0, 0, -1.0])
    right = np.cross(up, e); right /= np.linalg.norm(right)       # 從 e 看過去：螢幕右
    up2 = np.cross(e, right)
    return e, right, up2


def bounds(qs, to_eye):
    e, r, u = basis(to_eye)
    pts = []
    for P0, A, B, *_ in qs:
        for p in (P0, P0 + A, P0 + B, P0 + A + B): pts.append((p @ r, p @ u))
    pts = np.array(pts)
    return pts.min(0), pts.max(0)


def render(rev, qs, to_eye, size, lo, hi, ss=3, bg=(34, 36, 42), clip=None, cull=True, xray=False):
    """lo/hi：螢幕座標的取景範圍（兩個版本共用，比例尺相同）。clip(world_pts)->bool 陣列：True 的留下。"""
    e, r, u = basis(to_eye)
    W, H = size[0] * ss, size[1] * ss
    span = max((hi[0] - lo[0]) / W, (hi[1] - lo[1]) / H) * 1.06
    cx, cy = (lo + hi) / 2
    img = np.zeros((H, W, 3), np.float32); img[:] = np.array(bg) / 255
    zb = np.full((H, W), -1e9, np.float32)
    later = []
    for q in qs:
        P0, A, B, N, uv, tid, glass, mark = q
        if cull and N @ e <= 1e-6: continue
        if glass: later.append(q); continue
        draw(rev, q, e, r, u, span, cx, cy, W, H, img, zb, clip, False)
    later.sort(key=lambda q: (q[0] + (q[1] + q[2]) / 2) @ e)        # 遠的先畫
    if xray: zb[:] = -1e9                                             # 透視：玻璃畫在黃銅上面
    for q in later: draw(rev, q, e, r, u, span, cx, cy, W, H, img, zb, clip, True)
    out = Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8), 'RGB')
    return out.resize(size, Image.BOX)


def draw(rev, q, e, r, u, span, cx, cy, W, H, img, zb, clip, blend):
    P0, A, B, N, uv, tid, glass, mark = q
    s0 = np.array([(P0 @ r - cx) / span + W / 2, (cy - P0 @ u) / span + H / 2])
    sa = np.array([(A @ r) / span, -(A @ u) / span]); sb = np.array([(B @ r) / span, -(B @ u) / span])
    det = sa[0] * sb[1] - sa[1] * sb[0]
    if abs(det) < 1e-9: return
    corners = np.array([s0, s0 + sa, s0 + sb, s0 + sa + sb])
    x0, y0 = np.floor(corners.min(0)).astype(int); x1, y1 = np.ceil(corners.max(0)).astype(int)
    x0, y0 = max(x0, 0), max(y0, 0); x1, y1 = min(x1, W), min(y1, H)
    if x0 >= x1 or y0 >= y1: return
    yy, xx = np.mgrid[y0:y1, x0:x1]
    px, py = xx + 0.5 - s0[0], yy + 0.5 - s0[1]
    uu = (px * sb[1] - py * sb[0]) / det
    vv = (sa[0] * py - sa[1] * px) / det
    inside = (uu >= 0) & (uu < 1) & (vv >= 0) & (vv < 1)
    if not inside.any(): return
    depth = (P0 @ e) + uu * (A @ e) + vv * (B @ e)
    if clip is not None:
        wp = P0[None, None, :] + uu[..., None] * A + vv[..., None] * B
        inside &= clip(wp)
    tx = texture(rev, tid); th, tw = tx.shape[:2]
    tu = uv[0] + (uv[2] - uv[0]) * uu; tv = uv[1] + (uv[3] - uv[1]) * vv
    ix = np.clip((tu / 16 * tw).astype(int), 0, tw - 1); iy = np.clip((tv / 16 * th).astype(int), 0, th - 1)
    c = tx[iy, ix]
    zs = zb[y0:y1, x0:x1]
    ok = inside & (depth > zs + 1e-6)
    k = shade(N)
    if glass == 'solid':                                               # 剖面圖：玻璃畫成不透明的青綠薄片（alpha 剪掉的地方不畫）
        ok = inside & (depth > zs + 1e-6) & (c[..., 3] > 0.004)
        img[y0:y1, x0:x1][ok] = np.array(GLASS_ARGB[:3]) * 0.85 * k
        zs[ok] = depth[ok]
        return
    if blend:
        a = c[..., 3] * GLASS_ARGB[3]
        col = c[..., :3] * np.array(GLASS_ARGB[:3]) * k
        ok &= c[..., 3] > 0.004
        region = img[y0:y1, x0:x1]
        region[ok] = region[ok] * (1 - a[ok, None]) + col[ok] * a[ok, None]
    else:
        ok &= c[..., 3] >= 0.1                                         # cutout
        img[y0:y1, x0:x1][ok] = c[..., :3][ok] * k
        zs[ok] = depth[ok]


# ---------- 場景 ----------
def valve_scene(rev, after):
    """朝北掛在牆上的手輪閥（底座 none + 輪轂 + 三根輻條），手輪轉到 0 度。"""
    G = R('x', -90)                                                   # 朝上的模型：+y 轉到北（-z）
    wheel_tex = 'mcslime:block/labyrinth_brass_tones' if after else 'mcslime:block/labyrinth_pipe_fitting_light'
    qs = quads(rev, 'block/pipe_valve/none', chain(G, T(-8, -8, -8)))
    qs += quads(rev, 'part/labyrinth_valve_wheel_hub', chain(G, T(-8, -8, -8)), override=wheel_tex)
    for i in range(3):
        qs += quads(rev, 'part/labyrinth_valve_wheel_arm', chain(G, T(-8, -8, -8), T(8, 0, 8), R('y', 120 * i), T(-8, 0, -8)), override=wheel_tex)
    return qs


def gate_scene(rev, after, section=False):
    """關著的長方形水閘（上下兩片＋玻璃），模型座標（1/8 比例，前面朝 -z）。"""
    qs = []
    for k in ('upper', 'lower'):
        if after:
            for t in ('hi', 'light', 'mid', 'dark', 'deep'):
                qs += quads(rev, f'part/labyrinth_water_gate_{k}__{t}', np.eye(4), override=f'mcslime:block/labyrinth_brass_flat_{t}')
            try:                                                       # 側面拉絲（labyrinth_gate_brass_sides）：這個版本有才畫
                qs += quads(rev, f'part/labyrinth_water_gate_{k}__sides', np.eye(4), override='mcslime:block/labyrinth_gate_brass_sides')
            except (subprocess.CalledProcessError, FileNotFoundError):
                pass
        else:
            qs += quads(rev, f'part/labyrinth_water_gate_{k}', np.eye(4), override='mcslime:block/labyrinth_pipe_fitting_light')
        # 改前：渲染器綁原版白色染色玻璃；改後：模型自己的整片連接玻璃貼圖（textures/misc/labyrinth_water_gate_glass_<k>）
        qs += quads(rev, f'part/labyrinth_water_gate_{k}_glass', np.eye(4), override=None if after else 'minecraft:block/white_stained_glass',
                    glass='solid' if section else True, mark=k, all_faces=section)
    return qs


# 從正面看，模型的 +x 在觀看者左手邊：鏡頭往 +x 移＝從左邊看
SIX = [('正面', (0, 0.08, -1)), ('左前 3/4', (0.85, 0.55, -1)), ('側面（左）', (1, 0.06, 0)),
       ('背面', (0, 0.08, 1)), ('頂視', (0, 1, 0.0001)), ('低角度（左下往上看）', (0.55, -0.45, -1))]


def font(sz):
    try: return ImageFont.truetype('C:/Windows/Fonts/msjhbd.ttc', sz)
    except OSError: return ImageFont.truetype('C:/Windows/Fonts/msjh.ttc', sz)


def label(im, text, xy=(6, 4), sz=18, fill=(250, 235, 120)):
    d = ImageDraw.Draw(im)
    f = font(sz)
    x, y = xy
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1): d.text((x + dx, y + dy), text, font=f, fill=(0, 0, 0))
    d.text(xy, text, font=f, fill=fill)


def pair_views(scenes, views, size, clip=None, cull=True, frame=None, xray=()):
    """scenes: [(標題, rev, qs)]；同一個角度共用取景（frame：自訂的世界座標框）。回傳 [[tile...] per scene]。"""
    rows = [[] for _ in scenes]
    for title, to_eye in views:
        if frame is not None:                                          # 世界座標的框：8 個角投影
            e, r, u = basis(to_eye)
            c = np.array([[frame[i][0], frame[j][1], frame[k][2]] for i in (0, 1) for j in (0, 1) for k in (0, 1)], float)
            pts = np.stack([c @ r, c @ u], 1); lo, hi = pts.min(0), pts.max(0)
        else:
            bs = [bounds(qs, to_eye) for _, _, qs in scenes]
            lo = np.min([b[0] for b in bs], 0); hi = np.max([b[1] for b in bs], 0)
        for i, (_, rev, qs) in enumerate(scenes):
            im = render(rev, qs, to_eye, size, lo, hi, clip=clip, cull=cull, xray=title in xray)
            label(im, title)
            rows[i].append(im)
    return rows


def sheet(title, sub, blocks, notes, width):
    """blocks: [(段落標題, [[tile,...] 一列], 列標籤...)]"""
    pad = 12
    parts = []
    hdr = Image.new('RGB', (width, 78), (22, 23, 28))
    label(hdr, title, (pad, 8), 28, (240, 240, 240)); label(hdr, sub, (pad, 46), 18, (190, 190, 200))
    parts.append(hdr)
    for head, rows in blocks:
        h = Image.new('RGB', (width, 34), (22, 23, 28)); label(h, head, (pad, 6), 22, (255, 200, 110)); parts.append(h)
        for rl, tiles in rows:
            th = tiles[0].height
            row = Image.new('RGB', (width, th + 8), (22, 23, 28))
            x = pad + 110
            label(row, rl, (pad, th // 2 - 14), 22, (140, 220, 255) if '改後' in rl else (220, 220, 220))
            for t in tiles:
                row.paste(t, (x, 4)); x += t.width + 6
            parts.append(row)
    for n in notes:
        h = Image.new('RGB', (width, 30), (22, 23, 28)); label(h, n, (pad, 4), 18, (225, 225, 225)); parts.append(h)
    out = Image.new('RGB', (width, sum(p.height for p in parts) + pad), (22, 23, 28))
    y = 0
    for p in parts: out.paste(p, (0, y)); y += p.height
    return out


def glass_depths(rev, after):
    """每片玻璃與黃銅的 z 範圍（模型 px；前面是 -z），給說明文字用。"""
    res = {}
    for k in ('upper', 'lower'):
        g = model(rev, f'part/labyrinth_water_gate_{k}_glass')[0]['elements']
        zs = sorted({(e['from'][2], e['to'][2]) for e in g})
        b = model(rev, f'part/labyrinth_water_gate_{k}')[0]['elements']
        bz = (min(e['from'][2] for e in b), max(e['to'][2] for e in b))
        res[k] = (zs, bz)
    return res


def gate_sides_sheet(out, W6):
    """水閘側面加材質：改前（側面一面一色）／改後（側面拉絲＋深度明暗），兩版都是目前的單色正面與一片玻璃。"""
    gb, ga = gate_scene(BEFORE_SIDES, True), gate_scene(None, True)
    pair = [('改前', BEFORE_SIDES, gb), ('改後', None, ga)]
    rows = pair_views(pair, SIX, (300, 300))
    cframe = ((1.5, 6.5, -1.9), (11.8, 18.0, 0.1))
    cl = [('近看左上角：從左上斜看', (0.7, 0.6, -1)), ('近看左上角：從右下斜看', (-0.6, -0.5, -1)), ('近看左上角：貼著側面看', (1, 0.3, -0.35))]
    crow = pair_views(pair, cl, (600, 600), frame=cframe)
    mframe = ((-6.0, -2.0, -1.9), (4.0, 8.0, 0.1))                    # 中間：上下兩片接縫附近的雕花
    ml = [('近看中間雕花：從左上斜看', (0.7, 0.6, -1)), ('近看中間雕花：從右上斜看', (-0.7, 0.6, -1)), ('近看中間雕花：從下往上看', (0.2, -0.8, -1))]
    mrow = pair_views(pair, ml, (600, 600), frame=mframe)
    tex = Image.open(REPO / 'src/main/resources/assets/mcslime/textures/block/labyrinth_gate_brass_sides.png').convert('RGB')
    tex = tex.crop((0, 0, 64, 32)).resize((64 * 10, 32 * 10), Image.NEAREST)
    s3 = sheet('水閘側面加材質：改前 / 改後（只看模型，沒開遊戲）',
               f'改前＝{BEFORE_SIDES}（側面一面一個顏色）；改後＝現在的分支。關閉狀態，正面朝 -z（北）。正面和玻璃兩版一樣。',
               [('六個角度（同一角度兩版比例尺相同）', [('改前', rows[0]), ('改後', rows[1])]),
                ('近看左上角', [('改前', crow[0]), ('改後', crow[1])]),
                ('近看中間雕花', [('改前', mrow[0]), ('改後', mrow[1])]),
                ('側面貼圖（放大 10 倍）：上排橫向拉絲給上下面、下排同一張轉置給左右面；由左到右亮邊、亮面、固有色、暗面', [('貼圖', [tex])])],
               ['側面＝每一根雕花條的厚度那一面（洞的內緣、外框四邊）。每一面還是依朝向取亮邊～暗面（亮在左上、暗在右下），',
                '　再加上：沿長邊方向的拉絲短紋、最前緣一條倒角亮線、往牆那邊越來越暗。和手輪閥側面同一套色階（paint_brass_tones）。',
                '每 px 一個 texel（放大 8 倍後每格 16），拉絲沿長邊可以無縫接；正面維持整張單色（同一平面疊在一起的面只能用整張單色）。',
                '為了不閃：埋在黃銅裡面、永遠看不到的側面直接刪掉（每片約 7 成的側面，也少畫很多面）；',
                '　一根長條切成幾段時，段和段改成剛好接上（以前會頭尾疊 1 px，同一平面重疊、加了拉絲就會閃）。',
                '明暗用原版的面方向光，不含迷宮燈光；玻璃照渲染器的染色（青綠、約 63% 不透明）疊上去。'],
               max(W6, 3 * 600 + 2 * 6 + 110 + 24))
    s3.save(out / 'gate_sides_before_after.png')
    print(out / 'gate_sides_before_after.png')


def main(out, which=('valve', 'gate')):
    out = Path(out); out.mkdir(parents=True, exist_ok=True)
    W6 = 6 * 300 + 5 * 6 + 110 + 24
    # ---- 手輪閥 ----
    if 'valve' in which: valve_sheet(out, W6)
    if 'gate' in which: gate_sheet(out, W6)
    if 'gate_sides' in which: gate_sides_sheet(out, W6)


def valve_sheet(out, W6):
    vb, va = valve_scene(BEFORE_VALVE, False), valve_scene(None, True)
    rows = pair_views([('改前', BEFORE_VALVE, vb), ('改後', None, va)], SIX, (300, 300))
    # 圓的近看：正面正對（看斜條末端當圓周、中間填心）、斜看兩個角度（看明暗階）
    close = [('正面正對', (0, 0, -1)), ('從左上斜看（亮的一側）', (0.6, 0.6, -1)), ('從右下斜看（暗的一側）', (-0.55, -0.5, -1))]
    crow = pair_views([('改前', BEFORE_VALVE, vb), ('改後', None, va)], close, (600, 600))
    s1 = sheet('手輪閥：改前 / 改後（只看模型，沒開遊戲）',
               f'改前＝PR #199 推上去的版本 {BEFORE_VALVE}（main 上還沒有手輪閥）；改後＝現在的分支。朝北掛牆、手輪轉到 0 度。',
               [('六個角度（同一角度兩版比例尺相同）', [('改前', rows[0]), ('改後', rows[1])]),
                ('圓形部分近看：斜條末端面當圓周、中間填心、上亮下暗', [('改前', crow[0]), ('改後', crow[1])])],
               ['明暗用原版的面方向光（上 1.0、南北 0.8、東西 0.6、下 0.5），不含環境光遮蔽和迷宮燈光；遊戲裡整體會暗一些。',
                '改後的圓：半徑 15／10／5 px 三層 16 邊形＋頂上 3 px 八邊形，每層正面單色（亮→中→亮→最亮），側面依位置 5 階（亮在左上、暗在右下）。',
                '順手修了一個錯：上一輪把手輪的貼圖換成色階表，但渲染器還綁著舊貼圖，遊戲裡手輪會取到錯的顏色；這張圖已經是修好的樣子。'],
               W6 if W6 > 3 * 600 + 2 * 6 + 110 + 24 else 3 * 600 + 2 * 6 + 110 + 24)
    s1.save(out / 'valve_before_after.png')
    print(out / 'valve_before_after.png')


def gate_sheet(out, W6):
    gb, ga = gate_scene(BEFORE_GATE, False), gate_scene(None, True)
    rows = pair_views([('改前', BEFORE_GATE, gb), ('改後', None, ga)], SIX, (300, 300))
    # 近看明暗：左上角一塊（框、雕花、玻璃）
    cframe = ((1.5, 6.5, -1.9), (11.8, 18.0, 0.1))
    cl = [('近看左上角：正面', (0, 0.05, -1)), ('近看左上角：從左上斜看', (0.7, 0.6, -1)), ('近看左上角：從右下斜看', (-0.6, -0.5, -1))]
    crow = pair_views([('改前', BEFORE_GATE, gb), ('改後', None, ga)], cl, (600, 600), frame=cframe)
    # 玻璃層：從 x = -4 剖開（只留 x <= -4 那一側），玻璃畫成實心薄盒；不剔背面，剖開的黃銅看得到厚度
    gbs, gas = gate_scene(BEFORE_GATE, False, True), gate_scene(None, True, True)
    gl = [('剖面：斜看（鏡頭在剖開那一側）', (1, 0.3, -0.7)), ('剖面：正側面（右＝水閘正面）', (1, 0.0, 0.0001)),
          ('同上，玻璃透視畫在最上層', (1, 0.0, 0.0002))]
    frame = ((-4.2, -3.0, -2.0), (-3.8, 6.0, 0.25))
    clip = lambda p: p[..., 0] <= -4.0
    grow = pair_views([('改前', BEFORE_GATE, gbs), ('改後', None, gas)], gl, (600, 640), clip=clip, cull=False, frame=frame,
                      xray=('同上，玻璃透視畫在最上層',))
    zs_a, zs_b = glass_depths(None, True), glass_depths(BEFORE_GATE, False)

    def depth_note(tag, d):
        s = []
        for k, nm in (('upper', '上片'), ('lower', '下片')):
            zs, bz = d[k]
            f0 = bz[0]                                                 # 黃銅最前面（模型前面朝 -z，背面 z = 0 貼牆）
            s.append(f'{nm}玻璃在正面往後 {", ".join(f"{(a - f0) * 8:g}~{(b - f0) * 8:g}" for a, b in zs)} px（黃銅厚 {(bz[1] - f0) * 8:g} px）')
        return f'{tag}：' + '；'.join(s)
    s2 = sheet('水閘：改前 / 改後（只看模型，沒開遊戲）',
               f'改前＝PR #201 推上去的版本 {BEFORE_GATE}（main 上還沒有水閘）；改後＝現在的分支。關閉狀態，正面朝 -z（北）。',
               [('六個角度（同一角度兩版比例尺相同）', [('改前', rows[0]), ('改後', rows[1])]),
                ('近看明暗（左上角）', [('改前', crow[0]), ('改後', crow[1])]),
                ('玻璃層的位置：從左邊剖開，玻璃畫成不透明的青綠實心薄片（只為了看位置），看上下兩片各在哪一層', [('改前', grow[0]), ('改後', grow[1])])],
               [depth_note('改前', zs_b) + '（遊戲 px = 1/16 格，從水閘正面往後量）',
                depth_note('改後', zs_a),
                '改後每片玻璃是「一個元素」（原本上片 1237 條、下片 960 條拼成），貼一整張連接玻璃：只有最外圈有框、裡面沒有接縫、斜紋跨整片連續；',
                '　圓弧輪廓用貼圖的 alpha 剪（256x512／256x256，每格 16 texel）。上下兩片前後錯開、和黃銅都不共面（黃銅的面只在 0、10、12、13、14 px）。',
                '黃銅改成五張單色貼圖（亮→最暗），面依方向分色階：亮在左上、暗在右下；同一平面上的面一定是同一張單色貼圖。',
                '明暗用原版的面方向光，不含迷宮燈光；玻璃照渲染器的染色（青綠、約 63% 不透明）疊上去。'],
               max(W6, 3 * 600 + 2 * 6 + 110 + 24))
    s2.save(out / 'gate_before_after.png')
    print(out / 'gate_before_after.png')


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else 'build/previews/gate_valve', sys.argv[2:] or ('valve', 'gate'))
