"""Labyrinth steel plates and sky copper band, as seamless 128 px sheets over 8x8 blocks (position_tiled, cube8).

User 2026-12-21: 「主要是連續啦然後做一點材質變化」 ("看起來很雜"). Same colours as before; the structure is new:
large plates with few seams and rivets only at plate corners, plus soft low-frequency wear (clustered, never noise).
Every pattern repeats at 128 px, so the sheet wraps on both axes.

    python -I paint_labyrinth_steel_copper.py <out dir>
"""
import math
import random
import sys
from PIL import Image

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
    P = {k: hexc(v) for k, v in dict(seam='#2c3644', deep='#3c4a57', low='#4a5b66', base='#556a71', mid='#5f767b',
                                      edge='#6e878a', rivet='#8ba3a2').items()}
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


def main(out):
    st, cs, ct = steel(), copper_side(), copper_top()
    st.save(out + '/labyrinth_steel_ctm.png')
    cs.save(out + '/labyrinth_sky_copper_band_ctm.png')
    ct.save(out + '/labyrinth_sky_copper_band_top_ctm.png')
    # the 16 px textures (item, particle, anything still on the plain model): one block of the sheet
    st.crop((16, 16, 32, 32)).save(out + '/labyrinth_steel.png')
    cs.crop((16, 0, 32, 16)).save(out + '/labyrinth_sky_copper_band.png')
    ct.crop((16, 16, 32, 32)).save(out + '/labyrinth_sky_copper_band_top.png')


if __name__ == '__main__':
    main(sys.argv[1])
