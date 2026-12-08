#!/usr/bin/env python3
"""工法 G 批次修正：讓設施、方塊、樹葉與 3D 物品的每一面都是同一個 texel 密度。

密度：方塊模型（models/block）16 texel/格，3D 物品（models/item/*_3d）32 texel/格。

1. 幾何對齊格線（方塊 1 單位、物品 0.5 單位）。端點四捨五入後尺寸不變就用端點；尺寸會差就保中心、尺寸取整
   （例：16 角塔的板條 2.586 厚 → 3）。只差不到 0.02 的 epsilon（例：24.004，防 z-fighting）保留幾何，UV 照整數算。
   尺寸 0 的平面維持 0；其他尺寸最少一格。
2. 平鋪貼圖（16×16 的 cream_stave、metal_band、giant_egg_* 等，非 RE_BAKE 目錄）：貼圖不動，UV 大小 = 面的像素大小，
   保 UV 中心、起點對齊像素、移回 0~16。面比貼圖大的元素先在那一軸切開。
3. 圖集貼圖（RE_BAKE 目錄：block/fruit3d、item/fruit3d、item/toy3d、item/veggie3d）：用到同一張貼圖的所有模型一起重新烘焙。
   每一面依新密度算像素大小，從舊 UV 區域最近鄰取樣搬過去；相同的面共用一塊；零件間留 1 px；貼圖取 2 的次方。
   單色取樣面（舊 UV ≤ 1 texel）縮成 1×1，同色共用。
4. 旋轉 45° 且 rescale 的十字花／菇：拿掉 rescale，平面拉長到 16 寬。

不處理：作物（*_crop_stage*、block/veggie3d）、giant_egg_briar（使用者手工定稿）。
覆寫前備份到 .texture_backups/<日期>_texel_density/（保留原相對路徑）。
用法（專案根目錄）：python -I docs/art_spec_v7/models/fix_texel_density.py [--dry-run] [--also=模型,...] <inspect_model_uv 的 --json 輸出>
"""
from __future__ import annotations

import copy
import json
import math
import shutil
import sys
from pathlib import Path

from PIL import Image

ROOT = Path('src/main/resources/assets/mcslime')
MODELS, TEXTURES = ROOT / 'models', ROOT / 'textures'
BACKUP = Path('.texture_backups/2026-12-08_texel_density')
RE_BAKE = ('mcslime:block/fruit3d/', 'mcslime:item/fruit3d/', 'mcslime:item/toy3d/', 'mcslime:item/veggie3d/')
SKIP = ('_crop_stage', 'giant_egg_briar', 'vacpack_held')
SPAN = {'north': (0, 1), 'south': (0, 1), 'east': (2, 1), 'west': (2, 1), 'up': (0, 2), 'down': (0, 2)}
CUT_FACES = {0: ('west', 'east'), 1: ('down', 'up'), 2: ('north', 'south')}
EPS = 0.02
DRY = '--dry-run' in sys.argv


def rnd(x: float) -> float:
    return math.floor(x + 0.5)          # 不用 Python 的銀行家捨入（2.5 → 2）


def auto_uv(f, t, face):
    fx, fy, fz = f
    tx, ty, tz = t
    return {'north': [16 - tx, 16 - ty, 16 - fx, 16 - fy], 'south': [fx, 16 - ty, tx, 16 - fy],
            'west': [fz, 16 - ty, tz, 16 - fy], 'east': [16 - tz, 16 - ty, 16 - fz, 16 - fy],
            'up': [fx, fz, tx, tz], 'down': [fx, 16 - tz, tx, 16 - fz]}[face]


def backup(p: Path):
    dst = BACKUP / p
    if not dst.exists() and not DRY:
        dst.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(p, dst)


def model_key(p: Path) -> str:
    return p.resolve().relative_to(MODELS.resolve()).as_posix()[:-5]


def load(p: Path) -> dict:
    return json.loads(p.read_text(encoding='utf-8'))


def tex_chain(key: str) -> dict:
    """合併父模型鏈的 textures（子覆蓋父）。"""
    out, k, hops = {}, key, 0
    while k and hops < 16:
        p = MODELS / (k + '.json')
        if not p.is_file():
            break
        m = load(p)
        for a, b in (m.get('textures') or {}).items():
            out.setdefault(a, b)
        par = m.get('parent', '')
        k = par[8:] if par.startswith('mcslime:') else None
        hops += 1
    return out


def resolve(ref: str, textures: dict) -> str | None:
    hops = 0
    while ref.startswith('#') and hops < 10:
        ref = textures.get(ref[1:], '')
        hops += 1
    if not ref:
        return None
    return ref if ':' in ref else 'minecraft:' + ref


def tex_path(t: str) -> Path:
    ns, name = t.split(':', 1)
    return ROOT.parent / ns / 'textures' / (name + '.png')


_SIZES: dict[str, tuple[int, int]] = {}


def tex_size(t: str) -> tuple[int, int]:
    if t not in _SIZES:
        p = tex_path(t)
        _SIZES[t] = Image.open(p).size if p.is_file() else (16, 16)
    return _SIZES[t]


# ---------- 幾何 ----------
def snap_axis(lo: float, hi: float, g: float) -> tuple[float, float, float]:
    """回傳（新 lo、新 hi、名目尺寸）。"""
    size = hi - lo
    if size < 1e-6:
        return lo, hi, 0.0
    ns = max(g, rnd(size / g) * g)
    if abs(size - ns) < EPS:
        return lo, hi, ns                          # 已對齊或只是 epsilon：幾何不動
    rlo, rhi = rnd(lo / g) * g, rnd(hi / g) * g
    if abs((rhi - rlo) - ns) < 1e-9:
        return rlo, rhi, ns
    c = (lo + hi) / 2
    return round(c - ns / 2, 4), round(c + ns / 2, 4), ns


def nominal(el) -> list[float]:
    return el.setdefault('__nom', [abs(el['to'][a] - el['from'][a]) for a in range(3)])


def snap_element(el, g):
    nom = []
    for a in range(3):
        lo, hi, ns = snap_axis(el['from'][a], el['to'][a], g)
        el['from'][a], el['to'][a] = lo, hi
        nom.append(ns)
    el['__nom'] = nom


def cut_oversize(el, tile_faces) -> list:
    """平鋪貼圖的面不能超過一張貼圖（16 px）：在超出的那一軸從 lo+16 切開。"""
    nom = el['__nom']
    for a in range(3):
        if nom[a] > 16 + 1e-6 and any(a in SPAN[f] for f in tile_faces):
            edge = el['from'][a] + 16
            p1, p2 = copy.deepcopy(el), copy.deepcopy(el)
            p1['to'][a] = edge
            p2['from'][a] = edge
            p1['__nom'][a] = 16.0
            p2['__nom'][a] = max(0.0, nom[a] - 16)
            lowf, highf = CUT_FACES[a]
            p1['faces'].pop(highf, None)
            p2['faces'].pop(lowf, None)
            return cut_oversize(p1, tile_faces) + cut_oversize(p2, tile_faces)
    return [el]


def face_dims(el, face):
    a, b = SPAN[face]
    nom = el['__nom']
    return nom[a], nom[b]


# ---------- 平鋪 UV ----------
def tile_uv(fc, el, face, tex):
    tw, th = tex_size(tex)
    fh_px = tw if th > tw and th % tw == 0 else th               # 動畫貼圖一幀
    uv = fc.get('uv') or auto_uv(el['from'], el['to'], face)
    if abs(uv[2] - uv[0]) * tw / 16 * abs(uv[3] - uv[1]) * fh_px / 16 <= 1.01:
        return False                                               # 單色取樣，刻意的
    fw, fh = face_dims(el, face)
    pw, ph = fw, fh                                                # 16 texel/格：1 單位 = 1 px
    if fc.get('rotation', 0) in (90, 270):
        pw, ph = ph, pw
    new = list(uv)
    for i, (px, tpx) in enumerate(((pw, tw), (ph, fh_px))):
        a, b = uv[i], uv[i + 2]
        span = px * 16 / tpx
        c = (a + b) / 2
        start = rnd((c - span / 2) * tpx / 16) * 16 / tpx
        start = min(max(start, 0.0), 16 - span)
        lo, hi = round(start, 4), round(start + span, 4)
        new[i], new[i + 2] = (lo, hi) if b >= a else (hi, lo)
    changed = [round(v, 4) for v in uv] != new
    fc['uv'] = new
    return changed


# ---------- 圖集重新烘焙 ----------
class Baker:
    def __init__(self, tex: str, density: int):
        self.tex, self.density = tex, density
        self.src = Image.open(tex_path(tex)).convert('RGBA')
        self.tw, self.th = self.src.size
        self.regions: dict = {}    # key -> (w, h, pixels)
        self.uses: list = []       # (fc, key, flipU, flipV)

    def add(self, fc, el, face):
        uv = fc.get('uv') or auto_uv(el['from'], el['to'], face)
        x0, x1 = sorted((uv[0] * self.tw / 16, uv[2] * self.tw / 16))
        y0, y1 = sorted((uv[1] * self.th / 16, uv[3] * self.th / 16))
        flip_u, flip_v = uv[2] < uv[0], uv[3] < uv[1]
        if (x1 - x0) * (y1 - y0) <= 1.01:
            px = self.src.getpixel((min(self.tw - 1, int((x0 + x1) / 2)), min(self.th - 1, int((y0 + y1) / 2))))
            key = ('solid', px)
            self.regions.setdefault(key, (1, 1, [px]))
        else:
            fw, fh = face_dims(el, face)
            w, h = int(rnd(fw * self.density / 16)), int(rnd(fh * self.density / 16))
            if fc.get('rotation', 0) in (90, 270):
                w, h = h, w
            w, h = max(1, w), max(1, h)
            key = (round(x0 * 4), round(y0 * 4), round(x1 * 4), round(y1 * 4), w, h)
            if key not in self.regions:
                pix = []
                for j in range(h):
                    sy = min(self.th - 1, max(0, int(y0 + (j + 0.5) * (y1 - y0) / h)))
                    for i in range(w):
                        sx = min(self.tw - 1, max(0, int(x0 + (i + 0.5) * (x1 - x0) / w)))
                        pix.append(self.src.getpixel((sx, sy)))
                self.regions[key] = (w, h, pix)
        self.uses.append((fc, key, flip_u, flip_v))

    def pack(self):
        items = sorted(self.regions.items(), key=lambda kv: (-kv[1][1], -kv[1][0]))
        size = 16
        while True:
            pos, x, y, row_h, ok = {}, 0, 0, 0, True
            for key, (w, h, _) in items:
                if x + w > size:
                    x, y, row_h = 0, y + row_h + 1, 0
                if x + w > size or y + h > size:
                    ok = False
                    break
                pos[key] = (x, y)
                x += w + 1
                row_h = max(row_h, h)
            if ok:
                return size, pos
            size *= 2

    def apply(self):
        size, pos = self.pack()
        img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
        for key, (w, h, pix) in self.regions.items():
            ox, oy = pos[key]
            for j in range(h):
                for i in range(w):
                    img.putpixel((ox + i, oy + j), pix[j * w + i])
        for fc, key, fu, fv in self.uses:
            w, h, _ = self.regions[key]
            ox, oy = pos[key]
            u0, u1 = ox * 16 / size, (ox + w) * 16 / size
            v0, v1 = oy * 16 / size, (oy + h) * 16 / size
            fc['uv'] = [round(u1 if fu else u0, 4), round(v1 if fv else v0, 4),
                        round(u0 if fu else u1, 4), round(v0 if fv else v1, 4)]
        out = tex_path(self.tex)
        backup(out)
        if not DRY:
            img.save(out)
        return size


# ---------- 主程式 ----------
def main():
    rep = json.load(open([a for a in sys.argv[1:] if not a.startswith('--')][0], encoding='utf-8'))
    flagged = {model_key(Path(r['file'])) for r in rep if r['issues']}
    for a in sys.argv[1:]:                     # --also=item/pufferfish_3d,item/big_rock_3d：額外納入（例：統一 3D 物品到 32）
        if a.startswith('--also='):
            flagged |= set(a[7:].split(','))
    all_models = {model_key(p): p for sub in ('block', 'item') for p in (MODELS / sub).rglob('*.json')}
    own = {k: p for k, p in all_models.items() if 'elements' in load(p)}
    # 每個有 elements 的模型，連同繼承它的子模型，各自解析出來的貼圖
    children: dict[str, list[str]] = {}
    for k, p in all_models.items():
        par = load(p).get('parent', '')
        if par.startswith('mcslime:'):
            children.setdefault(par[8:], []).append(k)

    def users_textures(k):
        res = [tex_chain(k)]
        for c in children.get(k, []):
            if 'elements' not in load(all_models[c]):
                res.append(tex_chain(c))
        return res

    def face_tex(k, fc):
        texs = {resolve(fc.get('texture', ''), tc) for tc in users_textures(k)}
        texs.discard(None)
        if len(texs) > 1:
            print(f'  ! {k}: 子模型把 {fc.get("texture")} 換成不同貼圖 {texs}，用第一個')
        return sorted(texs)[0] if texs else None

    # 範圍：被檢出的模型 ＋ 共用同一張 RE_BAKE 貼圖的所有模型
    scope = {k for k in flagged if k in own and not any(s in k for s in SKIP)}
    bake_tex: set[str] = set()
    for k in list(scope):
        for el in load(own[k])['elements']:
            for fc in el.get('faces', {}).values():
                t = face_tex(k, fc)
                if t and t.startswith(RE_BAKE):
                    bake_tex.add(t)
    for k, p in own.items():
        if any(s in k for s in SKIP):
            continue
        for el in load(p)['elements']:
            for fc in el.get('faces', {}).values():
                t = face_tex(k, fc)
                if t in bake_tex:
                    scope.add(k)
    print(f'範圍：{len(scope)} 個模型，重新烘焙 {len(bake_tex)} 張圖集')

    bakers: dict[str, Baker] = {}
    docs: dict[str, dict] = {}
    log = []
    for k in sorted(scope):
        m = load(own[k])
        is_item = k.startswith('item/') and k.endswith('_3d')
        g = 0.5 if is_item else 1.0
        density = 32 if is_item else 16
        new_els, remapped, cuts, snapped = [], 0, 0, 0
        for el in m['elements']:
            rot = el.get('rotation') or {}
            if rot.get('rescale') and abs(rot.get('angle', 0)) == 45:     # 十字花／菇
                for a in range(3):
                    if abs(el['to'][a] - el['from'][a]) > 1e-6 and a != 1:
                        el['from'][a], el['to'][a] = 0, 16
                rot.pop('rescale')
                remapped += 1
            before = (list(el['from']), list(el['to']))
            snap_element(el, g)
            snapped += (before != (el['from'], el['to']))
            tile_faces = []
            for face, fc in el.get('faces', {}).items():
                t = face_tex(k, fc)
                if t and not t.startswith(RE_BAKE):
                    tile_faces.append(face)
            pieces = cut_oversize(el, tile_faces) if not is_item else [el]
            cuts += len(pieces) - 1
            for pc in pieces:
                for face, fc in pc.get('faces', {}).items():
                    fw, fh = face_dims(pc, face)
                    if fw < 1e-6 or fh < 1e-6:
                        continue
                    t = face_tex(k, fc)
                    if t is None:
                        continue
                    if t.startswith(RE_BAKE):
                        if t not in bakers:
                            bakers[t] = Baker(t, density)
                        elif bakers[t].density != density:
                            print(f'  ! {t} 同時被 {density} 與 {bakers[t].density} 密度的模型使用')
                        bakers[t].add(fc, pc, face)
                        remapped += 1
                    elif t.startswith('mcslime:'):
                        remapped += tile_uv(fc, pc, face, t)
                new_els.append(pc)
        m['elements'] = new_els
        docs[k] = m
        log.append((k, snapped, remapped, cuts))

    for t, b in sorted(bakers.items()):
        old = (b.tw, b.th)
        size = b.apply()
        print(f'  圖集 {t}: {old[0]}×{old[1]} → {size}×{size}，{len(b.regions)} 塊，{len(b.uses)} 面（{b.density} texel/格）')
        for k, m in docs.items():
            if 'texture_size' in m and any(v == t for v in (m.get('textures') or {}).values()):
                m['texture_size'] = [size, size]

    for k, m in docs.items():
        for el in m['elements']:
            el.pop('__nom', None)
        p = own[k]
        backup(p)
        if not DRY:
            p.write_text(json.dumps(m, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')
    for k, s, r, c in log:
        print(f'  {k}: 對齊 {s} 個元素、改 {r} 面 UV' + (f'、切開 {c} 次' if c else ''))


if __name__ == '__main__':
    for stream in (sys.stdout, sys.stderr):
        try:
            stream.reconfigure(encoding='utf-8')
        except (AttributeError, ValueError):
            pass
    main()
