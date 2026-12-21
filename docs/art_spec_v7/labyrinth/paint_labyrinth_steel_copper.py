"""Labyrinth steel plates, sky copper band, brass, gilded brick and bronze, as seamless 128 px sheets over 8x8 blocks (position_tiled, cube8).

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


def _coursing_rows():
    """16 courses (each 8 px = half a block high) wrapping across 128 px; brick widths 16..24 px (1..1.5 blocks,
    2:1..3:1 aspect) in running bond with every adjacent course's vertical joints offset by >= 6 px (toroidal).
    Rows 0..1 are anchored so cropping (0, 0, 16, 16) gives a seamless 2-course running-bond 16 px tile."""
    rows = [
        # Row 0: first brick spans x=0..15 (w=16, joint at x=15), followed by 16..22 px bricks summing to 128
        [(0, 16), (16, 20), (36, 18), (54, 22), (76, 16), (92, 18), (110, 18)],
        # Row 1: joint at x=7 (8 px stagger from row 0's x=127 & x=15), wrapping brick starts at x=120 (w=16)
        [(120, 16), (8, 20), (28, 18), (46, 20), (66, 16), (82, 20), (102, 18)],
    ]
    rng = random.Random(20261221)

    def joints_of(bricks):
        return sorted(((s + w - 1) % N) for s, w in bricks)

    def bricks_from_joints(joints):
        js = sorted(j % N for j in joints)
        out = []
        for idx, j in enumerate(js):
            nxt = js[(idx + 1) % len(js)]
            w = (nxt - j) % N
            out.append(((j + 1) % N, w))
        return out

    def min_joint_dist(j1, j2):
        return min(min((a - b) % N, (b - a) % N) for a in j1 for b in j2)

    for r in range(2, N // 8):
        prev_j = joints_of(rows[-1])
        first_j = joints_of(rows[0]) if r == (N // 8) - 1 else None
        for _attempt in range(4000):
            # Running bond: place each joint near the midpoint of a previous-course brick (+-3 px jitter)
            # giving natural 16..24 px widths (1..1.5 blocks, ~2:1..2.5:1 aspect) with zero aligned seams
            cand = []
            for idx, j in enumerate(prev_j):
                nxt = prev_j[(idx + 1) % len(prev_j)]
                span = (nxt - j) % N
                mid = (j + span // 2 + rng.randint(-3, 3)) % N
                cand.append(mid)
            bs = bricks_from_joints(cand)
            ws = [w for _, w in bs]
            if not all(16 <= w <= 24 for w in ws):
                continue
            cur_j = joints_of(bs)
            if min_joint_dist(cur_j, prev_j) < 6:
                continue
            if first_j is not None and min_joint_dist(cur_j, first_j) < 6:
                continue
            rows.append(bs)
            break
        else:
            raise RuntimeError(f"Could not place running-bond coursing row {r}")
    return rows


def sky_coursing():
    """The Sky's coursed stone (SR2 parapet/retaining-wall scale): courses 8 px high (half a block, 2 courses per block),
    blocks 16..24 px wide (1..1.5 blocks, ~2:1..2.5:1 aspect) in staggered running bond, cool mid-grey palette one step
    darker than smooth, clear 3D top-left lit / bottom-right cushioned bevels and equal-depth vertical + bed mortar,
    plus short horizontal stone-grain clusters (horizontal color sharing, no noise, no plank streaks)."""
    ramp = [cool(h, lift=-10) for h in ('#e7c9ce', '#dec0c9', '#d5b7c4', '#ccaebd', '#bfa2b3', '#a78aa1')]
    mortar = cool('#91748f', lift=-12)
    rows = _coursing_rows()
    H = 8
    img = Image.new('RGB', (N, N))
    px = img.load()

    for r, bricks in enumerate(rows):
        y0 = r * H
        prev_base = -1
        for bi, (sx, w) in enumerate(bricks):
            # Stable per-brick tone in {1, 2, 3}; keep row 1's x=0..15 crop bricks matched so 16x16 wraps cleanly
            if r == 1 and bi in (0, 1):
                base_i = 2
            elif r == 0 and bi == 0:
                base_i = 2
            else:
                base_i = tone(8, (r, bi), [(2, 0.44), (3, 0.30), (1, 0.26)])
                if base_i == prev_base and bi > 0:
                    # nudge occasionally to keep neighbouring bricks distinct
                    if random.Random(r * 97 + bi * 31).random() < 0.6:
                        base_i = 1 + ((base_i) % 3)
            prev_base = base_i

            # Build brick interior (w x 8) with horizontal short-run mineral clusters (2..4 px, never full-width streaks)
            grid = [[base_i] * w for _ in range(H)]
            rng = random.Random(r * 1009 + bi * 137 + sx * 17)

            # Interior face: ly in 1..5, lx in 1..w-3
            inner_w = w - 3
            for ly in range(1, 6):
                # 2..3 short horizontal clusters per row, alternating light/dark gently
                lx = 1 + rng.randint(0, 2)
                while lx < w - 3:
                    run_len = rng.randint(2, 4)
                    if lx + run_len > w - 2:
                        run_len = (w - 2) - lx
                    if run_len >= 2:
                        # Subtle top-to-bottom stone shading bias + organic mineral variation
                        p_light = 0.55 if ly <= 2 else (0.38 if ly == 3 else 0.22)
                        p_dark = 0.22 if ly <= 2 else (0.38 if ly == 3 else 0.55)
                        rv = rng.random()
                        if rv < p_light:
                            delta = -1
                        elif rv < p_light + p_dark:
                            delta = 1
                        else:
                            delta = 0
                        if delta != 0:
                            val = max(1, min(4, base_i + delta))
                            for k in range(run_len):
                                grid[ly][lx + k] = val
                    lx += run_len + rng.randint(1, 3)

            # Keep row 1's 16x16 crop seam (x=0 and x=15) matched across wrap for seamless 16px tiling
            if r == 1 and bi == 0:
                # brick spans x=120..127, 0..7 -> lx=8 is x=0
                for ly in range(1, 6):
                    grid[ly][8] = base_i
                    grid[ly][9] = base_i if ly != 2 else max(1, base_i - 1)
            elif r == 1 and bi == 1:
                # brick spans x=8..27 -> lx=7 is x=15
                for ly in range(1, 6):
                    grid[ly][6] = base_i if ly != 2 else max(1, base_i - 1)
                    grid[ly][7] = base_i

            # 3D bevels and 1-step cushioning around mortar joints
            for lx in range(w - 1):
                # Top lit bevel (ly == 0)
                if lx == 0:
                    grid[0][lx] = max(0, base_i - 2)
                elif lx == w - 2:
                    grid[0][lx] = base_i
                else:
                    grid[0][lx] = max(0, base_i - 1)
                # Bottom cushioned dark bevel (ly == 6)
                if lx == 0:
                    grid[6][lx] = base_i
                elif lx == w - 2:
                    grid[6][lx] = min(5, base_i + 2)
                else:
                    grid[6][lx] = min(5, base_i + 1)

            # Gentle top-bevel highlight cluster (3..5 px on left-mid) for crisp stone lip
            hl_start = 1 + rng.randint(0, 2)
            hl_len = min(rng.randint(3, 5), max(0, (w - 4) - hl_start))
            for k in range(hl_len):
                grid[0][hl_start + k] = max(0, base_i - 2)

            # Subtle deeper bottom-bevel cushion pocket (3..5 px) to echo stone weight
            sh_start = 2 + rng.randint(0, max(1, w - 8))
            sh_len = min(rng.randint(3, 5), max(0, (w - 2) - sh_start))
            for k in range(sh_len):
                grid[6][sh_start + k] = min(5, base_i + 2)

            for ly in range(1, 6):
                # Left lit bevel (lx == 0)
                grid[ly][0] = max(0, base_i - 1)
                # Right cushioned dark bevel (lx == w - 2)
                grid[ly][w - 2] = min(5, base_i + 1 if ly < 4 else base_i + 2)

            # Write brick pixels with toroidal x wrap; mortar on ly == 7 and lx == w - 1
            for ly in range(H):
                yy = y0 + ly
                for lx in range(w):
                    xx = (sx + lx) % N
                    if ly == H - 1 or lx == w - 1:
                        px[xx, yy] = mortar
                    else:
                        px[xx, yy] = ramp[grid[ly][lx]]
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
    co.crop((0, 0, 16, 16)).save(out + '/labyrinth_sky_coursing.png')
    st.crop((16, 16, 32, 32)).save(out + '/labyrinth_steel.png')
    cs.crop((16, 0, 32, 16)).save(out + '/labyrinth_sky_copper_band.png')
    ct.crop((16, 16, 32, 32)).save(out + '/labyrinth_sky_copper_band_top.png')


if __name__ == '__main__':
    main(sys.argv[1])
