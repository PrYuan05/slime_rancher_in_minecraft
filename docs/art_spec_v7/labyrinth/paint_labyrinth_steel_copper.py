"""Labyrinth steel plates, sky copper band, brass, gilded brick and bronze, as seamless 128 px sheets over 8x8 blocks (position_tiled, cube8).

User 2026-12-21: 「主要是連續啦然後做一點材質變化」 ("看起來很雜"). Same colours as before; the structure is new:
large plates with few seams and rivets only at plate corners, plus soft low-frequency wear (clustered, never noise).
Every pattern repeats at 128 px, so the sheet wraps on both axes.
The sky copper band in the game is painted by build_sky_bronze.py since 2026-12-25: do not copy this script's labyrinth_sky_copper_band*.png over it.
The bronze blocks are painted by bronze_set/build_bronze_blocks.py since 2026-12-29: labyrinth_brass_block_ctm, gilded_labyrinth_brick_ctm and labyrinth_bronze_ctm of this script stay out too.

    python -I paint_labyrinth_steel_copper.py <out dir>
"""
import math
import random
import sys
from pathlib import Path
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from materials import tones  # noqa: E402

N = 128


def hexc(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def wrap_noise(seed, cells):
    """Smooth value noise over N x N that wraps (lattice of `cells` per side)."""
    rng = random.Random(seed)
    lat = [[rng.random() for _ in range(cells)] for _ in range(cells)]
    s = N / cells
    out = [[0.0] * N for _ in range(N)]
    for y in range(N):
        for x in range(N):
            gx, gy = x / s, y / s
            x0, y0 = int(gx) % cells, int(gy) % cells
            fx, fy = gx - int(gx), gy - int(gy)
            fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
            a = lat[y0][x0] + (lat[y0][(x0 + 1) % cells] - lat[y0][x0]) * fx
            b = lat[(y0 + 1) % cells][x0] + (lat[(y0 + 1) % cells][(x0 + 1) % cells] - lat[(y0 + 1) % cells][x0]) * fx
            out[y][x] = a + (b - a) * fy
    return out


def wear(seed):
    """Low-frequency wear 0..1: broad patches plus a finer layer, both wrapping."""
    a, b = wrap_noise(seed, 4), wrap_noise(seed + 1, 16)
    return [[0.7 * a[y][x] + 0.3 * b[y][x] for x in range(N)] for y in range(N)]


def tone(seed, key, weights):
    """A plate's own tone: picked once per plate (stable, wraps with the sheet)."""
    r = random.Random((seed * 1000003 + key[0] * 7919 + key[1] * 104729)).random()
    acc = 0.0
    for k, w in weights:
        acc += w
        if r < acc:
            return k
    return weights[-1][0]


def streaks(img, seed, rows_light, rows_dark, density, run=(5, 14), plate=None):
    """Brushed-metal streaks: short horizontal runs one step lighter/darker, inside plates only."""
    rng = random.Random(seed)
    px = img.load()
    for _ in range(int(N * N * density / 10)):
        x, y, n = rng.randrange(N), rng.randrange(N), rng.randint(*run)
        up = rng.random() < 0.5
        for i in range(n):
            q = ((x + i) % N, y)
            if plate and not plate(*q):
                break
            c = px[q]
            m = (rows_light if up else rows_dark).get(c)
            if m:
                px[q] = m


def steel():
    P = {k: hexc(v) for k, v in zip(('seam', 'deep', 'low', 'base', 'mid', 'edge', 'rivet'), tones('steel')[1:])}           # materials.json
    W, H = 64, 32   # a plate is 4 x 2 blocks; rows staggered by half a plate
    wr = wear(21)
    img = Image.new('RGB', (N, N))
    px = img.load()

    def local(x, y):
        row = y // H
        sx = (x + (W // 2) * (row % 2)) % N
        return sx % W, y % H

    def plate_id(x, y):
        row = y // H
        return row, ((x + (W // 2) * (row % 2)) % N) // W

    lift = {P['low']: P['base'], P['base']: P['mid'], P['mid']: P['edge']}
    for y in range(N):
        for x in range(N):
            lx, ly = local(x, y)
            w = wr[y][x]
            c = tone(1, plate_id(x, y), [(P['base'], 0.5), (P['low'], 0.25), (P['mid'], 0.25)])
            if w > 0.74:
                c = lift[c]   # a few worn, brighter spots
            if ly == H - 1 or lx == W - 1:
                c = P['seam']
            elif ly == 0 or lx == 0:
                c = P['edge']
            elif ly == H - 2 or lx == W - 2:
                c = P['deep']
            px[x, y] = c
    streaks(img, 5, {P['base']: P['mid'], P['low']: P['base']}, {P['base']: P['low'], P['mid']: P['base']}, 0.25,
            plate=lambda x, y: 1 < local(x, y)[0] < W - 2 and 1 < local(x, y)[1] < H - 2)
    for y in range(N):   # rivets 3 px in from each plate corner: a lit head over a shadow
        for x in range(N):
            lx, ly = local(x, y)
            if lx in (3, W - 5) and ly in (3, H - 5):
                px[x, y] = P['rivet']
                px[(x + 1) % N, y] = P['edge']
                px[x, (y + 1) % N] = P['deep']
                px[(x + 1) % N, (y + 1) % N] = P['deep']
    return img


def copper_side():
    P = {k: hexc(v) for k, v in dict(hi='#ebd5c7', lip='#d9b7ab', base='#c39a92', b2='#bd918c', low='#b68885',
                                      groove='#a17074', dark='#8c5f67').items()}
    wr = wear(33)
    img = Image.new('RGB', (N, N))
    px = img.load()
    J = 64   # a joint every 4 blocks along the band, staggered by 2 blocks per block row

    def joint(x, y):
        return (x + 32 * ((y // 16) % 2)) % J

    for y in range(N):
        for x in range(N):
            ly, w = y % 16, wr[y][x]
            c = tone(2, (y // 16, ((x + 32 * ((y // 16) % 2)) % N) // J), [(P['b2'], 0.5), (P['base'], 0.3), (P['low'], 0.2)])
            if w > 0.8:
                c = {P['low']: P['b2'], P['b2']: P['base'], P['base']: P['base']}[c]
            if ly == 0:
                c = P['hi']
            elif ly == 1:
                c = P['lip']
            elif ly == 14:
                c = P['groove']
            elif ly == 15:
                c = P['dark']
            j = joint(x, y)
            if 1 < ly < 14 and j == 0:
                c = P['groove']
            elif 1 < ly < 14 and j == 1:
                c = P['lip']
            px[x, y] = c
    streaks(img, 9, {P['b2']: P['base'], P['low']: P['b2']}, {P['base']: P['b2'], P['b2']: P['low']}, 0.18,
            plate=lambda x, y: 2 < y % 16 < 13 and joint(x, y) > 1)
    return img


def copper_top():
    P = {k: hexc(v) for k, v in dict(hi='#ebd7c7', base='#debdaf', mid='#cfa59b', low='#bf8e8a', seam='#ab787c').items()}
    wr = wear(47)
    img = Image.new('RGB', (N, N))
    px = img.load()
    S = 64   # 4 x 4-block plates
    for y in range(N):
        for x in range(N):
            lx, ly, w = x % S, y % S, wr[y][x]
            c = tone(3, (y // S, x // S), [(P['base'], 0.6), (P['mid'], 0.4)])
            if w > 0.8 and c == P['mid']:
                c = P['base']   # a worn, lighter spot on the darker plates only
            if lx == S - 1 or ly == S - 1:
                c = P['seam']
            elif lx == 0 or ly == 0:
                c = P['hi']
            elif lx == S - 2 or ly == S - 2:
                c = P['low']
            px[x, y] = c
    streaks(img, 13, {P['mid']: P['base']}, {P['base']: P['mid']}, 0.12,
            plate=lambda x, y: 0 < x % S < S - 2 and 0 < y % S < S - 2)
    return img


def brass():
    """Brass courses two blocks high: a bright rolled lip on top, the darker body, a dark foot with a little verdigris;
    a joint every 4 blocks, staggered by 2 each course; each segment its own tone."""
    P = {k: hexc(v) for k, v in dict(hl='#f7e6b2', lip='#e6c081', top='#d1a264', top2='#c7945a', body='#ad7849',
                                      body2='#a36c41', foot='#804930', ver='#4b756d', ver2='#729e91').items()}
    wr = wear(61)
    img = Image.new('RGB', (N, N))
    px = img.load()

    def seg(x, y):
        c = y // 32
        return c, ((x + 32 * (c % 2)) % N) // 64, (x + 32 * (c % 2)) % 64

    for y in range(N):
        for x in range(N):
            ly = y % 32
            c, k, j = seg(x, y)
            body = tone(4, (c, k), [(P['body'], 0.55), (P['body2'], 0.45)])
            if ly == 0:
                col = P['hl']
            elif ly < 3:
                col = P['lip']
            elif ly < 7:
                col = P['top'] if wr[y][x] < 0.7 else P['top2']
            elif ly < 30:
                col = body if wr[y][x] < 0.86 else P['top2']
            else:
                col = P['foot']
            if j == 0 and 0 < ly < 30:
                col = P['foot']
            elif j == 1 and 2 < ly < 30:
                col = P['top2']
            px[x, y] = col
    rng = random.Random(7)   # verdigris: a few short drips down from the foot of a course
    for _ in range(10):
        x, c = rng.randrange(N), rng.randrange(4)
        for d in range(rng.randint(2, 5)):
            px[x, (c * 32 + 30 + d) % N] = P['ver'] if d < 2 else P['ver2']
    streaks(img, 17, {P['body2']: P['body'], P['body']: P['top2']}, {P['body']: P['body2']}, 0.08,
            plate=lambda x, y: 7 < y % 32 < 29 and seg(x, y)[2] > 1)
    return img


def gilded():
    """Lilac stone courses (bricks two blocks long, staggered) under a gold inlay band, two blocks to a repeat."""
    P = {k: hexc(v) for k, v in dict(st_hi='#b9aec8', st='#a79fb9', st2='#9590aa', st_lo='#86829a', mortar='#78748b',
                                      g_hi='#f5e473', g_hi2='#f5d361', g='#dfae47', g2='#c78738', g_lo='#b0642d').items()}
    wr = wear(71)
    img = Image.new('RGB', (N, N))
    px = img.load()
    for y in range(N):
        for x in range(N):
            ly = y % 32
            if ly < 24:   # two stone courses of 12
                cy = ly // 12
                row = (y // 32) * 2 + cy
                bx = (x + 16 * (row % 2)) % N
                lx, lyy = bx % 32, ly % 12
                col = tone(5, (row, bx // 32), [(P['st'], 0.5), (P['st2'], 0.35), (P['st_hi'], 0.15)])
                if lyy == 11 or lx == 31:
                    col = P['mortar']
                elif lyy == 0:
                    col = P['st_hi']
                elif lyy == 10 or lx == 30:
                    col = P['st_lo']
            else:         # the gold band
                gy = ly - 24
                col = [P['g_lo'], P['g_hi2'], P['g'], P['g'], P['g2'], P['g2'], P['g_lo'], P['mortar']][gy]
                if gy in (2, 3) and wr[y][x] > 0.72:
                    col = P['g_hi']
            px[x, y] = col
    return img


def bronze():
    """Bronze plates 4 x 4 blocks, a lit and a shaded bevel, rivets every block along the edges, each plate its own tone."""
    P = {k: hexc(v) for k, v in dict(hl='#a98762', hi='#8e6c52', b2='#7c5c4a', base='#705144', lo='#5f423c',
                                      seam='#4e3436').items()}
    wr = wear(81)
    img = Image.new('RGB', (N, N))
    px = img.load()
    S = 64
    for y in range(N):
        for x in range(N):
            lx, ly = x % S, y % S
            col = tone(6, (y // S, x // S), [(P['base'], 0.5), (P['b2'], 0.3), (P['lo'], 0.2)])
            if wr[y][x] > 0.8:
                col = {P['lo']: P['base'], P['base']: P['b2'], P['b2']: P['hi']}[col]
            if lx == S - 1 or ly == S - 1:
                col = P['seam']
            elif lx == 0 or ly == 0:
                col = P['hi']
            elif lx == S - 2 or ly == S - 2:
                col = P['lo']
            px[x, y] = col
    for y in range(N):
        for x in range(N):
            lx, ly = x % S, y % S
            if (ly in (3, S - 5) and lx % 16 == 7) or (lx in (3, S - 5) and ly % 16 == 7):
                px[x, y] = P['hl']
                px[(x + 1) % N, (y + 1) % N] = P['seam']
    streaks(img, 19, {P['base']: P['b2']}, {P['base']: P['lo']}, 0.12,
            plate=lambda x, y: 4 < x % S < S - 6 and 4 < y % S < S - 6)
    return img


def cool(h, k=0.85, lift=0, tint=(-2, 0, 5)):
    """Pull a colour towards neutral grey (k of the way), lift it, then add a faint cool lavender tint:
    SR2's Sky stone in daylight is a cool pale grey-white, not pink (sky_material_table.md, 2026-12-21)."""
    r, g, b = hexc(h)
    l = 0.3 * r + 0.59 * g + 0.11 * b
    return tuple(max(0, min(255, round(c + (l - c) * k) + lift + t)) for c, t in zip((r, g, b), tint))


def _sky_smooth_palette():
    return {k: cool(v, lift=6) for k, v in dict(hl='#f0d2d2', hi='#e7c9ce', a='#dec0c9', b='#d5b7c4', c='#ccaebd',
                                                seam='#bfa2b3').items()}


def sky_smooth():
    """The Sky's smooth stone: large slabs 4 x 2 blocks, staggered, with only faint seams and gentle tone shifts
    (no speckle). User 2026-12-21: 「smooth石也要有連接」."""
    P = _sky_smooth_palette()
    wr = wear(91)
    img = Image.new('RGB', (N, N))
    px = img.load()
    W, H = 64, 32
    for y in range(N):
        for x in range(N):
            row = y // H
            sx = (x + 32 * (row % 2)) % N
            lx, ly = sx % W, y % H
            col = tone(7, (row, sx // W), [(P['b'], 0.45), (P['a'], 0.35), (P['c'], 0.2)])
            if wr[y][x] > 0.8:
                col = {P['c']: P['b'], P['b']: P['a'], P['a']: P['hi']}[col]   # soft lighter clouds, one step
            if ly == H - 1 or lx == W - 1:
                col = P['seam']
            elif ly == 0:
                col = P['hi'] if col != P['hi'] else P['hl']
            px[x, y] = col
    return img


def sky_smooth_16():
    """16 x 16 companion to sky_smooth_ctm (slab, stairs, wall, keystone, voussoir, arch inner, item):
    exact same cool pale grey-white palette and seam recipe as sky_smooth_ctm (top hi, right/bottom faint seam),
    plus soft organic horizontal mineral clouds (no diagonal banding, no single-pixel noise, no warm/pink drift)."""
    P = _sky_smooth_palette()
    # 5-tone subset from sky_smooth_ctm (hi, a, b, c, seam) keeps identical average value/hue and <=4 narrow steps
    grid = [
        "hhhhhhhhhhhhhhhc",
        "aaaabbbaaaabbbcs",
        "aabbbccbaabbbbcs",
        "abbbccbbbaababcs",
        "bbbccbbbaaaabbcs",
        "abbbbaabbbccabcs",
        "aabbaabbbcccbbcs",
        "bbbaabbbccbbcbcs",
        "bbaaaabbbbbccbcs",
        "bbbccbbbaabbbbcs",
        "abbccbbbaabccbcs",
        "abbbbccbbccbabcs",
        "bbccbbccbbbaabcs",
        "bccbbbbccbbbaccs",
        "bcccbbbccccbcccs",
        "csssssssssssssss",
    ]
    lut = {'h': P['hi'], 'a': P['a'], 'b': P['b'], 'c': P['c'], 's': P['seam']}
    img = Image.new('RGB', (16, 16))
    px = img.load()
    for y in range(16):
        for x in range(16):
            px[x, y] = lut[grid[y][x]]
    return img


def sky_coursing():
    """The Sky's coursed stone: blocks 2 x 1 block (32 x 16 px), staggered by half, mortar as dark across the vertical
    joints as along the beds; greyer than before, granular stone grain in small clusters (no lengthwise lines).
    User 2026-12-21: it read as wood -> 「砌石也改」."""
    def grey(h, k=0.6):
        r, g, b = hexc(h)
        l = 0.3 * r + 0.59 * g + 0.11 * b
        return tuple(round(c + (l - c) * k) for c in (r, g, b))
    ramp = [cool(h, lift=-10) for h in ('#e7c9ce', '#dec0c9', '#d5b7c4', '#ccaebd', '#bfa2b3', '#a78aa1')]
    mortar = cool('#91748f', lift=-12)
    grain = wrap_noise(101, 32)
    img = Image.new('RGB', (N, N))
    px = img.load()
    W, H = 32, 16
    for y in range(N):
        row = y // H
        for x in range(N):
            sx = (x + 16 * (row % 2)) % N
            lx, ly = sx % W, y % H
            if ly == H - 1 or lx == W - 1:
                px[x, y] = mortar
                continue
            i = tone(8, (row, sx // W), [(2, 0.4), (3, 0.35), (1, 0.25)])
            g = grain[y][x]
            i += -1 if g > 0.68 else (1 if g < 0.32 else 0)
            if ly == 0 or lx == 0:
                i -= 1          # lit top-left edge
            elif ly == H - 2 or lx == W - 2:
                i += 1          # shaded cushion against the joint
            px[x, y] = ramp[max(0, min(len(ramp) - 1, i))]
    return img


def main(out):
    st, cs, ct = steel(), copper_side(), copper_top()
    st.save(out + '/labyrinth_steel_ctm.png')
    cs.save(out + '/labyrinth_sky_copper_band_ctm.png')
    ct.save(out + '/labyrinth_sky_copper_band_top_ctm.png')
    # the 16 px textures (item, particle, anything still on the plain model): one block of the sheet
    brass().save(out + '/labyrinth_brass_block_ctm.png')
    gilded().save(out + '/gilded_labyrinth_brick_ctm.png')
    bronze().save(out + '/labyrinth_bronze_ctm.png')
    sky_smooth().save(out + '/labyrinth_sky_smooth_ctm.png')
    sky_smooth_16().save(out + '/labyrinth_sky_smooth.png')
    co = sky_coursing()
    co.save(out + '/labyrinth_sky_coursing_ctm.png')
    co.crop((24, 0, 40, 16)).save(out + '/labyrinth_sky_coursing.png')
    st.crop((16, 16, 32, 32)).save(out + '/labyrinth_steel.png')
    cs.crop((16, 0, 32, 16)).save(out + '/labyrinth_sky_copper_band.png')
    ct.crop((16, 16, 32, 32)).save(out + '/labyrinth_sky_copper_band_top.png')


if __name__ == '__main__':
    main(sys.argv[1])
