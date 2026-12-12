"""Dream Land ground: dream_soil and dream_grass_block (top + side), four variants each, with vanilla dirt's grain.

Material Brief
1. Identity: the lilac topsoil of the Grey Labyrinth's Dream Land islands (SR2 Dream Land: violet meadows on floating
   islands). Soil under the grass and in the island tops; the grass is the violet meadow turf over it.
2. Physical: soft, crumbly, matte loam. Narrow value span (vanilla dirt: Lum 0.26-0.56), no specular, texture made of
   1-3 px specks of lighter and darker crumbs plus a few small grey-lilac pebbles; the turf is a fine speckled mat.
3. Real-world analogue: dark humus / loam (crumb structure, scattered grit) tinted like lavender-field soil;
   the turf like a dense creeping-thyme / heather mat seen from above.
4. Vanilla anchor: block/dirt.png (speck ratios 15% light / 27% mid-light / 42% base / 13% dark / 3% pebble,
   clusters of 1-3 px, ~8% single pixels) and block/grass_block_side.png (3-row grass cap with 1-2 px drips);
   block/grass_block_top.png for the fine 1-2 px turf noise. Structure follows them; the palette is lilac, hue-shifted
   (lights toward pink, darks toward deep indigo).

Writes (backups of the old files are in .texture_backups/2026-12-12_dream_soil_grain/):
  dream_soil[_v1.._v3].png, dream_grass_block_top[_v1.._v3].png, dream_grass_block_side[_v1.._v3].png
and the review preview docs/art_spec_v7/labyrinth_l3/dream_ground_preview.png (each variant + a 3x3 mixed tiling).
"""
import colorsys
import os
import random
import sys

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..', '..'))
TEX = os.path.join(ROOT, 'src', 'main', 'resources', 'assets', 'mcslime', 'textures', 'block')
N = 16


def hsv(h, s, v):
    r, g, b = colorsys.hsv_to_rgb(h / 360, s / 100, v / 100)
    return round(r * 255), round(g * 255), round(b * 255)


# soil: dirt-like value steps (72/59/48/35 in vanilla), lights toward pink, darks toward indigo
SOIL = {
    'light': hsv(300, 25, 56),
    'mlight': hsv(291, 28, 50),
    'base': hsv(284, 31, 45),
    'mdark': hsv(276, 33, 40),   # micro-texture buffer step
    'dark': hsv(266, 36, 34),
    'peb_l': hsv(296, 18, 55),
    'peb_d': hsv(270, 26, 38),
}
# turf: the existing grass hues (293 -> 259), finer noise
GRASS = [hsv(300, 46, 90), hsv(292, 51, 84), hsv(286, 55, 78), hsv(280, 59, 72), hsv(273, 61, 65), hsv(264, 64, 57)]
GRASS_EDGE = (0x50, 0x33, 0x90)   # underside row of the side overhang: the original top's two darkest steps
GRASS_EDGE2 = (0x72, 0x3F, 0xA6)


def wrap(x, y):
    return x % N, y % N


def blob(rng, size):
    """A 1-3 px crumb: random walk of orthogonal steps."""
    pts = [(0, 0)]
    while len(pts) < size:
        x, y = rng.choice(pts)
        dx, dy = rng.choice([(1, 0), (-1, 0), (0, 1), (0, 1), (1, 0)])
        if (x + dx, y + dy) not in pts:
            pts.append((x + dx, y + dy))
    return pts


def scatter(grid, rng, key, count, sizes, keep=()):
    placed, tries = 0, 0
    while placed < count and tries < 4000:
        tries += 1
        ox, oy = rng.randrange(N), rng.randrange(N)
        pts = [wrap(ox + x, oy + y) for x, y in blob(rng, rng.choice(sizes))]
        if any(grid[y][x] in keep for x, y in pts):
            continue
        for x, y in pts:
            if grid[y][x] != key:
                grid[y][x] = key
                placed += 1
    return grid


def break_flats(grid, rng, flat_key, keys):
    """No 3x3 window of one colour: drop a crumb in the middle of any."""
    for _ in range(3):
        for y in range(N):
            for x in range(N):
                win = {grid[(y + j) % N][(x + i) % N] for i in range(3) for j in range(3)}
                if win == {flat_key}:
                    grid[(y + 1) % N][(x + 1) % N] = rng.choice(keys)
    return grid


def patches(rng):
    """Tileable low-frequency value noise in 0..1 (a 4x4 lattice, smoothly interpolated, wrapping)."""
    L = 4
    lat = [[rng.random() for _ in range(L)] for _ in range(L)]
    def sm(t):
        return t * t * (3 - 2 * t)
    out = []
    for y in range(N):
        row = []
        for x in range(N):
            fx, fy = x / N * L, y / N * L
            ix, iy = int(fx), int(fy)
            tx, ty = sm(fx - ix), sm(fy - iy)
            a, b = lat[iy % L][ix % L], lat[iy % L][(ix + 1) % L]
            c, d = lat[(iy + 1) % L][ix % L], lat[(iy + 1) % L][(ix + 1) % L]
            row.append((a * (1 - tx) + b * tx) * (1 - ty) + (c * (1 - tx) + d * tx) * ty)
        out.append(row)
    return out


def soil(seed):
    rng = random.Random(seed)
    # soft 5-8 px patches first (the old dream soil's look), then dirt's 1-3 px crumbs over them
    field = patches(rng)
    g = [['mlight' if field[y][x] > 0.6 else 'mdark' if field[y][x] < 0.4 else 'base' for x in range(N)] for y in range(N)]
    total = N * N
    scatter(g, rng, 'light', int(total * 0.07), [1, 2, 2, 3], keep=('dark',))
    scatter(g, rng, 'dark', int(total * 0.07), [1, 2, 2], keep=('light',))
    scatter(g, rng, 'mlight', int(total * 0.06), [1, 2], keep=('light', 'dark'))
    scatter(g, rng, 'mdark', int(total * 0.06), [1, 2], keep=('light', 'dark'))
    # 1-2 pebbles: a light grit pixel or two with its shadow below
    for _ in range(rng.choice([1, 2])):
        x, y = rng.randrange(N), rng.randrange(N)
        g[y][x] = 'peb_l'
        if rng.random() < 0.6:
            g[y][(x + 1) % N] = 'peb_l'
            g[(y + 1) % N][(x + 1) % N] = 'peb_d'
        g[(y + 1) % N][x] = 'peb_d'
    break_flats(g, rng, 'base', ['mlight', 'mdark'])
    return g


def grass_top(seed):
    rng = random.Random(seed)
    g = [[2] * N for _ in range(N)]
    total = N * N
    for k, share in ((3, 0.24), (1, 0.20), (4, 0.13), (0, 0.09), (5, 0.06)):
        scatter(g, rng, k, int(total * share), [1, 1, 2, 2, 3])
    break_flats(g, rng, 2, [1, 3])
    return g


def side(seed, soil_grid, top_img):
    """Grass cap 3-4 rows cut from the matching original grass top, per-variant drips of 1-2 px, the underside row
    darker; soil below."""
    rng = random.Random(seed)
    depth = [rng.choice([3, 3, 4]) for _ in range(N)]
    for _ in range(rng.choice([3, 4, 5])):            # drips
        x = rng.randrange(N)
        depth[x] += rng.choice([1, 1, 2])
        if rng.random() < 0.5:
            depth[(x + 1) % N] = max(depth[(x + 1) % N], depth[x] - 1)
    img = Image.new('RGBA', (N, N))
    for y in range(N):
        for x in range(N):
            if y < depth[x] - 1:
                c = top_img.getpixel((x, (y + 5) % N))[:3]
            elif y == depth[x] - 1:
                c = GRASS_EDGE2 if rng.random() < 0.6 else GRASS_EDGE
            else:
                c = SOIL[soil_grid[y][x]]
            img.putpixel((x, y), c + (255,))
    return img


def render(grid, pal):
    img = Image.new('RGBA', (N, N))
    for y in range(N):
        for x in range(N):
            k = grid[y][x]
            img.putpixel((x, y), (pal[k] if isinstance(pal, dict) else pal[k]) + (255,))
    return img


def main():
    force = '--force' in sys.argv
    suffix = ['', '_v1', '_v2', '_v3']
    tops = ['', '_v1', '_v2', '']             # the three original grass tops
    out = {}
    for i, s in enumerate(suffix):
        out['dream_soil' + s] = render(soil(9100 + i * 17), SOIL)
        top = Image.open(os.path.join(TEX, 'dream_grass_block_top' + tops[i] + '.png')).convert('RGBA')
        out['dream_grass_block_top' + s] = top
        out['dream_grass_block_side' + s] = side(9500 + i * 29, soil(9700 + i * 13), top.rotate(90 * i))
    backup = os.path.join(ROOT, '.texture_backups', '2026-12-12_dream_soil_grain')
    for name, img in out.items():
        if name.startswith('dream_grass_block_top'):
            continue
        p = os.path.join(TEX, name + '.png')
        if os.path.exists(p) and not force and not os.path.exists(os.path.join(backup, name + '.png')):
            print('skip (exists, not backed up):', name)
            continue
        img.save(p)
        print('wrote', name)
    # preview: each variant x8, then a 3x3 mixed tiling of soil, top and side
    S = 8
    rows = [['dream_soil' + s for s in suffix], ['dream_grass_block_top' + s for s in suffix],
            ['dream_grass_block_side' + s for s in suffix]]
    prev = Image.new('RGBA', (4 * N * S + 16 * 3 + 3 * N * 3 * 4 + 16, 3 * (N * S + 16)), (34, 28, 44, 255))
    rng = random.Random(1)
    for r, names in enumerate(rows):
        y0 = r * (N * S + 16)
        for c, n in enumerate(names):
            prev.paste(out[n].resize((N * S, N * S), Image.NEAREST), (c * (N * S + 16), y0))
        tile = Image.new('RGBA', (N * 3, N * 3))
        for ty in range(3):
            for tx in range(3):
                t = out[rng.choice(names)]
                if r < 2:
                    t = t.rotate(90 * rng.randrange(4))
                tile.paste(t, (tx * N, ty * N))
        prev.paste(tile.resize((N * 3 * 4, N * 3 * 4), Image.NEAREST), (4 * (N * S + 16), y0))
    prev.save(os.path.join(os.path.dirname(__file__), 'dream_ground_preview.png'))
    print('preview written')


if __name__ == '__main__':
    main()
