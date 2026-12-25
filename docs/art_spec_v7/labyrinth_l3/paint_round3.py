"""#91 round 3: the bounce bloom (2x2 3D flower with a petal-fling), the lamp bloom (new sprites + glow layer), the 3x3
warp portal, Waterworks lilac moss and the giant lily pad's underside. Textures and the models/blockstates that use them.

Since 2026-12-25 the giant lily pad (models and picture) comes from docs/art_spec_v7/labyrinth/build_ornaments.py; running this puts the old one back.

Material Briefs
---------------
Bounce bloom (labyrinth_bounce_bloom.png, 64x64 atlas, 16 texels/block)
1. A giant springy pink-violet flower lying on island grass at the foot of the terraces; walking on it flings you up.
2. Soft, waxy, slightly translucent petals (matte with a satin sheen along the midrib), a firm cushion of a centre
   with concentric spring rings; one main hue (pink-violet), darks toward plum, lights toward pale pink.
3. Real: a giant water-lily / lotus head (layered cupped petals round a flat seed pad) and a Rafflesia's broad lobes.
4. Vanilla: block/pink_petals.png and block/spore_blossom.png (petal colours, vein strokes, cluster size);
   block/spore_blossom_base.png for the plum sepals.

Lamp bloom (labyrinth_lamp_bloom[_open][_glow].png, 16x16 cross sprites)
1. The Waterworks' glow plant (SR2's labyrinth bulb plants): a violet bud on a teal stem that opens into a cup with a
   glowing cyan heart when a player comes near.
2. Waxy petals (satin, low contrast), the heart self-lit: 80% muted violet / 20% bright cyan focus, glow pixels only
   in the _glow layer (drawn full-bright by the model's emissive element).
3. Real: a tulip bud / Physalis lantern for the closed bud; a bioluminescent mushroom's glow for the heart.
4. Vanilla: block/torchflower.png (stem, leaf pair, head proportions on a cross) and block/glow_lichen.png (glow dots).

Warp portal (labyrinth_warp_portal.png 64x64 atlas, _glow 64x64, _swirl 64x64 x 8 frames)
1. SR2's labyrinth teleporter as a 3x3 floor portal: a round lilac-stone dais, an indigo ring with a glowing violet
   inlay, a raised curb round its edge, and a swirling violet-cyan portal face in the middle.
2. Dressed, slightly worn stone (matte, 2-4 px clusters, narrow value span), the inlay and the swirl self-lit.
3. Real: a carved stone well-head / Roman round altar; the swirl like a whirlpool seen from above.
4. Vanilla: block/chiseled_stone_bricks.png (1 px bevel, ring proportions) and block/end_portal_frame_top.png (ring
   on a square); the story portal's 64x64 atlas layout (docs/art_spec_v7/terrain/paint_story_portal.py).

Lilac moss (labyrinth_lilac_moss.png)
1. Waterworks moss on pool edges and cave floors, in the zone's violet instead of green.
2-3. Soft cushion moss (real: Sphagnum / cushion moss), matte, fine clusters.
4. Vanilla: block/moss_block.png, rank-recoloured (method C) to a lilac ramp (lights toward pink, darks to indigo).

Giant lily pad underside (giant_lily_pad_under.png): the pad's own shape one step darker, drawn 1 px under the top so
the pad reads as a thick leaf floating on the water, not a decal sunk under it.

Backups: .texture_backups/2026-12-12_labyrinth_round3/. Run from the project root: python -I <this file>.
"""
import colorsys
import json
import math
import os
import zipfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
A = ROOT / 'src/main/resources/assets/mcslime'
TEX = A / 'textures/block'
MOD = A / 'models/block'
BS = A / 'blockstates'
PREV = Path(__file__).resolve().parent


def hx(c):
    return ((c >> 16) & 255, (c >> 8) & 255, c & 255, 255)


def lerp(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))


def ramp(cols, t):
    t = max(0.0, min(0.999, t))
    x = t * (len(cols) - 1)
    i = int(x)
    return cols[i] if x - i < 0.5 else cols[i + 1]   # stepped, not smooth: pixel-art steps


def h2(x, y, s=0):
    v = (x * 374761393 + y * 668265263 + s * 2246822519) & 0xFFFFFFFF
    v = (v ^ (v >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((v ^ (v >> 16)) & 0xFFFF) / 65535.0


def save_json(path, data):
    path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8')


# ------------------------------------------------------------------------------------------ bounce bloom

PETAL = [hx(0x7E2F98), hx(0x9A3FB0), hx(0xB856C4), hx(0xD070D8), hx(0xE48ADE), hx(0xF4A8E6), hx(0xFAC6EE)]
PETAL_UNDER = [hx(0x6A2C84), hx(0x82389A), hx(0x9A4AB0), hx(0xB062C0)]
SEPAL = [hx(0x3E1E58), hx(0x52286E), hx(0x6A3486), hx(0x7E4496)]
PAD = [hx(0xB868B8), hx(0xD488CC), hx(0xE8A8DC), hx(0xF6CCE8), hx(0xFCE4F2)]
CLEAR = (0, 0, 0, 0)


def petal_shape(u, v, w, l):
    """Rounded petal on a w x l rectangle, tip at v=0, base at v=l-1: inside?"""
    t = 1 - (v + 0.5) / l                       # 0 at base, 1 at tip
    half = w / 2 * (0.55 + 0.75 * math.sin(math.pi * min(1, t * 0.95 + 0.08)))
    half = min(half, w / 2)
    if t > 0.82:                                   # round the tip
        half *= math.sqrt(max(0, 1 - ((t - 0.82) / 0.2) ** 2))
    return abs(u + 0.5 - w / 2) < half


def paint_petal(img, x0, y0, w, l, cols, vein, seed, tips=1):
    """tips=1: tip at the top row; tips=2: a strip with a petal pointing each way (for the diagonal petals)."""
    for v in range(l):
        for u in range(w):
            if tips == 2:
                half = l // 2
                vv = v if v < half else l - 1 - v
                inside = petal_shape(u, vv, w, half)
                t = 1 - (vv + 0.5) / half
            else:
                inside = petal_shape(u, v, w, l)
                t = 1 - (v + 0.5) / l
            if not inside:
                img.putpixel((x0 + u, y0 + v), CLEAR)
                continue
            mid = abs(u + 0.5 - w / 2) / (w / 2)
            k = 0.25 + 0.65 * t + 0.12 * (h2(u // 2, v // 2, seed) - 0.5) - 0.18 * mid * (1 - t)
            c = ramp(cols, k)
            if vein and abs(u + 0.5 - w / 2) < 0.6 and t < 0.8:
                c = ramp(cols, k - 0.28)
            if vein and mid > 0.78:                       # pale satin rim
                c = ramp(cols, min(0.99, k + 0.25))
            img.putpixel((x0 + u, y0 + v), c)


def bounce_texture():
    img = Image.new('RGBA', (64, 64), CLEAR)
    paint_petal(img, 0, 0, 10, 10, PETAL, True, 1)          # outer petal top
    paint_petal(img, 10, 0, 10, 10, PETAL_UNDER, False, 2)  # outer petal underside
    paint_petal(img, 20, 0, 6, 6, PETAL[1:], True, 3)       # inner petal top
    paint_petal(img, 26, 0, 6, 6, PETAL_UNDER, False, 4)    # inner underside
    for x in range(20, 32):                                 # petal edge strip
        for y in range(6, 8):
            img.putpixel((x, y), ramp(PETAL_UNDER, 0.4 + 0.3 * (y - 6)))
    # diagonal petals: 26 long x 8 wide strips; rotated 90 so they run along x
    strip = Image.new('RGBA', (8, 26), CLEAR)
    paint_petal(strip, 0, 0, 8, 26, PETAL, True, 5, tips=2)
    img.paste(strip.rotate(90, expand=True), (0, 12))
    strip = Image.new('RGBA', (8, 26), CLEAR)
    paint_petal(strip, 0, 0, 8, 26, PETAL_UNDER, False, 6, tips=2)
    img.paste(strip.rotate(90, expand=True), (0, 20))
    strip = Image.new('RGBA', (8, 26), CLEAR)
    paint_petal(strip, 0, 0, 8, 26, SEPAL, True, 7, tips=2)
    img.paste(strip.rotate(90, expand=True), (0, 28))
    # the springy pad: concentric rings on the tops, darker sides
    def pad_top(x0, y0, n, lvl):
        c = (n - 1) / 2
        for y in range(n):
            for x in range(n):
                r = math.hypot(x - c, y - c) / (n / 2)
                ring = (int(r * 5 + lvl) % 2 == 0)
                k = 0.85 - 0.45 * r + (0.12 if ring else 0) + 0.06 * (h2(x, y, lvl) - 0.5)
                if r > 1.02:
                    k = 0.15
                img.putpixel((x0 + x, y0 + y), ramp(PAD, k))
    pad_top(32, 0, 14, 0)
    pad_top(46, 0, 12, 1)
    pad_top(32, 18, 8, 2)
    for x in range(32, 46):
        for y in range(14, 17):
            img.putpixel((x, y), ramp(PAD, 0.35 - 0.12 * (y - 14) + 0.06 * h2(x, y, 9)))
    for x in range(46, 58):
        for y in range(12, 14):
            img.putpixel((x, y), ramp(PAD, 0.45 - 0.12 * (y - 12)))
    for x in range(40, 48):
        img.putpixel((x, 18), ramp(PAD, 0.55))
    # a glowing pistil dot in the middle of the top
    for (x, y) in ((35, 21), (36, 21), (35, 22), (36, 22)):
        img.putpixel((x, y), hx(0xFFF4FB))
    return img


def uv(px):   # pixel rect on the 64 atlas -> model UV (16 units = 64 px)
    return [round(v / 4, 3) for v in px]


def box(frm, to, faces, rot=None, shade=True):
    e = {'from': frm, 'to': to, 'faces': faces}
    if rot:
        e['rotation'] = rot
    if not shade:
        e['shade'] = False
    return e


def face(px, rotation=0):
    f = {'uv': uv(px), 'texture': '#t'}
    if rotation:
        f['rotation'] = rotation
    return f


EDGE = [20, 6, 32, 8]


def cardinal_petal(direction, base_r, width, length, y0, thick, top_px, under_px, tilt, push=0):
    """A petal pointing north/south/east/west from radius base_r round the 32x32 centre (16,16), tilted up by tilt deg."""
    c = 16
    hw = width / 2
    if direction == 'n':
        frm, to = [c - hw, y0, c - base_r - length - push], [c + hw, y0 + thick, c - base_r - push]
        origin, axis, ang = [c, y0, c - base_r], 'x', tilt
        top, under = face(top_px), face(under_px, 180)
    elif direction == 's':
        frm, to = [c - hw, y0, c + base_r + push], [c + hw, y0 + thick, c + base_r + length + push]
        origin, axis, ang = [c, y0, c + base_r], 'x', -tilt
        top, under = face(top_px, 180), face(under_px)
    elif direction == 'e':
        frm, to = [c + base_r + push, y0, c - hw], [c + base_r + length + push, y0 + thick, c + hw]
        origin, axis, ang = [c + base_r, y0, c], 'z', tilt
        top, under = face(top_px, 90), face(under_px, 90)
    else:
        frm, to = [c - base_r - length - push, y0, c - hw], [c - base_r - push, y0 + thick, c + hw]
        origin, axis, ang = [c - base_r, y0, c], 'z', -tilt
        top, under = face(top_px, 270), face(under_px, 270)
    faces = {'up': top, 'down': under}
    wx, wz = to[0] - frm[0], to[2] - frm[2]
    for side in ('north', 'south', 'east', 'west'):   # 1:1 edge strips (16 texels per block)
        w = wx if side in ('north', 'south') else wz
        faces[side] = face([20, 6, 20 + w, 6 + thick])
    return box(frm, to, faces, {'origin': origin, 'axis': axis, 'angle': ang} if ang else None)


def bounce_model(frame):
    # frame: 0 rest, 1 petals snap up, 2 thrown open and out (pad springs up), 3 settling
    outer = [22.5, 45, 0, 22.5][frame]
    inner = [45, 45, 22.5, 45][frame]
    push = [0, 0, 2, 1][frame]
    lift = [0, -1, 2, 1][frame]
    els = []
    # sepals and the diagonal petals (y-rotated 45 degrees)
    for along in ('x', 'z'):
        if along == 'x':
            frm, to = [3, 0, 12], [29, 1, 20]
            fs = {'up': face([0, 28, 26, 36]), 'down': face([0, 28, 26, 36])}
            dfrm, dto = [3, 1, 12], [29, 2, 20]
            dfs = {'up': face([0, 12, 26, 20]), 'down': face([0, 20, 26, 28])}
        else:
            frm, to = [12, 0, 3], [20, 1, 29]
            fs = {'up': face([0, 28, 26, 36], 90), 'down': face([0, 28, 26, 36], 90)}
            dfrm, dto = [12, 1, 3], [20, 2, 29]
            dfs = {'up': face([0, 12, 26, 20], 90), 'down': face([0, 20, 26, 28], 90)}
        rot = {'origin': [16, 0, 16], 'axis': 'y', 'angle': 45}
        els.append(box(frm, to, fs, rot))
        drot = {'origin': [16, 1, 16], 'axis': 'y', 'angle': 45}
        if frame == 2:   # thrown open: the diagonal petals lift a little too
            dfrm, dto = [dfrm[0], 1.5, dfrm[2]], [dto[0], 2.5, dto[2]]
        els.append(box(dfrm, dto, dfs, drot))
    # outer cardinal petals
    for d in 'nsew':
        els.append(cardinal_petal(d, 6, 10, 10 - push, 1.5, 1, [0, push, 10, 10], [10, push, 20, 10], outer, push))   # pushed out: tip stays inside the 32 px model bound
    # the springy pad
    b = max(0, lift)
    if b:   # the pad springs up on a squat spring stalk
        sp = face([46, 12, 56, 12 + b])
        els.append(box([11, 0, 11], [21, b, 21], {'north': sp, 'south': sp, 'east': sp, 'west': sp}))
    els.append(box([9, b, 9], [23, 3 + b, 23], {
        'up': face([32, 0, 46, 14]), 'north': face([32, 14, 46, 17]), 'south': face([32, 14, 46, 17]),
        'east': face([32, 14, 46, 17]), 'west': face([32, 14, 46, 17]), 'down': face([32, 0, 46, 14])}))
    m0 = 3 + b
    els.append(box([10, m0, 10], [22, m0 + 2 + min(0, lift), 22], {
        'up': face([46, 0, 58, 12]), 'north': face([46, 12, 58, 14 + min(0, lift)]), 'south': face([46, 12, 58, 14 + min(0, lift)]),
        'east': face([46, 12, 58, 14 + min(0, lift)]), 'west': face([46, 12, 58, 14 + min(0, lift)])}))
    t0 = m0 + 2 + min(0, lift)
    els.append(box([12, t0, 12], [20, t0 + 1, 20], {
        'up': face([32, 18, 40, 26]), 'north': face([40, 18, 48, 19]), 'south': face([40, 18, 48, 19]),
        'east': face([40, 18, 48, 19]), 'west': face([40, 18, 48, 19])}))
    # inner cardinal petals standing round the pad
    for d in 'nsew':
        els.append(cardinal_petal(d, 4, 6, 6, 3 + b, 1, [20, 0, 26, 6], [26, 0, 32, 6], inner, max(0, push - 1)))
    return {
        'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'ambientocclusion': False,
        'textures': {'t': 'mcslime:block/labyrinth_bounce_bloom', 'particle': 'mcslime:block/labyrinth_bounce_bloom'},
        'elements': els,
    }


# ------------------------------------------------------------------------------------------ lamp bloom

VIOLET = [hx(0x2E2060), hx(0x3E2A78), hx(0x5238A0), hx(0x6A48B8), hx(0x8662CC), hx(0x9A78E0), hx(0xB894EC)]
PETAL_LIGHT = [hx(0x9A78E0), hx(0xB894EC), hx(0xCCA6F2), hx(0xDCB8F4)]
STEM = [hx(0x24485A), hx(0x2E5A6E), hx(0x3F7A84), hx(0x4E8C8E)]
GLOW = [hx(0x3FC6D8), hx(0x6FE2EA), hx(0x9CF6F4), hx(0xD8FFFC)]


def lamp_sprites():
    def stem_and_leaves(img, open_):
        for y in range(8 if open_ else 9, 16):
            x = 7 if y > 11 else 8 if y > 9 else 7
            img.putpixel((x, y), STEM[1 + (y % 2)])
            img.putpixel((x + 1, y), STEM[0])
        # a leaf each side, curling up
        for (x, y, c) in ((5, 13, 2), (4, 12, 3), (3, 11, 2), (6, 14, 1), (5, 12, 1),
                          (10, 12, 2), (11, 11, 3), (12, 10, 2), (9, 13, 1), (10, 11, 1)):
            img.putpixel((x, y), STEM[c])

    bud = Image.new('RGBA', (16, 16), CLEAR)
    bud_glow = Image.new('RGBA', (16, 16), CLEAR)
    stem_and_leaves(bud, False)
    for y in range(1, 10):
        for x in range(3, 13):
            dx, dy = (x + 0.5 - 8) / 3.4, (y + 0.5 - 5.6) / 4.6
            if dx * dx + dy * dy > 1:
                continue
            k = 0.62 - 0.35 * dx - 0.25 * dy + 0.08 * (h2(x, y, 11) - 0.5)
            c = ramp(VIOLET, k)
            if x in (6, 9) and 2 < y < 9:      # petal seams
                c = ramp(VIOLET, k - 0.3)
            bud.putpixel((x, y), c)
    for (x, y, k) in ((7, 1, 2), (8, 1, 1), (7, 2, 0), (8, 2, 0)):   # the tip glows faintly
        bud.putpixel((x, y), CLEAR)
        bud_glow.putpixel((x, y), GLOW[k])

    bloom = Image.new('RGBA', (16, 16), CLEAR)
    bloom_glow = Image.new('RGBA', (16, 16), CLEAR)
    stem_and_leaves(bloom, True)
    # an open cup: five petals fanning up and out, seen from the side
    petals = [(-6.0, 2.8, 0.42), (-3.2, 1.2, 0.6), (0.0, 0.6, 0.75), (3.2, 1.2, 0.6), (6.0, 2.8, 0.42)]
    for y in range(0, 10):
        for x in range(0, 16):
            best = None
            for (px, py, lv) in petals:
                dx, dy = (x + 0.5 - 8 - px * 0.9) / 2.2, (y + 0.5 - (py + 3.2)) / 3.4
                d = dx * dx + dy * dy
                if d < 1 and (best is None or d < best[0]):
                    best = (d, lv, dy)
            if best is None:
                continue
            d, lv, dy = best
            k = lv + 0.25 * (-dy) - 0.15 * d
            c = ramp(PETAL_LIGHT if d > 0.62 else VIOLET[2:], k)
            bloom.putpixel((x, y), c)
    # the cup's dark inside, then the glowing heart sitting in it
    for (x, y) in ((6, 6), (7, 6), (8, 6), (9, 6), (6, 7), (9, 7)):
        bloom.putpixel((x, y), VIOLET[1])
    heart = {(7, 4): 3, (8, 4): 3, (6, 5): 1, (7, 5): 2, (8, 5): 2, (9, 5): 1, (7, 6): 1, (8, 6): 1, (7, 3): 1, (8, 3): 0}
    for (x, y), k in heart.items():
        bloom.putpixel((x, y), CLEAR)
        bloom_glow.putpixel((x, y), GLOW[k])
    for (x, y) in ((2, 4), (13, 4), (4, 1), (11, 1)):     # glowing petal tips
        if bloom.getpixel((x, y))[3]:
            bloom.putpixel((x, y), CLEAR)
            bloom_glow.putpixel((x, y), GLOW[1])
    return bud, bud_glow, bloom, bloom_glow


def lamp_model(base, glow):
    els = []
    for emissive, tex in ((False, '#base'), (True, '#glow')):
        for ang in (45, -45):
            e = {'from': [0, 0, 8], 'to': [16, 16, 8],   # no rescale: 16 texels per block like the soil round it
                 'rotation': {'origin': [8, 8, 8], 'axis': 'y', 'angle': ang},
                 'shade': False,
                 'faces': {'north': {'uv': [0, 0, 16, 16], 'texture': tex}, 'south': {'uv': [0, 0, 16, 16], 'texture': tex}}}
            if emissive:
                e['light_emission'] = 15
            els.append(e)
    return {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'ambientocclusion': False,
            'textures': {'base': f'mcslime:block/{base}', 'glow': f'mcslime:block/{glow}', 'particle': f'mcslime:block/{base}'},
            'elements': els}


# ------------------------------------------------------------------------------------------ warp portal

STONE = [hx(0x6E6488), hx(0x7E7498), hx(0x8C82A6), hx(0x9A90B2), hx(0xA89EBE), hx(0xB8AECC)]
INDIGO = [hx(0x231C48), hx(0x2E2560), hx(0x3A3074), hx(0x4A3E8A), hx(0x5C4FA0)]
RING_GLOW = [hx(0x8A4CE0), hx(0xA86CF0), hx(0xC896FA), hx(0xE6C8FF)]


def warp_atlas():
    img = Image.new('RGBA', (64, 64), CLEAR)
    glow = Image.new('RGBA', (64, 64), CLEAR)

    def dais(x0, y0, n, img, glow, scale):
        c = n / 2
        for y in range(n):
            for x in range(n):
                r = math.hypot(x + 0.5 - c, y + 0.5 - c) / scale       # in 48-px units
                a = math.atan2(y + 0.5 - c, x + 0.5 - c)
                gx, gy = x0 + x, y0 + y
                if r < 13.0:                                            # the basin under the swirl
                    k = 0.15 + 0.5 * (r / 13.0) + 0.1 * (h2(x // 2, y // 2, 31) - 0.5)
                    img.putpixel((gx, gy), ramp(INDIGO, k))
                elif r < 14.2:                                          # glowing inlay ring
                    img.putpixel((gx, gy), INDIGO[3])
                    glow.putpixel((gx, gy), RING_GLOW[2 if int(a * 6 / math.pi) % 2 else 1])
                elif r < 18.5:                                          # the carved indigo ring
                    k = 0.45 + 0.4 * (1 - abs(r - 16.3) / 2.3) + 0.08 * (h2(x // 2, y // 2, 33) - 0.5)
                    col = ramp(INDIGO, k)
                    # four rune marks at north / east / south / west, glowing
                    for ra in (0, math.pi / 2, math.pi, -math.pi / 2):
                        da = abs((a - ra + math.pi) % (2 * math.pi) - math.pi)
                        if da < 0.09 and 15.0 < r < 17.6:
                            col = INDIGO[4]
                            glow.putpixel((gx, gy), RING_GLOW[3])
                    img.putpixel((gx, gy), col)
                elif r < 19.4:                                          # the ring's pale bevel
                    img.putpixel((gx, gy), STONE[5] if math.sin(a) < 0.3 else STONE[3])
                else:                                                   # lilac flagstones round it
                    fx, fy = (gx * 3 // max(1, n // 16 * 8)) // 1, 0
                    k = 0.45 + 0.2 * (h2(x // 3, y // 3, 35) - 0.5) + 0.12 * (h2(x, y, 36) - 0.5)
                    seam = (x % 8 == 0) or (y % 8 == 0)
                    img.putpixel((gx, gy), ramp(STONE, k - 0.3 if seam else k))
    dais(0, 0, 48, img, glow, 1.0)
    dais(48, 0, 16, img, glow, 16 / 48)
    # side: lilac stone with an indigo band under the top edge
    for y in range(16):
        for x in range(16):
            if y < 3:
                c = ramp(INDIGO, 0.55 + 0.1 * (h2(x, y, 41) - 0.5)) if y else STONE[4]
            else:
                seam = (y % 8 == 3) or (x % 8 == (0 if (y // 8) % 2 else 4))
                c = ramp(STONE, 0.4 + 0.2 * (h2(x // 2, y // 2, 42) - 0.5) - (0.3 if seam else 0))
            img.putpixel((48 + x, 16 + y), c)
    for y in range(16):        # bottom
        for x in range(16):
            img.putpixel((48 + x, 32 + y), ramp(STONE, 0.3 + 0.2 * h2(x // 2, y // 2, 43)))
    for y in range(8):         # curb: pale top edge, indigo stone
        for x in range(16):
            c = STONE[5] if y == 0 else ramp(INDIGO, 0.75 - 0.08 * y + 0.08 * (h2(x, y, 44) - 0.5))
            img.putpixel((48 + x, 48 + y), c)
    return img, glow


def warp_swirl(frames=8):
    sheet = Image.new('RGBA', (64, 64 * frames), CLEAR)
    cols = [(46, 30, 110), (88, 56, 180), (140, 96, 232), (110, 210, 236), (214, 252, 255)]
    for f in range(frames):
        ph = f * 2 * math.pi / frames
        for y in range(64):
            for x in range(64):
                dx, dy = x + 0.5 - 32, y + 0.5 - 32
                r = math.hypot(dx, dy)
                if r >= 12.8:
                    continue
                a = math.atan2(dy, dx)
                arm = 0.5 + 0.5 * math.cos(3 * a + r * 0.55 - ph)
                core = max(0.0, 1 - r / 5.0)
                k = min(0.999, 0.15 + 0.55 * arm * (1 - r / 14) + 0.9 * core)
                c = cols[int(k * len(cols))]
                alpha = 255 if r < 11.5 else int(255 * (12.8 - r) / 1.3)
                alpha = int(alpha * (0.62 + 0.38 * max(arm, core)))
                sheet.putpixel((x, f * 64 + y), c + (alpha,))
    return sheet


def warp_models():
    parts = {'north_west': (0, 0), 'north': (1, 0), 'north_east': (2, 0), 'west': (0, 1), 'center': (1, 1),
             'east': (2, 1), 'south_west': (0, 2), 'south': (1, 2), 'south_east': (2, 2), 'single': None}
    side = uv([48, 16, 64, 32])
    curb_side, curb_top = uv([48, 49, 64, 52]), uv([48, 48, 64, 51])
    out = {}
    for name, cr in parts.items():
        top = uv([48, 0, 64, 16]) if cr is None else uv([cr[0] * 16, cr[1] * 16, cr[0] * 16 + 16, cr[1] * 16 + 16])
        swirl = [6, 6, 10, 10] if cr is None else uv([8 + cr[0] * 16, 8 + cr[1] * 16, 24 + cr[0] * 16, 24 + cr[1] * 16])
        els = [
            {'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': {
                'up': {'uv': top, 'texture': '#t', 'cullface': 'up'},
                'down': {'uv': uv([48, 32, 64, 48]), 'texture': '#t', 'cullface': 'down'},
                **{d: {'uv': side, 'texture': '#t', 'cullface': d} for d in ('north', 'south', 'east', 'west')}}},
            {'from': [0, 16.01, 0], 'to': [16, 16.01, 16], 'light_emission': 15, 'shade': False,
             'faces': {'up': {'uv': top, 'texture': '#glow'}}},
            {'from': [0, 16.03, 0], 'to': [16, 16.03, 16], 'light_emission': 15, 'shade': False,
             'faces': {'up': {'uv': swirl, 'texture': '#swirl'}}},
        ]
        if cr is not None:
            for d in ('north', 'south', 'east', 'west'):
                if d not in name:
                    continue
                frm, to = {'north': ([0, 16, 0], [16, 19, 3]), 'south': ([0, 16, 13], [16, 19, 16]),
                           'east': ([13, 16, 0], [16, 19, 16]), 'west': ([0, 16, 0], [3, 19, 16])}[d]
                rot = 90 if d in ('east', 'west') else 0
                faces = {'up': {'uv': curb_top, 'texture': '#t', **({'rotation': rot} if rot else {})}}
                for fd in ('north', 'south', 'east', 'west'):
                    long_face = (fd in ('north', 'south')) == (d in ('north', 'south'))
                    faces[fd] = {'uv': curb_side if long_face else uv([48, 49, 51, 52]), 'texture': '#t'}
                els.append({'from': frm, 'to': to, 'faces': faces})
        out[name] = {'parent': 'minecraft:block/block', 'render_type': 'minecraft:translucent',
                     'textures': {'t': 'mcslime:block/labyrinth_warp_portal', 'glow': 'mcslime:block/labyrinth_warp_portal_glow',
                                  'swirl': 'mcslime:block/labyrinth_warp_portal_swirl', 'particle': 'mcslime:block/labyrinth_warp_portal'},
                     'elements': els}
    return out


# ------------------------------------------------------------------------------------------ moss, lily

def vanilla(path):
    for jar in [ROOT / 'build/moddev/artifacts/minecraft-patched-26.3.0.118.jar',
                ROOT.parents[2] / 'build/moddev/artifacts/minecraft-patched-26.3.0.118.jar',
                Path.home() / '.gradle/caches/fabric-loom/26.3/minecraft-client-only.jar']:
        if jar.exists():
            with zipfile.ZipFile(jar) as z:
                try:
                    with z.open('assets/minecraft/textures/' + path) as f:
                        return Image.open(f).convert('RGBA').copy()
                except KeyError:
                    pass
    raise FileNotFoundError(path)


LILAC_MOSS = [hx(0x46387A), hx(0x52428A), hx(0x5E4C98), hx(0x6A56A4), hx(0x7862B0), hx(0x8A72BE)]


def lilac_moss():
    src = vanilla('block/moss_block.png')
    lum = sorted({sum(p[:3]) for p in src.getdata()})
    out = Image.new('RGBA', src.size)
    for y in range(src.height):
        for x in range(src.width):
            p = src.getpixel((x, y))
            rank = lum.index(sum(p[:3])) / max(1, len(lum) - 1)
            out.putpixel((x, y), ramp(LILAC_MOSS, rank))
    return out


# the pad's own 6 teal steps, darkest first, mapped to a leaf green that stands out on the teal water (it read as
# a shadow under the water: #91 round 3); lights toward yellow-green, darks toward blue-green
LILY_SRC = [(45, 124, 119), (55, 142, 125), (60, 151, 128), (65, 161, 130), (80, 179, 139), (96, 197, 148)]
LILY_GREEN = [hx(0x2F6E2E), hx(0x3E8436), hx(0x4C953C), hx(0x5DA642), hx(0x7DBE52), hx(0xA6D86A)]


def lily_top():
    src = Image.open(ROOT / '.texture_backups/2026-12-12_labyrinth_round3/textures/giant_lily_pad.png').convert('RGBA')
    out = Image.new('RGBA', src.size, CLEAR)
    for y in range(src.height):
        for x in range(src.width):
            p = src.getpixel((x, y))
            if p[3]:
                out.putpixel((x, y), LILY_GREEN[LILY_SRC.index(p[:3])] if p[:3] in LILY_SRC else p)
    return out


def lily_under():
    pad = Image.open(TEX / 'giant_lily_pad.png').convert('RGBA')
    out = Image.new('RGBA', pad.size, CLEAR)
    for y in range(pad.height):
        for x in range(pad.width):
            p = pad.getpixel((x, y))
            if p[3]:
                out.putpixel((x, y), (int(p[0] * 0.55), int(p[1] * 0.6), int(p[2] * 0.62), 255))
    return out


def lily_models():
    for n in range(9):
        p = MOD / f'giant_lily_pad_{n}.json'
        d = json.loads(p.read_text(encoding='utf-8'))
        top = d['elements'][-1]
        top['from'][1] = top['to'][1] = 2.25   # 2 px of dark underside show at the edge: a thick floating leaf
        under = json.loads(json.dumps(top))
        under['from'][1] = under['to'][1] = 0.25
        for f in under['faces'].values():
            f['texture'] = '#under'
        d['textures']['under'] = 'mcslime:block/giant_lily_pad_under'
        under['faces'] = {k: v for k, v in under['faces'].items()}
        d['elements'] = [under, top]
        save_json(p, d)


# ------------------------------------------------------------------------------------------ main

def main():
    bounce_texture().save(TEX / 'labyrinth_bounce_bloom.png')
    for f in range(4):
        save_json(MOD / f'labyrinth_bounce_bloom_f{f}.json', bounce_model(f))
    save_json(MOD / 'labyrinth_bounce_bloom_part.json',
              {'textures': {'particle': 'mcslime:block/labyrinth_bounce_bloom'}, 'elements': []})
    variants = {}
    for q in range(4):
        for f in range(4):
            variants[f'fling={f},quarter={q}'] = {'model': f'mcslime:block/labyrinth_bounce_bloom_f{f}' if q == 0
                                                  else 'mcslime:block/labyrinth_bounce_bloom_part'}
    save_json(BS / 'labyrinth_bounce_bloom.json', {'variants': variants})
    old = MOD / 'labyrinth_bounce_bloom.json'
    if old.exists():
        old.unlink()
    save_json(A / 'items/labyrinth_bounce_bloom.json',
              {'model': {'type': 'minecraft:model', 'model': 'mcslime:block/labyrinth_bounce_bloom_f0'}})

    bud, bud_glow, bloom, bloom_glow = lamp_sprites()
    bud.save(TEX / 'labyrinth_lamp_bloom.png')
    bud_glow.save(TEX / 'labyrinth_lamp_bloom_glow.png')
    bloom.save(TEX / 'labyrinth_lamp_bloom_open.png')
    bloom_glow.save(TEX / 'labyrinth_lamp_bloom_open_glow.png')
    save_json(MOD / 'labyrinth_lamp_bloom.json', lamp_model('labyrinth_lamp_bloom', 'labyrinth_lamp_bloom_glow'))
    save_json(MOD / 'labyrinth_lamp_bloom_open.json', lamp_model('labyrinth_lamp_bloom_open', 'labyrinth_lamp_bloom_open_glow'))

    atlas, glow = warp_atlas()
    atlas.save(TEX / 'labyrinth_warp_portal.png')
    glow.save(TEX / 'labyrinth_warp_portal_glow.png')
    warp_swirl().save(TEX / 'labyrinth_warp_portal_swirl.png')
    (TEX / 'labyrinth_warp_portal_swirl.png.mcmeta').write_text(
        json.dumps({'animation': {'frametime': 2, 'interpolate': True}}, indent=2) + '\n', encoding='utf-8')
    for name, m in warp_models().items():
        save_json(MOD / f'labyrinth_warp_portal_{name}.json', m)
    save_json(BS / 'labyrinth_warp_pad.json', {'variants': {
        f'part={n}': {'model': f'mcslime:block/labyrinth_warp_portal_{n}'} for n in
        ['single', 'center', 'north', 'south', 'east', 'west', 'north_east', 'north_west', 'south_east', 'south_west']}})
    for stale in ('labyrinth_warp_pad.json',):
        if (MOD / stale).exists():
            (MOD / stale).unlink()
    if (TEX / 'labyrinth_warp_pad_top.png').exists():
        (TEX / 'labyrinth_warp_pad_top.png').unlink()
    save_json(A / 'items/labyrinth_warp_pad.json',
              {'model': {'type': 'minecraft:model', 'model': 'mcslime:block/labyrinth_warp_portal_single'}})

    lilac_moss().save(TEX / 'labyrinth_lilac_moss.png')
    lily_top().save(TEX / 'giant_lily_pad.png')
    lily_under().save(TEX / 'giant_lily_pad_under.png')
    lily_models()

    # preview: every texture x4, the swirl's first frame
    tiles = [('bounce', TEX / 'labyrinth_bounce_bloom.png'), ('warp', TEX / 'labyrinth_warp_portal.png'),
             ('warp glow', TEX / 'labyrinth_warp_portal_glow.png'), ('moss', TEX / 'labyrinth_lilac_moss.png')]
    prev = Image.new('RGBA', (64 * 4 * 4 + 5 * 8 + 16 * 4 * 4 + 8 * 4, 64 * 4), (34, 28, 44, 255))
    x = 0
    for _, p in tiles:
        im = Image.open(p).convert('RGBA')
        im = im.resize((im.width * 4 if im.width == 64 else 256, im.height * 4 if im.width == 64 else 256), Image.NEAREST)
        prev.alpha_composite(im, (x, 0))
        x += 264
    for im in (bud, bloom, bud_glow, bloom_glow):
        prev.alpha_composite(im.resize((64 * 2, 64 * 2), Image.NEAREST), (x, 0))
        x += 136
    sw = warp_swirl(1).resize((128, 128), Image.NEAREST)
    prev.alpha_composite(sw, (x - 136 * 4, 132))
    prev.save(PREV / 'round3_preview.png')
    print('done')


if __name__ == '__main__':
    main()
