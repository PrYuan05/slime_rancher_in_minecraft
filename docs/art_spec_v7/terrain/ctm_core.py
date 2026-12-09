#!/usr/bin/env python3
"""連接＋隨機材質的共用工具（2026-12-10，其他島嶼方塊用）。

一個方塊 = 4 組 64×64 大圖（「組」）。遊戲裡每一面依世界座標取大圖裡對應的 16×16 一塊（連接），再依座標雜湊選 4 組之一（隨機）。
4 組共用同一個大結構（同一個 macro 種子：岩層線、板塊、磚縫的位置），只有細節不同（micro 種子：顆粒、凹洞、裂紋分支），
而且每一塊 16×16 的最外 1 px 四組完全相同，所以任意混用都無縫。另外每組的每一塊內部再做一次「中間彎、邊緣不動」的扭曲，
讓同一條岩層線在不同方塊裡走法不同，9×9 看不出 4 格週期。

模型：PositionTiledBlockModel 的 template + maps 形式（blockstate 只寫 4 組貼圖，tile 模型共用 models/block/ctm/<template>_<i>）。
這裡的雜湊函式和 Java 的 pickSet 一模一樣，所以預覽圖就是遊戲裡會看到的排列。
"""
from __future__ import annotations

import colorsys
import json
import math
import random
import shutil
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

S = 64            # big texture
T = 4             # tiles per side
NSETS = 4
A = Path('src/main/resources/assets/mcslime')
OUT = A / 'textures/block'
MODELS = A / 'models/block'
STATES = A / 'blockstates'
try:
    FONT = ImageFont.truetype('C:/Windows/Fonts/msjh.ttc', 13)
except OSError:
    FONT = ImageFont.load_default()


# ---------------------------------------------------------------- colour
def hx(h: str):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def hs(ramp, cold_to: float, warm=12.0, cold=18.0):
    """Hue-shift a dark->light ramp (skill 2.2): lights toward yellow, a little less saturated; darks toward cold_to."""
    out = []
    n = len(ramp)
    for i, c in enumerate(ramp):
        r, g, b = [v / 255 for v in hx(c)]
        h, l, sat = colorsys.rgb_to_hls(r, g, b)
        h *= 360
        t = i / (n - 1)

        def toward(target, amount):
            d = (target - h + 540) % 360 - 180
            return h + max(-amount, min(amount, d))
        if t > 0.5:
            k = (t - 0.5) * 2
            h = toward(60, warm * k); sat *= 1 - 0.10 * k
        elif t < 0.5:
            k = (0.5 - t) * 2
            h = toward(cold_to, cold * k); sat = min(0.9, sat * (1 + 0.08 * k))
        r, g, b = colorsys.hls_to_rgb((h % 360) / 360, l, sat)
        out.append('#%02x%02x%02x' % (round(r * 255), round(g * 255), round(b * 255)))
    return out


def render(idx: np.ndarray, pal, alpha_index: int | None = None) -> Image.Image:
    cols = np.array([hx(c) if isinstance(c, str) else c for c in pal], np.uint8)
    a = np.zeros(idx.shape + (4,), np.uint8)
    a[..., :3] = cols[np.clip(idx, 0, len(cols) - 1)]
    a[..., 3] = 255
    if alpha_index is not None:
        a[idx == alpha_index, 3] = 0
        a[idx == alpha_index, :3] = 0
    return Image.fromarray(a, 'RGBA')


def lum(im) -> np.ndarray:
    a = np.array(im.convert('RGBA') if isinstance(im, Image.Image) else im).astype(float)
    return a[..., :3] @ [.2126, .7152, .0722]


# ---------------------------------------------------------------- torus helpers
def wd(a: float, b: float, n: int) -> float:
    d = (a - b) % n
    return d - n if d > n / 2 else d


def tnoise(rng: random.Random, n: int, ks=(1, 2, 3), amps=(1.0, .55, .3), per=2) -> np.ndarray:
    """Smooth periodic noise in [-1, 1]: sums of sine waves with integer frequencies (always seamless)."""
    y, x = np.mgrid[0:n, 0:n].astype(float)
    f = np.zeros((n, n))
    for k, a in zip(ks, amps):
        for _ in range(per):
            while True:
                kx, ky = rng.randint(-k, k), rng.randint(-k, k)
                if (kx, ky) != (0, 0):
                    break
            f += a * np.sin(2 * math.pi * (kx * x + ky * y) / n + rng.uniform(0, 6.283))
    return f / (np.abs(f).max() + 1e-9)


def interior(x: int, y: int, r: float = 0, io: bool = False) -> bool:
    """With io (a variant set), discrete features must sit inside one 16 px tile so the shared border does not cut them."""
    if not io:
        return True
    lx, ly = x % 16, y % 16
    return 1 + r <= lx <= 14 - r and 1 + r <= ly <= 14 - r


def grain(rng: random.Random, idx: np.ndarray, spots, size=(2, 4), rows=(1, 2), lo=1, hi=4, skip=()):
    """Short horizontal runs one step lighter / darker (micro texture); counts are per 64x64 and scale with area."""
    h, w = idx.shape
    sc = h * w / 4096
    for d, count in spots:
        for _ in range(max(1, int(count * sc))):
            x0 = rng.randrange(w); y0 = rng.randrange(h); ln = rng.randint(*size); rr = rng.randint(*rows)
            for dy in range(rr):
                off = rng.choice((0, 0, 1)) if dy else 0
                for dx in range(ln - (1 if dy and ln > 2 else 0)):
                    y, x = (y0 + dy) % h, (x0 + dx + off) % w
                    if idx[y, x] in skip:
                        continue
                    if lo <= idx[y, x] <= hi:
                        idx[y, x] = max(lo, min(hi, idx[y, x] + d))


def deorphan(idx: np.ndarray, keep=(), only: np.ndarray | None = None) -> np.ndarray:
    """A pixel unlike all 4 neighbours takes the most common neighbour (no lone speckles)."""
    h, w = idx.shape
    out = idx.copy()
    for y in range(h):
        for x in range(w):
            if idx[y, x] in keep or (only is not None and not only[y, x]):
                continue
            nb = [int(idx[(y + dy) % h, (x + dx) % w]) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))]
            if idx[y, x] not in nb:
                out[y, x] = max(set(nb), key=nb.count)
    return out


def hshare(idx: np.ndarray, rng: random.Random, p=0.4, keep=(), max_run=4) -> np.ndarray:
    """Left/right neighbours one step apart sometimes share a value (short horizontal runs)."""
    out = idx.copy()
    h, w = idx.shape
    for y in range(h):
        for x in range(w):
            x2 = (x + 1) % w
            if out[y, x] in keep or out[y, x2] in keep:
                continue
            if abs(int(out[y, x]) - int(out[y, x2])) == 1 and rng.random() < p:
                run = 1
                while run <= max_run and out[y, (x - run) % w] == out[y, x]:
                    run += 1
                if run < max_run:
                    out[y, x2] = out[y, x]
    return out


# ---------------------------------------------------------------- sets: shared macro, shared tile borders
def roll_for(idx: np.ndarray, pal) -> tuple[int, int]:
    """Shift so no strong feature sits on a 16 px tile line (the tile grid must not be the strongest line)."""
    L = lum(render(idx, pal))
    best = None
    for dy in range(16):
        for dx in range(16):
            r = np.roll(L, (dy, dx), (0, 1))
            cols = np.abs(np.diff(r, axis=1, append=r[:, :1])).mean(axis=0)
            rows = np.abs(np.diff(r, axis=0, append=r[:1, :])).mean(axis=1)
            sc = max(cols[15::16].max() / (np.percentile(cols, 90) + 1e-6), rows[15::16].max() / (np.percentile(rows, 90) + 1e-6))
            sc += 0.001 * (dx + dy)
            if best is None or sc < best[0]:
                best = (sc, dy, dx)
    return best[1], best[2]


def warp_tiles(idx: np.ndarray, rng: random.Random, amp=1.6) -> np.ndarray:
    """Bend each tile's middle (sin-tapered to zero on the tile border), a different way per tile."""
    out = idx.copy()
    n = idx.shape[0]
    for ty in range(n // 16):
        for tx in range(n // 16):
            a = rng.uniform(0.4, 1.0) * amp
            ang = rng.uniform(0, 6.283)
            ax, ay = a * math.cos(ang), a * math.sin(ang)
            for ly in range(16):
                for lx in range(16):
                    f = math.sin(math.pi * lx / 15) * math.sin(math.pi * ly / 15)
                    sx = (tx * 16 + lx - round(ax * f)) % n
                    sy = (ty * 16 + ly - round(ay * f)) % n
                    out[ty * 16 + ly, tx * 16 + lx] = idx[sy, sx]
    return out


def ring_mask(n=S) -> np.ndarray:
    m = np.zeros((n, n), bool)
    for k in range(n // 16):
        m[:, k * 16] = m[:, k * 16 + 15] = True
        m[k * 16, :] = m[k * 16 + 15, :] = True
    return m


def inner_ring_mask(n=S) -> np.ndarray:
    m = np.zeros((n, n), bool)
    for k in range(n // 16):
        for e in (1, 14):
            m[:, k * 16 + e] = True
            m[k * 16 + e, :] = True
    return m & ~ring_mask(n)


def border_mask(rng: random.Random, n=S, lo=1.2, hi=4.2) -> np.ndarray:
    """True where a variant takes the base set: a band along every tile edge whose inner limit wanders 1~4 px, so the
    hand-over from shared border to the variant's own detail is a jagged line, not a straight one."""
    y, x = np.mgrid[0:n, 0:n]
    lx, ly = x % 16, y % 16
    d = np.minimum(np.minimum(lx, 15 - lx), np.minimum(ly, 15 - ly)).astype(float)
    t = lo + (hi - lo) * (tnoise(rng, n, ks=(4, 6, 9), amps=(1, .7, .5)) * .5 + .5)
    return d < t


def force_borders(var: np.ndarray, base: np.ndarray, keep=(), rng: random.Random | None = None) -> np.ndarray:
    out = var.copy()
    m = border_mask(rng or random.Random(1), var.shape[0]) | ring_mask(var.shape[0])
    out[m] = base[m]
    seam_px = np.zeros_like(m)
    for dy, dx in ((0, 1), (1, 0), (0, -1), (-1, 0)):
        seam_px |= m != np.roll(m, (dy, dx), (0, 1))
    return deorphan(out, keep=keep, only=seam_px & ~ring_mask(var.shape[0]))


def make_sets(gen, seed: int, pal, warp=1.6, keep=(), roll=True, fixed_ring: np.ndarray | None = None):
    """gen(n, macro_rng, micro_rng, io) -> index map. Returns 4 index maps (64x64) sharing tile borders."""
    raw = [gen(S, random.Random(seed), random.Random(seed * 7 + 1 + k), k > 0) for k in range(NSETS)]
    if fixed_ring is not None:                     # every tile border = one fixed 16 px ring (grass tops)
        base = np.tile(fixed_ring, (T, T))
        sets = [force_borders(r, base, keep) for r in raw]
        return sets
    dy, dx = roll_for(raw[0], pal) if roll else (0, 0)
    raw = [np.roll(r, (dy, dx), (0, 1)) for r in raw]
    base = raw[0]
    sets = [base]
    for k in range(1, NSETS):
        v = warp_tiles(raw[k], random.Random(seed * 13 + k), warp) if warp else raw[k]
        sets.append(force_borders(v, base, keep, random.Random(seed * 17 + k)))
    return sets


# ---------------------------------------------------------------- the Java pickSet hash
M64 = (1 << 64) - 1


def pick_set(x: int, y: int, z: int, face: int, n: int = NSETS) -> int:
    """Same as PositionTiledBlockModel.pickSet (face: DOWN 0, UP 1, NORTH 2, SOUTH 3, WEST 4, EAST 5)."""
    h = ((x * 0x2F0F3A1B) ^ (y * 0x6C8E9CF5) ^ (z * 0x5BD1E995) ^ ((face + 1) * 0x9E3779B9)) & M64
    h ^= h >> 29
    h = (h * 0xBF58476D1CE4E5B9) & M64
    h ^= h >> 32
    if h >= 1 << 63:
        h -= 1 << 64
    return h % n


def tile_uv(face: int, x: int, y: int, z: int) -> tuple[int, int]:
    if face == 3:
        u, v = x, -y
    elif face == 2:
        u, v = -x, -y
    elif face == 5:
        u, v = -z, -y
    elif face == 4:
        u, v = z, -y
    elif face == 1:
        u, v = x, z
    else:
        u, v = x, -z
    return u % T, v % T


def face_tile(maps: list[Image.Image], face: int, x: int, y: int, z: int) -> Image.Image:
    u, v = tile_uv(face, x, y, z)
    k = pick_set(x, y, z, face, len(maps))
    return maps[k].crop((u * 16, v * 16, u * 16 + 16, v * 16 + 16))


# ---------------------------------------------------------------- scene painting (9x9 previews)
def wall(cols: int, rows: int, block_at, x0=0, y_top=80, z=0) -> Image.Image:
    """South-facing wall: block_at(x, y) -> list of 4 maps (or a 16 px image / None). y counts down from y_top."""
    im = Image.new('RGBA', (cols * 16, rows * 16), (40, 40, 48, 255))
    for r in range(rows):
        for c in range(cols):
            x, y = x0 + c, y_top - r
            m = block_at(x, y)
            if m is None:
                continue
            t = face_tile(m, 3, x, y, z) if isinstance(m, list) else m
            im.alpha_composite(t, (c * 16, r * 16))
    return im


def floor(cols: int, rows: int, block_at, y=64) -> Image.Image:
    """Top view (north up): block_at(x, z) -> 4 maps or a 16 px image."""
    im = Image.new('RGBA', (cols * 16, rows * 16), (40, 40, 48, 255))
    for r in range(rows):
        for c in range(cols):
            m = block_at(c, r)
            if m is None:
                continue
            t = face_tile(m, 1, c, y, r) if isinstance(m, list) else m
            im.alpha_composite(t, (c * 16, r * 16))
    return im


def sheet(panels, path: Path, lines=(), sc=2, cols=3):
    pw = max(p.width for _, p in panels) * sc + 16
    rows = [panels[i:i + cols] for i in range(0, len(panels), cols)]
    hh = sum(max(p.height for _, p in r) * sc + 28 for r in rows)
    out = Image.new('RGB', (pw * min(cols, len(panels)), hh + 17 * len(lines) + 12), (26, 26, 32))
    d = ImageDraw.Draw(out)
    d.font = FONT
    y = 0
    for r in rows:
        for j, (title, p) in enumerate(r):
            d.text((j * pw + 4, y + 4), title, fill=(255, 230, 120))
            out.paste(p.resize((p.width * sc, p.height * sc), Image.NEAREST).convert('RGB'), (j * pw, y + 22))
        y += max(p.height for _, p in r) * sc + 28
    for k, ln in enumerate(lines):
        d.text((6, y + 4 + 17 * k), ln, fill=(255, 140, 120) if ln.startswith('⚠') else (210, 210, 210))
    path.parent.mkdir(parents=True, exist_ok=True)
    out.save(path)


# ---------------------------------------------------------------- checks
LIMIT = 1.15


def pair_steps(L, horiz):
    return np.abs(np.diff(L, axis=1)).mean(axis=0) if horiz else np.abs(np.diff(L, axis=0)).mean(axis=1)


def seam(a: Image.Image, b: Image.Image, horiz=True) -> float:
    La, Lb = lum(a), lum(b)
    s = np.abs(La[:, -1] - Lb[:, 0]).mean() if horiz else np.abs(La[-1, :] - Lb[0, :]).mean()
    inner = np.concatenate([pair_steps(La, horiz), pair_steps(Lb, horiz)])
    return s / (np.percentile(inner, 90) + 1e-6)


def tile_grid_score(m: Image.Image) -> float:
    """How much the 16 px tile lines stand out inside one big map (1.0 = like any other line)."""
    L = lum(m)
    cols = np.abs(np.diff(L, axis=1, append=L[:, :1])).mean(axis=0)
    rows = np.abs(np.diff(L, axis=0, append=L[:1, :])).mean(axis=1)
    return max(cols[15::16].mean() / (cols.mean() + 1e-6), rows[15::16].mean() / (rows.mean() + 1e-6))


def flat_stats(im: Image.Image):
    a = np.array(im.convert('RGBA'))
    op = a[..., 3] > 128
    cols, n = np.unique(a[op][:, :3], axis=0, return_counts=True)
    return n.max() / n.sum(), len(cols)


def mixed(maps: list[Image.Image], rng: random.Random, tiles=8) -> Image.Image:
    """An 8x8-block patch where every block takes its connected tile from a random set (what the world shows)."""
    out = Image.new('RGBA', (tiles * 16, tiles * 16))
    for j in range(tiles):
        for i in range(tiles):
            m = maps[rng.randrange(len(maps))]
            u, v = i % T, j % T
            out.alpha_composite(m.crop((u * 16, v * 16, u * 16 + 16, v * 16 + 16)), (i * 16, j * 16))
    return out


def line_score(im: Image.Image) -> float:
    """Block lines (and one pixel either side) against the other 13 pixel offsets inside a block: the mean step at
    offset o is averaged over every block in the patch; the score is the strongest line offset divided by the strongest
    other offset, so a layered rock whose layers happen to be strong scores ~1, and a visible block grid scores > 1."""
    L = lum(im)
    cols = np.abs(np.diff(L, axis=1, append=L[:, :1])).mean(axis=0)
    rows = np.abs(np.diff(L, axis=0, append=L[:1, :])).mean(axis=1)
    sc = []
    for steps in (cols, rows):
        per = np.array([steps[o::16].mean() for o in range(16)])
        line = per[[14, 15, 0]].max()
        other = per[1:14].max() + 1e-6
        sc.append(line / other)
    return max(sc)


def check_block(name: str, maps: list[Image.Image], small: Image.Image | None = None, holes=False, designed=False) -> list[str]:
    """Big-map wrap seams; block lines in random mixes of the 4 sets (incl. the pixel just inside); colour spread."""
    lines = []
    wrap = max(max(seam(m, m, True), seam(m, m, False)) for m in maps)
    rng = random.Random(3)
    mix = max(line_score(mixed(maps, rng)) for _ in range(6))
    alone = max(line_score(mixed([m], rng)) for m in maps)
    mx, nc = max(flat_stats(m)[0] for m in maps), min(flat_stats(m)[1] for m in maps)
    lim_flat = 0.55 if holes else 0.40
    bad = (not designed and (wrap > LIMIT or mix > 1.15)) or mx > lim_flat or nc < 5
    lines.append(f'{"⚠" if bad else "ok":2} {name:26} 大圖環繞 {wrap:.2f}  隨機混組格線 {mix:.2f}（單組 {alone:.2f}）  最大單色 {mx:.0%}  色數 {nc}'
                 + ('（每格一個完整雕紋，外框是刻意的）' if designed else ''))
    if small is not None:
        h, v = seam(small, small, True), seam(small, small, False)
        mx, nc = flat_stats(small)
        flag = '⚠' if (max(h, v) > LIMIT and not designed) or mx > lim_flat + .05 else 'ok'
        lines.append(f'{flag:2}   └ 16 px 單張（物品／粒子） 左右 {h:.2f} 上下 {v:.2f} 最大單色 {mx:.0%} 色數 {nc}')
    return lines


def small_roll(im: Image.Image) -> Image.Image:
    """Shift a torus-painted 16 px texture so its own tile edge is not its strongest line."""
    a = np.array(im.convert('RGBA'))
    best = None
    for dy in range(16):
        for dx in range(16):
            r = np.roll(a, (dy, dx), (0, 1))
            ri = Image.fromarray(r, 'RGBA')
            sc = max(seam(ri, ri, True), seam(ri, ri, False)) + 0.001 * (dx + dy)
            if best is None or sc < best[0]:
                best = (sc, ri)
    return best[1]


# ---------------------------------------------------------------- files
class Writer:
    def __init__(self, backup: Path, dry: bool):
        self.backup, self.dry, self.written = backup, dry, []

    def _bk(self, path: Path):
        if path.exists():
            dst = self.backup / path.relative_to(A)
            if not dst.exists():
                dst.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(path, dst)

    def image(self, path: Path, im: Image.Image):
        self.written.append(path)
        if self.dry:
            return
        self._bk(path)
        path.parent.mkdir(parents=True, exist_ok=True)
        im.save(path)

    def json(self, path: Path, data: dict):
        self.written.append(path)
        if self.dry:
            return
        self._bk(path)
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')


FACES = ('down', 'up', 'north', 'south', 'west', 'east')
SLOT = {'down': 'bottom', 'up': 'top'}


def templates(w: Writer):
    """ctm/cube4_<i>: every face windowed (#side / #top / #bottom). ctm/grass4_<i>: top and bottom windowed, sides whole
    (grass sides keep their own 16 px textures). ctm/leaves4_<i>: cube4 with cutout."""
    for i in range(T * T):
        r, c = divmod(i, T)
        win = [c * 4, r * 4, c * 4 + 4, r * 4 + 4]
        for kind in ('cube4', 'grass4', 'leaves4'):
            faces = {}
            for f in FACES:
                uv = win if kind != 'grass4' or f in ('up', 'down') else [0, 0, 16, 16]
                faces[f] = {'uv': uv, 'texture': '#' + SLOT.get(f, 'side'), 'cullface': f}
            m = {'parent': 'minecraft:block/block', 'textures': {'particle': '#side'},
                 'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': faces}]}
            if kind == 'leaves4':
                m['render_type'] = 'minecraft:cutout'
            w.json(MODELS / 'ctm' / f'{kind}_{i}.json', m)


def ctm_state(template: str, maps: list[dict]) -> dict:
    return {'variants': {'': {'type': 'mcslime:position_tiled', 'size': T, 'template': f'mcslime:block/ctm/{template}',
                              'maps': maps}}}
