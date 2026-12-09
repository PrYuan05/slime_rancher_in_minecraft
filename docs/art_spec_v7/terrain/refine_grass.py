"""Other islands' grass blocks: less noise, top and side in step (user 2026-12-10).

Blocks: ember_grass, ember_teal_grass (Ember Valley), starlight_pink_grass, starlight_blue_grass (Starlight Strand),
plus ember_soil (the Ember grass blocks' bottom face).

What changes, keeping each texture's own colours and look:
- noise: the speckle (neighbouring pixels almost always differ) becomes 2-6 px clusters. Each texture keeps its
  palette (cut to <= 7 colours per material) and how much of each colour it uses; a pixel's tone now comes from
  its own value blended with its neighbours', so tones group. Then no lone pixels (deorphan) and short shared
  left-right runs (hshare), as in the Rainbow Fields pass.
- top <-> side: all four top edges share one edge line (picked from the top's own rows / columns for the softest
  seam), and the side's grass is the top folded over the edge (side row r = top row 15 - r), down to the depth the
  old side's grass hung to in that column; the lowest grass pixel goes one step darker where it sits on the soil.
  The soil / rock below keeps its own pixels (denoised on the soil palette).
Reads the untouched originals from sources/grass_original/ so reruns do not compound.
"""
import random
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.stdout.reconfigure(encoding='utf-8')
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import paint_rf_repaint as P  # noqa: E402
import paint_rf_connected as C  # noqa: E402

ROOT = HERE.parents[2]
TEX = ROOT / 'src/main/resources/assets/mcslime/textures/block'
SRC = HERE / 'sources/grass_original'
BACKUP = ROOT / '.texture_backups/2026-12-10_grass_refine'
N = 16
GRASS = {   # block: (top, side, bottom)
    'ember_grass': ('ember_grass_top', 'ember_grass_side', 'ember_soil'),
    'ember_teal_grass': ('ember_teal_grass_top', 'ember_teal_grass_side', 'ember_soil'),
    'starlight_pink_grass': ('starlight_pink_grass_top', 'starlight_pink_grass_side', 'ss_white_rock'),
    'starlight_blue_grass': ('starlight_blue_grass_top', 'starlight_blue_grass_side', 'ss_white_rock'),
}
COLOURS = 7
BLEND = 0.3           # share of the neighbourhood in a pixel's tone (0 = untouched speckle, 1 = pure blur)


def lum(a):
    return a[..., :3].astype(float) @ [.2126, .7152, .0722]


def src(name):
    p = SRC / f'{name}.png'
    if not p.exists():
        SRC.mkdir(parents=True, exist_ok=True)
        shutil.copy2(TEX / f'{name}.png', p)
    return np.array(Image.open(p).convert('RGBA'))


def palette(a, mask, n=COLOURS):
    px = a[mask][:, :3]
    q = Image.fromarray(px.reshape(1, -1, 3).astype(np.uint8), 'RGB').quantize(n, method=Image.Quantize.MEDIANCUT)
    pal = np.array(q.getpalette()[:3 * n]).reshape(-1, 3)
    used = np.unique(np.array(q).ravel())
    pal = pal[used]
    return pal[np.argsort(pal @ [.2126, .7152, .0722])]


def nearest(pal, c):
    return int(np.argmin(((pal - c[:3]) ** 2).sum(1)))


def denoise(a, mask, seed, wrap=True, n=COLOURS):
    """Tone clusters on the texture's own palette, same colour shares; only pixels in mask change."""
    pal = palette(a, mask, n)
    idx0 = np.zeros(a.shape[:2], int)
    for y, x in zip(*np.nonzero(mask)):
        idx0[y, x] = nearest(pal, a[y, x])
    L = lum(a)
    acc, cnt = np.zeros_like(L), np.zeros_like(L)
    for dy, dx, w in ((0, 0, 2), (1, 0, 1), (-1, 0, 1), (0, 1, 1.4), (0, -1, 1.4), (1, 1, .6), (1, -1, .6), (-1, 1, .6), (-1, -1, .6)):
        sh = np.roll(L, (dy, dx), (0, 1)) if wrap else np.roll(L, (dy, dx), (0, 1))
        m = np.roll(mask, (dy, dx), (0, 1))
        acc += sh * m * w
        cnt += m * w
    blur = acc / np.maximum(cnt, 1e-6)
    tone = (1 - BLEND) * L + BLEND * blur
    ys, xs = np.nonzero(mask)
    order = np.argsort(tone[ys, xs], kind='stable')
    counts = np.bincount(idx0[ys, xs], minlength=len(pal))
    ranks = np.repeat(np.arange(len(pal)), counts)          # same colour shares, assigned by blended tone
    idx = idx0.copy()
    idx[ys[order], xs[order]] = ranks
    rng = random.Random(seed)
    for _ in range(2):
        idx = P.deorphan(idx, mask=mask, wrap=wrap)
    idx = P.hshare(idx, rng, 0.15, mask=mask)
    idx = P.deorphan(idx, mask=mask, wrap=wrap)
    # user 2026-12-10: the clusters alone were too flat; lay the old speckle over them and take the middle tone
    # (ties go up or down at random), so the grain comes back at about half its old strength
    mid = idx0 + idx
    idx = np.where(mid % 2 == 0, mid // 2, mid // 2 + (np.array([[rng.random() < .5 for _ in range(mid.shape[1])] for _ in range(mid.shape[0])])))
    idx = break_patches(idx, mask, rng, wrap=wrap)
    out = a.copy()
    out[mask, :3] = pal[idx[mask]]
    return out, pal


MAX_PATCH = 5          # user 2026-12-10: no same-colour patch bigger than this (the light blue blobs)
VARIANT_SHIFTS = [(5, 9), (11, 3), (8, 13)]   # 3 random variants per grass block (user 2026-12-10)
FOLD_ROWS = 1          # side rows that are the top folded over the edge; below that, the side keeps its own grass


def break_patches(idx, mask, rng, maxc=MAX_PATCH, wrap=True):
    """Same-colour 4-connected patches larger than maxc: grow a compact core of maxc pixels from a random seed, and
    a random half of the remaining pixels moves one tone toward its differing neighbours; repeat until no patch
    is larger. Only pixels in mask move (edges forced for continuity stay)."""
    h, w = idx.shape
    top = int(idx.max())
    for _ in range(8):
        seen = np.zeros((h, w), bool)
        changed = False
        for y0 in range(h):
            for x0 in range(w):
                if seen[y0, x0]:
                    continue
                v = idx[y0, x0]
                comp, stack = [], [(y0, x0)]
                seen[y0, x0] = True
                while stack:
                    y, x = stack.pop()
                    comp.append((y, x))
                    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        yy, xx = y + dy, x + dx
                        if wrap:
                            yy %= h; xx %= w
                        elif not (0 <= yy < h and 0 <= xx < w):
                            continue
                        if not seen[yy, xx] and idx[yy, xx] == v:
                            seen[yy, xx] = True
                            stack.append((yy, xx))
                if len(comp) <= maxc:
                    continue
                cs = set(comp)
                seed = rng.choice(comp)
                keep, grow = {seed}, [seed]
                while grow and len(keep) < maxc:
                    y, x = grow.pop(0)
                    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        q = ((y + dy) % h, (x + dx) % w)
                        if q in cs and q not in keep and len(keep) < maxc:
                            keep.add(q); grow.append(q)
                for (y, x) in comp:
                    if (y, x) in keep or not mask[y, x] or rng.random() < .5:     # random half: no woven grid
                        continue
                    nb = [int(idx[(y + dy) % h, (x + dx) % w]) for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1))]
                    nb = [n for n in nb if n != v]
                    up = (np.mean(nb) > v) if nb else rng.random() < .5
                    nv = v + 1 if up else v - 1
                    if nv < 0 or nv > top:
                        nv = v - 1 if up else v + 1
                    idx[y, x] = nv
                    changed = True
        if not changed:
            break
    return idx


def unpatch(img, pal, rng):
    """break_patches on an RGBA image whose colours are on pal; the 1 px border is left as it is."""
    idx = np.array([[nearest(pal, img[y, x]) for x in range(N)] for y in range(N)])
    inner = np.zeros((N, N), bool)
    inner[1:-1, 1:-1] = True
    idx = break_patches(idx, inner, rng)
    out = img.copy()
    out[..., :3] = pal[idx]
    return out


def edge_score(a):
    L = lum(a)
    sh = np.abs(L[:, -1] - L[:, 0]).mean() / (np.percentile(np.abs(np.diff(L, axis=1)).mean(axis=0), 90) + 1e-6)
    sv = np.abs(L[-1] - L[0]).mean() / (np.percentile(np.abs(np.diff(L, axis=0)).mean(axis=1), 90) + 1e-6)
    return max(sh, sv)


def sync_edges(top):
    """One edge line on all four edges, picked from the top's own rows / columns."""
    cands = [top[i] for i in range(N)] + [top[:, i] for i in range(N)]
    cands += [c[::-1] for c in cands]
    def runs(line):                                       # longest same-colour run along the line
        best = cur = 1
        for i in range(1, len(line)):
            cur = cur + 1 if np.array_equal(line[i, :3], line[i - 1, :3]) else 1
            best = max(best, cur)
        return best
    # softest seam, but no long same-colour run along the shared edge (it would read as a frame on every block)
    return min((P._force_edges(top, c) for c in cands), key=lambda a: edge_score(a) + 0.25 * runs(a[N - 1]))


def grass_depth(side, top_pal, bot_pal):
    """Per column: how far the old side's grass hangs (pixels nearer the grass palette than the soil palette)."""
    depth = []
    for x in range(N):
        d = 0
        while d < N - 2:
            c = side[d, x, :3].astype(float)
            g = ((top_pal - c) ** 2).sum(1).min()
            s = ((bot_pal - c) ** 2).sum(1).min()
            if s < g:
                break
            d += 1
        depth.append(max(2, d))
    return depth


def build():
    out = {}
    soil_done = {}
    for k, (block, (tn, sn, bn)) in enumerate(GRASS.items()):
        top0, side0, bot0 = src(tn), src(sn), src(bn)
        top, tpal = denoise(top0, np.ones((N, N), bool), seed=100 + k)
        top = unpatch(sync_edges(top), tpal, random.Random(500 + k))
        variants = []
        for v, (dx, dy) in enumerate(VARIANT_SHIFTS, 1):
            # interior from the original top shifted, so each variant has its own grain; the 1 px border is the
            # base's (forced edge line), so any two variants side by side join as the base does with itself
            vt, _ = denoise(np.roll(top0, (dy, dx), (0, 1)), np.ones((N, N), bool), seed=100 + k + 10 * v)
            vt = np.array(Image.fromarray(vt, 'RGBA'))
            vt[..., :3] = tpal[[[nearest(tpal, vt[y, x]) for x in range(N)] for y in range(N)]]
            vt = np.array(C.share_border(Image.fromarray(top, 'RGBA'), Image.fromarray(vt, 'RGBA')))
            variants.append(unpatch(vt, tpal, random.Random(600 + k + 10 * v)))
        if bn == 'ember_soil' and bn not in soil_done:
            soil_done[bn], _ = denoise(bot0, np.ones((N, N), bool), seed=200)
            out[bn] = soil_done[bn]
        bpal = palette(soil_done.get(bn, bot0), np.ones((N, N), bool))
        depth = grass_depth(side0, palette(top0, np.ones((N, N), bool)), palette(bot0, np.ones((N, N), bool)))
        side = side0.copy()
        below = np.zeros((N, N), bool)
        for x in range(N):
            below[depth[x]:, x] = True
        # soil part: its own pixels, denoised on the soil palette (not wrapping into the grass)
        if bn == 'ember_soil':
            side_s, _ = denoise(side0, below, seed=300 + k, wrap=False)
            side[below] = side_s[below]
            for y, x in zip(*np.nonzero(below)):      # snap to the bottom face's palette so side and bottom agree
                side[y, x, :3] = bpal[nearest(bpal, side[y, x])]
        above = ~below

        def side_grass(dx, seed):
            """The side's own grass (rows under the fold): the original side's grass pixels, shifted dx for a
            variant, same treatment as the top, on the top's palette, big same-colour patches split."""
            srcg = np.roll(side0, dx, 1)
            g, _ = denoise(srcg, above, seed=seed, wrap=False)
            for y, x in zip(*np.nonzero(above)):
                g[y, x, :3] = tpal[nearest(tpal, g[y, x])]
            idx = np.array([[nearest(tpal, g[y, x]) for x in range(N)] for y in range(N)])
            free = above.copy()
            free[:FOLD_ROWS] = False
            free[:, 0] = free[:, N - 1] = False                  # outer columns: the base's, so neighbours join
            idx = break_patches(idx, free, random.Random(seed + 1), wrap=False)
            g[above, :3] = tpal[idx[above]]
            return g

        base_g = side_grass(0, 400 + k)

        def folded(t, dx, seed):
            sd = side.copy()
            g = base_g if dx == 0 else side_grass(dx, seed)
            for y, x in zip(*np.nonzero(above)):
                sd[y, x] = g[y, x] if 0 < x < N - 1 else base_g[y, x]
            for x in range(N):
                for r in range(min(FOLD_ROWS, depth[x])):
                    sd[r, x] = t[N - 1 - r, x]
                lip = depth[x] - 1
                if lip >= FOLD_ROWS:
                    j = nearest(tpal, sd[lip, x])
                    sd[lip, x, :3] = tpal[max(0, j - 1)]
            return sd
        out[tn], out[sn] = top, folded(top, 0, 0)
        for v, vt in enumerate(variants, 1):
            out[f'{tn}_v{v}'], out[f'{sn}_v{v}'] = vt, folded(vt, VARIANT_SHIFTS[v - 1][0], 700 + k + 10 * v)
        out[f'_depth_{block}'] = depth
    return out


def checks(out):
    bad = 0
    for block, (tn0, sn0, bn) in GRASS.items():
      for suf in ('', '_v1', '_v2', '_v3'):
        tn, sn = tn0 + suf, sn0 + suf
        top, side = lum(out[tn]), lum(out[sn])
        gaps = [np.abs(side[0] - e).mean() for e in (top[15], top[0][::-1], top[:, 15][::-1], top[:, 0])]
        h = edge_score(out[tn])
        flag = 'ok' if max(gaps) == 0 and h <= 1.15 else '⚠'
        bad += flag != 'ok'
        a = out[tn]
        diff = (np.any(a[:, 1:, :3] != a[:, :-1, :3], -1).mean() + np.any(a[1:, :, :3] != a[:-1, :, :3], -1).mean()) / 2
        a0 = src(tn0)
        diff0 = (np.any(a0[:, 1:, :3] != a0[:, :-1, :3], -1).mean() + np.any(a0[1:, :, :3] != a0[:-1, :, :3], -1).mean()) / 2
        print(f'{flag:2} {block + suf:25} 草頂↔側面 南{gaps[0]:.0f} 北{gaps[1]:.0f} 東{gaps[2]:.0f} 西{gaps[3]:.0f}  草頂接縫 {h:.2f}  '
              f'相鄰不同 {diff0:.0%}→{diff:.0%}  草皮深度 {out["_depth_" + block]}')
    print(f'== 問題：{bad} 項')


def save(out):
    BACKUP.mkdir(parents=True, exist_ok=True)
    for n, a in out.items():
        if n.startswith('_'):
            continue
        dst = TEX / f'{n}.png'
        if dst.exists() and not (BACKUP / dst.name).exists():
            shutil.copy2(dst, BACKUP / dst.name)
        Image.fromarray(a, 'RGBA').save(dst)


def variant_files():
    """<block>_v1..3 models (top_vk / side_vk / same bottom) and a blockstate picking base or a variant at random."""
    import json
    A = ROOT / 'src/main/resources/assets/mcslime'
    for block, (tn, sn, bn) in GRASS.items():
        for v in (1, 2, 3):
            m = {'parent': 'minecraft:block/cube_bottom_top',
                 'textures': {'top': f'mcslime:block/{tn}_v{v}', 'side': f'mcslime:block/{sn}_v{v}', 'bottom': f'mcslime:block/{bn}'}}
            (A / f'models/block/{block}_v{v}.json').write_text(json.dumps(m, indent=2) + chr(10), encoding='utf-8')
        bs = {'variants': {'': [{'model': f'mcslime:block/{block}'}] + [{'model': f'mcslime:block/{block}_v{v}'} for v in (1, 2, 3)]}}
        (A / f'blockstates/{block}.json').write_text(json.dumps(bs, indent=2) + chr(10), encoding='utf-8')


def preview(out):
    from PIL import ImageDraw, ImageFont
    font = ImageFont.truetype('C:/Windows/Fonts/msjh.ttc', 13)
    s = Image.new('RGBA', (4 * 330, 2 * 250 + 30), (30, 30, 30, 255))
    d = ImageDraw.Draw(s)
    for i, (block, (tn, sn, bn)) in enumerate(GRASS.items()):
        for row, (t, sd) in enumerate(((src(tn), src(sn)), (out[tn], out[sn]))):
            # a 3-wide strip: top row of blocks seen from the side + the tops above (unfolded), 2 blocks deep
            c = Image.new('RGBA', (48, 48))
            for x in range(3):
                c.paste(Image.fromarray(t, 'RGBA'), (x * 16, 0))
                c.paste(Image.fromarray(sd, 'RGBA'), (x * 16, 16))
                c.paste(Image.fromarray(src(bn) if bn != 'ember_soil' else (out.get(bn) if row else src(bn)), 'RGBA').crop((0, 0, 16, 16)), (x * 16, 32))
            x0, y0 = i * 330, 30 + row * 250
            s.paste(c.resize((240, 240), Image.NEAREST), (x0 + 10, y0))
            d.text((x0 + 256, y0 + 100), '前' if row == 0 else '後', fill=(255, 230, 120), font=font)
        d.text((i * 330 + 10, 6), block, fill=(255, 230, 120), font=font)
    s.save(ROOT / 'build/previews/grass_refine.png')


if __name__ == '__main__':
    o = build()
    checks(o)
    preview(o)
    if '--dry' not in sys.argv:
        save(o)
        variant_files()
