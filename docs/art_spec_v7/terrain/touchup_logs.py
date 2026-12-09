"""Light touch-up of the other 12 log sides (user 2026-12-10: "the originals are good, just refine them a little").

Each log keeps its own design and its own colours (no new colour is added). What changes:
- bark fibre: where vanilla oak_log has its darkest fissure pixels, the original pixel moves one step darker in its
  own palette; where oak has its brightest lip pixels, one step lighter. Only those ~20 % of pixels move, so the
  pattern stays but gains the vertical bark grain the flat areas lacked.
- seams: the big logs are shifted so their wrap lands on a quiet spot (edge_roll); the 6 px fruit trunks (only
  x 5..10 shows on all four faces) are shifted so the window's right column matches its left (trunk corner).
- palm keeps its horizontal rings (a real palm trunk feature): it gets only the fibre and seam pass.

Reads the untouched originals from sources/logs_original/ so reruns do not compound.
"""
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.stdout.reconfigure(encoding='utf-8')
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import paint_rf_repaint as P  # noqa: E402

ROOT = HERE.parents[2]
TEX = ROOT / 'src/main/resources/assets/mcslime/textures/block'
SRC = HERE / 'sources/logs_original'
BACKUP = ROOT / '.texture_backups/2026-12-10_log_touchup'
SRC_NAMES = None
THIN = ['kookadoba', 'mint_mango', 'phase_lemon', 'polaricherry', 'pomegranite', 'prickle_pear']
BIG = ['aurora_pine', 'ev_amber', 'ev_charwood', 'ev_palm', 'redwood', 'ss_puffball']
SRC_NAMES = set(THIN + BIG)
DARK_Q, LIGHT_Q = 0.13, 0.92          # oak luminance quantiles that move a pixel one step darker / lighter


def lum(a):
    return a[..., :3].astype(float) @ [.2126, .7152, .0722]


def touch(img: Image.Image, seed: int) -> Image.Image:
    a = np.array(img.convert('RGBA'))
    pal = sorted({tuple(c) for c in a[..., :3].reshape(-1, 3)}, key=lambda c: .2126 * c[0] + .7152 * c[1] + .0722 * c[2])
    oak = np.roll(np.array(P.vanilla('oak_log')), seed % 16, 1)        # a different oak column order per log
    L = lum(oak)
    dark, light = L <= np.quantile(L, DARK_Q), L >= np.quantile(L, LIGHT_Q)
    out = a.copy()
    lu = {c: .2126 * c[0] + .7152 * c[1] + .0722 * c[2] for c in pal}

    def step(c, d):
        # the closest colour (RGB) that is darker / lighter by 4..40 luminance: stays on the same ramp, so a
        # bark pixel never jumps into an accent such as charwood's red embers
        cand = [q for q in pal if 4 <= (lu[c] - lu[q]) * d <= 40]
        return min(cand, key=lambda q: sum((int(q[k]) - int(c[k])) ** 2 for k in range(3))) if cand else c
    for y in range(16):
        for x in range(16):
            c = tuple(a[y, x, :3])
            if dark[y, x] or light[y, x]:
                out[y, x, :3] = step(c, 1 if dark[y, x] else -1)
    return Image.fromarray(out, 'RGBA')


LIMIT = 1.0                            # a little under the 1.15 report limit, for margin
TOUCHED = {'ss_puffball'}               # user 2026-12-10: keep the touched-up puffball
VARIANT = {'aurora_pine'}              # ...the touched-up aurora pine becomes a rare random variant (_v1)


def seam_score(im, thin) -> float:
    a = lum(np.array(im))
    w = a[:, 5:11] if thin else a
    h = np.abs(w[:, -1] - w[:, 0]).mean() / np.percentile(np.abs(np.diff(w, axis=1)).mean(axis=0), 90)
    v = np.abs(w[-1] - w[0]).mean() / np.percentile(np.abs(np.diff(w, axis=0)).mean(axis=1), 90)
    return max(h, v)


def best_roll(im, thin):
    """The (dx, dy) shift with the quietest seams (thin trunks: the x 5..10 window's corner and stacking seam)."""
    a = np.array(im)
    return min(((dx, dy) for dx in range(16) for dy in range(16)),
               key=lambda d: seam_score(Image.fromarray(np.roll(a, d, (1, 0)), 'RGBA'), thin))


def roll(im, d):
    return Image.fromarray(np.roll(np.array(im), d, (1, 0)), 'RGBA')


def bridge_corner(im):
    """Thin trunk whose pattern runs sideways (stripes): no shift makes column 10 meet column 5. Rows where they
    differ take column 5's pixel in column 10, so the stripe runs on round the corner; the rest of the design stays."""
    a = np.array(im)
    L = lum(a)
    for y in range(16):
        if abs(L[y, 10] - L[y, 5]) > 12:
            a[y, 10] = a[y, 5]
    return Image.fromarray(a, 'RGBA')


def build():
    """Original pixels for every log except TOUCHED (shifted only when a seam fails; thin striped trunks get their
    corner column bridged). VARIANT logs also get the touched-up version as '<name>_v1', shifted the same way and
    with the main texture's 1 px border, so a v1 log stacked on a main one joins seamlessly."""
    out = {}
    for k, n in enumerate(THIN + BIG):
        thin = n in THIN
        orig = Image.open(SRC / f'{n}_log.png').convert('RGBA')
        touched = touch(orig, seed=k * 5 + 3)
        im = touched if n in TOUCHED else orig
        d = (0, 0) if seam_score(im, thin) <= LIMIT else best_roll(im, thin)
        im = roll(im, d)
        if thin and seam_score(im, thin) > LIMIT:
            im = bridge_corner(im)
        out[n] = im
        if n in VARIANT:
            v = np.array(roll(touched, d))
            m = np.array(im)
            v[0], v[-1], v[:, 0], v[:, -1] = m[0], m[-1], m[:, 0], m[:, -1]
            out[n + '_v1'] = Image.fromarray(v, 'RGBA')
    return out


def seams(out):
    def s(im, horiz):
        a = lum(np.array(im))
        if horiz:
            inner = np.percentile(np.abs(np.diff(a, axis=1)).mean(axis=0), 90)
            return np.abs(a[:, -1] - a[:, 0]).mean() / inner
        inner = np.percentile(np.abs(np.diff(a, axis=0)).mean(axis=1), 90)
        return np.abs(a[-1] - a[0]).mean() / inner
    bad = 0
    for n, im in out.items():
        w = im.crop((5, 0, 11, 16)) if n.removesuffix('_v1') in THIN else im
        h, v = s(w, True), s(w, False)
        flag = '⚠' if max(h, v) > 1.15 else 'ok'
        bad += flag != 'ok'
        same = n in SRC_NAMES and np.array_equal(np.array(im), np.array(Image.open(SRC / f"{n}_log.png").convert("RGBA")))
        print(f'{flag:2} {n:16} {"轉角" if n in THIN else "左右"} {h:.2f}  上下 {v:.2f}  {"原圖不動" if same else "已改／已移位"}')
    print(f'== 接縫明顯：{bad} 項（門檻 1.15）')


def save(out):
    BACKUP.mkdir(parents=True, exist_ok=True)
    for n, im in out.items():
        dst = TEX / f'{n}_log.png' if not n.endswith('_v1') else TEX / f"{n.removesuffix('_v1')}_log_v1.png"
        if dst.exists() and not (BACKUP / dst.name).exists():
            shutil.copy2(dst, BACKUP / dst.name)
        im.save(dst)


VARIANT_WEIGHT = (4, 1)                # main : v1 -> the touched-up look shows on about 1 log in 5


def variant_files():
    """'<name>_log_v1' model and a weighted blockstate for each VARIANT log (all three axes)."""
    import json
    NL = chr(10)
    A = ROOT / 'src/main/resources/assets/mcslime'
    for n in VARIANT:
        model = {'parent': 'minecraft:block/cube_column',
                 'textures': {'end': f'mcslime:block/{n}_log_top', 'side': f'mcslime:block/{n}_log_v1'}}
        (A / f'models/block/{n}_log_v1.json').write_text(json.dumps(model, indent=2) + NL, encoding='utf-8')
        rot = {'axis=x': {'x': 90, 'y': 90}, 'axis=y': {}, 'axis=z': {'x': 90}}
        bs = {'variants': {k: [dict(model=f'mcslime:block/{n}_log{suf}', weight=w, **r)
                               for suf, w in (('', VARIANT_WEIGHT[0]), ('_v1', VARIANT_WEIGHT[1]))]
                           for k, r in rot.items()}}
        (A / f'blockstates/{n}_log.json').write_text(json.dumps(bs, indent=2) + NL, encoding='utf-8')


if __name__ == '__main__':
    o = build()
    seams(o)
    if '--dry' not in sys.argv:
        save(o)
        variant_files()
